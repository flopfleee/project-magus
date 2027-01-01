package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.GloamFx;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.client.fx.VaylePose;
import flopfleee.projectmagus.entity.KindVayleEntity;
import flopfleee.projectmagus.entity.KindVayleEntity.Act;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Her, and however many of her there are. They all do what she does. Only one of them has a shadow. */
class VayleRenderer<T extends Monster> extends EntityRenderer<T, VayleRenderer.State> {
	static class State extends EntityRenderState {
		Monster body;
		KindVayleEntity her;
		float partial, age, yaw, look, pitch, act;
		boolean hurt;
	}

	private static final Identifier SKIN = ProjectMagus.id("textures/entity/kind_vayle.png"), GLOW = ProjectMagus.id("textures/entity/kind_vayle_glow.png");

	private static final class Body {
		float[] now, before;
		float speed;
		int tick = -1;
	}

	private static final Map<Monster, Body> BODIES = new WeakHashMap<>();

	VayleRenderer(EntityRendererProvider.Context context, boolean real) {
		super(context);
		shadowRadius = real ? 0.7F : 0;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T mob, State s, float partial) {
		super.extractRenderState(mob, s, partial);
		s.body = mob;
		s.her = mob instanceof KindVayleEntity her ? her : null;
		if (s.her == null && Minecraft.getInstance().level != null) {
			for (KindVayleEntity her : Minecraft.getInstance().level.getEntitiesOfClass(KindVayleEntity.class, mob.getBoundingBox().inflate(70))) {
				s.her = her;
			}
		}
		s.partial = partial;
		s.age = (s.her == null ? mob : s.her).tickCount + partial;
		s.yaw = Mth.rotLerp(partial, mob.yBodyRotO, mob.yBodyRot);
		s.look = Mth.wrapDegrees(Mth.rotLerp(partial, mob.yHeadRotO, mob.yHeadRot) - s.yaw);
		s.pitch = mob.getViewXRot(partial);
		s.act = s.her == null ? 0 : s.her.tickCount - s.her.actSince + partial;
		s.hurt = mob.hurtTime > 6;
	}

	/** For as long as she isn't anywhere in particular. */
	static boolean elsewhere(Act act, float t) {
		return act == Act.GUESS_WHO && t > 14 && t < 46 || act == Act.HUNT && t > 30 && t < 70 || act == Act.LEAP && t > 20 && t < 46;
	}

	private static float[] pose(State s, Body body) {
		KindVayleEntity her = s.her;
		int tick = her.tickCount;
		if (body.tick != tick) {
			float walk = (float) s.body.position().subtract(s.body.xo, s.body.yo, s.body.zo).horizontalDistance();
			body.speed += ((walk > 3 ? 0 : walk) - body.speed) * 0.3F;
			float[] to = VaylePose.of(her.act(), tick, tick - her.actSince, body.speed, her.phase());
			if (body.now == null || Math.abs(tick - body.tick) > 5) {
				body.now = to.clone();
			}
			body.before = body.now.clone();
			for (int i = 0; i < to.length; i++) {
				body.now[i] += (to[i] - body.now[i]) * (her.phase() == 3 ? 0.55F : 0.34F);
			}
			body.now[VaylePose.SPIN] = to[VaylePose.SPIN];
			body.tick = tick;
			GloamFx.breathe(her, s.body);
		}
		float[] out = new float[VaylePose.CHANNELS];
		for (int i = 0; i < out.length; i++) {
			out[i] = Mth.lerp(s.partial, body.before[i], body.now[i]);
		}
		return out;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.her == null || elsewhere(s.her.act(), s.act)) {
			return;
		}
		Draw.begin(new Vec3(s.x, s.y + 2, s.z), view.pos);
		Act act = s.her.act();
		Body body = BODIES.computeIfAbsent(s.body, m -> new Body());
		float[] p = pose(s, body);
		boolean real = s.body == s.her && (s.her.lit() || act == Act.WOKEN || act == Act.GONE);
		boolean peaceful = act == Act.SIT || act == Act.RISE;
		float fade = act == Act.GONE ? 1 - Mth.clamp((s.act - 146) / 40, 0, 1) : real || peaceful ? 1 : 0.66F + 0.08F * Mth.sin(s.age * 0.12F);
		int phase = s.her.phase();
		float look = Mth.clamp(s.look, -50, 50) * Mth.DEG_TO_RAD;
		Consumer<GeoModel> mould = m -> VaylePose.mould(m, p, s.age, body.speed, look, 0, phase);
		float bob = act == Act.SIT || phase == 3 || p[VaylePose.DROP] > 5 ? 0 : 0.05F * Mth.sin(s.age * 0.07F);
		poses.pushPose();
		poses.translate(0, bob, 0);
		poses.rotateDegrees(Axis.YP, 180 - s.yaw + p[VaylePose.SPIN]);
		poses.scale(-1, -1, 1);
		int light = s.lightCoords & 0xFFFF0000 | Math.max(s.lightCoords & 0xFFFF, 11 << 4);
		int tint = s.hurt ? 0xFFB0B8 : phase == 3 ? real ? 0xDCD4FF : 0x9C94E4 : real ? 0xFFFFFF : peaceful ? 0xF4ECFF : 0xC8C4FF;
		if (fade > 0.01F) {
			Draw.model(poses, out, "kind_vayle", fade > 0.98F ? RenderTypes.entityCutout(SKIN) : RenderTypes.entityTranslucent(SKIN), light, Draw.alpha(tint, fade), mould);
			Draw.model(poses, out, "kind_vayle", RenderTypes.eyes(GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, fade * (0.8F + 0.2F * Mth.sin(s.age * 0.1F))), mould);
		}
		poses.popPose();
		Quaternionf facing = new Quaternionf(view.orientation);
		if (fade > 0.01F) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 1.9, 0), 2.6F, 0, Draw.alpha(real ? 0xFFE0A0 : phase == 3 ? 0x7A6AE0 : 0xFF9CD0, 0.3F * fade));
		}
		super.submit(s, poses, out, view);
	}
}
