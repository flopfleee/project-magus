package flopfleee.projectmagus.client;

import com.mojang.blaze3d.platform.InputConstants;
import flopfleee.projectmagus.client.arena.Fight2D;
import flopfleee.projectmagus.client.arena.Pad;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.hud.GrimoireScreen;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import flopfleee.projectmagus.net.MagusNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Eight casting keys and one for the grimoire. Ordinary key mappings, so controller mods can bind them too. */
public final class MagusKeys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(ProjectMagus.id("spells"));
	private static final int[] DEFAULTS = {
			InputConstants.KEY_R, InputConstants.KEY_G, InputConstants.KEY_V, InputConstants.KEY_B,
			InputConstants.KEY_Z, InputConstants.KEY_X, InputConstants.KEY_C, InputConstants.KEY_H};

	public static final KeyMapping[] SLOTS = new KeyMapping[Spellbook.SLOTS];
	public static final KeyMapping GRIMOIRE = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.projectmagus.grimoire", InputConstants.KEY_K, CATEGORY));

	public static final KeyMapping BREAKER = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.projectmagus.breaker", InputConstants.KEY_LALT, CATEGORY));

	/** The school's ultimate, once it's full. */
	public static final KeyMapping ULTIMATE = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.projectmagus.ultimate", InputConstants.KEY_Y, CATEGORY));

	/** The right mouse button unless changed. It only blocks when there is somebody to block. */
	public static final KeyMapping BLOCK = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.projectmagus.block", InputConstants.Type.MOUSE, InputConstants.MOUSE_BUTTON_RIGHT, CATEGORY));
	/** How near another mage has to be for the block button to block rather than use. */
	private static final double WARY = 24;
	private static boolean toldBlocking;

	static {
		for (int i = 0; i < SLOTS.length; i++) {
			SLOTS[i] = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.projectmagus.slot" + (i + 1), DEFAULTS[i], CATEGORY));
		}
	}

	private MagusKeys() {
	}

	public static void init() {
		ClientPreAttackCallback.EVENT.register((minecraft, player, clicks) -> {
			if (!striking(minecraft)) {
				return false;
			}
			if (clicks > 0) {
				Pad.current.keyboardUsed();
				strike(minecraft);
			}
			return true;
		});
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.player == null) {
				return;
			}
			for (int slot = 0; slot < SLOTS.length; slot++) {
				boolean pressed = false;
				while (SLOTS[slot].consumeClick()) {
					pressed = true;
				}
				if (pressed) {
					Pad.current.keyboardUsed();
					cast(minecraft, slot);
				}
			}
			boolean block = blocking(minecraft);
			if (block != toldBlocking || block && minecraft.player.tickCount % 10 == 0) {
				toldBlocking = block;
				ClientPlayNetworking.send(new MagusNetworking.Block(block));
			}
			while (BREAKER.consumeClick()) {
				breakOut();
			}
			while (ULTIMATE.consumeClick()) {
				unleash(minecraft);
			}
			while (GRIMOIRE.consumeClick()) {
				openGrimoire(minecraft);
			}
		});
	}

	/** Whether they are in a clash, where every button does the same thing. */
	private static boolean pushing() {
		if (flopfleee.projectmagus.client.fx.ClashFx.mine() == null) {
			return false;
		}
		flopfleee.projectmagus.client.hud.ClashHud.pressed();
		ClientPlayNetworking.send(new MagusNetworking.Push());
		return true;
	}

	public static void strike(Minecraft minecraft) {
		if (pushing()) {
			return;
		}
		var player = minecraft.player;
		var keys = player.input.keyPresses;
		if (Fight2D.fighting()) {
			// Read from the keys rather than from the walking, because blocking stops the walking.
			int way = Fight2D.leaning(minecraft.options);
			ClientPlayNetworking.send(new MagusNetworking.Strike(new Strikes.Press(way < 0, keys.shift(), player.isSprinting(), way > 0, blocking(minecraft))));
			return;
		}
		ClientPlayNetworking.send(new MagusNetworking.Strike(new Strikes.Press(player.input.getMoveVector().y < -0.1F, keys.shift(), player.isSprinting(), player.input.getMoveVector().y > 0.1F, blocking(minecraft))));
	}

	/** Whether the block button is down, and means block. */
	public static boolean blocking(Minecraft minecraft) {
		var player = minecraft.player;
		if (player == null || minecraft.gui.screen() != null || !BLOCK.isDown() && !Pad.current.block()) {
			return false;
		}
		return Fight2D.active() ? Fight2D.fighting() && !Fight2D.waiting() : canBlock(minecraft);
	}

	/** Outside a match the same button opens doors and grimoires, so it only blocks with free hands and another mage about. */
	public static boolean canBlock(Minecraft minecraft) {
		var player = minecraft.player;
		return player != null && !player.isSpectator() && Spellbook.of(player).awakened() && Strikes.handsFree(player)
				&& !minecraft.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(WARY), entity -> entity != player && entity.isAlive() && !entity.isSpectator()
				&& (entity instanceof Player || entity instanceof Mannequin) && !entity.isAlliedTo(player)).isEmpty();
	}

	public static void cast(Minecraft minecraft, int slot) {
		if (pushing()) {
			return;
		}
		Vec3 move = moveDirection(minecraft);
		ClientPlayNetworking.send(new MagusNetworking.Cast(slot, (float) move.x, (float) move.z));
	}

	public static void unleash(Minecraft minecraft) {
		if (pushing() || !Spellbook.of(minecraft.player).awakened()) {
			return;
		}
		var school = flopfleee.projectmagus.magic.School.of(minecraft.player);
		if (school == null) {
			minecraft.player.sendOverlayMessage(Component.translatable("hint.projectmagus.no_school"));
		} else if (Fight2D.active()) {
			minecraft.player.sendOverlayMessage(Component.translatable("hint.projectmagus.no_ultimates"));
		} else if (flopfleee.projectmagus.client.hud.ClientMagic.fervour < flopfleee.projectmagus.magic.School.FULL) {
			minecraft.player.sendOverlayMessage(Component.translatable("hint.projectmagus.not_charged", school.ultimate.title()));
		} else {
			ClientPlayNetworking.send(new MagusNetworking.Unleash());
		}
	}

	public static void breakOut() {
		ClientPlayNetworking.send(new MagusNetworking.BreakOut());
	}

	public static void openGrimoire(Minecraft minecraft) {
		if (Spellbook.of(minecraft.player).awakened()) {
			minecraft.gui.setScreen(new GrimoireScreen());
		} else {
			minecraft.player.sendOverlayMessage(Component.translatable("message.projectmagus.need_grimoire"));
		}
	}

	/** Whether the attack button should throw a strike. Aimed at a block with nobody about, it still digs. */
	public static boolean striking(Minecraft minecraft) {
		var player = minecraft.player;
		if (Fight2D.active() || flopfleee.projectmagus.client.fx.ClashFx.mine() != null) {
			return true;
		}
		if (player.isSpectator() || !Spellbook.of(player).awakened() || !Strikes.handsFree(player)) {
			return false;
		}
		if (minecraft.hitResult instanceof EntityHitResult hit) {
			return hit.getEntity() instanceof LivingEntity && !(hit.getEntity() instanceof ArmorStand);
		}
		if (minecraft.hitResult == null || minecraft.hitResult.getType() == HitResult.Type.MISS) {
			return true;
		}
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		return !minecraft.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(Strikes.STEP_IN), entity -> entity != player && entity.isAlive() && !(entity instanceof ArmorStand)
				&& entity.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.6).isEmpty();
	}

	/** The way the movement keys are pushing, in world space, so Blink goes where you are trying to go. */
	private static Vec3 moveDirection(Minecraft minecraft) {
		var input = minecraft.player.input.getMoveVector();
		if (input.lengthSquared() < 1.0E-3F) {
			return Vec3.ZERO;
		}
		float yaw = minecraft.player.getYRot() * Mth.DEG_TO_RAD;
		float sin = Mth.sin(yaw);
		float cos = Mth.cos(yaw);
		return new Vec3(input.x * cos - input.y * sin, 0, input.y * cos + input.x * sin);
	}
}
