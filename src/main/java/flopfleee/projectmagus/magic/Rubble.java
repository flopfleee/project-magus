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
}
