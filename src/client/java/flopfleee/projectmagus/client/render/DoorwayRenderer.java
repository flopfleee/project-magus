package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.crossing.DoorwayEntity;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Somewhere else, through a hole the shape of a door. One of its blocks does the drawing for all of them. */
class DoorwayRenderer implements BlockEntityRenderer<DoorwayEntity, DoorwayRenderer.State> {
	static class State extends BlockEntityRenderState {
		float time;
		int wide, tall;
		boolean home;
		BlockPos at;
	}

	DoorwayRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(DoorwayEntity door, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(door, s, partial, camera, breaking);
		Level level = door.getLevel();
		BlockState state = door.getBlockState();
		BlockPos at = door.getBlockPos();
		s.at = at;
		s.time = level.getGameTime() % 240000 + partial;
		s.home = state.is(MagusBlocks.WAY_OUT) || state.is(MagusBlocks.HOUR_GATE);
		s.wide = s.tall = 0;
		if (level.getBlockState(at.west()).is(state.getBlock()) || level.getBlockState(at.below()).is(state.getBlock())) {
			return; // one of the others has it
		}
		while (s.wide < 8 && level.getBlockState(at.east(s.wide)).is(state.getBlock())) {
			s.wide++;
		}
		while (s.tall < 8 && level.getBlockState(at.above(s.tall)).is(state.getBlock())) {
			s.tall++;
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 96;
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		if (s.wide == 0) {
			return;
		}
		float w = s.wide / 2F, h = s.tall / 2F, t = s.time;
		Draw.begin(Vec3.atLowerCornerOf(s.at).add(w, h, 0.5), view.pos);
		int deep = s.home ? 0xC87838 : 0x0E3A4A, rim = s.home ? 0xFFE0A0 : 0x7CE0E0, far = s.home ? 0xFFF4D0 : 0xFFD890;
		poses.pushPose();
		poses.translate(w, h, 0.5);
		Draw.panel(poses, out, MagusRenderTypes.haze("solid"), w, h, 0, Draw.alpha(deep, 0.94F));
		boolean front = view.pos.z > s.at.getZ() + 0.5;
		float step = front ? 0.012F : -0.012F;
		poses.translate(0, 0, step);
		Draw.panel(poses, out, MagusRenderTypes.glow("glow"), w, h, 0, Draw.alpha(rim, 0.5F + 0.1F * Mth.sin(t * 0.07F)));
		// A road going away, and somebody's lights along both sides of it, which never get any nearer.
		for (int i = 0; i < 7; i++) {
			float k = ((i + t * 0.012F) % 7) / 7, near = k * k;
			for (int side = -1; side <= 1; side += 2) {
				poses.pushPose();
				poses.translate(side * near * w * 0.86F, -h * 0.05F + near * h * (i % 2 == 0 ? 0.25F : 0.1F), step * (1 + i));
				float size = 0.04F + 0.2F * near;
				Draw.panel(poses, out, MagusRenderTypes.glow("glow"), size * 1.6F, size * 1.6F, 0, Draw.alpha(far, Math.min(1, k * 3) * Math.min(1, (1 - k) * 5)));
				poses.popPose();
			}
		}
		Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
			int low = Draw.alpha(far, 0.28F), high = Draw.alpha(far, 0);
			Draw.vertex(pose, vc, -w * 0.62F, -h, 0, 0, 0, low);
			Draw.vertex(pose, vc, w * 0.62F, -h, 0, 1, 0, low);
			Draw.vertex(pose, vc, 0.03F, -h * 0.05F, 0, 1, 1, high);
			Draw.vertex(pose, vc, -0.03F, -h * 0.05F, 0, 0, 1, high);
		});
		for (int i = 0; i < 2; i++) {
			poses.pushPose();
			poses.scale(w, h, 1);
			poses.translate(0, 0, step * (8 + i));
			Draw.panel(poses, out, MagusRenderTypes.glow("ring"), 0.95F - 0.16F * i + 0.03F * Mth.sin(t * 0.09F + i), 0.95F - 0.16F * i, t * (i == 0 ? 0.6F : -0.9F), Draw.alpha(rim, 0.4F));
			poses.popPose();
		}
		poses.popPose();
	}
}
