package flopfleee.projectmagus.mixin;

import com.mojang.serialization.Lifecycle;
import flopfleee.projectmagus.duel.Stage;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Minecraft calls any world with an extra dimension "experimental" and nags about backups. The 2D stage is an empty void, so it needn't. */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {
	@Inject(method = "checkStability", at = @At("HEAD"), cancellable = true)
	private static void projectmagus$stageIsStable(ResourceKey<LevelStem> key, LevelStem dimension, CallbackInfoReturnable<Lifecycle> cir) {
		if (key.identifier().equals(Stage.ID) || key.identifier().equals(flopfleee.projectmagus.kiln.Kiln.LEVEL.identifier())) {
			cir.setReturnValue(Lifecycle.stable());
		}
	}
}
