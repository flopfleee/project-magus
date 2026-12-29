package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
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

/** Teaches one spell for good, then crumbles. */
public class SpellScrollItem extends Item {
	public final Spell spell;

	public SpellScrollItem(Spell spell, Properties properties) {
		super(properties);
		this.spell = spell;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.SUCCESS;
		}
		Spellbook book = Spellbook.of(player);
		if (!book.awakened()) {
			serverPlayer.sendSystemMessage(Component.translatable("message.projectmagus.need_grimoire").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		if (book.knows(this.spell)) {
			serverPlayer.sendSystemMessage(Component.translatable("message.projectmagus.already_known", this.spell.title()).withStyle(ChatFormatting.GRAY));
			return InteractionResult.FAIL;
		}
		Spellbook.set(player, book.learn(this.spell));
		player.getItemInHand(hand).consume(1, player);
		MagusSounds.play(serverPlayer.level(), player.position(), MagusSounds.LEARN, 1.0F, 1.1F);
		serverPlayer.sendSystemMessage(Component.translatable("message.projectmagus.learnt", this.spell.title().copy().withColor(this.spell.colour)));
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(this.spell.tier.title());
		lines.accept(this.spell.text("desc").copy().withStyle(ChatFormatting.GRAY));
	}
}
