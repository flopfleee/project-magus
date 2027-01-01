package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What lives in the Kiln. A slag hound is quick and comes in pairs, and jumps. One of the unfinished is slow, and hits like
 * a dropped anvil. Both of them wind up first where anybody can see it. Fire does them good; ice makes them brittle.
 */
public class KilnMob extends Monster {
	public static final int CHASING = 0, WINDING = 1, STRIKING = 2, RESTING = 3;
	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(KilnMob.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> BRITTLE = SynchedEntityData.defineId(KilnMob.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STOKED = SynchedEntityData.defineId(KilnMob.class, EntityDataSerializers.INT);
	private static final int CRACKED = 100;

	public final boolean hound;
	private int ticks;
	private boolean landed;
	private Vec3 way = Vec3.ZERO;

	// Client only.
	public int stageSince;
	private int lastStage;

	public KilnMob(EntityType<? extends KilnMob> type, Level level, boolean hound) {
		super(type, level);
		this.hound = hound;
		this.xpReward = hound ? 6 : 12;
		setPathfindingMalus(PathType.LAVA, -1);
		setPathfindingMalus(PathType.FIRE, 0);
	}

	public static AttributeSupplier.Builder hound() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.ARMOR, 2).add(Attributes.STEP_HEIGHT, 1.1);
	}

	public static AttributeSupplier.Builder unfinished() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 52).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STAGE, CHASING);
		builder.define(BRITTLE, 0);
		builder.define(STOKED, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	public int stage() {
		return entityData.get(STAGE);
	}

	public boolean brittle() {
		return entityData.get(BRITTLE) > 0;
	}

	public boolean stoked() {
		return entityData.get(STOKED) > 0;
	}

	public int windup() {
		return hound ? 15 : 24;
	}

	private void stage(int stage) {
		entityData.set(STAGE, stage);
		ticks = 0;
		landed = false;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && stage() != lastStage) {
			lastStage = stage();
			stageSince = tickCount;
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		entityData.set(BRITTLE, Math.max(0, entityData.get(BRITTLE) - 1));
		entityData.set(STOKED, Math.max(0, entityData.get(STOKED) - 1));
		LivingEntity prey = getTarget();
		if (prey == null || !prey.isAlive()) {
			if (stage() != CHASING) {
				stage(CHASING);
			}
			return;
		}
		if (SpellEngine.state(this).stagger > 0) {
			if (stage() == WINDING) {
				stage(RESTING); // that is what hitting them first is for
			}
			getNavigation().stop();
			return;
		}
		ticks++;
		double gap = distanceTo(prey);
		switch (stage()) {
			case CHASING -> {
				getLookControl().setLookAt(prey, 30, 30);
				getNavigation().moveTo(prey, stoked() ? 1.35 : 1.1);
				if (gap < (hound ? 6.5 : 3.6) && hasLineOfSight(prey) && Math.abs(prey.getY() - getY()) < 3) {
					stage(WINDING);
					getNavigation().stop();
					MagusSounds.play(level, position(), hound ? MagusSounds.HOUND_GROWL : MagusSounds.METAL_GROAN, 1.2F, 0.9F + random.nextFloat() * 0.2F);
				}
			}
			case WINDING -> {
				getNavigation().stop();
				if (ticks < windup() - 4) {
					getLookControl().setLookAt(prey, 30, 30);
					way = prey.position().subtract(position()).multiply(1, 0, 1).normalize();
					setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
					setYBodyRot(getYRot());
				}
				if (ticks >= windup()) {
					stage(STRIKING);
					if (hound) {
						setDeltaMovement(way.scale(Math.min(1.15, 0.35 + gap * 0.13)).add(0, 0.34, 0));
						needsSync = true;
					} else {
						slam(level);
					}
				}
			}
			case STRIKING -> {
				if (hound && !landed) {
					for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.45), e -> e != this && !(e instanceof KilnMob) && !(e instanceof Monster))) {
						landed = true;
						if (Wards.isParrying(near, position())) {
							Wards.parried(near, near.getEyePosition());
							SpellEngine.stagger(this, 40);
						} else if (SpellEngine.strike(this, near, this, "slag_bite", stoked() ? 6 : 4, way.scale(0.35).add(0, 0.2, 0))) {
							near.igniteForSeconds(2);
						}
					}
				}
				if (ticks > (hound ? 14 : 8)) {
					stage(RESTING);
				}
			}
			default -> {
				if (ticks > (hound ? 22 : 34)) {
					stage(CHASING);
				}
			}
		}
	}

	private void slam(ServerLevel level) {
		Vec3 at = position().add(way.scale(1.9));
		MagusSounds.play(level, at, MagusSounds.FORGE_CLANG, 1.8F, 0.55F);
		MagusNetworking.effect(level, FxKind.KILN, this, at, Vec3.ZERO, 8);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.3, 1.8, 2.3), e -> !(e instanceof Monster))) {
			if (near.position().subtract(at).horizontalDistance() > 2.3) {
				continue;
			}
			if (Wards.isParrying(near, position())) {
				Wards.parried(near, near.getEyePosition());
				SpellEngine.stagger(this, 50);
			} else {
				SpellEngine.strike(this, near, this, "heavy_hand", stoked() ? 12 : 9, way.scale(0.7).add(0, 0.4, 0));
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Spell spell = source.typeHolder().unwrapKey().map(key -> Spell.byId(key.identifier().getPath())).orElse(null);
		if (spell != null && School.CINDER.spells.contains(spell)) {
			entityData.set(STOKED, 120);
			entityData.set(BRITTLE, 0);
			amount *= 0.5F;
		} else if (spell == Spell.FROST_FANGS || spell == Spell.TIDEBREAKER || source.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING)) {
			entityData.set(STOKED, 0);
			if (!brittle()) {
				MagusSounds.play(level, position(), MagusSounds.FORGE_QUENCH, 1, 1.4F);
				MagusNetworking.effect(level, FxKind.KILN, this, position(), Vec3.ZERO, 9);
			}
			entityData.set(BRITTLE, CRACKED);
		} else if (brittle()) {
			amount *= 1.8F;
		}
		return super.hurtServer(level, source, amount);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!byPlayer) {
			return;
		}
		if (hound) {
			if (random.nextFloat() < 0.65F) {
				spawnAtLocation(level, new ItemStack(MagusItems.EVEREMBER));
			}
		} else {
			spawnAtLocation(level, new ItemStack(MagusItems.CASTING_SAND, 1 + random.nextInt(2)));
			if (random.nextFloat() < 0.6F) {
				spawnAtLocation(level, new ItemStack(MagusItems.RAW_KILNSTEEL, 1 + random.nextInt(2)));
			}
		}
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return MagusSounds.METAL_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return hound ? MagusSounds.HOUND_GROWL : MagusSounds.METAL_GROAN;
	}

	@Override
	public float getVoicePitch() {
		return hound ? 1.3F : 0.85F;
	}
}
