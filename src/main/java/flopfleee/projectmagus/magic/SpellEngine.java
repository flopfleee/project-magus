package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.BladeEntity;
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
	/** How long a combo stays open between hits. */
	private static final int COMBO_TICKS = 45;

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
		});
		// Decoys are ordinary mannequins, so clear them before the world saves.
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> STATES.values().forEach(Decoys::forget));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			CasterState state = STATES.get(entity.getUUID());
			if (Mythics.frozen(source)) {
				return false;
			}
			if (entity instanceof Mannequin decoy && Decoys.isDecoy(decoy)) {
				Decoys.burst(decoy);
				return false;
			}
			if (entity.level() instanceof ServerLevel level && (state == null || state.invulnerable <= 0) && VanillaDefence.stops(level, entity, source, amount)) {
				return false;
			}
			if (state == null || state.caster != entity) {
				return true;
			}
			if ((state.featherFall > 0 || Mastery.has(entity, MagusTree.FEATHERFALL)) && source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
				return false;
			}
			return state.invulnerable <= 0 || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
		});

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			CasterState state = STATES.get(entity.getUUID());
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
			if (source.getEntity() instanceof ServerPlayer killer && source.typeHolder().unwrapKey().filter(key -> key.identifier().getNamespace().equals(ProjectMagus.MOD_ID)).isPresent()) {
				Mastery.earn(killer, entity instanceof Player || entity instanceof Mannequin ? 25 : 8);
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
			if (state != null && taken >= INTERRUPT_DAMAGE * (Mastery.has(entity, MagusTree.STONESKIN) ? 2 : 1) && MagusConfig.get().damageInterruptsCasts
					&& state.casting != null && state.casting.kind == SpellKind.ASSAULT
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
			}
			state = fresh;
			refreshMaxMana(state);
			state.mana = state.maxMana;
			STATES.put(entity.getUUID(), state);
		}
		return state;
	}

	/** An entity's state if it has one already. */
	static CasterState peek(LivingEntity entity) {
		CasterState state = STATES.get(entity.getUUID());
		return state != null && state.caster == entity ? state : null;
	}

	private static void refreshMaxMana(CasterState state) {
		if (state.caster instanceof Player player) {
			state.maxMana = Spellbook.of(player).maxMana() + 20 * Mastery.count(player, MagusTree.RESERVOIR_1, MagusTree.RESERVOIR_2, MagusTree.RESERVOIR_3);
		}
	}

	// ------------------------------------------------------------------ casting

	public static boolean tryCast(LivingEntity caster, Spell spell, Vec3 moveInput) {
		if (!caster.isAlive() || caster.isSpectator() || !(caster.level() instanceof ServerLevel)) {
			return false;
		}
		if (spell.needsRelic()) {
			if (Mythics.relic(caster, spell).isEmpty()) {
				if (state(caster).frozen <= 0) {
					Mythics.burn(state(caster));
				}
				return false;
			}
		} else if (caster instanceof Player player && !Spellbook.of(player).knows(spell) && !state(caster).freeCasting) {
			return false;
		}
		CasterState state = state(caster);
		if (spell == Spell.SCARLET_CHAINS && state.chain != null && state.stagger == 0) {
			// Already dragging someone: the same key throws them.
			state.chain.hurl();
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
		if (!state.freeCasting && !secondDoor && !canPay(state, Math.round(spell.mana * Arcana.price(caster)))) {
			fizzle(state);
			return false;
		}
		start(state, spell, moveInput);
		return true;
	}

	/** Blood Pact lets a mage who is short of mana pay the rest with their own health. It will never quite kill them. */
	private static boolean canPay(CasterState state, int mana) {
		return state.mana >= mana || Mastery.has(state.caster, MagusTree.BLOOD_PACT) && state.caster.getHealth() > bloodPrice(state, mana) + 2;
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
		if (state.stagger > 0) {
			return false;
		}
		if (next.kind == SpellKind.ASSAULT && Arcana.forbidsAttack(state)) {
			return false;
		}
		if (state.rooted > 0 && next == Spell.RIFT_STRIKE) {
			return false;
		}
		Spell current = state.casting;
		if (current == null) {
			return true;
		}
		if (next.kind != SpellKind.ASSAULT) {
			// Defence and movement can always cut an action short: you should never die watching your own animation.
			// The exception is a missed parry, whose recovery is the price of guessing wrong.
			return !((current == Spell.MIRROR_WARD || current == Spell.COUNTERSPELL) && state.inRecovery() && !state.landed);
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
		return state.castTick >= current.windup + current.active + current.recovery / 2;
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
		if (state.casting != null) {
			boolean wasteful = state.inWindup();
			Spell cut = state.casting;
			endCast(state);
			if (wasteful && !state.freeCasting) {
				state.mana = Math.min(state.maxMana, state.mana + cut.mana * 0.5F);
			}
		}
		state.casting = spell;
		state.castLevel = spell.tier.level;
		state.castTick = 0;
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
				pay(state, Math.round(spell.mana * price));
			}
			float haste = 1 - 0.06F * Mastery.count(caster, MagusTree.QUICKENING_1, MagusTree.QUICKENING_2, MagusTree.QUICKENING_3);
			state.cooldowns[spell.ordinal()] = Math.max(1, Math.round(spell.cooldown * MagusConfig.get().cooldownMultiplier * haste * price));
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
				state.target == null ? -1 : state.target.getId(), spell.ticksToImpact()));
		castListener.accept(state);
		SpellActions.start(state);
		if (state.casting == spell && spell.windup == 0) {
			SpellActions.release(state);
		}
	}

	/** Breaks the current cast. Souls scatter, circles fade, and the caster is briefly open. */
	public static void interrupt(CasterState state, int stagger) {
		if (state.casting == null) {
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
		CasterState state = state(entity);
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

	private static void endCast(CasterState state) {
		SpellActions.end(state);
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
		}
	}

	private static void tick(CasterState state) {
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
		if (state.comboTimer > 0 && --state.comboTimer == 0) {
			state.comboHits = 0;
			state.comboWeight = 0;
			state.comboDamage = 0;
			state.comboBy = null;
		}
		Decoys.tick(state);
		tickHurled(state);
		if (state.caster.tickCount % 20 == 0) {
			refreshMaxMana(state);
		}
		float regen = MagusConfig.get().manaPerSecond / 20.0F * state.manaRegen * (1 + 0.2F * Mastery.count(state.caster, MagusTree.WELLSPRING_1, MagusTree.WELLSPRING_2, MagusTree.WELLSPRING_3));
		if (state.caster.getHealth() < state.caster.getMaxHealth() * 0.4F && Mastery.has(state.caster, MagusTree.SECOND_WIND)) {
			regen *= 2;
		}
		if (state.smothered) {
			regen = 0;
		}
		state.mana = Math.min(state.maxMana, state.mana + (state.casting == null ? regen : regen * 0.4F));

		if (state.casting != null && state.casting.needsRelic() && !state.inRecovery() && Mythics.relic(state.caster, state.casting).isEmpty()) {
			Mythics.burn(state); // let go of it half way
		}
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
				}
			} else if (state.castTick <= spell.windup + spell.active) {
				SpellActions.active(state);
			}
			if (state.casting == spell && state.castTick >= spell.totalTicks()) {
				endCast(state);
			}
		}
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

	// ------------------------------------------------------------------ hitting things

	public static boolean canHarm(LivingEntity caster, Entity victim) {
		if (!(victim instanceof LivingEntity living) || victim == caster || !living.isAlive() || victim.isSpectator()) {
			return false;
		}
		if (caster == null) {
			return true;
		}
		LivingEntity only = state(caster).onlyHarms;
		if (only != null && living != only && !(living instanceof Mannequin decoy && state(only).decoy == decoy)) {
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
		if (!canHarm(caster, victim) || !(victim.level() instanceof ServerLevel level) || state(victim).invulnerable > 0) {
			return false;
		}
		if (Arcana.guards(level, caster, victim, damageType, amount)) {
			return false;
		}
		float scale = MagusConfig.get().damageMultiplier;
		if (caster != null && state(caster).empoweredCast) {
			scale *= 1.35F;
		}
		Holder<DamageType> type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
				.getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ProjectMagus.id(damageType)));
		if (caster != null) {
			scale *= state(caster).power * (1 + 0.05F * Mastery.count(caster, MagusTree.FEROCITY_1, MagusTree.FEROCITY_2, MagusTree.FEROCITY_3));

		}
		Spell spell = Spell.byId(damageType);
		if (spell != null) {
			scale *= spell.tier.power;
		}
		scale *= comboScale(caster, victim);
		boolean hurt = victim.hurtServer(level, new DamageSource(type, direct == null ? caster : direct, caster), amount * scale);
		if (hurt) {
			countCombo(caster, victim, amount * scale);
			if (caster != null) {
				Arcana.dealt(caster, victim, damageType, amount * scale);
			}
			if (Mastery.has(caster, MagusTree.SIPHON)) {
				caster.heal(amount * scale * 0.08F);
			}
			Mastery.earn(caster, Math.min(amount * scale, 20) * (Decoys.isDecoy(victim) || victim instanceof TrainingDummy ? 0 : 1));
			if (knockback.lengthSqr() > 0) {
				launch(caster, victim, knockback);
			}
		}
		return hurt;
	}

	/** Every hit in a row hurts a little less, so a long combo is stylish rather than unfair. */
	private static float comboScale(LivingEntity caster, LivingEntity victim) {
		CasterState state = state(victim);
		return caster != null && state.comboBy == caster ? Math.max(Mastery.has(caster, MagusTree.RELENTLESS) ? 0.6F : 0.45F, 1 - 0.11F * state.comboWeight) : 1;
	}

	private static void countCombo(LivingEntity caster, LivingEntity victim, float damage) {
		if (caster == null) {
			return;
		}
		CasterState state = state(victim);
		if (state.comboBy != caster) {
			state.comboBy = caster;
			state.comboHits = 0;
			state.comboWeight = 0;
			state.comboDamage = 0;
		}
		state.comboHits++;
		state.comboWeight += Mth.clamp(damage / 6, 0.25F, 1); // a soul's nibble counts for less than a dropkick
		state.comboDamage += damage;
		state.comboTimer = COMBO_TICKS;
		state(caster).hitConfirm = Mastery.has(caster, MagusTree.FLOW) ? 20 : 14;
		if (caster instanceof ServerPlayer player) {
			MagusNetworking.send(player, new MagusNetworking.Combo(state.comboHits, state.comboDamage));
		}
	}

	// ------------------------------------------------------------------ throwing people about

	/** Sends someone flying. For a short while afterwards, hitting a wall, ceiling or floor at speed hurts them. */
	public static void launch(LivingEntity by, LivingEntity victim, Vec3 velocity) {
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
		if (state.banked > 0 && strike(state.frozenBy, state.caster, state.frozenBy, "standstill", Math.min(7, state.banked * 0.6F), new Vec3(0, 0.4, 0))) {
			stagger(state.caster, 12);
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
