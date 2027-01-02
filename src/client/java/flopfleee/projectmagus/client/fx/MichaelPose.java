package flopfleee.projectmagus.client.fx;

import static flopfleee.projectmagus.client.fx.DukePose.*;

import flopfleee.projectmagus.entity.MichaelEntity;
import flopfleee.projectmagus.entity.MichaelEntity.Act;
import net.minecraft.util.Mth;

/** How Michael holds himself: upright, unhurried, and never off balance. Uses the same joints as the other one does, and then wings. */
public final class MichaelPose {
	/** How much the shield faces front, how far the wings are open, how far round him they are, and how hard they are beating. */
	public static final int SHIELD = 18, OPEN = 19, WRAP = 20, BEAT = 21;
	/** How far through a beat the wings are. It only ever adds up, so that beating harder never makes them jump to somewhere else in the beat. */
	public static final int FLAP = 22;
	public static final int CHANNELS = 23;

	private MichaelPose() {
	}

	private static float[] stand(float t, boolean winged) {
		float breath = Mth.sin(t * 0.07F);
		float[] p = new float[CHANNELS];
		p[LEAN] = 0.04F + 0.012F * breath;
		p[R_X] = -0.5F + 0.03F * breath;
		p[R_Z] = 0.2F;
		p[R_F] = -0.85F;
		p[SWORD] = -0.9F;
		if (winged) {
			// Both feet off the floor, one hand low and open.
			p[L_X] = 0.1F;
			p[L_Z] = -0.5F;
			p[L_F] = -0.45F;
			p[LEG_R] = 0.14F + 0.05F * breath;
			p[LEG_L] = -0.22F;
			p[SHIN_R] = 0.35F;
			p[SHIN_L] = 0.5F;
			p[OPEN] = 1;
			p[BEAT] = 0.35F;
		} else {
			p[L_X] = -0.55F - 0.03F * breath;
			p[L_Y] = 0.25F;
			p[L_Z] = -0.05F;
			p[L_F] = -1.0F;
			p[SHIELD] = 1;
			p[TWIST] = 0.22F;
			p[LEG_R] = 0.2F;
			p[LEG_L] = -0.24F;
			p[SHIN_R] = 0.14F;
			p[SHIN_L] = 0.14F;
			p[DROP] = 0.6F;
		}
		return p;
	}

	/** @param t how old he is. @param into how long he has been at it. @param walk how fast he is moving */
	public static float[] of(Act act, float t, float into, int phase, float walk) {
		boolean winged = phase == 3;
		float[] rest = stand(t, winged);
		if (walk > 0.01F && !winged) {
			float step = Mth.sin(t * 0.42F) * Math.min(1, walk * 7);
			rest[LEG_R] = 0.05F + 0.5F * step;
			rest[LEG_L] = -0.05F - 0.5F * step;
			rest[SHIN_R] = 0.4F * Math.max(0, -step) + 0.1F;
			rest[SHIN_L] = 0.4F * Math.max(0, step) + 0.1F;
		} else if (winged) {
			rest[LEAN] += Math.min(0.4F, walk * 0.9F);
		}
		float[] right = with(rest, R_X, -1.5F, R_Y, 0.9F, R_Z, 1.1F, R_F, -0.5F, SWORD, -0.25F, TWIST, 0.95F, L_X, -0.8F, L_Z, 0.1F, LEG_R, 0.35F, LEG_L, -0.35F, SHIN_L, 0.3F);
		float[] acrossed = with(rest, R_X, -1.4F, R_Y, -0.5F, R_Z, -0.95F, R_F, 0F, SWORD, 0.05F, TWIST, -0.95F, LEAN, 0.22F, L_X, 0.35F, L_Z, -0.6F, SHIELD, 0F, LEG_R, -0.5F, SHIN_R, 0.45F, LEG_L, 0.4F);
		float[] up = with(rest, R_X, -2.95F, R_Z, 0.15F, R_F, -0.35F, SWORD, -0.55F, L_X, winged ? -2.7F : -0.9F, L_Z, 0.1F, L_F, -0.5F, LEAN, -0.2F, TWIST, 0.1F);
		float[] down = with(rest, R_X, -0.8F, R_Z, -0.2F, R_F, 0F, SWORD, 0.05F, L_X, winged ? -0.8F : 0.3F, L_Z, winged ? 0.2F : -0.5F, SHIELD, 0F, LEAN, 0.7F, HEAD, -0.2F, LEG_R, -0.85F, SHIN_R, 0.95F, LEG_L, 0.55F, SHIN_L, 0.45F, DROP, 4, TWIST, -0.15F);
		float[] out = with(rest, R_X, -1.55F, R_Y, 0F, R_Z, -0.1F, R_F, 0F, SWORD, 0F, TWIST, -0.6F, LEAN, 0.5F, HEAD, -0.3F, L_X, 0.4F, L_Z, -0.5F, SHIELD, 0F, LEG_R, -0.95F, SHIN_R, 0.7F, LEG_L, 0.75F, SHIN_L, 0.3F, DROP, 2.5F);
		return switch (act) {
			case SWEEP -> keys(into, 0F, rest, 12F, right, 18F, right, 21F, acrossed, 29F, acrossed, 38F, rest);
			case COMBO -> keys(into, 0F, rest, 9F, right, 14F, right, 17F, acrossed, 24F, with(acrossed, TWIST, -1.05F), 30F, with(acrossed, TWIST, -1.1F, LEAN, 0.05F), 33F, with(right, SWORD, 0.1F, R_F, -0.1F, LEAN, 0.2F), 38F, with(right, LEAN, 0.1F), 47F, up, 52F, with(up, LEAN, -0.3F), 55F, down, 68F, down, 80F, rest);
			case THRUST -> keys(into, 0F, rest, 14F, with(rest, R_X, 0.5F, R_Z, 0.35F, R_F, -1.75F, SWORD, -0.25F, TWIST, 0.85F, LEAN, 0.15F, L_X, -1.2F, L_F, -0.3F, LEG_R, 0.5F, LEG_L, -0.6F, SHIN_L, 0.6F, DROP, 2), 27F, with(rest, R_X, 0.6F, R_Z, 0.35F, R_F, -1.85F, SWORD, -0.25F, TWIST, 1F, LEAN, 0.2F, L_X, -1.2F, L_F, -0.3F, LEG_R, 0.6F, LEG_L, -0.7F, SHIN_L, 0.7F, DROP, 3), 30F, out, 38F, out, 50F, rest);
			case BASH -> keys(into, 0F, rest, 13F, with(rest, L_X, 0.1F, L_F, -1.7F, TWIST, -0.7F, LEAN, 0.05F, LEG_L, 0.3F, LEG_R, -0.3F), 17F, with(rest, L_X, 0.15F, L_F, -1.75F, TWIST, -0.8F), 20F, with(rest, L_X, -1.35F, L_Y, 0.1F, L_F, -0.15F, TWIST, 0.75F, LEAN, 0.4F, LEG_L, -0.8F, SHIN_L, 0.6F, LEG_R, 0.5F, R_X, 0.4F), 28F, with(rest, L_X, -1.3F, L_Y, 0.1F, L_F, -0.15F, TWIST, 0.65F, LEAN, 0.3F, LEG_L, -0.7F, SHIN_L, 0.5F, LEG_R, 0.4F, R_X, 0.3F), 38F, rest);
			case GUARD -> {
				float[] behind = winged ? with(rest, WRAP, 1F, OPEN, 0.8F, BEAT, 0F, R_X, -0.6F, R_F, -1.3F, LEAN, 0.15F, HEAD, 0.1F)
						: with(rest, L_X, -1.05F, L_Y, 0.55F, L_F, -0.6F, TWIST, 0.3F, LEAN, 0.2F, R_X, 0.45F, R_Z, 0.5F, R_F, -1.4F, SWORD, -0.4F, LEG_R, 0.5F, SHIN_R, 0.5F, LEG_L, -0.75F, SHIN_L, 0.85F, DROP, 4);
				yield keys(into, 0F, rest, 8F, behind, 48F, behind, 62F, rest);
			}
			case RIPOSTE -> keys(into, 0F, rest, 6F, with(acrossed, LEAN, 0.1F), 10F, with(acrossed, LEAN, 0.1F), 13F, with(right, SWORD, 0.1F, R_F, -0.1F, LEAN, 0.3F, LEG_R, 0.6F, LEG_L, -0.8F, SHIN_L, 0.7F, DROP, 2), 20F, with(right, LEAN, 0.2F), 28F, rest);
			case SPEARS, DAY -> {
				float[] high = with(up, R_X, -3.05F, SWORD, -0.15F, R_F, -0.05F, L_X, winged ? 0.2F : -0.55F, L_Z, winged ? -1F : -0.05F, HEAD, -0.35F, LEAN, -0.1F);
				if (act == Act.DAY) {
					float[] low = with(rest, R_X, -1.15F, R_Z, -0.25F, R_F, 0F, SWORD, 0.1F, L_X, -1.1F, L_Z, 0.35F, L_F, -0.3F, LEAN, 0.35F, TWIST, 0F, BEAT, 0.8F);
					yield keys(into, 0F, rest, 14F, high, 22F, high, 29F, low, 100F, low, 118F, rest);
				}
				yield keys(into, 0F, rest, 11F, high, 66F, high, 86F, rest);
			}
			case KNEEL -> {
				float[] low = with(rest, LEAN, 0.5F + 0.03F * Mth.sin(t * 0.15F), HEAD, 0.3F, R_X, -0.75F, R_F, -0.5F, SWORD, 1.0F, L_X, 0.1F, L_Z, -0.3F, L_F, -0.3F, SHIELD, 0F, LEG_R, -1.5F, SHIN_R, 1.55F, LEG_L, 0.15F, SHIN_L, 1.55F, DROP, 9, TWIST, 0F, OPEN, winged ? 0.45F : 0, BEAT, 0F);
				yield keys(into, 0F, rest, 7F, low, 70F, low, 84F, rest);
			}
			case MIRROR -> {
				float[] leap = with(rest, OPEN, 1F, BEAT, 1F, L_X, 0.2F, L_Z, -0.7F, SHIELD, 0F, LEG_R, 0.2F, SHIN_R, 0.5F, LEG_L, 0F, SHIN_L, 0.3F, DROP, 0);
				// Both hands on the pommel, with the point on the stone.
				float[] watch = with(rest, R_X, -0.75F, R_Z, -0.35F, R_F, -0.55F, SWORD, 1.3F, L_X, -0.3F, L_F, -0.4F, SHIELD, 0.4F, LEAN, 0F, TWIST, 0F, HEAD, 0.2F, LEG_R, 0F, LEG_L, 0F, SHIN_R, 0F, SHIN_L, 0F, DROP, 0);
				yield keys(into, 0F, rest, 6F, leap, 44F, leap, 58F, watch);
			}
			case UNFOLD -> {
				float[] curled = with(rest, WRAP, 1F, OPEN, 0.7F, BEAT, 0F, LEAN, 0.45F, HEAD, 0.5F, L_X, -0.7F, L_F, -1.5F, R_X, -0.5F, R_F, -1.2F, LEG_R, -0.7F, SHIN_R, 1.2F, LEG_L, -0.5F, SHIN_L, 1.1F);
				float[] thrown = with(rest, OPEN, 1.3F, WRAP, -0.25F, BEAT, 0F, LEAN, -0.4F, HEAD, -0.4F, L_X, -0.3F, L_Z, -1.5F, L_F, -0.1F, R_X, -0.3F, R_Z, 1.5F, R_F, -0.1F, SWORD, 0F, TWIST, 0F);
				yield keys(into, 0F, stand(t, false), 20F, curled, 42F, curled, 48F, thrown, 78F, thrown, 96F, rest);
			}
			case DIVE -> {
				float[] aim = with(up, LEAN, 0.1F, BEAT, 1F, HEAD, 0.5F);
				float[] fall = with(rest, R_X, -0.5F, R_Z, -0.3F, R_F, -0.5F, SWORD, 0.9F, L_X, -0.5F, L_Z, 0.3F, L_F, -0.5F, LEAN, 0.5F, OPEN, 0.45F, WRAP, -0.5F, BEAT, 0F, LEG_R, -0.4F, SHIN_R, 1.2F, LEG_L, 0.3F, SHIN_L, 0.9F);
				float[] landed = with(rest, R_X, -0.75F, R_Z, -0.25F, R_F, -0.4F, SWORD, 1.05F, L_X, -0.75F, L_Z, 0.25F, L_F, -0.4F, LEAN, 0.55F, LEG_R, -1.4F, SHIN_R, 1.5F, LEG_L, 0.2F, SHIN_L, 1.4F, DROP, 8, OPEN, 0.9F, BEAT, 0F, WRAP, -0.2F);
				yield keys(into, 0F, rest, 6F, with(rest, BEAT, 1F, LEAN, -0.1F), 28F, with(rest, BEAT, 1F), 36F, aim, 46F, aim, 50F, fall, 53F, fall, 55F, landed, 72F, landed, 88F, rest);
			}
			case PASS -> {
				float[] fly = with(rest, LEAN, 0.55F, BEAT, 1F);
				float[] set = with(rest, R_X, -1.1F, R_Y, 0.7F, R_Z, 1.3F, R_F, -0.2F, SWORD, -0.1F, TWIST, 0.6F, LEAN, 0.5F, HEAD, -0.5F, LEG_R, 0.6F, SHIN_R, 0.7F, LEG_L, 0.4F, SHIN_L, 0.8F, BEAT, 0.5F);
				float[] dash = with(rest, R_X, -1.45F, R_Z, 0.9F, R_F, 0F, SWORD, 0F, TWIST, 0.2F, LEAN, 1.1F, HEAD, -1.0F, LEG_R, 0.9F, LEG_L, 0.8F, SHIN_R, 0.3F, SHIN_L, 0.4F, WRAP, -0.9F, OPEN, 0.8F, BEAT, 0F, L_X, 0.9F);
				yield keys(into, 0F, rest, 8F, fly, 24F, fly, 32F, set, 48F, set, 51F, dash, 62F, dash, 70F, with(rest, LEAN, -0.3F, BEAT, 1F, OPEN, 1.2F), 92F, rest);
			}
			case FEATHERS -> {
				float[] curled = with(rest, WRAP, 1F, OPEN, 0.75F, BEAT, 0F, LEAN, 0.4F, HEAD, 0.35F, L_X, -0.6F, L_F, -1.4F, R_F, -1.3F);
				float[] thrown = with(rest, OPEN, 1.25F, WRAP, -0.2F, BEAT, 0F, LEAN, -0.25F, L_Z, -1.3F, R_Z, 1.2F, R_X, -0.3F, R_F, -0.1F);
				yield keys(into, 0F, rest, 16F, curled, 41F, curled, 45F, thrown, 56F, thrown, 70F, rest);
			}
			case VERDICT -> {
				float[] raised = with(up, L_X, -2.9F, L_Z, -0.5F, R_X, -2.95F, R_Z, 0.4F, SWORD, -0.1F, R_F, 0F, L_F, -0.1F, HEAD, -0.5F, BEAT, 0.7F, OPEN, 1.25F);
				yield keys(into, 0F, rest, 24F, raised, 112F, raised, 119F, with(raised, LEAN, -0.35F), 122F, with(down, DROP, 0, LEG_R, 0.1F, SHIN_R, 0.6F, LEG_L, 0.1F, SHIN_L, 0.5F), 146F, rest);
			}
			case YIELD, GIVE -> {
				// One knee, head down, and the sword flat across both hands.
				float[] knelt = with(rest, LEAN, 0.28F, HEAD, 0.45F, R_X, -0.95F, R_Y, -0.1F, R_Z, -0.1F, R_F, -0.55F, L_X, -0.95F, L_Y, 0.1F, L_Z, 0.1F, L_F, -0.55F, SHIELD, 0F, TWIST, 0F, LEG_R, 0.1F, SHIN_R, 1.5F, LEG_L, -1.5F, SHIN_L, 1.5F, DROP, 9, OPEN, 0.5F, WRAP, -0.1F, BEAT, 0.05F, SWORD, 0F);
				yield act == Act.GIVE ? keys(into, 0F, knelt, 16F, with(knelt, R_X, -1.35F, L_X, -1.35F, R_F, -0.25F, L_F, -0.25F, HEAD, 0.25F), 96F, with(knelt, R_X, -1.35F, L_X, -1.35F, R_F, -0.25F, L_F, -0.25F, HEAD, 0.25F)) : keys(into, 0F, rest, 26F, rest, 44F, knelt);
			}
			default -> rest;
		};
	}

	/** @param armed whether the sword is in his hand, and not being given to anybody */
	public static void mould(GeoModel m, float[] p, float t, float look, float pitch, boolean armed, boolean shielded) {
		m.bone("hips").y += p[DROP];
		m.bone("hips").yRot = p[TWIST] * 0.25F;
		m.bone("body").xRot = p[LEAN] * 0.4F;
		m.bone("body").yRot = p[TWIST] * 0.25F;
		m.bone("chest").xRot = p[LEAN] * 0.6F;
		m.bone("chest").yRot = p[TWIST] * 0.5F;
		m.bone("head").xRot = p[HEAD] - p[LEAN] * 0.6F + pitch;
		m.bone("head").yRot = look - p[TWIST] * 0.7F;
		m.bone("head").zRot = p[TILT];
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
		m.bone("shield").visible = shielded;
		m.bone("shield").xRot = -(p[L_X] + p[L_F] + p[LEAN]) * p[SHIELD];
		m.bone("leg_right").xRot = p[LEG_R];
		m.bone("leg_left").xRot = p[LEG_L];
		m.bone("leg_right").zRot = 0.05F;
		m.bone("leg_left").zRot = -0.05F;
		m.bone("shin_right").xRot = p[SHIN_R];
		m.bone("shin_left").xRot = p[SHIN_L];
		m.bone("skirt_front").xRot = Math.min(0, Math.min(p[LEG_R], p[LEG_L])) * 0.9F - 0.04F;
		m.bone("skirt_back").xRot = Math.max(0, Math.max(p[LEG_R], p[LEG_L])) * 0.8F + 0.06F + 0.03F * Mth.sin(t * 0.08F);
		m.bone("skirt_left").zRot = -0.08F;
		m.bone("skirt_right").zRot = 0.08F;
		for (int i = 0; i < 3; i++) {
			float beat = p[BEAT] * Mth.sin(p[FLAP] - i * 0.45F);
			float trail = p[BEAT] * Mth.sin(p[FLAP] - i * 0.45F - 1.1F);
			float open = p[OPEN];
			// Folded, they hang down his back like a cloak. Open, they go up, out and down.
			float lift = Mth.lerp(open, -1.42F + 0.1F * i, 0.62F - 0.62F * i) + 0.42F * beat * (1 - 0.2F * i);
			float bend = Mth.lerp(open, -0.06F, -0.22F + 0.1F * i) + 0.5F * trail;
			float back = Mth.lerp(Math.min(1, open), 0.05F, 0.28F) - 1.35F * p[WRAP];
			float hook = -0.75F * Math.max(0, p[WRAP]);
			for (int s = -1; s <= 1; s += 2) {
				String side = s < 0 ? "right" : "left";
				m.bone("wing_" + side + i).zRot = -s * lift;
				m.bone("wing_" + side + i).yRot = -s * back;
				m.bone("tip_" + side + i).zRot = -s * bend;
				m.bone("tip_" + side + i).yRot = -s * hook;
			}
		}
	}

	/** How big the sword is, which depends on whether he is still being polite. */
	public static float blade(MichaelEntity michael) {
		return michael.phase() == 3 ? 1.35F : 1;
	}
}
