package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Anything thin that goes in a straight line: a quill, a playing card, or one of the hands off a clock. */
public class DartEntity extends MagicEntity {
	public enum Look {
		/** Somebody else's pen. */
		QUILL(0xD0403C, "quill"),
		/** Goes out, turns round, and comes home. */
		CARD(0xF4E8D0, "card"),
		HAND(0xF0D890, "clock_hand"),
		/** One that somebody put out. */
		STAR(0x9CC4FF, "aeon_star");

		public final int colour;
		public final String type;

		Look(int colour, String type) {
			this.colour = colour;
			this.type = type;
		}
	}

	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(DartEntity.class, EntityDataSerializers.INT);
	private Vec3 direction = Vec3.ZERO;
	private double speed;
	private float damage;
	private double travelled;
	private double range = 40;
	private int wait;
	private boolean back;
	private final Set<Integer> struck = new HashSet<>();

	public DartEntity(EntityType<? extends DartEntity> type, Level level) {
		super(type, level);
		trailLength = 6;
	}

	public DartEntity(ServerLevel level, LivingEntity owner, Look look, Vec3 pos, Vec3 direction, double speed, float damage, float size) {
		this(MagusEntities.DART, level);
		setup(owner, null, pos, owner.getYRot());
		entityData.set(LOOK, look.ordinal());
		this.direction = direction.normalize();
		this.speed = speed;
		this.damage = damage;
		if (look == Look.CARD) {
			range = 13;
		}
		setPower(size);
		point();
	}

	/** Hangs in the air first, so that somebody can see where it is going to go. */
	public DartEntity after(int ticks) {
		wait = ticks;
		return this;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(LOOK, 0);
	}

	public Look look() {
		return Look.values()[entityData.get(LOOK)];
	}

	private void point() {
		setYRot((float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90);
		setXRot((float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance())));
	}

	@Override
	protected boolean slowable() {
		return true;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || !owner.isAlive()) {
			discard();
			return;
		}
		if (wait-- > 0) {
			return;
		}
		if (travelled > range) {
			if (look() != Look.CARD || back) {
				discard();
				return;
			}
			back = true;
			travelled = -12;
			struck.clear();
		}
		if (back) {
			Vec3 home = owner.getBoundingBox().getCenter().subtract(position());
			if (home.length() < speed + 0.6) {
				discard();
				return;
			}
			direction = home.normalize();
			point();
		}
		Vec3 from = position(), to = from.add(direction.scale(speed));
		travelled += speed;
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 5);
			burst(level, to);
			return;
		}
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();
		boolean mob = owner instanceof Monster;
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(end.subtract(from)).inflate(0.2 + 0.12 * power()), e -> e != owner && !struck.contains(e.getId()) && SpellEngine.canHarm(owner, e) && !(mob && !(owner instanceof HourMob one && one.fair(e)) && (e instanceof Monster || e instanceof Stallkeeper || e instanceof PackSnail || e instanceof Courtier || e instanceof Mayfly)) && !(owner instanceof net.minecraft.world.entity.player.Player && (e instanceof Stallkeeper || e instanceof Courtier)))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, victim.getEyePosition());
				setOwner(victim);
				direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				damage += 4;
				travelled = 0;
				back = false;
				struck.clear();
				point();
				return;
			}
			struck.add(victim.getId());
			boolean person = !mob && victim instanceof net.minecraft.world.entity.player.Player;
			SpellEngine.strike(owner, victim, this, look().type, person ? damage * 0.25F : damage, direction.multiply(1, 0, 1).scale(0.3).add(0, 0.12, 0));
			if (look() == Look.CARD) {
				MagusSounds.play(level, victim.position(), MagusSounds.CARD_FLIP, 1, 1.3F);
				continue; // straight through, and on to the next one
			}
			burst(level, victim.getBoundingBox().getCenter());
			return;
		}
		if (block.getType() != HitResult.Type.MISS && !back) {
			if (look() == Look.CARD) {
				back = true;
				travelled = -12;
				struck.clear();
				return;
			}
			burst(level, end);
			return;
		}
		setPos(to);
	}

	private void burst(ServerLevel level, Vec3 at) {
		if (look() == Look.STAR) {
			MagusNetworking.effect(level, FxKind.STAIR, null, at, direction, 23);
			MagusSounds.play(level, at, MagusSounds.QUILL_HIT, 0.8F, 1.6F);
			discard();
			return;
		}
		MagusNetworking.effect(level, FxKind.CROSSING, null, at, direction, 1 + look().ordinal());
		MagusSounds.play(level, at, look() == Look.HAND ? MagusSounds.CLOCK_TICK : MagusSounds.QUILL_HIT, 1, 0.9F + random.nextFloat() * 0.2F);
		discard();
	}
}
