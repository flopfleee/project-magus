package flopfleee.projectmagus.gloam;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Vayle's loom, and the basin that the moon comes down into. */
public class GloamStation extends BaseEntityBlock {
	private static final VoxelShape LOOM = Block.box(-14, 0, 4, 30, 32, 12), BASIN = Block.box(-6, 0, -6, 22, 11, 22);
	public final boolean loom;

	public GloamStation(boolean loom, BlockBehaviour.Properties properties) {
		super(properties);
		this.loom = loom;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return loom ? LOOM : BASIN;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LoomEntity(pos, state);
	}

	private static InteractionResult use(Level level, BlockPos pos, Player player, ItemStack stack) {
		return level.getBlockEntity(pos) instanceof LoomEntity loom ? loom.use(player, stack) : InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return hand == InteractionHand.MAIN_HAND ? use(level, pos, player, stack) : InteractionResult.TRY_WITH_EMPTY_HAND;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		return use(level, pos, player, ItemStack.EMPTY);
	}
}
