package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A shield held overhead. It drinks whatever falls on it and lends the power to the holder's next attack. */
public class AegisEntity extends MagicEntity {
	public static final int UP = 0;
	public static final int CHARGED = 1;
	public static final int FADING = 2;
	public static final double RADIUS = 2.4;
	private static final int LIFETIME = 38;

	public AegisEntity(EntityType<? extends AegisEntity> type, Level level) {
		super(type, level);
	}

	public AegisEntity(ServerLevel level, LivingEntity owner) {
		this(MagusEntities.AEGIS, level);
		setup(owner, null, above(owner), owner.getYRot());
	}

	private static Vec3 above(LivingEntity owner) {
		return owner.position().add(0, owner.getBbHeight() + 0.75, 0);
	}

	public boolean isUp() {
		return isAlive() && stage() != FADING;
	}

	public boolean covers(Vec3 point) {
		return point.y < getY() + 0.5 && point.subtract(position()).horizontalDistance() < RADIUS;
	}

	public void absorbBlast() {
		if (getOwner() != null) {
			CasterState state = SpellEngine.state(getOwner());
			state.mana = Math.min(state.maxMana, state.mana + 25);
			state.empowered = true;
			state.dirty = true;
			MagusNetworking.animate(getOwner(), "aegis_brace");
		}
		setStage(CHARGED);
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || !owner.isAlive()) {
			discard();
			return;
		}
		setPos(above(owner));
		setYRot(owner.getYRot());
		if (stage() == FADING) {
			if (this.stageTick > 8) {
				discard();
			}
			return;
		}
		if (stage() == UP && this.stageTick > LIFETIME || stage() == CHARGED && this.stageTick > 24) {
			setStage(FADING);
			return;
		}
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(0.5, 1.5, 0.5))) {
			if (projectile.getOwner() != owner && projectile.getDeltaMovement().y < -0.35 && covers(projectile.position())) {
				projectile.discard();
				setStage(CHARGED);
			}
		}
	}
}
