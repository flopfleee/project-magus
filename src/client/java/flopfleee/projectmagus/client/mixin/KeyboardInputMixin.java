package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.arena.Fight2D;
import net.minecraft.client.Options;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In a 2D match the movement keys mean left, right, up and down on the screen. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends ClientInput {
	@Shadow
	@Final
	private Options options;

	@Inject(method = "tick", at = @At("TAIL"))
	private void projectmagus$steer2d(CallbackInfo ci) {
		if (Fight2D.active()) {
			Fight2D.Steering steering = Fight2D.steer(this.options);
			this.keyPresses = steering.keys();
			this.moveVector = steering.move();
		}
	}
}
