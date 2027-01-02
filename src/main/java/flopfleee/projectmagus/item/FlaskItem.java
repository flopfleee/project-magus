package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Mana or health, straight away. They all share the one wait, whatever is in them, so nobody can stand there drinking. */
public class FlaskItem extends Item {
	public static final int WAIT = 25;
	public final int mana;
	public final float health;

	public FlaskItem(int mana, float health, Properties properties) {
		super(properties.stacksTo(8).component(DataComponents.CONSUMABLE, Consumables.defaultDrink().consumeSeconds(0.7F).hasConsumeParticles(false).build())
				.component(DataComponents.USE_COOLDOWN, new UseCooldown(WAIT, Optional.of(ProjectMagus.id("flask")))).usingConvertsTo(Items.GLASS_BOTTLE));
		this.mana = mana;
		this.health = health;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (level instanceof ServerLevel server) {
			if (mana > 0) {
				CasterState state = SpellEngine.state(entity);
				state.mana = Math.min(state.maxMana, state.mana + mana);
				state.dirty = true;
			}
			if (health > 0) {
				entity.heal(health);
			}
			MagusNetworking.effect(server, FxKind.GLOAM, entity, entity.position(), new Vec3(mana, health, 0), 44);
			MagusSounds.play(server, entity.position(), MagusSounds.LEARN, 0.5F, mana > 0 ? 1.5F : 1.2F);
		}
		return super.finishUsingItem(stack, level, entity);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept((mana > 0 ? Component.translatable("item.projectmagus.flask.mana", mana) : Component.translatable("item.projectmagus.flask.health", Math.round(health / 2))).withStyle(ChatFormatting.BLUE));
		lines.accept(Component.translatable("item.projectmagus.flask.wait", WAIT).withStyle(ChatFormatting.DARK_GRAY));
	}
}
