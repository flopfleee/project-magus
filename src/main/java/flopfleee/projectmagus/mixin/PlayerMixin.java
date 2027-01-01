package flopfleee.projectmagus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.duel.Standing;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Puts a duellist's rank in front of their name: in chat, over their head, and wherever else their full name is shown. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@ModifyReturnValue(method = "getDisplayName", at = @At("RETURN"))
	private Component projectmagus$rank(Component name) {
		Standing standing = Standing.of((Player) (Object) this);
		return standing == null || !MagusConfig.get().rankTitles ? name : Component.empty().append(standing.rank().title()).append(" ").append(name);
	}
}
