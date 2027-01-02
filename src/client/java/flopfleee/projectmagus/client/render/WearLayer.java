package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.gear.Wear;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** The parts of what somebody is wearing that stick out. */
class WearLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	WearLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	private static void draw(PoseStack poses, SubmitNodeCollector out, String name, int light, float glow, Consumer<GeoModel> pose) {
		Draw.model(poses, out, name, RenderTypes.entityCutout(ProjectMagus.id("textures/entity/" + name + ".png")), light, -1, pose);
		if (glow > 0) {
			Draw.model(poses, out, name, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + name + "_glow.png")), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, glow), pose);
		}
	}

	@Override
	public void submit(PoseStack poses, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
		var level = Minecraft.getInstance().level;
		if (s.isInvisible || level == null || !(level.getEntity(s.id) instanceof LivingEntity who)) {
			return;
		}
		Wear head = Wear.of(who.getItemBySlot(EquipmentSlot.HEAD)), chest = Wear.of(who.getItemBySlot(EquipmentSlot.CHEST));
		float t = s.ageInTicks, speed = Math.min(1, s.walkAnimationSpeed);
		if (head != null) {
			poses.pushPose();
			getParentModel().head.translateAndRotate(poses);
			switch (head) {
				case HUNT_HELM -> draw(poses, out, "wear_antlers", light, 0.8F, m -> {
				});
				case WYRMBONE_HELM -> draw(poses, out, "wear_skull", light, 1, m -> {
				});
				case HOLLOW_CROWN -> {
					draw(poses, out, "wear_crown", light, 1, m -> m.bone("stone").y += 0.5F * Mth.sin(t * 0.1F) - 0.6F);
					poses.translate(0, -1, -0.28);
					Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 0.3F, 0.3F, 0, Draw.alpha(0xA070FF, 0.5F + 0.15F * Mth.sin(t * 0.13F)));
				}
				case VAYLES_VEIL -> draw(poses, out, "wear_veil", light, 0.8F, m -> {
					m.bone("front").xRot = -0.06F - 0.03F * Mth.sin(t * 0.09F) + 0.2F * speed;
					m.bone("back").xRot = Mth.clamp(0.1F + 0.03F * Mth.sin(t * 0.07F) + 0.7F * speed - Math.min(0, xRot) * Mth.DEG_TO_RAD * 0.5F, 0, 1.4F);
				});
				case WAYFARER_HAT -> draw(poses, out, "wear_widehat", light, 0, m -> m.bone("feather").zRot += 0.06F * Mth.sin(t * 0.15F));
				case HOURGUARD_HELM -> draw(poses, out, "wear_plume", light, 0, m -> m.bone("plume").xRot += 0.05F * Mth.sin(t * 0.12F) + 0.25F * speed);
				case COLOSSUS_CROWN -> draw(poses, out, "wear_rays", light, 1, m -> {
				});
				case TALLY_HAT -> draw(poses, out, "wear_tallyhat", light, 0, m -> {
				});
				default -> {
				}
			}
			poses.popPose();
		}
		for (boolean off : new boolean[] {true, false}) {
			var held = off ? who.getOffhandItem() : who.getMainHandItem();
			boolean moon = Wear.of(held) == Wear.MOONLIT_GAUNTLET, sleight = Wear.of(held) == Wear.SLEIGHT_GLOVE, second = Wear.of(held) == Wear.SECOND_HAND;
			var made = flopfleee.projectmagus.gear.Made.of(held);
			if (!moon && (made == null || made.piece() != flopfleee.projectmagus.gear.Piece.GAUNTLET)) {
				continue;
			}
			boolean left = (s.mainArm == net.minecraft.world.entity.HumanoidArm.RIGHT) == off;
			boolean sleeved = who.getItemBySlot(EquipmentSlot.CHEST).has(net.minecraft.core.component.DataComponents.EQUIPPABLE);
			boolean slim = !sleeved && s.skin.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM;
			poses.pushPose();
			(left ? getParentModel().leftArm : getParentModel().rightArm).translateAndRotate(poses);
			poses.translate((left ? 1 : -1) * (slim ? 0.5 : 1) / 16, 0, 0);
			if (!left) {
				poses.rotateDegrees(com.mojang.math.Axis.YP, 180);
			}
			poses.scale(slim ? 0.84F : 1, 1, 1);
			if (sleeved) {
				poses.scale(1.3F, 1.05F, 1.3F); // over the sleeve, which is as wide on everybody
			}
			draw(poses, out, moon ? "wear_moonglove" : sleight ? "wear_sleight" : second ? "wear_second" : "wear_gauntlet", light, sleight || second ? 0 : 0.95F, m -> {
			});
			poses.popPose();
		}
		if (chest == Wear.STARHIDE_MANTLE) {
			poses.pushPose();
			getParentModel().body.translateAndRotate(poses);
			draw(poses, out, "wear_mantle", light, 0.9F, m -> m.bone("cape").xRot = 0.1F + 0.04F * Mth.sin(t * 0.08F) + 0.85F * speed + (s.isCrouching ? 0.3F : 0));
			poses.popPose();
		}
	}
}
