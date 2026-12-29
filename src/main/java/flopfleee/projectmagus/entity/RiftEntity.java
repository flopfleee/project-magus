package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.SpellActions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A tear in space. The one behind the target opens well before the caster comes through it. */
public class RiftEntity extends MagicEntity {
	/** The exit follows the target's back until this tick, then stays put. */
	private static final int LOCK_TICK = 8;
	private int lifetime;

	public RiftEntity(EntityType<? extends RiftEntity> type, Level level) {
		super(type, level);
	}

	public RiftEntity(ServerLevel level, LivingEntity owner, LivingEntity target, Vec3 pos, float yaw, int lifetime) {
		this(MagusEntities.RIFT, level);
		setup(owner, target, pos, yaw);
		this.lifetime = lifetime;
		setPower(lifetime);
	}

	public boolean isExit() {
		return getTarget() != null;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (isExit() && this.tickCount < LOCK_TICK && getOwner() != null && getTarget().isAlive()) {
			setPos(SpellActions.kickExit(getOwner(), getTarget()));
			setYRot(getTarget().getYRot());
		}
		if (this.tickCount > this.lifetime) {
			discard();
		}
	}
}
