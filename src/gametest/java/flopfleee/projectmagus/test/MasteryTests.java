package flopfleee.projectmagus.test;

import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.FrameData;
import flopfleee.projectmagus.magic.MagusTree;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The six newest spells, the frame data table, the skill tree, and what the big spells do to walls. */
public class MasteryTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** Two sturdy mages facing each other along x. */
	private record Pair(GameTestHelper helper, Mannequin attacker, Mannequin defender) {
		static Pair of(GameTestHelper helper, double distance) {
			Mannequin a = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(6.5, 0, 10.5)), -90, "storm_caller", Component.literal("Attacker"));
			Mannequin b = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(6.5 + distance, 0, 10.5)), 90, "bone_warden", Component.literal("Defender"));
			for (Mannequin mage : new Mannequin[] {a, b}) {
				mage.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
				mage.setHealth(100);
				SpellEngine.state(mage).freeCasting = true;
			}
			SpellEngine.state(a).forcedTarget = b;
			SpellEngine.state(b).forcedTarget = a;
			return new Pair(helper, a, b);
		}

		void attack(Spell spell) {
			check(helper, SpellEngine.tryCast(attacker, spell, Vec3.ZERO), spell + " did not start");
		}

		void answer(int tick, Spell spell) {
			helper.runAtTickTime(tick, () -> SpellEngine.tryCast(defender, spell, new Vec3(0, 0, 1)));
		}

		float lost() {
			return 100 - defender.getHealth();
		}

		CasterState theirs() {
			return SpellEngine.state(defender);
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				checks.run();
				attacker.discard();
				defender.discard();
				helper.succeed();
			});
		}
	}

	// ---------------------------------------------------------------- frame data

	/** Casts a spell at someone standing still, and compares when it lands and how hard with what the grimoire says. */
	private static void measure(GameTestHelper helper, Spell spell, double distance) {
		Pair pair = Pair.of(helper, distance);
		pair.attack(spell);
		int[] landed = {-1};
		float[] first = {0};
		for (int tick = 1; tick < 70; tick++) {
			int now = tick;
			helper.runAtTickTime(tick, () -> {
				if (landed[0] < 0 && pair.lost() > 0.01F) {
					landed[0] = now;
					first[0] = pair.lost();
				}
			});
		}
		pair.end(70, () -> {
			FrameData data = FrameData.of(spell);
			check(helper, landed[0] > 0, spell + " never landed");
			check(helper, Math.abs(first[0] - data.damage()) < 0.35F, spell + " should do " + data.damage() + " but did " + first[0]);
			check(helper, Math.abs(landed[0] - spell.ticksToImpact()) <= 3, spell + " should land on tick " + spell.ticksToImpact() + " but landed on " + landed[0]);
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesSkybreaker(GameTestHelper helper) {
		measure(helper, Spell.SKYBREAKER, 8);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesRiftStrike(GameTestHelper helper) {
		measure(helper, Spell.RIFT_STRIKE, 8);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesEmberLash(GameTestHelper helper) {
		measure(helper, Spell.EMBER_LASH, 4);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesFrostFangs(GameTestHelper helper) {
		measure(helper, Spell.FROST_FANGS, 9);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesTitansRise(GameTestHelper helper) {
		measure(helper, Spell.TITANS_RISE, 8);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesEmeraldFist(GameTestHelper helper) {
		measure(helper, Spell.EMERALD_FIST, 8);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesReapersCrescent(GameTestHelper helper) {
		measure(helper, Spell.REAPERS_CRESCENT, 6);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesSunspear(GameTestHelper helper) {
		measure(helper, Spell.SUNSPEAR, 7);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesAstralPalm(GameTestHelper helper) {
		measure(helper, Spell.ASTRAL_PALM, 2.2);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void framesGraveHands(GameTestHelper helper) {
		measure(helper, Spell.GRAVE_HANDS, 8);
	}

	/** Anything the grimoire calls guaranteed must land before the victim can act. */
	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void guaranteedLinksReallyAre(GameTestHelper helper) {
		check(helper, FrameData.links(Spell.ASTRAL_PALM).contains(Spell.REAPERS_CRESCENT), "Astral Palm should link into Reaper's Crescent");
		Pair pair = Pair.of(helper, 2.2);
		pair.attack(Spell.ASTRAL_PALM);
		boolean[] state = new boolean[3]; // grabbed, cut, free in between
		for (int tick = 1; tick < 50; tick++) {
			helper.runAtTickTime(tick, () -> {
				if (!state[0] && pair.lost() > 0) {
					state[0] = true;
					pair.attack(Spell.REAPERS_CRESCENT);
				} else if (state[0] && !state[1]) {
					state[1] = pair.theirs().comboHits >= 2;
					state[2] |= !state[1] && pair.theirs().stagger == 0;
				}
			});
		}
		pair.end(50, () -> {
			check(helper, state[1], "the follow-up should have landed");
			check(helper, !state[2], "they had time to act in between");
		});
	}

	@GameTest(maxTicks = 5, skyAccess = true)
	public void rarerSpellsCostMoreThanTheirBase(GameTestHelper helper) {
		for (Spell spell : Spell.ALL) {
			check(helper, FrameData.of(spell) != null, spell + " has no frame data");
			check(helper, spell.mana <= 100, spell + " can't be cast by a new mage: " + spell.mana + " mana");
		}
		check(helper, average(flopfleee.projectmagus.magic.SpellTier.LEGENDARY) > average(flopfleee.projectmagus.magic.SpellTier.EPIC)
				&& average(flopfleee.projectmagus.magic.SpellTier.EPIC) > average(flopfleee.projectmagus.magic.SpellTier.RARE)
				&& average(flopfleee.projectmagus.magic.SpellTier.RARE) > average(flopfleee.projectmagus.magic.SpellTier.COMMON), "each tier should cost more mana than the last");
		helper.succeed();
	}

	private static double average(flopfleee.projectmagus.magic.SpellTier tier) {
		return java.util.Arrays.stream(Spell.ALL).filter(spell -> spell.tier == tier).mapToInt(spell -> spell.mana).average().orElse(0);
	}

	// ---------------------------------------------------------------- the new spells

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void jumpingClearsACrescent(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.REAPERS_CRESCENT);
		helper.runAtTickTime(14, () -> SpellEngine.impulse(pair.defender, new Vec3(0, 0.5, 0)));
		pair.end(45, () -> check(helper, pair.lost() == 0, "a jump should clear it"));
	}

	/** It used to fly level whatever you aimed at. */
	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void crescentsGoWhereYouLook(GameTestHelper helper) {
		ServerPlayer up = mage(helper, 5.5);
		up.setXRot(-40);
		up.setYRot(-90);
		up.setYHeadRot(-90);
		SpellEngine.tryCast(up, Spell.REAPERS_CRESCENT, Vec3.ZERO);
		helper.runAtTickTime(18, () -> {
			var blade = helper.getEntities(flopfleee.projectmagus.entity.MagusEntities.CRESCENT).getFirst();
			check(helper, blade.getY() - up.getY() > 3 && blade.getX() - up.getX() > 3, "aimed up, it should climb, but rose " + (blade.getY() - up.getY()));
			blade.discard();
			helper.getLevel().getServer().getPlayerList().remove(up);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void mirrorWardReturnsASunspear(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.SUNSPEAR);
		pair.answer(9, Spell.MIRROR_WARD);
		pair.end(40, () -> {
			check(helper, pair.lost() == 0, "the ward should stop it");
			check(helper, pair.attacker.getHealth() < 100, "and send it back");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void astralPalmBeatsMirrorWard(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 2.2);
		pair.attack(Spell.ASTRAL_PALM);
		pair.answer(5, Spell.MIRROR_WARD);
		pair.end(12, () -> {
			check(helper, pair.lost() > 0, "a grab should go through a ward");
			check(helper, pair.theirs().stagger > 10, "and leave them open");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void astralPalmMissesFromRange(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 5);
		pair.attack(Spell.ASTRAL_PALM);
		pair.end(30, () -> check(helper, pair.lost() == 0, "it should be out of reach"));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void graveHandsHoldAndBlinkSlipsFree(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.GRAVE_HANDS);
		helper.runAtTickTime(27, () -> check(helper, pair.theirs().rooted > 0 && pair.theirs().stagger == 0, "they should be held, but able to cast"));
		pair.answer(28, Spell.BLINK);
		pair.end(32, () -> check(helper, pair.theirs().rooted == 0, "Blink should slip free"));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void ravensCannotBeHit(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 4);
		pair.answer(1, Spell.RAVEN_FORM);
		Vec3[] before = new Vec3[1];
		helper.runAtTickTime(1, () -> before[0] = pair.defender.position());
		for (int tick = 4; tick < 14; tick += 3) {
			helper.runAtTickTime(tick, () -> SpellEngine.strike(pair.attacker, pair.defender, pair.attacker, "ember_lash", 6, Vec3.ZERO));
		}
		pair.end(22, () -> {
			check(helper, pair.lost() == 0, "nothing should touch a flock");
			check(helper, pair.defender.position().distanceTo(before[0]) > 5, "they should have flown somewhere");
			check(helper, !pair.defender.isNoGravity(), "and come back down");
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void borrowedTimePutsYouBack(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		Vec3[] home = new Vec3[1];
		helper.runAtTickTime(20, () -> home[0] = pair.defender.position());
		helper.runAtTickTime(40, () -> {
			pair.defender.setPos(home[0].add(0, 0, 5));
			pair.defender.setHealth(60);
		});
		pair.answer(80, Spell.BORROWED_TIME);
		pair.end(90, () -> {
			check(helper, pair.defender.position().distanceTo(home[0]) < 1, "they should be back where they were");
			check(helper, pair.defender.getHealth() == 100, "as healthy as they were, but had " + pair.defender.getHealth());
		});
	}

	// ---------------------------------------------------------------- the skill tree

	private static ServerPlayer mage(GameTestHelper helper, double x) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(x, 1, 10.5));
		Spellbook book = Spellbook.of(player);
		for (Spell spell : Spell.ALL) {
			book = book.learn(spell);
		}
		Spellbook.set(player, book);
		return player;
	}

	@GameTest(maxTicks = 20, skyAccess = true, structure = ARENA)
	public void skillsNeedPointsAndTheNodeBefore(GameTestHelper helper) {
		Mastery fresh = Mastery.EMPTY;
		check(helper, !fresh.unlock(MagusTree.WELLSPRING_1).owns(MagusTree.WELLSPRING_1), "no points, no skill");
		Mastery rich = fresh.grant(3);
		check(helper, !rich.unlock(MagusTree.WELLSPRING_2).owns(MagusTree.WELLSPRING_2), "the second node needs the first");
		Mastery both = rich.unlock(MagusTree.WELLSPRING_1).unlock(MagusTree.WELLSPRING_2);
		check(helper, both.active(MagusTree.WELLSPRING_2) && both.points() == 0, "three points should buy both");
		Mastery off = both.toggle(MagusTree.WELLSPRING_1);
		check(helper, !off.active(MagusTree.WELLSPRING_2), "switching off a node switches off what is built on it");
		check(helper, both.refund().points() == 3, "a respec should give every point back");
		check(helper, Mastery.EMPTY.everything().nodes().size() == MagusTree.ALL.size() && Mastery.EMPTY.everything().points() == 0, "unlockall should balance the books");
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		check(helper, Mastery.CODEC.parse(ops, Mastery.CODEC.encodeStart(ops, off).getOrThrow()).getOrThrow().equals(off), "it should survive being saved");
		helper.succeed();
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void landingSpellsEarnsLevels(GameTestHelper helper) {
		ServerPlayer player = mage(helper, 6.5);
		Mannequin dummy = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(9.5, 0, 10.5)), 90, "bone_warden", Component.literal("Dummy"));
		for (int i = 0; i < 12; i++) {
			dummy.setHealth(20);
			SpellEngine.strike(player, dummy, player, "ember_lash", 10, Vec3.ZERO);
		}
		Mastery mastery = Mastery.of(player);
		check(helper, mastery.level() >= 1 && mastery.points() == mastery.level(), "twelve solid hits should be worth a level, but it was " + mastery);
		dummy.discard();
		player.discard();
		helper.succeed();
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void skillsChangeTheRules(GameTestHelper helper) {
		ServerPlayer player = mage(helper, 6.5);
		Mannequin dummy = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(9.5, 0, 10.5)), 90, "bone_warden", Component.literal("Dummy"));
		CasterState state = SpellEngine.state(player);
		float plainMana = state.maxMana;
		Mastery.set(player, Mastery.EMPTY.everything());
		helper.runAtTickTime(25, () -> {
			check(helper, state.maxMana == plainMana + 60, "Reservoir should add 60 mana");
			// Blood Pact pays with health.
			state.mana = 0;
			player.setHealth(20);
			check(helper, SpellEngine.tryCast(player, Spell.GALE_BURST, Vec3.ZERO), "Blood Pact should let you cast without mana");
			check(helper, player.getHealth() < 20 && player.getHealth() > 10, "and take health for it, leaving " + player.getHealth());
			check(helper, state.cooldowns[Spell.GALE_BURST.ordinal()] == Math.round(Spell.GALE_BURST.cooldown * 0.82F), "Quickening should shorten cooldowns");
			// Last Breath.
			player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(dummy), 100);
			check(helper, player.isAlive() && player.getHealth() == 6, "Last Breath should leave three hearts, but left " + player.getHealth());
			check(helper, state.lastBreath > 0, "and need time to come back");
		});
		helper.runAtTickTime(30, () -> {
			player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().fall(), 5);
			check(helper, player.getHealth() == 6, "Featherfall should stop fall damage");
			dummy.discard();
			player.discard();
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- breaking things

	private static void wall(GameTestHelper helper, int x) {
		for (int y = 1; y < 6; y++) {
			for (int z = 7; z < 15; z++) {
				helper.setBlock(x, y, z, y == 3 && z == 10 ? Blocks.CHEST : Blocks.STONE);
			}
		}
	}

	private static int standing(GameTestHelper helper, int x) {
		int count = 0;
		for (int y = 1; y < 6; y++) {
			for (int z = 7; z < 15; z++) {
				if (!helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, y, z))).isAir()) {
					count++;
				}
			}
		}
		return count;
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void emeraldFistGoesThroughWallsButNotChests(GameTestHelper helper) {
		wall(helper, 14);
		ServerPlayer player = mage(helper, 6.5);
		check(helper, SpellEngine.tryCast(player, Spell.EMERALD_FIST, Vec3.ZERO), "it should start");
		helper.runAtTickTime(50, () -> {
			check(helper, standing(helper, 14) < 38, "it should leave a hole, but " + standing(helper, 14) + " blocks of 40 are standing");
			check(helper, helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(14, 3, 10))).is(Blocks.CHEST), "chests should be safe");
			player.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void computerMagesLeaveTheSceneryAlone(GameTestHelper helper) {
		wall(helper, 14);
		Mannequin mage = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(6.5, 0, 10.5)), -90, "storm_caller", Component.literal("Mage"));
		SpellEngine.tryCast(mage, Spell.EMERALD_FIST, Vec3.ZERO);
		helper.runAtTickTime(50, () -> {
			check(helper, standing(helper, 14) == 40, "the wall should be whole");
			check(helper, MagusConfig.get().spellsBreakBlocks, "(with breaking switched on)");
			mage.discard();
			helper.succeed();
		});
	}
}
