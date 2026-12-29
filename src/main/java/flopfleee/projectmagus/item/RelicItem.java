package flopfleee.projectmagus.item;

import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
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
import net.minecraft.world.phys.Vec3;

/** An object strong enough to hold a Mythic spell. Use it to cast. */
public class RelicItem extends Item {
	public final Spell spell;

	public RelicItem(Spell spell, Properties properties) {
		super(properties);
		this.spell = spell;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.CONSUME; // no arm swing: the casting animation does that
		}
		if (!Spellbook.of(player).awakened()) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.projectmagus.need_grimoire").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		SpellEngine.tryCast(player, this.spell, Vec3.ZERO);
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(this.spell.tier.title().copy().append(": ").append(this.spell.title().copy().withColor(this.spell.colour)));
		lines.accept(this.spell.text("desc").copy().withStyle(ChatFormatting.GRAY));
		lines.accept(Component.translatable("item.projectmagus.relic.use", this.spell.mana).withStyle(ChatFormatting.DARK_PURPLE));
	}
}
