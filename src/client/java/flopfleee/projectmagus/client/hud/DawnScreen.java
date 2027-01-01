package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.DawnRite;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** What a circle of chalk has to ask. */
public class DawnScreen extends Screen {
	private static final int WIDTH = 310;
	private static final int HEIGHT = 190;
	private static final int ROW = 21;
	private static final Identifier STAR = ProjectMagus.id("textures/fx/chalk_circle.png");
	private final int circle;
	private DawnRite looking = DawnRite.HONOUR;
	private int left;
	private int top;

	public DawnScreen(int circle) {
		super(Component.translatable("screen.projectmagus.dawn"));
		this.circle = circle;
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		if (!flopfleee.projectmagus.magic.Grace.clean(minecraft.player)) {
			looking = DawnRite.RENOUNCE;
		} else if (DawnRite.ASCEND.problem(minecraft.player) == null) {
			looking = DawnRite.ASCEND;
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF7A5A24);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFFF0D08A);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF2A2436, 0xFF4A3A34);
		graphics.pose().pushMatrix();
		graphics.pose().translate(left + 210, top + 92);
		graphics.pose().rotate(System.currentTimeMillis() % 1_000_000L / 14000F);
		graphics.blit(RenderPipelines.GUI_TEXTURED, STAR, -84, -84, 0, 0, 168, 168, 512, 512, 512, 512, 0x2CFFE9B0);
		graphics.pose().popMatrix();
		graphics.text(font, title, left + 10, top + 8, 0xFFFFF0C8);
		var grace = flopfleee.projectmagus.magic.Grace.of(minecraft.player);
		for (DawnRite rite : DawnRite.ALL) {
			int y = top + 24 + rite.ordinal() * ROW;
			boolean over = at(mouseX, mouseY) == rite;
			graphics.fill(left + 8, y, left + 108, y + ROW - 3, rite == looking ? 0xFF6A5230 : over ? 0xFF4A3E38 : 0xFF2A2430);
			SinScreen.frame(graphics, left + 8, y, 100, ROW - 3, rite == looking ? 0xFFFFE9A8 : 0xFF6A5A44);
			if (rite.vow != null) {
				graphics.blit(RenderPipelines.GUI_TEXTURED, rite.vow.emblem(), left + 10, y + 1, 0, 0, 16, 16, 64, 64, 64, 64, grace.keeps(rite.vow) ? 0xFFFFFFFF : grace.swore(rite.vow) ? 0xFF6A6058 : 0xFFA89A88);
			}
			graphics.text(font, rite.title(), left + 30, y + 5, 0xFFF4ECDC);
		}
		int x = left + 118;
		int y = top + 26;
		graphics.text(font, looking.title(), x, y, 0xFFFFE9B8);
		y += 14;
		if (looking.vow != null) {
			y = words(graphics, looking.vow.text("rule"), x, y, 0xFFFFC890) + 4;
			y = words(graphics, looking.vow.text("gift"), x, y, 0xFFF4ECDC) + 4;
			words(graphics, Component.translatable("screen.projectmagus.vows.spell", looking.vow.spell.title().copy().withColor(looking.vow.spell.colour)), x, y, 0xFFD0C4AC);
		} else {
			words(graphics, Component.translatable("dawn.projectmagus." + looking.id() + ".desc"), x, y, 0xFFF4ECDC);
		}
		String problem = looking.problem(minecraft.player);
		int line = top + HEIGHT - 49;
		for (FormattedCharSequence text : font.split(problem != null ? Component.translatable("message.projectmagus.dawn.no." + problem) : Component.translatable("screen.projectmagus.dawn.warning"), 240)) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, line);
			graphics.pose().scale(0.75F, 0.75F);
			graphics.text(font, text, 0, 0, problem != null ? 0xFFFF9A7A : 0xFFB8A888);
			graphics.pose().popMatrix();
			line += 8;
		}
		boolean ready = problem == null;
		boolean over = ready && begin(mouseX, mouseY);
		graphics.fill(x, top + HEIGHT - 20, x + 130, top + HEIGHT - 6, over ? 0xFF9A7A3A : ready ? 0xFF6E5428 : 0xFF332C30);
		SinScreen.frame(graphics, x, top + HEIGHT - 20, 130, 14, ready ? 0xFFFFE9A8 : 0xFF5A4E44);
		graphics.centeredText(font, Component.translatable("screen.projectmagus.dawn." + looking.action(minecraft.player)), x + 65, top + HEIGHT - 17, ready ? 0xFFFFF4D8 : 0xFF7A6E60);
	}

	private int words(GuiGraphicsExtractor graphics, Component text, int x, int y, int colour) {
		for (FormattedCharSequence line : font.split(text, 182)) {
			graphics.text(font, line, x, y, colour);
			y += 10;
		}
		return y;
	}

	private DawnRite at(double mx, double my) {
		int row = (int) Math.floor((my - top - 24) / ROW);
		return mx >= left + 8 && mx < left + 108 && row >= 0 && row < DawnRite.ALL.length ? DawnRite.ALL[row] : null;
	}

	private boolean begin(double mx, double my) {
		return mx >= left + 118 && mx < left + 248 && my >= top + HEIGHT - 20 && my < top + HEIGHT - 6;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		DawnRite rite = at(event.x(), event.y());
		if (rite != null) {
			looking = rite;
			return true;
		}
		if (begin(event.x(), event.y())) {
			if (looking.problem(minecraft.player) == null) {
				ClientPlayNetworking.send(new MagusNetworking.Vowing(circle, looking.ordinal()));
				onClose();
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
