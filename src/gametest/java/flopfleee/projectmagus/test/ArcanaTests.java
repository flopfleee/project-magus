package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.ConjuredEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.magic.SpellTier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The second half of the spellbook: each spell does its job when ignored, and fails when answered properly. */
public class ArcanaTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** Attacker "a" faces defender "b" along x. */
	private static final class Bout {
		final GameTestHelper helper;
		final Mannequin a;
		final Mannequin b;
		final Vec3 startA;
		final Vec3 startB;

		Bout(GameTestHelper helper, double distance) {
			this.helper = helper;
			startA = helper.absoluteVec(new Vec3(5.5, 1, 10.5));
			startB = helper.absoluteVec(new Vec3(5.5 + distance, 1, 10.5));
			a = DuelManager.spawnMage(helper.getLevel(), startA, yaw(startA, startB), "storm_caller", Component.literal("A"));
			b = DuelManager.spawnMage(helper.getLevel(), startB, yaw(startB, startA), "bone_warden", Component.literal("B"));
			state(a).forcedTarget = b;
			state(b).forcedTarget = a;
		}

		static CasterState state(Mannequin mage) {
			return SpellEngine.state(mage);
		}

		Bout cast(Mannequin mage, int tick, Spell spell) {
			return at(tick, () -> SpellEngine.tryCast(mage, spell, new Vec3(0, 0, 1)));
		}

		Bout at(int tick, Runnable action) {
			if (tick <= 0) {
				action.run();
			} else {
				helper.runAtTickTime(tick, action);
			}
			return this;
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				checks.run();
				a.discard();
				b.discard();
				helper.succeed();
			});
		}

		void hurt(Mannequin mage) {
			check(helper, mage.getHealth() < 20, mage.getName().getString() + " should have been hurt");
		}

		void safe(Mannequin mage) {
			check(helper, mage.getHealth() == 20, mage.getName().getString() + " should be unhurt, but health was " + mage.getHealth());
		}

		void hit(Mannequin mage, float damage) {
			mage.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), damage);
		}
	}

	private static float yaw(Vec3 from, Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x)) - 90;
	}

	private static ConjuredEntity conjured(GameTestHelper helper, Spell spell) {
		return helper.getEntities(MagusEntities.CONJURED).stream().filter(e -> e.spell() == spell && e.isLive()).findFirst().orElse(null);
	}

	// ---------------------------------------------------------------- the book as a whole

	@GameTest(structure = ARENA)
	public void everySpellHasWordsAndCounters(GameTestHelper helper) {
		check(helper, Spell.LEARNABLE.size() == 58 && Spell.ALL.length == 79, "expected 58 spells to learn, 6 Mythics, 4 ultimates, 5 dark arts and 6 hallowed ones, found " + Spell.ALL.length);
		for (Spell spell : Spell.ALL) {
			for (String part : new String[] {"desc", "tell", "counter"}) {
				String key = "spell.projectmagus." + spell.id() + "." + part;
				check(helper, !spell.text(part).getString().equals(key), "no text for " + key);
			}
			check(helper, !spell.counters().isEmpty(), spell + " has no counters");
			for (Spell counter : spell.counters()) {
				check(helper, counter != spell, spell + " counters itself");
			}
			if (spell.kind == SpellKind.ASSAULT) {
				check(helper, spell.windup >= 5, spell + " is too fast to react to");
				check(helper, spell.ticksToImpact() >= 6, spell + " lands too fast to react to");
			}
		}
		for (SpellTier tier : SpellTier.values()) {
			check(helper, tier == SpellTier.ULTIMATE || Spell.BY_TIER.stream().anyMatch(s -> s.tier == tier), "no spells in " + tier);
		}
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void everyScrollCanBeCrafted(GameTestHelper helper) {
		var recipes = helper.getLevel().getServer().getRecipeManager();
		for (Spell spell : Spell.LEARNABLE) {
			check(helper, recipes.getRecipes().stream().anyMatch(r -> r.id().identifier().toString().equals("projectmagus:scroll_" + spell.id())), "no working recipe for " + spell);
		}
		helper.succeed();
	}

	// ---------------------------------------------------------------- common

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void phoenixRiseLaunches(GameTestHelper helper) {
		Bout t = new Bout(helper, 1.8);
		t.cast(t.a, 0, Spell.PHOENIX_RISE);
		t.at(12, () -> check(helper, t.b.getY() > t.startB.y + 0.8, "should be airborne"));
		t.end(50, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void phoenixRiseBeatsAnAttackHeadOn(GameTestHelper helper) {
		Bout t = new Bout(helper, 2.2);
		t.cast(t.b, 0, Spell.ASTRAL_PALM); // lands on tick 9
		t.cast(t.a, 5, Spell.PHOENIX_RISE);
		t.end(40, () -> {
			t.safe(t.a);
			t.hurt(t.b);
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void chakramHitsGoingOutAndComingBack(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.MOON_CHAKRAM);
		float[] after = new float[1];
		t.at(17, () -> after[0] = t.b.getHealth());
		t.end(60, () -> {
			check(helper, after[0] < 20, "should hit on the way out");
			check(helper, t.b.getHealth() < after[0], "should hit on the way back");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void parriedChakramChangesHands(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.MOON_CHAKRAM);
		t.cast(t.b, 9, Spell.MIRROR_WARD);
		t.end(60, () -> {
			t.safe(t.b);
			t.hurt(t.a);
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void tideCarriesPeopleAway(GameTestHelper helper) {
		Bout t = new Bout(helper, 4);
		t.cast(t.a, 0, Spell.TIDEBREAKER);
		t.end(45, () -> {
			t.hurt(t.b);
			check(helper, t.b.getX() > t.startB.x + 3, "should be swept along, moved " + (t.b.getX() - t.startB.x));
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void tideCanBeJumped(GameTestHelper helper) {
		Bout t = new Bout(helper, 5);
		t.cast(t.a, 0, Spell.TIDEBREAKER);
		t.at(10, () -> t.b.setDeltaMovement(0, 0.42, 0)); // an ordinary jump, a little early
		t.end(50, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void ossuaryWallBreaksTheTide(GameTestHelper helper) {
		Bout t = new Bout(helper, 7);
		t.cast(t.a, 0, Spell.TIDEBREAKER);
		t.cast(t.b, 4, Spell.OSSUARY_WALL);
		t.end(50, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void wispsWaitThenBurst(GameTestHelper helper) {
		Bout t = new Bout(helper, 7);
		t.cast(t.a, 0, Spell.WILL_O_WISPS);
		t.at(19, () -> t.safe(t.b));
		t.at(30, () -> SpellEngine.impulse(t.b, new Vec3(0.6, 0, 0)));
		t.end(60, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void stoneShrugsOffAMeteorButNotAPalm(GameTestHelper helper) {
		Bout t = new Bout(helper, 2.4);
		t.cast(t.b, 0, Spell.STONE_FORM);
		t.cast(t.a, 3, Spell.EMBER_LASH);
		t.at(25, () -> t.safe(t.b));
		t.at(26, () -> SpellEngine.state(t.a).stagger = 0);
		t.cast(t.a, 27, Spell.ASTRAL_PALM);
		t.end(50, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 80, structure = ARENA)
	public void stoneStopsVanillaHitsToo(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, new Vec3(9.5, 1, 10.5));
		t.cast(t.b, 0, Spell.STONE_FORM);
		t.at(10, () -> {
			t.b.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 8);
			t.b.hurtServer(helper.getLevel(), helper.getLevel().damageSources().explosion(zombie, zombie), 20);
		});
		t.end(20, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void orbitWardsEatTwoHitsAndNoMore(GameTestHelper helper) {
		Bout t = new Bout(helper, 5);
		t.cast(t.b, 0, Spell.ORBIT_WARDS);
		for (int i = 0; i < 4; i++) {
			int hit = i;
			t.at(20 + i * 12, () -> {
				if (hit < 2) {
					t.safe(t.b);
				}
				SpellEngine.strike(t.a, t.b, t.a, "ember_lash", 4, Vec3.ZERO);
			});
		}
		t.end(75, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void goldenThreadPullsYouIn(GameTestHelper helper) {
		Bout t = new Bout(helper, 10);
		t.cast(t.a, 0, Spell.GOLDEN_THREAD);
		t.end(25, () -> check(helper, t.a.distanceTo(t.b) < 4, "should have arrived, but was " + t.a.distanceTo(t.b) + " away"));
	}

	// ---------------------------------------------------------------- rare

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void tradingPlacesSwapsBoth(GameTestHelper helper) {
		Bout t = new Bout(helper, 8);
		t.cast(t.a, 0, Spell.TRADING_PLACES);
		t.end(12, () -> {
			check(helper, Math.abs(t.a.getX() - t.startB.x) < 1, "caster should be where the target was");
			check(helper, Math.abs(t.b.getX() - t.startA.x) < 1, "target should be where the caster was");
		});
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aWardRefusesTheTrade(GameTestHelper helper) {
		Bout t = new Bout(helper, 8);
		t.cast(t.a, 0, Spell.TRADING_PLACES);
		t.cast(t.b, 2, Spell.MIRROR_WARD);
		t.end(12, () -> check(helper, Math.abs(t.a.getX() - t.startA.x) < 1, "nobody should have moved"));
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void hushStopsAttacksButNotWards(GameTestHelper helper) {
		Bout t = new Bout(helper, 5);
		t.cast(t.a, 0, Spell.HUSH);
		t.at(30, () -> check(helper, !SpellEngine.tryCast(t.b, Spell.EMBER_LASH, Vec3.ZERO), "silenced mages can't attack"));
		t.at(31, () -> check(helper, SpellEngine.tryCast(t.b, Spell.MIRROR_WARD, Vec3.ZERO), "but they can still defend"));
		t.end(100, () -> check(helper, SpellEngine.tryCast(t.b, Spell.EMBER_LASH, Vec3.ZERO), "it should wear off"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void hushCanBeSaidRightBack(GameTestHelper helper) {
		Bout t = new Bout(helper, 5);
		t.cast(t.a, 0, Spell.HUSH);
		t.cast(t.b, 9, Spell.MIRROR_WARD);
		t.end(16, () -> {
			check(helper, Bout.state(t.a).hush > 0, "the caster should be silenced");
			check(helper, Bout.state(t.b).hush == 0, "the defender should not be");
		});
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void thornsOnlyHurtToCross(GameTestHelper helper) {
		Bout t = new Bout(helper, 7);
		t.cast(t.a, 0, Spell.THORN_CIRCLE);
		t.at(50, () -> t.safe(t.b));
		for (int tick = 51; tick < 75; tick++) {
			t.at(tick, () -> SpellEngine.impulse(t.b, new Vec3(0, 0, 0.25)));
		}
		t.end(90, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void damoclesFallsWhenTheirTimeIsUp(GameTestHelper helper) {
		Bout t = new Bout(helper, 8);
		t.cast(t.a, 0, Spell.DAMOCLES);
		t.at(45, () -> t.safe(t.b));
		t.end(75, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void damoclesFallsEarlyIfTheyAttack(GameTestHelper helper) {
		Bout t = new Bout(helper, 8);
		t.cast(t.a, 0, Spell.DAMOCLES);
		t.cast(t.b, 20, Spell.SOUL_SWARM);
		t.end(32, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void zenithAegisCatchesTheSword(GameTestHelper helper) {
		Bout t = new Bout(helper, 8);
		t.cast(t.a, 0, Spell.DAMOCLES);
		t.cast(t.b, 46, Spell.ZENITH_AEGIS);
		t.end(80, () -> {
			t.safe(t.b);
			check(helper, Bout.state(t.b).empowered, "the shield should store it");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void thousandHandsLandsTheWholeFlurry(GameTestHelper helper) {
		Bout t = new Bout(helper, 2.2);
		t.cast(t.a, 0, Spell.THOUSAND_HANDS);
		t.end(60, () -> {
			check(helper, t.b.getHealth() < 14, "most of the palms should land, but health was " + t.b.getHealth());
			check(helper, t.b.getX() > t.startB.x + 2, "the last one should send them flying");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void oneParryStopsTheFlurry(GameTestHelper helper) {
		Bout t = new Bout(helper, 2.2);
		t.cast(t.a, 0, Spell.THOUSAND_HANDS);
		t.cast(t.b, 7, Spell.MIRROR_WARD);
		t.end(50, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void counterspellUnmakesACast(GameTestHelper helper) {
		Bout t = new Bout(helper, 9);
		t.cast(t.a, 0, Spell.SOUL_SWARM);
		t.cast(t.b, 12, Spell.COUNTERSPELL);
		t.at(16, () -> check(helper, Bout.state(t.a).casting == null, "the swarm should be gone"));
		t.end(100, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void counterspellOnNothingLeavesYouOpen(GameTestHelper helper) {
		Bout t = new Bout(helper, 9);
		t.cast(t.b, 0, Spell.COUNTERSPELL);
		t.at(5, () -> {
			check(helper, Bout.state(t.b).inRecovery(), "should be stuck");
			check(helper, !SpellEngine.tryCast(t.b, Spell.MIRROR_WARD, Vec3.ZERO), "and unable to ward");
		});
		t.end(20, () -> {
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void shadowsAreUntouchableButTheFloorIsNot(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.b, 0, Spell.SHADOW_SWIM);
		t.at(8, () -> check(helper, !SpellEngine.strike(t.a, t.b, t.a, "sunspear", 6, Vec3.ZERO), "a spear should pass over"));
		t.at(9, () -> check(helper, SpellEngine.strike(t.a, t.b, t.a, "frost_fangs", 6, Vec3.ZERO), "ice should reach"));
		t.end(50, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void surfacingUnderSomeoneThrowsThem(GameTestHelper helper) {
		Bout t = new Bout(helper, 3);
		t.cast(t.a, 0, Spell.SHADOW_SWIM);
		t.at(12, () -> {
			t.a.setPos(t.b.position().add(-0.6, 0, 0));
			SpellEngine.tryCast(t.a, Spell.EMBER_LASH, Vec3.ZERO); // attacking surfaces early
		});
		t.end(45, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void painEchoesInProportion(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.ECHO_OF_PAIN);
		float[] before = new float[1];
		t.at(30, () -> SpellEngine.strike(t.a, t.b, t.a, "sunspear", 8, Vec3.ZERO));
		t.at(60, () -> before[0] = t.b.getHealth());
		t.end(100, () -> check(helper, before[0] - t.b.getHealth() > 3, "the echo should hurt, but took " + (before[0] - t.b.getHealth())));
	}

	// ---------------------------------------------------------------- epic

	/** Used to crash the server: being staggered by a guard ended the uppercut while it was still going. */
	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void guardsCanInterruptAnUppercut(GameTestHelper helper) {
		Bout t = new Bout(helper, 1.6);
		t.cast(t.b, 0, Spell.STONE_FORM);
		t.cast(t.a, 8, Spell.PHOENIX_RISE);
		t.end(40, () -> {
			t.safe(t.b);
			check(helper, t.state(t.a).casting == null, "the uppercut should be over");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void sympathySharesHarm(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.SYMPATHY);
		float[] before = new float[1];
		t.at(30, () -> {
			before[0] = t.b.getHealth();
			t.hit(t.a, 10);
		});
		t.end(36, () -> check(helper, before[0] - t.b.getHealth() > 2.5, "some of it should be shared"));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void twoSympathiesDoNotLoopForever(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.SYMPATHY);
		t.cast(t.b, 14, Spell.SYMPATHY);
		t.at(40, () -> t.hit(t.a, 4));
		t.end(50, () -> check(helper, t.a.isAlive() && t.b.isAlive(), "both should survive a scratch"));
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void upsideDownLiftsThenDrops(GameTestHelper helper) {
		Bout t = new Bout(helper, 8);
		double[] peak = new double[1];
		t.cast(t.a, 0, Spell.UPSIDE_DOWN);
		for (int tick = 20; tick < 60; tick++) {
			t.at(tick, () -> peak[0] = Math.max(peak[0], t.b.getY() - t.startB.y));
		}
		t.end(90, () -> {
			check(helper, peak[0] > 4, "should fall up, reached " + peak[0]);
			check(helper, t.b.getHealth() < 15, "and down again, but health was " + t.b.getHealth());
		});
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void upsideDownCanBeLeft(GameTestHelper helper) {
		Bout t = new Bout(helper, 8);
		t.cast(t.a, 0, Spell.UPSIDE_DOWN);
		t.cast(t.b, 16, Spell.BLINK);
		t.end(90, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void puppetsCopyYourSteps(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.PUPPET_STRINGS);
		for (int tick = 24; tick < 40; tick++) {
			t.at(tick, () -> t.a.setPos(t.a.position().add(0, 0, 0.15)));
		}
		t.at(30, () -> check(helper, !SpellEngine.tryCast(t.b, Spell.EMBER_LASH, Vec3.ZERO), "puppets can't attack"));
		t.end(45, () -> check(helper, t.b.getZ() > t.startB.z + 1.5, "should have been walked along, moved " + (t.b.getZ() - t.startB.z)));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void aGoodHitCutsTheStrings(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.PUPPET_STRINGS);
		t.at(20, () -> check(helper, conjured(helper, Spell.PUPPET_STRINGS) != null, "strings should be attached"));
		t.at(22, () -> t.hit(t.a, 5));
		t.end(28, () -> check(helper, conjured(helper, Spell.PUPPET_STRINGS) == null, "strings should be cut"));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void sanctuaryIsATruceForEveryone(GameTestHelper helper) {
		Bout t = new Bout(helper, 2.5);
		t.cast(t.a, 0, Spell.SANCTUARY);
		t.at(20, () -> {
			check(helper, !SpellEngine.tryCast(t.b, Spell.EMBER_LASH, Vec3.ZERO), "nobody can attack inside");
			check(helper, !SpellEngine.tryCast(t.a, Spell.EMBER_LASH, Vec3.ZERO), "not even its maker");
			SpellEngine.strike(t.b, t.a, t.b, "sunspear", 9, Vec3.ZERO);
			t.safe(t.a);
		});
		t.end(30, () -> {
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void houndsHunt(GameTestHelper helper) {
		Bout t = new Bout(helper, 9);
		t.cast(t.a, 0, Spell.SHADOW_HOUNDS);
		t.end(110, () -> check(helper, t.b.getHealth() < 14, "should be bitten several times, but health was " + t.b.getHealth()));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void doorwaysCarryPeopleAndArrows(GameTestHelper helper) {
		Bout t = new Bout(helper, 9);
		// One door straight ahead at their feet, one further on.
		t.a.setXRot(55);
		t.cast(t.a, 0, Spell.DOORWAYS);
		t.at(12, () -> {
			check(helper, helper.getEntities(MagusEntities.CONJURED).size() == 1, "one cast should place one door");
			t.state(t.a).mana = 0;
			t.a.setXRot(12);
			check(helper, SpellEngine.tryCast(t.a, Spell.DOORWAYS, Vec3.ZERO), "the second door should be free");
		});
		Arrow[] arrow = new Arrow[1];
		t.at(30, () -> {
			check(helper, helper.getEntities(MagusEntities.CONJURED).size() == 2, "and now there should be two");
			check(helper, t.state(t.a).cooldowns[Spell.DOORWAYS.ordinal()] > 200, "only then does it need a rest");
			ConjuredEntity near = helper.getEntities(MagusEntities.CONJURED).stream().filter(e -> e.distanceTo(t.a) < 4).findFirst().orElseThrow();
			check(helper, near.end().distanceTo(near.position()) > 4, "the far door should be far");
			arrow[0] = new Arrow(helper.getLevel(), near.getX() - 0.9, near.getY() + 0.5, near.getZ(), new ItemStack(Items.ARROW), null);
			arrow[0].setDeltaMovement(0.5, 0, 0);
			helper.getLevel().addFreshEntity(arrow[0]);
		});
		t.at(36, () -> check(helper, arrow[0].getX() > t.startA.x + 5, "the arrow should come out of the far door"));
		t.at(42, () -> {
			ConjuredEntity near = helper.getEntities(MagusEntities.CONJURED).stream().filter(e -> e.distanceTo(t.a) < 4).findFirst().orElseThrow();
			t.a.setPos(near.getX(), t.a.getY(), near.getZ());
		});
		t.end(48, () -> check(helper, t.a.getX() > t.startA.x + 4, "so should the caster, but moved " + (t.a.getX() - t.startA.x)));
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void starfallHurtsThoseWhoStandStill(GameTestHelper helper) {
		Bout t = new Bout(helper, 9);
		t.cast(t.a, 0, Spell.STARFALL);
		t.end(100, () -> t.hurt(t.b));
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void starfallCanBeWalkedOutOf(GameTestHelper helper) {
		Bout t = new Bout(helper, 9);
		t.cast(t.a, 0, Spell.STARFALL);
		t.at(15, () -> t.b.setPos(t.startB.add(0, 0, 7.5)));
		t.end(100, () -> t.safe(t.b));
	}

	// ---------------------------------------------------------------- legendary

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void unmakingGoesThroughWallsAndWards(GameTestHelper helper) {
		Bout t = new Bout(helper, 10);
		for (int y = 1; y <= 3; y++) {
			helper.setBlock(10, y, 10, Blocks.DIRT);
		}
		t.cast(t.b, 6, Spell.OSSUARY_WALL);
		t.cast(t.a, 0, Spell.UNMAKING);
		t.end(40, () -> check(helper, t.b.getHealth() < 9, "should hurt badly, but health was " + t.b.getHealth()));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void unmakingCanBeBlinked(GameTestHelper helper) {
		Bout t = new Bout(helper, 10);
		t.cast(t.a, 0, Spell.UNMAKING);
		t.cast(t.b, 20, Spell.BLINK);
		t.end(40, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void unmakingUndoesHealing(GameTestHelper helper) {
		Bout t = new Bout(helper, 10);
		t.b.setHealth(10);
		t.cast(t.a, 5, Spell.UNMAKING);
		t.at(20, () -> t.b.setHealth(20));
		t.end(34, () -> check(helper, t.b.getHealth() <= 1 || !t.b.isAlive() || t.b.getHealth() < 5, "the healing should be gone, but health was " + t.b.getHealth()));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void sanctumFavoursItsMaster(GameTestHelper helper) {
		Bout t = new Bout(helper, 6);
		t.cast(t.a, 0, Spell.INNER_SANCTUM);
		float[] mana = new float[1];
		t.at(45, () -> {
			Bout.state(t.a).mana = 60;
			Bout.state(t.b).mana = 60;
			SpellEngine.tryCast(t.a, Spell.EMBER_LASH, Vec3.ZERO);
			mana[0] = Bout.state(t.a).mana;
			check(helper, 60 - mana[0] <= Spell.EMBER_LASH.mana * 0.5F + 1, "its master should pay half");
		});
		t.end(65, () -> check(helper, Bout.state(t.b).mana <= 60, "others should get no mana back"));
	}

	// ---------------------------------------------------------------- the frame data page tells the truth

	private static void landsOnTime(GameTestHelper helper, Spell spell, double distance) {
		Bout t = new Bout(helper, distance);
		int[] first = {-1};
		t.cast(t.a, 0, spell);
		for (int tick = 1; tick < 90; tick++) {
			int now = tick;
			t.at(tick, () -> {
				if (first[0] < 0 && t.b.getHealth() < 20) {
					first[0] = now;
				}
			});
		}
		t.end(92, () -> check(helper, Math.abs(first[0] - spell.ticksToImpact()) <= 2, spell + " should land on tick " + spell.ticksToImpact() + " but landed on " + first[0]));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void phoenixFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.PHOENIX_RISE, 1.8);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void handsFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.THOUSAND_HANDS, 2.2);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void hushFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.HUSH, 5);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void damoclesFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.DAMOCLES, 8);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void upsideDownFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.UPSIDE_DOWN, 8);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void echoFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.ECHO_OF_PAIN, 6);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void sympathyFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.SYMPATHY, 6);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void puppetFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.PUPPET_STRINGS, 6);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void unmakingFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.UNMAKING, 9);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void chakramFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.MOON_CHAKRAM, 5.5);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void tideFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.TIDEBREAKER, 6.5);
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void houndsFrameDataIsRight(GameTestHelper helper) {
		landsOnTime(helper, Spell.SHADOW_HOUNDS, 7);
	}
}
