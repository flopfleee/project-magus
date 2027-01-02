package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Something that always shows what it's about to do before it does it. Both sides know which bit of it they're on. */
public abstract class StagedMob extends Monster {
	public static final int ABOUT = 0;
	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(StagedMob.class, EntityDataSerializers.INT);
	/** Ticks since the stage last changed. Server only. */
	protected int ticks;
	protected int rest = 20;
	protected Vec3 way = Vec3.ZERO;
	protected final Set<Integer> struck = new HashSet<>();

	// Client only.
	public int stageSince;
	private int lastStage;

	protected StagedMob(EntityType<? extends StagedMob> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STAGE, ABOUT);
	}

	public int stage() {
		return entityData.get(STAGE);
	}

	public void stage(int stage) {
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

	/** Whether that is somebody that one of these would hurt. They are all on the same side, mostly. */
	protected boolean fair(LivingEntity who) {
		return who != this && who.isAlive() && (who == getTarget() || !(who instanceof StagedMob) && !(who instanceof Stallkeeper) && !(who instanceof PackSnail) && !(who instanceof Courtier) && !(who instanceof Mayfly) && !(who instanceof Monster));
	}

	protected void face(Vec3 at, float most) {
		Vec3 to = at.subtract(position());
		if (to.horizontalDistanceSqr() < 0.01) {
			return;
		}
		float now = getYRot() + Mth.clamp(Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90 - getYRot()), -most, most);
		setYRot(now);
		setYBodyRot(now);
		setYHeadRot(now);
	}

	protected Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	protected static Vec3 flat(Vec3 from, Vec3 to) {
		return to.subtract(from).multiply(1, 0, 1).normalize();
	}

	protected List<LivingEntity> near(Vec3 at, double reach, double tall) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach, tall, reach), e -> fair(e) && SpellEngine.canHarm(this, e) && e.position().subtract(at).horizontalDistance() <= reach + e.getBbWidth() / 2);
	}

	/** Hits everybody in reach once. @param stops whether somebody parrying it stops the whole thing @return whether it was stopped */
	protected boolean sweep(ServerLevel level, Vec3 at, double reach, String type, float amount, Vec3 knock, boolean stops) {
		for (LivingEntity near : near(at, reach, 2.2)) {
			if (!struck.add(near.getId())) {
				continue;
			}
			if (stops && Wards.isParrying(near, position())) {
				Wards.parried(near, near.getEyePosition());
				SpellEngine.stagger(this, 45);
				return true;
			}
			SpellEngine.strike(this, near, this, type, amount, knock);
			hit(level, near);
		}
		return false;
	}

	protected void hit(ServerLevel level, LivingEntity who) {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return !hasCustomName() && !isPersistenceRequired();
	}
}
