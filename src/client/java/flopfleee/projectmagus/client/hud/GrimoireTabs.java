package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Grace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/**
 * The tabs shared by the grimoire's screens: a picture each, and a name on the one that is open, so that there is always room
 * for another. The last two are only there for those it concerns.
 */
enum GrimoireTabs {
	SPELLS, FRAMES, SETS, SKILLS, SCHOOL, RANKS, PAGES, GEAR, VOWS, SINS;

	private static final int GAP = 2;
	/** Of one that is only a picture. */
	private static final int WIDE = 18;
	static final int HEIGHT = 15;

	private boolean shown() {
		return switch (this) {
			case SINS -> Damnation.of(Minecraft.getInstance().player).touched();
			case VOWS -> Grace.of(Minecraft.getInstance().player).touched();
			default -> true;
		};
	}

	private int wide(GrimoireTabs open) {
		return this == open ? WIDE + Minecraft.getInstance().font.width(title()) + 4 : WIDE;
	}

	private int x(GrimoireTabs open, int right) {
		int x = right;
		for (GrimoireTabs tab : values()) {
			if (tab.ordinal() >= ordinal() && tab.shown()) {
				x -= tab.wide(open) + GAP;
			}
		}
		return x + GAP;
	}

	private Component title() {
		return Component.translatable("screen.projectmagus.tab." + name().toLowerCase(java.util.Locale.ROOT));
	}

	/** @param right the x that the last tab ends at */
	static void draw(GuiGraphicsExtractor graphics, Font font, GrimoireTabs open, int right, int y, int mouseX, int mouseY) {
		GrimoireTabs over = at(open, right, y, mouseX, mouseY);
		for (GrimoireTabs tab : values()) {
			if (!tab.shown()) {
				continue;
			}
			int x = tab.x(open, right);
			int wide = tab.wide(open);
			boolean here = tab == open;
			graphics.fill(x, y, x + wide, y + HEIGHT, here ? tab == SINS ? 0xFF5A1418 : tab == VOWS ? 0xFF6A5230 : 0xFF3A2C58 : over == tab ? 0xFF2A2140 : 0xFF17112A);
			graphics.fill(x, y + HEIGHT - 1, x + wide, y + HEIGHT, here ? 0xFFF0D59A : 0xFF6B4A23);
			graphics.blit(RenderPipelines.GUI_TEXTURED, ProjectMagus.id("textures/gui/tab/" + tab.name().toLowerCase(java.util.Locale.ROOT) + ".png"), x + 3, y + 1, 0, 0, 12, 12, 12, 12, 12, 12, here || over == tab ? 0xFFFFFFFF : 0xFFB0A8C0);
			if (here) {
				graphics.text(font, tab.title(), x + WIDE - 1, y + 4, 0xFFF0D59A);
			}
		}
		if (over != null && over != open) {
			Minecraft minecraft = Minecraft.getInstance();
			graphics.setTooltipForNextFrame(font, over.title(), (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()), (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()));
		}
	}

	static GrimoireTabs at(GrimoireTabs open, int right, int y, double mouseX, double mouseY) {
		for (GrimoireTabs tab : values()) {
			if (!tab.shown()) {
				continue;
			}
			int x = tab.x(open, right);
			if (mouseX >= x && mouseX < x + tab.wide(open) && mouseY >= y && mouseY < y + HEIGHT) {
				return tab;
			}
		}
		return null;
	}

	void open() {
		Screen screen = switch (this) {
			case SPELLS, FRAMES -> new GrimoireScreen(this);
			case SETS -> new VariationScreen();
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
