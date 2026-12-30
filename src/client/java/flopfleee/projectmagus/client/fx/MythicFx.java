package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.blastRing;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.hud.ClientMagic;
import flopfleee.projectmagus.entity.MythicEntity;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.ritual.RitualEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Bursts and loose particles for the Mythic spells and for the ritual that binds them. */
public final class MythicFx {
	private static final Identifier FIST = ProjectMagus.id("textures/entity/titan_fist.png");
	private static final Identifier FIST_GLOW = ProjectMagus.id("textures/entity/titan_fist_glow.png");

	private MythicFx() {
	}

	static String sigil(Spell spell) {
		return switch (spell) {
			case WORLDSPLITTER, HEAVENFALL -> "mandala_dawn";
			case COLOSSUS -> "mandala_storm";
			case STANDSTILL -> "mandala_clock";
			default -> "mandala_soul";
		};
	}

	static void play(Spell spell, Vec3 pos, Vec3 dir, Entity entity) {
		switch (spell) {
			case HEAVENFALL -> land(pos, (float) dir.x, dir.y > 0.5, dir.z > 0.5);
			case WORLDSPLITTER -> {
				ScreenFx.flash(pos, 0xFFF0C0, 0.9F, 110);
				ScreenFx.shake(pos, 12, 140);
				double reach = MythicEntity.SWORD_REACH;
				Vec3 side = dir.cross(new Vec3(0, 1, 0));
				for (int i = 1; i < 11; i++) {
					shockwave(pos.add(dir.scale(i * reach / 11)), 11 + i, 10, 3.4F, 0xFFD25A);
				}
				// A curtain of light goes up along the whole cut.
				add(pos, 28, (poses, out, t, age, camera, facing) -> {
					poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG) - 90);
					poses.translate(reach / 2, 14 * Draw.easeOut(t * 1.6F), 0);
					Draw.panel(poses, out, MagusRenderTypes.glow("curtain"), (float) reach / 2 + 1, 14 * Draw.easeOut(t * 1.6F), 0, Draw.alpha(0xFF9A2A, 0.8F * (1 - t)));
					Draw.panel(poses, out, MagusRenderTypes.glow("curtain"), (float) reach / 2 + 1, 14 * 0.6F * Draw.easeOut(t * 1.6F), 0, Draw.alpha(0xFFE9A0, 0.7F * (1 - t) * (1 - t)));
				});
				for (int i = 0; i < 90; i++) {
					double along = 14 + RANDOM.nextFloat() * (reach - 14); // not in the face of whoever did it
					MagusParticle.of(MagusParticles.SMOKE, pos.add(dir.scale(along)).add(side.scale(RANDOM.triangle(0, MythicEntity.SWORD_WIDTH))).add(0, 0.5, 0)).solid().speed(side.scale(RANDOM.triangle(0, 0.25)).add(0, 0.05 + RANDOM.nextFloat() * 0.16, 0)).tint(i % 3 == 0 ? 0x8A5A30 : 0x3E3430).size(2, 5).alpha(0.5F).life(40 + RANDOM.nextInt(40)).drag(0.93F).spin(0.02F).spawn();
				}
				for (int i = 0; i < 380; i++) {
					Vec3 at = pos.add(dir.scale(RANDOM.nextFloat() * reach)).add(side.scale(RANDOM.triangle(0, MythicEntity.SWORD_WIDTH))).add(0, 0.2, 0);
					Vec3 out = side.scale(RANDOM.triangle(0, 0.5)).add(0, 0.2 + RANDOM.nextFloat() * 0.9, 0);
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SHARD : i % 3 == 1 ? MagusParticles.WISP : MagusParticles.SPARK, at).speed(out).tint(0xFFFFFF, 0xFF8A1A).size(0.55F, 0).life(24 + RANDOM.nextInt(30)).gravity(0.5F).drag(0.94F).spin(0.2F).spawn();
				}
				for (double d = 2; d < reach; d += 3.5) {
					ArcanaFx.debris(pos.add(dir.scale(d)), 26, 6);
				}
			}
			case WILD_HUNT -> {
				flare(pos, 9, 4, spell.colour);
				blastRing(pos, dir, 11, 4.5F, 0xE0FAFF);
				for (int i = 0; i < 22; i++) {
					MagusParticle.of(MagusParticles.WISP, pos).speed(dir.scale(0.15).add(scatter(0.16))).tint(0xFFFFFF, 0x3C90B8).size(0.3F, 0).life(12 + RANDOM.nextInt(10)).spawn();
				}
				ScreenFx.shake(pos, 5, 30);
			}
			case DEATH_KNELL -> {
				boolean last = dir.y > 0.9;
				Vec3 bell = pos.add(0, MythicEntity.BELL_HEIGHT + 2.5, 0);
				int colour = last ? 0xFF6A5A : 0xA8FFB4;
				ScreenFx.shake(pos, last ? 11 : 4.5F, 90);
				ScreenFx.flash(pos, colour, last ? 0.55F : 0.25F, 90);
				shockwave(pos, last ? 26 : 16, last ? 40 : 20, last ? 5 : 2, colour);
				for (int i = 0; i < 3; i++) {
					int delay = i * 3;
					add(bell, 16 + delay, (poses, out, t, age, camera, facing) -> {
						float k = Mth.clamp((age - delay) / 16, 0, 1);
						Draw.sprite(poses, out, MagusRenderTypes.glow("sound_wave"), facing, Vec3.ZERO, 4 + 22 * Draw.easeOut(k), 0, Draw.alpha(colour, k <= 0 ? 0 : 0.7F * (1 - k)));
					});
				}
				for (int i = 0; i < 70; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.RUNE, bell.add(onRing(a, 2.4, -2.4))).speed(onRing(a, 0.3, -0.12)).tint(0xFFFFFF, colour).size(0.6F, 0.08F).life(24).spin(0.08F).spawn();
				}
			}
			case COLOSSUS -> {
				if (dir.y < -0.5) { // took a hit
					boolean broken = dir.y < -1.5;
					flare(pos, 6, broken ? 11 : 4, 0xFF9A4A);
					for (int i = 0; i < (broken ? 90 : 12); i++) {
						MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(broken ? 3.5 : 1.6))).solid().speed(scatter(broken ? 0.5 : 0.25)).tint(i % 4 == 0 ? 0xFFB050 : 0x5A4238).size(0.8F, 0.25F).life(30 + RANDOM.nextInt(20)).gravity(0.9F).bounce().spin(0.2F).spawn();
					}
					ScreenFx.shake(pos, broken ? 8 : 1.2F, broken ? 60 : 18);
					return;
				}
				// Its shadow first, then the fist.
				float yaw = entity == null ? 0 : entity.getYRot();
				add(pos, MythicEntity.SLAM_TELL + 7, (poses, out, t, age, camera, facing) -> {
					float fall = Mth.clamp(age / MythicEntity.SLAM_TELL, 0, 1);
					float gone = Mth.clamp((age - MythicEntity.SLAM_TELL - 1) / 6, 0, 1);
					poses.pushPose();
					poses.translate(0, 0.07, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("orb"), 6.8F * fall, 0, Draw.alpha(0x100404, 0.65F * (1 - gone)));
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), (float) MythicEntity.SLAM_RADIUS * 1.08F, 0, Draw.alpha(0xFF7B3A, 1 - gone));
					poses.popPose();
					poses.translate(0, 30 * (1 - fall * fall * fall) + 4.6, 0);
					poses.rotateDegrees(Axis.YP, -yaw);
					poses.scale(4.8F, 4.8F, 4.8F); // the titan's fist, upside down: knuckles first
					Draw.model(poses, out, "titan_fist", RenderTypes.entityTranslucent(FIST), Draw.FULL_BRIGHT, Draw.alpha(0xD8A088, 0.95F * (1 - gone)), m -> {
					});
					Draw.model(poses, out, "titan_fist", RenderTypes.eyes(FIST_GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFF9A4A, 1 - gone), m -> {
					});
				});
				FxWorld.later(MythicEntity.SLAM_TELL, () -> {
					ScreenFx.shake(pos, 8, 70);
					shockwave(pos, 14, 12, 3, 0xFF8A4A);
					shockwave(pos, 20, 17, 1.2F, 0xFFD9A0);
					ArcanaFx.debris(pos, 120, 6);
					for (int i = 0; i < 40; i++) {
						double a = RANDOM.nextFloat() * Mth.TWO_PI;
						MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 1 + RANDOM.nextFloat() * 4, 0.5))).solid().speed(onRing(a, 0.12 + RANDOM.nextFloat() * 0.3, 0.05 + RANDOM.nextFloat() * 0.1)).tint(i % 3 == 0 ? 0x7A5A44 : 0x4A3E38).size(1.6F, 3.6F).alpha(0.5F).life(30 + RANDOM.nextInt(30)).drag(0.9F).spin(0.02F).spawn();
					}
				});
			}
			case STANDSTILL -> {
				boolean ending = dir.y > 0.5;
				ScreenFx.flash(pos, ending ? 0xFFFFFF : 0xE6C878, ending ? 0.8F : 0.7F, 70);
				ScreenFx.shake(pos, ending ? 9 : 4, 70);
				float radius = (float) MythicEntity.STILL_RADIUS;
				shockwave(pos, ending ? 16 : 10, radius * (ending ? 1.25F : 1), 5, spell.colour);
				if (ending) {
					// A thousand years of dust, all at once.
					for (int i = 0; i < 170; i++) {
						double a = RANDOM.nextFloat() * Mth.TWO_PI;
						MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, Math.sqrt(RANDOM.nextFloat()) * radius, 0.4 + RANDOM.nextFloat() * 2))).solid().speed(onRing(a, 0.05 + RANDOM.nextFloat() * 0.12, 0.02 + RANDOM.nextFloat() * 0.06)).tint(i % 2 == 0 ? 0xC8B07A : 0x8A7650).size(1.4F, 3.4F).alpha(0.4F).life(40 + RANDOM.nextInt(50)).drag(0.95F).spin(0.015F).spawn();
					}
				} else {
					// Dust that was falling, and isn't now.
					for (int i = 0; i < 600; i++) {
						Vec3 at = pos.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, Math.sqrt(RANDOM.nextFloat()) * (radius - 1), RANDOM.nextFloat() * 9));
						MagusParticle.of(i % 5 == 0 ? MagusParticles.SHARD : MagusParticles.SPARK, at).speed(Vec3.ZERO).tint(0xFFF3D0, 0xE6C878).size(0.17F, 0.12F).life(98).gravity(0).spawn();
					}
				}
			}
			default -> {
			}
		}
	}


	/** A piece of the sky arriving. @param caught whether an Aegis took it, in the air */
	private static void land(Vec3 pos, float size, boolean moon, boolean caught) {
		boolean big = size > MythicEntity.PIECE;
		int hot = moon ? 0xB9A6FF : 0xFF7A1C;
		int pale = moon ? 0xF2F0FF : 0xFFE9A8;
		float reach = (float) MythicEntity.PIECE_BLAST * size;
		ScreenFx.flash(pos, pale, big ? 0.95F : 0.3F, big ? 160 : 40);
		ScreenFx.shake(pos, big ? 12 : 4.5F, big ? 200 : 60);
		flare(pos.add(0, 0.6, 0), big ? 16 : 9, reach * 1.25F, hot);
		shockwave(pos, big ? 18 : 11, reach * (big ? 2.4F : 1.6F), big ? 3.2F : 1.3F, pale);
		if (big) {
			shockwave(pos, 28, reach * 3.2F, 1.8F, hot);
			for (int i = 0; i < 3; i++) {
				blastRing(pos.add(0, 1.5, 0), onRing(i * 1.05, 1, 0.5).normalize(), 14 + i * 3, reach * 1.6F, i == 1 ? 0xFFFFFF : hot);
			}
		}
		// Fire goes up first, and the smoke follows it.
		for (int i = 0; i < (big ? 260 : 60); i++) {
			double a = RANDOM.nextFloat() * Mth.TWO_PI;
			double out = Math.sqrt(RANDOM.nextFloat()) * reach * 0.7;
			Vec3 up = onRing(a, 0.05 + RANDOM.nextFloat() * 0.16 * size, 0.15 + RANDOM.nextFloat() * 0.6 * Math.sqrt(size));
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SHARD : MagusParticles.WISP, pos.add(onRing(a, out, 0.3))).speed(up).tint(pale, hot).size(0.9F * size, 0.05F).life(14 + RANDOM.nextInt(18)).drag(0.92F).spin(0.15F).spawn();
		}
		for (int i = 0; i < (big ? 150 : 26); i++) {
			double a = RANDOM.nextFloat() * Mth.TWO_PI;
			MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, RANDOM.nextFloat() * reach, 0.4))).solid().speed(onRing(a, 0.05 + RANDOM.nextFloat() * 0.22 * size, 0.05 + RANDOM.nextFloat() * 0.14)).tint(moon ? 0x9A98AC : i % 3 == 0 ? 0x7A4424 : 0x3A2A22).size(1.7F * size, 3.4F * size).alpha(0.55F).life((big ? 60 : 34) + RANDOM.nextInt(big ? 70 : 36)).drag(0.93F).spin(0.02F).spawn();
		}
		// Lumps of it, still glowing.
		for (int i = 0; i < (big ? 130 : 30); i++) {
			Vec3 way = scatter(0.3).add(0, 0.3 + RANDOM.nextFloat() * 0.35, 0);
			MagusParticle.of(MagusParticles.SHARD, pos.add(0, 0.4, 0)).solid().speed(way.scale(big ? 2.6 : 1.4)).tint(moon ? 0xD8D6E6 : i % 2 == 0 ? 0xFFB040 : 0x4A2A1A).size(0.6F * size, 0.15F).life(26 + RANDOM.nextInt(24)).gravity(1).bounce().spin(0.25F).spawn();
		}
		if (!caught) {
			ArcanaFx.debris(pos, big ? 260 : 60, big ? 11 : 5);
		}
	}

	/** Where in the sky a piece is, seen from where it is going to land. */
	public static Vec3 falling(MythicEntity piece, float age) {
		float left = 1 - Mth.clamp(age / piece.fallTicks(), 0, 1);
		return MythicEntity.heavenward(piece.level(), piece.position()).scale(MythicEntity.HEAVEN * left);
	}

	static void casting(Entity caster, Spell spell, int tick) {
		if (tick >= spell.windup) {
			return;
		}
		Vec3 feet = caster.position();
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		switch (spell) {
			case WORLDSPLITTER -> {
				Vec3 hands = feet.add(0, 2.2, 0);
				for (int i = 0; i < 5; i++) {
					Vec3 from = hands.add(onRing(a + i * 1.3, 1.5 + RANDOM.nextFloat() * 3, RANDOM.nextFloat() * 5 - 1));
					MagusParticle.of(MagusParticles.STREAK, from).speed(hands.subtract(from).scale(0.09)).pulledTo(hands, 0.03F).tint(0xFFFFFF, 0xFFB030).size(0.13F, 0.02F).life(11).spawn();
				}
			}
			case WILD_HUNT -> {
				Vec3 behind = Vec3.directionFromRotation(0, caster.getYRot()).scale(-3.2);
				for (int i = 0; i < 4; i++) {
					MagusParticle.of(MagusParticles.SMOKE, feet.add(behind).add(RANDOM.triangle(0, 15), RANDOM.nextFloat() * 3, RANDOM.triangle(0, 15))).speed(scatter(0.02)).tint(0x6FA0B4).size(1.0F, 1.8F).alpha(0.1F).life(34 + RANDOM.nextInt(20)).spin(0.02F).spawn();
				}
			}
			case DEATH_KNELL -> MagusParticle.of(MagusParticles.WISP, feet.add(onRing(a, 2.4, 0.1))).speed(new Vec3(0, 0.16, 0)).tint(0xE8FFE8, 0x3C8A50).size(0.22F, 0.04F).life(24).spawn();
			case HEAVENFALL -> {
				boolean moon = MythicEntity.moonIsUp(caster.level(), feet);
				// Loose ground starts to rise, slowly and then not slowly.
				for (int i = 0; i < 3; i++) {
					MagusParticle.of(MagusParticles.SHARD, feet.add(onRing(a + i * 2.1, 1 + RANDOM.nextFloat() * 5, 0.1))).solid().speed(new Vec3(0, 0.04 + 0.006 * tick, 0)).tint(moon ? 0x8C8A9C : 0x6A4A34).size(0.17F, 0.12F).life(30).gravity(-0.05F).spin(0.09F).spawn();
				}
				Vec3 hand = feet.add(0, 2.25, 0);
				for (int i = 0; i < 1 + tick / 8; i++) {
					Vec3 from = hand.add(scatter(1.6));
					MagusParticle.of(MagusParticles.STREAK, from).speed(hand.subtract(from).scale(0.1)).pulledTo(hand, 0.03F).tint(0xFFFFFF, moon ? 0x9A7BFF : 0xFFA02A).size(0.11F, 0.02F).life(9).spawn();
				}
			}
			case COLOSSUS -> {
				for (int i = 0; i < 4; i++) {
					MagusParticle.of(i == 0 ? MagusParticles.SPARK : MagusParticles.SMOKE, feet.add(onRing(a + i * 1.7, 1.2 + RANDOM.nextFloat(), 0.1))).speed(new Vec3(0, 0.12 + RANDOM.nextFloat() * 0.12, 0)).tint(i == 0 ? 0xFFC070 : 0x6A4A3C).size(i == 0 ? 0.16F : 0.6F, 0.1F).alpha(i == 0 ? 1 : 0.5F).life(24).spawn();
				}
			}
			case STANDSTILL -> {
				for (int i = 0; i < 3; i++) {
					MagusParticle.of(MagusParticles.SPARK, feet.add(onRing(a + i * 2, 0.35 * RANDOM.nextFloat(), 3))).speed(new Vec3(0, -0.06, 0)).tint(0xFFF3D0, 0xE6A848).size(0.09F, 0.02F).life(16).gravity(0.3F).spawn();
				}
			}
			default -> {
			}
		}
	}

	static void shed(MythicEntity magic) {
		Spell spell = magic.spell();
		if (spell == Spell.HEAVENFALL && magic.place() == 0) {
			if (magic.stage() == MythicEntity.RISING) {
				Firmament.grip(magic.lunar(), (float) magic.tickCount / spell.windup);
			} else if (magic.stage() == MythicEntity.LIVE) {
				if (magic.stageTick == 1) {
					Vec3 here = magic.position();
					ScreenFx.flash(here, magic.lunar() ? 0xC9B8FF : 0xFFB04A, 0.6F, 90);
					ScreenFx.shake(here, 3.5F, 70);
					shockwave(here, 14, 7, 1.4F, magic.lunar() ? 0x9A7BFF : 0xFFA02A);
				}
				Firmament.shatter(magic.lunar());
			}
		}
		if (spell == null || magic.stage() != MythicEntity.LIVE) {
			return;
		}
		Vec3 pos = magic.position();
		switch (spell) {
			case WILD_HUNT -> {
				Vec3 back = Vec3.directionFromRotation(0, magic.getYRot()).scale(-0.9);
				if (magic.stageTick % 2 == 0) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(back).add(scatter(0.7)).add(0, 0.6 + RANDOM.nextFloat() * 2, 0)).speed(scatter(0.03)).tint(0x6FA0B4).size(1.4F, 2.8F).alpha(0.15F).life(16).spin(0.03F).spawn();
				}
				MagusParticle.of(MagusParticles.SPARK, pos.add(scatter(0.4)).add(0, 0.1, 0)).speed(new Vec3(0, 0.1, 0)).tint(0xFFFFFF, 0x8FE8FF).size(0.13F, 0).life(12).spawn();
			}
			case WORLDSPLITTER -> {
				Vec3 way = Vec3.directionFromRotation(0, magic.getYRot());
				for (int i = 0; i < 12 && magic.stageTick > MythicEntity.SWORD_FALL; i++) {
					MagusParticle.of(i == 0 ? MagusParticles.SMOKE : MagusParticles.WISP, pos.add(way.scale(1 + RANDOM.nextFloat() * (MythicEntity.SWORD_REACH - 1))).add(way.cross(new Vec3(0, 1, 0)).scale(RANDOM.triangle(0, 3))).add(0, 0.1 - magic.power() * 0.8, 0)).speed(new Vec3(0, 0.08 + RANDOM.nextFloat() * 0.14, 0)).tint(i == 0 ? 0x3A3030 : 0xFFE9A0, i == 0 ? 0x3A3030 : 0xFF6A10).size(0.6F, 0.1F).alpha(i == 0 ? 0.4F : 1).life(18 + RANDOM.nextInt(10)).spawn();
				}
			}
			case HEAVENFALL -> {
				float size = magic.place();
				if (size <= 0 || magic.stageTick >= magic.fallTicks()) {
					return;
				}
				boolean moon = magic.lunar();
				Vec3 from = pos.add(falling(magic, magic.stageTick));
				Vec3 step = falling(magic, magic.stageTick).subtract(falling(magic, magic.stageTick + 1));
				// The column of smoke it leaves behind it hangs in the air for a while.
				for (int i = 0; i < 3; i++) {
					Vec3 at = from.add(step.scale(i / 3.0));
					MagusParticle.of(MagusParticles.SMOKE, at.add(scatter(1.3 * size))).solid().speed(scatter(0.02)).tint(moon ? 0xA6A4B8 : i % 2 == 0 ? 0x8A4A22 : 0x40302A).size(2.0F * size, 4.2F * size).alpha(0.4F).life(26 + RANDOM.nextInt(18)).spin(0.02F).spawn();
				}
				for (int i = 0; i < 4; i++) {
					MagusParticle.of(MagusParticles.WISP, from.add(scatter(1.9 * size))).speed(step.scale(0.12).add(scatter(0.05))).tint(moon ? 0xF6F2FF : 0xFFF0B0, moon ? 0x8A6CFF : 0xFF5A10).size(1.5F * size, 0.05F).life(9 + RANDOM.nextInt(8)).spawn();
				}
			}
			case COLOSSUS -> MagusParticle.of(MagusParticles.SPARK, pos.add(scatter(2.6)).add(0, 1 + RANDOM.nextFloat() * 9, 0)).speed(new Vec3(0, 0.08, 0)).tint(0xFFE0A0, 0xFF6A20).size(0.3F, 0).life(20).spawn();
			default -> {
			}
		}
	}

	// ------------------------------------------------------------------ the ritual

	static void ritual(int moment, Vec3 pos, Vec3 dir, Entity entity) {
		int colour = entity instanceof RitualEntity ritual && ritual.spell() != null ? ritual.spell().colour : 0xFF4D6D;
		if (moment < 4) { // an offering comes apart and goes in
			flare(pos, 12, 1.8F, colour);
			shockwave(pos.subtract(0, 0.8, 0), 12, 2, 1, colour);
			ScreenFx.shake(pos, 1.2F, 16);
			Vec3 heart = pos.add(dir);
			for (int i = 0; i < 70; i++) {
				Vec3 at = pos.add(scatter(0.25));
				MagusParticle.of(i % 4 == 0 ? MagusParticles.RUNE : MagusParticles.SPARK, at).speed(scatter(0.1).add(0, 0.1, 0)).pulledTo(heart, 0.02F).tint(0xFFFFFF, colour).size(0.18F, 0.03F).life(22 + RANDOM.nextInt(20)).spin(0.15F).spawn();
			}
			return;
		}
		switch (moment) {
			case 12 -> {
				if (entity instanceof RitualEntity ritual && ritual.getOwner() == net.minecraft.client.Minecraft.getInstance().player) {
					ClientMagic.warn(ritual.getId(), ritual.spell(), RitualEntity.LASH_TELL, List.of(Spell.MIRROR_WARD, Spell.OSSUARY_WALL));
				}
			}
			case 10, 11 -> {
				boolean turned = moment == 11;
				ScreenFx.shake(pos.add(dir), turned ? 1.4F : 3.0F, 16);
				for (int i = 0; i < 4; i++) {
					long seed = RANDOM.nextLong();
					add(pos, 8, (poses, out, t, age, camera, facing) -> {
						var random = net.minecraft.util.RandomSource.create(seed + (int) age);
						List<Vec3> bolt = new ArrayList<>();
						for (int k = 0; k <= 12; k++) {
							double q = k / 12.0;
							bolt.add(dir.scale(q).add(new Vec3(random.triangle(0, 0.5), random.triangle(0, 0.5), random.triangle(0, 0.5)).scale(Math.sin(q * Math.PI))));
						}
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), bolt, camera, 0.17F * (1 - t), 0.17F * (1 - t), Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(0xFF3A4A, 1 - t));
					});
				}
				if (!turned) {
					ScreenFx.flash(pos.add(dir), 0xFF2A3A, 0.3F, 8);
				}
			}
			case 20 -> {
				ScreenFx.flash(pos, 0xFFFFFF, 0.8F, 40);
				ScreenFx.shake(pos, 5, 40);
				shockwave(pos.subtract(0, 1.4, 0), 18, 11, 3.5F, colour);
				shockwave(pos.subtract(0, 1.4, 0), 26, 7, 2, 0xFFFFFF);
				flare(pos, 26, 5.5F, colour);
				add(pos, 34, (poses, out, t, age, camera, facing) -> {
					for (int i = 0; i < 10; i++) {
						Vec3 ray = onRing(i * Mth.TWO_PI / 10 + age * 0.02, 5 + 3 * Draw.easeOut(t), 1.5 + 2.5 * ((i * 7) % 5) / 5.0);
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, ray), camera, 0.3F * (1 - t), 0.02F, Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(colour, 0));
					}
					Draw.sprite(poses, out, MagusRenderTypes.glow("mandala_sanctum"), facing, Vec3.ZERO, 3.4F * Draw.easeOut(t * 2), age * 3, Draw.alpha(colour, 1 - t));
				});
				for (int i = 0; i < 160; i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.RUNE : MagusParticles.SPARK, pos).speed(scatter(0.34).add(0, 0.1, 0)).tint(0xFFFFFF, colour).size(0.26F, 0).life(30 + RANDOM.nextInt(40)).gravity(0.12F).drag(0.93F).spin(0.15F).spawn();
				}
			}
			default -> {
				ScreenFx.flash(pos, 0xFF2A3A, 0.6F, 30);
				ScreenFx.shake(pos, 4.5F, 34);
				shockwave(pos.subtract(0, 1, 0), 14, (float) RitualEntity.CIRCLE * 1.3F, 2.4F, 0xFF3A4A);
				for (int i = 0; i < 110; i++) {
					MagusParticle.of(i % 2 == 0 ? MagusParticles.SMOKE : MagusParticles.SHARD, pos).speed(scatter(0.3)).tint(i % 2 == 0 ? 0x1A0A16 : 0xFF6A7A).size(i % 2 == 0 ? 0.8F : 0.24F, 0.1F).alpha(i % 2 == 0 ? 0.7F : 1).life(24 + RANDOM.nextInt(24)).drag(0.92F).spin(0.15F).spawn();
				}
				ArcanaFx.debris(pos, 40, 2.6F);
			}
		}
	}

	static void shedRitual(RitualEntity ritual) {
		Spell spell = ritual.spell();
		if (spell == null || ritual.stage() != RitualEntity.RUNNING) {
			return;
		}
		Vec3 pos = ritual.position();
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		int count = ritual.tickCount > RitualEntity.BINDING ? 7 : 2;
		for (int i = 0; i < count; i++) {
			Vec3 at = pos.add(onRing(a + i * 1.9, RitualEntity.CIRCLE * (0.5 + 0.5 * RANDOM.nextFloat()), 0.1));
			MagusParticle grain = MagusParticle.of(i % 2 == 0 ? MagusParticles.RUNE : MagusParticles.SPARK, at).speed(new Vec3(0, 0.03 + RANDOM.nextFloat() * 0.05, 0)).tint(0xFFFFFF, spell.colour).size(0.17F, 0.02F).life(34).spin(0.05F);
			if (count > 2) {
				grain.pulledTo(pos.add(0, 2.4, 0), 0.025F);
			}
			grain.spawn();
		}
		for (int i = 0; i < 4; i++) {
			if (ritual.tickCount >= RitualEntity.TAKEN[i] && RANDOM.nextInt(2) == 0) {
				Vec3 stone = Vec3.atBottomCenterOf(RitualEntity.pedestal(ritual.blockPosition(), i)).add(0, 1, 0);
				MagusParticle.of(MagusParticles.WISP, stone.add(scatter(0.12))).speed(new Vec3(0, 0.07, 0)).tint(0xFFFFFF, spell.colour).size(0.28F, 0.02F).life(18).spawn();
			}
		}
	}
}
