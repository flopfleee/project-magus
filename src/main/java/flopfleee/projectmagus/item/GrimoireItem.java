package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.net.MagusNetworking;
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

/** Opening it for the first time wakes a player's magic and teaches the two survival basics: a dodge and a parry. */
public class GrimoireItem extends Item {
	public GrimoireItem(Properties properties) {
		super(properties);
	}

	/** Held up to a furnace that is hot enough, it opens something else. */
	@Override
	public InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
		var state = context.getLevel().getBlockState(context.getClickedPos());
		if (flopfleee.projectmagus.gloam.Gloam.oak(state) && context.getPlayer() instanceof Player seeker && !flopfleee.projectmagus.gloam.Gloam.here(context.getLevel())) {
			return !(seeker instanceof ServerPlayer one) || flopfleee.projectmagus.gloam.Gloam.knock(one, context.getClickedPos(), state) ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (state.is(net.minecraft.world.level.block.Blocks.DIRT_PATH) && context.getPlayer() instanceof Player walker && !flopfleee.projectmagus.crossing.Crossing.here(context.getLevel()) && flopfleee.projectmagus.crossing.Crossing.crossroads(context.getLevel(), context.getClickedPos())) {
			if (walker instanceof ServerPlayer one) {
				flopfleee.projectmagus.crossing.Crossing.knock(one, context.getClickedPos());
			}
			return InteractionResult.SUCCESS;
		}
		if (!state.is(net.minecraft.world.level.block.Blocks.BLAST_FURNACE) || !(context.getPlayer() instanceof Player player) || flopfleee.projectmagus.kiln.Kiln.here(context.getLevel())) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer guest) {
			flopfleee.projectmagus.kiln.Kiln.knock(guest, context.getClickedPos(), state);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer) {
			if (!Spellbook.of(player).awakened()) {
				Spellbook.set(player, Spellbook.of(player).learn(Spell.BLINK).learn(Spell.MIRROR_WARD));
				MagusSounds.play(serverPlayer.level(), player.position(), MagusSounds.LEARN, 1.0F, 1.0F);
				serverPlayer.sendSystemMessage(Component.translatable("message.projectmagus.awakened").withStyle(ChatFormatting.LIGHT_PURPLE));
				serverPlayer.sendSystemMessage(Component.translatable("message.projectmagus.kiln.rumour").withColor(0xFFB060));
			}
			flopfleee.projectmagus.lore.Pages.give(serverPlayer, 1, false); // it is in the front of every one of them
			MagusNetworking.send(serverPlayer, new MagusNetworking.OpenGrimoire());
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("item.projectmagus.grimoire.tooltip"), ChatFormatting.GRAY);
	}
}
