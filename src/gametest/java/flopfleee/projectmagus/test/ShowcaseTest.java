package flopfleee.projectmagus.test;

import net.minecraft.core.BlockPos;
import com.google.gson.Gson;
import com.mojang.blaze3d.systems.RenderSystem;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.client.fx.DuelCamera;
import flopfleee.projectmagus.client.hud.GrimoireScreen;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.ScriptedDuel;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.MagusNetworking;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/**
 * Films the mod in a real client. Choose what to film with -Dmagus.capture=duel,spells,gui (default: gui).
 * Frames go to build/capture, along with a list of every sound and when it played.
 */
public class ShowcaseTest implements FabricClientGameTest {
	private static final Path OUT = Path.of(System.getProperty("magus.out", "capture")).toAbsolutePath();

	private final int width = Integer.getInteger("magus.width", 854);
	private final int height = Integer.getInteger("magus.height", 480);
	/** Frames drawn per tick: 3 makes 60 a second. */
	private final int perTick = Integer.getInteger("magus.fps", 20) / 20;
	final int step = Integer.getInteger("magus.step", 1);

	private ClientGameTestContext context;

	void shot(String folder, String name, float delta) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(width, height).withDeltaTicks(delta).withDestinationDir(OUT.resolve(folder)));
	}

	/** A frame clock frozen part of the way between two ticks. */
	private record FrozenDelta(float partial) implements DeltaTracker {
		@Override
		public float getGameTimeDeltaTicks() {
			return 0;
		}

		@Override
		public float getGameTimeDeltaPartialTick(boolean ignoreFrozenGame) {
			return partial;
		}

		@Override
		public float getRealtimeDeltaTicks() {
			return 0;
		}
	}

	/** Draws and saves several frames inside a single tick, without letting time move on. Gives smooth film at any rate. */
	int film(String folder, int frame, int perTick) {
		context.runOnClient(minecraft -> {
			for (int i = 0; i < perTick; i++) {
				DeltaTracker delta = new FrozenDelta((float) i / perTick);
				minecraft.gameRenderer.update(delta);
				minecraft.gameRenderer.extract(delta, true);
				minecraft.gameRenderer.render();
				RenderSystem.getDevice().createCommandEncoder().submit();
				Path file = OUT.resolve(folder).resolve(String.format(Locale.ROOT, "f%05d.png", frame + i));
				Screenshot.takeScreenshot(minecraft.gameRenderer.mainRenderTarget(), image -> {
					try (image) {
						Files.createDirectories(file.getParent());
						image.writeToFile(file);
					} catch (java.io.IOException e) {
						throw new java.io.UncheckedIOException(e);
					}
				});
			}
		});
		return frame + perTick;
	}

	void resize() {
		context.runOnClient(minecraft -> {
			minecraft.getWindow().setWidth(width);
			minecraft.getWindow().setHeight(height);
			minecraft.gameRenderer.resize(width, height);
			minecraft.resizeGui();
		});
	}

	/** Shows every animation from two angles, close up. */
	private void animations(TestSingleplayerContext world) {
		stage(world);
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		world.getServer().runOnServer(server -> {
			DuelManager.spawnMage(server.overworld(), new Vec3(-1.3, -60, 9), 90, "storm_caller", Component.literal("Side"));
			DuelManager.spawnMage(server.overworld(), new Vec3(1.5, -60, 9), 150, "storm_caller", Component.literal("Front"));
		});
		world.getServer().runCommand("tp @a 0 -60.2 5.4 0 4");
		context.waitTicks(20);
		String[] names = System.getProperty("magus.anims", "").split(",");
		for (String name : names) {
			world.getServer().runOnServer(server -> server.overworld().getAllEntities().forEach(e -> {
				if (e instanceof Mannequin) {
					MagusNetworking.animate(e, name);
				}
			}));
			context.waitTicks(1);
			int frame = 0;
			for (int tick = 0; tick < 48; tick++) {
				if (tick % 2 == 0) {
					frame = film("anims/" + name, frame, 1);
				}
				context.waitTick();
			}
			context.waitTicks(20);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		if (Boolean.getBoolean("magus.boxes")) {
			net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(ShowcaseTest::boxes);
		}
		List<String> wanted = List.of(System.getProperty("magus.capture", "gui").split(","));
		if (wanted.contains("hellquit")) {
			hellQuit();
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set " + System.getProperty("magus.time", "12700"));
			world.getServer().runCommand("weather clear 100000");
			world.getServer().runCommand("gamerule spawn_mobs false");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("kill @e[type=!player]");
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
			context.runOnClient(minecraft -> {
				minecraft.options.renderDistance().set(8);
				minecraft.options.entityShadows().set(true);
			});
			context.waitTicks(60);
			ArenaFilm arena = new ArenaFilm(this, context, world);
			if (wanted.contains("record2d")) {
				arena.record(Boolean.getBoolean("magus.playing"));
			}
			if (wanted.contains("longcombo")) {
				arena.longCombo();
			}
			if (wanted.contains("ringcraft")) {
				arena.ringcraft();
			}
			if (wanted.contains("practice")) {
				arena.practice();
			}
			if (wanted.contains("heights")) {
				arena.heights();
			}
			if (wanted.contains("watch2d")) {
				arena.watch();
			}
			if (wanted.contains("finishers")) {
				arena.finishers();
			}
			if (wanted.contains("keys2d")) {
				arena.play(false);
			}
			if (wanted.contains("pad")) {
				arena.padIn3d();
			}
			if (wanted.contains("pad2d")) {
				arena.play(true);
			}
			if (wanted.contains("gui")) {
				gui(world);
			}
			if (wanted.contains("slag")) {
				slag(world);
			}
			if (wanted.contains("pages")) {
				pages(world);
			}
			if (wanted.contains("select")) {
				select(world);
			}
			if (wanted.contains("strikes")) {
				strikes(world);
			}
			if (wanted.contains("book")) {
				book(world);
			}
			if (wanted.contains("dummy")) {
				dummy(world);
			}
			if (wanted.contains("god")) {
				god(world);
			}
			if (wanted.contains("godwatch")) {
				godWatch(world);
			}
			if (wanted.contains("school")) {
				school(world);
			}
			if (wanted.contains("dark")) {
				dark(world);
			}
			if (wanted.contains("hell")) {
				hell(world);
			}
			if (wanted.contains("gloam")) {
				gloam(world);
			}
			if (wanted.contains("realm")) {
				new RealmFilm(this, context, world).run();
			}
			if (wanted.contains("kiln")) {
				kiln(world);
			}
			if (wanted.contains("heaven")) {
				heaven(world);
			}
			if (wanted.contains("darkui")) {
				darkUi(world);
			}
			if (wanted.contains("light")) {
				light(world);
			}
			if (wanted.contains("lightui")) {
				lightUi(world);
			}
			if (wanted.contains("ranks")) {
				ranks(world);
			}
			if (wanted.contains("schoolui")) {
				schoolUi(world);
			}
			if (wanted.contains("clash")) {
				clash(world);
			}
			if (wanted.contains("props")) {
				props(world);
			}
			if (wanted.contains("cataclysm")) {
				cataclysm(world);
			}
			if (wanted.contains("heavens")) {
				heavens(world);
			}
			if (wanted.contains("relics")) {
				relics(world);
			}
			if (wanted.contains("ritual")) {
				ritual(world);
			}
			if (wanted.contains("spells")) {
				spells(world);
			}
			if (wanted.contains("anims")) {
				animations(world);
			}
			if (wanted.contains("water")) {
				water(world);
			}
			if (wanted.contains("combo")) {
				combo(world);
			}
			if (wanted.contains("mastery")) {
				mastery(world);
			}
			if (wanted.contains("live")) {
				live(world);
			}
			if (wanted.contains("duel")) {
				duel(world);
			}
		}
	}

	/** A moonlit duelling ring, so the film has something to look at. */
	private void stage(TestSingleplayerContext world) {
		var server = world.getServer();
		for (int x = -15; x <= 15; x++) {
			for (int z = -6; z <= 24; z++) {
				double r = Math.hypot(x, z - 9);
				if (r <= 15.4) {
					String block = r > 14.4 ? "polished_blackstone_bricks" : r > 13.4 ? "gilded_blackstone" : (x * 7 + z * 13 & 7) == 0 ? "cracked_deepslate_tiles" : (x + z & 1) == 0 ? "deepslate_tiles" : "polished_deepslate";
					server.runCommand("setblock " + x + " -61 " + z + " " + block);
				}
				if (r <= 13 && x % 4 == 0 && z % 4 == 0) {
					server.runCommand("setblock " + x + " -57 " + z + " light[level=11]");
				}
			}
		}
		for (int i = 0; i < 14; i++) {
			double a = i * Math.PI * 2 / 14 + 0.2;
			int x = (int) Math.round(Math.cos(a) * 17);
			int z = 9 + (int) Math.round(Math.sin(a) * 17);
			int top = -60 + 3 + (i * 5) % 4;
			server.runCommand("fill " + x + " -60 " + z + " " + x + " " + top + " " + z + " polished_basalt");
			server.runCommand("setblock " + x + " -60 " + z + " chiseled_polished_blackstone");
			server.runCommand("setblock " + x + " " + (top + 1) + " " + z + " soul_lantern");
		}
		context.waitTicks(20);
	}

	private void on(TestSingleplayerContext world, java.util.function.Consumer<net.minecraft.server.level.ServerPlayer> action) {
		world.getServer().runOnServer(server -> action.accept(server.getPlayerList().getPlayers().getFirst()));
	}

	/** Shields and domes over water, with clouds behind them: both used to paint over the glow. */
	private void water(TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set 6000");
		server.runCommand("fill -24 183 -6 24 184 40 stone");
		server.runCommand("fill -23 184 4 23 184 39 water");
		context.runOnClient(minecraft -> minecraft.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY));
		Spell[] all = {Spell.MIRROR_WARD, Spell.ZENITH_AEGIS, Spell.STASIS, Spell.OSSUARY_WALL};
		for (Spell spell : all) {
			server.runCommand("tp @a 0.5 185 2.5 0 14");
			server.runCommand("gamemode survival @a");
			on(world, player -> SpellEngine.state(player).freeCasting = true);
			for (CameraType view : new CameraType[] {CameraType.FIRST_PERSON, CameraType.THIRD_PERSON_BACK}) {
				context.runOnClient(minecraft -> minecraft.options.setCameraType(view));
				context.waitTicks(spell == Spell.STASIS ? 100 : 40);
				on(world, player -> SpellEngine.tryCast(player, spell, Vec3.ZERO));
				context.waitTicks(spell == Spell.MIRROR_WARD ? 4 : 14);
				shot("water", spell.id() + "_" + view.name().toLowerCase(Locale.ROOT), 0);
			}
		}
		// Seen from under the surface, and an effect under the surface seen from above.
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("fill -4 183 6 4 183 20 water");
		server.runCommand("fill -4 182 6 4 182 20 stone");
		server.runOnServer(s -> {
			Mannequin m = DuelManager.spawnMage(s.overworld(), new Vec3(0.5, 183, 10), 180, "bone_warden", Component.literal("Below"));
			SpellEngine.state(m).freeCasting = true;
			SpellEngine.tryCast(m, Spell.ZENITH_AEGIS, Vec3.ZERO);
		});
		context.waitTicks(80);
		server.runOnServer(s -> s.overworld().getAllEntities().forEach(e -> {
			if (e instanceof Mannequin m) {
				SpellEngine.tryCast(m, Spell.ZENITH_AEGIS, Vec3.ZERO);
			}
		}));
		context.waitTicks(12);
		shot("water", "submerged", 0);
		// Wading: half in, half out.
		server.runCommand("fill -4 184 6 4 184 20 air");
		server.runOnServer(s -> s.overworld().getAllEntities().forEach(e -> {
			if (e instanceof Mannequin m) {
				SpellEngine.tryCast(m, Spell.MIRROR_WARD, Vec3.ZERO);
			}
		}));
		context.waitTicks(4);
		shot("water", "wading", 0);
		server.runCommand("kill @e[type=!player]");
		// Your own eyes: dragging someone with the chain, with the prompt and hit counter on screen.
		server.runCommand("tp @a 0.5 185 -2.5 0 0");
		server.runCommand("fill -24 183 4 24 184 39 stone");
		server.runCommand("magus learn all @a");
		context.waitTicks(40);
		server.runOnServer(s -> DuelManager.spawnMage(s.overworld(), new Vec3(0.5, 185, 4), 180, "storm_caller", Component.literal("Target")));
		context.waitTicks(20);
		on(world, player -> SpellEngine.tryCast(player, Spell.SCARLET_CHAINS, Vec3.ZERO));
		context.waitTicks(34);
		shot("water", "chain_first_person", 0);
		server.runCommand("tp @a 0.5 185 -2.5 10 -40");
		context.waitTicks(10);
		shot("water", "chain_lift", 0);
		on(world, player -> SpellEngine.tryCast(player, Spell.SCARLET_CHAINS, Vec3.ZERO));
		context.waitTicks(5);
		on(world, player -> SpellEngine.tryCast(player, Spell.SPECTRAL_BLADES, Vec3.ZERO));
		for (int i = 0; i < 5; i++) {
			context.waitTicks(5);
			shot("water", "combo" + i, 0);
		}
		context.waitTicks(40);
		on(world, player -> SpellEngine.tryCast(player, Spell.WYRMFIRE, Vec3.ZERO));
		context.waitTicks(26);
		shot("water", "wyrm_first_person", 0);
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(20);
	}

	private record Beat(int tick, java.util.function.BiConsumer<Mannequin, Mannequin> action) {
	}

	private static void turn(Mannequin mage, Vec3 at) {
		Vec3 d = at.subtract(mage.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
		mage.setYRot(yaw);
		mage.setYHeadRot(yaw);
		mage.setYBodyRot(yaw);
		mage.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
	}

	/** One long string: chain, swing, throw into a wall, uppercut, blades, meteor. Then the answer. */
	private void combo(TestSingleplayerContext world) {
		stage(world);
		var server = world.getServer();
		server.runCommand("fill 10 -60 6 10 -55 12 polished_blackstone_bricks");
		server.runCommand("fill 11 -60 5 11 -54 13 deepslate_bricks");
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		Mannequin[] m = new Mannequin[2];
		List<MagusSounds.Played> sounds = Collections.synchronizedList(new ArrayList<>());
		long start = server.computeOnServer(s -> {
			m[0] = DuelManager.spawnMage(s.overworld(), new Vec3(-4, -60, 9), -90, "storm_caller", Component.literal("One"));
			m[1] = DuelManager.spawnMage(s.overworld(), new Vec3(4, -60, 9), 90, "bone_warden", Component.literal("Two"));
			for (int i = 0; i < 2; i++) {
				SpellEngine.state(m[i]).forcedTarget = m[1 - i];
				SpellEngine.state(m[i]).freeCasting = true;
				m[i].setCustomNameVisible(false);
				MagusNetworking.animate(m[i], "stance");
			}
			return s.overworld().getGameTime() + 20;
		});
		MagusSounds.devListener = sounds::add;
		server.runCommand("tp @a 1 -58.4 -2.5 0 -8");
		context.waitTicks(20);
		List<Beat> beats = new ArrayList<>(List.of(
				cast(8, Spell.SCARLET_CHAINS),
				cast(54, Spell.SCARLET_CHAINS),
				cast(66, Spell.TITANS_RISE),
				cast(86, Spell.SPECTRAL_BLADES),
				cast(110, Spell.METEOR_DIVE),
				new Beat(152, (a, b) -> {
					a.setDeltaMovement(Vec3.ZERO);
					a.setPos(-4, -60, 9);
					b.setDeltaMovement(Vec3.ZERO);
					b.setPos(5, -60, 9);
					turn(a, b.getEyePosition());
					turn(b, a.getEyePosition());
					MagusNetworking.animate(a, "stance");
					MagusNetworking.animate(b, "stance");
				}),
				cast(160, Spell.EMERALD_FIST),
				new Beat(178, (a, b) -> SpellEngine.tryCast(b, Spell.MIRROR_WARD, Vec3.ZERO)),
				new Beat(206, (a, b) -> {
					a.setPos(-4.5, -60, 9);
					b.setPos(3.5, -60, 9);
					turn(b, a.getEyePosition());
					turn(a, b.getEyePosition());
					SpellEngine.tryCast(b, Spell.WYRMFIRE, Vec3.ZERO);
				}),
				new Beat(212, (a, b) -> SpellEngine.tryCast(a, Spell.OSSUARY_WALL, Vec3.ZERO)),
				new Beat(246, (a, b) -> SpellEngine.tryCast(a, Spell.STASIS, Vec3.ZERO))));
		int frame = 0;
		for (int tick = 0; tick < 290; tick++) {
			int now = tick;
			server.runOnServer(s -> {
				m[0].setHealth(20);
				m[1].setHealth(20);
				if (now >= 28 && now < 54) {
					// Swing them up and over, then line up the wall.
					double k = (now - 28) / 25.0;
					double a = Math.sin(k * Math.PI) * 1.25;
					turn(m[0], m[0].getEyePosition().add(Math.cos(a) * 8, Math.sin(a) * 8 + 0.4, Math.sin(k * Math.PI * 2) * -3.5));
				} else if (now >= 58 && now < 140) {
					turn(m[0], m[1].getEyePosition());
				}
				for (Beat beat : beats) {
					if (beat.tick == now) {
						beat.action.accept(m[0], m[1]);
					}
				}
			});
			if (tick == 66) {
				server.runCommand("tp @a 4.5 -58.2 0.8 0 -10");
			} else if (tick == 152) {
				server.runCommand("tp @a 0.5 -58.7 1.5 0 4");
			} else if (tick == 205) {
				server.runCommand("tp @a -0.5 -58.6 1 0 2");
			}
			if (tick % step == 0) {
				frame = film("combo", frame, perTick);
			}
			context.waitTick();
		}
		MagusSounds.devListener = null;
		List<Map<String, Object>> log = sounds.stream().map(s -> Map.<String, Object>of("tick", s.gameTime() - start, "name", s.name(), "volume", s.volume(), "pitch", s.pitch(), "x", s.pos().x, "y", s.pos().y, "z", s.pos().z)).toList();
		try {
			Files.writeString(OUT.resolve("combo.json"), new Gson().toJson(log));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static Beat cast(int tick, Spell spell) {
		return new Beat(tick, (a, b) -> SpellEngine.tryCast(a, spell, Vec3.ZERO));
	}

	/** The grimoire's pages, the skill tree, the frame meter, and what the big spells do to the ground. */
	private void mastery(TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		server.runCommand("magus points 14 @a");
		context.waitTicks(140);
		on(world, player -> {
			var m = flopfleee.projectmagus.magic.Mastery.of(player);
			for (String id : new String[] {"wellspring_1", "wellspring_2", "flow", "relentless", "featherfall", "ferocity_1"}) {
				m = m.unlock(flopfleee.projectmagus.magic.MagusTree.byId(id));
			}
			flopfleee.projectmagus.magic.Mastery.set(player, m.toggle(flopfleee.projectmagus.magic.MagusTree.FEATHERFALL));
			SpellEngine.state(player).freeCasting = true;
		});
		for (Spell spell : new Spell[] {Spell.SKYBREAKER, Spell.UNMAKING, Spell.PHOENIX_RISE, Spell.THOUSAND_HANDS, Spell.COUNTERSPELL, Spell.PUPPET_STRINGS, Spell.INNER_SANCTUM}) {
			for (boolean frames : new boolean[] {false, true}) {
				context.runOnClient(minecraft -> GrimoireScreen.show(spell, frames));
				context.waitTicks(3);
				shot("mastery", "page_" + spell.id() + (frames ? "_frames" : ""), 0);
			}
		}
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.SkillTreeScreen()));
		context.waitTicks(3);
		context.getInput().setCursorPos(width / 2.0 + 12, height / 2.0 - 78);
		context.waitTicks(3);
		shot("mastery", "tree", 0);
		context.runOnClient(minecraft -> {
			minecraft.gui.setScreen(null);
			flopfleee.projectmagus.client.hud.ClientMagic.showMeter = true;
			minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		// Something to knock down.
		server.runCommand("fill -30 -63 0 30 -61 40 stone");
		server.runCommand("fill -30 -60 0 30 -60 40 grass_block");
		server.runCommand("fill -6 -59 15 6 -54 15 stone_bricks");
		Spell[] loud = {Spell.UNMAKING, Spell.INNER_SANCTUM, Spell.STARFALL, Spell.STONE_FORM, Spell.SHADOW_SWIM};
		for (Spell spell : loud) {
			server.runCommand("tp @a 0.5 -59 2.5 0 6");
			context.waitTicks(25);
			on(world, player -> SpellEngine.tryCast(player, spell, new Vec3(0, 0, 1)));
			int[] at = spell == Spell.SKYBREAKER ? new int[] {30, 38, 44, 70} : spell == Spell.VOID_STAR ? new int[] {20, 60, 82, 100} : new int[] {8, 15, 22, 50};
			int now = 0;
			for (int i = 0; i < 4; i++) {
				context.waitTicks(at[i] - now);
				now = at[i];
				shot("mastery", spell.id() + i, 0);
			}
		}
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("tp @a 0.5 -59 2.5 0 -10");
		context.waitTicks(20);
		on(world, player -> SpellEngine.tryCast(player, Spell.INNER_SANCTUM, Vec3.ZERO));
		context.waitTicks(44);
		shot("mastery", "sanctum_first_person", 0);
		context.waitTicks(30);
	}

	/** An unscripted duel, filmed until someone wins. Never the same twice. */
	private void live(TestSingleplayerContext world) {
		stage(world);
		resize();
		List<MagusSounds.Played> sounds = Collections.synchronizedList(new ArrayList<>());
		long start = world.getServer().computeOnServer(server -> server.overworld().getGameTime());
		MagusSounds.devListener = sounds::add;
		world.getServer().runCommand("tp @a 0.5 -60 -1.5 0 0");
		world.getServer().runCommand("execute as @p at @s run magus duel watch");
		context.waitFor(minecraft -> DuelCamera.active());
		int frame = 0;
		int tick = 0;
		while (tick < 1600 && context.computeOnClient(minecraft -> DuelCamera.active())) {
			if (tick % step == 0) {
				frame = film("live", frame, perTick);
			}
			context.waitTick();
			tick++;
		}
		MagusSounds.devListener = null;
		List<Map<String, Object>> log = sounds.stream().map(s -> Map.<String, Object>of("tick", s.gameTime() - start, "name", s.name(), "volume", s.volume(), "pitch", s.pitch(), "x", s.pos().x, "y", s.pos().y, "z", s.pos().z)).toList();
		try {
			Files.writeString(OUT.resolve("live.json"), new Gson().toJson(log));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private void duel(TestSingleplayerContext world) {
		stage(world);
		resize();
		List<MagusSounds.Played> sounds = Collections.synchronizedList(new ArrayList<>());
		MagusSounds.devListener = sounds::add;
		long start = world.getServer().computeOnServer(server -> {
			ScriptedDuel.demo(server.getPlayerList().getPlayers().getFirst(), true);
			return server.overworld().getGameTime();
		});
		context.waitFor(minecraft -> DuelCamera.active());
		int frame = 0;
		for (int tick = 0; tick < ScriptedDuel.LENGTH - 6; tick++) {
			if (tick % step == 0) {
				frame = film("duel", frame, perTick);
			}
			context.waitTick();
		}
		context.waitTicks(5);
		MagusSounds.devListener = null;
		List<Map<String, Object>> log = sounds.stream().map(s -> Map.<String, Object>of("tick", s.gameTime() - start, "name", s.name(), "volume", s.volume(), "pitch", s.pitch(), "x", s.pos().x, "y", s.pos().y, "z", s.pos().z)).toList();
		try {
			Files.createDirectories(OUT);
			Files.writeString(OUT.resolve("sounds.json"), new Gson().toJson(log));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		context.waitTicks(40);
	}

	/** Films each spell from the side, cast by a stand-in at a dummy. */
	private void spells(TestSingleplayerContext world) {
		stage(world);
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		String only = System.getProperty("magus.spell", "");
		for (Spell spell : Spell.ALL) {
			if (!only.isEmpty() && !List.of(only.split(",")).contains(spell.id())) {
				continue;
			}
			double distance = System.getProperty("magus.gap") != null ? Double.parseDouble(System.getProperty("magus.gap")) : spell == Spell.ASTRAL_PALM ? 2.4 : spell == Spell.PHOENIX_RISE || spell == Spell.THOUSAND_HANDS ? 2.2 : spell == Spell.EMBER_LASH || spell == Spell.GALE_BURST ? 5 : 8;
			world.getServer().runOnServer(server -> {
				var level = server.overworld();
				Mannequin caster = DuelManager.spawnMage(level, new Vec3(-distance / 2, -60, 9), -90, "storm_caller", Component.literal("Caster"));
				Mannequin dummy = DuelManager.spawnMage(level, new Vec3(distance / 2, -60, 9), 90, "bone_warden", Component.literal("Dummy"));
				SpellEngine.state(caster).forcedTarget = dummy;
				if (spell.needsRelic()) {
					caster.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(spell)));
				}
			});
			world.getServer().runCommand("tp @a " + System.getProperty("magus.camera", "0.5 -58.6 0.5 0 12"));
			context.waitTicks(10);
			world.getServer().runOnServer(server -> server.overworld().getAllEntities().forEach(e -> {
				if (e instanceof Mannequin m && m.getX() < 0) {
					SpellEngine.tryCast(m, spell, new Vec3(1, 0, 0));
				}
			}));
			int length = spell.needsRelic() ? 112 : Math.min(76, spell.totalTicks() + (spell.kind == flopfleee.projectmagus.magic.SpellKind.WARD ? 30 : 34));
			int frame = 0;
			for (int tick = 0; tick < length; tick++) {
				if (tick % step == 0) {
					frame = film("spells/" + spell.id(), frame, perTick);
				}
				context.waitTick();
			}
			world.getServer().runCommand("kill @e[type=!player]");
			context.waitTicks(10);
		}
	}

	/** Heavenfall as a player casts it, on ground deep enough to dig a hole in, with a house to lose. */
	private final Vec3[] follow = {null};

	private void god(TestSingleplayerContext world) {
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		var server = world.getServer();
		server.runCommand("time set " + System.getProperty("magus.time", "15000"));
		server.runCommand("gamemode creative @a");
		server.runCommand("tp @a " + System.getProperty("magus.camera", "0.5 -58 -13 0 -14"));
		context.waitTicks(20);
		server.runOnServer(running -> {
			var level = running.overworld();
			var prey = DuelManager.spawnMage(level, new Vec3(0.5, -60, -3), 0, "ember_adept", Component.literal("Prey"));
			prey.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
			prey.setHealth(1000);
			var god = flopfleee.projectmagus.entity.NoctharothEntity.summon(level, new Vec3(0.5, -60, 9), 180, 500, 0.2F, 1);
			god.obedient = true;
			god.setPrey(prey);
		});
		String[] acts = System.getProperty("magus.acts", "ARRIVE,NONE,cast:heavenfall,cast:titans_rise,cast:sunspear,cast:mirror_ward,GRASP,GAZE,ECLIPSE,SWALLOW,KNEEL,die").split(",");
		for (String what : acts) {
			server.runOnServer(running -> running.overworld().getAllEntities().forEach(e -> {
				if (e instanceof flopfleee.projectmagus.entity.NoctharothEntity god) {
					if (what.equals("die")) {
						god.kill(running.overworld());
					} else if (what.startsWith("cast:")) {
						god.begin(flopfleee.projectmagus.entity.NoctharothEntity.Act.NONE);
						god.tell(Spell.byId(what.substring(5)));
					} else if (!what.equals("ARRIVE")) {
						god.begin(flopfleee.projectmagus.entity.NoctharothEntity.Act.valueOf(what));
					}
				}
			}));
			int frame = 0;
			int long_ = what.startsWith("cast:") ? 48 : what.equals("NONE") ? 60 : Integer.getInteger("magus.long", 120);
			for (int tick = 0; tick < long_; tick++) {
				int now = tick;
				if (Boolean.getBoolean("magus.follow")) {
					server.runOnServer(running -> {
						Mannequin prey = null;
						flopfleee.projectmagus.entity.NoctharothEntity god = null;
						for (var e : running.overworld().getAllEntities()) {
							prey = e instanceof Mannequin m ? m : prey;
							god = e instanceof flopfleee.projectmagus.entity.NoctharothEntity g ? g : god;
						}
						if (prey == null || god == null) {
							return;
						}
						if (now == 0) {
							prey.setPos(god.position().add(0, 0, -13)); // everyone back to their marks
						}
						// Somebody who knows what they are doing.
						Vec3 to = god.refuge(prey);
						Vec3 step = to != null ? to.subtract(prey.position()).multiply(1, 0, 1) : what.equals("OWN_SHADOW") && now > 20 ? new Vec3(Math.cos(now * 0.055), 0, Math.sin(now * 0.055)) : Vec3.ZERO;
						step = step.length() > 0.26 ? step.normalize().scale(0.26) : step;
						prey.setDeltaMovement(step.x * 1.5, prey.getDeltaMovement().y, step.z * 1.5);
						DuelManager.turn(prey, god);
						if (what.equals("EYE") && now > 12 && now < 50) {
							prey.setYRot(prey.getYRot() + 180);
							prey.setYHeadRot(prey.getYRot());
							prey.setYBodyRot(prey.getYRot());
						}
						if (what.equals("VEIL") && now == 8) {
							SpellEngine.state(prey).freeCasting = true;
							SpellEngine.state(prey).forcedTarget = god;
							SpellEngine.tryCast(prey, Spell.SPECTRAL_BLADES, Vec3.ZERO);
						}
						Vec3 away = prey.position().subtract(god.position()).multiply(1, 0, 1);
						away = away.lengthSqr() < 4 ? new Vec3(0, 0, -1) : away.normalize();
						Vec3 want = prey.position().add(away.scale(10)).add(away.cross(new Vec3(0, 1, 0)).scale(5)).add(0, what.equals("CONSTELLATION") || what.equals("CLOSING_NIGHT") || what.equals("SUNFALL") ? 9 : 4.5, 0);
						if (now == 0 || follow[0] == null) {
							follow[0] = want;
						}
						follow[0] = follow[0].lerp(want, 0.08);
						Vec3 look = prey.position().add(0, 1.5, 0).lerp(god.position().add(0, what.equals("SUNFALL") ? 14 : 6.5, 0), 0.55).subtract(follow[0].add(0, 1.62, 0));
						running.getPlayerList().getPlayers().getFirst().teleportTo(running.overworld(), follow[0].x, follow[0].y, follow[0].z, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90, (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())), false);
					});
				}
				if (tick % step == 0) {
					frame = film("god/" + what.replace(':', '_'), frame, perTick);
				}
				context.waitTick();
			}
		}
	}

	/** Three mages against it, on real ground, unscripted. The camera drifts round to keep everyone in shot. */
	private void godWatch(TestSingleplayerContext world) {
		resize();
		var server = world.getServer();
		server.runCommand("gamerule minecraft:max_block_modifications 2000000");
		server.runCommand("time set 15000");
		server.runCommand("gamemode creative @a");
		server.runCommand("tp @a 0.5 -20 40 0 20");
		context.waitTicks(40);
		server.runCommand("fill -60 -60 -20 60 -42 85 stone");
		server.runCommand("fill -60 -41 -20 60 -39 85 dirt");
		server.runCommand("fill -60 -38 -20 60 -38 85 grass_block");
		for (int[] tree : new int[][] {{-24, 40}, {22, 38}, {27, 55}, {-21, 60}, {19, 63}, {-32, 22}, {30, 14}, {-26, 6}}) {
			server.runCommand("fill " + (tree[0] - 2) + " -33 " + (tree[1] - 2) + " " + (tree[0] + 2) + " -31 " + (tree[1] + 2) + " oak_leaves[persistent=true]");
			server.runCommand("fill " + tree[0] + " -37 " + tree[1] + " " + tree[0] + " -32 " + tree[1] + " oak_log");
		}
		server.runCommand("kill @e[type=!player]");
		server.runCommand("tp @a 0.5 -36 6 0 0");
		context.waitTicks(20);
		var bout = new flopfleee.projectmagus.duel.GodBout[1];
		server.runOnServer(running -> {
			bout[0] = flopfleee.projectmagus.duel.GodBout.begin(running.getPlayerList().getPlayers().getFirst());
			bout[0].god().temper(Float.parseFloat(System.getProperty("magus.health", "1000")), Float.parseFloat(System.getProperty("magus.might", "0.8")), 0.8F);
		});
		server.runOnServer(running -> {
			var player = running.getPlayerList().getPlayers().getFirst();
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
		});
		if (Boolean.getBoolean("magus.clean")) {
			context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		}
		int frame = 0;
		double[] at = {-20, -30, 12, 0, 0};
		int most = Integer.getInteger("magus.ticks", 2400);
		int after = 0;
		for (int tick = 0; tick < most && after < 170; tick++) {
			if (tick % step == 0 && step < 1000) {
				if (tick % 100 == 0) {
					System.out.println("GODFRAME " + tick + " = " + frame);
				}
				frame = film("godwatch", frame, perTick);
			}
			int now = tick;
			String told = server.computeOnServer(running -> {
				var god = bout[0].god();
				Vec3 look = god.position().add(0, 5.5, 0);
				Vec3 crowd = Vec3.ZERO;
				var mages = bout[0].standing();
				for (var mage : mages) {
					crowd = crowd.add(mage.position().scale(1.0 / mages.size()));
				}
				Vec3 away = (mages.isEmpty() ? new Vec3(0, 0, -1) : crowd.subtract(god.position())).multiply(1, 0, 1);
				away = away.lengthSqr() < 1 ? new Vec3(0, 0, -1) : away.normalize();
				Vec3 side = away.cross(new Vec3(0, 1, 0));
				Vec3 want = god.position().add(away.scale(17)).add(side.scale(11 * Math.sin(now * 0.004) + 7)).add(0, 6.5, 0);
				at[0] += (want.x - at[0]) * 0.035;
				at[1] += (want.y - at[1]) * 0.035;
				at[2] += (want.z - at[2]) * 0.035;
				Vec3 to = look.subtract(at[0], at[1] + 1.62, at[2]);
				float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90;
				float pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
				var player = running.getPlayerList().getPlayers().getFirst();
				player.teleportTo(running.overworld(), at[0], at[1], at[2], java.util.Set.of(), yaw, pitch, false);
				return now % 100 == 0 ? "GODWATCH " + now + " health " + Math.round(god.getHealth()) + " phase " + god.phase() + " " + god.act() + " mages " + mages.stream().map(m -> "" + Math.round(m.getHealth())).toList() + " told " + god.told().size() + " scars " + god.scars() + " slowest " + java.util.Arrays.stream(running.getTickTimesNanos()).max().orElse(0) / 1000000 + "ms" : god.isAlive() ? "" : "dead";
			});
			if (!told.isEmpty() && !told.equals("dead")) {
				System.out.println(told);
			}
			if (told.equals("dead") || server.computeOnServer(running -> bout[0].standing().isEmpty())) {
				after++;
			}
			context.waitTick();
		}
		context.waitTicks(60);
		System.out.println("GODWATCH ended, holes left " + server.computeOnServer(running -> net.minecraft.core.BlockPos.betweenClosedStream(-60, -60, -20, 60, -38, 85).filter(pos -> running.overworld().getBlockState(pos).isAir()).count()));
		film("godwatch_after", 0, 1);
	}

	/** Two spells meeting. -Dmagus.when=first:second,... The first is cast by the player, who mashes as hard as -Dmagus.mash. */
	static flopfleee.projectmagus.client.fx.DuelCamera.View view(String text) {
		String[] at = text.replace('|', ' ').split(" ");
		return new flopfleee.projectmagus.client.fx.DuelCamera.View(new Vec3(Double.parseDouble(at[0]), Double.parseDouble(at[1]), Double.parseDouble(at[2])), Float.parseFloat(at[3]), Float.parseFloat(at[4]));
	}

	void meadow(TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode creative @a");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("gamerule minecraft:max_block_modifications 2000000");
		server.runCommand("fill -30 -64 -14 30 -62 40 dirt");
		server.runCommand("fill -30 -61 -14 30 -61 40 grass_block");
		server.runCommand("fill -30 -60 -14 30 -40 40 air");
		for (int[] tree : new int[][] {{14, 1}, {19, 9}, {15, 18}, {22, 14}, {20, 3}, {-16, 24}, {-4, 27}, {6, 28}}) {
			server.runCommand("fill " + (tree[0] - 2) + " -56 " + (tree[1] - 2) + " " + (tree[0] + 2) + " -53 " + (tree[1] + 2) + " spruce_leaves[persistent=true]");
			server.runCommand("fill " + tree[0] + " -60 " + tree[1] + " " + tree[0] + " -55 " + tree[1] + " spruce_log");
		}
	}

	private static void candles(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos middle) {
		for (int[] at : flopfleee.projectmagus.ritual.BloodCircleEntity.POINTS) {
			level.setBlockAndUpdate(middle.offset(at[0], 0, at[1]), net.minecraft.world.level.block.Blocks.DYED_CANDLE.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		}
	}

	/** Dev feature: what corruption does to a body, the ritual, and each dark spell. */
	/** The whole way down and back, with a real player in it. Each part carries on from the one before. */
	static String look(Vec3 from, Vec3 to) {
		Vec3 way = to.subtract(from);
		return String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f|%.1f %.1f", from.x, from.y, from.z, Math.toDegrees(Math.atan2(-way.x, way.z)), -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
	}

	/** The Kiln: getting there, what is out on it, the Forge, and somebody making something in it. */
	private void kiln(TestSingleplayerContext world) {
		var KF = flopfleee.projectmagus.kiln.StationBlock.Kind.ALL;
		resize();
		boolean hud = Boolean.getBoolean("magus.hud");
		if (!hud) {
			context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		}
		context.runOnClient(minecraft -> minecraft.options.renderDistance().set(Integer.getInteger("magus.distance", 8)));
		var server = world.getServer();
		server.runCommand("time set 13600");
		meadow(world);
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 0.5 -60 7.5 0 0");
		server.runCommand("setblock 0 -60 10 minecraft:blast_furnace[facing=north,lit=true]");
		context.waitTicks(20);
		for (String when : System.getProperty("magus.when", "knock,gate,waystation,kennel,yard,DUNES,SPIRES,SCRAP,PLATES,viaduct,keep,front,hall").split(",")) {
			boolean eyes = when.startsWith("eye");
			String act = when.replace("eye", "");
			if (!act.equals("knock")) {
				on(world, player -> flopfleee.projectmagus.kiln.Kiln.enter(player));
				for (int i = 0; i < 300 && context.computeOnClient(m -> m.player == null || !flopfleee.projectmagus.kiln.Kiln.here(m.level)); i++) {
					context.waitTick();
				}
			}
			String[] camera = {"-3.4 -57.8 5|-38 12"};
			on(world, player -> {
				var level = player.level();
				player.setHealth(player.getMaxHealth());
				player.getInventory().clearContent();
				player.getAbilities().flying = false;
				if (act.equals("knock")) {
					player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.GRIMOIRE));
					BlockPos at = new BlockPos(0, -60, 10);
					flopfleee.projectmagus.kiln.Kiln.knock(player, at, level.getBlockState(at));
					return;
				}
				var ground = (flopfleee.projectmagus.kiln.KilnGenerator) level.getChunkSource().getGenerator();
				BlockPos site = flopfleee.projectmagus.kiln.KilnForge.site();
				Vec3 f = Vec3.atBottomCenterOf(site);
				java.util.function.Function<flopfleee.projectmagus.kiln.StationBlock.Kind, flopfleee.projectmagus.kiln.StationBlockEntity> at = kind -> (flopfleee.projectmagus.kiln.StationBlockEntity) level.getBlockEntity(flopfleee.projectmagus.kiln.KilnForge.station(0, kind));
				double[] stand = {f.x, 64, f.z + 13.2, 180, 30};
				Vec3 from = null, to = null;
				switch (act) {
					case "gate" -> {
						stand = new double[]{0.5, 64, -2, 0, 0};
						from = new Vec3(-9, 69, -12);
						to = new Vec3(0.5, 66, 3);
					}
					case "P_CAMP", "P_SHRINE", "P_TOWER", "P_VILLAGE", "P_WYRM", "P_MINE", "I_CAMP", "I_SHRINE", "I_TOWER", "I_VILLAGE", "I_WYRM", "I_MINE" -> {
						var kind = flopfleee.projectmagus.kiln.KilnPlace.Kind.valueOf(act.substring(2));
						var place = ground.around(0, 0, 1500).stream().filter(p -> p.kind() == kind).min(java.util.Comparator.comparingDouble(p -> Math.hypot(p.x(), p.z()))).orElseThrow();
						System.out.println("[kiln] " + place);
						boolean in = act.startsWith("I");
						double[] w = switch (act) {
							case "P_TOWER" -> new double[]{12, 20, 24, 0, 13, 0};
							case "P_WYRM" -> new double[]{15, 9, 17, 0, 4, 2};
							case "I_CAMP" -> new double[]{3.5, 2.6, 8.5, -1, 1.2, -2};
							case "I_SHRINE" -> new double[]{2, 6.5, 6, 0, 6.5, -9};
							case "I_TOWER" -> new double[]{3, 28, 4, -4, 25.5, -3};
							case "I_VILLAGE" -> new double[]{1.5, 2.2, 6.5, -5, 1.6, -6};
							case "I_WYRM" -> new double[]{1, 3, 4.5, -1, 3.5, -8};
							case "I_MINE" -> new double[]{-5, -15.5, 6, 3, -17.5, -3};
							default -> new double[]{13, 12, 20, 0, 3, 0};
						};
						from = place.spot(0, 0, 0).add(place.spot((int) (w[0]), 0, (int) (w[2])).subtract(place.spot(0, 0, 0))).add(0, w[1], 0);
						to = place.spot((int) w[3], 0, (int) w[5]).add(0, w[4], 0);
						Vec3 far = place.spot(0, 0, 16);
						var who = java.util.List.of(flopfleee.projectmagus.entity.MagusEntities.CINDER_ACOLYTE, flopfleee.projectmagus.entity.MagusEntities.CINDER_WARDEN, flopfleee.projectmagus.entity.MagusEntities.CINDERWRIGHT, flopfleee.projectmagus.entity.MagusEntities.SLAG_HOUND, flopfleee.projectmagus.entity.MagusEntities.UNFINISHED);
						for (var spot : kind.folk) {
							Vec3 there = place.spot(spot.u(), spot.up(), spot.v());
							level.getChunk(BlockPos.containing(there));
							var mob = who.get(spot.who()).create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
							mob.snapTo(there.x, there.y, there.z, level.getRandom().nextFloat() * 360, 0);
							System.out.println("[kiln] " + spot + " fits " + level.noCollision(mob));
							level.addFreshEntity(mob);
						}
						stand = new double[]{in ? from.x : far.x, Math.max(81, place.floor() + 14), in ? from.z : far.z, 0, 0};
					}
					case "BATTLE" -> {
						var place = ground.around(0, 0, 1500).stream().filter(p -> p.kind() == flopfleee.projectmagus.kiln.KilnPlace.Kind.YARD).findFirst().orElseThrow();
						Vec3 mid = place.spot(0, 0, 0);
						for (int x = -1; x <= 1; x++) {
							for (int z = -1; z <= 1; z++) {
								level.getChunk((place.x() >> 4) + x, (place.z() >> 4) + z);
							}
						}
						for (BlockPos each : BlockPos.betweenClosed(BlockPos.containing(mid.add(-13, 0, -12)), BlockPos.containing(mid.add(13, 14, 12)))) {
							level.setBlock(each, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
						}
						stand = new double[]{mid.x, mid.y + 0.1, mid.z + 6, 180, 0};
						from = mid.add(14, 7, 8);
						to = mid.add(0, 1, 0);
					}
					case "LIVE", "LIVEVILLAGE", "LIVETOWER" -> {
						var kind = act.equals("LIVE") ? flopfleee.projectmagus.kiln.KilnPlace.Kind.CAMP : act.equals("LIVETOWER") ? flopfleee.projectmagus.kiln.KilnPlace.Kind.TOWER : flopfleee.projectmagus.kiln.KilnPlace.Kind.VILLAGE;
						var place = ground.around(0, 0, 1500).stream().filter(p -> p.kind() == kind).skip(1).findFirst().orElseThrow();
						Vec3 by = place.spot(0, 0, 21);
						level.getChunk(BlockPos.containing(by));
						int h = ground.getBaseHeight((int) by.x, (int) by.z, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, level, level.getChunkSource().randomState());
						stand = new double[]{by.x, h + 0.1, by.z, Math.toDegrees(Math.atan2(by.x - place.x(), place.z() - by.z)), 4};
						from = by.add(0, 9, 0);
						to = place.spot(0, 1, 0);
					}
					case "PAGES" -> stand = new double[]{f.x, 64, f.z + 14, 180, 0};
					case "CINDERKIN" -> {
						var place = ground.around(0, 0, 1500).stream().filter(p -> p.kind() == flopfleee.projectmagus.kiln.KilnPlace.Kind.YARD).findFirst().orElseThrow();
						Vec3 mid = place.spot(0, 0, 0);
						stand = new double[]{mid.x + 30, 110, mid.z, 0, 0};
						var ranks = java.util.List.of(flopfleee.projectmagus.entity.MagusEntities.CINDER_ACOLYTE, flopfleee.projectmagus.entity.MagusEntities.CINDER_WARDEN, flopfleee.projectmagus.entity.MagusEntities.CINDERWRIGHT);
						for (int i = 0; i < 3; i++) {
							var mob = ranks.get(i).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
							mob.snapTo(mid.x - 2.2 + i * 2.2, mid.y + 1, mid.z + 11.5, 0, 0);
							mob.setNoAi(true);
							mob.setYBodyRot(0);
							mob.setYHeadRot(0);
							level.getChunk(mob.blockPosition());
							level.addFreshEntity(mob);
						}
						from = mid.add(0.6, 2.9, 16);
						to = mid.add(0, 2, 11.5);
					}
					case "waystation", "kennel", "yard" -> {
						var kind = act.equals("waystation") ? flopfleee.projectmagus.kiln.KilnPlace.Kind.WAYSTATION : act.equals("kennel") ? flopfleee.projectmagus.kiln.KilnPlace.Kind.KENNEL : flopfleee.projectmagus.kiln.KilnPlace.Kind.YARD;
						var place = ground.around(0, 0, 900).stream().filter(p -> p.kind() == kind).min(java.util.Comparator.comparingDouble(p -> Math.hypot(p.x(), p.z()))).orElseThrow();
						Vec3 mid = new Vec3(place.x() + 0.5, place.floor(), place.z() + 0.5);
						Vec3 out = switch (place.turn()) {
							case 0 -> new Vec3(0, 0, 1);
							case 1 -> new Vec3(-1, 0, 0);
							case 2 -> new Vec3(0, 0, -1);
							default -> new Vec3(1, 0, 0);
						};
						Vec3 side = new Vec3(out.z, 0, -out.x);
						from = mid.add(out.scale(19)).add(side.scale(11)).add(0, 10, 0);
						to = mid.add(0, 2, 0);
						stand = new double[]{mid.x + out.x * 11, place.floor(), mid.z + out.z * 11, 0, 0};
					}
					case "DUNES", "SPIRES", "SCRAP", "PLATES", "GLASS", "GROVE" -> {
						var land = flopfleee.projectmagus.kiln.KilnGenerator.Land.valueOf(act.equals("GROVE") ? "GLASS" : act);
						search:
						for (int r = 70; r < 1500; r += 20) {
							for (int k = 0; k < 24; k++) {
								int x = (int) (Math.cos(k * 0.2618) * r), z = (int) (Math.sin(k * 0.2618) * r);
								if (ground.land(x, z) == land && ground.land(x + 45, z) == land && ground.land(x, z + 45) == land && ground.land(x - 45, z - 30) == land && Math.hypot(x - site.getX(), z - site.getZ()) > 200) {
									stand = new double[]{x + 0.5, 100, z + 0.5, 0, 0};
									break search;
								}
							}
						}
						from = new Vec3(stand[0] - 40, 104, stand[2] - 34);
						to = new Vec3(stand[0] + 10, 66, stand[2] + 10);
						if (act.equals("GROVE")) {
							int h = ground.getBaseHeight((int) stand[0], (int) stand[2], net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, level, level.getChunkSource().randomState());
							from = new Vec3(stand[0], h + 2.5, stand[2]);
							to = from.add(12, 1, 9);
						}
					}
					case "viaduct" -> {
						Vec3 back = new Vec3(-site.getX(), 0, -site.getZ()).normalize().yRot(-0.12F);
						Vec3 mid = f.add(back.scale(150));
						stand = new double[]{mid.x, 96, mid.z, 0, 0};
						from = mid.add(back.scale(30)).add(back.z * 44, 44, -back.x * 44);
						to = f.add(back.scale(80)).add(0, 24, 0);
					}
					case "keep" -> {
						stand = new double[]{f.x, 64, f.z + 50, 180, 0};
						from = f.add(60, 46, 76);
						to = f.add(0, 34, 0);
					}
					case "hall" -> {
						stand = new double[]{f.x, 64, f.z + 24, 180, 0};
						from = f.add(-15, 10, 28);
						to = f.add(1, 8, 0);
					}
					case "front", "fire", "melt", "pour", "quench", "strike" -> {
						from = f.add(7.5, 4.4, 17);
						to = f.add(0, 1, 8.5);
					}
					case "sky0", "sky1" -> {
						stand = new double[]{200, 110, 200, 0, 0};
						from = new Vec3(200, 120, 200);
						to = act.equals("sky0") ? from.add(-8, 6, -10) : from.add(10, 4, 8);
					}
					case "SMALL", "MIDDLING", "GREAT", "erupt", "crater", "extinct" -> {
						var want = act.equals("erupt") || act.equals("crater") ? flopfleee.projectmagus.kiln.Volcano.Size.MIDDLING : act.equals("extinct") ? null : flopfleee.projectmagus.kiln.Volcano.Size.valueOf(act);
						var state = act.equals("extinct") ? flopfleee.projectmagus.kiln.Volcano.State.EXTINCT : flopfleee.projectmagus.kiln.Volcano.State.ACTIVE;
						var v = ground.volcanoes(0, 0, 4000).stream().filter(q -> (want == null || q.size() == want) && q.state() == state).min(java.util.Comparator.comparingDouble(q -> q.from(0, 0))).orElseThrow();
						System.out.println("[kiln] " + v);
						double wide = v.size().wide;
						boolean close = act.equals("crater") || act.equals("extinct");
						stand = new double[]{v.x() + wide * 0.5, 145, v.z() + wide * 0.5, 0, 0};
						from = close ? new Vec3(v.x() + v.size().mouth * 1.5, v.rim() + 16, v.z() + v.size().mouth * 1.5) : new Vec3(v.x() + wide * 1.25, v.rim() + 6, v.z() + wide * 1.05);
						to = new Vec3(v.x(), close ? v.rim() - 6 : v.base() + v.size().tall * (act.equals("erupt") ? 1.1 : 0.55), v.z());
						if (act.equals("erupt")) {
							flopfleee.projectmagus.kiln.Volcanoes.wake(level, v, true);
						}
					}
					case "mould", "arena", "stairs" -> {
						var v = ground.mould();
						Vec3 mid = new Vec3(v.x() + 0.5, flopfleee.projectmagus.kiln.Volcano.ARENA, v.z() + 0.5);
						Vec3 ahead = v.ahead();
						Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
						stand = new double[]{mid.x + ahead.x * 20, 97, mid.z + ahead.z * 20, 0, 0};
						from = act.equals("mould") ? mid.add(ahead.scale(125)).add(side.scale(70)).add(0, 50, 0) : act.equals("arena") ? mid.add(ahead.scale(24)).add(side.scale(12)).add(0, 17, 0) : mid.add(ahead.scale(110)).add(0, -24, 0);
						if (act.equals("mould")) {
							stand = new double[]{mid.x + ahead.x * 60, 130, mid.z + ahead.z * 60, 0, 0};
						}
						to = act.equals("stairs") ? mid.add(ahead.scale(30)).add(0, 6, 0) : mid;
					}
					case "bellows" -> {
						from = f.add(-11.5, 4.2, 12.5);
						to = f.add(-5.5, 0.9, 7.5);
					}
					case "wheel0", "wheel1", "wheel2" -> {
						double a = act.equals("wheel0") ? 0 : act.equals("wheel1") ? 0.5 : -0.6;
						from = f.add(-4 + 2.6 * Math.sin(a), 1.6, 12 + 2.6 * Math.cos(a));
						to = f.add(-4, 1.3, 12);
					}
					case "cave" -> {
						search:
						for (int r = 60; r < 700; r += 3) {
							for (int k = 0; k < 40; k++) {
								int x = (int) (Math.cos(k * 0.157) * r), z = (int) (Math.sin(k * 0.157) * r);
								var column = ground.getBaseColumn(x, z, level, level.getChunkSource().randomState());
								for (int y = 48; y < 80; y++) {
									boolean open = true;
									for (int i = 0; i < 5; i++) {
										open &= column.getBlock(y + i).isAir();
									}
									if (open && !column.getBlock(y - 1).isAir() && !column.getBlock(y + 9).isAir() && !column.getBlock(y + 12).isAir()) {
										stand = new double[]{x + 0.5, y, z + 0.5, 0, 0};
										break search;
									}
								}
							}
						}
						System.out.println("[kiln] a cave at " + java.util.Arrays.toString(stand));
						int best = -1;
						for (int k = 0; k < 24; k++) {
							double a = k * Math.PI / 12;
							int n = 0;
							while (n < 40) {
								BlockPos each = BlockPos.containing(stand[0] - Math.sin(a) * n, stand[1] + 1.6, stand[2] + Math.cos(a) * n);
								level.getChunk(each);
								if (!level.getBlockState(each).isAir()) {
									break;
								}
								n++;
							}
							if (n > best) {
								best = n;
								stand[3] = Math.toDegrees(a);
							}
						}
						System.out.println("[kiln] open for " + best);
					}
					case "mobs" -> {
						var place = ground.around(0, 0, 900).stream().filter(p -> p.kind() == flopfleee.projectmagus.kiln.KilnPlace.Kind.YARD).findFirst().orElseThrow();
						Vec3 mid = new Vec3(place.x() + 0.5, place.floor(), place.z() + 0.5);
						stand = new double[]{mid.x + 40, 110, mid.z, 0, 0};
						var types = java.util.List.of(flopfleee.projectmagus.entity.MagusEntities.KILNBACK, flopfleee.projectmagus.entity.MagusEntities.ASHLING, flopfleee.projectmagus.entity.MagusEntities.ASHLING, flopfleee.projectmagus.entity.MagusEntities.SLAG_HOUND, flopfleee.projectmagus.entity.MagusEntities.UNFINISHED);
						for (int i = 0; i < types.size(); i++) {
							var mob = types.get(i).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
							mob.snapTo(mid.x + new double[]{-3, -0.5, 0.6, 2.4, 4.6}[i], mid.y, mid.z + 11.4, 20, 0);
							level.getChunk(mob.blockPosition());
							level.addFreshEntity(mob);
						}
						from = mid.add(0.7, 3.4, 15.6);
						to = mid.add(0.7, 0.8, 10);
					}
					default -> {
					}
				}
				var tongs = new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.TONGS);
				long now = level.getGameTime();
				var piece = flopfleee.projectmagus.gear.Piece.HELMET;
				if (stand[1] == 64 && at.apply(KF[0]) != null) {
					for (var each : KF) {
						var station = at.apply(each);
						station.work = null;
						station.packed = false;
						station.fill = 0;
						station.setting = 0;
						station.metal = 0;
						station.melted = 0;
						station.fuel = 0;
					}
					var pot = at.apply(flopfleee.projectmagus.kiln.StationBlock.Kind.CRUCIBLE);
					var mould = at.apply(flopfleee.projectmagus.kiln.StationBlock.Kind.MOULD);
					switch (act) {
						case "front", "fire", "pump", "melt", "pour", "hall" -> {
							pot.metal = 12;
							pot.fuel = 1500;
							pot.heat = act.equals("melt") || act.equals("front") ? 700 : act.equals("pump") ? 1250 : 1590;
							pot.melted = act.equals("melt") || act.equals("front") ? 0 : act.equals("pump") ? 0.3F : 1;
							mould.packed = act.equals("pour") || act.equals("fire");
							if (act.equals("pour")) {
								stand = new double[]{f.x - 3.2, 64, f.z + 13.8, 172, 24};
							} else if (act.equals("pump")) {
								stand = new double[]{f.x - 5.6, 64, f.z + 13, 176, 24};
							}
						}
						case "strike" -> {
							at.apply(flopfleee.projectmagus.kiln.StationBlock.Kind.ANVIL).work = new flopfleee.projectmagus.kiln.Work(piece, 1040, now, 40, 0, 0, 0, 0);
							player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.SMITHS_HAMMER));
							stand = new double[]{f.x + 4, 64, f.z + 15.5, 180, 30};
						}
						case "quench" -> {
							flopfleee.projectmagus.kiln.Work.load(tongs, new flopfleee.projectmagus.kiln.Work(piece, 810, now, 44, 8, 8, 0, 0), level);
							player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tongs);
							stand = new double[]{f.x + 8, 64, f.z + 15.6, 180, 32};
						}
						case "worn" -> {
							for (var each : flopfleee.projectmagus.gear.Piece.ALL) {
								player.setItemSlot(each.slot, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.KILNSTEEL.get(each)));
							}
							stand = new double[]{f.x, 64, f.z + 15, 20, 0};
							from = f.add(1.6, 1.7, 18.6);
							to = f.add(0, 1.3, 15);
						}
						default -> {
						}
					}
				}
				player.teleportTo(level, stand[0], stand[1], stand[2], java.util.Set.of(), (float) stand[3], (float) stand[4], true);
				if (act.startsWith("F_")) {
					flopfleee.projectmagus.kiln.Kiln.visit(player);
					var him = flopfleee.projectmagus.kiln.Kiln.first();
					var v = ground.mould();
					Vec3 mid = new Vec3(v.x() + 0.5, flopfleee.projectmagus.kiln.Volcano.ARENA, v.z() + 0.5);
					Vec3 ahead = v.ahead();
					Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
					him.settle(v);
					him.obedient = true;
					double far = switch (act) {
						case "F_SLAM", "F_SWEEP", "F_COMBO", "F_REACH" -> 4.6;
						case "F_CHARGE", "F_POUR" -> 12;
						default -> 10;
					};
					Vec3 me = mid.add(ahead.scale(far));
					player.teleportTo(level, me.x, me.y, me.z, java.util.Set.of(), (float) Math.toDegrees(Math.atan2(ahead.x, -ahead.z)), -12, true);
					from = mid.add(side.scale(act.equals("F_PORTRAIT") ? 4 : 12)).add(ahead.scale(act.equals("F_PORTRAIT") ? 9 : 10)).add(0, act.equals("F_PORTRAIT") ? 4.5 : 5.5, 0);
					to = mid.add(ahead.scale(act.equals("F_PORTRAIT") ? 0 : 2)).add(0, act.equals("F_PORTRAIT") ? 3.8 : 3.2, 0);
					if (act.equals("F_TANK")) {
						Vec3 tank = flopfleee.projectmagus.kiln.KilnArena.tank(v, 0);
						him.snapTo(tank.x + (mid.x - tank.x) * 0.2, 97, tank.z + (mid.z - tank.z) * 0.2, him.getYRot(), 0);
						from = tank.add(mid.subtract(tank).scale(0.75)).add(ahead.scale(9)).add(0, 6, 0);
						to = tank.add(0, 4, 0);
					} else if (act.equals("F_VENT")) {
						Vec3 vent = flopfleee.projectmagus.kiln.KilnArena.vent(v, 0);
						him.snapTo(vent.x, 97, vent.z, him.getYRot(), 0);
						from = vent.add(ahead.scale(14)).add(side.scale(-6)).add(0, 5, 0);
						to = vent.add(0, 4, 0);
					}
				}
				if (stand[1] >= 80 && !act.startsWith("F_") && !act.equals("BATTLE") && !act.startsWith("LIVE")) {
					player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
				} else {
					player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
				}
				if (from != null) {
					camera[0] = look(from, to);
				}
			});
			context.waitTicks(act.equals("knock") ? 6 : Integer.getInteger("magus.settle", 90));
			on(world, player -> {
				if (flopfleee.projectmagus.kiln.Kiln.here(player.level())) {
					for (var each : KF) {
						BlockPos pos = flopfleee.projectmagus.kiln.KilnForge.station(0, each);
						if (player.level().isLoaded(pos)) {
							player.level().sendBlockUpdated(pos, player.level().getBlockState(pos), player.level().getBlockState(pos), 3);
						}
					}
				}
			});
			context.waitTicks(4);
			String around = System.getProperty("magus.camera", "");
			context.runOnClient(minecraft -> {
				minecraft.gui.setScreen(null);
				flopfleee.projectmagus.client.fx.DuelCamera.devView = eyes ? null : view(around.isEmpty() ? camera[0] : around);
				minecraft.options.setCameraType(eyes ? net.minecraft.client.CameraType.FIRST_PERSON : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			int length = switch (act) {
				case "knock" -> 46;
				case "pour" -> 190;
				case "strike" -> 130;
				case "pump" -> 90;
				case "fire", "melt", "mobs" -> 40;
				case "erupt" -> 160;
				case "BATTLE" -> 240;
				default -> act.startsWith("F_") && !act.equals("F_SLEEP") && !act.equals("F_PORTRAIT") ? switch (act) {
					case "F_VENT" -> 200;
					case "F_TANK", "F_QUENCH" -> 70;
					case "F_REMAKE" -> 130;
					default -> flopfleee.projectmagus.entity.FirstTryEntity.Act.valueOf(act.substring(2)).ticks;
				} : 20;
			};
			int frame = 0;
			for (int tick = 0; tick < length; tick++) {
				boolean use = act.equals("pump") && tick % 20 == 4 || act.equals("strike") && tick % 14 == 6 || act.equals("quench") && tick == 4 || act.equals("pour") && tick == 10;
				float[] fill = new float[1];
				int now = tick;
				on(world, player -> {
					player.setHealth(player.getMaxHealth());
					if (act.startsWith("LIVE") && now == 0) {
						var all = new java.util.TreeMap<String, Integer>();
						player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(50)).forEach(m -> all.merge(m.getType().toShortString(), 1, Integer::sum));
						System.out.println("[kiln] living there: " + all + ", player " + player.getHealth() + " " + player.position());
					}
					if (act.equals("PAGES") && now == 0) {
						for (int page : new int[]{1, 2, 5, 7, 8, 9, 14, 16, 21, 22, 25}) {
							flopfleee.projectmagus.lore.Pages.give(player, page, false);
						}
						flopfleee.projectmagus.lore.Pages.give(player, 23, true);
					}
					if (act.equals("BATTLE") && now == 0) {
						var ranks = java.util.List.of(flopfleee.projectmagus.entity.MagusEntities.CINDER_ACOLYTE, flopfleee.projectmagus.entity.MagusEntities.CINDER_ACOLYTE, flopfleee.projectmagus.entity.MagusEntities.CINDER_WARDEN, flopfleee.projectmagus.entity.MagusEntities.CINDERWRIGHT);
						for (int i = 0; i < 4; i++) {
							var mob = ranks.get(i).create(player.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
							mob.snapTo(player.getX() - 6 + i * 4, player.getY(), player.getZ() - 10, 0, 0);
							mob.setTarget(player);
							player.level().addFreshEntity(mob);
						}
					}
					if (act.startsWith("F_") || act.equals("BATTLE")) {
						player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 3, false, false));
						player.clearFire();
					}
					if (act.startsWith("F_") && now == 0) {
						player.level().getEntitiesOfClass(flopfleee.projectmagus.entity.KilnMob.class, player.getBoundingBox().inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
						var him = flopfleee.projectmagus.kiln.Kiln.first();
						String what = act.substring(2);
						if (!List.of("SLEEP", "WAKE").contains(what)) {
							him.skipTo(List.of("POUR", "CAST", "RAIN").contains(what) ? 2 : List.of("COMBO", "REMAKE", "DONE").contains(what) ? 3 : 1);
							if (him.phase() == 1) {
								him.setHealth(him.getMaxHealth());
							}
							him.chase(player);
							him.begin(flopfleee.projectmagus.entity.FirstTryEntity.Act.NONE);
							him.warm(List.of("QUENCH", "TANK", "COMBO", "RAIN").contains(what) ? 96 : List.of("POUR", "CAST", "PORTRAIT").contains(what) ? 55 : List.of("SLAM", "SWEEP").contains(what) ? -100 : 25);
						}
						switch (what) {
							case "SLEEP", "PORTRAIT", "VENT" -> {
							}
							case "WAKE" -> him.wake(player);
							case "QUENCH" -> him.quench();
							case "TANK" -> him.tank(0);
							default -> him.begin(flopfleee.projectmagus.entity.FirstTryEntity.Act.valueOf(what));
						}
					}
					if (act.equals("pour")) {
						fill[0] = ((flopfleee.projectmagus.kiln.StationBlockEntity) player.level().getBlockEntity(flopfleee.projectmagus.kiln.KilnForge.station(0, flopfleee.projectmagus.kiln.StationBlock.Kind.MOULD))).fill;
					}
				});
				if (act.equals("strike") && tick % 14 < 6) {
					context.runOnClient(minecraft -> {
						var station = (flopfleee.projectmagus.kiln.StationBlockEntity) minecraft.level.getBlockEntity(flopfleee.projectmagus.kiln.KilnForge.station(0, flopfleee.projectmagus.kiln.StationBlock.Kind.ANVIL));
						Vec3 aim = Vec3.atBottomCenterOf(station.getBlockPos()).add(station.spotX, flopfleee.projectmagus.kiln.StationBlockEntity.FACE + (station.work == null ? 0 : station.work.tall()), station.spotZ).subtract(minecraft.player.getEyePosition());
						minecraft.player.setYRot(net.minecraft.util.Mth.rotLerp(0.5F, minecraft.player.getYRot(), (float) Math.toDegrees(Math.atan2(-aim.x, aim.z))));
						minecraft.player.setXRot(net.minecraft.util.Mth.lerp(0.5F, minecraft.player.getXRot(), (float) -Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance()))));
					});
				}
				if (use) {
					if (act.equals("pour")) {
						context.getInput().holdKey(options -> options.keyUse);
					} else {
						context.getInput().pressKey(options -> options.keyUse);
					}
				}
				if (act.equals("pour") && fill[0] >= 90) {
					context.getInput().releaseKey(options -> options.keyUse);
				}
				if (tick % step == 0) {
					frame = film("kiln/" + when, frame, perTick);
				}
				context.waitTick();
			}
			context.getInput().releaseKey(options -> options.keyUse);
		}
	}

	/** The same, for the Gloaming. */
	private void gloam(TestSingleplayerContext world) {
		resize();
		boolean hud = Boolean.getBoolean("magus.hud");
		if (!hud) {
			context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		}
		context.runOnClient(minecraft -> minecraft.options.renderDistance().set(Integer.getInteger("magus.distance", 8)));
		var server = world.getServer();
		server.runCommand("time set 12700");
		meadow(world);
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 0.5 -60 7.5 0 0");
		server.runCommand("fill 0 -60 10 0 -56 10 minecraft:dark_oak_log");
		context.waitTicks(20);
		for (String when : System.getProperty("magus.when", "gate").split(",")) {
			boolean eyes = when.startsWith("eye");
			String act = when.replace("eye", "");
			if (!act.equals("knock")) {
				on(world, player -> flopfleee.projectmagus.gloam.Gloam.enter(player));
				for (int i = 0; i < 300 && context.computeOnClient(m -> m.player == null || !flopfleee.projectmagus.gloam.Gloam.here(m.level)); i++) {
					context.waitTick();
				}
			}
			String[] camera = {"-3.4 -57.8 5|-38 12"};
			on(world, player -> {
				var level = player.level();
				player.setHealth(player.getMaxHealth());
				player.getInventory().clearContent();
				player.getAbilities().flying = false;
				if (act.equals("knock")) {
					player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.GRIMOIRE));
					BlockPos at = new BlockPos(0, -59, 10);
					flopfleee.projectmagus.kiln.Kiln.seal(player);
					flopfleee.projectmagus.gloam.Gloam.knock(player, at, level.getBlockState(at));
					return;
				}
				var ground = (flopfleee.projectmagus.gloam.GloamGenerator) level.getChunkSource().getGenerator();
				Vec3 lodge = Vec3.atBottomCenterOf(flopfleee.projectmagus.gloam.GloamLand.lodge()), glade = Vec3.atBottomCenterOf(flopfleee.projectmagus.gloam.GloamLand.glade());
				Vec3 stand = new Vec3(0.5, 68, 8), from = null, to = null;
				boolean ghost = true;
				var types = java.util.List.of(flopfleee.projectmagus.entity.MagusEntities.HUSHED_CUB, flopfleee.projectmagus.entity.MagusEntities.HUSHED_STALKER, flopfleee.projectmagus.entity.MagusEntities.HUSHED_SEER, flopfleee.projectmagus.entity.MagusEntities.DUSK_HOUND, flopfleee.projectmagus.entity.MagusEntities.NIGHTMARE, flopfleee.projectmagus.entity.MagusEntities.MOON_MOTH, flopfleee.projectmagus.entity.MagusEntities.DUSK_HART, flopfleee.projectmagus.entity.MagusEntities.HUNTSMAN);
				if (act.startsWith("P_") || act.startsWith("I_") || act.startsWith("LIVE_")) {
					var kind = flopfleee.projectmagus.gloam.GloamPlace.Kind.valueOf(act.substring(act.indexOf('_') + 1));
					var place = ground.around(0, 0, 1500).stream().filter(q -> q.kind() == kind).min(java.util.Comparator.comparingDouble(q -> Math.hypot(q.x(), q.z()))).orElseThrow();
					System.out.println("[gloam] " + place);
					boolean in = act.startsWith("I");
					double[] w = switch (act) {
						case "P_VILLAGE" -> new double[]{26, 24, 34, 0, 12, 0};
						case "I_VILLAGE" -> new double[]{5, 18, 12, -3, 15.5, -2};
						case "I_HOLLOW" -> new double[]{1, 2.6, 4, -1, 1, -3};
						case "I_CAMP" -> new double[]{5, 2.6, 9, -1, 1, -2};
						case "I_STONES" -> new double[]{2, 2, 9, 0, 2, -3};
						case "I_RUIN" -> new double[]{1, 3, 9, 0, 2, -6};
						case "I_SHRINE" -> new double[]{2, 2.6, 8, 0, 2, -3};
						case "I_NEST" -> new double[]{1, 2, 9, 0, 5, -3};
						default -> new double[]{12, 11, 20, 0, 4, 0};
					};
					from = place.spot((int) w[0], 0, (int) w[2]).add(0, w[1], 0);
					to = place.spot((int) w[3], 0, (int) w[5]).add(0, w[4], 0);
					stand = from.add(0, 12, 0);
					if (act.startsWith("LIVE_")) {
						Vec3 by = place.spot(0, 0, kind.wide + 6);
						int h = ground.getBaseHeight((int) by.x, (int) by.z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, level, level.getChunkSource().randomState());
						stand = new Vec3(by.x, h + 1.1, by.z);
						ghost = false;
					} else {
						for (var spot : kind.folk) {
							Vec3 there = place.spot(spot.u(), spot.up(), spot.v());
							level.getChunk(BlockPos.containing(there));
							var mob = types.get(spot.who()).create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
							mob.snapTo(there.x, there.y, there.z, level.getRandom().nextFloat() * 360, 0);
							System.out.println("[gloam] " + spot + " fits " + level.noCollision(mob));
							level.addFreshEntity(mob);
						}
					}
				} else if (act.startsWith("L_") || act.startsWith("LOW_")) {
					var land = flopfleee.projectmagus.gloam.GloamGenerator.Land.valueOf(act.substring(act.indexOf('_') + 1));
					search:
					for (int r = 60; r < 1500; r += 16) {
						for (int k = 0; k < 24; k++) {
							int x = (int) (Math.cos(k * 0.2618) * r), z = (int) (Math.sin(k * 0.2618) * r);
							if (ground.land(x, z) == land && ground.land(x + 30, z) == land && ground.land(x, z + 30) == land && ground.land(x - 30, z - 20) == land) {
								stand = new Vec3(x + 0.5, 100, z + 0.5);
								break search;
							}
						}
					}
					int h = ground.getBaseHeight((int) stand.x, (int) stand.z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, level, level.getChunkSource().randomState());
					from = act.startsWith("LOW") ? new Vec3(stand.x, h + 3, stand.z) : new Vec3(stand.x - 30, h + 34, stand.z - 30);
					to = act.startsWith("LOW") ? from.add(12, 0.6, 9) : new Vec3(stand.x + 14, h, stand.z + 14);
				} else if (act.startsWith("V_")) {
					flopfleee.projectmagus.gloam.Gloam.visit(player);
					var her = flopfleee.projectmagus.gloam.Gloam.vayle();
					her.settle();
					her.obedient = true;
					boolean sitting = java.util.List.of("V_SIT", "V_RISE").contains(act);
					double far = switch (act) {
						case "V_EMBRACE", "V_VOLLEY", "V_THORNS", "V_LULLABY" -> 11;
						case "V_FACE", "V_FACE2", "V_FACE3" -> 30;
						default -> 7;
					};
					if (!sitting) {
						her.snapTo(glade.x, 68, glade.z, 0, 0);
					}
					Vec3 mid = sitting ? flopfleee.projectmagus.gloam.GloamLand.seat() : glade;
					stand = mid.add(0, 0, far);
					boolean face = act.startsWith("V_FACE") || sitting;
					from = face ? mid.add(1.6, 2.9, 4.6) : mid.add(13, 6.5, 9);
					to = face ? mid.add(0, 2.1, 0) : mid.add(0, 1.2, 4);
					ghost = act.startsWith("V_FACE");
				} else {
					switch (act) {
						case "gate" -> {
							from = new Vec3(8, 72, 16);
							to = new Vec3(0.5, 72, -2);
						}
						case "LODGE" -> {
							from = lodge.add(24, 20, 44);
							to = lodge.add(0, 8, 0);
							stand = lodge.add(0, 0, 30);
						}
						case "HALL" -> {
							from = lodge.add(6, 6.5, 15);
							to = lodge.add(-1, 2, 0);
							stand = lodge.add(0, 1, 14);
						}
						case "GLADE" -> {
							from = glade.add(20, 22, 42);
							to = glade.add(0, 9, -10);
							stand = glade.add(0, 0, 30);
						}
						case "SWING" -> {
							from = glade.add(5, 4, 4);
							to = glade.add(0, 3, -12);
							stand = glade.add(0, 0, 30);
						}
						case "SKY", "SKY2", "MOON" -> {
							from = lodge.add(0, 70, 120);
							to = act.equals("MOON") ? from.add(-10, 7, 6) : act.equals("SKY") ? from.add(-10, 3, 1) : from.add(5, 5, 8);
							stand = from;
						}
						case "LOOM", "BASIN" -> {
							boolean loom = act.equals("LOOM");
							BlockPos at = loom ? flopfleee.projectmagus.gloam.GloamLand.loom() : flopfleee.projectmagus.gloam.GloamLand.basin();
							stand = Vec3.atBottomCenterOf(at).add(0, 0, 3);
							from = Vec3.atBottomCenterOf(at).add(1.6, 2.2, 3);
							to = Vec3.atBottomCenterOf(at).add(0, 1, 0);
							level.getChunk(at);
							var one = (flopfleee.projectmagus.gloam.LoomEntity) level.getBlockEntity(at);
							one.strung = loom;
							one.essence = loom ? flopfleee.projectmagus.gear.Essence.MARE : null;
							one.passes = 4;
							one.since = level.getGameTime();
							one.soaking = loom ? null : new flopfleee.projectmagus.gear.Charm(flopfleee.projectmagus.gear.Essence.MOTH, true, 0, 60, false);
							one.sunk = level.getGameTime() + 90;
							level.sendBlockUpdated(at, one.getBlockState(), one.getBlockState(), 3);
							ghost = false;
						}
						case "GEAR" -> {
							stand = lodge.add(0, 1, 14);
							for (var each : flopfleee.projectmagus.gear.Piece.ALL) {
								player.setItemSlot(each.slot, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.KILNSTEEL.get(each)));
							}
							for (int i = 0; i < 2; i++) {
								flopfleee.projectmagus.gear.Charms.wear(player, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.CHARMS.get(i == 0 ? flopfleee.projectmagus.gear.Essence.HOUND : flopfleee.projectmagus.gear.Essence.KIND)[i]));
							}
							ghost = false;
						}
						case "FOLK", "BEASTS", "HUNT", "TRACKS" -> {
							Vec3 mid = glade.add(0, 0, 14);
							level.getChunk(BlockPos.containing(mid));
							stand = mid.add(0, 0, 12);
							if (act.equals("FOLK") || act.equals("BEASTS")) {
								var who = act.equals("FOLK") ? types.subList(0, 3) : types.subList(3, 8);
								double[] x = act.equals("FOLK") ? new double[]{-1.9, 0, 1.9} : new double[]{-4.8, -2.8, -0.8, 1.6, 4.6};
								for (int i = 0; i < who.size(); i++) {
									var mob = who.get(i).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
									mob.snapTo(mid.x + x[i], mid.y + (i == 2 && act.equals("BEASTS") ? 1.4 : 0), mid.z, -25, 0);
									mob.setNoAi(true);
									mob.setYBodyRot(-25);
									mob.setYHeadRot(-25);
									level.addFreshEntity(mob);
								}
								from = mid.add(1, act.equals("FOLK") ? 2.2 : 3.2, act.equals("FOLK") ? 4.6 : 8);
								to = mid.add(0, 1, 0);
							} else {
								stand = new Vec3(60, 0, 60);
								search:
								for (int r = 60; r < 900; r += 16) {
									for (int k = 0; k < 24; k++) {
										int x = (int) (Math.cos(k * 0.2618) * r), z = (int) (Math.sin(k * 0.2618) * r);
										if (ground.land(x, z) == flopfleee.projectmagus.gloam.GloamGenerator.Land.MEADOW && ground.land(x + 20, z) == flopfleee.projectmagus.gloam.GloamGenerator.Land.MEADOW && ground.land(x, z + 20) == flopfleee.projectmagus.gloam.GloamGenerator.Land.MEADOW) {
											stand = new Vec3(x + 0.5, 0, z + 0.5);
											break search;
										}
									}
								}
								int h = ground.getBaseHeight((int) stand.x, (int) stand.z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, level, level.getChunkSource().randomState());
								stand = new Vec3(stand.x, h + 1.1, stand.z);
								from = stand.add(7, 8, 9);
								to = stand;
								ghost = false;
							}
						}
						case "WHALE", "WHALED", "WHALES", "WHALER", "WHALEX" -> {
							ghost = false;
							stand = glade.add(0, 1, 22);
							var whale = flopfleee.projectmagus.entity.MagusEntities.SHADOW_WHALE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
							whale.setCustomName(net.minecraft.network.chat.Component.literal("whale"));
							whale.snapTo(stand.x - 30, stand.y + 20, stand.z - 10, -90, 0);
							level.addFreshEntity(whale);
							from = stand.add(3, 1.5, 7);
							to = stand.add(0, 9, -8);
						}
						case "POSE1", "POSE2", "POSE3" -> {
							stand = glade.add(0, 40, 22);
							var whale = flopfleee.projectmagus.entity.MagusEntities.SHADOW_WHALE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
							whale.setCustomName(net.minecraft.network.chat.Component.literal("whale"));
							whale.setNoAi(true);
							whale.snapTo(stand.x, stand.y, stand.z, 0, 0);
							level.addFreshEntity(whale);
							from = stand.add(act.equals("POSE1") ? new Vec3(11, 4, 12) : act.equals("POSE2") ? new Vec3(-20, 14, -14) : new Vec3(9, -9, 6));
							to = stand.add(0, 2, act.equals("POSE1") ? 0 : act.equals("POSE2") ? -16 : -6);
							stand = stand.add(0, -14, 20);
						}
						case "WEAR8", "WEAR9", "WEAR1", "WEAR2", "WEAR3", "WEAR4", "WEAR5", "WEAR6", "WEAR7" -> {
							ghost = false;
							stand = lodge.add(0, 1, 14);
							var on = switch (act) {
								case "WEAR1" -> flopfleee.projectmagus.gear.Suit.CINDERKIN.pieces();
								case "WEAR2" -> flopfleee.projectmagus.gear.Suit.WILD_HUNT.pieces();
								case "WEAR3" -> flopfleee.projectmagus.gear.Suit.HUSHED.pieces();
								case "WEAR4" -> List.of(flopfleee.projectmagus.gear.Wear.WYRMBONE_HELM, flopfleee.projectmagus.gear.Wear.FURNACE_PLATE, flopfleee.projectmagus.gear.Wear.ASHWALKERS);
								case "WEAR5" -> List.of(flopfleee.projectmagus.gear.Wear.HOLLOW_CROWN, flopfleee.projectmagus.gear.Wear.STARHIDE_MANTLE, flopfleee.projectmagus.gear.Wear.SHADOWSTEPS);
								case "WEAR9" -> List.of(flopfleee.projectmagus.gear.Wear.CINDER_WRAPS, flopfleee.projectmagus.gear.Wear.CINDER_ROBE);
								default -> List.of(flopfleee.projectmagus.gear.Wear.VAYLES_VEIL, flopfleee.projectmagus.gear.Wear.HUNT_CUIRASS, flopfleee.projectmagus.gear.Wear.HUNT_GREAVES, flopfleee.projectmagus.gear.Wear.SHADOWSTEPS, flopfleee.projectmagus.gear.Wear.MOONLIT_GAUNTLET);
							};
							for (var each : on) {
								player.setItemSlot(each.piece.slot, flopfleee.projectmagus.gear.WearItem.of(each, level.getRandom()));
							}
							if (act.equals("WEAR8")) {
								player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.item.ItemStack.EMPTY);
								player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.FIRST_HAND));
							}
							from = act.equals("WEAR9") ? stand.add(1, 2.6, -5) : stand.add(act.equals("WEAR8") ? -1.9 : 1.1, 1.9, act.equals("WEAR8") ? -1.9 : -2.5);
							to = stand.add(0, 1.15, 0);
						}
						case "WALK" -> {
							ghost = false;
							stand = new Vec3(60.5, ground.getBaseHeight(60, 60, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, level, level.getChunkSource().randomState()) + 1, 60.5);
							player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TORCH));
						}
						default -> {
						}
					}
				}
				player.teleportTo(level, stand.x, stand.y, stand.z, java.util.Set.of(), 180, act.equals("LOOM") || act.equals("BASIN") ? 22 : 0, true);
				player.setGameMode(ghost ? net.minecraft.world.level.GameType.SPECTATOR : act.startsWith("HUNT") ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SURVIVAL);
				if (from != null) {
					camera[0] = look(from, to);
				}
			});
			context.waitTicks(act.equals("knock") ? 6 : Integer.getInteger("magus.settle", 90));
			String around = System.getProperty("magus.camera", "");
			context.runOnClient(minecraft -> {
				minecraft.gui.setScreen(null);
				flopfleee.projectmagus.client.fx.DuelCamera.devView = eyes ? null : view(around.isEmpty() ? camera[0] : around);
				minecraft.options.setCameraType(eyes ? net.minecraft.client.CameraType.FIRST_PERSON : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			int length = Integer.getInteger("magus.length", act.equals("knock") ? 50 : act.equals("HUNT") ? 200 : act.startsWith("WHALE") ? 260 : act.startsWith("WEAR") ? 36 : act.equals("LOOM") || act.equals("BASIN") ? 110 : act.startsWith("V_") && !act.startsWith("V_FACE") && !act.equals("V_SIT") ? flopfleee.projectmagus.entity.KindVayleEntity.Act.valueOf(act.substring(2)).ticks : 20);
			int frame = 0;
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				on(world, player -> {
					player.setHealth(player.getMaxHealth());
					if (act.startsWith("LIVE") && now == 0) {
						var all = new java.util.TreeMap<String, Integer>();
						player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(50)).forEach(m -> all.merge(m.getType().toShortString(), 1, Integer::sum));
						System.out.println("[gloam] living there: " + all + ", player " + player.getHealth() + " " + player.position());
					}
					if (act.equals("WALK") && now == 0) {
						flopfleee.projectmagus.gloam.Gloam.stir(player, 70);
					}
					if (act.equals("V_LULLABY") && now == 40) {
						flopfleee.projectmagus.gloam.Gloam.vayle().drowse(player, 45);
					}
					if (act.equals("TRACKS") && now == 0) {
						flopfleee.projectmagus.gloam.Tracks.begin(player.level(), player);
					}
					if (act.equals("HUNT") && now == 0) {
						for (int i = 0; i < 4; i++) {
							var mob = (i == 0 ? flopfleee.projectmagus.entity.MagusEntities.HUNTSMAN : flopfleee.projectmagus.entity.MagusEntities.DUSK_HOUND).create(player.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
							mob.snapTo(player.getX() - 3 + i * 2, player.getY() + 1, player.getZ() - 12, 0, 0);
							mob.setTarget(player);
							player.level().addFreshEntity(mob);
						}
						player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
					}
					if (act.equals("HUNT") || act.startsWith("V_")) {
						player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 3, false, false));
					}
					if (act.startsWith("WHALE")) {
						var whale = player.level().getEntitiesOfClass(flopfleee.projectmagus.entity.WhaleEntity.class, player.getBoundingBox().inflate(150)).stream().findFirst().orElse(null);
						if (whale != null) {
							if (now == 0 && !act.equals("WHALE") && !act.equals("WHALER")) {
								whale.hurtServer(player.level(), player.level().damageSources().playerAttack(player), act.equals("WHALEX") ? 5000 : 1);
							}
							if (now == 4 && act.equals("WHALER")) {
								var part = whale.parts().get(1);
								player.teleportTo(player.level(), part.getX(), part.getY() + part.getBbHeight() + 0.6, part.getZ(), java.util.Set.of(), player.getYRot(), 20, true);
							}
							if (now % 20 == 0) {
								System.out.println("[gloam] whale " + whale.stage() + " " + whale.position().subtract(player.position()) + " player " + player.position());
							}
						}
					}
					if (act.startsWith("WEAR") && now == 18) {
						player.teleportTo(player.level(), player.getX(), player.getY(), player.getZ(), java.util.Set.of(), 0, 0, true);
					}
					if (act.equals("WEAR9") && now == 1) {
						player.teleportTo(player.level(), player.getX(), player.getY() + 5, player.getZ(), java.util.Set.of(), 180, 0, true);
					}
					if (act.equals("WEAR7")) {
						System.out.println("[gloam] leap " + now + " " + player.getY());
					}
					if (act.equals("GEAR") && now == 0) {
						flopfleee.projectmagus.lore.Pages.give(player, 1, false);
					}
					if (act.startsWith("V_") && now == 0) {
						var her = flopfleee.projectmagus.gloam.Gloam.vayle();
						String what = act.substring(2);
						if (!what.equals("SIT")) {
							int phase = java.util.List.of("VOLLEY", "LEAP", "HUNT", "PLEAD", "FACE3", "GONE").contains(what) ? 3 : java.util.List.of("DREAMS", "THORNS", "WOLVES", "FACE2", "SNUFF").contains(what) ? 2 : 1;
							if (phase > 1) {
								her.skipTo(phase);
							}
							her.chase(player);
							her.begin(what.startsWith("FACE") ? flopfleee.projectmagus.entity.KindVayleEntity.Act.NONE : flopfleee.projectmagus.entity.KindVayleEntity.Act.valueOf(what));
						}
						if (what.equals("SNUFF") || what.equals("WOKEN")) {
							flopfleee.projectmagus.gloam.GloamBlocks.Lantern.light(player.level(), flopfleee.projectmagus.gloam.GloamLand.lantern(0));
							her.snapTo(flopfleee.projectmagus.gloam.GloamLand.lantern(0).getX() - 4, 68, flopfleee.projectmagus.gloam.GloamLand.lantern(0).getZ() - 3, 0, 0);
						}
					}
				});
				if (act.equals("WEAR7") && (tick == 2 || tick == 9)) {
					context.getInput().holdKey(options -> options.keyJump);
				}
				if (act.equals("WEAR7") && (tick == 5 || tick == 11)) {
					context.getInput().releaseKey(options -> options.keyJump);
				}
				if (act.equals("WEAR2") && hud && tick == 2) {
					context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.GearScreen()));
				}
				if (act.equals("GEAR") && tick == 2) {
					context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.GearScreen()));
				}
				if (act.equals("LOOM") && hud && tick % 16 == 10) {
					context.getInput().pressKey(options -> options.keyUse);
				}
				if (tick % step == 0) {
					frame = film("kiln/" + when, frame, perTick);
				}
				context.waitTick();
			}
		}
	}

	private void heaven(TestSingleplayerContext world) {
		resize();
		if (!Boolean.getBoolean("magus.hud")) {
			context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		}
		var server = world.getServer();
		server.runCommand("time set 23600");
		meadow(world);
		server.runCommand("gamerule minecraft:natural_health_regeneration false");
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 0.5 -60 7.5 0 0");
		on(world, player -> {
			for (var vow : List.of(flopfleee.projectmagus.magic.Vow.HONOUR, flopfleee.projectmagus.magic.Vow.MERCY, flopfleee.projectmagus.magic.Vow.COURAGE)) {
				flopfleee.projectmagus.magic.Grace.swear(player, vow);
			}
			flopfleee.projectmagus.magic.Grace.set(player, flopfleee.projectmagus.magic.Grace.of(player).at(100));
			flopfleee.projectmagus.magic.School.set(player, flopfleee.projectmagus.magic.School.CINDER, true);
		});
		context.waitTicks(30);
		String around = System.getProperty("magus.camera", "");
		boolean eyes = Boolean.getBoolean("magus.eyes");
		for (String when : System.getProperty("magus.when", "rise,arrive,sky,sweep,combo,thrust,bash,guard,spears,kneel,mirror,unfold,dive,pass,feathers,day,verdict,edge,yield,give,home").split(",")) {
			String view = !around.isEmpty() ? around : switch (when) {
				case "rise" -> "-5 -57 13|-140 -14";
				case "arrive" -> "4 103.4 24|170 -6";
				case "sky" -> "-20 104 20|-135 -12";
				case "down" -> "-30 124 30|-135 34";
				case "mirror" -> "-10 104 9|-132 8";
				case "dive", "spears", "feathers" -> "-11 106.5 11|-135 18";
				case "pass" -> "-15 107 15|-135 14";
				case "day" -> "-15 109 15|-135 26";
				case "verdict", "edge" -> "-18 114 18|-135 30";
				case "yield", "give" -> "-5.5 102.6 1.6|-118 9";
				case "unfold" -> "-7 102 8|-140 -8";
				case "home" -> "-3 -58.2 11.4|-139 4";
				default -> "-7.5 103.2 1|-98 10";
			};
			int length = switch (when) {
				case "rise" -> 100;
				case "sky", "down" -> 12;
				case "mirror" -> 150;
				case "verdict" -> 150;
				case "day" -> 110;
				case "edge" -> 60;
				case "unfold" -> 96;
				case "dive", "pass", "spears", "give", "combo" -> 88;
				case "home" -> 80;
				default -> 62;
			};
			if (when.equals("rise") || flopfleee.projectmagus.hell.PrivateLevel.is(context.computeOnClient(m -> m.level)) == false && !when.equals("home")) {
				on(world, player -> flopfleee.projectmagus.heaven.Heaven.ascend(player));
				if (!when.equals("rise")) {
					for (int i = 0; i < 400 && context.computeOnClient(m -> m.player == null || !flopfleee.projectmagus.hell.PrivateLevel.is(m.level)); i++) {
						context.waitTick();
					}
					context.waitTicks(14);
					on(world, player -> flopfleee.projectmagus.heaven.Heaven.of(player).michael().obedient = true);
				}
			}
			on(world, player -> {
				player.setHealth(player.getMaxHealth());
				var heaven = flopfleee.projectmagus.heaven.Heaven.of(player);
				var michael = heaven == null ? null : heaven.michael();
				if (michael == null || List.of("arrive", "sky", "down", "home").contains(when)) {
					return;
				}
				Vec3 c = flopfleee.projectmagus.heaven.SilverCity.CENTRE;
				boolean late = List.of("dive", "pass", "feathers", "day", "verdict", "edge", "yield", "give").contains(when) || Boolean.getBoolean("magus.winged");
				if (late && michael.phase() != 3) {
					michael.skipTo(3);
				}
				if (!when.equals("give")) {
					double far = switch (when) {
						case "thrust" -> 9;
						case "guard", "sweep", "combo", "bash", "kneel" -> 3.6;
						case "yield" -> 3;
						default -> 7;
					};
					player.teleportTo(heaven.level(), c.x, c.y, c.z + (far > 5 ? 4 : 1.8), java.util.Set.of(), 180, 0, true);
					michael.setPos(c.add(0, 0, (far > 5 ? 4 : 1.8) - far));
				}
				switch (when) {
					case "edge" -> michael.setHealth(michael.getMaxHealth() * 0.2F);
					case "give" -> {
					}
					default -> michael.begin(flopfleee.projectmagus.entity.MichaelEntity.Act.valueOf(when.toUpperCase(Locale.ROOT)));
				}
			});
			context.runOnClient(minecraft -> {
				flopfleee.projectmagus.client.fx.DuelCamera.devView = eyes ? null : view(view);
				minecraft.options.setCameraType(eyes ? net.minecraft.client.CameraType.FIRST_PERSON : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			if (when.equals("home")) {
				for (int i = 0; i < 300 && context.computeOnClient(m -> m.player == null || flopfleee.projectmagus.hell.PrivateLevel.is(m.level)); i++) {
					context.waitTick();
				}
			}
			int frame = 0;
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				on(world, player -> {
					var heaven = flopfleee.projectmagus.heaven.Heaven.of(player);
					var michael = heaven == null ? null : heaven.michael();
					if (michael == null) {
						return;
					}
					player.setHealth(player.getMaxHealth());
					Vec3 to = michael.refuge(player);
					if (to != null && now % 2 == 0) {
						Vec3 step = to.subtract(player.position()).multiply(1, 0, 1);
						SpellEngine.impulse(player, step.normalize().scale(Math.min(0.42, step.length())).add(0, player.onGround() ? 0 : player.getDeltaMovement().y, 0));
					}
					if (when.equals("guard") && now == 22) {
						michael.hurtServer(heaven.level(), heaven.level().damageSources().playerAttack(player), 5);
					}
					if (when.equals("give")) {
						player.setShiftKeyDown(now < 40);
					}
					if (when.equals("mirror") && now == 132 && michael.reflection() != null) {
						michael.reflection().body().hurtServer(heaven.level(), heaven.level().damageSources().genericKill(), 500);
					}
				});
				if (tick % step == 0) {
					frame = film("heaven/" + when, frame, perTick);
				}
				context.waitTick();
			}
		}
		context.waitTicks(20);
		System.out.println("HEAVEN left open: " + flopfleee.projectmagus.heaven.Heaven.open());
	}

	private void hell(TestSingleplayerContext world) {
		resize();
		if (!Boolean.getBoolean("magus.hud")) {
			context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		}
		var server = world.getServer();
		server.runCommand("time set 13600");
		meadow(world);
		server.runCommand("gamerule minecraft:natural_health_regeneration false");
		server.runCommand("gamemode survival @a");
		server.runCommand("tp @a 0.5 -60 7.5 0 0");
		on(world, player -> {
			var damned = flopfleee.projectmagus.magic.Damnation.NONE;
			for (String pact : System.getProperty("magus.pacts", "blood,second_shadow").split(",")) {
				for (var each : flopfleee.projectmagus.magic.Pact.ALL) {
					damned = each.id().equals(pact) ? damned.swear(each) : damned;
				}
			}
			flopfleee.projectmagus.magic.Damnation.set(player, damned.stained(92));
			flopfleee.projectmagus.magic.School.set(player, flopfleee.projectmagus.magic.School.CINDER, true);
		});
		context.waitTicks(30);
		boolean eyes = Boolean.getBoolean("magus.eyes");
		String around = System.getProperty("magus.camera", "");
		for (String when : System.getProperty("magus.when", "omen,drag,arrive,hooks,pyre,brimstone,hurl,totems,rise,cleave,guillotine,reel,whirl,feed,break,tear,held,ripped,home").split(",")) {
			String view = !around.isEmpty() ? around : switch (when) {
				case "omen" -> "-3.4 -57.9 11.5|-140 16";
				case "drag", "fought" -> "-4.6 -57.6 11.6|-128 12";
				case "arrive" -> "3.6 66.6 22|172 -4";
				case "sky" -> "14 66 20|150 -48";
				case "throne" -> "-4.5 72 -14|-156 8";
				case "hooks", "brimstone", "hurl" -> "-9 69 20|-152 12";
				case "pyre" -> "-13 73 17|-146 20";
				case "totems" -> "5 68.5 4|-45 8";
				case "rise" -> "-9 67 10|-147 2";
				case "feed" -> "0.5 74 20|180 24";
				case "break" -> "-17 78 21|-142 28";
				case "tear" -> "-10 73 12|-140 22";
				case "held", "ripped" -> "-6.4 66.4 4.8|-122 3";
				case "home" -> "-3 -58.2 11.4|-139 4";
				default -> "-9 67.6 5.6|-106 9";
			};
			int length = switch (when) {
				case "drag" -> 104;
				case "fought" -> 124;
				case "sky" -> 30;
				case "arrive" -> 70;
				case "throne" -> 20;
				case "pyre", "rise" -> 84;
				case "brimstone", "break" -> 96;
				case "feed" -> 90;
				case "tear" -> 110;
				case "held" -> 46;
				case "ripped" -> 88;
				case "totems" -> 120;
				case "home" -> 70;
				default -> 72;
			};
			if (when.equals("arrive")) {
				on(world, player -> flopfleee.projectmagus.hell.Hell.claim(player)); // unless it already has
				for (int i = 0; i < 160 && context.computeOnClient(m -> m.player == null || !flopfleee.projectmagus.hell.PrivateLevel.is(m.level)); i++) {
					context.waitTick();
				}
				context.waitTicks(12);
				on(world, player -> flopfleee.projectmagus.hell.Hell.of(player).duke().obedient = true);
			}
			on(world, player -> {
				player.setHealth(player.getMaxHealth());
				var hell = flopfleee.projectmagus.hell.Hell.of(player);
				var duke = hell == null ? null : hell.duke();
				Vec3 c = flopfleee.projectmagus.hell.HellArena.CENTRE;
				if (when.equals("drag") || when.equals("fought")) {
					flopfleee.projectmagus.hell.Hell.claim(player);
				}
				if (duke == null || when.equals("arrive")) {
					return;
				}
				SpellEngine.renew(player);
				if (duke.phase() == 1 && !List.of("throne", "sky", "hooks", "pyre", "brimstone", "hurl", "totems").contains(when)) {
					duke.totems().forEach(totem -> totem.hurtServer(hell.level(), hell.level().damageSources().genericKill(), 1));
					if (!when.equals("rise")) {
						duke.setPos(c.add(0, 0, -6));
					}
				}
				if (duke.phase() == 2 && List.of("break", "tear", "held", "ripped").contains(when)) {
					duke.setHealth(duke.getMaxHealth() * 0.41F);
					duke.hurtServer(hell.level(), hell.level().damageSources().playerAttack(player), 60);
				}
				Vec3 at = switch (when) {
					case "hooks", "pyre", "brimstone", "hurl" -> c.add(0, 0, 11);
					case "totems" -> flopfleee.projectmagus.hell.HellArena.TOTEMS[0].add(-6, 0, -6);
					case "rise" -> c.add(0, 0, 6);
					case "cleave" -> c.add(0, 0, -1.5);
					case "held", "ripped" -> c.add(0, 0, -2.6);
					default -> c.add(0, 0, 2);
				};
				player.teleportTo(hell.level(), at.x, at.y, at.z, java.util.Set.of(), when.equals("totems") ? -45 : 180, 0, true);
				if (List.of("cleave", "guillotine", "reel", "whirl", "feed", "break", "tear", "held", "ripped").contains(when)) {
					duke.setPos(c.add(0, 0, -6));
				}
				switch (when) {
					case "arrive", "sky", "throne", "rise", "totems", "break", "home", "omen" -> {
					}
					default -> duke.begin(flopfleee.projectmagus.entity.ArchDukeEntity.Act.valueOf(when.toUpperCase(Locale.ROOT)));
				}
			});
			if (when.equals("home")) {
				for (int i = 0; i < 200 && context.computeOnClient(m -> m.player == null || flopfleee.projectmagus.hell.PrivateLevel.is(m.level)); i++) {
					context.waitTick();
				}
			}
			context.runOnClient(minecraft -> {
				flopfleee.projectmagus.client.fx.DuelCamera.devView = eyes ? null : view(view);
				minecraft.options.setCameraType(eyes ? net.minecraft.client.CameraType.FIRST_PERSON : net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			int frame = 0;
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				on(world, player -> {
					var hell = flopfleee.projectmagus.hell.Hell.of(player);
					var duke = hell == null ? null : hell.duke();
					if (when.equals("omen") && now % 16 == 2) {
						double a = now * 0.3;
						Vec3 at = player.position().add(Math.cos(a) * 1.8, 0, Math.sin(a) * 1.8);
						MagusNetworking.effect(player.level(), flopfleee.projectmagus.net.FxKind.HELL, player, at, player.position().subtract(at), 10);
					}
					if (when.equals("fought") && hell != null && now > 34 && now < 80 && now % 5 == 0) {
						hell.kick(player);
					}
					if (duke == null) {
						return;
					}
					player.setHealth(player.getMaxHealth());
					Vec3 to = duke.refuge(player);
					if (to != null && now % 2 == 0) {
						Vec3 step = to.subtract(player.position()).multiply(1, 0, 1);
						SpellEngine.impulse(player, step.normalize().scale(Math.min(0.42, step.length())).add(0, player.onGround() ? 0 : player.getDeltaMovement().y, 0));
					}
					if (when.equals("totems") && now % 24 == 6) {
						SpellEngine.state(player).clearCooldowns();
						SpellEngine.state(player).mana = 100;
						SpellEngine.tryCast(player, now < 50 ? Spell.SUNSPEAR : Spell.SPECTRAL_BLADES, Vec3.ZERO);
						duke.totems().get(0).hurtServer(hell.level(), hell.level().damageSources().playerAttack(player), 11);
					}
					if (when.equals("feed") && now == 62) {
						duke.totems().stream().filter(t -> t.state() == flopfleee.projectmagus.entity.SoulTotemEntity.State.SHACKLED).forEach(t -> t.hurtServer(hell.level(), hell.level().damageSources().playerAttack(player), 40));
					}
					if (when.equals("tear") && duke.body() != null && now > 84) {
						Vec3 body = duke.body().position();
						player.teleportTo(body.x, body.y, body.z);
					}
				});
				if (tick % step == 0) {
					frame = film("hell/" + when, frame, perTick);
				}
				context.waitTick();
			}
			if (when.equals("ripped")) {
				on(world, player -> System.out.println("HELL after ripping " + flopfleee.projectmagus.hell.Hell.of(player).stage()));
			}
		}
		context.waitTicks(20);
		System.out.println("HELL left open: " + flopfleee.projectmagus.hell.Hell.open());
	}

	/** Leaves the game in the middle of it, comes back, and checks that it is waiting for them and that nothing was left in the save. */
	private void hellQuit() {
		net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;
		Path[] folder = new Path[1];
		java.util.function.Consumer<String> say = text -> System.out.println("QUIT " + text);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			meadow(world);
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("tp @a 0.5 -60 7.5 0 0");
			context.waitTicks(10);
			on(world, player -> {
				flopfleee.projectmagus.magic.Damnation.set(player, flopfleee.projectmagus.magic.Damnation.NONE.swear(flopfleee.projectmagus.magic.Pact.BLOOD).stained(99));
				flopfleee.projectmagus.hell.Hell.claim(player);
			});
			context.waitTicks(150);
			on(world, player -> {
				var hell = flopfleee.projectmagus.hell.Hell.of(player);
				say.accept("before leaving: " + player.level().dimension().identifier() + " " + hell.stage());
				folder[0] = ((flopfleee.projectmagus.mixin.MinecraftServerAccessor) player.level().getServer()).projectmagus$storage().getDimensionPath(player.level().dimension()).getParent();
				player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
			});
		}
		say.accept("save has a hell folder after leaving: " + Files.exists(folder[0]) + " " + folder[0]);
		try (TestSingleplayerContext world = save.open()) {
			context.waitTicks(5);
			on(world, player -> say.accept("after coming back: " + player.level().dimension().identifier() + " at " + player.position() + ", " + (flopfleee.projectmagus.hell.Hell.of(player) == null ? "nothing waiting" : flopfleee.projectmagus.hell.Hell.of(player).stage().toString())));
			context.waitTicks(140);
			on(world, player -> {
				say.accept("and then: " + player.level().dimension().identifier() + " " + flopfleee.projectmagus.hell.Hell.of(player).stage() + ", diamonds " + player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND));
				player.setInvulnerableTime(0);
				player.hurtServer(player.level(), player.level().damageSources().genericKill(), 1000);
			});
			context.waitTicks(110);
			on(world, player -> say.accept("having died there: " + player.level().dimension().identifier() + " at " + player.position() + " alive " + player.isAlive() + ", hearts " + player.getMaxHealth() / 2 + ", corruption " + flopfleee.projectmagus.magic.Damnation.of(player).corruption() + ", diamonds " + player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) + ", hells " + flopfleee.projectmagus.hell.Hell.open()));
			context.waitTicks(200);
			on(world, player -> say.accept("later, hells " + flopfleee.projectmagus.hell.Hell.open() + ", folder " + Files.exists(folder[0])));
		}
	}

	private void dark(TestSingleplayerContext world) {
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		var server = world.getServer();
		server.runCommand("time set " + System.getProperty("magus.time", "12600"));
		String around = System.getProperty("magus.camera", "");
		for (String when : System.getProperty("magus.when", "bodies,ritual,beam,flay,blood_puppet,black_mass,devour,last_rites,shadow").split(",")) {
			meadow(world);
			Spell cast = Spell.byId(when);
			java.util.UUID[] ids = new java.util.UUID[2];
			boolean ritual = when.equals("ritual");
			boolean pair = !ritual && !when.equals("bodies");
			on(world, player -> {
				var level = (net.minecraft.server.level.ServerLevel) player.level();
				String[] skins = {"ember_adept", "bone_warden", "ember_adept", "ember_adept"};
				if (when.equals("bodies")) {
					for (int i = 0; i < 4; i++) {
						var mage = DuelManager.spawnMage(level, new Vec3(-2.6 + i * 2, -60, 8.6), 180, skins[i], Component.literal(""));
						flopfleee.projectmagus.magic.Damnation.set(mage, flopfleee.projectmagus.magic.Damnation.NONE.stained(new float[] {90, 60, 30, 0}[i]));
					}
				}
				if (pair) {
					for (int i = 0; i < 2; i++) {
						var mage = DuelManager.spawnMage(level, new Vec3(0.5, -60, i == 0 ? 4 : cast == Spell.FLAY ? 8 : 10), i == 0 ? 0 : 180, i == 0 ? "ember_adept" : "bone_warden", Component.literal(i == 0 ? "Vesper" : "Morwen"));
						mage.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);
						mage.setHealth(60);
						SpellEngine.state(mage).freeCasting = true;
						ids[i] = mage.getUUID();
					}
					var a = (net.minecraft.world.entity.LivingEntity) level.getEntity(ids[0]);
					var b = (net.minecraft.world.entity.LivingEntity) level.getEntity(ids[1]);
					SpellEngine.state(a).forcedTarget = b;
					SpellEngine.state(b).forcedTarget = a;
					SpellEngine.state(a).onlyHarms = b;
					SpellEngine.state(b).onlyHarms = a;
					var damned = flopfleee.projectmagus.magic.Damnation.NONE.stained(80);
					if (when.equals("beam")) {
						for (var sin : flopfleee.projectmagus.magic.Sin.ALL.subList(0, 4)) {
							damned = damned.commit(sin);
						}
						level.setBlockAndUpdate(new net.minecraft.core.BlockPos(1, -60, 5), net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState());
					}
					flopfleee.projectmagus.magic.Damnation.set(a, damned);
					SpellEngine.state(b).lastCast = Spell.STARFALL;
				}
				if (ritual) {
					Spellbook.set(player, Spellbook.of(player).learn(Spell.BLINK));
					candles(level, new net.minecraft.core.BlockPos(0, -60, 7));
				}
			});
			server.runCommand(ritual ? "gamemode creative @a" : "gamemode spectator @a");
			server.runCommand(ritual ? "tp @a 0.5 -60 7.5 0 0" : "tp @a -9 -56 7 -90 10");
			context.waitTicks(25);
			if (ritual) {
				on(world, player -> {
					var level = (net.minecraft.server.level.ServerLevel) player.level();
					var circle = new flopfleee.projectmagus.ritual.BloodCircleEntity(level, player, new net.minecraft.core.BlockPos(0, -60, 7));
					level.addFreshEntity(circle);
				});
			}
			String far = !around.isEmpty() ? around : switch (when) {
				case "bodies" -> "0.4 -58.3 4.4|0 4";
				case "ritual" -> "-5.5 -58.4 0|-41 -3";
				case "flay" -> "-6 -57.6 5.6|-82 9";
				case "devour" -> "-4.2 -57.8 7|-122 8";
				case "beam" -> "-6.5 -56.8 0.5|-48 12";
				default -> "-7.6 -57.2 5.5|-76 11";
			};
			context.runOnClient(minecraft -> {
				flopfleee.projectmagus.client.fx.DuelCamera.devView = view(far);
				minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			int frame = 0;
			int length = switch (when) {
				case "bodies" -> 50;
				case "ritual" -> 345;
				case "beam" -> 125;
				case "black_mass" -> 190;
				case "flay", "devour" -> 105;
				default -> 85;
			};
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				on(world, player -> {
					var level = (net.minecraft.server.level.ServerLevel) player.level();
					if (ritual && now == 16) {
						level.getEntitiesOfClass(flopfleee.projectmagus.ritual.BloodCircleEntity.class, player.getBoundingBox().inflate(5)).forEach(c -> System.out.println("DARK ritual " + c.begin(player, flopfleee.projectmagus.ritual.Rite.HOLLOW_HEART)));
					}
					if (!pair || !(level.getEntity(ids[0]) instanceof net.minecraft.world.entity.LivingEntity a) || !(level.getEntity(ids[1]) instanceof net.minecraft.world.entity.LivingEntity b)) {
						return;
					}
					SpellEngine.state(a).clearCooldowns();
					SpellEngine.state(b).clearCooldowns();
					Spell mine = now == 4 && !when.equals("devour") ? when.equals("beam") ? Spell.FIRE_EATER : cast : null;
					Spell theirs = null;
					switch (when) {
						case "flay" -> mine = now == 34 ? Spell.SUNSPEAR : now == 58 ? Spell.SPECTRAL_BLADES : mine;
						case "devour" -> {
							theirs = now == 4 ? Spell.SUNSPEAR : null;
							mine = now == 10 || now == 48 ? Spell.DEVOUR : null;
						}
						case "black_mass" -> {
							if (now == 46 || now == 54 || now == 62) {
								var pig = net.minecraft.world.entity.EntityTypes.PIG.spawn(level, new net.minecraft.core.BlockPos(now == 46 ? -1 : now == 54 ? 2 : 1, -60, now == 54 ? 12 : 8), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
								pig.hurtServer(level, level.damageSources().magic(), 100);
							}
						}
						case "shadow" -> {
							if (now == 10 || now == 48) {
								mine = Spell.SUNSPEAR;
								flopfleee.projectmagus.magic.Shades.copy(SpellEngine.state(a), Spell.SUNSPEAR, now == 48);
							}
						}
						default -> {
						}
					}
					if (flopfleee.projectmagus.magic.Shades.isOne(a)) {
						return;
					}
					if (mine != null && !SpellEngine.tryCast(a, mine, Vec3.ZERO)) {
						System.out.println("DARK could not cast " + mine);
					}
					if (theirs != null) {
						SpellEngine.tryCast(b, theirs, Vec3.ZERO);
					}
				});
				if (tick % step == 0) {
					frame = film("dark/" + when, frame, perTick);
				}
				context.waitTick();
			}
		}
		context.runOnClient(minecraft -> flopfleee.projectmagus.client.fx.DuelCamera.devView = null);
	}

	/** Dev feature: the damned page, the circle's offers, and what an open eye sees. */
	private void darkUi(TestSingleplayerContext world) {
		resize();
		var server = world.getServer();
		meadow(world);
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		server.runCommand("clear @a");
		server.runCommand("time set 12600");
		server.runCommand("tp @a 0.5 -60 0.5 0 5");
		context.waitTicks(140);
		on(world, player -> {
			player.setExperienceLevels(12);
			var level = (net.minecraft.server.level.ServerLevel) player.level();
			candles(level, new net.minecraft.core.BlockPos(0, -60, 3));
			var circle = new flopfleee.projectmagus.ritual.BloodCircleEntity(level, player, new net.minecraft.core.BlockPos(0, -60, 3));
			level.addFreshEntity(circle);
			circle.consult(player);
		});
		context.waitTicks(4);
		shot("darkui", "rites", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		server.runCommand("execute as @p run magus dark pact blood");
		server.runCommand("execute as @p run magus dark pact open_eye");
		server.runCommand("execute as @p run magus dark shards 9");
		on(world, player -> {
			for (var sin : List.of(flopfleee.projectmagus.magic.Sin.LONG_BURN, flopfleee.projectmagus.magic.Sin.FAR_BURN, flopfleee.projectmagus.magic.Sin.SPITE)) {
				flopfleee.projectmagus.magic.Damnation.spend(player, sin);
			}
		});
		context.waitTicks(4);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.SinScreen()));
		context.waitTicks(3);
		shot("darkui", "sins", 0);
		context.runOnClient(minecraft -> GrimoireScreen.show(Spell.FLAY, false));
		context.waitTicks(3);
		shot("darkui", "book", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		on(world, player -> {
			Spellbook book = Spellbook.of(player).corrupt(Spell.DEVOUR);
			Spellbook.set(player, book.bind(0, Spell.DEVOUR));
			SpellEngine.state(player).devoured = Spell.SUNSPEAR;
			SpellEngine.state(player).dirty = true;
			var foe = DuelManager.spawnMage((net.minecraft.server.level.ServerLevel) player.level(), new Vec3(0.5, -60, 9), 180, "ember_adept", Component.literal("Morwen"));
			SpellEngine.state(foe).forcedTarget = player;
			SpellEngine.tryCast(foe, Spell.VOID_STAR, Vec3.ZERO);
		});
		context.waitTicks(9);
		shot("darkui", "gaze", 0);
	}

	/** Dev feature: the four sets of robes, and each ultimate used by one mage on another. */
	private void school(TestSingleplayerContext world) {
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		var server = world.getServer();
		server.runCommand("time set " + System.getProperty("magus.time", "12600"));
		String around = System.getProperty("magus.camera", "");
		for (String when : System.getProperty("magus.when", "robes,living_flame,lights_out,stolen_hour,full_deck").split(",")) {
			meadow(world);
			Spell cast = Spell.byId(when);
			var ranks = flopfleee.projectmagus.magic.School.ALL;
			java.util.UUID[] ids = new java.util.UUID[2];
			on(world, player -> {
				var level = (net.minecraft.server.level.ServerLevel) player.level();
				String[] skins = {"ember_adept", "bone_warden", "ember_adept", "bone_warden"};
				if (cast == null) {
					for (int i = 0; i < 4; i++) {
						var mage = DuelManager.spawnMage(level, new Vec3(-3 + i * 2.2, -60, 8), 180, skins[i], Component.literal(ranks[i].title().getString()));
						flopfleee.projectmagus.magic.School.set(mage, ranks[i], true);
					}
					return;
				}
				for (int i = 0; i < 2; i++) {
					var mage = DuelManager.spawnMage(level, new Vec3(0.5, -60, i == 0 ? 4 : 11), i == 0 ? 0 : 180, skins[i], Component.literal(i == 0 ? "Vesper" : "Morwen"));
					mage.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
					mage.setHealth(100);
					SpellEngine.state(mage).freeCasting = true;
					ids[i] = mage.getUUID();
				}
				for (var school : ranks) {
					if (school.ultimate == cast) {
						flopfleee.projectmagus.magic.School.set(level.getEntity(ids[0]), school, true);
					}
				}
				for (int i = 0; i < 2; i++) {
					SpellEngine.state((net.minecraft.world.entity.LivingEntity) level.getEntity(ids[i])).forcedTarget = (net.minecraft.world.entity.LivingEntity) level.getEntity(ids[1 - i]);
					SpellEngine.state((net.minecraft.world.entity.LivingEntity) level.getEntity(ids[i])).onlyHarms = (net.minecraft.world.entity.LivingEntity) level.getEntity(ids[1 - i]);
				}
			});
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a -9 -56 7 -90 10");
			context.waitTicks(25);
			String far = !around.isEmpty() ? around : cast == null ? "0.4 -58.2 3.2|0 7" : cast == Spell.LIGHTS_OUT ? "-22 -52 7.5|-90 20" : "-7.6 -57.6 5.5|-72 9";
			context.runOnClient(minecraft -> {
				flopfleee.projectmagus.client.fx.DuelCamera.devView = view(far);
				minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			int frame = 0;
			int length = cast == null ? 80 : cast == Spell.STOLEN_HOUR ? 125 : 150;
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				if (cast == null && tick == 40 && around.isEmpty()) {
					context.runOnClient(minecraft -> flopfleee.projectmagus.client.fx.DuelCamera.devView = view("0.4 -58.2 12.8|180 7"));
				}
				if (cast == Spell.LIGHTS_OUT && tick == 40 && around.isEmpty()) {
					context.runOnClient(minecraft -> flopfleee.projectmagus.client.fx.DuelCamera.devView = view("-6 -57.8 7|-80 12"));
				}
				on(world, player -> {
					if (cast == null) {
						return;
					}
					var level = (net.minecraft.server.level.ServerLevel) player.level();
					if (!(level.getEntity(ids[0]) instanceof net.minecraft.world.entity.LivingEntity a) || !(level.getEntity(ids[1]) instanceof net.minecraft.world.entity.LivingEntity b)) {
						return;
					}
					SpellEngine.state(a).clearCooldowns();
					SpellEngine.state(b).clearCooldowns();
					Spell mine = null;
					Spell theirs = null;
					if (now == 4) {
						mine = cast;
					}
					switch (cast) {
						case LIVING_FLAME -> {
							mine = now == 34 ? Spell.EMBER_LASH : now == 58 ? Spell.METEOR_DIVE : mine;
							if (now == 112) {
								a.hurtServer(level, level.damageSources().magic(), 900);
							}
						}
						case LIGHTS_OUT -> {
							mine = now == 58 ? Spell.RIFT_STRIKE : now == 92 ? Spell.REAPERS_CRESCENT : mine;
							theirs = now == 122 ? Spell.DAWNFLARE : null;
						}
						case STOLEN_HOUR -> {
							mine = now == 36 ? Spell.SPECTRAL_BLADES : now == 56 ? Spell.EMERALD_FIST : now == 80 ? Spell.SUNSPEAR : mine;
							theirs = now == 20 ? Spell.SOUL_SWARM : null;
						}
						default -> mine = now == 34 ? Spell.GALE_BURST : now == 60 ? Spell.EMBER_LASH : now == 86 ? Spell.SPECTRAL_BLADES : mine;
					}
					if (mine != null && !SpellEngine.tryCast(a, mine, Vec3.ZERO)) {
						System.out.println("SCHOOL could not cast " + mine);
					}
					if (theirs != null) {
						SpellEngine.tryCast(b, theirs, Vec3.ZERO);
					}
					if (now == 148 || now == 124) {
						System.out.println("SCHOOL " + cast + " " + a.getHealth() + " " + b.getHealth());
					}
				});
				if (tick % step == 0) {
					frame = film("school/" + when, frame, perTick);
				}
				context.waitTick();
			}
		}
		context.runOnClient(minecraft -> flopfleee.projectmagus.client.fx.DuelCamera.devView = null);
	}

	/** Dev feature: the grimoire's school page, and the emblem and announcement through a player's eyes. */
	private static void white(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos middle) {
		for (int[] at : flopfleee.projectmagus.ritual.DawnCircleEntity.POINTS) {
			level.setBlockAndUpdate(middle.offset(at[0], 0, at[1]), net.minecraft.world.level.block.Blocks.DYED_CANDLE.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		}
	}

	/** Dev feature: the spells of light, the circle, a vow breaking, and somebody being pulled back from hell. */
	private void light(TestSingleplayerContext world) {
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		var server = world.getServer();
		server.runCommand("time set " + System.getProperty("magus.time", "23600"));
		String around = System.getProperty("magus.camera", "");
		for (String when : System.getProperty("magus.when", "circle,halos,lance_of_dawn,hand_of_grace,stand_fast,silent_prayer,open_hands,archangels_sword,mercy,break,rescue").split(",")) {
			meadow(world);
			Spell cast = Spell.byId(when);
			java.util.UUID[] ids = new java.util.UUID[2];
			boolean circle = when.equals("circle");
			boolean rescue = when.equals("rescue");
			boolean pair = !circle && !when.equals("halos");
			on(world, player -> {
				var level = (net.minecraft.server.level.ServerLevel) player.level();
				flopfleee.projectmagus.magic.Damnation.set(player, flopfleee.projectmagus.magic.Damnation.NONE);
				flopfleee.projectmagus.magic.Grace.set(player, flopfleee.projectmagus.magic.Grace.NONE);
				Spellbook.set(player, Spellbook.of(player).learn(Spell.BLINK));
				var vows = java.util.List.of("honour", "mercy");
				if (when.equals("halos")) {
					for (int i = 0; i < 4; i++) {
						var mage = DuelManager.spawnMage(level, new Vec3(-2.6 + i * 2, -60, 8.6), i == 3 ? 130 : 180, i % 2 == 0 ? "ember_adept" : "storm_caller", Component.literal(""));
						flopfleee.projectmagus.magic.Grace.set(mage, new flopfleee.projectmagus.magic.Grace(vows, java.util.List.of(), new float[] {52, 98, 60, 60}[i], i >= 2));
					}
				}
				if (pair) {
					for (int i = 0; i < (rescue ? 1 : 2); i++) {
						double apart = cast == Spell.LANCE_OF_DAWN || cast == Spell.ARCHANGELS_SWORD ? 9.5 : when.equals("mercy") || when.equals("break") ? 7 : 13;
						var mage = DuelManager.spawnMage(level, new Vec3(0.5, -60, i == 0 ? 4 : apart), i == 0 ? 0 : 180, i == 0 ? "storm_caller" : "bone_warden", Component.literal(i == 0 ? "Vesper" : "Morwen"));
						mage.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);
						mage.setHealth(i == 1 && when.equals("mercy") ? 17 : 60);
						SpellEngine.state(mage).freeCasting = true;
						ids[i] = mage.getUUID();
					}
					var a = (net.minecraft.world.entity.LivingEntity) level.getEntity(ids[0]);
					flopfleee.projectmagus.magic.Grace.set(a, new flopfleee.projectmagus.magic.Grace(vows, java.util.List.of(), 80, cast == Spell.ARCHANGELS_SWORD));
					if (!rescue) {
						var b = (net.minecraft.world.entity.LivingEntity) level.getEntity(ids[1]);
						SpellEngine.state(a).forcedTarget = b;
						SpellEngine.state(b).forcedTarget = a;
						SpellEngine.state(a).onlyHarms = b;
						SpellEngine.state(b).onlyHarms = a;
						if (when.equals("break")) {
							b.setYRot(0);
							b.setYHeadRot(0);
							b.setYBodyRot(0);
						}
					}
				}
				if (circle) {
					white(level, new net.minecraft.core.BlockPos(0, -60, 7));
				}
			});
			server.runCommand(circle ? "gamemode creative @a" : rescue ? "gamemode survival @a" : "gamemode spectator @a");
			server.runCommand(circle ? "tp @a 0.5 -60 7.5 0 0" : rescue ? "tp @a 0.5 -60 12 180 0" : "tp @a -9 -56 7 -90 10");
			context.waitTicks(25);
			String far = !around.isEmpty() ? around : switch (when) {
				case "halos" -> "0.4 -58.3 4.4|0 2";
				case "circle" -> "-5.8 -57.6 1.5|-45 6";
				case "stand_fast" -> "-6 -57.4 4|-88 8";
				case "mercy", "break" -> "-5 -57.8 4|-72 9";
				case "archangels_sword" -> "-8 -55 1|-58 22";
				case "rescue" -> "-6.4 -57.4 6|-62 10";
				default -> "-7.6 -57.2 7|-80 10";
			};
			context.runOnClient(minecraft -> {
				flopfleee.projectmagus.client.fx.DuelCamera.devView = view(far);
				minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			int length = circle ? 190 : rescue ? 90 : when.equals("halos") ? 20 : when.equals("break") ? 70 : cast == Spell.STAND_FAST ? 60 : 75;
			int frame = 0;
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				on(world, player -> {
					var level = (net.minecraft.server.level.ServerLevel) player.level();
					if (circle && now == 2) {
						level.addFreshEntity(new flopfleee.projectmagus.ritual.DawnCircleEntity(level, player, new net.minecraft.core.BlockPos(0, -60, 7)));
					}
					if (circle && now == 30) {
						level.getEntitiesOfClass(flopfleee.projectmagus.ritual.DawnCircleEntity.class, player.getBoundingBox().inflate(5)).forEach(c -> System.out.println("LIGHT circle " + c.begin(player, flopfleee.projectmagus.ritual.DawnRite.HONOUR)));
					}
					if (rescue && now == 1) {
						flopfleee.projectmagus.hell.Hell.claim(player);
					}
					if (!pair || !(level.getEntity(ids[0]) instanceof net.minecraft.world.entity.LivingEntity a)) {
						return;
					}
					var b = rescue ? player : (net.minecraft.world.entity.LivingEntity) level.getEntity(ids[1]);
					SpellEngine.state(a).clearCooldowns();
					if (cast != null && now == (cast == Spell.SILENT_PRAYER ? 36 : 4)) {
						System.out.println("LIGHT " + cast + " " + SpellEngine.tryCast(a, cast, Vec3.ZERO));
					}
					if (cast == Spell.SILENT_PRAYER && now == 1) {
						SpellEngine.tryCast(b, Spell.SOUL_SWARM, Vec3.ZERO);
					}
					if (rescue && now == 46) {
						System.out.println("LIGHT rescue " + SpellEngine.tryCast(a, Spell.HAND_OF_GRACE, Vec3.ZERO));
					}
					if (when.equals("mercy") && now == 4 || when.equals("break") && (now == 4 || now == 34)) {
						SpellEngine.tryCast(a, Spell.EMBER_LASH, Vec3.ZERO);
					}
				});
				if (tick % step == 0) {
					frame = film("light/" + when, frame, perTick);
				}
				context.waitTick();
			}
			context.runOnClient(minecraft -> flopfleee.projectmagus.client.fx.DuelCamera.devView = null);
		}
	}

	private void lightUi(TestSingleplayerContext world) {
		resize();
		var server = world.getServer();
		meadow(world);
		server.runCommand("time set 1000");
		server.runCommand("magus learn all @a");
		server.runCommand("tp @a 0.5 -60 0.5 0 5");
		context.waitTicks(140);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.DawnScreen(0)));
		context.waitTicks(3);
		shot("lightui", "asks", 0);
		on(world, player -> {
			flopfleee.projectmagus.magic.Grace.swear(player, flopfleee.projectmagus.magic.Vow.HONOUR);
			flopfleee.projectmagus.magic.Grace.swear(player, flopfleee.projectmagus.magic.Vow.SILENCE);
			flopfleee.projectmagus.magic.Grace.swear(player, flopfleee.projectmagus.magic.Vow.POVERTY);
			flopfleee.projectmagus.magic.Grace.earn(player, 72);
			flopfleee.projectmagus.magic.Grace.breaks(player, flopfleee.projectmagus.magic.Vow.SILENCE);
		});
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.VowScreen()));
		context.waitTicks(6);
		shot("lightui", "page", 0);
		context.runOnClient(minecraft -> GrimoireScreen.show(Spell.LANCE_OF_DAWN, false));
		context.waitTicks(3);
		shot("lightui", "book", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		context.waitTicks(3);
		shot("lightui", "hud", 0);
	}

	/** Dev feature: the leaderboard page, the board on a wall, and the robe trims. */
	private void ranks(TestSingleplayerContext world) {
		resize();
		var server = world.getServer();
		meadow(world);
		server.runCommand("time set 6000");
		server.runCommand("magus learn all @a");
		server.runCommand("fill -4 -60 9 5 -56 9 stone_bricks");
		server.runCommand("fill -5 -61 2 6 -61 9 polished_deepslate");
		server.runCommand("setblock 0 -58 8 projectmagus:duelling_board[facing=north]");
		String[] names = {"flopfleee", "Vesper", "Morwen", "Hallam", "Ashgrove", "Ottilie", "Brack", "Sable", "Wren", "Tamsin", "Corvin", "Pell", "Isolde", "Quill"};
		on(world, player -> {
			var ladder = flopfleee.projectmagus.duel.Ladder.of(player.level().getServer());
			for (int i = 1; i < names.length; i++) {
				ladder.set(java.util.UUID.nameUUIDFromBytes(names[i].getBytes()), names[i], 1668 - i * 57);
			}
			ladder.set(player.getUUID(), player.getGameProfile().name(), 1214);
			for (int i = 0; i < 3; i++) {
				ladder.record(player.getUUID(), player.getGameProfile().name(), java.util.UUID.nameUUIDFromBytes(names[4 + i].getBytes()), names[4 + i], 0);
			}
			ladder.show(player.level().getServer());
			var level = (net.minecraft.server.level.ServerLevel) player.level();
			for (int i = 0; i < 4; i++) {
				var mage = DuelManager.spawnMage(level, new Vec3(-2.8 + i * 2.2, -60, 20), i % 2 == 0 ? 180 : 0, "ember_adept", Component.literal(flopfleee.projectmagus.duel.Rank.ALL[i + 1].title().getString()));
				flopfleee.projectmagus.magic.School.set(mage, flopfleee.projectmagus.magic.School.ALL[i], true);
				flopfleee.projectmagus.duel.Standing.set(mage, new flopfleee.projectmagus.duel.Standing(flopfleee.projectmagus.duel.Rank.ALL[i + 1].from, 1));
			}
		});
		server.runCommand("tp @a 0.5 -60 4.5 0 -6");
		context.waitTicks(160);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		context.waitTicks(4);
		shot("ranks", "board", 0);
		server.runCommand("tp @a -2.5 -60 5.2 -35 -8");
		context.waitTicks(20);
		shot("ranks", "board_side", 0);
		context.runOnClient(minecraft -> flopfleee.projectmagus.client.hud.LadderScreen.receive(new flopfleee.projectmagus.net.MagusNetworking.LadderPage(java.util.List.of(), true)));
		context.waitTicks(10);
		shot("ranks", "page", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new GrimoireScreen()));
		context.waitTicks(4);
		shot("ranks", "book", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		server.runCommand("tp @a 0.5 -60 16 0 6");
		context.waitTicks(20);
		shot("ranks", "robes", 0);
		server.runCommand("tp @a 0.5 -60 24 180 6");
		context.waitTicks(20);
		shot("ranks", "robes_back", 0);
	}

	private void schoolUi(TestSingleplayerContext world) {
		resize();
		var server = world.getServer();
		meadow(world);
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		server.runCommand("clear @a");
		server.runCommand("time set 12600");
		server.runCommand("tp @a 0.5 -60 0.5 0 5");
		context.waitTicks(140);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.SchoolScreen()));
		context.waitTicks(3);
		shot("schoolui", "page_first", 0);
		server.runCommand("execute as @p run magus school shadow");
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.SchoolScreen()));
		context.waitTicks(3);
		shot("schoolui", "page_joined", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		on(world, player -> {
			SpellEngine.state(player).fervour = 62;
			SpellEngine.state(player).dirty = true;
			var foe = DuelManager.spawnMage((net.minecraft.server.level.ServerLevel) player.level(), new Vec3(0.5, -60, 8), 180, "ember_adept", Component.literal("Morwen"));
			flopfleee.projectmagus.magic.School.set(foe, flopfleee.projectmagus.magic.School.CINDER, true);
			SpellEngine.state(foe).forcedTarget = player;
			SpellEngine.state(foe).freeCasting = true;
		});
		context.waitTicks(8);
		shot("schoolui", "filling", 0);
		server.runCommand("execute as @p run magus school charge");
		context.waitTicks(5);
		shot("schoolui", "ready", 0);
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_Y);
		context.waitTicks(30);
		shot("schoolui", "dark_mine", 0);
		on(world, player -> {
			var level = (net.minecraft.server.level.ServerLevel) player.level();
			level.getEntities(flopfleee.projectmagus.entity.MagusEntities.ULTIMATE, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
			for (var e : level.getAllEntities()) {
				if (e instanceof Mannequin foe) {
					flopfleee.projectmagus.magic.School.set(foe, flopfleee.projectmagus.magic.School.SHADOW, true);
					SpellEngine.state(foe).clearCooldowns();
					System.out.println("SCHOOL ui " + SpellEngine.tryCast(foe, Spell.LIGHTS_OUT, Vec3.ZERO));
				}
			}
		});
		context.waitTicks(12);
		shot("schoolui", "threat", 0);
		context.waitTicks(11);
		shot("schoolui", "announced", 0);
		context.waitTicks(25);
		for (int i = 0; i < 6; i++) {
			shot("schoolui", "dark_theirs" + i, 0);
			context.waitTicks(3);
		}
	}

	private void clash(TestSingleplayerContext world) {
		resize();
		var server = world.getServer();
		boolean own = Boolean.getBoolean("magus.own");
		if (!own) {
			context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		}
		server.runCommand("time set " + System.getProperty("magus.time", "13200"));
		server.runCommand("gamerule minecraft:max_block_modifications 2000000");
		String[] at = System.getProperty("magus.camera", "-10.5 -57.2 8|-90 5").replace('|', ' ').split(" ");
		for (String when : System.getProperty("magus.when", "fire_eater:unmaking").split(",")) {
			Spell mine = Spell.byId(when.split(":")[0]);
			Spell theirs = Spell.byId(when.split(":")[1]);
			server.runCommand("gamemode survival @a");
			server.runCommand("effect clear @a");
			server.runCommand("effect give @a minecraft:instant_health 1 5");
			server.runCommand("kill @e[type=!player]");
			server.runCommand("fill -30 -64 -14 30 -62 40 dirt");
			server.runCommand("fill -30 -61 -14 30 -61 40 grass_block");
			server.runCommand("fill -30 -60 -14 30 -45 40 air");
			for (int[] tree : new int[][] {{14, 1}, {18, 9}, {13, 17}, {22, 14}, {20, 3}}) {
				server.runCommand("fill " + (tree[0] - 2) + " -56 " + (tree[1] - 2) + " " + (tree[0] + 2) + " -53 " + (tree[1] + 2) + " spruce_leaves[persistent=true]");
				server.runCommand("fill " + tree[0] + " -60 " + tree[1] + " " + tree[0] + " -55 " + tree[1] + " spruce_log");
			}
			server.runCommand("clear @a");
			on(world, player -> {
				var foe = DuelManager.spawnMage((net.minecraft.server.level.ServerLevel) player.level(), new Vec3(0.5, -60, 15), 180, "ember_adept", Component.literal("Morwen"));
				foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);
				foe.setHealth(60);
				Spellbook book = Spellbook.of(player);
				for (Spell spell : Spell.LEARNABLE) {
					book = book.learn(spell);
				}
				Spellbook.set(player, book);
				SpellEngine.state(player).freeCasting = true;
				SpellEngine.state(foe).freeCasting = true;
				SpellEngine.state(foe).forcedTarget = player;
				SpellEngine.state(foe).mash = Float.parseFloat(System.getProperty("magus.foe", "5"));
			});
			server.runCommand("tp @a 0.5 -60 1.5 0 0");
			context.waitTicks(25);
			if (!own) {
				context.runOnClient(minecraft -> {
					flopfleee.projectmagus.client.fx.DuelCamera.devView = new flopfleee.projectmagus.client.fx.DuelCamera.View(new Vec3(Double.parseDouble(at[0]), Double.parseDouble(at[1]), Double.parseDouble(at[2])), Float.parseFloat(at[3]), Float.parseFloat(at[4]));
					minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
				});
			}
			int lead = Math.max(mine.windup, theirs.windup);
			int frame = 0;
			int mash = Integer.getInteger("magus.mash", 3);
			for (int tick = 0; tick < lead + 104; tick++) {
				int now = tick;
				on(world, player -> {
					for (var e : ((net.minecraft.server.level.ServerLevel) player.level()).getAllEntities()) {
						if (e instanceof Mannequin foe && now == 3 + lead - theirs.windup) {
							SpellEngine.tryCast(foe, theirs, Vec3.ZERO);
						}
					}
					if (now == 3 + lead - mine.windup) {
						SpellEngine.tryCast(player, mine, Vec3.ZERO);
					}
				});
				if (tick > lead + 14 && tick % mash == 0) {
					context.runOnClient(minecraft -> {
						if (flopfleee.projectmagus.client.fx.ClashFx.mine() != null) {
							flopfleee.projectmagus.client.MagusKeys.strike(minecraft);
						}
					});
				}
				if (tick % step == 0) {
					frame = film("clash/" + when.replace(':', '_'), frame, perTick);
				}
				context.waitTick();
			}
			context.runOnClient(minecraft -> {
				flopfleee.projectmagus.client.fx.DuelCamera.devView = null;
				minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			});
		}
	}

	/** The spells that use something up, done by a player and watched from one side. -Dmagus.when picks which. */
	private void props(TestSingleplayerContext world) {
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		var server = world.getServer();
		server.runCommand("time set " + System.getProperty("magus.time", "12300"));
		server.runCommand("gamerule minecraft:max_block_modifications 2000000");
		boolean own = Boolean.getBoolean("magus.own"); // through the caster's eyes
		String around = System.getProperty("magus.camera", "");
		for (String when : System.getProperty("magus.when", "fire_eater").split(",")) {
			boolean soul = when.equals("soul");
			Spell cast = soul ? Spell.FIRE_EATER : Spell.byId(when);
			server.runCommand("gamemode creative @a");
			server.runCommand("kill @e[type=!player]");
			server.runCommand("effect clear @a");
			server.runCommand("fill -30 -64 -14 30 -62 52 dirt");
			server.runCommand("fill -30 -61 -14 30 -61 52 grass_block");
			server.runCommand("fill -30 -60 -14 30 -40 52 air");
			for (int[] tree : new int[][] {{-9, 24}, {8, 26}, {-14, 12}, {13, 15}, {2, 34}, {-4, 40}}) {
				server.runCommand("fill " + (tree[0] - 2) + " -56 " + (tree[1] - 2) + " " + (tree[0] + 2) + " -53 " + (tree[1] + 2) + " spruce_leaves[persistent=true]");
				server.runCommand("fill " + tree[0] + " -60 " + tree[1] + " " + tree[0] + " -55 " + tree[1] + " spruce_log");
			}
			if (cast == Spell.FIRE_EATER) {
				server.runCommand("setblock 1 -60 1 " + (soul ? "soul_campfire" : "campfire"));
				server.runCommand("fill -6 -60 13 6 -56 13 stone_bricks");
				server.runCommand("fill -5 -60 19 5 -56 20 obsidian");
			}
			if (cast == Spell.BAD_PENNY) {
				server.runCommand("fill -5 -60 9 -5 -57 14 stone_bricks");
				server.runCommand("fill 5 -60 2 5 -57 14 stone_bricks");
				server.runCommand("fill -3 -60 6 1 -58 6 stone_bricks");
			}
			server.runCommand("gamemode survival @a");
			server.runCommand("clear @a");
			for (String item : new String[] {"sugar 16", "glass_bottle 4", "name_tag[custom_name='Morwen']", "candle 4", "feather 8", "honeycomb 4", "gold_nugget 8", "glow_ink_sac 4"}) {
				server.runCommand("give @a " + item);
			}
			server.runCommand("item replace entity @a hotbar.8 with air");
			server.runOnServer(running -> {
				var player = running.getPlayerList().getPlayers().getFirst();
				Spellbook book = Spellbook.of(player);
				for (Spell spell : Spell.LEARNABLE) {
					book = book.learn(spell);
				}
				Spellbook.set(player, book);
				player.getInventory().setSelectedSlot(8);
				SpellEngine.state(player).clearCooldowns();
				SpellEngine.state(player).mana = 200;
				var foe = DuelManager.spawnMage(running.overworld(), new Vec3(0.5, -60, cast == Spell.SPILT_INK ? 5 : cast == Spell.BAD_PENNY ? 11.5 : 9), 180, "ember_adept", Component.literal("Morwen"));
				foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
				foe.setHealth(100);
				SpellEngine.state(foe).forcedTarget = player;
				SpellEngine.state(foe).freeCasting = true;
			});
			String view = !around.isEmpty() ? around : switch (cast) {
				case FIRE_EATER -> "-2.6 -58.6 3.6|-135 5";
				case WINGS_OF_WAX -> "-13 -55 3|-80 -4";
				case TRUE_NAME -> "-7.5 -57 3|-72 12";
				case SPILT_INK -> "-6 -57.4 1.6|-78 12";
				case BAD_PENNY -> "0.5 -50 -3|0 42";
				default -> "-5.5 -57 -0.5|-65 14";
			};
			server.runCommand("tp @a 0.5 -60 0.5 " + (cast == Spell.BAD_PENNY ? "-58 0" : cast == Spell.WINGS_OF_WAX ? "0 -30" : cast == Spell.FIRE_EATER ? "14 2" : cast == Spell.LAST_CANDLE ? "28 24" : "0 2"));
			context.waitTicks(30);
			if (!own) {
				String[] at = view.replace('|', ' ').split(" ");
				context.runOnClient(minecraft -> {
					flopfleee.projectmagus.client.fx.DuelCamera.devView = new flopfleee.projectmagus.client.fx.DuelCamera.View(new Vec3(Double.parseDouble(at[0]), Double.parseDouble(at[1]), Double.parseDouble(at[2])), Float.parseFloat(at[3]), Float.parseFloat(at[4]));
					minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
				});
			}
			int frame = 0;
			int length = cast == Spell.FIRE_EATER ? 112 : cast == Spell.WINGS_OF_WAX || cast == Spell.LAST_CANDLE || cast == Spell.SALT_CIRCLE ? 100 : 66;
			for (int tick = 0; tick < length; tick++) {
				int now = tick;
				server.runOnServer(running -> {
					var player = running.getPlayerList().getPlayers().getFirst();
					Mannequin foe = null;
					for (var e : running.overworld().getAllEntities()) {
						foe = e instanceof Mannequin m ? m : foe;
					}
					if (foe == null) {
						return;
					}
					if (now == 0 && cast == Spell.FIRE_EATER) {
						return;
					}
					if (now == (cast == Spell.BOTTLED_SPELL ? 11 : 4) && !SpellEngine.tryCast(player, cast, Vec3.ZERO)) {
						System.out.println("PROPS could not cast " + cast);
					}
					if (now == 40 && cast == Spell.FIRE_EATER) {
						SpellEngine.tryCast(foe, Spell.OSSUARY_WALL, Vec3.ZERO);
					}
					if (cast == Spell.BOTTLED_SPELL && now == 4) {
						SpellEngine.tryCast(foe, Spell.SUNSPEAR, Vec3.ZERO);
					}
					if (cast == Spell.BOTTLED_SPELL && now == 42) {
						for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
							Spell caught = flopfleee.projectmagus.item.BottledSpellItem.caught(player.getInventory().getItem(i));
							System.out.println(caught == null ? "" : "PROPS caught " + caught + ": " + flopfleee.projectmagus.magic.ObjectSpells.castCaught(player, caught));
						}
					}
					if ((cast == Spell.SALT_CIRCLE || cast == Spell.LAST_CANDLE) && (now == 18 || now == 46)) {
						SpellEngine.tryCast(foe, now == 18 ? Spell.SUNSPEAR : Spell.SPECTRAL_BLADES, Vec3.ZERO);
					}
				});
				if (cast == Spell.FIRE_EATER && tick > 48 && tick < 76) {
					server.runCommand("execute as @a at @s run tp @s ~ ~ ~ " + (14 - (tick - 48) * 1.15F) + " 2");
				}
				if (cast == Spell.WINGS_OF_WAX && tick > 10) {
					server.runCommand("execute as @a at @s run rotate @s " + (tick * 3 - 30) + " " + (tick < 40 ? -22 : 6));
				}
				if (cast == Spell.WINGS_OF_WAX && !own && around.isEmpty()) {
					context.runOnClient(minecraft -> {
						Vec3 him = minecraft.player.position();
						Vec3 from = him.add(-5.5, 3, -4.5);
						flopfleee.projectmagus.client.fx.DuelCamera.devView = new flopfleee.projectmagus.client.fx.DuelCamera.View(from, -50, 14);
					});
				}
				if (tick % step == 0) {
					frame = film("props/" + when, frame, perTick);
				}
				context.waitTick();
			}
			System.out.println("PROPS " + when + ": foe at " + server.computeOnServer(running -> {
				for (var e : running.overworld().getAllEntities()) {
					if (e instanceof Mannequin m) {
						return m.getHealth() + " of 100, caster " + running.getPlayerList().getPlayers().getFirst().getHealth();
					}
				}
				return "nobody";
			}));
			context.runOnClient(minecraft -> {
				flopfleee.projectmagus.client.fx.DuelCamera.devView = null;
				minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			});
		}
	}

	private void cataclysm(TestSingleplayerContext world) {
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		var server = world.getServer();
		server.runCommand("gamerule minecraft:max_block_modifications 2000000");
		for (String when : System.getProperty("magus.when", "day,night").split(",")) {
			boolean night = when.equals("night");
			Spell cast = Spell.byId(when) == null ? Spell.HEAVENFALL : Spell.byId(when);
			server.runCommand("time set " + (night ? 19500 : 5000));
			server.runCommand("weather clear");
			server.runCommand("gamemode creative @a");
			server.runCommand("tp @a 0.5 -20 40 0 20");
			context.waitTicks(40);
			server.runCommand("fill -60 -60 -5 60 -42 100 stone");
			server.runCommand("fill -60 -41 -5 60 -39 100 dirt");
			server.runCommand("fill -60 -38 -5 60 -38 100 grass_block");
			server.runCommand("fill -60 -37 -5 60 -10 100 air");
			server.runCommand("fill -4 -37 44 4 -32 52 oak_planks hollow");
			server.runCommand("fill -5 -31 43 5 -31 53 dark_oak_planks");
			for (int[] tree : new int[][] {{-14, 40}, {12, 38}, {17, 55}, {-11, 60}, {9, 63}, {-22, 52}}) {
				server.runCommand("fill " + (tree[0] - 2) + " -33 " + (tree[1] - 2) + " " + (tree[0] + 2) + " -31 " + (tree[1] + 2) + " oak_leaves[persistent=true]");
				server.runCommand("fill " + tree[0] + " -37 " + tree[1] + " " + tree[0] + " -32 " + tree[1] + " oak_log");
			}
			server.runCommand("kill @e[type=!player]");
			for (int k = 0; k < 6; k++) {
				server.runCommand("summon pig " + (k * 3 - 8) + " -37 41");
			}
			server.runCommand("summon text_display -20 -29 16 {Rotation:[-52f,14f]}");
			server.runCommand("gamemode survival @a");
			server.runOnServer(running -> {
				var player = running.getPlayerList().getPlayers().getFirst();
				player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(cast)));
				SpellEngine.state(player).clearCooldowns();
				SpellEngine.state(player).mana = 200;
			});
			server.runCommand("tp @a 0.5 -37 " + (cast == Spell.HEAVENFALL ? "12.5 0 -10" : cast == Spell.COLOSSUS ? "27.5 0 6" : cast == Spell.WORLDSPLITTER ? "20.5 -4 4" : "24.5 0 2"));
			context.waitTicks(40);
			server.runOnServer(running -> SpellEngine.tryCast(running.getPlayerList().getPlayers().getFirst(), cast, Vec3.ZERO));
			int frame = 0;
			long slowest = 0;
			for (int tick = 0; tick < 250; tick++) {
				if (tick % step == 0) {
					frame = film("cataclysm/" + when, frame, perTick);
				}
				if (cast == Spell.COLOSSUS && tick > 45 && tick % 32 == 0) {
					int go = tick / 32;
					server.runCommand("execute as @a at @s run tp @s 0.5 ~ 27.5 " + (go % 3 * 22 - 22) + " " + (8 - go % 2 * 4));
					server.runOnServer(running -> running.getPlayerList().getPlayers().getFirst().swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false));
				}
				if (tick == 0 && Boolean.getBoolean("magus.aside")) {
					// Watched from off to one side. Only this game's camera moves: the player is still where they were.
					context.runOnClient(minecraft -> {
						for (var entity : minecraft.level.entitiesForRendering()) {
							if (entity instanceof net.minecraft.world.entity.Display.TextDisplay) {
								minecraft.setCameraEntity(entity);
								minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
							}
						}
					});
				}
				context.waitTick();
				slowest = Math.max(slowest, server.computeOnServer(running -> java.util.Arrays.stream(running.getTickTimesNanos()).max().orElse(0)));
			}
			System.out.println("CATACLYSM " + when + ": slowest server tick " + slowest / 1000000 + " ms, player at " + server.computeOnServer(running -> running.getPlayerList().getPlayers().getFirst().position() + " health " + running.getPlayerList().getPlayers().getFirst().getHealth())
					+ ", pigs left " + server.computeOnServer(running -> running.overworld().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, new net.minecraft.world.phys.AABB(-80, -80, -20, 80, 40, 120)).size())
					+ ", dug " + server.computeOnServer(running -> net.minecraft.core.BlockPos.betweenClosedStream(-60, -60, -5, 60, -38, 100).filter(pos -> running.overworld().getBlockState(pos).isAir()).count()));
			context.runOnClient(minecraft -> {
				minecraft.setCameraEntity(minecraft.player);
				minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			});
			server.runCommand("gamemode spectator @a");
			server.runCommand("tp @a 0.5 -10 14 0 38");
			context.waitTicks(30);
			shot("cataclysm/" + when, "after", 0);
		}
	}

	/** Heavenfall by day and by night, from low down behind the caster, with the sun or the moon in shot. */
	private void heavens(TestSingleplayerContext world) {
		stage(world);
		resize();
		context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
		for (String when : System.getProperty("magus.when", "day,night").split(",")) {
			boolean night = when.equals("night");
			world.getServer().runCommand("time set " + (night ? 21400 : 9400));
			world.getServer().runCommand("weather clear");
			world.getServer().runOnServer(server -> {
				var level = server.overworld();
				Mannequin caster = DuelManager.spawnMage(level, new Vec3(0.5, -60, 7.2), 90, "storm_caller", Component.literal("Caster"));
				Mannequin dummy = DuelManager.spawnMage(level, new Vec3(-13, -60, 9.5), -90, "bone_warden", Component.literal("Dummy"));
				dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
				dummy.setHealth(200);
				SpellEngine.state(caster).forcedTarget = dummy;
				caster.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(Spell.HEAVENFALL)));
			});
			world.getServer().runCommand("tp @a " + System.getProperty("magus.camera", "5.5 -60.6 9.6 90 -27"));
			context.waitTicks(30);
			world.getServer().runOnServer(server -> server.overworld().getAllEntities().forEach(e -> {
				if (e instanceof Mannequin m && m.getX() > -5) {
					SpellEngine.tryCast(m, Spell.HEAVENFALL, Vec3.ZERO);
				}
			}));
			int frame = 0;
			for (int tick = 0; tick < 190; tick++) {
				if (tick == 62 && System.getProperty("magus.camera") == null) {
					world.getServer().runCommand("tp @a 7.5 -58.5 12.5 100 -4"); // from the sky down to where it is landing
				}
				if (tick % step == 0) {
					frame = film("heavens/" + when, frame, perTick);
				}
				context.waitTick();
			}
			world.getServer().runCommand("kill @e[type=!player]");
			world.getServer().runCommand("tp @a 5.5 -60 9.6 90 -35");
			context.waitTicks(20);
			shot("heavens/" + when, "after", 0);
			context.waitTicks(330);
			shot("heavens/" + when, "mended", 0);
		}
	}

	/** Films a whole imbuing ritual, led by the player, who parries two lashes out of three. */
	private void ritual(TestSingleplayerContext world) {
		stage(world);
		resize();
		Spell spell = Spell.byId(System.getProperty("magus.spell", "worldsplitter"));
		var altar = new net.minecraft.core.BlockPos(0, -60, 9);
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("magus learn all @a");
		on(world, player -> {
			var level = player.level();
			level.setBlockAndUpdate(altar, flopfleee.projectmagus.ritual.MagusBlocks.ALTAR.defaultBlockState());
			((flopfleee.projectmagus.ritual.PlinthBlockEntity) level.getBlockEntity(altar)).put(new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.VESSELS.get(spell)));
			for (int i = 0; i < 4; i++) {
				var at = flopfleee.projectmagus.ritual.RitualEntity.pedestal(altar, i);
				level.setBlockAndUpdate(at, flopfleee.projectmagus.ritual.MagusBlocks.PEDESTAL.defaultBlockState());
				((flopfleee.projectmagus.ritual.PlinthBlockEntity) level.getBlockEntity(at)).put(new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.ritual.Offerings.of(spell).get(i)));
			}
		});
		world.getServer().runCommand("tp @a 4.5 -60 4.5 45 8");
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("give @a projectmagus:grimoire");
		String view = System.getProperty("magus.view", "THIRD_PERSON_BACK");
		context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.valueOf(view)));
		context.waitTicks(110);
		shot("ritual", "ready", 0);
		on(world, player -> {
			var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(altar), net.minecraft.core.Direction.UP, altar, false);
			player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
		});
		int frame = 0;
		for (int tick = 0; tick < 385; tick++) {
			if (tick == 110 + 24 - 4 || tick == 235 + 24 - 4) {
				on(world, player -> SpellEngine.tryCast(player, Spell.MIRROR_WARD, Vec3.ZERO));
			}
			if (tick % step == 0) {
				frame = film("ritual", frame, 1);
			}
			context.waitTick();
		}
	}

	/** Strikes thrown with the real mouse button, each way a string can end, digging, a guard, and the breaker. */
	private void strikes(TestSingleplayerContext world) {
		stage(world);
		resize();
		var server = world.getServer();
		int button = com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT;
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		server.runCommand("clear @a");
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (String ending : new String[] {"heavy", "launcher", "sweep"}) {
			on(world, player -> player.level().getEntities(flopfleee.projectmagus.entity.MagusEntities.TRAINING_DUMMY, e -> true).forEach(net.minecraft.world.entity.Entity::discard));
			server.runCommand("tp @a 0.5 -60 4.5 0 8");
			context.waitTicks(20);
			on(world, player -> flopfleee.projectmagus.item.DummyItem.place(player.level(), new Vec3(0.5, -60, 7.0), 180));
			context.waitTicks(12);
			int frame = 0;
			for (int tick = 0; tick < 40; tick++) {
				if (ending.equals("launcher") && tick == 9) {
					context.getInput().holdKey(options -> options.keyDown);
				}
				if (ending.equals("sweep") && tick == 0) {
					context.getInput().holdKey(options -> options.keyShift);
				}
				if (tick == 2 || !ending.equals("sweep") && (tick == 6 || tick == 11)) {
					context.getInput().pressMouse(button);
				}
				frame = film("strikes/" + ending, frame, 1);
				context.waitTick();
			}
			context.getInput().releaseKey(options -> options.keyDown);
			context.getInput().releaseKey(options -> options.keyShift);
			on(world, player -> System.out.println("STRIKES " + ending + " " + player.level().getEntities(flopfleee.projectmagus.entity.MagusEntities.TRAINING_DUMMY, e -> true).stream().map(e -> e.getName().getString()).toList()));
		}
		// Nobody about: the same button digs.
		on(world, player -> {
			player.level().getEntities(flopfleee.projectmagus.entity.MagusEntities.TRAINING_DUMMY, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
			player.level().setBlockAndUpdate(new net.minecraft.core.BlockPos(0, -59, 6), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
		});
		server.runCommand("tp @a 0.5 -60 4.5 0 0");
		context.waitTicks(20);
		context.getInput().holdMouse(button);
		context.waitTicks(40);
		context.getInput().releaseMouse(button);
		on(world, player -> System.out.println("DUG " + player.level().getBlockState(new net.minecraft.core.BlockPos(0, -59, 6)).isAir()));
		// On the wrong end of a combo, with a full breaker, and then using it.
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		on(world, player -> {
			var foe = DuelManager.spawnMage(player.level(), new Vec3(0.5, -60, 6.8), 180, "ember_adept", net.minecraft.network.chat.Component.literal("Foe"));
			SpellEngine.strike(foe, player, foe, "ember_lash", 4, Vec3.ZERO);
			SpellEngine.strike(foe, player, foe, "sunspear", 4, Vec3.ZERO);
			SpellEngine.state(player).breaker = 100;
			SpellEngine.state(player).stagger = 60;
		});
		context.waitTicks(7);
		shot("strikes", "breaker_ready", 0);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(2);
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_LALT);
		context.waitTicks(4);
		shot("strikes", "breaker", 0);
		on(world, player -> System.out.println("BROKE " + (SpellEngine.state(player).stagger == 0)));
		context.waitTicks(20);
	}

	/** Searching the grimoire, item descriptions, one door at a time, and a crescent aimed upwards. */
	private void book(TestSingleplayerContext world) {
		stage(world);
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		server.runCommand("clear @a");
		on(world, player -> {
			player.getInventory().setItem(9, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(Spell.COLOSSUS)));
			SpellEngine.state(player).freeCasting = true;
		});
		server.runCommand("tp @a 0.5 -60 0.5 0 10");
		context.waitTicks(140);
		context.runOnClient(minecraft -> GrimoireScreen.show(Spell.BLINK, false));
		context.waitTicks(3);
		shot("book", "all", 0);
		for (Spell spell : new Spell[] {Spell.FIRE_EATER, Spell.WINGS_OF_WAX, Spell.TRUE_NAME}) {
			context.runOnClient(minecraft -> GrimoireScreen.show(spell, false));
			context.waitTicks(3);
			shot("book", spell.id(), 0);
		}
		on(world, player -> {
			Spellbook book = Spellbook.of(player);
			Spell[] mine = {Spell.FIRE_EATER, Spell.SALT_CIRCLE, Spell.BOTTLED_SPELL, Spell.TRUE_NAME, Spell.LAST_CANDLE, Spell.WINGS_OF_WAX, Spell.BAD_PENNY, Spell.SPILT_INK};
			for (int i = 0; i < 8; i++) {
				book = book.bind(i, mine[i]);
			}
			Spellbook.set(player, book);
			SpellEngine.state(player).freeCasting = false;
			SpellEngine.state(player).clearCooldowns();
			player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SUGAR, 26));
			player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET, 12));
			player.getInventory().add(flopfleee.projectmagus.item.BottledSpellItem.of(Spell.UNMAKING));
		});
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		context.waitTicks(10);
		on(world, player -> SpellEngine.tryCast(player, Spell.FIRE_EATER, Vec3.ZERO));
		context.waitTicks(5);
		shot("book", "hud", 0);
		on(world, player -> SpellEngine.state(player).freeCasting = true);
		int gui = context.computeOnClient(minecraft -> (int) minecraft.getWindow().getGuiScale());
		int[] page = context.computeOnClient(minecraft -> new int[] {minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight()});
		context.getInput().setCursorPos((page[0] / 2.0 - 120) * gui, (page[1] / 2.0 - 80) * gui);
		context.waitTicks(1);
		context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(1);
		context.getInput().typeChars("cres");
		context.waitTicks(3);
		shot("book", "search_name", 0);
		for (int i = 0; i < 4; i++) {
			context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE);
		}
		context.getInput().typeChars("legend");
		context.waitTicks(3);
		shot("book", "search_rarity", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player)));
		context.waitTicks(2);
		context.getInput().setCursorPos((page[0] / 2.0 - 88 + 16) * gui, (page[1] / 2.0 + 9) * gui);
		context.waitTicks(3);
		shot("book", "tooltip", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		server.runCommand("tp @a 0.5 -60 0.5 -30 14");
		context.waitTicks(20);
		on(world, player -> SpellEngine.tryCast(player, Spell.DOORWAYS, Vec3.ZERO));
		context.waitTicks(20);
		server.runCommand("tp @a 0.5 -60 0.5 0 14");
		context.waitTicks(5);
		shot("book", "door_first", 0);
		server.runCommand("tp @a 0.5 -60 0.5 30 10");
		context.waitTicks(5);
		on(world, player -> SpellEngine.tryCast(player, Spell.DOORWAYS, Vec3.ZERO));
		context.waitTicks(20);
		server.runCommand("tp @a 0.5 -60 -1.5 0 14");
		context.waitTicks(8);
		shot("book", "door_both", 0);
		server.runCommand("tp @a 0.5 -60 0.5 0 -35");
		context.waitTicks(25);
		on(world, player -> SpellEngine.tryCast(player, Spell.REAPERS_CRESCENT, Vec3.ZERO));
		context.waitTicks(16);
		shot("book", "crescent_up", 0);
		context.waitTicks(20);
	}

	/** The training dummy, standing about and then being comboed by the player. */
	private void dummy(TestSingleplayerContext world) {
		stage(world);
		resize();
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("magus learn all @a");
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("give @a projectmagus:training_dummy");
		world.getServer().runCommand("tp @a 0.5 -60 2.5 0 6");
		context.waitTicks(130);
		world.getServer().runCommand("execute as @p at @s run magus dummy");
		context.waitTicks(15);
		shot("dummy", "standing", 0);
		Spell[] combo = {Spell.METEOR_DIVE, Spell.PHOENIX_RISE, Spell.ASTRAL_PALM};
		int[] next = {0};
		int frame = 0;
		for (int tick = 0; tick < 110; tick++) {
			// Aim with the mouse, so to speak: moving the player from the server would cancel their dashes.
			context.runOnClient(minecraft -> {
				for (var entity : minecraft.level.entitiesForRendering()) {
					if (entity instanceof flopfleee.projectmagus.entity.TrainingDummy) {
						minecraft.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, entity.getEyePosition());
					}
				}
			});
			on(world, player -> {
				var state = SpellEngine.state(player);
				if (next[0] < combo.length && (next[0] == 0 || state.hitConfirm > 0 && state.casting == combo[next[0] - 1]) && SpellEngine.tryCast(player, combo[next[0]], Vec3.ZERO) && state.casting == combo[next[0]]) {
					next[0]++;
				}
			});
			if (tick % step == 0) {
				frame = film("dummy", frame, 1);
			}
			context.waitTick();
		}
	}

	/** The relics as you own them: in the bag, in the hand, in the book, and seen through your own eyes. */
	private void relics(TestSingleplayerContext world) {
		stage(world);
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		context.waitTicks(140);
		context.runOnClient(minecraft -> GrimoireScreen.show(Spell.WORLDSPLITTER, false));
		context.waitTicks(3);
		shot("relics", "page_missing", 0);
		context.runOnClient(minecraft -> GrimoireScreen.show(Spell.STANDSTILL, true));
		context.waitTicks(3);
		shot("relics", "page_frames", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		server.runCommand("clear @a");
		on(world, player -> {
			int slot = 0;
			for (Spell spell : Spell.ALL) {
				if (spell.needsRelic()) {
					player.getInventory().setItem(slot, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(spell)));
					player.getInventory().setItem(9 + slot++, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.VESSELS.get(spell)));
				}
			}
			player.getInventory().setItem(5, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.ritual.MagusBlocks.ALTAR));
			player.getInventory().setItem(6, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.ritual.MagusBlocks.PEDESTAL));
			SpellEngine.state(player).freeCasting = true;
			player.level().setBlockAndUpdate(new net.minecraft.core.BlockPos(-1, -60, 5), flopfleee.projectmagus.ritual.MagusBlocks.ALTAR.defaultBlockState());
			player.level().setBlockAndUpdate(new net.minecraft.core.BlockPos(1, -60, 5), flopfleee.projectmagus.ritual.MagusBlocks.PEDESTAL.defaultBlockState());
			((flopfleee.projectmagus.ritual.PlinthBlockEntity) player.level().getBlockEntity(new net.minecraft.core.BlockPos(-1, -60, 5))).put(new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.RELICS.get(Spell.COLOSSUS)));
			((flopfleee.projectmagus.ritual.PlinthBlockEntity) player.level().getBlockEntity(new net.minecraft.core.BlockPos(1, -60, 5))).put(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHER_STAR));
		});
		server.runCommand("tp @a 0.5 -60 2.5 0 14");
		context.waitTicks(20);
		context.runOnClient(minecraft -> GrimoireScreen.show(Spell.COLOSSUS, false));
		context.waitTicks(3);
		shot("relics", "page_owned", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player)));
		context.waitTicks(3);
		shot("relics", "bag", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		int slot = 0;
		int[][] times = {{24, 38}, {24, 34}, {24, 44}, {20, 60}, {18, 44}, {30, 66}};
		for (Spell spell : Spell.ALL) {
			if (!spell.needsRelic()) {
				continue;
			}
			int hold = slot;
			context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(hold));
			for (CameraType view : new CameraType[] {CameraType.THIRD_PERSON_FRONT, CameraType.FIRST_PERSON}) {
				context.runOnClient(minecraft -> minecraft.options.setCameraType(view));
				context.waitTicks(25);
				String name = spell.id() + "_" + view.name().toLowerCase(Locale.ROOT);
				shot("relics", name + "_held", 0);
				on(world, player -> {
					player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(player.getMainHandItem()));
					java.util.Arrays.fill(SpellEngine.state(player).cooldowns, 0);
					SpellEngine.tryCast(player, spell, new Vec3(0, 0, 1));
				});
				context.waitTicks(times[slot][0]);
				shot("relics", name + "0", 0);
				context.waitTicks(times[slot][1] - times[slot][0]);
				if (spell == Spell.COLOSSUS) {
					on(world, player -> player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true));
					context.waitTicks(7);
				}
				shot("relics", name + "1", 0);
				context.waitTicks(spell == Spell.COLOSSUS ? 200 : 90);
			}
			slot++;
		}
	}

	/** The real shape of everything of ours that is near the camera, drawn on top of it. */
	private static void boxes(net.minecraft.client.Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null) {
			return;
		}
		try (var collecting = minecraft.collectPerTickGizmos()) {
			var eye = net.minecraft.core.BlockPos.containing(minecraft.gameRenderer.mainCamera().position());
			for (var at : net.minecraft.core.BlockPos.betweenClosed(eye.offset(-9, -7, -9), eye.offset(9, 5, 9))) {
				var state = minecraft.level.getBlockState(at);
				if (net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("projectmagus")) {
					for (var box : state.getShape(minecraft.level, at).toAabbs()) {
						net.minecraft.gizmos.Gizmos.cuboid(box.move(at), net.minecraft.gizmos.GizmoStyle.stroke(0xFF40FF60));
					}
				}
			}
		}
	}

	/** What the First Hand does when somebody punches hard with it, from behind and through their own eyes. */
	private void slag(TestSingleplayerContext world) {
		stage(world);
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 12");
		on(world, player -> player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new net.minecraft.world.item.ItemStack(flopfleee.projectmagus.item.MagusItems.FIRST_HAND)));
		context.waitTicks(30);
		int frame = 0;
		for (CameraType view : new CameraType[] {CameraType.THIRD_PERSON_FRONT, CameraType.FIRST_PERSON}) {
			context.runOnClient(minecraft -> minecraft.options.setCameraType(view));
			context.waitTicks(40);
			on(world, player -> flopfleee.projectmagus.gear.Gear.slag(player, null));
			for (int tick = 0; tick < 24; tick++) {
				if (tick % 2 == 0) {
					frame = film("slag", frame, 1);
				}
				context.waitTick();
			}
		}
	}

	/** Every page of the grimoire, for somebody who has been everywhere. */
	private void pages(TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		server.runCommand("execute as @p at @s run magus light grace 60");
		server.runCommand("execute as @p at @s run magus dark corruption 60");
		on(world, ShowcaseTest::sets);
		context.waitTicks(130);
		context.runOnClient(minecraft -> GrimoireScreen.show(Spell.BLINK, false));
		context.waitTicks(4);
		// The bar down the side of the pages, taken hold of and pulled.
		for (int i = 0; i < 3; i++) {
			int part = i;
			context.runOnClient(minecraft -> {
				if (part == 0) {
					minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.PagesScreen());
				}
				var screen = minecraft.gui.screen();
				float fit = Math.min(1, (screen.width - 2) / 400F);
				double x = (Math.round((screen.width / fit - 396) / 2) + 140) * fit, top = Math.round((screen.height / fit - 238) / 2) + 40;
				var info = new net.minecraft.client.input.MouseButtonInfo(0, 0);
				if (part == 1) {
					screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(x, (top + 10) * fit, info), false);
					screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x + 60, (top + 190) * fit, info), 0, 180);
					screen.mouseReleased(new net.minecraft.client.input.MouseButtonEvent(x + 60, (top + 190) * fit, info));
				} else if (part == 2) {
					screen.mouseScrolled(x, (top + 100) * fit, 0, 1);
					screen.mouseDragged(new net.minecraft.client.input.MouseButtonEvent(x, top * fit, info), 0, -100);
				}
			});
			context.waitTicks(3);
			shot("pages", "bar" + i, 0);
		}
		context.setScreen(() -> null);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new flopfleee.projectmagus.client.hud.GrimoireScreen()));
		context.waitTicks(3);
		shot("pages", "00", 0);
		// The one with the most to say, and one with its numbers.
		Spell longest = context.computeOnClient(minecraft -> java.util.Arrays.stream(Spell.ALL).filter(s -> !s.isUltimate()).max(java.util.Comparator.comparingInt(s -> (s.text("desc").getString() + s.text("tell").getString() + s.text("counter").getString()).length())).orElseThrow());
		context.runOnClient(minecraft -> GrimoireScreen.show(longest, false));
		context.waitTicks(4);
		shot("pages", "01", 0);
		int gui = context.computeOnClient(minecraft -> (int) minecraft.getWindow().getGuiScale());
		for (int page = 1; page < 10; page++) {
			int tab = page;
			context.runOnClient(minecraft -> flopfleee.projectmagus.client.hud.VariationScreen.open(tab));
			context.waitTicks(4);
			if (page == 2) {
				int[] size = context.computeOnClient(minecraft -> new int[] {minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight()});
				context.getInput().setCursorPos((size[0] / 2.0 + 20) * gui, (size[1] / 2.0 - 25) * gui);
				context.waitTicks(2);
			}
			shot("pages", "1" + page, 0);
		}
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
	}

	private static void sets(net.minecraft.server.level.ServerPlayer player) {
		String[][] all = {{"Fire Variation", "ember_lash", "meteor_dive", "fire_eater", "cinder_step"}, {"Mirror Match", "mirror_ward", "zenith_aegis", "blink", "trading_places"}, {"Bones and Chains", "soul_swarm", "ossuary_wall", "scarlet_chains", "grave_grasp", "flay"},
				{"Storm", "skybreaker", "blink", "aurora"}, {"Keep away from me", "void_star", "rime_wave", "crescent", "spear_of_dawn"}, {"Ravens", "murder_of_crows", "puppet_strings"}};
		var known = Spell.LEARNABLE.stream().map(Spell::id).toList();
		for (int i = 0; i < all.length; i++) {
			var slots = new java.util.ArrayList<String>();
			for (int j = 1; j < all[i].length; j++) {
				slots.add(all[i][j]);
			}
			for (int j = 0; slots.size() < 8; j += 7) {
				slots.add(known.get((i * 11 + j + 3) % known.size()));
			}
			flopfleee.projectmagus.magic.Variations.save(player, i, all[i][0], slots);
		}
	}

	/** Picking a variation against somebody else, who is changing their mind a lot, and then walking off at the start. */
	private void select(TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("magus learn all @a");
		on(world, ShowcaseTest::sets);
		context.waitTicks(120);
		net.minecraft.server.level.ServerPlayer[] rival = {null};
		flopfleee.projectmagus.duel.Match2D[] match = {null};
		on(world, player -> {
			rival[0] = MockPlayers.join(player.level(), "Rival", player.position().add(3, 0, 0));
			flopfleee.projectmagus.magic.Spellbook.set(rival[0], flopfleee.projectmagus.magic.Spellbook.of(player));
			sets(rival[0]);
			flopfleee.projectmagus.magic.Variations.save(rival[0], 1, "Nothing but Bees", List.of("murder_of_crows"));
			match[0] = flopfleee.projectmagus.duel.Match2D.versus(player, rival[0], flopfleee.projectmagus.duel.Stage.Theme.TEMPLE, false).choosing();
		});
		int frame = 0;
		for (int tick = 0; tick < 170; tick++) {
			int now = tick;
			on(world, player -> {
				if (!rival[0].connection.hasClientLoaded()) {
					rival[0].connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
				}
				if (now > 40 && now % 14 == 0 && now < 120) {
					match[0].onSelect(rival[0], new flopfleee.projectmagus.net.MagusNetworking.SelectDo(0, now / 14 % 8));
				}
				if (now == 130) {
					match[0].onSelect(rival[0], new flopfleee.projectmagus.net.MagusNetworking.SelectDo(1, 2));
				}
			});
			if (tick == 50 || tick == 62 || tick == 74) {
				context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT);
			}
			if (tick == 90) {
				context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
			}
			if (tick == 104) {
				context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
			}
			if (tick == 150) {
				context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			}
			if (tick % 8 == 0) {
				frame = film("select", frame, 1);
			}
			context.waitTick();
		}
		int waited = 0;
		while (waited++ < 200 && world.getServer().computeOnServer(s -> match[0].phase()) != flopfleee.projectmagus.duel.Match2D.Phase.FIGHT) {
			if (waited % 20 == 0) {
				frame = film("select", frame, 1);
			}
			context.waitTick();
		}
		context.getInput().holdKey(options -> options.keyRight);
		for (int tick = 0; tick < 16; tick++) {
			if (tick % 2 == 0) {
				frame = film("select", frame, 1);
			}
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyRight);
		server.runCommand("execute as @p at @s run magus 2d stop");
		context.waitTicks(10);
	}

	private void gui(TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("magus learn all @a");
		world.getServer().runCommand("give @a projectmagus:grimoire");
		world.getServer().runCommand("give @a projectmagus:scroll_soul_swarm");
		world.getServer().runCommand("give @a projectmagus:scroll_skybreaker");
		context.waitTicks(10);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(new GrimoireScreen()));
		context.waitTicks(3);
		context.waitTicks(100); // let the recipe pop-ups clear
		shot("gui", "grimoire", 0);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
		// A rival attacks the player, seen through their own eyes, with the warning on screen.
		world.getServer().runCommand("execute as @p at @s run magus duel play");
		context.waitTicks(40);
		for (int i = 0; i < 6; i++) {
			context.waitTicks(6);
			shot("gui", "threat" + i, 0);
		}
		// Slot 1 is Soul Swarm; press its key and look at the first-person animation.
		context.getInput().pressKey(options -> flopfleee.projectmagus.client.MagusKeys.SLOTS[1]);
		for (int i = 0; i < 4; i++) {
			context.waitTicks(3);
			shot("gui", "first_person" + i, 0);
		}
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(2);
		shot("gui", "third_person", 0);
		context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
		world.getServer().runCommand("magus stop");
		context.waitTicks(20);
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(p -> MagusNetworking.animate(p, "")));
	}
}
