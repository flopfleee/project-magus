package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashSet;
import java.util.Set;
import flopfleee.projectmagus.magic.Spell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A giant fist of solid light. Carries whoever it hits along with it, ideally into something hard. */
public class FistEntity extends MagicEntity implements flopfleee.projectmagus.magic.Heavy {
	public static final int FLYING = 0;
	public static final int SPENT = 1;
	private static final double RANGE = 20;

	private Vec3 direction = Vec3.ZERO;
	private double speed = 1.0;
	private double travelled;
	private final Set<Integer> struck = new HashSet<>();

	public FistEntity(EntityType<? extends FistEntity> type, Level level) {
		super(type, level);
	}

	public FistEntity(ServerLevel level, LivingEntity owner, Vec3 centre, Vec3 direction, boolean empowered) {
		this(MagusEntities.FIST, level);
		setup(owner, null, centre.subtract(0, 0.9, 0), owner.getYRot());
		this.direction = direction;
		this.empowered = empowered;
		point();
	}

	private void point() {
		setYRot((float) (Mth.atan2(this.direction.z, this.direction.x) * Mth.RAD_TO_DEG) - 90);
		setXRot((float) -(Mth.atan2(this.direction.y, this.direction.horizontalDistance()) * Mth.RAD_TO_DEG));
	}

	@Override
	public flopfleee.projectmagus.magic.Spell heavySpell() {
		return flopfleee.projectmagus.magic.Spell.EMERALD_FIST;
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
	public void purge() {
		setStage(SPENT);
	}

	@Override
	public float size() {
		return Spell.size(spellLevel());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == SPENT || owner == null) {
			if (this.stageTick > 8) {
				discard();
			}
			return;
		}
		Vec3 centre = getBoundingBox().getCenter();
		Vec3 step = this.direction.scale(this.speed);
		if (flopfleee.projectmagus.magic.Clash.met(this, centre, this.direction.scale(this.speed))) {
			return;
		}
		this.travelled += this.speed;
		SkullWallEntity wall = Wards.wallBetween(level, centre, centre.add(step).add(this.direction.scale(0.7)), owner);
		if (wall != null) {
			wall.absorb(centre.add(step), 8);
			setStage(SPENT);
			return;
		}
		Rubble.smash(owner, centre.add(step), 1.7, 2.1F); // walls are only a suggestion
		if (this.travelled > RANGE || level.clip(new ClipContext(centre, centre.add(step).add(this.direction.scale(0.6)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
			setStage(SPENT);
			MagusNetworking.effect(level, FxKind.FIST_HIT, null, centre.add(this.direction), this.direction, 0.8F);
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.9 * (size() - 1)).expandTowards(step), e -> SpellEngine.canHarm(owner, e))) {
			if (this.struck.contains(victim.getId())) {
				carry(owner, victim);
				continue;
			}
			if (Wards.isParrying(victim, centre)) {
				Wards.parried(victim, centre);
				setOwner(victim);
				this.direction = owner.getBoundingBox().getCenter().subtract(centre).normalize();
				this.speed = Math.min(1.6, this.speed * 1.2);
				this.travelled = 0;
				this.struck.clear();
				point();
				return;
			}
			this.struck.add(victim.getId());
			if (SpellEngine.strike(owner, victim, this, "emerald_fist", this.empowered ? 8 : 6, Vec3.ZERO)) {
				SpellEngine.stagger(victim, 16);
				MagusNetworking.animate(victim, "juggled");
				carry(owner, victim);
			}
			MagusSounds.play(level, centre, MagusSounds.KICK_IMPACT, 1.5F, 0.8F);
			MagusNetworking.effect(level, FxKind.FIST_HIT, victim, victim.getBoundingBox().getCenter(), this.direction, 1);
		}
		setPos(position().add(step));
	}

	private void carry(LivingEntity owner, LivingEntity victim) {
		CasterState state = SpellEngine.state(victim);
		if (state.slamCooldown > 0) {
			return; // already met the wall
		}
		SpellEngine.launch(owner, victim, this.direction.scale(this.speed * 1.12).add(0, 0.1, 0));
	}
}
