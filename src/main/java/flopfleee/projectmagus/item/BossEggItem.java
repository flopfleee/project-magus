package flopfleee.projectmagus.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** A spawn egg for somebody who is only ever in one place, and takes you there instead of bringing them here. */
public class BossEggItem extends Item {
	/** Starts it. @return whether it could */
	public interface Call {
		boolean on(ServerPlayer player, UseOnContext context);
	}

	private final Call call;

	public BossEggItem(Call call, Properties properties) {
		super(properties);
		this.call = call;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		if (!call.on(player, context)) {
			return InteractionResult.FAIL;
		}
		context.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable(getDescriptionId() + ".tooltip"), ChatFormatting.GRAY);
	}
}
