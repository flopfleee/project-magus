package flopfleee.projectmagus.duel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.Variations;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Where someone was, and how they were, before a 2D match. Saved with the player, so a crash or a lost connection in the
 * middle of a match still ends with them back where they started.
 */
public record ReturnTicket(String dimension, Vec3 position, float yaw, float pitch, String gameMode, float health, int food, float saturation) {
	private static final Codec<ReturnTicket> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("dimension").forGetter(ReturnTicket::dimension),
			Vec3.CODEC.fieldOf("position").forGetter(ReturnTicket::position),
			Codec.FLOAT.fieldOf("yaw").forGetter(ReturnTicket::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(ReturnTicket::pitch),
			Codec.STRING.fieldOf("game_mode").forGetter(ReturnTicket::gameMode),
			Codec.FLOAT.fieldOf("health").forGetter(ReturnTicket::health),
			Codec.INT.fieldOf("food").forGetter(ReturnTicket::food),
			Codec.FLOAT.fieldOf("saturation").forGetter(ReturnTicket::saturation)
	).apply(i, ReturnTicket::new));

	private static final AttachmentType<ReturnTicket> TYPE = AttachmentRegistry.<ReturnTicket>builder()
			.persistent(CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("return_ticket"));

	/** Everything they were carrying and wearing, which stays out of the fight. Saved with them in the same way. */
	private static final AttachmentType<List<ItemStackWithSlot>> POCKETS = AttachmentRegistry.<List<ItemStackWithSlot>>builder()
			.persistent(ItemStackWithSlot.CODEC.listOf()).copyOnDeath().buildAndRegister(ProjectMagus.id("pockets"));

	/** Puts away all they have. Does nothing if it already has been. */
	static void empty(ServerPlayer player) {
		if (player.hasAttached(POCKETS)) {
			return;
		}
		Container inventory = player.getInventory();
		List<ItemStackWithSlot> all = new ArrayList<>();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty()) {
				all.add(new ItemStackWithSlot(slot, stack.copy()));
			}
		}
		// Written down before anything is taken away.
		player.setAttached(POCKETS, List.copyOf(all));
		for (ItemStackWithSlot item : all) {
			inventory.setItem(item.slot(), ItemStack.EMPTY);
		}
	}

	/** Puts it all back where it was. Anything picked up meanwhile is moved over to make room. */
	private static void refill(ServerPlayer player) {
		List<ItemStackWithSlot> all = player.removeAttached(POCKETS);
		if (all == null) {
			return;
		}
		Container inventory = player.getInventory();
		List<ItemStack> extra = new ArrayList<>();
		for (ItemStackWithSlot item : all) {
			if (item.isValidInContainer(inventory.getContainerSize())) {
				ItemStack there = inventory.getItem(item.slot());
				if (!there.isEmpty()) {
					extra.add(there.copy());
				}
				inventory.setItem(item.slot(), item.stack().copy());
			} else {
				extra.add(item.stack().copy());
			}
		}
		for (ItemStack stack : extra) {
			player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
		}
	}

	public static void init() {
	}

	public static boolean has(ServerPlayer player) {
		return player.hasAttached(TYPE);
	}

	/** For tests. */
	public static ReturnTicket peek(ServerPlayer player) {
		return player.getAttached(TYPE);
	}

	/** For tests. */
	public static void restore(ServerPlayer player, ReturnTicket ticket) {
		player.setAttached(TYPE, ticket);
	}

	static void issue(ServerPlayer player) {
		if (!has(player)) { // a rematch keeps the first one
			player.setAttached(TYPE, new ReturnTicket(player.level().dimension().identifier().toString(), player.position(), player.getYRot(), player.getXRot(),
					player.gameMode.getGameModeForPlayer().getName(), player.getHealth(), player.getFoodData().getFoodLevel(), player.getFoodData().getSaturationLevel()));
		}
	}

	static void redeem(ServerPlayer player) {
		ReturnTicket ticket = player.removeAttached(TYPE);
		if (ticket == null) {
			return;
		}
		refill(player);
		Variations.giveBack(player);
		player.setGameMode(GameType.byName(ticket.gameMode, GameType.SURVIVAL));
		ServerLevel home = player.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(ticket.dimension)));
		if (home == null) {
			player.teleport(player.findRespawnPositionAndUseSpawnBlock(true, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
		} else {
			player.teleportTo(home, ticket.position.x, ticket.position.y, ticket.position.z, Set.of(), ticket.yaw, ticket.pitch, true);
		}
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		player.clearFire();
		player.setHealth(Math.max(1, ticket.health));
		player.getFoodData().setFoodLevel(ticket.food);
		player.getFoodData().setSaturation(ticket.saturation);
	}
}
