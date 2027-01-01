package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.FxWorld.*;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.HolyEntity;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Vow;
import flopfleee.projectmagus.ritual.DawnCircleEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Bursts and loose particles for anything to do with vows. */
public final class HolyFx {
	private static final int GOLD = 0xFFC860;
	private static final int PALE = 0xFFF4D8;

	private HolyFx() {
	}

	/** Feathers: white, slow, and in no hurry to come down. */
	static void feathers(Vec3 at, int count, double spread, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, at.add(scatter(spread))).solid().speed(scatter(speed).add(0, speed * 0.6, 0)).tint(0xFFFFFF, 0xE8E0D0).size(0.14F, 0.05F).life(28 + RANDOM.nextInt(26)).drag(0.88F).gravity(0.02F).spin(0.12F).spawn();
		}
	}

	static void motes(Vec3 at, int count, double spread, int colour, double rise) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, at.add(scatter(spread))).speed(new Vec3(0, rise * (0.5 + RANDOM.nextFloat()), 0).add(scatter(0.01))).tint(0xFFFFFF, colour).size(0.15F, 0).life(18 + RANDOM.nextInt(18)).spawn();
		}
	}

	public static void play(int what, Vec3 pos, Vec3 dir, Entity entity) {
		Vec3 middle = pos.add(0, 1, 0);
		int colour = Vow.ALL[Mth.clamp((int) dir.x, 0, Vow.ALL.length - 1)].colour;
		switch (what) {
			case 1 -> { // it strains
				shockwave(pos, 10, 1.6F, 0.6F, colour);
				motes(middle, 10, 0.4, colour, 0.02);
			}
			case 2 -> { // it breaks
				flare(middle, 9, 2.6F, colour);
				ScreenFx.flash(middle, colour, 0.35F, 10);
				for (int i = 0; i < 46; i++) {
					MagusParticle.of(MagusParticles.SHARD, middle).speed(scatter(0.17)).tint(0xFFFFFF, colour).size(0.17F, 0.03F).life(18 + RANDOM.nextInt(20)).gravity(0.5F).drag(0.95F).spin(0.3F).spawn();
				}
				for (int i = 0; i < 12; i++) {
					MagusParticle.of(MagusParticles.SMOKE, middle.add(scatter(0.3))).solid().speed(scatter(0.03)).tint(0x8A8478).size(0.4F, 0.9F).alpha(0.4F).life(30).spin(0.04F).spawn();
				}
			}
			case 3 -> { // somebody has said their name
				ScreenFx.flash(middle, PALE, 0.5F, 12);
				shaft(pos, 90, 2.4F, GOLD);
				feathers(pos.add(0, 5, 0), 40, 1.6, 0.03);
			}
			case 4 -> { // they let somebody be
				shockwave(pos, 16, 2.2F, 0.8F, Vow.MERCY.colour);
				motes(middle, 26, 0.5, Vow.MERCY.colour, 0.06);
			}
			case 5 -> { // that was a spell, a moment ago
				flare(pos, 7, 0.9F, 0xB8C8FF);
				feathers(pos, 12, 0.15, 0.06);
			}
			case 6 -> { // light, landing on somebody
				flare(pos, 10, 3.2F, GOLD);
				ScreenFx.shake(pos, 2.2F, 22);
				for (int i = 0; i < 34; i++) {
					MagusParticle.of(i % 2 == 0 ? MagusParticles.STREAK : MagusParticles.SPARK, pos).speed(dir.scale(0.16 + RANDOM.nextFloat() * 0.3).add(scatter(0.13))).tint(0xFFFFFF, GOLD).size(0.24F, 0).life(9 + RANDOM.nextInt(10)).drag(0.9F).spawn();
				}
			}
			case 8 -> { // going up
				shaft(pos, (int) dir.x + 12, 2.2F, GOLD);
				feathers(pos.add(0, 7, 0), 50, 1.6, 0.03);
				for (int i = 0; i < (int) dir.x; i += 3) {
					later(i, () -> motes(entity == null ? pos : entity.position(), 6, 0.9, GOLD, 0.16));
				}
				later((int) dir.x - 8, () -> ScreenFx.flash(entity == null ? pos : entity.position(), 0xFFFFFF, 1, 30));
			}
			case 9 -> { // back, and blessed
				ScreenFx.flash(middle, 0xFFFFFF, 0.9F, 40);
				shaft(pos, 110, 3, GOLD);
				shockwave(pos, 24, 9, 2, GOLD);
				feathers(pos.add(0, 4, 0), 70, 2, 0.05);
				motes(middle, 60, 1.2, GOLD, 0.1);
			}
			case 10 -> { // not today
				ScreenFx.flash(middle, 0xFFFFFF, 0.8F, 30);
				feathers(middle, 40, 0.8, 0.08);
				flare(middle, 12, 4, PALE);
			}
			case 7 -> { // sworn
				ScreenFx.flash(middle, PALE, 0.45F, 14);
				shockwave(pos, 20, 6, 1.6F, GOLD);
				shaft(pos, 50, 3.2F, PALE);
				motes(middle, 60, 1.3, GOLD, 0.1);
				feathers(pos.add(0, 3, 0), 26, 1.4, 0.04);
			}
			default -> {
			}
		}
	}

	/** Light, straight down, out of nowhere. */
	static void shaft(Vec3 pos, int life, float radius, int colour) {
		add(pos, life, (poses, out, t, age, camera, facing) -> {
			float shown = Mth.clamp(age / 8, 0, 1) * Mth.clamp((1 - t) * 3, 0, 1);
			for (int i = 0; i < 3; i++) {
				float r = radius * (1 - 0.3F * i);
				Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r * 1.3F, 40, age * 0.004F * (i + 1), 5 + 2 * i, Draw.alpha(i == 2 ? 0xFFFFFF : colour, (0.14F + 0.12F * i) * shown), Draw.alpha(0xFFFFFF, 0));
			}
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_dawn"), radius * 1.4F, age, Draw.alpha(colour, 0.7F * shown));
		});
	}

	static void casting(Entity caster, Spell spell, int tick) {
		if (tick >= spell.windup) {
			if (spell == Spell.LANCE_OF_DAWN && tick < spell.windup + spell.active) {
				Vec3 at = caster.position().add(0, 1, 0);
				for (int i = 0; i < 5; i++) {
					MagusParticle.of(MagusParticles.STREAK, at.add(scatter(0.4))).speed(Vec3.directionFromRotation(0, caster.getYRot()).scale(-0.18).add(scatter(0.03))).tint(0xFFFFFF, GOLD).size(0.2F, 0).life(10).spawn();
				}
			}
			return;
		}
		Vec3 feet = caster.position();
		Vec3 ahead = Vec3.directionFromRotation(0, caster.getYRot());
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		switch (spell) {
			case LANCE_OF_DAWN -> { // where it is going to go
				float along = 9 * Mth.clamp((float) tick / (spell.windup - 2), 0, 1);
				for (int i = 0; i < 4; i++) {
					MagusParticle.of(MagusParticles.SPARK, feet.add(ahead.scale(1 + RANDOM.nextFloat() * along)).add(0, 0.1, 0)).speed(new Vec3(0, 0.02, 0)).tint(0xFFFFFF, GOLD).size(0.16F, 0).life(8).spawn();
				}
			}
			case ARCHANGELS_SWORD -> {
				Vec3 hands = feet.add(0, 1.2, 0).add(ahead.scale(-0.5)).add(ahead.z * -0.7, 0, ahead.x * 0.7);
				for (int i = 0; i < 5; i++) {
					Vec3 along = hands.add(ahead.scale(-RANDOM.nextFloat() * 2.6)).add(0, RANDOM.nextFloat() * 0.6, 0);
					MagusParticle.of(MagusParticles.WISP, along).speed(new Vec3(0, 0.07, 0).add(scatter(0.02))).tint(0xFFF2C8, 0xFF6A18).size(0.4F, 0).life(11).spawn();
				}
				Vec3 rim = feet.add(onRing(a, 7, 0.1));
				MagusParticle.of(MagusParticles.SPARK, rim).speed(new Vec3(0, 0.03, 0)).tint(0xFFFFFF, 0xFF8A30).size(0.2F, 0).life(14).spawn();
			}
			case OPEN_HANDS -> {
				for (int side = -1; side <= 1; side += 2) {
					motes(feet.add(0, 1.3, 0).add(ahead.scale(0.3)).add(ahead.z * -0.6 * side, 0, ahead.x * 0.6 * side), 2, 0.1, PALE, 0.03);
				}
			}
			default -> MagusParticle.of(MagusParticles.WISP, feet.add(onRing(a, 0.8, 0.2 + RANDOM.nextFloat()))).speed(new Vec3(0, 0.05, 0)).tint(0xFFFFFF, spell.colour).size(0.16F, 0).life(16).spawn();
		}
	}

	static void shed(HolyEntity holy) {
		if (holy.stage() != HolyEntity.LIVE) {
			if (holy.stageTick == 1 && holy.kind() == HolyEntity.Kind.BIRD) {
				feathers(holy.position(), 7, 0.08, 0.05);
			}
			return;
		}
		Vec3 pos = holy.position();
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		switch (holy.kind()) {
			case BANNER -> {
				if (holy.tickCount == 2) {
					shockwave(pos, 14, (float) HolyEntity.SHELTER * 1.3F, 1.2F, GOLD);
					ScreenFx.shake(pos, 2, 18);
					ArcanaFx.debris(pos, 14, 0.12F);
				}
				motes(pos.add(onRing(a, RANDOM.nextFloat() * HolyEntity.SHELTER, 0.1)), 1, 0.1, 0xFF9A6A, 0.05);
			}
			case HAND -> {
				if (holy.tickCount == 1) {
					motes(pos.add(0, 1, 0), 24, 0.5, 0xA8F0D8, 0.06);
				}
			}
			case HUSH -> {
				if (holy.tickCount == 1) {
					ScreenFx.flash(pos, 0xB8C8FF, 0.25F, 12);
				}
			}
			case SWORD -> {
				if (holy.tickCount <= 6) {
					float along = holy.getYRot() + 110 - 220 * Draw.easeOut(holy.tickCount / 5F);
					for (int i = 0; i < 22; i++) {
						Vec3 out = Vec3.directionFromRotation(0, along + RANDOM.nextFloat() * 50);
						MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, pos.add(out.scale(1.5 + RANDOM.nextFloat() * 5.5)).add(0, 0.7, 0)).speed(new Vec3(0, 0.05, 0).add(scatter(0.03))).tint(0xFFF2C8, 0xFF5A10).size(0.42F, 0).life(10 + RANDOM.nextInt(12)).spawn();
					}
				}
			}
			case BIRD -> {
				if (RANDOM.nextInt(3) == 0) {
					MagusParticle.of(MagusParticles.SPARK, pos).speed(scatter(0.01)).tint(0xFFFFFF, GOLD).size(0.1F, 0).life(12).spawn();
				}
			}
			default -> {
			}
		}
	}

	static void shed(DawnCircleEntity circle) {
		if (circle.stage() != DawnCircleEntity.RUNNING) {
			return;
		}
		int colour = circle.rite().vow == null ? PALE : circle.rite().vow.colour;
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		motes(circle.position().add(onRing(a, RANDOM.nextFloat() * 3, 0.1)), 2, 0.1, colour, 0.06);
		if (RANDOM.nextInt(5) == 0) {
			MagusParticle.of(MagusParticles.SHARD, circle.position().add(onRing(a, RANDOM.nextFloat() * 3, 7))).solid().speed(new Vec3(0, -0.05, 0).add(scatter(0.01))).tint(0xFFFFFF, 0xE8E0D0).size(0.14F, 0.1F).life(90).spin(0.08F).spawn();
		}
	}
}
