package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.BladeEntity;
import flopfleee.projectmagus.entity.ChainEntity;
import flopfleee.projectmagus.entity.ConjuredEntity;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.TrainingDummy;
import flopfleee.projectmagus.entity.SoulEntity;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

/**
 * Runs all casting on the server. Clients only ever ask to cast; costs, timing, hits and counters are decided here,
 * so it behaves the same in singleplayer and on a server, and a modified client can't cheat past a cooldown.
 */
public final class SpellEngine {
	private static final int BUFFER_TICKS = 8;
	private static final int LAST_BREATH_TICKS = 20 * 300;
	private static final float INTERRUPT_DAMAGE = 3.0F;
	private static final Identifier CAST_SLOW = ProjectMagus.id("cast_slow");
	private static final Identifier ROOT = ProjectMagus.id("root");
	private static final Identifier BLAST_PROOF = ProjectMagus.id("blast_proof");
	private static final Identifier HOVER = ProjectMagus.id("hover");
	private static final Identifier FROZEN = ProjectMagus.id("frozen");
	private static final Identifier STASIS = ProjectMagus.id("stasis");
	private static final Identifier FALLING = ProjectMagus.id("falling");
	/** How long a combo stays open between hits. */
	private static final int COMBO_TICKS = 45;
	/** This long able to act with their feet on the ground, and it isn't a combo any more. */
	private static final int COMBO_ESCAPE = 20;
	/** Hits get weaker until a combo has taken this share of their health, and no weaker than this after that. */
	private static final float SCALING_SHARE = 0.8F;
	private static final float LEAST_SCALE = 0.2F;
	/** Fifteen seconds. Nobody can be held for longer than this, so there are no infinites. */
	private static final int COMBO_LONGEST = 300;
	/** How long nothing can touch them after being held for that long. */
	private static final int GET_UP = 20;
	public static final float BREAKER_FULL = 100;
	/** Share of their health someone has to lose to fill the breaker. */
	private static final float BREAKER_SHARE = 0.5F;
	/** True while strike() is dealing damage, so the first hit of a combo is counted too. */
	private static boolean striking;

	/** Told about every cast as it begins, so a sparring partner can react to it. */
	public static Consumer<CasterState> castListener = state -> {
	};

	private static final Map<UUID, CasterState> STATES = new HashMap<>();

	private SpellEngine() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			// Give every mage a state as soon as they join, so their mana and cooldowns show before the first cast.
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.isAlive() && Spellbook.of(player).awakened()) {
					state(player);
				}
			}
			tickAll();
			Shades.tickAll();
		});
		// Decoys are ordinary mannequins, so clear them before the world saves.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			STATES.values().forEach(Decoys::forget);
			Shades.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			STATES.clear();
			Ultimates.clear();
		});

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			CasterState state = STATES.get(entity.getUUID());
			if (Mythics.frozen(source)) {
				return false;
			}
			if (entity instanceof Mannequin decoy && Decoys.isDecoy(decoy)) {
				Decoys.burst(decoy);
				return false;
			}
			if (entity instanceof Mannequin empty && empty.entityTags().contains(flopfleee.projectmagus.entity.ArchDukeEntity.BODY)) {
				return false;
			}
			if (entity instanceof Mannequin body && !Shades.hit(body, source, amount)) {
				return false;
			}
			if (entity.level() instanceof ServerLevel level && (state == null || state.invulnerable <= 0) && VanillaDefence.stops(level, entity, source, amount)) {
				return false;
			}
			if (School.of(entity) == School.CINDER && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && source.getEntity() == null) {
				return false; // it knows its own
			}
			if (state == null || state.caster != entity) {
				return true;
			}
			if ((state.featherFall > 0 || Mastery.has(entity, MagusTree.FEATHERFALL)) && source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
				return false;
			}
			if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
				return true;
			}
			if (state.invulnerable > 0) {
				return false;
			}
			return true;
		});

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			CasterState state = STATES.get(entity.getUUID());
			if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && (Ultimates.rises(entity) || Damnation.refusesToDie(entity))) {
				return false;
			}
			if (state == null || state.lastBreath > 0 || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !Mastery.has(entity, MagusTree.LAST_BREATH)) {
				return true;
			}
			state.lastBreath = LAST_BREATH_TICKS;
			state.invulnerable = 24;
			state.stagger = 0;
			entity.setHealth(6);
			MagusSounds.play((ServerLevel) entity.level(), entity.position(), MagusSounds.DAWN_BURST, 1.2F, 1.4F);
			MagusNetworking.effect((ServerLevel) entity.level(), FxKind.AEGIS_PULSE, entity, entity.position(), Vec3.ZERO, 1);
			return false;
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			Shades.died(entity);
			if (source.getEntity() instanceof ServerPlayer killer && source.typeHolder().unwrapKey().filter(key -> key.identifier().getNamespace().equals(ProjectMagus.MOD_ID)).isPresent()) {
				Mastery.earn(killer, entity instanceof Player || entity instanceof Mannequin ? 25 : 8);
				Damnation.killed(killer, entity);
				Grace.killed(killer, entity);
				if (Mastery.has(killer, MagusTree.SOUL_HARVEST)) {
					CasterState state = state(killer);
					state.mana = Math.min(state.maxMana, state.mana + 25);
					state.dirty = true;
				}
			}
		});

		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0 && entity.level() instanceof ServerLevel && !source.typeHolder().unwrapKey().filter(key -> key.identifier().getPath().equals("sympathy")).isPresent()) {
				Arcana.suffered(entity, taken);
			}
			CasterState state = STATES.get(entity.getUUID());
			if (state != null && taken > 0) {
				if (striking || state.comboHits > 0) {
					state.comboDamage += taken;
				}
				if (source.getEntity() instanceof LivingEntity && source.getEntity() != entity) {
					state.breaker = Math.min(BREAKER_FULL, state.breaker + BREAKER_FULL * taken / (vitality(entity) * BREAKER_SHARE));
					state.dirty = true;
				}
			}
			if (state != null && taken >= INTERRUPT_DAMAGE * (Mastery.has(entity, MagusTree.STONESKIN) ? 2 : 1) && MagusConfig.get().damageInterruptsCasts
					&& !(entity instanceof Titan) && !state.shrugging && !Damnation.unbreakable(entity) && state.casting != null && state.casting.kind == SpellKind.ASSAULT
					&& (state.inWindup() || state.casting == Spell.WYRMFIRE && !state.inRecovery() || state.casting == Spell.SKYBREAKER && state.castTick < SpellActions.SKY_STRIKE_TICK)) {
				interrupt(state, 8);
			}
		});
	}

	public static CasterState state(LivingEntity entity) {
		CasterState state = STATES.get(entity.getUUID());
		if (state == null || state.caster != entity) {
			CasterState fresh = new CasterState(entity);
			if (state != null) {
				// Same player in a new body (respawn or dimension change): keep cooldowns, so dying isn't a reset button.
				System.arraycopy(state.cooldowns, 0, fresh.cooldowns, 0, fresh.cooldowns.length);
				fresh.lastBreath = state.lastBreath;
				fresh.hollow = state.hollow;
				fresh.sated = state.sated;
				fresh.fervour = Damnation.has(entity, Sin.UNBOWED) ? state.fervour : 0;
			}
			state = fresh;
			refreshMaxMana(state);
			state.mana = state.maxMana;
			STATES.put(entity.getUUID(), state);
		}
		return state;
	}

	/** Wipes the slate: no cooldowns, full mana, and nothing of what was being done to them or by them. The breaker is kept. */
	public static void renew(LivingEntity entity) {
		CasterState old = state(entity);
		Strikes.cancel(old);
		Ringcraft.endSuper(old);
		Ringcraft.stand(old);
		if (old.casting != null) {
			SpellActions.interrupted(old);
			endCast(old);
		}
		dropSouls(old);
		Decoys.forget(old);
		if (old.chain != null) {
			old.chain.purge();
		}
		setBlastProof(old, 0);
		hover(entity, false);
		setRooted(entity, 0);
		for (Identifier id : new Identifier[] {CAST_SLOW, STASIS, FROZEN}) {
			setModifier(entity, Attributes.MOVEMENT_SPEED, id, 0);
			setModifier(entity, Attributes.JUMP_STRENGTH, id, 0);
			setModifier(entity, Attributes.GRAVITY, id, 0);
		}
		if (old.guardPose > 0 && entity instanceof net.minecraft.world.entity.decoration.Mannequin mage) {
			mage.setPose(net.minecraft.world.entity.Pose.STANDING);
		}
		STATES.remove(entity.getUUID());
		CasterState fresh = state(entity);
		fresh.breaker = old.breaker;
		fresh.fervour = old.fervour;
		fresh.meter = old.meter;
		fresh.blocking = old.blocking;
		fresh.lastBreath = old.lastBreath;
		fresh.hollow = old.hollow;
		fresh.sated = old.sated;
		fresh.lastCast = old.lastCast;
		fresh.unbankedXp = old.unbankedXp;
		fresh.freeCasting = old.freeCasting;
	}

	/** An entity's state if it has one already. */
	public static CasterState peek(LivingEntity entity) {
		CasterState state = STATES.get(entity.getUUID());
		return state != null && state.caster == entity ? state : null;
	}

	private static void refreshMaxMana(CasterState state) {
		if (state.caster instanceof Player player) {
			state.maxMana = Spellbook.of(player).maxMana() + 20 * Mastery.count(player, MagusTree.RESERVOIR_1, MagusTree.RESERVOIR_2, MagusTree.RESERVOIR_3) + (Damnation.of(player).master() && !state.inArena ? 20 : 0) + Grace.mana(player) + flopfleee.projectmagus.gear.Gear.mana(player);
		}
	}

	// ------------------------------------------------------------------ casting

	public static boolean tryCast(LivingEntity caster, Spell spell, Vec3 moveInput) {
		if (!caster.isAlive() || caster.isSpectator() || !(caster.level() instanceof ServerLevel)) {
			return false;
		}
		if (Ringcraft.fromTheFloor(state(caster), spell, moveInput, null)) {
			return false;
		}
		if (spell.isUltimate()) {
			CasterState state = state(caster);
			School school = School.of(caster);
			if (!state.freeCasting && (school == null || school.ultimate != spell || state.fervour < School.FULL) || state.inArena || Ultimates.of(caster) != null) {
				fizzle(state);
				return false;
			}
		}
		if ((spell.needsRelic() || spell.isGiven()) && state(caster).inArena) {
			if (caster instanceof ServerPlayer player) {
				player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(spell.isHoly() ? "hint.projectmagus.no_light" : spell.isDark() ? "hint.projectmagus.no_dark" : "hint.projectmagus.no_mythics"));
				fizzle(state(caster));
			}
			return false;
		}
		if (spell.needsRelic()) {
			if (Mythics.relic(caster, spell).isEmpty()) {
				if (state(caster).frozen <= 0) {
					Mythics.burn(state(caster));
				}
				return false;
			}
			if (spell == Spell.HEAVENFALL && !flopfleee.projectmagus.entity.MythicEntity.hasHeavens(caster.level())) {
				if (caster instanceof ServerPlayer player) {
					player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("hint.projectmagus.no_sky"));
					fizzle(state(caster));
				}
				return false;
			}
		} else if (caster instanceof Player player && !spell.isUltimate() && !Spellbook.of(player).knows(spell) && !state(caster).freeCasting) {
			return false;
		}
		net.minecraft.network.chat.Component refused = spell.isHoly() && !state(caster).freeCasting ? Hallowed.refuses(caster, spell) : null;
		if (refused != null) {
			((ServerPlayer) caster).sendOverlayMessage(refused);
			fizzle(state(caster));
			return false;
		}
		CasterState state = state(caster);
		if (state.held || state.grabbedBy != null || state.clash != null) {
			return false;
		}
		if (spell == Spell.SCARLET_CHAINS && state.chain != null && state.stagger == 0) {
			// Already dragging someone: the same key throws them.
			state.chain.hurl();
			return true;
		}
		if (spell == Spell.BOTTLED_SPELL && ObjectSpells.uncork(state)) {
			return true;
		}
		if (spell == Spell.DEVOUR && Forbidden.regurgitate(state)) {
			return true;
		}
		if (!state.freeCasting && state.cooldowns[spell.ordinal()] > 0) {
			if (state.cooldowns[spell.ordinal()] <= BUFFER_TICKS) {
				buffer(state, spell, moveInput);
			} else {
				fizzle(state);
			}
			return false;
		}
		if (!canStart(state, spell)) {
			buffer(state, spell, moveInput);
			return false;
		}
		boolean secondDoor = spell == Spell.DOORWAYS && Arcana.openDoor(caster) != null; // paid for with the first
		if (!state.freeCasting && !secondDoor && !canPay(state, Math.round(spell.mana * Arcana.price(caster) * School.price(caster, spell) * Grace.price(caster, spell) * flopfleee.projectmagus.gear.Knacks.price(caster)))) {
			fizzle(state);
			return false;
		}
		if (!Props.ready(state, spell)) {
			Props.refuse(state, spell);
			fizzle(state);
			return false;
		}
		start(state, spell, moveInput);
		return true;
	}

	/** Blood Pact lets a mage who is short of mana pay the rest with their own health. It will never quite kill them. */
	private static boolean canPay(CasterState state, int mana) {
		return state.mana >= mana || Damnation.paysInBlood(state.caster) && state.caster.getHealth() > bloodPrice(state, mana) + 2;
	}

	private static float bloodPrice(CasterState state, int mana) {
		return Math.max(0, mana - state.mana) / 6;
	}

	private static void pay(CasterState state, int mana) {
		float blood = bloodPrice(state, mana);
		state.mana = Math.max(0, state.mana - mana);
		if (blood > 0) {
			state.caster.setHealth(Math.max(1, state.caster.getHealth() - blood));
		}
	}

	private static boolean canStart(CasterState state, Spell next) {
		if (state.frozen > 0) {
			return false;
		}
		if (next == Spell.DAWNFLARE) {
			return state.casting != Spell.DAWNFLARE; // the combo breaker works even while staggered
		}
		if (state.stagger > 0 || state.blockstun > 0 || state.superTick > 0) {
			return false;
		}
		if (next.kind == SpellKind.ASSAULT && Arcana.forbidsAttack(state)) {
			return false;
		}
		if (state.rooted > 0 && next == Spell.RIFT_STRIKE) {
			return false;
		}
		Spell current = state.casting;
		if (next.kind == SpellKind.ASSAULT && !Strikes.ready(state)) {
			return false;
		}
		if (current == null) {
			return true;
		}
		if (next.kind != SpellKind.ASSAULT) {
			// Defence and movement can always cut an action short: you should never die watching your own animation.
			// The exception is a missed parry, whose recovery is the price of guessing wrong.
			return !((current == Spell.MIRROR_WARD || current == Spell.COUNTERSPELL) && state.inRecovery() && !state.landed);
		}
		return canChain(state);
	}

	/** Whether the current cast is far enough along, or has gone well enough, to flow into another attack. */
	static boolean canChain(CasterState state) {
		Spell current = state.casting;
		if (current == null) {
			return true;
		}
		if (current == Spell.SKYBREAKER && state.castTick > SpellActions.SKY_STRIKE_TICK) {
			return true; // the bolt has landed, so chain straight out of the air
		}
		if (current == Spell.SHADOW_SWIM && !state.inWindup()) {
			return true; // surface swinging
		}
		if (state.hitConfirm > 0 && (state.inRecovery() || state.landed)) {
			return true; // a hit that connects flows straight into the next one
		}
		return state.castTick >= current.windup + current.active + state.longer + current.recovery / 2;
	}

	private static void buffer(CasterState state, Spell spell, Vec3 moveInput) {
		state.buffered = spell;
		state.bufferTicks = BUFFER_TICKS;
		state.bufferedMove = moveInput;
	}

	private static void fizzle(CasterState state) {
		if (state.caster instanceof ServerPlayer player) {
			MagusSounds.play(player.level(), player.position(), MagusSounds.FIZZLE, 0.4F, 1.0F);
		}
	}

	private static void start(CasterState state, Spell spell, Vec3 moveInput) {
		LivingEntity caster = state.caster;
		Strikes.cancel(state);
		if (state.casting != null) {
			boolean wasteful = state.inWindup();
			Spell cut = state.casting;
			endCast(state);
			if (wasteful && !state.freeCasting) {
				state.mana = Math.min(state.maxMana, state.mana + cut.mana * 0.5F);
			}
		}
		state.casting = spell;
		state.lastCast = spell;
		flopfleee.projectmagus.gear.Gear.moved(state, spell);
		flopfleee.projectmagus.kiln.Kiln.cast(caster, spell);
		flopfleee.projectmagus.gloam.Gloam.cast(caster, spell);
		state.longer = Damnation.longer(caster, spell);
		state.castLevel = spell.tier.level;
		state.castTick = 0;
		state.armour = 0;
		Ringcraft.enhance(state, spell);
		Ringcraft.retaliated(state);
		state.landed = false;
		state.buffered = null;
		state.moveInput = moveInput;
		state.aim = caster.getLookAngle();
		state.anchor = caster.position();
		state.target = spell.range <= 0 ? null : state.forcedTarget != null ? Decoys.seenAs(state.forcedTarget) : Targeting.find(caster, spell.range);
		if (!state.freeCasting) {
			float price = Arcana.price(caster);
			boolean secondDoor = spell == Spell.DOORWAYS && Arcana.openDoor(caster) != null;
			if (!secondDoor) {
				pay(state, Math.round(spell.mana * price * School.price(caster, spell) * Grace.price(caster, spell) * flopfleee.projectmagus.gear.Knacks.price(caster)));
				flopfleee.projectmagus.gear.Knacks.paid(caster);
			}
			float haste = 1 - 0.06F * Mastery.count(caster, MagusTree.QUICKENING_1, MagusTree.QUICKENING_2, MagusTree.QUICKENING_3);
			state.cooldowns[spell.ordinal()] = Math.max(1, Math.round(spell.cooldown * MagusConfig.get().cooldownMultiplier * haste * price * School.wait(caster) * Grace.wait(caster) * flopfleee.projectmagus.gear.Gear.wait(caster)));
			if (spell == Spell.DOORWAYS && !secondDoor) {
				state.cooldowns[spell.ordinal()] = Arcana.DOOR_PAUSE;
			}
			if (spell == Spell.BLINK && state.spareBlink <= 0 && Mastery.has(caster, MagusTree.DOUBLE_STEP)) {
				state.cooldowns[spell.ordinal()] = 6; // the spare one is ready almost at once
				state.spareBlink = 120;
			}
			if (spell.needsRelic() && caster instanceof Player player) {
				player.getCooldowns().addCooldown(Mythics.relic(caster, spell), state.cooldowns[spell.ordinal()]);
			}
		}
		if (Props.isObjectSpell(spell)) {
			Props.take(state, spell);
		}
		if (spell.isUltimate()) {
			state.fervour = 0;
		}
		Ultimates.cast(state);
		Damnation.cast(state);
		Grace.cast(state);
		if (spell == Spell.DAWNFLARE) {
			state.stagger = 0;
		}
		if (spell.kind == SpellKind.ASSAULT) {
			if (state.chain != null) {
				state.chain.snap(); // letting go keeps their momentum, so a flick upwards leaves them open in the air
			}
			Decoys.reveal(state);
			Arcana.attacked(state);
			state.empoweredCast = state.empowered;
			state.empowered = false;
		}
		state.dirty = true;
		MagusNetworking.broadcast(caster, new MagusNetworking.CastStarted(caster.getId(), spell.ordinal(),
				state.target == null ? -1 : state.target.getId(), spell.ticksToImpact() - (state.inArena ? spell.windup / 5 : 0)));
		castListener.accept(state);
		SpellActions.start(state);
		if (state.casting == spell && spell.windup == 0) {
			SpellActions.release(state);
		}
	}

	/** Breaks the current cast. Souls scatter, circles fade, and the caster is briefly open. */
	public static void interrupt(CasterState state, int stagger) {
		if (state.casting == null) {
			if (state.caster instanceof Titan titan) {
				titan.jolt(stagger);
				return;
			}
			state.stagger = Math.max(state.stagger, stagger);
			return;
		}
		SpellActions.interrupted(state);
		endCast(state);
		stagger(state.caster, stagger);
		MagusNetworking.effect((ServerLevel) state.caster.level(), FxKind.INTERRUPTED, state.caster, state.caster.getBoundingBox().getCenter(), Vec3.ZERO, 1);
	}

	static int scaledStun(int ticks, float comboWeight) {
		return Math.max(4, Math.round(ticks * Math.max(0.35F, 1 - 0.13F * comboWeight)));
	}

	public static void stagger(LivingEntity entity, int ticks) {
		if (entity instanceof Titan titan) {
			titan.jolt(ticks);
			return;
		}
		ticks = flopfleee.projectmagus.gear.Gear.steady(entity, Grace.steady(entity, ticks));
		if (ticks <= 0) {
			return; // they stand fast
		}
		CasterState state = state(entity);
		Strikes.cancel(state);
		if (state.casting != null) {
			SpellActions.interrupted(state);
			endCast(state);
		}
		// Long combos stun for less and less, so there is always a way out.
		ticks = scaledStun(ticks, state.comboWeight);
		state.stagger = Math.max(state.stagger, ticks);
		state.dirty = true;
		MagusNetworking.animate(entity, "stagger");
	}

	static void endCast(CasterState state) {
		SpellActions.end(state);
		if (state.superTick == 0) {
			state.armour = 0;
		}
		state.casting = null;
		state.empoweredCast = false;
		setModifier(state.caster, Attributes.MOVEMENT_SPEED, CAST_SLOW, 0);
		hover(state.caster, false);
	}

	// ------------------------------------------------------------------ ticking

	private static void tickAll() {
		for (CasterState state : new ArrayList<>(STATES.values())) {
			if (state.caster.isRemoved() && !(state.caster instanceof Player)) {
				STATES.remove(state.caster.getUUID());
				continue;
			}
			if (state.caster.isRemoved() || !state.caster.isAlive()) {
				if (state.casting != null) {
					SpellActions.interrupted(state);
					endCast(state);
				}
				continue;
			}
			tick(state);
			if (state.inArena && state.frozen <= 0 && state.caster.tickCount % Ringcraft.HURRY == 0) {
				tickCast(state);
				Strikes.act(state);
				for (int i = 0; i < state.cooldowns.length; i++) {
					state.cooldowns[i] = Math.max(0, state.cooldowns[i] - 2);
				}
			}
		}
	}

	private static void tick(CasterState state) {
		flopfleee.projectmagus.gear.Gear.tick(state);
		for (int i = 0; i < state.cooldowns.length; i++) {
			if (state.cooldowns[i] > 0) {
				state.cooldowns[i]--;
			}
		}
		if (state.frozen > 0) {
			if (--state.frozen == 0) {
				thaw(state);
			} else {
				return;
			}
		}
		if (state.stagger > 0) {
			state.stagger--;
		}
		if (state.invulnerable > 0) {
			state.invulnerable--;
		}
		if (state.featherFall > 0) {
			state.featherFall--;
			state.caster.resetFallDistance();
		}
		if (state.rooted > 0 && --state.rooted == 0) {
			setRooted(state.caster, 0);
		}
		if (state.blastProof > 0 && --state.blastProof == 0) {
			setBlastProof(state, 0);
		}
		if (state.hush > 0) {
			state.hush--;
		}
		if (state.caster.tickCount % 10 == 0) {
			state.smothered = Arcana.sanctum(state.caster, false);
		}
		if (state.spareBlink > 0) {
			state.spareBlink--;
		}
		if (state.lastBreath > 0) {
			state.lastBreath--;
		}
		state.past.addFirst(new CasterState.Moment(state.caster.position(), state.caster.getHealth()));
		while (state.past.size() > 100) {
			state.past.removeLast();
		}
		if (state.hitConfirm > 0) {
			state.hitConfirm--;
		}
		if (state.stasis > 0 && --state.stasis == 0) {
			setModifier(state.caster, Attributes.MOVEMENT_SPEED, STASIS, 0);
			setModifier(state.caster, Attributes.GRAVITY, STASIS, 0);
		}
		tickCombo(state);
		Ringcraft.tick(state);
		Strikes.tick(state);
		Damnation.tick(state);
		Grace.tick(state);
		Decoys.tick(state);
		tickHurled(state);
		if (state.caster.tickCount % 20 == 0) {
			refreshMaxMana(state);
		}
		float regen = MagusConfig.get().manaPerSecond / 20.0F * state.manaRegen * (1 + 0.2F * Mastery.count(state.caster, MagusTree.WELLSPRING_1, MagusTree.WELLSPRING_2, MagusTree.WELLSPRING_3));
		if (state.caster.getHealth() < state.caster.getMaxHealth() * 0.4F && Mastery.has(state.caster, MagusTree.SECOND_WIND)) {
			regen *= 2;
		}
		regen *= School.regen(state.caster) * Damnation.regen(state.caster) * Grace.regen(state.caster) * flopfleee.projectmagus.gear.Knacks.regen(state.caster);
		if (state.smothered) {
			regen = 0;
		}
		state.mana = Math.min(state.maxMana, state.mana + (state.casting == null ? regen : regen * 0.4F));

		if (state.casting != null && state.casting.needsRelic() && !state.inRecovery() && Mythics.relic(state.caster, state.casting).isEmpty()) {
			Mythics.burn(state); // let go of it half way
		}
		tickCast(state);
		if (state.buffered != null) {
			if (--state.bufferTicks < 0) {
				state.buffered = null;
			} else if (canStart(state, state.buffered) && (state.freeCasting || state.cooldowns[state.buffered.ordinal()] <= 0)) {
				Spell spell = state.buffered;
				state.buffered = null;
				tryCast(state.caster, spell, state.bufferedMove);
			}
		}
		if (state.caster instanceof ServerPlayer player && (state.dirty || player.tickCount % 5 == 0)) {
			if (Spellbook.of(player).awakened() || state.dirty) {
				MagusNetworking.status(player, state);
			}
			state.dirty = false;
		}
	}

	/** Moves whatever they are casting on by a tick. */
	private static void tickCast(CasterState state) {
		if (state.casting != null) {
			Spell spell = state.casting;
			state.castTick++;
			if (state.castTick <= spell.windup) {
				if (state.castTick == 1 && spell.kind == SpellKind.ASSAULT && !Mastery.has(state.caster, MagusTree.SURE_FOOTED)) {
					setModifier(state.caster, Attributes.MOVEMENT_SPEED, CAST_SLOW, -0.35);
				}
				SpellActions.windup(state);
				if (state.casting == spell && state.castTick == spell.windup) {
					SpellActions.release(state);
					if (state.casting == spell) {
						Shades.echo(state);
					}
				}
			} else if (state.castTick <= spell.windup + spell.active + state.longer) {
				SpellActions.active(state);
			}
			if (state.casting == spell && state.castTick >= spell.totalTicks() + state.longer) {
				endCast(state);
			}
		}
	}

	// ------------------------------------------------------------------ hitting things

	public static boolean canHarm(LivingEntity caster, Entity victim) {
		if (!(victim instanceof LivingEntity living) || victim == caster || !living.isAlive() || victim.isSpectator()) {
			return false;
		}
		if (caster == null) {
			return true;
		}
		if (living instanceof Mannequin && Shades.sameSide(caster, living)) {
			return false;
		}
		LivingEntity only = state(caster).onlyHarms;
		if (only != null && living != only && Shades.soulOf(living) != only && !(living instanceof Mannequin decoy && state(only).decoy == decoy)) {
			return false;
		}
		if (victim instanceof Player other && (other.isCreative() || caster instanceof Player attacker && !attacker.canHarmPlayer(other))) {
			return false;
		}
		return !caster.isAlliedTo(victim);
	}

	/**
	 * Damages a victim with one of the mod's damage types.
	 *
	 * @param direct what physically touched them (a soul, a bolt, or the caster)
	 * @return whether it connected
	 */
	public static boolean strike(LivingEntity caster, LivingEntity victim, Entity direct, String damageType, float amount, Vec3 knockback) {
		if (!canHarm(caster, victim) || !(victim.level() instanceof ServerLevel level) || state(victim).invulnerable > 0 || state(victim).comboSpent) {
			return false;
		}
		if (Arcana.guards(level, caster, victim, damageType, amount)) {
			return false;
		}
		Spell spell = Spell.byId(damageType);
		if (spell != null && caster != null && spell.height() != null) {
			if (spell.height() == Height.HIGH && Strikes.isDucking(victim)) {
				return false; // straight over their head
			}
			// Holding your arms up only helps against the smaller pieces of the sky.
			boolean immense = direct instanceof flopfleee.projectmagus.entity.MythicEntity huge && (spell != Spell.HEAVENFALL || huge.place() > flopfleee.projectmagus.entity.MythicEntity.PIECE);
			if (!immense && Strikes.blocks(victim, caster.position(), spell.height())) {
				Strikes.absorb(victim, caster, direct, damageType, amount * MagusConfig.get().damageMultiplier * state(caster).power * spell.tier.power);
				return false;
			}
		}
		float scale = MagusConfig.get().damageMultiplier;
		if (caster != null && state(caster).empoweredCast) {
			scale *= 1.35F;
		}
		if (spell != null && caster != null && state(caster).enhanced == spell) {
			scale *= 1.35F;
		}
		Holder<DamageType> type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
				.getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMagus.id(damageType)));
		CasterState theirs = state(victim);
		if (caster != null) {
			scale *= state(caster).power * (1 + 0.05F * Mastery.count(caster, MagusTree.FEROCITY_1, MagusTree.FEROCITY_2, MagusTree.FEROCITY_3));

		}
		if (spell != null) {
			scale *= spell.tier.power;
		}
		if (caster instanceof Titan titan) {
			scale *= titan.might(spell);
		}
		if (victim instanceof Titan titan) {
			scale *= titan.frailty(spell);
		}
		if (caster != null) {
			scale *= School.might(caster, victim, spell) * Damnation.might(caster, victim, spell) * Grace.might(caster, victim, spell) * flopfleee.projectmagus.gear.Gear.might(caster, victim);
		}
		if (caster != null) {
			amount = flopfleee.projectmagus.entity.Menace.blow(caster, amount, damageType);
		}
		float worth = amount * scale; // levels are earned for the hit itself, not for what was left of it
		if (spell == null || !spell.needsRelic()) { // Mythics give a second's warning each, and are no smaller for being the third thing to land
			scale *= comboScale(caster, theirs);
		}
		amount *= scale;
		if (Ringcraft.armoured(theirs)) {
			// It hurts, but it doesn't stop them.
			theirs.armour--;
			theirs.shrugging = true;
			victim.hurtServer(level, new DamageSource(type, direct == null ? caster : direct, caster), amount);
			theirs.shrugging = false;
			Vec3 centre = victim.getBoundingBox().getCenter();
			MagusNetworking.effect(level, FxKind.AEGIS_ABSORB, victim, centre, new Vec3(0, 1, 0), 1);
			MagusSounds.play(level, centre, MagusSounds.AEGIS_ABSORB, 1.2F, 0.8F);
			Ringcraft.caller.call(victim, "armour");
			return false;
		}
		if (Ringcraft.bouncing(theirs)) {
			knockback = new Vec3(knockback.x * 0.6, Math.max(knockback.y, 0.42), knockback.z);
		}
		boolean countered = theirs.inArena && theirs.comboHits == 0 && (theirs.strike != null && !theirs.strikeThrown || theirs.inWindup());
		boolean reeling = theirs.stagger > 0;
		if (knockback.y > 0.5) {
			// The same launcher only works once a combo, and each new one lifts them less.
			boolean fresh = theirs.launchers.add(damageType);
			knockback = new Vec3(knockback.x, knockback.y * (fresh ? Math.max(0.55, 1.15 - 0.15 * theirs.launchers.size()) : 0.3), knockback.z);
		}
		striking = true;
		boolean hurt = victim.hurtServer(level, new DamageSource(type, direct == null ? caster : direct, caster), amount);
		striking = false;
		if (hurt) {
			if (reeling) {
				theirs.stagger = Math.max(theirs.stagger, scaledStun(10, theirs.comboWeight)); // no hit in a combo lets them go early
			}
			if (caster != null && spell != null) {
				state(caster).strikeStep = 0; // a spell has landed, so the hands are free again
			}
			countCombo(caster, victim, amount);
			if (caster != null && theirs.inArena) {
				Ringcraft.gain(caster, amount * 3);
				Ringcraft.gain(victim, amount * 3.5F);
				if (countered) {
					theirs.stagger = Math.max(theirs.stagger, 6); // the strike or spell adds its own stun on top of this
					Ringcraft.caller.call(caster, "counter");
				}
			}
			if (caster != null) {
				Arcana.dealt(caster, victim, damageType, amount);
				School.landed(caster, victim, spell, amount);
				Damnation.landed(caster, victim);
				Grace.landed(caster, victim);
				flopfleee.projectmagus.gear.Knacks.landed(caster, victim, spell);
			}
			if (Mastery.has(caster, MagusTree.SIPHON)) {
				caster.heal(amount * 0.08F);
			}
			Mastery.earn(caster, Math.min(worth, 20) * (Decoys.isDecoy(victim) || victim instanceof TrainingDummy ? 0 : 1));
			if (knockback.lengthSqr() > 0) {
				launch(caster, victim, knockback);
			}
		}
		return hurt;
	}

	/**
	 * Every hit in a row hurts a little less, depending on how much the combo has already done. There is no limit to
	 * what it can add up to, but nobody dies to three spells either.
	 */
	private static float comboScale(LivingEntity caster, CasterState victim) {
		if (caster == null || victim.comboHits == 0 || victim.caster instanceof Titan) {
			return 1;
		}
		float left = Mth.clamp(1 - victim.comboDamage / (vitality(victim.caster) * SCALING_SHARE), 0, 1);
		return Math.max(LEAST_SCALE, Mastery.has(caster, MagusTree.RELENTLESS) ? (float) Math.pow(left, 0.7) : left);
	}

	/** Maximum health, except that a training dummy stands in for a player. */
	private static float vitality(LivingEntity entity) {
		return entity instanceof TrainingDummy ? 20 : entity.getMaxHealth();
	}

	private static void tickCombo(CasterState state) {
		if (state.comboHits == 0) {
			return;
		}
		LivingEntity victim = state.caster;
		if (victim instanceof Titan) {
			if (--state.comboTimer <= 0) {
				endCombo(state); // there is no holding it, so there is nothing to put a stop to
			}
			return;
		}
		state.comboTime++;
		if (!state.comboSpent && state.comboTime > COMBO_LONGEST) {
			state.comboSpent = true;
			state.comboTimer = 70;
			state.stagger = Math.min(state.stagger, 14);
			setRooted(victim, 0);
			MagusNetworking.effect((ServerLevel) victim.level(), FxKind.COMBO_SPENT, victim, victim.getBoundingBox().getCenter(), Vec3.ZERO, 1);
		}
		if (state.stagger > 0 || !victim.onGround()) {
			state.comboFree = 0;
		} else {
			state.comboFree++;
		}
		if (state.comboSpent && state.comboFree > 0) {
			state.invulnerable = Math.max(state.invulnerable, GET_UP);
			endCombo(state);
		} else if (state.comboFree > COMBO_ESCAPE || --state.comboTimer <= 0) {
			if (state.comboSpent) {
				state.invulnerable = Math.max(state.invulnerable, GET_UP);
			}
			endCombo(state);
		}
	}

	static void endCombo(CasterState state) {
		state.comboHits = 0;
		state.comboWeight = 0;
		state.comboDamage = 0;
		state.comboBy = null;
		state.comboTimer = 0;
		state.comboTime = 0;
		state.comboFree = 0;
		state.comboSpent = false;
		state.launchers.clear();
	}

	/** The way out of a combo that everyone has: once the breaker has filled, it throws off whoever is doing it. */
	public static boolean breakOut(LivingEntity victim) {
		CasterState state = state(victim);
		boolean caught = state.stagger > 0 || state.comboHits > 1 || state.rooted > 0 || state.blockstun > 0 || state.tumbling;
		if (state.inArena && !caught) {
			return Ringcraft.unleash(victim); // nothing to break out of, so the same button is for the other thing meter is good for
		}
		boolean paid = state.inArena ? Ringcraft.canBreak(state) && state.fall == Ringcraft.Fall.NONE : state.breaker >= BREAKER_FULL;
		if (!victim.isAlive() || state.held || !paid || state.frozen > 0 || state.comboSpent || !caught || !(victim.level() instanceof ServerLevel level)) {
			return false;
		}
		if (state.inArena) {
			state.meter -= 2 * Ringcraft.BAR;
			state.stamina = 0;
			state.staminaRest = 40;
			Ringcraft.stand(state);
			Ringcraft.caller.call(victim, "breaker");
		} else {
			state.breaker = 0;
		}
		state.stagger = 0;
		state.hurled = 0;
		setRooted(victim, 0);
		hover(victim, false);
		endCombo(state);
		state.invulnerable = Math.max(state.invulnerable, 16);
		state.featherFall = Math.max(state.featherFall, 40);
		state.dirty = true;
		Vec3 centre = victim.getBoundingBox().getCenter();
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, victim.getBoundingBox().inflate(24))) {
			if (magic instanceof ChainEntity chain && chain.isHolding(victim) || magic instanceof ConjuredEntity hold && hold.spell() == Spell.PUPPET_STRINGS && hold.getTarget() == victim) {
				magic.purge();
			}
		}
		for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(5), e -> canHarm(victim, e))) {
			if (Wards.isParrying(foe, centre)) {
				continue; // saw it coming
			}
			Vec3 away = foe.position().subtract(victim.position()).multiply(1, 0, 1);
			away = away.lengthSqr() < 0.01 ? victim.getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
			impulse(foe, away.scale(0.95).add(0, 0.36, 0));
			stagger(foe, 10);
		}
		impulse(victim, new Vec3(0, Math.max(0.1, victim.getDeltaMovement().y * 0.2), 0));
		MagusNetworking.animate(victim, "breaker");
		MagusSounds.play(level, centre, MagusSounds.BREAKER, 1.8F, 1);
		MagusNetworking.effect(level, FxKind.BREAKER, victim, centre, Vec3.ZERO, 1);
		return true;
	}

	private static void countCombo(LivingEntity caster, LivingEntity victim, float damage) {
		if (caster == null) {
			return;
		}
		// The combo belongs to whoever is on the receiving end, so two people can't take turns to get round its limits.
		CasterState state = state(victim);
		state.comboBy = caster;
		state.comboHits++;
		state.comboWeight += Mth.clamp(damage / 6, 0.25F, 1); // a soul's nibble counts for less than a dropkick
		state.comboTimer = COMBO_TICKS;
		state(caster).hitConfirm = Mastery.has(caster, MagusTree.FLOW) ? 20 : 14;
		if (caster instanceof ServerPlayer player) {
			MagusNetworking.send(player, new MagusNetworking.Combo(state.comboHits, state.comboDamage));
		}
	}

	// ------------------------------------------------------------------ throwing people about

	/** Sends someone flying. For a short while afterwards, hitting a wall, ceiling or floor at speed hurts them. */
	public static void launch(LivingEntity by, LivingEntity victim, Vec3 velocity) {
		if (victim instanceof Titan) {
			return;
		}
		CasterState falling = peek(victim);
		if (falling != null && falling.inArena && (velocity.y > 0.2 || !victim.onGround())) {
			// They come down faster than they do elsewhere, so send them up a little harder to reach the same height.
			velocity = new Vec3(velocity.x, velocity.y > 0 ? velocity.y * 1.15 : velocity.y, velocity.z);
			Ringcraft.tumble(falling, velocity.y < -0.2);
		}
		impulse(victim, velocity);
		if (velocity.length() > 0.55) {
			CasterState state = state(victim);
			state.hurled = 26;
			state.hurledBy = by;
			state.hurledLevel = by == null ? 1 : state(by).castLevel;
			state.hurlMotion = velocity;
			state.lastPos = victim.position();
		}
	}

	private static void tickHurled(CasterState state) {
		LivingEntity victim = state.caster;
		if (state.slamCooldown > 0) {
			state.slamCooldown--;
		}
		if (state.hurled <= 0) {
			return;
		}
		state.hurled--;
		Vec3 moved = state.lastPos == null ? Vec3.ZERO : victim.position().subtract(state.lastPos);
		state.lastPos = victim.position();
		// The tick they hit, they barely move, so judge the impact by how fast they were going just before.
		Vec3 motion = state.hurlMotion;
		double speed = motion.length();
		state.hurlMotion = moved.lengthSqr() > 0.02 ? moved : motion.scale(0.8);
		if (speed < 0.6 || state.slamCooldown > 0) {
			return;
		}
		Vec3 dir = motion.scale(1 / speed);
		AABB box = victim.getBoundingBox();
		Vec3 flat = new Vec3(dir.x, Math.max(0, dir.y), dir.z);
		// Lift the box off the floor, so skidding along the ground doesn't count as hitting it.
		boolean wall = flat.length() * speed > 0.6 && !victim.level().noCollision(victim, new AABB(box.minX, box.minY + 0.35, box.minZ, box.maxX, box.maxY, box.maxZ).move(flat.scale(0.4)));
		boolean floor = motion.y < -0.85 && victim.onGround();
		if (!wall && !floor) {
			return;
		}
		ServerLevel level = (ServerLevel) victim.level();
		LivingEntity by = state.hurledBy;
		state.hurled = 0;
		state.slamCooldown = 14;
		Vec3 at = victim.getBoundingBox().getCenter().add(dir.scale(0.4));
		if (strike(by, victim, by, "slam", (float) Mth.clamp(1.5 + speed * 3.6, 3, 9), Vec3.ZERO)) {
			// Bounce off a little, hanging in reach of the next hit.
			impulse(victim, floor ? new Vec3(0, 0.42, 0) : new Vec3(-dir.x * 0.28, 0.3, -dir.z * 0.28));
			if (state.inArena) {
				Ringcraft.tumble(state, false);
			}
			stagger(victim, 14);
			MagusNetworking.animate(victim, "launched");
		}
		if (state.hurledLevel >= 3) {
			Rubble.crater(by, at.add(dir.scale(0.5)), 1.7, 0);
		}
		MagusSounds.play(level, at, MagusSounds.WALL_SLAM, 1.6F, 0.95F + level.getRandom().nextFloat() * 0.1F);
		MagusNetworking.effect(level, FxKind.SLAM, victim, at, dir, (float) Math.min(1.5, speed));
	}

	/** Holds someone in slowed time for a few ticks. Keep calling it to keep them there. */
	public static void slowTime(LivingEntity victim) {
		CasterState state = state(victim);
		if (state.stasis <= 0) {
			setModifier(victim, Attributes.MOVEMENT_SPEED, STASIS, -0.62);
			setModifier(victim, Attributes.GRAVITY, STASIS, -0.7);
		}
		state.stasis = 4;
	}

	/** Holds someone perfectly still for a moment. Keep calling it to keep them there. Whatever hits them lands when it ends. */
	public static void freeze(LivingEntity victim, LivingEntity by) {
		CasterState state = state(victim);
		if (state.frozen <= 0) {
			setModifier(victim, Attributes.MOVEMENT_SPEED, FROZEN, -1);
			setModifier(victim, Attributes.JUMP_STRENGTH, FROZEN, -1);
			setModifier(victim, Attributes.GRAVITY, FROZEN, -1);
			state.banked = 0;
		}
		state.frozen = 3;
		state.frozenBy = by;
		victim.resetFallDistance();
		if (victim instanceof Player || victim.getDeltaMovement().lengthSqr() > 0) {
			impulse(victim, Vec3.ZERO);
		}
	}

	private static void thaw(CasterState state) {
		setModifier(state.caster, Attributes.MOVEMENT_SPEED, FROZEN, 0);
		setModifier(state.caster, Attributes.JUMP_STRENGTH, FROZEN, 0);
		setModifier(state.caster, Attributes.GRAVITY, FROZEN, 0);
		// The years catch up with them, and so does everything that was done to them meanwhile, half as hard again.
		if (strike(state.frozenBy, state.caster, state.frozenBy, "standstill", Math.min(60, 7 + state.banked * 1.5F / Spell.STANDSTILL.tier.power), new Vec3(0, 0.6, 0))) {
			stagger(state.caster, 20);
		}
		state.banked = 0;
		state.frozenBy = null;
	}

	/** Sets an entity's velocity and makes sure a player's own client hears about it. */
	public static void impulse(Entity entity, Vec3 velocity) {
		entity.setDeltaMovement(velocity);
		entity.needsSync = true;
		if (entity instanceof ServerPlayer player) {
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
		}
	}

	/** Anyone part-way through casting at one target switches to another. */
	static void retarget(LivingEntity from, LivingEntity to) {
		for (CasterState state : STATES.values()) {
			if (state.target == from && state.caster != from) {
				state.target = to;
			}
		}
	}

	static LivingEntity ownerOfDecoy(Mannequin decoy) {
		for (CasterState state : STATES.values()) {
			if (state.decoy == decoy) {
				return state.caster;
			}
		}
		return null;
	}

	public static void setRooted(LivingEntity entity, int ticks) {
		state(entity).rooted = ticks;
		setModifier(entity, Attributes.MOVEMENT_SPEED, ROOT, ticks > 0 ? -1 : 0);
		setModifier(entity, Attributes.JUMP_STRENGTH, ROOT, ticks > 0 ? -1 : 0);
	}

	/** Pulls someone who has been knocked into the air back down a bit quicker. */
	static void weigh(LivingEntity entity, boolean on) {
		setModifier(entity, Attributes.GRAVITY, FALLING, on ? 0.33 : 0);
	}

	public static void hover(LivingEntity entity, boolean on) {
		setModifier(entity, Attributes.GRAVITY, HOVER, on ? -1 : 0);
	}

	/** Vanilla throws people with an explosion even if it did no damage. This holds them still while a ward takes it. */
	static void setBlastProof(CasterState state, int ticks) {
		state.blastProof = ticks;
		AttributeInstance instance = state.caster.getAttribute(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE);
		if (instance != null) {
			instance.removeModifier(BLAST_PROOF);
			if (ticks > 0) {
				instance.addTransientModifier(new AttributeModifier(BLAST_PROOF, 1, AttributeModifier.Operation.ADD_VALUE));
			}
		}
	}

	private static void setModifier(LivingEntity entity, Holder<Attribute> attribute, Identifier id, double amount) {
		AttributeInstance instance = entity.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		if (amount == 0) {
			instance.removeModifier(id);
		} else {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	/** Scatters any souls this caster is still holding. */
	static void dropSouls(CasterState state) {
		for (BladeEntity blade : state.blades) {
			blade.fade();
		}
		state.blades.clear();
		for (SoulEntity soul : state.souls) {
			soul.disperse();
		}
		state.souls.clear();
	}
}
