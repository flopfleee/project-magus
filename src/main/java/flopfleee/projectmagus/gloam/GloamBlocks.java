package flopfleee.projectmagus.gloam;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The two blocks out there that do something when you touch them. */
public final class GloamBlocks {
	private GloamBlocks() {
	}

	/** Shows things as they are, for as long as it stays alight. */
	public static class Lantern extends Block {
		public static final BooleanProperty LIT = BlockStateProperties.LIT;
		public static final int BURNS = 20 * 24;
		/** How long it is before one will take again. */
		public static final int COLD = 20 * 9;
		private static final java.util.Map<BlockPos, Long> COOLING = new java.util.HashMap<>();

		private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 1, 14), Block.box(3, 1, 3, 13, 12, 13), Block.box(1, 12, 1, 15, 13.5, 15), Block.box(4, 13.5, 4, 12, 15, 12), Block.box(6.5, 15, 6.5, 9.5, 16, 9.5));

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}

		public Lantern(BlockBehaviour.Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(LIT, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(LIT);
		}

		public static boolean light(ServerLevel level, BlockPos pos) {
			BlockState state = level.getBlockState(pos);
			if (!(state.getBlock() instanceof Lantern) || state.getValue(LIT) || Math.abs(level.getGameTime() - COOLING.getOrDefault(pos, -1000L)) < BURNS + COLD) {
				return false;
			}
			level.setBlockAndUpdate(pos, state.setValue(LIT, true));
			COOLING.put(pos.immutable(), level.getGameTime());
			level.scheduleTick(pos, state.getBlock(), BURNS);
			MagusNetworking.effect(level, FxKind.GLOAM, null, Vec3.atCenterOf(pos), Vec3.ZERO, 4);
			MagusSounds.play(level, Vec3.atCenterOf(pos), MagusSounds.LANTERN_LIT, 2, 1);
			return true;
		}

		@Override
		protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
			if (state.getValue(LIT)) {
				level.setBlockAndUpdate(pos, state.setValue(LIT, false));
			}
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			return level instanceof ServerLevel server ? light(server, pos) ? InteractionResult.SUCCESS : InteractionResult.CONSUME : InteractionResult.SUCCESS;
		}
	}

	/** The way out, and it looks like a gap between two trees. */
	public static class Arch extends Block {
		private static final VoxelShape SHAPE = Block.box(0, 0, 6, 16, 16, 10);
		/** As much of the light as there is between the trees. */
		private static final int WIDE = 2, TALL = 7;

		public Arch(BlockBehaviour.Properties properties) {
			super(properties);
		}

		/** The whole of the gap is the way out, and not only the middle of the bottom of it. */
		public static void fit(Level level, BlockPos foot) {
			for (BlockPos at : BlockPos.betweenClosed(foot.offset(-WIDE, 0, 0), foot.offset(WIDE, TALL - 1, 0))) {
				if (level.getBlockState(at).isAir() && level.getBlockState(foot).getBlock() instanceof Arch) {
					level.setBlock(at, level.getBlockState(foot), Block.UPDATE_CLIENTS);
				}
			}
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer leaving) {
				Gloam.leave(leaving);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
