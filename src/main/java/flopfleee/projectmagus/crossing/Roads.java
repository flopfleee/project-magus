package flopfleee.projectmagus.crossing;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** How the Crossing is laid out: one crossroads in the middle of every square, and a road from each of them to the four next to it. */
public final class Roads {
	/** From one crossroads to the next. */
	public static final int SQUARE = 96;
	/** Roughly how high up all of it is, and how far down somebody can go before they come round again. */
	public static final int FLOOR = 100, BOTTOM = 24;
	/** How much ground the two big ones have. */
	public static final int MARKET = 43, COURT = 38;
	/** How far the Collector will let anybody go. */
	public static final double RING = 27;
	private static volatile int marketA = 3, marketB = 2, courtA = 5, courtB = 2;

	private Roads() {
	}

	static void settle(long seed) {
		java.util.Random random = new java.util.Random(seed * 0x5DEECE66DL + 311);
		double a = random.nextDouble() * Math.PI * 2;
		marketA = (int) Math.round(Math.cos(a) * 3.6);
		marketB = (int) Math.round(Math.sin(a) * 3.6);
		int way = random.nextInt(4);
		// Two along from the market, and never back towards where everybody comes in.
		for (int i = 0; i < 4; i++, way = (way + 1) % 4) {
			courtA = marketA + new int[]{2, -2, 0, 0}[way];
			courtB = marketB + new int[]{0, 0, 2, -2}[way];
			if (Math.hypot(courtA, courtB) > Math.hypot(marketA, marketB) + 0.5) {
				break;
			}
		}
	}

	/** Where the two big ones are, for whoever wasn't there when it was decided. */
	public static java.util.List<Integer> plan() {
		return java.util.List.of(marketA, marketB, courtA, courtB);
	}

	public static void plan(java.util.List<Integer> plan) {
		if (plan != null && plan.size() == 4) {
			marketA = plan.get(0);
			marketB = plan.get(1);
			courtA = plan.get(2);
			courtB = plan.get(3);
		}
	}

	public static int square(double x) {
		return Math.floorDiv(Mth.floor(x), SQUARE);
	}

	/** The middle of a square, going either way. */
	public static int middle(int a) {
		return a * SQUARE + SQUARE / 2;
	}

	public static boolean market(int a, int b) {
		return a == marketA && b == marketB;
	}

	public static boolean court(int a, int b) {
		return a == courtA && b == courtB;
	}

	public static BlockPos market() {
		return new BlockPos(middle(marketA), FLOOR, middle(marketB));
	}

	public static BlockPos court() {
		return new BlockPos(middle(courtA), FLOOR, middle(courtB));
	}

	static int hash(int x, int z, int salt) {
		int h = x * 374761393 + z * 668265263 + salt * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}

	/** How high the road is where two of them meet. */
	public static int height(int a, int b) {
		return a == 0 && b == 0 || market(a, b) || court(a, b) ? FLOOR : FLOOR - 7 + hash(a, b, 3) % 15;
	}

	/** Standing at a crossroads, just off the middle of it. */
	public static Vec3 at(int a, int b) {
		return new Vec3(middle(a) + 0.5, height(a, b), middle(b) + 0.5);
	}

	/** Where a door goes. It is always the same place, and it always comes back. */
	public static int[] through(int a, int b) {
		// Doors come in pairs, which swap one square with another a few along.
		int wide = 7, i = Math.floorMod(a, wide), j = Math.floorMod(b, wide), base = hash(a - i, b - j, 9) % 48 + 1;
		int n = wide * wide, from = i * wide + j, to = Math.floorMod(base - from, n);
		return new int[]{a - i + to / wide, b - j + to % wide};
	}
}
