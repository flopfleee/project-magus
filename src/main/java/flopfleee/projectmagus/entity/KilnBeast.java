package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.MagusItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;

/**
 * The things in the Kiln that don't want to hurt anybody. A kilnback is the size of a cart and carries its own fire about,
 * so it is worth walking next to. Ashlings are about as big as a boot, and are off as soon as they see you.
 */
public class KilnBeast extends PathfinderMob {
	public final boolean big;

	public KilnBeast(EntityType<? extends KilnBeast> type, Level level, boolean big) {
		super(type, level);
		this.big = big;
		xpReward = big ? 5 : 2;
		setPathfindingMalus(PathType.LAVA, -1);
		setPathfindingMalus(PathType.FIRE, 0);
		if (big) {
			goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.8));
		} else {
			goalSelector.addGoal(1, new PanicGoal(this, 1.5));
			goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 9, 1.1, 1.5, player -> !player.isSpectator()));
			goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1));
		}
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10));
		goalSelector.addGoal(6, new RandomLookAroundGoal(this));
	}

	public static AttributeSupplier.Builder kilnback() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.15).add(Attributes.ARMOR, 12).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.STEP_HEIGHT, 1.1);
	}

	public static AttributeSupplier.Builder ashling() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return true;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!byPlayer) {
			return;
		}
		if (big) {
			spawnAtLocation(level, new ItemStack(MagusItems.RAW_KILNSTEEL, 2 + random.nextInt(3)));
			spawnAtLocation(level, new ItemStack(MagusItems.EVEREMBER));
			spawnAtLocation(level, new ItemStack(MagusItems.MEALS.get(flopfleee.projectmagus.item.Meal.STEAK), 2 + random.nextInt(2)));
		} else if (random.nextFloat() < 0.4F) {
			spawnAtLocation(level, new ItemStack(MagusItems.EVEREMBER));
		}
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return big ? SoundEvents.SNIFFER_IDLE : SoundEvents.STRIDER_HAPPY;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 240;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return big ? MagusSounds.METAL_HURT : SoundEvents.STRIDER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return big ? MagusSounds.METAL_GROAN : SoundEvents.STRIDER_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return big ? 0.8F : 0.4F;
	}

	@Override
	public float getVoicePitch() {
		return big ? 0.7F : 1.7F;
	}
}
