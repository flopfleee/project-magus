package flopfleee.projectmagus.item;

import flopfleee.projectmagus.lore.Pages;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** It could be any of them. It is always one that you haven't read, so there is no such thing as finding the wrong one. */
public class PageItem extends LoreItem {
	private final Pages.From from;

	public PageItem(Pages.From from, Properties properties) {
		super(properties);
		this.from = from;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer reader) {
			int page = Pages.next(reader, from);
			if (page == 0) {
				reader.sendOverlayMessage(Component.translatable("hint.projectmagus.page.all").withColor(0xE8D2A0));
				return InteractionResult.FAIL;
			}
			player.getItemInHand(hand).consume(1, player);
			Pages.give(reader, page, true);
		}
		return InteractionResult.SUCCESS;
	}
}
