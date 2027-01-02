package flopfleee.projectmagus.gloam;

import static flopfleee.projectmagus.gloam.GloamLand.grain;
import static flopfleee.projectmagus.gloam.GloamLand.of;
import static flopfleee.projectmagus.gloam.GloamLand.stone;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What is built where, all of it facing south: u goes right, and v comes towards you. */
final class GloamSteads {
	private static final Block BROWN = Blocks.WOOL.pick(DyeColor.BROWN), GREY = Blocks.WOOL.pick(DyeColor.GRAY), PURPLE = Blocks.WOOL.pick(DyeColor.PURPLE), WHITE = Blocks.WOOL.pick(DyeColor.WHITE);

	private GloamSteads() {
	}

	private static BlockState air() {
		return of(Blocks.AIR);
	}

	private static BlockState chest() {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
	}

	private static BlockState ladder(Direction way) {
		return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, way);
	}

	static BlockState leaves(Block block) {
		return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	private static BlockState hanging() {
		return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState beam(Direction.Axis axis) {
		return Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
	}

	private static BlockState ground(int up, int g) {
		return of(up == -1 ? g % 6 == 0 ? Blocks.COARSE_DIRT : g % 4 == 0 ? Blocks.PODZOL : Blocks.GRASS_BLOCK : Blocks.DIRT);
	}

	// ------------------------------------------------------------------ the hollow

	static BlockState hollow(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		int g = grain(wx, up, wz);
		if (up < 0) {
			return r < 5 && up == -1 ? of(Blocks.DARK_OAK_PLANKS) : up > -3 && r < 12 ? ground(up, g) : null;
		}
		double flare = up < 6 ? (6 - up) * 0.45 * (0.6 + 0.4 * Math.sin(Math.atan2(v, u) * 7)) : 0;
		double wall = 6.6 - up * 0.07 + flare;
		if (up < 24 && r < wall) {
			boolean door = Math.abs(u) <= 1 && v > 0 && up < 3;
			if (r < 4.8) {
				if (up == 6 || up == 12) {
					return u == 0 && v == -4 ? ladder(Direction.SOUTH) : of(Blocks.DARK_OAK_PLANKS);
				}
				if (up >= 17) {
					return of(Blocks.DARK_OAK_WOOD);
				}
				if (u == 0 && v == -4 && up < 13) {
					return ladder(Direction.SOUTH);
				}
				if (u == 0 && v == 0 && (up == 5 || up == 11 || up == 16)) {
					return hanging();
				}
				int in = up < 6 ? up : up < 12 ? up - 7 : up - 13;
				if (in == 0) {
					if (up == 0) {
						return u == 3 && v == -2 ? of(Blocks.BARREL) : u == 3 && v == -1 ? of(Blocks.CRAFTING_TABLE) : u == -3 && v == -2 ? of(Blocks.BOOKSHELF) : u == -3 && v == 0 ? of(Blocks.POTTED_CRIMSON_ROOTS) : Math.abs(u) < 2 && Math.abs(v) < 2 ? of(Blocks.CARPET.pick(DyeColor.PURPLE)) : air();
					}
					if (up == 7) {
						return u == 3 && v == 0 ? of(Blocks.CARPET.pick(DyeColor.WHITE)) : u == 3 && v == 1 ? of(Blocks.CARPET.pick(DyeColor.BLUE)) : u == -3 && v == 1 ? of(Blocks.BOOKSHELF) : air();
					}
					return u == 2 && v == 2 ? chest() : air();
				}
				return air();
			}
			if (door) {
				return air();
			}
			boolean window = (up == 9 || up == 14) && (u == 0 || v == 0) && v > -4;
			return window ? of(Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE)) : of(g % 9 == 0 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_WOOD);
		}
		// It died at the top first.
		for (int i = 0; i < 5; i++) {
			double a = i * 1.257 + 0.4, t = (up - 18 - i) / 11.0;
			if (t >= 0 && t < 1) {
				double bx = Math.cos(a) * (3 + 8 * t), bz = Math.sin(a) * (3 + 8 * t);
				if (Math.hypot(u - bx, v - bz) < 1.7 - t) {
					return of(Blocks.DARK_OAK_WOOD);
				}
				if (t > 0.55 && Math.hypot(u - bx, v - bz) < 3.3 && g % 3 > 0) {
					return leaves(Blocks.DARK_OAK_LEAVES);
				}
			}
		}
		if (up == 0 && r < 11 && g % 13 == 0 && v < 8) {
			return MagusBlocks.DUSKCAP.defaultBlockState();
		}
		return up < 18 && r < 9 ? air() : null;
	}

	// ------------------------------------------------------------------ camp

	static BlockState camp(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		int g = grain(wx, up, wz), au = Math.abs(u), av = Math.abs(v);
		if (r > 12.4) {
			return null;
		}
		if (up < 0) {
			return up < -3 ? null : up == -1 && r < 2.4 ? of(Blocks.MOSSY_COBBLESTONE) : ground(up, r < 5 ? 6 : g);
		}
		// Blue fire. It can't be seen from as far off.
		if (r < 1.5 && up == 0) {
			return u == 0 && v == 0 ? of(Blocks.SOUL_CAMPFIRE) : air();
		}
		for (int i = 0; i < 3; i++) {
			BlockState shelter = i == 0 ? shelter(u + 7, up, v + 2, BROWN) : i == 1 ? shelter(u - 7, up, v + 3, GREY) : shelter(u, up, v + 8, PURPLE);
			if (shelter != null) {
				return i == 2 && up == 0 && u == 0 && v == -9 ? chest() : shelter;
			}
		}
		// Hides, drying.
		if (v == 6 && au >= 5 && au <= 8 && up < 4) {
			return au == 5 || au == 8 ? of(Blocks.DARK_OAK_FENCE) : up == 3 ? of(Blocks.DARK_OAK_FENCE) : up > 0 ? of(u > 0 ? BROWN : WHITE) : air();
		}
		if (up == 0 && Math.abs(r - 3.5) < 0.5 && g % 3 == 0) {
			return beam(au > av ? Direction.Axis.Z : Direction.Axis.X);
		}
		if (u == -9 && v == -6 && up < 3) {
			return of(up == 2 ? Blocks.TARGET : Blocks.HAY_BLOCK);
		}
		if (up == 0) {
			if (u == 4 && v == -5) {
				return of(Blocks.FLETCHING_TABLE);
			}
			if (u == -4 && v == -5) {
				return of(Blocks.BARREL);
			}
			if (r > 10 && g % 4 == 0) {
				return MagusBlocks.HUSHFERN.defaultBlockState();
			}
		}
		return air();
	}

	/** One sheet, held up at the front and pegged down at the back. */
	private static BlockState shelter(int a, int up, int b, Block cloth) {
		if (Math.abs(a) > 2 || b < -3 || b > 2) {
			return null;
		}
		int roof = Math.min(4, b + 3);
		if (up == roof && !(b == 2)) {
			return of(cloth);
		}
		if (b == 2) {
			return Math.abs(a) == 2 && up < 5 ? of(Blocks.DARK_OAK_FENCE) : up == 5 ? beam(Direction.Axis.X) : up == 4 ? of(cloth) : up < 5 ? air() : null;
		}
		if (up > roof) {
			return null;
		}
		return up == 0 && b == 0 && Math.abs(a) == 1 ? of(Blocks.CARPET.pick(a > 0 ? DyeColor.BROWN : DyeColor.LIGHT_GRAY)) : air();
	}

	// ------------------------------------------------------------------ stones

	static BlockState stones(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		int g = grain(wx, up, wz);
		if (r > 12.5) {
			return null;
		}
		if (up < 0) {
			if (up < -3) {
				return null;
			}
			if (r < 2.6) {
				return of(up == -1 ? r < 1.8 ? Blocks.WATER : Blocks.CHISELED_STONE_BRICKS : Blocks.STONE);
			}
			return up == -1 && (Math.abs(r - 6) < 0.6 || Math.abs(Math.sin(Math.atan2(v, u) * 4.5)) * r < 0.6) ? of(g % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.CALCITE) : of(up == -1 ? g % 3 == 0 ? Blocks.PALE_MOSS_BLOCK : Blocks.GRASS_BLOCK : Blocks.DIRT);
		}
		for (int i = 0; i < 9; i++) {
			double a = i * Math.PI * 2 / 9;
			double cx = Math.cos(a) * 9.5, cz = Math.sin(a) * 9.5;
			double in = (u - cx) * Math.cos(a) + (v - cz) * Math.sin(a), side = -(u - cx) * Math.sin(a) + (v - cz) * Math.cos(a);
			int tall = i == 2 || i == 7 ? 2 : 6 + i * 5 % 4;
			if (Math.abs(in) < 0.9 && Math.abs(side) < 1.6 && up < tall) {
				// Every one of them has a face, if the light is right.
				return up == tall - 2 && Math.abs(side) < 0.7 && in < 0 && tall > 4 ? of(Blocks.CHISELED_DEEPSLATE) : of(g % 4 == 0 ? Blocks.MOSSY_COBBLESTONE : g % 3 == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.STONE);
			}
			if (i % 3 == 0 && up == tall && Math.abs(in) < 0.9 && side > -1.6 && side < 5.5) {
				return of(Blocks.STONE);
			}
		}
		if (up == 0) {
			if (u == 0 && v == -5) {
				return chest();
			}
			if (r > 3 && r < 9 && g % 9 == 0) {
				return MagusBlocks.MOONPETAL.defaultBlockState();
			}
		}
		return air();
	}

	// ------------------------------------------------------------------ ruin

	static BlockState ruin(int u, int up, int v, int wx, int wz) {
		int au = Math.abs(u), av = Math.abs(v), g = grain(wx, up, wz);
		if (au > 11 || av > 13) {
			return null;
		}
		if (up < 0) {
			return up < -4 ? null : au < 10 && av < 12 && up == -1 ? of(Blocks.STONE_BRICKS) : ground(up, g);
		}
		if (up == 0) {
			boolean floor = au <= 9 && av <= 11;
			if (!floor) {
				return air();
			}
			double m = Math.hypot(u, v);
			// A pattern in the floor, with an eye in the middle of it.
			return of(m < 1.5 ? Blocks.CRYING_OBSIDIAN : m < 4.4 && m > 3.4 ? Blocks.CALCITE : m < 2.6 ? Blocks.DEEPSLATE_TILES : g % 5 == 0 ? Blocks.MOSS_BLOCK : (u + v & 1) == 0 ? Blocks.STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
		}
		int broken = grain(wx > 0 ? wx / 2 : wx / 2 - 1, 3, wz > 0 ? wz / 2 : wz / 2 - 1) % 9;
		if ((au == 8 || au == 9) && Math.floorMod(v + 11, 5) < 2 && av <= 11) {
			int tall = 3 + grain(u > 0 ? 1 : 2, 5, Math.floorDiv(v + 11, 5) + wx * 0) % 7;
			return up <= tall ? of(up == 9 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS) : air();
		}
		if (v <= -10 && v >= -11 && au <= 7) {
			// The far wall, and somebody big with antlers, as far up as it goes.
			boolean figure = au <= 1 && up >= 2 && up <= 7 || up >= 8 && up <= 10 && (au == up - 6 || au == up - 7 && up % 2 == 0) || up == 5 && au == 2;
			int tall = 11 - broken % 5 - (au > 5 ? 3 : 0);
			return up <= tall ? figure && v == -10 ? of(Blocks.CALCITE) : stone(wx, up, wz) : air();
		}
		if (au == 9 && av < 10 && up <= broken - 3) {
			return stone(wx, up, wz);
		}
		if (up == 1) {
			if (u == 0 && v == -8) {
				return chest();
			}
			if (au == 3 && v == -8) {
				return of(Blocks.SOUL_LANTERN);
			}
			if (g % 17 == 0 && au > 2) {
				return of(Blocks.MOSSY_COBBLESTONE);
			}
			if (g % 11 == 0 && au > 2) {
				return MagusBlocks.HUSHFERN.defaultBlockState();
			}
		}
		return air();
	}

	// ------------------------------------------------------------------ shrine

	/** Hers, but not very big. She didn't like people going to any trouble. */
	static BlockState shrine(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		int au = Math.abs(u), g = grain(wx, up, wz);
		if (r > 11.5) {
			return null;
		}
		if (up < 0) {
			return up < -3 ? null : up == -1 && au <= 1 && v > 4 ? of(g % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.CALCITE) : up == -1 ? of(Blocks.GRASS_BLOCK) : of(Blocks.DIRT);
		}
		if (up == 0 && r < 5.5) {
			return of(r > 4.5 ? Blocks.STONE_BRICK_SLAB : g % 4 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
		}
		// Antlers, over the top of everything.
		for (int s = -1; s <= 1; s += 2) {
			double t = up / 13.0;
			double bx = s * (6.2 + 1.5 * Math.sin(t * 3.1)), bz = -1.5;
			if (up < 14 && Math.hypot(u - bx * (1 - 0.6 * t * t), v - bz) < 1.15 - 0.35 * t) {
				return of(Blocks.BONE_BLOCK);
			}
			for (int i = 0; i < 3; i++) {
				double at = 5 + i * 3.2, k = (up - at) / 3.5;
				if (k >= 0 && k < 1 && Math.hypot(u - (bx * (1 - 0.6 * (at / 13) * (at / 13)) + s * 2.6 * k), v - bz - (i - 1) * 2 * k) < 0.75) {
					return of(Blocks.BONE_BLOCK);
				}
			}
		}
		// A hart, lying down.
		if (up > 0 && up < 8 && Math.abs(v + 2) < 3 && au < 3) {
			double body = Math.hypot(u / 1.5, Math.hypot((v + 2.5) / 2.4, (up - 1.4) / 1.5));
			double neck = Math.hypot(u / 0.9, Math.hypot(v + 1 - (up - 3) * 0.25, 0));
			if (body < 1 || up >= 2 && up <= 5 && neck < 0.9 || up == 5 && u == 0 && v == 1) {
				return of(g % 5 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.POLISHED_DIORITE);
			}
			if (up >= 6 && up <= 7 && v == -1 && (au == up - 5 || au == 2 && up == 7)) {
				return of(Blocks.END_ROD);
			}
		}
		if (up == 1 && v == 3 && au == 3) {
			return of(Blocks.SOUL_LANTERN);
		}
		if (up == 1 && u == 2 && v == -3) {
			return of(Blocks.POLISHED_DIORITE);
		}
		if (up == 1 && u == 0 && v == 4) {
			return chest();
		}
		if (up == 0 && r > 6 && g % 5 == 0 && !(au <= 1 && v > 0)) {
			return g % 10 == 0 ? MagusBlocks.MOONPETAL.defaultBlockState() : MagusBlocks.HUSHFERN.defaultBlockState();
		}
		return air();
	}

	// ------------------------------------------------------------------ nest

	/** Silk, and a good deal of it. */
	static BlockState nest(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		int g = grain(wx, up, wz);
		if (r > 12.5) {
			return null;
		}
		if (up < 0) {
			return up < -3 ? null : up == -1 ? of(g % 4 == 0 ? WHITE : g % 3 == 0 ? Blocks.PODZOL : Blocks.GRASS_BLOCK) : of(Blocks.DIRT);
		}
		double[][] trunks = {{-9, -5, 17}, {8, -7, 21}, {9, 5, 14}, {-7, 7, 19}};
		for (double[] t : trunks) {
			double d = Math.hypot(u - t[0], v - t[1]);
			if (up < t[2] && d < 1.7 + Math.max(0, 3 - up) * 0.4) {
				return of(Blocks.DARK_OAK_WOOD);
			}
		}
		// Ropes of it, slung from one to the next and sagging in the middle.
		for (int i = 0; i < 4; i++) {
			double[] a = trunks[i], b = trunks[(i + 1) % 4];
			for (int k = 0; k < 2; k++) {
				double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
				double t = ((u - a[0]) * dx + (v - a[1]) * dz) / (len * len);
				if (t > 0 && t < 1) {
					double off = Math.abs((u - a[0]) * dz - (v - a[1]) * dx) / len;
					double h = 11 - 5 * k - 4.5 * Math.sin(t * Math.PI);
					if (off < 0.75 && Math.abs(up - h) < 0.8) {
						return of(WHITE);
					}
					if (off < 0.5 && up < h && up > h - 3 && g % 3 == 0) {
						return of(Blocks.COBWEB);
					}
				}
			}
		}
		// Cocoons. Somebody has hung them up.
		double[][] eggs = {{0, -4, 2.6, 4.5}, {5, -1, 1.5, 7}, {-4, 2, 1.6, 6.5}};
		for (double[] e : eggs) {
			double d = Math.hypot((u - e[0]) / e[2], Math.hypot((v - e[1]) / e[2], (up - e[3]) / (e[2] * 1.7)));
			if (d < 1) {
				return e[2] > 2 && d < 0.72 ? up == 2 && u == 0 && v == -4 ? chest() : up > 5 && d < 0.3 ? of(Blocks.SEA_LANTERN) : air() : e[2] > 2 && v == -2 && u == 0 && up > 1 && up < 4 ? air() : d < 0.4 ? of(Blocks.SEA_LANTERN) : of(WHITE);
			}
		}
		if (u == 0 && (v == -1 && up == 0 || v == -2 && up <= 1)) {
			return of(WHITE);
		}
		if (up == 0 && g % 19 == 0 && r > 3) {
			return of(Blocks.COBWEB);
		}
		return up < 14 ? air() : null;
	}

	// ------------------------------------------------------------------ village

	/** Each tree: across, along, how thick, and how high the top of it is. */
	private static final double[][] TREES = {{0, 0, 2.9, 36}, {0, 19, 2.3, 33}, {17, 6, 2.4, 35}, {11, -15, 2.2, 34}, {-11, -15, 2.4, 37}, {-17, 6, 2.2, 33}};
	private static final int DECK = 14;

	static BlockState village(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		int g = grain(wx, up, wz);
		if (r > 27.5) {
			return null;
		}
		if (up < 0) {
			return up < -3 ? null : ground(up, g);
		}
		for (int i = 0; i < TREES.length; i++) {
			double[] t = TREES[i];
			double a = u - t[0], b = v - t[1], d = Math.hypot(a, b);
			if (d > 9.5) {
				continue;
			}
			// Up the middle one and the one at the front.
			if (i < 2 && a == 0 && b == Math.ceil(t[2]) && up <= DECK) {
				return ladder(Direction.SOUTH);
			}
			if (up < t[3] && d < t[2] + (up < 4 ? (4 - up) * 0.35 * (0.7 + 0.3 * Math.sin(Math.atan2(b, a) * 5)) : 0) && !(i < 2 && a == 0 && b > t[2] - 0.2 && up < DECK + 3)) {
				return of(Blocks.DARK_OAK_WOOD);
			}
			double deck = i == 0 ? 7.4 : 5.7;
			if (up == DECK && d < deck) {
				return i < 2 && a == 0 && b == Math.ceil(t[2]) ? ladder(Direction.SOUTH) : of(d > deck - 1 ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_PLANKS);
			}
			if (up == DECK - 1 && d < deck - 1.4 && (Math.abs(a) < 0.6 || Math.abs(b) < 0.6) && !(i < 2 && a == 0 && b > 0)) {
				return of(Blocks.DARK_OAK_WOOD);
			}
			if (up > DECK && up < DECK + 10 && d < deck) {
				BlockState hut = i == 0 ? null : hut(a, up - DECK - 1, b, t, i, g);
				if (hut != null) {
					return hut;
				}
				if (i == 0 && up == DECK + 1) {
					if (a == -4 && b == -4) {
						return of(Blocks.FLETCHING_TABLE);
					}
					if (a == 4 && b == -4) {
						return of(Blocks.SOUL_CAMPFIRE);
					}
					if (a == 5 && b == 3 || a == -5 && b == -2) {
						return of(Blocks.BARREL);
					}
				}
			}
		}
		// Ropes and planks. They move about a bit, or they would if they could.
		int[][] ways = {{0, 1}, {0, 2}, {0, 3}, {0, 4}, {0, 5}, {1, 2}, {3, 4}, {5, 1}};
		for (int[] w : ways) {
			double[] a = TREES[w[0]], b = TREES[w[1]];
			double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
			double t = ((u - a[0]) * dx + (v - a[1]) * dz) / (len * len);
			if (t <= 0 || t >= 1) {
				continue;
			}
			double off = Math.abs((u - a[0]) * dz - (v - a[1]) * dx) / len;
			int sag = DECK - (t > 0.45 && t < 0.55 && len > 20 ? 1 : 0);
			if (off < 1.45 && up == sag) {
				return of(Blocks.DARK_OAK_PLANKS);
			}
			boolean clear = true;
			for (int i : w) {
				clear &= Math.hypot(u - TREES[i][0], v - TREES[i][1]) > (i == 0 ? 7.6 : 5.9);
			}
			if (clear && off >= 1.45 && off < 2.3 && (up == sag || up == sag + 1)) {
				return of(up == sag ? Blocks.STRIPPED_DARK_OAK_LOG : Blocks.DARK_OAK_FENCE);
			}
		}
		if (up == DECK + 1) {
			for (int i = 0; i < TREES.length; i++) {
				double d = Math.hypot(u - TREES[i][0], v - TREES[i][1]), deck = i == 0 ? 7.4 : 5.7;
				if (d < deck && d > deck - 1 && !bridged(u, v)) {
					return of(Blocks.DARK_OAK_FENCE);
				}
			}
		}
		if (up >= DECK && up <= DECK + 3 && bridged(u, v)) {
			return air();
		}
		for (double[] t : TREES) {
			double d = Math.hypot((u - t[0]) / 8.5, Math.hypot((v - t[1]) / 8.5, (up - t[3] + 2) / 4.6));
			if (d < 1 && d > 0.55 - 0.3 * (g % 3) && g % 9 > 0) {
				return leaves(Blocks.DARK_OAK_LEAVES);
			}
			if (up < t[3] - 4 && up > t[3] - 9 && Math.hypot(u - t[0], v - t[1]) < 8 && grain(wx, 2, wz) % 23 == 0) {
				return up == (int) t[3] - 8 ? hanging() : of(Blocks.IRON_CHAIN);
			}
		}
		if (up == 0 && g % 6 == 0) {
			return g % 30 == 0 ? MagusBlocks.DUSKCAP.defaultBlockState() : MagusBlocks.HUSHFERN.defaultBlockState();
		}
		return up < 26 ? air() : null;
	}

	private static boolean bridged(int u, int v) {
		int[][] ways = {{0, 1}, {0, 2}, {0, 3}, {0, 4}, {0, 5}, {1, 2}, {3, 4}, {5, 1}};
		for (int[] w : ways) {
			double[] a = TREES[w[0]], b = TREES[w[1]];
			double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.hypot(dx, dz);
			double t = ((u - a[0]) * dx + (v - a[1]) * dz) / (len * len);
			if (t > 0 && t < 1 && Math.abs((u - a[0]) * dz - (v - a[1]) * dx) / len < 1.45) {
				return true;
			}
		}
		return false;
	}

	/** Half a house, round the side of the tree that faces away from everybody else. */
	private static BlockState hut(double a, int in, double b, double[] t, int which, int g) {
		double away = Math.hypot(t[0], t[1]);
		double out = (a * t[0] + b * t[1]) / away, d = Math.hypot(a, b), across = Math.abs(a * t[1] - b * t[0]) / away;
		if (out < -0.4 || d > 5 || in > 7) {
			return null;
		}
		double roof = 5.2 - Math.max(0, in - 2) * 0.95;
		if (in >= 3) {
			return d < roof && d > roof - 1.5 ? of(g % 4 == 0 ? GREY : BROWN) : in < 6 && d < roof ? air() : null;
		}
		if (d > 4) {
			return in == 1 && across < 0.8 ? of(Blocks.STAINED_GLASS.pick(DyeColor.PURPLE)) : of(Blocks.DARK_OAK_PLANKS);
		}
		if (out < 0.6 && across > 2.8) {
			return in < 2 ? null : of(Blocks.DARK_OAK_PLANKS);
		}
		if (in == 0 && out > 1) {
			if (which == 4 && d > 3 && across < 0.8) {
				return of(Blocks.CHEST);
			}
			return d > 3 && across > 1.5 && g % 2 == 0 ? of(g % 4 == 0 ? Blocks.BARREL : Blocks.BOOKSHELF) : d > 2.6 ? of(Blocks.CARPET.pick(DyeColor.PURPLE)) : null;
		}
		return null;
	}

	// ------------------------------------------------------------------ the Lodge

	/** Where she hung up her coat. One long room, and a hole in the roof for the moon to come in by. */
	static BlockPos loom(BlockPos lodge) {
		return new BlockPos(lodge.getX(), GloamLand.FLOOR + 1, lodge.getZ() + 2);
	}

	static BlockPos basin(BlockPos lodge) {
		return new BlockPos(lodge.getX(), GloamLand.FLOOR + 1, lodge.getZ() - 9);
	}

	static BlockState lodge(int x, int y, int z) {
		var site = GloamLand.lodge();
		int u = x - site.getX(), v = z - site.getZ(), up = y - GloamLand.FLOOR;
		int au = Math.abs(u), av = Math.abs(v), g = grain(x, y, z);
		double r = Math.sqrt(u * u + v * v);
		if (r > GloamLand.LODGE || up < -5 || up > 30) {
			return null;
		}
		boolean path = au <= 2 && v > 18;
		if (up == 1 && u == 0 && v == 2) {
			return MagusBlocks.LOOM.defaultBlockState();
		}
		if (up == 1 && u == 0 && v == -9) {
			return MagusBlocks.BASIN.defaultBlockState();
		}
		if (up < 0) {
			return up == -1 ? of(path ? g % 4 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.CALCITE : Blocks.GRASS_BLOCK) : of(Blocks.DIRT);
		}
		if (au <= 13 && v >= -20 && v <= 20) {
			double slope = 17.5 - au * 1.12;
			boolean gable = v == -18 || v == 18;
			if (up == 0 && au <= 11 && av <= 19) {
				return of(au == 11 || av == 19 ? Blocks.MOSSY_STONE_BRICKS : au <= 1 ? Blocks.PALE_OAK_PLANKS : Blocks.DARK_OAK_PLANKS);
			}
			boolean hole = Math.hypot(u, v + 9) < 3.3 && up > 10;
			if (up > 0 && Math.abs(up - slope) < 0.85 && !hole) {
				return of((v + 20) % 6 == 0 ? Blocks.DARK_OAK_LOG : g % 7 == 0 ? Blocks.MOSS_BLOCK : Blocks.DARK_OAK_PLANKS);
			}
			if (up > slope) {
				return antlers(u, up, v);
			}
			if (hole) {
				return air();
			}
			if (gable) {
				if (v == 18 && au <= 2 && up > 0 && up < 6 - (au == 2 ? 1 : 0)) {
					return air();
				}
				double eye = Math.hypot(u, up - 10);
				return eye < 1.3 ? of(Blocks.SEA_LANTERN) : eye < 2.6 ? of(Blocks.STAINED_GLASS.pick(DyeColor.PURPLE)) : up % 5 == 0 ? beam(Direction.Axis.X) : of(Blocks.STRIPPED_DARK_OAK_WOOD);
			}
			if (av > 18) {
				return up == 1 && v == 19 && au == 3 ? of(Blocks.SOUL_LANTERN) : air();
			}
			// Posts down both sides, with a beam across every pair.
			if (au == 7 && Math.floorMod(v, 6) == 0 && up < 10) {
				return of(Blocks.DARK_OAK_LOG);
			}
			if (up == 9 && au <= 7 && Math.floorMod(v, 6) == 0) {
				return beam(Direction.Axis.X);
			}
			if (up == 8 && u == 0 && Math.floorMod(v, 6) == 0 && v != -6 && v != -12) {
				return hanging();
			}
			if (up == 1) {
				if (au == 9 && Math.floorMod(v, 6) < 3 && av < 16) {
					return of(Math.floorMod(v, 6) == 0 ? Blocks.BOOKSHELF : g % 2 == 0 ? Blocks.BARREL : Blocks.CARPET.pick(DyeColor.BROWN));
				}
				if (au >= 3 && au <= 4 && v >= 8 && v <= 13) {
					return of(au == 3 ? Blocks.DARK_OAK_SLAB : Blocks.CARPET.pick(DyeColor.PURPLE));
				}
				if (au <= 1 && v >= 6 && v <= 16) {
					return of(Blocks.CARPET.pick(au == 0 ? DyeColor.PURPLE : DyeColor.BLUE));
				}
			}
			// What she caught, and was sorry about.
			if (au == 10 - up / 3 && up == 5 && Math.floorMod(v, 6) == 3) {
				return of(Blocks.BONE_BLOCK);
			}
			if (v == -17 && au <= 3 && up > 0 && up < 9) {
				return au == 3 || up == 8 ? of(Blocks.PALE_OAK_LOG) : up == 1 ? of(Blocks.SOUL_SAND) : up == 2 && au < 2 ? of(Blocks.SOUL_FIRE) : up < 8 ? air() : null;
			}
			return air();
		}
		if (up == 0 && u == 8 && v == 24) {
			return MagusBlocks.DUSK_ARCH.defaultBlockState();
		}
		if (au == 4 && (v == 23 || v == 28) && up < 4) {
			return of(up < 3 ? Blocks.DARK_OAK_FENCE : Blocks.SOUL_LANTERN);
		}
		return up == 0 && !path && g % 9 == 0 && r < 31 ? g % 27 == 0 ? MagusBlocks.MOONPETAL.defaultBlockState() : MagusBlocks.HUSHFERN.defaultBlockState() : up < 26 ? air() : null;
	}

	private static BlockState antlers(int u, int up, int v) {
		int au = Math.abs(u);
		if (v != 19 || up < 16 || up > 27) {
			return air();
		}
		int k = up - 16;
		boolean branch = au == 2 + k / 2 || k == 5 && au >= 4 && au <= 7 || k == 8 && au >= 6 && au <= 8 || k > 5 && k < 8 && au == 7 || k > 8 && au == 8;
		return branch ? of(Blocks.BONE_BLOCK) : air();
	}

	// ------------------------------------------------------------------ the glade

	/** What she dreamt of, which was somewhere to sit, and somebody coming. */
	static BlockState glade(int x, int y, int z) {
		var site = GloamLand.glade();
		int u = x - site.getX(), v = z - site.getZ(), up = y - GloamLand.FLOOR;
		double r = Math.sqrt(u * u + v * v);
		int g = grain(x, y, z);
		if (r > GloamLand.GLADE || up < -5 || up > 52) {
			return null;
		}
		boolean way = Math.abs(u) <= 3 && v > 20;
		if (up < 0) {
			return up == -1 ? of(way ? g % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.CALCITE : r < 33 ? g % 7 == 0 ? Blocks.GRASS_BLOCK : Blocks.PALE_MOSS_BLOCK : Blocks.GRASS_BLOCK) : of(Blocks.DIRT);
		}
		for (int i = 0; i < GloamLand.LANTERNS; i++) {
			var at = GloamLand.lantern(i);
			if (x == at.getX() && z == at.getZ() && up <= 3) {
				return up == 3 ? MagusBlocks.MOON_LANTERN.defaultBlockState() : of(up == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_WALL);
			}
		}
		// The tree. Nothing that big has ever been that quiet.
		double tu = u, tv = v + 22, d = Math.hypot(tu, tv), around = Math.atan2(tv, tu);
		double trunk = 5.2 - up * 0.07 + (up < 8 ? (8 - up) * 0.55 * Math.max(0, 0.45 + 0.55 * Math.sin(around * 6 + 1)) : 0);
		if (up < 34 && d < trunk) {
			return of(Blocks.PALE_OAK_WOOD);
		}
		for (int i = 0; i < 7; i++) {
			double a = i * 0.9 + 0.2, t = (up - 17 - i * 1.3) / 14.0;
			if (t >= 0 && t < 1 && Math.hypot(tu - Math.cos(a) * (2 + 17 * t), tv - Math.sin(a) * (2 + 17 * t)) < 1.9 - 1.1 * t) {
				return of(Blocks.PALE_OAK_WOOD);
			}
		}
		double crown = Math.hypot(d / 21, (up - 35) / 9.0) + 0.05 * (g % 4);
		if (crown < 1 && crown > 0.5) {
			return leaves(Blocks.PALE_OAK_LEAVES);
		}
		if (up >= 12 && up < 29 && d > 7 && d < 18 && grain(x, 4, z) % 31 == 0 && up > 15 + grain(x, 5, z) % 9) {
			return of(Blocks.PALE_HANGING_MOSS);
		}
		// The swing.
		if (v == -12 && Math.abs(u) <= 1 && up == 1) {
			return of(Blocks.PALE_OAK_SLAB);
		}
		if (v == -12 && Math.abs(u) == 2 && up > 0 && up < 27) {
			return of(Blocks.IRON_CHAIN);
		}
		// Thorns all the way round, with a way in.
		double edge = Math.abs(r - 36.5 - 1.3 * Math.sin(Math.atan2(v, u) * 9));
		if (edge < 3.2 && !(Math.abs(u) <= 3 && v > 0)) {
			double tall = 9 + 4 * Math.sin(Math.atan2(v, u) * 13) - edge * 1.6;
			return up < tall ? g % 3 == 0 ? of(Blocks.PALE_OAK_WOOD) : leaves(Blocks.PALE_OAK_LEAVES) : up < 12 ? air() : null;
		}
		if (up == 0 && !way && r < 40) {
			int p = grain(x, 9, z) % 100;
			return p < (r > 24 ? 13 : 4) ? MagusBlocks.MOONPETAL.defaultBlockState() : p < (r > 24 ? 16 : 6) ? MagusBlocks.MOONFLAX.defaultBlockState() : air();
		}
		return air();
	}

	/** Two trees that have grown into each other, and a light between them that isn't from anywhere. */
	static BlockState door(int x, int y, int z) {
		int up = y - GloamLand.FLOOR;
		double r = Math.sqrt(x * x + z * z);
		int g = grain(x, y, z);
		if (r > GloamLand.DOOR || up < -5 || up > 20) {
			return null;
		}
		if (up < 0) {
			return of(up == -1 ? r < 3 ? Blocks.CALCITE : Blocks.GRASS_BLOCK : Blocks.DIRT);
		}
		if (x == 0 && z == -1 && up == 0) {
			return MagusBlocks.DUSK_ARCH.defaultBlockState();
		}
		for (int s = -1; s <= 1; s += 2) {
			double t = Mth.clamp(up / 9.0, 0, 1.2);
			double cx = s * 4.2 * Math.cos(t * Math.PI / 2);
			if (up < 11 && Math.hypot(x - cx, z + 1) < 1.5 - 0.06 * up) {
				return of(Blocks.PALE_OAK_WOOD);
			}
		}
		double top = Math.hypot(Math.hypot(x, z + 1) / 6, (up - 12) / 3.6);
		if (top < 1 && g % 7 > 0) {
			return leaves(Blocks.PALE_OAK_LEAVES);
		}
		return up == 0 && r > 4 && g % 5 == 0 ? MagusBlocks.MOONPETAL.defaultBlockState() : air();
	}
}
