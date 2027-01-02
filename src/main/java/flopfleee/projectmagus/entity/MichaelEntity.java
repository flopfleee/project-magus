package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.duel.Reflection;
import flopfleee.projectmagus.heaven.Heaven;
import flopfleee.projectmagus.heaven.SilverCity;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Titan;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Michael Demiurgos, who gave shape to everything the Creator thought of. He isn't angry with anybody. He fights with a
 * sword and a shield, close to, and shows every blow before he throws it, because he would like them to pass; then he has
 * them fight themselves; then he opens his wings. Nobody kills him. He decides that he has seen enough.
 */
public class MichaelEntity extends Monster implements Titan {
	public enum Act {
		NONE(0, 0),
		/** One wide cut. */
		SWEEP(38, 1),
		/** Left, right, and over the top. */
		COMBO(80, 0),
		/** From a long way off, in a straight line. */
		THRUST(50, 0),
		/** With the shield. */
		BASH(38, 1),
		/** Waits behind the shield for somebody to hit it. */
		GUARD(62, 0),
		RIPOSTE(28, 0),
		/** Spears of light, where you are and where you are going. */
		SPEARS(86, 0),
		/** His guard has been broken. */
		KNEEL(84, 0),
		/** Stands over the gate and watches somebody fight themselves. */
		MIRROR(0, 0),
		/** Six of them. */
		UNFOLD(96, 0),
		/** Straight up, and then straight down. */
		DIVE(88, 3),
		/** From one side of the city to the other, sword first. */
		PASS(92, 3),
		/** Folds the wings round himself, and throws them open. */
		FEATHERS(70, 3),
		/** The sword becomes a great deal longer, and goes round at ankle height. */
		DAY(118, 3),
		/** Everywhere burns, but for one place for each promise they have kept. */
		VERDICT(176, 0),
		/** Kneels, and waits for them to do the same. */
		YIELD(0, 0),
		/** Lays the sword across their hands. */
		GIVE(96, 0);

		public final int ticks;
		/** Which part of the fight it belongs to, or 0 when it is up to him. */
		public final int phase;

		Act(int ticks, int phase) {
			this.ticks = ticks;
			this.phase = phase;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** What he does on his feet, and what he does with his wings out. */
	public static final List<Act> AT_THE_GATE = List.of(Act.SWEEP, Act.COMBO, Act.THRUST, Act.BASH, Act.GUARD, Act.SPEARS);
	public static final List<Act> ALOFT = List.of(Act.COMBO, Act.THRUST, Act.GUARD, Act.SPEARS, Act.DIVE, Act.PASS, Act.FEATHERS, Act.DAY);

	/** What {@link FxKind#MICHAEL} is showing. */
	public static final int FX_STEP = 1, FX_CUT = 2, FX_CLANG = 3, FX_SPEAR = 4, FX_SPEAR_LAND = 5, FX_WAVE = 6, FX_UNFOLD = 7, FX_GUST = 8, FX_LINE = 9, FX_LAND = 10, FX_POOL = 11, FX_VERDICT = 12, FX_YIELD = 13, FX_WITNESSED = 14,
			FX_MIRROR = 15, FX_CRUMBLE = 16, FX_MARK = 17, FX_MIRROR_BREAK = 18, FX_FEATHERS = 19, FX_GIVE = 20, FX_GLINT = 21, FX_TAKEOFF = 22;
	public static final double SIGHT = 96;
	public static final double CUT_REACH = 5.2;
	public static final double THRUST_REACH = 12;
	public static final double SPEAR_RADIUS = 1.7;
	public static final int SPEAR_TELL = 26;
	public static final double DIVE_RADIUS = 4;
	public static final double PASS_WIDTH = 2.3;
	public static final double WAVE_SPEED = 0.55;
	public static final int DAY_FROM = 30, DAY_TO = 100;
	/** How long before that he starts to turn side-on, and how long the blade takes to get up to speed, and to slow down. */
	public static final int DAY_TURN = 10, DAY_EASE = 12;
	public static final double DAY_REACH = 25;
	public static final int VERDICT_AT = 120;
	public static final double POOL = 2.6;
	public static final int FEATHER_LINES = 9;
	public static final double FEATHER_REACH = 20;
	private static final int[] COMBO_AT = {16, 32, 54};
	/** How much of him has to be worn away before he has seen enough of the first part, and how low he goes before the verdict. */
	private static final float FIRST = 0.66F, VERDICT = 0.33F;
	private static final float POISE = 200;
	/** How far off the floor he likes to be once he has somewhere to put his wings. */
	private static final double HOVER = 0.7;

	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(MichaelEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DAY_YAW = SynchedEntityData.defineId(MichaelEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(MichaelEntity.class, EntityDataSerializers.INT);

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.projectmagus.michael"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_6);
	private final List<Peril> perils = new ArrayList<>();
	private final Map<Act, Integer> done = new EnumMap<>(Act.class);
	private final Set<UUID> struck = new HashSet<>();
	private Heaven heaven;
	private LivingEntity prey;
	private Reflection reflection;
	private Act last = Act.NONE;
	private int actTick;
	private int rest = 70;
	private float poise;
	private int sturdy;
	private Vec3 way = Vec3.ZERO;
	private Vec3 mark = Vec3.ZERO;
	private float floorY = Float.NaN;
	private double crumbled = SilverCity.RADIUS + 3;
	private int pools;
	private int verdictRest;
	private boolean judged;
	private int bowed;
	private float strength = 1;
	private boolean greeted;
	/** Set by tests and for films: he only does what he is told. */
	public boolean obedient;

	// Client only.
	public int actSince;
	private int lastAct = -1;

	public MichaelEntity(EntityType<? extends MichaelEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.xpReward = 0;
		setNoGravity(true);
		bar.setPlayBossMusic(true);
		bar.setCreateWorldFog(false);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 420).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, SIGHT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, 0);
		builder.define(PHASE, 1);
		builder.define(DAY_YAW, 0F);
	}

	/** Puts him in front of the gate, waiting for somebody. */
	public void receive(Heaven heaven, LivingEntity guest) {
		this.heaven = heaven;
		challenge(guest);
		snapTo(SilverCity.GATE.x, SilverCity.GATE.y, SilverCity.GATE.z, 0, 0);
		setYHeadRot(0);
		setYBodyRot(0);
	}

	public void challenge(LivingEntity guest) {
		prey = guest;
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	/** 1 at the gate, 2 while somebody fights themselves, 3 with his wings out. */
	public int phase() {
		return entityData.get(PHASE);
	}

	public Map<Act, Integer> done() {
		return done;
	}

	public Reflection reflection() {
		return reflection;
	}

	public void weaken(float power) {
		strength = power;
	}

	/** For tests and films: straight to a part of it. */
	public void skipTo(int phase) {
		entityData.set(PHASE, phase);
		if (phase == 3) {
			setHealth(getMaxHealth() * FIRST);
		}
	}

	private double floor() {
		if (heaven != null) {
			return SilverCity.FLOOR;
		}
		if (Float.isNaN(floorY)) {
			floorY = (float) getY();
		}
		return floorY;
	}

	private Vec3 middle() {
		return heaven != null ? SilverCity.CENTRE : home == null ? home = position() : home;
	}

	private Vec3 home;

	private double edge() {
		return heaven != null ? heaven.city().edge() : SilverCity.LEFT;
	}

	// ------------------------------------------------------------------ being hit

	@Override
	public void jolt(int ticks) {
		if (act() == Act.KNEEL || untouchable()) {
			return;
		}
		poise += sturdy > 0 ? ticks * 0.3F : ticks;
		if (poise >= POISE) {
			begin(Act.KNEEL);
		}
	}

	@Override
	public float might(Spell spell) {
		return strength * (spell == null ? 1 : spell.tier.ordinal() >= 4 ? 0.4F : 0.8F);
	}

	@Override
	public float frailty(Spell spell) {
		return act() == Act.KNEEL ? 1.5F : 1;
	}

	private boolean untouchable() {
		return switch (act()) {
			case MIRROR, UNFOLD, VERDICT, YIELD, GIVE -> true;
			default -> false;
		};
	}

	/** Whether the shield is between him and there. It is only for the first part: after that he has both hands full. */
	private boolean covered(Vec3 from) {
		if (act() != Act.GUARD && (phase() != 1 || act() != Act.NONE)) {
			return false;
		}
		Vec3 to = from.subtract(position()).multiply(1, 0, 1);
		return to.lengthSqr() > 0.01 && to.normalize().dot(ahead()) > 0.3;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.getEntity() == null || source.getEntity() == this || untouchable()) {
			return false;
		}
		Vec3 from = source.getEntity().position();
		if (covered(from)) {
			MagusSounds.play(level, position(), MagusSounds.MICHAEL_CLANG, 1.6F, 0.95F + getRandom().nextFloat() * 0.15F);
			show(FX_CLANG, getEyePosition().add(ahead().scale(1.1)).add(0, -0.7, 0), from.subtract(position()).normalize());
			if (act() == Act.GUARD) {
				if (actTick > 10 && actTick < 48) {
					way = from.subtract(position()).multiply(1, 0, 1).normalize();
					begin(Act.RIPOSTE);
				}
				return false;
			}
			amount *= 0.5F;
		}
		float least = phase() == 1 ? getMaxHealth() * FIRST : 1;
		if (getHealth() - amount <= least) {
			super.hurtServer(level, source, Math.max(0.1F, getHealth() - least));
			setHealth(Math.max(least, 1));
			if (phase() == 1) {
				begin(Act.MIRROR);
			} else {
				begin(Act.YIELD);
			}
			return true;
		}
		return super.hurtServer(level, source, amount);
	}

	/** They have broken their word in front of him, and that does him good. */
	public void witnessed() {
		if (act() == Act.YIELD || act() == Act.GIVE) {
			return;
		}
		float most = getMaxHealth() * (phase() == 1 ? 1 : FIRST);
		setHealth(Math.min(most, getHealth() + getMaxHealth() * 0.15F));
		say("witnessed");
		show(FX_WITNESSED, position(), Vec3.ZERO);
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.MICHAEL_SPEAKS, 3, 0.8F);
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage) {
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage, boolean blocked) {
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean onClimbable() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void checkDespawn() {
	}

	@Override
	public ServerPlayer witness() {
		return null;
	}

	@Override
	public void scar(BlockPos pos, BlockState before, BlockState after) {
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		perils.clear();
		if (reflection != null) {
			reflection.finish();
			reflection = null;
		}
		heaven = null;
		prey = null;
		super.remove(reason);
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	/** They have fallen short. He isn't pleased about it. */
	public void dismiss() {
		perils.clear();
		if (reflection != null) {
			reflection.finish();
			reflection = null;
		}
		begin(Act.NONE);
		obedient = true;
		say("dismisses");
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.MICHAEL_SPEAKS, 3, 0.9F);
	}

	// ------------------------------------------------------------------ thinking

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (entityData.get(ACT) != lastAct) {
				lastAct = entityData.get(ACT);
				actSince = tickCount;
			}
			return;
		}
		clearFire();
		if (isAlive()) {
			think((ServerLevel) level());
		}
	}

	private void think(ServerLevel level) {
		CasterState state = SpellEngine.state(this);
		state.freeCasting = true;
		state.featherFall = 20;
		state.forcedTarget = prey;
		floor();
		middle();
		if (reflection != null && reflection.standing()) {
			bar.setName(Component.translatable("entity.projectmagus.reflection"));
			bar.setProgress(Mth.clamp(reflection.body().getHealth() / reflection.body().getMaxHealth(), 0, 1));
			bar.setColor(BossEvent.BossBarColor.BLUE);
		} else {
			bar.setName(Component.translatable("entity.projectmagus.michael"));
			bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
			bar.setColor(phase() == 3 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.WHITE);
		}
		if (state.frozen > 0) {
			return;
		}
		if (state.rooted > 0) {
			SpellEngine.setRooted(this, 0);
		}
		for (Peril peril : List.copyOf(perils)) {
			if (!peril.tick(level)) {
				perils.remove(peril);
			}
		}
		poise = Math.max(0, poise - 0.15F);
		sturdy--;
		verdictRest--;
		actTick++;
		if (phase() == 3) {
			crumble(level);
		}
		if (prey != null && (!prey.isAlive() || prey.isRemoved() || prey.level() != level)) {
			prey = null;
		}
		if (prey == null) {
			setDeltaMovement(Vec3.ZERO);
			return;
		}
		if (!greeted && tickCount > 30 && !obedient) {
			greeted = true;
			say("greets");
			MagusSounds.play(level, position(), MagusSounds.MICHAEL_SPEAKS, 2.5F, 1);
		}
		if (act() != Act.NONE) {
			run(level, actTick);
			return;
		}
		face(aimed(), 14);
		stalk(3.4);
		if (!obedient && --rest <= 0 && SpellEngine.state(prey).invulnerable <= 0) {
			decide();
		}
	}

	private Vec3 aimed() {
		return Decoys.seenAs(prey).getEyePosition();
	}

	private void decide() {
		if (phase() == 3 && getHealth() < getMaxHealth() * VERDICT && verdictRest <= 0) {
			verdictRest = 1100;
			begin(Act.VERDICT);
			return;
		}
		double gap = gap();
		List<Act> from = phase() == 3 ? ALOFT : AT_THE_GATE;
		List<Act> fits = from.stream().filter(act -> switch (act) {
			case SWEEP -> gap < CUT_REACH + 1;
			case BASH -> gap < 4.5;
			case COMBO -> gap < CUT_REACH + 3;
			case GUARD -> gap < 9;
			case THRUST -> gap > 4.5 && gap < THRUST_REACH + 2;
			case SPEARS, DIVE, PASS -> gap > 3.5;
			default -> true;
		}).toList();
		begin(choose(fits.isEmpty() ? List.of(Act.SPEARS) : fits));
	}

	/** Whatever he has done least, and never the same thing twice running. */
	private Act choose(List<Act> from) {
		List<Act> pool = new ArrayList<>();
		int least = Integer.MAX_VALUE;
		for (Act act : from) {
			int count = done.getOrDefault(act, 0);
			if (act == last && from.size() > 1 || count > least) {
				continue;
			}
			if (count < least) {
				least = count;
				pool.clear();
			}
			pool.add(act);
		}
		return pool.get(getRandom().nextInt(pool.size()));
	}

	private double gap() {
		return aimed().subtract(position()).horizontalDistance();
	}

	private Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	private void face(Vec3 point, float speed) {
		Vec3 to = point.subtract(getEyePosition());
		turn((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90, speed);
		setXRot(Mth.clamp((float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG), -50, 50));
	}

	private void turn(float yaw, float speed) {
		float now = getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -speed, speed);
		setYRot(now);
		setYHeadRot(now);
		setYBodyRot(now);
	}

	/** How high he is when he isn't doing anything in particular. */
	private double rise() {
		return floor() + (phase() == 3 && act() != Act.KNEEL ? HOVER : 0);
	}

	private void go(Vec3 to) {
		setDeltaMovement(to.subtract(position()));
		setPos(to.x, to.y, to.z);
		setOnGround(true);
	}

	/** Inside what is left of the court. */
	private Vec3 within(Vec3 to) {
		Vec3 out = to.subtract(middle()).multiply(1, 0, 1);
		double most = edge() - 1;
		return heaven != null && out.length() > most ? middle().add(out.normalize().scale(most)).with(net.minecraft.core.Direction.Axis.Y, to.y) : to;
	}

	private void glide(Vec3 to, double share) {
		go(position().lerp(to, share));
	}

	private void settle() {
		glide(new Vec3(getX(), rise(), getZ()), 0.25);
	}

	private void stalk(double near) {
		Vec3 to = aimed().subtract(position()).multiply(1, 0, 1);
		double distance = to.length();
		double y = Mth.lerp(0.2, getY(), rise() + (phase() == 3 ? 0.15 * Math.sin(tickCount * 0.12) : 0));
		if (distance <= near) {
			// Goes round them instead. He has done this before.
			Vec3 side = to.lengthSqr() < 0.01 ? Vec3.ZERO : to.normalize().cross(new Vec3(0, 1, 0)).scale(tickCount / 90 % 2 == 0 ? 0.05 : -0.05);
			Vec3 at = within(position().add(side));
			go(new Vec3(at.x, y, at.z));
			return;
		}
		Vec3 at = within(position().add(to.normalize().scale(Math.min(phase() == 3 ? 0.26 : 0.17, distance - near))));
		go(new Vec3(at.x, y, at.z));
		if (phase() == 1 && tickCount % 13 == 0) {
			show(FX_STEP, position(), Vec3.ZERO);
		}
	}

	/** A little more of the city goes, the worse it is going for him. */
	private void crumble(ServerLevel level) {
		if (heaven == null || act() == Act.YIELD || act() == Act.GIVE) {
			return;
		}
		double share = Mth.clamp((FIRST - getHealth() / getMaxHealth()) / (FIRST - 0.2), 0, 1);
		double to = act() == Act.UNFOLD ? 26 : Mth.lerp(share, 22, SilverCity.LEFT);
		if (crumbled > to) {
			double was = crumbled;
			crumbled = Math.max(to, crumbled - 0.045);
			if (Math.floor(was * 2) != Math.floor(crumbled * 2)) {
				heaven.city().crumble(crumbled);
				show(FX_CRUMBLE, middle(), new Vec3(crumbled, 0, 0));
				if (Math.floor(was) != Math.floor(crumbled)) {
					MagusSounds.play(level, prey == null ? position() : prey.position(), MagusSounds.CITY_BREAK, 1.6F, 0.85F + getRandom().nextFloat() * 0.3F);
				}
			}
		}
	}

	// ------------------------------------------------------------------ what he does

	public void begin(Act act) {
		entityData.set(ACT, act.ordinal());
		actTick = 0;
		struck.clear();
		if (act == Act.NONE) {
			rest = 30;
			return;
		}
		done.merge(act, 1, Integer::sum);
		if (act.phase > 0 || AT_THE_GATE.contains(act)) {
			last = act;
		}
		ServerLevel level = (ServerLevel) level();
		switch (act) {
			case KNEEL -> {
				poise = 0;
				sturdy = 260;
				perils.clear();
				SpellEngine.interrupt(SpellEngine.state(this), 0);
				MagusSounds.play(level, position(), MagusSounds.MICHAEL_CLANG, 2.4F, 0.6F);
				show(FX_CLANG, getEyePosition(), ahead());
			}
			case MIRROR -> {
				perils.clear();
				entityData.set(PHASE, 2);
				say("mirror");
				show(FX_TAKEOFF, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.MICHAEL_WINGS, 2.5F, 1);
			}
			case UNFOLD -> {
				entityData.set(PHASE, 3);
				MagusSounds.play(level, position(), MagusSounds.MICHAEL_WINGS, 4, 0.7F);
			}
			case VERDICT -> {
				say(judged ? "verdict_again" : "verdict");
				judged = true;
				MagusSounds.play(level, position(), MagusSounds.DAWN_CHOIR, 4, 1);
			}
			case YIELD -> {
				perils.clear();
				bowed = 0;
				say("yields");
				show(FX_YIELD, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.MICHAEL_YIELD, 4, 1);
			}
			case GIVE -> {
				say("gives");
				show(FX_GIVE, position(), Vec3.ZERO, prey);
				MagusSounds.play(level, position(), MagusSounds.VOW_SWORN, 4, 0.7F);
			}
			case DIVE, PASS -> {
				show(FX_TAKEOFF, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.MICHAEL_WINGS, 2.5F, 1.15F);
			}
			default -> {
			}
		}
	}

	private void over() {
		entityData.set(ACT, Act.NONE.ordinal());
		actTick = 0;
		rest = (phase() == 1 ? 22 : 15) + getRandom().nextInt(10);
	}

	private void show(int what, Vec3 at, Vec3 more) {
		show(what, at, more, this);
	}

	private void show(int what, Vec3 at, Vec3 more, LivingEntity about) {
		MagusNetworking.effect((ServerLevel) level(), FxKind.MICHAEL, about, at, more, what);
	}

	private void say(String line) {
		Component text = Component.translatable("message.projectmagus.michael." + line).withColor(0xFFF2C0);
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendSystemMessage(text);
			}
		}
	}

	private void hint(Component what) {
		if (prey instanceof ServerPlayer player) {
			player.sendOverlayMessage(what);
		}
	}

	/** The sword catches the light just before it moves. That is the moment to do something about it. */
	private void glint(ServerLevel level, float pitch) {
		show(FX_GLINT, getEyePosition().add(ahead().scale(0.9)), ahead());
		MagusSounds.play(level, position(), MagusSounds.VOW_BELL, 1.1F, pitch);
	}

	private List<LivingEntity> foes(Vec3 at, double range) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range, 9, range), e -> !(e instanceof MichaelEntity) && !e.entityTags().contains(Reflection.TAG)
				&& (e == prey || e instanceof ServerPlayer || e instanceof Mannequin) && SpellEngine.canHarm(this, e) && e.position().subtract(at).horizontalDistance() <= range + e.getBbWidth() / 2);
	}

	private boolean hit(LivingEntity who, String type, float amount, Vec3 knock, int stun) {
		if (SpellEngine.strike(this, who, this, type, amount, knock)) {
			if (stun > 0) {
				SpellEngine.stagger(who, stun);
			}
			return true;
		}
		return false;
	}

	private void run(ServerLevel level, int t) {
		Act act = act();
		switch (act) {
			case SWEEP -> {
				settle();
				if (t < 12) {
					face(aimed(), 12);
				} else if (t == 12) {
					glint(level, 1.2F);
				} else if (t == 20) {
					step(1.6);
					cut(level, 1, false, 9);
				}
			}
			case COMBO -> {
				settle();
				for (int i = 0; i < 3; i++) {
					if (t == COMBO_AT[i] - 8) {
						glint(level, 1.2F + 0.15F * i);
					}
					if (t == COMBO_AT[i]) {
						step(i == 2 ? 2.4 : 1.6);
						cut(level, i == 1 ? -1 : 1, i == 2, i == 2 ? 11 : 6);
					}
				}
				if (t < COMBO_AT[2] - 4) {
					face(aimed(), t < 10 ? 14 : 7);
				}
			}
			case THRUST -> thrust(level, t);
			case BASH -> {
				settle();
				if (t < 12) {
					face(aimed(), 12);
				}
				if (t == 10) {
					glint(level, 0.8F);
				}
				if (t == 18) {
					step(2);
					MagusSounds.play(level, position(), MagusSounds.MICHAEL_CLANG, 2, 0.7F);
					show(FX_GUST, position().add(0, 1.6, 0), ahead());
					for (LivingEntity victim : foes(position(), 4.4)) {
						if (facing(victim, 0.2)) {
							if (Wards.isParrying(victim, position())) {
								Wards.parried(victim, victim.getEyePosition());
								jolt(70);
								continue;
							}
							hit(victim, "aegis_of_dawn", 5, ahead().scale(1.5).add(0, 0.45, 0), 22);
						}
					}
				}
			}
			case GUARD -> {
				settle();
				face(aimed(), t < 48 ? 10 : 2);
				if (t == 8) {
					MagusSounds.play(level, position(), MagusSounds.MICHAEL_CLANG, 1.4F, 1.4F);
					hint(Component.translatable("hint.projectmagus.michael.guard").withColor(0xFFF2C0));
				}
			}
			case RIPOSTE -> {
				if (t == 1) {
					glint(level, 1.6F);
				}
				if (t >= 8 && t <= 12) {
					go(within(position().add(way.scale(Math.min(1.7, Math.max(0, gap() - 2) / 2)))));
				}
				if (t == 12) {
					face(aimed(), 40);
					cut(level, -1, false, 9);
				}
			}
			case SPEARS -> {
				settle();
				face(aimed(), 8);
				int every = phase() == 3 ? 6 : 9;
				if (t >= 16 && t <= 64 && t % every == 0) {
					double lead = t / every % 2 == 0 ? 0 : 18;
					Vec3 at = prey.position().add(prey.getKnownMovement().multiply(lead, 0, lead));
					perils.add(new Spear(within(new Vec3(at.x, floor(), at.z))));
					if (phase() == 3) {
						float a = getRandom().nextFloat() * Mth.TWO_PI;
						perils.add(new Spear(within(new Vec3(at.x + Mth.cos(a) * 5, floor(), at.z + Mth.sin(a) * 5))));
					}
				}
			}
			case KNEEL -> settle();
			case MIRROR -> mirror(level, t);
			case UNFOLD -> {
				double up = floor() + 5 * Mth.sin(Mth.clamp((float) t / act.ticks, 0, 1) * Mth.PI);
				glide(new Vec3(middle().x, Math.max(up, rise()), middle().z), 0.09);
				face(aimed(), 10);
				if (t == 46) {
					say("wings");
					show(FX_UNFOLD, position(), Vec3.ZERO);
					MagusSounds.play(level, position(), MagusSounds.MICHAEL_LAND, 4, 0.8F);
					for (LivingEntity victim : foes(position(), 12)) {
						SpellEngine.impulse(victim, victim.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.35, 0));
					}
				}
			}
			case DIVE -> dive(level, t);
			case PASS -> pass(level, t);
			case FEATHERS -> {
				settle();
				if (t < 24) {
					face(aimed(), 12);
				}
				if (t == 26) {
					way = ahead();
					for (int i = 0; i < FEATHER_LINES; i++) {
						show(FX_LINE, floored(), featherWay(i).scale(FEATHER_REACH));
					}
				}
				if (t == 44) {
					MagusSounds.play(level, position(), MagusSounds.MICHAEL_WINGS, 3.5F, 1.4F);
					MagusSounds.play(level, position(), MagusSounds.MICHAEL_SPEAR, 3, 1.3F);
					show(FX_FEATHERS, floored(), way);
					for (LivingEntity victim : foes(position(), FEATHER_REACH)) {
						Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
						for (int i = 0; i < FEATHER_LINES; i++) {
							double along = to.dot(featherWay(i));
							if (along > 0 && to.subtract(featherWay(i).scale(along)).length() < 0.75 + victim.getBbWidth() / 2) {
								hit(victim, "six_wings", 9, featherWay(i).scale(0.9).add(0, 0.4, 0), 12);
								break;
							}
						}
					}
				}
			}
			case DAY -> day(level, t);
			case VERDICT -> verdict(level, t);
			case YIELD -> waits(level, t);
			case GIVE -> {
				face(aimed(), 10);
				go(new Vec3(getX(), floor(), getZ()));
				if (t == act.ticks - 6 && heaven != null) {
					heaven.win();
				}
				if (t >= act.ticks) {
					actTick = act.ticks;
				}
				return;
			}
			default -> {
			}
		}
		if (act.ticks > 0 && actTick >= act.ticks && act() == act) {
			over();
		}
	}

	private Vec3 floored() {
		return new Vec3(getX(), floor(), getZ());
	}

	private Vec3 featherWay(int i) {
		return Vec3.directionFromRotation(0, (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 + (i + 0.5F - FEATHER_LINES / 2F) * 24);
	}

	private boolean facing(LivingEntity victim, double least) {
		Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
		return to.length() < 1.3 || to.normalize().dot(ahead()) > least;
	}

	private void step(double far) {
		Vec3 to = position().add(ahead().scale(Math.min(far, Math.max(0, gap() - 2))));
		go(within(to));
	}

	/** @param side which way it goes, 1 or -1. @param over whether it comes over the top instead */
	private void cut(ServerLevel level, int side, boolean over, float amount) {
		MagusSounds.play(level, position(), MagusSounds.MICHAEL_SWING, 2.2F, over ? 0.8F : 1.05F);
		show(FX_CUT, new Vec3(getX(), getY(), getZ()), ahead().add(0, over ? 2 : side, 0));
		boolean parried = false;
		for (LivingEntity victim : foes(position(), over ? CUT_REACH + 0.8 : CUT_REACH)) {
			if (!facing(victim, over ? 0.72 : 0.05) || Math.abs(victim.getY() - getY()) > 3) {
				continue;
			}
			if (Wards.isParrying(victim, position())) {
				Wards.parried(victim, victim.getEyePosition());
				parried = true;
				continue;
			}
			hit(victim, "sword_of_michael", amount, ahead().scale(over ? 0.4 : 0.5).add(0, over ? 0.15 : 0.3, 0), over ? 18 : 10);
		}
		if (parried) {
			jolt(over ? 130 : 70);
			show(FX_CLANG, getEyePosition().add(ahead().scale(1.6)), ahead());
		}
		if (over) {
			show(FX_LAND, floored().add(ahead().scale(2.6)), new Vec3(1.6, 0, 0));
		}
	}

	private void thrust(ServerLevel level, int t) {
		settle();
		if (t < 18) {
			face(aimed(), 14);
		}
		if (t == 18) {
			way = ahead();
			show(FX_LINE, floored(), way.scale(THRUST_REACH));
			glint(level, 1.1F);
		}
		if (t == 28) {
			MagusSounds.play(level, position(), MagusSounds.MICHAEL_SWING, 2.5F, 1.35F);
		}
		if (t >= 28 && t < 34) {
			go(within(position().add(way.scale(THRUST_REACH / 6))));
			for (LivingEntity victim : foes(position(), 2.1)) {
				if (!struck.add(victim.getUUID())) {
					continue;
				}
				if (Wards.isParrying(victim, position().subtract(way.scale(4)))) {
					Wards.parried(victim, victim.getEyePosition());
					jolt(130);
					continue;
				}
				hit(victim, "sword_of_michael", 10, way.scale(1.1).add(0, 0.35, 0), 16);
			}
		}
	}

	/** Up to the ledge, and somebody they know comes out of the light. */
	private void mirror(ServerLevel level, int t) {
		Vec3 ledge = heaven != null ? SilverCity.LEDGE : middle().add(0, 8, -14);
		glide(ledge, 0.09);
		face(aimed(), 10);
		if (t == 60) {
			Vec3 at = middle().subtract(prey.position()).multiply(1, 0, 1);
			at = at.length() < 4 ? prey.position().add(ahead().scale(-7)) : middle();
			at = new Vec3(at.x, floor(), at.z);
			Vec3 to = prey.position().subtract(at);
			reflection = Reflection.of(prey, level, at, (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90, 1, middle(), heaven != null ? SilverCity.RADIUS - 3 : 12);
			show(FX_MIRROR, at, Vec3.ZERO);
			MagusSounds.play(level, at, MagusSounds.MICHAEL_SPEAKS, 2.5F, 1.4F);
			hint(Component.translatable("hint.projectmagus.michael.mirror").withColor(0xFFF2C0));
		}
		if (t > 60 && (reflection == null || !reflection.standing())) {
			boolean spared = reflection != null && reflection.spared();
			if (reflection != null) {
				show(FX_MIRROR_BREAK, reflection.body().position(), Vec3.ZERO);
				reflection.finish();
				reflection = null;
			}
			MagusSounds.play(level, prey.position(), MagusSounds.VOW_BREAK, 2, 1.5F);
			say(spared ? "mirror_spared" : "mirror_broken");
			prey.heal(prey.getMaxHealth() * (spared ? 0.75F : 0.5F));
			begin(Act.UNFOLD);
		}
	}

	private void dive(ServerLevel level, int t) {
		double high = floor() + 16;
		if (t < 30) {
			glide(new Vec3(prey.getX(), high, prey.getZ()), 0.14);
			face(aimed(), 20);
		} else if (t == 30) {
			mark = within(new Vec3(prey.getX(), floor(), prey.getZ()));
			show(FX_MARK, mark, new Vec3(DIVE_RADIUS, 24, 0));
			glint(level, 0.9F);
		} else if (t < 48) {
			glide(mark.add(0, high - floor(), 0), 0.3);
		} else if (t < 54) {
			go(mark.add(0, (high - floor()) * (1 - (t - 47) / 6.0), 0));
		} else if (t == 54) {
			go(mark);
			MagusSounds.play(level, mark, MagusSounds.MICHAEL_LAND, 4, 1);
			show(FX_LAND, mark, new Vec3(DIVE_RADIUS, 0, 0));
			for (LivingEntity victim : foes(mark, DIVE_RADIUS)) {
				Vec3 off = victim.position().subtract(mark).multiply(1, 0, 1);
				hit(victim, "six_wings", 12, (off.length() < 0.5 ? ahead().scale(1.3) : off.normalize().scale(0.8)).add(0, 0.7, 0), 16);
			}
			perils.add(new Wave(mark));
		}
		// And then he is down, and for a moment so is his guard.
	}

	private void pass(ServerLevel level, int t) {
		if (t < 26) {
			Vec3 out = position().subtract(middle()).multiply(1, 0, 1);
			out = out.lengthSqr() < 1 ? ahead().scale(-1) : out.normalize();
			glide(middle().add(out.scale(SilverCity.RADIUS + 3)).add(0, 3, 0), 0.16);
			face(aimed(), 20);
		} else if (t == 26) {
			mark = position();
			Vec3 to = prey.position().subtract(mark).multiply(1, 0, 1).normalize();
			way = to.scale(SilverCity.RADIUS * 2 + 6);
			show(FX_LINE, new Vec3(mark.x, floor(), mark.z), way.add(0, PASS_WIDTH, 0));
			glint(level, 1);
		} else if (t < 50) {
			face(mark.add(way), 20);
			go(new Vec3(mark.x, Mth.lerp(0.2, getY(), floor() + 0.5), mark.z));
			if (t == 46) {
				MagusSounds.play(level, prey.position(), MagusSounds.MICHAEL_WINGS, 3, 1.5F);
			}
		} else if (t <= 62) {
			Vec3 was = position();
			go(new Vec3(mark.x, floor() + 0.3, mark.z).add(way.scale((t - 50) / 12.0)));
			Vec3 along = way.normalize();
			for (LivingEntity victim : foes(was.lerp(position(), 0.5), PASS_WIDTH + 3)) {
				Vec3 to = victim.position().subtract(mark).multiply(1, 0, 1);
				double off = to.subtract(along.scale(to.dot(along))).length();
				double at = to.dot(along) / way.length() * 12 + 50;
				if (off > PASS_WIDTH || at > t + 1 || at < t - 2 || victim.getY() > floor() + 3.4 || !struck.add(victim.getUUID())) {
					continue;
				}
				if (Wards.isParrying(victim, mark)) {
					Wards.parried(victim, victim.getEyePosition());
					jolt(130);
					continue;
				}
				hit(victim, "sword_of_michael", 11, along.scale(1.2).add(0, 0.6, 0), 16);
			}
		} else {
			Vec3 back = middle().add(position().subtract(middle()).multiply(1, 0, 1).normalize().scale(edge() - 6));
			glide(new Vec3(back.x, rise(), back.z), 0.12);
			face(aimed(), 12);
		}
	}

	/** Which way he faces while the blade goes round: one unbroken circle that starts and ends gently. The same sum on both sides. */
	public float dayYaw(float into) {
		float turn = Mth.clamp((into - DAY_FROM + DAY_TURN) / DAY_TURN, 0, 1);
		float t = Mth.clamp(into - DAY_FROM, 0, DAY_TO - DAY_FROM);
		float all = DAY_TO - DAY_FROM;
		float rate = 360 / (all - DAY_EASE);
		float round = t < DAY_EASE ? rate * t * t / (2 * DAY_EASE) : t > all - DAY_EASE ? 360 - rate * (all - t) * (all - t) / (2 * DAY_EASE) : rate * (t - DAY_EASE / 2F);
		return entityData.get(DAY_YAW) + 90 * turn * turn * (3 - 2 * turn) + round;
	}

	/** Once right round, and so twice past everybody, at a height that can be jumped. */
	private void day(ServerLevel level, int t) {
		glide(new Vec3(middle().x, rise(), middle().z), 0.16);
		if (t < DAY_FROM) {
			if (t < DAY_FROM - DAY_TURN) {
				face(aimed(), 30);
				entityData.set(DAY_YAW, getYRot());
			} else {
				turn(dayYaw(t), 90);
			}
			if (t == 2) {
				hint(Component.translatable("hint.projectmagus.michael.day").withColor(0xFFF2C0));
			}
			if (t == DAY_FROM - 1) {
				MagusSounds.play(level, position(), MagusSounds.MICHAEL_BEAM, 4, 1);
			}
			return;
		}
		if (t > DAY_TO) {
			return;
		}
		turn(dayYaw(t), 90);
		if (t < DAY_FROM + 6) {
			return;
		}
		float swept = dayYaw(t) - dayYaw(t - 1);
		for (LivingEntity victim : foes(position(), DAY_REACH)) {
			Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
			// Far out it covers more than a body's width in a tick, so what it went over on the way counts too.
			double off = Double.MAX_VALUE;
			for (int i = 0; i < 5; i++) {
				Vec3 blade = Vec3.directionFromRotation(0, getYRot() - swept * i / 5);
				off = Math.min(off, to.subtract(blade.scale(to.dot(blade))).length());
			}
			if (off < 0.55 + victim.getBbWidth() / 2 && victim.getY() < floor() + 0.55 && tickCount - lastBurn > 12) {
				lastBurn = tickCount;
				hit(victim, "sword_of_day", 7, new Vec3(0, 0.6, 0), 6);
			}
		}
	}

	private int lastBurn;

	private void verdict(ServerLevel level, int t) {
		glide(middle().add(0, 9, 0), 0.07);
		face(aimed(), 6);
		if (t == 30) {
			pools = Math.max(1, Grace.of(prey).kept());
			hint(Component.translatable(pools == 1 ? "hint.projectmagus.michael.verdict.one" : "hint.projectmagus.michael.verdict", pools).withColor(0xFFF2C0));
			mark = null;
			float turn = getRandom().nextFloat() * Mth.TWO_PI;
			List<Vec3> places = new ArrayList<>();
			for (int i = 0; i < pools; i++) {
				float a = turn + i * Mth.TWO_PI / pools;
				double far = 6 + getRandom().nextDouble() * (edge() - 10);
				places.add(new Vec3(middle().x + Mth.cos(a) * far, floor(), middle().z + Mth.sin(a) * far));
			}
			perils.add(new Shelter(places));
		}
		if (t == VERDICT_AT) {
			show(FX_VERDICT, middle(), Vec3.ZERO);
			MagusSounds.play(level, prey.position(), MagusSounds.MICHAEL_LAND, 4, 0.6F);
			MagusSounds.play(level, prey.position(), MagusSounds.MICHAEL_BEAM, 4, 0.7F);
			List<Vec3> places = perils.stream().filter(Shelter.class::isInstance).flatMap(p -> ((Shelter) p).places.stream()).toList();
			for (LivingEntity victim : foes(middle(), 40)) {
				if (places.stream().noneMatch(at -> victim.position().subtract(at).horizontalDistance() < POOL + 0.2)) {
					hit(victim, "verdict", 16, new Vec3(0, 0.9, 0), 20);
				}
			}
		}
		if (t > VERDICT_AT + 10) {
			glide(new Vec3(middle().x, rise(), middle().z), 0.1);
		}
	}

	/** He has gone down on one knee, and it isn't because he had to. */
	private void waits(ServerLevel level, int t) {
		Vec3 to = position().subtract(middle()).multiply(1, 0, 1);
		Vec3 at = to.length() > edge() - 5 ? middle().add(to.normalize().scale(edge() - 5)) : position();
		glide(new Vec3(at.x, floor(), at.z), 0.14);
		face(aimed(), 8);
		SpellEngine.state(prey).invulnerable = 5;
		if (t > 60 && t % 60 == 1) {
			hint(Component.translatable("hint.projectmagus.michael.kneel").withColor(0xFFF2C0));
		}
		bowed = t > 50 && prey.isShiftKeyDown() && gap() < 5 ? bowed + 1 : 0;
		if (bowed > 14) {
			begin(Act.GIVE);
		}
	}

	// ------------------------------------------------------------------ what he leaves lying about

	private abstract class Peril {
		int age;

		/** @return whether it is still going */
		abstract boolean tick(ServerLevel level);

		/** Where somebody who understood it would go, or null. */
		Vec3 refuge(LivingEntity who) {
			return null;
		}
	}

	/** Where somebody who knew what they were doing would be standing, or null if that is where they are. */
	public Vec3 refuge(LivingEntity who) {
		for (Peril peril : perils) {
			Vec3 to = peril.refuge(who);
			if (to != null) {
				return to;
			}
		}
		return null;
	}

	private final class Spear extends Peril {
		final Vec3 at;

		Spear(Vec3 at) {
			this.at = at;
			show(FX_SPEAR, at, new Vec3(SPEAR_RADIUS, SPEAR_TELL, 0));
		}

		@Override
		boolean tick(ServerLevel level) {
			if (++age < SPEAR_TELL) {
				return true;
			}
			MagusSounds.play(level, at, MagusSounds.MICHAEL_SPEAR, 1.8F, 0.9F + getRandom().nextFloat() * 0.25F);
			show(FX_SPEAR_LAND, at, Vec3.ZERO);
			for (LivingEntity victim : foes(at, SPEAR_RADIUS)) {
				AegisEntity aegis = Wards.aegisAbove(level, victim.position().add(0, 1, 0));
				if (aegis != null) {
					aegis.absorbBlast();
				} else if (victim.getY() < at.y + 5) {
					hit(victim, "spear_of_light", 7, new Vec3(0, 0.45, 0), 10);
				}
			}
			return false;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			Vec3 out = who.position().subtract(at).multiply(1, 0, 1);
			return out.length() > SPEAR_RADIUS + 0.8 ? null : at.add((out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize()).scale(SPEAR_RADIUS + 2));
		}
	}

	/** Goes out along the floor from where he came down. Anybody in the air is fine. */
	private final class Wave extends Peril {
		final Vec3 at;
		final Set<UUID> caught = new HashSet<>();

		Wave(Vec3 at) {
			this.at = at;
			show(FX_WAVE, at, new Vec3(WAVE_SPEED, 30, 0));
		}

		@Override
		boolean tick(ServerLevel level) {
			double reach = DIVE_RADIUS + ++age * WAVE_SPEED;
			for (LivingEntity victim : foes(at, reach + 1)) {
				double far = victim.position().subtract(at).horizontalDistance();
				if (Math.abs(far - reach) < 0.6 && victim.getY() < at.y + 0.5 && caught.add(victim.getUUID())) {
					hit(victim, "six_wings", 6, victim.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.45, 0), 10);
				}
			}
			return age < 30;
		}
	}

	/** The places that won't burn. */
	private final class Shelter extends Peril {
		final List<Vec3> places;

		Shelter(List<Vec3> places) {
			this.places = places;
			for (Vec3 at : places) {
				show(FX_POOL, at, new Vec3(POOL, VERDICT_AT - 30 + 16, 0));
			}
		}

		@Override
		boolean tick(ServerLevel level) {
			return ++age < VERDICT_AT - 30 + 16;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			Vec3 best = null;
			for (Vec3 at : places) {
				double far = who.position().subtract(at).horizontalDistance();
				if (far < POOL - 0.6) {
					return null;
				}
				if (best == null || far < who.position().subtract(best).horizontalDistance()) {
					best = at;
				}
			}
			return best;
		}
	}
}
