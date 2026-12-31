package flopfleee.projectmagus.client.fx;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.DarkEntity;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.ritual.BloodCircleEntity;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

/** Blood, black smoke and red light: everything to do with the dark arts. */
public final class HellFx {
	public static final int BLOOD = 0xC01020;
	private static final int CLOT = 0x4A0810;

	private HellFx() {
	}

	private static void smoke(Vec3 at, int count, double spread, float size, int life) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SMOKE, at.add(scatter(spread))).solid().speed(scatter(0.03).add(0, 0.05, 0)).tint(i % 4 == 0 ? 0x2C0810 : 0x0E060C).size(size, size * 2).alpha(0.7F).life(life + RANDOM.nextInt(life)).drag(0.93F).spin(0.05F).spawn();
		}
	}

	private static void drops(Vec3 at, int count, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, at).solid().speed(scatter(speed).add(0, speed, 0)).tint(i % 3 == 0 ? BLOOD : 0x7A0A14).size(0.11F, 0.05F).life(16 + RANDOM.nextInt(12)).gravity(1.1F).spin(0.2F).spawn();
		}
	}

	private static void embers(Vec3 at, int count, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, at.add(scatter(0.25))).speed(scatter(speed).add(0, speed * 0.8, 0)).tint(0xFF9A6A, BLOOD).size(i % 3 == 0 ? 0.14F : 0.34F, 0).life(14 + RANDOM.nextInt(14)).drag(0.92F).spawn();
		}
	}

	static void play(int what, Vec3 pos, Vec3 dir, Entity entity) {
		Vec3 middle = pos.add(0, 1, 0);
		switch (what) {
			case 1 -> {
				smoke(pos.add(0, 0.5, 0), 14, 0.35, 0.5F, 12);
				embers(pos, 10, 0.05);
			}
			case 2 -> {
				smoke(middle, 16, 0.35, 0.5F, 10);
				embers(middle, 8, 0.08);
			}
			case 3 -> { // the reckoning
				ScreenFx.flash(middle, BLOOD, 0.75F, 30);
				ScreenFx.shake(pos, 6, 36);
				shockwave(pos, 18, 7, 3, BLOOD);
				embers(middle, 80, 0.3);
				smoke(middle, 24, 0.7, 0.9F, 20);
				for (int i = 0; i < 7; i++) {
					// Something with too many fingers.
					double a = i * Mth.TWO_PI / 7;
					Vec3 root = onRing(a, 2.4, 0);
					add(pos, 22, (poses, out, t, age, camera, facing) -> {
						float up = Mth.sin(Math.min(1, t * 1.4F) * Mth.PI);
						Vec3 knuckle = onRing(a, 2.1, 2.2 * up);
						Vec3 tip = onRing(a, 2.1 - 1.7 * up, 1.5 * up);
						Draw.ribbon(poses, out, MagusRenderTypes.haze("streak"), List.of(root, root.lerp(knuckle, 0.5), knuckle, tip), camera, 0.32F, 0.06F, Draw.alpha(0x120408, up), Draw.alpha(0x3A0810, up));
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(root, root.lerp(knuckle, 0.5), knuckle, tip), camera, 0.09F, 0.02F, Draw.alpha(BLOOD, up), Draw.alpha(0xFF7A50, up));
					});
				}
			}
			case 4 -> { // a heart that isn't there
				ScreenFx.flash(middle, 0x000000, 0.5F, 20);
				shockwave(pos, 14, 5, 1.6F, 0xB8A898);
				flare(middle.add(0, 0.2, 0), 14, 3, BLOOD);
				smoke(middle, 20, 0.4, 0.6F, 16);
			}
			case 5 -> { // from the soul to the body
				add(pos, 9, (poses, out, t, age, camera, facing) -> {
					Draw.bolt(poses, out, Vec3.ZERO, dir, camera, 0.07F * (1 - t), 1, Spell.FLAY.colour, 1 - t, (long) (age / 2));
					Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, dir.scale(Math.min(1, t * 1.6)), 0.9F, 0, Draw.alpha(Spell.FLAY.colour, 1 - t));
				});
				flare(pos.add(dir), 8, 1.6F, Spell.FLAY.colour);
				for (int i = 0; i < 10; i++) {
					MagusParticle.of(MagusParticles.WISP, pos).speed(scatter(0.09)).tint(0xFFFFFF, Spell.FLAY.colour).size(0.26F, 0).life(12).drag(0.9F).spawn();
				}
			}
			case 6 -> drops(pos.add(0, 1.1, 0), 9, 0.07);
			case 7 -> {
				ScreenFx.flash(middle, BLOOD, 0.7F, 60);
				ScreenFx.shake(pos, 5, 50);
				shockwave(pos, 22, 9, 4, BLOOD);
				embers(middle, 110, 0.32);
				smoke(pos.add(0, 0.2, 0), 18, 2.2, 0.55F, 22);
				add(pos, 24, (poses, out, t, age, camera, facing) -> Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 3.4F * (1 - t * 0.5F), 2.4F * (1 - t), 14, age * 0.1F, 5, Draw.alpha(BLOOD, 0.8F * (1 - t)), Draw.alpha(0xFF7A50, 0)));
			}
			case 8 -> {
				ScreenFx.flash(middle, 0xFFF4D8, 0.8F, 60);
				shockwave(pos, 24, 9, 3, 0xFFF0C8);
				for (int i = 0; i < 90; i++) {
					MagusParticle.of(i % 3 == 0 ? MagusParticles.STREAK : MagusParticles.WISP, middle.add(scatter(0.5))).speed(scatter(0.08).add(0, 0.16, 0)).tint(0xFFFFFF, 0xFFE0A0).size(0.28F, 0).life(24 + RANDOM.nextInt(24)).drag(0.96F).spawn();
				}
				smoke(pos.add(0, 0.2, 0), 30, 1.4, 0.8F, 26); // on its way out
			}
			case 9 -> {
				ScreenFx.shake(pos, 3, 30);
				shockwave(pos, 12, 5, 1, CLOT);
				smoke(pos.add(0, 0.2, 0), 26, 1.9, 0.5F, 20);
				drops(pos.add(0, 0.3, 0), 30, 0.14);
			}
			default -> {
			}
		}
	}

	/** Devour closing on something. */
	static void eaten(Vec3 pos, Vec3 dir) {
		Spell eaten = Spell.byIndex((int) dir.x);
		int colour = eaten == null ? Spell.DEVOUR.colour : eaten.colour;
		flare(pos, 9, 2.2F, colour);
		ScreenFx.shake(pos, 2, 18);
		for (int i = 0; i < 40; i++) {
			Vec3 from = pos.add(scatter(1).normalize().scale(1.6 + RANDOM.nextFloat()));
			MagusParticle.of(i % 2 == 0 ? MagusParticles.STREAK : MagusParticles.WISP, from).speed(pos.subtract(from).scale(0.13)).pulledTo(pos, 0.05F).tint(0xFFFFFF, colour).size(0.24F, 0.02F).life(8).spawn();
		}
	}

	static void casting(Entity caster, Spell spell, int tick) {
		Vec3 feet = caster.position();
		Vec3 ahead = Vec3.directionFromRotation(0, caster.getYRot());
		if (tick >= spell.windup) {
			return;
		}
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		MagusParticle.of(MagusParticles.SMOKE, feet.add(onRing(a, 1.1, 0.1))).solid().speed(onRing(a + 1.7, 0.04, 0.05)).tint(0x120509).size(0.4F, 0.9F).alpha(0.7F).life(18).spin(0.05F).spawn();
		switch (spell) {
			case FLAY -> {
				Vec3 hand = feet.add(0, 1.3, 0).add(ahead.scale(-0.2)).add(ahead.z * -0.45, 0, ahead.x * 0.45);
				for (int i = 0; i < 3; i++) {
					Vec3 from = hand.add(scatter(0.6));
					MagusParticle.of(MagusParticles.WISP, from).speed(hand.subtract(from).scale(0.12)).tint(0xFFFFFF, spell.colour).size(0.2F, 0.02F).life(9).spawn();
				}
			}
			case BLOOD_PUPPET -> drops(feet.add(ahead.scale(0.6)).add(0, 0.9, 0), 3, 0.05);
			case BLACK_MASS -> embers(feet.add(onRing(a, 1.6, 0.05)), 3, 0.03);
			case LAST_RITES -> MagusParticle.of(MagusParticles.WISP, feet.add(onRing(a, 0.7, 0.2 + RANDOM.nextFloat()))).speed(new Vec3(0, 0.05, 0)).tint(0xFFFFFF, 0xFFD890).size(0.16F, 0).life(18).spawn();
			default -> {
			}
		}
	}

	static void shed(DarkEntity dark) {
		if (!dark.isLive() || dark.spell() == null) {
			return;
		}
		Vec3 pos = dark.position();
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		switch (dark.spell()) {
			case FLAY -> MagusParticle.of(MagusParticles.WISP, pos.add(onRing(a, 0.35, RANDOM.nextFloat() * 1.8))).speed(new Vec3(0, 0.04, 0)).tint(0xFFFFFF, Spell.FLAY.colour).size(0.18F, 0).life(16).spawn();
			case BLOOD_PUPPET -> {
				if (dark.tickCount == 1) {
					drops(pos.add(0, 1.1, 0), 24, 0.12);
				}
				drops(pos.add(0, 1.3, 0), 2, 0.05);
				if (dark.tickCount == DarkEntity.STRINGS) {
					Spell own = Spell.byIndex((int) dark.power());
					int colour = own == null ? BLOOD : own.colour;
					Vec3 middle = pos.add(0, 1, 0);
					flare(middle, 11, 4, colour);
					shockwave(pos, 12, 4, 1.4F, colour);
					ScreenFx.shake(pos, 3.4F, 26);
					drops(middle, 40, 0.2);
					for (int i = 0; i < 50; i++) {
						MagusParticle.of(i % 3 == 0 ? MagusParticles.STREAK : MagusParticles.WISP, middle).speed(scatter(0.24)).tint(0xFFFFFF, i % 2 == 0 ? colour : BLOOD).size(0.3F, 0).life(12 + RANDOM.nextInt(10)).drag(0.9F).spawn();
					}
				}
			}
			case BLACK_MASS -> {
				if (dark.tickCount == 1) {
					shockwave(pos, 14, 6, 1.4F, BLOOD);
					ScreenFx.shake(pos, 2.6F, 26);
				}
				Vec3 at = pos.add(onRing(a, RANDOM.nextFloat() * DarkEntity.MASS, 0.05));
				MagusParticle.of(MagusParticles.SPARK, at).speed(new Vec3(0, 0.05 + RANDOM.nextFloat() * 0.05, 0)).tint(0xFF9A6A, BLOOD).size(0.12F, 0).life(24).spawn();
				if (dark.tickCount % 3 == 0) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, DarkEntity.MASS - 0.2, 0.1))).solid().speed(onRing(a + 1.6, 0.03, 0.03)).tint(0x14060A).size(0.5F, 1.2F).alpha(0.6F).life(26).spin(0.04F).spawn();
				}
			}
			case DEVOUR -> {
				Entity owner = dark.getOwner();
				if (owner != null) {
					Vec3 mouth = owner.getEyePosition().add(owner.getLookAngle().scale(0.6));
					for (int i = 0; i < 6; i++) {
						Vec3 from = owner.getEyePosition().add(owner.getLookAngle().scale(2.6 + RANDOM.nextFloat() * 1.6)).add(scatter(0.9));
						MagusParticle.of(MagusParticles.STREAK, from).speed(mouth.subtract(from).scale(0.13)).pulledTo(mouth, 0.03F).tint(0xFFD0A0, Spell.DEVOUR.colour).size(0.14F, 0.02F).alpha(0.8F).life(9).spawn();
					}
				}
			}
			default -> {
			}
		}
	}

	static void shed(BloodCircleEntity circle) {
		if (circle.stage() != BloodCircleEntity.RUNNING) {
			return;
		}
		Vec3 pos = circle.position();
		float along = (float) circle.stageTick / BloodCircleEntity.LENGTH;
		ScreenFx.shake(pos, 0.3F + 0.8F * along, 30);
		for (int[] at : BloodCircleEntity.POINTS) {
			if (RANDOM.nextInt(3) == 0) {
				Vec3 flame = pos.add(at[0], 0.6, at[1]);
				MagusParticle.of(MagusParticles.WISP, flame).speed(new Vec3(-at[0] * 0.014, 0.05, -at[1] * 0.014)).tint(0xFF9A6A, BLOOD).size(0.24F, 0).life(24).spawn();
			}
		}
		for (int i = 0; i < 2 + 6 * along; i++) {
			double a = RANDOM.nextFloat() * Mth.TWO_PI;
			double r = RANDOM.nextFloat() * 3.5;
			// It goes up instead of down.
			MagusParticle.of(MagusParticles.SHARD, pos.add(onRing(a, r, 0.05))).solid().speed(new Vec3(0, 0.03 + 0.07 * along, 0)).tint(0x8A0C16).size(0.07F, 0.04F).life(26).gravity(-0.05F).spin(0.1F).spawn();
		}
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		MagusParticle.of(MagusParticles.SMOKE, pos.add(onRing(a, 3.6, 0.1))).solid().speed(onRing(a + 1.7, 0.09, 0.02 + 0.05 * along)).tint(0x16060A).size(0.5F, 1.4F).alpha(0.6F).life(30).drag(0.97F).spin(0.04F).spawn();
	}
}
