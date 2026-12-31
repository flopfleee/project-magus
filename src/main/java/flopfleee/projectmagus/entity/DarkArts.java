package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The darkness Noctharoth leaves lying about. Each of these goes on by itself, so later on several can be out at once. */
public final class DarkArts {
	public static final int REND_TELL = 24;
	public static final int REND_AGAIN = 46;
	public static final double REND_LENGTH = 24;
	public static final double REND_WIDTH = 1.25;
	public static final int STITCH_TICKS = 110;
	public static final double STITCH_LEASH = 4.5;
	public static final double NIGHT_RADIUS = 17;
	public static final double NIGHT_SPEED = 0.27;
	public static final int NIGHT_TELL = 16;
	/** Half the width of the way out, in radians. */
	public static final double NIGHT_GAP = 0.42;
	public static final int LINE_TELL = 30;
	public static final int LINE_LIFE = 40;
	public static final double LINE_WIDTH = 0.85;
	public static final int SHADE_BEHIND = 28;
	public static final int SHADE_TICKS = 190;
	public static final double BOLT_SPEED = 0.85;
	public static final double STEP_RADIUS = 4.8;
	public static final double SUN_RADIUS = 11;
	public static final int SUN_LOCK = 44;
	public static final int SUN_LAND = 96;

	private DarkArts() {
	}

	/** Something that is out there until it is over. */
	abstract static class Hazard {
		final NoctharothEntity god;
		int age;

		Hazard(NoctharothEntity god) {
			this.god = god;
		}

		ServerLevel level() {
			return (ServerLevel) god.level();
		}

		/** @return whether it is still going */
		abstract boolean tick();

		/** Where someone who understood it would go, or null if they are all right where they are. For the computer's mages. */
		Vec3 refuge(LivingEntity who) {
			return null;
		}

		boolean hit(LivingEntity victim, String type, float amount, Vec3 knock, int stun) {
			if (SpellEngine.strike(god, victim, god, type, amount, knock)) {
				if (stun > 0) {
					SpellEngine.stagger(victim, stun);
				}
				return true;
			}
			return false;
		}
	}

	static Vec3 flat(Vec3 v) {
		return new Vec3(v.x, 0, v.z);
	}

	/** How far a point is from a line on the ground, looking down. */
	private static double off(Vec3 point, Vec3 from, Vec3 along, double length) {
		Vec3 to = flat(point.subtract(from));
		double on = Mth.clamp(to.dot(along), 0, length);
		return to.subtract(along.scale(on)).length();
	}

	/** Out of a circle by the shortest way. */
	static Vec3 leave(LivingEntity who, Vec3 centre, double radius) {
		Vec3 out = flat(who.position().subtract(centre));
		if (out.length() > radius + 0.8) {
			return null;
		}
		return centre.add((out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize()).scale(radius + 2.5));
	}

	/** Three claws through the world. The tears stay open for a second, and then they burst. */
	static final class Rend extends Hazard {
		private final Vec3 from;
		private final Vec3[] ways = new Vec3[3];

		Rend(NoctharothEntity god, Vec3 at) {
			super(god);
			from = god.position();
			Vec3 way = flat(at.subtract(from)).normalize();
			for (int i = 0; i < 3; i++) {
				ways[i] = way.yRot((i - 1) * 0.36F);
				god.show(NoctharothEntity.FX_REND, from, ways[i], null);
			}
		}

		@Override
		boolean tick() {
			age++;
			if (age == REND_TELL || age == REND_AGAIN) {
				boolean again = age == REND_AGAIN;
				double wide = again ? REND_WIDTH * 1.5 : REND_WIDTH;
				MagusSounds.play(level(), from.add(ways[1].scale(6)), MagusSounds.DARK_REND, 3, again ? 0.7F : 1);
				for (LivingEntity victim : god.foes(REND_LENGTH)) {
					for (Vec3 way : ways) {
						if (off(victim.position(), from, way, REND_LENGTH) > wide + victim.getBbWidth() / 2 || Math.abs(victim.getY() - from.y) > 6) {
							continue;
						}
						if (!again && Wards.isParrying(victim, from)) {
							Wards.parried(victim, victim.getEyePosition());
							god.jolt(60);
							break;
						}
						hit(victim, "rend_the_veil", again ? 6 : 9, again ? new Vec3(0, 0.6, 0) : way.scale(0.5).add(0, 0.35, 0), 12);
						break;
					}
				}
			}
			return age < REND_AGAIN;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			for (Vec3 way : ways) {
				if (off(who.position(), from, way, REND_LENGTH) < REND_WIDTH * 1.5 + 0.8) {
					Vec3 side = way.cross(new Vec3(0, 1, 0));
					double which = flat(who.position().subtract(from)).dot(side) >= 0 ? 1 : -1;
					return who.position().add(side.scale(4 * which));
				}
			}
			return null;
		}
	}

	/** Nails somebody's shadow to the floor. They can fight, but not leave. */
	static final class Stitch extends Hazard {
		private final LivingEntity victim;
		private final Vec3 at;

		Stitch(NoctharothEntity god, LivingEntity victim) {
			super(god);
			this.victim = victim;
			this.at = victim.position();
			god.show(NoctharothEntity.FX_STITCH, SpellActions.ground(level(), at, 6), new Vec3(STITCH_TICKS, 0, 0), victim);
			MagusSounds.play(level(), at, MagusSounds.DARK_STITCH, 2, 1);
		}

		@Override
		boolean tick() {
			if (++age >= STITCH_TICKS || !victim.isAlive() || victim.isRemoved()) {
				return false;
			}
			Vec3 out = flat(victim.position().subtract(at));
			if (age > 12 && out.length() > STITCH_LEASH) {
				// It tears free, and it hurts.
				hit(victim, "shadowstitch", 9, out.normalize().scale(-0.7).add(0, 0.35, 0), 10);
				MagusSounds.play(level(), victim.position(), MagusSounds.DARK_STITCH, 2, 0.6F);
				god.show(NoctharothEntity.FX_TORN, victim.position(), out, victim);
				return false;
			}
			return true;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			return who == victim && flat(who.position().subtract(at)).length() > STITCH_LEASH - 1.4 ? at : null;
		}
	}

	/** A wall of night that closes in from all sides, with one way out of it. */
	static final class Night extends Hazard {
		private final Vec3 centre;
		private final double gap;
		private final Map<LivingEntity, Integer> touched = new HashMap<>();

		Night(NoctharothEntity god, Vec3 centre, double gap) {
			super(god);
			this.centre = centre;
			this.gap = gap;
			god.show(NoctharothEntity.FX_NIGHT, SpellActions.ground(level(), centre, 8), new Vec3(Math.cos(gap), 0, Math.sin(gap)), null);
		}

		private double radius() {
			return NIGHT_RADIUS - Math.max(0, age - NIGHT_TELL) * NIGHT_SPEED;
		}

		private boolean through(Vec3 point) {
			Vec3 to = point.subtract(centre);
			return Math.abs(Mth.wrapDegrees(Math.toDegrees(Math.atan2(to.z, to.x) - gap))) < Math.toDegrees(NIGHT_GAP);
		}

		@Override
		boolean tick() {
			age++;
			if (age < NIGHT_TELL) {
				return true;
			}
			double radius = radius();
			boolean shut = radius < 1.6;
			if (shut) {
				MagusSounds.play(level(), centre, MagusSounds.DARK_SHUT, 3, 1);
				god.show(NoctharothEntity.FX_BURST, centre, new Vec3(3.5, 0, 0), null);
			}
			for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(NIGHT_RADIUS + 2, 7, NIGHT_RADIUS + 2), e -> SpellEngine.canHarm(god, e))) {
				double out = flat(victim.position().subtract(centre)).length();
				if (shut ? out < 3 : Math.abs(out - radius) < 0.75 && !through(victim.position()) && age - touched.getOrDefault(victim, -100) > 16) {
					touched.put(victim, age);
					hit(victim, "closing_night", shut ? 14 : 8, shut ? new Vec3(0, 0.7, 0) : flat(centre.subtract(victim.position())).normalize().scale(0.45).add(0, 0.25, 0), shut ? 14 : 0);
				}
			}
			return !shut;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			double out = flat(who.position().subtract(centre)).length();
			return out > radius() + 1.5 ? null : centre.add(Math.cos(gap) * (radius() + 4), 0, Math.sin(gap) * (radius() + 4));
		}
	}

	/** Dead stars hang in the air, and then something joins them up. */
	static final class Constellation extends Hazard {
		private final List<Vec3> stars = new ArrayList<>();
		private final List<Vec3[]> lines = new ArrayList<>();
		private final int rounds;
		private int round;

		Constellation(NoctharothEntity god, Vec3 centre, int count, int rounds) {
			super(god);
			this.rounds = rounds;
			double turn = god.getRandom().nextFloat() * Math.PI * 2;
			for (int i = 0; i < count; i++) {
				double angle = turn + i * Math.PI * 2 / count;
				double out = i % 2 == 0 ? 8.5 : 4 + god.getRandom().nextFloat() * 2;
				stars.add(SpellActions.ground(level(), centre.add(Math.cos(angle) * out, 1, Math.sin(angle) * out), 8));
			}
			join();
		}

		private void join() {
			lines.clear();
			int skip = round == 0 ? 1 : round == 1 ? 2 : 3;
			for (int i = 0; i < stars.size(); i++) {
				Vec3 from = stars.get(i);
				Vec3 to = stars.get((i + skip) % stars.size());
				lines.add(new Vec3[] {from, to});
				god.show(NoctharothEntity.FX_LINE, from, to.subtract(from), null);
			}
			MagusSounds.play(level(), stars.getFirst(), MagusSounds.DARK_STARS, 3, 0.9F + 0.12F * round);
		}

		@Override
		boolean tick() {
			if (++age < LINE_TELL) {
				return true;
			}
			if (age == LINE_TELL) {
				MagusSounds.play(level(), stars.getFirst(), MagusSounds.DARK_REND, 2.5F, 1.4F);
				for (LivingEntity victim : god.foes(40)) {
					for (Vec3[] line : lines) {
						Vec3 along = flat(line[1].subtract(line[0]));
						if (off(victim.position(), line[0], along.normalize(), along.length()) < LINE_WIDTH && Math.abs(victim.getY() - line[0].y) < 5) {
							hit(victim, "dead_constellation", 10, new Vec3(0, 0.4, 0), 10);
							break;
						}
					}
				}
			}
			if (age >= LINE_LIFE) {
				if (++round >= rounds) {
					return false;
				}
				age = 0;
				join();
			}
			return true;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			for (Vec3[] line : lines) {
				Vec3 along = flat(line[1].subtract(line[0]));
				if (age < LINE_TELL && off(who.position(), line[0], along.normalize(), along.length()) < LINE_WIDTH + 0.7) {
					Vec3 side = along.normalize().cross(new Vec3(0, 1, 0));
					return who.position().add(side.scale(flat(who.position().subtract(line[0])).dot(side) >= 0 ? 3 : -3));
				}
			}
			return null;
		}
	}

	/** Somebody's own shadow gets up and walks exactly where they walked. */
	static final class Shade extends Hazard {
		private final LivingEntity victim;
		private final Deque<Vec3> trail = new ArrayDeque<>();
		private int bitten = -100;

		Shade(NoctharothEntity god, LivingEntity victim) {
			super(god);
			this.victim = victim;
			MagusSounds.play(level(), victim.position(), MagusSounds.DARK_SHADE, 2, 1);
		}

		@Override
		boolean tick() {
			if (++age >= SHADE_TICKS || !victim.isAlive() || victim.isRemoved()) {
				return false;
			}
			trail.addLast(victim.position());
			if (trail.size() <= SHADE_BEHIND) {
				if (age % 4 == 0) {
					god.show(NoctharothEntity.FX_SHADE, trail.getFirst(), new Vec3(age / (double) SHADE_BEHIND, 0, 0), victim);
				}
				return true;
			}
			Vec3 at = trail.removeFirst();
			god.show(NoctharothEntity.FX_SHADE, at, new Vec3(1, 0, 0), victim);
			if (age - bitten > 24 && victim.position().distanceTo(at) < 1.1) {
				bitten = age;
				hit(victim, "own_shadow", 7, victim.getLookAngle().multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.35, 0), 0);
				MagusSounds.play(level(), at, MagusSounds.DARK_SHADE, 1.5F, 1.5F);
			}
			return true;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			// Anywhere, as long as they don't stand about.
			return who == victim && trail.size() >= SHADE_BEHIND && trail.getFirst().distanceTo(who.position()) < 2.6
					? who.position().add(flat(who.position().subtract(god.position())).normalize().yRot(1.3F).scale(5)) : null;
		}
	}

	/** What it was given, given back. */
	static final class Bolt extends Hazard {
		private Vec3 pos;
		private final Vec3 way;

		Bolt(NoctharothEntity god, Vec3 from, Vec3 to) {
			super(god);
			this.pos = from;
			this.way = to.subtract(from).normalize().scale(BOLT_SPEED);
			god.show(NoctharothEntity.FX_BOLT, from, way, null);
			MagusSounds.play(level(), from, MagusSounds.DARK_BOLT, 1.5F, 0.9F + god.getRandom().nextFloat() * 0.3F);
		}

		@Override
		boolean tick() {
			if (++age > 60) {
				return false;
			}
			Vec3 next = pos.add(way);
			SkullWallEntity wall = Wards.wallBetween(level(), pos, next, god);
			if (wall != null) {
				wall.absorb(next, 1);
				return false;
			}
			HitResult block = level().clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, god));
			if (block.getType() != HitResult.Type.MISS) {
				god.show(NoctharothEntity.FX_BURST, block.getLocation(), new Vec3(1, 0, 0), null);
				return false;
			}
			for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(pos, next).inflate(0.45), e -> SpellEngine.canHarm(god, e))) {
				if (Wards.isParrying(victim, pos)) {
					Wards.parried(victim, victim.getEyePosition());
					god.jolt(16);
					return false;
				}
				hit(victim, "veil_of_nothing", 5, way.scale(0.35).add(0, 0.12, 0), 4);
				god.show(NoctharothEntity.FX_BURST, next, new Vec3(1, 0, 0), null);
				return false;
			}
			pos = next;
			return true;
		}
	}

	/** Comes up through the floor, all of it at once. */
	static final class Surface extends Hazard {
		private final Vec3 at;
		private final int due;

		Surface(NoctharothEntity god, Vec3 at, int due) {
			super(god);
			this.at = at;
			this.due = due;
			god.show(NoctharothEntity.FX_STEP, at, new Vec3(due, 0, 0), null);
		}

		@Override
		boolean tick() {
			if (++age < due) {
				return true;
			}
			MagusSounds.play(level(), at, MagusSounds.GOD_LIMB, 4, 0.6F);
			god.show(NoctharothEntity.FX_BURST, at, new Vec3(STEP_RADIUS, 0, 0), null);
			for (LivingEntity victim : god.foes(10)) {
				Vec3 out = flat(victim.position().subtract(at));
				if (out.length() < STEP_RADIUS) {
					hit(victim, "shade_step", 11, (out.lengthSqr() < 0.01 ? Vec3.ZERO : out.normalize().scale(0.6)).add(0, 1.0, 0), 14);
				}
			}
			return false;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			return leave(who, at, STEP_RADIUS);
		}
	}
}
