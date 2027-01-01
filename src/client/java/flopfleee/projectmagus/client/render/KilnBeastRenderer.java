package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.entity.KilnBeast;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/** Kilnbacks, which plod, and ashlings, which don't. */
class KilnBeastRenderer extends EntityRenderer<KilnBeast, KilnBeastRenderer.State> {
	static class State extends EntityRenderState {
		boolean big;
		float age;
		float yaw;
		float look;
		float pitch;
		float walk;
		float speed;
		float death;
		boolean hurt;
	}

	KilnBeastRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(KilnBeast beast, State state, float partial) {
		super.extractRenderState(beast, state, partial);
		state.big = beast.big;
		state.age = beast.tickCount + partial;
		state.yaw = Mth.rotLerp(partial, beast.yBodyRotO, beast.yBodyRot);
		state.look = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partial, beast.yHeadRotO, beast.yHeadRot) - state.yaw), -50, 50);
		state.pitch = beast.getViewXRot(partial);
		state.walk = beast.walkAnimation.position(partial);
		state.speed = Math.min(1, beast.walkAnimation.speed(partial));
		state.death = beast.deathTime == 0 ? 0 : Math.min(1, (beast.deathTime + partial) / 16);
		state.hurt = beast.hurtTime > 0;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		String name = s.big ? "kilnback" : "ashling";
		Draw.begin(new net.minecraft.world.phys.Vec3(s.x, s.y + 1, s.z), view.pos);
		Consumer<GeoModel> pose = s.big ? m -> kilnback(m, s) : m -> ashling(m, s);
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.rotateDegrees(Axis.ZP, 88 * s.death);
		poses.scale(-1, -1, 1);
		Draw.model(poses, out, name, RenderTypes.entityCutout(ProjectMagus.id("textures/entity/" + name + ".png")), s.lightCoords, s.hurt ? 0xFFFF9A80 : 0xFFFFFFFF, pose);
		float pulse = (s.big ? 0.75F + 0.25F * Mth.sin(s.age * 0.06F) : 0.85F + 0.15F * Mth.sin(s.age * 0.4F)) * (1 - s.death);
		Draw.model(poses, out, name, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + name + "_glow.png")), Draw.FULL_BRIGHT, 0xFF000000 | Draw.mix(0x201010, 0xFFFFFF, pulse), pose);
		poses.popPose();
		super.submit(s, poses, out, view);
	}

	private static void kilnback(GeoModel m, State s) {
		float swing = s.walk * 0.7F;
		String[] legs = {"fl", "br", "fr", "bl"};
		for (int i = 0; i < 4; i++) {
			m.bone("leg_" + legs[i]).xRot = 0.5F * Mth.cos(swing + (i < 2 ? 0 : Mth.PI)) * s.speed;
		}
		m.bone("body").zRot = 0.035F * Mth.sin(swing) * s.speed;
		m.bone("body").y += 0.4F * Mth.sin(s.age * 0.05F);
		m.bone("head").yRot = 0.6F * s.look * Mth.DEG_TO_RAD;
		m.bone("head").xRot = 0.5F * s.pitch * Mth.DEG_TO_RAD + 0.08F * Mth.sin(s.age * 0.04F);
		m.bone("tail").yRot = 0.2F * Mth.sin(s.age * 0.07F);
	}

	private static void ashling(GeoModel m, State s) {
		float swing = s.walk * 1.6F;
		m.bone("leg_right").xRot = 1.1F * Mth.cos(swing) * s.speed;
		m.bone("leg_left").xRot = -1.1F * Mth.cos(swing) * s.speed;
		// Arms up when it is running, which is most of the time.
		m.bone("arm_right").xRot = -2.9F * s.speed + 0.3F * Mth.sin(swing);
		m.bone("arm_left").xRot = -2.9F * s.speed - 0.3F * Mth.sin(swing);
		m.bone("body").y += Math.abs(Mth.sin(swing)) * 0.8F * s.speed;
		m.bone("body").yRot = 0.5F * s.look * Mth.DEG_TO_RAD;
		m.bone("flame").yScale = 1 + 0.35F * Mth.sin(s.age * 0.7F);
		m.bone("flame").zRot = 0.2F * Mth.sin(s.age * 0.43F);
	}
}
