package flopfleee.projectmagus.crossing;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The blocks out there that do something. */
public final class CrossBlocks {
	private CrossBlocks() {
	}

	/** Every crossroads has one, and it has been moved round by somebody with nothing better to do. */
	public static class Signpost extends Block {
		private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 48, 11);

		public Signpost(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer reader) {
				Crossing.read(reader, pos);
			}
			return InteractionResult.SUCCESS;
		}
	}

	/** What there is in the doorway. Walk into it. */
	public static class Doorway extends Block implements net.minecraft.world.level.block.EntityBlock {
		private static final VoxelShape SHAPE = Block.box(0, 0, 6, 16, 16, 10);

		public Doorway(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return SHAPE;
		}

		@Override
		public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new DoorwayEntity(pos, state);
		}

		@Override
		protected boolean skipRendering(BlockState state, BlockState next, net.minecraft.core.Direction side) {
			return next.is(this) || super.skipRendering(state, next, side);
		}
	}
}
