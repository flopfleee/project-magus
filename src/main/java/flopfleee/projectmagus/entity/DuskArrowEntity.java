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

/** An arrow, or a spear, out of the dark. They fly straight, and they always come from somebody who showed you first. The power is how big it is. */
public class DuskArrowEntity extends MagicEntity {
	private Vec3 direction = Vec3.ZERO;
	private double speed = 1.5, travelled;
	private float damage = 6;
	private String type = "dusk_arrow";

	public DuskArrowEntity(EntityType<? extends DuskArrowEntity> type, Level level) {
		super(type, level);
		trailLength = 5;
	}

	public DuskArrowEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction, double speed, float damage, String type, float size) {
		this(MagusEntities.DUSK_ARROW, level);
		setup(owner, null, pos, owner.getYRot());
		this.direction = direction.normalize();
		this.speed = speed;
		this.damage = damage;
		this.type = type;
		setPower(size);
		point();
	}

	private void point() {
		setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
		setXRot((float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance())));
	}

	@Override
	protected boolean slowable() {
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || travelled > 44) {
			discard();
			return;
		}
		Vec3 from = position(), to = from.add(direction.scale(speed));
		travelled += speed;
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 5);
			burst(level, to);
			return;
		}
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(end.subtract(from)).inflate(0.15 + 0.1 * power()), e -> SpellEngine.canHarm(owner, e) && !(owner instanceof Monster && (e instanceof Monster || e instanceof GloamBeast)))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, victim.getEyePosition());
				setOwner(victim);
				direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				damage += 4;
				travelled = 0;
				point();
				return;
			}
			SpellEngine.strike(owner, victim, this, type, damage, direction.multiply(1, 0, 1).scale(0.35).add(0, 0.14, 0));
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
		MagusNetworking.effect(level, FxKind.GLOAM, null, at, direction, 8);
		MagusSounds.play(level, at, MagusSounds.DUSK_ARROW_HIT, 1, 1);
		discard();
	}
}
