package flopfleee.projectmagus.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Somebody's own sets of abilities, each with a name, to pick between before a duel. As many as they like.
 *
 * @param last which one they picked last time, as it is counted on the select screen: 0 is whatever they have equipped
 */
public record Variations(List<Variation> all, int last) {
	public static final int LONGEST_NAME = 24;
	/** Far more than anybody will ever make, and only there to stop a program from filling up somebody's save. */
	private static final int SANE = 2000;
	private static final List<String> NOTHING = List.of("", "", "", "", "", "", "", "");

	/** @param name as they typed it. @param slots a spell id for each of the eight casting slots, or an empty string */
	public record Variation(String name, List<String> slots) {
		public static final Codec<Variation> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("name").forGetter(Variation::name),
				Codec.STRING.listOf().fieldOf("slots").forGetter(Variation::slots)
		).apply(i, Variation::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, Variation> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Variation::name, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64)), Variation::slots, Variation::new);

		public Variation {
			if (slots.size() != Spellbook.SLOTS) {
				List<String> eight = new ArrayList<>(slots.subList(0, Math.min(slots.size(), Spellbook.SLOTS)));
				while (eight.size() < Spellbook.SLOTS) {
					eight.add("");
				}
				slots = List.copyOf(eight);
			}
		}

		public Spell spell(int slot) {
			return Spell.byId(slots.get(slot));
		}

		public boolean empty() {
			return slots.stream().allMatch(String::isEmpty);
		}
	}

	public static final Variations NONE = new Variations(List.of(), 0);
	public static final Codec<Variations> CODEC = RecordCodecBuilder.create(i -> i.group(
			Variation.CODEC.listOf().fieldOf("all").forGetter(Variations::all),
			Codec.INT.optionalFieldOf("last", 0).forGetter(Variations::last)
	).apply(i, Variations::new));
	private static final StreamCodec<RegistryFriendlyByteBuf, Variations> STREAM_CODEC = StreamCodec.composite(
			Variation.STREAM_CODEC.apply(ByteBufCodecs.list()), Variations::all, ByteBufCodecs.VAR_INT, Variations::last, Variations::new);
	public static final AttachmentType<Variations> TYPE = AttachmentRegistry.<Variations>builder()
			.persistent(CODEC).copyOnDeath().syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("variations"));
	/** What was equipped before a duel, while what they picked for it is there instead. Saved, in case they never get to the end of it. */
	private static final AttachmentType<List<String>> OWN = AttachmentRegistry.<List<String>>builder()
			.persistent(Codec.STRING.listOf()).copyOnDeath().buildAndRegister(ProjectMagus.id("own_slots"));

	public static Variations of(Player player) {
		return player.getAttachedOrElse(TYPE, NONE);
	}

	public static void init() {
	}

	// ------------------------------------------------------------------ changing them

	/** Only what they could equip anyway: learnt, not a relic's, and none of them twice. */
	public static List<String> allowed(Player player, List<String> wanted) {
		Spellbook book = Spellbook.of(player);
		List<String> slots = new ArrayList<>(NOTHING);
		for (int i = 0; i < Math.min(wanted.size(), Spellbook.SLOTS); i++) {
			Spell spell = Spell.byId(wanted.get(i));
			if (spell != null && !spell.needsRelic() && book.knows(spell) && !slots.contains(spell.id())) {
				slots.set(i, spell.id());
			}
		}
		return List.copyOf(slots);
	}

	private static String clean(String name, int number) {
		String text = name.replaceAll("[\\p{Cntrl}\u00A7]", "").strip();
		return text.isEmpty() ? "Variation " + number : text.length() > LONGEST_NAME ? text.substring(0, LONGEST_NAME).strip() : text;
	}

	/** @param index one past the end for a new one */
	public static void save(ServerPlayer player, int index, String name, List<String> slots) {
		Variations now = of(player);
		if (index < 0 || index > now.all.size() || index >= SANE || !Spellbook.of(player).awakened()) {
			return;
		}
		List<Variation> all = new ArrayList<>(now.all);
		Variation made = new Variation(clean(name, index + 1), allowed(player, slots));
		if (index == all.size()) {
			all.add(made);
		} else {
			all.set(index, made);
		}
		player.setAttached(TYPE, new Variations(List.copyOf(all), now.last));
	}

	public static void delete(ServerPlayer player, int index) {
		Variations now = of(player);
		if (index < 0 || index >= now.all.size()) {
			return;
		}
		List<Variation> all = new ArrayList<>(now.all);
		all.remove(index);
		int last = now.last == index + 1 ? 0 : now.last > index + 1 ? now.last - 1 : now.last;
		player.setAttached(TYPE, new Variations(List.copyOf(all), last));
	}

	/** Puts one in the casting slots, for good. */
	public static void equip(ServerPlayer player, int index) {
		Variations now = of(player);
		if (index >= 0 && index < now.all.size() && !player.hasAttached(OWN)) {
			wield(player, now.all.get(index).slots);
		}
	}

	static void remember(ServerPlayer player, int picked) {
		Variations now = of(player);
		if (now.last != picked) {
			player.setAttached(TYPE, new Variations(now.all, picked));
		}
	}

	private static void wield(ServerPlayer player, List<String> slots) {
		Spellbook book = Spellbook.of(player);
		Spellbook.set(player, new Spellbook(book.awakened(), book.learnt(), allowed(player, slots)));
	}

	// ------------------------------------------------------------------ for one duel

	/** Everything that can be picked before a duel: what they have equipped, then all of theirs, then eight at random. */
	public static List<Variation> choices(ServerPlayer player) {
		List<Variation> all = new ArrayList<>();
		all.add(new Variation("", Spellbook.of(player).slots()));
		for (Variation each : of(player).all) {
			all.add(new Variation(each.name, allowed(player, each.slots))); // they might have forgotten something since
		}
		all.add(new Variation("?", NOTHING));
		return List.copyOf(all);
	}

	public static List<String> random(Player player, Random random) {
		Spellbook book = Spellbook.of(player);
		List<String> known = new ArrayList<>(Spell.BY_TIER.stream().filter(spell -> book.knows(spell) && !spell.needsRelic()).map(Spell::id).toList());
		java.util.Collections.shuffle(known, random);
		return allowed(player, known.subList(0, Math.min(Spellbook.SLOTS, known.size())));
	}

	/** Puts something in their casting slots until {@link #giveBack}. @param picked which one it is, or -1 if it is nothing that they will see again */
	public static void lend(ServerPlayer player, List<String> slots, int picked) {
		if (picked >= 0) {
			remember(player, picked);
		}
		if (picked == 0) {
			return;
		}
		if (!player.hasAttached(OWN)) {
			player.setAttached(OWN, Spellbook.of(player).slots());
		}
		wield(player, slots);
	}

	public static void giveBack(ServerPlayer player) {
		List<String> own = player.removeAttached(OWN);
		if (own != null) {
			wield(player, own);
		}
	}
}
