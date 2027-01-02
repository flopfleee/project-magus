package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.item.GrimoireItem;
import flopfleee.projectmagus.item.VesselItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Both the Imbuing Altar and the pedestals round it: a stone that holds one thing. The altar also starts the ritual. */
public class PlinthBlock extends BaseEntityBlock {
	private static final VoxelShape ALTAR = Shapes.or(Block.column(16, 0, 3), Block.column(10, 3, 9), Block.column(14, 9, 13));
	private static final VoxelShape PEDESTAL = Shapes.or(Block.column(10, 0, 2), Block.column(6, 2, 11), Block.column(10, 11, 14));

	public final boolean altar;

	public PlinthBlock(boolean altar, BlockBehaviour.Properties properties) {
		super(properties);
		this.altar = altar;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return this.altar ? ALTAR : PEDESTAL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new PlinthBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof PlinthBlockEntity plinth)) {
			return InteractionResult.PASS;
		}
		if (this.altar && held.getItem() instanceof GrimoireItem) {
			if (player instanceof ServerPlayer serverPlayer) {
				RitualEntity.attempt(serverPlayer, pos, plinth);
			}
			return InteractionResult.SUCCESS;
		}
		if (held.isEmpty() || !plinth.item().isEmpty()) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (this.altar && !(held.getItem() instanceof VesselItem)) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendOverlayMessage(Component.translatable("message.projectmagus.ritual.vessel").withStyle(ChatFormatting.LIGHT_PURPLE));
			}
			return InteractionResult.SUCCESS;
		}
		if (!level.isClientSide()) {
			plinth.put(held.consumeAndReturn(1, player));
			level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1, 0.8F);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof PlinthBlockEntity plinth) || plinth.item().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide()) {
			if (RitualEntity.running(level, pos)) {
				return InteractionResult.FAIL; // it isn't yours to take back now
			}
			ItemStack taken = plinth.item();
			plinth.put(ItemStack.EMPTY);
			if (!player.getInventory().add(taken)) {
				player.drop(taken, false, net.minecraft.util.Prediction.SERVER_ONLY);
			}
			level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1, 0.8F);
		}
		return InteractionResult.SUCCESS;
	}
}
