package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.magic.Grace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/** How well somebody stands with the light, over their head: from half way there is a halo. Anybody Michael has blessed has one always, and it is brighter. */
class GraceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	GraceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		var level = Minecraft.getInstance().level;
		if (state.isInvisible || level == null) {
			return;
		}
		Grace grace = Grace.of(level.getEntity(state.id));
		if (!grace.blessed() && (grace.grace() < 50 || grace.kept() == 0)) {
			return;
		}
		float bright = grace.blessed() ? 1 : 0.35F + 0.6F * (grace.grace() - 50) / 50;
		float t = state.ageInTicks;
		poses.pushPose();
		getParentModel().head.translateAndRotate(poses);
		if (grace.blessed()) {
			// Behind the head, and turning, like the ones in old paintings.
			poses.translate(0, -0.3, 0.3);
			for (int i = 0; i < 2; i++) {
				Draw.panel(poses, out, MagusRenderTypes.glow("halo"), 0.66F, 0.66F, t * (i == 0 ? 0.7F : -0.4F), Draw.alpha(i == 0 ? 0xFFC860 : 0xFFF6DC, 0.85F));
			}
			Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 0.7F, 0.7F, 0, Draw.alpha(0xFFD88A, 0.35F));
		} else {
			poses.translate(0, -0.68 + 0.015 * Mth.sin(t * 0.08F), 0.02);
			poses.rotateDegrees(Axis.XP, -6);
			Draw.disc(poses, out, MagusRenderTypes.glow("halo"), 0.42F, t * 0.6F, Draw.alpha(0xFFE9A8, bright));
		}
		poses.popPose();
	}
}
