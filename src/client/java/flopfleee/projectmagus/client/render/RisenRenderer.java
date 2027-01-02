package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.AeonCopyEntity;
import flopfleee.projectmagus.entity.RisenEntity;
import flopfleee.projectmagus.entity.RisenEntity.Act;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** It's the same shape that it always was. It has just got something in its eyes. Notice that there's nothing under it. */
class RisenRenderer extends DuskRenderer<RisenEntity> {
	private static final Identifier SKIN = ProjectMagus.id("textures/entity/noctharoth_risen.png");
	private static final Identifier GLOW = ProjectMagus.id("textures/entity/noctharoth_risen_glow.png");
	private static final float SIZE = 3.1F, SMALL = 1.38F;
	private static final float[] REST = {-0.35F, 0.4F, -0.7F, -0.35F, -0.4F, -0.7F, 0.14F, 0.08F, 0, 0.3F, 0, 0};
	private static final Map<LivingEntity, float[][]> BODIES = new WeakHashMap<>();

	RisenRenderer(EntityRendererProvider.Context context) {
		super(context, 0);
	}

	@Override
	int since(RisenEntity mob) {
		return mob.actSince;
	}

	@Override
	protected boolean affectedByCulling(RisenEntity him) {
		return false;
	}

	/** Everything gets to where it's going a bit late. {@code {now, before, {tick}}}. */
	private static float[] eased(LivingEntity who, float[] to, float partial) {
		float[][] body = BODIES.computeIfAbsent(who, w -> new float[][]{REST.clone(), REST.clone(), {who.tickCount - 1}});
		int behind = Math.min(4, who.tickCount - (int) body[2][0]);
		for (int k = 0; k < behind; k++) {
			body[1] = body[0].clone();
			for (int i = 0; i < to.length; i++) {
				body[0][i] += (to[i] - body[0][i]) * (Math.abs(to[i] - body[0][i]) > 1.4F ? 0.42F : i > 8 || i == 7 ? 0.17F : 0.25F);
			}
		}
		body[2][0] = who.tickCount;
		float[] out = new float[to.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = Mth.lerp(partial, body[1][i], body[0][i]);
		}
		return out;
	}

	private static float[] roar() {
		return new float[]{-1.0F, 1.25F, -0.5F, -1.0F, -1.25F, -0.5F, 1.25F, -0.3F, -0.65F, 1, 1, 0};
	}

	private static float[] wanted(RisenEntity him, int t) {
		float breath = Mth.sin(him.tickCount * 0.06F);
		float[] w = REST.clone();
		w[0] += 0.1F * breath;
		w[3] -= 0.1F * breath;
		return switch (him.act()) {
			case ARRIVE -> t < 150 ? new float[]{-0.25F, 0.55F, -0.35F, -0.25F, -0.55F, -0.35F, 0.5F, -0.15F, -0.85F, 0.2F, 1, 0} : roar();
			case CLAWS -> {
				int in = Math.floorMod(t - 6, 28);
				boolean cut = t >= 6 && in >= 19, left = ((t - 6) / 28) % 2 == 1;
				float[] c = cut ? new float[]{-0.55F, -0.75F, 0, 0.35F, -0.7F, -0.5F, 0.7F, 0.6F, 0.1F, -0.2F, 0, 0} : new float[]{-2.5F, 1.15F, -0.9F, 0.1F, -0.6F, -0.6F, 0.4F, -0.15F, -0.2F, 0.8F, 0, 0};
				yield left ? new float[]{c[3], -c[4], c[5], c[0], -c[1], c[2], c[6], c[7], c[8], c[9], c[10], c[11]} : c;
			}
			case DEAD_STARS -> new float[]{-2.75F, 0.5F + 0.2F * Mth.sin(t * 0.25F), -0.2F, -2.75F, -0.5F - 0.2F * Mth.cos(t * 0.25F), -0.2F, 0.5F, -0.1F, -0.55F, 1, 1, 0};
			case SNUFF -> t < 50 ? new float[]{-1.6F, 0.05F, -0.05F, 0.2F, -0.5F, -0.9F, 0.1F, 0.25F, 0.1F, 0.3F, 0, 0} : new float[]{-1.1F, 0.3F, -1.9F, 0.2F, -0.5F, -0.9F, 0.9F, 0, -0.1F, 0.6F, 0, 0};
			case TURN -> t < RisenEntity.TURNED ? new float[]{-0.9F, 0.5F, 0.1F, -0.9F, -0.5F, 0.1F, 0.3F, 0.5F, 0.3F, 0.2F, 0, 0} : t < RisenEntity.TURNS_BACK ? new float[]{-2.9F, 0.45F, -0.1F, -2.9F, -0.45F, -0.1F, 0.8F, -0.3F, -0.7F, 1, 1, 0} : new float[]{-0.7F, 0.3F, 0, -0.7F, -0.3F, 0, 0.6F, 0.6F, 0.2F, 0, 0, 0};
			case STILL -> t < 30 ? new float[]{-1.3F, -0.6F, -1, -1.3F, 0.6F, -1, 0, 0.1F, 0.1F, -0.6F, 1, 0} : t < 66 ? new float[]{-2.85F, 0.3F, -0.6F, -2.85F, -0.3F, -0.6F, 0.4F, -0.2F, -0.1F, 1, 0, 0} : new float[]{-0.75F, 0.3F, 0, -0.75F, -0.3F, 0, 1, 0.6F, 0.2F, 0, 0, 0};
			case REEL -> new float[]{-0.15F, 0.5F, -0.15F, -0.25F, -0.6F, -0.2F, 1.3F, 0.62F, 0.75F, -0.6F, 0.5F, 2.2F};
			case LIGHTS -> t < 50 ? new float[]{-2.1F, -0.5F, -1.9F, -2.1F, 0.5F, -1.9F, 0.2F, 0.3F, 0.5F, -0.8F, 1, 0} : t < RisenEntity.ON ? roar() : new float[]{-0.4F, 0.7F, -0.3F, -0.4F, -0.7F, -0.3F, 0.9F, -0.25F, -0.9F, 0.4F, 1, 0};
			case GONE -> new float[]{-0.2F, 0.45F, -0.3F, -0.2F, -0.45F, -0.3F, 0.3F, t < 100 ? 0.4F : 0, t < 100 ? 0.5F : -0.75F, 0.1F, 1, t < 100 ? 2.2F : 0};
			default -> w;
		};
	}

	@Override
	public void submit(State<RisenEntity> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		RisenEntity him = s.mob;
		if (him == null) {
			return;
		}
		Act act = him.act();
		float t = s.stage, gone = act == Act.GONE ? Mth.clamp((t - 322) / 70, 0, 1) : 0, rise = act == Act.ARRIVE ? Draw.easeOut(Mth.clamp(t / 70, 0, 1)) : 1;
		if (gone >= 1) {
			return;
		}
		if (act == Act.SPLIT) {
			// Just like the others.
			figure(poses, out, view, him, s.age, s.yaw, s.x, s.y, s.z, eased(him, REST, s.age - him.tickCount), false, 1, 2);
			return;
		}
		float[] p = eased(him, wanted(him, (int) t), s.age - him.tickCount);
		Draw.begin(new Vec3(s.x, s.y + 4, s.z), view.pos);
		Quaternionf facing = new Quaternionf(view.orientation);
		double sunk = -16 * (1 - rise) - p[11] + 9 * gone * gone;
		Vec3 back = Vec3.directionFromRotation(0, s.yaw).scale(-1), halo = back.scale(2.6).add(0, 13.8 + sunk, 0);
		// It used to have a black sun there. It has put something else up instead.
		boolean dark = act == Act.LIGHTS && t > 50 && t < RisenEntity.ON + 130;
		float on = rise * (1 - gone) * (dark ? 0.15F : 1), phase = Math.min(3, him.phase() - 1);
		Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, halo, 9.5F + phase, s.age * 0.3F, Draw.alpha(0xB8C4FF, 0.55F * on));
		Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, halo, 4.9F, 0, Draw.alpha(0x04040E, on));
		Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, halo, 4.9F, 0, Draw.alpha(0xFFFFFF, 0.9F * on));
		for (int i = 0; i < 24; i++) {
			double a = i * 2.39996 + s.age * 0.002, r = 4.3 * Math.sqrt((i + 0.5) / 24);
			Vec3 off = new Vec3(new org.joml.Vector3f((float) (Math.cos(a) * r), (float) (Math.sin(a) * r), 0.05F).rotate(facing));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, halo.add(off), 0.3F + 0.25F * (0.5F + 0.5F * Mth.sin(s.age * 0.1F + i * 1.7F)), 0, Draw.alpha(i % 4 == 0 ? 0xFFDCA0 : 0xE0E8FF, 0.9F * on));
		}
		if (act == Act.REEL) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, new Vec3(0, 6.5, 0).subtract(back.scale(2.4)), 4 + 0.6F * Mth.sin(s.age * 0.5F), s.age * 2, Draw.alpha(0xFFE8B0, 0.9F));
		}
		poses.pushPose();
		poses.translate(0, sunk, 0);
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		float size = SIZE * (1 - 0.3F * gone);
		poses.scale(-size, -size, size);
		float pitch = Mth.clamp(s.pitch, -40, 40) * Mth.DEG_TO_RAD;
		draw(poses, out, p, s.age, phase * 0.7F, pitch, 1 - gone, s.hurt, dark ? 0.25F : 1);
		poses.popPose();
	}

	private static void draw(PoseStack poses, SubmitNodeCollector out, float[] p, float age, float phase, float pitch, float solid, boolean hurt, float glow) {
		Consumer<GeoModel> mould = m -> NoctharothRenderer.mould(m, p, age, phase, pitch, 0, false);
		Draw.model(poses, out, "noctharoth", solid >= 1 ? RenderTypes.entityCutout(SKIN) : RenderTypes.entityTranslucent(SKIN), Draw.FULL_BRIGHT, Draw.alpha(hurt ? 0xFFC4C4 : 0xFFFFFF, solid), mould);
		Draw.model(poses, out, "noctharoth", RenderTypes.eyes(GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, solid * glow * (0.8F + 0.2F * Mth.sin(age * 0.09F))), mould);
	}

	/** One of seven. @param shadow which is the only difference there is */
	private static void figure(PoseStack poses, SubmitNodeCollector out, CameraRenderState view, LivingEntity who, float age, float yaw, double x, double y, double z, float[] p, boolean shadow, float solid, float phase) {
		Draw.begin(new Vec3(x, y + 2, z), view.pos);
		Quaternionf facing = new Quaternionf(view.orientation);
		if (shadow) {
			// Inwards, which is where anybody looking for one will be standing, and it's a good long one.
			Vec3 off = flopfleee.projectmagus.stair.Stair.CENTRE.multiply(1, 0, 1).subtract(x, 0, z).normalize();
			poses.pushPose();
			poses.translate(0, 0.07, 0);
			poses.rotate(new Quaternionf().rotationY((float) Math.atan2(off.x, off.z)));
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.translate(0, 0.01 * i, 1.4 + i * 1.9);
				poses.scale(1, 1, 1.7F);
				Draw.disc(poses, out, MagusRenderTypes.haze("orb"), 1.75F - 0.3F * i, 0, Draw.alpha(0x020208, 0.8F - 0.14F * i));
				poses.popPose();
			}
			poses.popPose();
		}
		Vec3 halo = Vec3.directionFromRotation(0, yaw).scale(-1.15).add(0, 6.1, 0);
		Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, halo, 4.3F, age * 0.3F, Draw.alpha(0xB8C4FF, 0.5F * solid));
		Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, halo, 2.2F, 0, Draw.alpha(0x04040E, solid));
		Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, halo, 2.2F, 0, Draw.alpha(0xFFFFFF, 0.9F * solid));
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - yaw);
		poses.scale(-SMALL, -SMALL, SMALL);
		draw(poses, out, p, age, phase * 0.7F, 0, solid, false, 1);
		poses.popPose();
	}

	static class Copy extends DuskRenderer<AeonCopyEntity> {
		Copy(EntityRendererProvider.Context context) {
			super(context, 0);
		}

		@Override
		int since(AeonCopyEntity mob) {
			return 0;
		}

		@Override
		protected boolean affectedByCulling(AeonCopyEntity copy) {
			return false;
		}

		@Override
		public void submit(State<AeonCopyEntity> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			if (s.mob == null) {
				return;
			}
			float[] to = s.mob.striking() ? new float[]{-2.5F, 0.4F, -0.4F, -2.5F, -0.4F, -0.4F, 0.8F, -0.1F, -0.3F, 1, 1, 0} : REST;
			figure(poses, out, view, s.mob, s.age, s.yaw, s.x, s.y, s.z, eased(s.mob, to, s.age - s.mob.tickCount), true, 1, 2);
		}
	}
}
