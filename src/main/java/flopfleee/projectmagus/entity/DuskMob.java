package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

import net.minecraft.world.phys.Vec3;

/**
 * What hunts in the Gloaming. Hounds go round you until one of them has made up its mind. The huntsman lowers his spear and
 * rides at you. A nightmare only ever moves while nobody is looking at it, and has borrowed somebody's shape to do it in.
 */
public class DuskMob extends Monster {
	public enum Kind { HOUND, HUNTSMAN, NIGHTMARE }

	public static final int PROWLING = 0, WINDING = 1, STRIKING = 2, RESTING = 3, THROWING = 4, FROZEN = 5;
	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(DuskMob.class, EntityDataSerializers.INT);
	public static final double CHARGE = 20;
	public final Kind kind;
	private int ticks;
	private int rest;
	private int around = 1;
	private int stared;
	private Vec3 way = Vec3.ZERO;
	private final Set<Integer> struck = new HashSet<>();

	// Client only.
	public int stageSince;
	private int lastStage;

	public DuskMob(EntityType<? extends DuskMob> type, Level level, Kind kind) {
		super(type, level);
		this.kind = kind;
		xpReward = new int[]{6, 40, 12}[kind.ordinal()];
		around = random.nextBoolean() ? 1 : -1;
	}

	public static AttributeSupplier.Builder attributes(Kind kind) {
		int i = kind.ordinal();
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, new double[]{20, 110, 36}[i]).add(Attributes.MOVEMENT_SPEED, new double[]{0.34, 0.33, 0.4}[i]).add(Attributes.ARMOR, new double[]{0, 6, 0}[i])
				.add(Attributes.FOLLOW_RANGE, new double[]{26, 60, 34}[i]).add(Attributes.STEP_HEIGHT, kind == Kind.HUNTSMAN ? 1.6 : 1.1).add(Attributes.KNOCKBACK_RESISTANCE, kind == Kind.HUNTSMAN ? 0.8 : 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STAGE, PROWLING);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (who, level) -> !Gloam.hidden(who)));
	}

	public int stage() {
		return entityData.get(STAGE);
	}

	public int windup() {
		return switch (kind) {
			case HOUND -> 16;
			case HUNTSMAN -> 28;
			case NIGHTMARE -> 13;
		};
	}

	private void stage(int stage) {
		entityData.set(STAGE, stage);
		ticks = 0;
		struck.clear();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && stage() != lastStage) {
			lastStage = stage();
			stageSince = tickCount;
		}
	}

	private boolean lit() {
		return level().getBrightness(LightLayer.BLOCK, BlockPos.containing(getEyePosition())) > 7;
	}

	/** Whether there is anybody looking at it. */
	private boolean watched(ServerLevel level) {
		for (Player player : level.players()) {
			if (player.isSpectator() || player.distanceToSqr(this) > 40 * 40) {
				continue;
			}
			Vec3 to = getBoundingBox().getCenter().subtract(player.getEyePosition());
			if (player.getViewVector(1).dot(to.normalize()) > 0.55 && player.hasLineOfSight(this)) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		LivingEntity prey = getTarget();
		if (prey != null && kind != Kind.HUNTSMAN && Gloam.hidden(prey) && distanceTo(prey) > 4 && random.nextInt(30) == 0) {
			setTarget(null); // it was there a moment ago
			prey = null;
		}
		if (prey == null || !prey.isAlive()) {
			if (stage() != PROWLING) {
				stage(PROWLING);
			}
			if (kind == Kind.NIGHTMARE && getCustomName() != null) {
				setCustomName(null);
			}
			return;
		}
		ticks++;
		if (kind == Kind.NIGHTMARE) {
			stalk(level, prey);
			return;
		}
		if (SpellEngine.state(this).stagger > 0) {
			if (stage() == WINDING || stage() == THROWING) {
				stage(RESTING);
			}
			getNavigation().stop();
			return;
		}
		if (kind == Kind.HOUND) {
			pack(level, prey);
		} else {
			ride(level, prey);
		}
	}

	private void face(Vec3 at) {
		Vec3 to = at.subtract(position());
		setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90);
		setYBodyRot(getYRot());
		setYHeadRot(getYRot());
	}

	private void bite(ServerLevel level, double reach, String type, float amount, Vec3 knock) {
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach), e -> e != this && !(e instanceof Monster) && !(e instanceof GloamBeast) && !struck.contains(e.getId()))) {
			struck.add(near.getId());
			if (Wards.isParrying(near, position())) {
				Wards.parried(near, near.getEyePosition());
				SpellEngine.stagger(this, 45);
				stage(RESTING);
			} else {
				SpellEngine.strike(this, near, this, type, amount, knock);
			}
		}
	}

	// ------------------------------------------------------------------ hounds

	private void pack(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		switch (stage()) {
			case PROWLING -> {
				getLookControl().setLookAt(prey, 30, 30);
				Vec3 out = position().subtract(prey.position()).multiply(1, 0, 1).normalize();
				if (ticks % 8 == 1) {
					Vec3 to = prey.position().add(out.yRot(0.75F * around).scale(6.5));
					getNavigation().moveTo(to.x, to.y, to.z, 1.15);
				}
				// Only one of them at a time, and a different one each time.
				boolean busy = !level.getEntitiesOfClass(DuskMob.class, getBoundingBox().inflate(14), e -> e != this && e.kind == Kind.HOUND && e.getTarget() == prey && (e.stage() == WINDING || e.stage() == STRIKING)).isEmpty();
				if (--rest <= 0 && !busy && gap < 9 && Math.abs(prey.getY() - getY()) < 3 && hasLineOfSight(prey) && random.nextInt(6) == 0) {
					stage(WINDING);
					MagusSounds.play(level, position(), MagusSounds.DUSK_GROWL, 1.2F, 0.9F + random.nextFloat() * 0.2F);
				}
			}
			case WINDING -> {
				getNavigation().stop();
				if (ticks < windup() - 3) {
					face(prey.position());
					way = prey.position().subtract(position()).multiply(1, 0, 1).normalize();
				}
				if (ticks >= windup()) {
					stage(STRIKING);
					setDeltaMovement(way.scale(Math.min(1.3, 0.35 + gap * 0.13)).add(0, 0.32, 0));
					needsSync = true;
				}
			}
			case STRIKING -> {
				bite(level, 0.4, "dusk_bite", 5, way.scale(0.35).add(0, 0.2, 0));
				if (ticks > 14) {
					stage(RESTING);
				}
			}
			default -> {
				if (ticks > 20) {
					stage(PROWLING);
					rest = 20 + random.nextInt(40);
					around = -around;
				}
			}
		}
	}

	// ------------------------------------------------------------------ the huntsman

	private void ride(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		switch (stage()) {
			case PROWLING -> {
				getLookControl().setLookAt(prey, 30, 30);
				getNavigation().moveTo(prey, gap > 20 ? 1.4 : 1);
				if (--rest <= 0 && gap < 18 && hasLineOfSight(prey)) {
					boolean spear = gap > 9 && random.nextBoolean();
					stage(spear ? THROWING : WINDING);
					MagusSounds.play(level, position(), MagusSounds.STAG_SNORT, 1.8F, spear ? 1.15F : 0.9F);
				}
			}
			case WINDING -> {
				getNavigation().stop();
				if (ticks < windup() - 8) {
					face(prey.position());
					way = prey.position().subtract(position()).multiply(1, 0, 1).normalize();
				}
				if (ticks == windup() - 8) {
					MagusNetworking.effect(level, FxKind.GLOAM, this, position(), way.scale(CHARGE), 9);
				}
				if (ticks >= windup()) {
					stage(STRIKING);
					MagusSounds.play(level, position(), MagusSounds.HOOVES, 2, 1);
				}
			}
			case STRIKING -> {
				face(position().add(way));
				Vec3 was = position();
				move(MoverType.SELF, way.scale(0.95).add(0, -0.2, 0));
				needsSync = true;
				bite(level, 0.6, "hunt_spear", 10, way.scale(0.9).add(0, 0.45, 0));
				if (stage() == STRIKING && (ticks > CHARGE / 0.95 || ticks > 3 && position().subtract(was).horizontalDistance() < 0.35)) {
					stage(RESTING);
				}
			}
			case THROWING -> {
				getNavigation().stop();
				face(prey.position());
				if (ticks == 24) {
					Vec3 hand = getEyePosition().add(0, 0.2, 0);
					level.addFreshEntity(new DuskArrowEntity(level, this, hand, prey.getBoundingBox().getCenter().subtract(hand), 1.2, 7, "hunt_spear", 2));
					MagusSounds.play(level, hand, MagusSounds.DUSK_ARROW, 1.5F, 0.7F);
				}
				if (ticks > 36) {
					stage(RESTING);
				}
			}
			default -> {
				if (ticks > 26) {
					stage(PROWLING);
					rest = 14 + random.nextInt(18);
				}
			}
		}
	}

	// ------------------------------------------------------------------ nightmares

	private void stalk(ServerLevel level, LivingEntity prey) {
		if (getCustomName() == null) {
			// Yours, usually.
			setCustomName(prey.getName().copy());
			setCustomNameVisible(true);
		}
		double gap = distanceTo(prey);
		if (stage() == WINDING || stage() == STRIKING) {
			getNavigation().stop();
			if (stage() == WINDING) {
				if (SpellEngine.state(this).stagger > 0) {
					stage(RESTING);
					return;
				}
				face(prey.position());
				way = prey.position().subtract(position()).multiply(1, 0, 1).normalize();
				if (ticks >= windup()) {
					stage(STRIKING);
					setDeltaMovement(way.scale(0.5).add(0, 0.1, 0));
				}
			} else {
				bite(level, 0.7, "nightmare", 8, way.scale(0.4).add(0, 0.25, 0));
				if (ticks > 7 && stage() == STRIKING) {
					stage(RESTING);
				}
			}
			return;
		}
		if (stage() == RESTING) {
			getNavigation().stop();
			if (ticks > 40) {
				stage(PROWLING);
			}
			return;
		}
		if (watched(level) || lit()) {
			getNavigation().stop();
			setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
			if (stage() != FROZEN) {
				stage(FROZEN);
			}
			// Look at one for long enough and it will go and try somewhere else.
			if (++stared > 160 && !lit()) {
				stared = 0;
				elsewhere(level, prey);
			}
			if (gap < 2.4 && hasLineOfSight(prey) && !lit() && ticks > 25) {
				scream(level);
			}
			return;
		}
		stared = Math.max(0, stared - 1);
		if (stage() != PROWLING) {
			stage(PROWLING);
		}
		getLookControl().setLookAt(prey, 60, 60);
		getNavigation().moveTo(prey, 1.25);
		if (gap < 2.6 && hasLineOfSight(prey)) {
			scream(level);
		}
	}

	private void scream(ServerLevel level) {
		stage(WINDING);
		MagusSounds.play(level, position(), MagusSounds.NIGHTMARE_SCREAM, 1.6F, 0.95F + random.nextFloat() * 0.1F);
		MagusNetworking.effect(level, FxKind.GLOAM, this, getEyePosition(), Vec3.ZERO, 17);
	}

	private void elsewhere(ServerLevel level, LivingEntity prey) {
		Vec3 behind = Vec3.directionFromRotation(0, prey.getYRot() + 180);
		for (int i = 0; i < 10; i++) {
			Vec3 to = prey.position().add(behind.yRot((random.nextFloat() - 0.5F) * 1.4F).scale(9 + random.nextFloat() * 5));
			for (int up = 3; up >= -4; up--) {
				BlockPos at = BlockPos.containing(to).above(up);
				if (level.getBlockState(at.below()).isSolid() && level.getFluidState(at).isEmpty() && level.noCollision(this, getBoundingBox().move(Vec3.atBottomCenterOf(at).subtract(position())))) {
					MagusNetworking.effect(level, FxKind.GLOAM, this, position(), Vec3.ZERO, 6);
					teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
					return;
				}
			}
		}
	}

	// ------------------------------------------------------------------ the rest of it

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Spell spell = source.typeHolder().unwrapKey().map(key -> Spell.byId(key.identifier().getPath())).orElse(null);
		if (spell != null && School.SHADOW.spells.contains(spell)) {
			amount *= 0.6F;
		} else if (spell == Spell.SUNSPEAR || spell == Spell.DAWNFLARE || kind == Kind.NIGHTMARE && lit()) {
			amount *= 1.7F;
		}
		return super.hurtServer(level, source, amount);
	}

	@Override
	public Component getName() {
		return kind == Kind.NIGHTMARE && getCustomName() != null ? getCustomName() : super.getName();
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!byPlayer) {
			return;
		}
		switch (kind) {
			case HOUND -> {
				if (random.nextFloat() < 0.5F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ESSENCES.get(Essence.HOUND)));
				}
			}
			case NIGHTMARE -> {
				if (random.nextFloat() < 0.8F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ESSENCES.get(Essence.MARE)));
				}
				if (random.nextFloat() < 0.08F) {
					spawnAtLocation(level, flopfleee.projectmagus.gear.WearItem.of(flopfleee.projectmagus.gear.Wear.SHADOWSTEPS, random));
				}
			}
			case HUNTSMAN -> {
				for (Essence each : List.of(Essence.HART, Essence.HOUND, Essence.MOTH, Essence.MARE)) {
					spawnAtLocation(level, new ItemStack(MagusItems.ESSENCES.get(each), 1 + random.nextInt(2)));
				}
				spawnAtLocation(level, new ItemStack(MagusItems.MOONFLAX, 4 + random.nextInt(5)));
				if (random.nextFloat() < 0.6F) {
					spawnAtLocation(level, flopfleee.projectmagus.gear.WearItem.of(flopfleee.projectmagus.gear.Suit.WILD_HUNT, random));
				}
				if (random.nextFloat() < 0.6F) {
					spawnAtLocation(level, new ItemStack(MagusItems.PRESSED_PAGE));
				}
			}
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return true;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return kind == Kind.NIGHTMARE ? MagusSounds.NIGHTMARE_HURT : kind == Kind.HUNTSMAN ? MagusSounds.STAG_SNORT : MagusSounds.DUSK_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return kind == Kind.NIGHTMARE ? MagusSounds.NIGHTMARE_SCREAM : kind == Kind.HUNTSMAN ? MagusSounds.HUNT_HORN : MagusSounds.DUSK_HURT;
	}

	@Override
	public float getVoicePitch() {
		return kind == Kind.HOUND ? 1 : 0.8F;
	}

}
