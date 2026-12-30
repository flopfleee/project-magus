package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.MagusKeys;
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
}
