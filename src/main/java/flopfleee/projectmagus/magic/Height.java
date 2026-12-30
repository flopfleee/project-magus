package flopfleee.projectmagus.magic;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Where an attack hits, which decides how to block it.
 *
 * <p>There are two blocks. Standing stops everything but {@link #LOW}, and crouching stops everything but {@link #OVERHEAD}.
 * A throw goes through both.
 */
public enum Height {
	/** Sails over anyone crouching, whether or not they are blocking. */
	HIGH(0xBFD9FF),
	/** Either block will do. */
	MID(0xE8E0F8),
	/** Has to be blocked crouching. Misses anyone off the ground. */
	LOW(0x6FC3FF),
	/** Has to be blocked standing. */
	OVERHEAD(0xFFB24A),
	/** Can't be blocked. Can be broken out of. */
	THROW(0x8CF08A);

	public final int colour;

	Height(int colour) {
		this.colour = colour;
	}

	public boolean stoppedBy(boolean crouching) {
		return switch (this) {
			case HIGH, MID -> true;
			case LOW -> crouching;
			case OVERHEAD -> !crouching;
			case THROW -> false;
		};
	}

	public Component title() {
		return Component.translatable("height.projectmagus." + name().toLowerCase(Locale.ROOT));
	}
}
