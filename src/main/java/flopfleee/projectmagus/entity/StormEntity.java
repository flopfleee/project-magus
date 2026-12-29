package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.magic.Spell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The circle a bolt is about to hit. Follows its target, then locks: from that moment you can walk out of it. */
public class StormEntity extends MagicEntity {
	public static final int TRACKING = 0;
	public static final int LOCKED = 1;
	public static final int STRUCK = 2;
	public static final int ABSORBED = 3;
	public static final int FIZZLED = 4;
	public static final double RADIUS = 2.7;

	private int lockTick;
	private int strikeTick;

	public StormEntity(EntityType<? extends StormEntity> type, Level level) {
		super(type, level);
	}

	public StormEntity(ServerLevel level, LivingEntity owner, LivingEntity target, Vec3 pos, int lockTick, int strikeTick, boolean empowered) {
		this(MagusEntities.STORM, level);
		setup(owner, target, pos, 0);
		this.lockTick = lockTick;
		this.strikeTick = strikeTick;
		this.empowered = empowered;
	}

	@Override
	public void purge() {
		// The bolt is already on its way. Light alone won't stop the sky.
	}

	public void fizzle() {
		if (stage() < STRUCK) {
			setStage(FIZZLED);
		}
	}

	@Override
	public float size() {
		return Spell.size(spellLevel());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity target = getTarget();
		switch (stage()) {
			case TRACKING -> {
				if (target != null && target.isAlive()) {
					Vec3 to = SpellActions.ground(level, target.position(), 8).subtract(position());
					double step = Math.min(to.length(), 0.34);
					if (step > 0.01) {
						setPos(position().add(to.normalize().scale(step)));
					}
				}
				if (this.tickCount >= this.lockTick) {
					setStage(LOCKED);
				}
			}
			case LOCKED -> {
				if (this.tickCount >= this.strikeTick) {
					strike(level);
				}
			}
			default -> {
				if (this.stageTick > 22) {
					discard();
				}
			}
		}
	}

	/** The bolt jumps on to others standing near by. Never to the one it was meant for: if they got out of the circle, they earned it. */
	private void fork(ServerLevel level, LivingEntity owner) {
		int jumps = 4;
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(6, 3, 6), e -> SpellEngine.canHarm(owner, e))) {
			if (jumps > 0 && victim != getTarget() && victim.position().subtract(position()).horizontalDistance() > RADIUS * size() + 0.2 && !Wards.isParrying(victim, position().add(0, 1, 0))
					&& Wards.wallBetween(level, position().add(0, 1, 0), victim.getBoundingBox().getCenter(), owner) == null && SpellEngine.strike(owner, victim, this, "skybreaker", 3.5F, new Vec3(0, 0.3, 0))) {
				MagusNetworking.effect(level, FxKind.FORK, victim, position().add(0, 0.6, 0), victim.getBoundingBox().getCenter().subtract(position().add(0, 0.6, 0)), 1);
				jumps--;
			}
		}
	}

	private void strike(ServerLevel level) {
		LivingEntity owner = getOwner();
		AegisEntity aegis = Wards.aegisAbove(level, position().add(0, 1, 0));
		if (aegis != null && aegis.getOwner() != owner) {
			// Stop the bolt at the shield, not the floor.
			setPower((float) (aegis.getY() - getY()) / size());
			setStage(ABSORBED);
			aegis.absorbBlast();
			MagusSounds.play(level, aegis.position(), MagusSounds.STORM_STRIKE, 3.0F, 1);
			MagusSounds.play(level, aegis.position(), MagusSounds.AEGIS_ABSORB, 1.8F, 1);
			MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, aegis.getOwner(), aegis.position(), Vec3.ZERO, 1);
			return;
		}
		setStage(STRUCK);
		MagusSounds.play(level, position(), MagusSounds.STORM_STRIKE, 3.0F, 1);
		MagusNetworking.effect(level, FxKind.STORM_IMPACT, null, position(), Vec3.ZERO, 1);
		AABB area = new AABB(position(), position()).inflate(RADIUS * size(), 0, RADIUS * size()).expandTowards(0, 6, 0).expandTowards(0, -1, 0);
		Rubble.crater(owner, position(), 3.6, 0.65);
		Rubble.scorch(owner, position(), 4.2, 9);
		fork(level, owner);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, e -> SpellEngine.canHarm(owner, e))) {
			Vec3 offset = victim.position().subtract(position());
			if (offset.horizontalDistance() <= RADIUS * size() + 0.2) {
				Vec3 out = offset.horizontalDistance() < 0.1 ? Vec3.ZERO : new Vec3(offset.x, 0, offset.z).normalize().scale(0.5);
				if (SpellEngine.strike(owner, victim, this, "skybreaker", this.empowered ? 14 : 11, out.add(0, 0.45, 0))) {
					SpellEngine.stagger(victim, 14);
				}
			}
		}
	}
}
