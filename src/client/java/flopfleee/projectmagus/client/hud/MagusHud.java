package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.arena.Fight2D;
import flopfleee.projectmagus.client.arena.Pad;
import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.fx.ScreenFx;
import flopfleee.projectmagus.magic.MagusTree;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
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
			float dim = DuelCamera.active() ? 0 : flopfleee.projectmagus.client.fx.UltimateFx.dim();
			if (dim > 0) {
				graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), Draw.alpha(0x040208, dim));
			}
			int colour = ScreenFx.flashArgb(delta.getGameTimeDeltaPartialTick(false));
			if (ARGB.alpha(colour) > 2) {
				graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), colour);
			}
		});
		// Not next to the hotbar: Controllable slides that up the screen, and takes anything attached to it along.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ProjectMagus.id("spells"), MagusHud::spells);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ProjectMagus.id("meter"), MagusHud::meter);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("clash"), ClashHud::draw);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("forge"), ForgeHud::draw);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("gloaming"), GloamHud::draw);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("crossing"), CrossHud::draw);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("long_hour"), HourHud::draw);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("ultimate"), UltimateHud::announce);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("gaze"), GazeHud::draw);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("combo"), MagusHud::combo);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, ProjectMagus.id("threats"), MagusHud::threats);
	}

	static final int STARTUP = 0xFF4FC987;
	static final int ACTIVE = 0xFFFF5A5A;
	static final int RECOVERY = 0xFF5A8CFF;

	/** What a given tick of a cast is: which is what fighting game players call frames. */
	static int phase(Spell spell, int tick) {
		return tick < spell.windup ? STARTUP : tick < spell.windup + Math.max(1, spell.active) ? ACTIVE : RECOVERY;
	}

	/** Small, above the spells: what they have sworn to, and whether it still holds. */
	private static void vows(GuiGraphicsExtractor graphics, Minecraft minecraft, int left, int top) {
		var grace = flopfleee.projectmagus.magic.Grace.of(minecraft.player);
		int x = left + SLOT * 4 - 2;
		for (flopfleee.projectmagus.magic.Vow vow : flopfleee.projectmagus.magic.Vow.ALL) {
			if (grace.swore(vow)) {
				x -= 14;
				graphics.blit(RenderPipelines.GUI_TEXTURED, vow.emblem(), x, top - 16, 0, 0, 13, 13, 64, 64, 64, 64, grace.keeps(vow) ? 0xFFFFFFFF : 0xFF5A4440);
			}
		}
		if (!grace.vows().isEmpty()) {
			String points = String.valueOf(grace.points());
			graphics.text(minecraft.font, points, x - 4 - minecraft.font.width(points), top - 13, 0xFFFFE9A8);
		}
	}

	private static void meter(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!ClientMagic.showMeter || minecraft.player == null || DuelCamera.active()) {
			return;
		}
		int width = 180;
		int left = (graphics.guiWidth() - width) / 2;
		int top = graphics.guiHeight() - 82;
		ClientMagic.Meter[] meters = {ClientMagic.foeMeter, ClientMagic.ownMeter};
		for (int row = 0; row < 2; row++) {
			ClientMagic.Meter meter = meters[row];
			int y = top + row * 12;
			graphics.fill(left - 13, y - 1, left + width + 1, y + 10, 0xA0100C18);
			if (meter == null) {
				continue;
			}
			icon(graphics, meter.spell, left - 12, y - 1, 11, 0xFFFFFFFF);
			int total = Math.max(1, meter.spell.totalTicks());
			for (int tick = 0; tick < Math.min(60, total); tick++) {
				boolean done = tick < meter.tick;
				int colour = meter.broken && tick >= meter.tick ? 0xFF3A3444 : phase(meter.spell, tick);
				graphics.fill(left + tick * 3, y, left + tick * 3 + 2, y + 9, done ? colour : Draw.alpha(colour, 0.28F));
			}
			// Whether it's over, in the one number that matters.
			if (meter.tick >= total) {
				graphics.fill(left + Math.min(60, total) * 3 + 1, y, left + Math.min(60, total) * 3 + 2, y + 9, 0xFFFFFFFF);
			}
		}
	}

	private static void icon(GuiGraphicsExtractor graphics, Spell spell, int x, int y, int size, int tint) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, spell.icon(), x, y, 0, 0, size, size, 32, 32, 32, 32, tint);
	}

	private static void spells(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.player.isSpectator() || DuelCamera.active() || !Fight2D.spellsShown()) {
			return;
		}
		Spellbook book = Spellbook.of(minecraft.player);
		if (!book.awakened()) {
			return;
		}
		Font font = minecraft.font;
		// One long row along the bottom in 2D, where a corner might have somebody standing in it.
		int columns = Fight2D.active() ? 8 : 4;
		int rows = Spellbook.SLOTS / columns;
		int left = columns == 8 ? (graphics.guiWidth() - SLOT * 8) / 2 : graphics.guiWidth() - SLOT * 4 - 6;
		int top = graphics.guiHeight() - SLOT * rows - (columns == 8 ? 9 : 14);
		for (int slot = 0; slot < Spellbook.SLOTS; slot++) {
			int x = left + slot % columns * SLOT;
			int y = top + slot / columns * SLOT;
			Spell spell = book.inSlot(slot);
			graphics.fill(x, y, x + SLOT - 2, y + SLOT - 2, 0x90100C18);
			if (spell != null) {
				int cooldown = ClientMagic.cooldowns[spell.ordinal()];
				boolean banned = Fight2D.active() && (spell.needsRelic() || spell.isGiven())
						|| spell.isHoly() && flopfleee.projectmagus.magic.Vow.behind(spell) != null && !flopfleee.projectmagus.magic.Grace.of(minecraft.player).keeps(flopfleee.projectmagus.magic.Vow.behind(spell));
				boolean affordable = ClientMagic.mana >= spell.mana || Mastery.has(minecraft.player, MagusTree.BLOOD_PACT);
				int supply = ClientMagic.supply(minecraft.player, spell);
				icon(graphics, spell, x + 2, y + 2, 16, banned || supply == 0 ? 0x50606070 : cooldown > 0 || ClientMagic.hush > 0 && spell.kind == flopfleee.projectmagus.magic.SpellKind.ASSAULT ? 0xFF6A6A78 : affordable ? 0xFFFFFFFF : 0xFF8A5A66);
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
				if (spell == Spell.DEVOUR && ClientMagic.devoured != null) {
					icon(graphics, ClientMagic.devoured, x + 8, y + 8, 11, 0xFFFFFFFF); // still in there
				}
				if (flopfleee.projectmagus.realm.Seals.shut(minecraft.player, slot)) {
					// Somebody has written it down as theirs.
					graphics.fill(x, y, x + SLOT - 2, y + SLOT - 2, 0xB0180408);
					graphics.blit(RenderPipelines.GUI_TEXTURED, ProjectMagus.id("textures/fx/seal_mark.png"), x + 1, y + 1, 0, 0, SLOT - 4, SLOT - 4, 128, 128, 128, 128, 0xFFE03028);
					outline(graphics, x, y, SLOT - 2, SLOT - 2, 0xFFE03028);
					continue;
				}
				if (supply > 0 && cooldown <= 0) {
					String stock = supply > 99 ? "99" : String.valueOf(supply);
					graphics.text(font, stock, x + SLOT - 8 - font.width(stock), y + SLOT - 11, 0xFFFFFFFF);
				}
				graphics.fill(x + SLOT - 6, y + SLOT - 6, x + SLOT - 3, y + SLOT - 3, 0xFF000000 | spell.tier.colour);
			} else {
				outline(graphics, x, y, SLOT - 2, SLOT - 2, 0x40FFFFFF);
			}
			if (Pad.current.inUse()) {
				if (Fight2D.active()) {
					// What to press, small enough to fit, with something behind it.
					String input = Pad.current.slot(slot).getString();
					float small = 0.75F;
					graphics.fill(x, y, x + Math.round(font.width(input) * small) + 3, y + 8, 0xC0100A1C);
					graphics.pose().pushMatrix();
					graphics.pose().translate(x + 2, y + 1);
					graphics.pose().scale(small, small);
					graphics.text(font, input, 0, 0, input.equals(flopfleee.projectmagus.client.arena.Motions.last) && System.currentTimeMillis() - flopfleee.projectmagus.client.arena.Motions.lastAt < 500 ? 0xFFFFE08A : 0xFFFFFFFF);
					graphics.pose().popMatrix();
					continue;
				}
				graphics.text(font, Pad.current.slot(slot), x - 1, y - 1, 0xFFFFFFFF);
				continue;
			}
			String key = MagusKeys.SLOTS[slot].getTranslatedKeyMessage().getString();
			if (key.length() > 3) {
				key = key.substring(0, 3);
			}
			graphics.text(font, key, x + 1, y + 1, 0xFFE8E0F8);
		}
		int width = SLOT * columns - 2;
		if (Pad.current.inUse() && !Fight2D.active()) {
			// Hold this one, and the others become spells.
			if (Pad.current.magicHeld()) {
				outline(graphics, left - 2, top - 2, width + 4, SLOT * 2 + 2, 0xFFFFFFFF);
			}
			graphics.text(font, Pad.current.magic(), left - 17, top + SLOT - 7, 0xFFFFFFFF);
		}
		if (!Fight2D.active()) {
			vows(graphics, minecraft, left, top);
			UltimateHud.emblem(graphics, left, top + SLOT * rows);
		}
		int barY = top + SLOT * rows + 1;
		float mana = Mth.lerp(delta.getGameTimeDeltaPartialTick(false), ClientMagic.manaOld, ClientMagic.mana);
		int filled = Mth.clamp((int) (width * mana / Math.max(1, ClientMagic.maxMana)), 0, width);
		graphics.fill(left, barY, left + width, barY + 5, 0xB0100C18);
		graphics.fillGradient(left, barY, left + filled, barY + 5, 0xFF9C7BFF, 0xFF4C2BC8);
		if (ClientMagic.empowered) {
			outline(graphics, left - 1, barY - 1, width + 2, 7, 0xFFFFC94A);
		}
		// The breaker sits on top of the spells, and only shows once it has something in it.
		boolean arena = Fight2D.active(); // where the super meter pays for it
		boolean full = arena ? Fight2D.canBreak() : ClientMagic.breaker >= SpellEngine.BREAKER_FULL;
		if (!arena && ClientMagic.breaker > 0) {
			graphics.fill(left, top - 5, left + width, top - 2, 0xB0100C18);
			boolean lit = full && minecraft.player.tickCount / 4 % 2 == 0;
			graphics.fill(left, top - 5, left + (int) (width * ClientMagic.breaker / SpellEngine.BREAKER_FULL), top - 2, lit ? 0xFFFFFFFF : full ? 0xFFFF5A4A : 0xFFB04A40);
		}
		if (full && (ClientMagic.stagger > 0 || ClientMagic.caught)) {
			graphics.centeredText(font, net.minecraft.network.chat.Component.translatable("hud.projectmagus.breaker", Pad.current.inUse() ? Pad.current.breaker() : MagusKeys.BREAKER.getTranslatedKeyMessage()), graphics.guiWidth() / 2, columns == 8 ? top - 26 : graphics.guiHeight() / 2 + 38,
					minecraft.player.tickCount / 3 % 2 == 0 ? 0xFFFFFFFF : 0xFFFF7A5A);
		}
		if (ClientMagic.stagger > 0) {
			graphics.centeredText(font, net.minecraft.network.chat.Component.translatable("hud.projectmagus.staggered"), graphics.guiWidth() / 2, columns == 8 ? top - 16 : graphics.guiHeight() / 2 + 18, 0xFFFF7A7A);
		}
		if (ClientMagic.hush > 0) {
			graphics.centeredText(font, net.minecraft.network.chat.Component.translatable("hud.projectmagus.hushed"), graphics.guiWidth() / 2, columns == 8 ? top - 36 : graphics.guiHeight() / 2 + 28, 0xFFB0B8C8);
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
		if (Fight2D.active()) {
			graphics.pose().translate(22, graphics.guiHeight() * 0.3F);
		} else {
			graphics.pose().translate(graphics.guiWidth() / 2F + 58, graphics.guiHeight() / 2F - 30);
		}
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
		boolean flat = Fight2D.active();
		int cy = flat ? 14 : graphics.guiHeight() / 2;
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
			graphics.pose().translate(cx, flat ? -100 : cy); // you can see where it is coming from in 2D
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
			if (threat.spell.height() != null) {
				// Which block it takes.
				var height = threat.spell.height();
				graphics.text(font, height.title(), cx - 63 - font.width(height.title()), y + 6, 0xFF000000 | height.colour);
			}
			graphics.fill(cx - 34, y + 11, cx + 26, y + 14, 0xA0100C18);
			graphics.fill(cx - 34, y + 11, cx - 34 + (int) (60 * left), y + 14, colour);
			int x = cx + 32;
			for (Spell counter : threat.answers) {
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
