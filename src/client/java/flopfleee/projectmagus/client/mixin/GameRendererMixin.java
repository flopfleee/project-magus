package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.arena.Fight2D;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The 2D camera belongs to nobody, so it doesn't lurch when you are hurt or sway when you walk. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = {"bobHurt", "bobView"}, at = @At("HEAD"), cancellable = true)
	private void projectmagus$steady2d(CallbackInfo ci) {
		if (Fight2D.active()) {
			ci.cancel();
		}
	}
}
