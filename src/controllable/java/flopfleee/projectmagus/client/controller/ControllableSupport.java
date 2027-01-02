package flopfleee.projectmagus.client.controller;

import com.mrcrayfish.controllable.Config;
import com.mrcrayfish.controllable.Controllable;
import com.mrcrayfish.controllable.client.binding.ButtonBinding;
import com.mrcrayfish.controllable.client.binding.context.InScreenContext;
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
import flopfleee.projectmagus.client.arena.Motions;
import flopfleee.projectmagus.client.arena.Pad;
import flopfleee.projectmagus.client.arena.SelectScreen;
import flopfleee.projectmagus.client.hud.ClientMagic;
import flopfleee.projectmagus.magic.Notation;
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

	private static final class SelectLayer extends InScreenContext {
		SelectLayer() {
			super(ProjectMagus.id("select_2d"));
		}

		@Override
		public java.util.Set<com.mrcrayfish.controllable.client.binding.context.rule.ContextRule> createRules() {
			return java.util.Set.of(com.mrcrayfish.controllable.client.binding.context.rule.HasScreenRule.of(java.util.Set.of(SelectScreen.class)));
		}

		@Override
		public int priority() {
			return 30;
		}
	}

	private static final SelectLayer SELECT_LAYER = new SelectLayer();

	private static final String FIGHT = "key.category.projectmagus.fight_2d";
	private static final String MAGIC = "key.category.projectmagus.magic";
	private static final Layer FIGHT_LAYER = new Layer(ProjectMagus.id("fight_2d"), 20);
	private static final Layer MAGIC_LAYER = new Layer(ProjectMagus.id("magic"), 10);

	/** Let go of the magic button this quickly without casting anything, and it does what it normally would. */
	private static final long TAP = 260;

	// Laid out the way that Mortal Kombat is: a button for each hand and each foot, and everything else round the outside.
	private static final ButtonBinding[] LIMBS = {
			fight(Buttons.X, "limb1", () -> Motions.press(1)), fight(Buttons.Y, "limb2", () -> Motions.press(2)),
			fight(Buttons.A, "limb3", () -> Motions.press(3)), fight(Buttons.B, "limb4", () -> Motions.press(4))};
	private static final ButtonBinding BLOCK = fight(Buttons.RIGHT_TRIGGER, "block", () -> {
		// Forwards and block gets somebody out of a combo, and so does both triggers, which is also a super when there is one.
		if (Fight2D.leaning(Minecraft.getInstance().options) > 0 && ClientMagic.caught || ControllableSupport.running()) {
			MagusKeys.breakOut();
		}
	});
	private static final ButtonBinding GRAB = fight(Buttons.LEFT_BUMPER, "grab", Motions::grab);
	private static final ButtonBinding LEFT = fight(Buttons.DPAD_LEFT, "left", () -> Motions.push('L'));
	private static final ButtonBinding RIGHT = fight(Buttons.DPAD_RIGHT, "right", () -> Motions.push('R'));
	private static final ButtonBinding UP = fight(Buttons.DPAD_UP, "up", () -> {
	});
	private static final ButtonBinding DOWN = fight(Buttons.DPAD_DOWN, "down", () -> Motions.push('D'));
	private static final ButtonBinding RUN = fight(Buttons.LEFT_TRIGGER, "run", () -> {
		if (BLOCK.isButtonDown()) {
			MagusKeys.breakOut();
		}
	});
	private static final ButtonBinding STAGE = fight(Buttons.RIGHT_BUMPER, "stage", Fight2D::useStage);
	private static final ButtonBinding FIGHT_BREAKER = fight(Buttons.LEFT_THUMB_STICK, "breaker", MagusKeys::breakOut);
	/** With no number keys to press: Select goes through what the dummy does, and the right stick starts over. */
	private static final ButtonBinding DRILL = fight(Buttons.SELECT, "drill", () -> pick(-1));
	private static final ButtonBinding RESET = fight(Buttons.RIGHT_THUMB_STICK, "reset", () -> pick(6));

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

	private static boolean running() {
		return RUN.isButtonDown();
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
			SLOTS[i] = magic(BUTTONS[i], "slot" + (i + 1), ControllableSupport::holding, () -> MagusKeys.cast(Minecraft.getInstance(), slot));
		}
		for (ButtonBinding binding : new ButtonBinding[] {LIMBS[0], LIMBS[1], LIMBS[2], LIMBS[3], LEFT, RIGHT, UP, DOWN, BLOCK, GRAB, PAD_BLOCK, RUN, STAGE, FIGHT_BREAKER, DRILL, RESET, HOLD, STRIKE, BREAKER, ULTIMATE, GRIMOIRE}) {
			registry.register(binding);
		}
		for (int i = 0; i < Spellbook.SLOTS; i++) {
			registry.register(SLOTS[i]);
		}
		// In a 2D match the sticks belong to Fight2D.
		ControllerEvents.UPDATE_MOVEMENT.register(Fight2D::active);
		ControllerEvents.UPDATE_CAMERA.register((yaw, pitch) -> Fight2D.active());
		// And so do the buttons on the select screen. There is no need for a pretend mouse when there is a grid to go round.
		int[] buttons = {Buttons.DPAD_LEFT, Buttons.DPAD_RIGHT, Buttons.DPAD_UP, Buttons.DPAD_DOWN, Buttons.A, Buttons.B, Buttons.Y};
		for (int i = 0; i < buttons.length; i++) {
			char what = "LRUDABE".charAt(i);
			registry.register(new ButtonBinding(buttons[i], "key.projectmagus.select." + Character.toLowerCase(what), FIGHT, SELECT_LAYER, OnPressHandler.create(context -> SelectScreen.open() ? Optional.of(() -> SelectScreen.pad(what)) : Optional.empty())));
		}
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
		public void poll() {
			Motions.stick(x() < -0.45F, x() > 0.45F, y() > 0.55F);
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
			return UP.isButtonDown() || y() < -0.6F;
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
			if (Fight2D.active()) {
				var player = Minecraft.getInstance().player;
				String input = player == null ? null : Notation.of(Spellbook.of(player).inSlot(slot));
				return input == null ? Component.empty() : Component.literal(input);
			}
			return glyph(SLOTS[slot]);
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
			return glyph(STAGE);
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
