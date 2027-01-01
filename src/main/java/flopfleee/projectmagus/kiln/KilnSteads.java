package flopfleee.projectmagus.kiln;

import static flopfleee.projectmagus.kiln.KilnForge.brick;
import static flopfleee.projectmagus.kiln.KilnForge.grain;
import static flopfleee.projectmagus.kiln.KilnForge.of;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where the Cinderkin live, and what they have built round. Everything here is laid out as if it faced south: u goes right,
 * v comes towards whoever is at the door. {@link KilnPlace} turns it round afterwards.
 */
final class KilnSteads {
	private KilnSteads() {
	}

	private static final Block RED = Blocks.WOOL.pick(DyeColor.RED), BLACK = Blocks.WOOL.pick(DyeColor.BLACK), ORANGE = Blocks.WOOL.pick(DyeColor.ORANGE);

	private static BlockState chest() {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH);
	}

	private static BlockState ladder(Direction way) {
		return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, way);
	}

	private static BlockState hanging() {
		return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState air() {
		return of(Blocks.AIR);
	}

	/** A bowl of fire on a stick. */
	private static BlockState torch(int up, int tall) {
		return up < tall ? of(Blocks.POLISHED_BLACKSTONE_WALL) : up == tall ? of(Blocks.MAGMA_BLOCK) : up == tall + 1 ? of(Blocks.FIRE) : air();
	}

	// ------------------------------------------------------------------ camp

	/** Three tents, a pot on the boil, and somebody up a ladder keeping a lookout. */
	static BlockState camp(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		if (r > 12.5) {
			return null;
		}
		int g = grain(wx, up, wz);
		int au = Math.abs(u), av = Math.abs(v);
		if (up < 0) {
			boolean path = r < 4.5 || au <= 1 && v > 0;
			return up == -1 ? of(r < 2.3 ? Blocks.COBBLED_DEEPSLATE : path ? g % 3 == 0 ? Blocks.PACKED_MUD : Blocks.SOUL_SOIL : g % 4 == 0 ? Blocks.SOUL_SOIL : g % 9 == 0 ? Blocks.GRAVEL : Blocks.BLACKSTONE) : of(Blocks.BLACKSTONE);
		}
		// The fire, and what is for dinner.
		if (r < 1.5 && up == 0) {
			return u == 0 && v == 0 ? Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true) : air();
		}
		if (v == 0 && au == 2 && up < 4) {
			return of(Blocks.POLISHED_BLACKSTONE_WALL);
		}
		if (v == 0 && au <= 2 && up == 4) {
			return of(Blocks.POLISHED_BASALT);
		}
		if (u == 0 && v == 0 && (up == 2 || up == 3)) {
			return of(up == 2 ? Blocks.CAULDRON : Blocks.IRON_CHAIN);
		}
		if (up == 0 && Math.abs(r - 3.6) < 0.5 && g % 3 == 0 && au > 1) {
			return of(Blocks.STRIPPED_CRIMSON_STEM); // something to sit on
		}
		BlockState tent = tent(u + 7, up, v + 3, RED, false);
		tent = tent != null ? tent : tent(u - 7, up, v + 3, ORANGE, false);
		tent = tent != null ? tent : tent(u, up, v + 8, BLACK, true);
		if (tent != null) {
			return tent;
		}
		BlockState post = lookout(u - 7, up, v - 5);
		if (post != null) {
			return post;
		}
		// Sharp sticks, apart from at the front.
		if (Math.abs(r - 11.6) < 0.6 && !(au < 4 && v > 0)) {
			int h = grain(wx, 1, wz) % 5;
			return h == 0 ? air() : up < 1 + h % 3 ? of(Blocks.POLISHED_BASALT) : up == 1 + h % 3 ? of(Blocks.POINTED_DRIPSTONE) : air();
		}
		if (au == 4 && v == 11) {
			return torch(up, 3);
		}
		if (up == 0) {
			if (u == -5 && v == 5) {
				return of(Blocks.BARREL);
			}
			if (u == -6 && v == 5 || u == -5 && v == 6) {
				return of(g % 2 == 0 ? Blocks.BARREL : Blocks.HAY_BLOCK);
			}
			if (u == -6 && v == 7) {
				return of(Blocks.SMITHING_TABLE);
			}
		}
		return air();
	}

	/** An A of cloth, open at the front. @param chief whether it is the one with the chest in it */
	private static BlockState tent(int a, int up, int b, Block cloth, boolean chief) {
		int aa = Math.abs(a);
		if (aa > 3 || b < -3 || b > 2 || up > 4) {
			return null;
		}
		if (up == 4) {
			return a == 0 ? of(Blocks.POLISHED_BASALT) : null;
		}
		int slope = 3 - aa;
		if (up == slope) {
			return of(Math.floorMod(b, 3) == 1 ? BLACK == cloth ? RED : BLACK : cloth);
		}
		if (up > slope) {
			return null;
		}
		if (b == -3) {
			return of(cloth);
		}
		if (up == 0) {
			if (chief && a == 0 && b == -2) {
				return chest();
			}
			if (aa == 1 && b >= -2 && b <= -1) {
				return of(Blocks.CARPET.pick(b == -2 ? DyeColor.WHITE : DyeColor.RED));
			}
			if (aa == 2 && b == 0) {
				return of(a > 0 ? Blocks.BARREL : Blocks.LANTERN);
			}
		}
		return air();
	}

	private static BlockState lookout(int a, int up, int b) {
		int aa = Math.abs(a), ab = Math.abs(b);
		if (aa > 1 || ab > 2 || up > 9) {
			return null;
		}
		if (ab == 2) {
			return a == 0 && b == 2 && up < 6 ? ladder(Direction.SOUTH) : up > 0 ? null : air();
		}
		if (up < 5) {
			return aa == 1 && ab == 1 ? of(Blocks.CRIMSON_STEM) : a == 0 && b == 1 ? of(Blocks.CRIMSON_PLANKS) : air();
		}
		if (up == 5) {
			return of(Blocks.CRIMSON_PLANKS);
		}
		if (up == 6) {
			return a == 0 && b == 1 ? air() : aa == 1 || ab == 1 ? of(Blocks.CRIMSON_FENCE) : air();
		}
		if (up < 9) {
			return aa == 1 && ab == 1 ? of(Blocks.CRIMSON_FENCE) : air();
		}
		return of(a == 0 && b == 0 ? Blocks.SHROOMLIGHT : Blocks.CRIMSON_SLAB);
	}

	// ------------------------------------------------------------------ watchtower

	private static final int TOWER = 25;

	/** How many steps it takes to go once round. */
	private static final int ROUND = 11;

	/** Somewhere to see the whole of it from, if you don't mind stairs, and whoever is on them. */
	static BlockState tower(int u, int up, int v, int wx, int wz) {
		double r = Math.sqrt(u * u + v * v);
		if (r > 9) {
			return null;
		}
		int au = Math.abs(u), g = grain(wx, up, wz);
		if (up < 0) {
			return up == -1 ? of(r < 4.6 ? Blocks.DEEPSLATE_TILES : g % 3 == 0 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS) : brick(wx, up, wz);
		}
		if (r <= 0.5) {
			return up < TOWER ? of(Blocks.POLISHED_BASALT) : of(up == TOWER ? Blocks.MAGMA_BLOCK : up == TOWER + 1 ? Blocks.FIRE : Blocks.AIR);
		}
		if (up >= TOWER - 1) {
			// The top, which leans out further than the rest.
			if (r > 6.6) {
				return air();
			}
			if (up == TOWER - 1) {
				return r < 4.2 && hole(u, v) ? air() : of(r > 5.5 ? Blocks.CHISELED_POLISHED_BLACKSTONE : r < 1.9 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
			}
			if (up == TOWER) {
				return u == -4 && v == 0 ? chest() : r < 1.9 && r > 1.2 ? of(Blocks.POLISHED_BLACKSTONE_WALL) : r > 5.5 ? brick(wx, up, wz) : air();
			}
			if (r > 5.5) {
				boolean tooth = (int) Math.floor(Math.atan2(v, u) * 8 / Math.PI + 16.5) % 2 == 0;
				return up < TOWER + 2 && tooth ? brick(wx, up, wz) : air();
			}
			return air();
		}
		if (r > 5.5) {
			if (au <= 1 && v > 0 && up < 3) {
				return air();
			}
			double lean = up > TOWER - 5 ? (up - TOWER + 5) * 0.45 : up < 4 ? (4 - up) * 0.5 : 0;
			return r <= 5.5 + lean ? brick(wx, up, wz) : air();
		}
		if (r > 4.2) {
			if (au <= 1 && v > 0 && up < 3) {
				return air();
			}
			boolean slit = up % 7 == 5 && (u == 0 || v == 0);
			return slit ? of(Blocks.IRON_BARS) : up % 7 == 0 ? of(Blocks.CHISELED_POLISHED_BLACKSTONE) : brick(wx, up, wz);
		}
		// Round and round.
		if (up < TOWER - 1 && Math.floorMod(up, ROUND) == step(u, v)) {
			return of(g % 4 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		return air();
	}

	private static int step(int u, int v) {
		double a = (Math.atan2(v, u) - Math.PI * 0.62) / (Math.PI * 2);
		return Math.floorMod((int) Math.floor((a + 2) * ROUND), ROUND);
	}

	/** Where the stairs come out. */
	private static boolean hole(int u, int v) {
		int last = Math.floorMod(TOWER - 1, ROUND);
		int back = Math.floorMod(last - step(u, v), ROUND);
		return back >= 1 && back <= 4;
	}

	// ------------------------------------------------------------------ shrine

	/** One of Solenne's. The roof has gone in at the front. The fire hasn't gone out. */
	static BlockState shrine(int u, int up, int v, int wx, int wz) {
		int au = Math.abs(u), av = Math.abs(v);
		if (au > 11 || av > 13) {
			return null;
		}
		int g = grain(wx, up, wz);
		if (up < 0) {
			return of(up == -1 ? g % 5 == 0 ? Blocks.BLACKSTONE : Blocks.POLISHED_BLACKSTONE : Blocks.BLACKSTONE);
		}
		int a = up;
		if (up < 3) {
			boolean base = au <= 10 - a && v >= -12 + a && v <= 12 - a * (au <= 4 ? 1 : 3);
			if (up == 2 && au <= 8 && v >= -10 && v <= 4) {
				return Math.hypot(u, v + 2) < 1.5 ? of(Blocks.LAVA) : of(u == 0 || au == 4 ? Blocks.GILDED_BLACKSTONE : (u + v & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.DEEPSLATE_TILES);
			}
			return base ? of(g % 7 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS) : air();
		}
		int h = up - 3;
		// A lip round the fire, so that nobody walks into it while they are looking up.
		if (h == 0 && Math.hypot(u, v + 2) >= 1.5 && Math.hypot(u, v + 2) < 2.9) {
			return of(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
		}
		boolean gone = v > 0 && grain(Math.floorDiv(wx, 3), 2, Math.floorDiv(wz, 3)) % 5 < 3;
		if (au == 7 && Math.floorMod(v, 3) == 1 && v >= -11 && v <= 4) {
			int tall = v >= 1 && u > 0 ? 4 : v == 4 ? 7 : 11;
			return h < tall ? of(h == 0 || h == 10 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BASALT) : air();
		}
		// The back wall, with the sun on it, which was her idea of a self-portrait.
		if (v == -11 && au <= 7 && h < 11) {
			double sun = Math.hypot(u, h - 6);
			boolean ray = sun < 5.2 && Math.abs(Math.sin(Math.atan2(h - 6, u) * 4)) < 0.28;
			return of(sun < 1.6 ? Blocks.SHROOMLIGHT : sun < 2.9 ? Blocks.STAINED_GLASS.pick(DyeColor.ORANGE) : ray ? Blocks.GILDED_BLACKSTONE : h % 5 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		if (v == -12 && au <= 7 && h < 11) {
			return Math.hypot(u, h - 6) < 2.9 ? of(Blocks.SHROOMLIGHT) : brick(wx, up, wz);
		}
		if (h == 11 && au <= 8 && v >= -12 && v <= 5) {
			boolean edge = au >= 7 || v <= -11 || v >= 4;
			return gone && !(au >= 7 && v < 3 && u < 0) ? air() : edge ? of(Blocks.POLISHED_BLACKSTONE_BRICKS) : air();
		}
		if (h > 11 && v >= -12 && v <= 5) {
			int ridge = 12 + (8 - au) / 2;
			if (gone) {
				return air();
			}
			return h == ridge ? of(au == 0 || au == 8 ? Blocks.GILDED_BLACKSTONE : Blocks.DEEPSLATE_TILES) : h < ridge && (v == -12 || v == 5) ? brick(wx, up, wz) : air();
		}
		// Her hammer, on her anvil. The size that she used it, or near enough.
		if (v <= -6 && v >= -8 && au <= 2) {
			if (h < 3) {
				return h == 1 && (au == 2 || v != -7) ? air() : of(h == 2 ? Blocks.POLISHED_DEEPSLATE : Blocks.CHISELED_DEEPSLATE);
			}
			if (h == 3 || h == 4) {
				return v == -7 || h == 3 && au < 2 ? of(Blocks.IRON_BLOCK) : air();
			}
			if (u == 0 && v == -7 && h < 10) {
				return of(h == 9 ? Blocks.GILDED_BLACKSTONE : Blocks.CRIMSON_STEM);
			}
		}
		if (au == 5 && v == -8) {
			return torch(h, 2);
		}
		if (h == 0) {
			if (u == 4 && v == -10) {
				return chest();
			}
			if (u == -5 && v == -4) {
				return Blocks.CAMPFIRE.defaultBlockState(); // the soup
			}
			if (au == 5 && (v == 1 || v == -2)) {
				return of(Blocks.CRIMSON_SLAB); // for anybody who came to sit
			}
			if (v > 0 && au > 2 && g % 9 == 0) {
				return of(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
			}
		}
		if (u == -5 && v == -4 && h == 1) {
			return of(Blocks.CAULDRON);
		}
		if (au == 9 && v == 9) {
			return torch(up, 5);
		}
		return air();
	}

	// ------------------------------------------------------------------ village

	/** They live in kilns. It is the only sort of house that any of them has ever seen. */
	static BlockState village(int u, int up, int v, int wx, int wz) {
		int au = Math.abs(u), av = Math.abs(v), g = grain(wx, up, wz);
		if (au > 13 || av > 13) {
			return null;
		}
		double mid = Math.sqrt(u * u + v * v);
		if (up < 0) {
			boolean path = au <= 1 || av <= 1 || mid < 5;
			return up == -1 ? of(path ? g % 4 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS : g % 5 == 0 ? Blocks.SOUL_SOIL : Blocks.PACKED_MUD) : of(Blocks.BLACKSTONE);
		}
		// The well. You wouldn't want to drink it.
		if (mid < 3) {
			if (up == 0) {
				return of(mid < 1.8 ? Blocks.LAVA : Blocks.POLISHED_BLACKSTONE_BRICKS);
			}
			if (au == 2 && av == 2) {
				return of(up < 4 ? Blocks.POLISHED_BLACKSTONE_WALL : Blocks.AIR);
			}
			if (up == 4 || up == 5) {
				return up == 4 && (au < 3 && av < 3) ? of(Blocks.DEEPSLATE_TILES) : up == 5 && au < 2 && av < 2 ? of(Blocks.DEEPSLATE_TILE_SLAB) : air();
			}
			return u == 0 && v == 0 && up == 3 ? of(Blocks.IRON_CHAIN) : air();
		}
		int a = au - 8, b = av - 8;
		int which = (u > 0 ? 1 : 0) + (v > 0 ? 2 : 0);
		double r = Math.sqrt(a * a + b * b);
		double wide = up < 4 ? 4.5 : Math.max(1.6, 4.5 - (up - 3) * 0.62);
		int tall = which == 1 ? 13 : 11;
		if (r <= wide && up < tall) {
			// Each door looks at the well.
			boolean door = a < 0 && b == 0 && r > 2.4;
			if (door && up < 2) {
				return air();
			}
			if (r > wide - 1.25 || up > 6) {
				if (up > 7 && r < 0.8) {
					return of(up == 8 ? Blocks.MAGMA_BLOCK : up == 9 ? Blocks.FIRE : Blocks.AIR);
				}
				boolean window = up == 2 && a == 0 && b > 0;
				return window ? of(Blocks.STAINED_GLASS.pick(DyeColor.ORANGE)) : up == 4 || up == tall - 1 ? of(Blocks.CHISELED_DEEPSLATE) : of(g % 7 == 0 ? Blocks.MUD_BRICKS : g % 3 == 0 ? Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN) : Blocks.BRICKS);
			}
			if (up == 0) {
				if (a == 2 && b == 1) {
					return which == 1 ? chest() : of(which == 2 ? Blocks.BLAST_FURNACE : Blocks.BARREL);
				}
				if (a == 1 && b == -2) {
					return of(which == 0 ? Blocks.SMITHING_TABLE : which == 3 ? Blocks.CARTOGRAPHY_TABLE : Blocks.BARREL);
				}
				if (a >= 0 && a <= 1 && b == 2) {
					return of(Blocks.CARPET.pick(a == 0 ? DyeColor.RED : DyeColor.WHITE));
				}
				return Math.abs(a) + Math.abs(b) < 2 ? of(Blocks.CARPET.pick(DyeColor.ORANGE)) : air();
			}
			return up == 5 && r < 0.5 ? hanging() : up == 6 ? of(Blocks.DEEPSLATE_TILES) : air();
		}
		// Washing. It dries quickly.
		if (v == 11 && au <= 3 && up <= 3) {
			return au == 3 ? of(Blocks.CRIMSON_FENCE) : up == 3 ? of(Blocks.CRIMSON_FENCE) : up == 2 && u != 0 ? of(u == -2 ? RED : u == 2 ? ORANGE : BLACK) : air();
		}
		if (av == 0 && au == 12 || u == 0 && v == -12) {
			return torch(up, 3);
		}
		if (up == 0 && u == 3 && v == -10 || up == 0 && u == 2 && v == -11) {
			return of(Blocks.HAY_BLOCK);
		}
		return air();
	}

	// ------------------------------------------------------------------ the wyrm

	/** The first things to breathe fire came somewhere warm to stop. This one is mostly ribs now. */
	static BlockState wyrm(int u, int up, int v, int wx, int wz) {
		int g = grain(wx, up, wz);
		int au = Math.abs(u);
		if (up < 0) {
			return up == -1 && au < 7 ? of(g % 6 == 0 ? Blocks.BONE_BLOCK : g % 3 == 0 ? Blocks.SOUL_SOIL : Blocks.BLACKSTONE) : of(Blocks.BLACKSTONE);
		}
		double bend = 2.2 * Math.sin(v * 0.24);
		if (v >= 6) {
			// The head, on its chin.
			double w = v < 9 ? 3.6 : 3.6 - (v - 9) * 0.5;
			double x = Math.abs(u - 2.2 * Math.sin(6 * 0.24));
			if (x <= w) {
				boolean eye = up >= 4 && up <= 5 && v >= 7 && v <= 8 && x > w - 1.3;
				if (eye) {
					return of(x > w - 0.6 ? Blocks.AIR : Blocks.SHROOMLIGHT);
				}
				if (up == 0 && v < 13) {
					return of(Blocks.BONE_BLOCK);
				}
				if (up == 1 || up == 2) {
					boolean tooth = x > w - 1 && (v & 1) == 0 && v > 8;
					return tooth ? of(Blocks.QUARTZ_BLOCK) : v == 6 && x < 1.5 ? of(Blocks.MAGMA_BLOCK) : air();
				}
				int top = v < 9 ? 7 : 7 - (v - 8) / 2;
				return up <= top && up >= 3 ? of(Blocks.BONE_BLOCK) : up <= top + 3 && v <= 7 && up > top && x > w - 1.4 && up - top <= 9 - v + 1 ? of(Blocks.BASALT) : air();
			}
			return air();
		}
		double x = u - bend;
		double high = v < -7 ? Math.max(0, 9 + (v + 7) * 1.8) : 9 + 0.8 * Math.sin(v * 0.4);
		if (Math.abs(x) <= 1 && Math.abs(up - high) < 1.1) {
			return of(Blocks.BONE_BLOCK);
		}
		if (Math.abs(x) <= 0.6 && up > high && up < high + 3.2 && Math.floorMod(v, 3) == 0) {
			return of(Blocks.BASALT);
		}
		if (v >= -9 && Math.floorMod(v, 3) == 0) {
			double size = 7.4 - Math.max(0, -3 - v) * 0.7;
			double out = Math.hypot(x / size, up / Math.max(1, high));
			if (Math.abs(out - 1) < 0.1 + 0.02 * (9 - up) && up <= high) {
				boolean snapped = grain(wx > 0 ? 1 : 2, v, wz) % 9 == 0 && up > 4;
				return snapped ? air() : of(Blocks.BONE_BLOCK);
			}
		}
		// It had been eating the metal. That might have been what did it.
		if (up == 0 && v >= -5 && v <= 2 && Math.abs(x) < 3) {
			if (v == -1 && Math.abs(x) < 0.5) {
				return chest();
			}
			return g % 9 == 0 ? MagusBlocks.KILNSTEEL_ORE.defaultBlockState() : g % 7 == 0 ? of(Blocks.MAGMA_BLOCK) : air();
		}
		return air();
	}

	// ------------------------------------------------------------------ the mine

	/** How far down it goes. */
	static final int SHAFT = 19;

	/** A wheel over a hole, and at the bottom of the hole, the reason for it. */
	static BlockState mine(int u, int up, int v, int wx, int wz) {
		int au = Math.abs(u), av = Math.abs(v), g = grain(wx, up, wz);
		double r = Math.sqrt(u * u + v * v);
		if (up >= 0) {
			if (r > 11.5) {
				return null;
			}
			if (up < 12 && au == 4 && av == 4) {
				return of(Blocks.CRIMSON_STEM);
			}
			if ((up == 11 || up == 5) && (au == 4 && av < 4 || av == 4 && au < 4)) {
				return of(up == 11 ? Blocks.CRIMSON_PLANKS : Blocks.CRIMSON_FENCE);
			}
			if (up == 11 && v == 0 && au < 4) {
				return of(Blocks.POLISHED_BASALT); // what it turns on
			}
			if (u == 0 && up >= 8 && up < 16) {
				double wheel = Math.hypot(v, up - 11.5);
				return Math.abs(wheel - 3.4) < 0.55 ? of(Blocks.POLISHED_DEEPSLATE) : wheel < 0.9 ? of(Blocks.GILDED_BLACKSTONE) : wheel < 3.4 && (v == 0 || up == 11 || up == 12) ? of(Blocks.IRON_BARS) : air();
			}
			if (up == 0) {
				if (au <= 3 && av <= 3 && (au == 3 || av == 3)) {
					return v == 3 && au <= 1 ? air() : of(Blocks.CRIMSON_FENCE);
				}
				// Whatever came up that wasn't any good.
				if (Math.hypot(u + 7, v + 3) < 3) {
					return of(g % 3 == 0 ? Blocks.TUFF : Blocks.COBBLED_DEEPSLATE);
				}
				if (u == 7 && v >= -3 && v <= 0) {
					return of(v == -3 ? Blocks.SMITHING_TABLE : v == -1 ? Blocks.BARREL : Blocks.AIR);
				}
			}
			if (up == 1 && Math.hypot(u + 7, v + 3) < 1.7) {
				return of(Blocks.COBBLED_DEEPSLATE);
			}
			if (au == 6 && v == 8) {
				return torch(up, 2);
			}
			return air();
		}
		if (up == -1 && (au > 2 || av > 2)) {
			return r > 11.5 ? of(Blocks.BLACKSTONE) : of(g % 4 == 0 ? Blocks.GRAVEL : g % 3 == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.BLACKSTONE);
		}
		int down = -up;
		if (down > SHAFT + 1) {
			return of(Blocks.BLACKSTONE);
		}
		if (au <= 2 && av <= 2 && down < SHAFT) {
			if (v == -2 && u == 0) {
				return ladder(Direction.SOUTH);
			}
			return au == 2 && av == 2 ? of(Blocks.CRIMSON_STEM) : down % 6 == 0 && au == 2 && v == 0 ? of(Blocks.SHROOMLIGHT) : air();
		}
		// The gallery, with props.
		boolean gallery = down <= SHAFT && down > SHAFT - 5;
		double room = 9.4 + 1.6 * Math.sin(Math.atan2(v, u) * 5 + 1) - (down == SHAFT - 4 ? 1.4 : 0);
		if (gallery && r < room) {
			boolean prop = Math.abs(au - 5) < 0.5 && Math.abs(av - 5) < 0.5;
			if (prop) {
				return of(Blocks.CRIMSON_STEM);
			}
			if (down == SHAFT - 4 && (au == 5 || av == 5)) {
				return of(Blocks.CRIMSON_PLANKS);
			}
			if (down == SHAFT) {
				if (u == -6 && v == 0) {
					return chest();
				}
				if (v == 0 && u > 2) {
					return of(Blocks.RAIL).setValue(net.minecraft.world.level.block.RailBlock.SHAPE, net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST);
				}
				if (au == 4 && av == 4) {
					return of(Blocks.LANTERN);
				}
				if (g % 23 == 0) {
					return of(Blocks.COBBLED_DEEPSLATE);
				}
			}
			return air();
		}
		if (gallery && r < room + 1.6) {
			int vein = grain(wx / 2, up / 2, wz / 2);
			return vein % 7 == 0 && g % 2 == 0 ? MagusBlocks.KILNSTEEL_ORE.defaultBlockState() : of(g % 8 == 0 ? Blocks.MAGMA_BLOCK : g % 3 == 0 ? Blocks.TUFF : Blocks.BLACKSTONE);
		}
		return of(down == SHAFT + 1 && g % 9 == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE);
	}
}
