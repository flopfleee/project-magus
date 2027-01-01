package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.CinderMage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** What the Cinderkin do with fire. */
final class CinderFx {
	private static final int HOT = 0xFFD890, FIRE = 0xFF7A24, DEEP = 0xC83A10;

	private CinderFx() {
	}

	private static void wisps(Vec3 at, int count, double spread, double rise) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.WISP, at.add(RANDOM.triangle(0, spread), 0.1, RANDOM.triangle(0, spread))).speed(new Vec3(RANDOM.triangle(0, 0.03), rise * (0.5 + RANDOM.nextFloat()), RANDOM.triangle(0, 0.03))).tint(HOT, DEEP).size(0.5F, 0.05F).life(12 + RANDOM.nextInt(12)).spawn();
		}
	}

	/** @return whether it was one of these */
	static boolean play(int what, Vec3 pos, Vec3 more) {
		switch (what) {
			case CinderMage.FX_BURST -> {
				flare(pos, 6, 1.3F, FIRE);
				shockwave(pos, 7, 1, 0, FIRE);
				KilnFx.sparks(pos, 16, more.scale(-0.08), 0.16);
			}
			case CinderMage.FX_MARK -> {
				int life = (int) more.x;
				float reach = (float) CinderMage.ERUPTS;
				add(pos, life, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.07, 0);
					float late = Mth.clamp(1 - (life - age) / CinderMage.MARK, 0, 1);
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach, 0, Draw.alpha(FIRE, 0.35F + 0.65F * late));
					Draw.disc(poses, out, MagusRenderTypes.glow("glow"), reach * 1.1F * late, 0, Draw.alpha(DEEP, 0.9F * late));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * (1.9F - 0.9F * late), age * 3, Draw.alpha(HOT, late));
				});
				for (int i = 0; i < life; i += 3) {
					later(i, () -> wisps(pos, 1, 1, 0.06));
				}
			}
			case CinderMage.FX_ERUPT -> {
				ScreenFx.shake(pos, 1, 14);
				shockwave(pos, 8, 2.4F, 0.4F, FIRE);
				wisps(pos, 18, 1, 0.4);
				KilnFx.sparks(pos, 18, new Vec3(0, 0.3, 0), 0.14);
				float reach = (float) CinderMage.ERUPTS;
				add(pos, 13, (poses, out, t, age, camera, facing) -> {
					float k = Mth.sin((float) Math.sqrt(t) * Mth.PI);
					for (int i = 0; i < 2; i++) {
						float r = reach * (0.9F - 0.4F * i);
						Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r * 0.6F, (4.2F + i) * k, age * (i == 0 ? 0.09F : -0.13F), 3, Draw.alpha(i == 0 ? FIRE : 0xFFF0B8, 0.95F * k), Draw.alpha(DEEP, 0));
					}
				});
			}
			case CinderMage.FX_SWING -> {
				Vec3 ahead = Vec3.directionFromRotation(0, (float) more.x);
				double to = Math.atan2(ahead.z, ahead.x);
				add(pos, 9, (poses, out, t, age, camera, facing) -> {
					float front = Math.min(1, age / 4);
					List<Vec3> points = new ArrayList<>();
					for (int i = 0; i <= 14; i++) {
						double a = to + Mth.lerp(front * (1 - i / 14F * 0.9F), 1.4, -1.4);
						points.add(new Vec3(Math.cos(a) * more.y * 0.85, 0, Math.sin(a) * more.y * 0.85));
					}
					float fade = Math.min(1, (1 - t) * 2);
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), points, camera, 0.9F, 0.1F, Draw.alpha(FIRE, 0.95F * fade), Draw.alpha(DEEP, 0));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), points, camera, 0.35F, 0.05F, Draw.alpha(0xFFF0C0, fade), Draw.alpha(FIRE, 0));
				});
				KilnFx.sparks(pos.add(ahead.scale(2)), 14, ahead.scale(0.1), 0.14);
			}
			case CinderMage.FX_KINDLE -> {
				wisps(pos, 26, 0.5, 0.16);
				shockwave(pos, 12, 1.5F, 0.4F, HOT);
				add(pos, 20, (poses, out, t, age, camera, facing) -> Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.7F, 0.5F, 2.4F, age * 0.08F, 2, Draw.alpha(HOT, 0.9F * (1 - t)), Draw.alpha(FIRE, 0)));
			}
			case CinderMage.FX_STEP -> {
				wisps(pos, 24, 0.5, 0.2);
				KilnFx.sparks(pos.add(0, 1, 0), 24, Vec3.ZERO, 0.16);
				flare(pos.add(0, 1, 0), 8, 1.5F, FIRE);
			}
			default -> {
				return false;
			}
		}
		return true;
	}
}
