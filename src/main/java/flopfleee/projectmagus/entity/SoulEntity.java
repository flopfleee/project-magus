package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the restless dead. Circles its caster, then hunts. It turns slowly, so it can be sidestepped. */
public class SoulEntity extends MagicEntity {
	public static final int ORBIT = 0;
	public static final int HUNT = 1;
	public static final int FADE = 2;
	private static final double MAX_SPEED = 0.92;
	private static final double TURN = 0.17;

	private int index;
	private double speed = 0.35;

	public SoulEntity(EntityType<? extends SoulEntity> type, Level level) {
		super(type, level);
		this.trailLength = 11;
	}

	public SoulEntity(ServerLevel level, LivingEntity owner, LivingEntity target, int index) {
		this(MagusEntities.SOUL, level);
		this.index = index;
		double angle = index * Math.PI * 2 / SpellActions.SOUL_COUNT;
		setup(owner, target, owner.position().add(Math.cos(angle) * 1.8, -0.6, Math.sin(angle) * 1.8), 0);
	}

	public void release(LivingEntity target, Vec3 look, boolean empowered) {
		if (stage() != ORBIT) {
			return;
		}
		setTarget(target);
		this.empowered = empowered;
		// Fan out sideways first, so the swarm closes in from every side instead of in a line.
		Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize();
		double spread = (this.index % 2 == 0 ? 1 : -1) * (0.35 + (this.index / 2) * 0.22);
		setDeltaMovement(look.scale(0.5).add(side.scale(spread)).add(0, 0.12 + (this.index % 3) * 0.13, 0));
		setStage(HUNT);
		MagusNetworking.effect((ServerLevel) level(), FxKind.SOUL_RELEASE, this, position(), getDeltaMovement(), 1);
	}

	/** Fooled by a decoy. */
	public void chase(LivingEntity target) {
		setTarget(target);
	}

	public void disperse() {
		if (stage() != FADE) {
			setDeltaMovement(getDeltaMovement().scale(0.3).add(0, 0.12, 0));
			setStage(FADE);
		}
	}

	@Override
	protected boolean slowable() {
		return stage() == HUNT;
	}

	@Override
	public void purge() {
		disperse();
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		switch (stage()) {
			case ORBIT -> {
				if (owner == null || !owner.isAlive() || this.stageTick > 60) {
					disperse();
					return;
				}
				double angle = this.index * Math.PI * 2 / SpellActions.SOUL_COUNT + this.stageTick * 0.24;
				double rise = Mth.clamp(this.stageTick / 14.0, 0, 1);
				rise = rise * rise * (3 - 2 * rise);
				Vec3 at = owner.position().add(Math.cos(angle) * (1.9 - rise * 0.35), -0.6 + rise * (2.0 + 0.35 * Math.sin(this.index * 2.1 + this.stageTick * 0.2)), Math.sin(angle) * (1.9 - rise * 0.35));
				face(at.subtract(position()));
				setPos(at);
			}
			case HUNT -> hunt(level, owner);
			default -> {
				setPos(position().add(getDeltaMovement()));
				if (this.stageTick > 9) {
					discard();
				}
			}
		}
	}

	private void hunt(ServerLevel level, LivingEntity owner) {
		LivingEntity target = getTarget();
		if (this.stageTick > 80 || target != null && !target.isAlive()) {
			disperse();
			return;
		}
		Vec3 from = position();
		Vec3 heading = getDeltaMovement().normalize();
		if (target != null && this.stageTick > 3) {
			Vec3 wanted = target.getBoundingBox().getCenter();
			double turn = TURN;
			for (SkullWallEntity hungry : level.getEntitiesOfClass(SkullWallEntity.class, getBoundingBox().inflate(4), w -> w.isSolid() && w.getOwner() != owner)) {
				Vec3 lure = hungry.lure(from, wanted);
				if (lure != null) {
					wanted = lure;
					turn = 0.4;
				}
			}
			heading = heading.lerp(wanted.subtract(from).normalize(), turn).normalize();
		}
		this.speed = Math.min(MAX_SPEED, this.speed + 0.045);
		double wobble = Math.sin(this.stageTick * 0.55 + this.index * 1.7) * 0.07;
		Vec3 velocity = heading.scale(this.speed);
		Vec3 to = from.add(velocity).add(0, wobble, 0);

		SkullWallEntity wall = Wards.wallBetween(level, from, to.add(velocity.scale(0.3)), owner);
		if (wall != null) {
			wall.devour(this, from.lerp(to, 0.5));
			discard();
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(velocity).inflate(0.35), e -> SpellEngine.canHarm(owner, e))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, from);
				LivingEntity former = owner;
				setOwner(victim);
				setTarget(former);
				setDeltaMovement(velocity.scale(-1).add(0, 0.1, 0));
				setStage(ORBIT);
				setStage(HUNT);
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "soul_swarm", this.empowered ? 2.0F : 1.5F, Vec3.ZERO)) {
				if (owner != null) {
					owner.heal(0.5F); // the dead bring a little life back with them
				}
				victim.setDeltaMovement(victim.getDeltaMovement().add(heading.scale(0.08)));
			}
			MagusSounds.play(level, to, MagusSounds.SOUL_HIT, 0.9F, 0.85F + this.random.nextFloat() * 0.3F);
			MagusNetworking.effect(level, FxKind.SOUL_BURST, null, to, heading, 1);
			discard();
			return;
		}
		setDeltaMovement(velocity);
		face(velocity);
		setPos(to);
	}

	private void face(Vec3 direction) {
		if (direction.lengthSqr() > 1.0E-5) {
			setYRot((float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90);
			setXRot((float) -(Mth.atan2(direction.y, direction.horizontalDistance()) * Mth.RAD_TO_DEG));
		}
	}
}
