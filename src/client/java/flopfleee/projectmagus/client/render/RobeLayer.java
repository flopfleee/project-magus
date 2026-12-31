package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.UltimateFx;
import flopfleee.projectmagus.magic.School;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** The robes of a mage's school, over whatever skin they have. Armour goes over robes, so a chestplate hides them. */
class RobeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final Map<School, Identifier> ROBES = new EnumMap<>(School.class);
	private static final Identifier BURNING = ProjectMagus.id("textures/entity/robes/burning.png");
	private final PlayerModel robes;
	private final PlayerModel flames;

	static {
		for (School school : School.ALL) {
			ROBES.put(school, ProjectMagus.id("textures/entity/robes/" + school.id() + ".png"));
		}
	}

	RobeLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
		this.robes = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.36F), false), 64, 64).bakeRoot(), false);
		this.flames = new PlayerModel(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.55F), false), 64, 64).bakeRoot(), false);
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		var level = Minecraft.getInstance().level;
		if (state.isInvisible || level == null || !(level.getEntity(state.id) instanceof LivingEntity mage)) {
			return;
		}
		School school = School.of(mage);
		if (school == null) {
			return;
		}
		if (School.robed(mage) && mage.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
			out.order(1).submitModel(robes, state, poses, RenderTypes.entityCutout(ROBES.get(school)), light, LivingEntityRenderer.getOverlayCoords(state, 0), -1, null, state.outlineColor);
		}
		if (school == School.CINDER && UltimateFx.burning(mage)) {
			float up = state.ageInTicks * 0.021F;
			out.order(2).submitModel(flames, state, poses, RenderTypes.energySwirl(BURNING, up * 0.3F % 1, up % 1), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, null, 0);
		}
	}
}
