package flopfleee.projectmagus.client.fx;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.ClashEntity;
import flopfleee.projectmagus.magic.Spell;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.blastRing;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

/** Two attacks pushing against each other. */
public final class ClashFx {
	private static ClashEntity mine;

	private ClashFx() {
	}

	/** The clash this player is in the middle of, or null. */
	public static ClashEntity mine() {
		if (mine != null && (mine.isRemoved() || mine.stage() != ClashEntity.LOCKED || mine.level() != Minecraft.getInstance().level)) {
			mine = null;
		}
		return mine;
	}

	static void play(int code, Vec3 pos, Vec3 dir, Entity entity) {
		if (code >= 100) {
			won(Spell.byIndex(code - 100), pos, dir);
			return;
		}
		boolean over = code == 1;
		ScreenFx.flash(pos, 0xFFFFFF, over ? 0.7F : 0.45F, 34);
		ScreenFx.shake(pos, over ? 5 : 3.2F, 40);
		flare(pos, 12, over ? 6 : 4, 0xFFFFFF);
		shockwave(pos.subtract(0, 1.1, 0), over ? 18 : 13, over ? 10 : 6, over ? 2.4F : 1.4F, 0xFFF0D0);
		for (int i = 0; i < (over ? 90 : 36); i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.STREAK, pos).speed(scatter(over ? 0.55 : 0.34)).tint(0xFFFFFF, i % 2 == 0 ? 0xFFB050 : 0x9AC8FF).size(0.24F, 0).life(12 + RANDOM.nextInt(12)).drag(0.92F).spawn();
		}
		if (over) {
			ArcanaFx.debris(pos, 40, 2.4F);
		}
	}

	/** Everything goes the loser's way. */
	private static void won(Spell spell, Vec3 pos, Vec3 dir) {
		int colour = spell == null ? 0xFFFFFF : spell.colour;
		Vec3 end = pos.add(dir);
		Vec3 way = dir.normalize();
		ScreenFx.flash(end, Draw.mix(colour, 0xFFFFFF, 0.6F), 0.7F, 36);
		ScreenFx.shake(end, 6, 44);
		add(pos, 16, (poses, out, t, age, camera, facing) -> {
			float width = (1 - Draw.easeOut(t)) * 1.5F;
			List<Vec3> line = List.of(way.scale(0.8), dir.add(way.scale(3)));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 1.6F * width, 2.4F * width, Draw.alpha(colour, 0.8F * (1 - t)), Draw.alpha(colour, 0.8F * (1 - t)));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.7F * width, 1.0F * width, Draw.alpha(0xFFFFFF, 1), Draw.alpha(0xFFFFFF, 1));
		});
		for (double d = 1.5; d < dir.length(); d += 3) {
			blastRing(pos.add(way.scale(d)), way, 9 + (int) d / 3, 2.2F, colour);
		}
		flare(end, 13, 7, colour);
		shockwave(end.subtract(0, 0.9, 0), 18, 9, 2.6F, colour);
		for (int i = 0; i < 90; i++) {
			MagusParticle.of(i % 3 == 0 ? MagusParticles.WISP : MagusParticles.STREAK, end).speed(scatter(0.45).add(way.scale(0.3))).tint(0xFFFFFF, colour).size(i % 3 == 0 ? 0.5F : 0.24F, 0).life(14 + RANDOM.nextInt(14)).drag(0.92F).spawn();
		}
		for (int i = 0; i < 12; i++) {
			MagusParticle.of(MagusParticles.SMOKE, end.add(scatter(0.8))).solid().speed(scatter(0.09).add(0, 0.06, 0)).tint(0x3A3438).size(0.9F, 2.2F).alpha(0.55F).life(30 + RANDOM.nextInt(16)).drag(0.93F).spin(0.05F).spawn();
		}
		ArcanaFx.debris(end, 40, 2.4F);
	}

	static void shed(ClashEntity clash) {
		var player = Minecraft.getInstance().player;
		float power = clash.power();
		Vec3 meeting = clash.meeting(1, power);
		float moved = Math.abs(power - clash.powerOld);
		clash.powerOld = power;
		if (clash.stage() != ClashEntity.LOCKED) {
			return;
		}
		if (player != null && (clash.getOwner() == player || clash.getTarget() == player)) {
			mine = clash;
		}
		float heat = Mth.clamp((float) clash.tickCount / ClashEntity.LASTS, 0, 1);
		ScreenFx.shake(meeting, 0.9F + 1.6F * heat + 6 * moved, 30);
		if (clash.getOwner() == null || clash.getTarget() == null) {
			return;
		}
		Vec3 way = clash.getTarget().position().subtract(clash.getOwner().position()).normalize();
		Vec3 across = way.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = across.cross(way);
		// Whatever doesn't get through goes sideways.
		for (int i = 0; i < 12 + 14 * heat; i++) {
			double a = RANDOM.nextFloat() * Mth.TWO_PI;
			Vec3 out = across.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
			Spell spell = clash.spell(i % 2 == 0);
			MagusParticle.of(i % 4 == 0 ? MagusParticles.SPARK : MagusParticles.STREAK, meeting.add(out.scale(0.25))).speed(out.scale(0.24 + RANDOM.nextFloat() * 0.32).add(way.scale(RANDOM.triangle(0, 0.12)))).tint(0xFFFFFF, spell.colour).size(0.19F, 0).life(8 + RANDOM.nextInt(9)).drag(0.92F).gravity(i % 4 == 0 ? 0.8F : 0).spawn();
		}
		if (clash.tickCount % 5 == 0) {
			blastRing(meeting, way, 9, 1.8F + 1.6F * heat, clash.spell(power < 0).colour);
			ArcanaFx.debris(meeting.subtract(0, 1.1, 0), 5, 1.2F);
		}
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		for (Entity fighter : new Entity[] {clash.getOwner(), clash.getTarget()}) {
			MagusParticle.of(MagusParticles.SMOKE, fighter.position().add(onRing(a, 0.6, 0.05))).solid().speed(onRing(a, 0.08, 0.02)).tint(0x8C8478).size(0.3F, 0.7F).alpha(0.5F).life(14).drag(0.9F).spawn();
		}
	}
}
