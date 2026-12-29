package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.net.MagusNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** The grimoire: read a spell's tell and counter, then click a slot (or press its key) to equip it. */
public class GrimoireScreen extends Screen {
	private static final int WIDTH = 320;
	private static final int HEIGHT = 216;
	private static final int CELL = 25;
	private static final int COLUMNS = 4;
	private static Spell selected = Spell.SOUL_SWARM;

	private int left;
	private int top;

	public GrimoireScreen() {
		super(Component.translatable("screen.projectmagus.grimoire"));
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
	}

	private int spellX(int index) {
		return left + 10 + index % COLUMNS * CELL;
	}

	private int spellY(int index) {
		return top + 25 + index / COLUMNS * CELL;
	}

	private int slotX(int slot) {
		return left + 12 + slot * 38;
	}

	private int slotY() {
		return top + HEIGHT - 42;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		Spellbook book = Spellbook.of(minecraft.player);
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF6B4A23);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFC79A4B);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF1B1428, 0xFF0D0A16);
		graphics.fill(left + 113, top + 24, left + 114, top + HEIGHT - 50, 0x60C79A4B);
		graphics.fill(left + 10, top + HEIGHT - 50, left + WIDTH - 10, top + HEIGHT - 49, 0x60C79A4B);
		graphics.text(font, title, left + 12, top + 9, 0xFFF0D59A);
		Component known = Component.translatable("screen.projectmagus.known", book.learnt().size(), Spell.ALL.length);
		graphics.text(font, known, left + WIDTH - 12 - font.width(known), top + 9, 0xFF9C8FB8);

		for (int i = 0; i < Spell.ALL.length; i++) {
			Spell spell = Spell.ALL[i];
			int x = spellX(i);
			int y = spellY(i);
			boolean knows = book.knows(spell);
			boolean hovered = inside(mouseX, mouseY, x, y, 23, 23);
			graphics.fill(x, y, x + 23, y + 23, spell == selected ? 0xFF3A2C58 : hovered ? 0xFF2A2140 : 0xFF17112A);
			graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x + 2, y + 2, 0, 0, 19, 19, 32, 32, 32, 32, knows ? 0xFFFFFFFF : 0xFF2E2A3A);
			if (spell == selected) {
				frame(graphics, x, y, 23, 23, 0xFF000000 | spell.colour);
			}
		}

		int x = left + 121;
		int y = top + 26;
		int textWidth = WIDTH - 132;
		graphics.text(font, selected.title(), x, y, 0xFF000000 | selected.colour);
		Component cost = Component.translatable("screen.projectmagus.cost", selected.mana, String.format(java.util.Locale.ROOT, "%.1f", selected.cooldown / 20F));
		graphics.text(font, cost, x, y + 11, 0xFF9C8FB8);
		y += 25;
		graphics.textWithWordWrap(font, selected.text("desc"), x, y, textWidth, 0xFFE6DFF5);
		y += font.split(selected.text("desc"), textWidth).size() * 9 + 5;
		y = section(graphics, "screen.projectmagus.tell", selected.text("tell"), x, y, textWidth, 0xFFFFC46B);
		section(graphics, "screen.projectmagus.counter", selected.text("counter"), x, y, textWidth, 0xFF7FE0B0);

		for (int slot = 0; slot < Spellbook.SLOTS; slot++) {
			int sx = slotX(slot);
			int sy = slotY();
			Spell spell = book.inSlot(slot);
			graphics.fill(sx, sy, sx + 28, sy + 28, inside(mouseX, mouseY, sx, sy, 28, 28) ? 0xFF2A2140 : 0xFF17112A);
			if (spell != null) {
				graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), sx + 4, sy + 4, 0, 0, 20, 20, 32, 32, 32, 32, 0xFFFFFFFF);
			}
			frame(graphics, sx, sy, 28, 28, spell == null ? 0x50FFFFFF : Draw.alpha(spell.colour, 0.9F));
			graphics.text(font, MagusKeys.SLOTS[slot].getTranslatedKeyMessage(), sx + 2, sy + 2, 0xFFF0D59A);
		}
		Component hint = Component.translatable(book.knows(selected) ? "screen.projectmagus.hint" : "screen.projectmagus.unknown");
		graphics.centeredText(font, hint, left + WIDTH / 2, top + HEIGHT - 11, 0xFF8A7FA6);
	}

	/** @return the y position below the text that was drawn */
	private int section(GuiGraphicsExtractor graphics, String heading, Component body, int x, int y, int textWidth, int colour) {
		graphics.text(font, Component.translatable(heading), x, y, colour);
		int lines = font.split(body, textWidth).size();
		graphics.textWithWordWrap(font, body, x, y + 10, textWidth, 0xFFC9C0DC);
		return y + 10 + lines * 9 + 5;
	}

	private static void frame(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int colour) {
		graphics.fill(x, y, x + w, y + 1, colour);
		graphics.fill(x, y + h - 1, x + w, y + h, colour);
		graphics.fill(x, y, x + 1, y + h, colour);
		graphics.fill(x + w - 1, y, x + w, y + h, colour);
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		for (int i = 0; i < Spell.ALL.length; i++) {
			if (inside(event.x(), event.y(), spellX(i), spellY(i), 23, 23)) {
				selected = Spell.ALL[i];
				return true;
			}
		}
		for (int slot = 0; slot < Spellbook.SLOTS; slot++) {
			if (inside(event.x(), event.y(), slotX(slot), slotY(), 28, 28)) {
				if (event.button() == 1) {
					ClientPlayNetworking.send(new MagusNetworking.Bind(slot, -1));
				} else {
					bind(slot);
				}
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		for (int slot = 0; slot < Spellbook.SLOTS; slot++) {
			if (MagusKeys.SLOTS[slot].matches(event)) {
				bind(slot);
				return true;
			}
		}
		if (MagusKeys.GRIMOIRE.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	private void bind(int slot) {
		if (Spellbook.of(minecraft.player).knows(selected)) {
			ClientPlayNetworking.send(new MagusNetworking.Bind(slot, selected.ordinal()));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
