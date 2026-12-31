package flopfleee.projectmagus.magic;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** A promise made in blood. It stays made, through death too, until it is cleansed. What each does is in {@link Damnation}. */
public enum Pact {
	/** Spells can be paid for in blood, and hit harder the less of it is left. Costs three hearts. */
	BLOOD(0xE0303C),
	/** A killing blow doesn't, every few minutes. Healing works half as well. */
	HOLLOW_HEART(0xB8A898),
	/** The shadow copies some spells. Now and then it takes the other side. */
	SECOND_SHADOW(0x7A5CC8),
	/** Takes a spell from everyone they kill. A True Name always has theirs on it. */
	BORROWED_NAME(0xD8C070),
	/** Sees what the other mage has left. Is always seen. */
	OPEN_EYE(0xFF7A3A);

	public static final Pact[] ALL = values();
	/** As many as anybody can keep. */
	public static final int MOST = 3;

	public final int colour;

	Pact(int colour) {
		this.colour = colour;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return Component.translatable("pact.projectmagus." + id()).withColor(colour);
	}

	public Component text(String part) {
		return Component.translatable("pact.projectmagus." + id() + "." + part);
	}
}
