package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.magic.Spell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A slow, hungry little star. It drags people in, then collapses. Hit it first and it goes off early. */
public class VoidStarEntity extends MagicEntity {
	public static final int DRIFTING = 0;
	public static final int COLLAPSING = 1;
	public static final double PULL_RADIUS = 6.5;
	private static final double BLAST_RADIUS = 3.2;
	private static final int LIFETIME = 85;

	private Vec3 direction = Vec3.ZERO;

	public VoidStarEntity(EntityType<? extends VoidStarEntity> type, Level level) {
		super(type, level);
	}

	public VoidStarEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction) {
		this(MagusEntities.VOID_STAR, level);
		setup(owner, null, pos, 0);
		this.direction = direction;
	}

	public void collapse() {
		if (stage() == DRIFTING) {
			setStage(COLLAPSING);
			MagusSounds.play((ServerLevel) level(), position(), MagusSounds.VOID_COLLAPSE, 1.6F, 1);
		}
	}

	/** Gale Burst and Mirror Ward both turn the star against whoever made it. */
	public void deflect(LivingEntity newOwner, Vec3 newDirection) {
		setOwner(newOwner);
		this.direction = newDirection.normalize();
	}

	@Override
	protected boolean slowable() {
		return stage() == DRIFTING;
	}

	@Override
	public float size() {
		return Spell.size(spellLevel());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == COLLAPSING) {
			if (this.stageTick == 9) {
				blast(level, owner);
			}
			if (this.stageTick > 14) {
				discard();
			}
			return;
		}
		Vec3 from = position();
		Vec3 to = from.add(this.direction.scale(0.27));
		SkullWallEntity wall = Wards.wallBetween(level, from, to.add(this.direction.scale(0.4)), owner);
		if (wall != null) {
			wall.absorb(to, 6);
			collapse();
			return;
		}
		if (this.stageTick > LIFETIME || level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
			collapse();
			return;
		}
		setPos(to);
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(0.6))) {
			if (projectile.getOwner() != owner) {
				projectile.discard();
				collapse();
				return;
			}
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(PULL_RADIUS * size()), e -> SpellEngine.canHarm(owner, e))) {
			Vec3 centre = victim.getBoundingBox().getCenter();
			Vec3 pull = position().subtract(centre);
			double distance = pull.length();
			if (distance > PULL_RADIUS * size() || SpellEngine.state(victim).invulnerable > 0) {
				continue;
			}
			if (distance < 1.7) {
				if (Wards.isParrying(victim, position())) {
					Wards.parried(victim, position());
					deflect(victim, victim.getLookAngle());
					return;
				}
				collapse();
				return;
			}
			// Every other tick keeps the packet count down; strong enough to feel, weak enough to sprint out of.
			if (this.tickCount % 2 == 0) {
				double strength = 0.11 * (1 - distance / (PULL_RADIUS * size())) + 0.035;
				SpellEngine.impulse(victim, victim.getDeltaMovement().add(pull.scale(strength / distance).multiply(1, 0.5, 1)));
			}
		}
	}

	private void blast(ServerLevel level, LivingEntity owner) {
		MagusNetworking.effect(level, FxKind.VOID_COLLAPSE, null, position(), Vec3.ZERO, size());
		Rubble.crater(owner, position(), 3.7, 0.35);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BLAST_RADIUS * size()), e -> SpellEngine.canHarm(owner, e))) {
			Vec3 away = victim.getBoundingBox().getCenter().subtract(position());
			if (away.length() < BLAST_RADIUS * size() + 0.5 && Wards.wallBetween(level, position(), victim.getBoundingBox().getCenter(), owner) == null) {
				SpellEngine.strike(owner, victim, this, "void_star", 8, away.normalize().scale(0.7).add(0, 0.35, 0));
			}
		}
	}
}
