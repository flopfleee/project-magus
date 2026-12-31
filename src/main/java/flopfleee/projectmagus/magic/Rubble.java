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
 * player could have broken it by hand, so spawn protection and claim mods still apply. A {@link Titan} does too, by the
 * same rule for whoever it is fighting, and everything it breaks is put back afterwards.
 */
public final class Rubble {
	/** Deepslate is 3. Obsidian and anything holding items stay put. */
	private static final float HARDEST = 3.1F;
	private static final int MOST_THROWN = 9;

	private Rubble() {
	}

	private static boolean allowed(LivingEntity caster) {
		ServerPlayer player = hand(caster);
		return player != null && MagusConfig.get().spellsBreakBlocks && player.mayBuild()
				&& (!(caster instanceof Titan) || player.level() == caster.level() && player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.MOB_GRIEFING));
	}

	/** Whose permission it takes. */
	private static ServerPlayer hand(LivingEntity caster) {
		return caster instanceof ServerPlayer player ? player : caster instanceof Titan titan ? titan.witness() : null;
	}

	/** Call before changing a block. */
	private static void note(LivingEntity by, ServerLevel level, BlockPos pos, BlockState after) {
		if (by instanceof Titan titan) {
			titan.scar(pos, level.getBlockState(pos), after);
		}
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
		ServerPlayer player = hand(caster);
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
				note(caster, level, pos, AIR);
				FallingBlockEntity chunk = FallingBlockEntity.fall(level, pos, state);
				Vec3 out = Vec3.atCenterOf(pos).subtract(centre).multiply(1, 0, 1).normalize();
				if (caster instanceof Titan) {
					chunk.disableDrop();
				}
				chunk.setDeltaMovement(out.scale(0.15 + level.getRandom().nextFloat() * 0.2).add(0, lift * (0.6 + level.getRandom().nextFloat() * 0.6), 0));
				thrown++;
			} else {
				note(caster, level, pos, AIR);
				level.destroyBlock(pos, !(caster instanceof Titan) && level.getRandom().nextInt(3) == 0, caster);
			}
		}
		return hit.size();
	}

	/** Smashes through whatever a flying thing is about to touch, leaving the floor its caster stands on. @return whether the way is clear now */
	public static boolean smash(LivingEntity caster, Vec3 centre, double radius, float hardest) {
		if (!allowed(caster)) {
			return false;
		}
		ServerPlayer player = hand(caster);
		ServerLevel level = player.level();
		boolean clear = true;
		int reach = (int) Math.ceil(radius);
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(centre).offset(-reach, -reach, -reach), BlockPos.containing(centre).offset(reach, reach, reach))) {
			if (Vec3.atCenterOf(pos).distanceTo(centre) > radius || pos.getY() < caster.getY() - 0.1) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			if (breakable(level, player, pos, state, hardest)) {
				note(caster, level, pos.immutable(), AIR);
				level.destroyBlock(pos.immutable(), !(caster instanceof Titan) && level.getRandom().nextInt(3) == 0, caster);
			} else if (!state.getCollisionShape(level, pos).isEmpty()) {
				clear = false;
			}
		}
		return clear;
	}

	/** Leaves patches of fire on the ground. */
	public static void scorch(LivingEntity caster, Vec3 centre, double radius, int patches) {
		if (!allowed(caster) || caster instanceof Titan) { // fire spreads, and that couldn't be put back
			return;
		}
		ServerPlayer player = hand(caster);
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

	/** Obsidian, but not bedrock or anything that keeps items. */
	private static final float ANYTHING = 51;

	/** Cuts a clean hole through whatever is along a line, leaving what the caster is standing on. */
	public static void slice(LivingEntity caster, Vec3 from, Vec3 dir, double length) {
		if (!allowed(caster)) {
			return;
		}
		ServerPlayer player = hand(caster);
		ServerLevel level = player.level();
		java.util.Set<BlockPos> seen = new java.util.HashSet<>();
		for (double d = 0.8; d < length; d += 0.5) {
			Vec3 at = from.add(dir.scale(d));
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(at.subtract(0.8, 0.8, 0.8)), BlockPos.containing(at.add(0.8, 0.8, 0.8)))) {
				BlockState state = level.getBlockState(pos);
				if (state.isAir() || Vec3.atCenterOf(pos).distanceTo(at) > 1.02 || !seen.add(pos.immutable())
						|| pos.getY() < caster.getY() - 0.1 && Vec3.atCenterOf(pos).subtract(caster.position()).horizontalDistance() < 1.6 || !breakable(level, player, pos, state, ANYTHING)) {
					continue;
				}
				BlockPos cut = pos.immutable();
				if (level.getRandom().nextInt(5) == 0) {
					level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK, cut, Block.getId(state));
				}
				if (!(caster instanceof Titan) && level.getRandom().nextInt(12) == 0) {
					Block.dropResources(state, level, cut);
				}
				note(caster, level, cut, AIR);
				level.setBlock(cut, AIR, Block.UPDATE_ALL);
			}
		}
	}

	/** Whether this caster could knock this block out of the way with something enormous. */
	public static boolean yields(LivingEntity caster, BlockPos pos) {
		return allowed(caster) && breakable((ServerLevel) caster.level(), hand(caster), pos, caster.level().getBlockState(pos), CATACLYSM);
	}

	/** Ores and iron go too. Obsidian, and anything holding items, still stay put. */
	private static final float CATACLYSM = 5.5F;
	private static final int CARVING = 10;
	private static final BlockState AIR = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();

	/** What a big impact leaves behind. */
	private enum Style {
		SUN, MOON, LIGHT, PLAIN, AGE
	}

	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS;

	/** A crater too big to make all at once. It opens outwards from the middle over a few ticks, and leaves what made it lying at the bottom. */
	public static final class Impact {
		private final LivingEntity by;
		private final ServerPlayer player;
		private final ServerLevel level;
		private final Vec3 centre;
		private final double radius;
		private final double depth;
		private final Style style;
		/** For a cut rather than a hole: the way it runs, so that what is thrown out of it goes sideways. */
		private final Vec3 along;
		private final List<BlockPos> hole = new ArrayList<>();
		private final List<BlockPos> lining = new ArrayList<>();
		private int next;
		private int thrown;

		private Impact(LivingEntity by, ServerPlayer player, Vec3 centre, double radius, double depth, Style style, Vec3 along) {
			this.by = by;
			this.player = player;
			this.level = player.level();
			this.centre = centre;
			this.radius = radius;
			this.depth = depth;
			this.style = style;
			this.along = along;
		}

		private void bowl() {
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
				} else if (style != Style.PLAIN && out < 1 + 1.9 / depth && to.y < 0.5 && level.getRandom().nextFloat() < 0.85 * Math.pow(Math.max(0, 1 - to.horizontalDistance() / (radius * 1.05)), 0.8)
						&& state.isCollisionShapeFullBlock(level, pos) && breakable(level, player, pos, state, CATACLYSM)) {
					lining.add(pos.immutable());
				}
			}
			outwards();
		}

		private void outwards() {
			hole.sort(java.util.Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).distanceToSqr(centre)));
		}

		/** A canyon with sloping sides, running away from the centre. Anything standing over it is cut in two. */
		private void cut(double from, double length, double tall) {
			Vec3 side = along.cross(new Vec3(0, 1, 0));
			java.util.Set<BlockPos> seen = new java.util.HashSet<>();
			double y = centre.y;
			double phase = level.getRandom().nextFloat() * 6;
			for (double d = from; d < length; d += 0.7) {
				Vec3 on = centre.add(along.scale(d));
				Vec3 floor = SpellActions.ground(level, new Vec3(on.x, y + 1.5, on.z), 10);
				if (floor.y - y < 2) { // follows the lie of the land, but goes through a wall rather than over it
					y = floor.y;
				}
				double ends = Math.min(1, Math.min((d - from) / 3 + 0.35, (length - d) / 5 + 0.15));
				double wide = radius * ends * (1 + 0.12 * Math.sin(d * 0.55 + phase));
				for (double w = -radius * 1.2; w <= radius * 1.2; w += 0.7) {
					Vec3 column = on.add(side.scale(w));
					double off = Math.abs(w) / wide;
					if (off > 1) {
						continue;
					}
					double down = depth * ends * (1 - off * off * off);
					for (int h = -(int) Math.ceil(down) - 1; h <= tall; h++) {
						BlockPos pos = BlockPos.containing(column.x, y + h + 0.01, column.z);
						if (!seen.add(pos)) {
							continue;
						}
						BlockState state = level.getBlockState(pos);
						if (state.isAir() || !breakable(level, player, pos, state, CATACLYSM)) {
							continue;
						}
						if (h >= -down) {
							hole.add(pos);
						} else if (state.isCollisionShapeFullBlock(level, pos) && level.getRandom().nextFloat() < 0.75) {
							lining.add(pos);
						}
					}
				}
			}
			outwards();
		}

		/** Leaves standing, but a thousand years older. */
		private void years() {
			int reach = (int) Math.ceil(radius);
			BlockPos middle = BlockPos.containing(centre);
			for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-reach, -8, -reach), middle.offset(reach, 14, reach))) {
				BlockState state = level.getBlockState(pos);
				if (state.isAir() || Vec3.atCenterOf(pos).subtract(centre).horizontalDistance() > radius || worn(state, 0) == state || !breakable(level, player, pos, state, CATACLYSM)) {
					continue;
				}
				hole.add(pos.immutable());
			}
			outwards();
		}

		/** What is left of a block after all that time. @param luck from 0 to 1, higher lasting better */
		private static BlockState worn(BlockState state, float luck) {
			if (state.is(net.minecraft.tags.BlockTags.LEAVES) || state.is(net.minecraft.tags.BlockTags.WOOL) || state.is(net.minecraft.tags.BlockTags.WOOL_CARPETS) || state.is(net.minecraft.tags.BlockTags.FLOWERS)
					|| state.is(net.minecraft.tags.BlockTags.CROPS) || state.is(net.minecraft.tags.BlockTags.LOGS) || state.is(net.minecraft.tags.BlockTags.IMPERMEABLE) && state.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) {
				return AIR;
			}
			if (state.is(net.minecraft.tags.BlockTags.PLANKS) || state.is(net.minecraft.tags.BlockTags.WOODEN_STAIRS) || state.is(net.minecraft.tags.BlockTags.WOODEN_SLABS) || state.is(net.minecraft.tags.BlockTags.WOODEN_FENCES)
					|| state.is(net.minecraft.tags.BlockTags.WOODEN_DOORS)) {
				return luck < 0.75F ? AIR : state;
			}
			if (state.is(net.minecraft.world.level.block.Blocks.GLASS) || state.is(net.minecraft.world.level.block.Blocks.GLASS_PANE)) {
				return luck < 0.85F ? AIR : state;
			}
			if (state.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS) || state.is(net.minecraft.world.level.block.Blocks.TALL_GRASS) || state.is(net.minecraft.world.level.block.Blocks.FERN)) {
				return luck < 0.5F ? AIR : net.minecraft.world.level.block.Blocks.DEAD_BUSH.defaultBlockState();
			}
			if (state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) || state.is(net.minecraft.world.level.block.Blocks.FARMLAND)) {
				return (luck < 0.62F ? net.minecraft.world.level.block.Blocks.COARSE_DIRT : luck < 0.94F ? net.minecraft.world.level.block.Blocks.DIRT : net.minecraft.world.level.block.Blocks.GRAVEL).defaultBlockState();
			}
			if (state.is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)) {
				return (luck < 0.5F ? net.minecraft.world.level.block.Blocks.CRACKED_STONE_BRICKS : net.minecraft.world.level.block.Blocks.MOSSY_STONE_BRICKS).defaultBlockState();
			}
			if (state.is(net.minecraft.world.level.block.Blocks.COBBLESTONE)) {
				return (luck < 0.7F ? net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE : net.minecraft.world.level.block.Blocks.GRAVEL).defaultBlockState();
			}
			return state;
		}

		/** @return whether there is more to come */
		public boolean tick() {
			int until = Math.min(hole.size(), next + Math.max(60, hole.size() / CARVING + 1));
			int most = (int) (along != null ? 60 : radius * 2.2);
			for (; next < until; next++) {
				BlockPos pos = hole.get(next);
				BlockState state = level.getBlockState(pos);
				if (state.isAir()) {
					continue; // a flower whose ground has already gone
				}
				if (style == Style.AGE) {
					BlockState now = worn(state, level.getRandom().nextFloat());
					if (now == AIR && level.getRandom().nextInt(5) == 0) {
						level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
					}
					if (now != state) {
						now = now.canSurvive(level, pos) ? now : AIR;
						note(by, level, pos, now);
						level.setBlock(pos, now, QUIET);
					}
					continue;
				}
				boolean open = level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty();
				if (thrown < most && open && state.isCollisionShapeFullBlock(level, pos) && level.getRandom().nextInt(4) == 0) {
					note(by, level, pos, AIR);
					FallingBlockEntity chunk = FallingBlockEntity.fall(level, pos, state);
					Vec3 way = Vec3.atCenterOf(pos).subtract(centre).multiply(1, 0, 1).normalize();
					if (along != null) {
						Vec3 side = along.cross(new Vec3(0, 1, 0));
						way = side.scale(way.dot(side) < 0 ? -1.4 : 1.4);
					}
					chunk.setDeltaMovement(way.scale(0.3 + level.getRandom().nextFloat() * 0.05 * radius).add(0, 0.5 + level.getRandom().nextFloat() * 0.05 * radius, 0));
					chunk.disableDrop();
					thrown++;
				} else {
					if (!(by instanceof Titan) && level.getRandom().nextInt(16) == 0) {
						Block.dropResources(state, level, pos); // a few, not thousands
					}
					note(by, level, pos, AIR);
					level.setBlock(pos, AIR, QUIET);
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
			if (style == Style.LIGHT) {
				return (pick < 13 ? net.minecraft.world.level.block.Blocks.MAGMA_BLOCK : pick < 23 ? net.minecraft.world.level.block.Blocks.BLACKSTONE : pick < 28 ? net.minecraft.world.level.block.Blocks.BASALT : net.minecraft.world.level.block.Blocks.GILDED_BLACKSTONE).defaultBlockState();
			}
			return (style == Style.MOON ? pick < 18 ? net.minecraft.world.level.block.Blocks.END_STONE : pick < 29 ? net.minecraft.world.level.block.Blocks.CALCITE : net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK
					: pick < 14 ? net.minecraft.world.level.block.Blocks.MAGMA_BLOCK : pick < 29 ? net.minecraft.world.level.block.Blocks.BLACKSTONE : net.minecraft.world.level.block.Blocks.SHROOMLIGHT).defaultBlockState();
		}

		/** Scorches the bowl, and leaves what is left of the thing itself in the bottom of it. */
		private void settle() {
			for (BlockPos pos : lining) {
				if (level.getBlockState(pos).isAir()) {
					continue;
				}
				BlockState left = stuff();
				note(by, level, pos, left);
				level.setBlock(pos, left, Block.UPDATE_ALL);
				BlockPos above = pos.above();
				if (!(by instanceof Titan) && style != Style.MOON && level.getRandom().nextInt(style == Style.LIGHT ? 3 : 5) == 0 && level.getBlockState(above).isAir()) {
					level.setBlock(above, BaseFireBlock.getState(level, above), Block.UPDATE_ALL);
				}
			}
			if (style != Style.SUN && style != Style.MOON) {
				return;
			}
			double lump = radius * 0.24;
			int reach = (int) Math.ceil(lump);
			Vec3 bottom = centre.subtract(0, depth - lump * 0.55, 0);
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(bottom).offset(-reach, -reach, -reach), BlockPos.containing(bottom).offset(reach, reach, reach))) {
				if (hole.size() > 30 && Vec3.atCenterOf(pos).distanceTo(bottom) + level.getRandom().nextFloat() * 0.9 <= lump && level.getBlockState(pos).isAir() && level.mayInteract(player, pos)
						&& level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(pos)).isEmpty()) {
					BlockState left = stuff();
					note(by, level, pos, left);
					level.setBlock(pos, left, Block.UPDATE_ALL);
				}
			}
			if (style == Style.SUN) {
				scorch(by, centre, radius * 1.35, (int) (radius * 3));
			}
		}
	}

	/** @return the crater, to be ticked until it is done, or null if this caster may not make one */
	public static Impact impact(LivingEntity caster, Vec3 centre, double radius, double depth, boolean moon) {
		return dig(caster, centre, radius, depth, moon ? Style.MOON : Style.SUN);
	}

	/** An ordinary hole, however big. */
	public static Impact crush(LivingEntity caster, Vec3 centre, double radius, double depth) {
		return dig(caster, centre, radius, depth, Style.PLAIN);
	}

	private static Impact dig(LivingEntity caster, Vec3 centre, double radius, double depth, Style style) {
		if (!allowed(caster)) {
			return null;
		}
		Impact impact = new Impact(caster, hand(caster), centre, radius, depth, style, null);
		impact.bowl();
		return impact;
	}

	/** A burning canyon. @param tall how much of what stands above it goes too */
	public static Impact cleave(LivingEntity caster, Vec3 start, Vec3 along, double from, double length, double width, double depth, double tall) {
		if (!allowed(caster)) {
			return null;
		}
		Impact impact = new Impact(caster, hand(caster), start, width, depth, Style.LIGHT, along);
		impact.cut(from, length, tall);
		return impact;
	}

	/** A thousand years, all at once. Wood rots, glass goes, grass turns to dust. */
	public static Impact age(LivingEntity caster, Vec3 centre, double radius) {
		if (!allowed(caster)) {
			return null;
		}
		Impact impact = new Impact(caster, hand(caster), centre, radius, 1, Style.AGE, null);
		impact.years();
		return impact;
	}

	/** Knocks down whatever something big is walking through. @param ground to churn up the floor instead, which is only safe to do behind it */
	public static void trample(LivingEntity caster, Vec3 feet, double wide, double tall, boolean ground) {
		if (!allowed(caster)) {
			return;
		}
		ServerPlayer player = hand(caster);
		ServerLevel level = player.level();
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(feet.add(-wide, ground ? -0.9 : 0.1, -wide)), BlockPos.containing(feet.add(wide, ground ? -0.9 : tall, wide)))) {
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || ground && level.getRandom().nextInt(4) == 0 || !breakable(level, player, pos, state, HARDEST)) {
				continue;
			}
			BlockPos at = pos.immutable();
			if (level.getRandom().nextInt(ground ? 14 : 5) == 0) {
				level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK, at, Block.getId(state));
			}
			if (!ground && state.isCollisionShapeFullBlock(level, at) && level.getRandom().nextInt(6) == 0) {
				note(caster, level, at, AIR);
				FallingBlockEntity chunk = FallingBlockEntity.fall(level, at, state);
				chunk.setDeltaMovement((level.getRandom().nextFloat() - 0.5) * 0.5, 0.35 + level.getRandom().nextFloat() * 0.3, (level.getRandom().nextFloat() - 0.5) * 0.5);
				chunk.disableDrop();
			} else {
				note(caster, level, at, AIR);
				level.setBlock(at, AIR, QUIET);
			}
		}
	}

	/** One step of a ring going outwards along the ground. @param hard whether it is strong enough to tear up the ground itself, rather than just breaking glass and leaves */
	public static void ripple(LivingEntity caster, Vec3 centre, double inner, double outer, boolean hard) {
		if (!allowed(caster)) {
			return;
		}
		ServerPlayer player = hand(caster);
		ServerLevel level = player.level();
		int reach = (int) Math.ceil(outer);
		int thrown = 0;
		for (int x = -reach; x <= reach; x++) {
			for (int z = -reach; z <= reach; z++) {
				double out = Math.sqrt(x * x + z * z);
				if (out < inner || out >= outer) {
					continue;
				}
				boolean open = true;
				for (int y = 12; y >= -9; y--) {
					BlockPos pos = BlockPos.containing(centre.x + x, centre.y + y, centre.z + z);
					BlockState state = level.getBlockState(pos);
					if (state.isAir()) {
						open = true;
						continue;
					}
					boolean surface = open && y <= 1;
					open = false;
					float lasts = y >= 0 ? hard ? state.is(net.minecraft.tags.BlockTags.LOGS) ? 0 : 0.18F : 0.15F : surface ? 0.5F : 2;
					if ((!hard && y < 0) || level.getRandom().nextFloat() < lasts || !breakable(level, player, pos, state, hard ? CATACLYSM : 0.45F)) {
						if (surface && y < 0) {
							break;
						}
						continue;
					}
					if (hard && thrown < 6 && state.isCollisionShapeFullBlock(level, pos) && level.getRandom().nextInt(7) == 0) {
						note(caster, level, pos, AIR);
						FallingBlockEntity chunk = FallingBlockEntity.fall(level, pos, state);
						chunk.setDeltaMovement(x / out * 0.25, 0.5 + level.getRandom().nextFloat() * 0.45, z / out * 0.25);
						chunk.disableDrop();
						thrown++;
					} else {
						if (level.getRandom().nextInt(4) == 0) {
							level.levelEvent(net.minecraft.world.level.block.LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
						}
						note(caster, level, pos, AIR);
						level.setBlock(pos, AIR, QUIET);
					}
					if (surface && y < 0) {
						break;
					}
				}
			}
		}
	}
}
