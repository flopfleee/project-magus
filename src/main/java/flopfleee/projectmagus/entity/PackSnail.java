package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.MagusItems;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** It carries the post, for the sort of thing that isn't in a hurry. Somebody set off with it some time ago. */
public class PackSnail extends PathfinderMob {
	private static final EntityDataAccessor<Integer> HIDING = SynchedEntityData.defineId(PackSnail.class, EntityDataSerializers.INT);
	private int fed = -24000;

	public PackSnail(EntityType<? extends PackSnail> type, Level level) {
		super(type, level);
		xpReward = 3;
	}

	public static AttributeSupplier.Builder attributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.11).add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(HIDING, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 1));
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(6, new RandomLookAroundGoal(this));
	}

	public int hiding() {
		return entityData.get(HIDING);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (hiding() > 0) {
			entityData.set(HIDING, hiding() - 1);
			getNavigation().stop();
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean in = hiding() > 0;
		entityData.set(HIDING, 80);
		return super.hurtServer(level, source, in ? amount * 0.3F : amount);
	}

	/** Something green, and it will find you something out of the top of the pack. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!held.is(Items.APPLE) && !held.is(Items.CARROT) && !held.is(Items.WHEAT) && !held.is(Items.SHORT_GRASS) && !held.is(Items.FERN)) {
			return super.mobInteract(player, hand);
		}
		if (player instanceof ServerPlayer giver && level() instanceof ServerLevel level) {
			if (tickCount - fed < 20 * 60 * 5) {
				giver.sendOverlayMessage(Component.translatable("hint.projectmagus.snail.full").withColor(0xE8D2A0));
				return InteractionResult.CONSUME;
			}
			fed = tickCount;
			held.consume(1, player);
			heal(10);
			spawnAtLocation(level, new ItemStack(MagusItems.PENNY, 2 + random.nextInt(4)));
			if (random.nextFloat() < 0.35F) {
				spawnAtLocation(level, new ItemStack(random.nextBoolean() ? MagusItems.ROAD_PAGE : MagusItems.SMOKE_BOMB));
			}
			MagusSounds.play(level, position(), MagusSounds.PENNY, 1, 0.8F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (byPlayer) {
			spawnAtLocation(level, new ItemStack(MagusItems.PENNY, 1 + random.nextInt(3)));
			spawnAtLocation(level, new ItemStack(Items.PAPER, 2 + random.nextInt(4)));
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return true;
	}
}
