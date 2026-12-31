package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A star drawn in somebody's own blood. With five black candles lit on its points it will listen. While it does, the sky
 * goes red for a long way round, everybody can hear it, and putting out one candle is enough to stop it.
 */
public class BloodCircleEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> RITE = SynchedEntityData.defineId(BloodCircleEntity.class, EntityDataSerializers.INT);

	public static final int WAITING = 0;
	public static final int RUNNING = 1;
	public static final int DONE = 2;
	public static final int BROKEN = 3;

	public static final int LENGTH = 300;
	public static final double RADIUS = 3.6;
	/** How far off people find out that it is happening. */
	public static final double HEARD = 160;
	private static final int PATIENCE = 20 * 120;
	private static final int BLEEDS = 50;
	/** Where the candles go, from the middle. */
	public static final int[][] POINTS = {{0, -3}, {3, -1}, {2, 2}, {-2, 2}, {-3, -1}};

	public BloodCircleEntity(EntityType<? extends BloodCircleEntity> type, Level level) {
		super(type, level);
	}

	public BloodCircleEntity(ServerLevel level, LivingEntity owner, BlockPos middle) {
		this(MagusEntities.BLOOD_CIRCLE, level);
		setup(owner, null, Vec3.atBottomCenterOf(middle), 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(RITE, 0);
	}

	public Rite rite() {
		return Rite.ALL[Math.clamp(this.entityData.get(RITE), 0, Rite.ALL.length - 1)];
	}

	public static BloodCircleEntity near(ServerPlayer player, Vec3 at) {
		return player.level().getEntitiesOfClass(BloodCircleEntity.class, new AABB(at, at).inflate(RADIUS + 1), e -> e.stage() <= RUNNING).stream().findFirst().orElse(null);
	}

	private static boolean black(BlockState state) {
		return state.is(Blocks.DYED_CANDLE.pick(DyeColor.BLACK)) && state.getValue(CandleBlock.LIT);
	}

	/** How many of the points have a lit black candle on them. */
	public int candles(ServerLevel level, boolean point) {
		int lit = 0;
		for (int[] at : POINTS) {
			BlockPos pos = blockPosition().offset(at[0], 0, at[1]);
			if (black(level.getBlockState(pos))) {
				lit++;
			} else if (point) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 16, 0.1, 0.25, 0.1, 0.004);
			}
		}
		return lit;
	}

	/** The knife was used on it again. Shows what can be asked for, or what is still missing. */
	public void consult(ServerPlayer player) {
		if (stage() != WAITING || getOwner() != player) {
			return;
		}
		int lit = candles(player.level(), true);
		if (lit < POINTS.length) {
			player.sendOverlayMessage(Component.translatable("message.projectmagus.blood.candles", POINTS.length - lit).withStyle(ChatFormatting.RED));
			return;
		}
		MagusNetworking.send(player, new MagusNetworking.OpenRites(getId()));
	}

	/** @return why it can't begin, or null if it has */
	public String begin(ServerPlayer player, Rite rite) {
		if (stage() != WAITING || getOwner() != player || player.position().distanceTo(position()) > RADIUS + 3) {
			return "circle";
		}
		if (!Spellbook.of(player).awakened() || !rite.open(player)) {
			return "closed";
		}
		if (candles(player.level(), true) < POINTS.length) {
			return "candles";
		}
		if (!rite.affordable(player)) {
			return "price";
		}
		rite.take(player);
		this.entityData.set(RITE, rite.ordinal());
		setStage(RUNNING);
		MagusNetworking.animate(player, "ritual");
		MagusSounds.play(player.level(), position(), MagusSounds.HELL_CHANT, 9, 1);
		for (ServerPlayer other : player.level().players()) {
			double far = other.position().distanceTo(position());
			if (other != player && far < HEARD) {
				Vec3 way = position().subtract(other.position());
				String compass = Math.abs(way.x) > Math.abs(way.z) ? way.x > 0 ? "east" : "west" : way.z > 0 ? "south" : "north";
				other.sendSystemMessage(Component.translatable("message.projectmagus.blood.heard", Math.round(far / 10) * 10, Component.translatable("compass.projectmagus." + compass)).withStyle(ChatFormatting.DARK_RED));
			}
		}
		return null;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		switch (stage()) {
			case WAITING -> {
				if (this.tickCount > PATIENCE || owner == null || owner.isRemoved()) {
					discard(); // it dries
				}
			}
			case RUNNING -> running(level, owner);
			default -> {
				if (this.stageTick > 40) {
					discard();
				}
			}
		}
	}

	private void running(ServerLevel level, LivingEntity owner) {
		if (!(owner instanceof ServerPlayer player) || !player.isAlive() || player.level() != level || player.position().subtract(position()).horizontalDistance() > RADIUS || candles(level, false) < POINTS.length) {
			fail(level, owner);
			return;
		}
		if (this.stageTick % BLEEDS == 0 && !player.hasInfiniteMaterials()) {
			if (player.getHealth() <= 2) {
				fail(level, owner); // there isn't enough left in them
				return;
			}
			player.setHealth(player.getHealth() - 1);
			MagusNetworking.effect(level, FxKind.HELL, player, player.position(), Vec3.ZERO, 6);
			MagusSounds.play(level, position(), MagusSounds.HELL_WHISPER, 1.4F, 0.8F + level.getRandom().nextFloat() * 0.3F);
		}
		if (this.stageTick >= LENGTH) {
			complete(level, player);
		}
	}

	private void complete(ServerLevel level, ServerPlayer player) {
		setStage(DONE);
		snuff(level);
		Rite rite = rite();
		if (rite.pact != null) {
			Damnation.promise(player, rite.pact);
			player.sendSystemMessage(Component.translatable("message.projectmagus.blood.sworn", rite.title()).withStyle(ChatFormatting.DARK_RED));
		} else if (rite == Rite.CLEANSING) {
			Damnation.cleanse(player);
			player.sendSystemMessage(Component.translatable("message.projectmagus.blood.cleansed"));
		}
		if (rite.shards > 0) {
			if (!Damnation.of(player).touched()) {
				Damnation.set(player, Damnation.of(player).stained(4)); // nobody comes away from it quite clean
			}
			player.spawnAtLocation(level, new ItemStack(MagusItems.HELL_SHARD, rite.shards));
		}
		SpellEngine.state(player).dirty = true;
		MagusNetworking.animate(player, "victory");
		MagusNetworking.effect(level, FxKind.HELL, this, position(), Vec3.ZERO, rite == Rite.CLEANSING ? 8 : 7);
		MagusSounds.play(level, position(), rite == Rite.CLEANSING ? MagusSounds.RITUAL_DONE : MagusSounds.HELL_CLAIM, 5, 1);
	}

	private void fail(ServerLevel level, LivingEntity owner) {
		setStage(BROKEN);
		snuff(level);
		MagusNetworking.effect(level, FxKind.HELL, this, position(), Vec3.ZERO, 9);
		MagusSounds.play(level, position(), MagusSounds.RITUAL_FAIL, 3, 0.7F);
		if (owner instanceof ServerPlayer player && player.isAlive()) {
			MagusNetworking.animate(player, "stagger");
			player.sendSystemMessage(Component.translatable("message.projectmagus.blood.broken").withStyle(ChatFormatting.RED));
		}
	}

	private void snuff(ServerLevel level) {
		for (int[] at : POINTS) {
			BlockPos pos = blockPosition().offset(at[0], 0, at[1]);
			if (black(level.getBlockState(pos))) {
				level.setBlock(pos, level.getBlockState(pos).setValue(CandleBlock.LIT, false), Block.UPDATE_ALL);
			}
		}
	}

	@Override
	public void purge() {
		// Dawnflare over the top of it is as good as a boot through a candle.
		if (stage() == RUNNING && level() instanceof ServerLevel level) {
			fail(level, getOwner());
		} else if (stage() == WAITING) {
			discard();
		}
	}
}
