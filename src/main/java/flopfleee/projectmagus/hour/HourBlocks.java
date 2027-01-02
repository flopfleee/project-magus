package flopfleee.projectmagus.hour;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Blocks that depend on what time it is, and the ones that do something when you touch them. */
public final class HourBlocks {
	private HourBlocks() {
	}

	private static boolean running(BlockGetter level) {
		return level instanceof Level real && Hour.running(real);
	}

	/** Drawn by {@code HeldRenderer}, because it moves. */
	public static class HeldEntity extends BlockEntity {
		public HeldEntity(BlockPos pos, BlockState state) {
			super(MagusBlocks.HELD_ENTITY, pos, state);
		}
	}

	/** It was on its way down. As long as nobody starts the clock again, there's nothing to stop anybody standing on it. */
	public static class Held extends Block implements EntityBlock {
		public Held(BlockBehaviour.Properties properties) {
			super(properties);
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return running(level) ? Shapes.empty() : Shapes.block();
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return running(level) ? Shapes.empty() : Shapes.block();
		}

		@Override
		protected RenderShape getRenderShape(BlockState state) {
			return RenderShape.INVISIBLE;
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new HeldEntity(pos, state);
		}
	}

	/** Bars. They go up on the hour, and it never is. */
	public static class Gate extends Block implements EntityBlock {
		public static final BooleanProperty ALONG_X = BooleanProperty.create("along_x");

		public Gate(BlockBehaviour.Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(ALONG_X, true));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(ALONG_X);
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return running(level) ? Shapes.empty() : Shapes.block();
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return running(level) ? Shapes.empty() : Shapes.block();
		}

		@Override
		protected RenderShape getRenderShape(BlockState state) {
			return RenderShape.INVISIBLE;
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new HeldEntity(pos, state);
		}
	}

	/** Anything that has something to say about being touched. */
	public static class Touched extends Block {
		public enum What { COGWORK, COG_STAND, THRONE_GATE }

		private final What what;

		public Touched(What what, BlockBehaviour.Properties properties) {
			super(properties);
			this.what = what;
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (player instanceof ServerPlayer who) {
				Hour.touch(who, what, pos);
			}
			return InteractionResult.SUCCESS;
		}
	}
}
