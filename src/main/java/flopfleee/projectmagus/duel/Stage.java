package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.ProjectMagus;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Somewhere to fight in 2D: a set built in a dimension of its own, so nobody's world gets touched. Fighters move along X.
 * The camera sits to the south and looks north, so the scenery goes on the far side and +X is the right of the screen.
 */
public final class Stage {
	public enum Theme {
		TEMPLE, PEAK, FORGE;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		public Component title() {
			return Component.translatable("stage.projectmagus." + id());
		}
	}

	public static final Identifier ID = ProjectMagus.id("stage");
	public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, ID);
	/** How far either side of the middle a fighter can go before they hit the wall. */
	public static final int HALF_WIDTH = 13;
	private static final int FLOOR = 63;
	private static final int APART = 1024;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	/** Keeps the set loaded for as long as a match is on, whether or not anyone has arrived yet. Not saved with the world. */
	private static final TicketType IN_USE = Registry.register(BuiltInRegistries.TICKET_TYPE, ProjectMagus.id("stage"), new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

	/** What has been built in each place since the server started. */
	private static final Map<Integer, Theme> BUILT = new HashMap<>();
	private static final List<Integer> TAKEN = new ArrayList<>();

	private final ServerLevel level;
	private final int slot;
	private final int ox;
	public final Theme theme;

	private Stage(ServerLevel level, int slot, Theme theme) {
		this.level = level;
		this.slot = slot;
		this.ox = slot * APART;
		this.theme = theme;
	}

	/** Finds a free place and builds the set there. @return null if this world has no stage dimension */
	static Stage open(MinecraftServer server, Theme theme) {
		ServerLevel level = server.getLevel(DIMENSION);
		if (level == null) {
			return null;
		}
		int slot = 0;
		while (TAKEN.contains(slot)) {
			slot++;
		}
		TAKEN.add(slot);
		Stage stage = new Stage(level, slot, theme);
		level.getChunkSource().addTicketWithRadius(IN_USE, stage.chunk(), 5);
		if (BUILT.get(slot) != theme) {
			stage.build();
			BUILT.put(slot, theme);
		}
		stage.sweep(false);
		return stage;
	}

	void close() {
		sweep(true);
		level.getChunkSource().removeTicketWithRadius(IN_USE, chunk(), 5);
		TAKEN.remove((Integer) slot);
	}

	static void forgetAll() {
		BUILT.clear();
		TAKEN.clear();
	}

	public ServerLevel level() {
		return level;
	}

	/** The middle of the line both fighters stand on. */
	public Vec3 centre() {
		return new Vec3(ox + 0.5, FLOOR + 1, 0.5);
	}

	private ChunkPos chunk() {
		return ChunkPos.containing(BlockPos.containing(centre()));
	}

	/** Called as the game starts, while things can still be registered. */
	static void init() {
	}

	AABB bounds() {
		return new AABB(ox - 60, 0, -70, ox + 60, 250, 40);
	}

	/** Clears away leftover magic. @param mages whether to take the computer's fighters as well */
	void sweep(boolean mages) {
		for (Entity entity : level.getEntitiesOfClass(Entity.class, bounds(), e -> !(e instanceof Player))) {
			if (mages || !entity.entityTags().contains("projectmagus.fighter")) {
				entity.discard();
			}
		}
	}

	// ------------------------------------------------------------------ building

	private static BlockState b(String name) {
		return BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(name)).orElseThrow(() -> new IllegalStateException("No such block: " + name)).defaultBlockState();
	}

	private void set(int x, int y, int z, BlockState state) {
		level.setBlock(new BlockPos(ox + x, FLOOR + y, z), state, QUIET);
	}

	private void fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
		for (int x = x1; x <= x2; x++) {
			for (int y = y1; y <= y2; y++) {
				for (int z = z1; z <= z2; z++) {
					set(x, y, z, state);
				}
			}
		}
	}

	private void build() {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int x = -56; x <= 56; x++) {
			for (int z = -64; z <= 24; z++) {
				for (int y = -16; y <= 46; y++) {
					if (!level.getBlockState(pos.set(ox + x, FLOOR + y, z)).isAir()) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
					}
				}
			}
		}
		Random random = new Random(theme.ordinal() * 71L + 5);
		switch (theme) {
			case TEMPLE -> temple(random);
			case PEAK -> peak(random);
			case FORGE -> forge(random);
		}
		// The corners. Nobody can see these, but a body hitting one at speed certainly can feel it.
		BlockState wall = Blocks.BARRIER.defaultBlockState();
		for (int side : new int[] {-HALF_WIDTH - 1, HALF_WIDTH + 1}) {
			for (int y = 1; y <= 40; y++) {
				for (int z = -2; z <= 2; z++) {
					if (level.getBlockState(new BlockPos(ox + side, FLOOR + y, z)).isAir()) {
						set(side, y, z, wall);
					}
				}
			}
		}
		// Unseen lamps over the line, so the fighters stand out from the scenery.
		for (int x = -12; x <= 12; x += 6) {
			set(x, 5, 5, b("light"));
			set(x, 9, 2, b("light"));
		}
	}

	private void moon(int cx, int cy, int z, int radius, BlockState face, BlockState crater) {
		for (int x = -radius; x <= radius; x++) {
			for (int y = -radius; y <= radius; y++) {
				if (x * x + y * y <= radius * radius + 2) {
					boolean dark = (x + 2) * (x + 2) + (y - 2) * (y - 2) < 5 || (x - 3) * (x - 3) + (y + 3) * (y + 3) < 4;
					set(cx + x, cy + y, z, dark ? crater : face);
				}
			}
		}
	}

	/** A ragged line of hills along the back. */
	private void ridge(Random random, int z, int low, int high, BlockState rock, BlockState cap, int capDepth) {
		double a = random.nextDouble() * 6;
		double c = random.nextDouble() * 6;
		for (int x = -56; x <= 56; x++) {
			double wave = 0.5 + 0.28 * Math.sin(x * 0.13 + a) + 0.16 * Math.sin(x * 0.31 + c) + random.nextDouble() * 0.06;
			int top = (int) (low + (high - low) * wave);
			for (int y = -14; y <= top; y++) {
				set(x, y, z, y > top - capDepth ? cap : rock);
				set(x, y, z - 1, y > top - capDepth ? cap : rock);
			}
		}
	}

	private void lantern(int x, int z, BlockState base, BlockState post, BlockState lamp, BlockState roof) {
		set(x, 1, z, base);
		set(x, 2, z, post);
		set(x, 3, z, lamp);
		set(x, 4, z, roof);
	}

	private BlockState stairs(String name, Direction facing) {
		return b(name).setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
	}

	private void tree(int x, int z, int height, BlockState log, BlockState leaves, int spread, Random random) {
		fill(x, 1, z, x, height, z, log);
		for (int dx = -spread; dx <= spread; dx++) {
			for (int dy = -1; dy <= 2; dy++) {
				for (int dz = -spread; dz <= spread; dz++) {
					double r = dx * dx + dy * dy * 2.5 + dz * dz;
					if (r <= spread * spread + 1 - random.nextInt(4)) {
						set(x + dx, height + 1 + dy, z + dz, leaves);
					}
				}
			}
		}
	}

	private void temple(Random random) {
		BlockState tile = b("deepslate_tiles");
		BlockState cracked = b("cracked_deepslate_tiles");
		for (int x = -44; x <= 44; x++) {
			for (int z = -26; z <= 22; z++) {
				boolean lane = z >= -2 && z <= 2;
				set(x, 0, z, lane ? (Math.abs(z) == 2 ? b("polished_blackstone") : (x + z & 1) == 0 ? b("polished_andesite") : b("smooth_stone")) : random.nextInt(6) == 0 ? cracked : tile);
				set(x, -1, z, tile);
			}
		}
		// The terrace and steps.
		fill(-13, 1, -20, 13, 1, -8, b("stone_bricks"));
		fill(-12, 2, -20, 12, 2, -10, b("stone_bricks"));
		for (int x = -4; x <= 4; x++) {
			set(x, 1, -7, stairs("stone_brick_stairs", Direction.NORTH));
			set(x, 2, -9, stairs("stone_brick_stairs", Direction.NORTH));
		}
		// The hall.
		fill(-9, 3, -17, 9, 8, -17, b("dark_oak_planks"));
		for (int x = -7; x <= 7; x += 2) {
			fill(x, 4, -17, x, 6, -17, b(Math.abs(x) <= 1 ? "shroomlight" : "ochre_froglight"));
		}
		fill(-1, 3, -17, 1, 6, -17, b("shroomlight"));
		for (int x = -10; x <= 10; x += 4) {
			fill(x, 3, -13, x, 8, -13, b("stripped_mangrove_log"));
			set(x, 3, -13, b("polished_blackstone"));
		}
		for (int storey = 0; storey < 2; storey++) {
			int y = 9 + storey * 6;
			int half = 14 - storey * 4;
			for (int step = 0; step < 4; step++) {
				int w = half - step;
				fill(-w, y + step, -20 + step, w, y + step, -11 - step, b("dark_prismarine"));
				for (int x = -w; x <= w; x++) {
					set(x, y + step, -10 - step, stairs("dark_prismarine_stairs", Direction.NORTH));
				}
			}
			for (int side : new int[] {-1, 1}) {
				set(side * (half + 1), y, -10, b("gold_block"));
				set(side * (half + 1), y + 1, -10, b("dark_prismarine_slab"));
				set(side * half, y - 1, -11, b("lantern").setValue(BlockStateProperties.HANGING, true));
			}
			if (storey == 0) {
				fill(-7, y + 4, -17, 7, y + 5, -15, b("dark_oak_planks"));
				for (int x = -6; x <= 6; x += 3) {
					fill(x, y + 4, -14, x, y + 5, -14, b("ochre_froglight"));
				}
			}
		}
		fill(0, 19, -16, 0, 22, -16, b("gold_block"));
		// Gate posts at the corners of the fight.
		for (int side : new int[] {-1, 1}) {
			int x = side * (HALF_WIDTH + 2);
			fill(x, 1, -3, x, 8, -3, b("stripped_mangrove_log"));
			fill(x - 2, 9, -3, x + 2, 9, -3, b("dark_prismarine"));
			fill(x - 1, 7, -3, x + 1, 7, -3, b("mangrove_planks"));
			set(x - side, 6, -3, b("lantern").setValue(BlockStateProperties.HANGING, true));
			tree(side * 21, -7, 6, b("cherry_log"), b("cherry_leaves").setValue(BlockStateProperties.PERSISTENT, true), 4, random);
			tree(side * 30, -13, 8, b("cherry_log"), b("cherry_leaves").setValue(BlockStateProperties.PERSISTENT, true), 5, random);
			lantern(side * 7, -5, b("polished_blackstone"), b("polished_blackstone_wall"), b("pearlescent_froglight"), b("polished_blackstone_slab"));
			lantern(side * 11, -5, b("polished_blackstone"), b("polished_blackstone_wall"), b("pearlescent_froglight"), b("polished_blackstone_slab"));
		}
		ridge(random, -44, 4, 22, b("deepslate"), b("deepslate"), 0);
		ridge(random, -36, -4, 12, b("blackstone"), b("blackstone"), 0);
		moon(-19, 25, -58, 8, b("pearlescent_froglight"), b("pink_terracotta"));
	}

	private void peak(Random random) {
		for (int x = -44; x <= 44; x++) {
			for (int z = -26; z <= 22; z++) {
				boolean lane = z >= -2 && z <= 2;
				set(x, 0, z, lane ? random.nextInt(4) == 0 ? b("blue_ice") : b("packed_ice") : random.nextInt(9) == 0 ? b("packed_ice") : b("snow_block"));
				set(x, -1, z, b("stone"));
				// Drifts, deeper towards the back.
				if (z < -6) {
					int drift = (int) (1.6 * (Math.sin(x * 0.27 + z * 0.4) + 1) * (-z - 6) / 9.0);
					fill(x, 1, z, x, Math.min(5, drift), z, b("snow_block"));
				}
			}
		}
		for (int i = 0; i < 9; i++) {
			int x = -34 + i * 8 + random.nextInt(4);
			int z = -14 - random.nextInt(8);
			int tall = 8 + random.nextInt(11);
			int lean = random.nextInt(3) - 1;
			for (int y = 0; y <= tall; y++) {
				double r = (1 - (double) y / tall) * (2.2 + tall * 0.09);
				for (int dx = -4; dx <= 4; dx++) {
					for (int dz = -4; dz <= 4; dz++) {
						if (dx * dx + dz * dz <= r * r) {
							set(x + dx + lean * y / 5, y + 1, z + dz, random.nextInt(5) == 0 ? b("blue_ice") : b("packed_ice"));
						}
					}
				}
			}
		}
		for (int x : new int[] {-24, -17, 18, 27, 36, -35}) {
			int z = -8 - random.nextInt(3);
			int tall = 8 + random.nextInt(4);
			fill(x, 1, z, x, tall, z, b("spruce_log"));
			for (int y = 3; y <= tall + 1; y++) {
				int r = Math.max(0, (tall + 2 - y) / 2 - (y & 1));
				for (int dx = -r; dx <= r; dx++) {
					for (int dz = -r; dz <= r; dz++) {
						if ((dx != 0 || dz != 0 || y > tall) && Math.abs(dx) + Math.abs(dz) <= r + 1) {
							set(x + dx, y, z + dz, b("spruce_leaves").setValue(BlockStateProperties.PERSISTENT, true));
							if (Math.abs(dx) + Math.abs(dz) >= r) {
								set(x + dx, y + 1, z + dz, b("snow"));
							}
						}
					}
				}
			}
		}
		for (int side : new int[] {-1, 1}) {
			// Two standing stones mark the corners.
			int x = side * (HALF_WIDTH + 2);
			fill(x, 1, -4, x + 1, 7, -3, b("calcite"));
			fill(x, 3, -3, x, 5, -3, b("verdant_froglight"));
			set(x, 8, -4, b("snow_block"));
			for (int lamp : new int[] {4, 9}) {
				lantern(side * lamp, -5, b("polished_diorite"), b("diorite_wall"), b("sea_lantern"), b("snow_block"));
			}
		}
		ridge(random, -42, 14, 36, b("stone"), b("snow_block"), 9);
		ridge(random, -32, 0, 16, b("andesite"), b("snow_block"), 4);
		moon(17, 34, -58, 6, b("verdant_froglight"), b("lime_terracotta"));
	}

	private void forge(Random random) {
		BlockState stone = b("blackstone");
		for (int x = -44; x <= 44; x++) {
			for (int z = -26; z <= 22; z++) {
				boolean lane = z >= -2 && z <= 2;
				boolean seam = Math.abs(z) == 3 || Math.sin(x * 0.35 + z * 0.8) * Math.cos(z * 0.45 - x * 0.12) > 0.93;
				set(x, 0, z, lane ? (Math.floorMod(x, 5) == 0 ? b("gilded_blackstone") : b("polished_blackstone_bricks")) : seam ? b("magma_block") : random.nextInt(5) == 0 ? b("basalt") : stone);
				set(x, -1, z, stone);
			}
		}
		// Molten metal pouring down the back wall into a trough.
		fill(-30, 1, -21, 30, 20, -21, stone);
		for (int x = -30; x <= 30; x++) {
			for (int y = 1; y <= 20; y++) {
				if (random.nextInt(7) == 0) {
					set(x, y, -21, b("polished_blackstone_bricks"));
				}
			}
		}
		for (int x : new int[] {-20, -8, 8, 20}) {
			fill(x - 1, 1, -20, x + 1, 19, -20, b("ochre_froglight"));
			for (int y = 1; y <= 19; y++) {
				set(x + random.nextInt(3) - 1, y, -20, b("shroomlight"));
			}
			fill(x - 2, 1, -20, x - 2, 20, -19, b("polished_basalt"));
			fill(x + 2, 1, -20, x + 2, 20, -19, b("polished_basalt"));
			fill(x - 2, 20, -20, x + 2, 20, -19, b("gilded_blackstone"));
		}
		fill(-30, 1, -18, 30, 1, -18, b("polished_blackstone_bricks"));
		fill(-30, 0, -20, 30, 0, -19, b("magma_block"));
		// An anvil the size of a cart, and the hammer over it.
		fill(-3, 1, -13, 3, 1, -10, b("iron_block"));
		fill(-1, 2, -12, 1, 3, -11, b("iron_block"));
		fill(-4, 4, -13, 4, 5, -10, b("iron_block"));
		fill(-1, 6, -12, 1, 6, -11, b("magma_block"));
		fill(-2, 11, -13, 2, 14, -10, b("polished_blackstone"));
		fill(-2, 11, -13, 2, 11, -10, b("gilded_blackstone"));
		for (int x : new int[] {-2, 2}) {
			fill(x, 15, -12, x, 30, -12, b("iron_chain"));
		}
		for (int side : new int[] {-1, 1}) {
			int x = side * (HALF_WIDTH + 2);
			fill(x, 1, -4, x + side, 9, -3, b("polished_basalt"));
			set(x, 10, -3, b("shroomlight"));
			fill(x, 4, -3, x, 6, -3, b("magma_block"));
			for (int lamp : new int[] {5, 10}) {
				lantern(side * lamp, -5, b("polished_blackstone"), b("polished_blackstone_wall"), b("shroomlight"), b("polished_blackstone_slab"));
			}
			for (int i = 0; i < 4; i++) {
				int bx = side * (20 + i * 5);
				int tall = 5 + random.nextInt(9);
				fill(bx, 1, -10 - i, bx + 1, tall, -9 - i, b("basalt"));
			}
		}
		ridge(random, -44, 14, 34, b("blackstone"), b("magma_block"), 1);
		moon(0, 36, -58, 7, b("ochre_froglight"), b("orange_terracotta"));
	}
}
