package flopfleee.projectmagus.item;

import com.mojang.serialization.Codec;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.ObjectSpells;
import flopfleee.projectmagus.magic.Spell;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Somebody else's spell, in a bottle. Use it to throw it back at them, now or next week. */
public class BottledSpellItem extends Item {
	private static final DataComponentType<String> CAUGHT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectMagus.id("caught_spell"),
			DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());

	public BottledSpellItem(Properties properties) {
		super(properties);
	}

	public static ItemStack of(Spell spell) {
		ItemStack stack = new ItemStack(MagusItems.BOTTLED_SPELL);
		stack.set(CAUGHT, spell.id());
		return stack;
	}

	/** Which spell is in it, or null if this isn't one or it is empty. */
	public static Spell caught(ItemStack stack) {
		String id = stack.get(CAUGHT);
		return id == null ? null : Spell.byId(id);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		Spell spell = caught(stack);
		if (spell == null) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer && ObjectSpells.castCaught(player, spell)) {
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public Component getName(ItemStack stack) {
		Spell spell = caught(stack);
		return spell == null ? super.getName(stack) : Component.translatable("item.projectmagus.bottled_spell.full", spell.title()).withColor(spell.colour);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable("item.projectmagus.bottled_spell.tooltip"), ChatFormatting.GRAY);
	}
}
