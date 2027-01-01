package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.CinderMage;
import flopfleee.projectmagus.entity.CinderMage.Act;
import flopfleee.projectmagus.entity.CinderMage.Rank;
import flopfleee.projectmagus.entity.EmberEntity;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** All three sorts of Cinderkin. Under the robes they go about things much the same way. */
class CinderMageRenderer extends EntityRenderer<CinderMage, CinderMageRenderer.State> {
	static class State extends EntityRenderState {
		CinderMage mage;
		float age, yaw, look, pitch, walk, speed, act, death;
		boolean hurt;
	}

	private final String name;

	CinderMageRenderer(EntityRendererProvider.Context context, Rank rank) {
		super(context);
		name = rank == Rank.ACOLYTE ? "cinder_acolyte" : rank == Rank.WARDEN ? "cinder_warden" : "cinderwright";
		shadowRadius = rank == Rank.ACOLYTE ? 0.3F : 0.5F;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(CinderMage mage, State s, float partial) {
		super.extractRenderState(mage, s, partial);
		s.mage = mage;
		s.age = mage.tickCount + partial;
		s.yaw = Mth.rotLerp(partial, mage.yBodyRotO, mage.yBodyRot);
		s.look = Mth.wrapDegrees(Mth.rotLerp(partial, mage.yHeadRotO, mage.yHeadRot) - s.yaw);
		s.pitch = mage.getViewXRot(partial);
		s.walk = mage.walkAnimation.position(partial);
		s.speed = Math.min(1, mage.walkAnimation.speed(partial));
		s.act = mage.tickCount - mage.actSince + partial;
		s.death = mage.deathTime == 0 ? 0 : Math.min(1, (mage.deathTime + partial) / 16);
		s.hurt = mage.hurtTime > 0;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.mage == null) {
			return;
		}
		Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
		Act act = s.mage.act();
		float wind = act == Act.NONE ? 0 : Draw.easeOut(Mth.clamp(s.act / (act.wind * 0.6F), 0, 1));
		float let = act == Act.NONE || s.act < act.wind - 1 ? 0 : Mth.clamp((s.act - act.wind + 1) / 3, 0, 1) * Mth.clamp((act.wind + act.rest - s.act) / 8, 0, 1);
		Consumer<GeoModel> pose = m -> mould(m, s, act, wind, let);
		poses.pushPose();
		float bob = s.mage.rank == Rank.WRIGHT ? 0.06F + 0.05F * Mth.sin(s.age * 0.08F) : 0;
		poses.translate(0, bob * (1 - s.death), 0);
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.rotateDegrees(Axis.XP, 84 * s.death);
		poses.scale(-1, -1, 1);
		Draw.model(poses, out, name, RenderTypes.entityCutout(ProjectMagus.id("textures/entity/" + name + ".png")), s.lightCoords, s.hurt ? 0xFFFF9A80 : 0xFFFFFFFF, pose);
		float pulse = 0.75F + 0.15F * Mth.sin(s.age * 0.13F) + 0.3F * wind;
		Draw.model(poses, out, name, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + name + "_glow.png")), Draw.FULL_BRIGHT, 0xFF000000 | Draw.mix(0x100808, 0xFFFFFF, Math.min(1, pulse) * (1 - s.death)), pose);
		poses.popPose();
		if (act != Act.NONE && act != Act.SWING && s.act < act.wind) {
			// It gathers in front of them first, so that anybody who is looking has plenty of time to do something about it.
			Vec3 at = Vec3.directionFromRotation(0, s.yaw).scale(0.65).add(0, s.mage.getBbHeight() * (act == Act.BOLT ? 0.72 : 1.18), 0);
			Quaternionf facing = new Quaternionf(view.orientation);
			float k = s.act / act.wind;
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, at, (act == Act.BOLT ? 0.55F : 0.85F) * (0.3F + k), 0, Draw.alpha(0xFF7A24, 0.9F));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, 0.5F * k, s.age * 9, Draw.alpha(0xFFF0C0, 0.9F));
			if (s.mage.rank == Rank.WRIGHT) {
				poses.pushPose();
				poses.translate(0, 0.06, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("mandala_infernal"), 1.9F * Math.min(1, k * 2), s.age * 2, Draw.alpha(act == Act.KINDLE ? 0xFFD890 : 0xFF7A24, 0.8F));
				poses.popPose();
			}
		}
		super.submit(s, poses, out, view);
	}

	private static void mould(GeoModel m, State s, Act act, float wind, float let) {
		float step = Mth.cos(s.walk * 0.7F) * s.speed;
		Rank rank = s.mage.rank;
		m.bone("skirt").xRot = 0.14F * s.speed + 0.05F * step;
		m.bone("skirt").zRot = 0.08F * Mth.sin(s.walk * 0.7F) * s.speed;
		m.bone("chest").xRot = 0.06F + 0.1F * s.speed + (act == Act.SWING ? 0.3F * let : -0.12F * wind + 0.25F * let);
		m.bone("chest").zRot = 0.03F * Mth.sin(s.age * 0.06F);
		m.bone("head").yRot = Mth.clamp(s.look, -60, 60) * Mth.DEG_TO_RAD;
		m.bone("head").xRot = s.pitch * Mth.DEG_TO_RAD * 0.8F;
		float rx = 0.6F * step, lx = -0.6F * step, rf = -0.25F, lf = -0.25F, rz = 0.1F, lz = -0.1F, ry = 0;
		if (rank == Rank.ACOLYTE) {
			m.bone("tip").xRot = 0.15F * Mth.sin(s.age * 0.1F) - 0.3F * s.speed;
		}
		if (rank != Rank.ACOLYTE) {
			rx = -0.35F + 0.25F * step;
			rf = -0.45F;
		}
		float held = wind * (1 - let);
		switch (act) {
			case BOLT -> {
				lx = Mth.lerp(wind, lx, -1.5F) - 0.2F * let;
				lf = Mth.lerp(wind, lf, -0.5F + 0.5F * let);
				if (rank == Rank.ACOLYTE) {
					rx = lx;
					rf = lf;
				}
			}
			case SWING -> {
				m.bone("chest").yRot = 0.9F * held - 0.9F * let;
				rx = Mth.lerp(wind, rx, -1.35F);
				rz = 0.9F * held;
				ry = -0.5F * let;
				rf = -0.1F;
				lx = Mth.lerp(wind, lx, -0.9F);
			}
			case PILLAR, FURROW -> {
				rx = Mth.lerp(wind, rx, -2.7F) + 2.1F * let;
				lx = Mth.lerp(wind, lx, -2.4F) + 1.6F * let;
			}
			case KINDLE -> {
				rx = Mth.lerp(wind, rx, -2.2F);
				lx = Mth.lerp(wind, lx, -2.2F);
				rz = 0.5F * wind;
				lz = -0.5F * wind;
			}
			default -> {
			}
		}
		if (act == Act.NONE && s.mage.calm() && s.speed < 0.05F && rank == Rank.ACOLYTE) {
			// Warming their hands.
			rx = lx = -1.1F + 0.05F * Mth.sin(s.age * 0.2F);
			rf = lf = -0.3F;
		}
		m.bone("arm_right").xRot = rx;
		m.bone("arm_right").yRot = ry;
		m.bone("arm_right").zRot = rz;
		m.bone("arm_left").xRot = lx;
		m.bone("arm_left").zRot = lz;
		m.bone("fore_right").xRot = rf;
		m.bone("fore_left").xRot = lf;
		if (rank == Rank.WRIGHT) {
			m.bone("crown").y += 0.5F + 0.6F * Mth.sin(s.age * 0.12F);
			m.bone("staff").xRot = -rx - rf + 0.1F * wind;
		} else if (rank == Rank.WARDEN) {
			m.bone("hammer").xRot = act == Act.SWING ? 0.2F : -0.35F;
		}
	}

	static class Ember extends MagicRenderer<EmberEntity> {
		Ember(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<EmberEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			List<Vec3> trail = s.entity.trail.stream().map(at -> at.subtract(s.x, s.y, s.z)).toList();
			if (trail.size() > 1) {
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), trail, camera, 0.5F, 0.05F, Draw.alpha(0xFF9A3C, 0.9F), Draw.alpha(0xC83A10, 0));
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.85F, 0, Draw.alpha(0xFF6A1C, 0.95F));
			Draw.sprite(poses, out, MagusRenderTypes.haze("molten_pool"), facing, Vec3.ZERO, 0.24F, s.age * 23, 0xFFFFFFFF);
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, Vec3.ZERO, 0.5F + 0.08F * Mth.sin(s.age * 1.3F), -s.age * 14, Draw.alpha(0xFFF0C0, 0.9F));
		}
	}
}
