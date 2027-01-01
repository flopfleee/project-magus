package flopfleee.projectmagus.magic;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** How rare a spell is. Rarer spells hit harder, do more to the world around them, and cost more in every way. */
public enum SpellTier {
	COMMON(0xC9C0DC, 1, 1, 1, 10),
	RARE(0x5AA8FF, 1.1F, 1.1F, 2, 5),
	EPIC(0xB86BFF, 1.25F, 1.2F, 3, 2),
	LEGENDARY(0xFFB03A, 1.5F, 1.35F, 3, 1),
	/** Too strong for human hands. Cast only from a relic: see {@link Mythics}. */
	MYTHIC(0xFF4D6D, 1.75F, 1.5F, 3, 0),
	/** One for each {@link School}, and only for those in it. */
	ULTIMATE(0xFFF2C0, 1, 1, 3, 0),
	/** Bought with hell shards, and paid for in corruption: see {@link Damnation}. */
	FORBIDDEN(0xE0202C, 1.3F, 1, 3, 0),
	/** They come with a {@link Vow}, and go with it: see {@link Hallowed}. */
	HALLOWED(0xFFF0B8, 1.3F, 1, 3, 0);

	public final int colour;
	/** Multiplies damage and mana cost alike. */
	public final float power;
	/** Multiplies the cooldown. */
	public final float wait;
	/** How far its special effects go, from 1 to 3. */
	public final int level;
	/** How often its scrolls turn up in chests, compared with the others. */
	public final int lootWeight;

	SpellTier(int colour, float power, float wait, int level, int lootWeight) {
		this.colour = colour;
		this.power = power;
		this.wait = wait;
		this.level = level;
		this.lootWeight = lootWeight;
	}

	public Component title() {
		return Component.translatable("tier.projectmagus." + name().toLowerCase(Locale.ROOT)).withColor(colour);
	}
}
