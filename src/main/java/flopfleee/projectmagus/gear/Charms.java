package flopfleee.projectmagus.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The two slots that the game hasn't got, and what each sort of amulet does for whoever is wearing it. None of it is any use against people. */
public final class Charms {
	/** @param ring what is on their finger. @param amulet what is round their neck */
	public record Worn(ItemStack ring, ItemStack amulet) {
		static final Worn NOTHING = new Worn(ItemStack.EMPTY, ItemStack.EMPTY);
		static final Codec<Worn> CODEC = RecordCodecBuilder.create(i -> i.group(ItemStack.OPTIONAL_CODEC.fieldOf("ring").forGetter(Worn::ring), ItemStack.OPTIONAL_CODEC.fieldOf("amulet").forGetter(Worn::amulet)).apply(i, Worn::new));
		static final StreamCodec<RegistryFriendlyByteBuf, Worn> STREAM = StreamCodec.composite(ItemStack.OPTIONAL_STREAM_CODEC, Worn::ring, ItemStack.OPTIONAL_STREAM_CODEC, Worn::amulet, Worn::new);

		public ItemStack get(boolean amulet) {
			return amulet ? this.amulet : ring;
		}
	}

	private static final AttachmentType<Worn> WORN = AttachmentRegistry.<Worn>builder().persistent(Worn.CODEC).copyOnDeath().syncWith(Worn.STREAM, AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("charms"));
	private static final int SHAKEN = 20 * 30, WOKEN = 20 * 60 * 10;
	private static final Map<UUID, Integer> SHRUGGED = new HashMap<>();
	private static final Map<UUID, Integer> SAVED = new HashMap<>();

	private record Prey(int id, int hits, int when) {
	}

	private static final Map<UUID, Prey> PREY = new HashMap<>();

	private Charms() {
	}

	static void init() {
		Charm.init();
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SHRUGGED.clear();
			SAVED.clear();
			PREY.clear();
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			if (source.getEntity() instanceof ServerPlayer killer && !Gear.person(dead) && has(killer, Essence.MOTH)) {
				CasterState state = SpellEngine.state(killer);
				state.mana = Math.min(state.maxMana, state.mana + 15);
				state.dirty = true;
			}
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((dying, source, amount) -> {
			if (!(dying instanceof ServerPlayer player) || !has(player, Essence.KIND) || source.getEntity() instanceof LivingEntity by && Gear.person(by) || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
				return true;
			}
			int now = player.level().getServer().getTickCount();
			if (SAVED.getOrDefault(player.getUUID(), -WOKEN) + WOKEN > now) {
				return true;
			}
			SAVED.put(player.getUUID(), now);
			player.setHealth(8);
			player.removeAllEffects();
			player.clearFire();
			player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 50, 4, false, false));
			MagusNetworking.effect(player.level(), FxKind.GLOAM, player, player.position(), Vec3.ZERO, 30);
			MagusSounds.play(player.level(), player.position(), MagusSounds.VOW_SWORN, 2, 1.3F);
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.charm.woken").withColor(0xFFD0F0));
			return false;
		});
	}

	public static Worn of(LivingEntity entity) {
		return entity instanceof Player player ? player.getAttachedOrElse(WORN, Worn.NOTHING) : Worn.NOTHING;
	}

	/** Whether somebody is wearing that sort of amulet, somewhere that it counts. */
	private static boolean has(Player player, Essence essence) {
		Charm charm = Charm.of(of(player).amulet);
		CasterState state = SpellEngine.peek(player);
		return charm != null && charm.essence() == essence && (state == null || !state.inArena);
	}

	/** Puts one on. @return whatever was there before */
	public static ItemStack wear(Player player, ItemStack stack) {
		Charm charm = Charm.of(stack);
		Worn worn = of(player);
		ItemStack was = worn.get(charm.amulet());
		player.setAttached(WORN, charm.amulet() ? new Worn(worn.ring, stack) : new Worn(stack, worn.amulet));
		return was;
	}

	/** Takes one off, and puts it in their pocket. */
	public static void remove(ServerPlayer player, boolean amulet) {
		Worn worn = of(player);
		ItemStack was = worn.get(amulet);
		if (was.isEmpty()) {
			return;
		}
		player.setAttached(WORN, amulet ? new Worn(worn.ring, ItemStack.EMPTY) : new Worn(ItemStack.EMPTY, worn.amulet));
		player.getInventory().placeItemBackInInventory(was.copy(), net.minecraft.util.Prediction.SERVER_ONLY);
	}

	// ------------------------------------------------------------------ what the amulets do

	/** They have just gone somewhere in a hurry. */
	static void moved(LivingEntity caster) {
		if (caster instanceof Player player && has(player, Essence.HART)) {
			player.addEffect(new MobEffectInstance(MobEffects.SPEED, 50, 1, false, false));
		}
	}

	/** The more often something has been bitten, the better it goes. */
	static float chase(LivingEntity caster, LivingEntity victim) {
		if (!(caster instanceof Player player) || Gear.person(victim) || !has(player, Essence.HOUND)) {
			return 1;
		}
		Prey prey = PREY.get(player.getUUID());
		int now = player.tickCount;
		int hits = prey == null || prey.id != victim.getId() || now - prey.when > 100 || now < prey.when ? 0 : Math.min(5, prey.hits + 1);
		PREY.put(player.getUUID(), new Prey(victim.getId(), hits, now));
		return 1 + 0.03F * hits;
	}

	/** One blow in every so many doesn't seem to have happened. */
	static float shrug(LivingEntity victim, LivingEntity by, float amount) {
		if (!(victim instanceof ServerPlayer player) || by == null || Gear.person(by) || amount < 2 || !has(player, Essence.MARE)) {
			return amount;
		}
		int now = player.level().getServer().getTickCount();
		if (SHRUGGED.getOrDefault(player.getUUID(), -SHAKEN) + SHAKEN > now) {
			return amount;
		}
		SHRUGGED.put(player.getUUID(), now);
		MagusNetworking.effect(player.level(), FxKind.GLOAM, player, player.position(), Vec3.ZERO, 31);
		return amount * 0.5F;
	}
}
