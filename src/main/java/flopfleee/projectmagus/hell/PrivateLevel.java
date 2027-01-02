package flopfleee.projectmagus.hell;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.mixin.MinecraftServerAccessor;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.storage.DerivedLevelData;

/**
 * A dimension made while the game is running, used once and thrown away: nothing in it is ever saved, and when it is let
 * go of it empties itself over the next few ticks, closes, and takes its folder with it.
 */
public final class PrivateLevel {
	public static final Identifier TYPE = ProjectMagus.id("hell");
	public enum Kind {
		HELL("hell"), HEAVEN("silver_city"), STAIR("broken_stair");

		final Identifier id;
		final String folder;

		Kind(String name) {
			this.id = ProjectMagus.id(name);
			this.folder = name + "/";
		}
	}

	/** How high the fire comes. */
	public static final int SEA = 33;
	/** If it still hasn't emptied after this long, it is closed anyway. */
	private static final int PATIENCE = 200;
	private static final long EACH_TICK = 4_000_000;
	private static int made;

	/** Keeps the whole arena awake, however little of the world the server usually bothers with. */
	private static final TicketType IN_USE = Registry.register(BuiltInRegistries.TICKET_TYPE, TYPE, new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

	private static final List<PrivateLevel> CLOSING = new ArrayList<>();

	private final MinecraftServer server;
	private final ServerLevel level;
	private int waited;
	private boolean released;
	private boolean gone;

	private PrivateLevel(MinecraftServer server, ServerLevel level) {
		this.server = server;
		this.level = level;
	}

	/** Called as the game starts, while things can still be registered. */
	static void init() {
	}

	/** Whether a level is one of these, on either side. */
	public static boolean is(Level level) {
		return is(level, Kind.HELL) || is(level, Kind.HEAVEN) || is(level, Kind.STAIR);
	}

	public static boolean is(Level level, Kind kind) {
		Identifier id = level.dimension().identifier();
		return id.getNamespace().equals(ProjectMagus.MOD_ID) && id.getPath().startsWith(kind.folder);
	}

	/** Call between ticks, never while levels are being ticked. */
	public static PrivateLevel open(MinecraftServer server, Kind kind) {
		var registries = server.registryAccess();
		var access = (MinecraftServerAccessor) server;
		var biome = registries.lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, kind.id));
		var type = registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, kind.id));
		FlatLevelGeneratorSettings ground = new FlatLevelGeneratorSettings(Optional.of(HolderSet.empty()), biome, List.of())
				.withBiomeAndLayers(kind != Kind.HELL ? List.of(new FlatLayerInfo(1, Blocks.AIR)) : List.of(new FlatLayerInfo(1, Blocks.BEDROCK), new FlatLayerInfo(SEA - 4, Blocks.BLACKSTONE), new FlatLayerInfo(3, Blocks.LAVA)), Optional.of(HolderSet.empty()), biome);
		// Never the same name twice, so nothing can be left over from the last one.
		ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, ProjectMagus.id(kind.folder + Long.toString(System.currentTimeMillis(), 36) + "_" + made++));
		ServerLevel level = new ServerLevel(server, access.projectmagus$executor(), access.projectmagus$storage(), new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()),
				key, new LevelStem(type, new FlatLevelSource(ground)), false, BiomeManager.obfuscateSeed(0), List.of(), false);
		level.noSave = true;
		level.getChunkSource().setViewDistance(Math.min(7, server.getPlayerList().getViewDistance()));
		level.getChunkSource().setSimulationDistance(Math.min(4, server.getPlayerList().getSimulationDistance()));
		access.projectmagus$levels().put(key, level);
		level.getChunkSource().addTicketWithRadius(IN_USE, new ChunkPos(0, 0), 4);
		ServerLevelEvents.LOAD.invoker().onLevelLoad(server, level);
		return new PrivateLevel(server, level);
	}

	public ServerLevel level() {
		return level;
	}

	/** Begins to let go of it. Everybody has to have left by now. */
	public void release() {
		if (released) {
			return;
		}
		released = true;
		List<Entity> left = new ArrayList<>();
		level.getAllEntities().forEach(left::add);
		for (Entity entity : left) {
			if (!(entity instanceof ServerPlayer)) {
				entity.discard();
			}
		}
		level.getChunkSource().removeTicketWithRadius(IN_USE, new ChunkPos(0, 0), 4);
		level.noSave = false; // it only lets go of its chunks if it thinks it is allowed to save them
		level.getChunkSource().deactivateTicketsOnClosing();
		CLOSING.add(this);
	}

	static void tick() {
		CLOSING.removeIf(PrivateLevel::closed);
	}

	static int closing() {
		return CLOSING.size();
	}

	private boolean closed() {
		if (!level.players().isEmpty()) {
			return false;
		}
		// A server with a lot on would never get round to this by itself.
		long end = Util.getNanos() + EACH_TICK;
		level.getChunkSource().tick(() -> Util.getNanos() < end, false);
		if (level.getChunkSource().chunkMap.hasWork() && ++waited < PATIENCE) {
			return false;
		}
		close(false);
		return true;
	}

	/** Closing one twice would wait for ever on a file that has already been shut. */
	private void close(boolean now) {
		if (gone) {
			return;
		}
		gone = true;
		ServerLevelEvents.UNLOAD.invoker().onLevelUnload(server, level);
		((MinecraftServerAccessor) server).projectmagus$levels().remove(level.dimension());
		Path folder = ((MinecraftServerAccessor) server).projectmagus$storage().getDimensionPath(level.dimension());
		try {
			level.close();
		} catch (IOException e) {
			ProjectMagus.LOGGER.error("Could not close {}", level.dimension().identifier(), e);
		}
		if (now) {
			delete(folder);
			String[] others = folder.getParent().toFile().list();
			if (others != null && others.length == 0) {
				delete(folder.getParent());
			}
		} else {
			Util.ioPool().execute(() -> delete(folder));
		}
	}

	/** The server is going down, and it isn't to be written out with the rest. */
	void closeNow() {
		CLOSING.remove(this);
		level.noSave = false;
		long end = Util.getMillis() + 3000;
		while (level.getChunkSource().chunkMap.hasWork() && Util.getMillis() < end) {
			level.getChunkSource().deactivateTicketsOnClosing();
			level.getChunkSource().tick(() -> true, false);
			if (!level.getChunkSource().pollTask()) {
				Thread.onSpinWait();
			}
		}
		close(true);
	}

	static void closeAllNow() {
		List.copyOf(CLOSING).forEach(PrivateLevel::closeNow);
	}

	/** Whatever a crash left behind. */
	static void sweep(MinecraftServer server) {
		for (Kind kind : Kind.values()) {
			delete(((MinecraftServerAccessor) server).projectmagus$storage().getDimensionPath(ResourceKey.create(Registries.DIMENSION, kind.id)));
		}
	}

	private static void delete(Path folder) {
		if (!Files.isDirectory(folder)) {
			return;
		}
		try {
			Files.walkFileTree(folder, new SimpleFileVisitor<>() {
				@Override
				public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
					Files.deleteIfExists(file);
					return FileVisitResult.CONTINUE;
				}

				@Override
				public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
					Files.deleteIfExists(directory);
					return FileVisitResult.CONTINUE;
				}
			});
		} catch (IOException e) {
			ProjectMagus.LOGGER.warn("Could not delete {}; it will be tried again when the world is next opened", folder, e);
		}
	}
}
