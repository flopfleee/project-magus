package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The flock a mage has broken up into. It only follows them; drawing the birds and hiding the mage is up to the client. */
public class RavenEntity extends MagicEntity {
	public static final int FLOCKING = 0;
	public static final int SCATTERING = 1;

	private final Set<Integer> pecked = new HashSet<>();

	public RavenEntity(EntityType<? extends RavenEntity> type, Level level) {
		super(type, level);
		this.trailLength = 6;
	}

	public RavenEntity(ServerLevel level, LivingEntity owner) {
		this(MagusEntities.RAVENS, level);
		setup(owner, null, owner.position().add(0, 1, 0), owner.getYRot());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || stage() == SCATTERING && this.stageTick > 10) {
			discard();
			return;
		}
		if (stage() == SCATTERING) {
			return;
		}
		CasterState state = SpellEngine.state(owner);
		setPos(owner.position().add(0, 1, 0));
		setRot(owner.getYRot(), owner.getXRot());
		if (state.casting != Spell.RAVEN_FORM || state.inRecovery() || !owner.isAlive()) {
			setStage(SCATTERING);
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(0.9), e -> SpellEngine.canHarm(owner, e) && this.pecked.add(e.getId()))) {
			if (SpellEngine.strike(owner, victim, this, "raven_form", 3, new Vec3(0, 0.2, 0))) {
				SpellEngine.stagger(victim, 10);
			}
		}
	}
}
