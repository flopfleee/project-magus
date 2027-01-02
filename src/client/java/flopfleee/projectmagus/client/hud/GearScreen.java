package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.gear.Charms;
import flopfleee.projectmagus.gear.Gear;
import flopfleee.projectmagus.gear.Piece;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Everything that somebody has on, what it comes to, and the two places that the game hasn't got for a ring and an amulet. */
public class GearScreen extends Screen {
	private static final int WIDTH = 396, HEIGHT = 238, SLOT = 22;
	private float fit = 1;
	private int left, top;

	public GearScreen() {
		super(Component.translatable("screen.projectmagus.grimoire"));
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		top = Math.round((height / fit - HEIGHT) / 2);
	}

	private int slotX(int i) {
		return left + (i < 5 ? 16 : 150);
	}

	private int slotY(int i) {
		return top + 42 + (i < 5 ? i * 30 : (i - 5) * 44 + 16);
	}

	private ItemStack worn(int i) {
		return i < 5 ? minecraft.player.getItemBySlot(Piece.ALL[i].slot) : Charms.of(minecraft.player).get(i == 6);
	}

	private int over(double mouseX, double mouseY) {
		for (int i = 0; i < 7; i++) {
			if (mouseX >= slotX(i) && mouseX < slotX(i) + SLOT && mouseY >= slotY(i) && mouseY < slotY(i) + SLOT) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.pose().pushMatrix();
		graphics.pose().scale(fit, fit);
		page(graphics, (int) (mouseX / fit), (int) (mouseY / fit));
		graphics.pose().popMatrix();
		// The picture of you ignores all of that, so it gets told where to stand.
		InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, at(left + 48), at(top + 34), at(left + 140), at(top + 190), Math.round(62 * fit), 0.0625F, mouseX, mouseY, minecraft.player);
	}

	private int at(int x) {
		return Math.round(x * fit);
	}

	private void page(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF6B4A23);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFC79A4B);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF1B1428, 0xFF0D0A16);
		graphics.text(font, title, left + 12, top + 8, 0xFFF0D59A);
		GrimoireTabs.draw(graphics, font, GrimoireTabs.GEAR, left + WIDTH - 10, top + 5, mouseX, mouseY);
		graphics.fillGradient(left + 48, top + 34, left + 140, top + 190, 0xFF251C3A, 0xFF120D1E);
		box(graphics, left + 48, top + 34, 92, 156, 0xFF3A2F55);
		int over = over(mouseX, mouseY);
		for (int i = 0; i < 7; i++) {
			int x = slotX(i), y = slotY(i);
			ItemStack stack = worn(i);
			graphics.fill(x, y, x + SLOT, y + SLOT, over == i ? 0xFF2F2548 : 0xFF17112A);
			box(graphics, x, y, SLOT, SLOT, stack.isEmpty() ? 0xFF3A2F55 : i > 4 ? 0xFFB8A8FF : 0xFFC79A4B);
			if (!stack.isEmpty()) {
				graphics.item(stack, x + 3, y + 3);
			}
			if (i > 4) {
				graphics.text(font, Component.translatable("screen.projectmagus.gear." + (i == 5 ? "ring" : "amulet")), x, y - 11, 0xFF9C8FB8);
				Component name = stack.isEmpty() ? Component.translatable("screen.projectmagus.gear.none").withColor(0x6E5A98) : stack.getHoverName();
				int line = y + 2;
				for (FormattedCharSequence text : font.split(name, 62)) {
					graphics.text(font, text, x + SLOT + 6, line, 0xFFD6CCE8);
					line += 10;
				}
			}
		}
		int x = left + 250, y = top + 34, wide = WIDTH - 262;
		graphics.text(font, Component.translatable("screen.projectmagus.gear.total"), x, y, 0xFFF0D59A);
		graphics.fill(x, y + 11, x + wide, y + 12, 0xFF6B4A23);
		y += 18;
		Gear.Stats stats = Gear.of(minecraft.player);
		float[] all = {stats.power(), stats.ward(), stats.mana(), stats.haste(), stats.poise()};
		String[] names = {"power", "ward", "mana", "haste", "poise"};
		boolean any = false;
		for (int i = 0; i < 5; i++) {
			if (all[i] > 0) {
				any = true;
			}
			String value = i == 2 ? String.valueOf(Math.round(all[i])) : String.format(Locale.ROOT, "%.1f%%", all[i] * 100);
			graphics.text(font, Component.translatable("stat.projectmagus." + names[i], value), x, y, all[i] > 0 ? 0xFFB8C8FF : 0xFF5A4E78);
			y += 13;
		}
		y += 6;
		y = words(graphics, Component.translatable(any ? "screen.projectmagus.gear.people" : "screen.projectmagus.gear.empty", Math.round(Gear.AGAINST_PEOPLE * 100)), x, y, wide, 0xFF9C8FB8) + 6;
		if (stats.pieces() == Piece.ALL.length) {
			graphics.text(font, Component.translatable("set.projectmagus.kilnsteel"), x, y, 0xFFFFB060);
			y = words(graphics, Component.translatable("set.projectmagus.kilnsteel.desc"), x, y + 11, wide, 0xFFD6CCE8) + 6;
		}
		for (flopfleee.projectmagus.gear.Suit suit : flopfleee.projectmagus.gear.Suit.values()) {
			int on = flopfleee.projectmagus.gear.Knacks.count(minecraft.player, suit);
			if (on > 1) {
				// There is only room for one of them under the numbers. Any other goes under the amulet.
				boolean second = y > top + 185;
				int sx = second ? left + 150 : x, sy = second ? top + 132 : y;
				graphics.text(font, Component.empty().append(suit.title()).append(" " + on + "/4"), sx, sy, 0xFFFFB060);
				sy += 11;
				for (int need = 2; need <= 4; need += 2) {
					sy = words(graphics, Component.translatable("item.projectmagus.suit." + (need == 2 ? "two" : "four"), suit.does(need == 4)), sx, sy, second ? 92 : wide, on >= need ? 0xFFD6CCE8 : 0xFF6E6484);
				}
				y = second ? y : sy + 5;
			}
		}
		var amulet = flopfleee.projectmagus.gear.Charm.of(worn(6));
		if (amulet != null) {
			words(graphics, Component.translatable("amulet.projectmagus." + amulet.essence().id()), x, y, wide, 0xFFE0A8FF);
		}
		if (over >= 0 && !worn(over).isEmpty()) {
			java.util.List<Component> lines = new java.util.ArrayList<>(getTooltipFromItem(minecraft, worn(over)));
			if (over > 4) {
				lines.removeLast();
				lines.add(Component.translatable("screen.projectmagus.gear.take").withColor(0xF0D59A));
			}
			graphics.setComponentTooltipForNextFrame(font, lines, Math.round(mouseX * fit), Math.round(mouseY * fit));
		}
	}

	private int words(GuiGraphicsExtractor graphics, Component text, int x, int y, int wide, int colour) {
		for (FormattedCharSequence line : font.split(text, (int) (wide / 0.8F))) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, y);
			graphics.pose().scale(0.8F, 0.8F);
			graphics.text(font, line, 0, 0, colour);
			graphics.pose().popMatrix();
			y += 9;
		}
		return y;
	}

	private static void box(GuiGraphicsExtractor graphics, int x, int y, int wide, int tall, int colour) {
		graphics.fill(x, y, x + wide, y + 1, colour);
		graphics.fill(x, y + tall - 1, x + wide, y + tall, colour);
		graphics.fill(x, y, x + 1, y + tall, colour);
		graphics.fill(x + wide - 1, y, x + wide, y + tall, colour);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean again) {
		double x = event.x() / fit, y = event.y() / fit;
		GrimoireTabs tab = GrimoireTabs.at(GrimoireTabs.GEAR, left + WIDTH - 10, top + 5, x, y);
		if (tab != null && tab != GrimoireTabs.GEAR) {
			tab.open();
			return true;
		}
		int over = over(x, y);
		if (over > 4 && !worn(over).isEmpty()) {
			ClientPlayNetworking.send(new MagusNetworking.TakeOff(over == 6));
			return true;
		}
		return super.mouseClicked(event, again);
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
