package flopfleee.projectmagus.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.ArchDukeEntity;
import flopfleee.projectmagus.entity.SoulTotemEntity;
import flopfleee.projectmagus.hell.HellArena;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.later;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

/** Everything the Arch Duke and his totems do, apart from the two of them standing there. */
public final class DukeFx {
	public static final float SIZE = 2;
	private static final Identifier CHAIN = ProjectMagus.id("textures/entity/chain.png");
	private static final Identifier SOUL = ProjectMagus.id("textures/entity/soul.png");
	private static final Identifier SOUL_GLOW = ProjectMagus.id("textures/entity/soul_glow.png");
	private static final Identifier DUKE = ProjectMagus.id("textures/entity/arch_duke.png");
	private static final Identifier DUKE_GLOW = ProjectMagus.id("textures/entity/arch_duke_glow.png");
	private static final Identifier SWORD = ProjectMagus.id("textures/entity/duke_sword.png");
	private static final Identifier SWORD_GLOW = ProjectMagus.id("textures/entity/duke_sword_glow.png");
	private static final Identifier ROCK = ProjectMagus.id("textures/entity/sun_shard.png");
	private static final Identifier ROCK_GLOW = ProjectMagus.id("textures/entity/sun_shard_glow.png");
	static final int FIRE = 0xFF6A20;
	static final int HOT = 0xFFE0A0;
	static final int GHOST = 0xA8FFF0;

	private DukeFx() {
	}

	// ------------------------------------------------------------------ things other people draw as well

	/** A point on a chain that sags. */
	public static Vec3 along(Vec3 from, Vec3 to, double sag, double t) {
		return from.lerp(to, t).subtract(0, Math.sin(t * Math.PI) * sag * from.distanceTo(to) * 0.1, 0);
	}

	public static void chain(PoseStack poses, SubmitNodeCollector out, Vec3 from, Vec3 to, double sag, float age, float alpha, float size, int colour, Vec3 camera) {
		double length = from.distanceTo(to);
		int links = Mth.clamp((int) (length / (0.56 * size)), 1, 64);
		for (int i = 0; i < links; i++) {
			double t = (i + 0.5) / links;
			Vec3 at = along(from, to, sag, t);
			Vec3 way = along(from, to, sag, t + 0.02).subtract(along(from, to, sag, t - 0.02));
			poses.pushPose();
			poses.translate(at.x, at.y, at.z);
			poses.rotate(new Quaternionf().rotationTo(0, 0, 1, (float) way.x, (float) way.y, (float) way.z));
			poses.rotateDegrees(Axis.ZP, i * 90 + 6 * Mth.sin(age * 0.05F + i));
			poses.scale(size, size, size * (float) Math.max(1, length / links / (0.56 * size)));
			Draw.model(poses, out, "chain", RenderTypes.entityTranslucentEmissive(CHAIN), Draw.FULL_BRIGHT, Draw.alpha(0xD8A898, alpha), m -> {
			});
			poses.popPose();
		}
		List<Vec3> path = new java.util.ArrayList<>();
		for (int i = 0; i <= 10; i++) {
			path.add(along(from, to, sag, i / 10.0));
		}
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), path, camera, 0.4F * size, 0.4F * size, Draw.alpha(colour, 0.4F * alpha), Draw.alpha(colour, 0.4F * alpha));
	}

	/** @param reach how far its arms are out, from 0 to 1 */
	public static void soul(PoseStack poses, SubmitNodeCollector out, Vec3 at, float yaw, float age, float reach, float alpha, int colour, float size) {
		if (alpha <= 0.02F) {
			return;
		}
		Consumer<GeoModel> pose = m -> {
			m.bone("arm_left").xRot = -0.4F - 1.5F * reach - 0.12F * Mth.sin(age * 0.2F);
			m.bone("arm_right").xRot = -0.4F - 1.5F * reach + 0.12F * Mth.sin(age * 0.2F);
			m.bone("jaw").xRot = 0.25F + 0.35F * reach + 0.1F * Mth.sin(age * 0.23F);
			m.bone("body").xRot = 0.15F + 0.25F * reach;
			for (int i = 0; i < 5; i++) {
				m.bone("tatter" + i).xRot = 0.3F + Mth.sin(age * 0.18F + i * 1.3F) * 0.3F;
			}
		};
		poses.pushPose();
		poses.translate(at.x, at.y, at.z);
		poses.rotateDegrees(Axis.YP, 180 - yaw);
		poses.scale(-size, -size, size);
		Draw.model(poses, out, "soul", RenderTypes.entityTranslucentEmissive(SOUL), Draw.FULL_BRIGHT, Draw.alpha(colour, alpha), pose);
		Draw.model(poses, out, "soul", RenderTypes.eyes(SOUL_GLOW), Draw.FULL_BRIGHT, Draw.alpha(Draw.mix(0x000000, 0xFFFFFF, alpha), alpha), pose);
		poses.popPose();
	}

	private static void thrown(PoseStack poses, SubmitNodeCollector out, Vec3 at, Vec3 way, float spin, float size) {
		poses.pushPose();
		poses.translate(at.x, at.y, at.z);
		poses.rotateDegrees(Axis.YP, (float) -(Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) + 90);
		// Flat, and turning over as it goes.
		poses.rotateDegrees(Axis.YP, spin);
		poses.rotateDegrees(Axis.XP, 90);
		poses.translate(0, 1.1 * size, 0);
		poses.scale(-size, -size, size);
		poses.rotateDegrees(Axis.YP, 90);
		Consumer<GeoModel> still = m -> {
		};
		Draw.model(poses, out, "duke_sword", RenderTypes.entityCutout(SWORD), Draw.FULL_BRIGHT, -1, still);
		Draw.model(poses, out, "duke_sword", RenderTypes.eyes(SWORD_GLOW), Draw.FULL_BRIGHT, -1, still);
		poses.popPose();
	}

	/** An upright sheet of flame along X. */
	private static void sheet(PoseStack poses, SubmitNodeCollector out, float x0, float x1, float z, float tall, float age, int low, int high, String texture) {
		int steps = Math.max(1, (int) ((x1 - x0) / 1.5F));
		Draw.geometry(poses, out, MagusRenderTypes.glow(texture), (pose, vc) -> {
			for (int i = 0; i < steps; i++) {
				float a = Mth.lerp((float) i / steps, x0, x1);
				float b = Mth.lerp((i + 1F) / steps, x0, x1);
				float ha = tall * (0.75F + 0.3F * Mth.sin(a * 1.3F + age * 0.7F) + 0.18F * Mth.sin(a * 3.1F - age * 1.1F));
				float hb = tall * (0.75F + 0.3F * Mth.sin(b * 1.3F + age * 0.7F) + 0.18F * Mth.sin(b * 3.1F - age * 1.1F));
				Draw.vertex(pose, vc, a, 0, z, a * 0.4F, 1, low);
				Draw.vertex(pose, vc, b, 0, z, b * 0.4F, 1, low);
				Draw.vertex(pose, vc, b, hb, z, b * 0.4F, 0, high);
				Draw.vertex(pose, vc, a, ha, z, a * 0.4F, 0, high);
			}
		});
	}

	private static void embers(Vec3 at, int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, at.add(scatter(spread))).speed(scatter(speed).add(0, speed * 1.2, 0)).tint(HOT, 0xD02808).size(i % 3 == 0 ? 0.16F : 0.4F, 0).life(14 + RANDOM.nextInt(18)).drag(0.93F).spawn();
		}
	}

	private static void rubble(Vec3 at, int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			boolean smoke = i % 3 == 0;
			MagusParticle.of(smoke ? MagusParticles.SMOKE : MagusParticles.SHARD, at.add(RANDOM.triangle(0, spread), 0.1, RANDOM.triangle(0, spread))).solid().speed(scatter(speed).add(0, speed * (smoke ? 0.5 : 1.6), 0))
					.tint(i % 2 == 0 ? 0x2A2228 : 0x14101A).size(smoke ? 0.8F : 0.28F, smoke ? 2F : 0.2F).alpha(smoke ? 0.7F : 1).life(18 + RANDOM.nextInt(20)).gravity(smoke ? 0 : 1).drag(smoke ? 0.92F : 0.98F).spin(0.15F).spawn();
		}
	}

	private static void freed(Vec3 from, int count) {
		for (int i = 0; i < count; i++) {
			Vec3 drift = scatter(0.1).multiply(1, 0, 1);
			int late = i * 3;
			float yaw = RANDOM.nextFloat() * 360;
			add(from, 44 + late, (poses, out, t, age, camera, facing) -> {
				float k = Mth.clamp((age - late) / 44, 0, 1);
				if (k > 0) {
					soul(poses, out, drift.scale(age - late).add(0, 9 * k * k + 1.5 * k, 0), yaw + age * 3, age, 0.8F, 0.9F * Mth.sin(k * Mth.PI), GHOST, 1.2F);
				}
			});
		}
	}

	// ------------------------------------------------------------------ what he does

	static void play(int what, Vec3 pos, Vec3 more, Entity entity) {
		Vec3 middle = pos.add(0, 1.6, 0);
		int colour = entity instanceof SoulTotemEntity totem ? totem.kind().colour : FIRE;
		switch (what) {
			case ArchDukeEntity.FX_HOOK -> hook(pos);
			case ArchDukeEntity.FX_HOOKED -> {
				add(pos, 26, (poses, out, t, age, camera, facing) -> {
					for (int i = 0; i < 3; i++) {
						poses.pushPose();
						poses.translate(0, 0.35 + 0.5 * i, 0);
						Draw.tube(poses, out, MagusRenderTypes.glow("band"), 0.62F, 0.62F, 0.22F, age * (i % 2 == 0 ? 0.15F : -0.15F), 4, Draw.alpha(FIRE, 1 - t * t), Draw.alpha(HOT, 1 - t * t));
						poses.popPose();
					}
				});
				ScreenFx.shake(pos, 3, 14);
			}
			case ArchDukeEntity.FX_PYRE -> pyre(pos, (int) more.z);
			case ArchDukeEntity.FX_ROCK -> rock(pos);
			case ArchDukeEntity.FX_ROCK_LAND -> {
				ScreenFx.shake(pos, 5, 30);
				shockwave(pos, 14, 5, 2.4F, FIRE);
				flare(pos.add(0, 0.8, 0), 9, 4, HOT);
				embers(pos.add(0, 0.4, 0), 36, 0.5, 0.22);
				rubble(pos, 26, 1.2, 0.18);
				scorch(pos, 3);
			}
			case ArchDukeEntity.FX_HURL -> hurl(pos, more);
			case ArchDukeEntity.FX_CLEAVE -> cleave(pos, more);
			case ArchDukeEntity.FX_SPLIT -> split(pos, more);
			case ArchDukeEntity.FX_REEL -> add(pos, 12, (poses, out, t, age, camera, facing) -> {
				float k = Math.min(1, age / 3) * Mth.clamp((12 - age) / 6, 0, 1);
				chain(poses, out, Vec3.ZERO, more.scale(Math.max(0.05, k)), 0.1, age, 1, 0.85F, FIRE, camera);
			});
			case ArchDukeEntity.FX_WHIRL -> {
				shockwave(pos, 9, (float) ArchDukeEntity.WHIRL_REACH, 0.7F, FIRE);
				for (int i = 0; i < 40; i++) {
					double a = i * Mth.TWO_PI / 40;
					MagusParticle.of(MagusParticles.STREAK, pos.add(onRing(a, 7.5, 0.3))).speed(onRing(a + 1.57, 0.35, 0.05)).tint(HOT, FIRE).size(0.3F, 0).life(9).spawn();
				}
				ScreenFx.shake(pos, 2.5F, 24);
			}
			case ArchDukeEntity.FX_ROAR, ArchDukeEntity.FX_LAND -> {
				ScreenFx.shake(pos, 10, 70);
				ScreenFx.flash(pos, FIRE, 0.5F, 50);
				shockwave(pos, 18, 11, 4, FIRE);
				rubble(pos, 70, 3, 0.26);
				embers(pos.add(0, 0.4, 0), 70, 1.4, 0.3);
				scorch(pos, 5);
			}
			case ArchDukeEntity.FX_BREAK -> fall(pos);
			case ArchDukeEntity.FX_TORN -> {
				ScreenFx.flash(pos, GHOST, 0.75F, 60);
				ScreenFx.shake(pos, 6, 60);
				flare(middle, 16, 4, GHOST);
				add(pos.add(0, 1, 0), 26, (poses, out, t, age, camera, facing) -> {
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, more.scale(0.5).add(0, 4, 0), more), camera, 1.1F * (1 - t), 0.5F * (1 - t), Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(GHOST, 1 - t));
					soul(poses, out, more.scale(Draw.easeOut(t * 1.4F)).add(0, 4 * Mth.sin(Math.min(1, t * 1.4F) * Mth.PI), 0), 0, age, 1, 0.9F * (1 - t), GHOST, 1);
				});
				tether(entity, pos);
			}
			case ArchDukeEntity.FX_BODY_HIT -> {
				ScreenFx.flash(pos.add(more), 0xC01020, 0.5F, 20);
				ScreenFx.shake(pos.add(more), 4, 20);
				flare(pos.add(0, 1, 0), 8, 2.4F, 0xFF3020);
				embers(pos.add(0, 1, 0), 14, 0.2, 0.2);
				add(pos.add(0, 1, 0), 9, (poses, out, t, age, camera, facing) -> Draw.bolt(poses, out, Vec3.ZERO, more, camera, 0.09F * (1 - t), 2, 0xFF4030, 1 - t, (long) (age / 2)));
			}
			case ArchDukeEntity.FX_REJOIN -> {
				ScreenFx.flash(pos, GHOST, 0.5F, 24);
				shockwave(pos, 14, 6, 2, GHOST);
				flare(pos.add(0, 1, 0), 12, 3.4F, 0xFFFFFF);
				for (int i = 0; i < 40; i++) {
					Vec3 from = pos.add(0, 1, 0).add(scatter(1).normalize().scale(3));
					MagusParticle.of(MagusParticles.WISP, from).speed(pos.add(0, 1, 0).subtract(from).scale(0.12)).tint(0xFFFFFF, GHOST).size(0.3F, 0).life(9).spawn();
				}
			}
			case ArchDukeEntity.FX_SOULS -> {
				if (more.x > 0) {
					dart(pos, entity);
				} else {
					freed(pos, 6);
					ScreenFx.shake(pos, 6, 60);
				}
			}
			case ArchDukeEntity.FX_RIP -> rip(pos, entity);
			case ArchDukeEntity.FX_DEATH -> {
				ScreenFx.flash(pos, 0xFFE8C0, 0.75F, 70);
				ScreenFx.shake(pos, 13, 90);
				shockwave(pos, 30, 22, 7, FIRE);
				shockwave(pos, 20, 12, 3, GHOST);
				embers(middle.add(0, 1, 0), 150, 0.6, 0.45);
				rubble(middle, 50, 0.8, 0.3);
				freed(pos.add(0, 1, 0), 12);
			}
			case ArchDukeEntity.FX_EATEN -> {
				Vec3 mouth = pos.add(0, 1.6, 0);
				flare(mouth, 7, 1.5F + 2 * (float) more.x, colour);
				for (int i = 0; i < 16; i++) {
					Vec3 from = mouth.add(scatter(1).normalize().scale(2.6));
					MagusParticle.of(MagusParticles.STREAK, from).speed(mouth.subtract(from).scale(0.16)).tint(HOT, colour).size(0.24F, 0).life(7).spawn();
				}
			}
			case ArchDukeEntity.FX_REFUSED -> {
				Vec3 at = (entity instanceof SoulTotemEntity ? pos.add(0, 1.7, 0) : pos).add(more.scale(1.7));
				Quaternionf turn = new Quaternionf().rotationTo(0, 0, 1, (float) more.x, (float) more.y, (float) more.z);
				add(at, 10, (poses, out, t, age, camera, facing) -> {
					poses.rotate(turn);
					Draw.panel(poses, out, MagusRenderTypes.glow("hex"), 1.2F + 1.1F * t, 1.2F + 1.1F * t, 0, Draw.alpha(colour, 1 - t));
					Draw.panel(poses, out, MagusRenderTypes.glow("mandala_infernal"), 1 + 1.3F * t, 1 + 1.3F * t, age * 9, Draw.alpha(HOT, 0.8F * (1 - t)));
				});
			}
			case ArchDukeEntity.FX_CRACKED -> {
				ScreenFx.shake(pos, 4, 30);
				rubble(middle, 24, 1, 0.2);
				flare(middle, 9, 3, colour);
			}
			case ArchDukeEntity.FX_SHATTER -> {
				ScreenFx.shake(pos, 8, 60);
				ScreenFx.flash(pos, colour, 0.5F, 40);
				shockwave(pos, 20, 9, 4, colour);
				flare(middle.add(0, 0.6, 0), 14, 6, 0xFFFFFF);
				rubble(middle, 60, 1, 0.3);
				embers(middle, 50, 0.8, 0.25);
				freed(pos.add(0, 1, 0), 5);
			}
			case ArchDukeEntity.FX_CUT -> {
				ScreenFx.shake(pos, 6, 50);
				shockwave(pos, 14, 6, 2, HOT);
				flare(middle, 10, 4, HOT);
				embers(middle, 50, 0.5, 0.3);
			}
			case ArchDukeEntity.FX_STOLEN -> {
				Vec3 from = pos.add(more);
				for (int i = 0; i < 4; i++) {
					MagusParticle.of(MagusParticles.WISP, from.add(scatter(0.2))).speed(pos.add(0, 1.8, 0).subtract(from).scale(0.06)).tint(0x9AC8FF, colour).size(0.26F, 0.05F).life(17).spawn();
				}
			}
			case ArchDukeEntity.FX_KNEEL -> {
				ScreenFx.shake(pos, 5, 40);
				shockwave(pos, 12, 5, 1, HOT);
				rubble(pos, 20, 1.4, 0.14);
				embers(middle, 40, 0.4, 0.2);
			}
			case ArchDukeEntity.FX_SHADE -> shade(pos, more);
			case ArchDukeEntity.FX_HEART -> {
				ScreenFx.flash(pos, 0x000000, 0.7F, 60);
				ScreenFx.shake(pos, 8, 60);
				for (int i = 0; i < 3; i++) {
					later(1 + i * 7, () -> {
						shockwave(pos, 16, 10, 3, 0xC01020);
						flare(pos.add(0, 4.3, 0), 9, 5, FIRE);
					});
				}
			}
			case ArchDukeEntity.FX_STEP -> {
				ScreenFx.shake(pos, 1.1F, 18);
				rubble(pos, 5, 0.6, 0.05);
				embers(pos, 4, 0.5, 0.04);
			}
			default -> {
			}
		}
	}

	private static void scorch(Vec3 pos, float radius) {
		add(pos, 90, (poses, out, t, age, camera, facing) -> {
			poses.translate(0, 0.03, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), radius, 0, Draw.alpha(0x0A0404, 0.8F * (1 - t)));
			Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), radius * 1.05F, 0, Draw.alpha(FIRE, 0.9F * (1 - t) * (1 - t)));
		});
	}

	private static void hook(Vec3 pos) {
		int tell = ArchDukeEntity.HOOK_TELL;
		float radius = (float) ArchDukeEntity.HOOK_RADIUS;
		add(pos, tell + 16, (poses, out, t, age, camera, facing) -> {
			float warn = Math.min(1, age / tell);
			float over = Mth.clamp((age - tell) / 16, 0, 1);
			poses.pushPose();
			poses.translate(0, 0.07, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * 1.5F * warn, 0, Draw.alpha(0x100204, 0.85F * (1 - over)));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_infernal"), radius * 1.1F, age * 6, Draw.alpha(FIRE, 0.9F * warn * (1 - over)));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * (2 - warn), 0, Draw.alpha(HOT, 0.9F * (1 - over)));
			poses.popPose();
			if (age > tell - 2) {
				float up = Mth.sin(Mth.clamp((age - tell + 2) / 18, 0, 1) * Mth.PI);
				for (int i = 0; i < 4; i++) {
					Vec3 root = onRing(i * Mth.HALF_PI + 0.5, 1.1, -0.4);
					Vec3 tip = onRing(i * Mth.HALF_PI + 1.4, 0.35, 3.6 * up);
					chain(poses, out, root, tip, -0.8, age, up, 0.5F, FIRE, camera);
				}
			}
		});
		later(tell, () -> {
			rubble(pos, 12, 0.7, 0.14);
			embers(pos, 14, 0.5, 0.16);
			ScreenFx.shake(pos, 2, 16);
		});
	}

	private static void pyre(Vec3 pos, int way) {
		int tell = ArchDukeEntity.PYRE_TELL;
		float gap = (float) ArchDukeEntity.PYRE_GAP;
		float tall = (float) ArchDukeEntity.PYRE_HEIGHT;
		double cx = HellArena.CENTRE.x - pos.x;
		int life = tell + (int) (42 / ArchDukeEntity.PYRE_SPEED);
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float z = (float) (way * ArchDukeEntity.PYRE_SPEED * Math.max(0, age - tell));
			float here = (float) HellArena.CENTRE.z;
			double wz = pos.z + z - here;
			float half = (float) Math.sqrt(Math.max(1, HellArena.RADIUS * HellArena.RADIUS - wz * wz));
			float rise = Mth.clamp((age - tell + 7) / 7, 0, 1) * Mth.clamp((life - age) / 8, 0, 1);
			float from = (float) cx - half;
			float to = (float) cx + half;
			// Where it won't be.
			float lane = Math.min(1, age / 8) * Mth.clamp((life - age) / 20, 0, 1);
			poses.pushPose();
			poses.translate(0, 0.06, way * 20);
			poses.scale(gap / 20F, 1, 1);
			Draw.disc(poses, out, MagusRenderTypes.glow("fade_up"), 20, way > 0 ? 180 : 0, Draw.alpha(HOT, 0.35F * lane));
			poses.popPose();
			for (int s = -1; s <= 1; s += 2) {
				poses.pushPose();
				poses.translate(s * gap, 0, z);
				Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 0.16F, 0.1F, tall * 1.3F * Math.max(lane * 0.5F, rise), 0, 1, Draw.alpha(0xFFFFFF, lane), Draw.alpha(HOT, 0));
				poses.popPose();
			}
			for (int side = 0; side < 2; side++) {
				float a = side == 0 ? Math.min(from, -gap) : gap;
				float b = side == 0 ? -gap : Math.max(to, gap);
				if (b - a < 0.3F) {
					continue;
				}
				if (rise <= 0) {
					sheet(poses, out, a, b, z, 0.5F * Math.min(1, age / tell), age, Draw.alpha(FIRE, 0.8F), Draw.alpha(FIRE, 0), "fade_up");
					continue;
				}
				for (int k = 0; k < 4; k++) {
					float back = -way * k * 0.45F;
					sheet(poses, out, a, b, z + back, tall * rise * (1 - 0.16F * k), age + k * 9, Draw.alpha(k == 0 ? HOT : k < 3 ? FIRE : 0xB01808, 0.9F - 0.15F * k), Draw.alpha(k == 0 ? FIRE : 0x901008, 0.12F), k % 2 == 0 ? "curtain" : "fade_up");
				}
			}
		});
		for (int i = tell; i < life - 4; i += 2) {
			double z = pos.z + way * ArchDukeEntity.PYRE_SPEED * (i - tell);
			later(i, () -> {
				double half = Math.sqrt(Math.max(1, HellArena.RADIUS * HellArena.RADIUS - (z - HellArena.CENTRE.z) * (z - HellArena.CENTRE.z)));
				for (int k = 0; k < 12; k++) {
					double x = HellArena.CENTRE.x + (RANDOM.nextFloat() * 2 - 1) * half;
					if (Math.abs(x - pos.x) > gap) {
						MagusParticle.of(k % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, new Vec3(x, pos.y + RANDOM.nextFloat() * tall, z)).speed(new Vec3(0, 0.08 + RANDOM.nextFloat() * 0.14, way * 0.12)).tint(HOT, 0xD02808).size(k % 3 == 0 ? 0.16F : 0.6F, 0).life(12 + RANDOM.nextInt(12)).spawn();
					}
				}
				Entity me = Minecraft.getInstance().player;
				ScreenFx.shake(new Vec3(me == null ? pos.x : me.getX(), pos.y, z), 1.6F, 14);
			});
		}
	}

	private static void rock(Vec3 pos) {
		int fall = ArchDukeEntity.ROCK_FALL;
		float radius = (float) ArchDukeEntity.ROCK_RADIUS;
		Vec3 slant = onRing(RANDOM.nextFloat() * Mth.TWO_PI, 9, 26);
		float turn = RANDOM.nextFloat() * 360;
		add(pos, fall, (poses, out, t, age, camera, facing) -> {
			poses.pushPose();
			poses.translate(0, 0.07, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * 1.2F * t, 0, Draw.alpha(0x180402, 0.6F));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius, 0, Draw.alpha(FIRE, 0.95F));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * (1.9F - 0.9F * t), 0, Draw.alpha(HOT, t));
			poses.popPose();
			Vec3 at = slant.scale(1 - t);
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(at, at.add(slant.scale(0.16)), at.add(slant.scale(0.36))), camera, 1.3F, 0.1F, Draw.alpha(HOT, 0.95F), Draw.alpha(0xC02008, 0));
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, at, 2.6F, 0, Draw.alpha(FIRE, 0.85F));
			poses.translate(at.x, at.y, at.z);
			poses.rotateDegrees(Axis.YP, turn + age * 11);
			poses.rotateDegrees(Axis.XP, age * 17);
			poses.scale(-0.85F, -0.85F, 0.85F);
			Consumer<GeoModel> still = m -> {
			};
			Draw.model(poses, out, "sun_shard", RenderTypes.entityCutout(ROCK), Draw.FULL_BRIGHT, -1, still);
			Draw.model(poses, out, "sun_shard", RenderTypes.eyes(ROCK_GLOW), Draw.FULL_BRIGHT, -1, still);
		});
	}

	private static void hurl(Vec3 pos, Vec3 way) {
		int life = (int) (ArchDukeEntity.HURL_LENGTH / ArchDukeEntity.HURL_SPEED);
		boolean below = FxWorld.RANDOM != null && HellScene.here();
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			Vec3 at = way.scale(age * ArchDukeEntity.HURL_SPEED);
			double floor = HellArena.FLOOR + 0.9 - pos.y;
			Vec3 on = below && at.y < floor ? new Vec3(at.x, floor, at.z) : at;
			Vec3 tail = way.scale(Math.max(0, age * ArchDukeEntity.HURL_SPEED - 7));
			tail = below && tail.y < floor ? new Vec3(tail.x, floor, tail.z) : tail;
			thrown(poses, out, on, way, age * 47, SIZE);
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(on, tail), camera, 1.5F, 0.3F, Draw.alpha(FIRE, 0.8F), Draw.alpha(0xB01808, 0));
			poses.translate(on.x, on.y, on.z);
			Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), 2.6F, -age * 47, Draw.alpha(HOT, 0.75F));
			Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), 2.6F, -age * 47 + 180, Draw.alpha(FIRE, 0.75F));
		});
	}

	private static void cleave(Vec3 pos, Vec3 way) {
		float scale = (float) way.length();
		Vec3 dir = way.normalize();
		float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG);
		int colour = scale < 0.9F ? 0x8A3050 : FIRE;
		float reach = (float) ArchDukeEntity.CLEAVE_REACH;
		add(pos.add(0, 1.6, 0), 9, (poses, out, t, age, camera, facing) -> {
			float fade = 1 - t * t;
			poses.rotateDegrees(Axis.YP, -yaw);
			poses.rotateDegrees(Axis.XP, 9);
			for (int i = 0; i < 4; i++) {
				poses.pushPose();
				poses.translate(0, 0.12 * i - 0.18, 0);
				float turn = 70 - 130 * Draw.easeOut(Math.min(1, t * 1.8F)) + i * 7;
				Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), reach * (1.02F - 0.05F * i), turn, Draw.alpha(i == 1 ? 0xFFF0D0 : colour, (i == 1 ? 1 : 0.75F) * fade));
				poses.popPose();
			}
		});
		ScreenFx.shake(pos, 3.5F * scale, 26);
		for (int i = 0; i < 26 * scale; i++) {
			double a = (yaw + RANDOM.triangle(0, 80)) * Mth.DEG_TO_RAD;
			MagusParticle.of(MagusParticles.STREAK, pos.add(onRing(a, 3 + RANDOM.nextFloat() * 3, 1.5 + RANDOM.nextFloat() * 0.6))).speed(onRing(a - 1.3, 0.4, 0.02)).tint(HOT, colour).size(0.3F, 0).life(8 + RANDOM.nextInt(6)).spawn();
		}
	}

	private static void split(Vec3 pos, Vec3 way) {
		float scale = (float) way.length();
		Vec3 dir = way.normalize();
		float length = (float) ArchDukeEntity.SPLIT_LENGTH;
		int colour = scale < 0.9F ? 0x8A3050 : FIRE;
		float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG);
		ScreenFx.shake(pos, 8 * scale, 40);
		add(pos, 46, (poses, out, t, age, camera, facing) -> {
			float run = Math.min(1, age / 6);
			poses.pushPose();
			poses.translate(0, 0.08, 0);
			poses.rotateDegrees(Axis.YP, -yaw);
			poses.translate(length * run / 2, 0, 0);
			poses.scale(length * run / 2, 1, 1.5F);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), 1.1F, 0, Draw.alpha(0x080202, 0.9F * (1 - t)));
			Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), 1, 0, Draw.alpha(HOT, (1 - t) * (1 - t)));
			poses.popPose();
			for (int i = 0; i < 9; i++) {
				float on = (i + 0.7F) / 9;
				float k = Mth.clamp((age - on * 6) / 15, 0, 1);
				if (k <= 0 || k >= 1) {
					continue;
				}
				poses.pushPose();
				poses.translate(dir.x * length * on, 0, dir.z * length * on);
				float tall = 3.4F * scale * Mth.sin(k * Mth.PI);
				Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.9F, 1.3F, tall, age * 0.2F + i, 3, Draw.alpha(0xFF8A30, 1 - k), Draw.alpha(colour, 0.3F * (1 - k)));
				Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 1.1F, 1.5F, tall * 0.8F, age * 0.1F + i, 3, Draw.alpha(colour, 1 - k), Draw.alpha(0xC01808, 0));
				Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 0.5F, 0.7F, tall * 1.3F, -age * 0.2F, 2, Draw.alpha(HOT, 0.8F * (1 - k)), Draw.alpha(colour, 0));
				poses.popPose();
			}
		});
		for (int i = 1; i < 9; i++) {
			Vec3 at = pos.add(dir.scale(length * i / 9));
			later(1 + i * 6 / 9, () -> {
				rubble(at, 7, 0.6, 0.16);
				embers(at, 7, 0.4, 0.2);
			});
		}
	}

	/** The middle of the arena lets go, and then the rest of it between the islands. */
	private static void fall(Vec3 pos) {
		ScreenFx.shake(pos, 15, 160);
		ScreenFx.flash(pos, FIRE, 0.7F, 90);
		shockwave(pos, 40, 30, 9, FIRE);
		for (int i = 0; i < 20; i++) {
			int now = i;
			later(1 + i * 2, () -> {
				double out = HellArena.RADIUS * (now + 1) / 20;
				ScreenFx.shake(pos, 5, 90);
				for (int k = 0; k < 5; k++) {
					Vec3 at = pos.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, out, -0.5));
					rubble(at, 8, 1.6, 0.12);
					embers(at.subtract(0, 2, 0), 7, 1.2, 0.3);
				}
			});
		}
		add(pos.subtract(0, 2, 0), 70, (poses, out, t, age, camera, facing) -> Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 27 * Draw.easeOut(t), 28 * Draw.easeOut(t), 12 * (1 - t), 0, 9, Draw.alpha(FIRE, 0.7F * (1 - t)), Draw.alpha(0x901008, 0)));
	}

	/** So they can find their way back to themselves. */
	private static void tether(Entity soul, Vec3 body) {
		if (soul == null) {
			return;
		}
		int[] over = {0};
		add(body, ArchDukeEntity.Act.TEAR.ticks - ArchDukeEntity.TEAR_AT, (poses, out, t, age, camera, facing) -> {
			if (over[0] > 0) {
				return;
			}
			Vec3 to = soul.position().subtract(body);
			if (soul.isRemoved() || age > 8 && to.length() < 2.2 || !HellScene.torn(body)) {
				over[0] = age > 8 ? 1 : 0;
				if (over[0] > 0) {
					return;
				}
			}
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(new Vec3(0, 1, 0), to.scale(0.5).add(0, 1.6 + 0.4 * Mth.sin(age * 0.1F), 0), to.add(0, 0.9, 0)), camera, 0.3F, 0.14F, Draw.alpha(GHOST, 0.75F), Draw.alpha(GHOST, 0.5F));
			Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 0.9F, 0.7F, 16, age * 0.05F, 3, Draw.alpha(GHOST, 0.7F), Draw.alpha(GHOST, 0));
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_soul"), 2, age, Draw.alpha(GHOST, 0.9F));
		});
	}

	/** One of the freed ones, going for him. */
	private static void dart(Vec3 pos, Entity from) {
		if (from == null) {
			return;
		}
		Vec3 start = from.position().add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, 4, 5)).subtract(pos);
		Vec3 end = new Vec3(0, 3.8, 0);
		float yaw = (float) (Mth.atan2(end.z - start.z, end.x - start.x) * Mth.RAD_TO_DEG) - 90;
		add(pos, 14, (poses, out, t, age, camera, facing) -> {
			float k = t * t;
			Vec3 at = start.lerp(end, k);
			soul(poses, out, at, yaw, age, 1, 0.9F, GHOST, 1);
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(at, start.lerp(end, Math.max(0, k - 0.35))), camera, 0.5F, 0.05F, Draw.alpha(GHOST, 0.9F), Draw.alpha(GHOST, 0));
		});
		later(13, () -> {
			flare(pos.add(end), 7, 2, GHOST);
			ScreenFx.shake(pos, 1.2F, 20);
		});
	}

	/** Hand over hand, out of his ribs and into theirs. */
	private static void rip(Vec3 pos, Entity by) {
		Vec3 heart = new Vec3(0, 3.5, 0);
		add(pos, ArchDukeEntity.Act.RIPPED.ticks, (poses, out, t, age, camera, facing) -> {
			Vec3 hand = (by == null ? pos : by.position()).subtract(pos).add(0, 1.25, 0);
			float pull = Mth.clamp((age - 6) / (ArchDukeEntity.RIP_AT - 6), 0, 1);
			float after = Mth.clamp((age - ArchDukeEntity.RIP_AT) / 34, 0, 1);
			Vec3 at = heart.lerp(hand, pull * pull);
			float beat = 1 + 0.35F * Math.max(0, Mth.sin(age * 0.55F));
			if (after <= 0) {
				for (int i = 0; i < 6; i++) {
					double a = i + age * 0.09;
					Vec3 bow = heart.lerp(at, 0.5).add(onRing(a, 0.8 * (1 - pull), 0.5 * Math.sin(a * 2)));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(heart, bow, at), camera, 0.3F, 0.16F, Draw.alpha(FIRE, 0.95F), Draw.alpha(HOT, 0.95F));
				}
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, at, 1.6F * beat * (1 - after), 0, Draw.alpha(FIRE, 1));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 1.3F * beat * (1 - after), age * 4, Draw.alpha(0xFFFFFF, 1));
			if (after > 0) {
				// It goes in.
				poses.translate(hand.x, hand.y - 1.2, hand.z);
				Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 1.5F * (1 - after) + 0.5F, 0.7F, 4.5F * (1 - after), age * 0.3F, 4, Draw.alpha(FIRE, 1 - after), Draw.alpha(0xC01020, 0));
				Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, new Vec3(0, 1.2, 0), 0.4F + 3.4F * (1 - after), 0, Draw.alpha(HOT, after < 1 ? 0.9F : 0));
			}
		});
		for (int i = 0; i < 9; i++) {
			later(4 + i * 5, () -> {
				ScreenFx.shake(pos, 3, 30);
				embers(pos.add(heart), 12, 0.2, 0.2);
			});
		}
	}

	/** The one that came with somebody else's pact. */
	private static void shade(Vec3 pos, Vec3 way) {
		int kind = (int) Math.round(way.length());
		ArchDukeEntity.Act act = kind == 2 ? ArchDukeEntity.Act.GUILLOTINE : kind == 3 ? ArchDukeEntity.Act.HURL : ArchDukeEntity.Act.CLEAVE;
		int strikes = kind == 2 ? ArchDukeEntity.SPLIT_AT : kind == 3 ? ArchDukeEntity.HURL_AT : ArchDukeEntity.CLEAVE_AT;
		float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
		add(pos, 28, (poses, out, t, age, camera, facing) -> {
			float[] pose = DukePose.of(act, age, strikes - 13 + age, false, 0);
			float there = Math.min(1, age / 5) * Mth.clamp((28 - age) / 9, 0, 1);
			Consumer<GeoModel> mould = m -> DukePose.mould(m, pose, age, 0, 0, true);
			poses.rotateDegrees(Axis.YP, 180 - yaw);
			poses.scale(-SIZE, -SIZE, SIZE);
			Draw.model(poses, out, "arch_duke", RenderTypes.entityTranslucent(DUKE), Draw.FULL_BRIGHT, Draw.alpha(0x9A3850, 0.8F * there), mould);
			Draw.model(poses, out, "arch_duke", RenderTypes.eyes(DUKE_GLOW), Draw.FULL_BRIGHT, Draw.alpha(Draw.mix(0, 0xC04068, there), there), mould);
		});
		for (int i = 0; i < 26; i++) {
			MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.5)).add(0, RANDOM.nextFloat() * 4, 0)).solid().speed(scatter(0.04)).tint(0x14060C).size(0.7F, 1.5F).alpha(0.7F).life(16).spin(0.05F).spawn();
		}
	}
}
