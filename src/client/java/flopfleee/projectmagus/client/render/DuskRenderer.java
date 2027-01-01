package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.DuskArrowEntity;
import flopfleee.projectmagus.entity.DuskMob;
import flopfleee.projectmagus.entity.DuskMob.Kind;
import flopfleee.projectmagus.entity.GloamBeast;
import flopfleee.projectmagus.entity.Hushed;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Everything that lives in the Gloaming, apart from her. */
abstract class DuskRenderer<T extends LivingEntity> extends EntityRenderer<T, DuskRenderer.State<T>> {
	static class State<T> extends EntityRenderState {
		T mob;
		float age, yaw, look, pitch, walk, speed, stage, death, lift;
		boolean hurt, unseen;
	}

	DuskRenderer(EntityRendererProvider.Context context, float shadow) {
		super(context);
		shadowRadius = shadow;
	}

	@Override
	public State<T> createRenderState() {
		return new State<>();
	}

	abstract int since(T mob);

	@Override
	public void extractRenderState(T mob, State<T> s, float partial) {
		super.extractRenderState(mob, s, partial);
		s.mob = mob;
		s.age = mob.tickCount + partial;
		s.yaw = Mth.rotLerp(partial, mob.yBodyRotO, mob.yBodyRot);
		s.look = Mth.wrapDegrees(Mth.rotLerp(partial, mob.yHeadRotO, mob.yHeadRot) - s.yaw);
		s.pitch = mob.getViewXRot(partial);
		s.walk = mob.walkAnimation.position(partial);
		s.speed = Math.min(1, mob.walkAnimation.speed(partial));
		s.stage = mob.tickCount - since(mob) + partial;
		s.death = mob.deathTime == 0 ? 0 : Math.min(1, (mob.deathTime + partial) / 16);
		s.hurt = mob.hurtTime > 0;
		s.unseen = mob.isInvisible();
		s.lift = (float) (mob.getY() - mob.yo);
	}

	/** @param fade how much of them there is. Under about a half, they are mostly a shape in the air */
	static void body(State<?> s, PoseStack poses, SubmitNodeCollector out, String name, float glow, float fade, Consumer<GeoModel> pose) {
		// There isn't much light out there, and it's no fun being bitten by something that can't be seen at all.
		int light = s.lightCoords & 0xFFFF0000 | Math.max(s.lightCoords & 0xFFFF, 5 << 4);
		int tint = s.hurt ? 0xFF9A9A : 0xFFFFFF;
		var skin = ProjectMagus.id("textures/entity/" + name + ".png");
		if (s.unseen) {
			fade = Math.min(fade, 0.16F);
		}
		Draw.model(poses, out, name, fade > 0.98F ? RenderTypes.entityCutout(skin) : RenderTypes.entityTranslucent(skin), light, Draw.alpha(tint, fade), pose);
		if (glow > 0.02F) {
			Draw.model(poses, out, name, RenderTypes.eyes(ProjectMagus.id("textures/entity/" + name + "_glow.png")), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, Math.min(1, glow) * Math.max(0.35F, fade) * (1 - s.death)), pose);
		}
	}

	static void turn(State<?> s, PoseStack poses) {
		poses.rotateDegrees(Axis.YP, 180 - s.yaw);
		poses.rotateDegrees(Axis.ZP, 86 * s.death);
		poses.scale(-1, -1, 1);
	}

	private static void head(GeoModel m, String bone, State<?> s) {
		m.bone(bone).yRot = Mth.clamp(s.look, -55, 55) * Mth.DEG_TO_RAD;
		m.bone(bone).xRot += s.pitch * Mth.DEG_TO_RAD * 0.8F;
	}

	/** A stag at any speed, up to flat out. */
	private static void stag(GeoModel m, String p, State<?> s, float gallop, float lower) {
		float swing = s.walk * (gallop > 0.5F ? 0.62F : 0.5F);
		String[] legs = {"fl", "br", "fr", "bl"};
		for (int i = 0; i < 4; i++) {
			boolean front = legs[i].startsWith("f");
			float trot = Mth.cos(swing + (i < 2 ? 0 : Mth.PI)), run = Mth.cos(swing + (front ? 0 : 2.2F) + (i % 2 == 0 ? 0 : 0.5F));
			float step = Mth.lerp(gallop, trot, run) * s.speed;
			m.bone(p + "leg_" + legs[i]).xRot = (0.65F + 0.45F * gallop) * step;
			m.bone(p + "shin_" + legs[i]).xRot = (front ? 1 : -0.6F) * Math.max(0, -step) * (0.9F + 0.5F * gallop) + (front ? 0 : 0.5F * Math.max(0, step));
		}
		m.bone(p + "body").xRot = 0.1F * gallop * Mth.sin(swing) * s.speed;
		m.bone(p + "body").y -= gallop * 1.6F * Math.abs(Mth.sin(swing)) * s.speed;
		m.bone(p + "neck").xRot = 0.12F + 0.3F * gallop * s.speed + 0.07F * Mth.sin(s.walk * 0.5F) * s.speed + 0.95F * lower;
		m.bone(p + "head").xRot = -0.05F - 0.2F * gallop * s.speed + 0.35F * lower;
		m.bone(p + "tail").xRot = 0.1F + 0.5F * s.speed + 0.1F * Mth.sin(s.age * 0.2F);
		m.bone(p + "ear_left").zRot = 0.3F + 0.25F * Math.max(0, Mth.sin(s.age * 0.11F) - 0.7F);
		m.bone(p + "ear_right").zRot = -0.3F - 0.25F * Math.max(0, Mth.sin(s.age * 0.13F) - 0.7F);
	}

	// ------------------------------------------------------------------ what hunts

	static class Hunter extends DuskRenderer<DuskMob> {
		private final String name;

		Hunter(EntityRendererProvider.Context context, Kind kind) {
			super(context, kind == Kind.HUNTSMAN ? 0.9F : 0.4F);
			name = kind == Kind.HOUND ? "dusk_hound" : kind == Kind.HUNTSMAN ? "dusk_huntsman" : "nightmare";
		}

		@Override
		int since(DuskMob mob) {
			return mob.stageSince;
		}

		@Override
		public void submit(State<DuskMob> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			DuskMob mob = s.mob;
			if (mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			int stage = mob.stage();
			boolean coming = stage == DuskMob.WINDING || stage == DuskMob.THROWING;
			float wind = coming ? Draw.easeOut(Mth.clamp(s.stage / (mob.windup() * 0.6F), 0, 1)) : 0;
			float strike = stage == DuskMob.STRIKING ? 1 : stage == DuskMob.RESTING ? Mth.clamp(1 - s.stage / 12, 0, 1) : 0;
			poses.pushPose();
			turn(s, poses);
			switch (mob.kind) {
				// You can only really see one of them once it has made its mind up.
				case HOUND -> body(s, poses, out, name, 0.7F + 0.3F * Mth.sin(s.age * 0.15F) + wind, stage == DuskMob.PROWLING ? 0.62F : 1, m -> hound(m, s, wind, strike));
				case HUNTSMAN -> body(s, poses, out, name, 0.8F + 0.5F * wind, 1, m -> ride(m, s, stage, wind, strike));
				case NIGHTMARE -> {
					if (stage == DuskMob.WINDING) {
						poses.translate(0.04 * Mth.sin(s.age * 9), 0, 0);
					}
					body(s, poses, out, name, 0.9F, 1, m -> mare(m, s, stage, wind, strike));
				}
			}
			poses.popPose();
			if (coming) {
				Quaternionf facing = new Quaternionf(view.orientation);
				Vec3 at = Vec3.directionFromRotation(0, s.yaw).scale(mob.kind == Kind.HUNTSMAN ? 1.6 : 0.8).add(0, mob.getBbHeight() * 0.8, 0);
				float k = Mth.clamp(s.stage / mob.windup(), 0, 1);
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, at, (mob.kind == Kind.HUNTSMAN ? 1.3F : 0.7F) * Mth.sin(k * Mth.PI), s.age * 6, Draw.alpha(0xFF8098, 0.9F));
			}
			super.submit(s, poses, out, view);
		}

		private static void hound(GeoModel m, State<?> s, float wind, float strike) {
			float swing = s.walk * 0.85F;
			m.bone("body").xRot = 0.2F * wind - 0.28F * strike;
			m.bone("body").y += 2.6F * wind;
			m.bone("neck").xRot = 0.25F - 0.3F * wind + 0.3F * strike;
			head(m, "head", s);
			m.bone("head").xRot += -0.15F + 0.1F * wind - 0.3F * strike;
			m.bone("jaw").xRot = 0.05F + 0.35F * wind + 0.65F * strike;
			m.bone("ear_left").xRot = -0.2F - 0.6F * (wind + strike);
			m.bone("ear_right").xRot = -0.2F - 0.6F * (wind + strike);
			m.bone("tail").xRot = -0.7F + 0.5F * strike + 0.5F * wind;
			m.bone("tail").yRot = 0.3F * Mth.sin(s.age * 0.18F);
			m.bone("tip").xRot = 0.3F;
			String[] legs = {"fl", "br", "fr", "bl"};
			for (int i = 0; i < 4; i++) {
				boolean front = legs[i].startsWith("f");
				float step = Mth.cos(swing + (i < 2 ? 0 : Mth.PI)) * s.speed;
				m.bone("leg_" + legs[i]).xRot = 0.85F * step + (front ? -1.1F * strike - 0.35F * wind : 1.1F * strike + 0.5F * wind);
				m.bone("shin_" + legs[i]).xRot = Math.max(0, -step) * 0.9F + (front ? 0.55F * wind : -0.75F * wind);
			}
		}

		private static void ride(GeoModel m, State<?> s, int stage, float wind, float strike) {
			boolean throwing = stage == DuskMob.THROWING;
			m.bone("spear").visible = true;
			float gallop = Math.max(strike, Mth.clamp(s.speed * 1.4F - 0.3F, 0, 1));
			float lower = throwing ? 0 : Math.max(0.8F * wind, strike);
			stag(m, "s_", s, gallop, lower);
			if (stage == DuskMob.WINDING) {
				m.bone("s_leg_fr").xRot = -0.5F + 0.5F * Mth.sin(s.age * 0.7F); // pawing at it
				m.bone("s_shin_fr").xRot = 0.8F;
			}
			m.bone("rider").xRot = 0.1F + 0.5F * lower - 0.1F * gallop;
			m.bone("rider").y -= 0.5F * Math.abs(Mth.sin(s.walk * 0.31F)) * s.speed;
			m.bone("cloak").xRot = 0.15F + 0.9F * gallop * s.speed + 0.08F * Mth.sin(s.age * 0.3F);
			m.bone("head").yRot = Mth.clamp(s.look, -60, 60) * Mth.DEG_TO_RAD;
			m.bone("head").xRot = -0.3F * lower;
			m.bone("thigh_left").xRot = m.bone("thigh_right").xRot = -0.35F;
			m.bone("thigh_left").zRot = -0.3F;
			m.bone("thigh_right").zRot = 0.3F;
			m.bone("arm_left").xRot = -0.75F;
			m.bone("fore_left").xRot = -0.5F;
			if (throwing) {
				float let = Mth.clamp((s.stage - 23) / 3, 0, 1);
				m.bone("rider").yRot = 0.5F * wind - 0.9F * let;
				m.bone("arm_right").xRot = -2.7F * wind + 1.5F * let;
				m.bone("fore_right").xRot = -0.5F * wind * (1 - let);
				m.bone("spear").xRot = 2.9F * wind - 1.3F * let;
				m.bone("spear").visible = let < 0.5F;
			} else {
				// Upright, and then level, which is the time to be somewhere else.
				m.bone("arm_right").xRot = -0.5F - 0.1F * lower;
				m.bone("arm_right").zRot = 0.15F;
				m.bone("fore_right").xRot = -0.8F + 0.1F * lower;
				m.bone("spear").xRot = Mth.lerp(lower, -0.1F, 0.95F);
			}
		}

		private static void mare(GeoModel m, State<?> s, int stage, float wind, float strike) {
			boolean still = stage == DuskMob.FROZEN;
			float step = still ? 0 : Mth.cos(s.walk * 0.8F) * s.speed;
			m.bone("leg_right").xRot = 0.9F * step;
			m.bone("leg_left").xRot = -0.9F * step;
			m.bone("chest").xRot = still ? 0.02F : 0.25F * s.speed + 0.3F * strike;
			m.bone("head").yRot = still ? 0 : Mth.clamp(s.look, -40, 40) * Mth.DEG_TO_RAD;
			// It holds its head a bit wrong.
			m.bone("head").zRot = still ? 0.28F : 0.12F * Mth.sin(s.age * 1.7F);
			m.bone("arm_right").xRot = -0.7F * step - 1.9F * wind - 1.2F * strike;
			m.bone("arm_left").xRot = 0.7F * step - 1.9F * wind - 1.2F * strike;
			m.bone("arm_right").zRot = 0.06F + 0.5F * wind;
			m.bone("arm_left").zRot = -0.06F - 0.5F * wind;
			m.bone("fore_right").xRot = m.bone("fore_left").xRot = -0.1F - 0.9F * wind;
		}
	}

	// ------------------------------------------------------------------ what gets hunted

	static class Beast extends DuskRenderer<GloamBeast> {
		Beast(EntityRendererProvider.Context context, boolean hart) {
			super(context, hart ? 0.7F : 0.4F);
		}

		@Override
		int since(GloamBeast mob) {
			return 0;
		}

		@Override
		public void submit(State<GloamBeast> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			GloamBeast beast = s.mob;
			if (beast == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			poses.pushPose();
			turn(s, poses);
			int stirred = beast.stirred();
			if (beast.hart) {
				boolean grazing = stirred == 0 && s.speed < 0.05F && Mth.sin(s.age * 0.011F + beast.getId()) > -0.2F;
				float down = grazing ? Mth.clamp((Mth.sin(s.age * 0.011F + beast.getId()) + 0.2F) * 6, 0, 1) : 0;
				body(s, poses, out, beast.white() ? "white_hart" : "dusk_hart", beast.white() ? 0.75F : 0.5F, 1, m -> {
					stag(m, "", s, stirred == 2 ? 1 : 0, 0);
					m.bone("neck").xRot += 1.9F * down;
					m.bone("head").xRot += 0.3F * down + 0.05F * Mth.sin(s.age * 0.5F) * down;
					if (stirred == 1) {
						m.bone("neck").xRot = -0.05F;
						m.bone("head").yRot = Mth.clamp(s.look, -70, 70) * Mth.DEG_TO_RAD;
					}
				});
			} else {
				float beat = Mth.sin(s.age * (stirred > 0 ? 1.5F : 0.55F));
				body(s, poses, out, "moon_moth", 0.9F, 1, m -> {
					m.bone("body").y -= 6 + 1.2F * Mth.cos(s.age * 0.55F);
					m.bone("body").xRot = -0.15F;
					m.bone("wing_left").zRot = -0.15F - 0.75F * beat;
					m.bone("wing_right").zRot = 0.15F + 0.75F * beat;
					m.bone("hind_left").zRot = -0.05F - 0.6F * Mth.sin(s.age * 0.55F - 0.5F);
					m.bone("hind_right").zRot = 0.05F + 0.6F * Mth.sin(s.age * 0.55F - 0.5F);
					m.bone("feeler_left").xRot = m.bone("feeler_right").xRot = 0.5F + 0.1F * Mth.sin(s.age * 0.3F);
				});
			}
			poses.popPose();
			if (!beast.hart || beast.white()) {
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), new Quaternionf(view.orientation), new Vec3(0, beast.hart ? 1.4 : 0.9, 0), (beast.hart ? 2.6F : 1.4F) + 0.1F * Mth.sin(s.age * 0.1F), 0, Draw.alpha(stirred > 0 ? 0xFFE0A0 : 0x8CB4FF, (beast.hart ? 0.35F : 0.45F) * (1 - s.death)));
			}
			super.submit(s, poses, out, view);
		}
	}

	// ------------------------------------------------------------------ the people

	static class Folk extends DuskRenderer<Hushed> {
		private final String name;

		Folk(EntityRendererProvider.Context context, Hushed.Rank rank) {
			super(context, rank == Hushed.Rank.CUB ? 0.3F : 0.45F);
			name = rank == Hushed.Rank.CUB ? "hushed_cub" : rank == Hushed.Rank.STALKER ? "hushed_stalker" : "hushed_seer";
		}

		@Override
		int since(Hushed mob) {
			return mob.actSince;
		}

		@Override
		public void submit(State<Hushed> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			if (s.mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			Hushed.Act act = s.mob.act();
			float wind = act == Hushed.Act.NONE ? 0 : Draw.easeOut(Mth.clamp(s.stage / (act.wind * 0.6F), 0, 1));
			float let = act == Hushed.Act.NONE || s.stage < act.wind ? 0 : Mth.clamp((s.stage - act.wind) / 3, 0, 1) * Mth.clamp((act.wind + act.rest - s.stage) / 7, 0, 1);
			poses.pushPose();
			turn(s, poses);
			body(s, poses, out, name, s.mob.rank == Hushed.Rank.SEER ? 0.9F + wind : 0, 1, m -> person(m, s, act, wind, let));
			poses.popPose();
			if (act != Hushed.Act.NONE && s.stage < act.wind) {
				Quaternionf facing = new Quaternionf(view.orientation);
				Vec3 front = Vec3.directionFromRotation(0, s.yaw);
				float k = s.stage / act.wind;
				if (act == Hushed.Act.DRAW) {
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, front.scale(0.9).add(0, 1.5, 0), 0.5F * k, s.age * 8, Draw.alpha(0xC8DCFF, 0.95F));
				} else if (s.mob.rank == Hushed.Rank.SEER) {
					poses.pushPose();
					poses.translate(0, 0.06, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("mandala_soul"), 1.8F * Math.min(1, k * 2), s.age * 2, Draw.alpha(act == Hushed.Act.VEIL ? 0xB0F0D8 : 0xB8C8FF, 0.8F));
					poses.popPose();
				}
			}
			super.submit(s, poses, out, view);
		}

		private static void person(GeoModel m, State<Hushed> s, Hushed.Act act, float wind, float let) {
			Hushed.Rank rank = s.mob.rank;
			float step = Mth.cos(s.walk * 0.75F) * s.speed;
			boolean roused = s.mob.roused();
			m.bone("leg_right").xRot = 0.8F * step;
			m.bone("leg_left").xRot = -0.8F * step;
			// They go along bent over, out of habit.
			m.bone("chest").xRot = 0.08F + 0.18F * s.speed + (roused ? 0.12F : 0) - 0.15F * wind + 0.3F * let;
			m.bone("cloak").xRot = 0.06F + 0.45F * s.speed + 0.03F * Mth.sin(s.age * 0.09F);
			m.bone("head").xRot = -m.bone("chest").xRot;
			head(m, "head", s);
			m.bone("tip").xRot = 0.1F * Mth.sin(s.age * 0.08F);
			float rx = -0.65F * step, lx = 0.65F * step, rf = -0.25F, lf = -0.25F, ry = 0, ly = 0, rz = 0.06F, lz = -0.06F;
			switch (rank) {
				case CUB -> {
					if (act == Hushed.Act.NET) {
						rx = Mth.lerp(wind, rx, -2.6F) + 1.9F * let;
					}
					m.bone("net").visible = let < 0.3F;
				}
				case STALKER -> {
					lx = -0.3F + 0.3F * step;
					if (act == Hushed.Act.DRAW) {
						lx = Mth.lerp(wind, lx, -1.5F);
						lf = Mth.lerp(wind, lf, 0);
						ly = 0.25F * wind;
						rx = Mth.lerp(wind, rx, -1.45F);
						ry = -0.35F * wind;
						rf = -0.4F - 1.5F * wind * (1 - let);
						m.bone("chest").yRot = -0.5F * wind;
						m.bone("head").yRot += 0.5F * wind;
					}
					m.bone("bow").xRot = -lx - lf + 0.1F;
				}
				case SEER -> {
					m.bone("skirt").xRot = 0.16F * s.speed + 0.05F * step;
					rx = -0.45F + 0.15F * step;
					rf = -0.5F;
					if (act != Hushed.Act.NONE) {
						rx = Mth.lerp(wind, rx, -2.3F) + 1.1F * let;
						lx = Mth.lerp(wind, lx, -2.1F) + 1.1F * let;
						lz = -0.4F * wind;
					}
					m.bone("staff").xRot = -rx - rf;
					m.bone("lamp").xRot = 0.15F * Mth.sin(s.age * 0.1F);
				}
			}
			if (act == Hushed.Act.NONE && roused && s.stage < 400 && rank != Hushed.Rank.SEER && s.speed < 0.05F) {
				// A finger, where a mouth would be.
				rx = -1.5F;
				ry = -0.55F;
				rf = -1.1F;
			}
			m.bone("arm_right").xRot = rx;
			m.bone("arm_right").yRot = ry;
			m.bone("arm_right").zRot = rz;
			m.bone("arm_left").xRot = lx;
			m.bone("arm_left").yRot = ly;
			m.bone("arm_left").zRot = lz;
			m.bone("fore_right").xRot = rf;
			m.bone("fore_left").xRot = lf;
		}
	}

	// ------------------------------------------------------------------ arrows

	static class Arrow extends MagicRenderer<DuskArrowEntity> {
		Arrow(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<DuskArrowEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			float size = s.entity.power();
			List<Vec3> trail = s.entity.trail.stream().map(at -> at.subtract(s.x, s.y, s.z)).toList();
			Vec3 way = Vec3.directionFromRotation(s.entity.getXRot(), s.entity.getYRot());
			if (trail.size() > 1) {
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), trail, camera, 0.22F * size, 0.02F, Draw.alpha(0xC8D8FF, 0.9F), Draw.alpha(0x6A5AC0, 0));
			}
			Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), List.of(way.scale(0.5 * size), way.scale(-0.6 * size)), camera, 0.035F * size, 0.03F * size, 0xFFD8D0E4, 0xFF8C7CA0);
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, way.scale(0.5 * size), 0.28F * size, s.age * 11, Draw.alpha(0xE8F0FF, 0.95F));
		}
	}
}
