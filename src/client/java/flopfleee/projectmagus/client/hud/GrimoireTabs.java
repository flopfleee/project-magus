package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Grace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The tabs shared by the grimoire's screens. The last two are only there for those it concerns. */
enum GrimoireTabs {
	SPELLS, FRAMES, SKILLS, SCHOOL, RANKS, PAGES, GEAR, VOWS, SINS;

	private static final int GAP = 2;
	static final int HEIGHT = 14;

	private boolean shown() {
		return switch (this) {
			case SINS -> Damnation.of(Minecraft.getInstance().player).touched();
			case VOWS -> Grace.of(Minecraft.getInstance().player).touched();
			default -> true;
		};
	}

	private int wide() {
		return Minecraft.getInstance().font.width(title()) + 6;
	}

	private int x(int right) {
		int x = right;
		for (GrimoireTabs tab : values()) {
			if (tab.ordinal() >= ordinal() && tab.shown()) {
				x -= tab.wide() + GAP;
			}
		}
		return x + GAP;
	}

	private Component title() {
		return Component.translatable("screen.projectmagus.tab." + name().toLowerCase(java.util.Locale.ROOT));
	}

	/** @param right the x that the last tab ends at */
	static void draw(GuiGraphicsExtractor graphics, Font font, GrimoireTabs open, int right, int y, int mouseX, int mouseY) {
		GrimoireTabs over = at(right, y, mouseX, mouseY);
		for (GrimoireTabs tab : values()) {
			if (!tab.shown()) {
				continue;
			}
			int x = tab.x(right);
			int wide = tab.wide();
			boolean here = tab == open;
			graphics.fill(x, y, x + wide, y + HEIGHT, here ? tab == SINS ? 0xFF5A1418 : tab == VOWS ? 0xFF6A5230 : 0xFF3A2C58 : over == tab ? 0xFF2A2140 : 0xFF17112A);
			graphics.fill(x, y + HEIGHT - 1, x + wide, y + HEIGHT, here ? 0xFFF0D59A : 0xFF6B4A23);
			graphics.centeredText(font, tab.title(), x + wide / 2, y + 3, here ? 0xFFF0D59A : 0xFF9C8FB8);
		}
	}

	static GrimoireTabs at(int right, int y, double mouseX, double mouseY) {
		for (GrimoireTabs tab : values()) {
			if (!tab.shown()) {
				continue;
			}
			int x = tab.x(right);
			if (mouseX >= x && mouseX < x + tab.wide() && mouseY >= y && mouseY < y + HEIGHT) {
				return tab;
			}
		}
		return null;
	}

	void open() {
		Screen screen = switch (this) {
			case SPELLS, FRAMES -> new GrimoireScreen(this);
			case SKILLS -> new SkillTreeScreen();
			case SCHOOL -> new SchoolScreen();
			case RANKS -> new LadderScreen();
			case PAGES -> new PagesScreen();
			case GEAR -> new GearScreen();
			case VOWS -> new VowScreen();
			case SINS -> new SinScreen();
		};
		Minecraft.getInstance().gui.setScreen(screen);
	}
}
