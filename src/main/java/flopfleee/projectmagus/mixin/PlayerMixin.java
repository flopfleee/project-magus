package flopfleee.projectmagus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.duel.Standing;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Puts a duellist's rank in front of their name: in chat, over their head, and wherever else their full name is shown. */
@Mixin(Player.class)
abstract class PlayerMixin {
	/** What they are wearing takes some of it, whatever it was. */
	@com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "actuallyHurt")
	private void projectmagus$soak(net.minecraft.server.level.ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> hurt) {
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && flopfleee.projectmagus.item.Meal.has((Player) (Object) this, flopfleee.projectmagus.item.Meal.STEAK)) {
			amount *= 0.5F;
		}
		boolean through = source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() == null;
		hurt.call(level, source, through ? amount : flopfleee.projectmagus.gear.Gear.soak((Player) (Object) this, source.getEntity() instanceof net.minecraft.world.entity.LivingEntity by ? by : null, amount));
	}

	@ModifyReturnValue(method = "getDisplayName", at = @At("RETURN"))
	private Component projectmagus$rank(Component name) {
		Standing standing = Standing.of((Player) (Object) this);
		return standing == null || !MagusConfig.get().rankTitles ? name : Component.empty().append(standing.rank().title()).append(" ").append(name);
	}
}
