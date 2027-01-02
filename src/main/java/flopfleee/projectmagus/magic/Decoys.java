package flopfleee.projectmagus.magic;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.SoulEntity;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

/** Phantom Double: a false self stands where you stood while you slip away unseen. Hit it and it bursts. */
public final class Decoys {
	private static final String TAG = "projectmagus.decoy";
	private static final int LIFETIME = 100;
	private static final int UNSEEN_TICKS = 55;
	private static final double BURST_RADIUS = 3.2;

	private Decoys() {
	}

	public static boolean isDecoy(LivingEntity entity) {
		return entity.entityTags().contains(TAG);
	}

	public static void leave(CasterState state) {
		LivingEntity caster = state.caster;
		ServerLevel level = (ServerLevel) caster.level();
		if (state.decoy != null) {
			vanish(state);
		}
		Mannequin decoy = DuelManager.spawnMage(level, caster.position(), caster.getYRot(), "storm_caller", caster.getName().copy());
		if (caster instanceof ServerPlayer player) {
			decoy.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
		} else if (caster instanceof Titan titan && state.forcedTarget != null) {
			// It has no face of its own to leave behind, so it leaves yours.
			decoy.setCustomName(state.forcedTarget.getName().copy());
			if (state.forcedTarget instanceof ServerPlayer player) {
				decoy.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
			} else if (state.forcedTarget instanceof Mannequin mage) {
				decoy.setComponent(DataComponents.PROFILE, mage.getProfile());
			}
		} else if (caster instanceof Mannequin mage) {
			decoy.setComponent(DataComponents.PROFILE, mage.getProfile());
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot != EquipmentSlot.BODY && slot != EquipmentSlot.SADDLE) {
				decoy.setItemSlot(slot, caster.getItemBySlot(slot).copy());
			}
		}
		decoy.addTag(TAG);
		decoy.setXRot(caster.getXRot());
		state.decoy = decoy;
		state.decoyTicks = LIFETIME;
		SpellEngine.retarget(caster, decoy);
		MagusNetworking.animate(decoy, "stance");
		caster.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, UNSEEN_TICKS, 0, false, false));
		caster.addEffect(new MobEffectInstance(MobEffects.SPEED, UNSEEN_TICKS, 1, false, false));
		// Anything already hunting the caster falls for it.
		for (SoulEntity soul : level.getEntitiesOfClass(SoulEntity.class, caster.getBoundingBox().inflate(40), s -> s.getTarget() == caster)) {
			soul.chase(decoy);
		}
		for (Mob mob : level.getEntitiesOfClass(Mob.class, caster.getBoundingBox().inflate(32), m -> m.getTarget() == caster)) {
			mob.setTarget(decoy);
		}
		MagusSounds.play(level, caster.position(), MagusSounds.DOUBLE_VEIL, 1.1F, 1);
		MagusNetworking.effect(level, FxKind.DOUBLE, caster, caster.position(), Vec3.ZERO, 1);
	}

	/** Who an enemy thinks they are looking at. */
	public static LivingEntity seenAs(LivingEntity target) {
		CasterState state = SpellEngine.state(target);
		return state.decoy != null && !state.decoy.isRemoved() && target.hasEffect(MobEffects.INVISIBILITY) ? state.decoy : target;
	}

	/** Attacking gives you away. */
	static void reveal(CasterState state) {
		if (state.decoy != null && state.caster.hasEffect(MobEffects.INVISIBILITY)) {
			state.caster.removeEffect(MobEffects.INVISIBILITY);
			MagusNetworking.effect((ServerLevel) state.caster.level(), FxKind.DOUBLE, state.caster, state.caster.position(), Vec3.ZERO, 0.6F);
		}
	}

	static void tick(CasterState state) {
		if (state.decoy == null) {
			return;
		}
		if (state.decoy.isRemoved() || --state.decoyTicks <= 0) {
			vanish(state);
		}
	}

	static void forget(CasterState state) {
		if (state.decoy != null) {
			state.decoy.discard();
			state.decoy = null;
		}
	}

	private static void vanish(CasterState state) {
		if (!state.decoy.isRemoved()) {
			MagusNetworking.effect((ServerLevel) state.decoy.level(), FxKind.DOUBLE, null, state.decoy.position(), Vec3.ZERO, 0.6F);
			state.decoy.discard();
		}
		state.decoy = null;
	}

	/** Someone fell for it. */
	static void burst(Mannequin decoy) {
		if (decoy.isRemoved()) {
			return;
		}
		ServerLevel level = (ServerLevel) decoy.level();
		LivingEntity owner = SpellEngine.ownerOfDecoy(decoy);
		decoy.discard();
		Vec3 centre = decoy.getBoundingBox().getCenter();
		MagusSounds.play(level, centre, MagusSounds.DOUBLE_BURST, 1.5F, 1);
		MagusNetworking.effect(level, FxKind.DOUBLE_BURST, null, centre, Vec3.ZERO, 1);
		if (owner == null) {
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, decoy.getBoundingBox().inflate(BURST_RADIUS), e -> SpellEngine.canHarm(owner, e))) {
			Vec3 away = victim.getBoundingBox().getCenter().subtract(centre);
			if (SpellEngine.strike(owner, victim, owner, "phantom_double", 4, new Vec3(away.x, 0, away.z).normalize().scale(0.5).add(0, 0.3, 0))) {
				SpellEngine.stagger(victim, 18);
			}
		}
	}
}
