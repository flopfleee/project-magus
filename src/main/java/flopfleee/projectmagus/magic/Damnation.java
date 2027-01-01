package flopfleee.projectmagus.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.PropEntity;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * How far gone someone is. Saved with them, kept through death, and seen by everyone, because it shows.
 *
 * @param stain the part of their corruption that only cleansing takes away
 * @param heat  the part that comes from casting dark spells, and wears off
 * @param pacts what they have promised
 * @param sins  what they have bought with it
 * @param scarred whether they have been to hell and lost, and not promised anything since
 * @param master whether they have been there and won, and so answer to nobody
 */
public record Damnation(float stain, int heat, List<String> pacts, List<String> sins, boolean scarred, boolean master) {
	public static final Damnation NONE = new Damnation(0, 0, List.of(), List.of(), false, false);
	public static final int FULL = 100;
	/** How long after collecting before it will collect again. */
	private static final int SATED = 20 * 120;
	/** How much each pact, and each dark spell cast, adds. */
	public static final float PACT_STAIN = 12;
	public static final int CAST_HEAT = 6;
	private static final int COOLS = 40;
	private static final int HOLLOW_WAIT = 20 * 240;
	private static final double SEEN = 64;

	public static final Codec<Damnation> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.FLOAT.optionalFieldOf("stain", 0F).forGetter(Damnation::stain),
			Codec.INT.optionalFieldOf("heat", 0).forGetter(Damnation::heat),
			Codec.STRING.listOf().optionalFieldOf("pacts", List.of()).forGetter(Damnation::pacts),
			Codec.STRING.listOf().optionalFieldOf("sins", List.of()).forGetter(Damnation::sins),
			Codec.BOOL.optionalFieldOf("scarred", false).forGetter(Damnation::scarred),
			Codec.BOOL.optionalFieldOf("master", false).forGetter(Damnation::master)
	).apply(i, Damnation::new));

	private static final AttachmentType<Damnation> TYPE = AttachmentRegistry.<Damnation>builder()
			.persistent(CODEC)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.all())
			.buildAndRegister(ProjectMagus.id("damnation"));

	public static Damnation of(Entity entity) {
		return entity == null ? NONE : entity.getAttachedOrElse(TYPE, NONE);
	}

	public static void set(Entity entity, Damnation damnation) {
		if (damnation.equals(NONE)) {
			entity.removeAttached(TYPE);
		} else {
			entity.setAttached(TYPE, damnation);
		}
	}

	/** Everything together, from 0 to 100. */
	public int corruption() {
		return Mth.clamp(Math.round(stain + heat), 0, FULL);
	}

	public boolean swore(Pact pact) {
		return pacts.contains(pact.id());
	}

	public boolean owns(Sin sin) {
		return sins.contains(sin.id());
	}

	/** Whether the dark has any hold on them at all, which is what puts the page in the grimoire. */
	public boolean touched() {
		return !pacts.isEmpty() || !sins.isEmpty() || stain > 0 || master;
	}

	public int depth(Sin.Branch branch) {
		int depth = 0;
		for (Sin sin : Sin.ALL) {
			depth += sin.branch == branch && owns(sin) ? 1 : 0;
		}
		return depth;
	}

	public Damnation swear(Pact pact) {
		if (swore(pact) || pacts.size() >= Pact.MOST) {
			return this;
		}
		List<String> more = new ArrayList<>(pacts);
		more.add(pact.id());
		return new Damnation(Math.min(FULL, stain + PACT_STAIN), heat, List.copyOf(more), sins, false, master);
	}

	public Damnation commit(Sin sin) {
		if (owns(sin) || sin.needs() != null && !owns(sin.needs())) {
			return this;
		}
		List<String> more = new ArrayList<>(sins);
		more.add(sin.id());
		return new Damnation(Math.min(FULL, stain + sin.cost() * Sin.STAIN), heat, pacts, List.copyOf(more), scarred, master);
	}

	public Damnation heated(int heat) {
		return new Damnation(stain, Mth.clamp(heat, 0, FULL - (int) stain), pacts, sins, scarred, master);
	}

	public Damnation stained(float stain) {
		return new Damnation(Mth.clamp(stain, 0, FULL), heat, pacts, sins, scarred, master);
	}

	public Damnation scarred(boolean scarred) {
		return new Damnation(stain, heat, pacts, sins, scarred, master);
	}

	public Damnation master(boolean master) {
		return new Damnation(stain, master ? 0 : heat, pacts, sins, scarred && !master, master);
	}

	public static void init() {
	}

	// ------------------------------------------------------------------ asking

	private static boolean fair(LivingEntity entity) {
		CasterState state = entity.level().isClientSide() ? null : SpellEngine.peek(entity);
		return state == null || !state.inArena; // everybody starts a 2D match clean
	}

	public static boolean has(LivingEntity entity, Pact pact) {
		return entity != null && of(entity).swore(pact) && fair(entity);
	}

	public static boolean has(LivingEntity entity, Sin sin) {
		return entity != null && of(entity).owns(sin) && fair(entity);
	}

	/** What everything costs them, which is half as much once it is theirs. */
	static float toll(LivingEntity entity) {
		return of(entity).master ? 0.5F : 1;
	}

	private static int deep(LivingEntity entity, Sin.Branch branch) {
		return entity != null && fair(entity) ? of(entity).depth(branch) : 0;
	}

	// ------------------------------------------------------------------ Gluttony

	/** How many more ticks their beam lasts. */
	public static int longer(LivingEntity caster, Spell spell) {
		if (spell != Spell.FIRE_EATER) {
			return 0;
		}
		return has(caster, Sin.FAR_BURN) ? spell.active : has(caster, Sin.LONG_BURN) ? spell.active / 2 : 0;
	}

	public static double beamReach(LivingEntity caster) {
		return has(caster, Sin.FAR_BURN) ? 80 : Spell.FIRE_EATER.range;
	}

	public static double fireReach(LivingEntity caster) {
		return has(caster, Sin.LONG_ARM) ? 8 : Props.FIRE_REACH;
	}

	/** What the beam does to the person it is coming out of. Never enough to finish them. */
	public static void scald(LivingEntity caster, int tick) {
		int depth = deep(caster, Sin.Branch.GLUTTONY);
		if (depth > 0 && tick % Math.round(Math.max(5, 14 - depth * 2) / toll(caster)) == 0) {
			bleed(caster, 1);
		}
	}

	// ------------------------------------------------------------------ the rest of what it does for them, and to them

	static float bleed(LivingEntity entity, float amount) {
		if (entity instanceof Player player && player.hasInfiniteMaterials()) {
			return 0;
		}
		float before = entity.getHealth();
		entity.setHealth(Math.max(1, before - amount));
		return before - entity.getHealth();
	}

	/** Ticks taken off a Mirror Ward by a bad temper. */
	static int parryLoss(LivingEntity victim) {
		return (int) Math.ceil(deep(victim, Sin.Branch.WRATH) * 1.5F * toll(victim));
	}

	static float regen(LivingEntity caster) {
		return 1 - 0.12F * deep(caster, Sin.Branch.GREED) * toll(caster);
	}

	static float might(LivingEntity caster, LivingEntity victim, Spell spell) {
		float scale = 1;
		Damnation mine = of(caster);
		if (spell != null && spell.isDark()) {
			scale *= 1 + mine.corruption() / 200F;
		}
		float hurt = 1 - Mth.clamp(caster.getHealth() / caster.getMaxHealth(), 0, 1);
		if (has(caster, Pact.BLOOD)) {
			scale *= 1 + 0.4F * hurt;
		}
		scale *= 1 + (has(caster, Sin.FURY) ? 0.3F : has(caster, Sin.SPITE) ? 0.15F : 0) * hurt;
		if (spell == Spell.DAWNFLARE && fair(victim)) {
			scale *= 1 + of(victim).corruption() / 40F * toll(victim); // it was made for this
		}
		return scale;
	}

	/** Whether being hurt has stopped mattering to them. */
	static boolean unbreakable(LivingEntity entity) {
		return entity.getHealth() <= 8 && has(entity, Sin.NOTHING_LEFT);
	}

	static float healing(LivingEntity entity) {
		return (has(entity, Pact.HOLLOW_HEART) ? 1 - 0.5F * toll(entity) : 1) * (of(entity).corruption() >= 75 && fair(entity) ? 1 - 0.25F * toll(entity) : 1);
	}

	/** Called for everything that heals anybody. */
	public static float healed(LivingEntity entity, float amount) {
		return entity.level().isClientSide() || of(entity) == NONE ? amount : amount * healing(entity);
	}

	static boolean paysInBlood(LivingEntity entity) {
		return has(entity, Pact.BLOOD) || Mastery.has(entity, MagusTree.BLOOD_PACT);
	}

	static void landed(LivingEntity caster, LivingEntity victim) {
		if (!has(caster, Sin.LEECH)) {
			return;
		}
		CasterState theirs = SpellEngine.peek(victim);
		if (theirs != null && theirs.mana > 0) {
			float taken = Math.min(4, theirs.mana);
			CasterState mine = SpellEngine.state(caster);
			theirs.mana -= taken;
			mine.mana = Math.min(mine.maxMana, mine.mana + taken);
			theirs.dirty = mine.dirty = true;
		}
	}

	/** Something they cast has begun. */
	static void cast(CasterState state) {
		if (state.casting.isDark() && !state.freeCasting && state.caster instanceof ServerPlayer player && !of(player).master) {
			Damnation now = of(player);
			set(player, now.heated(now.heat + CAST_HEAT));
			if (of(player).corruption() >= FULL && state.sated <= 0) {
				reckoning(state);
			}
		}
	}

	/** Call after anything that adds to the part that stays: going over the edge that way counts too. */
	public static void tip(ServerPlayer player, Damnation before) {
		if (before.corruption() < FULL && of(player).corruption() >= FULL && !before.master) {
			reckoning(SpellEngine.state(player));
		}
	}

	/** They are all the way gone, and something comes to collect. If it can't take them, it takes what it can reach, and leaves them alone for a while. */
	private static void reckoning(CasterState state) {
		LivingEntity mage = state.caster;
		if (mage instanceof ServerPlayer player && (Hell.of(player) != null || Hell.claim(player))) {
			return;
		}
		state.sated = SATED;
		set(mage, of(mage).heated(0));
		state.mana = 0;
		state.dirty = true;
		bleed(mage, mage.getHealth() / 2);
		ServerLevel level = (ServerLevel) mage.level();
		MagusNetworking.effect(level, FxKind.HELL, mage, mage.position(), Vec3.ZERO, 3);
		MagusSounds.play(level, mage.position(), MagusSounds.HELL_CLAIM, 2.4F, 1);
		if (mage instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.projectmagus.reckoning").withStyle(ChatFormatting.DARK_RED));
		}
	}

	/** Whether a heart that isn't there can stop. */
	static boolean refusesToDie(LivingEntity entity) {
		CasterState state = SpellEngine.peek(entity);
		if (state == null || state.hollow > 0 || !has(entity, Pact.HOLLOW_HEART)) {
			return false;
		}
		state.hollow = HOLLOW_WAIT;
		state.invulnerable = 24;
		state.stagger = 0;
		entity.setHealth(5);
		ServerLevel level = (ServerLevel) entity.level();
		MagusSounds.play(level, entity.position(), MagusSounds.HELL_CLAIM, 1.5F, 1.3F);
		MagusNetworking.effect(level, FxKind.HELL, entity, entity.position(), Vec3.ZERO, 4);
		return true;
	}

	/** Somebody was killed with magic. */
	static void killed(ServerPlayer killer, LivingEntity victim) {
		CasterState mine = SpellEngine.state(killer);
		if (has(killer, Sin.HARVEST)) {
			mine.mana = Math.min(mine.maxMana, mine.mana + 40);
			mine.dirty = true;
		}
		if (has(killer, Sin.MORE)) {
			mine.clearCooldowns();
		}
		if (has(killer, Pact.BORROWED_NAME)) {
			steal(killer, victim);
		}
		Damnation theirs = of(victim);
		if (victim instanceof Player && theirs.stain >= PACT_STAIN) {
			victim.spawnAtLocation(killer.level(), new ItemStack(MagusItems.HELL_SHARD, 1 + (int) (theirs.stain / 25)));
		}
	}

	private static void steal(ServerPlayer killer, LivingEntity victim) {
		Spellbook book = Spellbook.of(killer);
		List<Spell> loot = new ArrayList<>();
		if (victim instanceof Player other) {
			for (String id : Spellbook.of(other).learnt()) {
				loot.add(Spell.byId(id));
			}
		} else if (victim instanceof Mannequin && SpellEngine.peek(victim) != null) {
			loot.add(SpellEngine.peek(victim).lastCast);
		}
		loot.removeIf(spell -> spell == null || !Spell.LEARNABLE.contains(spell) || book.knows(spell));
		if (loot.isEmpty()) {
			return;
		}
		Spell taken = loot.get(killer.getRandom().nextInt(loot.size()));
		Spellbook.set(killer, book.learn(taken));
		MagusSounds.play(killer.level(), killer.position(), MagusSounds.LEARN, 1, 0.6F);
		killer.sendSystemMessage(Component.translatable("message.projectmagus.borrowed", taken.title().copy().withColor(taken.colour), victim.getName()));
	}

	// ------------------------------------------------------------------ every tick

	static void tick(CasterState state) {
		if (state.hollow > 0) {
			state.hollow--;
		}
		if (state.sated > 0) {
			state.sated--;
		}
		LivingEntity mage = state.caster;
		if (mage.tickCount % 20 == 0 && mage instanceof Player) {
			hearts(mage);
		}
		Damnation now = of(mage);
		if (now == NONE) {
			return;
		}
		if (now.heat > 0 && mage.tickCount % COOLS == 0) {
			set(mage, now.heated(now.heat - 1));
		}
		if (mage.tickCount % 20 == 0 && now.corruption() >= 25 && fair(mage)) {
			// Salt burns them.
			for (PropEntity circle : ObjectSpells.near((ServerLevel) mage.level(), mage.position(), PropEntity.SALT_RADIUS + 1, e -> e.spell() == Spell.SALT_CIRCLE && e.around(mage.position()) && SpellEngine.canHarm(e.getOwner(), mage))) {
				SpellEngine.strike(circle.getOwner(), mage, circle, "salt_burn", 1.5F * toll(mage), Vec3.ZERO);
			}
		}
		if (!now.master && mage.tickCount % 20 == 0 && now.corruption() >= 80 && mage instanceof ServerPlayer player) {
			omens(player, now.corruption());
		}
		if (mage.tickCount % 10 == 0 && glows(state)) {
			mage.addEffect(new MobEffectInstance(MobEffects.GLOWING, 14, 0, true, false, false));
		}
		if (mage.tickCount % 5 == 0 && mage instanceof ServerPlayer player && has(player, Pact.OPEN_EYE)) {
			gaze(player);
		}
	}

	private static boolean glows(CasterState state) {
		if (of(state.caster).master && state.caster.tickCount % 400 >= 200) {
			return false; // half the time, they can close it
		}
		if (has(state.caster, Pact.OPEN_EYE)) {
			return true;
		}
		int pride = deep(state.caster, Sin.Branch.PRIDE);
		// Ready, and wanting everyone to know it. The prouder, the sooner it starts.
		return pride > 0 && School.of(state.caster) != null && state.fervour >= School.FULL * (1.1F - 0.1F * pride);
	}

	private static void hearts(LivingEntity mage) {
		Damnation now = of(mage);
		hearts(mage, "blood_pact", has(mage, Pact.BLOOD) ? -6 * toll(mage) : 0);
		hearts(mage, "hell_scar", now.scarred && fair(mage) ? -2 : 0);
		hearts(mage, "hell_master", now.master && fair(mage) ? 4 : 0);
		mage.setHealth(Math.min(mage.getHealth(), mage.getMaxHealth()));
	}

	private static void hearts(LivingEntity mage, String name, double amount) {
		var health = mage.getAttribute(Attributes.MAX_HEALTH);
		var id = ProjectMagus.id(name);
		if (health == null) {
			return;
		}
		AttributeModifier now = health.getModifier(id);
		if ((now == null ? 0 : now.amount()) == amount) {
			return;
		}
		health.removeModifier(id);
		if (amount != 0) {
			health.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
		}
	}

	/** It gets harder not to notice. Only they can hear it, but anybody can see the hands. */
	private static void omens(ServerPlayer player, int corruption) {
		if (Hell.of(player) != null) {
			return;
		}
		if (player.getRandom().nextInt(16) == 0) {
			player.sendOverlayMessage(Component.translatable("message.projectmagus.omen." + player.getRandom().nextInt(6)).withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
			MagusSounds.play(player.level(), player.position().add(player.getLookAngle().scale(-2)), MagusSounds.HELL_WHISPER, 0.8F, 0.7F + player.getRandom().nextFloat() * 0.4F);
		}
		if (corruption >= 90 && player.onGround() && player.getRandom().nextInt(4) == 0) {
			double a = player.getRandom().nextFloat() * Math.PI * 2;
			Vec3 at = SpellActions.ground(player.level(), player.position().add(Math.cos(a) * 1.8, 1, Math.sin(a) * 1.8), 3);
			MagusNetworking.effect(player.level(), FxKind.HELL, player, at, player.position().subtract(at), 10);
		}
	}

	/** What the open eye sees in whoever it is resting on. */
	private static void gaze(ServerPlayer player) {
		LivingEntity seen = Targeting.find(player, SEEN);
		CasterState theirs = seen == null ? null : SpellEngine.peek(seen);
		if (theirs == null || theirs.casting == null && theirs.lastCast == null && !(seen instanceof Player)) {
			return;
		}
		int[] slots = new int[Spellbook.SLOTS];
		int[] waits = new int[Spellbook.SLOTS];
		for (int i = 0; i < slots.length; i++) {
			Spell spell = seen instanceof Player other ? Spellbook.of(other).inSlot(i) : i == 0 ? theirs.lastCast : null;
			slots[i] = spell == null ? -1 : spell.ordinal();
			waits[i] = spell == null ? 0 : theirs.cooldowns[spell.ordinal()];
		}
		Spell next = theirs.casting != null ? theirs.casting : theirs.buffered;
		MagusNetworking.send(player, new MagusNetworking.Gaze(seen.getId(), theirs.mana, theirs.maxMana, next == null ? -1 : next.ordinal(), slots, waits));
	}

	// ------------------------------------------------------------------ changing it

	/** Makes the promise, with everything that comes with it. */
	public static boolean promise(ServerPlayer player, Pact pact) {
		Damnation before = of(player);
		Damnation after = before.swear(pact);
		if (after == before) {
			return false;
		}
		Grace.forsake(player); // nobody serves two masters
		set(player, after);
		if (before.pacts.isEmpty()) {
			Spellbook.set(player, Spellbook.of(player).corrupt(Spell.BLOOD_PUPPET)); // the first one comes with a gift
		}
		tip(player, before);
		return true;
	}

	/** Spends shards. The shards are real, so it is the inventory that pays. */
	public static boolean spend(ServerPlayer player, Sin sin) {
		Damnation before = of(player);
		Damnation after = before.commit(sin);
		if (after == before || !before.touched()) {
			return false;
		}
		if (!player.hasInfiniteMaterials()) {
			if (player.getInventory().countItem(MagusItems.HELL_SHARD) < sin.cost()) {
				return false;
			}
			player.getInventory().clearOrCountMatchingItems(stack -> stack.is(MagusItems.HELL_SHARD), false, sin.cost(), player.inventoryMenu.getCraftSlots());
		}
		set(player, after);
		if (sin.spell != null) {
			Spellbook.set(player, Spellbook.of(player).corrupt(sin.spell));
		}
		tip(player, before);
		MagusSounds.play(player.level(), player.position(), MagusSounds.HELL_WHISPER, 1.2F, 1);
		return true;
	}

	/** All of it, gone: the pacts, what the shards bought, and the spells. */
	public static void cleanse(ServerPlayer player) {
		set(player, NONE.scarred(of(player).scarred));
		Spellbook book = Spellbook.of(player);
		for (Spell spell : Spell.ALL) {
			if (spell.isDark()) {
				book = book.forget(spell);
			}
		}
		Spellbook.set(player, book);
		hearts(player);
	}

	/** They went down and didn't win. Everything goes, and so does a heart, until they have promised something again. */
	public static void forsake(ServerPlayer player) {
		cleanse(player);
		set(player, NONE.scarred(true));
		player.getInventory().clearOrCountMatchingItems(stack -> stack.is(MagusItems.HELL_SHARD), false, -1, player.inventoryMenu.getCraftSlots());
		hearts(player);
	}

	/** They went down and came back with what was supposed to be holding the other end of it. */
	public static void master(ServerPlayer player) {
		set(player, of(player).master(true));
		hearts(player);
	}

	/** Somebody killed them before they could be taken. It will wait. */
	public static void sate(ServerPlayer player) {
		SpellEngine.state(player).sated = SATED;
		set(player, of(player).heated(0));
	}
}
