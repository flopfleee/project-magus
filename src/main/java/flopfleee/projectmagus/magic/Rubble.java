package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What the heaviest spells do to the scenery. Only players break anything, never the computer's mages, and only where that
 * player could have broken it by hand, so spawn protection and claim mods still apply.
 */
public final class Rubble {
	/** Deepslate is 3. Obsidian and anything holding items stay put. */
	private static final float HARDEST = 3.1F;
	private static final int MOST_THROWN = 9;

	private Rubble() {
	}

	private static boolean allowed(LivingEntity caster) {
		return caster instanceof ServerPlayer player && MagusConfig.get().spellsBreakBlocks && player.mayBuild();
	}

	private static boolean breakable(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, float hardest) {
		float hardness = state.getDestroySpeed(level, pos);
		return !state.isAir() && state.getFluidState().isEmpty() && hardness >= 0 && hardness <= hardest && !state.hasBlockEntity()
				&& level.mayInteract(player, pos) && PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(level, player, pos, state, null);
	}

	/** Blows a rough bowl out of the ground, throwing some of it into the air. @return how many blocks went */
	public static int crater(LivingEntity caster, Vec3 centre, double radius, double lift) {
		if (!allowed(caster)) {
			return 0;
		}
		ServerPlayer player = (ServerPlayer) caster;
		ServerLevel level = player.level();
		int reach = (int) Math.ceil(radius);
		List<BlockPos> hit = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(centre).offset(-reach, -reach, -reach), BlockPos.containing(centre).offset(reach, reach, reach))) {
			double distance = Vec3.atCenterOf(pos).distanceTo(centre) + level.getRandom().nextFloat() * 0.7;
			if (distance <= radius && breakable(level, player, pos, level.getBlockState(pos), HARDEST)) {
				hit.add(pos.immutable());
			}
		}
		Collections.shuffle(hit, new Random(level.getRandom().nextLong()));
		int thrown = 0;
		for (BlockPos pos : hit) {
			BlockState state = level.getBlockState(pos);
			if (lift > 0 && thrown < MOST_THROWN && state.isCollisionShapeFullBlock(level, pos) && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
				FallingBlockEntity chunk = FallingBlockEntity.fall(level, pos, state);
				Vec3 out = Vec3.atCenterOf(pos).subtract(centre).multiply(1, 0, 1).normalize();
				chunk.setDeltaMovement(out.scale(0.15 + level.getRandom().nextFloat() * 0.2).add(0, lift * (0.6 + level.getRandom().nextFloat() * 0.6), 0));
				thrown++;
			} else {
				level.destroyBlock(pos, level.getRandom().nextInt(3) == 0, caster);
			}
		}
		return hit.size();
	}

	/** Smashes through whatever a flying thing is about to touch, leaving the floor its caster stands on. @return whether the way is clear now */
	public static boolean smash(LivingEntity caster, Vec3 centre, double radius, float hardest) {
		if (!allowed(caster)) {
			return false;
		}
		ServerPlayer player = (ServerPlayer) caster;
		ServerLevel level = player.level();
		boolean clear = true;
		int reach = (int) Math.ceil(radius);
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(centre).offset(-reach, -reach, -reach), BlockPos.containing(centre).offset(reach, reach, reach))) {
			if (Vec3.atCenterOf(pos).distanceTo(centre) > radius || pos.getY() < caster.getY() - 0.1) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (breakable(level, player, pos, state, hardest)) {
				level.destroyBlock(pos.immutable(), level.getRandom().nextInt(3) == 0, caster);
			} else if (!state.getCollisionShape(level, pos).isEmpty()) {
				clear = false;
			}
		}
		return clear;
	}

	/** Leaves patches of fire on the ground. */
	public static void scorch(LivingEntity caster, Vec3 centre, double radius, int patches) {
		if (!allowed(caster)) {
			return;
		}
		ServerPlayer player = (ServerPlayer) caster;
		ServerLevel level = player.level();
		for (int i = 0; i < patches; i++) {
			double angle = level.getRandom().nextFloat() * Math.PI * 2;
			double out = Math.sqrt(level.getRandom().nextFloat()) * radius;
			BlockPos pos = BlockPos.containing(SpellActions.ground(level, centre.add(Math.cos(angle) * out, 0.2, Math.sin(angle) * out), 3).add(0, 0.1, 0));
			if (level.getBlockState(pos).isAir() && level.mayInteract(player, pos)) {
				BlockState fire = BaseFireBlock.getState(level, pos);
				if (fire.canSurvive(level, pos)) {
					level.setBlock(pos, fire, Block.UPDATE_ALL);
				}
			}
		}
	}

	/** Whether this caster could knock this block out of the way with something enormous. */
	public static boolean yields(LivingEntity caster, BlockPos pos) {
		return allowed(caster) && breakable((ServerLevel) caster.level(), (ServerPlayer) caster, pos, caster.level().getBlockState(pos), CATACLYSM);
	}

	/** Ores and iron go too. Obsidian, and anything holding items, still stay put. */
	private static final float CATACLYSM = 5.5F;
	private static final int CARVING = 10;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS;

	/** A crater too big to make all at once. It opens outwards from the middle over a few ticks, and leaves what made it lying at the bottom. */
	public static final class Impact {
		private final ServerPlayer player;
		private final ServerLevel level;
		private final Vec3 centre;
		private final double radius;
		private final double depth;
		private final boolean moon;
		private final List<BlockPos> hole = new ArrayList<>();
		private final List<BlockPos> lining = new ArrayList<>();
		private int next;
		private int thrown;

		private Impact(ServerPlayer player, Vec3 centre, double radius, double depth, boolean moon) {
			this.player = player;
			this.level = player.level();
			this.centre = centre;
			this.radius = radius;
			this.depth = depth;
			this.moon = moon;
			double a = level.getRandom().nextFloat() * 6;
			double b = level.getRandom().nextFloat() * 6;
			int reach = (int) Math.ceil(radius * 1.3);
			BlockPos middle = BlockPos.containing(centre);
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-reach, -(int) Math.ceil(depth * 1.3) - 1, -reach), middle.offset(reach, (int) Math.ceil(radius), reach))) {
				BlockState state = level.getBlockState(pos);
				if (state.isAir()) {
					continue;
				}
				Vec3 to = Vec3.atCenterOf(pos).subtract(centre);
				// Not a perfect circle: the edge wanders in and out.
				double angle = Math.atan2(to.z, to.x);
				double wide = radius * (1 + 0.1 * Math.sin(3 * angle + a) + 0.06 * Math.sin(7 * angle + b));
				double tall = to.y < 0 ? depth : radius * 0.85;
				double out = Math.sqrt(to.horizontalDistanceSqr() / (wide * wide) + to.y * to.y / (tall * tall)) + level.getRandom().nextFloat() * 0.6 / radius;
				if (out <= 1) {
					if (breakable(level, player, pos, state, CATACLYSM)) {
						hole.add(pos.immutable());
					}
				} else if (out < 1 + 1.9 / depth && to.y < 0.5 && level.getRandom().nextFloat() < 0.85 * Math.pow(Math.max(0, 1 - to.horizontalDistance() / (radius * 1.05)), 0.8)
						&& state.isCollisionShapeFullBlock(level, pos) && breakable(level, player, pos, state, CATACLYSM)) {
					lining.add(pos.immutable());
				}
			}
			hole.sort(java.util.Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(centre)));
		}

		/** @return whether there is more to come */
		public boolean tick() {
			int until = Math.min(hole.size(), next + Math.max(60, hole.size() / CARVING + 1));
			int most = (int) (radius * 2.2);
			for (; next < until; next++) {
				BlockPos pos = hole.get(next);
				BlockState state = level.getBlockState(pos);
				if (state.isAir()) {
					continue; // a flower whose ground has already gone
				}
				boolean open = level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
				if (thrown < most && open && state.isCollisionShapeFullBlock(level, pos) && level.getRandom().nextInt(4) == 0) {
					FallingBlockEntity chunk = FallingBlockEntity.fall(level, pos, state);
					Vec3 way = Vec3.atCenterOf(pos).subtract(centre).multiply(1, 0, 1).normalize();
					chunk.setDeltaMovement(way.scale(0.3 + level.getRandom().nextFloat() * 0.05 * radius).add(0, 0.5 + level.getRandom().nextFloat() * 0.05 * radius, 0));
					chunk.disableDrop();
					thrown++;
				} else {
					if (level.getRandom().nextInt(16) == 0) {
						Block.dropResources(state, level, pos); // a few, not thousands
					}
					level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIET);
				}
			}
			if (next < hole.size()) {
				return true;
			}
			settle();
			return false;
		}

		private BlockState stuff() {
			int pick = level.getRandom().nextInt(30);
			return (moon ? pick < 18 ? net.minecraft.world.level.block.Blocks.END_STONE : pick < 29 ? net.minecraft.world.level.block.Blocks.CALCITE : net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK
					: pick < 14 ? net.minecraft.world.level.block.Blocks.MAGMA_BLOCK : pick < 29 ? net.minecraft.world.level.block.Blocks.BLACKSTONE : net.minecraft.world.level.block.Blocks.SHROOMLIGHT).defaultBlockState();
		}

		/** Scorches the bowl, and leaves what is left of the thing itself in the bottom of it. */
		private void settle() {
			for (BlockPos pos : lining) {
				if (level.getBlockState(pos).isAir()) {
					continue;
				}
				level.setBlock(pos, stuff(), Block.UPDATE_ALL);
				BlockPos above = pos.above();
				if (!moon && level.getRandom().nextInt(5) == 0 && level.getBlockState(above).isAir()) {
					level.setBlock(above, BaseFireBlock.getState(level, above), Block.UPDATE_ALL);
				}
			}
			double lump = radius * 0.24;
			int reach = (int) Math.ceil(lump);
			Vec3 bottom = centre.subtract(0, depth - lump * 0.55, 0);
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(bottom).offset(-reach, -reach, -reach), BlockPos.containing(bottom).offset(reach, reach, reach))) {
				if (hole.size() > 30 && Vec3.atCenterOf(pos).distanceTo(bottom) + level.getRandom().nextFloat() * 0.9 <= lump && level.getBlockState(pos).isAir() && level.mayInteract(player, pos)
						&& level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(pos)).isEmpty()) {
					level.setBlock(pos, stuff(), Block.UPDATE_ALL);
				}
			}
			if (!moon) {
				scorch(player, centre, radius * 1.35, (int) (radius * 3));
			}
		}
	}

	/** @return the crater, to be ticked until it is done, or null if this caster may not make one */
	public static Impact impact(LivingEntity caster, Vec3 centre, double radius, double depth, boolean moon) {
		return allowed(caster) ? new Impact((ServerPlayer) caster, centre, radius, depth, moon) : null;
	}
}
