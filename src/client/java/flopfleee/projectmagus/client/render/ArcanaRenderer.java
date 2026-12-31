package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.ConjuredEntity;
import flopfleee.projectmagus.magic.Spell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draws everything conjured by the second half of the spellbook. One method each, in the order the spells appear. */
class ArcanaRenderer extends MagicRenderer<ConjuredEntity> {
	private static final Identifier BLADE = ProjectMagus.id("textures/entity/blade.png");
	private static final Identifier HOUND = ProjectMagus.id("textures/entity/hound.png");
	private static final Identifier HOUND_GLOW = ProjectMagus.id("textures/entity/hound_glow.png");
	private static final Identifier STATUE = ProjectMagus.id("textures/entity/statue.png");

	ArcanaRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	/** Everything a drawing method needs, so they don't each take nine arguments. */
	private record Canvas(State<ConjuredEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing, float fade, int colour) {
		void sprite(String texture, Vec3 at, float radius, float spin, int rgb, float alpha) {
			Draw.sprite(poses, out, MagusRenderTypes.glow(texture), facing, at, radius, spin, Draw.alpha(rgb, alpha * fade));
		}

		void disc(String texture, float radius, float spin, int rgb, float alpha) {
			Draw.disc(poses, out, MagusRenderTypes.glow(texture), radius, spin, Draw.alpha(rgb, alpha * fade));
		}

		void line(List<Vec3> points, float width, int rgb, float alpha) {
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), points, camera, width, width, Draw.alpha(rgb, alpha * fade), Draw.alpha(rgb, alpha * fade));
		}
	}

	@Override
	protected void draw(State<ConjuredEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		Spell spell = s.entity.spell();
		if (spell == null) {
			return;
		}
		float fade = s.stage == ConjuredEntity.ENDING ? 1 - Mth.clamp(s.stageAge / 9, 0, 1) : Mth.clamp(s.age / 4, 0, 1);
		// Things worn by someone are drawn where that person appears to be, not where the server last said they were.
		LivingEntity wearer = switch (spell) {
			case ORBIT_WARDS, STONE_FORM, SHADOW_SWIM -> s.entity.getOwner();
			case ECHO_OF_PAIN, SYMPATHY, PUPPET_STRINGS -> s.entity.getTarget();
			case DAMOCLES -> s.stage == ConjuredEntity.WARNING ? s.entity.getTarget() : null;
			default -> null;
		};
		if (wearer != null) {
			Vec3 at = wearer.getPosition(s.partial).subtract(s.x, s.y, s.z);
			if (at.lengthSqr() < 36) {
				poses.translate(at.x, spell == Spell.DAMOCLES ? 0 : at.y, at.z);
				camera = camera.subtract(at.x, spell == Spell.DAMOCLES ? 0 : at.y, at.z);
			}
		}
		Canvas c = new Canvas(s, poses, out, camera, facing, fade, spell.colour);
		switch (spell) {
			case MOON_CHAKRAM -> chakram(c);
			case TIDEBREAKER -> tide(c);
			case WILL_O_WISPS -> wisp(c);
			case STONE_FORM -> statue(c);
			case ORBIT_WARDS -> wards(c);
			case GOLDEN_THREAD -> thread(c);
			case THORN_CIRCLE -> thorns(c);
			case DAMOCLES -> sword(c);
			case SHADOW_SWIM -> shadow(c);
			case ECHO_OF_PAIN -> echo(c);
			case SYMPATHY -> hearts(c);
			case UPSIDE_DOWN -> flip(c);
			case PUPPET_STRINGS -> strings(c);
			case SANCTUARY -> truce(c);
			case SHADOW_HOUNDS -> hound(c);
			case DOORWAYS -> doorway(c);
			case STARFALL -> stars(c);
			case INNER_SANCTUM -> sanctum(c);
			default -> {
			}
		}
	}

	private static List<Vec3> trail(State<ConjuredEntity> s) {
		List<Vec3> trail = new ArrayList<>(List.of(Vec3.ZERO));
		Vec3 here = new Vec3(s.x, s.y, s.z);
		for (Vec3 old : s.entity.trail) {
			if (old.distanceToSqr(here) > 0.05) {
				trail.add(old.subtract(here));
			}
		}
		return trail;
	}

	private static void chakram(Canvas c) {
		Draw.ribbon(c.poses, c.out, MagusRenderTypes.glow("streak"), trail(c.s), c.camera, 0.5F, 0.05F, Draw.alpha(0x8AA8FF, 0.45F * c.fade), Draw.alpha(0x6A5CFF, 0));
		c.sprite("glow", Vec3.ZERO, 1.5F, 0, 0x9CB8FF, 0.45F);
		c.poses.rotateDegrees(Axis.YP, -c.s.entity.getYRot(c.s.partial));
		c.poses.rotateDegrees(Axis.ZP, c.s.stage == ConjuredEntity.LIVE ? -14 : 14);
		for (int i = 0; i < 3; i++) { // blurred by its own speed
			c.disc("chakram", 0.95F, c.s.age * 46 - i * 13, i == 0 ? 0xF4F8FF : c.colour, i == 0 ? 1 : 0.35F);
		}
		c.disc("ring", 1.0F, 0, c.colour, 0.6F);
	}

	private static void tide(Canvas c) {
		c.poses.translate(0, 0.02, 0);
		c.poses.rotateDegrees(Axis.YP, -c.s.entity.getYRot(c.s.partial));
		float rise = Draw.easeOutBack(c.s.age / 6) * (0.4F + 0.6F * c.fade);
		// Sheets of water stacked back to front, each a little lower and further behind.
		for (int i = 4; i >= 0; i--) {
			float height = (0.95F - i * 0.13F) * rise;
			float roll = Mth.sin(c.s.age * 0.5F + i * 1.1F) * 0.05F;
			c.poses.pushPose();
			c.poses.translate(0.12F * Mth.sin(c.s.age * 0.3F + i * 2), height * 0.62F + roll, -i * 0.42F + 0.2F);
			c.poses.rotateDegrees(Axis.XP, 24 + i * 5);
			Draw.panel(c.poses, c.out, MagusRenderTypes.haze("wave"), 2.75F, height * 0.8F, 0, Draw.alpha(Draw.mix(0x2F8CE8, 0x0C3F86, i * 0.24F), 0.72F * c.fade));
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow("wave"), 2.75F, height * 0.8F, 0, Draw.alpha(i == 0 ? 0xBFE6FF : c.colour, (i == 0 ? 0.6F : 0.22F) * c.fade));
			c.poses.popPose();
		}
	}

	private static void wisp(Canvas c) {
		boolean awake = c.s.stage == ConjuredEntity.LIVE;
		float phase = c.s.entity.seed() % 40;
		Vec3 at = new Vec3(0.12 * Mth.sin(c.s.age * 0.13F + phase), 0.35 + 0.14 * Mth.sin(c.s.age * 0.17F + phase * 2), 0.12 * Mth.cos(c.s.age * 0.11F + phase));
		float beat = awake ? 0.8F + 0.2F * Mth.sin(c.s.age * 0.5F + phase) : 0.35F;
		c.sprite("glow", at, 0.85F * beat + 0.2F, 0, c.colour, 0.75F * beat);
		c.sprite("orb", at, 0.13F, 0, 0xFFFFFF, 0.9F * beat);
		if (awake) {
			c.sprite("star", at, 0.55F, c.s.age * 4, 0xE8FFF6, 0.7F * beat);
			// How near is too near.
			c.poses.translate(0, -0.52, 0);
			c.disc("ring", 1.85F, 0, c.colour, 0.22F * beat);
		}
	}

	private static void statue(Canvas c) {
		Minecraft minecraft = Minecraft.getInstance();
		if (c.s.entity.getOwner() == minecraft.player && minecraft.options.getCameraType().isFirstPerson() || c.s.stage == ConjuredEntity.ENDING) {
			return;
		}
		LivingEntity owner = c.s.entity.getOwner();
		c.poses.pushPose();
		c.poses.rotateDegrees(Axis.YP, 180 - (owner == null ? c.s.entity.getYRot(c.s.partial) : owner.yBodyRot));
		float squash = 1 + 0.16F * (1 - Draw.easeOutBack(c.s.age / 5));
		float size = 0.97F * (owner instanceof flopfleee.projectmagus.magic.Titan ? 6.5F : 1);
		c.poses.scale(-size * squash, -size / squash, size * squash);
		Draw.model(c.poses, c.out, "statue", RenderTypes.entityCutout(STATUE), c.s.lightCoords, 0xFFFFFFFF, m -> {
		});
		c.poses.popPose();
		c.poses.translate(0, 0.05, 0);
		c.disc("cracks", 1.5F, 20, c.colour, 0.5F * (1 - Mth.clamp(c.s.age / 14, 0, 1)));
	}

	private static void wards(Canvas c) {
		int left = Math.round(c.s.entity.power());
		for (int i = 0; i < Math.max(left, c.s.stage == ConjuredEntity.ENDING ? 1 : 0); i++) {
			float angle = c.s.age * 0.13F + i * Mth.TWO_PI / Math.max(1, left);
			c.poses.pushPose();
			c.poses.translate(Mth.sin(angle) * 1.05, 0.95 + 0.12 * Mth.sin(c.s.age * 0.16F + i * 2), Mth.cos(angle) * 1.05);
			c.poses.rotateDegrees(Axis.YP, angle * Mth.RAD_TO_DEG);
			c.poses.rotateDegrees(Axis.XP, -8);
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow("mandala_aegis"), 0.42F, 0.42F, c.s.age * 3, Draw.alpha(c.colour, c.fade));
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow("orb"), 0.4F, 0.4F, 0, Draw.alpha(c.colour, 0.2F * c.fade));
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow("ring"), 0.46F, 0.46F, 0, Draw.alpha(0xFFE9BE, 0.8F * c.fade));
			c.poses.popPose();
		}
	}

	/** Where a mage's casting hand roughly is, relative to the canvas. */
	private static Vec3 hand(Canvas c, LivingEntity mage) {
		Vec3 side = Vec3.directionFromRotation(0, mage.getYRot() + 90);
		Vec3 ahead = Vec3.directionFromRotation(0, mage.getYRot());
		Vec3 origin = c.camera.reverse().add(Minecraft.getInstance().gameRenderer.mainCamera().position());
		return mage.getPosition(c.s.partial).add(0, mage.getBbHeight() * 0.72, 0).add(side.scale(0.35)).add(ahead.scale(0.35)).subtract(origin);
	}

	/** A line that hangs slightly and hums. */
	private static List<Vec3> slack(Vec3 from, Vec3 to, double sag, double hum, float age) {
		List<Vec3> points = new ArrayList<>();
		for (int i = 0; i <= 14; i++) {
			double k = i / 14.0;
			points.add(from.lerp(to, k).add(0, -Math.sin(k * Math.PI) * sag + Math.sin(k * 14 - age * 1.7) * hum * Math.sin(k * Math.PI), 0));
		}
		return points;
	}

	private static void thread(Canvas c) {
		LivingEntity owner = c.s.entity.getOwner();
		c.sprite("star", Vec3.ZERO, 0.8F, c.s.age * 12, 0xFFF2C0, 1);
		c.sprite("glow", Vec3.ZERO, 0.6F, 0, c.colour, 0.7F);
		if (owner != null) {
			List<Vec3> line = slack(hand(c, owner), Vec3.ZERO, 0, 0.05, c.s.age);
			c.line(line, 0.13F, c.colour, 0.55F);
			c.line(line, 0.035F, 0xFFFBE0, 1);
		}
	}

	private static void thorns(Canvas c) {
		float radius = (float) ConjuredEntity.THORN_RADIUS;
		c.poses.translate(0, 0.04, 0);
		float grow = c.s.stage == ConjuredEntity.WARNING ? 0.12F * Mth.clamp(c.s.age / 12, 0, 1) : c.s.stage == ConjuredEntity.LIVE ? Draw.easeOutBack(c.s.stageAge / 6) : c.fade;
		c.disc("ring", radius * 1.1F, 0, c.colour, c.s.stage == ConjuredEntity.WARNING ? 0.9F : 0.4F);
		for (int i = 0; i < 3; i++) {
			float wide = radius + (i - 1) * 0.3F;
			int rgb = i == 1 ? 0x3E6B2A : 0x2A4A22;
			Draw.tube(c.poses, c.out, MagusRenderTypes.haze("briar"), wide + 0.12F, wide - 0.1F, (1.45F - i * 0.2F) * grow, i * 0.7F, 6 + i, Draw.alpha(0x1C3018, c.fade), Draw.alpha(rgb, c.fade));
		}
		Draw.tube(c.poses, c.out, MagusRenderTypes.glow("briar"), radius + 0.05F, radius - 0.05F, 1.3F * grow, 0.7F, 7, Draw.alpha(0x9BE85C, 0.1F * c.fade), Draw.alpha(0xD8FF9A, 0.55F * c.fade));
	}

	private static void sword(Canvas c) {
		boolean falling = c.s.stage != ConjuredEntity.WARNING;
		float drop = falling ? Mth.clamp(c.s.stageAge / ConjuredEntity.SWORD_FALL, 0, 1) : 0;
		if (c.s.stage == ConjuredEntity.ENDING) {
			drop = 1;
		}
		float height = Mth.lerp(drop * drop, 4.3F, 1.15F);
		c.poses.pushPose();
		c.poses.translate(0, 0.06, 0);
		c.disc("ring", 1.45F, 0, falling ? 0xFFFFFF : c.colour, 0.85F);
		c.disc("clock_hand", 1.2F, -360 * Mth.clamp(c.s.stageAge / 40, 0, 1), c.colour, falling ? 0 : 0.7F);
		c.poses.popPose();
		c.poses.translate(0, height, 0);
		float sway = falling ? 0 : Mth.sin(c.s.age * 0.16F) * 6;
		if (!falling) {
			c.line(List.of(new Vec3(0, 1.0, 0), new Vec3(0, 4.5, 0)), 0.015F, 0xFFFFFF, 0.8F); // one hair
		}
		c.sprite("glow", Vec3.ZERO, 1.5F, 0, 0x9CA8FF, 0.35F);
		if (drop > 0 && c.s.stage == ConjuredEntity.LIVE) {
			c.line(List.of(Vec3.ZERO, new Vec3(0, 2.8, 0)), 0.3F, c.colour, 0.6F);
		}
		c.poses.pushPose();
		c.poses.rotateDegrees(Axis.ZP, sway);
		c.poses.rotateDegrees(Axis.YP, c.s.age * (falling ? 0 : 2));
		c.poses.rotateDegrees(Axis.XP, 90);
		c.poses.scale(1.5F, 1.5F, 1.5F);
		Draw.model(c.poses, c.out, "blade", RenderTypes.entityTranslucentEmissive(BLADE), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, c.fade), m -> {
		});
		c.poses.popPose();
	}

	private static void shadow(Canvas c) {
		if (c.s.stage == ConjuredEntity.ENDING) {
			return;
		}
		LivingEntity owner = c.s.entity.getOwner();
		c.poses.translate(0, 0.03, 0);
		c.poses.rotateDegrees(Axis.YP, -(owner == null ? c.s.entity.getYRot(c.s.partial) : owner.getYRot()));
		for (int i = 0; i < 3; i++) {
			c.poses.translate(0, 0.012, 0);
			Draw.disc(c.poses, c.out, MagusRenderTypes.haze("shade"), 1.35F - i * 0.25F + 0.08F * Mth.sin(c.s.age * 0.7F + i), c.s.age * (i % 2 == 0 ? 9 : -7), Draw.alpha(i == 2 ? 0x000000 : 0x120C24, 0.85F * c.fade));
		}
		c.disc("ring", 1.25F, 0, c.colour, 0.28F);
		for (int side : new int[] {-1, 1}) {
			c.poses.pushPose();
			c.poses.translate(side * 0.2, 0.03, 0.3);
			c.poses.scale(1, 1, 1.7F);
			c.disc("orb", 0.085F, 0, 0xD8CCFF, 1);
			c.disc("glow", 0.3F, 0, c.colour, 0.8F);
			c.poses.popPose();
		}
	}

	private static void echo(Canvas c) {
		float left = 1 - Mth.clamp(c.s.age / 70, 0, 1);
		c.poses.translate(0, 0.95, 0);
		for (int i = 0; i < 3; i++) {
			float at = 0.35F + left * (0.9F + i * 0.35F);
			c.poses.pushPose();
			c.poses.rotateDegrees(Axis.YP, c.s.age * (3 + i * 2));
			c.poses.rotateDegrees(Axis.ZP, 14 * (i - 1));
			c.disc(i == 1 ? "mandala_heart" : "ring", at, 0, c.colour, 0.75F - i * 0.15F);
			c.poses.popPose();
		}
		float beat = Mth.square(Math.max(0, Mth.sin(c.s.age * (0.3F + 0.5F * (1 - left)))));
		c.sprite("glow", Vec3.ZERO, 0.9F + 0.3F * beat, 0, c.colour, 0.25F + 0.4F * beat);
	}

	private static void hearts(Canvas c) {
		Vec3 heart = new Vec3(0, 1.15, 0);
		float beat = Mth.square(Math.max(0, Mth.sin(c.s.age * 0.32F)));
		LivingEntity owner = c.s.entity.getOwner();
		if (owner != null) {
			Vec3 origin = c.camera.reverse().add(Minecraft.getInstance().gameRenderer.mainCamera().position());
			Vec3 other = owner.getPosition(c.s.partial).add(0, 1.15, 0).subtract(origin);
			for (int i = 0; i < 3; i++) {
				double twist = c.s.age * 0.12 + i * 2.1;
				List<Vec3> line = new ArrayList<>();
				for (int k = 0; k <= 16; k++) {
					double t = k / 16.0;
					double out = Math.sin(t * Math.PI) * 0.22;
					line.add(heart.lerp(other, t).add(Math.cos(twist + t * 9) * out, Math.sin(twist + t * 9) * out - Math.sin(t * Math.PI) * 0.3, 0));
				}
				c.line(line, 0.05F + 0.03F * beat, i == 0 ? 0xFFF0D0 : c.colour, 0.8F);
			}
			c.sprite("glow", other, 0.55F + 0.2F * beat, 0, c.colour, 0.6F);
		}
		c.sprite("glow", heart, 0.6F + 0.25F * beat, 0, 0xFF6A5A, 0.8F);
		c.sprite("star", heart, 0.4F + 0.2F * beat, 0, 0xFFF0D0, 0.9F);
	}

	private static void flip(Canvas c) {
		float radius = (float) ConjuredEntity.FLIP_RADIUS;
		boolean turned = c.s.stage != ConjuredEntity.WARNING;
		float open = Draw.easeOutBack(c.s.age / 8);
		c.poses.translate(0, 0.06, 0);
		c.disc("mandala_flip", radius * open, turned ? c.s.stageAge * 14 : -c.s.age * 2, c.colour, turned ? 1 : 0.8F);
		if (turned) {
			// Light runs up the column, then the second seal arrives overhead.
			Draw.tube(c.poses, c.out, MagusRenderTypes.glow("fade_up"), radius, radius * 0.94F, 6.5F, c.s.age * 0.05F, 6, Draw.alpha(c.colour, 0.5F * c.fade), Draw.alpha(c.colour, 0));
			for (int i = 0; i < 4; i++) {
				float k = (c.s.stageAge * 0.07F + i * 0.25F) % 1;
				c.poses.pushPose();
				c.poses.translate(0, 6.2 * k, 0);
				c.disc("ring", radius * 1.02F, 0, 0xD8CCFF, 0.6F * (1 - k));
				c.poses.popPose();
			}
			c.poses.translate(0, 6.5, 0);
			c.disc("mandala_flip", radius * 0.9F * Draw.easeOut(c.s.stageAge / 10), -c.s.stageAge * 14, c.colour, 0.7F);
		}
	}

	private static void strings(Canvas c) {
		LivingEntity puppet = c.s.entity.getTarget();
		LivingEntity owner = c.s.entity.getOwner();
		if (puppet == null || owner == null) {
			return;
		}
		// The bar hangs over the puppet and tips as the puppeteer moves.
		float tip = Mth.sin(c.s.age * 0.3F) * 0.18F;
		Vec3 side = Vec3.directionFromRotation(0, puppet.yBodyRot + 90);
		Vec3 bar = new Vec3(0, 3.5, 0);
		Vec3 left = bar.add(side.scale(0.75)).add(0, tip, 0);
		Vec3 right = bar.add(side.scale(-0.75)).add(0, -tip, 0);
		c.line(List.of(left, right), 0.07F, 0xF4F0FF, 1);
		c.sprite("glow", bar, 1.0F, 0, c.colour, 0.4F);
		for (int i = -1; i <= 1; i += 2) {
			Vec3 from = i < 0 ? right : left;
			c.line(slack(from, side.scale(i * 0.75).add(0, 1.35, 0), 0, 0.015, c.s.age), 0.022F, 0xFFFFFF, 0.9F);
			c.line(slack(from.lerp(bar, 0.45), side.scale(i * 0.16).add(0, 0.7, 0), 0, 0.015, c.s.age + 5), 0.018F, c.colour, 0.8F);
		}
		c.line(List.of(bar, new Vec3(0, 1.95, 0)), 0.022F, 0xFFFFFF, 0.9F);
		Vec3 hand = hand(c, owner);
		c.line(slack(hand, left, 0.4, 0.02, c.s.age), 0.02F, c.colour, 0.7F);
		c.line(slack(hand, right, 0.4, 0.02, c.s.age + 3), 0.02F, c.colour, 0.7F);
	}

	private static void truce(Canvas c) {
		float radius = (float) ConjuredEntity.TRUCE_RADIUS;
		float open = Draw.easeOut(c.s.age / 10);
		c.poses.translate(0, 0.05, 0);
		c.disc("mandala_truce", radius * open * 1.04F, c.s.age * 0.9F, 0xFFE9A0, 0.95F);
		c.disc("glow", radius, 0, c.colour, 0.22F);
		Draw.tube(c.poses, c.out, MagusRenderTypes.glow("fade_up"), radius * open, radius * open, 2.3F, c.s.age * 0.01F, 6, Draw.alpha(0xFFE28A, 0.5F * c.fade), Draw.alpha(0xFFFFFF, 0));
		for (int i = 0; i < 12; i++) { // petals of light, standing round the edge
			float a = i * Mth.TWO_PI / 12 + c.s.age * 0.012F;
			c.poses.pushPose();
			c.poses.translate(Mth.sin(a) * radius * open, 0.45, Mth.cos(a) * radius * open);
			c.poses.rotateDegrees(Axis.YP, a * Mth.RAD_TO_DEG);
			c.poses.rotateDegrees(Axis.XP, 24);
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow("glow"), 0.32F, 0.85F, 0, Draw.alpha(c.colour, 0.55F * c.fade));
			c.poses.popPose();
		}
	}

	private static void hound(Canvas c) {
		float rise = Draw.easeOut(c.s.age / 7) * (c.s.stage == ConjuredEntity.ENDING ? c.fade : 1);
		c.poses.pushPose();
		c.poses.translate(0, 0.03, 0);
		Draw.disc(c.poses, c.out, MagusRenderTypes.haze("shade"), 0.95F, c.s.age * 6, Draw.alpha(0x0A0716, 0.75F * c.fade));
		c.poses.popPose();
		c.sprite("glow", new Vec3(0, 0.6, 0), 1.1F, 0, c.colour, 0.3F);
		c.poses.translate(0, (rise - 1) * 1.1, 0);
		c.poses.rotateDegrees(Axis.YP, 180 - c.s.entity.getYRot(c.s.partial));
		c.poses.scale(-1.15F, -1.15F, 1.15F);
		float stride = c.s.age * 0.95F + c.s.entity.seed() % 9;
		float run = c.s.age < 7 ? 0 : 1;
		java.util.function.Consumer<flopfleee.projectmagus.client.fx.GeoModel> pose = m -> {
			m.bone("leg_front_left").xRot = Mth.sin(stride) * 0.95F * run;
			m.bone("leg_front_right").xRot = Mth.sin(stride + 0.7F) * 0.95F * run;
			m.bone("leg_back_left").xRot = Mth.sin(stride + 3.0F) * 0.95F * run;
			m.bone("leg_back_right").xRot = Mth.sin(stride + 3.7F) * 0.95F * run;
			m.bone("body").xRot = Mth.sin(stride + 1.2F) * 0.1F * run;
			m.bone("head").xRot = -Mth.sin(stride + 1.2F) * 0.14F * run;
			m.bone("jaw").xRot = 0.25F + 0.25F * Mth.sin(stride * 0.8F);
			m.bone("tail").xRot = -0.5F + 0.3F * Mth.sin(stride);
		};
		Draw.model(c.poses, c.out, "hound", RenderTypes.entityTranslucent(HOUND), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, 0.92F * c.fade), pose);
		Draw.model(c.poses, c.out, "hound", RenderTypes.eyes(HOUND_GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, c.fade), pose);
	}

	private static void doorway(Canvas c) {
		float open = c.s.stage == ConjuredEntity.ENDING ? c.fade : Draw.easeOutBack(c.s.age / 8);
		c.poses.translate(0, 0.62, 0);
		c.poses.rotateDegrees(Axis.YP, -c.s.entity.getYRot(c.s.partial));
		c.poses.scale(0.86F, 1.12F, 1);
		if (c.s.entity.isLonely()) {
			// Only an outline until there is somewhere for it to go.
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow("spark_ring"), 1.3F * open, 1.3F * open, c.s.age * -14, Draw.alpha(c.colour, 0.55F * c.fade));
			return;
		}
		Draw.panel(c.poses, c.out, MagusRenderTypes.haze("doorway"), 1.3F * open, 1.3F * open, c.s.age * 2, Draw.alpha(0x3A1A52, 0.7F * c.fade));
		Draw.panel(c.poses, c.out, MagusRenderTypes.glow("doorway"), 1.25F * open, 1.25F * open, -c.s.age * 3, Draw.alpha(0x9A4AC0, 0.3F * c.fade));
		for (int i = 0; i < 2; i++) {
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow("spark_ring"), 1.38F * open, 1.38F * open, c.s.age * -(24 + i * 9), Draw.alpha(i == 0 ? 0xFFE2A8 : c.colour, c.fade));
		}
	}

	private static void stars(Canvas c) {
		c.poses.translate(0, 0.06, 0);
		c.disc("mandala_dawn", (float) ConjuredEntity.STAR_RADIUS + 0.9F, c.s.age * 0.6F, c.colour, 0.28F);
		Vec3 here = c.s.entity.position();
		for (int i = 0; i < ConjuredEntity.STARS; i++) {
			float until = ConjuredEntity.STAR_FALL + i * ConjuredEntity.STAR_GAP - c.s.age;
			if (until < 0 || until > ConjuredEntity.STAR_FALL + 4) {
				continue;
			}
			Vec3 at = c.s.entity.star(i).subtract(here);
			float near = 1 - until / (ConjuredEntity.STAR_FALL + 4);
			c.poses.pushPose();
			c.poses.translate(at.x, 0.02, at.z);
			Draw.disc(c.poses, c.out, MagusRenderTypes.haze("orb"), 1.5F * near, 0, Draw.alpha(0x1A0A2A, 0.4F * near));
			c.disc("ring", 1.75F, 0, 0xFFFFFF, 0.25F + 0.75F * near);
			c.poses.popPose();
			Vec3 star = at.add(-0.55 * until, 1.35 * until, -0.3 * until);
			c.line(List.of(star, star.add(-1.6, 3.6, -0.8)), 0.17F, c.colour, 0.7F);
			c.sprite("glow", star, 1.0F, 0, c.colour, 0.9F);
			c.sprite("star", star, 1.1F, c.s.age * 20, 0xFFFFFF, 1);
		}
	}

	private static void sanctum(Canvas c) {
		float radius = (float) ConjuredEntity.SANCTUM_RADIUS * Draw.easeOut(c.s.age / 12);
		boolean inside = c.camera.length() < radius;
		c.poses.translate(0, 0.05, 0);
		// Night closes in: solid from within, a dark bubble from outside.
		Draw.dome(c.poses, c.out, MagusRenderTypes.haze("solid"), radius, 0, 1, Draw.alpha(0x140A2C, (inside ? 0.9F : 0.5F) * c.fade), Draw.alpha(0x05030E, (inside ? 0.95F : 0.55F) * c.fade));
		Draw.dome(c.poses, c.out, MagusRenderTypes.glow("night"), radius * 0.985F, c.s.age * 0.002F, 5, Draw.alpha(0xC8A8FF, 0.95F * c.fade), Draw.alpha(0xFFFFFF, c.fade));
		c.disc("mandala_sanctum", radius * 0.98F, c.s.age * 0.5F, c.colour, 0.9F);
		c.disc("mandala_sanctum", radius * 0.45F, -c.s.age * 1.1F, 0xE6D4FF, 0.6F);
		c.disc("ring", radius * 1.1F, 0, 0xE6D4FF, 0.8F);
		// A slow ring of standing seals.
		for (int i = 0; i < 7; i++) {
			float a = i * Mth.TWO_PI / 7 - c.s.age * 0.008F;
			c.poses.pushPose();
			c.poses.translate(Mth.sin(a) * radius * 0.86, 2.5 + 0.25 * Mth.sin(c.s.age * 0.06F + i), Mth.cos(a) * radius * 0.86);
			c.poses.rotateDegrees(Axis.YP, a * Mth.RAD_TO_DEG);
			Draw.panel(c.poses, c.out, MagusRenderTypes.glow(i % 2 == 0 ? "mandala_soul" : "mandala_heart"), 1.2F, 1.2F, c.s.age * (i % 2 == 0 ? 1.5F : -1.5F), Draw.alpha(c.colour, 0.75F * c.fade));
			c.poses.popPose();
		}
	}
}
