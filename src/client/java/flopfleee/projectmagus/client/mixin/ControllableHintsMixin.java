package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.arena.Fight2D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Controllable's button hints ("Y Inventory, RT Attack") and its little picture of the player would both be wrong in a 2D match.
 * Named by text, so this does nothing at all without that mod.
 */
@Pseudo
@Mixin(targets = {"com.mrcrayfish.controllable.client.overlay.ActionHintOverlay", "com.mrcrayfish.controllable.client.overlay.PaperDollPlayerOverlay"}, remap = false)
public abstract class ControllableHintsMixin {
	@Inject(method = "isVisible", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void projectmagus$hide2d(CallbackInfoReturnable<Boolean> cir) {
		if (Fight2D.active()) {
			cir.setReturnValue(false);
		}
	}
}
