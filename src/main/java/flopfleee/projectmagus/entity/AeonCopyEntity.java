package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.entity.RisenEntity.Aeon;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** It looks exactly like it. But it has a shadow, and it only knows how to do one thing, which used to be somebody else's. */
public class AeonCopyEntity extends Monster {
	private static final EntityDataAccessor<Boolean> STRIKING = SynchedEntityData.defineId(AeonCopyEntity.class, EntityDataSerializers.BOOLEAN);
	private static final float TAKES = 26;
	private RisenEntity owner;
	private Aeon aeon = Aeon.SOLENNE;
	private float taken;
	private int striking;

	public AeonCopyEntity(EntityType<? extends AeonCopyEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		xpReward = 0;
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STRIKING, false);
	}

	void setup(RisenEntity owner, Aeon aeon) {
		this.owner = owner;
		this.aeon = aeon;
	}

	public Aeon aeon() {
		return aeon;
	}

	public boolean striking() {
		return entityData.get(STRIKING);
	}

	void strike() {
		striking = 26;
		entityData.set(STRIKING, true);
	}

	void stand(Vec3 at, Vec3 towards) {
		float yaw = (float) Math.toDegrees(Math.atan2(towards.z - at.z, towards.x - at.x)) - 90;
		snapTo(at.x, at.y, at.z, yaw, 0);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		needsSync = true;
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		if (owner == null || owner.isRemoved() || owner.act() != RisenEntity.Act.SPLIT) {
			discard();
			return;
		}
		if (striking > 0 && --striking == 0) {
			entityData.set(STRIKING, false);
		}
		if (owner.prey() != null) {
			Vec3 to = owner.prey().position();
			float yaw = (float) Math.toDegrees(Math.atan2(to.z - getZ(), to.x - getX())) - 90;
			setYRot(yaw);
			setYBodyRot(yaw);
			setYHeadRot(yaw);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (owner == null || !(source.getEntity() instanceof LivingEntity by) || by instanceof Monster) {
			return false;
		}
		taken += amount;
		level.broadcastDamageEvent(this, source);
		if (taken >= TAKES) {
			owner.freed(this, by instanceof ServerPlayer player ? player : null);
			discard();
		}
		return true;
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public void checkDespawn() {
	}
}
