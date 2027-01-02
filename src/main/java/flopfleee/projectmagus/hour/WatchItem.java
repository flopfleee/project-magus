package flopfleee.projectmagus.hour;

import flopfleee.projectmagus.item.LoreItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** It has a button on the top. Time goes, or it stops going, and everybody in the palace has to put up with it. */
public class WatchItem extends LoreItem {
	public WatchItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player && !player.getCooldowns().isOnCooldown(player.getItemInHand(hand))) {
			Hour.wind(player);
			player.getCooldowns().addCooldown(player.getItemInHand(hand), 12);
		}
		return InteractionResult.SUCCESS;
	}
}
