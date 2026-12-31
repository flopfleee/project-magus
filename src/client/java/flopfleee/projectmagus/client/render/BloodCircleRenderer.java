package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.HellFx;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.ritual.BloodCircleEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** A star in blood, and the sky while something is looking at it. */
class BloodCircleRenderer extends MagicRenderer<BloodCircleEntity> {
	BloodCircleRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<BloodCircleEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		float ended = s.stage > BloodCircleEntity.RUNNING ? Mth.clamp(s.stageAge / 36, 0, 1) : 0;
		float running = s.stage == BloodCircleEntity.RUNNING ? Mth.clamp(s.stageAge / 30, 0, 1) : s.stage > BloodCircleEntity.RUNNING ? 1 - ended : 0;
		float along = s.stage == BloodCircleEntity.RUNNING ? Mth.clamp(s.stageAge / BloodCircleEntity.LENGTH, 0, 1) : 1;
		float drawn = Draw.easeOut(s.age / 14);
		if (running > 0) {
			// Red, all the way up, and closing in.
			poses.pushPose();
			poses.translate(camera.x, camera.y - 12, camera.z);
			float thick = (0.3F + 0.25F * along) * running;
			Draw.dome(poses, out, MagusRenderTypes.haze("solid"), 90, 0, 1, Draw.alpha(0x5A0810, thick), Draw.alpha(0x1A0206, Math.min(0.95F, thick + 0.35F)));
			Draw.dome(poses, out, MagusRenderTypes.glow("night"), 88, s.age * 0.0016F, 4, Draw.alpha(0xFF3020, 0.05F * running), Draw.alpha(0xFF5A40, 0.5F * running));
			poses.popPose();
		}
		poses.translate(0, 0.02, 0);
		Draw.disc(poses, out, MagusRenderTypes.haze("blood_circle"), 4 * drawn, 0, Draw.alpha(0x6E0A12, 0.95F * (1 - ended)));
		if (running <= 0) {
			return;
		}
		float beat = 0.6F + 0.4F * (float) Math.pow(Math.abs(Mth.sin(s.age * (0.09F + 0.05F * along))), 6);
		poses.translate(0, 0.02, 0);
		Draw.disc(poses, out, MagusRenderTypes.glow("blood_circle"), 4, 0, Draw.alpha(0xFF2A20, beat * running));
		Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 5.5F, 0, Draw.alpha(HellFx.BLOOD, 0.5F * beat * running));
		Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 3.5F, 3.3F, 1 + 3.5F * along, s.age * 0.01F, 8, Draw.alpha(HellFx.BLOOD, 0.55F * running), Draw.alpha(0xFF6A40, 0));
		// An eye, by the end, and it is looking up.
		poses.translate(0, 0.02, 0);
		Draw.disc(poses, out, MagusRenderTypes.glow("great_eye"), 1.9F * Draw.easeOut(Math.max(0, along * 1.6F - 0.5F)), 0, Draw.alpha(0xFF5A30, 0.9F * running));
	}
}
