package flopfleee.projectmagus.client.mixin;

import flopfleee.projectmagus.client.arena.Fight2D;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.fx.HellFx;
import flopfleee.projectmagus.client.fx.ScreenFx;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private float xRot;
	@Shadow
	private float yRot;
	@Shadow
	private boolean detached;
	@Shadow
	private Vec3 position;
	@Shadow
	@Final
	private Quaternionf rotation;
	@Shadow
	@Final
	private Vector3f up;
	@Shadow
	@Final
	private Vector3f left;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void projectmagus$moveCamera(float partialTicks, CallbackInfo ci) {
		DuelCamera.View view = Fight2D.active() ? Fight2D.view(partialTicks) : DuelCamera.view(partialTicks);
		if (view != null) {
			setPosition(view.position());
			setRotation(view.yaw(), view.pitch());
			this.detached = true;
		}
		if (view == null && Minecraft.getInstance().player != null) {
			DuelCamera.View taken = HellFx.camera(Minecraft.getInstance().player, this.position, this.yRot, this.xRot, partialTicks);
			if (taken != null) {
				this.detached |= taken.position().distanceToSqr(this.position) > 1.2;
				setPosition(taken.position());
				setRotation(taken.yaw(), taken.pitch());
			}
		}
		float[] shake = ScreenFx.shakeOffset(partialTicks);
		if (shake != null) {
			setRotation(this.yRot + shake[0], this.xRot + shake[1]);
		}
	}

	/** Which way up everything is. Only ever wrong for a few seconds at a time. */
	@Inject(method = "setRotation", at = @At("TAIL"))
	private void projectmagus$turnOver(float yRot, float xRot, CallbackInfo ci) {
		float roll = flopfleee.projectmagus.client.fx.StairFx.roll();
		if (roll != 0) {
			this.rotation.rotateZ(roll);
			this.up.set(0, 1, 0).rotate(this.rotation);
			this.left.set(-1, 0, 0).rotate(this.rotation);
		}
	}

	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void projectmagus$duelLens(float partialTicks, CallbackInfoReturnable<Float> cir) {
		if (DuelCamera.devView != null || DuelCamera.active() || Fight2D.active()) {
			cir.setReturnValue(DuelCamera.FOV);
		}
	}
}
