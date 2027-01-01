package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.DarkEntity;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** Bodies that aren't anybody's: a second shadow casting its owner's spell, a soul that has been pulled out, and the dead called up by a Black Mass. */
public final class Shades {
	public enum Kind {
		SHADOW, SOUL, THRALL
	}

	private static final class Shade {
		final Mannequin body;
		final Kind kind;
		final LivingEntity owner;
		/** Whose soul it is, or who a shadow is casting at. */
		final LivingEntity other;
		int left;

		Shade(Mannequin body, Kind kind, LivingEntity owner, LivingEntity other, int left) {
			this.body = body;
			this.kind = kind;
			this.owner = owner;
			this.other = other;
			this.left = left;
		}
	}

	public static final int THRALL_LIFE = 400;
	private static final int THRALLS = 4;
	/** What a shadow knows how to do. */
	private static final Set<Spell> COPIES = EnumSet.of(Spell.FROST_FANGS, Spell.SPECTRAL_BLADES, Spell.SUNSPEAR, Spell.REAPERS_CRESCENT, Spell.MOON_CHAKRAM, Spell.EMERALD_FIST,
			Spell.VOID_STAR, Spell.WYRMFIRE, Spell.GALE_BURST, Spell.TIDEBREAKER, Spell.STARFALL, Spell.EMBER_LASH, Spell.SOUL_SWARM, Spell.BAD_PENNY);
	private static final float COPY_CHANCE = 0.4F;
	private static final float BETRAYAL = 0.15F;
	private static final List<Shade> ALL = new ArrayList<>();

	private Shades() {
	}

	private static Shade of(LivingEntity body) {
		for (Shade shade : ALL) {
			if (shade.body == body) {
				return shade;
			}
		}
		return null;
	}

	public static boolean isOne(LivingEntity entity) {
		return entity instanceof Mannequin && of(entity) != null;
	}

	/** Whose soul this is, or null. */
	static LivingEntity soulOf(LivingEntity entity) {
		Shade shade = entity instanceof Mannequin ? of(entity) : null;
		return shade != null && shade.kind == Kind.SOUL ? shade.other : null;
	}

	/** Whether a thrall or a shadow would be hitting its own side. */
	static boolean sameSide(LivingEntity caster, LivingEntity victim) {
		Shade shade = of(victim);
		return shade != null && (shade.owner == caster && shade.kind != Kind.SOUL || shade.other == caster && shade.kind == Kind.SOUL);
	}

	private static Mannequin raise(LivingEntity owner, LivingEntity other, Kind kind, Vec3 at, float yaw, String skin, Component name, int life) {
		ServerLevel level = (ServerLevel) owner.level();
		Mannequin body = DuelManager.spawnMage(level, at, yaw, skin, name);
		body.setCustomNameVisible(false);
		ALL.add(new Shade(body, kind, owner, other, life));
		MagusNetworking.effect(level, FxKind.HELL, body, at, Vec3.ZERO, 1);
		return body;
	}

	// ------------------------------------------------------------------ Second Shadow

	/** Called when a spell comes out. Now and then the shadow gets the same idea. */
	static void echo(CasterState state) {
		LivingEntity mage = state.caster;
		if (COPIES.contains(state.casting) && Damnation.has(mage, Pact.SECOND_SHADOW) && !state.freeCasting && mage.getRandom().nextFloat() < COPY_CHANCE) {
			copy(state, state.casting, mage.getRandom().nextFloat() < BETRAYAL * Damnation.toll(mage));
		}
	}

	/** @param turned whether it has gone for its owner instead */
	public static Mannequin copy(CasterState state, Spell spell, boolean turned) {
		LivingEntity mage = state.caster;
		LivingEntity target = turned ? mage : state.forcedTarget != null ? state.forcedTarget : Targeting.find(mage, 32);
		if (target == null) {
			return null;
		}
		Vec3 to = target.position().subtract(mage.position()).multiply(1, 0, 1);
		Vec3 back = to.lengthSqr() < 0.01 ? mage.getLookAngle().multiply(1, 0, 1).normalize() : to.normalize();
		Vec3 at = mage.position().subtract(back.scale(turned ? 2.6 : 0.6)).add(back.cross(new Vec3(0, 1, 0)).scale(mage.getRandom().nextBoolean() ? 1.7 : -1.7));
		Mannequin body = raise(mage, target, Kind.SHADOW, at, mage.getYRot(), "second_shadow", mage.getName().copy(), 8 + spell.totalTicks() + 14);
		look(body, target);
		CasterState theirs = SpellEngine.state(body);
		theirs.freeCasting = true;
		theirs.forcedTarget = target;
		theirs.onlyHarms = target;
		theirs.power = state.power * 0.45F;
		SpellEngine.tryCast(body, spell, Vec3.ZERO);
		MagusSounds.play((ServerLevel) mage.level(), at, MagusSounds.HELL_WHISPER, 1, 1.3F);
		return body;
	}

	private static void look(Mannequin body, LivingEntity at) {
		Vec3 to = Titan.middle(at, body).subtract(body.getEyePosition());
		float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
		body.setYRot(yaw);
		body.setYHeadRot(yaw);
		body.setYBodyRot(yaw);
		body.setXRot((float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG));
	}

	// ------------------------------------------------------------------ Flay

	/** Stands somebody's soul a few steps behind them. */
	public static Mannequin tear(LivingEntity caster, LivingEntity victim, Vec3 at, int life) {
		return raise(caster, victim, Kind.SOUL, at, victim.getYRot(), "flayed_soul", victim.getName().copy(), life);
	}

	// ------------------------------------------------------------------ Black Mass

	/** Somebody died. If it was on the wrong bit of floor, they get up. */
	static void died(LivingEntity dead) {
		if (!(dead.level() instanceof ServerLevel level) || isOne(dead) || dead instanceof Mannequin decoy && Decoys.isDecoy(decoy)) {
			return;
		}
		for (DarkEntity mass : level.getEntitiesOfClass(DarkEntity.class, dead.getBoundingBox().inflate(DarkEntity.MASS), e -> e.spell() == Spell.BLACK_MASS && e.isLive() && e.around(dead.position()))) {
			LivingEntity owner = mass.getOwner();
			if (owner != null && owner != dead && ALL.stream().filter(s -> s.kind == Kind.THRALL && s.owner == owner).count() < THRALLS) {
				thrall(owner, dead.position(), dead.getYRot(), dead.getName());
				return;
			}
		}
	}

	public static Mannequin thrall(LivingEntity owner, Vec3 at, float yaw, Component name) {
		Mannequin body = raise(owner, null, Kind.THRALL, at, yaw, "thrall", Component.translatable("entity.projectmagus.thrall", name), THRALL_LIFE);
		body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(14);
		body.setHealth(14);
		MagusNetworking.animate(body, "rise_dead");
		MagusSounds.play((ServerLevel) owner.level(), at, MagusSounds.of(Spell.BLACK_MASS, true), 1.6F, 0.9F);
		return body;
	}

	private static void hunt(Shade shade) {
		Mannequin body = shade.body;
		if (shade.left > THRALL_LIFE - 24 || SpellEngine.state(body).stagger > 0) {
			return; // still getting up
		}
		LivingEntity foe = prey(shade);
		Vec3 to = (foe == null ? shade.owner : foe).position().subtract(body.position());
		Vec3 flat = to.multiply(1, 0, 1);
		if (foe != null) {
			look(body, foe);
		}
		double close = foe == null ? 4 : 1.6;
		Vec3 step = flat.length() > close ? flat.normalize().scale(0.2) : Vec3.ZERO;
		if (body.onGround()) {
			body.setDeltaMovement(step.x, body.horizontalCollision ? 0.42 : body.getDeltaMovement().y, step.z);
		}
		if (foe != null && to.length() < 2.4 && shade.left % 18 == 0) {
			MagusNetworking.animate(body, shade.left % 36 == 0 ? "strike_jab" : "strike_cross");
			SpellEngine.strike(shade.owner, foe, body, "black_mass", 2.4F, flat.normalize().scale(0.25));
		}
	}

	private static LivingEntity prey(Shade shade) {
		LivingEntity forced = SpellEngine.state(shade.owner).forcedTarget;
		if (forced != null) {
			return forced.isAlive() && forced.distanceTo(shade.body) < 24 ? forced : null;
		}
		LivingEntity near = Targeting.nearest(shade.owner, 26);
		return near == null || isOne(near) ? null : near;
	}

	// ------------------------------------------------------------------ all of them

	static void tickAll() {
		for (Shade shade : new ArrayList<>(ALL)) {
			boolean over = shade.body.isRemoved() || !shade.body.isAlive() || --shade.left <= 0 || shade.owner.isRemoved() || !shade.owner.isAlive()
					|| shade.kind == Kind.SOUL && (shade.other.isRemoved() || !shade.other.isAlive());
			if (over) {
				vanish(shade.body);
			} else if (shade.kind == Kind.THRALL) {
				hunt(shade);
			} else if (shade.kind == Kind.SHADOW && shade.other.isAlive()) {
				look(shade.body, shade.other);
			}
		}
	}

	public static void vanish(Mannequin body) {
		ALL.removeIf(shade -> shade.body == body);
		if (!body.isRemoved()) {
			if (body.level() instanceof ServerLevel level) {
				MagusNetworking.effect(level, FxKind.HELL, null, body.position(), Vec3.ZERO, 2);
			}
			body.discard();
		}
	}

	/** Something hit one. @return whether the hit should go ahead */
	static boolean hit(Mannequin body, DamageSource source, float amount) {
		Shade shade = of(body);
		if (shade == null || shade.kind == Kind.THRALL) {
			return true;
		}
		if (shade.kind == Kind.SHADOW) {
			vanish(body); // there was never anything in it
			return false;
		}
		// The soul bleeds, and so does the body.
		ServerLevel level = (ServerLevel) body.level();
		MagusNetworking.effect(level, FxKind.HELL, shade.other, body.getBoundingBox().getCenter(), shade.other.getBoundingBox().getCenter().subtract(body.getBoundingBox().getCenter()), 5);
		shade.other.hurtServer(level, source, amount);
		return false;
	}

	static void clear() {
		ALL.forEach(shade -> shade.body.discard());
		ALL.clear();
	}
}
