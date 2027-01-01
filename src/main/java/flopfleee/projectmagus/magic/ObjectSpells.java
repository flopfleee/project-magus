package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.PropEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.item.BottledSpellItem;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Street magic: spells that need something to work with. {@link Props} says what each one uses up, and {@link PropEntity}
 * is whatever it leaves in the world.
 */
public final class ObjectSpells {
	/** How long an ordinary name tag holds someone, and how long one with their real name on it does. */
	public static final int KNEEL = 26;
	public static final int KNEEL_NAMED = 44;
	private static final double INK_RANGE = 9;

	private ObjectSpells() {
	}

	private static ServerLevel level(CasterState s) {
		return (ServerLevel) s.caster.level();
	}

	private static PropEntity leave(CasterState s, LivingEntity target, Vec3 at, Vec3 dir) {
		PropEntity entity = new PropEntity(level(s), s.casting, s.caster, target, at, dir);
		level(s).addFreshEntity(entity);
		return entity;
	}

	public static List<PropEntity> near(ServerLevel level, Vec3 at, double range, Predicate<PropEntity> test) {
		return level.getEntitiesOfClass(PropEntity.class, new AABB(at, at).inflate(range), e -> e.isLive() && test.test(e));
	}

	static void start(CasterState s) {
		if (s.casting == Spell.FIRE_EATER) {
			// Where the fire came from, and which colour it is.
			Arcana.show(level(s), s.casting, s.caster, s.fireFrom, new Vec3(PropEntity.TAKEN, s.soulFire ? 1 : 0, 0));
		}
	}

	static void release(CasterState s) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 look = caster.getLookAngle();
		Vec3 feet = caster.position();
		switch (s.casting) {
			case FIRE_EATER -> {
				s.aim = look; // no help with the aim: something this strong goes where you point it
				SpellEngine.hover(caster, !caster.onGround());
				SpellEngine.setRooted(caster, Spell.FIRE_EATER.active + s.longer);
				PropEntity beam = leave(s, null, caster.getEyePosition(), s.aim);
				beam.setSoul(s.soulFire);
				MagusSounds.play(level, feet, MagusSounds.of(s.casting, true), 2.6F, s.soulFire ? 1.12F : 1);
			}
			case SALT_CIRCLE -> {
				near(level, feet, 8, e -> e.spell() == Spell.SALT_CIRCLE && e.getOwner() == caster).forEach(MagicEntity::purge);
				PropEntity circle = leave(s, null, SpellActions.ground(level, feet, 4), Vec3.ZERO);
				circle.repel();
			}
			case TRUE_NAME -> name(s);
			case LAST_CANDLE -> {
				near(level, feet, 64, e -> e.spell() == Spell.LAST_CANDLE && e.getOwner() == caster).forEach(MagicEntity::purge);
				Vec3 at = SpellActions.lookPoint(caster, 8).subtract(look.scale(0.5));
				leave(s, null, SpellActions.ground(level, at, 6), Vec3.ZERO);
			}
			case WINGS_OF_WAX -> {
				SpellActions.loosen(s);
				near(level, feet, 6, e -> e.spell() == Spell.WINGS_OF_WAX && e.getOwner() == caster).forEach(MagicEntity::discard);
				SpellEngine.impulse(caster, new Vec3(look.x * 0.4, 1.0, look.z * 0.4));
				leave(s, null, feet, Vec3.ZERO);
				MagusSounds.play(level, feet, MagusSounds.of(s.casting, true), 1.3F, 1);
			}
			case BAD_PENNY -> leave(s, null, caster.getEyePosition().add(look.scale(0.7)).subtract(0, 0.2, 0), look);
			case SPILT_INK -> ink(s, look);
			default -> {
			}
		}
	}

	/** Runs however the cast finished. */
	static void end(CasterState s) {
		if (s.casting == Spell.FIRE_EATER) {
			SpellEngine.setRooted(s.caster, 0);
		}
	}

	// ------------------------------------------------------------------ True Name

	private static void name(CasterState s) {
		LivingEntity caster = s.caster;
		LivingEntity victim = s.target;
		ServerLevel level = level(s);
		if (victim == null || !victim.isAlive() || victim.distanceTo(caster) > s.casting.range + 3 || !s.named && !caster.hasLineOfSight(victim)) {
			return;
		}
		if (Damnation.has(victim, Pact.BORROWED_NAME)) {
			s.named = true; // whatever it says on the tag, it is one of theirs
		}
		Vec3 eye = caster.getEyePosition();
		if (Wards.isParrying(victim, eye)) {
			// Read back off a mirror, it is your own name.
			Wards.parried(victim, victim.getEyePosition());
			kneel(s, victim, caster, KNEEL);
			return;
		}
		if (SpellEngine.strike(caster, victim, caster, "true_name", 3, Vec3.ZERO)) {
			kneel(s, caster, victim, s.named ? KNEEL_NAMED : KNEEL);
		}
	}

	private static void kneel(CasterState s, LivingEntity speaker, LivingEntity victim, int ticks) {
		if (victim instanceof Titan titan) {
			titan.jolt(ticks);
			return;
		}
		CasterState theirs = SpellEngine.state(victim);
		if (theirs.casting != null) {
			SpellEngine.interrupt(theirs, 4);
		}
		// They can't walk or attack, but a ward still goes up.
		SpellEngine.setRooted(victim, ticks);
		theirs.hush = Math.max(theirs.hush, ticks);
		theirs.dirty = true;
		SpellEngine.impulse(victim, new Vec3(0, -0.6, 0));
		if (victim instanceof Mob mob) {
			mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 6, false, false));
			mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 4, false, false));
		}
		MagusNetworking.animate(victim, ticks > KNEEL ? "kneel_long" : "kneel");
		PropEntity hold = new PropEntity(level(s), Spell.TRUE_NAME, speaker, victim, victim.position(), Vec3.ZERO);
		hold.last(ticks);
		level(s).addFreshEntity(hold);
		MagusSounds.play(level(s), victim.position(), MagusSounds.of(Spell.TRUE_NAME, true), 1.6F, 1);
	}

	// ------------------------------------------------------------------ Spilt Ink

	private static void ink(CasterState s, Vec3 look) {
		LivingEntity caster = s.caster;
		ServerLevel level = level(s);
		Vec3 eye = caster.getEyePosition();
		boolean glows = s.prop.is(Items.GLOW_INK_SAC);
		Arcana.show(level, s.casting, caster, eye.add(look.scale(0.6)).subtract(0, 0.3, 0), look.scale(glows ? 2 : 1));
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(INK_RANGE), e -> SpellEngine.canHarm(caster, e))) {
			Vec3 centre = Titan.middle(victim, caster);
			if (!SpellActions.inCone(eye, look, centre, INK_RANGE, 0.86) || !caster.hasLineOfSight(victim)) {
				continue;
			}
			SkullWallEntity wall = Wards.wallBetween(level, eye, centre, caster);
			if (wall != null) {
				wall.absorb(centre, 1);
				continue;
			}
			if (Wards.isParrying(victim, eye)) {
				Wards.parried(victim, victim.getEyePosition());
				blind(caster, false);
				continue;
			}
			if (SpellEngine.strike(caster, victim, caster, "spilt_ink", 3, look.multiply(1, 0, 1).normalize().scale(0.3))) {
				SpellEngine.stagger(victim, 8);
				blind(victim, glows);
			}
			MagusSounds.play(level, centre, MagusSounds.of(Spell.SPILT_INK, true), 1.2F, 1);
		}
	}

	private static void blind(LivingEntity victim, boolean glows) {
		if (victim.isInWaterOrRain()) {
			return; // it washes straight off
		}
		victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false, true));
		if (glows) {
			victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0, false, false, true));
		}
		if (victim instanceof Mob mob) {
			mob.setTarget(null);
		} else if (!(victim instanceof Player)) {
			SpellEngine.state(victim).hush = 30; // a computer mage needs to be able to see too
		}
	}

	// ------------------------------------------------------------------ Bottled Spell

	private static boolean corking(CasterState state) {
		return state.casting == Spell.BOTTLED_SPELL && state.castTick >= Spell.BOTTLED_SPELL.windup && !state.inRecovery() && !state.landed;
	}

	/** Whether one of these keeps a hit off someone. Called for every hit that a ward is allowed to stop. */
	static boolean guards(ServerLevel level, LivingEntity attacker, LivingEntity victim, String type, float amount) {
		CasterState state = SpellEngine.peek(victim);
		if (state != null && corking(state)) {
			Spell caught = Spell.byId(type);
			if (caught != null && !caught.needsRelic() && !caught.isUltimate() && !caught.isGiven()) {
				cork(state, caught);
				return true;
			}
		}
		for (PropEntity prop : near(level, victim.position(), PropEntity.CANDLE_REACH, e -> e.getOwner() == victim)) {
			if (prop.spell() == Spell.LAST_CANDLE && prop.burn(amount)) {
				return true;
			}
		}
		if (attacker != null) {
			for (PropEntity prop : near(level, victim.position(), PropEntity.SALT_RADIUS + 1, e -> e.spell() == Spell.SALT_CIRCLE && !SpellEngine.canHarm(e.getOwner(), victim))) {
				if (prop.around(victim.position()) && !prop.around(attacker.position()) && prop.hold(attacker.position(), amount)) {
					return true;
				}
			}
		}
		return false;
	}

	private static void cork(CasterState state, Spell caught) {
		LivingEntity mage = state.caster;
		state.landed = true;
		state.invulnerable = Math.max(state.invulnerable, 12); // all of it goes in, not just the first drop
		state.cooldowns[Spell.BOTTLED_SPELL.ordinal()] = Math.min(state.cooldowns[Spell.BOTTLED_SPELL.ordinal()], 20);
		state.dirty = true;
		Mastery.earn(mage, 6);
		streetwise(state);
		Arcana.show((ServerLevel) mage.level(), Spell.BOTTLED_SPELL, mage, mage.getEyePosition().add(mage.getLookAngle().scale(0.7)), new Vec3(caught.ordinal(), 1, 0));
		MagusSounds.play((ServerLevel) mage.level(), mage.position(), MagusSounds.of(Spell.BOTTLED_SPELL, true), 1.4F, 1);
		if (!(mage instanceof ServerPlayer player) || state.inArena) {
			state.bottled = caught; // no pockets
			return;
		}
		ItemStack bottle = BottledSpellItem.of(caught);
		if (!player.getInventory().add(bottle)) {
			player.spawnAtLocation(player.level(), bottle);
		}
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.bottled", caught.title().copy().withColor(caught.colour)));
	}

	/** Street mages get something back for being clever. */
	static void streetwise(CasterState state) {
		if (School.of(state.caster) == School.STREET) {
			state.mana = Math.min(state.maxMana, state.mana + 10);
			School.charge(state.caster, 10);
		}
	}

	/** Throws what was caught. @return whether there was anything to throw */
	static boolean uncork(CasterState state) {
		if (state.bottled != null) {
			if (castCaught(state.caster, state.bottled)) {
				state.bottled = null;
			}
			return true;
		}
		if (!(state.caster instanceof Player player) || !player.isShiftKeyDown()) {
			return false;
		}
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			Spell caught = BottledSpellItem.caught(stack);
			if (caught != null) {
				if (castCaught(player, caught)) {
					stack.shrink(1);
				}
				return true;
			}
		}
		return false;
	}

	/** Casts a spell that came out of a bottle, which costs nothing and doesn't have to be one you know. */
	public static boolean castCaught(LivingEntity caster, Spell spell) {
		CasterState state = SpellEngine.state(caster);
		boolean was = state.freeCasting;
		state.freeCasting = true;
		boolean cast = SpellEngine.tryCast(caster, spell, Vec3.ZERO);
		state.freeCasting = was;
		if (cast) {
			Arcana.show((ServerLevel) caster.level(), Spell.BOTTLED_SPELL, caster, caster.getEyePosition().add(caster.getLookAngle().scale(0.7)), new Vec3(spell.ordinal(), 0, 0));
		} else {
			state.buffered = null;
		}
		return cast;
	}
}
