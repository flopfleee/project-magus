package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Charm;
import flopfleee.projectmagus.gear.Charms;
import flopfleee.projectmagus.gear.Gear;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** A ring or an amulet. Using it puts it on, and hands you back whatever you had on before. */
public class CharmItem extends Item {
	public CharmItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		Charm charm = Charm.of(stack);
		if (charm == null) {
			return InteractionResult.PASS;
		}
		if (!charm.set()) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.charm.unset").withColor(0xB8C8FF));
			return InteractionResult.FAIL;
		}
		if (player instanceof ServerPlayer wearer) {
			ItemStack was = Charms.wear(player, stack.copyWithCount(1));
			stack.shrink(1);
			if (!was.isEmpty()) {
				player.getInventory().placeItemBackInInventory(was.copy(), net.minecraft.util.Prediction.SERVER_ONLY);
			}
			MagusSounds.play(wearer.level(), player.position(), MagusSounds.VOW_BELL, 0.6F, 1.6F);
			wearer.sendOverlayMessage(Component.translatable("hint.projectmagus.charm.on", stack.isEmpty() ? Charms.of(player).get(charm.amulet()).getHoverName() : stack.getHoverName()).withColor(0xD8C8FF));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public Component getName(ItemStack stack) {
		Charm charm = Charm.of(stack);
		Component name = super.getName(stack);
		if (charm == null) {
			return name;
		}
		if (!charm.set()) {
			return Component.translatable("item.projectmagus.charm.unset", name).withColor(0x9AA0C0);
		}
		Component full = charm.essence() == flopfleee.projectmagus.gear.Essence.KIND ? name.copy().withColor(0xFFD0F0) : Component.translatable("item.projectmagus.made", charm.grade().title(), name).withColor(charm.grade().colour);
		return charm.level() == 0 ? full : Component.empty().append(full).append(Component.literal(" +" + charm.level()).withColor(0xFFD080));
	}

	private static void line(Consumer<Component> lines, String stat, float value, boolean share) {
		if (value > 0) {
			lines.accept(Component.translatable("stat.projectmagus." + stat, share ? String.format(Locale.ROOT, "%.1f%%", value * 100) : String.valueOf(Math.round(value))).withColor(0xB8C8FF));
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Charm charm = Charm.of(stack);
		if (charm == null) {
			return;
		}
		if (!charm.set()) {
			Lore.add(lines, Component.translatable("item.projectmagus.charm.unset.tooltip"), ChatFormatting.GRAY);
			return;
		}
		Gear.Stats stats = charm.stats();
		line(lines, "power", stats.power(), true);
		line(lines, "ward", stats.ward(), true);
		line(lines, "mana", stats.mana(), false);
		line(lines, "haste", stats.haste(), true);
		line(lines, "poise", stats.poise(), true);
		if (charm.amulet()) {
			Lore.add(lines, Component.translatable("amulet.projectmagus." + charm.essence().id()), ChatFormatting.LIGHT_PURPLE);
		}
		lines.accept(Component.translatable("item.projectmagus.charm.wear").withStyle(ChatFormatting.DARK_GRAY));
	}
}
