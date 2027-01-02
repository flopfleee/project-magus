package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.HourMob;
import flopfleee.projectmagus.entity.StillKingEntity;
import flopfleee.projectmagus.entity.StillKingEntity.Act;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.hour.Palace;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Light that hasn't got here yet, rain that hasn't landed, and whatever he's doing about the time. */
public final class HourFx {
	private static final int GOLD = 0xFFDC90, PALE = 0xFFF4D8, BLUE = 0xB8C8FF, BRONZE = 0xB8803C, AMBER = 0xFFA848, NIGHT = 0x0A0A1E;
	private static final float FAR = 200;
	/** How long it has been going for, or if it isn't, how far everything still has to go back. */
	private static float flow, before, rain, rainBefore;
	private static StillKingEntity king;

	private HourFx() {
	}

	/** Ticks since time started, or less and less than that, if it has just stopped again. */
	public static float gone() {
		return Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), before, flow);
	}

	private static void sparks(Vec3 at, int count, double spread, double speed, int from, int to, int life) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, at.add(scatter(spread))).speed(scatter(speed)).tint(from, to).size(0.16F + RANDOM.nextFloat() * 0.14F, 0.02F).life(life + RANDOM.nextInt(life)).drag(0.92F).spawn();
		}
	}

	private static void dust(Vec3 at, int count, double reach) {
		for (int i = 0; i < count; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2;
			MagusParticle.of(MagusParticles.SMOKE, at.add(Math.cos(a) * reach * 0.7, 0.2, Math.sin(a) * reach * 0.7)).solid().speed(new Vec3(Math.cos(a) * 0.1, 0.04, Math.sin(a) * 0.1)).tint(0xD8C8A8, 0x8A7C68).size(0.5F, 1.6F).alpha(0.6F).life(20 + RANDOM.nextInt(16)).drag(0.9F).spawn();
		}
	}

	/** A ring on the floor with a hand going round it. When it gets to the top, that's when. */
	private static void mark(Vec3 pos, int ticks, float reach, int colour) {
		add(pos, ticks, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.07, 0);
			float fade = Mth.clamp(age / 3, 0, 1);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), reach * (0.35F + 0.65F * t), 0, Draw.alpha(0x1A1004, 0.65F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach, 0, Draw.alpha(colour, 0.95F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), reach * 0.94F, 0, Draw.alpha(colour, 0.55F * fade));
			wedge(poses, out, MagusRenderTypes.glow("solid"), -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * t, 0, reach * 0.9F, Draw.alpha(colour, 0.22F * fade), Draw.alpha(colour, 0.34F * fade));
		});
	}

	/** A slice of something round, lying on the floor. */
	private static void wedge(PoseStack poses, SubmitNodeCollector out, RenderType type, double from, double to, float in, float reach, int middle, int rim) {
		int cuts = Math.max(1, (int) Math.ceil(Math.abs(to - from) / 0.14));
		Draw.geometry(poses, out, type, (pose, vc) -> {
			for (int i = 0; i < cuts; i++) {
				double a = from + (to - from) * i / cuts, b = from + (to - from) * (i + 1) / cuts;
				Draw.vertex(pose, vc, (float) Math.cos(a) * in, 0, (float) Math.sin(a) * in, 0, 0, middle);
				Draw.vertex(pose, vc, (float) Math.cos(a) * reach, 0, (float) Math.sin(a) * reach, 0, 1, rim);
				Draw.vertex(pose, vc, (float) Math.cos(b) * reach, 0, (float) Math.sin(b) * reach, 1, 1, rim);
				Draw.vertex(pose, vc, (float) Math.cos(b) * in, 0, (float) Math.sin(b) * in, 1, 0, middle);
			}
		});
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case 1 -> {
				boolean on = more.x > 0;
				ScreenFx.flash(pos, on ? GOLD : 0xC8D0E8, 0.4F, 14);
				add(pos, 26, (poses, out, t, age, camera, facing) -> {
					float r = 40 * (on ? Draw.easeOut(t) : 1 - Draw.easeOut(t)), fade = Mth.sin(t * Mth.PI);
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), Math.max(0.1F, r), 0, Draw.alpha(on ? GOLD : BLUE, fade));
					Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r, 5, 0, 12, Draw.alpha(on ? GOLD : BLUE, 0.45F * fade), Draw.alpha(on ? GOLD : BLUE, 0));
				});
			}
			case 2 -> {
				add(pos, 10, (poses, out, t, age, camera, facing) -> {
					Draw.sprite(poses, out, MagusRenderTypes.glow("mandala_clock"), facing, Vec3.ZERO, 0.5F + 0.6F * t, -age * 9, Draw.alpha(GOLD, 1 - t));
					Draw.sprite(poses, out, MagusRenderTypes.glow("crescent"), facing, Vec3.ZERO, 0.9F, 40 + age * 14, Draw.alpha(PALE, 1 - t));
				});
				sparks(pos, 10, 0.15, 0.12, PALE, BRONZE, 8);
			}
			case 3, 13 -> slam(pos, (float) more.x, what == 13);
			case 4 -> {
				add(pos, 14, (poses, out, t, age, camera, facing) -> Draw.sprite(poses, out, MagusRenderTypes.glow("mandala_clock"), facing, camera.normalize().scale(more.x * 0.7 + 0.2), 0.55F + 0.15F * t, 0, Draw.alpha(BLUE, 0.9F * (1 - t))));
				sparks(pos, 4, more.x * 0.5, 0.01, 0xFFFFFF, BLUE, 12);
			}
			case 5 -> {
				flare(pos, 10, 1.6F + (float) more.x, PALE);
				sparks(pos, 26, more.x * 0.5, 0.25, 0xFFFFFF, GOLD, 12);
				ScreenFx.shake(pos, 1.4F, 8);
			}
			case 8 -> {
				float reach = (float) more.x;
				int ticks = (int) more.y;
				ScreenFx.flash(pos, 0xC8D0E8, 0.5F, 12);
				add(pos, ticks, (poses, out, t, age, camera, facing) -> {
					float r = reach * Draw.easeOut(Math.min(1, age / 6)), fade = Mth.clamp((1 - t) * 6, 0, 1);
					poses.translate(0, 0.08, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), r, 0, Draw.alpha(GOLD, 0.55F * fade));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r, 0, Draw.alpha(PALE, 0.9F * fade));
					Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r, 3.5F * (1 - t), 0, 10, Draw.alpha(GOLD, 0.5F * fade), Draw.alpha(GOLD, 0));
					wedge(poses, out, MagusRenderTypes.glow("solid"), -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * (1 - t), r * 0.86F, r * 0.92F, Draw.alpha(PALE, 0.8F * fade), Draw.alpha(PALE, 0.8F * fade));
				});
			}
			case 9 -> opening(pos, more);
			case 10 -> {
				flare(pos.add(0, 1, 0), 14, 2, PALE);
				shockwave(pos, 14, 2.4F, 0.5F, GOLD);
				sparks(pos.add(0, 1, 0), 26, 0.4, 0.1, PALE, GOLD, 12);
			}
			case 11 -> {
				flare(pos, 12, 1, GOLD);
				sparks(pos, 18, 0.15, 0.09, PALE, GOLD, 12);
			}
			case 12 -> mark(pos, (int) more.y, (float) more.x, AMBER);
			case 14 -> ring(pos, (float) more.x, (float) more.y, (float) more.z);
			case 15 -> {
				float reach = (float) more.x, yaw = (float) Math.toRadians(more.z + 90), half = (float) Math.toRadians(HourMob.ARC_HALF);
				add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.08, 0);
					float fade = Mth.clamp(age / 3, 0, 1);
					wedge(poses, out, MagusRenderTypes.glow("solid"), yaw - half, yaw + half, 0.6F, reach, Draw.alpha(AMBER, 0.08F * fade), Draw.alpha(AMBER, (0.2F + 0.3F * t) * fade));
					wedge(poses, out, MagusRenderTypes.glow("solid"), yaw - half, yaw - half + 2 * half * t, reach * 0.94F, reach, Draw.alpha(PALE, 0.9F * fade), Draw.alpha(PALE, 0.9F * fade));
				});
			}
			case 16 -> {
				float reach = (float) more.x, yaw = (float) Math.toRadians(more.z + 90), half = (float) Math.toRadians(HourMob.ARC_HALF);
				ScreenFx.shake(pos, 2.4F, 10);
				add(pos.add(0, 1.4, 0), 12, (poses, out, t, age, camera, facing) -> {
					float go = Draw.easeOut(Math.min(1, age / 5)), fade = 1 - t;
					for (int i = 0; i < 2; i++) {
						poses.pushPose();
						poses.translate(0, i * 0.3, 0);
						wedge(poses, out, MagusRenderTypes.glow("solid"), yaw + half, yaw + half - 2 * half * go, reach * (0.45F + 0.1F * i), reach, Draw.alpha(AMBER, 0), Draw.alpha(i == 0 ? AMBER : PALE, 0.6F * fade));
						poses.popPose();
					}
				});
				for (int i = 0; i < 26; i++) {
					double a = yaw - half + 2 * half * RANDOM.nextDouble();
					Vec3 way = new Vec3(Math.cos(a), 0, Math.sin(a));
					MagusParticle.of(MagusParticles.STREAK, pos.add(way.scale(reach * 0.8)).add(0, 1, 0)).speed(way.scale(0.2).add(scatter(0.05))).tint(PALE, AMBER).size(0.4F, 0.05F).life(10 + RANDOM.nextInt(8)).drag(0.88F).spawn();
				}
				dust(pos, 22, reach);
			}
			case 17 -> add(pos, 7, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), List.of(Vec3.ZERO, more), camera, 0.03F + 0.05F * t, 0.01F, Draw.alpha(AMBER, 0.9F), Draw.alpha(AMBER, 0.2F)));
			case 18 -> {
				ScreenFx.shake(pos, 2, 8);
				shockwave(pos, 9, (float) more.x, 0.4F, AMBER);
				dust(pos, 10, more.x);
				shards(pos, 9, 0.5);
			}
			case 19 -> {
				mark(pos, (int) more.y, (float) more.x, BLUE);
				add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> Draw.sprite(poses, out, MagusRenderTypes.glow("silhouette"), facing, new Vec3(0, 1, 0), 1, 0, Draw.alpha(BLUE, 0.3F + 0.4F * t)));
			}
			case 20 -> {
				float r = (float) more.x;
				add(pos.add(0, 1, 0), 9, (poses, out, t, age, camera, facing) -> {
					for (int i = 0; i < 2; i++) {
						poses.pushPose();
						poses.rotateDegrees(Axis.YP, 90 * i + 20);
						poses.rotateDegrees(Axis.ZP, 35);
						Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), r * (0.9F + 0.4F * t), age * 24, Draw.alpha(i == 0 ? PALE : BLUE, 1 - t));
						poses.popPose();
					}
				});
				sparks(pos.add(0, 1, 0), 14, 0.5, 0.14, 0xFFFFFF, BLUE, 8);
			}
			default -> his(what, pos, more, entity);
		}
	}

	private static void shards(Vec3 pos, int count, double spread) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(spread)).add(0, 0.2, 0)).solid().speed(scatter(0.16).add(0, 0.25 + 0.25 * RANDOM.nextFloat(), 0)).tint(0xE0D0B0, 0x9A8870).size(0.3F, 0.16F).life(20 + RANDOM.nextInt(14)).gravity(0.9F).spin(0.3F).spawn();
		}
	}

	private static void slam(Vec3 pos, float reach, boolean big) {
		ScreenFx.shake(pos, big ? 6 : 3.4F, 16);
		shockwave(pos, 14, reach * 1.2F, 0.7F, AMBER);
		flare(pos.add(0, 0.6, 0), 10, reach * 0.9F, PALE);
		dust(pos, big ? 44 : 26, reach);
		shards(pos, big ? 34 : 18, reach * 0.3);
		add(pos, 60, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.06, 0);
			float fade = (1 - t) * (1 - t);
			Draw.disc(poses, out, MagusRenderTypes.haze("cracks"), reach, 20, Draw.alpha(0x1A1410, 0.85F * (1 - t)));
			Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), reach, 20, Draw.alpha(AMBER, fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), reach * 0.9F, 0, Draw.alpha(GOLD, 0.7F * fade));
		});
	}

	/** Goes outwards along the floor, and it's only as high as a step. */
	private static void ring(Vec3 pos, float far, float speed, float from) {
		add(pos, (int) ((far - from) / speed), (poses, out, t, age, camera, facing) -> {
			float r = from + age * speed, fade = Mth.clamp((1 - t) * 5, 0, 1);
			poses.translate(0, 0.03, 0);
			Draw.tube(poses, out, MagusRenderTypes.glow("solid"), r, r, 0.8F, 0, 1, Draw.alpha(AMBER, 0.75F * fade), Draw.alpha(PALE, 0.12F * fade));
			Draw.tube(poses, out, MagusRenderTypes.haze("solid"), r - 0.25F, r - 0.25F, 0.45F, 0, 1, Draw.alpha(0x6A5438, 0.9F * fade), Draw.alpha(0x6A5438, 0));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r * 1.04F, 0, Draw.alpha(PALE, 0.9F * fade));
		});
	}

	/** The clock on the wall gets a good deal bigger, and you're standing at the edge of it. */
	private static void opening(Vec3 pos, Vec3 way) {
		float yaw = (float) Math.atan2(way.x, way.z);
		add(pos.add(way.scale(0.1)), Hour.OPENING + 6, (poses, out, t, age, camera, facing) -> {
			Draw.ordered();
			poses.rotate(new Quaternionf().rotationY(yaw));
			poses.translate(0, 0, 0.02);
			float k = Draw.easeOut(Math.min(1, age / 36)), size = 0.4F + 2.6F * k + (age > Hour.OPENING - 6 ? (age - Hour.OPENING + 6) * 0.6F : 0);
			Draw.panel(poses, out, MagusRenderTypes.haze("great_clock"), size, size, 0, Draw.alpha(0xFFFFFF, 0.9F * k));
			poses.translate(0, 0, 0.03);
			// Both of them go round, slower and slower, and then neither of them does.
			float turn = 720 * (1 - k);
			needle(poses, out, turn, size * 0.78F, size * 0.05F, 0xFF2C283E);
			needle(poses, out, turn / 12, size * 0.52F, size * 0.08F, 0xFF2C283E);
			Draw.panel(poses, out, MagusRenderTypes.glow("ring"), size * 1.14F, size * 1.14F, age, Draw.alpha(GOLD, 0.9F * k));
			Draw.panel(poses, out, MagusRenderTypes.glow("glow"), size * 1.6F, size * 1.6F, 0, Draw.alpha(GOLD, 0.4F * k));
		});
		later(Hour.OPENING - 4, () -> ScreenFx.flash(pos, PALE, 1, 18));
	}

	private static void needle(PoseStack poses, SubmitNodeCollector out, float turn, float length, float wide, int colour) {
		poses.pushPose();
		poses.rotateDegrees(Axis.ZP, -turn);
		Draw.geometry(poses, out, MagusRenderTypes.haze("solid"), (pose, vc) -> {
			float l = length, w = wide;
			float[][] parts = {{-w * 0.5F, -l * 0.16F, w * 0.5F, l * 0.7F, w * 0.4F}, {-w, l * 0.55F, w, l, 0.002F}};
			for (float[] p : parts) {
				Draw.vertex(pose, vc, p[0], p[1], 0, 0, 0, colour);
				Draw.vertex(pose, vc, p[2], p[1], 0, 1, 0, colour);
				Draw.vertex(pose, vc, p[4], p[3], 0, 1, 1, colour);
				Draw.vertex(pose, vc, -p[4], p[3], 0, 0, 1, colour);
			}
		});
		poses.popPose();
	}

	// ------------------------------------------------------------------ his

	private static void his(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case StillKingEntity.FX_ARRIVE -> {
				shockwave(pos, 40, 18, 0.6F, GOLD);
				for (int i = 0; i < 60; i++) {
					MagusParticle.of(MagusParticles.WISP, pos.add(scatter(7)).add(0, 3, 0)).speed(new Vec3(0, -0.01, 0)).tint(GOLD, BRONZE).size(0.12F, 0.1F).life(70 + RANDOM.nextInt(40)).drag(1).spawn();
				}
			}
			case StillKingEntity.FX_SWEEP -> sweep(pos, more.x, more.y > 0, (float) more.z);
			case StillKingEntity.FX_SLICE -> {
				float reach = (float) more.z;
				double a = -Math.PI + more.x * Math.PI / 6;
				add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.08, 0);
					float fade = Mth.clamp(age / 3, 0, 1);
					wedge(poses, out, MagusRenderTypes.glow("solid"), a + 0.02, a + Math.PI / 6 - 0.02, 2.5F, reach, Draw.alpha(AMBER, (0.08F + 0.22F * t) * fade), Draw.alpha(AMBER, (0.2F + 0.4F * t) * fade));
					wedge(poses, out, MagusRenderTypes.glow("solid"), a + 0.02, a + Math.PI / 6 - 0.02, 2.5F + (reach - 2.5F) * t - 0.2F, 2.5F + (reach - 2.5F) * t + 0.1F, Draw.alpha(PALE, 0.8F * fade), Draw.alpha(PALE, 0.8F * fade));
				});
			}
			case StillKingEntity.FX_STRUCK -> {
				float reach = (float) more.z;
				double a = -Math.PI + more.x * Math.PI / 6, mid = a + Math.PI / 12;
				ScreenFx.shake(pos.add(Math.cos(mid) * reach * 0.6, 0, Math.sin(mid) * reach * 0.6), 2.2F, 7);
				add(pos, 14, (poses, out, t, age, camera, facing) -> {
					float fade = 1 - t, tall = 5.5F * Draw.easeOut(Math.min(1, age / 4)) * (1 - 0.4F * t);
					poses.translate(0, 0.1, 0);
					wedge(poses, out, MagusRenderTypes.glow("solid"), a, a + Math.PI / 6, 2.5F, reach, Draw.alpha(PALE, 0.55F * fade), Draw.alpha(AMBER, 0.85F * fade));
					Draw.geometry(poses, out, MagusRenderTypes.glow("curtain"), (pose, vc) -> {
						for (int ring = 1; ring <= 4; ring++) {
							float r = 2.5F + (reach - 2.5F) * ring / 4.2F;
							for (int k = 0; k < 4; k++) {
								double b = a + Math.PI / 6 * k / 4, c = a + Math.PI / 6 * (k + 1) / 4;
								int low = Draw.alpha(PALE, 0.85F * fade), high = Draw.alpha(BRONZE, 0);
								Draw.vertex(pose, vc, (float) Math.cos(b) * r, 0, (float) Math.sin(b) * r, k / 4F, 1, low);
								Draw.vertex(pose, vc, (float) Math.cos(c) * r, 0, (float) Math.sin(c) * r, (k + 1) / 4F, 1, low);
								Draw.vertex(pose, vc, (float) Math.cos(c) * r, tall, (float) Math.sin(c) * r, (k + 1) / 4F, 0, high);
								Draw.vertex(pose, vc, (float) Math.cos(b) * r, tall, (float) Math.sin(b) * r, k / 4F, 0, high);
							}
						}
					});
				});
				for (int i = 0; i < 14; i++) {
					double b = a + RANDOM.nextDouble() * Math.PI / 6, r = 3 + RANDOM.nextDouble() * (reach - 3);
					MagusParticle.of(MagusParticles.STREAK, pos.add(Math.cos(b) * r, 0.2, Math.sin(b) * r)).speed(new Vec3(0, 0.3 + 0.3 * RANDOM.nextFloat(), 0)).tint(PALE, AMBER).size(0.4F, 0.05F).life(12 + RANDOM.nextInt(10)).drag(0.92F).spawn();
				}
			}
			case StillKingEntity.FX_LINE -> {
				double far = more.horizontalDistance();
				add(pos, 17, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.08, 0);
					poses.rotate(new Quaternionf().rotationY((float) Math.atan2(more.x, more.z)));
					float end = (float) far * Draw.easeOut(Math.min(1, age / 6)), w = (float) StillKingEntity.LUNGE, fade = Mth.clamp(age / 3, 0, 1);
					Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
						int near = Draw.alpha(AMBER, 0.42F * fade), off = Draw.alpha(AMBER, 0.06F);
						Draw.vertex(pose, vc, -w, 0, 0, 0, 0, near);
						Draw.vertex(pose, vc, w, 0, 0, 1, 0, near);
						Draw.vertex(pose, vc, w, 0, end, 1, 1, off);
						Draw.vertex(pose, vc, -w, 0, end, 0, 1, off);
					});
				});
			}
			case StillKingEntity.FX_CUT -> {
				ScreenFx.shake(pos, 1.6F, 8);
				double yaw = Math.atan2(more.x, more.z);
				for (int n = 0; n < 4; n++) {
					int step = n;
					later(n * 3, () -> add(pos.add(more.scale(step / 4.0)).add(0, 1.6, 0), 12, (poses, out, t, age, camera, facing) -> {
						poses.rotate(new Quaternionf().rotationY((float) yaw));
						poses.rotateDegrees(Axis.ZP, step % 2 == 0 ? 24 : -24);
						float go = Draw.easeOut(Math.min(1, age / 5));
						wedge(poses, out, MagusRenderTypes.glow("solid"), 0, Math.PI * go, 1.6F, 3.8F, Draw.alpha(AMBER, 0), Draw.alpha(PALE, 0.8F * (1 - t)));
						wedge(poses, out, MagusRenderTypes.glow("solid"), 0, Math.PI * go, 3.6F, 3.9F, Draw.alpha(0xFFFFFF, 0.9F * (1 - t)), Draw.alpha(GOLD, 0.9F * (1 - t)));
					}));
				}
			}
			case StillKingEntity.FX_GHOST -> {
				Entity who = Minecraft.getInstance().level.getEntity((int) more.x);
				add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> {
					float fade = Mth.clamp(age / 4, 0, 1);
					Draw.sprite(poses, out, MagusRenderTypes.glow("silhouette"), facing, new Vec3(0, 1, 0), 1.05F, 0, Draw.alpha(BLUE, (0.5F + 0.4F * t) * fade));
					Draw.sprite(poses, out, MagusRenderTypes.glow("mandala_clock"), facing, new Vec3(0, 1, 0), 1.9F - 0.6F * t, -age * 8, Draw.alpha(GOLD, 0.8F * fade));
					if (who != null) {
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(new Vec3(0, 1, 0), who.getBoundingBox().getCenter().subtract(pos)), camera, 0.1F + 0.2F * t, 0.06F, Draw.alpha(BLUE, 0.9F * fade), Draw.alpha(GOLD, 0.7F * fade));
					}
				});
			}
			case StillKingEntity.FX_RECALLED -> {
				List<Vec3> line = List.of(Vec3.ZERO, more.scale(0.5), more);
				add(pos.add(0, 1, 0), 12, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.9F * (1 - t), 0.9F * (1 - t), Draw.alpha(BLUE, 1 - t), Draw.alpha(PALE, 1 - t)));
				flare(pos.add(more).add(0, 1, 0), 12, 2, PALE);
			}
			case StillKingEntity.FX_BLAST -> {
				slam(pos, (float) more.x, false);
				add(pos, 16, (poses, out, t, age, camera, facing) -> Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), (float) more.x, (float) more.x * 0.7F, 7 * Draw.easeOut(t), age * 0.03F, 6, Draw.alpha(PALE, 1 - t), Draw.alpha(AMBER, 0)));
			}
			case StillKingEntity.FX_STOPPED -> {
				int ticks = (int) more.x;
				ScreenFx.flash(pos, 0xB8C0D8, 0.7F, 20);
				add(pos, ticks, (poses, out, t, age, camera, facing) -> {
					float fade = Math.min(1, (1 - t) * 5) * Math.min(1, age / 3);
					poses.translate(0, 0.09, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("solid"), (float) more.z, 0, Draw.alpha(0x9AA0B4, 0.16F * fade));
					Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), (float) more.z, 0, Draw.alpha(BLUE, 0.8F * fade));
				});
				for (int i = 0; i < 90; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(scatter(more.z * 0.7)).add(0, 3, 0)).speed(Vec3.ZERO).tint(0xFFFFFF, BLUE).size(0.09F, 0.09F).life(ticks).drag(1).spawn();
				}
			}
			case StillKingEntity.FX_WIND -> add(pos, (int) more.x, (poses, out, t, age, camera, facing) -> {
				if (king == null || king.act() != Act.WIND_BACK) {
					return;
				}
				float fade = Mth.clamp(age / 10, 0, 1) * Mth.clamp((1 - t) * 10, 0, 1);
				poses.translate(0, 0.1, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), 6, -age * 4, Draw.alpha(GOLD, 0.9F * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 7 - 6 * ((age * 0.03F) % 1), 0, Draw.alpha(PALE, 0.8F * fade));
				for (int i = 0; i < 3; i++) {
					poses.pushPose();
					poses.translate(0, 0.6 + i * 1.7, 0);
					poses.rotateDegrees(Axis.XP, 9 * Mth.sin(age * 0.04F + i));
					Draw.disc(poses, out, MagusRenderTypes.glow("spark_ring"), 2.4F + 0.4F * i, -age * (7 - i), Draw.alpha(i == 1 ? BLUE : GOLD, 0.7F * fade));
					poses.popPose();
				}
			});
			case StillKingEntity.FX_UNDONE -> {
				ScreenFx.flash(pos, PALE, 0.6F, 14);
				ScreenFx.shake(pos, 3, 14);
				shockwave(pos.add(0, -2.4, 0), 24, 14, 0.8F, GOLD);
				sparks(pos, 70, 0.8, 0.35, PALE, BRONZE, 22);
				shards(pos, 24, 0.8);
			}
			case StillKingEntity.FX_OPEN -> {
				ScreenFx.shake(pos, 7, 50);
				ScreenFx.flash(pos, 0x8088C0, 0.6F, 50);
				for (int i = 0; i < 120; i++) {
					MagusParticle.of(MagusParticles.STREAK, pos.add(RANDOM.triangle(0, 1), 1 + 7 * RANDOM.nextDouble(), 0.5)).speed(new Vec3(RANDOM.triangle(0, 0.25), RANDOM.triangle(0, 0.1), 0.25 + 0.6 * RANDOM.nextDouble())).tint(0xFFFFFF, 0x6A78D0).size(0.5F, 0.06F).life(40 + RANDOM.nextInt(40)).drag(0.96F).spawn();
				}
			}
			case StillKingEntity.FX_GONE -> {
				flare(pos, 40, 6, PALE);
				for (int i = 0; i < 140; i++) {
					MagusParticle.of(MagusParticles.WISP, pos.add(scatter(1.2)).add(0, RANDOM.triangle(0, 1.6), 0)).speed(new Vec3(RANDOM.triangle(0, 0.03), -0.02 - 0.04 * RANDOM.nextFloat(), RANDOM.triangle(0, 0.03))).tint(PALE, GOLD).size(0.14F, 0.08F).life(60 + RANDOM.nextInt(50)).drag(0.99F).spawn();
				}
			}
			default -> {
			}
		}
	}

	/** One hand, or two of them, lying on the floor and going round. */
	private static void sweep(Vec3 pos, double from, boolean both, float reach) {
		add(pos, StillKingEntity.TURNS, (poses, out, t, age, camera, facing) -> {
			if (king == null || king.act() != Act.SWEEP) {
				return;
			}
			for (int each = 0; each < (both ? 2 : 1); each++) {
				int which = each;
				double at = StillKingEntity.hand(from, age, which == 1);
				float far = reach * (which == 1 ? 0.62F : 1), grown = Mth.clamp(age / 18, 0, 1), fade = Mth.clamp((1 - t) * 10, 0, 1);
				boolean live = age > StillKingEntity.SWEEP_FROM;
				poses.pushPose();
				poses.translate(0, 0.45, 0);
				poses.rotate(new Quaternionf().rotationY((float) (Math.PI / 2 - at)));
				float end = far * Draw.easeOut(grown), w = which == 1 ? 0.7F : 0.5F;
				Draw.geometry(poses, out, MagusRenderTypes.haze("solid"), (pose, vc) -> {
					int c = Draw.alpha(live ? 0xE8C078 : 0x8A7850, fade), d = Draw.alpha(live ? 0xA87434 : 0x5A4C38, fade);
					// A blade with a ridge down the middle of it, so that it isn't just a line.
					for (int side = -1; side <= 1; side += 2) {
						Draw.vertex(pose, vc, 0, 0.3F, 0, 0, 0, c);
						Draw.vertex(pose, vc, side * w * 0.5F, 0, 0, 1, 0, d);
						Draw.vertex(pose, vc, side * w, 0, end * 0.8F, 1, 1, d);
						Draw.vertex(pose, vc, 0, 0.3F, end * 0.8F, 0, 1, c);
						Draw.vertex(pose, vc, 0, 0.3F, end * 0.8F, 0, 0, c);
						Draw.vertex(pose, vc, side * w * 1.8F, 0, end * 0.8F, 1, 0, d);
						Draw.vertex(pose, vc, 0, 0.02F, end, 1, 1, d);
						Draw.vertex(pose, vc, 0, 0.02F, end, 0, 1, c);
					}
				});
				Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
					int c = Draw.alpha(PALE, (live ? 0.9F : 0.4F) * fade), none = Draw.alpha(AMBER, 0);
					float b = which == 1 ? 1 : -1;
					Draw.vertex(pose, vc, 0, 0.05F, 0.5F, 0, 0, c);
					Draw.vertex(pose, vc, 0, 0.05F, end, 1, 0, c);
					Draw.vertex(pose, vc, b * (live ? 3.2F : 0.6F), 0.05F, end * 0.96F, 1, 1, none);
					Draw.vertex(pose, vc, b * 0.3F, 0.05F, 0.5F, 0, 1, none);
				});
				poses.popPose();
			}
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), reach, 0, Draw.alpha(GOLD, 0.3F));
		});
	}

	// ------------------------------------------------------------------ being there

	static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && Hour.here(level);
	}

	static void tick() {
		king = null;
		if (!here()) {
			Hour.clientRunning = false;
			flow = before = 0;
			ClientLevel level = Minecraft.getInstance().level;
			if (level != null && level.getGameTime() % 4 == 0) {
				for (Entity entity : level.entitiesForRendering()) {
					if (entity instanceof StillKingEntity him) {
						king = him;
					}
				}
			}
			return;
		}
		ClientLevel level = Minecraft.getInstance().level;
		LocalPlayer player = Minecraft.getInstance().player;
		Palace.plan(Hour.plan(player));
		Hour.clientRunning = Hour.runs(player);
		before = flow;
		flow = Hour.clientRunning ? Math.min(200, flow + 1) : Math.max(0, Math.min(26, flow) - 2.6F);
		rainBefore = rain;
		rain += Hour.clientRunning ? 1 : 0;
		for (Entity entity : level.entitiesForRendering()) {
			if (entity instanceof StillKingEntity him) {
				king = him;
			}
		}
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		// Dust, in whatever sun there is. It hangs there.
		if (RANDOM.nextInt(3) == 0) {
			Vec3 at = eye.add(RANDOM.triangle(0, 16), RANDOM.triangle(1, 7), RANDOM.triangle(0, 16));
			if (at.y > Palace.FLOOR && level.getBlockState(net.minecraft.core.BlockPos.containing(at)).isAir()) {
				MagusParticle.of(MagusParticles.WISP, at).speed(Hour.clientRunning ? scatter(0.02).add(0, -0.01, 0) : Vec3.ZERO).tint(PALE, GOLD).size(0.045F, 0.04F).life(90 + RANDOM.nextInt(60)).drag(1).spawn();
			}
		}
	}

	static void draw(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float partial) {
		if (!here()) {
			return;
		}
		float t = Mth.lerp(partial, rainBefore, rain);
		Draw.begin(camera.add(0, 100, 0), camera);
		Draw.backdrop();
		sky(poses, out, t);
		rain(poses, out, camera, t);
		face(poses, out, camera, t);
		gate(poses, out, camera, partial, facing);
	}

	/** The sun is half-way down, and so is the lightning. */
	private static void sky(PoseStack poses, SubmitNodeCollector out, float t) {
		int rim = 0xF0C890, high = 0x5A6C98, low = 0x8A7A78;
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR, FAR * 0.8F, -70, 0, 1, Draw.alpha(rim, 1), Draw.alpha(low, 1));
		poses.pushPose();
		poses.translate(0, -70, 0);
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR * 0.8F, 0.5F, -80, 0, 1, Draw.alpha(low, 1), Draw.alpha(0x4A4454, 1));
		poses.popPose();
		Draw.dome(poses, out, MagusRenderTypes.sky("solid", false), FAR, 0, 1, Draw.alpha(rim, 1), Draw.alpha(high, 1));
		// The side that it's going to rain on next.
		Draw.geometry(poses, out, MagusRenderTypes.sky("solid", false), (pose, vc) -> {
			int n = 40;
			for (int i = 0; i < n; i++) {
				float a = Mth.PI * 0.55F * i / n + 3.7F, b = Mth.PI * 0.55F * (i + 1) / n + 3.7F;
				float ka = Mth.sin(Mth.PI * i / n), kb = Mth.sin(Mth.PI * (i + 1) / n), r = FAR - 4;
				for (int half = -1; half <= 1; half += 2) {
					Draw.vertex(pose, vc, Mth.cos(a) * r, 26, Mth.sin(a) * r, 0, 0, Draw.alpha(0x3A3E5C, 0.9F * ka));
					Draw.vertex(pose, vc, Mth.cos(b) * r, 26, Mth.sin(b) * r, 1, 0, Draw.alpha(0x3A3E5C, 0.9F * kb));
					Draw.vertex(pose, vc, Mth.cos(b) * r * (half > 0 ? 0.72F : 1), 26 + (half > 0 ? 110 : -46), Mth.sin(b) * r * (half > 0 ? 0.72F : 1), 1, 1, Draw.alpha(0x4A5074, 0));
					Draw.vertex(pose, vc, Mth.cos(a) * r * (half > 0 ? 0.72F : 1), 26 + (half > 0 ? 110 : -46), Mth.sin(a) * r * (half > 0 ? 0.72F : 1), 0, 1, Draw.alpha(0x4A5074, 0));
				}
			}
		});
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationY(1.1F).rotateX(-0.045F));
		poses.translate(0, 0, FAR - 12);
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 150, 90, 0, Draw.alpha(0xFFB060, 0.55F));
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 62, 62, 0, Draw.alpha(0xFFE0A0, 0.8F));
		poses.translate(0, 0, -0.5F);
		Draw.panel(poses, out, MagusRenderTypes.sky("orb", false), 17, 17, 0, 0xFFFFF0C8);
		poses.popPose();
		// Somebody else's clock, or his, a very long way up.
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationY(-0.6F).rotateX(-0.95F));
		poses.translate(0, 0, FAR - 20);
		Draw.panel(poses, out, MagusRenderTypes.sky("mandala_clock", true), 82, 82, 0, Draw.alpha(0xFFE8C0, 0.3F));
		Draw.panel(poses, out, MagusRenderTypes.sky("ring", true), 94, 94, 0, Draw.alpha(0xFFE8C0, 0.26F));
		for (int i = 0; i < 2; i++) {
			poses.pushPose();
			poses.rotateDegrees(Axis.ZP, i == 0 ? 2 - t * 0.02F : 5);
			poses.translate(0, i == 0 ? 33 : 22, -0.2);
			Draw.panel(poses, out, MagusRenderTypes.sky("solid", true), i == 0 ? 1 : 1.6F, i == 0 ? 33 : 22, 0, Draw.alpha(0xFFF0D0, 0.34F));
			poses.popPose();
		}
		poses.popPose();
		for (int i = 0; i < 3; i++) {
			poses.pushPose();
			poses.translate(0, -24 + 26 * i, 0);
			Draw.tube(poses, out, MagusRenderTypes.sky("dusk_mist", false), FAR - 16 - 8 * i, (FAR - 16) * 0.92F, 46 + 14 * i, t * 0.0002F + i * 0.37F, 3, Draw.alpha(i == 0 ? 0xF8D8B0 : i == 1 ? 0xE8B8A0 : 0xB0A0B8, 0.6F), Draw.alpha(0x8A8CB0, 0.3F));
			poses.popPose();
		}
		// It struck, and it hasn't finished.
		java.util.Random r = new java.util.Random(12);
		List<Vec3> bolt = new ArrayList<>();
		double a = 4.45, y = 88;
		while (y > -8) {
			bolt.add(new Vec3(Math.cos(a) * (FAR - 24), y, Math.sin(a) * (FAR - 24)));
			a += (r.nextDouble() - 0.5) * 0.09;
			y -= 5 + 6 * r.nextDouble();
		}
		float flash = Hour.clientRunning ? Math.max(0, 1 - flow / 12) : 1;
		Draw.ribbon(poses, out, MagusRenderTypes.sky("solid", true), bolt, Vec3.ZERO, 0.9F, 0.4F, Draw.alpha(0xF4F0FF, flash), Draw.alpha(0xF4F0FF, flash));
		Draw.ribbon(poses, out, MagusRenderTypes.sky("streak", true), bolt, Vec3.ZERO, 7, 4, Draw.alpha(0xA8B0FF, 0.8F * flash), Draw.alpha(0xA8B0FF, 0.8F * flash));
		for (int f = 0; f < 3; f++) {
			List<Vec3> fork = new ArrayList<>();
			Vec3 at = bolt.get(3 + f * 2);
			double b = Math.atan2(at.z, at.x), up = at.y, lean = f % 2 == 0 ? 0.05 : -0.05;
			for (int i = 0; i < 6; i++) {
				fork.add(new Vec3(Math.cos(b) * (FAR - 24), up, Math.sin(b) * (FAR - 24)));
				b += lean + (r.nextDouble() - 0.5) * 0.05;
				up -= 3 + 4 * r.nextDouble();
			}
			Draw.ribbon(poses, out, MagusRenderTypes.sky("solid", true), fork, Vec3.ZERO, 0.5F, 0.1F, Draw.alpha(0xE0E0FF, 0.9F * flash), Draw.alpha(0xE0E0FF, 0.5F * flash));
		}
	}

	private static boolean wet(double x, double z) {
		int a = Palace.room(x), b = Palace.room(z);
		Palace.Room sort = Palace.sort(a, b);
		return sort == Palace.Room.GARDEN || sort == Palace.Room.BATTLE || sort == Palace.Room.GATE || sort == Palace.Room.COLOSSUS || sort == Palace.Room.RIFT || sort == Palace.Room.VAULT;
	}

	/** Every drop of it has somewhere to be. */
	private static void rain(PoseStack poses, SubmitNodeCollector out, Vec3 camera, float t) {
		int reach = 13, cx = (int) Math.floor(camera.x), cz = (int) Math.floor(camera.z);
		Draw.geometry(poses, out, MagusRenderTypes.glow("streak"), (pose, vc) -> {
			for (int x = cx - reach; x <= cx + reach; x++) {
				for (int z = cz - reach; z <= cz + reach; z++) {
					int h = x * 73428767 ^ z * 912931;
					h = (h ^ h >>> 13) * 1274126177;
					h ^= h >>> 16;
					double dx = x + (h & 255) / 256.0 - camera.x, dz = z + (h >> 8 & 255) / 256.0 - camera.z, d = Math.sqrt(dx * dx + dz * dz);
					if (d > reach || d < 0.6 || !wet(x, z)) {
						continue;
					}
					double tall = 13;
					double y = Palace.FLOOR + Mth.positiveModulo((h >> 16 & 255) / 256.0 * tall - t * 0.75, tall) - camera.y;
					for (int k = 0; k < 2; k++) {
						double up = y + k * tall;
						float fade = (float) Mth.clamp((reach - d) / 4, 0, 1) * (float) Mth.clamp((d - 0.6) / 1.5, 0, 1);
						float sx = (float) (-dz / d) * 0.022F, sz = (float) (dx / d) * 0.022F, len = Hour.clientRunning ? 0.9F : 0.34F;
						int top = Draw.alpha(0xE8F0FF, 0.16F * fade), low = Draw.alpha(0xFFFFFF, 0.95F * fade);
						Draw.vertex(pose, vc, (float) dx - sx, (float) up, (float) dz - sz, 0.2F, 0, low);
						Draw.vertex(pose, vc, (float) dx + sx, (float) up, (float) dz + sz, 0.2F, 1, low);
						Draw.vertex(pose, vc, (float) dx + sx, (float) up + len, (float) dz + sz, 0.8F, 1, top);
						Draw.vertex(pose, vc, (float) dx - sx, (float) up + len, (float) dz - sz, 0.8F, 0, top);
					}
				}
			}
		});
	}

	private static void face(PoseStack poses, SubmitNodeCollector out, Vec3 camera, float t) {
		Vec3 at = Palace.clock().add(0, 13.5, 24.44);
		if (at.distanceToSqr(camera) > 120 * 120) {
			return;
		}
		LocalPlayer player = Minecraft.getInstance().player;
		boolean mended = Hour.cogs(player) == Hour.ALL;
		Draw.begin(at, camera);
		Draw.ordered();
		poses.pushPose();
		poses.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
		poses.rotateDegrees(Axis.YP, 180);
		Draw.panel(poses, out, MagusRenderTypes.haze("great_clock"), 5.6F, 5.6F, 0, 0xFFFFFFFF);
		poses.translate(0, 0, 0.05);
		float second = mended ? Minecraft.getInstance().level.getGameTime() / 20 * 6 : 0;
		needle(poses, out, mended ? 0 : -6, 4.6F, 0.34F, 0xFF2C283E);
		poses.translate(0, 0, 0.03);
		needle(poses, out, mended ? 0 : -1, 3, 0.5F, 0xFF2C283E);
		poses.translate(0, 0, 0.03);
		needle(poses, out, mended ? second : -6 + (Hour.clientRunning ? Mth.sin(t * 0.8F) : 0), 5, 0.12F, 0xFFB03828);
		Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 9, 9, 0, Draw.alpha(GOLD, mended ? 0.5F : 0.25F));
		poses.popPose();
	}

	/** What's behind him. It's open by as much as it's open. */
	private static void gate(PoseStack poses, SubmitNodeCollector out, Vec3 camera, float partial, Quaternionf facing) {
		Vec3 at = StillKingEntity.gate(Palace.throne());
		if (at.distanceToSqr(camera) > 90 * 90) {
			return;
		}
		LocalPlayer player = Minecraft.getInstance().player;
		float age = Minecraft.getInstance().level.getGameTime() % 240000 + partial, wide = Hour.trusted(player) ? 1.5F : 0.55F;
		if (king != null) {
			wide = new float[]{0.55F, 0.55F, 0.85F, 1.2F}[Mth.clamp(king.phase(), 0, 3)];
			if (king.act() == Act.GONE) {
				wide = Mth.lerp(Draw.easeOut(Mth.clamp((king.tickCount - king.actSince + partial - 338) / 50, 0, 1)), 0.9F, 2.6F);
			}
		}
		float w = wide * (1 + 0.05F * Mth.sin(age * 0.08F)), h = 7.5F;
		Draw.begin(at, camera);
		Draw.ordered();
		poses.pushPose();
		poses.translate(at.x - camera.x, at.y + 0.2 + h - camera.y, at.z - camera.z);
		slit(poses, out, MagusRenderTypes.glow("solid"), w + 1.3F, h + 0.9F, Draw.alpha(0x8890E0, 0.35F), Draw.alpha(0x404890, 0));
		poses.translate(0, 0, 0.03);
		slit(poses, out, MagusRenderTypes.haze("solid"), w, h, Draw.alpha(NIGHT, 1), Draw.alpha(0x14143A, 1));
		poses.translate(0, 0, 0.03);
		java.util.Random r = new java.util.Random(311);
		for (int i = 0; i < 46; i++) {
			double y = (r.nextDouble() * 2 - 1) * 0.94, most = w * Math.sqrt(1 - y * y) * 0.86, x = (r.nextDouble() * 2 - 1) * most;
			float on = 0.5F + 0.5F * Mth.sin(age * 0.05F + i * 1.9F), size = 0.05F + 0.09F * r.nextFloat();
			poses.pushPose();
			poses.translate(x, y * h, 0);
			Draw.panel(poses, out, MagusRenderTypes.glow("star"), size * 2, size * 2, 0, Draw.alpha(i % 5 == 0 ? 0xFFE0B0 : 0xD0D8FF, 0.3F + 0.7F * on));
			poses.popPose();
		}
		// Two edges, and somebody's light all the way down both of them.
		for (int side = -1; side <= 1; side += 2) {
			List<Vec3> edge = new ArrayList<>();
			for (int i = 0; i <= 20; i++) {
				double y = i / 10.0 - 1;
				edge.add(new Vec3(side * w * Math.sqrt(Math.max(0, 1 - y * y)) + 0.05 * Math.sin(age * 0.11 + i), y * h, 0.02));
			}
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), edge, camera.subtract(at.add(0, h, 0)), 0.5F, 0.5F, Draw.alpha(0xFFE8C0, 0.9F), Draw.alpha(0xC8D0FF, 0.9F));
		}
		poses.popPose();
	}

	private static void slit(PoseStack poses, SubmitNodeCollector out, RenderType type, float w, float h, int middle, int rim) {
		Draw.geometry(poses, out, type, (pose, vc) -> {
			int n = 24;
			for (int i = 0; i < n; i++) {
				float a = -1 + 2F * i / n, b = -1 + 2F * (i + 1) / n, wa = w * Mth.sqrt(Math.max(0, 1 - a * a)), wb = w * Mth.sqrt(Math.max(0, 1 - b * b));
				for (int side = -1; side <= 1; side += 2) {
					Draw.vertex(pose, vc, 0, a * h, 0, 0, 0, middle);
					Draw.vertex(pose, vc, side * wa, a * h, 0, 1, 0, rim);
					Draw.vertex(pose, vc, side * wb, b * h, 0, 1, 1, rim);
					Draw.vertex(pose, vc, 0, b * h, 0, 0, 1, middle);
				}
			}
		});
	}
}
