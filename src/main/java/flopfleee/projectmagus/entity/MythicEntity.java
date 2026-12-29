package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Arcana;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the five Mythic spells put into the world. Each appears as soon as the cast starts, so there is something huge to
 * see coming, and does its work once {@link #begin} is called. Breaking the cast before then makes it fade.
 */
public class MythicEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELL = SynchedEntityData.defineId(MythicEntity.class, EntityDataSerializers.INT);
	/** Wild Hunt: which place in the line this rider has. Death Knell: how many times it has tolled. */
	private static final EntityDataAccessor<Float> PLACE = SynchedEntityData.defineId(MythicEntity.class, EntityDataSerializers.FLOAT);

	public static final int RISING = 0;
	public static final int LIVE = 1;
	public static final int ENDING = 2;

	public static final double SWORD_REACH = 26;
	public static final double SWORD_WIDTH = 1.35;
	public static final int SWORD_FALL = 4;
	/** The sword stops following its owner this long before it comes down. */
	public static final int SWORD_LOCK = 8;
	private static final int SCAR_TICKS = 90;

	public static final int RIDERS = 7;
	public static final double RIDER_GAP = 1.5;
	public static final double RIDER_SPEED = 0.85;
	private static final double HUNT_RANGE = 36;

	public static final double BELL_RADIUS = 16;
	public static final double BELL_SPEED = 0.7;
	public static final double BELL_HEIGHT = 4.2;
	public static final int FIRST_TOLL = 8;
	public static final int TOLL_GAP = 28;

	public static final float COLOSSUS_HEALTH = 30;
	public static final double COLOSSUS_REACH = 10;
	public static final double SLAM_RADIUS = 2.3;
	public static final int SLAM_TELL = 9;
	private static final int SLAM_GAP = 15;
	private static final int COLOSSUS_TICKS = 200;

	public static final double STILL_RADIUS = 14;
	private static final int STILL_TICKS = 50;

	private final Map<Integer, Integer> touched = new HashMap<>();
	private final Set<Integer> exempt = new HashSet<>();
	private final Map<Projectile, Vec3> held = new HashMap<>();
	private Vec3 slamAt;
	private int slamIn = -1;
	private int slamRest;
	private boolean wasSwinging;
	private double travelled;

	public MythicEntity(EntityType<? extends MythicEntity> type, Level level) {
		super(type, level);
		this.trailLength = 6;
	}

	public MythicEntity(ServerLevel level, Spell spell, LivingEntity owner, float place) {
		this(MagusEntities.MYTHIC, level);
		setup(owner, null, owner.position(), owner.getYRot());
		this.entityData.set(SPELL, spell.ordinal());
		this.entityData.set(PLACE, place);
		if (spell == Spell.COLOSSUS) {
			setPower(COLOSSUS_HEALTH);
		}
		follow(level, owner);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPELL, 0);
		data.define(PLACE, 0F);
	}

	public Spell spell() {
		return Spell.byIndex(this.entityData.get(SPELL));
	}

	public float place() {
		return this.entityData.get(PLACE);
	}

	public boolean isLive() {
		return isAlive() && stage() == LIVE;
	}

	/** The cast went off. */
	public void begin() {
		if (stage() == RISING) {
			setStage(LIVE);
		}
	}

	private void finish() {
		setStage(ENDING);
	}

	private Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	private void show(Vec3 at, Vec3 dir) {
		Arcana.show((ServerLevel) level(), spell(), this, at, dir);
	}

	private void sound(ServerLevel level, Vec3 at, float volume, float pitch) {
		MagusSounds.play(level, at, MagusSounds.of(spell(), true), volume, pitch);
	}

	@Override
	protected boolean slowable() {
		return spell() == Spell.WILD_HUNT && stage() == LIVE;
	}

	@Override
	public float size() {
		return 1;
	}

	@Override
	public void purge() {
		switch (spell()) {
			case STANDSTILL -> {
				if (stage() == RISING) {
					finish();
				}
			}
			case COLOSSUS -> absorb(10);
			default -> finish();
		}
	}

	/** Moves with the caster while the spell is still being cast. */
	private void follow(ServerLevel level, LivingEntity owner) {
		Vec3 feet = owner.position();
		if (spell() == Spell.WILD_HUNT) {
			Vec3 way = Vec3.directionFromRotation(0, owner.getYRot());
			Vec3 side = way.cross(new Vec3(0, 1, 0));
			feet = SpellActions.ground(level, feet.add(way.scale(-2.6 - Math.abs(place()) * 0.7)).add(side.scale(place() * RIDER_GAP)), 5);
		}
		setPos(feet);
		setYRot(owner.getYRot());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == ENDING) {
			release();
			if (this.stageTick > 12) {
				discard();
			}
			return;
		}
		if (owner == null || !owner.isAlive() || owner.level() != level) {
			finish();
			return;
		}
		if (stage() == RISING) {
			CasterState state = SpellEngine.state(owner);
			if (state.casting != spell()) {
				finish();
			} else if (spell() != Spell.WORLDSPLITTER || state.castTick < Spell.WORLDSPLITTER.windup - SWORD_LOCK) {
				follow(level, owner);
			}
			return;
		}
		switch (spell()) {
			case WORLDSPLITTER -> sword(level, owner);
			case WILD_HUNT -> rider(level, owner);
			case DEATH_KNELL -> bell(level, owner);
			case COLOSSUS -> colossus(level, owner);
			case STANDSTILL -> still(level, owner);
			default -> finish();
		}
	}

	private List<LivingEntity> foes(ServerLevel level, AABB box) {
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> SpellEngine.canHarm(getOwner(), e));
	}

	// ------------------------------------------------------------------ Worldsplitter

	private void sword(ServerLevel level, LivingEntity owner) {
		if (this.stageTick < SWORD_FALL) {
			return;
		}
		Vec3 way = ahead();
		Vec3 far = position().add(way.scale(SWORD_REACH));
		AABB box = new AABB(position(), far).inflate(SWORD_WIDTH, 0, SWORD_WIDTH).expandTowards(0, 9, 0).expandTowards(0, -5, 0);
		if (this.stageTick == SWORD_FALL) {
			sound(level, position().add(way.scale(6)), 3, 1);
			show(position(), way);
			for (LivingEntity victim : foes(level, box)) {
				if (!underSword(victim, way)) {
					continue;
				}
				AegisEntity aegis = Wards.aegisAbove(level, victim.position().add(0, 1, 0));
				if (aegis != null && aegis.getOwner() != owner) {
					aegis.absorbBlast();
					MagusSounds.play(level, aegis.position(), MagusSounds.AEGIS_ABSORB, 1.8F, 0.8F);
					MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, aegis.getOwner(), aegis.position(), Vec3.ZERO, 1);
					continue;
				}
				if (SpellEngine.strike(owner, victim, this, "worldsplitter", 9, new Vec3(0, 0.5, 0))) {
					SpellEngine.stagger(victim, 18);
				}
			}
			for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, box, e -> e.getOwner() != owner && !(e instanceof AegisEntity))) {
				magic.purge();
			}
			for (double d = 2.5; d < SWORD_REACH; d += 2) {
				Rubble.crater(owner, SpellActions.ground(level, position().add(way.scale(d)).add(0, 2, 0), 8), 1.4, 0.35);
			}
			return;
		}
		if (this.stageTick % 10 == 0) { // the cut keeps burning
			for (LivingEntity victim : foes(level, box)) {
				if (underSword(victim, way) && victim.onGround()) {
					SpellEngine.strike(owner, victim, this, "worldsplitter", 0.8F, Vec3.ZERO);
				}
			}
		}
		if (this.stageTick > SWORD_FALL + SCAR_TICKS) {
			finish();
		}
	}

	private boolean underSword(LivingEntity victim, Vec3 way) {
		Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
		double along = to.dot(way);
		return along > 0.5 && along < SWORD_REACH && to.subtract(way.scale(along)).length() < SWORD_WIDTH;
	}

	// ------------------------------------------------------------------ Wild Hunt

	private void rider(ServerLevel level, LivingEntity owner) {
		Vec3 way = ahead();
		Vec3 from = position();
		Vec3 to = SpellActions.ground(level, from.add(way.scale(RIDER_SPEED)).add(0, 1.2, 0), 4);
		if (to.y - from.y > 1.3) {
			to = new Vec3(to.x, from.y, to.z); // ghosts: what they can't jump they ride through
		}
		this.travelled += RIDER_SPEED;
		SkullWallEntity wall = Wards.wallBetween(level, from.add(0, 1, 0), to.add(way).add(0, 1, 0), owner);
		if (wall != null) {
			wall.absorb(to.add(0, 1.2, 0), 2);
			finish();
			return;
		}
		setPos(to);
		for (LivingEntity victim : foes(level, new AABB(to, to).inflate(0.95, 0, 0.95).expandTowards(way.scale(0.8)).expandTowards(0, 2.4, 0))) {
			if (this.touched.put(victim.getId(), this.tickCount) != null) {
				continue;
			}
			if (Wards.isParrying(victim, from.add(0, 1, 0))) {
				Wards.parried(victim, victim.getEyePosition());
				finish();
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "wild_hunt", 4, way.scale(0.85).add(0, 0.42, 0))) {
				SpellEngine.stagger(victim, 12);
			}
			sound(level, to, 1.4F, 0.9F + level.getRandom().nextFloat() * 0.2F);
			show(victim.getBoundingBox().getCenter(), way);
		}
		if (this.travelled > HUNT_RANGE) {
			finish();
		}
	}

	// ------------------------------------------------------------------ Death Knell

	/** Three rings, each to be jumped. The third remembers how many of the others touched you. */
	private void bell(ServerLevel level, LivingEntity owner) {
		for (int toll = 0; toll < 3; toll++) {
			int since = this.stageTick - FIRST_TOLL - toll * TOLL_GAP;
			if (since == 0) {
				this.entityData.set(PLACE, toll + 1F);
				sound(level, position().add(0, BELL_HEIGHT, 0), 3, 1.12F - toll * 0.14F);
				show(position(), new Vec3(0, toll == 2 ? 1 : 0.5, 0));
			}
			double radius = since * BELL_SPEED;
			if (since <= 0 || radius > BELL_RADIUS) {
				continue;
			}
			for (LivingEntity victim : foes(level, new AABB(position(), position()).inflate(radius + 1, 6, radius + 1))) {
				Vec3 out = victim.position().subtract(position()).multiply(1, 0, 1);
				int before = this.touched.getOrDefault(victim.getId(), 0);
				if (Math.abs(out.length() - radius) > 0.55 || !victim.onGround() || (before & 1 << toll) != 0) {
					continue;
				}
				this.touched.put(victim.getId(), before | 1 << toll);
				if (Wards.isParrying(victim, position())) {
					Wards.parried(victim, victim.getEyePosition());
					this.touched.put(victim.getId(), 0); // it forgets you
					continue;
				}
				float damage = toll < 2 ? 2.5F : 2.5F + 2.5F * Integer.bitCount(before);
				if (SpellEngine.strike(owner, victim, this, "death_knell", damage, out.normalize().scale(0.15).add(0, 0.18, 0))) {
					SpellEngine.stagger(victim, 6);
				}
			}
		}
		if (this.stageTick > FIRST_TOLL + 2 * TOLL_GAP + BELL_RADIUS / BELL_SPEED) {
			finish();
		}
	}

	// ------------------------------------------------------------------ Colossus

	/** Stands round its owner taking their hits, and puts a fist down wherever they swing at. */
	private void colossus(ServerLevel level, LivingEntity owner) {
		setPos(owner.position());
		setYRot(owner.getYRot());
		this.slamRest--;
		boolean swinging = owner.isSwinging();
		CasterState state = SpellEngine.state(owner);
		LivingEntity prey = !(owner instanceof Mannequin) ? null : state.forcedTarget != null ? state.forcedTarget : state.target;
		if (this.slamIn < 0 && this.slamRest <= 0) {
			if (prey != null && prey.isAlive() && prey.distanceTo(owner) < COLOSSUS_REACH) {
				slam(level, prey.position());
				this.slamRest += 10;
			} else if (prey == null && swinging && !this.wasSwinging) {
				LivingEntity seen = flopfleee.projectmagus.magic.Targeting.find(owner, COLOSSUS_REACH);
				slam(level, seen != null ? seen.position() : SpellActions.lookPoint(owner, COLOSSUS_REACH));
			}
		}
		this.wasSwinging = swinging;
		if (this.slamIn >= 0 && this.slamIn-- == 0) {
			land(level, owner);
		}
		if (this.stageTick > COLOSSUS_TICKS) {
			finish();
		}
	}

	private void slam(ServerLevel level, Vec3 at) {
		this.slamAt = SpellActions.ground(level, at.add(0, 0.5, 0), 8);
		this.slamIn = SLAM_TELL;
		this.slamRest = SLAM_TELL + SLAM_GAP;
		show(this.slamAt, new Vec3(0, 0.01, 0));
	}

	private void land(ServerLevel level, LivingEntity owner) {
		AegisEntity aegis = Wards.aegisAbove(level, this.slamAt.add(0, 1, 0));
		if (aegis != null && aegis.getOwner() != owner) {
			aegis.absorbBlast();
			MagusSounds.play(level, aegis.position(), MagusSounds.AEGIS_ABSORB, 1.6F, 0.9F);
			MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, aegis.getOwner(), aegis.position(), Vec3.ZERO, 1);
			return;
		}
		sound(level, this.slamAt, 2, 0.95F + level.getRandom().nextFloat() * 0.1F);
		for (LivingEntity victim : foes(level, new AABB(this.slamAt, this.slamAt).inflate(SLAM_RADIUS, 0.5, SLAM_RADIUS).expandTowards(0, 2.6, 0))) {
			if (victim.position().subtract(this.slamAt).horizontalDistance() > SLAM_RADIUS) {
				continue;
			}
			if (Wards.isParrying(victim, owner.position())) {
				Wards.parried(victim, victim.getEyePosition());
				absorb(6);
				continue;
			}
			if (SpellEngine.strike(owner, victim, this, "colossus", 4, new Vec3(0, 0.55, 0))) {
				SpellEngine.stagger(victim, 12);
			}
		}
		Rubble.crater(owner, this.slamAt, 1.7, 0.4);
	}

	/** Takes a hit meant for its owner. */
	public void absorb(float damage) {
		setPower(power() - damage);
		show(position().add(0, 2.4, 0), new Vec3(0, power() <= 0 ? -2 : -1, 0));
		sound((ServerLevel) level(), position(), 1.1F, 1.5F);
		if (power() <= 0) {
			finish();
		}
	}

	// ------------------------------------------------------------------ Standstill

	private void still(ServerLevel level, LivingEntity owner) {
		AABB box = new AABB(position(), position()).inflate(STILL_RADIUS);
		if (this.stageTick <= 1) {
			sound(level, position(), 3, 1);
			show(position(), Vec3.ZERO);
			for (LivingEntity victim : foes(level, box)) {
				if (Wards.isParrying(victim, owner.getEyePosition())) {
					Wards.parried(victim, victim.getEyePosition());
					this.exempt.add(victim.getId()); // held their moment, and keep it
				}
			}
		}
		if (this.stageTick > STILL_TICKS) {
			finish();
			show(position(), new Vec3(0, 1, 0));
			return;
		}
		for (LivingEntity victim : foes(level, box)) {
			if (!this.exempt.contains(victim.getId()) && victim.distanceTo(this) < STILL_RADIUS) {
				SpellEngine.freeze(victim, owner);
			}
		}
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, box, p -> !this.held.containsKey(p) && !p.isNoGravity())) {
			this.held.put(projectile, projectile.getDeltaMovement());
			projectile.setNoGravity(true);
		}
		for (Projectile projectile : this.held.keySet()) {
			projectile.setDeltaMovement(Vec3.ZERO);
			projectile.needsSync = true;
		}
	}

	private void release() {
		this.held.forEach((projectile, motion) -> {
			projectile.setNoGravity(false);
			projectile.setDeltaMovement(motion);
			projectile.needsSync = true;
		});
		this.held.clear();
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		if (!level().isClientSide()) {
			release();
		}
		super.onRemoval(reason);
	}

	/** Whether stopped time has hold of somebody else's spell. */
	static boolean stops(ServerLevel level, MagicEntity magic) {
		for (MythicEntity still : level.getEntitiesOfClass(MythicEntity.class, new AABB(magic.position(), magic.position()).inflate(STILL_RADIUS))) {
			if (still.spell() == Spell.STANDSTILL && still.isLive() && still.getOwner() != magic.getOwner() && still.distanceTo(magic) < STILL_RADIUS) {
				return true;
			}
		}
		return false;
	}
}
