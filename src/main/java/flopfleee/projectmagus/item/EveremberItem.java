package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.kiln.Kiln;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A coal that won't go out. Burns in a forge, or in a hand, if there is somebody cold on the other end of it. */
public class EveremberItem extends Item {
	public EveremberItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!Kiln.here(level) || Kiln.heat(player) > 70) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer cold) {
			player.getItemInHand(hand).consume(1, player);
			Kiln.warm(player, 60);
			player.setTicksFrozen(0);
			MagusSounds.play(cold.level(), player.position(), MagusSounds.FORGE_LIGHT, 1, 1.2F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("item.projectmagus.everember.tooltip"), ChatFormatting.GRAY);
	}
}
