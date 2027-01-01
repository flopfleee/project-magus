package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DukeFx;
import flopfleee.projectmagus.client.fx.DukePose;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.ArchDukeEntity;
import flopfleee.projectmagus.entity.ArchDukeEntity.Act;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

class ArchDukeRenderer extends EntityRenderer<ArchDukeEntity, ArchDukeRenderer.State> {
	static class State extends EntityRenderState {
		ArchDukeEntity duke;
		float partial;
		float age;
		float yaw;
		float look;
		float pitch;
		float act;
		boolean hurt;
		Vec3 linked;
	}

	static final Identifier SKIN = ProjectMagus.id("textures/entity/arch_duke.png");
	static final Identifier GLOW = ProjectMagus.id("textures/entity/arch_duke_glow.png");
	private static final int FIRE = 0xFF6A20;

	/** What he was doing a moment ago, so that one thing runs into the next. */
	private static final class Body {
		float[] now;
		float[] before;
		int tick = -1;
	}

	private static final Map<ArchDukeEntity, Body> BODIES = new WeakHashMap<>();

	ArchDukeRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(ArchDukeEntity entity) {
		return false;
	}

	@Override
	public void extractRenderState(ArchDukeEntity duke, State state, float partial) {
		super.extractRenderState(duke, state, partial);
		state.duke = duke;
		state.partial = partial;
		state.age = duke.tickCount + partial;
		state.yaw = Mth.rotLerp(partial, duke.yBodyRotO, duke.yBodyRot);
		state.look = Mth.wrapDegrees(Mth.rotLerp(partial, duke.yHeadRotO, duke.yHeadRot) - state.yaw);
		state.pitch = duke.getViewXRot(partial);
		state.act = duke.tickCount - duke.actSince + partial;
		state.hurt = duke.hurtTime > 6;
		Entity linked = duke.link() < 0 ? null : duke.level().getEntity(duke.link());
		state.linked = linked == null ? null : linked.getPosition(partial).add(0, linked.getBbHeight() * 0.5, 0);
	}

	private static float[] pose(ArchDukeEntity duke, float partial) {
		Body body = BODIES.computeIfAbsent(duke, d -> new Body());
		double walk = duke.position().subtract(duke.xo, duke.yo, duke.zo).horizontalDistance();
		if (body.tick != duke.tickCount) {
			float[] to = DukePose.of(duke.act(), duke.tickCount, duke.tickCount - duke.actSince, duke.phase() == 1, (float) walk);
			if (body.now == null || duke.tickCount - body.tick > 5) {
				body.now = to.clone();
			}
			body.before = body.now.clone();
			for (int i = 0; i < to.length; i++) {
				body.now[i] += (to[i] - body.now[i]) * 0.62F;
			}
			body.tick = duke.tickCount;
		}
		float[] out = new float[DukePose.CHANNELS];
		for (int i = 0; i < out.length; i++) {
			out[i] = Mth.lerp(partial, body.before[i], body.now[i]);
		}
		return out;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.duke == null) {
			return;
		}
		Vec3 at = new Vec3(s.x, s.y, s.z);
		Vec3 camera = view.pos.subtract(at);
		Quaternionf facing = new Quaternionf(view.orientation);
		Draw.begin(at.add(0, 2, 0), view.pos);
		Act act = s.duke.act();
		float t = s.age;
		int phase = s.duke.phase();
		float[] p = pose(s.duke, s.partial);
		float gone = act == Act.RIPPED ? Mth.clamp((s.act - ArchDukeEntity.RIP_AT) / 30, 0, 1) : 0;
		boolean armed = !(act == Act.HURL && s.act > ArchDukeEntity.HURL_AT && s.act < 50) && act != Act.HELD && act != Act.RIPPED;
		float whirl = act == Act.WHIRL && s.act > 14 && s.act < 54 ? (s.act - 14) / 20 * 360 : 0;

		// Heat comes off him, and once the floor has gone he makes his own.
		if (phase > 1) {
			float pool = (phase == 3 ? 3.4F : 2.1F) * (1 - gone);
			poses.pushPose();
			poses.translate(0, 0.06, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("shade"), pool * 1.2F, t * 0.6F, Draw.alpha(0x1A0402, 0.7F));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_infernal"), pool, -t, Draw.alpha(FIRE, 0.5F + (phase == 3 ? 0.3F : 0)));
			poses.popPose();
		}
		float flare = act == Act.KNEEL ? 1.7F : act == Act.HELD || act == Act.RIPPED ? 2.2F : phase == 1 ? 0.7F : 1.1F;
		flare *= 0.85F + 0.15F * Mth.sin(t * 0.35F);

		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - s.yaw - whirl);
		if (gone > 0) {
			poses.translate(0, 1.4 * gone * gone, 0);
		}
		poses.pushPose();
		float size = DukeFx.SIZE * (1 - 0.25F * gone);
		poses.scale(-size, -size, size);
		float look = Mth.clamp(s.look, -65, 65) * Mth.DEG_TO_RAD;
		float pitch = act == Act.HELD || act == Act.RIPPED || act == Act.KNEEL ? 0 : Mth.clamp(s.pitch, -35, 35) * Mth.DEG_TO_RAD;
		Consumer<GeoModel> mould = m -> DukePose.mould(m, p, t, act == Act.HELD || act == Act.RIPPED ? 0 : look, pitch, armed);
		int tint = s.hurt ? 0xFFB0A0 : 0xFFFFFF;
		float solid = 1 - gone;
		Draw.model(poses, out, "arch_duke", solid >= 1 ? RenderTypes.entityCutout(SKIN) : RenderTypes.entityTranslucent(SKIN), Draw.FULL_BRIGHT, Draw.alpha(tint, solid), mould);
		Draw.model(poses, out, "arch_duke", RenderTypes.eyes(GLOW), Draw.FULL_BRIGHT, Draw.alpha(Draw.mix(0xFF8A50, 0xFFFFFF, 0.5F + 0.5F * Mth.sin(t * 0.13F)), 1 - gone), mould);
		poses.popPose();
		poses.popPose();

		// The fire in his ribs.
		Vec3 ahead = Vec3.directionFromRotation(0, s.yaw);
		double drop = p[DukePose.DROP] / 16 * DukeFx.SIZE;
		Vec3 heart = new Vec3(0, 4.35 - drop, 0).add(ahead.scale(0.6 + 0.8 * p[DukePose.LEAN]));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, heart, flare * (1 + 1.5F * gone), 0, Draw.alpha(FIRE, 0.55F * (1 - gone * 0.4F)));
		if (act == Act.KNEEL || act == Act.HELD) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, heart, 1.5F + 0.3F * Mth.sin(t * 0.5F), t * 2, Draw.alpha(0xFFF0C0, 0.85F));
		}

		Vec3 wrist = ahead.cross(new Vec3(0, 1, 0)).scale(-1.6).add(ahead.scale(1.1)).add(0, 3.8 - drop, 0);
		if (s.linked != null) {
			DukeFx.chain(poses, out, wrist, s.linked.subtract(at), 0.25, t, 1, act == Act.FEED ? 1.1F : 0.8F, FIRE, camera);
		}
		if (whirl > 0) {
			Vec3 end = Vec3.directionFromRotation(0, s.yaw + whirl).scale(ArchDukeEntity.WHIRL_REACH).add(0, 0.5, 0);
			DukeFx.chain(poses, out, new Vec3(0, 1.8, 0), end, -0.2, t, 1, 0.9F, FIRE, camera);
			poses.pushPose();
			poses.translate(0, 0.45, 0);
			poses.rotateDegrees(Axis.YP, -s.yaw - whirl + 90);
			Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), (float) ArchDukeEntity.WHIRL_REACH, 0, Draw.alpha(FIRE, 0.7F));
			poses.popPose();
		}
		souls(s, poses, out, act, phase, t, gone);

		if (gone > 0) {
			RandomSource random = RandomSource.create(91);
			for (int i = 0; i < 30 * gone; i++) {
				Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6 + 0.5, random.nextGaussian()).normalize();
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), java.util.List.of(heart, heart.add(way.scale(3 + 14 * gone))), camera, 0.1F + 0.4F * gone, 1.5F * gone, Draw.alpha(0xFFE0A0, 0.9F * (1 - gone)), Draw.alpha(FIRE, 0));
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, heart, 2 + 9 * gone, 0, Draw.alpha(0xFFD090, 0.9F * (1 - gone)));
		}
	}

	/** The ones that were let out of the totems. They keep their distance, until they don't. */
	private static void souls(State s, PoseStack poses, SubmitNodeCollector out, Act act, int phase, float t, float gone) {
		int count = s.duke.freed() * 3;
		if (phase == 1 && act != Act.RISE || count == 0) {
			return;
		}
		boolean holding = act == Act.HELD || act == Act.RIPPED;
		float close = holding ? Draw.easeOut((act == Act.RIPPED ? 30 : s.act) / 22) : 0;
		for (int i = 0; i < count; i++) {
			float a = i * Mth.TWO_PI / count + t * (holding ? 0.004F : 0.018F);
			float far = Mth.lerp(close, 9 + 1.5F * Mth.sin(t * 0.03F + i), 1.9F + 0.3F * (i % 3));
			float high = Mth.lerp(close, 6.5F + 1.2F * Mth.sin(t * 0.06F + i * 2), 0.3F + 1.2F * (i % 4));
			Vec3 at = new Vec3(Mth.cos(a) * far, high + 7 * gone * gone, Mth.sin(a) * far);
			DukeFx.soul(poses, out, at, holding ? a * Mth.RAD_TO_DEG + 90 : a * Mth.RAD_TO_DEG + 180, t + i * 7, holding ? 1 : 0.15F, 0.72F * (1 - gone), 0xA8FFF0, 1.15F);
		}
	}

}
