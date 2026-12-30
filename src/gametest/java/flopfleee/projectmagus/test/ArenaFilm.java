package flopfleee.projectmagus.test;

import com.mrcrayfish.controllable.client.input.Buttons;
import flopfleee.projectmagus.client.MagusKeys;
import flopfleee.projectmagus.client.arena.Fight2D;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.Match2D;
import flopfleee.projectmagus.entity.TrainingDummy;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Plays 2D matches in a real client with real key presses, or a pretend controller, and checks that they did what they should. */
final class ArenaFilm {
	/** Whatever is pressing the buttons. */
	interface Hands {
		void walk(int way);

		void crouch(boolean on);

		void jump(boolean on);

		void strike(boolean on);

		void slot(int slot, boolean on);
	}

	private static final Spell[] BOOK = {Spell.EMBER_LASH, Spell.ASTRAL_PALM, Spell.METEOR_DIVE, Spell.PHOENIX_RISE, Spell.FROST_FANGS, Spell.BLINK, Spell.TITANS_RISE, Spell.MIRROR_WARD};

	private final ShowcaseTest film;
	private final ClientGameTestContext context;
	private final TestSingleplayerContext world;
	private int frame;

	ArenaFilm(ShowcaseTest film, ClientGameTestContext context, TestSingleplayerContext world) {
		this.film = film;
		this.context = context;
		this.world = world;
	}

	private <T> T server(Function<ServerPlayer, T> question) {
		return world.getServer().computeOnServer(server -> question.apply(server.getPlayerList().getPlayers().getFirst()));
	}

	private static void check(boolean condition, String message) {
		System.out.println((condition ? "ARENA ok: " : "ARENA FAILED: ") + message);
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private void learn() {
		world.getServer().runCommand("gamemode survival @a");
		server(player -> {
			Spellbook book = Spellbook.EMPTY;
			for (Spell spell : BOOK) {
				book = book.learn(spell);
			}
			Spellbook.set(player, book);
			return null;
		});
	}

	private final class Keys implements Hands {
		private final boolean[] held = new boolean[4];

		private void key(int index, Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> key, boolean on) {
			if (held[index] != on) {
				held[index] = on;
				if (on) {
					context.getInput().holdKey(key);
				} else {
					context.getInput().releaseKey(key);
				}
			}
		}

		@Override
		public void walk(int way) {
			key(0, options -> options.keyLeft, way < 0);
			key(1, options -> options.keyRight, way > 0);
		}

		@Override
		public void crouch(boolean on) {
			key(2, options -> options.keyDown, on);
		}

		@Override
		public void jump(boolean on) {
			key(3, options -> options.keyUp, on);
		}

		@Override
		public void strike(boolean on) {
			if (on) {
				context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
			}
		}

		@Override
		public void slot(int slot, boolean on) {
			if (on) {
				context.getInput().pressKey(MagusKeys.SLOTS[slot]);
			}
		}
	}

	/** Records one whole match, from the bell to the winner, as smooth film. Slow: it draws every tick several times over. */
	void record(boolean playing) {
		film.resize();
		learn();
		int smooth = Integer.getInteger("magus.smooth", 3);
		String name = System.getProperty("magus.name", "match");
		String theme = System.getProperty("magus.theme", "temple");
		Keys keys = new Keys();
		java.util.Random random = new java.util.Random();
		world.getServer().runCommand("execute as @p at @s run magus 2d " + (playing ? System.getProperty("magus.difficulty", "medium") : "watch") + " " + theme);
		context.waitFor(minecraft -> Fight2D.active());
		film.resize();
		until(Match2D.Phase.INTRO, 300);
		context.runOnClient(minecraft -> minecraft.gui.hud.getChat().clearMessages(true));
		int[] route = {1, 3, 0, 2}; // Astral Palm, Phoenix Rise, Ember Lash, Meteor Dive
		int nextStrike = 0;
		int nextCast = 0;
		int guard = 0;
		boolean defended = false;
		int most = 0;
		String last = "";
		for (int tick = 0; tick < 6000 && context.computeOnClient(minecraft -> Fight2D.active()); tick++) {
			boolean[] ready = new boolean[BOOK.length];
			float[] now = server(player -> {
				Match2D match = DuelManager.match(player);
				if (match == null) {
					return null;
				}
				CasterState theirs = SpellEngine.state(match.right());
				CasterState mine = SpellEngine.state(match.left());
				for (int slot = 0; slot < BOOK.length; slot++) {
					ready[slot] = mine.cooldowns[BOOK[slot].ordinal()] <= 0;
				}
				return new float[] {(float) (match.right().getX() - match.left().getX()), match.phase().ordinal(), mine.strikeStep, theirs.casting != null ? 1 : 0, mine.stagger, theirs.comboHits,
						mine.breaker, match.round(), match.wins(match.left()), match.wins(match.right()), mine.casting != null ? 1 : 0, mine.comboHits, match.left().getHealth(), match.right().getHealth()};
			});
			if (now == null) {
				break;
			}
			most = Math.max(most, (int) Math.max(now[5], now[11]));
			String state = Match2D.Phase.values()[(int) now[1]] + " round " + (int) now[7] + " wins " + (int) now[8] + "-" + (int) now[9];
			if (!state.equals(last)) {
				last = state;
				System.out.println("ARENA film frame " + frame + ": " + state + " health " + now[12] + "/" + now[13] + " best combo " + most);
			}
			if (playing) {
				boolean fight = now[1] == Match2D.Phase.FIGHT.ordinal() || now[1] == Match2D.Phase.FINISH.ordinal();
				float apart = Math.abs(now[0]);
				boolean busy = now[4] > 0 || now[10] > 0;
				boolean combo = now[5] > 0;
				if (now[3] == 0) {
					defended = false;
				} else if (fight && !defended && !combo && !busy) {
					// They have started something: reflect it, guard, or jump.
					defended = true;
					double choice = random.nextDouble();
					if (choice < 0.35 && ready[7]) {
						keys.slot(7, true);
					} else if (choice < 0.7) {
						guard = 14;
					} else if (choice < 0.85) {
						keys.jump(true);
					}
				} else {
					keys.jump(false);
				}
				keys.crouch(guard-- > 0);
				if (fight && now[4] > 4 && now[11] >= 4 && now[6] >= SpellEngine.BREAKER_FULL) {
					context.getInput().pressKey(MagusKeys.BREAKER);
				}
				boolean near = fight && apart < 2.9;
				keys.walk(!fight || guard > 0 || apart < 2 ? 0 : now[0] > 0 ? 1 : -1);
				if (guard <= 0 && !busy) {
					if (near && now[2] < 3 && tick >= nextStrike) {
						nextStrike = tick + 6;
						keys.strike(true);
					} else if (tick >= nextCast && fight && (now[2] >= 3 || combo && apart > 2.9 && apart < 7)) {
						for (int slot : route) {
							if (ready[slot]) {
								keys.slot(slot, true);
								nextCast = tick + 5;
								break;
							}
						}
					} else if (!near && !combo && apart > 4 && tick >= nextCast && fight && random.nextInt(24) == 0) {
						keys.slot(ready[4] ? 4 : 5, true);
						nextCast = tick + 30;
					}
				}
			}
			frame = film.film(name, frame, smooth);
			context.waitTick();
		}
		keys.walk(0);
		keys.crouch(false);
		keys.jump(false);
	}

	/** Lets a few computers' fights play, on every stage. */
	void watch() {
		check(world.getServer().computeOnServer(server -> server.getWorldData().worldGenSettingsLifecycle()) == com.mojang.serialization.Lifecycle.stable(), "the stage does not make the world experimental");
		film.resize();
		learn();
		int length = Integer.getInteger("magus.length", 500);
		for (String theme : System.getProperty("magus.theme", "temple,peak,forge").split(",")) {
			frame = 0;
			world.getServer().runCommand("execute as @p at @s run magus 2d watch " + theme);
			context.waitFor(minecraft -> Fight2D.active());
			film.resize();
			for (int tick = 0; tick < length && context.computeOnClient(minecraft -> Fight2D.active()); tick++) {
				if (tick % film.step == 0) {
					frame = film.film("watch_" + theme, frame, 1);
				}
				context.waitTick();
			}
			world.getServer().runCommand("execute as @p at @s run magus 2d stop");
			context.waitTicks(30);
			check(!context.computeOnClient(minecraft -> Fight2D.active()), "stopping ends the 2D view");
			check(server(player -> player.level() == player.level().getServer().overworld() && player.gameMode.getGameModeForPlayer().getName().equals("survival")), "and sends the viewer home");
		}
	}

	/** Every way of ending a match, close up. */
	void finishers() {
		film.resize();
		learn();
		Hands keys = new Keys();
		String[] names = {"strike", "sweep", "spell"};
		for (int which = 0; which < 3; which++) {
			int ending = which;
			frame = 0;
			world.getServer().runCommand("execute as @p at @s run magus 2d easy " + new String[] {"peak", "temple", "forge"}[which]);
			until(Match2D.Phase.FIGHT, 260);
			film.resize();
			server(player -> {
				Match2D match = DuelManager.match(player);
				knock(player, match.foe(player));
				return null;
			});
			until(Match2D.Phase.INTRO, 200);
			until(Match2D.Phase.FIGHT, 200);
			server(player -> {
				Match2D match = DuelManager.match(player);
				knock(player, match.foe(player));
				match.foe(player).teleportTo(player.getX() + 1.7, player.getY(), player.getZ());
				match.foe(player).setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
				return null;
			});
			check(phase() == Match2D.Phase.FINISH, "two rounds won leaves only the ending: " + phase());
			for (int tick = 0; tick < 230 && context.computeOnClient(minecraft -> Fight2D.active()); tick++) {
				if (tick == 14 && ending == 1) {
					keys.crouch(true);
				}
				if (tick == 18) {
					if (ending == 2) {
						keys.slot(0, true);
					} else {
						keys.strike(true);
					}
				}
				if (tick == 24) {
					keys.crouch(false);
				}
				if (tick % film.step == 0) {
					frame = film.film("finish_" + names[which], frame, 1);
				}
				context.waitTick();
			}
			context.waitFor(minecraft -> !Fight2D.active(), 200);
			context.waitTicks(20);
		}
	}

	private static void knock(ServerPlayer by, LivingEntity victim) {
		victim.setHealth(0.5F);
		victim.hurtServer(by.level(), by.damageSources().mobAttack(by), 500);
	}

	private Match2D.Phase phase() {
		return server(player -> DuelManager.match(player) == null ? null : DuelManager.match(player).phase());
	}

	private void until(Match2D.Phase wanted, int limit) {
		for (int i = 0; i < limit; i++) {
			if (phase() == wanted) {
				return;
			}
			context.waitTick();
		}
		throw new AssertionError("never got to " + wanted + ", still " + phase());
	}

	/** Plays a match by the rules a beginner would: walk up, string, spell, back off. */
	void play(boolean controller) {
		film.resize();
		learn();
		Hands hands = controller ? FakePad.plugIn() : new Keys();
		String folder = controller ? "pad" : "keys";
		world.getServer().runCommand("execute as @p at @s run magus 2d easy " + System.getProperty("magus.theme", controller ? "forge" : "temple"));
		context.waitFor(minecraft -> Fight2D.active());

		// Before the bell, nothing works.
		hands.walk(1);
		context.waitTicks(20);
		double before = server(player -> player.getX());
		context.waitTicks(20);
		check(Math.abs(server(player -> player.getX()) - before) < 0.05, "nobody moves before the bell");
		hands.walk(0);
		until(Match2D.Phase.FIGHT, 200);
		film.resize();

		// Left is left, whichever way you are facing.
		before = server(player -> player.getX());
		hands.walk(-1);
		context.waitTicks(10);
		hands.walk(0);
		check(server(player -> player.getX()) < before - 0.8, "left goes left");
		check(server(player -> Math.abs(player.getZ() - 0.5) < 0.02), "and stays on the line");
		hands.crouch(true);
		context.waitTicks(4);
		check(server(player -> player.isShiftKeyDown()), "down crouches");
		hands.crouch(false);
		hands.jump(true);
		context.waitTicks(4);
		hands.jump(false);
		check(server(player -> player.getY() > 64.3), "up jumps");
		context.waitTicks(14);
		if (controller) {
			for (int slot : new int[] {4, 0}) {
				hands.slot(slot, true);
				context.waitTicks(2);
				hands.slot(slot, false);
				Spell cast = server(player -> SpellEngine.state(player).casting);
				check(cast == BOOK[slot], "slot " + (slot + 1) + " casts " + BOOK[slot] + ", and got " + cast);
				for (int i = 0; i < 40; i++) {
					frame = film.film(folder + "_slots", frame, 1);
					context.waitTick();
				}
			}
		}

		frame = 0;
		int most = 0;
		int next = 1;
		List<String> rounds = new ArrayList<>();
		for (int tick = 0; tick < 1500 && context.computeOnClient(minecraft -> Fight2D.active()); tick++) {
			float[] now = server(player -> {
				Match2D match = DuelManager.match(player);
				if (match == null) {
					return null;
				}
				SpellEngine.state(player).power = 1.7F; // get through it a bit quicker
				CasterState theirs = SpellEngine.state(match.foe(player));
				CasterState mine = SpellEngine.state(player);
				return new float[] {(float) (match.foe(player).getX() - player.getX()), theirs.comboHits, match.phase().ordinal(), mine.strikeStep, mine.hitConfirm};
			});
			if (now == null) {
				break;
			}
			most = Math.max(most, (int) now[1]);
			boolean fight = now[2] == Match2D.Phase.FIGHT.ordinal() || now[2] == Match2D.Phase.FINISH.ordinal();
			hands.walk(!fight || Math.abs(now[0]) < 2.1 ? 0 : now[0] > 0 ? 1 : -1);
			boolean near = fight && Math.abs(now[0]) < 2.9;
			hands.strike(near && now[3] < 3 && tick % 6 == 0);
			if (near && now[3] >= 3 && tick % 6 == 3) {
				hands.slot(next = (next + 1) % 4, true);
			} else if (tick % 6 == 5) {
				for (int slot = 0; slot < 4; slot++) {
					hands.slot(slot, false);
				}
			}
			if (tick % film.step == 0) {
				frame = film.film(folder, frame, 1);
			}
			context.waitTick();
		}
		hands.walk(0);
		hands.strike(false);
		context.waitTicks(30);
		check(most >= 3, "strings and spells join up into combos: best was " + most);
		check(!context.computeOnClient(minecraft -> Fight2D.active()), "the match ends by itself");
		check(server(player -> player.level() == player.level().getServer().overworld()), "and the player goes home");
		if (controller) {
			check(((FakePad) hands).rumbles > 0, "the controller rumbled " + ((FakePad) hands).rumbles + " times");
		}
	}

	/** The controller outside 2D: ordinary controls, with the spells behind one held button. */
	void padIn3d() {
		film.resize();
		learn();
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		context.waitTicks(10);
		FakePad pad = FakePad.plugIn();
		TrainingDummy[] dummy = {null};
		server(player -> dummy[0] = flopfleee.projectmagus.item.DummyItem.place(player.level(), new net.minecraft.world.phys.Vec3(0.5, -60, 3), 180));
		context.waitTicks(10);
		int before = dummy[0].hits();
		press(pad, Buttons.RIGHT_TRIGGER);
		context.waitTicks(12);
		check(server(player -> dummy[0].hits()) == before + 1, "RT strikes");
		int slot = server(player -> player.getInventory().getSelectedSlot());
		pad.hold(Buttons.LEFT_BUMPER, true);
		context.waitTicks(3);
		film.film("pad3d", 0, 1);
		press(pad, Buttons.X);
		Spell cast = server(player -> SpellEngine.state(player).casting);
		check(cast == BOOK[0], "LB + X casts the first spell, and got " + cast);
		context.waitTicks(40);
		press(pad, Buttons.DPAD_UP);
		cast = server(player -> SpellEngine.state(player).casting);
		context.waitTicks(30);
		check(cast == BOOK[5] || server(player -> SpellEngine.state(player).cooldowns[BOOK[5].ordinal()]) > 0, "LB + D-pad up casts the sixth");
		pad.hold(Buttons.LEFT_BUMPER, false);
		context.waitTicks(4);
		check(server(player -> player.getInventory().getSelectedSlot()) == slot, "using LB for spells leaves the hotbar alone");
		press(pad, Buttons.LEFT_BUMPER);
		context.waitTicks(4);
		check(server(player -> player.getInventory().getSelectedSlot()) == (slot + 8) % 9, "a tap of LB still scrolls the hotbar");
		check(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "nothing has opened by accident");
		pad.hold(Buttons.LEFT_BUMPER, true);
		context.waitTicks(2);
		press(pad, Buttons.SELECT);
		pad.hold(Buttons.LEFT_BUMPER, false);
		context.waitTicks(5);
		check(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof flopfleee.projectmagus.client.hud.GrimoireScreen), "LB + Select opens the grimoire");
		film.film("pad3d", 1, 1);
		context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
	}

	private void press(FakePad pad, int button) {
		pad.hold(button, true);
		context.waitTicks(2);
		pad.hold(button, false);
		context.waitTick();
	}
}
