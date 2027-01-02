package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.WhaleEntity;
import flopfleee.projectmagus.entity.WhalePart;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** A shadow whale, a length at a time. Each length is drawn where it is, so the whole of it bends. */
class WhaleRenderer<T extends LivingEntity> extends EntityRenderer<T, WhaleRenderer.State> {
	/** How big a pixel of it is. They are large pixels. */
	private static final float SIZE = 2;

	static class State extends EntityRenderState {
		WhaleEntity whale;
		/** Which length it is, or -1 for the head. */
		int place;
		float age, yaw, pitch, since, death;
		boolean hurt;
	}

	WhaleRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(T entity) {
		return false;
	}

	@Override
	public void extractRenderState(T entity, State s, float partial) {
		super.extractRenderState(entity, s, partial);
		s.whale = entity instanceof WhaleEntity whale ? whale : entity instanceof WhalePart part ? part.whale() : null;
		s.place = entity instanceof WhalePart part ? part.place() : -1;
		s.age = entity.tickCount + partial;
		s.yaw = Mth.rotLerp(partial, entity.yRotO, entity.getYRot());
		s.pitch = Mth.lerp(partial, entity.xRotO, entity.getXRot());
		if (s.whale != null) {
			s.age = s.whale.tickCount + partial;
			s.since = s.whale.tickCount - s.whale.stageSince + partial;
			s.hurt = s.whale.hurtTime > 5;
			// It goes out from the tail forwards, and the eyes are last.
			float gone = s.whale.stage() == WhaleEntity.SINKING ? s.since / WhaleEntity.SINK : 0;
			s.death = Mth.clamp(gone * 2.2F - (WhalePart.SIZE.length - 1 - s.place) * 0.17F, 0, 1);
		}
	}

	private static void draw(State s, PoseStack poses, SubmitNodeCollector out, String name, float glow, Consumer<GeoModel> pose) {
		// Never quite as dark as what is behind it, or there would be nothing to see but the stars.
		int light = s.lightCoords & 0xFFFF0000 | Math.max(s.lightCoords & 0xFFFF, 8 << 4);
		var skin = ProjectMagus.id("textures/entity/" + name + ".png");
		float left = 1 - s.death;
		Draw.model(poses, out, name, left > 0.98F ? RenderTypes.entityCutout(skin) : RenderTypes.entityTranslucent(skin), light, Draw.alpha(s.hurt ? 0xC8B0FF : 0xFFFFFF, left), pose);
		Draw.model(poses, out, name, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + name + "_glow.png")), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, Math.min(1, glow) * left), pose);
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.whale == null || s.death >= 1) {
			return;
		}
		Draw.begin(new Vec3(s.x, s.y + 2, s.z), view.pos);
		int stage = s.whale.stage();
		float t = s.age;
		// One long slow beat, that goes down the length of it.
		float quick = stage == WhaleEntity.DIVING ? 0.2F : stage == WhaleEntity.DRIFTING ? 0.055F : 0.085F;
		float beat = t * quick - (s.place + 1) * 0.55F;
		float angry = stage == WhaleEntity.DRIFTING || stage == WhaleEntity.SINKING ? 0 : 1;
		float glow = 0.8F + 0.14F * Mth.sin(t * 0.06F - s.place * 0.7F) + 0.2F * angry;
		float singing = stage == WhaleEntity.CALLING ? Mth.clamp(s.since / 16, 0, 1) * Mth.clamp((125 - s.since) / 16, 0, 1) : 0;
		poses.pushPose();
		poses.translate(0, 0.35 * Mth.sin(beat), 0);
		// Everything pivots about the middle of itself.
		poses.translate(0, 2, 0);
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.rotateDegrees(Axis.XP, -s.pitch);
		poses.scale(-SIZE, -SIZE, SIZE);
		poses.translate(0, 1, 0);
		if (s.place < 0) {
			float gape = 0.05F + 0.03F * Mth.sin(t * 0.05F) + 0.38F * singing + (stage == WhaleEntity.DIVING ? 0.5F * Mth.clamp(s.since / 10, 0, 1) : 0) + (stage == WhaleEntity.WARNING ? 0.14F : 0);
			draw(s, poses, out, "whale_head", glow + singing, m -> {
				m.bone("jaw").xRot = gape;
				m.bone("skull").xRot = -0.25F * gape;
				m.bone("jaw").z += 1;
			});
		} else if (s.place < 5) {
			float size = WhalePart.SIZE[s.place];
			poses.translate(0, -(1 - size), 0);
			poses.scale(size, size, s.place > 2 ? 0.9F : 1);
			draw(s, poses, out, "whale_body", glow, m -> {
			});
			if (s.place == 0 || s.place == 3) {
				float scale = s.place == 0 ? 1 : 0.6F;
				float fold = stage == WhaleEntity.DIVING ? 0.55F : 0;
				poses.pushPose();
				poses.translate(0, 0.1, 0);
				poses.scale(scale, scale, scale);
				draw(s, poses, out, "whale_fins", glow, m -> {
					for (int side = -1; side <= 1; side += 2) {
						String n = side > 0 ? "left" : "right";
						for (int i = 0; i < 3; i++) {
							m.bone("fin_" + n + i).zRot = -side * ((0.2F + 0.1F * i) * Mth.sin(beat - i * 0.7F) + 0.05F - 0.5F * fold * (i == 0 ? 1 : 0.3F));
							m.bone("fin_" + n + i).yRot = -side * (0.14F + fold * 0.7F * (i == 0 ? 1 : 0.5F));
						}
					}
				});
				poses.popPose();
			}
		} else {
			float size = WhalePart.SIZE[s.place] + 0.2F;
			poses.translate(0, -(1 - size), 0);
			poses.scale(size, size, size);
			draw(s, poses, out, "whale_tail", glow, m -> {
				m.bone("tail").xRot = 0.1F * Mth.sin(beat);
				m.bone("tip").xRot = 0.22F * Mth.sin(beat - 0.6F);
				m.bone("fluke_left").xRot = m.bone("fluke_right").xRot = 0.3F * Mth.sin(beat - 1.2F);
				m.bone("fluke_left").zRot = 0.14F - 0.1F * Mth.sin(beat - 1.2F);
				m.bone("fluke_right").zRot = -0.14F + 0.1F * Mth.sin(beat - 1.2F);
			});
		}
		poses.popPose();

		float left = 1 - s.death;
		Vec3 camera = view.pos.subtract(s.x, s.y, s.z);
		Quaternionf facing = new Quaternionf(view.orientation);
		Vec3 ahead = Vec3.directionFromRotation(s.pitch, s.yaw);
		Vec3 across = Vec3.directionFromRotation(0, s.yaw - 90);
		// A few stars that have come loose, going along with it.
		for (int i = 0; i < 4; i++) {
			float k = i * 2.4F + s.place * 1.3F;
			Vec3 at = across.scale(4.4 * Mth.sin(t * 0.013F + k)).add(ahead.scale(2.6 * Mth.cos(t * 0.017F + k * 2))).add(0, 1.2 + 3 * Mth.sin(t * 0.011F + k * 3), 0);
			float twinkle = 0.5F + 0.5F * Mth.sin(t * 0.13F + k * 5);
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 0.25F + 0.3F * twinkle, t + k * 40, Draw.alpha(i % 2 == 0 ? 0xC8D4FF : 0xD8B0FF, 0.8F * twinkle * left));
		}
		if (s.place < 0) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, ahead.scale(3).add(0, 0.9, 0), 3.4F + 3 * singing, 0, Draw.alpha(0x7A5CE8, (0.18F + 0.5F * singing + 0.15F * angry) * left));
		}
		if (s.place == 5) {
			// What it leaves behind it, like ink.
			for (int i = -2; i <= 2; i++) {
				List<Vec3> trail = new ArrayList<>();
				for (int j = 0; j <= 12; j++) {
					double wave = Math.sin(t * 0.07 - j * 0.5 + i) * j * 0.13;
					trail.add(ahead.scale(-5.5 - j * 1.3).add(across.scale(i * (1.1 + j * 0.12) + wave)).add(0, 2.2 + 0.1 * j * Math.sin(t * 0.05 - j * 0.35 + i * 2), 0));
				}
				Draw.ribbon(poses, out, MagusRenderTypes.haze("wisp_trail"), trail, camera, 0.8F, 0.1F, Draw.alpha(0x1A1236, 0.75F * left), Draw.alpha(0x1A1236, 0));
				Draw.ribbon(poses, out, MagusRenderTypes.glow("wisp_trail"), trail, camera, 0.4F, 0.05F, Draw.alpha(i % 2 == 0 ? 0x8C6CFF : 0x6CB8FF, 0.5F * left), Draw.alpha(0x8C6CFF, 0));
			}
		}
		super.submit(s, poses, out, view);
	}
}
