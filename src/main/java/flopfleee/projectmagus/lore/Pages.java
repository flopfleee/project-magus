package flopfleee.projectmagus.lore;

import com.mojang.serialization.Codec;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * What somebody tore out of the Grimoire, and what has been left lying about in the Kiln. They turn up in any order, and
 * nobody ever explains them. Finding one puts it back in the book.
 */
public final class Pages {
	public enum From {
		/** In the front of the book already. */
		COVER,
		/** In old chests, anywhere. */
		WORLD,
		/** In the Kiln. */
		KILN,
		/** Only ever from one person each. */
		HELL, HEAVEN, DARK,
		/** In the Gloaming. */
		GLOAM,
		/** What she was going to say. */
		DREAM,
		/** In the Crossing. */
		ROAD,
		/** Under the counter of a stall that is always shut. */
		STALL,
		/** What he had written down. */
		LEDGER,
		/** In the Long Hour. */
		STILL,
		/** Inside the great clock. */
		CLOCK,
		/** What he was holding on to. */
		KING,
		/** On the stair. */
		STAIR
	}

	/** In the order that they go in the book. The names and the words are in the language file, by number. */
	private static final From[] ALL = {
			From.COVER, From.WORLD, From.WORLD, From.WORLD, From.KILN, From.WORLD, From.WORLD, From.KILN, From.WORLD, From.WORLD,
			From.WORLD, From.KILN, From.WORLD, From.KILN, From.WORLD, From.KILN, From.WORLD, From.HELL, From.HEAVEN, From.DARK,
			From.KILN, From.KILN, From.KILN, From.KILN, From.KILN, From.KILN, From.KILN, From.KILN,
			From.GLOAM, From.GLOAM, From.GLOAM, From.GLOAM, From.GLOAM, From.GLOAM, From.GLOAM, From.GLOAM, From.GLOAM, From.DREAM,
			From.ROAD, From.ROAD, From.ROAD, From.ROAD, From.ROAD, From.ROAD, From.ROAD, From.ROAD, From.ROAD, From.STALL, From.LEDGER,
			From.STILL, From.STILL, From.STILL, From.STILL, From.STILL, From.STILL, From.STILL, From.STILL, From.CLOCK, From.KING, From.STAIR, From.STAIR};
	public static final int COUNT = ALL.length;
	private static final AttachmentType<List<Integer>> FOUND = AttachmentRegistry.<List<Integer>>builder().persistent(Codec.INT.listOf()).copyOnDeath()
			.syncWith(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).cast(), AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("pages"));

	private Pages() {
	}

	public static void init() {
	}

	/** Which ones they have, counting from one, oldest first. */
	public static List<Integer> of(Player player) {
		return player.getAttachedOrElse(FOUND, List.of());
	}

	public static From from(int page) {
		return ALL[page - 1];
	}

	public static Component title(int page) {
		return Component.translatable("page.projectmagus." + page);
	}

	public static Component text(int page) {
		return Component.translatable("page.projectmagus." + page + ".text");
	}

	/** @return whether they didn't already have it */
	public static boolean give(ServerPlayer player, int page, boolean open) {
		List<Integer> have = of(player);
		if (have.contains(page)) {
			return false;
		}
		List<Integer> now = new ArrayList<>(have);
		now.add(page);
		player.setAttached(FOUND, List.copyOf(now));
		MagusSounds.play(player.level(), player.position(), MagusSounds.LEARN, 0.8F, 1.3F);
		player.sendSystemMessage(Component.translatable("message.projectmagus.page", title(page), now.size(), COUNT).withColor(0xE8D2A0));
		if (open) {
			MagusNetworking.send(player, new MagusNetworking.OpenPage(page));
		}
		return true;
	}

	/** One of the ones that they haven't got, from wherever it was found. @return which, or 0 if there are none left */
	public static int next(ServerPlayer player, From from) {
		List<Integer> left = new ArrayList<>();
		for (int page = 1; page <= COUNT; page++) {
			if (from(page) == from && !of(player).contains(page)) {
				left.add(page);
			}
		}
		return left.isEmpty() ? 0 : left.get(player.getRandom().nextInt(left.size()));
	}

	/** For whoever has just beaten somebody who was keeping one. */
	public static void award(ServerPlayer player, From from) {
		int page = next(player, from);
		if (page > 0) {
			give(player, page, false);
		}
	}
}
