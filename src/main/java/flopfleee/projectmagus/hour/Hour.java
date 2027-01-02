package flopfleee.projectmagus.hour;

import com.mojang.serialization.Codec;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.entity.Courtier;
import flopfleee.projectmagus.entity.HourMob;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.StillKingEntity;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.realm.Realms;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ansur's realm. It has been the same second in there since the world ended, and that's why the world hasn't. */
public final class Hour {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ProjectMagus.id("the_long_hour"));
	public static final int OPENING = 50;
	/** How long it goes for, once somebody has started it, and how long before it can be started again. */
	public static final int GOES = 20 * 20, STOPS = 20 * 4;
	/** What the great clock hasn't got in it. */
	public static final int BRASS = 1, SILVER = 2, GREAT = 4, ALL = 7;
	private static final int CROWD = 14;

	private record Opening(Vec3 from, int[] ticks) {
	}

	private static final AttachmentType<Boolean> RUNNING = AttachmentRegistry.<Boolean>builder().syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("hour_running"));
	private static final AttachmentType<Integer> LEFT = AttachmentRegistry.<Integer>builder().syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("hour_left"));
	private static final AttachmentType<List<Integer>> PLAN = AttachmentRegistry.<List<Integer>>builder().syncWith(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("hour_plan"));
	private static final AttachmentType<Integer> COGS = AttachmentRegistry.<Integer>builder().persistent(Codec.INT).copyOnDeath().syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("hour_cogs"));
	private static final AttachmentType<Boolean> FOUND = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("hour_found"));
	private static final AttachmentType<Boolean> SEALED = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().syncWith(ByteBufCodecs.BOOL.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("hour_sealed"));
	private static final Map<UUID, Opening> OPENINGS = new HashMap<>();
	private static final Map<Long, Long> RESTED = new HashMap<>();
	private static final Map<UUID, Vec3> STOOD = new HashMap<>();
	private static final int MENDED = 20 * 60 * 20;
	private static long until = -1, again = -1;
	private static StillKingEntity king;
	private static long kingAgain;
	/** What this end's game thinks, on a client. */
	public static boolean clientRunning;

	private Hour() {
	}

	public static void init() {
		HourGenerator.init();
		Favour.init();
		ServerTickEvents.END_SERVER_TICK.register(Hour::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			OPENINGS.clear();
			RESTED.clear();
			STOOD.clear();
			until = again = -1;
			king = null;
			kingAgain = 0;
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, block) -> player.isCreative() || !hers(level, pos) && !(here(level) && (state.is(MagusBlocks.HELD_STONE) || state.is(MagusBlocks.TICKING_GATE))));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack held = player.getItemInHand(hand);
			if (!player.isCreative() && hers(level, hit.getBlockPos().relative(hit.getDirection())) && (held.getItem() instanceof net.minecraft.world.item.BlockItem || held.getItem() instanceof net.minecraft.world.item.BucketItem || held.is(Items.FLINT_AND_STEEL)) && !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof HourBlocks.Touched)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		// A clock on a wall, with both hands pointing the same way.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (player.getItemInHand(hand).is(MagusItems.GRIMOIRE) && entity instanceof ItemFrame frame && frame.getItem().is(Items.CLOCK) && !here(level)) {
				if (player instanceof ServerPlayer one) {
					knock(one, frame);
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
	}

	public static boolean here(Level level) {
		return level.dimension() == LEVEL;
	}

	/** The bits that matter, which nobody gets to take apart. */
	public static boolean hers(Level level, BlockPos pos) {
		if (!here(level)) {
			return false;
		}
		return Palace.sort(Palace.room(pos.getX()), Palace.room(pos.getZ())).ordinal() >= Palace.Room.GATE.ordinal();
	}

	public static boolean found(Player player) {
		return player.getAttachedOrElse(FOUND, false);
	}

	/** Whether he has let go of it for them. */
	public static boolean trusted(Player player) {
		return player.getAttachedOrElse(SEALED, false);
	}

	public static boolean seal(ServerPlayer player) {
		return !Boolean.TRUE.equals(player.setAttached(SEALED, true));
	}

	public static int cogs(Player player) {
		return player.getAttachedOrElse(COGS, 0);
	}

	public static List<Integer> plan(Player player) {
		return player.getAttached(PLAN);
	}

	public static boolean runs(Player player) {
		return player.getAttachedOrElse(RUNNING, false);
	}

	/** Ticks until it stops, for the corner of the screen. */
	public static int left(Player player) {
		return player.getAttachedOrElse(LEFT, 0);
	}

	// ------------------------------------------------------------------ what time it is

	/** Whether time is going, in there. Anywhere else it always is. */
	public static boolean running(Level level) {
		return !here(level) || (level.isClientSide() ? clientRunning : level.getGameTime() < until);
	}

	/** Somebody has pressed the button on the watch. @return whether it did anything */
	public static boolean wind(ServerPlayer player) {
		ServerLevel level = player.level();
		if (!here(level)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.watch.nowhere").withColor(0xF0E0A8));
			return false;
		}
		if (king() != null && king.holds(player)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.watch.his").withColor(0xF0E0A8));
			return false;
		}
		long now = level.getGameTime();
		if (running(level)) {
			until = now;
			again = now + STOPS;
		} else if (now < again) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.watch.soon").withColor(0xF0E0A8));
			return false;
		} else {
			until = now + GOES;
		}
		pulse(level, player.position());
		return true;
	}

	private static void pulse(ServerLevel level, Vec3 at) {
		boolean on = running(level);
		for (ServerPlayer player : level.players()) {
			player.setAttached(RUNNING, on);
			MagusSounds.play(level, player.position(), on ? MagusSounds.HOUR_START : MagusSounds.HOUR_STOP, 1.2F, 1);
		}
		MagusNetworking.effect(level, FxKind.HOUR, null, at.add(0, 1, 0), new Vec3(on ? 1 : 0, 0, 0), 1);
	}

	/** For tests. */
	public static void set(ServerLevel level, int ticks) {
		until = level.getGameTime() + ticks;
		for (ServerPlayer player : level.players()) {
			player.setAttached(RUNNING, running(level));
		}
	}

	// ------------------------------------------------------------------ getting there

	private static void knock(ServerPlayer player, ItemFrame frame) {
		if (!player.level().dimensionType().hasSkyLight() || OPENINGS.containsKey(player.getUUID()) || Realms.busy(player)) {
			return;
		}
		if (!player.isCreative() && !Crossing.trusted(player)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.hour.seal").withColor(0xF0E0A8));
			return;
		}
		long time = Math.floorMod(player.level().getOverworldClockTime(), 12000L);
		if (time < 5400 || time > 6600) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.hour.noon").withColor(0xF0E0A8));
			return;
		}
		OPENINGS.put(player.getUUID(), new Opening(player.position(), new int[1]));
		MagusNetworking.effect(player.level(), FxKind.HOUR, player, frame.position(), Vec3.atLowerCornerOf(frame.getDirection().getUnitVec3i()), 9);
		MagusSounds.play(player.level(), player.position(), MagusSounds.HOUR_OPEN, 2, 1);
	}

	public static boolean enter(ServerPlayer player) {
		ServerLevel level = player.level().getServer().getLevel(LEVEL);
		if (level == null || here(player.level())) {
			return false;
		}
		boolean known = found(player);
		Vec3 to = known ? Palace.clock().add(0, 0, -6) : Palace.middle(0, 0).add(0, 0, 4);
		Realms.enter(player, level, to, 0);
		inform(player);
		STOOD.put(player.getUUID(), to);
		MagusSounds.play(level, to, MagusSounds.HOUR_STOP, 1.5F, 0.8F);
		if (!player.getInventory().contains(stack -> stack.is(MagusItems.STOPPED_WATCH))) {
			Realms.give(player, new ItemStack(MagusItems.STOPPED_WATCH));
		}
		player.sendSystemMessage(Component.translatable("message.projectmagus.hour.arrive").withColor(0xF0E0A8));
		if (!known) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.hour.look").withStyle(ChatFormatting.GRAY));
		}
		return true;
	}

	public static boolean leave(ServerPlayer player) {
		if (!here(player.level())) {
			return false;
		}
		if (king() != null && king.holds(player)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.still_king.stay").withColor(0xF0E0A8));
			return false;
		}
		MagusSounds.play(player.level(), player.position(), MagusSounds.HOUR_START, 1.2F, 0.9F);
		Realms.home(player);
		player.removeAttached(RUNNING);
		player.removeAttached(LEFT);
		return true;
	}

	private static void inform(ServerPlayer player) {
		if (!Palace.plan().equals(player.getAttached(PLAN))) {
			player.setAttached(PLAN, Palace.plan());
		}
		boolean on = running(player.level());
		if (on != player.getAttachedOrElse(RUNNING, false)) {
			player.setAttached(RUNNING, on);
		}
	}

	// ------------------------------------------------------------------ the clock, and what goes in it

	static void touch(ServerPlayer player, HourBlocks.Touched.What what, BlockPos pos) {
		switch (what) {
			case COG_STAND -> {
				if ((cogs(player) & SILVER) != 0 || player.getInventory().countItem(MagusItems.SILVER_COG) > 0) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.cog.taken").withColor(0xF0E0A8));
					return;
				}
				Realms.give(player, new ItemStack(MagusItems.SILVER_COG));
				MagusNetworking.effect(player.level(), FxKind.HOUR, player, Vec3.atCenterOf(pos), Vec3.ZERO, 11);
				MagusSounds.play(player.level(), player.position(), MagusSounds.LANTERN_LIT, 1, 1.4F);
			}
			case COGWORK -> {
				int now = cogs(player), put = 0;
				if ((now & BRASS) == 0 && Realms.take(player, MagusItems.BRASS_COG, 1) > 0) {
					put |= BRASS;
				}
				if ((now & SILVER) == 0 && Realms.take(player, MagusItems.SILVER_COG, 1) > 0) {
					put |= SILVER;
				}
				if ((now & GREAT) == 0 && Realms.take(player, MagusItems.GREAT_COG, 1) > 0) {
					put |= GREAT;
				}
				if (put == 0) {
					for (int i = 0; i < 3; i++) {
						if ((now >> i & 1) == 0) {
							player.sendSystemMessage(Component.translatable("message.projectmagus.clock.needs." + i).withColor(0xE8D8A0));
						}
					}
					if (now == ALL) {
						player.sendOverlayMessage(Component.translatable("hint.projectmagus.clock.goes").withColor(0xF0E0A8));
					}
					return;
				}
				now |= put;
				player.setAttached(COGS, now);
				MagusNetworking.effect(player.level(), FxKind.HOUR, player, Vec3.atCenterOf(pos), Vec3.ZERO, 11);
				MagusSounds.play(player.level(), player.position(), MagusSounds.HOUR_START, 1.5F, 1.2F);
				if (now == ALL) {
					MagusSounds.play(player.level(), player.position(), MagusSounds.CLOCK_STRIKE, 3, 1);
					player.sendSystemMessage(Component.translatable("message.projectmagus.clock.done").withColor(0xFFE8A0));
					flopfleee.projectmagus.lore.Pages.award(player, flopfleee.projectmagus.lore.Pages.From.CLOCK);
				} else {
					player.sendSystemMessage(Component.translatable("message.projectmagus.clock.more", 3 - Integer.bitCount(now)).withColor(0xE8D8A0));
				}
			}
			case THRONE_GATE -> {
				boolean inside = player.getZ() < Palace.clock().z - Palace.HALF;
				if (!inside && cogs(player) != ALL && !player.isCreative()) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.throne.shut").withColor(0xF0E0A8));
					return;
				}
				if (inside && king() != null && king.holds(player)) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.still_king.stay").withColor(0xF0E0A8));
					return;
				}
				Vec3 to = Palace.clock().add(0, 0, -Palace.HALF + (inside ? 4 : -5));
				player.teleportTo(player.level(), to.x, to.y, to.z, Set.of(), inside ? 0 : 180, 0, true);
				MagusSounds.play(player.level(), to, MagusSounds.DOOR_STEP, 1.5F, 0.6F);
			}
		}
	}

	/** For tests, and for anybody who is only looking. */
	public static void allCogs(ServerPlayer player) {
		player.setAttached(COGS, ALL);
	}

	// ------------------------------------------------------------------ being there

	private static void tick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Opening>> it = OPENINGS.entrySet().iterator(); it.hasNext(); ) {
			var entry = it.next();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Opening opening = entry.getValue();
			if (player == null || !player.isAlive() || player.position().distanceTo(opening.from) > 3.5) {
				it.remove();
			} else if (++opening.ticks[0] >= OPENING) {
				it.remove();
				enter(player);
			}
		}
		ServerLevel level = server.getLevel(LEVEL);
		if (level == null || level.players().isEmpty()) {
			return;
		}
		if (until >= 0 && level.getGameTime() == until) {
			again = until + STOPS;
			pulse(level, level.players().getFirst().position());
		}
		for (ServerPlayer player : List.copyOf(level.players())) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			inform(player);
			int left = (int) Math.max(0, until - level.getGameTime());
			if (left % 10 == 0 && left != left(player)) {
				player.setAttached(LEFT, left);
			}
			if (player.getBlockStateOn().is(MagusBlocks.HOUR_BRICKS) || player.onGround() && player.getY() >= Palace.FLOOR - 0.5 && !level.getBlockState(player.getOnPos()).is(MagusBlocks.HELD_STONE)) {
				STOOD.put(player.getUUID(), player.position());
			}
			if (player.getY() < Palace.BOTTOM && !player.isCreative()) {
				Vec3 back = STOOD.getOrDefault(player.getUUID(), Palace.middle(0, 0).add(0, 0, 4));
				player.teleportTo(level, back.x, back.y, back.z, Set.of(), player.getYRot(), 0, true);
				player.resetFallDistance();
				player.hurtServer(level, level.damageSources().fall(), 4);
				MagusNetworking.effect(level, FxKind.HOUR, player, back, Vec3.ZERO, 10);
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.hour.fell").withColor(0xF0E0A8));
			}
			if (level.getBlockState(player.blockPosition()).is(MagusBlocks.HOUR_GATE) && player.tickCount % 5 == 0) {
				leave(player);
				continue;
			}
			if (player.tickCount % 10 == 0 && !found(player) && player.position().subtract(Palace.clock()).horizontalDistance() < 28) {
				player.setAttached(FOUND, true);
				MagusSounds.play(level, player.position(), MagusSounds.VOW_SWORN, 1.5F, 0.8F);
				Realms.title(player, "hour.found", 0xFFE8A0, 0xF0E0C8);
				player.sendSystemMessage(Component.translatable("message.projectmagus.hour.how").withStyle(ChatFormatting.GRAY));
			}
			if (level.getGameTime() % 20 == 3) {
				rooms(level, player);
			}
			if (level.getGameTime() % 20 == 0 && king() == null && level.getGameTime() >= kingAgain && cogs(player) == ALL && player.position().subtract(Palace.throne()).horizontalDistance() < 30) {
				place(level);
			}
		}
	}

	private static void rooms(ServerLevel level, ServerPlayer player) {
		int pa = Palace.room(player.getX()), pb = Palace.room(player.getZ());
		for (int i = -1; i <= 1; i++) {
			for (int j = -1; j <= 1; j++) {
				int a = pa + i, b = pb + j;
				long key = (long) a << 32 ^ b & 0xFFFFFFFFL;
				Vec3 middle = Palace.middle(a, b);
				if (Math.abs(i) + Math.abs(j) > 1 || level.getGameTime() - RESTED.getOrDefault(key, -999999L) < 20 * 60 * 8 || !level.isLoaded(BlockPos.containing(middle)) || !level.isLoaded(BlockPos.containing(middle.add(28, 0, 28))) || !level.isLoaded(BlockPos.containing(middle.add(-28, 0, -28)))) {
					continue;
				}
				RESTED.put(key, level.getGameTime());
				if (level.getEntitiesOfClass(Mob.class, new AABB(middle, middle).inflate(32, 20, 32)).size() < CROWD) {
					fill(level, a, b, middle);
				}
			}
		}
	}

	private static void fill(ServerLevel level, int a, int b, Vec3 middle) {
		boolean peaceful = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		Palace.Room sort = Palace.sort(a, b);
		switch (sort) {
			case GARDEN -> {
				some(level, middle, MagusEntities.COURTIER, 2, 22);
				some(level, middle, MagusEntities.MAYFLY, 4, 24);
				if (!peaceful) {
					some(level, middle, MagusEntities.HOURGUARD, 2, 24);
				}
			}
			case BALLROOM -> {
				some(level, middle, MagusEntities.COURTIER, 5, 15);
				if (!peaceful) {
					some(level, middle, MagusEntities.ECHO, 2, 20);
				}
			}
			case HALL -> {
				some(level, middle, MagusEntities.COURTIER, 1, 20);
				if (!peaceful) {
					some(level, middle, MagusEntities.HOURGUARD, 3, 20);
					some(level, middle, MagusEntities.HOUR_ARCHER, 1, 20);
				}
			}
			case BATTLE -> {
				if (!peaceful) {
					some(level, middle, MagusEntities.HOURGUARD, 4, 24);
					some(level, middle, MagusEntities.HOUR_ARCHER, 2, 24);
				}
			}
			case LIBRARY, CLOCKWORKS -> {
				if (!peaceful) {
					some(level, middle, MagusEntities.TOCK, 5, 22);
					some(level, middle, MagusEntities.ECHO, sort == Palace.Room.LIBRARY ? 1 : 0, 20);
				}
			}
			case RIFT, VAULT -> {
				if (!peaceful) {
					some(level, middle, MagusEntities.TOCK, 3, 28);
				}
			}
			case BARRACKS -> {
				if (!peaceful) {
					some(level, middle, MagusEntities.HOURGUARD, 3, 22);
					some(level, middle, MagusEntities.HOUR_ARCHER, 2, 22);
				}
			}
			case CLOCK -> some(level, middle, MagusEntities.COURTIER, 3, 18);
			case COLOSSUS -> {
				if (!peaceful && level.getEntitiesOfClass(HourMob.class, new AABB(middle, middle).inflate(30), m -> m.kind == HourMob.Kind.COLOSSUS).isEmpty()) {
					Realms.spawn(level, MagusEntities.PALACE_COLOSSUS, middle, 90);
				}
			}
			default -> {
			}
		}
	}

	private static void some(ServerLevel level, Vec3 middle, EntityType<? extends Mob> type, int many, int reach) {
		var random = level.getRandom();
		for (int i = 0, tries = 0; i < many && tries < many * 8; tries++) {
			int x = (int) Math.floor(middle.x) + random.nextInt(reach * 2 + 1) - reach, z = (int) Math.floor(middle.z) + random.nextInt(reach * 2 + 1) - reach;
			BlockPos at = Realms.footing(level, x, Palace.FLOOR, z, 2);
			if (at != null && at.getY() <= Palace.FLOOR + 1 && !level.getBlockState(at.below()).is(MagusBlocks.HELD_STONE) && Realms.spawn(level, type, Vec3.atBottomCenterOf(at), random.nextInt(8) * 45) != null) {
				i++;
			}
		}
	}

	// ------------------------------------------------------------------ him

	public static StillKingEntity king() {
		return king == null || king.isRemoved() ? null : king;
	}

	private static void place(ServerLevel level) {
		for (StillKingEntity stray : level.getEntitiesOfClass(StillKingEntity.class, new AABB(BlockPos.containing(Palace.throne())).inflate(50))) {
			stray.discard();
		}
		king = MagusEntities.STILL_KING.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
		king.settle();
		level.addFreshEntity(king);
	}

	public static void beaten(StillKingEntity him) {
		if (him == king) {
			king = null;
			kingAgain = him.level().getGameTime() + MENDED;
		}
	}

	public static void gone(StillKingEntity him) {
		if (him == king) {
			king = null;
			kingAgain = him.level().getGameTime() + 60;
		}
	}

	private static boolean to(ServerPlayer player, Vec3 at, float yaw) {
		ServerLevel level = player.level().getServer().getLevel(LEVEL);
		if (level == null || Realms.busy(player) || !here(player.level()) && !enter(player)) {
			return false;
		}
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				level.getChunk(((int) at.x >> 4) + x, ((int) at.z >> 4) + z);
			}
		}
		player.teleportTo(level, at.x, at.y, at.z, Set.of(), yaw, 0, true);
		player.resetFallDistance();
		return true;
	}

	public static boolean visit(ServerPlayer player) {
		if (!to(player, Palace.throne().add(0, 0, 18), 180)) {
			return false;
		}
		allCogs(player);
		kingAgain = 0;
		if (king() == null) {
			place(player.level());
		}
		return true;
	}

	public static boolean clock(ServerPlayer player) {
		return to(player, Palace.clock().add(0, 0, -6), 0);
	}

	public static boolean colossus(ServerPlayer player) {
		return to(player, Palace.colossus().add(-22, 0, 0), -90);
	}

	static Courtier courtier(ServerLevel level, Vec3 at) {
		return Realms.spawn(level, MagusEntities.COURTIER, at, 0);
	}
}
