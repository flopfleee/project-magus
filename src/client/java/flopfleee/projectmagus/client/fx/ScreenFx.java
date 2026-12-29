package flopfleee.projectmagus.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Camera shake and full-screen flashes. Both follow the player's accessibility settings. */
public final class ScreenFx {
	private static float shake;
	private static float shakeOld;
	private static float flash;
	private static float flashOld;
	private static int flashColour = 0xFFFFFF;

	private ScreenFx() {
	}

	/** @param reach how many blocks away the shake can still just be felt */
	public static void shake(Vec3 from, float strength, float reach) {
		double distance = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(from);
		float scale = Minecraft.getInstance().options.screenEffectScale().get().floatValue();
		shake = Math.max(shake, strength * scale * (float) Mth.clamp(1 - distance / reach, 0, 1));
	}

	public static void flash(Vec3 from, int colour, float strength, float reach) {
		if (Minecraft.getInstance().options.hideLightningFlash().get()) {
			return;
		}
		double distance = Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(from);
		float amount = strength * (float) Mth.clamp(1 - distance / reach, 0, 1);
		if (amount > flash) {
			flash = amount;
			flashOld = amount;
			flashColour = colour;
		}
	}

	static void tick() {
		shakeOld = shake;
		shake = shake < 0.02F ? 0 : shake * 0.84F;
		flashOld = flash;
		flash = flash < 0.02F ? 0 : flash * 0.62F;
	}

	/** Yaw and pitch offsets in degrees. */
	public static float[] shakeOffset(float partial) {
		float amount = Mth.lerp(partial, shakeOld, shake);
		if (amount <= 0 || Minecraft.getInstance().level == null) {
			return null;
		}
		float t = Minecraft.getInstance().level.getGameTime() % 24000 + partial;
		return new float[] {
				amount * (Mth.sin(t * 2.9F) * 0.7F + Mth.sin(t * 5.3F + 1) * 0.5F),
				amount * (Mth.sin(t * 3.7F + 2) * 0.7F + Mth.sin(t * 6.1F) * 0.4F)};
	}

	public static int flashArgb(float partial) {
		return Draw.alpha(flashColour, Mth.clamp(Mth.lerp(partial, flashOld, flash), 0, 0.75F));
	}
}
