package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.GloamBeast;
import flopfleee.projectmagus.entity.Hushed;
import flopfleee.projectmagus.entity.KindVayleEntity;
import flopfleee.projectmagus.entity.KindVayleEntity.Act;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.gloam.GloamBlocks;
import flopfleee.projectmagus.gloam.GloamLand;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Fireflies, moonlight, mist, and everything that the Kind Vayle does to be friendly. */
public final class GloamFx {
	private static final int MOON = 0xDCE8FF, BLUE = 0x8CA8FF, DEEP = 0x5A4AB8, ROSE = 0xFF9CD0, PALE = 0xFFE4F4, GOLD = 0xFFE0A0, RED = 0xFF6880;
	private static final float FAR = 200;

	private GloamFx() {
	}

	private static void motes(Vec3 at, int count, double spread, double speed, int from, int to, int life) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 4 == 0 ? MagusParticles.STREAK : MagusParticles.WISP, at.add(scatter(spread))).speed(scatter(speed)).tint(from, to).size(0.16F + RANDOM.nextFloat() * 0.14F, 0.02F).life(life + RANDOM.nextInt(life)).drag(0.93F).spawn();
		}
	}

	/** Petals. They come down slowly, and not always the way that the wind is going. */
	private static void petals(Vec3 at, int count, double spread, double speed, double rise) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, at.add(scatter(spread))).solid().speed(scatter(speed).add(0, rise * RANDOM.nextFloat(), 0)).tint(RANDOM.nextBoolean() ? ROSE : PALE, 0xB88ADC).size(0.11F + RANDOM.nextFloat() * 0.06F, 0.08F).life(28 + RANDOM.nextInt(30)).gravity(0.12F).drag(0.93F).spin(0.15F).spawn();
		}
	}

	private static void dark(Vec3 at, int count, double spread) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SMOKE, at.add(scatter(spread))).solid().speed(scatter(0.05)).tint(0x3A3058, 0x120E20).size(0.4F, 1.2F).alpha(0.7F).life(14 + RANDOM.nextInt(14)).drag(0.92F).spin(0.05F).spawn();
		}
	}

	/** Somewhere that it would be better not to be standing in a moment. */
	private static void warning(Vec3 pos, int ticks, float reach, int colour, int hot) {
		add(pos, ticks, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.07, 0);
			float fade = Mth.clamp(age / 4, 0, 1);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), reach * (0.3F + 0.7F * t), 0, Draw.alpha(0x100A20, 0.65F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach, 0, Draw.alpha(colour, (0.55F + 0.45F * t) * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * (1.7F - 0.7F * t), age * 2, Draw.alpha(hot, 0.8F * t));
		});
	}

	/** A strip along the ground that something is about to come down. */
	private static void lane(Vec3 pos, Vec3 way, int ticks, float wide, int colour) {
		double far = way.horizontalDistance();
		add(pos, ticks, (poses, out, t, age, camera, facing) -> {
			float fade = Mth.clamp(age / 3, 0, 1) * Mth.clamp((1 - t) * 5, 0, 1);
			poses.translate(0, 0.08, 0);
			poses.rotate(new Quaternionf().rotationY((float) Math.atan2(way.x, way.z)));
			Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
				float end = (float) far * Draw.easeOut(Math.min(1, age / 6));
				int near = Draw.alpha(colour, 0.5F * fade), off = Draw.alpha(colour, 0.04F);
				Draw.vertex(pose, vc, -wide, 0, 0, 0, 0, near);
				Draw.vertex(pose, vc, wide, 0, 0, 1, 0, near);
				Draw.vertex(pose, vc, wide * 0.8F, 0, end, 1, 1, off);
				Draw.vertex(pose, vc, -wide * 0.8F, 0, end, 0, 1, off);
			});
			for (int side = -1; side <= 1; side += 2) {
				int edge = side;
				Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
					float end = (float) far * Draw.easeOut(Math.min(1, age / 6));
					int c = Draw.alpha(colour, 0.9F * fade), off = Draw.alpha(colour, 0.2F * fade);
					Draw.vertex(pose, vc, edge * wide - 0.05F, 0, 0, 0, 0, c);
					Draw.vertex(pose, vc, edge * wide + 0.05F, 0, 0, 1, 0, c);
					Draw.vertex(pose, vc, edge * wide * 0.8F + 0.05F, 0, end, 1, 1, off);
					Draw.vertex(pose, vc, edge * wide * 0.8F - 0.05F, 0, end, 0, 1, off);
				});
			}
		});
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case 1, 2 -> { // the shuttle going through
				Vec3 at = pos.add(more.x, 0.5, 0.3);
				int colour = (int) more.z;
				motes(at, what == 1 ? 22 : 6, 0.05, what == 1 ? 0.07 : 0.03, colour, MOON, 10);
				if (what == 1) {
					flare(at, 7, 0.7F, colour);
				}
			}
			case 3 -> { // out of the basin
				int grade = (int) more.x, colour = (int) more.z;
				flare(pos.add(0, 0.3, 0), 14, 0.8F + 0.4F * grade, colour);
				shockwave(pos, 16, 1 + 0.5F * grade, 0.3F, colour);
				motes(pos.add(0, 0.3, 0), 20 + 16 * grade, 0.3, 0.09, colour, MOON, 16);
			}
			case 4 -> { // a lantern, telling the truth
				flare(pos, 12, 2.2F, GOLD);
				shockwave(pos.add(0, -3, 0), 22, (float) KindVayleEntity.GLOW, 0.4F, GOLD);
				motes(pos, 30, 0.3, 0.12, 0xFFF6D8, GOLD, 16);
			}
			case 5 -> open(pos, more);
			case 6 -> dark(pos.add(0, 0.8, 0), 22, 0.6);
			case 7 -> prints(pos, more);
			case 8 -> motes(pos, 14, 0.05, 0.08, MOON, DEEP, 8);
			case 9 -> lane(pos, more, entity instanceof KindVayleEntity ? 20 : 26, entity instanceof KindVayleEntity ? 1.3F : 1.5F, entity instanceof KindVayleEntity ? ROSE : RED);
			case 10 -> add(pos, entity instanceof KindVayleEntity ? 11 : 8, (poses, out, t, age, camera, facing) -> {
				float fade = Mth.clamp(age / 2, 0, 1);
				Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), List.of(Vec3.ZERO, more), camera, 0.035F, 0.02F, Draw.alpha(0xFFB0C0, 0.9F * fade), Draw.alpha(0xFFB0C0, 0.15F));
			});
			case 11 -> {
				boolean net = more.y > 0;
				warning(pos, (int) more.x, (float) (net ? Hushed.NET : Hushed.BEAM), net ? 0xC8B890 : BLUE, MOON);
				if (!net) {
					add(pos, (int) more.x, (poses, out, t, age, camera, facing) -> Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.3F, 0.1F, 12, age * 0.02F, 2, Draw.alpha(MOON, 0.35F * t), Draw.alpha(MOON, 0)));
				}
			}
			case 12 -> {
				if (more.x > 0) {
					for (int i = 0; i < 26; i++) {
						MagusParticle.of(MagusParticles.STREAK, pos.add(RANDOM.triangle(0, 2), 0.3, RANDOM.triangle(0, 2))).solid().speed(scatter(0.03)).tint(0xD8CCA8, 0x8A7C60).size(0.35F, 0.25F).life(30).spin(0.05F).spawn();
					}
					shockwave(pos, 8, 2.2F, 0.2F, 0xC8B890);
				} else {
					add(pos, 12, (poses, out, t, age, camera, facing) -> {
						Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 1.9F, 1.5F, 16, 0, 4, Draw.alpha(MOON, 0.9F * (1 - t)), Draw.alpha(BLUE, 0.2F * (1 - t)));
						Draw.tube(poses, out, MagusRenderTypes.glow("solid"), 0.9F * (1 - t), 0.6F * (1 - t), 16, 0, 1, Draw.alpha(0xFFFFFF, 0.9F * (1 - t)), Draw.alpha(MOON, 0));
					});
					shockwave(pos, 9, 2.4F, 0.3F, MOON);
					motes(pos.add(0, 0.3, 0), 18, 0.8, 0.09, MOON, BLUE, 12);
				}
			}
			case 13 -> {
				shockwave(pos, 18, 1.8F, 0.6F, 0xA8F0D0);
				for (int i = 0; i < 16; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.8)).add(0, 0.8, 0)).solid().speed(new Vec3(0, 0.02, 0)).tint(0xC8E8E0, 0x6A80A0).size(0.5F, 1.3F).alpha(0.5F).life(40).spawn();
				}
			}
			case 14 -> warning(pos, GloamBeast.DUSTING, (float) GloamBeast.DUST, 0xA8D0FF, GOLD);
			case 15 -> {
				for (int i = 0; i < 90; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2, r = Math.sqrt(RANDOM.nextDouble()) * GloamBeast.DUST;
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, pos.add(Math.cos(a) * r, 0.4, Math.sin(a) * r)).speed(new Vec3(0, -0.04 - RANDOM.nextFloat() * 0.05, 0)).tint(0xFFF6DC, 0x8CB4FF).size(0.2F, 0.05F).life(30 + RANDOM.nextInt(20)).spawn();
				}
			}
			case 17 -> {
				ScreenFx.shake(pos, 1.6F, 12);
				blastRing(pos, new Vec3(0, 0, 1), 9, 1.6F, 0xE8D8FF);
				dark(pos, 12, 0.5);
			}
			case 30 -> {
				ScreenFx.flash(pos, ROSE, 1, 4);
				shockwave(pos, 24, 4, 0.8F, ROSE);
				petals(pos.add(0, 1, 0), 70, 0.6, 0.16, 0.2);
				flare(pos.add(0, 1, 0), 20, 3, PALE);
			}
			case 31 -> {
				dark(pos.add(0, 1, 0), 14, 0.5);
				motes(pos.add(0, 1, 0), 16, 0.5, 0.08, 0xB890FF, DEEP, 10);
			}
			case 40 -> { // pushing off a shadow, which comes up to meet them
				double tall = pos.y - more.y;
				add(more, 14, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.06, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("shade"), 1.1F * (1 - 0.4F * t), 0, Draw.alpha(0x080510, 0.9F * (1 - t)));
					Draw.tube(poses, out, MagusRenderTypes.haze("curtain"), 0.55F * (1 - t), 0.4F * (1 - t), (float) tall + 0.1F, 0, 2, Draw.alpha(0x120C24, 0.9F * (1 - t)), Draw.alpha(0x2A1C50, 0.7F * (1 - t)));
				});
				dark(pos, 14, 0.35);
				motes(pos, 14, 0.3, 0.1, 0xB890FF, DEEP, 9);
				shockwave(pos, 9, 1.3F, 0.15F, 0x8C6CFF);
			}
			case 41 -> { // straight through somebody
				for (int i = 1; i < 9; i++) {
					Vec3 at = pos.add(more.scale(i / 9.0));
					later(i / 2, () -> {
						motes(at.add(0, 1, 0), 6, 0.3, 0.06, MOON, BLUE, 9);
						dark(at.add(0, 0.4, 0), 3, 0.3);
					});
				}
				List<Vec3> line = List.of(new Vec3(0, 1, 0), more.scale(0.5).add(0, 1.1, 0), more.add(0, 1, 0));
				add(pos, 11, (poses, out, t, age, camera, facing) -> {
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.9F * (1 - t), 0.3F * (1 - t), Draw.alpha(MOON, 1 - t), Draw.alpha(BLUE, 1 - t));
				});
			}
			case 42 -> { // as fast as they can go
				shockwave(pos.add(0, -0.9, 0), 8, 1.4F, 0.2F, MOON);
				motes(pos, 8, 0.4, 0.06, MOON, BLUE, 8);
			}
			case 43 -> motes(pos.add(0, 0.4, 0), 3, 0.6, 0.02, 0xE0D4FF, DEEP, 18);
			case 44 -> { // the bottom of a bottle
				int colour = more.x > 0 ? more.x > 50 ? 0xC4B0FF : 0x78A8FF : more.y > 8 ? 0xFFA060 : 0xFF7088;
				for (int i = 0; i < 22; i++) {
					double a = i * 0.7;
					MagusParticle.of(MagusParticles.WISP, pos.add(Math.cos(a) * 0.6, 0.05 * i, Math.sin(a) * 0.6)).speed(new Vec3(0, 0.05, 0)).tint(colour, 0xFFFFFF).size(0.18F, 0.03F).life(12 + i / 2).spawn();
				}
				shockwave(pos, 12, 1.4F, 0.2F, colour);
			}
			case 45 -> { // and nobody there
				for (int i = 0; i < 70; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(RANDOM.triangle(0, 1.2), RANDOM.nextFloat() * 1.8, RANDOM.triangle(0, 1.2))).solid().speed(scatter(0.09)).tint(0x6A6284, 0x2A2438).size(0.7F, 2.2F).alpha(0.9F).life(30 + RANDOM.nextInt(30)).drag(0.9F).spin(0.04F).spawn();
				}
				flare(pos.add(0, 1, 0), 6, 1.6F, 0xE0D4FF);
			}
			case 46 -> { // something very bright, going up
				for (int i = 0; i < 24; i++) {
					double up = i * 1.5;
					later(i, () -> {
						flare(pos.add(0, up, 0), 6, 1.2F, 0xE8E4FF);
						motes(pos.add(0, up, 0), 4, 0.15, 0.03, 0xFFF6DC, BLUE, 14);
					});
				}
				later(25, () -> {
					Vec3 top = pos.add(0, 37, 0);
					flare(top, 60, 7, 0xE8E4FF);
					shockwave(top, 30, 14, 1, 0xB8A0FF);
					motes(top, 90, 0.5, 0.5, 0xFFF6DC, BLUE, 40);
				});
			}
			case 47 -> lane(pos, more, flopfleee.projectmagus.entity.WhaleEntity.TELL + 16, 4, 0xA080FF);
			case 48 -> {
				ScreenFx.shake(pos, 3, 12);
				blastRing(pos, more, 10, 3, 0xB8A0FF);
				motes(pos, 24, 0.4, 0.2, 0xE0D4FF, DEEP, 12);
				dark(pos, 14, 0.8);
			}
			case 49 -> { // a star, on its way
				int fall = flopfleee.projectmagus.entity.WhaleEntity.FALLS;
				warning(pos, fall, (float) flopfleee.projectmagus.entity.WhaleEntity.STAR, 0xA890FF, 0xFFF0D0);
				add(pos, fall, (poses, out, t, age, camera, facing) -> {
					float k = Mth.clamp((age - 8) / (fall - 8), 0, 1);
					Vec3 at = more.scale(1 - k * k).add(0, 0.5, 0), behind = more.scale(1 - Math.max(0, k - 0.16) * Math.max(0, k - 0.16)).add(0, 0.5, 0);
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(at, at.lerp(behind, 0.5), behind), camera, 0.6F, 0.05F, Draw.alpha(0xFFFFFF, 0.9F), Draw.alpha(DEEP, 0));
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 1.1F + 0.3F * Mth.sin(age), age * 9, Draw.alpha(0xFFF6DC, 1));
					Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, at, 1.8F, 0, Draw.alpha(0x9070FF, 0.6F));
				});
			}
			case 50 -> {
				ScreenFx.shake(pos, 1.6F, 12);
				flare(pos.add(0, 0.5, 0), 9, 2.6F, 0xE8E0FF);
				shockwave(pos, 12, (float) flopfleee.projectmagus.entity.WhaleEntity.STAR, 0.6F, 0xB8A0FF);
				motes(pos.add(0, 0.4, 0), 26, 0.4, 0.2, 0xFFF6DC, DEEP, 12);
			}
			case 51 -> { // nothing left but what was in it
				flare(pos.add(0, 2, 0), 40, 9, 0xC8B0FF);
				shockwave(pos.add(0, 2, 0), 40, 26, 1, 0xB8A0FF);
				for (int i = 0; i < 160; i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.STREAK : MagusParticles.WISP, pos.add(scatter(5))).speed(scatter(0.4)).tint(i % 2 == 0 ? 0xFFF6DC : 0xB8A0FF, DEEP).size(0.5F, 0.05F).life(50 + RANDOM.nextInt(50)).drag(0.95F).spawn();
				}
			}
			case 52 -> { // coming down hard, in foot wraps that were never quite put out
				float hard = (float) more.x, reach = 2.6F + 1.4F * hard;
				ScreenFx.shake(pos, 0.7F + hard, 12);
				// A crown of flame that runs outwards, licking up as it goes, and is gone.
				add(pos, 15, (poses, out, t, age, camera, facing) -> {
					float r = reach * Draw.easeOut(t), fade = 1 - t * t;
					poses.translate(0, 0.04, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("glow"), reach * 1.1F, 0, Draw.alpha(0xFF6418, 0.5F * fade));
					Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
						int tongues = 22;
						for (int i = 0; i < tongues; i++) {
							double a = i * Math.PI * 2 / tongues, w = Math.PI / tongues * 1.25;
							float tall = (0.55F + 0.45F * Mth.sin(i * 2.4F + age * 0.9F)) * (0.8F + hard) * Mth.sin(Mth.PI * Math.min(1, 0.2F + t * 0.9F));
							float lean = r + 0.22F * tall;
							for (int k = 0; k < 2; k++) {
								float thin = k == 0 ? 1 : 0.5F, high = tall * (k == 0 ? 1 : 0.6F);
								int low = Draw.alpha(k == 0 ? 0xFF6A1C : 0xFFE9A0, 0.95F * fade), top = Draw.alpha(k == 0 ? 0xE02808 : 0xFF9030, 0);
								Draw.vertex(pose, vc, (float) Math.cos(a - w * thin) * r, 0, (float) Math.sin(a - w * thin) * r, 0, 0, low);
								Draw.vertex(pose, vc, (float) Math.cos(a + w * thin) * r, 0, (float) Math.sin(a + w * thin) * r, 1, 0, low);
								Draw.vertex(pose, vc, (float) Math.cos(a + w * 0.1) * lean, high, (float) Math.sin(a + w * 0.1) * lean, 1, 1, top);
								Draw.vertex(pose, vc, (float) Math.cos(a - w * 0.1) * lean, high, (float) Math.sin(a - w * 0.1) * lean, 0, 1, top);
							}
						}
					});
				});
				for (int i = 0; i < 26 + 20 * hard; i++) {
					double a = RANDOM.nextDouble() * Math.PI * 2;
					Vec3 away = new Vec3(Math.cos(a), 0, Math.sin(a));
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, pos.add(away.scale(0.4)).add(0, 0.1, 0)).speed(away.scale(0.1 + 0.14 * RANDOM.nextFloat()).add(0, 0.05 + 0.1 * RANDOM.nextFloat(), 0)).tint(0xFFE0A0, 0xE03808).size(i % 3 == 0 ? 0.14F : 0.36F, 0.03F).life(10 + RANDOM.nextInt(12)).drag(0.9F).spawn();
				}
				dark(pos.add(0, 0.2, 0), 5, 0.8);
			}
			default -> hers(what, pos, more, entity);
		}
	}

	// ------------------------------------------------------------------ hers

	private static void hers(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case KindVayleEntity.FX_RISE -> {
				for (int i = 0; i < 60; i += 2) {
					int when = i;
					later(i, () -> {
						double a = when * 0.35;
						petals(pos.add(Math.cos(a) * 2.4, 0.3 + when * 0.05, Math.sin(a) * 2.4), 3, 0.2, 0.05, 0.05);
					});
				}
				later(36, () -> {
					shockwave(pos, 30, (float) GloamLand.RING, 0.8F, ROSE);
					ScreenFx.flash(pos, ROSE, 0.35F, 40);
				});
			}
			case KindVayleEntity.FX_GLIDE -> petals(pos.add(0, 0.8, 0), 4, 0.5, 0.03, 0.03);
			case KindVayleEntity.FX_WAVE -> wave(pos, more.x);
			case KindVayleEntity.FX_BUD -> {
				warning(pos, (int) more.x, (float) KindVayleEntity.BLOOM, ROSE, PALE);
				add(pos, (int) more.x, (poses, out, t, age, camera, facing) -> {
					// A bud, getting fatter.
					float size = 0.2F + 0.55F * t;
					Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 0.05F, 0.05F, size, 0, 1, 0xFF4A6A5C, 0xFF6A9A80);
					Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, new Vec3(0, size + 0.15 * t, 0), 0.12F + 0.3F * t + (t > 0.8F ? 0.06F * Mth.sin(age * 2) : 0), 0, Draw.alpha(Draw.mix(0xB06ACC, 0xFF9CD0, t), 1));
				});
			}
			case KindVayleEntity.FX_BLOOM -> {
				petals(pos.add(0, 0.7, 0), 34, 0.3, 0.2, 0.16);
				shockwave(pos, 11, (float) KindVayleEntity.BLOOM, 0.5F, ROSE);
				flare(pos.add(0, 0.8, 0), 9, 1.8F, PALE);
				for (int i = 0; i < 12; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(1)).add(0, 0.5, 0)).solid().speed(scatter(0.04)).tint(0xFFC8EA, 0xB88ADC).size(0.6F, 1.8F).alpha(0.4F).life(34).drag(0.94F).spawn();
				}
			}
			case KindVayleEntity.FX_VANISH -> {
				for (int i = 0; i < 46; i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.WISP : MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 0.6), RANDOM.triangle(0, 1.5), RANDOM.triangle(0, 0.6))).speed(scatter(0.13).add(0, 0.05, 0)).tint(more.x > 0 ? 0xC8B8FF : ROSE, DEEP).size(0.2F, 0.04F).life(18 + RANDOM.nextInt(18)).drag(0.92F).spin(0.2F).spawn();
				}
				dark(pos, 10, 0.8);
			}
			case KindVayleEntity.FX_POP -> {
				petals(pos, 30, 0.6, 0.17, 0.1);
				flare(pos, 8, 2, PALE);
				shockwave(pos.add(0, -1.3, 0), 10, 2, 0.4F, ROSE);
			}
			case KindVayleEntity.FX_THORN -> thorn(pos);
			case KindVayleEntity.FX_MASK -> {
				boolean last = more.x > 2;
				ScreenFx.shake(pos, 3, 50);
				ScreenFx.flash(pos, last ? 0x9AA8FF : ROSE, 0.9F, 50);
				shockwave(pos.add(0, -1.9, 0), 26, 16, 1.2F, last ? BLUE : ROSE);
				petals(pos, 80, 0.6, 0.3, 0.25);
				if (last) {
					dark(pos, 40, 1.2);
				}
			}
			case KindVayleEntity.FX_LAND -> {
				ScreenFx.shake(pos, 3.4F, 26);
				shockwave(pos, 12, (float) KindVayleEntity.LAND, 0.8F, 0xC8B8FF);
				for (int i = 0; i < 30; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 2), 0.1, RANDOM.triangle(0, 2))).solid().speed(scatter(0.16).add(0, 0.25, 0)).tint(0x8A94A0, 0x4A4A60).size(0.18F, 0.1F).life(20 + RANDOM.nextInt(14)).gravity(1).spin(0.2F).spawn();
				}
				for (int i = 0; i < 10; i++) {
					thornAt(pos.add(onRing(i * 0.628, KindVayleEntity.LAND * 0.8, 0)), 0.6F);
				}
			}
			case KindVayleEntity.FX_RING -> warning(pos, (int) more.x, (float) (more.y > 1 ? 2.7 : more.y > 0 ? KindVayleEntity.LAND : KindVayleEntity.THORN), more.y > 1 ? ROSE : 0xC8A8FF, more.y > 0 ? RED : PALE);
			case KindVayleEntity.FX_SNUFF -> {
				dark(pos, 16, 0.3);
				motes(pos, 14, 0.2, 0.06, GOLD, DEEP, 12);
			}
			case KindVayleEntity.FX_GONE -> gone(pos);
			case KindVayleEntity.FX_SLEEP -> {
				for (int i = 0; i < 40; i++) {
					MagusParticle.of(MagusParticles.WISP, pos.add(RANDOM.triangle(0, 1), RANDOM.nextFloat() * 2.2, RANDOM.triangle(0, 1))).speed(new Vec3(0, 0.03, 0)).tint(PALE, ROSE).size(0.3F, 0.05F).life(40).spawn();
				}
				if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.position().distanceTo(pos) < 1) {
					ScreenFx.flash(pos, 0xFFD8F0, 1, 6);
				}
			}
			case KindVayleEntity.FX_HIT -> petals(pos, 5, 0.5, 0.06, 0.04);
			case KindVayleEntity.FX_GLINT -> {
				add(pos.add(0, 0.9, 0), 9, (poses, out, t, age, camera, facing) -> {
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, camera.normalize().scale(0.6), 2.1F * Mth.sin(t * Mth.PI), 45 * t, Draw.alpha(0xFFFFFF, 1));
					Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 2.4F * Mth.sin(t * Mth.PI), 0, Draw.alpha(RED, 0.7F));
				});
			}
			default -> {
			}
		}
	}

	/** The song, going outwards. There are quiet bits in it, and they are wide enough to stand in. */
	private static void wave(Vec3 pos, double turn) {
		int life = (int) ((KindVayleEntity.WAVE - 1.5) / KindVayleEntity.WAVE_SPEED);
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float r = (float) (age * KindVayleEntity.WAVE_SPEED + 1.5);
			float fade = Mth.clamp(age / 4, 0, 1) * Mth.clamp((1 - t) * 6, 0, 1);
			for (int layer = 0; layer < 2; layer++) {
				float tall = layer == 0 ? 1.5F : 0.7F;
				int colour = layer == 0 ? ROSE : PALE;
				Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
					int n = 120;
					for (int i = 0; i < n; i++) {
						double a = i * Math.PI * 2 / n, b = (i + 1) * Math.PI * 2 / n;
						if (KindVayleEntity.gap((a + b) / 2, turn)) {
							continue;
						}
						float h = tall * (0.85F + 0.15F * Mth.sin((float) a * 18 + age * 0.5F));
						int low = Draw.alpha(colour, 0.85F * fade), high = Draw.alpha(colour, 0);
						Draw.vertex(pose, vc, (float) Math.cos(a) * r, 0.05F, (float) Math.sin(a) * r, 0, 1, low);
						Draw.vertex(pose, vc, (float) Math.cos(b) * r, 0.05F, (float) Math.sin(b) * r, 1, 1, low);
						Draw.vertex(pose, vc, (float) Math.cos(b) * r, h, (float) Math.sin(b) * r, 1, 0, high);
						Draw.vertex(pose, vc, (float) Math.cos(a) * r, h, (float) Math.sin(a) * r, 0, 0, high);
						// And a stripe along the floor behind it, so that it reads from above.
						float back = Math.max(0, r - 1.1F);
						int edge = Draw.alpha(colour, 0.6F * fade);
						Draw.vertex(pose, vc, (float) Math.cos(a) * r, 0.06F, (float) Math.sin(a) * r, 0, 1, edge);
						Draw.vertex(pose, vc, (float) Math.cos(b) * r, 0.06F, (float) Math.sin(b) * r, 1, 1, edge);
						Draw.vertex(pose, vc, (float) Math.cos(b) * back, 0.06F, (float) Math.sin(b) * back, 1, 0, high);
						Draw.vertex(pose, vc, (float) Math.cos(a) * back, 0.06F, (float) Math.sin(a) * back, 0, 0, high);
					}
				});
			}
		});
	}

	private static void thorn(Vec3 pos) {
		thornAt(pos, 1);
		for (int i = 0; i < 3; i++) {
			thornAt(pos.add(RANDOM.triangle(0, 1), 0, RANDOM.triangle(0, 1)), 0.55F + 0.2F * RANDOM.nextFloat());
		}
		for (int i = 0; i < 6; i++) {
			MagusParticle.of(MagusParticles.SHARD, pos.add(RANDOM.triangle(0, 0.7), 0.1, RANDOM.triangle(0, 0.7))).solid().speed(scatter(0.07).add(0, 0.18, 0)).tint(0x6A5A80, 0x3A3050).size(0.14F, 0.08F).life(18).gravity(1).spin(0.2F).spawn();
		}
	}

	private static void thornAt(Vec3 pos, float size) {
		float lean = RANDOM.nextFloat() * 6.28F, tip = 0.25F + RANDOM.nextFloat() * 0.3F;
		add(pos, 22, (poses, out, t, age, camera, facing) -> {
			float up = Draw.easeOutBack(Math.min(1, age / 4)) * Mth.clamp((22 - age) / 7, 0, 1);
			Vec3 a = new Vec3(0, -0.1, 0), b = new Vec3(Math.cos(lean) * 0.12, 1.1 * size * up, Math.sin(lean) * 0.12), c = new Vec3(Math.cos(lean) * tip, 2.3 * size * up, Math.sin(lean) * tip);
			Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), List.of(a, b, c), camera, 0.2F * size, 0.01F, 0xFF2C2240, 0xFF8A6AB0);
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(a, b, c), camera, 0.5F * size, 0.05F, Draw.alpha(ROSE, 0.35F), Draw.alpha(ROSE, 0.6F));
		});
	}

	private static void gone(Vec3 pos) {
		ScreenFx.flash(pos, 0xFFF0E0, 0.9F, 50);
		flare(pos, 30, 6, GOLD);
		shockwave(pos.add(0, -2, 0), 40, 30, 1, GOLD);
		petals(pos, 120, 0.8, 0.2, 0.3);
		for (int i = 0; i < 60; i++) {
			later(i, () -> {
				for (int j = 0; j < 3; j++) {
					MagusParticle.of(MagusParticles.WISP, pos.add(RANDOM.triangle(0, 1.5), RANDOM.triangle(0, 1.6), RANDOM.triangle(0, 1.5))).speed(new Vec3(RANDOM.triangle(0, 0.04), 0.1 + RANDOM.nextFloat() * 0.12, RANDOM.triangle(0, 0.04))).tint(0xFFF6DC, ROSE).size(0.28F, 0.04F).life(70).spawn();
				}
			});
		}
	}

	/** Every tick that somebody can see one of her. */
	public static void breathe(KindVayleEntity her, Entity body) {
		Vec3 at = body.position();
		Act act = her.act();
		if (act == Act.SIT) {
			if (RANDOM.nextInt(5) == 0) {
				petals(at.add(0, 4, 0), 1, 2.5, 0.01, 0);
			}
			return;
		}
		if (RANDOM.nextInt(her.phase() == 3 ? 2 : 3) == 0) {
			if (her.phase() == 3) {
				dark(at.add(0, 0.5, 0), 1, 0.5);
			} else {
				petals(at.add(0, 1, 0), 1, 0.9, 0.02, 0.02);
			}
		}
		if (act == Act.PLEAD && her.tickCount % 3 == 0) {
			Vec3 from = at.add(onRing(RANDOM.nextDouble() * 6.28, 4, 0.5 + RANDOM.nextFloat() * 2));
			MagusParticle.of(MagusParticles.WISP, from).speed(at.add(0, 1.5, 0).subtract(from).scale(0.05)).tint(0xA8FFC8, PALE).size(0.3F, 0.05F).life(18).spawn();
		}
	}

	// ------------------------------------------------------------------ the way in, and footprints

	/** Bark doesn't usually open like that. */
	private static void open(Vec3 pos, Vec3 out) {
		Quaternionf turn = new Quaternionf().rotationTo(0, 0, 1, (float) out.x, (float) out.y, (float) out.z);
		add(pos, Gloam.OPENING + 6, (poses, submit, t, age, camera, facing) -> {
			float k = Draw.easeOut(Math.min(1, age / 40));
			poses.rotate(turn);
			poses.translate(0, 0.4 * k, 0.02);
			Draw.backdrop();
			Draw.panel(poses, submit, MagusRenderTypes.haze("orb"), 0.15F + 1.1F * k, 0.5F + 2F * k, 0, Draw.alpha(0x14102C, 1));
			poses.translate(0, 0, 0.02);
			Draw.panel(poses, submit, MagusRenderTypes.haze("dusk_moon"), 0.34F * k, 0.34F * k, 0, Draw.alpha(0xFFFFFF, 0.9F * k));
			Draw.begin(pos, camera);
			poses.translate(0, 0, 0.02);
			Draw.panel(poses, submit, MagusRenderTypes.glow("mandala_soul"), (0.3F + 1.2F * k), (0.5F + 2F * k), age * 2, Draw.alpha(BLUE, 0.5F));
			Draw.panel(poses, submit, MagusRenderTypes.glow("corona"), (0.3F + 1.5F * k), (0.6F + 2.4F * k), -age, Draw.alpha(ROSE, 0.6F));
		});
		for (int i = 0; i < Gloam.OPENING; i += 2) {
			later(i, () -> {
				for (int j = 0; j < 4; j++) {
					Vec3 from = pos.add(out.scale(1 + RANDOM.nextFloat() * 2)).add(scatter(1.4));
					MagusParticle.of(MagusParticles.WISP, from).speed(pos.subtract(from).scale(0.07)).tint(GOLD, BLUE).size(0.18F, 0.04F).life(13).spawn();
				}
			});
		}
		later(Gloam.OPENING - 4, () -> ScreenFx.flash(pos, 0x3A2C6A, 1, 12));
	}

	private static void prints(Vec3 from, Vec3 way) {
		ClientLevel level = Minecraft.getInstance().level;
		double far = way.horizontalDistance();
		Vec3 go = way.multiply(1, 0, 1).normalize(), aside = new Vec3(-go.z, 0, go.x);
		float yaw = (float) Math.atan2(go.x, go.z);
		for (int i = 0; i * 1.3 < far; i++) {
			Vec3 at = from.add(go.scale(i * 1.3)).add(aside.scale(i % 2 == 0 ? 0.2 : -0.2)).add(aside.scale(0.9 * Math.sin(i * 0.5) * Math.sin(Math.PI * i * 1.3 / far)));
			double want = Mth.lerp(i * 1.3 / far, from.y, from.y + way.y);
			BlockPos.MutableBlockPos foot = new BlockPos.MutableBlockPos(Mth.floor(at.x), Mth.floor(want) + 4, Mth.floor(at.z));
			for (int j = 0; j < 9 && level.getBlockState(foot).getCollisionShape(level, foot).isEmpty(); j++) {
				foot.move(0, -1, 0);
			}
			double y = foot.getY() + Math.max(0.01, level.getBlockState(foot).getCollisionShape(level, foot).max(net.minecraft.core.Direction.Axis.Y));
			if (!Double.isFinite(y)) {
				continue;
			}
			int n = i;
			add(new Vec3(at.x, y + 0.03, at.z), 44 + i * 2, (poses, out, t, age, camera, facing) -> {
				float fade = Mth.clamp((age - n * 2) / 6, 0, 1) * Mth.clamp((1 - t) * 4, 0, 1);
				Draw.disc(poses, out, MagusRenderTypes.glow("hoofprint"), 0.36F, yaw * Mth.RAD_TO_DEG + 180, Draw.alpha(0xE8DCB0, 0.95F * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 0.8F, 0, Draw.alpha(0xB8A870, 0.5F * fade));
				// The grass is long, so there is something standing over each of them as well.
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 1.15 + 0.12 * Mth.sin(age * 0.15F + n), 0), 0.34F, 0, Draw.alpha(0xFFB450, fade));
			});
		}
	}

	// ------------------------------------------------------------------ the sky, and the air

	static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && Minecraft.getInstance().player != null && Gloam.here(level);
	}

	static void tick() {
		if (!here()) {
			return;
		}
		ClientLevel level = Minecraft.getInstance().level;
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (int i = 0; i < 30; i++) {
			BlockPos at = BlockPos.containing(eye.add(RANDOM.triangle(0, 24), RANDOM.triangle(0, 9), RANDOM.triangle(0, 24)));
			var there = level.getBlockState(at);
			if (there.is(MagusBlocks.MOONPETAL) || there.is(MagusBlocks.MOONFLAX) || there.is(MagusBlocks.DUSKCAP)) {
				MagusParticle.of(MagusParticles.WISP, Vec3.atCenterOf(at)).speed(new Vec3(RANDOM.triangle(0, 0.01), 0.015, RANDOM.triangle(0, 0.01))).tint(there.is(MagusBlocks.DUSKCAP) ? 0xC8A0FF : MOON, BLUE).size(0.1F, 0.02F).life(60).spawn();
			} else if (there.getBlock() instanceof LeavesBlock && level.getBlockState(at.below()).isAir() && RANDOM.nextInt(6) == 0) {
				MagusParticle.of(MagusParticles.SHARD, Vec3.atCenterOf(at).add(0, -0.7, 0)).solid().speed(new Vec3(RANDOM.triangle(0.01, 0.02), -0.03, RANDOM.triangle(0, 0.02))).tint(0x6A78B0, 0x4A4480).size(0.1F, 0.08F).life(110).drag(1).spin(0.06F).spawn();
			}
		}
		// Fireflies. They go on and off, and they keep close to the ground.
		for (int i = 0; i < 2; i++) {
			double x = eye.x + RANDOM.triangle(0, 26), z = eye.z + RANDOM.triangle(0, 26);
			int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
			Vec3 at = new Vec3(x, Math.min(ground, eye.y + 6) + 0.5 + RANDOM.nextFloat() * 2.6, z);
			if (level.getBlockState(BlockPos.containing(at)).isAir()) {
				Vec3 turn = at.add(RANDOM.triangle(0, 2), RANDOM.triangle(0, 1), RANDOM.triangle(0, 2));
				MagusParticle.of(MagusParticles.WISP, at).speed(scatter(0.02)).pulledTo(turn, 0.0012F).tint(0xFFF4B0, 0xA8D860).size(0.13F, 0.02F).life(50 + RANDOM.nextInt(50)).spawn();
			}
		}
		// Mist, lying about in the low places.
		if (level.getGameTime() % 3 == 0) {
			double x = eye.x + RANDOM.triangle(0, 30), z = eye.z + RANDOM.triangle(0, 30);
			int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
			if (Math.abs(ground - eye.y) < 12) {
				MagusParticle.of(MagusParticles.SMOKE, new Vec3(x, ground + 0.5, z)).solid().speed(new Vec3(0.012 + RANDOM.triangle(0, 0.01), 0, RANDOM.triangle(0, 0.01))).tint(0x8C90C8, 0x5A5A98).size(2.4F, 4.2F).alpha(0.13F).life(120).drag(1).spin(0.003F).spawn();
			}
		}
		for (int i = 0; i < GloamLand.LANTERNS; i++) {
			BlockPos at = GloamLand.lantern(i);
			if (at.distToCenterSqr(eye) < 70 * 70 && level.getBlockState(at).getBlock() instanceof GloamBlocks.Lantern && level.getBlockState(at).getValue(GloamBlocks.Lantern.LIT) && RANDOM.nextInt(2) == 0) {
				double a = RANDOM.nextDouble() * 6.28;
				MagusParticle.of(MagusParticles.SPARK, Vec3.atCenterOf(at).add(Math.cos(a) * KindVayleEntity.GLOW, -2.9, Math.sin(a) * KindVayleEntity.GLOW)).speed(new Vec3(0, 0.03, 0)).tint(0xFFF6D8, GOLD).size(0.2F, 0.02F).life(30).spawn();
			}
		}
	}

	static void draw(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float partial) {
		if (!here()) {
			return;
		}
		float t = Minecraft.getInstance().level.getGameTime() % 240000 + partial;
		Draw.begin(camera.add(0, 100, 0), camera);
		Draw.backdrop();
		int rim = 0x4A3A78, high = 0x0C0A24;
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR, FAR * 0.5F, -140, 0, 1, Draw.alpha(rim, 1), Draw.alpha(0x1C1838, 1));
		poses.pushPose();
		poses.translate(0, -139, 0);
		Draw.disc(poses, out, MagusRenderTypes.sky("solid", false), FAR * 0.6F, 0, Draw.alpha(0x1C1838, 1));
		poses.popPose();
		Draw.dome(poses, out, MagusRenderTypes.sky("solid", false), FAR, 0, 1, Draw.alpha(rim, 1), Draw.alpha(high, 1));
		stars(poses, out, t);
		sunset(poses, out);
		moon(poses, out, t);
		for (int i = 0; i < 2; i++) {
			poses.pushPose();
			poses.translate(0, 6 + 26 * i, 0);
			Draw.tube(poses, out, MagusRenderTypes.sky("dusk_mist", false), FAR - 14 - 8 * i, (FAR - 14) * 0.9F, 38 + 14 * i, t * (i == 0 ? 0.0002F : -0.00013F) + i, 3, Draw.alpha(i == 0 ? 0x7A5A9A : 0x3A3470, 0.6F), Draw.alpha(i == 0 ? 0x5A4A8A : 0x2A2858, 0.45F));
			poses.popPose();
		}
		lodge(poses, out, t);
		arch(poses, out, camera, t, facing);
		pools(poses, out, camera, t);
	}

	/** It has been just about to get dark for as long as anybody can remember. */
	private static void sunset(PoseStack poses, SubmitNodeCollector out) {
		Draw.geometry(poses, out, MagusRenderTypes.sky("solid", true), (pose, vc) -> {
			int n = 48;
			float r = FAR - 6;
			for (int i = 0; i < n; i++) {
				float[] a = {Mth.TWO_PI * i / n, Mth.TWO_PI * (i + 1) / n};
				for (int band = 0; band < 3; band++) {
					float low = new float[]{-14, 2, 12}[band], top = new float[]{2, 12, 46}[band];
					int under = new int[]{0x5A2030, 0xFF8A4A, 0xC85A8A}[band], over = new int[]{0xFF8A4A, 0xC85A8A, 0x402A70}[band];
					float[] k = new float[2];
					for (int j = 0; j < 2; j++) {
						// Brightest in the west, and nearly gone behind you.
						k[j] = 0.1F + 0.9F * (float) Math.pow(0.5 + 0.5 * Mth.cos(a[j] - Mth.PI), 3);
					}
					Draw.vertex(pose, vc, Mth.cos(a[0]) * r, low, Mth.sin(a[0]) * r, 0, 1, Draw.alpha(under, k[0] * (band == 2 ? 0.55F : 0.8F)));
					Draw.vertex(pose, vc, Mth.cos(a[1]) * r, low, Mth.sin(a[1]) * r, 1, 1, Draw.alpha(under, k[1] * (band == 2 ? 0.55F : 0.8F)));
					Draw.vertex(pose, vc, Mth.cos(a[1]) * r, top, Mth.sin(a[1]) * r, 1, 0, Draw.alpha(over, k[1] * (band == 2 ? 0 : band == 1 ? 0.55F : 0.8F)));
					Draw.vertex(pose, vc, Mth.cos(a[0]) * r, top, Mth.sin(a[0]) * r, 0, 0, Draw.alpha(over, k[0] * (band == 2 ? 0 : band == 1 ? 0.55F : 0.8F)));
				}
			}
		});
	}

	private static void stars(PoseStack poses, SubmitNodeCollector out, float t) {
		Draw.geometry(poses, out, MagusRenderTypes.sky("glow", true), (pose, vc) -> {
			java.util.Random r = new java.util.Random(77);
			for (int i = 0; i < 420; i++) {
				double up = 0.14 + 0.86 * Math.sqrt(r.nextDouble()), a = r.nextDouble() * Math.PI * 2;
				if (i % 3 == 0) {
					up = 0.55 + 0.25 * Math.sin(a + 1) + 0.09 * r.nextGaussian(); // they bunch up, across the middle
				}
				double flat = Math.sqrt(Math.max(0, 1 - up * up));
				Vec3 at = new Vec3(Math.cos(a) * flat, up, Math.sin(a) * flat).scale(FAR - 8);
				Vec3 side = at.cross(new Vec3(0, 1, 0)).normalize(), over = side.cross(at).normalize();
				double size = 0.5 + 1.3 * Math.pow(r.nextDouble(), 4);
				float shine = 0.55F + 0.45F * Mth.sin(t * (0.02F + 0.05F * r.nextFloat()) + i);
				int colour = Draw.alpha(i % 7 == 0 ? 0xFFD0E0 : i % 5 == 0 ? 0xA8C0FF : 0xFFFFFF, shine);
				for (int c = 0; c < 4; c++) {
					int x = c == 0 || c == 3 ? -1 : 1, y = c < 2 ? -1 : 1;
					Vec3 v = at.add(side.scale(x * size)).add(over.scale(y * size));
					Draw.vertex(pose, vc, (float) v.x, (float) v.y, (float) v.z, x < 0 ? 0 : 1, y < 0 ? 1 : 0, colour);
				}
			}
		});
	}

	private static void moon(PoseStack poses, SubmitNodeCollector out, float t) {
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationY(-35 * Mth.DEG_TO_RAD).rotateX(-36 * Mth.DEG_TO_RAD));
		poses.translate(0, 0, FAR - 10);
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 92, 92, 0, Draw.alpha(0x8C9CFF, 0.45F));
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 50, 50, 0, Draw.alpha(0xB8C4FF, 0.35F));
		poses.translate(0, 0, -0.5F);
		Draw.panel(poses, out, MagusRenderTypes.sky("dusk_moon", false), 27, 27, 8, 0xFFFFFFFF);
		poses.popPose();
	}

	/** Somebody has left a light on. It can only be seen from a bit of a way off, over the trees. */
	private static void lodge(PoseStack poses, SubmitNodeCollector out, float t) {
		BlockPos site = Gloam.site(Minecraft.getInstance().player);
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		if (site == null) {
			return;
		}
		double x = site.getX() - eye.x, z = site.getZ() - eye.z;
		float fade = (float) Mth.clamp((Math.hypot(x, z) - 70) / 80, 0, 1);
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationY((float) Math.atan2(x, z)));
		poses.translate(0, 26, FAR - 12);
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 7, 60, 0, Draw.alpha(0xB8D0FF, 0.5F * fade * (0.85F + 0.15F * Mth.sin(t * 0.04F))));
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 30, 16, 0, Draw.alpha(0x8CA8FF, 0.45F * fade));
		poses.popPose();
	}

	/** The gap between the two trees, where there is some of the other side showing. */
	private static void arch(PoseStack poses, SubmitNodeCollector out, Vec3 camera, float t, Quaternionf facing) {
		Vec3 at = Vec3.atBottomCenterOf(GloamLand.ARCH);
		if (camera.distanceTo(at) > 90) {
			return;
		}
		Draw.begin(at.add(0, 2, 0), camera);
		poses.pushPose();
		poses.translate(at.x - camera.x, at.y - camera.y + 3.6, at.z - camera.z);
		Draw.panel(poses, out, MagusRenderTypes.haze("glow"), 3.4F, 4.8F, 0, Draw.alpha(0xFFA868, 0.9F));
		for (int i = 0; i < 3; i++) {
			poses.translate(0, 0, 0.03);
			Draw.panel(poses, out, MagusRenderTypes.glow(i == 0 ? "glow" : "mandala_soul"), 3.4F - 0.3F * i, 4.8F - 0.4F * i, t * (i == 1 ? 0.3F : -0.4F), Draw.alpha(i == 0 ? 0xFF9A5A : i == 1 ? 0xFFD0A0 : ROSE, 0.45F));
		}
		poses.popPose();
	}

	/** Round each lantern that is alight, as far as it reaches. */
	private static void pools(PoseStack poses, SubmitNodeCollector out, Vec3 camera, float t) {
		ClientLevel level = Minecraft.getInstance().level;
		for (int i = 0; i < GloamLand.LANTERNS; i++) {
			BlockPos at = GloamLand.lantern(i);
			if (at.distToCenterSqr(camera) > 90 * 90 || !(level.getBlockState(at).getBlock() instanceof GloamBlocks.Lantern) || !level.getBlockState(at).getValue(GloamBlocks.Lantern.LIT)) {
				continue;
			}
			Vec3 foot = Vec3.atBottomCenterOf(at).add(0, -2.92, 0);
			Draw.begin(foot, camera);
			poses.pushPose();
			poses.translate(foot.x - camera.x, foot.y - camera.y, foot.z - camera.z);
			float reach = (float) KindVayleEntity.GLOW;
			Draw.disc(poses, out, MagusRenderTypes.glow("glow"), reach * 1.25F, 0, Draw.alpha(GOLD, 0.34F + 0.04F * Mth.sin(t * 0.2F)));
			poses.translate(0, 0.03, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach, t * 0.2F, Draw.alpha(GOLD, 0.75F));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), reach, reach, 1.3F, t * 0.004F, 12, Draw.alpha(GOLD, 0.22F), Draw.alpha(GOLD, 0));
			poses.popPose();
		}
	}
}
