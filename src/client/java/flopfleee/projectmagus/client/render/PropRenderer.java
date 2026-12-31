package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.PropEntity;
import flopfleee.projectmagus.magic.Spell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draws what the object spells leave in the world. */
class PropRenderer extends MagicRenderer<PropEntity> {
	private final ItemStackRenderState coin = new ItemStackRenderState();

	PropRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<PropEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		Spell spell = s.entity.spell();
		if (spell == null) {
			return;
		}
		float fade = s.stage == PropEntity.ENDING ? 1 - Mth.clamp(s.stageAge / 9, 0, 1) : 1;
		LivingEntity wearer = spell == Spell.WINGS_OF_WAX ? s.entity.getOwner() : spell == Spell.TRUE_NAME ? s.entity.getTarget() : null;
		if (wearer != null) {
			Vec3 at = wearer.getPosition(s.partial).subtract(s.x, s.y, s.z);
			if (at.lengthSqr() < 36) {
				poses.translate(at.x, at.y, at.z);
				camera = camera.subtract(at);
			}
		}
		switch (spell) {
			case FIRE_EATER -> beam(s, poses, out, camera, facing);
			case SALT_CIRCLE -> salt(s, poses, out, fade);
			case LAST_CANDLE -> candle(s, poses, out, facing, fade);
			case WINGS_OF_WAX -> wings(s, wearer, poses, out, fade);
			case BAD_PENNY -> penny(s, poses, out, camera, facing, fade);
			case TRUE_NAME -> name(s, wearer, poses, out, facing, fade);
			default -> {
			}
		}
	}

	private static void beam(State<PropEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		PropEntity beam = s.entity;
		float gone = s.stage == PropEntity.LIVE ? 0 : Mth.clamp(s.stageAge / 5, 0, 1);
		if (gone >= 1 || s.stage == PropEntity.ENDING || s.age < 0.5F) {
			return;
		}
		boolean soul = beam.isSoul();
		int hot = soul ? 0xD8F6FF : 0xFFE9A0;
		int rim = soul ? 0x1E6CFF : 0xFF1E08;
		int body = soul ? 0x3AB4FF : 0xFF5A14;
		Vec3 here = new Vec3(s.x, s.y, s.z);
		Vec3 end = (beam.endOld == null ? beam.end() : beam.endOld.lerp(beam.end(), s.partial)).subtract(here);
		Vec3 start = Vec3.ZERO;
		float mouth = 1;
		if (beam.getOwner() == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			start = end.normalize().scale(0.6).add(0, -0.3, 0); // or it would be all you could see
			mouth = 0.22F;
		}
		float flicker = 1 + 0.12F * Mth.sin(s.age * 2.7F) + 0.07F * Mth.sin(s.age * 6.1F);
		float open = Draw.easeOutBack(s.age / 4) * (1 - gone);
		float width = open * flicker;
		List<Vec3> line = List.of(start, end);
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.8F * width * Math.max(0.3F, mouth), 1.1F * width, Draw.alpha(rim, 0.55F), Draw.alpha(rim, 0.45F));
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.4F * width * Math.max(0.3F, mouth), 0.52F * width, Draw.alpha(body, 0.95F), Draw.alpha(body, 0.9F));
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, camera, 0.2F * width * Math.max(0.3F, mouth), 0.25F * width, Draw.alpha(hot, 1), Draw.alpha(hot, 1));
		Draw.ribbon(poses, out, MagusRenderTypes.glow("solid"), line, camera, 0.07F * width, 0.09F * width, Draw.alpha(0xFFFFFF, 1), Draw.alpha(0xFFFFFF, 1));
		// Two threads wound round it, running outwards.
		double length = end.length();
		Vec3 way = end.normalize();
		Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = side.cross(way);
		for (int k = 0; k < 2; k++) {
			List<Vec3> coil = new ArrayList<>();
			for (double d = 0.6; d < Math.min(length, 30); d += 0.2) {
				double turn = d * 1.5 - s.age * 1.3 + k * Math.PI;
				double wide = 0.42 * width * Math.min(1, d / 2);
				coil.add(way.scale(d).add(side.scale(Math.cos(turn) * wide * 0.8)).add(up.scale(Math.sin(turn) * wide * 0.8)));
			}
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), coil, camera, 0.045F, 0.04F, Draw.alpha(hot, 0.9F * (1 - gone)), Draw.alpha(rim, 0));
		}
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, start.add(way.scale(0.15)), 1.1F * width * mouth, 0, Draw.alpha(body, 0.8F));
		Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, start.add(way.scale(0.2)), 1.25F * width * mouth, s.age * 11, Draw.alpha(0xFFFFFF, 0.9F));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, end, 3.2F * width, 0, Draw.alpha(rim, 0.8F));
	}

	private static void salt(State<PropEntity> s, PoseStack poses, SubmitNodeCollector out, float fade) {
		float drawn = Draw.easeOut(s.age / 7);
		float left = Mth.clamp(s.entity.power() / PropEntity.SALT, 0, 1);
		float radius = (float) PropEntity.SALT_RADIUS * 1.09F;
		poses.translate(0, 0.025, 0);
		Draw.disc(poses, out, MagusRenderTypes.haze("salt"), radius * drawn, 0, Draw.alpha(0xFFFFFF, (0.45F + 0.55F * left) * fade));
		Draw.disc(poses, out, MagusRenderTypes.glow("mandala_mirror"), radius * 0.86F * drawn, s.age * 0.4F, Draw.alpha(0xAEB8FF, 0.22F * fade));
		Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), (float) PropEntity.SALT_RADIUS * drawn, (float) PropEntity.SALT_RADIUS * drawn, 1.5F + 0.12F * Mth.sin(s.age * 0.15F), s.age * 0.004F, 12, Draw.alpha(0xD8DCFF, 0.34F * left * fade), Draw.alpha(0xAEB8FF, 0));
	}

	private static void candle(State<PropEntity> s, PoseStack poses, SubmitNodeCollector out, Quaternionf facing, float fade) {
		float left = Mth.clamp(s.entity.power() / PropEntity.WAX, 0, 1);
		float height = (0.08F + 0.75F * left) * Draw.easeOutBack(s.age / 6);
		boolean lit = s.stage == PropEntity.LIVE;
		int shade = Draw.alpha(0xCDB890, fade);
		int bright = Draw.alpha(lit ? 0xFFF3D2 : 0xD8CCB0, fade);
		// A stub that has run: wider at the foot, with a pool round it.
		Draw.disc(poses, out, MagusRenderTypes.haze("blot"), 0.42F + 0.3F * (1 - left), s.entity.seed() % 360, Draw.alpha(0xE8D8B0, fade));
		poses.translate(0, 0.02, 0);
		Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 0.17F, 0.125F, height, 0, 1, shade, bright);
		Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 0.2F, 0.15F, height * 0.3F, 0.5F, 1, shade, bright);
		poses.translate(0, height, 0);
		Draw.disc(poses, out, MagusRenderTypes.haze("orb"), 0.15F, 0, bright);
		Draw.tube(poses, out, MagusRenderTypes.haze("solid"), 0.014F, 0.01F, 0.09F, 0, 1, Draw.alpha(0x201814, fade), Draw.alpha(0x201814, fade));
		if (!lit) {
			return;
		}
		float flicker = 1 + 0.14F * Mth.sin(s.age * 0.9F) + 0.08F * Mth.sin(s.age * 2.3F);
		Vec3 flame = new Vec3(0, 0.2, 0);
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, flame, 1.7F * flicker, 0, Draw.alpha(0xFF9A3A, 0.4F * fade));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, flame, 0.42F * flicker, 0, Draw.alpha(0xFFC860, fade));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, flame.add(0, 0.05 * flicker, 0), 0.2F * flicker, 0, Draw.alpha(0xFFFFFF, fade));
	}

	private static void wings(State<PropEntity> s, LivingEntity wearer, PoseStack poses, SubmitNodeCollector out, float fade) {
		if (wearer == null || wearer == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			return;
		}
		float t = s.age;
		float beat = t < 14 ? Mth.sin(t * 0.7F) * 42 : Mth.sin(t * 0.42F) * 20;
		float soft = Mth.clamp((t - PropEntity.FLIGHT + 25) / 25, 0, 1); // they droop as they go
		poses.translate(0, 1.15, 0);
		poses.rotateDegrees(Axis.YP, 180 - Mth.rotLerp(s.partial, wearer.yBodyRotO, wearer.yBodyRot));
		float open = Draw.easeOutBack(t / 7);
		for (int side : new int[] {-1, 1}) {
			for (int layer = 0; layer < 2; layer++) {
				poses.pushPose();
				poses.translate(side * 0.1, 0, 0.24 + layer * 0.03);
				poses.rotateDegrees(Axis.YP, side * (14 + layer * 9));
				poses.rotateDegrees(Axis.ZP, side * (beat + 6 - 30 * soft));
				float size = (1.35F - layer * 0.35F) * open;
				poses.scale(side, 1, 1);
				poses.translate(size, size * 0.72, 0);
				Draw.panel(poses, out, MagusRenderTypes.haze("feather_wing"), size, size, 0, Draw.alpha(layer == 0 ? 0xFFFFFF : 0xFFE9C0, fade));
				poses.popPose();
			}
		}
	}

	private void penny(State<PropEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float fade) {
		List<Vec3> trail = new ArrayList<>(List.of(Vec3.ZERO));
		Vec3 here = new Vec3(s.x, s.y, s.z);
		for (Vec3 old : s.entity.trail) {
			if (old.distanceToSqr(here) > 0.05) {
				trail.add(old.subtract(here));
			}
		}
		float heat = s.entity.power() / PropEntity.BOUNCES;
		int colour = Draw.mix(0xFFC040, 0xFF4A20, heat);
		Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), trail, camera, 0.22F + 0.2F * heat, 0.03F, Draw.alpha(colour, 0.9F * fade), Draw.alpha(colour, 0));
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.6F + 0.5F * heat, 0, Draw.alpha(colour, 0.7F * fade));
		if (s.stage != PropEntity.LIVE) {
			return;
		}
		poses.pushPose();
		poses.rotate(facing);
		poses.rotateDegrees(Axis.YP, s.age * 47);
		poses.scale(1.1F, 1.1F, 1.1F);
		poses.translate(0, -0.12, 0);
		Minecraft.getInstance().getItemModelResolver().updateForNonLiving(coin, new ItemStack(Items.GOLD_NUGGET), ItemDisplayContext.GROUND, s.entity);
		coin.submit(poses, out, Draw.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		poses.popPose();
	}

	/** Their name, written over them, with the letters coming down one at a time like nails. */
	private static void name(State<PropEntity> s, LivingEntity held, PoseStack poses, SubmitNodeCollector out, Quaternionf facing, float fade) {
		if (held == null) {
			return;
		}
		float t = s.age;
		Draw.disc(poses, out, MagusRenderTypes.glow("mandala_dawn"), 1.7F * Draw.easeOutBack(t / 6), t * 2, Draw.alpha(0xE8B84A, 0.7F * fade));
		for (int i = 0; i < 2; i++) {
			poses.pushPose();
			poses.translate(0, 0.45 + i * 0.45, 0);
			float pull = 2.2F - 1.55F * Draw.easeOut(t / 7);
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), pull, t * (i == 0 ? 5 : -5), Draw.alpha(0xFFE6A0, 0.55F * fade));
			poses.popPose();
		}
		String name = held.getName().getString();
		Font font = Minecraft.getInstance().font;
		float scale = Math.min(0.055F, 3.2F / Math.max(1, font.width(name)));
		poses.pushPose();
		poses.translate(0, held.getBbHeight() + 0.75, 0);
		poses.rotate(facing);
		poses.scale(scale, -scale, scale);
		float x = -font.width(name) / 2F;
		for (int i = 0; i < name.length(); i++) {
			String letter = name.substring(i, i + 1);
			float in = Mth.clamp((t - i * 0.6F) / 3, 0, 1);
			if (in > 0) {
				poses.pushPose();
				poses.translate(0, -26 * (1 - in * in), 0);
				out.submitText(poses, x, 0, Component.literal(letter).getVisualOrderText(), false, Font.DisplayMode.NORMAL, Draw.FULL_BRIGHT, Draw.alpha(Draw.mix(0xFFFFFF, 0xFFD070, in), Math.max(0.05F, in * fade)), 0, Draw.alpha(0x5A2A08, 1));
				poses.popPose();
			}
			x += font.width(letter);
		}
		poses.popPose();
	}
}
