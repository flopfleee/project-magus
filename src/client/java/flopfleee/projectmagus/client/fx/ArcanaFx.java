package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.blastRing;
import static flopfleee.projectmagus.client.fx.FxWorld.blockNear;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.ConjuredEntity;
import flopfleee.projectmagus.magic.Spell;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Bursts, tells and loose particles for the second half of the spellbook. */
final class ArcanaFx {
	private ArcanaFx() {
	}

	/** The seal that opens under a caster's feet. */
	static String sigil(Spell spell) {
		return switch (spell) {
			case LIGHTS_OUT -> "mandala_soul";
			case FLAY, BLOOD_PUPPET, BLACK_MASS, DEVOUR, LAST_RITES -> "mandala_infernal";
			case STOLEN_HOUR -> "mandala_clock";
			case LANCE_OF_DAWN, STAND_FAST, OPEN_HANDS, ARCHANGELS_SWORD -> "mandala_dawn";
			case HAND_OF_GRACE, SILENT_PRAYER -> "mandala_truce";
			case PHOENIX_RISE, LIVING_FLAME, STARFALL, FIRE_EATER, TRUE_NAME, LAST_CANDLE -> "mandala_dawn";
			case ORBIT_WARDS -> "mandala_aegis";
			case WILL_O_WISPS, SHADOW_HOUNDS, SHADOW_SWIM -> "mandala_soul";
			case STONE_FORM, THORN_CIRCLE -> "cracks";
			case UPSIDE_DOWN -> "mandala_flip";
			case SANCTUARY -> "mandala_truce";
			case INNER_SANCTUM, UNMAKING, DOORWAYS -> "mandala_sanctum";
			case ECHO_OF_PAIN, SYMPATHY, PUPPET_STRINGS, DAMOCLES -> "mandala_heart";
			case HUSH, TIDEBREAKER -> "sound_wave";
			default -> spell.needsRelic() ? MythicFx.sigil(spell) : "mandala_mirror";
		};
	}

	private static void burst(SimpleParticleType type, Vec3 at, int count, double speed, float size, int from, int to, int life) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(type, at).speed(scatter(speed)).tint(from, to).size(size, 0).life(life + RANDOM.nextInt(life)).drag(0.9F).spin(0.2F).spawn();
		}
	}

	private static float yaw(Vec3 dir) {
		return (float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG);
	}

	static void play(Spell spell, Vec3 pos, Vec3 dir, Entity entity) {
		if (spell.isDark()) {
			HellFx.eaten(pos, dir);
			return;
		}
		if (spell.isUltimate()) {
			UltimateFx.play(spell, pos, dir, entity);
			return;
		}
		if (spell.needsRelic()) {
			MythicFx.play(spell, pos, dir, entity);
			return;
		}
		if (flopfleee.projectmagus.magic.Props.isObjectSpell(spell)) {
			PropFx.play(spell, pos, dir, entity);
			return;
		}
		int colour = spell.colour;
		switch (spell) {
			case PHOENIX_RISE -> {
				shockwave(pos, 11, 3.2F, 1.1F, colour);
				ScreenFx.shake(pos, 1.6F, 16);
				if (entity != null) {
					add(pos, 15, (poses, out, t, age, camera, facing) -> {
						Vec3 at = entity.getPosition(age % 1).subtract(pos);
						poses.translate(at.x, at.y + 1.0, at.z);
						poses.rotateDegrees(Axis.YP, 180 - entity.getYRot());
						float beat = Mth.sin(age * 0.75F) * 34;
						for (int side : new int[] {-1, 1}) {
							for (int layer = 0; layer < 2; layer++) {
								poses.pushPose();
								poses.rotateDegrees(Axis.YP, side * (18 + layer * 10));
								poses.rotateDegrees(Axis.ZP, side * (beat + 8));
								float size = (1.15F - layer * 0.25F) * Draw.easeOutBack(t * 4);
								poses.scale(side, 1, 1);
								poses.translate(size, size * 0.8, 0.25);
								Draw.panel(poses, out, MagusRenderTypes.glow("wing"), size, size, 0, Draw.alpha(layer == 0 ? 0xFF6A18 : 0xFFD890, (1 - t * t)));
								poses.popPose();
							}
						}
						Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 1.5F, 0, Draw.alpha(colour, 0.5F * (1 - t)));
					});
				}
				burst(MagusParticles.WISP, pos.add(0, 0.4, 0), 34, 0.12, 0.3F, 0xFFE9A0, 0xFF3A08, 12);
			}
			case MOON_CHAKRAM -> {
				flare(pos, 6, 1.2F, colour);
				burst(MagusParticles.SHARD, pos, 16, 0.14, 0.15F, 0xFFFFFF, 0x7C90FF, 9);
				ScreenFx.shake(pos, 0.9F, 12);
			}
			case WILL_O_WISPS -> {
				flare(pos, 9, 2.2F, colour);
				add(pos, 9, (poses, out, t, age, camera, facing) -> Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 2.2F * Draw.easeOut(t), 0, Draw.alpha(0xD8FFF0, 1 - t)));
				burst(MagusParticles.WISP, pos, 26, 0.16, 0.26F, 0xF0FFF8, 0x20B088, 10);
				ScreenFx.shake(pos, 1.4F, 14);
			}
			case STONE_FORM -> {
				boolean struck = dir.lengthSqr() > 1.0E-6 && dir.y > 0.005 && dir.horizontalDistanceSqr() < 1.0E-6;
				for (int i = 0; i < (struck ? 12 : 34); i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					Vec3 at = struck ? pos.add(scatter(0.3)) : pos.add(onRing(a, 0.6, RANDOM.nextFloat() * 1.9));
					MagusParticle.of(MagusParticles.SMOKE, at).solid().speed(onRing(a, 0.07, 0.02)).tint(0xA8A296).size(0.3F, 0.7F).alpha(0.55F).life(14 + RANDOM.nextInt(8)).drag(0.88F).spin(0.05F).spawn();
				}
				if (struck) {
					burst(MagusParticles.SPARK, pos, 10, 0.12, 0.1F, 0xFFF4D8, 0xFFA040, 6);
				}
				ScreenFx.shake(pos, struck ? 0.6F : 1.3F, 12);
			}
			case ORBIT_WARDS -> {
				flare(pos, 8, 1.7F, colour);
				burst(MagusParticles.SHARD, pos, 30, 0.17, 0.2F, 0xFFF0CC, colour, 11);
				ScreenFx.shake(pos, 1.2F, 12);
			}
			case TRADING_PLACES -> {
				for (Vec3 end : new Vec3[] {pos, pos.add(dir)}) {
					flare(end.add(0, 1, 0), 9, 2.0F, colour);
					shockwave(end, 9, 2.0F, 0.5F, colour);
					burst(MagusParticles.SPARK, end.add(0, 1, 0), 20, 0.13, 0.15F, 0xFFFFFF, colour, 9);
				}
				// Two streams pass each other on the way.
				Vec3 side = dir.cross(new Vec3(0, 1, 0)).normalize();
				add(pos.add(0, 1, 0), 10, (poses, out, t, age, camera, facing) -> {
					for (int way : new int[] {-1, 1}) {
						List<Vec3> path = new java.util.ArrayList<>();
						for (int i = 0; i <= 12; i++) {
							double k = i / 12.0;
							path.add(dir.scale(k).add(side.scale(way * Math.sin(k * Math.PI) * 1.4)));
						}
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), path, camera, 0.22F * (1 - t), 0.22F * (1 - t), Draw.alpha(way > 0 ? 0xFFFFFF : colour, 1 - t), Draw.alpha(colour, 1 - t));
					}
				});
				ScreenFx.shake(pos.add(dir), 1.6F, 14);
			}
			case HUSH -> {
				float yaw = yaw(dir);
				float pitch = (float) (Mth.atan2(dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG);
				for (int i = 0; i < 5; i++) {
					int delay = i * 2;
					add(pos.add(0, -0.2, 0), 15 + delay, (poses, out, t, age, camera, facing) -> {
						float k = Mth.clamp((age - delay) / 14, 0, 1);
						if (k <= 0) {
							return;
						}
						Vec3 at = dir.scale(0.8 + 8 * k);
						poses.translate(at.x, at.y, at.z);
						poses.rotateDegrees(Axis.YP, yaw);
						poses.rotateDegrees(Axis.XP, -pitch);
						float r = 0.5F + 4.2F * k;
						Draw.panel(poses, out, MagusRenderTypes.haze("sound_wave"), r, r, 0, Draw.alpha(0x1A1C26, 0.65F * (1 - k)));
						Draw.panel(poses, out, MagusRenderTypes.glow("ring"), r, r, 0, Draw.alpha(colour, 0.7F * (1 - k)));
					});
				}
				if (entity != null) {
					ScreenFx.shake(pos, 0.7F, 14);
				}
			}
			case THORN_CIRCLE -> {
				burst(MagusParticles.SHARD, pos, 18, 0.12, 0.16F, 0xC8E89A, 0x3E6B2A, 10);
				flare(pos, 6, 0.9F, 0x9BE85C);
			}
			case DAMOCLES -> {
				if (dir.lengthSqr() > 1) { // hung
					flare(pos.add(0, 3.3, 0), 10, 1.6F, colour);
					return;
				}
				ScreenFx.flash(pos, 0xE8ECFF, 0.25F, 16);
				ScreenFx.shake(pos, 3.4F, 22);
				shockwave(pos, 11, 3.4F, 1.2F, colour);
				debris(pos, 44, 2.4F);
				add(pos.add(0, 0.05, 0), 26, (poses, out, t, age, camera, facing) -> Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), 1.9F, 70, Draw.alpha(colour, 1 - t)));
				burst(MagusParticles.SPARK, pos.add(0, 0.4, 0), 24, 0.22, 0.14F, 0xFFFFFF, 0x9CA8FF, 9);
			}
			case THOUSAND_HANDS -> {
				boolean last = dir.length() > 1.5;
				Vec3 way = dir.normalize();
				Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();
				float yaw = yaw(way);
				float pitch = (float) (Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
				for (int i = 0; i < (last ? 1 : 5); i++) {
					Vec3 from = last ? Vec3.ZERO : side.scale(RANDOM.triangle(0, 1.3)).add(0, RANDOM.triangle(0, 0.9), 0);
					float tilt = last ? 0 : (float) RANDOM.triangle(0, 34);
					float size = last ? 1.5F : 0.5F + RANDOM.nextFloat() * 0.25F;
					boolean left = RANDOM.nextBoolean();
					add(pos.add(from), last ? 11 : 6, (poses, out, t, age, camera, facing) -> {
						Vec3 at = way.scale(0.7 + (last ? 3.4 : 2.4) * Draw.easeOut(t));
						poses.translate(at.x, at.y, at.z);
						poses.rotateDegrees(Axis.YP, yaw);
						poses.rotateDegrees(Axis.XP, -pitch);
						poses.scale(left ? -1 : 1, 1, 1);
						Draw.panel(poses, out, MagusRenderTypes.glow("palm"), size, size, tilt, Draw.alpha(last ? 0xFFE8D0 : colour, 1 - t * t));
					});
				}
				if (last) {
					blastRing(pos.add(way.scale(2.4)), way, 11, 2.8F, 0xFFF0DC);
					ScreenFx.shake(pos, 2.6F, 16);
				} else {
					ScreenFx.shake(pos, 0.5F, 9);
				}
			}
			case COUNTERSPELL -> {
				boolean caught = dir.length() > 1.05;
				Vec3 hand = pos.add(dir.normalize().scale(0.8)).add(0, -0.25, 0);
				float yaw = yaw(dir);
				add(hand, 9, (poses, out, t, age, camera, facing) -> {
					poses.rotateDegrees(Axis.YP, yaw);
					Draw.panel(poses, out, MagusRenderTypes.glow("mandala_heart"), 0.75F * Draw.easeOut(t * 2), 0.75F * Draw.easeOut(t * 2), age * 30, Draw.alpha(colour, 1 - t));
				});
				if (!caught) {
					return;
				}
				Vec3 there = pos.add(dir);
				add(hand, 8, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, there.subtract(hand)), camera, 0.12F * (1 - t), 0.3F * (1 - t), Draw.alpha(0xFFFFFF, 1 - t), Draw.alpha(colour, 1 - t)));
				// Their spell falls apart into the letters it was made of.
				for (int i = 0; i < 46; i++) {
					MagusParticle.of(MagusParticles.RUNE, there.add(scatter(0.4))).speed(scatter(0.13)).tint(0xFFFFFF, colour).size(0.26F, 0.05F).life(16 + RANDOM.nextInt(16)).gravity(0.25F).spin(0.2F).spawn();
				}
				add(there, 14, (poses, out, t, age, camera, facing) -> {
					Draw.sprite(poses, out, MagusRenderTypes.glow("mandala_mirror"), facing, Vec3.ZERO, 1.6F * (1 - Draw.easeOut(t)) + 0.1F, age * 40, Draw.alpha(colour, 1 - t));
					Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 2.0F * Draw.easeOut(t), 0, Draw.alpha(0xFFFFFF, 1 - t));
				});
				ScreenFx.shake(there, 1.8F, 16);
			}
			case SHADOW_SWIM -> {
				for (int i = 0; i < 34; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 0.4, 0.1))).solid().speed(onRing(a, 0.06, 0.08 + RANDOM.nextFloat() * 0.16)).tint(0x0C0818).size(0.4F, 0.1F).alpha(0.9F).life(14 + RANDOM.nextInt(10)).gravity(0.4F).spawn();
				}
				shockwave(pos, 9, 1.9F, 0, colour);
			}
			case ECHO_OF_PAIN -> {
				boolean marking = dir.lengthSqr() > 1;
				flare(pos, 7, marking ? 1.1F : 2.2F, colour);
				for (int i = 0; i < (marking ? 1 : 3); i++) {
					int delay = i * 3;
					add(pos, 9 + delay, (poses, out, t, age, camera, facing) -> {
						float k = Mth.clamp((age - delay) / 9, 0, 1);
						Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 2.4F * Draw.easeOut(k), 0, Draw.alpha(colour, k <= 0 ? 0 : 1 - k));
					});
				}
				if (!marking) {
					burst(MagusParticles.SHARD, pos, 26, 0.18, 0.18F, 0xFFD0DC, 0x8A0A34, 10);
					ScreenFx.shake(pos, 2.0F, 16);
				}
			}
			case SYMPATHY -> {
				flare(pos, 8, 1.2F, 0xFF6A5A);
				for (int i = 0; i < 16; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(dir.scale(RANDOM.nextFloat()))).speed(scatter(0.03)).tint(0xFFFFFF, colour).size(0.14F, 0).life(12).spawn();
				}
			}
			case UPSIDE_DOWN -> {
				shockwave(pos, 12, 4.4F, 0.8F, colour);
				debris(pos, 40, 2.0F);
				ScreenFx.shake(pos, 2.6F, 20);
			}
			case PUPPET_STRINGS -> {
				flare(pos, 7, 1.3F, colour);
				burst(MagusParticles.SPARK, pos, 16, 0.08, 0.12F, 0xFFFFFF, colour, 9);
			}
			case SANCTUARY -> {
				shockwave(pos, 18, 4.2F, 1.6F, 0xFFE9A0);
				flare(pos.add(0, 1, 0), 14, 2.8F, colour);
				ScreenFx.flash(pos, 0xFFF6D8, 0.2F, 12);
			}
			case SHADOW_HOUNDS -> {
				burst(MagusParticles.SHARD, pos, 14, 0.13, 0.16F, 0xE0D8FF, 0x2A1E5A, 9);
				flare(pos, 5, 0.8F, 0x9C8CFF);
				ScreenFx.shake(pos, 1.0F, 12);
			}
			case DOORWAYS -> {
				flare(pos, 7, 1.5F, colour);
				for (int i = 0; i < 26; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(scatter(0.3))).speed(dir.scale(0.12).add(scatter(0.1))).tint(0xFFF0C8, colour).size(0.12F, 0).life(12 + RANDOM.nextInt(10)).gravity(0.6F).bounce().spawn();
				}
			}
			case STARFALL -> {
				flare(pos.add(0, 0.4, 0), 7, 1.7F, colour);
				shockwave(pos, 9, 1.8F, 0.6F, 0xFFE0F8);
				burst(MagusParticles.SPARK, pos.add(0, 0.3, 0), 14, 0.17, 0.15F, 0xFFFFFF, 0xFF7AD8, 10);
				debris(pos, 10, 1.6F);
				ScreenFx.shake(pos, 1.0F, 14);
			}
			case UNMAKING -> {
				if (dir.length() < 0.1) { // it has stopped following them
					Vec3 line = dir.normalize().scale(Spell.UNMAKING.range);
					add(pos.add(0, -0.25, 0), 6, (poses, out, t, age, camera, facing) -> {
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(line.scale(0.03), line), camera, 0.07F + 0.1F * t, 0.07F + 0.1F * t, Draw.alpha(0xFF6A6A, 1), Draw.alpha(0xFFFFFF, 1));
						Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, line.scale(0.03), 1.5F + t, 0, Draw.alpha(0xFFFFFF, 1));
					});
					return;
				}
				ScreenFx.flash(pos, 0xFFFFFF, 0.75F, 40);
				ScreenFx.shake(pos, 5.0F, 40);
				Vec3 way = dir.normalize();
				add(pos, 17, (poses, out, t, age, camera, facing) -> {
					float thin = 1 - Draw.easeOut(t);
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, dir), camera, 2.0F * thin, 2.0F * thin, Draw.alpha(0x9CE8FF, 0.7F * (1 - t)), Draw.alpha(0x9CE8FF, 0.7F * (1 - t)));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, dir), camera, 1.05F * thin, 1.05F * thin, Draw.alpha(0xFFFFFF, 1), Draw.alpha(0xFFFFFF, 1));
					Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 2.4F * thin, 0, Draw.alpha(0xFFFFFF, 1));
				});
				double length = dir.length();
				for (double d = 2; d < length; d += 5) {
					blastRing(pos.add(way.scale(d)), way, 10 + (int) (d / 5), 1.6F, 0xDDF8FF);
				}
				// What it touched comes apart into motes, and they drift backwards.
				for (int i = 0; i < 120; i++) {
					Vec3 at = pos.add(way.scale(RANDOM.nextFloat() * length)).add(scatter(0.35));
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SHARD : MagusParticles.SPARK, at).speed(way.scale(-0.05).add(scatter(0.05))).tint(0xFFFFFF, 0x8CDCFF).size(0.17F, 0).life(20 + RANDOM.nextInt(26)).drag(0.95F).spin(0.1F).spawn();
				}
			}
			case INNER_SANCTUM -> {
				ScreenFx.flash(pos, 0x2A1058, 0.7F, 20);
				ScreenFx.shake(pos, 3.0F, 26);
				shockwave(pos, 16, 9.5F, 3.0F, colour);
				for (int i = 0; i < 70; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.RUNE, pos.add(onRing(a, 1 + RANDOM.nextFloat() * 7, 0.1))).speed(new Vec3(0, 0.04 + RANDOM.nextFloat() * 0.1, 0)).tint(0xFFFFFF, colour).size(0.24F, 0.04F).life(30 + RANDOM.nextInt(26)).spin(0.05F).spawn();
				}
			}
			default -> {
			}
		}
	}

	/** Chunks of whatever the ground is made of. */
	static void debris(Vec3 pos, int count, float kick) {
		BlockState ground = blockNear(pos.add(0, 0.2, 0), new Vec3(0, -1, 0));
		for (int i = 0; i < (ground == null ? 0 : count); i++) {
			double a = RANDOM.nextFloat() * Mth.TWO_PI;
			Vec3 at = pos.add(onRing(a, 0.3 + RANDOM.nextFloat() * 0.9, 0.2));
			Minecraft.getInstance().level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y, at.z, Math.cos(a) * kick, kick + RANDOM.nextFloat() * kick, Math.sin(a) * kick);
		}
	}

	/** Once a tick while a cast is winding up. */
	static void casting(Entity caster, Spell spell, int tick) {
		if (spell.isDark()) {
			HellFx.casting(caster, spell, tick);
			return;
		}
		if (spell.isHoly()) {
			HolyFx.casting(caster, spell, tick);
			return;
		}
		if (spell.needsRelic()) {
			MythicFx.casting(caster, spell, tick);
			return;
		}
		if (flopfleee.projectmagus.magic.Props.isObjectSpell(spell)) {
			PropFx.casting(caster, spell, tick);
			return;
		}
		Vec3 centre = caster.position().add(0, caster.getBbHeight() * 0.6, 0);
		switch (spell) {
			case UNMAKING -> {
				if (tick < spell.windup - 5) {
					// The world is pulled into a point, and a hairline shows where it will go.
					float power = (float) tick / spell.windup;
					add(caster.getEyePosition().add(0, -0.25, 0), 1, (poses, out, t, age, camera, facing) -> {
						Vec3 look = caster.getViewVector(age % 1);
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(look.scale(1.2), look.scale(Spell.UNMAKING.range)), camera, 0.03F + 0.03F * power, 0.03F, Draw.alpha(0xFFFFFF, 0.35F + 0.5F * power), Draw.alpha(0x8CDCFF, 0.3F));
						Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, look.scale(1.1), 0.4F + 1.1F * power, 0, Draw.alpha(0xDDF8FF, 0.8F));
						Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, look.scale(1.1), 0.5F + 1.2F * power, tick * 9, Draw.alpha(0xFFFFFF, 0.9F));
					});
					Vec3 focus = caster.getEyePosition().add(caster.getLookAngle().scale(1.1)).add(0, -0.25, 0);
					for (int i = 0; i < 5; i++) {
						Vec3 from = focus.add(scatter(1).normalize().scale(1.5 + RANDOM.nextFloat() * 1.5));
						MagusParticle.of(MagusParticles.STREAK, from).speed(focus.subtract(from).scale(0.1)).pulledTo(focus, 0.03F).tint(0xFFFFFF, 0x8CDCFF).size(0.1F, 0.02F).life(9).spawn();
					}
				}
			}
			case DAMOCLES, STARFALL -> {
				if (tick < spell.windup) {
					MagusParticle.of(MagusParticles.SPARK, centre.add(0, 1.6, 0).add(scatter(0.25))).speed(new Vec3(0, 0.16, 0)).tint(0xFFFFFF, spell.colour).size(0.15F, 0).life(12).spawn();
				}
			}
			case TIDEBREAKER -> {
				for (int i = 0; i < 4 && tick < spell.windup; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.WISP, caster.position().add(onRing(a, 2.2, 0.15))).speed(onRing(a, -0.17, 0.01)).tint(0xD8F2FF, 0x1C6CD0).size(0.22F, 0.08F).life(12).spawn();
				}
			}
			case INNER_SANCTUM -> {
				for (int i = 0; i < 4 && tick < spell.windup; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					MagusParticle.of(MagusParticles.SMOKE, caster.position().add(onRing(a, 3 + RANDOM.nextFloat() * 2, 0.1))).solid().speed(onRing(a, -0.16, 0.02)).tint(0x1A0C38).size(0.6F, 0.2F).alpha(0.7F).life(20).spin(0.05F).spawn();
				}
			}
			default -> {
			}
		}
	}

	/** Once a tick for everything conjured. */
	static void shed(ConjuredEntity magic) {
		Spell spell = magic.spell();
		if (spell == null || magic.stage() == ConjuredEntity.ENDING) {
			return;
		}
		Vec3 pos = magic.position();
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		int colour = spell.colour;
		switch (spell) {
			case STONE_FORM, SHADOW_SWIM -> {
				if (magic.getOwner() != null) {
					FxWorld.hide(magic.getOwner());
				}
				if (spell == Spell.SHADOW_SWIM) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 0.6, 0.08))).solid().speed(new Vec3(0, 0.03, 0)).tint(0x120C24).size(0.3F, 0.05F).alpha(0.8F).life(14).spawn();
				}
			}
			case MOON_CHAKRAM -> {
				for (int i = 0; i < 3; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a + i * 2, 0.8, 0))).speed(onRing(a + i * 2 + 1.6, 0.1, 0)).tint(0xFFFFFF, 0x7C90FF).size(0.12F, 0).life(10).spawn();
				}
			}
			case TIDEBREAKER -> {
				Vec3 along = Vec3.directionFromRotation(0, magic.getYRot());
				Vec3 across = along.cross(new Vec3(0, 1, 0));
				for (int i = 0; i < 9; i++) {
					Vec3 at = pos.add(across.scale(RANDOM.triangle(0, 2.6))).add(0, 0.6 + RANDOM.nextFloat() * 0.5, 0);
					MagusParticle.of(MagusParticles.WISP, at).speed(along.scale(0.3).add(scatter(0.05)).add(0, 0.1, 0)).tint(0xFFFFFF, 0x4FA8F0).size(0.17F, 0.03F).alpha(0.8F).life(12 + RANDOM.nextInt(8)).gravity(0.8F).spawn();
				}
			}
			case WILL_O_WISPS -> {
				if (RANDOM.nextBoolean()) {
					MagusParticle.of(MagusParticles.WISP, pos.add(0, 0.35, 0).add(scatter(0.1))).speed(new Vec3(0, 0.04, 0)).tint(0xE8FFF6, 0x20B088).size(0.14F, 0).life(16).spawn();
				}
			}
			case THORN_CIRCLE -> {
				Vec3 at = pos.add(onRing(a, ConjuredEntity.THORN_RADIUS, 0.1 + RANDOM.nextFloat()));
				MagusParticle.of(MagusParticles.SHARD, at).solid().speed(scatter(0.015).add(0, 0.02, 0)).tint(0x5F8A3C).size(0.11F, 0.07F).life(26).gravity(0.08F).spin(0.1F).spawn();
			}
			case UPSIDE_DOWN -> {
				for (int i = 0; i < 4; i++) {
					Vec3 at = pos.add(onRing(a + i * 1.7, RANDOM.nextFloat() * ConjuredEntity.FLIP_RADIUS, 0.1));
					MagusParticle.of(i == 0 ? MagusParticles.SHARD : MagusParticles.STREAK, at).speed(new Vec3(0, magic.stage() == ConjuredEntity.LIVE ? 0.4 : 0.06, 0)).tint(0xF0E8FF, colour).size(0.15F, 0.02F).life(16).drag(1).spawn();
				}
			}
			case SANCTUARY -> {
				for (int i = 0; i < 2; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a + i, RANDOM.nextFloat() * ConjuredEntity.TRUCE_RADIUS, 0.1))).speed(new Vec3(0, 0.05 + RANDOM.nextFloat() * 0.04, 0)).tint(0xFFFFFF, 0xFFD870).size(0.12F, 0).life(30).spawn();
				}
			}
			case SHADOW_HOUNDS -> {
				Vec3 behind = Vec3.directionFromRotation(0, magic.getYRot()).scale(-0.6);
				MagusParticle.of(MagusParticles.SMOKE, pos.add(behind).add(scatter(0.12)).add(0, 0.5, 0)).solid().speed(scatter(0.01)).tint(0x2A1E50).size(0.22F, 0.04F).alpha(0.6F).life(10).spawn();
			}
			case DOORWAYS -> {
				Vec3 across = Vec3.directionFromRotation(0, magic.getYRot() + 90);
				for (int i = 0; i < 3; i++) {
					double b = a + i * 2;
					Vec3 out = across.scale(Math.cos(b)).add(0, Math.sin(b) * 1.25, 0);
					Vec3 spin = across.scale(-Math.sin(b)).add(0, Math.cos(b), 0);
					MagusParticle.of(MagusParticles.SPARK, pos.add(0, 0.62, 0).add(out)).speed(spin.scale(0.14).add(out.scale(0.05))).tint(0xFFF4D0, colour).size(0.1F, 0).life(10 + RANDOM.nextInt(8)).gravity(0.5F).spawn();
				}
			}
			case INNER_SANCTUM -> {
				for (int i = 0; i < 2; i++) {
					MagusParticle.of(i == 0 ? MagusParticles.RUNE : MagusParticles.SPARK, pos.add(onRing(a + i, RANDOM.nextFloat() * 8.5, 0.2 + RANDOM.nextFloat() * 3))).speed(new Vec3(0, 0.02, 0)).tint(0xFFFFFF, colour).size(0.15F, 0.03F).life(34).spin(0.03F).spawn();
				}
			}
			default -> {
			}
		}
	}
}
