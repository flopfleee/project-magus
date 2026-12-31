package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.arena.Pad;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.fx.UltimateFx;
import flopfleee.projectmagus.magic.School;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The school's emblem filling up beside the spells, and its name across the screen when somebody lets one go. */
final class UltimateHud {
	private static final int SIZE = 26;

	private UltimateHud() {
	}

	/** @param right where the spells start */
	static void emblem(GuiGraphicsExtractor graphics, int right, int bottom) {
		Minecraft minecraft = Minecraft.getInstance();
		School school = School.of(minecraft.player);
		if (school == null) {
			return;
		}
		int x = right - SIZE - 4 - (Pad.current.inUse() ? 16 : 0);
		int y = bottom - SIZE - 9;
		float full = Mth.clamp(ClientMagic.fervour / School.FULL, 0, 1);
		int rows = Math.round(64 * full);
		graphics.blit(RenderPipelines.GUI_TEXTURED, school.emblem(), x, y, 0, 0, SIZE, SIZE, 64, 64, 64, 64, 0xC0383444);
		if (rows > 0) {
			int up = Math.round(SIZE * full);
			graphics.blit(RenderPipelines.GUI_TEXTURED, school.emblem(), x, y + SIZE - up, 0, 64 - rows, SIZE, up, 64, rows, 64, 64, 0xFFFFFFFF);
		}
		if (full >= 1) {
			float beat = 0.5F + 0.5F * Mth.sin(System.currentTimeMillis() % 100000 / 130F);
			int grow = Math.round(3 + 2 * beat);
			graphics.blit(RenderPipelines.GUI_TEXTURED, school.emblem(), x - grow, y - grow, 0, 0, SIZE + grow * 2, SIZE + grow * 2, 64, 64, 64, 64, Draw.alpha(0xFFFFFF, 0.35F * (1 - beat) + 0.1F));
			Component key = Pad.current.inUse() ? Pad.current.ultimate() : MagusKeys.ULTIMATE.getTranslatedKeyMessage();
			graphics.centeredText(minecraft.font, key, x + SIZE / 2, y + SIZE, 0xFFFFFFFF);
		} else {
			graphics.centeredText(minecraft.font, (int) (full * 100) + "%", x + SIZE / 2, y + SIZE, 0xFFB9A9D6);
		}
	}

	static void announce(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		float age = (System.currentTimeMillis() - UltimateFx.at) / 50F;
		if (UltimateFx.announced == null || age > 44 || DuelCamera.active()) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		float in = Draw.easeOut(age / 7);
		float fade = Mth.clamp((44 - age) / 9, 0, 1);
		int colour = UltimateFx.announced.colour;
		int middle = graphics.guiWidth() / 2;
		int y = graphics.guiHeight() / 4;
		int half = Math.round(150 * in);
		graphics.fillGradient(middle - half, y - 12, middle + half, y + 14, Draw.alpha(0x0A0612, 0.75F * fade), Draw.alpha(Draw.mix(colour, 0x000000, 0.7F), 0.75F * fade));
		graphics.fill(middle - half, y - 13, middle + half, y - 12, Draw.alpha(colour, fade));
		graphics.fill(middle - half, y + 14, middle + half, y + 15, Draw.alpha(colour, fade));
		if (fade < 0.05F) {
			return;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate(middle, y);
		float big = 2.1F + 2.2F * (1 - in);
		graphics.pose().scale(big, big);
		graphics.centeredText(font, UltimateFx.announced.title(), 0, -4, Draw.alpha(Draw.mix(colour, 0xFFFFFF, 0.55F), fade * in));
		graphics.pose().popMatrix();
		if (!UltimateFx.by.getString().isEmpty()) {
			graphics.centeredText(font, UltimateFx.by, middle, y + 18, Draw.alpha(0xE8E0F8, fade));
		}
	}
}
