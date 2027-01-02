package flopfleee.projectmagus.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Shapes that spell effects are built from. Every position is relative to the current pose. */
public final class Draw {
	public static final int FULL_BRIGHT = 15728880;

	private Draw() {
	}

	/** Height of the water surface running through whatever is being drawn, relative to the camera. NaN for none. */
	private static float surface = Float.NaN;
	private static boolean cameraUnderwater;
	/** Drawing something wholly on the far side of the surface, which should simply be tinted by the water. */
	private static boolean beyond;
	/** Scenery is drawn strictly in the order that it is asked for. Left to itself the game goes by texture, in no order at all. */
	private static int behind;

	/** For scenery: behind everything else that is see-through, whatever order it was drawn in. Until the next {@link #begin}. */
	static void backdrop() {
		beyond = true;
		behind = -400;
	}

	/** For one solid-looking thing made out of several see-through ones, which would otherwise be in any order. After {@link #begin}. */
	static void ordered() {
		beyond = true;
		if (behind > -2 || behind < -400) {
			behind = -400;
		}
	}

	/** Call before drawing anything at a world position. */
	public static void begin(Vec3 at, Vec3 camera) {
		surface = Float.NaN;
		beyond = false;
		Level level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		cameraUnderwater = surfaceAbove(level, camera) > camera.y;
		// Look for the top of any water from just over the effect to a few blocks under it.
		for (int y = Mth.floor(at.y) + 4; y >= Mth.floor(at.y) - 4; y--) {
			BlockPos pos = BlockPos.containing(at.x, y, at.z);
			FluidState fluid = level.getFluidState(pos);
			if (!fluid.isEmpty()) {
				double top = y + fluid.getHeight(level, pos);
				if (level.getFluidState(pos.above()).isEmpty()) {
					surface = (float) (top - camera.y);
				} else {
					beyond = !cameraUnderwater; // deep down
				}
				return;
			}
		}
	}

	private static double surfaceAbove(Level level, Vec3 at) {
		BlockPos pos = BlockPos.containing(at);
		FluidState fluid = level.getFluidState(pos);
		return fluid.isEmpty() ? Double.NEGATIVE_INFINITY : pos.getY() + fluid.getHeight(level, pos);
	}

	/**
	 * Sends geometry to be drawn. See-through things are normally drawn before water and get painted over by it, so
	 * spells go in the later group that Minecraft uses for its own particles. That group can't show anything on the other
	 * side of the surface, so when a spell dips into water, just that part goes in the early group as well.
	 */
	public static void geometry(PoseStack poses, SubmitNodeCollector out, RenderType type, SubmitNodeCollector.CustomGeometryRenderer painter) {
		if (beyond) {
			out.order(behind++).submitCustomGeometry(poses, type, painter);
			return;
		}
		out.submitCustom(SubmitRenderPhases.AFTER_TERRAIN, new CustomFeatureRenderer.Submit(poses.last().copy(), type, painter));
		if (!Float.isNaN(surface)) {
			float height = surface;
			boolean below = !cameraUnderwater;
			out.submitCustomGeometry(poses, type, (pose, vc) -> {
				ClipConsumer clip = new ClipConsumer(vc, height, below);
				painter.render(pose, clip);
				clip.finish();
			});
		}
	}

	/** The same, for Blockbench models. Solid ones draw in the usual place. */
	public static void model(PoseStack poses, SubmitNodeCollector out, String name, RenderType type, int light, int tint, Consumer<GeoModel> pose) {
		GeoModel model = GeoModel.get(name);
		if (beyond || !type.hasBlending()) {
			out.submitModel(model, pose, poses, type, light, OverlayTexture.NO_OVERLAY, tint, null, 0);
			return;
		}
		out.submitCustom(SubmitRenderPhases.AFTER_TERRAIN, new ModelFeatureRenderer.Submit<>(type, poses.last().copy(), model, pose, light, OverlayTexture.NO_OVERLAY, tint, null, null));
		if (!Float.isNaN(surface)) {
			float height = surface;
			boolean below = !cameraUnderwater;
			out.submitCustomGeometry(poses, type, (at, vc) -> {
				PoseStack stack = new PoseStack();
				stack.last().set(at);
				model.setupAnim(pose);
				ClipConsumer clip = new ClipConsumer(vc, height, below);
				model.renderToBuffer(stack, clip, light, OverlayTexture.NO_OVERLAY, tint);
				clip.finish();
			});
		}
	}

	/** Where a bone is, going down to it through all of the ones above it. */
	public static void along(PoseStack poses, String name, Consumer<GeoModel> pose, String... bones) {
		GeoModel model = GeoModel.get(name);
		model.setupAnim(pose);
		for (String bone : bones) {
			model.bone(bone).translateAndRotate(poses);
		}
	}

	public static int alpha(int rgb, float alpha) {
		return ARGB.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
	}

	public static int mix(int from, int to, float t) {
		return ARGB.srgbLerp(Mth.clamp(t, 0, 1), from | 0xFF000000, to | 0xFF000000) & 0xFFFFFF;
	}

	public static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, int argb) {
		out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}

	/** A flat square in the XZ plane, centred on the origin. */
	public static void disc(PoseStack poses, SubmitNodeCollector out, RenderType type, float radius, float spinDegrees, int argb) {
		if (ARGB.alpha(argb) < 2 || radius <= 0) {
			return;
		}
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationY(spinDegrees * Mth.DEG_TO_RAD));
		geometry(poses, out, type, (pose, vc) -> {
			vertex(pose, vc, -radius, 0, -radius, 0, 0, argb);
			vertex(pose, vc, -radius, 0, radius, 0, 1, argb);
			vertex(pose, vc, radius, 0, radius, 1, 1, argb);
			vertex(pose, vc, radius, 0, -radius, 1, 0, argb);
		});
		poses.popPose();
	}

	/** An upright rectangle in the XY plane, centred on the origin. */
	public static void panel(PoseStack poses, SubmitNodeCollector out, RenderType type, float halfWidth, float halfHeight, float spinDegrees, int argb) {
		if (ARGB.alpha(argb) < 2) {
			return;
		}
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationZ(spinDegrees * Mth.DEG_TO_RAD));
		geometry(poses, out, type, (pose, vc) -> {
			vertex(pose, vc, -halfWidth, -halfHeight, 0, 0, 1, argb);
			vertex(pose, vc, halfWidth, -halfHeight, 0, 1, 1, argb);
			vertex(pose, vc, halfWidth, halfHeight, 0, 1, 0, argb);
			vertex(pose, vc, -halfWidth, halfHeight, 0, 0, 0, argb);
		});
		poses.popPose();
	}

	/** A square that always faces the camera. */
	public static void sprite(PoseStack poses, SubmitNodeCollector out, RenderType type, Quaternionf camera, Vec3 at, float radius, float spinDegrees, int argb) {
		poses.pushPose();
		poses.translate(at.x, at.y, at.z);
		poses.rotate(camera);
		panel(poses, out, type, radius, radius, spinDegrees, argb);
		poses.popPose();
	}

	/** An open cylinder wall, for shockwaves and light columns. The texture wraps round it {@code repeat} times. */
	public static void tube(PoseStack poses, SubmitNodeCollector out, RenderType type, float bottomRadius, float topRadius, float height, float spin, int repeat, int bottomArgb, int topArgb) {
		int sides = 28;
		geometry(poses, out, type, (pose, vc) -> {
			for (int i = 0; i < sides; i++) {
				float a0 = spin + i * Mth.TWO_PI / sides;
				float a1 = spin + (i + 1) * Mth.TWO_PI / sides;
				float u0 = (float) i * repeat / sides;
				float u1 = (float) (i + 1) * repeat / sides;
				vertex(pose, vc, Mth.cos(a0) * bottomRadius, 0, Mth.sin(a0) * bottomRadius, u0, 1, bottomArgb);
				vertex(pose, vc, Mth.cos(a1) * bottomRadius, 0, Mth.sin(a1) * bottomRadius, u1, 1, bottomArgb);
				vertex(pose, vc, Mth.cos(a1) * topRadius, height, Mth.sin(a1) * topRadius, u1, 0, topArgb);
				vertex(pose, vc, Mth.cos(a0) * topRadius, height, Mth.sin(a0) * topRadius, u0, 0, topArgb);
			}
		});
	}

	/** The top half of a sphere. */
	public static void dome(PoseStack poses, SubmitNodeCollector out, RenderType type, float radius, float spin, int repeat, int rimArgb, int topArgb) {
		int sides = 28;
		int rings = 8;
		geometry(poses, out, type, (pose, vc) -> {
			for (int j = 0; j < rings; j++) {
				float p0 = j * Mth.HALF_PI / rings;
				float p1 = (j + 1) * Mth.HALF_PI / rings;
				int c0 = ARGB.srgbLerp((float) j / rings, rimArgb, topArgb);
				int c1 = ARGB.srgbLerp((float) (j + 1) / rings, rimArgb, topArgb);
				for (int i = 0; i < sides; i++) {
					float a0 = spin + i * Mth.TWO_PI / sides;
					float a1 = spin + (i + 1) * Mth.TWO_PI / sides;
					float u0 = (float) i * repeat / sides;
					float u1 = (float) (i + 1) * repeat / sides;
					vertex(pose, vc, Mth.cos(a0) * Mth.cos(p0) * radius, Mth.sin(p0) * radius, Mth.sin(a0) * Mth.cos(p0) * radius, u0, 1 - (float) j / rings, c0);
					vertex(pose, vc, Mth.cos(a1) * Mth.cos(p0) * radius, Mth.sin(p0) * radius, Mth.sin(a1) * Mth.cos(p0) * radius, u1, 1 - (float) j / rings, c0);
					vertex(pose, vc, Mth.cos(a1) * Mth.cos(p1) * radius, Mth.sin(p1) * radius, Mth.sin(a1) * Mth.cos(p1) * radius, u1, 1 - (float) (j + 1) / rings, c1);
					vertex(pose, vc, Mth.cos(a0) * Mth.cos(p1) * radius, Mth.sin(p1) * radius, Mth.sin(a0) * Mth.cos(p1) * radius, u0, 1 - (float) (j + 1) / rings, c1);
				}
			}
		});
	}

	/** A strip through a list of points that turns to face the camera, tapering from head to tail. */
	public static void ribbon(PoseStack poses, SubmitNodeCollector out, RenderType type, List<Vec3> points, Vec3 camera, float headWidth, float tailWidth, int headArgb, int tailArgb) {
		if (points.size() < 2) {
			return;
		}
		List<Vec3> path = List.copyOf(points);
		geometry(poses, out, type, (pose, vc) -> {
			int last = path.size() - 1;
			Vec3 previousSide = null;
			for (int i = 0; i < last; i++) {
				Vec3 a = path.get(i);
				Vec3 b = path.get(i + 1);
				Vec3 side0 = previousSide != null ? previousSide : side(a, b, camera);
				Vec3 side1 = i + 2 <= last ? side(a, path.get(i + 2), camera) : side(a, b, camera);
				previousSide = side1;
				float t0 = (float) i / last;
				float t1 = (float) (i + 1) / last;
				Vec3 w0 = side0.scale(Mth.lerp(t0, headWidth, tailWidth));
				Vec3 w1 = side1.scale(Mth.lerp(t1, headWidth, tailWidth));
				int c0 = ARGB.srgbLerp(t0, headArgb, tailArgb);
				int c1 = ARGB.srgbLerp(t1, headArgb, tailArgb);
				vertex(pose, vc, (float) (a.x - w0.x), (float) (a.y - w0.y), (float) (a.z - w0.z), t0, 0, c0);
				vertex(pose, vc, (float) (a.x + w0.x), (float) (a.y + w0.y), (float) (a.z + w0.z), t0, 1, c0);
				vertex(pose, vc, (float) (b.x + w1.x), (float) (b.y + w1.y), (float) (b.z + w1.z), t1, 1, c1);
				vertex(pose, vc, (float) (b.x - w1.x), (float) (b.y - w1.y), (float) (b.z - w1.z), t1, 0, c1);
			}
		});
	}

	private static Vec3 side(Vec3 a, Vec3 b, Vec3 camera) {
		Vec3 side = b.subtract(a).cross(camera.subtract(a));
		return side.lengthSqr() < 1.0E-8 ? new Vec3(0, 1, 0) : side.normalize();
	}

	/** Bends a straight line into a jagged one by splitting it and nudging the middle, over and over. */
	public static List<Vec3> jagged(Vec3 from, Vec3 to, float roughness, int splits, RandomSource random) {
		java.util.ArrayList<Vec3> points = new java.util.ArrayList<>(List.of(from, to));
		double offset = from.distanceTo(to) * roughness;
		for (int s = 0; s < splits; s++) {
			for (int i = points.size() - 2; i >= 0; i--) {
				Vec3 middle = points.get(i).lerp(points.get(i + 1), 0.5)
						.add(random.triangle(0, offset), random.triangle(0, offset), random.triangle(0, offset));
				points.add(i + 1, middle);
			}
			offset *= 0.52;
		}
		return points;
	}

	/** A lightning bolt: a white-hot core inside a coloured halo, with forks. */
	public static void bolt(PoseStack poses, SubmitNodeCollector out, Vec3 from, Vec3 to, Vec3 camera, float width, int forks, int colour, float alpha, long seed) {
		RandomSource random = RandomSource.create(seed);
		List<Vec3> trunk = jagged(from, to, 0.13F, 5, random);
		RenderType type = MagusRenderTypes.glow("streak");
		ribbon(poses, out, type, trunk, camera, width * 3.6F, width * 3.6F, alpha(colour, alpha * 0.5F), alpha(colour, alpha * 0.5F));
		ribbon(poses, out, type, trunk, camera, width * 1.3F, width * 1.3F, alpha(0xFFFFFF, alpha), alpha(0xFFFFFF, alpha));
		double length = from.distanceTo(to);
		for (int i = 0; i < forks; i++) {
			int start = random.nextInt(Math.max(1, trunk.size() * 3 / 4));
			Vec3 root = trunk.get(start);
			Vec3 tip = root.add(to.subtract(from).scale(0.16 + random.nextFloat() * 0.16))
					.add(random.triangle(0, length * 0.2), random.triangle(0, length * 0.07), random.triangle(0, length * 0.2));
			List<Vec3> fork = jagged(root, tip, 0.16F, 3, random);
			ribbon(poses, out, type, fork, camera, width * 1.7F, 0, alpha(colour, alpha * 0.6F), alpha(colour, 0));
			ribbon(poses, out, type, fork, camera, width * 0.6F, 0, alpha(0xFFFFFF, alpha * 0.9F), alpha(0xFFFFFF, 0));
		}
	}

	public static float easeOut(float t) {
		t = 1 - Mth.clamp(t, 0, 1);
		return 1 - t * t * t;
	}

	/** Overshoots a little before settling, which makes things feel like they have weight. */
	public static float easeOutBack(float t) {
		t = Mth.clamp(t, 0, 1) - 1;
		return 1 + 2.70158F * t * t * t + 1.70158F * t * t;
	}
}
