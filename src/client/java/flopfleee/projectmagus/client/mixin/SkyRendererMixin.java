package flopfleee.projectmagus.client.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import flopfleee.projectmagus.client.fx.Firmament;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.MoonPhase;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While Heavenfall has hold of the sun or the moon, draws it a pixel at a time, so it can come apart. The rest of the time it is left alone. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
	@Unique
	private static final int RIM = 4;
	@Unique
	private static final int QUADS = RIM + Firmament.BODY * Firmament.BODY;

	@Shadow
	@Final
	private TextureAtlas celestialsAtlas;

	@Shadow
	@Final
	private RenderSystem.AutoStorageIndexBuffer quadIndices;

	@Shadow
	protected abstract Matrix4f applyCelestialBodyTransform(PoseStack poseStack, float height, float scale);

	@Shadow
	protected abstract void drawCelestialBody(Supplier<String> label, RenderPass renderPass, GpuBufferSlice dynamicTransforms, GpuBuffer indexBuffer, GpuBuffer vertexBuffer, int baseVertex);

	/** The sun, then every phase of the moon, each cut into four strips of glow and sixty-four pixels. */
	@Unique
	private GpuBuffer projectmagus$pieces;

	@Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
	private void projectmagus$breakSun(RenderPass renderPass, float rainBrightness, PoseStack poseStack, CallbackInfo ci) {
		if (Firmament.touched(false)) {
			projectmagus$draw(renderPass, poseStack, 30, rainBrightness, 0);
			ci.cancel();
		}
	}

	@Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
	private void projectmagus$breakMoon(RenderPass renderPass, MoonPhase moonPhase, float rainBrightness, PoseStack poseStack, CallbackInfo ci) {
		if (Firmament.touched(true)) {
			projectmagus$draw(renderPass, poseStack, 20, rainBrightness, 1 + moonPhase.index());
			ci.cancel();
		}
	}

	@Inject(method = "close", at = @At("TAIL"))
	private void projectmagus$close(CallbackInfo ci) {
		if (this.projectmagus$pieces != null) {
			this.projectmagus$pieces.close();
			this.projectmagus$pieces = null;
		}
	}

	@Unique
	private void projectmagus$draw(RenderPass pass, PoseStack poses, float scale, float rain, int picture) {
		if (this.projectmagus$pieces == null) {
			this.projectmagus$pieces = projectmagus$cut();
		}
		float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Matrix4f whole = applyCelestialBodyTransform(poses, 100, scale);
		GpuBuffer indices = this.quadIndices.getBuffer(6);
		float halo = Firmament.halo(partial);
		int first = picture * QUADS;
		for (int i = 0; i < RIM; i++) {
			projectmagus$quad(pass, whole, new Vector4f(halo, halo, halo, rain), indices, first + i);
		}
		float unit = 2F / Firmament.PICTURE;
		for (int i = 0; i < Firmament.BODY * Firmament.BODY; i++) {
			Firmament.Pixel pixel = Firmament.pixel(i, partial);
			if (pixel.alpha() <= 0.01F) {
				continue;
			}
			float[] pivot = Firmament.pivot(i);
			Matrix4f moved = new Matrix4f(whole).translate((pivot[0] + pixel.x()) * unit, 0, (pivot[1] + pixel.y()) * unit).rotateY(pixel.turn()).scale(pixel.size(), 1, pixel.size()).translate(-pivot[0] * unit, 0, -pivot[1] * unit);
			projectmagus$quad(pass, moved, new Vector4f(pixel.red(), pixel.green(), pixel.blue(), rain * pixel.alpha()), indices, first + RIM + i);
		}
	}

	@Unique
	private void projectmagus$quad(RenderPass pass, Matrix4f at, Vector4f colour, GpuBuffer indices, int quad) {
		drawCelestialBody(() -> "Broken sky", pass, RenderSystem.getDynamicUniforms().writeTransform(at, colour), indices, this.projectmagus$pieces, quad * 4);
	}

	@Unique
	private GpuBuffer projectmagus$cut() {
		MoonPhase[] phases = MoonPhase.values();
		int all = (1 + phases.length) * QUADS * 4;
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(all * DefaultVertexFormat.POSITION_TEX.getVertexSize())) {
			BufferBuilder out = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX);
			projectmagus$cut(out, this.celestialsAtlas.getSprite(Identifier.withDefaultNamespace("sun")), false);
			for (MoonPhase phase : phases) {
				projectmagus$cut(out, this.celestialsAtlas.getSprite(Identifier.withDefaultNamespace("moon/" + phase.getSerializedName())), true);
			}
			try (MeshData mesh = out.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "Broken sky", 32, mesh.vertexBuffer());
			}
		}
	}

	@Unique
	private static void projectmagus$cut(BufferBuilder out, TextureAtlasSprite sprite, boolean turned) {
		int size = Firmament.PICTURE;
		int near = (size - Firmament.BODY) / 2;
		int far = near + Firmament.BODY;
		projectmagus$piece(out, sprite, turned, 0, 0, size, near);
		projectmagus$piece(out, sprite, turned, 0, far, size, size);
		projectmagus$piece(out, sprite, turned, 0, near, near, far);
		projectmagus$piece(out, sprite, turned, far, near, size, far);
		for (int y = near; y < far; y++) {
			for (int x = near; x < far; x++) {
				projectmagus$piece(out, sprite, turned, x, y, x + 1, y + 1);
			}
		}
	}

	/** One rectangle of the picture, in pixels. The moon's is drawn upside down, as the game itself does. */
	@Unique
	private static void projectmagus$piece(BufferBuilder out, TextureAtlasSprite sprite, boolean turned, int x1, int y1, int x2, int y2) {
		int[][] corners = {{x1, y1}, {x2, y1}, {x2, y2}, {x1, y2}};
		for (int[] corner : corners) {
			float x = (float) corner[0] / Firmament.PICTURE;
			float y = (float) corner[1] / Firmament.PICTURE;
			float u = turned ? 1 - x : x;
			float v = turned ? 1 - y : y;
			out.addVertex(x * 2 - 1, 0, y * 2 - 1).setUv(sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u, sprite.getV0() + (sprite.getV1() - sprite.getV0()) * v);
		}
	}
}
