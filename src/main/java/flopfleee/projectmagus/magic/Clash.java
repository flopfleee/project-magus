package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.entity.ClashEntity;
import flopfleee.projectmagus.entity.MagicEntity;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Two big attacks that meet head on don't pass through each other. They lock, and whoever pushes harder gets both. The
 * attacks ask here, as they travel, whether they have met anything; {@link ClashEntity} is the struggle itself.
 */
public final class Clash {
	private static final Set<Spell> BEAMS = EnumSet.of(Spell.FIRE_EATER, Spell.UNMAKING, Spell.WYRMFIRE);
	/** Everything that can end up in one. */
	public static final Set<Spell> SPELLS = EnumSet.of(Spell.FIRE_EATER, Spell.UNMAKING, Spell.WYRMFIRE, Spell.SUNSPEAR, Spell.EMERALD_FIST, Spell.REAPERS_CRESCENT);
	private static final double NEAREST = 4;
	private static final double FURTHEST = 52;

	private Clash() {
	}

	/** @return whether the two of them are locked together now */
	public static boolean start(LivingEntity a, Spell spellA, LivingEntity b, Spell spellB) {
		if (a == null || b == null || a == b || a instanceof Titan || b instanceof Titan || !a.isAlive() || !b.isAlive() || !SpellEngine.canHarm(a, b) || !SpellEngine.canHarm(b, a)) {
			return false;
		}
		CasterState first = SpellEngine.state(a);
		CasterState second = SpellEngine.state(b);
		double apart = a.distanceTo(b);
		if (first.clash != null || second.clash != null || apart < NEAREST || apart > FURTHEST || first.held || second.held || first.frozen > 0 || second.frozen > 0
				|| first.stagger > 0 || second.stagger > 0 || first.grabbedBy != null || second.grabbedBy != null || first.chain != null || second.chain != null) {
			return false;
		}
		for (CasterState state : new CasterState[] {first, second}) {
			Strikes.cancel(state);
			if (state.casting != null) {
				SpellEngine.endCast(state);
			}
			state.buffered = null;
		}
		ServerLevel level = (ServerLevel) a.level();
		ClashEntity clash = new ClashEntity(level, a, spellA, b, spellB);
		first.clash = clash;
		second.clash = clash;
		level.addFreshEntity(clash);
		return true;
	}

	private static boolean firing(CasterState state, int early) {
		return state != null && state.casting != null && SPELLS.contains(state.casting) && state.castTick >= state.casting.windup - early
				&& (BEAMS.contains(state.casting) ? !state.inRecovery() : state.castTick <= state.casting.windup + 2);
	}

	/** A beam looks along itself for another one coming back, or for something heavy thrown into it. @return whether it is in a clash now */
	static boolean beam(LivingEntity caster, Spell spell, Vec3 from, Vec3 to) {
		ServerLevel level = (ServerLevel) caster.level();
		AABB path = new AABB(from, to).inflate(2);
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, path, e -> e.getOwner() != caster && e instanceof Heavy heavy && heavy.heading() != null)) {
			Heavy heavy = (Heavy) magic;
			Vec3 at = magic.getBoundingBox().getCenter();
			if (heavy.heading().dot(to.subtract(from).normalize()) < -0.6 && gap(from, to, at, at) < 1.6 && start(caster, spell, magic.getOwner(), heavy.heavySpell())) {
				magic.discard();
				return true;
			}
		}
		for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, path, e -> SpellEngine.canHarm(caster, e))) {
			CasterState theirs = SpellEngine.peek(foe);
			// One that was a moment from going off counts. Nobody should lose for being a heartbeat late.
			if (firing(theirs, 6) && gap(from, to, foe.position(), foe.getEyePosition()) < 1.6 && foe.getLookAngle().dot(from.subtract(foe.getEyePosition()).normalize()) > 0.9 && start(caster, spell, foe, theirs.casting)) {
				return true;
			}
		}
		return false;
	}

	/** For {@link flopfleee.projectmagus.entity.PropEntity}, which isn't in this package. */
	public static boolean beamMeets(LivingEntity caster, Vec3 from, Vec3 to) {
		return beam(caster, Spell.FIRE_EATER, from, to);
	}

	/** Something heavy checks the next step of its flight. @return whether it has met its match, and is gone */
	public static boolean met(MagicEntity self, Vec3 from, Vec3 step) {
		LivingEntity owner = self.getOwner();
		if (owner == null || !(self.level() instanceof ServerLevel level) || !(self instanceof Heavy mine) || mine.heading() == null) {
			return false;
		}
		Vec3 to = from.add(step);
		for (MagicEntity other : level.getEntitiesOfClass(MagicEntity.class, new AABB(from, to).inflate(4), e -> e != self && e.getOwner() != owner && e instanceof Heavy heavy && heavy.heading() != null)) {
			Heavy theirs = (Heavy) other;
			Vec3 at = other.getBoundingBox().getCenter();
			if (theirs.heading().dot(mine.heading()) < -0.5 && gap(from, to, at, at.add(theirs.heading().scale(2))) < 2.0 && start(owner, mine.heavySpell(), other.getOwner(), theirs.heavySpell())) {
				other.discard();
				self.discard();
				return true;
			}
		}
		return false;
	}

	/** The shortest distance between two short straight lines, near enough. */
	static double gap(Vec3 a0, Vec3 a1, Vec3 b0, Vec3 b1) {
		double best = Double.MAX_VALUE;
		Vec3 along = a1.subtract(a0);
		double length = along.lengthSqr();
		for (int i = 0; i <= 4; i++) {
			Vec3 point = b0.lerp(b1, i / 4.0);
			double t = length < 1.0E-6 ? 0 : Math.clamp(point.subtract(a0).dot(along) / length, 0, 1);
			best = Math.min(best, a0.add(along.scale(t)).distanceTo(point));
		}
		return best;
	}

	/** One press of the button. */
	public static void push(LivingEntity fighter) {
		CasterState state = SpellEngine.peek(fighter);
		if (state != null && state.clash != null) {
			state.clash.push(fighter);
		}
	}
}
