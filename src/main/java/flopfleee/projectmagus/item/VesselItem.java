package flopfleee.projectmagus.item;

import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.ritual.Offerings;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A relic before the ritual: the right shape, with nothing in it. */
public class VesselItem extends Item {
	public final Spell spell;

	public VesselItem(Spell spell, Properties properties) {
		super(properties);
		this.spell = spell;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("item.projectmagus.vessel.tooltip", this.spell.title().copy().withColor(this.spell.colour)).withStyle(ChatFormatting.GRAY));
		for (Item offering : Offerings.of(this.spell)) {
			lines.accept(Component.literal(" ").append(new ItemStack(offering).getHoverName()).withStyle(ChatFormatting.DARK_AQUA));
		}
	}
}
