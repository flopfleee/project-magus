package flopfleee.projectmagus.item;

import flopfleee.projectmagus.crossing.Crossing;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** It folds out. It only goes to one place, and then it's used up. */
public class PocketDoorItem extends LoreItem {
	public PocketDoorItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			if (!Crossing.pocket(player)) {
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.pocket_door").withColor(0xE8D2A0));
				return InteractionResult.FAIL;
			}
			player.getItemInHand(hand).consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}
}
