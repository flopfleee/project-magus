package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** How far gone somebody is, on their skin: veins from 25, eyes from 50, and horns from 75. Anybody who has been down and won wears a crown of fire as well. */
class CorruptionLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Identifier HORNS = texture("horns");
	private final PlayerModel veins;
	private final ModelPart horns;

	private static Identifier texture(String name) {
		return ProjectMagus.id("textures/entity/corruption/" + name + ".png");
	}

	CorruptionLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
		this.veins = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.29F), false), 64, 64).bakeRoot(), false);
		MeshDefinition mesh = new MeshDefinition();
		for (int side = -1; side <= 1; side += 2) {
			// Out, back, and up again.
			PartDefinition root = mesh.getRoot().addOrReplaceChild("horn" + side, CubeListBuilder.create().addBox(-1.2F, -2.6F, -1.2F, 2.4F, 3, 2.4F), PartPose.offsetAndRotation(side * 2.9F, -7.6F, -1.8F, -0.35F, 0, side * 0.75F));
			PartDefinition bend = root.addOrReplaceChild("bend", CubeListBuilder.create().texOffs(0, 8).addBox(-0.9F, -3, -0.9F, 1.8F, 3.2F, 1.8F), PartPose.offsetAndRotation(0, -2.4F, 0, -0.35F, 0, side * -0.55F));
			bend.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 16).addBox(-0.5F, -3, -0.5F, 1, 3.2F, 1), PartPose.offsetAndRotation(0, -2.8F, 0, 0.45F, 0, side * -0.6F));
		}
		this.horns = LayerDefinition.create(mesh, 32, 32).bakeRoot();
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		var level = Minecraft.getInstance().level;
		if (state.isInvisible || level == null) {
			return;
		}
		Damnation damned = Damnation.of(level.getEntity(state.id));
		int corruption = damned.corruption();
		if (damned.master()) {
			crown(poses, out, state.ageInTicks);
		}
		int stage = corruption >= 75 ? 3 : corruption >= 50 ? 2 : corruption >= 25 ? 1 : 0;
		if (stage == 0) {
			return;
		}
		out.order(1).submitModel(veins, state, poses, RenderTypes.entityTranslucent(texture("veins_" + stage)), light, LivingEntityRenderer.getOverlayCoords(state, 0), -1, null, 0);
		int beat = (int) (170 + 85 * Math.sin(state.ageInTicks * 0.14F));
		out.order(2).submitModel(veins, state, poses, RenderTypes.eyes(texture("glow_" + stage)), light, OverlayTexture.NO_OVERLAY, 0xFF000000 | beat << 16 | beat << 8 | beat, null, 0);
		if (stage == 3) {
			poses.pushPose();
			getParentModel().head.translateAndRotate(poses);
			out.submitModelPart(horns, poses, RenderTypes.entityCutout(HORNS), light, LivingEntityRenderer.getOverlayCoords(state, 0), null);
			poses.popPose();
		}
	}

	/** Fire, between the horns, in the shape he used to wear. */
	private void crown(PoseStack poses, SubmitNodeCollector out, float t) {
		poses.pushPose();
		getParentModel().head.translateAndRotate(poses);
		poses.translate(0, -0.56, 0);
		Draw.geometry(poses, out, MagusRenderTypes.glow("fade_up"), (pose, vc) -> {
			int points = 9;
			for (int i = 0; i < points; i++) {
				float a = i * Mth.TWO_PI / points;
				float wide = 0.2F;
				float tall = (i % 3 == 0 ? 0.46F : 0.3F) * (1 + 0.22F * Mth.sin(t * 0.6F + i * 2.1F));
				float lean = 0.03F * Mth.sin(t * 0.37F + i);
				for (int k = 0; k < 2; k++) {
					// A hot one inside a wider, redder one.
					float r = 0.27F + 0.012F * k;
					float w = wide * (k == 0 ? 1.3F : 0.7F);
					float h = tall * (k == 0 ? 1.15F : 0.75F);
					float x0 = Mth.cos(a - w) * r, z0 = Mth.sin(a - w) * r, x1 = Mth.cos(a + w) * r, z1 = Mth.sin(a + w) * r;
					float tx = Mth.cos(a + lean) * (r + 0.05F), tz = Mth.sin(a + lean) * (r + 0.05F);
					int low = Draw.alpha(k == 0 ? 0xFF5A18 : 0xFFE8B0, 1);
					int high = Draw.alpha(k == 0 ? 0xD02008 : 0xFF9A30, 0.35F);
					Draw.vertex(pose, vc, x0, 0, z0, 0, 1, low);
					Draw.vertex(pose, vc, x1, 0, z1, 1, 1, low);
					Draw.vertex(pose, vc, tx, -h, tz, 0.6F, 0.35F, high);
					Draw.vertex(pose, vc, tx, -h, tz, 0.4F, 0.35F, high);
				}
			}
		});
		Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 0.36F, t * 3, Draw.alpha(0xFF9A40, 0.9F));
		poses.popPose();
	}
}
