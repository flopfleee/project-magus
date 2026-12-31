package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.DarkEntity;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The five dark spells. Nobody learns these from a scroll: see {@link Damnation}. */
public final class Forbidden {
	public static final int TORN = 110;
	private static final double MOUTH = 4.5;
	/** The most Last Rites can take off something that isn't a person. */
	private static final float RITES_MOST = 40;

	private Forbidden() {
	}

	private static ServerLevel level(CasterState s) {
		return (ServerLevel) s.caster.level();
	}

	private static DarkEntity leave(CasterState s, LivingEntity target, Vec3 at, int life) {
		DarkEntity entity = new DarkEntity(level(s), s.casting, s.caster, target, at, life);
		level(s).addFreshEntity(entity);
		return entity;
	}

	static void release(CasterState s) {
		LivingEntity caster = s.caster;
		switch (s.casting) {
			case FLAY -> flay(s);
			case BLOOD_PUPPET -> puppet(s);
			case BLACK_MASS -> {
				level(s).getEntitiesOfClass(DarkEntity.class, caster.getBoundingBox().inflate(80), e -> e.spell() == Spell.BLACK_MASS && e.getOwner() == caster).forEach(MagicEntity::purge);
				Vec3 at = SpellActions.ground(level(s), s.target != null ? s.target.position() : SpellActions.lookPoint(caster, s.casting.range), 8);
				leave(s, null, at, DarkEntity.MASS_LIFE);
				MagusSounds.play(level(s), at, MagusSounds.of(s.casting, true), 1.8F, 1);
			}
			case DEVOUR -> leave(s, null, caster.position(), Spell.DEVOUR.active + 6);
			case LAST_RITES -> rites(s);
			default -> {
			}
		}
	}

	/** Whether the target can still be reached, and nothing turned it aside. A parry sends it back, and this says so. */
	private static LivingEntity reach(CasterState s, double slack) {
		LivingEntity caster = s.caster;
		LivingEntity victim = s.target;
		if (victim == null || !victim.isAlive() || victim.distanceTo(caster) > s.casting.range + slack || !caster.hasLineOfSight(victim) || !SpellEngine.canHarm(caster, victim)) {
			return null;
		}
		SkullWallEntity wall = Wards.wallBetween(level(s), caster.getEyePosition(), Titan.middle(victim, caster), caster);
		if (wall != null) {
			wall.absorb(victim.getBoundingBox().getCenter(), 3);
			return null;
		}
		if (Wards.isParrying(victim, caster.getEyePosition())) {
			Wards.parried(victim, victim.getEyePosition());
			return caster;
		}
		return victim;
	}

	// ------------------------------------------------------------------ Flay

	private static void flay(CasterState s) {
		LivingEntity victim = reach(s, 1.5);
		if (victim == null) {
			return;
		}
		LivingEntity by = victim == s.caster ? s.target : s.caster;
		if (!SpellEngine.strike(by, victim, by, "flay", 4, Vec3.ZERO)) {
			return;
		}
		MagusSounds.play(level(s), victim.position(), MagusSounds.of(Spell.FLAY, true), 1.7F, 1);
		SpellEngine.stagger(victim, 12);
		if (victim instanceof Titan || !victim.isAlive()) {
			return;
		}
		Vec3 back = victim.position().subtract(by.position()).multiply(1, 0, 1);
		back = back.lengthSqr() < 0.01 ? by.getLookAngle().multiply(1, 0, 1).normalize() : back.normalize();
		// Out the far side and round a little, so there is a clear line to both.
		Vec3 at = SpellActions.ground(level(s), victim.position().add(back.scale(1.6)).add(back.cross(new Vec3(0, 1, 0)).scale(2.2)).add(0, 0.6, 0), 4);
		DarkEntity tether = new DarkEntity(level(s), Spell.FLAY, by, victim, at, TORN);
		tether.hold(Shades.tear(by, victim, at, TORN + 2));
		level(s).addFreshEntity(tether);
	}

	// ------------------------------------------------------------------ Blood Puppet

	private static void puppet(CasterState s) {
		LivingEntity victim = reach(s, 2);
		if (victim == null) {
			return;
		}
		LivingEntity by = victim == s.caster ? s.target : s.caster;
		Spell theirs = weapon(victim);
		FrameData data = theirs == null ? null : FrameData.of(theirs);
		// All of their own spell, in one go, give or take.
		float damage = data == null ? 5 : Math.clamp(data.damage() * data.hits() * 0.7F, 4, 9);
		if (theirs != null) {
			CasterState state = SpellEngine.state(victim);
			state.cooldowns[theirs.ordinal()] = Math.max(state.cooldowns[theirs.ordinal()], theirs.cooldown);
			state.dirty = true;
			MagusNetworking.animate(victim, theirs.id());
			MagusSounds.play(level(s), victim.position(), MagusSounds.of(MagusSounds.of(theirs, false) == null ? Spell.BLOOD_PUPPET : theirs, false), 1.4F, 0.7F);
			if (victim instanceof ServerPlayer player) {
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.puppet", theirs.title().copy().withColor(theirs.colour)));
			}
		}
		DarkEntity strings = new DarkEntity(level(s), Spell.BLOOD_PUPPET, by, victim, victim.position(), DarkEntity.STRINGS);
		strings.owe(damage, theirs);
		level(s).addFreshEntity(strings);
		SpellEngine.stagger(victim, DarkEntity.STRINGS + 6);
		if (theirs != null) {
			MagusNetworking.animate(victim, theirs.id()); // over the top of the stagger
		}
	}

	/** One of somebody's own attacks. */
	private static Spell weapon(LivingEntity victim) {
		List<Spell> choices = new ArrayList<>();
		if (victim instanceof Player player) {
			for (int i = 0; i < Spellbook.SLOTS; i++) {
				choices.add(Spellbook.of(player).inSlot(i));
			}
		} else {
			choices.add(SpellEngine.state(victim).lastCast);
		}
		choices.removeIf(spell -> spell == null || spell.kind != SpellKind.ASSAULT || spell.isUltimate() || spell.needsRelic() || FrameData.of(spell).damage() <= 0);
		return choices.isEmpty() ? null : choices.get(victim.getRandom().nextInt(choices.size()));
	}

	// ------------------------------------------------------------------ Devour

	private static boolean gaping(CasterState state) {
		return state.casting == Spell.DEVOUR && state.castTick >= Spell.DEVOUR.windup && !state.inRecovery();
	}

	/** Runs while the mouth is open: anything loose in front of it goes in. */
	static void active(CasterState s) {
		if (s.casting != Spell.DEVOUR || s.landed) {
			return;
		}
		Vec3 eye = s.caster.getEyePosition();
		Vec3 look = s.caster.getLookAngle();
		boolean ate = false;
		Spell found = null;
		for (MagicEntity magic : level(s).getEntitiesOfClass(MagicEntity.class, new AABB(eye, eye).inflate(MOUTH), e -> e.isLoose() && e.getOwner() != null && e.getOwner() != s.caster && SpellEngine.canHarm(e.getOwner(), s.caster))) {
			Vec3 to = magic.getBoundingBox().getCenter().subtract(eye);
			if (to.length() < MOUTH + 1 && (to.length() < 1.5 || to.normalize().dot(look) > 0.35)) {
				found = SpellEngine.state(magic.getOwner()).lastCast;
				magic.discard();
				ate = true;
			}
		}
		if (ate) {
			swallow(s, found);
		}
	}

	/** A hit was about to land on somebody with their mouth open. */
	static boolean guards(CasterState state, String type) {
		if (!gaping(state)) {
			return false;
		}
		Spell spell = Spell.byId(type);
		if (spell == null || spell.needsRelic() || type.equals("fire_eater")) {
			return false;
		}
		if (!state.landed) {
			swallow(state, spell);
		}
		return true;
	}

	private static void swallow(CasterState s, Spell spell) {
		s.landed = true;
		s.invulnerable = Math.max(s.invulnerable, 12);
		s.mana = Math.min(s.maxMana, s.mana + 20);
		s.caster.heal(4);
		s.dirty = true;
		s.cooldowns[Spell.DEVOUR.ordinal()] = Math.min(s.cooldowns[Spell.DEVOUR.ordinal()], 12); // so that it can come straight back up
		Mastery.earn(s.caster, 6);
		if (spell != null && !spell.isUltimate() && !spell.needsRelic() && spell != Spell.DEVOUR) {
			s.devoured = spell;
			if (s.caster instanceof ServerPlayer player) {
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.devoured", spell.title().copy().withColor(spell.colour)));
			}
		}
		Arcana.show(level(s), Spell.DEVOUR, s.caster, s.caster.getEyePosition().add(s.caster.getLookAngle().scale(0.7)), new Vec3(spell == null ? -1 : spell.ordinal(), 1, 0));
		MagusSounds.play(level(s), s.caster.position(), MagusSounds.of(Spell.DEVOUR, true), 1.7F, 1);
	}

	/** Brings it back up. @return whether there was anything */
	static boolean regurgitate(CasterState state) {
		if (state.devoured == null) {
			return false;
		}
		if (ObjectSpells.castCaught(state.caster, state.devoured)) {
			state.devoured = null;
			state.dirty = true;
		}
		return true;
	}

	// ------------------------------------------------------------------ Last Rites

	private static void rites(CasterState s) {
		LivingEntity caster = s.caster;
		LivingEntity victim = reach(s, 3);
		if (victim == null) {
			return;
		}
		ServerLevel level = level(s);
		DarkEntity candles = new DarkEntity(level, Spell.LAST_RITES, caster, s.target, s.target.position(), 26);
		level.addFreshEntity(candles);
		MagusSounds.play(level, s.target.position(), MagusSounds.of(Spell.LAST_RITES, true), 2, 1);
		if (victim != caster) {
			float half = victim instanceof Titan ? 25 : victim instanceof Player ? victim.getHealth() / 2 : Math.min(RITES_MOST, victim.getHealth() / 2);
			CasterState theirs = SpellEngine.state(victim);
			if (theirs.invulnerable <= 0 && !Arcana.guards(level, caster, victim, "last_rites", half)) {
				var type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMagus.id("last_rites")));
				victim.hurtServer(level, new DamageSource(type, caster, caster), half);
				SpellEngine.stagger(victim, 10);
			}
		}
		Damnation.bleed(caster, caster.getHealth() / 2);
	}
}
