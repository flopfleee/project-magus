package flopfleee.projectmagus.kiln;

import flopfleee.projectmagus.ritual.MagusBlocks;
import flopfleee.projectmagus.ritual.Solid;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One of the places in a smithy where something gets done. They are all a good deal bigger than the block that they stand on. */
public class StationBlock extends BaseEntityBlock {
	public enum Kind {
		CRUCIBLE, WHEEL, BELLOWS, MOULD, HEARTH, ANVIL, TROUGH, RACK, DOOR;

		public static final Kind[] ALL = values();
		private Solid solid;

		/** What it is made of. The same numbers as it is drawn with, so if one of them changes the other has to. */
		public synchronized Solid solid() {
			if (solid == null) {
				Solid.Builder b = new Solid.Builder();
				switch (this) {
					// Most of it is down in the pit. It is full up, as far as anybody climbing on it is concerned.
					case CRUCIBLE -> b.model("forge_kettle", 1, 1, 1, -SUNK * 16).model("forge_hanger", 1, 1, 1, -SUNK * 16).box(-15, 5 - SUNK * 16, -15, 30, 28, 30);
					// The wheel never stays still, so it is as near as makes no difference to round.
					case WHEEL -> b.model("forge_wheel", "post").box(-13, 15.6, -5.5, 26, 10.8, 3).box(-9.2, 11.8, -5.5, 18.4, 18.4, 3).box(-5.4, 8, -5.5, 10.8, 26, 3);
					// Halfway through a breath.
					case BELLOWS -> {
						b.model("forge_bellows", 2.1, 1.9, 2.1, 0, "stand", "bag");
						for (int i = 0; i < 4; i++) {
							b.box(-16.8, 19, (-8 + 4.5 * i) * 2.1, 33.6, (18.5 - lidDrop(-5.75 + 4.5 * i)) * 1.9 - 19, 9.45);
						}
						for (int i = 0; i < 3; i++) {
							b.box(-2.1, (17 - lidDrop(-15 + 3.6 * i)) * 1.9, (-17 + 3.6 * i) * 2.1, 4.2, 5, 7.6);
						}
					}
					case MOULD -> b.model("forge_bed", 2, 2, 2, 0);
					case HEARTH -> b.model("forge_hearth", 1.7, HEARTH_TALL, 1.7, 0);
					case ANVIL -> b.model("forge_anvil", 1, StationBlockEntity.FACE * 16 / 15, 1, 0);
					case TROUGH -> b.model("forge_trough", 1.3, 1.15, 1.35, 0).box(-9.1, 2.3, -14.85, 18.2, 9.2, 29.7);
					case RACK -> b.model("forge_rack");
					// Only light. It can be touched, but it doesn't stop anybody.
					case DOOR -> b.box(-28, 14, -18, 56, 64, 2).box(-40, 24, -18, 80, 44, 2);
				}
				solid = b.build();
			}
			return solid;
		}

		/** How much lower the lid of the bellows is that far forward. It hangs down towards the handle. */
		private static double lidDrop(double z) {
			return 0.31 * (9 - z);
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** How far down in the pit the bottom of the crucible is, in blocks. The rim is low enough to see over. */
	public static final float SUNK = 1.58F;
	public static final float HEARTH_TALL = 16 / 14F;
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

	/** The block that it all happens in, from any of the ones that it is in, or null if that has gone. */
	private BlockPos core(BlockState state, BlockGetter level, BlockPos pos) {
		return !state.getValue(PART) ? pos : kind.solid().core(state.getValue(FACING), level, pos, state.setValue(PART, false));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		BlockPos core = core(state, level, pos);
		if (core == null) {
			return Shapes.empty();
		}
		BlockPos cell = pos.subtract(core);
		VoxelShape shape = kind.solid().at(state.getValue(FACING), cell);
		// Whatever is being worked on is there to be hit too.
		if (kind == Kind.ANVIL && level.getBlockEntity(core) instanceof StationBlockEntity station && station.work != null) {
			double size = Mth.lerp(station.work.done(), 0.72, 1) * 6, tall = station.work.tall() * 16;
			VoxelShape work = Solid.within(Solid.turned(new AABB(-size, StationBlockEntity.FACE * 16, -size * 0.8, size, StationBlockEntity.FACE * 16 + tall, size * 0.8), state.getValue(FACING)), cell);
			shape = Shapes.or(shape, work);
		}
		return shape;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		BlockPos core = kind == Kind.DOOR ? null : core(state, level, pos);
		return core == null ? Shapes.empty() : kind.solid().at(state.getValue(FACING), pos.subtract(core));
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
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof StationBlock block && block.core(state, level, pos) instanceof BlockPos core && level.getBlockEntity(core) instanceof StationBlockEntity station ? station : null;
	}

	/** Fills in the blocks that it reaches into, wherever there is nothing there already, and clears away any that it doesn't. */
	public static void fit(ServerLevel level, BlockPos core) {
		BlockState state = level.getBlockState(core);
		if (!(state.getBlock() instanceof StationBlock block) || state.getValue(PART)) {
			return;
		}
		block.kind.solid().fill(level, core, state.getValue(FACING), state.setValue(PART, true));
		for (BlockPos near : BlockPos.betweenClosed(core.offset(-2, -1, -2), core.offset(2, 1, 2))) {
			BlockState there = level.getBlockState(near);
			if (there.is(block) && there.getValue(PART) && block.core(there, level, near) == null) {
				level.setBlock(near, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}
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
