package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellTier;
import flopfleee.projectmagus.magic.Strikes;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** Hand strikes, long combos, and everything that stops a long combo being unfair. */
public class StrikeTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static final class Bout {
		final GameTestHelper helper;
		final Mannequin a;
		final Mannequin b;

		/** Both are left to land before anything starts, at tick 8. */
		Bout(GameTestHelper helper, double distance) {
			this.helper = helper;
			a = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(8.5, 1, 10.5)), -90, "storm_caller", Component.literal("A"));
			b = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(8.5 + distance, 1, 10.5)), 90, "bone_warden", Component.literal("B"));
			state(a).forcedTarget = b;
			state(b).forcedTarget = a;
		}

		CasterState state(Mannequin mage) {
			return SpellEngine.state(mage);
		}

		void at(int tick, Runnable action) {
			helper.runAtTickTime(8 + tick, () -> action.run()); // a new object each time: the same one twice would only run once
		}

		void watch(int from, int to, Runnable action) {
			for (int tick = from; tick < to; tick++) {
				at(tick, action);
			}
		}

		void look() {
			a.lookAt(EntityAnchorArgument.Anchor.EYES, b.getEyePosition());
		}

		/** Presses the button every tick until this many strikes have been thrown. */
		void string(int from, boolean back, boolean low) {
			watch(from, from + 22, () -> {
				look();
				if (Strikes.step(state(a)) < Strikes.STRING) {
					Strikes.press(a, back && Strikes.step(state(a)) == 2, low, false);
				}
			});
		}

		void end(int tick, Runnable checks) {
			at(tick, () -> {
				checks.run();
				a.discard();
				b.discard();
				helper.succeed();
			});
		}
	}

	// ---------------------------------------------------------------- strikes

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void threeStrikesMakeAString(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		boolean[] free = new boolean[1];
		t.string(0, false, false);
		t.watch(5, 13, () -> free[0] |= t.state(t.b).comboHits > 0 && t.state(t.b).stagger <= 0);
		t.at(16, () -> {
			check(helper, t.state(t.b).comboHits == 3, "three should land, not " + t.state(t.b).comboHits);
			check(helper, t.b.getHealth() > 16 && t.b.getHealth() < 17.5, "they should only sting, but left " + t.b.getHealth());
			check(helper, !free[0], "there should be no gap between them");
			check(helper, !Strikes.press(t.a, false, false, false), "a fourth needs a spell first");
		});
		t.end(20, () -> {
		});
	}

	/** Whoever is struck may be wearing something that strikes back, such as Sympathy, before the blow has finished landing. */
	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aBlowCanComeStraightBack(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		int[] times = new int[1];
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
			if (entity == t.b && source.getEntity() == t.a && times[0]++ < 3) {
				SpellEngine.stagger(t.a, 10);
			}
		});
		t.string(0, false, false);
		t.end(26, () -> {
			check(helper, times[0] > 0, "something should have landed");
			check(helper, t.state(t.b).comboHits > 0, "and counted");
		});
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aSpellFreesTheHandsAgain(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		t.string(0, false, false);
		t.at(14, () -> check(helper, SpellEngine.tryCast(t.a, Spell.EMBER_LASH, Vec3.ZERO), "should flow straight into a spell"));
		t.end(28, () -> {
			check(helper, t.state(t.b).comboHits >= 4, "the lash should land, but hits " + t.state(t.b).comboHits);
			check(helper, Strikes.step(t.state(t.a)) == 0 && Strikes.press(t.a, false, false, false), "and strikes should work again");
		});
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void holdingBackLaunches(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		double[] top = {0, 0};
		t.at(0, () -> top[1] = t.b.getY());
		t.string(0, true, false);
		t.watch(1, 40, () -> top[0] = Math.max(top[0], t.b.getY() - top[1]));
		t.end(41, () -> check(helper, top[0] > 2, "should go up, but rose " + top[0]));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aGuardStopsStrikes(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		t.at(0, () -> {
			t.state(t.b).guardTicks = 12;
			t.look();
			Strikes.press(t.a, false, false, false);
		});
		t.at(5, () -> {
			check(helper, t.b.getHealth() == 20, "should be blocked");
			check(helper, !SpellEngine.tryCast(t.a, Spell.EMBER_LASH, Vec3.ZERO), "the attacker should be stuck for a moment");
			t.state(t.a).buffered = null;
			t.state(t.b).guardTicks = 0;
			check(helper, Strikes.press(t.b, false, false, false), "and the defender should be able to act first");
		});
		t.end(12, () -> check(helper, t.a.getHealth() < 20, "with a strike of their own, but " + t.state(t.b).strike + " " + t.state(t.b).strikeTick + " from " + t.a.distanceTo(t.b) + ", stagger " + t.state(t.b).stagger));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aSweepGoesUnderAGuard(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		t.at(0, () -> {
			t.state(t.b).guardTicks = 14;
			t.look();
			Strikes.press(t.a, true, true, false);
		});
		t.end(12, () -> check(helper, t.b.getHealth() < 20, "a standing block is no use against a sweep"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aJumpClearsASweep(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		t.at(0, () -> {
			t.look();
			Strikes.press(t.a, true, true, false);
		});
		t.at(4, () -> SpellEngine.impulse(t.b, new Vec3(0, 0.42, 0)));
		t.end(14, () -> check(helper, t.b.getHealth() == 20, "should have jumped it"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aWardPunishesStrikes(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		t.at(0, () -> {
			t.look();
			SpellEngine.tryCast(t.b, Spell.MIRROR_WARD, Vec3.ZERO);
			Strikes.press(t.a, false, false, false);
		});
		t.end(6, () -> check(helper, t.b.getHealth() == 20 && t.state(t.a).stagger > 8, "should be parried and left open"));
	}

	// ---------------------------------------------------------------- high, mid, low, overhead

	private static final Strikes.Press JAB = new Strikes.Press(false, false, false, false, false);
	private static final Strikes.Press POKE = new Strikes.Press(false, true, false, false, false);
	private static final Strikes.Press SWEEP = new Strikes.Press(true, true, false, false, false);
	private static final Strikes.Press UPPERCUT = new Strikes.Press(false, true, false, true, false);
	private static final Strikes.Press OVERHEAD = new Strikes.Press(true, false, false, false, false);
	private static final Strikes.Press THROW = new Strikes.Press(false, false, false, false, true);

	/** One opener against a block held at one height. */
	private static void against(GameTestHelper helper, Strikes.Press press, Strikes.Kind kind, boolean crouching, boolean hits) {
		Bout t = new Bout(helper, 1.8);
		t.watch(0, 20, () -> {
			if (t.b.getHealth() == 20 && t.state(t.b).grabbedBy == null) {
				t.state(t.b).guardTicks = 3;
				t.state(t.b).guardLow = crouching;
			}
		});
		t.at(2, () -> {
			t.look();
			check(helper, Strikes.press(t.a, press) && t.state(t.a).strike == kind, "expected a " + kind + ", not " + t.state(t.a).strike);
		});
		t.end(24, () -> check(helper, t.b.getHealth() < 20 == hits, kind + (crouching ? " into a crouching block" : " into a standing block") + (hits ? " should hit" : " should not") + ", health " + t.b.getHealth()));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void pokeBeatsStanding(GameTestHelper helper) {
		against(helper, POKE, Strikes.Kind.POKE, false, true);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void crouchingStopsAPoke(GameTestHelper helper) {
		against(helper, POKE, Strikes.Kind.POKE, true, false);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void crouchingStopsASweep(GameTestHelper helper) {
		against(helper, SWEEP, Strikes.Kind.SWEEP, true, false);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void overheadBeatsCrouching(GameTestHelper helper) {
		against(helper, OVERHEAD, Strikes.Kind.OVERHEAD, true, true);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void standingStopsAnOverhead(GameTestHelper helper) {
		against(helper, OVERHEAD, Strikes.Kind.OVERHEAD, false, false);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void uppercutIsStoppedByStanding(GameTestHelper helper) {
		against(helper, UPPERCUT, Strikes.Kind.UPPERCUT, false, false);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void uppercutIsStoppedByCrouching(GameTestHelper helper) {
		against(helper, UPPERCUT, Strikes.Kind.UPPERCUT, true, false);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void throwBeatsStanding(GameTestHelper helper) {
		against(helper, THROW, Strikes.Kind.THROW, false, true);
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void throwBeatsCrouching(GameTestHelper helper) {
		against(helper, THROW, Strikes.Kind.THROW, true, true);
	}

	/** A jab goes over a crouch, and leaves whoever threw it open. */
	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aJabGoesOverACrouch(GameTestHelper helper) {
		Bout t = new Bout(helper, 1.8);
		t.at(1, () -> {
			t.state(t.b).guardTicks = 5;
			t.state(t.b).guardLow = true;
		});
		t.at(2, () -> {
			t.look();
			Strikes.press(t.a, JAB);
		});
		t.at(6, () -> {
			check(helper, t.b.getHealth() == 20 && t.state(t.b).guardPose != -1, "should sail over, without even touching the block");
			t.state(t.b).guardTicks = 0;
			check(helper, Strikes.press(t.b, POKE), "should be free to answer");
		});
		t.end(16, () -> check(helper, t.a.getHealth() < 20, "and catch them for it"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aJumpingStrikeIsAnOverhead(GameTestHelper helper) {
		Bout t = new Bout(helper, 1.8);
		t.watch(0, 20, () -> {
			if (t.b.getHealth() == 20) {
				t.state(t.b).guardTicks = 3;
				t.state(t.b).guardLow = true;
			}
		});
		t.at(1, () -> SpellEngine.impulse(t.a, new Vec3(0, 0.42, 0)));
		t.at(6, () -> {
			t.look();
			check(helper, Strikes.press(t.a, JAB) && t.state(t.a).strike == Strikes.Kind.JUMP, "should be a jumping strike, not " + t.state(t.a).strike);
		});
		t.end(16, () -> check(helper, t.b.getHealth() < 20, "should get over a crouching block"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aThrowCanBeBroken(GameTestHelper helper) {
		Bout t = new Bout(helper, 1.8);
		t.at(1, () -> {
			t.look();
			Strikes.press(t.a, THROW);
		});
		t.at(9, () -> {
			check(helper, t.state(t.b).grabbedBy == t.a, "should have hold of them");
			check(helper, !SpellEngine.tryCast(t.b, Spell.BLINK, Vec3.ZERO), "and not let them blink away");
			check(helper, Strikes.press(t.b, JAB) && t.state(t.b).grabbedBy == null, "striking should break it");
		});
		t.end(24, () -> check(helper, t.a.getHealth() == 20 && t.b.getHealth() == 20 && t.a.distanceTo(t.b) > 2, "with nobody hurt, and both pushed apart"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aStrikeBeatsAThrow(GameTestHelper helper) {
		Bout t = new Bout(helper, 1.8);
		t.at(1, () -> {
			t.look();
			Strikes.press(t.a, THROW);
			Strikes.press(t.b, JAB);
		});
		t.end(24, () -> check(helper, t.a.getHealth() < 20 && t.b.getHealth() == 20, "the jab is faster"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void anOverheadStartsACombo(GameTestHelper helper) {
		Bout t = new Bout(helper, 1.8);
		boolean[] free = {false};
		t.at(1, () -> {
			t.look();
			Strikes.press(t.a, OVERHEAD);
		});
		t.watch(11, 22, () -> {
			t.look();
			free[0] |= t.state(t.b).stagger <= 0 && t.state(t.b).comboHits < 3;
			if (Strikes.step(t.state(t.a)) < Strikes.STRING) {
				Strikes.press(t.a, JAB);
			}
		});
		t.end(26, () -> check(helper, t.state(t.b).comboHits >= 3 && !free[0], "should run into the rest of a string, but hits " + t.state(t.b).comboHits));
	}

	/** The right block turns a spell into a scratch, the wrong one does nothing, and neither can finish anyone. */
	private static void spell(GameTestHelper helper, Spell spell, boolean crouching, boolean hits) {
		Bout t = new Bout(helper, 3);
		t.state(t.a).freeCasting = true;
		float[] least = {40};
		t.watch(0, 60, () -> {
			if (t.state(t.b).comboHits == 0) {
				t.state(t.b).guardTicks = 3;
				t.state(t.b).guardLow = crouching;
			}
			least[0] = Math.min(least[0], t.b.getHealth());
			t.look();
		});
		t.at(2, () -> SpellEngine.tryCast(t.a, spell, Vec3.ZERO));
		t.end(62, () -> {
			float lost = 20 - least[0];
			check(helper, hits ? lost > 2.5 : lost > 0 && lost < 2.5, spell + (crouching ? " crouching" : " standing") + " cost " + lost);
		});
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void frostFangsAreLow(GameTestHelper helper) {
		spell(helper, Spell.FROST_FANGS, false, true);
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void frostFangsCanBeBlocked(GameTestHelper helper) {
		spell(helper, Spell.FROST_FANGS, true, false);
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void meteorDiveIsAnOverhead(GameTestHelper helper) {
		spell(helper, Spell.METEOR_DIVE, true, true);
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void meteorDiveCanBeBlocked(GameTestHelper helper) {
		spell(helper, Spell.METEOR_DIVE, false, false);
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void emberLashIsMid(GameTestHelper helper) {
		spell(helper, Spell.EMBER_LASH, true, false);
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void aBlockedSpellNeverKills(GameTestHelper helper) {
		Bout t = new Bout(helper, 3);
		t.at(1, () -> {
			t.b.setHealth(1.2F);
			t.state(t.b).guardTicks = 9;
			SpellEngine.strike(t.a, t.b, t.a, "ember_lash", 20, Vec3.ZERO);
			check(helper, t.b.isAlive() && t.b.getHealth() == 1, "should be left on their last half heart, not " + t.b.getHealth());
			SpellEngine.strike(t.a, t.b, t.a, "sunspear", 20, Vec3.ZERO);
			check(helper, t.b.isAlive(), "however many they block");
		});
		t.end(4, () -> {
		});
	}

	// ---------------------------------------------------------------- fairness

	/** Hits as hard and as often as the rules allow, and reports the most health ever taken in one go. */
	private static void onslaught(Bout t, int from, int to, List<String> types, float damage) {
		int[] n = {0};
		t.watch(from, to, () -> {
			if (n[0] % 4 == 0) {
				SpellEngine.strike(t.a, t.b, t.a, types.get(n[0] / 4 % types.size()), damage, new Vec3(0, 0.2, 0));
				SpellEngine.stagger(t.b, 14);
			}
			n[0]++;
		});
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void aLongEnoughComboCanKill(GameTestHelper helper) {
		Bout t = new Bout(helper, 3);
		onslaught(t, 0, 60, List.of("sunspear", "ember_lash", "strike", "meteor_dive"), 9);
		int[] hits = {0};
		t.watch(0, 60, () -> hits[0] = Math.max(hits[0], t.state(t.b).comboHits));
		t.end(70, () -> {
			check(helper, !t.b.isAlive(), "there is no limit to a combo, but it left " + t.b.getHealth());
			check(helper, hits[0] >= 5, "it should still take a good few hits, not " + hits[0]);
		});
	}

	@GameTest(maxTicks = 420, skyAccess = true, structure = ARENA)
	public void nobodyCanBeHeldForever(GameTestHelper helper) {
		Bout t = new Bout(helper, 3);
		onslaught(t, 0, 320, List.of("strike"), 0.5F);
		boolean[] safe = new boolean[1];
		t.watch(0, 360, () -> {
			t.b.setHealth(20);
			safe[0] |= t.state(t.b).invulnerable > 10 && t.state(t.b).comboHits == 0;
		});
		t.end(361, () -> check(helper, safe[0], "after fifteen seconds they should be let go, with a moment to get up"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void eachHitDoesLess(GameTestHelper helper) {
		Bout t = new Bout(helper, 3);
		float[] health = new float[4];
		health[0] = 20;
		for (int i = 1; i < 4; i++) {
			int n = i;
			t.at(i * 4, () -> {
				SpellEngine.strike(t.a, t.b, t.a, "ember_lash", 5, Vec3.ZERO);
				SpellEngine.stagger(t.b, 10);
				health[n] = t.b.getHealth();
			});
		}
		t.end(16, () -> {
			float first = health[0] - health[1];
			float second = health[1] - health[2];
			float third = health[2] - health[3];
			check(helper, first > 4.9 && second < first * 0.75 && third < second * 0.85, "expected shrinking hits, not " + first + ", " + second + ", " + third);
		});
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aLauncherOnlyWorksOnce(GameTestHelper helper) {
		Bout t = new Bout(helper, 3);
		double[] up = new double[2];
		for (int i = 0; i < 2; i++) {
			int n = i;
			t.at(2 + i * 6, () -> {
				SpellEngine.strike(t.a, t.b, t.a, "titans_rise", 1, new Vec3(0, 1, 0));
				SpellEngine.stagger(t.b, 20);
				up[n] = t.b.getDeltaMovement().y;
			});
		}
		t.end(14, () -> check(helper, up[0] > 0.9 && up[1] < 0.4, "the second should barely lift them: " + up[0] + ", " + up[1]));
	}

	// ---------------------------------------------------------------- the breaker

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void theBreakerFillsAndGetsYouOut(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		t.at(0, () -> check(helper, !SpellEngine.breakOut(t.b), "an empty breaker does nothing"));
		onslaught(t, 1, 10, List.of("sunspear", "ember_lash"), 7);
		t.at(12, () -> {
			check(helper, t.state(t.b).breaker >= SpellEngine.BREAKER_FULL, "should be full by now, not " + t.state(t.b).breaker);
			check(helper, t.state(t.b).stagger > 0, "should still be stuck");
			check(helper, SpellEngine.breakOut(t.b), "should break out");
			check(helper, t.state(t.b).stagger == 0 && t.state(t.b).breaker == 0, "should be free, with the breaker spent");
			check(helper, SpellEngine.tryCast(t.b, Spell.BLINK, Vec3.ZERO), "and able to act at once");
			check(helper, t.a.getDeltaMovement().horizontalDistance() > 0.5, "the attacker should be thrown off");
		});
		t.end(24, () -> {
		});
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void theBreakerCannotBeWasted(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		t.at(1, () -> {
			t.state(t.b).breaker = SpellEngine.BREAKER_FULL;
			check(helper, !SpellEngine.breakOut(t.b) && t.state(t.b).breaker == SpellEngine.BREAKER_FULL, "nothing to break out of");
		});
		t.end(3, () -> {
		});
	}

	// ---------------------------------------------------------------- the point of it all

	/** Strikes, launcher, air strikes, spells: thirteen hits on a normal amount of mana. */
	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void thirteenHitsOnOneManaBar(GameTestHelper helper) {
		Bout t = new Bout(helper, 2);
		// null means a string of strikes
		Spell[] plan = {null, Spell.ASTRAL_PALM, null, Spell.PHOENIX_RISE, null, Spell.EMBER_LASH, Spell.METEOR_DIVE};
		int[] next = {0};
		int[] best = {0};
		int[] gap = {0};
		boolean[] fresh = {false};
		t.watch(0, 150, () -> {
			CasterState state = t.state(t.a);
			CasterState theirs = t.state(t.b);
			best[0] = Math.max(best[0], theirs.comboHits);
			if (theirs.comboHits > 0 && theirs.comboHits < 13 && theirs.stagger <= 0) {
				gap[0]++;
			}
			t.look();
			if (next[0] >= plan.length) {
				return;
			}
			if (plan[next[0]] == null) {
				// The spell before has to land before the hands are free again.
				fresh[0] |= Strikes.step(state) < Strikes.STRING;
				if (!fresh[0]) {
					return;
				}
				if (Strikes.step(state) >= Strikes.STRING) {
					fresh[0] = false;
					next[0]++;
				} else {
					Strikes.press(t.a, false, false, false);
					return;
				}
			}
			if (next[0] < plan.length && plan[next[0]] != null) {
				if (state.casting != plan[next[0]] && (state.casting == null || state.hitConfirm > 0)) {
					SpellEngine.tryCast(t.a, plan[next[0]], Vec3.ZERO);
				}
				if (state.casting == plan[next[0]]) {
					next[0]++;
				}
			}
		});
		t.end(150, () -> {
			flopfleee.projectmagus.ProjectMagus.LOGGER.info("[strike test] {} hits, {} free ticks, {} health left, got to step {}", best[0], gap[0], t.b.getHealth(), next[0]);
			check(helper, best[0] >= 13, "expected thirteen hits, but got " + best[0] + " and reached step " + next[0]);
		});
	}

	@GameTest(structure = ARENA)
	public void everySpellHasAnInputOfItsOwn(GameTestHelper helper) {
		java.util.Map<String, Spell> taken = new java.util.HashMap<>();
		for (Spell spell : Spell.ALL) {
			String input = flopfleee.projectmagus.magic.Notation.of(spell);
			boolean ring = spell.tier != SpellTier.MYTHIC && spell.tier != SpellTier.ULTIMATE;
			helper.assertTrue(ring == (input != null), Component.literal(spell + " is " + input));
			if (input != null) {
				helper.assertTrue(input.matches("[DBF]{2,3}[1-4]"), Component.literal(spell + " is " + input));
				Spell other = taken.put(input, spell);
				helper.assertTrue(other == null, Component.literal(input + " is both " + spell + " and " + other));
			}
		}
		helper.assertTrue(flopfleee.projectmagus.magic.Notation.of(Spell.FIRE_EATER).equals("DB3"), Component.literal("eating fire is down, back, front kick"));
		helper.succeed();
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void aKickKicksAndARoundhouseSendsThemAway(GameTestHelper helper) {
		against(helper, new Strikes.Press(false, false, false, false, false, 3), Strikes.Kind.KICK, false, false);
	}
}
