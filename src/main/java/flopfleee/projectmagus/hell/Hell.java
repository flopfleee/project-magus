package flopfleee.projectmagus.hell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.ArchDukeEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Damnation;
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
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * What happens at 100 corruption. Something takes hold of them, and four seconds later they are in a hell of their own,
 * with the Arch Duke in it. Whoever wins, they end up back where they were taken from, and that hell is thrown away.
 */
public final class Hell {
	/** How long they are dragged for if they don't resist. They can still be killed during it, so it is no way out of a fight. */
	public static final int DRAG = 100;
	/** Past this, there is only an arm left above the ground. */
	public static final int UNDER = 58;
	/** What one kick wins back, and how much anybody can win back altogether. Nobody has ever won. */
	private static final float KICK = 3.5F;
	private static final float FIGHT = 70;
	/** How long it takes to come back up, having lost. */
	public static final int SINKING = 64;
	private static final int RISING = 50;
	/** How much is built each tick. All of it takes about a third of the way down. */
	private static final int COLUMNS = 160;
	/** If a slow server still hasn't finished by then, it is made to. */
	private static final int PATIENCE = 200;
	private static final int SETTLE = 40;

	public enum Stage {
		DRAGGED, FIGHTING, LOST, WON
	}

	/** Where they were. Saved with them, so that a crash can't strand anybody, and so that leaving doesn't get them out of it. */
	private record Sentence(String dimension, Vec3 position, float yaw, float pitch) {
		private static final Codec<Sentence> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("dimension").forGetter(Sentence::dimension),
				Vec3.CODEC.fieldOf("position").forGetter(Sentence::position),
				Codec.FLOAT.fieldOf("yaw").forGetter(Sentence::yaw),
				Codec.FLOAT.fieldOf("pitch").forGetter(Sentence::pitch)
		).apply(i, Sentence::new));
	}

	private static final AttachmentType<Sentence> SENTENCE = AttachmentRegistry.<Sentence>builder().persistent(Sentence.CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("sentence"));

	private static final Map<UUID, Hell> ALL = new LinkedHashMap<>();
	private static boolean stopping;

	private final MinecraftServer server;
	private final UUID whose;
	private final PrivateLevel place;
	private final HellArena arena;
	private ArchDukeEntity duke;
	private Stage stage = Stage.DRAGGED;
	private int ticks;
	/** How far down they are, out of {@link #DRAG}. */
	private float pulled;
	private float fight = FIGHT;
	private Input pressed = Input.EMPTY;

	private Hell(MinecraftServer server, UUID whose) {
		this.server = server;
		this.whose = whose;
		this.place = PrivateLevel.open(server, PrivateLevel.Kind.HELL);
		this.arena = new HellArena(place.level());
	}

	public static void init() {
		PrivateLevel.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (Hell hell : List.copyOf(ALL.values())) {
				hell.tick();
			}
			PrivateLevel.tick();
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				// Anybody who left in the middle of it, once their own game says it is ready for more.
				if (player.hasAttached(SENTENCE) && of(player) == null && player.isAlive() && player.connection.hasClientLoaded()) {
					resume(player);
				}
			}
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			stopping = false;
			PrivateLevel.sweep(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			stopping = true;
			for (Hell hell : List.copyOf(ALL.values())) {
				ServerPlayer player = hell.player();
				if (player != null && player.level() == hell.place.level()) {
					home(player); // they keep the sentence, and will be back
				}
				ALL.remove(hell.whose);
				hell.place.release();
			}
			PrivateLevel.closeAllNow();
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			Hell hell = entity instanceof ServerPlayer player ? of(player) : null;
			if (hell == null || hell.stage == Stage.DRAGGED) {
				return true;
			}
			hell.lose();
			return false; // nobody gets to be dead down here
		});
		// It isn't theirs to dig up.
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, block) -> !PrivateLevel.is(level));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> PrivateLevel.is(level) && player.getItemInHand(hand).getItem() instanceof BlockItem ? InteractionResult.FAIL : InteractionResult.PASS);
		UseItemCallback.EVENT.register((player, level, hand) -> PrivateLevel.is(level) && player.getItemInHand(hand).getItem() instanceof BucketItem ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	// ------------------------------------------------------------------ asking

	public static Hell of(ServerPlayer player) {
		return ALL.get(player.getUUID());
	}

	/** How many there are at the moment, and how many more are still being taken apart. */
	public static int open() {
		return ALL.size() + PrivateLevel.closing();
	}

	public Stage stage() {
		return stage;
	}

	public ServerLevel level() {
		return place.level();
	}

	public HellArena arena() {
		return arena;
	}

	public ArchDukeEntity duke() {
		return duke;
	}

	private ServerPlayer player() {
		return server.getPlayerList().getPlayer(whose);
	}

	// ------------------------------------------------------------------ going

	/** Something has come for them. @return false if it can't have them just now */
	public static boolean claim(ServerPlayer player) {
		if (of(player) != null || !player.isAlive() || player.isSpectator() || PrivateLevel.is(player.level()) || SpellEngine.state(player).inArena || player.level().getServer() == null) {
			return false;
		}
		try {
			ALL.put(player.getUUID(), new Hell(player.level().getServer(), player.getUUID()));
		} catch (RuntimeException e) {
			ProjectMagus.LOGGER.error("Could not open a hell for {}", player.getPlainTextName(), e);
			return false;
		}
		remember(player);
		player.stopRiding();
		MagusNetworking.effect(player.level(), FxKind.HELL, player, player.position(), new Vec3(DRAG, 0, 0), 11);
		MagusSounds.play(player.level(), player.position(), MagusSounds.HELL_DRAG, 2.4F, 1);
		MagusSounds.play(player.level(), player.position(), MagusSounds.DEMON_SHRIEK, 1.8F, 1);
		MagusNetworking.animate(player, "dragged");
		say(player, "dragged");
		return true;
	}

	private static void say(ServerPlayer player, String line) {
		player.sendOverlayMessage(Component.translatable("message.projectmagus.hell." + line).withStyle(ChatFormatting.DARK_RED));
	}

	private static void remember(ServerPlayer player) {
		player.setAttached(SENTENCE, new Sentence(player.level().dimension().identifier().toString(), player.position(), player.getYRot(), player.getXRot()));
	}

	/** They were in the middle of this when they left. */
	private static void resume(ServerPlayer player) {
		home(player);
		if (!claim(player)) {
			player.removeAttached(SENTENCE);
		}
	}

	/** Puts them back where they were. */
	private static void home(ServerPlayer player) {
		Sentence was = player.getAttached(SENTENCE);
		ServerLevel home = was == null ? null : player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(was.dimension)));
		player.stopRiding();
		if (home == null) {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
		} else {
			Vec3 to = was.position;
			for (int i = 0; i < 12 && !home.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(to)); i++) {
				to = new Vec3(to.x, Math.floor(to.y) + 1, to.z); // somebody has been building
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
			end(); // they have left the game. What they are owed is saved with them
			return;
		}
		ticks++;
		CasterState state = SpellEngine.state(player);
		switch (stage) {
			case DRAGGED -> {
				boolean built = arena.ready() && arena.build(COLUMNS);
				if (!player.isAlive()) {
					// Somebody else got to them first.
					player.removeAttached(SENTENCE);
					Damnation.sate(player);
					end();
					return;
				}
				if (state.casting != null) {
					SpellEngine.interrupt(state, 0);
				}
				SpellEngine.setRooted(player, 4);
				struggle(player);
				if (pulled >= DRAG && (built || ticks >= DRAG + PATIENCE)) {
					arrive(player, state);
				}
			}
			case FIGHTING -> {
				keep(player);
				if (duke == null || duke.isRemoved() || !duke.isAlive()) {
					win();
				}
			}
			case LOST -> {
				state.invulnerable = Math.max(state.invulnerable, 4);
				SpellEngine.impulse(player, new Vec3(0, 0.02 + 0.006 * ticks, 0));
				player.resetFallDistance();
				if (ticks >= SINKING) {
					leave(player);
					Damnation.forsake(player);
					player.setHealth(Math.min(player.getMaxHealth(), 10));
					MagusNetworking.effect(player.level(), FxKind.HELL, player, player.position(), Vec3.ZERO, 8);
					MagusSounds.play(player.level(), player.position(), MagusSounds.SOULS_FREE, 1.6F, 1);
					player.sendSystemMessage(Component.translatable("message.projectmagus.hell.lost").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
				}
			}
			case WON -> {
				state.invulnerable = Math.max(state.invulnerable, 4);
				if (ticks >= RISING) {
					leave(player);
					Damnation.master(player);
					player.setHealth(player.getMaxHealth());
					MagusNetworking.effect(player.level(), FxKind.HELL, player, player.position(), Vec3.ZERO, 12);
					MagusSounds.play(player.level(), player.position(), MagusSounds.DUKE_HEART, 2, 0.8F);
					player.sendSystemMessage(Component.translatable("message.projectmagus.hell.won").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
					flopfleee.projectmagus.lore.Pages.award(player, flopfleee.projectmagus.lore.Pages.From.HELL);
				}
			}
		}
	}

	/** Every key they press to get away is a kick at whoever has hold of them. It only ever buys time. */
	private void struggle(ServerPlayer player) {
		float before = pulled;
		pulled++;
		Input now = player.getLastClientInput();
		boolean kicked = now.forward() && !pressed.forward() || now.backward() && !pressed.backward() || now.left() && !pressed.left() || now.right() && !pressed.right() || now.jump() && !pressed.jump() || now.shift() && !pressed.shift();
		pressed = now;
		if (kicked) {
			kick(player);
		}
		if (before < UNDER && pulled >= UNDER) {
			MagusNetworking.animate(player, "dragged_under");
		}
	}

	/** One kick. @return whether it got them anywhere */
	public boolean kick(ServerPlayer player) {
		if (stage != Stage.DRAGGED || fight <= 0 || pulled < 16 || pulled >= UNDER) {
			return false;
		}
		float won = Math.min(KICK, Math.min(fight, pulled - 14));
		fight -= won;
		pulled -= won;
		MagusNetworking.effect(player.level(), FxKind.HELL, player, player.position(), new Vec3(pulled, 0, 0), 14);
		if (player.getRandom().nextInt(3) == 0) {
			MagusSounds.play(player.level(), player.position(), MagusSounds.DEMON_SHRIEK, 1.1F, 0.85F + player.getRandom().nextFloat() * 0.4F);
		}
		return true;
	}

	private void arrive(ServerPlayer player, CasterState state) {
		arena.finish();
		remember(player); // in case they were carried off somewhere on the way
		ServerLevel level = level();
		duke = MagusEntities.ARCH_DUKE.create(level, EntitySpawnReason.TRIGGERED);
		duke.receive(this, player);
		level.addFreshEntity(duke);
		duke.raiseTotems();
		player.stopRiding();
		player.teleportTo(level, HellArena.ARRIVAL.x, HellArena.ARRIVAL.y, HellArena.ARRIVAL.z, Set.of(), 180, -6, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.clearFire();
		SpellEngine.setRooted(player, 0);
		state.invulnerable = Math.max(state.invulnerable, SETTLE);
		state.mana = state.maxMana;
		state.dirty = true;
		player.setHealth(player.getMaxHealth());
		stage = Stage.FIGHTING;
		ticks = 0;
	}

	/** One guest at a time, and they don't get to leave. */
	private void keep(ServerPlayer player) {
		for (ServerPlayer other : List.copyOf(level().players())) {
			if (other != player && !other.isSpectator()) {
				other.teleport(other.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
			}
		}
		boolean away = player.level() != level();
		if (away || player.getY() < HellArena.LOST && !player.isSpectator()) {
			Vec3 to = away ? HellArena.CENTRE : HellArena.safe(player.position(), arena.broken());
			player.teleportTo(level(), to.x, to.y + 0.1, to.z, Set.of(), player.getYRot(), player.getXRot(), true);
			SpellEngine.impulse(player, Vec3.ZERO);
			player.resetFallDistance();
			player.clearFire();
			if (!away) {
				MagusNetworking.effect(level(), FxKind.HELL, player, to, Vec3.ZERO, 7);
				if (duke != null && SpellEngine.strike(duke, player, duke, "sea_of_fire", 5, Vec3.ZERO)) {
					SpellEngine.state(player).invulnerable = 20;
				}
			}
		}
	}

	/** The power has been torn out of him. */
	public void win() {
		if (stage == Stage.FIGHTING) {
			stage = Stage.WON;
			ticks = 0;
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
		player.removeAllEffects();
		player.clearFire();
		if (duke != null) {
			duke.gloat();
		}
		MagusNetworking.effect(level(), FxKind.HELL, player, player.position(), new Vec3(SINKING, 0, 0), 13);
		MagusSounds.play(level(), player.position(), MagusSounds.SOULS_FREE, 2, 0.8F);
		say(player, "dying");
	}

	private void leave(ServerPlayer player) {
		home(player);
		player.removeAttached(SENTENCE);
		end();
	}

	/** Lets somebody off, with nothing gained or lost. */
	public static boolean release(ServerPlayer player) {
		Hell hell = of(player);
		if (hell == null) {
			return false;
		}
		if (player.level() == hell.level()) {
			home(player);
		}
		player.removeAttached(SENTENCE);
		hell.end();
		return true;
	}

	/** Somebody has pulled them out of it. What was coming for them will have to wait. @return whether there was anything to pull them out of */
	public static boolean rescue(ServerPlayer player) {
		Hell hell = of(player);
		if (hell == null || hell.stage != Stage.DRAGGED) {
			return false;
		}
		player.removeAttached(SENTENCE);
		SpellEngine.setRooted(player, 0);
		MagusNetworking.animate(player, "");
		Damnation.sate(player);
		MagusNetworking.effect(player.level(), FxKind.HELL, player, player.position(), Vec3.ZERO, 15);
		MagusSounds.play(player.level(), player.position(), MagusSounds.DEMON_SHRIEK, 2, 0.8F);
		say(player, "rescued");
		hell.end();
		return true;
	}

	private void end() {
		ALL.remove(whose);
		// Anybody still watching has to go somewhere.
		for (ServerPlayer other : new ArrayList<>(level().players())) {
			if (!other.getUUID().equals(whose)) {
				other.teleport(other.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING));
			}
		}
		duke = null;
		place.release();
	}

	/** For tests: whoever this is, as far as the fight goes, is who it is against. */
	public static boolean isHome(LivingEntity entity) {
		return PrivateLevel.is(entity.level());
	}
}
