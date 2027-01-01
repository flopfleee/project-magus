package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.client.hud.GloamHud;
import flopfleee.projectmagus.gloam.LoomEntity;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Vayle's loom, with whatever is on it, and the basin, with whatever is in that. */
class LoomRenderer implements BlockEntityRenderer<LoomEntity, LoomRenderer.State> {
	static class State extends BlockEntityRenderState {
		LoomEntity loom;
		float partial, time;
		Component advice;
	}

	LoomRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(LoomEntity loom, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(loom, s, partial, camera, breaking);
		s.loom = loom;
		s.partial = partial;
		s.time = loom.getLevel().getGameTime() % 240000 + partial;
		s.advice = GloamHud.advice(loom);
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	private static void solid(PoseStack poses, SubmitNodeCollector out, String model, int light, int tint, Consumer<GeoModel> pose) {
		Draw.model(poses, out, model, RenderTypes.entityCutout(ProjectMagus.id("textures/entity/" + model + ".png")), light, tint, pose);
		Draw.model(poses, out, model, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + model + "_glow.png")), Draw.FULL_BRIGHT, 0xFFFFFFFF, pose);
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		LoomEntity at = s.loom;
		if (at == null) {
			return;
		}
		Draw.begin(Vec3.atBottomCenterOf(at.getBlockPos()).add(0, 1, 0), view.pos);
		int light = s.lightCoords & 0xFFFF0000 | Math.max(s.lightCoords & 0xFFFF, 9 << 4);
		Quaternionf facing = new Quaternionf(view.orientation);
		poses.pushPose();
		poses.translate(0.5, 0, 0.5);
		if (at.loom()) {
			weaving(s, at, poses, out, light, facing);
		} else {
			soaking(s, at, poses, out, light, facing);
		}
		if (s.advice != null) {
			Font font = Minecraft.getInstance().font;
			poses.translate(0, at.loom() ? 2.6 : 1.5, 0);
			poses.rotate(facing);
			poses.scale(0.018F, -0.018F, 0.018F);
			out.submitText(poses, -font.width(s.advice) / 2F, 0, s.advice.getVisualOrderText(), true, Font.DisplayMode.NORMAL, Draw.FULL_BRIGHT, 0xFFE8E0FF, 0x60101020, 0);
		}
		poses.popPose();
	}

	private static void weaving(State s, LoomEntity at, PoseStack poses, SubmitNodeCollector out, int light, Quaternionf facing) {
		float since = at.getLevel().getGameTime() - at.thrown + s.partial;
		boolean going = at.essence != null;
		float thrown = Mth.clamp(since / 6, 0, 1);
		float across = (at.passes % 2 == 0 ? 1 : -1) * Mth.lerp(Draw.easeOut(thrown), 1, -1);
		float done = (at.passes - 1 + thrown) / LoomEntity.PASSES;
		// It gets woven from the bottom up, and the frame jolts a bit when the shuttle gets to the end.
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180);
		poses.scale(-1, -1, 1);
		int tint = going ? at.essence.colour : 0xFFFFFF;
		Consumer<GeoModel> frame = m -> {
			m.bone("frame").skipDraw = false;
			m.bone("threads").visible = at.strung;
			m.bone("cloth").visible = false;
			m.bone("shuttle").visible = at.strung;
			m.bone("shuttle").x += going && at.passes > 0 ? across * 13 : 13;
			m.bone("shuttle").y += going ? 8 - 17 * Math.max(0, done) : 2;
			m.bone("frame").zRot = going && since > 5 && since < 9 ? 0.006F * (at.passes % 2 == 0 ? 1 : -1) : 0;
		};
		solid(poses, out, "vayles_loom", light, 0xFFFFFFFF, frame);
		if (going && done > 0) {
			Draw.model(poses, out, "vayles_loom", RenderTypes.entityCutout(ProjectMagus.id("textures/entity/vayles_loom.png")), light, Draw.alpha(tint, 1), m -> {
				for (String bone : new String[]{"threads", "shuttle"}) {
					m.bone(bone).visible = false;
				}
				m.bone("frame").skipDraw = true;
				m.bone("cloth").visible = true;
				m.bone("cloth").yScale = Math.max(0.02F, done);
			});
		}
		poses.popPose();
		if (going) {
			// The thread that it all happens on.
			float lightAt = (at.light(s.partial) - 0.5F) * 2.1F, markAt = (at.mark - 0.5F) * 2.1F;
			poses.pushPose();
			poses.translate(0, 1.72, 0.34);
			Draw.panel(poses, out, MagusRenderTypes.glow("streak"), 1.15F, 0.05F, 0, Draw.alpha(0xA8B8FF, 0.7F));
			poses.translate(markAt, 0, 0.01);
			Draw.panel(poses, out, MagusRenderTypes.glow("ring"), 0.17F, 0.17F, s.time * 3, Draw.alpha(tint, 1));
			Draw.panel(poses, out, MagusRenderTypes.glow("ring"), 0.1F, 0.1F, 0, Draw.alpha(0xFFFFFF, 0.9F));
			poses.translate(lightAt - markAt, 0, 0.01);
			Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 0.22F, 0.22F, 0, Draw.alpha(0xFFF6D8, 1));
			Draw.panel(poses, out, MagusRenderTypes.glow("star"), 0.2F, 0.2F, s.time * 5, Draw.alpha(0xFFFFFF, 1));
			poses.popPose();
		}
	}

	private static void soaking(State s, LoomEntity at, PoseStack poses, SubmitNodeCollector out, int light, Quaternionf facing) {
		poses.pushPose();
		poses.rotateDegrees(Axis.YP, 180);
		poses.scale(-1, -1, 1);
		solid(poses, out, "moon_basin", light, 0xFFFFFFFF, m -> {
		});
		poses.popPose();
		float bright = at.soaking == null ? 0 : at.bright(s.partial);
		float full = Mth.clamp(bright / LoomEntity.BRIGHT_LOW, 0, 1), over = Mth.clamp((bright - LoomEntity.BRIGHT_HIGH) / (LoomEntity.SPOILT - LoomEntity.BRIGHT_HIGH), 0, 1);
		boolean now = bright >= LoomEntity.BRIGHT_LOW && bright <= LoomEntity.BRIGHT_HIGH;
		poses.pushPose();
		poses.translate(0, 0.52, 0);
		Draw.disc(poses, out, MagusRenderTypes.haze("solid"), 0.7F, 0, Draw.alpha(Draw.mix(0x2A3A7A, 0x8CA8FF, full), 0.9F));
		poses.translate(0, 0.01, 0);
		// The moon, in it, and for once it isn't a reflection of anything.
		Draw.disc(poses, out, MagusRenderTypes.haze("dusk_moon"), 0.42F + 0.16F * full, s.time * 0.2F, Draw.alpha(over > 0 ? Draw.mix(0xFFFFFF, 0x9A7A90, over) : 0xFFFFFF, 0.45F + 0.55F * full));
		poses.translate(0, 0.01, 0);
		Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 0.62F * (0.5F + s.time * 0.008F % 0.5F), 0, Draw.alpha(0xB8C8FF, 0.6F * (1 - s.time * 0.016F % 1)));
		poses.popPose();
		if (at.soaking != null) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 0.8, 0), 0.5F + 0.9F * full + (now ? 0.25F * Mth.sin(s.time * 0.8F) : 0), 0, Draw.alpha(over > 0 ? Draw.mix(0xFFE8B0, 0x8A4A60, over) : now ? 0xFFF0C0 : 0x9CB4FF, 0.9F));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, new Vec3(0, 0.75 + 0.05 * Mth.sin(s.time * 0.1F), 0), 0.3F + 0.5F * full, s.time * 2, Draw.alpha(at.soaking.essence().colour, 1));
			if (now) {
				poses.pushPose();
				poses.translate(0, 0.55, 0);
				Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.6F, 0.75F, 2.2F, s.time * 0.03F, 3, Draw.alpha(0xFFF0C0, 0.35F), Draw.alpha(0xFFF0C0, 0));
				poses.popPose();
			}
		}
	}
}
