package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.realm.Realms;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** It was only ever going to live for a day, and it has been the same day for as long as anybody can remember. It's made of what it hasn't used. */
public class Mayfly extends PathfinderMob {
	private Vec3 home;
	private Vec3 to = Vec3.ZERO;
	// Client only.
	public float lived;

	public Mayfly(EntityType<? extends Mayfly> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 2);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (Hour.running(level())) {
				lived++;
			}
			return;
		}
		if (home == null) {
			home = position().add(0, 1.2, 0);
			to = home;
			setPos(home);
		}
		if (!Hour.running(level())) {
			setDeltaMovement(Vec3.ZERO);
			return;
		}
		if (tickCount % 24 == 0 || position().distanceToSqr(to) < 0.3) {
			to = home.add(random.triangle(0, 5), random.nextDouble() * 2.4, random.triangle(0, 5));
		}
		// People aren't as quick as they think that they are, while it's going.
		Player near = level().getNearestPlayer(this, 3.2);
		if (near != null) {
			to = position().add(position().subtract(near.position()).multiply(1, 0, 1).normalize().scale(3)).add(0, 0.6, 0);
		}
		Vec3 way = to.subtract(position());
		setDeltaMovement(getDeltaMovement().scale(0.8).add(way.normalize().scale(near != null ? 0.07 : 0.022)));
		setYRot((float) Math.toDegrees(Math.atan2(getDeltaMovement().z, getDeltaMovement().x)) - 90);
		setYBodyRot(getYRot());
	}

	@Override
	public void travel(Vec3 input) {
		if (Hour.running(level())) {
			move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
		}
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState on, net.minecraft.core.BlockPos pos) {
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer catcher && isAlive()) {
			ServerLevel level = catcher.level();
			Realms.give(catcher, new ItemStack(MagusItems.SPARE_SECOND));
			MagusNetworking.effect(level, FxKind.HOUR, null, position(), Vec3.ZERO, 11);
			MagusSounds.play(level, position(), MagusSounds.CLOCK_TICK, 1, 1.6F);
			discard();
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		if (byPlayer && random.nextBoolean()) {
			spawnAtLocation(level, new ItemStack(MagusItems.SPARE_SECOND));
		}
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return !hasCustomName() && !isPersistenceRequired();
	}
}
