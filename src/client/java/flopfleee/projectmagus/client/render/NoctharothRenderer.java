package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.FxWorld;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.NoctharothEntity;
import flopfleee.projectmagus.entity.NoctharothEntity.Act;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellKind;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

/** The god of darkness. Every limb moves by itself; what it is doing only decides where the big ones are heading. */
class NoctharothRenderer extends EntityRenderer<NoctharothEntity, NoctharothRenderer.State> {
	static class State extends EntityRenderState {
		NoctharothEntity god;
		float partial;
		float age;
		float yaw;
		float pitch;
		float act;
		float death;
		float awake;
		boolean hurt;
	}

	private static final Identifier SKIN = ProjectMagus.id("textures/entity/noctharoth.png");
	private static final Identifier GLOW = ProjectMagus.id("textures/entity/noctharoth_glow.png");
	private static final float SIZE = 3;

	private static final Set<Spell> RAISED = EnumSet.of(Spell.SOUL_SWARM, Spell.SKYBREAKER, Spell.ZENITH_AEGIS, Spell.SPECTRAL_BLADES, Spell.DAMOCLES, Spell.STARFALL, Spell.HEAVENFALL, Spell.WORLDSPLITTER, Spell.DEATH_KNELL,
			Spell.UPSIDE_DOWN, Spell.INNER_SANCTUM, Spell.STANDSTILL, Spell.WILD_HUNT, Spell.STASIS, Spell.DAWNFLARE, Spell.ECHO_OF_PAIN, Spell.PUPPET_STRINGS);
	private static final Set<Spell> SLAMMED = EnumSet.of(Spell.OSSUARY_WALL, Spell.FROST_FANGS, Spell.TITANS_RISE, Spell.GRAVE_HANDS, Spell.TIDEBREAKER, Spell.THORN_CIRCLE, Spell.METEOR_DIVE, Spell.COLOSSUS, Spell.SHADOW_HOUNDS, Spell.EMBER_LASH, Spell.PHOENIX_RISE);

	// What is being eased from one pose to the next.
	private static final int R_X = 0, R_Z = 1, R_F = 2, L_X = 3, L_Z = 4, L_F = 5, JAW = 6, LEAN = 7, HEAD = 8, WING = 9, PRAY = 10, SINK = 11, CHANNELS = 12;

	private static final class Body {
		final float[] now = {-0.3F, 0.35F, -0.6F, -0.3F, -0.35F, -0.6F, 0, 0.1F, 0, 0, 0, 0};
		float[] before = now.clone();
		int tick = -1;
	}

	private static final Map<NoctharothEntity, Body> BODIES = new WeakHashMap<>();

	NoctharothRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(NoctharothEntity entity) {
		return false;
	}

	@Override
	public void extractRenderState(NoctharothEntity god, State state, float partial) {
		super.extractRenderState(god, state, partial);
		state.god = god;
		state.partial = partial;
		state.age = god.tickCount + partial;
		state.yaw = Mth.rotLerp(partial, god.yBodyRotO, god.yBodyRot);
		state.pitch = god.getViewXRot(partial);
		state.act = god.tickCount - god.actSince + partial;
		state.death = god.deathTime > 0 ? god.deathTime + partial : 0;
		state.awake = Mth.lerp(partial, god.awakeBefore, god.awake);
		state.hurt = god.hurtTime > 6;
	}

	/** Where everything big wants to be this tick. */
	private static float[] wanted(NoctharothEntity god) {
		float t = god.tickCount;
		float breath = Mth.sin(t * 0.06F);
		float[] w = {-0.35F + 0.1F * breath, 0.4F, -0.7F, -0.35F - 0.1F * breath, -0.4F, -0.7F, 0.12F + 0.06F * breath, 0.08F, 0, 0, 0, 0};
		Act act = god.act();
		int into = god.tickCount - god.actSince;
		if (god.deathTime > 0) {
			return new float[] {-2.6F, 0.9F, -0.4F, -2.6F, -0.9F, -0.4F, 1.35F, -0.35F, -0.7F, 1, 1, 0};
		}
		switch (act) {
			case ARRIVE -> {
				if (into > 55) {
					return roar();
				}
				w[R_X] = w[L_X] = -0.6F;
				w[LEAN] = 0.5F;
				w[HEAD] = 0.5F;
			}
			case ECLIPSE -> {
				int wave = (into - 20) % NoctharothEntity.WAVE;
				if (into < 24 || wave > NoctharothEntity.WAVE - 14) {
					return roar();
				}
				return new float[] {-2.75F, 0.35F, -0.2F, -2.75F, -0.35F, -0.2F, 0.5F, -0.1F, -0.45F, 1, 1, 0};
			}
			case GRASP -> {
				float beat = Mth.sin(t * 0.5F);
				return new float[] {-0.95F + 0.2F * beat, 0.35F, 0.1F, -0.95F - 0.2F * beat, -0.35F, 0.1F, 0.25F, 0.5F, 0.15F, 0.4F, 0, 0};
			}
			case GAZE -> {
				return new float[] {0.25F, 0.85F, -0.5F, 0.25F, -0.85F, -0.5F, 0.1F, 0.32F, 0.25F, 0.8F, 0, 0};
			}
			case SWALLOW -> {
				boolean shut = into >= NoctharothEntity.SNAP_AT;
				return new float[] {shut ? -1.5F : -0.7F, shut ? -0.25F : 1.15F, -0.6F, shut ? -1.5F : -0.7F, shut ? 0.25F : -1.15F, -0.6F, shut ? -0.05F : Math.min(1.5F, into * 0.06F), shut ? 0.5F : -0.12F, -0.3F, 1, 1, 0};
			}
			case REND -> {
				boolean struck = into >= 12 + 23;
				return struck ? new float[] {-0.55F, -0.75F, 0, 0.35F, -0.7F, -0.5F, 0.7F, 0.6F, 0.1F, -0.2F, 0, 0} : new float[] {-2.5F, 1.15F, -0.9F, 0.1F, -0.6F, -0.6F, 0.4F, -0.15F, -0.2F, 0.8F, 0, 0};
			}
			case SHADE_STEP -> {
				boolean under = into > 4 && into < NoctharothEntity.STEP_LOCK + NoctharothEntity.STEP_RISE - 3;
				float[] rise = roar();
				rise[SINK] = 0;
				return under ? new float[] {-2.9F, 0.15F, -0.1F, -2.9F, -0.15F, -0.1F, 0, 0.1F, 0.4F, -1, 0, 19} : rise;
			}
			case SHADOWSTITCH -> {
				return into < 16 ? new float[] {-2.5F, 0.3F, -1.1F, -2.5F, -0.3F, -1.1F, 0.2F, -0.15F, -0.1F, 0.5F, 1, 0} : new float[] {-0.8F, 0.15F, 0, -0.8F, -0.15F, 0, 0.4F, 0.5F, 0.3F, 0, 0, 0};
			}
			case CLOSING_NIGHT -> {
				float close = Mth.clamp((into - 14) / 30F, 0, 1);
				return new float[] {-1.45F, 1.4F - 1.75F * close, -0.15F - 0.5F * close, -1.45F, -1.4F + 1.75F * close, -0.15F - 0.5F * close, 0.35F, 0.05F, -0.1F, 1 - 1.4F * close, 1 - close, 0};
			}
			case CONSTELLATION -> {
				boolean draw = into > 14;
				return new float[] {-2.7F, 0.5F, 0, draw ? -1.5F + 0.4F * Mth.sin(into * 0.35F) : -0.4F, draw ? -0.5F + 0.5F * Mth.cos(into * 0.35F) : -0.4F, draw ? 0 : -1, 0.2F, -0.1F, -0.5F, 0.7F, 1, 0};
			}
			case OWN_SHADOW -> {
				float lift = Mth.clamp((into - 8) / 14F, 0, 1);
				return new float[] {-0.5F - 1.1F * lift, 0.5F, -0.2F, -0.5F - 1.1F * lift, -0.5F, -0.2F, 0.3F, 0.35F - 0.4F * lift, 0.3F, 0.3F, 0.5F, 0};
			}
			case VEIL -> {
				return into < NoctharothEntity.VEIL_TICKS ? new float[] {-1.3F, -0.6F, -1.0F, -1.3F, 0.6F, -1.0F, 0, 0.3F, 0.4F, -1, 0, 0.5F} : roar();
			}
			case EYE -> {
				return into < NoctharothEntity.EYE_OPENS ? new float[] {-0.9F, 1.35F, -0.9F, -0.9F, -1.35F, -0.9F, 0, 0.25F, 0.35F, 1, 0, 0} : new float[] {-0.6F, 1.5F, -0.2F, -0.6F, -1.5F, -0.2F, 0.9F, -0.25F, -0.3F, 1, 1, 0};
			}
			case SUNFALL -> {
				boolean thrown = into >= flopfleee.projectmagus.entity.DarkArts.SUN_LOCK + 24;
				return thrown ? new float[] {-0.7F, 0.35F, 0, -0.7F, -0.35F, 0, 1, 0.6F, 0.2F, 0.4F, 0.5F, 0} : new float[] {-2.85F, 0.3F, -0.1F, -2.85F, -0.3F, -0.1F, 0.7F, -0.25F, -0.6F, 1, 1, 0};
			}
			case KNEEL -> {
				return new float[] {-0.15F, 0.5F, -0.15F, -0.25F, -0.6F, -0.2F, 1.3F, 0.62F, 0.75F, -0.6F, 0.5F, 2.2F};
			}
			default -> {
			}
		}
		Spell spell = god.casting();
		if (spell == null) {
			return w;
		}
		int cast = god.tickCount - god.castSince;
		boolean loosed = cast >= spell.windup;
		w[JAW] = loosed ? 1.0F : 0.55F;
		if (RAISED.contains(spell)) {
			w[R_X] = w[L_X] = loosed ? -2.2F : -2.75F;
			w[R_Z] = 0.45F;
			w[L_Z] = -0.45F;
			w[R_F] = w[L_F] = -0.25F;
			w[HEAD] = -0.35F;
			w[LEAN] = -0.1F;
			w[WING] = 0.7F;
		} else if (SLAMMED.contains(spell)) {
			w[R_X] = w[L_X] = loosed ? -0.75F : -2.85F;
			w[R_F] = w[L_F] = loosed ? 0 : -0.7F;
			w[LEAN] = loosed ? 0.62F : -0.2F;
			w[WING] = loosed ? -0.2F : 0.6F;
		} else if (spell.kind != SpellKind.ASSAULT) {
			w[R_X] = w[L_X] = -1.35F;
			w[R_Z] = -0.5F;
			w[L_Z] = 0.5F;
			w[R_F] = w[L_F] = -0.9F;
			w[WING] = -0.8F;
			w[PRAY] = 1;
		} else {
			// One hand draws back and the other is thrown out.
			boolean right = spell.ordinal() % 2 == 0;
			w[right ? R_X : L_X] = loosed ? -1.65F : 0.5F;
			w[right ? R_F : L_F] = loosed ? -0.05F : -1.7F;
			w[right ? L_X : R_X] = loosed ? 0.2F : -1.1F;
			w[LEAN] = loosed ? 0.35F : -0.05F;
			w[PRAY] = loosed ? 1 : 0;
		}
		return w;
	}

	private static float[] roar() {
		return new float[] {-1.0F, 1.25F, -0.5F, -1.0F, -1.25F, -0.5F, 1.25F, -0.3F, -0.65F, 1, 1, 0};
	}

	private static float[] pose(NoctharothEntity god, float partial) {
		Body body = BODIES.computeIfAbsent(god, g -> new Body());
		int behind = body.tick < 0 ? 1 : Math.min(4, god.tickCount - body.tick);
		for (int k = 0; k < behind; k++) {
			body.before = body.now.clone();
			float[] to = wanted(god);
			for (int i = 0; i < CHANNELS; i++) {
				float ease = i == SINK && Math.abs(to[i] - body.now[i]) > 4 ? 0.3F : i == WING || i == SINK || i == LEAN ? 0.16F : Math.abs(to[i] - body.now[i]) > 1.4F ? 0.42F : 0.24F;
				body.now[i] += (to[i] - body.now[i]) * ease;
			}
		}
		body.tick = god.tickCount;
		float[] out = new float[CHANNELS];
		for (int i = 0; i < CHANNELS; i++) {
			out[i] = Mth.lerp(partial, body.before[i], body.now[i]);
		}
		return out;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.god == null) {
			return;
		}
		Vec3 at = new Vec3(s.x, s.y, s.z);
		Vec3 camera = view.pos.subtract(at);
		Quaternionf facing = new Quaternionf(view.orientation);
		Draw.begin(at.add(0, 4, 0), view.pos);
		Act act = s.god.act();
		float t = s.age;
		float up = act == Act.ARRIVE ? Draw.easeOut((s.act - 6) / 62) : 1;
		float dying = Mth.clamp(s.death / NoctharothEntity.DYING, 0, 1);
		float seen = s.god.isInvisible() ? 0.1F : 1;
		if (FxWorld.isFlock(s.god)) {
			seen = 0;
		}
		float[] p = pose(s.god, s.partial);
		float phase = s.awake;

		// The dark comes with it.
		float gloom = (0.3F + 0.14F * phase + (act == Act.ECLIPSE ? 0.3F * Mth.clamp(s.act / 20, 0, 1) : 0)) * up * (1 - dying);
		poses.pushPose();
		poses.translate(0, -1, 0);
		Draw.dome(poses, out, MagusRenderTypes.haze("solid"), 58, 0, 1, Draw.alpha(0x07030F, gloom), Draw.alpha(0x020106, Math.min(0.97F, gloom + 0.3F)));
		Draw.dome(poses, out, MagusRenderTypes.glow("night"), 56, t * 0.0012F, 4, Draw.alpha(0x8A6CFF, 0.05F * up), Draw.alpha(0xD8CCFF, 0.7F * gloom));
		poses.popPose();

		// A pool it never quite climbs out of.
		poses.pushPose();
		poses.translate(0, 0.05, 0);
		float pool = (6.6F + 0.25F * Mth.sin(t * 0.07F)) * Mth.clamp(act == Act.ARRIVE ? s.act / 30 : 1, 0, 1) * (1 - dying * dying);
		Draw.disc(poses, out, MagusRenderTypes.haze("orb"), pool * 1.35F, t * 0.4F, Draw.alpha(0x040108, 0.95F));
		Draw.disc(poses, out, MagusRenderTypes.haze("shade"), pool * 1.7F, -t * 0.7F, Draw.alpha(0x140830, 0.8F));
		Draw.disc(poses, out, MagusRenderTypes.glow("mandala_sanctum"), pool * 1.25F, t * 0.5F, Draw.alpha(0x7A3CFF, 0.35F + 0.15F * phase));
		poses.popPose();

		if (seen <= 0) {
			return;
		}
		float swell = SIZE * (1 + 0.05F * phase) * (1 - 0.55F * dying * dying);
		double sunk = -18 * (1 - up) - p[SINK] - 5 * dying * dying;
		Vec3 back = Vec3.directionFromRotation(0, s.yaw).scale(-1);

		// A black sun behind its head, which gets bigger the angrier it is.
		Vec3 sun = back.scale(2.6).add(0, 13.6 + sunk, 0);
		float corona = (4.6F + 1.3F * phase + 0.2F * Mth.sin(t * 0.11F)) * up * (1 - dying) * seen;
		if (act == Act.SUNFALL) {
			corona = s.act < flopfleee.projectmagus.entity.DarkArts.SUN_LOCK ? corona * (1 + 0.012F * s.act) : 0; // it has taken it down
			sun = sun.add(0, 0.075 * Math.min(s.act, 44), 0);
		}
		if (corona > 0.05F) {
			int hot = Draw.mix(0x8A4CFF, 0xFFB45A, Mth.clamp(phase / 2, 0, 1));
			// Nothing bright may cross the middle of it, or it stops being black.
			Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, sun, corona * 2.25F, 0, Draw.alpha(hot, 0.95F * seen));
			Draw.sprite(poses, out, MagusRenderTypes.glow("corona"), facing, sun, corona * 2.9F, t * 0.6F, Draw.alpha(hot, 0.35F * seen));
			for (int i = 0; i < 3; i++) {
				Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, sun, corona * (1.25F - 0.05F * i), 0, Draw.alpha(0x020004, seen));
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, sun, corona * 1.12F, 0, Draw.alpha(0xFFFFFF, 0.8F * seen));
		}

		poses.pushPose();
		poses.translate(0, sunk, 0);
		poses.rotateDegrees(Axis.YP, 180 - s.yaw + 540 * dying * dying * dying);
		// The light in its throat.
		float open = Math.max(0, p[JAW]);
		if (open > 0.3F) {
			poses.pushPose();
			poses.translate(0, 5.6, -1.9);
			float hunger = Mth.clamp(open - 0.3F, 0, 1);
			Quaternionf turned = new Quaternionf().rotationY((180 - s.yaw) * -Mth.DEG_TO_RAD).mul(facing);
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), turned, Vec3.ZERO, 3.4F * hunger, 0, Draw.alpha(act == Act.KNEEL ? 0xFFD070 : 0xA050FF, 0.8F * seen));
			if (act == Act.KNEEL) {
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), turned, Vec3.ZERO, 3.2F + 0.5F * Mth.sin(t * 0.5F), t * 2, Draw.alpha(0xFFFFFF, 0.8F));
			}
			poses.popPose();
		}
		poses.scale(-swell, -swell, swell);
		float pitch = Mth.clamp(s.pitch, -40, 40) * Mth.DEG_TO_RAD;
		Consumer<GeoModel> mould = m -> mould(m, p, t, phase, pitch, dying, act == Act.SWALLOW);
		int tint = s.hurt && s.death == 0 ? 0xFFC4C4 : Draw.mix(0xFFFFFF, 0x9A70FF, 0.25F * phase * (0.5F + 0.5F * Mth.sin(t * 0.13F)));
		float solid = seen * (1 - Mth.clamp((dying - 0.72F) / 0.28F, 0, 1));
		Draw.model(poses, out, "noctharoth", solid >= 1 ? RenderTypes.entityCutout(SKIN) : RenderTypes.entityTranslucent(SKIN), Draw.FULL_BRIGHT, Draw.alpha(tint, solid), mould);
		Draw.model(poses, out, "noctharoth", RenderTypes.eyes(GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, solid * (0.8F + 0.2F * Mth.sin(t * 0.09F))), mould);
		poses.popPose();

		gaze(s, poses, out, camera, sunk);
		if (dying > 0) {
			// It comes apart from the inside, and what is inside is every star it ever ate.
			var random = net.minecraft.util.RandomSource.create(77);
			for (int i = 0; i < 26 * dying; i++) {
				Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
				Vec3 from = new Vec3(0, 6.5, 0);
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(from, from.add(way.scale(6 + 26 * dying))), camera, 0.2F + 0.9F * dying, 2.6F * dying, Draw.alpha(0xFFFFFF, 0.9F * (1 - dying * 0.3F)), Draw.alpha(0xFFD890, 0));
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 6.5, 0), 3 + 16 * dying * dying, 0, Draw.alpha(0xFFF0D0, 0.9F));
		}
	}

	/** What comes out of its eyes. */
	private static void gaze(State s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, double sunk) {
		if (s.god.act() != Act.GAZE || s.god.gazeTo == null || s.god.tickCount - s.god.gazedAt > 4) {
			return;
		}
		Vec3 last = s.god.gazeFrom == null ? s.god.gazeTo : s.god.gazeFrom;
		Vec3 end = last.lerp(s.god.gazeTo, s.partial).subtract(s.x, s.y, s.z);
		Vec3 from = new Vec3(0, NoctharothEntity.HEAD + sunk, 0).add(Vec3.directionFromRotation(0, s.yaw).scale(2.6));
		boolean burning = s.act > NoctharothEntity.GAZE_TELL;
		float width = burning ? 1.0F + 0.12F * Mth.sin(s.age * 1.9F) : 0.06F + 0.1F * s.act / NoctharothEntity.GAZE_TELL;
		int rgb = 0xB060FF;
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(from, end), camera, width * 1.5F, width * 2.1F, Draw.alpha(rgb, burning ? 0.95F : 0.5F), Draw.alpha(rgb, burning ? 0.95F : 0.5F));
		if (burning) {
			Draw.ribbon(poses, out, MagusRenderTypes.haze("streak"), List.of(from, end), camera, width * 0.8F, width * 1.15F, Draw.alpha(0x05000A, 1), Draw.alpha(0x05000A, 1));
		}
		poses.pushPose();
		poses.translate(end.x, end.y + 0.08, end.z);
		float radius = (float) NoctharothEntity.GAZE_RADIUS;
		Draw.disc(poses, out, MagusRenderTypes.haze("orb"), radius * (burning ? 1.5F : 0.6F), 0, Draw.alpha(0x05000A, 0.8F));
		Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.15F, 0, Draw.alpha(burning ? 0xFFFFFF : rgb, 0.9F));
		Draw.disc(poses, out, MagusRenderTypes.glow("mandala_sanctum"), radius * 1.3F, s.age * 9, Draw.alpha(rgb, 0.8F));
		poses.popPose();
	}

	private static void mould(GeoModel m, float[] p, float t, float phase, float pitch, float dying, boolean breathing) {
		float breath = Mth.sin(t * 0.06F);
		m.bone("body").xRot = p[LEAN] * 0.45F;
		m.bone("body").zRot = 0.03F * Mth.sin(t * 0.041F);
		m.bone("chest").xRot = p[LEAN] * 0.55F + 0.02F * breath;
		m.bone("neck").xRot = -p[LEAN] * 0.55F;
		m.bone("head").xRot = p[HEAD] + pitch * 0.5F + 0.05F * Mth.sin(t * 0.05F + 1);
		m.bone("head").zRot = 0.1F * Mth.sin(t * 0.031F) + (Mth.sin(t * 0.017F) > 0.97F ? 0.22F : 0); // now and then it tilts, like it is listening
		m.bone("crown").zRot = 0.04F * Mth.sin(t * 0.02F);
		for (int side : new int[] {-1, 1}) {
			String name = side < 0 ? "right" : "left";
			boolean right = side < 0;
			m.bone("arm_" + name).xRot = p[right ? R_X : L_X];
			m.bone("arm_" + name).zRot = p[right ? R_Z : L_Z];
			m.bone("fore_" + name).xRot = p[right ? R_F : L_F];
			for (int f = 0; f < 4; f++) {
				m.bone("finger_" + name + f).xRot = -0.25F + 0.28F * Mth.sin(t * 0.12F + f * 0.8F + side);
				m.bone("finger_" + name + f).zRot = (f - 1.5F) * 0.12F;
			}
			// The other pair keep their palms together, whatever the rest of it does.
			m.bone("pray_" + name).xRot = -0.95F - 0.12F * breath;
			m.bone("pray_" + name).zRot = -side * (0.02F - 0.5F * p[PRAY]);
			m.bone("prayer_" + name).xRot = -1.35F + 0.5F * p[PRAY];
			m.bone("prayer_" + name).zRot = side * (0.62F - 0.9F * p[PRAY]);
			for (int f = 0; f < 3; f++) {
				m.bone("claw_" + name + f).xRot = -0.2F + 0.2F * Mth.sin(t * 0.09F + f);
			}
			m.bone("jaw_" + name).yRot = side * -(1.45F * Math.max(0, p[JAW]) + (breathing ? 0.05F * Mth.sin(t * 1.4F) : 0));
			float spread = Mth.clamp(0.25F + 0.32F * phase + 0.5F * p[WING], 0, 1.2F);
			float flap = Mth.sin(t * 0.075F) * (0.07F + 0.06F * spread);
			m.bone("wing_" + name).yRot = -side * (1.15F - 0.85F * spread);
			m.bone("wing_" + name).zRot = -side * (0.42F + 0.22F * spread + flap);
			m.bone("tip_" + name).yRot = -side * (1.25F - 1.1F * spread);
			m.bone("tip_" + name).zRot = side * (0.5F - 0.25F * spread - flap * 1.6F);
		}
		int[] beard = {4, 5, 6, 6, 5, 4, 5, 5};
		for (int i = 0; i < beard.length; i++) {
			for (int j = 0; j < beard[i]; j++) {
				var bone = m.bone("beard" + i + "_" + j);
				float wave = t * 0.085F + i * 1.9F - j * 0.75F;
				bone.xRot = (j == 0 ? -0.22F : -0.04F) + 0.17F * Mth.sin(wave) - (breathing ? 0.22F : 0);
				bone.zRot = (j == 0 ? (3.5F - i % 6) * (i < 6 ? 0.09F : 0.02F) : 0) + 0.14F * Mth.cos(wave * 0.8F);
			}
		}
		float[] outer = {0.5F, 0.28F, 0.3F, 0.36F, 0.12F, -0.55F};
		float[] inner = {0.24F, 0.2F, 0.3F, 0.55F, 0.32F, -0.4F};
		for (int i = 0; i < 12; i++) {
			float[] lie = i % 2 == 0 ? outer : inner;
			for (int j = 0; j < 6; j++) {
				var bone = m.bone("limb" + i + "_" + j);
				float wave = t * 0.055F + i * 2.1F - j * 0.8F;
				float loose = 0.05F + 0.035F * j;
				bone.xRot = lie[j] - (j == 0 ? p[LEAN] * 0.45F * Mth.cos(i * Mth.TWO_PI / 12 + 0.26F) : 0) + loose * Mth.sin(wave) - dying * 0.35F * j;
				bone.zRot = loose * 1.5F * Mth.cos(wave * 0.83F);
			}
		}
	}
}
