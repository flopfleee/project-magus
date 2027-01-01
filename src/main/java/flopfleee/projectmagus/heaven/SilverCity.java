package flopfleee.projectmagus.heaven;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A square at the top of the Silver City: a round court with the sun set into the floor, a gate at one end, four streets
 * going off to white towers, and nothing underneath any of it but light. Built a little at a time.
 */
public final class SilverCity {
	public static final int FLOOR = 100;
	public static final double RADIUS = 24;
	/** How much of the court is left when he has finished with it. */
	public static final double LEFT = 14.5;
	public static final Vec3 CENTRE = new Vec3(0.5, FLOOR, 0.5);
	public static final Vec3 ARRIVAL = new Vec3(0.5, FLOOR, 17.5);
	/** Where he is standing when somebody arrives. */
	public static final Vec3 GATE = new Vec3(0.5, FLOOR, -15.5);
	/** Where he watches the second part of it from. */
	public static final Vec3 LEDGE = new Vec3(0.5, FLOOR + 13, -24.5);
	/** Below this, somebody has fallen off. */
	public static final double LOST = FLOOR - 14;
	private static final int EACH_SIDE = 62;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	/** x, z, radius and height of each tower. */
	public static final int[][] TOWERS = {
			{44, 0, 7, 62}, {-44, 0, 7, 56}, {0, 46, 7, 50}, {34, 34, 6, 74}, {-34, 34, 5, 66}, {35, -33, 5, 60}, {-34, -34, 6, 80}, {56, 22, 4, 48}, {-55, 24, 4, 54}, {55, -24, 4, 70}, {-56, -20, 4, 46}, {20, 55, 4, 60}, {-22, 54, 4, 68}, {0, -52, 9, 92}, {19, -54, 4, 58}, {-20, -54, 4, 64}};

	private final ServerLevel level;
	private final RandomSource random = RandomSource.create(7);
	private int column;
	private boolean ready;
	private double fallen = RADIUS + 4;

	public SilverCity(ServerLevel level) {
		this.level = level;
	}

	private void set(int x, int y, int z, Block block) {
		set(x, y, z, block.defaultBlockState());
	}

	private void set(int x, int y, int z, BlockState state) {
		level.setBlock(new BlockPos(x, y, z), state, QUIET);
	}

	/** Whether there is anywhere to put it yet. */
	boolean ready() {
		if (!ready) {
			int reach = EACH_SIDE >> 4;
			for (int x = -reach - 1; x <= reach; x++) {
				for (int z = -reach - 1; z <= reach; z++) {
					if (level.getChunkSource().getChunkNow(x, z) == null) {
						return false;
					}
				}
			}
			ready = true;
		}
		return true;
	}

	/** @return whether it is finished */
	boolean build(int columns) {
		int side = EACH_SIDE * 2 + 1;
		for (int i = 0; i < columns && column < side * side; i++, column++) {
			column(column % side - EACH_SIDE, column / side - EACH_SIDE);
		}
		if (column == side * side) {
			column++;
			gate();
		}
		return column > side * side;
	}

	void finish() {
		while (!build(1000)) {
			continue;
		}
	}

	private Block stone(int noise) {
		return noise % 9 == 0 ? Blocks.QUARTZ_BRICKS : noise % 17 == 0 ? Blocks.CALCITE : Blocks.SMOOTH_QUARTZ;
	}

	private void column(int x, int z) {
		double r = Math.sqrt(x * x + z * z);
		int noise = random.nextInt(1000);
		if (r <= RADIUS + 1.5) {
			court(x, z, r, noise);
		} else {
			street(x, z, noise);
		}
		for (int[] tower : TOWERS) {
			double d = Math.sqrt((x - tower[0]) * (x - tower[0]) + (z - tower[1]) * (z - tower[1]));
			if (d <= tower[2] + 0.5) {
				tower(x, z, d, tower, noise);
				return;
			}
		}
	}

	private void court(int x, int z, double r, int noise) {
		int deep = (int) Math.max(1, 9 - r * 0.28 + noise % 3);
		for (int y = 1; y <= deep; y++) {
			set(x, FLOOR - 1 - y, z, noise % 5 == 0 ? Blocks.CALCITE : Blocks.SNOW_BLOCK);
		}
		Block top;
		double a = Math.atan2(z, x);
		double ray = Math.abs(Math.cos(a * 8));
		if (r > RADIUS + 0.4) {
			// The parapet, with gaps where the streets come in.
			boolean gap = Math.min(Math.abs(x), Math.abs(z)) <= 3;
			set(x, FLOOR - 1, z, Blocks.CHISELED_QUARTZ_BLOCK);
			if (!gap) {
				set(x, FLOOR, z, (x + z) % 2 == 0 ? Blocks.QUARTZ_PILLAR : Blocks.DIORITE_WALL);
			}
			return;
		}
		if (r < 2.2) {
			top = Blocks.PEARLESCENT_FROGLIGHT;
		} else if (r < 3.6 || r > 21.4 && r < 22.6) {
			top = Blocks.GOLD_BLOCK;
		} else if (r < 11.5 && ray > 0.55 + r * 0.035) {
			top = Blocks.GOLD_BLOCK; // the rays
		} else if (r > 11.8 && r < 13) {
			top = Blocks.IRON_BLOCK;
		} else if (r > 16.4 && r < 17.3) {
			top = Blocks.POLISHED_DIORITE;
		} else {
			top = stone(noise);
		}
		set(x, FLOOR - 1, z, top);
	}

	/** Silver, as promised. */
	private void street(int x, int z, int noise) {
		int off = Math.min(Math.abs(x), Math.abs(z));
		int along = Math.max(Math.abs(x), Math.abs(z));
		if (off > 3 || along > 54 || z > 0 && Math.abs(x) <= 3 && along > 50) {
			return;
		}
		set(x, FLOOR - 1, z, off == 3 ? Blocks.CHISELED_QUARTZ_BLOCK : noise % 6 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.IRON_BLOCK);
		set(x, FLOOR - 2, z, Blocks.SNOW_BLOCK);
		if (off == 3 && along % 6 == 0) {
			set(x, FLOOR, z, Blocks.QUARTZ_PILLAR);
			set(x, FLOOR + 1, z, Blocks.QUARTZ_PILLAR);
			set(x, FLOOR + 2, z, Blocks.OCHRE_FROGLIGHT);
		} else if (off == 3) {
			set(x, FLOOR, z, Blocks.DIORITE_WALL);
		}
	}

	private void tower(int x, int z, double d, int[] tower, int noise) {
		int radius = tower[2];
		int top = FLOOR - 26 + tower[3];
		int dx = Math.abs(x - tower[0]);
		int dz = Math.abs(z - tower[1]);
		// The root tapers away to nothing, since there is nothing for it to stand on.
		int root = (int) (FLOOR - 44 + d * 4.2);
		for (int y = root; y <= top; y++) {
			boolean band = (y - FLOOR) % 13 == 0;
			double reach = radius + (band ? 0.5 : 0) - 0.5 - Math.max(0, y - FLOOR) * 0.012;
			if (d > reach || d < reach - 1.7 && y < top - 1) {
				continue; // hollow, and nobody will ever know
			}
			boolean window = !band && (dx == 0 || dz == 0) && Math.floorMod(y - FLOOR, 13) >= 4 && Math.floorMod(y - FLOOR, 13) <= 9;
			set(x, y, z, band ? Blocks.GOLD_BLOCK : window ? Blocks.OCHRE_FROGLIGHT : Math.floorMod(y, 13) == 1 ? Blocks.CHISELED_QUARTZ_BLOCK : (noise + y * 31) % 9 == 0 ? Blocks.QUARTZ_BRICKS : (noise + y * 7) % 23 == 0 ? Blocks.IRON_BLOCK : Blocks.SMOOTH_QUARTZ);
		}
		// A spire.
		int spire = radius * 3;
		for (int y = 1; y <= spire; y++) {
			if (d <= (radius - 0.5) * (1 - (double) y / spire)) {
				set(x, top + y, z, y > spire - 3 || d < 0.6 ? Blocks.GOLD_BLOCK : Blocks.IRON_BLOCK);
			}
		}
		if (d < 0.6) {
			set(x, top + spire + 1, z, Blocks.PEARLESCENT_FROGLIGHT);
		}
	}

	/** Two great pillars and an arch, with a ledge across the top. */
	private void gate() {
		for (int side = -1; side <= 1; side += 2) {
			for (int y = 0; y < 13; y++) {
				for (int k = 0; k < 9; k++) {
					int x = side * 8 + k % 3 - 1;
					int z = -25 + k / 3;
					set(x, FLOOR + y, z, y == 0 || y == 12 ? Blocks.CHISELED_QUARTZ_BLOCK : y == 6 ? Blocks.GOLD_BLOCK : k == 4 ? Blocks.SMOOTH_QUARTZ : Blocks.QUARTZ_PILLAR);
				}
			}
		}
		for (int x = -10; x <= 10; x++) {
			for (int z = -26; z <= -22; z++) {
				set(x, FLOOR + 12, z, Math.abs(x) == 10 || z == -26 || z == -22 ? Blocks.GOLD_BLOCK : Blocks.SMOOTH_QUARTZ);
			}
			int arch = (int) Math.round(3.5 * Math.pow(Math.abs(x) / 7.0, 2));
			for (int y = 11; y >= 11 - arch && Math.abs(x) < 7; y--) {
				set(x, FLOOR + y, -24, Blocks.SMOOTH_QUARTZ);
			}
		}
		for (int x = -6; x <= 6; x += 12) {
			set(x, FLOOR + 13, -24, Blocks.PEARLESCENT_FROGLIGHT);
		}
	}

	/** Lets go of the edge of the court, from the outside in. @param to how far from the middle should still be there */
	public void crumble(double to) {
		double from = fallen;
		fallen = Math.min(fallen, Math.max(LEFT, to));
		int reach = (int) RADIUS + 4;
		for (int x = -reach; x <= reach; x++) {
			for (int z = -reach; z <= reach; z++) {
				double r = Math.sqrt(x * x + z * z);
				if (r > from || r <= fallen) {
					continue;
				}
				for (int y = FLOOR + 13; y > FLOOR - 14; y--) {
					BlockPos pos = new BlockPos(x, y, z);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
					}
				}
			}
		}
	}

	public boolean broken() {
		return fallen < RADIUS;
	}

	/** How far out there is still floor. */
	public double edge() {
		return Math.min(RADIUS, fallen);
	}

	/** The nearest place to there that is still floor, and a little way in from the edge of it. */
	public static Vec3 safe(Vec3 from, double edge) {
		Vec3 out = new Vec3(from.x - CENTRE.x, 0, from.z - CENTRE.z);
		return out.length() < edge - 2 ? new Vec3(from.x, FLOOR, from.z) : CENTRE.add(out.normalize().scale(edge - 3));
	}
}
