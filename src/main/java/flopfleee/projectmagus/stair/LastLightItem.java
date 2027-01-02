package flopfleee.projectmagus.stair;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Knacks;
import flopfleee.projectmagus.item.LoreItem;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The three hundred and eleventh. For as long as it's lit, spells cost nothing, and hit a quarter harder. */
public class LastLightItem extends LoreItem {
	public static final int WAIT = 20 * 150, LASTS = 20 * 12;
	public static final float MORE = 0.25F;

	public LastLightItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player user, InteractionHand hand) {
		if (user instanceof ServerPlayer player) {
			if (player.getCooldowns().isOnCooldown(player.getItemInHand(hand)) || !Knacks.light(player, LASTS)) {
				return InteractionResult.FAIL;
			}
			MagusNetworking.effect(player.level(), FxKind.STAIR, player, player.getEyePosition(), new Vec3(LASTS, 0, 0), 25);
			MagusSounds.play(player.level(), player.position(), MagusSounds.LIGHTS_ON, 1, 1.5F);
			player.getCooldowns().addCooldown(player.getItemInHand(hand), WAIT);
		}
		return InteractionResult.SUCCESS;
	}
}
