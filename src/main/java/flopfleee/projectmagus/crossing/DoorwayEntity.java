package flopfleee.projectmagus.crossing;

import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** There so that there's something to draw. A door needs more than one picture. */
public class DoorwayEntity extends BlockEntity {
	public DoorwayEntity(BlockPos pos, BlockState state) {
		super(MagusBlocks.DOORWAY_ENTITY, pos, state);
	}
}
