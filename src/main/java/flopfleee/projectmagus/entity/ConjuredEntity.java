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
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Anything conjured by the spells in {@link Arcana}: thrown things, marked ground, and threads between people. Which
 * spell it belongs to decides how it behaves (here) and how it looks (ArcanaRenderer on the client).
 */
public class ConjuredEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELL = SynchedEntityData.defineId(ConjuredEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3fc> END = SynchedEntityData.defineId(ConjuredEntity.class, EntityDataSerializers.VECTOR3);

	public static final int WARNING = 0;
	public static final int LIVE = 1;
	public static final int ENDING = 2;

	public static final double THORN_RADIUS = 4;
	public static final double FLIP_RADIUS = 3.2;
	public static final double TRUCE_RADIUS = 3.5;
	public static final double SANCTUM_RADIUS = 9;
	public static final double STAR_RADIUS = 4.5;
	public static final int STARS = 14;
	public static final int STAR_GAP = 4;
	public static final int STAR_FALL = 10;
	public static final int SWORD_FALL = 5;

	private Vec3 direction = Vec3.ZERO;
	private double travelled;
	private float stored;
	private float health;
	private Vec3 lastOwner;
	/** Who has been touched, and on which tick. */
	private final Map<Integer, Integer> touched = new HashMap<>();
	private ConjuredEntity partner;

	public ConjuredEntity(EntityType<? extends ConjuredEntity> type, Level level) {
		super(type, level);
		this.trailLength = 7;
	}

	public ConjuredEntity(ServerLevel level, Spell spell, LivingEntity owner, LivingEntity target, Vec3 pos, Vec3 direction) {
		this(MagusEntities.CONJURED, level);
		setup(owner, target, pos, owner.getYRot());
		this.entityData.set(SPELL, spell.ordinal());
		this.direction = direction;
		this.health = owner.getHealth();
		this.lastOwner = owner.position();
		if (direction.lengthSqr() > 0) {
			point();
		}
		if (spell == Spell.ORBIT_WARDS) {
			setPower(2);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPELL, 0);
		data.define(END, new Vector3f());
	}

	public Spell spell() {
		return Spell.byIndex(this.entityData.get(SPELL));
	}

	/** How long the first doorway waits for the second, and how long the two stay open together. */
	public static final int DOOR_WAITS = 600;
	private static final int DOOR_LASTS = 300;
	private int pairedAt;

	/** The other end of a pair of doorways. */
	public Vec3 end() {
		Vector3fc end = this.entityData.get(END);
		return new Vec3(end.x(), end.y(), end.z());
	}

	/** Whether this is the first of two doorways, still waiting for the second. */
	public boolean isLonely() {
		return end().equals(Vec3.ZERO);
	}

	public void pair(ConjuredEntity other) {
		this.partner = other;
		this.pairedAt = this.tickCount;
		this.entityData.set(END, new Vector3f((float) other.getX(), (float) other.getY(), (float) other.getZ()));
	}

	private void point() {
		setYRot((float) Math.toDegrees(Math.atan2(this.direction.z, this.direction.x)) - 90);
		setXRot((float) -Math.toDegrees(Math.atan2(this.direction.y, this.direction.horizontalDistance())));
	}

	public boolean isLive() {
		return isAlive() && stage() != ENDING;
	}

	/** Remembers damage for Echo of Pain. */
	public void remember(float damage) {
		this.stored += damage;
	}

	/** Damocles: they attacked, so down it comes. */
	public void provoke() {
		if (stage() == WARNING) {
			setStage(LIVE);
			MagusSounds.play((ServerLevel) level(), position(), MagusSounds.of(Spell.DAMOCLES, false), 1.2F, 1.4F);
		}
	}

	/** One of the Orbit Wards takes a hit. @return whether there was one left to take it */
	public boolean spend() {
		if (!isLive() || power() < 1) {
			return false;
		}
		setPower(power() - 1);
		burst(position().add(0, 1, 0), Vec3.ZERO);
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.of(Spell.ORBIT_WARDS, true), 1.2F, 1.3F - power() * 0.12F);
		if (power() < 1) {
			setStage(ENDING);
		}
		return true;
	}

	private void burst(Vec3 at, Vec3 dir) {
		Arcana.show((ServerLevel) level(), spell(), this, at, dir);
	}

	private void finish() {
		setStage(ENDING);
	}

	@Override
	protected boolean slowable() {
		return switch (spell()) {
			case MOON_CHAKRAM, TIDEBREAKER, SHADOW_HOUNDS -> true;
			case DAMOCLES -> stage() == LIVE;
			default -> false;
		};
	}

	@Override
	public void purge() {
		switch (spell()) {
			case SANCTUARY, INNER_SANCTUM, STARFALL -> {
				// Too big for one flash of light to put out.
			}
			default -> finish();
		}
	}

	/** Enemies in a box that this hasn't touched in the last while. */
	private List<LivingEntity> foes(ServerLevel level, AABB box, int again) {
		LivingEntity owner = getOwner();
		return level.getEntitiesOfClass(LivingEntity.class, box, e -> SpellEngine.canHarm(owner, e) && this.tickCount - this.touched.getOrDefault(e.getId(), -9999) > again);
	}

	private boolean blocked(ServerLevel level, Vec3 from, Vec3 to) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == ENDING || owner == null || !owner.isAlive()) {
			if (stage() != ENDING) {
				finish();
			} else if (this.stageTick > 9) {
				discard();
			}
			return;
		}
		switch (spell()) {
			case MOON_CHAKRAM -> chakram(level, owner);
			case TIDEBREAKER -> tide(level, owner);
			case WILL_O_WISPS -> wisp(level, owner);
			case ORBIT_WARDS -> {
				setPos(owner.position());
				if (this.tickCount > 200) {
					finish();
				}
			}
			case GOLDEN_THREAD, STONE_FORM, SHADOW_SWIM -> {
				if (spell() != Spell.GOLDEN_THREAD) {
					setPos(owner.position());
					setYRot(owner.getYRot());
				}
				if (SpellEngine.state(owner).casting != spell()) {
					finish();
				}
			}
			case THORN_CIRCLE -> thorns(level, owner);
			case DAMOCLES -> damocles(level, owner);
			case ECHO_OF_PAIN -> echo(level, owner);
			case SYMPATHY -> {
				if (cling(level, owner, 20) && this.tickCount > 120) {
					finish();
				}
			}
			case PUPPET_STRINGS -> puppet(level, owner);
			case UPSIDE_DOWN -> flip(level, owner);
			case SANCTUARY -> {
				if (this.tickCount % 10 == 0 && owner.position().distanceTo(position()) < TRUCE_RADIUS) {
					owner.heal(0.5F);
				}
				if (this.tickCount > 90) {
					finish();
				}
			}
			case INNER_SANCTUM -> {
				if (this.tickCount > 170) {
					finish();
				}
			}
			case SHADOW_HOUNDS -> hound(level, owner);
			case DOORWAYS -> doorway(level);
			case STARFALL -> stars(level, owner);
			default -> finish();
		}
	}

	// ------------------------------------------------------------------ things that fly or run

	/** Out, and back to wherever its owner has got to by then. */
	private void chakram(ServerLevel level, LivingEntity owner) {
		Vec3 from = position();
		if (stage() == LIVE) {
			Vec3 home = owner.position().add(0, 1, 0).subtract(from);
			if (home.length() < 1.4 || this.stageTick > 60) {
				finish();
				return;
			}
			this.direction = home.normalize();
		}
		Vec3 to = from.add(this.direction.scale(1.1));
		this.travelled += 1.1;
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (stage() == WARNING && (wall != null || this.travelled > 13 || blocked(level, from, to))) {
			if (wall != null) {
				wall.absorb(to, 3);
			}
			setStage(LIVE);
			this.touched.clear();
			return;
		}
		for (LivingEntity victim : foes(level, getBoundingBox().expandTowards(to.subtract(from)).inflate(0.45, 0.2, 0.45), 9998)) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, from);
				setOwner(victim);
				this.touched.clear();
				this.travelled = 0;
				this.direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				setStage(WARNING);
				return;
			}
			this.touched.put(victim.getId(), this.tickCount);
			if (SpellEngine.strike(owner, victim, this, "moon_chakram", 4, this.direction.scale(0.12).add(0, 0.12, 0))) {
				SpellEngine.stagger(victim, 7);
			}
			burst(victim.getBoundingBox().getCenter(), this.direction);
			MagusSounds.play(level, from, MagusSounds.of(spell(), true), 1.1F, stage() == LIVE ? 1.15F : 1);
		}
		setPos(to);
		point();
	}

	/** A breaking wave. It carries everyone along, its maker included if they get in front of it. */
	private void tide(ServerLevel level, LivingEntity owner) {
		Vec3 from = position();
		Vec3 to = SpellActions.ground(level, from.add(this.direction.scale(0.62)), 2.5);
		this.travelled += 0.62;
		SkullWallEntity wall = Wards.wallBetween(level, from.add(0, 0.6, 0), to.add(0, 0.6, 0), owner);
		if (wall != null) {
			wall.absorb(to, 3);
			finish();
			return;
		}
		if (this.travelled > 13 || to.y - from.y > 1.3) {
			finish();
			return;
		}
		setPos(to);
		Vec3 across = this.direction.cross(new Vec3(0, 1, 0)).normalize();
		for (LivingEntity rider : level.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(3, 1.2, 3))) {
			Vec3 offset = rider.position().subtract(to);
			if (Math.abs(offset.dot(this.direction)) > 0.95 || Math.abs(offset.dot(across)) > 2.8 || offset.y > 0.7 || offset.y < -0.6) {
				continue;
			}
			if (rider == owner) {
				SpellEngine.impulse(rider, this.direction.scale(0.85).add(0, 0.12, 0));
				continue;
			}
			if (!SpellEngine.canHarm(owner, rider)) {
				continue;
			}
			if (Wards.isParrying(rider, from)) {
				Wards.parried(rider, rider.getEyePosition());
				finish();
				return;
			}
			rider.clearFire();
			if (flopfleee.projectmagus.magic.Ultimates.of(rider) != null) {
				flopfleee.projectmagus.magic.Ultimates.of(rider).douse();
			}
			boolean first = this.touched.put(rider.getId(), this.tickCount) == null;
			if (!first || SpellEngine.strike(owner, rider, this, "tidebreaker", 6, Vec3.ZERO)) {
				SpellEngine.launch(owner, rider, this.direction.scale(0.8).add(0, 0.1, 0));
				if (first) {
					SpellEngine.stagger(rider, 9);
				}
			}
		}
		flopfleee.projectmagus.magic.ObjectSpells.near(level, to, 3.4, e -> e.getOwner() != owner).forEach(PropEntity::blown);
		for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(to).offset(-2, 0, -2), BlockPos.containing(to).offset(2, 1, 2))) {
			if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock) {
				level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
			}
		}
	}

	private void hound(ServerLevel level, LivingEntity owner) {
		LivingEntity prey = getTarget();
		if (this.tickCount > 140 || prey == null || !prey.isAlive()) {
			finish();
			return;
		}
		if (this.tickCount < 6) {
			return; // still climbing out of the floor
		}
		Vec3 from = position();
		Vec3 to = prey.position().subtract(from);
		Vec3 heading = new Vec3(to.x, 0, to.z);
		double distance = heading.length();
		int since = this.tickCount - this.touched.getOrDefault(prey.getId(), -9999);
		if (distance > 0.01) {
			// After a bite they circle off before coming in again.
			Vec3 wanted = since < 16 ? heading.normalize().scale(-0.4).add(heading.normalize().cross(new Vec3(0, seed() % 2 == 0 ? 1 : -1, 0))) : heading.normalize();
			this.direction = this.direction.lerp(wanted, 0.35).multiply(1, 0, 1).normalize();
		}
		Vec3 next = SpellActions.ground(level, from.add(this.direction.scale(0.46)), 3);
		SkullWallEntity wall = Wards.wallBetween(level, from.add(0, 0.5, 0), next.add(0, 0.5, 0), owner);
		if (wall != null) {
			wall.absorb(next.add(0, 0.6, 0), 2);
			finish();
			return;
		}
		if (next.y - from.y < 1.3) {
			setPos(next);
		}
		point();
		if (since < 24 || distance > 1.5 || Math.abs(to.y) > 1.8) {
			return;
		}
		this.touched.put(prey.getId(), this.tickCount);
		setPower(power() + 1);
		if (Wards.isParrying(prey, from.add(0, 0.8, 0))) {
			Wards.parried(prey, from.add(0, 0.8, 0));
			finish();
			return;
		}
		if (SpellEngine.strike(owner, prey, this, "shadow_hounds", 3, this.direction.scale(0.1))) {
			SpellEngine.stagger(prey, 9);
		}
		MagusSounds.play(level, from, MagusSounds.of(spell(), true), 1.2F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		burst(prey.getBoundingBox().getCenter(), this.direction);
		if (power() >= 3) {
			finish();
		}
	}

	// ------------------------------------------------------------------ things that wait

	private void wisp(ServerLevel level, LivingEntity owner) {
		if (stage() == WARNING) {
			if (this.stageTick > 14) {
				setStage(LIVE);
			}
			return;
		}
		if (this.stageTick > 170) {
			finish();
			return;
		}
		if (foes(level, getBoundingBox().inflate(1.4), 0).isEmpty()) {
			return;
		}
		Vec3 at = getBoundingBox().getCenter();
		MagusSounds.play(level, at, MagusSounds.of(spell(), true), 1.4F, 0.95F + level.getRandom().nextFloat() * 0.15F);
		burst(at, Vec3.ZERO);
		for (LivingEntity victim : foes(level, getBoundingBox().inflate(1.9), 0)) {
			if (Wards.isParrying(victim, at)) {
				Wards.parried(victim, at);
				continue;
			}
			Vec3 away = victim.getBoundingBox().getCenter().subtract(at);
			if (SpellEngine.strike(owner, victim, this, "will_o_wisps", 4.5F, new Vec3(away.x, 0, away.z).normalize().scale(0.45).add(0, 0.35, 0))) {
				SpellEngine.stagger(victim, 9);
			}
		}
		finish();
	}

	/** A ring of briars. Fine if you stay inside. Fine if you stay outside. */
	private void thorns(ServerLevel level, LivingEntity owner) {
		if (stage() == WARNING) {
			if (this.stageTick > 12) {
				setStage(LIVE);
				MagusSounds.play(level, position(), MagusSounds.of(spell(), true), 1.4F, 1);
			}
			return;
		}
		if (this.stageTick > 110) {
			finish();
			return;
		}
		for (LivingEntity victim : foes(level, new AABB(position(), position()).inflate(THORN_RADIUS + 1, 1.7, THORN_RADIUS + 1), 14)) {
			Vec3 offset = victim.position().subtract(position());
			double out = offset.horizontalDistance();
			if (Math.abs(out - THORN_RADIUS) > 0.55 || offset.y > 1.6) {
				continue;
			}
			this.touched.put(victim.getId(), this.tickCount);
			Vec3 inwards = new Vec3(-offset.x, 0, -offset.z).normalize();
			if (SpellEngine.strike(owner, victim, this, "thorn_circle", 3, inwards.scale(out < THORN_RADIUS + 0.2 ? 0.5 : -0.5).add(0, 0.2, 0))) {
				SpellEngine.stagger(victim, 8);
			}
			burst(victim.getBoundingBox().getCenter(), inwards);
		}
	}

	/** A sword on a hair. It falls when its time is up, or the moment they attack. */
	private void damocles(ServerLevel level, LivingEntity owner) {
		LivingEntity victim = getTarget();
		if (stage() == WARNING) {
			if (victim == null || !victim.isAlive() || victim.level() != level) {
				finish();
				return;
			}
			setPos(SpellActions.ground(level, victim.position(), 6));
			if (this.stageTick > 40) {
				provoke();
			}
			return;
		}
		if (this.stageTick < SWORD_FALL) {
			return; // where it falls was settled when it slipped
		}
		AegisEntity aegis = Wards.aegisAbove(level, position().add(0, 1, 0));
		if (aegis != null && aegis.getOwner() != owner) {
			aegis.absorbBlast();
			MagusSounds.play(level, aegis.position(), MagusSounds.AEGIS_ABSORB, 1.6F, 1.1F);
			MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, aegis.getOwner(), aegis.position(), Vec3.ZERO, 1);
			finish();
			return;
		}
		MagusSounds.play(level, position(), MagusSounds.of(spell(), true), 1.8F, 1);
		burst(position(), Vec3.ZERO);
		for (LivingEntity hit : foes(level, new AABB(position(), position()).inflate(1.35, 0, 1.35).expandTowards(0, 2.6, 0), 0)) {
			if (SpellEngine.strike(owner, hit, this, "damocles", 9, new Vec3(0, 0.3, 0))) {
				SpellEngine.stagger(hit, 13);
			}
		}
		finish();
	}

	private void stars(ServerLevel level, LivingEntity owner) {
		int since = this.tickCount - STAR_FALL;
		if (since < 0 || since % STAR_GAP != 0) {
			return;
		}
		int index = since / STAR_GAP;
		if (index >= STARS) {
			finish();
			return;
		}
		Vec3 at = SpellActions.ground(level, star(index), 8);
		AegisEntity aegis = Wards.aegisAbove(level, at.add(0, 1, 0));
		if (aegis != null && aegis.getOwner() != owner) {
			aegis.absorbBlast();
			MagusSounds.play(level, aegis.position(), MagusSounds.AEGIS_ABSORB, 1.1F, 1.4F);
			return;
		}
		MagusSounds.play(level, at, MagusSounds.of(spell(), true), 1.2F, 0.85F + level.getRandom().nextFloat() * 0.3F);
		burst(at, Vec3.ZERO);
		for (LivingEntity hit : foes(level, new AABB(at, at).inflate(1.7, 0, 1.7).expandTowards(0, 2.2, 0), 3)) {
			this.touched.put(hit.getId(), this.tickCount);
			if (SpellEngine.strike(owner, hit, this, "starfall", 3.5F, new Vec3(0, 0.25, 0))) {
				SpellEngine.stagger(hit, 6);
			}
		}
		if (index % 3 == 0) {
			Rubble.crater(owner, at, 1.3, 0.3);
		}
	}

	/** Where the nth star lands. Worked out from the seed, so the client can draw the shadows without being told. */
	public Vec3 star(int index) {
		RandomSource random = RandomSource.create(seed() + index * 7919L);
		double angle = random.nextFloat() * Math.PI * 2;
		double out = Math.sqrt(random.nextFloat()) * STAR_RADIUS * (index % 3 == 0 ? 0.35 : 1);
		return position().add(Math.cos(angle) * out, 0.2, Math.sin(angle) * out);
	}

	/** The ground lets go of everyone, then remembers itself. */
	private void flip(ServerLevel level, LivingEntity owner) {
		if (stage() == WARNING) {
			if (this.stageTick > 14) {
				setStage(LIVE);
				MagusSounds.play(level, position(), MagusSounds.of(spell(), true), 1.6F, 1);
				for (LivingEntity victim : inside(level, FLIP_RADIUS, 2.4)) {
					if (SpellEngine.strike(owner, victim, this, "upside_down", 4, new Vec3(0, 0.45, 0))) {
						SpellEngine.stagger(victim, 10);
					}
				}
			}
			return;
		}
		List<LivingEntity> floating = inside(level, FLIP_RADIUS, 12);
		for (LivingEntity victim : floating) {
			if (SpellEngine.state(victim).invulnerable <= 0) {
				SpellEngine.impulse(victim, victim.getDeltaMovement().multiply(0.8, 0, 0.8).add(0, 0.3, 0));
				victim.resetFallDistance();
			}
		}
		if (this.stageTick > 26) {
			for (LivingEntity victim : floating) {
				if (SpellEngine.state(victim).invulnerable <= 0) {
					SpellEngine.launch(owner, victim, new Vec3(0, -1.8, 0));
				}
			}
			burst(position(), Vec3.ZERO);
			finish();
		}
	}

	private List<LivingEntity> inside(ServerLevel level, double radius, double height) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(radius, 0.6, radius).expandTowards(0, height, 0),
				e -> SpellEngine.canHarm(getOwner(), e) && e.position().subtract(position()).horizontalDistance() < radius);
	}

	/** Two holes in the air. Whatever goes in one comes out of the other: people, arrows, and spells. */
	private void doorway(ServerLevel level) {
		if (this.partner == null) {
			if (this.tickCount > DOOR_WAITS) {
				finish(); // the second one never came
			}
			return;
		}
		if (this.partner.isRemoved() || this.tickCount - this.pairedAt > DOOR_LASTS) {
			finish();
			return;
		}
		if (this.tickCount - this.pairedAt < 6) {
			return;
		}
		Vec3 way = Vec3.directionFromRotation(0, this.partner.getYRot());
		for (Entity traveller : level.getEntities(this, getBoundingBox().inflate(0.35, 0.7, 0.35))) {
			boolean flying = traveller instanceof Projectile || traveller instanceof MagicEntity magic && magic.slowable();
			if (!flying && !(traveller instanceof LivingEntity) || this.tickCount - this.touched.getOrDefault(traveller.getId(), -9999) < 20) {
				continue;
			}
			this.touched.put(traveller.getId(), this.tickCount);
			this.partner.touched.put(traveller.getId(), this.partner.tickCount);
			Vec3 out = this.partner.position().add(way.scale(0.9)).add(0, flying ? 0.6 : -0.4, 0);
			if (traveller instanceof LivingEntity living) {
				Vec3 speed = living.getKnownMovement();
				SpellActions.teleport(living, out, living.getYRot(), living.getXRot());
				SpellEngine.impulse(living, way.scale(Math.max(0.35, speed.horizontalDistance())).add(0, Math.max(0.1, speed.y), 0));
			} else {
				traveller.setPos(out);
				traveller.needsSync = true;
			}
			MagusSounds.play(level, position(), MagusSounds.of(spell(), true), 0.9F, 1.1F);
			burst(out, way);
		}
	}

	// ------------------------------------------------------------------ things that hold on to someone

	/** Follows its target. @return false once it has let go */
	private boolean cling(ServerLevel level, LivingEntity owner, double leash) {
		LivingEntity held = getTarget();
		if (held == null || !held.isAlive() || held.level() != level || held.distanceTo(owner) > leash) {
			finish();
			return false;
		}
		setPos(held.getBoundingBox().getCenter());
		return true;
	}

	private void echo(ServerLevel level, LivingEntity owner) {
		if (!cling(level, owner, 48) || this.tickCount <= 70) {
			return;
		}
		LivingEntity victim = getTarget();
		burst(position(), Vec3.ZERO);
		MagusSounds.play(level, position(), MagusSounds.of(spell(), true), 1.5F, 1);
		if (SpellEngine.strike(owner, victim, this, "echo_of_pain", Math.min(12, 2 + this.stored * 0.4F), new Vec3(0, 0.25, 0))) {
			SpellEngine.stagger(victim, 8);
		}
		finish();
	}

	/** They go where you go: step left and they step left, jump and they jump. */
	private void puppet(ServerLevel level, LivingEntity owner) {
		if (!cling(level, owner, 26) || this.tickCount > 54 || owner.getHealth() < this.health - 2) {
			finish();
			return;
		}
		LivingEntity puppet = getTarget();
		Vec3 step = owner.position().subtract(this.lastOwner);
		this.lastOwner = owner.position();
		CasterState state = SpellEngine.state(puppet);
		state.hush = Math.max(state.hush, 3);
		SpellEngine.setRooted(puppet, 3);
		if (step.length() < 3) { // a Blink doesn't count as a step
			double up = step.y > 0.2 && puppet.onGround() ? 0.5 : Math.min(0, puppet.getDeltaMovement().y);
			SpellEngine.impulse(puppet, new Vec3(step.x * 1.7, up == 0.5 ? up : puppet.onGround() ? -0.08 : puppet.getDeltaMovement().y, step.z * 1.7));
			// Walking them into a wall at a run hurts.
			state.hurledBy = owner;
			state.hurledLevel = 1;
			state.hurled = Mth.clamp(state.hurled, 2, 4);
		}
	}
}
