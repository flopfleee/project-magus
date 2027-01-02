package flopfleee.projectmagus.gloam;

import flopfleee.projectmagus.kiln.StationBlock;
import flopfleee.projectmagus.ritual.Solid;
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

/** Vayle's loom, and the basin that the moon comes down into. */
public class GloamStation extends BaseEntityBlock {
	/** One of the blocks that it only reaches into. */
	public static final BooleanProperty PART = StationBlock.PART;
	private static final Solid LOOM = new Solid.Builder().model("vayles_loom", "frame", "cloth").build();
	private static final Solid BASIN = new Solid.Builder().model("moon_basin").box(-11, 5, -11, 22, 3.3, 22).build();
	public final boolean loom;

	public GloamStation(boolean loom, BlockBehaviour.Properties properties) {
		super(properties);
		this.loom = loom;
		registerDefaultState(stateDefinition.any().setValue(PART, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PART);
	}

	public Solid solid() {
		return loom ? LOOM : BASIN;
	}

	private BlockPos core(BlockState state, BlockGetter level, BlockPos pos) {
		return !state.getValue(PART) ? pos : solid().core(Direction.SOUTH, level, pos, state.setValue(PART, false));
	}

	/** Takes up the blocks that it reaches into. */
	public static void fit(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof GloamStation station && !state.getValue(PART)) {
			station.solid().fill(level, pos, Direction.SOUTH, state.setValue(PART, true));
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		BlockPos core = core(state, level, pos);
		return core == null ? Shapes.empty() : solid().at(Direction.SOUTH, pos.subtract(core));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return state.getValue(PART) ? null : new LoomEntity(pos, state);
	}

	private InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, ItemStack stack) {
		return core(state, level, pos) instanceof BlockPos core && level.getBlockEntity(core) instanceof LoomEntity loom ? loom.use(player, stack) : InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return hand == InteractionHand.MAIN_HAND ? use(state, level, pos, player, stack) : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return use(state, level, pos, player, ItemStack.EMPTY);
	}
}
