package flopfleee.projectmagus.client.fx;

import java.util.Random;
import net.minecraft.util.Mth;

/**
 * The state of the sun and the moon, as this player sees them. Heavenfall takes hold of one, cracks it, and pulls pieces
 * out of it. What is left hangs there in bits for a while, and then drifts back together.
 */
public final class Firmament {
	/** The sun and the moon are both this many pixels across, in the middle of a picture this big. */
	public static final int BODY = 8;
	public static final int PICTURE = 32;
	private static final int LUMPS = 17;
	private static final int BROKEN = 320;
	private static final int MENDING = 90;

	/** One pixel of whatever has been broken: how far it has moved, how it has turned and grown, and what colour it is now. */
	public record Pixel(float x, float y, float turn, float size, float red, float green, float blue, float alpha) {
	}

	/** Which lump each pixel belongs to, and where the middle of each lump is. */
	private static final int[] LUMP = new int[BODY * BODY];
	private static final float[][] MIDDLE = new float[LUMPS][2];
	private static final float[] LEAVES = new float[LUMPS];
	private static final float[] SPIN = new float[LUMPS];

	private static boolean moon;
	private static float grip;
	private static float gripBefore;
	private static int gripped;
	/** Ticks since it broke, or -1. */
	private static int broken = -1;

	static {
		Random random = new Random(417);
		for (int i = 0; i < LUMPS; i++) {
			MIDDLE[i][0] = random.nextFloat() * BODY;
			MIDDLE[i][1] = random.nextFloat() * BODY;
			// Ten of them come down, one for every piece that lands. The rest stay up there.
			LEAVES[i] = i < 11 ? 2 + i * 8 : Float.MAX_VALUE;
			SPIN[i] = random.nextFloat() * 2 - 1;
		}
		for (int y = 0; y < BODY; y++) {
			for (int x = 0; x < BODY; x++) {
				double best = Double.MAX_VALUE;
				for (int i = 0; i < LUMPS; i++) {
					double far = Math.hypot(x + 0.5 - MIDDLE[i][0], y + 0.5 - MIDDLE[i][1]);
					if (far < best) {
						best = far;
						LUMP[y * BODY + x] = i;
					}
				}
			}
		}
	}

	private Firmament() {
	}

	public static void tick(boolean anywhere) {
		gripBefore = grip;
		if (!anywhere) {
			grip = 0;
			broken = -1;
			return;
		}
		if (--gripped <= 0) {
			grip = Math.max(0, grip - 0.06F); // let go of before it broke
		}
		if (broken >= 0 && ++broken > BROKEN + MENDING) {
			broken = -1;
		}
	}

	static void grip(boolean lunar, float how) {
		if (broken >= 0 && broken < BROKEN && moon == lunar) {
			return; // already in pieces
		}
		if (moon != lunar) {
			grip = 0;
			broken = -1;
		}
		moon = lunar;
		grip = Mth.clamp(how, 0, 1);
		gripped = 3;
	}

	static void shatter(boolean lunar) {
		if (gripped > 0 || broken < 0) {
			if (moon == lunar && broken >= 0 && broken < BROKEN) {
				return;
			}
			moon = lunar;
			broken = 0;
			gripped = 0;
			grip = 0;
		}
	}

	/** Whether to draw this one in pieces. */
	public static boolean touched(boolean lunar) {
		return lunar == moon && (broken >= 0 || grip > 0 || gripBefore > 0);
	}

	private static float together(float age) {
		return age <= BROKEN ? 0 : Mth.clamp((age - BROKEN) / MENDING, 0, 1);
	}

	/** How much of the glow round it is left. */
	public static float halo(float partial) {
		if (broken < 0) {
			return 1 + 0.9F * Mth.lerp(partial, gripBefore, grip);
		}
		float age = broken + partial;
		return Mth.lerp(together(age), 0.75F + 1.6F * Math.max(0, 1 - age / 12), 1);
	}

	/** @param index which pixel, counting along each row from the top */
	public static Pixel pixel(int index, float partial) {
		int px = index % BODY;
		int py = index / BODY;
		int lump = LUMP[index];
		float fromMiddle = (float) Math.hypot(px + 0.5 - BODY / 2F, py + 0.5 - BODY / 2F) / (BODY / 2F);
		boolean edge = edge(px, py);
		float held = Mth.lerp(partial, gripBefore, grip);
		if (broken < 0) {
			// Light spreads out from the middle, and the seams open behind it.
			float lit = Mth.clamp((held * 1.7F - fromMiddle) * 2.2F, 0, 1);
			float flicker = 0.85F + 0.15F * Mth.sin(held * 90 + index * 1.7F);
			float seam = edge ? lit : 0;
			float shake = lit * 0.12F * Mth.sin(held * 140 + lump * 2.4F);
			float[] c = colour(edge, lit * flicker);
			return new Pixel((MIDDLE[lump][0] - BODY / 2F) * 0.05F * lit + shake, (MIDDLE[lump][1] - BODY / 2F) * 0.05F * lit, 0, 1 - 0.1F * seam, c[0], c[1], c[2], 1);
		}
		float age = broken + partial;
		float whole = together(age);
		float mend = whole * whole * (3 - 2 * whole);
		float apart = (0.28F * Draw.easeOut(age / 10) + 0.0007F * Math.min(age, BROKEN)) * (1 - mend);
		float x = (MIDDLE[lump][0] - BODY / 2F) * apart;
		float y = (MIDDLE[lump][1] - BODY / 2F) * apart;
		float turn = SPIN[lump] * (0.35F * Draw.easeOut(age / 14) + 0.0022F * Math.min(age, BROKEN)) * (1 - mend);
		float size = 1;
		float alpha = 1;
		float gone = Mth.clamp((age - LEAVES[lump]) / 12, 0, 1);
		if (gone > 0) {
			// It gets bigger before it goes: it is on its way down.
			size = 1 + 1.6F * gone;
			x += (MIDDLE[lump][0] - BODY / 2F) * 0.9F * gone;
			y += (MIDDLE[lump][1] - BODY / 2F) * 0.9F * gone;
			alpha = 1 - gone * gone;
			if (whole > 0) {
				size = 1;
				x = (MIDDLE[lump][0] - BODY / 2F) * 0.5F * (1 - mend);
				y = (MIDDLE[lump][1] - BODY / 2F) * 0.5F * (1 - mend);
				alpha = mend;
			}
		}
		float heat = (0.35F + 0.65F * Math.max(0, 1 - age / 40)) * (1 - mend);
		float[] c = colour(edge, heat);
		return new Pixel(x, y, turn, size, c[0], c[1], c[2], alpha);
	}

	/** Where the pixel's lump turns about, counted in pixels from the middle of the picture. */
	public static float[] pivot(int index) {
		float[] middle = MIDDLE[LUMP[index]];
		return new float[] {middle[0] - BODY / 2F, middle[1] - BODY / 2F};
	}

	private static boolean edge(int x, int y) {
		int mine = LUMP[y * BODY + x];
		return x + 1 < BODY && LUMP[y * BODY + x + 1] != mine || y + 1 < BODY && LUMP[(y + 1) * BODY + x] != mine;
	}

	/** The sun cracks red. The moon cracks violet, and there is fire inside. */
	private static float[] colour(boolean edge, float heat) {
		float[] to = moon ? edge ? new float[] {2.4F, 1.15F, 0.7F} : new float[] {1.55F, 1.4F, 2.2F} : edge ? new float[] {0.75F, 0.16F, 0.04F} : new float[] {1, 0.68F, 0.36F};
		return new float[] {Mth.lerp(heat, 1, to[0]), Mth.lerp(heat, 1, to[1]), Mth.lerp(heat, 1, to[2])};
	}
}
