package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.entity.TrainingDummy;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Wobbles on its post when hit, and flops about in the air. */
class DummyRenderer extends EntityRenderer<TrainingDummy, DummyRenderer.State> {
	static class State extends EntityRenderState {
		float yaw;
		float sinceHit;
		float tumble;
		float age;
		boolean hurt;
	}

	private static final Identifier TEXTURE = ProjectMagus.id("textures/entity/training_dummy.png");

	DummyRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.45F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(TrainingDummy dummy, State state, float partial) {
		super.extractRenderState(dummy, state, partial);
		state.yaw = Mth.rotLerp(partial, dummy.yBodyRotO, dummy.yBodyRot);
		state.sinceHit = dummy.tickCount - dummy.struckAt + partial;
		state.tumble = Mth.lerp(partial, dummy.tumbleBefore, dummy.tumble);
		state.age = dummy.tickCount + partial;
		state.hurt = dummy.hurtTime > 0 || dummy.deathTime > 0;
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector out, CameraRenderState camera) {
		float wobble = Mth.cos(state.sinceHit * 0.75F) * (float) Math.exp(-state.sinceHit * 0.13F) * (1 - state.tumble);
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - state.yaw);
		poses.translate(0, 0.9, 0);
		poses.rotateDegrees(Axis.XP, 62 * state.tumble);
		poses.rotateDegrees(Axis.ZP, 14 * state.tumble * Mth.sin(state.age * 0.35F));
		poses.translate(0, -0.9, 0);
		poses.scale(-1, -1, 1);
		Draw.model(poses, out, "training_dummy", RenderTypes.entityCutout(TEXTURE), state.lightCoords, state.hurt ? 0xFFFF8A80 : 0xFFFFFFFF, m -> {
			float flail = state.tumble * Mth.sin(state.age * 0.6F);
			m.bone("body").xRot = -0.42F * wobble;
			m.bone("head").xRot = -0.35F * wobble + 0.3F * flail;
			m.bone("head").zRot = 0.12F * wobble;
			m.bone("arm_left").zRot = 0.3F * wobble - 0.5F * flail;
			m.bone("arm_right").zRot = -0.3F * wobble + 0.5F * flail;
		});
		poses.popPose();
		super.submit(state, poses, out, camera); // the writing over its head
	}
}
