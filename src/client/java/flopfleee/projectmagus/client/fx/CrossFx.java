package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.crossing.Roads;
import flopfleee.projectmagus.entity.CollectorEntity;
import flopfleee.projectmagus.entity.CollectorEntity.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Lamplight, paper, and everybody else's sky. And whatever the Collector is doing about what you owe. */
public final class CrossFx {
	private static final int LAMP = 0xFFD890, AMBER = 0xFFA040, TEAL = 0x7CE0E0, INK = 0x1A0C12, BLOOD = 0xFF4030, PAPER = 0xF4E8CC;
	private static final float FAR = 200;

	private CrossFx() {
	}

	private static void sparks(Vec3 at, int count, double spread, double speed, int from, int to, int life) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, at.add(scatter(spread))).speed(scatter(speed)).tint(from, to).size(0.16F + RANDOM.nextFloat() * 0.14F, 0.02F).life(life + RANDOM.nextInt(life)).drag(0.92F).spawn();
		}
	}

	/** Bits of it, coming down. */
	private static void scraps(Vec3 at, int count, double spread, double speed, double rise) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, at.add(scatter(spread))).solid().speed(scatter(speed).add(0, rise * RANDOM.nextFloat(), 0)).tint(PAPER, 0xB8A888).size(0.14F + RANDOM.nextFloat() * 0.08F, 0.1F).life(34 + RANDOM.nextInt(40)).gravity(0.1F).drag(0.92F).spin(0.2F).spawn();
		}
	}

	private static void ink(Vec3 at, int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SMOKE, at.add(scatter(spread))).solid().speed(scatter(speed)).tint(0x3A1420, INK).size(0.3F, 0.9F).alpha(0.85F).life(12 + RANDOM.nextInt(14)).drag(0.9F).spin(0.05F).spawn();
		}
	}

	private static void dust(Vec3 at, int count, double reach) {
		for (int i = 0; i < count; i++) {
			double a = RANDOM.nextDouble() * Math.PI * 2;
			MagusParticle.of(MagusParticles.SMOKE, at.add(Math.cos(a) * reach * 0.7, 0.2, Math.sin(a) * reach * 0.7)).solid().speed(new Vec3(Math.cos(a) * 0.08, 0.03, Math.sin(a) * 0.08)).tint(0xB8AC98, 0x6A6058).size(0.5F, 1.5F).alpha(0.6F).life(20 + RANDOM.nextInt(16)).drag(0.9F).spawn();
		}
	}

	private static void mark(Vec3 pos, int ticks, float reach, int colour) {
		add(pos, ticks, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.07, 0);
			float fade = Mth.clamp(age / 3, 0, 1);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), reach * (0.35F + 0.65F * t), 0, Draw.alpha(0x180408, 0.7F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach, 0, Draw.alpha(colour, 0.95F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * (1.6F - 0.6F * t), 0, Draw.alpha(LAMP, 0.9F * t));
		});
	}

	/** A link chain, or the place where there is about to be one. */
	private static void chain(PoseStack poses, SubmitNodeCollector out, Vec3 to, Vec3 camera, float wide, int colour) {
		int pieces = Math.max(1, (int) (to.length() / 2));
		for (int i = 0; i < pieces; i++) {
			Vec3 a = to.scale(i / (double) pieces), b = to.scale((i + 1) / (double) pieces);
			Draw.ribbon(poses, out, MagusRenderTypes.haze("links"), List.of(a, b), camera, wide, wide, colour, colour);
		}
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case 1 -> {
				ink(pos, 5, 0.1, 0.05);
				sparks(pos, 8, 0.05, 0.08, 0xFF8060, 0x801820, 7);
			}
			case 2 -> scraps(pos, 4, 0.1, 0.06, 0.05);
			case 3 -> sparks(pos, 12, 0.05, 0.1, 0xFFF4D0, 0xC08A30, 8);
			case 4 -> {
				dust(pos, 14, 0.5);
				scraps(pos.add(0, 1, 0), 10, 0.5, 0.06, 0.06);
			}
			case CollectorEntity.FX_MARK -> mark(pos, (int) more.y, (float) more.x, BLOOD);
			case CollectorEntity.FX_SLAM -> {
				ScreenFx.shake(pos, more.y > 0 ? 3 : 2, 12);
				shockwave(pos, 11, (float) more.x, 0.5F, more.y > 0 ? LAMP : BLOOD);
				dust(pos, 22, more.x);
				if (more.y == 0) {
					stamped(pos, (float) more.x * 0.75F, 60);
				}
			}
			case CollectorEntity.FX_CHAIN_LINE -> add(pos, 24, (poses, out, t, age, camera, facing) -> {
				float fade = Mth.clamp(age / 3, 0, 1);
				Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), List.of(Vec3.ZERO, more), camera, 0.05F + 0.05F * t, 0.05F + 0.05F * t, Draw.alpha(BLOOD, 0.9F * fade), Draw.alpha(BLOOD, 0.9F * fade));
				Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), List.of(new Vec3(0, -0.62, 0), more.add(0, -0.62, 0)), camera, 0.9F, 0.9F, Draw.alpha(BLOOD, 0.1F + 0.16F * t), Draw.alpha(BLOOD, 0.1F + 0.16F * t));
			});
			case CollectorEntity.FX_CHAIN -> {
				ScreenFx.shake(pos.add(more.scale(0.5)), 2, 8);
				add(pos, 16, (poses, out, t, age, camera, facing) -> {
					Vec3 to = more.scale(Draw.easeOut(Math.min(1, age / 3)));
					float fade = Mth.clamp((1 - t) * 3, 0, 1);
					chain(poses, out, to, camera, 0.24F, Draw.alpha(0x8A8494, fade));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, to), camera, 0.5F * (1 - t), 0.5F * (1 - t), Draw.alpha(BLOOD, 0.9F * (1 - t)), Draw.alpha(BLOOD, 0.9F * (1 - t)));
				});
				for (int i = 1; i < 10; i++) {
					sparks(pos.add(more.scale(i / 10.0)), 3, 0.2, 0.08, LAMP, 0xA03020, 7);
				}
			}
			case 9 -> { // most of a parapet
				Vec3 to = more.subtract(pos);
				add(pos, 22, (poses, out, t, age, camera, facing) -> {
					Vec3 at = to.scale(t).add(0, 5 * t * (1 - t) * 1.6, 0);
					poses.translate(at.x, at.y, at.z);
					poses.rotateDegrees(Axis.XP, age * 21);
					poses.rotateDegrees(Axis.ZP, age * 13);
					for (int i = 0; i < 3; i++) {
						poses.pushPose();
						poses.rotateDegrees(i == 0 ? Axis.YP : i == 1 ? Axis.XP : Axis.ZP, i == 0 ? 90 : 90 * i);
						Draw.panel(poses, out, MagusRenderTypes.haze("solid"), 0.62F, 0.62F, 0, i == 0 ? 0xFF8A8890 : i == 1 ? 0xFF706E78 : 0xFFA09EA6);
						poses.popPose();
					}
				});
			}
			case 10 -> opening(pos);
			case 11 -> {
				sparks(pos.add(0, 1, 0), 26, 0.4, 0.1, TEAL, 0xFFE0A0, 12);
				shockwave(pos, 12, 1.8F, 0.4F, TEAL);
			}
			case 12 -> {
				flare(pos, 20, 1.6F, LAMP);
				sparks(pos, 30, 0.2, 0.08, LAMP, AMBER, 16);
			}
			case 13 -> {
				List<Vec3> line = List.of(Vec3.ZERO, more.scale(0.5), more);
				add(pos, 9, (poses, out, t, age, camera, facing) -> {
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.35F * (1 - t), 0.1F * (1 - t), Draw.alpha(0xF4F8FF, 1 - t), Draw.alpha(0xC8D8FF, 1 - t));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), line, camera, 0.04F * (1 - t), 0.02F, Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(0xFFFFFF, 1 - t));
				});
			}
			case 14 -> {
				int count = (int) more.x;
				add(pos, count < 3 ? 16 : 22, (poses, out, t, age, camera, facing) -> {
					float size = count < 3 ? 0.55F + 0.4F * (1 - Draw.easeOut(Math.min(1, age / 4))) : 0.8F + 2.4F * Draw.easeOut(t);
					Draw.sprite(poses, out, MagusRenderTypes.glow("seal_mark"), facing, Vec3.ZERO, size, 0, Draw.alpha(BLOOD, 1 - t * t));
				});
				if (count >= 3) {
					ScreenFx.shake(pos, 2, 10);
					flare(pos, 10, 2, BLOOD);
					sparks(pos, 34, 0.2, 0.24, 0xFFB080, 0xA01820, 12);
				}
			}
			case 15 -> { // underlined, and then crossed out
				List<Vec3> line = new ArrayList<>();
				for (int i = 0; i <= 14; i++) {
					line.add(more.scale(i / 14.0).add(0, 0.05 * Math.sin(i * 1.9), 0));
				}
				add(pos, 20, (poses, out, t, age, camera, facing) -> {
					int upto = Math.max(2, Math.min(line.size(), (int) (age * 4)));
					float fade = 1 - t * t;
					Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), line.subList(0, upto), camera, 0.09F * fade, 0.05F * fade, Draw.alpha(INK, fade), Draw.alpha(0x50101C, fade));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line.subList(0, upto), camera, 0.4F * fade, 0.3F * fade, Draw.alpha(BLOOD, fade), Draw.alpha(0xFF8050, fade));
				});
				for (int i = 2; i <= 14; i += 2) {
					Vec3 at = pos.add(line.get(i));
					later(i / 4, () -> ink(at, 2, 0.1, 0.03));
				}
			}
			case 16 -> add(pos.add(0, 0.5, 0), 20, (poses, out, t, age, camera, facing) -> {
				float up = 3.2F * t * (1 - t);
				poses.translate(0, up, 0);
				poses.rotate(facing);
				float flip = Mth.cos(age * 0.9F);
				Draw.panel(poses, out, MagusRenderTypes.haze("orb"), 0.16F, Math.max(0.02F, 0.16F * Math.abs(flip)), 0, flip > 0 ? 0xFFFFE08A : 0xFFC88A48);
				Draw.panel(poses, out, MagusRenderTypes.glow("star"), 0.34F, 0.34F, age * 9, Draw.alpha(more.x > 0 ? 0xFFF0B0 : TEAL, 0.8F * t));
			});
			case 17 -> {
				sparks(pos, 16, 0.2, 0.14, 0xFFF4C0, 0xE0A030, 10);
				flare(pos, 8, 1.1F, 0xFFE08A);
				if (more.x == 0) {
					scraps(pos, 8, 0.3, 0.1, 0.08);
				}
			}
			case 18 -> {
				int count = (int) more.x;
				add(pos, 24, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.25 * t, 0);
					poses.rotate(facing);
					for (int i = 0; i < count; i++) {
						poses.pushPose();
						if (i == 4) {
							poses.rotateDegrees(Axis.ZP, 62);
						} else {
							poses.translate((i - 1.5) * 0.11, 0, 0);
						}
						Draw.panel(poses, out, MagusRenderTypes.glow("solid"), 0.02F, i == 4 ? 0.26F : 0.15F, 0, Draw.alpha(BLOOD, 1 - t * t));
						poses.popPose();
					}
				});
			}
			case 19 -> {
				dust(pos, 18, 0.5);
				blastRing(pos.add(0, 0.6, 0), more, 12, 1.6F, LAMP);
				sparks(pos, 22, 0.3, 0.12, LAMP, AMBER, 12);
			}
			default -> his(what, pos, more, entity);
		}
	}

	private static void stamped(Vec3 pos, float size, int ticks) {
		add(pos, ticks, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.06, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("seal_mark"), size, 0, Draw.alpha(BLOOD, 0.9F * (1 - t) * (1 - t) + (age < 4 ? 0.1F : 0)));
		});
	}

	/** Four roads and a light in the middle of them, for as long as it takes. */
	private static void opening(Vec3 pos) {
		add(pos, Crossing.OPENING + 6, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.06, 0);
			float far = 9 * Draw.easeOut(Math.min(1, age / 30)), fade = Mth.clamp(age / 8, 0, 1);
			for (int i = 0; i < 4; i++) {
				poses.pushPose();
				poses.rotateDegrees(Axis.YP, 90 * i);
				Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
					int near = Draw.alpha(LAMP, 0.6F * fade), off = Draw.alpha(AMBER, 0);
					Draw.vertex(pose, vc, -0.5F, 0, 0, 0, 0, near);
					Draw.vertex(pose, vc, 0.5F, 0, 0, 1, 0, near);
					Draw.vertex(pose, vc, 0.5F, 0, far, 1, 1, off);
					Draw.vertex(pose, vc, -0.5F, 0, far, 0, 1, off);
				});
				for (int k = 1; k < 5; k++) {
					double d = k * 2;
					if (d < far) {
						for (int side = -1; side <= 1; side += 2) {
							Vec3 at = new Vec3(side * 0.9, 0.9 + 0.1 * Math.sin(age * 0.2 + k), d);
							poses.pushPose();
							poses.translate(at.x, at.y, at.z);
							poses.rotateDegrees(Axis.YP, -90 * i);
							Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.5F, 0, Draw.alpha(LAMP, 0.9F));
							poses.popPose();
						}
					}
				}
				poses.popPose();
			}
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 1.2F + 1.6F * t, age * 2, Draw.alpha(TEAL, 0.9F * fade));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 1.1F, 0.8F, 5 * t, age * 0.01F, 4, Draw.alpha(TEAL, 0.7F * t), Draw.alpha(TEAL, 0));
		});
		later(Crossing.OPENING - 4, () -> ScreenFx.flash(pos, LAMP, 1, 16));
	}

	// ------------------------------------------------------------------ his

	private static void his(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case CollectorEntity.FX_ARRIVE -> {
				stamped(pos, 4, 110);
				for (int i = 0; i < 40; i += 2) {
					int when = i;
					later(i, () -> {
						double a = when * 0.5;
						scraps(pos.add(Math.cos(a) * 1.6, 0.2 + when * 0.1, Math.sin(a) * 1.6), 4, 0.2, 0.05, 0.05);
						ink(pos.add(0, when * 0.08, 0), 4, 0.6, 0.04);
					});
				}
			}
			case CollectorEntity.FX_STAMP -> {
				int ticks = (int) more.y;
				float reach = (float) more.x;
				mark(pos, ticks, reach, BLOOD);
				add(pos, ticks + 9, (poses, out, t, age, camera, facing) -> {
					// It hangs up there for most of it, and then it doesn't.
					float k = Mth.clamp((age - ticks + 5) / 5, 0, 1), up = Mth.lerp(k * k, 9, 0), fade = Mth.clamp(age / 6, 0, 1) * (age > ticks ? 1 - (age - ticks) / 9 : 1);
					poses.translate(0, up + 0.1, 0);
					float r = reach * 0.86F;
					Draw.disc(poses, out, MagusRenderTypes.glow("seal_mark"), r, 0, Draw.alpha(BLOOD, fade));
					Draw.tube(poses, out, MagusRenderTypes.haze("solid"), r, r, 0.7F, 0, 1, Draw.alpha(0x7A1420, fade), Draw.alpha(0x50101A, fade));
					poses.translate(0, 0.7, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("solid"), r, 0, Draw.alpha(0x3A3440, fade));
					Draw.tube(poses, out, MagusRenderTypes.haze("solid"), r * 0.9F, r * 0.34F, 1.1F, 0, 1, Draw.alpha(0x3A3440, fade), Draw.alpha(0x4A4450, fade));
					poses.translate(0, 1.1, 0);
					Draw.tube(poses, out, MagusRenderTypes.haze("solid"), r * 0.2F, r * 0.16F, 2.6F, 0, 1, Draw.alpha(0x4A2E28, fade), Draw.alpha(0x684238, fade));
					poses.translate(0, 2.6, 0);
					Draw.tube(poses, out, MagusRenderTypes.haze("solid"), r * 0.34F, r * 0.3F, 0.8F, 0, 1, Draw.alpha(0xB8883C, fade), Draw.alpha(0xE8C070, fade));
				});
			}
			case CollectorEntity.FX_STAMPED -> {
				ScreenFx.shake(pos, 3.4F, 12);
				shockwave(pos, 12, (float) more.x * 1.2F, 0.6F, BLOOD);
				dust(pos, 26, more.x);
				stamped(pos, (float) more.x * 0.86F, 90);
			}
			case CollectorEntity.FX_SLICES -> add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> {
				poses.translate(0, 0.07, 0);
				float fade = Mth.clamp(age / 4, 0, 1), blink = t > 0.7F ? 0.3F * Mth.sin(age * 2.2F) : 0;
				slices(poses, out, (int) more.x, (float) more.z, MagusRenderTypes.glow("solid"), Draw.alpha(BLOOD, (0.14F + 0.3F * t + blink * 0.4F) * fade), Draw.alpha(BLOOD, (0.3F + 0.4F * t + blink) * fade));
			});
			case CollectorEntity.FX_ERUPT -> {
				ScreenFx.shake(pos, 4, 14);
				float reach = (float) more.z;
				add(pos, 16, (poses, out, t, age, camera, facing) -> {
					float fade = 1 - t;
					poses.translate(0, 0.1, 0);
					slices(poses, out, (int) more.x, reach, MagusRenderTypes.glow("solid"), Draw.alpha(0xFFA070, 0.7F * fade), Draw.alpha(BLOOD, 0.9F * fade));
					double each = Math.PI * 2 / CollectorEntity.SLICES;
					Draw.geometry(poses, out, MagusRenderTypes.glow("curtain"), (pose, vc) -> {
						for (int i = (int) more.x; i < CollectorEntity.SLICES; i += 2) {
							for (int ring = 1; ring <= 3; ring++) {
								float r = reach * ring / 3.2F, tall = 5 * Draw.easeOut(Math.min(1, age / 4)) * fade;
								for (int k = 0; k < 5; k++) {
									double a = -Math.PI + each * (i + k / 5.0), b = -Math.PI + each * (i + (k + 1) / 5.0);
									int low = Draw.alpha(0xFF7050, 0.8F * fade), high = Draw.alpha(0x80101C, 0);
									Draw.vertex(pose, vc, (float) Math.cos(a) * r, 0, (float) Math.sin(a) * r, k / 5F, 1, low);
									Draw.vertex(pose, vc, (float) Math.cos(b) * r, 0, (float) Math.sin(b) * r, (k + 1) / 5F, 1, low);
									Draw.vertex(pose, vc, (float) Math.cos(b) * r, tall, (float) Math.sin(b) * r, (k + 1) / 5F, 0, high);
									Draw.vertex(pose, vc, (float) Math.cos(a) * r, tall, (float) Math.sin(a) * r, k / 5F, 0, high);
								}
							}
						}
					});
				});
				for (int i = 0; i < 70; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2, r = Math.sqrt(RANDOM.nextDouble()) * reach;
					Vec3 off = new Vec3(Math.cos(a) * r, 0, Math.sin(a) * r);
					if (CollectorEntity.owed(off, (int) more.x)) {
						MagusParticle.of(MagusParticles.STREAK, pos.add(off)).speed(new Vec3(0, 0.3 + 0.3 * RANDOM.nextFloat(), 0)).tint(0xFFB080, 0x901020).size(0.4F, 0.05F).life(14 + RANDOM.nextInt(10)).drag(0.92F).spawn();
					}
				}
			}
			case CollectorEntity.FX_REAP_LINE -> {
				double far = more.horizontalDistance();
				add(pos, 16, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.08, 0);
					poses.rotate(new Quaternionf().rotationY((float) Math.atan2(more.x, more.z)));
					float end = (float) far * Draw.easeOut(Math.min(1, age / 6)), w = (float) CollectorEntity.SCYTHE, fade = Mth.clamp(age / 3, 0, 1);
					Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
						int near = Draw.alpha(BLOOD, 0.45F * fade), off = Draw.alpha(BLOOD, 0.06F);
						Draw.vertex(pose, vc, -w, 0, 0, 0, 0, near);
						Draw.vertex(pose, vc, w, 0, 0, 1, 0, near);
						Draw.vertex(pose, vc, w, 0, end, 1, 1, off);
						Draw.vertex(pose, vc, -w, 0, end, 0, 1, off);
					});
				});
			}
			case CollectorEntity.FX_REAP -> {
				ScreenFx.shake(pos, 1.4F, 8);
				double yaw = Math.atan2(more.x, more.z);
				for (int n = 0; n < 4; n++) {
					int step = n;
					later(n * 3, () -> add(pos.add(more.scale(step / 4.0)).add(0, 1.5, 0), 12, (poses, out, t, age, camera, facing) -> {
						poses.rotate(new Quaternionf().rotationY((float) yaw));
						poses.rotateDegrees(Axis.ZP, step % 2 == 0 ? 16 : -16);
						Draw.geometry(poses, out, MagusRenderTypes.glow("streak"), (pose, vc) -> {
							int cuts = 12;
							float swing = Draw.easeOut(Math.min(1, age / 5)), fade = 1 - t;
							for (int i = 0; i < cuts; i++) {
								float a = (float) Math.PI * (i / (float) cuts) * swing, b = (float) Math.PI * ((i + 1) / (float) cuts) * swing;
								float in = 1.7F, out_ = 3.6F;
								int c = Draw.alpha(i > cuts - 4 ? 0xFFD0B0 : BLOOD, fade * i / cuts), d = Draw.alpha(i > cuts - 4 ? 0xFFD0B0 : BLOOD, fade * (i + 1) / cuts);
								Draw.vertex(pose, vc, Mth.cos(a) * in, 0, Mth.sin(a) * in, 0, 1, c);
								Draw.vertex(pose, vc, Mth.cos(a) * out_, 0, Mth.sin(a) * out_, 0, 0, c);
								Draw.vertex(pose, vc, Mth.cos(b) * out_, 0, Mth.sin(b) * out_, 1, 0, d);
								Draw.vertex(pose, vc, Mth.cos(b) * in, 0, Mth.sin(b) * in, 1, 1, d);
							}
						});
					}));
				}
			}
			case CollectorEntity.FX_REACH -> {
				int ticks = (int) more.y;
				Entity prey = Minecraft.getInstance().level.getEntity((int) more.x);
				if (prey == null) {
					return;
				}
				add(pos, ticks, (poses, out, t, age, camera, facing) -> {
					Vec3 to = prey.getBoundingBox().getCenter().subtract(pos);
					// Lines of handwriting, going over to have a look at you.
					for (int i = 0; i < 4; i++) {
						List<Vec3> line = new ArrayList<>();
						for (int k = 0; k <= 12; k++) {
							double u = k / 12.0 * Math.min(1, t * 1.5), bow = Math.sin(u * Math.PI) * (0.5 + 0.2 * i);
							line.add(to.scale(u).add(Math.sin(age * 0.2 + i * 1.6 + k * 0.5) * bow, Math.cos(age * 0.17 + i * 1.6 + k * 0.5) * bow, Math.sin(i + k) * 0.1));
						}
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.07F, 0.05F, Draw.alpha(BLOOD, 0.9F), Draw.alpha(0xFF9060, 0.9F));
					}
					Draw.sprite(poses, out, MagusRenderTypes.glow("seal_mark"), facing, to, 2.2F - 1.3F * t, 0, Draw.alpha(BLOOD, t));
				});
			}
			case CollectorEntity.FX_TAKEN -> {
				flare(pos, 10, 1.6F, BLOOD);
				for (int i = 0; i < 24; i++) {
					MagusParticle.of(MagusParticles.WISP, pos.add(scatter(0.4))).speed(scatter(0.08)).pulledTo(pos.add(more), 0.02F).tint(0xC8A0FF, BLOOD).size(0.3F, 0.06F).life(26).spawn();
				}
			}
			case CollectorEntity.FX_RING -> add(pos, CollectorEntity.RING_TICKS, (poses, out, t, age, camera, facing) -> {
				float r = (float) (more.x - age * CollectorEntity.RING_SPEED);
				if (r < 2.5F) {
					return;
				}
				poses.translate(0, 0.03, 0);
				float fade = Mth.clamp(age / 6, 0, 1) * Mth.clamp((r - 2.5F) / 2, 0, 1);
				Draw.tube(poses, out, MagusRenderTypes.glow("solid"), r, r, 0.95F, 0, 1, Draw.alpha(BLOOD, 0.75F * fade), Draw.alpha(0xFFB080, 0.15F * fade));
				Draw.tube(poses, out, MagusRenderTypes.haze("solid"), r + 0.25F, r + 0.25F, 0.5F, 0, 1, Draw.alpha(INK, 0.9F * fade), Draw.alpha(INK, 0));
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r * 1.04F, 0, Draw.alpha(0xFFC090, 0.9F * fade));
			});
			case CollectorEntity.FX_CONTRACT -> {
				ScreenFx.flash(pos, 0xFF5040, 0.35F, 30);
				shockwave(pos, 26, (float) Roads.RING, 1.2F, BLOOD);
				scraps(pos.add(0, 2.5, 0), 90, 1, 0.35, 0.3);
			}
			case CollectorEntity.FX_READ -> {
				int colour = new int[]{0xFFA040, 0xC080E8, 0xA8B0A0, 0x80B8FF, 0xF0D890, 0xE8E0D0}[Math.floorMod((int) more.x, 6)];
				ScreenFx.shake(pos, 2, 10);
				flare(pos, 18, 4, colour);
				shockwave(pos.add(0, -2.5, 0), 22, 14, 0.8F, colour);
				scraps(pos, 60, 0.8, 0.3, 0.25);
				sparks(pos, 50, 0.6, 0.3, 0xFFFFFF, colour, 20);
			}
			case CollectorEntity.FX_TORN -> {
				ScreenFx.flash(pos, 0xFFF0D0, 0.7F, 14);
				scraps(pos, 120, 1.2, 0.4, 0.35);
				ink(pos, 30, 1, 0.16);
			}
			case CollectorEntity.FX_BLOCK -> {
				add(pos, 9, (poses, out, t, age, camera, facing) -> Draw.sprite(poses, out, MagusRenderTypes.glow("seal_mark"), facing, camera.normalize().scale(2.2), 1.5F + 0.4F * t, 0, Draw.alpha(BLOOD, 0.9F * (1 - t))));
				scraps(pos, 5, 1.2, 0.1, 0.05);
			}
			case CollectorEntity.FX_RETURN -> {
				ScreenFx.flash(pos, 0xFFF4D8, 0.8F, 40);
				flare(pos, 50, 8, LAMP);
				shockwave(pos.add(0, -2.5, 0), 40, 30, 1.2F, LAMP);
				scraps(pos, 200, 1, 0.5, 0.5);
				// Everybody's, going home.
				for (int i = 0; i < 70; i++) {
					int colour = new int[]{0xFFA040, 0xC080E8, 0x9CE0C0, 0x80B8FF, 0xF0D890, 0xFF9CB0}[i % 6];
					MagusParticle.of(MagusParticles.STREAK, pos.add(scatter(0.8))).speed(scatter(0.2).add(0, 0.25 + 0.5 * RANDOM.nextFloat(), 0)).tint(0xFFFFFF, colour).size(0.5F, 0.08F).life(50 + RANDOM.nextInt(40)).drag(0.97F).spawn();
				}
			}
			default -> {
			}
		}
	}

	private static void slices(PoseStack poses, SubmitNodeCollector out, int round, float reach, net.minecraft.client.renderer.rendertype.RenderType type, int middle, int rim) {
		double each = Math.PI * 2 / CollectorEntity.SLICES;
		Draw.geometry(poses, out, type, (pose, vc) -> {
			for (int i = round; i < CollectorEntity.SLICES; i += 2) {
				for (int k = 0; k < 6; k++) {
					double a = -Math.PI + each * (i + k / 6.0), b = -Math.PI + each * (i + (k + 1) / 6.0);
					Draw.vertex(pose, vc, 0, 0, 0, 0, 0, middle);
					Draw.vertex(pose, vc, (float) Math.cos(a) * reach, 0, (float) Math.sin(a) * reach, 0, 1, rim);
					Draw.vertex(pose, vc, (float) Math.cos(b) * reach, 0, (float) Math.sin(b) * reach, 1, 1, rim);
					Draw.vertex(pose, vc, 0, 0, 0, 1, 0, middle);
				}
			}
		});
	}

	// ------------------------------------------------------------------ being there

	static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && Crossing.here(level);
	}

	static void tick() {
		if (!here()) {
			return;
		}
		ClientLevel level = Minecraft.getInstance().level;
		Roads.plan(Crossing.plan(Minecraft.getInstance().player));
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (Entity entity : level.entitiesForRendering()) {
			if (entity instanceof CollectorEntity him && him.distanceToSqr(eye) < 70 * 70) {
				if (him.act() == Act.READ && him.tickCount % 2 == 0) {
					scraps(him.position().add(0, 3, 0), 2, 0.7, 0.12, 0.08);
				} else if (him.tickCount % 3 == 0) {
					ink(him.position().add(0, 0.3, 0), 1, 0.7, 0.02);
				}
			}
		}
		// Moths, round whatever lamps there are. And paper, blowing about.
		for (int i = 0; i < 24; i++) {
			BlockPos at = BlockPos.containing(eye.add(RANDOM.triangle(0, 26), RANDOM.triangle(0, 11), RANDOM.triangle(0, 26)));
			var there = level.getBlockState(at);
			if (there.is(Blocks.LANTERN) || there.is(Blocks.SOUL_LANTERN) || there.is(Blocks.CANDLE)) {
				double a = RANDOM.nextDouble() * 6.28;
				MagusParticle.of(MagusParticles.WISP, Vec3.atCenterOf(at).add(Math.cos(a) * 0.5, RANDOM.triangle(0, 0.3), Math.sin(a) * 0.5)).speed(new Vec3(-Math.sin(a) * 0.05, 0.005, Math.cos(a) * 0.05)).pulledTo(Vec3.atCenterOf(at), 0.006F).tint(there.is(Blocks.SOUL_LANTERN) ? TEAL : LAMP, AMBER).size(0.07F, 0.03F).life(40).spawn();
			}
		}
		if (RANDOM.nextInt(6) == 0) {
			Vec3 at = eye.add(RANDOM.triangle(0, 24), RANDOM.triangle(2, 8), RANDOM.triangle(0, 24));
			if (level.getBlockState(BlockPos.containing(at)).isAir()) {
				MagusParticle.of(MagusParticles.SHARD, at).solid().speed(new Vec3(0.05 + RANDOM.triangle(0, 0.03), -0.015, RANDOM.triangle(0, 0.03))).tint(PAPER, 0xA89878).size(0.13F, 0.1F).life(130).drag(1).spin(0.08F).spawn();
			}
		}
		if (level.getGameTime() % 4 == 0) {
			Vec3 at = eye.add(RANDOM.triangle(0, 34), 0, RANDOM.triangle(0, 34));
			MagusParticle.of(MagusParticles.SMOKE, new Vec3(at.x, Roads.FLOOR - 24 + RANDOM.triangle(0, 8), at.z)).solid().speed(new Vec3(0.02, 0, 0.01)).tint(0x6A7890, 0x3A4460).size(4, 7).alpha(0.16F).life(140).drag(1).spin(0.002F).spawn();
		}
	}

	static void draw(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float partial) {
		if (!here()) {
			return;
		}
		float t = Minecraft.getInstance().level.getGameTime() % 240000 + partial;
		Draw.begin(camera.add(0, 100, 0), camera);
		Draw.backdrop();
		int rim = 0x2E4A62, high = 0x0A1026, low = 0x141A30;
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR, FAR * 0.8F, -70, 0, 1, Draw.alpha(rim, 1), Draw.alpha(low, 1));
		poses.pushPose();
		poses.translate(0, -70, 0);
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR * 0.8F, 0.5F, -80, 0, 1, Draw.alpha(low, 1), Draw.alpha(0x10142A, 1));
		poses.popPose();
		Draw.dome(poses, out, MagusRenderTypes.sky("solid", false), FAR, 0, 1, Draw.alpha(rim, 1), Draw.alpha(high, 1));
		glow(poses, out);
		stars(poses, out, t);
		moons(poses, out, t);
		for (int i = 0; i < 3; i++) {
			poses.pushPose();
			poses.translate(0, -30 + 24 * i, 0);
			Draw.tube(poses, out, MagusRenderTypes.sky("dusk_mist", false), FAR - 14 - 8 * i, (FAR - 14) * 0.92F, 50 + 12 * i, t * (i % 2 == 0 ? 0.0002F : -0.00014F) + i, 3, Draw.alpha(i == 0 ? 0x5A6C88 : i == 1 ? 0x3C5470 : 0x283A5C, 0.6F), Draw.alpha(0x22304E, 0.35F));
			poses.popPose();
		}
		roads(poses, out, t);
		lanterns(poses, out, camera, t, facing);
	}

	/** Lines of them, from the post in the middle of the market to the poles round the outside. */
	private static void lanterns(PoseStack poses, SubmitNodeCollector out, Vec3 camera, float t, Quaternionf facing) {
		Vec3 post = Vec3.atBottomCenterOf(Roads.market()).add(0, 20, 0);
		if (camera.distanceTo(post) > 130 || !Minecraft.getInstance().level.isLoaded(Roads.market())) {
			return;
		}
		int[] colours = {0xFFC060, 0x80E0E0, 0xFF8868, 0xC8E080, 0xE8A0D0};
		for (int line = 0; line < 8; line++) {
			double a = Math.PI / 4 * line + Math.PI / 8;
			Vec3 from = post.add(Math.cos(a) * 1.3, 0, Math.sin(a) * 1.3), to = post.add(Math.cos(a) * 36, -8.4, Math.sin(a) * 36);
			List<Vec3> rope = new ArrayList<>();
			for (int i = 0; i <= 24; i++) {
				double k = i / 24.0, sway = 0.12 * Math.sin(t * 0.03 + line) * Math.sin(k * Math.PI);
				rope.add(from.lerp(to, k).add(-Math.sin(a) * sway, -4.2 * 4 * k * (1 - k) * 0.8, Math.cos(a) * sway).subtract(camera));
			}
			Draw.begin(from.lerp(to, 0.5), camera);
			Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), rope, Vec3.ZERO, 0.035F, 0.035F, 0xFF2A2028, 0xFF2A2028);
			for (int i = 2; i < 24; i += 2) {
				Vec3 at = rope.get(i).add(0, -0.34, 0);
				int colour = colours[(line * 2 + i / 2) % colours.length];
				poses.pushPose();
				poses.translate(at.x, at.y, at.z);
				Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 0.13F, 0.2F, 0.16F, 0, 1, Draw.alpha(Draw.mix(colour, 0x502010, 0.25F), 1), Draw.alpha(colour, 1));
				poses.translate(0, 0.16, 0);
				Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 0.2F, 0.11F, 0.16F, 0, 1, Draw.alpha(colour, 1), Draw.alpha(Draw.mix(colour, 0x502010, 0.35F), 1));
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.75F + 0.05F * Mth.sin(t * 0.1F + i + line), 0, Draw.alpha(colour, 0.55F));
				poses.popPose();
			}
		}
	}

	/** A town somewhere over the edge, in every direction. */
	private static void glow(PoseStack poses, SubmitNodeCollector out) {
		Draw.geometry(poses, out, MagusRenderTypes.sky("solid", true), (pose, vc) -> {
			int n = 48;
			float r = FAR - 6;
			for (int i = 0; i < n; i++) {
				float[] a = {Mth.TWO_PI * i / n, Mth.TWO_PI * (i + 1) / n}, k = new float[2];
				for (int j = 0; j < 2; j++) {
					k[j] = 0.3F + 0.25F * Mth.sin(a[j] * 3 + 1) + 0.2F * Mth.sin(a[j] * 5 + 2);
				}
				for (int half = -1; half <= 1; half += 2) {
					Draw.vertex(pose, vc, Mth.cos(a[0]) * r, 0, Mth.sin(a[0]) * r, 0, 1, Draw.alpha(0xE08840, k[0] * 0.7F));
					Draw.vertex(pose, vc, Mth.cos(a[1]) * r, 0, Mth.sin(a[1]) * r, 1, 1, Draw.alpha(0xE08840, k[1] * 0.7F));
					Draw.vertex(pose, vc, Mth.cos(a[1]) * r * 0.94F, 52 * half, Mth.sin(a[1]) * r * 0.94F, 1, 0, Draw.alpha(0x604060, 0));
					Draw.vertex(pose, vc, Mth.cos(a[0]) * r * 0.94F, 52 * half, Mth.sin(a[0]) * r * 0.94F, 0, 0, Draw.alpha(0x604060, 0));
				}
			}
		});
	}

	private static void point(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, Vec3 at, double size, int colour) {
		Vec3 side = at.cross(new Vec3(0, 1, 0)).normalize(), over = side.cross(at).normalize();
		for (int c = 0; c < 4; c++) {
			int x = c == 0 || c == 3 ? -1 : 1, y = c < 2 ? -1 : 1;
			Vec3 v = at.add(side.scale(x * size)).add(over.scale(y * size));
			Draw.vertex(pose, vc, (float) v.x, (float) v.y, (float) v.z, x < 0 ? 0 : 1, y < 0 ? 1 : 0, colour);
		}
	}

	private static void stars(PoseStack poses, SubmitNodeCollector out, float t) {
		Draw.geometry(poses, out, MagusRenderTypes.sky("glow", true), (pose, vc) -> {
			java.util.Random r = new java.util.Random(311);
			for (int i = 0; i < 360; i++) {
				double up = 0.1 + 0.9 * Math.sqrt(r.nextDouble()), a = r.nextDouble() * Math.PI * 2, flat = Math.sqrt(Math.max(0, 1 - up * up));
				float shine = 0.55F + 0.45F * Mth.sin(t * (0.02F + 0.05F * r.nextFloat()) + i);
				point(pose, vc, new Vec3(Math.cos(a) * flat, up, Math.sin(a) * flat).scale(FAR - 8), 0.5 + 1.2 * Math.pow(r.nextDouble(), 4), Draw.alpha(i % 6 == 0 ? 0xFFE0B0 : i % 5 == 0 ? 0xA8E0FF : 0xFFFFFF, shine));
			}
		});
	}

	/** Every crossroads brought its own. */
	private static void moons(PoseStack poses, SubmitNodeCollector out, float t) {
		float[][] all = {{-35, -38, 22, 0}, {64, -24, 11, 20}, {148, -50, 15, -14}, {-112, -19, 8, 40}, {12, -64, 7, -30}};
		int[] tints = {0xFFF4E0, 0xFFC8A0, 0xC0E8FF, 0xFFA8A0, 0xD8FFD8};
		for (int i = 0; i < all.length; i++) {
			float[] m = all[i];
			poses.pushPose();
			poses.rotate(new Quaternionf().rotationY(m[0] * Mth.DEG_TO_RAD).rotateX(m[1] * Mth.DEG_TO_RAD));
			poses.translate(0, 0, FAR - 10 - i);
			Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), m[2] * 3, m[2] * 3, 0, Draw.alpha(tints[i], 0.3F));
			poses.translate(0, 0, -0.5F);
			Draw.panel(poses, out, MagusRenderTypes.sky("dusk_moon", false), m[2], m[2], m[3], 0xFF000000 | tints[i]);
			poses.popPose();
		}
	}

	/** All the other ones, a long way off, lit up from end to end. Some of them go up. */
	private static void roads(PoseStack poses, SubmitNodeCollector out, float t) {
		Draw.geometry(poses, out, MagusRenderTypes.sky("glow", true), (pose, vc) -> {
			java.util.Random r = new java.util.Random(77);
			for (int road = 0; road < 26; road++) {
				double a = r.nextDouble() * Math.PI * 2, turn = (r.nextDouble() - 0.5) * 1.1, y = -0.42 + 0.5 * r.nextDouble(), rise = (r.nextDouble() - 0.4) * 0.35, sag = 0.008 + 0.025 * r.nextDouble();
				boolean cold = r.nextInt(4) == 0;
				int lamps = 16 + r.nextInt(14);
				for (int i = 0; i < lamps; i++) {
					double k = i / (double) (lamps - 1), at = a + turn * k, up = y + rise * k - sag * Math.sin(k * Math.PI);
					double flat = Math.sqrt(Math.max(0, 1 - up * up));
					float on = 0.75F + 0.25F * Mth.sin(t * 0.05F + i * 2.3F + road);
					// Something goes along each of them, every so often, with a light on it.
					boolean going = Math.abs(k - (t * 0.0016 + road * 0.37) % 1) < 0.5 / lamps;
					point(pose, vc, new Vec3(Math.cos(at) * flat, up, Math.sin(at) * flat).scale(FAR - 20), going ? 1.9 : 0.75, Draw.alpha(going ? 0xFFF8E0 : cold ? TEAL : LAMP, going ? 1 : 0.8F * on));
				}
			}
		});
	}
}
