package flopfleee.projectmagus.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Item descriptions. Tooltips never wrap by themselves, so a long one has to be cut into lines first. */
public final class Lore {
	/** About as wide as vanilla's own longer tooltips. */
	private static final int WIDTH = 38;

	private Lore() {
	}

	public static void add(Consumer<Component> lines, Component text, ChatFormatting colour) {
		StringBuilder line = new StringBuilder();
		for (String word : text.getString().split(" ")) {
			if (!line.isEmpty() && line.length() + 1 + word.length() > WIDTH) {
				lines.accept(Component.literal(line.toString()).withStyle(colour));
				line.setLength(0);
			}
			line.append(line.isEmpty() ? "" : " ").append(word);
		}
		if (!line.isEmpty()) {
			lines.accept(Component.literal(line.toString()).withStyle(colour));
		}
	}
}
