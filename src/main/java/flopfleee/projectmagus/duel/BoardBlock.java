package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.MagusBlocks;
import flopfleee.projectmagus.kiln.StationBlock;
import flopfleee.projectmagus.ritual.Solid;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Duelling Board: the top of the {@link Ladder}, on a wall. One block, though the board itself is nearly three wide and two tall. */
public class BoardBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	/** One of the blocks that the board hangs across, and not the one that it hangs from. */
	public static final BooleanProperty PART = StationBlock.PART;
	private static final Solid SOLID = new Solid.Builder().box(-22, -8, 6, 44, 32, 2).build();

	public BoardBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction face = context.getClickedFace();
		return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		BlockPos core = core(state, level, pos);
		return core == null ? Shapes.empty() : SOLID.at(state.getValue(FACING), pos.subtract(core));
	}

	private static BlockPos core(BlockState state, BlockGetter level, BlockPos pos) {
		return !state.getValue(PART) ? pos : SOLID.core(state.getValue(FACING), level, pos, state.setValue(PART, false));
	}

	/** Takes up the rest of the wall that it covers, wherever that is empty. */
	static void fit(Level level, BlockPos pos, BlockState state) {
		SOLID.fill(level, pos, state.getValue(FACING), state.setValue(PART, true));
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		if (!state.getValue(PART) && level instanceof ServerLevel) {
			fit(level, pos, state);
		}
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		if (!state.getValue(PART)) {
			SOLID.clear(level, pos, state.getValue(FACING), state.setValue(PART, true));
		}
	}

	/** Breaking any bit of it takes the whole thing down. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (state.getValue(PART) && level instanceof ServerLevel && core(state, level, pos) instanceof BlockPos core) {
			level.destroyBlock(core, !player.hasInfiniteMaterials(), player);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
		return state.getValue(PART) ? List.of() : super.getDrops(state, params);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) ? null : new BoardBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() || state.getValue(PART) ? null : createTickerHelper(type, MagusBlocks.BOARD_ENTITY, (l, pos, s, board) -> board.tick());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer reader) {
			MagusNetworking.ladder(reader, true);
		}
		return InteractionResult.SUCCESS;
	}
}
