package flopfleee.projectmagus.hour;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/** Puts {@link Palace} down, a chunk at a time. */
public class HourGenerator extends ChunkGenerator {
	public static final MapCodec<HourGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, HourGenerator::new));
	private static final int LOW = Palace.FLOOR - 24, TOP = Palace.FLOOR + 34;
	private final Holder<Biome> biome;

	public HourGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, flopfleee.projectmagus.ProjectMagus.id("long_hour"), CODEC);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState state, long seed) {
		Palace.settle(seed);
		return super.createState(sets, state, seed);
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState state, StructureManager structures, BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		for (int i = 0; i < 16; i++) {
			for (int k = 0; k < 16; k++) {
				int x = chunk.getPos().getMinBlockX() + i, z = chunk.getPos().getMinBlockZ() + k;
				for (int y = LOW; y < TOP; y++) {
					BlockState block = Palace.at(x, y, z);
					if (block.isAir()) {
						continue;
					}
					chunk.setBlockState(pos.set(x, y, z), block);
					if (block.getBlock() instanceof CrossCollisionBlock || block.getBlock() instanceof WallBlock || block.getBlock() instanceof StairBlock) {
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
							Palace.Room sort = Palace.sort(Palace.room(x), Palace.room(z));
							String table = switch (sort) {
								case BATTLE, BARRACKS -> "battle";
								case RIFT, VAULT, CLOCKWORKS -> "vault";
								default -> "hall";
							};
							chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, flopfleee.projectmagus.ProjectMagus.id("chests/hour_" + table.toLowerCase(Locale.ROOT))), Palace.hash(x, z, y) * 31L + region.getSeed());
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
		return Palace.FLOOR;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heights, RandomState state) {
		BlockState[] column = new BlockState[TOP];
		for (int y = 0; y < TOP; y++) {
			column[y] = y < LOW ? Blocks.AIR.defaultBlockState() : Palace.at(x, y, z);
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
