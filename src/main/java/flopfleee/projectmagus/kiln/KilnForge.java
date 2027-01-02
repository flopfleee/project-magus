package flopfleee.projectmagus.kiln;

import static flopfleee.projectmagus.kiln.StationBlock.Kind;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Where Solenne worked. One forge, the size of a castle keep, with a round hall built about it afterwards. The pot hangs
 * over the fire in the mouth of it and pours forward into the mould, and everything else is within a few steps. It has a
 * back as well as a front, so that two people can work without getting in each other's way.
 *
 * <p>Every world has it somewhere else, {@link #near some way off} from where anybody first comes in.
 */
public final class KilnForge {
	public static final int FLOOR = 64;
	/** How far the hall goes, how far the plate goes that it stands on, and how far off it nobody may dig. */
	public static final int HALL = 34, PLATE = 62, PROTECTED = 66;
	public static final int SIDES = 2;
	/** The first thing anybody sees: an old door, standing by itself. */
	public static final BlockPos GATE = new BlockPos(0, FLOOR, 4);
	public static final Vec3 ARRIVAL = new Vec3(0.5, FLOOR, 0.5);
	public static final int GATE_PLATE = 11;
	private static final int TOWER = 92;

	private static volatile int siteX = 420;
	private static volatile int siteZ = -260;

	private KilnForge() {
	}

	// ------------------------------------------------------------------ where it is

	/** Puts it where this world has it. */
	static void settle(long seed) {
		java.util.Random random = new java.util.Random(seed * 0x5DEECE66DL + 4711);
		double a = random.nextDouble() * Math.PI * 2;
		double far = 440 + random.nextInt(140);
		siteX = (int) Math.round(Math.cos(a) * far);
		siteZ = (int) Math.round(Math.sin(a) * far);
	}

	public static BlockPos site() {
		return new BlockPos(siteX, FLOOR, siteZ);
	}

	/** Just inside the south gate, for anybody who has been before. */
	public static Vec3 doorstep() {
		return new Vec3(siteX + 0.5, FLOOR, siteZ + 24.5);
	}

	/** Where something is, on the front of it (0) or the back (1). */
	public static BlockPos station(int side, Kind kind) {
		int s = side == 0 ? 1 : -1;
		int[] at = switch (kind) {
			case CRUCIBLE -> new int[]{0, 0, 7};
			case MOULD -> new int[]{0, -2, 10};
			case WHEEL -> new int[]{-4, 0, 12};
			case BELLOWS -> new int[]{-6, 0, 9};
			case HEARTH -> new int[]{6, 0, 9};
			case ANVIL -> new int[]{4, 0, 14};
			case TROUGH -> new int[]{8, 0, 13};
			case RACK -> new int[]{10, 0, 9};
			case DOOR -> new int[]{19, 0, 20};
		};
		return new BlockPos(siteX + s * at[0], FLOOR + at[1], siteZ + s * at[2]);
	}

	static BlockState block(Kind kind, Direction facing, boolean part) {
		return MagusBlocks.STATIONS.get(kind).defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing).setValue(StationBlock.PART, part);
	}

	private static BlockState stationAt(int x, int y, int z) {
		for (int side = 0; side < SIDES; side++) {
			Direction facing = side == 0 ? Direction.SOUTH : Direction.NORTH;
			for (Kind kind : Kind.ALL) {
				BlockPos at = station(side, kind);
				int dx = x - at.getX(), dy = y - at.getY(), dz = z - at.getZ();
				if (dx == 0 && dy == 0 && dz == 0) {
					return block(kind, kind == Kind.DOOR ? facing.getOpposite() : facing, false);
				}
				// Only what is right up against it. The rest is filled in later, where the walls have left room for it.
				if (kind != Kind.DOOR && Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && Math.abs(dy) <= 1 && kind.solid().cells(facing).containsKey(new BlockPos(dx, dy, dz))) {
					return block(kind, facing, true);
				}
			}
		}
		return null;
	}

	/** Whether it is indoors, where it is never cold. */
	public static boolean inside(Vec3 at) {
		return inside(at, site());
	}

	public static boolean inside(Vec3 at, BlockPos site) {
		double dx = at.x - site.getX() - 0.5, dz = at.z - site.getZ() - 0.5;
		return dx * dx + dz * dz < (HALL + 1) * (HALL + 1) && at.y > FLOOR - 7 && at.y < FLOOR + 44;
	}

	// ------------------------------------------------------------------ what it is made of

	static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	static int grain(int x, int y, int z) {
		int h = x * 374761393 + y * 1103515245 + z * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}

	static BlockState brick(int x, int y, int z) {
		int g = grain(x, y, z) % 13;
		return of(g == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : g == 1 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
	}

	/** What is there, or null if it is up to the ground. */
	static BlockState at(int wx, int y, int wz) {
		int x = wx - siteX, z = wz - siteZ;
		if (Math.abs(x) > PLATE || Math.abs(z) > PLATE) {
			return null;
		}
		double r = Math.sqrt(x * (double) x + z * (double) z);
		int up = y - FLOOR;
		if (r > PLATE || r > PLATE - 4 && up < -12 || up < -34) {
			return null;
		}
		BlockState station = stationAt(wx, y, wz);
		if (station != null) {
			return station;
		}
		int ax = Math.abs(x), az = Math.abs(z);
		// The pit, which goes right in under the mouth.
		if (ax <= 4 && az >= 2 && az <= 11 && up < 0 && up >= -6) {
			boolean pier = ax <= 1 && az >= 9;
			if (pier && up < -2) {
				return of(up == -3 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BASALT);
			}
			if (up == -6) {
				return of(Blocks.MAGMA_BLOCK);
			}
			return of(up == -5 ? Blocks.LAVA : Blocks.AIR);
		}
		if (up < 0) {
			if (ax <= 5 && az >= 1 && az <= 12 && up >= -7) {
				return of(up == -1 ? az == 12 || ax == 5 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE : grain(x, up, z) % 4 == 0 ? Blocks.MAGMA_BLOCK : Blocks.DEEPSLATE_BRICKS);
			}
			return up == -1 ? floor(x, z, ax, az, r) : of(grain(x, y, z) % 19 == 0 && up > -6 ? Blocks.MAGMA_BLOCK : up == -2 ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACKSTONE);
		}
		BlockState keep = keep(x, up, z, ax, az);
		if (keep != null) {
			return keep;
		}
		return hall(x, up, z, ax, az, r);
	}

	private static BlockState floor(int x, int z, int ax, int az, double r) {
		if (r < HALL) {
			// Two channels of it, out to the side gates and away down the viaducts.
			if (az <= 1 && ax > 8) {
				return of(az == 0 ? Blocks.MAGMA_BLOCK : Blocks.CHISELED_POLISHED_BLACKSTONE);
			}
			if (Math.abs(r - 23) < 0.6 || Math.abs(r - 31) < 0.6) {
				return of(Blocks.POLISHED_BASALT);
			}
			if (r < 23 && Math.abs(r - 18) < 0.5) {
				return of(Blocks.GILDED_BLACKSTONE);
			}
			return of((x + z) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : grain(x, 0, z) % 7 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES);
		}
		if (ax <= 4 || az <= 4) {
			return of(ax == 4 || az == 4 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE);
		}
		return of(grain(x, 1, z) % 5 == 0 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE);
	}

	/** The forge itself: a keep with a mouth in the front of it and another in the back, and a chimney that can be seen for miles. */
	private static BlockState keep(int x, int up, int z, int ax, int az) {
		// How far out it comes, which is less the further up it goes.
		int wide = up < 16 ? 9 : up < 19 ? 10 : up < 40 ? 7 : up < 66 ? 6 : 5;
		int deep = up < 16 ? 5 : up < 19 ? 6 : up < 40 ? 5 : up < 66 ? 5 : 4;
		if (up < 3) {
			wide = 10;
		}
		if (up > TOWER) {
			return null;
		}
		// The arms that the pot hangs from.
		if (ax == 2 && az > 5 && az <= 8 && (up == 12 || up == 11 && az <= 7)) {
			return of(up == 12 ? Blocks.POLISHED_BASALT : Blocks.CHISELED_DEEPSLATE);
		}
		if (ax == 2 && az == 7 && up >= 1 && up < 12) {
			return of(Blocks.IRON_CHAIN);
		}
		// Its mouth, with teeth.
		if (ax <= 4 && az <= 5 && az >= 1) {
			int arch = 10 - (ax * ax + 2) / 4;
			if (up < arch) {
				if (az == 1) {
					return of(up < 2 || grain(x, up, z) % 3 == 0 ? Blocks.MAGMA_BLOCK : Blocks.SHROOMLIGHT);
				}
				if (az == 5 && up >= arch - 2 && ax % 2 == 0) {
					return of(Blocks.POLISHED_BLACKSTONE_WALL);
				}
				return of(Blocks.AIR);
			}
			if (az >= 4 && up < arch + 2) {
				return of(Blocks.GILDED_BLACKSTONE);
			}
		}
		if (ax > wide || az > deep) {
			// Buttresses on the corners, going down in steps.
			if (ax > wide && ax <= 11 && az <= 3 && az >= 2 && up < 30 - (ax - 7) * 6) {
				return brick(x, up, z);
			}
			return null;
		}
		boolean skin = ax == wide || az == deep;
		if (!skin) {
			return of(up > 2 && up < TOWER - 6 && ax <= 1 && az <= 1 ? Blocks.SHROOMLIGHT : Blocks.BLACKSTONE);
		}
		if (up >= TOWER - 3) {
			// The crown of it, which has never gone out.
			boolean tooth = (ax + az) % 2 == 0;
			return up == TOWER - 3 || tooth && up < TOWER ? of(Blocks.POLISHED_BLACKSTONE_BRICKS) : of(up == TOWER - 2 ? Blocks.MAGMA_BLOCK : Blocks.AIR);
		}
		boolean corner = ax == wide && az == deep;
		if (corner) {
			return of(Blocks.POLISHED_BASALT);
		}
		if (up == 16 || up == 18 || up % 13 == 0 && up > 18) {
			return of(Blocks.CHISELED_POLISHED_BLACKSTONE);
		}
		// Cracks all the way up, with the fire showing through them.
		boolean slit = up > 20 && up < TOWER - 7 && up % 13 > 3 && up % 13 < 11 && (az == deep && (ax == 0 || ax == 3) || ax == wide && az == 0);
		if (slit) {
			return of(up % 13 == 4 || up % 13 == 10 ? Blocks.SHROOMLIGHT : Blocks.MAGMA_BLOCK);
		}
		if (up > 2 && up < 15 && az == deep && ax == 7) {
			return of(up % 4 == 1 ? Blocks.SHROOMLIGHT : Blocks.POLISHED_BASALT);
		}
		return brick(x, up, z);
	}

	private static BlockState hall(int x, int up, int z, int ax, int az, double r) {
		double turn = Math.atan2(z, x) / (Math.PI * 2) * 24;
		double off = Math.abs(turn - Math.round(turn)) * r * Math.PI * 2 / 24;
		boolean rib = off < 1.1;
		int gate = Math.min(ax, az);
		boolean way = gate <= 5 && up <= 14 - gate * gate / 5;
		if (r >= HALL - 1.5 && r < HALL + 1) {
			if (way) {
				return of(Blocks.AIR);
			}
			if (gate <= 7 && up <= 17) {
				return of(up == 17 || gate == 7 ? Blocks.POLISHED_BASALT : Blocks.GILDED_BLACKSTONE);
			}
			if (up > 30) {
				return of(up == 31 && Math.round(r + up) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.AIR);
			}
			boolean window = !rib && up >= 7 && up <= 23 && off > r * Math.PI / 24 - 2.2;
			if (window) {
				return of(up == 7 || up == 23 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.IRON_BARS);
			}
			return rib ? of(Blocks.POLISHED_BASALT) : up % 10 == 5 ? of(Blocks.CHISELED_POLISHED_BLACKSTONE) : brick(x, up, z);
		}
		if (r >= HALL + 1) {
			if (rib && !way && r < HALL + 5 - up / 7.0) {
				return brick(x, up, z);
			}
			// Fires, on the way up to each of the gates.
			if (up < 5 && gate == 6 && Math.max(ax, az) % 7 == 3 && r < PLATE - 5) {
				return of(up < 3 ? Blocks.POLISHED_BLACKSTONE_WALL : up == 3 ? Blocks.MAGMA_BLOCK : Blocks.FIRE);
			}
			return of(Blocks.AIR);
		}
		// The roof, which is a ring: the middle has to be open, or nobody would be able to breathe.
		int roof = 30 + (int) ((HALL - r) * 0.5);
		if (r > 13.5 && (up == roof || up == roof - 1)) {
			return of(rib || r < 15 ? Blocks.POLISHED_BASALT : Blocks.DEEPSLATE_TILES);
		}
		if (up > roof) {
			return of(Blocks.AIR);
		}
		// Sixteen pillars, and a lamp between every two of them.
		double post = Math.atan2(z, x) / (Math.PI * 2) * 16 - 0.5;
		double gap = Math.abs(post - Math.round(post)) * r * Math.PI * 2 / 16;
		if (r > 25 && r < 28.2 && gap < 1.5) {
			return of(up == 0 || up == 12 ? Blocks.CHISELED_POLISHED_BLACKSTONE : up > roof - 4 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BASALT);
		}
		double between = Math.abs(post + 0.5 - Math.round(post + 0.5)) * r * Math.PI * 2 / 16;
		if (Math.round(r) == 21 && between < 0.5 && gate > 6 && up >= 10) {
			return of(up == 10 ? Blocks.SHROOMLIGHT : Blocks.IRON_CHAIN);
		}
		BlockState left = stores(x, up, z, ax, az, r, between);
		return left == null ? of(Blocks.AIR) : left;
	}

	/** What she left lying about: stacks of ingots, ordinary anvils, and the door home. */
	private static BlockState stores(int x, int up, int z, int ax, int az, double r, double between) {
		// Round each of the doors.
		int s = z > 0 ? 1 : -1;
		int dx = Math.abs(x * s - 19), dz = z * s - 21;
		if (dx <= 3 && dz >= 0 && dz <= 1 && up <= 7) {
			boolean frame = dx == 3 || up >= 6;
			return of(frame ? up == 7 || up == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS : dz == 1 ? Blocks.MAGMA_BLOCK : Blocks.AIR);
		}
		if (x * s < 0 && r > 29 && r < 32 && ax > 9 && az > 9) {
			int pile = grain(x / 3, 3, z / 3) % 5;
			if (up < pile) {
				return of((up + x) % 3 == 0 ? Blocks.CHISELED_DEEPSLATE : grain(x / 2, up, z / 2) % 9 == 0 ? Blocks.RAW_IRON_BLOCK : Blocks.POLISHED_DEEPSLATE);
			}
		}
		if (up == 0 && Math.round(r) == 24 && between < 0.5 && ax > 7 && az > 7) {
			return of(grain(x, 0, z) % 2 == 0 ? Blocks.ANVIL : Blocks.SMITHING_TABLE);
		}
		return null;
	}

	// ------------------------------------------------------------------ the old door

	/** What is there round the place where everybody comes in, or null. */
	static BlockState gate(int x, int y, int z) {
		double r = Math.sqrt(x * (double) x + z * (double) z);
		if (r > GATE_PLATE) {
			return null;
		}
		int up = y - FLOOR;
		if (up < 0) {
			if (up < -5) {
				return null;
			}
			return up == -1 ? of(r > 9.4 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Math.abs(r - 5) < 0.5 ? Blocks.POLISHED_BASALT : grain(x, 0, z) % 6 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS) : of(Blocks.BLACKSTONE);
		}
		int dx = x - GATE.getX(), dz = z - GATE.getZ();
		if (dx == 0 && dz == 0 && up == 0) {
			return block(Kind.DOOR, Direction.NORTH, false);
		}
		int ax = Math.abs(dx);
		if (ax <= 3 && dz >= 1 && dz <= 2 && up <= 8) {
			boolean frame = ax == 3 || up >= 6;
			if (up == 8 && ax > 1 || up > 5 && dx < -1) {
				return of(Blocks.AIR); // it has lost a corner
			}
			return of(frame ? up >= 7 || up == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS : dz == 2 ? Blocks.MAGMA_BLOCK : Blocks.AIR);
		}
		// Four fires, and what is left of some pillars.
		if (Math.abs(x) == 6 && Math.abs(z) == 6) {
			return of(up < 2 ? Blocks.POLISHED_BLACKSTONE_WALL : up == 2 ? Blocks.MAGMA_BLOCK : up == 3 ? Blocks.FIRE : Blocks.AIR);
		}
		if (Math.round(r) == 9 && (x == 0 || z == 0) && z <= 0) {
			return of(up < 2 + grain(x, 2, z) % 6 ? Blocks.POLISHED_BASALT : Blocks.AIR);
		}
		return of(Blocks.AIR);
	}
}
