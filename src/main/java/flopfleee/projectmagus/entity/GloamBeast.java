package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What gets hunted in the Gloaming. Harts hear you coming. Moths come to you, if you have brought a light, and aren't as gentle as they look. */
public class GloamBeast extends PathfinderMob {
	private static final EntityDataAccessor<Boolean> WHITE = SynchedEntityData.defineId(GloamBeast.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> STIRRED = SynchedEntityData.defineId(GloamBeast.class, EntityDataSerializers.INT);
	public static final int DUSTING = 26;
	public static final double DUST = 4;
	public final boolean hart;
	private int bolting;
	private int dust;
	private int rest = 60;
	private Vec3 drift;
	private LivingEntity angry;

	public GloamBeast(EntityType<? extends GloamBeast> type, Level level, boolean hart) {
		super(type, level);
		this.hart = hart;
		xpReward = hart ? 10 : 6;
		if (hart) {
			goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.6));
			goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		} else {
			setNoGravity(true);
		}
	}

	public static AttributeSupplier.Builder hart() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.6).add(Attributes.FOLLOW_RANGE, 32);
	}

	public static AttributeSupplier.Builder moth() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(WHITE, false);
		builder.define(STIRRED, 0);
	}

	public void whiten() {
		entityData.set(WHITE, true);
	}

	public boolean white() {
		return entityData.get(WHITE);
	}

	/** For a hart, whether it has heard something. For a moth, how long until it lets go of all that dust. */
	public int stirred() {
		return entityData.get(STIRRED);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (hart) {
			graze(level);
		} else {
			flutter(level);
		}
	}

	private void graze(ServerLevel level) {
		if (bolting > 0) {
			bolting--;
			if (getNavigation().isDone() || bolting % 15 == 0) {
				Player from = level.getNearestPlayer(this, 40);
				if (from != null) {
					Vec3 away = position().subtract(from.position()).multiply(1, 0, 1).normalize().yRot((random.nextFloat() - 0.5F) * 1.1F);
					Vec3 to = position().add(away.scale(12));
					int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(to.x), Mth.floor(to.z));
					getNavigation().moveTo(to.x, Math.min(y, getY() + 4), to.z, 1.75);
				}
			}
			entityData.set(STIRRED, bolting > 0 ? 2 : 0);
			return;
		}
		if (tickCount % 5 != 0) {
			return;
		}
		int heard = 0;
		for (Player player : level.players()) {
			double gap = player.distanceTo(this);
			if (player.isSpectator() || gap > 26) {
				continue;
			}
			double ears = player.isCreative() ? 4 : Gloam.hidden(player) ? 3 : player.isShiftKeyDown() ? 6 : player.isSprinting() ? 24 : 13;
			ears += Gloam.notice(player) * 0.08;
			if (gap < ears) {
				bolt(level);
				return;
			}
			if (gap < ears + 4) {
				heard = 1;
				getNavigation().stop();
				getLookControl().setLookAt(player, 40, 40);
			}
		}
		entityData.set(STIRRED, heard);
	}

	private void bolt(ServerLevel level) {
		bolting = 130;
		getNavigation().stop();
		MagusSounds.play(level, position(), MagusSounds.STAG_SNORT, 1.2F, 1.4F);
	}

	private void flutter(ServerLevel level) {
		fallDistance = 0;
		if (angry != null && (!angry.isAlive() || angry.distanceTo(this) > 30)) {
			angry = null;
		}
		LivingEntity light = angry;
		if (light == null) {
			Player near = level.getNearestPlayer(this, 20);
			if (near != null && !near.isSpectator() && Gloam.notice(near) > 30 && !Gloam.hidden(near)) {
				light = near;
			}
		}
		if (dust > 0) {
			setDeltaMovement(getDeltaMovement().scale(0.7));
			entityData.set(STIRRED, dust);
			if (--dust == 0) {
				shed(level);
				rest = 90 + random.nextInt(60);
			}
			return;
		}
		entityData.set(STIRRED, 0);
		if (light != null) {
			double t = tickCount * 0.06 + getId();
			drift = light.position().add(Math.cos(t) * 3.2, 2.2 + 0.7 * Math.sin(t * 1.7), Math.sin(t) * 3.2);
			if (--rest <= 0 && distanceTo(light) < 5) {
				dust = DUSTING;
				MagusNetworking.effect(level, FxKind.GLOAM, this, new Vec3(getX(), light.getY(), getZ()), Vec3.ZERO, 14);
				MagusSounds.play(level, position(), MagusSounds.MOTH_WINGS, 1.5F, 0.8F);
			}
		} else if (drift == null || position().distanceTo(drift) < 1.5 || random.nextInt(140) == 0) {
			Vec3 from = hasHome() ? Vec3.atCenterOf(getHomePosition()) : position();
			double x = from.x + random.triangle(0, 9), z = from.z + random.triangle(0, 9);
			int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
			drift = new Vec3(x, Mth.clamp(ground + 2.5 + random.nextFloat() * 3, getY() - 4, getY() + 3), z);
		}
		Vec3 to = drift.subtract(position());
		Vec3 pull = to.length() < 0.1 ? Vec3.ZERO : to.normalize().scale(light == null ? 0.018 : 0.045);
		setDeltaMovement(getDeltaMovement().scale(0.9).add(pull).add(0, 0.012 * Math.sin(tickCount * 0.5), 0));
		if (getDeltaMovement().horizontalDistanceSqr() > 0.0004) {
			setYRot(Mth.rotLerp(0.12F, getYRot(), (float) (Mth.atan2(getDeltaMovement().z, getDeltaMovement().x) * Mth.RAD_TO_DEG) - 90));
			setYBodyRot(getYRot());
		}
	}

	private void shed(ServerLevel level) {
		MagusNetworking.effect(level, FxKind.GLOAM, this, position(), Vec3.ZERO, 15);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(DUST, 4.5, DUST), e -> e != this && !(e instanceof GloamBeast) && !(e instanceof DuskMob) && !(e instanceof Hushed))) {
			if (near.position().subtract(position()).horizontalDistance() < DUST && SpellEngine.strike(this, near, this, "moth_dust", 4, Vec3.ZERO)) {
				near.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false));
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity by) {
			if (hart) {
				bolt(level);
			} else {
				angry = by;
				rest = Math.min(rest, 20);
			}
		}
		return hurt;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return hart && super.causeFallDamage(Math.max(0, distance - 6), multiplier, source);
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
		if (hart) {
			super.checkFallDamage(y, onGround, state, pos);
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return true;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!byPlayer) {
			return;
		}
		if (hart) {
			spawnAtLocation(level, new ItemStack(MagusItems.ESSENCES.get(Essence.HART), white() ? 4 : 1 + random.nextInt(2)));
			spawnAtLocation(level, new ItemStack(MagusItems.RAW_VENISON, 2 + random.nextInt(2)));
		} else if (random.nextFloat() < 0.85F) {
			spawnAtLocation(level, new ItemStack(MagusItems.ESSENCES.get(Essence.MOTH)));
		}
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return hart ? MagusSounds.STAG_SNORT : MagusSounds.MOTH_WINGS;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return hart ? MagusSounds.STAG_SNORT : MagusSounds.MOTH_WINGS;
	}

	@Override
	public float getVoicePitch() {
		return hart ? 1.3F : 1.2F;
	}
}
