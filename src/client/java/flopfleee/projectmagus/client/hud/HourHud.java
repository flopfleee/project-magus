package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.hour.Palace;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.realm.Realms;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What time it is, which is usually the same as it was. */
final class HourHud {
	private HourHud() {
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		Player player = minecraft.player;
		if (player == null || minecraft.level == null || !Hour.here(minecraft.level) || player.isSpectator()) {
			return;
		}
		boolean boss = minecraft.gui.hud.getBossOverlay().shouldPlayMusic();
		int low = graphics.guiHeight() - 24;
		if (!boss) {
			graphics.item(new ItemStack(MagusItems.STOPPED_WATCH), 6, low);
			int left = Hour.left(player);
			boolean going = Hour.clientRunning;
			Component text = going ? Component.translatable("screen.projectmagus.hour.goes", (left + 19) / 20) : Component.translatable("screen.projectmagus.hour.stopped");
			graphics.text(minecraft.font, text, 25, low + 5, going ? left < 100 && player.tickCount % 10 < 5 ? 0xFFFF9060 : 0xFFFFE8A0 : 0xFFB8B0A0);
			if (going) {
				graphics.fill(25, low + 15, 75, low + 17, 0x80302820);
				graphics.fill(25, low + 15, 25 + 50 * left / Hour.GOES, low + 17, 0xFFFFD870);
			}
			int seconds = player.getInventory().countItem(MagusItems.SPARE_SECOND);
			if (seconds > 0) {
				graphics.item(new ItemStack(MagusItems.SPARE_SECOND), 6, low - 18);
				graphics.text(minecraft.font, String.valueOf(seconds), 25, low - 13, 0xFFFFE8A0);
			}
		}
		Vec3 to = Palace.clock();
		double far = to.subtract(player.position()).horizontalDistance();
		if (boss || far < 30) {
			return;
		}
		// The top of a dial, with the hand on it pointing at the biggest one.
		float off = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(to.z - player.getZ(), to.x - player.getX())) - 90 - player.getViewYRot(delta.getGameTimeDeltaPartialTick(false)));
		int x = graphics.guiWidth() / 2, y = 30;
		for (int i = -6; i <= 6; i++) {
			double a = Math.toRadians(i * 15);
			int px = x + (int) Math.round(Math.sin(a) * 24), py = y - (int) Math.round(Math.cos(a) * 24);
			boolean long_ = i % 3 == 0;
			graphics.fill(px, py, px + (long_ ? 2 : 1), py + (long_ ? 2 : 1), long_ ? 0xFFE8C878 : 0xFF9A8868);
		}
		double a = Math.toRadians(Mth.clamp(off, -90, 90));
		for (int i = 3; i < 21; i++) {
			int px = x + (int) Math.round(Math.sin(a) * i), py = y - (int) Math.round(Math.cos(a) * i);
			graphics.fill(px, py, px + (i < 15 ? 2 : 1), py + (i < 15 ? 2 : 1), 0xFFFFE8A0);
		}
		graphics.centeredText(minecraft.font, Component.translatable("screen.projectmagus.hour.clock", Realms.far(player.position(), to)), x, y + 3, 0xFFF0E0A8);
		int have = Hour.cogs(player), px = x - 24;
		Item[] cogs = {MagusItems.BRASS_COG, MagusItems.SILVER_COG, MagusItems.GREAT_COG};
		for (int i = 0; i < 3; i++) {
			if ((have >> i & 1) != 0) {
				graphics.item(new ItemStack(cogs[i]), px + 16 * i, y + 13);
			}
		}
	}
}
