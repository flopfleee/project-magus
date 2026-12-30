package flopfleee.projectmagus.magic;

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
		JAB(1, 3, 6, 12),
		CROSS(1, 3, 6, 12),
		/** Ends a string and leaves them standing there, open to a spell. */
		HEAVY(2, 4, 10, 20),
		/** Ends a string by sending them up. */
		LAUNCHER(1.5F, 4, 11, 20),
		/** Goes under a guard. Slower on its own, and it misses anyone off the ground. */
		SWEEP(1.5F, 6, 11, 17),
		/** Ends a string by knocking them away, into a wall if there is one. */
		SHOVE(1.5F, 4, 11, 12);

		public final float damage;
		public final int startup;
		public final int recovery;
		public final int stun;

		Kind(float damage, int startup, int recovery, int stun) {
			this.damage = damage;
			this.startup = startup;
			this.recovery = recovery;
			this.stun = stun;
		}

		public String animation() {
			return "strike_" + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public static final int STRING = 3;
	public static final double REACH = 3.3;
	/** How far away a strike will still step in from. */
	public static final double STEP_IN = 4.6;
	private static final int BUFFER = 7;
	private static final float MANA = 4;

	/** Told about every strike as it starts, so a sparring partner can try to guard. */
	public static BiConsumer<CasterState, Kind> listener = (state, kind) -> {
	};

	private Strikes() {
	}

	/**
	 * The strike button.
	 *
	 * @param back holding back: a string ends with a launcher
	 * @param low sneaking: a sweep, at any point
	 * @param rush sprinting: a string ends with a shove
	 * @return whether a strike started, or will as soon as the last one is done
	 */
	public static boolean press(LivingEntity caster, boolean back, boolean low, boolean rush) {
		if (!caster.isAlive() || caster.isSpectator() || !(caster.level() instanceof ServerLevel)) {
			return false;
		}
		CasterState state = SpellEngine.state(caster);
		if (state.held || state.stagger > 0 || state.frozen > 0 || state.chain != null || state.guardTicks > 0 || Arcana.forbidsAttack(state) || Arcana.isStatue(state) || Arcana.isShadow(state)) {
			return false;
		}
		if (state.strike != null && !ready(state) || state.casting != null && !SpellEngine.canChain(state)) {
			state.strikeBuffer = BUFFER;
			state.strikeBack = back;
			state.strikeLow = low;
			state.strikeRush = rush;
			return true;
		}
		int step = step(state);
		if (step >= STRING) {
			return false; // land a spell first
		}
		start(state, low ? Kind.SWEEP : step == 0 ? Kind.JAB : step == 1 ? Kind.CROSS : back ? Kind.LAUNCHER : rush ? Kind.SHOVE : Kind.HEAVY);
		return true;
	}

	/** Strikes need an empty hand, or a grimoire in it. With anything else, the attack button does what it always did. */
	public static boolean handsFree(LivingEntity caster) {
		return !caster.level().isClientSide() && SpellEngine.state(caster).inArena || caster.getMainHandItem().isEmpty() || caster.getMainHandItem().is(MagusItems.GRIMOIRE);
	}

	/** How many strikes of the string have landed. Three means a spell has to land next. */
	public static int step(CasterState state) {
		if (state.strikeVictim == null || !state.strikeVictim.isAlive() || SpellEngine.state(state.strikeVictim).comboHits == 0) {
			state.strikeStep = 0;
			state.strikeVictim = null;
		}
		return state.strikeStep;
	}

	/** Whether the strike in progress is far enough along to flow into something else. */
	static boolean ready(CasterState state) {
		return state.strike == null || state.strikeLanded && state.strikeTick > state.strike.startup;
	}

	private static void start(CasterState state, Kind kind) {
		LivingEntity caster = state.caster;
		if (state.casting != null) {
			SpellEngine.endCast(state);
		}
		state.strike = kind;
		state.strikeTick = 0;
		state.strikeLanded = false;
		state.strikeThrown = false;
		state.strikeBuffer = 0;
		LivingEntity target = target(state);
		if (target != null) {
			stepIn(caster, target);
		}
		Decoys.reveal(state);
		Arcana.attacked(state);
		listener.accept(state, kind);
		MagusNetworking.animate(caster, kind.animation());
		MagusSounds.play((ServerLevel) caster.level(), caster.position(), MagusSounds.STRIKE_SWING, 0.8F, 0.9F + caster.getRandom().nextFloat() * 0.25F);
	}

	private static LivingEntity target(CasterState state) {
		LivingEntity target = state.forcedTarget != null ? Decoys.seenAs(state.forcedTarget) : Targeting.find(state.caster, STEP_IN + 1);
		return target != null && target.distanceTo(state.caster) <= STEP_IN + 1 ? target : null;
	}

	/** Closes a small gap, and follows them up into the air. */
	private static void stepIn(LivingEntity caster, LivingEntity target) {
		Vec3 to = target.position().subtract(caster.position());
		double gap = to.horizontalDistance() - 1.5;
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
		if (state.strike != null) {
			state.strikeTick++;
			if (state.strikeTick == state.strike.startup && !state.strikeThrown) {
				state.strikeThrown = true;
				land(state);
			}
			if (state.strike != null && state.strikeTick >= state.strike.startup + state.strike.recovery) {
				state.strike = null;
			}
		}
		if (state.strikeBuffer > 0 && ready(state) && (state.casting == null || SpellEngine.canChain(state))) {
			state.strikeBuffer = 0;
			press(state.caster, state.strikeBack, state.strikeLow, state.strikeRush);
		}
	}

	static void cancel(CasterState state) {
		state.strike = null;
		state.strikeBuffer = 0;
	}

	/** Holding still behind raised hands, facing the blow. Players do it by sneaking. */
	public static boolean isGuarding(LivingEntity victim, Vec3 from) {
		CasterState state = SpellEngine.state(victim);
		if (state.stagger > 0 || state.frozen > 0 || state.casting != null || state.strike != null || !victim.onGround()
				|| !(state.guardTicks > 0 || victim instanceof net.minecraft.world.entity.player.Player player && player.isShiftKeyDown() && (state.inArena || Spellbook.of(player).awakened()))) {
			return false;
		}
		Vec3 to = from.subtract(victim.getEyePosition()).multiply(1, 0, 1).normalize();
		return Vec3.directionFromRotation(0, victim.getYRot()).dot(to) > 0.2;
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
			Vec3 centre = candidate.getBoundingBox().getCenter();
			double distance = centre.distanceTo(eye);
			if (distance < nearest && SpellActions.inCone(eye, look, centre, REACH, 0.55) && Wards.wallBetween(level, eye, centre, caster) == null && caster.hasLineOfSight(candidate)) {
				nearest = distance;
				victim = candidate;
			}
		}
		if (victim == null || kind == Kind.SWEEP && !victim.onGround()) {
			return;
		}
		Vec3 centre = victim.getBoundingBox().getCenter();
		if (Wards.isParrying(victim, eye)) {
			Wards.parried(victim, victim.getEyePosition());
			SpellEngine.stagger(caster, 22);
			return;
		}
		if (kind != Kind.SWEEP && isGuarding(victim, eye)) {
			// Nobody is hurt, but whoever blocked gets to go first.
			Vec3 back = caster.position().subtract(victim.position()).multiply(1, 0, 1).normalize();
			SpellEngine.impulse(caster, back.scale(0.32).add(0, 0.05, 0));
			state.strikeBuffer = 0;
			state.strikeTick = Math.min(state.strikeTick, kind.startup + kind.recovery - 10);
			MagusNetworking.animate(victim, "guard");
			MagusSounds.play(level, centre, MagusSounds.STRIKE_GUARD, 1.1F, 0.95F + caster.getRandom().nextFloat() * 0.1F);
			MagusNetworking.effect(level, FxKind.GUARD, victim, victim.getEyePosition().subtract(0, 0.35, 0).add(back.scale(0.5)), back, 1);
			return;
		}
		CasterState theirs = SpellEngine.state(victim);
		boolean aloft = !victim.onGround();
		double drift = Math.max(0.08, 0.3 - 0.012 * theirs.comboHits); // the longer it goes on, the heavier they get
		Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
		Vec3 knock = switch (kind) {
			case JAB, CROSS -> aloft ? flat.scale(0.05).add(0, drift, 0) : flat.scale(0.06).add(0, 0.02, 0);
			case HEAVY -> aloft ? flat.scale(0.1).add(0, drift + 0.08, 0) : flat.scale(0.14).add(0, 0.05, 0);
			case LAUNCHER -> flat.scale(0.1).add(0, 0.8, 0);
			case SWEEP -> flat.scale(0.08).add(0, 0.26, 0);
			case SHOVE -> flat.scale(1.05).add(0, 0.32, 0);
		};
		if (!SpellEngine.strike(caster, victim, caster, "strike", kind.damage, knock)) {
			return;
		}
		SpellEngine.stagger(victim, kind.stun);
		if (kind == Kind.LAUNCHER || kind == Kind.SWEEP || aloft) {
			MagusNetworking.animate(victim, "juggled");
		}
		if (aloft && !caster.onGround()) {
			SpellEngine.impulse(caster, new Vec3(caster.getDeltaMovement().x * 0.4, drift, caster.getDeltaMovement().z * 0.4)); // hang there with them
		}
		state.strikeLanded = true;
		state.strikeVictim = victim;
		state.strikeStep = kind.ordinal() >= Kind.HEAVY.ordinal() ? STRING : state.strikeStep + 1;
		state.mana = Math.min(state.maxMana, state.mana + MANA);
		state.dirty = true;
		boolean heavy = kind.ordinal() >= Kind.HEAVY.ordinal();
		MagusSounds.play(level, centre, heavy ? MagusSounds.STRIKE_HEAVY : MagusSounds.STRIKE_HIT, heavy ? 1.2F : 1, 0.92F + 0.04F * Math.min(8, theirs.comboHits));
		MagusNetworking.effect(level, FxKind.STRIKE, caster, centre.add(eye.subtract(centre).normalize().scale(0.35)), knock.lengthSqr() < 0.02 ? look : knock.normalize(), kind.ordinal());
	}
}
