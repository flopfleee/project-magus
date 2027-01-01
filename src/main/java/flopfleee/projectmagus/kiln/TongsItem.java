package flopfleee.projectmagus.kiln;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Solenne's tongs. The only thing anybody should be picking any of it up with. */
public class TongsItem extends Item {
	public TongsItem(Properties properties) {
		super(properties);
	}

	/** It cools all the time, and shouldn't twitch every time that it does. */
	@Override
	public boolean allowComponentsUpdateAnimation(Player player, net.minecraft.world.InteractionHand hand, ItemStack before, ItemStack after) {
		return (Work.of(before) == null) != (Work.of(after) == null);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	/** Held against something: pouring, or warming. */
	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
		if (!(user instanceof ServerPlayer player)) {
			return;
		}
		HitResult hit = player.pick(player.blockInteractionRange(), 1, false);
		BlockPos pos = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : null;
		Work work = Work.of(stack);
		if (pos == null || work == null || !(level.getBlockEntity(pos) instanceof StationBlockEntity station) || !station.held(player, stack, work, getUseDuration(stack, user) - left)) {
			player.stopUsingItem();
		}
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
		Work work = Work.of(stack);
		if (work == null) {
			return;
		}
		if (owner.tickCount % 5 == 0) {
			Work.look(stack, work, level);
		}
		if (work.molten() && work.heat(level) < Work.MELTS - 120 && owner instanceof Player player) {
			// It has gone solid in the pot.
			Work.load(stack, null, level);
			Kiln.giveMetal(player, (int) work.metal());
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.forge.set").withStyle(ChatFormatting.GRAY));
		}
	}

	@Override
	public boolean canFitInsideContainerItems() {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		flopfleee.projectmagus.item.Lore.add(lines, Component.translatable("item.projectmagus.tongs.tooltip"), ChatFormatting.GRAY);
	}
}
