package flopfleee.projectmagus.client.arena;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.magic.Notation;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayDeque;
import java.util.Deque;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * Down, back, front kick. Remembers the last few directions somebody has pushed, and works out whether a button on the end of
 * them makes a spell. If it doesn't, it is a punch or a kick.
 */
public final class Motions {
	/** How long there is between one direction and the next, and between the last of them and the button, in milliseconds. */
	private static final long GAP = 420, LAST = 320;
	/** Anything that ends with down is also how somebody crouches and then hits, so that has to be done on purpose. */
	private static final long CROUCHING = 210;

	private record Push(char way, long at) {
	}

	private static final Deque<Push> PUSHES = new ArrayDeque<>();
	private static boolean left, right, down;
	/** The last thing that came out, for the HUD, and when. */
	public static String last = "";
	public static long lastAt;

	private Motions() {
	}

	/** One direction has just gone down. L and R are sides of the screen here, and only mean back and forwards once there is a button. */
	public static void push(char way) {
		if (SelectScreen.pad(way)) {
			return;
		}
		PUSHES.addLast(new Push(way, System.currentTimeMillis()));
		while (PUSHES.size() > 6) {
			PUSHES.removeFirst();
		}
	}

	/** For a stick, which doesn't press anything. */
	public static void stick(boolean goesLeft, boolean goesRight, boolean goesDown) {
		if (goesDown && !down) {
			push('D');
		}
		if (goesLeft && !left) {
			push('L');
		}
		if (goesRight && !right) {
			push('R');
		}
		left = goesLeft;
		right = goesRight;
		down = goesDown;
	}

	public static void clear() {
		PUSHES.clear();
		left = right = down = false;
	}

	/** Which of their spells that was, or -1. The longest one wins, as it can't have been done by accident. */
	static int slot(int limb) {
		var player = Minecraft.getInstance().player;
		if (player == null) {
			return -1;
		}
		StringBuilder pushed = new StringBuilder();
		long next = System.currentTimeMillis();
		boolean first = true;
		for (var it = PUSHES.descendingIterator(); it.hasNext();) {
			Push push = it.next();
			if (next - push.at > (first ? push.way == 'D' ? CROUCHING : LAST : GAP)) {
				break;
			}
			pushed.insert(0, push.way == 'D' ? 'D' : push.way == 'R' == Fight2D.facingRight() ? 'F' : 'B');
			next = push.at;
			first = false;
		}
		int best = -1, length = 0;
		Spellbook book = Spellbook.of(player);
		for (int i = 0; i < Spellbook.SLOTS; i++) {
			Spell spell = book.inSlot(i);
			String motion = Notation.motion(spell);
			if (Notation.button(spell) == limb && motion.length() > length && pushed.toString().endsWith(motion)) {
				best = i;
				length = motion.length();
			}
		}
		return best;
	}

	/** One of the four buttons. */
	public static void press(int limb) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return;
		}
		int slot = Fight2D.fighting() ? slot(limb) : -1;
		if (slot >= 0) {
			last = Notation.of(Spellbook.of(minecraft.player).inSlot(slot));
			lastAt = System.currentTimeMillis();
			PUSHES.clear();
			MagusKeys.cast(minecraft, slot);
		} else {
			hit(minecraft, limb, false);
		}
	}

	public static void grab() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null) {
			hit(minecraft, 1, true);
		}
	}

	private static void hit(Minecraft minecraft, int limb, boolean grab) {
		if (MagusKeys.pushing()) {
			return;
		}
		int way = Fight2D.leaning(minecraft.options);
		boolean low = Pad.current.crouch() || minecraft.player.input.keyPresses.shift();
		ClientPlayNetworking.send(new MagusNetworking.Strike(new Strikes.Press(way < 0, low, minecraft.player.isSprinting(), way > 0, grab, limb)));
	}
}
