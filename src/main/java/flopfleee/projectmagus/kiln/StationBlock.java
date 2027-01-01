package flopfleee.projectmagus.kiln;

import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One of the places in a smithy where something gets done. They are all a good deal bigger than the block that they stand on. */
public class StationBlock extends BaseEntityBlock {
	public enum Kind {
		CRUCIBLE(16), WHEEL(16), BELLOWS(16), MOULD(16), HEARTH(16), ANVIL(16), TROUGH(14), RACK(16), DOOR(16);

		public static final Kind[] ALL = values();
		private final VoxelShape shape;

		Kind(int tall) {
			this.shape = Block.box(0, 0, 0, 16, tall, 16);
		}

		/** Which of the blocks round it are really part of it. Everything here is bigger than one block. */
		public boolean covers(int dx, int dy, int dz) {
			int ax = Math.abs(dx), az = Math.abs(dz);
			return switch (this) {
				case CRUCIBLE -> ax <= 1 && az <= 1 && (dy == 0 || dy == -1);
				case MOULD -> ax <= 1 && az <= 1 && dy == 0;
				case WHEEL -> ax == 0 && az == 0 && dy == 1;
				case BELLOWS -> ax <= 1 && az <= 2 && (dy == 0 || dy == 1 && az <= 1);
				case HEARTH -> ax <= 1 && az <= 1 && dy == 0;
				case ANVIL -> ax == 1 && az == 0 && dy == 0;
				case TROUGH -> ax == 0 && az == 1 && dy == 0;
				case RACK -> ax <= 1 && az == 0 && dy >= 0 && dy <= 1;
				case DOOR -> false;
			};
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	private static final VoxelShape FACE = Block.box(0, 0, 0, 16, 12, 16);
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	/** One of the blocks that it only takes up, and not the one that it happens in. */
	public static final BooleanProperty PART = BooleanProperty.create("part");
	public final Kind kind;

	public StationBlock(Kind kind, BlockBehaviour.Properties properties) {
		super(properties);
		this.kind = kind;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, PART);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return kind.shape;
	}

	/** What is on the anvil stands up a little, and you have to be able to aim at the top of it. */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return kind == Kind.ANVIL && !state.getValue(PART) ? FACE : kind.shape;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) ? null : new StationBlockEntity(pos, state);
	}

	/** Which station somebody is looking at, whatever corner of it they are looking at. Null if it isn't one. */
	public static StationBlockEntity at(Level level, BlockPos pos) {
		if (!(level.getBlockState(pos).getBlock() instanceof StationBlock block)) {
			return null;
		}
		if (level.getBlockEntity(pos) instanceof StationBlockEntity station) {
			return station;
		}
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 1, 2))) {
			if (block.kind.covers(pos.getX() - near.getX(), pos.getY() - near.getY(), pos.getZ() - near.getZ()) && level.getBlockEntity(near) instanceof StationBlockEntity station && station.kind() == block.kind) {
				return station;
			}
		}
		return null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return state.getValue(PART) ? null : createTickerHelper(type, MagusBlocks.STATION_ENTITY, (l, pos, s, station) -> station.tick());
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		return at(level, pos) instanceof StationBlockEntity station ? station.use(player, stack, hit.getLocation()) : InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return at(level, pos) instanceof StationBlockEntity station ? station.use(player, ItemStack.EMPTY, hit.getLocation()) : InteractionResult.PASS;
	}
}
