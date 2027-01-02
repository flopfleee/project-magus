package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.FirstTryEntity;
import flopfleee.projectmagus.entity.FirstTryEntity.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Everything that comes off the First Try, and out of the floor round him. */
public final class FirstFx {
	public static final float SIZE = 1.5F;
	private static final int HOT = 0xFFD890, FIRE = 0xFF7A24, DEEP = 0xC83A10, COLD = 0xA8D8FF;

	private FirstFx() {
	}

	private static void dust(Vec3 at, int count, double spread, double out, float size) {
		for (int i = 0; i < count; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2;
			MagusParticle.of(MagusParticles.SMOKE, at.add(Math.cos(a) * spread, 0.15, Math.sin(a) * spread)).solid().speed(new Vec3(Math.cos(a) * out, 0.03 + RANDOM.nextFloat() * 0.06, Math.sin(a) * out)).tint(0x6A5E5A, 0x3A3436).size(size, size * 2.4F).alpha(0.5F).life(24 + RANDOM.nextInt(18)).drag(0.9F).spin(0.03F).spawn();
		}
	}

	private static void chips(Vec3 at, int count, double spread, double up, float size) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, at.add(RANDOM.triangle(0, spread), 0.2, RANDOM.triangle(0, spread))).solid().speed(scatter(0.16).add(0, up, 0)).tint(0x564E54, 0x2A2428).size(size * (0.6F + RANDOM.nextFloat() * 0.8F), size * 0.5F).life(24 + RANDOM.nextInt(18)).gravity(1).spin(0.2F).spawn();
		}
	}

	private static Vec3 turned(Entity who, double ahead, double side, double up) {
		Vec3 way = Vec3.directionFromRotation(0, ((net.minecraft.world.entity.LivingEntity) who).yBodyRot);
		return who.position().add(way.scale(ahead)).add(-way.z * side, up, way.x * side);
	}

	/** Once a tick, for as long as somebody can see him. */
	public static void breathe(FirstTryEntity him) {
		Act act = him.act();
		if (act == Act.SLEEP) {
			return;
		}
		boolean low = act == Act.CRACKED || act == Act.DONE || act == Act.REMAKE;
		float heat = him.heat() / 100;
		Vec3 back = turned(him, low ? 0.3 : -0.4, RANDOM.triangle(0, 1.1), low ? 5.6 : 7.1);
		if (him.tickCount % 2 == 0) {
			MagusParticle.of(MagusParticles.SMOKE, back).solid().speed(new Vec3(RANDOM.triangle(0, 0.02), 0.07 + RANDOM.nextFloat() * 0.05, RANDOM.triangle(0, 0.02))).tint(heat > 0.6F ? 0x7A4A34 : 0x4A4446, 0x1E1A1E).size(0.35F, 1.5F).alpha(0.5F).life(34 + RANDOM.nextInt(20)).spin(0.03F).spawn();
		}
		if (RANDOM.nextFloat() < 0.1F + 0.7F * heat) {
			MagusParticle.of(MagusParticles.SPARK, him.position().add(RANDOM.triangle(0, 1.6), 1 + RANDOM.nextFloat() * 5, RANDOM.triangle(0, 1.6))).speed(new Vec3(RANDOM.triangle(0, 0.05), 0.05, RANDOM.triangle(0, 0.05))).tint(HOT, DEEP).size(0.16F, 0).life(16 + RANDOM.nextInt(14)).gravity(heat > 0.7F ? 0.6F : -0.05F).spawn();
		}
		if (heat * 100 >= FirstTryEntity.HOT && RANDOM.nextFloat() < 0.5F) {
			// Dripping.
			MagusParticle.of(MagusParticles.WISP, him.position().add(RANDOM.triangle(0, 1.5), 1.5 + RANDOM.nextFloat() * 4.5, RANDOM.triangle(0, 1.5))).speed(Vec3.ZERO).tint(HOT, FIRE).size(0.24F, 0.1F).life(20).gravity(1).spawn();
		}
		if (act == Act.RAIN && him.tickCount - him.actSince > 24 && him.tickCount - him.actSince < 104) {
			for (int i = 0; i < 4; i++) {
				MagusParticle.of(MagusParticles.STREAK, turned(him, 0, RANDOM.triangle(0, 1), 7)).speed(new Vec3(RANDOM.triangle(0, 0.25), 1.1 + RANDOM.nextFloat() * 0.5, RANDOM.triangle(0, 0.25))).tint(0xFFF2C0, FIRE).size(0.5F, 0.1F).life(24).gravity(0.3F).spawn();
			}
		}
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case FirstTryEntity.FX_STEP -> {
				boolean heavy = more.x > 0;
				ScreenFx.shake(pos, heavy ? 1.1F : 0.6F, heavy ? 20 : 15);
				dust(pos, heavy ? 12 : 7, 1, 0.07, 0.5F);
				chips(pos, heavy ? 12 : 3, 0.9, 0.16, 0.16F);
			}
			case FirstTryEntity.FX_SLAM -> slam(pos, more.x > 0);
			case FirstTryEntity.FX_WAVE -> wave(pos);
			case FirstTryEntity.FX_SWEEP -> sweep(pos, (float) more.x, (float) more.y);
			case FirstTryEntity.FX_POUR -> pour(pos, (float) more.x, (float) more.y);
			case FirstTryEntity.FX_POOL -> pool(pos, (int) more.x);
			case FirstTryEntity.FX_QUENCH -> {
				ScreenFx.shake(pos, 2, 30);
				flare(pos, 8, 4, 0xE8F4FF);
				for (int i = 0; i < 4; i++) {
					later(i * 3, () -> KilnFx.steam(pos.add(0, -1.5, 0), 26, 2.2, 0.16));
				}
				for (int i = 0; i < 50; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 2), RANDOM.triangle(0, 3), RANDOM.triangle(0, 2))).speed(scatter(0.16).add(0, 0.16, 0)).tint(0xE8F6FF, 0x6AA8E0).size(0.14F, 0.04F).life(18 + RANDOM.nextInt(14)).gravity(1).spawn();
				}
			}
			case FirstTryEntity.FX_PLATE -> {
				ScreenFx.shake(pos, 3.4F, 36);
				ScreenFx.flash(pos, 0xFFFFFF, 0.3F, 20);
				shockwave(pos.add(0, -4, 0), 14, 6, 0.6F, COLD);
				KilnFx.sparks(pos, 70, new Vec3(0, 0.25, 0), 0.34);
				for (int i = 0; i < 34; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 1.5), RANDOM.triangle(0, 1.5), RANDOM.triangle(0, 1.5))).solid().speed(scatter(0.3).add(0, 0.28, 0)).tint(0xD4D6E2, 0x6A6874).size(0.24F + RANDOM.nextFloat() * 0.4F, 0.2F).life(36 + RANDOM.nextInt(24)).gravity(1).spin(0.35F).spawn();
				}
			}
			case FirstTryEntity.FX_VENT -> vent(pos);
			case FirstTryEntity.FX_BLAST -> blast(pos);
			case FirstTryEntity.FX_TANK -> {
				if (more.x > 0) {
					splash(pos);
				} else {
					fall(pos);
				}
			}
			case FirstTryEntity.FX_WAKE -> {
				for (int i = 0; i < 46; i += 4) {
					later(i, () -> {
						dust(pos.add(0, -2, 0), 4, 1.6, 0.03, 0.5F);
						chips(pos.add(RANDOM.triangle(0, 1.5), RANDOM.triangle(0, 1.5), RANDOM.triangle(0, 1.5)), 4, 0.5, 0.02, 0.12F);
						KilnFx.sparks(pos, 3, Vec3.ZERO, 0.06);
					});
				}
			}
			case FirstTryEntity.FX_MOULD -> mould(pos, (int) more.x);
			case FirstTryEntity.FX_REMAKE -> {
				Vec3 at = entity == null ? pos.add(0, 3.4, 0) : turned(entity, 1.3, 0, 3.4);
				KilnFx.sparks(at, 44, new Vec3(0, 0.16, 0), 0.24);
				flare(at, 9, 2.6F, HOT);
				shockwave(pos, 14, 5, 0.3F, FIRE);
				ScreenFx.shake(at, 1.3F, 26);
				for (int i = 0; i < 26; i++) {
					later(RANDOM.nextInt(26), () -> {
						Vec3 from = pos.add(onRing(RANDOM.nextDouble() * Math.PI * 2, 5 + RANDOM.nextFloat() * 3, 0.2));
						MagusParticle.of(MagusParticles.WISP, from).speed(at.subtract(from).scale(0.06)).tint(HOT, FIRE).size(0.34F, 0.08F).life(16).spawn();
					});
				}
			}
			case FirstTryEntity.FX_DONE -> {
				if (more.x > 0) {
					dust(pos.add(0, -3, 0), 40, 1.6, 0.06, 0.9F);
					chips(pos.add(0, -1, 0), 60, 1.5, 0.12, 0.3F);
					KilnFx.steam(pos, 16, 1.5, 0.04);
					return;
				}
				flare(pos, 24, 4, HOT);
				for (int i = 0; i < 60; i++) {
					later(i, () -> MagusParticle.of(MagusParticles.SPARK, pos.add(RANDOM.triangle(0, 1.4), RANDOM.triangle(0, 2), RANDOM.triangle(0, 1.4))).speed(new Vec3(RANDOM.triangle(0, 0.03), 0.08 + RANDOM.nextFloat() * 0.07, RANDOM.triangle(0, 0.03))).tint(0xFFF2D0, FIRE).size(0.24F, 0).life(40 + RANDOM.nextInt(30)).spawn());
				}
			}
			case FirstTryEntity.FX_GLINT -> {
				flare(pos, 7, 1.9F, 0xFFF0C8);
				add(pos, 8, (poses, out, t, age, camera, facing) -> Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, Vec3.ZERO, 2.8F * Mth.sin(t * Mth.PI), 20 + age * 5, Draw.alpha(0xFFF4D0, 1)));
			}
			case FirstTryEntity.FX_CORE -> {
				ScreenFx.shake(pos, 3, 40);
				ScreenFx.flash(pos, FIRE, 0.35F, 30);
				flare(pos, 14, 5.5F, FIRE);
				shockwave(pos.add(0, -4, 0), 18, 9, 0.8F, FIRE);
				KilnFx.sparks(pos, 90, new Vec3(0, 0.2, 0), 0.4);
			}
			case FirstTryEntity.FX_RUN -> {
				ScreenFx.shake(pos, 1, 18);
				dust(pos, 9, 1.2, 0.05, 0.7F);
				chips(pos, 8, 1.2, 0.2, 0.18F);
				KilnFx.sparks(pos.add(0, 0.2, 0), 8, more.scale(-0.15).add(0, 0.14, 0), 0.1);
			}
			case FirstTryEntity.FX_CLANG -> {
				KilnFx.sparks(pos, 9, Vec3.ZERO, 0.13);
				flare(pos, 4, 0.5F, 0xC8DCFF);
			}
			case FirstTryEntity.FX_COOL -> KilnFx.steam(pos.add(0, -1.5, 0), 9, 1.3, 0.07);
			case FirstTryEntity.FX_SLAG -> {
				Vec3 side = new Vec3(-more.z, 0, more.x);
				// Four fingers of it, thrown off the end of the fist. Each one is bright at the tip, and thins out and cools behind.
				for (int finger = 0; finger < 4; finger++) {
					float out = finger - 1.5F;
					finger(pos, more, side.scale(out), 1.25F - 0.16F * finger, 6.2F - 0.7F * Math.abs(out));
				}
				for (int i = 1; i < 7; i++) {
					Vec3 at = pos.add(more.scale(i));
					double wide = 0.35 + 0.16 * i;
					later(1 + i, () -> {
						for (int j = 0; j < 6; j++) {
							Vec3 by = side.scale((RANDOM.nextDouble() * 2 - 1) * wide).add(more.scale(RANDOM.nextDouble()));
							MagusParticle.of(MagusParticles.WISP, at.add(by).add(0, 0.1, 0)).speed(more.scale(0.05).add(0, 0.05 + RANDOM.nextFloat() * 0.07, 0)).tint(HOT, DEEP).size(0.2F + RANDOM.nextFloat() * 0.1F, 0.02F).life(8 + RANDOM.nextInt(9)).drag(0.92F).spawn();
						}
						KilnFx.sparks(at.add(0, 0.3, 0), 2, more.scale(0.16).add(0, 0.14, 0), 0.05);
					});
				}
			}
			default -> CinderFx.play(what, pos, more);
		}
	}

	private static void finger(Vec3 pos, Vec3 more, Vec3 side, float high, float reach) {
		int life = 15;
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float head = reach * Draw.easeOut(Mth.clamp(age / 8, 0, 1)), tail = reach * Mth.clamp((age - 3) / 11, 0, 1);
			if (head - tail < 0.05F) {
				return;
			}
			List<Vec3> line = new ArrayList<>();
			for (int i = 0; i <= 10; i++) {
				float far = Mth.lerp(i / 10F, head, tail), k = far / reach;
				// Together at the fist, apart at the far end, and down to the ground on the way.
				line.add(more.scale(0.5 + far).add(side.scale(0.18 + 0.42 * k)).add(0, 0.08 + high * (1 - k * k), 0));
			}
			float fade = Math.min(1, (1 - t) * 2.5F);
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.16F, 0.5F, Draw.alpha(FIRE, 0.95F * fade), Draw.alpha(DEEP, 0));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.08F, 0.16F, Draw.alpha(0xFFF2D0, fade), Draw.alpha(FIRE, 0));
			// A bead of it at the front, which is the part that lands.
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, line.getFirst(), 0.42F * fade, 0, Draw.alpha(FIRE, fade));
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, line.getFirst(), 0.17F * fade, 0, Draw.alpha(0xFFF2D0, fade));
		});
	}

	private static void slam(Vec3 pos, boolean hot) {
		ScreenFx.shake(pos, 3.6F, 34);
		shockwave(pos, 11, 4.6F, 0.9F, hot ? FIRE : 0xD8C8B8);
		dust(pos, 20, 1.6, 0.16, 0.9F);
		chips(pos, 34, 1.6, 0.34, 0.3F);
		KilnFx.sparks(pos.add(0, 0.3, 0), hot ? 50 : 20, new Vec3(0, 0.3, 0), 0.26);
		if (hot) {
			flare(pos.add(0, 0.5, 0), 8, 3, FIRE);
		}
		float turn = RANDOM.nextFloat() * 360;
		add(pos, 90, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.05, 0);
			float fade = Math.min(1, (1 - t) * 2.5F);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), 3.2F, 0, Draw.alpha(0x140C0A, 0.6F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), 3.3F * Math.min(1, age / 3), turn, Draw.alpha(hot ? FIRE : DEEP, fade * (hot ? 1 : 0.7F)));
		});
	}

	/** It goes at a speed that you can see coming, and stays below the knee. */
	private static void wave(Vec3 pos) {
		int life = (int) ((FirstTryEntity.WAVE - FirstTryEntity.SLAM_REACH) / FirstTryEntity.WAVE_SPEED) + 1;
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float r = (float) (FirstTryEntity.SLAM_REACH + age * FirstTryEntity.WAVE_SPEED);
			float fade = Math.min(1, (1 - t) * 4);
			poses.translate(0, 0.07, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r * 1.06F, 0, Draw.alpha(FIRE, 0.9F * fade));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r + 0.25F, 1.05F, age * 0.03F, 18, Draw.alpha(FIRE, 0.95F * fade), Draw.alpha(HOT, 0));
			Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), r + 0.05F, r + 0.1F, 0.5F, 0, 12, Draw.alpha(0xFFF0C0, 0.9F * fade), Draw.alpha(FIRE, 0));
		});
		for (int i = 0; i < life; i++) {
			double r = FirstTryEntity.SLAM_REACH + i * FirstTryEntity.WAVE_SPEED;
			later(i, () -> {
				for (int j = 0; j < 9; j++) {
					Vec3 at = pos.add(onRing(RANDOM.nextDouble() * Math.PI * 2, r, 0.1));
					MagusParticle.of(MagusParticles.SPARK, at).speed(at.subtract(pos).normalize().scale(0.25).add(0, 0.16, 0)).tint(0xFFF0C0, FIRE).size(0.17F, 0.02F).life(12).gravity(0.7F).spawn();
				}
			});
		}
	}

	private static void sweep(Vec3 pos, float yaw, float reach) {
		Vec3 ahead = Vec3.directionFromRotation(0, yaw);
		double to = Math.atan2(ahead.z, ahead.x);
		add(pos, 13, (poses, out, t, age, camera, facing) -> {
			// From his right round to his left.
			float front = Math.min(1, age / 5);
			float fade = Math.min(1, (1 - t) * 1.8F);
			for (int band = 0; band < 2; band++) {
				float r = reach - 0.4F - band * 0.7F;
				List<Vec3> points = new ArrayList<>();
				for (int i = 0; i <= 18; i++) {
					double a = to + Mth.lerp(front * (1 - i / 18F * 0.9F), 1.75, -1.75);
					points.add(new Vec3(Math.cos(a) * r, 0.12 * Math.sin(i), Math.sin(a) * r));
				}
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), points, camera, band == 0 ? 1.5F : 0.7F, 0.15F, Draw.alpha(band == 0 ? FIRE : 0xFFF2D0, 0.95F * fade), Draw.alpha(DEEP, 0));
			}
		});
		for (int i = 0; i < 5; i++) {
			double a = to + Mth.lerp(i / 4.0, 1.6, -1.6);
			later(i, () -> {
				Vec3 at = pos.add(Math.cos(a) * reach * 0.8, -1.1, Math.sin(a) * reach * 0.8);
				dust(at, 5, 0.6, 0.06, 0.6F);
				KilnFx.sparks(at, 8, new Vec3(Math.sin(a) * 0.3, 0.12, -Math.cos(a) * 0.3), 0.1);
			});
		}
		ScreenFx.shake(pos, 1.4F, 18);
	}

	private static void pour(Vec3 pos, float yaw, float out) {
		Vec3 ahead = Vec3.directionFromRotation(0, yaw);
		float reach = out - 1.5F;
		List<Vec3> path = new ArrayList<>();
		for (int i = 0; i <= 14; i++) {
			float k = i / 14F;
			path.add(ahead.scale(reach * k).add(0, -3.95 * k * k * (reach > 6 ? 1 : 0.5 + reach / 12), 0));
		}
		add(pos, 4, (poses, submit, t, age, camera, facing) -> {
			Draw.ribbon(poses, submit, MagusRenderTypes.glow("solid"), path, camera, 0.42F, 0.8F, Draw.alpha(0xFF8A30, 0.8F), Draw.alpha(FIRE, 0.7F));
			Draw.ribbon(poses, submit, MagusRenderTypes.glow("streak"), path, camera, 1.3F, 2.3F, Draw.alpha(FIRE, 0.8F), Draw.alpha(DEEP, 0.8F));
			Draw.ribbon(poses, submit, MagusRenderTypes.glow("solid"), path, camera, 0.13F, 0.26F, Draw.alpha(0xFFF6D0, 0.8F), Draw.alpha(0xFFE090, 0.7F));
		});
		Vec3 end = pos.add(path.getLast());
		for (int i = 0; i < 8; i++) {
			Vec3 at = pos.add(path.get(RANDOM.nextInt(path.size())));
			MagusParticle.of(MagusParticles.WISP, at.add(scatter(0.25))).speed(ahead.scale(0.3).add(scatter(0.06))).tint(0xFFF2C0, FIRE).size(0.45F, 0.15F).life(12).gravity(0.9F).spawn();
		}
		KilnFx.sparks(end, 12, new Vec3(0, 0.22, 0).add(ahead.scale(0.15)), 0.2);
		KilnFx.steam(end, 2, 0.8, 0.07);
		ScreenFx.shake(end, 0.6F, 14);
	}

	private static void pool(Vec3 pos, int life) {
		float turn = RANDOM.nextFloat() * 360;
		double up = 0.05 + RANDOM.nextFloat() * 0.03;
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, up, 0);
			float grow = Draw.easeOut(Math.min(1, age / 8));
			float fade = Math.min(1, (1 - t) * 5);
			Draw.disc(poses, out, MagusRenderTypes.haze("molten_pool"), 2F * grow, turn, Draw.alpha(Draw.mix(0xFFFFFF, 0x8A5A4A, t), fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 2.5F * grow, 0, Draw.alpha(FIRE, 0.55F * fade * (1 - 0.5F * t)));
		});
		for (int i = 6; i < life; i += 9) {
			later(i, () -> MagusParticle.of(MagusParticles.WISP, pos.add(RANDOM.triangle(0, 1.2), 0.1, RANDOM.triangle(0, 1.2))).speed(new Vec3(0, 0.06, 0)).tint(HOT, DEEP).size(0.3F, 0).life(16).spawn());
		}
	}

	private static void vent(Vec3 pos) {
		float reach = (float) FirstTryEntity.VENT_REACH;
		add(pos, 55, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * 1.05F, 0, Draw.alpha(FIRE, 0.4F + 0.6F * t));
			Draw.disc(poses, out, MagusRenderTypes.glow("glow"), reach * (0.4F + 0.9F * t), 0, Draw.alpha(DEEP, 0.9F * t));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * (1.9F - 0.85F * t), age * 2, Draw.alpha(HOT, t));
		});
		for (int i = 0; i < 55; i++) {
			int when = i;
			later(i, () -> {
				Vec3 at = pos.add(RANDOM.triangle(0, 2), 0.1, RANDOM.triangle(0, 2));
				MagusParticle.of(MagusParticles.SPARK, at).speed(new Vec3(0, 0.08 + 0.004 * when, 0)).tint(HOT, DEEP).size(0.2F, 0.02F).life(22).spawn();
				if (when % 5 == 0) {
					KilnFx.steam(at, 1, 0.3, 0.08);
				}
			});
		}
	}

	private static void blast(Vec3 pos) {
		ScreenFx.shake(pos, 2, 26);
		shockwave(pos, 12, 5, 0.6F, FIRE);
		float reach = (float) FirstTryEntity.VENT_REACH;
		add(pos, 36, (poses, out, t, age, camera, facing) -> {
			float k = Math.min(Draw.easeOut(Math.min(1, age / 5)), Mth.clamp((1 - t) * 5, 0, 1));
			for (int i = 0; i < 3; i++) {
				float r = reach * (1 - 0.27F * i) * (0.5F + 0.5F * k);
				Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r * (0.75F + 0.1F * i), (8.5F + 2 * i) * k, age * (i == 1 ? -0.08F : 0.06F), 4 - i, Draw.alpha(i == 2 ? 0xFFF2C0 : i == 1 ? HOT : FIRE, 0.95F * k), Draw.alpha(DEEP, 0));
			}
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("glow"), reach * 1.6F, 0, Draw.alpha(FIRE, k));
		});
		for (int i = 0; i < 34; i++) {
			later(i, () -> {
				for (int j = 0; j < 5; j++) {
					MagusParticle.of(j % 2 == 0 ? MagusParticles.WISP : MagusParticles.STREAK, pos.add(RANDOM.triangle(0, 2.4), 0.2, RANDOM.triangle(0, 2.4))).speed(new Vec3(RANDOM.triangle(0, 0.06), 0.45 + RANDOM.nextFloat() * 0.45, RANDOM.triangle(0, 0.06))).tint(0xFFF2C0, DEEP).size(0.7F, 0.1F).life(16 + RANDOM.nextInt(10)).spawn();
				}
			});
		}
	}

	/** Four blocks' worth of water, on its way down. */
	private static void fall(Vec3 hatch) {
		add(hatch, 16, (poses, out, t, age, camera, facing) -> {
			float down = Math.min(5, age * age * 0.032F + age * 0.1F);
			poses.translate(0, -down, 0);
			Draw.tube(poses, out, MagusRenderTypes.haze("curtain"), 1.15F, 1.9F, down, age * 0.05F, 3, Draw.alpha(0xDCF0FF, 0.95F), Draw.alpha(0x5A9AE0, 0.9F));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.9F, 1.5F, down, -age * 0.06F, 2, Draw.alpha(0x8AC8FF, 0.5F), Draw.alpha(0x3A6AB0, 0.4F));
		});
		for (int i = 0; i < 14; i++) {
			later(i, () -> {
				for (int j = 0; j < 7; j++) {
					MagusParticle.of(MagusParticles.SHARD, hatch.add(RANDOM.triangle(0, 1.7), 0, RANDOM.triangle(0, 1.7))).speed(new Vec3(0, -0.3, 0)).tint(0xE0F2FF, 0x6AA8E8).size(0.2F, 0.1F).life(14).gravity(1).spawn();
				}
			});
		}
	}

	private static void splash(Vec3 pos) {
		float reach = (float) FirstTryEntity.TANK_REACH;
		ScreenFx.shake(pos, 1.6F, 22);
		shockwave(pos, 14, reach, 0.7F, COLD);
		KilnFx.steam(pos.add(0, 0.3, 0), 36, reach * 0.6, 0.06);
		for (int i = 0; i < 110; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2, out = 0.12 + RANDOM.nextDouble() * 0.38;
			MagusParticle.of(MagusParticles.SHARD, pos.add(Math.cos(a), 0.2, Math.sin(a))).speed(new Vec3(Math.cos(a) * out, 0.15 + RANDOM.nextFloat() * 0.35, Math.sin(a) * out)).tint(0xE8F6FF, 0x5A98E0).size(0.2F, 0.05F).life(18 + RANDOM.nextInt(14)).gravity(1).spawn();
		}
		add(pos, 50, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.06, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), reach * Draw.easeOut(Math.min(1, age / 8)), 0, Draw.alpha(0x1A2A40, 0.6F * (1 - t)));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * Draw.easeOut(Math.min(1, age / 8)), 0, Draw.alpha(COLD, 0.7F * (1 - t)));
		});
	}

	/** Pressed into the floor, filled, and turned out. */
	private static void mould(Vec3 pos, int life) {
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.06, 0);
			float grow = Draw.easeOut(Math.min(1, age / 6));
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), 1.7F * grow, 0, Draw.alpha(0x2A1810, 0.9F));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 1.9F * grow, 0, Draw.alpha(FIRE, 0.5F + 0.5F * t));
			Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 2.3F * t, 0, Draw.alpha(HOT, t));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 1.1F, 0.8F, 2.6F * t, age * 0.04F, 3, Draw.alpha(FIRE, 0.9F), Draw.alpha(HOT, 0));
		});
		later(life - 1, () -> {
			chips(pos, 20, 0.8, 0.24, 0.2F);
			dust(pos, 10, 0.7, 0.07, 0.6F);
			KilnFx.sparks(pos.add(0, 0.5, 0), 24, new Vec3(0, 0.2, 0), 0.18);
		});
	}
}
