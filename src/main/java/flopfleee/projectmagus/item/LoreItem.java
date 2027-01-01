package flopfleee.projectmagus.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Something that isn't any use by itself, but does say what it is. */
public class LoreItem extends Item {
	public LoreItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable(getDescriptionId() + ".tooltip"), ChatFormatting.GRAY);
	}
}
