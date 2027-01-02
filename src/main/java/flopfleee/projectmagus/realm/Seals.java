package flopfleee.projectmagus.realm;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Spell slots that somebody has taken off somebody else, for a while. What was in them is still there. It just isn't theirs. */
public final class Seals {
	public static final int SLOTS = 8;
	private static final AttachmentType<Integer> SHUT = AttachmentRegistry.<Integer>builder().syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("sealed_slots"));
	private static final Map<UUID, int[]> LEFT = new HashMap<>();

	private Seals() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LEFT.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (var it = LEFT.entrySet().iterator(); it.hasNext(); ) {
				var entry = it.next();
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player == null || !player.isAlive()) {
					it.remove();
					if (player != null) {
						player.removeAttached(SHUT);
					}
					continue;
				}
				int mask = 0;
				for (int i = 0; i < SLOTS; i++) {
					if (entry.getValue()[i] > 0 && --entry.getValue()[i] > 0) {
						mask |= 1 << i;
					}
				}
				if (mask == 0) {
					it.remove();
					player.removeAttached(SHUT);
				} else if (mask != mask(player)) {
					player.setAttached(SHUT, mask);
				}
			}
		});
	}

	public static int mask(Player player) {
		return player.getAttachedOrElse(SHUT, 0);
	}

	public static boolean shut(Player player, int slot) {
		return slot >= 0 && slot < SLOTS && (mask(player) >> slot & 1) != 0;
	}

	public static int count(Player player) {
		return Integer.bitCount(mask(player));
	}

	/** Takes one of the ones that they have something in. Always leaves them two. @return which, or -1 if there was nothing to take */
	public static int take(ServerPlayer player, int ticks) {
		var book = flopfleee.projectmagus.magic.Spellbook.of(player);
		java.util.List<Integer> open = new java.util.ArrayList<>();
		for (int i = 0; i < SLOTS; i++) {
			if (book.inSlot(i) != null && !shut(player, i)) {
				open.add(i);
			}
		}
		if (open.size() <= 2) {
			return -1;
		}
		int slot = open.get(player.getRandom().nextInt(open.size()));
		LEFT.computeIfAbsent(player.getUUID(), id -> new int[SLOTS])[slot] = ticks;
		player.setAttached(SHUT, mask(player) | 1 << slot);
		MagusSounds.play(player.level(), player.position(), MagusSounds.SEAL_SLAM, 1, 1);
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.sealed", book.inSlot(slot).title()).withColor(0xFF7060));
		return slot;
	}

	/** Every last one of them. */
	public static void all(ServerPlayer player, int ticks) {
		java.util.Arrays.fill(LEFT.computeIfAbsent(player.getUUID(), id -> new int[SLOTS]), ticks);
		player.setAttached(SHUT, (1 << SLOTS) - 1);
	}

	/** Everything back. */
	public static boolean free(ServerPlayer player) {
		LEFT.remove(player.getUUID());
		return player.removeAttached(SHUT) != null;
	}
}
