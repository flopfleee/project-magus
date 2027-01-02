package flopfleee.projectmagus.test;

import com.mrcrayfish.controllable.Controllable;
import com.mrcrayfish.controllable.client.input.ButtonStates;
import com.mrcrayfish.controllable.client.input.Buttons;
import com.mrcrayfish.controllable.client.input.Controller;
import com.mrcrayfish.controllable.client.input.DeviceInfo;
import java.util.HashSet;
import java.util.Set;

/** A controller nobody is holding. Its buttons go through everything a real one's would. */
final class FakePad extends Controller implements ArenaFilm.Hands {
	private final Set<Integer> down = new HashSet<>();
	private float leftX;
	private float leftY;
	private float rightX;
	private float rightY;
	int rumbles;
	net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext context;

	static FakePad plugIn() {
		FakePad pad = new FakePad();
		Controllable.getControllerManager().setActiveController(pad);
		return pad;
	}

	void hold(int button, boolean on) {
		if (on) {
			down.add(button);
		} else {
			down.remove(button);
		}
	}

	void rightStick(float x, float y) {
		rightX = x;
		rightY = y;
	}

	void leftStick(float x, float y) {
		leftX = x;
		leftY = y;
	}

	// The same few things the keyboard driver can do.

	@Override
	public void walk(int way) {
		leftStick(way, leftY);
	}

	@Override
	public void crouch(boolean on) {
		hold(Buttons.DPAD_DOWN, on);
	}

	@Override
	public void jump(boolean on) {
		hold(Buttons.DPAD_UP, on);
	}

	@Override
	public void strike(boolean on) {
		hold(Buttons.X, on);
	}

	@Override
	public void slot(int slot, boolean on) {
		// What it takes is different for each spell, so this does whatever is written next to it.
		var spell = context.computeOnClient(minecraft -> flopfleee.projectmagus.magic.Spellbook.of(minecraft.player).inSlot(slot));
		if (on) {
			context.runOnClient(minecraft -> {
				for (char way : flopfleee.projectmagus.magic.Notation.motion(spell).toCharArray()) {
					flopfleee.projectmagus.client.arena.Motions.push(way == 'D' ? 'D' : way == 'F' == flopfleee.projectmagus.client.arena.Fight2D.leansRight() ? 'R' : 'L');
				}
			});
		}
		hold(limb(flopfleee.projectmagus.magic.Notation.button(spell)), on);
	}

	static int limb(int number) {
		return new int[] {Buttons.X, Buttons.Y, Buttons.A, Buttons.B}[Math.max(1, number) - 1];
	}

	@Override
	public ButtonStates captureButtonStates() {
		ButtonStates states = new ButtonStates();
		down.forEach(button -> states.setState(button, true));
		states.setState(Buttons.LEFT_THUMB_STICK_UP, leftY <= -0.5F);
		states.setState(Buttons.LEFT_THUMB_STICK_DOWN, leftY >= 0.5F);
		states.setState(Buttons.LEFT_THUMB_STICK_LEFT, leftX <= -0.5F);
		states.setState(Buttons.LEFT_THUMB_STICK_RIGHT, leftX >= 0.5F);
		states.setState(Buttons.RIGHT_THUMB_STICK_UP, rightY <= -0.5F);
		states.setState(Buttons.RIGHT_THUMB_STICK_DOWN, rightY >= 0.5F);
		states.setState(Buttons.RIGHT_THUMB_STICK_LEFT, rightX <= -0.5F);
		states.setState(Buttons.RIGHT_THUMB_STICK_RIGHT, rightX >= 0.5F);
		return states;
	}

	@Override
	public boolean open() {
		return true;
	}

	@Override
	public void close() {
	}

	@Override
	public Number getJid() {
		return 77;
	}

	@Override
	public boolean isOpen() {
		return true;
	}

	@Override
	public String getName() {
		return "Pretend controller";
	}

	@Override
	public boolean supportsRumble() {
		return true;
	}

	@Override
	protected boolean internalRumble(float low, float high, int milliseconds) {
		rumbles++;
		return true;
	}

	@Override
	protected float internalGetLTriggerValue() {
		return down.contains(Buttons.LEFT_TRIGGER) ? 1 : 0;
	}

	@Override
	protected float internalGetRTriggerValue() {
		return down.contains(Buttons.RIGHT_TRIGGER) ? 1 : 0;
	}

	@Override
	protected float internalGetLThumbStickXValue() {
		return leftX;
	}

	@Override
	protected float internalGetLThumbStickYValue() {
		return leftY;
	}

	@Override
	protected float internalGetRThumbStickXValue() {
		return rightX;
	}

	@Override
	protected float internalGetRThumbStickYValue() {
		return rightY;
	}

	@Override
	public DeviceInfo getInfo() {
		return DeviceInfo.EMPTY;
	}
}
