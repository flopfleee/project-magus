package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** What the Open Eye sees: the mana, the spells and the next move of whoever it is resting on. */
public final class GazeHud {
	private static MagusNetworking.Gaze seen;
	private static long at;

	private GazeHud() {
	}

	public static void onGaze(MagusNetworking.Gaze gaze) {
		seen = gaze;
		at = System.currentTimeMillis();
	}

	private static void icon(GuiGraphicsExtractor graphics, Spell spell, int x, int y, int size, int tint) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x, y, 0, 0, size, size, 32, 32, 32, 32, tint);
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		long since = System.currentTimeMillis() - at;
		Minecraft minecraft = Minecraft.getInstance();
		if (seen == null || since > 600 || DuelCamera.active() || minecraft.level == null || !(minecraft.level.getEntity(seen.entity()) instanceof LivingEntity mage)) {
			return;
		}
		Font font = minecraft.font;
		int wide = 122;
		int x = graphics.guiWidth() - wide - 6;
		int y = graphics.guiHeight() / 2 - 40;
		graphics.fill(x, y, x + wide, y + 48, 0xB0140608);
		graphics.fill(x, y, x + 2, y + 48, 0xFFFF7A3A);
		graphics.text(font, mage.getName(), x + 7, y + 4, 0xFFFFD8B8);
		graphics.fill(x + 7, y + 15, x + wide - 5, y + 19, 0xFF100C18);
		graphics.fill(x + 7, y + 15, x + 7 + (int) ((wide - 12) * Mth.clamp(seen.mana() / Math.max(1, seen.maxMana()), 0, 1)), y + 19, 0xFF8A6CFF);
		int shown = 0;
		for (int i = 0; i < seen.slots().length; i++) {
			Spell spell = Spell.byIndex(seen.slots()[i]);
			if (spell == null) {
				continue;
			}
			int sx = x + 7 + shown++ * 14;
			boolean waiting = seen.waits()[i] - since / 50 > 0;
			icon(graphics, spell, sx, y + 23, 12, waiting ? 0xFF4A4450 : 0xFFFFFFFF);
			if (waiting && spell.cooldown > 0) {
				int tall = Mth.ceil(12 * Mth.clamp((float) seen.waits()[i] / spell.cooldown, 0, 1));
				graphics.fill(sx, y + 35 - tall, sx + 12, y + 35, 0x80000000);
			}
		}
		Spell next = Spell.byIndex(seen.next());
		if (next != null) {
			boolean on = System.currentTimeMillis() / 90 % 2 == 0;
			graphics.text(font, next.title(), x + 7, y + 38, on ? 0xFFFFFFFF : 0xFF000000 | Draw.mix(next.colour, 0xFFFFFF, 0.2F));
		}
	}
}
