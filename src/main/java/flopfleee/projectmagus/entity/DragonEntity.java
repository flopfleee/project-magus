package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The head of an old wyrm, looming over its caster's shoulder. The fire is handled by the spell; this is the mouth. */
public class DragonEntity extends MagicEntity {
	public static final int RISING = 0;
	public static final int BREATHING = 1;
	public static final int SINKING = 2;

	public DragonEntity(EntityType<? extends DragonEntity> type, Level level) {
		super(type, level);
	}

	public DragonEntity(ServerLevel level, LivingEntity owner) {
		this(MagusEntities.DRAGON, level);
		setup(owner, null, above(owner), owner.getYRot());
	}

	private static Vec3 above(LivingEntity owner) {
		return owner.position().add(0, flopfleee.projectmagus.magic.Titan.height(owner) + 0.55, 0).add(Vec3.directionFromRotation(0, owner.getYRot()).scale(-0.2));
	}

	@Override
	public float size() {
		return Spell.size(spellLevel());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || !owner.isAlive() || stage() == SINKING && this.stageTick > 8) {
			discard();
			return;
		}
		setPos(above(owner));
		// It sits above the caster's head, so tip it down to breathe where they are actually looking.
		Vec3 aim = owner.getEyePosition().add(owner.getLookAngle().scale(7)).subtract(position());
		setRot(owner.getYRot(), (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
		CasterState state = SpellEngine.state(owner);
		if (state.casting != Spell.WYRMFIRE || state.inRecovery()) {
			setStage(SINKING);
		} else if (state.castTick >= Spell.WYRMFIRE.windup) {
			setStage(BREATHING);
		}
	}
}
