package flopfleee.projectmagus.kiln;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Solenne's Forge: one great hall with no roof over the middle of it, a hearth at the far end that has never gone out, and
 * four places to work. Written as a question, what is at this block, so that each chunk can answer it for itself.
 */
public final class KilnForge {
	public static final int FLOOR = 64;
	/** How far out nothing can be dug up or built on. */
	public static final int PROTECTED = 62;
	public static final Vec3 ARRIVAL = new Vec3(0.5, FLOOR, 46.5);
	public static final BlockPos DOOR = new BlockPos(0, FLOOR, 51);
	private static final int WIDE = 22, NORTH = -36, SOUTH = 30, TALL = 24;
	/** The middle of each place to work: x is which wall it is against. */
	public static final int[][] BAYS = {{1, -10}, {-1, -10}, {1, 12}, {-1, 12}};

	private KilnForge() {
	}

	/** Where something is in a place to work. */
	public static BlockPos station(int bay, StationBlock.Kind kind) {
		int s = BAYS[bay][0];
		int z = BAYS[bay][1];
		return switch (kind) {
			case CRUCIBLE -> new BlockPos(s * 19, FLOOR, z - 5);
			case BELLOWS -> new BlockPos(s * 19, FLOOR, z - 2);
			case HEARTH -> new BlockPos(s * 19, FLOOR, z + 3);
			case RACK -> new BlockPos(s * 20, FLOOR, z + 7);
			case MOULD -> new BlockPos(s * 14, FLOOR, z - 5);
			case ANVIL -> new BlockPos(s * 14, FLOOR, z + 1);
			case TROUGH -> new BlockPos(s * 14, FLOOR, z + 6);
			case DOOR -> DOOR;
		};
	}

	static BlockState stationAt(int x, int y, int z) {
		if (y != FLOOR) {
			return null;
		}
		if (x == DOOR.getX() && z == DOOR.getZ()) {
			return MagusBlocks.STATIONS.get(StationBlock.Kind.DOOR).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
		}
		for (int bay = 0; bay < BAYS.length; bay++) {
			for (StationBlock.Kind kind : StationBlock.Kind.ALL) {
				BlockPos at = station(bay, kind);
				if (kind != StationBlock.Kind.DOOR && at.getX() == x && at.getZ() == z) {
					return MagusBlocks.STATIONS.get(kind).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, BAYS[bay][0] > 0 ? Direction.WEST : Direction.EAST);
				}
			}
		}
		return null;
	}

	/** Whether it is indoors, where it is never cold. */
	public static boolean inside(Vec3 at) {
		return Math.abs(at.x) < WIDE + 2 && at.z > NORTH - 2 && at.z < SOUTH + 2 && at.y > FLOOR - 6;
	}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	private static boolean box(int v, int a, int b) {
		return v >= Math.min(a, b) && v <= Math.max(a, b);
	}

	/** What is there, or null if it is up to the ground. */
	static BlockState at(int x, int y, int z) {
		int ax = Math.abs(x);
		double far = Math.sqrt(x * (double) x + z * (double) z);
		BlockState station = stationAt(x, y, z);
		if (station != null) {
			return station;
		}
		int up = y - FLOOR;
		// The plate that it all stands on.
		if (up < 0) {
			if (far > 58 || up < -30 || far > 58 + up * 0.7) {
				return null;
			}
			if (up < -1) {
				return of(up < -3 && (x * 7 + z * 13 + y * 5) % 17 == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE);
			}
			return floor(x, z, ax, far);
		}
		if (far > 56) {
			return null;
		}
		BlockState hall = hall(x, up, z, ax);
		if (hall != null) {
			return hall;
		}
		// The way in, with something burning every few steps.
		if (z > SOUTH + 2 && z < 50 && ax == 6 && z % 5 == 0) {
			return up < 3 ? of(Blocks.POLISHED_BLACKSTONE_WALL) : up == 3 ? of(Blocks.MAGMA_BLOCK) : up == 4 ? of(Blocks.FIRE) : of(Blocks.AIR);
		}
		// The arch round the door.
		if (box(z, 51, 53) && ax <= 4 && up <= 7) {
			boolean frame = ax >= 3 || up >= 6;
			if (z == 53 || frame) {
				return of(frame ? up == 7 || up == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.MAGMA_BLOCK);
			}
		}
		return of(Blocks.AIR);
	}

	private static BlockState floor(int x, int z, int ax, double far) {
		boolean in = ax < WIDE && z > NORTH && z < SOUTH;
		if (in) {
			// Two channels of it, running down from the hearth, under gratings.
			if (ax == 8 && z < 24) {
				return of(Blocks.MAGMA_BLOCK);
			}
			if (ax == 7 || ax == 9) {
				return of(Blocks.CHISELED_POLISHED_BLACKSTONE);
			}
			double r = Math.sqrt(x * (double) x + (z - 1) * (double) (z - 1));
			if (r < 6.2 && r > 5) {
				return of(Blocks.POLISHED_BASALT);
			}
			return of((x + z) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : (x * 31 + z * 17) % 9 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES);
		}
		if (ax <= 4 && z > 0) {
			return of(ax == 4 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
		}
		return of((x * 13 + z * 7) % 5 == 0 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE);
	}

	private static BlockState hall(int x, int up, int z, int ax) {
		if (ax > WIDE + 1 || z < NORTH - 3 || z > SOUTH + 1) {
			return null;
		}
		int roof = TALL + Math.max(0, (WIDE - ax) / 2);
		// The walls, and a buttress every eight.
		boolean rib = Math.floorMod(z - NORTH, 11) < 2;
		if (ax >= WIDE) {
			if (up > TALL) {
				return of(Blocks.AIR);
			}
			if (ax == WIDE + 1 && !rib) {
				return of(Blocks.AIR);
			}
			boolean window = !rib && up >= 9 && up <= 18 && Math.floorMod(z - NORTH, 11) >= 5 && Math.floorMod(z - NORTH, 11) <= 7;
			return of(window ? Blocks.IRON_BARS : up % 8 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : rib ? Blocks.POLISHED_BASALT : (z * 7 + up * 3) % 11 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		if (z == SOUTH || z == SOUTH + 1) {
			boolean gap = ax <= 6 && up <= 13 - ax * ax / 9;
			if (gap || up > roof) {
				return of(Blocks.AIR);
			}
			return of(up % 8 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : ax == 7 ? Blocks.POLISHED_BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		if (z <= NORTH + 5) {
			return hearth(x, up, z, ax, roof);
		}
		if (up >= roof - 1) {
			// Open to the sky over the middle, or nobody would be able to breathe.
			boolean open = ax <= 9;
			return of(up <= roof && (rib || !open) ? rib ? Blocks.POLISHED_BASALT : Blocks.DEEPSLATE_TILES : Blocks.AIR);
		}
		// Pillars.
		if (rib && (ax == 11 || ax == 12)) {
			return of(up == 0 || up == 10 ? Blocks.CHISELED_POLISHED_BLACKSTONE : up >= roof - 3 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_BASALT);
		}
		if (ax == 11 && up == 8 && Math.floorMod(z - NORTH, 11) == 6) {
			return of(Blocks.SHROOMLIGHT);
		}
		if (ax == 11 && up > 8 && up < roof - 1 && Math.floorMod(z - NORTH, 11) == 6) {
			return of(Blocks.IRON_CHAIN);
		}
		BlockState great = anvil(x, up, z - 1, ax, roof);
		if (great != null) {
			return great;
		}
		// Something for each furnace to stand in.
		for (int[] bay : BAYS) {
			int cz = bay[1] - 5;
			if (x * bay[0] >= 20 && Math.abs(z - cz) <= 2 && up < 9) {
				return of(up < 4 && Math.abs(z - cz) < 2 && x * bay[0] == 20 ? Blocks.MAGMA_BLOCK : Blocks.DEEPSLATE_BRICKS);
			}
			if (x * bay[0] >= 21 && Math.abs(z - cz) <= 1) {
				return of(Blocks.DEEPSLATE_BRICKS);
			}
			if (x * bay[0] >= 20 && Math.abs(z - bay[1] - 3) <= 1 && up < 5) {
				return of(up == 1 && z == bay[1] + 3 ? Blocks.MAGMA_BLOCK : Blocks.DEEPSLATE_BRICKS);
			}
		}
		return of(Blocks.AIR);
	}

	/** Hers. Nobody else has ever been able to lift the hammer. */
	private static BlockState anvil(int x, int up, int z, int ax, int roof) {
		int az = Math.abs(z);
		if (up < 2 && ax <= 3 && az <= 4) {
			return of(Blocks.DEEPSLATE_TILES);
		}
		if (up >= 2 && up < 4 && ax <= 1 && az <= 2) {
			return of(Blocks.POLISHED_DEEPSLATE);
		}
		if (up >= 4 && up < 7 && ax <= 2 && (az <= 4 || z < 0 && az <= 4 + (7 - up) && ax <= 6 - up)) {
			return of(up == 6 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
		}
		// The hammer, hung up over it.
		if (box(up, 13, 16) && ax <= 2 && az <= 4) {
			return of(az == 4 || az == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
		}
		if (x == 0 && az == 3 && up > 16 && up < roof + 8) {
			return of(Blocks.IRON_CHAIN);
		}
		if (up > 16 && up <= 22 && ax <= 0 && z == 0) {
			return of(Blocks.DARK_OAK_LOG);
		}
		return null;
	}

	/** The far end, all of which is on fire. */
	private static BlockState hearth(int x, int up, int z, int ax, int roof) {
		if (up > roof + 12) {
			return null;
		}
		boolean mouth = ax <= 8 && up >= 1 && up <= 12 - ax * ax / 10;
		if (mouth) {
			if (z >= NORTH + 4) {
				return of(Blocks.AIR);
			}
			if (z == NORTH + 3) {
				return of(up <= 2 ? Blocks.MAGMA_BLOCK : ax % 2 == 0 ? Blocks.IRON_BARS : Blocks.AIR);
			}
			return of(z >= NORTH + 1 && up > 5 + Math.floorMod(x * 5 + z * 3, 4) ? Blocks.AIR : z == NORTH + 2 ? up <= 4 ? Blocks.MAGMA_BLOCK : Blocks.AIR : Blocks.SHROOMLIGHT);
		}
		if (z > NORTH + 3) {
			return of(up == 0 && ax <= 10 ? Blocks.POLISHED_BLACKSTONE : Blocks.AIR);
		}
		if (ax <= 5 && up > 12) {
			// The flue.
			return of(z <= NORTH + 2 || ax == 5 ? up % 6 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.AIR);
		}
		if (up > roof) {
			return of(Blocks.AIR);
		}
		return of(ax == 9 || ax == 10 ? Blocks.POLISHED_BASALT : up % 8 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
	}
}
