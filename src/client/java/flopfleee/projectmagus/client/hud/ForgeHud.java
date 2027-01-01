package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.KilnFx;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.kiln.StationBlock;
import flopfleee.projectmagus.kiln.StationBlockEntity;
import flopfleee.projectmagus.kiln.Work;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** How hot it is, how hot it should be, and how cold whoever is holding it is getting. */
public final class ForgeHud {
	private static final int TALL = 96;

	private ForgeHud() {
	}

	private static StationBlockEntity looking(Minecraft minecraft) {
		return minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof StationBlockEntity station ? station : null;
	}

	/** What a station would say if it could, to somebody holding what you are holding. */
	public static Component advice(StationBlockEntity station) {
		Player player = Minecraft.getInstance().player;
		if (player == null || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(station.getBlockPos())) > 100) {
			return null;
		}
		ItemStack held = player.getMainHandItem();
		Work work = held.is(MagusItems.TONGS) ? Work.of(held) : null;
		boolean empty = held.is(MagusItems.TONGS) && work == null;
		if (station.kind() == StationBlock.Kind.MOULD && station.fill == 0 && station.setting == 0 && (work == null || !work.molten()) && !(held.is(MagusItems.CASTING_SAND) && !station.packed)
				&& player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(station.getBlockPos())) < 20) {
			return Component.translatable("advice.projectmagus.pattern", station.piece.title(), station.piece.metal, Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage());
		}
		String key = switch (station.kind()) {
			case CRUCIBLE -> held.is(MagusItems.RAW_KILNSTEEL) && station.metal < StationBlockEntity.FULL ? "add" : held.is(MagusItems.EVEREMBER) && station.fuel <= 0 ? "light" : empty && station.melted >= 1 && station.metal > 0 ? "lift" : null;
			case BELLOWS -> {
				StationBlockEntity fire = crucible(station);
				yield fire != null && fire.fuel > 0 && fire.metal > 0 && fire.heat < Work.POUR_LOW ? "pump" : null;
			}
			case MOULD -> held.is(MagusItems.CASTING_SAND) && !station.packed ? "pack" : work != null && work.molten() && station.setting == 0 ? station.packed ? "pour" : "needs_sand" : empty && station.ready() ? "lift" : null;
			case HEARTH -> work != null && !work.molten() && work.heat(player.level()) < Work.SOFT ? "warm" : null;
			case ANVIL -> work != null && !work.molten() && !work.shaped() && station.work == null && work.heat(player.level()) >= Work.SOFT ? "place" : held.is(MagusItems.SMITHS_HAMMER) && station.work != null && !station.work.shaped() ? "strike" : empty && station.work != null && (station.work.shaped() || station.work.heat(player.level()) < Work.SOFT) ? "lift" : null;
			case TROUGH -> work != null && work.shaped() ? "quench" : null;
			case RACK -> player.getInventory().countItem(MagusItems.TONGS) == 0 || player.getInventory().countItem(MagusItems.SMITHS_HAMMER) == 0 ? "take" : null;
			case DOOR -> player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(station.getBlockPos())) < 36 ? "home" : null;
		};
		return key == null ? null : Component.translatable("advice.projectmagus." + key);
	}

	private static StationBlockEntity crucible(StationBlockEntity bellows) {
		for (BlockPos near : BlockPos.betweenClosed(bellows.getBlockPos().offset(-3, 0, -3), bellows.getBlockPos().offset(3, 0, 3))) {
			if (bellows.getLevel().getBlockEntity(near) instanceof StationBlockEntity station && station.kind() == StationBlock.Kind.CRUCIBLE) {
				return station;
			}
		}
		return null;
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		Player player = minecraft.player;
		if (player == null || minecraft.level == null || !Kiln.here(minecraft.level) || player.isSpectator()) {
			return;
		}
		cold(graphics, minecraft, player);
		ItemStack held = player.getMainHandItem();
		Work work = held.is(MagusItems.TONGS) ? Work.of(held) : null;
		StationBlockEntity at = looking(minecraft);
		int x = graphics.guiWidth() / 2 + 54;
		int y = (graphics.guiHeight() - TALL) / 2 - 8;
		if (at != null && at.kind() == StationBlock.Kind.BELLOWS) {
			at = crucible(at);
		}
		if (at != null && at.kind() == StationBlock.Kind.MOULD && at.packed && at.setting == 0 && (at.fill > 0 || work != null && work.molten())) {
			fill(graphics, minecraft, at.fill, x + 34, y);
		}
		if (work != null) {
			if (work.molten()) {
				gauge(graphics, minecraft, work.heat(minecraft.level), 1000, 1900, Work.RUNS, Work.POUR_HIGH + 60, x, y);
			} else {
				boolean done = work.shaped();
				gauge(graphics, minecraft, work.heat(minecraft.level), 300, 1300, done ? Work.QUENCH_LOW : Work.SOFT, done ? Work.QUENCH_HIGH : Work.TOO_HOT, x, y);
			}
		} else if (at != null && at.kind() == StationBlock.Kind.CRUCIBLE && (at.fuel > 0 || at.heat > 200)) {
			gauge(graphics, minecraft, at.heat, 700, 1900, Work.POUR_LOW, Work.POUR_HIGH, x, y);
			if (at.metal > 0 && at.melted < 1) {
				Component text = Component.translatable("screen.projectmagus.forge.melted", Math.round(at.melted * 100));
				graphics.text(minecraft.font, text, x - 4, y + TALL + 6, 0xFFFFD8A0);
			}
		} else if (at != null && at.kind() == StationBlock.Kind.ANVIL && at.work != null) {
			gauge(graphics, minecraft, at.work.heat(minecraft.level), 300, 1300, Work.SOFT, Work.TOO_HOT, x, y);
		}
	}

	private static void frame(GuiGraphicsExtractor graphics, int x, int y, int wide) {
		graphics.fill(x - 2, y - 2, x + wide + 2, y + TALL + 2, 0xFF1A1214);
		graphics.fill(x - 1, y - 1, x + wide + 1, y + TALL + 1, 0xFF6A4A38);
		graphics.fill(x, y, x + wide, y + TALL, 0xFF120C0E);
	}

	private static void band(GuiGraphicsExtractor graphics, int x, int wide, int from, int to, boolean in) {
		int colour = in ? 0xFF8CFF9A : 0xFFFFF0D0;
		graphics.fill(x - 5, to, x - 2, to + 1, colour);
		graphics.fill(x - 5, from, x - 2, from + 1, colour);
		graphics.fill(x - 5, to, x - 4, from + 1, colour);
		graphics.fill(x + wide + 2, to, x + wide + 5, to + 1, colour);
		graphics.fill(x + wide + 2, from, x + wide + 5, from + 1, colour);
		graphics.fill(x + wide + 4, to, x + wide + 5, from + 1, colour);
	}

	private static void gauge(GuiGraphicsExtractor graphics, Minecraft minecraft, float heat, float low, float high, float from, float to, int x, int y) {
		frame(graphics, x, y, 10);
		float full = Mth.clamp((heat - low) / (high - low), 0, 1);
		int tall = Math.round(full * TALL);
		for (int i = 0; i < tall; i += 2) {
			graphics.fill(x, y + TALL - Math.min(tall, i + 2), x + 10, y + TALL - i, 0xFF000000 | KilnFx.glow(Mth.lerp((float) i / TALL, low, high)));
		}
		graphics.fill(x, y + TALL - tall - 1, x + 10, y + TALL - tall, 0xFFFFFFFF);
		boolean in = heat >= from && heat <= to;
		band(graphics, x, 10, y + TALL - Math.round((from - low) / (high - low) * TALL), y + TALL - Math.round((to - low) / (high - low) * TALL), in);
		graphics.text(minecraft.font, Component.translatable("screen.projectmagus.forge.degrees", Math.round(heat / 5) * 5), x - 6, y - 13, in ? 0xFF8CFF9A : 0xFFFFE0B0);
	}

	private static void fill(GuiGraphicsExtractor graphics, Minecraft minecraft, float fill, int x, int y) {
		frame(graphics, x, y, 10);
		float scale = TALL / StationBlockEntity.SPILLS;
		int tall = Math.round(Math.min(StationBlockEntity.SPILLS, fill) * scale);
		graphics.fill(x, y + TALL - tall, x + 10, y + TALL, fill > StationBlockEntity.BRIM_HIGH ? 0xFFFF5A3A : 0xFFFFC050);
		band(graphics, x, 10, y + TALL - Math.round(StationBlockEntity.BRIM_LOW * scale), y + TALL - Math.round(StationBlockEntity.BRIM_HIGH * scale), fill >= StationBlockEntity.BRIM_LOW && fill <= StationBlockEntity.BRIM_HIGH);
		graphics.text(minecraft.font, Component.translatable("screen.projectmagus.forge.full"), x - 4, y - 13, 0xFFFFE0B0);
	}

	/** A bar, only while there is something to worry about. */
	private static void cold(GuiGraphicsExtractor graphics, Minecraft minecraft, Player player) {
		float heat = Kiln.heat(player);
		if (heat >= 99 || player.isCreative()) {
			return;
		}
		int wide = 90;
		int x = (graphics.guiWidth() - wide) / 2;
		int y = 14;
		float share = heat / Kiln.WARM;
		int colour = share > 0.3F ? Draw.mix(0xC83A10, 0xFFB040, (share - 0.3F) / 0.7F) : 0x8CC8FF;
		boolean blink = share < 0.2F && player.tickCount / 5 % 2 == 0;
		graphics.fill(x - 2, y - 2, x + wide + 2, y + 6, 0xFF1A1214);
		graphics.fill(x - 1, y - 1, x + wide + 1, y + 5, blink ? 0xFFFFFFFF : 0xFF6A4A38);
		graphics.fill(x, y, x + wide, y + 4, 0xFF120C0E);
		graphics.fill(x, y, x + Math.round(wide * share), y + 4, 0xFF000000 | colour);
		Component label = Component.translatable(share > 0.3F ? "screen.projectmagus.kiln.warmth" : "screen.projectmagus.kiln.cold");
		graphics.centeredText(minecraft.font, label, graphics.guiWidth() / 2, y - 12, 0xFF000000 | colour);
	}
}
