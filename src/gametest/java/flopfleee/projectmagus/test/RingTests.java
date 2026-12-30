package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.Match2D;
import flopfleee.projectmagus.duel.ReturnTicket;
import flopfleee.projectmagus.duel.Stage;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Ringcraft;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** What only happens in a 2D match: falling over, getting up, stamina, super meter, and leaving your things at the door. */
public class RingTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static final class Bout {
		final GameTestHelper helper;
		ServerPlayer player;
		Match2D match;
		LivingEntity dummy;
		CasterState mine;
		CasterState theirs;
		int time;

		Bout(GameTestHelper helper) {
			this.helper = helper;
		}

		/** Both of them in the middle, this far apart, as good as new. */
		void place(double gap) {
			Vec3 centre = match.stage().centre();
			player.teleportTo(player.level(), centre.x - gap / 2, centre.y, centre.z, java.util.Set.of(), -90, 0, false);
			dummy.setPos(centre.x + gap / 2, centre.y, centre.z);
			dummy.setDeltaMovement(Vec3.ZERO);
			player.setOnGround(true);
		}

		void done() {
			DuelManager.stopInvolving(player);
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.succeed();
		}
	}

	/** Runs a practice match, and calls back every tick of it. Nobody is really there, so the player's own physics don't run. */
	private static void practice(GameTestHelper helper, BiConsumer<Bout, Integer> each) {
		Bout bout = new Bout(helper);
		helper.runAtTickTime(2, () -> {
			bout.player = MockPlayers.survival(helper, new Vec3(8.5, 1, 10.5));
			bout.player.setGameMode(GameType.SURVIVAL);
			Spellbook.set(bout.player, Spellbook.of(bout.player).learn(Spell.EMBER_LASH));
			helper.getLevel().getServer().getCommands().performPrefixedCommand(bout.player.createCommandSourceStack(), "magus 2d dummy stand");
			bout.match = DuelManager.match(bout.player);
		});
		helper.onEachTick(() -> {
			if (bout.match == null) {
				return;
			}
			if (!bout.player.connection.hasClientLoaded()) {
				bout.player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			}
			if (bout.match.phase() != Match2D.Phase.FIGHT || DuelManager.match(bout.player) == null) {
				return;
			}
			bout.dummy = bout.match.foe(bout.player);
			bout.mine = SpellEngine.state(bout.player);
			bout.theirs = SpellEngine.state(bout.dummy);
			bout.player.hasChangedDimension(); // which a real game would have said for itself
			bout.player.setOnGround(true);
			each.accept(bout, bout.time++);
		});
	}

	@GameTest(maxTicks = 200, structure = ARENA)
	public void aSweepPutsThemOnTheirBack(GameTestHelper helper) {
		int[] seen = new int[3];
		practice(helper, (bout, time) -> {
			if (time == 2) {
				bout.place(1.8);
				Strikes.press(bout.player, new Strikes.Press(true, true, false, false, false));
			}
			if (bout.theirs.tumbling) {
				seen[0]++;
			}
			if (bout.theirs.fall == Ringcraft.Fall.DOWN) {
				seen[1]++;
				check(helper, bout.theirs.rooted > 0, "they can't go anywhere while they are down");
				if (bout.theirs.bounceTicks == 0 && seen[1] > 8) {
					check(helper, !SpellEngine.strike(bout.player, bout.dummy, bout.player, "strike", 2, Vec3.ZERO), "and nothing should reach them");
				}
			}
			if (bout.theirs.fall == Ringcraft.Fall.RISING) {
				seen[2]++;
			}
			if (time > 20 && seen[2] > 0 && bout.theirs.fall == Ringcraft.Fall.NONE) {
				check(helper, seen[0] >= 3 && seen[1] >= 14 && seen[2] >= 6, "should fall, lie there and get up: " + java.util.Arrays.toString(seen));
				check(helper, bout.theirs.rooted == 0 && bout.dummy.getHealth() == 40, "and be free again, rooted " + bout.theirs.rooted);
				bout.done();
			}
			check(helper, time < 100, "never got up: " + java.util.Arrays.toString(seen));
		});
	}

	@GameTest(maxTicks = 300, structure = ARENA)
	public void waysOfGettingUp(GameTestHelper helper) {
		int[] first = {-1};
		int[] second = {-1};
		practice(helper, (bout, time) -> {
			CasterState theirs = bout.theirs;
			if (time == 2 || time == 80 || time == 160) {
				bout.place(3);
				SpellEngine.launch(bout.player, bout.dummy, new Vec3(0.2, 0.4, 0));
				check(helper, theirs.tumbling, "that should take them off their feet");
			}
			if (time < 80) {
				// Rolls away: pressed on the way down.
				if (theirs.tumbling && theirs.leftGround && bout.dummy.getDeltaMovement().y < -0.25) {
					Strikes.press(bout.dummy, false, false, false);
				}
				if (theirs.fall == Ringcraft.Fall.ROLLING && first[0] < 0) {
					first[0] = time;
				}
				check(helper, theirs.fall != Ringcraft.Fall.DOWN, "a roll shouldn't touch the floor");
			} else if (time == 80) {
				check(helper, first[0] > 0 && bout.dummy.isAlive(), "should have rolled");
				theirs.wakeDelay = 14;
				first[0] = -1;
			} else if (time < 160) {
				if (theirs.fall == Ringcraft.Fall.DOWN && first[0] < 0) {
					first[0] = time;
				}
				if (theirs.fall == Ringcraft.Fall.RISING && second[0] < 0) {
					second[0] = time;
				}
			} else if (time == 160) {
				check(helper, second[0] - first[0] >= 22, "should have stayed down longer: " + (second[0] - first[0]));
			} else {
				if (theirs.fall == Ringcraft.Fall.RISING) {
					Strikes.press(bout.dummy, new Strikes.Press(false, true, false, true, false));
				}
				if (theirs.strike != null) {
					check(helper, theirs.strike == Strikes.Kind.UPPERCUT && theirs.fall == Ringcraft.Fall.NONE, "should wake up swinging, not with " + theirs.strike);
					bout.done();
				}
			}
			check(helper, time < 250, "never swung");
		});
	}

	@GameTest(maxTicks = 200, structure = ARENA)
	public void staminaAndDashes(GameTestHelper helper) {
		practice(helper, (bout, time) -> {
			if (time == 2) {
				bout.place(4);
				check(helper, Ringcraft.dash(bout.player, true) && bout.mine.stamina == Ringcraft.STAMINA, "forwards is free");
				check(helper, bout.player.getDeltaMovement().x > 0.5, "and goes forwards");
				check(helper, !Ringcraft.dash(bout.player, true), "one at a time");
			}
			if (time == 14) {
				check(helper, Ringcraft.dash(bout.player, false) && bout.mine.stamina == Ringcraft.BAR && bout.mine.invulnerable > 0, "backwards costs a bar and dodges");
			}
			if (time == 22) {
				bout.mine.stamina = 60;
				check(helper, !Ringcraft.dash(bout.player, false), "and can't be done without one");
				bout.done();
			}
		});
	}

	@GameTest(maxTicks = 300, structure = ARENA)
	public void whatTheMeterBuys(GameTestHelper helper) {
		float[] before = {0};
		practice(helper, (bout, time) -> {
			CasterState mine = bout.mine;
			if (time == 2) {
				bout.place(2);
				mine.meter = Ringcraft.METER;
				mine.blocking = true;
				SpellEngine.tryCast(bout.player, Spell.EMBER_LASH, Vec3.ZERO);
				check(helper, mine.enhanced == Spell.EMBER_LASH && mine.meter == 2 * Ringcraft.BAR, "block held with a spell should enhance it");
				mine.blocking = false;
				float health = bout.player.getHealth();
				check(helper, !SpellEngine.strike(bout.dummy, bout.player, bout.dummy, "strike", 4, new Vec3(-0.2, 0.4, 0)), "armour should take the first hit");
				check(helper, mine.casting == Spell.EMBER_LASH && bout.player.getHealth() < health && !mine.tumbling, "which hurts but doesn't stop it: " + mine.casting + " " + health + " to " + bout.player.getHealth() + " " + mine.tumbling + " " + bout.player.isInvulnerableTo(bout.player.level(), bout.player.damageSources().generic()));
			}
			if (time == 40) {
				// A breaker takes two bars and all the stamina.
				bout.place(2);
				mine.meter = Ringcraft.METER;
				mine.stamina = Ringcraft.STAMINA;
				SpellEngine.strike(bout.dummy, bout.player, bout.dummy, "strike", 2, Vec3.ZERO);
				SpellEngine.stagger(bout.player, 20);
				check(helper, SpellEngine.breakOut(bout.player) && mine.meter < Ringcraft.BAR + 20 && mine.stamina == 0 && mine.stagger == 0, "should break out: " + mine.meter + " " + mine.stamina);
			}
			if (time == 110) {
				bout.place(2);
				mine.meter = Ringcraft.METER;
				bout.dummy.setHealth(40);
				before[0] = 40;
				check(helper, SpellEngine.breakOut(bout.player) && mine.superTick > 0 && mine.meter == 0, "with nothing to break out of, it is a super");
			}
			if (time > 110) {
				before[0] = Math.min(before[0], bout.dummy.getHealth());
				if (time > 125 && mine.superTick == 0) {
					check(helper, before[0] < 32 && before[0] > 20, "it should hurt a lot, not leave " + before[0]);
					check(helper, bout.theirs.tumbling || bout.theirs.fall != Ringcraft.Fall.NONE, "and end with them on the floor");
					check(helper, !mine.held && !bout.theirs.held && mine.rooted == 0, "and let go of everybody");
					bout.done();
				}
			}
		});
	}

	@GameTest(maxTicks = 200, structure = ARENA)
	public void blocksHoldYouAndMythicsDoNothing(GameTestHelper helper) {
		practice(helper, (bout, time) -> {
			if (time == 2) {
				bout.place(1.8);
				bout.player.getInventory().setSelectedSlot(1); // it blocks standing
			}
			if (time == 6) {
				Strikes.press(bout.player, false, false, false);
			}
			if (time == 10) {
				check(helper, bout.theirs.blockstun > 0 && bout.dummy.getHealth() == 40 && bout.mine.strikeBlocked, "a block should hold them");
				check(helper, Strikes.press(bout.player, false, false, false), "and the string can carry on into it");
			}
			if (time == 30) {
				float mana = bout.mine.mana;
				check(helper, !SpellEngine.tryCast(bout.player, Spell.WORLDSPLITTER, Vec3.ZERO) && bout.player.getHealth() == 40 && bout.mine.mana >= mana, "a Mythic should do nothing, and not burn you for trying");
				bout.done();
			}
		});
	}

	@GameTest(maxTicks = 300, structure = ARENA)
	public void overTheTop(GameTestHelper helper) {
		double[] top = {0};
		practice(helper, (bout, time) -> {
			double floor = bout.match.stage().centre().y;
			if (time == 2) {
				bout.place(2);
				Ringcraft.jump(bout.dummy, -1);
			}
			if (time > 2 && time < 60) {
				top[0] = Math.max(top[0], bout.dummy.getY() - floor);
				if (Math.abs(bout.dummy.getX() - bout.player.getX()) < 0.4) {
					check(helper, bout.dummy.getY() - floor > 1.7, "should clear their head, not be at " + (bout.dummy.getY() - floor));
				}
			}
			if (time == 30) {
				check(helper, bout.dummy.getX() < bout.player.getX() - 0.7 && bout.dummy.onGround(), "should have landed on the other side");
				check(helper, top[0] < 3.2, "and not be a moon jump: " + top[0]);
				// Standing in each other, they are moved apart.
				bout.dummy.setPos(bout.player.getX() - 0.2, floor, bout.dummy.getZ());
			}
			if (time == 60) {
				check(helper, Math.abs(bout.dummy.getX() - bout.player.getX()) > 0.7, "nobody stands inside anybody: " + (bout.dummy.getX() - bout.player.getX()));
				bout.done();
			}
		});
	}

	@GameTest(maxTicks = 200, structure = ARENA)
	public void throwingTheFurniture(GameTestHelper helper) {
		float[] least = {40};
		practice(helper, (bout, time) -> {
			Vec3 centre = bout.match.stage().centre();
			if (time == 2) {
				bout.player.teleportTo(bout.player.level(), centre.x - 7, centre.y, centre.z, java.util.Set.of(), -90, 0, false);
				bout.dummy.setPos(centre.x - 1, centre.y, centre.z);
				check(helper, bout.match.propsLeft() == 2 && DuelManager.useStage(bout.player), "there should be something to throw");
				check(helper, bout.mine.stamina == Ringcraft.BAR, "for a bar of stamina");
			}
			least[0] = Math.min(least[0], bout.dummy.getHealth());
			if (time == 28) {
				check(helper, least[0] < 38 && bout.match.propsLeft() == 1, "it should have hit: " + least[0]);
				bout.mine.stamina = Ringcraft.STAMINA;
				bout.player.teleportTo(bout.player.level(), centre.x - Stage.HALF_WIDTH, centre.y, centre.z, java.util.Set.of(), -90, 0, false);
				check(helper, DuelManager.useStage(bout.player) && bout.player.getDeltaMovement().x > 0.7 && bout.player.getDeltaMovement().y > 0.6, "with your back to the wall, you jump off it");
				bout.done();
			}
		});
	}

	/** Saves and loads a player in the middle of a match, as a crash would, and looks for anything missing. */
	@GameTest(maxTicks = 200, structure = ARENA)
	public void nothingIsLostInACrash(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(8.5, 1, 10.5));
		player.setGameMode(GameType.SURVIVAL);
		ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
		sword.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
		sword.setDamageValue(77);
		player.getInventory().setItem(3, sword);
		player.getInventory().setItem(35, new ItemStack(Items.COBBLESTONE, 61));
		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
		player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		helper.runAtTickTime(2, () -> {
			Match2D match = Match2D.practice(player, null, Stage.Theme.TEMPLE);
			check(helper, match != null && player.getInventory().isEmpty() && player.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "should be carrying nothing");
			// What the disk would hold if the game died here.
			TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess());
			player.saveWithoutId(out);
			CompoundTag saved = out.buildResult();
			DuelManager.stopInvolving(player);
			same(helper, player, "after a normal ending");
			player.getInventory().clearContent();
			player.load(TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), saved));
			check(helper, player.getInventory().isEmpty() && ReturnTicket.has(player), "the save should have been from the middle of the match");
			var level = player.level().getServer().getLevel(Stage.DIMENSION);
			player.teleportTo(level, 0.5, 64, 0.5, java.util.Set.of(), 0, 0, true);
		});
		helper.runAtTickTime(4, () -> {
			if (!player.connection.hasClientLoaded()) {
				player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			}
		});
		helper.runAtTickTime(12, () -> {
			check(helper, player.level() == helper.getLevel(), "should be home");
			same(helper, player, "after a crash");
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.succeed();
		});
	}

	private static void same(GameTestHelper helper, ServerPlayer player, String when) {
		ItemStack sword = player.getInventory().getItem(3);
		check(helper, sword.is(Items.NETHERITE_SWORD) && sword.getDamageValue() == 77 && sword.getHoverName().getString().equals("Old Faithful"), "the sword should be back " + when);
		check(helper, player.getInventory().getItem(35).getCount() == 61 && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) && player.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.TOTEM_OF_UNDYING), "everything should be back " + when);
	}
}
