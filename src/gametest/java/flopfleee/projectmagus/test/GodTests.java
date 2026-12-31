package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.NoctharothEntity;
import flopfleee.projectmagus.entity.NoctharothEntity.Act;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** Noctharoth: it can cast everything, can't be pushed about, and what it does of its own can be answered. */
public class GodTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** Everyone here is moved about by hand, sometimes off the edge of the test floor or into the barrier round it. Only the fight counts. */
	static {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!entity.entityTags().contains("projectmagus.test_god") || source.getEntity() != null);
	}

	private static final class Fight {
		final GameTestHelper helper;
		final NoctharothEntity god;
		final Mannequin mage;

		Fight(GameTestHelper helper, float health, boolean obedient) {
			this.helper = helper;
			god = MagusEntities.NOCTHAROTH.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
			god.temper(500, 1, 1);
			Vec3 at = helper.absoluteVec(new Vec3(5.5, 1, 10.5));
			god.snapTo(at.x, at.y, at.z, -90, 0);
			helper.getLevel().addFreshEntity(god);
			god.obedient = obedient;
			Vec3 there = helper.absoluteVec(new Vec3(14.5, 1, 10.5));
			mage = DuelManager.spawnMage(helper.getLevel(), there, 90, "bone_warden", Component.literal("Mage"));
			mage.addTag("projectmagus.test_god");
			mage.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
			mage.setHealth(health);
			SpellEngine.state(god).onlyHarms = mage;
			SpellEngine.state(mage).onlyHarms = god;
			SpellEngine.state(mage).forcedTarget = god;
			god.setPrey(mage);
			god.begin(Act.NONE);
		}

		void done() {
			god.discard();
			mage.discard();
			helper.succeed();
		}
	}

	@GameTest(maxTicks = 6000, skyAccess = true, structure = ARENA)
	public void itCastsEverySpellThereIs(GameTestHelper helper) {
		Fight f = new Fight(helper, 1000, true);
		Set<Spell> cast = EnumSet.noneOf(Spell.class);
		Set<Spell> hurt = EnumSet.noneOf(Spell.class);
		List<Spell> left = new ArrayList<>(Spell.BY_TIER.stream().filter(spell -> !spell.isDark()).toList());
		int[] wait = {0};
		Spell[] now = {null};
		float[] before = {1000};
		Vec3 home = f.mage.position();
		Vec3 stage = f.god.position();
		helper.onEachTick(() -> {
			CasterState state = SpellEngine.state(f.god);
			if (now[0] != null) {
				if (state.casting == now[0] && state.castTick >= now[0].windup) {
					cast.add(now[0]);
				}
				if (f.mage.getHealth() < before[0]) {
					hurt.add(now[0]);
				}
			}
			f.god.setHealth(500);
			if (--wait[0] > 0) {
				return;
			}
			if (left.isEmpty()) {
				Set<Spell> missed = EnumSet.allOf(Spell.class);
				missed.removeAll(cast);
				missed.removeIf(spell -> spell.isUltimate() || spell.isDark()); // those belong to mages
				Set<Spell> harmless = EnumSet.noneOf(Spell.class);
				for (Spell spell : Spell.ALL) {
					if (spell.kind == flopfleee.projectmagus.magic.SpellKind.ASSAULT && !spell.isUltimate() && !spell.isDark() && !hurt.contains(spell)) {
						harmless.add(spell);
					}
				}
				System.out.println("GOD cast " + cast.size() + " of " + Spell.ALL.length + ", attacks that hurt nobody: " + harmless);
				check(helper, missed.isEmpty(), "it never got these out: " + missed);
				check(helper, harmless.size() <= 6, "too many of its attacks do nothing: " + harmless);
				f.done();
				return;
			}
			// Everything back where it was, and the next one.
			for (var magic : helper.getLevel().getEntitiesOfClass(flopfleee.projectmagus.entity.MagicEntity.class, f.god.getBoundingBox().inflate(70), e -> e.getOwner() == f.god)) {
				magic.discard();
			}
			SpellEngine.renew(f.god);
			SpellEngine.renew(f.mage);
			SpellEngine.state(f.god).onlyHarms = f.mage;
			SpellEngine.state(f.mage).onlyHarms = f.god;
			f.mage.setHealth(1000);
			before[0] = 1000;
			Spell next = left.removeFirst();
			double gap = next.range > 0 && next.range < 5 ? 2.6 : next.range > 0 && next.range < 8 ? 4.5 : 8;
			f.god.setPos(stage);
			f.mage.setPos(stage.add(gap, 0, 0));
			f.mage.setDeltaMovement(Vec3.ZERO);
			f.god.setPrey(f.mage);
			SpellEngine.state(f.god).freeCasting = true;
			SpellEngine.state(f.god).forcedTarget = f.mage;
			f.god.setYRot(-90);
			now[0] = next;
			check(helper, f.god.tell(next), "it could not start " + next);
			wait[0] = next.totalTicks() + (next == Spell.COLOSSUS ? 90 : next.needsRelic() ? 110 : next == Spell.DAMOCLES || next == Spell.ECHO_OF_PAIN ? 100 : next == Spell.VOID_STAR || next == Spell.WILL_O_WISPS ? 60 : 34);
		});
	}

	@GameTest(maxTicks = 3600, skyAccess = true, structure = ARENA)
	public void leftToItselfItGoesThroughItsOwnSpells(GameTestHelper helper) {
		Fight f = new Fight(helper, 1000, false);
		f.god.temper(500, 0.2F, 0.5F);
		Set<Act> hurt = EnumSet.noneOf(Act.class);
		float[] before = {1000};
		helper.onEachTick(() -> {
			if (f.mage.getHealth() < before[0] - 0.01F) {
				hurt.add(f.god.act());
			}
			f.mage.setHealth(1000);
			before[0] = 1000;
			int phase = f.god.phase();
			if (phase == 1) {
				check(helper, f.god.told().isEmpty() && f.god.done().keySet().stream().allMatch(act -> act.phase == 1), "too soon for some of these: " + f.god.done());
			}
			if (phase < 3 && helper.getTick() > (phase == 1 ? 700 : 1500) && SpellEngine.strike(f.mage, f.god, f.mage, "sunspear", 900, Vec3.ZERO)) {
				check(helper, f.god.phase() == phase + 1 && f.god.act() == Act.ECLIPSE && f.god.getHealth() > 150, "one hit should end one phase, and only one: phase " + f.god.phase() + " " + f.god.act() + " " + f.god.getHealth());
			}
			if (phase == 3 && f.god.getHealth() < 160) {
				f.god.setHealth(170);
			}
			if (helper.getTick() == 1800) {
				SpellEngine.tryCast(f.mage, Spell.SUNSPEAR, Vec3.ZERO); // something for it to steal
			}
			Vec3 middle = helper.absoluteVec(new Vec3(10.5, 1, 10.5));
			if (f.mage.position().distanceTo(middle) > 12) {
				f.mage.setPos(middle);
			}
		});
		helper.succeedWhen(() -> {
			Set<Act> missing = EnumSet.copyOf(NoctharothEntity.DARK);
			missing.removeAll(f.god.done().keySet());
			check(helper, helper.getTick() > 1800 && missing.isEmpty() && f.god.told().containsKey(Spell.SUNSPEAR), "still to come: " + missing + ", stolen " + f.god.stolen() + ", thrown back " + f.god.told().keySet());
			System.out.println("GOD went through its own in " + helper.getTick() + " ticks: " + f.god.done() + " hurt during " + hurt);
			f.god.discard();
			f.mage.discard();
		});
	}

	/** Runs one of its spells against somebody who does something about it, or nothing. @return how much it hurt them */
	private static void face(GameTestHelper helper, Act act, int ticks, double apart, java.util.function.Consumer<Fight> each, java.util.function.Consumer<Fight> end) {
		Fight f = new Fight(helper, 1000, true);
		f.mage.setPos(f.god.position().add(apart, 0, 0));
		helper.runAtTickTime(2, () -> f.god.begin(act));
		helper.onEachTick(() -> each.accept(f));
		helper.runAtTickTime(ticks, () -> {
			end.accept(f);
			f.done();
		});
	}

	private static void hurts(GameTestHelper helper, Act act, int ticks, double apart) {
		face(helper, act, ticks, apart, f -> {
		}, f -> check(helper, f.mage.getHealth() < 1000, act + " should hurt someone who ignores it"));
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void rendCutsWhoeverIsInTheWay(GameTestHelper helper) {
		hurts(helper, Act.REND, 80, 8);
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void shadeStepComesUpUnderPeople(GameTestHelper helper) {
		hurts(helper, Act.SHADE_STEP, 90, 9);
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void aPinnedShadowLetsYouStandStill(GameTestHelper helper) {
		face(helper, Act.SHADOWSTITCH, 145, 8, f -> {
		}, f -> check(helper, f.mage.getHealth() == 1000, "staying put should be safe"));
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void aPinnedShadowTearsIfYouLeave(GameTestHelper helper) {
		face(helper, Act.SHADOWSTITCH, 100, 8, f -> {
			if (helper.getTick() == 50) {
				f.mage.setPos(f.mage.position().add(0, 0, 6));
			}
		}, f -> check(helper, f.mage.getHealth() < 1000, "leaving should hurt"));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void theNightClosesOnAnyoneLeftInside(GameTestHelper helper) {
		hurts(helper, Act.CLOSING_NIGHT, 110, 9);
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void thereIsAWayOutOfTheNight(GameTestHelper helper) {
		face(helper, Act.CLOSING_NIGHT, 110, 9, f -> {
			SpellEngine.state(f.mage).featherFall = 40; // the way out can be off the edge of the test floor
			Vec3 way = f.god.refuge(f.mage);
			if (way != null) {
				Vec3 step = way.subtract(f.mage.position()).multiply(1, 0, 1);
				f.mage.setPos(f.mage.position().add(step.length() < 0.27 ? step : step.normalize().scale(0.27))); // no faster than a sprint
			}
		}, f -> check(helper, f.mage.getHealth() == 1000, "running for the gap should be enough, health " + f.mage.getHealth()));
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void yourShadowCatchesYouIfYouStop(GameTestHelper helper) {
		hurts(helper, Act.OWN_SHADOW, 90, 9);
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void theEyeHurtsThoseWhoLook(GameTestHelper helper) {
		face(helper, Act.EYE, 70, 9, f -> DuelManager.turn(f.mage, f.god), f -> check(helper, f.mage.getHealth() < 1000, "looking should hurt"));
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void lookingAwayFromTheEyeIsSafe(GameTestHelper helper) {
		face(helper, Act.EYE, 70, 9, f -> f.mage.setYRot(-90), f -> check(helper, f.mage.getHealth() == 1000, "looking away should be safe"));
	}

	@GameTest(maxTicks = 180, skyAccess = true, structure = ARENA)
	public void theVeilGivesThingsBack(GameTestHelper helper) {
		face(helper, Act.VEIL, 140, 12, f -> {
			if (helper.getTick() == 14) {
				check(helper, !SpellEngine.strike(f.mage, f.god, f.mage, "sunspear", 20, Vec3.ZERO) && f.god.getHealth() == 500, "nothing should get in from out there");
			}
		}, f -> check(helper, f.mage.getHealth() < 1000, "it should all have come back"));
	}

	@GameTest(maxTicks = 180, skyAccess = true, structure = ARENA)
	public void theSunLands(GameTestHelper helper) {
		hurts(helper, Act.SUNFALL, 115, 9);
	}

	@GameTest(maxTicks = 180, skyAccess = true, structure = ARENA)
	public void enoughDamageMakesItDropTheSun(GameTestHelper helper) {
		face(helper, Act.SUNFALL, 115, 9, f -> {
			if (helper.getTick() == 60) {
				SpellEngine.strike(f.mage, f.god, f.mage, "sunspear", 40, Vec3.ZERO);
				check(helper, f.god.act() == Act.KNEEL, "it should have lost its grip, not " + f.god.act());
			}
		}, f -> check(helper, f.mage.getHealth() == 1000, "and nothing should have landed"));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void nothingThrowsItAbout(GameTestHelper helper) {
		Fight f = new Fight(helper, 1000, true);
		Vec3 stood = f.god.position();
		helper.runAtTickTime(5, () -> {
			f.mage.setPos(stood.add(4, 0, 0));
			for (int i = 0; i < 4; i++) {
				check(helper, SpellEngine.strike(f.mage, f.god, f.mage, "emerald_fist", 6, new Vec3(-2, 1, 0)), "it should be hurt");
			}
		});
		helper.runAtTickTime(20, () -> {
			check(helper, Math.abs(f.god.getY() - stood.y) < 1.2 && f.god.position().distanceTo(stood) < 4, "it should have stayed put, not gone to " + f.god.position().subtract(stood));
			check(helper, f.god.getHealth() < 480 && SpellEngine.state(f.god).stagger == 0, "hurt but not staggered");
			f.done();
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void enoughStaggersOpenItUp(GameTestHelper helper) {
		Fight f = new Fight(helper, 1000, true);
		helper.runAtTickTime(5, () -> {
			for (int i = 0; i < 24; i++) {
				SpellEngine.stagger(f.god, 16);
			}
			check(helper, f.god.act() == Act.KNEEL, "it should be off balance");
			float before = f.god.getHealth();
			SpellEngine.strike(f.mage, f.god, f.mage, "ember_lash", 10, Vec3.ZERO);
			float open = before - f.god.getHealth();
			f.god.begin(Act.NONE);
			before = f.god.getHealth();
			SpellEngine.strike(f.mage, f.god, f.mage, "ember_lash", 10, Vec3.ZERO);
			check(helper, open > (before - f.god.getHealth()) * 1.4F, "it should hurt more with its mouth open: " + open + " against " + (before - f.god.getHealth()));
			f.done();
		});
	}

	@GameTest(maxTicks = 260, skyAccess = true, structure = ARENA)
	public void standingInTheLightIsSafe(GameTestHelper helper) {
		Fight f = new Fight(helper, 1000, true);
		boolean[] hidden = {true};
		float[] seen = {1000};
		helper.runAtTickTime(2, () -> f.god.begin(Act.ECLIPSE));
		helper.onEachTick(() -> {
			if (hidden[0] && !f.god.lights().isEmpty()) {
				f.mage.setPos(f.god.lights().getFirst().add(0, 0.1, 0));
				f.mage.setDeltaMovement(Vec3.ZERO);
			}
			SpellEngine.state(f.mage).featherFall = 40; // some of the lights are past the edge of the test floor
		});
		helper.runAtTickTime(92, () -> {
			seen[0] = f.mage.getHealth();
			check(helper, seen[0] == 1000, "in the light nothing should happen, health " + seen[0]);
			hidden[0] = false;
		});
		helper.runAtTickTime(156, () -> {
			for (int i = 0; i < 40; i++) {
				Vec3 spot = f.god.position().add(Math.cos(i) * 5, 0, Math.sin(i) * 5);
				if (f.god.lights().stream().allMatch(light -> light.subtract(spot).horizontalDistance() > 5)) {
					f.mage.setPos(spot);
					return;
				}
			}
		});
		helper.runAtTickTime(200, () -> {
			check(helper, f.mage.getHealth() < 1000 || f.god.act() != Act.ECLIPSE, "in the dark it should hurt, health " + f.mage.getHealth() + " " + f.god.act());
			f.done();
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void itsOwnAttacksHurt(GameTestHelper helper) {
		Fight f = new Fight(helper, 1000, true);
		f.god.begin(Act.GRASP);
		helper.runAtTickTime(90, () -> {
			check(helper, f.mage.getHealth() < 1000, "standing still, a limb should have got them");
			f.mage.setHealth(1000);
			f.mage.setPos(f.god.position().add(3, 0, 0));
			f.god.begin(Act.SWALLOW);
		});
		helper.runAtTickTime(170, () -> {
			check(helper, f.mage.getHealth() < 1000, "it should have bitten them, they are " + f.mage.distanceTo(f.god) + " away");
			f.done();
		});
	}
}
