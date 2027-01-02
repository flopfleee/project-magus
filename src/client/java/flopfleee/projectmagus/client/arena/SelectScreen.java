package flopfleee.projectmagus.client.arena;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.hud.VariationScreen;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Variations.Variation;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.net.MagusNetworking.SelectDo;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The two of them, face to face, and under each of them everything that they have got to pick from. Both players are looking
 * at the same thing, so you can see what the other one is thinking about while they think about it.
 */
public class SelectScreen extends Screen {
	private static final int[] COLOUR = {0xFFA24A, 0x6FB4FF};
	private static final int TILE = 26, STEP = 28, ROWS = 2;

	@SuppressWarnings("unchecked")
	private static final List<Variation>[] CHOICES = new List[] {List.of(), List.of()};
	private static final MagusNetworking.SelectState START = new MagusNetworking.SelectState(-1, false, 0, false, false, 0, false, false);
	private static MagusNetworking.SelectState state = START;
	private static int clock = -1;
	/** When each of them last moved, or locked something in, for a bit of a flash. */
	private static final long[] MOVED = new long[2], LOCKED = new long[2];
	private static long opened;

	/** Where this player is looking, which is a moment ahead of what the server has heard. */
	private int at;
	private final int[] scroll = new int[2];

	public SelectScreen() {
		super(Component.translatable("arena.projectmagus.select"));
		at = at(mine());
	}

	// ------------------------------------------------------------------ from the server

	static void reset() {
		CHOICES[0] = CHOICES[1] = List.of();
		state = START;
		clock = -1;
		opened = System.currentTimeMillis();
	}

	public static void onList(MagusNetworking.SelectList payload) {
		CHOICES[Math.clamp(payload.side(), 0, 1)] = payload.choices();
	}

	public static void onState(MagusNetworking.SelectState now) {
		long time = System.currentTimeMillis();
		if (now.at1() != state.at1()) {
			MOVED[0] = time;
		}
		if (now.at2() != state.at2()) {
			MOVED[1] = time;
		}
		if (now.ready1() != state.ready1()) {
			LOCKED[0] = now.ready1() ? time : 0;
		}
		if (now.ready2() != state.ready2()) {
			LOCKED[1] = now.ready2() ? time : 0;
		}
		// Somebody else's cursor ticks over as well, a little lower.
		int theirs = 1 - mine();
		if (MOVED[theirs] == time && Fight2D.fighting()) {
			tick(0.7F);
		}
		state = now;
		clock = now.clock();
		if (Minecraft.getInstance().gui.screen() instanceof SelectScreen screen && ready(mine())) {
			screen.at = at(mine());
		}
	}

	private static int mine() {
		return Fight2D.side();
	}

	private static int at(int side) {
		return Math.clamp(side == 0 ? state.at1() : state.at2(), 0, Math.max(0, CHOICES[side].size() - 1));
	}

	private static boolean ready(int side) {
		return side == 0 ? state.ready1() : state.ready2();
	}

	private static boolean editing(int side) {
		return side == 0 ? state.editing1() : state.editing2();
	}

	private static void send(int what, int at) {
		ClientPlayNetworking.send(new SelectDo(what, at));
	}

	private static void tick(float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.35F));
	}

	// ------------------------------------------------------------------ where things are

	private int cursor(int side) {
		return side == mine() && !ready(side) ? Math.min(at, Math.max(0, CHOICES[side].size() - 1)) : at(side);
	}

	private int columns() {
		return Math.max(1, (width / 2 - 24) / STEP);
	}

	private int gridTop() {
		return height - ROWS * STEP - 16;
	}

	/** The left one's start at the left, and the right one's at the right, both reading the same way round. */
	private int tileX(int side, int column) {
		int across = Math.min(columns(), Math.max(1, CHOICES[side].size())) * STEP - 2;
		int start = side == 0 ? 12 : width - 12 - across;
		return start + column * STEP;
	}

	private int over(double mouseX, double mouseY) {
		int side = mine();
		for (int i = scroll[side] * columns(); i < Math.min(CHOICES[side].size(), (scroll[side] + ROWS) * columns()); i++) {
			int x = tileX(side, i % columns()), y = gridTop() + (i / columns() - scroll[side]) * STEP;
			if (mouseX >= x && mouseX < x + TILE && mouseY >= y && mouseY < y + TILE) {
				return i;
			}
		}
		return -1;
	}

	private Component name(int side, int index) {
		List<Variation> all = CHOICES[side];
		if (all.isEmpty()) {
			return Component.empty();
		}
		String name = all.get(index).name();
		return all.size() > 1 && index == all.size() - 1 ? Component.translatable("arena.projectmagus.select.random")
				: name.isEmpty() ? all.size() > 1 ? Component.translatable("arena.projectmagus.select.equipped") : Component.translatable("arena.projectmagus.select.dummy") : Component.literal(name);
	}

	// ------------------------------------------------------------------ drawing it

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		long now = System.currentTimeMillis();
		float in = Draw.easeOut(Mth.clamp((now - opened) / 450F, 0, 1));
		int middle = width / 2, grid = gridTop();
		// Each of them gets their own colour of light, and it is dark where the two meet.
		graphics.fill(0, 0, width, height, 0x8C05030A);
		for (int side = 0; side < 2; side++) {
			int x0 = side == 0 ? 0 : middle, x1 = side == 0 ? middle : width;
			graphics.fillGradient(x0, 24, x1, grid - 8, Draw.alpha(COLOUR[side], 0.02F), Draw.alpha(COLOUR[side], ready(side) ? 0.34F : 0.16F));
		}
		graphics.fillGradient(0, grid - 8, width, height, 0xF20C0814, 0xFF06040A);
		graphics.fill(0, grid - 9, middle, grid - 8, 0xFF000000 | COLOUR[0]);
		graphics.fill(middle, grid - 9, width, grid - 8, 0xFF000000 | COLOUR[1]);
		graphics.fill(0, 0, width, 23, 0xE60C0814);
		graphics.fill(0, 23, width, 24, 0xFF6B4A23);
		graphics.centeredText(font, title, middle, 8, 0xFFF0D59A);

		for (int side = 0; side < 2; side++) {
			fighter(graphics, side, in, now);
			tiles(graphics, side, mouseX, mouseY, now);
		}
		if (clock >= 0) {
			int seconds = Mth.ceil(clock / 20F);
			big(graphics, Component.literal(String.valueOf(seconds)), middle, 34, 2, seconds <= 10 ? 0xFFFF6A58 : 0xFFF6F0FF);
		}
		float beat = state.locked() ? 1.15F + 0.1F * Mth.sin(now / 60F) : 1;
		big(graphics, Component.translatable("arena.projectmagus.select.vs"), middle, (24 + grid - 8) / 2 - 10, 3 * beat, state.locked() ? 0xFFFFB545 : 0xFFE9DDFF);

		if (Fight2D.fighting()) {
			Component keys = state.locked() ? Component.empty() : ready(mine()) ? Component.translatable("arena.projectmagus.select.change") : Component.translatable("arena.projectmagus.select.keys", minecraft.options.keyInventory.getTranslatedKeyMessage());
			graphics.centeredText(font, keys, middle, height - 11, 0xFF8A7FA6);
		}
		int over = over(mouseX, mouseY);
		if (over >= 0 && over != cursor(mine())) {
			graphics.setTooltipForNextFrame(font, name(mine(), over), mouseX, mouseY);
		}
	}

	private void fighter(GuiGraphicsExtractor graphics, int side, float in, long now) {
		int half = width / 2, grid = gridTop();
		int centre = side == 0 ? half * 46 / 100 : width - half * 46 / 100;
		int colour = 0xFF000000 | COLOUR[side];
		LivingEntity who = Fight2D.fighter(side);
		MagusNetworking.Arena arena = Fight2D.arena();
		int cursor = cursor(side);
		int floor = grid - 52;
		if (who != null) {
			int tall = floor - 40;
			int slide = Math.round((1 - in) * (side == 0 ? -half : half));
			int x0 = Math.max(0, centre - 70) + slide, x1 = Math.min(width, centre + 70) + slide;
			// A pool of light to stand in.
			for (int i = 0; i < 5; i++) {
				int wide = 46 - i * 7;
				graphics.fill(centre + slide - wide, floor - 1 - i, centre + slide + wide, floor + 2 + i, Draw.alpha(COLOUR[side], 0.1F));
			}
			// Looking in at each other.
			InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, x0, 24, x1, floor + 2, Math.round(tall * 0.5F), 0.0625F, side == 0 ? x1 + 60 : x0 - 60, (24 + floor) / 2F + 6, who);
		}
		if (arena == null) {
			return;
		}
		Component player = side == 0 ? arena.firstName() : arena.secondName();
		int edge = side == 0 ? 12 : width - 12 - font.width(player);
		graphics.text(font, player, edge, 30, colour);
		Component doing = ready(side) ? Component.translatable("arena.projectmagus.select.ready") : editing(side) ? Component.translatable("arena.projectmagus.select.editing") : Component.translatable("arena.projectmagus.select.picking");
		graphics.text(font, doing, side == 0 ? 12 : width - 12 - font.width(doing), 41, ready(side) ? 0xFF8CF08A : 0xFF9C8FB8);

		// What they are looking at, big enough to read from the other side of the room.
		Component name = name(side, cursor);
		float flash = 1 - Mth.clamp((now - LOCKED[side]) / 500F, 0, 1);
		float size = Math.min(1.5F, (half - 30F) / Math.max(1, font.width(name)));
		big(graphics, name, centre, grid - 46, size, flash > 0 && ready(side) ? Draw.mix(COLOUR[side], 0xFFFFFF, flash) | 0xFF000000 : ready(side) ? 0xFFFFFFFF : colour);
		if (!CHOICES[side].isEmpty()) {
			Variation it = CHOICES[side].get(cursor);
			int step = Math.min(19, (half - 24) / 8), x = centre - step * 4;
			boolean random = CHOICES[side].size() > 1 && cursor == CHOICES[side].size() - 1;
			for (int i = 0; i < 8; i++) {
				Spell spell = it.spell(i);
				int sx = x + i * step, sy = grid - 30, s = step - 2;
				graphics.fill(sx, sy, sx + s, sy + s, 0xE0100C18);
				if (spell != null) {
					graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), sx + 1, sy + 1, 0, 0, s - 2, s - 2, 32, 32, 32, 32, 0xFFFFFFFF);
					graphics.fill(sx, sy + s - 1, sx + s, sy + s, 0xFF000000 | spell.tier.colour);
				} else if (random) {
					graphics.centeredText(font, "?", sx + s / 2, sy + s / 2 - 4, 0xFF8A7FA6);
				}
			}
		}
	}

	private void tiles(GuiGraphicsExtractor graphics, int side, int mouseX, int mouseY, long now) {
		List<Variation> all = CHOICES[side];
		int columns = columns(), cursor = cursor(side), rows = (all.size() + columns - 1) / columns;
		scroll[side] = Mth.clamp(scroll[side], Math.max(0, cursor / columns - ROWS + 1), Math.min(cursor / columns, Math.max(0, rows - ROWS)));
		if (cursor / columns < scroll[side]) {
			scroll[side] = cursor / columns;
		}
		for (int i = scroll[side] * columns; i < Math.min(all.size(), (scroll[side] + ROWS) * columns); i++) {
			int x = tileX(side, i % columns), y = gridTop() + (i / columns - scroll[side]) * STEP;
			boolean here = i == cursor;
			graphics.fill(x, y, x + TILE, y + TILE, here ? Draw.alpha(COLOUR[side], 0.3F) : 0xFF17112A);
			if (all.size() > 1 && i == all.size() - 1) {
				big(graphics, Component.literal("?"), x + TILE / 2, y + 6, 2, 0xFFF0D59A);
			} else {
				// The first four of them say what sort of a set it is.
				int drawn = 0;
				for (int slot = 0; slot < 8 && drawn < 4; slot++) {
					Spell spell = all.get(i).spell(slot);
					if (spell != null) {
						graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x + 2 + drawn % 2 * 11, y + 2 + drawn / 2 * 11, 0, 0, 11, 11, 32, 32, 32, 32, here || !ready(side) ? 0xFFFFFFFF : 0xFF6A6478);
						drawn++;
					}
				}
				if (drawn == 0) {
					graphics.centeredText(font, "-", x + TILE / 2, y + 9, 0xFF5A4E78);
				}
			}
			int line = here ? 0xFF000000 | COLOUR[side] : 0xFF3A2F55;
			frame(graphics, x, y, TILE, TILE, line);
			if (here) {
				float moved = 1 - Mth.clamp((now - MOVED[side]) / 200F, 0, 1);
				int out = ready(side) ? 1 : 1 + (now / 350 % 2 == 0 ? 1 : 0) + Math.round(moved * 2);
				frame(graphics, x - out, y - out, TILE + out * 2, TILE + out * 2, ready(side) ? 0xFFFFFFFF : line);
				if (ready(side)) {
					graphics.text(font, "\u2714", x + TILE - 7, y - 3, 0xFF8CF08A);
				}
			}
		}
		if (rows > ROWS) {
			int tall = ROWS * STEP - 2, knob = Math.max(8, tall * ROWS / rows), x = side == 0 ? 6 : width - 8;
			int top = gridTop() + (tall - knob) * scroll[side] / (rows - ROWS);
			graphics.fill(x, gridTop(), x + 2, gridTop() + tall, 0xFF2A2140);
			graphics.fill(x, top, x + 2, top + knob, 0xFF000000 | COLOUR[side]);
		}
	}

	private void big(GuiGraphicsExtractor graphics, Component text, int x, int y, float size, int colour) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(size, size);
		graphics.centeredText(font, text, 0, 0, colour);
		graphics.pose().popMatrix();
	}

	private static void frame(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int colour) {
		graphics.fill(x, y, x + w, y + 1, colour);
		graphics.fill(x, y + h - 1, x + w, y + h, colour);
		graphics.fill(x, y + 1, x + 1, y + h - 1, colour);
		graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, colour);
	}

	// ------------------------------------------------------------------ using it

	@Override
	public void tick() {
		if (clock > 0 && !state.locked()) {
			clock--;
		}
	}

	private void look(int to) {
		int side = mine();
		if (ready(side) || CHOICES[side].isEmpty()) {
			return;
		}
		to = Math.clamp(to, 0, CHOICES[side].size() - 1);
		if (to != at) {
			at = to;
			MOVED[side] = System.currentTimeMillis();
			tick(1.3F);
			send(SelectDo.LOOK, at);
		}
	}

	private void lock() {
		if (!ready(mine()) && !CHOICES[mine()].isEmpty()) {
			send(SelectDo.LOCK, at);
		}
	}

	@Override
	public void mouseMoved(double x, double y) {
		int over = over(x, y);
		if (over >= 0) {
			look(over);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean again) {
		if (event.button() == 1) {
			send(SelectDo.UNLOCK, at);
			return true;
		}
		int over = over(event.x(), event.y());
		if (over >= 0) {
			look(over);
			lock();
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		look(at - (int) Math.signum(scrollY));
		return true;
	}

	public static boolean open() {
		return net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof SelectScreen;
	}

	/** From a controller: L, R, U and D to look, A to pick, B to go back and E to change the one that they are looking at. @return whether this screen is there */
	public static boolean pad(char what) {
		if (!(net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof SelectScreen screen)) {
			return false;
		}
		switch (what) {
			case 'L' -> screen.look(screen.at - 1);
			case 'R' -> screen.look(screen.at + 1);
			case 'U' -> screen.look(screen.at - screen.columns() >= 0 ? screen.at - screen.columns() : screen.at);
			case 'D' -> screen.look(screen.at + screen.columns());
			case 'A' -> screen.lock();
			case 'B' -> screen.send(screen.ready(screen.mine()) ? SelectDo.UNLOCK : SelectDo.LEAVE, screen.at);
			case 'E' -> screen.edit();
			default -> {
			}
		}
		return true;
	}

	private void edit() {
		if (!ready(mine())) {
			VariationScreen.look(at - 1); // theirs are numbered from the one after what is equipped
			send(SelectDo.EDIT, at);
			minecraft.gui.setScreen(new VariationScreen(this));
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		var options = minecraft.options;
		if (event.isEscape()) {
			send(ready(mine()) ? SelectDo.UNLOCK : SelectDo.LEAVE, at);
		} else if (event.isConfirmation() || options.keyJump.matches(event)) {
			lock();
		} else if (event.isLeft() || options.keyLeft.matches(event)) {
			look(at - 1);
		} else if (event.isRight() || options.keyRight.matches(event)) {
			look(at + 1);
		} else if (event.isUp() || options.keyUp.matches(event)) {
			look(at - columns() >= 0 ? at - columns() : at);
		} else if (event.isDown() || options.keyDown.matches(event)) {
			look(at + columns());
		} else if (options.keyInventory.matches(event) && !ready(mine())) {
			edit();
		} else {
			return false;
		}
		return true;
	}

	@Override
	public void added() {
		super.added();
		if (editing(mine())) {
			send(SelectDo.BACK, at);
		}
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
