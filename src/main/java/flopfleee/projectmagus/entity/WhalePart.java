package flopfleee.projectmagus.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One length of a {@link WhaleEntity}. Hitting it is the same as hitting the whale, and it is solid enough to stand on. */
public class WhalePart extends LivingEntity {
	private static final EntityDataAccessor<Integer> WHALE = SynchedEntityData.defineId(WhalePart.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PLACE = SynchedEntityData.defineId(WhalePart.class, EntityDataSerializers.INT);
	/** How big each length is, next to the biggest. */
	public static final float[] SIZE = {1, 1, 0.9F, 0.76F, 0.6F, 0.5F};
	private WhaleEntity whale;
	/** Where it was last tick, to carry people along by. */
	private Vec3 was;

	public WhalePart(EntityType<? extends WhalePart> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return createLivingAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(WHALE, 0);
		builder.define(PLACE, 0);
	}

	void join(WhaleEntity whale, int place) {
		this.whale = whale;
		entityData.set(WHALE, whale.getId());
		entityData.set(PLACE, place);
		refreshDimensions();
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (PLACE.equals(accessor)) {
			refreshDimensions();
		}
	}

	public int place() {
		return Mth.clamp(entityData.get(PLACE), 0, SIZE.length - 1);
	}

	public @Nullable WhaleEntity whale() {
		return whale != null ? whale : level().getEntity(entityData.get(WHALE)) instanceof WhaleEntity found ? found : null;
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		return super.getDefaultDimensions(pose).scale(SIZE[place()]);
	}

	void go(Vec3 at, Vec3 ahead) {
		Vec3 way = ahead.subtract(at);
		setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
		setXRot((float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
		yBodyRot = yHeadRot = getYRot();
		setPos(at);
		needsSync = true;
	}

	@Override
	public void tick() {
		super.tick();
		noPhysics = true;
		if (!level().isClientSide()) {
			if (whale == null || whale.isRemoved()) {
				discard();
				return;
			}
			// As far as the server can see, anybody standing on this is standing on nothing at all.
			AABB top = getBoundingBox();
			for (net.minecraft.server.level.ServerPlayer rider : level().getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, new AABB(top.minX, top.maxY - 1.5, top.minZ, top.maxX, top.maxY + 2, top.maxZ).inflate(1, 0, 1))) {
				rider.connection.resetFlyingTicks();
				rider.resetFallDistance();
			}
			return;
		}
		Vec3 now = position();
		if (was != null && now.distanceToSqr(was) < 9) {
			carry(now.subtract(was));
		}
		was = now;
	}

	/** Only ever this side's own player, since it is their own game that knows where they are. */
	private void carry(Vec3 by) {
		AABB top = getBoundingBox();
		AABB back = new AABB(top.minX, top.maxY - 0.9, top.minZ, top.maxX, top.maxY + 0.75, top.maxZ);
		for (Player player : level().getEntitiesOfClass(Player.class, back, p -> p.isLocalPlayer() && !p.getAbilities().flying && !p.isPassenger())) {
			if (player.getY() < top.maxY - 0.9 || player.getDeltaMovement().y > 0.1) {
				continue;
			}
			double up = top.maxY - player.getY();
			player.setPos(player.getX() + by.x, player.getY() + (up > -0.3 ? up : by.y), player.getZ() + by.z);
			if (player.getDeltaMovement().y < 0) {
				player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0, 1));
			}
			player.setOnGround(true);
			player.resetFallDistance();
		}
	}

	@Override
	public boolean canBeCollidedWith(@Nullable Entity other) {
		// Only the player's own game knows exactly where this is under them, so it is the only one that gets to say.
		return level().isClientSide() && other instanceof Player && isAlive() && whale() != null && whale().stage() != WhaleEntity.DIVING;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (whale == null || source.getEntity() == whale) {
			return false;
		}
		boolean hurt = whale.hurtServer(level, source, amount);
		if (hurt) {
			level.broadcastDamageEvent(this, source);
			hurtTime = hurtDuration = 10;
		}
		return hurt;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {
	}

	@Override
	public net.minecraft.world.entity.HumanoidArm getMainArm() {
		return net.minecraft.world.entity.HumanoidArm.RIGHT;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 260 * 260;
	}
}
