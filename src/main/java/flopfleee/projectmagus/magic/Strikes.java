package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.entity.BladeEntity;
import flopfleee.projectmagus.entity.FistEntity;
import flopfleee.projectmagus.entity.SoulEntity;
import flopfleee.projectmagus.entity.SpearEntity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Quick blows with the hands: free, weak, and the glue between spells. Three make a string. After that a spell has to
 * land before another string can start in the same combo, so nobody can be punched forever.
 */
public final class Strikes {
	/** Startup is ticks until it lands, recovery is ticks until you can act again if it didn't. */
	public enum Kind {
		JAB(Height.HIGH, 1, 3, 6, 12),
		CROSS(Height.HIGH, 1, 3, 6, 12),
		/** Ends a string and leaves them standing there, open to a spell. */
		HEAVY(Height.MID, 2, 4, 10, 20),
		/** Ends a string by sending them up. */
		LAUNCHER(Height.MID, 1.5F, 4, 11, 20),
		/** Takes the feet away. Slow enough to see coming, and it misses anyone off the ground. */
		SWEEP(Height.LOW, 1.5F, 8, 11, 17),
		/** Ends a string by knocking them away, into a wall if there is one. */
		SHOVE(Height.MID, 1.5F, 4, 11, 12),
		/** A quick kick at the shins. Safe and annoying, but nothing follows it. */
		POKE(Height.LOW, 0.75F, 5, 8, 9),
		/** From a crouch, straight up through the chin. Good against anyone jumping in, and wide open if it misses. */
		UPPERCUT(Height.MID, 2.5F, 6, 16, 20),
		/** A slow chop down over a crouching block, which a string can follow. */
		OVERHEAD(Height.OVERHEAD, 2, 9, 12, 18),
		/** Coming down on them out of a jump. */
		JUMP(Height.OVERHEAD, 1.5F, 3, 8, 14),
		/** Takes hold of them. They have a moment to break it. */
		THROW(Height.THROW, 4, 6, 18, 22),
		// The rest need a controller, where there is a button for each hand and each foot.
		/** A straight kick to the middle. Slower than a jab, and nobody can duck it. */
		KICK(Height.MID, 1.25F, 5, 8, 13),
		/** A big kick round to the head, that sends them away. */
		ROUNDHOUSE(Height.HIGH, 2.25F, 7, 12, 16),
		/** A punch from a crouch. The quickest thing that there is from down there. */
		BODY_BLOW(Height.MID, 0.75F, 4, 8, 10),
		/** Foot first out of a jump. Reaches further than a fist, and pushes them back. */
		FLYING_KICK(Height.OVERHEAD, 1.75F, 4, 9, 12);

		public final Height height;
		public final float damage;
		public final int startup;
		public final int recovery;
		public final int stun;

		Kind(Height height, float damage, int startup, int recovery, int stun) {
			this.height = height;
			this.damage = damage;
			this.startup = startup;
			this.recovery = recovery;
			this.stun = stun;
		}

		/** Whether a spell has to come next. */
		public boolean endsString() {
			return switch (this) {
				case JAB, CROSS, OVERHEAD, JUMP, POKE, KICK, BODY_BLOW, FLYING_KICK -> false;
				default -> true;
			};
		}

		public boolean heavy() {
			return this != JAB && this != CROSS && this != POKE && this != KICK && this != BODY_BLOW;
		}

		public String animation() {
			return "strike_" + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/**
	 * The strike button, and what was held with it.
	 *
	 * @param back away from them: an overhead to start with, a launcher to finish with
	 * @param low crouching: a poke, a sweep with back, an uppercut with forward
	 * @param rush sprinting: a string ends with a shove
	 * @param forward towards them
	 * @param grab blocking: a throw
	 * @param limb which one of them it was, on a controller: 1 and 2 are the fists and 3 and 4 the feet. 0 if there is only the one button
	 */
	public record Press(boolean back, boolean low, boolean rush, boolean forward, boolean grab, int limb) {
		public Press(boolean back, boolean low, boolean rush, boolean forward, boolean grab) {
			this(back, low, rush, forward, grab, 0);
		}
	}

	public static final int STRING = 3;
	public static final double REACH = 3.3;
	/** How far away a strike will still step in from. */
	public static final double STEP_IN = 4.6;
	private static final int BUFFER = 7;
	private static final float MANA = 4;
	private static final double THROW_REACH = 2.7;
	/** How long someone has to break a throw. */
	public static final int THROW_ESCAPE = 9;
	/** How much of a spell gets through the right block. */
	private static final float CHIP = 0.15F;

	/** Told about every strike as it starts, so a sparring partner can try to guard. */
	public static BiConsumer<CasterState, Kind> listener = (state, kind) -> {
	};

	private Strikes() {
	}

	public static boolean press(LivingEntity caster, boolean back, boolean low, boolean rush) {
		return press(caster, new Press(back, low, rush, false, false));
	}

	/** @return whether a strike started, or will as soon as the last one is done */
	public static boolean press(LivingEntity caster, Press press) {
		if (!caster.isAlive() || caster.isSpectator() || !(caster.level() instanceof ServerLevel)) {
			return false;
		}
		CasterState state = SpellEngine.state(caster);
		if (state.clash != null) {
			state.clash.push(caster);
			return true;
		}
		if (state.grabbedBy != null) {
			breakThrow(state);
			return true;
		}
		if (Ringcraft.fromTheFloor(state, null, Vec3.ZERO, press)) {
			return true;
		}
		if (state.superTick > 0) {
			return false;
		}
		if (state.blockstun > 0) {
			state.strikeBuffer = BUFFER;
			state.strikePress = press;
			return true;
		}
		if (state.held || state.stagger > 0 || state.frozen > 0 || state.chain != null || state.guardTicks > 0 || Arcana.forbidsAttack(state) || Arcana.isStatue(state) || Arcana.isShadow(state)) {
			return false;
		}
		if (state.strike != null && !ready(state) || state.casting != null && !SpellEngine.canChain(state)) {
			state.strikeBuffer = BUFFER;
			state.strikePress = press;
			return true;
		}
		int step = step(state);
		if (step >= STRING) {
			return false; // land a spell first
		}
		start(state, choose(state, press, step));
		return true;
	}

	private static Kind choose(CasterState state, Press press, int step) {
		LivingEntity target = target(state);
		// The slower openers are for getting past a block. Once a combo is going, the buttons are the ones for keeping it going.
		boolean opening = step == 0 && (target == null || SpellEngine.state(target).comboHits == 0);
		if (opening && !state.caster.onGround() && (target == null || target.onGround())) {
			return press.limb > 2 ? Kind.FLYING_KICK : Kind.JUMP;
		}
		if (opening && press.grab && state.caster.onGround()) {
			state.throwBack = press.back;
			return Kind.THROW;
		}
		if (press.limb > 0) {
			return limb(press, step, opening);
		}
		if (press.low) {
			return press.forward ? Kind.UPPERCUT : opening && !press.back ? Kind.POKE : Kind.SWEEP;
		}
		if (opening && press.back) {
			return Kind.OVERHEAD;
		}
		return step == 0 ? Kind.JAB : step == 1 ? Kind.CROSS : press.back ? Kind.LAUNCHER : press.rush ? Kind.SHOVE : Kind.HEAVY;
	}

	/** With four buttons, what somebody does is the one they pressed, and which way they were holding. */
	private static Kind limb(Press press, int step, boolean opening) {
		if (press.low) {
			return switch (press.limb) {
				case 1 -> Kind.BODY_BLOW;
				case 2 -> Kind.UPPERCUT;
				case 3 -> opening ? Kind.POKE : Kind.SWEEP;
				default -> Kind.SWEEP;
			};
		}
		if (press.back && press.limb == 4) {
			return Kind.SWEEP;
		}
		if (step < 2) {
			return switch (press.limb) {
				case 1 -> step == 0 ? Kind.JAB : Kind.CROSS;
				case 2 -> opening && press.back ? Kind.OVERHEAD : Kind.CROSS;
				case 3 -> Kind.KICK;
				default -> Kind.ROUNDHOUSE;
			};
		}
		return switch (press.limb) {
			case 1 -> Kind.HEAVY;
			case 2 -> Kind.LAUNCHER;
			case 3 -> Kind.SHOVE;
			default -> Kind.ROUNDHOUSE;
		};
	}

	/** Strikes need an empty hand, or a grimoire in it. With anything else, the attack button does what it always did. */
	public static boolean handsFree(LivingEntity caster) {
		return !caster.level().isClientSide() && SpellEngine.state(caster).inArena || caster.getMainHandItem().isEmpty() || caster.getMainHandItem().is(MagusItems.GRIMOIRE);
	}

	/** How many strikes of the string have landed. Three means a spell has to land next. */
	public static int step(CasterState state) {
		if (state.blockedString > 0) {
			return state.strikeStep; // still in the string, even though a block is taking it
		}
		if (state.strikeVictim == null || !state.strikeVictim.isAlive() || SpellEngine.state(state.strikeVictim).comboHits == 0) {
			state.strikeStep = 0;
			state.strikeVictim = null;
		}
		return state.strikeStep;
	}

	/** Whether the strike in progress is far enough along to flow into something else. */
	static boolean ready(CasterState state) {
		return state.strike == null || state.strike != Kind.POKE && state.grabbing == null && (state.strikeLanded || state.strikeBlocked) && state.strikeTick > state.strike.startup;
	}

	private static void start(CasterState state, Kind kind) {
		LivingEntity caster = state.caster;
		if (state.casting != null) {
			SpellEngine.endCast(state);
		}
		state.strike = kind;
		state.strikeTick = 0;
		state.strikeLanded = false;
		state.strikeBlocked = false;
		state.strikeThrown = false;
		state.strikeBuffer = 0;
		Ringcraft.retaliated(state);
		LivingEntity target = target(state);
		if (target != null && !((kind == Kind.JUMP || kind == Kind.FLYING_KICK) && state.inArena)) {
			stepIn(caster, target);
		}
		Decoys.reveal(state);
		Arcana.attacked(state);
		listener.accept(state, kind);
		warn(caster, kind);
		MagusNetworking.animate(caster, kind.animation());
		MagusSounds.play((ServerLevel) caster.level(), caster.position(), MagusSounds.STRIKE_SWING, 0.8F, 0.9F + caster.getRandom().nextFloat() * 0.25F);
	}

	/** A glint on the ones that need the right answer: amber overhead, blue at the feet, green for a throw. */
	private static void warn(LivingEntity caster, Kind kind) {
		if (kind == Kind.OVERHEAD || kind == Kind.SWEEP || kind == Kind.THROW) {
			Vec3 at = caster.position().add(Vec3.directionFromRotation(0, caster.getYRot()).scale(0.4))
					.add(0, kind == Kind.OVERHEAD ? 2.1 : kind == Kind.SWEEP ? 0.2 : 1.1, 0);
			((ServerLevel) caster.level()).sendParticles(new DustParticleOptions(kind.height.colour, 1.1F), at.x, at.y, at.z, 9, 0.22, 0.06, 0.22, 0);
		}
	}

	private static LivingEntity target(CasterState state) {
		LivingEntity target = state.forcedTarget != null ? Decoys.seenAs(state.forcedTarget) : Targeting.find(state.caster, STEP_IN + 1);
		return target != null && target.distanceTo(state.caster) - girth(target) <= STEP_IN + 1 ? target : null;
	}

	/** How much closer the edge of someone is than the middle of them, compared with a person. */
	private static double girth(LivingEntity entity) {
		return Math.max(0, entity.getBbWidth() / 2 - 0.4);
	}

	/** Closes a small gap, and follows them up into the air. */
	private static void stepIn(LivingEntity caster, LivingEntity target) {
		Vec3 to = target.position().subtract(caster.position());
		double gap = to.horizontalDistance() - 1.5 - girth(target);
		boolean aloft = !target.onGround() && (to.y > 0.5 || !caster.onGround());
		if (gap < 0.1 && !aloft) {
			return;
		}
		Vec3 way = new Vec3(to.x, 0, to.z).normalize().scale(Math.clamp(gap * 0.34, 0, 0.72));
		double up = aloft ? Math.clamp(to.y * 0.3 + 0.14, 0.12, 0.72) : caster.getDeltaMovement().y;
		SpellEngine.impulse(caster, new Vec3(way.x, up, way.z));
		if (aloft) {
			SpellEngine.state(caster).featherFall = Math.max(SpellEngine.state(caster).featherFall, 30);
		}
	}

	static void tick(CasterState state) {
		if (state.guardTicks > 0) {
			state.guardTicks--;
		}
		if (state.strikeBuffer > 0) {
			state.strikeBuffer--;
		}
		if (state.blockedString > 0 && --state.blockedString == 0) {
			state.strikeStep = 0;
		}
		hold(state);
		pose(state);
		act(state);
		if (state.strikeBuffer > 0 && state.blockstun <= 0 && ready(state) && (state.casting == null || SpellEngine.canChain(state))) {
			state.strikeBuffer = 0;
			press(state.caster, state.strikePress);
		}
	}

	/** Moves the strike in progress on by a tick. */
	static void act(CasterState state) {
		if (state.strike != null) {
			state.strikeTick++;
			if (state.strikeTick == state.strike.startup && !state.strikeThrown) {
				state.strikeThrown = true;
				land(state);
			} else if (state.inArena && (state.strike == Kind.JUMP || state.strike == Kind.FLYING_KICK) && state.strikeThrown && !state.strikeLanded && !state.strikeBlocked && !state.caster.onGround()) {
				land(state); // out there all the way down
				if (state.strike != null) {
					state.strikeTick = Math.min(state.strikeTick, state.strike.startup + 1);
				}
			}
			if (state.strike != null && state.strikeTick >= state.strike.startup + state.strike.recovery) {
				state.strike = null;
			}
		}
	}

	static void cancel(CasterState state) {
		letGo(state);
		state.strike = null;
		state.strikeBuffer = 0;
	}

	// ------------------------------------------------------------------ blocking

	/** Whether they have their hands up at all, whatever is coming. */
	private static boolean raised(CasterState state) {
		LivingEntity victim = state.caster;
		return (state.guardTicks > 0 || state.blocking || state.blockstun > 0) && state.fall == Ringcraft.Fall.NONE && !state.tumbling && state.superTick == 0 && state.stagger <= 0 && state.frozen <= 0 && state.casting == null && state.strike == null
				&& state.grabbedBy == null && !state.held && victim.onGround();
	}

	/** Blocking, and facing whoever this is. */
	public static boolean isGuarding(LivingEntity victim, Vec3 from) {
		if (!raised(SpellEngine.state(victim))) {
			return false;
		}
		Vec3 to = from.subtract(victim.getEyePosition()).multiply(1, 0, 1).normalize();
		return Vec3.directionFromRotation(0, victim.getYRot()).dot(to) > 0.2;
	}

	/** Low enough for a high attack to go over, blocking or not. */
	public static boolean isDucking(LivingEntity victim) {
		CasterState state = SpellEngine.state(victim);
		if (!victim.onGround() || state.stagger > 0 || state.frozen > 0 || state.grabbedBy != null) {
			return false;
		}
		if (state.strike != null) {
			return state.strike == Kind.POKE || state.strike == Kind.BODY_BLOW || state.strike == Kind.SWEEP || state.strike == Kind.UPPERCUT && state.strikeTick < Kind.UPPERCUT.startup;
		}
		return state.casting == null && crouched(state);
	}

	private static boolean crouched(CasterState state) {
		return state.caster instanceof Player player ? player.isShiftKeyDown() : state.guardTicks > 0 && state.guardLow;
	}

	/** Whether the right block is up for this attack. A player who guessed wrong is told what it was. */
	public static boolean blocks(LivingEntity victim, Vec3 from, Height height) {
		// Something coming down on top of them has no real front or back.
		boolean above = height == Height.OVERHEAD && from.subtract(victim.position()).horizontalDistance() < 2 && raised(SpellEngine.state(victim));
		if (!above && !isGuarding(victim, from)) {
			return false;
		}
		if (height.stoppedBy(crouched(SpellEngine.state(victim)))) {
			return true;
		}
		if (victim instanceof ServerPlayer player && height != Height.THROW) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus." + (height == Height.LOW ? "low" : "overhead")).withColor(height.colour));
		}
		return false;
	}

	/** A spell met the right block: a little of it gets through, but never enough to finish anyone. */
	public static void absorb(LivingEntity victim, LivingEntity caster, Entity direct, String spell, float damage) {
		CasterState state = SpellEngine.state(victim);
		if (direct instanceof BladeEntity || direct instanceof SoulEntity || direct instanceof FistEntity || direct instanceof SpearEntity) {
			direct.discard(); // it stops here
		}
		int now = victim.tickCount;
		if (spell.equals(state.blockedSpell) && now - state.blockedAt < 12) {
			return; // one spell, one bite, however many times it touches them
		}
		state.blockedSpell = spell;
		state.blockedAt = now;
		victim.setHealth(Math.max(Math.min(victim.getHealth(), 1), victim.getHealth() - damage * CHIP));
		blocked(victim, caster.position().subtract(victim.position()).multiply(1, 0, 1).normalize());
		stick(state, caster, 11, 0.3);
	}

	/** In 2D, a block holds whoever is behind it for a moment, and slides them back. */
	private static void stick(CasterState state, LivingEntity by, int ticks, double slide) {
		if (!state.inArena) {
			return;
		}
		LivingEntity victim = state.caster;
		state.blockstun = Math.max(state.blockstun, ticks);
		if (state.rooted < ticks) {
			SpellEngine.setRooted(victim, ticks);
		}
		Vec3 away = victim.position().subtract(by.position()).multiply(1, 0, 0).normalize();
		SpellEngine.impulse(victim, away.scale(slide));
		Ringcraft.gain(victim, 5);
		Ringcraft.gain(by, 4);
	}

	private static void blocked(LivingEntity victim, Vec3 towards) {
		CasterState state = SpellEngine.state(victim);
		ServerLevel level = (ServerLevel) victim.level();
		boolean low = crouched(state);
		MagusNetworking.animate(victim, low ? "guard_low" : "guard");
		state.guardPose = -1;
		state.guardPoseTicks = 9;
		flopfleee.projectmagus.gear.Knacks.blocked(victim);
		MagusSounds.play(level, victim.getBoundingBox().getCenter(), MagusSounds.STRIKE_GUARD, 1.1F, 0.95F + victim.getRandom().nextFloat() * 0.1F);
		MagusNetworking.effect(level, FxKind.GUARD, victim, victim.getEyePosition().subtract(0, low ? 0.6 : 0.35, 0).add(towards.scale(0.5)), towards, 1);
	}

	/** Shows the block being held, and lets it drop. */
	private static void pose(CasterState state) {
		if (state.guardPoseTicks > 0 && --state.guardPoseTicks > 0) {
			return;
		}
		int wanted = !raised(state) ? 0 : crouched(state) ? 2 : 1;
		if (state.caster instanceof Mannequin mage) {
			Pose pose = wanted == 2 ? Pose.CROUCHING : Pose.STANDING;
			if (mage.getPose() != pose && (wanted == 2 || state.guardPose != 0)) {
				mage.setPose(pose);
			}
		}
		if (wanted != state.guardPose) {
			if (wanted > 0) {
				MagusNetworking.animate(state.caster, wanted == 2 ? "block_low" : "block");
			} else if (state.stagger <= 0 && state.casting == null && state.strike == null && state.grabbedBy == null && !state.held) {
				MagusNetworking.animate(state.caster, ""); // anything else has an animation of its own
			}
			state.guardPose = wanted;
		}
	}

	// ------------------------------------------------------------------ throws

	private static void grab(CasterState state, LivingEntity victim) {
		LivingEntity caster = state.caster;
		CasterState theirs = SpellEngine.state(victim);
		if (!victim.onGround() || theirs.stagger > 0 || theirs.grabbing != null || theirs.invulnerable > 0 || theirs.comboSpent || Arcana.isStatue(theirs) || Arcana.isShadow(theirs)
				|| victim.getBbWidth() > 1.4F || victim.distanceTo(caster) > THROW_REACH) {
			return;
		}
		SpellEngine.stagger(victim, 1); // whatever they were doing, they aren't now
		state.grabbing = victim;
		state.grabTicks = THROW_ESCAPE;
		theirs.grabbedBy = caster;
		SpellEngine.setRooted(victim, THROW_ESCAPE + 1);
		SpellEngine.setRooted(caster, THROW_ESCAPE + 1);
		MagusNetworking.animate(victim, "grabbed");
		MagusSounds.play((ServerLevel) caster.level(), victim.position(), MagusSounds.STRIKE_HIT, 0.9F, 0.7F);
		if (victim instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.throw").withColor(Height.THROW.colour));
		}
	}

	private static void letGo(CasterState state) {
		if (state.grabbing != null) {
			SpellEngine.state(state.grabbing).grabbedBy = null;
			SpellEngine.setRooted(state.grabbing, 0);
			SpellEngine.setRooted(state.caster, 0);
			state.grabbing = null;
		}
	}

	/** Counts down to the throw itself. */
	private static void hold(CasterState state) {
		if (state.grabbedBy != null && SpellEngine.state(state.grabbedBy).grabbing != state.caster) {
			state.grabbedBy = null;
		}
		LivingEntity victim = state.grabbing;
		if (victim == null) {
			return;
		}
		if (state.strike != Kind.THROW || !victim.isAlive() || victim.level() != state.caster.level() || victim.distanceTo(state.caster) > THROW_REACH + 1.5) {
			letGo(state);
			return;
		}
		if (--state.grabTicks > 0) {
			return;
		}
		letGo(state);
		Vec3 flat = Vec3.directionFromRotation(0, state.caster.getYRot()).scale(state.throwBack ? -1 : 1);
		if (state.throwBack) {
			// Swung round and let go of on the other side.
			Vec3 behind = state.caster.position().add(flat.scale(0.9));
			if (victim instanceof ServerPlayer player) {
				player.teleportTo(player.level(), behind.x, behind.y, behind.z, java.util.Set.of(), player.getYRot(), player.getXRot(), false);
			} else {
				victim.setPos(behind);
			}
		}
		if (SpellEngine.strike(state.caster, victim, state.caster, "strike", Kind.THROW.damage, flat.scale(0.6).add(0, 0.46, 0))) {
			landed(state, Kind.THROW, victim, flat);
			SpellEngine.state(victim).hardFall = true;
			MagusNetworking.animate(victim, "juggled");
		}
	}

	/** Pressing strike in time gets them both out of it, with nobody hurt and nobody ahead. */
	private static void breakThrow(CasterState state) {
		LivingEntity caster = state.caster;
		LivingEntity by = state.grabbedBy;
		CasterState theirs = SpellEngine.state(by);
		letGo(theirs);
		cancel(theirs);
		Vec3 away = caster.position().subtract(by.position()).multiply(1, 0, 1).normalize();
		SpellEngine.impulse(caster, away.scale(0.5).add(0, 0.16, 0));
		SpellEngine.impulse(by, away.scale(-0.5).add(0, 0.16, 0));
		blocked(caster, away.scale(-1));
		MagusNetworking.animate(by, "guard");
	}

	private static void land(CasterState state) {
		LivingEntity caster = state.caster;
		ServerLevel level = (ServerLevel) caster.level();
		Kind kind = state.strike;
		Vec3 eye = caster.getEyePosition();
		Vec3 look = caster.getLookAngle();
		LivingEntity victim = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(REACH), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 centre = Titan.middle(candidate, caster);
			double distance = centre.distanceTo(eye);
			if (distance < nearest && SpellActions.inCone(eye, look, centre, REACH, 0.55) && Wards.wallBetween(level, eye, centre, caster) == null && caster.hasLineOfSight(candidate)) {
				nearest = distance;
				victim = candidate;
			}
		}
		if (victim == null || kind.height == Height.LOW && !victim.onGround() || kind.height == Height.HIGH && isDucking(victim)) {
			return;
		}
		if (kind == Kind.THROW) {
			grab(state, victim);
			return;
		}
		Vec3 centre = Titan.middle(victim, caster);
		if (Wards.isParrying(victim, eye)) {
			Wards.parried(victim, victim.getEyePosition());
			SpellEngine.stagger(caster, 22);
			return;
		}
		if (blocks(victim, eye, kind.height)) {
			// Nobody is hurt, but whoever blocked gets to go first.
			Vec3 back = caster.position().subtract(victim.position()).multiply(1, 0, 1).normalize();
			if (state.inArena) {
				// The string can carry on into the block, but only the once, and the end of it leaves them open.
				state.strikeBlocked = true;
				state.strikeStep = kind.endsString() ? STRING : kind == Kind.POKE ? 0 : state.strikeStep + 1;
				state.blockedString = 16;
				blocked(victim, back);
				stick(SpellEngine.state(victim), caster, kind.heavy() ? 9 : 7, kind.heavy() ? 0.34 : 0.2);
				return;
			}
			SpellEngine.impulse(caster, back.scale(0.32).add(0, 0.05, 0));
			state.strikeBuffer = 0;
			state.strikeTick = Math.min(state.strikeTick, kind.startup + kind.recovery - 10);
			blocked(victim, back);
			return;
		}
		CasterState theirs = SpellEngine.state(victim);
		boolean aloft = !victim.onGround();
		double drift = Math.max(0.08, 0.3 - 0.012 * theirs.comboHits); // the longer it goes on, the heavier they get
		Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
		Vec3 knock = switch (kind) {
			case JAB, CROSS, BODY_BLOW -> aloft ? flat.scale(0.05).add(0, drift, 0) : flat.scale(0.06).add(0, 0.02, 0);
			case KICK -> aloft ? flat.scale(0.08).add(0, drift, 0) : flat.scale(0.12).add(0, 0.03, 0);
			case ROUNDHOUSE -> flat.scale(0.82).add(0, aloft ? drift + 0.12 : 0.24, 0);
			case FLYING_KICK -> aloft ? flat.scale(0.5).add(0, -0.1, 0) : flat.scale(0.3).add(0, 0.05, 0);
			case HEAVY -> aloft ? flat.scale(0.1).add(0, drift + 0.08, 0) : flat.scale(0.14).add(0, 0.05, 0);
			case LAUNCHER -> flat.scale(0.1).add(0, 0.8, 0);
			case SWEEP -> flat.scale(0.08).add(0, 0.26, 0);
			case SHOVE -> flat.scale(1.05).add(0, 0.32, 0);
			case POKE -> flat.scale(0.22).add(0, 0.02, 0);
			case UPPERCUT -> flat.scale(0.08).add(0, 0.86, 0);
			case OVERHEAD, JUMP -> aloft ? flat.scale(0.05).add(0, -0.3, 0) : flat.scale(0.06).add(0, 0.02, 0);
			case THROW -> Vec3.ZERO;
		};
		if (!SpellEngine.strike(caster, victim, caster, "strike", kind.damage, knock)) {
			return;
		}
		landed(state, kind, victim, knock.lengthSqr() < 0.02 ? look : knock.normalize());
		if (kind.heavy()) {
			flopfleee.projectmagus.gear.Gear.slag(caster, victim);
		}
		if (theirs.inArena && (kind == Kind.SWEEP || aloft && (kind == Kind.OVERHEAD || kind == Kind.JUMP))) {
			theirs.hardFall = true;
		}
		if (kind == Kind.LAUNCHER || kind == Kind.UPPERCUT || kind == Kind.SWEEP || aloft) {
			MagusNetworking.animate(victim, "juggled");
		}
		if (aloft && !caster.onGround()) {
			SpellEngine.impulse(caster, new Vec3(caster.getDeltaMovement().x * 0.4, drift, caster.getDeltaMovement().z * 0.4)); // hang there with them
		}
	}

	/** What every strike that gets through has in common. The one who threw it may already have been knocked out of it, if the blow came back at them. */
	private static void landed(CasterState state, Kind kind, LivingEntity victim, Vec3 way) {
		ServerLevel level = (ServerLevel) victim.level();
		Vec3 centre = Titan.middle(victim, state.caster);
		SpellEngine.stagger(victim, kind.stun);
		state.strikeLanded = true;
		state.strikeVictim = victim;
		state.strikeStep = kind.endsString() ? STRING : kind == Kind.POKE ? 0 : state.strikeStep + 1;
		state.mana = Math.min(state.maxMana, state.mana + MANA);
		state.dirty = true;
		MagusSounds.play(level, centre, kind.heavy() ? MagusSounds.STRIKE_HEAVY : MagusSounds.STRIKE_HIT, kind.heavy() ? 1.2F : 1, 0.92F + 0.04F * Math.min(8, SpellEngine.state(victim).comboHits));
		Vec3 at = centre.add(state.caster.getEyePosition().subtract(centre).normalize().scale(0.35)).add(0, kind.height == Height.LOW ? -0.6 : kind.height == Height.OVERHEAD ? 0.5 : 0, 0);
		MagusNetworking.effect(level, FxKind.STRIKE, state.caster, at, way, kind.ordinal());
	}
}
