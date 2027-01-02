package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.duel.Ladder;
import flopfleee.projectmagus.duel.Rank;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** The grimoire page that says who is best: your own standing on the left, everybody on the right. */
public class LadderScreen extends Screen {
	private static final int WIDTH = 396;
	private static final int HEIGHT = 238;
	private static final int ROW = 17;
	private static final int ROWS = 11;
	private static final int LIST = 140;
	private static List<Ladder.Entry> top = List.of();
	private static boolean heard;
	private int scroll;
	private float fit = 1;
	private int left;
	private int topY;

	public LadderScreen() {
		super(Component.translatable("screen.projectmagus.grimoire"));
	}

	public static void receive(MagusNetworking.LadderPage page) {
		top = page.top();
		heard = true;
		if (page.open()) {
			Minecraft.getInstance().gui.setScreen(new LadderScreen());
		}
	}

	public static Identifier badge(Rank rank) {
		return flopfleee.projectmagus.ProjectMagus.id("textures/rank/" + rank.id() + ".png");
	}

	@Override
	protected void init() {
		fit = Math.min(1, (width - 2) / (WIDTH + 4F));
		left = Math.round((width / fit - WIDTH) / 2);
		topY = Math.round((height / fit - HEIGHT) / 2);
		ClientPlayNetworking.send(new MagusNetworking.AskLadder());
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
		graphics.fill(left - 2, topY - 2, left + WIDTH + 2, topY + HEIGHT + 2, 0xFF6B4A23);
		graphics.fill(left - 1, topY - 1, left + WIDTH + 1, topY + HEIGHT + 1, 0xFFC79A4B);
		graphics.fillGradient(left, topY, left + WIDTH, topY + HEIGHT, 0xFF1B1428, 0xFF0D0A16);
		graphics.text(font, title, left + 12, topY + 8, 0xFFF0D59A);
		GrimoireTabs.draw(graphics, font, GrimoireTabs.RANKS, left + WIDTH - 10, topY + 5, mouseX, mouseY);
		int place = -1;
		for (int i = 0; i < top.size(); i++) {
			if (top.get(i).id().equals(minecraft.player.getUUID())) {
				place = i;
			}
		}
		mine(graphics, place < 0 ? null : top.get(place), place + 1);
		list(graphics);
	}

	private void mine(GuiGraphicsExtractor graphics, Ladder.Entry me, int place) {
		int x = left + 10;
		int y = topY + 26;
		int wide = LIST - 20;
		Rank rank = me == null ? Rank.NOVICE : me.rank();
		graphics.fillGradient(x, y, x + wide, topY + HEIGHT - 10, Draw.alpha(rank.colour, 0.2F), 0xFF120D1E);
		int middle = x + wide / 2;
		graphics.blit(RenderPipelines.GUI_TEXTURED, badge(rank), middle - 24, y + 6, 0, 0, 48, 48, 64, 64, 64, 64, me == null ? 0xFF8A8098 : 0xFFFFFFFF);
		graphics.centeredText(font, rank.title(), middle, y + 58, 0xFF000000 | rank.colour);
		if (me == null) {
			int line = y + 76;
			for (var text : font.split(Component.translatable("screen.projectmagus.ladder.none"), (int) ((wide - 12) / 0.75F))) {
				small(graphics, text, x + 6, line, 0xFFB8AEC8);
				line += 8;
			}
			return;
		}
		graphics.centeredText(font, Component.translatable("screen.projectmagus.ladder.rating", me.score()), middle, y + 72, 0xFFF0D59A);
		Rank next = rank.next();
		int bar = wide - 20;
		if (next != null) {
			float done = Mth.clamp((float) (me.score() - Math.max(rank.from, 700)) / (next.from - Math.max(rank.from, 700)), 0, 1);
			graphics.fill(x + 9, y + 85, x + 11 + bar, y + 91, 0xFF3A2F55);
			graphics.fill(x + 10, y + 86, x + 10 + Math.round(bar * done), y + 90, 0xFF000000 | next.colour);
			small(graphics, Component.translatable("screen.projectmagus.ladder.next", next.from - me.score(), next.title()).getVisualOrderText(), x + 10, y + 95, 0xFFB8AEC8);
		} else {
			small(graphics, Component.translatable("screen.projectmagus.ladder.highest").getVisualOrderText(), x + 10, y + 86, 0xFFB8AEC8);
		}
		int line = y + 112;
		for (Component text : new Component[] {
				Component.translatable("screen.projectmagus.ladder.place", place),
				Component.translatable("screen.projectmagus.ladder.record", me.wins(), me.losses()),
				Component.translatable(me.streak() >= 0 ? "screen.projectmagus.ladder.winning" : "screen.projectmagus.ladder.losing", Math.abs(me.streak())),
				Component.translatable("screen.projectmagus.ladder.best", me.best())}) {
			graphics.text(font, text, x + 10, line, 0xFFD6CCE8);
			line += 13;
		}
	}

	private void list(GuiGraphicsExtractor graphics) {
		int x = left + LIST;
		int right = left + WIDTH - 10;
		int y = topY + 26;
		if (top.isEmpty()) {
			if (heard) {
				int line = y + 60;
				for (var text : font.split(Component.translatable("screen.projectmagus.ladder.empty"), right - x - 30)) {
					graphics.text(font, text, x + 15, line, 0xFF9C8FB8);
					line += 11;
				}
			}
			return;
		}
		scroll = Mth.clamp(scroll, 0, Math.max(0, top.size() - ROWS));
		for (int i = scroll; i < Math.min(top.size(), scroll + ROWS); i++) {
			Ladder.Entry entry = top.get(i);
			Rank rank = entry.rank();
			int ry = y + (i - scroll) * (ROW + 1);
			boolean me = entry.id().equals(minecraft.player.getUUID());
			graphics.fillGradient(x, ry, right, ry + ROW, Draw.alpha(rank.colour, me ? 0.34F : 0.15F), me ? 0xFF2A2140 : 0xFF150F22);
			if (me) {
				graphics.fill(x, ry, x + 2, ry + ROW, 0xFFF0D59A);
			}
			String number = String.valueOf(i + 1);
			graphics.text(font, number, x + 20 - font.width(number), ry + 5, i == 0 ? 0xFFFFD76A : i == 1 ? 0xFFD8E0EA : i == 2 ? 0xFFD79A62 : 0xFF9C8FB8);
			graphics.blit(RenderPipelines.GUI_TEXTURED, badge(rank), x + 24, ry + 1, 0, 0, 15, 15, 64, 64, 64, 64, 0xFFFFFFFF);
			graphics.text(font, entry.name(), x + 43, ry + 5, 0xFFF6F0FF);
			small(graphics, rank.title().getVisualOrderText(), x + 143, ry + 6, 0xFF000000 | rank.colour);
			small(graphics, Component.translatable("screen.projectmagus.ladder.short", entry.wins(), entry.losses()).getVisualOrderText(), x + 187, ry + 6, 0xFF9C8FB8);
			String score = String.valueOf(entry.score());
			graphics.text(font, score, right - 6 - font.width(score), ry + 5, 0xFFF0D59A);
		}
		if (top.size() > ROWS) {
			int tall = ROWS * (ROW + 1);
			int knob = Math.max(12, tall * ROWS / top.size());
			int at = y + (tall - knob) * scroll / (top.size() - ROWS);
			graphics.fill(right + 2, y, right + 4, y + tall, 0xFF2A2140);
			graphics.fill(right + 2, at, right + 4, at + knob, 0xFF9C8FB8);
		}
	}

	private void small(GuiGraphicsExtractor graphics, net.minecraft.util.FormattedCharSequence text, int x, int y, int colour) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(0.75F, 0.75F);
		graphics.text(font, text, 0, 0, colour);
		graphics.pose().popMatrix();
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double up) {
		scroll -= (int) Math.signum(up);
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		GrimoireTabs clicked = GrimoireTabs.at(GrimoireTabs.RANKS, left + WIDTH - 10, topY + 5, event.x() / fit, event.y() / fit);
		if (clicked != null) {
			if (clicked != GrimoireTabs.RANKS) {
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
