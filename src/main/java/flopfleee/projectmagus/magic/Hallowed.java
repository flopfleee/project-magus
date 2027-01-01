package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.HolyEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.Comparator;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The spells that come with a {@link Vow}, and the one that comes from Michael. */
public final class Hallowed {
	public static final double SWEEP = 7;
	private static final int MOST_BIRDS = 14;

	private Hallowed() {
	}

	private static ServerLevel level(CasterState s) {
		return (ServerLevel) s.caster.level();
	}

	private static HolyEntity leave(CasterState s, HolyEntity.Kind kind, LivingEntity target, Vec3 at, int life) {
		HolyEntity entity = new HolyEntity(level(s), kind, s.caster, target, at, life);
		level(s).addFreshEntity(entity);
		return entity;
	}

	/** Why they can't cast it just now, or null. */
	static Component refuses(LivingEntity caster, Spell spell) {
		Vow vow = Vow.behind(spell);
		if (vow == null || !(caster instanceof ServerPlayer)) {
			return null;
		}
		return Grace.of(caster).keeps(vow) ? null : Component.translatable("hint.projectmagus.vow_broken", vow.title());
	}

	static void release(CasterState s) {
		LivingEntity caster = s.caster;
		switch (s.casting) {
			case LANCE_OF_DAWN -> {
				Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
				s.aim = flat;
				leave(s, HolyEntity.Kind.LANCE, null, caster.position(), s.casting.active + 3);
			}
			case HAND_OF_GRACE -> hand(s);
			case STAND_FAST -> {
				level(s).getEntitiesOfClass(HolyEntity.class, caster.getBoundingBox().inflate(80), e -> e.kind() == HolyEntity.Kind.BANNER && e.getOwner() == caster).forEach(HolyEntity::discard);
				Vec3 at = SpellActions.ground(level(s), caster.position().add(Vec3.directionFromRotation(0, caster.getYRot()).scale(0.9)).add(0, 0.5, 0), 4);
				leave(s, HolyEntity.Kind.BANNER, null, at, HolyEntity.BANNER_LIFE);
				s.stagger = 0;
				MagusSounds.play(level(s), at, MagusSounds.of(s.casting, true), 1.8F, 1);
			}
			case SILENT_PRAYER -> {
				leave(s, HolyEntity.Kind.HUSH, null, caster.position().add(0, 1, 0), 16);
				MagusSounds.play(level(s), caster.position(), MagusSounds.of(s.casting, true), 1.6F, 1);
			}
			case OPEN_HANDS -> birds(s);
			case ARCHANGELS_SWORD -> sweep(s);
			default -> {
			}
		}
	}

	/** Runs while the lance is out in front of them. */
	static void active(CasterState s) {
		if (s.casting != Spell.LANCE_OF_DAWN || s.landed) {
			return;
		}
		LivingEntity caster = s.caster;
		Vec3 flat = s.aim;
		SpellEngine.impulse(caster, new Vec3(flat.x * 1.05, Math.min(0.05, caster.getDeltaMovement().y), flat.z * 1.05));
		for (LivingEntity victim : level(s).getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().expandTowards(flat.scale(1.7)).inflate(0.35, 0.2, 0.35), e -> SpellEngine.canHarm(caster, e))) {
			SkullWallEntity wall = Wards.wallBetween(level(s), caster.getEyePosition(), Titan.middle(victim, caster), caster);
			if (wall != null) {
				wall.absorb(wall.position(), 4);
				s.landed = true;
				SpellEngine.impulse(caster, flat.scale(-0.3));
				return;
			}
			s.landed = true;
			if (Wards.isParrying(victim, caster.getEyePosition())) {
				Wards.parried(victim, victim.getEyePosition());
				SpellEngine.stagger(caster, 26);
				return;
			}
			if (SpellEngine.strike(caster, victim, caster, "lance_of_dawn", 6, flat.scale(1.1).add(0, 0.32, 0))) {
				SpellEngine.stagger(victim, 18);
				MagusSounds.play(level(s), victim.position(), MagusSounds.of(s.casting, true), 1.6F, 1);
				MagusNetworking.effect(level(s), FxKind.HOLY, victim, victim.getBoundingBox().getCenter(), flat, 6);
			}
			SpellEngine.impulse(caster, flat.scale(0.15));
			return;
		}
	}

	// ------------------------------------------------------------------ Hand of Grace

	/** Whoever they are looking at, friend or not. Somebody on their way to hell comes before anybody else. */
	private static LivingEntity reached(LivingEntity caster, double range) {
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle();
		return caster.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range), e -> e != caster && e.isAlive() && !e.isSpectator() && !(e instanceof Titan) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand))
				.stream().filter(e -> {
					Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
					return to.length() < range && to.normalize().dot(look) > 0.93 && (caster.hasLineOfSight(e) || dragged(e));
				}).min(Comparator.comparingDouble(e -> (dragged(e) ? 0 : 100) + e.getBoundingBox().getCenter().subtract(eye).cross(look).length())).orElse(null);
	}

	private static boolean dragged(LivingEntity entity) {
		return entity instanceof ServerPlayer player && Hell.of(player) != null && Hell.of(player).stage() == Hell.Stage.DRAGGED;
	}

	private static void hand(CasterState s) {
		LivingEntity caster = s.caster;
		LivingEntity saved = reached(caster, s.casting.range);
		if (saved == null) {
			// Nobody else: it will do for themselves.
			caster.heal(3);
			caster.clearFire();
			leave(s, HolyEntity.Kind.HAND, caster, caster.position(), 14);
			return;
		}
		boolean foe = SpellEngine.canHarm(caster, saved);
		if (foe && Wards.isParrying(saved, caster.getEyePosition())) {
			Wards.parried(saved, saved.getEyePosition());
			return;
		}
		boolean rescued = dragged(saved) && Hell.rescue((ServerPlayer) saved);
		CasterState theirs = SpellEngine.state(saved);
		if (!foe) {
			theirs.stagger = 0;
			theirs.dirty = true;
			SpellEngine.setRooted(saved, 0);
			saved.fallDistance = 0;
		}
		saved.clearFire();
		saved.heal(6);
		Vec3 to = caster.position().add(Vec3.directionFromRotation(0, caster.getYRot()).scale(1.9)).subtract(saved.position());
		double far = to.horizontalDistance();
		SpellEngine.impulse(saved, new Vec3(to.x, 0, to.z).normalize().scale(Math.min(2.6, 0.24 * far)).add(0, 0.3 + Math.max(0, to.y * 0.16) + far * 0.012, 0));
		leave(s, HolyEntity.Kind.HAND, saved, saved.position(), 16);
		MagusSounds.play(level(s), saved.position(), MagusSounds.of(s.casting, true), 1.8F, 1);
		if (rescued) {
			Grace.earn(caster, 15);
			saved.level().players().forEach(other -> {
				if (other instanceof ServerPlayer near && near.distanceTo(saved) < 64) {
					near.sendSystemMessage(Component.translatable("message.projectmagus.rescued", caster.getDisplayName(), saved.getDisplayName()).withColor(0xFFF2C0));
				}
			});
		}
	}

	// ------------------------------------------------------------------ Open Hands

	private static void birds(CasterState s) {
		LivingEntity caster = s.caster;
		// Everything they have left goes into it. The price of the spell itself is the first few.
		int count = Mth.clamp(4 + (int) (s.mana / 11), 4, MOST_BIRDS);
		if (!s.freeCasting) {
			s.mana = Math.max(0, s.mana - (count - 4) * 11);
			s.dirty = true;
		}
		Vec3 look = caster.getLookAngle();
		Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
		for (int i = 0; i < count; i++) {
			double a = Math.PI * (i + 0.5) / count;
			Vec3 out = right.scale(Math.cos(a)).add(0, 0.35 + Math.sin(a) * 0.75, 0).add(look.scale(0.55));
			Vec3 at = caster.getEyePosition().subtract(0, 0.35, 0).add(right.scale(Math.cos(a) * 0.5));
			leave(s, HolyEntity.Kind.BIRD, s.target, at, 70).thrown(out.normalize().scale(0.6));
		}
	}

	// ------------------------------------------------------------------ The Archangel's Sword

	private static void sweep(CasterState s) {
		LivingEntity caster = s.caster;
		leave(s, HolyEntity.Kind.SWORD, null, caster.position(), 14);
		MagusSounds.play(level(s), caster.position(), MagusSounds.of(s.casting, true), 2.2F, 1);
		Vec3 ahead = Vec3.directionFromRotation(0, caster.getYRot());
		for (LivingEntity victim : level(s).getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(SWEEP, 1.2, SWEEP), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 to = victim.position().subtract(caster.position()).multiply(1, 0, 1);
			if (to.length() > SWEEP + victim.getBbWidth() / 2 || to.length() > 1 && to.normalize().dot(ahead) < -0.35 || victim.getY() > caster.getY() + 1.1) {
				continue; // over it, or behind it
			}
			if (Wards.isParrying(victim, caster.getEyePosition())) {
				Wards.parried(victim, victim.getEyePosition());
				continue;
			}
			if (SpellEngine.strike(caster, victim, caster, "archangels_sword", 9, to.normalize().scale(1.1).add(0, 0.5, 0))) {
				victim.igniteForSeconds(3);
				SpellEngine.stagger(victim, 22);
				MagusNetworking.effect(level(s), FxKind.HOLY, victim, victim.getBoundingBox().getCenter(), to.normalize(), 6);
			}
		}
	}
}
