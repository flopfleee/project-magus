package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.realm.Realms;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Which way, how far, and how much money there is. */
final class CrossHud {
	private CrossHud() {
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		Player player = minecraft.player;
		if (player == null || minecraft.level == null || !Crossing.here(minecraft.level) || player.isSpectator()) {
			return;
		}
		int pennies = player.getInventory().countItem(MagusItems.PENNY);
		if (pennies > 0) {
			graphics.item(new ItemStack(MagusItems.PENNY), 6, graphics.guiHeight() - 24);
			graphics.text(minecraft.font, String.valueOf(pennies), 25, graphics.guiHeight() - 19, 0xFFFFD8A0);
		}
		BlockPos site = Crossing.site(player);
		if (site == null) {
			return;
		}
		boolean parcel = player.getInventory().countItem(MagusItems.PARCEL) > 0;
		Vec3 to = Vec3.atCenterOf(site);
		double far = to.subtract(player.position()).horizontalDistance();
		if (far < 44 && !parcel || far < 8) {
			return;
		}
		// A strip of road, with a mark on it for where to go.
		int wide = 120, x = (graphics.guiWidth() - wide) / 2, y = 7;
		if (!minecraft.gui.hud.getBossOverlay().shouldDarkenScreen() && minecraft.gui.hud.getBossOverlay().shouldPlayMusic()) {
			return;
		}
		float off = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(to.z - player.getZ(), to.x - player.getX())) - 90 - player.getViewYRot(delta.getGameTimeDeltaPartialTick(false)));
		graphics.fill(x - 1, y - 1, x + wide + 1, y + 6, 0xC0281C18);
		graphics.fill(x, y, x + wide, y + 5, 0xC0584438);
		for (int i = 0; i < 9; i++) {
			float at = Mth.positiveModulo(i * 40 - player.getYRot() * 1F, 360) - 180;
			if (Math.abs(at) < 88) {
				int px = x + wide / 2 + Math.round(at / 90 * wide / 2);
				graphics.fill(px, y + 2, px + 3, y + 3, 0xFFC8A878);
			}
		}
		int mark = x + wide / 2 + Math.round(Mth.clamp(off / 90, -1, 1) * (wide / 2 - 3)), colour = parcel ? 0xFFFFC060 : 0xFF8CE0E0;
		graphics.fill(mark - 1, y - 2, mark + 2, y + 7, colour);
		graphics.fill(mark - 2, y - 3, mark + 3, y - 1, colour);
		Component label = Component.translatable("screen.projectmagus.crossing." + (parcel ? "parcel" : site.equals(flopfleee.projectmagus.crossing.Roads.court()) ? "court" : "market"), Realms.far(player.position(), to));
		graphics.centeredText(minecraft.font, label, graphics.guiWidth() / 2, y + 9, colour);
	}
}
