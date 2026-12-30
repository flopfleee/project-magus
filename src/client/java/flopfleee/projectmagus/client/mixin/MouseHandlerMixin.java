package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.arena.Fight2D;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** There is nowhere to look in a 2D match but at the other mage. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void projectmagus$noLooking2d(double seconds, CallbackInfo ci) {
		if (Fight2D.active()) {
			ci.cancel();
		}
	}
}
