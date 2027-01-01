package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.ConjuredEntity;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The second half of the spellbook, from comics, anime and novels rather than swords and lightning. {@link SpellActions}
 * calls these for any spell it doesn't handle itself. What they leave in the world is a {@link ConjuredEntity}.
 */
public final class Arcana {
	/** Attacks that come up through the floor, which is no place to be when you are a shadow on it. */
	private static final Set<String> GROUND = Set.of("frost_fangs", "grave_hands", "titans_rise", "tidebreaker", "meteor_dive", "unmaking");
	/** Things no ward gets a say in. */
	private static final Set<String> UNSTOPPABLE = Set.of("unmaking", "slam", "sympathy", "echo_of_pain", "standstill", "fire_eater", "salt_burn");
	private static final int UNMAKING_LOCK = 5;
	private static final double UNMAKING_WIDTH = 0.75;

	private Arcana() {
	}

	private static ServerLevel level(CasterState s) {
		return (ServerLevel) s.caster.level();
	}

	/** Plays a spell's own flourish on every client near by. */
	public static void show(ServerLevel level, Spell spell, Entity entity, Vec3 at, Vec3 dir) {
		MagusNetworking.effect(level, FxKind.ARCANA, entity, at, dir, spell.ordinal());
	}

	private static ConjuredEntity conjure(CasterState s, LivingEntity target, Vec3 at, Vec3 dir) {
		ConjuredEntity entity = new ConjuredEntity(level(s), s.casting, s.caster, target, at, dir);
		level(s).addFreshEntity(entity);
		return entity;
	}

	/** Everything of one spell near a point that is still going. */
	private static List<ConjuredEntity> near(ServerLevel level, Vec3 at, double range, Predicate<ConjuredEntity> test) {
		return level.getEntitiesOfClass(ConjuredEntity.class, new AABB(at, at).inflate(range), e -> e.isLive() && test.test(e));
	}

	// ------------------------------------------------------------------ the cast itself

	static void start(CasterState s) {
		if (s.casting.needsRelic()) {
			Mythics.start(s);
		} else {
			ObjectSpells.start(s);
		}
		MagusSounds.play(level(s), s.caster.position(), MagusSounds.of(s.casting, false), 1.2F, 1);
		if (s.casting == Spell.PHOENIX_RISE) {
			s.invulnerable = Math.max(s.invulnerable, Spell.PHOENIX_RISE.windup + 1); // beats whatever was about to hit you
		}
	}

	static void windup(CasterState s) {
		if (s.casting == Spell.UNMAKING && s.castTick == Spell.UNMAKING.windup - UNMAKING_LOCK) {
			// From here it goes where it is pointing, whatever anyone does.
			s.aim = SpellActions.aimAt(s, s.caster.getLookAngle());
			show(level(s), s.casting, s.caster, s.caster.getEyePosition(), s.aim.scale(0.01));
		}
	}

	/** How far apart two doorways can be. */
	private static final double DOOR_REACH = 64;
	/** The wait between placing one doorway and the next. */
	static final int DOOR_PAUSE = 12;

	static void release(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 look = caster.getLookAngle();
		Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
		Vec3 feet = caster.position();
		switch (s.casting) {
			case PHOENIX_RISE -> {
				s.featherFall = 50;
				SpellEngine.impulse(caster, flat.scale(0.38).add(0, 0.92, 0));
				show(level, s.casting, caster, feet, flat);
			}
			case MOON_CHAKRAM -> conjure(s, null, caster.getEyePosition().add(look.scale(0.8)).subtract(0, 0.35, 0), SpellActions.aimAt(s, look));
			case TIDEBREAKER -> {
				Vec3 dir = SpellActions.aimAt(s, look).multiply(1, 0, 1).normalize();
				conjure(s, null, SpellActions.ground(level, feet.add(dir.scale(1.6)), 3), dir);
			}
			case WILL_O_WISPS -> {
				Vec3 middle = SpellActions.ground(level, s.target != null ? s.target.position() : SpellActions.lookPoint(caster, s.casting.range), 8);
				for (int i = 0; i < 3; i++) {
					double angle = Math.toRadians(caster.getYRot()) + i * Math.PI * 2 / 3;
					conjure(s, null, middle.add(Math.cos(angle) * 1.9, 0.6, Math.sin(angle) * 1.9), Vec3.ZERO);
				}
			}
			case STONE_FORM, SHADOW_SWIM -> {
				SpellActions.loosen(s);
				s.landed = true;
				conjure(s, null, feet, Vec3.ZERO);
				show(level, s.casting, caster, feet, flat);
				if (s.casting == Spell.STONE_FORM) {
					SpellEngine.setRooted(caster, Spell.STONE_FORM.active);
				}
			}
			case ORBIT_WARDS -> {
				near(level, feet, 6, e -> e.spell() == Spell.ORBIT_WARDS && e.getOwner() == caster).forEach(MagicEntity::purge);
				conjure(s, null, feet, Vec3.ZERO);
			}
			case GOLDEN_THREAD -> thread(s, look);
			case TRADING_PLACES -> trade(s);
			case HUSH -> hush(s, look);
			case THORN_CIRCLE -> conjure(s, s.target, SpellActions.ground(level, s.target != null ? s.target.position() : SpellActions.lookPoint(caster, s.casting.range), 8), Vec3.ZERO);
			case DAMOCLES, ECHO_OF_PAIN, SYMPATHY, PUPPET_STRINGS -> bind(s);
			case COUNTERSPELL -> counter(s);
			case UPSIDE_DOWN, STARFALL -> conjure(s, null, SpellActions.ground(level, s.target != null ? s.target.position() : SpellActions.lookPoint(caster, s.casting.range), 10), Vec3.ZERO);
			case SANCTUARY, INNER_SANCTUM -> {
				conjure(s, null, SpellActions.ground(level, feet, 4), Vec3.ZERO);
				show(level, s.casting, caster, feet, Vec3.ZERO);
			}
			case SHADOW_HOUNDS -> {
				if (s.target != null) {
					for (int side : new int[] {-1, 1}) {
						Vec3 at = SpellActions.ground(level, feet.add(flat.cross(new Vec3(0, 1, 0)).scale(side * 1.3)).add(flat.scale(0.8)), 4);
						conjure(s, s.target, at, flat);
					}
				}
			}
			case DOORWAYS -> doorways(s, look);
			case UNMAKING -> unmake(s);
			default -> {
				if (s.casting.needsRelic()) {
					Mythics.release(s);
				} else if (s.casting.isDark()) {
					Forbidden.release(s);
				} else if (s.casting.isHoly()) {
					Hallowed.release(s);
				} else if (s.casting.isUltimate()) {
					Ultimates.release(s);
				} else {
					ObjectSpells.release(s);
				}
			}
		}
	}

	static void active(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		int t = s.castTick - s.casting.windup;
		switch (s.casting) {
			case PHOENIX_RISE -> {
				if (s.landed) {
					return;
				}
				Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
				for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().expandTowards(flat.scale(1.1)).inflate(0.45, 0.3, 0.45), e -> SpellEngine.canHarm(caster, e))) {
					s.landed = true;
					if (Wards.isParrying(victim, caster.getEyePosition())) {
						Wards.parried(victim, victim.getEyePosition());
						SpellEngine.stagger(caster, 24);
						return;
					}
					if (SpellEngine.strike(caster, victim, caster, "phoenix_rise", 5, flat.scale(0.22).add(0, 0.95, 0))) {
						victim.igniteForSeconds(2);
						SpellEngine.stagger(victim, 16);
						MagusNetworking.animate(victim, "juggled");
					}
					MagusSounds.play(level, caster.position(), MagusSounds.of(Spell.PHOENIX_RISE, true), 1.4F, 1);
				}
			}
			case THOUSAND_HANDS -> pummel(s, t);
			case GOLDEN_THREAD -> {
				Vec3 to = s.aim.subtract(caster.position());
				if (!s.landed && (to.length() < 2.4 || t > 1 && caster.getKnownMovement().length() < 0.05 && caster.horizontalCollision)) {
					s.landed = true;
					SpellEngine.impulse(caster, new Vec3(caster.getDeltaMovement().x * 0.12, 0.3, caster.getDeltaMovement().z * 0.12));
				} else if (!s.landed) {
					s.featherFall = Math.max(s.featherFall, 30);
					SpellEngine.impulse(caster, to.normalize().scale(1.35));
				}
			}
			case SHADOW_SWIM -> {
				Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
				SpellEngine.impulse(caster, new Vec3(flat.x * 0.58, caster.onGround() ? -0.1 : caster.getDeltaMovement().y, flat.z * 0.58));
			}
			default -> {
			}
		}
	}

	/** Runs however the cast finished. */
	static void end(CasterState s) {
		ObjectSpells.end(s);
		if (s.casting == Spell.SHADOW_SWIM && s.castTick >= Spell.SHADOW_SWIM.windup) {
			LivingEntity caster = s.caster;
			ServerLevel level = level(s);
			show(level, s.casting, caster, caster.position(), Vec3.ZERO);
			MagusSounds.play(level, caster.position(), MagusSounds.of(Spell.SHADOW_SWIM, true), 1.3F, 1);
			for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(1.2, 0.4, 1.2), e -> SpellEngine.canHarm(caster, e))) {
				if (!Wards.isParrying(victim, caster.position()) && SpellEngine.strike(caster, victim, caster, "shadow_swim", 4, new Vec3(0, 0.82, 0))) {
					SpellEngine.stagger(victim, 14);
				}
			}
		} else if (s.casting == Spell.STONE_FORM) {
			SpellEngine.setRooted(s.caster, 0);
		}
	}

	// ------------------------------------------------------------------ one at a time

	private static void thread(CasterState s, Vec3 look) {
		LivingEntity caster = s.caster;
		Vec3 eye = caster.getEyePosition();
		HitResult hit = level(s).clip(new ClipContext(eye, eye.add(look.scale(24)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
		LivingEntity hooked = s.forcedTarget != null ? s.forcedTarget : Targeting.find(caster, 24);
		if (hooked != null) {
			s.aim = hooked.position().add(0, 0.6, 0);
		} else if (hit.getType() != HitResult.Type.MISS) {
			s.aim = hit.getLocation().subtract(look.scale(0.4)).add(0, 0.6, 0);
		} else {
			s.aim = eye.add(look.scale(9)); // nothing to catch: it still tugs you a little way
		}
		s.landed = false;
		SpellActions.loosen(s);
		conjure(s, hooked, s.aim, Vec3.ZERO);
	}

	private static void trade(CasterState s) {
		LivingEntity caster = s.caster;
		LivingEntity other = s.forcedTarget != null ? s.forcedTarget : Targeting.find(caster, Spell.TRADING_PLACES.range);
		ServerLevel level = level(s);
		if (other == null || other.getBbWidth() > 2.5F || other.distanceTo(caster) > Spell.TRADING_PLACES.range || !caster.hasLineOfSight(other)) {
			return;
		}
		if (Wards.isParrying(other, caster.getEyePosition())) {
			Wards.parried(other, other.getEyePosition());
			return;
		}
		Vec3 here = caster.position();
		Vec3 there = other.position();
		SpellActions.loosen(s);
		SpellActions.teleport(caster, there, caster.getYRot() + 180, caster.getXRot());
		SpellActions.teleport(other, here, other.getYRot(), other.getXRot());
		SpellEngine.stagger(other, 7);
		show(level, s.casting, caster, here, there.subtract(here));
		MagusSounds.play(level, there, MagusSounds.of(s.casting, true), 1.4F, 1);
	}

	private static void hush(CasterState s, Vec3 look) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 eye = caster.getEyePosition();
		show(level, s.casting, caster, eye, look);
		MagusSounds.play(level, eye, MagusSounds.of(s.casting, true), 1.6F, 1);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(Spell.HUSH.range), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 centre = Titan.middle(victim, caster);
			if (!SpellActions.inCone(eye, look, centre, Spell.HUSH.range, 0.72) || Wards.wallBetween(level, eye, centre, caster) != null) {
				continue;
			}
			if (Wards.isParrying(victim, eye)) {
				Wards.parried(victim, victim.getEyePosition());
				SpellEngine.state(caster).hush = 40; // said right back
				continue;
			}
			if (SpellEngine.strike(caster, victim, caster, "hush", 2, look.multiply(1, 0, 1).normalize().scale(0.35))) {
				CasterState theirs = SpellEngine.state(victim);
				if (theirs.casting != null && theirs.casting.kind == SpellKind.ASSAULT) {
					SpellEngine.interrupt(theirs, 8);
				}
				theirs.hush = 60;
				theirs.dirty = true;
			}
		}
	}

	/** Spells that tie something to one particular person. They have to be able to see them, and a ward shrugs it off. */
	private static void bind(CasterState s) {
		LivingEntity caster = s.caster;
		LivingEntity victim = s.target;
		ServerLevel level = level(s);
		if (victim == null || !victim.isAlive() || victim.distanceTo(caster) > s.casting.range + 3 || !caster.hasLineOfSight(victim)) {
			return;
		}
		Vec3 eye = caster.getEyePosition();
		Vec3 centre = Titan.middle(victim, caster);
		SkullWallEntity wall = Wards.wallBetween(level, eye, centre, caster);
		if (wall != null) {
			wall.absorb(centre, 2);
			return;
		}
		if (Wards.isParrying(victim, eye)) {
			Wards.parried(victim, victim.getEyePosition());
			SpellEngine.stagger(caster, 14);
			return;
		}
		Spell spell = s.casting;
		if (spell == Spell.ECHO_OF_PAIN || spell == Spell.SYMPATHY || spell == Spell.PUPPET_STRINGS) {
			if (!SpellEngine.strike(caster, victim, caster, spell.id(), 2, Vec3.ZERO)) {
				return;
			}
		}
		if (spell == Spell.PUPPET_STRINGS) {
			MagusNetworking.animate(victim, "puppet");
		}
		near(level, centre, 8, e -> e.spell() == spell && e.getTarget() == victim && e.getOwner() == caster).forEach(MagicEntity::purge);
		MagusSounds.play(level, centre, MagusSounds.of(spell, spell != Spell.DAMOCLES), 1, 1.15F);
		show(level, spell, victim, centre, eye.subtract(centre));
		conjure(s, victim, spell == Spell.DAMOCLES ? SpellActions.ground(level, victim.position(), 6) : centre, Vec3.ZERO);
	}

	/** Nothing at all if they weren't casting, and then you are the one left standing there. */
	private static void counter(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		LivingEntity other = s.forcedTarget != null ? s.forcedTarget : Targeting.find(caster, Spell.COUNTERSPELL.range);
		CasterState theirs = other == null ? null : SpellEngine.peek(other);
		boolean caught = theirs != null && theirs.casting != null && theirs.casting.kind == SpellKind.ASSAULT
				&& (theirs.inWindup() || theirs.casting == Spell.SKYBREAKER && theirs.castTick < SpellActions.SKY_STRIKE_TICK);
		show(level, s.casting, caster, caster.getEyePosition(), caught ? other.getEyePosition().subtract(caster.getEyePosition()) : caster.getLookAngle());
		if (!caught) {
			return;
		}
		s.landed = true;
		s.mana = Math.min(s.maxMana, s.mana + Spell.COUNTERSPELL.mana);
		SpellEngine.interrupt(theirs, 24);
		// Whatever it had already put on the ground goes with it.
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, other.getBoundingBox().inflate(30), e -> e.getOwner() == other && e.tickCount < 24)) {
			magic.purge();
		}
		Mastery.earn(caster, 5);
		MagusSounds.play(level, other.position(), MagusSounds.of(s.casting, true), 1.5F, 1);
	}

	private static void pummel(CasterState s, int t) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		if (t % 3 != 0) {
			return;
		}
		boolean last = t >= Spell.THOUSAND_HANDS.active;
		Vec3 look = caster.getLookAngle();
		Vec3 eye = caster.getEyePosition();
		show(level, s.casting, caster, eye.subtract(0, 0.3, 0), last ? look.scale(2) : look);
		MagusSounds.play(level, eye, MagusSounds.of(s.casting, true), last ? 1.5F : 0.8F, last ? 0.7F : 0.95F + level.getRandom().nextFloat() * 0.3F);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(3.4), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 centre = Titan.middle(victim, caster);
			if (!SpellActions.inCone(eye, look, centre, 3.7, 0.6) || Wards.wallBetween(level, eye, centre, caster) != null) {
				continue;
			}
			if (Wards.isParrying(victim, eye)) {
				Wards.parried(victim, victim.getEyePosition());
				SpellEngine.stagger(caster, 24);
				return;
			}
			Vec3 flat = look.multiply(1, 0, 1).normalize();
			if (SpellEngine.strike(caster, victim, caster, "thousand_hands", last ? 3 : 1.1F, last ? flat.scale(1.35).add(0, 0.38, 0) : flat.scale(0.03).add(0, 0.03, 0))) {
				SpellEngine.stagger(victim, last ? 14 : 8);
			}
		}
	}

	/** The first of two doorways, if this caster has placed one and not the other. */
	static ConjuredEntity openDoor(LivingEntity caster) {
		if (!(caster.level() instanceof ServerLevel level)) {
			return null;
		}
		return near(level, caster.position(), DOOR_REACH, e -> e.spell() == Spell.DOORWAYS && e.getOwner() == caster && e.isLonely()).stream().findFirst().orElse(null);
	}

	/** One door for each cast, wherever the caster is looking. The second one is free and opens the way between them. */
	private static void doorways(CasterState s, Vec3 look) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		ConjuredEntity first = openDoor(caster);
		if (first == null) {
			near(level, caster.position(), DOOR_REACH * 2, e -> e.spell() == Spell.DOORWAYS && e.getOwner() == caster).forEach(MagicEntity::purge);
		}
		Vec3 at = SpellActions.lookPoint(caster, Spell.DOORWAYS.range).subtract(look.scale(0.9));
		ConjuredEntity door = conjure(s, null, SpellActions.ground(level, at, 4).add(0, 0.5, 0), Vec3.ZERO);
		door.setYRot(caster.getYRot() + 180); // you come out of it towards where you stood when you placed it
		if (first != null) {
			door.pair(first);
			first.pair(door);
		} else if (caster instanceof net.minecraft.server.level.ServerPlayer player) {
			player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.projectmagus.doorway"));
		}
	}

	/** Everything along the line, straight through walls and wards, along with the last few seconds of whoever it finds. */
	private static void unmake(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 from = caster.getEyePosition().subtract(0, 0.25, 0);
		Vec3 dir = s.aim;
		double range = Spell.UNMAKING.range;
		if (Clash.beam(caster, Spell.UNMAKING, from, from.add(dir.scale(range)))) {
			return;
		}
		// Ordinary blocks don't stop it, whether or not it is allowed to break them. Obsidian and the like do.
		double reach = 0.5;
		while (reach < range) {
			BlockPos pos = BlockPos.containing(from.add(dir.scale(reach)));
			float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
			if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
				if (hardness < 0 || hardness > 5) {
					break;
				}
				Rubble.smash(caster, Vec3.atCenterOf(pos), 0.95, 3.1F);
			}
			reach += 0.5;
		}
		Vec3 to = from.add(dir.scale(reach));
		show(level, s.casting, caster, from, to.subtract(from));
		MagusSounds.play(level, from, MagusSounds.of(s.casting, true), 2.4F, 1);
		AABB path = new AABB(from, to).inflate(2);
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, path, e -> e.getOwner() != caster && e.getBoundingBox().inflate(UNMAKING_WIDTH).clip(from, to).isPresent())) {
			magic.purge();
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, path, e -> SpellEngine.canHarm(caster, e) && e.getBoundingBox().inflate(UNMAKING_WIDTH - 0.3).clip(from, to).isPresent())) {
			CasterState theirs = SpellEngine.state(victim);
			// Any healing in the last three seconds never happened.
			float lowest = victim.getHealth();
			int i = 0;
			for (CasterState.Moment moment : theirs.past) {
				if (i++ > 60) {
					break;
				}
				lowest = Math.min(lowest, moment.health());
			}
			if (theirs.invulnerable <= 0 && lowest > 0) {
				victim.setHealth(Math.max(1, Math.max(lowest, victim.getHealth() - 8)));
				theirs.past.clear(); // and neither can they go back to it
			}
			if (SpellEngine.strike(caster, victim, caster, "unmaking", 9, dir.scale(0.5).add(0, 0.2, 0))) {
				SpellEngine.stagger(victim, 14);
			}
		}
		SpellEngine.impulse(caster, dir.scale(-0.45).add(0, 0.1, 0));
	}

	// ------------------------------------------------------------------ rules other code asks about

	static boolean isStatue(CasterState state) {
		return state != null && state.casting == Spell.STONE_FORM && state.castTick >= Spell.STONE_FORM.windup && !state.inRecovery();
	}

	static boolean isShadow(CasterState state) {
		return state != null && state.casting == Spell.SHADOW_SWIM && state.castTick >= Spell.SHADOW_SWIM.windup && !state.inRecovery();
	}

	/** The truce someone is standing in, if any. */
	static ConjuredEntity truce(LivingEntity entity) {
		return near((ServerLevel) entity.level(), entity.position(), ConjuredEntity.TRUCE_RADIUS + 1, e -> e.spell() == Spell.SANCTUARY && e.position().distanceTo(entity.position()) < ConjuredEntity.TRUCE_RADIUS)
				.stream().findFirst().orElse(null);
	}

	/**
	 * Whether one of these spells stops a hit.
	 *
	 * @param amount how hard it would have hit
	 * @param type the mod's damage type, or "vanilla" for anything that isn't a spell
	 */
	static boolean guards(ServerLevel level, LivingEntity attacker, LivingEntity victim, String type, float amount) {
		if (UNSTOPPABLE.contains(type)) {
			return false;
		}
		CasterState state = SpellEngine.peek(victim);
		if (isShadow(state)) {
			return !GROUND.contains(type);
		}
		if (truce(victim) != null) {
			return true;
		}
		if (Mythics.guards(attacker, victim, type, amount)) {
			return true;
		}
		if (type.equals("astral_palm")) {
			return false;
		}
		if (state != null && Forbidden.guards(state, type)) {
			return true;
		}
		if (ObjectSpells.guards(level, attacker, victim, type, amount)) {
			return true;
		}
		if (state == null) {
			return false;
		}
		if (isStatue(state)) {
			MagusSounds.play(level, victim.position(), MagusSounds.of(Spell.STONE_FORM, true), 1, 0.9F + level.getRandom().nextFloat() * 0.2F);
			show(level, Spell.STONE_FORM, victim, victim.getBoundingBox().getCenter(), new Vec3(0, 0.01, 0));
			if (attacker != null && attacker != victim && attacker.distanceTo(victim) < 3.4) {
				SpellEngine.stagger(attacker, 12); // like punching a church
			}
			return true;
		}
		for (ConjuredEntity ward : near(level, victim.position(), 3, e -> e.spell() == Spell.ORBIT_WARDS && e.getOwner() == victim)) {
			if (ward.spend()) {
				state.invulnerable = Math.max(state.invulnerable, 3);
				return true;
			}
		}
		return false;
	}

	/** Whether someone is in no position to attack, for reasons other than being hit. */
	static boolean forbidsAttack(CasterState state) {
		return state.hush > 0 || Mythics.colossus(state.caster) != null || truce(state.caster) != null;
	}

	/** Attacking under a hanging sword brings it down. */
	static void attacked(CasterState state) {
		near(level(state), state.caster.position(), 8, e -> e.spell() == Spell.DAMOCLES && e.getTarget() == state.caster).forEach(ConjuredEntity::provoke);
	}

	/** 1 normally, a half in your own Inner Sanctum. */
	static float price(LivingEntity caster) {
		return sanctum(caster, true) ? 0.5F : 1;
	}

	static boolean sanctum(LivingEntity entity, boolean own) {
		return !near((ServerLevel) entity.level(), entity.position(), ConjuredEntity.SANCTUM_RADIUS + 1, e -> e.spell() == Spell.INNER_SANCTUM && e.position().distanceTo(entity.position()) < ConjuredEntity.SANCTUM_RADIUS
				&& (own ? e.getOwner() == entity : e.getOwner() != entity && SpellEngine.canHarm(e.getOwner(), entity))).isEmpty();
	}

	static void dealt(LivingEntity caster, LivingEntity victim, String type, float damage) {
		if (!type.equals("echo_of_pain")) {
			near((ServerLevel) victim.level(), victim.position(), 4, e -> e.spell() == Spell.ECHO_OF_PAIN && e.getTarget() == victim && e.getOwner() == caster).forEach(e -> e.remember(damage));
		}
	}

	/** Sympathy: what hurts one hurts the other. */
	static void suffered(LivingEntity entity, float damage) {
		for (ConjuredEntity thread : near((ServerLevel) entity.level(), entity.position(), 24, e -> e.spell() == Spell.SYMPATHY && e.getOwner() == entity)) {
			if (thread.getTarget() != null) {
				SpellEngine.strike(entity, thread.getTarget(), thread, "sympathy", damage * 0.4F, Vec3.ZERO);
				show((ServerLevel) entity.level(), Spell.SYMPATHY, thread.getTarget(), thread.position(), entity.getBoundingBox().getCenter().subtract(thread.position()));
			}
		}
	}
}
