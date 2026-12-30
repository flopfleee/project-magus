package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.arena.Fight2D;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block shares a button with "use". While it is a block, it opens no doors and no grimoires. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void projectmagus$blockInstead(CallbackInfo ci) {
		if (MagusKeys.blocking((Minecraft) (Object) this)) {
			ci.cancel();
		}
	}

	/** There is nothing in your pockets in a 2D match, so the inventory key picks things up off the stage instead. */
	@Inject(method = "handleKeybinds", at = @At("HEAD"))
	private void projectmagus$noInventory2d(CallbackInfo ci) {
		if (Fight2D.fighting()) {
			var options = ((Minecraft) (Object) this).options;
			boolean pressed = false;
			while (options.keyInventory.consumeClick()) {
				pressed = true;
			}
			while (options.keySwapOffhand.consumeClick() || options.keyDrop.consumeClick()) {
				// nothing to swap or drop
			}
			if (pressed) {
				Fight2D.useStage();
			}
		}
	}
}
