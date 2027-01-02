package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.gloam.Bounty;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Hushed. They live in the trees, they hunt what they need, and they have been whispering for so long that they have
 * forgotten how to do anything else. They don't mind company. They do mind it bringing a torch.
 */
public class Hushed extends Monster {
	public enum Rank { CUB, STALKER, SEER }

	public enum Act {
		NONE(0, 0),
		/** A net, lobbed. There is a ring where it is going to come down. */
		NET(18, 16),
		/** One arrow. You can see where it is going for as long as it takes to draw the bow. */
		DRAW(26, 14),
		/** Moonlight, in three places, one after another. */
		BEAMS(24, 30),
		/** Mist over everybody on her side, and it does them good. */
		VEIL(34, 18);

		public final int wind, rest;

		Act(int wind, int rest) {
			this.wind = wind;
			this.rest = rest;
		}
	}

	public static final int FALLS = 24;
	public static final double BEAM = 1.9, NET = 2.2;
	private static final int WARNED = 70;
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(Hushed.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> ROUSED = SynchedEntityData.defineId(Hushed.class, EntityDataSerializers.BOOLEAN);

	private record Mark(Vec3 at, int when, boolean net) {
	}

	public final Rank rank;
	private final List<Mark> marks = new ArrayList<>();
	private int ticks;
	private int rest = 20;
	private int warned;
	private boolean struckFirst;
	private int strafe = 1;
	private Vec3 aim = Vec3.ZERO;

	// Client only.
	public int actSince;
	private int lastAct;

	public Hushed(EntityType<? extends Hushed> type, Level level, Rank rank) {
		super(type, level);
		this.rank = rank;
		xpReward = new int[]{5, 9, 18}[rank.ordinal()];
	}

	public static AttributeSupplier.Builder attributes(Rank rank) {
		int i = rank.ordinal();
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, new double[]{18, 30, 54}[i]).add(Attributes.MOVEMENT_SPEED, new double[]{0.29, 0.28, 0.23}[i]).add(Attributes.ARMOR, new double[]{0, 2, 4}[i]).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, 0);
		builder.define(ROUSED, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.8));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 14));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (who, level) -> who instanceof Player player && Gloam.here(level) && Gloam.loud(player)));
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	public boolean roused() {
		return entityData.get(ROUSED);
	}

	private void begin(Act act) {
		entityData.set(ACT, act.ordinal());
		ticks = 0;
		if (act != Act.NONE) {
			getNavigation().stop();
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && entityData.get(ACT) != lastAct) {
			lastAct = entityData.get(ACT);
			actSince = tickCount;
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		falling(level);
		LivingEntity foe = getTarget();
		if (foe != null && (!foe.isAlive() || foe instanceof Player player && (player.isCreative() || player.isSpectator()))) {
			setTarget(null);
			foe = null;
		}
		entityData.set(ROUSED, foe != null);
		if (foe == null) {
			warned = 0;
			struckFirst = false;
			if (act() != Act.NONE) {
				begin(Act.NONE);
			}
			return;
		}
		// Somebody has to be told once. After that it is their own lookout.
		if (!struckFirst && warned < WARNED) {
			if (warned++ == 0) {
				hush(level, foe);
			}
			getNavigation().stop();
			getLookControl().setLookAt(foe, 40, 40);
			if (warned == WARNED && foe instanceof Player player && !Gloam.loud(player)) {
				setTarget(null);
			}
			return;
		}
		if (SpellEngine.state(this).stagger > 0) {
			if (act() != Act.NONE && ticks < act().wind) {
				begin(Act.NONE);
				rest = 26;
			}
			getNavigation().stop();
			return;
		}
		ticks++;
		if (act() == Act.NONE) {
			shift(foe);
			if (--rest <= 0 && hasLineOfSight(foe)) {
				begin(switch (rank) {
					case CUB -> Act.NET;
					case STALKER -> Act.DRAW;
					case SEER -> random.nextFloat() < 0.35F && !level.getEntitiesOfClass(Hushed.class, getBoundingBox().inflate(13), e -> e != this && e.getHealth() < e.getMaxHealth()).isEmpty() ? Act.VEIL : Act.BEAMS;
				});
			}
			return;
		}
		Act act = act();
		getNavigation().stop();
		if (ticks < act.wind - 6) {
			getLookControl().setLookAt(foe, 40, 40);
			Vec3 to = foe.position().subtract(position());
			setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90);
			setYBodyRot(getYRot());
			aim = foe.getBoundingBox().getCenter().subtract(getEyePosition()).normalize();
		}
		if (act == Act.DRAW && ticks == act.wind - 6) {
			MagusNetworking.effect(level, FxKind.GLOAM, this, getEyePosition().add(0, -0.15, 0), aim.scale(26), 10);
		}
		if (ticks == act.wind) {
			loose(level, act, foe);
		}
		if (ticks >= act.wind + act.rest) {
			begin(Act.NONE);
			rest = 18 + random.nextInt(18);
		}
	}

	private void hush(ServerLevel level, LivingEntity foe) {
		MagusSounds.play(level, position(), MagusSounds.HUSH_WHISPER, 1.4F, rank == Rank.CUB ? 1.4F : 1);
		boolean first = level.getEntitiesOfClass(Hushed.class, getBoundingBox().inflate(16), e -> e != this && e.warned > 0).isEmpty();
		if (first && foe instanceof ServerPlayer player) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.hushed.warn." + random.nextInt(3)).withColor(0xB8D0C8));
		}
	}

	private void shift(LivingEntity foe) {
		double gap = distanceTo(foe);
		getLookControl().setLookAt(foe, 30, 30);
		if (random.nextInt(40) == 0) {
			strafe = -strafe;
		}
		double near = rank == Rank.CUB ? 5 : 9, far = rank == Rank.CUB ? 10 : 18;
		if (gap > far || !hasLineOfSight(foe)) {
			getNavigation().moveTo(foe, 1.1);
		} else {
			getNavigation().stop();
			getMoveControl().strafe(gap < near ? -0.7F : 0, 0.5F * strafe);
			setYRot(getYHeadRot());
		}
	}

	private void loose(ServerLevel level, Act act, LivingEntity foe) {
		switch (act) {
			case NET -> mark(level, foe.position().add(foe.getKnownMovement().multiply(1, 0, 1).scale(8)), 0, true);
			case DRAW -> {
				Vec3 from = getEyePosition().add(0, -0.15, 0);
				level.addFreshEntity(new DuskArrowEntity(level, this, from, aim, 1.9, 7, "dusk_arrow", 1));
				MagusSounds.play(level, from, MagusSounds.DUSK_ARROW, 1.4F, 1);
				// And gone.
				addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 34, 0, false, false));
				MagusNetworking.effect(level, FxKind.GLOAM, this, position(), Vec3.ZERO, 6);
				strafe = -strafe;
			}
			case BEAMS -> {
				for (int i = 0; i < 3; i++) {
					Vec3 ahead = foe.getKnownMovement().multiply(1, 0, 1).scale(6 + i * 9);
					mark(level, foe.position().add(ahead).add(random.triangle(0, 1.6) * i, 0, random.triangle(0, 1.6) * i), i * 9, false);
				}
			}
			case VEIL -> {
				for (Hushed near : level.getEntitiesOfClass(Hushed.class, getBoundingBox().inflate(13))) {
					near.heal(near.getMaxHealth() * 0.35F);
					if (near != this) {
						near.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 70, 0, false, false));
					}
					MagusNetworking.effect(level, FxKind.GLOAM, near, near.position(), Vec3.ZERO, 13);
				}
				MagusSounds.play(level, position(), MagusSounds.HUSH_WHISPER, 1.6F, 0.8F);
			}
			default -> {
			}
		}
	}

	private void mark(ServerLevel level, Vec3 at, int later, boolean net) {
		BlockPos pos = BlockPos.containing(at.x, at.y + 1.5, at.z);
		for (int i = 0; i < 7 && !level.getBlockState(pos.below()).isSolid(); i++) {
			pos = pos.below();
		}
		Vec3 on = new Vec3(at.x, pos.getY(), at.z);
		marks.add(new Mark(on, tickCount + FALLS + later, net));
		MagusNetworking.effect(level, FxKind.GLOAM, this, on, new Vec3(FALLS + later, net ? 1 : 0, 0), 11);
	}

	private void falling(ServerLevel level) {
		for (Mark mark : List.copyOf(marks)) {
			if (tickCount < mark.when) {
				continue;
			}
			marks.remove(mark);
			MagusNetworking.effect(level, FxKind.GLOAM, this, mark.at, new Vec3(mark.net ? 1 : 0, 0, 0), 12);
			MagusSounds.play(level, mark.at, mark.net ? MagusSounds.NET_LAND : MagusSounds.MOONBEAM, 1.2F, 1);
			double reach = mark.net ? NET : BEAM;
			for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(mark.at, mark.at).inflate(reach, 2.5, reach), e -> !(e instanceof Monster) && !(e instanceof GloamBeast) && SpellEngine.canHarm(this, e))) {
				if (near.position().subtract(mark.at).horizontalDistance() > reach + near.getBbWidth() / 2) {
					continue;
				}
				if (SpellEngine.strike(this, near, this, mark.net ? "hush_net" : "moonbeam", mark.net ? 2 : 6, Vec3.ZERO) && mark.net) {
					near.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3, false, true));
				}
			}
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && source.getEntity() instanceof Player) {
			struckFirst = true;
			for (Hushed near : level.getEntitiesOfClass(Hushed.class, getBoundingBox().inflate(18))) {
				near.struckFirst = true;
			}
		}
		return hurt;
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || getTarget() != null) {
			return super.mobInteract(player, hand);
		}
		if (player instanceof ServerPlayer visitor) {
			getLookControl().setLookAt(player);
			MagusSounds.play(visitor.level(), position(), MagusSounds.HUSH_WHISPER, 0.8F, rank == Rank.CUB ? 1.4F : 1);
			if (rank == Rank.SEER) {
				Bounty.talk(visitor);
			} else {
				boolean friend = Gloam.trusted(player);
				visitor.sendSystemMessage(Component.translatable("message.projectmagus.hushed." + rank.name().toLowerCase(Locale.ROOT) + "." + (friend ? 4 + random.nextInt(2) : random.nextInt(4))).withColor(0xB8D0C8));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!byPlayer) {
			return;
		}
		spawnAtLocation(level, new ItemStack(MagusItems.MOONFLAX, 1 + random.nextInt(rank == Rank.SEER ? 5 : 2)));
		if (random.nextFloat() < new float[]{0.05F, 0.15F, 0.5F}[rank.ordinal()]) {
			Essence[] some = {Essence.HART, Essence.HOUND, Essence.MOTH, Essence.MARE};
			spawnAtLocation(level, new ItemStack(MagusItems.ESSENCES.get(some[random.nextInt(4)])));
		}
		if (random.nextFloat() < new float[]{0.02F, 0.1F, 0.3F}[rank.ordinal()]) {
			spawnAtLocation(level, flopfleee.projectmagus.gear.WearItem.of(flopfleee.projectmagus.gear.Suit.HUSHED, random));
		}
		if (random.nextFloat() < 0.15F) {
			spawnAtLocation(level, new ItemStack(MagusItems.MEALS.get(flopfleee.projectmagus.item.Meal.CAKE)));
		}
		if (random.nextFloat() < new float[]{0.04F, 0.08F, 0.35F}[rank.ordinal()]) {
			spawnAtLocation(level, new ItemStack(MagusItems.PRESSED_PAGE));
		}
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return MagusSounds.HUSH_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MagusSounds.HUSH_HURT;
	}

	@Override
	public float getVoicePitch() {
		return rank == Rank.CUB ? 1.45F : rank == Rank.SEER ? 1.1F : 0.95F;
	}
}
