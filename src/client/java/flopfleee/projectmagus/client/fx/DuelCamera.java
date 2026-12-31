package flopfleee.projectmagus.client.fx;

import flopfleee.projectmagus.duel.ScriptedDuel;
import flopfleee.projectmagus.net.MagusNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Dev feature: films duels. The showpiece gets one shot per beat; live fights get a camera that follows along. */
public final class DuelCamera {
	public record View(Vec3 position, float yaw, float pitch) {
	}

	/** A longer lens than normal play, which fills the frame with the duellists. */
	public static final float FOV = 50;

	private static MagusNetworking.Cinematic scene;
	private static int time;
	private static CameraType before = CameraType.FIRST_PERSON;
	private static boolean hidHud;
	// The free camera's rig, eased towards where it wants to be once a tick.
	private static Vec3 focus;
	private static Vec3 lastFocus;
	private static float reach;
	private static float lastReach;
	private static float orbit;
	private static float lastOrbit;
	private static float orbitSpeed;

	private DuelCamera() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (minecraft.level == null) {
				scene = null;
			} else if (scene != null && !minecraft.isPaused()) {
				time++;
				if (!scene.scripted()) {
					follow(minecraft);
				} else if (time > ScriptedDuel.LENGTH + 40) {
					stop();
				}
			}
		});
	}

	public static void handle(MagusNetworking.Cinematic payload) {
		if (payload.on()) {
			if (scene == null) {
				before = Minecraft.getInstance().options.getCameraType();
				// A live fight keeps the screen on, for the health bars and chat.
				hidHud = payload.scripted() && !Minecraft.getInstance().gui.hud.isHidden();
				if (hidHud) {
					Minecraft.getInstance().gui.hud.toggle();
				}
			}
			scene = payload;
			time = 0;
			focus = lastFocus = payload.centre().add(0, 1.2, 0);
			reach = lastReach = 14;
			orbit = lastOrbit = payload.yaw() + 90;
			orbitSpeed = 0;
			Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
		} else {
			stop();
		}
	}

	private static void stop() {
		if (scene != null) {
			scene = null;
			Minecraft.getInstance().options.setCameraType(before);
			if (hidHud && Minecraft.getInstance().gui.hud.isHidden()) {
				Minecraft.getInstance().gui.hud.toggle();
			}
		}
	}

	public static boolean active() {
		return scene != null;
	}

	/** Keeps both mages in frame, or whoever is still standing. */
	private static void follow(Minecraft minecraft) {
		Entity a = minecraft.level.getEntity(scene.first());
		Entity b = minecraft.level.getEntity(scene.second());
		lastFocus = focus;
		lastReach = reach;
		if (a == null && b == null) {
			return;
		}
		Vec3 one = (a == null ? b : a).position();
		Vec3 two = (b == null ? a : b).position();
		double apart = one.distanceTo(two);
		focus = focus.lerp(one.add(two).scale(0.5).add(0, 1.3, 0), 0.12);
		boolean over = a == null || b == null || a instanceof LivingEntity first && !first.isAlive() || b instanceof LivingEntity second && !second.isAlive();
		reach = Mth.lerp(0.07F, reach, (float) Mth.clamp(5.2 + apart * 0.8 + Math.abs(one.y - two.y) * 0.6, over ? 9 : 7, 22));
		// Swing round to stay side on to the fight, from whichever side is nearer, so nobody stands with their back to you.
		lastOrbit = orbit;
		float wanted = 0.1F;
		Vec3 line = two.subtract(one);
		if (line.horizontalDistance() > 2.5) {
			float side = (float) Math.toDegrees(Math.atan2(line.z, line.x)) + 90;
			float off = Mth.wrapDegrees(side - orbit);
			off = off > 90 ? off - 180 : off < -90 ? off + 180 : off;
			wanted = Mth.clamp(off * 0.05F, -2.6F, 2.6F) + 0.1F;
		}
		orbitSpeed = Mth.lerp(0.12F, orbitSpeed, wanted);
		orbit += orbitSpeed;
	}

	private static View free(float partial) {
		Vec3 look = lastFocus.lerp(focus, partial);
		float distance = Mth.lerp(partial, lastReach, reach);
		float angle = Mth.lerp(partial, lastOrbit, orbit) * Mth.DEG_TO_RAD;
		float height = 0.2F + 0.05F * Mth.sin((time + partial) * 0.011F);
		Vec3 eye = look.add(Mth.cos(angle) * distance, distance * height, Mth.sin(angle) * distance);
		Minecraft minecraft = Minecraft.getInstance();
		HitResult wall = minecraft.level.clip(new ClipContext(look, eye, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, minecraft.player));
		if (wall.getType() != HitResult.Type.MISS) {
			eye = wall.getLocation().lerp(look, 0.08);
		}
		return facing(eye, look);
	}

	private static View facing(Vec3 eye, Vec3 look) {
		Vec3 to = look.subtract(eye);
		float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
		float pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		return new View(eye, yaw, pitch);
	}

	/** Dev feature: the capture test puts the camera here. */
	public static View devView;

	public static View view(float partial) {
		if (devView != null || scene == null) {
			return devView;
		}
		if (!scene.scripted()) {
			return free(partial);
		}
		Entity a = Minecraft.getInstance().level.getEntity(scene.first());
		Entity b = Minecraft.getInstance().level.getEntity(scene.second());
		if (a == null || b == null) {
			return null;
		}
		float t = time + partial;
		// "along" runs from Player 1 to Player 2; "side" points towards the audience.
		Vec3 along = new Vec3(Mth.cos(scene.yaw() * Mth.DEG_TO_RAD), 0, Mth.sin(scene.yaw() * Mth.DEG_TO_RAD));
		Vec3 side = new Vec3(-along.z, 0, along.x);
		Vec3 one = a.getPosition(partial);
		Vec3 two = b.getPosition(partial);
		Vec3 centre = scene.centre();
		Vec3 eye;
		Vec3 look;
		if (t < ScriptedDuel.SOULS - 4) {
			float k = ease(t / (ScriptedDuel.SOULS - 4));
			eye = at(centre, along, side, Mth.lerp(k, -3.5F, 1.0F), Mth.lerp(k, 11.5F, 9), Mth.lerp(k, 3.6F, 1.9F));
			look = centre.add(0, 1.2, 0);
		} else if (t < ScriptedDuel.WALL - 2) {
			float k = ease((t - ScriptedDuel.SOULS) / 24);
			eye = at(one, along, side, Mth.lerp(k, 4.6F, 3.9F), Mth.lerp(k, 2.6F, 3.4F), Mth.lerp(k, 0.7F, 1.0F));
			look = one.add(0, 1.35, 0);
		} else if (t < ScriptedDuel.WALL + 27) {
			float k = ease((t - ScriptedDuel.WALL) / 27);
			eye = at(two, along, side, Mth.lerp(k, -5.6F, -5.0F), Mth.lerp(k, 6.6F, 5.4F), Mth.lerp(k, 2.3F, 1.9F));
			look = two.subtract(along.scale(2.2)).add(0, 1.3, 0);
		} else if (t < ScriptedDuel.SKY - 3) {
			float k = ease((t - ScriptedDuel.WALL - 27) / 30);
			eye = at(two, along, side, Mth.lerp(k, -7.6F, -6.6F), Mth.lerp(k, 2.6F, 1.6F), 1.2F);
			look = two.subtract(along.scale(1.5)).add(0, 1.5, 0);
		} else if (t < ScriptedDuel.AEGIS - 4) {
			// Low for the crouch, then the camera is dragged up into the sky after them.
			float k = ease((t - ScriptedDuel.SKY - 9) / 12);
			float climb = (float) (one.y - centre.y);
			eye = at(centre.subtract(along.scale(5.5)), along, side, Mth.lerp(k, 4.4F, 3.7F), Mth.lerp(k, 3.6F, 4.3F), Mth.lerp(k, 0.6F, climb - 1.4F));
			look = one.add(0, Mth.lerp(k, 1.2F, 1.9F), 0);
		} else if (t < ScriptedDuel.KICK + 1) {
			float k = ease((t - ScriptedDuel.AEGIS) / 14);
			eye = at(two, along, side, Mth.lerp(k, -6.4F, -5.6F), Mth.lerp(k, 5.6F, 4.9F), 1.0F);
			look = two.add(0, 2.5, 0);
		} else if (t < ScriptedDuel.KICK + 34) {
			// Side on to the rift, close enough to feel the kick, then swing with it.
			float k = ease((t - ScriptedDuel.KICK - 14) / 16);
			Vec3 anchor = centre.add(along.scale(5.5));
			eye = at(anchor, along, side, Mth.lerp(k, 1.6F, -1.2F), Mth.lerp(k, 5.2F, 6.4F), Mth.lerp(k, 1.3F, 1.5F));
			look = anchor.add(along.scale(Mth.lerp(k, 1.0F, -1.6F))).add(0, 1.25, 0);
		} else {
			// Low over the fallen, looking up at the one still standing.
			float k = ease((t - ScriptedDuel.KICK - 34) / 50);
			eye = at(two, along, side, Mth.lerp(k, -2.9F, -2.3F), Mth.lerp(k, 2.3F, 1.7F), Mth.lerp(k, 0.55F, 0.8F));
			look = one.add(0, 1.0, 0).lerp(two.add(0, 0.6, 0), 0.3);
		}
		return facing(eye, look);
	}

	private static Vec3 at(Vec3 origin, Vec3 along, Vec3 side, float a, float s, float up) {
		return origin.add(along.scale(a)).add(side.scale(s)).add(0, up, 0);
	}

	private static float ease(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}
}
