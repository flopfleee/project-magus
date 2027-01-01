package flopfleee.projectmagus.client.hud;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.entity.KindVayleEntity;
import flopfleee.projectmagus.gear.Charm;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.gloam.LoomEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** An eye that opens, for how much of you has been noticed. And the two gauges that go with the loom and the basin. */
public final class GloamHud {
	private GloamHud() {
	}

	/** What the loom would say to you, if it could. */
	public static Component advice(LoomEntity loom) {
		Player player = Minecraft.getInstance().player;
		if (player == null || player.distanceToSqr(Vec3.atCenterOf(loom.getBlockPos())) > 36) {
			return null;
		}
		if (loom.loom()) {
			if (!loom.strung) {
				return Component.translatable("advice.projectmagus.loom.string");
			}
			return loom.essence == null ? Component.translatable("advice.projectmagus.loom.weave", Component.translatable("advice.projectmagus.loom." + (loom.amulet ? "amulet" : "ring"))) : Component.translatable("advice.projectmagus.loom.throw");
		}
		if (loom.soaking == null) {
			Charm held = Charm.of(player.getMainHandItem());
			return held != null && !held.set() ? Component.translatable("advice.projectmagus.loom.basin") : null;
		}
		float bright = loom.bright(0);
		return Component.translatable("advice.projectmagus.loom." + (bright < LoomEntity.BRIGHT_LOW ? "wait" : bright <= LoomEntity.BRIGHT_HIGH ? "now" : "spoiling"));
	}

	static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft minecraft = Minecraft.getInstance();
		Player player = minecraft.player;
		if (player == null || minecraft.level == null || !Gloam.here(minecraft.level) || player.isSpectator()) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		float drowsy = KindVayleEntity.drowsy(player);
		if (drowsy > 1) {
			bar(graphics, minecraft, drowsy / 100, 90, 40, Draw.mix(0xC890E0, 0xFF9CD0, drowsy / 100), drowsy > 75 && player.tickCount / 4 % 2 == 0, Component.translatable("screen.projectmagus.vayle.drowsy"));
		} else if (!player.isCreative()) {
			noticed(graphics, minecraft, player);
		}
		if (minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && minecraft.level.getBlockEntity(hit.getBlockPos()) instanceof LoomEntity loom) {
			if (loom.loom() && loom.essence != null) {
				thread(graphics, loom, partial);
			} else if (!loom.loom() && loom.soaking != null) {
				float bright = Math.min(LoomEntity.SPOILT, loom.bright(partial)) / LoomEntity.SPOILT;
				gauge(graphics, LoomEntity.BRIGHT_LOW / LoomEntity.SPOILT, LoomEntity.BRIGHT_HIGH / LoomEntity.SPOILT, bright, 0xFFE8B0, true);
			}
		}
	}

	private static void noticed(GuiGraphicsExtractor graphics, Minecraft minecraft, Player player) {
		float notice = Gloam.notice(player) / Gloam.SEEN;
		boolean hidden = Gloam.hidden(player);
		int x = graphics.guiWidth() / 2, y = 8;
		if (notice < 0.02F && !hidden) {
			return;
		}
		int colour = hidden ? 0x8CE0B0 : notice > 0.65F ? Draw.mix(0xFFB060, 0xFF5060, (notice - 0.65F) / 0.35F) : Draw.mix(0x9CA8E0, 0xFFB060, notice / 0.65F);
		boolean blink = notice > 0.85F && player.tickCount / 4 % 2 == 0;
		int open = hidden || notice < 0.2F ? 0 : notice < 0.65F ? 1 : 2;
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ProjectMagus.id("hud/eye_" + open), x - 8, y, 16, 16, 0xFF000000 | (blink ? 0xFFFFFF : colour));
		bar(graphics, minecraft, notice, 60, y + 18, colour, blink, null);
		if (hidden) {
			graphics.centeredText(minecraft.font, Component.translatable("screen.projectmagus.gloam.hidden"), x, y + 26, 0xFF8CE0B0);
		}
	}

	private static void bar(GuiGraphicsExtractor graphics, Minecraft minecraft, float share, int wide, int y, int colour, boolean blink, Component label) {
		int x = (graphics.guiWidth() - wide) / 2;
		graphics.fill(x - 2, y - 2, x + wide + 2, y + 5, 0xFF100E1C);
		graphics.fill(x - 1, y - 1, x + wide + 1, y + 4, blink ? 0xFFFFFFFF : 0xFF4A4472);
		graphics.fill(x, y, x + wide, y + 3, 0xFF0C0A18);
		graphics.fill(x, y, x + Math.round(wide * Mth.clamp(share, 0, 1)), y + 3, 0xFF000000 | colour);
		if (label != null) {
			graphics.centeredText(minecraft.font, label, graphics.guiWidth() / 2, y - 12, 0xFF000000 | colour);
		}
	}

	private static final int WIDE = 130;

	private static void frame(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.fill(x - 2, y - 2, x + WIDE + 2, y + 10, 0xFF100E1C);
		graphics.fill(x - 1, y - 1, x + WIDE + 1, y + 9, 0xFF6A62A0);
		graphics.fill(x, y, x + WIDE, y + 8, 0xFF0C0A18);
	}

	private static void gauge(GuiGraphicsExtractor graphics, float from, float to, float at, int colour, boolean filled) {
		int x = (graphics.guiWidth() - WIDE) / 2, y = graphics.guiHeight() / 2 + 18;
		frame(graphics, x, y);
		boolean in = at >= from && at <= to;
		if (filled) {
			graphics.fill(x, y, x + Math.round(at * WIDE), y + 8, 0xFF000000 | Draw.mix(0x3A4A9A, colour, Math.min(1, at / from)));
		}
		int a = x + Math.round(from * WIDE), b = x + Math.round(to * WIDE), edge = in ? 0xFF8CFF9A : 0xFFFFFFFF;
		graphics.fill(a, y - 3, b, y - 2, edge);
		graphics.fill(a, y + 10, b, y + 11, edge);
		graphics.fill(a, y - 3, a + 1, y + 11, edge);
		graphics.fill(b - 1, y - 3, b, y + 11, edge);
	}

	private static void thread(GuiGraphicsExtractor graphics, LoomEntity loom, float partial) {
		int x = (graphics.guiWidth() - WIDE) / 2, y = graphics.guiHeight() / 2 + 18;
		frame(graphics, x, y);
		// How near is near enough, and how near is perfect.
		for (int i = 0; i < 2; i++) {
			float off = i == 0 ? 0.16F : 0.06F;
			int a = Math.round(Mth.clamp(loom.mark - off, 0, 1) * WIDE), b = Math.round(Mth.clamp(loom.mark + off, 0, 1) * WIDE);
			graphics.fill(x + a, y, x + b, y + 8, i == 0 ? 0xFF3A3A6A : 0xFF000000 | loom.essence.colour);
		}
		int at = x + Math.round(loom.light(partial) * (WIDE - 2));
		graphics.fill(at, y - 3, at + 2, y + 11, 0xFFFFFFFF);
		for (int i = 0; i < LoomEntity.PASSES; i++) {
			graphics.fill(x + i * 8, y + 14, x + i * 8 + 6, y + 17, i < loom.passes ? 0xFF000000 | loom.essence.colour : 0xFF2A2650);
		}
	}
}
