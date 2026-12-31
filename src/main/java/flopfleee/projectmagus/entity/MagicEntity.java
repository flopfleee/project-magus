package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.SpellEngine;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Base for everything a spell leaves in the world. The server runs the rules in {@link #serverTick}; the client only
 * reads the synced fields and draws. Never saved to disk, so a crash can't leave a stray spell in someone's world.
 */
public abstract class MagicEntity extends Entity {
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(MagicEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(MagicEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(MagicEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SEED = SynchedEntityData.defineId(MagicEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> POWER = SynchedEntityData.defineId(MagicEntity.class, EntityDataSerializers.FLOAT);

	private static final EntityDataAccessor<Integer> LEVEL = SynchedEntityData.defineId(MagicEntity.class, EntityDataSerializers.INT);

	/** Set by the client so entities can spawn particles without common code touching client classes. */
	public static Consumer<MagicEntity> clientTicker = entity -> {
	};

	private LivingEntity owner;
	private LivingEntity target;
	/** Ticks since the stage last changed. Counted separately on each side. */
	public int stageTick;
	/** Recent positions, newest first. Client only, for trails. */
	public final Deque<Vec3> trail = new ArrayDeque<>();
	protected int trailLength = 0;
	public boolean empowered;

	protected MagicEntity(EntityType<?> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.setNoGravity(true);
	}

	protected void setup(LivingEntity owner, LivingEntity target, Vec3 pos, float yaw) {
		this.owner = owner;
		this.entityData.set(OWNER, owner == null ? -1 : owner.getId());
		this.entityData.set(LEVEL, owner == null ? 1 : SpellEngine.state(owner).castLevel);
		setTarget(target);
		this.entityData.set(SEED, this.random.nextInt(1 << 20));
		this.snapTo(pos.x, pos.y, pos.z, yaw, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(OWNER, -1);
		data.define(TARGET, -1);
		data.define(STAGE, 0);
		data.define(SEED, 0);
		data.define(POWER, 0F);
		data.define(LEVEL, 1);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (STAGE.equals(accessor)) {
			this.stageTick = 0;
		}
	}

	public LivingEntity getOwner() {
		if (this.owner == null && this.level().getEntity(this.entityData.get(OWNER)) instanceof LivingEntity living) {
			this.owner = living;
		}
		return this.owner;
	}

	protected void setOwner(LivingEntity owner) {
		this.owner = owner;
		this.entityData.set(OWNER, owner == null ? -1 : owner.getId());
	}

	public LivingEntity getTarget() {
		int id = this.entityData.get(TARGET);
		if (id < 0) {
			return null;
		}
		if (this.target == null || this.target.getId() != id) {
			this.target = this.level().getEntity(id) instanceof LivingEntity living ? living : null;
		}
		return this.target;
	}

	protected void setTarget(LivingEntity target) {
		this.target = target;
		this.entityData.set(TARGET, target == null ? -1 : target.getId());
	}

	public int stage() {
		return this.entityData.get(STAGE);
	}

	protected void setStage(int stage) {
		if (stage() != stage) {
			this.entityData.set(STAGE, stage);
			this.stageTick = 0;
		}
	}

	public int seed() {
		return this.entityData.get(SEED);
	}

	/** One spare synced number whose meaning depends on the subclass. */
	public float power() {
		return this.entityData.get(POWER);
	}

	protected void setPower(float power) {
		this.entityData.set(POWER, power);
	}

	/** The {@link flopfleee.projectmagus.magic.SpellTier#level} of the spell that made it. */
	public int spellLevel() {
		return this.entityData.get(LEVEL);
	}

	/** How much bigger than a common spell it is, both for hitting things and for drawing. Most spells grow; some just get more. */
	public float size() {
		return 1;
	}

	protected abstract void serverTick(ServerLevel level);

	/** Whether Stasis can slow this down. True for things that fly. */
	protected boolean slowable() {
		return false;
	}

	/** Whether it is flying about, where something could get hold of it. */
	public boolean isLoose() {
		return slowable();
	}

	/** Dawnflare's light has touched it. Most magic simply goes out. */
	public void purge() {
		discard();
	}

	@Override
	public void tick() {
		super.tick();
		this.stageTick++;
		if (this.level() instanceof ServerLevel serverLevel) {
			if (this.tickCount % 3 != 0 && slowable() && (StasisEntity.slows(serverLevel, this) || UltimateEntity.slows(serverLevel, this))) {
				this.stageTick--; // caught in slowed time: only one tick in three counts
				return;
			}
			if (slowable() && MythicEntity.stops(serverLevel, this)) {
				this.stageTick--;
				return;
			}
			serverTick(serverLevel);
		} else {
			if (this.trailLength > 0) {
				this.trail.addFirst(this.position());
				while (this.trail.size() > this.trailLength) {
					this.trail.removeLast();
				}
			}
			clientTicker.accept(this);
		}
	}

	@Override
	protected InterpolationHandler createInterpolationHandler() {
		return LinearInterpolationHandler.create(this, 2);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
