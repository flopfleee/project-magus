package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.HolyEntity;
import flopfleee.projectmagus.magic.Hallowed;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Everything made by a spell of light: gold at the edges, white in the middle, and always a clean line. */
class HolyRenderer extends MagicRenderer<HolyEntity> {
	private static final int GOLD = 0xFFC860;
	private static final int PALE = 0xFFF4D8;

	HolyRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<HolyEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		HolyEntity holy = s.entity;
		float fade = s.stage == HolyEntity.LIVE ? 1 : 1 - Mth.clamp(s.stageAge / 10, 0, 1);
		Vec3 here = new Vec3(s.x, s.y, s.z);
		LivingEntity owner = holy.getOwner();
		switch (holy.kind()) {
			case LANCE -> {
				if (owner == null) {
					return;
				}
				Vec3 at = owner.getPosition(s.partial).subtract(here);
				float yaw = owner.getPreciseBodyRotation(s.partial);
				Vec3 way = Vec3.directionFromRotation(0, holy.getYRot());
				float grown = Draw.easeOut(s.age / 3) * fade;
				Vec3 grip = at.add(0, 1.15, 0).add(way.scale(0.2));
				List<Vec3> shaft = List.of(grip.add(way.scale(3.6 * grown)), grip.add(way.scale(2.2 * grown)), grip, grip.add(way.scale(-1.1 * grown)));
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), shaft, camera, 0.05F, 0.34F * grown, Draw.alpha(PALE, fade), Draw.alpha(GOLD, 0.7F * fade));
				Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), shaft, camera, 0.01F, 0.07F * grown, Draw.alpha(0xFFFFFF, fade), Draw.alpha(PALE, 0.9F * fade));
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, grip.add(way.scale(3.5 * grown)), 0.9F * grown, s.age * 9, Draw.alpha(PALE, 0.9F * fade));
				// The air it is pushing out of the way.
				poses.pushPose();
				Vec3 bow = grip.add(way.scale(2.6 * grown));
				poses.translate(bow.x, bow.y, bow.z);
				poses.rotateDegrees(Axis.YP, -holy.getYRot());
				for (int i = 0; i < 3; i++) {
					float t = (s.age * 0.12F + i / 3F) % 1;
					poses.pushPose();
					poses.translate(0, 0, -t * 2.4);
					Draw.panel(poses, out, MagusRenderTypes.glow("ring"), 0.3F + t * 1.3F, 0.3F + t * 1.3F, 0, Draw.alpha(GOLD, 0.6F * (1 - t) * fade));
					poses.popPose();
				}
				poses.popPose();
			}
			case HAND -> {
				LivingEntity saved = holy.getTarget();
				if (owner == null || saved == null) {
					return;
				}
				Vec3 from = owner.getPosition(s.partial).add(0, 1.3, 0).add(Vec3.directionFromRotation(0, owner.getPreciseBodyRotation(s.partial)).scale(0.5)).subtract(here);
				Vec3 to = saved.getPosition(s.partial).add(0, saved.getBbHeight() * 0.6, 0).subtract(here);
				float glow = fade * (1 - Mth.clamp((s.age - 11) / 5, 0, 1));
				if (owner != saved) {
					for (int k = 0; k < 3; k++) {
						List<Vec3> arm = new ArrayList<>();
						for (int i = 0; i <= 12; i++) {
							double t = i / 12.0;
							double lift = Math.sin(t * Math.PI) * (0.35 + 0.16 * k);
							double wave = Math.sin(t * 7 + s.age * 0.5 + k * 2.1) * 0.12 * Math.sin(t * Math.PI);
							arm.add(to.lerp(from, t).add(wave, lift + wave, -wave));
						}
						Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), arm, camera, 0.2F, 0.07F, Draw.alpha(0xD8FFF0, glow), Draw.alpha(0xA8F0D8, 0.5F * glow));
					}
				}
				Draw.sprite(poses, out, MagusRenderTypes.glow("palm"), facing, to, 1.15F * Draw.easeOutBack(s.age / 4), 0, Draw.alpha(0xD8FFF0, 0.85F * glow));
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, to, 1.9F, 0, Draw.alpha(0xA8F0D8, 0.7F * glow));
			}
			case BANNER -> banner(s, poses, out, facing, fade);
			case HUSH -> {
				float t = Mth.clamp(s.age / 10, 0, 1);
				float radius = (float) HolyEntity.HUSHED * Draw.easeOut(t);
				float glow = fade * (1 - Mth.clamp((s.age - 8) / 8, 0, 1));
				poses.pushPose();
				poses.translate(0, -0.9, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("sound_wave"), radius, s.age * 2, Draw.alpha(0xB8C8FF, 0.9F * glow));
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.04F, 0, Draw.alpha(0xFFFFFF, 0.8F * glow));
				poses.popPose();
				Draw.dome(poses, out, MagusRenderTypes.glow("band"), radius, s.age * 0.01F, 6, Draw.alpha(0xB8C8FF, 0.16F * glow), Draw.alpha(0xFFFFFF, 0));
			}
			case BIRD -> bird(s, poses, out, camera, facing, fade);
			case SWORD -> sword(s, poses, out, camera, owner, here, fade);
			case MERCY -> {
				LivingEntity kneeling = holy.getTarget();
				if (kneeling == null) {
					return;
				}
				Vec3 at = kneeling.getPosition(s.partial).subtract(here);
				float left = 1 - Mth.clamp(s.age / holy.life(), 0, 1);
				poses.translate(at.x, at.y + 0.04, at.z);
				// A ring that closes. While it is there, they are not to be touched.
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 0.5F + 1.2F * left, 0, Draw.alpha(0xA8F0D8, 0.95F * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("mandala_truce"), 1.7F, s.age, Draw.alpha(0xA8F0D8, 0.55F * fade));
				Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 1.1F, 1.0F, 1.5F, s.age * 0.02F, 5, Draw.alpha(0xA8F0D8, 0.4F * fade), Draw.alpha(0xFFFFFF, 0));
			}
		}
	}

	private static void banner(State<HolyEntity> s, PoseStack poses, SubmitNodeCollector out, Quaternionf facing, float fade) {
		float drop = Draw.easeOut(s.age / 3);
		float radius = (float) HolyEntity.SHELTER * Draw.easeOutBack(s.age / 9);
		float left = 1 - Mth.clamp(s.age / s.entity.life(), 0, 1);
		poses.pushPose();
		poses.translate(0, 0.04, 0);
		Draw.disc(poses, out, MagusRenderTypes.glow("mandala_dawn"), radius, s.age * 0.5F, Draw.alpha(0xFF9A6A, (0.3F + 0.4F * left) * fade));
		Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.06F, 0, Draw.alpha(GOLD, 0.7F * fade));
		Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), radius, radius, 0.7F, s.age * 0.004F, 12, Draw.alpha(0xFF9A6A, 0.35F * fade), Draw.alpha(GOLD, 0));
		poses.popPose();
		poses.pushPose();
		poses.translate(0, (1 - drop) * 2.2, 0);
		poses.rotateDegrees(Axis.YP, -s.entity.getYRot());
		Draw.geometry(poses, out, MagusRenderTypes.haze("solid"), (pose, vc) -> {
			float w = 0.045F;
			int wood = Draw.alpha(0x8A5A2C, fade);
			int lit = Draw.alpha(0xC08A48, fade);
			for (int side = 0; side < 4; side++) {
				float a = side * Mth.HALF_PI + Mth.HALF_PI / 2;
				float b = a + Mth.HALF_PI;
				int colour = side % 2 == 0 ? wood : lit;
				Draw.vertex(pose, vc, Mth.cos(a) * w, 0, Mth.sin(a) * w, 0, 1, colour);
				Draw.vertex(pose, vc, Mth.cos(b) * w, 0, Mth.sin(b) * w, 1, 1, colour);
				Draw.vertex(pose, vc, Mth.cos(b) * w, 3.1F, Mth.sin(b) * w, 1, 0, colour);
				Draw.vertex(pose, vc, Mth.cos(a) * w, 3.1F, Mth.sin(a) * w, 0, 0, colour);
			}
		});
		int cuts = 10;
		Draw.geometry(poses, out, MagusRenderTypes.haze("banner"), (pose, vc) -> {
			for (int i = 0; i < cuts; i++) {
				float u0 = (float) i / cuts;
				float u1 = (float) (i + 1) / cuts;
				float z0 = Mth.sin(u0 * 5 - s.age * 0.22F) * 0.13F * u0;
				float z1 = Mth.sin(u1 * 5 - s.age * 0.22F) * 0.13F * u1;
				// Lit by how it is turned, so that the folds can be seen.
				float light = 0.8F + 1.4F * (z1 - z0);
				int colour = Draw.alpha(Draw.mix(0x9A8468, 0xFFFFFF, Mth.clamp(light, 0, 1)), fade);
				float x0 = 0.05F + u0 * 0.95F;
				float x1 = 0.05F + u1 * 0.95F;
				Draw.vertex(pose, vc, x0, 1.05F, z0, u0, 1, colour);
				Draw.vertex(pose, vc, x1, 1.05F, z1, u1, 1, colour);
				Draw.vertex(pose, vc, x1, 2.95F, z1, u1, 0, colour);
				Draw.vertex(pose, vc, x0, 2.95F, z0, u0, 0, colour);
			}
		});
		poses.popPose();
		Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, new Vec3(0, 3.2 + (1 - drop) * 2.2, 0), 0.5F, s.age, Draw.alpha(PALE, 0.9F * fade));
	}

	private static void bird(State<HolyEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float fade) {
		Vec3 here = new Vec3(s.x, s.y, s.z);
		List<Vec3> trail = new ArrayList<>();
		trail.add(Vec3.ZERO);
		for (Vec3 past : s.entity.trail) {
			if (past.distanceToSqr(here) > 0.02) {
				trail.add(past.subtract(here));
			}
		}
		if (trail.size() > 2) {
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), trail, camera, 0.08F, 0.01F, Draw.alpha(GOLD, 0.4F * fade), Draw.alpha(GOLD, 0));
		}
		Vec3 way = trail.size() > 1 ? trail.get(1).scale(-1) : new Vec3(0, 0, 1);
		float yaw = (float) (Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG);
		float pitch = (float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG);
		float beat = Mth.sin(s.age * 1.1F + s.entity.seed() % 7) * 0.75F + 0.2F;
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.42F, 0, Draw.alpha(GOLD, 0.16F * fade));
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, yaw);
		poses.rotateDegrees(Axis.XP, pitch);
		Draw.geometry(poses, out, MagusRenderTypes.haze("bird_wing"), (pose, vc) -> {
			int white = Draw.alpha(0xFFFFFF, fade);
			for (int side = -1; side <= 1; side += 2) {
				float span = 0.52F;
				float up = beat * 0.34F;
				Draw.vertex(pose, vc, 0, 0, 0.24F, 0, 0, white);
				Draw.vertex(pose, vc, side * span, up, 0.2F, 1, 0, white);
				Draw.vertex(pose, vc, side * span, up, -0.28F, 1, 1, white);
				Draw.vertex(pose, vc, 0, 0, -0.24F, 0, 1, white);
			}
		});
		// Body and tail, as one narrow diamond.
		Draw.geometry(poses, out, MagusRenderTypes.haze("solid"), (pose, vc) -> {
			for (int k = 0; k < 2; k++) {
				float x = k == 0 ? 0.05F : 0;
				float y = k == 0 ? 0 : 0.05F;
				Draw.vertex(pose, vc, 0, 0, 0.27F, 0.5F, 0, Draw.alpha(0xFFFFFF, fade));
				Draw.vertex(pose, vc, x, y, 0.06F, 1, 0.5F, Draw.alpha(0xF0EADC, fade));
				Draw.vertex(pose, vc, 0, 0, -0.34F, 0.5F, 1, Draw.alpha(0xE0D8C8, fade));
				Draw.vertex(pose, vc, -x, -y, 0.06F, 0, 0.5F, Draw.alpha(0xF0EADC, fade));
			}
		});
		poses.popPose();
	}

	private static void sword(State<HolyEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, LivingEntity owner, Vec3 here, float fade) {
		if (owner == null) {
			return;
		}
		Vec3 at = owner.getPosition(s.partial).subtract(here).add(0, 0.75, 0);
		float glow = fade * (1 - Mth.clamp((s.age - 7) / 7, 0, 1));
		float swung = Draw.easeOut(s.age / 5);
		float reach = (float) Hallowed.SWEEP;
		// From behind the right shoulder to behind the left.
		float start = s.entity.getYRot() + 110;
		float end = start - 220 * swung;
		for (int layer = 0; layer < 3; layer++) {
			float inner = layer == 0 ? 1.4F : layer == 1 ? 3.6F : 5.6F;
			int hot = layer == 0 ? 0xFF5A18 : layer == 1 ? 0xFFA63A : 0xFFF2C8;
			float from = Math.max(end, start - 220);
			float tail = Math.min(start, from + 150 * (1 - 0.35F * layer / 2));
			Draw.geometry(poses, out, MagusRenderTypes.glow("fade_up"), (pose, vc) -> {
				int steps = 20;
				for (int i = 0; i < steps; i++) {
					float a0 = Mth.lerp((float) i / steps, from, tail) * Mth.DEG_TO_RAD;
					float a1 = Mth.lerp((float) (i + 1) / steps, from, tail) * Mth.DEG_TO_RAD;
					int c0 = Draw.alpha(hot, glow * (1 - (float) i / steps));
					int c1 = Draw.alpha(hot, glow * (1 - (float) (i + 1) / steps));
					float x = (float) at.x, y = (float) at.y, z = (float) at.z;
					Draw.vertex(pose, vc, x - Mth.sin(a0) * inner, y, z + Mth.cos(a0) * inner, 0.5F, 0.1F, c0);
					Draw.vertex(pose, vc, x - Mth.sin(a1) * inner, y, z + Mth.cos(a1) * inner, 0.5F, 0.1F, c1);
					Draw.vertex(pose, vc, x - Mth.sin(a1) * reach, y, z + Mth.cos(a1) * reach, 0.5F, 1, c1);
					Draw.vertex(pose, vc, x - Mth.sin(a0) * reach, y, z + Mth.cos(a0) * reach, 0.5F, 1, c0);
				}
			});
		}
		// The blade itself, lying flat at the front of it.
		poses.pushPose();
		poses.translate(at.x, at.y, at.z);
		poses.rotateDegrees(Axis.YP, -end);
		poses.rotateDegrees(Axis.XP, 90);
		poses.translate(0, reach / 2 + 0.3, 0);
		for (int i = 0; i < 2; i++) {
			Draw.panel(poses, out, MagusRenderTypes.glow("great_sword"), i == 0 ? 1.5F : 0.9F, reach / 2, 0, Draw.alpha(i == 0 ? 0xFF9A30 : 0xFFF6DC, glow));
		}
		poses.popPose();
	}
}
