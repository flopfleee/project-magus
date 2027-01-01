package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.DukePose.*;

import flopfleee.projectmagus.entity.FirstTryEntity;
import flopfleee.projectmagus.entity.FirstTryEntity.Act;
import net.minecraft.util.Mth;

/** How the First Try gets about. One arm weighs more than the rest of him, and he has never got used to it. */
public final class FirstPose {
	/** How far the good hand is closed. */
	private static final int GRIP = CAPE;

	private FirstPose() {
	}

	private static float[] stand(float t) {
		float breath = Mth.sin(t * 0.05F);
		float[] p = new float[CHANNELS];
		p[R_X] = -0.1F + 0.03F * breath;
		p[R_Z] = 0.1F;
		p[R_F] = -0.12F;
		p[L_X] = -0.25F - 0.03F * breath;
		p[L_Z] = -0.16F;
		p[L_F] = -0.45F;
		p[LEAN] = 0.2F + 0.02F * breath;
		p[TILT] = 0.1F;
		p[LEG_R] = -0.12F;
		p[LEG_L] = 0.12F;
		p[SHIN_R] = 0.14F;
		p[SHIN_L] = 0.1F;
		p[GRIP] = 0.35F;
		return p;
	}

	/** On one knee, where she left him. */
	private static float[] kneel(float t, float alive) {
		float breath = Mth.sin(t * 0.05F) * alive;
		return with(stand(0), R_X, -0.35F, R_Z, 0.12F, R_F, 0.05F, L_X, -0.75F, L_Z, -0.05F, L_F, -0.4F, LEAN, 0.55F + 0.025F * breath, HEAD, 0.55F, TILT, 0.08F, LEG_R, -1.5F, SHIN_R, 1.5F, LEG_L, 0.1F, SHIN_L, 1.5F, DROP, 13, GRIP, 0.5F);
	}

	/** @param into how long he has been at it. @param walk how fast he is moving */
	public static float[] of(Act act, float t, float into, float walk) {
		float[] rest = stand(t);
		if (walk > 0.01F) {
			float step = Mth.sin(t * Mth.PI / 19);
			float k = Math.min(1, walk * 7);
			rest = with(rest, LEG_R, 0.6F * step * k, LEG_L, -0.6F * step * k, SHIN_R, 0.1F + 0.5F * Math.max(0, -Mth.cos(t * Mth.PI / 19)) * k, SHIN_L, 0.1F + 0.5F * Math.max(0, Mth.cos(t * Mth.PI / 19)) * k, L_X, rest[L_X] + 0.35F * step, R_X, rest[R_X] - 0.18F * step, LEAN, 0.3F, TWIST, 0.14F * step, DROP, 1.5F * Math.abs(step));
		}
		float[] high = with(rest, R_X, -2.75F, R_Z, 0.12F, R_F, -0.35F, L_X, -0.5F, L_Z, -0.6F, LEAN, -0.28F, HEAD, 0.15F, JAW, 0.4F, LEG_R, 0.25F, LEG_L, -0.25F, SHIN_L, 0.3F, TWIST, 0.25F);
		float[] low = with(rest, R_X, -0.75F, R_Z, -0.05F, R_F, -0.05F, L_X, 0.3F, L_Z, -0.5F, LEAN, 0.85F, HEAD, -0.45F, JAW, 0.7F, LEG_R, -0.95F, SHIN_R, 1.15F, LEG_L, 0.5F, SHIN_L, 0.55F, DROP, 7, TWIST, -0.15F);
		float[] left = with(rest, L_X, -2.75F, L_Z, -0.15F, L_F, -0.3F, R_X, -0.2F, R_Z, 0.5F, LEAN, -0.2F, GRIP, 1.4F, TWIST, -0.3F, JAW, 0.4F);
		float[] leftDown = with(low, L_X, -0.95F, L_Z, 0.05F, L_F, 0, R_X, 0.25F, R_Z, 0.5F, GRIP, 1.4F, TWIST, 0.25F);
		float[] both = with(high, L_X, -2.8F, L_Z, -0.05F, L_F, -0.3F, GRIP, 1.4F, TWIST, 0, LEAN, -0.35F);
		float[] bothDown = with(low, L_X, -0.9F, L_Z, 0.1F, L_F, 0, GRIP, 1.4F, TWIST, 0, DROP, 9);
		return switch (act) {
			case SLEEP -> kneel(t, 0);
			case WAKE -> {
				float judder = into > 14 && into < 46 ? 0.05F * Mth.sin(into * 2.1F) : 0;
				float[] stir = with(kneel(t, 1), HEAD, 0.5F + judder, TILT, 0.08F + judder, LEAN, 0.52F, GRIP, 0.2F + 4 * judder);
				float[] look = with(kneel(t, 1), HEAD, -0.35F, LEAN, 0.3F, TILT, 0.3F, JAW, 0.5F, L_X, -0.9F);
				yield keys(into, 0F, kneel(t, 0), 14F, stir, 34F, stir, 46F, look, 62F, look, 76F, with(rest, R_X, -0.5F, LEAN, 0.6F, LEG_R, -0.9F, SHIN_R, 1.1F, LEG_L, 0.3F, SHIN_L, 0.6F, DROP, 5), 90F, rest);
			}
			case SLAM -> keys(into, 0F, rest, 15F, high, 21F, with(high, R_X, -2.95F, LEAN, -0.36F), 26F, low, 38F, low, 50F, rest);
			case COMBO -> keys(into, 0F, rest, 13F, high, 17F, high, 21F, low, 27F, low, 37F, left, 41F, left, 45F, leftDown, 51F, leftDown, 64F, both, 71F, with(both, LEAN, -0.42F), 75F, bothDown, 90F, bothDown, 104F, rest);
			case SWEEP -> {
				float[] back = with(rest, R_X, -0.25F, R_Y, 0.5F, R_Z, 0.95F, R_F, -0.1F, TWIST, 1.1F, LEAN, 0.5F, LEG_R, 0.3F, LEG_L, -0.9F, SHIN_L, 1.1F, SHIN_R, 0.5F, DROP, 8, L_X, -0.9F);
				yield keys(into, 0F, rest, 14F, back, 20F, with(back, R_Z, 1.05F, TWIST, 1.25F), 24F, with(back, R_X, -0.85F, R_Y, 0, R_Z, 0.1F, TWIST, -0.2F, LEAN, 0.7F, L_X, 0), 27F, with(back, R_X, -0.8F, R_Y, -0.5F, R_Z, -0.75F, R_F, 0, TWIST, -1.2F, LEAN, 0.65F, LEG_R, -0.8F, SHIN_R, 1.1F, LEG_L, 0.4F, SHIN_L, 0.5F, L_X, 0.6F, L_Z, -0.9F, JAW, 0.6F), 34F, with(rest, R_X, -0.7F, R_Z, -0.6F, TWIST, -1.0F, LEAN, 0.5F, LEG_R, -0.5F, SHIN_R, 0.6F, DROP, 4), 44F, rest);
			}
			case REACH -> {
				float[] got = with(rest, L_X, -1.4F, L_Y, 0.15F, L_Z, 0.1F, L_F, -0.35F, LEAN, 0.05F, HEAD, 0.05F, TILT, 0.32F + 0.05F * Mth.sin(t * 0.2F), GRIP, 1.1F);
				yield keys(into, 0F, rest, 16F, with(rest, L_X, 0.4F, L_Z, -0.9F, L_F, -1.1F, TWIST, -0.6F, LEAN, 0.1F, GRIP, -0.15F, TILT, -0.1F), 23F, with(rest, L_X, 0.45F, L_Z, -0.9F, L_F, -1.1F, TWIST, -0.65F, GRIP, -0.25F),
						28F, with(rest, L_X, -1.05F, L_Z, 0.15F, L_F, 0, TWIST, 0.5F, LEAN, 0.6F, LEG_L, -0.7F, SHIN_L, 0.9F, LEG_R, 0.4F, DROP, 4, GRIP, 0.1F), 31F, with(rest, L_X, -1.05F, L_Z, 0.15F, L_F, 0, TWIST, 0.5F, LEAN, 0.5F, LEG_L, -0.6F, SHIN_L, 0.8F, GRIP, 1.1F), 42F, got, 56F, got, 61F, with(got, L_X, -1.9F, L_F, -0.9F, LEAN, -0.15F), 65F, with(rest, L_X, -0.9F, L_F, 0, LEAN, 0.5F, TWIST, 0.4F, GRIP, -0.2F, JAW, 0.5F), 74F, rest);
			}
			case HURL -> keys(into, 0F, rest, 11F, with(rest, L_X, -0.75F, L_Z, 0.1F, L_F, 0.05F, LEAN, 0.9F, LEG_L, -0.9F, SHIN_L, 1.2F, LEG_R, 0.3F, SHIN_R, 0.6F, DROP, 8, GRIP, 0.9F), 15F, with(rest, L_X, -0.7F, L_Z, 0.1F, L_F, 0, LEAN, 0.85F, LEG_L, -0.9F, SHIN_L, 1.2F, LEG_R, 0.3F, SHIN_R, 0.6F, DROP, 8, GRIP, 0.9F), 28F, with(left, LEAN, -0.35F, L_X, -3.0F, GRIP, 0.8F), 34F, with(rest, L_X, -1.3F, L_F, 0, LEAN, 0.55F, TWIST, 0.5F, LEG_L, -0.6F, SHIN_L, 0.6F, GRIP, -0.2F, JAW, 0.7F), 54F, rest);
			case CHARGE -> {
				float[] set = with(rest, LEAN, 0.75F, HEAD, -0.5F, R_X, -0.9F, R_F, -0.3F, L_X, 0.3F, L_Z, -0.6F, LEG_L, 0.45F, SHIN_L, 0.5F, LEG_R, -0.6F - 0.25F * Math.max(0, Mth.sin(into * 0.63F)), SHIN_R, 0.9F, DROP, 4, JAW, 0.5F);
				if (into < 36) {
					yield keys(into, 0F, rest, 12F, set, 36F, set);
				}
				float run = Mth.sin(into * 0.63F);
				yield with(rest, LEAN, 0.7F, HEAD, -0.45F, R_X, -1.35F + 0.1F * run, R_Z, -0.35F, R_F, -0.5F, L_X, 0.5F + 0.5F * run, L_Z, -0.4F, LEG_R, 0.85F * run, LEG_L, -0.85F * run, SHIN_R, 0.5F + 0.4F * run, SHIN_L, 0.5F - 0.4F * run, DROP, 2 + 2 * Math.abs(run), JAW, 0.8F, TWIST, 0.2F * run);
			}
			case POUR -> {
				float[] wide = with(rest, R_X, 0.35F, R_Z, 0.9F, L_X, 0.35F, L_Z, -0.95F, L_F, -0.2F, LEAN, -0.25F, HEAD, -0.4F, JAW, 1, LEG_R, -0.35F, LEG_L, 0.35F, SHIN_R, 0.4F, GRIP, -0.2F);
				float shiver = 0.025F * Mth.sin(t * 2.2F);
				float[] out = with(wide, LEAN, 0.28F + shiver, HEAD, -0.3F, R_X, 0.6F + shiver, L_X, 0.6F - shiver);
				yield keys(into, 0F, rest, 20F, wide, 28F, wide, 32F, out, 88F, out, 104F, rest);
			}
			case CAST -> keys(into, 0F, rest, 16F, both, 26F, both, 30F, bothDown, 68F, with(bothDown, HEAD, -0.3F, LEAN, 0.8F + 0.02F * Mth.sin(t * 0.8F)), 74F, with(rest, L_X, -1.7F, L_Z, -0.7F, LEAN, -0.1F, HEAD, -0.2F, GRIP, -0.2F), 86F, rest);
			case RAIN -> {
				float[] up = with(rest, R_X, -2.75F + 0.04F * Mth.sin(t * 0.7F), R_Z, 0.5F, L_X, -2.8F - 0.04F * Mth.sin(t * 0.7F), L_Z, -0.5F, L_F, -0.1F, LEAN, -0.25F, HEAD, -0.55F, JAW, 1, GRIP, -0.2F, LEG_R, -0.2F, LEG_L, 0.2F);
				yield keys(into, 0F, rest, 14F, with(rest, LEAN, 0.6F, R_X, 0.2F, L_X, 0.3F, LEG_R, -0.5F, SHIN_R, 0.8F, LEG_L, -0.3F, SHIN_L, 0.7F, DROP, 4), 25F, up, 104F, up, 120F, rest);
			}
			case REMAKE -> {
				if (walk > 0.01F) {
					yield rest;
				}
				// A blow every second and a half, at himself.
				float beat = into % 30;
				float[] down = with(kneel(t, 1), L_X, -1.2F, L_F, -1.3F, L_Z, 0.3F, HEAD, 0.5F);
				yield keys(beat, 0F, with(down, R_X, -1.25F, R_Z, -0.75F, R_F, -1.1F, LEAN, 0.6F), 6F, with(down, R_X, -1.25F, R_Z, -0.7F, R_F, -1.0F), 22F, with(down, R_X, -1.6F, R_Z, 0.5F, R_F, -0.6F, LEAN, 0.25F, TWIST, 0.4F), 30F, with(down, R_X, -1.25F, R_Z, -0.75F, R_F, -1.1F, LEAN, 0.6F));
			}
			case CRACKED -> {
				float shake = 0.03F * Mth.sin(t * 1.9F);
				float[] down = with(kneel(t, 1), R_X, -0.15F, R_Z, 0.35F, L_X, -0.25F, L_Z, -0.45F, L_F, -0.15F, LEAN, 0.7F + shake, HEAD, 0.5F, TILT, 0.25F + shake, JAW, 0.5F);
				yield keys(into, 0F, rest, 5F, with(rest, LEAN, -0.4F, HEAD, -0.5F, R_X, -0.6F, R_Z, 0.9F, L_X, -0.8F, L_Z, -1.1F, JAW, 1, LEG_R, 0.3F, LEG_L, -0.3F), 15F, down, 84F, down, 100F, rest);
			}
			case DONE -> {
				float[] down = with(kneel(t, 1), R_X, -0.1F, R_Z, 0.2F);
				float[] up = with(down, LEAN, 0.3F, HEAD, -0.3F, TILT, 0.3F);
				float[] give = with(down, LEAN, 0.5F, HEAD, 0.15F, TILT, 0.25F, L_X, -1.15F, L_F, -0.25F, L_Z, -0.05F, GRIP, -0.1F);
				yield keys(into, 0F, rest, 8F, with(rest, LEAN, -0.3F, HEAD, -0.4F, L_X, -0.9F, L_Z, -0.9F, R_Z, 0.7F, JAW, 1), 30F, down, 48F, down, 58F, up, 96F, up, 116F, give, 144F, give, 166F, with(kneel(0, 0), LEAN, 0.75F, HEAD, 0.7F, L_X, -0.9F), 190F, with(kneel(0, 0), LEAN, 0.78F, HEAD, 0.72F, L_X, -0.9F));
			}
			default -> rest;
		};
	}

	public static void mould(GeoModel m, float[] p, float t, float look, float pitch, int gone, boolean open) {
		m.bone("hips").y += p[DROP];
		m.bone("hips").yRot = p[TWIST] * 0.2F;
		m.bone("body").xRot = p[LEAN] * 0.4F;
		m.bone("body").yRot = p[TWIST] * 0.3F;
		m.bone("chest").xRot = p[LEAN] * 0.6F;
		m.bone("chest").yRot = p[TWIST] * 0.5F;
		m.bone("head").xRot = p[HEAD] - p[LEAN] * 0.5F + pitch;
		m.bone("head").yRot = look - p[TWIST] * 0.6F;
		m.bone("head").zRot = p[TILT];
		m.bone("jaw").xRot = Math.max(0, p[JAW]) * 0.45F;
		m.bone("arm_right").xRot = p[R_X] - p[LEAN] * 0.6F;
		m.bone("arm_right").yRot = p[R_Y];
		m.bone("arm_right").zRot = p[R_Z];
		m.bone("fore_right").xRot = p[R_F];
		m.bone("arm_left").xRot = p[L_X] - p[LEAN] * 0.6F;
		m.bone("arm_left").yRot = p[L_Y];
		m.bone("arm_left").zRot = p[L_Z];
		m.bone("fore_left").xRot = p[L_F];
		m.bone("fingers").zRot = p[GRIP] * 0.9F;
		m.bone("thumb").xRot = -p[GRIP] * 0.3F;
		m.bone("leg_right").xRot = p[LEG_R];
		m.bone("leg_left").xRot = p[LEG_L];
		m.bone("leg_right").zRot = 0.08F;
		m.bone("leg_left").zRot = -0.08F;
		m.bone("shin_right").xRot = p[SHIN_R];
		m.bone("shin_left").xRot = p[SHIN_L];
		for (int i = 0; i < FirstTryEntity.PLATES; i++) {
			m.bone("plate" + i).visible = i >= gone && !(i == 2 && open);
		}
	}
}
