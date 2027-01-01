package flopfleee.projectmagus.heaven;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.MichaelEntity;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.hell.PrivateLevel;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * An audience. Nobody is dragged to the Silver City: at a hundred Grace they are asked, and they go when they are ready.
 * It is theirs alone, made when they set off and thrown away when they leave, like hell is.
 */
public final class Heaven {
	/** How long the way up takes. */
	public static final int RISE = 90;
	/** What losing leaves them with. */
	public static final int HUMBLED = 50;
	private static final int LEAVING = 60;
	private static final int COLUMNS = 420;
	private static final int PATIENCE = 300;
	private static final int SETTLE = 40;

	public enum Stage {
		RISING, FIGHTING, LOST, WON
	}

	/** Where they were, and whether he had begun on them, in which case leaving is losing. */
	private record Audience(String dimension, Vec3 position, float yaw, float pitch, boolean begun) {
		private static final Codec<Audience> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("dimension").forGetter(Audience::dimension),
				Vec3.CODEC.fieldOf("position").forGetter(Audience::position),
				Codec.FLOAT.fieldOf("yaw").forGetter(Audience::yaw),
				Codec.FLOAT.fieldOf("pitch").forGetter(Audience::pitch),
				Codec.BOOL.fieldOf("begun").forGetter(Audience::begun)
		).apply(i, Audience::new));
	}

	private static final AttachmentType<Audience> AUDIENCE = AttachmentRegistry.<Audience>builder().persistent(Audience.CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("audience"));
	private static final Map<UUID, Heaven> ALL = new LinkedHashMap<>();

	private final MinecraftServer server;
	private final UUID whose;
	private final PrivateLevel place;
	private final SilverCity city;
	private MichaelEntity michael;
	private Stage stage = Stage.RISING;
	private int ticks;
	private Vec3 from = Vec3.ZERO;

	private Heaven(MinecraftServer server, UUID whose) {
		this.server = server;
		this.whose = whose;
		this.place = PrivateLevel.open(server, PrivateLevel.Kind.HEAVEN);
		this.city = new SilverCity(place.level());
	}

	/** Call before {@link Hell#init}, which is what closes them all when the server stops. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Heaven heaven : List.copyOf(ALL.values())) {
				heaven.tick();
			}
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				if (player.hasAttached(AUDIENCE) && of(player) == null && player.isAlive() && player.connection.hasClientLoaded()) {
					boolean walkedOut = player.getAttached(AUDIENCE).begun;
					home(player);
					player.removeAttached(AUDIENCE);
					if (walkedOut) {
						fall(player);
					humbled(player, "walked_out");
					}
				}
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (Heaven heaven : List.copyOf(ALL.values())) {
				ServerPlayer player = heaven.player();
				if (player != null) {
					if (player.level() == heaven.level()) {
						home(player);
					}
					// Somebody else turning a server off isn't their doing. Closing their own world half way through is.
					if (server.isDedicatedServer() || !player.hasAttached(AUDIENCE) || !player.getAttached(AUDIENCE).begun) {
						player.removeAttached(AUDIENCE);
					}
				}
				ALL.remove(heaven.whose);
				heaven.place.release();
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			Heaven heaven = entity instanceof ServerPlayer player ? of(player) : null;
			if (heaven == null || heaven.stage == Stage.RISING) {
				return true;
			}
			heaven.lose();
			return false;
		});
	}

	// ------------------------------------------------------------------ asking

	public static Heaven of(ServerPlayer player) {
		return ALL.get(player.getUUID());
	}

	public static int open() {
		return ALL.size();
	}

	public Stage stage() {
		return stage;
	}

	public ServerLevel level() {
		return place.level();
	}

	public SilverCity city() {
		return city;
	}

	public MichaelEntity michael() {
		return michael;
	}

	private ServerPlayer player() {
		return server.getPlayerList().getPlayer(whose);
	}

	/** Why they can't go now, or null. */
	public static String refuses(ServerPlayer player) {
		if (Grace.of(player).grace() < Grace.FULL) {
			return "grace";
		}
		if (Grace.of(player).blessed()) {
			return "blessed";
		}
		return of(player) != null || Hell.of(player) != null || PrivateLevel.is(player.level()) || SpellEngine.state(player).inArena ? "busy" : null;
	}

	// ------------------------------------------------------------------ going

	/** They have said that they are ready. */
	public static boolean ascend(ServerPlayer player) {
		if (of(player) != null || Hell.of(player) != null || !player.isAlive() || player.isSpectator() || PrivateLevel.is(player.level()) || SpellEngine.state(player).inArena) {
			return false;
		}
		Heaven heaven;
		try {
			heaven = new Heaven(player.level().getServer(), player.getUUID());
		} catch (RuntimeException e) {
			ProjectMagus.LOGGER.error("Could not open the Silver City for {}", player.getPlainTextName(), e);
			return false;
		}
		ALL.put(player.getUUID(), heaven);
		heaven.from = player.position();
		remember(player, false);
		player.stopRiding();
		MagusNetworking.effect(player.level(), FxKind.HOLY, player, player.position(), new Vec3(RISE, 0, 0), 8);
		MagusSounds.play(player.level(), player.position(), MagusSounds.HEAVEN_CALL, 3, 1);
		MagusNetworking.animate(player, "ascend");
		return true;
	}

	private static void remember(ServerPlayer player, boolean begun) {
		Audience was = player.getAttached(AUDIENCE);
		player.setAttached(AUDIENCE, begun && was != null ? new Audience(was.dimension, was.position, was.yaw, was.pitch, true)
				: new Audience(player.level().dimension().identifier().toString(), player.position(), player.getYRot(), player.getXRot(), begun));
	}

	private static void home(ServerPlayer player) {
		Audience was = player.getAttached(AUDIENCE);
		ServerLevel home = was == null ? null : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(was.dimension)));
		player.stopRiding();
		if (home == null) {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
		} else {
			Vec3 to = was.position;
			for (int i = 0; i < 12 && !home.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(to)); i++) {
				to = new Vec3(to.x, Math.floor(to.y) + 1, to.z);
			}
			player.teleportTo(home, to.x, to.y, to.z, Set.of(), was.yaw, was.pitch, true);
		}
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.clearFire();
	}

	// ------------------------------------------------------------------ while it lasts

	private void tick() {
		ServerPlayer player = player();
		if (player == null) {
			end();
			return;
		}
		ticks++;
		CasterState state = SpellEngine.state(player);
		state.invulnerable = stage == Stage.FIGHTING ? state.invulnerable : Math.max(state.invulnerable, 4);
		switch (stage) {
			case RISING -> {
				boolean built = city.ready() && city.build(COLUMNS);
				if (!player.isAlive()) {
					player.removeAttached(AUDIENCE);
					end();
					return;
				}
				if (state.casting != null) {
					SpellEngine.interrupt(state, 0);
				}
				if (ticks <= RISE) {
					float t = (float) ticks / RISE;
					Vec3 to = from.add(0, 7 * t * t, 0);
					SpellEngine.impulse(player, to.subtract(player.position()).scale(0.5));
				} else {
					SpellEngine.impulse(player, Vec3.ZERO);
				}
				player.resetFallDistance();
				if (ticks >= RISE && (built || ticks >= RISE + PATIENCE)) {
					arrive(player, state);
				}
			}
			case FIGHTING -> {
				keep(player);
				if (michael == null || michael.isRemoved()) {
					win();
				}
			}
			case LOST -> {
				SpellEngine.impulse(player, new Vec3(0, -0.02 - 0.012 * ticks, 0));
				player.resetFallDistance();
				if (ticks >= LEAVING) {
					home(player);
					player.removeAttached(AUDIENCE);
					end();
					player.setHealth(Math.min(player.getMaxHealth(), 10));
					humbled(player, "lost");
				}
			}
			case WON -> {
				if (ticks >= LEAVING) {
					home(player);
					player.removeAttached(AUDIENCE);
					end();
					player.setHealth(player.getMaxHealth());
					MagusNetworking.effect(player.level(), FxKind.HOLY, player, player.position(), Vec3.ZERO, 9);
					MagusSounds.play(player.level(), player.position(), MagusSounds.VOW_SWORN, 3, 0.8F);
					player.sendSystemMessage(Component.translatable("message.projectmagus.heaven.won").withColor(0xFFF2C0));
					flopfleee.projectmagus.lore.Pages.award(player, flopfleee.projectmagus.lore.Pages.From.HEAVEN);
				}
			}
		}
	}

	private static void fall(ServerPlayer player) {
		Grace now = Grace.of(player);
		Grace.set(player, now.at(Math.min(now.grace(), HUMBLED)));
	}

	/** It has been decided, so leaving now changes nothing. */
	private static void decided(ServerPlayer player) {
		Audience was = player.getAttached(AUDIENCE);
		if (was != null) {
			player.setAttached(AUDIENCE, new Audience(was.dimension, was.position, was.yaw, was.pitch, false));
		}
	}

	private static void humbled(ServerPlayer player, String how) {
		MagusNetworking.effect(player.level(), FxKind.HOLY, player, player.position(), Vec3.ZERO, 3);
		player.sendSystemMessage(Component.translatable("message.projectmagus.heaven." + how).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
	}

	private void arrive(ServerPlayer player, CasterState state) {
		city.finish();
		remember(player, true);
		ServerLevel level = level();
		michael = MagusEntities.MICHAEL.create(level, EntitySpawnReason.TRIGGERED);
		michael.receive(this, player);
		level.addFreshEntity(michael);
		player.stopRiding();
		player.teleportTo(level, SilverCity.ARRIVAL.x, SilverCity.ARRIVAL.y, SilverCity.ARRIVAL.z, Set.of(), 180, 0, true);
		MagusNetworking.animate(player, "");
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.clearFire();
		state.invulnerable = Math.max(state.invulnerable, SETTLE);
		state.mana = state.maxMana;
		state.dirty = true;
		player.setHealth(player.getMaxHealth());
		stage = Stage.FIGHTING;
		ticks = 0;
	}

	/** One guest at a time. Anybody who goes over the edge is put back, and it hurts. */
	private void keep(ServerPlayer player) {
		for (ServerPlayer other : List.copyOf(level().players())) {
			if (other != player && !other.isSpectator()) {
				other.teleport(other.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
			}
		}
		boolean away = player.level() != level();
		if (away || player.getY() < SilverCity.LOST && !player.isSpectator()) {
			Vec3 to = away ? SilverCity.CENTRE : SilverCity.safe(player.position(), city.edge());
			player.teleportTo(level(), to.x, to.y + 0.1, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
			SpellEngine.impulse(player, Vec3.ZERO);
			player.resetFallDistance();
			if (!away) {
				MagusNetworking.effect(level(), FxKind.HOLY, player, to, Vec3.ZERO, 3);
				if (michael != null && SpellEngine.strike(michael, player, michael, "fall_from_grace", 5, Vec3.ZERO)) {
					SpellEngine.state(player).invulnerable = 20;
				}
			}
		}
	}

	/** They have broken a vow in front of him, and he takes strength from it. */
	public static void broke(ServerPlayer player) {
		Heaven heaven = of(player);
		if (heaven != null && heaven.stage == Stage.FIGHTING && heaven.michael != null) {
			heaven.michael.witnessed();
		}
	}

	/** He has given them what they came for. */
	public void win() {
		ServerPlayer player = player();
		if (stage == Stage.FIGHTING && player != null) {
			stage = Stage.WON;
			ticks = 0;
			Grace.bless(player);
			decided(player);
		}
	}

	private void lose() {
		ServerPlayer player = player();
		player.setHealth(1);
		if (stage != Stage.FIGHTING) {
			return;
		}
		stage = Stage.LOST;
		ticks = 0;
		fall(player);
		decided(player);
		player.removeAllEffects();
		player.clearFire();
		if (michael != null) {
			michael.dismiss();
		}
		MagusNetworking.effect(level(), FxKind.HOLY, player, player.position(), Vec3.ZERO, 10);
		MagusSounds.play(level(), player.position(), MagusSounds.VOW_BREAK, 2, 0.8F);
	}

	/** Lets somebody off, with nothing gained or lost. */
	public static boolean release(ServerPlayer player) {
		Heaven heaven = of(player);
		if (heaven == null) {
			return false;
		}
		if (player.level() == heaven.level()) {
			home(player);
		}
		player.removeAttached(AUDIENCE);
		heaven.end();
		return true;
	}

	private void end() {
		ALL.remove(whose);
		for (ServerPlayer other : new ArrayList<>(level().players())) {
			if (!other.getUUID().equals(whose)) {
				other.teleport(other.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
			}
		}
		if (michael != null && !michael.isRemoved()) {
			michael.discard();
		}
		michael = null;
		place.release();
	}
}
