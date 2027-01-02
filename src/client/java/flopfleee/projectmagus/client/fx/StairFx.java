package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.RisenEntity;
import flopfleee.projectmagus.entity.RisenEntity.Aeon;
import flopfleee.projectmagus.entity.RisenEntity.Help;
import flopfleee.projectmagus.hell.PrivateLevel;
import flopfleee.projectmagus.stair.Stair;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The end of everything: a good deal of silver, no light to speak of, and then, all at once, a great deal of it. */
public final class StairFx {
	private static final int SILVER = 0xE0E8FF, VIOLET = 0x9A7CFF, WARM = 0xFFE8B8, INK = 0x04040E;
	private static final float FAR = 205;
	private static final Identifier HAND = ProjectMagus.id("textures/entity/titan_fist.png"), HAND_GLOW = ProjectMagus.id("textures/entity/titan_fist_glow.png");
	/** How many of them are on, and how many there are going to be. */
	private static float lit, litBefore;
	private static int lighting;
	private static boolean out;
	private static int turnAge = -1, turnFrom, turnFor;

	private StairFx() {
	}

	static boolean here() {
		ClientLevel level = Minecraft.getInstance().level;
		return level != null && PrivateLevel.is(level, PrivateLevel.Kind.STAIR);
	}

	/** How far over everything is, in radians. Smaller if somebody has asked for less of that sort of thing. */
	public static float roll() {
		if (turnAge < 0) {
			return 0;
		}
		float t = turnAge + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float over = ease((t - turnFrom + 8) / 20) * (1 - ease((t - turnFrom - turnFor + 4) / 20));
		return Mth.PI * over * Minecraft.getInstance().options.screenEffectScale().get().floatValue();
	}

	private static float ease(float k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	private static int colour(int which) {
		return which >= 0 && which < 6 ? Aeon.values()[which].colour : which == 6 ? 0xA0B0FF : VIOLET;
	}

	private static void sparks(Vec3 at, int count, double spread, double speed, int from, int to, int life) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, at.add(scatter(spread))).speed(scatter(speed)).tint(from, to).size(0.2F + RANDOM.nextFloat() * 0.2F, 0.02F).life(life + RANDOM.nextInt(life)).drag(0.92F).spawn();
		}
	}

	private static void smoke(Vec3 at, int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SMOKE, at.add(scatter(spread))).solid().speed(scatter(speed)).tint(0x2A2450, INK).size(0.8F, 2.4F).alpha(0.8F).life(20 + RANDOM.nextInt(20)).drag(0.92F).spin(0.03F).spawn();
		}
	}

	private static void shards(Vec3 pos, int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(spread))).solid().speed(scatter(speed).add(0, speed * 1.5, 0)).tint(0xF0F2FF, 0x9098B8).size(0.34F, 0.16F).life(26 + RANDOM.nextInt(20)).gravity(0.8F).spin(0.3F).spawn();
		}
	}

	private static void strip(PoseStack poses, SubmitNodeCollector out, Vec3 way, float wide, int near, int far) {
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationY((float) Math.atan2(way.x, way.z)));
		float end = (float) way.horizontalDistance();
		Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
			Draw.vertex(pose, vc, -wide, 0, 0, 0, 0, near);
			Draw.vertex(pose, vc, wide, 0, 0, 1, 0, near);
			Draw.vertex(pose, vc, wide, 0, end, 1, 1, far);
			Draw.vertex(pose, vc, -wide, 0, end, 0, 1, far);
		});
		poses.popPose();
	}

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		switch (what) {
			case RisenEntity.FX_ARRIVE -> {
				lit = litBefore = 0;
				lighting = 0;
				out = false;
				shockwave(pos, 60, 26, 2, SILVER);
				for (int i = 0; i < 60; i += 3) {
					later(i, () -> smoke(pos, 8, 2.4, 0.06));
				}
				later(160, () -> ScreenFx.shake(pos, 10, 90));
			}
			case RisenEntity.FX_LINE, RisenEntity.FX_FIRE_LINE -> {
				boolean fire = what == RisenEntity.FX_FIRE_LINE;
				Vec3 way = new Vec3(more.x, 0, more.z);
				int c = fire ? colour(0) : VIOLET;
				add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.09, 0);
					float fade = Mth.clamp(age / 3, 0, 1), w = (float) (fire ? RisenEntity.FIRE : RisenEntity.CLAW);
					strip(poses, out, way.scale(Draw.easeOut(Math.min(1, age / 7))), w, Draw.alpha(c, 0.3F * fade), Draw.alpha(c, 0.12F * fade));
					strip(poses, out, way.scale(Draw.easeOut(Math.min(1, age / 7))), w * t, Draw.alpha(c, 0.5F * fade), Draw.alpha(c, 0.3F * fade));
				});
			}
			case RisenEntity.FX_CLAW -> {
				ScreenFx.shake(pos.add(more.scale(0.4)), 3, 24);
				Vec3 up = new Vec3(0, 1.2, 0);
				add(pos.add(up), 15, (poses, out, t, age, camera, facing) -> {
					Vec3 to = more.scale(Draw.easeOut(Math.min(1, age / 4)));
					float fade = 1 - t;
					for (int i = -1; i <= 1; i++) {
						Vec3 side = more.normalize().cross(new Vec3(0, 1, 0)).scale(i * 0.7).add(0, i * 0.3, 0);
						Draw.ribbon(poses, out, MagusRenderTypes.haze("streak"), List.of(side, side.add(to)), camera, 0.5F * fade, 0.9F * fade, Draw.alpha(INK, fade), Draw.alpha(INK, fade));
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(side, side.add(to)), camera, 0.3F * fade, 0.55F * fade, Draw.alpha(SILVER, fade), Draw.alpha(VIOLET, fade));
					}
				});
				for (int i = 2; i < 12; i++) {
					shards(pos.add(more.scale(i / 12.0)), 3, 0.5, 0.16);
				}
			}
			case RisenEntity.FX_FIRE -> {
				ScreenFx.shake(pos.add(more.scale(0.4)), 2, 20);
				for (int i = 0; i < 20; i++) {
					Vec3 at = pos.add(more.scale(i / 20.0));
					later(i / 3, () -> {
						add(at, 16, (poses, out, t, age, camera, facing) -> Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 1.2F, 0.5F, 4.4F * Draw.easeOut(t), age * 0.05F, 3, Draw.alpha(0xFFD080, 1 - t), Draw.alpha(0xFF5020, 0)));
						for (int k = 0; k < 4; k++) {
							MagusParticle.of(MagusParticles.WISP, at.add(scatter(0.5))).speed(new Vec3(RANDOM.triangle(0, 0.05), 0.14 + 0.2 * RANDOM.nextFloat(), RANDOM.triangle(0, 0.05))).tint(0xFFE8A0, 0xE04010).size(0.6F, 0.1F).life(18 + RANDOM.nextInt(14)).spawn();
						}
					});
				}
			}
			case RisenEntity.FX_MARK -> {
				float reach = (float) more.x;
				int ticks = (int) more.y, c = colour((int) more.z);
				boolean star = more.z == 6, stone = more.z == Aeon.GORRIM.ordinal();
				add(pos, ticks, (poses, out, t, age, camera, facing) -> {
					float fade = Mth.clamp(age / 3, 0, 1);
					poses.pushPose();
					poses.translate(0, 0.09, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("shade"), reach * (0.35F + 0.65F * t), 0, Draw.alpha(0x080614, 0.75F * fade));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach, 0, Draw.alpha(c, 0.95F * fade));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * (1.7F - 0.7F * t), 0, Draw.alpha(SILVER, 0.9F * t));
					poses.popPose();
					if (star || stone) {
						float up = 34 * (1 - t) * (1 - t) + 0.5F;
						if (star) {
							Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(new Vec3(0, up, 0), new Vec3(0, up + 3 + 9 * t, 0)), camera, 0.7F, 0.05F, Draw.alpha(c, 0.9F * fade), Draw.alpha(c, 0));
							Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, new Vec3(0, up, 0), 0.95F, 0, Draw.alpha(INK, fade));
							Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, new Vec3(0, up, 0), 1.9F, age * 8, Draw.alpha(c, 0.9F * fade));
						} else {
							poses.translate(0, up + 1.4, 0);
							poses.rotateDegrees(Axis.YP, age * 3);
							Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 0.5F, reach * 0.66F, 3.4F, 0, 1, Draw.alpha(0x6E6860, fade), Draw.alpha(0xA8A098, fade));
							poses.translate(0, 3.4, 0);
							Draw.tube(poses, out, MagusRenderTypes.haze("solid"), reach * 0.66F, reach * 0.3F, 1.6F, 0, 1, Draw.alpha(0xA8A098, fade), Draw.alpha(0xC8C0B8, fade));
						}
					}
				});
			}
			case RisenEntity.FX_LAND -> {
				float reach = (float) more.x;
				int c = colour((int) more.z);
				ScreenFx.shake(pos, reach > 4 ? 5 : 2.4F, 16 + reach * 3);
				shockwave(pos, 13, reach * 1.25F, 0.8F, c);
				FxWorld.flare(pos.add(0, 0.7, 0), 10, reach * 0.9F, SILVER);
				shards(pos, (int) (6 * reach), reach * 0.3, 0.2);
				if (more.z == Aeon.VAYLE.ordinal() || more.z == 7) {
					smoke(pos.add(0, 0.5, 0), 22, reach * 0.4, 0.07);
				}
				add(pos, 50, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.07, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), reach, 30, Draw.alpha(c, (1 - t) * (1 - t)));
				});
			}
			case RisenEntity.FX_REACH -> {
				Entity prey = Minecraft.getInstance().level.getEntity((int) more.x);
				if (prey == null) {
					return;
				}
				add(pos, (int) more.y, (poses, out, t, age, camera, facing) -> {
					Vec3 to = prey.getBoundingBox().getCenter().subtract(pos);
					for (int i = 0; i < 4; i++) {
						List<Vec3> line = new ArrayList<>();
						for (int k = 0; k <= 12; k++) {
							double u = k / 12.0 * Math.min(1, t * 1.6), bow = Math.sin(u * Math.PI) * (0.6 + 0.25 * i);
							line.add(to.scale(u).add(Math.sin(age * 0.2 + i * 1.6 + k * 0.5) * bow, Math.cos(age * 0.17 + i * 1.6 + k * 0.5) * bow, 0));
						}
						Draw.ribbon(poses, out, MagusRenderTypes.haze("streak"), line, camera, 0.34F, 0.22F, Draw.alpha(INK, 0.95F), Draw.alpha(INK, 0.95F));
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.12F, 0.1F, Draw.alpha(VIOLET, 0.9F), Draw.alpha(SILVER, 0.9F));
					}
					// It closes two fingers, slowly.
					Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, to, 0.4F + 1.5F * t, 0, Draw.alpha(INK, 0.45F * t));
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, to, 2 * (1 - t) + 0.2F, age * 5, Draw.alpha(WARM, 0.9F));
				});
			}
			case RisenEntity.FX_TAKEN -> {
				FxWorld.flare(pos, 8, 1.5F, VIOLET);
				smoke(pos, 14, 0.3, 0.05);
				for (int i = 0; i < 20; i++) {
					MagusParticle.of(MagusParticles.WISP, pos.add(scatter(0.4))).speed(scatter(0.08)).pulledTo(pos.add(more), 0.02F).tint(WARM, VIOLET).size(0.3F, 0.06F).life(28).spawn();
				}
			}
			case RisenEntity.FX_TURN -> {
				turnAge = 0;
				turnFrom = (int) more.x;
				turnFor = (int) more.y;
				add(pos, turnFrom, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, 0.1, 0);
					for (int i = 0; i < 3; i++) {
						Draw.disc(poses, out, MagusRenderTypes.glow("ring"), (float) more.z * ((t * 1.5F + i / 3F) % 1), 0, Draw.alpha(VIOLET, 0.9F * t));
					}
				});
				for (int i = 0; i < 90; i++) {
					double a = RANDOM.nextDouble() * 6.28, r = Math.sqrt(RANDOM.nextDouble()) * more.z;
					int when = turnFrom - 14 + RANDOM.nextInt(30);
					later(Math.max(1, when), () -> MagusParticle.of(MagusParticles.SHARD, pos.add(Math.cos(a) * r, 0.2, Math.sin(a) * r)).solid().speed(new Vec3(0, 0.1 + 0.2 * RANDOM.nextFloat(), 0)).tint(0xF0F2FF, 0x9098B8).size(0.3F, 0.26F).life(50).gravity(-0.4F).spin(0.15F).spawn());
				}
			}
			case RisenEntity.FX_TIDE -> {
				float reach = (float) more.x;
				ScreenFx.shake(pos, 5, 50);
				add(pos, 26, (poses, out, t, age, camera, facing) -> {
					float fade = Mth.sin(Mth.PI * Math.min(1, t * 1.1F));
					for (int i = 0; i < 3; i++) {
						poses.pushPose();
						poses.translate(0, 0.3 + i * 0.9, 0);
						Draw.disc(poses, out, MagusRenderTypes.haze("solid"), reach, 0, Draw.alpha(INK, 0.7F * fade));
						Draw.disc(poses, out, MagusRenderTypes.glow("mandala_sanctum"), reach, age * (i % 2 == 0 ? 3 : -3), Draw.alpha(VIOLET, 0.8F * fade));
						poses.popPose();
					}
				});
				for (int i = 0; i < 60; i++) {
					double a = RANDOM.nextDouble() * 6.28, r = Math.sqrt(RANDOM.nextDouble()) * reach;
					smoke(pos.add(Math.cos(a) * r, 0.5, Math.sin(a) * r), 1, 0.2, 0.05);
				}
			}
			case RisenEntity.FX_STILL -> {
				ScreenFx.flash(pos, 0x9098C8, 0.7F, 60);
				float reach = (float) more.z;
				add(pos, (int) more.x, (poses, out, t, age, camera, facing) -> {
					float fade = Math.min(1, (1 - t) * 5) * Math.min(1, age / 3);
					poses.translate(0, 0.1, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), reach, 0, Draw.alpha(SILVER, 0.7F * fade));
					Draw.sprite(poses, out, MagusRenderTypes.haze("solid"), facing, camera.normalize().scale(camera.length() - 0.5), 4, 0, Draw.alpha(0x5A6088, 0.3F * fade));
				});
			}
			case RisenEntity.FX_POP -> {
				smoke(pos.add(0, 2.4, 0), more.x > 0 ? 40 : 16, 1, 0.09);
				FxWorld.flare(pos.add(0, 2.4, 0), 9, more.x > 0 ? 9 : 4, VIOLET);
				if (more.x > 0) {
					ScreenFx.shake(pos, 6, 60);
				}
			}
			case RisenEntity.FX_FREED -> {
				int c = colour((int) more.x);
				ScreenFx.shake(pos, 2, 20);
				FxWorld.flare(pos.add(0, 2.4, 0), 20, 6, c);
				shockwave(pos, 20, 7, 1, c);
				add(pos, 46, (poses, out, t, age, camera, facing) -> {
					Vec3 at = new Vec3(0, 2.4 + 46 * t * t, 0);
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(at, new Vec3(0, 2, 0).lerp(at, t)), camera, 1, 0.1F, Draw.alpha(c, 1 - t * 0.5F), Draw.alpha(c, 0));
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 3, age * 6, Draw.alpha(0xFFFFFF, 1));
				});
				sparks(pos.add(0, 2.4, 0), 50, 0.9, 0.16, 0xFFFFFF, c, 24);
			}
			case RisenEntity.FX_REEL -> {
				ScreenFx.shake(pos, 6, 50);
				FxWorld.flare(pos.add(0, 5, 0), 16, 10, WARM);
				shockwave(pos, 16, 12, 2, WARM);
				shards(pos, 40, 1.4, 0.3);
			}
			case RisenEntity.FX_RING -> {
				int c = colour((int) more.z);
				add(pos, (int) ((more.x - 1.5) / more.y), (poses, out, t, age, camera, facing) -> {
					float r = 1.5F + age * (float) more.y, fade = Mth.clamp((1 - t) * 6, 0, 1);
					poses.translate(0, 0.04, 0);
					Draw.tube(poses, out, MagusRenderTypes.glow("solid"), r, r, 0.85F, 0, 1, Draw.alpha(c, 0.75F * fade), Draw.alpha(0xFFFFFF, 0.1F * fade));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r * 1.04F, 0, Draw.alpha(c, 0.9F * fade));
				});
			}
			case 17 -> {
				ScreenFx.shake(pos, 9, 90);
				for (int i = 0; i < 90; i++) {
					later(i / 2, () -> {
						double a = RANDOM.nextDouble() * 6.28, r = more.x + RANDOM.nextDouble() * Math.max(1, more.y - more.x);
						Vec3 at = pos.add(Math.cos(a) * r, -0.5, Math.sin(a) * r);
						MagusParticle.of(MagusParticles.SHARD, at).solid().speed(scatter(0.05)).tint(0xF0F2FF, 0x9098B8).size(1, 0.7F).life(60).gravity(1).spin(0.1F).spawn();
						smoke(at, 1, 0.5, 0.03);
					});
				}
			}
			case RisenEntity.FX_HELP -> help(Help.values()[(int) more.x], pos);
			case RisenEntity.FX_OUT -> {
				out = true;
				ScreenFx.shake(pos, 8, 80);
				ScreenFx.flash(pos, INK, 1, 120);
			}
			case RisenEntity.FX_LIT -> {
				if (more.y > 0) {
					out = false;
					lit = RisenEntity.LIGHTS;
					lighting = 0;
					ScreenFx.flash(pos, WARM, 1, 120);
					shockwave(pos, 40, 36, 2, WARM);
					for (int i = 0; i < 160; i++) {
						MagusParticle.of(MagusParticles.STREAK, pos.add(scatter(9)).add(0, 14, 0)).speed(new Vec3(0, -0.12 - 0.2 * RANDOM.nextFloat(), 0)).tint(0xFFFFFF, WARM).size(0.4F, 0.06F).life(50 + RANDOM.nextInt(40)).drag(0.98F).spawn();
					}
				} else {
					lighting = (int) more.x;
				}
			}
			case RisenEntity.FX_GONE -> {
				FxWorld.flare(pos.add(0, 6, 0), 50, 18, SILVER);
				shockwave(pos, 50, 30, 2, SILVER);
				for (int i = 0; i < 200; i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.STREAK : MagusParticles.WISP, pos.add(scatter(2)).add(0, 6, 0)).speed(new Vec3(RANDOM.triangle(0, 0.1), 0.1 + 0.3 * RANDOM.nextFloat(), -0.1 - 0.3 * RANDOM.nextFloat())).tint(SILVER, 0x6070C0).size(0.4F, 0.06F).life(60 + RANDOM.nextInt(70)).drag(0.98F).spawn();
				}
			}
			case 22 -> gateway(pos, (int) more.x);
			case 23 -> {
				FxWorld.flare(pos, 8, 0.9F, 0xA0C0FF);
				sparks(pos, 10, 0.1, 0.1, 0xFFFFFF, 0x6080D0, 8);
			}
			case 24 -> {
				FxWorld.flare(pos.add(0, 1, 0), 16, 2.4F, SILVER);
				sparks(pos.add(0, 1, 0), 30, 0.4, 0.12, 0xFFFFFF, VIOLET, 14);
			}
			case 25 -> {
				FxWorld.flare(pos, 18, 3, WARM);
				if (entity != null) {
					add(pos, (int) more.x, (poses, out, t, age, camera, facing) -> {
						Vec3 at = entity.getEyePosition().subtract(pos).add(Math.cos(age * 0.09) * 0.8, 0.8 + 0.12 * Math.sin(age * 0.13), Math.sin(age * 0.09) * 0.8);
						float fade = Mth.clamp((1 - t) * 8, 0, 1);
						Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, at, 1.3F, 0, Draw.alpha(WARM, 0.8F * fade));
						Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 0.6F + 0.08F * Mth.sin(age * 0.3F), age * 3, Draw.alpha(0xFFFFFF, fade));
					});
				}
			}
			default -> {
			}
		}
	}

	private static void help(Help who, Vec3 pos) {
		switch (who) {
			case FIRST -> {
				// A hand, mostly.
				add(pos, 34, (poses, out, t, age, camera, facing) -> {
					float k = Mth.clamp(age / 7, 0, 1), up = 22 * (1 - k * k), fade = Mth.clamp((1 - t) * 4, 0, 1);
					poses.translate(0, up + 21, 0);
					poses.rotateDegrees(Axis.YP, 20);
					poses.scale(9, 9, 9);
					Draw.model(poses, out, "titan_fist", RenderTypes.entityTranslucent(HAND), Draw.FULL_BRIGHT, Draw.alpha(0x8A6458, fade), m -> {
					});
					Draw.model(poses, out, "titan_fist", RenderTypes.eyes(HAND_GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFF8030, fade), m -> {
					});
				});
				later(7, () -> {
					ScreenFx.shake(pos, 12, 90);
					shockwave(pos, 20, 16, 3, 0xFF9030);
					FxWorld.flare(pos.add(0, 2, 0), 18, 12, 0xFFB050);
					sparks(pos.add(0, 1, 0), 90, 1.6, 0.4, 0xFFF0B0, 0xFF5010, 26);
				});
			}
			case VAYLE -> {
				Entity me = Minecraft.getInstance().player;
				Vec3 at = me == null ? pos : me.position();
				add(at, 70, (poses, out, t, age, camera, facing) -> {
					float fade = Mth.sin(Mth.PI * t);
					for (int i = 0; i < 3; i++) {
						Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 1.6F + 0.5F * i, 0.6F + 0.3F * i, 3.4F, age * 0.006F * (i % 2 == 0 ? 1 : -1), 4, Draw.alpha(0xB080E8, 0.7F * fade), Draw.alpha(0x6050C0, 0));
					}
					Draw.sprite(poses, out, MagusRenderTypes.glow("dusk_moon"), facing, new Vec3(0, 5, 0), 1.3F, 0, Draw.alpha(0xE0D0FF, fade));
				});
				sparks(at.add(0, 1, 0), 50, 0.8, 0.05, 0xF0E0FF, 0x9070D0, 40);
			}
			case COLLECTOR -> add(pos.add(0, 7, 0), 60, (poses, out, t, age, camera, facing) -> {
				float fade = Mth.clamp((1 - t) * 4, 0, 1), k = Mth.clamp(age / 8, 0, 1);
				Draw.sprite(poses, out, MagusRenderTypes.glow("seal_mark"), facing, camera.normalize().scale(5), 5 * (2 - k), 0, Draw.alpha(0xFF4030, fade));
				for (int i = 0; i < 4; i++) {
					double a = age * 0.05 + i * Math.PI / 2;
					poses.pushPose();
					poses.translate(Math.cos(a) * 6, 1 + Math.sin(age * 0.1 + i), Math.sin(a) * 6);
					poses.rotateDegrees(Axis.YP, age * 4 + i * 90);
					Draw.panel(poses, out, MagusRenderTypes.haze("contract"), 1.1F, 1.7F, 0, Draw.alpha(0xFFFFFF, fade));
					poses.popPose();
				}
			});
			case KING -> {
				ScreenFx.flash(pos, 0xF0E0A8, 0.6F, 80);
				add(pos, 110, (poses, out, t, age, camera, facing) -> {
					float fade = Math.min(1, age / 5) * Mth.clamp((1 - t) * 8, 0, 1);
					for (int i = 0; i < 4; i++) {
						poses.pushPose();
						poses.translate(0, 0.2 + i * 3.6, 0);
						poses.rotateDegrees(Axis.XP, 12 * Mth.sin(i * 1.7F));
						Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), 9.5F - 0.8F * i, 0, Draw.alpha(0xFFDC90, 0.9F * fade));
						Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 9.8F - 0.8F * i, 0, Draw.alpha(0xFFF4D8, 0.8F * fade));
						poses.popPose();
					}
				});
			}
			case MICHAEL -> {
				for (int i = 0; i < 5; i++) {
					double a = i * 1.257;
					Vec3 at = pos.add(Math.cos(a) * 4.6, 0, Math.sin(a) * 4.6);
					later(1 + i * 6, () -> {
						add(at, 30, (poses, out, t, age, camera, facing) -> {
							float k = Mth.clamp(age / 4, 0, 1), up = 50 * (1 - k), fade = Mth.clamp((1 - t) * 3, 0, 1);
							Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), List.of(new Vec3(0, up, 0), new Vec3(0, up + 9, 0), new Vec3(0, up + 26, 0)), camera, 0.7F, 0.2F, Draw.alpha(0xFFFFFF, fade), Draw.alpha(0xFFE8A0, fade));
							Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(new Vec3(0, up, 0), new Vec3(0, up + 26, 0)), camera, 3.4F, 1.6F, Draw.alpha(0xFFE090, fade), Draw.alpha(0xFFE090, 0));
						});
						later(4, () -> {
							ScreenFx.shake(at, 6, 60);
							FxWorld.flare(at.add(0, 2, 0), 12, 6, 0xFFF0C0);
							shockwave(at, 14, 7, 2, 0xFFE8A0);
							HolyFx.feathers(at.add(0, 3, 0), 8, 1, 0.1);
						});
					});
				}
			}
			case AZBERITH -> {
				add(pos, 56, (poses, out, t, age, camera, facing) -> {
					float fade = Mth.clamp((1 - t) * 5, 0, 1), k = Draw.easeOut(Mth.clamp(age / 8, 0, 1));
					for (int i = 0; i < 6; i++) {
						double a = i * Math.PI / 3 + 0.3;
						Vec3 from = new Vec3(Math.cos(a) * 10, 0, Math.sin(a) * 10), to = from.lerp(new Vec3(Math.cos(a) * 3.4, 4 + i % 3 * 2.4, Math.sin(a) * 3.4), k);
						for (int n = 0; n < 5; n++) {
							Draw.ribbon(poses, out, MagusRenderTypes.haze("links"), List.of(from.lerp(to, n / 5.0), from.lerp(to, (n + 1) / 5.0)), camera, 0.75F, 0.75F, Draw.alpha(0x6A5458, fade), Draw.alpha(0x6A5458, fade));
						}
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(from, to), camera, 0.6F, 0.4F, Draw.alpha(0xFF3820, 0.7F * fade), Draw.alpha(0xFF6030, 0.7F * fade));
					}
					poses.translate(0, 0.1, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("blood_circle"), 8.5F, age, Draw.alpha(0xFF4020, 0.9F * fade));
				});
				ScreenFx.shake(pos, 6, 60);
			}
		}
	}

	/** Under where it was lying: stairs, going down, and then not. */
	private static void gateway(Vec3 pos, int ticks) {
		add(pos, ticks + 6, (poses, out, t, age, camera, facing) -> {
			float k = Draw.easeOut(Math.min(1, age / 40)), r = 7 * k, fade = Mth.clamp(age / 8, 0, 1);
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), r * 1.2F, 0, Draw.alpha(INK, fade));
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), r * 1.1F, 0, Draw.alpha(INK, fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("night"), r * 0.9F, age * 0.3F, Draw.alpha(0xFFFFFF, 0.9F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r, age, Draw.alpha(SILVER, 0.95F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("spark_ring"), r * 1.15F, -age * 2, Draw.alpha(VIOLET, 0.8F * fade));
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r * 1.1F, 9 * t, age * 0.005F, 8, Draw.alpha(SILVER, 0.5F * fade), Draw.alpha(VIOLET, 0));
			// How near somebody has to be.
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), (float) Stair.NEAR, 0, Draw.alpha(SILVER, 0.5F * fade));
		});
		for (int i = 10; i < ticks; i += 2) {
			later(i, () -> {
				double a = RANDOM.nextDouble() * 6.28;
				MagusParticle.of(MagusParticles.STREAK, pos.add(Math.cos(a) * 9, 2 + 3 * RANDOM.nextDouble(), Math.sin(a) * 9)).speed(new Vec3(-Math.cos(a) * 0.1, -0.05, -Math.sin(a) * 0.1)).pulledTo(pos, 0.02F).tint(SILVER, VIOLET).size(0.3F, 0.05F).life(40).spawn();
			});
		}
		later(Math.max(1, ticks - 5), () -> ScreenFx.flash(pos, SILVER, 1, 40));
	}

	// ------------------------------------------------------------------ being there

	static void tick() {
		if (turnAge >= 0 && ++turnAge > turnFrom + turnFor + 24) {
			turnAge = -1;
		}
		if (!here()) {
			if (Minecraft.getInstance().level == null) {
				turnAge = -1;
			}
			return;
		}
		litBefore = lit;
		if (lighting > 0 && lit < RisenEntity.LIGHTS) {
			lit = Math.min(RisenEntity.LIGHTS, lit + (RisenEntity.LIGHTS + 1F) / lighting);
		}
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		if (RANDOM.nextInt(2) == 0) {
			MagusParticle.of(MagusParticles.WISP, eye.add(RANDOM.triangle(0, 24), RANDOM.triangle(0, 10), RANDOM.triangle(0, 24))).speed(new Vec3(0, 0.015, 0)).tint(lit > 20 ? WARM : SILVER, 0x6070B0).size(0.07F, 0.02F).life(80).spawn();
		}
	}

	static void draw(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float partial) {
		if (!here()) {
			return;
		}
		float t = Minecraft.getInstance().level.getGameTime() % 240000 + partial, on = Mth.lerp(partial, litBefore, lit), share = on / RisenEntity.LIGHTS;
		Draw.begin(camera.add(0, 100, 0), camera);
		Draw.backdrop();
		float dim = StairFx.out ? 0.25F : 1;
		int rim = Draw.mix(Draw.mix(0x05050C, 0x14163A, dim), 0x2E3A7A, share), high = Draw.mix(0x02020A, 0x0C1440, share), low = Draw.mix(0x020206, 0x121A44, share);
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR, FAR * 0.8F, -70, 0, 1, Draw.alpha(rim, 1), Draw.alpha(low, 1));
		poses.pushPose();
		poses.translate(0, -70, 0);
		Draw.tube(poses, out, MagusRenderTypes.sky("solid", false), FAR * 0.8F, 0.5F, -80, 0, 1, Draw.alpha(low, 1), Draw.alpha(0x010104, 1));
		poses.popPose();
		Draw.dome(poses, out, MagusRenderTypes.sky("solid", false), FAR, 0, 1, Draw.alpha(rim, 1), Draw.alpha(high, 1));
		for (int i = 0; i < 3; i++) {
			poses.pushPose();
			poses.translate(0, -50 + 34 * i, 0);
			Draw.tube(poses, out, MagusRenderTypes.sky("dusk_mist", false), FAR - 12 - 8 * i, (FAR - 12) * 0.9F, 60, t * (i % 2 == 0 ? 0.00016F : -0.0001F) + i, 3, Draw.alpha(Draw.mix(0x1A1840, 0x5A6CC0, share), 0.6F * dim), Draw.alpha(0x0C0C24, 0.2F));
			poses.popPose();
		}
		// The gate, a very long way back down, with everything that you know on the other side of it.
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationX(-0.14F));
		poses.translate(0, 0, FAR - 14);
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 34, 50, 0, Draw.alpha(0xFFC880, 0.5F));
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 7, 30, 0, Draw.alpha(0xFFE8C0, 0.9F));
		Draw.panel(poses, out, MagusRenderTypes.sky("glow", true), 2.4F, 24, 0, 0xFFFFFFFF);
		poses.popPose();
		stars(poses, out, t, on, dim);
	}

	private static void star(PoseStack poses, SubmitNodeCollector out, double a, double up, float size, float spin, String look, int colour) {
		poses.pushPose();
		poses.rotate(new Quaternionf().rotationY((float) a).rotateX((float) -up));
		poses.translate(0, 0, FAR - 18);
		Draw.panel(poses, out, MagusRenderTypes.sky(look, true), size, size, spin, colour);
		poses.popPose();
	}

	/** Three hundred and ten of them are up there. The other one's on a road. */
	private static void stars(PoseStack poses, SubmitNodeCollector out, float t, float on, float dim) {
		java.util.Random r = new java.util.Random(311);
		for (int i = 0; i < RisenEntity.LIGHTS; i++) {
			boolean last = i == RisenEntity.LIGHTS - 1;
			double a = last ? 2.3 : r.nextDouble() * Math.PI * 2, up = last ? -0.16 : Math.asin(r.nextDouble() * 0.95) + 0.03;
			float size = 1.6F + 2.4F * r.nextFloat() * r.nextFloat(), tint = r.nextFloat();
			float mine = Mth.clamp(on - i, 0, 1), twinkle = 0.8F + 0.2F * Mth.sin(t * 0.06F + i * 2.1F);
			if (mine <= 0) {
				if (i % 9 == 0 && dim > 0.5F) {
					star(poses, out, a, up, 1.1F, 0, "star", Draw.alpha(0x8890C0, 0.4F * twinkle));
				}
				continue;
			}
			int colour = last ? 0xFFC070 : tint < 0.3F ? 0xFFE0A8 : tint < 0.45F ? 0xFFC0C8 : tint < 0.7F ? 0xC8D8FF : 0xFFFFFF;
			float pop = 1 + 2.5F * Mth.clamp(1 - (on - i) / 14, 0, 1);
			star(poses, out, a, up, size * 3.2F * pop, 0, "glow", Draw.alpha(colour, 0.5F * mine));
			star(poses, out, a, up, size * 1.5F * pop, i * 17, "star", Draw.alpha(colour, mine * twinkle));
		}
	}
}
