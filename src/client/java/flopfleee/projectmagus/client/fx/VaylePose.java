package flopfleee.projectmagus.client.fx;

import flopfleee.projectmagus.entity.KindVayleEntity.Act;
import net.minecraft.util.Mth;

/** How she carries herself. At first she is being careful not to startle anybody. Later on she isn't. */
public final class VaylePose {
	public static final int R_X = 0, R_Y = 1, R_Z = 2, R_F = 3, L_X = 4, L_Y = 5, L_Z = 6, L_F = 7, LEAN = 8, TWIST = 9, SWAY = 10, HEAD = 11, TILT = 12, TURN = 13, SIT = 14, DROP = 15, BOW = 16, KNIFE = 17, STRIDE = 18, SPIN = 19, CHANNELS = 20;

	private VaylePose() {
	}

	static float[] with(float[] from, float... changes) {
		float[] out = from.clone();
		for (int i = 0; i < changes.length; i += 2) {
			out[(int) changes[i]] = changes[i + 1];
		}
		return out;
	}

	private static float[] stand(float t, int phase) {
		float breath = Mth.sin(t * 0.06F);
		float[] p = new float[CHANNELS];
		if (phase < 3) {
			// Hands held in front of her, as if she were about to offer you something.
			return with(p, R_X, -0.45F + 0.03F * breath, R_Y, -0.35F, R_F, -0.95F, L_X, -0.45F - 0.03F * breath, L_Y, 0.35F, L_F, -0.95F, TILT, 0.1F * Mth.sin(t * 0.03F), SWAY, 0.03F * Mth.sin(t * 0.04F), HEAD, 0.05F);
		}
		return with(p, R_X, -0.25F + 0.04F * breath, R_Z, 0.25F, R_F, -0.45F, L_X, -0.35F, L_Z, -0.3F, L_F, -0.4F, LEAN, 0.24F + 0.02F * breath, HEAD, -0.24F, TWIST, 0.15F, DROP, 2, BOW, 1, KNIFE, 1);
	}

	public static float[] of(Act act, float t, float into, float walk, int phase) {
		float[] rest = stand(t, phase);
		if (walk > 0.02F) {
			float k = Math.min(1, walk * 5);
			rest = with(rest, LEAN, rest[LEAN] + 0.14F * k, STRIDE, phase == 3 ? Mth.sin(t * 0.55F) * k : 0);
		}
		float[] sit = with(new float[CHANNELS], SIT, 1, DROP, 3.5F, R_X, -0.35F, R_Z, 0.1F, R_F, -0.6F, L_X, -0.35F, L_Z, -0.1F, L_F, -0.6F, TILT, 0.12F * Mth.sin(t * 0.035F), SWAY, 0.05F * Mth.sin(t * 0.045F), HEAD, 0.08F);
		float[] open = with(rest, R_X, -1.1F, R_Y, 0, R_Z, 1.15F, R_F, -0.25F, L_X, -1.1F, L_Y, 0, L_Z, -1.15F, L_F, -0.25F, LEAN, -0.08F, TILT, 0.18F, BOW, 0, KNIFE, 0);
		float[] hug = with(open, R_X, -1.35F, R_Z, 0.1F, R_Y, -0.55F, R_F, -0.7F, L_X, -1.35F, L_Z, -0.1F, L_Y, 0.55F, L_F, -0.7F, LEAN, 0.28F, HEAD, 0.25F);
		float[] kneel = with(new float[CHANNELS], SIT, 0.65F, DROP, 13, LEAN, 0.18F, R_X, -0.95F, R_Y, -0.5F, R_F, -1.1F, L_X, -0.95F, L_Y, 0.5F, L_F, -1.1F, HEAD, -0.15F);
		return switch (act) {
			case SIT -> sit;
			case RISE -> into < 22 ? with(sit, HEAD, -0.1F, LEAN, 0.2F) : into < 52 ? with(open, TILT, 0.25F) : rest;
			case EMBRACE -> into < 24 ? open : into < 32 ? with(open, LEAN, -0.25F, HEAD, 0.1F) : into < 48 ? with(open, LEAN, 0.4F, HEAD, -0.3F, R_Z, 0.9F, L_Z, -0.9F) : hug;
			case LULLABY -> with(rest, R_X, -0.95F, R_Y, -0.75F, R_F, -1.25F, L_X, -0.95F, L_Y, 0.75F, L_F, -1.25F, SWAY, 0.17F * Mth.sin(into * 0.12F), TILT, 0.25F * Mth.sin(into * 0.12F), HEAD, 0.25F, BOW, 0, KNIFE, 0);
			case GARDEN -> {
				float beat = Mth.sin(into * 0.39F);
				yield with(rest, R_X, -1.5F - 0.5F * beat, R_Y, 0, R_Z, 0.35F, R_F, -0.3F, L_X, -1.5F + 0.5F * beat, L_Y, 0, L_Z, -0.35F, L_F, -0.3F, TILT, 0.15F * beat);
			}
			case GUESS_WHO -> into < 46 ? with(rest, R_X, -2.0F, R_Y, -0.45F, R_F, -1.35F, L_X, -2.0F, L_Y, 0.45F, L_F, -1.35F, HEAD, 0.15F, BOW, 0, KNIFE, 0) : into < 58 ? with(hug, R_X, -1.7F, L_X, -1.7F, R_F, -0.35F, L_F, -0.35F) : rest;
			case DREAMS -> with(open, R_Z, 1.5F, L_Z, -1.5F, R_X, -0.3F, L_X, -0.3F, SPIN, into < 26 ? into * 14 : 0);
			case THORNS -> {
				float in = into < 14 ? into : (into - 14) % 18;
				boolean up = into < 14 ? true : in > 8 && into < 50;
				yield up ? with(rest, R_X, -2.8F, R_Y, 0, R_Z, 0.1F, R_F, -0.2F, L_X, -2.8F, L_Y, 0, L_Z, -0.1F, L_F, -0.2F, LEAN, -0.15F, BOW, 0, KNIFE, 0) : with(rest, R_X, -0.7F, R_Y, 0, R_Z, 0.1F, R_F, 0, L_X, -0.7F, L_Y, 0, L_Z, -0.1F, L_F, 0, LEAN, 0.5F, HEAD, -0.3F, BOW, 0, KNIFE, 0);
			}
			case WOLVES -> with(rest, R_X, -1.9F, R_Y, -0.5F, R_F, -1.5F, HEAD, -0.25F);
			case SNUFF -> into < 30 ? with(rest, R_X, -1.6F, R_Y, 0, R_F, -0.1F, HEAD, 0.1F) : with(rest, R_X, -1.3F, R_Y, -0.2F, R_F, -0.7F);
			case VOLLEY -> {
				float in = into % 34;
				float pull = into > 102 ? 0 : Mth.clamp(in / 12, 0, 1) * (in > 24 ? 0 : 1);
				yield with(rest, L_X, -1.52F, L_Y, 0.55F, L_Z, 0, L_F, 0, R_X, -1.5F, R_Y, -0.25F, R_Z, 0.1F, R_F, -0.3F - 1.7F * pull, TWIST, -0.7F, TURN, 0.7F, LEAN, 0.05F, HEAD, 0, BOW, 1, KNIFE, 0, DROP, 1);
			}
			case LEAP -> into < 20 ? with(rest, DROP, 9, LEAN, 0.6F, HEAD, -0.5F, R_X, 0.7F, L_X, 0.7F, R_F, -0.2F, L_F, -0.2F, KNIFE, 1) : into < 60 ? with(rest, DROP, 10, LEAN, 0.85F, HEAD, -0.6F, R_X, -0.9F, R_Z, 0.1F, R_F, 0, L_X, 0.5F, L_Z, -0.7F, KNIFE, 1) : rest;
			case HUNT -> {
				if (into < 30) {
					yield with(rest, R_X, -1.5F, R_Y, -0.2F, R_F, -0.9F, TILT, 0.3F, KNIFE, 0, BOW, 0);
				}
				float in = (into - 70) % 38;
				yield in < 19 ? with(rest, DROP, 8, LEAN, 0.55F, HEAD, -0.5F, R_X, 0.6F, R_Z, 0.5F, R_F, -0.5F, L_X, -0.6F, BOW, 0, KNIFE, 1) : with(rest, DROP, 6, LEAN, 0.9F, HEAD, -0.8F, R_X, -1.5F, R_Y, -0.2F, R_F, 0, L_X, 0.9F, L_Z, -0.3F, BOW, 0, KNIFE, 1, STRIDE, Mth.sin(t * 1.1F));
			}
			case PLEAD -> with(kneel, R_X, -1.2F, L_X, -1.2F, HEAD, -0.35F, TILT, 0.1F * Mth.sin(t * 0.05F));
			case WOKEN -> with(kneel, R_X, -2.1F, R_F, -1.5F, L_X, -2.1F, L_F, -1.5F, HEAD, 0.45F, LEAN, 0.45F + 0.04F * Mth.sin(t * 0.9F));
			case GONE -> with(kneel, R_X, -0.4F, R_Y, 0, R_F, -0.5F, L_X, -0.4F, L_Y, 0, L_F, -0.5F, HEAD, into > 90 ? -0.55F : 0.3F, LEAN, 0);
			default -> rest;
		};
	}

	public static void mould(GeoModel m, float[] p, float t, float speed, float look, float pitch, int phase) {
		float sit = p[SIT];
		m.bone("hips").y += p[DROP];
		m.bone("hips").zRot = p[SWAY];
		m.bone("hips").xRot = p[LEAN] * 0.35F;
		m.bone("chest").xRot = p[LEAN] * 0.65F;
		m.bone("chest").yRot = p[TWIST];
		m.bone("head").xRot = p[HEAD] + pitch;
		m.bone("head").yRot = p[TURN] + look;
		m.bone("head").zRot = p[TILT];
		m.bone("arm_right").xRot = p[R_X];
		m.bone("arm_right").yRot = p[R_Y];
		m.bone("arm_right").zRot = p[R_Z];
		m.bone("fore_right").xRot = p[R_F];
		m.bone("arm_left").xRot = p[L_X];
		m.bone("arm_left").yRot = p[L_Y];
		m.bone("arm_left").zRot = p[L_Z];
		m.bone("fore_left").xRot = p[L_F];
		m.bone("sleeve_right").xRot = -0.6F * (p[R_X] + p[R_F]) * 0.6F;
		m.bone("sleeve_left").xRot = -0.6F * (p[L_X] + p[L_F]) * 0.6F;
		float drag = Math.min(0.6F, speed * 1.5F), lap = Mth.sin(t * 0.08F);
		m.bone("skirt").xRot = -1.25F * sit + 0.25F * drag - m.bone("hips").xRot * 0.7F;
		m.bone("skirt2").xRot = 1.1F * sit + 0.45F * drag + 0.02F * lap;
		m.bone("skirt3").xRot = 0.15F * sit + 0.6F * drag + 0.03F * Mth.sin(t * 0.08F - 0.8F);
		m.bone("train").xRot = -0.3F * drag - 0.9F * sit;
		m.bone("train").visible = sit < 0.4F && phase < 3;
		// She hitches it up when she means it.
		m.bone("skirt3").visible = phase < 3;
		m.bone("leg_right").visible = m.bone("leg_left").visible = phase == 3;
		m.bone("leg_right").xRot = -1.25F * sit + 0.9F * p[STRIDE] - 0.03F * p[DROP] * (1 - sit);
		m.bone("leg_left").xRot = -1.25F * sit - 0.9F * p[STRIDE] - 0.05F * p[DROP] * (1 - sit);
		m.bone("shin_right").xRot = 1.1F * sit + 0.5F * Math.max(0, -p[STRIDE]) + 0.1F * p[DROP] * (1 - sit);
		m.bone("shin_left").xRot = 1.1F * sit + 0.5F * Math.max(0, p[STRIDE]) + 0.13F * p[DROP] * (1 - sit);
		float blown = 0.5F * drag + 0.06F * lap;
		m.bone("hair1").xRot = 0.06F - 0.7F * (p[HEAD] + pitch) * (p[HEAD] + pitch > 0 ? 1 : 0.4F) + blown;
		m.bone("hair2").xRot = 0.05F + blown + 0.04F * Mth.sin(t * 0.08F - 0.7F);
		m.bone("hair3").xRot = 0.05F + blown + 0.06F * Mth.sin(t * 0.08F - 1.4F);
		m.bone("mantle").xRot = 0.08F + 0.9F * drag + 0.03F * lap - m.bone("chest").xRot * 0.6F;
		m.bone("mantle2").xRot = 0.06F + 0.5F * drag + 0.05F * Mth.sin(t * 0.08F - 0.9F) + 0.9F * sit;
		m.bone("face_kind").visible = phase == 1;
		m.bone("face_upset").visible = phase == 2;
		m.bone("face_huntress").visible = phase == 3;
		m.bone("flowers").visible = phase < 3;
		m.bone("horn_left").visible = m.bone("horn_right").visible = phase == 3;
		m.bone("bow").visible = p[BOW] > 0.5F;
		m.bone("bow").xRot = -p[L_X] - p[L_F];
		m.bone("knife").visible = p[KNIFE] > 0.5F;
	}
}
