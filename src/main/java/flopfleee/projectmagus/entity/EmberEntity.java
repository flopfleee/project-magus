package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the Cinderkin throw. Slow enough to walk round, and it goes back the way that it came if it is turned. */
public class EmberEntity extends MagicEntity {
	private static final double SPEED = 0.72, RANGE = 30;
	private Vec3 direction = Vec3.ZERO;
	private double travelled;
	private float damage = 5;

	public EmberEntity(EntityType<? extends EmberEntity> type, Level level) {
		super(type, level);
		trailLength = 7;
	}

	public EmberEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction, float damage) {
		this(MagusEntities.EMBER, level);
		setup(owner, null, pos, owner.getYRot());
		this.direction = direction.normalize();
		this.damage = damage;
	}

	@Override
	protected boolean slowable() {
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || travelled > RANGE) {
			discard();
			return;
		}
		Vec3 from = position(), to = from.add(direction.scale(SPEED));
		travelled += SPEED;
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 4);
			burst(level, to);
			return;
		}
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(end.subtract(from)).inflate(0.2), e -> SpellEngine.canHarm(owner, e) && !(owner instanceof Monster && (e instanceof Monster || e instanceof KilnBeast)))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, victim.getEyePosition());
				setOwner(victim);
				direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				damage += 4;
				travelled = 0;
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "cinder_bolt", damage, direction.multiply(1, 0, 1).scale(0.25).add(0, 0.12, 0))) {
				victim.igniteForSeconds(2);
			}
			burst(level, victim.getBoundingBox().getCenter());
			return;
		}
		if (block.getType() != HitResult.Type.MISS) {
			burst(level, end);
			return;
		}
		setPos(to);
	}

	private void burst(ServerLevel level, Vec3 at) {
		MagusNetworking.effect(level, FxKind.KILN, null, at, direction, CinderMage.FX_BURST);
		MagusSounds.play(level, at, MagusSounds.CINDER_BURST, 1, 1);
		discard();
	}
}
