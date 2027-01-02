package flopfleee.projectmagus.client.hud;

import com.mojang.blaze3d.platform.InputConstants;
import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.FrameData;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Props;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.Offerings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The grimoire: read a spell's tell and counter, or its frame data, then click a slot (or press its key) to equip it.
 * The third tab is {@link SkillTreeScreen}.
 */
public class GrimoireScreen extends Screen {
	private static final int WIDTH = 396;
	private static final int HEIGHT = 238;
	private static final int CELL = 17;
	private static final int COLUMNS = 10;
	/** How much room there is for all of them, with a line of words to go underneath. */
	private static final int TALL = 128;
	/** While searching, one row per match, with its name. */
	private static final int ROW = 14;
	private static final int ROWS = 7;
	private static Spell selected = Spell.BLINK;
	/** Kept between tabs, and until the book is closed. */
	private static String query = "";

	private EditBox search;

	private final GrimoireTabs tab;
	/** Shrinks the page to fit in squarer windows. */
	private float fit = 1;
	private int lastX, lastY;
	private int left;
	private int top;

	public GrimoireScreen() {
		this(GrimoireTabs.SPELLS);
	}

	GrimoireScreen(GrimoireTabs tab) {
		super(Component.translatable("screen.projectmagus.grimoire"));
		this.tab = tab;
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		top = Math.round((height / fit - HEIGHT) / 2);
		search = new EditBox(font, left + 13, top + 28, 160, 10, Component.translatable("screen.projectmagus.search"));
		search.setBordered(false);
		search.setMaxLength(32);
		search.setHint(Component.translatable("screen.projectmagus.search").withStyle(EditBox.SEARCH_HINT_STYLE));
		search.setValue(query);
		search.setResponder(text -> {
			query = text;
			List<Spell> found = found();
			if (!text.isBlank() && !found.isEmpty()) {
				selected = found.getFirst();
			}
		});
		addWidget(search); // drawn with the page, so that it shrinks with it
	}

	/** The dark arts aren't in the book until something has put them there. */
	private static List<Spell> shown() {
		var player = net.minecraft.client.Minecraft.getInstance().player;
		boolean dark = flopfleee.projectmagus.magic.Damnation.of(player).touched();
		boolean light = flopfleee.projectmagus.magic.Grace.of(player).touched();
		return !dark && !light ? CLEAN : Spell.BY_TIER.stream().filter(spell -> (dark || !spell.isDark()) && (light || !spell.isHoly())).toList();
	}

	private static final List<Spell> CLEAN = Spell.BY_TIER.stream().filter(spell -> !spell.isGiven()).toList();

	/** Every spell, or the ones that match the search: names first, then rarities, then descriptions. */
	private static List<Spell> found() {
		String text = query.strip().toLowerCase(Locale.ROOT);
		if (text.isEmpty()) {
			return shown();
		}
		List<Spell> found = new ArrayList<>();
		for (Predicate<Spell> matches : List.<Predicate<Spell>>of(
				spell -> plain(spell.title()).startsWith(text), spell -> plain(spell.title()).contains(text),
				spell -> plain(spell.tier.title()).startsWith(text), spell -> plain(spell.text("desc")).contains(text))) {
			shown().stream().filter(matches).filter(spell -> !found.contains(spell)).forEach(found::add);
		}
		return found;
	}

	private static String plain(Component text) {
		return text.getString().toLowerCase(Locale.ROOT).replace('\u2019', '\'');
	}

	private static boolean searching() {
		return !query.isBlank();
	}

	private int spellX(int index) {
		return left + 10 + index % COLUMNS * CELL;
	}

	private int spellY(int index) {
		return top + 42 + index / COLUMNS * pitch();
	}

	/** The rows close up when there are enough of them, rather than run into whatever is below. */
	private static int pitch() {
		return Math.min(CELL, TALL / Math.max(1, (shown().size() + COLUMNS - 1) / COLUMNS));
	}

	private int slotX(int slot) {
		return left + 20 + slot * 47;
	}

	private int slotY() {
		return top + HEIGHT - 42;
	}

	private int columnX() {
		return left + 194;
	}

	private int columnWidth() {
		return WIDTH - 204;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.pose().pushMatrix();
		graphics.pose().scale(fit, fit);
		page(graphics, (int) (mouseX / fit), (int) (mouseY / fit));
		graphics.pose().popMatrix();
	}

	private void page(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		lastX = mouseX;
		lastY = mouseY;
		Spellbook book = Spellbook.of(minecraft.player);
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF6B4A23);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFC79A4B);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF1B1428, 0xFF0D0A16);
		graphics.fill(left + 187, top + 24, left + 188, top + HEIGHT - 50, 0x60C79A4B);
		graphics.fill(left + 10, top + HEIGHT - 50, left + WIDTH - 10, top + HEIGHT - 49, 0x60C79A4B);
		graphics.text(font, title, left + 12, top + 8, 0xFFF0D59A);
		GrimoireTabs.draw(graphics, font, tab, left + WIDTH - 10, top + 5, mouseX, mouseY);

		graphics.fill(left + 10, top + 25, left + 180, top + 38, 0xFF17112A);
		frame(graphics, left + 10, top + 25, 170, 13, search.isFocused() ? 0xFFF0D59A : 0xFF4A3D6B);
		search.extractRenderState(graphics, mouseX, mouseY, 0);
		if (searching()) {
			matches(graphics, book, mouseX, mouseY);
		}
		for (int i = 0; i < shown().size() && !searching(); i++) {
			Spell spell = shown().get(i);
			int x = spellX(i);
			int y = spellY(i);
			int size = Math.min(CELL, pitch()) - 2;
			boolean knows = book.knows(spell) || spell.needsRelic() && carries(spell);
			boolean hovered = inside(mouseX, mouseY, x, y, size, size);
			graphics.fill(x, y, x + size, y + size, spell == selected ? 0xFF3A2C58 : hovered ? 0xFF2A2140 : 0xFF17112A);
			graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x + 1, y + 1, 0, 0, size - 2, size - 2, 32, 32, 32, 32, knows ? 0xFFFFFFFF : 0xFF2E2A3A);
			// A coloured foot says how rare it is.
			graphics.fill(x, y + size - 1, x + size, y + size, knows ? 0xFF000000 | spell.tier.colour : Draw.alpha(spell.tier.colour, 0.35F));
			if (spell == selected) {
				frame(graphics, x, y, size, size, 0xFF000000 | spell.tier.colour);
			}
		}
		Mastery mastery = Mastery.of(minecraft.player);
		int barY = top + HEIGHT - 57;
		// On a line of its own, whatever the grid above it gets up to.
		graphics.text(font, Component.translatable("screen.projectmagus.known", Spell.LEARNABLE.stream().filter(book::knows).count(), Spell.LEARNABLE.size()), left + 10, barY - 8, 0xFF9C8FB8);
		Component level = Component.translatable("screen.projectmagus.level", mastery.level());
		graphics.text(font, level, left + 180 - font.width(level), barY - 8, 0xFFB08CFF);
		graphics.fill(left + 10, barY + 2, left + 180, barY + 4, 0xFF2A2140);
		graphics.fill(left + 10, barY + 2, left + 10 + 170 * mastery.xp() / mastery.needed(), barY + 4, 0xFFB08CFF);

		if (tab == GrimoireTabs.FRAMES) {
			frames(graphics, mouseX, mouseY);
		} else {
			lore(graphics, mouseX, mouseY);
		}

		if (selected.needsRelic()) {
			relic(graphics);
			return;
		}
		for (int slot = 0; slot < Spellbook.SLOTS; slot++) {
			int sx = slotX(slot);
			int sy = slotY();
			Spell spell = book.inSlot(slot);
			graphics.fill(sx, sy, sx + 28, sy + 28, inside(mouseX, mouseY, sx, sy, 28, 28) ? 0xFF2A2140 : 0xFF17112A);
			if (spell != null) {
				graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), sx + 4, sy + 4, 0, 0, 20, 20, 32, 32, 32, 32, 0xFFFFFFFF);
			}
			frame(graphics, sx, sy, 28, 28, spell == null ? 0x50FFFFFF : 0xFF000000 | spell.tier.colour);
			graphics.text(font, MagusKeys.SLOTS[slot].getTranslatedKeyMessage(), sx + 2, sy + 2, 0xFFF0D59A);
		}
		Component hint = Component.translatable(book.knows(selected) ? "screen.projectmagus.hint" : selected.isHoly() ? "screen.projectmagus.unknown.light" : selected.isDark() ? "screen.projectmagus.unknown.dark" : "screen.projectmagus.unknown");
		graphics.centeredText(font, hint, left + WIDTH / 2, top + HEIGHT - 11, 0xFF8A7FA6);
	}

	private void matches(GuiGraphicsExtractor graphics, Spellbook book, int mouseX, int mouseY) {
		List<Spell> found = found();
		if (found.isEmpty()) {
			graphics.text(font, Component.translatable("screen.projectmagus.search.none"), left + 13, top + 45, 0xFF8A7FA6);
			return;
		}
		int shown = found.size() > ROWS ? ROWS - 1 : found.size();
		for (int i = 0; i < shown; i++) {
			Spell spell = found.get(i);
			int y = top + 42 + i * ROW;
			boolean knows = book.knows(spell) || spell.needsRelic() && carries(spell);
			graphics.fill(left + 10, y, left + 180, y + ROW - 1, spell == selected ? 0xFF3A2C58 : inside(mouseX, mouseY, left + 10, y, 170, ROW - 1) ? 0xFF2A2140 : 0xFF17112A);
			graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), left + 12, y + 1, 0, 0, 11, 11, 32, 32, 32, 32, knows ? 0xFFFFFFFF : 0xFF4E485E);
			graphics.text(font, spell.title(), left + 27, y + 3, knows ? 0xFFE6DFF5 : 0xFF8A7FA6);
			graphics.fill(left + 178, y, left + 180, y + ROW - 1, 0xFF000000 | spell.tier.colour);
		}
		if (shown < found.size()) {
			graphics.text(font, Component.translatable("screen.projectmagus.search.more", found.size() - shown), left + 13, top + 42 + shown * ROW + 3, 0xFF8A7FA6);
		}
	}

	private boolean carries(Spell spell) {
		return minecraft.player.getInventory().contains(stack -> stack.is(MagusItems.RELICS.get(spell)));
	}

	/** Mythic spells have no use for the slots, so that space says how to get hold of one. */
	private void relic(GuiGraphicsExtractor graphics) {
		ItemStack relic = new ItemStack(MagusItems.RELICS.get(selected));
		int y = top + HEIGHT - 45;
		graphics.item(relic, left + 14, y + 10);
		graphics.text(font, Component.translatable("screen.projectmagus.relic", relic.getHoverName()), left + 40, y, 0xFF000000 | selected.tier.colour);
		Component how;
		if (carries(selected)) {
			how = Component.translatable("screen.projectmagus.relic.hint");
		} else {
			MutableComponent list = Component.empty();
			for (Item offering : Offerings.of(selected)) {
				list.append(list.getSiblings().isEmpty() ? "" : ", ").append(new ItemStack(offering).getHoverName());
			}
			how = Component.translatable("screen.projectmagus.relic.how", new ItemStack(MagusItems.VESSELS.get(selected)).getHoverName(), list);
		}
		graphics.textWithWordWrap(font, how, left + 40, y + 10, WIDTH - 52, 0xFFB8ACD0);
	}

	/** The spell's name, with its rarity on the right. @return the y position below */
	private int heading(GuiGraphicsExtractor graphics) {
		int x = columnX();
		graphics.text(font, selected.title(), x, top + 26, 0xFF000000 | selected.colour);
		String input = flopfleee.projectmagus.magic.Notation.of(selected);
		if (input != null && font.width(selected.title()) + font.width(input) + font.width(selected.tier.title()) + 12 < columnWidth()) {
			graphics.text(font, input, x + font.width(selected.title()) + 6, top + 26, 0xFF8A7FA6);
			if (inside(lastX, lastY, x, top + 24, columnWidth(), 12)) {
				graphics.setTooltipForNextFrame(font, Component.translatable("screen.projectmagus.input", input), Math.round(lastX * fit), Math.round(lastY * fit));
			}
		}
		Component tier = selected.tier.title();
		graphics.text(font, tier, x + columnWidth() - font.width(tier), top + 26, 0xFFFFFFFF);
		return top + 37;
	}

	/** Smaller words for the few that have more to say for themselves than there is room for. */
	private void lore(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		float size = 1;
		while (size > 0.7F && loreTall(size) * size > HEIGHT - 52 - 37) {
			size -= 0.05F;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(columnX(), heading(graphics));
		graphics.pose().scale(size, size);
		lore(graphics, (int) (columnWidth() / size));
		graphics.pose().popMatrix();
	}

	private int loreTall(float size) {
		int wide = (int) (columnWidth() / size), tall = 13 + (Props.isObjectSpell(selected) ? 13 : 0) + 4 + 14 + 14;
		for (String part : new String[] {"desc", "tell", "counter"}) {
			tall += font.split(selected.text(part), wide).size() * 9;
		}
		return tall - 4;
	}

	private void lore(GuiGraphicsExtractor graphics, int textWidth) {
		int x = 0, y = 0;
		graphics.text(font, Component.translatable("screen.projectmagus.cost", selected.mana, String.format(Locale.ROOT, "%.1f", selected.cooldown / 20F)), x, y, 0xFF9C8FB8);
		y += 13;
		if (Props.isObjectSpell(selected)) {
			// What it uses up, with a picture of it, green if they have it on them.
			Component uses = Component.translatable("screen.projectmagus.uses", Props.wanted(selected));
			graphics.text(font, uses, x, y, ClientMagic.supply(minecraft.player, selected) == 0 ? 0xFFFF7A7A : 0xFF7FE0B0);
			int at = x + font.width(uses) + 4;
			for (Props.Need need : Props.of(selected)) {
				graphics.item(need.shown(), at, y - 5);
				at += 17;
			}
			y += 13;
		}
		graphics.textWithWordWrap(font, selected.text("desc"), x, y, textWidth, 0xFFE6DFF5);
		y += font.split(selected.text("desc"), textWidth).size() * 9 + 4;
		y = section(graphics, "screen.projectmagus.tell", selected.text("tell"), x, y, textWidth, 0xFFFFC46B);
		section(graphics, "screen.projectmagus.counter", selected.text("counter"), x, y, textWidth, 0xFF7FE0B0);
	}

	// ------------------------------------------------------------------ frame data

	private void frames(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int x = columnX();
		int y = heading(graphics);
		int wide = columnWidth();
		FrameData data = FrameData.of(selected);
		boolean attack = selected.kind == SpellKind.ASSAULT || data.damage() > 0;

		// The whole cast as a strip, one block a tick, with a mark where it first hits.
		int total = Math.max(1, selected.totalTicks());
		float step = Math.min(6, (float) wide / Math.max(total, attack ? selected.ticksToImpact() + 1 : 0));
		for (int tick = 0; tick < total; tick++) {
			int from = x + Math.round(tick * step);
			graphics.fill(from, y + 1, Math.max(from + 1, x + Math.round((tick + 1) * step) - (step > 3 ? 1 : 0)), y + 10, MagusHud.phase(selected, tick));
		}
		if (attack) {
			int at = x + Math.round(selected.ticksToImpact() * step);
			graphics.fill(at, y - 1, at + 1, y + 12, 0xFFFFFFFF);
		}
		y += 16;
		String ticks = "%d";
		cell(graphics, 0, y, "startup", String.format(ticks, selected.windup), MagusHud.STARTUP);
		cell(graphics, 1, y, "active", String.format(ticks, selected.active), MagusHud.ACTIVE);
		cell(graphics, 2, y, "recovery", String.format(ticks, selected.recovery), MagusHud.RECOVERY);
		if (attack) {
			cell(graphics, 3, y, "hits", String.format(ticks, selected.ticksToImpact()), 0xFFFFFFFF);
			y += 21;
			String damage = String.format(Locale.ROOT, "%.1f", data.damage()).replace(".0", "");
			cell(graphics, 0, y, "damage", data.damage() == 0 ? "-" : data.hits() > 1 ? damage + " x" + data.hits() : damage, 0xFFFFC46B);
			cell(graphics, 1, y, data.hold() > 0 ? "hold" : "stun", String.valueOf(data.hold() > 0 ? data.hold() : data.openingStun()), 0xFFFFC46B);
			int advantage = FrameData.advantage(selected);
			boolean measured = data.stun() > 0;
			cell(graphics, 2, y, "advantage", !measured ? "-" : advantage > 0 ? "+" + advantage : String.valueOf(advantage), !measured ? 0xFF9C8FB8 : advantage >= 0 ? 0xFF7FE0B0 : 0xFFFF7A7A);
			cell(graphics, 3, y, "whiff", "-" + FrameData.whiff(selected), 0xFFFF7A7A);
		}
		y += 22;
		int tx = x;
		if (selected.height() != null) {
			Component name = Component.translatable("height.projectmagus.hits", selected.height().title());
			int w = font.width(name) + 6;
			int shade = 0xFF000000 | selected.height().colour;
			graphics.fill(tx, y, tx + w, y + 11, 0xFF241B3A);
			graphics.fill(tx, y + 10, tx + w, y + 11, shade);
			graphics.text(font, name, tx + 3, y + 2, shade);
			tx += w + 3;
		}
		for (FrameData.Trait trait : data.traits()) {
			Component name = trait.title();
			int w = font.width(name) + 6;
			if (tx + w > x + wide) {
				tx = x;
				y += 13;
			}
			graphics.fill(tx, y, tx + w, y + 11, 0xFF241B3A);
			graphics.fill(tx, y + 10, tx + w, y + 11, trait.colour);
			graphics.text(font, name, tx + 3, y + 2, trait.colour);
			tx += w + 3;
		}
		y += data.traits().isEmpty() && selected.height() == null ? 0 : 15;
		if (selected.kind == SpellKind.ASSAULT) {
			List<Spell> links = FrameData.links(selected);
			Component label = Component.translatable(links.isEmpty() ? "screen.projectmagus.frames.nolinks" : "screen.projectmagus.frames.links");
			graphics.textWithWordWrap(font, label, x, y, wide, 0xFF9C8FB8);
			y += 11;
			Spell over = null;
			for (int i = 0; i < links.size(); i++) {
				int lx = x + i % 16 * 12;
				int ly = y + i / 16 * 12;
				graphics.blit(RenderPipelines.GUI_TEXTURED, links.get(i).icon(), lx, ly, 0, 0, 11, 11, 32, 32, 32, 32, 0xFFFFFFFF);
				if (inside(mouseX, mouseY, lx, ly, 12, 12)) {
					over = links.get(i);
				}
			}
			if (over != null) {
				graphics.setTooltipForNextFrame(font, over.title(), mouseX, mouseY);
			}
		} else {
			graphics.textWithWordWrap(font, Component.translatable("screen.projectmagus.frames.any"), x, y, wide, 0xFF9C8FB8);
		}
		int my = meterY();
		boolean hover = inside(mouseX, mouseY, x, my, wide, 11);
		graphics.text(font, Component.translatable("screen.projectmagus.frames.meter", Component.translatable(ClientMagic.showMeter ? "options.projectmagus.on" : "options.projectmagus.off")), x, my + 1, hover ? 0xFFFFFFFF : ClientMagic.showMeter ? 0xFF7FE0B0 : 0xFFF0D59A);
		Component unit = Component.translatable("screen.projectmagus.frames.unit");
		graphics.text(font, unit, x + wide - font.width(unit), my + 1, 0xFF6A6084);
	}

	private int meterY() {
		return top + HEIGHT - 62;
	}

	private void cell(GuiGraphicsExtractor graphics, int column, int y, String label, String value, int colour) {
		int x = columnX() + new int[] {0, 50, 92, 150}[column];
		graphics.text(font, Component.translatable("screen.projectmagus.frames." + label), x, y, 0xFF8A7FA6);
		graphics.text(font, value, x, y + 9, colour);
	}

	/** @return the y position below the text that was drawn */
	private int section(GuiGraphicsExtractor graphics, String heading, Component body, int x, int y, int textWidth, int colour) {
		graphics.text(font, Component.translatable(heading), x, y, colour);
		int lines = font.split(body, textWidth).size();
		graphics.textWithWordWrap(font, body, x, y + 10, textWidth, 0xFFC9C0DC);
		return y + 10 + lines * 9 + 4;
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
		double mx = event.x() / fit;
		double my = event.y() / fit;
		GrimoireTabs clicked = GrimoireTabs.at(tab, left + WIDTH - 10, top + 5, mx, my);
		if (clicked != null) {
			if (clicked != tab) {
				clicked.open();
			}
			return true;
		}
		if (tab == GrimoireTabs.FRAMES && inside(mx, my, columnX(), meterY(), columnWidth(), 11)) {
			ClientMagic.showMeter = !ClientMagic.showMeter;
			return true;
		}
		boolean inBox = inside(mx, my, left + 10, top + 25, 170, 13);
		setFocused(inBox ? search : null);
		if (inBox) {
			if (event.button() == 1) {
				search.setValue(""); // right-click clears it, as in vanilla's recipe book
			}
			return true;
		}
		List<Spell> found = found();
		for (int i = 0; searching() && i < found.size() && i < (found.size() > ROWS ? ROWS - 1 : ROWS); i++) {
			if (inside(mx, my, left + 10, top + 42 + i * ROW, 170, ROW - 1)) {
				selected = found.get(i);
				return true;
			}
		}
		for (int i = 0; i < shown().size() && !searching(); i++) {
			if (inside(mx, my, spellX(i), spellY(i), CELL - 2, pitch() - 2)) {
				selected = shown().get(i);
				return true;
			}
		}
		for (int slot = 0; slot < Spellbook.SLOTS && !selected.needsRelic(); slot++) {
			if (inside(mx, my, slotX(slot), slotY(), 28, 28)) {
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
		if (search.isFocused()) {
			if (event.isEscape() || event.isConfirmation()) {
				setFocused(null); // back to the book: the slot keys work again
				return true;
			}
			search.keyPressed(event);
			return true; // or typing an R would equip something
		}
		if (event.hasControlDownWithQuirk() && event.key() == InputConstants.KEY_F) {
			setFocused(search);
			return true;
		}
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

	@Override
	public void onClose() {
		query = "";
		super.onClose();
	}

	private void bind(int slot) {
		if (Spellbook.of(minecraft.player).knows(selected)) {
			ClientPlayNetworking.send(new MagusNetworking.Bind(slot, selected.ordinal()));
		}
	}

	/** Dev feature: lets the capture test photograph a particular page. */
	public static void show(Spell spell, boolean frames) {
		selected = spell;
		(frames ? GrimoireTabs.FRAMES : GrimoireTabs.SPELLS).open();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
