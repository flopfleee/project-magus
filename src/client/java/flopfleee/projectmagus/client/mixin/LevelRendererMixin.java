package flopfleee.projectmagus.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft draws clouds on top of particles and glowing effects, so a cloud in the distance cuts through a spell right
 * in front of you. This swaps the two round. Clouds still hide anything that is really behind them.
 * Optional, so a renderer mod that replaces this code just keeps its own order.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@WrapOperation(method = "executeClassicTransparency", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeTranslucentAfterTerrain(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void projectmagus$holdEffects(FeatureRenderDispatcher.PreparedFrame frame, RenderPass pass, Operation<Void> original, @Share("held") LocalRef<Runnable> held) {
		held.set(() -> original.call(frame, pass));
	}

	@WrapOperation(method = "executeClassicTransparency", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;render(Lnet/minecraft/client/renderer/state/level/WeatherRenderState;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void projectmagus$effectsAfterClouds(WeatherEffectRenderer weather, WeatherRenderState state, RenderPass pass, Operation<Void> original, @Share("held") LocalRef<Runnable> held) {
		if (held.get() != null) {
			held.get().run();
		}
		original.call(weather, state, pass);
	}
}
