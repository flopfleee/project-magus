package flopfleee.projectmagus.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.ArchDukeEntity;
import flopfleee.projectmagus.hell.HellArena;
import flopfleee.projectmagus.hell.PrivateLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;

/** What hell looks like, apart from the blocks: a burning sky, chains going up into it, and everybody who is already there. */
public final class HellScene {
	private static final int WATCHING = 34;

	private HellScene() {
	}

	public static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && PrivateLevel.is(level);
	}

	/** Whether somebody's empty body is still standing there. */
	static boolean torn(Vec3 at) {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && !level.getEntitiesOfClass(Mannequin.class, new AABB(at, at).inflate(1.5)).isEmpty();
	}

	static void tick() {
		if (!here()) {
			return;
		}
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (int i = 0; i < 7; i++) {
			Vec3 at = eye.add((RANDOM.nextFloat() - 0.5) * 44, (RANDOM.nextFloat() - 0.6) * 22, (RANDOM.nextFloat() - 0.5) * 44);
			boolean ash = i % 3 == 0;
			MagusParticle particle = MagusParticle.of(ash ? MagusParticles.SMOKE : MagusParticles.SPARK, at);
			(ash ? particle.solid().tint(0x1A1012).size(0.1F, 0.06F).alpha(0.9F) : particle.tint(DukeFx.HOT, 0xD02808).size(0.09F + RANDOM.nextFloat() * 0.1F, 0))
					.speed(new Vec3(RANDOM.triangle(0, 0.05), ash ? -0.03 : 0.05 + RANDOM.nextFloat() * 0.07, RANDOM.triangle(0, 0.05))).life(40 + RANDOM.nextInt(50)).spawn();
		}
		if (RANDOM.nextInt(3) == 0) {
			// Something burns off the sea, out past the edge.
			Vec3 at = HellArena.CENTRE.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, 30 + RANDOM.nextFloat() * 24, PrivateLevel.SEA - HellArena.FLOOR));
			for (int i = 0; i < 8; i++) {
				MagusParticle.of(MagusParticles.WISP, at).speed(new Vec3(RANDOM.triangle(0, 0.12), 0.4 + RANDOM.nextFloat() * 0.5, RANDOM.triangle(0, 0.12))).tint(DukeFx.HOT, 0xC02008).size(1.6F, 0.2F).life(30 + RANDOM.nextInt(20)).drag(0.97F).spawn();
			}
		}
	}

	static void draw(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float partial) {
		if (!here()) {
			return;
		}
		float t = (Minecraft.getInstance().level.getGameTime() % 240000) + partial;
		Draw.begin(camera.add(0, 100, 0), camera);
		Draw.backdrop();

		// The sky stays as far away as it always was.
		poses.pushPose();
		poses.translate(0, -30, 0);
		Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 82, 82, 26, 0, 1, Draw.alpha(0x5E1808, 0), Draw.alpha(0x5E1808, 1));
		poses.translate(0, 26, 0);
		Draw.dome(poses, out, MagusRenderTypes.haze("solid"), 82, 0, 1, Draw.alpha(0x5E1808, 1), Draw.alpha(0x080102, 1));
		Draw.dome(poses, out, MagusRenderTypes.glow("curtain"), 81, t * 0.0009F, 5, Draw.alpha(0xD04010, 0.3F), Draw.alpha(0x501008, 0.12F));
		Draw.dome(poses, out, MagusRenderTypes.haze("shade"), 80, -t * 0.0016F, 9, Draw.alpha(0x160503, 0.25F), Draw.alpha(0x0A0102, 0.9F));
		poses.popPose();
		Draw.begin(camera.add(0, 100, 0), camera);

		poses.pushPose();
		Vec3 middle = HellArena.CENTRE.subtract(camera);
		poses.translate(middle.x, middle.y, middle.z);
		Vec3 from = camera.subtract(HellArena.CENTRE);
		// What is underneath, lighting the edge.
		poses.pushPose();
		poses.translate(0, -3, 0);
		Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 28.5F, 30, 7 + Mth.sin(t * 0.05F), t * 0.004F, 11, Draw.alpha(DukeFx.FIRE, 0.35F), Draw.alpha(0xA01808, 0));
		poses.popPose();
		for (int i = 0; i < 8; i++) {
			double a = Math.PI / 8 + i * Math.PI / 4;
			Vec3 foot = onRing(a, 25.5, 13);
			if (foot.z < -20 && Math.abs(foot.x) < 12) {
				foot = onRing(a, 33, -6);
			}
			Vec3 top = onRing(a + 0.25, 9, 62);
			DukeFx.chain(poses, out, foot, top, 0.5 + 0.1 * Mth.sin(t * 0.02F + i), t * 0.3F, 1, 2.6F, 0xB02808, from);
		}
		RandomSource random = RandomSource.create(4);
		for (int i = 0; i < WATCHING; i++) {
			float a = (i + random.nextFloat() * 0.6F) * Mth.TWO_PI / WATCHING;
			double far = 32 + random.nextFloat() * 9;
			double high = -2 + random.nextFloat() * 11 + 0.7 * Mth.sin(t * 0.04F + i * 1.7F);
			float phase = random.nextFloat() * 40;
			float size = 1.5F + random.nextFloat() * 0.9F;
			Vec3 at = onRing(a + 0.02 * Mth.sin(t * 0.01F + i), far, high);
			DukeFx.soul(poses, out, at, a * Mth.RAD_TO_DEG + 90, t + phase, 0.25F + 0.25F * Mth.sin(t * 0.03F + i), 0.55F, 0xFF8858, size);
		}
		poses.popPose();
	}
}
