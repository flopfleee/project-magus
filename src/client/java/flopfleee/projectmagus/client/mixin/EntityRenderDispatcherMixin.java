package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.fx.FxWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides mages who are ravens, statues or shadows, and (dev feature) keeps the viewer out of shot while the duel camera is running. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void projectmagus$hideViewer(Entity entity, Frustum culler, double camX, double camY, double camZ, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
		if (DuelCamera.active() && entity == Minecraft.getInstance().player || FxWorld.isFlock(entity)) {
			cir.setReturnValue(false);
		}
	}
}
