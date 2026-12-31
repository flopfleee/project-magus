package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.ClashEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** One stream from each pair of hands, and a very unhappy ball of light where they meet. */
class ClashRenderer extends MagicRenderer<ClashEntity> {
	ClashRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<ClashEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		ClashEntity clash = s.entity;
		LivingEntity first = clash.getOwner();
		LivingEntity second = clash.getTarget();
		if (s.stage != ClashEntity.LOCKED || first == null || second == null) {
			return;
		}
		float power = Mth.lerp(s.partial, clash.powerOld, clash.power());
		Vec3 here = new Vec3(s.x, s.y, s.z);
		float heat = Mth.clamp(s.age / ClashEntity.LASTS, 0, 1);
		// It shivers more the longer it goes on.
		float shiver = 0.04F + 0.1F * heat;
		Vec3 meeting = clash.meeting(s.partial, power).subtract(here).add(Mth.sin(s.age * 3.1F) * shiver, Mth.sin(s.age * 4.3F + 1) * shiver, Mth.sin(s.age * 3.7F + 2) * shiver);
		int colour1 = clash.spell(true).colour;
		int colour2 = clash.spell(false).colour;
		stream(s, first, meeting, here, colour1, 1 + 0.5F * power, poses, out, camera, facing);
		stream(s, second, meeting, here, colour2, 1 - 0.5F * power, poses, out, camera, facing);

		float throb = 1 + 0.16F * Mth.sin(s.age * 2.1F) + 0.1F * Mth.sin(s.age * 5.3F);
		float size = (0.75F + 0.75F * heat) * throb * Draw.easeOutBack(s.age / 5);
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, meeting, 3.2F * size, 0, Draw.alpha(Draw.mix(colour1, colour2, 0.5F - 0.5F * power), 0.75F));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, meeting, 1.1F * size, 0, Draw.alpha(0xFFFFFF, 1));
		Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, meeting, 2.6F * size, s.age * 9, Draw.alpha(colour1, 0.9F));
		Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, meeting, 2.6F * size, -s.age * 9 + 45, Draw.alpha(colour2, 0.9F));
		Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, meeting, 1.6F * size + 1.2F * ((s.age * 0.13F) % 1), 0, Draw.alpha(0xFFFFFF, 0.7F * (1 - (s.age * 0.13F) % 1)));
		// Loose lightning, a different fork every other tick.
		long seed = clash.seed() + (long) (s.age / 2) * 31;
		for (int i = 0; i < 2 + (int) (3 * heat); i++) {
			net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(seed + i * 977L);
			Vec3 tip = meeting.add(random.triangle(0, 3.2), random.triangle(0.2, 2.4), random.triangle(0, 3.2));
			Draw.bolt(poses, out, meeting, tip, camera, 0.05F, 1, i % 2 == 0 ? colour1 : colour2, 0.85F, seed + i);
		}
	}

	private static void stream(State<ClashEntity> s, LivingEntity fighter, Vec3 meeting, Vec3 here, int colour, float strength, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		Vec3 from = ClashEntity.hands(fighter, s.partial).subtract(here);
		Vec3 way = meeting.subtract(from).normalize();
		boolean own = fighter == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		from = from.add(way.scale(own ? 1.0 : 0.75));
		float slim = own ? 0.4F : 1;
		float width = (0.75F + 0.4F * strength) * (1 + 0.12F * Mth.sin(s.age * 2.7F)) * Draw.easeOutBack(s.age / 4);
		int hot = Draw.mix(colour, 0xFFFFFF, 0.7F);
		List<Vec3> line = List.of(from, meeting);
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.62F * width * slim, 1.15F * width, Draw.alpha(colour, 0.6F), Draw.alpha(colour, 0.75F));
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.3F * width * slim, 0.55F * width, Draw.alpha(hot, 0.95F), Draw.alpha(hot, 1));
		Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), line, camera, 0.05F * width * slim, 0.1F * width, Draw.alpha(0xFFFFFF, 1), Draw.alpha(0xFFFFFF, 1));
		// Pulses running up it, faster for whoever is winning.
		Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = side.cross(way);
		double length = meeting.distanceTo(from);
		for (int k = 0; k < 2; k++) {
			List<Vec3> coil = new ArrayList<>();
			for (double d = 0; d <= length; d += 0.25) {
				double turn = d * 1.7 - s.age * (0.8 + 0.6 * strength) + k * Math.PI;
				double wide = 0.34 * width * Math.min(1, d / 1.5);
				coil.add(from.add(way.scale(d)).add(side.scale(Math.cos(turn) * wide)).add(up.scale(Math.sin(turn) * wide)));
			}
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), coil, camera, 0.05F, 0.07F, Draw.alpha(colour, 0.2F), Draw.alpha(hot, 0.9F));
		}
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, from, (own ? 0.25F : 0.8F) * width, 0, Draw.alpha(colour, 0.85F));
		if (!own) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, from, 0.6F * width, s.age * 8, Draw.alpha(0xFFFFFF, 0.8F));
		}
	}
}
