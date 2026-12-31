package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.Rite;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import flopfleee.projectmagus.ProjectMagus;

/** What the circle is offering, and what it wants for it. */
public class RiteScreen extends Screen {
	private static final int WIDTH = 300;
	private static final int HEIGHT = 184;
	private static final int ROW = 19;
	private static final Identifier STAR = ProjectMagus.id("textures/fx/blood_circle.png");
	private final int circle;
	private Rite looking = Rite.TITHE;
	private int left;
	private int top;

	public RiteScreen(int circle) {
		super(Component.translatable("screen.projectmagus.rites"));
		this.circle = circle;
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		for (Rite rite : Rite.ALL) {
			if (rite.open(minecraft.player)) {
				looking = rite;
				break;
			}
		}
	}

	private boolean ready() {
		return looking.open(minecraft.player) && looking.affordable(minecraft.player);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF3A0C10);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFF9A2A20);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF14080C, 0xFF2A070A);
		graphics.pose().pushMatrix();
		graphics.pose().translate(left + 205, top + 96);
		graphics.pose().rotate(System.currentTimeMillis() % 1_000_000L / 9000F);
		graphics.blit(RenderPipelines.GUI_TEXTURED, STAR, -80, -80, 0, 0, 160, 160, 512, 512, 512, 512, 0x50C01828);
		graphics.pose().popMatrix();
		graphics.text(font, title, left + 10, top + 8, 0xFFF0B090);
		for (Rite rite : Rite.ALL) {
			int y = top + 24 + rite.ordinal() * ROW;
			boolean open = rite.open(minecraft.player);
			boolean over = at(mouseX, mouseY) == rite;
			graphics.fill(left + 8, y, left + 108, y + ROW - 3, rite == looking ? 0xFF5A1418 : over ? 0xFF3A1014 : 0xFF1C0A0E);
			SinScreen.frame(graphics, left + 8, y, 100, ROW - 3, rite == looking ? 0xFFFFB090 : 0xFF4A1A1C);
			graphics.text(font, open ? rite.title() : rite.title().copy().withStyle(style -> style.withColor(0x6A3A3C)), left + 13, y + 4, 0xFFE8D0C8);
		}
		int x = left + 118;
		int y = top + 26;
		graphics.text(font, looking.title(), x, y, 0xFFFFE0C0);
		y += 13;
		y = words(graphics, looking.pact != null ? looking.pact.text("gift") : Component.translatable("rite.projectmagus." + looking.id() + ".gift"), x, y, 0xFFE8D0C8) + 3;
		if (looking.pact != null) {
			y = words(graphics, Component.translatable("screen.projectmagus.rites.cost", looking.pact.text("price")), x, y, 0xFFFF7A60) + 3;
		}
		if (looking.shards > 0) {
			y = words(graphics, Component.translatable("screen.projectmagus.rites.shards", looking.shards), x, y, 0xFFFFA060) + 3;
		}
		boolean paid = looking.affordable(minecraft.player);
		words(graphics, Component.translatable("screen.projectmagus.rites.price", looking.price(minecraft.player)), x, y + 2, paid ? 0xFF9AE0A0 : 0xFFE05050);
		int line = top + HEIGHT - 42;
		for (FormattedCharSequence text : font.split(Component.translatable("screen.projectmagus.rites.warning"), 225)) {
			graphics.pose().pushMatrix();
			graphics.pose().translate(x, line);
			graphics.pose().scale(0.75F, 0.75F);
			graphics.text(font, text, 0, 0, 0xFFA06860);
			graphics.pose().popMatrix();
			line += 8;
		}
		boolean over = begin(mouseX, mouseY) && ready();
		graphics.fill(x, top + HEIGHT - 22, x + 84, top + HEIGHT - 8, over ? 0xFF9A1C20 : ready() ? 0xFF6A1418 : 0xFF241014);
		SinScreen.frame(graphics, x, top + HEIGHT - 22, 84, 14, ready() ? 0xFFFFB090 : 0xFF4A1A1C);
		graphics.centeredText(font, Component.translatable("screen.projectmagus.rites.begin"), x + 42, top + HEIGHT - 19, ready() ? 0xFFFFE0C0 : 0xFF6A3A3C);
	}

	private int words(GuiGraphicsExtractor graphics, Component text, int x, int y, int colour) {
		for (FormattedCharSequence line : font.split(text, 172)) {
			graphics.text(font, line, x, y, colour);
			y += 10;
		}
		return y;
	}

	private Rite at(double mx, double my) {
		int row = (int) Math.floor((my - top - 24) / ROW);
		return mx >= left + 8 && mx < left + 108 && row >= 0 && row < Rite.ALL.length ? Rite.ALL[row] : null;
	}

	private boolean begin(double mx, double my) {
		return mx >= left + 118 && mx < left + 202 && my >= top + HEIGHT - 22 && my < top + HEIGHT - 8;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		Rite rite = at(event.x(), event.y());
		if (rite != null) {
			looking = rite;
			return true;
		}
		if (begin(event.x(), event.y())) {
			if (ready()) {
				ClientPlayNetworking.send(new MagusNetworking.Swear(circle, looking.ordinal()));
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
