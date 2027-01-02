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
import flopfleee.projectmagus.magic.Strikes;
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
	private FakePad plugged;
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
		private final boolean[] held = new boolean[5];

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

		void block(boolean on) {
			if (held[4] != on) {
				held[4] = on;
				if (on) {
					context.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
				} else {
					context.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
				}
			}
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
		java.util.Map<String, Integer> tally = new java.util.TreeMap<>();
		int[] route = {1, 3, 0, 2}; // Astral Palm, Phoenix Rise, Ember Lash, Meteor Dive
		int nextStrike = 0;
		int nextCast = 0;
		int guard = 0;
		boolean defended = false;
		boolean crouchBlock = false;
		int opener = 0;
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
						mine.breaker, match.round(), match.wins(match.left()), match.wins(match.right()), mine.casting != null ? 1 : 0, mine.comboHits, match.left().getHealth(), match.right().getHealth(),
						theirs.strike != null ? theirs.strike.height.ordinal() : theirs.casting != null && theirs.casting.height() != null ? theirs.casting.height().ordinal() : -1,
						theirs.guardTicks > 0 ? theirs.guardLow ? 2 : 1 : 0, mine.grabbedBy != null ? 1 : 0};
			});
			if (now == null) {
				break;
			}
			most = Math.max(most, (int) Math.max(now[5], now[11]));
			if (now[1] == Match2D.Phase.FIGHT.ordinal()) {
				String did = server(player -> {
					Match2D match = DuelManager.match(player);
					if (match == null) {
						return "";
					}
					String all = "";
					for (LivingEntity mage : new LivingEntity[] {match.left(), match.right()}) {
						CasterState mine = SpellEngine.state(mage);
						all += (mine.strike != null && mine.strikeTick == 1 ? mine.strike + " " : "") + (mine.casting != null && mine.castTick == 1 ? "spell " : "") + (mine.guardPose == -1 && mine.guardPoseTicks == 8 ? "blocked " : "");
					}
					return all;
				});
				for (String one : did.split(" ")) {
					if (!one.isEmpty()) {
						tally.merge(one, 1, Integer::sum);
					}
				}
				tally.merge(Math.abs(now[0]) < 3.5 ? "near" : "far", 1, Integer::sum);
			}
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
				if (now[14] < 0) {
					defended = false;
				} else if (fight && !defended && !combo && !busy) {
					// They have started something: reflect it, guard, or jump.
					defended = true;
					double choice = random.nextDouble();
					if (choice < 0.35 && ready[7]) {
						keys.slot(7, true);
					} else if (choice < 0.8) {
						guard = 14;
						crouchBlock = now[14] == flopfleee.projectmagus.magic.Height.LOW.ordinal() != random.nextInt(6) < 1;
					} else if (choice < 0.85) {
						keys.jump(true);
					}
				} else {
					keys.jump(false);
				}
				guard--;
				keys.block(guard > 0);
				if (guard > 0) {
					keys.crouch(crouchBlock);
				} else if (guard > -3) {
					keys.crouch(false);
				}
				if (now[16] > 0 && random.nextInt(5) == 0) {
					keys.strike(true); // break the throw
				}
				if (fight && now[4] > 4 && now[11] >= 4 && now[6] >= SpellEngine.BREAKER_FULL) {
					context.getInput().pressKey(MagusKeys.BREAKER);
				}
				boolean near = fight && apart < 2.9;
				if (opener != 0 && (!near || busy || combo || guard > 0)) {
					opener = 0; // that chance has gone
					keys.crouch(false);
				}
				if (opener == 0) {
					keys.walk(!fight || guard > 0 || apart < 2 ? 0 : now[0] > 0 ? 1 : -1);
				}
				if (guard <= 0 && !busy) {
					if (near && now[2] < 3 && tick >= nextStrike) {
						if (!combo && opener == 0) {
							// Pick a way in, set the keys for it, and press a tick later.
							opener = now[15] == 1 ? 1 + random.nextInt(3) : now[15] == 2 ? 3 + random.nextInt(2) : random.nextInt(7);
							keys.crouch(opener == 1 || opener == 2 || opener == 5);
							keys.walk(opener == 2 || opener == 4 ? now[0] > 0 ? -1 : 1 : opener == 5 ? now[0] > 0 ? 1 : -1 : 0);
							keys.block(opener == 3);
							nextStrike = tick + 1;
							if (opener == 0) {
								opener = 6;
							}
						} else {
							nextStrike = tick + (opener > 0 ? 10 : 6);
							opener = 0;
							keys.strike(true);
							guard = Math.min(guard, 0);
						}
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
			if (smooth > 0) {
				frame = film.film(name, frame, smooth);
			}
			context.waitTick();
		}
		keys.block(false);
		System.out.println("ARENA tally " + tally + " best combo " + most);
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
			if (i % 10 == 5 && context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof flopfleee.projectmagus.client.arena.SelectScreen)) {
				if (flopfleee.projectmagus.client.arena.Pad.current.inUse() && plugged != null) {
					plugged.hold(Buttons.A, true);
					context.waitTicks(2);
					plugged.hold(Buttons.A, false);
				} else {
					context.runOnClient(minecraft -> flopfleee.projectmagus.client.arena.SelectScreen.pad('A'));
				}
			}
			context.waitTick();
		}
		throw new AssertionError("never got to " + wanted + ", still " + phase() + " on " + context.computeOnClient(minecraft -> String.valueOf(minecraft.gui.screen()) + " pad " + flopfleee.projectmagus.client.arena.Pad.current.inUse()) + " " + server(player -> DuelManager.match(player).select() == null ? "no select" : DuelManager.match(player).select().told() + ""));
	}

	/** Plays a match by the rules a beginner would: walk up, string, spell, back off. */
	void play(boolean controller) {
		film.resize();
		learn();
		Hands hands = controller ? plugged = FakePad.plugIn() : new Keys();
		if (controller) {
			plugged.context = context;
		}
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
			server(player -> {
				DuelManager.match(player).muzzle();
				return null;
			});
			context.waitTicks(50);
			for (int slot : new int[] {4, 0}) {
				// With the D-pad this time, one direction after another, the way that a thumb does it.
				FakePad thumb = (FakePad) hands;
				for (char way : flopfleee.projectmagus.magic.Notation.motion(BOOK[slot]).toCharArray()) {
					int press = way == 'D' ? Buttons.DPAD_DOWN : way == 'F' == context.computeOnClient(minecraft -> Fight2D.leansRight()) ? Buttons.DPAD_RIGHT : Buttons.DPAD_LEFT;
					thumb.hold(press, true);
					context.waitTicks(2);
					thumb.hold(press, false);
				}
				int limb = FakePad.limb(flopfleee.projectmagus.magic.Notation.button(BOOK[slot]));
				thumb.hold(limb, true);
				context.waitTicks(2);
				thumb.hold(limb, false);
				Spell cast = server(player -> SpellEngine.state(player).casting);
				check(cast == BOOK[slot], "slot " + (slot + 1) + " casts " + BOOK[slot] + ", and got " + cast);
				for (int i = 0; i < 40; i++) {
					frame = film.film(folder + "_slots", frame, 1);
					context.waitTick();
				}
			}
		}

		if (controller) {
			// A button for each hand and each foot.
			for (int limb = 1; limb <= 4; limb++) {
				context.waitTicks(24);
				press((FakePad) hands, FakePad.limb(limb));
				var kind = server(player -> SpellEngine.state(player).strike);
				var wanted = new flopfleee.projectmagus.magic.Strikes.Kind[] {flopfleee.projectmagus.magic.Strikes.Kind.JAB, flopfleee.projectmagus.magic.Strikes.Kind.CROSS, flopfleee.projectmagus.magic.Strikes.Kind.KICK, flopfleee.projectmagus.magic.Strikes.Kind.ROUNDHOUSE}[limb - 1];
				check(kind == wanted, limb + " is a " + wanted + ", and got " + kind);
				for (int i = 0; i < 10; i++) {
					frame = film.film(folder + "_limbs", frame, 1);
					context.waitTick();
				}
			}
			server(player -> {
				player.teleportTo(player.level(), DuelManager.match(player).stage().centre().x - 7, player.getY(), player.getZ(), java.util.Set.of(), -90, 0, false);
				SpellEngine.state(player).stamina = 200;
				return null;
			});
			context.waitTicks(8);
			press((FakePad) hands, Buttons.RIGHT_BUMPER);
			context.waitTicks(30);
			check(server(player -> DuelManager.match(player).propsLeft()) == 1, "RB throws what is there");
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

	/** Every new strike and both blocks, side on, with real keys, against someone who blocks as told. */
	void heights() {
		film.resize();
		learn();
		world.getServer().runCommand("execute as @p at @s run magus 2d easy temple");
		until(Match2D.Phase.FIGHT, 260);
		film.resize();
		Keys keys = new Keys();
		String[] names = {"poke", "sweep", "uppercut", "overhead", "jump", "throw", "poke_blocked", "overhead_blocked", "jab_ducked", "me_block", "me_block_low"};
		for (String name : names) {
			// Null means they just stand there.
			Boolean theirs = switch (name) {
				case "poke", "sweep", "throw", "overhead_blocked" -> false;
				case "overhead", "jump", "poke_blocked", "jab_ducked" -> true;
				default -> null;
			};
			server(player -> {
				Match2D match = DuelManager.match(player);
				match.muzzle();
				LivingEntity foe = match.foe(player);
				SpellEngine.renew(player);
				SpellEngine.renew(foe);
				SpellEngine.state(player).inArena = true;
				SpellEngine.state(player).forcedTarget = foe;
				foe.setHealth(40);
				player.setHealth(40);
				Marks.put(player, foe);
				return null;
			});
			context.waitTicks(12);
			frame = 0;
			String kind = "none";
			for (int tick = 0; tick < 46; tick++) {
				server(player -> {
					CasterState state = SpellEngine.state(DuelManager.match(player).foe(player));
					if (theirs != null && state.comboHits == 0 && state.grabbedBy == null) {
						state.guardTicks = 3;
						state.guardLow = theirs;
					}
					return null;
				});
				if (tick == 6) {
					switch (name) {
						case "poke", "poke_blocked" -> keys.crouch(true);
						case "sweep" -> {
							keys.crouch(true);
							keys.walk(-1);
						}
						case "uppercut" -> {
							keys.crouch(true);
							keys.walk(1);
						}
						case "overhead", "overhead_blocked" -> keys.walk(-1);
						case "jump" -> keys.jump(true);
						case "throw", "me_block" -> keys.block(true);
						case "me_block_low" -> {
							keys.crouch(true);
							keys.block(true);
						}
						default -> {
						}
					}
				}
				if (tick == (name.equals("jump") ? 13 : 8) && !name.startsWith("me_")) {
					keys.strike(true);
				}
				if (tick == 10) {
					String now = server(player -> String.valueOf(SpellEngine.state(player).strike));
					kind = now;
					keys.walk(0);
					keys.jump(false);
					if (!name.startsWith("me_")) {
						keys.crouch(false);
						keys.block(false);
					}
				}
				if (name.startsWith("me_") && tick == 20) {
					boolean low = name.endsWith("low");
					server(player -> {
						Match2D match = DuelManager.match(player);
						var foe = match.foe(player);
						flopfleee.projectmagus.duel.DuelManager.turn(foe, player);
						return Strikes.press(foe, !low, low, false);
					});
				}
				frame = film.film("heights_" + name, frame, 1);
				context.waitTick();
			}
			keys.crouch(false);
			keys.block(false);
			float mine = server(player -> player.getHealth());
			float foes = server(player -> DuelManager.match(player).foe(player).getHealth());
			System.out.println("ARENA heights " + name + ": threw " + kind + ", health " + mine + " / " + foes);
			switch (name) {
				case "poke", "sweep", "uppercut", "overhead", "jump", "throw" -> check(foes < 40, name + " gets through");
				case "poke_blocked", "overhead_blocked", "jab_ducked" -> check(foes == 40, name + " does nothing");
				default -> check(mine == 40, name + " stops it");
			}
		}
		world.getServer().runCommand("execute as @p at @s run magus 2d stop");
	}

	/** The practice stage, driven the way a player would: number keys, a string, and a dummy that hits back. */
	void practice() {
		film.resize();
		learn();
		Keys keys = new Keys();
		world.getServer().runCommand("execute as @p at @s run magus 2d dummy temple");
		until(Match2D.Phase.FIGHT, 260);
		film.resize();
		context.waitTicks(20);
		frame = film.film("practice", 0, 1);
		for (int i = 0; i < 60 && server(player -> DuelManager.match(player).foe(player).distanceTo(player)) > 1.9; i++) {
			keys.walk(1);
			context.waitTick();
		}
		keys.walk(0);
		context.waitTicks(4);
		for (int tick = 0; tick < 40; tick++) {
			if (tick % 5 == 0 && tick < 20) {
				keys.strike(true);
			}
			if (tick == 18) {
				keys.slot(1, true);
			}
			if (tick % 6 == 4) {
				frame = film.film("practice", frame, 1);
			}
			context.waitTick();
		}
		int[] combo = server(player -> DuelManager.match(player).practiceCombo());
		check(combo[0] >= 4 && combo[1] == 0, "a string into Astral Palm counts as " + combo[0] + " hits with a gap of " + combo[1]);
		context.waitTicks(80);
		check(server(player -> DuelManager.match(player).foe(player).getHealth()) == 40, "the dummy heals");
		int[] numbers = {com.mojang.blaze3d.platform.InputConstants.KEY_2, com.mojang.blaze3d.platform.InputConstants.KEY_3, com.mojang.blaze3d.platform.InputConstants.KEY_5, com.mojang.blaze3d.platform.InputConstants.KEY_6};
		int[] drills = {1, 2, 4, 5};
		for (int i = 0; i < numbers.length; i++) {
			int drill = drills[i];
			context.getInput().pressKey(numbers[i]);
			context.waitTicks(12);
			check(context.computeOnClient(minecraft -> Fight2D.practice.drill()) == drill, "number " + (drill + 1) + " picks it");
			frame = film.film("practice", frame, 1);
		}
		float before = 40;
		boolean hurt = false;
		for (int tick = 0; tick < 160 && !hurt; tick++) {
			hurt = server(player -> player.getHealth()) < before;
			context.waitTick();
		}
		check(hurt, "told to attack, it does");
		frame = film.film("practice", frame, 1);
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_7);
		context.waitTicks(6);
		check(server(player -> DuelManager.match(player).foe(player).distanceTo(player)) > 6, "7 starts over");
		frame = film.film("practice", frame, 1);
		FakePad pad = FakePad.plugIn();
		press(pad, Buttons.SELECT);
		context.waitTicks(6);
		check(context.computeOnClient(minecraft -> Fight2D.practice.drill()) == 0, "Select goes on to the next, round to the first");
		world.getServer().runCommand("execute as @p at @s run magus 2d stop");
		context.waitTicks(20);
		check(!context.computeOnClient(minecraft -> Fight2D.active()), "and stop leaves");
	}

	private float[] ring() {
		return server(player -> {
			LivingEntity foe = DuelManager.match(player).foe(player);
			CasterState mine = SpellEngine.state(player);
			CasterState theirs = SpellEngine.state(foe);
			return new float[] {(float) (player.getX() - foe.getX()), (float) (player.getY() - DuelManager.match(player).stage().centre().y), mine.stamina, mine.meter, mine.fall.ordinal(), theirs.fall.ordinal(), theirs.tumbling ? 1 : 0, player.isSprinting() ? 1 : 0, foe.getHealth(), mine.tumbling ? 1 : 0, mine.superTick};
		});
	}

	private void marks(double gap) {
		server(player -> {
			var match = DuelManager.match(player);
			var centre = match.stage().centre();
			player.teleportTo(player.level(), centre.x - gap / 2, centre.y, centre.z, java.util.Set.of(), -90, 0, false);
			match.foe(player).setPos(centre.x + gap / 2, centre.y, centre.z);
			match.foe(player).setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			return null;
		});
		context.waitTicks(10);
	}

	private void shoot(String folder, int ticks) {
		for (int i = 0; i < ticks; i++) {
			if (i % film.step == 0) {
				frame = film.film(folder, frame, 1);
			}
			context.waitTick();
		}
	}

	/** Everything a player can do in the ring besides hit people, with real keys. */
	void ringcraft() {
		film.resize();
		learn();
		world.getServer().runCommand("item replace entity @p hotbar.1 with minecraft:crafting_table");
		world.getServer().runCommand("item replace entity @p armor.chest with minecraft:golden_chestplate");
		Keys keys = new Keys();
		world.getServer().runCommand("execute as @p at @s run magus 2d dummy " + System.getProperty("magus.theme", "temple"));
		until(Match2D.Phase.FIGHT, 260);
		film.resize();
		context.waitTicks(20);

		// No items, and no inventory.
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_2);
		context.waitTicks(4);
		check(context.computeOnClient(minecraft -> minecraft.player.getMainHandItem().isEmpty() && minecraft.player.getInventory().isEmpty()), "nothing in the hand on 2");
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
		context.waitTicks(4);
		check(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "the inventory key opens nothing");
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_1);
		context.waitTicks(4);

		// Speed.
		marks(12);
		float before = ring()[0];
		keys.walk(1);
		context.waitTicks(20);
		float walked = ring()[0] - before;
		keys.walk(0);
		marks(16);
		before = ring()[0];
		keys.walk(1);
		context.waitTicks(2);
		keys.walk(0);
		context.waitTicks(2);
		keys.walk(1);
		context.waitTicks(6);
		float dashed = ring()[0] - before;
		context.waitTicks(11);
		float[] run = ring();
		keys.walk(0);
		check(walked > 4.6 && walked < 6.5, "walks at " + walked + " blocks a second");
		check(dashed > 2.4, "a double tap dashes: " + dashed);
		check(run[7] == 1 && run[2] < 200, "and held, runs, on stamina: " + run[2] + ", " + (run[0] - before) + " blocks");
		context.waitTicks(20);
		marks(4);
		keys.walk(-1);
		context.waitTicks(2);
		keys.walk(0);
		context.waitTicks(2);
		keys.walk(-1);
		context.waitTicks(2);
		keys.walk(0);
		context.waitTicks(8);
		check(ring()[0] < -5.2, "two taps back is a dash back: " + ring()[0]);

		// Bumping into them, and then going over.
		marks(3);
		keys.walk(1);
		context.waitTicks(14);
		check(ring()[0] < -0.4, "can't walk through them: " + ring()[0]);
		keys.walk(0);
		frame = 0;
		marks(1.8);
		keys.walk(1);
		keys.jump(true);
		float high = 0;
		for (int i = 0; i < 16; i++) {
			high = Math.max(high, ring()[1]);
			frame = film.film("ring_jump", frame, 1);
			context.waitTick();
			if (i == 4) {
				keys.jump(false);
			}
		}
		keys.walk(0);
		context.waitTicks(4);
		check(high > 1.9 && ring()[0] > 0.7, "jumps over them, " + high + " up, to " + ring()[0]);

		// Off their feet and back up.
		frame = 0;
		marks(1.8);
		keys.crouch(true);
		keys.walk(-1);
		context.waitTicks(2);
		keys.strike(true);
		context.waitTicks(3);
		keys.walk(0);
		keys.crouch(false);
		boolean down = false;
		for (int i = 0; i < 44; i++) {
			down |= ring()[5] == 1;
			frame = film.film("ring_sweep", frame, 1);
			context.waitTick();
		}
		check(down, "a sweep puts them on the floor");
		context.waitTicks(20);

		// And me: a roll, then staying down.
		for (boolean roll : new boolean[] {true, false}) {
			frame = 0;
			marks(2);
			server(player -> {
				var foe = DuelManager.match(player).foe(player);
				SpellEngine.strike(foe, player, foe, "strike", 2, new net.minecraft.world.phys.Vec3(-0.25, 0.42, 0));
				SpellEngine.stagger(player, 8);
				return null;
			});
			String trace = "";
			int rolled = 0;
			int lying = 0;
			for (int i = 0; i < 50; i++) {
				float[] now = ring();
				rolled += now[4] == 3 ? 1 : 0;
				lying += now[4] == 1 ? 1 : 0;
				trace += (int) now[4] + (now[9] == 1 ? "t" : "") + String.format("%.1f ", now[1]);
				if (roll && now[9] == 1 && now[1] < 0.8 && i > 5) {
					keys.strike(true);
				}
				keys.crouch(!roll && i < 40);
				frame = film.film(roll ? "ring_roll" : "ring_delay", frame, 1);
				context.waitTick();
			}
			keys.crouch(false);
			check(roll ? rolled > 5 && lying == 0 : lying > 18, roll ? "strike on landing rolls " + trace : "crouch stays down, for " + lying);
			context.waitTicks(20);
		}

		// The furniture, the wall and the super.
		frame = 0;
		server(player -> {
			var match = DuelManager.match(player);
			player.teleportTo(player.level(), match.stage().centre().x - 7, player.getY(), player.getZ(), java.util.Set.of(), -90, 0, false);
			match.foe(player).setPos(match.stage().centre().x - 1, match.stage().centre().y, match.stage().centre().z);
			return null;
		});
		context.waitTicks(12);
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
		float least = 40;
		for (int i = 0; i < 40; i++) {
			least = Math.min(least, ring()[8]);
			frame = film.film("ring_throw", frame, 1);
			context.waitTick();
		}
		check(least < 38, "E throws what is there: " + least);
		context.waitTicks(40);
		frame = 0;
		server(player -> {
			var match = DuelManager.match(player);
			player.teleportTo(player.level(), match.stage().centre().x - 12.8, player.getY(), player.getZ(), java.util.Set.of(), -90, 0, false);
			match.foe(player).setPos(match.stage().centre().x - 10.5, match.stage().centre().y, match.stage().centre().z);
			return null;
		});
		context.waitTicks(12);
		context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_E);
		shoot("ring_wall", 24);
		check(ring()[0] > 1, "E with your back to the wall goes right over them: " + ring()[0]);
		context.waitTicks(30);
		frame = 0;
		marks(2.4);
		context.getInput().pressKey(MagusKeys.BREAKER);
		context.waitTicks(3);
		check(ring()[10] > 0, "the breaker key is a super when there is nothing to break");
		least = 40;
		for (int i = 0; i < 104; i++) {
			least = Math.min(least, ring()[8]);
			if (i % 2 == 0) {
				frame = film.film("ring_super", frame, 1);
			}
			context.waitTick();
		}
		check(least < 32, "and it hurts: " + least);
		check(ring()[10] == 0 && ring()[4] == 0, "and it ends");

		// The long combo, in here.
		context.waitTicks(30);
		int[] route = {-1, 1, -1, 3, -1, 0, 2};
		String all = "";
		int most = 0;
		for (int go = 0; go < 4; go++) {
			frame = 0;
			marks(2 + go * 0.3);
			context.waitTicks(30);
			int next = 0;
			int best = 0;
			boolean armed = true;
			for (int tick = 0; tick < 130; tick++) {
				int[] now = server(player -> {
					CasterState state = SpellEngine.state(player);
					return new int[] {SpellEngine.state(DuelManager.match(player).foe(player)).comboHits, Strikes.step(state), state.casting == null ? -1 : state.casting.ordinal()};
				});
				best = Math.max(best, now[0]);
				if (next < route.length && tick % 3 == 0) {
					if (route[next] < 0) {
						armed |= now[1] < Strikes.STRING;
						if (armed && now[1] >= Strikes.STRING) {
							armed = false;
							next++;
						} else {
							keys.strike(true);
						}
					}
					if (next < route.length && route[next] >= 0) {
						if (now[2] == BOOK[route[next]].ordinal()) {
							next++;
						} else {
							context.getInput().pressKey(MagusKeys.SLOTS[route[next]]);
						}
					}
				}
				if (go == 0 && tick % 2 == 0) {
					frame = film.film("ring_combo", frame, 1);
				}
				context.waitTick();
			}
			all += best + " (step " + next + ") ";
			most = Math.max(most, best);
		}
		System.out.println("ARENA long combo in 2D: " + all);
		check(most >= 10, "a ten hit combo is still there in 2D: " + all);
		world.getServer().runCommand("execute as @p at @s run magus 2d stop");
		context.waitTicks(30);
		check(server(player -> player.getInventory().getItem(1).is(net.minecraft.world.item.Items.CRAFTING_TABLE) && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.GOLDEN_CHESTPLATE)), "and your things are back afterwards");
	}

	/** The combo in the README, with real clicks and keys on a training dummy, a few times over. */
	void longCombo() {
		film.resize();
		learn();
		int[] route = {-1, 1, -1, 3, -1, 0, 2};
		int good = 0;
		String all = "";
		for (int go = 0; go < 6; go++) {
			TrainingDummy[] dummy = {null};
			world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
			double gap = 2 + go * 0.4;
			server(player -> {
				player.level().getEntities(flopfleee.projectmagus.entity.MagusEntities.TRAINING_DUMMY, e -> true).forEach(net.minecraft.world.entity.Entity::discard);
				SpellEngine.renew(player);
				return dummy[0] = flopfleee.projectmagus.item.DummyItem.place(player.level(), new net.minecraft.world.phys.Vec3(0.5, -60, 0.5 + gap), 180);
			});
			context.waitTicks(20);
			int next = 0;
			int best = 0;
			boolean armed = true;
			for (int tick = 0; tick < 150; tick++) {
				context.runOnClient(minecraft -> {
					// Keeping the crosshair on them, as a player has to.
					var target = minecraft.level.getEntity(dummy[0].getId());
					if (target != null) {
						minecraft.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
					}
				});
				int[] now = server(player -> {
					CasterState state = SpellEngine.state(player);
					return new int[] {SpellEngine.state(dummy[0]).comboHits, Strikes.step(state), state.casting == null ? -1 : state.casting.ordinal()};
				});
				best = Math.max(best, now[0]);
				if (next < route.length && tick % 3 == 0) {
					if (route[next] < 0) {
						armed |= now[1] < Strikes.STRING;
						if (armed && now[1] >= Strikes.STRING) {
							armed = false;
							next++;
						} else {
							context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
						}
					}
					if (next < route.length && route[next] >= 0) {
						if (now[2] == BOOK[route[next]].ordinal()) {
							next++;
						} else {
							context.getInput().pressKey(MagusKeys.SLOTS[route[next]]);
						}
					}
				}
				context.waitTick();
			}
			good += best >= 13 ? 1 : 0;
			all += best + " ";
		}
		check(good >= 5, "the thirteen hit combo still works: " + all);
	}

	private static final class Marks {
		static void put(ServerPlayer player, LivingEntity foe) {
			player.teleportTo(player.level(), DuelManager.match(player).stage().centre().x - 0.9, player.getY(), player.getZ(), java.util.Set.of(), -90, 0, false);
			foe.setPos(DuelManager.match(player).stage().centre().x + 0.9, DuelManager.match(player).stage().centre().y, player.getZ());
			foe.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			DuelManager.turn(foe, player);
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
		pad.hold(Buttons.LEFT_TRIGGER, true);
		context.waitTicks(4);
		check(!server(player -> SpellEngine.state(player).blocking), "LT does not block with only a dummy about");
		pad.hold(Buttons.LEFT_TRIGGER, false);
		LivingEntity mage = server(player -> DuelManager.spawnMage(player.level(), new net.minecraft.world.phys.Vec3(0.5, -60, 6), 180, "ember_adept", net.minecraft.network.chat.Component.literal("Foe")));
		context.waitTicks(6);
		pad.hold(Buttons.LEFT_TRIGGER, true);
		context.waitTicks(4);
		check(server(player -> SpellEngine.state(player).blocking), "but does with another mage there");
		pad.hold(Buttons.LEFT_TRIGGER, false);
		context.waitTicks(3);
		check(!server(player -> SpellEngine.state(player).blocking), "and stops when let go");
		server(player -> {
			mage.discard();
			return null;
		});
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
