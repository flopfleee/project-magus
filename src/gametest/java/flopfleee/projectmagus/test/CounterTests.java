package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.Difficulty;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.ScriptedDuel;
import flopfleee.projectmagus.duel.SparringBout;
import flopfleee.projectmagus.entity.ChainEntity;
import flopfleee.projectmagus.entity.FistEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.SkullWallEntity;
import flopfleee.projectmagus.entity.VoidStarEntity;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Every attack must land when ignored, and must fail when answered properly. */
public class CounterTests {
	private static final String ARENA = "projectmagus-test:arena";

	/** Two mages facing each other on a stone floor. */
	private record Pair(GameTestHelper helper, Mannequin attacker, Mannequin defender) {
		static Pair of(GameTestHelper helper, double distance) {
			Vec3 a = helper.absoluteVec(new Vec3(5.5, 1, 10.5));
			Vec3 b = helper.absoluteVec(new Vec3(5.5 + distance, 1, 10.5));
			Mannequin attacker = DuelManager.spawnMage(helper.getLevel(), a, yaw(a, b), "storm_caller", Component.literal("Attacker"));
			Mannequin defender = DuelManager.spawnMage(helper.getLevel(), b, yaw(b, a), "bone_warden", Component.literal("Defender"));
			SpellEngine.state(attacker).forcedTarget = defender;
			SpellEngine.state(defender).forcedTarget = attacker;
			return new Pair(helper, attacker, defender);
		}

		void attack(Spell spell) {
			check(helper, SpellEngine.tryCast(attacker, spell, Vec3.ZERO), spell + " did not start");
		}

		void answer(int tick, Spell spell) {
			helper.runAtTickTime(tick, () -> SpellEngine.tryCast(defender, spell, new Vec3(0, 0, 1)));
		}

		CasterState attackerState() {
			return SpellEngine.state(attacker);
		}

		CasterState defenderState() {
			return SpellEngine.state(defender);
		}

		void finish(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				checks.run();
				attacker.discard();
				defender.discard();
				helper.succeed();
			});
		}

		void expectHurt() {
			check(helper, defender.getHealth() < 20, "the attack should have landed");
		}

		void expectSafe() {
			check(helper, defender.getHealth() == 20, "the counter should have worked, but health was " + defender.getHealth());
		}
	}

	private static float yaw(Vec3 from, Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x)) - 90;
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	// ---------------------------------------------------------------- Soul Swarm

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void soulSwarmHurtsAnUnpreparedTarget(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SOUL_SWARM);
		pair.finish(110, () -> check(helper, pair.defender.getHealth() <= 12, "most souls should hit, but health was " + pair.defender.getHealth()));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void ossuaryWallEatsTheWholeSwarm(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SOUL_SWARM);
		pair.answer(23, Spell.OSSUARY_WALL);
		pair.finish(110, pair::expectSafe);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void mirrorWardTurnsSoulsOnTheirMaster(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SOUL_SWARM);
		pair.defenderState().freeCasting = true;
		for (int tick = 30; tick < 60; tick += 3) {
			pair.answer(tick, Spell.MIRROR_WARD);
		}
		pair.finish(140, () -> check(helper, pair.attacker.getHealth() < 20, "parried souls should hit their summoner"));
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void aSolidHitBreaksTheWindup(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SOUL_SWARM);
		helper.runAtTickTime(10, () -> pair.attacker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 5));
		helper.runAtTickTime(12, () -> check(helper, pair.attackerState().casting == null, "the cast should have been interrupted"));
		pair.finish(90, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Skybreaker

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void skybreakerHurtsAnUnpreparedTarget(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.SKYBREAKER);
		pair.finish(80, pair::expectHurt);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void zenithAegisDrinksTheBolt(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.SKYBREAKER);
		pair.answer(29, Spell.ZENITH_AEGIS);
		pair.finish(80, () -> {
			pair.expectSafe();
			check(helper, pair.defenderState().empowered, "the shield should store the blast");
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void ossuaryWallHasNoRoof(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.SKYBREAKER);
		pair.answer(20, Spell.OSSUARY_WALL);
		pair.finish(80, pair::expectHurt);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void walkingOutOfTheLockedCircleWorks(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.SKYBREAKER);
		for (int tick = 25; tick < 37; tick++) {
			helper.runAtTickTime(tick, () -> pair.defender.setDeltaMovement(0.42, 0, 0)); // about sprinting speed
		}
		pair.finish(80, pair::expectSafe);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void galeBurstSwatsAFlyingCaster(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 5);
		pair.attack(Spell.SKYBREAKER);
		helper.runAtTickTime(21, () -> {
			Vec3 to = pair.attacker.getBoundingBox().getCenter().subtract(pair.defender.getEyePosition());
			pair.defender.setXRot((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
			SpellEngine.tryCast(pair.defender, Spell.GALE_BURST, Vec3.ZERO);
		});
		pair.finish(80, () -> {
			pair.expectSafe();
			check(helper, pair.attacker.getHealth() < 20, "the gale should have hit");
		});
	}

	// ---------------------------------------------------------------- Rift Strike

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void riftStrikeLandsFromBehindEvenUnderAnAegis(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		double startX = pair.defender.getX();
		pair.attack(Spell.RIFT_STRIKE);
		pair.answer(6, Spell.ZENITH_AEGIS);
		helper.runAtTickTime(14, () -> check(helper, pair.attacker.distanceTo(pair.defender) < 5, "the attacker should have stepped through"));
		pair.finish(60, () -> {
			pair.expectHurt();
			check(helper, Math.abs(startX - pair.defender.getX()) > 1.5, "the kick should send them flying");
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void turningAndParryingStopsRiftStrike(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.RIFT_STRIKE);
		helper.runAtTickTime(10, () -> {
			float turned = pair.defender.getYRot() + 180;
			pair.defender.setYRot(turned);
			pair.defender.setYHeadRot(turned);
			SpellEngine.tryCast(pair.defender, Spell.MIRROR_WARD, Vec3.ZERO);
		});
		helper.runAtTickTime(20, () -> check(helper, pair.attackerState().stagger > 0, "a parried kick should leave the attacker staggered"));
		pair.finish(60, pair::expectSafe);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void blinkDodgesRiftStrike(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.RIFT_STRIKE);
		pair.answer(11, Spell.BLINK);
		pair.finish(60, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Scarlet Chains

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void chainsHoldAndBlinkBreaksThem(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.SCARLET_CHAINS);
		helper.runAtTickTime(28, () -> check(helper, pair.defenderState().rooted > 0, "the chain should have caught them"));
		pair.answer(30, Spell.BLINK);
		pair.finish(45, () -> {
			check(helper, pair.defenderState().rooted == 0, "Blink should break the chain");
			List<ChainEntity> chains = helper.getEntities(MagusEntities.CHAIN);
			check(helper, chains.stream().noneMatch(c -> c.stage() == ChainEntity.BOUND), "no chain should still be holding");
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void ossuaryWallStopsChains(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.SCARLET_CHAINS);
		pair.answer(8, Spell.OSSUARY_WALL);
		pair.finish(50, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Dragging and throwing with Scarlet Chains

	private static void look(Mannequin mage, float yaw, float pitch) {
		mage.setYRot(yaw);
		mage.setYHeadRot(yaw);
		mage.setXRot(pitch);
	}

	private static void wall(GameTestHelper helper, int x) {
		for (int y = 1; y < 6; y++) {
			for (int z = 6; z < 16; z++) {
				helper.setBlock(x, y, z, Blocks.STONE);
			}
		}
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void chainsDragSomeoneToWhereYouLook(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 6);
		pair.attack(Spell.SCARLET_CHAINS);
		helper.runAtTickTime(24, () -> look(pair.attacker, pair.attacker.getYRot(), -45));
		helper.runAtTickTime(44, () -> check(helper, pair.defender.getY() > pair.attacker.getY() + 2, "looking up should lift them, but they were " + (pair.defender.getY() - pair.attacker.getY()) + " up"));
		helper.runAtTickTime(45, () -> look(pair.attacker, pair.attacker.getYRot() + 70, -5));
		pair.finish(68, () -> check(helper, Math.abs(pair.defender.getZ() - pair.attacker.getZ()) > 3, "looking sideways should swing them round"));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void throwingSomeoneIntoAWallHurts(GameTestHelper helper) {
		wall(helper, 18);
		Pair pair = Pair.of(helper, 6);
		pair.attack(Spell.SCARLET_CHAINS);
		float[] before = new float[1];
		helper.runAtTickTime(26, () -> {
			before[0] = pair.defender.getHealth();
			look(pair.attacker, pair.attacker.getYRot(), -8);
			check(helper, SpellEngine.tryCast(pair.attacker, Spell.SCARLET_CHAINS, Vec3.ZERO), "casting again should throw them");
			check(helper, pair.defenderState().rooted == 0, "they should have been let go");
		});
		pair.finish(48, () -> check(helper, pair.defender.getHealth() <= before[0] - 2, "the wall should have hurt, but health went from " + before[0] + " to " + pair.defender.getHealth()));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void throwingSomeoneUpSetsUpACombo(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 6);
		pair.attack(Spell.SCARLET_CHAINS);
		helper.runAtTickTime(26, () -> {
			look(pair.attacker, pair.attacker.getYRot(), -80);
			SpellEngine.tryCast(pair.attacker, Spell.SCARLET_CHAINS, Vec3.ZERO);
		});
		helper.runAtTickTime(33, () -> {
			check(helper, pair.defender.getY() > pair.attacker.getY() + 3, "they should be in the air");
			pair.attack(Spell.SPECTRAL_BLADES);
		});
		int[] best = new int[1];
		for (int tick = 34; tick < 80; tick++) {
			helper.runAtTickTime(tick, () -> best[0] = Math.max(best[0], pair.defenderState().comboHits));
		}
		pair.finish(80, () -> check(helper, best[0] >= 4, "the blades should have carried the combo on, but it was " + best[0]));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void hurtingTheCasterBreaksTheChain(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 6);
		pair.attack(Spell.SCARLET_CHAINS);
		helper.runAtTickTime(28, () -> pair.attacker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 5));
		pair.finish(32, () -> check(helper, pair.defenderState().rooted == 0 && pair.attackerState().chain == null, "the grip should have slipped"));
	}

	// ---------------------------------------------------------------- Titan's Rise

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void titansRiseLaunchesAnUnpreparedTarget(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.TITANS_RISE);
		double[] top = new double[1];
		for (int tick = 10; tick < 50; tick++) {
			helper.runAtTickTime(tick, () -> top[0] = Math.max(top[0], pair.defender.getY() - pair.attacker.getY()));
		}
		pair.finish(50, () -> {
			pair.expectHurt();
			check(helper, top[0] > 2.5, "it should throw them up, but they only rose " + top[0]);
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void steppingOffTheCracksDodgesTitansRise(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.TITANS_RISE);
		pair.answer(10, Spell.BLINK);
		pair.finish(60, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Meteor Dive

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void meteorDiveHurtsAnUnpreparedTarget(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.METEOR_DIVE);
		pair.finish(60, pair::expectHurt);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void zenithAegisBouncesAMeteorDive(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.METEOR_DIVE);
		pair.answer(2, Spell.ZENITH_AEGIS);
		pair.finish(60, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Spectral Blades

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void spectralBladesHurtAnUnpreparedTarget(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SPECTRAL_BLADES);
		pair.finish(70, () -> check(helper, pair.defender.getHealth() <= 14, "most blades should hit, but health was " + pair.defender.getHealth()));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void ossuaryWallStopsBlades(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SPECTRAL_BLADES);
		pair.answer(3, Spell.OSSUARY_WALL);
		pair.finish(70, pair::expectSafe);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void mirrorWardSendsBladesBack(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.defenderState().freeCasting = true;
		pair.attack(Spell.SPECTRAL_BLADES);
		for (int tick = 14; tick < 40; tick += 3) {
			pair.answer(tick, Spell.MIRROR_WARD);
		}
		pair.finish(80, () -> check(helper, pair.attacker.getHealth() < 20, "at least one blade should come back"));
	}

	// ---------------------------------------------------------------- Emerald Fist

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void emeraldFistCarriesSomeoneIntoAWall(GameTestHelper helper) {
		wall(helper, 20);
		Pair pair = Pair.of(helper, 7);
		pair.attack(Spell.EMERALD_FIST);
		pair.finish(70, () -> check(helper, pair.defender.getHealth() <= 13, "the fist and the wall should both hurt, but health was " + pair.defender.getHealth()));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void mirrorWardReturnsTheFist(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.defenderState().freeCasting = true;
		pair.attack(Spell.EMERALD_FIST);
		for (int tick = 14; tick < 40; tick += 3) {
			pair.answer(tick, Spell.MIRROR_WARD);
		}
		pair.finish(80, () -> {
			pair.expectSafe();
			check(helper, pair.attacker.getHealth() < 20, "the fist should have come back");
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void ossuaryWallStopsTheFist(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.EMERALD_FIST);
		pair.answer(6, Spell.OSSUARY_WALL);
		pair.finish(80, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Dawnflare

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void dawnflareWorksWhileStaggeredAndThrowsPeopleBack(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 3);
		SpellEngine.stagger(pair.defender, 60);
		helper.runAtTickTime(3, () -> {
			check(helper, !SpellEngine.tryCast(pair.defender, Spell.EMBER_LASH, Vec3.ZERO), "other spells should be locked out");
			check(helper, SpellEngine.tryCast(pair.defender, Spell.DAWNFLARE, Vec3.ZERO), "Dawnflare should break the stagger");
		});
		pair.finish(26, () -> check(helper, pair.attacker.distanceTo(pair.defender) > 4.5, "the attacker should have been thrown back, but was " + pair.attacker.distanceTo(pair.defender) + " away"));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void dawnflareSnuffsOutASoulSwarm(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SOUL_SWARM);
		pair.answer(32, Spell.DAWNFLARE);
		pair.finish(110, () -> check(helper, pair.defender.getHealth() >= 14, "most of the swarm should be gone, but health was " + pair.defender.getHealth()));
	}

	// ---------------------------------------------------------------- Phantom Double

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void soulsFallForAPhantomDouble(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 10);
		pair.attack(Spell.SOUL_SWARM);
		pair.answer(12, Spell.PHANTOM_DOUBLE);
		for (int tick = 14; tick < 34; tick++) {
			helper.runAtTickTime(tick, () -> pair.defender.move(MoverType.SELF, new Vec3(0, 0, 0.25)));
		}
		pair.finish(110, () -> check(helper, pair.defender.getHealth() >= 16, "the double should take the swarm, but health was " + pair.defender.getHealth()));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void hittingADoubleBurstsIt(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 2);
		pair.answer(2, Spell.PHANTOM_DOUBLE);
		helper.runAtTickTime(6, () -> {
			Mannequin decoy = pair.defenderState().decoy;
			check(helper, decoy != null, "there should be a double");
			pair.defender.setPos(pair.defender.position().add(0, 0, 5));
			decoy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(pair.attacker), 4);
		});
		pair.finish(10, () -> {
			check(helper, pair.attacker.getHealth() < 20, "the burst should hurt whoever fell for it");
			check(helper, pair.defenderState().decoy == null, "the double should be gone");
			pair.expectSafe();
		});
	}

	// ---------------------------------------------------------------- Stasis

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void stasisSlowsEnemiesAndTheirSpells(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.defenderState().forcedTarget = pair.defender; // put the dome round themselves
		SpellEngine.tryCast(pair.defender, Spell.STASIS, Vec3.ZERO);
		helper.runAtTickTime(20, () -> pair.attack(Spell.EMERALD_FIST));
		double[] slowest = {99};
		Vec3[] last = new Vec3[1];
		for (int tick = 40; tick < 60; tick++) {
			helper.runAtTickTime(tick, () -> {
				for (FistEntity fist : helper.getEntities(MagusEntities.FIST)) {
					if (last[0] != null) {
						slowest[0] = Math.min(slowest[0], fist.position().distanceTo(last[0]));
					}
					last[0] = fist.position();
				}
			});
		}
		pair.finish(60, () -> {
			check(helper, last[0] != null, "the fist should have been thrown");
			check(helper, slowest[0] < 0.05, "the fist should crawl inside the dome, but never went slower than " + slowest[0]);
			check(helper, pair.defenderState().stasis == 0, "your own dome should not slow you");
		});
	}

	// ---------------------------------------------------------------- Wyrmfire

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void wyrmfireBurnsAnUnpreparedTarget(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 6);
		pair.attack(Spell.WYRMFIRE);
		pair.finish(60, () -> check(helper, pair.defender.getHealth() <= 13, "standing in dragon fire should hurt, but health was " + pair.defender.getHealth()));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void aSolidHitStopsWyrmfire(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 6);
		pair.attack(Spell.WYRMFIRE);
		helper.runAtTickTime(10, () -> pair.attacker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 5));
		pair.finish(60, pair::expectSafe);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void ossuaryWallHoldsOffWyrmfire(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 6);
		pair.attack(Spell.WYRMFIRE);
		pair.answer(4, Spell.OSSUARY_WALL);
		pair.finish(30, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Combos

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void longCombosHitSofter(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 4);
		float[] hits = new float[6];
		for (int i = 0; i < 6; i++) {
			int hit = i;
			helper.runAtTickTime(2 + i * 3, () -> {
				pair.defender.setHealth(20);
				SpellEngine.strike(pair.attacker, pair.defender, pair.attacker, "ember_lash", 6, Vec3.ZERO);
				hits[hit] = 20 - pair.defender.getHealth();
			});
		}
		pair.finish(24, () -> {
			check(helper, hits[0] > 5.5, "the first hit should be full strength, but did " + hits[0]);
			check(helper, hits[5] > 0.5 && hits[5] < hits[0] * 0.6, "the sixth hit should be weaker, but did " + hits[5]);
			check(helper, pair.defenderState().comboHits == 6, "it should count six hits");
		});
	}

	// ---------------------------------------------------------------- Ember Lash

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void emberLashShattersAWall(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 6);
		SpellEngine.tryCast(pair.defender, Spell.OSSUARY_WALL, Vec3.ZERO);
		helper.runAtTickTime(12, () -> pair.attack(Spell.EMBER_LASH));
		helper.runAtTickTime(24, () -> {
			List<SkullWallEntity> walls = helper.getEntities(MagusEntities.SKULL_WALL);
			check(helper, walls.stream().noneMatch(SkullWallEntity::isSolid), "the wall should have been torn down");
		});
		pair.finish(30, pair::expectSafe);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void mirrorWardStaggersALash(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 5);
		pair.attack(Spell.EMBER_LASH);
		pair.answer(5, Spell.MIRROR_WARD);
		helper.runAtTickTime(12, () -> check(helper, pair.attackerState().stagger > 0, "the attacker should be staggered"));
		pair.finish(30, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Frost Fangs

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void frostFangsSlipUnderAnAegis(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.FROST_FANGS);
		pair.answer(8, Spell.ZENITH_AEGIS);
		pair.finish(50, pair::expectHurt);
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void jumpingClearsFrostFangs(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 8);
		pair.attack(Spell.FROST_FANGS);
		helper.runAtTickTime(14, () -> pair.defender.setDeltaMovement(0, 0.42, 0)); // an ordinary jump
		pair.finish(50, pair::expectSafe);
	}

	// ---------------------------------------------------------------- Void Star

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void voidStarHurtsAnUnpreparedTarget(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.VOID_STAR);
		pair.finish(110, pair::expectHurt);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void galeBurstTurnsAVoidStarRound(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		pair.attack(Spell.VOID_STAR);
		pair.answer(26, Spell.GALE_BURST);
		helper.runAtTickTime(36, () -> {
			List<VoidStarEntity> stars = helper.getEntities(MagusEntities.VOID_STAR);
			check(helper, !stars.isEmpty() && stars.getFirst().getOwner() == pair.defender, "the star should have changed hands");
		});
		pair.finish(120, () -> {
			pair.expectSafe();
			check(helper, pair.attacker.getHealth() < 20, "the star should hurt whoever threw it");
		});
	}

	// ---------------------------------------------------------------- Costs and learning

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void manaAndCooldownsAreEnforced(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 9);
		CasterState state = pair.attackerState();
		pair.attack(Spell.BLINK);
		check(helper, state.mana < state.maxMana, "casting should cost mana");
		helper.runAtTickTime(20, () -> {
			check(helper, !SpellEngine.tryCast(pair.attacker, Spell.BLINK, Vec3.ZERO), "Blink should still be recharging");
			state.clearCooldowns();
			state.mana = 0;
			check(helper, !SpellEngine.tryCast(pair.attacker, Spell.BLINK, Vec3.ZERO), "Blink should need mana");
		});
		pair.finish(30, () -> {
		});
	}

	@GameTest(maxTicks = 40)
	public void playersCanOnlyCastWhatTheyHaveLearnt(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		check(helper, !SpellEngine.tryCast(player, Spell.BLINK, Vec3.ZERO), "an untaught player should not be able to cast");
		Spellbook.set(player, Spellbook.of(player).learn(Spell.BLINK));
		check(helper, SpellEngine.tryCast(player, Spell.BLINK, Vec3.ZERO), "a taught player should be able to cast");
		player.discard();
		helper.succeed();
	}

	/** A minute of everything at once: a player who throws out every spell, against a rival with only its eight. */
	@GameTest(maxTicks = 1500, skyAccess = true, structure = ARENA)
	public void sparringRivalsStickToEightSpells(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(8.5, 1, 10.5));
		Vec3 home = player.position();
		SpellEngine.state(player).freeCasting = true;
		SparringBout.begin(player, Difficulty.HARD);
		Set<Spell> seen = EnumSet.noneOf(Spell.class);
		Spell[] caught = new Spell[1];
		for (int tick = 1; tick < 1300; tick++) {
			int now = tick;
			helper.runAtTickTime(tick, () -> {
				player.setHealth(20);
				if (now % 60 == 0) {
					player.teleportTo(helper.getLevel(), home.x, home.y, home.z, Set.of(), -90, 0, false);
				}
				if (now % 25 == 0) {
					SpellEngine.tryCast(player, Spell.ALL[now / 25 % Spell.ALL.length], new Vec3(0, 0, 1));
				}
				for (Mannequin rival : helper.getLevel().getEntitiesOfClass(Mannequin.class, player.getBoundingBox().inflate(40), m -> SpellEngine.state(m).forcedTarget == player)) {
					rival.setHealth(20);
					if (now % 60 == 0) {
						rival.setPos(home.add(9, 0, 0));
					}
					// Something of the player's, in a bottle, isn't one of its own.
					caught[0] = SpellEngine.state(rival).bottled == null ? caught[0] : SpellEngine.state(rival).bottled;
					if (SpellEngine.state(rival).casting != null) {
						if (!SpellEngine.state(rival).casting.isUltimate() && SpellEngine.state(rival).casting != caught[0]) {
							seen.add(SpellEngine.state(rival).casting);
						}
					}
				}
			});
		}
		helper.runAtTickTime(1300, () -> {
			check(helper, seen.size() >= 3 && seen.size() <= 8, "the rival should mix it up, but never with more than eight spells: " + seen);
			DuelManager.stopInvolving(player);
			player.discard();
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- The whole fight

	@GameTest(maxTicks = 400, skyAccess = true, structure = ARENA)
	public void theScriptedDuelPlaysOutAsWritten(GameTestHelper helper) {
		Pair pair = Pair.of(helper, 11);
		ScriptedDuel.begin(helper.getLevel(), pair.attacker, pair.defender, List.of(), false);
		helper.runAtTickTime(ScriptedDuel.SKY - 4, () -> check(helper, pair.defender.getHealth() == 20, "the skulls should have eaten every soul, but health was " + pair.defender.getHealth()));
		helper.runAtTickTime(ScriptedDuel.KICK - 2, () -> {
			check(helper, pair.defender.getHealth() == 20, "the shield should have drunk the bolt, but health was " + pair.defender.getHealth());
			check(helper, pair.defenderState().empowered, "the bolt should have hit the shield");
		});
		helper.runAtTickTime(ScriptedDuel.KICK + 24, () -> check(helper, pair.defender.getHealth() < 20, "the dropkick should have landed"));
		pair.finish(ScriptedDuel.LENGTH + 10, () -> check(helper, pair.defender.isAlive(), "Player 2 should survive to fight again"));
	}
}
