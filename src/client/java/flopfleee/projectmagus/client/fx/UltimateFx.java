package flopfleee.projectmagus.client.fx;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.UltimateEntity;
import flopfleee.projectmagus.magic.Spell;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

/** A school's one enormous spell, and the announcement when somebody uses theirs. */
public final class UltimateFx {
	/** The last one to go off nearby, for the HUD to shout about. */
	public static Spell announced;
	public static Component by = Component.empty();
	public static long at;

	private UltimateFx() {
	}

	private static void begin(UltimateEntity ultimate) {
		Spell spell = ultimate.spell();
		Entity owner = ultimate.getOwner();
		Vec3 pos = ultimate.position();
		Vec3 middle = pos.add(0, 1, 0);
		var player = Minecraft.getInstance().player;
		if (player != null && player.distanceTo(ultimate) < 48) {
			announced = spell;
			by = owner == null || owner == player ? Component.empty() : owner.getDisplayName();
			at = System.currentTimeMillis();
		}
		ScreenFx.shake(pos, 4.5F, 44);
		switch (spell) {
			case LIVING_FLAME -> {
				ScreenFx.flash(middle, 0xFFB060, 0.6F, 36);
				flare(middle, 13, 6, spell.colour);
				shockwave(pos, 16, 8, 2.6F, 0xFF8A3A);
				fire(middle, 90, 0.36);
				ArcanaFx.debris(pos, 24, 1.6F);
			}
			case LIGHTS_OUT -> {
				ScreenFx.flash(middle, 0x000000, 0.75F, 30);
				shockwave(pos, 14, 14, 1.2F, spell.colour);
				for (int i = 0; i < 70; i++) {
					Vec3 out = onRing(RANDOM.nextFloat() * Mth.TWO_PI, 1 + RANDOM.nextFloat() * 3, RANDOM.nextFloat() * 2.4);
					MagusParticle.of(MagusParticles.SMOKE, pos.add(out)).solid().speed(out.multiply(0.09, 0.02, 0.09)).tint(0x0C0814).size(1.1F, 2.8F).alpha(0.85F).life(20 + RANDOM.nextInt(18)).drag(0.92F).spin(0.05F).spawn();
				}
			}
			case STOLEN_HOUR -> {
				ScreenFx.flash(middle, 0xFFF0C0, 0.5F, 36);
				flare(middle, 14, 5, spell.colour);
				shockwave(pos, 22, (float) UltimateEntity.HOUR_RADIUS, 1.4F, spell.colour);
				// The numbers come off the clock.
				for (int i = 0; i < 60; i++) {
					double a = i * Mth.TWO_PI / 60;
					MagusParticle.of(i % 5 == 0 ? MagusParticles.RUNE : MagusParticles.SPARK, pos.add(onRing(a, 2, 0.3))).speed(onRing(a + 0.5, 0.42, 0.05)).tint(0xFFFFFF, spell.colour).size(i % 5 == 0 ? 0.42F : 0.18F, 0).life(24).drag(0.94F).spawn();
				}
			}
			case FULL_DECK -> {
				flare(middle, 10, 3.4F, spell.colour);
				shockwave(pos, 12, 5, 0.8F, spell.colour);
				for (int i = 0; i < 40; i++) {
					MagusParticle.of(MagusParticles.STREAK, middle).speed(onRing(RANDOM.nextFloat() * Mth.TWO_PI, 0.3, RANDOM.triangle(0.05, 0.15))).tint(0xFFFFFF, spell.colour).size(0.2F, 0).life(12).drag(0.9F).spawn();
				}
			}
			default -> {
			}
		}
	}

	/** How dim it should be for this player: they are in the dark, and it isn't theirs. */
	public static float dim() {
		var player = Minecraft.getInstance().player;
		if (player == null) {
			return 0;
		}
		for (UltimateEntity dark : player.level().getEntitiesOfClass(UltimateEntity.class, player.getBoundingBox().inflate(UltimateEntity.DARK_RADIUS))) {
			if (dark.spell() == Spell.LIGHTS_OUT && dark.isLive() && dark.getOwner() != player && dark.distanceTo(player) < UltimateEntity.DARK_RADIUS) {
				return Mth.clamp(dark.tickCount / 8F, 0, 1) * 0.42F;
			}
		}
		return 0;
	}

	private static void fire(Vec3 pos, int count, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.STREAK : MagusParticles.WISP, pos).speed(scatter(speed).add(0, speed * 0.3, 0)).tint(0xFFF0B0, i % 2 == 0 ? 0xFF4A08 : 0xFF8A20).size(i % 3 == 0 ? 0.24F : 0.6F, 0).life(12 + RANDOM.nextInt(16)).drag(0.9F).spawn();
		}
	}

	/** One-off moments. Which is in {@code dir.x}. */
	static void play(Spell spell, Vec3 pos, Vec3 dir, Entity entity) {
		switch ((int) dir.x) {
			case 2 -> {
				ScreenFx.flash(pos, 0xFFC070, 0.7F, 40);
				ScreenFx.shake(pos, 6, 46);
				flare(pos, 15, 9, spell.colour);
				shockwave(pos.subtract(0, 0.8, 0), 18, 9, 4, 0xFF7A2A);
				fire(pos, 150, 0.5);
				ArcanaFx.debris(pos, 50, 2.6F);
				for (int i = 0; i < 26; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(1.4))).solid().speed(scatter(0.1).add(0, 0.12, 0)).tint(0x2A2020).size(0.7F, 1.7F).alpha(0.4F).life(34 + RANDOM.nextInt(24)).drag(0.93F).spin(0.04F).spawn();
				}
			}
			case 3 -> {
				for (int i = 0; i < 50; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.4))).solid().speed(scatter(0.07).add(0, 0.14, 0)).tint(0xE8EEF0).size(0.6F, 1.8F).alpha(0.6F).life(24 + RANDOM.nextInt(20)).drag(0.93F).spin(0.05F).spawn();
				}
			}
			case 4 -> {
				var player = Minecraft.getInstance().player;
				if (entity instanceof UltimateEntity dark && dark.getOwner() == player) {
					return;
				}
				add(pos, 12, (poses, out, t, age, camera, facing) -> {
					float open = Mth.sin(t * Mth.PI);
					poses.rotate(facing);
					for (int side : new int[] {-1, 1}) {
						poses.pushPose();
						poses.translate(side * 0.13, 0, 0);
						Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 0.3F * open, 0.14F * open, side * 14, Draw.alpha(spell.colour, open));
						Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 0.13F * open, 0.05F * open, side * 14, Draw.alpha(0xFFFFFF, open));
						poses.popPose();
					}
				});
			}
			case 5 -> {
				flare(pos, 6, 1.1F, dir.y % 2 == 0 ? 0xFF5060 : spell.colour);
				for (int i = 0; i < 10; i++) {
					MagusParticle.of(MagusParticles.STREAK, pos).speed(scatter(0.2)).tint(0xFFFFFF, spell.colour).size(0.16F, 0).life(8).drag(0.9F).spawn();
				}
			}
			default -> {
			}
		}
	}

	static void shed(UltimateEntity ultimate) {
		if (ultimate.card() > 0) {
			MagusParticle.of(MagusParticles.SPARK, ultimate.position().add(scatter(0.06))).speed(scatter(0.01)).tint(0xFFFFFF, ultimate.spell().colour).size(0.1F, 0).life(9).spawn();
			return;
		}
		if (ultimate.tickCount == 1) {
			begin(ultimate);
		}
		Entity owner = ultimate.getOwner();
		if (!ultimate.isLive() || owner == null) {
			return;
		}
		Vec3 pos = owner.position();
		switch (ultimate.spell()) {
			case LIVING_FLAME -> {
				for (int i = 0; i < 9; i++) {
					Vec3 from = pos.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, 0.38, 0.1 + RANDOM.nextFloat() * 1.8));
					MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, from).speed(new Vec3(RANDOM.triangle(0, 0.03), 0.07 + RANDOM.nextFloat() * 0.09, RANDOM.triangle(0, 0.03))).tint(0xFFE9A0, 0xFF4A08).size(i % 3 == 0 ? 0.12F : 0.34F, 0).life(9 + RANDOM.nextInt(10)).spawn();
				}
				if (owner == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
					return;
				}
				MagusParticle.of(MagusParticles.SMOKE, pos.add(0, 2, 0).add(scatter(0.2))).solid().speed(new Vec3(0, 0.11, 0)).tint(0x2A2020).size(0.4F, 1.2F).alpha(0.4F).life(24).drag(0.96F).spin(0.05F).spawn();
			}
			case LIGHTS_OUT -> {
				var player = Minecraft.getInstance().player;
				if (owner != player && player != null && !owner.isAlliedTo(player) && ultimate.hides(player)) {
					FxWorld.hide(owner);
				}
				for (int i = 0; i < 10; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					Vec3 edge = ultimate.position().add(onRing(a, UltimateEntity.DARK_RADIUS - 0.3, RANDOM.nextFloat() * 1.5));
					MagusParticle.of(MagusParticles.SMOKE, edge).solid().speed(onRing(a + 1.6, 0.05, 0.05)).tint(i % 4 == 0 ? 0x2A1F48 : 0x07050C).size(1, 2).alpha(0.8F).life(20 + RANDOM.nextInt(14)).spin(0.04F).spawn();
				}
			}
			case STOLEN_HOUR -> {
				for (int i = 0; i < 5; i++) {
					double a = RANDOM.nextFloat() * Mth.TWO_PI;
					double r = 3 + RANDOM.nextFloat() * (UltimateEntity.HOUR_RADIUS - 3);
					Vec3 from = pos.add(onRing(a, r, 0.3 + RANDOM.nextFloat() * 1.6));
					// All of it runs one way.
					MagusParticle.of(i == 0 ? MagusParticles.RUNE : MagusParticles.SPARK, from).speed(onRing(a + 1.9, 0.12, 0.01)).pulledTo(pos.add(0, 1, 0), 0.02F).tint(0xFFFFFF, ultimate.spell().colour).size(i == 0 ? 0.26F : 0.13F, 0.02F).life(24).spawn();
				}
			}
			default -> {
			}
		}
	}

	/** Whether somebody is on fire on purpose. */
	public static boolean burning(LivingEntity entity) {
		var level = entity.level();
		return !level.getEntitiesOfClass(UltimateEntity.class, entity.getBoundingBox().inflate(3), e -> e.card() == 0 && e.spell() == Spell.LIVING_FLAME && e.isLive() && e.getOwner() == entity).isEmpty();
	}
}
