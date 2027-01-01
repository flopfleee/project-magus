package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.duel.BoardBlock;
import flopfleee.projectmagus.duel.BoardBlockEntity;
import flopfleee.projectmagus.duel.Ladder;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Chalks the best duellists onto a Duelling Board. The wood is an ordinary block model. */
class BoardRenderer implements BlockEntityRenderer<BoardBlockEntity, BoardRenderer.State> {
	static class State extends BlockEntityRenderState {
		List<Ladder.Entry> top = List.of();
		float yaw;
	}

	BoardRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(BoardBlockEntity board, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(board, state, partial, camera, breaking);
		state.top = board.top();
		state.yaw = board.getBlockState().getValue(BoardBlock.FACING).toYRot();
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true; // it sticks out a long way past its own block
	}

	@Override
	public void submit(State state, PoseStack poses, SubmitNodeCollector out, CameraRenderState camera) {
		Font font = Minecraft.getInstance().font;
		poses.pushPose();
		poses.translate(0.5, 0.5, 0.5);
		poses.rotateDegrees(Axis.YP, -state.yaw);
		poses.translate(0, 0, -0.5 + 2.15 / 16);
		float unit = 1 / 72F;
		poses.scale(unit, -unit, unit);
		Component title = Component.translatable("block.projectmagus.duelling_board.title");
		poses.pushPose();
		poses.translate(0, -60, 0);
		poses.scale(1.35F, 1.35F, 1);
		write(poses, out, title, -font.width(title) / 2F, 0, 0xF0D59A);
		poses.popPose();
		if (state.top.isEmpty()) {
			Component none = Component.translatable("block.projectmagus.duelling_board.empty");
			write(poses, out, none, -font.width(none) / 2F, 0, 0x9C94A8);
		}
		for (int i = 0; i < state.top.size(); i++) {
			Ladder.Entry entry = state.top.get(i);
			float y = -40 + i * 12.5F;
			int ink = i == 0 ? 0xFFD76A : i == 1 ? 0xD8E0EA : i == 2 ? 0xD79A62 : 0xB8B0C4;
			String number = String.valueOf(i + 1);
			write(poses, out, Component.literal(number), -76 - font.width(number), y, ink);
			write(poses, out, Component.literal(entry.name()), -70, y, 0xF2ECFF);
			Component rank = entry.rank().title();
			write(poses, out, rank, 62 - font.width(rank), y, entry.rank().colour);
			String score = String.valueOf(entry.score());
			write(poses, out, Component.literal(score), 90 - font.width(score), y, 0xF0D59A);
		}
		poses.popPose();
	}

	private static void write(PoseStack poses, SubmitNodeCollector out, Component text, float x, float y, int colour) {
		out.submitText(poses, x, y, text.getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, Draw.FULL_BRIGHT, 0xFF000000 | colour, 0, 0);
	}
}
