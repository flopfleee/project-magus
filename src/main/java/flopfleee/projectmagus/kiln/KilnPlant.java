package flopfleee.projectmagus.kiln;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What passes for a flower where nothing has ever been watered. It will grow on any sort of ground, so long as there is some. */
public class KilnPlant extends VegetationBlock {
	private final VoxelShape shape;

	/** @param wide and how tall, both in sixteenths of a block, and both as it is in the picture of it */
	public KilnPlant(int wide, int tall, BlockBehaviour.Properties properties) {
		super(properties);
		this.shape = Block.column(wide, 0, tall);
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return state.isFaceSturdy(level, pos, net.minecraft.core.Direction.UP);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shape.move(state.getOffset(pos)); // they don't all stand in the middle
	}
}
