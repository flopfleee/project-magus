package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Clash;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Height;
import flopfleee.projectmagus.magic.Ringcraft;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Ultimates;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.magic.Strikes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays one mage: moves, attacks, reads the other's tells and answers them, and follows up its hits.
 * It casts through the same engine as players, with the same mana, cooldowns and windups.
 */
final class MageMind {
	/** Spells worth throwing from close up, and from further off. Listing one twice makes it likelier. */
	private static final List<Spell> CLOSE = List.of(Spell.EMBER_LASH, Spell.EMBER_LASH, Spell.GALE_BURST, Spell.FROST_FANGS, Spell.TITANS_RISE, Spell.TITANS_RISE,
			Spell.EMERALD_FIST, Spell.WYRMFIRE, Spell.WYRMFIRE, Spell.METEOR_DIVE, Spell.SCARLET_CHAINS,
			Spell.REAPERS_CRESCENT, Spell.ASTRAL_PALM, Spell.ASTRAL_PALM, Spell.ASTRAL_PALM,
			Spell.PHOENIX_RISE, Spell.PHOENIX_RISE, Spell.PHOENIX_RISE, Spell.THOUSAND_HANDS, Spell.THOUSAND_HANDS, Spell.THOUSAND_HANDS, Spell.HUSH, Spell.MOON_CHAKRAM, Spell.TIDEBREAKER,
			Spell.WILL_O_WISPS, Spell.THORN_CIRCLE, Spell.ECHO_OF_PAIN, Spell.UPSIDE_DOWN, Spell.COLOSSUS, Spell.STANDSTILL,
			Spell.BAD_PENNY, Spell.SPILT_INK, Spell.SPILT_INK, Spell.TRUE_NAME);
	private static final List<Spell> FAR = List.of(Spell.SOUL_SWARM, Spell.SKYBREAKER, Spell.RIFT_STRIKE, Spell.SCARLET_CHAINS, Spell.FROST_FANGS, Spell.VOID_STAR,
			Spell.SPECTRAL_BLADES, Spell.EMERALD_FIST, Spell.METEOR_DIVE, Spell.TITANS_RISE, Spell.STASIS, Spell.SUNSPEAR, Spell.REAPERS_CRESCENT, Spell.GRAVE_HANDS,
			Spell.MOON_CHAKRAM, Spell.TIDEBREAKER, Spell.WILL_O_WISPS, Spell.THORN_CIRCLE, Spell.DAMOCLES, Spell.DAMOCLES, Spell.ECHO_OF_PAIN, Spell.SYMPATHY, Spell.UPSIDE_DOWN,
			Spell.PUPPET_STRINGS, Spell.SHADOW_HOUNDS, Spell.SHADOW_HOUNDS, Spell.STARFALL, Spell.UNMAKING, Spell.INNER_SANCTUM, Spell.FIRE_EATER, Spell.FIRE_EATER, Spell.TRUE_NAME, Spell.BAD_PENNY, Spell.BAD_PENNY,
			Spell.WORLDSPLITTER, Spell.WORLDSPLITTER, Spell.WILD_HUNT, Spell.WILD_HUNT, Spell.DEATH_KNELL, Spell.DEATH_KNELL, Spell.COLOSSUS, Spell.COLOSSUS, Spell.STANDSTILL, Spell.STANDSTILL, Spell.HEAVENFALL, Spell.HEAVENFALL);
	private static final int SIDESTEP = -1;
	private static final int JUMP = -2;
	private static final int BLOCK = -3;

	final Mannequin self;
	final LivingEntity foe;
	private final Set<Spell> book;
	private final Difficulty skill;
	private final RandomSource random;
	/** Stays within this far of the centre, so a fight doesn't wander off. Null to roam. */
	private final Vec3 centre;
	private final double ring;

	private int time;
	private int nextAttack;
	private int answer;
	private int answerIn = -1;
	private int strafe = 1;
	private double keepAway = 8;
	private int chainTicks;
	private Vec3 swingTo;
	/** Which way the current string will end. */
	private boolean uppercut;
	/** How high the attack it means to block comes in. */
	private Height incoming = Height.MID;
	/** Ticks until it breaks the throw it is in, or -1 if it didn't see it coming. */
	private int slip = -1;

	MageMind(Mannequin self, LivingEntity foe, Set<Spell> book, Difficulty skill, Vec3 centre, double ring) {
		this.self = self;
		this.foe = foe;
		this.book = book;
		this.skill = skill;
		this.centre = centre;
		this.ring = ring;
		this.random = self.level().getRandom();
		this.nextAttack = 40 + random.nextInt(skill.gapSpread);
		CasterState state = SpellEngine.state(self);
		state.forcedTarget = foe;
		state.onlyHarms = foe;
		state.power = skill.power;
		state.manaRegen = skill.manaRegen;
		if (skill != Difficulty.EASY && School.of(self) == null) {
			School.set(self, School.ALL[random.nextInt(School.ALL.length)], true);
		}
	}

	/** Where it last saw them, for when it can't. */
	private Vec3 lastSeen;

	/** Somewhere it has to be, more than it has to be fighting. */
	Vec3 haven;
	/** Whether it is better not to look at them. */
	boolean averted;

	/** How far off they are, allowing for how big they are. */
	private double gap() {
		return Math.max(0.1, self.distanceTo(foe) - Math.max(0, foe.getBbWidth() / 2 - 0.4));
	}

	/** Set in 2D matches, where there is no going round anybody: only towards them and away. */
	private boolean line;

	void onALine() {
		line = true;
	}

	private boolean can(CasterState state, Spell spell) {
		return book.contains(spell) && state.cooldowns[spell.ordinal()] <= 0 && state.mana >= spell.mana;
	}

	private boolean cast(Spell spell) {
		Vec3 sideways = foe.position().subtract(self.position()).cross(new Vec3(0, 1, 0)).normalize().scale(strafe);
		return SpellEngine.tryCast(self, spell, line ? onwards(0.5F) : sideways);
	}

	/** Towards the other mage or away from them, but never away into a corner. */
	private Vec3 onwards(float forwards) {
		double way = Math.signum(foe.getX() - self.getX());
		boolean cornered = self.level().clip(new ClipContext(self.getEyePosition(), self.getEyePosition().subtract(way * 4, 0, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self)).getType() != HitResult.Type.MISS;
		return new Vec3(cornered || random.nextFloat() < forwards ? way : -way, 0, 0);
	}

	/** Whether it has made its mind up about how to get up. */
	private boolean wakePlanned;

	/** Off its feet: roll, wait, block or swing, and not always the same one. @return whether it is still down */
	private boolean floored(CasterState state) {
		if (!state.tumbling && state.fall == Ringcraft.Fall.NONE) {
			wakePlanned = false;
			return false;
		}
		answerIn = -1;
		if (state.tumbling) {
			if (!state.hardFall && state.leftGround && self.getDeltaMovement().y < -0.2 && state.sincePressed >= 100 && random.nextFloat() < 0.3F * skill.reaction) {
				Strikes.press(self, false, false, false);
			}
			return true;
		}
		if (!wakePlanned) {
			wakePlanned = true;
			state.wakeDelay = random.nextFloat() < 0.35F * skill.reaction ? 4 + random.nextInt(12) : 0;
		}
		if (state.fall == Ringcraft.Fall.RISING && state.fallTicks == 3) {
			float choice = random.nextFloat();
			if (choice < 0.3F * skill.reaction) {
				Spell way = can(state, Spell.PHOENIX_RISE) ? Spell.PHOENIX_RISE : can(state, Spell.EMBER_LASH) ? Spell.EMBER_LASH : can(state, Spell.ASTRAL_PALM) ? Spell.ASTRAL_PALM : null;
				state.enhanceNext = random.nextInt(2) == 0;
				if (way != null) {
					cast(way);
				} else {
					Strikes.press(self, press(false, true, true, false));
				}
			} else if (choice < 0.85F * skill.reaction) {
				block(random.nextInt(3) == 0 ? Height.LOW : Height.MID, 16);
			}
		}
		return true;
	}

	/** Dashing, running, hopping over the top, and throwing the furniture. @return whether it is doing one of them */
	private boolean footwork(CasterState state) {
		state.running = false;
		if (state.arcing) {
			if (state.strike == null && random.nextFloat() < 0.25F * skill.reaction && self.getDeltaMovement().y < 0.1 && gap() < 3) {
				Strikes.press(self, false, false, false);
			}
			return true;
		}
		if (state.dashTicks > 0) {
			return true;
		}
		if (!Ringcraft.free(state) || state.casting != null || state.strike != null || state.guardTicks > 0 || answerIn >= 0) {
			return false;
		}
		CasterState theirs = SpellEngine.state(foe);
		double distance = Math.abs(foe.getX() - self.getX());
		double way = Math.signum(foe.getX() - self.getX());
		float keen = 0.35F + 0.65F * skill.reaction;
		if (state.meter >= Ringcraft.METER && distance < 3.2 && skill.combos > 0 && theirs.invulnerable <= 0 && random.nextFloat() < (theirs.strike != null || theirs.inWindup() ? 0.16F : 0.02F)) {
			return Ringcraft.unleash(self);
		}
		if (distance > 3.5 && random.nextFloat() < 0.02F * keen && DuelManager.useStage(self)) {
			return true;
		}
		if (distance > 1 && distance < 3.4 && random.nextFloat() < 0.012F * keen) {
			Ringcraft.jump(self, way); // over the top
			return true;
		}
		if (distance > 3.2 && distance < 5.5 && random.nextFloat() < 0.05F * keen) {
			return Ringcraft.dash(self, true);
		}
		if (distance < 2.6 && theirs.strike != null && !theirs.strikeThrown && state.stamina >= Ringcraft.STAMINA && random.nextFloat() < 0.1F * skill.reaction) {
			return Ringcraft.dash(self, false);
		}
		if (distance > 4 && !state.winded && state.stamina > 40 && keepAway < 2) {
			state.running = true;
			self.setDeltaMovement(way * (0.27 + 0.1 * keen), self.getDeltaMovement().y, 0);
			return true;
		}
		return false;
	}

	void tick() {
		time++;
		CasterState state = SpellEngine.state(self);
		state.mash = 3.2F + 5 * skill.reaction;
		if (state.clash != null) {
			answerIn = -1;
			return; // both hands full
		}
		if (line && floored(state)) {
			return;
		}
		if (state.chain != null) {
			swing(state);
			return;
		}
		chainTicks = 0;
		if (state.casting != Spell.RIFT_STRIKE || state.inWindup()) {
			Vec3 at = Decoys.seenAs(foe).getEyePosition(); // it falls for doubles too
			if (Ultimates.hidden(foe, self) && lastSeen != null) {
				// Swinging at where they were, or a bit to one side of it.
				at = lastSeen.add(random.triangle(0, 3), 0, random.triangle(0, 3));
			} else {
				lastSeen = at;
			}
			DuelManager.face(self, averted ? self.getEyePosition().scale(2).subtract(at) : at);
		}
		if (answerIn >= 0 && answerIn-- == 0) {
			respond(state);
		}
		if (state.grabbedBy != null && slip >= 0 && slip-- == 0) {
			Strikes.press(self, false, false, false);
		}
		escape(state);
		if (fists(state) || line && footwork(state)) {
			return;
		}
		move(state);
		attack(state);
	}

	// ------------------------------------------------------------------ attacking

	/** Hand strikes: started when close, and always carried on with if the last one landed. @return whether it is busy with one */
	private boolean fists(CasterState state) {
		if (state.guardTicks > 0) {
			return true;
		}
		int step = Strikes.step(state);
		boolean near = gap() < 3.4;
		if (state.strike != null) {
			if ((state.strikeLanded || state.strikeBlocked) && step < Strikes.STRING && random.nextFloat() < 0.25F + 0.6F * skill.combos) {
				Strikes.press(self, uppercut, false, false);
			} else if (line && state.strikeLanded && state.meter >= Ringcraft.METER && theirsHurt() && random.nextFloat() < 0.4F * skill.combos) {
				Ringcraft.unleash(self);
			} else if (state.strikeLanded && step >= Strikes.STRING) {
				attack(state); // the string is over, so a spell comes next
			}
			return true;
		}
		if (answerIn >= 0 || state.stagger > 0 || !near || step >= Strikes.STRING) {
			return false;
		}
		CasterState theirs = SpellEngine.state(foe);
		if (theirs.comboSpent || theirs.invulnerable > 0 || skill.combos == 0 && theirs.stagger > 0) {
			return false;
		}
		// Straight after a spell connects, or whenever there is an opening up close.
		boolean open = theirs.comboHits > 0 && state.hitConfirm > 0;
		if (random.nextFloat() < (open ? 0.35F * skill.combos : state.casting == null ? skill.fists : 0)) {
			uppercut = random.nextInt(3) > 0;
			return Strikes.press(self, open ? new Strikes.Press(false, false, false, false, false) : opener());
		}
		return false;
	}

	private boolean theirsHurt() {
		return SpellEngine.state(foe).comboHits >= 2;
	}

	/** Something to start with. A good mage looks at how you are blocking first. */
	private Strikes.Press opener() {
		boolean blocking = Strikes.isGuarding(foe, self.getEyePosition());
		int choice = random.nextInt(100);
		if (blocking && random.nextFloat() < skill.reads) {
			return choice < 40 ? press(false, false, false, true) : Strikes.isDucking(foe) ? press(true, false, false, false) : press(choice < 75, true, false, false);
		}
		if (Strikes.isDucking(foe) && random.nextFloat() < skill.reads) {
			return choice < 60 ? press(true, false, false, false) : press(false, false, false, true);
		}
		return choice < 46 ? press(false, false, false, false) : choice < 60 ? press(false, true, false, false) : choice < 72 ? press(true, true, false, false)
				: choice < 84 ? press(true, false, false, false) : choice < 90 ? press(false, true, true, false) : press(false, false, false, true);
	}

	private static Strikes.Press press(boolean back, boolean low, boolean forward, boolean grab) {
		return new Strikes.Press(back, low, false, forward, grab);
	}

	/** Puts up a block, at the right height if it read it properly. */
	private void block(Height height, int ticks) {
		CasterState state = SpellEngine.state(self);
		boolean right = height == Height.LOW || height != Height.OVERHEAD && random.nextInt(4) == 0;
		state.guardLow = random.nextFloat() < skill.reads ? right : !right && (height == Height.LOW || height == Height.OVERHEAD || random.nextBoolean());
		state.guardTicks = ticks;
	}

	/** Blocks if it notices in time. */
	void onFoeStrike(Strikes.Kind kind) {
		CasterState state = SpellEngine.state(self);
		if (kind == Strikes.Kind.THROW) {
			slip = random.nextFloat() < skill.reaction * 0.6F ? 2 + random.nextInt(5) : -1;
			return;
		}
		if (state.casting == null && state.strike == null && state.stagger <= 0 && gap() < 5 && random.nextFloat() < skill.reaction * 0.62F) {
			block(kind.height, kind.startup + 6);
		}
	}

	private void attack(CasterState state) {
		CasterState theirs = SpellEngine.state(foe);
		boolean comboing = theirs.comboBy == self && theirs.comboTimer > 25 && state.hitConfirm > 0;
		if (comboing && answerIn < 0 && random.nextFloat() < 0.4F * skill.combos) {
			List<Spell> next = new ArrayList<>(foe.onGround()
					? List.of(Spell.ASTRAL_PALM, Spell.PHOENIX_RISE, Spell.THOUSAND_HANDS, Spell.EMBER_LASH, Spell.TITANS_RISE, Spell.EMERALD_FIST, Spell.SCARLET_CHAINS, Spell.RIFT_STRIKE, Spell.REAPERS_CRESCENT, Spell.SUNSPEAR)
					: List.of(Spell.PHOENIX_RISE, Spell.ASTRAL_PALM, Spell.METEOR_DIVE, Spell.SPECTRAL_BLADES, Spell.EMERALD_FIST, Spell.RIFT_STRIKE, Spell.SUNSPEAR));
			next.removeIf(spell -> !can(state, spell) || spell.range + 1 < gap());
			state.enhanceNext = line && state.meter >= Ringcraft.BAR && random.nextInt(4) == 0;
			if (!next.isEmpty() && cast(next.get(random.nextInt(next.size())))) {
				nextAttack = skill.gap;
				return;
			}
		}
		if (time % 10 == 0 && can(state, Spell.BORROWED_TIME) && !state.past.isEmpty()
				&& state.past.stream().limit(60).mapToDouble(CasterState.Moment::health).max().orElse(0) - self.getHealth() > 9 && random.nextFloat() < skill.reaction) {
			cast(Spell.BORROWED_TIME); // that went badly: take it back
			return;
		}
		if (haven != null || averted || --nextAttack > 0 || state.casting != null || state.stagger > 0 || answerIn >= 0) {
			return;
		}
		if (skill.combos == 0 && (theirs.stagger > 0 || theirs.comboTimer > 10)) {
			return; // easy mode lets you get up again
		}
		double distance = gap();
		if (state.fervour >= School.FULL && distance < 11 && !line && random.nextInt(3) == 0 && cast(School.of(self).ultimate)) {
			nextAttack = 26;
			return;
		}
		if (self.getHealth() < self.getMaxHealth() * 0.4F && can(state, Spell.PHANTOM_DOUBLE) && random.nextInt(3) == 0) {
			cast(Spell.PHANTOM_DOUBLE);
			nextAttack = 25;
			return;
		}
		if (state.bottled != null && cast(Spell.BOTTLED_SPELL)) {
			nextAttack = skill.gap;
			return;
		}
		for (Spell ward : List.of(Spell.SALT_CIRCLE, Spell.LAST_CANDLE)) {
			if (can(state, ward) && distance > (ward == Spell.LAST_CANDLE ? 5 : 3.5) && random.nextInt(3) == 0) {
				cast(ward);
				nextAttack = 20;
				return;
			}
		}
		if (distance > 6 && can(state, Spell.WINGS_OF_WAX) && random.nextInt(4) == 0) {
			cast(Spell.WINGS_OF_WAX);
			nextAttack = 24;
			return;
		}
		if (can(state, Spell.ORBIT_WARDS) && random.nextInt(3) == 0) {
			cast(Spell.ORBIT_WARDS);
			nextAttack = 20;
			return;
		}
		if (can(state, Spell.SANCTUARY) && self.getHealth() < self.getMaxHealth() * 0.35F) {
			cast(Spell.SANCTUARY);
			nextAttack = 90;
			return;
		}
		if (distance > 7 && random.nextInt(4) == 0 && (can(state, Spell.GOLDEN_THREAD) || can(state, Spell.TRADING_PLACES))) {
			cast(can(state, Spell.GOLDEN_THREAD) ? Spell.GOLDEN_THREAD : Spell.TRADING_PLACES);
			nextAttack = 14; // arrive swinging
			return;
		}
		if (line && distance > 4.5 && random.nextInt(5) < 2) {
			// On one line, walking in is usually worth more than another spell from the far end.
			keepAway = 1.4;
			nextAttack = 12;
			return;
		}
		List<Spell> pool = new ArrayList<>(distance < (line ? 4.2 : 6.5) ? CLOSE : FAR);
		pool.removeIf(spell -> !can(state, spell) || spell.range > 0 && spell.range + 1 < distance);
		if (pool.isEmpty()) {
			nextAttack = 8; // out of mana or out of reach: look again shortly
			keepAway = 5;
			return;
		}
		cast(pool.get(random.nextInt(pool.size())));
		nextAttack = skill.gap + random.nextInt(skill.gapSpread);
	}

	/** Has someone on the end of a chain: swing them into the nearest wall, or straight up if there isn't one. */
	private void swing(CasterState state) {
		if (chainTicks++ == 0) {
			swingTo = self.getEyePosition().add(self.getLookAngle().multiply(1, 0, 1).normalize().scale(4)).add(0, 6, 0);
			double best = 12;
			for (int i = 0; i < 12; i++) {
				Vec3 way = Vec3.directionFromRotation(-8, self.getYRot() + i * (line ? 180 : 30));
				HitResult hit = self.level().clip(new ClipContext(foe.getEyePosition(), foe.getEyePosition().add(way.scale(best)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, self));
				if (hit.getType() == HitResult.Type.BLOCK) {
					best = hit.getLocation().distanceTo(foe.getEyePosition());
					swingTo = hit.getLocation().add(0, 0.5, 0);
				}
			}
		}
		Vec3 wanted = swingTo.subtract(self.getEyePosition()).normalize();
		Vec3 now = self.getLookAngle();
		Vec3 turned = now.add(wanted.subtract(now).scale(0.16));
		DuelManager.face(self, self.getEyePosition().add(turned.lengthSqr() < 0.01 ? wanted : turned));
		if (chainTicks > 20) {
			DuelManager.face(self, swingTo);
			state.chain.hurl();
		}
	}

	// ------------------------------------------------------------------ defending

	/** The other mage started something. Work out when it lands and plan an answer, or fail to notice. */
	void onFoeCast(CasterState theirs) {
		Spell attack = theirs.casting;
		if (attack == null || attack.kind != SpellKind.ASSAULT || random.nextFloat() > skill.reaction) {
			return;
		}
		CasterState state = SpellEngine.state(self);
		int lands = lands(attack);
		if (Clash.SPELLS.contains(attack) && random.nextFloat() < 0.4F && gap() > 5) {
			// Meet it half way with something of its own.
			List<Spell> own = Clash.SPELLS.stream().filter(spell -> can(state, spell) && spell.range > gap() * 0.6).toList();
			if (!own.isEmpty()) {
				Spell with = own.get(random.nextInt(own.size()));
				plan(with.ordinal(), Math.max(1, attack.windup + (lands - attack.windup) / 2 - with.windup));
				return;
			}
		}
		List<Spell> options = new ArrayList<>(attack.counters());
		if (attack == Spell.TITANS_RISE || attack == Spell.STASIS) {
			options.remove(Spell.DAWNFLARE); // too dear for something you can step out of
		}
		// These answer nearly anything, but are saved for when there is nothing better.
		for (Spell any : List.of(Spell.STONE_FORM, Spell.COUNTERSPELL, Spell.SHADOW_SWIM)) {
			if (!options.contains(any) && attack != Spell.ASTRAL_PALM && attack != Spell.UNMAKING) {
				options.add(any);
			}
		}
		options.removeIf(spell -> !can(state, spell) || spell.kind == SpellKind.ASSAULT && spell != Spell.GALE_BURST || spell == Spell.GOLDEN_THREAD);
		if (attack.height() != null && random.nextFloat() < (options.isEmpty() ? 0.6F : 0.3F)) {
			incoming = attack.height();
			plan(BLOCK, lands - 4);
		} else if ((attack == Spell.FROST_FANGS || attack == Spell.REAPERS_CRESCENT || attack == Spell.GRAVE_HANDS || attack == Spell.TIDEBREAKER || attack == Spell.DEATH_KNELL) && random.nextBoolean()) {
			plan(JUMP, lands - 3);
		} else if (options.isEmpty()) {
			plan(attack == Spell.FROST_FANGS || attack == Spell.REAPERS_CRESCENT ? JUMP : SIDESTEP, lands - 5);
		} else {
			// Usually the best answer, now and then the second best.
			Spell counter = options.get(options.size() > 1 && random.nextInt(4) == 0 ? 1 : 0);
			plan(counter.ordinal(), switch (counter) {
				case OSSUARY_WALL -> Math.min(lands - 7, attack == Spell.SOUL_SWARM ? 26 : attack.windup - 1);
				case ZENITH_AEGIS -> lands - 7;
				case MIRROR_WARD -> lands - 4;
				case COUNTERSPELL -> Math.max(3, attack.windup - 4);
				case GALE_BURST -> attack == Spell.VOID_STAR ? attack.windup + 8 : attack == Spell.SOUL_SWARM ? lands - 7 : attack == Spell.SKYBREAKER ? 14 : lands - 8;
				default -> attack == Spell.SKYBREAKER ? 27 : lands - 3;
			});
		}
	}

	/** Roughly how many ticks after pressing the key it arrives, from this far away. */
	private int lands(Spell attack) {
		double distance = gap();
		return switch (attack) {
			case SCARLET_CHAINS, SPECTRAL_BLADES -> attack.windup + (int) (distance / 1.35);
			case FROST_FANGS -> attack.windup + (int) (distance / 1.15);
			case EMERALD_FIST -> attack.windup + (int) Math.max(1, distance - 3) + 4;
			case VOID_STAR -> attack.windup + (int) (distance / 0.27);
			case METEOR_DIVE -> 10;
			case WYRMFIRE -> attack.windup + 3;
			case REAPERS_CRESCENT -> attack.windup + (int) (distance / 1.05);
			case SUNSPEAR -> attack.windup + (int) (distance / 2.1);
			case WILD_HUNT -> attack.windup + (int) ((distance + 3.5) / flopfleee.projectmagus.entity.MythicEntity.RIDER_SPEED);
			case DEATH_KNELL -> attack.windup + 8 + (int) (distance / flopfleee.projectmagus.entity.MythicEntity.BELL_SPEED);
			case MOON_CHAKRAM -> attack.windup + (int) (distance / 1.1);
			case TIDEBREAKER -> attack.windup + (int) (Math.max(0, distance - 2.5) / 0.62);
			default -> attack.ticksToImpact();
		};
	}

	private void plan(int what, int delay) {
		answer = what;
		answerIn = Math.max(1, (line ? delay * 4 / 5 : delay) + random.nextInt(skill.sloppiness * 2 + 1) - skill.sloppiness);
	}

	private void respond(CasterState state) {
		if (answer >= 0) {
			cast(Spell.byIndex(answer));
		} else if (answer == BLOCK) {
			if (state.casting == null && state.strike == null && state.stagger <= 0) {
				block(incoming, 14);
			}
		} else if (self.onGround() && state.stagger == 0 && state.rooted == 0) {
			Vec3 side = foe.position().subtract(self.position()).multiply(1, 0, 1).normalize().cross(new Vec3(0, 1, 0)).scale(strafe * (answer == JUMP ? 0.1 : 0.6));
			// With nowhere to step aside to, hop back out of reach instead, or right over it.
			boolean over = answer == JUMP || line && random.nextBoolean();
			if (line && over) {
				Ringcraft.jump(self, gap() < 5 ? Math.signum(foe.getX() - self.getX()) : 0);
				return;
			}
			side = line ? onwards(0.25F).scale(over ? 0.25 : 0.55) : side;
			SpellEngine.impulse(self, side.add(0, over ? 0.45 : 0.22, 0));
		}
	}

	/** Slipping a chain, or breaking out of a combo that has gone on too long. */
	private void escape(CasterState state) {
		CasterState theirs = SpellEngine.state(foe);
		if (theirs.chain != null && theirs.chain.isHolding(self) && random.nextFloat() < 0.07F * skill.reaction) {
			if (can(state, Spell.BLINK)) {
				cast(Spell.BLINK);
			} else if (can(state, Spell.RAVEN_FORM)) {
				cast(Spell.RAVEN_FORM);
			} else if (can(state, Spell.DAWNFLARE)) {
				cast(Spell.DAWNFLARE);
			}
		} else if (state.comboHits >= 4 && (state.inArena ? Ringcraft.canBreak(state) : state.breaker >= SpellEngine.BREAKER_FULL) && random.nextFloat() < 0.09F * skill.reaction) {
			SpellEngine.breakOut(self);
		} else if (state.stagger > 0 && state.comboHits >= 3 && can(state, Spell.DAWNFLARE) && random.nextFloat() < 0.15F * skill.reaction) {
			cast(Spell.DAWNFLARE);
		}
	}

	// ------------------------------------------------------------------ footwork

	private void move(CasterState state) {
		if (state.casting != null && state.casting != Spell.SHADOW_SWIM || state.stagger > 0 || state.rooted > 0 || !self.onGround()) {
			return;
		}
		if (time % 40 == 0 && random.nextBoolean()) {
			strafe = -strafe;
		}
		if (time % 90 == 0) {
			keepAway = random.nextInt(3) > 0 ? 1.4 : 1.8 + random.nextFloat() * (line ? 5 : 8); // mostly in their face, sometimes hanging back
		}
		Vec3 to = foe.position().subtract(self.position()).multiply(1, 0, 1);
		if (haven != null) {
			Vec3 way = haven.subtract(self.position()).multiply(1, 0, 1);
			way = way.length() < 1.2 ? Vec3.ZERO : way.normalize().scale(0.27);
			self.setDeltaMovement(way.x, self.horizontalCollision ? 0.42 : self.getDeltaMovement().y, way.z);
			return;
		}
		double distance = to.length() - Math.max(0, foe.getBbWidth() / 2 - 0.4);
		Vec3 dir = to.normalize();
		double approach = distance > keepAway + (keepAway < 2 ? 0.7 : 2) ? line ? 0.26 : 0.15 : distance < keepAway - 2 ? -0.09 : 0;
		Vec3 step = dir.scale(approach).add(dir.cross(new Vec3(0, 1, 0)).scale(0.08 * strafe));
		if (line) {
			step = dir.scale(approach == 0 && time % 80 < 30 ? 0.06 * strafe : approach);
		}
		if (centre != null) {
			Vec3 home = centre.subtract(self.position()).multiply(1, 0, 1);
			if (home.length() > ring) {
				step = home.normalize().scale(0.14);
			}
		}
		if (cliff(step)) {
			strafe = -strafe;
			step = dir.scale(distance > 3 ? 0.08 : 0);
			if (cliff(step)) {
				step = Vec3.ZERO;
			}
		}
		self.setDeltaMovement(step.x, self.horizontalCollision && !line ? 0.42 : self.getDeltaMovement().y, step.z);
	}

	private boolean cliff(Vec3 step) {
		Vec3 ahead = self.position().add(step.scale(9)).add(0, 0.5, 0);
		return ((ServerLevel) self.level()).clip(new ClipContext(ahead, ahead.subtract(0, 4.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, self)).getType() == HitResult.Type.MISS;
	}
}
