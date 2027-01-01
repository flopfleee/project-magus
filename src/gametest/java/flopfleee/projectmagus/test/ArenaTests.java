package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.Difficulty;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.Match2D;
import flopfleee.projectmagus.duel.ReturnTicket;
import flopfleee.projectmagus.duel.Stage;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** 2D matches: getting there, rounds, winning, and getting home again. */
public class ArenaTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static ServerPlayer player(GameTestHelper helper, double x) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(x, 1, 10.5));
		player.setGameMode(GameType.SURVIVAL);
		return player;
	}

	/** Nobody is really there to say the stage has loaded. */
	static void loaded(ServerPlayer player) {
		if (!player.connection.hasClientLoaded()) {
			player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		}
	}

	/** One blow that would kill anybody. */
	private static void fell(LivingEntity by, LivingEntity victim) {
		victim.hurtServer((net.minecraft.server.level.ServerLevel) victim.level(), by.damageSources().mobAttack(by), 500);
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	@GameTest(maxTicks = 900, structure = ARENA)
	public void aWholeMatch(GameTestHelper helper) {
		ServerPlayer player = player(helper, 8.5);
		Vec3 home = player.position();
		player.setHealth(13);
		player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(Items.DIAMOND_SWORD));
		player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 3));
		Match2D[] match = {null};
		boolean[] seen = new boolean[Match2D.Phase.values().length];
		boolean[] dropped = {false};
		boolean[] down = {false};
		helper.runAtTickTime(2, () -> {
			match[0] = Match2D.versus(player, Difficulty.EASY, Stage.Theme.TEMPLE);
			check(helper, match[0] != null, "there should be a stage to fight on");
			check(helper, player.level().dimension().equals(Stage.DIMENSION), "should have been taken to the stage");
			check(helper, player.getMaxHealth() == 40 && player.getHealth() == 40, "both should have forty health, not " + player.getHealth());
		});
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			loaded(player);
			if (DuelManager.match(player) == null) {
				check(helper, down[0], "the loser of the first round should have hit the floor");
				check(helper, seen[Match2D.Phase.FINISH.ordinal()] && seen[Match2D.Phase.FINISHER.ordinal()] && seen[Match2D.Phase.OVER.ordinal()], "the match should have ended with a finisher");
				check(helper, player.level() == helper.getLevel() && player.position().distanceTo(home) < 0.6, "should be back home, not at " + player.position());
				check(helper, player.getHealth() == 13 && player.getMaxHealth() == 20, "health should be as it was, not " + player.getHealth() + "/" + player.getMaxHealth());
				check(helper, player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !ReturnTicket.has(player), "should be back in survival with no ticket left");
				check(helper, !SpellEngine.state(player).inArena && !SpellEngine.state(player).held, "should be free to move");
				check(helper, player.getInventory().getItem(20).is(Items.DIAMOND) && player.getInventory().getItem(20).getCount() == 3 && player.getMainHandItem().is(Items.DIAMOND_SWORD), "everything should be back in its slot");
				check(helper, player.getInventory().countItem(Items.EMERALD) == 2, "a dropped item should come home too");
				match[0] = null;
				leave(helper, player);
				helper.succeed();
				return;
			}
			if (!seen[m.phase().ordinal()]) {
				seen[m.phase().ordinal()] = true;
			}
			LivingEntity rival = m.foe(player);
			check(helper, Math.abs(rival.getZ() - m.stage().centre().z) < 0.8, "the rival left the line: " + rival.position());
			if (m.phase() == Match2D.Phase.INTRO) {
				check(helper, !Strikes.press(player, false, false, false) && !SpellEngine.tryCast(rival, Spell.EMBER_LASH, Vec3.ZERO), "nobody may start early");
			}
			if (m.phase() == Match2D.Phase.FIGHT) {
				if (!dropped[0]) {
					dropped[0] = true;
					check(helper, player.getInventory().isEmpty() && player.getMainHandItem().isEmpty(), "nothing should come into the ring");
					player.drop(new ItemStack(Items.EMERALD, 2), true, net.minecraft.util.Prediction.SERVER_ONLY);
				}
				fell(player, rival);
				check(helper, rival.isAlive() && m.wins(player) == m.round(), "that should have won the round");
				if (m.round() == 1) {
					SpellEngine.launch(player, rival, new Vec3(0.2, 0.5, 0)); // as the blow that did it would
				}
			} else if (m.phase() == Match2D.Phase.KNOCKOUT) {
				var fall = SpellEngine.state(rival).fall;
				down[0] |= fall == flopfleee.projectmagus.magic.Ringcraft.Fall.DOWN;
				check(helper, !down[0] || fall == flopfleee.projectmagus.magic.Ringcraft.Fall.DOWN, "beaten, they should stay down");
			} else if (m.phase() == Match2D.Phase.FINISH) {
				fell(player, rival);
				check(helper, m.phase() == Match2D.Phase.FINISHER, "the last hit should set off a finisher, not " + m.phase());
			}
		});
	}

	@GameTest(maxTicks = 400, structure = ARENA)
	public void theClockDecides(GameTestHelper helper) {
		ServerPlayer player = player(helper, 8.5);
		Match2D[] match = {null};
		int[] stage = {0};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(player, Difficulty.EASY, Stage.Theme.PEAK));
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			loaded(player);
			if (stage[0] == 0 && m.phase() == Match2D.Phase.FIGHT) {
				m.foe(player).setHealth(20);
				m.runDownTheClock();
				stage[0] = 1;
			} else if (stage[0] == 1 && m.phase() == Match2D.Phase.KNOCKOUT) {
				check(helper, m.wins(player) == 1 && m.wins(m.foe(player)) == 0, "the healthier one should win on time");
				stage[0] = 2;
			} else if (stage[0] == 2 && m.phase() == Match2D.Phase.INTRO) {
				check(helper, m.round() == 2 && m.foe(player).getHealth() == 40, "round two should start fresh");
				match[0] = null;
				DuelManager.stopInvolving(player);
				check(helper, player.level() == helper.getLevel(), "stopping should send them home");
				leave(helper, player);
				helper.succeed();
			}
		});
	}

	@GameTest(maxTicks = 500, structure = ARENA)
	public void twoPlayers(GameTestHelper helper) {
		ServerPlayer one = player(helper, 6.5);
		ServerPlayer two = player(helper, 12.5);
		Vec3 home = two.position();
		Spellbook.set(one, Spellbook.of(one).learn(Spell.EMBER_LASH));
		Match2D[] match = {null};
		int[] stage = {0};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(one, two, Stage.Theme.FORGE, false));
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			loaded(one);
			loaded(two);
			if (stage[0] == 0 && m.phase() == Match2D.Phase.FIGHT) {
				check(helper, one.getX() < two.getX() && Math.abs(one.getZ() - two.getZ()) < 0.01, "should face each other along one line");
				check(helper, !SpellEngine.tryCast(two, Spell.EMBER_LASH, Vec3.ZERO), "spells still have to be learnt");
				check(helper, SpellEngine.tryCast(one, Spell.EMBER_LASH, Vec3.ZERO), "should be free to cast");
				two.teleportTo(two.getX(), two.getY(), two.getZ() + 3);
				stage[0] = 1;
			} else if (stage[0] >= 1 && stage[0]++ == 4) {
				check(helper, Math.abs(two.getZ() - m.stage().centre().z) < 0.01, "straying should put you back on the line");
				leave(helper, one); // walks out
			} else if (stage[0] > 4 && DuelManager.match(two) == null) {
				check(helper, two.level() == helper.getLevel() && two.position().distanceTo(home) < 0.6, "the one left behind should go home");
				match[0] = null;
				leave(helper, two);
				helper.succeed();
			}
		});
	}

	/** As after a crash: they come back still on the stage, but the match is gone. */
	@GameTest(maxTicks = 200, structure = ARENA)
	public void nobodyIsStranded(GameTestHelper helper) {
		ServerPlayer player = player(helper, 8.5);
		Vec3 home = player.position();
		ReturnTicket[] kept = {null};
		helper.runAtTickTime(2, () -> {
			Match2D.versus(player, Difficulty.EASY, null);
			kept[0] = ReturnTicket.peek(player);
			DuelManager.stopInvolving(player);
			check(helper, player.level() == helper.getLevel(), "should be home");
			var level = player.level().getServer().getLevel(Stage.DIMENSION);
			player.teleportTo(level, 0.5, 64, 0.5, java.util.Set.of(), 0, 0, true);
			player.setGameMode(GameType.ADVENTURE);
			ReturnTicket.restore(player, kept[0]);
		});
		helper.runAtTickTime(4, () -> loaded(player));
		helper.runAtTickTime(12, () -> {
			check(helper, player.level() == helper.getLevel() && player.position().distanceTo(home) < 0.6 && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "should have been sent home from " + player.position());
			leave(helper, player);
			helper.succeed();
		});
	}

	/** The number keys change what the dummy does, it never dies, and nothing about it is worth any levels. */
	@GameTest(maxTicks = 400, structure = ARENA)
	public void practice(GameTestHelper helper) {
		ServerPlayer player = player(helper, 8.5);
		Vec3 home = player.position();
		player.getInventory().setSelectedSlot(7);
		Match2D[] match = {null};
		int[] at = {0};
		helper.runAtTickTime(2, () -> {
			helper.getLevel().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "magus 2d dummy");
			match[0] = DuelManager.match(player);
			check(helper, match[0] != null, "the command should start it");
		});
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			loaded(player);
			if (m.phase() != Match2D.Phase.FIGHT) {
				check(helper, m.phase() == Match2D.Phase.LOADING, "there is no waiting about, but it is " + m.phase());
				return;
			}
			LivingEntity dummy = m.foe(player);
			CasterState theirs = SpellEngine.state(dummy);
			switch (at[0]++) {
				case 2 -> {
					fell(player, dummy);
					check(helper, dummy.isAlive() && m.phase() == Match2D.Phase.FIGHT, "it can't be killed");
				}
				case 40 -> {
					check(helper, dummy.getHealth() == 40, "and should be as good as new, not " + dummy.getHealth());
					player.getInventory().setSelectedSlot(1);
				}
				case 44 -> {
					check(helper, theirs.guardTicks > 0 && !theirs.guardLow, "2 should have it block standing");
					player.getInventory().setSelectedSlot(2);
				}
				case 48 -> {
					check(helper, theirs.guardTicks > 0 && theirs.guardLow, "3 should have it block crouching");
					helper.getLevel().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "magus 2d dummy attack");
					check(helper, DuelManager.match(player) == m && player.getInventory().getSelectedSlot() == 5, "the command should change it without starting again");
				}
				case 200 -> {
					check(helper, dummy.distanceTo(player) < 3.2, "attacking, it should have walked up, not be " + dummy.distanceTo(player) + " away");
					player.getInventory().setSelectedSlot(6);
				}
				case 203 -> {
					check(helper, player.getInventory().getSelectedSlot() == 5 && dummy.distanceTo(player) > 6, "7 should put them back, and keep the drill");
					check(helper, SpellEngine.state(player).practising && SpellEngine.state(player).unbankedXp == 0, "with nothing earned");
					match[0] = null;
					DuelManager.stopInvolving(player);
					check(helper, player.level() == helper.getLevel() && player.position().distanceTo(home) < 0.6 && player.getInventory().getSelectedSlot() == 7, "should be home, with the same item in hand");
					check(helper, !SpellEngine.state(player).practising, "and earning again");
					leave(helper, player);
					helper.succeed();
				}
				default -> {
				}
			}
		});
	}

	/** Two computers fight a real round, and never leave the line or the stage. */
	@GameTest(maxTicks = 1500, structure = ARENA)
	public void computersStayOnTheLine(GameTestHelper helper) {
		ServerPlayer viewer = player(helper, 8.5);
		Match2D[] match = {null};
		float[] hurt = {0};
		int[] busy = {0};
		helper.runAtTickTime(2, () -> match[0] = Match2D.watch(viewer, null));
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			loaded(viewer);
			check(helper, viewer.gameMode.getGameModeForPlayer() == GameType.SPECTATOR, "the viewer only watches");
			LivingEntity a = m.left();
			LivingEntity b = m.right();
			Vec3 centre = m.stage().centre();
			for (LivingEntity mage : new LivingEntity[] {a, b}) {
				// Tests run part-way through a tick, before anyone who was shoved sideways, or dashed at the wall, is put back.
				check(helper, Math.abs(mage.getZ() - centre.z) < 0.8 && Math.abs(mage.getX() - centre.x) < Stage.HALF_WIDTH + 2.5, "out of bounds at " + mage.position().subtract(centre));
			}
			if (m.phase() == Match2D.Phase.FIGHT) {
				busy[0]++;
			}
			hurt[0] = Math.max(hurt[0], 80 - a.getHealth() - b.getHealth());
			if (busy[0] > 0 && m.phase() == Match2D.Phase.KNOCKOUT || busy[0] > 1100) {
				check(helper, hurt[0] > 15, "they hardly touched each other: " + hurt[0]);
				match[0] = null;
				DuelManager.stopInvolving(a);
				leave(helper, viewer);
				helper.succeed();
			}
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA)
	public void everyoneMayFightButOnlyOperatorsMeddle(GameTestHelper helper) {
		ServerPlayer player = player(helper, 8.5);
		helper.runAtTickTime(2, () -> {
			var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
			var root = dispatcher.getRoot().getChild("magus");
			var source = player.createCommandSourceStack();
			check(helper, root.canUse(source) && root.getChild("2d").canUse(source), "anyone should be able to fight in 2D");
			for (String name : new String[] {"learn", "points", "dev", "reload", "stop", "spar", "duel", "respec", "dummy"}) {
				check(helper, !root.getChild(name).canUse(source), "/magus " + name + " should be for operators");
			}
			leave(helper, player);
			helper.succeed();
		});
	}
}
