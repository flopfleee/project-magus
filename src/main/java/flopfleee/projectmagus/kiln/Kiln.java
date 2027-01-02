package flopfleee.projectmagus.kiln;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.CinderMage;
import flopfleee.projectmagus.entity.FirstTryEntity;
import flopfleee.projectmagus.entity.KilnBeast;
import flopfleee.projectmagus.entity.KilnMob;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.hell.PrivateLevel;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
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
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Solenne's realm, which everybody shares. Nothing in it has ever been allowed to go cold, and that includes whoever is visiting. */
public final class Kiln {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ProjectMagus.id("solennes_kiln"));
	/** How long a furnace takes to open. */
	public static final int OPENING = 50;
	public static final float WARM = 100;
	/** About a minute and a half, out in the open, standing still. */
	private static final float COOLING = WARM / (20 * 90);
	private static final int CROWD = 7;

	private record Way(String dimension, Vec3 position, float yaw) {
		static final Codec<Way> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("dimension").forGetter(Way::dimension),
				Vec3.CODEC.fieldOf("position").forGetter(Way::position),
				Codec.FLOAT.fieldOf("yaw").forGetter(Way::yaw)).apply(i, Way::new));
	}

	private record Opening(BlockPos furnace, Vec3 from, int[] ticks) {
	}

	private static final AttachmentType<Way> BACK = AttachmentRegistry.<Way>builder().persistent(Way.CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("kiln_way_back"));
	private static final AttachmentType<Float> HEAT = AttachmentRegistry.<Float>builder().persistent(Codec.FLOAT)
			.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("kiln_heat"));
	/** Where the Forge is in this world, for whoever is drawing the sky. */
	private static final AttachmentType<BlockPos> SITE = AttachmentRegistry.<BlockPos>builder().syncWith(BlockPos.STREAM_CODEC.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("kiln_site"));
	/** Whether they have found it. After that, furnaces open on its doorstep. */
	private static final AttachmentType<Boolean> FOUND = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("kiln_found"));
	/** Whether the First Try has given them what was under his hand. */
	private static final AttachmentType<Boolean> SEALED = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("kiln_sealed"));
	private static final Map<UUID, Opening> OPENINGS = new HashMap<>();
	/** How long it is before somebody has put him back together. */
	private static final int MENDED = 20 * 60 * 20;
	private static FirstTryEntity first;
	private static long again;

	private Kiln() {
	}

	public static void init() {
		Work.init();
		KilnGenerator.init();
		ServerTickEvents.END_SERVER_TICK.register(Kiln::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			OPENINGS.clear();
			RESTED.clear();
			first = null;
			again = 0;
			Volcanoes.clear();
		});
		// Her floors are warm, but they were made to be stood on.
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !source.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR) || !hers(entity.level(), entity.blockPosition()));
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, block) -> player.isCreative() || !hers(level, pos));
		// Pulling the chain on one of the tanks, or just hitting it, which does as well.
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> tank(player, level, hit.getBlockPos()) ? InteractionResult.SUCCESS : InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
			tank(player, level, pos);
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> !player.isCreative() && hers(level, hit.getBlockPos().relative(hit.getDirection())) && (player.getItemInHand(hand).getItem() instanceof BlockItem || player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BucketItem || player.getItemInHand(hand).is(net.minecraft.world.item.Items.FLINT_AND_STEEL)) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	public static boolean here(Level level) {
		return level.dimension() == LEVEL;
	}

	/** Whether it is part of the Forge, or the old door, which have lasted this long because nobody is allowed to touch them. */
	public static boolean hers(Level level, BlockPos pos) {
		if (!here(level)) {
			return false;
		}
		BlockPos site = KilnForge.site();
		long x = pos.getX() - site.getX(), z = pos.getZ() - site.getZ();
		if (level instanceof ServerLevel server && server.getChunkSource().getGenerator() instanceof KilnGenerator ground && ground.mould().from(pos.getX(), pos.getZ()) < Volcano.Size.MOULD.mouth + 6 && pos.getY() > Volcano.ARENA - 8) {
			return true;
		}
		return x * x + z * z < (long) KilnForge.PROTECTED * KilnForge.PROTECTED || Math.hypot(pos.getX(), pos.getZ()) < KilnForge.GATE_PLATE + 1;
	}

	public static boolean found(Player player) {
		return player.getAttachedOrElse(FOUND, false);
	}

	/** Where the Forge is, as far as somebody's own game has been told. Null until it has. */
	public static BlockPos site(Player player) {
		return player.getAttached(SITE);
	}

	public static float heat(Player player) {
		return player.getAttachedOrElse(HEAT, WARM);
	}

	public static void warm(Player player, float by) {
		player.setAttached(HEAT, Mth.clamp(heat(player) + by, 0, WARM));
	}

	static void giveMetal(Player player, int count) {
		if (count > 0) {
			player.getInventory().placeItemBackInInventory(new ItemStack(MagusItems.RAW_KILNSTEEL, count), net.minecraft.util.Prediction.SERVER_ONLY);
		}
	}

	// ------------------------------------------------------------------ the one in the crater

	/** Whoever is in there now, asleep or otherwise. */
	public static FirstTryEntity first() {
		return first == null || first.isRemoved() ? null : first;
	}

	private static boolean tank(Player player, Level level, BlockPos pos) {
		if (!(player instanceof ServerPlayer) || player.isSpectator() || !here(level) || !(level instanceof ServerLevel server) || first() == null || !(server.getChunkSource().getGenerator() instanceof KilnGenerator ground)) {
			return false;
		}
		for (int i = 0; i < KilnArena.TANKS; i++) {
			Vec3 tank = KilnArena.tank(ground.mould(), i);
			if (Math.abs(pos.getX() + 0.5 - tank.x) <= 2.5 && Math.abs(pos.getZ() + 0.5 - tank.z) <= 2.5 && pos.getY() >= Volcano.ARENA) {
				if (!first.tank(i) && first.refilling(i) > 0 && first.refilling(i) < 20 * 38) {
					((ServerPlayer) player).sendOverlayMessage(Component.translatable("hint.projectmagus.first_try.empty", Mth.ceil(first.refilling(i) / 20F)).withColor(0x9AD0FF));
				}
				return true;
			}
		}
		return false;
	}

	/** Puts him back where she left him, if there is anybody around to see it. */
	private static void mend(ServerLevel kiln, KilnGenerator ground) {
		if (kiln.getGameTime() % 20 != 0 || first() != null || kiln.getGameTime() < again) {
			return;
		}
		Volcano mould = ground.mould();
		for (ServerPlayer player : kiln.players()) {
			if (mould.from(player.getX(), player.getZ()) < 110 && kiln.isLoaded(mould.centre())) {
				place(kiln, mould);
				return;
			}
		}
	}

	private static FirstTryEntity place(ServerLevel kiln, Volcano mould) {
		for (FirstTryEntity stray : kiln.getEntitiesOfClass(FirstTryEntity.class, new AABB(mould.centre()).inflate(60))) {
			stray.discard();
		}
		first = MagusEntities.FIRST_TRY.create(kiln, EntitySpawnReason.EVENT);
		first.settle(mould);
		kiln.addFreshEntity(first);
		// Something to pull.
		for (int i = 0; i < KilnArena.TANKS; i++) {
			BlockPos under = BlockPos.containing(KilnArena.tank(mould, i));
			for (int up = 2; up < 5; up++) {
				if (kiln.isLoaded(under) && kiln.getBlockState(under.above(up)).isAir()) {
					kiln.setBlockAndUpdate(under.above(up), Blocks.IRON_CHAIN.defaultBlockState());
				}
			}
		}
		return first;
	}

	/** He is in bits. It won't be for ever: whoever keeps doing it does very tidy work. */
	public static void beaten(FirstTryEntity him) {
		if (him == first) {
			first = null;
			again = him.level().getGameTime() + MENDED;
		}
	}

	/** @return whether this is the first time, in which case they get the thing that only happens once */
	public static boolean seal(ServerPlayer player) {
		return !Boolean.TRUE.equals(player.setAttached(SEALED, true));
	}

	/** Whether the Cinderkin have decided that somebody is all right. */
	public static boolean trusted(Player player) {
		return player.getAttachedOrElse(SEALED, false);
	}

	/** Straight to the bottom of the stairs, with him in front of you, whatever state he was in. */
	public static boolean visit(ServerPlayer player) {
		ServerLevel kiln = player.level().getServer().getLevel(LEVEL);
		if (kiln == null || Hell.of(player) != null || PrivateLevel.is(player.level()) || SpellEngine.state(player).inArena || !here(player.level()) && !enter(player) || !(kiln.getChunkSource().getGenerator() instanceof KilnGenerator ground)) {
			return false;
		}
		Volcano mould = ground.mould();
		Vec3 to = new Vec3(mould.x() + 0.5, Volcano.ARENA, mould.z() + 0.5).add(mould.ahead().scale(22));
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				kiln.getChunk((mould.x() >> 4) + x, (mould.z() >> 4) + z);
			}
		}
		player.teleportTo(kiln, to.x, to.y, to.z, Set.of(), (float) Math.toDegrees(Math.atan2(mould.ahead().x, -mould.ahead().z)), -6, true);
		player.resetFallDistance();
		again = 0;
		if (first() == null) {
			place(kiln, mould);
		}
		return true;
	}

	// ------------------------------------------------------------------ getting there

	/** Somebody has held a grimoire up to a furnace. @return whether it took any notice */
	public static boolean knock(ServerPlayer player, BlockPos pos, BlockState state) {
		if (!state.is(Blocks.BLAST_FURNACE) || here(player.level())) {
			return false;
		}
		if (!state.getValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.kiln.unlit").withStyle(ChatFormatting.GOLD));
			return true;
		}
		if (Hell.of(player) != null || PrivateLevel.is(player.level()) || SpellEngine.state(player).inArena || OPENINGS.containsKey(player.getUUID())) {
			return true;
		}
		OPENINGS.put(player.getUUID(), new Opening(pos, player.position(), new int[1]));
		Vec3 out = Vec3.atLowerCornerOf(state.getValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING).getUnitVec3i());
		MagusNetworking.effect(player.level(), FxKind.KILN, player, Vec3.atCenterOf(pos).add(out.scale(0.52)), out, 7);
		MagusSounds.play(player.level(), player.position(), MagusSounds.KILN_OPEN, 2, 1);
		return true;
	}

	public static boolean enter(ServerPlayer player) {
		ServerLevel kiln = player.level().getServer().getLevel(LEVEL);
		if (kiln == null || here(player.level())) {
			return false;
		}
		player.setAttached(BACK, new Way(player.level().dimension().identifier().toString(), player.position(), player.getYRot()));
		player.stopRiding();
		boolean known = found(player);
		Vec3 to = known ? KilnForge.doorstep() : KilnForge.ARRIVAL;
		// Facing the Forge, or the way that the first waystation is.
		BlockPos way = known ? KilnForge.site() : KilnGenerator.first();
		float yaw = (float) (Mth.atan2(way.getZ() - to.z, way.getX() - to.x) * Mth.RAD_TO_DEG) - 90;
		player.setAttached(SITE, KilnForge.site());
		player.teleportTo(kiln, to.x, to.y, to.z, Set.of(), yaw, -4, true);
		player.resetFallDistance();
		player.setAttached(HEAT, WARM);
		MagusSounds.play(kiln, player.position(), MagusSounds.KILN_OPEN, 1.5F, 1.2F);
		player.sendSystemMessage(Component.translatable("message.projectmagus.kiln.arrive").withColor(0xFFB060));
		if (!known) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.kiln.look").withStyle(ChatFormatting.GRAY));
		}
		return true;
	}

	public static boolean leave(ServerPlayer player) {
		if (!here(player.level())) {
			return false;
		}
		Way way = player.removeAttached(BACK);
		ServerLevel home = way == null ? null : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(way.dimension)));
		player.stopRiding();
		MagusSounds.play(player.level(), player.position(), MagusSounds.KILN_OPEN, 1.5F, 0.9F);
		if (home == null) {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
		} else {
			player.teleportTo(home, way.position.x, way.position.y, way.position.z, Set.of(), way.yaw, 0, true);
		}
		player.removeAttached(HEAT);
		player.setTicksFrozen(0);
		player.resetFallDistance();
		return true;
	}

	// ------------------------------------------------------------------ being there

	private static MinecraftServer fitted;
	private static final Set<BlockPos> FITTED = new java.util.HashSet<>();

	/** The machinery takes up as much room as it looks as if it does, the first time that anybody comes near it. */
	private static void fit(ServerLevel kiln) {
		if (kiln.getGameTime() % 20 != 7) {
			return;
		}
		if (fitted != kiln.getServer()) {
			fitted = kiln.getServer();
			FITTED.clear();
		}
		for (int side = 0; side < KilnForge.SIDES; side++) {
			for (StationBlock.Kind kind : StationBlock.Kind.ALL) {
				BlockPos at = KilnForge.station(side, kind);
				if (!FITTED.contains(at) && kiln.isLoaded(at) && kiln.players().stream().anyMatch(player -> player.blockPosition().closerThan(at, 40))) {
					FITTED.add(at);
					StationBlock.fit(kiln, at);
				}
			}
		}
	}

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
		ServerLevel kiln = server.getLevel(LEVEL);
		if (kiln == null) {
			return;
		}
		if (!kiln.players().isEmpty() && kiln.getChunkSource().getGenerator() instanceof KilnGenerator ground) {
			Volcanoes.tick(kiln, ground);
			mend(kiln, ground);
			fit(kiln);
		}
		for (ServerPlayer player : List.copyOf(kiln.players())) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			if (!player.isCreative()) {
				cool(kiln, player);
			}
			if (player.tickCount % 10 == 0) {
				if (!KilnForge.site().equals(player.getAttached(SITE))) {
					player.setAttached(SITE, KilnForge.site());
				}
				if (!found(player) && KilnForge.inside(player.position())) {
					player.setAttached(FOUND, true);
					MagusSounds.play(kiln, player.position(), MagusSounds.VOW_SWORN, 2, 0.7F);
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(12, 60, 24));
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable("message.projectmagus.kiln.found.sub").withColor(0xFFD8A0)));
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.translatable("message.projectmagus.kiln.found").withColor(0xFF9A40)));
					player.sendSystemMessage(Component.translatable("message.projectmagus.kiln.how").withStyle(ChatFormatting.GRAY));
				}
			}
			if (kiln.getGameTime() % 50 == 0) {
				for (int i = 0; i < 6 && !populate(kiln, player); i++) {
					// Most places are lava, or the side of something.
				}
			}
		}
	}

	/** How much warmer somewhere is than it ought to be. */
	private static float warmth(ServerLevel level, Vec3 at) {
		if (KilnForge.inside(at)) {
			return 2;
		}
		if (first() != null && !first.asleep() && first.distanceToSqr(at) < 60 * 60) {
			return 1; // it isn't the cold that is going to be the problem
		}
		float most = level.getEntitiesOfClass(flopfleee.projectmagus.entity.KilnBeast.class, new AABB(at, at).inflate(5), beast -> beast.big).isEmpty() ? 0 : 1.2F;
		BlockPos feet = BlockPos.containing(at);
		for (BlockPos near : BlockPos.betweenClosed(feet.offset(-4, -3, -4), feet.offset(4, 2, 4))) {
			BlockState state = level.getBlockState(near);
			if (state.is(Blocks.LAVA) || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) || state.is(Blocks.MAGMA_BLOCK)) {
				double far = Math.sqrt(near.distToCenterSqr(at));
				most = Math.max(most, (float) ((state.is(Blocks.MAGMA_BLOCK) ? 0.5 : 1) * Mth.clamp(1.5 - far / 4, 0, 1)));
			}
		}
		return most;
	}

	private static void cool(ServerLevel level, ServerPlayer player) {
		if (player.tickCount % 5 != 0) {
			return;
		}
		float was = heat(player);
		float by = warmth(level, player.position());
		float less = School.of(player) == School.CINDER ? 0.6F : 1;
		float now = Mth.clamp(was + 5 * (by > 0.05F ? by * 0.35F : -COOLING * less), 0, WARM);
		if (now != was) {
			player.setAttached(HEAT, now);
		}
		if (now > 0) {
			return;
		}
		player.setTicksFrozen(Math.min(200, player.getTicksFrozen() + 20));
		if (player.tickCount % 40 == 0) {
			player.hurtServer(level, level.damageSources().freeze(), 1);
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.kiln.cold").withColor(0x9AD0FF));
		}
	}

	/** Casting keeps you warm, and casting fire does it properly. */
	public static void cast(LivingEntity caster, Spell spell) {
		if (caster instanceof Player player && here(player.level())) {
			warm(player, School.CINDER.spells.contains(spell) ? 14 : 5);
		}
	}

	/** Nothing wanders in on the Forge, or on whoever has only just come through the door. */
	private static boolean quiet(double x, double z) {
		BlockPos site = KilnForge.site();
		if (first() != null && Math.hypot(x - first.getX(), z - first.getZ()) < Volcano.Size.MOULD.mouth + 8) {
			return true;
		}
		return Math.hypot(x - site.getX(), z - site.getZ()) < KilnForge.PROTECTED + 6 || Math.hypot(x, z) < 26;
	}

	/** Keeps it lived in, near whoever is out there. @return whether there is no need to try again just now */
	private static boolean populate(ServerLevel level, ServerPlayer player) {
		var random = level.getRandom();
		AABB all = new AABB(player.position(), player.position()).inflate(64);
		int hostile = level.getEntitiesOfClass(KilnMob.class, all).size() + level.getEntitiesOfClass(CinderMage.class, all).size();
		int tame = level.getEntitiesOfClass(KilnBeast.class, all).size();
		boolean peaceful = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		// Whatever belongs somewhere turns up there.
		if (!peaceful && hostile < CROWD + 5 && level.getChunkSource().getGenerator() instanceof KilnGenerator ground) {
			for (KilnPlace place : ground.around(player.getBlockX(), player.getBlockZ(), 52)) {
				Vec3 at = new Vec3(place.x() + 0.5, place.floor(), place.z() + 0.5);
				if (!place.kind().folk.isEmpty()) {
					if (settle(level, player, place, at)) {
						return true;
					}
					continue;
				}
				boolean hounds = place.kind() == KilnPlace.Kind.KENNEL;
				int there = level.getEntitiesOfClass(KilnMob.class, new AABB(at, at).inflate(18, 10, 18), mob -> mob.hound == hounds).size();
				int want = hounds ? 4 : 2;
				if (there < want && player.position().distanceTo(at) > 14 && level.getGameTime() - RESTED.getOrDefault(place, -100000L) > 20 * 60 * 4) {
					double a = random.nextDouble() * Math.PI * 2;
					double far = hounds ? random.nextDouble() * 4 : 9 + random.nextDouble() * 3;
					spawn(level, hounds ? MagusEntities.SLAG_HOUND : MagusEntities.UNFINISHED, BlockPos.containing(at.add(Math.cos(a) * far, 0, Math.sin(a) * far)));
					if (there == want - 1) {
						RESTED.put(place, level.getGameTime());
					}
					return true;
				}
			}
		}
		boolean kind = random.nextFloat() < 0.45F;
		if (kind || peaceful ? tame >= CROWD : hostile >= CROWD) {
			return true;
		}
		float a = random.nextFloat() * Mth.TWO_PI;
		float far = 22 + random.nextFloat() * 26;
		int x = Mth.floor(player.getX() + Mth.cos(a) * far);
		int z = Mth.floor(player.getZ() + Mth.sin(a) * far);
		if (quiet(x, z) || !level.isLoaded(new BlockPos(x, 64, z))) {
			return false;
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		BlockPos at = new BlockPos(x, y, z);
		if (player.getY() - y > 60 || y - player.getY() > 24 || !level.getFluidState(at.below()).isEmpty() || level.getBlockState(at.below()).is(Blocks.MAGMA_BLOCK) || !level.getBlockState(at.below()).isSolid()) {
			return false;
		}
		if (kind || peaceful) {
			boolean big = random.nextFloat() < 0.4F;
			boolean any = false;
			for (int i = 0; i < (big ? 1 + random.nextInt(2) : 2 + random.nextInt(3)); i++) {
				any |= spawn(level, big ? MagusEntities.KILNBACK : MagusEntities.ASHLING, at.offset(i * (big ? 3 : 1), 0, i % 2));
			}
			return any;
		}
		boolean hounds = random.nextFloat() < 0.6F;
		boolean any = false;
		for (int i = 0; i < (hounds ? 2 : 1); i++) {
			any |= spawn(level, hounds ? MagusEntities.SLAG_HOUND : MagusEntities.UNFINISHED, at.offset(i, 0, 0));
		}
		return any;
	}

	private static final List<net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob>> FOLK = List.of(MagusEntities.CINDER_ACOLYTE, MagusEntities.CINDER_WARDEN, MagusEntities.CINDERWRIGHT, MagusEntities.SLAG_HOUND, MagusEntities.UNFINISHED);

	/** Puts back whoever is missing from somewhere, one at a time. @return whether anybody was */
	private static boolean settle(ServerLevel level, ServerPlayer player, KilnPlace place, Vec3 middle) {
		if (player.position().distanceTo(middle) < 15 || level.getGameTime() - RESTED.getOrDefault(place, -100000L) < 20 * 60 * 5) {
			return false;
		}
		List<KilnPlace.Spot> folk = place.kind().folk;
		int[] there = new int[FOLK.size()];
		for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(middle, middle).inflate(22, 32, 22))) {
			int who = FOLK.indexOf(mob.getType());
			if (who >= 0) {
				there[who]++;
			}
		}
		for (int i = 0; i < folk.size(); i++) {
			KilnPlace.Spot spot = folk.get(i);
			if (there[spot.who()]-- > 0) {
				continue;
			}
			Vec3 to = place.spot(spot.u(), spot.up(), spot.v());
			var mob = FOLK.get(spot.who()).create(level, EntitySpawnReason.STRUCTURE);
			mob.snapTo(to.x, to.y, to.z, level.getRandom().nextFloat() * 360, 0);
			mob.setHomeTo(BlockPos.containing(to), spot.up() > 3 ? 5 : 14);
			boolean came = level.noCollision(mob) && level.addFreshEntity(mob);
			if (i == folk.size() - 1) {
				RESTED.put(place, level.getGameTime());
			}
			if (came) {
				return true;
			}
		}
		return false;
	}

	/** When each place was last full. It stays empty for a while once it has been cleared out. */
	private static final Map<KilnPlace, Long> RESTED = new HashMap<>();

	private static boolean spawn(ServerLevel level, net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type, BlockPos at) {
		var mob = type.create(level, EntitySpawnReason.NATURAL);
		mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
		return level.noCollision(mob) && level.addFreshEntity(mob);
	}
}
