package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.lore.Pages;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** The torn pages, and the holes where the rest of them go. */
public class PagesScreen extends Screen {
	private static final int WIDTH = 396;
	private static final int HEIGHT = 238;
	private static final int LIST = 136;
	private static final int ROW = 13;
	private static final int ROWS = 15;
	private static int open = 1;
	private int scroll;
	private int down;
	private boolean dragging;
	private float fit = 1;
	private int left;
	private int top;

	public PagesScreen() {
		super(Component.translatable("screen.projectmagus.grimoire"));
	}

	public PagesScreen(int page) {
		this();
		open = page;
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		top = Math.round((height / fit - HEIGHT) / 2);
		scroll = Mth.clamp(open - ROWS / 2 - 1, 0, Pages.COUNT - ROWS);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.pose().pushMatrix();
		graphics.pose().scale(fit, fit);
		page(graphics, (int) (mouseX / fit), (int) (mouseY / fit));
		graphics.pose().popMatrix();
	}

	private int over(double x, double y) {
		int row = (int) Math.floor((y - top - 40) / ROW);
		return x >= left + 10 && x < left + LIST && row >= 0 && row < ROWS && scroll + row < Pages.COUNT ? scroll + row + 1 : 0;
	}

	private void page(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<Integer> found = Pages.of(minecraft.player);
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF6B4A23);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFC79A4B);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF1B1428, 0xFF0D0A16);
		graphics.text(font, title, left + 12, top + 8, 0xFFF0D59A);
		GrimoireTabs.draw(graphics, font, GrimoireTabs.PAGES, left + WIDTH - 10, top + 5, mouseX, mouseY);
		graphics.text(font, Component.translatable("screen.projectmagus.pages.count", found.size(), Pages.COUNT), left + 12, top + 27, 0xFFB8AEC8);
		int over = over(mouseX, mouseY);
		for (int i = 0; i < ROWS; i++) {
			int page = scroll + i + 1;
			int y = top + 40 + i * ROW;
			boolean have = found.contains(page);
			graphics.fill(left + 10, y, left + LIST, y + ROW - 1, page == open ? 0xFF4A3A58 : page == over ? 0xFF2A2140 : 0xFF17112A);
			if (page == open) {
				graphics.fill(left + 10, y, left + 12, y + ROW - 1, 0xFFF0D59A);
			}
			String number = String.valueOf(page);
			graphics.text(font, number, left + 27 - font.width(number), y + 2, have ? 0xFFC79A4B : 0xFF4E4562);
			String name = have ? Pages.title(page).getString() : "· · ·";
			if (font.width(name) > LIST - 36) {
				name = font.plainSubstrByWidth(name, LIST - 42).strip() + "…";
			}
			graphics.text(font, name, left + 32, y + 2, have ? 0xFFF0E6D0 : 0xFF4E4562);
		}
		int tall = ROWS * ROW;
		int knob = Math.max(12, tall * ROWS / Pages.COUNT);
		int at = top + 40 + (tall - knob) * scroll / (Pages.COUNT - ROWS);
		boolean held = dragging || onBar(mouseX, mouseY);
		graphics.fill(left + LIST + 2, top + 40, left + LIST + 7, top + 40 + tall, 0xFF2A2140);
		graphics.fill(left + LIST + 2, at, left + LIST + 7, at + knob, held ? 0xFFF0D59A : 0xFF9C8FB8);
		sheet(graphics, found.contains(open));
	}

	/** The page itself. It has been somewhere damp, or somewhere on fire. */
	private void sheet(GuiGraphicsExtractor graphics, boolean have) {
		int x = left + LIST + 14, y = top + 26, right = left + WIDTH - 12, bottom = top + HEIGHT - 10;
		if (!have) {
			graphics.fill(x, y, right, bottom, 0xFF120D1E);
			SinScreen.frame(graphics, x, y, right - x, bottom - y, 0xFF2A2140);
			graphics.centeredText(font, Component.translatable("screen.projectmagus.pages.missing"), (x + right) / 2, y + 70, 0xFF9C8FB8);
			int line = y + 88;
			for (FormattedCharSequence text : font.split(Component.translatable("screen.projectmagus.pages." + Pages.from(open).name().toLowerCase(java.util.Locale.ROOT)), right - x - 50)) {
				graphics.centeredText(font, text, (x + right) / 2, line, 0xFF6E6484);
				line += 11;
			}
			return;
		}
		boolean sooty = Pages.from(open) == Pages.From.KILN;
		boolean pressed = Pages.from(open) == Pages.From.GLOAM || Pages.from(open) == Pages.From.DREAM;
		graphics.fillGradient(x, y, right, bottom, sooty ? 0xFFD9C096 : pressed ? 0xFFE6DDE8 : 0xFFEBDCB6, sooty ? 0xFFB08A5C : pressed ? 0xFFB8AACC : 0xFFD2BA8A);
		// The side that it was torn out by, and what has happened to the corners since.
		for (int i = y; i < bottom; i++) {
			int bite = (i * 7 + open * 13) % 11 * (i * 3 + open) % 5;
			graphics.fill(x, i, x + bite % 4, i + 1, 0xFF120D1E);
			if (sooty) {
				int burn = Math.max(0, 9 - Math.min(i - y, bottom - 1 - i) + (i * 5 + open) % 3);
				if (burn > 0) {
					graphics.fill(right - burn, i, right, i + 1, 0xFF3A261E);
				}
			}
		}
		graphics.fill(x + 12, y + 24, right - 12, y + 25, 0x60502C18);
		FormattedCharSequence name = font.split(Pages.title(open), right - x - 22).getFirst();
		graphics.text(font, name, x + 12, y + 11, 0xFF6A2A18, false);
		List<FormattedCharSequence> lines = lines(right - x - 24);
		int room = (bottom - y - 38) / 10;
		down = Mth.clamp(down, 0, Math.max(0, lines.size() - room));
		for (int i = 0; i < Math.min(room, lines.size() - down); i++) {
			graphics.text(font, lines.get(i + down), x + 12, y + 31 + i * 10, 0xFF3A2A22, false);
		}
		if (down + room < lines.size()) {
			graphics.centeredText(font, "▼", (x + right) / 2, bottom - 9, 0xFF6A2A18);
		}
	}

	private List<FormattedCharSequence> lines(int wide) {
		List<FormattedCharSequence> all = new ArrayList<>();
		for (String part : Pages.text(open).getString().split("\n")) {
			if (!all.isEmpty()) {
				all.add(FormattedCharSequence.EMPTY);
			}
			all.addAll(font.split(Component.literal(part), wide));
		}
		return all;
	}

	private boolean onBar(double x, double y) {
		return x >= left + LIST + 1 && x < left + LIST + 9 && y >= top + 40 && y < top + 40 + ROWS * ROW;
	}

	/** Puts the middle of the bar where the mouse is. */
	private void drag(double y) {
		int tall = ROWS * ROW, knob = Math.max(12, tall * ROWS / Pages.COUNT);
		scroll = Mth.clamp((int) Math.round((y - top - 40 - knob / 2.0) / (tall - knob) * (Pages.COUNT - ROWS)), 0, Pages.COUNT - ROWS);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging) {
			drag(event.y() / fit);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double up) {
		if (x / fit > left + LIST + 10) {
			down -= (int) Math.signum(up);
		} else {
			scroll = Mth.clamp(scroll - (int) Math.signum(up), 0, Pages.COUNT - ROWS);
		}
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		GrimoireTabs clicked = GrimoireTabs.at(GrimoireTabs.PAGES, left + WIDTH - 10, top + 5, event.x() / fit, event.y() / fit);
		if (clicked != null) {
			if (clicked != GrimoireTabs.PAGES) {
				clicked.open();
			}
			return true;
		}
		if (onBar(event.x() / fit, event.y() / fit)) {
			dragging = true;
			drag(event.y() / fit);
			return true;
		}
		int page = over(event.x() / fit, event.y() / fit);
		if (page > 0) {
			open = page;
			down = 0;
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (MagusKeys.GRIMOIRE.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
