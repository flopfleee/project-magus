package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.entity.KilnMob;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;

/** Slag hounds and the unfinished, both of which are mostly a matter of when to wind up. */
class KilnMobRenderer extends EntityRenderer<KilnMob, KilnMobRenderer.State> {
	static class State extends EntityRenderState {
		KilnMob mob;
		float age;
		float yaw;
		float look;
		float pitch;
		float walk;
		float speed;
		float stage;
		float death;
		boolean hurt;
	}

	KilnMobRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0.5F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(KilnMob mob, State state, float partial) {
		super.extractRenderState(mob, state, partial);
		state.mob = mob;
		state.age = mob.tickCount + partial;
		state.yaw = Mth.rotLerp(partial, mob.yBodyRotO, mob.yBodyRot);
		state.look = Mth.wrapDegrees(Mth.rotLerp(partial, mob.yHeadRotO, mob.yHeadRot) - state.yaw);
		state.pitch = mob.getViewXRot(partial);
		state.walk = mob.walkAnimation.position(partial);
		state.speed = Math.min(1, mob.walkAnimation.speed(partial));
		state.stage = mob.tickCount - mob.stageSince + partial;
		state.death = mob.deathTime == 0 ? 0 : Math.min(1, (mob.deathTime + partial) / 16);
		state.hurt = mob.hurtTime > 0;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.mob == null) {
			return;
		}
		KilnMob mob = s.mob;
		String name = mob.hound ? "slag_hound" : "unfinished";
		Draw.begin(new net.minecraft.world.phys.Vec3(s.x, s.y + 1, s.z), view.pos);
		float wind = mob.stage() == KilnMob.WINDING ? Draw.easeOut(Mth.clamp(s.stage / (mob.windup() * 0.7F), 0, 1)) : 0;
		float strike = mob.stage() == KilnMob.STRIKING ? 1 : mob.stage() == KilnMob.RESTING ? Mth.clamp(1 - s.stage / 16, 0, 1) : 0;
		Consumer<GeoModel> pose = mob.hound ? m -> hound(m, s, wind, strike) : m -> unfinished(m, s, wind, strike);
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.rotateDegrees(Axis.ZP, 88 * s.death);
		poses.scale(-1, -1, 1);
		int tint = s.hurt ? 0xFFFF9A80 : mob.brittle() ? 0xFFB8DCFF : 0xFFFFFFFF;
		Draw.model(poses, out, name, RenderTypes.entityCutout(ProjectMagus.id("textures/entity/" + name + ".png")), s.lightCoords, tint, pose);
		if (!mob.brittle()) {
			float pulse = mob.stoked() ? 1 : 0.7F + 0.3F * Mth.sin(s.age * 0.15F) + 0.5F * wind;
			Draw.model(poses, out, name, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + name + "_glow.png")), Draw.FULL_BRIGHT, 0xFF000000 | Draw.mix(0x201010, 0xFFFFFF, Math.min(1, pulse) * (1 - s.death)), pose);
		}
		poses.popPose();
		super.submit(s, poses, out, view);
	}

	private static void hound(GeoModel m, State s, float wind, float strike) {
		float swing = s.walk * 0.9F;
		m.bone("body").xRot = 0.16F * wind - 0.25F * strike;
		m.bone("body").y += 2.4F * wind;
		m.bone("head").xRot = s.pitch * Mth.DEG_TO_RAD - 0.2F * wind - 0.15F * strike;
		m.bone("head").yRot = Mth.clamp(s.look, -50, 50) * Mth.DEG_TO_RAD;
		m.bone("jaw").xRot = 0.08F + 0.5F * wind + 0.6F * strike;
		m.bone("tail").xRot = 0.5F + 0.15F * Mth.sin(s.age * 0.2F) - 0.6F * strike;
		m.bone("tail").yRot = 0.25F * Mth.sin(s.age * 0.3F);
		String[] legs = {"fl", "br", "fr", "bl"};
		for (int i = 0; i < 4; i++) {
			boolean front = legs[i].startsWith("f");
			float step = Mth.cos(swing + (i < 2 ? 0 : Mth.PI)) * s.speed;
			m.bone("leg_" + legs[i]).xRot = 0.9F * step + (front ? -0.9F * strike - 0.3F * wind : 1.0F * strike + 0.55F * wind);
			m.bone("paw_" + legs[i]).xRot = Math.max(0, -step) * 0.7F + (front ? 0.5F * wind : -0.8F * wind);
		}
	}

	private static void unfinished(GeoModel m, State s, float wind, float strike) {
		float swing = s.walk * 0.55F;
		float step = Mth.cos(swing) * s.speed;
		m.bone("leg_right").xRot = 0.7F * step;
		m.bone("leg_left").xRot = -0.7F * step;
		m.bone("shin_right").xRot = Math.max(0, -step) * 0.6F;
		m.bone("shin_left").xRot = Math.max(0, step) * 0.6F;
		m.bone("hips").zRot = 0.05F * Mth.sin(swing) * s.speed;
		m.bone("chest").xRot = 0.1F - 0.3F * wind + 0.7F * strike;
		m.bone("chest").zRot = 0.07F + 0.03F * Mth.sin(s.age * 0.05F);
		m.bone("chest").yRot = 0.35F * wind - 0.25F * strike;
		m.bone("head").yRot = Mth.clamp(s.look, -60, 60) * Mth.DEG_TO_RAD;
		m.bone("head").xRot = s.pitch * Mth.DEG_TO_RAD + 0.15F * wind;
		m.bone("arm_right").xRot = -0.5F * step - 2.6F * wind - 0.8F * strike;
		m.bone("arm_right").zRot = 0.08F;
		m.bone("fore_right").xRot = -0.15F - 0.5F * wind;
		m.bone("arm_left").xRot = 0.6F * step - 0.5F * wind;
		m.bone("fore_left").xRot = -0.5F - 0.1F * Mth.sin(s.age * 0.11F);
	}
}
