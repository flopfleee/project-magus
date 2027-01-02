package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Variations;
import flopfleee.projectmagus.magic.Variations.Variation;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Where sets of abilities get made, named and changed. Everything is kept as soon as it is done. */
public class VariationScreen extends Screen {
	private static final int WIDTH = 396, HEIGHT = 238;
	private static final int LIST = 122, ROW = 25, ROWS = 7;
	/** As long as the longest name that fits next to the buttons. */
	private static final int NAME = 128;
	private static final int SLOT = 26, CELL = 17, COLUMNS = 14;
	private static final List<String> NOTHING = List.of("", "", "", "", "", "", "", "");
	private static int chosen;

	/** Where to go back to, if this was opened from the select screen. */
	private final Screen parent;
	private float fit = 1;
	private int left, top;
	private EditBox name;
	private int slot;
	private int scroll;
	private boolean dragging;
	/** How long "Sure?" stays up. */
	private int sure;
	private int unsaved;
	/** What is being worked on, which is a moment ahead of what the server has sent back. */
	private List<String> slots = NOTHING;
	private boolean waiting;
	/** How many there were when one was thrown away, until it has gone. */
	private int gone;

	public VariationScreen() {
		this(null);
	}

	public VariationScreen(Screen parent) {
		super(Component.translatable("screen.projectmagus.grimoire"));
		this.parent = parent;
	}

	/** Whether there is a duel waiting for this to be finished with. */
	public boolean choosing() {
		return parent != null;
	}

	/** Dev feature: lets the capture test photograph every page. */
	public static void open(int tab) {
		GrimoireTabs.values()[tab].open();
	}

	/** Opens on one of them. */
	public static void look(int index) {
		chosen = Math.max(0, index);
	}

	private List<Variation> all() {
		return Variations.of(minecraft.player).all();
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		top = Math.round((height / fit - HEIGHT) / 2);
		name = new EditBox(font, left + LIST + 24, top + 30, NAME - 8, 10, Component.translatable("screen.projectmagus.sets.name"));
		name.setBordered(false);
		name.setMaxLength(Variations.LONGEST_NAME);
		name.setHint(Component.translatable("screen.projectmagus.sets.name").withStyle(EditBox.SEARCH_HINT_STYLE));
		addWidget(name);
		load();
	}

	/** Nothing, so that the keys do what they say until the name is clicked on. */
	@Override
	protected void setInitialFocus() {
	}

	private void load() {
		List<Variation> all = all();
		chosen = Mth.clamp(chosen, 0, Math.max(0, all.size() - 1));
		name.setResponder(text -> {
		});
		name.setValue(all.isEmpty() ? "" : all.get(chosen).name());
		name.moveCursorToStart(false);
		name.setResponder(text -> unsaved = 12);
		slots = all.isEmpty() ? NOTHING : all.get(chosen).slots();
		slot = Math.max(0, slots.indexOf(""));
		unsaved = 0;
		sure = 0;
		scroll = Mth.clamp(scroll, Math.max(0, chosen - ROWS + 1), chosen);
	}

	private void save() {
		unsaved = 0;
		if (!all().isEmpty()) {
			ClientPlayNetworking.send(new MagusNetworking.VariationDo(MagusNetworking.VariationDo.SAVE, chosen, name.getValue(), slots));
		}
	}

	private void choose(int index) {
		if (unsaved > 0) {
			save();
		}
		chosen = index;
		load();
	}

	private void make() {
		if (unsaved > 0) {
			save();
		}
		int next = all().size();
		ClientPlayNetworking.send(new MagusNetworking.VariationDo(MagusNetworking.VariationDo.SAVE, next, Component.translatable("screen.projectmagus.sets.unnamed", next + 1).getString(), NOTHING));
		chosen = next;
		waiting = true;
	}

	@Override
	public void tick() {
		if (waiting && chosen < all().size()) {
			waiting = false;
			load();
			setFocused(name);
			name.moveCursorToEnd(false);
			name.setHighlightPos(0);
		}
		if (gone > 0 && all().size() < gone) {
			gone = 0;
			load();
		}
		if (unsaved > 0 && --unsaved == 0) {
			save();
		}
		sure = Math.max(0, sure - 1);
	}

	@Override
	public void removed() {
		if (unsaved > 0) {
			save();
		}
		super.removed();
	}

	@Override
	public void onClose() {
		if (parent != null) {
			minecraft.gui.setScreen(parent);
		} else {
			super.onClose();
		}
	}

	// ------------------------------------------------------------------ where things are

	private List<Spell> known() {
		Spellbook book = Spellbook.of(minecraft.player);
		return Spell.BY_TIER.stream().filter(spell -> book.knows(spell) && !spell.needsRelic()).toList();
	}

	private int slotX(int i) {
		return left + LIST + 20 + i * 30;
	}

	private int slotY() {
		return top + 47;
	}

	private int cellX(int i) {
		return left + LIST + 20 + i % COLUMNS * CELL;
	}

	private int cellY(int i) {
		return top + 82 + i / COLUMNS * CELL;
	}

	private int rowY(int row) {
		return top + 45 + row * ROW;
	}

	private static final String[] BUTTONS = {"equip", "copy", "delete"};

	private Component label(int button) {
		return Component.translatable("screen.projectmagus.sets." + (button == 2 && sure > 0 ? "sure" : BUTTONS[button]));
	}

	private int buttonWide(int button) {
		return font.width(label(button)) + 8;
	}

	private int buttonX(int button) {
		int x = left + WIDTH - 12;
		for (int i = BUTTONS.length - 1; i >= button; i--) {
			x -= buttonWide(i) + (i == BUTTONS.length - 1 ? 0 : 3);
		}
		return x;
	}

	private static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	// ------------------------------------------------------------------ drawing it

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.pose().pushMatrix();
		graphics.pose().scale(fit, fit);
		page(graphics, (int) (mouseX / fit), (int) (mouseY / fit));
		graphics.pose().popMatrix();
	}

	private void page(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF6B4A23);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFC79A4B);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF1B1428, 0xFF0D0A16);
		graphics.text(font, title, left + 12, top + 8, 0xFFF0D59A);
		if (parent == null) {
			GrimoireTabs.draw(graphics, font, GrimoireTabs.SETS, left + WIDTH - 10, top + 5, mouseX, mouseY);
		} else {
			button(graphics, Component.translatable("screen.projectmagus.sets.back"), left + WIDTH - 12 - backWide(), top + 6, backWide(), mouseX, mouseY, 0xFF7FE0B0);
		}
		graphics.fill(left + LIST + 13, top + 26, left + LIST + 14, top + HEIGHT - 10, 0x60C79A4B);

		List<Variation> all = all();
		boolean over = inside(mouseX, mouseY, left + 10, top + 26, LIST, 15);
		graphics.fill(left + 10, top + 26, left + 10 + LIST, top + 41, over ? 0xFF3A2C58 : 0xFF241B3A);
		frame(graphics, left + 10, top + 26, LIST, 15, over ? 0xFFF0D59A : 0xFF6B4A23);
		graphics.centeredText(font, Component.translatable("screen.projectmagus.sets.new"), left + 10 + LIST / 2, top + 30, 0xFFF0D59A);
		for (int row = 0; row < ROWS && row + scroll < all.size(); row++) {
			int i = row + scroll, y = rowY(row);
			Variation it = all.get(i);
			boolean here = i == chosen;
			graphics.fill(left + 10, y, left + 10 + LIST, y + ROW - 2, here ? 0xFF3A2C58 : inside(mouseX, mouseY, left + 10, y, LIST, ROW - 2) ? 0xFF2A2140 : 0xFF17112A);
			if (here) {
				graphics.fill(left + 10, y, left + 12, y + ROW - 2, 0xFFF0D59A);
			}
			graphics.text(font, cut(font, here ? name.getValue() : it.name(), LIST - 10), left + 16, y + 3, here ? 0xFFF0D59A : 0xFFD6CCE8);
			icons(graphics, here ? slots : it.slots(), left + 16, y + 13, 9, 10);
		}
		if (all.size() > ROWS) {
			int tall = ROWS * ROW - 2, knob = Math.max(10, tall * ROWS / all.size()), at = rowY(0) + (tall - knob) * scroll / (all.size() - ROWS);
			graphics.fill(left + LIST + 11, rowY(0), left + LIST + 15, rowY(0) + tall, 0xFF2A2140);
			graphics.fill(left + LIST + 11, at, left + LIST + 15, at + knob, dragging || onBar(mouseX, mouseY) ? 0xFFF0D59A : 0xFFC79A4B);
		}
		int x = left + LIST + 20, wide = WIDTH - LIST - 32;
		if (all.isEmpty()) {
			words(graphics, Component.translatable("screen.projectmagus.sets.none"), x, top + 30, wide, 1, 0xFFC9C0DC);
			return;
		}

		graphics.fill(x, top + 26, x + NAME, top + 41, 0xFF17112A);
		frame(graphics, x, top + 26, NAME, 15, name.isFocused() ? 0xFFF0D59A : 0xFF4A3D6B);
		name.extractRenderState(graphics, mouseX, mouseY, 0);
		for (int i = 0; i < BUTTONS.length; i++) {
			button(graphics, label(i), buttonX(i), top + 26, buttonWide(i), mouseX, mouseY, i == 2 ? 0xFFFF8A7A : 0xFFD6CCE8);
			if (i < 2 && inside(mouseX, mouseY, buttonX(i), top + 26, buttonWide(i), 15)) {
				graphics.setTooltipForNextFrame(font, Component.translatable("screen.projectmagus.sets." + BUTTONS[i] + ".tip"), Math.round(mouseX * fit), Math.round(mouseY * fit));
			}
		}

		Spell shown = null;
		for (int i = 0; i < Spellbook.SLOTS; i++) {
			int sx = slotX(i), sy = slotY();
			Spell spell = Spell.byId(slots.get(i));
			boolean at = inside(mouseX, mouseY, sx, sy, SLOT, SLOT);
			graphics.fill(sx, sy, sx + SLOT, sy + SLOT, i == slot ? 0xFF3A2C58 : at ? 0xFF2A2140 : 0xFF17112A);
			if (spell != null) {
				graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), sx + 4, sy + 5, 0, 0, 18, 18, 32, 32, 32, 32, 0xFFFFFFFF);
				shown = at ? spell : shown;
			}
			frame(graphics, sx, sy, SLOT, SLOT, i == slot ? 0xFFF0D59A : spell == null ? 0x50FFFFFF : 0xFF000000 | spell.tier.colour);
			graphics.text(font, MagusKeys.SLOTS[i].getTranslatedKeyMessage(), sx + 2, sy + 2, 0xFFF0D59A);
		}
		List<Spell> known = known();
		for (int i = 0; i < known.size(); i++) {
			Spell spell = known.get(i);
			int cx = cellX(i), cy = cellY(i), size = CELL - 2;
			boolean used = slots.contains(spell.id()), at = inside(mouseX, mouseY, cx, cy, size, size);
			graphics.fill(cx, cy, cx + size, cy + size, at ? 0xFF3A2C58 : 0xFF17112A);
			graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), cx + 1, cy + 1, 0, 0, size - 2, size - 2, 32, 32, 32, 32, used ? 0xFF4A4458 : 0xFFFFFFFF);
			graphics.fill(cx, cy + size - 1, cx + size, cy + size, used ? Draw.alpha(spell.tier.colour, 0.35F) : 0xFF000000 | spell.tier.colour);
			shown = at ? spell : shown;
		}
		int y = Math.max(cellY(Math.max(0, known.size() - 1)) + CELL + 5, top + 172);
		graphics.fill(x, y - 4, x + wide, y - 3, 0x60C79A4B);
		if (shown != null) {
			graphics.text(font, shown.title(), x, y, 0xFF000000 | shown.colour);
			Component cost = Component.translatable("screen.projectmagus.cost", shown.mana, String.format(Locale.ROOT, "%.1f", shown.cooldown / 20F));
			String input = flopfleee.projectmagus.magic.Notation.of(shown);
			if (input != null) {
				cost = Component.empty().append(Component.literal(input + "   ").withColor(0xF0D59A)).append(cost);
			}
			graphics.text(font, cost, x + wide - font.width(cost), y, 0xFF9C8FB8);
			words(graphics, shown.text("desc"), x, y + 11, wide, 0.85F, 0xFFD6CCE8);
		} else {
			words(graphics, Component.translatable(known.isEmpty() ? "screen.projectmagus.sets.unlearnt" : "screen.projectmagus.sets.hint"), x, y, wide, 0.85F, 0xFF8A7FA6);
		}
	}

	private int backWide() {
		return font.width(Component.translatable("screen.projectmagus.sets.back")) + 8;
	}

	private void button(GuiGraphicsExtractor graphics, Component label, int x, int y, int wide, int mouseX, int mouseY, int colour) {
		boolean over = inside(mouseX, mouseY, x, y, wide, 15);
		graphics.fill(x, y, x + wide, y + 15, over ? 0xFF3A2C58 : 0xFF241B3A);
		frame(graphics, x, y, wide, 15, over ? 0xFFF0D59A : 0xFF4A3D6B);
		graphics.text(font, label, x + 4, y + 4, over ? 0xFFFFFFFF : colour);
	}

	private void words(GuiGraphicsExtractor graphics, Component text, int x, int y, int wide, float size, int colour) {
		for (FormattedCharSequence line : font.split(text, (int) (wide / size))) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(size, size);
			graphics.text(font, line, 0, 0, colour);
			graphics.pose().popMatrix();
			y += Math.round(10 * size);
		}
	}

	/** All eight in a row, with a gap where there isn't one. */
	public static void icons(GuiGraphicsExtractor graphics, List<String> slots, int x, int y, int size, int step) {
		for (int i = 0; i < slots.size(); i++) {
			Spell spell = Spell.byId(slots.get(i));
			if (spell == null) {
				graphics.fill(x + i * step, y, x + i * step + size, y + size, 0x30FFFFFF);
			} else {
				graphics.fill(x + i * step, y, x + i * step + size, y + size, 0xFF100C18);
				graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x + i * step, y, 0, 0, size, size, 32, 32, 32, 32, 0xFFFFFFFF);
			}
		}
	}

	/** As much of a name as there is room for. */
	public static String cut(Font font, String text, int wide) {
		return font.width(text) <= wide ? text : font.plainSubstrByWidth(text, wide - font.width("\u2026")).stripTrailing() + "\u2026";
	}

	private static void frame(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int colour) {
		graphics.fill(x, y, x + w, y + 1, colour);
		graphics.fill(x, y + h - 1, x + w, y + h, colour);
		graphics.fill(x, y, x + 1, y + h, colour);
		graphics.fill(x + w - 1, y, x + w, y + h, colour);
	}

	// ------------------------------------------------------------------ doing things to it

	private void put(int at, Spell spell) {
		List<String> next = new ArrayList<>(slots);
		if (spell == null) {
			next.set(at, "");
		} else {
			int was = next.indexOf(spell.id());
			if (was >= 0) {
				next.set(was, next.get(at)); // the two of them swap
			}
			next.set(at, spell.id());
		}
		slots = List.copyOf(next);
		save();
	}

	private boolean onBar(double x, double y) {
		return all().size() > ROWS && inside(x, y, left + LIST + 10, rowY(0), 7, ROWS * ROW - 2);
	}

	/** Puts the middle of the bar where the mouse is. */
	private void drag(double y) {
		int spare = all().size() - ROWS, tall = ROWS * ROW - 2, knob = Math.max(10, tall * ROWS / Math.max(1, all().size()));
		scroll = Mth.clamp((int) Math.round((y - rowY(0) - knob / 2.0) / (tall - knob) * spare), 0, Math.max(0, spare));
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
	public boolean mouseClicked(MouseButtonEvent event, boolean again) {
		double x = event.x() / fit, y = event.y() / fit;
		if (parent == null) {
			GrimoireTabs tab = GrimoireTabs.at(GrimoireTabs.SETS, left + WIDTH - 10, top + 5, x, y);
			if (tab != null && tab != GrimoireTabs.SETS) {
				tab.open();
				return true;
			}
		} else if (inside(x, y, left + WIDTH - 12 - backWide(), top + 6, backWide(), 15)) {
			onClose();
			return true;
		}
		if (onBar(x, y)) {
			dragging = true;
			drag(y);
			return true;
		}
		if (inside(x, y, left + 10, top + 26, LIST, 15)) {
			make();
			return true;
		}
		List<Variation> all = all();
		for (int row = 0; row < ROWS && row + scroll < all.size(); row++) {
			if (inside(x, y, left + 10, rowY(row), LIST, ROW - 2)) {
				choose(row + scroll);
				return true;
			}
		}
		if (all.isEmpty()) {
			return super.mouseClicked(event, again);
		}
		boolean named = inside(x, y, left + LIST + 20, top + 26, NAME, 15);
		setFocused(named ? name : null);
		if (named) {
			return true;
		}
		for (int i = 0; i < BUTTONS.length; i++) {
			if (inside(x, y, buttonX(i), top + 26, buttonWide(i), 15)) {
				press(i);
				return true;
			}
		}
		for (int i = 0; i < Spellbook.SLOTS; i++) {
			if (inside(x, y, slotX(i), slotY(), SLOT, SLOT)) {
				slot = i;
				if (event.button() == 1) {
					put(i, null);
				}
				return true;
			}
		}
		List<Spell> known = known();
		for (int i = 0; i < known.size(); i++) {
			if (inside(x, y, cellX(i), cellY(i), CELL - 2, CELL - 2)) {
				put(slot, known.get(i));
				// On to the next empty one, so that eight clicks are all it takes.
				for (int next = 1; next < Spellbook.SLOTS; next++) {
					if (slots.get((slot + next) % Spellbook.SLOTS).isEmpty()) {
						slot = (slot + next) % Spellbook.SLOTS;
						break;
					}
				}
				return true;
			}
		}
		return super.mouseClicked(event, again);
	}

	private void press(int button) {
		if (unsaved > 0) {
			save();
		}
		if (button != 2) {
			sure = 0;
		}
		switch (button) {
			case 0 -> ClientPlayNetworking.send(new MagusNetworking.VariationDo(MagusNetworking.VariationDo.EQUIP, chosen, "", NOTHING));
			case 1 -> {
				slots = Spellbook.of(minecraft.player).slots();
				save();
			}
			default -> {
				if (sure == 0) {
					sure = 50;
				} else {
					ClientPlayNetworking.send(new MagusNetworking.VariationDo(MagusNetworking.VariationDo.DELETE, chosen, "", NOTHING));
					gone = all().size();
					sure = 0;
				}
			}
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, all().size() - ROWS));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (name.isFocused()) {
			if (event.isEscape() || event.isConfirmation()) {
				setFocused(null);
				save();
				return true;
			}
			name.keyPressed(event);
			return true;
		}
		for (int i = 0; i < Spellbook.SLOTS; i++) {
			if (MagusKeys.SLOTS[i].matches(event)) {
				slot = i;
				return true;
			}
		}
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
