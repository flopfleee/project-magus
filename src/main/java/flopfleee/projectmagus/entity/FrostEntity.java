package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A line of ice fangs tearing along the floor. Slips under an Aegis, but anyone in the air is safe. */
public class FrostEntity extends MagicEntity {
	public static final int ADVANCING = 0;
	public static final int MELTING = 1;
	private static final int STEPS = 13;
	private static final double STEP = 1.15;

	private Vec3 direction = Vec3.ZERO;
	private final Set<Integer> alreadyHit = new HashSet<>();

	public FrostEntity(EntityType<? extends FrostEntity> type, Level level) {
		super(type, level);
		this.trailLength = STEPS + 1;
	}

	public FrostEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction) {
		this(MagusEntities.FROST, level);
		setup(owner, null, pos, owner.getYRot());
		this.direction = direction;
	}

	@Override
	protected boolean slowable() {
		return stage() == ADVANCING;
	}

	@Override
	public void purge() {
		setStage(MELTING);
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == MELTING) {
			if (this.stageTick > 26) {
				discard();
			}
			return;
		}
		if (owner == null || this.stageTick > STEPS) {
			setStage(MELTING);
			return;
		}
		Vec3 from = position();
		Vec3 to = SpellActions.ground(level, from.add(this.direction.scale(STEP)), 2.5);
		SkullWallEntity wall = Wards.wallBetween(level, from.add(0, 0.5, 0), to.add(0, 0.5, 0), owner);
		if (wall != null) {
			wall.absorb(to.add(0, 0.6, 0), 4);
			setStage(MELTING);
			return;
		}
		if (to.y - from.y > 1.3) {
			setStage(MELTING); // ran into a cliff
			return;
		}
		setPos(to);
		AABB area = new AABB(to, to).inflate(1.0, 0, 1.0).expandTowards(0, 0.75, 0).expandTowards(0, -0.4, 0);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, e -> SpellEngine.canHarm(owner, e))) {
			if (victim.getY() - to.y > 0.7 || !this.alreadyHit.add(victim.getId())) {
				continue;
			}
			if (Wards.isParrying(victim, from.add(0, 1, 0))) {
				Wards.parried(victim, to.add(0, 0.8, 0));
				setStage(MELTING);
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "frost_fangs", 7, new Vec3(0, 0.48, 0))) {
				victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1), owner);
			}
			MagusSounds.play(level, to, MagusSounds.FROST_SHATTER, 1.3F, 1);
			MagusNetworking.effect(level, FxKind.FROST_HIT, victim, victim.getBoundingBox().getCenter(), this.direction, 1);
		}
	}
}
