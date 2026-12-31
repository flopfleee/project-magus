package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.later;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.NoctharothEntity;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The four things only Noctharoth does, and the moments between them. */
final class GodFx {
	private static final Identifier LIMB = ProjectMagus.id("textures/entity/deep_limb.png");
	private static final Identifier LIMB_GLOW = ProjectMagus.id("textures/entity/deep_limb_glow.png");
	private static final int VIOLET = 0x9A4CFF;

	private GodFx() {
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case NoctharothEntity.FX_GRASP -> grasp(pos);
			case NoctharothEntity.FX_GAZE -> {
				if (entity instanceof NoctharothEntity god) {
					god.gazeFrom = god.tickCount - god.gazedAt > 4 || god.gazeTo == null ? pos : god.gazeTo;
					god.gazeTo = pos;
					god.gazedAt = god.tickCount;
				}
				if (more.x > 0) {
					for (int i = 0; i < 5; i++) {
						MagusParticle.of(i % 2 == 0 ? MagusParticles.SMOKE : MagusParticles.SPARK, pos.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, RANDOM.nextFloat() * 1.5, 0.1))).speed(new Vec3(RANDOM.triangle(0, 0.12), 0.1 + RANDOM.nextFloat() * 0.25, RANDOM.triangle(0, 0.12))).tint(i % 2 == 0 ? 0x1A0A30 : 0xF0D8FF, VIOLET).size(i % 2 == 0 ? 0.7F : 0.2F, 0.1F).alpha(0.8F).life(16 + RANDOM.nextInt(14)).spawn();
					}
					ScreenFx.shake(pos, 1.6F, 20);
				}
			}
			case NoctharothEntity.FX_LIGHT -> light(pos, (int) more.x);
			case NoctharothEntity.FX_DEVOUR -> {
				ScreenFx.shake(pos, 9, 120);
				ScreenFx.flash(pos, 0x08020F, 1, 160);
				add(pos.add(0, 0.2, 0), 18, (poses, out, t, age, camera, facing) -> {
					float r = 54 * Draw.easeOut(t);
					Draw.tube(poses, out, MagusRenderTypes.haze("fade_up"), r, r, 14 * (1 - t) + 2, 0, 9, Draw.alpha(0x030008, 1 - t * t), Draw.alpha(0x14062E, 0));
					Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), r * 0.98F, r * 0.98F, 6 * (1 - t) + 1, 0, 9, Draw.alpha(VIOLET, 0.8F * (1 - t)), Draw.alpha(VIOLET, 0));
				});
			}
			case NoctharothEntity.FX_SNAP -> {
				Vec3 mouth = pos.add(0, 3, 0).add(more.scale(3));
				ScreenFx.shake(pos, 9, 60);
				FxWorld.flare(mouth, 10, 7, VIOLET);
				shockwave(pos, 14, 11, 3, 0xD0A8FF);
				for (int i = 0; i < 70; i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SMOKE : MagusParticles.SHARD, mouth.add(scatter(1))).speed(scatter(0.35)).tint(i % 3 == 0 ? 0x140A24 : 0xE8D8FF, VIOLET).size(0.6F, 0.1F).life(20 + RANDOM.nextInt(20)).gravity(0.3F).spin(0.2F).spawn();
				}
			}
			case NoctharothEntity.FX_ROAR -> {
				ScreenFx.shake(pos, 10, 120);
				Vec3 throat = pos.add(0, 7, 0);
				for (int i = 0; i < 6; i++) {
					int delay = i * 4;
					add(throat, 20 + delay, (poses, out, t, age, camera, facing) -> {
						float k = Mth.clamp((age - delay) / 20, 0, 1);
						Draw.sprite(poses, out, MagusRenderTypes.glow("sound_wave"), facing, Vec3.ZERO, 3 + 30 * Draw.easeOut(k), 0, Draw.alpha(VIOLET, k <= 0 ? 0 : 0.75F * (1 - k)));
					});
				}
				shockwave(pos, 22, 26, 5, VIOLET);
				for (int i = 0; i < 90; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 3 + RANDOM.nextFloat() * 4, 0.4))).solid().speed(onRing(a, 0.2 + RANDOM.nextFloat() * 0.4, 0.05 + RANDOM.nextFloat() * 0.12)).tint(i % 3 == 0 ? 0x2E1458 : 0x0C0614).size(1.6F, 4).alpha(0.7F).life(40 + RANDOM.nextInt(40)).drag(0.93F).spin(0.02F).spawn();
				}
			}
			case NoctharothEntity.FX_KNEEL -> {
				ScreenFx.shake(pos, 7, 60);
				FxWorld.flare(pos.add(0, 5, 0), 16, 11, 0xFFD070);
				shockwave(pos, 16, 12, 3, 0xFFD070);
				ArcanaFx.debris(pos, 60, 5);
			}
			case NoctharothEntity.FX_DEATH -> {
				ScreenFx.shake(pos, 6, 160);
				Vec3 heart = pos.add(0, 6.5, 0);
				for (int i = 0; i < NoctharothEntity.DYING; i += 2) {
					later(i + 1, () -> {
						for (int k = 0; k < 5; k++) {
							Vec3 from = heart.add(scatter(5));
							MagusParticle.of(k % 2 == 0 ? MagusParticles.SHARD : MagusParticles.STREAK, from).speed(from.subtract(heart).scale(0.03).add(0, 0.05, 0)).tint(0xFFF0D0, VIOLET).size(0.4F, 0.05F).life(30).spin(0.2F).spawn();
						}
					});
				}
				later(NoctharothEntity.DYING - 4, () -> {
					ScreenFx.shake(pos, 14, 240);
					ScreenFx.flash(pos, 0xFFFFFF, 1, 220);
					FxWorld.flare(heart, 30, 34, 0xFFE6B0);
					shockwave(pos, 40, 46, 9, 0xFFE6B0);
					shockwave(pos, 28, 30, 4, VIOLET);
					// All of the stars it ever put out.
					for (int i = 0; i < 320; i++) {
						MagusParticle.of(i % 3 == 0 ? MagusParticles.STREAK : MagusParticles.SPARK, heart).speed(scatter(0.55).add(0, 0.35, 0)).tint(0xFFFFFF, i % 2 == 0 ? 0xFFD070 : 0xA8C8FF).size(0.5F, 0.05F).life(60 + RANDOM.nextInt(70)).gravity(-0.02F).drag(0.95F).spawn();
					}
				});
			}
			default -> {
			}
		}
	}

	/** Somewhere to stand. */
	private static void light(Vec3 pos, int life) {
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float here = Mth.clamp(age / 8, 0, 1) * Mth.clamp((life - age) / 3, 0, 1);
			float radius = (float) NoctharothEntity.LIGHT_RADIUS;
			boolean late = age > life - 24;
			float beat = late ? 0.75F + 0.25F * Mth.sin(age * 1.6F) : 1;
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("glow"), radius * 1.7F, 0, Draw.alpha(0xFFE2A0, 0.8F * here * beat));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.08F, 0, Draw.alpha(0xFFFFFF, here));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_dawn"), radius, age * 1.5F, Draw.alpha(0xFFE2A0, 0.7F * here));
			Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), radius, radius * 0.9F, 9 * here, age * 0.01F, 5, Draw.alpha(0xFFE9B8, 0.55F * here * beat), Draw.alpha(0xFFE9B8, 0));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, new Vec3(0, 44, 0)), camera, 1.3F * here, 0.5F * here, Draw.alpha(0xFFF3D0, 0.5F * here * beat), Draw.alpha(0xFFF3D0, 0));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, new Vec3(0, 4.6 + 0.3 * Mth.sin(age * 0.1F), 0), 1.8F * here * beat, age, Draw.alpha(0xFFFFFF, here));
		});
		for (int i = 0; i < 24; i++) {
			MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, RANDOM.nextFloat() * 3, 0.2))).speed(new Vec3(0, 0.04 + RANDOM.nextFloat() * 0.06, 0)).tint(0xFFFFFF, 0xFFD070).size(0.16F, 0.02F).life(40 + RANDOM.nextInt(30)).spawn();
		}
	}

	/** A shadow on the floor, and then what was casting it. */
	private static void grasp(Vec3 pos) {
		int tell = NoctharothEntity.GRASP_TELL;
		float radius = (float) NoctharothEntity.GRASP_RADIUS;
		float yaw = RANDOM.nextFloat() * 360;
		float phase = RANDOM.nextFloat() * 6;
		add(pos, tell + 26, (poses, out, t, age, camera, facing) -> {
			float grow = Mth.clamp(age / tell, 0, 1);
			float gone = Mth.clamp((age - tell - 16) / 10, 0, 1);
			poses.pushPose();
			poses.translate(0, 0.07, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * 1.35F * Draw.easeOut(grow), 0, Draw.alpha(0x040108, 0.9F * (1 - gone)));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.08F, 0, Draw.alpha(age > tell - 6 ? 0xFFFFFF : VIOLET, (0.45F + 0.55F * grow) * (1 - gone)));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.08F * grow, 0, Draw.alpha(VIOLET, 0.8F * (1 - gone)));
			poses.popPose();
			float out0 = Draw.easeOutBack((age - tell + 1) / 6) * (1 - gone * gone);
			if (age < tell - 1 || out0 <= 0.02F) {
				return;
			}
			poses.rotateDegrees(com.mojang.math.Axis.YP, yaw);
			poses.translate(0, -0.4, 0);
			poses.scale(-1.9F, -1.9F * out0, 1.9F);
			java.util.function.Consumer<GeoModel> bend = m -> {
				for (int j = 0; j < 8; j++) {
					float curl = Mth.clamp((age - tell - 3) / 9, 0, 1);
					m.bone("seg" + j).xRot = -(0.02F + 0.09F * j * curl) + 0.09F * Mth.sin(age * 0.45F - j * 0.8F + phase);
					m.bone("seg" + j).zRot = 0.08F * Mth.cos(age * 0.35F - j * 0.7F + phase);
				}
			};
			Draw.model(poses, out, "deep_limb", RenderTypes.entityCutout(LIMB), Draw.FULL_BRIGHT, 0xFFFFFFFF, bend);
			Draw.model(poses, out, "deep_limb", RenderTypes.eyes(LIMB_GLOW), Draw.FULL_BRIGHT, 0xFFFFFFFF, bend);
		});
		later(tell, () -> {
			ScreenFx.shake(pos, 2.6F, 18);
			ArcanaFx.debris(pos, 22, 2);
			for (int i = 0; i < 12; i++) {
				double a = RANDOM.nextFloat() * Mth.TWO_PI;
				MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 1, 0.2))).solid().speed(onRing(a, 0.1, 0.12)).tint(0x140A24).size(0.8F, 1.8F).alpha(0.7F).life(24).drag(0.9F).spawn();
			}
		});
	}
}
