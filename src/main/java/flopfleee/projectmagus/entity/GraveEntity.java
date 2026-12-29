package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The soil stirs, then a ring of dead hands comes up and holds on to anyone standing there. They can still fight, but not walk. */
public class GraveEntity extends MagicEntity {
	public static final int STIRRING = 0;
	public static final int GRASPING = 1;
	public static final int SINKING = 2;
	public static final double RADIUS = 2.2;
	private static final int WARNING_TICKS = 12;
	private static final int FOLLOW_TICKS = 4;

	private final Set<Integer> held = new HashSet<>();

	public GraveEntity(EntityType<? extends GraveEntity> type, Level level) {
		super(type, level);
	}

	public GraveEntity(ServerLevel level, LivingEntity owner, LivingEntity target, Vec3 pos) {
		this(MagusEntities.GRAVE, level);
		setup(owner, target, pos, owner.getYRot());
	}

	@Override
	public float size() {
		return Spell.size(spellLevel());
	}

	@Override
	public void purge() {
		setStage(SINKING);
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		switch (stage()) {
			case STIRRING -> {
				if (this.tickCount <= FOLLOW_TICKS && getTarget() != null) {
					setPos(SpellActions.ground(level, getTarget().position(), 8));
				}
				if (this.stageTick >= WARNING_TICKS) {
					setStage(GRASPING);
					MagusSounds.play(level, position(), MagusSounds.GRAVE_GRAB, 1.6F, 1);
					MagusNetworking.effect(level, FxKind.GRAVE_RISE, null, position(), Vec3.ZERO, size());
				}
			}
			case GRASPING -> {
				if (this.stageTick > 46) {
					setStage(SINKING);
					return;
				}
				grab(level, owner);
			}
			default -> {
				if (this.stageTick > 10) {
					discard();
				}
			}
		}
	}

	private void grab(ServerLevel level, LivingEntity owner) {
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5 * size()), e -> SpellEngine.canHarm(owner, e) && !this.held.contains(e.getId()))) {
			Vec3 offset = victim.position().subtract(position());
			if (offset.horizontalDistance() > RADIUS * size() || offset.y > 0.55 || offset.y < -0.8) {
				continue; // jumping keeps you out of reach
			}
			if (SpellEngine.strike(owner, victim, this, "grave_hands", 3, Vec3.ZERO)) {
				this.held.add(victim.getId());
				SpellEngine.setRooted(victim, 36);
				SpellEngine.impulse(victim, new Vec3(0, Math.min(0, victim.getDeltaMovement().y), 0));
			}
		}
	}
}
