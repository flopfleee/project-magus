package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.ritual.RitualEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The imbuing ritual: a circle that draws itself, night closing in, four fires, and something fighting in the middle. */
class RitualRenderer extends MagicRenderer<RitualEntity> {
	RitualRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	/** How far through the binding it is, from 0 to 1. */
	static float binding(float age) {
		return Mth.clamp((age - RitualEntity.BINDING) / (RitualEntity.LENGTH - RitualEntity.BINDING), 0, 1);
	}

	@Override
	protected void draw(State<RitualEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		Spell spell = s.entity.spell();
		if (spell == null) {
			return;
		}
		int colour = spell.colour;
		float age = s.age;
		boolean over = s.stage != RitualEntity.RUNNING;
		float fade = over ? 1 - Mth.clamp(s.stageAge / 30, 0, 1) : 1;
		float drawn = Draw.easeOut(age / 55);
		float bound = over ? 1 : binding(age);
		float circle = (float) RitualEntity.CIRCLE;
		int taken = 0;
		for (int t : RitualEntity.TAKEN) {
			taken += age >= t ? 1 : 0;
		}

		poses.pushPose();
		poses.translate(0, 0.04, 0);
		// Night comes down over the stones.
		float night = Mth.clamp((age - 30) / 40, 0, 1) * fade;
		boolean inside = camera.length() < 12;
		Draw.dome(poses, out, MagusRenderTypes.haze("solid"), 12, 0, 1, Draw.alpha(0x0E0820, (inside ? 0.72F : 0.4F) * night), Draw.alpha(0x04020A, (inside ? 0.86F : 0.5F) * night));
		Draw.dome(poses, out, MagusRenderTypes.glow("night"), 11.8F, age * 0.0015F, 5, Draw.alpha(0xD8C8FF, 0.8F * night), Draw.alpha(0xFFFFFF, 0.9F * night));

		float spin = age * 0.35F + bound * bound * 260;
		disc(poses, out, "mandala_sanctum", circle * drawn, spin, colour, (0.45F + 0.13F * taken) * fade);
		disc(poses, out, "mandala_heart", circle * 0.62F * drawn, -spin * 1.6F, 0xE8DCFF, (0.3F + 0.12F * taken) * fade);
		disc(poses, out, "ring", circle * 1.07F * drawn, 0, 0xFFFFFF, 0.6F * fade);
		Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), circle * drawn, circle * drawn, 0.6F + 2.6F * bound, age * 0.01F, 10, Draw.alpha(colour, (0.2F + 0.1F * taken) * fade), Draw.alpha(colour, 0));
		poses.popPose();

		BlockPos middle = s.entity.blockPosition();
		Vec3 heart = new Vec3(0, 1.55 + 0.9 * bound, 0);
		for (int i = 0; i < 4; i++) {
			BlockPos at = RitualEntity.pedestal(middle, i).subtract(middle);
			Vec3 stone = new Vec3(at.getX(), 1.25, at.getZ());
			boolean gone = age >= RitualEntity.TAKEN[i];
			float lit = gone ? 1 : 0.35F * Mth.clamp((age - i * 9) / 20, 0, 1);
			float flicker = 0.85F + 0.15F * Mth.sin(age * 0.9F + i * 2);
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, stone, 0.9F * flicker, 0, Draw.alpha(colour, 0.7F * lit * fade));
			if (gone) {
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, stone, 0.7F * flicker, age * 5, Draw.alpha(0xFFFFFF, 0.8F * fade));
				List<Vec3> cord = new ArrayList<>();
				for (int k = 0; k <= 14; k++) {
					float q = k / 14F;
					cord.add(stone.lerp(heart, q).add(0, Math.sin(q * Math.PI) * 0.7 + 0.07 * Mth.sin(q * 17 - age * 0.7F + i), 0));
				}
				ribbon(poses, out, cord, camera, 0.11F, colour, 0.65F * fade);
				ribbon(poses, out, cord, camera, 0.035F, 0xFFFFFF, 0.9F * fade);
			}
		}
		if (over) {
			return;
		}

		// The spell itself, getting bigger and angrier as it is fed.
		float strain = 0;
		for (int lash : RitualEntity.LASHES) {
			float into = age - lash;
			if (into >= 0 && into < RitualEntity.LASH_TELL) {
				strain = into / RitualEntity.LASH_TELL;
			}
		}
		if (taken > 0) {
			float size = (0.25F + 0.17F * taken) * (1 + 0.1F * Mth.sin(age * 0.8F)) * (1 - 0.65F * bound) + 0.5F * strain;
			int mood = Draw.mix(colour, 0xFF2A3A, strain);
			Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, heart, size * 1.4F, 0, Draw.alpha(0x05020C, 0.55F));
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, heart, size * 2.4F, 0, Draw.alpha(mood, 0.8F));
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, heart, size * 1.9F, age * 7, Draw.alpha(0xFFFFFF, 0.8F));
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.translate(heart.x, heart.y, heart.z);
				poses.rotateDegrees(Axis.YP, age * (4 + i * 3) * (i % 2 == 0 ? 1 : -1));
				poses.rotateDegrees(Axis.XP, 50 * i + age * 2);
				disc(poses, out, "ring", size * (1.3F + i * 0.28F), 0, mood, 0.8F);
				poses.popPose();
			}
		}
		LivingEntity leader = s.entity.getOwner();
		if (strain > 0 && leader != null) {
			// It has picked someone: a thin line, thickening.
			Vec3 chest = leader.getPosition(s.partial).add(0, leader.getBbHeight() * 0.6, 0).subtract(s.x, s.y, s.z);
			List<Vec3> line = List.of(heart, chest);
			ribbon(poses, out, line, camera, 0.03F + 0.09F * strain, 0xFF3A4A, 0.35F + 0.6F * strain);
			Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, chest, 2.4F - 1.7F * strain, 0, Draw.alpha(0xFF3A4A, strain));
		}
		if (bound > 0) {
			// Forced down from above.
			poses.pushPose();
			poses.translate(0, 0.9, 0);
			float wide = 0.25F + 0.75F * bound;
			Draw.tube(poses, out, MagusRenderTypes.glow("streak"), wide, wide * 1.6F, 26, age * 0.05F, 3, Draw.alpha(0xFFFFFF, 0.65F * bound), Draw.alpha(colour, 0.35F * bound));
			Draw.tube(poses, out, MagusRenderTypes.glow("solid"), wide * 0.35F, wide * 0.5F, 26, 0, 1, Draw.alpha(0xFFFFFF, 0.7F * bound), Draw.alpha(colour, 0.2F * bound));
			for (int i = 0; i < 5; i++) {
				float k = 1 - (age * 0.035F + i * 0.2F) % 1;
				poses.pushPose();
				poses.translate(0, 9 * k, 0);
				disc(poses, out, i % 2 == 0 ? "mandala_soul" : "mandala_heart", (1.2F + 2.4F * k) * bound, age * (i % 2 == 0 ? 6 : -6), colour, 0.8F * (1 - k) * bound);
				poses.popPose();
			}
			poses.popPose();
		}
	}

	private static void disc(PoseStack poses, SubmitNodeCollector out, String texture, float radius, float spin, int rgb, float alpha) {
		Draw.disc(poses, out, MagusRenderTypes.glow(texture), radius, spin, Draw.alpha(rgb, Math.min(1, alpha)));
	}

	private static void ribbon(PoseStack poses, SubmitNodeCollector out, List<Vec3> points, Vec3 camera, float width, int rgb, float alpha) {
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), points, camera, width, width, Draw.alpha(rgb, alpha), Draw.alpha(rgb, alpha));
	}
}
