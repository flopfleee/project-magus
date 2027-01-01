package flopfleee.projectmagus.duel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.UUID;

/**
 * Everybody who has fought a ranked 2D match in this world, and how well. Winning is worth more against somebody better,
 * and less and less against the same person again in one day. Winners gain a little more than losers lose, so that
 * even a small group of friends climbs by playing.
 */
public final class Ladder extends SavedData {
	public static final int START = 1000;
	private static final int FLOOR = 700;
	private static final double MOST = 44;
	/** How much of what was won is taken from the loser. */
	private static final double TOLL = 0.65;
	/** What the first, second, third... win over the same person within a day is worth. The last goes for every one after. */
	private static final double[] FRESH = {1, 0.75, 0.5, 0.3, 0.1};
	private static final long DAY = 24 * 60 * 60 * 1000L;

	/** One person. @param streak wins in a row, or losses if it is below zero */
	public record Entry(UUID id, String name, double rating, int wins, int losses, int streak, int best) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Entry::id),
				Codec.STRING.fieldOf("name").forGetter(Entry::name),
				Codec.DOUBLE.fieldOf("rating").forGetter(Entry::rating),
				Codec.INT.optionalFieldOf("wins", 0).forGetter(Entry::wins),
				Codec.INT.optionalFieldOf("losses", 0).forGetter(Entry::losses),
				Codec.INT.optionalFieldOf("streak", 0).forGetter(Entry::streak),
				Codec.INT.optionalFieldOf("best", START).forGetter(Entry::best)).apply(i, Entry::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM = StreamCodec.of((buf, e) -> {
			buf.writeUUID(e.id);
			buf.writeUtf(e.name);
			buf.writeDouble(e.rating);
			buf.writeVarInt(e.wins);
			buf.writeVarInt(e.losses);
			buf.writeInt(e.streak);
			buf.writeVarInt(e.best);
		}, buf -> new Entry(buf.readUUID(), buf.readUtf(), buf.readDouble(), buf.readVarInt(), buf.readVarInt(), buf.readInt(), buf.readVarInt()));

		/** As it is shown. */
		public int score() {
			return (int) Math.round(rating);
		}

		public Rank rank() {
			return Rank.at(score());
		}

		private Entry after(String name, double change) {
			double now = Math.max(FLOOR, rating + change);
			boolean won = change > 0;
			return new Entry(id, name, now, wins + (won ? 1 : 0), losses + (won ? 0 : 1), won ? Math.max(0, streak) + 1 : Math.min(0, streak) - 1, Math.max(best, (int) Math.round(now)));
		}
	}

	/** What a match changed for one of the two. */
	public record Change(Entry before, Entry after) {
		public int points() {
			return after.score() - before.score();
		}

		public boolean promoted() {
			return after.rank().ordinal() > before.rank().ordinal();
		}

		public boolean demoted() {
			return after.rank().ordinal() < before.rank().ordinal();
		}
	}

	private static final Codec<Ladder> CODEC = RecordCodecBuilder.create(i -> i.group(
			Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(ladder -> List.copyOf(ladder.entries.values())),
			Codec.unboundedMap(Codec.STRING, Codec.LONG.listOf()).optionalFieldOf("met", Map.of()).forGetter(ladder -> ladder.met)
	).apply(i, Ladder::new));
	private static final SavedDataType<Ladder> TYPE = new SavedDataType<>(ProjectMagus.id("ladder"), Ladder::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<UUID, Entry> entries = new HashMap<>();
	/** When each pair has met lately. */
	private final Map<String, List<Long>> met = new HashMap<>();
	private List<Entry> sorted;
	private int version;

	public Ladder() {
	}

	private Ladder(List<Entry> entries, Map<String, List<Long>> met) {
		entries.forEach(entry -> this.entries.put(entry.id, entry));
		this.met.putAll(met);
	}

	public static void init() {
		Standing.init();
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> of(server).show(handler.player));
	}

	public static Ladder of(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** Best first. */
	public List<Entry> sorted() {
		if (sorted == null) {
			sorted = entries.values().stream().sorted(Comparator.comparingDouble(Entry::rating).reversed().thenComparing(Entry::name)).toList();
		}
		return sorted;
	}

	/** Goes up whenever anything changes. */
	public int version() {
		return version;
	}

	/** Null for anybody who has never fought. */
	public Entry entry(UUID id) {
		return entries.get(id);
	}

	/** From 1, or 0 for anybody who isn't on it. */
	public int place(UUID id) {
		List<Entry> all = sorted();
		for (int i = 0; i < all.size(); i++) {
			if (all.get(i).id.equals(id)) {
				return i + 1;
			}
		}
		return 0;
	}

	private static String pair(UUID one, UUID two) {
		return one.compareTo(two) < 0 ? one + "|" + two : two + "|" + one;
	}

	private List<Long> lately(UUID one, UUID two, long now) {
		return met.getOrDefault(pair(one, two), List.of()).stream().filter(when -> now - when < DAY).toList();
	}

	/** How much of the usual reward a win between these two is worth now. */
	public double fresh(UUID one, UUID two, long now) {
		return FRESH[Math.min(FRESH.length - 1, lately(one, two, now).size())];
	}

	/** Writes down a result. @return what it did for the winner, then the loser */
	public Change[] record(UUID winner, String winnerName, UUID loser, String loserName, long now) {
		Entry won = entries.getOrDefault(winner, new Entry(winner, winnerName, START, 0, 0, 0, START));
		Entry lost = entries.getOrDefault(loser, new Entry(loser, loserName, START, 0, 0, 0, START));
		double expected = 1 / (1 + Math.pow(10, (lost.rating - won.rating) / 400));
		double points = Math.max(1, MOST * (1 - expected) * fresh(winner, loser, now));
		Change[] changes = {new Change(won, won.after(winnerName, points)), new Change(lost, lost.after(loserName, -points * TOLL))};
		entries.put(winner, changes[0].after);
		entries.put(loser, changes[1].after);
		List<Long> times = new ArrayList<>(lately(winner, loser, now));
		times.add(now);
		met.values().removeIf(old -> old.stream().allMatch(when -> now - when >= DAY));
		met.put(pair(winner, loser), List.copyOf(times));
		changed();
		return changes;
	}

	/** Takes somebody off it, or everybody if null. @return how many that was */
	public int forget(UUID id) {
		int before = entries.size();
		if (id == null) {
			entries.clear();
			met.clear();
		} else {
			entries.remove(id);
			met.keySet().removeIf(pair -> pair.contains(id.toString()));
		}
		changed();
		return before - entries.size();
	}

	/** Dev feature: puts somebody at a rating. */
	public void set(UUID id, String name, int rating) {
		Entry old = entries.getOrDefault(id, new Entry(id, name, START, 0, 0, 0, START));
		entries.put(id, new Entry(id, name, rating, old.wins, old.losses, old.streak, Math.max(old.best, rating)));
		changed();
	}

	private void changed() {
		sorted = null;
		version++;
		setDirty();
	}

	/** Everybody's place may have moved, not only the two who fought. */
	public void show(MinecraftServer server) {
		server.getPlayerList().getPlayers().forEach(this::show);
	}

	private void show(ServerPlayer player) {
		Entry entry = entry(player.getUUID());
		Standing.set(player, entry == null ? null : new Standing(entry.score(), place(player.getUUID())));
	}
}
