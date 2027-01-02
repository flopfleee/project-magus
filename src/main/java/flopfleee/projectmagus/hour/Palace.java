package flopfleee.projectmagus.hour;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The palace. It goes on for as long as anybody has ever walked, and every room in it is in the middle of something. */
public final class Palace {
	/** From the middle of one room to the middle of the next. */
	public static final int ROOM = 64, HALF = ROOM / 2, FLOOR = 80, WALL = 17;
	/** How far down somebody can go before they're put back where they were. */
	public static final int BOTTOM = FLOOR - 16;
	public static final double RING = 24;
	private static volatile int clockA = 3, clockB = -2;

	public enum Room { GARDEN, HALL, BATTLE, LIBRARY, BALLROOM, CLOCKWORKS, RIFT, BARRACKS, GATE, CLOCK, THRONE, VAULT, COLOSSUS }

	private static final Room[] SORTS = {Room.GARDEN, Room.HALL, Room.BATTLE, Room.LIBRARY, Room.BALLROOM, Room.CLOCKWORKS, Room.RIFT, Room.BARRACKS, Room.GARDEN, Room.HALL, Room.BATTLE};

	private Palace() {
	}

	static void settle(long seed) {
		java.util.Random random = new java.util.Random(seed * 0x2545F491L + 1159);
		double a = random.nextDouble() * Math.PI * 2;
		clockA = (int) Math.round(Math.cos(a) * 3.8);
		clockB = (int) Math.round(Math.sin(a) * 3.8);
		if (Math.abs(clockA) + Math.abs(clockB) < 4) {
			clockA += clockA >= 0 ? 1 : -1;
		}
	}

	public static java.util.List<Integer> plan() {
		return java.util.List.of(clockA, clockB);
	}

	public static void plan(java.util.List<Integer> plan) {
		if (plan != null && plan.size() == 2) {
			clockA = plan.get(0);
			clockB = plan.get(1);
		}
	}

	static int hash(int x, int z, int salt) {
		int h = x * 374761393 + z * 668265263 + salt * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}

	public static int room(double x) {
		return Math.floorDiv((int) Math.floor(x) + HALF, ROOM);
	}

	public static Vec3 middle(int a, int b) {
		return new Vec3(a * ROOM + 0.5, FLOOR, b * ROOM + 0.5);
	}

	public static Room sort(int a, int b) {
		if (a == 0 && b == 0) {
			return Room.GATE;
		}
		if (a == clockA && b == clockB) {
			return Room.CLOCK;
		}
		if (b == clockB - 1 && a == clockA) {
			return Room.THRONE;
		}
		if (b == clockB && a == clockA - 1) {
			return Room.VAULT;
		}
		if (b == clockB && a == clockA + 1) {
			return Room.COLOSSUS;
		}
		return SORTS[hash(a, b, 5) % SORTS.length];
	}

	public static Vec3 clock() {
		return middle(clockA, clockB);
	}

	public static Vec3 throne() {
		return middle(clockA, clockB - 1);
	}

	public static Vec3 vault() {
		return middle(clockA - 1, clockB);
	}

	public static Vec3 colossus() {
		return middle(clockA + 1, clockB);
	}

	/** 0 if there isn't a way through there, 1 if there is, and 2 if there only is while time is going. */
	public static int door(int a, int b, boolean east) {
		int oa = a + (east ? 1 : 0), ob = b + (east ? 0 : 1);
		if (sort(a, b) == Room.THRONE || sort(oa, ob) == Room.THRONE) {
			return 0;
		}
		boolean plain = sort(a, b).ordinal() < Room.GATE.ordinal() && sort(oa, ob).ordinal() < Room.GATE.ordinal();
		return plain && hash(a * 2 + (east ? 1 : 0), b, 11) % 4 == 0 ? 2 : 1;
	}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private static BlockState leaves(Block block) {
		return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	private static BlockState chest(Direction way) {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, way);
	}

	private static BlockState hanging(Block block) {
		return block.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState stairs(Block block, Direction way) {
		return block.defaultBlockState().setValue(StairBlock.FACING, way);
	}

	static boolean roofed(Room sort) {
		return sort == Room.HALL || sort == Room.LIBRARY || sort == Room.BARRACKS || sort == Room.CLOCKWORKS || sort == Room.THRONE || sort == Room.BALLROOM;
	}

	/** One block of it. x and z are where it is in the world. */
	static BlockState at(int x, int y, int z) {
		int a = Math.floorDiv(x + HALF, ROOM), b = Math.floorDiv(z + HALF, ROOM), u = x - a * ROOM, v = z - b * ROOM, up = y - FLOOR;
		Room sort = sort(a, b);
		// The wall belongs to whichever room is west of it, or north.
		boolean eastWall = u == HALF - 1 || u == -HALF, southWall = v == HALF - 1 || v == -HALF;
		if (eastWall || southWall) {
			return wall(a, b, u, v, up, eastWall, southWall, sort);
		}
		if (up < -24) {
			return AIR;
		}
		int ax = Math.abs(u), az = Math.abs(v);
		double d = Math.hypot(u, v);
		if (up < 0) {
			BlockState under = below(sort, u, up, v, ax, az, d, x, z);
			return under != null ? under : up == -1 ? floor(sort, u, v, ax, az, d, x, z) : of(up > -4 ? MagusBlocks.HOUR_BRICKS : hash(x, z, y) % 7 == 0 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS);
		}
		if (roofed(sort)) {
			BlockState over = roof(sort, u, up, v, ax, az, d);
			if (over != null) {
				return over;
			}
		}
		if (up > 30) {
			return AIR;
		}
		BlockState in = switch (sort) {
			case GARDEN -> garden(u, up, v, ax, az, d, a, b);
			case HALL -> hall(u, up, v, ax, az, a, b);
			case BATTLE -> battle(u, up, v, ax, az, d, a, b, x, z);
			case LIBRARY -> library(u, up, v, ax, az, a, b);
			case BALLROOM -> ballroom(u, up, v, ax, az, d);
			case CLOCKWORKS -> clockworks(u, up, v, ax, az, d, a, b);
			case RIFT -> rift(u, up, v, ax, az, d);
			case BARRACKS -> barracks(u, up, v, ax, az, a, b);
			case GATE -> gate(u, up, v, ax, az, d);
			case CLOCK -> clock(u, up, v, ax, az, d);
			case THRONE -> throne(u, up, v, ax, az, d);
			case VAULT -> vault(u, up, v, ax, az, d);
			case COLOSSUS -> yard(u, up, v, ax, az, d);
		};
		return in == null ? AIR : in;
	}

	// ------------------------------------------------------------------ walls and floors

	private static BlockState wall(int a, int b, int u, int v, int up, boolean east, boolean south, Room sort) {
		if (up < -6 || up > WALL + 3) {
			return AIR;
		}
		if (up < 0) {
			return of(MagusBlocks.HOUR_BRICKS);
		}
		boolean corner = (Math.abs(u) > HALF - 4 && Math.abs(v) > HALF - 4);
		if (corner) {
			return of(up == WALL || up == 0 ? MagusBlocks.GILDED_HOUR : up > WALL ? Blocks.CALCITE : MagusBlocks.HOUR_BRICKS);
		}
		int along = east ? v : u;
		// Which wall it is, and what there is in the middle of it.
		int wa = east ? u == -HALF ? a - 1 : a : a, wb = east ? b : v == -HALF ? b - 1 : b;
		int door = door(wa, wb, east);
		if (door != 0 && Math.abs(along) <= 4 && up < 11) {
			double arch = 10 - along * along * 0.16;
			if (Math.abs(along) <= 3 && up < arch - 1) {
				return door == 2 && (east ? u == HALF - 1 : v == HALF - 1) ? of(MagusBlocks.TICKING_GATE).setValue(HourBlocks.Gate.ALONG_X, !east) : AIR;
			}
			if (up < arch + 1) {
				return of(MagusBlocks.GILDED_HOUR);
			}
		}
		// The one that doesn't open for just anybody.
		if (!east && sort(wa, wb) == Room.THRONE && Math.abs(along) <= 5 && up < 13) {
			return of(Math.abs(along) == 5 || up == 12 ? MagusBlocks.GILDED_HOUR : MagusBlocks.THRONE_GATE);
		}
		if (up > WALL) {
			return up <= WALL + 1 && Math.floorMod(along, 4) < 2 ? of(MagusBlocks.HOUR_BRICKS) : AIR;
		}
		if (up == WALL || up == 0) {
			return of(MagusBlocks.GILDED_HOUR);
		}
		if (Math.floorMod(along, 8) == 0) {
			return of(Blocks.QUARTZ_PILLAR);
		}
		int bay = Math.floorMod(along, 8);
		boolean middle = bay > 2 && bay < 6;
		if (up < 4) {
			return of(up == 3 ? MagusBlocks.GILDED_HOUR : bay == 1 || bay == 7 ? MagusBlocks.HOUR_BRICKS : Blocks.SMOOTH_QUARTZ);
		}
		if (middle && up > 4 && up < 14 && sort != Room.BATTLE) {
			// A window, and then something woven by somebody with a great deal of time, and then a window.
			if (Math.floorMod(Math.floorDiv(along, 8), 2) == 0 || Math.abs(along) > 24) {
				return of(Blocks.STAINED_GLASS.pick(up > 11 ? DyeColor.YELLOW : DyeColor.LIGHT_BLUE));
			}
			return up == 13 || up == 5 ? of(MagusBlocks.GILDED_HOUR) : of(Blocks.WOOL.pick(up == 9 || bay == 4 && up > 6 && up < 12 ? DyeColor.YELLOW : DyeColor.BLUE));
		}
		return of(up == 15 ? Blocks.CHISELED_QUARTZ_BLOCK : MagusBlocks.HOUR_BRICKS);
	}

	private static BlockState floor(Room sort, int u, int v, int ax, int az, double d, int x, int z) {
		boolean path = ax < 4 || az < 4, edge = Math.max(ax, az) > HALF - 5;
		switch (sort) {
			case GARDEN, GATE -> {
				if (path || edge || d < 9) {
					return of((u + v & 1) == 0 ? Blocks.POLISHED_DIORITE : Blocks.CALCITE);
				}
				return of(Blocks.GRASS_BLOCK);
			}
			case BATTLE, COLOSSUS -> {
				int h = hash(x, z, 31) % 10;
				return of(h < 3 ? Blocks.COARSE_DIRT : h < 5 ? Blocks.GRAVEL : h < 7 ? Blocks.CRACKED_STONE_BRICKS : path ? Blocks.STONE_BRICKS : Blocks.DIRT);
			}
			case BARRACKS, LIBRARY -> {
				return path && Math.min(ax, az) < 2 ? of(Blocks.WOOL.pick(DyeColor.BLUE)) : of((x / 2 + z / 2 & 1) == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS);
			}
			case BALLROOM, CLOCK, THRONE -> {
				double r = sort == Room.BALLROOM ? 20 : RING;
				if (Math.abs(d - r) < 0.8 || Math.abs(d - r * 0.55) < 0.6) {
					return of(MagusBlocks.GILDED_HOUR);
				}
				if (d < r) {
					// Twelve slices, like the face of one.
					double turn = (Math.atan2(v, u) + Math.PI) / (Math.PI / 6);
					if (sort != Room.BALLROOM && d > r * 0.55 && Math.abs(turn - Math.round(turn)) * d < 1.6 && d > r * 0.78) {
						return of(Blocks.POLISHED_DEEPSLATE);
					}
					if (sort == Room.THRONE) {
						// Night, which is what it was going to be.
						return d < 2.4 ? of(MagusBlocks.GILDED_HOUR) : of(((int) Math.floor(turn) & 1) == 0 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_BLACKSTONE);
					}
					return d < 2.4 ? of(MagusBlocks.GILDED_HOUR) : of(((int) Math.floor(turn) & 1) == 0 ? MagusBlocks.CLOCK_TILE : Blocks.SMOOTH_QUARTZ);
				}
				return of((u + v & 1) == 0 ? Blocks.POLISHED_DIORITE : Blocks.POLISHED_DEEPSLATE);
			}
			case CLOCKWORKS -> {
				return of(Math.floorMod(x, 6) == 0 || Math.floorMod(z, 6) == 0 ? Blocks.CUT_COPPER.waxed().unaffected() : hash(x / 6, z / 6, 33) % 4 == 0 ? MagusBlocks.CLOCK_TILE : Blocks.POLISHED_DEEPSLATE);
			}
			default -> {
				return Math.min(ax, az) < 3 && sort == Room.HALL ? of(Math.min(ax, az) == 2 ? MagusBlocks.GILDED_HOUR : Blocks.WOOL.pick(DyeColor.BLUE)) : of((Math.floorDiv(x, 2) + Math.floorDiv(z, 2) & 1) == 0 ? MagusBlocks.CLOCK_TILE : Blocks.POLISHED_DEEPSLATE);
			}
		}
	}

	private static BlockState below(Room sort, int u, int up, int v, int ax, int az, double d, int x, int z) {
		if (sort == Room.RIFT || sort == Room.VAULT) {
			boolean ledge = Math.max(ax, az) > HALF - 8;
			double island = sort == Room.VAULT ? 7 : 6;
			if (!ledge && d > island + 0.16 * up * 0) {
				// Somebody has taken a bite out of it, and nobody has had time to fall in.
				if (d < island + 1.5 && up < -1 && up > -6) {
					return of(MagusBlocks.HOUR_BRICKS);
				}
				return up == -1 && stepping(sort, u, v, d) ? of(MagusBlocks.HELD_STONE) : Math.max(ax, az) > HALF - 9 && up < -1 && up > -10 ? of(MagusBlocks.HOUR_BRICKS) : AIR;
			}
			return d <= island && up < -7 ? AIR : null;
		}
		if ((sort == Room.GARDEN || sort == Room.GATE) && up > -4) {
			if (d < 6.5 && sort == Room.GARDEN) {
				return d < 5.5 && up > -3 ? of(Blocks.WATER) : of(MagusBlocks.HOUR_BRICKS);
			}
			return up < -1 && !(ax < 4 || az < 4) ? of(Blocks.DIRT) : null;
		}
		if (sort == Room.BATTLE) {
			double hole = 5.5 - Math.hypot(u - 12, v + 11);
			if (hole > 0 && up > -1 - hole * 0.6) {
				return AIR;
			}
			return up > -5 ? up == -1 ? null : of(Blocks.DIRT) : null;
		}
		return null;
	}

	/** Where the stones are, that were on their way down when it stopped. */
	private static boolean stepping(Room sort, int u, int v, double d) {
		if (sort == Room.RIFT) {
			return Math.abs(v) <= 1 && Math.floorMod(Math.abs(u), 4) < 2 || Math.abs(u) <= 1 && Math.floorMod(Math.abs(v), 5) < 2;
		}
		// Round and in, from the door on the east side.
		double turn = (Math.atan2(v, u) + Math.PI * 2) % (Math.PI * 2), r = 24 - turn / (Math.PI * 2) * 14;
		return Math.abs(d - r) < 1.25 && (int) (turn * 10) % 3 != 2;
	}

	private static BlockState roof(Room sort, int u, int up, int v, int ax, int az, double d) {
		if (sort == Room.THRONE || sort == Room.BALLROOM) {
			double dome = Math.sqrt(Math.pow(d / 30, 2) + Math.pow(Math.max(0, up - WALL + 1) / 13.0, 2));
			if (up >= WALL - 1 && up <= WALL + 13) {
				if (d >= 29.4) {
					return up == WALL - 1 ? of(MagusBlocks.HOUR_BRICKS) : up == WALL ? of(Blocks.SMOOTH_QUARTZ) : AIR;
				}
				if (dome > 0.93 && dome <= 1.01) {
					double turn = Math.atan2(v, u) / (Math.PI / 8);
					return of(Math.abs(turn - Math.round(turn)) * d < 0.9 ? MagusBlocks.GILDED_HOUR : up > WALL + 9 ? Blocks.STAINED_GLASS.pick(DyeColor.YELLOW) : Blocks.STAINED_GLASS.pick((up & 2) == 0 ? DyeColor.LIGHT_BLUE : DyeColor.BLUE));
				}
			}
			return up > WALL + 13 ? AIR : null;
		}
		int ridge = WALL + (HALF - az) / 3;
		if (up == ridge || up == ridge - 1) {
			// Every so often there's a pane of it that lets some light in.
			boolean rib = Math.floorMod(u, 8) == 0;
			return rib ? of(Blocks.DARK_OAK_PLANKS) : Math.floorMod(u, 8) > 2 && Math.floorMod(u, 8) < 6 && az > 4 && az < 24 ? up == ridge ? of(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)) : AIR : of(up == ridge ? Blocks.POLISHED_DEEPSLATE : Blocks.DARK_OAK_PLANKS);
		}
		return up > ridge ? AIR : null;
	}

	// ------------------------------------------------------------------ rooms

	private static BlockState lamp(int u, int up, int v, int lu, int lv, int tall) {
		if (u != lu || v != lv) {
			return null;
		}
		return up == 0 ? of(MagusBlocks.GILDED_HOUR) : up < tall ? of(Blocks.QUARTZ_PILLAR) : up == tall ? of(Blocks.SEA_LANTERN) : up == tall + 1 ? of(Blocks.QUARTZ_SLAB) : null;
	}

	private static BlockState garden(int u, int up, int v, int ax, int az, double d, int a, int b) {
		// A fountain, with the water still in the air.
		if (d < 7.5) {
			if (d > 5.5 && up == 0) {
				return d < 6.6 ? of(Blocks.QUARTZ_SLAB) : AIR;
			}
			if (d < 1.2 && up < 5) {
				return of(up == 4 ? MagusBlocks.GILDED_HOUR : Blocks.QUARTZ_PILLAR);
			}
			double jet = 7.5 - Math.pow(d - 1.9, 2) * 0.62;
			return d > 1.2 && d < 4.9 && up > 0 && Math.abs(up - jet) < 1 && Math.floorMod((int) Math.round(Math.atan2(v, u) * 4), 3) != 0 || d <= 1.2 && up > 4 && up < 9 ? of(MagusBlocks.STILL_WATER) : AIR;
		}
		boolean path = ax < 4 || az < 4;
		if (path) {
			return AIR;
		}
		BlockState lamp = lamp(ax, up, az, 10, 10, 5);
		if (lamp != null) {
			return lamp;
		}
		// Hedges, in squares, one inside the other, and somebody has been at them with shears.
		int ring = Math.max(ax, az);
		if ((ring == 14 || ring == 20) && Math.min(ax, az) > 6 && !(ring == 20 && Math.min(ax, az) == 12)) {
			return up < 3 ? leaves(Math.min(ax, az) % 7 == 0 && up == 2 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.OAK_LEAVES) : null;
		}
		if (ring == 26 && Math.min(ax, az) < 24) {
			int k = Math.floorMod(ax < az ? u : v, 8);
			return k == 4 && up < 4 ? of(Blocks.OAK_LOG) : up > 3 && up < 7 ? leaves(k % 3 == 0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.OAK_LEAVES) : null;
		}
		// Topiary. One of them is a duck.
		if (ax >= 15 && ax <= 19 && az >= 15 && az <= 19) {
			int shape = hash(a * 2 + (u > 0 ? 1 : 0), b * 2 + (v > 0 ? 1 : 0), 41) % 3, tu = ax - 17, tv = az - 17;
			if (up == 0) {
				return tu == 0 && tv == 0 ? of(Blocks.OAK_LOG) : null;
			}
			boolean in = switch (shape) {
				case 0 -> Math.hypot(tu, tv) < 2.4 - up * 0.26 && up < 9;
				case 1 -> Math.hypot(Math.hypot(tu, tv), (up - 3) * 1.1) < 2.3 || Math.hypot(Math.hypot(tu, tv), (up - 7) * 1.2) < 1.5;
				default -> Math.abs(tu) < 2 && Math.abs(tv) < 3 && up < 4 && up > 0 || tu == 0 && tv == 2 && up < 7 || Math.abs(tu) < 2 && tv > 0 && tv < 4 && up > 5 && up < 8 && tu == 0 || tu == 0 && tv == -2 && up == 4;
			};
			return in ? leaves(Blocks.OAK_LEAVES) : null;
		}
		for (int t = -1; t <= 1; t += 2) {
			double tree = Math.hypot(ax - 26, (az - 11));
			if (tree < 3.2 && up > 4 && Math.hypot(tree, (up - 7) * 1.2) < 3.1) {
				return leaves(Blocks.CHERRY_LEAVES);
			}
			if (tree < 0.5 && up <= 6) {
				return of(Blocks.CHERRY_LOG);
			}
		}
		int h = hash(u + a * 64, v + b * 64, 43) % 30;
		return up == 0 && ring < HALF - 5 ? h == 0 ? of(Blocks.AZURE_BLUET) : h == 1 ? of(Blocks.OXEYE_DAISY) : h == 2 ? of(Blocks.CORNFLOWER) : h < 9 ? of(Blocks.SHORT_GRASS) : null : null;
	}

	private static BlockState hall(int u, int up, int v, int ax, int az, int a, int b) {
		// Two rows of pillars, and tables down both sides with the dinner still on them.
		if ((az == 12 || az == 13) && Math.floorMod(u + 1, 10) < 2 && ax < 29) {
			return up < 15 ? of(up == 0 || up == 11 ? MagusBlocks.GILDED_HOUR : Blocks.QUARTZ_PILLAR) : null;
		}
		if (az == 12 && up == 9 && Math.floorMod(u, 10) == 5) {
			return hanging(Blocks.LANTERN);
		}
		if (az == 12 && up > 9 && up < 15 + 6 && Math.floorMod(u, 10) == 5) {
			return of(Blocks.IRON_CHAIN);
		}
		if (az >= 19 && az <= 21 && ax < 24 && ax > 3) {
			if (up == 0) {
				return az == 20 ? of(Blocks.DARK_OAK_PLANKS) : Math.floorMod(u, 3) == 0 ? stairs(Blocks.DARK_OAK_STAIRS, az == 19 == v > 0 ? Direction.NORTH : Direction.SOUTH) : null;
			}
			if (up == 1 && az == 20) {
				int h = hash(u + a * 64, v + b * 64, 45) % 9;
				return h == 0 ? of(Blocks.CAKE) : h < 3 ? of(Blocks.CANDLE).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true) : h == 3 ? of(Blocks.FLOWER_POT) : h == 4 ? of(Blocks.DECORATED_POT) : null;
			}
		}
		if (az == 28 && up == 0 && ax == 27) {
			return u > 0 && v > 0 ? chest(Direction.NORTH) : of(Blocks.BARREL);
		}
		return Math.min(ax, az) > 24 && ax < 30 && az < 30 && Math.floorMod(u, 7) == 3 && up < 2 && az > 27 ? of(up == 0 ? Blocks.POLISHED_DIORITE : Blocks.POTTED_WHITE_TULIP) : null;
	}

	private static BlockState battle(int u, int up, int v, int ax, int az, double d, int a, int b, int x, int z) {
		// Something has just gone off, and everything that it was made of is still on the way out.
		double eu = u - 12, ev = v + 11, blast = Math.sqrt(eu * eu + ev * ev + Math.pow(up - 2, 2) * 1.3);
		if (blast > 3 && blast < 9 && up > 1 && hash(u / 2 + 90, v / 2 + 90, up / 2) % (int) (3 + blast) == 0) {
			return of(MagusBlocks.HELD_STONE);
		}
		// Somebody was most of the way through building a wall.
		if (v == 6 && ax < 20 && ax > 4 && up < 3 - hash(u / 3, a, 46) % 3) {
			return of(hash(x, z, up) % 3 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS);
		}
		// And somebody else was most of the way up it, in this.
		if (u <= -15 && u >= -21 && v >= -22 && v <= -16) {
			boolean post = (u == -15 || u == -21) && (v == -22 || v == -16);
			if (post) {
				return up < 15 ? of(Blocks.SPRUCE_LOG) : null;
			}
			if (up % 5 == 4 && up < 15) {
				return u == -18 && v == -17 ? null : of(Blocks.SPRUCE_PLANKS);
			}
			if (u == -18 && v == -16 && up < 15) {
				return of(Blocks.SPRUCE_PLANKS);
			}
			if (u == -18 && v == -17 && up < 15) {
				return Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH);
			}
			if ((u == -21 || v == -22) && up < 15 && up % 5 < 2) {
				return of(Blocks.SPRUCE_FENCE);
			}
			if (up == 15 && u == -19 && v == -20) {
				return chest(Direction.SOUTH);
			}
			return null;
		}
		if (u == 21 && v >= 12 && v <= 22 && up < 3) {
			return Math.floorMod(v, 2) == 0 && up < 2 ? of(Blocks.SPRUCE_FENCE) : null;
		}
		for (int i = 0; i < 4; i++) {
			int fu = new int[]{-10, 8, 20, -24}[i], fv = new int[]{16, 20, 4, 8}[i];
			if (u == fu && v == fv && up < 7) {
				return of(Blocks.DARK_OAK_FENCE);
			}
			if (v == fv && u > fu && u < fu + 4 && up > 3 && up < 7) {
				return of(Blocks.WOOL.pick(i % 2 == 0 ? DyeColor.BLUE : DyeColor.RED));
			}
		}
		if (up == 0 && ax < 28 && az < 28) {
			int h = hash(x, z, 47) % 60;
			return h == 0 ? of(Blocks.COBBLESTONE_WALL) : h == 1 ? of(Blocks.SKELETON_SKULL) : h < 5 ? of(Blocks.DEAD_BUSH) : null;
		}
		return null;
	}

	private static BlockState library(int u, int up, int v, int ax, int az, int a, int b) {
		int side = Math.max(ax, az);
		if (side >= HALF - 4 && Math.min(ax, az) > 5 && up < 13) {
			return side == HALF - 4 && up % 5 == 4 ? of(Blocks.DARK_OAK_PLANKS) : of(hash(u, v, up) % 8 == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
		}
		if (Math.floorMod(u, 7) < 2 && ax > 6 && ax < 24 && az > 5 && az < 22) {
			return up < 6 ? of(up == 5 ? Blocks.DARK_OAK_PLANKS : Blocks.BOOKSHELF) : up == 6 && Math.floorMod(v, 5) == 0 && Math.floorMod(u, 7) == 0 ? of(Blocks.LANTERN) : null;
		}
		if (ax < 5 && az < 5) {
			if (ax < 3 && az < 2 && up == 0) {
				return of(Blocks.DARK_OAK_PLANKS);
			}
			if (up == 1 && u == 0 && v == 0) {
				return of(Blocks.LECTERN);
			}
			if (up == 0 && u == 3 && v == 3) {
				return chest(Direction.WEST);
			}
		}
		// He had just taken that one down.
		return up > 2 && up < 9 && ax > 6 && ax < 24 && az < 4 && hash(u + a * 9, v + b * 9, up + 48) % 42 == 0 ? of(MagusBlocks.STILL_BOOK) : null;
	}

	private static BlockState ballroom(int u, int up, int v, int ax, int az, double d) {
		// It had come off its chain. It had got about half-way.
		double c = Math.hypot(u + 1, v), tilt = (u + 1) * 0.35;
		int fall = (int) Math.round(up - 11 - tilt);
		if (c < 5.6 && fall >= 0 && fall <= 2) {
			return fall == 0 && c > 4.2 ? of(MagusBlocks.GILDED_HOUR) : fall == 1 && c > 4.2 && Math.floorMod((int) Math.round(Math.atan2(v, u + 1) * 5), 2) == 0 ? of(Blocks.CANDLE).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true) : fall == 0 && (Math.abs(v) < 1 || u == -1) ? of(MagusBlocks.GILDED_HOUR) : null;
		}
		if (u == -1 && v == 0 && up > 12 && up < 18 || u == 0 && v == 0 && up > 24) {
			return of(Blocks.IRON_CHAIN);
		}
		if (d > 24 && d < 25.6) {
			double turn = Math.atan2(v, u) / (Math.PI / 8) + 0.5;
			if (Math.abs(turn - Math.round(turn)) * (Math.PI / 8) * d < 0.9) {
				return up < 16 ? of(up == 0 || up == 12 ? MagusBlocks.GILDED_HOUR : Blocks.QUARTZ_PILLAR) : null;
			}
		}
		// The band, up on their step.
		if (az > 22 && v < 0 && ax < 7 && ax > 4 - 5 && up == 0 && az < 28) {
			return az == 23 ? of(Blocks.QUARTZ_SLAB) : of(Blocks.SMOOTH_QUARTZ);
		}
		if (v == -26 && up == 1 && (ax == 2 || ax == 5)) {
			return of(Blocks.NOTE_BLOCK);
		}
		if (up == 0 && u == 27 && v == 27) {
			return chest(Direction.WEST);
		}
		return ax == 27 && az == 27 ? up == 0 ? of(MagusBlocks.GILDED_HOUR) : up == 1 ? of(Blocks.SEA_LANTERN) : null : null;
	}

	/** Which way a tooth is, on a wheel that big. */
	private static BlockState wheel(double p, double q, double r, int teeth) {
		double d = Math.hypot(p, q), a = Math.atan2(q, p) / (Math.PI * 2 / teeth);
		if (d > r + 1.2) {
			return null;
		}
		if (d > r) {
			return Math.abs(a - Math.round(a)) < 0.25 ? of(Blocks.CUT_COPPER.waxed().unaffected()) : null;
		}
		double spoke = Math.atan2(q, p) / (Math.PI / 3);
		return d > r - 1.5 ? of(Blocks.COPPER_BLOCK.waxed().unaffected()) : d < 1.3 ? of(MagusBlocks.GILDED_HOUR) : Math.abs(spoke - Math.round(spoke)) * d < 0.8 ? of(Blocks.CUT_COPPER.waxed().exposed()) : null;
	}

	private static BlockState clockworks(int u, int up, int v, int ax, int az, double d, int a, int b) {
		// Wheels up both walls, and a big one lying down in the middle with a shaft through it.
		if (v == -28 || v == 28) {
			for (int i = -1; i <= 1; i++) {
				BlockState got = wheel(u - i * 15.5, up - 8 - (i == 0 ? 2 : 0), i == 0 ? 7 : 5.6, i == 0 ? 16 : 12);
				if (got != null) {
					return got;
				}
			}
		}
		if (d < 1.5 && up < 24) {
			return of(up % 6 == 0 ? MagusBlocks.GILDED_HOUR : Blocks.POLISHED_DEEPSLATE);
		}
		if (up == 6 || up == 7) {
			BlockState got = wheel(u, v, 11, 24);
			if (got != null) {
				return got;
			}
			got = wheel(u - 15, v - 9, 5, 12);
			if (got != null && up == 7) {
				return got;
			}
		}
		if (u == 15 && v == 9 && up < 22) {
			return of(Blocks.LIGHTNING_ROD.waxed().unaffected());
		}
		if (ax >= 18 && ax <= 21 && az >= 18 && az <= 21) {
			return up < 4 ? of(up == 3 ? MagusBlocks.GILDED_HOUR : Blocks.POLISHED_DEEPSLATE) : up == 4 && ax == 19 && az == 19 ? u > 0 && v < 0 ? chest(Direction.SOUTH) : of(Blocks.LANTERN) : ax == 18 && az == 20 && up == 4 ? null : null;
		}
		// A way up on to the big one.
		if (v >= -2 && v <= 2 && u <= -11 && u >= -17 && up < 6) {
			int step = -11 - u;
			return up == 5 - step ? stairs(Blocks.QUARTZ_STAIRS, Direction.EAST) : up < 5 - step ? of(Blocks.SMOOTH_QUARTZ) : null;
		}
		return null;
	}

	private static BlockState rift(int u, int up, int v, int ax, int az, double d) {
		if (up == 0 && u == 0 && v == 0) {
			return of(MagusBlocks.GILDED_HOUR);
		}
		if (up == 1 && u == 0 && v == 0) {
			return chest(Direction.SOUTH);
		}
		if (ax == 4 && az == 4 && d < 6) {
			return up < 5 ? of(Blocks.QUARTZ_PILLAR) : up == 5 ? of(Blocks.SEA_LANTERN) : null;
		}
		if (d > 9 && d < 20 && up > 2 && up < 12 && hash(u / 2 + 50, v / 2 + 50, up / 2) % 23 == 0 && ax > 4 && az > 4) {
			return of(MagusBlocks.HELD_STONE);
		}
		return lamp(ax, up, az, HALF - 4, HALF - 4, 4);
	}

	private static BlockState barracks(int u, int up, int v, int ax, int az, int a, int b) {
		if (az > 8 && az < 27 && ax > 8 && ax < 27 && Math.floorMod(u, 6) < 2) {
			int k = Math.floorMod(v, 6);
			if (k < 3) {
				// Made, every one of them, with the corners tucked in.
				return up == 0 ? of(k == 0 ? Blocks.WOOL.pick(DyeColor.WHITE) : Blocks.WOOL.pick(DyeColor.BLUE)) : up == 1 && k == 0 && Math.floorMod(u, 6) == 0 && hash(u, v, a + b) % 3 == 0 ? of(Blocks.FLOWER_POT) : null;
			}
			return null;
		}
		if (ax == 29 && az > 6 && up < 4) {
			return Math.floorMod(v, 4) == 0 ? of(Blocks.DARK_OAK_LOG) : up == 1 || up == 3 ? of(Blocks.DARK_OAK_SLAB) : up == 2 && Math.floorMod(v, 4) == 2 ? of(Blocks.DECORATED_POT) : null;
		}
		if (az == 29 && ax == 6 && up == 0) {
			return u > 0 && v > 0 ? chest(Direction.NORTH) : of(Blocks.BARREL);
		}
		if (ax == 7 && az == 7) {
			return up < 16 ? of(up == 0 || up == 10 ? MagusBlocks.GILDED_HOUR : Blocks.QUARTZ_PILLAR) : null;
		}
		return up == 8 && ax == 16 && az == 16 ? hanging(Blocks.LANTERN) : up > 8 && up < WALL + 5 && ax == 16 && az == 16 ? of(Blocks.IRON_CHAIN) : null;
	}

	/** Where everybody comes in. */
	private static BlockState gate(int u, int up, int v, int ax, int az, double d) {
		if (v == 0 && ax <= 3 && up <= 6) {
			return ax < 3 && up < 6 ? of(MagusBlocks.HOUR_GATE) : of(MagusBlocks.GILDED_HOUR);
		}
		if (v == 0 && ax < 2 && up == 7) {
			return of(Blocks.SEA_LANTERN);
		}
		BlockState lamp = lamp(ax, up, az, 12, 12, 6);
		if (lamp != null) {
			return lamp;
		}
		if (Math.max(ax, az) == 22 && Math.min(ax, az) > 6) {
			return up < 2 ? leaves(Blocks.OAK_LEAVES) : null;
		}
		if (u == 9 && v == 9) {
			return up == 0 ? of(MagusBlocks.GILDED_HOUR) : up == 1 ? chest(Direction.NORTH) : null;
		}
		// Four of them, which is how many of the guard it takes to say hello.
		if (ax >= 16 && ax <= 18 && az >= 16 && az <= 18) {
			boolean mid = ax == 17 && az == 17;
			return up == 0 ? of(MagusBlocks.GILDED_HOUR) : up == 1 ? of(Blocks.SMOOTH_QUARTZ) : up < 7 && mid ? of(Blocks.QUARTZ_PILLAR) : up == 7 && mid ? of(MagusBlocks.GILDED_HOUR) : up == 8 && mid ? of(Blocks.SEA_LANTERN) : up == 5 && (ax == 17 || az == 17) ? of(Blocks.SMOOTH_QUARTZ) : null;
		}
		double tree = Math.hypot(ax - 27, az - 12), other = Math.hypot(ax - 12, az - 27);
		if (Math.min(tree, other) < 0.5 && up < 6) {
			return of(Blocks.CHERRY_LOG);
		}
		if (up > 3 && Math.hypot(Math.min(tree, other), (up - 7) * 1.2) < 3.1) {
			return leaves(Blocks.CHERRY_LEAVES);
		}
		if (up == 0 && Math.max(ax, az) < 22 && Math.min(ax, az) > 4 && Math.max(ax, az) > 6) {
			int h = hash(u, v, 52) % 9;
			return h == 0 ? of(Blocks.WHITE_TULIP) : h == 1 ? of(Blocks.CORNFLOWER) : h < 4 ? of(Blocks.SHORT_GRASS) : null;
		}
		return null;
	}

	/** The great one. It has three bits missing. */
	private static BlockState clock(int u, int up, int v, int ax, int az, double d) {
		if (v >= 25 && v <= 29 && ax <= 9) {
			double face = Math.hypot(u, up - 13);
			if (v == 25) {
				if (face < 6.6) {
					return face > 5.5 ? of(MagusBlocks.GILDED_HOUR) : of(MagusBlocks.CLOCK_FACE);
				}
				if (up < 5 && ax < 3) {
					return ax < 2 && up == 2 ? of(MagusBlocks.COGWORK) : up < 4 ? of(Blocks.CUT_COPPER.waxed().unaffected()) : of(MagusBlocks.GILDED_HOUR);
				}
			}
			boolean in = up < 21 || up < 21 + (9 - ax) && up < 30;
			return in ? of(ax == 9 || ax == 8 ? Blocks.QUARTZ_PILLAR : up == 20 ? MagusBlocks.GILDED_HOUR : MagusBlocks.HOUR_BRICKS) : null;
		}
		for (int i = 0; i < 12; i++) {
			double a = Math.PI / 6 * i;
			if (Math.hypot(u - Math.cos(a) * 21, v - Math.sin(a) * 21) < 0.8 && i % 3 != 0) {
				return up == 0 ? of(MagusBlocks.GILDED_HOUR) : up < 7 ? of(Blocks.QUARTZ_PILLAR) : up == 7 ? of(Blocks.SEA_LANTERN) : null;
			}
		}
		return null;
	}

	/** Nobody in here but him. */
	private static BlockState throne(int u, int up, int v, int ax, int az, double d) {
		if (d > RING + 2 && d < RING + 4) {
			double turn = Math.atan2(v, u) / (Math.PI / 8) + 0.5;
			if (Math.abs(turn - Math.round(turn)) * (Math.PI / 8) * d < 1) {
				return up < 16 ? of(up == 0 || up == 13 ? MagusBlocks.GILDED_HOUR : Blocks.QUARTZ_PILLAR) : null;
			}
		}
		if (ax == 27 && az == 27) {
			return up == 0 ? of(MagusBlocks.GILDED_HOUR) : up < 3 ? of(Blocks.SEA_LANTERN) : null;
		}
		return null;
	}

	private static BlockState vault(int u, int up, int v, int ax, int az, double d) {
		if (d < 7 && d > 5.6 && up < 2 && !(u < 0 && az < 2)) {
			return up == 0 ? of(MagusBlocks.HOUR_BRICKS) : (u + v & 1) == 0 ? of(Blocks.LANTERN) : null;
		}
		if (u == 0 && v == 0) {
			return up == 0 ? of(MagusBlocks.GILDED_HOUR) : up == 1 ? of(MagusBlocks.COG_STAND) : null;
		}
		if (up == 0 && u == 2 && v == 2) {
			return chest(Direction.WEST);
		}
		return lamp(ax, up, az, HALF - 4, HALF - 4, 4);
	}

	/** Flat, and empty, apart from what's standing in the middle of it. */
	private static BlockState yard(int u, int up, int v, int ax, int az, double d) {
		if (d > 25 && d < 27 && Math.min(ax, az) > 5) {
			return up < 2 ? of(hash(u, v, up) % 4 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS) : up == 2 && (u + v) % 3 == 0 ? of(Blocks.STONE_BRICK_WALL) : null;
		}
		// There used to be pillars. One of them is still on its way.
		for (int i = 0; i < 4; i++) {
			int pu = (i & 1) == 0 ? 26 : -26, pv = (i & 2) == 0 ? 26 : -26, tall = 3 + hash(pu, pv, 53) % 9;
			double p = Math.hypot(u - pu, v - pv);
			if (p < 2.3 && up < tall - (hash(u, v, 54) & 1)) {
				return of(up == 0 ? MagusBlocks.GILDED_HOUR : p < 1.5 ? Blocks.SMOOTH_QUARTZ : Blocks.QUARTZ_PILLAR);
			}
		}
		if (u > 8 && u < 22 && Math.hypot(v + 24 - (u - 8) * 0.1, up - 2 - (u - 8) * 0.34) < 2.2 && hash(u / 3, 7, 55) % 5 != 0) {
			return of(MagusBlocks.HELD_STONE);
		}
		if (az == 29 && ax > 7 && ax < 25 && up < 4) {
			return ax % 8 == 0 ? of(Blocks.DARK_OAK_LOG) : up == 1 || up == 3 ? of(Blocks.DARK_OAK_SLAB) : null;
		}
		if (up == 0 && d > 6 && d < 25 && hash(u, v, 49) % 70 == 0) {
			return of(Blocks.STONE_BRICK_SLAB);
		}
		return lamp(ax, up, az, 24, 24, 5);
	}
}
