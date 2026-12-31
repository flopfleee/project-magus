package flopfleee.projectmagus.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** The tabs shared by the grimoire's screens. The last is only there for those it concerns. */
enum GrimoireTabs {
	SPELLS, FRAMES, SKILLS, SCHOOL, SINS;

	private static final int WIDTH = 55;
	private static final int NARROW = 52;
	static final int HEIGHT = 14;

	private static int shown() {
		return flopfleee.projectmagus.magic.Damnation.of(Minecraft.getInstance().player).touched() ? values().length : values().length - 1;
	}

	private static int wide() {
		return shown() == values().length ? NARROW : WIDTH;
	}

	private int x(int right) {
		return right - (shown() - ordinal()) * (wide() + 3) + 3;
	}

	private Component title() {
		return Component.translatable("screen.projectmagus.tab." + name().toLowerCase(java.util.Locale.ROOT));
	}

	/** @param right the x that the last tab ends at */
	static void draw(GuiGraphicsExtractor graphics, Font font, GrimoireTabs open, int right, int y, int mouseX, int mouseY) {
		for (GrimoireTabs tab : values()) {
			if (tab.ordinal() >= shown()) {
				continue;
			}
			int x = tab.x(right);
			boolean here = tab == open;
			boolean hover = at(right, y, mouseX, mouseY) == tab;
			graphics.fill(x, y, x + wide(), y + HEIGHT, here ? tab == SINS ? 0xFF5A1418 : 0xFF3A2C58 : hover ? 0xFF2A2140 : 0xFF17112A);
			graphics.fill(x, y + HEIGHT - 1, x + wide(), y + HEIGHT, here ? 0xFFF0D59A : 0xFF6B4A23);
			graphics.centeredText(font, tab.title(), x + wide() / 2, y + 3, here ? 0xFFF0D59A : 0xFF9C8FB8);
		}
	}

	static GrimoireTabs at(int right, int y, double mouseX, double mouseY) {
		for (GrimoireTabs tab : values()) {
			if (tab.ordinal() >= shown()) {
				continue;
			}
			int x = tab.x(right);
			if (mouseX >= x && mouseX < x + wide() && mouseY >= y && mouseY < y + HEIGHT) {
				return tab;
			}
		}
		return null;
	}

	void open() {
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.gui.setScreen(this == SINS ? new SinScreen() : this == SCHOOL ? new SchoolScreen() : this == SKILLS ? new SkillTreeScreen() : new GrimoireScreen(this));
	}
}
