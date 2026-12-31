package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.client.fx.PropFx;
import flopfleee.projectmagus.magic.Spell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;

/**
 * What a mage is doing with an object, drawn on their own body so that it follows the animation: the thing in their left
 * hand, and for Fire Eater the fire going down and the light coming up.
 */
class PropLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final int FLAMES = 32;
	private static final float PIXEL = 1 / 16F;
	private final ItemStackRenderState item = new ItemStackRenderState();

	PropLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		PropFx.Use use = PropFx.using(state.id);
		Minecraft minecraft = Minecraft.getInstance();
		if (use == null || state.isInvisible) {
			return;
		}
		float t = use.age(state.ageInTicks - (float) Math.floor(state.ageInTicks));
		if (use.spell == Spell.FIRE_EATER) {
			fire(poses, out, use, t);
			return;
		}
		Entity holder = minecraft.level.getEntity(state.id);
		if (holder == null || use.item.isEmpty() || t > use.spell.windup + use.spell.active) {
			return;
		}
		poses.pushPose();
		getParentModel().leftArm.translateAndRotate(poses);
		poses.translate(1 * PIXEL, 11 * PIXEL, -2 * PIXEL);
		poses.scale(0.8F, -0.8F, -0.8F);
		if (use.spell == Spell.BAD_PENNY) {
			poses.scale(0.6F, 0.6F, 0.6F);
		}
		minecraft.getItemModelResolver().updateForNonLiving(this.item, use.item, ItemDisplayContext.GROUND, holder);
		this.item.submit(poses, out, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		poses.popPose();
	}

	/** A sprite that faces the camera, whatever the body it is stuck to is doing. */
	private static void spot(PoseStack poses, SubmitNodeCollector out, String texture, float x, float y, float z, float radius, float spin, int argb) {
		poses.pushPose();
		poses.translate(x * PIXEL, y * PIXEL, z * PIXEL);
		Quaternionf turned = poses.last().pose().getUnnormalizedRotation(new Quaternionf()).conjugate();
		poses.rotate(turned);
		poses.rotate(new Quaternionf(Minecraft.getInstance().gameRenderer.mainCamera().rotation()));
		Draw.panel(poses, out, MagusRenderTypes.glow(texture), radius, radius, spin, argb);
		poses.popPose();
	}

	private void fire(PoseStack poses, SubmitNodeCollector out, PropFx.Use use, float t) {
		boolean soul = use.soul;
		PlayerModel body = getParentModel();
		int hot = soul ? 0xD8F6FF : 0xFFE9A0;
		int flame = soul ? 0x2A9CFF : 0xFF5A14;
		int release = Spell.FIRE_EATER.windup;
		int stop = release + Spell.FIRE_EATER.active + use.longer;

		if (t > PropFx.IN_HAND - 2 && t < PropFx.IN_MOUTH + 1) {
			float size = Draw.easeOutBack((t - PropFx.IN_HAND + 2) / 5) * (1 - Draw.easeOut((t - PropFx.IN_MOUTH + 3) / 4));
			poses.pushPose();
			body.leftArm.translateAndRotate(poses);
			poses.translate(1 * PIXEL, 11.5F * PIXEL, 0);
			spot(poses, out, "glow", 0, 0, 0, 0.75F * size, 0, Draw.alpha(flame, 0.75F));
			// Upright whichever way the hand is turned, the way fire is.
			poses.rotate(poses.last().pose().getUnnormalizedRotation(new Quaternionf()).conjugate());
			RenderType burning = MagusRenderTypes.sheet(Identifier.withDefaultNamespace(soul ? "textures/block/soul_fire_0.png" : "textures/block/fire_0.png"));
			float frame = (float) (Math.floor(t * 0.9F) % FLAMES) / FLAMES;
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.rotate(new Quaternionf().rotationY(i * Mth.PI / 3 + 0.4F));
				float half = 0.27F * size;
				float tall = 0.62F * size;
				Draw.geometry(poses, out, burning, (pose, vc) -> {
					Draw.vertex(pose, vc, -half, -0.1F * size, 0, 0, frame + 1F / FLAMES, -1);
					Draw.vertex(pose, vc, half, -0.1F * size, 0, 1, frame + 1F / FLAMES, -1);
					Draw.vertex(pose, vc, half, tall, 0, 1, frame, -1);
					Draw.vertex(pose, vc, -half, tall, 0, 0, frame, -1);
				});
				poses.popPose();
			}
			poses.popPose();
		}
		if (t < PropFx.IN_MOUTH - 1) {
			return;
		}
		float cool = 1 - Mth.clamp((t - stop) / 9, 0, 1);

		// Down the throat, and then it catches.
		poses.pushPose();
		body.body.translateAndRotate(poses);
		float down = Mth.clamp((t - PropFx.IN_MOUTH) / 7, 0, 1);
		float lit = Mth.clamp((t - PropFx.IN_MOUTH) / 3, 0, 1) * cool;
		float throb = 1 + 0.18F * Mth.sin(t * 1.4F);
		spot(poses, out, "glow", 0, Mth.lerp(down, -0.5F, 5), -2.6F, (0.24F + 0.3F * down) * throb, 0, Draw.alpha(flame, lit));
		spot(poses, out, "glow", 0, Mth.lerp(down, -0.5F, 5), -2.8F, 0.17F * throb, 0, Draw.alpha(hot, lit));
		// Up the spine, one at a time.
		for (int i = 0; i < 6; i++) {
			float on = Mth.clamp((t - 26 - i * 2) / 1.5F, 0, 1);
			if (on > 0) {
				float flash = 1 + 1.6F * Mth.clamp(1 - (t - 26 - i * 2) / 5, 0, 1);
				float y = 11 - i * 2.1F;
				float tall = 0.13F + 0.05F * Mth.sin((i + 0.5F) / 6 * Mth.PI);
				spot(poses, out, "glow", 0, y, 2.9F, 0.3F * flash, 0, Draw.alpha(flame, 0.75F * on * cool));
				spot(poses, out, "star", 0, y, 3.2F, tall * 2 * flash, 45, Draw.alpha(hot, on * cool));
			}
		}
		poses.popPose();

		if (!body.head.visible) {
			return; // looking out through these eyes
		}
		poses.pushPose();
		body.head.translateAndRotate(poses);
		float eyes = Mth.clamp((t - PropFx.EYES) / 7, 0, 1) * cool;
		if (eyes > 0) {
			float flash = 1 + 1.4F * Mth.clamp(1 - Math.abs(t - PropFx.EYES - 5) / 4, 0, 1);
			for (int side : new int[] {-1, 1}) {
				float x = side * 2 * PIXEL;
				float y = -3.5F * PIXEL;
				float z = -4.35F * PIXEL;
				Draw.geometry(poses, out, MagusRenderTypes.glow("solid"), (pose, vc) -> {
					float w = 1.05F * PIXEL;
					float h = 0.62F * PIXEL;
					int colour = Draw.alpha(0xFFFFFF, eyes);
					Draw.vertex(pose, vc, x - w, y + h, z, 0, 1, colour);
					Draw.vertex(pose, vc, x + w, y + h, z, 1, 1, colour);
					Draw.vertex(pose, vc, x + w, y - h, z, 1, 0, colour);
					Draw.vertex(pose, vc, x - w, y - h, z, 0, 0, colour);
				});
				spot(poses, out, "glow", side * 2, -3.5F, -4.7F, 0.2F * flash, 0, Draw.alpha(hot, eyes));
				spot(poses, out, "glow", side * 2, -3.5F, -4.7F, 0.42F * flash, 0, Draw.alpha(flame, 0.8F * eyes));
				spot(poses, out, "star", side * 2, -3.5F, -5, 0.5F * flash, t * 3, Draw.alpha(hot, eyes * Mth.clamp(flash - 0.6F, 0, 1)));
			}
		}
		// It leaks out round the teeth while they hold it in.
		float mouth = Mth.clamp((t - PropFx.IN_MOUTH) / 4, 0, 1) * (t < release ? 0.45F + 0.55F * Mth.clamp((t - 26) / 14, 0, 1) : 1) * cool;
		spot(poses, out, "glow", 0, -1.1F, -4.7F, 0.34F * mouth * throb, 0, Draw.alpha(flame, mouth));
		spot(poses, out, "glow", 0, -1.1F, -4.9F, 0.15F * mouth * throb, 0, Draw.alpha(hot, mouth));
		poses.popPose();
	}
}
