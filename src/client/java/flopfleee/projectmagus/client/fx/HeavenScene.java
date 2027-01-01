package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.heaven.SilverCity;
import flopfleee.projectmagus.hell.PrivateLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The sky over the Silver City. There isn't a sun in it: the light comes up from underneath, through the clouds. */
public final class HeavenScene {
	/** From straight down to straight up. */
	private static final float[] HEIGHTS = {-90, -30, -6, 3, 14, 30, 52, 90};
	private static final int[] COLOURS = {0xFFF6E0, 0xFFE8C0, 0xFFD292, 0xFFC488, 0xD9A8B4, 0x8088C4, 0x3A58A4, 0x162C66};
	private static final int SIDES = 32;
	private static final float FAR = 210;
	private static final int CLOUDS = 46;

	private HeavenScene() {
	}

	public static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && PrivateLevel.is(level, PrivateLevel.Kind.HEAVEN);
	}

	static void tick() {
		if (!here()) {
			return;
		}
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (int i = 0; i < 2; i++) {
			Vec3 at = eye.add((RANDOM.nextFloat() - 0.5) * 46, (RANDOM.nextFloat() - 0.4) * 22, (RANDOM.nextFloat() - 0.5) * 46);
			MagusParticle.of(MagusParticles.WISP, at).speed(new Vec3(RANDOM.triangle(0, 0.02), 0.02 + RANDOM.nextFloat() * 0.03, RANDOM.triangle(0, 0.02))).tint(0xFFFFFF, 0xFFD890).size(0.09F, 0.02F).life(60 + RANDOM.nextInt(40)).spawn();
		}
		if (RANDOM.nextInt(9) == 0) {
			HolyFx.feathers(eye.add((RANDOM.nextFloat() - 0.5) * 30, 9, (RANDOM.nextFloat() - 0.5) * 30), 1, 0.2, 0.01);
		}
	}

	static void draw(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float partial) {
		if (!here()) {
			return;
		}
		float t = (Minecraft.getInstance().level.getGameTime() % 240000) + partial;
		Draw.begin(camera.add(0, 100, 0), camera);
		Draw.backdrop();
		Draw.geometry(poses, out, MagusRenderTypes.sky("solid", false), (pose, vc) -> {
			for (int i = 0; i + 1 < HEIGHTS.length; i++) {
				float y0 = FAR * Mth.sin(HEIGHTS[i] * Mth.DEG_TO_RAD);
				float y1 = FAR * Mth.sin(HEIGHTS[i + 1] * Mth.DEG_TO_RAD);
				float r0 = FAR * Mth.cos(HEIGHTS[i] * Mth.DEG_TO_RAD);
				float r1 = FAR * Mth.cos(HEIGHTS[i + 1] * Mth.DEG_TO_RAD);
				int c0 = Draw.alpha(COLOURS[i], 1);
				int c1 = Draw.alpha(COLOURS[i + 1], 1);
				for (int k = 0; k < SIDES; k++) {
					float a = k * Mth.TWO_PI / SIDES;
					float b = (k + 1) * Mth.TWO_PI / SIDES;
					Draw.vertex(pose, vc, Mth.cos(a) * r0, y0, Mth.sin(a) * r0, 0, 0, c0);
					Draw.vertex(pose, vc, Mth.cos(b) * r0, y0, Mth.sin(b) * r0, 1, 0, c0);
					Draw.vertex(pose, vc, Mth.cos(b) * r1, y1, Mth.sin(b) * r1, 1, 1, c1);
					Draw.vertex(pose, vc, Mth.cos(a) * r1, y1, Mth.sin(a) * r1, 0, 1, c1);
				}
			}
		});
		Draw.dome(poses, out, MagusRenderTypes.sky("curtain", true), FAR - 2, t * 0.0003F, 7, Draw.alpha(0xFFB060, 0.16F), Draw.alpha(0x3858A8, 0.05F));
		// Stars, in the part of it that is dark enough.
		RandomSource stars = RandomSource.create(77);
		for (int i = 0; i < 70; i++) {
			float a = stars.nextFloat() * Mth.TWO_PI;
			float up = (34 + 52 * stars.nextFloat()) * Mth.DEG_TO_RAD;
			Vec3 at = new Vec3(Mth.cos(a) * Mth.cos(up), Mth.sin(up), Mth.sin(a) * Mth.cos(up)).scale(FAR - 8);
			float size = 1.2F + stars.nextFloat() * 2.6F;
			Draw.sprite(poses, out, MagusRenderTypes.sky("star", true), facing, at, size, i * 31, Draw.alpha(0xFFF4DC, 0.5F + 0.4F * Mth.sin(t * 0.03F + i)));
		}

		Vec3 middle = SilverCity.CENTRE.subtract(camera);
		Draw.begin(camera.add(0, 100, 0), camera);
		RandomSource random = RandomSource.create(12);
		for (int layer = 0; layer < 3; layer++) {
			for (int i = 0; i < CLOUDS; i++) {
				float a = random.nextFloat() * Mth.TWO_PI + t * (0.00008F + 0.00005F * layer);
				float far = 12 + 168 * Mth.sqrt(random.nextFloat());
				float size = 22 + random.nextFloat() * 26;
				float spin = random.nextFloat() * 360;
				poses.pushPose();
				poses.translate(middle.x + Mth.cos(a) * far, middle.y - 62 + 11 * layer + random.nextFloat() * 5, middle.z + Mth.sin(a) * far);
				Draw.disc(poses, out, MagusRenderTypes.sky("smoke", false), size, spin + t * 0.01F, Draw.alpha(layer == 0 ? 0xE8B890 : layer == 1 ? 0xFFDDBB : 0xFFF6EA, 0.62F));
				poses.popPose();
			}
		}
		// The wheels: a long way up, and older than the city.
		poses.pushPose();
		poses.translate(middle.x, middle.y + 86, middle.z);
		for (int i = 0; i < 3; i++) {
			poses.pushPose();
			poses.rotateDegrees(com.mojang.math.Axis.XP, 9 * Mth.sin(t * 0.0021F + i * 2));
			poses.rotateDegrees(com.mojang.math.Axis.ZP, 9 * Mth.cos(t * 0.0017F + i));
			Draw.disc(poses, out, MagusRenderTypes.sky(i == 1 ? "mandala_dawn" : "ring", true), 46 + 24 * i, t * (i % 2 == 0 ? 0.05F : -0.07F), Draw.alpha(0xFFE2A8, 0.42F - 0.08F * i));
			poses.popPose();
		}
		poses.popPose();
		// Light standing behind the gate, where whoever it is that Michael works for would be.
		for (int i = 0; i < 3; i++) {
			poses.pushPose();
			poses.translate(middle.x + (i - 1) * 9, middle.y - 30, middle.z - 74);
			Draw.tube(poses, out, MagusRenderTypes.sky("curtain", true), 5 + 3 * i, 11 + 4 * i, 190, t * 0.0006F * (i + 1), 4, Draw.alpha(0xFFE0A0, 0.2F), Draw.alpha(0xFFF0D0, 0));
			poses.popPose();
		}
	}
}
