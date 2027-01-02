package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.entity.AegisEntity;
import flopfleee.projectmagus.entity.BladeEntity;
import flopfleee.projectmagus.entity.ChainEntity;
import flopfleee.projectmagus.entity.CrescentEntity;
import flopfleee.projectmagus.entity.DragonEntity;
import flopfleee.projectmagus.entity.FistEntity;
import flopfleee.projectmagus.entity.FrostEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.MirrorEntity;
import flopfleee.projectmagus.entity.GraveEntity;
import flopfleee.projectmagus.entity.PillarEntity;
import flopfleee.projectmagus.entity.RavenEntity;
import flopfleee.projectmagus.entity.SpearEntity;
import flopfleee.projectmagus.entity.RiftEntity;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.entity.SoulEntity;
import flopfleee.projectmagus.entity.StasisEntity;
import flopfleee.projectmagus.entity.StormEntity;
import flopfleee.projectmagus.entity.VoidStarEntity;
import flopfleee.projectmagus.magic.Spell;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class MagusRenderers {
	private static final Identifier SKULL = ProjectMagus.id("textures/entity/skull.png");
	private static final Identifier SKULL_GLOW = ProjectMagus.id("textures/entity/skull_glow.png");
	private static final Identifier SOUL = ProjectMagus.id("textures/entity/soul.png");
	private static final Identifier SOUL_GLOW = ProjectMagus.id("textures/entity/soul_glow.png");
	private static final Identifier AEGIS = ProjectMagus.id("textures/entity/aegis.png");
	private static final Identifier ICE = ProjectMagus.id("textures/entity/ice_fang.png");
	private static final Identifier PILLAR = ProjectMagus.id("textures/entity/titan_fist.png");
	private static final Identifier PILLAR_GLOW = ProjectMagus.id("textures/entity/titan_fist_glow.png");
	private static final Identifier BLADE = ProjectMagus.id("textures/entity/blade.png");
	private static final Identifier FIST = ProjectMagus.id("textures/entity/light_fist.png");
	private static final Identifier DRAGON = ProjectMagus.id("textures/entity/dragon.png");
	private static final Identifier DRAGON_GLOW = ProjectMagus.id("textures/entity/dragon_glow.png");
	private static final Identifier GRAVE_HAND = ProjectMagus.id("textures/entity/grave_hand.png");
	private static final Identifier RAVEN = ProjectMagus.id("textures/entity/raven.png");
	private static final Identifier RAVEN_GLOW = ProjectMagus.id("textures/entity/raven_glow.png");
	private static final Identifier CHAIN = ProjectMagus.id("textures/entity/chain.png");

	private MagusRenderers() {
	}

	public static void init() {
		EntityRendererRegistry.register(MagusEntities.SOUL, SoulRenderer::new);
		EntityRendererRegistry.register(MagusEntities.SKULL_WALL, SkullWallRenderer::new);
		EntityRendererRegistry.register(MagusEntities.STORM, StormRenderer::new);
		EntityRendererRegistry.register(MagusEntities.AEGIS, AegisRenderer::new);
		EntityRendererRegistry.register(MagusEntities.RIFT, RiftRenderer::new);
		EntityRendererRegistry.register(MagusEntities.MIRROR, MirrorRenderer::new);
		EntityRendererRegistry.register(MagusEntities.CHAIN, ChainRenderer::new);
		EntityRendererRegistry.register(MagusEntities.FROST, FrostRenderer::new);
		EntityRendererRegistry.register(MagusEntities.VOID_STAR, VoidStarRenderer::new);
		EntityRendererRegistry.register(MagusEntities.PILLAR, PillarRenderer::new);
		EntityRendererRegistry.register(MagusEntities.BLADE, BladeRenderer::new);
		EntityRendererRegistry.register(MagusEntities.FIST, FistRenderer::new);
		EntityRendererRegistry.register(MagusEntities.STASIS, StasisRenderer::new);
		EntityRendererRegistry.register(MagusEntities.DRAGON, DragonRenderer::new);
		EntityRendererRegistry.register(MagusEntities.CRESCENT, CrescentRenderer::new);
		EntityRendererRegistry.register(MagusEntities.SPEAR, SpearRenderer::new);
		EntityRendererRegistry.register(MagusEntities.GRAVE, GraveRenderer::new);
		EntityRendererRegistry.register(MagusEntities.RAVENS, RavenRenderer::new);
		EntityRendererRegistry.register(MagusEntities.CONJURED, ArcanaRenderer::new);
		EntityRendererRegistry.register(MagusEntities.CLASH, ClashRenderer::new);
		EntityRendererRegistry.register(MagusEntities.ULTIMATE, UltimateRenderer::new);
		EntityRendererRegistry.register(MagusEntities.DARK, DarkRenderer::new);
		EntityRendererRegistry.register(MagusEntities.BLOOD_CIRCLE, BloodCircleRenderer::new);
		EntityRendererRegistry.register(MagusEntities.HOLY, HolyRenderer::new);
		EntityRendererRegistry.register(MagusEntities.DAWN_CIRCLE, DawnCircleRenderer::new);
		EntityRendererRegistry.register(MagusEntities.PROP, PropRenderer::new);
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
				helper.register(new RobeLayer(avatar));
				helper.register(new CorruptionLayer(avatar));
				helper.register(new GraceLayer(avatar));
				helper.register(new PropLayer(avatar));
				helper.register(new WearLayer(avatar));
			}
		});
		EntityRendererRegistry.register(MagusEntities.MYTHIC, MythicRenderer::new);
		EntityRendererRegistry.register(MagusEntities.TRAINING_DUMMY, DummyRenderer::new);
		EntityRendererRegistry.register(MagusEntities.NOCTHAROTH, NoctharothRenderer::new);
		EntityRendererRegistry.register(MagusEntities.MICHAEL, MichaelRenderer::new);
		EntityRendererRegistry.register(MagusEntities.ARCH_DUKE, ArchDukeRenderer::new);
		EntityRendererRegistry.register(MagusEntities.SOUL_TOTEM, SoulTotemRenderer::new);
		EntityRendererRegistry.register(MagusEntities.RITUAL, RitualRenderer::new);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(flopfleee.projectmagus.ritual.MagusBlocks.PLINTH, PlinthRenderer::new);
		// The machinery of the Forge is all in one piece, and a box round one block of it gives the game away.
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> {
			var level = net.minecraft.client.Minecraft.getInstance().level;
			return level == null || !(level.getBlockState(outline.pos()).getBlock() instanceof flopfleee.projectmagus.kiln.StationBlock || level.getBlockState(outline.pos()).getBlock() instanceof flopfleee.projectmagus.gloam.GloamStation || level.getBlockState(outline.pos()).getBlock() instanceof flopfleee.projectmagus.gloam.GloamBlocks.Arch);
		});
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(flopfleee.projectmagus.ritual.MagusBlocks.STATION_ENTITY, StationRenderer::new);
		EntityRendererRegistry.register(MagusEntities.CINDER_ACOLYTE, c -> new CinderMageRenderer(c, flopfleee.projectmagus.entity.CinderMage.Rank.ACOLYTE));
		EntityRendererRegistry.register(MagusEntities.CINDER_WARDEN, c -> new CinderMageRenderer(c, flopfleee.projectmagus.entity.CinderMage.Rank.WARDEN));
		EntityRendererRegistry.register(MagusEntities.CINDERWRIGHT, c -> new CinderMageRenderer(c, flopfleee.projectmagus.entity.CinderMage.Rank.WRIGHT));
		EntityRendererRegistry.register(MagusEntities.EMBER, CinderMageRenderer.Ember::new);
		EntityRendererRegistry.register(MagusEntities.FIRST_TRY, FirstTryRenderer::new);
		for (var type : java.util.List.of(MagusEntities.DUSK_HOUND, MagusEntities.HUNTSMAN, MagusEntities.NIGHTMARE)) {
			EntityRendererRegistry.register(type, c -> new DuskRenderer.Hunter(c, type == MagusEntities.DUSK_HOUND ? flopfleee.projectmagus.entity.DuskMob.Kind.HOUND : type == MagusEntities.HUNTSMAN ? flopfleee.projectmagus.entity.DuskMob.Kind.HUNTSMAN : flopfleee.projectmagus.entity.DuskMob.Kind.NIGHTMARE));
		}
		EntityRendererRegistry.register(MagusEntities.DUSK_HART, c -> new DuskRenderer.Beast(c, true));
		EntityRendererRegistry.register(MagusEntities.MOON_MOTH, c -> new DuskRenderer.Beast(c, false));
		EntityRendererRegistry.register(MagusEntities.SHADOW_WHALE, WhaleRenderer::new);
		EntityRendererRegistry.register(MagusEntities.WHALE_PART, WhaleRenderer::new);
		EntityRendererRegistry.register(MagusEntities.HUSHED_CUB, c -> new DuskRenderer.Folk(c, flopfleee.projectmagus.entity.Hushed.Rank.CUB));
		EntityRendererRegistry.register(MagusEntities.HUSHED_STALKER, c -> new DuskRenderer.Folk(c, flopfleee.projectmagus.entity.Hushed.Rank.STALKER));
		EntityRendererRegistry.register(MagusEntities.HUSHED_SEER, c -> new DuskRenderer.Folk(c, flopfleee.projectmagus.entity.Hushed.Rank.SEER));
		EntityRendererRegistry.register(MagusEntities.DUSK_ARROW, DuskRenderer.Arrow::new);
		EntityRendererRegistry.register(MagusEntities.DART, CrossRenderer.Dart::new);
		EntityRendererRegistry.register(MagusEntities.DEED, CrossRenderer.Deed::new);
		EntityRendererRegistry.register(MagusEntities.FOOTPAD, c -> new CrossRenderer.Road(c, "footpad", 0.4F));
		EntityRendererRegistry.register(MagusEntities.BAILIFF, c -> new CrossRenderer.Road(c, "bailiff", 0.6F));
		EntityRendererRegistry.register(MagusEntities.TOLL_TROLL, c -> new CrossRenderer.Road(c, "toll_troll", 1.1F));
		EntityRendererRegistry.register(MagusEntities.PACK_SNAIL, CrossRenderer.Snail::new);
		EntityRendererRegistry.register(MagusEntities.STALLKEEPER, CrossRenderer.Keeper::new);
		EntityRendererRegistry.register(MagusEntities.COLLECTOR, CollectorRenderer::new);
		EntityRendererRegistry.register(MagusEntities.HOURGUARD, c -> new HourRenderer.Guard(c, "hourguard", 0.5F));
		EntityRendererRegistry.register(MagusEntities.HOUR_ARCHER, c -> new HourRenderer.Guard(c, "hour_archer", 0.45F));
		EntityRendererRegistry.register(MagusEntities.TOCK, c -> new HourRenderer.Guard(c, "tock", 0.35F));
		EntityRendererRegistry.register(MagusEntities.ECHO, c -> new HourRenderer.Guard(c, "hour_echo", 0.2F));
		EntityRendererRegistry.register(MagusEntities.PALACE_COLOSSUS, c -> new HourRenderer.Guard(c, "palace_colossus", 1.6F));
		EntityRendererRegistry.register(MagusEntities.COURTIER, HourRenderer.Court::new);
		EntityRendererRegistry.register(MagusEntities.MAYFLY, HourRenderer.Fly::new);
		EntityRendererRegistry.register(MagusEntities.STILL_KING, StillKingRenderer::new);
		EntityRendererRegistry.register(MagusEntities.RISEN, RisenRenderer::new);
		EntityRendererRegistry.register(MagusEntities.AEON_COPY, RisenRenderer.Copy::new);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(flopfleee.projectmagus.ritual.MagusBlocks.HELD_ENTITY, HourRenderer.Held::new);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(flopfleee.projectmagus.ritual.MagusBlocks.DOORWAY_ENTITY, DoorwayRenderer::new);
		EntityRendererRegistry.register(MagusEntities.KIND_VAYLE, c -> new VayleRenderer<>(c, true));
		EntityRendererRegistry.register(MagusEntities.VAYLE_DREAM, c -> new VayleRenderer<>(c, false));
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(flopfleee.projectmagus.ritual.MagusBlocks.LOOM_ENTITY, LoomRenderer::new);
		EntityRendererRegistry.register(MagusEntities.SLAG_HOUND, KilnMobRenderer::new);
		EntityRendererRegistry.register(MagusEntities.KILNBACK, KilnBeastRenderer::new);
		EntityRendererRegistry.register(MagusEntities.ASHLING, KilnBeastRenderer::new);
		EntityRendererRegistry.register(MagusEntities.UNFINISHED, KilnMobRenderer::new);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(flopfleee.projectmagus.ritual.MagusBlocks.BOARD_ENTITY, BoardRenderer::new);
	}

	private static void model(SubmitNodeCollector out, PoseStack poses, String model, RenderType type, int light, int tint, Consumer<GeoModel> pose) {
		Draw.model(poses, out, model, type, light, tint, pose);
	}

	// ------------------------------------------------------------------ Soul Swarm

	static class SoulRenderer extends MagicRenderer<SoulEntity> {
		SoulRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<SoulEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int colour = Spell.SOUL_SWARM.colour;
			float fade = s.stage == SoulEntity.FADE ? 1 - Mth.clamp(s.stageAge / 9, 0, 1) : Mth.clamp(s.age / 6, 0, 1);
			int seed = s.entity.seed();
			float phase = seed % 100;
			float hunt = s.stage == SoulEntity.HUNT ? Mth.clamp(s.stageAge / 6, 0, 1) : 0;

			List<Vec3> trail = new ArrayList<>();
			trail.add(Vec3.ZERO);
			Vec3 here = new Vec3(s.x, s.y, s.z);
			for (Vec3 old : s.entity.trail) {
				if (old.distanceToSqr(here) > 0.02) {
					trail.add(old.subtract(here));
				}
			}
			Draw.ribbon(poses, out, MagusRenderTypes.glow("wisp_trail"), trail, camera, 0.34F, 0.04F, Draw.alpha(colour, 0.55F * fade), Draw.alpha(0x1B6E9C, 0));
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.95F + 0.1F * Mth.sin(s.age * 0.4F + phase), 0, Draw.alpha(colour, 0.32F * fade));

			poses.pushPose();
			poses.rotateDegrees(Axis.YP, 180 - s.entity.getYRot(s.partial));
			poses.rotateDegrees(Axis.XP, -s.entity.getXRot(s.partial) * 0.8F);
			poses.rotateDegrees(Axis.ZP, Mth.sin(s.age * 0.25F + phase) * 12);
			float scale = (0.78F + (seed % 7) * 0.03F) * (0.4F + 0.6F * fade);
			poses.scale(-scale, -scale, scale);
			float age = s.age;
			Consumer<GeoModel> pose = m -> {
				float reach = Mth.lerp(hunt, 0.35F, 1.5F) + Mth.sin(age * 0.5F + phase) * 0.18F;
				m.bone("arm_left").xRot = -reach;
				m.bone("arm_right").xRot = -reach - Mth.sin(age * 0.7F + phase) * 0.2F;
				m.bone("arm_left").yRot = 0.15F;
				m.bone("arm_right").yRot = -0.15F;
				m.bone("jaw").xRot = 0.15F + hunt * 0.45F + Mth.sin(age * 0.9F + phase) * 0.12F;
				m.bone("body").xRot = hunt * 0.55F;
				for (int i = 0; i < 5; i++) {
					m.bone("tatter" + i).xRot = hunt * 0.5F + 0.25F + Mth.sin(age * 0.45F + i * 1.3F + phase) * 0.35F;
				}
			};
			model(out, poses, "soul", RenderTypes.entityTranslucentEmissive(SOUL), Draw.FULL_BRIGHT, Draw.alpha(0xD8FFF6, 0.78F * fade), pose);
			model(out, poses, "soul", RenderTypes.eyes(SOUL_GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, fade), pose);
			poses.popPose();
		}
	}

	// ------------------------------------------------------------------ Ossuary Wall

	public static class SkullWallRenderer extends MagicRenderer<SkullWallEntity> {
		/** When each skull last snapped its jaws, by wall. Filled in by the client when a WALL_BITE effect arrives. */
		private static final Map<Integer, float[]> BITES = new HashMap<>();
		private static final int COLUMNS = 7;
		private static final int ROWS = 4;

		SkullWallRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		/** Where a skull sits before any animation: x runs along the wall, z points the way it faces. */
		private static Vec3 seat(int column, int row) {
			double x = (column - (COLUMNS - 1) / 2.0) * 0.82 + (row % 2 == 0 ? 0 : 0.41) - 0.2;
			double curve = -x * x * 0.075;
			return new Vec3(x, 0.02 + row * 0.74, curve);
		}

		/** Makes the skull nearest a world position lunge and bite. */
		public static void bite(SkullWallEntity wall, Vec3 at) {
			float[] times = BITES.computeIfAbsent(wall.getId(), id -> fresh());
			Vec3 local = at.subtract(wall.position()).yRot(wall.getYRot() * Mth.DEG_TO_RAD);
			int best = 0;
			double closest = Double.MAX_VALUE;
			for (int i = 0; i < COLUMNS * ROWS; i++) {
				Vec3 seat = seat(i % COLUMNS, i / COLUMNS);
				double distance = Mth.square(seat.x - local.x) + Mth.square(seat.y + 0.35 - local.y);
				// Don't make one skull do all the eating.
				distance += wall.tickCount - times[i] < 10 ? 0.6 : 0;
				if (distance < closest) {
					closest = distance;
					best = i;
				}
			}
			times[best] = wall.tickCount;
		}

		public static void forget(int id) {
			BITES.remove(id);
		}

		private static float[] fresh() {
			float[] times = new float[COLUMNS * ROWS];
			java.util.Arrays.fill(times, -100);
			return times;
		}

		@Override
		protected void draw(State<SkullWallEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			Minecraft minecraft = Minecraft.getInstance();
			// Whoever raised the wall sees through it in first person, so they can still read the fight.
			float sight = s.entity.getOwner() == minecraft.player && minecraft.options.getCameraType().isFirstPerson() ? 0.28F : 1;
			float[] bites = BITES.getOrDefault(s.entity.getId(), null);
			boolean crumbling = s.stage == SkullWallEntity.CRUMBLING;
			poses.rotateDegrees(Axis.YP, -s.entity.getYRot());
			RandomSource random = RandomSource.create(s.entity.seed());
			float up = crumbling ? 1 - Mth.clamp(s.stageAge / 10, 0, 1) : Mth.clamp(s.age / 5, 0, 1);

			// A sickly glow behind the bone, so the wall reads as magic from the far side too.
			poses.pushPose();
			poses.translate(0, 1.5, -0.25);
			Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 3.9F, 2.4F, 0, Draw.alpha(0x7CD84A, 0.34F * up * sight));
			poses.popPose();
			poses.pushPose();
			poses.translate(0, 0.04, 0.2);
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_bone"), 3.1F * Draw.easeOut(up), s.age * 1.2F, Draw.alpha(0x9BE85C, 0.65F * up));
			poses.popPose();

			for (int i = 0; i < COLUMNS * ROWS; i++) {
				int column = i % COLUMNS;
				int row = i / COLUMNS;
				Vec3 seat = seat(column, row);
				float jitterX = random.nextFloat() - 0.5F;
				float jitterY = random.nextFloat() - 0.5F;
				float roll = (random.nextFloat() - 0.5F) * 22;
				float yaw = (random.nextFloat() - 0.5F) * 26 - (float) seat.x * 5;
				float size = 0.98F + random.nextFloat() * 0.22F;
				float chatter = random.nextFloat() * 6.28F;

				// The wall slams up from the middle outwards, each skull a beat behind its neighbour.
				float delay = Math.abs(column - 3) * 0.45F + row * 0.55F;
				float rise = Draw.easeOutBack(Mth.clamp((s.age - delay) / 4.2F, 0, 1));
				if (s.age < delay) {
					continue;
				}
				float sinceBite = bites == null ? 100 : s.age - bites[i];
				float lunge = sinceBite < 9 ? Mth.sin(Mth.clamp(sinceBite / 9, 0, 1) * Mth.PI) : 0;
				float jaw = sinceBite < 9
						? (sinceBite < 2.5F ? 1.05F : sinceBite < 3.5F ? 0 : 0.35F * Mth.abs(Mth.sin(sinceBite * 2.4F)))
						: 0.1F + 0.09F * Mth.sin(s.age * 0.35F + chatter);
				double x = seat.x + jitterX * 0.14;
				double y = seat.y + jitterY * 0.12 - (1 - rise) * (2.2 + row * 0.6);
				double z = seat.z + 0.55 * lunge + 0.05 * Mth.sin(s.age * 0.12F + chatter);
				float alpha = sight;
				float tumble = 0;
				if (crumbling) {
					float t = Math.max(0, s.stageAge - row * 0.4F - random.nextFloat() * 2);
					double push = 0.05 + 0.09 * random.nextFloat();
					x += (seat.x * 0.05 + jitterX * 0.16) * t;
					y = Math.max(0.05, y + 0.1 * t - 0.032 * t * t);
					z += push * t;
					tumble = t * (9 + 14 * jitterX);
					alpha = sight * (1 - Mth.clamp((s.stageAge - 8) / 8, 0, 1));
				}
				if (alpha <= 0.02F) {
					continue;
				}
				poses.pushPose();
				poses.translate(x, y, z);
				poses.rotateDegrees(Axis.YP, 180 + yaw);
				poses.rotateDegrees(Axis.ZP, roll + tumble);
				poses.rotateDegrees(Axis.XP, -lunge * 14 + tumble);
				float scale = size * (1 + lunge * 0.28F);
				poses.scale(-scale, -scale, scale);
				float jawAngle = crumbling ? 0.5F : jaw;
				Consumer<GeoModel> pose = m -> m.bone("jaw").xRot = jawAngle;
				RenderType bone = alpha > 0.99F ? RenderTypes.entityCutout(SKULL) : RenderTypes.entityTranslucent(SKULL);
				model(out, poses, "skull", bone, s.lightCoords, Draw.alpha(0xFFFFFF, alpha), pose);
				float eyes = crumbling ? 1 - Mth.clamp(s.stageAge / 4, 0, 1) : 0.75F + 0.25F * Mth.sin(s.age * 0.3F + chatter);
				model(out, poses, "skull", RenderTypes.eyes(SKULL_GLOW), Draw.FULL_BRIGHT, Draw.alpha(sinceBite < 9 ? 0xFFFFFF : 0xC8FFA0, eyes * sight), pose);
				poses.popPose();
			}
		}
	}

	// ------------------------------------------------------------------ Skybreaker

	static class StormRenderer extends MagicRenderer<StormEntity> {
		private static final double CLOUD = 15;

		StormRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<StormEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int colour = Spell.SKYBREAKER.colour;
			boolean done = s.stage >= StormEntity.STRUCK;
			boolean struck = s.stage == StormEntity.STRUCK || s.stage == StormEntity.ABSORBED;
			float fade = done ? 1 - Mth.clamp(s.stageAge / (struck ? 16 : 6), 0, 1) : Mth.clamp(s.age / 4, 0, 1);
			float radius = (float) StormEntity.RADIUS;
			long flicker = s.entity.seed() + (long) (s.age / 1.6F) * 7919L;

			// The warning on the ground. The inner ring closes in; when it meets the centre, the bolt lands.
			if (s.stage != StormEntity.ABSORBED) {
				poses.pushPose();
				poses.translate(0, 0.06, 0);
				int ring = s.stage == StormEntity.LOCKED ? 0xDFF0FF : colour;
				Draw.disc(poses, out, MagusRenderTypes.glow("mandala_storm"), radius * 1.12F, s.age * (s.stage == StormEntity.LOCKED ? 7 : 2.5F), Draw.alpha(ring, 0.95F * fade));
				if (!done) {
					float closing = 1 - Mth.clamp(s.age / 24, 0, 1);
					poses.translate(0, 0.02, 0);
					Draw.disc(poses, out, MagusRenderTypes.glow("ring"), radius * (0.12F + closing), 0, Draw.alpha(0xFFFFFF, 0.9F * fade));
				}
				poses.popPose();
			}

			// A whirl of black cloud overhead.
			RandomSource random = RandomSource.create(s.entity.seed());
			float gather = Draw.easeOut(s.age / 14);
			for (int i = 0; i < 26; i++) {
				float ringAt = random.nextFloat();
				float angle = random.nextFloat() * Mth.TWO_PI + s.age * (0.05F + 0.05F * (1 - ringAt));
				double distance = (0.8 + ringAt * 6.5) * (1.6 - 0.6 * gather);
				Vec3 at = new Vec3(Math.cos(angle) * distance, CLOUD + random.nextFloat() * 1.8 + ringAt * 1.1, Math.sin(angle) * distance);
				Draw.sprite(poses, out, MagusRenderTypes.haze("smoke"), facing, at, 1.9F + random.nextFloat() * 1.5F, random.nextFloat() * 360 + s.age, Draw.alpha(i % 4 == 0 ? 0x3E4A66 : 0x1C2233, 0.62F * gather * fade));
			}
			float hum = done ? fade : gather;
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, CLOUD, 0), 6.5F, 0, Draw.alpha(colour, (0.18F + 0.14F * Mth.sin(s.age * 2.3F)) * hum));

			// Arcs run from the caster's raised hands up into the storm.
			LivingEntity owner = s.entity.getOwner();
			if (owner != null && !done && s.age > 4) {
				Vec3 hands = owner.getPosition(s.partial).add(0, owner.getBbHeight() + 0.55, 0).subtract(s.x, s.y, s.z);
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, hands, 0.9F + 0.5F * Mth.clamp(s.age / 24, 0, 1), 0, Draw.alpha(colour, 0.8F));
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, hands, 0.4F, 0, Draw.alpha(0xFFFFFF, 0.9F));
				for (int i = 0; i < 2; i++) {
					RandomSource aim = RandomSource.create(flicker + i);
					Vec3 cloud = new Vec3(aim.triangle(0, 3), CLOUD, aim.triangle(0, 3));
					Draw.bolt(poses, out, hands, hands.lerp(cloud, 0.75).add(0, 1, 0), camera, 0.035F, 2, colour, 0.75F, flicker + i * 31);
				}
				if (s.stage == StormEntity.LOCKED) {
					// Thin feelers touch down first.
					RandomSource aim = RandomSource.create(flicker + 77);
					double a = aim.nextFloat() * Mth.TWO_PI;
					Draw.bolt(poses, out, new Vec3(aim.triangle(0, 2), CLOUD, aim.triangle(0, 2)), new Vec3(Math.cos(a) * radius, 0, Math.sin(a) * radius), camera, 0.025F, 1, colour, 0.55F, flicker + 78);
				}
			}

			if (struck && s.stageAge < 13) {
				float floor = s.stage == StormEntity.ABSORBED ? s.entity.power() + 0.12F : 0;
				float power = 1 - Mth.clamp((s.stageAge - 5) / 8, 0, 1);
				Vec3 top = new Vec3(0, CLOUD + 1, 0);
				Vec3 bottom = new Vec3(0, floor, 0);
				float thick = 0.3F * (1.25F - 0.5F * Mth.clamp(s.stageAge / 8, 0, 1));
				Draw.bolt(poses, out, top, bottom, camera, thick, 7, colour, power, flicker);
				Draw.bolt(poses, out, top.add(0.8, 0, -0.5), bottom, camera, thick * 0.45F, 4, 0xB7D4FF, power, flicker + 5);
				Draw.bolt(poses, out, top.add(-0.9, 0, 0.6), bottom, camera, thick * 0.45F, 4, 0x8E8BFF, power, flicker + 9);
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(top, bottom), camera, 1.5F, 1.9F, Draw.alpha(colour, 0.25F * power), Draw.alpha(colour, 0.7F * power));
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, bottom.add(0, 0.2, 0), 3.4F, 0, Draw.alpha(0xEAF4FF, 0.85F * power));
			}
		}
	}

	// ------------------------------------------------------------------ Zenith Aegis

	static class AegisRenderer extends MagicRenderer<AegisEntity> {
		AegisRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<AegisEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int gold = Spell.ZENITH_AEGIS.colour;
			boolean charged = s.stage == AegisEntity.CHARGED;
			float fade = s.stage == AegisEntity.FADING ? 1 - Mth.clamp(s.stageAge / 8, 0, 1) : 1;
			float open = Draw.easeOutBack(s.age / 5) * (0.6F + 0.4F * fade);
			// The blast drives the shield down, then it springs back.
			float dip = charged ? -0.34F * Mth.clamp(1 - s.stageAge / 9, 0, 1) * Mth.cos(s.stageAge * 0.9F) : 0;
			float power = charged ? 1 - Mth.clamp((s.stageAge - 10) / 14, 0, 1) : 0;
			int light = charged ? Draw.mix(gold, 0xDDEBFF, power * 0.8F) : gold;
			poses.translate(0, dip, 0);

			poses.pushPose();
			poses.rotateDegrees(Axis.YP, s.age * 3.2F);
			poses.scale(-1.05F * open, -1.05F * open, 1.05F * open);
			float spread = 0.06F * Mth.sin(s.age * 0.3F) + power * 0.16F;
			Consumer<GeoModel> pose = m -> {
				for (int i = 0; i < 8; i++) {
					// Plates flare outwards as they take the strain.
					m.bone("plate" + i).xRot += spread;
				}
			};
			model(out, poses, "aegis", RenderTypes.entityTranslucent(AEGIS), Draw.FULL_BRIGHT, Draw.alpha(charged ? Draw.mix(0xFFFFFF, 0xCFE4FF, power) : 0xFFFFFF, fade), pose);
			poses.popPose();

			poses.pushPose();
			poses.translate(0, 0.3, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_aegis"), 2.75F * open, -s.age * 4, Draw.alpha(light, 0.85F * fade));
			poses.translate(0, 0.16, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_aegis"), 1.7F * open, s.age * 6, Draw.alpha(light, 0.6F * fade));
			poses.popPose();
			poses.pushPose();
			poses.translate(0, -0.15, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("glow"), 2.9F * open, 0, Draw.alpha(light, (0.3F + power * 0.5F) * fade));
			// Light spills down round the holder so the protected circle is easy to read.
			Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), 2.35F * open, 2.35F * open, -2.4F, s.age * 0.03F, 6, Draw.alpha(light, (0.2F + power * 0.08F) * fade), Draw.alpha(light, 0));
			poses.popPose();

			if (power > 0.02F) {
				long flicker = s.entity.seed() + (long) (s.age / 1.5F) * 131L;
				RandomSource random = RandomSource.create(flicker);
				for (int i = 0; i < 6; i++) {
					double a = random.nextFloat() * Mth.TWO_PI;
					double b = a + random.triangle(0, 1.1);
					Vec3 from = new Vec3(Math.cos(a) * 0.3, 0.5, Math.sin(a) * 0.3);
					Vec3 to = new Vec3(Math.cos(b) * 2.6, 0.05, Math.sin(b) * 2.6);
					Draw.bolt(poses, out, from, to, camera, 0.045F, 1, 0x8FC2FF, power, flicker + i * 17);
				}
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 0.4, 0), 2.2F * power, 0, Draw.alpha(0xFFFFFF, 0.8F * power));
			}
		}
	}

	// ------------------------------------------------------------------ Rift Strike

	static class RiftRenderer extends MagicRenderer<RiftEntity> {
		RiftRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<RiftEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			float life = Math.max(1, s.entity.power());
			float open = Draw.easeOutBack(s.age / 7) * (1 - Mth.clamp((s.age - life + 5) / 5, 0, 1));
			if (open <= 0.01F) {
				return;
			}
			int violet = Spell.RIFT_STRIKE.colour;
			poses.translate(0, 0.95, 0);
			poses.rotateDegrees(Axis.YP, -s.entity.getYRot(s.partial));
			float width = 1.25F * open;
			float height = 1.7F * (0.35F + 0.65F * open);
			Draw.panel(poses, out, MagusRenderTypes.glow("glow"), width * 2.1F, height * 1.7F, 0, Draw.alpha(violet, 0.5F * open));
			// A black hole in the air first, then light round its edge.
			Draw.panel(poses, out, MagusRenderTypes.haze("rift_hole"), width, height, 0, Draw.alpha(0x12041F, 0.96F));
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.scale(width, height, 1);
				poses.translate(0, 0, (i - 1) * 0.03);
				Draw.panel(poses, out, MagusRenderTypes.glow("rift_rim"), 1.08F + i * 0.05F, 1.08F + i * 0.05F, s.age * (11 - i * 17) + i * 120, Draw.alpha(i == 1 ? 0xFFE3FF : violet, 0.95F - i * 0.18F));
				poses.popPose();
			}
			long flicker = s.entity.seed() + (long) (s.age / 2) * 53L;
			RandomSource random = RandomSource.create(flicker);
			for (int i = 0; i < 3; i++) {
				double a = random.nextFloat() * Mth.TWO_PI;
				Vec3 rim = new Vec3(Math.cos(a) * width, Math.sin(a) * height, 0);
				Draw.bolt(poses, out, rim, rim.scale(1.35 + random.nextFloat() * 0.4).add(0, 0, random.triangle(0, 0.5)), camera.yRot(s.entity.getYRot() * Mth.DEG_TO_RAD), 0.022F, 0, violet, 0.9F * open, flicker + i);
			}
		}
	}

	// ------------------------------------------------------------------ Mirror Ward

	static class MirrorRenderer extends MagicRenderer<MirrorEntity> {
		MirrorRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<MirrorEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			boolean parried = s.stage == MirrorEntity.PARRIED;
			float open = Draw.easeOutBack(s.age / 3);
			float fade = parried ? 1 - Mth.clamp(s.stageAge / 10, 0, 1) : 1 - Mth.clamp((s.age - 8) / 4, 0, 1);
			int amber = parried ? 0xFFE0A8 : Spell.MIRROR_WARD.colour;
			float grow = parried ? 1 + Draw.easeOut(s.stageAge / 10) * 0.9F : 1;
			poses.rotateDegrees(Axis.YP, -s.entity.getYRot(s.partial));
			poses.rotateDegrees(Axis.XP, s.entity.getXRot(s.partial));
			// Two counter-spinning discs with a gap between them give it depth from the side.
			Draw.panel(poses, out, MagusRenderTypes.glow("mandala_mirror"), 1.05F * open * grow, 1.05F * open * grow, s.age * 14, Draw.alpha(amber, 0.95F * fade));
			poses.translate(0, 0, 0.14 * grow);
			Draw.panel(poses, out, MagusRenderTypes.glow("mandala_mirror"), 0.66F * open * grow, 0.66F * open * grow, -s.age * 20, Draw.alpha(0xFFC27A, 0.9F * fade));
			poses.translate(0, 0, -0.25);
			Draw.panel(poses, out, MagusRenderTypes.glow("glow"), 1.5F * grow, 1.5F * grow, 0, Draw.alpha(amber, 0.35F * fade));
		}
	}

	// ------------------------------------------------------------------ Scarlet Chains

	static class ChainRenderer extends MagicRenderer<ChainEntity> {
		ChainRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<ChainEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int red = Spell.SCARLET_CHAINS.colour;
			boolean dragging = s.stage == ChainEntity.BOUND;
			float fade = s.stage == ChainEntity.BROKEN ? 1 - Mth.clamp(s.stageAge / 9, 0, 1) : 1;
			LivingEntity owner = s.entity.getOwner();
			if (owner != null) {
				Vec3 hand = owner.getPosition(s.partial).add(0, owner.getBbHeight() * 0.72, 0)
						.add(Vec3.directionFromRotation(0, owner.getYRot(s.partial)).scale(0.6)).subtract(s.x, s.y, s.z);
				Minecraft minecraft = Minecraft.getInstance();
				if (owner == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) {
					// From your own eyes, it runs from the bottom right corner so you can see who is on the end of it.
					Vec3 look = owner.getViewVector(s.partial);
					Vec3 right = Vec3.directionFromRotation(0, owner.getViewYRot(s.partial) + 90);
					Vec3 down = look.cross(right).normalize();
					down = down.y > 0 ? down.scale(-1) : down;
					hand = owner.getEyePosition(s.partial).add(look.scale(1.1)).add(right.scale(0.95)).add(down.scale(0.85)).subtract(s.x, s.y, s.z);
				}
				double length = hand.length();
				int links = Math.min(70, (int) (length / 0.34));
				double sag = dragging ? 0.06 : 0.35;
				for (int strand = 0; strand < 2; strand++) {
					for (int i = 0; i < links; i++) {
						if (s.stage == ChainEntity.BROKEN && (i * 7 + strand) % 10 < s.stageAge) {
							continue; // links drop out as it dissolves
						}
						double t = (i + 0.5) / links;
						double wave = Math.sin(t * 9 + s.age * 0.7 + strand * Math.PI) * 0.16 * Math.sin(t * Math.PI);
						Vec3 across = hand.cross(new Vec3(0, 1, 0)).normalize();
						Vec3 at = hand.scale(1 - t).add(0, -Math.sin(t * Math.PI) * sag * length * 0.1 + wave, 0).add(across.scale(wave * (strand == 0 ? 1 : -1)));
						poses.pushPose();
						poses.translate(at.x, at.y, at.z);
						poses.rotate(new Quaternionf().rotationTo(0, 0, 1, (float) hand.x, (float) hand.y, (float) hand.z));
						poses.rotateDegrees(Axis.ZP, i * 90 + s.age * 5);
						poses.scale(0.62F, 0.62F, 0.62F);
						model(out, poses, "chain", RenderTypes.entityTranslucentEmissive(CHAIN), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, 0.95F * fade), m -> {
						});
						poses.popPose();
					}
				}
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(hand, Vec3.ZERO), camera, 0.3F, 0.3F, Draw.alpha(red, 0.5F * fade), Draw.alpha(red, 0.5F * fade));
			}
			if (s.stage == ChainEntity.BOUND) {
				// Bands close round the victim.
				float tight = Draw.easeOut(s.stageAge / 5);
				for (int i = 0; i < 3; i++) {
					poses.pushPose();
					poses.translate(0, (i - 1) * 0.5, 0);
					poses.rotateDegrees(Axis.ZP, (i - 1) * 16);
					Draw.tube(poses, out, MagusRenderTypes.glow("band"), 1.5F - 0.85F * tight, 1.5F - 0.85F * tight, 0.24F, s.age * (i % 2 == 0 ? 0.16F : -0.16F), 4, Draw.alpha(red, 0.95F), Draw.alpha(0xFF8A7A, 0.95F));
					poses.popPose();
				}
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 1.5F, 0, Draw.alpha(red, 0.35F));
			} else {
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.8F, 0, Draw.alpha(red, 0.8F * fade));
				Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, Vec3.ZERO, 0.6F, s.age * 20, Draw.alpha(0xFFD0D0, 0.9F * fade));
			}
		}
	}

	// ------------------------------------------------------------------ Frost Fangs

	static class FrostRenderer extends MagicRenderer<FrostEntity> {
		FrostRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<FrostEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			List<Vec3> path = new ArrayList<>();
			Vec3 here = new Vec3(s.x, s.y, s.z);
			Vec3 last = null;
			for (Vec3 step : s.entity.trail) {
				if (last == null || step.distanceToSqr(last) > 0.35) {
					path.add(step);
					last = step;
				}
			}
			boolean melting = s.stage == FrostEntity.MELTING;
			float sink = melting ? Mth.clamp((s.stageAge - 10) / 14, 0, 1) : 0;
			Direction travel = Direction.of(s.entity.getYRot());
			for (int i = 0; i < path.size(); i++) {
				Vec3 at = path.get(i).subtract(here);
				// Seed from where the fang stands, so it keeps its shape as the line grows past it.
				RandomSource random = RandomSource.create((long) (path.get(i).x * 31) * 73856093L ^ (long) (path.get(i).z * 31) * 19349663L);
				float grown = Draw.easeOutBack((i + 0.4F + (melting ? s.stageAge : 0)) / 2.2F);
				for (int j = 0; j < 3; j++) {
					float side = (j - 1) * (0.55F + random.nextFloat() * 0.25F);
					float height = (j == 1 ? 1.25F : 0.75F) * (0.8F + random.nextFloat() * 0.5F) * grown * (1 - sink);
					if (height <= 0.02F) {
						continue;
					}
					poses.pushPose();
					poses.translate(at.x + travel.z * side, at.y - 0.08, at.z - travel.x * side);
					poses.rotateDegrees(Axis.YP, -s.entity.getYRot() + (random.nextFloat() - 0.5F) * 50);
					poses.rotateDegrees(Axis.XP, 18 + random.nextFloat() * 16);
					poses.rotateDegrees(Axis.ZP, -side * 26);
					poses.scale(-1, -height, 1);
					model(out, poses, "ice_fang", RenderTypes.entityTranslucentEmissive(ICE), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, 0.92F), m -> {
					});
					poses.popPose();
				}
				poses.pushPose();
				poses.translate(at.x, at.y + 0.04, at.z);
				Draw.disc(poses, out, MagusRenderTypes.glow("frost"), 1.35F * Mth.clamp(grown, 0, 1), i * 47, Draw.alpha(Spell.FROST_FANGS.colour, 0.55F * (1 - sink)));
				poses.popPose();
			}
			if (!melting) {
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 0.5, 0), 1.6F, 0, Draw.alpha(Spell.FROST_FANGS.colour, 0.5F));
			}
		}

		private record Direction(double x, double z) {
			static Direction of(float yaw) {
				Vec3 v = Vec3.directionFromRotation(0, yaw);
				return new Direction(v.x, v.z);
			}
		}
	}

	// ------------------------------------------------------------------ Void Star

	static class VoidStarRenderer extends MagicRenderer<VoidStarEntity> {
		VoidStarRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<VoidStarEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int violet = Spell.VOID_STAR.colour;
			boolean collapsing = s.stage == VoidStarEntity.COLLAPSING;
			float t = collapsing ? Mth.clamp(s.stageAge / 9, 0, 1) : 0;
			float size = Draw.easeOutBack(s.age / 8) * (1 - t * 0.85F);
			if (collapsing && s.stageAge > 10) {
				return;
			}
			float pulse = 1 + 0.06F * Mth.sin(s.age * 0.5F);
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 2.4F * pulse * (1 + t), 0, Draw.alpha(violet, 0.55F));
			// Tilted accretion rings.
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.rotateDegrees(Axis.ZP, 24 - i * 31);
				poses.rotateDegrees(Axis.XP, i * 38);
				Draw.disc(poses, out, MagusRenderTypes.glow("accretion"), (1.75F - i * 0.28F) * size * pulse, s.age * (13 + i * 9 + t * 60), Draw.alpha(i == 1 ? 0xFF9BE8 : 0xB48CFF, 0.9F));
				poses.popPose();
			}
			Draw.sprite(poses, out, MagusRenderTypes.haze("orb"), facing, Vec3.ZERO, 0.62F * size, 0, Draw.alpha(0x05010C, 1));
			Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 0.74F * size * pulse, 0, Draw.alpha(0xE8D4FF, 1));
			if (collapsing) {
				Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, 3.6F * (1 - t), 0, Draw.alpha(0xFFFFFF, t));
			}
		}
	}

	// ------------------------------------------------------------------ Titan's Rise

	static class PillarRenderer extends MagicRenderer<PillarEntity> {
		PillarRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<PillarEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int amber = Spell.TITANS_RISE.colour;
			boolean risen = s.stage == PillarEntity.RISEN;
			float warn = risen ? 1 - Mth.clamp(s.stageAge / 10, 0, 1) : Mth.clamp(s.age / 10, 0, 1);
			poses.pushPose();
			poses.translate(0, 0.05, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("cracks"), (float) PillarEntity.RADIUS * 1.5F * (0.5F + 0.5F * warn), s.entity.seed() % 360, Draw.alpha(risen ? 0xFFE0A0 : amber, warn));
			Draw.disc(poses, out, MagusRenderTypes.glow("ring"), (float) PillarEntity.RADIUS * 1.15F, 0, Draw.alpha(amber, 0.8F * warn));
			poses.popPose();
			if (!risen) {
				return;
			}
			float up = Draw.easeOutBack(s.stageAge / 3.2F) * (1 - Mth.clamp((s.stageAge - 11) / 8, 0, 1));
			poses.translate(0, -2.75 + 2.75 * up, 0);
			poses.rotateDegrees(Axis.YP, 180 - s.entity.getYRot());
			poses.scale(-1.25F, -1.25F, 1.25F);
			Consumer<GeoModel> still = m -> {
			};
			model(out, poses, "titan_fist", RenderTypes.entityCutout(PILLAR), s.lightCoords, 0xFFFFFFFF, still);
			model(out, poses, "titan_fist", RenderTypes.eyes(PILLAR_GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, Mth.clamp(1.2F - s.stageAge / 16, 0, 1)), still);
		}
	}

	// ------------------------------------------------------------------ Spectral Blades

	static class BladeRenderer extends MagicRenderer<BladeEntity> {
		BladeRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<BladeEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int silver = Spell.SPECTRAL_BLADES.colour;
			float fade = s.stage == BladeEntity.STUCK ? 1 - Mth.clamp((s.stageAge - 12) / 12, 0, 1) : Mth.clamp(s.age / 5, 0, 1);
			if (s.stage == BladeEntity.FLYING) {
				List<Vec3> trail = new ArrayList<>();
				trail.add(Vec3.ZERO);
				Vec3 here = new Vec3(s.x, s.y, s.z);
				for (Vec3 old : s.entity.trail) {
					if (old.distanceToSqr(here) > 0.05) {
						trail.add(old.subtract(here));
					}
				}
				// Right in front of your eyes the trail would be a wall of light.
				float near = (float) Mth.clamp((camera.length() - 2) / 5, 0, 1);
				Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), trail, camera, 0.2F * near, 0.02F, Draw.alpha(0xB9A6FF, 0.75F), Draw.alpha(0x5A6BFF, 0));
			} else if (s.stage == BladeEntity.HANGING) {
				poses.translate(0, 0.05 * Mth.sin(s.age * 0.3F + s.entity.seed() % 7), 0);
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 0.75F, 0, Draw.alpha(0x9C8CFF, 0.45F * fade));
			poses.rotateDegrees(Axis.YP, -s.entity.getYRot(s.partial));
			poses.rotateDegrees(Axis.XP, s.entity.getXRot(s.partial));
			poses.rotateDegrees(Axis.ZP, s.stage == BladeEntity.FLYING ? s.age * 34 : 90);
			float grow = Draw.easeOutBack(s.age / 6);
			poses.scale(grow, grow, grow);
			model(out, poses, "blade", RenderTypes.entityTranslucentEmissive(BLADE), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, 0.95F * fade), m -> {
			});
			poses.translate(0, 0, 0.35);
			Draw.panel(poses, out, MagusRenderTypes.glow("star"), 0.2F, 0.2F, 0, Draw.alpha(silver, 0.8F * fade));
		}
	}

	// ------------------------------------------------------------------ Emerald Fist

	static class FistRenderer extends MagicRenderer<FistEntity> {
		FistRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<FistEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int green = Spell.EMERALD_FIST.colour;
			boolean spent = s.stage == FistEntity.SPENT;
			float fade = spent ? 1 - Mth.clamp(s.stageAge / 8, 0, 1) : Mth.clamp(s.age / 2, 0, 1);
			float grow = Draw.easeOutBack(s.age / 4) * (spent ? 1 + 0.35F * Draw.easeOut(s.stageAge / 8) : 1);
			poses.translate(0, 0.9, 0);
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 2.5F, 0, Draw.alpha(green, 0.5F * fade));
			poses.rotateDegrees(Axis.YP, -s.entity.getYRot(s.partial));
			poses.rotateDegrees(Axis.XP, s.entity.getXRot(s.partial));
			// Rings of light stream off the wrist, like a will being pushed into shape.
			for (int i = 0; i < 4; i++) {
				float along = (s.age * 0.16F + i * 0.25F) % 1;
				poses.pushPose();
				poses.translate(0, 0, -0.7 - along * 2.6);
				Draw.panel(poses, out, MagusRenderTypes.glow("ring"), 0.75F * (1 - along * 0.5F), 0.75F * (1 - along * 0.5F), 0, Draw.alpha(green, 0.8F * (1 - along) * fade));
				poses.popPose();
			}
			poses.pushPose();
			poses.scale(grow, grow, grow);
			poses.rotateDegrees(Axis.YP, 180);
			poses.scale(-1.5F, -1.5F, 1.5F);
			Consumer<GeoModel> still = m -> {
			};
			model(out, poses, "light_fist", RenderTypes.entityTranslucentEmissive(FIST), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, 0.88F * fade), still);
			poses.popPose();
			poses.translate(0, 0, 1.2);
			Draw.panel(poses, out, MagusRenderTypes.glow("wind_ring"), 1.5F * grow, 1.5F * grow, s.age * 24, Draw.alpha(0xB9FFD0, 0.6F * fade));
		}
	}

	// ------------------------------------------------------------------ Stasis

	static class StasisRenderer extends MagicRenderer<StasisEntity> {
		StasisRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<StasisEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int lime = Spell.STASIS.colour;
			float radius = (float) StasisEntity.RADIUS;
			float open = s.stage == StasisEntity.OPENING ? Draw.easeOut(s.stageAge / 9) : 1;
			float fade = s.stage == StasisEntity.CLOSING ? 1 - Mth.clamp(s.stageAge / 8, 0, 1) : open;
			poses.translate(0, 0.05, 0);
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_clock"), radius * open, -s.age * 0.8F, Draw.alpha(lime, 0.9F * fade));
			// Two clock hands sweep the floor. They run down as the dome does.
			float left = s.stage == StasisEntity.HOLDING ? 1 - Mth.clamp(s.stageAge / 65, 0, 1) : s.stage == StasisEntity.OPENING ? 1 : 0;
			Draw.disc(poses, out, MagusRenderTypes.glow("clock_hand"), radius * 0.78F, -360 * left, Draw.alpha(0xF4FFD0, fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("clock_hand"), radius * 0.5F, -s.age * 1.5F, Draw.alpha(0xF4FFD0, 0.9F * fade));
			Draw.dome(poses, out, MagusRenderTypes.glow("hex"), radius * open, s.age * 0.004F, 7, Draw.alpha(lime, 0.5F * fade), Draw.alpha(0xF0FFC0, 0.12F * fade));
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.translate(0, 0.5 + i * 1.05, 0);
				float at = Mth.sqrt(Math.max(0, radius * radius - (float) Mth.square(0.5 + i * 1.05)));
				Draw.disc(poses, out, MagusRenderTypes.glow("ring"), at * open * 1.1F, 0, Draw.alpha(lime, 0.35F * fade));
				poses.popPose();
			}
		}
	}

	// ------------------------------------------------------------------ Wyrmfire

	static class DragonRenderer extends MagicRenderer<DragonEntity> {
		DragonRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<DragonEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int rose = Spell.WYRMFIRE.colour;
			boolean breathing = s.stage == DragonEntity.BREATHING;
			float fade = s.stage == DragonEntity.SINKING ? 1 - Mth.clamp(s.stageAge / 8, 0, 1) : Mth.clamp(s.age / 7, 0, 1);
			// The caster would otherwise be looking at the inside of its skull.
			Minecraft minecraft = Minecraft.getInstance();
			if (s.entity.getOwner() == minecraft.player) {
				fade *= minecraft.options.getCameraType().isFirstPerson() ? 0.22F : 0.4F;
			}
			float rise = Draw.easeOutBack(s.age / 10);
			poses.translate(0, 0.55 * rise - 0.35 + 0.04 * Mth.sin(s.age * 0.25F), 0);
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, new Vec3(0, 0.3, 0), 2.6F, 0, Draw.alpha(rose, (breathing ? 0.5F : 0.3F) * fade));
			poses.rotateDegrees(Axis.YP, -s.entity.getYRot(s.partial));
			poses.rotateDegrees(Axis.XP, s.entity.getXRot(s.partial));
			poses.pushPose();
			poses.rotateDegrees(Axis.YP, 180);
			float size = 1.35F * (0.5F + 0.5F * rise);
			poses.scale(-size, -size, size);
			float gape = breathing ? 0.62F + 0.05F * Mth.sin(s.age * 1.7F) : 0.08F + 0.3F * Mth.clamp((s.age - 7) / 6, 0, 1);
			float shudder = breathing ? 0.02F * Mth.sin(s.age * 3.1F) : 0;
			Consumer<GeoModel> pose = m -> {
				m.bone("jaw").xRot = gape;
				m.bone("head").xRot = -gape * 0.35F + shudder;
			};
			model(out, poses, "dragon", RenderTypes.entityTranslucentEmissive(DRAGON), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, 0.85F * fade), pose);
			model(out, poses, "dragon", RenderTypes.eyes(DRAGON_GLOW), Draw.FULL_BRIGHT, Draw.alpha(0xFFFFFF, fade), pose);
			poses.popPose();
			if (breathing || s.stage == DragonEntity.RISING && s.age > 7) {
				Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), new Quaternionf(), new Vec3(0, 0.05, 1.5), breathing ? 0.9F : 0.45F, 0, Draw.alpha(0xFFD0E4, fade));
			}
		}
	}

	// ------------------------------------------------------------------ Reaper's Crescent

	static class CrescentRenderer extends MagicRenderer<CrescentEntity> {
		CrescentRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<CrescentEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int red = Spell.REAPERS_CRESCENT.colour;
			float fade = s.stage == CrescentEntity.SPENT ? 1 - Mth.clamp(s.stageAge / 6, 0, 1) : Mth.clamp(s.age / 2 + 0.3F, 0, 1);
			poses.rotateDegrees(Axis.YP, 180 - s.entity.getYRot(s.partial));
			poses.rotateDegrees(Axis.XP, -s.entity.getXRot(s.partial));
			poses.rotateDegrees(Axis.ZP, 7 * Mth.sin(s.age * 0.5F));
			float radius = (float) CrescentEntity.HALF_WIDTH * 1.22F * (0.55F + 0.45F * Draw.easeOut(s.age / 4));
			// The blade, thickened by stacking it, and the after-images it drags behind.
			for (int i = 0; i < 3; i++) {
				poses.pushPose();
				poses.translate(0, (i - 1) * 0.045, 0.9);
				Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), radius, 0, Draw.alpha(i == 1 ? 0xFFE8E4 : red, (i == 1 ? 0.95F : 0.8F) * fade));
				poses.popPose();
			}
			for (int i = 1; i < 5; i++) {
				poses.pushPose();
				poses.translate(0, 0, 0.9 + i * 0.5);
				Draw.disc(poses, out, MagusRenderTypes.glow("crescent"), radius * (1 - i * 0.05F), 0, Draw.alpha(i % 2 == 0 ? 0x6A0A2C : red, (0.42F - i * 0.08F) * fade));
				poses.popPose();
			}
		}
	}

	// ------------------------------------------------------------------ Sunspear

	static class SpearRenderer extends MagicRenderer<SpearEntity> {
		SpearRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<SpearEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int gold = Spell.SUNSPEAR.colour;
			float fade = s.stage == SpearEntity.SPENT ? 1 - Mth.clamp(s.stageAge / 4, 0, 1) : 1;
			Vec3 way = Vec3.directionFromRotation(s.entity.getXRot(s.partial), s.entity.getYRot(s.partial));
			Vec3 tip = way.scale(0.9);
			Vec3 tail = way.scale(-1.7);
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(tip, tail), camera, 0.3F, 0.1F, Draw.alpha(gold, 0.85F * fade), Draw.alpha(0xFF9A20, 0.6F * fade));
			Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(tip, tail), camera, 0.11F, 0.05F, Draw.alpha(0xFFFFFF, fade), Draw.alpha(0xFFF6C8, fade));
			// Sparks crawl over it, redrawn every tick.
			for (int i = 0; i < 2; i++) {
				Draw.bolt(poses, out, tail, tip, camera, 0.035F, 2, gold, 0.8F * fade, s.entity.seed() + (int) s.age * 7L + i * 31L);
			}
			Draw.sprite(poses, out, MagusRenderTypes.glow("star"), facing, tip, 0.9F, s.age * 40, Draw.alpha(0xFFF3B8, fade));
			Draw.sprite(poses, out, MagusRenderTypes.glow("glow"), facing, Vec3.ZERO, 1.5F, 0, Draw.alpha(gold, 0.45F * fade));
		}
	}

	// ------------------------------------------------------------------ Grave Hands

	static class GraveRenderer extends MagicRenderer<GraveEntity> {
		GraveRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<GraveEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			int moss = Spell.GRAVE_HANDS.colour;
			float radius = (float) GraveEntity.RADIUS;
			boolean stirring = s.stage == GraveEntity.STIRRING;
			float up = stirring ? 0.16F * Mth.clamp(s.stageAge / 12, 0, 1) : s.stage == GraveEntity.GRASPING ? 0.16F + 0.84F * Draw.easeOutBack(s.stageAge / 5) : 1 - Mth.clamp(s.stageAge / 9, 0, 1);
			float fade = s.stage == GraveEntity.SINKING ? up : Mth.clamp(s.age / 6, 0, 1);
			poses.pushPose();
			poses.translate(0, 0.05, 0);
			Draw.disc(poses, out, MagusRenderTypes.haze("smoke"), radius * 1.15F, s.age * 0.6F, Draw.alpha(0x2A2418, 0.75F * fade));
			Draw.disc(poses, out, MagusRenderTypes.glow("mandala_bone"), radius * (stirring ? 0.6F + 0.4F * Mth.clamp(s.stageAge / 10, 0, 1) : 1), s.age * 1.4F, Draw.alpha(moss, 0.75F * fade));
			poses.popPose();
			RandomSource random = RandomSource.create(s.entity.seed());
			for (int i = 0; i < 13; i++) {
				float angle = i * 2.4F + random.nextFloat() * 0.5F;
				float out_ = radius * Mth.sqrt((i + 0.6F) / 13.5F) * 0.94F;
				float lean = random.nextFloat() * 26 - 13;
				float scale = 1.15F + random.nextFloat() * 0.55F;
				float sway = Mth.sin(s.age * (0.22F + random.nextFloat() * 0.15F) + i * 2);
				float mine = Mth.clamp(up * 1.25F - random.nextFloat() * 0.25F, 0, 1.1F);
				if (mine <= 0) {
					continue;
				}
				poses.pushPose();
				poses.translate(Mth.cos(angle) * out_, -1.25 * scale * (1 - mine), Mth.sin(angle) * out_);
				poses.rotateDegrees(Axis.YP, random.nextFloat() * 360);
				poses.rotateDegrees(Axis.XP, lean + sway * 7);
				poses.scale(-scale, -scale, scale);
				float clutch = s.stage == GraveEntity.GRASPING ? 0.55F + 0.35F * sway : 0.2F;
				model(out, poses, "grave_hand", RenderTypes.entityCutout(GRAVE_HAND), s.lightCoords, 0xFFFFFFFF, m -> {
					m.bone("hand").xRot = -0.2F - 0.25F * clutch;
					for (int f = 0; f < 4; f++) {
						m.bone("finger" + f).xRot = -clutch * 0.7F;
						m.bone("tip" + f).xRot = -clutch * 1.1F;
					}
				});
				poses.popPose();
			}
		}
	}

	// ------------------------------------------------------------------ Raven Form

	static class RavenRenderer extends MagicRenderer<RavenEntity> {
		RavenRenderer(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		protected void draw(State<RavenEntity> s, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing) {
			boolean leaving = s.stage == RavenEntity.SCATTERING;
			float gone = leaving ? Mth.clamp(s.stageAge / 10, 0, 1) : 0;
			// Your own flock is smaller and spreads wider, so you can see where you are going.
			Minecraft minecraft = Minecraft.getInstance();
			boolean own = s.entity.getOwner() == minecraft.player;
			RandomSource random = RandomSource.create(s.entity.seed());
			float yaw = s.entity.getYRot(s.partial);
			for (int i = 0; i < 16; i++) {
				float speed = 0.35F + random.nextFloat() * 0.3F;
				float phase = random.nextFloat() * Mth.TWO_PI;
				float reach = (0.35F + random.nextFloat() * 0.75F) * (0.4F + 0.6F * Mth.clamp(s.age / 4, 0, 1)) + gone * 2.8F + (own ? 1.1F : 0);
				float turn = phase + s.age * speed * (i % 2 == 0 ? 1 : -1);
				double height = (random.nextFloat() - 0.5) * 1.5 + 0.2 * Mth.sin(s.age * 0.5F + phase) + gone * 1.6;
				float size = (own ? 0.4F : 0.62F + random.nextFloat() * 0.3F) * (1 - gone);
				if (size < 0.05F) {
					continue;
				}
				poses.pushPose();
				poses.translate(Mth.cos(turn) * reach, height, Mth.sin(turn) * reach);
				poses.rotateDegrees(Axis.YP, 180 - yaw + 24 * Mth.sin(turn));
				poses.rotateDegrees(Axis.ZP, 26 * Mth.cos(turn));
				poses.scale(-size, -size, size);
				float flap = Mth.sin(s.age * 1.5F + phase) * 0.85F;
				Consumer<GeoModel> beat = m -> {
					m.bone("wing_right").zRot = flap;
					m.bone("wing_left").zRot = -flap;
				};
				model(out, poses, "raven", RenderTypes.entityCutout(RAVEN), s.lightCoords, 0xFFFFFFFF, beat);
				model(out, poses, "raven", RenderTypes.eyes(RAVEN_GLOW), Draw.FULL_BRIGHT, 0xFFFFFFFF, beat);
				poses.popPose();
			}
		}
	}
}
