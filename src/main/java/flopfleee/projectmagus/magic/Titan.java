package flopfleee.projectmagus.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Something too big to be thrown, held, juggled or stopped the way a person can be, which casts through the same engine all the same. */
public interface Titan {
	/** How high above its feet magic leaves it, however tall the rest of it is. */
	double MOUTH = 2.6;

	/** Something that would have staggered anybody else. */
	void jolt(int ticks);

	/** How hard it hits with this, compared with a player. @param spell null for its own attacks */
	float might(Spell spell);

	/** How much this hurts it, compared with a player. */
	float frailty(Spell spell);

	/** Whoever it is fighting. It may only break what they could have broken. */
	ServerPlayer witness();

	/** It is about to change a block, and has to be able to put it back. */
	void scar(BlockPos pos, BlockState before, BlockState after);

	/** The part of someone to aim a short-ranged attack at. For most people that is their chest. For this, it is whatever is nearest. */
	static Vec3 middle(LivingEntity victim, LivingEntity from) {
		AABB box = victim.getBoundingBox();
		if (!(victim instanceof Titan)) {
			return box.getCenter();
		}
		box = box.deflate(0.4);
		Vec3 eye = from.getEyePosition();
		return new Vec3(Mth.clamp(eye.x, box.minX, box.maxX), Mth.clamp(eye.y, box.minY, box.maxY), Mth.clamp(eye.z, box.minZ, box.maxZ));
	}

	/** Where hands and shoulders are, for spells that start there. */
	static double height(LivingEntity caster) {
		return caster instanceof Titan ? MOUTH * 1.15 : caster.getBbHeight();
	}
}
