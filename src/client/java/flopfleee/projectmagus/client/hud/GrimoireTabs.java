package flopfleee.projectmagus.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The four tabs shared by the grimoire's screens. */
enum GrimoireTabs {
	SPELLS, FRAMES, SKILLS, SCHOOL;

	static final int WIDTH = 55;
	static final int HEIGHT = 14;

	private Component title() {
		return Component.translatable("screen.projectmagus.tab." + name().toLowerCase(java.util.Locale.ROOT));
	}

	/** @param right the x that the last tab ends at */
	static void draw(GuiGraphicsExtractor graphics, Font font, GrimoireTabs open, int right, int y, int mouseX, int mouseY) {
		for (GrimoireTabs tab : values()) {
			int x = right - (values().length - tab.ordinal()) * (WIDTH + 3) + 3;
			boolean here = tab == open;
			boolean hover = at(right, y, mouseX, mouseY) == tab;
			graphics.fill(x, y, x + WIDTH, y + HEIGHT, here ? 0xFF3A2C58 : hover ? 0xFF2A2140 : 0xFF17112A);
			graphics.fill(x, y + HEIGHT - 1, x + WIDTH, y + HEIGHT, here ? 0xFFF0D59A : 0xFF6B4A23);
			graphics.centeredText(font, tab.title(), x + WIDTH / 2, y + 3, here ? 0xFFF0D59A : 0xFF9C8FB8);
		}
	}

	static GrimoireTabs at(int right, int y, double mouseX, double mouseY) {
		for (GrimoireTabs tab : values()) {
			int x = right - (values().length - tab.ordinal()) * (WIDTH + 3) + 3;
			if (mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT) {
				return tab;
			}
		}
		return null;
	}

	void open() {
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.gui.setScreen(this == SCHOOL ? new SchoolScreen() : this == SKILLS ? new SkillTreeScreen() : new GrimoireScreen(this));
	}
}
