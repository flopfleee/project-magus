package flopfleee.projectmagus.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.ProjectMagus;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/**
 * What a player has permanently learnt. Saved with the player, kept on death, and synced to that player only.
 *
 * @param awakened whether they have opened a grimoire
 * @param learnt   spell ids
 * @param slots    spell id in each of the eight casting slots, or an empty string
 */
public record Spellbook(boolean awakened, List<String> learnt, List<String> slots) {
	public static final int SLOTS = 8;
	public static final Spellbook EMPTY = new Spellbook(false, List.of(), List.of("", "", "", "", "", "", "", ""));

	public static final Codec<Spellbook> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.fieldOf("awakened").forGetter(Spellbook::awakened),
			Codec.STRING.listOf().fieldOf("learnt").forGetter(Spellbook::learnt),
			Codec.STRING.listOf().fieldOf("slots").forGetter(Spellbook::slots)
	).apply(i, Spellbook::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, Spellbook> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, Spellbook::awakened,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Spellbook::learnt,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Spellbook::slots,
			Spellbook::new);

	public static final AttachmentType<Spellbook> TYPE = AttachmentRegistry.<Spellbook>builder()
			.persistent(CODEC)
			.copyOnDeath()
			.syncWith(STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
			.buildAndRegister(ProjectMagus.id("spellbook"));

	public static Spellbook of(Player player) {
		return player.getAttachedOrElse(TYPE, EMPTY);
	}

	public static void set(Player player, Spellbook book) {
		player.setAttached(TYPE, book);
	}

	public boolean knows(Spell spell) {
		return learnt.contains(spell.id());
	}

	public Spell inSlot(int slot) {
		return slot >= 0 && slot < slots.size() ? Spell.byId(slots.get(slot)) : null;
	}

	public float maxMana() {
		MagusConfig config = MagusConfig.get();
		return config.baseMana + config.manaPerSpell * Math.min(learnt.size(), 26); // half the book is as good as all of it
	}

	/** Learns a spell and drops it into the first free slot. */
	public Spellbook learn(Spell spell) {
		if (spell.needsRelic() || spell.isUltimate() || spell.isGiven()) {
			return this;
		}
		return add(spell);
	}

	/** The other way of learning things. */
	public Spellbook corrupt(Spell spell) {
		return spell.isDark() ? add(spell) : this;
	}

	/** And the other other way. */
	public Spellbook hallow(Spell spell) {
		return spell.isHoly() ? add(spell) : this;
	}

	private Spellbook add(Spell spell) {
		if (knows(spell)) {
			return this;
		}
		List<String> newLearnt = new ArrayList<>(learnt);
		newLearnt.add(spell.id());
		List<String> newSlots = new ArrayList<>(slots);
		int free = newSlots.indexOf("");
		if (free >= 0) {
			newSlots.set(free, spell.id());
		}
		return new Spellbook(true, List.copyOf(newLearnt), List.copyOf(newSlots));
	}

	/** Takes a spell out of the book, and out of whichever slot it was in. */
	public Spellbook forget(Spell spell) {
		if (spell == null || !knows(spell)) {
			return this;
		}
		List<String> fewer = new ArrayList<>(learnt);
		fewer.remove(spell.id());
		List<String> newSlots = new ArrayList<>(slots);
		newSlots.replaceAll(id -> id.equals(spell.id()) ? "" : id);
		return new Spellbook(awakened, List.copyOf(fewer), List.copyOf(newSlots));
	}

	/** Puts a learnt spell in a slot. If it was already in another slot, the two swap. */
	public Spellbook bind(int slot, Spell spell) {
		if (slot < 0 || slot >= SLOTS || (spell != null && !knows(spell))) {
			return this;
		}
		List<String> newSlots = new ArrayList<>(slots);
		String id = spell == null ? "" : spell.id();
		int previous = spell == null ? -1 : newSlots.indexOf(id);
		if (previous >= 0) {
			newSlots.set(previous, newSlots.get(slot));
		}
		newSlots.set(slot, id);
		return new Spellbook(awakened, learnt, List.copyOf(newSlots));
	}

	public static void init() {
	}
}
