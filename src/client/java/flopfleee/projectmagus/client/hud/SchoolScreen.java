package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.net.MagusNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** Picking a school: four cards, and the ultimate that comes with whichever one is being looked at. */
public class SchoolScreen extends Screen {
	private static final int WIDTH = 396;
	private static final int HEIGHT = 238;
	private static final int CARD = 91;
	private static final int TALL = 138;
	private School looking;
	private float fit = 1;
	private int left;
	private int top;

	public SchoolScreen() {
		super(Component.translatable("screen.projectmagus.grimoire"));
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		top = Math.round((height / fit - HEIGHT) / 2);
		if (looking == null) {
			looking = School.of(minecraft.player) == null ? School.CINDER : School.of(minecraft.player);
		}
	}

	private int cardX(School school) {
		return left + 10 + school.ordinal() * (CARD + 4);
	}

	private boolean affordable() {
		return School.of(minecraft.player) == null || minecraft.player.hasInfiniteMaterials() || minecraft.player.experienceLevel >= School.CHANGE;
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
		School mine = School.of(minecraft.player);
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF6B4A23);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFC79A4B);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF1B1428, 0xFF0D0A16);
		graphics.text(font, title, left + 12, top + 8, 0xFFF0D59A);
		GrimoireTabs.draw(graphics, font, GrimoireTabs.SCHOOL, left + WIDTH - 10, top + 5, mouseX, mouseY);
		Spell hovered = null;
		for (School school : School.ALL) {
			int x = cardX(school);
			int y = top + 24;
			boolean here = school == looking;
			boolean over = mouseX >= x && mouseX < x + CARD && mouseY >= y && mouseY < y + TALL;
			graphics.fillGradient(x, y, x + CARD, y + TALL, Draw.alpha(school.colour, school == mine ? 0.42F : here || over ? 0.24F : 0.12F), 0xFF120D1E);
			frame(graphics, x, y, CARD, TALL, here ? 0xFF000000 | school.colour : over ? 0xFF6E5A98 : 0xFF3A2F55);
			picture(graphics, school.emblem(), x + CARD / 2 - 16, y + 4, 32, 64, school == mine || here || over ? 0xFFFFFFFF : 0xFFB0A8C0);
			graphics.centeredText(font, school.title(), x + CARD / 2, y + 38, 0xFF000000 | Draw.mix(school.colour, 0xFFFFFF, 0.4F));
			int line = y + 50;
			for (FormattedCharSequence text : small(school.text("gift"))) {
				small(graphics, text, x + 5, line, 0xFFD6CCE8);
				line += 8;
			}
			int count = 0;
			for (Spell spell : school.spells) {
				int sx = x + 5 + count % 6 * 14;
				int sy = y + TALL - 30 + count / 6 * 14;
				picture(graphics, spell.icon(), sx, sy, 12, 32, 0xFFFFFFFF);
				if (mouseX >= sx && mouseX < sx + 12 && mouseY >= sy && mouseY < sy + 12) {
					frame(graphics, sx - 1, sy - 1, 14, 14, 0xFFFFFFFF);
					hovered = spell;
				}
				count++;
			}
		}
		int y = top + 24 + TALL + 5;
		Spell ultimate = looking.ultimate;
		graphics.fill(left + 10, y, left + 44, y + 34, 0xFF17112A);
		picture(graphics, ultimate.icon(), left + 11, y + 1, 32, 32, 0xFFFFFFFF);
		frame(graphics, left + 10, y, 34, 34, 0xFF000000 | looking.colour);
		graphics.text(font, ultimate.title(), left + 50, y, 0xFF000000 | Draw.mix(looking.colour, 0xFFFFFF, 0.35F));
		int after = left + 56 + font.width(ultimate.title());
		small(graphics, Component.translatable("tier.projectmagus.ultimate").getVisualOrderText(), after, y + 1, 0xFF9C8FB8);
		int line = y + 11;
		for (String part : new String[] {"desc", "counter"}) {
			for (FormattedCharSequence text : font.split(Component.translatable("spell.projectmagus." + ultimate.id() + "." + part), (int) ((WIDTH - 62) / 0.75F))) {
				small(graphics, text, left + 50, line, part.equals("desc") ? 0xFFD6CCE8 : 0xFF8FD0B0);
				line += 8;
			}
			line += 1;
		}
		int by = top + HEIGHT - 17;
		boolean joined = mine == looking;
		if (joined) {
			button(graphics, left + 10, by, 98, Component.translatable(School.robed(minecraft.player) ? "screen.projectmagus.school.robes.on" : "screen.projectmagus.school.robes.off"), true, mouseX, mouseY);
		} else {
			button(graphics, left + 10, by, 98, mine == null ? Component.translatable("screen.projectmagus.school.join") : Component.translatable("screen.projectmagus.school.change", School.CHANGE), affordable(), mouseX, mouseY);
		}
		small(graphics, (mine == null ? Component.translatable("screen.projectmagus.school.first", School.CHANGE) : Component.translatable("screen.projectmagus.school.again")).getVisualOrderText(), left + 116, by + 4, 0xFF9C8FB8);
		if (hovered != null) {
			graphics.setTooltipForNextFrame(font, hovered.title(), Math.round(mouseX * fit), Math.round(mouseY * fit));
		}
	}

	private java.util.List<FormattedCharSequence> small(Component text) {
		return font.split(text, (int) ((CARD - 9) / 0.75F));
	}

	private void small(GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y, int colour) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(0.75F, 0.75F);
		graphics.text(font, text, 0, 0, colour);
		graphics.pose().popMatrix();
	}

	private void button(GuiGraphicsExtractor graphics, int x, int y, int wide, Component text, boolean on, int mouseX, int mouseY) {
		boolean over = on && mouseX >= x && mouseX < x + wide && mouseY >= y && mouseY < y + 13;
		graphics.fill(x, y, x + wide, y + 13, over ? 0xFF4A3872 : 0xFF2A2140);
		frame(graphics, x, y, wide, 13, on ? 0xFFF0D59A : 0xFF4A3D6B);
		graphics.centeredText(font, text, x + wide / 2, y + 3, on ? 0xFFF0D59A : 0xFF7A6E98);
	}

	private static void picture(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int size, int whole, int tint) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, whole, whole, whole, whole, tint);
	}

	private static void frame(GuiGraphicsExtractor graphics, int x, int y, int wide, int tall, int colour) {
		graphics.fill(x, y, x + wide, y + 1, colour);
		graphics.fill(x, y + tall - 1, x + wide, y + tall, colour);
		graphics.fill(x, y + 1, x + 1, y + tall - 1, colour);
		graphics.fill(x + wide - 1, y + 1, x + wide, y + tall - 1, colour);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x() / fit;
		double my = event.y() / fit;
		GrimoireTabs clicked = GrimoireTabs.at(GrimoireTabs.SCHOOL, left + WIDTH - 10, top + 5, mx, my);
		if (clicked != null) {
			if (clicked != GrimoireTabs.SCHOOL) {
				clicked.open();
			}
			return true;
		}
		for (School school : School.ALL) {
			if (mx >= cardX(school) && mx < cardX(school) + CARD && my >= top + 24 && my < top + 24 + TALL) {
				looking = school;
				return true;
			}
		}
		if (mx >= left + 10 && mx < left + 108 && my >= top + HEIGHT - 17 && my < top + HEIGHT - 4) {
			boolean mine = School.of(minecraft.player) == looking;
			if (mine || affordable()) {
				ClientPlayNetworking.send(new MagusNetworking.Enrol(looking.ordinal(), !mine || !School.robed(minecraft.player)));
			}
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
