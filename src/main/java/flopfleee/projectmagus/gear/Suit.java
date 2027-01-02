package flopfleee.projectmagus.gear;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Four pieces that belong together. Any two of them do something, and all four do something else as well. */
public enum Suit {
	CINDERKIN(0xFF8A3C), WILD_HUNT(0xFF7088), HUSHED(0x9CC8B8), WAYFARER(0xF0B860), HOURGUARD(0xF0E0A8);

	public final int colour;

	Suit(int colour) {
		this.colour = colour;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public List<Wear> pieces() {
		return Arrays.stream(Wear.ALL).filter(wear -> wear.suit == this).toList();
	}

	public Component title() {
		return Component.translatable("suit.projectmagus." + id()).withColor(colour);
	}

	/** @param all whether it is the one for all four, rather than for two */
	public Component does(boolean all) {
		return Component.translatable("suit.projectmagus." + id() + (all ? ".four" : ".two"));
	}
}
