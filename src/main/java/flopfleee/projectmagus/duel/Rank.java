package flopfleee.projectmagus.duel;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** How good somebody is at the 2D mode, in five steps. The last is a title that only an archangel has any right to give out. */
public enum Rank {
	NOVICE(0, 0xB8B0C8), ADEPT(1080, 0xA8D4E8), MAGUS(1200, 0xF0C45A), ARCHMAGUS(1380, 0xC58CFF), DEMIURGE(1600, 0xFFF2C0);

	public static final Rank[] ALL = values();
	/** The rating it starts at. */
	public final int from;
	public final int colour;

	Rank(int from, int colour) {
		this.from = from;
		this.colour = colour;
	}

	public static Rank at(int rating) {
		Rank best = NOVICE;
		for (Rank rank : ALL) {
			if (rating >= rank.from) {
				best = rank;
			}
		}
		return best;
	}

	/** Null at the top. */
	public Rank next() {
		return this == DEMIURGE ? null : ALL[ordinal() + 1];
	}

	public String id() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	public MutableComponent title() {
		return Component.translatable("rank.projectmagus." + id()).withColor(colour);
	}
}
