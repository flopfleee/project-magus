package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What a spell of light leaves in the world. */
public class HolyEntity extends MagicEntity {
	public enum Kind {
		/** A lance, held out in front of whoever is charging. */
		LANCE,
		/** A hand of light, going out to somebody and coming back with them. */
		HAND,
		/** A standard, planted. Whoever put it there can't be moved off their feet near it. */
		BANNER,
		/** A ring going outwards, and everything that was in the air turning to feathers. */
		HUSH,
		/** A white bird. */
		BIRD,
		/** A sword with fire along it, going all the way round. */
		SWORD,
		/** Somebody on their knees, and how long they have to be left there. */
		MERCY;

		static final Kind[] ALL = values();
	}

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(HolyEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(HolyEntity.class, EntityDataSerializers.INT);

	public static final int LIVE = 0;
	public static final int ENDING = 1;
	public static final double SHELTER = 4.5;
	public static final double HUSHED = 9;
	public static final int BANNER_LIFE = 140;
	private static final double SPEED = 0.62;

	private Vec3 way = Vec3.ZERO;
	private final Set<LivingEntity> hit = new HashSet<>();

	public HolyEntity(EntityType<? extends HolyEntity> type, Level level) {
		super(type, level);
	}

	public HolyEntity(ServerLevel level, Kind kind, LivingEntity owner, LivingEntity target, Vec3 at, int life) {
		this(MagusEntities.HOLY, level);
		setup(owner, target, at, owner.getYRot());
		this.entityData.set(KIND, kind.ordinal());
		this.entityData.set(LIFE, life);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(KIND, 0);
		data.define(LIFE, 1);
	}

	public Kind kind() {
		return Kind.ALL[this.entityData.get(KIND)];
	}

	public int life() {
		return this.entityData.get(LIFE);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (KIND.equals(accessor)) {
			this.trailLength = kind() == Kind.BIRD ? 10 : 0;
		}
	}

	public HolyEntity thrown(Vec3 way) {
		this.way = way;
		return this;
	}

	@Override
	protected boolean slowable() {
		return kind() == Kind.BIRD;
	}

	@Override
	public void purge() {
		if (kind() == Kind.BIRD) {
			setStage(ENDING);
		} // light doesn't put out light
	}

	/** Whether they are standing by their own banner. */
	public static boolean sheltered(LivingEntity mage) {
		return mage.level() instanceof ServerLevel level && !level.getEntitiesOfClass(HolyEntity.class, mage.getBoundingBox().inflate(SHELTER + 1),
				e -> e.kind() == Kind.BANNER && e.stage() == LIVE && e.getOwner() == mage && e.position().distanceTo(mage.position()) < SHELTER).isEmpty();
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (stage() == ENDING) {
			if (this.stageTick > 10) {
				discard();
			}
			return;
		}
		LivingEntity owner = getOwner();
		LivingEntity target = getTarget();
		if (owner == null || !owner.isAlive() || owner.level() != level || this.tickCount > life()) {
			setStage(ENDING);
			return;
		}
		switch (kind()) {
			case LANCE, SWORD -> setPos(owner.position());
			case HAND, MERCY -> {
				if (target == null || !target.isAlive() || target.level() != level) {
					setStage(ENDING);
				} else {
					setPos(target.position());
				}
			}
			case HUSH -> hush(level, owner);
			case BIRD -> fly(level, owner, target);
			case BANNER -> {
			}
		}
	}

	private void hush(ServerLevel level, LivingEntity owner) {
		double reach = HUSHED * Math.min(1, this.tickCount / 10.0);
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, new AABB(position(), position()).inflate(reach), e -> e.isLoose() && e.getOwner() != owner)) {
			if (magic.position().distanceTo(position()) > reach || magic.getOwner() != null && !SpellEngine.canHarm(magic.getOwner(), owner)) {
				continue;
			}
			Vec3 at = magic.getBoundingBox().getCenter();
			magic.discard();
			owner.heal(0.5F);
			MagusNetworking.effect(level, FxKind.HOLY, owner, at, Vec3.ZERO, 5);
		}
		for (net.minecraft.world.entity.projectile.Projectile shot : level.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, new AABB(position(), position()).inflate(reach), e -> e.getOwner() != owner)) {
			MagusNetworking.effect(level, FxKind.HOLY, owner, shot.position(), Vec3.ZERO, 5);
			shot.discard();
		}
	}

	private void fly(ServerLevel level, LivingEntity owner, LivingEntity target) {
		if (target != null && target.isAlive()) {
			Vec3 to = target.getBoundingBox().getCenter().subtract(position());
			double turn = Math.min(0.3, 0.05 + this.tickCount * 0.012);
			this.way = this.way.normalize().lerp(to.normalize(), turn).normalize().scale(SPEED);
		}
		Vec3 from = position();
		Vec3 next = from.add(this.way);
		if (level.clip(new ClipContext(from, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
			setStage(ENDING);
			return;
		}
		SkullWallEntity wall = Wards.wallBetween(level, from, next, owner);
		if (wall != null) {
			wall.absorb(next, 1);
			setStage(ENDING);
			return;
		}
		setPos(next);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, next).inflate(0.35), e -> SpellEngine.canHarm(owner, e))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, next);
				setOwner(victim);
				setTarget(owner);
				this.way = this.way.scale(-1);
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "open_hands", 1.4F, this.way.scale(0.15))) {
				SpellEngine.stagger(victim, 6);
				MagusSounds.play(level, next, MagusSounds.of(Spell.OPEN_HANDS, true), 0.8F, 0.9F + this.random.nextFloat() * 0.3F);
			}
			setStage(ENDING);
			return;
		}
	}
}
