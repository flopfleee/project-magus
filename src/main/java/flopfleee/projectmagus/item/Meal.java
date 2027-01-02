package flopfleee.projectmagus.item;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellEngine;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A proper dinner. Each one is good for something for a good while, and nobody has room for two. */
public enum Meal {
	/** Hart, off the fire. */
	VENISON(8, 0.9F, 8, 0xC86A50),
	/** Kilnback, which comes already cooked. */
	STEAK(9, 0.8F, 6, 0xFF8A3C),
	/** Out of moonpetals. */
	TEA(2, 0.4F, 5, 0x9CB8FF),
	/** The Hushed make them, and would rather that you didn't say so. */
	CAKE(5, 0.5F, 5, 0xE8C878),
	/** Duskcaps. */
	SOUP(7, 0.7F, 6, 0x8A78C8),
	/** Baked in the slag, skin and all. */
	POTATO(6, 0.8F, 6, 0xD8A860),
	/** Whale. It isn't entirely meat. */
	STARMEAT(10, 1, 6, 0x9A7CFF),
	/** Nobody at the market will say what's in it, and everybody has an opinion. */
	PIE(9, 0.8F, 8, 0xD89848),
	/** Out of a paper bag, standing up. */
	CHESTNUTS(4, 0.6F, 5, 0x9A5A30),
	/** Hot, with something in it. */
	CIDER(3, 0.4F, 6, 0xE8A838),
	/** It came out of the oven a second ago. It always did. */
	BUN(6, 0.7F, 8, 0xE8B070),
	/** Served at the same dinner for as long as there has been a dinner. */
	BROTH(8, 0.8F, 8, 0xE0C890);

	public static final Meal[] ALL = values();
	public final int food, minutes, colour;
	public final float filling;
	public final Holder<MobEffect> effect;

	Meal(int food, float filling, int minutes, int colour) {
		this.food = food;
		this.filling = filling;
		this.minutes = minutes;
		this.colour = colour;
		MobEffect made = new MobEffect(MobEffectCategory.BENEFICIAL, colour) {
		};
		switch (name()) {
			case "VENISON" -> made.addAttributeModifier(Attributes.MAX_HEALTH, ProjectMagus.id("meal_venison"), 4, AttributeModifier.Operation.ADD_VALUE);
			case "CAKE" -> made.addAttributeModifier(Attributes.MOVEMENT_SPEED, ProjectMagus.id("meal_cake"), 0.1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			case "STARMEAT" -> made.addAttributeModifier(Attributes.GRAVITY, ProjectMagus.id("meal_starmeat"), -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
					.addAttributeModifier(Attributes.SAFE_FALL_DISTANCE, ProjectMagus.id("meal_starmeat"), 6, AttributeModifier.Operation.ADD_VALUE);
			case "PIE" -> made.addAttributeModifier(Attributes.ARMOR, ProjectMagus.id("meal_pie"), 4, AttributeModifier.Operation.ADD_VALUE);
			case "CHESTNUTS" -> made.addAttributeModifier(Attributes.ATTACK_SPEED, ProjectMagus.id("meal_chestnuts"), 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			case "CIDER" -> made.addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, ProjectMagus.id("meal_cider"), 0.35, AttributeModifier.Operation.ADD_VALUE);
			case "BUN" -> made.addAttributeModifier(Attributes.ATTACK_DAMAGE, ProjectMagus.id("meal_bun"), 2, AttributeModifier.Operation.ADD_VALUE);
			case "BROTH" -> made.addAttributeModifier(Attributes.ARMOR_TOUGHNESS, ProjectMagus.id("meal_broth"), 4, AttributeModifier.Operation.ADD_VALUE);
			default -> {
			}
		}
		effect = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ProjectMagus.id("meal_" + id()), made);
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public FoodProperties properties() {
		FoodProperties.Builder food = new FoodProperties.Builder().nutrition(this.food).saturationModifier(filling);
		return food.alwaysEdible().build();
	}

	/** Whether somebody has that one inside them, somewhere that it counts. */
	public static boolean has(LivingEntity entity, Meal meal) {
		if (!entity.hasEffect(meal.effect)) {
			return false;
		}
		CasterState state = SpellEngine.peek(entity);
		return state == null || !state.inArena;
	}

	/** Whether their hands are still on fire, from the oil. */
	public static boolean oiled(LivingEntity entity) {
		return entity.hasEffect(OILED);
	}

	public static final Holder<MobEffect> OILED = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, ProjectMagus.id("oiled"), new MobEffect(MobEffectCategory.BENEFICIAL, 0xFF7A24) {
	});

	public static void init() {
	}

	/** What gets eaten. */
	public static class Dish extends Item {
		public final Meal meal;

		public Dish(Meal meal, Properties properties) {
			super(properties);
			this.meal = meal;
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (!level.isClientSide()) {
				for (Meal other : ALL) {
					entity.removeEffect(other.effect);
				}
				int ticks = meal.minutes * 60 * 20;
				entity.addEffect(new MobEffectInstance(meal.effect, ticks, 0, false, false, true));
				if (meal == SOUP) {
					entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, ticks, 0, false, false, false));
				}
			}
			return super.finishUsingItem(stack, level, entity);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
			Lore.add(lines, Component.translatable("meal.projectmagus." + meal.id(), meal.minutes), ChatFormatting.BLUE);
			lines.accept(Component.translatable("meal.projectmagus.one").withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
