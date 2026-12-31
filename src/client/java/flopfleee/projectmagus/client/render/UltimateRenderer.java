package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.UltimateEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What a school's ultimate looks like while it lasts. The mage's own body is up to {@link RobeLayer}. */
class UltimateRenderer extends MagicRenderer<UltimateEntity> {
	UltimateRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<UltimateEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		UltimateEntity ultimate = s.entity;
		if (ultimate.card() > 0) {
			thrown(s, poses, out, camera);
			return;
		}
		LivingEntity owner = ultimate.getOwner();
		float open = s.stage == UltimateEntity.LIVE ? Draw.easeOutBack(s.age / 9) : 1 - Draw.easeOut(s.stageAge / 13);
		if (owner != null && ultimate.spell() != flopfleee.projectmagus.magic.Spell.LIGHTS_OUT) {
			// Stuck to them rather than a tick or two behind.
			Vec3 to = owner.getPosition(s.partial).subtract(s.x, s.y, s.z);
			poses.translate(to.x, to.y, to.z);
			camera = camera.subtract(to);
		}
		boolean own = owner == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		switch (ultimate.spell()) {
			case LIVING_FLAME -> {
				float flicker = 1 + 0.12F * Mth.sin(s.age * 1.7F) + 0.08F * Mth.sin(s.age * 3.9F);
				if (!own) {
					Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 1.1, 0), 2.7F * open * flicker, 0, Draw.alpha(ultimate.spell().colour, 0.55F));
				}
				poses.translate(0, 0.06, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 3.2F * open * flicker, 0, Draw.alpha(0xFF5A14, 0.6F));
				Draw.disc(poses, out, MagusRenderTypes.glow("mandala_dawn"), 1.9F * open, s.age * 3, Draw.alpha(0xFFB050, 0.8F));
			}
			case LIGHTS_OUT -> {
				float radius = (float) UltimateEntity.DARK_RADIUS * Mth.clamp(open, 0, 1);
				boolean inside = camera.length() < radius;
				boolean mine = owner == Minecraft.getInstance().player;
				// Whoever did it can still see. That's rather the point.
				float thick = !inside ? 0.95F : mine ? 0.55F : 0.93F;
				Draw.dome(poses, out, MagusRenderTypes.haze("solid"), radius, 0, 1, Draw.alpha(0x05030A, thick), Draw.alpha(0x0A0612, thick));
				poses.translate(0, 0.05, 0);
				if (inside) {
					Draw.disc(poses, out, MagusRenderTypes.haze("glow"), radius * 1.6F, 0, Draw.alpha(0x05030A, 0.92F));
				}
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.12F, 0, Draw.alpha(ultimate.spell().colour, 0.55F));
				if (!inside) {
					for (int i = 0; i < 3; i++) {
						Draw.dome(poses, out, MagusRenderTypes.glow("night"), radius * (1.004F + i * 0.004F), s.age * (0.006F + i * 0.004F) * (i == 1 ? -1 : 1), 3 + i, Draw.alpha(ultimate.spell().colour, 0.22F), Draw.alpha(0x3A2A80, 0.1F));
					}
				}
			}
			case STOLEN_HOUR -> {
				float fade = Mth.clamp(open, 0, 1);
				float radius = (float) UltimateEntity.HOUR_RADIUS * open;
				int gold = ultimate.spell().colour;
				poses.pushPose();
				poses.translate(0, 0.06, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), radius, 0, Draw.alpha(gold, 0.5F * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.05F, 0, Draw.alpha(gold, 0.45F * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("clock_hand"), radius * 0.62F, s.age * 4, Draw.alpha(0xFFF0C0, 0.6F * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("clock_hand"), radius * 0.4F, s.age * 0.34F, Draw.alpha(0xFFF0C0, 0.7F * fade));
				poses.popPose();
				if (!own && owner != null) {
					// One standing up behind their shoulders, running backwards much too fast.
					poses.pushPose();
					poses.rotate(new Quaternionf().rotationY(-owner.getPreciseBodyRotation(s.partial) * Mth.DEG_TO_RAD));
					poses.translate(0, 1.5, -0.75);
					Draw.panel(poses, out, MagusRenderTypes.glow("mandala_clock"), 1.7F * open, 1.7F * open, 0, Draw.alpha(gold, 0.95F * fade));
					Draw.panel(poses, out, MagusRenderTypes.glow("clock_hand"), 1.25F * open, 1.25F * open, s.age * 31, Draw.alpha(0xFFFFFF, 0.95F * fade));
					Draw.panel(poses, out, MagusRenderTypes.glow("clock_hand"), 0.8F * open, 0.8F * open, s.age * 5.5F, Draw.alpha(0xFFF0C0, fade));
					poses.popPose();
				}
			}
			case FULL_DECK -> {
				if (s.stage != UltimateEntity.LIVE) {
					return;
				}
				int left = (int) ultimate.power();
				for (int which = 1; which <= left; which++) {
					// They come up off the pack one after another.
					float up = Draw.easeOutBack((s.age - which * 0.35F) / 7);
					if (up <= 0) {
						continue;
					}
					double angle = which * 2.4 + s.age * 0.12;
					double wide = 1.5 * up;
					poses.pushPose();
					poses.translate(Math.cos(angle) * wide, 1.2 + 0.28 * Math.sin(which * 1.9 + s.age * 0.13), Math.sin(angle) * wide);
					card(poses, out, new Quaternionf().rotationY((float) (Mth.HALF_PI - angle)).rotateZ(0.25F * Mth.sin(which * 2.3F + s.age * 0.1F)), 0.17F * Math.min(1, up), camera.subtract(Math.cos(angle) * wide, 1.2, Math.sin(angle) * wide));
					poses.popPose();
				}
				poses.translate(0, 0.05, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 1.9F * open, 0, Draw.alpha(ultimate.spell().colour, 0.5F));
			}
			default -> {
			}
		}
	}

	/** One playing card, the right way round for whoever is looking. */
	private static void card(PoseStack poses, SubmitNodeCollector out, Quaternionf turn, float half, Vec3 camera) {
		Vector3f front = turn.transform(new Vector3f(0, 0, 1));
		boolean face = front.dot((float) camera.x, (float) camera.y, (float) camera.z) > 0;
		poses.pushPose();
		poses.rotate(turn);
		Draw.panel(poses, out, MagusRenderTypes.haze(face ? "card" : "card_back"), half, half * 4 / 3, 0, 0xFFFFFFFF);
		poses.popPose();
	}

	private static void thrown(State<UltimateEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera) {
		if (s.stage != UltimateEntity.LIVE) {
			return;
		}
		Vec3 here = new Vec3(s.x, s.y, s.z);
		List<Vec3> trail = new ArrayList<>();
		trail.add(Vec3.ZERO);
		for (Vec3 old : s.entity.trail) {
			if (old.distanceToSqr(here) > 0.05) {
				trail.add(old.subtract(here));
			}
		}
		if (trail.size() > 1) {
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), trail, camera, 0.2F, 0.02F, Draw.alpha(s.entity.spell().colour, 0.75F), Draw.alpha(s.entity.spell().colour, 0));
		}
		// Thrown flat and spinning, as cards are.
		card(poses, out, new Quaternionf().rotationY(s.age * 1.1F).rotateX(1.15F).rotateZ(s.age * 0.9F), 0.22F, camera);
	}
}
