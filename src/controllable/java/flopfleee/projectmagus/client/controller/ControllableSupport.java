package flopfleee.projectmagus.client.controller;

import com.mrcrayfish.controllable.Config;
import com.mrcrayfish.controllable.Controllable;
import com.mrcrayfish.controllable.client.binding.ButtonBinding;
import com.mrcrayfish.controllable.client.binding.context.InGameContext;
import com.mrcrayfish.controllable.client.binding.handlers.OnPressAndReleaseHandler;
import com.mrcrayfish.controllable.client.binding.handlers.OnPressHandler;
import com.mrcrayfish.controllable.client.input.Buttons;
import com.mrcrayfish.controllable.client.input.Controller;
import com.mrcrayfish.controllable.client.util.ClientHelper;
import com.mrcrayfish.controllable.event.ControllerEvents;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.arena.Fight2D;
import flopfleee.projectmagus.client.arena.Pad;
import flopfleee.projectmagus.magic.Spellbook;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Controller support, through MrCrayfish's Controllable. Only loaded when that mod is installed.
 *
 * <p>There are two layouts, and both can be changed in Controllable's own settings. In a 2D match the whole controller is
 * taken over, like any fighting game. Everywhere else Controllable's normal controls stay as they are, and holding one
 * button (LB) turns the face buttons and the D-pad into the eight spells.
 *
 * <p>These sit above the ordinary controls: each gets first refusal of a button, and passes it on when it has no use for it.
 */
public final class ControllableSupport {
	private static final class Layer extends InGameContext {
		private final int priority;

		Layer(Identifier id, int priority) {
			super(id);
			this.priority = priority;
		}

		@Override
		public int priority() {
			return priority;
		}
	}

	private static final String FIGHT = "key.category.projectmagus.fight_2d";
	private static final String MAGIC = "key.category.projectmagus.magic";
	private static final Layer FIGHT_LAYER = new Layer(ProjectMagus.id("fight_2d"), 20);
	private static final Layer MAGIC_LAYER = new Layer(ProjectMagus.id("magic"), 10);

	/** Let go of the magic button this quickly without casting anything, and it does what it normally would. */
	private static final long TAP = 260;

	private static final ButtonBinding JUMP = fight(Buttons.A, "jump", () -> {
	});
	private static final ButtonBinding BLOCK = fight(Buttons.B, "block", () -> {
	});
	private static final ButtonBinding LEFT = fight(Buttons.DPAD_LEFT, "left", () -> {
	});
	private static final ButtonBinding RIGHT = fight(Buttons.DPAD_RIGHT, "right", () -> {
	});
	private static final ButtonBinding UP = fight(Buttons.DPAD_UP, "up", () -> {
	});
	private static final ButtonBinding DOWN = fight(Buttons.DPAD_DOWN, "down", () -> {
	});
	private static final ButtonBinding RUN = fight(Buttons.LEFT_THUMB_STICK, "run", Fight2D::useStage);
	private static final ButtonBinding FIGHT_STRIKE = fight(Buttons.X, "strike", () -> MagusKeys.strike(Minecraft.getInstance()));
	private static final ButtonBinding FIGHT_BREAKER = fight(Buttons.Y, "breaker", MagusKeys::breakOut);
	/** With no number keys to press: Select goes through what the dummy does, and the right stick starts over. */
	private static final ButtonBinding DRILL = fight(Buttons.SELECT, "drill", () -> pick(-1));
	private static final ButtonBinding RESET = fight(Buttons.RIGHT_THUMB_STICK, "reset", () -> pick(6));
	private static final ButtonBinding[] FIGHT_SLOTS = new ButtonBinding[Spellbook.SLOTS];
	private static final int[] FIGHT_BUTTONS = {
			Buttons.RIGHT_BUMPER, Buttons.RIGHT_TRIGGER, Buttons.LEFT_BUMPER, Buttons.LEFT_TRIGGER,
			Buttons.RIGHT_THUMB_STICK_UP, Buttons.RIGHT_THUMB_STICK_RIGHT, Buttons.RIGHT_THUMB_STICK_DOWN, Buttons.RIGHT_THUMB_STICK_LEFT};

	private static boolean spent;
	private static long heldSince;
	private static final ButtonBinding HOLD = new ButtonBinding(Buttons.LEFT_BUMPER, "key.projectmagus.pad.hold", MAGIC, MAGIC_LAYER, OnPressAndReleaseHandler.create(context -> {
		if (Fight2D.active() || !awakened()) {
			return Optional.empty();
		}
		return Optional.of(() -> {
			spent = false;
			heldSince = System.currentTimeMillis();
		});
	}, context -> {
		if (!spent && System.currentTimeMillis() - heldSince < TAP && context.player().isPresent()) {
			var inventory = context.player().get().getInventory();
			inventory.setSelectedSlot((inventory.getSelectedSlot() + 8) % 9);
		}
		return true;
	}));
	private static final ButtonBinding STRIKE = magic(Buttons.RIGHT_TRIGGER, "strike", () -> !Fight2D.active() && MagusKeys.striking(Minecraft.getInstance()), () -> MagusKeys.strike(Minecraft.getInstance()));
	private static final ButtonBinding PAD_BLOCK = magic(Buttons.LEFT_TRIGGER, "block", () -> !Fight2D.active() && MagusKeys.canBlock(Minecraft.getInstance()), () -> {
	});
	private static final ButtonBinding BREAKER = magic(Buttons.RIGHT_BUMPER, "breaker", ControllableSupport::holding, MagusKeys::breakOut);
	private static final ButtonBinding ULTIMATE = magic(Buttons.RIGHT_THUMB_STICK, "ultimate", ControllableSupport::holding, () -> MagusKeys.unleash(Minecraft.getInstance()));
	private static final ButtonBinding GRIMOIRE = magic(Buttons.SELECT, "grimoire", ControllableSupport::holding, () -> MagusKeys.openGrimoire(Minecraft.getInstance()));
	private static final ButtonBinding[] SLOTS = new ButtonBinding[Spellbook.SLOTS];
	private static final int[] BUTTONS = {
			Buttons.X, Buttons.Y, Buttons.B, Buttons.A,
			Buttons.DPAD_LEFT, Buttons.DPAD_UP, Buttons.DPAD_RIGHT, Buttons.DPAD_DOWN};

	private ControllableSupport() {
	}

	private static void pick(int slot) {
		var player = Minecraft.getInstance().player;
		if (player != null && Fight2D.practising()) {
			player.getInventory().setSelectedSlot(slot >= 0 ? slot : (Fight2D.practice.drill() + 1) % 6);
		}
	}

	private static boolean awakened() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player != null && !minecraft.player.isSpectator() && Spellbook.of(minecraft.player).awakened();
	}

	private static boolean holding() {
		return HOLD.isButtonDown() && !Fight2D.active();
	}

	private static ButtonBinding fight(int button, String name, Runnable action) {
		return new ButtonBinding(button, "key.projectmagus.fight." + name, FIGHT, FIGHT_LAYER, OnPressHandler.create(context -> Fight2D.active() ? Optional.of(action) : Optional.empty()));
	}

	private static ButtonBinding magic(int button, String name, BooleanSupplier when, Runnable action) {
		return new ButtonBinding(button, "key.projectmagus.pad." + name, MAGIC, MAGIC_LAYER, OnPressHandler.create(context -> when.getAsBoolean() ? Optional.of(() -> {
			spent = true;
			action.run();
		}) : Optional.empty()));
	}

	/** Called by name from ProjectMagusClient. */
	public static void init() {
		var registry = Controllable.getBindingRegistry();
		for (int i = 0; i < Spellbook.SLOTS; i++) {
			int slot = i;
			FIGHT_SLOTS[i] = fight(FIGHT_BUTTONS[i], "slot" + (i + 1), () -> MagusKeys.cast(Minecraft.getInstance(), slot));
			SLOTS[i] = magic(BUTTONS[i], "slot" + (i + 1), ControllableSupport::holding, () -> MagusKeys.cast(Minecraft.getInstance(), slot));
		}
		for (ButtonBinding binding : new ButtonBinding[] {LEFT, RIGHT, UP, DOWN, JUMP, BLOCK, PAD_BLOCK, RUN, FIGHT_STRIKE, FIGHT_BREAKER, DRILL, RESET, HOLD, STRIKE, BREAKER, ULTIMATE, GRIMOIRE}) {
			registry.register(binding);
		}
		for (int i = 0; i < Spellbook.SLOTS; i++) {
			registry.register(FIGHT_SLOTS[i]);
			registry.register(SLOTS[i]);
		}
		// In a 2D match the sticks belong to Fight2D.
		ControllerEvents.UPDATE_MOVEMENT.register(Fight2D::active);
		ControllerEvents.UPDATE_CAMERA.register((yaw, pitch) -> Fight2D.active());
		Pad.current = new Gamepad();
	}

	private static final class Gamepad extends Pad {
		private boolean keyboard = true;

		private static float x() {
			Controller controller = Controllable.getController();
			return controller == null ? 0 : controller.getLThumbStickXValue();
		}

		private static float y() {
			Controller controller = Controllable.getController();
			return controller == null ? 0 : controller.getLThumbStickYValue();
		}

		@Override
		public boolean inUse() {
			Controller controller = Controllable.getController();
			if (controller == null) {
				return false;
			}
			if (controller.isBeingUsed()) {
				keyboard = false;
			}
			return !keyboard;
		}

		@Override
		public void keyboardUsed() {
			keyboard = true;
		}

		@Override
		public boolean left() {
			return LEFT.isButtonDown() || x() < -0.45F;
		}

		@Override
		public boolean right() {
			return RIGHT.isButtonDown() || x() > 0.45F;
		}

		@Override
		public boolean jump() {
			return JUMP.isButtonDown() || UP.isButtonDown() || y() < -0.6F;
		}

		@Override
		public boolean crouch() {
			return DOWN.isButtonDown() || y() > 0.6F;
		}

		@Override
		public boolean block() {
			return Fight2D.active() ? BLOCK.isButtonDown() : PAD_BLOCK.isButtonDown();
		}

		@Override
		public boolean run() {
			return RUN.isButtonDown();
		}

		@Override
		public boolean magicHeld() {
			return holding();
		}

		private static Component glyph(ButtonBinding binding) {
			return binding.getButton() < 0 ? Component.empty() : ClientHelper.getButtonComponent(binding.getButton());
		}

		@Override
		public Component slot(int slot) {
			return glyph(Fight2D.active() ? FIGHT_SLOTS[slot] : SLOTS[slot]);
		}

		@Override
		public Component breaker() {
			return Fight2D.active() ? glyph(FIGHT_BREAKER) : Component.empty().append(glyph(HOLD)).append(glyph(BREAKER));
		}

		@Override
		public Component ultimate() {
			return Component.empty().append(glyph(HOLD)).append(glyph(ULTIMATE));
		}

		@Override
		public Component use() {
			return glyph(RUN);
		}

		@Override
		public Component magic() {
			return glyph(HOLD);
		}

		@Override
		public void rumble(float strength, int milliseconds) {
			Controller controller = Controllable.getController();
			if (controller != null && controller.supportsRumble() && Config.CLIENT.options.rumble.get()) {
				controller.rumble(strength * 0.7F, strength, milliseconds);
			}
		}
	}
}
