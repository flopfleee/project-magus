package flopfleee.projectmagus.crossing;

import flopfleee.projectmagus.crossing.CrossGenerator.Land;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What there is in the corners of a crossroads. u and v go outwards from the middle of the corner, so less than nothing is
 * towards the road, whichever corner it is.
 */
final class Roadside {
	static final int TREES = 0, POND = 1, STALL = 2, HOUSE = 3, CAMP = 4, WELL = 5, GRAVES = 6, SHRINE = 7, FIELD = 8, TOWER = 9, STATUE = 10, WAGON = 11, DOOR = 12, GATE = 13, GIBBET = 14;

	private static final int[][] SORTS = {
			{TREES, POND, STALL, CAMP, WELL, TREES, WAGON, HOUSE}, {FIELD, FIELD, HOUSE, WAGON, WELL, STALL, TREES}, {WELL, TOWER, CAMP, GRAVES, STATUE, WAGON, TREES}, {TREES, TREES, CAMP, HOUSE, POND, GRAVES, TOWER},
			{HOUSE, HOUSE, HOUSE, STALL, WELL, STATUE, SHRINE}, {TREES, TOWER, GIBBET, SHRINE, GRAVES, CAMP}, {STATUE, TOWER, SHRINE, TREES, GRAVES}, {TREES, TREES, POND, SHRINE, STATUE, CAMP}};

	private Roadside() {
	}

	static int of(Land land, int hash) {
		int[] sorts = SORTS[land.ordinal()];
		return sorts[hash / 3 % sorts.length];
	}

	private static BlockState of(Block block) {
		if (block == Blocks.CANDLE) {
			// Somebody goes round and sees to them.
			return block.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true).setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3);
		}
		return block.defaultBlockState();
	}

	static BlockState leaves(Block block) {
		return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
	}

	private static Block log(Land land) {
		return switch (land) {
			case MEADOW -> Blocks.CHERRY_LOG;
			case HARVEST -> Blocks.OAK_LOG;
			case DESERT -> Blocks.ACACIA_LOG;
			case SNOW -> Blocks.SPRUCE_LOG;
			case TOWN -> Blocks.DARK_OAK_LOG;
			case ASH -> Blocks.CRIMSON_STEM;
			case PALE -> Blocks.PALE_OAK_LOG;
			case JUNGLE -> Blocks.JUNGLE_LOG;
		};
	}

	private static BlockState leaf(Land land) {
		return switch (land) {
			case MEADOW -> leaves(Blocks.CHERRY_LEAVES);
			case HARVEST -> leaves(Blocks.OAK_LEAVES);
			case DESERT -> leaves(Blocks.ACACIA_LEAVES);
			case SNOW -> leaves(Blocks.SPRUCE_LEAVES);
			case TOWN -> leaves(Blocks.DARK_OAK_LEAVES);
			case ASH -> of(Blocks.NETHER_WART_BLOCK);
			case PALE -> leaves(Blocks.PALE_OAK_LEAVES);
			case JUNGLE -> leaves(Blocks.JUNGLE_LEAVES);
		};
	}

	private static Block planks(Land land) {
		return switch (land) {
			case MEADOW -> Blocks.CHERRY_PLANKS;
			case HARVEST -> Blocks.OAK_PLANKS;
			case DESERT -> Blocks.CUT_SANDSTONE;
			case SNOW -> Blocks.SPRUCE_PLANKS;
			case TOWN -> Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE);
			case ASH -> Blocks.NETHER_BRICKS;
			case PALE -> Blocks.PURPUR_BLOCK;
			case JUNGLE -> Blocks.BAMBOO_PLANKS;
		};
	}

	private static BlockState roof(Land land, Direction up) {
		Block stairs = switch (land) {
			case MEADOW -> Blocks.DARK_OAK_STAIRS;
			case HARVEST -> Blocks.SPRUCE_STAIRS;
			case DESERT -> Blocks.RED_SANDSTONE_STAIRS;
			case SNOW -> Blocks.DARK_OAK_STAIRS;
			case TOWN -> Blocks.DEEPSLATE_TILE_STAIRS;
			case ASH -> Blocks.BLACKSTONE_STAIRS;
			case PALE -> Blocks.PURPUR_STAIRS;
			case JUNGLE -> Blocks.MANGROVE_STAIRS;
		};
		return stairs.defaultBlockState().setValue(StairBlock.FACING, up);
	}

	/** @param east whether outwards is east, for anything that has to point somewhere, and the same for south */
	static BlockState at(int what, int u, int up, int v, Land land, int luck, boolean east, boolean south) {
		Direction outU = east ? Direction.EAST : Direction.WEST, outV = south ? Direction.SOUTH : Direction.NORTH;
		double d = Math.hypot(u, v);
		int ax = Math.abs(u), az = Math.abs(v);
		// Whatever it is, it wants somewhere level to be.
		BlockState base = up < 0 && up > -4 && Math.max(ax, az) <= 7 ? up == -1 ? of(land.top) : of(land.under) : null;
		switch (what) {
			case TREES -> {
				for (int i = 0; i < 3; i++) {
					int tx = new int[]{-3, 4, 1}[i], tz = new int[]{3, 1, -5}[i], tall = 6 + (luck >> i * 2) % 5;
					double off = Math.hypot(u - tx, v - tz);
					if (off < 0.5 && up >= 0 && up < tall) {
						return of(log(land));
					}
					double ball = land == Land.SNOW ? off / Math.max(0.8, 3.4 - Math.max(0, up - 2) * 0.42) : Math.hypot(off / 3.6, (up - tall) / 2.5);
					if (land == Land.SNOW ? up > 1 && up < tall + 3 && ball < 1 : ball < 1) {
						return leaf(land);
					}
				}
				return null;
			}
			case POND -> {
				double deep = 5.4 - d + 0.7 * Math.sin(Math.atan2(v, u) * 3 + luck);
				if (up < 0 && deep > 0) {
					return up >= -1 - deep * 0.5 ? of(land == Land.SNOW ? Blocks.ICE : Blocks.WATER) : up >= -4 ? of(Blocks.CLAY) : null;
				}
				if (up < 0 && deep > -2 && up > -5) {
					return of(up == -1 ? land.top : land.under);
				}
				if (up == 0 && deep > 0.6 && Roads.hash(u, v, luck) % 6 == 0 && land != Land.SNOW) {
					return of(Blocks.LILY_PAD);
				}
				if (up >= 0 && up < 2 && deep < 0 && deep > -1.3 && Roads.hash(u, v, 3) % 3 == 0) {
					return of(up == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.AIR);
				}
				return up >= 0 && up < 3 ? of(Blocks.AIR) : null;
			}
			case STALL -> {
				Block cloth = new Block[]{Blocks.WOOL.pick(DyeColor.RED), Blocks.WOOL.pick(DyeColor.ORANGE), Blocks.WOOL.pick(DyeColor.CYAN), Blocks.WOOL.pick(DyeColor.PURPLE), Blocks.WOOL.pick(DyeColor.LIME)}[luck % 5];
				if (ax <= 3 && az <= 2 && up >= 0) {
					if (ax == 3 && az == 2 && up < 3) {
						return of(land.fence);
					}
					if (up == 3 + (v > 0 ? 1 : 0) && (v <= 0 || v > 0)) {
						return of((u & 1) == 0 ? cloth : Blocks.WOOL.pick(DyeColor.WHITE));
					}
					if (v == -2 && ax < 3) {
						return up == 0 ? of(Blocks.BARREL) : up == 1 && ax == 1 ? of(new Block[]{Blocks.POTTED_POPPY, Blocks.CANDLE, Blocks.DECORATED_POT}[luck / 5 % 3]) : up < 3 ? of(Blocks.AIR) : null;
					}
					if (v == 2 && u == 0 && up == 0) {
						return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, outV.getOpposite());
					}
					return up < 3 ? of(Blocks.AIR) : null;
				}
				return up >= 0 && up < 5 && ax <= 5 && az <= 5 ? of(Blocks.AIR) : base;
			}
			case HOUSE -> {
				if (ax <= 5 && az <= 4 && up >= -1) {
					boolean wall = ax == 5 || az == 4, post = ax == 5 && az == 4;
					int ridge = 4 + (4 - az) + 1;
					if (up == -1) {
						return of(log(land) == Blocks.CRIMSON_STEM ? Blocks.CRIMSON_PLANKS : Blocks.SPRUCE_PLANKS);
					}
					if (up < 4) {
						if (post) {
							return of(log(land));
						}
						if (!wall) {
							if (up == 0 && u == 4 && v == 3) {
								return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, outU.getOpposite());
							}
							if (up == 0 && v == 3 && ax < 3) {
								return of(u == 0 ? Blocks.CRAFTING_TABLE : Blocks.BOOKSHELF);
							}
							if (up == 3 && u == 0 && v == 0) {
								return of(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
							}
							return of(Blocks.AIR);
						}
						if (v == -4 && u == 0 && up < 2) {
							return of(Blocks.AIR);
						}
						return (up == 1 || up == 2) && (ax == 3 || ax == 5 && az == 1) ? of(Blocks.GLASS_PANE) : of(planks(land));
					}
					if (up == ridge - 1) {
						return v == 0 ? of(log(land)) : roof(land, v > 0 ? outV.getOpposite() : outV);
					}
					return up < ridge - 1 ? ax == 5 ? of(planks(land)) : of(Blocks.AIR) : null;
				}
				return up >= 0 && up < 6 && ax <= 7 && az <= 7 ? of(Blocks.AIR) : base;
			}
			case CAMP -> {
				if (up == 0 && u == 0 && v == 0) {
					return of(Blocks.CAMPFIRE);
				}
				if (up >= 0 && u >= 2 && u <= 6 && v >= -2 && v <= 4) {
					// A tent, with the front of it open.
					int over = 3 - Math.abs(v - 1);
					if (up == over) {
						return of(luck % 2 == 0 ? Blocks.WOOL.pick(DyeColor.RED) : Blocks.WOOL.pick(DyeColor.BROWN));
					}
					if (up == 0 && u == 5 && v == 1) {
						return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, outU.getOpposite());
					}
					return up < over ? of(u == 6 ? Blocks.WOOL.pick(DyeColor.BROWN) : Blocks.AIR) : null;
				}
				if (up == 0 && (u == -2 && az < 2 || v == -3 && ax < 2)) {
					return of(Blocks.STRIPPED_SPRUCE_LOG);
				}
				return up >= 0 && up < 4 && d < 7 ? of(Blocks.AIR) : base;
			}
			case WELL -> {
				if (ax <= 2 && az <= 2) {
					boolean rim = Math.max(ax, az) == 2;
					if (up < 0) {
						return up < -5 ? null : rim ? of(Blocks.STONE_BRICKS) : up > -4 ? of(Blocks.WATER) : of(Blocks.STONE_BRICKS);
					}
					if (up == 0) {
						return rim ? of(Blocks.MOSSY_STONE_BRICKS) : of(Blocks.AIR);
					}
					if (up < 4) {
						return ax == 2 && az == 2 ? of(land.fence) : up == 2 && u == 0 && v == 0 ? of(Blocks.IRON_CHAIN) : up == 1 && u == 0 && v == 0 ? of(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true) : up == 3 && u == 0 && v == 0 ? of(Blocks.IRON_CHAIN) : of(Blocks.AIR);
					}
					return up == 4 ? of(Blocks.DARK_OAK_SLAB) : up == 5 && Math.max(ax, az) < 2 ? of(Blocks.DARK_OAK_SLAB) : null;
				}
				return base;
			}
			case GRAVES -> {
				if (up >= 0 && ax <= 6 && az <= 6 && Math.floorMod(u, 3) == 0 && Math.floorMod(v, 4) == 0) {
					int sort = Roads.hash(u, v, luck) % 4;
					return up == 0 ? of(sort == 0 ? Blocks.MOSSY_COBBLESTONE_WALL : sort == 1 ? Blocks.STONE_BRICK_WALL : sort == 2 ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_ANDESITE) : up == 1 && sort < 2 ? of(Blocks.STONE_BRICK_WALL) : of(Blocks.AIR);
				}
				if (up == 0 && Math.max(ax, az) == 7) {
					return of(Blocks.IRON_BARS);
				}
				return up >= 0 && up < 3 && Math.max(ax, az) < 8 ? of(up == 0 && Roads.hash(u, v, 31) % 9 == 0 ? Blocks.CANDLE : Blocks.AIR) : Math.max(ax, az) < 8 && up == -1 ? of(Blocks.PODZOL) : base;
			}
			case SHRINE -> {
				// People leave things at crossroads: a coin, a card, a bit of salt.
				if (up >= -1 && d < 5.2) {
					if (up == -1) {
						return of(d < 2 ? MagusBlocks.WAYSTONE : Blocks.POLISHED_DIORITE);
					}
					if (up == 0 && d < 1.6) {
						return of(Blocks.CHISELED_STONE_BRICKS);
					}
					if (up == 1 && u == 0 && v == 0) {
						return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, outV.getOpposite());
					}
					if (up == 1 && d < 1.6) {
						return of(ax + az == 1 ? Blocks.CANDLE : Blocks.AIR);
					}
					if (ax == 3 && az == 3) {
						return up < 4 ? of(Blocks.QUARTZ_PILLAR) : up == 4 ? of(Blocks.LANTERN) : null;
					}
					return up < 5 ? of(Blocks.AIR) : null;
				}
				return base;
			}
			case FIELD -> {
				if (Math.max(ax, az) <= 7) {
					if (up == -1) {
						return ax == 0 ? of(Blocks.WATER) : Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmlandBlock.MOISTURE, 7);
					}
					if (up == 0 && ax != 0 && !(u == 3 && v == 2)) {
						return Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7);
					}
					if (u == 3 && v == 2) {
						// Somebody to keep the birds off.
						return up < 2 ? of(up == 0 ? Blocks.OAK_FENCE : Blocks.HAY_BLOCK) : up == 2 ? of(Blocks.CARVED_PUMPKIN).setValue(net.minecraft.world.level.block.CarvedPumpkinBlock.FACING, outV.getOpposite()) : null;
					}
					if (up == 2 && ax == 4 && az == 4) {
						return Blocks.LIGHT.defaultBlockState(); // or it won't grow
					}
					return up >= 0 && up < 4 ? of(Blocks.AIR) : up < -1 ? base : null;
				}
				return null;
			}
			case TOWER -> {
				int tall = 11 + luck % 5;
				double r = d + 0.3;
				if (r < 4.6 && up >= -1 && up < tall + 2) {
					boolean wall = r > 3.3;
					if (up >= tall) {
						return wall && (up == tall || (u + v & 1) == 0) ? of(Blocks.COBBLED_DEEPSLATE_WALL) : of(Blocks.AIR);
					}
					if (up == tall - 1 || up == -1) {
						return u == -2 && v == 0 && up > 0 ? of(Blocks.AIR) : of(Blocks.SPRUCE_PLANKS);
					}
					if (wall) {
						return v < 0 && u == 0 && up < 2 ? of(Blocks.AIR) : Roads.hash(u, v, up + luck) % 11 == 0 ? of(Blocks.AIR) : of(Roads.hash(u, v, up) % 3 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.COBBLESTONE);
					}
					if (u == -2 && v == 0) {
						return Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, outU);
					}
					return up == 0 && u == 2 && v == 1 ? of(Blocks.BARREL) : of(Blocks.AIR);
				}
				if (r < 4.6 && up == tall + 2 && u == 0 && v == 0) {
					return null;
				}
				return base;
			}
			case STATUE -> {
				if (up >= 0 && Math.max(ax, az) <= 2) {
					if (up == 0) {
						return of(Blocks.POLISHED_ANDESITE);
					}
					if (up == 1 && Math.max(ax, az) < 2) {
						return of(Blocks.CHISELED_STONE_BRICKS);
					}
					// Nobody can say who it is any more. She has a hat on.
					if (u == 0 && v == 0 && up < 6) {
						return of(up < 5 ? Blocks.STONE : Blocks.CHISELED_TUFF);
					}
					if (up == 4 && v == 0 && ax == 1) {
						return of(Blocks.STONE_BRICK_WALL);
					}
					if (up == 6 && ax + az < 2) {
						return of(Blocks.STONE_BRICK_SLAB);
					}
					return null;
				}
				return base;
			}
			case WAGON -> {
				if (up >= 0 && ax <= 3 && az <= 1) {
					if (up == 0) {
						return ax == 2 && az == 1 ? Blocks.SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.Z) : of(Blocks.AIR);
					}
					if (up == 1) {
						return of(Blocks.SPRUCE_PLANKS);
					}
					if (up == 2) {
						return az == 1 || u == 3 ? of(Blocks.SPRUCE_TRAPDOOR) : u == 0 ? Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, outV.getOpposite()) : u == 1 ? of(Blocks.BARREL) : u == 2 ? of(Blocks.HAY_BLOCK) : of(Blocks.AIR);
					}
					return up == 4 ? of(Blocks.WOOL.pick(DyeColor.WHITE)) : up == 3 && ax == 3 && az == 1 ? of(land.fence) : up < 4 ? of(Blocks.AIR) : null;
				}
				return base;
			}
			case GIBBET -> {
				if (up >= 0 && v == 0) {
					if (u == 0 && up < 7) {
						return of(Blocks.STRIPPED_DARK_OAK_LOG);
					}
					if (up == 6 && u <= 0 && u > -4) {
						return Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X);
					}
					if (u == -3 && up < 6 && up > 2) {
						return of(up == 3 ? Blocks.SOUL_LANTERN : Blocks.IRON_CHAIN).trySetValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
					}
				}
				return base;
			}
			case DOOR, GATE -> {
				// A door with nothing behind it. There is plenty on the other side.
				if (up >= -1 && d < 4.6) {
					if (up == -1) {
						return of(d < 3 ? MagusBlocks.WAYSTONE : land.road);
					}
					int wide = what == GATE ? 2 : 1, tall = what == GATE ? 4 : 3;
					if (v == 0 && ax <= wide && up <= tall) {
						if (ax < wide && up < tall) {
							return of(what == GATE ? MagusBlocks.WAY_OUT : MagusBlocks.WAYWARD_DOOR);
						}
						return of(up == tall ? Blocks.CHISELED_STONE_BRICKS : what == GATE ? Blocks.POLISHED_DIORITE : Blocks.STRIPPED_DARK_OAK_LOG);
					}
					if (v == 0 && up == tall + 1 && u == 0) {
						return of(Blocks.LANTERN);
					}
					return up < 6 ? of(Blocks.AIR) : null;
				}
				return base;
			}
			default -> {
				return null;
			}
		}
	}
}
