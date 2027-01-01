package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.kiln.KilnForge;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Sparks, steam, slag, and the sky over the Kiln. */
public final class KilnFx {
	private static final int HOT = 0xFFD890, FIRE = 0xFF7A24, DEEP = 0xC83A10;
	private static final float FAR = 200;

	private KilnFx() {
	}

	/** How metal looks at a given heat, from black to nearly white. */
	public static int glow(float heat) {
		float[] at = {300, 560, 740, 900, 1080, 1300, 1600};
		int[] colours = {0x565058, 0x6A2A1E, 0xB02E16, 0xF06A1C, 0xFFA234, 0xFFD468, 0xFFF6D8};
		if (heat <= at[0]) {
			return colours[0];
		}
		for (int i = 1; i < at.length; i++) {
			if (heat < at[i]) {
				return Draw.mix(colours[i - 1], colours[i], (heat - at[i - 1]) / (at[i] - at[i - 1]));
			}
		}
		return colours[colours.length - 1];
	}

	static void sparks(Vec3 at, int count, Vec3 way, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.STREAK : MagusParticles.SPARK, at).speed(way.scale(0.4 + RANDOM.nextFloat() * 0.8).add(scatter(speed))).tint(0xFFF6D8, FIRE).size(0.1F + RANDOM.nextFloat() * 0.08F, 0.01F).life(10 + RANDOM.nextInt(16)).gravity(0.7F).drag(0.95F).spawn();
		}
	}

	static void steam(Vec3 at, int count, double spread, double rise) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SMOKE, at.add(scatter(spread))).solid().speed(new Vec3(RANDOM.triangle(0, 0.04), rise * (0.5 + RANDOM.nextFloat()), RANDOM.triangle(0, 0.04))).tint(0xF4F4F8, 0xB8B4BC).size(0.35F, 1.3F).alpha(0.45F).life(24 + RANDOM.nextInt(24)).drag(0.94F).spin(0.05F).spawn();
		}
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case 1 -> add(pos, 50, (poses, out, t, age, camera, facing) -> {
				poses.translate(0, 0.05, 0);
				float fade = Mth.clamp(age / 4, 0, 1) * Mth.clamp((1 - t) * 3, 0, 1);
				Draw.disc(poses, out, MagusRenderTypes.haze("shade"), 0.9F, 0, Draw.alpha(0x1A0806, 0.7F * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), 0.95F, pos.hashCode() % 360, Draw.alpha(FIRE, fade));
				Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.55F, 0.35F, 0.9F + 0.2F * Mth.sin(age * 0.5F), age * 0.03F, 3, Draw.alpha(FIRE, 0.8F * fade), Draw.alpha(HOT, 0));
			});
			case 2 -> { // the coals take a breath
				sparks(pos.add(0, 0.2, 0), 8 + (int) (10 * more.x), new Vec3(0, 0.16, 0), 0.06);
				for (int i = 0; i < 6 + 5 * more.x; i++) {
					MagusParticle.of(MagusParticles.WISP, pos.add(RANDOM.triangle(0, 0.5), 0, RANDOM.triangle(0, 0.5))).speed(new Vec3(0, 0.06 + RANDOM.nextFloat() * 0.08, 0)).tint(HOT, DEEP).size(0.5F, 0).life(10 + RANDOM.nextInt(10)).spawn();
				}
			}
			case 3 -> { // out of the sand
				for (int i = 0; i < 34; i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SMOKE : MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 0.45), 0, RANDOM.triangle(0, 0.45))).solid().speed(scatter(0.07).add(0, 0.1, 0)).tint(0x8A6244, 0x5A3E2C).size(i % 3 == 0 ? 0.5F : 0.13F, i % 3 == 0 ? 1.1F : 0.08F).alpha(i % 3 == 0 ? 0.5F : 1).life(18 + RANDOM.nextInt(16)).gravity(i % 3 == 0 ? 0 : 1).spin(0.2F).spawn();
				}
				steam(pos, 8, 0.3, 0.05);
			}
			case 4 -> pour(pos, more, entity);
			case 5 -> { // a blow, and how good it was
				float how = (float) more.y;
				Vec3 at = pos.add(more.x, 0, more.z);
				sparks(at, 5 + (int) (34 * how), new Vec3(0, 0.1, 0), 0.08 + 0.13 * how);
				ScreenFx.shake(at, 0.4F + 1.1F * how, 6);
				if (how > 0.8F) {
					flare(at, 6, 1.1F, HOT);
					shockwave(at, 7, 0.9F, 0, FIRE);
				}
			}
			case 6 -> { // into the water
				steam(pos.add(0, -0.1, 0), 46, 0.5, 0.13);
				for (int i = 0; i < 26; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.3))).speed(scatter(0.1).add(0, 0.16, 0)).tint(0xD8ECFF, 0x7AB0E0).size(0.09F, 0.03F).life(14 + RANDOM.nextInt(10)).gravity(1).spawn();
				}
				int grade = (int) more.x;
				if (grade >= 2) {
					flare(pos.add(0, 0.5, 0), 12, 0.5F + 0.4F * grade, grade == 3 ? 0xFFB040 : 0x7CC8FF);
					shockwave(pos, 16, 1.8F, 0.3F, grade == 3 ? 0xFFB040 : 0x7CC8FF);
					sparks(pos.add(0, 0.4, 0), 50, new Vec3(0, 0.3, 0), 0.16);
				}
			}
			case 7 -> open(pos, more);
			case 8 -> { // an arm like an anvil
				shockwave(pos, 9, 2.5F, 0.5F, FIRE);
				ScreenFx.shake(pos, 2.6F, 14);
				sparks(pos.add(0, 0.2, 0), 20, new Vec3(0, 0.2, 0), 0.16);
				for (int i = 0; i < 16; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 1.2), 0.1, RANDOM.triangle(0, 1.2))).solid().speed(scatter(0.08).add(0, 0.18, 0)).tint(0x4A4246, 0x2A2428).size(0.2F, 0.12F).life(18 + RANDOM.nextInt(12)).gravity(1).spin(0.2F).spawn();
				}
			}
			case 9 -> steam(pos.add(0, 1, 0), 22, 0.4, 0.07); // cracked
			default -> {
			}
		}
	}

	/** From the lip of the pot to wherever it is going. */
	private static void pour(Vec3 pos, Vec3 more, Entity by) {
		if (more.x > 0) {
			sparks(pos, 30, new Vec3(0, 0.1, 0), 0.14);
			return;
		}
		Vec3 from = by == null ? pos.add(0, 0.9, 0) : by.getEyePosition().add(0, -0.25, 0).lerp(pos.add(0, 0.7, 0), 0.72);
		float wide = 0.05F + 0.035F * (float) more.y;
		add(from, 3, (poses, out, t, age, camera, facing) -> {
			Vec3 to = pos.subtract(from);
			List<Vec3> line = List.of(Vec3.ZERO, to.multiply(0.55, 0.16, 0.55), to.multiply(0.9, 0.55, 0.9), to);
			Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), line, camera, wide, wide * 0.7F, Draw.alpha(0xFFD060, 1), Draw.alpha(0xFFB040, 1));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, wide * 3, wide * 2.4F, Draw.alpha(FIRE, 0.9F), Draw.alpha(FIRE, 0.9F));
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, to, 0.55F, 0, Draw.alpha(HOT, 0.8F));
		});
		sparks(pos, 2, new Vec3(0, 0.08, 0), 0.05);
	}

	/** A furnace, opening a good deal further than it should. */
	private static void open(Vec3 pos, Vec3 out) {
		Quaternionf turn = new Quaternionf().rotationTo(0, 0, 1, (float) out.x, (float) out.y, (float) out.z);
		add(pos, Kiln.OPENING + 6, (poses, submit, t, age, camera, facing) -> {
			float k = Draw.easeOut(Math.min(1, age / 40));
			poses.rotate(turn);
			poses.translate(0, 0.5 * k, 0.02);
			Draw.backdrop();
			Draw.panel(poses, submit, MagusRenderTypes.haze("orb"), 0.5F + 1.5F * k, 0.5F + 1.9F * k, 0, Draw.alpha(0x2A0A04, 1));
			Draw.begin(pos, camera);
			for (int i = 0; i < 3; i++) {
				poses.translate(0, 0, 0.02);
				Draw.panel(poses, submit, MagusRenderTypes.glow(i == 0 ? "corona" : "mandala_infernal"), (0.5F + 1.2F * k) * (1.2F - 0.25F * i), (0.5F + 1.5F * k) * (1.2F - 0.25F * i), age * (2 + i), Draw.alpha(i == 2 ? HOT : FIRE, 0.85F));
			}
		});
		for (int i = 0; i < Kiln.OPENING; i += 2) {
			later(i, () -> {
				for (int j = 0; j < 5; j++) {
					Vec3 from = pos.add(out.scale(1.5 + RANDOM.nextFloat() * 2)).add(scatter(1.2));
					MagusParticle.of(MagusParticles.WISP, from).speed(pos.subtract(from).scale(0.08)).tint(HOT, DEEP).size(0.25F, 0.05F).life(12).spawn();
				}
				sparks(pos, 3, out.scale(0.1), 0.08);
			});
		}
		later(Kiln.OPENING - 4, () -> ScreenFx.flash(pos, 0xFFB060, 1, 12));
	}

	// ------------------------------------------------------------------ the sky

	static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && Kiln.here(level);
	}

	static void tick() {
		if (!here()) {
			return;
		}
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		boolean in = KilnForge.inside(eye);
		for (int i = 0; i < (in ? 2 : 5); i++) {
			Vec3 at = eye.add((RANDOM.nextFloat() - 0.5) * 40, (RANDOM.nextFloat() - 0.5) * 20, (RANDOM.nextFloat() - 0.5) * 40);
			boolean ash = !in && i % 2 == 0;
			MagusParticle particle = MagusParticle.of(ash ? MagusParticles.SMOKE : MagusParticles.SPARK, at);
			(ash ? particle.solid().tint(0x6A625E, 0x3A3434).size(0.07F, 0.05F).alpha(0.9F) : particle.tint(HOT, DEEP).size(0.08F + RANDOM.nextFloat() * 0.06F, 0)).speed(new Vec3(0.03 + RANDOM.triangle(0, 0.03), ash ? -0.03 : 0.04 + RANDOM.nextFloat() * 0.05, RANDOM.triangle(0, 0.03))).life(50 + RANDOM.nextInt(50)).spawn();
		}
		if (in && RANDOM.nextInt(3) == 0) {
			// The great hearth, breathing out.
			MagusParticle.of(MagusParticles.WISP, new Vec3(0.5 + RANDOM.triangle(0, 7), KilnForge.FLOOR + 1 + RANDOM.nextFloat() * 3, -32.5)).speed(new Vec3(0, 0.1 + RANDOM.nextFloat() * 0.1, 0.04)).tint(HOT, DEEP).size(1.5F, 0.2F).life(30).spawn();
		}
	}

	static void draw(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float partial) {
		if (!here()) {
			return;
		}
		float t = Minecraft.getInstance().level.getGameTime() % 240000 + partial;
		Draw.begin(camera.add(0, 100, 0), camera);
		Draw.backdrop();
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR, FAR * 0.5F, -140, 0, 1, Draw.alpha(0xB04A1A, 1), Draw.alpha(0x1A0C0C, 1));
		poses.pushPose();
		poses.translate(0, -139, 0);
		Draw.disc(poses, out, MagusRenderTypes.sky("solid", false), FAR * 0.6F, 0, Draw.alpha(0x1A0C0C, 1));
		poses.popPose();
		Draw.dome(poses, out, MagusRenderTypes.sky("solid", false), FAR, 0, 1, Draw.alpha(0xB04A1A, 1), Draw.alpha(0x0C080E, 1));
		sun(poses, out, t);
		rivers(poses, out, t);
		// Three layers of smoke, going round at different speeds, each lit from under by whatever it is over.
		for (int i = 0; i < 3; i++) {
			float low = 14 + 34 * i;
			float tall = 62 + 22 * i;
			float wide = FAR - 10 - 12 * i;
			poses.pushPose();
			poses.translate(0, low, 0);
			float spin = t * (0.00035F + 0.0002F * i) * (i == 1 ? -1 : 1) + i * 2;
			Draw.tube(poses, out, MagusRenderTypes.sky("kiln_smoke", false), wide, wide * (0.8F - 0.16F * i), tall, spin, 5 - i, Draw.alpha(0x2A1614, 0.9F), Draw.alpha(0x140E12, 0.95F));
			Draw.tube(poses, out, MagusRenderTypes.sky("kiln_underlight", true), wide - 0.5F, wide * (0.8F - 0.16F * i) - 0.5F, tall, spin, 5 - i, Draw.alpha(0xFF7A28, 0.85F - 0.2F * i), Draw.alpha(0xB83A10, 0.7F - 0.2F * i));
			poses.popPose();
		}
		ladles(poses, out, t);
		slag(poses, out, t);
	}

	/** Somewhere in the sky: which way round, and how far up, both in degrees. */
	private static void aim(PoseStack poses, float round, float up, float far) {
		poses.rotate(new Quaternionf().rotationY(-round * Mth.DEG_TO_RAD).rotateX(-up * Mth.DEG_TO_RAD));
		poses.translate(0, 0, far);
	}

	/** The one that she was making. She never got as far as lighting it properly. */
	private static void sun(PoseStack poses, SubmitNodeCollector out, float t) {
		poses.pushPose();
		aim(poses, 205, 38, FAR - 6);
		float beat = 0.5F + 0.5F * Mth.sin(t * 0.03F);
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 112, 112, 0, Draw.alpha(0xFF6A20, 0.5F + 0.15F * beat));
		Draw.panel(poses, out, MagusRenderTypes.sky("corona", true), 74, 74, t * 0.02F, Draw.alpha(0xFF9A40, 0.45F));
		poses.translate(0, 0, -0.6F);
		Draw.panel(poses, out, MagusRenderTypes.sky("cold_sun", false), 46, 46, 0, 0xFFFFFFFF);
		poses.translate(0, 0, -0.6F);
		Draw.panel(poses, out, MagusRenderTypes.sky("cold_sun_fire", true), 46, 46, 0, Draw.alpha(0xFFFFFF, 0.65F + 0.35F * beat));
		// What she was still holding it in.
		poses.translate(0, 0, -0.6F);
		poses.rotate(new Quaternionf().rotationX(1.25F).rotateY(0.25F));
		Draw.panel(poses, out, MagusRenderTypes.sky("ring", true), 70, 70, -t * 0.02F, Draw.alpha(0xFF8A30, 0.8F));
		poses.popPose();
	}

	/** Metal that got spilt a very long time ago, and hasn't come down. */
	private static void rivers(PoseStack poses, SubmitNodeCollector out, float t) {
		for (int i = 0; i < 4; i++) {
			int which = i;
			for (int layer = 0; layer < 2; layer++) {
				float wide = layer == 0 ? 20 : 7;
				int colour = layer == 0 ? 0xE0481A : 0xFFD070;
				Draw.geometry(poses, out, MagusRenderTypes.sky("glow", true), (pose, vc) -> {
					int n = 56;
					for (int j = 0; j < n; j++) {
						for (int end = 0; end < 2; end++) {
							for (int edge = 0; edge < 2; edge++) {
								float k = (float) (j + end) / n;
								Vec3 at = river(which, k, t);
								Vec3 way = river(which, k + 0.004F, t).subtract(river(which, k - 0.004F, t));
								Vec3 to = at.add(way.cross(at).normalize().scale((edge == end ? -1 : 1) * wide * (0.6 + 0.4 * Math.sin(k * 28 + t * 0.02 + which))));
								Draw.vertex(pose, vc, (float) to.x, (float) to.y, (float) to.z, 0.5F, edge == end ? 0 : 1, Draw.alpha(colour, flow(which, k, t)));
							}
						}
					}
				});
			}
		}
	}

	private static Vec3 river(int which, float k, float t) {
		double round = which * 1.7 + k * 2.6 + 0.08 * Math.sin(t * 0.004 + which);
		double up = 0.5 + 0.17 * which + 0.16 * Math.sin(k * 9 + which * 2 + t * 0.006) + 0.07 * Math.sin(k * 23 - t * 0.011);
		return new Vec3(Math.cos(round) * Math.cos(up), Math.sin(up), Math.sin(round) * Math.cos(up)).scale(FAR - 9);
	}

	private static float flow(int which, float k, float t) {
		float ends = Mth.clamp(Math.min(k, 1 - k) * 6, 0, 1);
		return ends * (0.42F + 0.3F * Mth.sin(k * 14 - t * 0.05F + which));
	}

	/** They hang down out of the smoke, and every so often one of them pours. */
	private static void ladles(PoseStack poses, SubmitNodeCollector out, float t) {
		for (int i = 0; i < 7; i++) {
			float near = FAR - 46 - 9 * (i % 3);
			float size = 26 + 9 * (i * 5 % 4);
			float turn = (t + i * 977) % 1400;
			float tip = turn > 900 && turn < 1300 ? Mth.clamp(Math.min(turn - 900, 1300 - turn) / 60, 0, 1) : 0;
			poses.pushPose();
			aim(poses, i * 51.4F + 20, 0, near);
			poses.translate(0, 92, 0);
			poses.rotate(new Quaternionf().rotationZ(0.035F * Mth.sin(t * 0.008F + i * 2)));
			poses.translate(0, -size * 2, 0);
			// It is the pot that the chain is painted on, so the whole thing leans.
			poses.rotate(new Quaternionf().rotationZ(0.13F * tip));
			Draw.panel(poses, out, MagusRenderTypes.sky("sky_ladle", false), size * 0.5F, size * 2, 0, 0xFFFFFFFF);
			poses.translate(0, 0, -0.5F);
			Draw.panel(poses, out, MagusRenderTypes.sky("sky_ladle_fire", true), size * 0.5F, size * 2, 0, Draw.alpha(0xFFFFFF, 0.8F + 0.2F * tip));
			poses.translate(0, -size * 1.02F, 0);
			Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), size * 0.7F, size * 0.4F, 0, Draw.alpha(0xFF8A30, 0.4F + 0.5F * tip));
			if (tip > 0.3F) {
				float k = (tip - 0.3F) / 0.7F;
				poses.translate(-size * 0.4F, -60, -0.5F);
				Draw.panel(poses, out, MagusRenderTypes.sky("solid", true), 0.9F * k, 60, 0, Draw.alpha(0xFFD880, 0.95F * k));
				Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 7 * k, 74, 0, Draw.alpha(0xFF6A20, 0.9F * k));
			}
			poses.popPose();
		}
	}

	/** Bits of the sky, coming off. */
	private static void slag(PoseStack poses, SubmitNodeCollector out, float t) {
		for (int i = 0; i < 5; i++) {
			float span = 130 + 37 * i;
			int turn = (int) ((t + i * 61) / span);
			float k = ((t + i * 61) % span) / 34;
			if (k > 1) {
				continue;
			}
			java.util.Random random = new java.util.Random(turn * 7919L + i * 104729L);
			double round = random.nextDouble() * Math.PI * 2;
			double up = 0.5 + random.nextDouble() * 0.6;
			double across = (random.nextDouble() - 0.5) * 0.9;
			Vec3 head = place(round + across * k, up - 0.55 * k);
			Vec3 tail = place(round + across * Math.max(0, k - 0.22), up - 0.55 * Math.max(0, k - 0.22));
			Vec3 side = head.subtract(tail).cross(head).normalize().scale(1.1);
			float fade = Mth.sin(k * Mth.PI);
			Draw.geometry(poses, out, MagusRenderTypes.sky("solid", true), (pose, vc) -> {
				Draw.vertex(pose, vc, (float) tail.x, (float) tail.y, (float) tail.z, 0.5F, 0, Draw.alpha(FIRE, 0));
				Draw.vertex(pose, vc, (float) tail.x, (float) tail.y, (float) tail.z, 0.5F, 0, Draw.alpha(FIRE, 0));
				Draw.vertex(pose, vc, (float) (head.x + side.x), (float) (head.y + side.y), (float) (head.z + side.z), 0.5F, 1, Draw.alpha(HOT, fade));
				Draw.vertex(pose, vc, (float) (head.x - side.x), (float) (head.y - side.y), (float) (head.z - side.z), 0.5F, 1, Draw.alpha(HOT, fade));
			});
		}
	}

	private static Vec3 place(double round, double up) {
		return new Vec3(Math.cos(round) * Math.cos(up), Math.sin(up), Math.sin(round) * Math.cos(up)).scale(FAR - 40);
	}
}
