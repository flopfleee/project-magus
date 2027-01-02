package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Vow;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The page for anybody who has sworn to something: the five vows, which of them still hold, and how much Grace that has earned. */
public class VowScreen extends Screen {
	private static final int WIDTH = 396;
	private static final int HEIGHT = 238;
	private static final int CARD = 72;
	private static final int TALL = 158;
	private float fit = 1;
	private int left;
	private int top;

	public VowScreen() {
		super(Component.translatable("screen.projectmagus.grimoire"));
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		top = Math.round((height / fit - HEIGHT) / 2);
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
		Grace grace = Grace.of(minecraft.player);
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF7A5A24);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFF0D08A);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF262236, 0xFF3A302E);
		graphics.text(font, title, left + 12, top + 8, 0xFFF0D59A);
		GrimoireTabs.draw(graphics, font, GrimoireTabs.VOWS, left + WIDTH - 10, top + 5, mouseX, mouseY);
		for (Vow vow : Vow.ALL) {
			int x = left + 10 + vow.ordinal() * (CARD + 4);
			int y = top + 24;
			boolean kept = grace.keeps(vow);
			boolean broken = grace.swore(vow) && !kept;
			graphics.fillGradient(x, y, x + CARD, y + TALL, kept ? Draw.alpha(vow.colour, 0.36F) : 0xFF221E2C, 0xFF17141E);
			SinScreen.frame(graphics, x, y, CARD, TALL, kept ? 0xFF000000 | vow.colour : broken ? 0xFF7A3A34 : 0xFF453E50);
			graphics.blit(RenderPipelines.GUI_TEXTURED, vow.emblem(), x + CARD / 2 - 16, y + 5, 0, 0, 32, 32, 64, 64, 64, 64, kept ? 0xFFFFFFFF : broken ? 0xFF70504A : 0x80B0A8A0);
			graphics.centeredText(font, vow.title(), x + CARD / 2, y + 41, 0xFF000000 | vow.colour);
			String state = kept ? "kept" : broken ? "broken" : "unsworn";
			small(graphics, Component.translatable("screen.projectmagus.vows." + state), x + 5, y + 53, kept ? 0xFF9AE0A0 : broken ? 0xFFFF8070 : 0xFF8A8298);
			int line = y + 63;
			for (var text : font.split(vow.text("rule"), (int) ((CARD - 9) / 0.75F))) {
				small(graphics, text, x + 5, line, 0xFFFFD0A0);
				line += 7;
			}
			line += 3;
			for (var text : font.split(vow.text("gift"), (int) ((CARD - 9) / 0.75F))) {
				small(graphics, text, x + 5, line, kept ? 0xFFF4ECDC : 0xFFA8A0A8);
				line += 7;
			}
			Spell spell = vow.spell;
			int sy = y + 3; // up in the corner, out of the way of however much there is to say
			graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x + CARD - 17, sy, 0, 0, 14, 14, 32, 32, 32, 32, kept ? 0xFFFFFFFF : 0xFF6A6670);
			if (mouseX >= x + CARD - 17 && mouseX < x + CARD - 3 && mouseY >= sy && mouseY < sy + 14) {
				graphics.setTooltipForNextFrame(font, spell.title(), Math.round(mouseX * fit), Math.round(mouseY * fit));
			}
		}
		int y = top + 24 + TALL + 8;
		int wide = WIDTH - 20;
		graphics.text(font, Component.translatable("screen.projectmagus.vows.grace", grace.points()), left + 10, y, 0xFFFFE9B8);
		Component state = Component.translatable(grace.blessed() ? "screen.projectmagus.vows.blessed" : "screen.projectmagus.vows.full");
		if (grace.blessed() || grace.grace() >= Grace.FULL) {
			graphics.text(font, state, left + WIDTH - 10 - font.width(state), y, 0xFFFFF4D8);
		}
		graphics.fill(left + 9, y + 11, left + 11 + wide, y + 20, 0xFF6A5A44);
		graphics.fill(left + 10, y + 12, left + 10 + wide, y + 19, 0xFF1A1620);
		int filled = Math.round(wide * Mth.clamp(grace.grace() / Grace.FULL, 0, 1));
		graphics.fillGradient(left + 10, y + 12, left + 10 + filled, y + 19, 0xFFFFF4D0, 0xFFE0A840);
		int line = y + 24;
		for (var text : font.split(Component.translatable("screen.projectmagus.vows.how"), (int) (wide / 0.75F))) {
			small(graphics, text, left + 10, line, 0xFFB8A888);
			line += 8;
		}
	}

	private void small(GuiGraphicsExtractor graphics, Component text, int x, int y, int colour) {
		small(graphics, text.getVisualOrderText(), x, y, colour);
	}

	private void small(GuiGraphicsExtractor graphics, net.minecraft.util.FormattedCharSequence text, int x, int y, int colour) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(0.75F, 0.75F);
		graphics.text(font, text, 0, 0, colour);
		graphics.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		GrimoireTabs clicked = GrimoireTabs.at(GrimoireTabs.VOWS, left + WIDTH - 10, top + 5, event.x() / fit, event.y() / fit);
		if (clicked != null) {
			if (clicked != GrimoireTabs.VOWS) {
				clicked.open();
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
