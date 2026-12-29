package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A dome where time crawls for everyone but its maker: enemies, their spells and their arrows alike. */
public class StasisEntity extends MagicEntity {
	public static final int OPENING = 0;
	public static final int HOLDING = 1;
	public static final int CLOSING = 2;
	public static final double RADIUS = 4.2;
	private static final int LIFETIME = 90;

	public StasisEntity(EntityType<? extends StasisEntity> type, Level level) {
		super(type, level);
	}

	public StasisEntity(ServerLevel level, LivingEntity owner, Vec3 pos) {
		this(MagusEntities.STASIS, level);
		setup(owner, null, pos, 0);
	}

	private boolean contains(Vec3 point) {
		return stage() == HOLDING && point.distanceTo(position()) < RADIUS * size();
	}

	/** Whether an enemy's dome has hold of this spell. */
	static boolean slows(ServerLevel level, MagicEntity magic) {
		for (StasisEntity dome : level.getEntitiesOfClass(StasisEntity.class, new AABB(magic.position(), magic.position()).inflate(RADIUS * 1.4 + 1))) {
			if (dome.getOwner() != magic.getOwner() && dome.contains(magic.position())) {
				return true;
			}
		}
		return false;
	}

	@Override
	public float size() {
		return Spell.size(spellLevel());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == OPENING) {
			if (this.stageTick > 8) { // enough warning to step out
				setStage(HOLDING);
			}
			return;
		}
		if (stage() == CLOSING) {
			if (this.stageTick > 8) {
				discard();
			}
			return;
		}
		if (this.stageTick > LIFETIME) {
			setStage(CLOSING);
			return;
		}
		AABB area = new AABB(position(), position()).inflate(RADIUS * size());
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, e -> SpellEngine.canHarm(owner, e))) {
			if (contains(victim.getBoundingBox().getCenter())) {
				SpellEngine.slowTime(victim);
				Vec3 motion = victim.getDeltaMovement();
				if (this.tickCount % 2 == 0 && !victim.onGround() && motion.length() > 0.25) {
					SpellEngine.impulse(victim, motion.scale(0.6));
				}
			}
		}
		for (PrimedTnt tnt : level.getEntitiesOfClass(PrimedTnt.class, area)) {
			if (contains(tnt.position()) && this.tickCount % 3 != 0) {
				tnt.setFuse(tnt.getFuse() + 1); // fuses burn slowly too
			}
		}
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, area)) {
			if (projectile.getOwner() != owner && contains(projectile.position()) && projectile.getDeltaMovement().length() > 0.12) {
				projectile.setDeltaMovement(projectile.getDeltaMovement().scale(0.6));
				projectile.needsSync = true;
			}
		}
	}

	@Override
	public void purge() {
		setStage(CLOSING);
	}
}
