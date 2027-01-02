package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.StillKingEntity;
import flopfleee.projectmagus.entity.StillKingEntity.Act;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** One hand for you, and one for the door. */
class StillKingRenderer extends DuskRenderer<StillKingEntity> {
	private static final float SIZE = 1.25F;

	StillKingRenderer(EntityRendererProvider.Context context) {
		super(context, 0.9F);
	}

	@Override
	int since(StillKingEntity mob) {
		return mob.actSince;
	}

	@Override
	protected boolean affectedByCulling(StillKingEntity him) {
		return false;
	}

	private static float ease(float t, float from, float to) {
		return Draw.easeOut(Mth.clamp((t - from) / (to - from), 0, 1));
	}

	@Override
	public void submit(State<StillKingEntity> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		StillKingEntity him = s.mob;
		if (him == null) {
			return;
		}
		Act act = him.act();
		float t = s.stage, age = s.age;
		float gone = act == Act.GONE ? Mth.clamp((t - 388) / 30, 0, 1) : 0;
		if (gone >= 1) {
			return;
		}
		Draw.begin(new Vec3(s.x, s.y + 2, s.z), view.pos);
		Quaternionf facing = new Quaternionf(view.orientation);
		poses.pushPose();
		turn(s, poses);
		poses.scale(SIZE, SIZE, SIZE);
		poses.translate(0, -0.04 * Mth.sin(age * 0.05F), 0);
		if (act == Act.WIND_BACK) {
			// Two of him, not quite agreeing about when.
			float off = 0.16F * Mth.sin(age * 0.9F);
			poses.pushPose();
			poses.translate(off, 0, 0);
			body(s, poses, out, "still_king", 1, 0.4F, m -> pose(m, s, him, act, t, age - 7));
			poses.popPose();
			poses.translate(-off, 0, 0);
		}
		body(s, poses, out, "still_king", 1, 1 - gone, m -> pose(m, s, him, act, t, age));
		poses.popPose();
		Vec3 front = Vec3.directionFromRotation(0, s.yaw), right = new Vec3(-front.z, 0, front.x);
		Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, front.scale(0.5).add(0, 3.2, 0), 0.9F + 0.1F * Mth.sin(age * 0.1F), 0, Draw.alpha(0xFFD890, 0.5F * (1 - gone)));
		// The clock that's always behind him, a bit to one side of now.
		if (act != Act.GONE) {
			poses.pushPose();
			poses.translate(-front.x * 0.9, 4.3, -front.z * 0.9);
			poses.rotateDegrees(Axis.YP, -s.yaw);
			float spin = act == Act.WIND_BACK ? -age * 9 : act == Act.STOP && t > 22 && t < 46 ? 0 : age * 0.6F;
			float size = 2.1F + (act == Act.WIND_BACK ? 0.5F * ease(t, 0, 20) : 0);
			Draw.panel(poses, out, MagusRenderTypes.glow("mandala_clock"), size, size, 0, Draw.alpha(0xFFDC90, 0.75F));
			poses.translate(0, 0, 0.02);
			Draw.panel(poses, out, MagusRenderTypes.glow("ring"), size * 1.16F, size * 1.16F, spin, Draw.alpha(0xFFE8B0, 0.7F));
			hand(poses, out, spin, size * 0.8F, 0.06F);
			hand(poses, out, spin / 12 + 40, size * 0.5F, 0.1F);
			poses.popPose();
		}
		// What he's got hold of. It goes all the way back to the door.
		if (act != Act.GONE || t < 340) {
			Vec3 door = StillKingEntity.gate(new Vec3(s.x, s.y, s.z).subtract(0, 0, 0));
			Vec3 middle = flopfleee.projectmagus.hour.Hour.here(him.level()) ? flopfleee.projectmagus.hour.Palace.throne() : null;
			Vec3 hand = right.scale(-1.15).add(front.scale(-0.55)).add(0, 2.5, 0);
			Vec3 to = middle == null ? hand.add(front.scale(-7)).add(0, 0.5, 0) : StillKingEntity.gate(middle).add(0, 3.4, 0).subtract(s.x, s.y, s.z);
			for (int i = 0; i < 3; i++) {
				List<Vec3> line = new ArrayList<>();
				for (int k = 0; k <= 12; k++) {
					double u = k / 12.0, bow = Math.sin(u * Math.PI);
					line.add(hand.lerp(to, u).add(0.25 * bow * Math.sin(age * 0.06 + i * 2.1 + k * 0.4), -0.5 * bow + 0.2 * bow * Math.cos(age * 0.05 + i * 2.1), 0.25 * bow * Math.cos(age * 0.07 + i * 2 + k * 0.4)));
				}
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), line, view.pos.subtract(s.x, s.y, s.z), 0.16F, 0.3F, Draw.alpha(0xFFE8B0, 0.85F), Draw.alpha(0xC0C8FF, 0.9F));
			}
		}
		super.submit(s, poses, out, view);
	}

	private static void hand(PoseStack poses, SubmitNodeCollector out, float turn, float length, float wide) {
		poses.pushPose();
		poses.rotateDegrees(Axis.ZP, -turn);
		poses.translate(0, length / 2, 0.02);
		Draw.panel(poses, out, MagusRenderTypes.glow("solid"), wide, length / 2, 0, Draw.alpha(0xFFF0C8, 0.9F));
		poses.popPose();
	}

	private static void pose(GeoModel m, State<StillKingEntity> s, StillKingEntity him, Act act, float t, float age) {
		float sway = Mth.sin(age * 0.05F);
		m.bone("skirt").xRot = 0.03F * sway;
		m.bone("train").xRot = 0.14F + 0.04F * Mth.sin(age * 0.06F);
		m.bone("beard").xRot = 0.05F * sway;
		float cx = 0.1F, cy = 0.18F, hx = 0.08F, ar = -0.4F + 0.04F * sway, az = 0.14F, ay = 0, fr = -0.45F, hr = 1.05F;
		// The other one's behind him, and it doesn't move.
		float al = 0.75F, alz = -0.5F, fl = -0.25F;
		switch (act) {
			case ARRIVE -> {
				float up = ease(t, 10, 40);
				hx = 0.45F - 0.4F * up;
				cx = 0.3F - 0.2F * up;
			}
			case HANDS -> {
				float k = (t % 36) < 8 ? ease(t % 36, 0, 7) : 1 - ease(t % 36, 24, 34);
				ar = Mth.lerp(k, ar, -2.3F);
				fr = Mth.lerp(k, fr, -0.15F);
				hr = Mth.lerp(k, hr, 0.2F);
			}
			case SWEEP -> {
				float k = ease(t, 2, 20) * (1 - ease(t, 150, 172));
				ar = Mth.lerp(k, ar, -0.75F);
				fr = Mth.lerp(k, fr, -0.1F);
				hr = Mth.lerp(k, hr, 1.9F);
				cx = 0.1F + 0.15F * k;
			}
			case TWELVE -> {
				float beat = t < 8 ? 0 : ((t - 8) % 8) / 8;
				ar = -1.7F + 0.35F * beat;
				fr = -0.25F;
				hr = 0.35F;
			}
			case CUT -> {
				float in = (t - 4) % 32;
				float back = t < 4 ? 0 : in < 16 ? ease(in, 0, 12) : 1 - ease(in, 16, 19), cut = t < 4 || in < 16 ? 0 : ease(in, 16, 20) * (1 - ease(in, 26, 31));
				boolean over = (int) ((t - 4) / 32) % 2 == 0;
				ar = over ? Mth.lerp(back, ar, -2.8F) + 1.5F * cut : Mth.lerp(back, ar, -1.2F) - 0.4F * cut;
				az = over ? az : 0.14F + 1.2F * back - 1.1F * cut;
				fr = -0.3F;
				hr = over ? 0.25F - 0.3F * back + 0.5F * cut : 0.6F * back + 0.2F;
				cy = 0.18F - 0.5F * back + 0.9F * cut;
				cx = 0.1F + 0.4F * cut;
				m.bone("skirt").xRot = 0.45F * cut;
				m.bone("train").xRot = 0.14F + 0.8F * cut;
			}
			case RECALL -> {
				float k = ease(t, 4, 14) * (1 - ease(t, 60, 78)), pull = ease(t, 30, 36);
				ar = Mth.lerp(k, ar, -1.5F);
				fr = Mth.lerp(k, fr, -0.1F - 1.6F * pull);
				hr = 0.6F;
			}
			case STOP -> {
				float k = ease(t, 8, 22) * (1 - ease(t, 44, 50));
				ar = Mth.lerp(k, ar, -2.9F);
				fr = Mth.lerp(k, fr, -0.1F);
				hr = Mth.lerp(k, hr, 0.1F);
				hx = -0.25F * k;
			}
			case WIND_BACK -> {
				float k = ease(t, 4, 24);
				ar = Mth.lerp(k, ar, -1.9F + 0.3F * Mth.sin(age * 0.5F));
				az = 0.14F + 0.5F * k * Mth.cos(age * 0.5F);
				fr = -0.3F;
				hr = 0.3F;
				cx = -0.12F * k;
				hx = -0.3F * k;
			}
			case UNDONE -> {
				float k = ease(t, 0, 8) * (1 - ease(t, 74, 90));
				cx = 0.1F + 0.55F * k;
				hx = 0.5F * k;
				ar = Mth.lerp(k, ar, -0.35F);
				fr = -0.1F;
				hr = Mth.lerp(k, hr, 1.35F);
			}
			case GONE -> {
				// He puts the sword down, and has a look at his hand, and then, at the end, he lets go with the other one.
				float k = ease(t, 6, 34), let = ease(t, 322, 344), off = ease(t, 352, 384);
				cx = 0.1F + 0.3F * k * (1 - let);
				hx = 0.4F * k * (1 - let) - 0.35F * off;
				ar = Mth.lerp(k, ar, -0.95F) * (1 - 0.7F * let);
				fr = Mth.lerp(k, fr, -1.2F) * (1 - 0.8F * let);
				cy = 0.18F * (1 - let);
				al = Mth.lerp(let, 0.75F, -0.1F);
				alz = Mth.lerp(let, -0.5F, -0.12F);
				m.bone("hour").visible = t < 30;
			}
			default -> {
			}
		}
		m.bone("chest").xRot = cx;
		m.bone("chest").yRot = cy;
		m.bone("head").yRot = Mth.clamp(s.look, -40, 40) * Mth.DEG_TO_RAD - cy * 0.8F;
		m.bone("head").xRot = hx - cx * 0.6F;
		m.bone("arm_right").xRot = ar;
		m.bone("arm_right").yRot = ay;
		m.bone("arm_right").zRot = az;
		m.bone("fore_right").xRot = fr;
		m.bone("hour").xRot = hr;
		m.bone("arm_left").xRot = al;
		m.bone("arm_left").zRot = alz;
		m.bone("fore_left").xRot = fl;
	}
}
