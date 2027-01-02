package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Whoever was in the palace when it stopped, and wasn't there for the dancing. As long as it's still that second, none of them
 * can do anything, and nor can anybody do anything to them: whatever hits them waits, and lands all at once when it can. But
 * everybody brings a little time in with them, about five paces of it, and anything inside that wakes up.
 */
public class HourMob extends StagedMob {
	public enum Kind {
		HOURGUARD(46, 0.29, 8, 0.4, 12), ARCHER(32, 0.29, 3, 0.1, 12), TOCK(16, 0.36, 4, 0, 5), ECHO(38, 0.27, 0, 0.3, 14), COLOSSUS(360, 0.25, 8, 1, 120);

		final double health, speed, armour, steady;
		final int xp;

		Kind(double health, double speed, double armour, double steady, int xp) {
			this.health = health;
			this.speed = speed;
			this.armour = armour;
			this.steady = steady;
			this.xp = xp;
		}
	}

	public static final int WINDING = 1, STRIKING = 2, RESTING = 3, CASTING = 4, SWEEPING = 5, SWEPT = 6, LEAPING = 7;
	public static final double WAKES = 5, SLEEPS = 11, BLADE = 2.3, MAUL = 4.4, ARC = 6.6, ARC_HALF = 100, RING = 13, RING_SPEED = 0.42, CUT = 1.9;
	private static final EntityDataAccessor<Boolean> AWAKE = SynchedEntityData.defineId(HourMob.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> HELD = SynchedEntityData.defineId(HourMob.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> RED = SynchedEntityData.defineId(HourMob.class, EntityDataSerializers.BOOLEAN);
	/** As much of them as can be waiting for them at once. */
	private static final float WAITING = 0.45F;

	private record Later(Vec3 at, int when, double reach, String type, float amount, int fx) {
	}

	public final Kind kind;
	private final List<Later> coming = new ArrayList<>();
	private final Deque<Vec3> trail = new ArrayDeque<>();
	private final ServerBossEvent bar;
	private float waiting;
	private LivingEntity waitingFrom;
	private boolean settled, posed;
	private int around = 1, swings;
	private Vec3 mark;
	private Vec3 ringAt;
	private int ringSince;

	// Client only. None of these move while it doesn't.
	public float lived, stageLived;
	private int lastSeen = -1;

	public HourMob(EntityType<? extends HourMob> type, Level level, Kind kind) {
		super(type, level);
		this.kind = kind;
		xpReward = kind.xp;
		around = random.nextBoolean() ? 1 : -1;
		if (!level.isClientSide()) {
			entityData.set(RED, random.nextBoolean());
		}
		bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.projectmagus.palace_colossus"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
	}

	public static AttributeSupplier.Builder attributes(Kind kind) {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, kind.health).add(Attributes.MOVEMENT_SPEED, kind.speed).add(Attributes.ARMOR, kind.armour).add(Attributes.KNOCKBACK_RESISTANCE, kind.steady)
				.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, kind.steady).add(Attributes.FOLLOW_RANGE, 30).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(AWAKE, true);
		builder.define(HELD, 0);
		builder.define(RED, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6) {
			@Override
			public boolean canUse() {
				return kind != Kind.COLOSSUS && super.canUse();
			}
		});
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putBoolean("Red", red());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(RED, in.getBooleanOr("Red", false));
	}

	/** There were two sides. One of them thought that he should hold on, and the other thought that he should let go. */
	public boolean red() {
		return entityData.get(RED);
	}

	public void red(boolean red) {
		entityData.set(RED, red);
	}

	public boolean awake() {
		return entityData.get(AWAKE);
	}

	private boolean soldier() {
		return kind == Kind.HOURGUARD || kind == Kind.ARCHER;
	}

	@Override
	protected boolean fair(LivingEntity who) {
		return super.fair(who) || who != this && who.isAlive() && soldier() && who instanceof HourMob other && other.soldier() && other.red() != red();
	}

	public int windup() {
		return switch (kind) {
			case HOURGUARD -> 17;
			case ARCHER -> 26;
			case TOCK -> 11;
			case ECHO -> 12;
			case COLOSSUS -> stage() == SWEEPING ? 27 : stage() == LEAPING ? 46 : 34;
		};
	}

	// ------------------------------------------------------------------ whether it's going

	@Override
	public void tick() {
		if (level() instanceof ServerLevel level) {
			wake(level);
		}
		super.tick();
		if (level().isClientSide()) {
			if (stage() != lastSeen) {
				lastSeen = stage();
				stageLived = 0;
			}
			if (awake()) {
				lived++;
				stageLived++;
			} else {
				stageLived = entityData.get(HELD);
			}
		}
	}

	private void wake(ServerLevel level) {
		boolean was = awake(), now = Hour.running(level);
		if (!now) {
			double reach = kind == Kind.COLOSSUS ? was && posed ? 40 : 9 : was && posed ? SLEEPS : WAKES;
			for (ServerPlayer player : level.players()) {
				now |= player.isAlive() && !player.isSpectator() && player.distanceToSqr(this) < reach * reach;
			}
		}
		if (!now && !posed) {
			// It was half-way through something.
			posed = true;
			if (kind != Kind.COLOSSUS && random.nextInt(3) == 0) {
				ticks = 0;
			} else {
				stage(kind == Kind.ECHO ? CASTING : WINDING);
				ticks = (int) (windup() * (kind == Kind.COLOSSUS ? 0.72 : 0.3 + 0.6 * random.nextDouble()));
			}
			was = true;
		}
		posed = true;
		if (was != now) {
			if (!now) {
				entityData.set(HELD, ticks);
				getNavigation().stop();
			}
			entityData.set(AWAKE, now);
			if (now && waiting > 0) {
				float all = waiting;
				waiting = 0;
				MagusNetworking.effect(level, FxKind.HOUR, this, getBoundingBox().getCenter(), new Vec3(getBbWidth(), 0, 0), 5);
				MagusSounds.play(level, position(), MagusSounds.STRIKE_HEAVY, 1, 1.1F);
				hurtServer(level, waitingFrom == null ? damageSources().magic() : damageSources().indirectMagic(waitingFrom, waitingFrom), all);
			}
		}
		if (!now) {
			setDeltaMovement(Vec3.ZERO);
		}
	}

	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || !awake();
	}

	@Override
	public void travel(Vec3 input) {
		if (awake()) {
			super.travel(input);
		}
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage) {
		if (awake()) {
			super.knockback(strength, x, z, source, damage);
		}
	}

	@Override
	public boolean isPushable() {
		return awake() && kind != Kind.COLOSSUS && super.isPushable();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (!awake()) {
			waiting = Math.min(getMaxHealth() * WAITING, waiting + amount);
			if (source.getEntity() instanceof LivingEntity by) {
				waitingFrom = by;
			}
			MagusNetworking.effect(level, FxKind.HOUR, this, getBoundingBox().getCenter(), new Vec3(getBbWidth(), getBbHeight(), 0), 4);
			return true;
		}
		// Coming at you behind it. Go round, or wait until it's busy.
		if (kind == Kind.HOURGUARD && stage() == ABOUT && source.getEntity() != null && flat(position(), source.getEntity().position()).dot(ahead()) > 0.3 && SpellEngine.state(this).stagger <= 0) {
			amount *= 0.5F;
			MagusSounds.play(level, position(), MagusSounds.MICHAEL_CLANG, 0.5F, 1.5F);
		}
		return super.hurtServer(level, source, amount);
	}

	/** How much is on its way to it. */
	public float waiting() {
		return waiting;
	}

	// ------------------------------------------------------------------ thinking

	private void show(int what, Vec3 at, Vec3 more) {
		MagusNetworking.effect((ServerLevel) level(), FxKind.HOUR, this, at, more, what);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (!settled) {
			settled = true;
			if (soldier()) {
				targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, HourMob.class, 10, true, false, (who, in) -> who instanceof HourMob other && other.soldier() && other.red() != red()));
			}
		}
		super.customServerAiStep(level);
		ticks++;
		if (kind == Kind.COLOSSUS) {
			watched(level);
		}
		for (Later cut : List.copyOf(coming)) {
			if (tickCount >= cut.when) {
				coming.remove(cut);
				show(cut.fx, cut.at, new Vec3(cut.reach, 0, 0));
				MagusSounds.play(level, cut.at, MagusSounds.CLOCK_TICK, 1.4F, 0.7F);
				for (LivingEntity near : near(cut.at, cut.reach, 2.2)) {
					SpellEngine.strike(this, near, this, cut.type, cut.amount, new Vec3(0, 0.3, 0));
				}
			}
		}
		ring();
		LivingEntity prey = getTarget();
		if (prey == null || !prey.isAlive()) {
			if (stage() != ABOUT && ticks > 60) {
				stage(ABOUT);
			}
			return;
		}
		if (kind == Kind.ECHO) {
			trail.addLast(prey.position());
			if (trail.size() > 12) {
				trail.removeFirst();
			}
		}
		if (SpellEngine.state(this).stagger > 0 && kind != Kind.COLOSSUS) {
			if (stage() == WINDING || stage() == CASTING) {
				stage(RESTING);
			}
			getNavigation().stop();
			return;
		}
		switch (kind) {
			case HOURGUARD -> guard(level, prey);
			case ARCHER -> shoot(level, prey);
			case TOCK -> roll(level, prey);
			case ECHO -> follow(level, prey);
			case COLOSSUS -> loom(level, prey);
		}
	}

	private void guard(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		switch (stage()) {
			case ABOUT -> {
				getLookControl().setLookAt(prey, 30, 30);
				getNavigation().moveTo(prey, gap < 5 ? 0.8 : 1.1);
				if (--rest <= 0 && gap < 3.4 && hasLineOfSight(prey)) {
					swings = 0;
					stage(WINDING);
				}
			}
			case WINDING -> {
				getNavigation().stop();
				if (ticks < windup() - 4) {
					face(prey.position(), 25);
					way = ahead();
				}
				if (ticks >= windup() - (swings > 0 ? 5 : 0)) {
					stage(STRIKING);
					setDeltaMovement(way.scale(0.55));
					needsSync = true;
					MagusSounds.play(level, position(), MagusSounds.MICHAEL_SWING, 0.6F, 1.3F);
				}
			}
			case STRIKING -> {
				if (ticks <= 4 && sweep(level, position().add(way.scale(1.5)), BLADE - 0.6, "hour_blade", 8, way.scale(0.35).add(0, 0.1, 0), true)) {
					stage(RESTING);
				} else if (ticks > 6) {
					// Everything here gets done twice.
					stage(swings++ == 0 && gap < 5 ? WINDING : RESTING);
				}
			}
			default -> {
				if (ticks > 20) {
					stage(ABOUT);
					rest = 12 + random.nextInt(18);
				}
			}
		}
	}

	private void shoot(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		if (stage() == ABOUT) {
			getLookControl().setLookAt(prey, 30, 30);
			if (ticks % 10 == 1) {
				Vec3 off = flat(prey.position(), position()).yRot(0.5F * around).scale(Mth.clamp(gap, 9, 14));
				Vec3 to = prey.position().add(off);
				getNavigation().moveTo(to.x, to.y, to.z, 1);
			}
			if (--rest <= 0 && gap < 24 && hasLineOfSight(prey)) {
				stage(CASTING);
			}
			return;
		}
		getNavigation().stop();
		if (stage() == CASTING) {
			Vec3 from = position().add(0, 1.5, 0).add(ahead().scale(0.6));
			if (ticks < windup() - 6) {
				face(prey.position(), 30);
				way = prey.getBoundingBox().getCenter().add(prey.getKnownMovement().multiply(1, 0, 1).scale(gap / 2.2)).subtract(from).normalize();
			}
			if (ticks == windup() - 6) {
				show(17, from, way.scale(Math.min(24, gap + 4)));
			}
			if (ticks >= windup()) {
				for (int i = -1; i <= 1; i++) {
					level.addFreshEntity(new DartEntity(level, this, DartEntity.Look.HAND, from, way.yRot(i * 0.12F), 1.7, i == 0 ? 8 : 5, i == 0 ? 1.2F : 0.8F));
				}
				MagusSounds.play(level, from, MagusSounds.CLOCK_TICK, 1.2F, 1.1F);
				stage(RESTING);
			}
		} else if (ticks > 16) {
			stage(ABOUT);
			rest = 24 + random.nextInt(24);
			around = -around;
		}
	}

	private void roll(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		switch (stage()) {
			case ABOUT -> {
				getLookControl().setLookAt(prey, 30, 30);
				getNavigation().moveTo(prey, 1.1);
				if (--rest <= 0 && gap < 6.5 && hasLineOfSight(prey)) {
					stage(WINDING);
				}
			}
			case WINDING -> {
				getNavigation().stop();
				face(prey.position(), 40);
				way = flat(position(), prey.position());
				if (ticks >= windup()) {
					stage(STRIKING);
					setDeltaMovement(way.scale(1.05).add(0, 0.28, 0));
					needsSync = true;
					MagusSounds.play(level, position(), MagusSounds.CLOCK_TICK, 0.8F, 1.5F);
				}
			}
			case STRIKING -> {
				if (sweep(level, position(), 0.7, "tock", 5, way.scale(0.2), true) || ticks > 14) {
					stage(RESTING);
				}
			}
			default -> {
				if (ticks > 14) {
					stage(ABOUT);
					rest = 10 + random.nextInt(25);
				}
			}
		}
	}

	/** Somebody who got out, or most of them did. It does to you what you were doing a moment ago, where you were doing it. */
	private void follow(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		fallDistance = 0;
		if (stage() == ABOUT) {
			getLookControl().setLookAt(prey, 30, 30);
			if (gap > 7) {
				getNavigation().moveTo(prey, 1);
			} else {
				getNavigation().stop();
			}
			if (--rest <= 0 && gap < 15) {
				stage(CASTING);
				MagusSounds.play(level, position(), MagusSounds.ECHO_SIGH, 1.2F, 0.95F + 0.1F * random.nextFloat());
			}
			return;
		}
		getNavigation().stop();
		face(prey.position(), 20);
		if (stage() == CASTING) {
			if (ticks >= windup() && ticks <= windup() + 24 && (ticks - windup()) % 8 == 0 && !trail.isEmpty()) {
				Vec3 at = trail.getFirst();
				coming.add(new Later(at, tickCount + 15, CUT, "echo_cut", 8, 20));
				show(19, at, new Vec3(CUT, 15, 0));
			}
			if (ticks > windup() + 40) {
				stage(ABOUT);
				rest = 36 + random.nextInt(24);
			}
		} else {
			stage(ABOUT);
		}
	}

	// ------------------------------------------------------------------ the big one

	private void watched(ServerLevel level) {
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		if (tickCount % 10 == 0) {
			for (ServerPlayer player : level.players()) {
				if (player.distanceToSqr(this) < 32 * 32 && getTarget() != null) {
					bar.addPlayer(player);
				} else {
					bar.removePlayer(player);
				}
			}
		}
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		super.remove(reason);
	}

	private void ring() {
		if (ringAt == null) {
			return;
		}
		double r = 2 + (tickCount - ringSince) * RING_SPEED;
		if (r > RING) {
			ringAt = null;
			return;
		}
		for (LivingEntity near : near(ringAt, RING + 1, 1.2)) {
			if (Math.abs(near.position().subtract(ringAt).horizontalDistance() - r) < 0.6 && near.getY() < ringAt.y + 0.9 && struckByRing.add(near.getId())) {
				SpellEngine.strike(this, near, this, "colossus_ring", 7, flat(ringAt, near.position()).scale(0.4).add(0, 0.35, 0));
			}
		}
	}

	private final java.util.Set<Integer> struckByRing = new java.util.HashSet<>();

	private void rings(Vec3 at) {
		ringAt = at;
		ringSince = tickCount;
		struckByRing.clear();
		show(14, at, new Vec3(RING, RING_SPEED, 2));
	}

	private void land(ServerLevel level, Vec3 at, double reach, float amount) {
		show(13, at, new Vec3(reach, 0, 0));
		MagusSounds.play(level, at, MagusSounds.MAUL_LAND, 2.6F, 1);
		for (LivingEntity near : near(at, reach, 2.4)) {
			SpellEngine.strike(this, near, this, "colossus_maul", amount, flat(at, near.position()).scale(0.8).add(0, 0.5, 0));
		}
	}

	private void loom(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		boolean hurt = getHealth() < getMaxHealth() * 0.5F;
		switch (stage()) {
			case WINDING -> {
				getNavigation().stop();
				if (ticks < 22) {
					face(prey.position(), 8);
				}
				if (ticks == 20 || ticks > 20 && mark == null) {
					mark = position().add(ahead().scale(4.2));
					show(12, mark, new Vec3(MAUL, windup() - ticks, 0));
				}
				if (ticks >= windup()) {
					land(level, mark == null ? position().add(ahead().scale(4.2)) : mark, MAUL, 15);
					rings(mark == null ? position() : mark);
					mark = null;
					stage(STRIKING);
					if (hurt) {
						// The floor carries on with it, in a straight line.
						for (int i = 1; i <= 5; i++) {
							Vec3 at = position().add(ahead().scale(6 + i * 3.2));
							coming.add(new Later(at, tickCount + 5 * i + 8, 1.9, "colossus_maul", 10, 18));
							show(12, at, new Vec3(1.9, 5 * i + 8, 0));
						}
					}
				}
			}
			case SWEEPING -> {
				getNavigation().stop();
				if (ticks < 14) {
					face(prey.position(), 10);
				}
				if (ticks == 8) {
					show(15, position(), new Vec3(ARC, windup() - 8, getYRot()));
				}
				if (ticks >= windup()) {
					stage(SWEPT);
					show(16, position(), new Vec3(ARC, 0, getYRot()));
					MagusSounds.play(level, position(), MagusSounds.MAUL_SWING, 2.2F, 1);
					for (LivingEntity near : near(position(), ARC, 2.6)) {
						Vec3 to = flat(position(), near.position());
						if (to.dot(ahead()) > Math.cos(Math.toRadians(ARC_HALF))) {
							if (Wards.isParrying(near, position())) {
								Wards.parried(near, near.getEyePosition());
								rest = 50;
								stage(RESTING);
								return;
							}
							SpellEngine.strike(this, near, this, "colossus_sweep", 12, to.scale(1.1).add(0, 0.3, 0));
						}
					}
				}
			}
			case LEAPING -> {
				getNavigation().stop();
				if (ticks == 20) {
					mark = prey.position();
					show(12, mark, new Vec3(MAUL + 0.8, windup() - 20, 0));
					MagusSounds.play(level, position(), MagusSounds.MAUL_SWING, 2, 0.7F);
				}
				if (ticks < 20) {
					face(prey.position(), 12);
				} else if (mark != null && ticks <= windup()) {
					float k = (ticks - 20F) / (windup() - 20);
					Vec3 off = mark.subtract(position()).multiply(1, 0, 1);
					double left = windup() - ticks + 1;
					double up = mark.y + 4.5 * 4 * k * (1 - k);
					setPos(getX() + off.x / left, Math.max(mark.y, up), getZ() + off.z / left);
					setDeltaMovement(Vec3.ZERO);
					fallDistance = 0;
					needsSync = true;
				}
				if (ticks >= windup() && mark != null) {
					land(level, mark, MAUL + 0.8, 15);
					rings(mark);
					mark = null;
					stage(STRIKING);
				}
			}
			case STRIKING, SWEPT, RESTING -> {
				if (ticks > (hurt ? 20 : 30) + (stage() == RESTING ? rest : 0)) {
					stage(ABOUT);
					rest = hurt ? 6 : 14;
				}
			}
			default -> {
				if (stage() != ABOUT) {
					stage(ABOUT);
				}
				mark = null;
				getLookControl().setLookAt(prey, 30, 30);
				getNavigation().moveTo(prey, 1);
				if (--rest <= 0) {
					if (gap > 8 && gap < 22 && random.nextInt(12) == 0) {
						stage(LEAPING);
					} else if (gap < 6.4) {
						stage(swings++ % 2 == 0 ? SWEEPING : WINDING);
					}
				}
			}
		}
	}

	/** For films. */
	public void pose(int stage, int held) {
		posed = true;
		stage(stage);
		ticks = held;
		entityData.set(HELD, held);
	}

	// ------------------------------------------------------------------ the rest of it

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!byPlayer) {
			return;
		}
		switch (kind) {
			case HOURGUARD -> {
				if (random.nextFloat() < 0.1F) {
					spawnAtLocation(level, WearItem.of(Suit.HOURGUARD, random));
				}
				if (random.nextFloat() < 0.05F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ARMS.get(Arm.MINUTE_HAND)));
				}
				if (random.nextFloat() < 0.35F) {
					spawnAtLocation(level, new ItemStack(MagusItems.SPARE_SECOND));
				}
			}
			case ARCHER -> {
				if (random.nextFloat() < 0.06F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ARMS.get(Arm.MINUTE_HAND)));
				}
				if (random.nextFloat() < 0.35F) {
					spawnAtLocation(level, new ItemStack(MagusItems.SPARE_SECOND));
				}
			}
			case TOCK -> {
				if (random.nextFloat() < 0.5F) {
					spawnAtLocation(level, new ItemStack(MagusItems.SPARE_SECOND));
				}
			}
			case ECHO -> {
				spawnAtLocation(level, new ItemStack(MagusItems.SPARE_SECOND, 1 + random.nextInt(2)));
				if (random.nextFloat() < 0.35F) {
					spawnAtLocation(level, new ItemStack(MagusItems.STILL_PAGE));
				}
				if (random.nextFloat() < 0.06F) {
					spawnAtLocation(level, WearItem.of(Wear.SECOND_HAND, random));
				}
			}
			case COLOSSUS -> {
				int near = (int) Math.max(1, level.players().stream().filter(p -> p.distanceToSqr(this) < 40 * 40 && (Hour.cogs(p) & Hour.GREAT) == 0).count());
				spawnAtLocation(level, new ItemStack(MagusItems.GREAT_COG, near));
				spawnAtLocation(level, new ItemStack(MagusItems.SPARE_SECOND, 4 + random.nextInt(4)));
				spawnAtLocation(level, WearItem.of(Suit.HOURGUARD, random));
				if (random.nextFloat() < 0.5F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ARMS.get(Arm.PALACE_MAUL)));
				}
				if (random.nextFloat() < 0.25F) {
					spawnAtLocation(level, WearItem.of(Wear.COLOSSUS_CROWN, random));
				}
			}
		}
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return switch (kind) {
			case TOCK -> MagusSounds.CLOCK_TICK;
			case ECHO -> MagusSounds.ECHO_SIGH;
			default -> MagusSounds.HOURGUARD_HURT;
		};
	}

	@Override
	protected SoundEvent getDeathSound() {
		return getHurtSound(null);
	}

	@Override
	public float getVoicePitch() {
		return (kind == Kind.COLOSSUS ? 0.6F : Mth.lerp(random.nextFloat(), 0.9F, 1.1F)) * (isDeadOrDying() ? 0.75F : 1);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return kind != Kind.COLOSSUS && super.removeWhenFarAway(distance);
	}
}
