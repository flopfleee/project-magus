package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.ritual.DawnCircleEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.CandleBlock;

/** Draws a circle on the ground, for swearing vows in. Only under an open sky, and only while the sun is up. */
public class DawnChalkItem extends Item {
	public DawnChalkItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		DawnCircleEntity circle = DawnCircleEntity.near(player, context.getClickLocation());
		if (circle != null) {
			circle.consult(player);
			return InteractionResult.SUCCESS;
		}
		BlockPos middle = context.getClickedPos().above();
		String problem = !Spellbook.of(player).awakened() ? "grimoire" : context.getClickedFace() != Direction.UP ? "floor" : !flat(player, middle) ? "room"
				: !player.level().canSeeSky(middle) ? "sky" : !player.level().isBrightOutside() ? "night" : null;
		if (problem != null) {
			player.sendOverlayMessage(Component.translatable("message.projectmagus.dawn.no." + problem).withColor(0xFFE9A8));
			return InteractionResult.FAIL;
		}
		player.level().addFreshEntity(new DawnCircleEntity(player.level(), player, middle));
		context.getItemInHand().hurtAndBreak(1, player, context.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
		MagusSounds.play(player.level(), context.getClickLocation(), MagusSounds.CHALK, 1.2F, 1);
		player.sendOverlayMessage(Component.translatable("message.projectmagus.dawn.drawn").withColor(0xFFE9A8));
		return InteractionResult.SUCCESS;
	}

	/** Four candles have to be able to stand on it. */
	private static boolean flat(ServerPlayer player, BlockPos middle) {
		for (int[] at : DawnCircleEntity.POINTS) {
			BlockPos pos = middle.offset(at[0], 0, at[1]);
			var state = player.level().getBlockState(pos);
			if (!player.level().getBlockState(pos.below()).isFaceSturdy(player.level(), pos.below(), Direction.UP) || !state.canBeReplaced() && !(state.getBlock() instanceof CandleBlock)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("item.projectmagus.dawn_chalk.tooltip"), ChatFormatting.GRAY);
	}
}
