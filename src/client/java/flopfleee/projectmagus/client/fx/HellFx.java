package flopfleee.projectmagus.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.DarkEntity;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.ritual.BloodCircleEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.later;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

/** Blood, black smoke and red light: everything to do with the dark arts. */
public final class HellFx {
	public static final int BLOOD = 0xC01020;
	private static final int CLOT = 0x4A0810;

	private static final Identifier DAMNED = ProjectMagus.id("textures/entity/damned.png");
	private static final Identifier DAMNED_GLOW = ProjectMagus.id("textures/entity/damned_glow.png");

	/** Somebody being taken, and how it is going. */
	private static final class Taken {
		final Entity who;
		final Vec3 pos;
		final float yaw;
		float pulled;
		float shown;
		float before;
		float kick;
		float kickBefore;
		int kicks;
		int age;

		Taken(Entity who, Vec3 pos) {
			this.who = who;
			this.pos = pos;
			this.yaw = who.getYRot();
		}

		float down(float partial) {
			return Mth.lerp(partial, before, shown);
		}

		float sunk(float partial) {
			float at = down(partial);
			for (int i = 1; i < DEPTHS.length; i++) {
				if (at < DEPTHS[i][0]) {
					return Mth.lerp(Math.max(0, (at - DEPTHS[i - 1][0]) / (DEPTHS[i][0] - DEPTHS[i - 1][0])), DEPTHS[i - 1][1], DEPTHS[i][1]);
				}
			}
			return 3;
		}
	}

	/** How deep they are by when. It slows down when there is only an arm left, because that is the part people remember. */
	private static final float[][] DEPTHS = {{22, 0}, {42, 0.5F}, {56, 0.95F}, {68, 1.7F}, {88, 1.86F}, {96, 2.5F}, {101, 3}};

	private static final Map<Integer, Taken> TAKEN = new HashMap<>();

	/** One of the ones doing the taking: when it arrives, from which side, and whether it jumps or climbs. What it holds on to is a height and a distance. */
	private record Grip(int from, float side, boolean leaps, double out, double high) {
	}

	/** Nobody on the side the camera is on, or there would be nothing to see but their backs. */
	private static final Grip[] GRIPS = {
			new Grip(5, -28, false, 0.66, -0.95), new Grip(9, 196, true, 0.52, 0.42), new Grip(13, 128, false, 0.7, -0.9), new Grip(18, -98, true, 0.6, 0.08), new Grip(25, 118, true, 0.62, 0.02),
			new Grip(34, -148, false, 0.8, -0.65)};
	/** And the ones that can't get near, and want to. */
	private static final int CROWD = 6;

	private HellFx() {
	}

	static void tick() {
		if (Minecraft.getInstance().level == null || HellScene.here()) {
			TAKEN.clear();
			return;
		}
		TAKEN.values().removeIf(taken -> !taken.who.isAlive() || taken.who.isRemoved() || taken.pulled > Hell.DRAG + 60);
		for (Taken taken : TAKEN.values()) {
			taken.age++;
			taken.pulled++;
			taken.before = taken.shown;
			taken.shown += (taken.pulled - taken.shown) * 0.4F;
			taken.kickBefore = taken.kick;
			taken.kick *= 0.8F;
			churn(taken);
		}
	}

	/** Fire, spitting. */
	private static void churn(Taken taken) {
		float open = Draw.easeOut(taken.age / 14F);
		for (int i = 0; i < 5; i++) {
			Vec3 at = taken.pos.add(onRing(RANDOM.nextFloat() * Mth.TWO_PI, 3.1 * open * Math.sqrt(0.5 + 0.5 * RANDOM.nextFloat()), 0.1));
			MagusParticle.of(i == 0 ? MagusParticles.SPARK : MagusParticles.WISP, at).speed(new Vec3(RANDOM.triangle(0, 0.03), 0.06 + RANDOM.nextFloat() * 0.13, RANDOM.triangle(0, 0.03))).tint(0xFFD080, 0xD02808).size(i == 0 ? 0.16F : 0.55F, 0).life(12 + RANDOM.nextInt(14)).spawn();
		}
		if (taken.age % 5 == 0) {
			ScreenFx.shake(taken.pos, 2, 18);
		}
		float left = Hell.DRAG - taken.pulled;
		if (left < 9) {
			ScreenFx.flash(taken.pos, left < 4 ? 0x000000 : 0xD02A08, left < 4 ? 1 : 0.6F, 9);
		}
	}

	/** How far into the ground somebody has been pulled. */
	public static float sunk(int entity, float partial) {
		Taken taken = TAKEN.get(entity);
		return taken == null ? 0 : taken.sunk(partial);
	}

	/** They can't do anything but kick, so they may as well see who they are kicking. Steps back out of their eyes and slowly round. */
	public static DuelCamera.View camera(Entity me, Vec3 eye, float yaw, float pitch, float partial) {
		Taken taken = TAKEN.get(me.getId());
		if (taken == null) {
			return null;
		}
		float t = taken.age + partial;
		float in = Mth.clamp((t - 3) / 14, 0, 1);
		in = in * in * (3 - 2 * in);
		Vec3 look = me.getPosition(partial).add(0, 1.15 - 0.3 * taken.sunk(partial), 0);
		double a = (taken.yaw + 90 + 38 + t * 0.35) * Mth.DEG_TO_RAD;
		Vec3 out = onRing(a, 4.9 - 0.011 * taken.down(partial), 0.75);
		var hit = me.level().clip(new net.minecraft.world.level.ClipContext(look, look.add(out), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, me));
		Vec3 wanted = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? look.add(out) : look.add(out.scale(Math.max(0.2, hit.getLocation().distanceTo(look) / out.length() - 0.06)));
		Vec3 at = eye.lerp(wanted, in);
		Vec3 to = look.subtract(wanted);
		float toYaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
		float toPitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		return new DuelCamera.View(at, yaw + Mth.wrapDegrees(toYaw - yaw) * in, Mth.lerp(in, pitch, toPitch));
	}

	/** @param leap how stretched out it is, as it jumps. @param cling how tightly it has hold of something. Neither, and it is clawing at the air */
	private static void damned(PoseStack poses, SubmitNodeCollector out, Vec3 at, Vec3 towards, float lean, float leap, float cling, float age, float size) {
		poses.pushPose();
		poses.translate(at.x, at.y, at.z);
		poses.rotateDegrees(Axis.YP, 180 - ((float) (Mth.atan2(towards.z, towards.x) * Mth.RAD_TO_DEG) - 90));
		poses.rotateDegrees(Axis.XP, -lean);
		poses.scale(-size, -size, size);
		float claw = Mth.sin(age * 0.45F);
		float shake = Mth.sin(age * 0.9F) * 0.12F;
		Consumer<GeoModel> pose = m -> {
			m.bone("body").xRot = 0.15F + 0.2F * cling + 0.06F * claw;
			m.bone("body").zRot = 0.12F * Mth.sin(age * 0.31F);
			m.bone("head").xRot = -0.35F - 0.3F * leap + 0.35F * cling + shake;
			m.bone("head").yRot = 0.35F * Mth.sin(age * 0.37F);
			m.bone("head").zRot = 0.3F * Mth.sin(age * 0.23F);
			m.bone("jaw").xRot = 0.35F + 0.3F * Mth.abs(Mth.sin(age * 0.3F));
			for (int side = -1; side <= 1; side += 2) {
				String name = side < 0 ? "right" : "left";
				float free = -2.35F + 0.5F * claw * side;
				m.bone("arm_" + name).xRot = Mth.lerp(cling, Mth.lerp(leap, free, -2.2F), -1.5F + shake);
				m.bone("arm_" + name).zRot = side * Mth.lerp(cling, -0.25F, 0.12F);
				m.bone("arm_" + name).yRot = side * 0.45F * cling;
				m.bone("fore_" + name).xRot = Mth.lerp(cling, -0.5F - 0.4F * claw * side, -0.75F);
				m.bone("leg_" + name).xRot = Mth.lerp(cling, 0.7F * leap + 0.35F * claw * side, -1.0F + 0.1F * claw * side);
				m.bone("leg_" + name).zRot = -side * 0.2F * cling;
				m.bone("shin_" + name).xRot = Mth.lerp(cling, 0.5F, 1.35F);
			}
		};
		Draw.model(poses, out, "damned", RenderTypes.entityCutout(DAMNED), Draw.FULL_BRIGHT, 0xFFE8B8A0, pose);
		Draw.model(poses, out, "damned", RenderTypes.eyes(DAMNED_GLOW), Draw.FULL_BRIGHT, -1, pose);
		poses.popPose();
	}

	/** They come up out of the fire, get hold of somebody wherever they can, and go back down with them. */
	private static void drag(Vec3 pos, Entity entity) {
		if (entity == null) {
			return;
		}
		Taken taken = new Taken(entity, pos);
		TAKEN.put(entity.getId(), taken);
		ScreenFx.shake(pos, 6, 30);
		ScreenFx.flash(pos, BLOOD, 0.5F, 24);
		shockwave(pos, 14, 6, 2, 0xFF5A20);
		add(pos, 400, (poses, out, t, age, camera, facing) -> {
			if (TAKEN.get(entity.getId()) != taken) {
				return;
			}
			float partial = age - Mth.floor(age);
			float down = taken.down(partial);
			float sunk = taken.sunk(partial);
			float kick = Mth.lerp(partial, taken.kickBefore, taken.kick);
			float below = 1.5F * Mth.clamp((down - Hell.UNDER + 4) / 15, 0, 1); // they go first, and keep hold
			pool(poses, out, age, down);

			for (int i = 0; i < GRIPS.length; i++) {
				Grip grip = GRIPS[i];
				float since = down - grip.from;
				if (since <= 0) {
					continue;
				}
				double a = (taken.yaw + 90 + grip.side) * Mth.DEG_TO_RAD;
				float there = Mth.clamp(since / (grip.leaps ? 11 : 14), 0, 1);
				// Whoever was kicked lets go, and comes straight back.
				boolean kicked = taken.kicks > 0 && i == (taken.kicks * 3) % GRIPS.length;
				float off = kick * (kicked ? 1.25F : 0.16F);
				Vec3 hold = onRing(a + 0.05 * Mth.sin(age * 0.21F + i), grip.out + off, grip.high - sunk - below + 0.4 * off * (kicked ? 1 : 0) + 0.05 * Mth.sin(age * 0.5F + i * 2));
				Vec3 start = onRing(a, grip.leaps ? 2.5 : 1.5, -2.1);
				double k = grip.leaps ? there : Draw.easeOut(there);
				Vec3 at = start.lerp(hold, k).add(0, grip.leaps ? 2.3 * Mth.sin(there * Mth.PI) : 0, 0);
				float cling = Mth.clamp((there - 0.75F) * 4, 0, 1) * (kicked ? 1 - Math.min(1, kick * 1.2F) : 1);
				damned(poses, out, at, onRing(a, -1, 0), grip.leaps ? Mth.lerp(there, 50, 12) - 30 * off : 14, grip.leaps ? 1 - cling : 0, cling, age + i * 13, 0.94F);
			}
			for (int i = 0; i < CROWD; i++) {
				float since = down - 6 - i * 5;
				if (since > 0) {
					double a = (taken.yaw + 90 + 132 + i * 36 + 9 * (i % 2)) * Mth.DEG_TO_RAD;
					double far = 2.35 + 0.16 * (i % 3) - 0.006 * down;
					double high = Mth.lerp(Draw.easeOut(since / 16), -2, -0.95 - 0.1 * (i % 3)) - 1.5 * Mth.clamp((down - Hell.UNDER - 2 - i) / 13, 0, 1);
					damned(poses, out, onRing(a, far, high + 0.08 * Mth.sin(age * 0.2F + i)), onRing(a, -1, 0), 20, 0, 0, age * 0.9F + i * 17, 1.05F);
				}
			}
		});
		for (Grip grip : GRIPS) {
			later(grip.from + 1, () -> splash(pos.add(onRing((taken.yaw + 90 + grip.side) * Mth.DEG_TO_RAD, grip.leaps ? 2.5 : 1.2, 0.1)), 14));
		}
	}

	private static void splash(Vec3 at, int count) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.WISP, at.add(scatter(0.15))).speed(scatter(0.07).add(0, 0.24 + RANDOM.nextFloat() * 0.12, 0)).tint(0xFFC060, 0xC02008).size(0.34F, 0.05F).life(16 + RANDOM.nextInt(10)).gravity(0.7F).spawn();
		}
	}

	private static final int RINGS = 22;
	private static final int SIDES = 56;

	/** One corner of it: bright veins moving about in something redder, going to black and then to nothing at the edge. */
	private static void molten(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, float wide, int ring, int side, float age) {
		float r = (float) ring / RINGS;
		float a = (side % SIDES) * Mth.TWO_PI / SIDES;
		float x = Mth.cos(a) * r;
		float z = Mth.sin(a) * r;
		float flow = Mth.sin(x * 9 + age * 0.05F + 2 * Mth.sin(z * 6 - age * 0.04F)) + Mth.sin(z * 11 - age * 0.06F + 2 * Mth.sin(x * 7 + age * 0.03F));
		float vein = Mth.clamp(1 - Math.abs(flow) * 1.5F, 0, 1);
		float heat = Mth.clamp(0.25F + 0.75F * vein + 0.35F * (1 - r), 0, 1);
		int colour = heat < 0.5F ? Draw.mix(0x8A1204, 0xE83A0A, heat * 2) : Draw.mix(0xE83A0A, 0xFFD060, heat * 2 - 1);
		colour = Draw.mix(colour, 0x120204, Mth.clamp((r - 0.78F) / 0.12F, 0, 1));
		Draw.vertex(pose, vc, x * wide, 0, z * wide, r, 0.5F, Draw.alpha(colour, Mth.clamp((1 - r) / 0.09F, 0, 1)));
	}

	/** Where the ground was. */
	private static void pool(PoseStack poses, SubmitNodeCollector out, float age, float down) {
		float open = Draw.easeOutBack(age / 15);
		poses.pushPose();
		poses.translate(0, 0.05, 0);
		float wide = 4.3F * Math.max(0, open);
		// All one surface: several on top of each other can come out in any order, and flicker.
		Draw.geometry(poses, out, MagusRenderTypes.haze("solid"), (pose, vc) -> {
			for (int j = 0; j < RINGS; j++) {
				for (int i = 0; i < SIDES; i++) {
					molten(pose, vc, wide, j, i, age);
					molten(pose, vc, wide, j, i + 1, age);
					molten(pose, vc, wide, j + 1, i + 1, age);
					molten(pose, vc, wide, j + 1, i, age);
				}
			}
		});
		poses.popPose();
		float flame = open * (1 + 0.5F * down / Hell.DRAG);
		Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 3.5F * open, 3.7F * open, 1.1F * flame, age * 0.05F, 7, Draw.alpha(0xFF8A30, 0.6F), Draw.alpha(0xC01808, 0));
		Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 3.5F * open, 3.9F * open, 2.1F * flame, -age * 0.03F, 6, Draw.alpha(0xFF5A18, 0.3F), Draw.alpha(0xA01008, 0));
	}

	/** One of them has been kicked. */
	private static void kicked(Entity entity, float pulled) {
		Taken taken = entity == null ? null : TAKEN.get(entity.getId());
		if (taken == null) {
			return;
		}
		taken.pulled = pulled;
		taken.kick = 1;
		taken.kicks++;
		ScreenFx.shake(taken.pos, 3.2F, 16);
		splash(taken.pos.add(scatter(0.4).multiply(1, 0, 1)).add(0, 0.3, 0), 9);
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
			case 10 -> { // one of them, seeing how close it can get
				add(pos, 34, (poses, out, t, age, camera, facing) -> {
					float up = Mth.sin(Math.min(1, t * 1.05F) * Mth.PI);
					poses.pushPose();
					poses.translate(0, 0.04, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("orb"), 1.7F * up, 0, Draw.alpha(0x0A0103, 0.95F));
					poses.popPose();
					damned(poses, out, new Vec3(0, -2 + 1.15 * up, 0), dir, 3, 0, 0, age, 1);
				});
				smoke(pos, 4, 0.3, 0.3F, 12);
			}
			case 11 -> drag(pos, entity);
			case 14 -> kicked(entity, (float) dir.x);
			case 15 -> { // somebody else has them
				if (entity != null) {
					TAKEN.remove(entity.getId());
				}
				ScreenFx.flash(middle, 0xFFF4D8, 0.8F, 24);
				ScreenFx.shake(pos, 5, 30);
				splash(pos.add(0, 0.2, 0), 30);
				embers(pos.add(0, 0.3, 0), 50, 0.2);
				HolyFx.shaft(pos, 40, 1.8F, 0xA8F0D8);
				HolyFx.motes(middle, 50, 0.7, 0xA8F0D8, 0.1);
			}
			case 12 -> { // home, and not the same
				ScreenFx.flash(middle, 0xFF7A30, 0.75F, 40);
				ScreenFx.shake(pos, 7, 50);
				shockwave(pos, 24, 10, 4, 0xFF7A30);
				embers(middle, 140, 0.35);
				smoke(pos.add(0, 0.2, 0), 24, 1.8, 0.7F, 22);
				add(pos, 40, (poses, out, t, age, camera, facing) -> {
					Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 2.2F * (1 - t) + 0.4F, 1.2F, 9 * (1 - t), age * 0.2F, 5, Draw.alpha(0xFF9A40, 1 - t), Draw.alpha(BLOOD, 0));
					poses.translate(0, 0.06, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("mandala_infernal"), 4, age * 3, Draw.alpha(0xFF7A30, 1 - t));
				});
			}
			case 13 -> { // the ones they let out, getting them out
				int life = (int) dir.x;
				ScreenFx.flash(middle, 0xE8FFFA, 0.6F, 30);
				add(pos, life, (poses, out, t, age, camera, facing) -> {
					Vec3 at = entity == null ? Vec3.ZERO : entity.position().subtract(pos);
					Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 1.6F, 2.4F, 24, age * 0.03F, 5, Draw.alpha(DukeFx.GHOST, 0.55F * Math.min(1, age / 10)), Draw.alpha(0xFFFFFF, 0));
					for (int i = 0; i < 6; i++) {
						float a = i * Mth.TWO_PI / 6 + age * 0.05F;
						float r = 1.1F + 5 * (1 - Draw.easeOut(age / 16));
						DukeFx.soul(poses, out, at.add(onRing(a, r, 0.2 + 0.5 * (i % 3))), a * Mth.RAD_TO_DEG + 90, age + i * 9, 1, 0.9F, DukeFx.GHOST, 1);
					}
				});
				later(life - 5, () -> ScreenFx.flash(entity == null ? pos : entity.position(), 0xFFFFFF, 1, 20));
				later(life - 2, () -> ScreenFx.flash(entity == null ? pos : entity.position(), 0xFFFFFF, 1, 20));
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
