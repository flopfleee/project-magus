package flopfleee.projectmagus.kiln;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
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
	private static final int TOP = 172;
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

	/** Different parts of it went cold in different ways. */
	public enum Land {
		/** Slabs of crust, with the fire in between. */
		PLATES,
		/** Casting sand, as far as anybody can see. */
		DUNES,
		/** Basalt that cooled slowly, and split into columns. */
		SPIRES,
		/** Where she threw things. */
		SCRAP,
		/** A forest, made by somebody who had been told that she couldn't make one. */
		GLASS
	}

	/** One column: how high the ground is, how near the edge of its plate, what sort of place it is, and anything that is standing there. */
	private record Ground(int height, double edge, Land land, KilnPlace place, Feature feature, Volcano volcano, double out, boolean hollow, Span span) {
	}

	/** Something big standing by itself. */
	private record Feature(float kind, int x, int z, int base, float more) {
	}

	private static final int PLACES = 92, FEATURES = 58, SCRAPS = 26, TREES = 19;
	private final Map<Long, Optional<KilnPlace>> places = new ConcurrentHashMap<>();
	private final Map<Long, Optional<Feature>> features = new ConcurrentHashMap<>();

	private static long cell(int a, int b) {
		return (long) a << 32 | b & 0xFFFFFFFFL;
	}

	@Override
	public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState state, long seed) {
		KilnForge.settle(seed);
		places.clear();
		features.clear();
		volcanoes.clear();
		mould = null;
		return super.createState(sets, state, seed);
	}

	private double wide(int x, int z, int salt) {
		return noise.get(x * 0.0042 + salt, z * 0.0042 - salt) * 0.8 + 0.2 * noise.get(x * 0.017 - salt, z * 0.017);
	}

	public Land land(int x, int z) {
		double a = wide(x, z, 50), b = wide(x, z, 900);
		return a > 0.3 ? Land.DUNES : a < -0.34 ? Land.SPIRES : b > 0.3 ? Land.SCRAP : b < -0.24 ? Land.GLASS : Land.PLATES;
	}

	/** The lie of the land, before anybody built anything on it. First how high it is, then how near it is to an edge. */
	private double[] raw(int x, int z) {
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

		double a = wide(x, z, 50);
		double dunes = Mth.clamp((a - 0.22) / 0.16, 0, 1);
		if (dunes > 0) {
			double ridge = 1 - Math.abs(noise.get(x * 0.016 + z * 0.006, z * 0.021));
			double sea = FIRE + 9 + 15 * ridge * ridge + 1.4 * noise.get(x * 0.07, z * 0.07);
			height = Mth.lerp(dunes, height, sea);
			edge = Math.max(edge, dunes * 22);
		}
		double spires = Mth.clamp((-0.26 - a) / 0.16, 0, 1);
		if (spires > 0) {
			// Each column is one height all the way across.
			int px = Math.floorDiv(x, 4), pz = Math.floorDiv(z + (px & 1) * 2, 4);
			double swell = 0.5 + 0.5 * noise.get(px * 0.12, pz * 0.12);
			double column = FIRE + 7 + 40 * swell * swell * swell + 9 * chance(px, pz, 21) * swell;
			height = Mth.lerp(spires, height, column);
			edge = swell < 0.3 && spires > 0.9 ? Math.min(edge, (swell - 0.1) * 20) : Math.max(edge, spires * 12);
		}
		return new double[]{height, edge};
	}

	private static double high(int a, int b) {
		float h = chance(a, b, 3);
		return FIRE + 10 + 34 * h * h + (chance(a, b, 4) > 0.9 ? 22 : 0);
	}

	private static double fromForge(double x, double z) {
		BlockPos site = KilnForge.site();
		return Math.hypot(x - site.getX(), z - site.getZ());
	}

	/** Where the nearest waystation to the door is. There is always one, a little to one side of the way to the Forge. */
	public static BlockPos first() {
		BlockPos site = KilnForge.site();
		double a = Math.atan2(site.getZ(), site.getX()) + 0.45;
		int x = (int) Math.round(Math.cos(a) * 105), z = (int) Math.round(Math.sin(a) * 105);
		int ca = Math.floorDiv(x, PLACES), cb = Math.floorDiv(z, PLACES);
		return new BlockPos(ca * PLACES + Mth.clamp(x - ca * PLACES, 16, PLACES - 16), 0, cb * PLACES + Mth.clamp(z - cb * PLACES, 16, PLACES - 16));
	}

	// ------------------------------------------------------------------ volcanoes

	private static final int PEAKS = 300;
	private final Map<Long, Optional<Volcano>> volcanoes = new ConcurrentHashMap<>();
	private volatile Volcano mould;

	/** The one that is always there, off to one side of the Forge, with stairs up it that face the way that she used to come. */
	public Volcano mould() {
		Volcano known = mould;
		if (known == null) {
			BlockPos site = KilnForge.site();
			// Half way between two of the viaducts.
			double a = Math.atan2(-site.getZ(), -site.getX()) + 0.12 + Math.PI * 0.6;
			int x = (int) Math.round(site.getX() + Math.cos(a) * 262), z = (int) Math.round(site.getZ() + Math.sin(a) * 262);
			float back = (float) Math.atan2(site.getZ() - z, site.getX() - x);
			int foot = (int) Mth.clamp(raw((int) (x + Math.cos(back) * 102), (int) (z + Math.sin(back) * 102))[0], FIRE + 8, 84);
			mould = known = new Volcano(Volcano.Size.MOULD, Volcano.State.DORMANT, x, z, foot, back);
		}
		return known;
	}

	private Volcano volcano(int a, int b) {
		return volcanoes.computeIfAbsent(cell(a, b), key -> {
			if (chance(a, b, 51) > 0.82) {
				return Optional.empty();
			}
			float big = chance(a, b, 52), live = chance(a, b, 53);
			Volcano.Size size = big < 0.45 ? Volcano.Size.SMALL : big < 0.78 ? Volcano.Size.MIDDLING : Volcano.Size.GREAT;
			Volcano.State state = live < 0.42 ? Volcano.State.ACTIVE : live < 0.8 ? Volcano.State.DORMANT : Volcano.State.EXTINCT;
			int room = size.wide + 4;
			int x = a * PEAKS + room + hash(a, b, 54) % (PEAKS - 2 * room);
			int z = b * PEAKS + room + hash(a, b, 55) % (PEAKS - 2 * room);
			BlockPos first = first();
			if (fromForge(x, z) < KilnForge.PLATE + size.wide + 34 || Math.hypot(x, z) < size.wide + 44 || Math.hypot(x - first.getX(), z - first.getZ()) < size.wide + 30
					|| mould().from(x, z) < Volcano.Size.MOULD.wide + size.wide + 16) {
				return Optional.empty();
			}
			return Optional.of(new Volcano(size, state, x, z, (int) Mth.clamp(raw(x, z)[0], FIRE + 8, 76), chance(a, b, 56) * 6.28F));
		}).orElse(null);
	}

	/** The one that somewhere is on the side of, or null. */
	public Volcano volcanoAt(int x, int z) {
		if (mould().from(x, z) < Volcano.Size.MOULD.wide) {
			return mould();
		}
		Volcano volcano = volcano(Math.floorDiv(x, PEAKS), Math.floorDiv(z, PEAKS));
		return volcano != null && volcano.from(x, z) < volcano.size().wide ? volcano : null;
	}

	/** Every one of them that could be seen from somewhere. */
	public List<Volcano> volcanoes(int x, int z, int far) {
		List<Volcano> all = new java.util.ArrayList<>();
		if (mould().from(x, z) <= far) {
			all.add(mould());
		}
		for (int a = Math.floorDiv(x - far, PEAKS); a <= Math.floorDiv(x + far, PEAKS); a++) {
			for (int b = Math.floorDiv(z - far, PEAKS); b <= Math.floorDiv(z + far, PEAKS); b++) {
				Volcano volcano = volcano(a, b);
				if (volcano != null && volcano.from(x, z) <= far) {
					all.add(volcano);
				}
			}
		}
		return all;
	}

	/** What a volcano is made of, or null if it is up to the ordinary ground. */
	private BlockState volcanic(int x, int y, int z, Ground ground) {
		Volcano v = ground.volcano;
		double r = ground.out;
		int deep = ground.height - y;
		if (v.size() == Volcano.Size.MOULD) {
			BlockState built = KilnArena.at(v, x, y, z, r);
			if (built != null) {
				return built;
			}
		}
		if (deep < 0) {
			return v.brim() >= y && r < v.size().mouth + 3 ? Blocks.LAVA.defaultBlockState() : null;
		}
		if (deep > 9) {
			return null;
		}
		double wander = noise.get(x * 0.045, z * 0.045);
		boolean inside = r < v.size().mouth;
		if (inside && v.size() != Volcano.Size.MOULD) {
			int g = hash(x, z, 61) % 10;
			return switch (v.state()) {
				case ACTIVE -> (deep < 2 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).defaultBlockState();
				// The lid, with the light coming up through the cracks in it.
				case DORMANT -> (deep < 2 && Math.abs(noise.get(x * 0.13, z * 0.13)) < 0.12 ? Blocks.MAGMA_BLOCK : g < 3 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE).defaultBlockState();
				// Nobody has been down here since it went out, and that is where the best of it is.
				case EXTINCT -> deep == 0 || deep > 3 ? (g < 4 ? Blocks.TUFF : Blocks.SMOOTH_BASALT).defaultBlockState() : g < 2 ? MagusBlocks.KILNSTEEL_ORE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
			};
		}
		int stream = v.stream(x + 0.5, z + 0.5, r, wander);
		if (stream > 0 && deep < 3) {
			return (stream == 2 && deep == 0 ? Blocks.LAVA : stream == 2 || deep == 0 && hash(x, z, 62) % 3 > 0 ? Blocks.MAGMA_BLOCK : Blocks.BASALT).defaultBlockState();
		}
		double high = (y - v.base()) / (double) (v.rim() - v.base());
		double skin = noise.get(x * 0.08, z * 0.08) * 0.35 + high;
		return deep > 2 ? Blocks.BASALT.defaultBlockState() : (skin > 0.85 ? v.state() == Volcano.State.EXTINCT ? Blocks.TUFF : Blocks.SMOOTH_BASALT : skin > 0.45 ? Blocks.BASALT : skin > 0.2 ? Blocks.BLACKSTONE : Blocks.SMOOTH_BASALT).defaultBlockState();
	}

	private KilnPlace place(int a, int b) {
		return places.computeIfAbsent(cell(a, b), key -> {
			BlockPos first = first();
			boolean sure = Math.floorDiv(first.getX(), PLACES) == a && Math.floorDiv(first.getZ(), PLACES) == b;
			float kind = chance(a, b, 31);
			int x = sure ? first.getX() : a * PLACES + 16 + hash(a, b, 32) % (PLACES - 32);
			int z = sure ? first.getZ() : b * PLACES + 16 + hash(a, b, 33) % (PLACES - 32);
			if (!sure && (kind > 0.95 || Math.hypot(x, z) < 40) || fromForge(x, z) < KilnForge.PLATE + 40 || steep(x, z, 22)) {
				return Optional.empty();
			}
			int floor = (int) Mth.clamp(raw(x, z)[0], FIRE + 7, 96) + 1;
			return Optional.of(new KilnPlace(sure ? KilnPlace.Kind.WAYSTATION : sort(a, b, kind), x, z, floor, hash(a, b, 34) % 4));
		}).orElse(null);
	}

	/** What is where. There is a camp or a village next to most things, because people have to live somewhere. */
	private static KilnPlace.Kind sort(int a, int b, float kind) {
		KilnPlace.Kind[] most = {KilnPlace.Kind.CAMP, KilnPlace.Kind.VILLAGE, KilnPlace.Kind.CAMP, KilnPlace.Kind.WAYSTATION};
		if ((a + b & 1) == 0) {
			return most[(int) (kind / 0.951F * most.length)];
		}
		KilnPlace.Kind[] rest = {KilnPlace.Kind.SHRINE, KilnPlace.Kind.TOWER, KilnPlace.Kind.WYRM, KilnPlace.Kind.MINE, KilnPlace.Kind.KENNEL, KilnPlace.Kind.YARD, KilnPlace.Kind.TOWER, KilnPlace.Kind.SHRINE};
		return rest[(int) (kind / 0.951F * rest.length)];
	}

	/** Whatever there is in the same part of the map as somewhere, or null. */
	public KilnPlace near(int x, int z) {
		return place(Math.floorDiv(x, PLACES), Math.floorDiv(z, PLACES));
	}

	/** Every one of them within so many blocks. */
	public List<KilnPlace> around(int x, int z, int far) {
		List<KilnPlace> all = new java.util.ArrayList<>();
		for (int a = Math.floorDiv(x - far, PLACES); a <= Math.floorDiv(x + far, PLACES); a++) {
			for (int b = Math.floorDiv(z - far, PLACES); b <= Math.floorDiv(z + far, PLACES); b++) {
				KilnPlace place = place(a, b);
				if (place != null && Math.hypot(place.x() - x, place.z() - z) <= far) {
					all.add(place);
				}
			}
		}
		return all;
	}

	/** Whether there is a volcano in the way. */
	private boolean steep(int x, int z, int room) {
		for (Volcano volcano : volcanoes(x, z, Volcano.Size.MOULD.wide + room)) {
			if (volcano.from(x, z) < volcano.size().wide + room) {
				return true;
			}
		}
		return false;
	}

	private boolean clear(int x, int z, int room) {
		if (steep(x, z, room)) {
			return false;
		}
		KilnPlace place = near(x, z);
		return Math.hypot(x, z) > 34 && fromForge(x, z) > KilnForge.PLATE + room && (place == null || Math.hypot(x - place.x(), z - place.z()) > room + KilnPlace.WIDE);
	}

	private Feature feature(int x, int z) {
		Land land = land(x, z);
		boolean scrap = land == Land.SCRAP, tree = land == Land.GLASS;
		int size = scrap ? SCRAPS : tree ? TREES : FEATURES;
		int a = Math.floorDiv(x, size);
		int b = Math.floorDiv(z, size);
		return features.computeIfAbsent(cell(a, b) * 4 + (scrap ? 1 : tree ? 2 : 0), key -> {
			int margin = scrap ? 9 : tree ? 7 : 18;
			int px = a * size + margin + hash(a, b, 12) % (size - 2 * margin);
			int pz = b * size + margin + hash(a, b, 13) % (size - 2 * margin);
			if (!clear(px, pz, tree ? 7 : 15) || tree && (chance(a, b, 17) > 0.86 || raw(px, pz)[1] < 5)) {
				return Optional.empty();
			}
			float kind = chance(a, b, 11);
			return Optional.of(new Feature(scrap ? 1 + kind : tree ? 2 + kind : kind, px, pz, (int) Math.round(raw(px, pz)[0]), chance(a, b, 14)));
		}).orElse(null);
	}

	private Ground ground(int x, int z) {
		double[] raw = raw(x, z);
		double height = raw[0], edge = raw[1];
		// It settles down round the Forge, and round the door, and wherever anybody built anything.
		double far = fromForge(x, z);
		double calm = Mth.clamp((far - KilnForge.PLATE + 2) / 34, 0, 1);
		calm = calm * calm * (3 - 2 * calm);
		if (calm < 1) {
			height = Mth.lerp(calm, KilnForge.FLOOR - 1, height);
			edge = calm < 0.5 ? 20 : edge;
		}
		double door = Mth.clamp((Math.hypot(x, z) - KilnForge.GATE_PLATE) / 16, 0, 1);
		if (door < 1) {
			height = Mth.lerp(door, KilnForge.FLOOR - 1, height);
			edge = 20;
		}
		Volcano volcano = volcanoAt(x, z);
		double out = 0;
		if (volcano != null) {
			out = volcano.from(x, z);
			height = volcano.height(out, height, noise.get(x * 0.03 + 40, z * 0.03) * 0.75 + 0.25 * noise.get(x * 0.1, z * 0.1));
			edge = Math.max(edge, (volcano.size().wide - out) * 0.8 + 1);
			if (volcano.size() == Volcano.Size.MOULD) {
				height = KilnArena.stairs(volcano, x, z, out, height);
			}
		}
		KilnPlace place = near(x, z);
		if (place != null) {
			double off = Math.max(Math.abs(x - place.x()), Math.abs(z - place.z()));
			double flat = Mth.clamp((off - KilnPlace.WIDE) / 9, 0, 1);
			if (flat < 1) {
				height = Mth.lerp(flat, place.floor() - 1, height);
				edge = 20;
			}
			if (off > KilnPlace.WIDE) {
				place = null;
			}
		}
		return new Ground((int) Math.round(height), edge, land(x, z), place, volcano == null ? feature(x, z) : null, volcano, out, place == null && volcano == null && edge >= 7 && clear(x, z, 6), span(x, z));
	}

	private BlockState at(int x, int y, int z, Ground ground) {
		BlockState built = KilnForge.at(x, y, z);
		if (built == null && Math.abs(x) < 12 && Math.abs(z) < 12) {
			built = KilnForge.gate(x, y, z);
		}
		if (built == null) {
			built = viaduct(x, y, z, ground);
		}
		if (built == null && ground.place != null) {
			built = ground.place.at(x, y, z);
		}
		if (built != null) {
			return built;
		}
		if (ground.volcano != null) {
			BlockState hot = volcanic(x, y, z, ground);
			if (hot != null) {
				return hot;
			}
		}
		boolean open = ground.edge < 3.1;
		if (open) {
			return (y <= 4 ? Blocks.BEDROCK : y <= FIRE ? y == FIRE && ground.edge > 2.2 ? Blocks.MAGMA_BLOCK : Blocks.LAVA : Blocks.AIR).defaultBlockState();
		}
		int deep = ground.height - y;
		if (deep < 0) {
			BlockState standing = ground.feature == null ? Blocks.AIR.defaultBlockState() : feature(x, y, z, ground.feature);
			return deep == -1 && standing.isAir() ? litter(x, z, ground) : standing;
		}
		if (y <= 4) {
			return Blocks.BEDROCK.defaultBlockState();
		}
		if (y > FIRE + 2 && cave(x, y, z, ground)) {
			return Blocks.AIR.defaultBlockState();
		}
		if (deep >= BURIED && y > FIRE - 14 && veins.get(x * 0.16, y * 0.2, z * 0.16) > (ground.land == Land.SPIRES ? 0.9 : 0.925) && buried(x, y, z) && !mouth(x, y, z, ground)) {
			return MagusBlocks.KILNSTEEL_ORE.defaultBlockState();
		}
		if (ground.land == Land.DUNES && deep < 5) {
			double drift = noise.get(x * 0.03 + 7, z * 0.05);
			return deep > 2 || drift < -0.1 ? Blocks.DRIPSTONE_BLOCK.defaultBlockState() : drift < 0.25 ? Blocks.PACKED_MUD.defaultBlockState() : MagusBlocks.SAND_BED.defaultBlockState();
		}
		if (ground.land == Land.SPIRES) {
			return (deep == 0 ? (hash(x / 2, z / 2, 8) & 31) == 0 ? Blocks.MAGMA_BLOCK : Blocks.SMOOTH_BASALT : deep < 30 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState();
		}
		if (ground.land == Land.GLASS && deep < 3) {
			// Some of what ran off the trees has set in the ground, with the light coming up through it.
			double spill = noise.get(x * 0.07 + 30, z * 0.07);
			if (spill > 0.55) {
				return deep == 0 ? Blocks.STAINED_GLASS.pick(spill > 0.72 ? net.minecraft.world.item.DyeColor.YELLOW : net.minecraft.world.item.DyeColor.ORANGE).defaultBlockState() : Blocks.SHROOMLIGHT.defaultBlockState();
			}
			return (deep > 0 ? Blocks.BLACKSTONE : spill < -0.35 ? Blocks.BLACKSTONE : (hash(x, z, 71) & 3) == 0 ? Blocks.PACKED_MUD : Blocks.SOUL_SOIL).defaultBlockState();
		}
		if (deep == 0 && noise.get(x * 0.045 + 90, z * 0.045) > 0.62) {
			return MagusBlocks.SAND_BED.defaultBlockState();
		}
		if (ground.edge < 4.6 && deep < 9 && (hash(x, z, y) & 3) == 0) {
			return Blocks.MAGMA_BLOCK.defaultBlockState();
		}
		if (ground.land == Land.SCRAP && deep < 2) {
			int g = hash(x / 2, z / 2, 9) % 9;
			return (g == 0 ? Blocks.CHISELED_DEEPSLATE : g < 3 ? Blocks.COBBLED_DEEPSLATE : g < 5 ? Blocks.TUFF : Blocks.BLACKSTONE).defaultBlockState();
		}
		if (deep > 3) {
			return (y < FIRE - 8 ? Blocks.BASALT : (y + (int) (3 * noise.get(x * 0.05, z * 0.05))) % 9 < 2 ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE).defaultBlockState();
		}
		double skin = noise.get(x * 0.09, z * 0.09);
		return (skin > 0.35 ? Blocks.SMOOTH_BASALT : skin < -0.45 ? Blocks.BASALT : Blocks.BLACKSTONE).defaultBlockState();
	}

	/** What is lying about on the ground, or growing out of it. */
	private BlockState litter(int x, int z, Ground ground) {
		BlockState none = Blocks.AIR.defaultBlockState();
		if (ground.volcano != null || ground.edge < 4.8 || ground.place != null || fromForge(x, z) < KilnForge.PLATE || Math.hypot(x, z) < 14) {
			return none;
		}
		int g = hash(x, z, 72) % 1000;
		double patch = noise.get(x * 0.05 - 60, z * 0.05 + 11);
		boolean spill = ground.land == Land.GLASS && noise.get(x * 0.07 + 30, z * 0.07) > 0.5;
		return switch (ground.land) {
			case GLASS -> spill ? none : g < 260 ? MagusBlocks.CINDER_GRASS.defaultBlockState() : g < (patch > 0.2 ? 350 : 285) ? MagusBlocks.EMBER_BLOOM.defaultBlockState() : g < 300 ? MagusBlocks.GLASS_REED.defaultBlockState() : none;
			case DUNES -> patch > 0.45 && g < 130 ? MagusBlocks.GLASS_REED.defaultBlockState() : g < 6 ? MagusBlocks.CINDER_GRASS.defaultBlockState() : g < 8 ? Blocks.BONE_BLOCK.defaultBlockState() : none;
			case SPIRES -> g < 4 ? MagusBlocks.EMBER_BLOOM.defaultBlockState() : none;
			default -> patch > 0.3 && g < 210 ? MagusBlocks.CINDER_GRASS.defaultBlockState() : patch > 0.3 && g < 232 || g > 996 ? MagusBlocks.EMBER_BLOOM.defaultBlockState() : none;
		};
	}

	/** How far down the ore starts. */
	public static final int BURIED = 5;

	/** Whether there is rock over it and on every side of it. Looking up isn't enough, with this many cliffs. */
	private boolean buried(int x, int y, int z) {
		for (int i = 0; i < 4; i++) {
			int dx = i == 0 ? 4 : i == 1 ? -4 : 0, dz = i == 2 ? 4 : i == 3 ? -4 : 0;
			double[] raw = raw(x + dx, z + dz);
			if (raw[1] < 3.1 || raw[0] - y < 2) {
				return false;
			}
		}
		return true;
	}

	/** Whether somebody could look down a hole and see it. */
	private boolean mouth(int x, int y, int z, Ground ground) {
		for (int top = ground.height; top > Math.max(y, ground.height - 12); top--) {
			if (!cave(x, top, z, ground)) {
				return false;
			}
		}
		return true;
	}

	/** Where the gas got out while it was setting: long winding holes, which are the way in to whatever is down there. */
	private boolean cave(int x, int y, int z, Ground ground) {
		if (!ground.hollow) {
			return false;
		}
		double a = veins.get(x * 0.021 + 300, y * 0.034, z * 0.021);
		if (Math.abs(a) > 0.085) {
			return false;
		}
		double b = noise.get(x * 0.021, y * 0.034 + 500, z * 0.021);
		// Narrower near the top, so that they are mouths and not trenches.
		double room = ground.height - y < 4 ? 0.05 : 0.085;
		return a * a + b * b < room * room;
	}

	/** How high the metal used to run, and how far. */
	private static final int DECK = KilnForge.FLOOR + 28, REACH = 340;

	/** Great stone gutters that took the metal away from the Forge to wherever it was wanted. Any of them leads back to it. */
	private record Span(double across, double along, int which) {
	}

	/** Which bit of which of them is over somewhere, or null. */
	private static Span span(int x, int z) {
		BlockPos site = KilnForge.site();
		double dx = x - site.getX(), dz = z - site.getZ();
		double far = Math.sqrt(dx * dx + dz * dz);
		if (far < KilnForge.PLATE || far > REACH) {
			return null;
		}
		double a = Math.atan2(dz, dx);
		// One of the five goes back towards the door, near enough.
		double first = Math.atan2(-site.getZ(), -site.getX()) + 0.12;
		double turn = (a - first) / (Math.PI * 2) * 5;
		double off = Math.abs(Mth.wrapDegrees((float) ((turn - Math.round(turn)) * 72))) * Mth.DEG_TO_RAD;
		if (off * far > 5) {
			return null;
		}
		double across = Math.sin(off) * far;
		double along = Math.cos(off) * far;
		if (across > 2.6) {
			return null;
		}
		return new Span(across, along, Math.floorMod((int) Math.round(turn), 5));
	}

	private BlockState viaduct(int x, int y, int z, Ground ground) {
		if (ground.span == null || y > DECK + 2 || y < FIRE - 8) {
			return null;
		}
		double across = ground.span.across, along = ground.span.along;
		int which = ground.span.which;
		int span = (int) Math.floor(along / 16);
		double in = along - span * 16;
		// The further off, the less of it is still up.
		boolean fallen = along > 150 && chance(which, span, 41) < (along - 110) / 330;
		boolean pier = in < 3.2;
		boolean stump = fallen && y > KilnForge.FLOOR + 2 + 9 * chance(which, span, 42);
		if (stump) {
			return null;
		}
		if (y >= DECK - 1) {
			if (fallen) {
				return null;
			}
			boolean side = across > 1.5;
			if (y == DECK - 1) {
				return brick(x, y, z);
			}
			boolean end = in < 1 || in > 15;
			return y == DECK ? side || end ? brick(x, y, z) : Blocks.LAVA.defaultBlockState() : y == DECK + 1 && side && pier ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState() : null;
		}
		if (pier && y >= Math.min(ground.height, FIRE - 6)) {
			return y % 9 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState() : brick(x, y, z);
		}
		// An arch between every two of them.
		double bend = (in - 9.6) / 6.4;
		return !fallen && y > DECK - 2 - 9 * bend * bend && y > ground.height && across < 2.2 ? brick(x, y, z) : null;
	}

	private static BlockState brick(int x, int y, int z) {
		return KilnForge.brick(x, y, z);
	}

	/** Whatever is standing on top: chimneys, and castings that she gave up on. */
	private BlockState feature(int x, int y, int z, Feature f) {
		int dx = x - f.x;
		int dz = z - f.z;
		if (Math.abs(dx) > 14 || Math.abs(dz) > 14) {
			return Blocks.AIR.defaultBlockState();
		}
		int h = y - f.base;
		float kind = f.kind;
		if (kind >= 2) {
			return tree(dx, h, dz, f);
		}
		if (kind >= 1) {
			return scrap(x, y, z, dx, h, dz, f);
		}
		if (kind < 0.3) {
			// A chimney, which somebody must be at the bottom of.
			double tall = 26 + 20 * f.more;
			double r = Math.sqrt(dx * dx + dz * dz);
			double wall = 5.4 - 2.6 * h / tall;
			if (h <= tall && r <= wall) {
				if (r < wall - 1.6) {
					return (h > tall - 3 ? Blocks.AIR : h > tall - 5 ? Blocks.LAVA : Blocks.MAGMA_BLOCK).defaultBlockState();
				}
				return (h % 9 == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : (hash(x, z, y) & 7) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState();
			}
		} else if (kind < 0.55) {
			// A bridge that nobody built, left over when what was under it ran out.
			boolean turned = f.more > 0.5;
			int a = turned ? dx : dz, b = turned ? dz : dx;
			double over = 11 - 0.085 * a * a + 1.2 * noise.get(x * 0.09, z * 0.09);
			double thick = 2.2 + 0.03 * a * a;
			if (Math.abs(a) < 14 && Math.abs(b) < 2.6 + 0.1 * Math.abs(a) * 0.6 + noise.get(x * 0.2, y * 0.2) && h < over && h > over - thick - (Math.abs(a) > 9 ? 8 : 0)) {
				return ((hash(x, z, y) & 15) == 0 ? Blocks.MAGMA_BLOCK : h > over - 1.2 ? Blocks.SMOOTH_BASALT : Blocks.BASALT).defaultBlockState();
			}
		} else if (kind < 0.72) {
			// Stones, in a ring, with something in the middle that they were put there to look at.
			double r = Math.sqrt(dx * dx + dz * dz);
			for (int i = 0; i < 7; i++) {
				double a = i * Math.PI * 2 / 7 + f.more * 6;
				double sx = dx - Math.cos(a) * 8.5, sz = dz - Math.sin(a) * 8.5;
				int tall = chance(f.x + i, f.z, 18) < 0.25 ? 2 : 5 + (int) (4 * chance(f.x + i, f.z, 19));
				if (Math.max(Math.abs(sx), Math.abs(sz)) < 1.05 && h <= tall) {
					return (h == tall - 1 && tall > 3 ? Blocks.GILDED_BLACKSTONE : (hash(x, z, y) & 7) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE).defaultBlockState();
				}
			}
			return (r < 2.5 && h == 1 ? r < 0.5 ? Blocks.MAGMA_BLOCK : r > 1.5 ? Blocks.POLISHED_BLACKSTONE_BRICK_SLAB : Blocks.AIR : r < 0.5 && h == 2 ? Blocks.FIRE : Blocks.AIR).defaultBlockState();
		} else if (kind < 0.9) {
			// A hand, coming up out of the ground, with most of its fingers.
			boolean palm = h <= 9 && Math.abs(dx) <= 4 && Math.abs(dz) <= 2;
			boolean finger = false;
			for (int i = 0; i < 4; i++) {
				int fx = -4 + i * 3 - (i > 2 ? 1 : 0);
				int long_ = new int[]{15, 18, 17, 13}[i] - (chance(f.x + i, f.z, 15) < 0.3 ? 5 : 0);
				finger |= h > 9 && h <= long_ && dx >= fx && dx <= fx + 1 && dz >= -1 - (h - 9) / 4 && dz <= 1 - (h - 9) / 4;
			}
			boolean thumb = h > 2 && h < 12 && dx >= 4 + (h - 2) / 3 && dx <= 6 + (h - 2) / 3 && Math.abs(dz) <= 1;
			if (palm || finger || thumb) {
				return (h % 6 == 5 ? Blocks.CHISELED_DEEPSLATE : (hash(x, z, y) & 15) == 0 ? Blocks.MAGMA_BLOCK : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
			}
		} else {
			return ingot(dx, h, dz, 1);
		}
		return Blocks.AIR.defaultBlockState();
	}

	/** Basalt with glass leaves, lit from the inside. Every one of them leans a slightly different way. */
	private static BlockState tree(int dx, int h, int dz, Feature f) {
		int tall = 8 + (int) (9 * f.more);
		double way = f.kind * 40, lean = 1.6 * h / tall;
		double x = dx - Math.cos(way) * lean, z = dz - Math.sin(way) * lean;
		if (h <= tall && x * x + z * z < (h < 2 ? 2.3 : 0.75)) {
			return Blocks.POLISHED_BASALT.defaultBlockState();
		}
		float shade = f.kind - 2;
		var colours = shade < 0.4 ? new net.minecraft.world.item.DyeColor[]{net.minecraft.world.item.DyeColor.ORANGE, net.minecraft.world.item.DyeColor.YELLOW} : shade < 0.75 ? new net.minecraft.world.item.DyeColor[]{net.minecraft.world.item.DyeColor.RED, net.minecraft.world.item.DyeColor.ORANGE} : new net.minecraft.world.item.DyeColor[]{net.minecraft.world.item.DyeColor.MAGENTA, net.minecraft.world.item.DyeColor.RED};
		for (int i = 0; i < 4; i++) {
			double a = way + i * 2.1, out = i == 0 ? 0 : 2.4;
			double cx = Math.cos(way) * 1.6 + Math.cos(a) * out, cz = Math.sin(way) * 1.6 + Math.sin(a) * out, cy = tall + (i == 0 ? 1.5 : -1.6 * (i - 1) * 0.7);
			double size = i == 0 ? 3 : 2.5;
			double ux = (dx - cx) / size, uy = (h - cy) / (size * 0.72), uz = (dz - cz) / size;
			double far = ux * ux + uy * uy + uz * uz;
			if (far < 0.09) {
				return Blocks.SHROOMLIGHT.defaultBlockState();
			}
			// A shell, so that there is somewhere for the light to get out from.
			if (far < 1 && far > 0.3) {
				return Blocks.STAINED_GLASS.pick(colours[far > 0.72 ? 0 : 1]).defaultBlockState();
			}
		}
		return Blocks.AIR.defaultBlockState();
	}

	/** An ingot the size of a house, or of a cart, dropped on its corner. */
	private static BlockState ingot(int dx, int h, int dz, double size) {
		h = Math.max(h, (int) (-4 * size)); // it goes down as far as there is ground to stand it on
		double u = (dx * 0.8 + h * 0.6) / size;
		double v = (-dx * 0.6 + h * 0.8) / size;
		if (Math.abs(u - 2) < 9 && Math.abs(v - 3) < 4 && Math.abs(dz) / size < 5 - Math.max(0, v - 3) * 0.3) {
			return (Math.abs(Math.abs(u - 2) - 4) < 0.6 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	/** Cogs, bits of chain, and small ingots, which are only small next to the big ones. */
	private BlockState scrap(int x, int y, int z, int dx, int h, int dz, Feature f) {
		float kind = f.kind - 1;
		boolean turned = (hash(f.x, f.z, 16) & 1) == 0;
		int a = turned ? dx : dz, b = turned ? dz : dx;
		if (kind < 0.45) {
			// A cog, sunk in up to somewhere near its middle, and leaning.
			double lean = b - (h - 2) * 0.28;
			double size = 5 + 3 * f.more;
			double r = Math.hypot(a, h - 2);
			double tooth = Math.cos(Math.atan2(h - 2, a) * 10) > 0.25 ? 1.3 : 0;
			boolean spoke = Math.abs(Math.sin(Math.atan2(h - 2, a) * 2)) * r < 1;
			if (Math.abs(lean) < 1.1 && r < size + tooth && (r > size - 2.2 || r < 2 || spoke)) {
				return (r < 2 ? Blocks.GILDED_BLACKSTONE : (hash(x, z, y) & 7) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE).defaultBlockState();
			}
		} else if (kind < 0.7) {
			// Links, each as big as a door.
			int link = Math.floorDiv(a + 8, 5);
			int in = Math.floorMod(a + 8, 5);
			int lift = (int) (3 + 2 * Math.sin(link * 1.7 + f.more * 6));
			if (link >= 0 && link < 4) {
				boolean flat = link % 2 == 0;
				int p = flat ? b : h - lift, q = flat ? h - lift : b;
				if (q == 0 && Math.abs(p) <= 1 && (Math.abs(p) == 1 || in == 0 || in == 4)) {
					return Blocks.CHISELED_DEEPSLATE.defaultBlockState();
				}
			}
		} else {
			return ingot(a, h, b, 0.5 + 0.2 * f.more);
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
					if (ground.place != null && (block.getBlock() instanceof net.minecraft.world.level.block.CrossCollisionBlock || block.getBlock() instanceof net.minecraft.world.level.block.WallBlock)) {
						chunk.markPosForPostProcessing(pos); // so that they join up
					}
					floor.update(i, y, k, block);
					surface.update(i, y, k, block);
					if (block.getBlock() instanceof EntityBlock entity) {
						BlockEntity thing = entity.newBlockEntity(pos.immutable(), block);
						if (thing == null) {
							continue;
						}
						if (thing instanceof RandomizableContainerBlockEntity chest && ground.place != null) {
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
