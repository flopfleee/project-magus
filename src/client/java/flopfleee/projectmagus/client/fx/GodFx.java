package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.later;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.DarkArts;
import flopfleee.projectmagus.entity.NoctharothEntity;
import flopfleee.projectmagus.entity.NoctharothEntity.Act;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Everything Noctharoth does, seen from the wrong side of it. */
final class GodFx {
	private static final Identifier LIMB = ProjectMagus.id("textures/entity/deep_limb.png");
	private static final Identifier LIMB_GLOW = ProjectMagus.id("textures/entity/deep_limb_glow.png");
	private static final int VIOLET = 0x9A4CFF;
	private static final int INK = 0x05000A;
	private static final int PALE = 0xE8D8FF;

	/** Shadows that have got up, by whose they are: where each was, where it is, and when that was last heard. */
	private static final Map<Integer, Walker> WALKERS = new HashMap<>();
	private static final Map<Integer, Integer> STITCHED = new HashMap<>();
	private static final List<Flying> BOLTS = new ArrayList<>();
	private static int count;

	private static final class Walker {
		Vec3 from;
		Vec3 to;
		int heard;
		float solid;
	}

	private static final class Flying {
		Vec3 start;
		Vec3 way;
		float age;
		boolean gone;
	}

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
			case NoctharothEntity.FX_REND -> rend(pos, more);
			case NoctharothEntity.FX_STITCH -> stitch(pos, (int) more.x, entity);
			case NoctharothEntity.FX_TORN -> {
				if (entity != null) {
					STITCHED.remove(entity.getId());
				}
				burst(pos, 1.6F);
			}
			case NoctharothEntity.FX_NIGHT -> night(pos, Math.atan2(more.z, more.x));
			case NoctharothEntity.FX_BURST -> {
				burst(pos, (float) more.x);
				BOLTS.stream().filter(bolt -> bolt.start.add(bolt.way.scale(bolt.age)).distanceTo(pos) < 3).findFirst().ifPresent(bolt -> bolt.gone = true);
			}
			case NoctharothEntity.FX_LINE -> line(pos, more);
			case NoctharothEntity.FX_SHADE -> shade(pos, (float) more.x, entity);
			case NoctharothEntity.FX_BOLT -> bolt(pos, more);
			case NoctharothEntity.FX_STEP -> step(pos, (int) more.x);
			case NoctharothEntity.FX_VEIL -> veil((int) more.x, entity);
			case NoctharothEntity.FX_EYE -> eye(entity);
			case NoctharothEntity.FX_EYE_OPEN -> {
				ScreenFx.shake(pos, 8, 90);
				ScreenFx.flash(pos, 0xF0D8FF, 0.35F, 90);
				shockwave(pos, 16, 20, 0, 0xFFC050);
			}
			case NoctharothEntity.FX_SUN -> sun(pos, entity);
			case NoctharothEntity.FX_SUN_LAND -> sunLands(pos);
			default -> {
			}
		}
	}

	/** Lays a strip along the ground, starting here and running this way. */
	private static void strip(PoseStack poses, SubmitNodeCollector out, net.minecraft.client.renderer.rendertype.RenderType type, Vec3 way, double length, float wide, int argb) {
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG) - 90);
		poses.translate(length / 2, 0, 0);
		poses.rotateDegrees(Axis.XP, -90);
		Draw.panel(poses, out, type, (float) length / 2, wide, 0, argb);
		poses.popPose();
	}

	private static void rend(Vec3 pos, Vec3 way) {
		int tell = DarkArts.REND_TELL;
		int again = DarkArts.REND_AGAIN;
		double length = DarkArts.REND_LENGTH;
		float wide = (float) DarkArts.REND_WIDTH;
		add(pos, again + 9, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.09, 0);
			if (age < tell) {
				float grow = Draw.easeOut(age / 8);
				strip(poses, out, MagusRenderTypes.haze("solid"), way, length * grow, wide, Draw.alpha(INK, 0.45F));
				strip(poses, out, MagusRenderTypes.glow("scar"), way, length * grow, wide * (0.5F + 0.6F * age / tell), Draw.alpha(age > tell - 5 ? 0xFFFFFF : VIOLET, 0.9F));
				return;
			}
			float gone = Mth.clamp((age - again) / 9, 0, 1);
			float open = Draw.easeOut((age - tell) / 4) * (1 - gone);
			float beat = age < again ? 0.85F + 0.15F * Mth.sin(age * (0.5F + (age - tell) * 0.05F)) : 1.9F;
			strip(poses, out, MagusRenderTypes.haze("scar"), way, length, wide * 2.3F * open * beat, Draw.alpha(INK, 1));
			strip(poses, out, MagusRenderTypes.haze("scar"), way, length, wide * 1.8F * open * beat, Draw.alpha(INK, 1));
			strip(poses, out, MagusRenderTypes.glow("scar"), way, length, wide * 2.9F * open * beat, Draw.alpha(VIOLET, 0.75F));
			// The tear stands up out of the ground, too thin to have a back.
			poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG) - 90);
			poses.translate(length / 2, 2.2 * open * beat, 0);
			Draw.panel(poses, out, MagusRenderTypes.glow("scar"), (float) length / 2, 3.4F * open * beat, 0, Draw.alpha(VIOLET, 0.8F * (1 - gone)));
			Draw.panel(poses, out, MagusRenderTypes.haze("scar"), (float) length / 2, 2.3F * open * beat, 0, Draw.alpha(INK, 1 - gone));
			Draw.panel(poses, out, MagusRenderTypes.haze("scar"), (float) length / 2, 1.9F * open * beat, 0, Draw.alpha(INK, 1 - gone));
		});
		for (int when : new int[] {tell, again}) {
			later(when, () -> {
				ScreenFx.shake(pos, 4, 40);
				for (int i = 0; i < 40; i++) {
					Vec3 at = pos.add(way.scale(RANDOM.nextFloat() * length));
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SMOKE : MagusParticles.SHARD, at).speed(new Vec3(RANDOM.triangle(0, 0.2), 0.15 + RANDOM.nextFloat() * 0.45, RANDOM.triangle(0, 0.2))).tint(i % 3 == 0 ? 0x140A24 : PALE, VIOLET).size(0.45F, 0.05F).life(18 + RANDOM.nextInt(18)).gravity(0.4F).spin(0.2F).spawn();
				}
			});
		}
	}

	private static void stitch(Vec3 pos, int life, Entity victim) {
		if (victim == null) {
			return;
		}
		int mine = ++count;
		STITCHED.put(victim.getId(), mine);
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			if (STITCHED.getOrDefault(victim.getId(), -1) != mine || !victim.isAlive()) {
				return;
			}
			float fade = Mth.clamp((life - age) / 8, 0, 1);
			float fall = Mth.clamp(age / 10, 0, 1);
			float leash = (float) DarkArts.STITCH_LEASH;
			Vec3 tail = victim.getPosition(net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)).subtract(pos).add(0, 0.12, 0);
			double far = tail.horizontalDistance();
			int warn = far > leash - 1.5 ? 0xFF5068 : VIOLET;
			poses.pushPose();
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), 1.5F, 0, Draw.alpha(INK, 0.9F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), leash * 1.08F * Draw.easeOut(age / 14), 0, Draw.alpha(warn, 0.85F * fade));
			poses.popPose();
			// The needle.
			Vec3 point = new Vec3(0, 16 * (1 - fall * fall), 0);
			Vec3 eye = point.add(0.35, 4.6, 0.2);
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(point, eye), camera, 0.1F, 0.62F, Draw.alpha(VIOLET, fade), Draw.alpha(PALE, 0.9F * fade));
			Draw.ribbon(poses, out, MagusRenderTypes.haze("streak"), List.of(point, eye), camera, 0.05F, 0.36F, Draw.alpha(INK, fade), Draw.alpha(INK, fade));
			// And the thread, going tight as they pull.
			if (fall >= 1) {
				for (int i = 0; i < 3; i++) {
					double loose = Math.max(0, leash - far) * 0.16;
					Vec3 sag = new Vec3(Mth.sin(age * 0.2F + i * 2) * loose, 0.1, Mth.cos(age * 0.17F + i * 2) * loose);
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(new Vec3(0, 0.12, 0), tail.scale(0.5).add(sag), tail), camera, 0.08F, 0.08F, Draw.alpha(warn, 0.9F * fade), Draw.alpha(PALE, 0.9F * fade));
				}
			}
		});
		later(10, () -> burst(pos, 1.2F));
	}

	/** Part of a cylinder's wall. */
	private static void arc(PoseStack poses, SubmitNodeCollector out, net.minecraft.client.renderer.rendertype.RenderType type, float radius, float height, double from, double to, int low, int high) {
		int sides = 56;
		Draw.geometry(poses, out, type, (pose, vc) -> {
			for (int i = 0; i < sides; i++) {
				float a0 = (float) Mth.lerp((double) i / sides, from, to);
				float a1 = (float) Mth.lerp((double) (i + 1) / sides, from, to);
				float u0 = i * 0.2F;
				float u1 = (i + 1) * 0.2F;
				Draw.vertex(pose, vc, Mth.cos(a0) * radius, 0, Mth.sin(a0) * radius, u0, 1, low);
				Draw.vertex(pose, vc, Mth.cos(a1) * radius, 0, Mth.sin(a1) * radius, u1, 1, low);
				Draw.vertex(pose, vc, Mth.cos(a1) * radius, height, Mth.sin(a1) * radius, u1, 0, high);
				Draw.vertex(pose, vc, Mth.cos(a0) * radius, height, Mth.sin(a0) * radius, u0, 0, high);
			}
		});
	}

	private static void night(Vec3 pos, double gap) {
		int life = (int) (DarkArts.NIGHT_TELL + (DarkArts.NIGHT_RADIUS - 1.6) / DarkArts.NIGHT_SPEED);
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float here = Mth.clamp(age / DarkArts.NIGHT_TELL, 0, 1);
			float radius = (float) (DarkArts.NIGHT_RADIUS - Math.max(0, age - DarkArts.NIGHT_TELL) * DarkArts.NIGHT_SPEED);
			double from = gap + DarkArts.NIGHT_GAP;
			double to = gap + Math.PI * 2 - DarkArts.NIGHT_GAP;
			float tall = 7.5F * Draw.easeOut(here);
			poses.translate(0, 0.05, 0);
			arc(poses, out, MagusRenderTypes.haze("solid"), radius + 0.25F, tall * 0.7F, from, to, Draw.alpha(INK, 0.97F * here), Draw.alpha(0x12062A, 0.8F * here));
			arc(poses, out, MagusRenderTypes.haze("fade_up"), radius, tall * 1.5F, from, to, Draw.alpha(INK, here), Draw.alpha(INK, 0));
			arc(poses, out, MagusRenderTypes.glow("night"), radius - 0.1F, tall * 0.9F, from, to, Draw.alpha(PALE, 0.85F * here), Draw.alpha(PALE, 0));
			arc(poses, out, MagusRenderTypes.glow("solid"), radius - 0.15F, 0.22F, from, to, Draw.alpha(VIOLET, here), Draw.alpha(VIOLET, here));
			// The way out has light in it.
			for (int side : new int[] {-1, 1}) {
				double a = gap + side * DarkArts.NIGHT_GAP;
				Vec3 post = new Vec3(Math.cos(a) * radius, 0, Math.sin(a) * radius);
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(post, post.add(0, tall * 1.1, 0)), camera, 0.4F, 0.1F, Draw.alpha(0xFFE2A0, here), Draw.alpha(0xFFE2A0, 0));
			}
			arc(poses, out, MagusRenderTypes.glow("fade_up"), radius, 4.5F * here, gap - DarkArts.NIGHT_GAP, gap + DarkArts.NIGHT_GAP, Draw.alpha(0xFFE2A0, 0.5F * here), Draw.alpha(0xFFE2A0, 0));
		});
	}

	private static void burst(Vec3 pos, float radius) {
		add(pos, 11, (poses, out, t, age, camera, facing) -> {
			float r = radius * Draw.easeOut(t);
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, r * 1.8F, 0, Draw.alpha(VIOLET, 1 - t));
			Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, Vec3.ZERO, r * 1.1F * (1 - t * t), 0, Draw.alpha(INK, 1 - t * t));
			Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, r * 1.35F, 0, Draw.alpha(PALE, 1 - t));
		});
		if (radius > 2) {
			ScreenFx.shake(pos, 6, 45);
			shockwave(pos, 13, radius * 1.7F, 3, VIOLET);
			ArcanaFx.debris(pos, 50, radius * 0.7F);
		}
		for (int i = 0; i < 6 + 7 * radius; i++) {
			MagusParticle.of(i % 2 == 0 ? MagusParticles.SMOKE : MagusParticles.SHARD, pos).speed(scatter(0.06 + 0.05 * radius)).tint(i % 2 == 0 ? 0x140A24 : PALE, VIOLET).size(0.22F + 0.1F * radius, 0.05F).alpha(0.85F).life(14 + RANDOM.nextInt(12)).drag(0.9F).spin(0.2F).spawn();
		}
	}

	private static void line(Vec3 pos, Vec3 to) {
		int tell = DarkArts.LINE_TELL;
		add(pos, DarkArts.LINE_LIFE, (poses, out, t, age, camera, facing) -> {
			float here = Mth.clamp(age / 6, 0, 1) * Mth.clamp((DarkArts.LINE_LIFE - age) / 5, 0, 1);
			double length = to.horizontalDistance();
			boolean lit = age >= tell;
			float reach = Mth.clamp((age - 4) / 10, 0, 1);
			Vec3 star = new Vec3(0, 2.4 + 0.2 * Mth.sin(age * 0.15F + (float) pos.x), 0);
			Vec3 other = to.add(0, 2.4, 0);
			Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, star, 1.75F * here, 0, Draw.alpha(VIOLET, 0.9F));
			Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, star, 0.95F * here, 0, Draw.alpha(INK, 1));
			Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, star, 0.85F * here, 0, Draw.alpha(PALE, 0.9F));
			poses.pushPose();
			poses.translate(0, 0.09, 0);
			float wide = (float) DarkArts.LINE_WIDTH;
			strip(poses, out, MagusRenderTypes.haze("solid"), to, length * reach, wide * (lit ? 1.1F : 0.9F), Draw.alpha(INK, (lit ? 0.9F : 0.35F) * here));
			strip(poses, out, MagusRenderTypes.glow("solid"), to, length * reach, lit ? wide * 0.7F : 0.06F + 0.12F * age / tell, Draw.alpha(lit ? PALE : VIOLET, (lit ? 0.75F : 0.9F) * here));
			poses.popPose();
			if (reach > 0) {
				Vec3 tip = star.lerp(other, reach);
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(star, tip), camera, lit ? 1.3F : 0.09F, lit ? 1.3F : 0.09F, Draw.alpha(VIOLET, here), Draw.alpha(VIOLET, here));
				if (lit) {
					Draw.ribbon(poses, out, MagusRenderTypes.haze("streak"), List.of(star, tip), camera, 0.7F, 0.7F, Draw.alpha(INK, here), Draw.alpha(INK, here));
				}
			}
		});
		later(tell, () -> {
			ScreenFx.shake(pos, 3, 30);
			for (int i = 0; i < 12; i++) {
				MagusParticle.of(MagusParticles.SHARD, pos.add(to.scale(RANDOM.nextFloat())).add(0, 0.3, 0)).speed(new Vec3(RANDOM.triangle(0, 0.1), 0.1 + RANDOM.nextFloat() * 0.3, RANDOM.triangle(0, 0.1))).tint(PALE, VIOLET).size(0.35F, 0.03F).life(16).spin(0.2F).spawn();
			}
		});
	}

	private static void shade(Vec3 pos, float solid, Entity whose) {
		if (whose == null) {
			return;
		}
		int now = whose.tickCount;
		Walker old = WALKERS.get(whose.getId());
		boolean fresh = old == null || Math.abs(now - old.heard) > 10;
		Walker walker = fresh ? new Walker() : old;
		walker.from = fresh ? pos : walker.to;
		walker.to = pos;
		walker.heard = now;
		walker.solid = solid;
		if (!fresh) {
			return;
		}
		WALKERS.put(whose.getId(), walker);
		add(pos, DarkArts.SHADE_TICKS + 30, (poses, out, t, age, camera, facing) -> {
			float quiet = whose.tickCount - walker.heard + age % 1;
			float fade = walker.solid * Mth.clamp(1 - (quiet - 5) / 6, 0, 1);
			if (fade <= 0.02F || !whose.isAlive()) {
				return;
			}
			Vec3 at = walker.from.lerp(walker.to, Mth.clamp(quiet, 0, 1)).subtract(pos);
			poses.translate(at.x, at.y, at.z);
			Vec3 seen = camera.subtract(at);
			poses.pushPose();
			poses.translate(0, 0.07, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), 1.5F, 0, Draw.alpha(INK, 0.95F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 1.2F, 0, Draw.alpha(PALE, fade));
			poses.popPose();
			poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(seen.x, seen.z) * Mth.RAD_TO_DEG));
			poses.pushPose();
			poses.translate(0, 1.0 * walker.solid, 0);
			for (int i = 0; i < 3; i++) {
				Draw.panel(poses, out, MagusRenderTypes.haze("silhouette"), 1.12F, 1.12F * walker.solid, 2 * Mth.sin(age * 0.3F + i), Draw.alpha(INK, 0.95F * fade));
			}
			for (int i = 0; i < 2; i++) {
				Draw.panel(poses, out, MagusRenderTypes.glow("silhouette"), 1.3F + 0.16F * i, 1.26F * walker.solid, 0, Draw.alpha(VIOLET, 0.6F * fade));
			}
			poses.popPose();
			for (int side : new int[] {-1, 1}) {
				poses.pushPose();
				poses.translate(side * 0.13, 1.66 * walker.solid, 0.12);
				Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 0.17F, 0.12F, 0, Draw.alpha(0xFFF0C0, fade));
				poses.popPose();
			}
		});
	}

	private static void bolt(Vec3 pos, Vec3 way) {
		Flying bolt = new Flying();
		bolt.start = pos;
		bolt.way = way;
		BOLTS.add(bolt);
		add(pos, 60, (poses, out, t, age, camera, facing) -> {
			bolt.age = age;
			if (bolt.gone) {
				return;
			}
			Vec3 at = way.scale(age);
			Vec3 tail = way.scale(Math.max(0, age - 5));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(at, tail), camera, 0.55F, 0.05F, Draw.alpha(VIOLET, 0.95F), Draw.alpha(VIOLET, 0));
			Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, at, 0.95F, 0, Draw.alpha(VIOLET, 0.8F));
			Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, at, 0.42F, 0, Draw.alpha(INK, 1));
			Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, at, 0.44F, 0, Draw.alpha(PALE, 1));
		});
		later(60, () -> BOLTS.remove(bolt));
	}

	private static void step(Vec3 pos, int due) {
		add(pos, due + 4, (poses, out, t, age, camera, facing) -> {
			float grow = Mth.clamp(age / due, 0, 1);
			float radius = (float) DarkArts.STEP_RADIUS;
			poses.translate(0, 0.09, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * 1.4F, 0, Draw.alpha(INK, 0.95F));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.08F, 0, Draw.alpha(age > due - 4 ? 0xFFFFFF : VIOLET, 1));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_sanctum"), radius * grow, age * 14, Draw.alpha(PALE, 0.9F));
		});
	}

	private static void veil(int life, Entity god) {
		if (god == null) {
			return;
		}
		Vec3 start = god.position();
		add(start, life + 8, (poses, out, t, age, camera, facing) -> {
			if (god instanceof NoctharothEntity it && it.act() != Act.VEIL && age > 4) {
				return;
			}
			Vec3 at = god.getPosition(net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)).subtract(start);
			float gone = Mth.clamp((age - life) / 8, 0, 1);
			float here = Draw.easeOut(age / 10) * (1 - gone);
			poses.translate(at.x, at.y, at.z);
			poses.scale(1 + 0.9F * gone, 2.35F, 1 + 0.9F * gone);
			Draw.dome(poses, out, MagusRenderTypes.haze("night"), 6.6F, age * 0.05F, 3, Draw.alpha(0x1A0A38, 0.95F * here), Draw.alpha(0x1A0A38, 0.9F * here));
			Draw.dome(poses, out, MagusRenderTypes.haze("solid"), 6.4F, 0, 1, Draw.alpha(INK, 0.62F * here), Draw.alpha(INK, 0.35F * here));
			Draw.dome(poses, out, MagusRenderTypes.glow("night"), 6.7F, -age * 0.09F, 4, Draw.alpha(VIOLET, 0.9F * here), Draw.alpha(PALE, 0.7F * here));
			poses.translate(0, 0.04, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 7.2F, 0, Draw.alpha(PALE, here));
		});
	}

	private static void eye(Entity god) {
		if (god == null) {
			return;
		}
		Vec3 start = god.position();
		int opens = NoctharothEntity.EYE_OPENS;
		add(start, opens + 16, (poses, out, t, age, camera, facing) -> {
			if (god instanceof NoctharothEntity it && it.act() != Act.EYE && age > 4) {
				return;
			}
			float gone = Mth.clamp((age - opens - 8) / 8, 0, 1);
			Vec3 head = god.getPosition(net.minecraft.client.Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false)).subtract(start).add(0, 12, 0).add(Vec3.directionFromRotation(0, god.getYRot()).scale(6.5));
			poses.translate(head.x, head.y, head.z);
			poses.rotate(facing);
			float near = Mth.clamp(age / opens, 0, 1);
			// Rings closing in on it, to say when.
			for (int i = 0; i < 3; i++) {
				float k = Mth.clamp(near * 1.35F - i * 0.17F, 0, 1);
				float r = Mth.lerp(k, 17 - i * 2, 4.4F);
				Draw.panel(poses, out, MagusRenderTypes.glow("ring"), r, r, 0, Draw.alpha(i == 0 ? 0xFFFFFF : 0xFFC050, k <= 0 || k >= 1 ? 0 : 0.8F));
			}
			boolean open = age >= opens;
			float lid = open ? Draw.easeOutBack((age - opens) / 3) * (1 - gone) : 0.1F + 0.22F * near + 0.03F * Mth.sin(age * 1.3F);
			float size = 5.2F * Draw.easeOut(age / 14) * (open ? 1.25F : 1);
			for (int i = 0; i < 2; i++) {
				Draw.panel(poses, out, MagusRenderTypes.haze("great_eye"), size, size * lid, 0, Draw.alpha(0xFFFFFF, 1 - gone));
			}
			Draw.panel(poses, out, MagusRenderTypes.glow("great_eye"), size, size * lid, 0, Draw.alpha(0xFFFFFF, 0.22F * (1 - gone)));
			if (open) {
				Draw.panel(poses, out, MagusRenderTypes.glow("corona"), size * 1.9F, size * 1.7F * lid, 0, Draw.alpha(0xFFA040, 0.8F * (1 - gone)));
			}
		});
	}

	private static void sun(Vec3 pos, Entity god) {
		if (god == null) {
			return;
		}
		int life = DarkArts.SUN_LAND - DarkArts.SUN_LOCK;
		Vec3 from = god.position().add(0, 17, 0).subtract(pos);
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			if (god instanceof NoctharothEntity it && it.act() != Act.SUNFALL) {
				return; // it dropped it
			}
			float radius = (float) DarkArts.SUN_RADIUS;
			poses.pushPose();
			poses.translate(0, 0.1, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * (0.5F + 0.9F * t), 0, Draw.alpha(INK, 0.45F + 0.5F * t));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.08F, 0, Draw.alpha(t > 0.8F ? 0xFFFFFF : 0xFFB45A, 1));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.08F * t, 0, Draw.alpha(0xFFB45A, 0.9F));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_sanctum"), radius, age * 2, Draw.alpha(0xFFB45A, 0.55F));
			poses.popPose();
			float across = Mth.clamp(age / 22, 0, 1);
			across = across * across * (3 - 2 * across);
			float fall = Mth.clamp((age - 18) / (life - 18), 0, 1);
			Vec3 high = new Vec3(0, 36, 0);
			Vec3 at = from.lerp(high, across).add(0, -32 * fall * fall * fall, 0);
			float size = 5.5F + 2.5F * across;
			Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, at, size * 2.4F, 0, Draw.alpha(0xFFB45A, 1));
			Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, at, size * 3.2F, 0, Draw.alpha(0xFF7A30, 0.6F));
			for (int i = 0; i < 3; i++) {
				Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, at, size * (1.25F - 0.06F * i), 0, Draw.alpha(0x020004, 1));
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, at, size * 1.22F, 0, Draw.alpha(0xFFFFFF, 1));
			// Everything loose is already falling upwards.
			for (int i = 0; i < 9; i++) {
				float a = i * 0.7F + age * 0.03F;
				float up = (age * 0.03F + i * 0.13F) % 1;
				Vec3 low = new Vec3(Mth.cos(a) * radius * 0.8F * (1 - up), 0.2 + up * at.y * 0.8, Mth.sin(a) * radius * 0.8F * (1 - up));
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(low, low.lerp(at, 0.14)), camera, 0.02F, 0.16F, Draw.alpha(PALE, 0), Draw.alpha(PALE, 0.7F * (1 - up)));
			}
		});
	}

	private static void sunLands(Vec3 pos) {
		ScreenFx.shake(pos, 15, 200);
		ScreenFx.flash(pos, 0xFFE0B0, 1, 180);
		shockwave(pos, 26, 34, 8, 0xFFB45A);
		shockwave(pos, 18, 22, 4, VIOLET);
		FxWorld.flare(pos.add(0, 2, 0), 20, 24, 0xFFB45A);
		ArcanaFx.debris(pos, 160, 9);
		// It goes out, and for a moment so does everything round it.
		add(pos.add(0, 1, 0), 26, (poses, out, t, age, camera, facing) -> {
			float r = 15 * Draw.easeOut(t * 2.2F) * (1 - t * t);
			for (int i = 0; i < 2; i++) {
				Draw.dome(poses, out, MagusRenderTypes.haze("solid"), r - i, 0, 1, Draw.alpha(INK, 0.95F * (1 - t)), Draw.alpha(INK, 0.95F * (1 - t)));
			}
			Draw.dome(poses, out, MagusRenderTypes.glow("night"), r + 0.2F, age * 0.05F, 4, Draw.alpha(PALE, 1 - t), Draw.alpha(PALE, 1 - t));
		});
		for (int i = 0; i < 130; i++) {
			double a = RANDOM.nextFloat() * Mth.TWO_PI;
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.SMOKE, pos.add(onRing(a, 2 + RANDOM.nextFloat() * 7, 0.5))).speed(onRing(a, 0.2 + RANDOM.nextFloat() * 0.6, 0.1 + RANDOM.nextFloat() * 0.35)).tint(i % 3 == 0 ? 0xFFE0A0 : i % 2 == 0 ? 0x1C0E30 : 0x4A3630).size(i % 3 == 0 ? 0.4F : 2, i % 3 == 0 ? 0 : 4.5F).alpha(0.75F).life(40 + RANDOM.nextInt(40)).drag(0.92F).spin(0.02F).spawn();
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
			poses.rotateDegrees(Axis.YP, yaw);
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
