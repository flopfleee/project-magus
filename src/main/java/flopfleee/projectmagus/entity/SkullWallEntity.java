package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A shield wall of skulls. It eats whatever comes at the front, but covers neither the back nor the sky. */
public class SkullWallEntity extends MagicEntity {
	public static final int STANDING = 0;
	public static final int CRUMBLING = 1;
	public static final double HALF_WIDTH = 2.9;
	public static final double HEIGHT = 3.3;
	private static final int LIFETIME = 75;

	private int strength = 12;

	public SkullWallEntity(EntityType<? extends SkullWallEntity> type, Level level) {
		super(type, level);
	}

	public SkullWallEntity(ServerLevel level, LivingEntity owner, Vec3 pos, float yaw) {
		this(MagusEntities.SKULL_WALL, level);
		setup(owner, null, pos, yaw);
	}

	/** Which way the skulls look. */
	public Vec3 facing() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	public boolean isSolid() {
		return isAlive() && stage() == STANDING;
	}

	/** Whether a straight path passes through the wall's face. */
	public boolean crosses(Vec3 from, Vec3 to) {
		Vec3 normal = facing();
		double before = from.subtract(position()).dot(normal);
		double after = to.subtract(position()).dot(normal);
		if (before * after > 0 && Math.min(Math.abs(before), Math.abs(after)) > 0.3) {
			return false;
		}
		double t = Math.abs(before - after) < 1.0E-6 ? 0 : before / (before - after);
		Vec3 hit = from.lerp(to, Math.clamp(t, 0, 1)).subtract(position());
		double sideways = hit.dot(normal.cross(new Vec3(0, 1, 0)));
		return Math.abs(sideways) <= HALF_WIDTH + 0.2 && hit.y >= -1.0 && hit.y <= HEIGHT;
	}

	/**
	 * The skulls are hungry: a soul in front of the wall, chasing someone behind it, gets dragged down into the teeth.
	 *
	 * @return the point it is pulled to, or null if it is out of reach
	 */
	public Vec3 lure(Vec3 soul, Vec3 prey) {
		Vec3 normal = facing();
		double ahead = soul.subtract(position()).dot(normal);
		if (ahead < 0.2 || ahead > 5 || prey.subtract(position()).dot(normal) > 0) {
			return null;
		}
		Vec3 along = normal.cross(new Vec3(0, 1, 0));
		double sideways = Math.clamp(soul.subtract(position()).dot(along), -HALF_WIDTH + 0.4, HALF_WIDTH - 0.4);
		return position().add(along.scale(sideways)).add(0, Math.clamp(soul.y - getY(), 0.5, HEIGHT - 0.7), 0).subtract(normal.scale(0.4));
	}

	/** Eats a soul. The defender gets a little mana for it. */
	public void devour(SoulEntity soul, Vec3 at) {
		if (getOwner() != null) {
			CasterState state = SpellEngine.state(getOwner());
			state.mana = Math.min(state.maxMana, state.mana + 2);
		}
		absorb(at, 1);
	}

	/** Takes a hit from any spell that the front of the wall can stop. */
	public void absorb(Vec3 at, int force) {
		ServerLevel level = (ServerLevel) level();
		MagusSounds.play(level, at, MagusSounds.WALL_BITE, 1.1F, 0.8F + this.random.nextFloat() * 0.4F);
		MagusNetworking.effect(level, FxKind.WALL_BITE, this, at, facing(), force);
		this.strength -= force;
		if (this.strength <= 0) {
			shatter();
		}
	}

	@Override
	public void purge() {
		shatter();
	}

	public void shatter() {
		if (stage() == STANDING) {
			ServerLevel level = (ServerLevel) level();
			setStage(CRUMBLING);
			MagusSounds.play(level, position().add(0, 1.5, 0), MagusSounds.WALL_CRUMBLE, 1.4F, 1.1F);
			MagusNetworking.effect(level, FxKind.WALL_SHATTER, this, position(), facing(), 1);
		}
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (stage() == CRUMBLING) {
			if (this.stageTick > 16) {
				discard();
			}
			return;
		}
		if (this.stageTick > LIFETIME) {
			setStage(CRUMBLING);
			MagusSounds.play(level, position().add(0, 1, 0), MagusSounds.WALL_CRUMBLE, 0.9F, 0.9F);
			return;
		}
		// Arrows, tridents and fireballs stop here too, so it works in ordinary fights.
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(3))) {
			Vec3 at = projectile.position();
			if (projectile.getOwner() != getOwner() && crosses(at, at.add(projectile.getDeltaMovement()))) {
				absorb(at, 1);
				projectile.discard();
			}
		}
		LivingEntity owner = getOwner();
		for (LivingEntity walker : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox(), e -> SpellEngine.canHarm(owner, e))) {
			Vec3 offset = walker.position().subtract(position());
			double depth = offset.dot(facing());
			if (depth > -0.3 && depth < 0.75 && Math.abs(offset.dot(facing().cross(new Vec3(0, 1, 0)))) < HALF_WIDTH) {
				SpellEngine.impulse(walker, facing().scale(0.4).add(0, walker.getDeltaMovement().y, 0));
			}
		}
	}
}
