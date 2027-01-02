package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Knacks;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Heads, and the next spell that lands does half as much again. Tails, and the next one that you cast costs nothing. She never saw the point of losing. */
public class WrensCoinItem extends LoreItem {
	public static final int WAIT = 20 * 25;

	public WrensCoinItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			boolean heads = player.getRandom().nextBoolean();
			if (!Knacks.flip(player, heads)) {
				return InteractionResult.FAIL;
			}
			MagusNetworking.effect(player.level(), FxKind.CROSSING, player, player.getEyePosition(), new Vec3(heads ? 1 : 0, 0, 0), 16);
			MagusSounds.play(player.level(), player.position(), MagusSounds.PENNY, 1.2F, heads ? 1.3F : 0.9F);
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.coin." + (heads ? "heads" : "tails")).withColor(0xFFE0A0));
			player.getCooldowns().addCooldown(player.getItemInHand(hand), WAIT);
		}
		return InteractionResult.SUCCESS;
	}
}
