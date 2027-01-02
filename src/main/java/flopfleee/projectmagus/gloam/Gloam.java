package flopfleee.projectmagus.gloam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.DuskMob;
import flopfleee.projectmagus.entity.GloamBeast;
import flopfleee.projectmagus.entity.KindVayleEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.hell.PrivateLevel;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.ArrayList;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Vayle's realm. Nobody in it minds you being there, so long as they don't notice. */
public final class Gloam {
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ProjectMagus.id("vayles_gloaming"));
	public static final int OPENING = 50;
	/** How much of somebody has to have been noticed before anybody comes. */
	public static final float SEEN = 100;
	private static final int CROWD = 7;
	/** From just before the sun touches the ground until the sky has gone out. */
	private static final int DUSK = 11600, NIGHT = 13900;

	private record Way(String dimension, Vec3 position, float yaw) {
		static final Codec<Way> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("dimension").forGetter(Way::dimension), Vec3.CODEC.fieldOf("position").forGetter(Way::position), Codec.FLOAT.fieldOf("yaw").forGetter(Way::yaw)).apply(i, Way::new));
	}

	private record Opening(Vec3 from, int[] ticks) {
	}

	private static final AttachmentType<Way> BACK = AttachmentRegistry.<Way>builder().persistent(Way.CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("gloam_way_back"));
	private static final AttachmentType<Float> NOTICE = AttachmentRegistry.<Float>builder().syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("gloam_notice"));
	private static final AttachmentType<BlockPos> SITE = AttachmentRegistry.<BlockPos>builder().syncWith(BlockPos.STREAM_CODEC.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("gloam_site"));
	private static final AttachmentType<Boolean> FOUND = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("gloam_found"));
	private static final AttachmentType<Boolean> SEALED = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("gloam_sealed"));
	private static final Map<UUID, Opening> OPENINGS = new HashMap<>();
	private static final Map<GloamPlace, Long> RESTED = new HashMap<>();
	private static final int MENDED = 20 * 60 * 20;
	private static KindVayleEntity vayle;
	private static long again;

	private Gloam() {
	}

	public static void init() {
		GloamGenerator.init();
		Hunt.init();
		Bounty.init();
		ServerTickEvents.END_SERVER_TICK.register(Gloam::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			OPENINGS.clear();
			RESTED.clear();
			vayle = null;
			again = 0;
		});
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, block) -> player.isCreative() || !hers(level, pos));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack held = player.getItemInHand(hand);
			if (!player.isCreative() && hers(level, hit.getBlockPos().relative(hit.getDirection())) && (held.getItem() instanceof BlockItem || held.getItem() instanceof BucketItem || held.is(Items.FLINT_AND_STEEL)) && !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof GloamStation) && !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof GloamBlocks.Lantern)) {
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
		// Any sort of blow lights one. Nobody should have to put a sword away first.
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
			if (level instanceof ServerLevel server && here(level) && level.getBlockState(pos).getBlock() instanceof GloamBlocks.Lantern) {
				GloamBlocks.Lantern.light(server, pos);
			}
			return InteractionResult.PASS;
		});
	}

	public static boolean here(Level level) {
		return level.dimension() == LEVEL;
	}

	public static boolean hers(Level level, BlockPos pos) {
		if (!here(level) || pos.getY() < GloamLand.FLOOR - 8) {
			return false;
		}
		BlockPos lodge = GloamLand.lodge(), glade = GloamLand.glade();
		return Math.hypot(pos.getX() - lodge.getX(), pos.getZ() - lodge.getZ()) < GloamLand.LODGE + 2 || Math.hypot(pos.getX() - glade.getX(), pos.getZ() - glade.getZ()) < GloamLand.GLADE || Math.hypot(pos.getX(), pos.getZ()) < GloamLand.DOOR;
	}

	public static boolean found(Player player) {
		return player.getAttachedOrElse(FOUND, false);
	}

	/** Whether she has let them go once already. */
	public static boolean trusted(Player player) {
		return player.getAttachedOrElse(SEALED, false);
	}

	public static boolean seal(ServerPlayer player) {
		return !Boolean.TRUE.equals(player.setAttached(SEALED, true));
	}

	public static BlockPos site(Player player) {
		return player.getAttached(SITE);
	}

	// ------------------------------------------------------------------ getting there

	/** Somebody has held a grimoire up to a dark oak. @return whether it took any notice */
	public static boolean knock(ServerPlayer player, BlockPos pos, BlockState state) {
		if (!oak(state) || here(player.level()) || !player.level().dimensionType().hasSkyLight()) {
			return false;
		}
		if (!player.isCreative() && !Kiln.trusted(player)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.gloam.seal").withColor(0xB8A8E8));
			return true;
		}
		long time = Math.floorMod(player.level().getOverworldClockTime(), 24000L);
		if (time < DUSK || time > NIGHT) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.gloam.dusk").withColor(0xB8A8E8));
			return true;
		}
		if (Hell.of(player) != null || PrivateLevel.is(player.level()) || SpellEngine.state(player).inArena || OPENINGS.containsKey(player.getUUID())) {
			return true;
		}
		OPENINGS.put(player.getUUID(), new Opening(player.position(), new int[1]));
		Vec3 out = player.getEyePosition().subtract(Vec3.atCenterOf(pos)).multiply(1, 0, 1).normalize();
		MagusNetworking.effect(player.level(), FxKind.GLOAM, player, Vec3.atCenterOf(pos).add(out.scale(0.75)), out, 5);
		MagusSounds.play(player.level(), player.position(), MagusSounds.GLOAM_OPEN, 2, 1);
		return true;
	}

	public static boolean enter(ServerPlayer player) {
		ServerLevel gloam = player.level().getServer().getLevel(LEVEL);
		if (gloam == null || here(player.level())) {
			return false;
		}
		player.setAttached(BACK, new Way(player.level().dimension().identifier().toString(), player.position(), player.getYRot()));
		player.stopRiding();
		boolean known = found(player);
		Vec3 to = known ? GloamLand.doorstep() : GloamLand.ARRIVAL;
		BlockPos way = known ? GloamLand.lodge() : GloamGenerator.first();
		float yaw = (float) (Mth.atan2(way.getZ() - to.z, way.getX() - to.x) * Mth.RAD_TO_DEG) - 90;
		player.setAttached(SITE, GloamLand.lodge());
		player.setAttached(NOTICE, 0F);
		player.teleportTo(gloam, to.x, to.y, to.z, Set.of(), yaw, -4, true);
		player.resetFallDistance();
		MagusSounds.play(gloam, player.position(), MagusSounds.GLOAM_OPEN, 1.5F, 1.2F);
		player.sendSystemMessage(Component.translatable("message.projectmagus.gloam.arrive").withColor(0xC8B8FF));
		if (!known) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.gloam.look").withStyle(ChatFormatting.GRAY));
		}
		return true;
	}

	public static boolean leave(ServerPlayer player) {
		if (!here(player.level())) {
			return false;
		}
		if (vayle() != null && vayle.holds(player)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.vayle.stay").withColor(0xFFC8E8));
			return false;
		}
		Way way = player.removeAttached(BACK);
		ServerLevel home = way == null ? null : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(way.dimension)));
		player.stopRiding();
		Hunt.lost(player);
		MagusSounds.play(player.level(), player.position(), MagusSounds.GLOAM_OPEN, 1.5F, 0.9F);
		if (home == null) {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
		} else {
			player.teleportTo(home, way.position.x, way.position.y, way.position.z, Set.of(), way.yaw, 0, true);
		}
		player.removeAttached(NOTICE);
		KindVayleEntity.wake(player, 100);
		player.resetFallDistance();
		return true;
	}

	// ------------------------------------------------------------------ being noticed

	public static float notice(Player player) {
		return player.getAttachedOrElse(NOTICE, 0F);
	}

	public static void stir(Player player, float by) {
		float was = notice(player), now = Mth.clamp(was + by, 0, SEEN);
		if (was != now) {
			player.setAttached(NOTICE, now);
		}
	}

	/** Magic can be heard a long way off, and fire can be seen further than that. */
	public static void cast(LivingEntity caster, Spell spell) {
		if (caster instanceof Player player && here(player.level()) && !safe(player)) {
			stir(player, School.CINDER.spells.contains(spell) ? 13 : School.SHADOW.spells.contains(spell) ? 1 : 5 + spell.tier.ordinal() * 2);
		}
	}

	/** Whether somebody is where nothing out there would follow them. */
	public static boolean safe(Player player) {
		return GloamLand.indoors(player.position()) || vayle() != null && vayle.holds(player) || Math.hypot(player.getX(), player.getZ()) < GloamLand.DOOR;
	}

	private static boolean glows(ItemStack stack) {
		return stack.is(MagusItems.EVEREMBER) || stack.is(Items.LAVA_BUCKET) || stack.getItem() instanceof BlockItem block && block.getBlock().defaultBlockState().getLightEmission() > 6;
	}

	/** Whether anybody would see them if they were looking straight at them. */
	public static boolean hidden(LivingEntity who) {
		BlockState at = who.level().getBlockState(who.blockPosition());
		return at.is(MagusBlocks.HUSHFERN) || who.isInWater() && who.isShiftKeyDown();
	}

	private static void listen(ServerLevel level, ServerPlayer player) {
		if (safe(player)) {
			stir(player, -6);
			return;
		}
		double going = player.getKnownMovement().horizontalDistance();
		float by = -0.9F;
		if (glows(player.getMainHandItem()) || glows(player.getOffhandItem())) {
			by += 2.6F;
		}
		if (player.isOnFire()) {
			by += 5;
		}
		if (player.isSprinting()) {
			by += 2;
		} else if (going < 0.02) {
			by -= 1.1F;
		}
		if (level.getBrightness(LightLayer.BLOCK, BlockPos.containing(player.getEyePosition())) > 9) {
			by += 1.1F;
		}
		if (player.isShiftKeyDown()) {
			by -= 1.3F;
		}
		if (player.isInWater()) {
			by -= 2.5F;
		}
		if (hidden(player)) {
			by -= 4.5F;
		}
		stir(player, by > 0 ? by * flopfleee.projectmagus.gear.Knacks.seen(player) * (flopfleee.projectmagus.item.Meal.has(player, flopfleee.projectmagus.item.Meal.CAKE) ? 0.7F : 1) : by);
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
		ServerLevel gloam = server.getLevel(LEVEL);
		if (gloam == null || gloam.players().isEmpty()) {
			return;
		}
		mend(gloam);
		fit(gloam);
		Tracks.tick(gloam);
		for (ServerPlayer player : List.copyOf(gloam.players())) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			if (player.tickCount % 10 == 0) {
				if (KindVayleEntity.drowsy(player) > 0 && (vayle() == null || !vayle.holds(player))) {
					KindVayleEntity.wake(player, 6);
				}
				if (!player.isCreative()) {
					listen(gloam, player);
				}
				if (!GloamLand.lodge().equals(player.getAttached(SITE))) {
					player.setAttached(SITE, GloamLand.lodge());
				}
				if (!found(player) && GloamLand.indoors(player.position())) {
					player.setAttached(FOUND, true);
					MagusSounds.play(gloam, player.position(), MagusSounds.VOW_SWORN, 2, 0.7F);
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(12, 60, 24));
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(Component.translatable("message.projectmagus.gloam.found.sub").withColor(0xD8D0FF)));
					player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.translatable("message.projectmagus.gloam.found").withColor(0xA898FF)));
					player.sendSystemMessage(Component.translatable("message.projectmagus.gloam.how").withStyle(ChatFormatting.GRAY));
				}
			}
			Hunt.tick(gloam, player);
			if (gloam.getGameTime() % 200 == 20) {
				flopfleee.projectmagus.entity.WhaleEntity.wander(gloam, player);
			}
			if (gloam.getGameTime() % 50 == 0) {
				for (int i = 0; i < 6 && !populate(gloam, player); i++) {
					// Trees, mostly.
				}
			}
		}
	}

	static boolean quiet(double x, double z) {
		BlockPos lodge = GloamLand.lodge(), glade = GloamLand.glade();
		return Math.hypot(x - lodge.getX(), z - lodge.getZ()) < GloamLand.LODGE + 8 || Math.hypot(x - glade.getX(), z - glade.getZ()) < GloamLand.GLADE + 8 || Math.hypot(x, z) < 28;
	}

	/** Somewhere on the ground that something could stand, or null. */
	static BlockPos footing(ServerLevel level, int x, int z) {
		if (!level.isLoaded(new BlockPos(x, 64, z)) || !(level.getChunkSource().getGenerator() instanceof GloamGenerator ground)) {
			return null;
		}
		// Not the top of whatever tree happens to be there.
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, ground.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE, level, level.getChunkSource().randomState()) + 1, z);
		for (int i = 0; i < 4; i++) {
			if (level.getBlockState(at.below()).isSolid() && level.getFluidState(at).isEmpty() && level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
				return at.immutable();
			}
			at.move(0, -1, 0);
		}
		return null;
	}

	private static List<EntityType<? extends Mob>> folk() {
		return List.of(MagusEntities.HUSHED_CUB, MagusEntities.HUSHED_STALKER, MagusEntities.HUSHED_SEER, MagusEntities.DUSK_HOUND, MagusEntities.NIGHTMARE, MagusEntities.MOON_MOTH);
	}

	private static boolean populate(ServerLevel level, ServerPlayer player) {
		var random = level.getRandom();
		boolean peaceful = level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL;
		if (level.getChunkSource().getGenerator() instanceof GloamGenerator ground && !peaceful) {
			for (GloamPlace place : ground.around(player.getBlockX(), player.getBlockZ(), 60)) {
				if (settle(level, player, place)) {
					return true;
				}
			}
		}
		AABB all = new AABB(player.position(), player.position()).inflate(64);
		int hostile = level.getEntitiesOfClass(DuskMob.class, all).size(), tame = level.getEntitiesOfClass(GloamBeast.class, all).size();
		boolean kind = random.nextFloat() < 0.4F;
		if (kind || peaceful ? tame >= 4 : hostile >= CROWD) {
			return true;
		}
		float a = random.nextFloat() * Mth.TWO_PI, far = 24 + random.nextFloat() * 22;
		int x = Mth.floor(player.getX() + Mth.cos(a) * far), z = Mth.floor(player.getZ() + Mth.sin(a) * far);
		BlockPos at = quiet(x, z) ? null : footing(level, x, z);
		if (at == null) {
			return false;
		}
		if (kind || peaceful) {
			return spawn(level, MagusEntities.MOON_MOTH, at.above(3), null) != null;
		}
		if (random.nextFloat() < 0.35F) {
			return spawn(level, MagusEntities.NIGHTMARE, at, null) != null;
		}
		boolean any = false;
		for (int i = 0; i < 2 + random.nextInt(2); i++) {
			any |= spawn(level, MagusEntities.DUSK_HOUND, at.offset(i, 0, i % 2), null) != null;
		}
		return any;
	}

	private static boolean settle(ServerLevel level, ServerPlayer player, GloamPlace place) {
		Vec3 middle = new Vec3(place.x() + 0.5, place.floor(), place.z() + 0.5);
		if (player.position().distanceTo(middle) < place.kind().wide + 2 || level.getGameTime() - RESTED.getOrDefault(place, -100000L) < 20 * 60 * 5 || !level.isLoaded(BlockPos.containing(middle))) {
			return false;
		}
		var types = folk();
		int[] there = new int[types.size()];
		for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(middle, middle).inflate(place.kind().wide + 8, 40, place.kind().wide + 8))) {
			int who = types.indexOf(mob.getType());
			if (who >= 0) {
				there[who]++;
			}
		}
		List<GloamPlace.Spot> folk = place.kind().folk;
		for (int i = 0; i < folk.size(); i++) {
			GloamPlace.Spot spot = folk.get(i);
			if (there[spot.who()]-- > 0) {
				continue;
			}
			Vec3 to = place.spot(spot.u(), spot.up(), spot.v());
			if (!level.isLoaded(BlockPos.containing(to))) {
				return false;
			}
			Mob came = spawn(level, types.get(spot.who()), BlockPos.containing(to), spot.up() > 3 ? 5 : 13);
			if (i == folk.size() - 1) {
				RESTED.put(place, level.getGameTime());
			}
			if (came != null) {
				return true;
			}
		}
		return false;
	}

	static Mob spawn(ServerLevel level, EntityType<? extends Mob> type, BlockPos at, Integer home) {
		Mob mob = type.create(level, EntitySpawnReason.NATURAL);
		mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
		if (home != null) {
			mob.setHomeTo(at, home);
		}
		return level.noCollision(mob) && level.addFreshEntity(mob) ? mob : null;
	}

	// ------------------------------------------------------------------ her

	public static KindVayleEntity vayle() {
		return vayle == null || vayle.isRemoved() ? null : vayle;
	}

	private static MinecraftServer fitted;
	private static final Set<BlockPos> FITTED = new java.util.HashSet<>();

	/** Everything that is bigger than one block takes up the rest of them the first time that anybody comes near it. */
	private static void fit(ServerLevel gloam) {
		if (gloam.getGameTime() % 20 != 7) {
			return;
		}
		if (fitted != gloam.getServer()) {
			fitted = gloam.getServer();
			FITTED.clear();
		}
		BlockPos lodge = GloamLand.lodge();
		for (BlockPos at : List.of(GloamLand.ARCH, GloamSteads.loom(lodge), GloamSteads.basin(lodge))) {
			if (!FITTED.contains(at) && gloam.isLoaded(at) && gloam.players().stream().anyMatch(player -> player.blockPosition().closerThan(at, 40))) {
				FITTED.add(at);
				GloamStation.fit(gloam, at);
				if (at == GloamLand.ARCH) {
					GloamBlocks.Arch.fit(gloam, at);
				}
			}
		}
	}

	private static void mend(ServerLevel gloam) {
		if (gloam.getGameTime() % 20 != 0 || vayle() != null || gloam.getGameTime() < again) {
			return;
		}
		Vec3 seat = GloamLand.seat();
		for (ServerPlayer player : gloam.players()) {
			if (player.position().subtract(seat).horizontalDistance() < 90 && gloam.isLoaded(BlockPos.containing(seat))) {
				place(gloam);
				return;
			}
		}
	}

	private static void place(ServerLevel gloam) {
		for (KindVayleEntity stray : gloam.getEntitiesOfClass(KindVayleEntity.class, new AABB(GloamLand.glade()).inflate(70))) {
			stray.discard();
		}
		vayle = MagusEntities.KIND_VAYLE.create(gloam, EntitySpawnReason.EVENT);
		vayle.settle();
		gloam.addFreshEntity(vayle);
	}

	/** She has woken up, so there isn't anybody there. There will be again: it is a very old dream. */
	public static void beaten(KindVayleEntity her) {
		if (her == vayle) {
			vayle = null;
			again = her.level().getGameTime() + MENDED;
		}
	}

	public static boolean visit(ServerPlayer player) {
		ServerLevel gloam = player.level().getServer().getLevel(LEVEL);
		if (gloam == null || Hell.of(player) != null || PrivateLevel.is(player.level()) || SpellEngine.state(player).inArena || !here(player.level()) && !enter(player)) {
			return false;
		}
		BlockPos glade = GloamLand.glade();
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				gloam.getChunk((glade.getX() >> 4) + x, (glade.getZ() >> 4) + z);
			}
		}
		player.teleportTo(gloam, glade.getX() + 0.5, GloamLand.FLOOR, glade.getZ() + 27.5, Set.of(), 180, -4, true);
		player.resetFallDistance();
		again = 0;
		if (vayle() == null) {
			place(gloam);
		}
		return true;
	}

	/** To the Lodge, for anybody who is only trying something out. */
	public static boolean lodge(ServerPlayer player) {
		ServerLevel gloam = player.level().getServer().getLevel(LEVEL);
		if (gloam == null || !here(player.level()) && !enter(player)) {
			return false;
		}
		Vec3 to = GloamLand.doorstep();
		player.teleportTo(gloam, to.x, to.y, to.z, Set.of(), 180, 0, true);
		return true;
	}

	static List<ServerPlayer> awake(ServerLevel level) {
		List<ServerPlayer> all = new ArrayList<>();
		for (ServerPlayer player : level.players()) {
			if (player.isAlive() && !player.isSpectator()) {
				all.add(player);
			}
		}
		return all;
	}

	/** Whether one of the Hushed would have something to say about somebody. */
	public static boolean loud(Player player) {
		return !trusted(player) && !player.isCreative() && !player.isSpectator() && (notice(player) > 65 || glows(player.getMainHandItem()) && notice(player) > 20);
	}

	/** The sort of tree that she asks for. */
	public static boolean oak(BlockState state) {
		return state.is(Blocks.DARK_OAK_LOG) || state.is(Blocks.DARK_OAK_WOOD) || state.is(Blocks.STRIPPED_DARK_OAK_LOG) || state.is(Blocks.STRIPPED_DARK_OAK_WOOD);
	}
}
