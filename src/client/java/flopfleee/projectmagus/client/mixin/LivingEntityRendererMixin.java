package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.arena.Fight2D;
import flopfleee.projectmagus.client.fx.HellFx;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Both names are already at the top of the screen in a 2D match. And people who are being dragged to hell go down through the floor. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
	private void projectmagus$noNames2d(CallbackInfoReturnable<Boolean> cir) {
		if (Fight2D.active()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"))
	private void projectmagus$sink(LivingEntity entity, LivingEntityRenderState state, float partial, CallbackInfo ci) {
		state.y -= HellFx.sunk(entity.getId(), partial);
	}
}
