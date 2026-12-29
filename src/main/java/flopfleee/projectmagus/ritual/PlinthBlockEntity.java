package flopfleee.projectmagus.ritual;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Remembers the one thing standing on an altar or pedestal. */
public class PlinthBlockEntity extends BlockEntity {
	private ItemStack item = ItemStack.EMPTY;

	public PlinthBlockEntity(BlockPos pos, BlockState state) {
		super(MagusBlocks.PLINTH, pos, state);
	}

	public ItemStack item() {
		return this.item;
	}

	public void put(ItemStack stack) {
		this.item = stack;
		setChanged();
		if (this.level != null) {
			this.level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.item = input.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		if (!this.item.isEmpty()) {
			output.store("item", ItemStack.CODEC, this.item);
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		if (this.level != null) {
			Containers.dropItemStack(this.level, pos.getX(), pos.getY() + 0.5, pos.getZ(), this.item);
		}
	}
}
