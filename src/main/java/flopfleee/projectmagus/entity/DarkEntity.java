package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Shades;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a dark spell leaves in the world: the cord to a torn-out soul, red strings, a black circle, a mouth, a ring of candles. */
public class DarkEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELL = SynchedEntityData.defineId(DarkEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(DarkEntity.class, EntityDataSerializers.INT);

	public static final int LIVE = 0;
	public static final int ENDING = 1;
	public static final double MASS = 5;
	public static final int MASS_LIFE = 560;
	/** How long the strings pull before the spell goes off in their hands. */
	public static final int STRINGS = 14;

	private Mannequin soul;
	private float owed;
	private Spell borrowed;

	public DarkEntity(EntityType<? extends DarkEntity> type, Level level) {
		super(type, level);
	}

	public DarkEntity(ServerLevel level, Spell spell, LivingEntity owner, LivingEntity target, Vec3 at, int life) {
		this(MagusEntities.DARK, level);
		setup(owner, target, at, owner.getYRot());
		this.entityData.set(SPELL, spell.ordinal());
		this.entityData.set(LIFE, life);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPELL, 0);
		data.define(LIFE, 1);
	}

	public Spell spell() {
		return Spell.byIndex(this.entityData.get(SPELL));
	}

	public int life() {
		return this.entityData.get(LIFE);
	}

	public boolean isLive() {
		return isAlive() && stage() == LIVE;
	}

	public boolean around(Vec3 point) {
		return point.subtract(position()).horizontalDistance() < MASS && Math.abs(point.y - getY()) < 3;
	}

	public void hold(Mannequin soul) {
		this.soul = soul;
	}

	public void owe(float damage, Spell borrowed) {
		this.owed = damage;
		this.borrowed = borrowed;
		setPower(borrowed == null ? -1 : borrowed.ordinal());
	}

	@Override
	public void purge() {
		finish();
	}

	private void finish() {
		if (this.soul != null) {
			Shades.vanish(this.soul);
			this.soul = null;
		}
		setStage(ENDING);
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == ENDING) {
			if (this.stageTick > 12) {
				discard();
			}
			return;
		}
		if (owner == null || !owner.isAlive() || owner.level() != level || this.tickCount > life()) {
			finish();
			return;
		}
		LivingEntity target = getTarget();
		switch (spell()) {
			case FLAY -> {
				if (target == null || !target.isAlive() || this.soul == null || this.soul.isRemoved()) {
					finish();
				} else if (this.tickCount > 14 && target.position().subtract(position()).horizontalDistance() < 1.2 && Math.abs(target.getY() - getY()) < 2) {
					MagusSounds.play(level, position(), MagusSounds.HELL_WHISPER, 1, 1.5F);
					finish(); // they got back to it
				}
			}
			case BLOOD_PUPPET -> {
				if (target == null || !target.isAlive()) {
					finish();
					return;
				}
				setPos(target.position());
				if (this.tickCount == STRINGS) {
					Vec3 up = new Vec3(0, 0.45, 0);
					if (SpellEngine.strike(owner, target, this, "blood_puppet", this.owed, up)) {
						if (this.borrowed != null && MagusSounds.of(this.borrowed, true) != null) {
							MagusSounds.play(level, position(), MagusSounds.of(this.borrowed, true), 1.4F, 0.8F);
						}
						MagusSounds.play(level, position(), MagusSounds.of(Spell.BLOOD_PUPPET, true), 1.6F, 1);
						SpellEngine.stagger(target, 16);
					}
					finish();
				}
			}
			case BLACK_MASS -> {
				if (this.tickCount % 20 == 0 && this.tickCount > 20) {
					for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(MASS, 3, MASS), e -> SpellEngine.canHarm(owner, e) && around(e.position()) && !Shades.isOne(e))) {
						SpellEngine.strike(owner, foe, this, "black_mass", 0.7F, Vec3.ZERO);
					}
				}
			}
			case DEVOUR -> {
				setPos(owner.position());
				setYRot(owner.getYRot());
				if (SpellEngine.state(owner).casting != Spell.DEVOUR) {
					finish();
				}
			}
			case LAST_RITES -> {
				if (target != null) {
					setPos(target.position());
				}
			}
			default -> finish();
		}
	}
}
