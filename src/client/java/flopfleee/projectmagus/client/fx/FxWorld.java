package flopfleee.projectmagus.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.client.render.MagusRenderers;
import flopfleee.projectmagus.entity.AegisEntity;
import flopfleee.projectmagus.entity.BladeEntity;
import flopfleee.projectmagus.entity.ConjuredEntity;
import flopfleee.projectmagus.entity.CrescentEntity;
import flopfleee.projectmagus.entity.DragonEntity;
import flopfleee.projectmagus.entity.FistEntity;
import flopfleee.projectmagus.entity.FrostEntity;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.GraveEntity;
import flopfleee.projectmagus.entity.PillarEntity;
import flopfleee.projectmagus.entity.RavenEntity;
import flopfleee.projectmagus.entity.RiftEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.entity.SoulEntity;
import flopfleee.projectmagus.entity.SpearEntity;
import flopfleee.projectmagus.entity.StasisEntity;
import flopfleee.projectmagus.entity.StormEntity;
import flopfleee.projectmagus.entity.VoidStarEntity;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Strikes;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Short-lived effects that aren't entities: shockwaves, slashes, bursts, and the particles spells shed as they move. */
public final class FxWorld {
	/** Draws one effect. {@code t} runs from 0 to 1 over its life. */
	interface Painter {
		void paint(PoseStack poses, SubmitNodeCollector out, float t, float age, Vec3 camera, Quaternionf facing);
	}

	private static final class Effect {
		final Vec3 pos;
		final int life;
		final Painter painter;
		int age;

		Effect(Vec3 pos, int life, Painter painter) {
			this.pos = pos;
			this.life = life;
			this.painter = painter;
		}
	}

	private static final List<Effect> EFFECTS = new ArrayList<>();
	private static final List<Delayed> DELAYED = new ArrayList<>();
	static final RandomSource RANDOM = RandomSource.create();
	/** Mages who are currently a flock of ravens, and when that was last true. */
	private static final Map<Integer, Long> FLOCKS = new HashMap<>();
	private static final int BONE = 0xE4DCC0;

	private FxWorld() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.level == null || !minecraft.isPaused()) {
				Firmament.tick(minecraft.level != null);
			}
			if (minecraft.level == null) {
				EFFECTS.clear();
				DELAYED.clear();
				FLOCKS.clear();
				return;
			}
			if (!minecraft.isPaused()) {
				ScreenFx.tick();
				HellScene.tick();
				HeavenScene.tick();
				KilnFx.tick();
				GloamFx.tick();
				CrossFx.tick();
				HourFx.tick();
				StairFx.tick();
				HellFx.tick();
				List<Delayed> due = DELAYED.stream().filter(delayed -> --delayed.ticks <= 0).toList();
				DELAYED.removeAll(due);
				due.forEach(delayed -> delayed.action.run());
				EFFECTS.removeIf(effect -> ++effect.age >= effect.life);
			}
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Vec3 camera = context.levelState().cameraRenderState.pos;
			Quaternionf facing = new Quaternionf(context.levelState().cameraRenderState.orientation);
			float partial = context.levelState().worldPartialTicks;
			PoseStack poses = context.poseStack();
			HellScene.draw(poses, context.submitNodeCollector(), camera, facing, partial);
			HeavenScene.draw(poses, context.submitNodeCollector(), camera, facing, partial);
			KilnFx.draw(poses, context.submitNodeCollector(), camera, facing, partial);
			GloamFx.draw(poses, context.submitNodeCollector(), camera, facing, partial);
			CrossFx.draw(poses, context.submitNodeCollector(), camera, facing, partial);
			HourFx.draw(poses, context.submitNodeCollector(), camera, facing, partial);
			StairFx.draw(poses, context.submitNodeCollector(), camera, facing, partial);
			for (Effect effect : EFFECTS) {
				float age = effect.age + partial;
				Draw.begin(effect.pos.add(0, 0.2, 0), camera);
				poses.pushPose();
				poses.translate(effect.pos.x - camera.x, effect.pos.y - camera.y, effect.pos.z - camera.z);
				effect.painter.paint(poses, context.submitNodeCollector(), Mth.clamp(age / effect.life, 0, 1), age, camera.subtract(effect.pos), facing);
				poses.popPose();
			}
		});
		MagicEntity.clientTicker = FxWorld::shed;
	}

	/** Hides someone's body until next tick, because something else is being drawn in its place. */
	static void hide(Entity entity) {
		FLOCKS.put(entity.getId(), entity.level().getGameTime());
	}

	/** Whether someone's body should be hidden: they are birds, a statue or a shadow at the moment. */
	public static boolean isFlock(Entity entity) {
		Long seen = FLOCKS.get(entity.getId());
		return seen != null && entity.level().getGameTime() - seen <= 1;
	}

	/** Runs something a few ticks from now. Never do this from a painter: effects can't be added while they are being drawn. */
	static void later(int ticks, Runnable action) {
		DELAYED.add(new Delayed(ticks, action));
	}

	private static final class Delayed {
		int ticks;
		final Runnable action;

		Delayed(int ticks, Runnable action) {
			this.ticks = ticks;
			this.action = action;
		}
	}

	static void add(Vec3 pos, int life, Painter painter) {
		EFFECTS.add(new Effect(pos, life, painter));
	}

	static Vec3 scatter(double amount) {
		return new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian()).scale(amount);
	}

	static Vec3 onRing(double angle, double radius, double y) {
		return new Vec3(Math.cos(angle) * radius, y, Math.sin(angle) * radius);
	}

	static void shockwave(Vec3 pos, int life, float radius, float height, int colour) {
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float r = radius * Draw.easeOut(t);
			float fade = (1 - t) * (1 - t);
			poses.translate(0, 0.08, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r, 0, Draw.alpha(colour, fade));
			if (height > 0) {
				Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), r * 0.82F, r * 0.95F, height * (1 - t * 0.5F), 0, 5, Draw.alpha(colour, 0.7F * fade), Draw.alpha(colour, 0));
			}
		});
	}

	/** A ring that opens at right angles to a direction, like air breaking in front of a kick. */
	static void blastRing(Vec3 pos, Vec3 dir, int life, float radius, int colour) {
		float yaw = (float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG);
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			poses.rotateDegrees(Axis.YP, yaw);
			poses.rotateDegrees(Axis.XP, -pitch);
			float r = radius * Draw.easeOut(t);
			Draw.panel(poses, out, MagusRenderTypes.glow("ring"), r, r, 0, Draw.alpha(colour, 1 - t));
		});
	}

	static void flare(Vec3 pos, int life, float radius, int colour) {
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, radius * (0.7F + 0.5F * Draw.easeOut(t)), 0, Draw.alpha(colour, 1 - t));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, Vec3.ZERO, radius * 1.3F * (1 - t * 0.6F), 20, Draw.alpha(0xFFFFFF, (1 - t) * (1 - t)));
		});
	}

	// ------------------------------------------------------------------ one-off effects

	public static void play(MagusNetworking.Effect fx) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return;
		}
		Vec3 pos = fx.pos();
		Vec3 dir = fx.dir();
		Entity entity = fx.entity() < 0 ? null : minecraft.level.getEntity(fx.entity());
		switch (fx.kind()) {
			case HELL -> HellFx.play((int) fx.power(), pos, dir, entity);
			case HOLY -> HolyFx.play((int) fx.power(), pos, dir, entity);
			case GOD -> GodFx.play((int) fx.power(), pos, dir, entity);
			case GLOAM -> GloamFx.play((int) fx.power(), pos, dir, entity);
			case CROSSING -> CrossFx.play((int) fx.power(), pos, dir, entity);
			case HOUR -> HourFx.play((int) fx.power(), pos, dir, entity);
			case STAIR -> StairFx.play((int) fx.power(), pos, dir, entity);
			case KILN -> KilnFx.play((int) fx.power(), pos, dir, entity);
			case MICHAEL -> MichaelFx.play((int) fx.power(), pos, dir, entity);
			case DUKE -> DukeFx.play((int) fx.power(), pos, dir, entity);
			case SOUL_RELEASE -> {
				for (int i = 0; i < 6; i++) {
					MagusParticle.of(MagusParticles.WISP, pos).speed(dir.scale(0.2).add(scatter(0.05))).tint(0x9DFBE6, 0x1FA8B8).size(0.18F, 0).life(12).spawn();
				}
			}
			case SOUL_BURST -> {
				flare(pos, 7, 1.0F, Spell.SOUL_SWARM.colour);
				for (int i = 0; i < 18; i++) {
					MagusParticle.of(MagusParticles.WISP, pos).speed(scatter(0.11).add(0, 0.04, 0)).tint(0xA8FFE9, 0x1FA8B8).size(0.24F, 0).life(12 + RANDOM.nextInt(12)).spawn();
				}
				ScreenFx.shake(pos, 0.35F, 10);
			}
			case WALL_SLAM -> {
				Vec3 along = dir.cross(new Vec3(0, 1, 0));
				for (int i = 0; i < 46; i++) {
					Vec3 at = pos.add(along.scale(RANDOM.triangle(0, 3))).add(0, 0.1, 0);
					MagusParticle.of(MagusParticles.SMOKE, at).solid().speed(scatter(0.05).add(0, 0.05 + RANDOM.nextFloat() * 0.07, 0)).tint(0x6B6455).size(0.45F, 0.9F).alpha(0.55F).life(18 + RANDOM.nextInt(12)).spin(0.05F).spawn();
				}
				for (int i = 0; i < 26; i++) {
					Vec3 at = pos.add(along.scale(RANDOM.triangle(0, 3))).add(0, 0.2, 0);
					bone(at, scatter(0.08).add(0, 0.28 + RANDOM.nextFloat() * 0.18, 0));
				}
				shockwave(pos, 9, 4.2F, 0.6F, 0x9BE85C);
				ScreenFx.shake(pos, 1.5F, 18);
			}
			case WALL_BITE -> {
				if (entity instanceof SkullWallEntity wall) {
					MagusRenderers.SkullWallRenderer.bite(wall, pos);
				}
				for (int i = 0; i < 14; i++) {
					// The soul is torn apart and sucked in behind the teeth.
					MagusParticle.of(MagusParticles.WISP, pos.add(dir.scale(0.7)).add(scatter(0.3))).speed(scatter(0.07)).pulledTo(pos.add(dir.scale(-0.2)), 0.045F).tint(0x9DFBE6, 0x7CD84A).size(0.22F, 0.02F).life(12).spawn();
				}
				for (int i = 0; i < 4; i++) {
					bone(pos.add(dir.scale(0.4)), dir.scale(0.12).add(scatter(0.07)).add(0, 0.12, 0));
				}
				flare(pos.add(dir.scale(0.3)), 5, 0.8F, 0x9BE85C);
				ScreenFx.shake(pos, 0.3F, 9);
			}
			case WALL_SHATTER -> {
				for (int i = 0; i < 60; i++) {
					Vec3 at = pos.add(dir.cross(new Vec3(0, 1, 0)).scale(RANDOM.triangle(0, 2.9))).add(0, RANDOM.nextFloat() * 3, 0);
					bone(at, dir.scale(-0.1).add(scatter(0.13)).add(0, 0.1, 0));
				}
				ScreenFx.shake(pos, 1.4F, 18);
				if (entity != null) {
					MagusRenderers.SkullWallRenderer.forget(entity.getId());
				}
			}
			case STORM_LEAP -> {
				shockwave(pos, 11, 4.5F, 1.3F, Spell.SKYBREAKER.colour);
				for (int i = 0; i < 34; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 0.4, 0.1))).solid().speed(onRing(a, 0.2 + RANDOM.nextFloat() * 0.12, 0.03)).tint(0x8C95A8).size(0.4F, 1.0F).alpha(0.6F).life(16 + RANDOM.nextInt(10)).drag(0.86F).spin(0.06F).spawn();
				}
				for (int i = 0; i < 20; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(scatter(0.3))).speed(scatter(0.07).add(0, 0.5 + RANDOM.nextFloat() * 0.5, 0)).tint(0xFFFFFF, Spell.SKYBREAKER.colour).size(0.12F, 0).life(14).spawn();
				}
				ScreenFx.shake(pos, 1.8F, 16);
			}
			case STORM_IMPACT -> {
				minecraft.level.setSkyFlashTime(3);
				ScreenFx.flash(pos, 0xE6F0FF, 0.55F, 40);
				ScreenFx.shake(pos, 4.5F, 40);
				shockwave(pos, 14, 6.5F, 2.2F, 0xCFE2FF);
				shockwave(pos, 20, 4.2F, 0, Spell.SKYBREAKER.colour);
				flare(pos.add(0, 0.6, 0), 8, 3.6F, 0xCFE2FF);
				for (int i = 0; i < 60; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SPARK, pos.add(0, 0.2, 0)).speed(onRing(a, 0.2 + RANDOM.nextFloat() * 0.45, 0.2 + RANDOM.nextFloat() * 0.4)).tint(0xFFFFFF, Spell.SKYBREAKER.colour).size(0.15F, 0).life(14 + RANDOM.nextInt(16)).gravity(1.1F).bounce().spawn();
				}
				for (int i = 0; i < 26; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 0.6, 0.1))).solid().speed(onRing(a, 0.16, 0.06)).tint(0x39404F).size(0.6F, 1.5F).alpha(0.7F).life(26 + RANDOM.nextInt(12)).drag(0.88F).spin(0.04F).spawn();
				}
				// Scorch lines crackle across the floor for a moment.
				long seed = RANDOM.nextLong();
				add(pos, 16, (poses, out, t, age, camera, facing) -> {
					RandomSource random = RandomSource.create(seed + (long) (age / 2));
					for (int i = 0; i < 7; i++) {
						double a = i * Mth.TWO_PI / 7 + random.triangle(0, 0.4);
						Draw.bolt(poses, out, new Vec3(0, 0.12, 0), onRing(a, 2 + random.nextFloat() * 2, 0.1), camera, 0.05F * (1 - t), 2, Spell.SKYBREAKER.colour, 1 - t, seed + i + (long) (age / 2));
					}
				});
			}
			case AEGIS_ABSORB -> {
				minecraft.level.setSkyFlashTime(2);
				ScreenFx.flash(pos, 0xFFE9B0, 0.45F, 32);
				ScreenFx.shake(pos, 3.4F, 32);
				add(pos.add(0, 0.25, 0), 13, (poses, out, t, age, camera, facing) -> {
					float r = 6.2F * Draw.easeOut(t);
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r, 0, Draw.alpha(0xFFE2A0, (1 - t)));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), r * 0.7F, 0, Draw.alpha(0x9CC8FF, (1 - t)));
				});
				for (int i = 0; i < 70; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					// Sparks pour off the rim, then curl back into the shield.
					MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, 1.6 + RANDOM.nextFloat(), 0.2))).speed(onRing(a, 0.14 + RANDOM.nextFloat() * 0.22, 0.12 + RANDOM.nextFloat() * 0.14)).pulledTo(pos, 0.03F).tint(0xFFFFFF, i % 3 == 0 ? 0x86B9FF : Spell.ZENITH_AEGIS.colour).size(0.15F, 0).life(16 + RANDOM.nextInt(14)).spawn();
				}
				if (entity != null) {
					shockwave(entity.position(), 12, 4.0F, 0.5F, Spell.ZENITH_AEGIS.colour);
				}
			}
			case RIFT_FLASH -> {
				flare(pos, 6, 2.0F * fx.power(), Spell.RIFT_STRIKE.colour);
				for (int i = 0; i < 30; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.25))).speed(scatter(0.14).add(dir.scale(0.12))).tint(0xF1D8FF, 0x5A1FA0).size(0.17F, 0).life(12 + RANDOM.nextInt(10)).spin(0.3F).spawn();
				}
				if (entity != null) {
					// Speed lines follow the kick in.
					Vec3 side = dir.cross(new Vec3(0, 1, 0)).normalize();
					for (int i = 0; i < 9; i++) {
						Vec3 from = pos.add(side.scale(RANDOM.triangle(0, 1))).add(0, RANDOM.triangle(0, 0.8), 0).subtract(dir.scale(1.2));
						double length = 1.6 + RANDOM.nextFloat() * 1.8;
						add(from, 7, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"),
								List.of(dir.scale(length * t), dir.scale(length * (t + 0.7))), camera, 0.02F, 0.07F, Draw.alpha(Spell.RIFT_STRIKE.colour, 0), Draw.alpha(0xF3DEFF, 1 - t)));
					}
				}
			}
			case KICK_IMPACT -> {
				ScreenFx.flash(pos, 0xF6E6FF, 0.4F, 22);
				ScreenFx.shake(pos, 5.0F, 26);
				flare(pos, 7, 2.6F, 0xE9C8FF);
				blastRing(pos, dir, 9, 2.6F, 0xFFFFFF);
				blastRing(pos.add(dir.scale(0.7)), dir, 12, 3.6F, Spell.RIFT_STRIKE.colour);
				blastRing(pos.add(dir.scale(1.5)), dir, 14, 2.4F, Spell.RIFT_STRIKE.colour);
				for (int i = 0; i < 44; i++) {
					Vec3 spray = dir.scale(0.35 + RANDOM.nextFloat() * 0.4).add(scatter(0.16));
					MagusParticle.of(MagusParticles.STREAK, pos).speed(spray).tint(0xFFFFFF, Spell.RIFT_STRIKE.colour).size(0.2F, 0).life(9 + RANDOM.nextInt(10)).spawn();
				}
				for (int i = 0; i < 16; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(0, -0.6, 0)).solid().speed(dir.scale(0.12).add(scatter(0.09))).tint(0x7D7488).size(0.4F, 1.0F).alpha(0.5F).life(18).drag(0.88F).spin(0.05F).spawn();
				}
			}
			case PARRY -> {
				flare(pos, 7, 1.9F, Spell.MIRROR_WARD.colour);
				blastRing(pos, dir, 8, 2.0F, 0xFFD9A0);
				for (int i = 0; i < 26; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos).speed(dir.scale(0.2).add(scatter(0.2))).tint(0xFFFFFF, Spell.MIRROR_WARD.colour).size(0.14F, 0).life(10 + RANDOM.nextInt(12)).gravity(0.7F).spawn();
				}
				ScreenFx.shake(pos, 1.6F, 14);
			}
			case CHAIN_BIND -> {
				flare(pos, 7, 1.7F, Spell.SCARLET_CHAINS.colour);
				for (int i = 0; i < 24; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SHARD, pos.add(onRing(a, 1.8, RANDOM.triangle(0, 0.8)))).speed(onRing(a, -0.2, 0)).tint(0xFFB0A8, Spell.SCARLET_CHAINS.colour).size(0.16F, 0.03F).life(9).spin(0.3F).spawn();
				}
				ScreenFx.shake(pos, 1.6F, 12);
			}
			case CHAIN_SNAP -> {
				for (int i = 0; i < 26; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.35))).speed(scatter(0.16)).tint(0xFFB0A8, Spell.SCARLET_CHAINS.colour).size(0.15F, 0).life(12 + RANDOM.nextInt(8)).gravity(0.7F).spin(0.3F).spawn();
				}
			}
			case LASH -> lash(pos, dir);
			case GALE -> gale(pos, dir);
			case FROST_HIT -> {
				flare(pos, 6, 1.3F, Spell.FROST_FANGS.colour);
				for (int i = 0; i < 30; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos).speed(scatter(0.15).add(0, 0.16, 0)).tint(0xFFFFFF, 0x4FA8E0).size(0.17F, 0.04F).life(16 + RANDOM.nextInt(12)).gravity(1.0F).spin(0.25F).bounce().spawn();
				}
				ScreenFx.shake(pos, 1.2F, 12);
			}
			case VOID_COLLAPSE -> {
				ScreenFx.flash(pos, 0xB48CFF, 0.35F, 24);
				ScreenFx.shake(pos, 3.6F, 28);
				flare(pos, 9, 3.4F * fx.power(), Spell.VOID_STAR.colour);
				add(pos, 13, (poses, out, t, age, camera, facing) -> {
					Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 4.2F * fx.power() * Draw.easeOut(t), 0, Draw.alpha(0xD9B8FF, 1 - t));
					Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 2.8F * Draw.easeOut(t), 0, Draw.alpha(0xFF8FE0, 1 - t));
				});
				for (int i = 0; i < 60; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos).speed(scatter(0.26)).tint(0xFFE0FF, Spell.VOID_STAR.colour).size(0.17F, 0).life(14 + RANDOM.nextInt(14)).drag(0.9F).spawn();
				}
			}
			case BLINK -> {
				// A row of fading silhouettes from where they were to where they are.
				for (int i = 0; i < 5; i++) {
					double along = i / 5.0;
					int life = 6 + i * 2;
					float strength = 0.35F + 0.13F * i;
					add(pos.add(dir.scale(along)).add(0, 0.95, 0), life, (poses, out, t, age, camera, facing) -> {
						poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(camera.x, camera.z) * Mth.RAD_TO_DEG));
						Draw.panel(poses, out, MagusRenderTypes.glow("silhouette"), 0.95F, 0.95F, 0, Draw.alpha(0xB9A4FF, strength * (1 - t)));
					});
				}
				for (int i = 0; i < 26; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(dir.scale(RANDOM.nextFloat())).add(scatter(0.25)).add(0, 0.9, 0)).speed(dir.scale(0.03).add(scatter(0.02))).tint(0xFFFFFF, 0x8C78FF).size(0.12F, 0).life(12 + RANDOM.nextInt(8)).spawn();
				}
			}
			case SLAM -> {
				// Real chunks of whatever they hit, so a slam into stone looks like stone.
				BlockState hit = blockNear(pos, dir);
				for (int i = 0; i < (hit == null ? 0 : 46); i++) {
					Vec3 at = pos.add(scatter(0.35));
					Vec3 off = dir.scale(-0.2 - RANDOM.nextFloat() * 0.25).add(scatter(0.16)).add(0, 0.12, 0);
					minecraft.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, hit), at.x, at.y, at.z, off.x * 6, off.y * 6, off.z * 6);
				}
				for (int i = 0; i < 18; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.3))).solid().speed(scatter(0.09).add(dir.scale(-0.1))).tint(0x8E8678).size(0.5F, 1.3F).alpha(0.6F).life(20 + RANDOM.nextInt(10)).drag(0.86F).spin(0.05F).spawn();
				}
				blastRing(pos.subtract(dir.scale(0.2)), dir, 10, 1.6F + 1.6F * fx.power(), 0xFFF3DC);
				flare(pos, 6, 1.5F * fx.power(), 0xFFE7C0);
				ScreenFx.shake(pos, 3.4F * fx.power(), 24);
			}
			case HURL -> {
				blastRing(pos, dir, 9, 2.0F, Spell.SCARLET_CHAINS.colour);
				for (int i = 0; i < 26; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.3))).speed(dir.scale(0.3 + RANDOM.nextFloat() * 0.4).add(scatter(0.09))).tint(0xFFB0A8, Spell.SCARLET_CHAINS.colour).size(0.16F, 0).life(12 + RANDOM.nextInt(8)).spin(0.3F).spawn();
				}
				ScreenFx.shake(pos, 1.4F, 14);
			}
			case PILLAR -> {
				BlockState ground = blockNear(pos, new Vec3(0, -1, 0));
				for (int i = 0; i < (ground == null ? 0 : 60); i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					Vec3 at = pos.add(onRing(a, 0.5 + RANDOM.nextFloat() * 0.7, 0.2));
					minecraft.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y, at.z, Math.cos(a) * 1.4, 3 + RANDOM.nextFloat() * 3, Math.sin(a) * 1.4);
				}
				for (int i = 0; i < 20; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 0.7, 0.1))).solid().speed(onRing(a, 0.13, 0.08)).tint(0x8A7458).size(0.5F, 1.3F).alpha(0.6F).life(24).drag(0.87F).spin(0.04F).spawn();
				}
				shockwave(pos, 10, 3.2F, 0.8F, Spell.TITANS_RISE.colour);
				ScreenFx.shake(pos, 2.8F, 22);
			}
			case DIVE_START -> {
				shockwave(pos, 9, 2.6F, 0.6F, Spell.METEOR_DIVE.colour);
				ScreenFx.shake(pos, 0.8F, 10);
			}
			case DIVE_IMPACT -> {
				ScreenFx.flash(pos, 0xFFE0A0, 0.35F, 24);
				ScreenFx.shake(pos, 4.4F, 32);
				shockwave(pos, 13, 5.2F, 1.9F, 0xFFD884);
				shockwave(pos, 18, 3.4F, 0, 0xFF6A20);
				flare(pos.add(0, 0.5, 0), 9, 3.0F, Spell.METEOR_DIVE.colour);
				add(pos.add(0, 0.05, 0), 34, (poses, out, t, age, camera, facing) -> Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), 3.1F, 40, Draw.alpha(Draw.mix(0xFFE9B0, 0xC02800, t * 1.6F), 1 - t)));
				BlockState ground = blockNear(pos, new Vec3(0, -1, 0));
				for (int i = 0; i < (ground == null ? 0 : 70); i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					Vec3 at = pos.add(onRing(a, 0.6 + RANDOM.nextFloat() * 1.6, 0.2));
					minecraft.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y, at.z, Math.cos(a) * 3, 2 + RANDOM.nextFloat() * 3, Math.sin(a) * 3);
				}
				for (int i = 0; i < 46; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SPARK, pos.add(0, 0.3, 0)).speed(onRing(a, 0.15 + RANDOM.nextFloat() * 0.35, 0.15 + RANDOM.nextFloat() * 0.35)).tint(0xFFF0B0, 0xFF5A10).size(0.16F, 0).life(16 + RANDOM.nextInt(16)).gravity(0.8F).bounce().spawn();
				}
			}
			case BLADE_HIT -> {
				Vec3 across = dir.cross(new Vec3(RANDOM.triangle(0, 1), 1, RANDOM.triangle(0, 1))).normalize();
				add(pos, 6, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(across.scale(-1.3 * (0.4 + t)), across.scale(1.3 * (0.4 + t))), camera, 0.16F * (1 - t), 0.16F * (1 - t), Draw.alpha(0xF2EEFF, 1 - t), Draw.alpha(0x9C8CFF, 1 - t)));
				flare(pos, 5, 0.9F, 0xB9A6FF);
				for (int i = 0; i < 10; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos).speed(dir.scale(0.15).add(scatter(0.12))).tint(0xFFFFFF, 0x7C6CFF).size(0.14F, 0).life(10 + RANDOM.nextInt(8)).spin(0.3F).spawn();
				}
				ScreenFx.shake(pos, 0.7F, 10);
			}
			case FIST_HIT -> {
				ScreenFx.shake(pos, 3.6F * fx.power(), 24);
				flare(pos, 8, 2.4F * fx.power(), Spell.EMERALD_FIST.colour);
				blastRing(pos, dir, 10, 3.0F * fx.power(), 0xD6FFE2);
				blastRing(pos.add(dir.scale(0.8)), dir, 13, 2.2F * fx.power(), Spell.EMERALD_FIST.colour);
				for (int i = 0; i < 40; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.4))).speed(dir.scale(0.15 + RANDOM.nextFloat() * 0.3).add(scatter(0.16))).tint(0xE4FFEC, Spell.EMERALD_FIST.colour).size(0.2F, 0).life(12 + RANDOM.nextInt(12)).spin(0.3F).spawn();
				}
			}
			case DAWN -> {
				ScreenFx.flash(pos, 0xFFFBEA, 0.7F, 26);
				ScreenFx.shake(pos, 3.0F, 26);
				float reach = 5.9F * fx.power();
				add(pos, 16, (poses, out, t, age, camera, facing) -> {
					float k = Draw.easeOut(t);
					Draw.dome(poses, out, MagusRenderTypes.glow("fade_up"), reach * k, 0, 6, Draw.alpha(0xFFF4C8, 0.75F * (1 - t)), Draw.alpha(0xFFFFFF, 0.25F * (1 - t)));
					poses.translate(0, 0.07, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("mandala_dawn"), reach * k, age * 5, Draw.alpha(0xFFF1BE, 1 - t));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), reach * 1.08F * k, 0, Draw.alpha(0xFFFFFF, 1 - t));
				});
				// Light pours out of the staff-point in long rays.
				long seed = RANDOM.nextLong();
				add(pos.add(0, 1.3, 0), 13, (poses, out, t, age, camera, facing) -> {
					RandomSource rays = RandomSource.create(seed);
					for (int i = 0; i < 18; i++) {
						Vec3 way = new Vec3(rays.nextGaussian(), Math.abs(rays.nextGaussian()) * 0.8, rays.nextGaussian()).normalize();
						double length = 3 + rays.nextFloat() * 4;
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(way.scale(0.3 + 2 * t), way.scale(length * (0.4 + t))), camera, 0.22F, 0.03F, Draw.alpha(0xFFFFFF, 0.9F * (1 - t)), Draw.alpha(0xFFE9A0, 0));
					}
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, Vec3.ZERO, 4.2F * (1 - t * 0.5F), age * 4, Draw.alpha(0xFFFFFF, 1 - t));
				});
				for (int i = 0; i < 60; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, 0.8, 0.2 + RANDOM.nextFloat() * 1.6))).speed(onRing(a, 0.25 + RANDOM.nextFloat() * 0.25, 0.06)).tint(0xFFFFFF, 0xFFE08A).size(0.15F, 0).life(16 + RANDOM.nextInt(12)).drag(0.9F).spawn();
				}
			}
			case DOUBLE -> {
				for (int i = 0; i < (int) (30 * fx.power()); i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.3)).add(0, 0.4 + RANDOM.nextFloat() * 1.4, 0)).solid().speed(scatter(0.04).add(0, 0.03, 0)).tint(i % 3 == 0 ? 0x8FA6D8 : 0x2C3350).size(0.4F, 0.9F).alpha(0.65F).life(16 + RANDOM.nextInt(12)).spin(0.05F).spawn();
				}
				for (int i = 0; i < 14; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.35)).add(0, 1, 0)).speed(scatter(0.05)).tint(0xE8F0FF, Spell.PHANTOM_DOUBLE.colour).size(0.13F, 0).life(16).spin(0.2F).spawn();
				}
			}
			case DOUBLE_BURST -> {
				flare(pos, 8, 2.6F, Spell.PHANTOM_DOUBLE.colour);
				add(pos, 10, (poses, out, t, age, camera, facing) -> Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 3.2F * Draw.easeOut(t), 0, Draw.alpha(0xDCE6FF, 1 - t)));
				for (int i = 0; i < 54; i++) {
					// It breaks like a mirror.
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.3))).speed(scatter(0.2).add(0, 0.05, 0)).tint(0xFFFFFF, Spell.PHANTOM_DOUBLE.colour).size(0.22F, 0.04F).life(16 + RANDOM.nextInt(14)).gravity(0.7F).spin(0.35F).bounce().spawn();
				}
				ScreenFx.shake(pos, 2.0F, 16);
			}
			case STASIS_OPEN -> {
				shockwave(pos, 12, 5.0F, 0, Spell.STASIS.colour);
				ScreenFx.shake(pos, 0.8F, 14);
			}
			case FORK -> {
				long seed = RANDOM.nextLong();
				add(pos, 8, (poses, out, t, age, camera, facing) -> Draw.bolt(poses, out, Vec3.ZERO, dir, camera, 0.07F * (1 - t * 0.5F), 3, Spell.SKYBREAKER.colour, 1 - t, seed + (int) age));
				flare(pos.add(dir), 7, 1.4F, Spell.SKYBREAKER.colour);
			}
			case AEGIS_PULSE -> {
				ScreenFx.flash(pos, 0xFFE9A8, 0.4F, 16);
				shockwave(pos, 12, 5.5F, 1.8F, Spell.ZENITH_AEGIS.colour);
				flare(pos.add(0, 1, 0), 10, 2.4F, 0xFFF1C0);
				for (int i = 0; i < 36; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, 0.6, RANDOM.nextFloat() * 1.8))).speed(onRing(a, 0.2, 0.08)).tint(0xFFFFFF, Spell.ZENITH_AEGIS.colour).size(0.15F, 0).life(18).drag(0.92F).spawn();
				}
			}
			case CRESCENT_HIT -> {
				Vec3 across = dir.normalize();
				add(pos, 7, (poses, out, t, age, camera, facing) -> {
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(across.scale(-2 * (0.5F + t)), across.scale(2 * (0.5F + t))), camera, 0.26F * (1 - t), 0.26F * (1 - t), Draw.alpha(0xFF3A50, 1 - t), Draw.alpha(0xFF3A50, 1 - t));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(across.scale(-1.8 * (0.5F + t)), across.scale(1.8 * (0.5F + t))), camera, 0.08F * (1 - t), 0.08F * (1 - t), Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(0xFFFFFF, 1 - t));
				});
				for (int i = 0; i < 20; i++) {
					MagusParticle.of(MagusParticles.SHARD, pos).speed(across.scale(RANDOM.triangle(0, 0.35)).add(scatter(0.07))).tint(0xFFC8C8, 0x8A0A24).size(0.17F, 0).life(12 + RANDOM.nextInt(10)).gravity(0.5F).spin(0.3F).spawn();
				}
				ScreenFx.shake(pos, 1.6F, 14);
			}
			case SPEAR_HIT -> {
				ScreenFx.flash(pos, 0xFFF0A0, 0.35F, 22);
				ScreenFx.shake(pos, 3.0F, 24);
				flare(pos, 9, 2.6F * fx.power(), Spell.SUNSPEAR.colour);
				blastRing(pos, dir, 9, 2.2F * fx.power(), 0xFFF6C8);
				long seed = RANDOM.nextLong();
				add(pos, 9, (poses, out, t, age, camera, facing) -> {
					RandomSource arcs = RandomSource.create(seed);
					for (int i = 0; i < 9; i++) {
						Vec3 way = new Vec3(arcs.nextGaussian(), arcs.nextGaussian(), arcs.nextGaussian()).normalize().scale(1.8 + arcs.nextFloat() * 1.8);
						Draw.bolt(poses, out, Vec3.ZERO, way.scale(0.5 + 0.5 * t), camera, 0.05F * (1 - t), 1, Spell.SUNSPEAR.colour, 1 - t, seed + i + (int) age * 13L);
					}
				});
				for (int i = 0; i < 40; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos).speed(scatter(0.2)).tint(0xFFFFFF, 0xFFB020).size(0.17F, 0).life(14 + RANDOM.nextInt(14)).gravity(0.4F).drag(0.95F).bounce().spawn();
				}
			}
			case ASTRAL_OUT -> {
				// The soul flies out of their back, hangs there, and is dragged home.
				int blue = Spell.ASTRAL_PALM.colour;
				add(pos.add(0, 0.95, 0), 30, (poses, out, t, age, camera, facing) -> {
					float away = t < 0.25F ? Draw.easeOut(t * 4) : 1 - Mth.clamp((t - 0.6F) / 0.4F, 0, 1);
					for (int i = 0; i < 4; i++) {
						float lag = Math.max(0, away - i * 0.28F);
						poses.pushPose();
						Vec3 at = dir.scale(2.3 * lag);
						poses.translate(at.x, at.y + 0.35 * lag, at.z);
						poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(camera.x, camera.z) * Mth.RAD_TO_DEG));
						Draw.panel(poses, out, MagusRenderTypes.glow("silhouette"), 0.95F, 0.95F, 0, Draw.alpha(i == 0 ? 0xA8DCFF : blue, (i == 0 ? 0.75F : 0.13F) * (1 - t * 0.4F)));
						poses.popPose();
					}
					Draw.ribbon(poses, out, MagusRenderTypes.glow("wisp_trail"), List.of(Vec3.ZERO, dir.scale(2.3 * away).add(0, 0.35 * away, 0)), camera, 0.3F, 0.3F, Draw.alpha(blue, 0.6F * (1 - t)), Draw.alpha(0xFFFFFF, 0.6F * (1 - t)));
				});
				blastRing(pos.add(0, 1.1, 0), dir, 10, 1.9F, 0xDDF2FF);
				flare(pos.add(0, 1.1, 0), 8, 1.8F, blue);
				ScreenFx.shake(pos, 2.4F, 14);
			}
			case GRAVE_RISE -> {
				BlockState ground = blockNear(pos.add(0, 0.2, 0), new Vec3(0, -1, 0));
				for (int i = 0; i < (ground == null ? 0 : 60); i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					Vec3 at = pos.add(onRing(a, Math.sqrt(RANDOM.nextFloat()) * 2.3 * fx.power(), 0.15));
					minecraft.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y, at.z, 0, 2 + RANDOM.nextFloat() * 3, 0);
				}
				for (int i = 0; i < 22; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.WISP, pos.add(onRing(a, RANDOM.nextFloat() * 2, 0.1))).speed(new Vec3(0, 0.05 + RANDOM.nextFloat() * 0.07, 0)).tint(0xE8F0C0, 0x4A6A38).size(0.3F, 0.1F).alpha(0.6F).life(22).spawn();
				}
				ScreenFx.shake(pos, 1.8F, 16);
			}
			case RAVEN_BURST -> {
				for (int i = 0; i < (int) (44 * fx.power()); i++) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.35))).solid().speed(scatter(0.13).add(0, 0.05, 0)).tint(i % 4 == 0 ? 0x6A6F9A : 0x16161F).size(0.2F, 0.1F).life(24 + RANDOM.nextInt(20)).gravity(0.12F).drag(0.9F).spin(0.18F).spawn();
				}
				for (int i = 0; i < (int) (20 * fx.power()); i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.4))).solid().speed(scatter(0.05)).tint(0x14141E).size(0.4F, 1.0F).alpha(0.7F).life(16).spin(0.05F).spawn();
				}
			}
			case REWIND -> {
				int violet = Spell.BORROWED_TIME.colour;
				for (Vec3 end : List.of(pos, pos.add(dir))) {
					add(end.add(0, 0.06, 0), 20, (poses, out, t, age, camera, facing) -> {
						Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), 1.7F, age * 16, Draw.alpha(violet, 1 - t));
						Draw.disc(poses, out, MagusRenderTypes.glow("clock_hand"), 1.3F, age * 44, Draw.alpha(0xFFFFFF, 1 - t));
					});
				}
				int steps = Mth.clamp((int) (dir.length() / 0.9), 3, 16);
				for (int i = 0; i <= steps; i++) {
					double along = (double) i / steps;
					int life = 8 + (int) (12 * along);
					add(pos.add(dir.scale(along)).add(0, 0.95, 0), life, (poses, out, t, age, camera, facing) -> {
						poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(camera.x, camera.z) * Mth.RAD_TO_DEG));
						Draw.panel(poses, out, MagusRenderTypes.glow("silhouette"), 0.95F, 0.95F, 0, Draw.alpha(violet, (float) (0.25 + 0.5 * along) * (1 - t)));
					});
				}
				flare(pos.add(dir).add(0, 1, 0), 9, 1.9F, violet);
			}
			case STRIKE -> {
				boolean heavy = Strikes.Kind.values()[Math.clamp((int) fx.power(), 0, Strikes.Kind.values().length - 1)].heavy();
				int colour = heavy ? 0xFFB347 : 0xB9A6FF;
				float size = heavy ? 1.7F : 1;
				Vec3 across = dir.cross(new Vec3(RANDOM.triangle(0, 1), 1, RANDOM.triangle(0, 1))).normalize();
				for (int i = 0; i < (heavy ? 2 : 1); i++) {
					Vec3 line = i == 0 ? across : dir.cross(across).normalize();
					add(pos, 5, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(line.scale(-0.75 * size * (0.5 + t)), line.scale(0.75 * size * (0.5 + t))), camera, 0.13F * size * (1 - t), 0.13F * size * (1 - t), Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(colour, 1 - t)));
				}
				flare(pos, heavy ? 6 : 4, 0.62F * size, colour);
				if (heavy) {
					blastRing(pos, dir, 8, 1.7F, 0xFFE6B8);
				}
				for (int i = 0; i < (heavy ? 20 : 8); i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SHARD : MagusParticles.SPARK, pos).speed(dir.scale(0.12).add(scatter(0.1 * size))).tint(0xFFFFFF, colour).size(0.11F * size, 0).life(8 + RANDOM.nextInt(8)).gravity(0.4F).spin(0.2F).spawn();
				}
				ScreenFx.shake(pos, heavy ? 1.5F : 0.45F, 10);
			}
			case GUARD -> {
				blastRing(pos, dir, 6, 1.1F, 0xCFE4FF);
				for (int i = 0; i < 12; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos).speed(dir.scale(0.12).add(scatter(0.11))).tint(0xFFFFFF, 0x9CC8FF).size(0.1F, 0).life(8 + RANDOM.nextInt(8)).gravity(0.7F).spawn();
				}
			}
			case BREAKER -> {
				ScreenFx.shake(pos, 3.2F, 26);
				ScreenFx.flash(pos, 0xFFD0C0, 0.4F, 12);
				flare(pos, 8, 3.0F, 0xFF6A4A);
				shockwave(pos.subtract(0, 0.9, 0), 13, 5.4F, 1.6F, 0xFF6A4A);
				for (int i = 0; i < 3; i++) {
					blastRing(pos, onRing(i * 1.05, 1, 0.4).normalize(), 9 + i * 2, 3.2F + i * 0.5F, i == 1 ? 0xFFFFFF : 0xFFB08A);
				}
				for (int i = 0; i < 60; i++) {
					Vec3 way = scatter(1).normalize();
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SHARD : MagusParticles.SPARK, pos.add(way.scale(0.5))).speed(way.scale(0.22 + RANDOM.nextFloat() * 0.25)).tint(0xFFFFFF, 0xFF5A3A).size(0.2F, 0).life(12 + RANDOM.nextInt(14)).drag(0.9F).spin(0.25F).spawn();
				}
			}
			case XRAY -> {
				// Right through them: a white-out, a cage of ribs flying out of the back, and cracks of light.
				boolean last = fx.power() >= 2;
				ScreenFx.flash(pos, last ? 0xFFFFFF : 0xBFE8FF, last ? 0.75F : 0.45F, 40);
				ScreenFx.shake(pos, last ? 4.5F : 2.6F, 30);
				flare(pos, 9, last ? 3.4F : 2.2F, 0x9FE4FF);
				blastRing(pos, dir, 12, last ? 4.2F : 2.6F, 0xFFFFFF);
				blastRing(pos, dir, 16, last ? 5.4F : 3.4F, 0x7FB4FF);
				for (int i = 0; i < (last ? 34 : 18); i++) {
					MagusParticle.of(MagusParticles.BONE, pos.add(scatter(0.25))).speed(dir.scale(0.22 + RANDOM.nextFloat() * 0.25).add(scatter(0.14))).tint(0xFFFFFF, 0xD9E8FF).size(0.2F, 0.1F).life(16 + RANDOM.nextInt(14)).gravity(0.5F).spin(0.3F).spawn();
				}
				for (int i = 0; i < (last ? 9 : 5); i++) {
					Vec3 way = scatter(1).normalize();
					Vec3 mid = pos.add(way.scale(0.7)).add(scatter(0.25));
					Vec3 end = pos.add(way.scale(last ? 2.4 : 1.6));
					add(pos, 9, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(pos, mid, end), camera, 0.16F * (1 - t), 0.02F, Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(0x8FD0FF, 1 - t)));
				}
			}
			case COMBO_SPENT -> {
				// They are let go: a pale shell that says stop hitting them.
				blastRing(pos, new Vec3(0, 1, 0), 12, 2.0F, 0xE8F4FF);
				for (int i = 0; i < 24; i++) {
					double a = i * Mth.TWO_PI / 24;
					MagusParticle.of(MagusParticles.WISP, pos.add(onRing(a, 0.9, -0.7))).speed(new Vec3(0, 0.07, 0)).tint(0xFFFFFF, 0xA8D8FF).size(0.16F, 0).life(20).spawn();
				}
			}
			case RITUAL -> MythicFx.ritual((int) fx.power(), pos, dir, entity);
			case CLASH -> ClashFx.play((int) fx.power(), pos, dir, entity);
			case ARCANA -> {
				Spell spell = Spell.byIndex((int) fx.power());
				if (spell != null) {
					ArcanaFx.play(spell, pos, dir, entity);
				}
			}
			case INTERRUPTED -> {
				PropFx.stop(fx.entity());
				for (int i = 0; i < 16; i++) {
					MagusParticle.of(MagusParticles.RUNE, pos).speed(scatter(0.13)).tint(0xFF8080, 0x5A1A2A).size(0.2F, 0).life(14).spin(0.2F).spawn();
				}
			}
		}
	}

	/** The solid block just past a point, for debris. */
	static BlockState blockNear(Vec3 pos, Vec3 dir) {
		for (double d = 0; d <= 1.6; d += 0.2) {
			BlockState state = Minecraft.getInstance().level.getBlockState(BlockPos.containing(pos.add(dir.scale(d))));
			if (!state.isAir() && state.getFluidState().isEmpty()) {
				return state;
			}
		}
		return null;
	}

	private static void bone(Vec3 at, Vec3 velocity) {
		MagusParticle.of(MagusParticles.BONE, at).solid().speed(velocity).tint(BONE).size(0.13F, 0.1F).life(26 + RANDOM.nextInt(16)).gravity(1.1F).spin(0.3F).bounce().spawn();
	}

	/** A whip that uncoils from the hand, sweeps across, and cracks at the tip. */
	private static void lash(Vec3 eye, Vec3 dir) {
		Vec3 flat = new Vec3(dir.x, 0, dir.z).normalize();
		Vec3 side = flat.cross(new Vec3(0, 1, 0));
		Vec3 hand = side.scale(0.4).add(0, -0.35, 0).add(flat.scale(0.4));
		double reach = Spell.EMBER_LASH.range;
		add(eye, 11, (poses, out, t, age, camera, facing) -> {
			float sweep = Mth.lerp(Draw.easeOut(t * 1.25F), 1.15F, -1.0F);
			float length = Mth.sin(Mth.clamp(t * 1.5F, 0, 1) * Mth.HALF_PI);
			float fade = 1 - Mth.clamp((t - 0.55F) / 0.45F, 0, 1);
			List<Vec3> whip = new ArrayList<>();
			int joints = 22;
			for (int i = 0; i <= joints; i++) {
				double k = (double) i / joints;
				double lag = sweep + k * k * 0.95 * (1 - t);
				Vec3 heading = dir.scale(Math.cos(lag)).add(side.scale(Math.sin(lag)));
				double ripple = Math.sin(k * 9 - age * 1.6) * 0.3 * k * (1 - t);
				whip.add(hand.lerp(heading.scale(reach * k * length), Math.min(1, k * 2.2)).add(0, ripple, 0));
			}
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), whip, camera, 0.34F, 0.14F, Draw.alpha(0xFF4A12, 0.85F * fade), Draw.alpha(0xFF7A20, 0.85F * fade));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), whip, camera, 0.12F, 0.05F, Draw.alpha(0xFFE7A6, fade), Draw.alpha(0xFFFFFF, fade));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, whip.getLast(), 1.1F * fade, age * 30, Draw.alpha(0xFFC060, fade));
		});
		for (int i = 0; i < 60; i++) {
			double angle = RANDOM.triangle(0, 0.95);
			double k = 0.3 + RANDOM.nextFloat() * 0.7;
			Vec3 heading = dir.scale(Math.cos(angle)).add(side.scale(Math.sin(angle)));
			MagusParticle.of(MagusParticles.SPARK, eye.add(heading.scale(reach * k)).add(0, RANDOM.triangle(0, 0.3), 0)).speed(side.scale(-0.12).add(scatter(0.05)).add(0, 0.05, 0)).tint(0xFFE08A, 0xC01800).size(0.14F, 0).life(12 + RANDOM.nextInt(18)).gravity(0.35F).spawn();
		}
		ScreenFx.shake(eye.add(dir.scale(4)), 0.8F, 12);
	}

	/** Rings of wind that widen as they travel, with streaks tearing through the middle. */
	private static void gale(Vec3 eye, Vec3 dir) {
		Vec3 start = eye.add(0, -0.3, 0);
		float yaw = (float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG);
		for (int i = 0; i < 4; i++) {
			int delay = i * 2;
			add(start, 14 + delay, (poses, out, t, age, camera, facing) -> {
				float k = Mth.clamp((age - delay) / 13, 0, 1);
				if (k <= 0) {
					return;
				}
				Vec3 at = dir.scale(1 + 8.5 * Draw.easeOut(k));
				poses.translate(at.x, at.y, at.z);
				poses.rotateDegrees(Axis.YP, yaw);
				poses.rotateDegrees(Axis.XP, -pitch);
				Draw.panel(poses, out, MagusRenderTypes.glow("wind_ring"), 0.7F + 3.2F * k, 0.7F + 3.2F * k, age * 22, Draw.alpha(Spell.GALE_BURST.colour, 0.85F * (1 - k)));
			});
		}
		for (int i = 0; i < 46; i++) {
			Vec3 velocity = dir.scale(0.65 + RANDOM.nextFloat() * 0.5).add(scatter(0.14));
			MagusParticle.of(MagusParticles.STREAK, start.add(dir.scale(0.6)).add(scatter(0.2))).speed(velocity).tint(0xFFFFFF, Spell.GALE_BURST.colour).size(0.16F, 0.05F).alpha(0.8F).life(9 + RANDOM.nextInt(7)).spawn();
		}
		for (int i = 0; i < 18; i++) {
			MagusParticle.of(MagusParticles.SMOKE, start.add(dir.scale(1))).solid().speed(dir.scale(0.4).add(scatter(0.1))).tint(0xDDEFE6).size(0.35F, 1.2F).alpha(0.35F).life(16).drag(0.9F).spin(0.08F).spawn();
		}
	}

	// ------------------------------------------------------------------ casting auras

	/** Particles gathered round a caster during the windup, in the spell's own colour, so the tell is visible at range. */
	public static void castAura(Entity caster, Spell spell, int tick) {
		Vec3 centre = caster.position().add(0, caster.getBbHeight() * 0.6, 0);
		if (tick == 0 && spell != Spell.BLINK && spell != Spell.MIRROR_WARD && spell != Spell.PHANTOM_DOUBLE && spell != Spell.COUNTERSPELL) {
			String sigil = switch (spell) {
				case SOUL_SWARM -> "mandala_soul";
				case OSSUARY_WALL -> "mandala_bone";
				case SKYBREAKER -> "mandala_storm";
				case ZENITH_AEGIS -> "mandala_aegis";
				case STASIS -> "mandala_clock";
				case DAWNFLARE -> "mandala_dawn";
				case TITANS_RISE, METEOR_DIVE -> "cracks";
				case SPECTRAL_BLADES, WYRMFIRE, REAPERS_CRESCENT, RAVEN_FORM -> "mandala_soul";
				case SUNSPEAR -> "mandala_dawn";
				case GRAVE_HANDS -> "mandala_bone";
				case BORROWED_TIME -> "mandala_clock";
				default -> spell.ordinal() < Spell.PHOENIX_RISE.ordinal() ? "mandala_mirror" : ArcanaFx.sigil(spell);
			};
			int life = Math.max(10, spell.windup + 6);
			add(caster.position().add(0, 0.05, 0), life, (poses, out, t, age, camera, facing) -> Draw.disc(poses, out, MagusRenderTypes.glow(sigil),
					2.0F * Draw.easeOutBack(age / 6), age * 5, Draw.alpha(spell.colour, 0.85F * Mth.clamp((1 - t) * 3, 0, 1))));
		}
		if (spell == Spell.METEOR_DIVE && tick >= spell.windup) {
			Vec3 motion = caster.position().subtract(caster.xo, caster.yo, caster.zo);
			for (int i = 0; i < 9 && motion.lengthSqr() > 0.2; i++) {
				Vec3 at = centre.add(motion.scale(RANDOM.nextFloat() - 0.2)).add(scatter(0.28));
				MagusParticle.of(i % 3 == 0 ? MagusParticles.WISP : MagusParticles.STREAK, at).speed(motion.scale(-0.12).add(scatter(0.04))).tint(0xFFE9A8, 0xFF4A08).size(0.32F, 0).life(9 + RANDOM.nextInt(8)).spawn();
			}
			return;
		}
		ArcanaFx.casting(caster, spell, tick);
		if (tick < spell.windup && spell != Spell.COUNTERSPELL) {
			for (int i = 0; i < 3; i++) {
				double a = RANDOM.nextFloat() * Mth.TWO_PI;
				MagusParticle.of(i == 0 ? MagusParticles.RUNE : MagusParticles.SPARK, centre.add(onRing(a, 1.4 + RANDOM.nextFloat() * 0.5, RANDOM.triangle(0, 0.9))))
						.speed(onRing(a + 1.9, 0.06, 0.02)).pulledTo(centre, 0.022F).tint(0xFFFFFF, spell.colour).size(i == 0 ? 0.16F : 0.1F, 0.02F).life(13).spawn();
			}
		}
	}

	// ------------------------------------------------------------------ what spells shed as they move

	private static void shed(MagicEntity magic) {
		Vec3 pos = magic.position();
		switch (magic) {
			case flopfleee.projectmagus.entity.PropEntity prop -> PropFx.shed(prop);
			case flopfleee.projectmagus.entity.DarkEntity dark -> HellFx.shed(dark);
			case flopfleee.projectmagus.ritual.BloodCircleEntity circle -> HellFx.shed(circle);
			case flopfleee.projectmagus.entity.HolyEntity holy -> HolyFx.shed(holy);
			case flopfleee.projectmagus.ritual.DawnCircleEntity circle -> HolyFx.shed(circle);
			case flopfleee.projectmagus.entity.UltimateEntity ultimate -> UltimateFx.shed(ultimate);
			case flopfleee.projectmagus.entity.ClashEntity clash -> ClashFx.shed(clash);
			case ConjuredEntity conjured -> ArcanaFx.shed(conjured);
			case flopfleee.projectmagus.entity.MythicEntity mythic -> MythicFx.shed(mythic);
			case flopfleee.projectmagus.ritual.RitualEntity ritual -> MythicFx.shedRitual(ritual);
			case SoulEntity soul -> {
				if (soul.tickCount == 1) {
					for (int i = 0; i < 8; i++) {
						MagusParticle.of(MagusParticles.SMOKE, pos.add(0, 0.6, 0).add(scatter(0.2))).solid().speed(scatter(0.03).add(0, 0.05, 0)).tint(0x1D3A40).size(0.3F, 0.6F).alpha(0.6F).life(16).spin(0.05F).spawn();
					}
				}
				if (soul.stage() != SoulEntity.FADE) {
					MagusParticle.of(MagusParticles.WISP, pos.add(scatter(0.12))).speed(scatter(0.012)).tint(0x9DFBE6, 0x1FA8B8).size(0.2F, 0).alpha(0.8F).life(14).spawn();
				}
			}
			case SkullWallEntity wall -> {
				if (wall.isRemoved()) {
					MagusRenderers.SkullWallRenderer.forget(wall.getId());
				}
				if (RANDOM.nextInt(2) == 0) {
					Vec3 along = wall.facing().cross(new Vec3(0, 1, 0));
					MagusParticle.of(MagusParticles.WISP, pos.add(along.scale(RANDOM.triangle(0, 2.9))).add(0, RANDOM.nextFloat() * 2.8, 0)).speed(new Vec3(0, 0.04, 0)).tint(0x9BE85C, 0x1F4A10).size(0.14F, 0).life(18).spawn();
				}
			}
			case StormEntity storm -> {
				if (storm.stage() <= StormEntity.LOCKED) {
					for (int i = 0; i < 3; i++) {
						double a = RANDOM.nextFloat() * Mth.TWO_PI;
						MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, StormEntity.RADIUS * RANDOM.nextFloat(), 0.05))).speed(new Vec3(0, 0.08 + RANDOM.nextFloat() * 0.14, 0)).tint(0xFFFFFF, Spell.SKYBREAKER.colour).size(0.1F, 0).life(16).spawn();
					}
				}
			}
			case AegisEntity aegis -> {
				double a = RANDOM.nextFloat() * Mth.TWO_PI;
				MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, 2.3, 0))).speed(new Vec3(0, -0.05, 0)).tint(0xFFF2C4, Spell.ZENITH_AEGIS.colour).size(0.1F, 0).life(18).spawn();
			}
			case RiftEntity rift -> {
				for (int i = 0; i < 3; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					Vec3 across = Vec3.directionFromRotation(0, rift.getYRot()).cross(new Vec3(0, 1, 0));
					Vec3 at = pos.add(0, 0.95, 0).add(across.scale(Math.cos(a) * 1.5)).add(0, Math.sin(a) * 1.9, 0);
					MagusParticle.of(MagusParticles.SHARD, at).speed(scatter(0.02)).pulledTo(pos.add(0, 0.95, 0), 0.02F).tint(0xF1D8FF, 0x5A1FA0).size(0.12F, 0).life(12).spin(0.2F).spawn();
				}
			}
			case FrostEntity frost -> {
				if (frost.stage() == FrostEntity.ADVANCING) {
					for (int i = 0; i < 7; i++) {
						MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.4)).add(0, 0.3, 0)).speed(scatter(0.05).add(0, 0.16, 0)).tint(0xFFFFFF, 0x5BB8EC).size(0.13F, 0.02F).life(14).gravity(0.9F).spin(0.25F).spawn();
					}
					MagusParticle.of(MagusParticles.SMOKE, pos.add(0, 0.3, 0)).solid().speed(scatter(0.04)).tint(0xD9F2FF).size(0.6F, 1.3F).alpha(0.35F).life(20).spin(0.03F).spawn();
				}
			}
			case CrescentEntity crescent -> {
				if (crescent.stage() == CrescentEntity.FLYING) {
					Vec3 across = Vec3.directionFromRotation(0, crescent.getYRot() + 90);
					for (int i = 0; i < 4; i++) {
						MagusParticle.of(MagusParticles.SHARD, pos.add(across.scale(RANDOM.triangle(0, CrescentEntity.HALF_WIDTH)))).speed(scatter(0.03)).tint(0xFFB0B0, 0x7A0A22).size(0.13F, 0).life(12).gravity(0.2F).spin(0.2F).spawn();
					}
				}
			}
			case SpearEntity spear -> {
				for (int i = 0; i < 5; i++) {
					Vec3 back = spear.trail.size() > 1 ? pos.lerp(spear.trail.stream().skip(1).findFirst().orElse(pos), RANDOM.nextFloat()) : pos;
					MagusParticle.of(MagusParticles.SPARK, back.add(scatter(0.08))).speed(scatter(0.04)).tint(0xFFFFFF, Spell.SUNSPEAR.colour).size(0.14F, 0).life(10 + RANDOM.nextInt(6)).spawn();
				}
			}
			case GraveEntity grave -> {
				if (grave.stage() != GraveEntity.SINKING && RANDOM.nextBoolean()) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.WISP, pos.add(onRing(a, RANDOM.nextFloat() * GraveEntity.RADIUS, 0.1))).speed(new Vec3(0, 0.03, 0)).tint(0xD8E0B0, 0x40582E).size(0.22F, 0.05F).alpha(0.5F).life(18).spawn();
				}
			}
			case RavenEntity ravens -> {
				if (ravens.stage() == RavenEntity.FLOCKING && ravens.getOwner() != null) {
					FLOCKS.put(ravens.getOwner().getId(), ravens.level().getGameTime());
					for (int i = 0; i < 2; i++) {
						MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.45))).solid().speed(scatter(0.03)).tint(0x16161F).size(0.14F, 0.08F).life(20 + RANDOM.nextInt(14)).gravity(0.1F).drag(0.92F).spin(0.15F).spawn();
					}
				}
			}
			case PillarEntity pillar -> {
				if (pillar.stage() == PillarEntity.WARNING) {
					for (int i = 0; i < 3; i++) {
						double a = RANDOM.nextFloat() * Mth.TWO_PI;
						MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, RANDOM.nextFloat() * 1.3, 0.05))).speed(new Vec3(0, 0.07 + RANDOM.nextFloat() * 0.1, 0)).tint(0xFFE3B0, Spell.TITANS_RISE.colour).size(0.12F, 0).life(12).spawn();
					}
				}
			}
			case BladeEntity blade -> {
				if (blade.stage() == BladeEntity.FLYING) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.08))).speed(scatter(0.02)).tint(0xF0ECFF, 0x7C6CFF).size(0.1F, 0).life(9).spin(0.2F).spawn();
				}
			}
			case FistEntity fist -> {
				for (int i = 0; i < 4 && fist.stage() == FistEntity.FLYING; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(0, 0.9, 0).add(scatter(0.5))).speed(scatter(0.03)).tint(0xD8FFE4, Spell.EMERALD_FIST.colour).size(0.15F, 0).life(12).spawn();
				}
			}
			case StasisEntity stasis -> {
				if (stasis.stage() == StasisEntity.HOLDING) {
					// Motes hang almost still, which sells the slowed time.
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, RANDOM.nextFloat() * 3.8, 0.2 + RANDOM.nextFloat() * 2.4))).speed(scatter(0.003)).tint(0xF6FFD8, Spell.STASIS.colour).size(0.09F, 0.05F).life(40).spawn();
				}
			}
			case DragonEntity dragon -> {
				if (dragon.stage() == DragonEntity.BREATHING) {
					Vec3 way = Vec3.directionFromRotation(dragon.getXRot(), dragon.getYRot());
					Vec3 mouth = pos.add(0, 0.2, 0).add(way.scale(1.5));
					for (int i = 0; i < 20; i++) {
						Vec3 speed = way.scale(0.75 + RANDOM.nextFloat() * 0.35).add(scatter(0.1)).add(0, -0.03, 0);
						MagusParticle.of(i % 4 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, mouth.add(speed.scale(RANDOM.nextFloat()))).speed(speed).tint(i % 5 == 0 ? 0xFFF3E0 : 0xFFB070, Spell.WYRMFIRE.colour).size(0.22F, 0.95F).alpha(0.75F).life(9 + RANDOM.nextInt(6)).drag(0.93F).spawn();
					}
					for (int i = 0; i < 2; i++) {
						MagusParticle.of(MagusParticles.SMOKE, mouth.add(way.scale(5 + RANDOM.nextFloat() * 3)).add(scatter(0.7))).solid().speed(way.scale(0.1).add(0, 0.06, 0)).tint(0x3A2230).size(0.6F, 1.4F).alpha(0.4F).life(20).spin(0.04F).spawn();
					}
				}
			}
			case VoidStarEntity star -> {
				for (int i = 0; i < 4; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					double radius = 2.5 + RANDOM.nextFloat() * 3.5;
					Vec3 at = pos.add(onRing(a, radius, RANDOM.triangle(0, 1.6)));
					MagusParticle.of(MagusParticles.STREAK, at).speed(onRing(a + 1.7, 0.16, 0)).pulledTo(pos, 0.035F).tint(0xE3C8FF, Spell.VOID_STAR.colour).size(0.12F, 0.02F).life(18).spawn();
				}
			}
			default -> {
			}
		}
	}
}
