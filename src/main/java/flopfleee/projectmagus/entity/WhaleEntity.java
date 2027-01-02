package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A shadow whale: forty blocks of night sky that has come loose, and goes about by itself. This is the head of one, and does
 * all of the thinking. The rest of it follows along behind as {@link WhalePart}s, each going exactly where the one in front went.
 * They don't mind anybody, and you can stand on their backs, until somebody hurts one.
 */
public class WhaleEntity extends Mob {
	public static final int DRIFTING = 0, CIRCLING = 1, WARNING = 2, DIVING = 3, CALLING = 4, SINKING = 5;
	private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(WhaleEntity.class, EntityDataSerializers.INT);
	/** How far behind the head each part of it is, in blocks. */
	public static final float[] BEHIND = {5.6F, 10.4F, 15, 19.4F, 23.8F, 28.2F};
	private static final int PARTS = BEHIND.length;
	public static final int SINK = 110;
	/** How long the ground gets dark for before it arrives. */
	public static final int TELL = 34;
	private static final double LANE = 4;
	private static final int UP = 34;
	public static final double STAR = 2.6;
	public static final int FALLS = 30;

	private final List<WhalePart> parts = new ArrayList<>();
	/** Everywhere that the head has been lately, newest first, and how far it was from there to the one before. */
	private final java.util.ArrayDeque<Vec3> been = new java.util.ArrayDeque<>();
	private final Set<Integer> struck = new HashSet<>();
	private final List<Star> stars = new ArrayList<>();
	private LivingEntity angry;
	private ServerPlayer caller;
	private int calm;
	private int ticks;
	private int dives;
	private int song = 200;
	private Vec3 from, to, start, heading;
	private int down;
	private float turn;
	private double speed = 0.3;
	private LivingEntity killer;
	/** When the stage last changed, as far as this side knows. */
	public int stageSince;
	private int lastStage;

	private static final class Star {
		final Vec3 at;
		int left = FALLS;

		Star(Vec3 at) {
			this.at = at;
		}
	}

	public WhaleEntity(EntityType<? extends WhaleEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		xpReward = 90;
		turn = random.nextBoolean() ? 1 : -1;
	}

	public static AttributeSupplier.Builder attributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 96);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(STAGE, DRIFTING);
	}

	public int stage() {
		return entityData.get(STAGE);
	}

	private void stage(int stage) {
		entityData.set(STAGE, stage);
		ticks = 0;
		struck.clear();
	}

	public List<WhalePart> parts() {
		return parts;
	}

	// ------------------------------------------------------------------ where they come from

	/** Puts one a long way up and a good way off. @return it, or null if there was nowhere for it to go */
	public static WhaleEntity arrive(ServerLevel level, Vec3 near, double off) {
		float a = level.getRandom().nextFloat() * Mth.TWO_PI;
		Vec3 at = near.add(Mth.cos(a) * off, 0, Mth.sin(a) * off);
		WhaleEntity whale = MagusEntities.SHADOW_WHALE.create(level, EntitySpawnReason.EVENT);
		float yaw = (float) (Mth.atan2(near.z - at.z, near.x - at.x) * Mth.RAD_TO_DEG) - 90;
		whale.snapTo(at.x, Math.min(level.getMaxY() - 12, ground(level, near.x, near.z) + 44), at.z, yaw, 0);
		return level.addFreshEntity(whale) ? whale : null;
	}

	/** Somebody has let off something very bright. @return false if there is one on its way to them as it is */
	public static boolean call(ServerLevel level, ServerPlayer by) {
		WhaleEntity near = null;
		for (WhaleEntity whale : level.getEntitiesOfClass(WhaleEntity.class, by.getBoundingBox().inflate(200, 300, 200))) {
			if (whale.caller != null || whale.angry != null) {
				return false;
			}
			near = whale;
		}
		if (near == null) {
			near = arrive(level, by.position(), 70);
		}
		if (near == null) {
			return false;
		}
		near.caller = by;
		near.stage(DRIFTING);
		MagusSounds.play(level, near.position(), MagusSounds.WHALE_SONG, 6, 1);
		return true;
	}

	private static int ground(Level level, double x, double z) {
		BlockPos at = BlockPos.containing(x, 0, z);
		return level.isLoaded(at) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) : 80;
	}

	// ------------------------------------------------------------------ being one

	@Override
	public void tick() {
		super.tick();
		noPhysics = true;
		if (level().isClientSide()) {
			if (stage() != lastStage) {
				lastStage = stage();
				stageSince = tickCount;
			}
			return;
		}
		if (isAlive()) {
			follow((ServerLevel) level());
		}
	}

	/** Brings the rest of it along. */
	private void follow(ServerLevel level) {
		if (been.isEmpty()) {
			// It has always been going this way, as far as its tail is concerned.
			Vec3 back = Vec3.directionFromRotation(0, getYRot()).scale(-0.5);
			for (int i = 0; i < 90; i++) {
				been.addLast(position().add(back.scale(i)));
			}
		}
		if (been.peekFirst().distanceToSqr(position()) > 0.01) {
			been.addFirst(position());
		}
		while (been.size() > 400) {
			been.removeLast();
		}
		for (int i = parts.size(); i < PARTS; i++) {
			WhalePart part = MagusEntities.WHALE_PART.create(level, EntitySpawnReason.EVENT);
			part.join(this, i);
			Vec3 at = along(BEHIND[i]);
			part.snapTo(at.x, at.y, at.z, getYRot(), 0);
			parts.add(part);
			level.addFreshEntity(part);
		}
		Vec3 ahead = position();
		for (int i = 0; i < PARTS; i++) {
			Vec3 at = along(BEHIND[i]);
			parts.get(i).go(at, ahead);
			ahead = at;
		}
	}

	/** Somewhere on the path that it came by. */
	private Vec3 along(float back) {
		Vec3 last = null;
		double left = back;
		for (Vec3 at : been) {
			if (last != null) {
				double gap = at.distanceTo(last);
				if (gap >= left) {
					return last.lerp(at, left / Math.max(1.0E-6, gap));
				}
				left -= gap;
			}
			last = at;
		}
		return last;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		ticks++;
		for (int i = stars.size() - 1; i >= 0; i--) {
			Star star = stars.get(i);
			if (--star.left <= 0) {
				stars.remove(i);
				land(level, star.at);
			}
		}
		if (angry != null && (!angry.isAlive() || angry.level() != level || angry instanceof Player player && (player.isCreative() || player.isSpectator()) || angry.distanceToSqr(this) > 130 * 130 || ++calm > 20 * 40)) {
			angry = null;
			stage(DRIFTING);
		}
		if (angry == null && stage() != DRIFTING) {
			stage(DRIFTING);
		}
		// Not often. It is a very large noise, and there is a lot of quiet out there.
		if (angry == null && --song <= 0) {
			song = 20 * 150 + random.nextInt(20 * 150);
			MagusSounds.play(level, position(), MagusSounds.WHALE_SONG, 5, 0.9F + random.nextFloat() * 0.15F);
		}
		switch (stage()) {
			case DRIFTING -> drift(level);
			case CIRCLING -> circle(level);
			case WARNING -> {
				speed = Mth.lerp(0.1, speed, 0.55);
				swim(from, 4);
				if (ticks >= TELL) {
					stage(DIVING);
					MagusSounds.play(level, position(), MagusSounds.WHALE_DIVE, 4, 1);
				}
			}
			case DIVING -> dive(level);
			case CALLING -> call(level);
			default -> {
			}
		}
		if (tickCount % 100 == 0 && !hasCustomName() && level.players().stream().noneMatch(player -> player.distanceToSqr(this) < 230 * 230)) {
			discard();
		}
	}

	/** Heads for somewhere, no quicker to turn than something that size ought to be. */
	private void swim(Vec3 goal, float agile) {
		Vec3 way = goal.subtract(position());
		float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
		float pitch = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
		setYRot(Mth.approachDegrees(getYRot(), yaw, agile));
		setXRot(Mth.approachDegrees(getXRot(), Mth.clamp(pitch, -50, 50), agile * 0.8F));
		yBodyRot = yHeadRot = getYRot();
		Vec3 on = position().add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(speed));
		setDeltaMovement(Vec3.ZERO);
		setPos(on.x, Mth.clamp(on.y, level().getMinY() + 4, level().getMaxY() - 4), on.z);
		needsSync = true;
	}

	/** Round and round over whoever is nearest, coming down every so often to see what there is. */
	private void drift(ServerLevel level) {
		speed = Mth.lerp(0.03, speed, 0.34);
		Player near = caller != null && caller.isAlive() && caller.level() == level && ticks < 20 * 90 ? caller : level.getNearestPlayer(this, 200);
		if (near != caller) {
			caller = null;
		}
		Vec3 middle = near != null ? near.position() : position();
		double dip = 0.5 + 0.5 * Math.cos(tickCount * 0.0026);
		double up = ground(level, getX(), getZ()) + (caller != null ? 13 : Mth.lerp(dip, 20, 46));
		swim(ring(middle, caller != null ? 17 : 34, up), 1.3F);
	}

	/** The next bit of a circle round somewhere. */
	private Vec3 ring(Vec3 middle, double wide, double up) {
		Vec3 out = position().subtract(middle).multiply(1, 0, 1);
		out = out.lengthSqr() < 1 ? new Vec3(1, 0, 0) : out.normalize();
		Vec3 on = middle.add(out.yRot(0.5F * turn).scale(wide));
		return new Vec3(on.x, up, on.z);
	}

	private void circle(ServerLevel level) {
		speed = Mth.lerp(0.06, speed, 0.62);
		swim(ring(angry.position(), 24, angry.getY() + 15), 3);
		if (ticks < 50 || angry.position().subtract(position()).horizontalDistance() > 46) {
			return;
		}
		if (dives >= 2 || random.nextInt(3) == 0) {
			dives = 0;
			stage(CALLING);
			MagusSounds.play(level, position(), MagusSounds.WHALE_SONG, 5, 1.35F);
			return;
		}
		dives++;
		// From where it is to as far again on the other side of them, and the ground goes dark along all of it.
		Vec3 over = angry.position().subtract(position()).multiply(1, 0, 1).normalize();
		to = angry.position().add(0, 0.3, 0);
		from = to.subtract(over.scale(26)).add(0, 15, 0);
		stage(WARNING);
		MagusNetworking.effect(level, FxKind.GLOAM, this, angry.position().subtract(over.scale(13)), over.scale(28), 47);
		MagusSounds.play(level, angry.position(), MagusSounds.WHALE_CREAK, 3, 1);
	}

	/** Down to them from wherever it has got to, flat along the ground, and up again. All one line, so it always arrives. */
	private void dive(ServerLevel level) {
		Vec3 way = to.subtract(from).multiply(1, 0, 1).normalize();
		if (ticks == 1) {
			start = position();
			heading = Vec3.directionFromRotation(getXRot(), getYRot());
			down = Mth.clamp((int) (start.distanceTo(to) / 1.15), 18, 44);
		}
		double long_ = start.distanceTo(to);
		Vec3 on, going;
		if (ticks <= down) {
			double t = ticks / (double) down;
			on = curve(start, heading.scale(long_), to, way.scale(long_), t);
			going = on.subtract(curve(start, heading.scale(long_), to, way.scale(long_), Math.max(0, t - 0.5 / down)));
		} else {
			double t = (ticks - down) / (double) UP;
			Vec3 away = to.add(way.scale(36)).add(0, 20, 0), rise = way.scale(30).add(0, 26, 0);
			on = curve(to, way.scale(50), away, rise, t);
			going = on.subtract(curve(to, way.scale(50), away, rise, Math.max(0, t - 0.5 / UP)));
		}
		speed = Mth.clamp(on.distanceTo(position()), 0.3, 1.6);
		setPos(on);
		if (going.lengthSqr() > 1.0E-6) {
			setYRot((float) (Mth.atan2(going.z, going.x) * Mth.RAD_TO_DEG) - 90);
			setXRot((float) (-Mth.atan2(going.y, going.horizontalDistance()) * Mth.RAD_TO_DEG));
			yBodyRot = yHeadRot = getYRot();
		}
		needsSync = true;
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(LANE * 0.35, 0.4, LANE * 0.35), this::prey)) {
			if (struck.add(near.getId()) && SpellEngine.strike(this, near, this, "whale_dive", 11, way.scale(1.3).add(0, 0.8, 0))) {
				MagusNetworking.effect(level, FxKind.GLOAM, this, near.getBoundingBox().getCenter(), way, 48);
			}
		}
		if (ticks >= down + UP) {
			stage(CIRCLING);
		}
	}

	/** From one place to another, leaving and arriving in the right directions. */
	private static Vec3 curve(Vec3 a, Vec3 out, Vec3 b, Vec3 in, double t) {
		double u = t * t, v = u * t;
		return a.scale(2 * v - 3 * u + 1).add(out.scale(v - 2 * u + t)).add(b.scale(-2 * v + 3 * u)).add(in.scale(v - u));
	}

	/** It sings, and some of the sky comes off. */
	private void call(ServerLevel level) {
		speed = Mth.lerp(0.1, speed, 0.3);
		swim(ring(angry.position(), 20, angry.getY() + 17), 2);
		if (ticks > 20 && ticks < 100 && ticks % 7 == 0) {
			boolean aimed = ticks % 14 == 0;
			Vec3 at = angry.position().add(aimed ? angry.getKnownMovement().multiply(12, 0, 12) : new Vec3(random.triangle(0, 8), 0, random.triangle(0, 8)));
			BlockPos.MutableBlockPos floor = BlockPos.containing(at.x, angry.getY() + 3, at.z).mutable();
			for (int i = 0; i < 12 && !level.getBlockState(floor.below()).isSolid(); i++) {
				floor.move(0, -1, 0);
			}
			Vec3 on = new Vec3(at.x, floor.getY(), at.z);
			stars.add(new Star(on));
			MagusNetworking.effect(level, FxKind.GLOAM, this, on, position().subtract(on), 49);
		}
		if (ticks > 130) {
			stage(CIRCLING);
		}
	}

	private void land(ServerLevel level, Vec3 at) {
		MagusNetworking.effect(level, FxKind.GLOAM, this, at, Vec3.ZERO, 50);
		MagusSounds.play(level, at, MagusSounds.CRESCENT_HIT, 1.2F, 0.9F + random.nextFloat() * 0.2F);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(STAR, 2.5, STAR), this::prey)) {
			if (near.position().subtract(at).horizontalDistance() < STAR) {
				SpellEngine.strike(this, near, this, "whale_star", 7, near.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.35).add(0, 0.4, 0));
			}
		}
	}

	private boolean prey(LivingEntity who) {
		return who != this && who == angry || who instanceof Player player && !player.isCreative() && !player.isSpectator();
	}

	// ------------------------------------------------------------------ being hurt

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!isAlive()) {
			return false;
		}
		if (source.is(DamageTypeTags.IS_FALL) || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
			return false;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof LivingEntity by && by != this) {
			killer = by;
			if (isAlive() && (angry == null || angry != by && random.nextInt(4) == 0)) {
				if (angry == null) {
					stage(CIRCLING);
					dives = 0;
					MagusSounds.play(level, position(), MagusSounds.WHALE_CREAK, 5, 0.8F);
				}
				angry = by;
				caller = null;
			}
			calm = 0;
		}
		return hurt;
	}

	/** It doesn't fall so much as go out, a bit at a time, on the way down. */
	@Override
	protected void tickDeath() {
		deathTime++;
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (stage() != SINKING) {
			stage(SINKING);
			MagusSounds.play(level, position(), MagusSounds.WHALE_GONE, 6, 1);
		}
		speed = Mth.lerp(0.05, speed, 0.16);
		setXRot(Mth.approachDegrees(getXRot(), 24, 0.6F));
		Vec3 on = position().add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(speed));
		setPos(on);
		needsSync = true;
		follow(level);
		if (deathTime >= SINK) {
			MagusNetworking.effect(level, FxKind.GLOAM, this, position(), Vec3.ZERO, 51);
			discard();
		}
	}

	/** Nobody should have to go and look for it, so it all comes down to whoever did it. */
	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!(killer instanceof Player player)) {
			return;
		}
		List<ItemStack> all = new ArrayList<>(List.of(new ItemStack(MagusItems.STAR_AMBERGRIS, 3 + random.nextInt(3)), new ItemStack(MagusItems.RAW_STARMEAT, 4 + random.nextInt(4))));
		if (random.nextFloat() < 0.4F) {
			all.add(WearItem.of(Wear.STARHIDE_MANTLE, random));
		}
		if (random.nextFloat() < 0.25F) {
			all.add(WearItem.of(Wear.SHADOWSTEPS, random));
		}
		for (ItemStack stack : all) {
			var item = new net.minecraft.world.entity.item.ItemEntity(level, player.getX(), player.getY() + 2.5, player.getZ(), stack);
			item.setDeltaMovement(random.triangle(0, 0.1), 0.15, random.triangle(0, 0.1));
			level.addFreshEntity(item);
		}
		player.sendSystemMessage(Component.translatable("message.projectmagus.whale.gone").withColor(0xB0A0FF));
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide()) {
			parts.forEach(part -> part.remove(RemovalReason.DISCARDED));
			parts.clear();
		}
		super.remove(reason);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 260 * 260;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return MagusSounds.WHALE_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MagusSounds.WHALE_HURT;
	}

	@Override
	protected float getSoundVolume() {
		return 3;
	}

	/** One of them at a time, and not for long enough that anybody gets used to it. */
	public static void wander(ServerLevel level, ServerPlayer player) {
		if (Gloam.here(level) && level.getRandom().nextInt(40) == 0 && level.getEntitiesOfClass(WhaleEntity.class, player.getBoundingBox().inflate(260, 300, 260)).isEmpty()) {
			arrive(level, player.position(), 110);
		}
	}
}
