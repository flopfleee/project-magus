package flopfleee.projectmagus.kiln;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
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
	public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ProjectMagus.id("kiln"));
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
	private static final Map<UUID, Opening> OPENINGS = new HashMap<>();

	private Kiln() {
	}

	public static void init() {
		Work.init();
		KilnGenerator.init();
		ServerTickEvents.END_SERVER_TICK.register(Kiln::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> OPENINGS.clear());
		// Her floors are warm, but they were made to be stood on.
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !source.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR) || !hers(entity.level(), entity.blockPosition()));
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, block) -> player.isCreative() || !hers(level, pos));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> !player.isCreative() && hers(level, hit.getBlockPos().relative(hit.getDirection())) && (player.getItemInHand(hand).getItem() instanceof BlockItem || player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BucketItem || player.getItemInHand(hand).is(net.minecraft.world.item.Items.FLINT_AND_STEEL)) ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	public static boolean here(Level level) {
		return level.dimension() == LEVEL;
	}

	/** Whether it is part of the Forge, which has lasted this long because nobody is allowed to touch it. */
	public static boolean hers(Level level, BlockPos pos) {
		return here(level) && pos.getX() * (long) pos.getX() + pos.getZ() * (long) pos.getZ() < (long) KilnForge.PROTECTED * KilnForge.PROTECTED;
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
		player.teleportTo(kiln, KilnForge.ARRIVAL.x, KilnForge.ARRIVAL.y, KilnForge.ARRIVAL.z, Set.of(), 180, -4, true);
		player.resetFallDistance();
		player.setAttached(HEAT, WARM);
		MagusSounds.play(kiln, player.position(), MagusSounds.KILN_OPEN, 1.5F, 1.2F);
		player.sendSystemMessage(Component.translatable("message.projectmagus.kiln.arrive").withColor(0xFFB060));
		if (player.getInventory().countItem(MagusItems.TONGS) == 0) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.kiln.how").withStyle(ChatFormatting.GRAY));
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
		for (ServerPlayer player : List.copyOf(kiln.players())) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			if (!player.isCreative()) {
				cool(kiln, player);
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
		float most = 0;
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

	/** Keeps a few things about, near whoever is out there, and never near the Forge. */
	private static boolean populate(ServerLevel level, ServerPlayer player) {
		if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL || player.position().horizontalDistance() < KilnForge.PROTECTED + 4) {
			return false;
		}
		var random = level.getRandom();
		if (level.getEntitiesOfClass(KilnMob.class, new AABB(player.position(), player.position()).inflate(56)).size() >= CROWD) {
			return true;
		}
		float a = random.nextFloat() * Mth.TWO_PI;
		float far = 24 + random.nextFloat() * 18;
		int x = Mth.floor(player.getX() + Mth.cos(a) * far);
		int z = Mth.floor(player.getZ() + Mth.sin(a) * far);
		if (Math.sqrt(x * (double) x + z * (double) z) < KilnForge.PROTECTED + 6 || !level.isLoaded(new BlockPos(x, 64, z))) {
			return false;
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		BlockPos at = new BlockPos(x, y, z);
		if (player.getY() - y > 60 || y - player.getY() > 24 || !level.getFluidState(at.below()).isEmpty() || level.getBlockState(at.below()).is(Blocks.MAGMA_BLOCK) || !level.getBlockState(at.below()).isSolid()) {
			return false;
		}
		boolean any = false;
		boolean hounds = random.nextFloat() < 0.6F;
		for (int i = 0; i < (hounds ? 2 : 1); i++) {
			KilnMob mob = (hounds ? MagusEntities.SLAG_HOUND : MagusEntities.UNFINISHED).create(level, EntitySpawnReason.NATURAL);
			mob.snapTo(x + 0.5 + i, y, z + 0.5, random.nextFloat() * 360, 0);
			if (level.noCollision(mob)) {
				level.addFreshEntity(mob);
				any = true;
			}
		}
		return any;
	}
}
