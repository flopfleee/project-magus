package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.arena.Pad;
import flopfleee.projectmagus.client.fx.ClashFx;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.entity.ClashEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Who is winning a clash, and what to do about it. */
public final class ClashHud {
	private static final int WIDE = 190;
	private static long lastPress;

	private ClashHud() {
	}

	/** The button went down, so the bar should jump. */
	public static void pressed() {
		lastPress = System.currentTimeMillis();
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		ClashEntity clash = ClashFx.mine();
		if (clash == null || minecraft.player == null) {
			return;
		}
		Font font = minecraft.font;
		boolean first = clash.getOwner() == minecraft.player;
		float partial = delta.getGameTimeDeltaPartialTick(false);
		float power = Mth.lerp(partial, clash.powerOld, clash.power()) * (first ? 1 : -1);
		int mine = clash.spell(first).colour;
		int theirs = clash.spell(!first).colour;
		float kick = Mth.clamp(1 - (System.currentTimeMillis() - lastPress) / 110F, 0, 1);
		boolean frenzy = clash.tickCount > ClashEntity.FRENZY;
		int left = (graphics.guiWidth() - WIDE) / 2;
		int top = graphics.guiHeight() / 2 - 58 + (frenzy ? (clash.tickCount % 2 == 0 ? 1 : -1) : 0);
		int grow = Math.round(kick * 2);
		int split = left + Math.round(WIDE * (power + 1) / 2);
		graphics.fill(left - 2, top - 2 - grow, left + WIDE + 2, top + 10 + grow, 0xD0100C18);
		graphics.fillGradient(left, top - grow, split, top + 8 + grow, 0xFF000000 | Draw.mix(mine, 0xFFFFFF, 0.35F + 0.5F * kick), 0xFF000000 | mine);
		graphics.fillGradient(split, top - grow, left + WIDE, top + 8 + grow, 0xFF000000 | Draw.mix(theirs, 0x000000, 0.25F), 0xFF000000 | Draw.mix(theirs, 0x000000, 0.55F));
		graphics.fill(split - 1, top - 4 - grow, split + 2, top + 12 + grow, 0xFFFFFFFF);
		graphics.fill(left + WIDE / 2, top + 9 + grow, left + WIDE / 2 + 1, top + 13 + grow, 0x80FFFFFF);
		// How long is left, along the bottom.
		float time = Mth.clamp(1 - (clash.tickCount + partial) / ClashEntity.LASTS, 0, 1);
		int half = Math.round(WIDE * time / 2);
		graphics.fill(left + WIDE / 2 - half, top + 14, left + WIDE / 2 + half, top + 15, frenzy ? 0xFFFF6A4A : 0xA0FFFFFF);
		graphics.pose().pushMatrix();
		graphics.pose().translate(graphics.guiWidth() / 2F, top - 24);
		float big = 1.7F + 1.6F * Math.max(0, 1 - (clash.tickCount + partial) / 5);
		graphics.pose().scale(big, big);
		graphics.centeredText(font, Component.translatable("hud.projectmagus.clash"), 0, 0, 0xFFFFF0C0);
		graphics.pose().popMatrix();
		Component button = Pad.current.inUse() ? Component.translatable("hud.projectmagus.clash.any") : minecraft.options.keyAttack.getTranslatedKeyMessage();
		boolean on = clash.tickCount / 2 % 2 == 0;
		graphics.centeredText(font, Component.translatable("hud.projectmagus.clash.mash", button), graphics.guiWidth() / 2, top + 19, on ? 0xFFFFFFFF : 0xFFFFC94A);
	}
}
