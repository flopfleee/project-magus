package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.MichaelEntity;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Everything Michael does that isn't Michael. The floor he does it on is white, so anything that says where he is about
 * to hit is drawn dark first and bright on top, or nobody would see it.
 */
public final class MichaelFx {
	public static final float SIZE = 1.15F;
	public static final int GOLD = 0xFFC050, PALE = 0xFFF2CC, INK = 0x7A3A08, BLUE = 0x6FA0FF;

	private MichaelFx() {
	}

	/** A mark on the floor that fills up, and when it is full something happens. */
	private static void mark(Vec3 pos, int tell, float radius, String sign) {
		add(pos, tell + 5, (poses, out, t, age, camera, facing) -> {
			float k = Mth.clamp(age / tell, 0, 1);
			float gone = Mth.clamp((age - tell) / 5, 0, 1);
			poses.translate(0, 0.05, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * 1.15F, 0, Draw.alpha(INK, 0.5F * Math.min(1, age / 4) * (1 - gone)));
			poses.translate(0, 0.02, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze(sign), radius, age * 3, Draw.alpha(0x8A4A08, 0.9F * (1 - gone)));
			Draw.disc(poses, out, MagusRenderTypes.glow(sign), radius, age * 3, Draw.alpha(GOLD, (0.4F + 0.6F * k) * (1 - gone)));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * (2.2F - 1.2F * k), 0, Draw.alpha(0xFFFFFF, k * (1 - gone)));
		});
	}

	/** The same, along a line. */
	private static void line(Vec3 pos, Vec3 way, int tell) {
		float wide = (float) Math.max(0.75, way.y);
		Vec3 flat = way.multiply(1, 0, 1);
		float length = (float) flat.length();
		float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG);
		add(pos, tell + 4, (poses, out, t, age, camera, facing) -> {
			float k = Mth.clamp(age / tell, 0, 1);
			float fade = Math.min(1, age / 3) * Mth.clamp((tell + 4 - age) / 4, 0, 1);
			float run = Math.min(1, age / 6) * length;
			poses.rotateDegrees(Axis.YP, -yaw);
			poses.translate(0, 0.06, 0);
			strip(poses, out, "solid", false, run, wide, Draw.alpha(INK, 0.38F * fade));
			poses.translate(0, 0.02, 0);
			strip(poses, out, "solid", true, run, wide * k, Draw.alpha(GOLD, 0.65F * fade));
			for (int s = -1; s <= 1; s += 2) {
				poses.pushPose();
				poses.translate(0, 0.01, s * wide);
				strip(poses, out, "solid", false, run, 0.07F, Draw.alpha(0xFFF6DC, fade));
				poses.popPose();
			}
		});
	}

	private static void strip(PoseStack poses, SubmitNodeCollector out, String texture, boolean glow, float length, float half, int argb) {
		Draw.geometry(poses, out, glow ? MagusRenderTypes.glow(texture) : MagusRenderTypes.haze(texture), (pose, vc) -> {
			Draw.vertex(pose, vc, 0, 0, -half, 0, 0, argb);
			Draw.vertex(pose, vc, length, 0, -half, 1, 0, argb);
			Draw.vertex(pose, vc, length, 0, half, 1, 1, argb);
			Draw.vertex(pose, vc, 0, 0, half, 0, 1, argb);
		});
	}

	private static void chips(Vec3 at, int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 4 == 0 ? MagusParticles.SMOKE : MagusParticles.SHARD, at.add(RANDOM.triangle(0, spread), 0.1, RANDOM.triangle(0, spread))).solid().speed(scatter(speed).add(0, speed * (i % 4 == 0 ? 0.3 : 1.5), 0))
					.tint(i % 2 == 0 ? 0xF4F0E8 : 0xC8C4C0).size(i % 4 == 0 ? 0.7F : 0.24F, i % 4 == 0 ? 1.8F : 0.15F).alpha(i % 4 == 0 ? 0.5F : 1).life(18 + RANDOM.nextInt(20)).gravity(i % 4 == 0 ? 0 : 1).drag(0.96F).spin(0.15F).spawn();
		}
	}

	private static void sparks(Vec3 at, int count, Vec3 way, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 2 == 0 ? MagusParticles.STREAK : MagusParticles.SPARK, at).speed(way.scale(0.1 + RANDOM.nextFloat() * 0.25).add(scatter(speed))).tint(0xFFFFFF, GOLD).size(0.24F, 0).life(8 + RANDOM.nextInt(10)).drag(0.92F).spawn();
		}
	}

	/** Light, from a long way up to the floor, and gone. */
	private static void spear(Vec3 pos, int life, float wide) {
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float fade = (1 - t) * (1 - t);
			for (int i = 0; i < 3; i++) {
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(new Vec3(0, -0.2, 0), new Vec3(0, 12, 0), new Vec3(0, 34, 0)), camera, wide * (1.3F - 0.4F * i), wide * 0.4F, Draw.alpha(i == 2 ? 0xFFFFFF : GOLD, fade), Draw.alpha(PALE, 0));
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, new Vec3(0, 0.8, 0), wide * 3.4F * (1 - 0.5F * t), age * 8, Draw.alpha(0xFFFFFF, fade));
		});
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		Vec3 middle = pos.add(0, 1.6, 0);
		switch (what) {
			case MichaelEntity.FX_STEP -> chips(pos, 3, 0.3, 0.03);
			case MichaelEntity.FX_GLINT -> {
				add(pos, 9, (poses, out, t, age, camera, facing) -> {
					float s = Mth.sin(t * Mth.PI);
					Vec3 at = entity instanceof MichaelEntity michael ? michael.getEyePosition().add(Vec3.directionFromRotation(0, michael.getYRot() + 40).scale(0.9)).add(0, 0.5, 0).subtract(pos) : Vec3.ZERO;
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 2.6F * s, age * 9, Draw.alpha(0xFFFFFF, 1));
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 4 * s, 45 - age * 5, Draw.alpha(GOLD, 0.8F));
				});
			}
			case MichaelEntity.FX_CUT -> cut(pos, more);
			case MichaelEntity.FX_CLANG -> {
				flare(pos, 7, 2.2F, PALE);
				sparks(pos, 22, more, 0.12);
				ScreenFx.shake(pos, 2, 18);
				Quaternionf turn = new Quaternionf().rotationTo(0, 0, 1, (float) more.x, 0, (float) more.z);
				add(pos.add(more.scale(0.3)), 9, (poses, out, t, age, camera, facing) -> {
					poses.rotate(turn);
					Draw.panel(poses, out, MagusRenderTypes.glow("mandala_dawn"), 0.9F + 1.4F * t, 0.9F + 1.4F * t, age * 8, Draw.alpha(GOLD, 1 - t));
				});
			}
			case MichaelEntity.FX_SPEAR -> mark(pos, (int) more.y, (float) more.x, "mandala_dawn");
			case MichaelEntity.FX_SPEAR_LAND -> {
				spear(pos, 12, 0.8F);
				shockwave(pos, 10, 2.6F, 0.8F, GOLD);
				chips(pos, 12, 0.5, 0.12);
				sparks(pos.add(0, 0.5, 0), 16, new Vec3(0, 0.8, 0), 0.14);
				ScreenFx.shake(pos, 2.4F, 18);
			}
			case MichaelEntity.FX_WAVE -> {
				float speed = (float) more.x;
				add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> {
					float r = (float) MichaelEntity.DIVE_RADIUS + age * speed;
					float fade = Mth.clamp((1 - t) * 4, 0, 1);
					poses.translate(0, 0.06, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("ring"), r * 1.06F, 0, Draw.alpha(INK, 0.7F * fade));
					Draw.tube(poses, out, MagusRenderTypes.haze("fade_up"), r, r + 0.25F, 0.9F, 0, 12, Draw.alpha(GOLD, fade), Draw.alpha(GOLD, 0));
					Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r + 0.3F, 1.1F, age * 0.02F, 14, Draw.alpha(0xFFFFFF, fade), Draw.alpha(GOLD, 0));
				});
			}
			case MichaelEntity.FX_UNFOLD -> {
				Vec3 heart = pos.add(0, 2.2, 0);
				ScreenFx.flash(pos, 0xFFFFFF, 0.6F, 60);
				ScreenFx.shake(pos, 9, 60);
				shockwave(pos, 20, 20, 3, GOLD);
				HolyFx.feathers(heart, 120, 1.6, 0.34);
				sparks(heart, 60, Vec3.ZERO, 0.4);
				add(heart, 34, (poses, out, t, age, camera, facing) -> {
					for (int i = 0; i < 2; i++) {
						Draw.sprite(poses, out, MagusRenderTypes.glow(i == 0 ? "corona" : "mandala_dawn"), facing, Vec3.ZERO, 3 + 9 * Draw.easeOut(t), age * (i == 0 ? 2 : -3), Draw.alpha(i == 0 ? PALE : GOLD, (1 - t) * 0.45F));
					}
				});
			}
			case MichaelEntity.FX_GUST -> {
				blastRing(pos.add(more.scale(1.2)), more, 11, 3, PALE);
				sparks(pos.add(more.scale(1.5)), 20, more.scale(2), 0.1);
				ScreenFx.shake(pos, 4, 20);
			}
			case MichaelEntity.FX_LINE -> line(pos, more, more.length() > 40 ? 24 : more.length() > 15 ? 18 : 10);
			case MichaelEntity.FX_MARK -> {
				mark(pos, 24, (float) more.x, "mandala_dawn");
				add(pos, 24, (poses, out, t, age, camera, facing) -> Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.5F + 3 * t, 0.3F, 18, age * 0.02F, 4, Draw.alpha(GOLD, 0.5F * t), Draw.alpha(0xFFFFFF, 0.2F)));
			}
			case MichaelEntity.FX_LAND -> {
				float size = (float) more.x / 4;
				ScreenFx.shake(pos, 9 * size, 46);
				ScreenFx.flash(pos, PALE, 0.55F * size, 20);
				shockwave(pos, 13, 7 * size, 2.4F * size, GOLD);
				chips(pos, (int) (54 * size), 2.2 * size, 0.24);
				sparks(pos.add(0, 0.4, 0), (int) (40 * size), new Vec3(0, 1, 0), 0.24);
				add(pos, 70, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.04, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("cracks"), 5.4F * size, 0, Draw.alpha(0x5A4A48, 0.85F * (1 - t)));
					Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), 5.4F * size, 0, Draw.alpha(GOLD, (1 - t) * (1 - t)));
				});
			}
			case MichaelEntity.FX_POOL -> pool(pos, (float) more.x, (int) more.y);
			case MichaelEntity.FX_VERDICT -> {
				ScreenFx.flash(pos, 0xFFFFFF, 1, 90);
				ScreenFx.shake(pos, 12, 90);
				for (int i = 0; i < 46; i++) {
					Vec3 at = pos.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, 24 * Math.sqrt(RANDOM.nextFloat()), 0));
					later(RANDOM.nextInt(6), () -> spear(at, 16, 1.5F));
				}
				shockwave(pos, 26, 26, 7, GOLD);
				sparks(pos.add(0, 1, 0), 90, new Vec3(0, 1, 0), 0.6);
			}
			case MichaelEntity.FX_YIELD -> {
				ScreenFx.flash(pos, PALE, 0.6F, 50);
				HolyFx.shaft(pos.add(Vec3.directionFromRotation(0, entity == null ? 0 : entity.getYRot()).scale(-3.5)), 160, 0.9F, GOLD);
				HolyFx.feathers(pos.add(0, 4, 0), 60, 2.4, 0.04);
			}
			case MichaelEntity.FX_WITNESSED -> {
				ScreenFx.flash(pos, GOLD, 0.5F, 50);
				HolyFx.shaft(pos, 40, 1.8F, GOLD);
				HolyFx.motes(middle, 50, 1, GOLD, 0.14);
			}
			case MichaelEntity.FX_TAKEOFF -> {
				shockwave(pos, 12, 6, 0.6F, 0xFFFFFF);
				chips(pos, 14, 1, 0.1);
				HolyFx.feathers(pos.add(0, 2, 0), 22, 1, 0.1);
			}
			case MichaelEntity.FX_MIRROR -> {
				ScreenFx.flash(pos, 0xBCD4FF, 0.6F, 30);
				flare(pos.add(0, 1, 0), 14, 4, BLUE);
				shockwave(pos, 18, 6, 2.4F, BLUE);
				HolyFx.shaft(pos, 40, 1.4F, BLUE);
				HolyFx.motes(pos.add(0, 1, 0), 50, 0.5, BLUE, 0.08);
			}
			case MichaelEntity.FX_MIRROR_BREAK -> {
				ScreenFx.flash(pos, 0xBCD4FF, 0.5F, 30);
				for (int i = 0; i < 90; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 0.35), RANDOM.nextFloat() * 1.8, RANDOM.triangle(0, 0.35))).speed(scatter(0.16)).tint(0xFFFFFF, i % 2 == 0 ? BLUE : PALE).size(0.22F, 0.04F).life(24 + RANDOM.nextInt(24)).gravity(0.25F).drag(0.95F).spin(0.25F).spawn();
				}
				flare(pos.add(0, 1, 0), 12, 4, 0xFFFFFF);
			}
			case MichaelEntity.FX_CRUMBLE -> {
				for (int i = 0; i < 16; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					Vec3 at = pos.add(onRing(a, more.x + 0.6, -0.4));
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SMOKE : MagusParticles.SHARD, at).solid().speed(onRing(a, 0.03, i % 3 == 0 ? 0.03 : -0.02)).tint(0xF0ECE4, 0xC0BCB8).size(i % 3 == 0 ? 0.9F : 0.5F, i % 3 == 0 ? 2.2F : 0.4F).alpha(i % 3 == 0 ? 0.5F : 1).life(36 + RANDOM.nextInt(20)).gravity(i % 3 == 0 ? 0 : 1.2F).spin(0.1F).spawn();
				}
				ScreenFx.shake(pos, 1.2F, 40);
			}
			case MichaelEntity.FX_FEATHERS -> volley(pos, more);
			case MichaelEntity.FX_GIVE -> give(pos, entity);
			default -> {
			}
		}
	}

	private static void cut(Vec3 pos, Vec3 more) {
		boolean over = more.y > 1.5;
		float side = (float) Math.signum(more.y);
		float yaw = (float) (Mth.atan2(more.z, more.x) * Mth.RAD_TO_DEG);
		float reach = (float) MichaelEntity.CUT_REACH;
		add(pos.add(0, over ? 2 : 1.7, 0), 9, (poses, out, t, age, camera, facing) -> {
			float fade = 1 - t * t;
			poses.rotateDegrees(Axis.YP, -yaw);
			poses.rotateDegrees(Axis.XP, over ? 90 : -8 * side);
			for (int i = 0; i < 4; i++) {
				poses.pushPose();
				poses.translate(0, 0.1 * i - 0.15, 0);
				float sweep = (over ? -1 : side) * (70 - 130 * Draw.easeOut(Math.min(1, t * 1.9F)) + i * 7);
				Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), reach * (1.02F - 0.05F * i), sweep, Draw.alpha(i == 1 ? 0xFFFFFF : GOLD, (i == 1 ? 1 : 0.8F) * fade));
				poses.popPose();
			}
		});
		ScreenFx.shake(pos, over ? 4 : 2, 20);
		Vec3 flat = more.multiply(1, 0, 1);
		sparks(pos.add(flat.scale(3)).add(0, over ? 0.4 : 1.6, 0), 16, flat, 0.12);
	}

	/** One of the places that won't burn. */
	private static void pool(Vec3 pos, float radius, int life) {
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float shown = Math.min(1, age / 10) * Mth.clamp((life - age) / 8, 0, 1);
			poses.translate(0, 0.05, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * 1.1F, 0, Draw.alpha(0x10306A, 0.75F * shown));
			poses.translate(0, 0.02, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_truce"), radius, age, Draw.alpha(0xBFD8FF, shown));
			Draw.disc(poses, out, MagusRenderTypes.haze("ring"), radius * 1.05F, 0, Draw.alpha(0xE8F2FF, shown));
			Draw.tube(poses, out, MagusRenderTypes.haze("fade_up"), radius, radius, 2.4F, 0, 6, Draw.alpha(0x5A8CFF, 0.75F * shown), Draw.alpha(BLUE, 0));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), radius * 0.95F, radius * 0.9F, 14, age * 0.004F, 5, Draw.alpha(BLUE, 0.5F * shown), Draw.alpha(0xFFFFFF, 0));
		});
	}

	private static void volley(Vec3 pos, Vec3 way) {
		float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG);
		int lines = MichaelEntity.FEATHER_LINES;
		float reach = (float) MichaelEntity.FEATHER_REACH;
		ScreenFx.shake(pos, 5, 40);
		add(pos, 15, (poses, out, t, age, camera, facing) -> {
			float run = Draw.easeOut(Math.min(1, age / 8));
			float fade = Mth.clamp((1 - t) * 2.2F, 0, 1);
			for (int i = 0; i < lines; i++) {
				Vec3 dir = onRing((yaw + (i + 0.5F - lines / 2F) * 24) * Mth.DEG_TO_RAD, 1, 0);
				for (int k = 0; k < 3; k++) {
					Vec3 head = dir.scale(reach * run * (1 - 0.13F * k)).add(0, 0.7 + 0.35 * k, 0);
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(head, head.subtract(dir.scale(Math.min(5, reach * run)))), camera, 0.6F, 0.1F, Draw.alpha(0xFFFFFF, fade), Draw.alpha(GOLD, 0));
				}
			}
		});
		for (int i = 0; i < lines; i++) {
			Vec3 dir = onRing((yaw + (i + 0.5F - lines / 2F) * 24) * Mth.DEG_TO_RAD, 1, 0);
			for (int k = 0; k < 9; k++) {
				MagusParticle.of(MagusParticles.SHARD, pos.add(dir.scale(1 + k * 2)).add(0, 0.6 + RANDOM.nextFloat(), 0)).solid().speed(dir.scale(0.3).add(scatter(0.03))).tint(0xFFFFFF, 0xE8DCC0).size(0.22F, 0.1F).life(20 + RANDOM.nextInt(20)).drag(0.85F).gravity(0.05F).spin(0.2F).spawn();
			}
		}
	}

	/** The sword goes from his hands to theirs. */
	private static void give(Vec3 pos, Entity to) {
		add(pos, 96, (poses, out, t, age, camera, facing) -> {
			if (to == null) {
				return;
			}
			Vec3 there = to.position().subtract(pos);
			Vec3 flat = there.multiply(1, 0, 1);
			Vec3 from = flat.normalize().scale(1.5).add(0, 1.6, 0);
			float k = Mth.clamp((age - 22) / 40, 0, 1);
			k = k * k * (3 - 2 * k);
			Vec3 at = from.lerp(there.add(0, 1.25, 0).subtract(flat.normalize().scale(0.45)), k).add(0, 0.9 * Mth.sin(k * Mth.PI), 0);
			float shown = Mth.clamp((age - 2) / 8, 0, 1) * Mth.clamp((96 - age) / 14, 0, 1);
			float yaw = (float) (Mth.atan2(flat.z, flat.x) * Mth.RAD_TO_DEG);
			poses.pushPose();
			poses.translate(at.x, at.y, at.z);
			poses.rotateDegrees(Axis.YP, 90 - yaw);
			poses.rotateDegrees(Axis.ZP, 90);
			Draw.panel(poses, out, MagusRenderTypes.glow("great_sword"), 1.1F, 1.1F, 0, Draw.alpha(PALE, shown));
			poses.rotateDegrees(Axis.YP, 90);
			Draw.panel(poses, out, MagusRenderTypes.glow("great_sword"), 1.1F, 1.1F, 0, Draw.alpha(GOLD, shown));
			poses.popPose();
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, at, 1.8F + 0.3F * Mth.sin(age * 0.3F), 0, Draw.alpha(GOLD, 0.7F * shown));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 2.4F * k, age * 2, Draw.alpha(0xFFFFFF, 0.8F * shown));
		});
	}

	/** The sword, when he makes it as long as the city is wide. Drawn from the middle outwards, along x. */
	public static void day(PoseStack poses, SubmitNodeCollector out, float age, float grown, Vec3 camera) {
		float reach = (float) MichaelEntity.DAY_REACH * grown;
		for (int s = -1; s <= 1; s += 2) {
			poses.pushPose();
			poses.translate(0, 0.05, 0);
			poses.rotateDegrees(Axis.YP, s > 0 ? 0 : 180);
			strip(poses, out, "solid", false, reach, 0.62F, Draw.alpha(INK, 0.5F));
			poses.translate(0, 0.03, 0);
			strip(poses, out, "solid", true, reach, 0.55F, Draw.alpha(GOLD, 0.8F));
			poses.popPose();
			for (int i = 0; i < 3; i++) {
				float wobble = 0.05F * Mth.sin(age * 0.9F + i * 2);
				Draw.ribbon(poses, out, i == 1 ? MagusRenderTypes.haze("streak") : MagusRenderTypes.glow("streak"), List.of(new Vec3(s * 0.8, 0.45 + wobble, 0), new Vec3(s * reach * 0.5, 0.42, 0), new Vec3(s * reach, 0.4 - wobble, 0)), camera, 1.3F - 0.35F * i, 1.0F - 0.3F * i, Draw.alpha(i == 2 ? 0xFFFFFF : GOLD, 1), Draw.alpha(i == 2 ? 0xFFFFFF : GOLD, 0.85F));
			}
		}
	}
}
