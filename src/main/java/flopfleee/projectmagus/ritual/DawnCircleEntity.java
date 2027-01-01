package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Grace;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A circle drawn in chalk, with four white candles round it. Kneel in it, and say what you mean to keep to. */
public class DawnCircleEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> RITE = SynchedEntityData.defineId(DawnCircleEntity.class, EntityDataSerializers.INT);

	public static final int WAITING = 0;
	public static final int RUNNING = 1;
	public static final int DONE = 2;
	public static final int BROKEN = 3;

	public static final int LENGTH = 130;
	public static final double RADIUS = 3;
	private static final int PATIENCE = 20 * 120;
	/** Where the candles go, from the middle. */
	public static final int[][] POINTS = {{0, -3}, {3, 0}, {0, 3}, {-3, 0}};

	public DawnCircleEntity(EntityType<? extends DawnCircleEntity> type, Level level) {
		super(type, level);
	}

	public DawnCircleEntity(ServerLevel level, LivingEntity owner, BlockPos middle) {
		this(MagusEntities.DAWN_CIRCLE, level);
		setup(owner, null, Vec3.atBottomCenterOf(middle), 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(RITE, 0);
	}

	public DawnRite rite() {
		return DawnRite.ALL[Math.clamp(this.entityData.get(RITE), 0, DawnRite.ALL.length - 1)];
	}

	public static DawnCircleEntity near(ServerPlayer player, Vec3 at) {
		return player.level().getEntitiesOfClass(DawnCircleEntity.class, new AABB(at, at).inflate(RADIUS + 1), e -> e.stage() <= RUNNING).stream().findFirst().orElse(null);
	}

	private static boolean white(BlockState state) {
		return state.is(Blocks.DYED_CANDLE.pick(DyeColor.WHITE)) && state.getValue(CandleBlock.LIT);
	}

	/** How many of the points have a lit white candle on them. */
	public int candles(ServerLevel level, boolean point) {
		int lit = 0;
		for (int[] at : POINTS) {
			BlockPos pos = blockPosition().offset(at[0], 0, at[1]);
			if (white(level.getBlockState(pos))) {
				lit++;
			} else if (point) {
				level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 12, 0.1, 0.25, 0.1, 0.004);
			}
		}
		return lit;
	}

	/** The chalk was used on it again. */
	public void consult(ServerPlayer player) {
		if (stage() != WAITING || getOwner() != player) {
			return;
		}
		int lit = candles(player.level(), true);
		if (lit < POINTS.length) {
			player.sendOverlayMessage(Component.translatable("message.projectmagus.dawn.candles", POINTS.length - lit).withColor(0xFFE9A8));
			return;
		}
		MagusNetworking.send(player, new MagusNetworking.OpenDawn(getId()));
	}

	/** @return why it can't begin, or null if it has */
	public String begin(ServerPlayer player, DawnRite rite) {
		if (stage() != WAITING || getOwner() != player || player.position().distanceTo(position()) > RADIUS + 3) {
			return "circle";
		}
		if (!Spellbook.of(player).awakened()) {
			return "grimoire";
		}
		String problem = rite.problem(player);
		if (problem != null) {
			return problem;
		}
		if (candles(player.level(), true) < POINTS.length) {
			return "unlit";
		}
		this.entityData.set(RITE, rite.ordinal());
		setStage(RUNNING);
		MagusNetworking.animate(player, "kneel");
		MagusSounds.play(player.level(), position(), MagusSounds.DAWN_CHOIR, 3, 1);
		return null;
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		switch (stage()) {
			case WAITING -> {
				if (this.tickCount > PATIENCE || owner == null || owner.isRemoved()) {
					discard();
				}
			}
			case RUNNING -> {
				if (!(owner instanceof ServerPlayer player) || !player.isAlive() || player.level() != level || player.position().subtract(position()).horizontalDistance() > RADIUS || candles(level, false) < POINTS.length) {
					setStage(BROKEN);
					MagusSounds.play(level, position(), MagusSounds.RITUAL_FAIL, 2, 1.2F);
					if (owner instanceof ServerPlayer player) {
						player.sendSystemMessage(Component.translatable("message.projectmagus.dawn.stopped").withStyle(ChatFormatting.GRAY));
						MagusNetworking.animate(player, "");
					}
				} else if (this.stageTick >= LENGTH) {
					complete(level, player);
				}
			}
			default -> {
				if (this.stageTick > 40) {
					discard();
				}
			}
		}
	}

	private void complete(ServerLevel level, ServerPlayer player) {
		DawnRite rite = rite();
		setStage(DONE);
		for (int[] at : POINTS) {
			BlockPos pos = blockPosition().offset(at[0], 0, at[1]);
			if (white(level.getBlockState(pos))) {
				level.setBlock(pos, level.getBlockState(pos).setValue(CandleBlock.LIT, false), Block.UPDATE_ALL);
			}
		}
		if (rite.problem(player) != null) {
			return;
		}
		String action = rite.action(player);
		rite.take(player);
		if (rite == DawnRite.ASCEND) {
			if (!flopfleee.projectmagus.heaven.Heaven.ascend(player)) {
				player.sendSystemMessage(Component.translatable("message.projectmagus.dawn.no.busy").withStyle(ChatFormatting.GRAY));
			}
			return;
		}
		if (rite == DawnRite.RENOUNCE) {
			Damnation.cleanse(player);
		} else if (action.equals("release")) {
			Grace.release(player, rite.vow);
		} else {
			Grace.swear(player, rite.vow);
		}
		SpellEngine.state(player).dirty = true;
		player.sendSystemMessage(Component.translatable("message.projectmagus.dawn." + action, rite.title()).withColor(0xFFF2C0));
		MagusNetworking.animate(player, "victory");
		MagusNetworking.effect(level, FxKind.HOLY, player, position(), new Vec3(rite.ordinal(), 0, 0), 7);
		MagusSounds.play(level, position(), MagusSounds.VOW_SWORN, 2.4F, 1);
	}
}
