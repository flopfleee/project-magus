package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A wide scythe stroke that leaves the blade and keeps going, flat and waist high. Too wide to sidestep up close, but you can jump it. */
public class CrescentEntity extends MagicEntity implements flopfleee.projectmagus.magic.Heavy {
	public static final int FLYING = 0;
	public static final int SPENT = 1;
	public static final double HALF_WIDTH = 2.0;
	public static final double RANGE = 18;

	private Vec3 direction = Vec3.ZERO;
	private double speed = 1.05;
	private double travelled;
	private final Set<Integer> struck = new HashSet<>();

	public CrescentEntity(EntityType<? extends CrescentEntity> type, Level level) {
		super(type, level);
	}

	/** @param pos the middle of the blade */
	public CrescentEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction, boolean empowered) {
		this(MagusEntities.CRESCENT, level);
		setup(owner, null, pos, owner.getYRot());
		this.direction = direction;
		this.empowered = empowered;
		point();
	}

	/** Turns the blade to lie along its path. */
	private void point() {
		setYRot((float) Math.toDegrees(Math.atan2(this.direction.z, this.direction.x)) - 90);
		setXRot((float) -Math.toDegrees(Math.atan2(this.direction.y, this.direction.horizontalDistance())));
	}

	@Override
	public flopfleee.projectmagus.magic.Spell heavySpell() {
		return flopfleee.projectmagus.magic.Spell.REAPERS_CRESCENT;
	}

	@Override
	public Vec3 heading() {
		return stage() == FLYING ? this.direction : null;
	}

	@Override
	protected boolean slowable() {
		return stage() == FLYING;
	}

	@Override
	public void purge() {
		setStage(SPENT);
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == SPENT || owner == null) {
			if (this.stageTick > 6) {
				discard();
			}
			return;
		}
		Vec3 from = position();
		Vec3 step = this.direction.scale(this.speed);
		Vec3 to = from.add(step);
		if (flopfleee.projectmagus.magic.Clash.met(this, from, this.direction.scale(this.speed))) {
			return;
		}
		this.travelled += this.speed;
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 4);
			setStage(SPENT);
			return;
		}
		if (this.travelled > RANGE || level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
			setStage(SPENT);
			return;
		}
		Vec3 across = Vec3.directionFromRotation(0, getYRot() + 90);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HALF_WIDTH).expandTowards(step), e -> SpellEngine.canHarm(owner, e))) {
			Vec3 offset = victim.getBoundingBox().getCenter().subtract(from);
			double ahead = offset.dot(this.direction);
			double half = victim.getBbWidth() / 2;
			boolean inLine = ahead > -half - 0.3 && ahead < this.speed + half + 0.2 && Math.abs(offset.dot(across)) < HALF_WIDTH + half;
			// A thin blade: feet above it, or head below it, and it passes.
			boolean inHeight = victim.getY() < Math.max(from.y, to.y) + 0.05 && victim.getBoundingBox().maxY > Math.min(from.y, to.y) - 0.1;
			if (!inLine || !inHeight || this.struck.contains(victim.getId())) {
				continue;
			}
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, victim.getEyePosition().add(victim.getLookAngle().scale(0.8)));
				setOwner(victim);
				Vec3 back = owner.getBoundingBox().getCenter().subtract(from);
				this.direction = back.normalize();
				this.speed = Math.min(1.7, this.speed * 1.2);
				this.travelled = 0;
				this.struck.clear();
				point();
				return;
			}
			this.struck.add(victim.getId());
			if (SpellEngine.strike(owner, victim, this, "reapers_crescent", this.empowered ? 8 : 6, this.direction.scale(0.4).add(0, 0.24, 0))) {
				SpellEngine.stagger(victim, 12);
			}
			MagusSounds.play(level, victim.position(), MagusSounds.CRESCENT_HIT, 1.3F, 1);
			MagusNetworking.effect(level, FxKind.CRESCENT_HIT, victim, victim.getBoundingBox().getCenter(), across, 1);
		}
		setPos(to);
	}
}
