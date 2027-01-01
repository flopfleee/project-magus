package flopfleee.projectmagus.client.fx;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import flopfleee.projectmagus.ProjectMagus;
import java.util.function.Function;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** Soft glowing and soft smoky textured quads. Neither writes depth, so layers stack without cutting each other out. */
public final class MagusRenderTypes {
	private static final RenderPipeline.Snippet FX = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
			.withVertexShader("core/entity")
			.withFragmentShader("core/entity")
			.withShaderDefine("ALPHA_CUTOUT", 0.004F)
			.withShaderDefine("EMISSIVE")
			.withShaderDefine("NO_OVERLAY")
			.withShaderDefine("NO_CARDINAL_LIGHTING")
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withCull(false)
			.withVertexBinding(0, DefaultVertexFormat.ENTITY)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.buildSnippet();

	private static final RenderPipeline GLOW = RenderPipelines.register(RenderPipeline.builder(FX)
			.withLocation(ProjectMagus.id("pipeline/glow"))
			.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build());
	private static final RenderPipeline HAZE = RenderPipelines.register(RenderPipeline.builder(FX)
			.withLocation(ProjectMagus.id("pipeline/haze"))
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build());
	/** For things so far away that fog has no business being in front of them. */
	private static final RenderPipeline.Snippet SKY = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET).withCull(false).withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false)).buildSnippet();
	private static final RenderPipeline SKY_HAZE = RenderPipelines.register(RenderPipeline.builder(SKY).withLocation(ProjectMagus.id("pipeline/sky_haze")).build());
	private static final RenderPipeline SKY_GLOW = RenderPipelines.register(RenderPipeline.builder(SKY).withLocation(ProjectMagus.id("pipeline/sky_glow")).withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING)).build());
	private static final RenderPipeline GLOW_PARTICLE = RenderPipelines.register(RenderPipeline.builder(RenderPipelines.PARTICLE_SNIPPET)
			.withLocation(ProjectMagus.id("pipeline/glow_particle"))
			.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build());

	public static final SingleQuadParticle.Layer GLOW_LAYER = new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, GLOW_PARTICLE, RenderPipelines.OIT_PARTICLE);

	private static final Function<Identifier, RenderType> GLOW_TYPE = Util.memoize(texture -> RenderType.create("projectmagus_glow",
			RenderSetup.builder(GLOW).setOitPipelines(RenderPipelines.OIT_ENERGY_SWIRL).withTexture("Sampler0", texture).createRenderSetup()));
	private static final Function<Identifier, RenderType> HAZE_TYPE = Util.memoize(texture -> RenderType.create("projectmagus_haze",
			RenderSetup.builder(HAZE).setOitPipelines(RenderPipelines.OIT_EYES).withTexture("Sampler0", texture).sortOnUpload().createRenderSetup()));

	private static final Function<Identifier, RenderType> SKY_HAZE_TYPE = Util.memoize(texture -> RenderType.create("projectmagus_sky_haze",
			RenderSetup.builder(SKY_HAZE).withTexture("Sampler0", texture).createRenderSetup()));
	private static final Function<Identifier, RenderType> SKY_GLOW_TYPE = Util.memoize(texture -> RenderType.create("projectmagus_sky_glow",
			RenderSetup.builder(SKY_GLOW).withTexture("Sampler0", texture).createRenderSetup()));

	private MagusRenderTypes() {
	}

	/** Adds light. Good for energy, runes and lightning. */
	public static RenderType glow(String texture) {
		return GLOW_TYPE.apply(ProjectMagus.id("textures/fx/" + texture + ".png"));
	}

	/** Ordinary see-through blending. Good for smoke and darkness. */
	public static RenderType haze(String texture) {
		return HAZE_TYPE.apply(ProjectMagus.id("textures/fx/" + texture + ".png"));
	}

	/** As {@link #haze} or {@link #glow}, with no fog in front of it. */
	public static RenderType sky(String texture, boolean glowing) {
		return (glowing ? SKY_GLOW_TYPE : SKY_HAZE_TYPE).apply(ProjectMagus.id("textures/fx/" + texture + ".png"));
	}

	/** The same, for one of the game's own textures. */
	public static RenderType sheet(Identifier texture) {
		return HAZE_TYPE.apply(texture);
	}

	public static void init() {
	}
}
