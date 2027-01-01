package flopfleee.projectmagus.hell;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * An island of black stone over a sea of fire, with a throne at one end of it. Built a slice at a time while its guest is
 * still on the way down. Near the end of the fight most of the floor falls in, and what is left is {@link #ISLANDS}.
 */
public final class HellArena {
	/** The height people stand at. */
	public static final int FLOOR = 64;
	public static final double RADIUS = 27;
	/** Below this, somebody has fallen off. */
	public static final double LOST = PrivateLevel.SEA + 5;
	private static final int EACH_SIDE = 31;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	public static final Vec3 CENTRE = new Vec3(0.5, FLOOR, 0.5);
	public static final Vec3 ARRIVAL = new Vec3(0.5, FLOOR, 15.5);
	/** Where the Duke's feet would be if he was standing rather than sitting. */
	public static final Vec3 THRONE = new Vec3(0.5, FLOOR + 4.75, -23.4);
	private static final int DAIS = 6;

	/** x, z and radius of what the last of the fight is fought on. */
	public static final double[][] ISLANDS = new double[9][];
	/** How many chains go up into the sky, each from the top of a pillar. */
	public static final int CHAINS = 8;
	/** The underside of the wheel they all go up to, and how wide it is. */
	private static final int WHEEL = 119;
	private static final double WHEEL_RADIUS = 12;
	/** The rock the wheel is bolted to. */
	private static final double ROCK_RADIUS = 23;

	private static double chainAngle(int i) {
		return Math.PI / 8 + i * Math.PI / 4;
	}

	private static int pillarX(int i) {
		return (int) Math.round(Math.cos(chainAngle(i)) * 25.5);
	}

	private static int pillarZ(int i) {
		return (int) Math.round(Math.sin(chainAngle(i)) * 25.5);
	}

	/** The block a chain is fixed to at the bottom, for as long as it is there. */
	public static BlockPos foot(int i) {
		return new BlockPos(pillarX(i), FLOOR + 12, pillarZ(i));
	}

	/** Where a chain is fixed at the top. */
	public static Vec3 anchor(int i) {
		return new Vec3(0.5 + Math.cos(chainAngle(i)) * WHEEL_RADIUS, WHEEL + 0.4, 0.5 + Math.sin(chainAngle(i)) * WHEEL_RADIUS);
	}

	/** Where each totem stands. */
	public static final Vec3[] TOTEMS = new Vec3[4];

	static {
		ISLANDS[0] = new double[] {0.5, 0.5, 11};
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			ISLANDS[i + 1] = new double[] {0.5 + Math.cos(a) * 21, 0.5 + Math.sin(a) * 21, i % 2 == 1 ? 6.5 : 6};
		}
		for (int i = 0; i < 4; i++) {
			double a = Math.PI / 4 + i * Math.PI / 2;
			TOTEMS[i] = new Vec3(0.5 + Math.cos(a) * 22, FLOOR, 0.5 + Math.sin(a) * 22);
		}
	}

	private final ServerLevel level;
	private final RandomSource random = RandomSource.create(666);
	private int column;
	private boolean ready;
	/** How far the floor has fallen in, from 0 to 1. */
	private double fallen;

	public HellArena(ServerLevel level) {
		this.level = level;
	}

	private static boolean onIsland(double x, double z, double margin) {
		for (double[] island : ISLANDS) {
			if (Mth.length(x - island[0], z - island[1]) <= island[2] + margin) {
				return true;
			}
		}
		return false;
	}

	/** The one with the steps of the throne on it, where there is no room for anybody. */
	private static boolean taken(double[] island) {
		return island[1] < -18;
	}

	/** The nearest place to there that is still floor, and far enough from the edge of it. */
	public static Vec3 safe(Vec3 from, boolean broken) {
		if (!broken) {
			Vec3 out = new Vec3(from.x - 0.5, 0, from.z - 0.5);
			Vec3 at = out.length() < RADIUS - 3 ? new Vec3(from.x, FLOOR, from.z) : CENTRE.add(out.normalize().scale(RADIUS - 4));
			return at.z < -14 && Math.abs(at.x) < 10 ? new Vec3(at.x, FLOOR, -14) : at;
		}
		Vec3 best = CENTRE;
		double least = Double.MAX_VALUE;
		for (double[] island : ISLANDS) {
			if (taken(island)) {
				continue;
			}
			Vec3 middle = new Vec3(island[0], FLOOR, island[1]);
			Vec3 out = from.subtract(middle).multiply(1, 0, 1);
			Vec3 at = out.length() <= island[2] - 2 ? new Vec3(from.x, FLOOR, from.z) : middle.add(out.normalize().scale(island[2] - 2));
			double distance = at.subtract(from).horizontalDistance();
			if (distance < least) {
				least = distance;
				best = at;
			}
		}
		return best;
	}

	/** The far side of the arena from there, and somewhere that will still be there once the floor has gone. */
	public static Vec3 across(Vec3 from) {
		Vec3 best = CENTRE;
		double most = 0;
		for (double[] island : ISLANDS) {
			Vec3 at = new Vec3(island[0], FLOOR, island[1]);
			at = at.add(CENTRE.subtract(at).normalize().scale(3)); // clear of whatever is left of a totem
			double away = at.subtract(from).horizontalDistance();
			if (!taken(island) && away > most && away < 30) {
				most = away;
				best = at;
			}
		}
		return best;
	}

	private void set(int x, int y, int z, BlockState state) {
		level.setBlock(new BlockPos(x, y, z), state, QUIET);
	}

	/** Whether the ground it goes on is there yet. Building before then would hold up the whole server while it was made. */
	boolean ready() {
		if (!ready) {
			int reach = (EACH_SIDE >> 4) + 1;
			for (int x = -reach; x <= reach; x++) {
				for (int z = -reach; z <= reach; z++) {
					if (level.getChunkSource().getChunkNow(x, z) == null) {
						return false;
					}
				}
			}
			ready = true;
		}
		return true;
	}

	/** Builds some more of it. @return whether it is finished */
	boolean build(int columns) {
		int side = EACH_SIDE * 2 + 1;
		for (int i = 0; i < columns && column < side * side; i++, column++) {
			column(column % side - EACH_SIDE, column / side - EACH_SIDE);
		}
		if (column == side * side) {
			column++;
			throne();
			pillars();
		}
		return column > side * side;
	}

	void finish() {
		while (!build(1000)) {
			continue;
		}
	}

	private BlockState floor(int x, int z, double r) {
		double angle = Math.atan2(z, x);
		if (Math.abs(r - 25.6) < 0.7 && Mth.positiveModulo(angle, Math.PI / 12) * r < 1.1 || Math.abs(r - 11) < 0.6 && Mth.positiveModulo(angle, Math.PI / 7) * r < 1.1) {
			return Blocks.SHROOMLIGHT.defaultBlockState(); // coals, set into the floor
		}
		if (Math.abs(r - 11) < 0.6 || Math.abs(r - 25.6) < 0.7) {
			return Blocks.GILDED_BLACKSTONE.defaultBlockState();
		}
		if (r < 11) {
			// A star with seven points, which is not a number anybody down here picked by accident.
			double turned = Mth.positiveModulo(angle + Math.PI / 2, Math.PI * 2 / 7) - Math.PI / 7;
			if (Math.abs(r * Math.sin(Math.abs(turned) + 0.9) - 7.4) < 0.55 || r < 1.6) {
				return Blocks.RED_NETHER_BRICKS.defaultBlockState();
			}
		}
		for (Vec3 totem : TOTEMS) {
			double near = Mth.length(x + 0.5 - totem.x, z + 0.5 - totem.z);
			if (Math.abs(near - 3.4) < 0.55) {
				return Blocks.CRYING_OBSIDIAN.defaultBlockState();
			}
		}
		if (r > 11 && Math.abs(Mth.positiveModulo(angle, Math.PI / 4) * r) < 0.9) {
			return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
		}
		float luck = random.nextFloat();
		return (luck < 0.12F ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : luck < 0.22F ? Blocks.BLACKSTONE : luck < 0.28F ? Blocks.BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
	}

	/** A mountain hanging upside down over everything, with a wheel bolted to it for the chains. */
	private void sky(int x, int z, double r) {
		double angle = Math.atan2(z, x);
		double edge = ROCK_RADIUS + 1.6 * Math.sin(angle * 5 + 1) + 0.9 * Math.sin(angle * 11);
		if (r > edge) {
			return;
		}
		double spikes = Math.max(0, Math.sin(x * 0.55 + Math.sin(z * 0.4) * 1.7) * Math.cos(z * 0.5 + Math.sin(x * 0.3)) - 0.35) * 9;
		int low = (int) Math.round(WHEEL + 3 + Math.max(0, r - 14) * 0.7 - (r < 8 ? (8 - r) * 2.4 : 0) - (Math.abs(r - WHEEL_RADIUS) < 2.6 ? 0 : spikes));
		int high = (int) Math.round(WHEEL + 22 - r * r / (edge * edge) * 9);
		for (int y = low; y <= high; y++) {
			if (y > low + 3 && y < high && r < edge - 2) {
				continue; // nobody is ever going to know that it is hollow
			}
			float luck = random.nextFloat();
			set(x, y, z, (y == low && luck < 0.07F ? Blocks.SHROOMLIGHT : luck < 0.095F ? Blocks.MAGMA_BLOCK : luck < 0.5F ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState());
		}
		if (Math.abs(r - WHEEL_RADIUS) < 1.7) {
			boolean bolt = Math.abs(Mth.positiveModulo(angle, Math.PI / 4) - Math.PI / 8) * r < 1.3;
			for (int y = WHEEL; y < low; y++) {
				set(x, y, z, (bolt ? Blocks.GILDED_BLACKSTONE : y == WHEEL ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
			}
		}
	}

	private void column(int x, int z) {
		double r = Math.sqrt(x * x + z * z);
		sky(x, z, r);
		double edge = RADIUS + 0.6 * Math.sin(Math.atan2(z, x) * 9) + 0.5 * Math.sin(Math.atan2(z, x) * 17 + 1);
		if (r > edge) {
			return;
		}
		set(x, FLOOR - 1, z, floor(x, z, r));
		// Underneath, each part that will be left at the end hangs down by itself.
		double deep = 2;
		for (double[] island : ISLANDS) {
			double in = island[2] - Mth.length(x + 0.5 - island[0], z + 0.5 - island[1]);
			if (in > 0) {
				deep = Math.max(deep, 2 + in * 1.5 + random.nextFloat() * 2.5);
			}
		}
		for (int y = 2; y <= deep; y++) {
			float luck = random.nextFloat();
			set(x, FLOOR - y, z, (luck < 0.06F && y > 2 ? Blocks.MAGMA_BLOCK : luck < 0.45F ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState());
		}
	}

	private void throne() {
		BlockState brick = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		BlockState dark = Blocks.BLACKSTONE.defaultBlockState();
		BlockState gold = Blocks.GILDED_BLACKSTONE.defaultBlockState();
		BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
		// Steps up to it, too tall to be meant for people.
		for (int step = 0; step < DAIS; step++) {
			int half = 8 - step / 2;
			for (int x = -half; x <= half; x++) {
				for (int z = -29; z <= -17 - step; z++) {
					boolean coal = z == -17 - step && Math.abs(x) % 6 == 5;
					set(x, FLOOR + step, z, coal ? Blocks.SHROOMLIGHT.defaultBlockState() : z == -17 - step || Math.abs(x) == half ? dark : brick);
				}
			}
		}
		int top = FLOOR + DAIS;
		for (int x = -2; x <= 2; x++) {
			for (int z = -27; z <= -24; z++) {
				set(x, top, z, gold);
			}
			for (int y = 1; y <= 9 - Math.abs(x); y++) {
				set(x, top + y, -27, y == 9 - Math.abs(x) ? gold : dark);
				set(x, top + y, -26, y > 6 ? dark : brick);
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int z = -26; z <= -23; z++) {
				set(side * 3, top, z, dark);
				set(side * 3, top + 1, z, z == -23 ? bone : dark);
			}
			// Ribs, from something that was here before him.
			for (int y = 0; y < 12; y++) {
				int out = 4 + (int) Math.round(2.6 * Math.sin(y * Math.PI / 11));
				set(side * out, top + y, -28, bone);
				set(side * (out + 3), top - 3 + y, -29, bone);
			}
		}
	}

	private void pillars() {
		for (int i = 0; i < CHAINS; i++) {
			int x = pillarX(i);
			int z = pillarZ(i);
			for (int y = 0; y < 13; y++) {
				for (int k = 0; k < 4; k++) {
					set(x + k % 2, FLOOR + y, z + k / 2, (y == 12 ? Blocks.SHROOMLIGHT : y == 0 || y == 11 ? Blocks.CHISELED_POLISHED_BLACKSTONE : y % 5 == 3 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BASALT).defaultBlockState());
				}
			}
		}
	}

	/** Drops everything between the islands into the fire, from the middle outwards. @param to how much of it should be gone by now, from 0 to 1 */
	public void crumble(double to) {
		double from = fallen;
		fallen = Math.max(fallen, to);
		double reach = RADIUS + 3;
		for (int x = -EACH_SIDE; x <= EACH_SIDE; x++) {
			for (int z = -EACH_SIDE; z <= EACH_SIDE; z++) {
				double r = Math.sqrt(x * x + z * z) / reach;
				if (r < from || r >= fallen && fallen < 1 || onIsland(x + 0.5, z + 0.5, 0) || z <= -17 && Math.abs(x) <= 11) {
					continue;
				}
				for (int y = FLOOR + 13; y > PrivateLevel.SEA; y--) {
					BlockPos pos = new BlockPos(x, y, z);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
					}
				}
			}
		}
	}

	public boolean broken() {
		return fallen > 0;
	}
}
