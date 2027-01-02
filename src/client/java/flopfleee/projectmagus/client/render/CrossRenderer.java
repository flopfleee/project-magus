package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.DartEntity;
import flopfleee.projectmagus.entity.DeedEntity;
import flopfleee.projectmagus.entity.PackSnail;
import flopfleee.projectmagus.entity.RoadMob;
import flopfleee.projectmagus.entity.Stallkeeper;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Everybody that there is to meet on the road. */
final class CrossRenderer {
	private CrossRenderer() {
	}

	/** Two arms and two legs, going the way that they do. */
	static void walk(GeoModel m, DuskRenderer.State<?> s, float stride) {
		float step = Mth.cos(s.walk * 0.7F) * s.speed;
		m.bone("leg_right").xRot = stride * step;
		m.bone("leg_left").xRot = -stride * step;
		m.bone("arm_right").xRot = -stride * 0.8F * step;
		m.bone("arm_left").xRot = stride * 0.8F * step;
		m.bone("arm_right").zRot = 0.06F + 0.02F * Mth.sin(s.age * 0.07F);
		m.bone("arm_left").zRot = -0.06F - 0.02F * Mth.sin(s.age * 0.07F);
		m.bone("fore_right").xRot = m.bone("fore_left").xRot = -0.18F;
		m.bone("head").yRot = Mth.clamp(s.look, -60, 60) * Mth.DEG_TO_RAD;
		m.bone("head").xRot = s.pitch * Mth.DEG_TO_RAD * 0.8F;
	}

	static class Road extends DuskRenderer<RoadMob> {
		private final String name;

		Road(EntityRendererProvider.Context context, String name, float shadow) {
			super(context, shadow);
			this.name = name;
		}

		@Override
		int since(RoadMob mob) {
			return mob.stageSince;
		}

		@Override
		public void submit(State<RoadMob> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			if (s.mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			int stage = s.mob.stage();
			boolean coming = stage == RoadMob.WINDING || stage == RoadMob.CASTING;
			float wind = coming ? Draw.easeOut(Mth.clamp(s.stage / (s.mob.windup() * 0.6F), 0, 1)) : 0;
			float strike = stage == RoadMob.STRIKING ? Mth.clamp(s.stage / 2.5F, 0, 1) : stage == RoadMob.RESTING ? Mth.clamp(1 - s.stage / 14, 0, 1) : 0;
			poses.pushPose();
			turn(s, poses);
			body(s, poses, out, name, 1, 1, m -> {
				walk(m, s, s.mob.kind == RoadMob.Kind.TROLL ? 0.55F : 0.9F);
				switch (s.mob.kind) {
					case FOOTPAD -> sneak(m, s, stage, wind, strike);
					case BAILIFF -> stamp(m, s, stage, wind, strike);
					case TROLL -> troll(m, s, stage, wind, strike);
				}
			});
			poses.popPose();
			if (coming) {
				Vec3 at = Vec3.directionFromRotation(0, s.yaw).scale(s.mob.getBbWidth() * 0.9).add(0, s.mob.getBbHeight() * 0.78, 0);
				float k = Mth.clamp(s.stage / s.mob.windup(), 0, 1);
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), new Quaternionf(view.orientation), at, (s.mob.kind == RoadMob.Kind.FOOTPAD ? 0.6F : 1) * Mth.sin(k * Mth.PI), s.age * 6, Draw.alpha(0xFFB060, 0.9F));
			}
			super.submit(s, poses, out, view);
		}

		private static void sneak(GeoModel m, State<RoadMob> s, int stage, float wind, float strike) {
			boolean off = stage == RoadMob.FLEEING;
			m.bone("chest").xRot = off ? 0.55F : 0.3F + 0.25F * s.speed - 0.2F * wind + 0.35F * strike;
			m.bone("head").xRot -= m.bone("chest").xRot * 0.9F;
			m.bone("tail").xRot = 0.1F + 0.9F * s.speed + 0.1F * Mth.sin(s.age * 0.4F);
			m.bone("skirt").xRot = 0.25F * s.speed;
			if (!off) {
				m.bone("arm_right").xRot = Mth.lerp(Math.max(wind, strike), -0.5F + m.bone("arm_right").xRot * 0.4F, strike > 0 ? -1.5F : 0.9F);
				m.bone("arm_left").xRot = Mth.lerp(Math.max(wind, strike), -0.5F + m.bone("arm_left").xRot * 0.4F, strike > 0 ? -1.3F : -0.9F);
				m.bone("arm_right").zRot = 0.25F + 0.3F * wind;
				m.bone("arm_left").zRot = -0.25F;
				m.bone("fore_right").xRot = -0.9F + 0.8F * strike;
				m.bone("fore_left").xRot = -0.9F + 0.7F * strike;
				m.bone("chest").yRot = 0.5F * wind - 0.5F * strike;
			}
		}

		private static void stamp(GeoModel m, State<RoadMob> s, int stage, float wind, float strike) {
			m.bone("chest").xRot = 0.03F - 0.22F * wind + 0.45F * strike;
			m.bone("skirt").xRot = 0.2F * s.speed;
			m.bone("arm_right").xRot = -0.25F + m.bone("arm_right").xRot * 0.5F;
			m.bone("fore_right").xRot = -0.55F;
			m.bone("stamp").xRot = 0.8F - m.bone("arm_right").xRot * 0;
			if (stage == RoadMob.CASTING) {
				float let = Mth.clamp((s.stage - s.mob.windup() + 1) / 3, 0, 1);
				m.bone("arm_left").xRot = Mth.lerp(wind, m.bone("arm_left").xRot, 0.8F - 2.4F * let);
				m.bone("arm_left").zRot = -0.3F;
				m.bone("chest").yRot = -0.5F * wind + 0.9F * let;
				m.bone("coil").zRot = s.age * 0.6F * wind;
			} else if (wind > 0 || strike > 0) {
				float k = Math.max(wind, strike);
				m.bone("arm_right").xRot = Mth.lerp(k, m.bone("arm_right").xRot, strike > 0 ? -0.75F : -2.9F);
				m.bone("arm_left").xRot = Mth.lerp(k, m.bone("arm_left").xRot, strike > 0 ? -0.75F : -2.8F);
				m.bone("arm_left").zRot = 0.35F * k;
				m.bone("fore_right").xRot = -0.3F;
				m.bone("stamp").xRot = Mth.lerp(k, 0.8F, strike > 0 ? 1.0F : 0.2F);
			}
		}

		private static void troll(GeoModel m, State<RoadMob> s, int stage, float wind, float strike) {
			float breath = 0.03F * Mth.sin(s.age * 0.06F);
			m.bone("chest").xRot = 0.2F + breath - 0.35F * wind + 0.4F * strike;
			m.bone("head").xRot -= 0.15F;
			m.bone("jaw").xRot = 0.05F + 0.35F * Math.max(wind, strike) + (stage == RoadMob.ASKING ? 0.12F * Math.max(0, Mth.sin(s.age * 0.35F)) * Mth.clamp(1 - s.stage / 60, 0, 1) : 0);
			m.bone("arm_right").zRot = 0.14F;
			m.bone("arm_left").zRot = -0.14F;
			if (stage == RoadMob.ASKING) {
				// A hand out, for the penny. It's very patient.
				float k = Draw.easeOut(Mth.clamp(s.stage / 10, 0, 1));
				m.bone("arm_right").xRot = -1.15F * k;
				m.bone("fore_right").xRot = -0.35F * k;
				m.bone("fore_right").zRot = 0.2F * k;
			} else if (stage == RoadMob.PAID) {
				m.bone("arm_left").xRot = -2.4F * Mth.clamp(1 - Math.abs(s.stage - 14) / 14, 0, 1);
				m.bone("arm_left").zRot = -0.5F - 0.25F * Mth.sin(s.age * 0.5F) * Mth.clamp(1 - s.stage / 28, 0, 1);
			} else if (stage == RoadMob.CASTING) {
				float let = Mth.clamp((s.stage - 20) / 4, 0, 1) * Mth.clamp((34 - s.stage) / 10, 0, 1);
				m.bone("arm_right").xRot = -2.9F * wind + 2.1F * let;
				m.bone("arm_left").xRot = -2.7F * wind + 2.0F * let;
			} else {
				m.bone("arm_right").xRot += -2.9F * wind - 0.9F * strike;
				m.bone("arm_left").xRot += -2.9F * wind - 0.9F * strike;
				m.bone("fore_right").xRot = m.bone("fore_left").xRot = -0.3F - 0.2F * wind;
			}
			m.bone("lamp").xRot = 0.08F * Mth.sin(s.age * 0.09F);
		}
	}

	static class Snail extends DuskRenderer<PackSnail> {
		Snail(EntityRendererProvider.Context context) {
			super(context, 0.9F);
		}

		@Override
		int since(PackSnail mob) {
			return 0;
		}

		@Override
		public void submit(State<PackSnail> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			if (s.mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			int hiding = s.mob.hiding();
			float in = hiding <= 0 ? 0 : Math.min(1, Math.min((80 - hiding) / 5F + 0.2F, hiding / 14F));
			poses.pushPose();
			turn(s, poses);
			body(s, poses, out, "pack_snail", 1, 1, m -> {
				float crawl = Mth.sin(s.walk * 1.6F) * s.speed;
				m.bone("body").zScale = (1 + 0.06F * crawl) * (1 - 0.35F * in);
				m.bone("shell").y += 3.5F * in + 0.4F * Mth.sin(s.age * 0.05F);
				m.bone("shell").zRot = 0.03F * Mth.sin(s.age * 0.04F) + 0.04F * crawl;
				m.bone("neck").yRot = Mth.clamp(s.look, -40, 40) * Mth.DEG_TO_RAD * 0.7F;
				m.bone("neck").xRot = -0.15F + 0.05F * Mth.sin(s.age * 0.08F);
				m.bone("neck").z += 9 * in;
				m.bone("eye_left").xRot += 0.15F * Mth.sin(s.age * 0.11F) + 1.1F * in;
				m.bone("eye_right").xRot += 0.15F * Mth.sin(s.age * 0.13F + 1) + 1.1F * in;
				m.bone("lamp").xRot = 0.15F * Mth.sin(s.age * 0.07F);
				m.bone("pack").zRot = -0.02F * crawl;
			});
			poses.popPose();
			super.submit(s, poses, out, view);
		}
	}

	static class Keeper extends DuskRenderer<Stallkeeper> {
		Keeper(EntityRendererProvider.Context context) {
			super(context, 0.45F);
		}

		@Override
		int since(Stallkeeper mob) {
			return 0;
		}

		@Override
		public void submit(State<Stallkeeper> s, PoseStack poses, SubmitNodeCollector out, CameraRenderState view) {
			if (s.mob == null) {
				return;
			}
			Draw.begin(new Vec3(s.x, s.y + 1, s.z), view.pos);
			Stallkeeper.Trade trade = s.mob.trade();
			int look = switch (trade) {
				case TRAVELLER -> 0;
				case COOK -> 1;
				case ALCHEMIST, BOOKSELLER, CARTOGRAPHER -> 2;
				case CLOTHIER, POSTMISTRESS -> 3;
				default -> 4;
			};
			poses.pushPose();
			turn(s, poses);
			float odd = trade.ordinal() * 1.7F;
			body(s, poses, out, "stallkeeper_" + look, 0, 1, m -> {
				walk(m, s, 0.85F);
				m.bone("skirt").xRot = 0.12F * s.speed;
				m.bone("chest").yRot = 0.03F * Mth.sin(s.age * 0.04F + odd);
				if (trade == Stallkeeper.Trade.TRAVELLER) {
					return;
				}
				// Something to be getting on with.
				float k = 1 - s.speed;
				switch (trade) {
					case GAMBLER -> {
						m.bone("arm_right").xRot = -0.9F * k;
						m.bone("arm_left").xRot = -0.9F * k;
						m.bone("arm_right").zRot = -0.25F;
						m.bone("arm_left").zRot = 0.25F;
						m.bone("fore_right").xRot = -0.9F - 0.25F * Mth.sin(s.age * 0.5F);
						m.bone("fore_left").xRot = -0.9F + 0.25F * Mth.sin(s.age * 0.5F);
					}
					case COOK, ALCHEMIST -> {
						m.bone("arm_right").xRot = (-0.9F + 0.12F * Mth.sin(s.age * 0.2F)) * k;
						m.bone("arm_right").yRot = 0.35F * Mth.cos(s.age * 0.2F) * k;
						m.bone("fore_right").xRot = -0.6F;
					}
					case BOOKSELLER, CARTOGRAPHER, POSTMISTRESS, EXCHANGE -> {
						m.bone("arm_left").xRot = -0.8F * k;
						m.bone("fore_left").xRot = -1.0F;
						m.bone("arm_right").xRot = -0.8F * k;
						m.bone("fore_right").xRot = -1.0F + 0.08F * Mth.sin(s.age * 0.9F) * Math.max(0, Mth.sin(s.age * 0.05F + odd));
						m.bone("head").xRot += 0.25F * Math.max(0, Mth.sin(s.age * 0.03F + odd));
					}
					default -> {
						m.bone("arm_right").xRot = -0.5F;
						m.bone("fore_right").xRot = -1.7F;
						m.bone("arm_right").zRot = -0.35F;
						m.bone("arm_left").xRot = -0.5F;
						m.bone("fore_left").xRot = -1.7F;
						m.bone("arm_left").zRot = 0.35F;
					}
				}
			});
			poses.popPose();
			super.submit(s, poses, out, view);
		}
	}

	// ------------------------------------------------------------------ things in the air

	static class Dart extends MagicRenderer<DartEntity> {
		Dart(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<DartEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			DartEntity dart = s.entity;
			float size = dart.power();
			List<Vec3> trail = dart.trail.stream().map(at -> at.subtract(s.x, s.y, s.z)).toList();
			Vec3 way = Vec3.directionFromRotation(dart.getXRot(), dart.getYRot());
			int colour = dart.look().colour;
			if (trail.size() > 1) {
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), trail, camera, 0.24F * size, 0.02F, Draw.alpha(colour, 0.9F), Draw.alpha(colour, 0));
			}
			switch (dart.look()) {
				case QUILL -> {
					Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), List.of(way.scale(0.45 * size), way.scale(-0.7 * size)), camera, 0.03F * size, 0.03F * size, 0xFFF0E8DC, 0xFFB8A8A8);
					Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), List.of(way.scale(-0.1 * size), way.scale(-0.4 * size), way.scale(-0.75 * size)), camera, 0.13F * size, 0.02F * size, 0xFF3A1824, 0xFF200C18);
					Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), List.of(way.scale(0.75 * size), way.scale(0.42 * size)), camera, 0.01F, 0.055F * size, 0xFFFF6A50, 0xFFD8A850);
					Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, way.scale(0.7 * size), 0.22F * size, 0, Draw.alpha(0xFF5040, 0.9F));
				}
				case CARD -> {
					poses.pushPose();
					poses.rotate(new Quaternionf().rotationY((float) Math.atan2(way.x, way.z)));
					poses.rotateDegrees(Axis.XP, 78);
					Draw.panel(poses, out, MagusRenderTypes.haze(dart.seed() % 2 == 0 ? "card" : "card_back"), 0.17F * size, 0.24F * size, s.age * 46, 0xFFFFFFFF);
					poses.popPose();
				}
				case STAR -> {
					Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, Vec3.ZERO, 0.34F * size, 0, 0xFF0A0C20);
					Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 0.4F * size, 0, Draw.alpha(colour, 0.9F));
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, Vec3.ZERO, 0.85F * size, s.age * 11, Draw.alpha(colour, 0.95F));
				}
				case HAND -> {
					Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), List.of(way.scale(0.9 * size), way.scale(0.1 * size), way.scale(-0.9 * size)), camera, 0.01F, 0.06F * size, 0xFFFFF4D0, 0xFFB88A3C);
					Draw.ribbon(poses, out, MagusRenderTypes.haze("solid"), List.of(way.scale(0.45 * size), way.scale(0.2 * size), way.scale(-0.05 * size)), camera, 0.14F * size, 0.14F * size, 0x00E8C060, 0xFFE8C060);
					Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, way.scale(0.8 * size), 0.3F * size, s.age * 9, Draw.alpha(0xFFF0C0, 0.9F));
				}
			}
		}
	}

	/** A page with somebody's name at the bottom of it, turning round slowly. */
	static class Deed extends MagicRenderer<DeedEntity> {
		static final int[] INKS = {0xFFA040, 0xC080E8, 0xA8B0A0, 0x80B8FF, 0xF0D890, 0xE8E0D0};

		Deed(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<DeedEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int colour = INKS[Math.floorMod(s.stage, INKS.length)];
			float up = 0.35F + 0.14F * Mth.sin(s.age * 0.08F);
			Draw.tube(poses, out, MagusRenderTypes.glow("curtain"), 0.7F, 0.5F, 9, s.age * 0.01F, 3, Draw.alpha(colour, 0.55F), Draw.alpha(colour, 0));
			poses.pushPose();
			poses.translate(0, -1.03, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), 1.4F + 0.1F * Mth.sin(s.age * 0.15F), s.age, Draw.alpha(colour, 0.9F));
			poses.popPose();
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, up, 0), 1.3F, 0, Draw.alpha(colour, 0.6F));
			poses.pushPose();
			poses.translate(0, up, 0);
			poses.rotateDegrees(Axis.YP, s.age * 3);
			Draw.panel(poses, out, MagusRenderTypes.haze("contract"), 0.42F, 0.62F, 0, 0xFFFFFFFF);
			poses.popPose();
		}
	}
}
