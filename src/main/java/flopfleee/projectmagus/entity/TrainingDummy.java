package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellEngine;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Something to practise on. It is an ordinary mob with nothing in its head: it falls, slides, burns and gets thrown
 * about like any other, but its health is topped up after every hit. What the last combo did is written over its head.
 */
public class TrainingDummy extends Mob {
	/** This long without a hit ends the combo, as it does on the player's own counter. */
	public static final int COMBO_ENDS = 40;
	private static final double HEALTH = 1000;

	private int hits;
	private float damage;
	private int sinceHit = COMBO_ENDS;
	/** Ticks since the last hit in which it could have acted, and the most there have been between two hits. */
	private int free;
	private int gap;

	/** Client only: when it was last hit, and how far over it has tumbled, for the renderer. */
	public int struckAt = -100;
	public float tumble;
	public float tumbleBefore;
	private int lastHurtTime;

	public TrainingDummy(EntityType<? extends TrainingDummy> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder attributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH);
	}

	public int hits() {
		return hits;
	}

	public float damage() {
		return damage;
	}

	/** The longest it could have acted for between two hits of the combo, in ticks. Zero means there was no way out. */
	public int gap() {
		return gap;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount); // /kill still works
		}
		float before = getHealth();
		boolean hurt = super.hurtServer(level, source, Math.min(amount, (float) HEALTH - 1));
		float taken = before - getHealth();
		if (taken > 0) {
			count(taken, source.getEntity() != null);
			setHealth(getMaxHealth());
		}
		return hurt;
	}

	/** Landings and burns add to the total, but only hits from someone count as hits or keep the combo going. */
	private void count(float taken, boolean attacked) {
		if (sinceHit < COMBO_ENDS && !attacked) {
			damage += taken;
			label();
			return;
		}
		if (sinceHit >= COMBO_ENDS) {
			hits = 0;
			damage = 0;
			gap = 0;
		} else {
			gap = Math.max(gap, free);
		}
		hits++;
		damage += taken;
		sinceHit = 0;
		free = 0;
		label();
	}

	private void label() {
		MutableComponent text = Component.translatable(hits == 1 ? "entity.projectmagus.training_dummy.hit" : "entity.projectmagus.training_dummy.combo", String.format(Locale.ROOT, "%.1f", damage), hits);
		if (hits > 1) {
			text.append(" ").append(gap == 0 ? Component.translatable("entity.projectmagus.training_dummy.true").withStyle(ChatFormatting.GREEN)
					: Component.translatable("entity.projectmagus.training_dummy.gap", gap).withStyle(gap <= 4 ? ChatFormatting.YELLOW : ChatFormatting.RED));
		}
		setCustomName(text);
		setCustomNameVisible(true);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (hurtTime > lastHurtTime) {
				struckAt = tickCount;
			}
			lastHurtTime = hurtTime;
			tumbleBefore = tumble;
			tumble = Mth.lerp(0.25F, tumble, onGround() || isInWater() ? 0 : 1);
			return;
		}
		if (sinceHit < COMBO_ENDS) {
			sinceHit++;
			CasterState state = SpellEngine.state(this);
			if (state.stagger <= 0 && state.frozen <= 0) {
				free++;
			}
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!player.isSecondaryUseActive() || !player.getItemInHand(hand).isEmpty() || !player.mayBuild()) {
			return super.mobInteract(player, hand);
		}
		if (level() instanceof ServerLevel) {
			if (!player.hasInfiniteMaterials()) {
				player.getInventory().placeItemBackInInventory(new ItemStack(MagusItems.TRAINING_DUMMY), net.minecraft.util.Prediction.SERVER_ONLY);
			}
			playSound(SoundEvents.ARMOR_STAND_BREAK, 0.8F, 1);
			discard();
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void onBelowWorld() {
		discard();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return true; // tie it to a fence and it can't be knocked far
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.ARMOR_STAND_HIT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ARMOR_STAND_BREAK;
	}
}
