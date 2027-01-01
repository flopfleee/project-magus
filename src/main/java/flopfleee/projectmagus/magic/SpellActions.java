package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.AegisEntity;
import flopfleee.projectmagus.entity.BladeEntity;
import flopfleee.projectmagus.entity.ChainEntity;
import flopfleee.projectmagus.entity.DragonEntity;
import flopfleee.projectmagus.entity.FistEntity;
import flopfleee.projectmagus.entity.FrostEntity;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.MirrorEntity;
import flopfleee.projectmagus.entity.PillarEntity;
import flopfleee.projectmagus.entity.RiftEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.entity.SoulEntity;
import flopfleee.projectmagus.entity.StasisEntity;
import flopfleee.projectmagus.entity.StormEntity;
import flopfleee.projectmagus.entity.VoidStarEntity;
import flopfleee.projectmagus.entity.CrescentEntity;
import flopfleee.projectmagus.entity.GraveEntity;
import flopfleee.projectmagus.entity.RavenEntity;
import flopfleee.projectmagus.entity.SpearEntity;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What each spell does at each moment of its cast. {@code state.castTick} counts up from the key press.
 * To add a spell: add a line to {@link Spell}, then a case in whichever of these methods it needs.
 */
public final class SpellActions {
	public static final int SOUL_COUNT = 10;
	public static final int BLADE_COUNT = 6;
	public static final double DAWN_RADIUS = 6.5;
	static final int SKY_HOVER_TICK = 19;
	static final int SKY_CIRCLE_TICK = 12;
	static final int SKY_LOCK_TICK = 24;
	public static final int SKY_STRIKE_TICK = 36;
	static final int KICK_TRAVEL_TICKS = 3;
	static final double BLINK_DISTANCE = 6.5;

	private SpellActions() {
	}

	/** Spreads a number of things evenly over some ticks: whether another is due by now. */
	private static boolean due(int tick, int ticks, int count, int sofar) {
		return sofar < count && sofar < (float) tick * count / ticks;
	}

	private static ServerLevel level(CasterState s) {
		return (ServerLevel) s.caster.level();
	}

	/** The key was pressed. This is the start of the tell. */
	static void start(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 pos = caster.position();
		switch (s.casting) {
			case SOUL_SWARM -> MagusSounds.play(level, pos, MagusSounds.SOUL_SUMMON, 1.4F, 1);
			case SKYBREAKER -> MagusSounds.play(level, pos, MagusSounds.STORM_CHARGE, 1.4F, 1);
			case RIFT_STRIKE -> {
				if (!caster.onGround()) {
					// Hang in the air while the rift opens, so this chains cleanly out of a Skybreaker.
					SpellEngine.hover(caster, true);
					SpellEngine.impulse(caster, new Vec3(0, -0.04, 0));
				}
				MagusSounds.play(level, pos, MagusSounds.RIFT_OPEN, 1.0F, 1);
				level.addFreshEntity(new RiftEntity(level, caster, null, pos, caster.getYRot(), Spell.RIFT_STRIKE.windup + 6));
				if (s.target != null) {
					Vec3 exit = kickExit(s.caster, s.target);
					RiftEntity rift = new RiftEntity(level, caster, s.target, exit, s.target.getYRot(), Spell.RIFT_STRIKE.windup + 8);
					level.addFreshEntity(rift);
					// The second sound comes from behind the target: that is their cue to turn round.
					MagusSounds.play(level, exit, MagusSounds.RIFT_OPEN, 1.5F, 0.8F);
				}
			}
			case MIRROR_WARD -> {
				MagusSounds.play(level, pos, MagusSounds.MIRROR_RAISE, 0.9F, 1);
				level.addFreshEntity(new MirrorEntity(level, caster));
			}
			case SCARLET_CHAINS -> MagusSounds.play(level, pos, MagusSounds.CHAIN_CAST, 1.1F, 0.8F);
			case FROST_FANGS -> MagusSounds.play(level, pos, MagusSounds.FROST_CREEP, 1.1F, 1);
			case VOID_STAR -> MagusSounds.play(level, pos, MagusSounds.VOID_HUM, 1.3F, 1);
			case GALE_BURST -> MagusSounds.play(level, pos, MagusSounds.GALE_BURST, 1.2F, 1);
			case TITANS_RISE -> {
				Vec3 at = s.target != null ? s.target.position() : lookPoint(caster, Spell.TITANS_RISE.range);
				level.addFreshEntity(new PillarEntity(level, caster, s.target, ground(level, at, 8), Spell.TITANS_RISE.windup, s.empoweredCast));
				// Two more either side, a beat later, to catch whoever steps the obvious way.
				Vec3 across = at.subtract(pos).multiply(1, 0, 1).normalize().cross(new Vec3(0, 1, 0)).scale(2.9);
				for (int side : new int[] {-1, 1}) {
					level.addFreshEntity(new PillarEntity(level, caster, null, ground(level, at.add(across.scale(side)), 8), Spell.TITANS_RISE.windup + 5, s.empoweredCast));
				}
				MagusSounds.play(level, at, MagusSounds.TITAN_RUMBLE, 1.4F, 1);
			}
			case METEOR_DIVE -> {
				MagusSounds.play(level, pos, MagusSounds.DIVE_FALL, 1.3F, 1);
				s.featherFall = 80;
				if (caster.onGround()) {
					Vec3 towards = s.target == null ? caster.getLookAngle() : s.target.position().subtract(pos);
					Vec3 hop = new Vec3(towards.x, 0, towards.z).normalize().scale(0.35);
					SpellEngine.impulse(caster, hop.add(0, 1.0, 0));
				} else {
					SpellEngine.impulse(caster, new Vec3(0, 0.35, 0));
				}
				MagusNetworking.effect(level, FxKind.DIVE_START, caster, pos, Vec3.ZERO, 1);
			}
			case SPECTRAL_BLADES -> MagusSounds.play(level, pos, MagusSounds.BLADE_SUMMON, 1.2F, 1);
			case EMERALD_FIST -> MagusSounds.play(level, pos, MagusSounds.FIST_FORM, 1.3F, 1);
			case STASIS -> MagusSounds.play(level, pos, MagusSounds.STASIS_OPEN, 1.1F, 1.25F);
			case REAPERS_CRESCENT -> MagusSounds.play(level, pos, MagusSounds.CRESCENT_SWING, 1.1F, 0.8F);
			case SUNSPEAR -> MagusSounds.play(level, pos, MagusSounds.SPEAR_FORM, 1.3F, 1);
			case ASTRAL_PALM -> MagusSounds.play(level, pos, MagusSounds.PALM_CHARGE, 1.1F, 1);
			case GRAVE_HANDS -> MagusSounds.play(level, pos, MagusSounds.GRAVE_STIR, 1.0F, 1.2F);
			case BORROWED_TIME -> MagusSounds.play(level, pos, MagusSounds.REWIND, 1.2F, 1);
			case WYRMFIRE -> {
				MagusSounds.play(level, pos, MagusSounds.WYRM_RISE, 1.5F, 1);
				level.addFreshEntity(new DragonEntity(level, caster));
			}
			default -> {
				if (s.casting.ordinal() >= Spell.PHOENIX_RISE.ordinal()) {
					Arcana.start(s);
				}
			}
		}
	}

	/** Runs every tick of the windup. */
	static void windup(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		while (s.casting == Spell.SOUL_SWARM && due(s.castTick, Spell.SOUL_SWARM.windup - 4, SOUL_COUNT, s.souls.size())) {
			SoulEntity soul = new SoulEntity(level, caster, s.target, s.souls.size());
			level.addFreshEntity(soul);
			s.souls.add(soul);
		}
		while (s.casting == Spell.SPECTRAL_BLADES && due(s.castTick, Spell.SPECTRAL_BLADES.windup, BLADE_COUNT, s.blades.size())) {
			BladeEntity blade = new BladeEntity(level, caster, s.blades.size());
			level.addFreshEntity(blade);
			s.blades.add(blade);
		}
		Arcana.windup(s);
	}

	/** The windup finished. */
	static void release(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 look = caster.getLookAngle();
		switch (s.casting) {
			case OSSUARY_WALL -> {
				Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
				Vec3 at = ground(level, caster.position().add(flat.scale(1.9)), 3);
				level.addFreshEntity(new SkullWallEntity(level, caster, at, caster.getYRot()));
				MagusSounds.play(level, at, MagusSounds.WALL_RISE, 1.6F, 1);
				MagusNetworking.effect(level, FxKind.WALL_SLAM, null, at, flat, 1);
			}
			case SKYBREAKER -> {
				s.featherFall = 140;
				SpellEngine.impulse(caster, new Vec3(0, 1.25, 0));
				MagusSounds.play(level, caster.position(), MagusSounds.STORM_LEAP, 1.3F, 1);
				MagusNetworking.effect(level, FxKind.STORM_LEAP, caster, caster.position(), Vec3.ZERO, 1);
			}
			case ZENITH_AEGIS -> {
				level.addFreshEntity(new AegisEntity(level, caster));
				MagusSounds.play(level, caster.position(), MagusSounds.AEGIS_RAISE, 1.4F, 1);
			}
			case RIFT_STRIKE -> riftStep(s);
			case SCARLET_CHAINS -> {
				Vec3 dir = aimAt(s, look);
				level.addFreshEntity(new ChainEntity(level, caster, handPosition(caster), dir));
				MagusSounds.play(level, caster.position(), MagusSounds.CHAIN_CAST, 1.3F, 1.2F);
			}
			case EMBER_LASH -> lash(s);
			case GALE_BURST -> gale(s);
			case FROST_FANGS -> {
				Vec3 dir = aimAt(s, look);
				Vec3 flat = new Vec3(dir.x, 0, dir.z).normalize();
				level.addFreshEntity(new FrostEntity(level, caster, ground(level, caster.position().add(flat.scale(1.2)), 4), flat));
			}
			case VOID_STAR -> {
				Vec3 dir = aimAt(s, look);
				level.addFreshEntity(new VoidStarEntity(level, caster, caster.getEyePosition().add(look.scale(1.2)), dir));
			}
			case BLINK -> blink(s);
			case METEOR_DIVE -> {
				Vec3 at = s.target != null && s.target.isAlive() ? s.target.getBoundingBox().getCenter() : lookPoint(caster, Spell.METEOR_DIVE.range);
				Vec3 dir = at.subtract(caster.getBoundingBox().getCenter()).normalize();
				s.aim = dir.y > -0.25 ? new Vec3(dir.x, -0.25, dir.z).normalize() : dir;
				SpellEngine.hover(caster, true);
			}
			case EMERALD_FIST -> {
				Vec3 dir = aimAt(s, look);
				level.addFreshEntity(new FistEntity(level, caster, caster.getEyePosition().add(dir.scale(1.6)).subtract(0, 0.3, 0), dir, s.empoweredCast));
				MagusSounds.play(level, caster.position(), MagusSounds.FIST_PUNCH, 1.5F, 1);
			}
			case DAWNFLARE -> dawn(s);
			case PHANTOM_DOUBLE -> Decoys.leave(s);
			case STASIS -> {
				Vec3 at = s.target != null && s.target.isAlive() ? s.target.position() : lookPoint(caster, Spell.STASIS.range);
				at = ground(level, at, 6);
				level.addFreshEntity(new StasisEntity(level, caster, at));
				MagusSounds.play(level, at, MagusSounds.STASIS_OPEN, 1.5F, 1);
				MagusNetworking.effect(level, FxKind.STASIS_OPEN, null, at, Vec3.ZERO, 1);
			}
			case WYRMFIRE -> MagusSounds.play(level, caster.position(), MagusSounds.WYRM_BREATH, 1.8F, 1);
			case REAPERS_CRESCENT -> {
				// It leaves from the hands and goes to whatever the crosshair is on, up, down or level.
				Vec3 hands = caster.position().add(0, Titan.height(caster) * 0.6, 0);
				Vec3 goal = caster.getEyePosition().add(look.scale(CrescentEntity.RANGE));
				HitResult block = level.clip(new ClipContext(caster.getEyePosition(), goal, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
				if (block.getType() != HitResult.Type.MISS) {
					goal = block.getLocation();
				}
				if (s.target != null && s.target.isAlive()) {
					Vec3 chest = s.target.getBoundingBox().getCenter();
					if (s.forcedTarget != null || chest.subtract(caster.getEyePosition()).normalize().dot(look) > 0.985) {
						goal = chest;
					}
				}
				Vec3 dir = goal.distanceTo(hands) < 1 ? look : goal.subtract(hands).normalize();
				Vec3 at = hands.add(dir.scale(0.9));
				MagusSounds.play(level, at, MagusSounds.CRESCENT_SWING, 1.5F, 1.1F);
				level.addFreshEntity(new CrescentEntity(level, caster, at, dir, s.empoweredCast));
			}
			case SUNSPEAR -> {
				Vec3 dir = aimAt(s, look);
				level.addFreshEntity(new SpearEntity(level, caster, caster.getEyePosition().add(dir.scale(1.0)), dir, s.empoweredCast));
				MagusSounds.play(level, caster.position(), MagusSounds.SPEAR_THROW, 1.6F, 1);
			}
			case ASTRAL_PALM -> palm(s);
			case GRAVE_HANDS -> {
				Vec3 at = s.target != null && s.target.isAlive() ? s.target.position() : lookPoint(caster, Spell.GRAVE_HANDS.range);
				level.addFreshEntity(new GraveEntity(level, caster, s.target, ground(level, at, 8)));
				MagusSounds.play(level, at, MagusSounds.GRAVE_STIR, 1.5F, 1);
			}
			case RAVEN_FORM -> {
				level.addFreshEntity(new RavenEntity(level, caster));
				s.landed = true;
				loosen(s);
				SpellEngine.hover(caster, true);
				MagusSounds.play(level, caster.position(), MagusSounds.RAVEN_BURST, 1.4F, 1);
				MagusNetworking.effect(level, FxKind.RAVEN_BURST, caster, caster.getBoundingBox().getCenter(), look, 1);
			}
			case BORROWED_TIME -> rewind(s);
			default -> Arcana.release(s);
		}
	}

	/** Runs every tick after the windup, until the recovery begins. */
	static void active(CasterState s) {
		Forbidden.active(s);
		if (s.casting.isHoly()) {
			Hallowed.active(s); // which may well end it
			return;
		}
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		int t = s.castTick;
		switch (s.casting) {
			case SOUL_SWARM -> {
				while (!s.souls.isEmpty() && due(t - s.casting.windup, s.casting.active, SOUL_COUNT, SOUL_COUNT - s.souls.size())) {
					SoulEntity soul = s.souls.removeFirst();
					soul.release(s.target, caster.getLookAngle(), s.empoweredCast);
					MagusSounds.play(level, soul.position(), MagusSounds.SOUL_RELEASE, 0.8F, 0.85F + s.souls.size() * 0.04F);
				}
			}
			case SKYBREAKER -> sky(s, t);
			case RIFT_STRIKE -> kick(s, t);
			case METEOR_DIVE -> dive(s, t);
			case SPECTRAL_BLADES -> {
				while (!s.blades.isEmpty() && due(t - s.casting.windup, s.casting.active, BLADE_COUNT, BLADE_COUNT - s.blades.size())) {
					BladeEntity blade = s.blades.removeFirst();
					Vec3 at = s.target != null && s.target.isAlive() ? lead(s.target, blade.position()) : caster.getEyePosition().add(caster.getLookAngle().scale(24));
					blade.fly(at.subtract(blade.position()).normalize(), s.empoweredCast);
					MagusSounds.play(level, blade.position(), MagusSounds.BLADE_THROW, 1.0F, 0.92F + s.blades.size() * 0.05F);
				}
			}
			case WYRMFIRE -> breathe(s, t);
			case RAVEN_FORM -> {
				// Untouchable, and going wherever they look.
				s.invulnerable = Math.max(s.invulnerable, 2);
				s.featherFall = Math.max(s.featherFall, 30);
				SpellEngine.impulse(caster, caster.getLookAngle().scale(0.85));
			}
			case DAWNFLARE -> snuff(level, caster); // the light hangs in the air for a moment
			default -> Arcana.active(s);
		}
	}

	static void interrupted(CasterState s) {
		SpellEngine.dropSouls(s);
		if (s.casting.isUltimate() && s.inWindup()) {
			s.fervour = Damnation.has(s.caster, Sin.UNBOWED) ? School.FULL : School.FULL / 2; // that hurt, but it isn't all lost
			s.dirty = true;
		}
		if (s.casting == Spell.SKYBREAKER && s.castTick < SKY_STRIKE_TICK && s.storm != null) {
			s.storm.fizzle();
		}
	}

	/** Always runs last, whether the cast finished, was cancelled or was interrupted. */
	static void end(CasterState s) {
		if (s.casting == Spell.METEOR_DIVE) {
			SpellEngine.hover(s.caster, false);
		}
		if (s.casting == Spell.RAVEN_FORM) {
			SpellEngine.hover(s.caster, false);
			SpellEngine.impulse(s.caster, s.caster.getDeltaMovement().scale(0.4));
			MagusSounds.play(level(s), s.caster.position(), MagusSounds.RAVEN_RETURN, 1.1F, 1);
			MagusNetworking.effect(level(s), FxKind.RAVEN_BURST, s.caster, s.caster.getBoundingBox().getCenter(), Vec3.ZERO, 0.6F);
		}
		if (s.casting == Spell.SOUL_SWARM || s.casting == Spell.SPECTRAL_BLADES) {
			// Cancelling early lets go of whatever is still circling.
			SpellEngine.dropSouls(s);
		}
		if (s.casting == Spell.SKYBREAKER && s.storm != null && s.castTick < SKY_STRIKE_TICK) {
			s.storm.fizzle();
		}
		Arcana.end(s);
		s.storm = null;
	}

	// ------------------------------------------------------------------ Skybreaker

	private static void sky(CasterState s, int t) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		if (t == SKY_CIRCLE_TICK) {
			Vec3 at = s.target != null ? s.target.position() : lookPoint(caster, Spell.SKYBREAKER.range);
			s.storm = new StormEntity(level, caster, s.target, ground(level, at, 12), SKY_LOCK_TICK - SKY_CIRCLE_TICK, SKY_STRIKE_TICK - SKY_CIRCLE_TICK, s.empoweredCast);
			level.addFreshEntity(s.storm);
		}
		if (t == SKY_HOVER_TICK) {
			SpellEngine.hover(caster, true);
			SpellEngine.impulse(caster, new Vec3(0, 0.02, 0));
		}
		if (t == SKY_STRIKE_TICK + 4) {
			SpellEngine.hover(caster, false);
		}
	}

	// ------------------------------------------------------------------ Rift Strike

	/** The point just behind someone, pulled closer if a block is in the way. */
	public static Vec3 kickExit(LivingEntity caster, LivingEntity target) {
		Vec3 back = Vec3.directionFromRotation(0, target.getYRot()).scale(-1);
		for (double distance = 3.4; distance >= 1.0; distance -= 0.6) {
			Vec3 spot = target.position().add(back.scale(distance)).add(0, 0.55, 0);
			boolean fits = caster instanceof Titan || caster.level().noCollision(caster, caster.getDimensions(caster.getPose()).makeBoundingBox(spot));
			boolean open = caster.level().clip(new ClipContext(target.getEyePosition(), spot.add(0, 1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster)).getType() == HitResult.Type.MISS;
			if (fits && open) {
				return spot;
			}
		}
		return target.position();
	}

	private static void riftStep(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		MagusNetworking.effect(level, FxKind.RIFT_FLASH, null, caster.getBoundingBox().getCenter(), caster.getLookAngle(), 0.8F);
		if (s.target != null && s.target.isAlive() && s.target.level() == level) {
			// Prefer the rift everyone has been able to see, so the tell is always honest.
			Vec3 exit = null;
			float yaw = s.target.getYRot();
			for (RiftEntity rift : level.getEntitiesOfClass(RiftEntity.class, s.target.getBoundingBox().inflate(12), r -> r.getOwner() == caster && r.isExit())) {
				exit = rift.position();
				yaw = rift.getYRot();
			}
			if (exit == null) {
				exit = kickExit(caster, s.target);
			}
			// Straight out of the rift, whatever the target has done since it locked. That is what makes it dodgeable.
			Vec3 dir = Vec3.directionFromRotation(0, yaw);
			teleport(caster, exit, yaw, 8);
			s.aim = dir;
		} else {
			Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
			s.aim = flat;
		}
		s.featherFall = 40;
		SpellEngine.hover(caster, true);
		SpellEngine.impulse(caster, s.aim.scale(0.95));
		MagusSounds.play(level, caster.position(), MagusSounds.RIFT_STEP, 1.5F, 1);
		MagusNetworking.effect(level, FxKind.RIFT_FLASH, caster, caster.getBoundingBox().getCenter(), s.aim, 1);
	}

	private static void kick(CasterState s, int t) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		if (s.landed) {
			return;
		}
		Vec3 feet = caster.position().add(0, 0.9, 0).add(s.aim.scale(0.9));
		LivingEntity hit = null;
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(1.6), e -> SpellEngine.canHarm(caster, e))) {
			if (victim.getBoundingBox().inflate(0.45).contains(feet) || victim.getBoundingBox().inflate(0.35).intersects(caster.getBoundingBox())) {
				hit = victim;
				break;
			}
		}
		if (hit != null) {
			s.landed = true;
			SpellEngine.hover(caster, false);
			if (Wards.isParrying(hit, caster.getEyePosition())) {
				Wards.parried(hit, feet);
				SpellEngine.impulse(caster, s.aim.scale(-0.7).add(0, 0.35, 0));
				SpellEngine.stagger(caster, 25);
				return;
			}
			if (SpellEngine.strike(caster, hit, caster, "rift_strike", 9, s.aim.scale(1.75).add(0, 0.5, 0))) {
				SpellEngine.stagger(hit, 16);
				MagusNetworking.animate(hit, "launched");
			}
			// Bounce off the hit into a landing.
			SpellEngine.impulse(caster, s.aim.scale(-0.18).add(0, 0.32, 0));
			MagusSounds.play(level, feet, MagusSounds.KICK_IMPACT, 1.8F, 1);
			MagusNetworking.effect(level, FxKind.KICK_IMPACT, hit, feet, s.aim, 1);
		} else if (t >= Spell.RIFT_STRIKE.windup + 6) {
			SpellEngine.hover(caster, false);
		}
	}

	public static void teleport(LivingEntity entity, Vec3 to, float yaw, float pitch) {
		if (entity instanceof ServerPlayer player) {
			player.teleportTo(player.level(), to.x, to.y, to.z, Set.of(), yaw, pitch, false);
		} else {
			entity.snapTo(to.x, to.y, to.z, yaw, pitch);
			entity.setYHeadRot(yaw);
			entity.setYBodyRot(yaw);
			entity.needsSync = true;
		}
	}

	// ------------------------------------------------------------------ Meteor Dive

	/** Where to throw a blade. On the ground it flies straight at you, so you can sidestep. In the air it leads you. */
	private static Vec3 lead(LivingEntity target, Vec3 from) {
		Vec3 at = target.getBoundingBox().getCenter();
		if (target.onGround()) {
			return at;
		}
		double ticks = Math.min(12, at.distanceTo(from) / BladeEntity.SPEED);
		Vec3 motion = target.getKnownMovement();
		Vec3 ahead = at.add(motion.scale(ticks)).subtract(0, 0.5 * target.getAttributeValue(Attributes.GRAVITY) * ticks * ticks, 0);
		return new Vec3(ahead.x, Math.max(ahead.y, ground((ServerLevel) target.level(), target.position(), 24).y + 0.6), ahead.z);
	}

	private static void dive(CasterState s, int t) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		if (s.landed) {
			return;
		}
		SpellEngine.impulse(caster, s.aim.scale(1.45));
		AegisEntity shield = level.getEntitiesOfClass(AegisEntity.class, caster.getBoundingBox().expandTowards(s.aim.scale(1.45)).inflate(1.3), a -> a.isUp() && a.getOwner() != caster).stream().findFirst().orElse(null);
		if (shield != null) {
			// Straight into a raised shield: it soaks up the lot and throws the diver off.
			s.landed = true;
			SpellEngine.hover(caster, false);
			shield.absorbBlast();
			MagusSounds.play(level, shield.position(), MagusSounds.AEGIS_ABSORB, 1.6F, 1.1F);
			MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, shield.getOwner(), shield.position(), Vec3.ZERO, 1);
			SpellEngine.impulse(caster, new Vec3(-s.aim.x * 0.6, 0.6, -s.aim.z * 0.6));
			SpellEngine.stagger(caster, 22);
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().expandTowards(s.aim.scale(1.2)).inflate(0.5), e -> SpellEngine.canHarm(caster, e))) {
			if (Wards.isParrying(victim, caster.getBoundingBox().getCenter())) {
				s.landed = true;
				SpellEngine.hover(caster, false);
				Wards.parried(victim, victim.getEyePosition().add(victim.getLookAngle().scale(0.7)));
				SpellEngine.impulse(caster, new Vec3(-s.aim.x * 0.8, 0.5, -s.aim.z * 0.8));
				SpellEngine.stagger(caster, 24);
				return;
			}
			if (!victim.onGround()) {
				// Caught in the air: ride them into the ground.
				s.landed = true;
				if (SpellEngine.strike(caster, victim, caster, "meteor_dive", 6, new Vec3(s.aim.x * 0.5, -1.7, s.aim.z * 0.5))) {
					SpellEngine.stagger(victim, 16);
				}
				SpellEngine.hover(caster, false);
				SpellEngine.impulse(caster, new Vec3(0, 0.35, 0));
				MagusSounds.play(level, caster.position(), MagusSounds.KICK_IMPACT, 1.5F, 0.85F);
				MagusNetworking.effect(level, FxKind.KICK_IMPACT, victim, victim.getBoundingBox().getCenter(), new Vec3(0, -1, 0), 1);
				return;
			}
		}
		boolean touched = caster.onGround() || !(caster instanceof Titan) && !level.noCollision(caster, caster.getBoundingBox().expandTowards(s.aim.scale(0.6)));
		if (touched || t >= Spell.METEOR_DIVE.windup + Spell.METEOR_DIVE.active) {
			s.landed = true;
			SpellEngine.hover(caster, false);
			SpellEngine.impulse(caster, new Vec3(0, 0.05, 0));
			if (!touched) {
				return; // ran out of sky without meeting anything
			}
			Vec3 at = ground(level, caster.position(), 2);
			MagusSounds.play(level, at, MagusSounds.DIVE_IMPACT, 1.9F, 1);
			MagusNetworking.effect(level, FxKind.DIVE_IMPACT, caster, at, s.aim, 1);
			Rubble.crater(caster, at, 1.9, 0.45);
			MagusNetworking.animate(caster, "dive_land");
			for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(3.2, 1.2, 3.2), e -> SpellEngine.canHarm(caster, e))) {
				Vec3 away = victim.position().subtract(at);
				double distance = away.horizontalDistance();
				if (distance > 3.3 || victim.getY() - at.y > 1.4) {
					continue;
				}
				if (Wards.wallBetween(level, at.add(0, 0.6, 0), victim.getBoundingBox().getCenter(), caster) != null) {
					continue;
				}
				Vec3 out = distance < 0.1 ? s.aim.multiply(1, 0, 1) : new Vec3(away.x, 0, away.z).normalize();
				if (SpellEngine.strike(caster, victim, caster, "meteor_dive", (float) Math.max(3, 8 - distance * 1.1), out.scale(0.45).add(0, 0.62, 0))) {
					SpellEngine.stagger(victim, 12);
				}
			}
		}
	}

	// ------------------------------------------------------------------ Dawnflare

	private static void dawn(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 centre = caster.getBoundingBox().getCenter();
		s.invulnerable = Math.max(s.invulnerable, 8);
		s.stagger = 0;
		SpellEngine.setRooted(caster, 0);
		SpellEngine.hover(caster, false);
		MagusSounds.play(level, centre, MagusSounds.DAWN_BURST, 2.0F, 1);
		MagusNetworking.effect(level, FxKind.DAWN, caster, caster.position(), Vec3.ZERO, (float) (DAWN_RADIUS / 5.5));
		snuff(level, caster);
		caster.heal(4);
		for (var effect : java.util.List.copyOf(caster.getActiveEffects())) {
			if (!effect.getEffect().value().isBeneficial()) {
				caster.removeEffect(effect.getEffect());
			}
		}
		caster.clearFire();
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(DAWN_RADIUS), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 away = Titan.middle(victim, caster).subtract(centre);
			if (away.length() < DAWN_RADIUS + 0.5) {
				Vec3 flat = new Vec3(away.x, 0, away.z);
				flat = flat.lengthSqr() < 0.01 ? caster.getLookAngle().multiply(1, 0, 1) : flat.normalize();
				if (SpellEngine.strike(caster, victim, caster, "dawnflare", 2, flat.scale(1.25).add(0, 0.45, 0))) {
					SpellEngine.stagger(victim, 12);
				}
			}
		}
	}

	/** Puts out every enemy spell and arrow in the light. */
	private static void snuff(ServerLevel level, LivingEntity caster) {
		Vec3 centre = caster.getBoundingBox().getCenter();
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, caster.getBoundingBox().inflate(DAWN_RADIUS + 1))) {
			boolean holdingMe = magic instanceof ChainEntity chain && chain.isHolding(caster);
			if (magic.getOwner() != caster && (holdingMe || magic.position().distanceTo(centre) < DAWN_RADIUS + 1)) {
				magic.purge();
			}
		}
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, caster.getBoundingBox().inflate(DAWN_RADIUS))) {
			if (projectile.getOwner() != caster) {
				projectile.discard();
			}
		}
	}

	// ------------------------------------------------------------------ Wyrmfire

	private static void breathe(CasterState s, int t) {
		if (t % 3 != 0) {
			return;
		}
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 look = caster.getLookAngle();
		Vec3 eye = caster.getEyePosition();
		// The fire takes a moment to reach full length, which is the time to get behind something.
		double range = Math.min(Spell.WYRMFIRE.range, 3 + (t - Spell.WYRMFIRE.windup) * 0.75);
		if (Clash.beam(caster, Spell.WYRMFIRE, eye, eye.add(look.scale(range)))) {
			return;
		}
		if (t % 6 == 0) {
			Rubble.scorch(caster, eye.add(look.scale(range * (0.4 + 0.5 * level.getRandom().nextFloat()))), 1.8, 2);
		}
		SkullWallEntity wall = Wards.wallBetween(level, eye, eye.add(look.scale(range)), caster);
		if (wall != null) {
			wall.absorb(wall.position().add(0, 1.4, 0).add(wall.facing().scale(0.3)), 1);
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 centre = Titan.middle(victim, caster);
			if (!inCone(eye, look, centre, range, 0.88) || !caster.hasLineOfSight(victim) || Wards.wallBetween(level, eye, centre, caster) != null) {
				continue;
			}
			if (Wards.isParrying(victim, eye)) {
				Wards.parried(victim, victim.getEyePosition().add(victim.getLookAngle().scale(0.8)));
				// Their own fire washes back over them.
				caster.igniteForSeconds(3);
				SpellEngine.strike(victim, caster, victim, "wyrmfire", 3, look.scale(-0.5).add(0, 0.2, 0));
				SpellEngine.interrupt(s, 20);
				return;
			}
			if (SpellEngine.strike(caster, victim, caster, "wyrmfire", 1.6F, Vec3.ZERO)) {
				victim.igniteForSeconds(2);
				victim.setDeltaMovement(victim.getDeltaMovement().add(look.scale(0.05)));
			}
		}
	}

	// ------------------------------------------------------------------ Ember Lash

	private static void lash(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 look = caster.getLookAngle();
		double range = Spell.EMBER_LASH.range;
		Vec3 eye = caster.getEyePosition();
		MagusSounds.play(level, eye.add(look.scale(4)), MagusSounds.LASH_CRACK, 1.4F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		MagusNetworking.effect(level, FxKind.LASH, caster, eye, look, 1);
		// The whip is the answer to a skull wall: it tears the whole thing down.
		for (SkullWallEntity wall : level.getEntitiesOfClass(SkullWallEntity.class, caster.getBoundingBox().inflate(range), w -> w.isSolid() && w.getOwner() != caster)) {
			if (wall.crosses(eye, eye.add(look.scale(range)))) {
				wall.shatter();
				return;
			}
		}
		for (VoidStarEntity star : level.getEntitiesOfClass(VoidStarEntity.class, caster.getBoundingBox().inflate(range), v -> v.getOwner() != caster)) {
			if (inCone(eye, look, star.position(), range, 0.6)) {
				star.collapse();
			}
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 centre = Titan.middle(victim, caster);
			if (!inCone(eye, look, centre, range, 0.62) || !caster.hasLineOfSight(victim)) {
				continue;
			}
			if (Wards.isParrying(victim, eye)) {
				Wards.parried(victim, victim.getEyePosition().add(victim.getLookAngle().scale(0.8)));
				SpellEngine.stagger(caster, 20);
				return;
			}
			Vec3 away = centre.subtract(eye).normalize();
			if (SpellEngine.strike(caster, victim, caster, "ember_lash", 6, away.scale(0.35).add(0, 0.18, 0))) {
				victim.igniteForSeconds(3);
			}
		}
	}

	// ------------------------------------------------------------------ Gale Burst

	private static void gale(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 look = caster.getLookAngle();
		Vec3 eye = caster.getEyePosition();
		double range = Spell.GALE_BURST.range;
		MagusNetworking.effect(level, FxKind.GALE, caster, eye, look, 1);
		for (Entity entity : level.getEntities(caster, caster.getBoundingBox().inflate(range))) {
			Vec3 centre = entity instanceof LivingEntity body ? Titan.middle(body, caster) : entity.getBoundingBox().getCenter();
			if (!inCone(eye, look, centre, range, 0.72)) {
				continue;
			}
			Vec3 away = centre.subtract(eye).normalize();
			switch (entity) {
				case SoulEntity soul when soul.getOwner() != caster -> soul.disperse();
				case BladeEntity blade when blade.getOwner() != caster -> blade.deflect(caster, look);
				case VoidStarEntity star when star.getOwner() != caster -> star.deflect(caster, look);
				case Projectile projectile when projectile.getOwner() != caster -> {
					projectile.setDeltaMovement(look.scale(Math.max(1.2, projectile.getDeltaMovement().length())));
					projectile.setOwner(caster);
					projectile.needsSync = true;
				}
				case flopfleee.projectmagus.entity.PropEntity prop when prop.getOwner() != caster -> prop.blown();
				case PrimedTnt tnt -> SpellEngine.impulse(tnt, look.scale(1.1).add(0, 0.3, 0));
				case LivingEntity victim when SpellEngine.canHarm(caster, victim) -> {
					if (Wards.wallBetween(level, eye, centre, caster) != null) {
						continue;
					}
					if (Wards.isParrying(victim, eye)) {
						Wards.parried(victim, victim.getEyePosition().add(victim.getLookAngle().scale(0.8)));
						SpellEngine.impulse(caster, look.scale(-1.2).add(0, 0.3, 0));
						return;
					}
					CasterState other = SpellEngine.state(victim);
					if (other.casting == Spell.RAVEN_FORM) {
						other.invulnerable = 0; // feathers don't do well in a gale
						SpellEngine.interrupt(other, 20);
					}
					if (other.casting == Spell.SKYBREAKER) {
						// Swat a flying caster out of the sky before the bolt lands.
						SpellEngine.interrupt(other, 20);
					}
					if (SpellEngine.strike(caster, victim, caster, "gale_burst", 2, Vec3.ZERO)) {
						SpellEngine.launch(caster, victim, new Vec3(away.x, 0, away.z).normalize().scale(1.35).add(0, 0.42, 0));
					}
				}
				default -> {
				}
			}
		}
	}

	// ------------------------------------------------------------------ Blink

	private static void blink(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 dir = s.moveInput.lengthSqr() > 0.01 ? s.moveInput : Vec3.directionFromRotation(0, caster.getYRot());
		Vec3 from = caster.position();
		Vec3 best = from;
		for (double d = 0.5; d <= BLINK_DISTANCE; d += 0.5) {
			Vec3 step = from.add(dir.scale(d));
			Vec3 spot = null;
			for (double up : new double[] {0, 0.5, 1.0}) {
				if (caster instanceof Titan || level.noCollision(caster, caster.getDimensions(caster.getPose()).makeBoundingBox(step.add(0, up, 0)))) {
					spot = step.add(0, up, 0);
					break;
				}
			}
			if (spot == null) {
				break; // never through walls
			}
			best = spot;
		}
		s.invulnerable = 7;
		s.landed = true;
		loosen(s);
		MagusSounds.play(level, from, MagusSounds.BLINK, 1.0F, 1);
		MagusNetworking.effect(level, FxKind.BLINK, caster, from, best.subtract(from), 1);
		teleport(caster, best, caster.getYRot(), caster.getXRot());
		SpellEngine.impulse(caster, dir.scale(0.25));
	}

	/** Slips out of chains and dead hands. */
	static void loosen(CasterState s) {
		if (s.rooted > 0) {
			SpellEngine.setRooted(s.caster, 0);
			SpellEngine.hover(s.caster, false);
			for (ChainEntity chain : level(s).getEntitiesOfClass(ChainEntity.class, s.caster.getBoundingBox().inflate(2), c -> c.isHolding(s.caster))) {
				chain.snap();
			}
		}
	}

	// ------------------------------------------------------------------ Astral Palm

	/** A grab, not a strike: a raised Mirror Ward does nothing to stop it. Being somewhere else does. */
	private static void palm(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 look = caster.getLookAngle();
		Vec3 eye = caster.getEyePosition();
		double range = Spell.ASTRAL_PALM.range;
		LivingEntity hit = null;
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(range), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 centre = Titan.middle(victim, caster);
			if (inCone(eye, look, centre, range, 0.72) && caster.hasLineOfSight(victim) && Wards.wallBetween(level, eye, centre, caster) == null
					&& (hit == null || victim.distanceToSqr(caster) < hit.distanceToSqr(caster))) {
				hit = victim;
			}
		}
		SpellEngine.impulse(caster, new Vec3(look.x, 0, look.z).normalize().scale(0.3).add(0, caster.getDeltaMovement().y, 0));
		MagusSounds.play(level, caster.position(), MagusSounds.PALM_STRIKE, hit == null ? 0.7F : 1.5F, hit == null ? 1.4F : 1);
		if (hit == null || !SpellEngine.strike(caster, hit, caster, "astral_palm", 4, Vec3.ZERO)) {
			return;
		}
		SpellEngine.impulse(hit, new Vec3(0, 0.08, 0));
		SpellEngine.stagger(hit, 28);
		MagusNetworking.animate(hit, "astral");
		CasterState theirs = SpellEngine.state(hit);
		// With the soul knocked loose, magic comes back slower, and some of it changes hands.
		for (int i = 0; i < theirs.cooldowns.length; i++) {
			theirs.cooldowns[i] = Math.max(theirs.cooldowns[i], Math.min(theirs.cooldowns[i] + 30, 400));
		}
		float taken = Math.min(20, theirs.mana);
		theirs.mana -= taken;
		s.mana = Math.min(s.maxMana, s.mana + taken);
		theirs.dirty = true;
		MagusNetworking.effect(level, FxKind.ASTRAL_OUT, hit, hit.position(), new Vec3(look.x, 0, look.z).normalize(), 1);
	}

	// ------------------------------------------------------------------ Borrowed Time

	private static void rewind(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		int back = 80;
		CasterState.Moment then = null;
		int i = 0;
		for (CasterState.Moment moment : s.past) {
			if (i++ > back || moment.position().distanceTo(caster.position()) > 48) {
				break; // a portal or a teleport is as far back as it goes
			}
			then = moment;
		}
		if (then == null) {
			return;
		}
		Vec3 from = caster.position();
		loosen(s);
		s.invulnerable = 6;
		MagusSounds.play(level, from, MagusSounds.REWIND, 1.4F, 1.2F);
		MagusNetworking.effect(level, FxKind.REWIND, caster, from, then.position().subtract(from), 1);
		teleport(caster, then.position(), caster.getYRot(), caster.getXRot());
		SpellEngine.impulse(caster, Vec3.ZERO);
		caster.resetFallDistance();
		float lost = then.health() - caster.getHealth();
		if (lost > 0) {
			caster.heal(lost);
		}
		s.past.clear();
	}

	// ------------------------------------------------------------------ helpers

	static boolean inCone(Vec3 eye, Vec3 look, Vec3 point, double range, double cosine) {
		Vec3 to = point.subtract(eye);
		double distance = to.length();
		return distance <= range && (distance < 1.5 || to.scale(1 / distance).dot(look) >= cosine);
	}

	/** Towards the locked target's chest if there is one, otherwise straight along the crosshair. */
	static Vec3 aimAt(CasterState s, Vec3 look) {
		if (s.target != null && s.target.isAlive()) {
			Vec3 to = s.target.getBoundingBox().getCenter().subtract(s.caster.getEyePosition()).normalize();
			// Only a gentle assist: if the caster has turned away since locking on, trust the crosshair.
			if (to.dot(look) > 0.85) {
				return to;
			}
		}
		return look;
	}

	public static Vec3 handPosition(LivingEntity caster) {
		Vec3 flat = Vec3.directionFromRotation(0, caster.getYRot());
		return caster.position().add(0, Titan.height(caster) * 0.72, 0).add(flat.scale(0.6));
	}

	public static Vec3 lookPoint(LivingEntity caster, double range) {
		Vec3 eye = caster.getEyePosition();
		return caster.level().clip(new ClipContext(eye, eye.add(caster.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, caster.isUnderWater() ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY, caster)).getLocation();
	}

	/** Drops a point onto the floor below it, searching a little above first so slopes work. */
	public static Vec3 ground(ServerLevel level, Vec3 at, double depth) {
		Vec3 from = at.add(0, 1.2, 0);
		// Spells cast over water sit on its surface instead of sinking to the bottom.
		boolean dry = level.getFluidState(BlockPos.containing(at.add(0, 1.1, 0))).isEmpty();
		HitResult hit = level.clip(new ClipContext(from, at.add(0, -depth, 0), ClipContext.Block.COLLIDER, dry ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
	}
}
