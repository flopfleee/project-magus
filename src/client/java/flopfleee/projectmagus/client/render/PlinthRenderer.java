package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ritual.PlinthBlock;
import flopfleee.projectmagus.ritual.PlinthBlockEntity;
import flopfleee.projectmagus.ritual.RitualEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Floats whatever is on an altar or pedestal just above it. During a ritual, things get livelier. */
class PlinthRenderer implements BlockEntityRenderer<PlinthBlockEntity, PlinthRenderer.State> {
	static class State extends BlockEntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float time;
		float ritual;
		float binding;
		boolean altar;
	}

	private final ItemModelResolver items;

	PlinthRenderer(BlockEntityRendererProvider.Context context) {
		this.items = context.itemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(PlinthBlockEntity plinth, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(plinth, state, partial, camera, breaking);
		this.items.updateForTopItem(state.item, plinth.item(), ItemDisplayContext.FIXED, plinth.getLevel(), null, (int) plinth.getBlockPos().asLong());
		state.time = plinth.getLevel().getGameTime() % 72000 + partial;
		state.altar = plinth.getBlockState().getBlock() instanceof PlinthBlock block && block.altar;
		state.ritual = 0;
		state.binding = 0;
		if (!plinth.item().isEmpty()) {
			for (RitualEntity ritual : plinth.getLevel().getEntitiesOfClass(RitualEntity.class, new AABB(plinth.getBlockPos()).inflate(RitualEntity.REACH + 1))) {
				if (ritual.stage() == RitualEntity.RUNNING) {
					state.ritual = Mth.clamp((ritual.tickCount + partial) / 40, 0, 1);
					state.binding = RitualRenderer.binding(ritual.tickCount + partial);
				}
			}
		}
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector out, CameraRenderState camera) {
		if (state.item.isEmpty()) {
			return;
		}
		poses.pushPose();
		float size = state.altar ? 0.85F : 0.55F;
		double shake = state.binding * 0.05 * Mth.sin(state.time * 5.1F);
		poses.translate(0.5 + shake, (state.altar ? 1.25 : 1.2) + 0.05 * Mth.sin(state.time * 0.08F) + 0.35 * state.ritual + 0.9 * state.binding, 0.5 - shake);
		poses.rotateDegrees(Axis.YP, state.time * (1.6F + 3 * state.ritual) + state.binding * state.binding * 900);
		poses.scale(size, size, size);
		state.item.submit(poses, out, state.ritual > 0 ? 0xF000F0 : state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}
}
