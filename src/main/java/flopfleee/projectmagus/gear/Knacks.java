package flopfleee.projectmagus.gear;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.FirstTryEntity;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.item.Meal;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What each thing in {@link Wear} does. Whatever hurts or protects goes through the same sums as everything else that somebody
 * is wearing, so against people there is a quarter of it, and it is never worth more than {@link Gear#MOST_OVER_PEOPLE} altogether.
 */
public final class Knacks {
	/** How long it is since the last blow, either way, before it stops being a fight. */
	private static final int OVER = 120;
	public static final float CHARGE = 0.4F, UNSEEN = 0.6F, LUCK = 0.12F;
	/** How long somebody has to run for to be going as fast as they can. */
	public static final int RUN_UP = 50;
	private static final int ERUPTS = 20 * 60, VEILED = 20 * 20, SAVED = 20 * 60 * 5;
	/** How long anybody has to stand still for, for it to count. */
	public static final int STILL = 20;
	/** As far down as a shadow can be and still be jumped off. */
	public static final int SHADOW_REACH = 10;

	/** What somebody has been up to, for as long as they are on the server. */
	private static final class Fit {
		Set<Wear> on = EnumSet.noneOf(Wear.class);
		final int[] suits = new int[Suit.values().length];
		int fought = -1000;
		int run;
		/** The tick that something got used up in. Everything else hit by the same blow gets it too. */
		int charged = -1, sprung = -1;
		float charge;
		int rage, raged;
		int erupted = -ERUPTS, furnace;
		int veiled = -VEILED;
		int blows;
		int guarded;
		boolean warm;
		float fell;
		/** The tick that their luck last came in on, and the last one that it was asked. */
		int lucky = -1, asked = -1;
		int tally, tallied = -1;
		int casts;
		int heads, tails;
		int headed = -1;
		boolean grounded;
		/** How long they have been standing where they are, and since they last hit anything. */
		int still;
		int landed = -1000, patient = -1;
		int saved = -SAVED;
		/** Until when the last light is lit. */
		int lit;
		int thirds;
	}

	private static final Map<UUID, Fit> FITS = new HashMap<>();
	private static final Fit NOBODY = new Fit();
	/** Whether what is landing was thrown by somebody's clothes, which don't set each other off. */
	private static boolean echo;

	private Knacks() {
	}

	static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> FITS.clear());
		// Somebody who hasn't used any magic yet, or has just got up again, is still wearing whatever they're wearing.
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 4 == 0) {
				server.getPlayerList().getPlayers().forEach(SpellEngine::state);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !spared(entity, source, amount));
		// The blow that would have been the last one, if there had been time for it to be.
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !(entity instanceof ServerPlayer player) || !stopped(player, source));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (taken > 0 && entity instanceof ServerPlayer player && source.getEntity() instanceof LivingEntity by && by != player) {
				hurt(player, taken);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			if (source.getEntity() instanceof ServerPlayer killer) {
				killed(killer, dead);
			}
		});
	}

	private static Fit fit(LivingEntity entity) {
		if (!(entity instanceof ServerPlayer)) {
			return NOBODY;
		}
		CasterState state = SpellEngine.peek(entity);
		return state != null && state.inArena ? NOBODY : FITS.computeIfAbsent(entity.getUUID(), id -> new Fit());
	}

	public static boolean on(LivingEntity entity, Wear wear) {
		return fit(entity).on.contains(wear);
	}

	/** How many pieces of one suit somebody has on. */
	public static int count(LivingEntity entity, Suit suit) {
		int count = 0;
		for (Wear wear : suit.pieces()) {
			if (Wear.of(entity.getItemBySlot(wear.piece.slot)) == wear) {
				count++;
			}
		}
		return count;
	}

	private static boolean two(Fit fit, Suit suit) {
		return fit.suits[suit.ordinal()] >= 2;
	}

	private static boolean four(Fit fit, Suit suit) {
		return fit.suits[suit.ordinal()] >= 4;
	}

	// ------------------------------------------------------------------ what the sums ask

	/** How much harder they hit than they would have, as a share, before any of it is taken off for the other one being a person. */
	static float bonus(LivingEntity caster, LivingEntity victim) {
		Fit fit = fit(caster);
		if (fit == NOBODY || echo) {
			return 0;
		}
		int now = caster.tickCount;
		float more = 0;
		if (fit.lit > now) {
			more += flopfleee.projectmagus.stair.LastLightItem.MORE;
		}
		if (fit.on.contains(Wear.HOURGUARD_HELM) && (now - fit.landed > 100 || fit.patient == now)) {
			fit.patient = now;
			more += 0.25F;
		}
		if (two(fit, Suit.CINDERKIN) && victim.isOnFire()) {
			more += 0.15F;
		}
		if (two(fit, Suit.WILD_HUNT) && (fit.charged == now || fit.run > 10)) {
			if (fit.charged != now) {
				fit.charged = now;
				fit.charge = Math.min(1, fit.run / (float) RUN_UP);
			}
			more += CHARGE * fit.charge;
		}
		if (two(fit, Suit.WAYFARER)) {
			if (fit.asked != now) {
				fit.asked = now;
				if (caster.getRandom().nextFloat() < LUCK) {
					fit.lucky = now;
				}
			}
			if (fit.lucky == now) {
				more += 1;
			}
		}
		if (fit.tally > 0 && fit.on.contains(Wear.TALLY_HAT) || fit.tallied == now) {
			fit.tallied = now;
			more += 0.12F * fit.tally;
		}
		if (fit.heads > 0 || fit.headed == now) {
			fit.headed = now;
			more += 0.5F;
		}
		if (two(fit, Suit.HUSHED) && (fit.sprung == now || unseen(fit, caster, victim))) {
			fit.sprung = now;
			more += UNSEEN;
		}
		if (fit.on.contains(Wear.HUNT_HELM) && victim.getHealth() < victim.getMaxHealth() * 0.3F) {
			more += 0.15F;
		}
		if (fit.on.contains(Wear.HUNT_CUIRASS) && now - fit.raged < 100) {
			more += 0.04F * fit.rage;
		}
		return more;
	}

	/** Whether the first that the other one is going to know about it is this. */
	private static boolean unseen(Fit fit, LivingEntity caster, LivingEntity victim) {
		return caster.tickCount - fit.fought > OVER && !(victim instanceof Mob mob && mob.getTarget() == caster);
	}

	/** What they don't feel, as a share. */
	static float guard(LivingEntity victim) {
		Fit fit = fit(victim);
		if (fit == NOBODY) {
			return 0;
		}
		boolean still = fit.still >= STILL;
		float less = (fit.furnace > 0 ? 0.3F : 0) + (still && fit.on.contains(Wear.HOURGUARD_CUIRASS) ? 0.1F : 0) + (fit.on.contains(Wear.COLOSSUS_CROWN) && victim.getHealth() < victim.getMaxHealth() * 0.5F ? 0.2F : 0);
		if (still && two(fit, Suit.HOURGUARD)) {
			less += 0.4F;
		}
		return Math.min(0.6F, less);
	}

	static float haste(LivingEntity caster) {
		return fit(caster).warm ? 0.1F : 0;
	}

	/** What a spell costs them, next to what it would. */
	public static float price(LivingEntity caster) {
		Fit fit = fit(caster);
		if (fit.lit > caster.tickCount || fit.tails > 0 || fit.on.contains(Wear.SLEIGHT_GLOVE) && fit.casts >= 5) {
			return 0;
		}
		return (fit.on.contains(Wear.HOLLOW_CROWN) ? 0.75F : 1) * (fit.on.contains(Wear.HOURGUARD_SABATONS) && fit.still >= STILL ? 0.8F : 1) * (fit.on.contains(Wear.STARHIDE_MANTLE) && !caster.onGround() ? 0.7F : 1);
	}

	public static float regen(LivingEntity caster) {
		return (fit(caster).on.contains(Wear.CINDER_ROBE) && caster.isOnFire() ? 2 : 1) * (Meal.has(caster, Meal.TEA) ? 1.3F : 1);
	}

	/** How much they are noticed, next to anybody else. */
	public static float seen(LivingEntity entity) {
		return fit(entity).on.contains(Wear.HUSH_HOOD) ? 0.5F : 1;
	}

	/** Hurts something, as much as it is allowed to. */
	public static boolean dent(LivingEntity by, LivingEntity victim, String type, float amount, Vec3 knock) {
		boolean was = echo;
		echo = true;
		boolean hurt = SpellEngine.strike(by, victim, by, type, Gear.person(victim) ? amount * Gear.AGAINST_PEOPLE : amount, knock);
		echo = was;
		return hurt;
	}

	public static Iterable<LivingEntity> round(LivingEntity by, Vec3 at, double reach) {
		return by.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach, Math.min(3, reach), reach), e -> e != by && e.isAlive() && SpellEngine.canHarm(by, e) && e.position().subtract(at).horizontalDistance() < reach + e.getBbWidth() / 2);
	}

	// ------------------------------------------------------------------ when things happen

	/** Something of theirs has landed. */
	public static void landed(LivingEntity caster, LivingEntity victim, Spell spell) {
		if (Meal.oiled(caster) && spell == null && !echo) {
			victim.igniteForSeconds(Gear.person(victim) ? 1 : 4);
		}
		Fit fit = fit(caster);
		if (fit == NOBODY || echo || !(caster.level() instanceof ServerLevel level)) {
			return;
		}
		int now = caster.tickCount;
		boolean person = Gear.person(victim);
		if (fit.sprung == now) {
			MagusNetworking.effect(level, FxKind.GLOAM, caster, victim.getBoundingBox().getCenter(), Vec3.ZERO, 8);
		}
		if (fit.lucky == now) {
			MagusNetworking.effect(level, FxKind.CROSSING, caster, victim.getBoundingBox().getCenter(), new Vec3(1, 0, 0), 17);
			MagusSounds.play(level, victim.position(), MagusSounds.PENNY, 1, 1.5F);
			if (four(fit, Suit.WAYFARER)) {
				CasterState state = SpellEngine.state(caster);
				state.mana = Math.min(state.maxMana, state.mana + 20);
				state.dirty = true;
				caster.heal(1);
			}
		}
		if (fit.tallied == now) {
			fit.tally = 0;
		}
		if (fit.headed == now) {
			fit.heads = 0;
		}
		if (fit.charged == now && fit.run > 0) {
			if (four(fit, Suit.WILD_HUNT) && fit.run >= RUN_UP) {
				// Straight through them, and into whoever was standing behind.
				Vec3 way = victim.position().subtract(caster.position()).multiply(1, 0, 1).normalize();
				MagusNetworking.effect(level, FxKind.GLOAM, caster, caster.position(), way.scale(9), 41);
				MagusSounds.play(level, victim.position(), MagusSounds.HOOVES, 1.6F, 1.1F);
				for (int i = 2; i <= 9; i += 2) {
					for (LivingEntity near : round(caster, caster.position().add(way.scale(i)), 1.8)) {
						if (near != victim) {
							dent(caster, near, "hunt_spear", 7, way.scale(0.5).add(0, 0.3, 0));
						}
					}
				}
			}
			fit.run = 0;
		}
		fit.landed = now;
		if (fit.on.contains(Wear.SECOND_HAND) && ++fit.thirds >= 3) {
			fit.thirds = 0;
			flopfleee.projectmagus.item.ArmItem.again((ServerPlayer) caster, victim, 6);
		}
		if (spell != null && fit.on.contains(Wear.CINDER_HOOD)) {
			victim.igniteForSeconds(person ? 1 : 3);
		}
		if (fit.on.contains(Wear.HUNT_SPURS) && caster.isSprinting()) {
			SpellEngine.stagger(victim, person ? 4 : 14);
		}
		if (fit.on.contains(Wear.MOONLIT_GAUNTLET) && ++fit.blows >= 4) {
			fit.blows = 0;
			MagusNetworking.effect(level, FxKind.GLOAM, caster, victim.position(), Vec3.ZERO, 12);
			MagusSounds.play(level, victim.position(), MagusSounds.MOONBEAM, 1, 1.2F);
			dent(caster, victim, "moonbeam", 6, Vec3.ZERO);
		}
		fit.fought = now;
	}

	private static void hurt(ServerPlayer player, float taken) {
		Fit fit = fit(player);
		if (fit == NOBODY) {
			return;
		}
		int now = player.tickCount;
		fit.fought = now;
		fit.still = 0; // and that's that used up
		if (fit.on.contains(Wear.HUNT_CUIRASS)) {
			fit.rage = now - fit.raged < 100 ? Math.min(5, fit.rage + 1) : 1;
			fit.raged = now;
		}
		if (fit.on.contains(Wear.FURNACE_PLATE) && player.isAlive() && player.getHealth() < player.getMaxHealth() * 0.4F && (now - fit.erupted >= ERUPTS || now < fit.erupted)) {
			fit.erupted = now;
			fit.furnace = 120;
			ServerLevel level = player.level();
			MagusNetworking.effect(level, FxKind.KILN, player, player.position(), new Vec3(1, 0, 0), FirstTryEntity.FX_SLAM);
			MagusSounds.play(level, player.position(), MagusSounds.VENT_BLOW, 2, 0.9F);
			for (LivingEntity near : round(player, player.position(), 5)) {
				near.igniteForSeconds(4);
				dent(player, near, "still_hot", 9, near.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(0.9).add(0, 0.45, 0));
			}
		}
	}

	private static void killed(ServerPlayer killer, LivingEntity dead) {
		Fit fit = fit(killer);
		if (fit == NOBODY) {
			return;
		}
		if (fit.on.contains(Wear.TALLY_HAT) && fit.tally < 5) {
			fit.tally++;
			MagusNetworking.effect(killer.level(), FxKind.CROSSING, killer, killer.getEyePosition().add(0, 0.7, 0), new Vec3(fit.tally, 0, 0), 18);
		}
		if (fit.on.contains(Wear.WAYFARER_HAT) && dead instanceof net.minecraft.world.entity.monster.Enemy) {
			dead.spawnAtLocation(killer.level(), new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.PENNY, 1 + killer.getRandom().nextInt(2)));
		}
		if (four(fit, Suit.HUSHED) && fit.sprung == killer.tickCount) {
			killer.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 100, 0, false, false));
			killer.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 1, false, false));
			MagusNetworking.effect(killer.level(), FxKind.GLOAM, killer, killer.position(), Vec3.ZERO, 6);
			fit.fought = -1000; // and nobody knows a thing about it
			for (Mob mob : killer.level().getEntitiesOfClass(Mob.class, killer.getBoundingBox().inflate(24), m -> m.getTarget() == killer)) {
				mob.setTarget(null);
			}
		}
		if (four(fit, Suit.CINDERKIN) && dead.isOnFire() && !echo) {
			ServerLevel level = killer.level();
			MagusNetworking.effect(level, FxKind.KILN, killer, dead.position(), new Vec3(1, 0, 0), FirstTryEntity.FX_SLAM);
			MagusSounds.play(level, dead.position(), MagusSounds.VENT_BLOW, 1.4F, 1.3F);
			for (LivingEntity near : round(killer, dead.position(), 4)) {
				if (near != dead) {
					near.igniteForSeconds(4);
					dent(killer, near, "still_hot", 7, near.position().subtract(dead.position()).multiply(1, 0, 1).normalize().scale(0.5).add(0, 0.35, 0));
				}
			}
		}
	}

	/** Wren's coin has come down. @return whether it counts here */
	public static boolean flip(ServerPlayer player, boolean heads) {
		Fit fit = fit(player);
		if (fit == NOBODY) {
			return false;
		}
		fit.heads = heads ? 1 : 0;
		fit.tails = heads ? 0 : 1;
		return true;
	}

	/** @return whether it counts here */
	public static boolean light(ServerPlayer player, int ticks) {
		Fit fit = fit(player);
		if (fit == NOBODY) {
			return false;
		}
		fit.lit = player.tickCount + ticks;
		return true;
	}

	/** They have started on a spell, and paid for it. */
	public static void paid(LivingEntity caster) {
		Fit fit = fit(caster);
		if (fit != NOBODY) {
			fit.tails = 0;
			fit.casts = fit.casts >= 5 ? 1 : fit.casts + 1;
		}
	}

	/** They have just used a spell to get somewhere. */
	static void moved(CasterState state) {
		Fit fit = fit(state.caster);
		int now = state.caster.tickCount;
		if (fit.on.contains(Wear.VAYLES_VEIL) && (now - fit.veiled >= VEILED || now < fit.veiled) && state.decoy == null) {
			fit.veiled = now;
			Decoys.leave(state);
		}
	}

	/** They have stopped a blow with their own two hands. */
	public static void blocked(LivingEntity victim) {
		Fit fit = fit(victim);
		if (fit.on.contains(Wear.WYRMBONE_HELM) && Math.abs(victim.tickCount - fit.guarded) > 8) {
			fit.guarded = victim.tickCount;
			CasterState state = SpellEngine.state(victim);
			state.mana = Math.min(state.maxMana, state.mana + 12);
			state.dirty = true;
		}
	}

	/** Some things just don't happen to people who are dressed for them. */
	private static boolean spared(LivingEntity entity, DamageSource source, float amount) {
		Fit fit = fit(entity);
		if (fit == NOBODY) {
			return false;
		}
		if (fit.on.contains(Wear.WAYFARER_COAT) && source.getEntity() instanceof LivingEntity by && by != entity && amount > 0 && entity.getRandom().nextFloat() < (Gear.person(by) ? 0.025F : 0.1F)) {
			MagusNetworking.effect((ServerLevel) entity.level(), FxKind.CROSSING, entity, entity.getBoundingBox().getCenter(), Vec3.ZERO, 17);
			MagusSounds.play((ServerLevel) entity.level(), entity.position(), MagusSounds.CARD_FLIP, 1, 1.4F);
			return true;
		}
		if (fit.on.contains(Wear.SEVEN_LEAGUE_BOOTS) && source.is(DamageTypeTags.IS_FALL)) {
			return true;
		}
		boolean lava = source.is(DamageTypes.LAVA);
		if (source.is(DamageTypeTags.IS_FIRE) && source.getEntity() == null && !lava && (fit.on.contains(Wear.CINDER_ROBE) || fit.on.contains(Wear.ASHWALKERS))) {
			return true;
		}
		if (lava && fit.on.contains(Wear.ASHWALKERS) && !entity.isEyeInFluid(net.minecraft.tags.FluidTags.LAVA) && !entity.isShiftKeyDown()) {
			return true;
		}
		return source.is(DamageTypeTags.IS_FALL) && fit.on.contains(Wear.CINDER_WRAPS) && amount < 10;
	}

	private static boolean stopped(ServerPlayer player, DamageSource source) {
		Fit fit = fit(player);
		int now = player.tickCount;
		if (fit == NOBODY || !four(fit, Suit.HOURGUARD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || now - fit.saved < SAVED && now >= fit.saved) {
			return false;
		}
		fit.saved = now;
		player.setHealth(Math.max(4, player.getMaxHealth() * 0.25F));
		flopfleee.projectmagus.hour.HourglassItem.stop(player, 8, 50);
		player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("hint.projectmagus.hourguard.saved").withColor(0xF0E0A8));
		return true;
	}

	/** Whether lava will take their weight. Asked on both sides, so it only goes by what can be seen. */
	public static boolean strides(LivingEntity entity) {
		return entity instanceof Player && !entity.isShiftKeyDown() && Wear.of(entity.getItemBySlot(Piece.BOOTS.slot)) == Wear.ASHWALKERS;
	}

	// ------------------------------------------------------------------ shadows

	/** The shadow under somebody in the air, if there is one near enough to push off, or null. Asked on both sides. */
	public static Vec3 shadow(Level level, Vec3 from) {
		BlockPos.MutableBlockPos at = BlockPos.containing(from).mutable();
		for (int i = 0; i <= SHADOW_REACH; i++, at.move(0, -1, 0)) {
			BlockState below = level.getBlockState(at.below());
			if (below.isFaceSturdy(level, at.below(), Direction.UP)) {
				if (level.getBrightness(LightLayer.BLOCK, at) > 9) {
					return null;
				}
				boolean sunny = level.dimensionType().hasSkyLight() && !level.isDarkOutside() && level.getBrightness(LightLayer.SKY, at) > 13;
				return sunny ? null : new Vec3(from.x, at.getY(), from.z);
			}
			if (!level.getFluidState(at).isEmpty()) {
				return null;
			}
		}
		return null;
	}

	/** Somebody's game says that they have pushed off one. */
	public static void leapt(ServerPlayer player) {
		if (!on(player, Wear.SHADOWSTEPS) || player.onGround()) {
			return;
		}
		Vec3 shadow = shadow(player.level(), player.position());
		if (shadow == null) {
			return;
		}
		player.resetFallDistance();
		MagusNetworking.effect(player.level(), FxKind.GLOAM, player, player.position(), shadow, 40);
		MagusSounds.play(player.level(), player.position(), MagusSounds.HUSH_WHISPER, 0.9F, 1.5F);
	}

	// ------------------------------------------------------------------ every tick

	private static void set(LivingEntity entity, Holder<Attribute> attribute, String name, double amount, AttributeModifier.Operation operation) {
		AttributeInstance instance = entity.getAttribute(attribute);
		Identifier id = ProjectMagus.id("wear_" + name);
		if (instance == null) {
			return;
		}
		if (amount == 0) {
			instance.removeModifier(id);
		} else {
			instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
		}
	}

	/** How long somebody has to have been running for, before one of their steps is a long one. */
	public static final int LEAGUE = 30;

	/** Anything that somebody put down on purpose for other people to walk on. */
	private static boolean road(BlockState state) {
		return state.is(net.minecraft.world.level.block.Blocks.DIRT_PATH) || state.is(net.minecraft.world.level.block.Blocks.GRAVEL) || state.is(net.minecraft.world.level.block.Blocks.COBBLESTONE) || state.is(net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE)
				|| state.is(net.minecraft.tags.BlockTags.STONE_BRICKS) || state.is(net.minecraft.tags.BlockTags.PLANKS) || state.is(net.minecraft.tags.BlockTags.STAIRS) || state.is(net.minecraft.tags.BlockTags.SLABS) || state.is(flopfleee.projectmagus.ritual.MagusBlocks.WAYSTONE);
	}

	static void tick(CasterState state) {
		if (!(state.caster instanceof ServerPlayer player)) {
			return;
		}
		Fit fit = FITS.computeIfAbsent(player.getUUID(), id -> new Fit());
		int now = player.tickCount;
		if (now < fit.fought) {
			fit.fought = fit.raged = -1000; // a new body
			fit.erupted = now - ERUPTS;
			fit.veiled = now - VEILED;
		}
		fit.on.clear();
		java.util.Arrays.fill(fit.suits, 0);
		for (Piece piece : Piece.ALL) {
			Wear wear = Wear.of(player.getItemBySlot(piece.slot));
			if (wear != null && wear.piece == piece) {
				fit.on.add(wear);
				if (wear.suit != null) {
					fit.suits[wear.suit.ordinal()]++;
				}
			}
		}
		boolean counts = !state.inArena;
		if (now % 5 == 0) {
			boolean fighting = now - fit.fought < OVER;
			set(player, Attributes.MOVEMENT_SPEED, "greaves", counts && fighting && fit.on.contains(Wear.HUNT_GREAVES) ? 0.12 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
			set(player, Attributes.SNEAKING_SPEED, "trousers", counts && fit.on.contains(Wear.HUSH_TROUSERS) ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
			set(player, Attributes.FALL_DAMAGE_MULTIPLIER, "soles", counts && fit.on.contains(Wear.HUSH_SOLES) ? -0.5 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			set(player, Attributes.MAX_HEALTH, "crown", counts && fit.on.contains(Wear.HOLLOW_CROWN) ? -4 : 0, AttributeModifier.Operation.ADD_VALUE);
			if (player.getHealth() > player.getMaxHealth()) {
				player.setHealth(player.getMaxHealth());
			}
			set(player, Attributes.KNOCKBACK_RESISTANCE, "greaves_still", counts && fit.on.contains(Wear.HOURGUARD_GREAVES) && fit.still >= STILL ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
			set(player, Attributes.KNOCKBACK_RESISTANCE, "crowned", counts && fit.on.contains(Wear.COLOSSUS_CROWN) && player.getHealth() < player.getMaxHealth() * 0.5F ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
			set(player, Attributes.STEP_HEIGHT, "wayfarer", counts && fit.on.contains(Wear.WAYFARER_TROUSERS) ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
			set(player, Attributes.MOVEMENT_SPEED, "road", counts && fit.on.contains(Wear.WAYFARER_BOOTS) && road(player.level().getBlockState(player.getOnPos())) ? 0.18 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		}
		if (!counts) {
			return;
		}
		fit.furnace = Math.max(0, fit.furnace - 1);
		if (player.isSprinting()) {
			fit.run = Math.min(RUN_UP, fit.run + 1);
			if (fit.run == RUN_UP - 1 && two(fit, Suit.WILD_HUNT)) {
				MagusNetworking.effect(player.level(), FxKind.GLOAM, player, player.position().add(0, 1, 0), Vec3.ZERO, 42);
			}
		} else if (fit.charged != now) {
			fit.run = Math.max(0, fit.run - 4);
		}
		if (now % 10 == 0) {
			fit.warm = false;
			if (fit.on.contains(Wear.CINDER_TROUSERS)) {
				for (LivingEntity near : round(player, player.position(), 9)) {
					fit.warm |= near.isOnFire();
				}
			}
		}
		if (fit.on.contains(Wear.HUSH_JERKIN) && now - fit.fought > OVER && now % 40 == 0 && player.getHealth() < player.getMaxHealth()) {
			player.heal(1);
		}
		if (fit.on.contains(Wear.ASHWALKERS) && player.isOnFire() && strides(player)) {
			player.clearFire();
		}
		if (fit.on.contains(Wear.STARHIDE_MANTLE) && !player.onGround() && player.isShiftKeyDown() && player.fallDistance > 0.4) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 8, 0, false, false));
			if (now % 4 == 0) {
				MagusNetworking.effect(player.level(), FxKind.GLOAM, player, player.position(), Vec3.ZERO, 43);
			}
		}
		if (fit.on.contains(Wear.CINDER_WRAPS) && player.onGround() && fit.fell > 2.6F) {
			MagusNetworking.effect(player.level(), FxKind.GLOAM, player, player.position(), new Vec3(Math.min(1, fit.fell / 12), 0, 0), 52);
			MagusSounds.play(player.level(), player.position(), MagusSounds.VENT_BLOW, 0.9F, 1.5F);
			float hard = Mth.clamp(2 + fit.fell * 0.6F, 3, 8);
			for (LivingEntity near : round(player, player.position(), 3.5)) {
				near.igniteForSeconds(Gear.person(near) ? 1 : 3);
				dent(player, near, "still_hot", hard, new Vec3(0, 0.35, 0));
			}
		}
		fit.fell = player.onGround() ? 0 : (float) player.fallDistance;
		if (fit.on.contains(Wear.SEVEN_LEAGUE_BOOTS) && fit.grounded && !player.onGround() && player.isSprinting() && fit.run >= LEAGUE && player.getKnownMovement().y > 0) {
			fit.run = 0;
			Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
			SpellEngine.impulse(player, way.scale(1.9).add(0, 0.75, 0));
			MagusNetworking.effect(player.level(), FxKind.CROSSING, player, player.position(), way, 19);
			MagusSounds.play(player.level(), player.position(), MagusSounds.STORM_LEAP, 0.8F, 1.4F);
		}
		fit.grounded = player.onGround();
		fit.still = player.getKnownMovement().horizontalDistanceSqr() < 0.0004 ? fit.still + 1 : 0;
	}
}
