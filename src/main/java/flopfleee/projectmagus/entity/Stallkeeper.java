package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.crossing.CardGame;
import flopfleee.projectmagus.crossing.Errands;
import flopfleee.projectmagus.crossing.Stock;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Somebody who has a stall at the night market, or is on the way to it. They come from wherever there's a crossroads, which is everywhere. */
public class Stallkeeper extends PathfinderMob implements Merchant {
	public enum Trade {
		/** Not selling anything. On the way to somewhere. */
		TRAVELLER,
		COOK, ALCHEMIST, CLOTHIER, BOOKSELLER, CARTOGRAPHER, CURIOS, EXCHANGE, GAMBLER, POSTMISTRESS;

		public static final Trade[] ALL = values();

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	private static final EntityDataAccessor<Integer> TRADE = SynchedEntityData.defineId(Stallkeeper.class, EntityDataSerializers.INT);
	private MerchantOffers offers;
	private long stocked = -999999;
	private Player customer;
	private int said;
	private float facing = Float.NaN;

	public Stallkeeper(EntityType<? extends Stallkeeper> type, Level level) {
		super(type, level);
		if (!level.isClientSide()) {
			entityData.set(TRADE, random.nextInt(Trade.ALL.length));
		}
	}

	public static AttributeSupplier.Builder attributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(TRADE, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.7) {
			@Override
			public boolean canUse() {
				return Float.isNaN(facing) && customer == null && super.canUse();
			}
		});
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 9));
		goalSelector.addGoal(6, new RandomLookAroundGoal(this));
	}

	public Trade trade() {
		return Trade.ALL[entityData.get(TRADE)];
	}

	public void trade(Trade trade) {
		entityData.set(TRADE, trade.ordinal());
		offers = null;
	}

	/** Puts them behind a counter, where they'll stay. */
	public void keep(Trade trade, float yaw) {
		trade(trade);
		facing = yaw;
		setPersistenceRequired();
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putInt("Trade", entityData.get(TRADE));
		if (!Float.isNaN(facing)) {
			out.putFloat("Stall", facing);
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		entityData.set(TRADE, Math.floorMod(in.getIntOr("Trade", 0), Trade.ALL.length));
		facing = in.getFloatOr("Stall", Float.NaN);
	}

	@Override
	public Component getName() {
		return hasCustomName() ? super.getName() : Component.translatable("entity.projectmagus.stallkeeper." + trade().id());
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (!Float.isNaN(facing) && customer == null) {
			getNavigation().stop();
			if (tickCount % 20 == 0) {
				setYRot(facing);
				setYBodyRot(facing);
			}
		}
	}

	public void say(ServerPlayer player, String line, Object... with) {
		player.sendSystemMessage(Component.translatable("message.projectmagus.stall.line", getName(), Component.translatable("message.projectmagus.stall." + line, with)).withColor(0xF0D8A0));
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive()) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer visitor) {
			getLookControl().setLookAt(player);
			MagusSounds.play(visitor.level(), position(), MagusSounds.MARKET_MURMUR, 0.9F, 0.8F + 0.05F * trade().ordinal());
			switch (trade()) {
				case TRAVELLER -> say(visitor, "traveller." + said++ % 8);
				case GAMBLER -> CardGame.sit(visitor, this);
				case POSTMISTRESS -> Errands.post(visitor, this);
				default -> {
					if (customer == null || customer == visitor || !customer.isAlive() || customer.distanceTo(this) > 10) {
						say(visitor, trade().id() + "." + said++ % 3);
						setTradingPlayer(visitor);
						openTradingScreen(visitor, getName(), 1);
					}
				}
			}
		}
		return InteractionResult.SUCCESS;
	}

	// ------------------------------------------------------------------ selling things

	@Override
	public void setTradingPlayer(Player player) {
		customer = player;
	}

	@Override
	public Player getTradingPlayer() {
		return customer;
	}

	@Override
	public MerchantOffers getOffers() {
		if (offers == null || level().getGameTime() - stocked > 20 * 60 * 20 || level().getGameTime() < stocked) {
			stocked = level().getGameTime();
			offers = level().isClientSide() ? new MerchantOffers() : Stock.of(trade(), random);
		}
		return offers;
	}

	@Override
	public void overrideOffers(MerchantOffers offers) {
		this.offers = offers;
	}

	@Override
	public void notifyTrade(MerchantOffer offer) {
		offer.increaseUses();
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.PENNY, 1, 1.1F);
	}

	@Override
	public void notifyTradeUpdated(ItemStack stack) {
	}

	@Override
	public int getVillagerXp() {
		return 0;
	}

	@Override
	public void overrideXp(int xp) {
	}

	@Override
	public boolean showProgressBar() {
		return false;
	}

	@Override
	public SoundEvent getNotifyTradeSound() {
		return MagusSounds.PENNY;
	}

	@Override
	public boolean isClientSide() {
		return level().isClientSide();
	}

	@Override
	public boolean stillValid(Player player) {
		return customer == player && isAlive() && distanceTo(player) < 9;
	}

	// ------------------------------------------------------------------ being left alone

	/** Nobody has ever managed to hurt one. They're somewhere else, and then they're back, and they've put the prices up. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.getEntity() instanceof ServerPlayer player && tickCount - said > 20) {
			MagusNetworking.effect(level, FxKind.CROSSING, this, position(), net.minecraft.world.phys.Vec3.ZERO, 4);
			if (random.nextInt(3) == 0) {
				say(player, "struck");
			}
		}
		return false;
	}

	@Override
	public boolean isPushable() {
		return Float.isNaN(facing);
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return Float.isNaN(facing) && !isPersistenceRequired();
	}
}
