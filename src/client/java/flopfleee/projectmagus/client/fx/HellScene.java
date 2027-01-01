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
	private static final int HAZE = 0x5E1808;
	/** How far each chain has come loose, because what was holding it down has gone. */
	private static final float[] LOOSE = new float[HellArena.CHAINS];

	private HellScene() {
	}

	public static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && PrivateLevel.is(level, PrivateLevel.Kind.HELL);
	}

	/** Whether somebody's empty body is still standing there. */
	static boolean torn(Vec3 at) {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && !level.getEntitiesOfClass(Mannequin.class, new AABB(at, at).inflate(1.5)).isEmpty();
	}

	static void tick() {
		if (!here()) {
			java.util.Arrays.fill(LOOSE, 0);
			return;
		}
		ClientLevel level = Minecraft.getInstance().level;
		for (int i = 0; i < LOOSE.length; i++) {
			var foot = HellArena.foot(i);
			boolean held = !level.isLoaded(foot) || !level.getBlockState(foot).isAir();
			LOOSE[i] = held ? 0 : Math.min(1, LOOSE[i] + 0.022F);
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
		float sea = (float) (PrivateLevel.SEA + 0.05 - camera.y);
		if (sea < -6) {
			// The sea goes into the haze a long way before it runs out.
			Draw.geometry(poses, out, MagusRenderTypes.haze("solid"), (pose, vc) -> {
				int sides = 40;
				for (int i = 0; i < sides; i++) {
					float a = i * Mth.TWO_PI / sides;
					float b = (i + 1) * Mth.TWO_PI / sides;
					int clear = Draw.alpha(HAZE, 0);
					int thick = Draw.alpha(HAZE, 1);
					Draw.vertex(pose, vc, Mth.cos(a) * 34, sea, Mth.sin(a) * 34, 0, 0, clear);
					Draw.vertex(pose, vc, Mth.cos(b) * 34, sea, Mth.sin(b) * 34, 1, 0, clear);
					Draw.vertex(pose, vc, Mth.cos(b) * 82, sea, Mth.sin(b) * 82, 1, 1, thick);
					Draw.vertex(pose, vc, Mth.cos(a) * 82, sea, Mth.sin(a) * 82, 0, 1, thick);
				}
			});
			poses.pushPose();
			poses.translate(0, sea, 0);
			Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 82, 82, -4 - sea, 0, 1, Draw.alpha(HAZE, 1), Draw.alpha(HAZE, 1));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 81, 81, -4 - sea, t * 0.0009F, 5, Draw.alpha(0xD04010, 0), Draw.alpha(0xD04010, 0.3F));
			poses.popPose();
		}
		poses.translate(0, -4, 0);
		Draw.dome(poses, out, MagusRenderTypes.haze("solid"), 82, 0, 1, Draw.alpha(HAZE, 1), Draw.alpha(0x080102, 1));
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
		for (int i = 0; i < HellArena.CHAINS; i++) {
			Vec3 top = HellArena.anchor(i).subtract(HellArena.CENTRE);
			Vec3 foot = Vec3.atLowerCornerOf(HellArena.foot(i)).add(1, 0.9, 1).subtract(HellArena.CENTRE);
			float loose = LOOSE[i];
			if (loose > 0) {
				// Nothing on the end of it any more, so it swings.
				float swing = 9 * (1 - loose) + 2;
				Vec3 hanging = top.add(swing * Mth.sin(t * 0.05F + i * 1.9F), -27, swing * Mth.cos(t * 0.043F + i));
				foot = foot.lerp(hanging, Draw.easeOut(loose));
			}
			DukeFx.chain(poses, out, foot, top, (0.35 + 0.08 * Mth.sin(t * 0.02F + i)) * (1 - loose), t * 0.3F, 1, 2.6F, 0xB02808, from);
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
