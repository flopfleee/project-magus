package flopfleee.projectmagus.item;

import flopfleee.projectmagus.entity.NoctharothEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Put it down somewhere dark, with room above it, and something comes to see who made it. */
public class EffigyItem extends Item {
	private static final int ROOM = 14;

	public EffigyItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedFace() == Direction.UP ? context.getClickedPos().above() : context.getClickedPos().relative(context.getClickedFace());
		String problem = null;
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			problem = "peaceful";
		} else if (!level.getEntitiesOfClass(NoctharothEntity.class, new AABB(pos).inflate(128)).isEmpty()) {
			problem = "already";
		} else if (level.getMaxLocalRawBrightness(pos) > 7) {
			problem = "bright";
		} else {
			for (int y = 0; y < ROOM; y++) {
				if (!level.getBlockState(pos.above(y)).getCollisionShape(level, pos.above(y)).isEmpty()) {
					problem = "room";
				}
			}
		}
		if (problem != null) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.effigy." + problem));
			return InteractionResult.FAIL;
		}
		Vec3 at = Vec3.atBottomCenterOf(pos).add(Vec3.directionFromRotation(0, player.getYRot()).scale(6));
		flopfleee.projectmagus.duel.GodBout.summon(level, at, player.getYRot() + 180, switch (level.getDifficulty()) {
			case EASY -> flopfleee.projectmagus.duel.Difficulty.EASY;
			case HARD -> flopfleee.projectmagus.duel.Difficulty.HARD;
			default -> flopfleee.projectmagus.duel.Difficulty.MEDIUM;
		});
		context.getItemInHand().consume(1, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("item.projectmagus.black_effigy.tooltip"), ChatFormatting.GRAY);
	}
}
