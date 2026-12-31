package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The spinning disc of a Mirror Ward. While it is up, whatever hits the front goes back where it came from. */
public class MirrorEntity extends MagicEntity {
	public static final int UP = 0;
	public static final int PARRIED = 1;

	public MirrorEntity(EntityType<? extends MirrorEntity> type, Level level) {
		super(type, level);
	}

	public MirrorEntity(ServerLevel level, LivingEntity owner) {
		this(MagusEntities.MIRROR, level);
		setup(owner, null, inFront(owner), owner.getYRot());
	}

	private static Vec3 inFront(LivingEntity owner) {
		return owner.position().add(0, flopfleee.projectmagus.magic.Titan.height(owner) * 0.68, 0).add(owner.getLookAngle().scale(1.05));
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || !owner.isAlive()) {
			discard();
			return;
		}
		setPos(inFront(owner));
		setRot(owner.getYRot(), owner.getXRot());
		CasterState state = SpellEngine.state(owner);
		boolean active = state.casting == Spell.MIRROR_WARD && state.castTick <= Spell.MIRROR_WARD.active;
		if (state.landed && state.casting == Spell.MIRROR_WARD) {
			setStage(PARRIED);
		}
		if (stage() == UP && !active || stage() == PARRIED && this.stageTick > 10) {
			discard();
			return;
		}
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(1.2))) {
			if (projectile.getOwner() != owner && Wards.isParrying(owner, projectile.position().subtract(projectile.getDeltaMovement()))) {
				projectile.setDeltaMovement(owner.getLookAngle().scale(Math.max(1.5, projectile.getDeltaMovement().length())));
				projectile.setOwner(owner);
				projectile.needsSync = true;
				Wards.parried(owner, projectile.position());
			}
		}
	}
}
