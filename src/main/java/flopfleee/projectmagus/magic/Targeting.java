package flopfleee.projectmagus.magic;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public final class Targeting {
	/** Cosine of the widest angle from the crosshair that still counts as aiming at someone (about 20 degrees). */
	private static final double CONE = 0.94;

	private Targeting() {
	}

	/** The visible enemy closest to the crosshair, or null. */
	/** The closest enemy they could see if they looked, whichever way they are facing. Leaves peaceful animals alone. */
	public static LivingEntity nearest(LivingEntity caster, double range) {
		return caster.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range), e -> SpellEngine.canHarm(caster, e) && e.distanceTo(caster) < range
				&& (e instanceof net.minecraft.world.entity.player.Player || e instanceof net.minecraft.world.entity.decoration.Mannequin || e instanceof net.minecraft.world.entity.monster.Enemy || e instanceof flopfleee.projectmagus.entity.TrainingDummy) && caster.hasLineOfSight(e))
				.stream().min(java.util.Comparator.comparingDouble(caster::distanceToSqr)).orElse(null);
	}

	public static LivingEntity find(LivingEntity caster, double range) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle();
		LivingEntity best = null;
		double bestScore = CONE;
		for (LivingEntity candidate : caster.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range),
				e -> SpellEngine.canHarm(caster, e))) {
			Vec3 to = Titan.middle(candidate, caster).subtract(eye);
			double distance = to.length();
			if (distance > range || distance < 1.0E-3) {
				continue;
			}
			double dot = to.scale(1 / distance).dot(look);
			// Forgive aim at point-blank range, where a body fills the screen.
			double score = dot + (distance < 4 ? 0.12 : 0);
			if (score > bestScore && caster.hasLineOfSight(candidate)) {
				bestScore = score;
				best = candidate;
			}
		}
		return best;
	}
}
