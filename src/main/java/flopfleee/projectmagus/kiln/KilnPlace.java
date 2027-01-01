package flopfleee.projectmagus.kiln;

import static flopfleee.projectmagus.kiln.KilnForge.brick;
import static flopfleee.projectmagus.kiln.KilnForge.grain;
import static flopfleee.projectmagus.kiln.KilnForge.of;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** Somewhere out on the plates that somebody used to work, or that something has since moved into. */
public record KilnPlace(Kind kind, int x, int z, int floor, int turn) {
	/** How much flat ground each of them wants. */
	public static final int WIDE = 13;

	public enum Kind {
		/** A smithy by the road. There is always a map in it, because whoever worked there had to get home as well. */
		WAYSTATION("waystation"),
		/** Where slag hounds sleep. */
		KENNEL("kennel"),
		/** Where the big ones were cast. Not all of them came out. */
		YARD("casting_yard"),
		/** Tents, and whoever is in them. */
		CAMP("camp", new Spot(0, 2, 0, 4), new Spot(0, -4, 0, 1), new Spot(0, 3, 0, -3), new Spot(1, 0, 0, 8), new Spot(0, 7, 6, 5)),
		/** One of hers. Somebody has been keeping the fire in. */
		SHRINE("shrine", new Spot(2, 0, 3, -5), new Spot(0, -3, 3, 1), new Spot(0, 3, 3, 1), new Spot(1, 0, 3, 4)),
		TOWER("watchtower", new Spot(1, 0, 0, 10), new Spot(0, 3, 25, 0), new Spot(0, 0, 25, -3), new Spot(1, 0, 25, 4)),
		/** Four houses and a well. */
		VILLAGE("village", new Spot(0, 4, 0, 0), new Spot(0, -4, 0, 2), new Spot(0, 2, 0, 6), new Spot(1, 0, 0, -6), new Spot(1, 6, 0, 0), new Spot(2, -6, 0, 0)),
		/** What is left of something that came in to get warm. */
		WYRM("wyrm", new Spot(3, 0, 1, -7), new Spot(3, 3, 1, -3), new Spot(3, -2, 1, 3)),
		MINE("mine", new Spot(0, 4, 0, 6), new Spot(1, -4, 0, 6), new Spot(4, 6, -18, 3), new Spot(4, -3, -18, -6));

		public final ResourceKey<LootTable> loot;
		/** Who is usually in. */
		public final java.util.List<Spot> folk;

		Kind(String id, Spot... folk) {
			this.folk = java.util.List.of(folk);
			loot = ResourceKey.create(Registries.LOOT_TABLE, ProjectMagus.id("chests/" + id));
		}
	}

	/** Somebody's place. @param who 0 to 2 are the ranks of the Cinderkin, 3 is a slag hound and 4 is one of the unfinished */
	public record Spot(int who, int u, int up, int v) {
	}

	/** Where something in it is, once it has been turned round. */
	public net.minecraft.world.phys.Vec3 spot(int u, int up, int v) {
		int dx = turn == 0 ? u : turn == 1 ? -v : turn == 2 ? -u : v;
		int dz = turn == 0 ? v : turn == 1 ? u : turn == 2 ? -v : -u;
		return new net.minecraft.world.phys.Vec3(x + dx + 0.5, floor + up, z + dz + 0.5);
	}

	private BlockState turned(BlockState state) {
		return state == null ? null : state.rotate(net.minecraft.world.level.block.Rotation.values()[turn]);
	}

	/** What is there, or null if it is up to the ground. */
	BlockState at(int wx, int y, int wz) {
		int dx = wx - x, dz = wz - z;
		// Each of them can face any way.
		int u = switch (turn) {
			case 0 -> dx;
			case 1 -> dz;
			case 2 -> -dx;
			default -> -dz;
		};
		int v = switch (turn) {
			case 0 -> dz;
			case 1 -> -dx;
			case 2 -> -dz;
			default -> dx;
		};
		int up = y - floor;
		if (up < (kind == Kind.MINE ? -KilnSteads.SHAFT - 3 : -3) || up > 30) {
			return null;
		}
		return switch (kind) {
			case WAYSTATION -> waystation(u, up, v, wx, wz);
			case KENNEL -> kennel(u, up, v, wx, wz);
			case YARD -> yard(u, up, v, wx, wz);
			case CAMP -> turned(KilnSteads.camp(u, up, v, wx, wz));
			case SHRINE -> turned(KilnSteads.shrine(u, up, v, wx, wz));
			case TOWER -> turned(KilnSteads.tower(u, up, v, wx, wz));
			case VILLAGE -> turned(KilnSteads.village(u, up, v, wx, wz));
			case WYRM -> turned(KilnSteads.wyrm(u, up, v, wx, wz));
			case MINE -> turned(KilnSteads.mine(u, up, v, wx, wz));
		};
	}

	private BlockState chest() {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, switch (turn) {
			case 0 -> Direction.SOUTH;
			case 1 -> Direction.WEST;
			case 2 -> Direction.NORTH;
			default -> Direction.EAST;
		});
	}

	private BlockState waystation(int u, int up, int v, int wx, int wz) {
		int au = Math.abs(u), av = Math.abs(v);
		if (au > 7 || av > 7) {
			return null;
		}
		int g = grain(wx, 5, wz);
		if (up < 0) {
			return up == -1 ? of(au == 7 || av == 7 ? g % 3 == 0 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE : g % 5 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_TILES) : of(Blocks.BLACKSTONE);
		}
		// One corner is a beacon, so that people could find it.
		if (u <= -5 && v <= -5 && u >= -7 && v >= -7) {
			boolean mid = u == -6 && v == -6;
			if (up <= 15) {
				return mid && up % 5 == 3 ? of(Blocks.SHROOMLIGHT) : up % 5 == 3 && (u == -6 || v == -6) ? of(Blocks.IRON_BARS) : up % 5 == 0 ? of(Blocks.CHISELED_POLISHED_BLACKSTONE) : brick(wx, up, wz);
			}
			return of(up == 16 ? mid ? Blocks.MAGMA_BLOCK : Blocks.POLISHED_BLACKSTONE_WALL : up == 17 && mid ? Blocks.FIRE : Blocks.AIR);
		}
		if (au > 6 || av > 6) {
			return of(Blocks.AIR);
		}
		boolean corner = au == 6 && av == 6;
		if (corner) {
			return of(up < 7 - (u > 0 && v > 0 ? 4 : 0) ? Blocks.POLISHED_BASALT : Blocks.AIR);
		}
		if (au == 6 || av == 6) {
			if (v == 6 && au <= 1 && up < 4) {
				return of(Blocks.AIR);
			}
			// It has been coming down from one side.
			int tall = 6 - Math.max(0, (u + v) / 3) - g % 2;
			boolean window = up == 2 && (au == 3 || av == 3);
			return up < tall ? window ? of(Blocks.IRON_BARS) : brick(wx, up, wz) : of(Blocks.AIR);
		}
		if (up == 6 && u + v < 1) {
			return of(g % 6 == 0 ? Blocks.AIR : au % 3 == 0 ? Blocks.POLISHED_BASALT : Blocks.DEEPSLATE_TILES);
		}
		// Along the back: a hearth that is still going, and what they worked with.
		if (v <= -4 && au <= 1 && up < 7) {
			boolean mouth = u == 0 && v == -4 && up < 3;
			return mouth ? up == 0 ? Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true) : of(Blocks.AIR) : u == 0 && v == -5 && up < 2 ? of(Blocks.MAGMA_BLOCK) : of(up == 3 ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS);
		}
		if (up == 0) {
			if (u == 4 && v == -5) {
				return chest();
			}
			if (u == 3 && v == -2) {
				return of(Blocks.CHIPPED_ANVIL);
			}
			if (u == 5 && v == -3) {
				return of(Blocks.SMITHING_TABLE);
			}
			if (u == -5 && v == 1 || u == -5 && v == 2) {
				return of(Blocks.BARREL);
			}
			if (u == -4 && v == 4) {
				return of(Blocks.LANTERN);
			}
			if (u > 1 && v > 1 && g % 4 == 0) {
				return of(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
			}
		}
		if (u == 0 && v == 0 && (up == 5 || up == 4)) {
			return of(up == 5 ? Blocks.IRON_CHAIN : Blocks.SHROOMLIGHT);
		}
		return of(Blocks.AIR);
	}

	private BlockState kennel(int u, int up, int v, int wx, int wz) {
		double flat = Math.sqrt(u * u + v * v);
		double r = Math.sqrt(u * u + v * v + up * up * 1.7);
		if (flat > 11) {
			return null;
		}
		int g = grain(wx, up, wz);
		if (up < 0) {
			return up == -1 && flat < 7 ? of(g % 7 == 0 ? Blocks.MAGMA_BLOCK : g % 4 == 0 ? Blocks.BONE_BLOCK : Blocks.SOUL_SOIL) : of(Blocks.BLACKSTONE);
		}
		boolean way = Math.abs(u) <= 2 && v > 0 && up <= 3;
		if (r < 10.5 && r >= 7 && !way) {
			return of(g % 9 == 0 ? Blocks.MAGMA_BLOCK : g % 3 == 0 ? Blocks.BASALT : Blocks.BLACKSTONE);
		}
		// Ribs, out of something a good deal bigger than a hound.
		if (!way && flat < 11 && up < 9 && Math.floorMod(v, 4) == 0 && Math.abs(r - 11) < 0.7) {
			return of(Blocks.BONE_BLOCK);
		}
		if (up == 0 && flat < 6) {
			if (u == 0 && v == -5) {
				return chest();
			}
			if (g % 11 == 0) {
				return of(Blocks.BONE_BLOCK);
			}
		}
		return r < 7 || way ? of(Blocks.AIR) : null;
	}

	/** Somebody lying on their back in a mould. How thick they are there, or nothing. */
	private static int figure(int u, int v) {
		int au = Math.abs(u);
		if (v >= -9 && v <= -7 && au <= 1) {
			return 2;
		}
		if (v >= -6 && v <= 0 && au <= 2) {
			return 2;
		}
		if (v >= -6 && v <= -5 && au == 3) {
			return 1;
		}
		if (v >= -6 && v <= 1 && au == 4) {
			return 1;
		}
		return v >= 1 && v <= 9 && au >= 1 && au <= 2 ? 1 : 0;
	}

	private BlockState yard(int u, int up, int v, int wx, int wz) {
		if (Math.abs(u) > 13 || Math.abs(v) > 12) {
			return null;
		}
		int g = grain(wx, up, wz);
		int which = u < 0 ? 0 : 1;
		int lu = Math.abs(u) - 7;
		boolean bed = Math.abs(lu) <= 5 && Math.abs(v) <= 10;
		if (up < 0) {
			if (bed && up >= -2) {
				int thick = figure(lu, v);
				if (thick > 0 && (which == 0 || v > -3)) {
					return of(g % 8 == 0 ? Blocks.MAGMA_BLOCK : Blocks.POLISHED_DEEPSLATE);
				}
				return up == -1 && thick > 0 ? of(Blocks.AIR) : MagusBlocks.SAND_BED.defaultBlockState();
			}
			return of(up == -1 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.BLACKSTONE);
		}
		if (bed && up == 0 && figure(lu, v) == 2 && which == 0) {
			return of(Blocks.POLISHED_DEEPSLATE);
		}
		boolean rim = Math.abs(lu) == 6 && Math.abs(v) <= 11 || Math.abs(v) == 11 && Math.abs(lu) <= 6;
		if (rim && up == 0) {
			return of(g % 6 == 0 ? Blocks.AIR : Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		// What they were lifted out with.
		if (u == 0 && v == -12 && up < 14) {
			return of(up % 5 == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_BASALT);
		}
		if (up == 13 && u == 0 && v > -12 && v < 2 || up == 13 && v == 0 && Math.abs(u) <= 7) {
			return of(Blocks.POLISHED_BASALT);
		}
		if (up >= 6 && up < 13 && v == 0 && Math.abs(u) == 7) {
			return of(up == 6 ? Blocks.CHISELED_DEEPSLATE : Blocks.IRON_CHAIN);
		}
		if (up == 0 && u == 0 && v == -10) {
			return chest();
		}
		if (Math.abs(u) == 13 && Math.abs(v) == 12 && up < 4) {
			return of(up < 2 ? Blocks.POLISHED_BLACKSTONE_WALL : up == 2 ? Blocks.MAGMA_BLOCK : Blocks.FIRE);
		}
		return of(Blocks.AIR);
	}
}
