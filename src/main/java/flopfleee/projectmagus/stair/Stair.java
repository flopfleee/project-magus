package flopfleee.projectmagus.stair;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.RisenEntity;
import flopfleee.projectmagus.hell.PrivateLevel;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.realm.Realms;
import flopfleee.projectmagus.realm.Seals;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * The way that the Aeons left. It's made of silver, it has white towers on either side without any doors in them, and a good deal
 * of it isn't there any more. Nobody has been on it since, until something went out through the gate to have a look at the stars,
 * and somebody went after it. Made for whoever goes, and thrown away when they come back.
 */
public final class Stair {
	public static final int FLOOR = 100, WAITS = 190, LINGER = 120, FALLS = 50;
	public static final double RADIUS = 27;
	public static final Vec3 CENTRE = new Vec3(0.5, FLOOR, 0.5);
	/** Anywhere below this and somebody has gone off the edge. */
	public static final double LOST = FLOOR - 16;
	/** How near the gate somebody has to stay, if they're going. */
	public static final double NEAR = 26;
	private static final int REACH = 60, COLUMNS = 620;
	private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
	/** x, z, radius and height of each tower. */
	private static final int[][] TOWERS = {{40, 6, 5, 64}, {-41, 2, 6, 78}, {36, -27, 4, 90}, {-34, -30, 5, 70}, {33, 33, 5, 58}, {-36, 31, 4, 84}, {52, -12, 4, 72}, {-53, 18, 4, 60}, {20, -50, 4, 96}, {-21, -51, 5, 88}, {22, 51, 4, 50}, {-19, 52, 4, 62}};

	public enum Stage { OPENING, FIGHTING, WON }

	private record Way(String dimension, Vec3 position, float yaw) {
		static final Codec<Way> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("dimension").forGetter(Way::dimension), Vec3.CODEC.fieldOf("position").forGetter(Way::position), Codec.FLOAT.fieldOf("yaw").forGetter(Way::yaw)).apply(i, Way::new));
	}

	private static final AttachmentType<Way> BACK = AttachmentRegistry.<Way>builder().persistent(Way.CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("stair_way_back"));
	private static final AttachmentType<Boolean> SEEN = AttachmentRegistry.<Boolean>builder().persistent(Codec.BOOL).copyOnDeath().buildAndRegister(ProjectMagus.id("stair_climbed"));
	private static final List<Stair> ALL = new ArrayList<>();

	private final MinecraftServer server;
	private final ResourceKey<net.minecraft.world.level.Level> from;
	private final Vec3 gate;
	private final List<UUID> who;
	private final float health, power;
	private PrivateLevel place;
	private RisenEntity him;
	private Stage stage = Stage.OPENING;
	private int ticks, column;
	private double edge = RADIUS + 3, wanted = RADIUS + 3;

	private Stair(ServerLevel level, Vec3 gate, List<UUID> who, float health, float power) {
		this.server = level.getServer();
		this.from = level.dimension();
		this.gate = gate;
		this.who = new ArrayList<>(who);
		this.health = health;
		this.power = power;
	}

	/** Call before {@link flopfleee.projectmagus.hell.Hell#init}, which is what closes everything when the server stops. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Stair stair : List.copyOf(ALL)) {
				stair.tick();
			}
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				if (player.hasAttached(BACK) && of(player) == null && player.isAlive() && player.connection.hasClientLoaded()) {
					home(player);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Stair stair : List.copyOf(ALL)) {
				for (ServerPlayer player : stair.there()) {
					home(player);
				}
				stair.end();
			}
		});
		// Nobody dies out there. There's nowhere for them to go.
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			Stair stair = entity instanceof ServerPlayer player ? of(player) : null;
			if (stair == null || stair.stage == Stage.OPENING || entity.level() != stair.level()) {
				return true;
			}
			ServerPlayer player = (ServerPlayer) entity;
			player.setHealth(player.getMaxHealth() * 0.5F);
			if (stair.stage == Stage.FIGHTING) {
				stair.out(player);
			}
			return false;
		});
	}

	// ------------------------------------------------------------------ going after it

	/** It has died, as far as anybody down here can tell. @return whether there's any more to it */
	public static boolean follow(ServerLevel level, Vec3 at, Iterable<UUID> fought, float health, float power) {
		List<UUID> able = new ArrayList<>();
		for (UUID id : fought) {
			if (level.getPlayerByUUID(id) instanceof ServerPlayer player && Hour.trusted(player) && of(player) == null && !Realms.busy(player)) {
				able.add(id);
			}
		}
		if (able.isEmpty()) {
			return false;
		}
		ALL.add(new Stair(level, at, able, health, power));
		return true;
	}

	/** Straight there, for whoever has asked. */
	public static boolean visit(ServerPlayer player) {
		if (of(player) != null || Realms.busy(player)) {
			return false;
		}
		Stair stair = new Stair(player.level(), player.position(), List.of(player.getUUID()), 1, 1);
		stair.ticks = WAITS - 60;
		ALL.add(stair);
		MagusNetworking.effect(player.level(), FxKind.STAIR, player, player.position(), new Vec3(60, 0, 0), 22);
		return true;
	}

	public static Stair of(ServerPlayer player) {
		for (Stair stair : ALL) {
			if (stair.who.contains(player.getUUID())) {
				return stair;
			}
		}
		return null;
	}

	public static boolean climbed(ServerPlayer player) {
		return player.getAttachedOrElse(SEEN, false);
	}

	/** @return whether that was the first time */
	public static boolean climb(ServerPlayer player) {
		return !Boolean.TRUE.equals(player.setAttached(SEEN, true));
	}

	public static int open() {
		return ALL.size();
	}

	public Stage stage() {
		return stage;
	}

	public ServerLevel level() {
		return place == null ? null : place.level();
	}

	public RisenEntity him() {
		return him;
	}

	private List<ServerPlayer> there() {
		List<ServerPlayer> all = new ArrayList<>();
		for (UUID id : who) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null && place != null && player.level() == place.level()) {
				all.add(player);
			}
		}
		return all;
	}

	private void tick() {
		ticks++;
		switch (stage) {
			case OPENING -> {
				if (place == null) {
					try {
						place = PrivateLevel.open(server, PrivateLevel.Kind.STAIR);
					} catch (RuntimeException e) {
						ProjectMagus.LOGGER.error("Could not open the stair", e);
						ALL.remove(this);
						return;
					}
				}
				boolean built = build();
				if (ticks >= WAITS && built) {
					arrive();
				} else if (ticks > WAITS + 600) {
					end();
				}
			}
			case FIGHTING -> {
				crumble();
				for (ServerPlayer player : there()) {
					keep(player);
				}
				who.removeIf(id -> server.getPlayerList().getPlayer(id) == null);
				if (who.isEmpty() || him == null) {
					end();
				} else if (him.isRemoved()) {
					stage = Stage.WON;
					ticks = 0;
				}
			}
			case WON -> {
				for (ServerPlayer player : there()) {
					keep(player);
					if (ticks >= LINGER) {
						home(player);
						player.setHealth(player.getMaxHealth());
						player.sendSystemMessage(Component.translatable("message.projectmagus.stair.home").withColor(0xE8ECFF));
					}
				}
				if (ticks >= LINGER) {
					end();
				}
			}
		}
	}

	private void arrive() {
		ServerLevel old = server.getLevel(from);
		for (UUID id : List.copyOf(who)) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null || !player.isAlive() || player.level() != old || player.position().distanceTo(gate) > NEAR || Realms.busy(player)) {
				who.remove(id);
				if (player != null) {
					player.sendSystemMessage(Component.translatable("message.projectmagus.stair.stayed").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				}
			}
		}
		if (who.isEmpty()) {
			end();
			return;
		}
		ServerLevel level = place.level();
		him = MagusEntities.RISEN.create(level, EntitySpawnReason.TRIGGERED);
		him.rise(this, health, power);
		level.addFreshEntity(him);
		int n = 0;
		for (UUID id : who) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			player.setAttached(BACK, new Way(from.identifier().toString(), player.position(), player.getYRot()));
			player.stopRiding();
			double a = Math.PI / 2 + (n++ - (who.size() - 1) / 2.0) * 0.22;
			player.teleportTo(level, CENTRE.x + Math.cos(a) * 17, FLOOR, CENTRE.z + Math.sin(a) * 17, Set.of(), 180, -12, true);
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
			player.clearFire();
			player.setHealth(player.getMaxHealth());
			CasterState state = SpellEngine.state(player);
			state.mana = state.maxMana;
			state.invulnerable = Math.max(state.invulnerable, 40);
			state.dirty = true;
		}
		stage = Stage.FIGHTING;
		ticks = 0;
	}

	/** Anybody who goes over the edge is put back on it, and it costs them. */
	private void keep(ServerPlayer player) {
		if (player.getY() >= LOST || player.isSpectator()) {
			return;
		}
		Vec3 off = player.position().subtract(CENTRE).multiply(1, 0, 1);
		Vec3 to = CENTRE.add(off.lengthSqr() < 0.01 ? Vec3.ZERO : off.normalize().scale(Math.min(off.length(), edge - 6)));
		player.teleportTo(place.level(), to.x, FLOOR + 0.1, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
		SpellEngine.impulse(player, Vec3.ZERO);
		player.resetFallDistance();
		MagusNetworking.effect(place.level(), FxKind.STAIR, player, to, Vec3.ZERO, 24);
		if (him != null && him.isAlive()) {
			SpellEngine.strike(him, player, him, "off_the_stair", 5, Vec3.ZERO);
		}
	}

	private void out(ServerPlayer player) {
		home(player);
		who.remove(player.getUUID());
		player.sendSystemMessage(Component.translatable("message.projectmagus.stair.lost").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
		if (who.isEmpty()) {
			end();
		}
	}

	/** Lets somebody off. */
	public static boolean leave(ServerPlayer player) {
		Stair stair = of(player);
		if (stair == null || stair.stage == Stage.OPENING) {
			return false;
		}
		stair.out(player);
		return true;
	}

	private static void home(ServerPlayer player) {
		Way way = player.removeAttached(BACK);
		CasterState state = SpellEngine.state(player);
		state.power = 1;
		state.manaRegen = 1;
		RisenEntity.settle(player);
		Seals.free(player);
		if (way == null) {
			return;
		}
		ServerLevel home = server(player).getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(way.dimension)));
		player.stopRiding();
		if (home == null) {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
		} else {
			player.teleportTo(home, way.position.x, way.position.y, way.position.z, Set.of(), way.yaw, 0, true);
		}
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.clearFire();
	}

	private static MinecraftServer server(ServerPlayer player) {
		return player.level().getServer();
	}

	private void end() {
		ALL.remove(this);
		if (place == null) {
			return;
		}
		for (ServerPlayer player : List.copyOf(place.level().players())) {
			if (player.hasAttached(BACK)) {
				home(player);
			} else {
				player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
			}
		}
		if (him != null && !him.isRemoved()) {
			him.discard();
		}
		him = null;
		place.release();
		place = null;
	}

	// ------------------------------------------------------------------ what it's made of

	private boolean build() {
		ServerLevel level = place.level();
		int side = REACH * 2 + 1;
		if (column >= side * side) {
			return true;
		}
		if (column == 0) {
			for (int x = -(REACH >> 4) - 1; x <= REACH >> 4; x++) {
				for (int z = -(REACH >> 4) - 1; z <= REACH >> 4; z++) {
					if (level.getChunkSource().getChunkNow(x, z) == null) {
						return false;
					}
				}
			}
		}
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int i = 0; i < COLUMNS && column < side * side; i++, column++) {
			int x = column % side - REACH, z = column / side - REACH;
			for (int y = FLOOR - 40; y < FLOOR + 60; y++) {
				BlockState state = at(x, y, z);
				if (state != null) {
					level.setBlock(at.set(x, y, z), state, QUIET);
				}
			}
		}
		return column >= side * side;
	}

	private static int hash(int x, int y, int z) {
		int h = x * 374761393 + z * 668265263 + y * 1274126177;
		h = (h ^ h >>> 13) * 1274126177;
		return (h ^ h >>> 16) & 0x7FFFFFFF;
	}

	private static BlockState of(Block block) {
		return block.defaultBlockState();
	}

	/** Null where there's nothing. */
	static BlockState at(int x, int y, int z) {
		double d = Math.hypot(x, z);
		int up = y - FLOOR;
		for (int[] t : TOWERS) {
			double r = Math.hypot(x - t[0], z - t[1]);
			if (r > t[2] + 1.2) {
				continue;
			}
			int top = t[3] - 40 - hash(x / 2, 3, z / 2) % 7, foot = -30 + hash(x / 2, 5, z / 2) % 9 + (int) (r * 1.5);
			if (up < foot || up > top) {
				return null;
			}
			boolean band = Math.floorMod(up, 13) == 0;
			if (r > t[2] + 0.3) {
				return band ? of(Blocks.IRON_BLOCK) : null;
			}
			// White, all the way up, and nowhere to go in.
			return r > t[2] - 1.6 ? of(band ? Blocks.IRON_BLOCK : hash(x, y, z) % 11 == 0 ? Blocks.CALCITE : Blocks.SMOOTH_QUARTZ) : null;
		}
		if (d <= RADIUS + 1.5) {
			double ragged = d + (hash(x / 2, 9, z / 2) % 100) / 60.0;
			int deep = (int) (2 + (1 - d / RADIUS) * 9 + hash(x / 2, 11, z / 2) % 3);
			if (ragged > RADIUS + 1.6 || up < -deep || up > 2) {
				return null;
			}
			if (up >= 0) {
				boolean post = false;
				for (int i = 0; i < 24; i++) {
					double a = Math.PI / 12 * i;
					post |= Math.hypot(x - Math.cos(a) * 25.5, z - Math.sin(a) * 25.5) < 0.72 && hash(i, 13, 0) % 4 != 0 && Math.abs(x) > 6;
				}
				return post ? of(up == 2 ? Blocks.IRON_BLOCK : Blocks.QUARTZ_PILLAR) : null;
			}
			if (up < -1) {
				return of(hash(x, y, z) % 3 == 0 ? Blocks.CALCITE : up < -5 ? Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY) : Blocks.SMOOTH_QUARTZ);
			}
			if (Math.abs(d - 25) < 0.6 || Math.abs(d - 15) < 0.6 || Math.abs(d - 6) < 0.6) {
				return of(Blocks.IRON_BLOCK);
			}
			// Somebody set a star into it, with as many points as there were of them.
			double a = Math.atan2(z, x) + Math.PI / 2, seven = Math.PI * 2 / 7, off = Math.abs(Math.floorMod((long) Math.floor((a / seven + 0.5) * 1000), 1000L) / 1000.0 - 0.5);
			if (d < 15 && off < 0.5 * (1 - d / 15) * 0.9 + 0.02 && d > 1.5) {
				return of(off < 0.05 ? Blocks.IRON_BLOCK : Blocks.POLISHED_DEEPSLATE);
			}
			if (d > 15 && d < 25 && off < 0.035) {
				return of(Blocks.POLISHED_DEEPSLATE);
			}
			return of(d <= 1.5 ? Blocks.SEA_LANTERN : hash(x, 15, z) % 23 == 0 ? Blocks.CALCITE : (x + z & 1) == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE));
		}
		// Down behind you, and up in front, and less of it the further it goes.
		if (Math.abs(x) <= 7 && Math.abs(z) > 24) {
			int along = Math.abs(z) - 25, step = (z < 0 ? along / 2 : -along / 2) - 1;
			boolean gone = hash(x / 3 + 20, 17, z / 3) % 40 < along - 4;
			if (gone || up > step + 2 || up < step - 3 - hash(x / 2, 19, z / 2) % 3) {
				return null;
			}
			if (up > step) {
				return Math.abs(x) == 7 && Math.floorMod(z, 4) == 0 ? of(Blocks.QUARTZ_PILLAR) : null;
			}
			return of(up == step ? Math.abs(x) >= 6 ? Blocks.IRON_BLOCK : Math.floorMod(z, 2) == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.WHITE) : Blocks.CALCITE);
		}
		// Bits of it that haven't decided where to go.
		if (d > 29 && d < 56 && hash(x / 3, y / 2, z / 3) % 160 == 0 && up > -26 && up < 30) {
			return of(hash(x, y, z) % 4 == 0 ? Blocks.IRON_BLOCK : Blocks.SMOOTH_QUARTZ);
		}
		return null;
	}

	// ------------------------------------------------------------------ less and less of it

	/** From now on there's only this much. */
	public void shrink(double to) {
		wanted = Math.min(wanted, to);
		MagusNetworking.effect(place.level(), FxKind.STAIR, null, CENTRE, new Vec3(to, edge, 0), 17);
		MagusSounds.play(place.level(), CENTRE, MagusSounds.FIRST_CRACK, 5, 0.6F);
	}

	private void crumble() {
		if (edge <= wanted) {
			return;
		}
		double to = Math.max(wanted, edge - 0.16);
		ServerLevel level = place.level();
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		int reach = (int) Math.ceil(edge) + 2;
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int x = -reach; x <= reach; x++) {
			for (int z = -reach; z <= reach; z++) {
				double d = Math.hypot(x, z) - (hash(x / 2, 21, z / 2) % 100) / 90.0;
				if (d > to && d <= edge + 1.2) {
					for (int y = FLOOR + 2; y > FLOOR - 15; y--) {
						if (!level.getBlockState(at.set(x, y, z)).isAir()) {
							level.setBlock(at, air, QUIET);
						}
					}
				}
			}
		}
		edge = to;
	}
}
