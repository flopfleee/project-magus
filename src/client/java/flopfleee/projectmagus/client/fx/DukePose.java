package flopfleee.projectmagus.client.fx;

import flopfleee.projectmagus.entity.ArchDukeEntity;
import flopfleee.projectmagus.entity.ArchDukeEntity.Act;
import net.minecraft.util.Mth;

/** How the Arch Duke holds himself. Shared by the real one and by whatever shadow he has borrowed. */
public final class DukePose {
	public static final int R_X = 0, R_Y = 1, R_Z = 2, R_F = 3, L_X = 4, L_Y = 5, L_Z = 6, L_F = 7, LEAN = 8, TWIST = 9, HEAD = 10, TILT = 11, LEG_R = 12, LEG_L = 13, SHIN_R = 14, SHIN_L = 15, DROP = 16, SWORD = 17, JAW = 18, CAPE = 19, CHANNELS = 20;

	private DukePose() {
	}

	private static float[] stand(float t) {
		float breath = Mth.sin(t * 0.07F);
		float[] p = new float[CHANNELS];
		p[R_X] = 0.2F + 0.03F * breath;
		p[R_Z] = 0.22F;
		p[R_F] = -0.25F;
		p[SWORD] = 0.95F;
		p[L_X] = -0.12F - 0.03F * breath;
		p[L_Z] = -0.2F;
		p[L_F] = -0.4F;
		p[LEAN] = 0.06F + 0.015F * breath;
		p[LEG_R] = -0.08F;
		p[LEG_L] = 0.1F;
		p[SHIN_R] = 0.08F;
		p[CAPE] = 0.12F;
		return p;
	}

	/** One hand on the sword, and the other holding up a head that has heard all this before. */
	private static float[] sit(float t) {
		float breath = Mth.sin(t * 0.05F);
		float[] p = new float[CHANNELS];
		p[R_X] = -0.95F;
		p[R_Z] = 0.28F;
		p[R_F] = -0.3F;
		p[SWORD] = 1.22F;
		p[L_X] = -0.75F + 0.02F * breath;
		p[L_Z] = -0.12F;
		p[L_Y] = 0.1F;
		p[L_F] = -2.1F;
		p[LEAN] = -0.03F + 0.01F * breath;
		p[TILT] = -0.16F;
		p[HEAD] = 0.06F;
		p[LEG_R] = -1.5F;
		p[LEG_L] = -1.42F;
		p[SHIN_R] = 1.5F;
		p[SHIN_L] = 1.25F;
		p[CAPE] = -0.05F;
		return p;
	}

	private static float ease(float t) {
		return Draw.easeOut(t);
	}

	/** Moves everything part of the way to somewhere else. */
	private static float[] mix(float[] a, float[] b, float t) {
		float[] out = new float[CHANNELS];
		for (int i = 0; i < CHANNELS; i++) {
			out[i] = Mth.lerp(Mth.clamp(t, 0, 1), a[i], b[i]);
		}
		return out;
	}

	private static float[] with(float[] base, float... pairs) {
		float[] out = base.clone();
		for (int i = 0; i < pairs.length; i += 2) {
			out[(int) pairs[i]] = pairs[i + 1];
		}
		return out;
	}

	/** Through a list of poses, each reached at a given tick. */
	private static float[] keys(float into, Object... keys) {
		float[] last = (float[]) keys[1];
		float from = (Float) keys[0];
		for (int i = 2; i < keys.length; i += 2) {
			float at = (Float) keys[i];
			float[] to = (float[]) keys[i + 1];
			if (into < at) {
				float k = (into - from) / (at - from);
				return mix(last, to, k * k * (3 - 2 * k));
			}
			last = to;
			from = at;
		}
		return last;
	}

	/** @param t how old he is. @param into how long he has been at it. @param walk how fast he is moving */
	public static float[] of(Act act, float t, float into, boolean seated, float walk) {
		float[] rest = seated ? sit(t) : stand(t);
		if (!seated && walk > 0.01F) {
			float step = Mth.sin(t * 0.3F) * Math.min(1, walk * 6);
			rest[LEG_R] += 0.55F * step;
			rest[LEG_L] -= 0.55F * step;
			rest[SHIN_R] += 0.35F * Math.max(0, -step);
			rest[SHIN_L] += 0.35F * Math.max(0, step);
			rest[L_X] += 0.3F * step;
			rest[LEAN] += 0.08F;
			rest[CAPE] = 0.45F;
		}
		float[] up = with(rest, R_X, -2.9F, R_Z, 0.25F, R_F, -0.25F, SWORD, -0.45F, L_X, -2.5F, L_Z, 0.3F, L_F, -0.7F, LEAN, -0.22F, HEAD, 0.15F, JAW, 0.5F);
		return switch (act) {
			case HOOKS -> {
				float pull = Mth.sin(into * 0.48F);
				yield keys(into, 0F, rest, 9F, with(rest, L_X, -1.5F, L_F, -0.2F, L_Z, -0.5F, TILT, 0F, HEAD, 0.1F), 14F, with(rest, L_X, -1.15F + 0.35F * pull, L_F, -0.5F - 0.5F * pull, L_Z, -0.35F, TILT, 0F, LEAN, 0.12F), 70F, with(rest, L_X, -1.15F + 0.35F * pull, L_F, -0.5F - 0.5F * pull, L_Z, -0.35F, LEAN, 0.12F), 84F, rest);
			}
			case PYRE -> keys(into, 0F, rest, 11F, with(rest, L_X, -2.0F, L_Z, 0.9F, L_F, -0.5F, TILT, 0.1F, TWIST, 0.4F, JAW, 0.6F), 17F, with(rest, L_X, -1.35F, L_Z, -1.25F, L_F, 0F, TWIST, -0.4F, LEAN, 0.1F), 50F, with(rest, L_X, -1.35F, L_Z, -1.15F, TWIST, -0.35F), 70F, rest);
			case BRIMSTONE -> keys(into, 0F, rest, 10F, with(rest, L_X, -2.9F, L_Z, -0.3F, L_F, -0.15F, HEAD, -0.45F, TILT, 0F, LEAN, -0.12F, JAW, 0.9F), 80F, with(rest, L_X, -2.75F - 0.15F * Mth.sin(into * 0.4F), L_Z, -0.3F, HEAD, -0.35F, LEAN, -0.12F, JAW, 0.7F), 96F, rest);
			case HURL -> keys(into, 0F, rest, 15F, with(rest, R_X, -2.5F, R_Z, 1.0F, R_F, -1.1F, SWORD, -0.5F, TWIST, 0.65F, LEAN, -0.15F, TILT, 0F, L_X, -1.3F, L_F, -0.1F), 24F, with(rest, R_X, -1.45F, R_Z, -0.35F, R_F, 0F, TWIST, -0.55F, LEAN, 0.35F, L_X, 0.3F, L_F, -0.4F, JAW, 0.7F), 52F, with(rest, R_X, -1.5F, R_Z, 0.1F, R_F, -0.1F, L_X, -0.2F), 64F, rest);
			case RISE -> {
				float[] planted = with(stand(t), R_X, -0.75F, R_F, -0.35F, SWORD, 1.1F, LEAN, 0.5F, HEAD, -0.35F, LEG_R, -0.8F, SHIN_R, 1F, LEG_L, -0.5F, SHIN_L, 0.9F, DROP, 4);
				yield keys(into, 0F, sit(t), 16F, planted, 30F, with(up, LEG_R, -0.1F, LEG_L, 0.1F, JAW, 1F), 36F, with(up, LEG_R, -0.6F, SHIN_R, 1.1F, LEG_L, 0.4F, CAPE, 1.2F), 51F, with(up, LEG_R, -0.8F, SHIN_R, 1.2F, LEG_L, 0.5F, SHIN_L, 0.6F, CAPE, 1.5F), 55F,
						with(stand(t), R_X, -0.55F, R_F, 0F, SWORD, 0.35F, LEAN, 0.75F, LEG_R, -1.2F, SHIN_R, 1.5F, LEG_L, 0.6F, SHIN_L, 0.9F, DROP, 8, HEAD, -0.4F, L_X, 0.5F, L_Z, -0.9F, CAPE, 0.5F), 66F, with(stand(t), DROP, 5, LEAN, 0.45F, LEG_R, -0.9F, SHIN_R, 1.2F, LEG_L, 0.4F, SHIN_L, 0.6F), 76F, stand(t));
			}
			case CLEAVE -> keys(into, 0F, rest, 11F, with(rest, R_X, -1.5F, R_Y, 0.9F, R_Z, 1.1F, R_F, -0.5F, SWORD, -0.15F, TWIST, 0.95F, LEAN, 0.05F, L_X, -0.9F, L_Z, 0.4F, LEG_R, 0.35F, LEG_L, -0.4F, SHIN_L, 0.4F), 15F, with(rest, R_X, -1.5F, R_Y, 0.9F, R_Z, 1.15F, R_F, -0.6F, SWORD, -0.2F, TWIST, 1.05F, LEG_R, 0.35F, LEG_L, -0.4F, SHIN_L, 0.4F),
					19F, with(rest, R_X, -1.35F, R_Y, -0.5F, R_Z, -0.9F, R_F, 0F, SWORD, 0.05F, TWIST, -0.95F, LEAN, 0.3F, L_X, 0.5F, L_Z, -0.8F, LEG_R, -0.5F, SHIN_R, 0.45F, LEG_L, 0.4F, JAW, 0.7F), 28F, with(rest, R_X, -1.0F, R_Z, -0.8F, TWIST, -0.8F, LEAN, 0.25F, LEG_R, -0.4F, LEG_L, 0.3F), 40F, rest);
			case GUILLOTINE -> keys(into, 0F, rest, 14F, up, 21F, with(up, LEAN, -0.34F, R_X, -3.1F), 25F, with(rest, R_X, -0.75F, R_Z, -0.25F, R_F, 0F, SWORD, 0.05F, L_X, -0.75F, L_Z, 0.35F, LEAN, 0.85F, HEAD, -0.3F, LEG_R, -0.9F, SHIN_R, 0.95F, LEG_L, 0.6F, SHIN_L, 0.5F, DROP, 6, JAW, 0.6F, CAPE, 0.8F),
					38F, with(rest, R_X, -0.7F, R_Z, -0.2F, R_F, 0F, SWORD, 0.05F, LEAN, 0.75F, LEG_R, -0.8F, SHIN_R, 0.85F, LEG_L, 0.5F, DROP, 5), 52F, rest);
			case REEL -> keys(into, 0F, rest, 10F, with(rest, L_X, 0.6F, L_Z, -1.0F, L_F, -0.8F, TWIST, -0.6F, LEAN, 0F, LEG_L, 0.3F, LEG_R, -0.3F), 15F, with(rest, L_X, -1.55F, L_Z, 0F, L_F, 0F, TWIST, 0.4F, LEAN, 0.3F, LEG_L, -0.5F, SHIN_L, 0.4F), 20F, with(rest, L_X, -1.5F, L_F, -0.2F, TWIST, 0.3F, LEAN, 0.2F), 30F,
					with(rest, L_X, -0.2F, L_F, -1.5F, TWIST, -0.5F, LEAN, -0.15F, R_X, -1.3F, R_Z, 0.9F, SWORD, 0F), 35F, with(rest, TWIST, -0.5F, R_X, -1.2F, R_Z, -0.7F, SWORD, 0.1F, LEAN, 0.2F), 44F, rest);
			case WHIRL -> {
				float round = into < 14 ? 0 : into < 54 ? (into - 14) / 20 * Mth.TWO_PI : 0;
				float[] low = with(rest, L_X, -0.75F, L_Z, -1.2F, L_F, 0F, LEAN, 0.35F, LEG_R, -0.7F, SHIN_R, 0.9F, LEG_L, 0.5F, SHIN_L, 0.5F, DROP, 4);
				float[] out = keys(into, 0F, rest, 14F, low, 54F, low, 62F, rest);
				out[TWIST] += round > 0 ? 0.5F * Mth.sin(round) : 0;
				yield out;
			}
			case FEED -> keys(into, 0F, rest, 14F, with(rest, L_X, -1.9F, L_Z, -0.7F, L_F, -0.1F, LEAN, -0.1F), 24F, with(rest, L_X, -1.35F, L_Z, -0.6F, L_F, -0.6F, LEAN, -0.25F + 0.04F * Mth.sin(t * 0.5F), HEAD, -0.5F, JAW, 1, R_X, 0.1F, R_Z, 0.7F), 150F, with(rest, L_X, -1.35F, L_Z, -0.6F, L_F, -0.6F, LEAN, -0.25F, HEAD, -0.5F, JAW, 1, R_X, 0.1F, R_Z, 0.7F));
			case KNEEL -> {
				float[] down = with(rest, LEAN, 0.6F + 0.03F * Mth.sin(t * 0.15F), HEAD, 0.45F, R_X, -0.65F, R_F, -0.5F, SWORD, 1.05F, L_X, -0.2F, L_Z, -0.3F, LEG_R, -1.5F, SHIN_R, 1.6F, LEG_L, 0.15F, SHIN_L, 1.6F, DROP, 9, CAPE, 0.1F);
				yield keys(into, 0F, rest, 7F, down, 70F, down, 84F, rest);
			}
			case BREAK -> keys(into, 0F, rest, 16F, with(up, R_X, -2.9F), 30F, with(up, LEAN, -0.35F, JAW, 1), 34F, with(rest, R_X, -0.9F, R_Z, -0.2F, R_F, -0.25F, SWORD, 1.15F, L_X, -0.95F, L_Z, 0.25F, LEAN, 0.7F, LEG_R, -1.3F, SHIN_R, 1.5F, LEG_L, 0.3F, SHIN_L, 1.2F, DROP, 7), 66F, with(rest, R_X, -0.85F, R_Z, -0.2F, R_F, -0.25F, SWORD, 1.15F, LEAN, 0.6F, LEG_R, -1.3F, SHIN_R, 1.5F, LEG_L, 0.3F, SHIN_L, 1.2F, DROP, 7), 84F, rest);
			case TEAR -> {
				if (into > ArchDukeEntity.TEAR_AT + 14) {
					// The same downward blow, over and over, at something that isn't going to move.
					float beat = (into - 1) % ArchDukeEntity.SWINGS;
					yield keys(beat, 0F, with(rest, R_X, -0.7F, R_Z, -0.2F, SWORD, 0.1F, LEAN, 0.45F), 9F, with(rest, R_X, -1.2F, SWORD, 0.3F, LEAN, 0.1F), 20F, with(up, L_X, -0.4F, L_Z, -0.4F), 23F, with(up, L_X, -0.4F, L_Z, -0.4F), 26F, with(rest, R_X, -0.7F, R_Z, -0.2F, SWORD, 0.1F, LEAN, 0.45F));
				}
				yield keys(into, 0F, rest, 14F, with(rest, L_X, -1.6F, L_F, 0F, LEAN, 0.3F, HEAD, 0.1F), 21F, with(rest, L_X, -1.65F, L_F, 0F, LEAN, 0.4F, JAW, 1), 27F, with(rest, L_X, -2.2F, L_Z, -0.9F, L_F, -1.2F, LEAN, -0.3F, HEAD, -0.3F, JAW, 1), 36F, rest);
			}
			case HELD, RIPPED -> {
				float strain = 0.05F * Mth.sin(t * 0.9F) + 0.03F * Mth.sin(t * 2.3F);
				float pain = act == Act.RIPPED ? ease(into / 20) : 0;
				float[] held = with(rest, R_X, -0.3F + strain, R_Z, 1.45F, R_F, -0.35F, SWORD, 1.0F, L_X, -0.3F - strain, L_Z, -1.45F, L_F, -0.35F, LEAN, -0.12F - 0.3F * pain + strain, HEAD, -0.15F - 0.55F * pain, JAW, 0.5F + 0.8F * pain, LEG_R, -0.2F, SHIN_R, 1.75F, LEG_L, 0.1F, SHIN_L, 1.55F, DROP, 9, TILT, 2 * strain, CAPE, 0.2F);
				yield act == Act.RIPPED ? held : keys(into, 0F, rest, 14F, held);
			}
			default -> rest;
		};
	}

	public static void mould(GeoModel m, float[] p, float t, float look, float pitch, boolean armed) {
		float breath = Mth.sin(t * 0.07F);
		m.bone("hips").y += p[DROP];
		m.bone("hips").yRot = p[TWIST] * 0.25F;
		m.bone("body").xRot = p[LEAN] * 0.4F;
		m.bone("body").yRot = p[TWIST] * 0.25F;
		m.bone("chest").xRot = p[LEAN] * 0.6F + 0.012F * breath;
		m.bone("chest").yRot = p[TWIST] * 0.5F;
		m.bone("head").xRot = p[HEAD] - p[LEAN] * 0.6F + pitch;
		m.bone("head").yRot = look - p[TWIST] * 0.7F;
		m.bone("head").zRot = p[TILT] + 0.02F * Mth.sin(t * 0.043F);
		m.bone("jaw").xRot = Math.max(0, p[JAW]) * 0.6F;
		m.bone("arm_right").xRot = p[R_X];
		m.bone("arm_right").yRot = p[R_Y];
		m.bone("arm_right").zRot = p[R_Z];
		m.bone("fore_right").xRot = p[R_F];
		m.bone("arm_left").xRot = p[L_X];
		m.bone("arm_left").yRot = p[L_Y];
		m.bone("arm_left").zRot = p[L_Z];
		m.bone("fore_left").xRot = p[L_F];
		m.bone("sword").xRot = p[SWORD];
		m.bone("sword").visible = armed;
		m.bone("leg_right").xRot = p[LEG_R];
		m.bone("leg_left").xRot = p[LEG_L];
		m.bone("leg_right").zRot = 0.06F;
		m.bone("leg_left").zRot = -0.06F;
		m.bone("shin_right").xRot = p[SHIN_R];
		m.bone("shin_left").xRot = p[SHIN_L];
		// Whatever the wrist is doing, the chain hangs.
		float arm = p[L_X] + p[L_F] + p[LEAN];
		for (int j = 0; j < 6; j++) {
			m.bone("link" + j).xRot = (j == 0 ? -arm : 0) + 0.12F * Mth.sin(t * 0.11F - j * 0.8F);
			m.bone("link" + j).zRot = (j == 0 ? -p[L_Z] : 0) + 0.1F * Mth.cos(t * 0.09F - j * 0.7F);
		}
		float sit = Mth.clamp(-Math.min(p[LEG_R], p[LEG_L]), 0, 1.5F);
		m.bone("coat_front").xRot = -sit * 0.96F + 0.03F * breath;
		m.bone("hem_front").xRot = sit * 0.9F + 0.06F * Mth.sin(t * 0.09F);
		m.bone("coat_back").xRot = 0.08F + Math.max(0, Math.max(p[LEG_R], p[LEG_L])) * 0.5F + 0.03F * Mth.sin(t * 0.08F);
		m.bone("hem_back").xRot = 0.1F + 0.08F * Mth.sin(t * 0.08F - 1);
		m.bone("coat_left").zRot = -0.1F;
		m.bone("coat_right").zRot = 0.1F;
		m.bone("coat_left").xRot = m.bone("coat_right").xRot = -sit * 0.5F;
		for (int j = 0; j < 4; j++) {
			m.bone("cape" + j).xRot = (j == 0 ? 0.06F - p[LEAN] * 0.8F : 0) + p[CAPE] * (j == 0 ? 0.8F : 0.22F) + (0.03F + 0.03F * j) * Mth.sin(t * 0.085F - j * 0.9F);
		}
	}
}
