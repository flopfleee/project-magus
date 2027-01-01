package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DukePose;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.client.fx.FirstFx;
import flopfleee.projectmagus.client.fx.FirstPose;
import flopfleee.projectmagus.entity.FirstTryEntity;
import flopfleee.projectmagus.entity.FirstTryEntity.Act;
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

class FirstTryRenderer extends EntityRenderer<FirstTryEntity, FirstTryRenderer.State> {
	static class State extends EntityRenderState {
		FirstTryEntity first;
		float partial;
		float age;
		float yaw;
		float look;
		float pitch;
		float act;
		boolean hurt;
	}

	private static final Identifier SKIN = ProjectMagus.id("textures/entity/first_try.png");
	private static final Identifier GLOW = ProjectMagus.id("textures/entity/first_try_glow.png");

	/** What all of him looks like once he is hot enough. */
	private static final Identifier HEAT = ProjectMagus.id("textures/entity/first_try_heat.png");

	private static final class Body {
		float[] now;
		float[] before;
		int tick = -1;
	}

	private static final Map<FirstTryEntity, Body> BODIES = new WeakHashMap<>();

	FirstTryRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(FirstTryEntity entity) {
		return false;
	}

	@Override
	public void extractRenderState(FirstTryEntity first, State state, float partial) {
		super.extractRenderState(first, state, partial);
		state.first = first;
		state.partial = partial;
		state.age = first.tickCount + partial;
		state.yaw = Mth.rotLerp(partial, first.yBodyRotO, first.yBodyRot);
		state.look = Mth.wrapDegrees(Mth.rotLerp(partial, first.yHeadRotO, first.yHeadRot) - state.yaw);
		state.pitch = first.getViewXRot(partial);
		state.act = first.tickCount - first.actSince + partial;
		state.hurt = first.hurtTime > 6;
	}

	private static float[] pose(FirstTryEntity first, float partial) {
		Body body = BODIES.computeIfAbsent(first, m -> new Body());
		if (body.tick != first.tickCount) {
			double walk = first.position().subtract(first.xo, first.yo, first.zo).horizontalDistance();
			float[] to = FirstPose.of(first.act(), first.tickCount, first.tickCount - first.actSince, (float) walk);
			if (body.now == null || first.tickCount - body.tick > 5) {
				body.now = to.clone();
			}
			body.before = body.now.clone();
			for (int i = 0; i < to.length; i++) {
				body.now[i] += (to[i] - body.now[i]) * 0.6F;
			}
			body.tick = first.tickCount;
			FirstFx.breathe(first);
		}
		float[] out = new float[DukePose.CHANNELS];
		for (int i = 0; i < out.length; i++) {
			out[i] = Mth.lerp(partial, body.before[i], body.now[i]);
		}
		return out;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.first == null) {
			return;
		}
		Draw.begin(new Vec3(s.x, s.y + 3, s.z), view.pos);
		Act act = s.first.act();
		float t = s.age;
		float[] p = pose(s.first, s.partial);
		boolean open = s.first.phase() > 1;
		int gone = s.first.gone();
		float heat = s.first.heat() / 100;
		// The fire in him, as opposed to how hot the rest of him is.
		float lit = switch (act) {
			case SLEEP -> 0;
			case WAKE -> Mth.clamp((s.act - 30) / 34, 0, 1);
			case DONE -> Mth.clamp(1 - (s.act - 118) / 50, 0, 1);
			default -> act == Act.CRACKED && s.act < 50 ? 0.35F + 0.25F * Mth.sin(t * 1.3F) : 1;
		};
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.scale(-FirstFx.SIZE, -FirstFx.SIZE, FirstFx.SIZE);
		boolean low = act == Act.SLEEP || act == Act.WAKE || act == Act.DONE || act == Act.CRACKED || act == Act.REMAKE;
		float look = low ? 0 : Mth.clamp(s.look, -50, 50) * Mth.DEG_TO_RAD;
		float pitch = low ? 0 : 0.22F;
		Consumer<GeoModel> mould = m -> FirstPose.mould(m, p, t, look, pitch, gone, open);
		// There is always something alight in that crater, whatever the light level says.
		int light = s.lightCoords & 0xFFFF0000 | Math.max(s.lightCoords & 0xFFFF, 11 << 4);
		int tint = s.hurt ? 0xFFD0B8 : Draw.mix(0xA8B0C4, 0xFFE2CC, Mth.clamp(heat * 1.4F, 0, 1));
		Draw.model(poses, out, "first_try", RenderTypes.entityCutout(SKIN), light, Draw.alpha(tint, 1), mould);
		float beat = 0.82F + 0.18F * Mth.sin(t * (act == Act.NONE ? 0.16F : 0.3F));
		if (lit > 0.01F) {
			Draw.model(poses, out, "first_try", RenderTypes.eyes(GLOW), Draw.FULL_BRIGHT, Draw.alpha(Draw.mix(0, 0xFFFFFF, lit * beat), 1), mould);
		}
		float red = Mth.clamp((heat - 0.3F) / 0.7F, 0, 1);
		if (red > 0.01F) {
			int colour = Draw.mix(0xB03C18, 0xFFF4E0, red);
			Draw.model(poses, out, "first_try", RenderTypes.eyes(HEAT), Draw.FULL_BRIGHT, Draw.alpha(colour, 0.92F * red), mould);
		}
		poses.popPose();
	}
}
