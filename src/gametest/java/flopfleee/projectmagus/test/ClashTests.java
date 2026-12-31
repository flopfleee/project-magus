package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.ClashEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Clash;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** Attacks that meet head on lock, whoever pushes harder wins, and nobody gets stuck. */
public class ClashTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static final class Pair {
		final GameTestHelper helper;
		final Mannequin a;
		final Mannequin b;
		int seen;

		/** @param mashA presses a second */
		Pair(GameTestHelper helper, double apart, float mashA, float mashB) {
			this.helper = helper;
			a = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(4.5, 1, 10.5)), -90, "storm_caller", Component.literal("A"));
			b = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(4.5 + apart, 1, 10.5)), 90, "bone_warden", Component.literal("B"));
			for (Mannequin[] pair : new Mannequin[][] {{a, b}, {b, a}}) {
				CasterState state = SpellEngine.state(pair[0]);
				state.forcedTarget = pair[1];
				state.onlyHarms = pair[1];
				state.freeCasting = true;
				state.mash = pair[0] == a ? mashA : mashB;
			}
			for (int t = 1; t < 190; t++) {
				helper.runAtTickTime(t, () -> seen += clash() == null ? 0 : 1);
			}
		}

		ClashEntity clash() {
			return helper.getEntities(MagusEntities.CLASH).stream().filter(e -> e.stage() == ClashEntity.LOCKED).findFirst().orElse(null);
		}

		Pair cast(Mannequin mage, int tick, Spell spell) {
			helper.runAtTickTime(tick, () -> check(helper, SpellEngine.tryCast(mage, spell, Vec3.ZERO), "should cast " + spell));
			return this;
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				checks.run();
				check(helper, SpellEngine.state(a).clash == null && SpellEngine.state(b).clash == null && SpellEngine.state(a).rooted == 0 && !a.isNoGravity(), "nobody should be stuck afterwards");
				a.discard();
				b.discard();
				helper.succeed();
			});
		}
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void twoBeamsLockAndTheHarderPusherWins(GameTestHelper helper) {
		Pair p = new Pair(helper, 11, 10, 0);
		p.cast(p.a, 1, Spell.FIRE_EATER).cast(p.b, 1, Spell.FIRE_EATER);
		p.end(150, () -> {
			check(helper, p.seen > 5, "they should have locked");
			check(helper, p.a.getHealth() == 20, "the winner should be unhurt, not at " + p.a.getHealth());
			check(helper, p.b.getHealth() < 12, "the loser should have got both, but has " + p.b.getHealth());
		});
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void nobodyPushingIsADraw(GameTestHelper helper) {
		Pair p = new Pair(helper, 11, 0, 0);
		p.cast(p.a, 1, Spell.SUNSPEAR).cast(p.b, 1, Spell.SUNSPEAR);
		p.end(140, () -> check(helper, p.seen >= ClashEntity.LASTS - 3 && p.a.getHealth() == 20 && p.b.getHealth() == 20, "should run out of time and hurt neither: " + p.seen + " ticks, " + p.a.getHealth() + ", " + p.b.getHealth()));
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void aSpearCanHoldOffABeam(GameTestHelper helper) {
		Pair p = new Pair(helper, 12, 0, 10);
		p.cast(p.a, 1, Spell.FIRE_EATER).cast(p.b, Spell.FIRE_EATER.windup - Spell.SUNSPEAR.windup + 2, Spell.SUNSPEAR);
		p.end(160, () -> check(helper, p.seen > 5 && p.b.getHealth() == 20 && p.a.getHealth() < 14, "the spear should win: " + p.seen + " ticks, " + p.a.getHealth() + ", " + p.b.getHealth()));
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void fistsAndCrescentsClashToo(GameTestHelper helper) {
		Pair p = new Pair(helper, 12, 0, 10);
		p.cast(p.a, 1, Spell.EMERALD_FIST).cast(p.b, 4, Spell.REAPERS_CRESCENT);
		p.end(150, () -> check(helper, p.seen > 5 && p.b.getHealth() == 20 && p.a.getHealth() < 20, "should lock, and B win"));
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void anAutoclickerIsNoHelp(GameTestHelper helper) {
		Pair p = new Pair(helper, 11, 0, 0);
		p.cast(p.a, 1, Spell.SUNSPEAR).cast(p.b, 1, Spell.SUNSPEAR);
		float[] before = new float[1];
		helper.runAtTickTime(25, () -> {
			before[0] = p.clash().power();
			for (int i = 0; i < 500; i++) {
				Clash.push(p.a);
			}
		});
		helper.runAtTickTime(32, () -> check(helper, p.clash().power() != before[0] && Math.abs(p.clash().power() - before[0]) < 0.12F, "five hundred presses in a tick should count as one, but it moved " + (p.clash().power() - before[0])));
		p.end(140, () -> {
		});
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void somebodyElseCanSettleIt(GameTestHelper helper) {
		Pair p = new Pair(helper, 11, 0, 0);
		p.cast(p.a, 1, Spell.SUNSPEAR).cast(p.b, 1, Spell.SUNSPEAR);
		helper.runAtTickTime(30, () -> p.a.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 4));
		p.end(60, () -> check(helper, p.seen < 30 && p.b.getHealth() == 20 && p.a.getHealth() < 14, "being hit from outside should lose it"));
	}
}
