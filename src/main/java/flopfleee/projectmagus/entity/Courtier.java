package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.hour.Favour;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.hour.Palace;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Somebody who came for the party. As far as they know, it's still going on. */
public class Courtier extends PathfinderMob {
	public static final int LOOKS = 4;
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Courtier.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DANCING = SynchedEntityData.defineId(Courtier.class, EntityDataSerializers.BOOLEAN);
	private int spoke = -100;
	// Client only.
	public float lived;

	public Courtier(EntityType<? extends Courtier> type, Level level) {
		super(type, level);
		if (!level.isClientSide()) {
			entityData.set(LOOK, random.nextInt(LOOKS));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(LOOK, 0);
		builder.define(DANCING, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7) {
			@Override
			public boolean canUse() {
				return !dancing() && super.canUse();
			}
		});
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 9));
		goalSelector.addGoal(6, new RandomLookAroundGoal(this));
	}

	public int look() {
		return Math.floorMod(entityData.get(LOOK), LOOKS);
	}

	public void look(int look) {
		entityData.set(LOOK, look);
	}

	public boolean dancing() {
		return entityData.get(DANCING);
	}

	public void dance(boolean dance) {
		entityData.set(DANCING, dance);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("Look", look());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(LOOK, in.getIntOr("Look", 0));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (Hour.running(level())) {
				lived++;
			}
			return;
		}
		if (tickCount == 2 && Hour.here(level()) && Palace.sort(Palace.room(getX()), Palace.room(getZ())) == Palace.Room.BALLROOM) {
			dance(position().subtract(Palace.middle(Palace.room(getX()), Palace.room(getZ()))).horizontalDistance() < 21);
		}
	}

	@Override
	protected boolean isImmobile() {
		return super.isImmobile() || !Hour.running(level());
	}

	@Override
	public void travel(Vec3 input) {
		if (Hour.running(level())) {
			super.travel(input);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (dancing() && Hour.here(level)) {
			// Round the room, and round each other, the way that it's done.
			Vec3 middle = Palace.middle(Palace.room(getX()), Palace.room(getZ())), off = position().subtract(middle).multiply(1, 0, 1);
			double r = Math.max(4, off.length());
			Vec3 to = middle.add(off.normalize().scale(r).yRot((float) (-0.09 / r)));
			move(net.minecraft.world.entity.MoverType.SELF, new Vec3(to.x - getX(), 0, to.z - getZ()));
			setYRot(getYRot() + 5);
			setYBodyRot(getYRot());
			setYHeadRot(getYRot());
		}
	}

	public void say(ServerPlayer player, String line) {
		player.sendSystemMessage(Component.translatable("message.projectmagus.court.line", getName(), Component.translatable("message.projectmagus.court." + line)).withColor(0xE8DCC0));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer visitor && tickCount - spoke > 10) {
			spoke = tickCount;
			if (!Hour.running(level())) {
				visitor.sendOverlayMessage(Component.translatable("hint.projectmagus.court.still").withColor(0xF0E0A8));
				return InteractionResult.SUCCESS;
			}
			MagusSounds.play(visitor.level(), position(), MagusSounds.MARKET_MURMUR, 0.8F, 1.1F + 0.08F * look());
			if (look() == 3 && random.nextInt(3) != 0) {
				say(visitor, "talk." + random.nextInt(6));
			} else {
				Favour.talk(visitor, this);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.getEntity() instanceof ServerPlayer player && tickCount - spoke > 20) {
			spoke = tickCount;
			MagusNetworking.effect(level, FxKind.HOUR, this, getBoundingBox().getCenter(), new Vec3(0.6, 1.9, 0), 4);
			if (Hour.running(level)) {
				say(player, "struck");
			}
		}
		return false;
	}

	@Override
	public boolean isPushable() {
		return Hour.running(level()) && !dancing();
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return !hasCustomName() && !isPersistenceRequired();
	}
}
