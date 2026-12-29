package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.AegisEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Lets wards stop things that aren't spells: swords, claws, arrows, creepers, TNT, a warden's boom, falling anvils.
 *
 * <ul>
 * <li>Mirror Ward: anything from in front, and gives it back.</li>
 * <li>Ossuary Wall: anything with the wall in the way. Big blasts eat through it faster.</li>
 * <li>Zenith Aegis: any blast, and anything from above. It keeps the power for the next attack.</li>
 * </ul>
 */
final class VanillaDefence {
	/** Set while handing damage back, so two parrying mages can't bounce one hit between them for ever. */
	private static boolean returning;

	private VanillaDefence() {
	}

	static boolean stops(ServerLevel level, LivingEntity victim, DamageSource source, float amount) {
		if (amount <= 0 || returning || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypes.THORNS) || source.typeHolder().unwrapKey().filter(key -> key.identifier().getNamespace().equals(ProjectMagus.MOD_ID)).isPresent()) {
			return false; // the mod's own spells ask the wards themselves
		}
		if ((source.getEntity() != null || source.is(DamageTypeTags.IS_EXPLOSION)) && Arcana.guards(level, source.getEntity() instanceof LivingEntity living ? living : null, victim, "vanilla", amount)) {
			brace(victim, true);
			return true;
		}
		boolean boom = source.is(DamageTypes.SONIC_BOOM);
		boolean blast = boom || source.is(DamageTypeTags.IS_EXPLOSION);
		Vec3 origin = origin(victim, source, blast);
		if (origin == null && !blast) {
			return false;
		}
		LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
		Vec3 centre = victim.getBoundingBox().getCenter();

		if (origin != null && Wards.isParrying(victim, origin)) {
			Vec3 at = victim.getEyePosition().add(origin.subtract(victim.getEyePosition()).normalize().scale(0.8));
			Wards.parried(victim, at);
			returning = true;
			try {
				giveBack(level, victim, source, attacker, amount, boom, blast);
			} finally {
				returning = false;
			}
			brace(victim, blast);
			return true;
		}

		// A blast set off by a command can have no known source, so only the all-round shield can take it.
		SkullWallEntity wall = origin == null ? null : Wards.wallBetween(level, origin, centre, attacker);
		if (wall != null) {
			Mastery.earn(wall.getOwner(), 3);
			wall.absorb(origin.lerp(centre, 0.5), blast ? Math.clamp(Math.round(amount / 3), 3, 9) : amount >= 10 ? 3 : 1);
			brace(victim, blast);
			return true;
		}

		AegisEntity aegis = Wards.aegisAbove(level, centre);
		if (aegis != null && (attacker == null || aegis.getOwner() != attacker) && (blast || origin.y > aegis.getY() - 0.3)) {
			Mastery.earn(aegis.getOwner(), 3);
			aegis.absorbBlast();
			MagusSounds.play(level, aegis.position(), MagusSounds.AEGIS_ABSORB, 1.5F, 1);
			MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, aegis.getOwner(), aegis.position(), Vec3.ZERO, 1);
			brace(victim, blast);
			return true;
		}
		return false;
	}

	/** Where it came from, or null for things a ward can't be put in the way of, such as hunger, poison or fire. */
	private static Vec3 origin(LivingEntity victim, DamageSource source, boolean blast) {
		if (source.is(DamageTypeTags.IS_LIGHTNING) || source.is(DamageTypeTags.DAMAGES_HELMET)) {
			return victim.getEyePosition().add(0, 6, 0);
		}
		Entity direct = source.getDirectEntity();
		if (blast) {
			Vec3 at = source.getSourcePosition();
			return at == null ? null : at.add(0, 0.5, 0);
		}
		return switch (direct) {
			case LivingEntity living -> living.getEyePosition();
			case Projectile projectile -> projectile.position().subtract(projectile.getDeltaMovement().scale(1.5));
			case EvokerFangs fangs -> source.getEntity() != null ? source.getEntity().getEyePosition() : fangs.position();
			case null, default -> null;
		};
	}

	private static void brace(LivingEntity victim, boolean blast) {
		if (blast) {
			SpellEngine.setBlastProof(SpellEngine.state(victim), 2);
		}
	}

	private static void giveBack(ServerLevel level, LivingEntity victim, DamageSource source, LivingEntity attacker, float amount, boolean boom, boolean blast) {
		if (boom && attacker != null) {
			// The warden hears its own voice.
			Vec3 from = victim.getEyePosition();
			Vec3 to = attacker.getBoundingBox().getCenter().subtract(from);
			for (int i = 1; i < to.length(); i++) {
				Vec3 at = from.add(to.normalize().scale(i));
				level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			}
			level.playSound(null, victim.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2, 1.2F);
			attacker.hurtServer(level, level.damageSources().sonicBoom(victim), amount * 1.5F);
			shove(victim, attacker, 0.9);
		} else if (blast) {
			// Everyone in front gets what you would have had.
			Vec3 eye = victim.getEyePosition();
			for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(6), e -> SpellEngine.canHarm(victim, e))) {
				if (other.getBoundingBox().getCenter().subtract(eye).normalize().dot(victim.getLookAngle()) > 0.4) {
					other.hurtServer(level, level.damageSources().thorns(victim), Math.min(12, amount * 0.4F));
					shove(victim, other, 1.2);
				}
			}
		} else if (attacker != null && source.getDirectEntity() == attacker) {
			attacker.hurtServer(level, level.damageSources().thorns(victim), Math.min(8, amount * 0.5F));
			shove(victim, attacker, 0.75);
		}
	}

	private static void shove(LivingEntity victim, LivingEntity attacker, double strength) {
		Vec3 away = attacker.position().subtract(victim.position()).multiply(1, 0, 1).normalize();
		SpellEngine.launch(victim, attacker, away.scale(strength).add(0, 0.3, 0));
		SpellEngine.stagger(attacker, 16);
		if (attacker instanceof Mob) {
			// Mobs don't know they are staggered, so slow them down enough to open them up.
			attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 24, 3, false, false));
			attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 24, 2, false, false));
		}
	}
}
