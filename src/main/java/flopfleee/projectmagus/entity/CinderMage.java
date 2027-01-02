package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Cinderkin. They were in the Kiln when it shut, and they have been keeping the fires in ever since, because nobody came
 * to say that they could stop. Anybody with a book is a thief, until they have been shown otherwise.
 *
 * <p>They are mages, so they keep to the rule: everything that they do can be seen coming.
 */
public class CinderMage extends Monster {
	public enum Rank { ACOLYTE, WARDEN, WRIGHT }

	public enum Act {
		NONE(0, 0),
		/** One of them, or from a cinderwright, three. */
		BOLT(20, 14),
		/** A hammer, flat, round the front. */
		SWING(18, 22),
		/** Fire, straight up out of the ground, where you were. */
		PILLAR(16, 24),
		/** The same, in a line, coming this way. */
		FURROW(26, 34),
		/** Gets somebody else back on their feet. */
		KINDLE(36, 20);

		public final int wind, rest;

		Act(int wind, int rest) {
			this.wind = wind;
			this.rest = rest;
		}
	}

	public static final int FX_BURST = 50, FX_MARK = 51, FX_ERUPT = 52, FX_SWING = 53, FX_KINDLE = 54, FX_STEP = 55;
	/** How long a ring is on the ground for before anything comes out of it. */
	public static final int MARK = 24;
	public static final double ERUPTS = 1.7, SWINGS = 3.5;
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(CinderMage.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> CALM = SynchedEntityData.defineId(CinderMage.class, EntityDataSerializers.BOOLEAN);

	private record Mark(Vec3 at, int when) {
	}

	public final Rank rank;
	private final List<Mark> marks = new ArrayList<>();
	private int ticks;
	private int rest = 20;
	private int stepped;
	private int strafe = 1;
	private CinderMage patient;

	// Client only.
	public int actSince;
	private int lastAct;

	public CinderMage(EntityType<? extends CinderMage> type, Level level, Rank rank) {
		super(type, level);
		this.rank = rank;
		xpReward = new int[]{5, 10, 20}[rank.ordinal()];
		setPathfindingMalus(PathType.LAVA, -1);
		setPathfindingMalus(PathType.FIRE, 0);
		if (rank == Rank.WRIGHT) {
			setPathfindingMalus(PathType.DAMAGING_IN_NEIGHBOR, 0);
		}
	}

	public static AttributeSupplier.Builder attributes(Rank rank) {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, new double[]{18, 44, 64}[rank.ordinal()]).add(Attributes.MOVEMENT_SPEED, new double[]{0.27, 0.23, 0.22}[rank.ordinal()])
				.add(Attributes.ARMOR, new double[]{0, 8, 4}[rank.ordinal()]).add(Attributes.FOLLOW_RANGE, 26).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, rank == Rank.WARDEN ? 0.5 : 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, 0);
		builder.define(CALM, true);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.8));
		goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55));
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (who, level) -> !(who instanceof Player player) || !Kiln.trusted(player)));
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	/** Whether there is nobody here that it minds. */
	public boolean calm() {
		return entityData.get(CALM);
	}

	private void begin(Act act) {
		entityData.set(ACT, act.ordinal());
		ticks = 0;
		if (act != Act.NONE) {
			getNavigation().stop();
			MagusSounds.play((ServerLevel) level(), position(), MagusSounds.CINDER_CHANT, 1, (rank == Rank.ACOLYTE ? 1.45F : rank == Rank.WARDEN ? 0.75F : 1) * (0.95F + random.nextFloat() * 0.1F));
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() && entityData.get(ACT) != lastAct) {
			lastAct = entityData.get(ACT);
			actSince = tickCount;
		}
		if (!level().isClientSide()) {
			clearFire();
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		erupt(level);
		stepped = Math.max(0, stepped - 1);
		LivingEntity foe = getTarget();
		if (foe != null && (!foe.isAlive() || foe instanceof Player player && (player.isCreative() || player.isSpectator()))) {
			setTarget(null);
			foe = null;
		}
		entityData.set(CALM, foe == null);
		if (foe == null) {
			if (act() != Act.NONE) {
				begin(Act.NONE);
			}
			return;
		}
		if (SpellEngine.state(this).stagger > 0) {
			if (act() != Act.NONE && ticks < act().wind) {
				begin(Act.NONE); // which is the best time to hit any mage
				rest = 30;
			}
			getNavigation().stop();
			return;
		}
		ticks++;
		if (act() == Act.NONE) {
			move(level, foe);
			if (--rest <= 0 && hasLineOfSight(foe)) {
				choose(level, foe);
			}
			return;
		}
		Act act = act();
		getNavigation().stop();
		if (ticks < act.wind - 3) {
			getLookControl().setLookAt(act == Act.KINDLE && patient != null ? patient : foe, 30, 30);
			Vec3 to = foe.position().subtract(position());
			setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90);
			setYBodyRot(getYRot());
		}
		if (ticks == act.wind) {
			cast(level, act, foe);
		}
		if (ticks >= act.wind + act.rest) {
			begin(Act.NONE);
			rest = (rank == Rank.ACOLYTE ? 24 : 14) + random.nextInt(16);
		}
	}

	private void move(ServerLevel level, LivingEntity foe) {
		double gap = distanceTo(foe);
		getLookControl().setLookAt(foe, 30, 30);
		if (rank == Rank.WRIGHT && gap < 4.5 && stepped == 0) {
			stepAside(level, foe);
			return;
		}
		if (rank == Rank.WARDEN) {
			getNavigation().moveTo(foe, 1.15);
			return;
		}
		double near = rank == Rank.ACOLYTE ? 7 : 8, far = rank == Rank.ACOLYTE ? 13 : 15;
		if (random.nextInt(50) == 0) {
			strafe = -strafe;
		}
		if (gap > far || !hasLineOfSight(foe)) {
			getNavigation().moveTo(foe, 1);
		} else {
			getNavigation().stop();
			getMoveControl().strafe(gap < near ? -0.6F : 0, 0.4F * strafe);
			setYRot(getYHeadRot());
		}
	}

	private void choose(ServerLevel level, LivingEntity foe) {
		double gap = distanceTo(foe);
		switch (rank) {
			case ACOLYTE -> begin(Act.BOLT);
			case WARDEN -> {
				if (gap < SWINGS) {
					begin(Act.SWING);
				} else if (gap > 5 && gap < 17) {
					begin(Act.PILLAR);
				}
			}
			case WRIGHT -> {
				patient = level.getEntitiesOfClass(CinderMage.class, getBoundingBox().inflate(14), e -> e != this && e.isAlive() && e.getHealth() < e.getMaxHealth() * 0.6F).stream().findAny().orElse(null);
				begin(patient != null && random.nextFloat() < 0.6F ? Act.KINDLE : gap > 4 && random.nextFloat() < 0.5F ? Act.FURROW : Act.BOLT);
			}
		}
	}

	/** Gone, and there again a little further off. */
	private void stepAside(ServerLevel level, LivingEntity foe) {
		stepped = 130;
		Vec3 away = position().subtract(foe.position()).multiply(1, 0, 1).normalize();
		for (int i = 0; i < 12; i++) {
			Vec3 to = position().add(away.yRot((random.nextFloat() - 0.5F) * 2.4F).scale(6 + random.nextFloat() * 4));
			for (int up = 2; up >= -3; up--) {
				BlockPos at = BlockPos.containing(to).above(up);
				if (level.getBlockState(at.below()).isSolid() && level.getFluidState(at).isEmpty() && level.noCollision(this, getBoundingBox().move(Vec3.atBottomCenterOf(at).subtract(position())))) {
					MagusNetworking.effect(level, FxKind.KILN, this, position(), Vec3.ZERO, FX_STEP);
					teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
					MagusNetworking.effect(level, FxKind.KILN, this, position(), Vec3.ZERO, FX_STEP);
					MagusSounds.play(level, position(), MagusSounds.CINDER_BURST, 1, 0.7F);
					return;
				}
			}
		}
	}

	private Vec3 hand() {
		return getEyePosition().add(Vec3.directionFromRotation(0, getYRot()).scale(0.6)).add(0, -0.15, 0);
	}

	private void cast(ServerLevel level, Act act, LivingEntity foe) {
		Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
		switch (act) {
			case BOLT -> {
				Vec3 way = foe.getBoundingBox().getCenter().subtract(hand()).normalize();
				for (int i = rank == Rank.WRIGHT ? -1 : 0; i <= (rank == Rank.WRIGHT ? 1 : 0); i++) {
					level.addFreshEntity(new EmberEntity(level, this, hand(), way.yRot(i * 0.24F), rank == Rank.WRIGHT ? 6 : 4));
				}
				MagusSounds.play(level, position(), MagusSounds.CINDER_BOLT, 1.3F, rank == Rank.ACOLYTE ? 1.2F : 0.9F);
			}
			case SWING -> {
				MagusNetworking.effect(level, FxKind.KILN, this, position().add(0, 1, 0), new Vec3(getYRot(), SWINGS, 0), FX_SWING);
				MagusSounds.play(level, position(), MagusSounds.FORGE_CLANG, 1.1F, 0.7F);
				for (LivingEntity near : foes(level, position(), SWINGS)) {
					Vec3 to = near.position().subtract(position()).multiply(1, 0, 1);
					if (to.normalize().dot(ahead) < 0.1) {
						continue;
					}
					if (Wards.isParrying(near, position())) {
						Wards.parried(near, near.getEyePosition());
						SpellEngine.stagger(this, 45);
					} else {
						SpellEngine.strike(this, near, this, "cinder_hammer", 8, to.normalize().scale(0.8).add(0, 0.35, 0));
					}
				}
			}
			case PILLAR -> mark(level, foe.position().add(foe.getKnownMovement().multiply(1, 0, 1).scale(6)), 0);
			case FURROW -> {
				Vec3 way = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
				for (int i = 0; i < 7; i++) {
					mark(level, position().add(way.scale(2.2 + i * 2.2)), i * 4);
				}
			}
			case KINDLE -> {
				for (CinderMage near : level.getEntitiesOfClass(CinderMage.class, getBoundingBox().inflate(12), e -> e != this && e.isAlive())) {
					near.heal(near.getMaxHealth() * 0.4F);
					MagusNetworking.effect(level, FxKind.KILN, near, near.position(), Vec3.ZERO, FX_KINDLE);
				}
				MagusSounds.play(level, position(), MagusSounds.FORGE_LIGHT, 1.6F, 1.2F);
			}
			default -> {
			}
		}
	}

	private void mark(ServerLevel level, Vec3 at, int later) {
		// On whatever is there, and not inside it.
		BlockPos pos = BlockPos.containing(at.x, at.y + 1.5, at.z);
		for (int i = 0; i < 6 && !level.getBlockState(pos.below()).isSolid(); i++) {
			pos = pos.below();
		}
		Vec3 on = new Vec3(at.x, pos.getY(), at.z);
		marks.add(new Mark(on, tickCount + MARK + later));
		MagusNetworking.effect(level, FxKind.KILN, this, on, new Vec3(MARK + later, 0, 0), FX_MARK);
	}

	private void erupt(ServerLevel level) {
		for (Mark mark : List.copyOf(marks)) {
			if (tickCount < mark.when) {
				continue;
			}
			marks.remove(mark);
			MagusNetworking.effect(level, FxKind.KILN, this, mark.at, Vec3.ZERO, FX_ERUPT);
			MagusSounds.play(level, mark.at, MagusSounds.VENT_BLOW, 0.8F, 1.5F);
			for (LivingEntity near : foes(level, mark.at, ERUPTS)) {
				if (near.getY() < mark.at.y + 2.6 && SpellEngine.strike(this, near, this, "cinder_pillar", 6, new Vec3(0, 0.55, 0))) {
					near.igniteForSeconds(2);
				}
			}
		}
	}

	private List<LivingEntity> foes(ServerLevel level, Vec3 at, double range) {
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range, 2.5, range), e -> !(e instanceof Monster) && !(e instanceof KilnBeast) && SpellEngine.canHarm(this, e) && e.position().subtract(at).horizontalDistance() <= range + e.getBbWidth() / 2);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		Spell spell = source.typeHolder().unwrapKey().map(key -> Spell.byId(key.identifier().getPath())).orElse(null);
		if (spell != null && School.CINDER.spells.contains(spell)) {
			amount *= 0.6F; // they have been standing next to worse since they were born
		} else if (spell == Spell.FROST_FANGS || spell == Spell.TIDEBREAKER) {
			amount *= 1.5F;
		}
		return super.hurtServer(level, source, amount);
	}

	/** They will talk to somebody who has been where she used to work, and come back with what she left there. */
	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || getTarget() != null || !Kiln.trusted(player)) {
			return super.mobInteract(player, hand);
		}
		if (player instanceof ServerPlayer visitor) {
			getLookControl().setLookAt(player);
			String who = rank.name().toLowerCase(java.util.Locale.ROOT);
			visitor.sendSystemMessage(Component.translatable("message.projectmagus.cinderkin." + who + "." + random.nextInt(rank == Rank.WRIGHT ? 5 : 4)).withColor(0xFFC890));
			MagusSounds.play(visitor.level(), position(), MagusSounds.CINDER_CHANT, 0.7F, rank == Rank.ACOLYTE ? 1.6F : 0.9F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (!byPlayer) {
			return;
		}
		switch (rank) {
			case ACOLYTE -> {
				if (random.nextFloat() < 0.5F) {
					spawnAtLocation(level, new ItemStack(random.nextBoolean() ? MagusItems.EVEREMBER : MagusItems.CASTING_SAND));
				}
			}
			case WARDEN -> spawnAtLocation(level, new ItemStack(MagusItems.RAW_KILNSTEEL, 1 + random.nextInt(2)));
			case WRIGHT -> {
				spawnAtLocation(level, new ItemStack(MagusItems.EVEREMBER, 1 + random.nextInt(2)));
				if (random.nextFloat() < 0.25F) {
					List<Item> scrolls = School.CINDER.spells.stream().filter(MagusItems.SCROLLS::containsKey).map(MagusItems.SCROLLS::get).toList();
					if (!scrolls.isEmpty()) {
						spawnAtLocation(level, new ItemStack(scrolls.get(random.nextInt(scrolls.size()))));
					}
				}
			}
		}
		if (random.nextFloat() < new float[]{0.02F, 0.12F, 0.4F}[rank.ordinal()]) {
			spawnAtLocation(level, flopfleee.projectmagus.gear.WearItem.of(flopfleee.projectmagus.gear.Suit.CINDERKIN, random));
		}
		if (random.nextFloat() < new float[]{0.04F, 0.08F, 0.35F}[rank.ordinal()]) {
			spawnAtLocation(level, new ItemStack(MagusItems.SOOTY_PAGE));
		}
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return rank == Rank.WARDEN ? MagusSounds.METAL_HURT : MagusSounds.CINDER_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return MagusSounds.CINDER_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return rank == Rank.ACOLYTE ? 1.5F : rank == Rank.WARDEN ? 0.8F : 1;
	}
}
