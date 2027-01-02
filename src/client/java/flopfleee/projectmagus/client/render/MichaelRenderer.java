package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DukePose;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.client.fx.MichaelFx;
import flopfleee.projectmagus.client.fx.MichaelPose;
import flopfleee.projectmagus.entity.MichaelEntity;
import flopfleee.projectmagus.entity.MichaelEntity.Act;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

class MichaelRenderer extends EntityRenderer<MichaelEntity, MichaelRenderer.State> {
	static class State extends EntityRenderState {
		MichaelEntity michael;
		float partial;
		float age;
		float yaw;
		float look;
		float pitch;
		float act;
		boolean hurt;
	}

	private static final Identifier SKIN = ProjectMagus.id("textures/entity/michael.png");
	private static final Identifier GLOW = ProjectMagus.id("textures/entity/michael_glow.png");

	private static final class Body {
		float[] now;
		float[] before;
		int tick = -1;
	}

	private static final Map<MichaelEntity, Body> BODIES = new WeakHashMap<>();

	MichaelRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(MichaelEntity entity) {
		return false;
	}

	@Override
	public void extractRenderState(MichaelEntity michael, State state, float partial) {
		super.extractRenderState(michael, state, partial);
		state.michael = michael;
		state.partial = partial;
		state.age = michael.tickCount + partial;
		state.yaw = Mth.rotLerp(partial, michael.yBodyRotO, michael.yBodyRot);
		state.look = Mth.wrapDegrees(Mth.rotLerp(partial, michael.yHeadRotO, michael.yHeadRot) - state.yaw);
		state.pitch = michael.getViewXRot(partial);
		state.act = michael.tickCount - michael.actSince + partial;
		state.hurt = michael.hurtTime > 6;
		if (michael.act() == Act.DAY && state.act > MichaelEntity.DAY_FROM - MichaelEntity.DAY_TURN) {
			// Worked out here to the frame, as what the server sends comes in steps.
			float into = Mth.clamp((state.act - MichaelEntity.DAY_FROM + MichaelEntity.DAY_TURN) / 4, 0, 1);
			state.yaw = Mth.rotLerp(into, state.yaw, michael.dayYaw(state.act));
			state.look *= 1 - into;
			state.pitch *= 1 - into;
		}
	}

	private static float[] pose(MichaelEntity michael, float partial) {
		Body body = BODIES.computeIfAbsent(michael, m -> new Body());
		if (body.tick != michael.tickCount) {
			double walk = michael.position().subtract(michael.xo, michael.yo, michael.zo).horizontalDistance();
			float[] to = MichaelPose.of(michael.act(), michael.tickCount, michael.tickCount - michael.actSince, michael.phase(), (float) walk);
			if (body.now == null || michael.tickCount - body.tick > 5) {
				body.now = to.clone();
			}
			body.before = body.now.clone();
			for (int i = 0; i < to.length; i++) {
				body.now[i] += (to[i] - body.now[i]) * 0.68F;
			}
			body.now[MichaelPose.FLAP] = body.before[MichaelPose.FLAP] + 0.2F + 0.2F * body.now[MichaelPose.BEAT];
			body.tick = michael.tickCount;
		}
		float[] out = new float[MichaelPose.CHANNELS];
		for (int i = 0; i < out.length; i++) {
			out[i] = Mth.lerp(partial, body.before[i], body.now[i]);
		}
		return out;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.michael == null) {
			return;
		}
		Vec3 at = new Vec3(s.x, s.y, s.z);
		Vec3 camera = view.pos.subtract(at);
		Draw.begin(at.add(0, 2, 0), view.pos);
		Act act = s.michael.act();
		float t = s.age;
		int phase = s.michael.phase();
		float[] p = pose(s.michael, s.partial);
		boolean winged = phase == 3;
		boolean given = act == Act.GIVE;
		float size = MichaelFx.SIZE;
		float burn = winged && !given ? act == Act.UNFOLD ? Mth.clamp((s.act - 46) / 12, 0, 1) : 1 : 0;

		// A wheel of light behind him, which he only bothers with once he has his wings out.
		Vec3 back = Vec3.directionFromRotation(0, s.yaw).scale(winged ? -1.9 : -0.75);
		float head = 3.15F - p[DukePose.DROP] / 16 * size;
		poses.pushPose();
		poses.translate(back.x * (winged ? 1 : 0.4), winged ? head - 0.4 : head, back.z * (winged ? 1 : 0.4));
		poses.rotateDegrees(Axis.YP, -s.yaw);
		float wheel = winged ? 0.9F + 1.5F * burn : 0.55F;
		Draw.panel(poses, out, MagusRenderTypes.glow("halo"), wheel, wheel, t * 0.5F, Draw.alpha(MichaelFx.GOLD, 0.95F));
		if (burn > 0) {
			Draw.panel(poses, out, MagusRenderTypes.glow("mandala_dawn"), wheel * 1.35F, wheel * 1.35F, -t * 0.4F, Draw.alpha(MichaelFx.PALE, 0.75F * burn));
			Draw.panel(poses, out, MagusRenderTypes.glow("corona"), wheel * 1.7F, wheel * 1.7F, t * 0.2F, Draw.alpha(MichaelFx.GOLD, 0.35F * burn));
		}
		poses.popPose();

		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.scale(-size, -size, size);
		float look = Mth.clamp(s.look, -65, 65) * Mth.DEG_TO_RAD;
		boolean low = act == Act.YIELD || act == Act.GIVE || act == Act.KNEEL;
		float pitch = low ? 0 : Mth.clamp(s.pitch, -35, 35) * Mth.DEG_TO_RAD;
		float blade = 1 + 0.35F * burn;
		Consumer<GeoModel> mould = m -> {
			MichaelPose.mould(m, p, t, look, pitch, !given || s.act < 4, phase < 3 || act == Act.UNFOLD && s.act < 44);
			m.bone("sword").xScale = m.bone("sword").yScale = blade;
			float spread = winged ? 1 + 0.35F * Mth.clamp(p[MichaelPose.OPEN], 0, 1) : 1;
			for (int i = 0; i < 3; i++) {
				for (String side : new String[]{"wing_left", "wing_right"}) {
					m.bone(side + i).xScale = m.bone(side + i).yScale = spread;
				}
			}
			if (act == Act.YIELD && s.act > 30 || given) {
				// Flat across both hands.
				m.bone("sword").zRot = -1.5F;
				m.bone("sword").xRot = 0;
			}
		};
		int tint = s.hurt ? 0xFFC8B8 : 0xFFFFFF;
		Draw.model(poses, out, "michael", RenderTypes.entityCutout(SKIN), s.lightCoords, Draw.alpha(tint, 1), mould);
		Draw.model(poses, out, "michael", RenderTypes.eyes(GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, 1), mould);
		poses.popPose();

		if (act == Act.DAY && s.act > MichaelEntity.DAY_FROM - 2 && s.act < MichaelEntity.DAY_TO + 6) {
			float grown = Math.min(Draw.easeOut(Mth.clamp((s.act - MichaelEntity.DAY_FROM + 2) / 9, 0, 1)), Mth.clamp((MichaelEntity.DAY_TO + 6 - s.act) / 8, 0, 1));
			float around = (float) (Mth.atan2(Math.cos(s.yaw * Mth.DEG_TO_RAD), -Math.sin(s.yaw * Mth.DEG_TO_RAD)));
			poses.pushPose();
			poses.translate(0, -(s.y - Math.floor(s.y - 0.2)), 0);
			poses.rotate(new Quaternionf().rotationY(-around));
			MichaelFx.day(poses, out, t, grown, camera.yRot(around));
			poses.popPose();
		}
	}
}
