package flopfleee.projectmagus.crossing;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.level.storage.loot.LootTable;

/** The Crossing: every crossroads that there has ever been, a bit of the country round each, and the roads that join them up. */
public class CrossGenerator extends ChunkGenerator {
	public static final MapCodec<CrossGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, CrossGenerator::new));
	private static final int TOP = 168;
	private final Holder<Biome> biome;
	private final SimplexNoise noise = new SimplexNoise(new LegacyRandomSource(40412));

	/** Where it was, before it was here. */
	public enum Land {
		MEADOW(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.STONE, Blocks.DIRT_PATH, Blocks.OAK_FENCE),
		HARVEST(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.STONE, Blocks.COARSE_DIRT, Blocks.SPRUCE_FENCE),
		DESERT(Blocks.SAND, Blocks.SANDSTONE, Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.ACACIA_FENCE),
		SNOW(Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.STONE, Blocks.GRAVEL, Blocks.SPRUCE_FENCE),
		TOWN(Blocks.COBBLESTONE, Blocks.STONE, Blocks.STONE, Blocks.STONE_BRICKS, Blocks.DARK_OAK_FENCE),
		ASH(Blocks.CRIMSON_NYLIUM, Blocks.NETHERRACK, Blocks.NETHERRACK, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.NETHER_BRICK_FENCE),
		PALE(Blocks.END_STONE, Blocks.END_STONE, Blocks.END_STONE, Blocks.END_STONE_BRICKS, Blocks.BIRCH_FENCE),
		JUNGLE(Blocks.MOSS_BLOCK, Blocks.ROOTED_DIRT, Blocks.STONE, Blocks.MOSSY_COBBLESTONE, Blocks.JUNGLE_FENCE);

		final Block top, under, deep, road, fence;

		Land(Block top, Block under, Block deep, Block road, Block fence) {
			this.top = top;
			this.under = under;
			this.deep = deep;
			this.road = road;
			this.fence = fence;
		}
	}

	private record Ground(int a, int b, int u, int v, Land land, int floor, double edge, double lift, boolean along, boolean across, double deck) {
	}

	public CrossGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, flopfleee.projectmagus.ProjectMagus.id("crossing"), CODEC);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState state, long seed) {
		Roads.settle(seed);
		return super.createState(sets, state, seed);
	}

	public static Land land(int a, int b) {
		return a == 0 && b == 0 ? Land.MEADOW : Roads.market(a, b) || Roads.court(a, b) ? Land.TOWN : Land.values()[Roads.hash(a, b, 5) % Land.values().length];
	}

	/** Which of the things in {@link Roadside} is in one corner of a crossroads. */
	public static int feature(int a, int b, int corner) {
		if (a == 0 && b == 0) {
			return corner == 0 ? Roadside.GATE : corner == 1 ? Roadside.STALL : corner == 2 ? Roadside.TREES : Roadside.POND;
		}
		if (corner == 3) {
			return Roadside.DOOR;
		}
		return Roadside.of(land(a, b), Roads.hash(a * 4 + corner, b, 7));
	}

	private Ground ground(int x, int z) {
		int a = Roads.square(x), b = Roads.square(z), u = x - Roads.middle(a), v = z - Roads.middle(b);
		double wide = Roads.market(a, b) ? Roads.MARKET : Roads.court(a, b) ? Roads.COURT : 31 + 6 * noise.get(x * 0.03, z * 0.03) + 2 * noise.get(x * 0.13, z * 0.13);
		double edge = wide - Math.hypot(u, v);
		int floor = Roads.height(a, b);
		boolean flat = Roads.market(a, b) || Roads.court(a, b);
		// The ground is level by the road, and does what it likes further off.
		double off = Math.min(Math.abs(u), Math.abs(v)), lift = flat ? 0 : Mth.clamp((off - 20) / 10, 0, 1) * 3.2 * (0.6 + noise.get(x * 0.05 + 90, z * 0.05));
		boolean along = Math.abs(v) <= 2, across = Math.abs(u) <= 2;
		double deck = floor;
		if (along != across) {
			int far = along ? u : v;
			int next = along ? Roads.height(a + (u > 0 ? 1 : -1), b) : Roads.height(a, b + (v > 0 ? 1 : -1));
			double k = Mth.clamp((Math.abs(far) - 26) / 22.0, 0, 1) * 0.5;
			double s = k * 2;
			// Half the climb belongs to each end of it.
			deck = Mth.lerp(0.5 * s * s, (double) floor, next);
			deck = Math.round(deck * 2) / 2.0;
		}
		return new Ground(a, b, u, v, land(a, b), floor, edge, Math.max(-1, lift), along, across, deck);
	}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	private BlockState at(int x, int y, int z, Ground g) {
		boolean market = Roads.market(g.a, g.b), court = Roads.court(g.a, g.b);
		if (g.edge > 0 || market || court) {
			BlockState built = market ? Market.at(g.u, y - g.floor, g.v, x, z) : court ? Market.court(g.u, y - g.floor, g.v, x, z) : roadside(x, y, z, g);
			if (built != null) {
				return built;
			}
		}
		boolean road = g.along || g.across;
		if (g.edge > 0 && !(road && g.edge < 3)) {
			int top = road ? g.floor - 1 : g.floor - 1 + (int) Math.round(g.lift);
			int deep = top - y;
			if (deep < 0) {
				return road || deep < -1 ? of(Blocks.AIR) : litter(x, z, g);
			}
			double thick = 3 + Math.sqrt(g.edge) * 4.6 + 3 * noise.get(x * 0.09, z * 0.09);
			if (deep > thick) {
				return of(Blocks.AIR);
			}
			if (road && deep == 0) {
				return paving(x, z, g.land);
			}
			return deep == 0 ? of(g.land.top) : deep < 4 ? of(g.land.under) : Roads.hash(x / 2, z / 2, y / 2) % 9 == 0 ? of(Blocks.TUFF) : of(g.land.deep);
		}
		return bridge(x, y, z, g);
	}

	private static BlockState paving(int x, int z, Land land) {
		int h = Roads.hash(x, z, 21) % 10;
		return h < 2 ? of(MagusBlocks.WAYSTONE) : h < 4 ? of(Blocks.COBBLESTONE) : of(land.road);
	}

	/** Five across, with something to stop anybody going over the side, and an arch to hold it up. */
	private BlockState bridge(int x, int y, int z, Ground g) {
		int side = Math.abs(g.v) <= 3 ? g.v : Math.abs(g.u) <= 3 ? g.u : 99, far = Math.abs(g.v) <= 3 ? Math.abs(g.u) : Math.abs(g.v);
		if (side == 99) {
			return of(Blocks.AIR);
		}
		double deck = g.deck;
		if (Math.abs(side) == 3) {
			// The edges go by the same sums as the middle does.
			Ground middle = Math.abs(g.v) == 3 ? ground(x, z - Integer.signum(g.v)) : ground(x - Integer.signum(g.u), z);
			deck = middle.deck;
		}
		int top = Mth.ceil(deck) - 1;
		boolean half = deck % 1 != 0;
		double under = 1.5 + 9 * Math.pow(Mth.clamp((46 - far) / 24.0, 0, 1), 2.2);
		if (Math.abs(side) == 3) {
			if (y == top || y == top + 1) {
				return of(Blocks.STONE_BRICKS);
			}
			if (y == top + 2) {
				return far % 12 == 0 ? of(Blocks.STONE_BRICK_WALL) : of(Blocks.STONE_BRICK_SLAB);
			}
			if (far % 12 == 0 && y == top + 3) {
				return of(Blocks.STONE_BRICK_WALL);
			}
			if (far % 12 == 0 && y == top + 4) {
				return of(far % 24 == 0 ? Blocks.LANTERN : Blocks.SOUL_LANTERN);
			}
			return y < top && y > top - under ? of(far % 12 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS) : of(Blocks.AIR);
		}
		if (y == top) {
			if (half) {
				return Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
			}
			return Roads.hash(x, z, 22) % 7 == 0 ? of(MagusBlocks.WAYSTONE) : Roads.hash(x, z, 23) % 4 == 0 ? of(Blocks.CRACKED_STONE_BRICKS) : of(Blocks.STONE_BRICKS);
		}
		return y < top && y > top - under ? of(Roads.hash(x, z, y) % 6 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS) : of(Blocks.AIR);
	}

	/** The signpost, the lamps, and whatever is in each corner. */
	private BlockState roadside(int x, int y, int z, Ground g) {
		int up = y - g.floor;
		if (up >= 0 && up < 5 && Math.abs(g.u) == 4 && Math.abs(g.v) == 4) {
			boolean post = g.u == 4 && g.v == 4;
			if (post) {
				return up == 0 ? of(MagusBlocks.SIGNPOST) : up == 1 || up == 2 ? of(Blocks.AIR) : null;
			}
			return up < 3 ? of(g.land.fence) : up == 3 ? of(Blocks.LANTERN) : null;
		}
		int corner = (g.u > 0 ? 1 : 0) + (g.v > 0 ? 2 : 0);
		int cu = Math.abs(g.u) - 14, cv = Math.abs(g.v) - 14;
		if (Math.abs(cu) > 9 || Math.abs(cv) > 9 || up < -5 || up > 24) {
			return null;
		}
		// Everything faces the middle.
		return Roadside.at(feature(g.a, g.b, corner), cu, up, cv, g.land, Roads.hash(g.a * 4 + corner, g.b, 8), g.u > 0, g.v > 0);
	}

	private BlockState litter(int x, int z, Ground g) {
		int h = Roads.hash(x, z, 73) % 100;
		Block what = switch (g.land) {
			case MEADOW -> h < 34 ? Blocks.SHORT_GRASS : h < 37 ? Blocks.CORNFLOWER : h < 40 ? Blocks.OXEYE_DAISY : h < 43 ? Blocks.POPPY : null;
			case HARVEST -> h < 20 ? Blocks.SHORT_GRASS : h < 22 ? Blocks.PUMPKIN : h < 23 ? Blocks.HAY_BLOCK : null;
			case DESERT -> h < 4 ? Blocks.DEAD_BUSH : h == 5 ? Blocks.CACTUS : null;
			case SNOW -> h < 60 ? Blocks.SNOW : null;
			case TOWN -> null;
			case ASH -> h < 16 ? Blocks.CRIMSON_ROOTS : h < 20 ? Blocks.CRIMSON_FUNGUS : h == 22 ? Blocks.MAGMA_BLOCK : null;
			case PALE -> null;
			case JUNGLE -> h < 30 ? Blocks.FERN : h < 36 ? Blocks.MOSS_CARPET : h < 39 ? Blocks.AZALEA : null;
		};
		return what == null ? of(Blocks.AIR) : of(what);
	}

	private static ResourceKey<LootTable> loot(Ground g) {
		return ResourceKey.create(Registries.LOOT_TABLE, flopfleee.projectmagus.ProjectMagus.id("chests/crossing_" + (Roads.market(g.a, g.b) ? "market" : Roads.court(g.a, g.b) ? "court" : g.land == Land.TOWN || g.land == Land.ASH || g.land == Land.PALE ? "far" : "road")));
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState state, StructureManager structures, BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		for (int i = 0; i < 16; i++) {
			for (int k = 0; k < 16; k++) {
				int x = chunk.getPos().getMinBlockX() + i, z = chunk.getPos().getMinBlockZ() + k;
				Ground ground = ground(x, z);
				for (int y = 40; y < TOP; y++) {
					BlockState block = at(x, y, z, ground);
					if (block.isAir()) {
						continue;
					}
					chunk.setBlockState(pos.set(x, y, z), block);
					if (block.getBlock() instanceof CrossCollisionBlock || block.getBlock() instanceof WallBlock || block.getBlock() instanceof net.minecraft.world.level.block.StairBlock) {
						chunk.markPosForPostProcessing(pos);
					}
					floor.update(i, y, k, block);
					surface.update(i, y, k, block);
					if (block.getBlock() instanceof EntityBlock entity) {
						BlockEntity thing = entity.newBlockEntity(pos.immutable(), block);
						if (thing == null) {
							continue;
						}
						if (thing instanceof RandomizableContainerBlockEntity chest && (block.is(Blocks.CHEST) || block.is(Blocks.BARREL))) {
							chest.setLootTable(loot(ground), Roads.hash(x, z, y) * 31L + region.getSeed());
						}
						chunk.setBlockEntity(thing);
					}
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heights, RandomState state) {
		Ground g = ground(x, z);
		return g.edge > 0 ? g.floor + (g.along || g.across ? 0 : (int) Math.round(g.lift)) : Mth.ceil(g.deck);
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heights, RandomState state) {
		Ground ground = ground(x, z);
		BlockState[] column = new BlockState[TOP];
		for (int y = 0; y < TOP; y++) {
			column[y] = y < 40 ? of(Blocks.AIR) : at(x, y, z, ground);
		}
		return new NoiseColumn(0, column);
	}

	@Override
	public void addDebugScreenInfo(List<String> lines, RandomState state, BlockPos feet, SamplerContext sampler) {
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getGenDepth() {
		return 256;
	}

	@Override
	public int getSeaLevel() {
		return -63;
	}
}
