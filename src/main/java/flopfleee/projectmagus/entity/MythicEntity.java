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
 * What the Mythic spells put into the world. Each appears as soon as the cast starts, so there is something huge to
 * see coming, and does its work once {@link #begin} is called. Breaking the cast before then makes it fade.
 */
public class MythicEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELL = SynchedEntityData.defineId(MythicEntity.class, EntityDataSerializers.INT);
	/** Wild Hunt: which place in the line this rider has. Death Knell: how many times it has tolled. Heavenfall: how big a piece this is, or 0 for whoever is pulling them down. */
	private static final EntityDataAccessor<Float> PLACE = SynchedEntityData.defineId(MythicEntity.class, EntityDataSerializers.FLOAT);

	public static final int RISING = 0;
	public static final int LIVE = 1;
	public static final int ENDING = 2;

	public static final double SWORD_REACH = 60;
	public static final double SWORD_WIDTH = 4;
	public static final int SWORD_FALL = 4;
	/** The sword stops following its owner this long before it comes down. */
	public static final int SWORD_LOCK = 14;
	private static final int SCAR_TICKS = 160;
	/** How deep a player's sword goes, if it is allowed to. */
	private static final double CANYON = 10;

	public static final int RIDERS = 15;
	public static final double RIDER_GAP = 2.4;
	public static final double RIDER_SPEED = 1.1;
	private static final double HUNT_RANGE = 70;

	public static final double BELL_RADIUS = 40;
	public static final double BELL_SPEED = 1.1;
	public static final double BELL_HEIGHT = 8.5;
	public static final int FIRST_TOLL = 8;
	public static final int TOLL_GAP = 28;

	public static final float COLOSSUS_HEALTH = 120;
	public static final double COLOSSUS_REACH = 18;
	public static final double SLAM_RADIUS = 4;
	public static final int SLAM_TELL = 20;
	private static final int SLAM_GAP = 16;
	private static final int COLOSSUS_TICKS = 300;

	public static final double STILL_RADIUS = 32;
	private static final int STILL_TICKS = 100;

	/** Heavenfall: this many ordinary pieces, this far apart, and then the big one. */
	public static final int PIECES = 10;
	public static final int PIECE_GAP = 8;
	public static final int LAST_PIECE = PIECES * PIECE_GAP + 6;
	public static final float PIECE = 1;
	public static final float BIG_PIECE = 3.6F;
	/** How wide an ordinary piece hits. */
	public static final double PIECE_BLAST = 5;
	/** How far up the sky pieces come into view. */
	public static final double HEAVEN = 110;

	private final Map<Integer, Integer> touched = new HashMap<>();
	private final Set<Integer> exempt = new HashSet<>();
	private final Map<Projectile, Vec3> held = new HashMap<>();
	private Vec3 slamAt;
	/** Client only: where the giant is smashing, since when, and how many times it has, so that its arms can be drawn doing it. */
	public Vec3 smashAt;
	public int smashedAt;
	public int smashes;
	private double roseAt = Double.NaN;
	private int slamIn = -1;
	private int slamRest;
	private boolean wasSwinging;
	private double travelled;
	/** The crater a piece of the sky is making. */
	private Rubble.Impact impact;
	/** Everything else of this spell's that is still coming apart. */
	private final List<Rubble.Impact> digging = new java.util.ArrayList<>();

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
		} else if (spell == Spell.HEAVENFALL) {
			setPower(moonIsUp(level, owner.position()) ? 1 : 0);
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
			case COLOSSUS -> absorb(25);
			default -> finish();
		}
	}

	/** Moves with the caster while the spell is still being cast. */
	private void follow(ServerLevel level, LivingEntity owner) {
		Vec3 feet = owner.position();
		if (spell() == Spell.WILD_HUNT) {
			Vec3 way = Vec3.directionFromRotation(0, owner.getYRot());
			Vec3 side = way.cross(new Vec3(0, 1, 0));
			feet = SpellActions.ground(level, feet.add(way.scale(-3.5 - Math.abs(place()) * 0.9)).add(side.scale(place() * RIDER_GAP)), 5);
		}
		setPos(feet);
		setYRot(owner.getYRot());
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		this.digging.removeIf(hole -> !hole.tick());
		if (stage() == ENDING) {
			release();
			if (this.stageTick > 12 && this.digging.isEmpty()) {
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
			case HEAVENFALL -> {
				if (place() > 0) {
					piece(level, owner);
				} else {
					heavens(level, owner);
				}
			}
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
		AABB box = new AABB(position(), far).inflate(SWORD_WIDTH, 0, SWORD_WIDTH).expandTowards(0, 14, 0).expandTowards(0, -CANYON - 2, 0);
		if (this.stageTick == SWORD_FALL) {
			sound(level, position().add(way.scale(10)), 8, 0.8F);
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
				if (SpellEngine.strike(owner, victim, this, "worldsplitter", 40, new Vec3(0, 0.9, 0))) {
					SpellEngine.stagger(victim, 24);
				}
			}
			for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, box, e -> e.getOwner() != owner && (e.getOwner() == null || SpellEngine.canHarm(owner, e.getOwner())) && !(e instanceof AegisEntity))) {
				magic.purge();
			}
			Rubble.Impact canyon = Rubble.cleave(owner, position(), way, 3.5, SWORD_REACH, SWORD_WIDTH, CANYON, 16);
			if (canyon != null) {
				this.digging.add(canyon);
				setPower((float) CANYON); // so that the glow goes to the bottom of it
				keepSafe(owner);
			}
			return;
		}
		if (this.stageTick % 10 == 0) { // the cut keeps burning
			for (LivingEntity victim : foes(level, box)) {
				if (underSword(victim, way) && victim.onGround()) {
					SpellEngine.strike(owner, victim, this, "worldsplitter", 3, Vec3.ZERO);
				}
			}
		}
		if (this.stageTick > SWORD_FALL + SCAR_TICKS) {
			finish();
		}
	}

	/** The ground may be about to go from under whoever did this. */
	private static void keepSafe(LivingEntity owner) {
		CasterState state = SpellEngine.state(owner);
		state.featherFall = Math.max(state.featherFall, 160);
	}

	private boolean underSword(LivingEntity victim, Vec3 way) {
		Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
		double along = to.dot(way);
		return along > 1 && along < SWORD_REACH && to.subtract(way.scale(along)).length() < SWORD_WIDTH;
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
		Rubble.trample(owner, to.add(way), 1.3, 7, false); // tall enough to take the roof with the walls
		if (from.distanceTo(owner.position()) > 3) {
			Rubble.trample(owner, from.subtract(way.scale(1.6)), 0.9, 0, true);
		}
		for (LivingEntity victim : foes(level, new AABB(to, to).inflate(1.3, 0, 1.3).expandTowards(way.scale(1.2)).expandTowards(0, 3.8, 0))) {
			if (this.touched.put(victim.getId(), this.tickCount) != null) {
				continue;
			}
			if (Wards.isParrying(victim, from.add(0, 1, 0))) {
				Wards.parried(victim, victim.getEyePosition());
				finish();
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "wild_hunt", 18, way.scale(1.9).add(0, 0.7, 0))) {
				SpellEngine.stagger(victim, 20);
			}
			sound(level, to, 2.2F, 0.75F + level.getRandom().nextFloat() * 0.2F);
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
				sound(level, position().add(0, BELL_HEIGHT, 0), 8, 0.95F - toll * 0.15F);
				show(position(), new Vec3(0, toll == 2 ? 1 : 0.5, 0));
			}
			double radius = since * BELL_SPEED;
			if (since <= 0 || radius > BELL_RADIUS) {
				continue;
			}
			if (radius > 5) { // whoever rang it keeps the ground they stand on, and the ring has already gone past here
				Rubble.ripple(owner, position(), radius - 2 * BELL_SPEED, radius - BELL_SPEED, toll == 2);
			}
			for (LivingEntity victim : foes(level, new AABB(position(), position()).inflate(radius + 1, 10, radius + 1))) {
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
				float damage = toll < 2 ? 10 : 12 + 14 * Integer.bitCount(before);
				if (SpellEngine.strike(owner, victim, this, "death_knell", damage, toll < 2 ? out.normalize().scale(0.15).add(0, 0.18, 0) : out.normalize().scale(1.1).add(0, 0.9, 0))) {
					SpellEngine.stagger(victim, toll < 2 ? 6 : 20);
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
		LivingEntity prey = !(owner instanceof Mannequin || owner instanceof flopfleee.projectmagus.magic.Titan) ? null : state.forcedTarget != null ? state.forcedTarget : state.target;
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
		if (this.stageTick > COLOSSUS_TICKS / (owner instanceof flopfleee.projectmagus.magic.Titan ? 2 : 1)) {
			finish();
		}
	}

	/** Ticks until a fist that is already on its way lands, or -1. */
	public int slamIn() {
		return this.slamIn;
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
		sound(level, this.slamAt, 5, 0.75F + level.getRandom().nextFloat() * 0.1F);
		for (LivingEntity victim : foes(level, new AABB(this.slamAt, this.slamAt).inflate(SLAM_RADIUS, 1, SLAM_RADIUS).expandTowards(0, 7, 0))) {
			if (victim.position().subtract(this.slamAt).horizontalDistance() > SLAM_RADIUS) {
				continue;
			}
			if (Wards.isParrying(victim, owner.position())) {
				Wards.parried(victim, victim.getEyePosition());
				absorb(20);
				continue;
			}
			if (SpellEngine.strike(owner, victim, this, "colossus", 12, victim.position().subtract(this.slamAt).multiply(1, 0, 1).normalize().scale(0.6).add(0, 1.0, 0))) {
				SpellEngine.stagger(victim, 18);
			}
		}
		if (Double.isNaN(this.roseAt)) {
			this.roseAt = owner.getY();
		}
		// Punching the same spot over and over stops getting deeper, or people end up at the bottom of the world.
		double deep = Math.min(4, this.slamAt.y - this.roseAt + 8);
		Rubble.Impact hole = deep < 1 ? null : Rubble.crush(owner, this.slamAt, 6.5, deep);
		if (hole != null) {
			this.digging.add(hole);
			keepSafe(owner);
		}
	}

	/** Takes a hit meant for its owner. */
	public void absorb(float damage) {
		setPower(power() - damage);
		show(position().add(0, 5, 0), new Vec3(0, power() <= 0 ? -2 : -1, 0));
		sound((ServerLevel) level(), position(), 1.1F, 1.5F);
		if (power() <= 0) {
			finish();
		}
	}

	// ------------------------------------------------------------------ Standstill

	private void still(ServerLevel level, LivingEntity owner) {
		AABB box = new AABB(position(), position()).inflate(STILL_RADIUS);
		if (this.stageTick <= 1) {
			sound(level, position(), 8, 0.85F);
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
			Rubble.Impact years = Rubble.age(owner, position(), STILL_RADIUS);
			if (years != null) {
				this.digging.add(years);
			}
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

	// ------------------------------------------------------------------ Heavenfall

	/** Whether there is a sun or a moon here to pull bits off. */
	public static boolean hasHeavens(Level level) {
		return level.dimensionType().skybox() == net.minecraft.world.level.dimension.DimensionType.Skybox.OVERWORLD;
	}

	private static float sunAngle(Level level, Vec3 at) {
		return level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.SUN_ANGLE, at) * net.minecraft.util.Mth.DEG_TO_RAD;
	}

	public static boolean moonIsUp(Level level, Vec3 at) {
		return Math.cos(sunAngle(level, at)) < 0;
	}

	/** The way pieces come down: from the sun or the moon, but steeply, or every hill and tree on the way would get them first. */
	public static Vec3 heavenward(Level level, Vec3 at) {
		return heavenward(level, at, 0.5);
	}

	/** Which way the sun or the moon is. @param most how far to one side it may lean, out of 1 */
	public static Vec3 heavenward(Level level, Vec3 at, double most) {
		double angle = sunAngle(level, at);
		double side = -Math.sin(angle) * (Math.cos(angle) < 0 ? -1 : 1); // the moon is always opposite
		double lean = net.minecraft.util.Mth.clamp(side, -most, most);
		return new Vec3(lean, Math.sqrt(1 - lean * lean), 0);
	}

	/** Whether these are pieces of the moon, rather than of the sun. */
	public boolean lunar() {
		return power() > 0.5F;
	}

	/** How long a piece takes to come down. Its shadow is there for all of it. */
	public int fallTicks() {
		return place() > PIECE ? 50 : 28;
	}

	public double blast() {
		return PIECE_BLAST * place();
	}

	/** Pulls pieces down wherever the caster is looking, or onto whoever they are fighting. */
	private void heavens(ServerLevel level, LivingEntity owner) {
		boolean last = this.stageTick == LAST_PIECE;
		int count = this.stageTick / PIECE_GAP;
		if (last || this.stageTick % PIECE_GAP == 0 && count < PIECES) {
			CasterState state = SpellEngine.state(owner);
			LivingEntity prey = state.forcedTarget != null ? state.forcedTarget : flopfleee.projectmagus.magic.Targeting.find(owner, Spell.HEAVENFALL.range);
			Vec3 at = prey != null && prey.isAlive() && prey.level() == level ? prey.position() : SpellActions.lookPoint(owner, Spell.HEAVENFALL.range);
			if (!last && count % 3 != 0) {
				double turn = this.random.nextFloat() * Math.PI * 2;
				double out = 4 + this.random.nextFloat() * 9;
				at = at.add(Math.cos(turn) * out, 0, Math.sin(turn) * out);
			}
			drop(level, owner, SpellActions.ground(level, at.add(0, 1.5, 0), 24), last ? BIG_PIECE : PIECE);
		}
		if (this.stageTick > LAST_PIECE + 50) {
			finish();
		}
	}

	/** If this is the top of a house or a tree, the ground underneath it, since that isn't going to stop anything. */
	private static Vec3 throughTheRoof(ServerLevel level, LivingEntity owner, Vec3 at) {
		var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
		for (int down = 1; down < 16; down++) {
			pos.set(net.minecraft.util.Mth.floor(at.x), net.minecraft.util.Mth.floor(at.y - down + 0.01), net.minecraft.util.Mth.floor(at.z));
			if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				if (!level.getFluidState(pos).isEmpty()) {
					return at;
				}
				Vec3 floor = SpellActions.ground(level, new Vec3(at.x, pos.getY() - 0.8, at.z), 16); // it looks from a little above
				return floor.y < at.y - 0.5 && at.y - floor.y < 20 ? throughTheRoof(level, owner, floor) : at;
			}
			if (!Rubble.yields(owner, pos)) {
				return at;
			}
		}
		return at;
	}

	/** The first thing above here that something coming down would hit, or null for open sky. */
	private static Vec3 roof(ServerLevel level, Vec3 at) {
		Vec3 up = heavenward(level, at);
		var hit = level.clip(new net.minecraft.world.level.ClipContext(at.add(up.scale(40)), at.add(up.scale(0.4)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? null : hit.getLocation();
	}

	private void drop(ServerLevel level, LivingEntity owner, Vec3 at, float size) {
		// Whatever is in the way gets hit instead, so a roof is worth standing under.
		Vec3 roof = roof(level, at);
		if (roof != null && size > PIECE) {
			// The last one is far too big to be stopped by a post or a tree. It takes something as wide as itself.
			int solid = 0;
			for (Vec3 way : new Vec3[] {new Vec3(2, 0, 0), new Vec3(-2, 0, 0), new Vec3(0, 0, 2), new Vec3(0, 0, -2)}) {
				solid += roof(level, at.add(way)) != null ? 1 : 0;
			}
			// Nor by a house. A mountain, or obsidian, will do it.
			roof = solid < 3 || roof.y - at.y < 9 && Rubble.yields(owner, net.minecraft.core.BlockPos.containing(roof.subtract(heavenward(level, at).scale(0.1)))) ? null : roof;
		}
		if (roof != null) {
			at = roof;
		}
		if (size > PIECE) {
			at = throughTheRoof(level, owner, at);
		}
		MythicEntity piece = new MythicEntity(level, Spell.HEAVENFALL, owner, size);
		piece.setPower(power());
		piece.setPos(at);
		piece.setStage(LIVE);
		level.addFreshEntity(piece);
	}

	private void piece(ServerLevel level, LivingEntity owner) {
		if (this.stageTick < fallTicks()) {
			return;
		}
		if (this.impact != null) {
			if (!this.impact.tick()) {
				finish();
			}
			return;
		}
		Vec3 at = position();
		boolean big = place() > PIECE;
		AegisEntity aegis = Wards.aegisAbove(level, at.add(0, 1, 0));
		if (aegis != null && aegis.getOwner() != owner) {
			aegis.absorbBlast();
			MagusSounds.play(level, aegis.position(), MagusSounds.AEGIS_ABSORB, 1.8F, 0.8F);
			MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, aegis.getOwner(), aegis.position(), Vec3.ZERO, 1);
			show(aegis.position().add(0, 2.4, 0), new Vec3(place(), power(), 1));
			finish();
			return;
		}
		sound(level, at, big ? 10 : 4, (big ? 0.72F : 1.05F) + level.getRandom().nextFloat() * 0.1F);
		show(at, new Vec3(place(), power(), 0));
		double reach = blast();
		for (LivingEntity victim : foes(level, new AABB(at, at).inflate(reach, reach * 0.8 + 0.5, reach))) {
			Vec3 out = victim.position().subtract(at).multiply(1, 0, 1);
			AegisEntity shield = Wards.aegisAbove(level, victim.position().add(0, 1, 0));
			if (out.length() > reach || shield != null && shield.getOwner() != owner || sheltered(level, at, victim)) {
				continue;
			}
			if (!big && Wards.isParrying(victim, at.add(heavenward(level, at).scale(4)))) {
				Wards.parried(victim, victim.getEyePosition());
				continue;
			}
			out = out.lengthSqr() < 0.01 ? Vec3.ZERO : out.normalize();
			// The sun burns. The moon has less of a grip on you.
			Vec3 away = lunar() ? out.scale(big ? 0.7 : 0.3).add(0, big ? 1.6 : 0.8, 0) : out.scale(big ? 1.8 : 0.6).add(0, big ? 0.9 : 0.45, 0);
			// Nearly everything within half of it, and still a great deal at the edge.
			double near = 1 - 0.65 * net.minecraft.util.Mth.clamp((victim.position().subtract(at).horizontalDistance() / reach - 0.5) * 2, 0, 1);
			if (SpellEngine.strike(owner, victim, this, "heavenfall", (float) ((big ? 40 : 10) * near), away)) {
				SpellEngine.stagger(victim, big ? 24 : 6);
				if (!lunar()) {
					victim.igniteForSeconds(big ? 12 : 5);
				}
			}
		}
		this.impact = Rubble.impact(owner, at, big ? 19 : 6, big ? 11 : 4, lunar());
		if (this.impact == null) {
			finish();
		} else if (owner.position().distanceTo(at) < reach + 6) {
			// The ground may be about to go from under them.
			CasterState state = SpellEngine.state(owner);
			state.featherFall = Math.max(state.featherFall, 160);
		}
	}

	/** Whether there is something solid between the blast and all of them. */
	private static boolean sheltered(ServerLevel level, Vec3 at, LivingEntity victim) {
		Vec3 from = at.add(0, 0.9, 0);
		for (Vec3 to : new Vec3[] {victim.getEyePosition(), victim.getBoundingBox().getCenter()}) {
			var hit = level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, victim));
			if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
				return false;
			}
		}
		return true;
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
