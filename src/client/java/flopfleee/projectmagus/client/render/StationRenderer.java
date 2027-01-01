package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.KilnFx;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.client.hud.ForgeHud;
import flopfleee.projectmagus.kiln.StationBlock;
import flopfleee.projectmagus.kiln.StationBlockEntity;
import flopfleee.projectmagus.kiln.Work;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Draws the stations of the Forge, and whatever is going on in them. */
class StationRenderer implements BlockEntityRenderer<StationBlockEntity, StationRenderer.State> {
	static class State extends BlockEntityRenderState {
		StationBlockEntity station;
		float yaw;
		float time;
		long now;
		Component advice;
	}

	private static final Consumer<GeoModel> STILL = m -> {
	};

	StationRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(StationBlockEntity station, State state, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(station, state, partial, camera, breaking);
		state.station = station;
		state.yaw = station.getBlockState().getValue(StationBlock.FACING).toYRot();
		state.now = station.getLevel().getGameTime();
		state.time = state.now % 240000 + partial;
		state.advice = ForgeHud.advice(station);
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	private static void solid(PoseStack poses, SubmitNodeCollector out, String model, int light, boolean glows, Consumer<GeoModel> pose) {
		Draw.model(poses, out, model, RenderTypes.entityCutout(ProjectMagus.id("textures/entity/" + model + ".png")), light, 0xFFFFFFFF, pose);
		if (glows) {
			Draw.model(poses, out, model, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + model + "_glow.png")), Draw.FULL_BRIGHT, 0xFFFFFFFF, pose);
		}
	}

	/** A flat thing, lying there. */
	private static void lay(PoseStack poses, SubmitNodeCollector out, net.minecraft.client.renderer.rendertype.RenderType type, float half, float from, float to, int argb) {
		Draw.geometry(poses, out, type, (pose, vc) -> {
			float z0 = Mth.lerp(from, -half, half);
			float z1 = Mth.lerp(to, -half, half);
			Draw.vertex(pose, vc, -half, 0, z0, 0, from, argb);
			Draw.vertex(pose, vc, half, 0, z0, 1, from, argb);
			Draw.vertex(pose, vc, half, 0, z1, 1, to, argb);
			Draw.vertex(pose, vc, -half, 0, z1, 0, to, argb);
		});
	}

	/** Metal that is running: a skin that never stops breaking up, with the hot stuff coming through it. */
	private static void molten(PoseStack poses, SubmitNodeCollector out, float half, float time, float heat, float alpha) {
		float bright = Mth.clamp((heat - 900) / 650, 0, 1);
		int tint = Draw.mix(0x9A4A34, 0xFFFFFF, bright);
		for (int i = 0; i < 2; i++) {
			float u = (i == 0 ? 0.0016F : -0.0031F) * time;
			float v = (i == 0 ? 0.0011F : 0.0023F) * time + 0.03F * Mth.sin(time * 0.02F + i);
			float span = i == 0 ? half * 0.9F : half * 1.3F;
			int argb = Draw.alpha(tint, i == 0 ? alpha : alpha * (0.35F + 0.5F * bright));
			Draw.geometry(poses, out, i == 0 ? MagusRenderTypes.haze("molten") : MagusRenderTypes.glow("molten_veins"), (pose, vc) -> {
				Draw.vertex(pose, vc, -half, 0, -half, u, v, argb);
				Draw.vertex(pose, vc, half, 0, -half, u + span, v, argb);
				Draw.vertex(pose, vc, half, 0, half, u + span, v + span, argb);
				Draw.vertex(pose, vc, -half, 0, half, u, v + span, argb);
			});
			poses.translate(0, 0.004, 0);
		}
	}

	@Override
	public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
		StationBlockEntity at = s.station;
		if (at == null) {
			return;
		}
		Vec3 here = Vec3.atBottomCenterOf(at.getBlockPos());
		Draw.begin(here.add(0, 1, 0), view.pos);
		int light = Math.max(s.lightCoords, 0);
		poses.pushPose();
		poses.translate(0.5, 0, 0.5);
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.pushPose();
		poses.scale(-1, -1, 1);
		switch (at.kind()) {
			case CRUCIBLE -> {
				solid(poses, out, "forge_crucible", light, true, STILL);
				if (!at.away()) {
					poses.translate(0, -14 / 16F, 0.5F / 16);
					solid(poses, out, "forge_pot", light, false, STILL);
					if (at.metal > 0 && at.melted < 1) {
						// Lumps of it, going down into what has already melted.
						float hot = Mth.clamp((at.heat - 300) / 1000, 0, 1);
						int many = Math.min(8, Mth.ceil(at.metal));
						Draw.model(poses, out, "forge_lumps", RenderTypes.entityCutout(ProjectMagus.id("textures/entity/forge_lumps.png")), light, 0xFF000000 | Draw.mix(0xFFFFFF, 0xFF9A50, hot), m -> {
							for (int i = 0; i < 8; i++) {
								var lump = m.bone("lump_" + i);
								lump.visible = i < many;
								lump.y += 5 * at.melted;
								lump.yRot = 0.4F * i + at.melted * (i % 2 == 0 ? 0.6F : -0.6F);
							}
						});
					}
				}
			}
			case BELLOWS -> {
				float since = s.now - at.pumped + (s.time - (float) Math.floor(s.time));
				float down = since < 6 ? since / 6 : Mth.clamp(1 - (since - 6) / 14, 0, 1);
				float open = 1 - 0.85F * down * down * (3 - 2 * down);
				solid(poses, out, "forge_bellows", light, false, m -> {
					m.bone("bag").yScale = 0.15F + 0.85F * open;
					m.bone("top").xRot = 0.34F * open - 0.04F;
					m.bone("top").y += 6 * (1 - open);
				});
			}
			case MOULD -> solid(poses, out, "forge_mould", light, false, m -> m.bone("sand").visible = at.packed);
			case HEARTH -> solid(poses, out, "forge_hearth", light, true, STILL);
			case ANVIL -> {
				poses.pushPose();
				poses.scale(1, StationBlockEntity.FACE * 16 / 15, 1);
				solid(poses, out, "forge_anvil", light, false, STILL);
				poses.popPose();
				if (at.work != null) {
					Work work = at.work;
					float heat = work.heat(at.getLevel());
					float done = work.done();
					float blow = Mth.clamp((s.now - at.struckAt) / 5F, 0, 1);
					poses.translate(0, -StationBlockEntity.FACE, 0);
					// It starts as a lump, and gets to where it is going a blow at a time.
					poses.scale(Mth.lerp(done, 0.72F, 1), work.tall() / work.stature() * (0.9F + 0.1F * blow), Mth.lerp(done, 0.72F, 1));
					poses.rotateDegrees(Axis.YP, (1 - done) * 14);
					int glow = KilnFx.glow(heat);
					String model = "work_" + work.piece().id();
					Draw.model(poses, out, model, RenderTypes.entityCutout(ProjectMagus.id("textures/entity/" + model + ".png")), heat > 560 ? Draw.FULL_BRIGHT : light, 0xFF000000 | glow, STILL);
				}
			}
			case TROUGH -> solid(poses, out, "forge_trough", light, false, STILL);
			case RACK -> solid(poses, out, "forge_rack", light, false, STILL);
			default -> {
			}
		}
		poses.popPose();

		// And everything that isn't made of anything.
		Quaternionf facing = new Quaternionf(view.orientation);
		switch (at.kind()) {
			case CRUCIBLE -> {
				if (at.fuel > 0) {
					float breath = 0.75F + 0.25F * Mth.sin(s.time * 0.2F);
					poses.pushPose();
					poses.translate(0, 0.94, 0);
					Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.62F, 0.5F, 0.55F + 0.3F * Mth.clamp((at.heat - 1000) / 700, 0, 1), s.time * 0.03F, 4, Draw.alpha(0xFF7A24, 0.85F * breath), Draw.alpha(0xFFD080, 0));
					poses.popPose();
				}
				if (!at.away() && at.metal > 0 && at.melted > 0.02F) {
					poses.pushPose();
					float full = 9.5F / 16 * at.metal / StationBlockEntity.FULL;
					poses.translate(0, 14 / 16F + 2.2F / 16 + full * Math.min(1, 0.25F + 0.75F * at.melted) + 0.006F * Mth.sin(s.time * 0.17F), 0);
					molten(poses, out, 0.315F, s.time, at.heat, Math.min(1, at.melted * 6));
					lay(poses, out, MagusRenderTypes.glow("glow"), 0.62F, 0, 1, Draw.alpha(KilnFx.glow(at.heat), 0.4F * Mth.clamp((at.heat - 900) / 500, 0, 1)));
					poses.popPose();
				}
			}
			case MOULD -> {
				poses.pushPose();
				poses.translate(0, 13.55F / 16, 0);
				var shape = "cast_" + at.piece.id();
				if (at.packed) {
					lay(poses, out, MagusRenderTypes.haze(shape), 0.46F, 0, 1, Draw.alpha(0x2A1A12, 0.85F));
					float filled = Math.min(1, at.fill / 100);
					if (filled > 0) {
						float heat = at.setting > 0 ? Mth.lerp(at.set(), 1400, 820) : at.poured;
						poses.translate(0, 0.006, 0);
						lay(poses, out, MagusRenderTypes.haze(shape), 0.46F, 0, filled, Draw.alpha(KilnFx.glow(heat), 1));
						poses.translate(0, 0.003, 0);
						lay(poses, out, MagusRenderTypes.haze(shape + "_hot"), 0.46F, 0, filled, Draw.alpha(0xFFFFFF, 1 - at.set()));
						poses.translate(0, 0.006, 0);
						lay(poses, out, MagusRenderTypes.glow(shape), 0.47F, 0, filled, Draw.alpha(0xFF8A30, 0.5F * (1 - at.set())));
					}
				} else {
					poses.translate(0, -2.8F / 16, 0);
					lay(poses, out, MagusRenderTypes.haze(shape), 0.46F, 0, 1, Draw.alpha(0xE8C890, 0.55F + 0.2F * Mth.sin(s.time * 0.1F)));
				}
				poses.popPose();
			}
			case ANVIL -> {
				Work work = at.work;
				if (work != null && !work.shaped() && work.heat(at.getLevel()) > Work.COLD) {
					// The bright spot is kept in the world's directions, not the anvil's.
					poses.pushPose();
					poses.rotateDegrees(Axis.YP, s.yaw - 180);
					poses.translate(at.spotX, StationBlockEntity.FACE + work.tall() + 0.02F, at.spotZ);
					float beat = 0.5F + 0.5F * Mth.sin(s.time * 0.35F);
					Draw.disc(poses, out, MagusRenderTypes.haze("orb"), 0.13F, 0, Draw.alpha(0x3A0E04, 0.55F));
					poses.translate(0, 0.005, 0);
					Draw.disc(poses, out, MagusRenderTypes.haze("ring"), 0.12F + 0.1F * beat, 0, Draw.alpha(0xFFFFFF, 1));
					Draw.disc(poses, out, MagusRenderTypes.glow("star"), 0.17F, s.time * 3, Draw.alpha(0xFFFFFF, 1));
					poses.popPose();
				}
			}
			case TROUGH -> {
				poses.pushPose();
				poses.translate(0, 10 / 16F + 0.008F * Mth.sin(s.time * 0.1F), 0);
				poses.scale(0.44F / 0.69F, 1, 1);
				lay(poses, out, MagusRenderTypes.haze("solid"), 0.69F, 0, 1, Draw.alpha(0x1E3A52, 0.88F));
				poses.translate(0, 0.01, 0);
				lay(poses, out, MagusRenderTypes.glow("wave"), 0.69F, 0, 1, Draw.alpha(0x7AB0D8, 0.25F));
				poses.popPose();
			}
			case DOOR -> {
				poses.pushPose();
				poses.translate(0, 2.9, -1.05);
				for (int i = 0; i < 3; i++) {
					Draw.panel(poses, out, MagusRenderTypes.glow(i == 1 ? "mandala_infernal" : "corona"), 2.6F - 0.5F * i, 2.9F - 0.5F * i, s.time * (i % 2 == 0 ? 0.7F : -1), Draw.alpha(i == 2 ? 0xFFD890 : 0xFF7A24, 0.8F));
				}
				poses.popPose();
			}
			default -> {
			}
		}
		poses.popPose();

		if (s.advice != null) {
			Font font = Minecraft.getInstance().font;
			poses.pushPose();
			// Lower when you are right up against it and looking down.
			float far = (float) view.pos.distanceTo(here.add(0, 1.3, 0));
			poses.translate(0.5, 1.25 + 0.5 * Mth.clamp((far - 2) / 3, 0, 1) + 0.04 * Mth.sin(s.time * 0.1F) + (at.kind() == StationBlock.Kind.CRUCIBLE ? 0.5 : 0), 0.5);
			poses.rotate(facing);
			// Big enough to read from across the bay, without filling the sky from up close.
			float size = 0.016F * Mth.clamp(far / 5.5F, 0.34F, 1.3F);
			poses.translate(0, 0, Math.min(0.7F, far * 0.2F));
			poses.scale(size, -size, size);
			out.submitText(poses, -font.width(s.advice) / 2F, 0, s.advice.getVisualOrderText(), false, Font.DisplayMode.NORMAL, Draw.FULL_BRIGHT, 0xFFFFE0A8, 0xB0140A08, 0);
			poses.popPose();
		}
	}
}
