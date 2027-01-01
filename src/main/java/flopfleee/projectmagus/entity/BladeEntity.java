package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One of five swords that hang behind their caster, then fly in turn. Each can be batted back, faster every time. */
public class BladeEntity extends MagicEntity {
	public static final int HANGING = 0;
	public static final int FLYING = 1;
	public static final int STUCK = 2;
	public static final double SPEED = 1.35;

	private int index;
	private double speed = SPEED;
	private Vec3 direction = Vec3.ZERO;

	public BladeEntity(EntityType<? extends BladeEntity> type, Level level) {
		super(type, level);
		this.trailLength = 6;
	}

	public BladeEntity(ServerLevel level, LivingEntity owner, int index) {
		this(MagusEntities.BLADE, level);
		this.index = index;
		setup(owner, null, seat(owner), 0);
		aimLike(owner);
	}

	/** A fan behind the shoulders. */
	private Vec3 seat(LivingEntity owner) {
		double spread = (this.index - 2) * 0.62;
		Vec3 back = Vec3.directionFromRotation(0, owner.getYRot()).scale(-0.75);
		Vec3 side = back.normalize().cross(new Vec3(0, 1, 0));
		return owner.position().add(back).add(side.scale(spread)).add(0, 2.15 + 0.35 * Math.cos(spread * 1.3), 0);
	}

	private void aimLike(LivingEntity owner) {
		setRot(owner.getYRot(), owner.getXRot());
	}

	public void fly(Vec3 direction, boolean empowered) {
		if (stage() == HANGING) {
			this.direction = direction;
			this.empowered = empowered;
			point();
			setStage(FLYING);
		}
	}

	public void deflect(LivingEntity newOwner, Vec3 newDirection) {
		setOwner(newOwner);
		this.direction = newDirection.normalize();
		this.speed = Math.min(2.4, this.speed * 1.2);
		this.stageTick = 0;
		point();
	}

	public void fade() {
		if (stage() == HANGING) {
			discard();
		}
	}

	private void point() {
		setYRot((float) (Mth.atan2(this.direction.z, this.direction.x) * Mth.RAD_TO_DEG) - 90);
		setXRot((float) -(Mth.atan2(this.direction.y, this.direction.horizontalDistance()) * Mth.RAD_TO_DEG));
	}

	@Override
	protected boolean slowable() {
		return stage() == FLYING;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || stage() == STUCK && this.stageTick > 24 || stage() == HANGING && (!owner.isAlive() || this.stageTick > 40) || this.stageTick > 60) {
			discard();
			return;
		}
		if (stage() == HANGING) {
			setPos(seat(owner));
			aimLike(owner);
		} else if (stage() == FLYING) {
			travel(level, owner);
		}
	}

	private void travel(ServerLevel level, LivingEntity owner) {
		Vec3 from = position();
		Vec3 to = from.add(this.direction.scale(this.speed));
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 1);
			discard();
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(to.subtract(from)).inflate(0.15), e -> SpellEngine.canHarm(owner, e))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, from);
				deflect(victim, owner.getBoundingBox().getCenter().subtract(from));
				return;
			}
			SpellEngine.strike(owner, victim, this, "spectral_blades", this.empowered ? 2.6F : 1.95F, Vec3.ZERO);
			if (!victim.onGround()) {
				// Keeps a juggled target up just long enough for the next one.
				SpellEngine.impulse(victim, new Vec3(this.direction.x * 0.12, 0.2, this.direction.z * 0.12));
			}
			MagusSounds.play(level, victim.position(), MagusSounds.BLADE_HIT, 1.1F, 0.9F + this.random.nextFloat() * 0.2F);
			MagusNetworking.effect(level, FxKind.BLADE_HIT, victim, victim.getBoundingBox().getCenter(), this.direction, 1);
			discard();
			return;
		}
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			setPos(block.getLocation().subtract(this.direction.scale(0.45)));
			setStage(STUCK);
			MagusSounds.play(level, position(), MagusSounds.BLADE_HIT, 0.7F, 1.3F);
			return;
		}
		setPos(to);
	}
}
