package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.HellFx;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.DarkEntity;
import flopfleee.projectmagus.magic.Spell;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draws what the dark spells leave behind. The bodies among them are ordinary mannequins, and draw themselves. */
class DarkRenderer extends MagicRenderer<DarkEntity> {
	DarkRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected void draw(State<DarkEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
		DarkEntity dark = s.entity;
		Spell spell = dark.spell();
		if (spell == null) {
			return;
		}
		float fade = s.stage == DarkEntity.LIVE ? 1 : 1 - Mth.clamp(s.stageAge / 11, 0, 1);
		Vec3 here = new Vec3(s.x, s.y, s.z);
		switch (spell) {
			case FLAY -> {
				LivingEntity body = dark.getTarget();
				if (body == null || s.stage != DarkEntity.LIVE) {
					return;
				}
				// A cord from one chest to the other, twisting.
				Vec3 from = new Vec3(0, 1.2, 0);
				Vec3 to = body.getPosition(s.partial).add(0, body.getBbHeight() * 0.65, 0).subtract(here);
				Vec3 way = to.subtract(from);
				Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();
				for (int k = 0; k < 2; k++) {
					List<Vec3> cord = new ArrayList<>();
					for (int i = 0; i <= 16; i++) {
						double t = i / 16.0;
						double wave = Math.sin(t * 9 - s.age * 0.5 + k * Math.PI) * 0.13 * Math.sin(t * Math.PI);
						cord.add(from.add(way.scale(t)).add(side.scale(wave)).add(0, wave * 0.6 - 0.25 * Math.sin(t * Math.PI), 0));
					}
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), cord, camera, 0.09F, 0.09F, Draw.alpha(spell.colour, 0.9F), Draw.alpha(0xFFFFFF, 0.9F));
				}
				float left = 1 - Mth.clamp(s.age / dark.life(), 0, 1);
				poses.translate(0, 0.05, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 1.1F, 0, Draw.alpha(spell.colour, 0.4F + 0.5F * left));
				Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 1.5F * left + 0.3F, 0, Draw.alpha(spell.colour, 0.6F));
			}
			case BLOOD_PUPPET -> {
				LivingEntity body = dark.getTarget();
				if (body == null) {
					return;
				}
				Vec3 at = body.getPosition(s.partial).subtract(here);
				float drawn = Draw.easeOut(s.age / 5) * fade;
				float yaw = body.getPreciseBodyRotation(s.partial);
				Vec3 across = Vec3.directionFromRotation(0, yaw + 90);
				for (int i = 0; i < 5; i++) {
					double x = (i - 2) * 0.32;
					Vec3 top = at.add(across.scale(x * 2.2)).add(0, 6.5, 0);
					Vec3 end = at.add(across.scale(x)).add(0, i == 2 ? 1.9 : i % 2 == 1 ? 1.35 : 0.8, 0);
					double pull = Math.sin(s.age * 1.3 + i * 1.7) * 0.12;
					List<Vec3> string = List.of(end, end.lerp(top, 0.35).add(across.scale(pull)), end.lerp(top, 0.7).add(across.scale(-pull)), top);
					Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), string, camera, 0.022F * drawn, 0.03F * drawn, Draw.alpha(0x9A0C18, fade), Draw.alpha(0x3A0408, 0));
					Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), string, camera, 0.07F * drawn, 0.09F * drawn, Draw.alpha(HellFx.BLOOD, 0.8F * fade), Draw.alpha(HellFx.BLOOD, 0));
				}
			}
			case BLACK_MASS -> {
				float open = Draw.easeOutBack(s.age / 12);
				float radius = (float) DarkEntity.MASS * open;
				float left = 1 - Mth.clamp(s.age / dark.life(), 0, 1);
				float throb = 1 + 0.12F * Mth.sin(s.age * 0.16F);
				poses.translate(0, 0.04, 0);
				Draw.disc(poses, out, MagusRenderTypes.haze("glow"), radius * 1.5F, 0, Draw.alpha(0x0A0306, 0.95F * fade));
				Draw.disc(poses, out, MagusRenderTypes.haze("glow"), radius * 1.2F, 0, Draw.alpha(0x0A0306, 0.9F * fade));
				poses.translate(0, 0.02, 0);
				Draw.disc(poses, out, MagusRenderTypes.glow("mandala_infernal"), radius * 1.02F, 0, Draw.alpha(HellFx.BLOOD, (0.5F + 0.4F * left) * throb * fade));
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * 1.1F, 0, Draw.alpha(0xFF5A40, 0.5F * fade));
				Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), radius, radius * 1.02F, 1.1F * throb, s.age * 0.006F, 9, Draw.alpha(HellFx.BLOOD, 0.4F * fade), Draw.alpha(HellFx.BLOOD, 0));
			}
			case DEVOUR -> mouth(s, poses, out, fade);
			case LAST_RITES -> {
				for (LivingEntity lit : new LivingEntity[] {dark.getOwner(), dark.getTarget()}) {
					if (lit == null) {
						continue;
					}
					Vec3 at = lit.getPosition(s.partial).subtract(here);
					float out1 = s.stage == DarkEntity.LIVE ? 1 - Mth.clamp((s.age - 18) / 8, 0, 1) : 0;
					for (int i = 0; i < 10; i++) {
						// Half of them go out at once.
						if (i % 2 == 0 && s.age > 5) {
							continue;
						}
						double a = i * Math.PI / 5 + 0.3;
						Vec3 flame = at.add(Math.cos(a) * 1.1, 0.35, Math.sin(a) * 1.1);
						Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, flame, 0.5F * out1, 0, Draw.alpha(0xFFB050, 0.9F));
						Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, flame, 0.17F * out1, 0, Draw.alpha(0xFFFFFF, 1));
					}
					poses.pushPose();
					poses.translate(at.x, at.y + 0.05, at.z);
					Draw.disc(poses, out, MagusRenderTypes.glow("mandala_heart"), 1.5F, s.age, Draw.alpha(spell.colour, 0.8F * out1));
					poses.popPose();
				}
			}
			default -> {
			}
		}
	}

	/** Two rows of teeth and nothing behind them, hanging in front of the face. */
	private static void mouth(State<DarkEntity> s, PoseStack poses, SubmitNodeCollector out, float fade) {
		LivingEntity owner = s.entity.getOwner();
		if (owner == null) {
			return;
		}
		boolean own = owner == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		Vec3 look = owner.getViewVector(s.partial);
		Vec3 at = owner.getEyePosition(s.partial).subtract(s.x, s.y, s.z).add(look.scale(own ? 2.2 : 0.75));
		// Open while it is live, and shut like a trap.
		float open = s.stage == DarkEntity.LIVE ? Draw.easeOutBack(s.age / 4) : 1 - Draw.easeOut(s.stageAge / 3);
		float seen = s.stage == DarkEntity.LIVE ? Mth.clamp(s.age / 3, 0, 1) : fade;
		float size = own ? 1.25F : 0.95F;
		poses.translate(at.x, at.y, at.z);
		poses.rotate(new Quaternionf().rotationYXZ(-owner.getViewYRot(s.partial) * Mth.DEG_TO_RAD, owner.getViewXRot(s.partial) * Mth.DEG_TO_RAD, 0));
		Draw.panel(poses, out, MagusRenderTypes.haze("orb"), size * 0.95F, size * (0.12F + 0.72F * open), 0, Draw.alpha(0x120406, own ? 0.35F * seen : 0.95F * seen));
		Draw.panel(poses, out, MagusRenderTypes.glow("ring"), size * 1.05F, size * (0.14F + 0.8F * open), 0, Draw.alpha(Spell.DEVOUR.colour, seen));
		int teeth = 9;
		Draw.geometry(poses, out, MagusRenderTypes.haze("solid"), (pose, vc) -> {
			int bone = Draw.alpha(0xF2E6CC, seen);
			int root = Draw.alpha(0xB08A60, seen);
			for (int row = -1; row <= 1; row += 2) {
				for (int i = 0; i < teeth; i++) {
					float x = (i - (teeth - 1) / 2F) / teeth * 1.75F * size;
					float curve = Mth.sqrt(Math.max(0, 1 - Mth.square(x / size)));
					float gum = row * size * (0.1F + 0.7F * open) * curve;
					float tip = gum - row * size * (0.2F + 0.14F * (i % 2)) * (0.5F + 0.5F * curve);
					float half = 0.085F * size;
					Draw.vertex(pose, vc, x - half, gum, 0.03F, 0, 0, root);
					Draw.vertex(pose, vc, x, tip, 0.05F, 0, 1, bone);
					Draw.vertex(pose, vc, x, tip, 0.05F, 1, 1, bone);
					Draw.vertex(pose, vc, x + half, gum, 0.03F, 1, 0, root);
				}
			}
		});
	}
}
