package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Who else is on the road. Footpads want what is in your pockets, and don't much care about you. Bailiffs want all of it, and
 * have a form. Trolls only want a penny, and think that is very reasonable, and it is.
 */
public class RoadMob extends StagedMob {
	public enum Kind { FOOTPAD, BAILIFF, TROLL }

	public static final int WINDING = 1, STRIKING = 2, RESTING = 3, CASTING = 4, FLEEING = 5, ASKING = 6, PAID = 7;
	public static final double STAMP = 2.6, CHAIN = 15, SLAM = 4.6;
	private static final int PAYS_FOR = 20 * 60 * 8;
	public final Kind kind;
	private final Map<UUID, Long> paid = new HashMap<>();
	private Vec3 mark = Vec3.ZERO;
	private int purse;
	private int around = 1;

	public RoadMob(EntityType<? extends RoadMob> type, Level level, Kind kind) {
		super(type, level);
		this.kind = kind;
		xpReward = new int[]{7, 18, 24}[kind.ordinal()];
		around = random.nextBoolean() ? 1 : -1;
	}

	public static AttributeSupplier.Builder attributes(Kind kind) {
		int i = kind.ordinal();
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, new double[]{28, 64, 120}[i]).add(Attributes.MOVEMENT_SPEED, new double[]{0.36, 0.27, 0.26}[i]).add(Attributes.ARMOR, new double[]{2, 10, 6}[i])
				.add(Attributes.FOLLOW_RANGE, 30).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.KNOCKBACK_RESISTANCE, new double[]{0, 0.6, 1}[i]);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(7, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
	}

	/** Called once it knows which one it is, which it doesn't when the goals are made. */
	private void settle() {
		if (kind != Kind.TROLL) {
			goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
			targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true, (who, level) -> !Crossing.safe(who)));
		}
	}

	private boolean settled;

	public int windup() {
		return switch (kind) {
			case FOOTPAD -> 13;
			case BAILIFF -> stage() == CASTING ? 26 : 24;
			case TROLL -> 28;
		};
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		if (!settled) {
			settled = true;
			settle();
		}
		super.customServerAiStep(level);
		ticks++;
		LivingEntity prey = getTarget();
		if (prey != null && Crossing.safe(prey)) {
			setTarget(null); // nobody does that sort of thing in the market
			prey = null;
		}
		if (prey == null || !prey.isAlive()) {
			if (kind == Kind.TROLL) {
				mind(level);
			} else if (stage() == FLEEING) {
				flee(level, level.getNearestPlayer(this, 24));
			} else if (stage() != ABOUT) {
				stage(ABOUT);
			}
			return;
		}
		if (SpellEngine.state(this).stagger > 0) {
			if (stage() == WINDING || stage() == CASTING) {
				stage(RESTING);
			}
			getNavigation().stop();
			return;
		}
		switch (kind) {
			case FOOTPAD -> rob(level, prey);
			case BAILIFF -> collect(level, prey);
			case TROLL -> brawl(level, prey);
		}
	}

	private void show(int what, Vec3 at, Vec3 more) {
		MagusNetworking.effect((ServerLevel) level(), FxKind.CROSSING, this, at, more, what);
	}

	private void say(ServerPlayer player, String line) {
		player.sendSystemMessage(Component.translatable("message.projectmagus.road." + line).withColor(0xE8D2A0));
	}

	// ------------------------------------------------------------------ footpads

	private void rob(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		switch (stage()) {
			case ABOUT -> {
				getLookControl().setLookAt(prey, 30, 30);
				if (ticks % 7 == 1) {
					// Never straight at anybody. It gives people time to hold on to things.
					Vec3 out = flat(prey.position(), position()).yRot(0.6F * around).scale(rest > 0 ? 5 : 1.5);
					Vec3 to = prey.position().add(out);
					getNavigation().moveTo(to.x, to.y, to.z, 1.1);
				}
				if (--rest <= 0 && gap < 4.2 && hasLineOfSight(prey)) {
					stage(WINDING);
					MagusSounds.play(level, position(), MagusSounds.FOOTPAD_SNICKER, 0.9F, 0.95F + random.nextFloat() * 0.1F);
				}
			}
			case WINDING -> {
				getNavigation().stop();
				if (ticks < windup() - 3) {
					face(prey.position(), 40);
					way = flat(position(), prey.position());
				}
				if (ticks >= windup()) {
					stage(STRIKING);
					setDeltaMovement(way.scale(0.95).add(0, 0.12, 0));
					needsSync = true;
				}
			}
			case STRIKING -> {
				if (sweep(level, position().add(way.scale(0.7)), 1, "footpad_knife", 6, way.scale(0.2), true)) {
					stage(RESTING);
				} else if (stage() == STRIKING && ticks > 7) {
					stage(RESTING);
				}
			}
			case FLEEING -> flee(level, prey);
			default -> {
				if (ticks > 16) {
					stage(ABOUT);
					rest = 14 + random.nextInt(22);
					around = -around;
				}
			}
		}
	}

	/** Takes some of it, and goes. */
	@Override
	protected void hit(ServerLevel level, LivingEntity who) {
		if (kind == Kind.BAILIFF && who instanceof ServerPlayer player && stage() == STRIKING) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false));
		}
		if (kind != Kind.FOOTPAD || !(who instanceof ServerPlayer player) || player.isCreative()) {
			return;
		}
		int take = Math.min(4 + random.nextInt(5), player.getInventory().countItem(MagusItems.PENNY));
		if (take <= 0) {
			return;
		}
		flopfleee.projectmagus.realm.Realms.take(player, MagusItems.PENNY, take);
		purse += take;
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.robbed", take).withColor(0xFF9070));
		MagusSounds.play(level, position(), MagusSounds.PENNY, 1.2F, 0.7F);
		stage(FLEEING);
	}

	private void flee(ServerLevel level, LivingEntity from) {
		if (from == null || ticks > 20 * 14) {
			if (from == null && ticks > 100 && !isPersistenceRequired()) {
				show(4, position(), Vec3.ZERO);
				discard(); // and that is the last that anybody sees of it
				return;
			}
			stage(ABOUT);
			return;
		}
		if (ticks % 8 == 1) {
			Vec3 to = position().add(flat(from.position(), position()).yRot((random.nextFloat() - 0.5F) * 1.2F).scale(9));
			getNavigation().moveTo(to.x, to.y, to.z, 1.35);
		}
	}

	// ------------------------------------------------------------------ bailiffs

	private void collect(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		switch (stage()) {
			case ABOUT -> {
				getLookControl().setLookAt(prey, 30, 30);
				getNavigation().moveTo(prey, 1);
				if (--rest <= 0 && hasLineOfSight(prey)) {
					if (gap < 3.6) {
						stage(WINDING);
					} else if (gap < CHAIN && random.nextInt(14) == 0) {
						stage(CASTING);
						MagusSounds.play(level, position(), MagusSounds.CHAIN_RATTLE, 1.3F, 1);
					}
				}
			}
			case WINDING -> {
				getNavigation().stop();
				face(prey.position(), ticks < 15 ? 20 : 0);
				if (ticks == 1) {
					mark = position();
				}
				if (ticks == 8) {
					face(prey.position(), 360);
					mark = position().add(ahead().scale(2.4));
					show(5, mark, new Vec3(STAMP, windup() - 8, 0));
				}
				if (ticks >= windup()) {
					stage(STRIKING);
					show(6, mark, new Vec3(STAMP, 0, 0));
					MagusSounds.play(level, mark, MagusSounds.SEAL_SLAM, 1.5F, 1.1F);
					sweep(level, mark, STAMP, "bailiff_stamp", 9, new Vec3(0, 0.3, 0), true);
				}
			}
			case CASTING -> {
				getNavigation().stop();
				Vec3 hand = position().add(0, 1.6, 0);
				if (ticks < windup() - 9) {
					face(prey.position(), 30);
					way = prey.getBoundingBox().getCenter().subtract(hand).normalize();
				}
				if (ticks == windup() - 9) {
					show(7, hand, way.scale(CHAIN));
				}
				if (ticks == windup()) {
					show(8, hand, way.scale(CHAIN));
					MagusSounds.play(level, position(), MagusSounds.CHAIN_RATTLE, 1.5F, 1.3F);
					for (double d = 1; d < CHAIN; d += 0.9) {
						for (LivingEntity near : near(hand.add(way.scale(d)).add(0, -1, 0), 0.7, 1.4)) {
							if (struck.add(near.getId()) && SpellEngine.strike(this, near, this, "bailiff_chain", 4, Vec3.ZERO)) {
								SpellEngine.impulse(near, position().subtract(near.position()).scale(0.16).add(0, 0.3, 0));
								ticks = 400;
								rest = 0;
								stage(ABOUT); // and then the stamp, if they let it
								return;
							}
						}
					}
				}
				if (ticks > windup() + 14) {
					stage(RESTING);
				}
			}
			default -> {
				if (ticks > 26) {
					stage(ABOUT);
					rest = 12 + random.nextInt(20);
				}
			}
		}
	}

	// ------------------------------------------------------------------ trolls

	/** It stays where it was put, in the middle of the bridge, and it asks nicely. */
	private void mind(ServerLevel level) {
		Player near = level.getNearestPlayer(this, 11);
		if (stage() == ASKING || stage() == PAID || stage() == ABOUT) {
			getNavigation().stop();
		}
		if (!(near instanceof ServerPlayer player) || player.isSpectator()) {
			if (stage() != ABOUT) {
				stage(ABOUT);
			}
			return;
		}
		boolean through = level.getGameTime() - paid.getOrDefault(player.getUUID(), -99999L) < PAYS_FOR;
		if (through) {
			if (stage() != PAID) {
				stage(PAID);
			}
			return;
		}
		face(player.position(), 8);
		if (stage() != ASKING) {
			stage(ASKING);
			say(player, "toll." + random.nextInt(3));
			MagusSounds.play(level, position(), MagusSounds.TROLL_GRUMBLE, 1.4F, 1);
			way = flat(position(), player.position());
		}
		// Getting past without paying is the one thing that it minds.
		if (!player.isCreative() && ticks > 30 && flat(position(), player.position()).dot(way) < -0.3) {
			say(player, "toll.past");
			setTarget(player);
			stage(ABOUT);
			rest = 10;
			MagusSounds.play(level, position(), MagusSounds.TROLL_GRUMBLE, 2, 0.75F);
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (kind != Kind.TROLL || getTarget() != null || !held.is(MagusItems.PENNY)) {
			return super.mobInteract(player, hand);
		}
		if (player instanceof ServerPlayer payer && payer.level().getGameTime() - paid.getOrDefault(player.getUUID(), -99999L) >= PAYS_FOR) {
			held.consume(1, player);
			paid.put(player.getUUID(), payer.level().getGameTime());
			purse++;
			say(payer, "toll.thanks." + random.nextInt(3));
			MagusSounds.play(payer.level(), position(), MagusSounds.PENNY, 1, 1);
			stage(PAID);
		}
		return InteractionResult.SUCCESS;
	}

	public void pay(Player player) {
		paid.put(player.getUUID(), level().getGameTime());
	}

	private void brawl(ServerLevel level, LivingEntity prey) {
		double gap = distanceTo(prey);
		switch (stage()) {
			case WINDING -> {
				getNavigation().stop();
				face(prey.position(), ticks < 18 ? 14 : 0);
				if (ticks == 10) {
					show(5, position(), new Vec3(SLAM, windup() - 10, 0));
				}
				if (ticks >= windup()) {
					stage(STRIKING);
					show(6, position(), new Vec3(SLAM, 1, 0));
					MagusSounds.play(level, position(), MagusSounds.FIRST_SLAM, 1.4F, 1.3F);
					for (LivingEntity near : near(position(), SLAM, 1.1)) {
						SpellEngine.strike(this, near, this, "troll_fists", 12, flat(position(), near.position()).scale(0.7).add(0, 0.55, 0));
					}
				}
			}
			case CASTING -> {
				// Whatever was nearest. It's usually part of the bridge.
				getNavigation().stop();
				face(prey.position(), 14);
				if (ticks == 22) {
					mark = prey.position().add(prey.getKnownMovement().multiply(1, 0, 1).scale(10));
					show(9, getEyePosition().add(0, 1, 0), mark);
					show(5, mark, new Vec3(2.4, 22, 0));
				}
				if (ticks == 44) {
					show(6, mark, new Vec3(2.4, 1, 0));
					MagusSounds.play(level, mark, MagusSounds.BOMB_LAND, 1.4F, 0.9F);
					sweep(level, mark, 2.4, "troll_rock", 9, new Vec3(0, 0.4, 0), false);
				}
				if (ticks > 54) {
					stage(RESTING);
				}
			}
			case STRIKING, RESTING -> {
				if (ticks > 30) {
					stage(ABOUT);
					rest = 10 + random.nextInt(16);
				}
			}
			default -> {
				if (stage() != ABOUT) {
					stage(ABOUT);
				}
				getLookControl().setLookAt(prey, 30, 30);
				getNavigation().moveTo(prey, 1.15);
				if (--rest <= 0 && hasLineOfSight(prey)) {
					if (gap < 3.8) {
						stage(WINDING);
					} else if (gap > 6 && random.nextInt(20) == 0) {
						stage(CASTING);
					}
				}
			}
		}
	}

	// ------------------------------------------------------------------ the rest of it

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		if (purse > 0) {
			spawnAtLocation(level, new ItemStack(MagusItems.PENNY, purse));
		}
		if (!byPlayer) {
			return;
		}
		switch (kind) {
			case FOOTPAD -> {
				spawnAtLocation(level, new ItemStack(MagusItems.PENNY, 1 + random.nextInt(4)));
				if (random.nextFloat() < 0.12F) {
					spawnAtLocation(level, new ItemStack(MagusItems.SMOKE_BOMB));
				}
				if (random.nextFloat() < 0.04F) {
					spawnAtLocation(level, WearItem.of(Wear.SLEIGHT_GLOVE, random));
				}
				if (random.nextFloat() < 0.05F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ARMS.get(Arm.MARKED_DECK)));
				}
			}
			case BAILIFF -> {
				spawnAtLocation(level, new ItemStack(MagusItems.PENNY, 4 + random.nextInt(6)));
				spawnAtLocation(level, new ItemStack(Items.PAPER, 1 + random.nextInt(3)));
				if (random.nextFloat() < 0.1F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ARMS.get(Arm.BAILIFFS_STAMP)));
				}
				if (random.nextFloat() < 0.2F) {
					spawnAtLocation(level, new ItemStack(MagusItems.ROAD_PAGE));
				}
			}
			case TROLL -> {
				spawnAtLocation(level, new ItemStack(MagusItems.PENNY, 8 + random.nextInt(9)));
				if (random.nextFloat() < 0.3F) {
					spawnAtLocation(level, WearItem.of(Suit.WAYFARER, random));
				}
				if (random.nextFloat() < 0.12F) {
					spawnAtLocation(level, WearItem.of(Wear.SEVEN_LEAGUE_BOOTS, random));
				}
			}
		}
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
		return kind == Kind.TROLL ? MagusSounds.TROLL_GRUMBLE : kind == Kind.BAILIFF ? MagusSounds.CHAIN_RATTLE : MagusSounds.FOOTPAD_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return getHurtSound(null);
	}

	@Override
	public float getVoicePitch() {
		return Mth.lerp(random.nextFloat(), 0.9F, 1.1F) * (isDeadOrDying() ? 0.75F : 1);
	}
}
