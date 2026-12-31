package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.BloodCircleEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Draws a circle on the ground with three hearts' worth of whoever is holding it. Used on the circle again, it asks. */
public class RitualKnifeItem extends Item {
	private static final float CUT = 6;

	public RitualKnifeItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		Vec3 clicked = context.getClickLocation();
		BloodCircleEntity circle = BloodCircleEntity.near(player, clicked);
		if (circle != null) {
			circle.consult(player);
			return InteractionResult.SUCCESS;
		}
		String problem = !Spellbook.of(player).awakened() ? "grimoire" : context.getClickedFace() != Direction.UP ? "floor" : !flat(player, context.getClickedPos().above()) ? "room"
				: player.getHealth() <= CUT + 1 && !player.hasInfiniteMaterials() ? "weak" : null;
		if (problem != null) {
			player.sendOverlayMessage(Component.translatable("message.projectmagus.blood." + problem).withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if (!player.hasInfiniteMaterials()) {
			player.setHealth(player.getHealth() - CUT);
		}
		BlockPos middle = context.getClickedPos().above();
		player.level().addFreshEntity(new BloodCircleEntity(player.level(), player, middle));
		MagusSounds.play(player.level(), clicked, MagusSounds.BLOOD_DRAW, 1.4F, 1);
		MagusNetworking.effect(player.level(), FxKind.HELL, player, player.position(), Vec3.ZERO, 6);
		player.sendOverlayMessage(Component.translatable("message.projectmagus.blood.drawn").withStyle(ChatFormatting.DARK_RED));
		return InteractionResult.SUCCESS;
	}

	/** Five candles have to be able to stand on it. */
	private static boolean flat(ServerPlayer player, BlockPos middle) {
		for (int[] at : BloodCircleEntity.POINTS) {
			BlockPos pos = middle.offset(at[0], 0, at[1]);
			var state = player.level().getBlockState(pos);
			if (!player.level().getBlockState(pos.below()).isFaceSturdy(player.level(), pos.below(), Direction.UP) || !state.canBeReplaced() && !(state.getBlock() instanceof net.minecraft.world.level.block.CandleBlock)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("item.projectmagus.ritual_knife.tooltip"), ChatFormatting.GRAY);
	}
}
