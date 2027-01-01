package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DukeFx;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.ArchDukeEntity;
import flopfleee.projectmagus.entity.SoulTotemEntity;
import flopfleee.projectmagus.entity.SoulTotemEntity.Kind;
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

class SoulTotemRenderer extends EntityRenderer<SoulTotemEntity, SoulTotemRenderer.State> {
	static class State extends EntityRenderState {
		SoulTotemEntity totem;
		float age;
		float yaw;
		float strain;
		float struck;
		/** Where he is, from here, if he is on the other end of the chain. */
		Vec3 duke;
	}

	SoulTotemRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(SoulTotemEntity entity) {
		return false;
	}

	@Override
	public void extractRenderState(SoulTotemEntity totem, State state, float partial) {
		super.extractRenderState(totem, state, partial);
		state.totem = totem;
		state.age = totem.tickCount + partial;
		state.yaw = totem.getYRot();
		state.strain = totem.strainSeen;
		state.struck = Mth.clamp(1 - (totem.tickCount - totem.struckAt + partial) / 8, 0, 1);
		state.duke = null;
		if (totem.state() == SoulTotemEntity.State.WHOLE) {
			for (ArchDukeEntity duke : totem.level().getEntitiesOfClass(ArchDukeEntity.class, totem.getBoundingBox().inflate(70))) {
				state.duke = duke.getPosition(partial).add(0, 4.4, 0).subtract(state.x, state.y, state.z);
			}
		}
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.totem == null) {
			return;
		}
		Vec3 at = new Vec3(s.x, s.y, s.z);
		Vec3 camera = view.pos.subtract(at);
		Quaternionf facing = new Quaternionf(view.orientation);
		Draw.begin(at.add(0, 1, 0), view.pos);
		Kind kind = s.totem.kind();
		SoulTotemEntity.State state = s.totem.state();
		boolean whole = state == SoulTotemEntity.State.WHOLE;
		float t = s.age;
		float strain = s.strain;
		float shiver = (0.02F + 0.06F * strain * strain + 0.1F * s.struck) * Mth.sin(t * 2.7F);

		Identifier skin = ProjectMagus.id("textures/entity/totem_" + kind.id() + ".png");
		Identifier glow = ProjectMagus.id("textures/entity/totem_" + kind.id() + "_glow.png");
		Consumer<GeoModel> mould = m -> {
			m.bone("middle").visible = whole;
			m.bone("top").visible = whole;
			if (!whole) {
				m.bone("low").xRot = 0.16F;
				m.bone("low").zRot = -0.12F;
				return;
			}
			float fat = kind == Kind.GLUTTONY ? 1 + 0.4F * strain : 1;
			m.bone("low").xScale = m.bone("low").zScale = fat + 0.015F * Mth.sin(t * 0.1F);
			m.bone("middle").xScale = m.bone("middle").zScale = 1 + (fat - 1) * 0.7F;
			// They don't all face the same way for long.
			m.bone("low").yRot = 0.1F * Mth.sin(t * 0.021F);
			m.bone("middle").yRot = 0.3F * Mth.sin(t * 0.016F + 2) + shiver;
			m.bone("top").yRot = 0.24F * Mth.sin(t * 0.024F + 4) - shiver;
			m.bone("top").zRot = 0.04F * Mth.sin(t * 0.03F) + shiver;
		};
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.scale(-2.3F, -2.3F, 2.3F);
		String name = "totem_" + kind.id();
		Draw.model(poses, out, name, RenderTypes.entityCutout(skin), Math.max(s.lightCoords, 0xA000A0), Draw.alpha(s.struck > 0.3F ? 0xFFC0B0 : 0xFFFFFF, 1), mould);
		float lit = whole ? 0.75F + 0.25F * Mth.sin(t * 0.1F + kind.ordinal()) : state == SoulTotemEntity.State.SHACKLED ? 0.8F : 0.15F;
		Draw.model(poses, out, name, RenderTypes.eyes(glow), Draw.FULL_BRIGHT, Draw.alpha(Draw.mix(0x000000, 0xFFFFFF, lit), 1), mould);
		poses.popPose();

		if (state == SoulTotemEntity.State.SHACKLED) {
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.translate(0, 0.5 + 0.5 * i, 0);
				Draw.tube(poses, out, MagusRenderTypes.glow("band"), 1.9F, 1.9F, 0.36F, t * (i % 2 == 0 ? 0.08F : -0.08F), 5, Draw.alpha(0xFF4A20, 0.95F), Draw.alpha(0xFFB070, 0.95F));
				poses.popPose();
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, new Vec3(0, 1.6, 0), 1.9F + 0.35F * Mth.sin(t * 0.5F), t * 3, Draw.alpha(0xFFE0B0, 0.9F));
			return;
		}
		if (!whole) {
			return;
		}
		poses.pushPose();
		poses.translate(0, 0.07, 0);
		Draw.disc(poses, out, MagusRenderTypes.glow("mandala_infernal"), 3.1F, t * 0.8F, Draw.alpha(kind.colour, 0.45F));
		if (kind == Kind.GREED) {
			// How far its arms reach, so nobody can say they weren't told.
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), (float) SoulTotemEntity.ARM, 0, Draw.alpha(kind.colour, 0.32F + 0.1F * Mth.sin(t * 0.15F)));
		}
		poses.popPose();
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 2.6, 0), 3.2F + 1.6F * strain, 0, Draw.alpha(kind.colour, 0.16F + 0.3F * strain));
		for (int i = 0; i < 3; i++) {
			// Somebody, trying to get out.
			float a = t * 0.03F + i * Mth.TWO_PI / 3;
			float up = Mth.positiveModulo(t * 0.014F + i / 3F, 1);
			DukeFx.soul(poses, out, new Vec3(Mth.cos(a) * 1.8, 0.6 + 3.6 * up, Mth.sin(a) * 1.8), a * Mth.RAD_TO_DEG + 180, t + i * 11, 0.6F, 0.4F * Mth.sin(up * Mth.PI), kind.colour, 0.85F);
		}
		if (s.duke != null) {
			Vec3 from = new Vec3(0, 5, 0);
			DukeFx.chain(poses, out, from, s.duke, 0.9, t, 0.9F, 1.15F, kind.colour, camera);
			// What is going up it.
			for (int i = 0; i < 4; i++) {
				float k = Mth.positiveModulo(t * 0.012F + i * 0.25F, 1);
				Vec3 on = DukeFx.along(from, s.duke, 0.9, k);
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, on, 0.75F * Mth.sin(k * Mth.PI), 0, Draw.alpha(kind.colour, 0.9F));
			}
		}
	}

}
