package flopfleee.projectmagus.client.arena;

import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.hud.ClientMagic;
import flopfleee.projectmagus.duel.Match2D;
import flopfleee.projectmagus.duel.Stage;
import flopfleee.projectmagus.magic.Ringcraft;
import flopfleee.projectmagus.net.MagusNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** The player's side of a 2D match: a camera off to one side, left and right instead of a mouse, and always facing the other mage. */
public final class Fight2D {
	/** What the fighter's keys and stick add up to. */
	public record Steering(Input keys, Vec2 move) {
	}

	private static MagusNetworking.Arena arena;
	private static Match2D.Phase phase = Match2D.Phase.LOADING;
	static int clock;
	static int firstWins;
	static int secondWins;
	private static boolean still = true;
	private static CameraType before = CameraType.FIRST_PERSON;
	private static boolean facingRight = true;

	/** How practice is going, or null in a real match. */
	public static MagusNetworking.ArenaPractice practice;

	static Component banner;
	static int bannerColour;
	static int bannerTicks;
	static int bannerAge;
	/** Health as last drawn, which trails behind the real thing. */
	static final float[] TRAIL = new float[2];
	static final float[] TRAIL_OLD = new float[2];
	private static final int[] TRAIL_WAIT = new int[2];
	private static final float[] LAST_HEALTH = new float[2];

	private static final MagusNetworking.ArenaMeters NOTHING = new MagusNetworking.ArenaMeters(Ringcraft.STAMINA, 0, 0, Ringcraft.STAMINA, 0, 0, -1);
	private static MagusNetworking.ArenaMeters meters = NOTHING;
	/** The last thing worth a word from each of them, and how long ago. */
	static final Component[] CALLS = new Component[2];
	static final int[] CALL_AGE = new int[2];

	/** A jump in progress: how fast it goes sideways, and how fast it should be going up if nobody has interfered. */
	private static boolean arcing;
	private static double arc;
	private static double rising;
	private static boolean grounded;
	private static boolean jumped;
	/** For spotting a double tap. */
	private static int lastLean;
	private static int tapped;
	private static int sinceTap = 100;
	/** Running because the second tap is still held. */
	private static boolean tapRun;

	private static Vec3 focus = Vec3.ZERO;
	private static Vec3 lastFocus = Vec3.ZERO;
	private static float reach;
	private static float lastReach;

	private Fight2D() {
	}

	public static void init() {
		Ringcraft.seenFighting = Fight2D::isFighter;
		ClientTickEvents.END_CLIENT_TICK.register(Fight2D::tick);
		UseItemCallback.EVENT.register((player, level, hand) -> level.isClientSide() && fighting() ? InteractionResult.FAIL : InteractionResult.PASS);
	}

	public static boolean active() {
		return arena != null;
	}

	/** Whether this player is one of the two, rather than watching. */
	public static boolean fighting() {
		LocalPlayer player = Minecraft.getInstance().player;
		return arena != null && player != null && (player.getId() == arena.first() || player.getId() == arena.second());
	}

	public static boolean isFighter(Entity entity) {
		return arena != null && (entity.getId() == arena.first() || entity.getId() == arena.second());
	}

	/** Which of the two this player is. */
	static int side() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && arena != null && player.getId() == arena.second() ? 1 : 0;
	}

	public static boolean leansRight() {
		return facingRight;
	}

	static boolean facingRight() {
		return facingRight;
	}

	static int flags(int side) {
		return side == 0 ? meters.flags1() : meters.flags2();
	}

	static int stamina(int side) {
		return side == 0 ? meters.stamina1() : meters.stamina2();
	}

	static int meter(int side) {
		return side == 0 ? meters.meter1() : meters.meter2();
	}

	/** Whether there is something of this player's own that the given flag is about. */
	static boolean mine(int flag) {
		return fighting() && (flags(side()) & flag) != 0;
	}

	/** Whether there is enough meter and stamina to break out of something. */
	public static boolean canBreak() {
		return fighting() && meter(side()) >= 2 * Ringcraft.BAR && stamina(side()) >= Ringcraft.STAMINA;
	}

	public static void onMeters(MagusNetworking.ArenaMeters payload) {
		meters = payload;
	}

	public static void onCall(MagusNetworking.ArenaCall payload) {
		int side = Math.clamp(payload.side(), 0, 1);
		CALLS[side] = Component.translatable("call.projectmagus." + payload.what());
		CALL_AGE[side] = 0;
	}

	public static void useStage() {
		ClientPlayNetworking.send(new MagusNetworking.Ring(2));
	}

	/** Whether the referee is holding this player still. */
	public static boolean waiting() {
		return still;
	}

	public static boolean practising() {
		return arena != null && practice != null;
	}

	static MagusNetworking.Arena arena() {
		return arena;
	}

	/** Whether there is still something to press. */
	public static boolean spellsShown() {
		return arena == null || phase.ordinal() < Match2D.Phase.FINISHER.ordinal();
	}

	static Match2D.Phase phase() {
		return phase;
	}

	static LivingEntity fighter(int index) {
		Minecraft minecraft = Minecraft.getInstance();
		return arena != null && minecraft.level != null && minecraft.level.getEntity(index == 0 ? arena.first() : arena.second()) instanceof LivingEntity living ? living : null;
	}

	// ------------------------------------------------------------------ from the server

	public static void onArena(MagusNetworking.Arena payload) {
		Minecraft minecraft = Minecraft.getInstance();
		if (payload.on()) {
			if (arena == null) {
				before = minecraft.options.getCameraType();
			}
			arena = payload;
			practice = null;
			meters = NOTHING;
			CALLS[0] = CALLS[1] = null;
			arcing = false;
			tapRun = false;
			phase = Match2D.Phase.LOADING;
			SelectScreen.reset();
			still = true;
			banner = null;
			facingRight = minecraft.player == null || minecraft.player.getId() != payload.second();
			focus = lastFocus = payload.centre().add(0, 5, 0);
			reach = lastReach = 24;
			for (int i = 0; i < 2; i++) {
				TRAIL[i] = TRAIL_OLD[i] = LAST_HEALTH[i] = 1;
			}
		} else {
			stop();
		}
		Motions.clear();
	}

	private static void stop() {
		if (arena != null) {
			arena = null;
			practice = null;
			banner = null;
			screen();
			Minecraft.getInstance().options.setCameraType(before);
		}
	}

	public static void onScore(MagusNetworking.ArenaScore score) {
		Match2D.Phase[] phases = Match2D.Phase.values();
		Match2D.Phase next = phases[Math.clamp(score.phase(), 0, phases.length - 1)];
		if (next == Match2D.Phase.INTRO && phase != next && arena != null) {
			// A new round is a cut, not a pan across from wherever the last one ended.
			focus = lastFocus = arena.centre().add(0, 2.6, 0);
			reach = lastReach = 13;
		}
		phase = next;
		screen();
		clock = score.clock();
		firstWins = score.firstWins();
		secondWins = score.secondWins();
		still = score.still();
	}

	/** The select screen is there for exactly as long as there is something to select. */
	private static void screen() {
		Minecraft minecraft = Minecraft.getInstance();
		if (arena != null && phase == Match2D.Phase.SELECT) {
			if (minecraft.gui.screen() == null) {
				minecraft.gui.setScreen(new SelectScreen());
			}
		} else if (minecraft.gui.screen() instanceof SelectScreen || minecraft.gui.screen() instanceof flopfleee.projectmagus.client.hud.VariationScreen screen && screen.choosing()) {
			minecraft.gui.setScreen(null);
		}
	}

	public static void onBanner(MagusNetworking.ArenaBanner payload) {
		banner = payload.text();
		bannerColour = payload.colour();
		bannerTicks = payload.ticks();
		bannerAge = 0;
	}

	// ------------------------------------------------------------------ each tick

	private static void tick(Minecraft minecraft) {
		if (minecraft.level == null) {
			stop();
			return;
		}
		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.isPaused()) {
			return;
		}
		if (Pad.current.inUse()) {
			if (player.hurtTime > 0 && player.hurtTime == player.hurtDuration - 1) {
				Pad.current.rumble(0.8F, 140);
			} else if (ClientMagic.comboAge == 1) {
				Pad.current.rumble(0.35F, 70);
			}
		}
		if (arena == null) {
			return;
		}
		minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		screen();
		if (phase == Match2D.Phase.FIGHT && clock > 0) {
			clock--;
		}
		if (banner != null && ++bannerAge > bannerTicks) {
			banner = null;
		}
		for (int i = 0; i < 2; i++) {
			LivingEntity fighter = fighter(i);
			float health = fighter == null ? LAST_HEALTH[i] : health(fighter);
			TRAIL_OLD[i] = TRAIL[i];
			if (health < LAST_HEALTH[i]) {
				TRAIL_WAIT[i] = 16; // the whole combo drains away at once, after it is over
			}
			LAST_HEALTH[i] = health;
			if (health >= TRAIL[i]) {
				TRAIL[i] = health;
			} else if (--TRAIL_WAIT[i] <= 0) {
				TRAIL[i] = Math.max(health, TRAIL[i] - 0.018F);
			}
		}
		Pad.current.poll();
		if (fighting()) {
			LivingEntity foe = fighter(player.getId() == arena.first() ? 1 : 0);
			if (foe != null && !mine(MagusNetworking.ArenaMeters.HELPLESS)) {
				lookAt(player, foe);
			}
			if (foe != null) {
				taps(minecraft.options);
				leap(player);
				makeRoom(player, foe);
			}
			// Both are on one line, and nothing in here has any business pushing them off it.
			double z = arena.centre().z;
			if (player.getZ() != z && Math.abs(player.getZ() - z) < 4) {
				player.setPos(player.getX(), player.getY(), z);
			}
			Vec3 motion = player.getDeltaMovement();
			player.setDeltaMovement(motion.x, motion.y, 0);
		}
		for (int i = 0; i < 2; i++) {
			if (CALLS[i] != null && ++CALL_AGE[i] > 34) {
				CALLS[i] = null;
			}
		}
		if (phase == Match2D.Phase.INTRO || phase == Match2D.Phase.FIGHT) {
			squareUp(fighter(0), fighter(1));
			squareUp(fighter(1), fighter(0));
		}
		film();
	}

	/** Which way the player is pushing: 1 towards the other one, -1 away, 0 neither. */
	public static int leaning(Options options) {
		boolean left = options.keyLeft.isDown() || Pad.current.left();
		boolean right = options.keyRight.isDown() || Pad.current.right();
		return left == right ? 0 : right == facingRight ? 1 : -1;
	}

	/** Two quick taps the same way are a dash. Hold the second one, going forwards, and it turns into a run. */
	private static void taps(Options options) {
		boolean left = options.keyLeft.isDown() || Pad.current.left();
		boolean right = options.keyRight.isDown() || Pad.current.right();
		int lean = left == right ? 0 : right ? 1 : -1; // by screen side, so passing over someone between taps can't confuse it
		sinceTap++;
		if (lean != lastLean) {
			if (lean != 0) {
				if (lean == tapped && sinceTap <= 6 && !still && !MagusKeys.blocking(Minecraft.getInstance())) {
					boolean forwards = lean > 0 == facingRight;
					ClientPlayNetworking.send(new MagusNetworking.Ring(forwards ? 0 : 1));
					tapRun = forwards;
					tapped = 0;
				} else {
					tapped = lean;
				}
				sinceTap = 0;
			}
			lastLean = lean;
		}
		tapRun &= lean != 0 && lean > 0 == facingRight;
	}

	/** Minecraft's own jump won't clear another player. This one does, and keeps going the way it started. */
	private static void leap(LocalPlayer player) {
		Vec3 motion = player.getDeltaMovement();
		if (arcing) {
			if (player.onGround() || Math.abs(motion.y - (rising - player.getGravity()) * 0.98) > 0.03) {
				arcing = false; // landed, or something has knocked them out of it
			} else {
				rising = motion.y - Ringcraft.ARC_PULL;
				player.setDeltaMovement(arc, rising, 0);
			}
		} else if (grounded && !player.onGround() && jumped && motion.y > 0.28 && motion.y < 0.37) {
			int lean = leaning(Minecraft.getInstance().options);
			arcing = true;
			arc = lean * (facingRight ? 1 : -1) * (player.isSprinting() ? Ringcraft.ARC * 1.25 : Ringcraft.ARC);
			rising = Ringcraft.JUMP - 0.08;
			player.setDeltaMovement(arc, rising, 0);
		}
		grounded = player.onGround();
		if (player.isSprinting() && mine(MagusNetworking.ArenaMeters.WINDED)) {
			player.setSprinting(false);
		}
	}

	/** This player's half of not standing inside the other one. The server does the computer's. */
	private static void makeRoom(LocalPlayer player, LivingEntity foe) {
		if (phase != Match2D.Phase.FIGHT || !player.onGround() || !foe.onGround() || ((flags(0) | flags(1)) & MagusNetworking.ArenaMeters.DOWN) != 0 || Math.abs(foe.getY() - player.getY()) > 0.6) {
			return;
		}
		double push = Ringcraft.apart(player.getX(), foe.getX(), facingRight);
		if (push != 0) {
			double edge = Stage.HALF_WIDTH + 0.2;
			player.setPos(Mth.clamp(player.getX() + push, arena.centre().x - edge, arena.centre().x + edge), player.getY(), player.getZ());
		}
	}

	/** Shoulders as well as eyes: from the side, a body left pointing the wrong way is all you see. */
	private static void squareUp(LivingEntity fighter, LivingEntity other) {
		if (fighter == null || other == null || fighter == Minecraft.getInstance().player) {
			return;
		}
		float yaw = phase == Match2D.Phase.INTRO ? (fighter == fighter(0) ? -90 : 90) : fighter.getYRot();
		fighter.setYBodyRot(yaw);
		fighter.setYHeadRot(yaw);
	}

	/** How full to draw someone's bar. The loser is kept on their feet by one point of health, but beaten is beaten. */
	static float health(LivingEntity fighter) {
		boolean beaten = fighter.getHealth() <= 1 && (practising() || phase.ordinal() > Match2D.Phase.FIGHT.ordinal());
		return beaten ? 0 : Mth.clamp(fighter.getHealth() / fighter.getMaxHealth(), 0, 1);
	}

	private static void lookAt(LocalPlayer player, LivingEntity foe) {
		double way = foe.getX() - player.getX();
		if (Math.abs(way) > 0.15) {
			facingRight = way > 0;
		}
		float yaw = facingRight ? -90 : 90;
		double up = foe.getY() + foe.getBbHeight() * 0.7 - player.getEyeY();
		float pitch = (float) Mth.clamp(-Mth.atan2(up, Math.max(0.6, Math.abs(way))) * Mth.RAD_TO_DEG, -80, 80);
		player.setYRot(yaw);
		player.setXRot(pitch);
		player.setYHeadRot(yaw);
		player.setYBodyRot(yaw);
	}

	/** Turns "left", "right", "up" and "down" into walking forwards, backing off, jumping and guarding. */
	public static Steering steer(Options options) {
		Pad pad = Pad.current;
		if (still || !fighting() || mine(MagusNetworking.ArenaMeters.HELPLESS)) {
			jumped = false;
			if (fighting() && !still) {
				// Lying there, crouch still means something: stay down a bit longer.
				boolean wait = options.keyShift.isDown() || options.keyDown.isDown() || pad.crouch();
				return new Steering(new Input(false, false, false, false, false, wait, false), Vec2.ZERO);
			}
			return new Steering(Input.EMPTY, Vec2.ZERO);
		}
		boolean left = options.keyLeft.isDown() || pad.left();
		boolean right = options.keyRight.isDown() || pad.right();
		boolean jump = options.keyJump.isDown() || options.keyUp.isDown() || pad.jump();
		jumped = jump;
		boolean low = options.keyShift.isDown() || options.keyDown.isDown() || pad.crouch();
		boolean forwards = left != right && right == facingRight;
		boolean back = left != right && !forwards;
		if (MagusKeys.blocking(Minecraft.getInstance())) {
			return new Steering(new Input(false, false, false, false, false, low, false), Vec2.ZERO); // rooted to the spot while blocking
		}
		boolean run = forwards && (options.keySprint.isDown() || pad.run() || tapRun) && !mine(MagusNetworking.ArenaMeters.WINDED);
		return new Steering(new Input(forwards, back, false, false, jump, low, run), new Vec2(0, forwards ? 1 : back ? -0.85F : 0));
	}

	// ------------------------------------------------------------------ the camera

	private static float halfWidthPerBlock() {
		var window = Minecraft.getInstance().getWindow();
		return (float) Math.tan(DuelCamera.FOV * 0.5 * Mth.DEG_TO_RAD) * window.getWidth() / Math.max(1, window.getHeight());
	}

	private static void film() {
		lastFocus = focus;
		lastReach = reach;
		LivingEntity a = fighter(0);
		LivingEntity b = fighter(1);
		if (a == null || b == null) {
			return;
		}
		Vec3 floor = arena.centre();
		// Once somebody has been finished off there is only one of them left to look at.
		boolean gone = a.isInvisible() || b.isInvisible();
		Vec3 one = (a.isInvisible() ? b : a).position();
		Vec3 two = (b.isInvisible() ? a : b).position();
		double apart = Math.abs(one.x - two.x);
		double top = Math.max(one.y, two.y) - floor.y;
		boolean close = phase == Match2D.Phase.FINISH || phase == Match2D.Phase.FINISHER || phase == Match2D.Phase.OVER || phase == Match2D.Phase.KNOCKOUT;
		double wide = (apart / 2 + (close ? 2.4 : 3)) / halfWidthPerBlock();
		double tall = (top + 4.4) / (2 * Math.tan(DuelCamera.FOV * 0.5 * Mth.DEG_TO_RAD)) + 1;
		float wanted = (float) Mth.clamp(Math.max(wide, tall), close ? 5.6 : 7.4, 24);
		if (meters.scene() >= 0) {
			wanted = 4.2F; // right in on a super
		}
		Vec3 middle = new Vec3((one.x + two.x) / 2, floor.y + 0.75 + wanted * 0.09 + Math.max(0, top - 0.6) * 0.55, floor.z);
		float ease = phase == Match2D.Phase.LOADING || phase == Match2D.Phase.SELECT || phase == Match2D.Phase.INTRO ? 0.07F : gone ? 0.06F : meters.scene() >= 0 ? 0.3F : 0.16F;
		focus = focus.lerp(middle, ease);
		reach = Mth.lerp(wanted > reach ? Math.max(ease, 0.12F) : ease * 0.5F, reach, wanted);
	}

	public static DuelCamera.View view(float partial) {
		if (arena == null) {
			return null;
		}
		Vec3 look = lastFocus.lerp(focus, partial);
		float distance = Mth.lerp(partial, lastReach, reach);
		return new DuelCamera.View(look.add(0, distance * 0.07, distance), 180, (float) Math.toDegrees(Math.atan(0.07)));
	}

}
