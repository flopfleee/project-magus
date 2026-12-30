package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.arena.Fight2D;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both names are already at the top of the screen in a 2D match. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
	private void projectmagus$noNames2d(CallbackInfoReturnable<Boolean> cir) {
		if (Fight2D.active()) {
			cir.setReturnValue(false);
		}
	}
}
