package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.CollectorEntity;
import flopfleee.projectmagus.entity.CollectorEntity.Act;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** A great deal of coat, four arms, and a book that follows him about. */
class CollectorRenderer extends DuskRenderer<CollectorEntity> {
	private static final float SIZE = 1.4F;

	CollectorRenderer(EntityRendererProvider.Context context) {
		super(context, 1);
	}

	@Override
	int since(CollectorEntity mob) {
		return mob.actSince;
	}

	@Override
	protected boolean affectedByCulling(CollectorEntity him) {
		return false;
	}

	private static float ease(float t, float from, float to) {
		return Draw.easeOut(Mth.clamp((t - from) / (to - from), 0, 1));
	}

	@Override
	public void submit(State<CollectorEntity> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		CollectorEntity him = s.mob;
		if (him == null) {
			return;
		}
		Draw.begin(new Vec3(s.x, s.y + 2, s.z), view.pos);
		Act act = him.act();
		float t = s.stage, age = s.age;
		float rise = act == Act.ARRIVE ? ease(t, 4, 40) : 1;
		float gone = act == Act.GONE ? Mth.clamp((t - 176) / 44, 0, 1) : 0;
		if (act == Act.GONE && t > 221) {
			return;
		}
		Quaternionf facing = new Quaternionf(view.orientation);
		poses.pushPose();
		turn(s, poses);
		poses.scale(SIZE, SIZE * Math.max(0.02F, rise), SIZE);
		if (act == Act.READ || act == Act.GONE) {
			poses.translate(0.02 * Mth.sin(age * 2.3F) * (act == Act.GONE ? Math.min(1, t / 170) : 1), 0, 0);
		}
		// No feet to speak of. He doesn't walk anywhere, he's just nearer.
		poses.translate(0, -0.05 - 0.05 * Mth.sin(age * 0.08F), 0);
		body(s, poses, out, "collector", 1, 1 - gone, m -> pose(m, s, him, act, t, age));
		// The book, which opens itself.
		float open = act == Act.NONE ? 0.5F + 0.1F * Mth.sin(age * 0.05F) : act == Act.REAP ? 0 : 1;
		if (act != Act.CONTRACT && gone < 0.5F) {
			poses.pushPose();
			poses.translate(0.95 + 0.05 * Mth.sin(age * 0.06F), -2.1 - 0.08 * Mth.sin(age * 0.09F), -0.75);
			poses.rotateDegrees(Axis.XP, 42);
			poses.rotateDegrees(Axis.YP, -24);
			body(s, poses, out, "ledger", 0.8F, 1, m -> {
				m.bone("left").yRot = -0.24F * 1 - 1.25F * (1 - open);
				m.bone("right").yRot = 0.24F + 1.25F * (1 - open);
				m.bone("leaf").yRot = open < 0.9F ? 0 : -((age * 0.11F) % Mth.PI);
				m.bone("leaf").visible = open > 0.9F;
			});
			poses.popPose();
		}
		poses.popPose();
		float yaw = s.yaw * Mth.DEG_TO_RAD;
		Vec3 front = Vec3.directionFromRotation(0, s.yaw);
		Vec3 eye = front.scale(0.5).add(-Mth.cos(yaw) * 0.18, 4.9 * rise, -Mth.sin(yaw) * 0.18);
		if (gone == 0) {
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, eye, act == Act.REPOSSESS ? 0.9F : 0.4F, 0, Draw.alpha(0xFF4030, 0.8F));
			if (act == Act.REPOSSESS && t > 6) {
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, eye, 0.5F + 0.5F * Mth.clamp(t / 48, 0, 1), age * 7, Draw.alpha(0xFF8060, 0.9F));
			}
		}
		if (act == Act.CONTRACT) {
			contract(poses, out, age, t, s, him);
		}
		super.submit(s, poses, out, view);
	}

	/** As tall as he is, and there is nothing on any of it about anybody being sorry. */
	private static void contract(PoseStack poses, SubmitNodeCollector out, float age, float t, State<CollectorEntity> s, CollectorEntity him) {
		float k = ease(t, 8, 30);
		int read = him.read() % CollectorEntity.DEEDS;
		for (int i = 0; i < 3; i++) {
			poses.pushPose();
			poses.rotateDegrees(Axis.YP, 180 - s.yaw + i * 120 + age * 0.9F);
			poses.translate(0, 0.35 + 2.6 * k, 2.5);
			poses.rotateDegrees(Axis.XP, 4 * Mth.sin(age * 0.07F + i));
			boolean gone = i < read;
			if (!gone) {
				Draw.panel(poses, out, MagusRenderTypes.haze("contract"), 1.6F * k, 2.5F * k, 0, 0xFFFFFFFF);
				poses.translate(0, 0, 0.03);
				Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 2F * k, 3F * k, 0, Draw.alpha(0xFF6040, 0.22F));
			}
			poses.popPose();
		}
		poses.pushPose();
		poses.translate(0, 0.06, 0);
		Draw.disc(poses, out, MagusRenderTypes.glow("seal_mark"), 3.4F * k, age * 0.8F, Draw.alpha(0xFF4030, 0.9F));
		Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 3.1F, 2.9F, 5.4F * k, age * 0.004F, 8, Draw.alpha(0xFF5038, 0.3F), Draw.alpha(0xFF5038, 0));
		poses.popPose();
	}

	private static void pose(GeoModel m, State<CollectorEntity> s, CollectorEntity him, Act act, float t, float age) {
		float sway = Mth.sin(age * 0.07F);
		m.bone("skirt").xRot = 0.04F * sway;
		m.bone("train").xRot = 0.12F + 0.05F * Mth.sin(age * 0.09F);
		m.bone("chest").xRot = 0.05F;
		m.bone("chest").yRot = 0.03F * sway;
		m.bone("head").yRot = Mth.clamp(s.look, -40, 40) * Mth.DEG_TO_RAD;
		m.bone("head").zRot = 0.06F * Mth.sin(age * 0.045F);
		// Waiting. One pair of hands is folded and the other is taking notes.
		float ar = -0.35F + 0.05F * sway, az = 0.16F, af = -0.5F, al = -0.35F, alz = -0.16F, alf = -0.9F, sc = 0.85F;
		float ur = -0.95F, uf = -0.95F, ul = -0.95F, ulf = -0.8F + 0.12F * Mth.sin(age * 0.8F);
		switch (act) {
			case ARRIVE -> {
				float bow = ease(t, 42, 54) * (1 - ease(t, 66, 78));
				m.bone("chest").xRot = 0.05F + 0.7F * bow;
				al = -0.35F - 0.8F * bow;
				alf = -1.4F;
			}
			case QUILLS -> {
				float in = t % 30, k = in < 12 ? ease(in, 0, 9) : 1 - ease(in, 23, 29);
				al = Mth.lerp(k, al, -2.5F);
				alz = -0.5F * k;
				alf = -0.4F;
				if (in >= 22) {
					al = Mth.lerp(ease(in, 22, 24), -2.5F, -1.2F);
				}
			}
			case STAMP -> {
				float beat = (t % 16) / 16;
				ar = -2.3F + 1.5F * ease(beat, 0.5F, 0.75F);
				al = -2.3F + 1.5F * ease(beat, 0.5F, 0.75F);
				m.bone("chest").xRot = 0.05F + 0.25F * ease(beat, 0.5F, 0.75F);
				sc = 0.4F;
			}
			case CHAINS, AUDIT, INTEREST -> {
				float k = ease(t, 2, 12) * (1 - ease(t, act.ordinal() == Act.CHAINS.ordinal() ? 78 : 104, act == Act.CHAINS ? 90 : 118));
				ar = Mth.lerp(k, ar, -1.5F);
				al = Mth.lerp(k, al, -1.5F);
				az = 0.16F + 0.95F * k;
				alz = -0.16F - 0.95F * k;
				af = alf = -0.25F;
				m.bone("chest").xRot = 0.05F - 0.16F * k;
				m.bone("head").xRot = -0.15F * k;
				sc = 1.2F;
			}
			case REAP -> {
				float in = (t - 6) % 32;
				float back = t < 6 ? 0 : in < 15 ? ease(in, 0, 11) : 1 - ease(in, 15, 18);
				float cut = t < 6 ? 0 : in < 15 ? 0 : ease(in, 15, 20) * (1 - ease(in, 26, 31));
				ar = Mth.lerp(back, ar, -1.3F) - 0.9F * cut;
				az = 0.16F + 1.25F * back - 0.9F * cut;
				af = -0.35F;
				al = -0.9F * back - 0.4F;
				sc = 1.5F - 0.35F * cut;
				m.bone("chest").yRot = 0.8F * back - 1.1F * cut;
				m.bone("chest").xRot = 0.1F + 0.4F * cut;
				m.bone("skirt").xRot = 0.5F * cut;
				m.bone("train").xRot = 0.12F + 0.9F * cut;
			}
			case BAILIFFS -> {
				float k = ease(t, 4, 14) * (1 - ease(t, 34, 46));
				al = Mth.lerp(k, al, -2.9F);
				alf = -0.2F + 0.5F * Mth.sin(Math.min(t, 30) * 0.7F) * k;
			}
			case REPOSSESS -> {
				float k = ease(t, 4, 20) * (1 - ease(t, 54, 68)), snatch = ease(t, 46, 50) * k;
				al = Mth.lerp(k, al, -1.55F);
				alf = -0.1F - 1.3F * snatch;
				alz = 0.1F * k;
				m.bone("chest").xRot = 0.05F + 0.25F * k - 0.3F * snatch;
				m.bone("chest").yRot = -0.35F * k;
			}
			case CONTRACT -> {
				float k = ease(t, 2, 22);
				ar = Mth.lerp(k, ar, -2.75F);
				al = Mth.lerp(k, al, -2.75F);
				az = 0.35F;
				alz = -0.35F;
				af = alf = -0.15F;
				sc = Mth.lerp(k, sc, 1.45F);
				m.bone("head").xRot = -0.2F * k;
			}
			case READ -> {
				// He can't put it down.
				m.bone("chest").xRot = 0.5F + 0.04F * Mth.sin(age * 1.7F);
				m.bone("head").xRot = 0.35F;
				m.bone("head").yRot = 0.35F * Mth.sin(age * 0.16F);
				al = -1.2F;
				alf = -1.1F;
				ar = -0.2F;
				af = -0.15F;
				sc = 0.4F;
				ul = ur = -1.2F;
			}
			case GONE -> {
				float k = ease(t, 4, 40);
				m.bone("chest").xRot = 0.05F + 0.4F * k;
				m.bone("head").xRot = 0.3F * k - 0.5F * ease(t, 140, 156);
				ar = Mth.lerp(k, ar, -0.1F);
				al = Mth.lerp(k, al, -1.2F);
				alf = -1.2F;
				m.bone("scythe").visible = t < 60;
			}
			default -> {
			}
		}
		m.bone("arm_right").xRot = ar;
		m.bone("arm_right").zRot = az;
		m.bone("fore_right").xRot = af;
		m.bone("arm_left").xRot = al;
		m.bone("arm_left").zRot = alz;
		m.bone("fore_left").xRot = alf;
		m.bone("under_right").xRot = ur;
		m.bone("wrist_right").xRot = uf;
		m.bone("under_right").yRot = -0.35F;
		m.bone("under_left").xRot = ul;
		m.bone("wrist_left").xRot = ulf;
		m.bone("under_left").yRot = 0.35F;
		// Upright, whatever the arm is doing, unless it's being swung.
		m.bone("scythe").xRot = act == Act.REAP ? sc : -ar - af - 0.1F * 0 - m.bone("chest").xRot + (sc - 0.85F) * 0.5F;
	}
}
