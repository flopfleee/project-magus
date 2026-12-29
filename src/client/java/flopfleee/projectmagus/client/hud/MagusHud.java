package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.fx.ScreenFx;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Mana, spell slots, and the warning that tells you what is coming, from where, and what answers it. */
public final class MagusHud {
	private static final int SLOT = 22;

	private MagusHud() {
	}

	public static void init() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR, ProjectMagus.id("flash"), (graphics, delta) -> {
			int colour = ScreenFx.flashArgb(delta.getGameTimeDeltaPartialTick(false));
			if (ARGB.alpha(colour) > 2) {
				graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), colour);
			}
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, ProjectMagus.id("spells"), MagusHud::spells);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("combo"), MagusHud::combo);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("threats"), MagusHud::threats);
	}

	private static void icon(GuiGraphicsExtractor graphics, Spell spell, int x, int y, int size, int tint) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x, y, 0, 0, size, size, 32, 32, 32, 32, tint);
	}

	private static void spells(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.player.isSpectator() || DuelCamera.active()) {
			return;
		}
		Spellbook book = Spellbook.of(minecraft.player);
		if (!book.awakened()) {
			return;
		}
		Font font = minecraft.font;
		int left = graphics.guiWidth() - SLOT * 4 - 6;
		int top = graphics.guiHeight() - SLOT * 2 - 14;
		for (int slot = 0; slot < Spellbook.SLOTS; slot++) {
			int x = left + slot % 4 * SLOT;
			int y = top + slot / 4 * SLOT;
			Spell spell = book.inSlot(slot);
			graphics.fill(x, y, x + SLOT - 2, y + SLOT - 2, 0x90100C18);
			if (spell != null) {
				int cooldown = ClientMagic.cooldowns[spell.ordinal()];
				boolean affordable = ClientMagic.mana >= spell.mana;
				icon(graphics, spell, x + 2, y + 2, 16, cooldown > 0 ? 0xFF6A6A78 : affordable ? 0xFFFFFFFF : 0xFF8A5A66);
				if (cooldown > 0) {
					int height = Mth.ceil((SLOT - 2) * Mth.clamp((float) cooldown / spell.cooldown, 0, 1));
					graphics.fill(x, y + SLOT - 2 - height, x + SLOT - 2, y + SLOT - 2, 0x80000000);
					String seconds = cooldown >= 20 ? String.valueOf(Mth.ceil(cooldown / 20F)) : String.format(java.util.Locale.ROOT, ".%d", Math.max(1, cooldown / 2));
					graphics.centeredText(font, seconds, x + 10, y + 6, 0xFFFFFFFF);
				}
				int edge = ClientMagic.READY_FLASH[spell.ordinal()] > 0 ? 0xFFFFFFFF : Draw.alpha(spell.colour, cooldown > 0 ? 0.35F : 0.85F);
				if (spell == Spell.SCARLET_CHAINS && ClientMagic.holding) {
					// Pulses while you are dragging someone: press again to throw.
					boolean on = minecraft.player.tickCount / 3 % 2 == 0;
					outline(graphics, x - 1, y - 1, SLOT, SLOT, on ? 0xFFFFFFFF : 0xFFFF3048);
					edge = 0xFFFFFFFF;
				}
				outline(graphics, x, y, SLOT - 2, SLOT - 2, edge);
			} else {
				outline(graphics, x, y, SLOT - 2, SLOT - 2, 0x40FFFFFF);
			}
			String key = MagusKeys.SLOTS[slot].getTranslatedKeyMessage().getString();
			if (key.length() > 3) {
				key = key.substring(0, 3);
			}
			graphics.text(font, key, x + 1, y + 1, 0xFFE8E0F8);
		}
		int width = SLOT * 4 - 2;
		int barY = top + SLOT * 2 + 1;
		float mana = Mth.lerp(delta.getGameTimeDeltaPartialTick(false), ClientMagic.manaOld, ClientMagic.mana);
		int filled = Mth.clamp((int) (width * mana / Math.max(1, ClientMagic.maxMana)), 0, width);
		graphics.fill(left, barY, left + width, barY + 5, 0xB0100C18);
		graphics.fillGradient(left, barY, left + filled, barY + 5, 0xFF9C7BFF, 0xFF4C2BC8);
		if (ClientMagic.empowered) {
			outline(graphics, left - 1, barY - 1, width + 2, 7, 0xFFFFC94A);
		}
		if (ClientMagic.stagger > 0) {
			graphics.centeredText(font, net.minecraft.network.chat.Component.translatable("hud.projectmagus.staggered"), graphics.guiWidth() / 2, graphics.guiHeight() / 2 + 18, 0xFFFF7A7A);
		}
	}

	private static void combo(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		if (ClientMagic.comboHits < 2 || ClientMagic.comboAge > 50 || DuelCamera.active()) {
			return;
		}
		float age = ClientMagic.comboAge + delta.getGameTimeDeltaPartialTick(false);
		float fade = Mth.clamp((50 - age) / 12, 0, 1);
		float pop = 1.6F + 0.9F * Math.max(0, 1 - age / 4);
		int heat = Draw.mix(0xFFFFFF, ClientMagic.comboHits > 9 ? 0xFF4A3C : 0xFFC94A, Math.min(1, ClientMagic.comboHits / 6F));
		Font font = Minecraft.getInstance().font;
		graphics.pose().pushMatrix();
		graphics.pose().translate(graphics.guiWidth() / 2F + 58, graphics.guiHeight() / 2F - 30);
		graphics.pose().rotate(-0.09F);
		graphics.pose().pushMatrix();
		graphics.pose().scale(pop, pop);
		graphics.text(font, String.valueOf(ClientMagic.comboHits), 0, -4, Draw.alpha(heat, fade));
		graphics.pose().popMatrix();
		int x = (int) (font.width(String.valueOf(ClientMagic.comboHits)) * pop) + 4;
		graphics.text(font, net.minecraft.network.chat.Component.translatable("hud.projectmagus.hits"), x, -3, Draw.alpha(0xF4ECFF, fade));
		graphics.text(font, String.format(java.util.Locale.ROOT, "%.1f", ClientMagic.comboDamage), x, 7, Draw.alpha(0xB9A9D6, fade));
		graphics.pose().popMatrix();
	}

	private static void outline(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int colour) {
		graphics.fill(x, y, x + width, y + 1, colour);
		graphics.fill(x, y + height - 1, x + width, y + height, colour);
		graphics.fill(x, y + 1, x + 1, y + height - 1, colour);
		graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, colour);
	}

	private static void threats(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || ClientMagic.THREATS.isEmpty() || DuelCamera.active()) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		int cx = graphics.guiWidth() / 2;
		int cy = graphics.guiHeight() / 2;
		Spellbook book = Spellbook.of(minecraft.player);
		int row = 0;
		for (ClientMagic.Threat threat : ClientMagic.THREATS) {
			Entity caster = minecraft.level.getEntity(threat.caster);
			if (caster == null) {
				continue;
			}
			float left = Mth.clamp((threat.left - partial) / threat.total, 0, 1);
			boolean urgent = threat.left < 9;
			int colour = urgent ? 0xFFFF4040 : 0xFF000000 | threat.spell.colour;

			// An arrow on a ring round the crosshair points at the danger. A rift strike comes from behind, so point there.
			Vec3 to = threat.spell == Spell.RIFT_STRIKE
					? Vec3.directionFromRotation(0, minecraft.player.getYRot()).scale(-1)
					: caster.position().subtract(minecraft.player.position());
			float bearing = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90 - minecraft.player.getViewYRot(partial);
			graphics.pose().pushMatrix();
			graphics.pose().translate(cx, cy);
			graphics.pose().rotate(bearing * Mth.DEG_TO_RAD);
			int reach = 30 + Mth.ceil(left * 14);
			for (int i = 0; i < 6; i++) {
				graphics.fill(-i * 2 - 1, -reach + i, i * 2 + 1, -reach + i + 1, colour);
			}
			graphics.pose().popMatrix();

			// Name, countdown, and the answers you actually have ready.
			int y = cy + 32 + row * 24;
			Font font = minecraft.font;
			icon(graphics, threat.spell, cx - 58, y, 20, 0xFFFFFFFF);
			graphics.text(font, threat.spell.title(), cx - 34, y, colour);
			graphics.fill(cx - 34, y + 11, cx + 26, y + 14, 0xA0100C18);
			graphics.fill(cx - 34, y + 11, cx - 34 + (int) (60 * left), y + 14, colour);
			int x = cx + 32;
			for (Spell counter : threat.spell.counters()) {
				if (book.knows(counter)) {
					boolean ready = ClientMagic.cooldowns[counter.ordinal()] <= 0 && ClientMagic.mana >= counter.mana;
					icon(graphics, counter, x, y + 1, 16, ready ? 0xFFFFFFFF : 0x60808080);
					if (ready) {
						outline(graphics, x - 1, y, 18, 18, urgent ? 0xFFFFFFFF : 0x80FFFFFF);
					}
					x += 20;
				}
			}
			if (++row >= 3) {
				break;
			}
		}
	}
}
