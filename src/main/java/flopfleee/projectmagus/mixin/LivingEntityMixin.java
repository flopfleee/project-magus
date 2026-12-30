package flopfleee.projectmagus.mixin;

import flopfleee.projectmagus.magic.Ringcraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Minecraft shoves overlapping bodies apart, which would stop anyone from jumping over anyone in a 2D match. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
	private void projectmagus$noShoving2d(CallbackInfoReturnable<Boolean> cir) {
		if (Ringcraft.fighting((LivingEntity) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
