package flopfleee.projectmagus.crossing;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.Stallkeeper;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.realm.Realms;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** Higher or Lower. It was hers. She used to let people win, and they never noticed, and it was how she paid for things. */
public final class CardGame {
	public static final int STAKE = 0, HIGHER = 1, LOWER = 2, TAKE = 3, LEAVE = 4;
	/** What the table is doing. */
	public static final int WAITING = 0, PLAYING = 1, LOST = 2, TOOK = 3, WON = 4;
	/** As many in a row as there are, before he runs out of money. */
	public static final int ROUNDS = 5;
	public static final int[] STAKES = {2, 5, 10};

	private static final class Table {
		int card, last, pot, round, state;
		Stallkeeper dealer;
	}

	private static final Map<UUID, Table> TABLES = new HashMap<>();
	/** For tests: the cards to come, in order. */
	public static java.util.Deque<Integer> fixed;

	private CardGame() {
	}

	static void clear() {
		TABLES.clear();
	}

	private static int deal(RandomSource random) {
		return fixed != null && !fixed.isEmpty() ? fixed.poll() : 1 + random.nextInt(13);
	}

	public static void sit(ServerPlayer player, Stallkeeper dealer) {
		Table table = TABLES.computeIfAbsent(player.getUUID(), id -> new Table());
		table.dealer = dealer;
		if (table.state != PLAYING) {
			table.state = WAITING;
			table.pot = table.round = table.last = 0;
			table.card = 0;
			dealer.say(player, "gambler." + player.getRandom().nextInt(3));
		}
		tell(player, table);
	}

	/** What it's worth after so many right. */
	public static int worth(int stake, int round) {
		return (int) Math.ceil(stake * Math.pow(1.5, round));
	}

	private static void tell(ServerPlayer player, Table table) {
		MagusNetworking.send(player, new MagusNetworking.Cards(table.state, table.card, table.last, table.pot, table.round));
	}

	public static void act(ServerPlayer player, int what, int stake) {
		Table table = TABLES.get(player.getUUID());
		if (table == null || table.dealer == null || table.dealer.isRemoved() || table.dealer.distanceTo(player) > 9) {
			TABLES.remove(player.getUUID());
			return;
		}
		switch (what) {
			case STAKE -> {
				if (table.state == PLAYING || stake < 0 || stake >= STAKES.length) {
					return;
				}
				int put = STAKES[stake];
				if (player.getInventory().countItem(MagusItems.PENNY) < put) {
					player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("hint.projectmagus.cards.broke").withColor(0xFF9070));
					return;
				}
				Realms.take(player, MagusItems.PENNY, put);
				table.state = PLAYING;
				table.pot = put;
				table.round = 0;
				table.last = 0;
				table.card = deal(player.getRandom());
				MagusSounds.play(player.level(), player.position(), MagusSounds.CARD_FLIP, 1, 1);
			}
			case HIGHER, LOWER -> {
				if (table.state != PLAYING) {
					return;
				}
				table.last = table.card;
				do {
					table.card = deal(player.getRandom());
				} while (table.card == table.last); // he puts it back, and has another go
				MagusSounds.play(player.level(), player.position(), MagusSounds.CARD_FLIP, 1, 1.1F);
				if (table.card > table.last == (what == HIGHER)) {
					table.round++;
					table.pot = (int) Math.ceil(table.pot * 1.5);
					if (table.round >= ROUNDS) {
						pay(player, table, WON);
						if (Crossing.lacks(player, Crossing.COIN) && player.getInventory().countItem(MagusItems.LUCKY_PENNY) == 0) {
							Realms.give(player, new ItemStack(MagusItems.LUCKY_PENNY));
							table.dealer.say(player, "gambler.beaten");
						}
					}
				} else {
					table.state = LOST;
					table.pot = 0;
				}
			}
			case TAKE -> {
				if (table.state == PLAYING && table.round > 0) {
					// Three right is enough for him to start looking at the coins.
					if (table.round >= 3 && Crossing.lacks(player, Crossing.COIN) && player.getInventory().countItem(MagusItems.LUCKY_PENNY) == 0) {
						Realms.give(player, new ItemStack(MagusItems.LUCKY_PENNY));
						table.dealer.say(player, "gambler.beaten");
					}
					pay(player, table, TOOK);
				}
			}
			default -> {
				if (table.state == PLAYING && table.round > 0) {
					pay(player, table, TOOK);
				}
				TABLES.remove(player.getUUID());
				return;
			}
		}
		tell(player, table);
	}

	private static void pay(ServerPlayer player, Table table, int state) {
		table.state = state;
		for (int left = table.pot; left > 0; left -= 64) {
			Realms.give(player, new ItemStack(MagusItems.PENNY, Math.min(64, left)));
		}
		MagusSounds.play(player.level(), player.position(), MagusSounds.PENNY, 1, 1.2F);
		flopfleee.projectmagus.magic.Mastery.earn(player, 4 * table.round);
	}
}
