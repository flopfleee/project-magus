package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.HourFx;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.Courtier;
import flopfleee.projectmagus.entity.HourMob;
import flopfleee.projectmagus.entity.Mayfly;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.hour.HourBlocks;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/** Everybody in the palace. Their clocks stop when it does, so all of it goes by how long they have lived, and not by how long it has been. */
final class HourRenderer {
	private HourRenderer() {
	}

	private static float ease(float t, float from, float to) {
		return Draw.easeOut(Mth.clamp((t - from) / (to - from), 0, 1));
	}

	static class Guard extends DuskRenderer<HourMob> {
		private final String name;

		Guard(EntityRendererProvider.Context context, String name, float shadow) {
			super(context, shadow);
			this.name = name;
		}

		@Override
		int since(HourMob mob) {
			return 0;
		}

		@Override
		protected boolean affectedByCulling(HourMob mob) {
			return mob.kind != HourMob.Kind.COLOSSUS;
		}

		@Override
		public void extractRenderState(HourMob mob, State<HourMob> s, float partial) {
			super.extractRenderState(mob, s, partial);
			float more = mob.awake() ? partial - 1 : 0;
			s.age = mob.lived + more;
			s.stage = Math.max(0, mob.stageLived + more);
			if (!mob.awake()) {
				s.hurt = false;
			}
		}

		@Override
		public void submit(State<HourMob> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			HourMob mob = s.mob;
			if (mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			int stage = mob.stage();
			boolean coming = stage == HourMob.WINDING || stage == HourMob.CASTING || stage == HourMob.SWEEPING || stage == HourMob.LEAPING;
			float wind = coming ? Draw.easeOut(Mth.clamp(s.stage / (mob.windup() * 0.7F), 0, 1)) : 0;
			float strike = stage == HourMob.STRIKING || stage == HourMob.SWEPT ? Mth.clamp(s.stage / 2.5F, 0, 1) : stage == HourMob.RESTING ? Mth.clamp(1 - s.stage / 14, 0, 1) : 0;
			poses.pushPose();
			turn(s, poses);
			switch (mob.kind) {
				case HOURGUARD -> body(s, poses, out, name + (mob.red() ? "_red" : ""), 1, 1, m -> guard(m, s, stage, wind, strike));
				case ARCHER -> body(s, poses, out, name + (mob.red() ? "_red" : ""), 1, 1, m -> archer(m, s, stage, wind));
				case TOCK -> {
					poses.scale(1.05F, 1.05F, 1.05F);
					body(s, poses, out, name, 1, 1, m -> tock(m, s, stage, wind, strike));
				}
				case ECHO -> {
					poses.translate(0, -0.12 - 0.06 * Mth.sin(s.age * 0.07F), 0);
					body(s, poses, out, name, 0.8F, 0.72F, m -> echo(m, s, stage, wind));
				}
				case COLOSSUS -> body(s, poses, out, name, 0.75F + 0.25F * Mth.sin(s.age * 0.12F) + wind, 1, m -> colossus(m, s, stage, wind, strike));
			}
			poses.popPose();
			if (coming && mob.kind != HourMob.Kind.ECHO) {
				boolean big = mob.kind == HourMob.Kind.COLOSSUS;
				Vec3 at = Vec3.directionFromRotation(0, s.yaw).scale(mob.getBbWidth() * (big ? 0.35 : 0.9)).add(0, mob.getBbHeight() * (big ? 0.68 : 0.78), 0);
				float k = Mth.clamp(s.stage / mob.windup(), 0, 1);
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), new Quaternionf(view.orientation), at, (big ? 2.4F : mob.kind == HourMob.Kind.TOCK ? 0.5F : 0.8F) * Mth.sin(k * Mth.PI), s.age * 6, Draw.alpha(0xFFD080, 0.9F));
			}
			super.submit(s, poses, out, view);
		}

		private static void guard(GeoModel m, State<HourMob> s, int stage, float wind, float strike) {
			CrossRenderer.walk(m, s, 0.85F);
			m.bone("skirt").xRot = 0.15F * s.speed;
			m.bone("plume").xRot += 0.08F * Mth.sin(s.age * 0.12F) + 0.25F * s.speed;
			float k = Math.max(wind, strike);
			// Shield up, and the sword held level over the top of it.
			m.bone("arm_left").xRot = -0.85F + 0.35F * k;
			m.bone("fore_left").xRot = -0.55F;
			m.bone("fore_left").yRot = 0.5F;
			m.bone("arm_left").yRot = 0.35F - 0.5F * k;
			m.bone("arm_right").xRot = Mth.lerp(k, -0.55F + m.bone("arm_right").xRot * 0.4F, strike > 0 ? -0.95F : -2.75F);
			m.bone("fore_right").xRot = strike > 0 ? -0.25F : -0.5F - 0.35F * wind;
			m.bone("arm_right").zRot = 0.1F + 0.25F * wind;
			m.bone("sword").xRot = strike > 0 ? 0.35F : 0.1F - 0.5F * wind;
			m.bone("chest").xRot = 0.06F - 0.16F * wind + 0.4F * strike;
			m.bone("chest").yRot = -0.35F * wind + 0.4F * strike;
			m.bone("head").xRot -= m.bone("chest").xRot * 0.7F;
		}

		private static void archer(GeoModel m, State<HourMob> s, int stage, float wind) {
			CrossRenderer.walk(m, s, 0.85F);
			m.bone("skirt").xRot = 0.15F * s.speed;
			m.bone("plume").xRot += 0.08F * Mth.sin(s.age * 0.12F) + 0.25F * s.speed;
			float loose = stage == HourMob.RESTING ? Mth.clamp(1 - s.stage / 10, 0, 1) : 0, k = Math.max(wind, loose);
			m.bone("chest").yRot = -0.75F * k;
			m.bone("head").yRot += 0.75F * k;
			m.bone("arm_left").xRot = Mth.lerp(k, -0.35F + m.bone("arm_left").xRot * 0.5F, -1.5F);
			m.bone("arm_left").yRot = 0.75F * k;
			m.bone("fore_left").xRot = -0.05F;
			m.bone("bow").xRot = Mth.lerp(k, 0.5F, 1.5F);
			m.bone("arm_right").xRot = Mth.lerp(k, m.bone("arm_right").xRot, -1.45F);
			m.bone("arm_right").yRot = loose > 0 ? 0.5F : 0.2F * wind;
			m.bone("fore_right").xRot = loose > 0 ? -2.3F : -0.2F - 1.9F * wind;
		}

		private static void tock(GeoModel m, State<HourMob> s, int stage, float wind, float strike) {
			boolean rolling = stage == HourMob.STRIKING;
			m.bone("body").xRot = rolling ? s.stage * 0.9F : s.walk * 0.9F - 0.6F * wind * Mth.sin(s.age * 1.9F);
			m.bone("body").y += 0.5F * Math.abs(Mth.sin(s.walk * 1.4F)) * s.speed;
			for (int side = 0; side < 2; side++) {
				String n = side == 0 ? "left" : "right";
				for (int i = 0; i < 3; i++) {
					float step = Mth.sin(s.walk * 1.8F + i * 2.1F + side * Mth.PI);
					m.bone("leg_" + n + i).xRot = 0.6F * step * s.speed + 0.3F * (i - 1);
					m.bone("leg_" + n + i).zRot += (side == 0 ? 1 : -1) * 0.25F * Math.max(0, step) * s.speed;
				}
			}
			float bite = rolling ? 0 : 0.5F * wind + 0.12F * Math.max(0, Mth.sin(s.age * 0.35F));
			m.bone("jaw_left").yRot = -bite;
			m.bone("jaw_right").yRot = bite;
		}

		private static void echo(GeoModel m, State<HourMob> s, int stage, float wind) {
			m.bone("head").yRot = Mth.clamp(s.look, -60, 60) * Mth.DEG_TO_RAD;
			m.bone("skirt").xRot = 0.1F * Mth.sin(s.age * 0.08F) + 0.35F * s.speed;
			m.bone("chest").xRot = 0.1F + 0.15F * s.speed;
			m.bone("arm_right").zRot = 0.14F + 0.04F * Mth.sin(s.age * 0.06F);
			m.bone("arm_left").zRot = -0.14F - 0.04F * Mth.sin(s.age * 0.06F);
			if (stage == HourMob.CASTING) {
				float beat = s.stage < 12 ? 0 : ((s.stage - 12) % 8) / 8;
				m.bone("arm_right").xRot = -1.5F * wind + 0.5F * beat;
				m.bone("arm_left").xRot = -1.5F * wind + 0.5F * (1 - beat);
				m.bone("fore_right").xRot = m.bone("fore_left").xRot = -0.3F;
				m.bone("head").xRot = 0.2F;
			} else {
				m.bone("arm_right").xRot = -0.15F + 0.1F * Mth.sin(s.age * 0.05F);
				m.bone("arm_left").xRot = -0.15F - 0.1F * Mth.sin(s.age * 0.05F);
			}
		}

		/** Everything about it takes a while, and there's nothing that anybody could do to stop it. */
		private static void colossus(GeoModel m, State<HourMob> s, int stage, float wind, float strike) {
			float step = Mth.cos(s.walk * 0.32F) * s.speed;
			m.bone("leg_right").xRot = 0.55F * step;
			m.bone("leg_left").xRot = -0.55F * step;
			m.bone("shin_right").xRot = 0.45F * Math.max(0, -step) + 0.08F;
			m.bone("shin_left").xRot = 0.45F * Math.max(0, step) + 0.08F;
			m.bone("root").y += 1.2F * Math.abs(step);
			m.bone("tabard").xRot = -0.08F - 0.2F * Math.abs(step);
			m.bone("cape").xRot += 0.12F + 0.3F * s.speed + 0.03F * Mth.sin(s.age * 0.05F);
			m.bone("head").yRot = Mth.clamp(s.look, -40, 40) * Mth.DEG_TO_RAD;
			m.bone("chest").xRot = 0.08F + 0.015F * Mth.sin(s.age * 0.05F);
			m.bone("chest").zRot = 0.05F * step;
			// On its shoulder, more or less, with the other hand out for balance.
			float ar = -0.55F - 0.12F * step, az = 0.12F, ay = 0, fr = -1.15F, ma = 1.15F, al = -0.25F + 0.3F * step, alz = -0.16F, fl = -0.35F, ay2 = 0;
			if (stage == HourMob.WINDING || stage == HourMob.STRIKING) {
				float up = stage == HourMob.WINDING ? wind : 0, down = stage == HourMob.STRIKING ? 1 - ease(s.stage, 16, 30) : 0;
				float k = Math.max(up, down);
				ar = Mth.lerp(k, ar, down > 0 ? -0.95F : -2.75F);
				fr = Mth.lerp(k, fr, down > 0 ? -0.1F : -0.55F);
				ma = Mth.lerp(k, ma, down > 0 ? 0.42F : -0.35F);
				al = Mth.lerp(k, al, down > 0 ? -1.05F : -2.5F);
				alz = Mth.lerp(k, alz, 0.3F);
				ay2 = 0.45F * k;
				fl = -0.35F;
				m.bone("chest").xRot = 0.08F - 0.3F * up + 0.55F * down;
				m.bone("leg_left").xRot = -0.35F * k;
				m.bone("leg_right").xRot = 0.35F * k;
			} else if (stage == HourMob.SWEEPING || stage == HourMob.SWEPT) {
				float back = stage == HourMob.SWEEPING ? wind : 0, through = stage == HourMob.SWEPT ? 1 - ease(s.stage, 14, 30) : 0, go = stage == HourMob.SWEPT ? ease(s.stage, 0, 5) : 0;
				float k = Math.max(back, through);
				m.bone("chest").yRot = (-1.25F * back + (-1.25F + 2.7F * go) * through);
				m.bone("chest").xRot = 0.08F + 0.24F * k;
				m.bone("head").yRot -= m.bone("chest").yRot * 0.7F;
				ar = Mth.lerp(k, ar, -1.15F);
				az = Mth.lerp(k, az, 0.55F);
				fr = Mth.lerp(k, fr, -0.25F);
				ma = Mth.lerp(k, ma, 0.1F);
				al = Mth.lerp(k, al, -0.6F);
				alz = Mth.lerp(k, alz, -0.9F);
			} else if (stage == HourMob.LEAPING) {
				float crouch = s.stage < 20 ? ease(s.stage, 0, 14) : 0, air = s.stage < 20 ? 0 : 1;
				m.bone("root").y += -5 * crouch;
				m.bone("leg_left").xRot = m.bone("leg_right").xRot = -0.6F * crouch - 0.5F * air;
				m.bone("shin_left").xRot = m.bone("shin_right").xRot = 1.1F * crouch + 0.9F * air;
				m.bone("chest").xRot = 0.08F + 0.45F * crouch - 0.2F * air;
				ar = -0.4F * crouch - 2.9F * air;
				al = 0.5F * crouch - 2.6F * air;
				fr = -0.5F;
				ma = 0.6F * crouch - 0.3F * air;
				alz = -0.2F + 0.5F * air;
			} else if (stage == HourMob.RESTING) {
				m.bone("chest").xRot += 0.3F * strike;
			}
			m.bone("arm_right").xRot = ar;
			m.bone("arm_right").yRot = ay;
			m.bone("arm_right").zRot = az;
			m.bone("fore_right").xRot = fr;
			m.bone("maul").xRot = ma;
			m.bone("arm_left").xRot = al;
			m.bone("arm_left").yRot = ay2;
			m.bone("arm_left").zRot = alz;
			m.bone("fore_left").xRot = fl;
		}
	}

	static class Court extends DuskRenderer<Courtier> {
		Court(EntityRendererProvider.Context context) {
			super(context, 0.45F);
		}

		@Override
		int since(Courtier mob) {
			return 0;
		}

		@Override
		public void submit(State<Courtier> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			if (s.mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			int look = s.mob.look();
			float odd = s.mob.getId() * 2.3F, age = s.mob.lived + odd * 9;
			poses.pushPose();
			turn(s, poses);
			body(s, poses, out, "courtier_" + look, 0, 1, m -> {
				CrossRenderer.walk(m, s, 0.8F);
				if (look % 2 == 0) {
					m.bone("gown").zRot = 0.05F * Mth.sin(s.walk * 0.7F) * s.speed + 0.02F * Mth.sin(age * 0.05F);
					m.bone("gown").xRot = 0.08F * s.speed;
				}
				if (s.mob.dancing()) {
					// There ought to be somebody in the other one.
					m.bone("arm_right").xRot = -1.35F;
					m.bone("arm_right").zRot = 0.75F;
					m.bone("arm_left").xRot = -1.15F;
					m.bone("arm_left").zRot = -0.25F;
					m.bone("fore_left").xRot = -0.8F;
					m.bone("chest").zRot = 0.08F * Mth.sin(age * 0.16F);
					m.bone("head").xRot = -0.12F;
					m.bone("leg_right").xRot = 0.4F * Mth.sin(age * 0.32F);
					m.bone("leg_left").xRot = -0.4F * Mth.sin(age * 0.32F);
					return;
				}
				float k = 1 - s.speed;
				switch (Math.floorMod(s.mob.getId(), 4)) {
					case 0 -> { // in the middle of telling somebody something
						m.bone("arm_right").xRot = (-0.9F + 0.2F * Mth.sin(age * 0.13F)) * k;
						m.bone("arm_right").zRot = 0.35F;
						m.bone("fore_right").xRot = -0.9F + 0.35F * Mth.sin(age * 0.17F);
					}
					case 1 -> { // laughing
						m.bone("chest").xRot = -0.1F * k;
						m.bone("head").xRot -= 0.3F * k * (0.6F + 0.4F * Mth.sin(age * 0.5F));
						m.bone("arm_left").xRot = -1.1F * k;
						m.bone("fore_left").xRot = -1.5F;
						m.bone("arm_left").zRot = 0.3F;
					}
					case 2 -> { // bowing to somebody who has gone
						float bow = 0.5F + 0.5F * Mth.sin(age * 0.06F);
						m.bone("chest").xRot = 0.55F * bow * k;
						m.bone("arm_right").xRot = -1.0F * k;
						m.bone("fore_right").xRot = -1.3F;
						m.bone("arm_right").zRot = -0.3F;
						m.bone("arm_left").zRot = -0.5F * bow;
					}
					default -> {
						m.bone("arm_right").xRot = m.bone("arm_left").xRot = -0.55F * k;
						m.bone("fore_right").xRot = m.bone("fore_left").xRot = -0.9F;
						m.bone("arm_right").zRot = -0.25F;
						m.bone("arm_left").zRot = 0.25F;
					}
				}
			});
			poses.popPose();
			super.submit(s, poses, out, view);
		}
	}

	static class Fly extends DuskRenderer<Mayfly> {
		Fly(EntityRendererProvider.Context context) {
			super(context, 0.15F);
		}

		@Override
		int since(Mayfly mob) {
			return 0;
		}

		@Override
		public void submit(State<Mayfly> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			if (s.mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 0.3, s.z), view.pos);
			float beat = s.mob.lived + s.mob.getId() * 1.7F;
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), new Quaternionf(view.orientation), new Vec3(0, 0.25, 0), 0.5F + 0.06F * Mth.sin(beat * 0.3F), 0, Draw.alpha(0xFFE090, 0.65F));
			poses.pushPose();
			turn(s, poses);
			body(s, poses, out, "mayfly", 1, 1, m -> {
				float flap = Mth.sin(beat * 1.9F);
				m.bone("wing_left").zRot = 0.35F + 0.75F * flap;
				m.bone("wing_right").zRot = -0.35F - 0.75F * flap;
				m.bone("hind_left").zRot = 0.3F + 0.6F * Mth.sin(beat * 1.9F - 0.7F);
				m.bone("hind_right").zRot = -0.3F - 0.6F * Mth.sin(beat * 1.9F - 0.7F);
			});
			poses.popPose();
			super.submit(s, poses, out, view);
		}
	}

	// ------------------------------------------------------------------ things that depend on it

	static class Held implements BlockEntityRenderer<HourBlocks.HeldEntity, Held.State> {
		static class State extends BlockEntityRenderState {
			BlockPos at;
			boolean gate, alongX;
			int tall;
			float seed;
		}

		Held(BlockEntityRendererProvider.Context context) {
		}

		@Override
		public State createRenderState() {
			return new State();
		}

		@Override
		public void extractRenderState(HourBlocks.HeldEntity held, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
			BlockEntityRenderer.super.extractRenderState(held, s, partial, camera, breaking);
			Level level = held.getLevel();
			BlockState state = held.getBlockState();
			s.at = held.getBlockPos();
			s.gate = state.is(MagusBlocks.TICKING_GATE);
			s.seed = Mth.positiveModulo(s.at.getX() * 7.3F + s.at.getY() * 3.1F + s.at.getZ() * 5.7F, 10) / 10;
			s.tall = 0;
			if (s.gate) {
				s.alongX = state.getValue(HourBlocks.Gate.ALONG_X);
				if (!level.getBlockState(s.at.below()).is(state.getBlock())) {
					while (s.tall < 12 && level.getBlockState(s.at.above(s.tall)).is(state.getBlock())) {
						s.tall++;
					}
				}
			}
		}

		@Override
		public boolean shouldRenderOffScreen() {
			return true;
		}

		@Override
		public int getViewDistance() {
			return 96;
		}

		@Override
		public void submit(State s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			float gone = HourFx.gone();
			if (s.gate) {
				if (s.tall > 0) {
					gate(s, poses, out, Draw.easeOut(Mth.clamp(gone / 14, 0, 1)));
				}
				return;
			}
			if (gone > 26) {
				return;
			}
			float fall = 0.03F * gone * gone * (0.8F + 0.5F * s.seed), fade = Mth.clamp((26 - gone) / 8, 0, 1);
			poses.pushPose();
			poses.translate(0.5, 0.5 - fall, 0.5);
			float tip = (s.seed - 0.5F) * 14;
			poses.rotateDegrees(Axis.YP, tip * 1.4F + gone * (s.seed - 0.5F) * 6);
			poses.rotateDegrees(Axis.XP, gone * (s.seed - 0.3F) * 7);
			poses.scale(-1, -1, 1);
			poses.translate(0, 0.5, 0);
			Draw.begin(Vec3.atCenterOf(s.at), view.pos);
			var skin = ProjectMagus.id("textures/entity/held_stone.png");
			Draw.model(poses, out, "held_stone", fade > 0.98F ? RenderTypes.entityCutout(skin) : RenderTypes.entityTranslucent(skin), s.lightCoords, Draw.alpha(0xFFFFFF, fade), m -> {
			});
			poses.popPose();
		}

		private static void gate(State s, PoseStack poses, SubmitNodeCollector out, float open) {
			float up = s.tall * open;
			if (open > 0.98F) {
				return;
			}
			int across = Math.floorMod(s.alongX ? s.at.getX() : s.at.getZ(), 2);
			poses.pushPose();
			poses.translate(0.5, 0, 0.5);
			if (!s.alongX) {
				poses.rotateDegrees(Axis.YP, 90);
			}
			for (int side = -1; side <= 1; side++) {
				float z = side * 0.06F;
				int tint = side == 0 ? 0xFF8A6A38 : 0xFFE8D8B8;
				Draw.geometry(poses, out, MagusRenderTypes.haze("gate_bars"), (pose, vc) -> {
					for (int y = 0; y < s.tall; y++) {
						float a = Math.max(y, 0) + up, b = Math.min(s.tall, a + 1);
						if (a >= s.tall) {
							break;
						}
						float v0 = 1 - (y % 4) / 4F, v1 = v0 - 0.25F * (b - a), u0 = across / 2F, u1 = u0 + 0.5F;
						Draw.vertex(pose, vc, -0.5F, a, z, u0, v0, tint);
						Draw.vertex(pose, vc, 0.5F, a, z, u1, v0, tint);
						Draw.vertex(pose, vc, 0.5F, b, z, u1, v1, tint);
						Draw.vertex(pose, vc, -0.5F, b, z, u0, v1, tint);
					}
				});
			}
			poses.popPose();
		}
	}
}
