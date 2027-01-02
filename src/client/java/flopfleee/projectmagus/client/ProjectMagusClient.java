package flopfleee.projectmagus.client;

import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.client.anim.MagusAnimations;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.fx.FxWorld;
import flopfleee.projectmagus.client.fx.GeoModel;
import flopfleee.projectmagus.client.fx.MagusParticle;
import flopfleee.projectmagus.client.fx.MagusRenderTypes;
import flopfleee.projectmagus.client.hud.ClientMagic;
import flopfleee.projectmagus.client.hud.GrimoireScreen;
import flopfleee.projectmagus.client.hud.MagusHud;
import flopfleee.projectmagus.client.render.MagusRenderers;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.List;
import flopfleee.projectmagus.client.arena.ArenaHud;
import flopfleee.projectmagus.client.arena.Fight2D;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.SimpleReloadListener;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.Entity;

public class ProjectMagusClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MagusRenderTypes.init();
		MagusRenderers.init();
		MagusAnimations.init();
		MagusKeys.init();
		ClientMagic.init();
		MagusHud.init();
		FxWorld.init();
		DuelCamera.init();
		Fight2D.init();
		ArenaHud.init();
		if (FabricLoader.getInstance().isModLoaded("controllable")) {
			// By name, so nothing here needs Controllable to be installed.
			try {
				Class.forName("flopfleee.projectmagus.client.controller.ControllableSupport").getMethod("init").invoke(null);
			} catch (ReflectiveOperationException | LinkageError e) {
				ProjectMagus.LOGGER.warn("Controller support could not be set up with this version of Controllable", e);
			}
		}
		List.of(MagusParticles.SPARK, MagusParticles.WISP, MagusParticles.BONE, MagusParticles.RUNE,
				MagusParticles.SMOKE, MagusParticles.SHARD, MagusParticles.STREAK).forEach(MagusParticle::register);

		// F3+T picks up edited Blockbench exports.
		ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(ProjectMagus.id("models"), new SimpleReloadListener<Boolean>() {
			@Override
			protected Boolean prepare(PreparableReloadListener.SharedState state) {
				return true;
			}

			@Override
			protected void apply(Boolean prepared, PreparableReloadListener.SharedState state) {
				GeoModel.clearCache();
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.CastStarted.TYPE, (payload, context) -> ClientMagic.onCast(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Status.TYPE, (payload, context) -> ClientMagic.onStatus(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Combo.TYPE, (payload, context) -> ClientMagic.onCombo(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Cinematic.TYPE, (payload, context) -> DuelCamera.handle(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Arena.TYPE, (payload, context) -> Fight2D.onArena(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.SelectList.TYPE, (payload, context) -> flopfleee.projectmagus.client.arena.SelectScreen.onList(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.SelectState.TYPE, (payload, context) -> flopfleee.projectmagus.client.arena.SelectScreen.onState(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.ArenaScore.TYPE, (payload, context) -> Fight2D.onScore(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.ArenaPractice.TYPE, (payload, context) -> Fight2D.practice = payload);
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.ArenaMeters.TYPE, (payload, context) -> Fight2D.onMeters(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.ArenaCall.TYPE, (payload, context) -> Fight2D.onCall(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.ArenaBanner.TYPE, (payload, context) -> Fight2D.onBanner(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.LadderPage.TYPE, (payload, context) -> flopfleee.projectmagus.client.hud.LadderScreen.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.OpenGrimoire.TYPE, (payload, context) -> context.client().gui.setScreen(new GrimoireScreen()));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.OpenPage.TYPE, (payload, context) -> context.client().gui.setScreen(new flopfleee.projectmagus.client.hud.PagesScreen(payload.page())));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.OpenDawn.TYPE, (payload, context) -> context.client().gui.setScreen(new flopfleee.projectmagus.client.hud.DawnScreen(payload.circle())));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Cards.TYPE, (payload, context) -> flopfleee.projectmagus.client.hud.CardScreen.show(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.OpenRites.TYPE, (payload, context) -> context.client().gui.setScreen(new flopfleee.projectmagus.client.hud.RiteScreen(payload.circle())));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Gaze.TYPE, (payload, context) -> flopfleee.projectmagus.client.hud.GazeHud.onGaze(payload));
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Effect.TYPE, (payload, context) -> {
			if (payload.kind() == FxKind.INTERRUPTED) {
				ClientMagic.onInterrupted(payload.entity());
			}
			FxWorld.play(payload);
		});
		ClientPlayNetworking.registerGlobalReceiver(MagusNetworking.Animate.TYPE, (payload, context) -> {
			Entity entity = context.player().level().getEntity(payload.entity());
			if (entity != null) {
				MagusAnimations.play(entity, payload.animation());
			}
		});
	}
}
