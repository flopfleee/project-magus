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
import net.minecraft.client.Minecraft;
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

	private static final String[] CHAIN = {"hips", "body", "chest", "arm_right", "fore_right", "sword"};

	/** Where the sword has just been. */
	private record Cut(Vec3 hilt, Vec3 tip, float when) {
	}

	private static Vec3 point(PoseStack poses, float down) {
		var at = poses.last().pose().transformPosition(0, down, 0, new org.joml.Vector3f());
		return new Vec3(at.x, at.y, at.z);
	}

	private static Vec3 round(Vec3 a, Vec3 b, Vec3 middle, float t) {
		Vec3 from = a.subtract(middle), to = b.subtract(middle), on = from.lerp(to, t);
		return on.lengthSqr() < 0.01 ? middle.add(on) : middle.add(on.normalize().scale(Mth.lerp(t, from.length(), to.length())));
	}

	private static void blade(State s, PoseStack poses, SubmitNodeCollector out, Vec3 at, Vec3 camera, Vec3 hilt, Vec3 tip, float t, float burn) {
		float flicker = 1 + 0.06F * Mth.sin(t * 0.9F) + 0.04F * Mth.sin(t * 2.3F);
		Vec3 blade = tip.subtract(hilt).normalize();
		Vec3 over = tip.add(blade.scale(0.5)), middle = hilt.lerp(over, 0.5);
		Vec3 sideways = blade.cross(camera.subtract(middle));
		Vec3 across = sideways.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : sideways.normalize();
		// The shape of a sword and not of a plank: straight most of the way up, and then to a point. Bright down the middle, and nothing at all at the edge.
		float[] up = {-0.02F, 0.03F, 0.5F, 0.78F, 0.9F, 1}, wide = {0.35F, 1, 0.94F, 0.86F, 0.5F, 0};
		float[][] skins = {{0.52F + 0.14F * burn, 0.5F, 0}, {0.3F, 0.85F, 0}, {0.17F, 1, 0.75F}};
		for (int k = 0; k < skins.length; k++) {
			float size = skins[k][0] * flicker, bright = skins[k][1], rim = skins[k][2], reach = 1 - 0.05F * k;
			int colour = k == 0 ? MichaelFx.GOLD : k == 1 ? 0xFFF0B8 : 0xFFFFFF;
			Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
				for (int i = 0; i + 1 < up.length; i++) {
					Vec3 a = hilt.lerp(over, up[i] * reach), b = hilt.lerp(over, up[i + 1] * reach);
					for (int edge = -1; edge <= 1; edge += 2) {
						Vec3 c = b.add(across.scale(edge * wide[i + 1] * size)), d = a.add(across.scale(edge * wide[i] * size));
						Draw.vertex(pose, vc, (float) a.x, (float) a.y, (float) a.z, 0, 0, Draw.alpha(colour, bright * (i == 0 ? 0.4F : 1)));
						Draw.vertex(pose, vc, (float) b.x, (float) b.y, (float) b.z, 0, 1, Draw.alpha(colour, bright));
						Draw.vertex(pose, vc, (float) c.x, (float) c.y, (float) c.z, 1, 1, Draw.alpha(colour, rim * bright));
						Draw.vertex(pose, vc, (float) d.x, (float) d.y, (float) d.z, 1, 0, Draw.alpha(colour, rim * bright * (i == 0 ? 0.4F : 1)));
					}
				}
			});
		}
		Quaternionf facing = Minecraft.getInstance().gameRenderer.mainCamera().rotation();
		for (int i = 0; i < 4; i++) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, hilt.lerp(tip, 0.1 + 0.25 * i), (0.7F - 0.08F * i + 0.35F * burn) * flicker, 0, Draw.alpha(MichaelFx.GOLD, 0.22F));
		}
		Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, over, 0.4F + 0.15F * Mth.sin(t * 0.4F), t * 2, Draw.alpha(MichaelFx.PALE, 0.9F));
		// And wherever it has been stays lit for a moment.
		java.util.ArrayDeque<Cut> cuts = BODIES.computeIfAbsent(s.michael, k -> new Body()).cuts;
		if (cuts.isEmpty() || t - cuts.peekFirst().when > 0.2F) {
			cuts.addFirst(new Cut(at.add(hilt.lerp(tip, 0.25)), at.add(tip), t));
		}
		cuts.removeIf(cut -> t - cut.when > 6 || cut.when > t + 1);
		java.util.List<Cut> path = java.util.List.copyOf(cuts);
		if (path.size() > 1) {
			Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
				for (int i = 0; i + 1 < path.size(); i++) {
					Cut a = path.get(i), b = path.get(i + 1);
					// Only when it is really being swung.
					float quick = Mth.clamp((float) (a.tip.distanceTo(b.tip) / Math.max(0.05, a.when - b.when)) * 2 - 0.5F, 0, 1);
					if (quick <= 0) {
						continue;
					}
					// Round him, and not straight across from one place to the next.
					for (int k = 0; k < 6; k++) {
						float c0 = k / 6F, c1 = (k + 1) / 6F;
						for (int side = 0; side < 4; side++) {
							float along = side == 0 || side == 3 ? c0 : c1;
							boolean out_ = side > 1;
							Vec3 p = round(out_ ? a.tip : a.hilt, out_ ? b.tip : b.hilt, at.add(0, 2.3, 0), along).subtract(at);
							float fade = 1 - Mth.clamp((t - Mth.lerp(along, a.when, b.when)) / 6, 0, 1);
							Draw.vertex(pose, vc, (float) p.x, (float) p.y, (float) p.z, out_ ? 1 : 0, 0, Draw.alpha(out_ ? 0xFFF6D0 : MichaelFx.GOLD, (out_ ? 0.75F : 0.05F) * fade * fade * quick));
						}
					}
				}
			});
		}
	}

	private static final class Body {
		final java.util.ArrayDeque<Cut> cuts = new java.util.ArrayDeque<>();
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
		// Not a sword that is lit up: a light, that somebody has made a sword out of.
		if (!given || s.act < 4) {
			PoseStack arm = new PoseStack();
			arm.rotateDegrees(Axis.YP, 180 - s.yaw);
			arm.scale(-size, -size, size);
			Draw.along(arm, "michael", mould, CHAIN);
			Vec3 hilt = point(arm, 4 / 16F), tip = point(arm, 34 / 16F);
			poses.popPose();
			blade(s, poses, out, at, camera, hilt, tip, t, burn);
			poses.pushPose();
		}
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
