package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.MythicEntity;
import flopfleee.projectmagus.magic.Spell;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draws the Mythic spells. All of them are meant to be seen from a long way off. */
class MythicRenderer extends MagicRenderer<MythicEntity> {
	private static final Vec3 UP = new Vec3(0, 1, 0);

	MythicRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		Spell spell = s.entity.spell();
		if (spell == null) {
			return;
		}
		float fade = s.stage == MythicEntity.ENDING ? 1 - Mth.clamp(s.stageAge / 12, 0, 1) : 1;
		LivingEntity owner = s.entity.getOwner();
		if (owner != null && spell != Spell.WILD_HUNT && (spell == Spell.COLOSSUS || s.stage == MythicEntity.RISING)) {
			Vec3 at = owner.getPosition(s.partial).subtract(s.x, s.y, s.z); // where they look to be, not where the server last said
			if (at.lengthSqr() < 36) {
				poses.translate(at.x, at.y, at.z);
				camera = camera.subtract(at);
			}
		}
		switch (spell) {
			case WORLDSPLITTER -> sword(s, poses, out, camera, fade);
			case WILD_HUNT -> rider(s, poses, out, fade);
			case DEATH_KNELL -> bell(s, poses, out, facing, fade);
			case COLOSSUS -> colossus(s, poses, out, facing, fade);
			case STANDSTILL -> still(s, poses, out, camera, facing, fade);
			case HEAVENFALL -> {
				if (s.entity.place() > 0) {
					piece(s, poses, out, camera, facing);
				} else {
					heavens(s, poses, out, camera, facing, fade);
				}
			}
			default -> {
			}
		}
	}

	private static void twoLayers(PoseStack poses, SubmitNodeCollector out, String name, int light, int tint, float alpha, Consumer<GeoModel> pose) {
		Identifier base = ProjectMagus.id("textures/entity/" + name + ".png");
		Identifier glow = ProjectMagus.id("textures/entity/" + name + "_glow.png");
		Draw.model(poses, out, name, RenderTypes.entityTranslucent(base), light, Draw.alpha(tint, alpha), pose);
		Draw.model(poses, out, name, RenderTypes.eyes(glow), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, alpha), pose);
	}

	private static void disc(PoseStack poses, SubmitNodeCollector out, String texture, float radius, float spin, int rgb, float alpha) {
		Draw.disc(poses, out, MagusRenderTypes.glow(texture), radius, spin, Draw.alpha(rgb, alpha));
	}

	// ------------------------------------------------------------------ Worldsplitter

	private static void sword(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, float fade) {
		boolean rising = s.stage == MythicEntity.RISING;
		float windup = Spell.WORLDSPLITTER.windup;
		boolean locked = !rising || s.age > windup - MythicEntity.SWORD_LOCK;
		float reach = (float) MythicEntity.SWORD_REACH;
		float yaw = s.entity.getYRot(s.partial);
		Vec3 way = Vec3.directionFromRotation(0, yaw);
		LivingEntity owner = s.entity.getOwner();
		if (rising && !locked && owner != null) {
			yaw = owner.getViewYRot(s.partial);
		}
		poses.rotateDegrees(Axis.YP, -yaw);

		// The line on the floor.
		boolean fallen = !rising && s.stageAge >= MythicEntity.SWORD_FALL;
		poses.pushPose();
		poses.translate(0, 0.07, reach / 2 + 0.4);
		if (fallen) {
			// Once the ground has opened, it burns along the bottom.
			poses.translate(0, -s.entity.power() * Mth.clamp((s.stageAge - MythicEntity.SWORD_FALL) / 12, 0, 1) * 0.93, 0);
			poses.rotateDegrees(Axis.YP, 90);
			poses.rotateDegrees(Axis.XP, -90);
			float heat = fade * (0.75F + 0.25F * Mth.sin(s.stageAge * 0.4F));
			Draw.panel(poses, out, MagusRenderTypes.haze("scar"), reach / 2, 4.6F, 0, Draw.alpha(0x1A0A04, 0.85F * fade));
			Draw.panel(poses, out, MagusRenderTypes.glow("scar"), reach / 2, 3.4F, 0, Draw.alpha(0xFFB040, heat));
			Draw.panel(poses, out, MagusRenderTypes.glow("scar"), reach / 2, 1.3F, 0, Draw.alpha(0xFFFFE8, heat));
		} else {
			poses.rotateDegrees(Axis.XP, -90);
			float wide = (float) MythicEntity.SWORD_WIDTH;
			float grow = Mth.clamp(s.age / 10, 0, 1);
			int rgb = locked ? 0xFFFFFF : 0xFFC94A;
			for (int side : new int[] {-1, 1}) {
				poses.pushPose();
				poses.translate(side * wide, 0, 0);
				Draw.panel(poses, out, MagusRenderTypes.glow("solid"), locked ? 0.2F : 0.1F, reach / 2 * grow, 0, Draw.alpha(rgb, (locked ? 0.95F : 0.6F) * fade));
				poses.popPose();
			}
			Draw.panel(poses, out, MagusRenderTypes.glow("solid"), wide, reach / 2 * grow, 0, Draw.alpha(rgb, (locked ? 0.22F : 0.08F) * fade));
		}
		poses.popPose();

		// The sword itself, hinged at the hands.
		float shown = fallen ? 1 - Mth.clamp((s.stageAge - MythicEntity.SWORD_FALL - 2) / 9, 0, 1) : rising ? 1 : fade;
		if (shown <= 0.01F || s.stage == MythicEntity.ENDING && s.age > windup + 12) {
			return;
		}
		float raise = Draw.easeOut(s.age / (windup * 0.72F));
		float drop = rising ? 0 : Mth.clamp((s.stageAge + 1) / MythicEntity.SWORD_FALL, 0, 1);
		float length = reach * 0.98F * raise;
		poses.translate(0, 1.7, 0.15);
		poses.rotateDegrees(Axis.XP, -14 * raise * (1 - drop) + 87 * drop * drop);
		poses.translate(0, length / 2 + 0.35, 0);
		for (int turn = 0; turn < 2; turn++) {
			poses.pushPose();
			poses.rotateDegrees(Axis.YP, turn * 90 + (rising ? s.age * 1.5F : 45));
			Draw.panel(poses, out, MagusRenderTypes.glow("great_sword"), 5.2F * raise, length / 2, 0, Draw.alpha(0xFFB23A, 0.6F * shown));
			Draw.panel(poses, out, MagusRenderTypes.glow("great_sword"), 3.1F * raise, length / 2, 0, Draw.alpha(0xFFE9B0, 0.4F * shown));
			poses.popPose();
		}
		if (fallen && owner == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			return; // it would be right in their face
		}
		// Crossguard: a seal the blade grows out of.
		poses.translate(0, -length / 2, 0);
		disc(poses, out, "mandala_dawn", 4.2F * raise, s.age * 5, 0xFFE9A0, 0.9F * shown);
		disc(poses, out, "ring", 2.7F * raise, 0, 0xFFFFFF, 0.7F * shown);
	}

	// ------------------------------------------------------------------ Wild Hunt

	private static void rider(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, float fade) {
		boolean riding = s.stage != MythicEntity.RISING;
		float here = riding ? 1 : Mth.clamp((s.age - 4 - Math.abs(s.entity.place()) * 0.6F) / 14, 0, 1) * 0.8F;
		float alpha = here * fade * 0.92F;
		float stride = (riding ? s.stageAge * 0.62F : s.age * 0.1F) + s.entity.seed() % 11;
		float run = riding ? 1 : 0.22F;
		poses.pushPose();
		poses.translate(0, 0.04, 0);
		Draw.disc(poses, out, MagusRenderTypes.haze("shade"), 2.6F, s.age * 3, Draw.alpha(0x9CC8D8, 0.4F * alpha));
		poses.popPose();
		poses.translate(0, riding ? 0.3 * Math.abs(Mth.sin(stride)) : -1.4 * (1 - here), 0);
		poses.rotateDegrees(Axis.YP, 180 - s.entity.getYRot(s.partial));
		poses.rotateDegrees(Axis.XP, 7 * Mth.sin(stride + 0.6F) * run);
		poses.scale(-2.5F, -2.5F, 2.5F);
		twoLayers(poses, out, "huntsman", Draw.FULL_BRIGHT, 0xFFFFFF, alpha, m -> {
			m.bone("leg_front_left").xRot = Mth.sin(stride) * run;
			m.bone("leg_front_right").xRot = Mth.sin(stride + 0.8F) * run;
			m.bone("leg_back_left").xRot = Mth.sin(stride + 3.1F) * run;
			m.bone("leg_back_right").xRot = Mth.sin(stride + 3.9F) * run;
			m.bone("neck").xRot += 0.16F * Mth.sin(stride + 1) * run;
			m.bone("rider").xRot = riding ? 0.32F : -0.1F;
			m.bone("lance").xRot = riding ? -0.38F : 0.9F;
			m.bone("tail").xRot += 0.5F * run;
		});
	}

	// ------------------------------------------------------------------ Death Knell

	private static void bell(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, Quaternionf facing, float fade) {
		boolean tolling = s.stage != MythicEntity.RISING;
		float here = tolling ? fade : Mth.clamp(s.age / 16, 0, 1);
		float swing = 0;
		if (tolling) {
			for (int toll = 0; toll < 3; toll++) {
				float since = s.stageAge - MythicEntity.FIRST_TOLL - toll * MythicEntity.TOLL_GAP;
				if (since > -8 && since < MythicEntity.TOLL_GAP - 8) {
					swing = 34 * Mth.sin((since + 8) * 0.3F) * (float) Math.exp(-(since + 8) * 0.045F);
				}
				float radius = since * (float) MythicEntity.BELL_SPEED;
				if (since > 0 && radius < MythicEntity.BELL_RADIUS + 1 && s.stage != MythicEntity.ENDING) {
					int rgb = toll == 2 ? 0xFF6A5A : 0xA8FFB4;
					float thin = 1 - Mth.clamp((radius - (float) MythicEntity.BELL_RADIUS + 6) / 7, 0, 1);
					poses.pushPose();
					poses.translate(0, 0.05, 0);
					// Knee high: the size of the thing you have to jump.
					Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), radius, radius + 0.25F, toll == 2 ? 2.6F : 1.5F, 0, 28, Draw.alpha(rgb, 0.95F * thin), Draw.alpha(rgb, 0));
					Draw.tube(poses, out, MagusRenderTypes.glow("solid"), radius, radius, 0.14F, 0, 1, Draw.alpha(0xFFFFFF, thin), Draw.alpha(rgb, thin));
					disc(poses, out, "ring", radius * 1.06F, 0, rgb, 0.8F * thin);
					disc(poses, out, "mandala_soul", radius * 0.94F, s.age * 0.7F, rgb, 0.22F * thin);
					poses.popPose();
				}
			}
		}
		float hung = swing;
		float last = tolling && s.stageAge > MythicEntity.FIRST_TOLL + 1.4F * MythicEntity.TOLL_GAP ? 1 : 0;
		poses.translate(0, MythicEntity.BELL_HEIGHT + (1 - here) * 5, 0);
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 2.6, 0), 9.0F, 0, Draw.alpha(last > 0 ? 0xFF6A5A : 0x9CFFB0, 0.4F * here));
		poses.pushPose();
		poses.scale(-5.2F, -5.2F, 5.2F);
		twoLayers(poses, out, "great_bell", Draw.FULL_BRIGHT, last > 0 ? 0xFFC0B0 : 0xFFFFFF, here, m -> {
			m.bone("bell").zRot = hung * Mth.DEG_TO_RAD;
			m.bone("clapper").zRot = -hung * 1.3F * Mth.DEG_TO_RAD;
		});
		poses.popPose();
		poses.translate(0, 8, 0);
		disc(poses, out, "mandala_soul", 6.5F * here, s.age * 2, 0xA8FFB4, 0.8F * here);
	}

	// ------------------------------------------------------------------ Colossus

	private static void colossus(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, Quaternionf facing, float fade) {
		Minecraft minecraft = Minecraft.getInstance();
		LivingEntity owner = s.entity.getOwner();
		boolean own = owner == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
		float rise = s.stage == MythicEntity.RISING ? Draw.easeOut((s.age - 6) / 19) : 1;
		float health = Mth.clamp(s.entity.power() / MythicEntity.COLOSSUS_HEALTH, 0, 1);
		poses.pushPose();
		poses.translate(0, 0.05, 0);
		disc(poses, out, "mandala_storm", 6.5F * rise, s.age * 1.4F, 0xFF7B3A, 0.8F * fade);
		// What's left of it, as a ring that empties.
		disc(poses, out, "ring", 6.5F * rise * (0.35F + 0.65F * health), 0, 0xFFD9A0, 0.8F * fade);
		poses.popPose();
		Vec3 target = s.entity.smashAt;
		float since = target == null ? 1000 : s.age - s.entity.smashedAt;
		boolean smashing = since < SMASH_OVER;
		if (rise <= 0 || own && !smashing) {
			return; // from inside you only see its arms, when they come down
		}
		// Arms up, both feet of weight behind them, down, a moment in the crater, and back.
		float up = smooth(since / 7);
		float down = Mth.clamp((since - 7) / (MythicEntity.SLAM_TELL - 7), 0, 1);
		down *= down;
		float back = smashing ? smooth((since - MythicEntity.SLAM_TELL - 5) / (SMASH_OVER - MythicEntity.SLAM_TELL - 5)) : 1;
		float busy = smashing ? up * (1 - back) : 0;
		float breathe = Mth.sin(s.age * 0.09F);
		float yaw = owner == null ? s.entity.getYRot(s.partial) : Mth.rotLerp(s.partial, owner.yBodyRotO, owner.yBodyRot);
		Vec3 root = Vec3.directionFromRotation(0, yaw).scale(-2.8);
		Vec3 aim = Vec3.ZERO;
		if (smashing) {
			// It leans over whoever is wearing it, and drags itself forward if that isn't far enough.
			Vec3 origin = owner == null ? new Vec3(s.x, s.y, s.z) : owner.getPosition(s.partial);
			aim = target.subtract(origin);
			Vec3 flat = aim.multiply(1, 0, 1);
			Vec3 way = flat.lengthSqr() < 0.25 ? Vec3.directionFromRotation(0, yaw) : flat.normalize();
			root = root.lerp(aim.subtract(way.scale(GIANT_LEAN)), busy);
			yaw = Mth.rotLerp(busy, yaw, (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
		}
		float turned = 180 - yaw;
		poses.translate(root.x, root.y - 0.8 - 11 * (1 - rise) + 0.2 * breathe * (1 - busy), root.z);
		if (!own) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 9.5, 0), 11F, 0, Draw.alpha(0xFF7B3A, 0.28F * fade * rise));
		}
		poses.rotateDegrees(Axis.YP, turned);
		poses.scale(-GIANT, -GIANT, GIANT);

		// Which arm: right, left, then both together.
		int turn = s.entity.smashes % 3;
		float[] right = null;
		float[] left = null;
		if (smashing) {
			org.joml.Matrix4f toModel = new org.joml.Matrix4f().rotateY(turned * Mth.DEG_TO_RAD).scale(-GIANT, -GIANT, GIANT).invert();
			org.joml.Vector3f fist = toModel.transformPosition(aim.subtract(root).add(0, 0.8, 0).toVector3f()).mul(16);
			right = turn != 2 ? arm(-1, new org.joml.Vector3f(fist).add(turn == 0 ? -4 : 0, 0, 0)) : null;
			left = turn != 1 ? arm(1, new org.joml.Vector3f(fist).add(turn == 0 ? 4 : 0, 0, 0)) : null;
		}
		float[] rightArm = right;
		float[] leftArm = left;
		float raise = up;
		float fall = down;
		float strength = (0.62F + 0.2F * health) * fade * rise * (own ? Mth.clamp(busy * 1.4F, 0, 1) : 1);
		twoLayers(poses, out, "colossus", Draw.FULL_BRIGHT, Draw.mix(0xB4907C, 0xFFFFFF, health), strength, m -> {
			m.bone("body").skipDraw = own;
			m.bone("head").visible = !own;
			m.bone("arm_right").visible = !own || rightArm != null;
			m.bone("arm_left").visible = !own || leftArm != null;
			m.bone("body").xRot = Mth.lerp(back, Mth.lerp(fall, -0.22F * raise, GIANT_BEND), 0);
			m.bone("head").xRot = 0.12F + 0.04F * breathe - 0.35F * fall * (1 - back);
			swing(m, "right", 1, rightArm, raise, fall, back, breathe);
			swing(m, "left", -1, leftArm, raise, fall, back, breathe);
		});
	}

	private static final float GIANT = 6.8F;
	private static final double GIANT_LEAN = 9.5;
	private static final float GIANT_BEND = 0.7F;
	private static final float SMASH_OVER = MythicEntity.SLAM_TELL + 13;

	private static float smooth(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** From hanging, to over its head, to wherever {@link #arm} says, and back to hanging. */
	private static void swing(GeoModel m, String side, int sign, float[] hit, float raise, float fall, float back, float breathe) {
		float shoulder = -0.35F;
		float out = sign * (0.32F + 0.04F * breathe);
		float elbow = -0.75F;
		if (hit != null) {
			shoulder = Mth.lerp(back, Mth.lerp(fall, Mth.lerp(raise, shoulder, -2.9F), hit[0]), shoulder);
			out = Mth.lerp(back, Mth.lerp(fall, Mth.lerp(raise, out, sign * 0.12F), hit[1]), out);
			elbow = Mth.lerp(back, Mth.lerp(fall, Mth.lerp(raise, elbow, -0.55F), hit[2]), elbow);
		}
		m.bone("arm_" + side).xRot = shoulder;
		m.bone("arm_" + side).zRot = out;
		m.bone("fore_" + side).xRot = elbow;
	}

	/**
	 * How to hold an arm so that its knuckles are on a point, once the body is bent over. Lengths are the model's own, in its pixels.
	 * @param side -1 for the right arm, 1 for the left
	 * @return shoulder forwards, shoulder sideways, elbow
	 */
	private static float[] arm(int side, org.joml.Vector3f at) {
		float upper = 13;
		float fore = 15;
		float outward = 2 * side;
		org.joml.Vector3f to = at.sub(0, -12, 0).rotateX(-GIANT_BEND).sub(9 * side, -10, 0);
		float far = Mth.clamp(to.length(), 12, 27.9F);
		to.normalize(far);
		float elbow = -(float) Math.acos(Mth.clamp((far * far - outward * outward - upper * upper - fore * fore) / (2 * upper * fore), -1, 1));
		float y = upper + fore * Mth.cos(elbow);
		float z = fore * Mth.sin(elbow);
		float down = Mth.sqrt(Math.max(0, y * y + z * z - to.z * to.z));
		float shoulder = (float) (Mth.atan2(to.z, down) - Mth.atan2(z, y));
		float sideways = (float) Mth.wrapDegrees((Mth.atan2(to.y, to.x) - Mth.atan2(down, outward)) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
		return new float[] {shoulder, sideways, elbow};
	}

	// ------------------------------------------------------------------ Heavenfall

	/** Whoever is doing it: a fist full of light, and threads from it to the thing it has hold of. */
	private static void heavens(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float fade) {
		boolean pulled = s.stage != MythicEntity.RISING;
		if (s.stage == MythicEntity.ENDING && s.age > Spell.HEAVENFALL.windup + 14) {
			return; // the pulling was over long ago
		}
		float held = pulled ? Math.max(0, 1 - s.stageAge / 12) : Mth.clamp(s.age / Spell.HEAVENFALL.windup, 0, 1);
		if (held <= 0) {
			return;
		}
		boolean moon = s.entity.lunar();
		int rgb = moon ? 0x9A7BFF : 0xFFA02A;
		poses.pushPose();
		poses.translate(0, 0.06, 0);
		disc(poses, out, "mandala_dawn", 3.4F * held, s.age * 2, rgb, 0.8F * held * fade);
		disc(poses, out, "ring", 3.9F * held, 0, 0xFFFFFF, 0.5F * held * fade);
		poses.popPose();
		Vec3 up = MythicEntity.heavenward(s.entity.level(), s.entity.position(), 0.98);
		Vec3 hand = new Vec3(0, 2.25, 0).add(up.scale(0.35));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, hand, 0.7F + 1.1F * held, 0, Draw.alpha(rgb, 0.85F * held * fade));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, hand, 0.35F + 0.4F * held, 0, Draw.alpha(0xFFFFFF, held * fade));
		for (int i = 0; i < 4; i++) {
			var random = net.minecraft.util.RandomSource.create(i * 71L + (int) (s.age / 2));
			List<Vec3> thread = new java.util.ArrayList<>();
			for (int k = 0; k <= 10; k++) {
				double far = 70 * k * k / 100.0;
				double loose = 0.10 * far * (pulled ? 0.5 : 1);
				thread.add(hand.add(up.scale(far)).add(random.triangle(0, loose), random.triangle(0, loose), random.triangle(0, loose)));
			}
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), thread, camera, 0.09F, 0.9F, Draw.alpha(0xFFFFFF, 0.8F * held * fade), Draw.alpha(rgb, 0.1F * held));
		}
	}

	/** Fire wrapped round the front of something falling, and streaming away behind it. */
	private static void trail(PoseStack poses, SubmitNodeCollector out, Vec3 camera, Vec3 up, float back, float front, float width, int hot, int cold) {
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(Vec3.ZERO, up.scale(back * 0.35), up.scale(back)), camera, width, 0.2F, Draw.alpha(hot, 0.95F), Draw.alpha(cold, 0));
		// Rounded off underneath, where one flat edge would show.
		int steps = 6;
		for (int i = 0; i < steps; i++) {
			float near = (float) i / steps;
			float far = (float) (i + 1) / steps;
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(up.scale(-front * near), up.scale(-front * far)), camera, width * Mth.sqrt(1 - near * near), width * Mth.sqrt(1 - far * far), Draw.alpha(hot, 0.95F * (1 - near)), Draw.alpha(hot, 0.95F * (1 - far)));
		}
	}

	private static void piece(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		int fall = s.entity.fallTicks();
		if (s.stage == MythicEntity.ENDING || s.stageAge >= fall + 1) {
			return;
		}
		float size = s.entity.place();
		boolean moon = s.entity.lunar();
		boolean big = size > MythicEntity.PIECE;
		int rgb = moon ? 0x9A7BFF : 0xFF7A1C;
		float t = Mth.clamp(s.stageAge / fall, 0, 1);
		float blast = (float) s.entity.blast();

		// Where it will land, and how soon.
		poses.pushPose();
		poses.translate(0, 0.08, 0);
		Draw.disc(poses, out, MagusRenderTypes.haze("orb"), blast * (0.35F + 0.75F * t), 0, Draw.alpha(0x100806, 0.35F + 0.4F * t));
		disc(poses, out, "ring", blast * 1.08F, 0, t > 0.7F ? 0xFFFFFF : rgb, 0.55F + 0.45F * t);
		disc(poses, out, "ring", blast * 1.08F * t, 0, rgb, 0.8F);
		if (big) {
			disc(poses, out, "mandala_dawn", blast, s.age * 3, rgb, 0.35F + 0.4F * t);
		}
		poses.popPose();

		Vec3 at = flopfleee.projectmagus.client.fx.MythicFx.falling(s.entity, s.stageAge);
		Vec3 up = MythicEntity.heavenward(s.entity.level(), s.entity.position());
		float radius = 3 * size;
		poses.translate(at.x, at.y + radius * 0.5, at.z);
		// Fire streaming off it, back the way it came.
		Vec3 seen = camera.subtract(at.x, at.y + radius * 0.5, at.z);
		trail(poses, out, seen, up, 26 * size, 1.7F * radius, 2.6F * radius, rgb, rgb);
		trail(poses, out, seen, up, 16 * size, 1.25F * radius, 1.5F * radius, moon ? 0xF4F0FF : 0xFFF0B0, rgb);
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 3.2F * radius, 0, Draw.alpha(rgb, 0.75F));
		poses.rotateDegrees(Axis.YP, s.entity.seed() % 360 + s.age * 7);
		poses.rotateDegrees(Axis.XP, s.entity.seed() % 77 + s.age * (big ? 5 : 11));
		poses.scale(-1.15F * radius, -1.15F * radius, 1.15F * radius);
		poses.translate(0, -0.5, 0);
		twoLayers(poses, out, moon ? "moon_shard" : "sun_shard", Draw.FULL_BRIGHT, 0xFFFFFF, 1, m -> {
		});
	}

	// ------------------------------------------------------------------ Standstill

	private static void still(State<MythicEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float fade) {
		float radius = (float) MythicEntity.STILL_RADIUS;
		boolean stopped = s.stage != MythicEntity.RISING;
		float windup = Spell.STANDSTILL.windup;
		float wound = stopped ? 1 : Mth.clamp(s.age / windup, 0, 1);
		poses.pushPose();
		poses.translate(0, 0.06, 0);
		if (stopped) {
			float open = s.stage == MythicEntity.ENDING ? 1 : Draw.easeOut(s.stageAge / 4);
			boolean inside = camera.length() < radius * open;
			// The colour goes out of everything.
			Draw.dome(poses, out, MagusRenderTypes.haze("solid"), radius * open, 0, 1, Draw.alpha(0x8A7446, (inside ? 0.4F : 0.3F) * fade), Draw.alpha(0x2A2418, (inside ? 0.55F : 0.4F) * fade));
			Draw.dome(poses, out, MagusRenderTypes.glow("night"), radius * open * 0.98F, 0, 4, Draw.alpha(0xFFE9B8, 0.7F * fade), Draw.alpha(0xFFF6DC, 0.8F * fade));
			disc(poses, out, "mandala_clock", radius * open, 0, 0xFFE2A0, 0.85F * fade);
			disc(poses, out, "ring", radius * open * 1.08F, 0, 0xFFF3D0, 0.9F * fade);
		} else {
			disc(poses, out, "ring", radius * 1.08F, 0, 0xE6C878, 0.25F + 0.65F * wound);
			disc(poses, out, "mandala_clock", radius * wound, s.age * (1.5F + 14 * wound), 0xE6C878, 0.45F * wound);
			disc(poses, out, "mandala_clock", 5F, -s.age * 9, 0xFFF3D0, 0.7F * wound);
		}
		poses.popPose();
		float turn = stopped ? 180 : 180 * Draw.easeOut((s.age - windup + 9) / 8);
		poses.translate(0, 5.2 + (stopped ? 0 : 0.12 * Mth.sin(s.age * 0.4F)), 0);
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 4.6F, 0, Draw.alpha(0xFFD98A, 0.5F * wound * fade));
		poses.rotateDegrees(Axis.YP, stopped ? 40 : s.age * 4);
		poses.rotateDegrees(Axis.ZP, turn);
		poses.scale(-3.2F, -3.2F, 3.2F);
		poses.translate(0, 0.5, 0);
		twoLayers(poses, out, "hourglass", Draw.FULL_BRIGHT, 0xFFFFFF, Mth.clamp(s.age / 6, 0, 1) * fade, m -> {
		});
	}
}
