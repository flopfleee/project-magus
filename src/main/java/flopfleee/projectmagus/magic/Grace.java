package flopfleee.projectmagus.magic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.HolyEntity;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.item.VesselItem;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * How somebody stands with the light. Saved with them, kept through death, and seen by everyone.
 *
 * @param vows    what they have sworn
 * @param broken  which of those they have broken, and not yet made good
 * @param grace   from 0 to 100, earned by keeping them
 * @param blessed whether Michael has laid his sword across their hands
 */
public record Grace(List<String> vows, List<String> broken, float grace, boolean blessed) {
	public static final Grace NONE = new Grace(List.of(), List.of(), 0, false);
	public static final int FULL = 100;
	/** What breaking a vow costs. */
	public static final float BREAK = 15;
	/** How long somebody brought to their knees has to be left alone for. */
	public static final int KNEEL = 50;
	/** A slip is forgiven if there hasn't been another like it for this long. */
	private static final int FORGIVEN = 20 * 60;
	/** How long a fight goes on after the last blow, and how far is running away from it. */
	private static final int QUIET = 20 * 10;
	private static final double RUN = 24;
	private static final int SPARED_REST = 20 * 60 * 5;
	private static final int BEATEN_REST = 20 * 60 * 10;
	private static final int MANA = 60;

	public static final Codec<Grace> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.listOf().optionalFieldOf("vows", List.of()).forGetter(Grace::vows),
			Codec.STRING.listOf().optionalFieldOf("broken", List.of()).forGetter(Grace::broken),
			Codec.FLOAT.optionalFieldOf("grace", 0F).forGetter(Grace::grace),
			Codec.BOOL.optionalFieldOf("blessed", false).forGetter(Grace::blessed)
	).apply(i, Grace::new));

	private static final AttachmentType<Grace> TYPE = AttachmentRegistry.<Grace>builder()
			.persistent(CODEC)
			.copyOnDeath()
			.syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.all())
			.buildAndRegister(ProjectMagus.id("grace"));

	public static void init() {
	}

	public static Grace of(Entity entity) {
		return entity == null ? NONE : entity.getAttachedOrElse(TYPE, NONE);
	}

	public static void set(Entity entity, Grace grace) {
		if (grace.equals(NONE)) {
			entity.removeAttached(TYPE);
		} else if (!grace.equals(of(entity))) {
			entity.setAttached(TYPE, grace);
		}
	}

	public int points() {
		return (int) grace;
	}

	public boolean swore(Vow vow) {
		return vows.contains(vow.id());
	}

	public boolean broke(Vow vow) {
		return broken.contains(vow.id());
	}

	public boolean keeps(Vow vow) {
		return swore(vow) && !broke(vow);
	}

	public int kept() {
		return vows.size() - broken.size();
	}

	/** Whether the light has anything to do with them, which is what puts the page in the grimoire. */
	public boolean touched() {
		return !vows.isEmpty() || grace > 0 || blessed;
	}

	private static List<String> with(List<String> list, Vow vow, boolean there) {
		List<String> next = new ArrayList<>(list);
		next.remove(vow.id());
		if (there) {
			next.add(vow.id());
		}
		return List.copyOf(next);
	}

	private Grace sworn(Vow vow, boolean sworn) {
		return new Grace(with(vows, vow, sworn), with(broken, vow, false), grace, blessed);
	}

	private Grace broken(Vow vow, boolean isBroken) {
		return new Grace(vows, with(broken, vow, isBroken), grace, blessed);
	}

	public Grace at(float grace) {
		return new Grace(vows, broken, Mth.clamp(grace, 0, FULL), blessed);
	}

	public Grace blessed(boolean blessed) {
		return new Grace(vows, broken, grace, blessed);
	}

	// ------------------------------------------------------------------ what can't be told from looking at them

	/** What the server remembers about somebody while it is running. Nothing here is worth saving. */
	private static final class Trial {
		final int[] slipped = new int[Vow.ALL.length];
		Spell last;
		/** Whoever they picked a fight with, and how long ago either of them last did anything about it. */
		LivingEntity foe;
		int quiet;
		/** Whoever has hit them lately, and so can't be said to have been attacked by them. */
		final Map<UUID, Integer> hitBy = new HashMap<>();
		/** People on their knees in front of them, and when that ends. */
		final Map<LivingEntity, Integer> kneeling = new HashMap<>();
		/** People who have been worth something lately, and when they will be again. */
		final Map<UUID, Integer> rests = new HashMap<>();
		int relic;

		Trial() {
			java.util.Arrays.fill(slipped, -FORGIVEN);
		}
	}

	private static final Map<LivingEntity, Trial> TRIALS = new WeakHashMap<>();

	private static Trial trial(LivingEntity mage) {
		return TRIALS.computeIfAbsent(mage, m -> new Trial());
	}

	private static boolean fair(LivingEntity entity) {
		CasterState state = entity.level().isClientSide() ? null : SpellEngine.peek(entity);
		return state == null || !state.inArena; // vows are left at the door of a 2D match
	}

	/** Whether they have it, have kept it, and it counts here. */
	public static boolean has(LivingEntity entity, Vow vow) {
		return entity != null && of(entity).keeps(vow) && fair(entity);
	}

	/** Somebody it means something to spare, or to stab in the back. */
	private static boolean person(LivingEntity entity) {
		return entity instanceof Player || entity instanceof Mannequin;
	}

	// ------------------------------------------------------------------ what they get for it

	static float might(LivingEntity caster, LivingEntity victim, Spell spell) {
		float scale = 1;
		if (has(caster, Vow.HONOUR) && !behind(caster, victim)) {
			scale *= 1.2F;
		}
		if (spell != null && spell.isHoly() && of(caster).blessed) {
			scale *= 1.25F;
		}
		return scale;
	}

	/** Courage doesn't flinch for long. */
	static int steady(LivingEntity entity, int ticks) {
		if (HolyEntity.sheltered(entity)) {
			return 0;
		}
		return has(entity, Vow.COURAGE) ? Math.round(ticks * 0.65F) : ticks;
	}

	static float wait(LivingEntity caster) {
		return has(caster, Vow.SILENCE) ? 0.8F : 1;
	}

	static float regen(LivingEntity caster) {
		return has(caster, Vow.POVERTY) ? 1.25F : 1;
	}

	static int mana(Player player) {
		return has(player, Vow.POVERTY) ? MANA : 0;
	}

	static float price(LivingEntity caster, Spell spell) {
		return spell.isHoly() && of(caster).blessed ? 0.5F : 1;
	}

	// ------------------------------------------------------------------ keeping them

	/** From behind, as far as whoever is being hit is concerned. */
	static boolean behind(LivingEntity by, LivingEntity victim) {
		Vec3 to = by.position().subtract(victim.position()).multiply(1, 0, 1);
		return to.lengthSqr() > 0.01 && to.normalize().dot(Vec3.directionFromRotation(0, victim.getYHeadRot())) < -0.35;
	}

	/** Something of theirs has landed. */
	static void landed(LivingEntity caster, LivingEntity victim) {
		CasterState theirs = SpellEngine.peek(victim);
		if (victim instanceof flopfleee.projectmagus.entity.TrainingDummy || Decoys.isDecoy(victim)) {
			return;
		}
		if (of(victim).swore(Vow.COURAGE)) {
			Trial trial = trial(victim);
			trial.hitBy.put(caster.getUUID(), victim.tickCount);
			if (trial.foe == caster) {
				trial.quiet = 0;
			}
		}
		Grace mine = of(caster);
		if (mine.vows.isEmpty() || !fair(caster)) {
			return;
		}
		Trial trial = trial(caster);
		if ((person(victim) || victim instanceof flopfleee.projectmagus.entity.MichaelEntity) && mine.keeps(Vow.HONOUR) && behind(caster, victim)) {
			slip(caster, Vow.HONOUR);
		}
		if (person(victim) && mine.keeps(Vow.MERCY)) {
			if (trial.kneeling.containsKey(victim)) {
				if (trial.kneeling.get(victim) - caster.tickCount < KNEEL - 6) { // the rest of the same blow isn't held against them
					trial.kneeling.remove(victim);
					breaks(caster, Vow.MERCY);
				}
			} else if (victim.isAlive() && victim.getHealth() < victim.getMaxHealth() * 0.25F && trial.rests.getOrDefault(victim.getUUID(), 0) <= caster.tickCount) {
				kneel(caster, victim, trial);
			}
		}
		if (mine.keeps(Vow.COURAGE) && (person(victim) || victim instanceof Titan)) {
			if (trial.foe == victim) {
				trial.quiet = 0;
			} else if (trial.foe == null && caster.tickCount - trial.hitBy.getOrDefault(victim.getUUID(), -10000) > QUIET) {
				trial.foe = victim;
				trial.quiet = 0;
			}
		}
	}

	private static void kneel(LivingEntity caster, LivingEntity victim, Trial trial) {
		trial.kneeling.put(victim, caster.tickCount + KNEEL);
		SpellEngine.stagger(victim, 30);
		MagusNetworking.animate(victim, "dazed");
		ServerLevel level = (ServerLevel) victim.level();
		level.addFreshEntity(new HolyEntity(level, HolyEntity.Kind.MERCY, caster, victim, victim.position(), KNEEL));
		MagusSounds.play(level, victim.position(), MagusSounds.VOW_BELL, 1.2F, 1.3F);
		if (caster instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("message.projectmagus.vow.kneeling").withColor(Vow.MERCY.colour));
		}
	}

	/** Something they cast has begun. */
	static void cast(CasterState state) {
		LivingEntity caster = state.caster;
		if (of(caster).vows.isEmpty() || !fair(caster)) {
			return;
		}
		Trial trial = trial(caster);
		if (has(caster, Vow.SILENCE) && trial.last == state.casting && !state.freeCasting) {
			slip(caster, Vow.SILENCE);
		}
		trial.last = state.casting;
	}

	/** The first slip in a while is only a warning. */
	private static void slip(LivingEntity mage, Vow vow) {
		Trial trial = trial(mage);
		int since = mage.tickCount - trial.slipped[vow.ordinal()];
		if (since >= 0 && since < 12) {
			return; // all part of the same thing
		}
		trial.slipped[vow.ordinal()] = mage.tickCount;
		if (since > FORGIVEN || since < 0) {
			if (mage instanceof ServerPlayer player) {
				player.sendOverlayMessage(Component.translatable("message.projectmagus.vow.strains", vow.title()).withStyle(ChatFormatting.YELLOW));
			}
			MagusSounds.play((ServerLevel) mage.level(), mage.position(), MagusSounds.VOW_BELL, 1, 0.7F);
			MagusNetworking.effect((ServerLevel) mage.level(), FxKind.HOLY, mage, mage.position(), new Vec3(vow.ordinal(), 0, 0), 1);
		} else {
			breaks(mage, vow);
		}
	}

	/** It is broken, and dark until it is sworn again. */
	public static void breaks(LivingEntity mage, Vow vow) {
		Grace now = of(mage);
		if (!now.keeps(vow)) {
			return;
		}
		set(mage, now.broken(vow, true).at(Math.max(now.blessed ? Math.min(now.grace, 50) : 0, now.grace - BREAK)));
		ServerLevel level = (ServerLevel) mage.level();
		MagusSounds.play(level, mage.position(), MagusSounds.VOW_BREAK, 2, 1);
		MagusNetworking.effect(level, FxKind.HOLY, mage, mage.position(), new Vec3(vow.ordinal(), 0, 0), 2);
		SpellEngine.state(mage).dirty = true;
		if (mage instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.vow.broken", vow.title(), (int) BREAK).withStyle(ChatFormatting.GRAY));
			flopfleee.projectmagus.heaven.Heaven.broke(player);
		}
	}

	/** More of it. Nobody with no vow left to keep earns any. */
	public static void earn(LivingEntity mage, float amount) {
		Grace now = of(mage);
		if (now.kept() == 0 || now.grace >= FULL) {
			return;
		}
		set(mage, now.at(now.grace + amount));
		if (of(mage).grace >= FULL && mage instanceof ServerPlayer player) {
			invite(player);
		}
	}

	private static void invite(ServerPlayer player) {
		player.sendSystemMessage(Component.translatable(of(player).blessed ? "message.projectmagus.grace.full" : "message.projectmagus.grace.invited").withColor(0xFFF2C0));
		MagusSounds.play(player.level(), player.position(), MagusSounds.HEAVEN_CALL, 2, 1);
		MagusNetworking.effect(player.level(), FxKind.HOLY, player, player.position(), Vec3.ZERO, 3);
	}

	/** They have killed something. */
	static void killed(LivingEntity killer, LivingEntity dead) {
		Grace now = of(killer);
		if (now.kept() == 0 || !fair(killer)) {
			return;
		}
		if (dead instanceof Titan) {
			earn(killer, 20);
		} else if (person(dead)) {
			if (rested(killer, dead, BEATEN_REST)) {
				earn(killer, 2 * now.kept());
			}
		} else if (dead instanceof Enemy) {
			earn(killer, 0.25F * now.kept());
		}
	}

	private static boolean rested(LivingEntity mage, LivingEntity other, int rest) {
		Trial trial = trial(mage);
		if (trial.rests.getOrDefault(other.getUUID(), 0) > mage.tickCount) {
			return false;
		}
		trial.rests.put(other.getUUID(), mage.tickCount + rest);
		return true;
	}

	static void tick(CasterState state) {
		LivingEntity mage = state.caster;
		Grace now = of(mage);
		if (now == NONE) {
			return;
		}
		if (mage.tickCount % 20 == 0) {
			hearts(mage);
		}
		if (now.vows.isEmpty() || !fair(mage)) {
			return;
		}
		Trial trial = trial(mage);
		if (mage.tickCount % 200 == 0 && mage instanceof Player) {
			earn(mage, now.kept() / 12F); // half a point a minute for each
		}
		trial.kneeling.entrySet().removeIf(entry -> {
			LivingEntity spared = entry.getKey();
			if (!spared.isAlive() || spared.isRemoved()) {
				return true;
			}
			if (entry.getValue() > mage.tickCount) {
				return false;
			}
			trial.rests.put(spared.getUUID(), mage.tickCount + 20 * 30);
			mage.heal(6);
			MagusSounds.play((ServerLevel) mage.level(), mage.position(), MagusSounds.VOW_BELL, 1.2F, 1.6F);
			MagusNetworking.effect((ServerLevel) mage.level(), FxKind.HOLY, mage, mage.position(), Vec3.ZERO, 4);
			if (trial.rests.getOrDefault(mage.getUUID(), 0) <= mage.tickCount) {
				trial.rests.put(mage.getUUID(), mage.tickCount + SPARED_REST / 5);
				earn(mage, 4);
			}
			return true;
		});
		if (trial.foe != null) {
			trial.quiet++;
			if (!trial.foe.isAlive() || trial.foe.isRemoved() || trial.foe.level() != mage.level() || trial.quiet > QUIET || !now.keeps(Vow.COURAGE)) {
				trial.foe = null;
			} else if (trial.foe.distanceTo(mage) > RUN) {
				LivingEntity foe = trial.foe;
				// Whoever moves away is the one who ran.
				Vec3 away = mage.position().subtract(foe.position()).normalize();
				boolean mine = mage.getKnownMovement().dot(away) > 0.02 && mage.getKnownMovement().dot(away) >= foe.getKnownMovement().dot(away.scale(-1));
				trial.foe = null;
				if (mine) {
					breaks(mage, Vow.COURAGE);
				}
			}
		}
		if (mage.tickCount % 20 == 0 && mage instanceof ServerPlayer player && now.keeps(Vow.POVERTY)) {
			boolean relic = false;
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
				var item = player.getInventory().getItem(i).getItem();
				relic |= MagusItems.RELICS.containsValue(item) || item instanceof VesselItem;
			}
			trial.relic = relic ? trial.relic + 1 : 0;
			if (trial.relic == 1) {
				player.sendOverlayMessage(Component.translatable("message.projectmagus.vow.relic").withStyle(ChatFormatting.YELLOW));
				MagusSounds.play(player.level(), player.position(), MagusSounds.VOW_BELL, 1, 0.7F);
			} else if (trial.relic > 10) {
				breaks(player, Vow.POVERTY);
			}
		}
	}

	private static void hearts(LivingEntity mage) {
		var health = mage.getAttribute(Attributes.MAX_HEALTH);
		var id = ProjectMagus.id("blessing");
		double amount = of(mage).blessed && fair(mage) ? 4 : 0;
		if (health == null || (health.getModifier(id) == null ? 0 : health.getModifier(id).amount()) == amount) {
			return;
		}
		health.removeModifier(id);
		if (amount != 0) {
			health.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
		}
		mage.setHealth(Math.min(mage.getHealth(), mage.getMaxHealth()));
	}

	// ------------------------------------------------------------------ changing them

	/** Swears it, or swears it again. @return whether that changed anything */
	public static boolean swear(ServerPlayer player, Vow vow) {
		Grace now = of(player);
		if (now.keeps(vow) || !now.swore(vow) && now.vows.size() >= Vow.MOST || !clean(player)) {
			return false;
		}
		set(player, now.swore(vow) ? now.broken(vow, false) : now.sworn(vow, true));
		trial(player).slipped[vow.ordinal()] = player.tickCount - FORGIVEN;
		Spellbook.set(player, Spellbook.of(player).hallow(vow.spell));
		return true;
	}

	/** Gives one back. Whatever it gave goes with it. */
	public static boolean release(ServerPlayer player, Vow vow) {
		Grace now = of(player);
		if (!now.swore(vow)) {
			return false;
		}
		set(player, now.sworn(vow, false));
		Spellbook.set(player, Spellbook.of(player).forget(vow.spell));
		return true;
	}

	/** Whether the dark has no hold on them. */
	public static boolean clean(Entity entity) {
		Damnation damned = Damnation.of(entity);
		return damned.pacts().isEmpty() && damned.sins().isEmpty() && !damned.master();
	}

	/** They have sworn to something else. All of it goes. */
	public static void forsake(ServerPlayer player) {
		if (!of(player).touched()) {
			return;
		}
		set(player, NONE);
		Spellbook book = Spellbook.of(player);
		for (Spell spell : Spell.ALL) {
			if (spell.isHoly()) {
				book = book.forget(spell);
			}
		}
		Spellbook.set(player, book);
		hearts(player);
		MagusSounds.play(player.level(), player.position(), MagusSounds.VOW_BREAK, 2, 0.7F);
		MagusNetworking.effect(player.level(), FxKind.HOLY, player, player.position(), Vec3.ZERO, 2);
		player.sendSystemMessage(Component.translatable("message.projectmagus.vow.forsaken").withStyle(ChatFormatting.DARK_RED));
	}

	/** Michael has given them his sword. */
	public static void bless(ServerPlayer player) {
		set(player, of(player).blessed(true));
		Spellbook.set(player, Spellbook.of(player).hallow(Spell.ARCHANGELS_SWORD));
		hearts(player);
	}

	/** For tests: as though the last slip were long ago. */
	public static void forgive(LivingEntity mage) {
		TRIALS.remove(mage);
	}
}
