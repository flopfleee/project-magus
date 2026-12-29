package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.magic.Spell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The ground glows and cracks, then a stone fist punches up through it. The start of most air combos. */
public class PillarEntity extends MagicEntity {
	public static final int WARNING = 0;
	public static final int RISEN = 1;
	public static final double RADIUS = 1.35;
	private static final int FOLLOW_TICKS = 5;

	private int eruptTick;

	public PillarEntity(EntityType<? extends PillarEntity> type, Level level) {
		super(type, level);
	}

	public PillarEntity(ServerLevel level, LivingEntity owner, LivingEntity target, Vec3 pos, int eruptTick, boolean empowered) {
		this(MagusEntities.PILLAR, level);
		setup(owner, target, pos, owner.getYRot());
		this.eruptTick = eruptTick;
		this.empowered = empowered;
	}

	@Override
	public float size() {
		return Spell.size(spellLevel());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (stage() == RISEN) {
			if (this.stageTick > 20) {
				discard();
			}
			return;
		}
		LivingEntity owner = getOwner();
		if (this.tickCount <= FOLLOW_TICKS && getTarget() != null) {
			setPos(SpellActions.ground(level, getTarget().position(), 8));
		}
		if (this.tickCount < this.eruptTick) {
			return;
		}
		setStage(RISEN);
		Rubble.crater(owner, position(), 2.1, 0.55);
		MagusSounds.play(level, position(), MagusSounds.TITAN_ERUPT, 1.7F, 1);
		MagusNetworking.effect(level, FxKind.PILLAR, null, position(), Vec3.ZERO, 1);
		AABB area = new AABB(position(), position()).inflate(RADIUS * size(), 0, RADIUS * size()).expandTowards(0, 1.1, 0).expandTowards(0, -0.5, 0);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, area, e -> SpellEngine.canHarm(owner, e))) {
			if (SpellEngine.strike(owner, victim, this, "titans_rise", this.empowered ? 6.5F : 5, new Vec3(0, 1.12, 0))) {
				SpellEngine.stagger(victim, 20);
				MagusNetworking.animate(victim, "juggled");
			}
		}
	}
}
