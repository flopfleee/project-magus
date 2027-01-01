package flopfleee.projectmagus.magic;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** A promise made in the light. It gives something for as long as it is kept, and anybody who knows about it can try to make them break it. */
public enum Vow {
	/** Never from behind. */
	HONOUR(0xFFD86A, Spell.LANCE_OF_DAWN),
	/** Never somebody who is down. */
	MERCY(0xA8F0D8, Spell.HAND_OF_GRACE),
	/** Never run from a fight they started. */
	COURAGE(0xFF9A6A, Spell.STAND_FAST),
	/** Never the same spell twice in a row. */
	SILENCE(0xB8C8FF, Spell.SILENT_PRAYER),
	/** Never a relic. */
	POVERTY(0xF4F0E6, Spell.OPEN_HANDS);

	public static final Vow[] ALL = values();
	/** As many as anybody can keep. */
	public static final int MOST = 3;

	public final int colour;
	/** Theirs to cast for as long as they keep it. */
	public final Spell spell;

	Vow(int colour, Spell spell) {
		this.colour = colour;
		this.spell = spell;
	}

	/** The vow behind a spell, or null. */
	public static Vow behind(Spell spell) {
		for (Vow vow : ALL) {
			if (vow.spell == spell) {
				return vow;
			}
		}
		return null;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return Component.translatable("vow.projectmagus." + id()).withColor(colour);
	}

	public Component text(String part) {
		return Component.translatable("vow.projectmagus." + id() + "." + part);
	}

	public Identifier emblem() {
		return flopfleee.projectmagus.ProjectMagus.id("textures/vow/" + id() + ".png");
	}
}
