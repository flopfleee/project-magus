package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Keeps a copy of the top of the ladder for whoever is looking at it. */
public class BoardBlockEntity extends BlockEntity {
	public static final int ROWS = 8;
	private List<Ladder.Entry> top = List.of();
	private int seen = -1;

	public BoardBlockEntity(BlockPos pos, BlockState state) {
		super(MagusBlocks.BOARD_ENTITY, pos, state);
	}

	public List<Ladder.Entry> top() {
		return this.top;
	}

	void tick() {
		if (this.level.getGameTime() % 100 == 0) {
			BoardBlock.fit(this.level, getBlockPos(), getBlockState());
		}
		if (this.level.getGameTime() % 10 != 0) {
			return;
		}
		Ladder ladder = Ladder.of(this.level.getServer());
		if (ladder.version() == this.seen) {
			return;
		}
		this.seen = ladder.version();
		List<Ladder.Entry> now = ladder.sorted().stream().limit(ROWS).toList();
		if (!now.equals(this.top)) {
			this.top = now;
			setChanged();
			this.level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.top = input.read("top", Ladder.Entry.CODEC.listOf()).orElse(List.of());
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("top", Ladder.Entry.CODEC.listOf(), this.top);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
