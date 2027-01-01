package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Sunlight, thrown. The fastest thing in the book, but it flies dead straight. */
public class SpearEntity extends MagicEntity implements flopfleee.projectmagus.magic.Heavy {
	public static final int FLYING = 0;
	public static final int SPENT = 1;
	private static final double RANGE = 32;

	private Vec3 direction = Vec3.ZERO;
	private double speed = 2.1;
	private double travelled;
	private final Set<Integer> struck = new HashSet<>();

	public SpearEntity(EntityType<? extends SpearEntity> type, Level level) {
		super(type, level);
		this.trailLength = 5;
	}

	public SpearEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction, boolean empowered) {
		this(MagusEntities.SPEAR, level);
		setup(owner, null, pos, owner.getYRot());
		this.direction = direction;
		this.empowered = empowered;
		point();
	}

	private void point() {
		setYRot((float) Math.toDegrees(Math.atan2(this.direction.z, this.direction.x)) - 90);
		setXRot((float) -Math.toDegrees(Math.atan2(this.direction.y, this.direction.horizontalDistance())));
	}

	@Override
	public flopfleee.projectmagus.magic.Spell heavySpell() {
		return flopfleee.projectmagus.magic.Spell.SUNSPEAR;
	}

	@Override
	public Vec3 heading() {
		return stage() == FLYING ? this.direction : null;
	}

	@Override
	protected boolean slowable() {
		return stage() == FLYING;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == SPENT || owner == null) {
			if (this.stageTick > 3) {
				discard();
			}
			return;
		}
		Vec3 from = position();
		Vec3 to = from.add(this.direction.scale(this.speed));
		if (flopfleee.projectmagus.magic.Clash.met(this, from, this.direction.scale(this.speed))) {
			return;
		}
		this.travelled += this.speed;
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 5);
			burst(level, owner, to, null);
			return;
		}
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(end.subtract(from)).inflate(0.25), e -> SpellEngine.canHarm(owner, e) && !this.struck.contains(e.getId()))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, victim.getEyePosition().add(victim.getLookAngle().scale(0.8)));
				setOwner(victim);
				this.direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				this.travelled = 0;
				this.struck.clear();
				point();
				return;
			}
			this.struck.add(victim.getId());
			if (SpellEngine.strike(owner, victim, this, "sunspear", this.empowered ? 8.5F : 7, this.direction.scale(0.6).add(0, 0.2, 0))) {
				SpellEngine.stagger(victim, 10);
			}
			Vec3 at = victim.getBoundingBox().getCenter();
			burst(level, owner, at, victim);
			return;
		}
		if (block.getType() != HitResult.Type.MISS) {
			burst(level, owner, end.subtract(this.direction.scale(0.2)), null);
			return;
		}
		if (this.travelled > RANGE) {
			setStage(SPENT);
			return;
		}
		setPos(to);
	}

	private void burst(ServerLevel level, LivingEntity owner, Vec3 at, LivingEntity already) {
		setPos(at);
		setStage(SPENT);
		MagusSounds.play(level, at, MagusSounds.SPEAR_STRIKE, 1.8F, 1);
		MagusNetworking.effect(level, FxKind.SPEAR_HIT, null, at, this.direction, 1.4F);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.2), e -> e != already && SpellEngine.canHarm(owner, e))) {
			Vec3 away = victim.getBoundingBox().getCenter().subtract(at);
			if (away.length() < 3.6 && !Wards.isParrying(victim, at) && Wards.wallBetween(level, at, victim.getBoundingBox().getCenter(), owner) == null) {
				SpellEngine.strike(owner, victim, this, "sunspear", 4, away.normalize().scale(0.5).add(0, 0.3, 0));
			}
		}
		Rubble.crater(owner, at, 1.9, 0.4);
	}
}
