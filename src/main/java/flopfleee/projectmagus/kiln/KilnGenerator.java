package flopfleee.projectmagus.kiln;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/** The Kiln: a crust that has cooled in plates, with what is underneath still showing through the joins. */
public class KilnGenerator extends ChunkGenerator {
	public static final MapCodec<KilnGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, KilnGenerator::new));
	/** Where the fire comes up to. */
	public static final int FIRE = 40;
	private static final int CELL = 30;
	private static final int TOP = 150;
	private final Holder<Biome> biome;
	private final SimplexNoise noise = new SimplexNoise(new LegacyRandomSource(7741));
	private final SimplexNoise veins = new SimplexNoise(new LegacyRandomSource(991));

	public KilnGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, flopfleee.projectmagus.ProjectMagus.id("kiln"), CODEC);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	private static int hash(int x, int z, int salt) {
		int h = x * 374761393 + z * 668265263 + salt * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}

	private static float chance(int x, int z, int salt) {
		return hash(x, z, salt) % 10000 / 10000F;
	}

	/** One column: how high the ground is, how near the edge of its plate, and whether there is any. */
	private record Ground(int height, double edge) {
	}

	private Ground ground(int x, int z) {
		int cx = Math.floorDiv(x, CELL);
		int cz = Math.floorDiv(z, CELL);
		double near = 1e9, next = 1e9;
		int ix = 0, iz = 0, jx = 0, jz = 0;
		for (int a = cx - 1; a <= cx + 1; a++) {
			for (int b = cz - 1; b <= cz + 1; b++) {
				double px = (a + 0.15 + 0.7 * chance(a, b, 1)) * CELL - x;
				double pz = (b + 0.15 + 0.7 * chance(a, b, 2)) * CELL - z;
				double d = Math.sqrt(px * px + pz * pz);
				if (d < near) {
					next = near;
					jx = ix;
					jz = iz;
					near = d;
					ix = a;
					iz = b;
				} else if (d < next) {
					next = d;
					jx = a;
					jz = b;
				}
			}
		}
		double mine = high(ix, iz);
		double theirs = high(jx, jz);
		double edge = next - near + 2.2 * noise.get(x * 0.06, z * 0.06);
		// Some of the joins have healed over, which is how anybody gets about.
		boolean healed = (hash(ix + jx, iz + jz, 5) + hash(ix * jx, iz * jz, 6)) % 5 < 2;
		double height = mine;
		if (healed) {
			height = Mth.lerp(Mth.clamp(0.5 + edge / 14, 0.5, 1), theirs, mine);
			edge = 20;
		} else {
			height -= Math.max(0, 4 - edge) * 0.8;
		}
		height += 2.2 * noise.get(x * 0.035, z * 0.035) + 1.1 * noise.get(x * 0.11, z * 0.11);
		// It settles down round the Forge.
		double far = Math.sqrt(x * (double) x + z * (double) z);
		double calm = Mth.clamp((far - 56) / 26, 0, 1);
		if (calm < 1) {
			height = Mth.lerp(calm, KilnForge.FLOOR - 1, height);
			edge = calm < 0.45 ? 20 : edge;
		}
		return new Ground((int) Math.round(height), edge);
	}

	private static double high(int a, int b) {
		float h = chance(a, b, 3);
		return FIRE + 10 + 34 * h * h + (chance(a, b, 4) > 0.9 ? 22 : 0);
	}

	private BlockState at(int x, int y, int z, Ground ground) {
		BlockState forge = Math.abs(x) < 62 && Math.abs(z) < 62 ? KilnForge.at(x, y, z) : null;
		if (forge != null) {
			return forge;
		}
		boolean open = ground.edge < 3.1;
		if (open) {
			return (y <= 4 ? Blocks.BEDROCK : y <= FIRE ? y == FIRE && ground.edge > 2.2 ? Blocks.MAGMA_BLOCK : Blocks.LAVA : Blocks.AIR).defaultBlockState();
		}
		int deep = ground.height - y;
		if (deep < 0) {
			return feature(x, y, z, -deep);
		}
		if (y <= 4) {
			return Blocks.BEDROCK.defaultBlockState();
		}
		if (deep < 16 && y > FIRE - 4) {
			double vein = veins.get(x * 0.11, y * 0.16, z * 0.11);
			if (vein > 0.83) {
				return MagusBlocks.KILNSTEEL_ORE.defaultBlockState();
			}
		}
		if (deep == 0 && noise.get(x * 0.045 + 90, z * 0.045) > 0.62) {
			return MagusBlocks.SAND_BED.defaultBlockState();
		}
		if (ground.edge < 4.6 && deep < 9 && (hash(x, z, y) & 3) == 0) {
			return Blocks.MAGMA_BLOCK.defaultBlockState();
		}
		if (deep > 3) {
			return (y < FIRE - 8 ? Blocks.BASALT : (y + (int) (3 * noise.get(x * 0.05, z * 0.05))) % 9 < 2 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE).defaultBlockState();
		}
		double skin = noise.get(x * 0.09, z * 0.09);
		return (skin > 0.35 ? Blocks.SMOOTH_BASALT : skin < -0.45 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState();
	}

	/** Whatever is standing on top: chimneys, and castings that she gave up on. */
	private BlockState feature(int x, int y, int z, int up) {
		int a = Math.floorDiv(x, 76);
		int b = Math.floorDiv(z, 76);
		float kind = chance(a, b, 11);
		int px = a * 76 + 18 + hash(a, b, 12) % 40;
		int pz = b * 76 + 18 + hash(a, b, 13) % 40;
		int dx = x - px;
		int dz = z - pz;
		if (Math.abs(dx) > 14 || Math.abs(dz) > 14 || Math.sqrt(px * (double) px + pz * (double) pz) < 92) {
			return Blocks.AIR.defaultBlockState();
		}
		int base = ground(px, pz).height;
		int h = y - base;
		if (kind < 0.55) {
			// A chimney, which somebody must be at the bottom of.
			double tall = 26 + 20 * chance(a, b, 14);
			double r = Math.sqrt(dx * dx + dz * dz);
			double wall = 5.4 - 2.6 * h / tall;
			if (h <= tall && r <= wall) {
				if (r < wall - 1.6) {
					return (h > tall - 3 ? Blocks.AIR : h > tall - 5 ? Blocks.LAVA : Blocks.MAGMA_BLOCK).defaultBlockState();
				}
				return (h % 9 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : (hash(x, z, y) & 7) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
			}
		} else if (kind < 0.85) {
			// A hand, coming up out of the ground, with most of its fingers.
			boolean palm = h <= 9 && Math.abs(dx) <= 4 && Math.abs(dz) <= 2;
			boolean finger = false;
			for (int i = 0; i < 4; i++) {
				int fx = -4 + i * 3 - (i > 2 ? 1 : 0);
				int long_ = new int[]{15, 18, 17, 13}[i] - (chance(a + i, b, 15) < 0.3 ? 5 : 0);
				finger |= h > 9 && h <= long_ && dx >= fx && dx <= fx + 1 && dz >= -1 - (h - 9) / 4 && dz <= 1 - (h - 9) / 4;
			}
			boolean thumb = h > 2 && h < 12 && dx >= 4 + (h - 2) / 3 && dx <= 6 + (h - 2) / 3 && Math.abs(dz) <= 1;
			if (palm || finger || thumb) {
				return (h % 6 == 5 ? Blocks.CHISELED_DEEPSLATE : (hash(x, z, y) & 15) == 0 ? Blocks.MAGMA_BLOCK : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
			}
		} else {
			// An ingot the size of a house, dropped on its corner.
			double u = dx * 0.8 + h * 0.6;
			double v = -dx * 0.6 + h * 0.8;
			if (Math.abs(u - 2) < 9 && Math.abs(v - 3) < 4 && Math.abs(dz) < 5 - Math.max(0, v - 3) * 0.3) {
				return (Math.abs(Math.abs(u - 2) - 4) < 0.6 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
			}
		}
		return Blocks.AIR.defaultBlockState();
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState state, StructureManager structures, BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
		Heightmap surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
		for (int i = 0; i < 16; i++) {
			for (int k = 0; k < 16; k++) {
				int x = chunk.getPos().getMinBlockX() + i;
				int z = chunk.getPos().getMinBlockZ() + k;
				Ground ground = ground(x, z);
				for (int y = 0; y < TOP; y++) {
					BlockState block = at(x, y, z, ground);
					if (block.isAir()) {
						continue;
					}
					chunk.setBlockState(pos.set(x, y, z), block);
					floor.update(i, y, k, block);
					surface.update(i, y, k, block);
					if (block.getBlock() instanceof EntityBlock entity) {
						chunk.setBlockEntity(entity.newBlockEntity(pos.immutable(), block));
					}
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor heights, RandomState state) {
		return ground(x, z).height + 1;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor heights, RandomState state) {
		Ground ground = ground(x, z);
		BlockState[] column = new BlockState[TOP];
		for (int y = 0; y < TOP; y++) {
			column[y] = at(x, y, z, ground);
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
