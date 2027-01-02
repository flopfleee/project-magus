package flopfleee.projectmagus.crossing;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The two that are bigger than the rest: the night market, and the court where debts are settled. */
final class Market {
	/** How far out the stalls are, and how many of them. */
	static final int STALLS = 10;
	/** The one that is always shut. */
	static final int WREN = 0;
	private static final Block[] CLOTH = {Blocks.WOOL.pick(DyeColor.GREEN), Blocks.WOOL.pick(DyeColor.RED), Blocks.WOOL.pick(DyeColor.CYAN), Blocks.WOOL.pick(DyeColor.YELLOW), Blocks.WOOL.pick(DyeColor.PURPLE), Blocks.WOOL.pick(DyeColor.ORANGE), Blocks.WOOL.pick(DyeColor.LIGHT_BLUE), Blocks.WOOL.pick(DyeColor.MAGENTA), Blocks.WOOL.pick(DyeColor.LIME), Blocks.WOOL.pick(DyeColor.PINK)};

	private Market() {
	}

	private static BlockState of(Block block) {
		if (block == Blocks.CANDLE) {
			// Somebody goes round and sees to them.
			return block.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true).setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3);
		}
		return block.defaultBlockState();
	}

	/** Which side of the square each of them is on (east, south, west, north), and how far along it. None of them are in the road. */
	private static final int[][] WHERE = {{3, -18}, {3, -9}, {3, 9}, {0, -9}, {0, 9}, {1, 18}, {1, 9}, {1, -9}, {2, 9}, {2, -9}};
	private static final int ROUND = 24;

	static int cos(int stall) {
		return new int[]{1, 0, -1, 0}[WHERE[stall][0]];
	}

	static int sin(int stall) {
		return new int[]{0, 1, 0, -1}[WHERE[stall][0]];
	}

	/** Behind the counter. */
	static Vec3 keeper(int stall) {
		BlockPos at = Roads.market();
		int cos = cos(stall), sin = sin(stall), along = WHERE[stall][1];
		return new Vec3(at.getX() + 0.5 + cos * (ROUND + 1) + Math.abs(sin) * along, Roads.FLOOR, at.getZ() + 0.5 + sin * (ROUND + 1) + Math.abs(cos) * along);
	}

	static float facing(int stall) {
		return (float) Math.toDegrees(Math.atan2(sin(stall), cos(stall))) + 90;
	}

	static BlockState at(int u, int up, int v, int x, int z) {
		double d = Math.hypot(u, v);
		if (d > Roads.MARKET + 1 || up < -1 || up > 34) {
			return null;
		}
		if (up == -1) {
			if (d > Roads.MARKET) {
				return null;
			}
			double a = Math.atan2(v, u);
			boolean star = d < 13 && Math.abs(Math.sin(a * 2)) * d < 2.6 || d > 12 && d < 13.6;
			return of(star ? MagusBlocks.WAYSTONE : d > Roads.MARKET - 3 ? Blocks.POLISHED_ANDESITE : Roads.hash(x, z, 41) % 5 == 0 ? Blocks.STONE_BRICKS : Roads.hash(x, z, 42) % 4 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
		}
		// The biggest signpost that there is, with an arm for everywhere.
		if (d < 9 && up < 30) {
			if (d < 1.5 && up < 27) {
				return of(Blocks.STRIPPED_DARK_OAK_WOOD);
			}
			if (up == 0 && d < 4.6) {
				return of(d < 3.6 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_SLAB);
			}
			if (up == 1 && d < 3 && d > 1.9 && (u + v & 1) == 0) {
				return of(Blocks.CANDLE);
			}
			if (up >= 9 && up < 27 && (up - 9) % 3 < 2) {
				int arm = (up - 9) / 3;
				double a = arm * 2.4 + 0.5, along = u * Math.cos(a) + v * Math.sin(a), across = Math.abs(-u * Math.sin(a) + v * Math.cos(a));
				if (along > 1 && along < 7.4 - arm * 0.3 && across < 0.6) {
					return of(new Block[]{Blocks.SPRUCE_PLANKS, Blocks.WARPED_PLANKS, Blocks.MANGROVE_PLANKS, Blocks.BIRCH_PLANKS, Blocks.CRIMSON_PLANKS, Blocks.OAK_PLANKS}[arm % 6]);
				}
			}
			if (u == 0 && v == 0 && up == 27) {
				return of(Blocks.SEA_LANTERN);
			}
			if (up > 26 && up < 29 && Math.abs(u) + Math.abs(v) == 1) {
				return up == 27 ? of(Blocks.DARK_OAK_TRAPDOOR) : null;
			}
		}
		// There are lines of lanterns from the post to eight poles round the outside. The lines are drawn by whoever is looking
		// (see CrossFx), and all that there is here is the light off them.
		double eighth = Math.atan2(v, u) / (Math.PI / 4) + 0.5, off = Math.abs(eighth - Math.round(eighth)) * (Math.PI / 4) * d;
		if (off < 0.5 && ((int) d == 12 || (int) d == 20 || (int) d == 28) && up == 9) {
			return Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 13);
		}
		if (off < 0.5 && Math.abs(d - 36) < 0.6) {
			return up < 12 ? of(Blocks.STRIPPED_SPRUCE_LOG) : null;
		}
		for (int i = 0; i < STALLS; i++) {
			int cos = cos(i), sin = sin(i), w = u * Math.abs(sin) + v * Math.abs(cos) - WHERE[i][1], o = u * cos + v * sin - ROUND;
			if (Math.abs(w) > 3 || o < -2 || o > 4) {
				continue;
			}
			boolean shut = i == WREN;
			if (Math.abs(w) == 3 && (o == -1 || o == 3)) {
				return up < 4 ? of(Blocks.SPRUCE_FENCE) : up == 4 ? of(CLOTH[i]) : null;
			}
			if (o == -1 && Math.abs(w) < 3) {
				if (up == 0) {
					return of(Blocks.BARREL);
				}
				if (shut && up < 4) {
					return of(Blocks.SPRUCE_TRAPDOOR).setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true).setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.getApproximateNearest(cos, 0, sin));
				}
				if (up == 1 && w % 2 != 0) {
					return of(new Block[]{Blocks.CAKE, Blocks.DECORATED_POT, Blocks.POTTED_AZALEA, Blocks.CANDLE, Blocks.FLOWER_POT, Blocks.BREWING_STAND, Blocks.POTTED_WARPED_FUNGUS, Blocks.AMETHYST_CLUSTER, Blocks.POTTED_TORCHFLOWER, Blocks.SEA_PICKLE}[(i + (w > 0 ? 3 : 0)) % 10]);
				}
			}
			if (o == 3 && Math.abs(w) < 3 && up < 3) {
				return up == 0 && w == 1 ? shut ? Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.getApproximateNearest(-cos, 0, -sin)) : of(Blocks.BARREL) : of(w == -1 && up < 2 ? Blocks.BOOKSHELF : Blocks.STRIPPED_SPRUCE_WOOD);
			}
			int slope = 4 + (o + 2) / 3;
			if (up == slope) {
				return of((w & 1) == 0 ? CLOTH[i] : Blocks.WOOL.pick(DyeColor.WHITE));
			}
			if (up == slope - 1 && w == 0 && o == 0) {
				return of(Blocks.LANTERN).setValue(LanternBlock.HANGING, true);
			}
			return up < slope ? of(Blocks.AIR) : null;
		}
		// A lamp on every corner of the inside, and whatever hasn't been unpacked yet.
		if (Math.abs(u) == Math.abs(v) && Math.abs(u) == 12) {
			return up == 0 ? of(Blocks.CHISELED_STONE_BRICKS) : up < 4 ? of(Blocks.DARK_OAK_FENCE) : up == 4 ? of(Blocks.LANTERN) : null;
		}
		int crate = Roads.hash(u / 2 + 90, v / 2 + 90, 47) % 11;
		if (d > 30 && d < 34 && Math.min(Math.abs(u), Math.abs(v)) > 5 && crate < 4 && up < 1 + crate % 3) {
			return of(crate == 0 ? Blocks.HAY_BLOCK : crate == 1 ? Blocks.BARREL : crate == 2 ? Blocks.SPRUCE_PLANKS : Blocks.DECORATED_POT);
		}
		// Somewhere to sit, and some things in tubs.
		if (up < 3 && d > 15 && d < 17 && Roads.hash(u / 3, v / 3, 44) % 3 == 0 && Math.min(Math.abs(u), Math.abs(v)) > 4) {
			return up == 0 ? of(Roads.hash(u / 3, v / 3, 45) % 2 == 0 ? Blocks.SPRUCE_STAIRS : Blocks.FLOWERING_AZALEA_LEAVES) : null;
		}
		boolean road = Math.min(Math.abs(u), Math.abs(v)) < 4;
		if (up == 0 && d > Roads.MARKET - 1.2 && d <= Roads.MARKET && !road) {
			return of(Blocks.STONE_BRICK_WALL);
		}
		if (u == 7 && v == 7) {
			return up == 0 ? of(MagusBlocks.SIGNPOST) : null;
		}
		// And a door in each of two corners of it.
		for (int way = -1; way <= 1; way += 2) {
			int du = u - 29 * way, dv = v + 20 * way;
			if (dv == 0 && Math.abs(du) <= 1 && up <= 3) {
				return of(du == 0 && up < 3 ? MagusBlocks.WAYWARD_DOOR : up == 3 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STRIPPED_DARK_OAK_LOG);
			}
		}
		return of(Blocks.AIR);
	}

	/** Black and red, like a page that has been added up. */
	static BlockState court(int u, int up, int v, int x, int z) {
		double d = Math.hypot(u, v);
		if (d > Roads.COURT + 1 || up < -1 || up > 22) {
			return null;
		}
		int near = Math.min(Math.abs(u), Math.abs(v)), far = Math.max(Math.abs(u), Math.abs(v));
		if (up == -1) {
			if (d > Roads.COURT) {
				return null;
			}
			if (d < Roads.RING + 1.5) {
				boolean line = Math.abs(d - 9) < 0.6 || Math.abs(d - 18) < 0.6 || Math.abs(d - Roads.RING) < 1;
				if (Math.abs(d - Roads.RING) < 1 && Roads.hash((int) Math.round(Math.atan2(v, u) * 7), 1, 54) % 3 == 0 || line && d < 20 && (Math.abs(u) == Math.abs(v) || near == 0)) {
					return of(Blocks.SHROOMLIGHT);
				}
				return of(line ? Blocks.GILDED_BLACKSTONE : d < 3 ? Blocks.CHISELED_POLISHED_BLACKSTONE : (u + v & 1) == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.RED_NETHER_BRICKS);
			}
			return of(Roads.hash(x, z, 51) % 4 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS);
		}
		// Four ways in, and an arch over each of them.
		if (far >= 30 && far <= 32 && near <= 6) {
			double over = 11 - near * near * 0.14;
			if (near >= 4 && up < 12 || up >= over && up < over + 3.4) {
				return of(up == 11 && near == 0 ? Blocks.SHROOMLIGHT : Roads.hash(u, v, up) % 5 == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS);
			}
			return up < over ? of(Blocks.AIR) : null;
		}
		// Filing. There are nine hundred years of it.
		if (d > Roads.RING + 3 && d < Roads.RING + 7 && near > 6) {
			double a = Math.atan2(v, u), shelf = a / (Math.PI / 24);
			int tall = 7 + Roads.hash((int) Math.floor(shelf), 5, 52) % 5;
			if (up < tall) {
				return of(up == 0 ? Blocks.POLISHED_BLACKSTONE : up % 4 == 0 ? Blocks.DARK_OAK_PLANKS : Math.abs(shelf - Math.round(shelf)) < 0.12 ? Blocks.STRIPPED_DARK_OAK_LOG : Roads.hash(u, v, up) % 3 == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
			}
			return up == tall && Roads.hash(u, v, 53) % 4 == 0 ? of(Blocks.CANDLE) : of(Blocks.AIR);
		}
		if (d > Roads.COURT - 1.2 && d <= Roads.COURT && near > 3 && up == 0) {
			return of(Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
		}
		return up < 20 ? of(Blocks.AIR) : null;
	}
}
