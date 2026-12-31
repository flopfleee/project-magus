package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Arcana;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** What the spells in {@link flopfleee.projectmagus.magic.ObjectSpells} put into the world: a beam, a circle, a candle, wings, a coin, a name. */
public class PropEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELL = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3fc> END = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Boolean> SOUL = SynchedEntityData.defineId(PropEntity.class, EntityDataSerializers.BOOLEAN);

	public static final int LIVE = 0;
	/** The beam has gone, but what it cut hasn't finished going off. */
	public static final int AFTER = 1;
	public static final int ENDING = 2;

	/** What an effect is showing, sent as the x of its direction. */
	public static final int TAKEN = 1;
	public static final int ERUPTED = 2;

	public static final double SALT_RADIUS = 2.8;
	public static final double CANDLE_REACH = 32;
	/** How much each can take, in damage. */
	public static final float SALT = 24;
	public static final float WAX = 20;
	private static final int SALT_TIME = 240;
	private static final int CANDLE_TIME = 260;
	public static final int FLIGHT = 110;
	/** How far up you can go before the sun gets you. */
	public static final double CEILING = 20;

	/** Degrees a tick that the beam can be dragged round. */
	private static final double TURN = 3.2;
	private static final int FUSE = 16;
	private static final double COIN_SPEED = 1.7;
	public static final int BOUNCES = 4;

	private Vec3 direction = Vec3.ZERO;
	private double travelled;
	private double floor;
	private float health;
	private int life;
	private boolean struck;
	private final Map<Integer, Integer> touched = new HashMap<>();
	private final List<Ember> embers = new ArrayList<>();
	private int sown;

	/** Somewhere the beam went in, which goes off a moment later. */
	private record Ember(Vec3 at, int due) {
	}

	/** Client only: where the far end of the beam was last tick. */
	public Vec3 endOld;

	public PropEntity(EntityType<? extends PropEntity> type, Level level) {
		super(type, level);
		this.trailLength = 9;
	}

	public PropEntity(ServerLevel level, Spell spell, LivingEntity owner, LivingEntity target, Vec3 pos, Vec3 direction) {
		this(MagusEntities.PROP, level);
		setup(owner, target, pos, owner.getYRot());
		this.entityData.set(SPELL, spell.ordinal());
		this.direction = direction;
		this.floor = pos.y;
		this.health = owner.getHealth();
		setPower(switch (spell) {
			case SALT_CIRCLE -> SALT;
			case LAST_CANDLE -> WAX;
			default -> 0;
		});
		setEnd(pos.add(direction));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPELL, 0);
		data.define(END, new Vector3f());
		data.define(SOUL, false);
	}

	public Spell spell() {
		return Spell.byIndex(this.entityData.get(SPELL));
	}

	public Vec3 end() {
		Vector3fc end = this.entityData.get(END);
		return new Vec3(end.x(), end.y(), end.z());
	}

	private void setEnd(Vec3 at) {
		this.entityData.set(END, new Vector3f((float) at.x, (float) at.y, (float) at.z));
	}

	/** Whether it is burning blue. */
	public boolean isSoul() {
		return this.entityData.get(SOUL);
	}

	public void setSoul(boolean soul) {
		this.entityData.set(SOUL, soul);
	}

	public void last(int ticks) {
		this.life = ticks;
	}

	public boolean isLive() {
		return isAlive() && stage() == LIVE;
	}

	private void finish() {
		setStage(ENDING);
	}

	private void show(Vec3 at, Vec3 dir) {
		Arcana.show((ServerLevel) level(), spell(), this, at, dir);
	}

	@Override
	protected boolean slowable() {
		return spell() == Spell.BAD_PENNY;
	}

	@Override
	public void purge() {
		if (spell() != Spell.FIRE_EATER) {
			finish();
		}
	}

	/** A wind or a wave has gone over it. */
	public void blown() {
		if (spell() == Spell.SALT_CIRCLE || spell() == Spell.LAST_CANDLE) {
			snuff();
		}
	}

	private void snuff() {
		show(position().add(0, 0.5, 0), new Vec3(ERUPTED, 0, 0));
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.FIZZLE, 1.4F, 0.8F);
		finish();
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
			case FIRE_EATER -> beam(level, owner);
			case SALT_CIRCLE -> salt(level, owner);
			case LAST_CANDLE -> candle(level, owner);
			case WINGS_OF_WAX -> wings(level, owner);
			case BAD_PENNY -> penny(level, owner);
			case TRUE_NAME -> {
				LivingEntity held = getTarget();
				if (held == null || !held.isAlive() || this.tickCount > this.life) {
					finish();
				} else {
					setPos(held.position());
				}
			}
			default -> finish();
		}
	}

	// ------------------------------------------------------------------ Fire Eater

	private void beam(ServerLevel level, LivingEntity owner) {
		this.embers.removeIf(ember -> {
			if (ember.due > this.tickCount) {
				return false;
			}
			erupt(level, owner, ember.at);
			return true;
		});
		CasterState state = SpellEngine.state(owner);
		if (stage() == AFTER) {
			if (this.embers.isEmpty()) {
				finish();
			}
			return;
		}
		if (state.casting != Spell.FIRE_EATER || state.inRecovery()) {
			setStage(AFTER);
			return;
		}
		// It weighs something. It can be dragged round after someone, but not flicked.
		Vec3 look = owner.getLookAngle();
		double angle = Math.toDegrees(Math.acos(Math.clamp(this.direction.dot(look), -1, 1)));
		if (angle > 0.01) {
			this.direction = this.direction.lerp(look, Math.min(1, TURN / angle)).normalize();
		}
		Vec3 from = owner.getEyePosition().add(this.direction.scale(0.35)).subtract(0, 0.16, 0);
		setPos(from);
		flopfleee.projectmagus.magic.Damnation.scald(owner, this.tickCount);
		double range = Math.min(flopfleee.projectmagus.magic.Damnation.beamReach(owner), this.tickCount * 12);
		double reach = 0;
		boolean inside = false;
		for (; reach < range; reach += 0.5) {
			Vec3 at = from.add(this.direction.scale(reach));
			BlockPos pos = BlockPos.containing(at);
			BlockState block = level.getBlockState(pos);
			boolean solid = !block.getCollisionShape(level, pos).isEmpty();
			if (solid && block.getDestroySpeed(level, pos) < 0) {
				break; // the bottom of the world is the one thing it doesn't cut
			}
			if (solid && !inside && this.sown < 22 && this.embers.stream().noneMatch(e -> e.at.distanceTo(at) < 2.4)) {
				this.embers.add(new Ember(at, this.tickCount + FUSE));
				this.sown++;
			}
			inside = solid;
		}
		Vec3 to = from.add(this.direction.scale(reach));
		if (flopfleee.projectmagus.magic.Clash.beamMeets(owner, from, to)) {
			setStage(AFTER);
			return;
		}
		setEnd(to);
		Rubble.slice(owner, from, this.direction, reach);
		AABB path = new AABB(from, to).inflate(2);
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, path, e -> e.getOwner() != owner && !(e instanceof PropEntity other && other.spell() == Spell.FIRE_EATER) && e.getBoundingBox().inflate(0.4).clip(from, to).isPresent())) {
			magic.purge(); // walls, shields, stars: all of it
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, path, e -> SpellEngine.canHarm(owner, e) && e.getBoundingBox().inflate(0.35).clip(from, to).isPresent())) {
			if (this.tickCount - this.touched.getOrDefault(victim.getId(), -99) < 5) {
				continue;
			}
			this.touched.put(victim.getId(), this.tickCount);
			if (SpellEngine.strike(owner, victim, owner, "fire_eater", isSoul() ? 4.2F : 3.5F, this.direction.multiply(1, 0, 1).scale(0.3))) {
				SpellEngine.stagger(victim, 7);
				victim.igniteForSeconds(4);
			}
		}
	}

	private void erupt(ServerLevel level, LivingEntity owner, Vec3 at) {
		show(at, new Vec3(ERUPTED, isSoul() ? 1 : 0, 0));
		MagusSounds.play(level, at, MagusSounds.DIVE_IMPACT, 1.4F, 0.8F + level.getRandom().nextFloat() * 0.3F);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(2.4), e -> SpellEngine.canHarm(owner, e) && e.getBoundingBox().getCenter().distanceTo(at) < 2.9)) {
			if (this.tickCount - this.touched.getOrDefault(victim.getId(), -99) < 5) {
				continue;
			}
			this.touched.put(victim.getId(), this.tickCount);
			if (SpellEngine.strike(owner, victim, this, "fire_eater", 3, new Vec3(0, 0.45, 0))) {
				SpellEngine.stagger(victim, 8);
			}
		}
		Rubble.crater(owner, at, 2.1, 0.45);
		Rubble.scorch(owner, at.add(0, 0.6, 0), 2.4, 2);
	}

	// ------------------------------------------------------------------ Salt Circle

	public boolean around(Vec3 point) {
		return point.subtract(position()).horizontalDistance() < SALT_RADIUS && Math.abs(point.y - getY()) < 3.5;
	}

	/** Shoves out everyone who was already standing in it. */
	public void repel() {
		LivingEntity owner = getOwner();
		for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(SALT_RADIUS, 2, SALT_RADIUS), e -> SpellEngine.canHarm(owner, e) && around(e.position()))) {
			push(victim, 0.95);
		}
	}

	private void push(LivingEntity victim, double strength) {
		Vec3 out = victim.position().subtract(position()).multiply(1, 0, 1);
		SpellEngine.impulse(victim, (out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize()).scale(strength).add(0, 0.25, 0));
	}

	private void salt(ServerLevel level, LivingEntity owner) {
		if (this.tickCount > SALT_TIME) {
			finish();
			return;
		}
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, new AABB(position(), position()).inflate(SALT_RADIUS + 3, 4, SALT_RADIUS + 3), e -> e.slowable() && e.getOwner() != null && SpellEngine.canHarm(e.getOwner(), owner))) {
			// Anything thrown breaks on the line, not on whoever is standing in the middle.
			Vec3 next = magic.position().scale(2).subtract(magic.xOld, magic.yOld, magic.zOld);
			if ((around(magic.position()) || around(next)) && hold(magic.position(), 3)) {
				magic.purge();
			}
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(SALT_RADIUS + 0.4, 2, SALT_RADIUS + 0.4), e -> SpellEngine.canHarm(owner, e))) {
			if (!around(victim.position())) {
				continue;
			}
			if (victim instanceof Enemy) {
				// Things from the dark can't put a foot on it.
				push(victim, 0.55);
				if (this.tickCount - this.touched.getOrDefault(victim.getId(), -99) > 15) {
					this.touched.put(victim.getId(), this.tickCount);
					SpellEngine.strike(owner, victim, this, "salt_circle", 2, Vec3.ZERO);
					hold(victim.position(), 0.5F);
				}
			} else if (this.tickCount > 14 && victim.onGround()) {
				snuff(); // a person can, and it scuffs
				return;
			}
		}
	}

	/** Stops something from outside. @return whether there was enough salt left to */
	public boolean hold(Vec3 from, float amount) {
		if (!isLive() || power() <= 0) {
			return false;
		}
		setPower(power() - amount);
		Vec3 out = from.subtract(position()).multiply(1, 0, 1).normalize();
		show(position().add(out.scale(SALT_RADIUS)).add(0, 1, 0), out.scale(0.1));
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.of(Spell.SALT_CIRCLE, true), 1.2F, 0.95F + level().getRandom().nextFloat() * 0.1F);
		if (power() <= 0) {
			finish();
		}
		return true;
	}

	// ------------------------------------------------------------------ Last Candle

	private void candle(ServerLevel level, LivingEntity owner) {
		if (this.tickCount > CANDLE_TIME) {
			finish();
			return;
		}
		for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.8), e -> SpellEngine.canHarm(owner, e))) {
			if (this.tickCount > 6) {
				snuff();
				SpellEngine.stagger(owner, 18); // and they feel it go out
				return;
			}
		}
	}

	/** Burns down instead of its owner. @return whether it was still lit */
	public boolean burn(float amount) {
		if (!isLive()) {
			return false;
		}
		setPower(power() - amount);
		LivingEntity owner = getOwner();
		show(position().add(0, 0.8, 0), owner.getBoundingBox().getCenter().subtract(position().add(0, 0.8, 0)).normalize().scale(0.1));
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.of(Spell.LAST_CANDLE, true), 1.2F, 0.8F + 0.4F * power() / WAX);
		if (power() <= 0) {
			finish();
		}
		return true;
	}

	// ------------------------------------------------------------------ Wings of Wax

	private void wings(ServerLevel level, LivingEntity owner) {
		setPos(owner.position());
		setYRot(owner.getYRot());
		CasterState state = SpellEngine.state(owner);
		boolean hot = owner.isOnFire() || owner.getY() > this.floor + CEILING;
		if (hot || owner.getHealth() < this.health - 0.5F) {
			// Too near the sun, or too near somebody else.
			show(position().add(0, 1.2, 0), new Vec3(ERUPTED, 0, 0));
			MagusSounds.play(level, position(), MagusSounds.FIZZLE, 1.5F, 0.6F);
			state.featherFall = 0;
			SpellEngine.impulse(owner, new Vec3(0, -0.5, 0));
			finish();
			return;
		}
		this.health = owner.getHealth();
		state.featherFall = Math.max(state.featherFall, 40);
		if (this.tickCount > FLIGHT || this.tickCount > 12 && (owner.onGround() || owner.isShiftKeyDown() || owner.isInWater())) {
			finish();
			return;
		}
		if (this.tickCount > 7 && state.stagger <= 0 && state.rooted <= 0 && state.casting != Spell.FIRE_EATER) {
			Vec3 want = owner.getLookAngle().scale(0.72);
			SpellEngine.impulse(owner, owner.getDeltaMovement().lerp(want, 0.35));
		}
	}

	// ------------------------------------------------------------------ Bad Penny

	private void penny(ServerLevel level, LivingEntity owner) {
		Vec3 from = position();
		if (this.tickCount > 60 || this.travelled > 70) {
			turnUp(owner);
			return;
		}
		Vec3 to = from.add(this.direction.scale(COIN_SPEED));
		BlockHitResult wallHit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (wallHit.getType() != HitResult.Type.MISS) {
			to = wallHit.getLocation();
		}
		SkullWallEntity bones = Wards.wallBetween(level, from, to, owner);
		if (bones != null) {
			bones.absorb(to, 1);
			turnUp(owner);
			return;
		}
		Vec3 end = to;
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), e -> SpellEngine.canHarm(owner, e) && e.getBoundingBox().inflate(0.35).clip(from, end).isPresent())) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, from);
				setOwner(victim);
				this.direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				return;
			}
			int bounces = (int) power();
			if (SpellEngine.strike(owner, victim, this, "bad_penny", 3 + 2 * bounces, this.direction.multiply(1, 0, 1).scale(0.15).add(0, bounces > 1 ? 0.3 : 0.05, 0))) {
				SpellEngine.stagger(victim, 7 + 2 * bounces);
				this.struck = true;
			}
			show(victim.getBoundingBox().getCenter(), new Vec3(0, 0, bounces + 1));
			MagusSounds.play(level, from, MagusSounds.of(Spell.BAD_PENNY, true), 1.3F, 1 + 0.12F * bounces);
			if (this.struck) {
				finish();
			} else {
				turnUp(owner);
			}
			return;
		}
		this.travelled += to.distanceTo(from);
		if (wallHit.getType() == HitResult.Type.MISS) {
			setPos(to);
			return;
		}
		if (power() >= BOUNCES) {
			turnUp(owner);
			return;
		}
		// Off the wall, and if it can see somebody from here, towards them.
		setPower(power() + 1);
		Direction face = wallHit.getDirection();
		Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
		Vec3 off = to.add(normal.scale(0.2));
		setPos(off);
		Vec3 glance = this.direction.subtract(normal.scale(2 * this.direction.dot(normal)));
		this.direction = glance.normalize();
		double best = 26;
		for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(off, off).inflate(best), e -> SpellEngine.canHarm(owner, e))) {
			Vec3 way = foe.getBoundingBox().getCenter().subtract(off);
			if (way.length() < best && way.dot(normal) > 0 && level.clip(new ClipContext(off, foe.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) {
				best = way.length();
				this.direction = way.normalize();
			}
		}
		show(off, new Vec3(0, 0, -power()));
		MagusSounds.play(level, off, MagusSounds.of(Spell.BAD_PENNY, true), 1.1F, 1.1F + 0.14F * power());
	}

	/** If it hit nobody, it comes back to whoever threw it. */
	private void turnUp(LivingEntity owner) {
		if (owner instanceof ServerPlayer player && !player.hasInfiniteMaterials() && !SpellEngine.state(player).inArena) {
			ItemStack coin = new ItemStack(Items.GOLD_NUGGET);
			if (!player.getInventory().add(coin)) {
				player.spawnAtLocation(player.level(), coin);
			}
		}
		finish();
	}
}
