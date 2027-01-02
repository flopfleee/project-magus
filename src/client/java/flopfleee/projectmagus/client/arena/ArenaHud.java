package flopfleee.projectmagus.client.arena;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.duel.Match2D;
import flopfleee.projectmagus.magic.Ringcraft;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Health bars along the top, the clock between them, and the big words. The ordinary hearts and hotbar step aside. */
public final class ArenaHud {
	private static final int INK = 0xD0100C18;
	private static final int[][] COLOURS = {{0xFFFFC457, 0xFFE8743A}, {0xFF8FE3FF, 0xFF4C7BF0}};

	private ArenaHud() {
	}

	public static void init() {
		for (Identifier id : List.of(VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.ARMOR_BAR, VanillaHudElements.HEALTH_BAR, VanillaHudElements.FOOD_BAR,
				VanillaHudElements.AIR_BAR, VanillaHudElements.INFO_BAR, VanillaHudElements.INFO_BAR_FOREGROUND, VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.HELD_ITEM_TOOLTIP,
				VanillaHudElements.MOB_EFFECTS, VanillaHudElements.SPECTATOR_MENU, VanillaHudElements.SPECTATOR_TOOLTIP, VanillaHudElements.BOSS_BAR)) {
			HudElementRegistry.replaceElement(id, original -> (graphics, delta) -> {
				if (!Fight2D.active()) {
					original.extractRenderState(graphics, delta);
				}
			});
		}
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ProjectMagus.id("arena"), ArenaHud::draw);
	}

	private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (!Fight2D.active() || Fight2D.phase() == Match2D.Phase.SELECT) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;
		float partial = delta.getGameTimeDeltaPartialTick(false);
		int middle = graphics.guiWidth() / 2;
		int width = Math.min(middle - 34, 230);
		bar(graphics, font, 0, middle - 22 - width, width, partial);
		bar(graphics, font, 1, middle + 22, width, partial);
		meters(graphics, font, partial);

		// The clock.
		int seconds = Mth.ceil(Fight2D.clock / 20F);
		boolean hurry = !Fight2D.practising() && seconds <= 10 && Fight2D.phase() == Match2D.Phase.FIGHT;
		for (int i = 0; i < 11; i++) {
			int half = 19 - Math.abs(i - 5) / 2;
			graphics.fill(middle - half, 8 + i * 2, middle + half, 10 + i * 2, INK);
		}
		scaled(graphics, font, Component.literal(Fight2D.clock < 0 ? "\u221E" : String.valueOf(seconds)), middle, 19, hurry && Fight2D.clock / 5 % 2 == 0 ? 2.3F : 2, hurry ? 0xFFFF5A48 : 0xFFF6F0FF);

		if (Fight2D.practising()) {
			practice(graphics, font);
		}
		if (Fight2D.banner != null) {
			banner(graphics, font, partial);
		}
	}

	private static final String[] DRILLS = {"stand", "block", "low", "guess", "jump", "attack", "reset"};

	/** What the number keys do, down the right, and what the last combo came to under the dummy's name. */
	private static void practice(GuiGraphicsExtractor graphics, Font font) {
		var practice = Fight2D.practice;
		int right = graphics.guiWidth() - 8;
		int y = 58;
		int wide = 0;
		for (String drill : DRILLS) {
			wide = Math.max(wide, font.width(Component.translatable("arena.projectmagus.drill." + drill)));
		}
		int left = right - wide - 20;
		graphics.fill(left - 4, y - 4, right + 4, y + DRILLS.length * 11 + 14, 0x90100C18);
		for (int i = 0; i < DRILLS.length; i++) {
			boolean on = i == practice.drill();
			if (on) {
				graphics.fill(left - 4, y - 2, right + 4, y + 9, 0x508CF08A);
			}
			graphics.text(font, String.valueOf(i + 1), left, y, on ? 0xFF8CF08A : 0xFFFFC457);
			graphics.text(font, Component.translatable("arena.projectmagus.drill." + DRILLS[i]), left + 12, y, on ? 0xFFFFFFFF : 0xFFB9A9D6);
			y += 11;
		}
		Component leave = Component.literal("/magus 2d stop");
		graphics.text(font, leave, right - font.width(leave), y + 2, 0xFF8F83A8);

		if (practice.hits() > 0) {
			String gap = practice.hits() < 2 ? "" : practice.gap() == 0 ? "true" : "gap";
			Component last = Component.translatable("arena.projectmagus.last", practice.hits(), String.format(java.util.Locale.ROOT, "%.1f", practice.damage()));
			Component best = Component.translatable("arena.projectmagus.best", practice.bestHits(), String.format(java.util.Locale.ROOT, "%.1f", practice.bestDamage()));
			int x = 8;
			int from = (int) (graphics.guiHeight() * 0.3F) + 24; // under the running count
			graphics.text(font, last, x, from, 0xFFF6F0FF);
			if (!gap.isEmpty()) {
				Component verdict = Component.translatable("entity.projectmagus.training_dummy." + gap, practice.gap());
				graphics.text(font, verdict, x, from + 11, practice.gap() == 0 ? 0xFF8CF08A : practice.gap() <= 4 ? 0xFFFFD966 : 0xFFFF7A7A);
			}
			graphics.text(font, best, x, from + 22, 0xFFFFC457);
		}
	}

	private static void bar(GuiGraphicsExtractor graphics, Font font, int side, int x, int width, float partial) {
		LivingEntity fighter = Fight2D.fighter(side);
		float health = fighter == null ? Fight2D.TRAIL[side] : Fight2D.health(fighter);
		float trail = Mth.lerp(partial, Fight2D.TRAIL_OLD[side], Fight2D.TRAIL[side]);
		int top = 11;
		int height = 11;
		// Full at the clock and running out towards it, with ends cut on a slant.
		for (int row = -1; row <= height; row++) {
			int slant = (side == 0 ? -1 : 1) * (row / 2);
			int left = x + slant;
			boolean edge = row == -1 || row == height;
			graphics.fill(left - 1, top + row, left + width + 1, top + row + 1, edge ? 0xFFE9DDFF : INK);
			if (edge) {
				continue;
			}
			graphics.fill(left - 1, top + row, left, top + row + 1, 0xFFE9DDFF);
			graphics.fill(left + width, top + row, left + width + 1, top + row + 1, 0xFFE9DDFF);
			int lost = Math.round(width * trail);
			int kept = Math.round(width * health);
			int shade = 0xFF000000 | Draw.mix(COLOURS[side][0] & 0xFFFFFF, COLOURS[side][1] & 0xFFFFFF, (float) row / height);
			if (health < 0.25F && Fight2D.phase() == Match2D.Phase.FIGHT && Minecraft.getInstance().player.tickCount / 4 % 2 == 0) {
				shade = 0xFFFF4A3C;
			}
			if (side == 0) {
				graphics.fill(left + width - lost, top + row, left + width, top + row + 1, 0xFFB8304A);
				graphics.fill(left + width - kept, top + row, left + width, top + row + 1, shade);
			} else {
				graphics.fill(left, top + row, left + lost, top + row + 1, 0xFFB8304A);
				graphics.fill(left, top + row, left + kept, top + row + 1, shade);
			}
		}
		Component name = side == 0 ? Fight2D.arena().firstName() : Fight2D.arena().secondName();
		int nameY = top + height + 9;
		// Stamina, in two halves, tucked under the health.
		int stamina = Fight2D.stamina(side);
		boolean winded = (Fight2D.flags(side) & MagusNetworking.ArenaMeters.WINDED) != 0;
		int half = width / 3;
		for (int i = 0; i < 2; i++) {
			int from = side == 0 ? x + width - 7 - (i + 1) * (half + 2) : x + 9 + i * (half + 2);
			int full = Mth.clamp(half * (stamina - i * Ringcraft.BAR) / Ringcraft.BAR, 0, half);
			graphics.fill(from - 1, top + height + 2, from + half + 1, top + height + 6, INK);
			int start = side == 0 ? from + half - full : from;
			graphics.fill(start, top + height + 3, start + full, top + height + 5, winded ? 0xFF8A6A6A : full == half ? 0xFF8CF08A : 0xFF5FA868);
		}
		int slant = height / 2;
		graphics.text(font, name, side == 0 ? x - slant : x + width + slant - font.width(name), nameY, 0xFFF6F0FF);
		int wins = side == 0 ? Fight2D.firstWins : Fight2D.secondWins;
		for (int i = 0; i < 2 && !Fight2D.practising(); i++) {
			int cx = side == 0 ? x + width - slant - 5 - i * 13 : x + slant + 5 + i * 13;
			gem(graphics, cx, nameY + 3, 5, 0xFFE9DDFF);
			gem(graphics, cx, nameY + 3, 4, i < wins ? 0xFFFFC457 : 0xFF241C38);
		}
	}

	/** Three bars of super for each of them in the bottom corners, and a word about whatever they just did. */
	private static void meters(GuiGraphicsExtractor graphics, Font font, float partial) {
		int room = graphics.guiWidth() / 2 - 92 - 12;
		int width = Math.min(room, 132);
		int one = (width - 4) / 3;
		int y = graphics.guiHeight() - 14;
		for (int side = 0; side < 2; side++) {
			int meter = Fight2D.meter(side);
			int left = side == 0 ? 8 : graphics.guiWidth() - 8 - width;
			boolean full = meter >= Ringcraft.METER;
			boolean lit = full && Minecraft.getInstance().player.tickCount / 5 % 2 == 0;
			for (int i = 0; i < 3 && Fight2D.spellsShown(); i++) {
				int from = side == 0 ? left + i * (one + 2) : left + width - one - i * (one + 2);
				int filled = Mth.clamp(one * (meter - i * Ringcraft.BAR) / Ringcraft.BAR, 0, one);
				graphics.fill(from - 1, y - 1, from + one + 1, y + 7, 0xFFE9DDFF);
				graphics.fill(from, y, from + one, y + 6, 0xFF17102A);
				int start = side == 0 ? from : from + one - filled;
				graphics.fill(start, y, start + filled, y + 6, lit ? 0xFFFFFFFF : full ? 0xFFFF4AC8 : filled == one ? 0xFFB56CFF : 0xFF6A48B8);
			}
			Component call = Fight2D.CALLS[side];
			if (call != null) {
				float age = Fight2D.CALL_AGE[side] + partial;
				float fade = Mth.clamp((34 - age) / 8, 0, 1);
				float slide = 14 * Math.max(0, 1 - age / 4);
				float big = 1.4F;
				float x = side == 0 ? 10 - slide : graphics.guiWidth() - 10 - font.width(call) * big + slide;
				graphics.pose().pushMatrix();
				graphics.pose().translate(x, graphics.guiHeight() * 0.21F);
				graphics.pose().scale(big, big);
				if (fade > 0.05F) {
					graphics.text(font, call, 0, 0, Draw.alpha(COLOURS[side][0] & 0xFFFFFF, fade));
				}
				graphics.pose().popMatrix();
			}
		}
		// What there is to use, just above the spells.
		boolean throwable = Fight2D.mine(MagusNetworking.ArenaMeters.THROWABLE);
		if (throwable || Fight2D.mine(MagusNetworking.ArenaMeters.WALL)) {
			Component key = Pad.current.inUse() ? Pad.current.use() : Minecraft.getInstance().options.keyInventory.getTranslatedKeyMessage();
			Component hint = Component.translatable("hud.projectmagus.stage." + (throwable ? "throw" : "wall"), key);
			graphics.text(font, hint, (graphics.guiWidth() - font.width(hint)) / 2, graphics.guiHeight() - 44, 0xFFFFE2A8);
		}
	}

	private static void gem(GuiGraphicsExtractor graphics, int x, int y, int radius, int colour) {
		for (int row = -radius; row <= radius; row++) {
			int half = radius - Math.abs(row);
			graphics.fill(x - half, y + row, x + half + 1, y + row + 1, colour);
		}
	}

	private static void scaled(GuiGraphicsExtractor graphics, Font font, Component text, float x, float y, float scale, int colour) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(scale, scale);
		graphics.text(font, text, -font.width(text) / 2, -4, colour);
		graphics.pose().popMatrix();
	}

	/** Slams in from slightly too big, holds, and leaves. */
	private static void banner(GuiGraphicsExtractor graphics, Font font, float partial) {
		float age = Fight2D.bannerAge + partial;
		float in = Mth.clamp(age / 4, 0, 1);
		float out = Mth.clamp((Fight2D.bannerTicks - age) / 7, 0, 1);
		int width = graphics.guiWidth();
		float y = graphics.guiHeight() * 0.27F;
		float fits = (width - 40F) / Math.max(1, font.width(Fight2D.banner));
		float scale = Math.min(fits, 4) * (1 + 0.9F * (1 - in) * (1 - in) + 0.012F * age / 4);
		int band = Math.round(20 * in * Math.min(1, out * 1.5F));
		for (int row = -band; row <= band; row++) {
			float edge = Math.abs(row) > band - 2 ? 1 : 0;
			graphics.fill(0, (int) y + row, width, (int) y + row + 1, edge > 0 ? Draw.alpha(Fight2D.bannerColour, 0.75F * out) : Draw.alpha(0x100C18, 0.62F * out));
		}
		if (out > 0.05F) {
			scaled(graphics, font, Fight2D.banner, width / 2F, y, scale, Draw.alpha(Fight2D.bannerColour, Math.max(0.05F, in * out)));
		}
	}
}
