package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.ritual.DawnCircleEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Chalk on the ground. When somebody swears in it, a shaft of morning comes down. */
class DawnCircleRenderer extends MagicRenderer<DawnCircleEntity> {
	DawnCircleRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<DawnCircleEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		boolean running = s.stage == DawnCircleEntity.RUNNING;
		float ended = s.stage > DawnCircleEntity.RUNNING ? Mth.clamp(s.stageAge / 36, 0, 1) : 0;
		float lit = running ? Mth.clamp(s.stageAge / 24, 0, 1) : s.stage == DawnCircleEntity.DONE ? 1 - ended : 0;
		float along = running ? Mth.clamp(s.stageAge / DawnCircleEntity.LENGTH, 0, 1) : 1;
		float drawn = Draw.easeOut(s.age / 14);
		poses.translate(0, 0.02, 0);
		Draw.disc(poses, out, MagusRenderTypes.haze("chalk_circle"), 4 * drawn, 0, Draw.alpha(0xFFFDF4, 0.9F * (1 - ended)));
		if (lit <= 0) {
			return;
		}
		int colour = s.entity.rite().vow == null ? 0xFFE9A8 : s.entity.rite().vow.colour;
		poses.translate(0, 0.02, 0);
		Draw.disc(poses, out, MagusRenderTypes.glow("chalk_circle"), 4, 0, Draw.alpha(colour, (0.5F + 0.5F * along) * lit));
		Draw.disc(poses, out, MagusRenderTypes.glow("mandala_dawn"), 2.6F * Draw.easeOut(along * 2), s.age * 0.8F, Draw.alpha(colour, 0.7F * lit));
		Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 5, 0, Draw.alpha(colour, 0.4F * lit));
		// Wide and faint outside, narrow and bright inside, and all of it leaning with the sun.
		for (int i = 0; i < 3; i++) {
			float r = (3.1F - i * 0.95F) * (0.5F + 0.5F * lit);
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), r, r * 1.25F, 26, s.age * (0.002F + 0.002F * i), 5 + i * 2, Draw.alpha(i == 2 ? 0xFFFFFF : colour, (0.1F + 0.1F * i) * lit * (0.5F + 0.5F * along)), Draw.alpha(0xFFFFFF, 0));
		}
	}
}
