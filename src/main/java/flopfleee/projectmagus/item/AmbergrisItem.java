package flopfleee.projectmagus.item;

import flopfleee.projectmagus.gear.Made;
import flopfleee.projectmagus.gear.WearItem;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** What whales have instead of a stomach ache. Right-clicked onto a piece of gear that somebody found, it makes it better. */
public class AmbergrisItem extends Item {
	public AmbergrisItem(Properties properties) {
		super(properties);
	}

	/** How many it takes to get something from one level to the next. */
	public static int cost(int level) {
		return 1 + level / 2;
	}

	@Override
	public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction action, Player player) {
		ItemStack gear = slot.getItem();
		if (action != ClickAction.SECONDARY || !(gear.getItem() instanceof WearItem) || !slot.allowModification(player)) {
			return false;
		}
		Made made = Made.of(gear);
		if (made == null || made.level() >= Made.MOST || self.getCount() < cost(made.level())) {
			return true; // and not swapped, which would only be confusing
		}
		self.shrink(cost(made.level()));
		ItemStack better = gear.copy();
		better.set(Made.TYPE, new Made(made.piece(), made.level() + 1, made.quality()));
		slot.set(better);
		player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.2F);
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable(getDescriptionId() + ".tooltip"), ChatFormatting.GRAY);
	}
}
