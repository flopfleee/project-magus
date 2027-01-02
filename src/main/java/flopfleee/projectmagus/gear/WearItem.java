package flopfleee.projectmagus.gear;

import flopfleee.projectmagus.item.Lore;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/** One of the things in {@link Wear}. No two of them have been looked after equally well, and nobody knows until they pick it up. */
public class WearItem extends Item {
	/** Before anybody has had a proper look at it. */
	public static final float UNSEEN = -1;
	public final Wear wear;

	public WearItem(Wear wear, Properties properties) {
		super(properties);
		this.wear = wear;
	}

	/** Mostly sound, sometimes fine, and now and then something to tell people about. */
	public static float roll(RandomSource random) {
		return Math.min(100, 50 + 50 * (float) Math.pow(random.nextFloat(), 1.7));
	}

	public static ItemStack found(ItemStack stack, RandomSource random) {
		Made made = Made.of(stack);
		if (made != null && made.quality() < 0) {
			stack.set(Made.TYPE, new Made(made.piece(), made.level(), roll(random)));
		}
		return stack;
	}

	/** One of these, as somebody has just found it. */
	public static ItemStack of(Wear wear, RandomSource random) {
		return found(new ItemStack(flopfleee.projectmagus.item.MagusItems.WEAR.get(wear)), random);
	}

	/** One piece of a suit, and it's pot luck which. */
	public static ItemStack of(Suit suit, RandomSource random) {
		return of(suit.pieces().get(random.nextInt(suit.pieces().size())), random);
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
		found(stack, level.getRandom());
	}

	@Override
	public Component getName(ItemStack stack) {
		Made made = Made.of(stack);
		Component name = super.getName(stack);
		if (made == null || made.quality() < 0) {
			return name;
		}
		Component full = Component.translatable("item.projectmagus.made", made.grade().title(), name).withColor(made.grade().colour);
		return made.level() == 0 ? full : Component.empty().append(full).append(Component.literal(" +" + made.level()).withColor(0xFFD080));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Made made = Made.of(stack);
		if (made == null) {
			return;
		}
		Gear.Stats stats = wear.stats(made.worth());
		GearItem.line(lines, "power", stats.power(), true);
		GearItem.line(lines, "ward", stats.ward(), true);
		GearItem.line(lines, "mana", stats.mana(), false);
		GearItem.line(lines, "haste", stats.haste(), true);
		GearItem.line(lines, "poise", stats.poise(), true);
		Lore.add(lines, wear.does(), ChatFormatting.LIGHT_PURPLE);
		if (wear.suit != null) {
			lines.accept(wear.suit.title());
			for (boolean all : new boolean[] {false, true}) {
				Lore.add(lines, Component.translatable("item.projectmagus.suit." + (all ? "four" : "two"), wear.suit.does(all)), ChatFormatting.GRAY);
			}
		}
		lines.accept(Component.translatable("item.projectmagus.wear." + (made.level() < Made.MOST ? "improve" : "most")).withStyle(ChatFormatting.DARK_GRAY));
		lines.accept(Component.translatable("item.projectmagus.made.people").withStyle(ChatFormatting.DARK_GRAY));
	}
}
