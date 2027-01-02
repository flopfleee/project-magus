package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.crossing.CardGame;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.MagusNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/** The gambler's table. */
public class CardScreen extends Screen {
	private static final int WIDTH = 236, HEIGHT = 168;
	private MagusNetworking.Cards cards;
	private long turned;
	private int left, top;

	private CardScreen(MagusNetworking.Cards cards) {
		super(Component.translatable("screen.projectmagus.cards"));
		this.cards = cards;
		turned = Util.getMillis();
	}

	public static void show(MagusNetworking.Cards cards) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gui.screen() instanceof CardScreen open) {
			if (open.cards.card() != cards.card() || open.cards.round() != cards.round()) {
				open.turned = Util.getMillis();
			}
			open.cards = cards;
			open.rebuildWidgets();
		} else {
			minecraft.gui.setScreen(new CardScreen(cards));
		}
	}

	private void say(int what, int stake) {
		ClientPlayNetworking.send(new MagusNetworking.CardsDo(what, stake));
	}

	private void button(String key, int x, int wide, Runnable press, Object... with) {
		addRenderableWidget(Button.builder(Component.translatable("screen.projectmagus.cards." + key, with), b -> press.run()).bounds(left + x, top + HEIGHT - 28, wide, 20).build());
	}

	@Override
	protected void init() {
		left = (width - WIDTH) / 2;
		top = (height - HEIGHT) / 2;
		if (cards.state() == CardGame.PLAYING) {
			button("higher", 10, 68, () -> say(CardGame.HIGHER, 0));
			button("lower", 84, 68, () -> say(CardGame.LOWER, 0));
			if (cards.round() > 0) {
				button("take", 158, 68, () -> say(CardGame.TAKE, 0), cards.pot());
			}
		} else {
			for (int i = 0; i < CardGame.STAKES.length; i++) {
				int stake = i;
				button("stake", 10 + 74 * i, 68, () -> say(CardGame.STAKE, stake), CardGame.STAKES[i]);
			}
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		super.extractBackground(graphics, mouseX, mouseY, partial);
		// Green cloth, with a wooden edge.
		graphics.fill(left - 5, top - 5, left + WIDTH + 5, top + HEIGHT + 5, 0xFF2A1812);
		graphics.fillGradient(left - 4, top - 4, left + WIDTH + 4, top + HEIGHT + 4, 0xFF8A5A38, 0xFF5E3A26);
		graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFF2A1812);
		graphics.fillGradient(left, top, left + WIDTH, top + HEIGHT, 0xFF1E5A4A, 0xFF12382F);
		graphics.centeredText(font, title, left + WIDTH / 2, top + 7, 0xFFFFE0A0);
		float k = Mth.clamp((Util.getMillis() - turned) / 260F, 0, 1);
		int y = top + 24;
		if (cards.last() > 0) {
			card(graphics, cards.last(), left + WIDTH / 2 - 76, y + 4, 1, 0xFFB0B0B0);
		}
		if (cards.card() > 0) {
			card(graphics, k < 0.5F ? 0 : cards.card(), left + WIDTH / 2 - 20, y, Math.abs(1 - 2 * k), 0xFFFFFFFF);
		} else {
			card(graphics, 0, left + WIDTH / 2 - 20, y, 1, 0xFFFFFFFF);
		}
		for (int i = 0; i < 3; i++) {
			card(graphics, 0, left + WIDTH / 2 + 36 + i * 2, y + 4 - i, 1, 0xFFFFFFFF);
		}
		String line = switch (cards.state()) {
			case CardGame.PLAYING -> cards.round() == 0 ? "start" : "right";
			case CardGame.LOST -> "lost";
			case CardGame.TOOK -> "took";
			case CardGame.WON -> "won";
			default -> "waiting";
		};
		graphics.centeredText(font, Component.translatable("screen.projectmagus.cards.say." + line, cards.pot()), left + WIDTH / 2, top + 88, cards.state() == CardGame.LOST && k > 0.5F ? 0xFFFF9080 : 0xFFF0E8D0);
		// How many more he'll stand for.
		for (int i = 0; i < CardGame.ROUNDS; i++) {
			int x = left + WIDTH / 2 - CardGame.ROUNDS * 9 + i * 18, at = top + 102;
			graphics.fill(x, at, x + 16, at + 16, 0x60000000);
			if (i < cards.round()) {
				graphics.item(new ItemStack(i == CardGame.ROUNDS - 1 ? MagusItems.LUCKY_PENNY : MagusItems.PENNY), x, at);
			}
		}
		int purse = minecraft.player == null ? 0 : minecraft.player.getInventory().countItem(MagusItems.PENNY);
		graphics.text(font, Component.translatable("screen.projectmagus.cards.purse", purse), left + 10, top + HEIGHT - 42, 0xFFE8C890);
		if (cards.state() == CardGame.PLAYING) {
			Component pot = Component.translatable("screen.projectmagus.cards.pot", cards.pot());
			graphics.text(font, pot, left + WIDTH - 10 - font.width(pot), top + HEIGHT - 42, 0xFFFFE0A0);
		}
	}

	private static void card(GuiGraphicsExtractor graphics, int which, int x, int y, float wide, int tint) {
		int w = Math.max(1, Math.round(40 * wide));
		graphics.blit(RenderPipelines.GUI_TEXTURED, ProjectMagus.id("textures/gui/cards/" + (which == 0 ? "back" : which) + ".png"), x + (40 - w) / 2, y, 0, 0, w, 56, 40, 56, 40, 56, tint);
	}

	@Override
	public void onClose() {
		say(CardGame.LEAVE, 0);
		super.onClose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
