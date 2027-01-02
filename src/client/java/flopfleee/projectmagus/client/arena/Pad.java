package flopfleee.projectmagus.client.arena;

import net.minecraft.network.chat.Component;

/** A game controller, if there is one. The real thing lives in ControllableSupport, which only loads with the Controllable mod. */
public class Pad {
	/** Does nothing, for when there is no controller. */
	public static Pad current = new Pad();

	/** Whether the last thing touched was the controller rather than the keyboard. */
	public boolean inUse() {
		return false;
	}

	/** Tells it that somebody has gone back to the keys. */
	public void keyboardUsed() {
	}

	public boolean left() {
		return false;
	}

	public boolean right() {
		return false;
	}

	public boolean jump() {
		return false;
	}

	public boolean crouch() {
		return false;
	}

	public boolean block() {
		return false;
	}

	public boolean run() {
		return false;
	}

	/** Outside 2D, whether the button that turns the others into spells is held. */
	public boolean magicHeld() {
		return false;
	}

	/** Each tick of a 2D match, for whatever has to be watched rather than waited for. */
	public void poll() {
	}

	/** What to draw on a spell slot. */
	public Component slot(int slot) {
		return Component.empty();
	}

	/** The button that uses whatever is on the stage. */
	public Component use() {
		return Component.empty();
	}

	public Component breaker() {
		return Component.empty();
	}

	/** The buttons for the school's ultimate. */
	public Component ultimate() {
		return Component.empty();
	}

	/** The button that has to be held for spells, outside 2D. */
	public Component magic() {
		return Component.empty();
	}

	public void rumble(float strength, int milliseconds) {
	}
}
