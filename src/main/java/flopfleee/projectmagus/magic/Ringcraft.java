package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/**
 * What a 2D match adds to the ordinary combat: being knocked off your feet and getting up again, dashing and running on a
 * stamina bar, and a super meter that pays for stronger spells, breakers, and one very big hit.
 */
public final class Ringcraft {
	/** One bar of each. Stamina has two of them and the super meter three. */
	public static final int BAR = 100;
	public static final int STAMINA = 2 * BAR;
	public static final int METER = 3 * BAR;
	/** Hands and magic are a quarter faster than usual: one tick in every this many counts twice. */
	static final int HURRY = 4;

	private static final int LIE_SOFT = 10;
	private static final int LIE_HARD = 16;
	private static final int RISE = 8;
	private static final int ROLL = 11;
	/** How much longer holding crouch can keep them down. */
	private static final int DELAY = 16;
	/** For this long after they land, one more hit can bounce them back up. Once a combo. */
	private static final int BOUNCE = 6;
	private static final int TECH = 7;
	private static final int WAKE_BUFFER = 9;
	public static final double JUMP = 0.74;
	public static final double ARC = 0.3;
	public static final double ARC_PULL = 0.035;

	private static final int SUPER_LANDS = 9;
	private static final int SUPER_MISSED = 38;
	private static final int SCENE = 58;
	private static final int[] SCENE_HITS = {8, 22, 40};
	private static final float[] SCENE_DAMAGE = {3, 3, 7};

	/** Where someone is between being on their feet and being back on them. */
	public enum Fall {
		NONE, DOWN, RISING, ROLLING
	}

	/** Told what just happened to somebody, for a word or two under their name. */
	public interface Caller {
		void call(LivingEntity who, String what);
	}

	public static Caller caller = (who, what) -> {
	};

	/** Set by the game's own client: whether an entity it can see is fighting in 2D. */
	public static java.util.function.Predicate<LivingEntity> seenFighting = who -> false;

	/** Fighters have rules of their own about bumping into each other. */
	public static boolean fighting(LivingEntity who) {
		if (who.level().isClientSide()) {
			return seenFighting.test(who);
		}
		CasterState state = SpellEngine.peek(who);
		return state != null && state.inArena;
	}

	private Ringcraft() {
	}

	// ------------------------------------------------------------------ stamina and meter

	static void gain(LivingEntity who, float amount) {
		CasterState state = SpellEngine.peek(who);
		if (state != null && state.inArena) {
			state.meter = Math.clamp(state.meter + amount, 0, METER);
		}
	}

	private static boolean tire(CasterState state, int cost) {
		if (state.stamina < cost) {
			return false;
		}
		state.stamina -= cost;
		state.staminaRest = 24;
		return true;
	}

	/** Uses up a bar for something on the stage. */
	public static boolean spendBar(LivingEntity who) {
		return tire(SpellEngine.state(who), BAR);
	}

	/** On their feet, with nothing in progress and nothing being done to them. */
	public static boolean free(CasterState state) {
		return state.inArena && !state.held && state.stagger <= 0 && state.frozen <= 0 && state.fall == Fall.NONE && !state.tumbling && state.blockstun <= 0
				&& state.grabbedBy == null && state.grabbing == null && state.superTick == 0 && state.rooted <= 0 && state.chain == null && state.caster.onGround();
	}

	// ------------------------------------------------------------------ footwork

	/** Forwards is free. Backwards costs a bar, and nothing touches them as they go. Out of a strike that landed, it cancels the rest of it. */
	public static boolean dash(LivingEntity who, boolean forwards) {
		CasterState state = SpellEngine.state(who);
		boolean cancel = state.strike != null && state.strikeLanded;
		if (!free(state) || state.dashTicks > 0 || state.casting != null || state.strike != null && !cancel) {
			return false;
		}
		int cost = forwards ? cancel ? BAR / 2 : 0 : BAR;
		if (cost > 0 && !tire(state, cost)) {
			return false;
		}
		Strikes.cancel(state);
		state.dashTicks = 7;
		if (!forwards) {
			state.invulnerable = Math.max(state.invulnerable, 5);
		}
		Vec3 ahead = Vec3.directionFromRotation(0, who.getYRot()).multiply(1, 0, 0).normalize();
		SpellEngine.impulse(who, ahead.scale(forwards ? 0.95 : -1.15));
		MagusNetworking.animate(who, forwards ? "dash" : "backdash");
		MagusSounds.play((ServerLevel) who.level(), who.position(), MagusSounds.STRIKE_SWING, 0.7F, forwards ? 0.7F : 0.6F);
		dust(who, 6);
		return true;
	}

	/** For the computer, which has no jump button. Players do the same thing for themselves. */
	public static void jump(LivingEntity who, double way) {
		CasterState state = SpellEngine.state(who);
		if (free(state) && state.casting == null && state.strike == null) {
			state.arc = way * ARC;
			state.arcTicks = 0;
			state.arcing = true;
			SpellEngine.impulse(who, new Vec3(state.arc, JUMP, 0));
		}
	}

	private static void fly(CasterState state) {
		LivingEntity who = state.caster;
		if (!state.arcing) {
			return;
		}
		if (state.stagger > 0 || state.tumbling || state.casting != null || state.arcTicks++ > 2 && who.onGround()) {
			state.arcing = false;
			return;
		}
		who.setDeltaMovement(state.arc, who.getDeltaMovement().y - ARC_PULL, 0);
	}

	private static void breathe(CasterState state) {
		if (state.dashTicks > 0) {
			state.dashTicks--;
		}
		boolean running = state.caster instanceof ServerPlayer player ? player.isSprinting() && player.onGround() && state.fall == Fall.NONE : state.running;
		if (running && state.stamina > 0 && !state.held) {
			state.stamina = Math.max(0, state.stamina - 3);
			state.staminaRest = 14;
			if (state.stamina == 0) {
				state.winded = true;
			}
		} else if (state.staminaRest > 0) {
			state.staminaRest--;
		} else {
			state.stamina = Math.min(STAMINA, state.stamina + 2.5F);
		}
		if (state.stamina >= BAR) {
			state.winded = false;
		}
	}

	// ------------------------------------------------------------------ falling over

	/** Something has taken them off their feet. @param hard whether they will hit the ground too hard to roll out of it */
	static void tumble(CasterState state, boolean hard) {
		if (state.fall == Fall.DOWN) {
			state.bounced = true;
			SpellEngine.setRooted(state.caster, 0);
		}
		state.fall = Fall.NONE;
		state.tumbling = true;
		state.tumbleTicks = 0;
		state.leftGround = false;
		state.tumbleShown = false;
		state.hardFall = hard;
		state.arcing = false;
		state.wakeSpell = null;
		state.wakePress = null;
		SpellEngine.weigh(state.caster, true);
	}

	/** Whether a hit now would catch them bouncing off the floor. */
	static boolean bouncing(CasterState state) {
		return state.fall == Fall.DOWN && state.bounceTicks > 0;
	}

	private static void land(CasterState state) {
		LivingEntity who = state.caster;
		SpellEngine.weigh(who, false);
		state.tumbling = false;
		state.fallTicks = 0;
		state.stagger = 0;
		if (!state.hardFall && !state.beaten && state.sincePressed <= TECH) {
			roll(state);
			return;
		}
		state.fall = Fall.DOWN;
		state.bounceTicks = state.comboHits > 0 && !state.bounced && !state.comboSpent ? BOUNCE : 0;
		SpellEngine.setRooted(who, 100);
		SpellEngine.impulse(who, new Vec3(who.getDeltaMovement().x * 0.4, 0, 0));
		MagusNetworking.animate(who, "floored");
		MagusSounds.play((ServerLevel) who.level(), who.position(), MagusSounds.WALL_SLAM, 0.8F, 1.25F);
		dust(who, state.hardFall ? 26 : 14);
	}

	private static void roll(CasterState state) {
		LivingEntity who = state.caster;
		state.fall = Fall.ROLLING;
		state.fallTicks = 0;
		state.bounceTicks = 0;
		state.wakePress = null; // that press was the roll
		state.sincePressed = 100;
		SpellEngine.endCombo(state);
		SpellEngine.setRooted(who, 100);
		Vec3 back = Vec3.directionFromRotation(0, who.getYRot()).multiply(-1, 0, 0).normalize();
		SpellEngine.impulse(who, back.scale(1.15));
		MagusNetworking.animate(who, "tech_roll");
		dust(who, 8);
		caller.call(who, "tech");
	}

	private static void fall(CasterState state) {
		LivingEntity who = state.caster;
		if (state.sincePressed < 100) {
			state.sincePressed++;
		}
		if (state.tumbling) {
			state.tumbleTicks++;
			if (!state.tumbleShown) {
				state.tumbleShown = true;
				MagusNetworking.animate(who, "tumble");
			}
			state.leftGround |= !who.onGround();
			// A player's own game says when they leave the ground, so allow for it being a moment behind.
			if (who.onGround() && state.tumbleTicks > 2 && (state.leftGround || state.tumbleTicks > 9)) {
				land(state);
			}
			return;
		}
		if (state.fall == Fall.NONE) {
			return;
		}
		state.fallTicks++;
		if (state.bounceTicks > 0) {
			if (--state.bounceTicks == 0) {
				SpellEngine.endCombo(state);
			}
		} else {
			state.invulnerable = Math.max(state.invulnerable, 2);
			state.bounced = false;
		}
		switch (state.fall) {
			case DOWN -> {
				if (state.beaten) {
					return;
				}
				if (!state.hardFall && state.fallTicks <= 5 && state.sincePressed <= 1) {
					roll(state);
					return;
				}
				int lie = state.hardFall ? LIE_HARD : LIE_SOFT;
				boolean wait = who instanceof ServerPlayer player ? player.isShiftKeyDown() : state.fallTicks < lie + state.wakeDelay;
				if (state.fallTicks >= lie && !(wait && state.fallTicks < lie + DELAY)) {
					if (state.fallTicks > lie + 2) {
						caller.call(who, "delay");
					}
					state.fall = Fall.RISING;
					state.fallTicks = 0;
					MagusNetworking.animate(who, "get_up");
				}
			}
			case RISING -> {
				if (state.fallTicks >= RISE) {
					wake(state);
				}
			}
			case ROLLING -> {
				if (state.fallTicks >= ROLL) {
					wake(state);
				}
			}
			default -> {
			}
		}
	}

	/** Back on their feet, straight into whatever they pressed on the way up. */
	private static void wake(CasterState state) {
		LivingEntity who = state.caster;
		state.fall = Fall.NONE;
		state.wakeDelay = 0;
		SpellEngine.setRooted(who, 0);
		Spell spell = state.wakeSpell;
		Strikes.Press press = state.wakePress;
		boolean recent = state.wakeTicks <= WAKE_BUFFER;
		state.wakeSpell = null;
		state.wakePress = null;
		if (recent && spell != null) {
			if (SpellEngine.tryCast(who, spell, state.wakeMove)) {
				caller.call(who, "wakeup");
			}
		} else if (recent && press != null && Strikes.press(who, press)) {
			caller.call(who, "wakeup");
		}
	}

	/** A key pressed while they are off their feet. @return whether that is where they are */
	static boolean fromTheFloor(CasterState state, Spell spell, Vec3 move, Strikes.Press press) {
		if (!state.inArena || !state.tumbling && state.fall == Fall.NONE) {
			return false;
		}
		if (press != null) {
			state.sincePressed = 0;
		}
		if (state.fall != Fall.NONE) {
			state.wakeSpell = spell;
			state.wakeMove = move;
			state.wakePress = press;
			state.wakeTicks = 0;
		}
		return true;
	}

	/** Puts them on their feet with nothing left over. For breakers and new rounds. */
	static void stand(CasterState state) {
		if (state.fall != Fall.NONE) {
			SpellEngine.setRooted(state.caster, 0);
		}
		SpellEngine.weigh(state.caster, false);
		state.fall = Fall.NONE;
		state.tumbling = false;
		state.arcing = false;
		state.bounced = false;
		state.blockstun = 0;
	}

	private static void dust(LivingEntity who, int amount) {
		ServerLevel level = (ServerLevel) who.level();
		var under = level.getBlockState(who.blockPosition().below());
		if (!under.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), who.getX(), who.getY() + 0.1, who.getZ(), amount, 0.5, 0.05, 0.3, 0.15);
		}
		level.sendParticles(ParticleTypes.CLOUD, who.getX(), who.getY() + 0.1, who.getZ(), amount / 4, 0.4, 0.02, 0.2, 0.03);
	}

	// ------------------------------------------------------------------ enhanced spells and armour

	/** Block held with an attacking spell, and a bar to pay for it. */
	static void enhance(CasterState state, Spell spell) {
		boolean wanted = state.caster instanceof ServerPlayer ? state.blocking : state.enhanceNext;
		state.enhanceNext = false;
		if (!state.inArena || spell.kind != SpellKind.ASSAULT || !wanted || state.meter < BAR) {
			return;
		}
		state.meter -= BAR;
		state.enhanced = spell;
		state.enhancedTicks = 120;
		state.armour = 1;
		state.castLevel = Math.min(5, state.castLevel + 1);
		ServerLevel level = (ServerLevel) state.caster.level();
		MagusSounds.play(level, state.caster.position(), MagusSounds.AEGIS_ABSORB, 0.8F, 1.5F);
		Vec3 at = state.caster.getBoundingBox().getCenter();
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 14, 0.4, 0.7, 0.4, 0.06);
		caller.call(state.caster, "enhanced");
	}

	/** Armour only lasts for the part where they would otherwise be knocked out of it. */
	static boolean armoured(CasterState state) {
		return state.inArena && state.armour > 0 && (state.inWindup() || state.superTick > 0 && state.superVictim == null && state.superTick <= SUPER_LANDS + 3);
	}

	// ------------------------------------------------------------------ the super

	/** Three bars: a lunge that takes a hit or two on the way in, and if it connects, a great deal of pain. */
	public static boolean unleash(LivingEntity who) {
		CasterState state = SpellEngine.state(who);
		boolean cancel = state.strike != null && (state.strikeLanded || state.strikeBlocked);
		if (!free(state) || state.meter < METER || state.casting != null && !SpellEngine.canChain(state) || state.strike != null && !cancel || state.forcedTarget == null) {
			return false;
		}
		Strikes.cancel(state);
		if (state.casting != null) {
			SpellEngine.endCast(state);
		}
		state.meter -= METER;
		state.superTick = 1;
		state.armour = 2;
		SpellEngine.setRooted(who, 200);
		MagusNetworking.animate(who, "super");
		MagusSounds.play((ServerLevel) who.level(), who.position(), MagusSounds.PALM_CHARGE, 1.6F, 0.8F);
		MagusNetworking.effect((ServerLevel) who.level(), FxKind.AEGIS_PULSE, who, who.position(), Vec3.ZERO, 1);
		caller.call(who, "super");
		return true;
	}

	/** Whether a super has connected and is playing out, so the clock and everyone's brains should wait. */
	public static boolean inScene(LivingEntity who) {
		CasterState state = SpellEngine.peek(who);
		return state != null && state.superVictim != null;
	}

	private static void superb(CasterState state) {
		if (state.superTick == 0) {
			return;
		}
		LivingEntity who = state.caster;
		LivingEntity foe = state.superVictim != null ? state.superVictim : state.forcedTarget;
		if (foe == null || !foe.isAlive() || foe.level() != who.level()) {
			endSuper(state);
			return;
		}
		CasterState theirs = SpellEngine.state(foe);
		ServerLevel level = (ServerLevel) who.level();
		Vec3 ahead = Vec3.directionFromRotation(0, who.getYRot()).multiply(1, 0, 0).normalize();
		int time = state.superTick++;
		if (state.superVictim == null) {
			if (state.stagger > 0 || state.tumbling) {
				endSuper(state);
				return;
			}
			if (time == SUPER_LANDS - 3) {
				double gap = Math.abs(foe.getX() - who.getX()) - 1.4;
				SpellEngine.impulse(who, ahead.scale(Math.clamp(gap * 0.4, 0, 1.3)));
				MagusSounds.play(level, who.position(), MagusSounds.RIFT_STEP, 1.2F, 0.8F);
			}
			if (time >= SUPER_LANDS && time < SUPER_LANDS + 4 && !state.superThrown) {
				Vec3 to = foe.position().subtract(who.position());
				if (to.horizontalDistance() < 2.4 && Math.abs(to.y) < 2.4 && to.dot(ahead) > -0.3 && theirs.invulnerable <= 0 && SpellEngine.canHarm(who, foe)) {
					state.superThrown = true;
					if (Strikes.blocks(foe, who.position(), Height.MID)) {
						Strikes.absorb(foe, who, who, "strike", 6);
						return;
					}
					begin(state, theirs, ahead);
					return;
				}
			}
			if (time >= SUPER_MISSED) {
				endSuper(state);
			}
			return;
		}
		// The scene. Neither of them can do anything until it is over.
		theirs.invulnerable = Math.max(theirs.invulnerable, 2);
		state.invulnerable = Math.max(state.invulnerable, 2);
		theirs.stagger = Math.max(theirs.stagger, 3);
		for (int i = 0; i < SCENE_HITS.length; i++) {
			if (time == SCENE_HITS[i]) {
				hit(state, theirs, i);
				if (state.superVictim == null) {
					return; // that was the end of the round
				}
			}
		}
		if (time >= SCENE) {
			endSuper(state);
		}
	}

	private static void begin(CasterState state, CasterState theirs, Vec3 ahead) {
		LivingEntity who = state.caster;
		LivingEntity foe = theirs.caster;
		stand(theirs);
		SpellEngine.stagger(foe, 4);
		state.superVictim = foe;
		state.superTick = 1;
		state.held = true;
		theirs.held = true;
		SpellEngine.setRooted(foe, 200);
		SpellEngine.setRooted(who, 200);
		SpellEngine.impulse(who, Vec3.ZERO);
		SpellEngine.impulse(foe, new Vec3(0, -0.6, 0));
		MagusNetworking.animate(who, "super_scene");
		MagusNetworking.animate(foe, "super_struck");
		MagusSounds.play((ServerLevel) who.level(), foe.position(), MagusSounds.VOID_COLLAPSE, 1.4F, 0.8F);
	}

	private static void hit(CasterState state, CasterState theirs, int which) {
		LivingEntity who = state.caster;
		LivingEntity foe = theirs.caster;
		boolean last = which == SCENE_HITS.length - 1;
		Vec3 ahead = Vec3.directionFromRotation(0, who.getYRot()).multiply(1, 0, 0).normalize();
		Vec3 at = foe.position().add(0, new double[] {1.0, 1.55, 1.2}[which], 0).subtract(ahead.scale(0.2));
		MagusNetworking.effect((ServerLevel) who.level(), FxKind.XRAY, foe, at, ahead, which);
		MagusSounds.play((ServerLevel) who.level(), at, last ? MagusSounds.KICK_IMPACT : MagusSounds.STRIKE_HEAVY, 1.8F, 0.75F - which * 0.05F);
		MagusSounds.play((ServerLevel) who.level(), at, MagusSounds.WALL_BITE, 1.2F, 1.3F);
		theirs.invulnerable = 0;
		if (last) {
			release(state, theirs);
			SpellEngine.strike(who, foe, who, "strike", SCENE_DAMAGE[which], ahead.scale(0.95).add(0, 0.46, 0));
			theirs.hardFall = true;
			if (theirs.tumbling) {
				theirs.stagger = Math.max(theirs.stagger, 20);
			}
		} else {
			// Only the last one can finish anybody.
			float most = Math.max(0, foe.getHealth() - 1);
			if (most > 0.5F) {
				SpellEngine.strike(who, foe, who, "strike", Math.min(SCENE_DAMAGE[which], most), Vec3.ZERO);
			}
		}
	}

	private static void release(CasterState state, CasterState theirs) {
		state.held = false;
		theirs.held = false;
		SpellEngine.setRooted(state.caster, 0);
		SpellEngine.setRooted(theirs.caster, 0);
	}

	/** Also called when a round ends in the middle of one. */
	public static void endSuper(CasterState state) {
		if (state.superTick == 0) {
			return;
		}
		if (state.superVictim != null) {
			release(state, SpellEngine.state(state.superVictim));
		}
		SpellEngine.setRooted(state.caster, 0);
		state.superTick = 0;
		state.superThrown = false;
		state.superVictim = null;
		state.armour = 0;
	}

	// ------------------------------------------------------------------ keeping their distance

	/** How far apart two people standing on the ground have to be. */
	public static final double ELBOW_ROOM = 0.78;

	/** How far to move someone so that they aren't standing in somebody else. Half of it each. */
	public static double apart(double mine, double other, boolean facingRight) {
		double gap = mine - other;
		if (Math.abs(gap) >= ELBOW_ROOM) {
			return 0;
		}
		double way = Math.abs(gap) < 0.02 ? facingRight ? -1 : 1 : Math.signum(gap);
		return way * Math.min(0.2, (ELBOW_ROOM - Math.abs(gap)) / 2);
	}

	/** Whether other people are in the way of them, rather than under or over them. */
	public static boolean solid(CasterState state) {
		return state.caster.onGround() && !state.tumbling && (state.fall == Fall.NONE || state.fall == Fall.RISING);
	}

	// ------------------------------------------------------------------ each tick

	static void tick(CasterState state) {
		if (!state.inArena) {
			return;
		}
		state.wakeTicks++;
		if (state.blockstun > 0 && --state.blockstun == 0) {
			state.sinceBlocked = 0;
		} else {
			state.sinceBlocked++;
		}
		if (state.enhancedTicks > 0 && --state.enhancedTicks == 0) {
			state.enhanced = null;
		}
		if (state.casting != null && !state.inWindup() && state.superTick == 0) {
			state.armour = 0;
		}
		breathe(state);
		fall(state);
		if (state.caster instanceof Mannequin) {
			fly(state);
		}
		superb(state);
	}

	/** Someone who had been blocking hits back the moment they can. */
	static void retaliated(CasterState state) {
		if (state.inArena && state.sinceBlocked <= 2) {
			state.sinceBlocked = 100;
			caller.call(state.caster, "reversal");
		}
	}

	/** Meters for a computer to look at when choosing what to do. */
	public static boolean canBreak(CasterState state) {
		return state.meter >= 2 * BAR && state.stamina >= STAMINA;
	}

	/** Every word that can come up under a name. */
	public static final List<String> CALLS = List.of("tech", "delay", "wakeup", "enhanced", "super", "reversal", "armour", "breaker", "counter");
}
