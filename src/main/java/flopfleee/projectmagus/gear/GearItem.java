package flopfleee.projectmagus.gear;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Something made at the Forge. What it is called depends on how well it was done. */
public class GearItem extends Item {
	public final Piece piece;

	public GearItem(Piece piece, Properties properties) {
		super(properties);
		this.piece = piece;
	}

	@Override
	public Component getName(ItemStack stack) {
		Made made = Made.of(stack);
		Component name = super.getName(stack);
		if (made == null) {
			return name;
		}
		if (stack.is(flopfleee.projectmagus.item.MagusItems.FIRST_HAND)) {
			return name.copy().withColor(0xFFB040); // there is only the one, and it was never graded
		}
		Component full = Component.translatable("item.projectmagus.made", made.grade().title(), name).withColor(made.grade().colour);
		return made.level() == 0 ? full : Component.empty().append(full).append(Component.literal(" +" + made.level()).withColor(0xFFD080));
	}

	private static void line(Consumer<Component> lines, String stat, float value, boolean share) {
		if (value > 0) {
			lines.accept(Component.translatable("stat.projectmagus." + stat, share ? String.format(java.util.Locale.ROOT, "%.1f%%", value * 100) : String.valueOf(Math.round(value))).withColor(0xFFC070));
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Made made = Made.of(stack);
		if (made == null) {
			return;
		}
		Gear.Stats stats = Gear.of(made);
		line(lines, "power", stats.power(), true);
		line(lines, "ward", stats.ward(), true);
		line(lines, "mana", stats.mana(), false);
		line(lines, "haste", stats.haste(), true);
		line(lines, "poise", stats.poise(), true);
		if (stack.is(flopfleee.projectmagus.item.MagusItems.FIRST_HAND)) {
			flopfleee.projectmagus.item.Lore.add(lines, Component.translatable("item.projectmagus.first_hand.tooltip"), ChatFormatting.GRAY);
		}
		lines.accept(Component.translatable("item.projectmagus.made.quality", Math.round(made.quality())).withStyle(ChatFormatting.DARK_GRAY));
		lines.accept(Component.translatable("set.projectmagus.kilnsteel").withColor(0xFF8A3C));
		flopfleee.projectmagus.item.Lore.add(lines, Component.translatable("set.projectmagus.kilnsteel.desc"), ChatFormatting.GRAY);
		lines.accept(Component.translatable("item.projectmagus.made.people").withStyle(ChatFormatting.DARK_GRAY));
	}
}
