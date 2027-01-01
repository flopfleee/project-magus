package flopfleee.projectmagus.gloam;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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

/** The Gloaming: a forest, for as far as anybody has ever gone, where it is always the last minute of the evening. */
public class GloamGenerator extends ChunkGenerator {
	public static final MapCodec<GloamGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Biome.CODEC.fieldOf("biome").forGetter(g -> g.biome)).apply(i, GloamGenerator::new));
	private static final int TOP = 168;
	private final Holder<Biome> biome;
	private final SimplexNoise noise = new SimplexNoise(new LegacyRandomSource(60613));

	public enum Land {
		/** Trees that take ten people to get round. */
		DEEPWOOD,
		/** Open ground, and more flowers than anybody planted. */
		MEADOW,
		/** Black water, and things hanging over it. */
		MERE,
		/** What happens to a forest that has been frightened. */
		THORNS,
		/** White trees, and not much under them. */
		SILVERWOOD
	}

	private record Tree(int x, int z, int base, int sort, float more, double wide, int tall) {
	}

	private record Ground(int height, Land land, GloamPlace place, List<Tree> trees, boolean path, boolean wet) {
	}

	private final Map<Long, Optional<GloamPlace>> places = new ConcurrentHashMap<>();
	private final Map<Long, Optional<GloamPlace>> villages = new ConcurrentHashMap<>();
	private final Map<Long, Optional<Tree>> trees = new ConcurrentHashMap<>();
	private static final int PLACES = 96, VILLAGES = 330;
	private static final int[] GRID = {24, 11};

	public GloamGenerator(Holder<Biome> biome) {
		super(new FixedBiomeSource(biome));
		this.biome = biome;
	}

	static void init() {
		Registry.register(BuiltInRegistries.CHUNK_GENERATOR, flopfleee.projectmagus.ProjectMagus.id("gloaming"), CODEC);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState state, long seed) {
		GloamLand.settle(seed);
		places.clear();
		villages.clear();
		trees.clear();
		return super.createState(sets, state, seed);
	}

	private static int hash(int x, int z, int salt) {
		int h = x * 374761393 + z * 668265263 + salt * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}

	private static float chance(int x, int z, int salt) {
		return hash(x, z, salt) % 10000 / 10000F;
	}

	private static long cell(int a, int b) {
		return (long) a << 32 | b & 0xFFFFFFFFL;
	}

	private double wide(int x, int z, int salt) {
		return noise.get(x * 0.0038 + salt, z * 0.0038 - salt) * 0.8 + 0.2 * noise.get(x * 0.016 - salt, z * 0.016);
	}

	public Land land(int x, int z) {
		double a = wide(x, z, 70), b = wide(x, z, 700);
		return a > 0.33 ? Land.MEADOW : a < -0.36 ? Land.MERE : b > 0.34 ? Land.THORNS : b < -0.26 ? Land.SILVERWOOD : Land.DEEPWOOD;
	}

	private static double fromLodge(double x, double z) {
		return Math.hypot(x - GloamLand.lodge().getX(), z - GloamLand.lodge().getZ());
	}

	private static double fromGlade(double x, double z) {
		return Math.hypot(x - GloamLand.glade().getX(), z - GloamLand.glade().getZ());
	}

	/** How near somewhere is to the middle of a river, from 0 at the edge of one to 1. */
	private double river(int x, int z) {
		double n = Math.abs(noise.get(x * 0.0029 + 900, z * 0.0029) + 0.12 * noise.get(x * 0.02, z * 0.02 + 90));
		return Mth.clamp(1 - n / 0.05, 0, 1);
	}

	/** The lie of the land before anything was put on it. */
	private double raw(int x, int z) {
		double height = 68 + 9 * noise.get(x * 0.0065, z * 0.0065) + 4 * noise.get(x * 0.019 + 40, z * 0.019) + 1.1 * noise.get(x * 0.07, z * 0.07);
		double mere = Mth.clamp((-0.24 - wide(x, z, 70)) / 0.16, 0, 1);
		if (mere > 0) {
			height = Mth.lerp(mere, height, GloamLand.WATER - 0.4 + 2.2 * noise.get(x * 0.045, z * 0.045));
		}
		double river = river(x, z);
		if (river > 0) {
			double k = river * river * (3 - 2 * river);
			height = Mth.lerp(Math.min(1, k * 1.5), height, GloamLand.WATER - 3);
		}
		return height;
	}

	// ------------------------------------------------------------------ places

	/** The hollow tree that is always there, a little to one side of the way to the Lodge. */
	public static BlockPos first() {
		BlockPos lodge = GloamLand.lodge();
		double a = Math.atan2(lodge.getZ(), lodge.getX()) + 0.4;
		int x = (int) Math.round(Math.cos(a) * 100), z = (int) Math.round(Math.sin(a) * 100);
		int ca = Math.floorDiv(x, PLACES), cb = Math.floorDiv(z, PLACES);
		return new BlockPos(ca * PLACES + Mth.clamp(x - ca * PLACES, 17, PLACES - 17), 0, cb * PLACES + Mth.clamp(z - cb * PLACES, 17, PLACES - 17));
	}

	private GloamPlace village(int a, int b) {
		return villages.computeIfAbsent(cell(a, b), key -> {
			int x = a * VILLAGES + 40 + hash(a, b, 41) % (VILLAGES - 80), z = b * VILLAGES + 40 + hash(a, b, 42) % (VILLAGES - 80);
			BlockPos first = first();
			if (fromLodge(x, z) < GloamLand.LODGE + 50 || fromGlade(x, z) < GloamLand.GLADE + 50 || Math.hypot(x, z) < 60 || Math.hypot(x - first.getX(), z - first.getZ()) < 60) {
				return Optional.empty();
			}
			return Optional.of(new GloamPlace(GloamPlace.Kind.VILLAGE, x, z, Math.max(GloamLand.WATER + 2, (int) Math.round(raw(x, z)) + 1), hash(a, b, 43) % 4));
		}).orElse(null);
	}

	private GloamPlace place(int a, int b) {
		return places.computeIfAbsent(cell(a, b), key -> {
			BlockPos first = first();
			boolean sure = Math.floorDiv(first.getX(), PLACES) == a && Math.floorDiv(first.getZ(), PLACES) == b;
			int x = sure ? first.getX() : a * PLACES + 17 + hash(a, b, 32) % (PLACES - 34);
			int z = sure ? first.getZ() : b * PLACES + 17 + hash(a, b, 33) % (PLACES - 34);
			float kind = chance(a, b, 31);
			if (!sure && (kind > 0.94 || Math.hypot(x, z) < 42) || fromLodge(x, z) < GloamLand.LODGE + 26 || fromGlade(x, z) < GloamLand.GLADE + 26) {
				return Optional.empty();
			}
			for (GloamPlace village : villagesNear(x, z, 60)) {
				if (Math.hypot(x - village.x(), z - village.z()) < 56) {
					return Optional.empty();
				}
			}
			if (!sure && river(x, z) > 0) {
				return Optional.empty();
			}
			GloamPlace.Kind[] all = {GloamPlace.Kind.CAMP, GloamPlace.Kind.HOLLOW, GloamPlace.Kind.STONES, GloamPlace.Kind.SHRINE, GloamPlace.Kind.RUIN, GloamPlace.Kind.CAMP, GloamPlace.Kind.NEST, GloamPlace.Kind.STONES, GloamPlace.Kind.RUIN};
			GloamPlace.Kind which = sure ? GloamPlace.Kind.HOLLOW : all[(int) (kind / 0.941F * all.length)];
			return Optional.of(new GloamPlace(which, x, z, Math.max(GloamLand.WATER + 2, (int) Math.round(raw(x, z)) + 1), hash(a, b, 34) % 4));
		}).orElse(null);
	}

	private List<GloamPlace> villagesNear(int x, int z, int far) {
		List<GloamPlace> all = new ArrayList<>();
		for (int a = Math.floorDiv(x - far, VILLAGES); a <= Math.floorDiv(x + far, VILLAGES); a++) {
			for (int b = Math.floorDiv(z - far, VILLAGES); b <= Math.floorDiv(z + far, VILLAGES); b++) {
				GloamPlace village = village(a, b);
				if (village != null && Math.hypot(village.x() - x, village.z() - z) <= far) {
					all.add(village);
				}
			}
		}
		return all;
	}

	/** Every one of them within so many blocks. */
	public List<GloamPlace> around(int x, int z, int far) {
		List<GloamPlace> all = villagesNear(x, z, far);
		for (int a = Math.floorDiv(x - far, PLACES); a <= Math.floorDiv(x + far, PLACES); a++) {
			for (int b = Math.floorDiv(z - far, PLACES); b <= Math.floorDiv(z + far, PLACES); b++) {
				GloamPlace place = place(a, b);
				if (place != null && Math.hypot(place.x() - x, place.z() - z) <= far) {
					all.add(place);
				}
			}
		}
		return all;
	}

	/** Whatever it is that is here, or close enough to it that the ground has been flattened. */
	private GloamPlace near(int x, int z) {
		GloamPlace village = village(Math.floorDiv(x, VILLAGES), Math.floorDiv(z, VILLAGES));
		if (village != null && Math.max(Math.abs(x - village.x()), Math.abs(z - village.z())) < village.kind().wide + 10) {
			return village;
		}
		return place(Math.floorDiv(x, PLACES), Math.floorDiv(z, PLACES));
	}

	// ------------------------------------------------------------------ paths

	/** Five of them, and all of them go to the Lodge. How far off the middle of one somewhere is. */
	private double path(int x, int z) {
		double far = fromLodge(x, z);
		if (far < GloamLand.LODGE - 6 || far > 390) {
			return 99;
		}
		BlockPos lodge = GloamLand.lodge();
		double a = Math.atan2(z - lodge.getZ(), x - lodge.getX());
		double first = Math.atan2(-lodge.getZ(), -lodge.getX()) + 0.1;
		double turn = (a - first + 0.14 * Math.sin(far * 0.021) + 0.05 * Math.sin(far * 0.06)) / (Math.PI * 2) * 5;
		return Math.abs(turn - Math.round(turn)) * Math.PI * 2 / 5 * far;
	}

	// ------------------------------------------------------------------ trees

	private Tree tree(int a, int b, int grid) {
		return trees.computeIfAbsent(cell(a, b) * 2 + grid, key -> {
			int size = GRID[grid];
			int x = a * size + 2 + hash(a, b, 11 + grid) % (size - 4), z = b * size + 2 + hash(a, b, 13 + grid) % (size - 4);
			Land land = land(x, z);
			float luck = chance(a, b, 15 + grid), more = chance(a, b, 17 + grid);
			double ground = raw(x, z);
			if (ground < GloamLand.WATER - (land == Land.MERE ? 1.6 : 0) || path(x, z) < (grid == 0 ? 5.5 : 3.5) || fromLodge(x, z) < GloamLand.LODGE + 4 || fromGlade(x, z) < GloamLand.GLADE + 4 || Math.hypot(x, z) < GloamLand.DOOR + (grid == 0 ? 8 : 3)) {
				return Optional.empty();
			}
			GloamPlace place = near(x, z);
			if (place != null && Math.max(Math.abs(x - place.x()), Math.abs(z - place.z())) < place.kind().wide + (grid == 0 ? 5 : 2)) {
				return Optional.empty();
			}
			boolean grows = switch (land) {
				case DEEPWOOD -> grid == 0 ? luck < 0.9 : luck < 0.3;
				case MEADOW -> grid == 1 && luck < 0.05;
				case MERE -> grid == 0 ? luck < 0.62 : luck < 0.14;
				case THORNS -> grid == 0 ? luck < 0.8 : luck < 0.4;
				case SILVERWOOD -> grid == 1 && luck < 0.62;
			};
			if (!grows) {
				return Optional.empty();
			}
			// 0 is one of the great ones, 1 is a small one, 2 is a willow, 3 is a briar, 4 is dead and 5 is silver.
			int sort = switch (land) {
				case DEEPWOOD -> grid == 0 ? 0 : 1;
				case MEADOW -> 1;
				case MERE -> grid == 0 ? 2 : 4;
				case THORNS -> grid == 0 ? 3 : 4;
				case SILVERWOOD -> 5;
			};
			double reach = new double[]{13, 4.5, 8.5, 10, 4, 4.5}[sort];
			int tall = switch (sort) {
				case 0 -> 27 + (int) (19 * more);
				case 1 -> 6 + (int) (5 * more);
				case 2 -> 11 + (int) (6 * more);
				case 3 -> 9 + (int) (6 * more);
				case 4 -> 6 + (int) (7 * more);
				default -> 13 + (int) (11 * more);
			};
			return Optional.of(new Tree(x, z, (int) Math.round(ground), sort, more, reach, tall));
		}).orElse(null);
	}

	private List<Tree> trees(int x, int z) {
		List<Tree> all = new ArrayList<>(4);
		for (int grid = 0; grid < 2; grid++) {
			int a = Math.floorDiv(x, GRID[grid]), b = Math.floorDiv(z, GRID[grid]);
			for (int i = -1; i <= 1; i++) {
				for (int j = -1; j <= 1; j++) {
					Tree tree = tree(a + i, b + j, grid);
					if (tree != null && Math.hypot(tree.x - x, tree.z - z) < tree.wide) {
						all.add(tree);
					}
				}
			}
		}
		return all;
	}

	private static BlockState leaf(Block block) {
		return GloamSteads.leaves(block);
	}

	private static BlockState vine(double dx, double dz) {
		Direction way = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? Direction.WEST : Direction.EAST : dz > 0 ? Direction.NORTH : Direction.SOUTH;
		return Blocks.VINE.defaultBlockState().setValue(VineBlock.PROPERTY_BY_DIRECTION.get(way), true);
	}

	/** Whatever part of a tree is somewhere, or null. */
	private static BlockState part(Tree t, int x, int y, int z) {
		int h = y - t.base;
		if (h < 0 || h > t.tall + 7) {
			return null;
		}
		double dx = x - t.x, dz = z - t.z, d = Math.sqrt(dx * dx + dz * dz);
		double way = t.more * 40;
		int g = GloamLand.grain(x, y, z);
		switch (t.sort) {
			case 0 -> {
				double around = Math.atan2(dz, dx);
				double thick = 1.7 + 1.5 * t.more - h * 0.022;
				double root = h < 7 ? (7 - h) * 0.62 * Math.max(0, Math.sin(around * 5 + way)) : 0;
				if (h < t.tall && d < thick + root) {
					return Blocks.DARK_OAK_WOOD.defaultBlockState();
				}
				for (int i = 0; i < 6; i++) {
					double a = way + i * 1.18, out = i == 0 ? 0 : 6.2, cy = t.tall + (i == 0 ? 2 : -2.5 - i * 1.3);
					double cx = Math.cos(a) * out, cz = Math.sin(a) * out;
					if (i > 0) {
						// The branch that it is on the end of.
						double k = (h - (cy - 5)) / 5;
						if (k >= 0 && k < 1 && Math.hypot(dx - cx * k, dz - cz * k) < 0.95) {
							return Blocks.DARK_OAK_WOOD.defaultBlockState();
						}
					}
					double size = i == 0 ? 6.2 : 5.4;
					double off = Math.hypot(Math.hypot(dx - cx, dz - cz) / size, (h - cy) / 3.1);
					if (off < 1 && off > 0.42 && (off < 0.84 || g % 4 > 0)) {
						return leaf(Blocks.DARK_OAK_LEAVES);
					}
					// Things hanging down, and some of them lit.
					if (i > 0 && h < cy - 1.5 && h > cy - 9 && GloamLand.grain(x, 3, z) % 37 == 0 && Math.hypot(dx - cx, dz - cz) < size * 0.7) {
						int low = (int) (cy - 4 - GloamLand.grain(x, 5, z) % 5);
						return h < low ? null : h == low && GloamLand.grain(x, 6, z) % 4 == 0 ? Blocks.SHROOMLIGHT.defaultBlockState() : Blocks.PALE_HANGING_MOSS.defaultBlockState();
					}
				}
			}
			case 1 -> {
				if (h < t.tall && d < 0.8) {
					return Blocks.DARK_OAK_LOG.defaultBlockState();
				}
				double off = Math.hypot(d / 3.4, (h - t.tall + 0.5) / 2.6);
				if (off < 1 && (off < 0.75 || g % 3 > 0)) {
					return leaf(Blocks.DARK_OAK_LEAVES);
				}
			}
			case 2 -> {
				double lean = h * 0.16, cx = Math.cos(way) * lean, cz = Math.sin(way) * lean;
				double root = h < 4 ? (4 - h) * 0.7 * Math.max(0, Math.sin(Math.atan2(dz, dx) * 4 + way)) : 0;
				if (h < t.tall && Math.hypot(dx - cx, dz - cz) < 1.5 - h * 0.03 + root) {
					return Blocks.MANGROVE_WOOD.defaultBlockState();
				}
				double top = Math.cos(way) * t.tall * 0.16, side = Math.sin(way) * t.tall * 0.16;
				double out = Math.hypot(dx - top, dz - side);
				double off = Math.hypot(out / 6.6, (h - t.tall) / 3.0);
				if (off < 1 && off > 0.45) {
					return leaf(Blocks.MANGROVE_LEAVES);
				}
				if (out < 6.6 && out > 4 && h < t.tall && h > t.tall - 4 - GloamLand.grain(x, 2, z) % 8 && GloamLand.grain(x, 7, z) % 3 > 0) {
					return leaf(Blocks.MANGROVE_LEAVES);
				}
			}
			case 3 -> {
				// Up, over and back down again, three times, and all of it sharp.
				for (int i = 0; i < 3; i++) {
					double a = way + i * 2.2, along = dx * Math.cos(a) + dz * Math.sin(a), across = Math.abs(-dx * Math.sin(a) + dz * Math.cos(a));
					double span = 8.5 - i * 1.4, peak = t.tall - i * 2;
					double over = peak * (1 - along * along / (span * span));
					double steep = 1 + 2 * peak * Math.abs(along) / (span * span);
					if (Math.abs(along) < span && across < 1.1 && Math.abs(h - over) < 0.9 * steep) {
						return Blocks.DARK_OAK_WOOD.defaultBlockState();
					}
					if (Math.abs(along) < span && across < 2.1 && Math.abs(h - over) < 1.2 && GloamLand.grain(x, y, z) % 5 == 0) {
						return Blocks.POINTED_DRIPSTONE.defaultBlockState();
					}
				}
			}
			case 4 -> {
				if (h < t.tall && d < 0.8) {
					return Blocks.DARK_OAK_WOOD.defaultBlockState();
				}
				for (int i = 0; i < 3; i++) {
					double a = way + i * 2.1, k = h - t.tall + 4 + i;
					if (k >= 0 && k < 3.5 && Math.hypot(dx - Math.cos(a) * (k + 0.6), dz - Math.sin(a) * (k + 0.6)) < 0.72) {
						return Blocks.DARK_OAK_WOOD.defaultBlockState();
					}
				}
			}
			default -> {
				if (h < t.tall && d < 0.8) {
					return Blocks.PALE_OAK_LOG.defaultBlockState();
				}
				double off = Math.hypot(d / (2.1 + 1.6 * Mth.clamp((t.tall + 1 - h) / 6.0, 0, 1)), (h - t.tall + 3.5) / 5.0);
				if (off < 1 && (off < 0.7 || g % 3 > 0)) {
					return leaf(Blocks.PALE_OAK_LEAVES);
				}
				if (h < t.tall - 7 && h > t.tall - 12 && d > 1 && d < 3.2 && GloamLand.grain(x, 3, z) % 11 == 0) {
					return h > t.tall - 8 - GloamLand.grain(x, 4, z) % 4 ? Blocks.PALE_HANGING_MOSS.defaultBlockState() : null;
				}
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ putting it together

	private Ground ground(int x, int z) {
		double height = raw(x, z);
		GloamPlace place = near(x, z);
		if (place != null) {
			double off = Math.max(Math.abs(x - place.x()), Math.abs(z - place.z())), flat = Mth.clamp((off - place.kind().wide) / 9.0, 0, 1);
			height = Mth.lerp(flat * flat * (3 - 2 * flat), place.floor() - 1, height);
			if (off > place.kind().wide) {
				place = null;
			}
		}
		double path = path(x, z);
		double[] calm = {(fromLodge(x, z) - GloamLand.LODGE) / 30, (fromGlade(x, z) - GloamLand.GLADE) / 26, (Math.hypot(x, z) - GloamLand.DOOR) / 16};
		for (double c : calm) {
			if (c < 1) {
				double k = Math.max(0, c);
				height = Mth.lerp(k * k * (3 - 2 * k), GloamLand.FLOOR - 1, height);
			}
		}
		int h = (int) Math.round(height);
		boolean on = path < 2.2 && place == null;
		return new Ground(h, land(x, z), place, trees(x, z), on, h < GloamLand.WATER);
	}

	private BlockState at(int x, int y, int z, Ground ground) {
		BlockState built = GloamSteads.lodge(x, y, z);
		if (built == null && fromGlade(x, z) < GloamLand.GLADE + 1) {
			built = GloamSteads.glade(x, y, z);
		}
		if (built == null && Math.abs(x) < 12 && Math.abs(z) < 12) {
			built = GloamSteads.door(x, y, z);
		}
		if (built == null && ground.place != null) {
			built = ground.place.at(x, y, z);
		}
		if (built != null) {
			return built;
		}
		int deep = ground.height - y;
		if (deep < 0) {
			for (Tree tree : ground.trees) {
				BlockState part = part(tree, x, y, z);
				if (part != null) {
					return part;
				}
			}
			if (ground.path && ground.wet && y == GloamLand.WATER + 1) {
				return Blocks.PALE_OAK_PLANKS.defaultBlockState();
			}
			if (y <= GloamLand.WATER) {
				return Blocks.WATER.defaultBlockState();
			}
			if (ground.wet && y == GloamLand.WATER + 1 && !ground.path && ground.land == Land.MERE && hash(x, z, 81) % 14 == 0) {
				return Blocks.LILY_PAD.defaultBlockState();
			}
			return deep == -1 && !ground.wet ? litter(x, z, ground) : Blocks.AIR.defaultBlockState();
		}
		if (y <= 4) {
			return Blocks.BEDROCK.defaultBlockState();
		}
		if (deep > 4) {
			return (y < 30 ? Blocks.DEEPSLATE : (hash(x / 3, z / 3, y / 2) & 7) == 0 ? Blocks.TUFF : Blocks.STONE).defaultBlockState();
		}
		if (deep > 0) {
			return Blocks.DIRT.defaultBlockState();
		}
		if (ground.wet) {
			return (ground.land == Land.MERE ? Blocks.MUD : hash(x, z, 82) % 3 == 0 ? Blocks.GRAVEL : Blocks.CLAY).defaultBlockState();
		}
		if (ground.path) {
			return (hash(x, z, 83) % 5 < 2 ? Blocks.CALCITE : hash(x, z, 84) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.PALE_MOSS_BLOCK).defaultBlockState();
		}
		double patch = noise.get(x * 0.06 + 20, z * 0.06);
		return (switch (ground.land) {
			case DEEPWOOD -> patch > 0.55 ? Blocks.PODZOL : patch < -0.55 ? Blocks.PALE_MOSS_BLOCK : Blocks.GRASS_BLOCK;
			case MEADOW -> Blocks.GRASS_BLOCK;
			case MERE -> patch > 0.25 ? Blocks.MUD : Blocks.GRASS_BLOCK;
			case THORNS -> patch > 0.1 ? Blocks.COARSE_DIRT : patch < -0.4 ? Blocks.ROOTED_DIRT : Blocks.PODZOL;
			case SILVERWOOD -> patch > 0.2 ? Blocks.PALE_MOSS_BLOCK : Blocks.GRASS_BLOCK;
		}).defaultBlockState();
	}

	/** What is growing there. */
	private BlockState litter(int x, int z, Ground ground) {
		BlockState none = Blocks.AIR.defaultBlockState();
		if (ground.path) {
			return none;
		}
		if (path(x, z) < 3.6 && hash(x, z, 72) % 7 == 0) {
			return MagusBlocks.MOONPETAL.defaultBlockState();
		}
		int g = hash(x, z, 73) % 1000;
		double patch = noise.get(x * 0.045 - 60, z * 0.045 + 11), other = noise.get(x * 0.03 + 200, z * 0.03);
		Block fern = MagusBlocks.HUSHFERN, petal = MagusBlocks.MOONPETAL, flax = MagusBlocks.MOONFLAX, cap = MagusBlocks.DUSKCAP;
		Block what = switch (ground.land) {
			case DEEPWOOD -> patch > 0.15 && g < 520 ? fern : g < 60 ? Blocks.FERN : g < 210 ? Blocks.SHORT_GRASS : g < 222 ? cap : g > 995 ? flax : null;
			case MEADOW -> other > 0.25 && g < 260 ? flax : patch > 0.3 && g < 170 ? petal : g < 640 ? Blocks.SHORT_GRASS : g < 650 ? fern : null;
			case MERE -> g < 90 ? fern : g < 150 ? Blocks.FERN : g < 175 ? cap : null;
			case THORNS -> g < 45 ? Blocks.DEAD_BUSH : g < 70 ? cap : g < 90 ? fern : null;
			case SILVERWOOD -> patch > 0.25 && g < 200 ? petal : g < 90 ? Blocks.SHORT_GRASS : g < 125 ? fern : g > 985 ? flax : null;
		};
		return what == null ? none : what.defaultBlockState();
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
					if (block.getBlock() instanceof CrossCollisionBlock || block.getBlock() instanceof WallBlock || block.is(Blocks.PALE_HANGING_MOSS)) {
						chunk.markPosForPostProcessing(pos);
					}
					floor.update(i, y, k, block);
					surface.update(i, y, k, block);
					if (block.getBlock() instanceof EntityBlock entity) {
						BlockEntity thing = entity.newBlockEntity(pos.immutable(), block);
						if (thing == null) {
							continue;
						}
						if (thing instanceof RandomizableContainerBlockEntity chest && ground.place != null && block.is(Blocks.CHEST)) {
							chest.setLootTable(ground.place.kind().loot, hash(x, z, y) * 31L + region.getSeed());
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
		return Math.max(GloamLand.WATER, ground(x, z).height) + 1;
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
