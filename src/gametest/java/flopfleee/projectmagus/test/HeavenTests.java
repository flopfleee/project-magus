package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.MichaelEntity;
import flopfleee.projectmagus.entity.MichaelEntity.Act;
import flopfleee.projectmagus.heaven.Heaven;
import flopfleee.projectmagus.heaven.SilverCity;
import flopfleee.projectmagus.hell.PrivateLevel;
import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Vow;
import flopfleee.projectmagus.ritual.DawnRite;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The Silver City, and the one who lives there. */
public class HeavenTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	/** Somebody who has kept their word, and a list of things to do with them, each as soon as the one before it has come true. */
	private static final class Visit {
		final GameTestHelper helper;
		final ServerPlayer player;
		final Vec3 from;
		final List<Runnable> steps = new ArrayList<>();
		final List<BooleanSupplier> waits = new ArrayList<>();
		final List<String> names = new ArrayList<>();
		int next;
		int since;

		Visit(GameTestHelper helper, Vow... vows) {
			this.helper = helper;
			player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
			player.setPos(player.position().subtract(0, 1, 0));
			from = player.position();
			for (Vow vow : vows) {
				Grace.swear(player, vow);
			}
			Grace.set(player, Grace.of(player).at(100));
			Spellbook.set(player, Spellbook.of(player).learn(Spell.FROST_FANGS));
			then("the start", () -> true, () -> check(helper, Heaven.ascend(player), "they should be let in"));
			then("the way up", () -> heaven() != null && heaven().stage() == Heaven.Stage.FIGHTING, () -> michael().obedient = true);
		}

		void then(String name, BooleanSupplier when, Runnable action) {
			names.add(name);
			waits.add(when);
			steps.add(action);
		}

		Heaven heaven() {
			return Heaven.of(player);
		}

		MichaelEntity michael() {
			return heaven().michael();
		}

		void run(int patience) {
			helper.onEachTick(() -> {
				if (next >= steps.size()) {
					return;
				}
				if (player.isChangingDimension()) {
					player.hasChangedDimension();
				}
				if (!player.connection.hasClientLoaded()) {
					player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
				}
				since++;
				if (waits.get(next).getAsBoolean()) {
					steps.get(next).run();
					next++;
					since = 0;
					if (next == steps.size()) {
						Heaven.release(player);
						helper.getLevel().getServer().getPlayerList().remove(player);
						helper.succeed();
					}
				} else if (since > patience) {
					String stuck = names.get(next);
					next = steps.size();
					Heaven.release(player);
					helper.getLevel().getServer().getPlayerList().remove(player);
					check(helper, false, "waited too long for " + stuck);
				}
			});
		}

		/** Puts them somewhere around him, with him looking the way he was. */
		void stand(double x, double z) {
			player.setPos(michael().getX() + x, SilverCity.FLOOR, michael().getZ() + z);
		}

		void hit(LivingEntity what, float damage) {
			what.setInvulnerableTime(0);
			SpellEngine.state(player).invulnerable = 0;
			SpellEngine.strike(player, what, player, "frost_fangs", damage, Vec3.ZERO);
		}

		void hurtable() {
			SpellEngine.state(player).invulnerable = 0;
			player.setInvulnerableTime(0);
			player.setHealth(player.getMaxHealth());
		}

		boolean back() {
			return heaven() == null && player.level() == helper.getLevel() && player.position().distanceTo(from) < 1.5;
		}
	}

	@GameTest(maxTicks = 40, structure = ARENA, skyAccess = true)
	public void nobodyIsAskedBeforeAHundred(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Grace.swear(player, Vow.MERCY);
		Grace.set(player, Grace.of(player).at(99));
		check(helper, "grace".equals(DawnRite.ASCEND.problem(player)), "ninety-nine isn't a hundred");
		Grace.set(player, Grace.of(player).at(100));
		check(helper, DawnRite.ASCEND.problem(player) == null && Heaven.refuses(player) == null, "a hundred is");
		Grace.set(player, Grace.of(player).blessed(true));
		check(helper, "blessed".equals(DawnRite.ASCEND.problem(player)), "and once is enough");
		helper.getLevel().getServer().getPlayerList().remove(player);
		helper.succeed();
	}

	@GameTest(maxTicks = 2600, structure = ARENA, skyAccess = true)
	public void upAndBackHavingWon(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.COURAGE);
		v.then("a moment", () -> v.since > 5, () -> {
			check(helper, PrivateLevel.is(v.player.level(), PrivateLevel.Kind.HEAVEN) && !PrivateLevel.is(v.player.level(), PrivateLevel.Kind.HELL), "they should be in heaven, and not in hell");
			check(helper, v.player.level().getBlockState(v.player.blockPosition().below()).isSolid(), "on something solid");
			check(helper, v.michael().phase() == 1, "with him at the gate");
			v.hit(v.michael(), 5000);
			check(helper, v.michael().act() == Act.MIRROR && v.michael().getHealth() > v.michael().getMaxHealth() * 0.6F, "no hit should skip a part of him: " + v.michael().getHealth());
		});
		v.then("themselves", () -> v.michael().reflection() != null, () -> {
			LivingEntity self = v.michael().reflection().body();
			check(helper, self.getMaxHealth() == v.player.getMaxHealth(), "it should be as tough as they are");
			check(helper, Grace.of(self).keeps(Vow.COURAGE), "and have sworn what they swore");
			float was = v.michael().getHealth();
			v.hit(v.michael(), 50);
			check(helper, v.michael().getHealth() == was, "he can't be touched from down there");
			self.setInvulnerableTime(0);
			self.hurtServer(v.heaven().level(), v.heaven().level().damageSources().genericKill(), 1000);
		});
		v.then("the wings", () -> v.michael().phase() == 3 && v.michael().act() == Act.NONE, () -> {
			check(helper, v.michael().reflection() == null, "there should only be one of them again");
			v.michael().setHealth(v.michael().getMaxHealth() * 0.22F);
		});
		v.then("some of the city to go", () -> v.heaven().city().edge() < 21, () -> {
			check(helper, v.heaven().level().getBlockState(new BlockPos(0, SilverCity.FLOOR - 1, 23)).isAir(), "the edge should be gone");
			check(helper, !v.heaven().level().getBlockState(new BlockPos(0, SilverCity.FLOOR - 1, 12)).isAir(), "and the middle shouldn't");
			v.stand(2, 2);
			v.hit(v.michael(), 5000);
			check(helper, v.michael().isAlive() && v.michael().act() == Act.YIELD, "nobody kills him");
		});
		v.then("him to have waited", () -> v.michael().act() == Act.YIELD && v.since > 80, () -> {
			v.stand(0, 2.5);
			v.player.setShiftKeyDown(true);
		});
		v.then("the sword", () -> v.michael().act() == Act.GIVE, () -> {
		});
		v.then("the way home", v::back, () -> {
			check(helper, Grace.of(v.player).blessed() && Spellbook.of(v.player).knows(Spell.ARCHANGELS_SWORD), "they should have what they went for");
			check(helper, !Heaven.ascend(v.player) || Heaven.release(v.player), "and be let go of again");
		});
		v.run(900);
	}

	@GameTest(maxTicks = 1500, structure = ARENA, skyAccess = true)
	public void upAndBackHavingLost(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.HONOUR);
		v.then("a moment", () -> v.since > 5, () -> {
			v.hurtable();
			v.player.hurtServer(v.heaven().level(), v.heaven().level().damageSources().genericKill(), 1000);
			check(helper, v.player.isAlive() && v.heaven().stage() == Heaven.Stage.LOST, "falling short isn't dying");
			check(helper, Grace.of(v.player).points() == Heaven.HUMBLED, "half of it should be gone already: " + Grace.of(v.player).points());
		});
		v.then("the way home", v::back, () -> {
			check(helper, !Grace.of(v.player).blessed() && Grace.of(v.player).points() == Heaven.HUMBLED, "and still be gone");
			check(helper, Grace.of(v.player).keeps(Vow.HONOUR), "but not the vow");
			check(helper, "grace".equals(DawnRite.ASCEND.problem(v.player)), "and they can't go straight back");
		});
		v.run(600);
	}

	@GameTest(maxTicks = 1100, structure = ARENA, skyAccess = true)
	public void hisShieldIsForTheFrontAndHittingItIsAMistake(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.COURAGE);
		float[] lost = new float[2];
		v.then("him to look", () -> v.since > 50, () -> {
			MichaelEntity michael = v.michael();
			Vec3 ahead = Vec3.directionFromRotation(0, michael.getYRot());
			float was = michael.getHealth();
			v.stand(ahead.x * 3, ahead.z * 3);
			v.hit(michael, 20);
			lost[0] = was - michael.getHealth();
			was = michael.getHealth();
			v.stand(-ahead.x * 3, -ahead.z * 3);
			v.hit(michael, 20);
			lost[1] = was - michael.getHealth();
			check(helper, lost[0] > 0 && Math.abs(lost[1] - lost[0] * 2) < 0.5F, "the front should take half what the back does: " + lost[0] + ", " + lost[1]);
			v.stand(ahead.x * 3, ahead.z * 3);
			michael.begin(Act.GUARD);
		});
		v.then("the shield to come up", () -> v.since > 16, () -> {
			float was = v.michael().getHealth();
			v.hit(v.michael(), 20);
			check(helper, v.michael().getHealth() == was && v.michael().act() == Act.RIPOSTE, "hitting it should do nothing but annoy him");
			v.hurtable();
		});
		v.then("the answer", () -> v.michael().act() == Act.NONE, () -> {
			check(helper, v.player.getHealth() < v.player.getMaxHealth(), "and he should have hit back");
			v.michael().begin(Act.GUARD);
		});
		v.then("nobody to fall for it", () -> v.michael().act() == Act.NONE, () -> {
			v.michael().jolt(250);
			check(helper, v.michael().act() == Act.KNEEL && v.michael().frailty(null) > 1, "enough parries should bring him to one knee");
		});
		v.run(600);
	}

	@GameTest(maxTicks = 1100, structure = ARENA, skyAccess = true)
	public void aBrokenVowDoesHimGood(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.HONOUR, Vow.MERCY);
		v.then("a moment", () -> v.since > 5, () -> {
			v.michael().setHealth(v.michael().getMaxHealth() * 0.75F);
			Grace.breaks(v.player, Vow.HONOUR);
			check(helper, v.michael().getHealth() > v.michael().getMaxHealth() * 0.85F, "he should be better for it: " + v.michael().getHealth());
			check(helper, Grace.of(v.player).points() == 85, "and they should be worse: " + Grace.of(v.player).points());
			v.michael().skipTo(3);
			Grace.breaks(v.player, Vow.MERCY);
			check(helper, v.michael().getHealth() <= v.michael().getMaxHealth() * 0.67F, "but it shouldn't undo what was done before");
		});
		v.run(600);
	}

	@GameTest(maxTicks = 1500, structure = ARENA, skyAccess = true)
	public void theVerdictSparesWhereTheyKeptTheirWord(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.HONOUR, Vow.MERCY, Vow.COURAGE);
		Vec3[] safe = new Vec3[1];
		v.then("a moment", () -> v.since > 5, () -> {
			v.michael().skipTo(3);
			v.player.setPos(SilverCity.CENTRE);
			v.michael().begin(Act.VERDICT);
		});
		v.then("the circles", () -> v.michael().refuge(v.player) != null, () -> {
			safe[0] = v.michael().refuge(v.player);
			v.player.setPos(safe[0]);
			check(helper, v.michael().refuge(v.player) == null, "that should be one of them");
			v.hurtable();
		});
		v.then("the light", () -> v.since > MichaelEntity.VERDICT_AT - 30 + 4, () -> {
			check(helper, v.player.getHealth() == v.player.getMaxHealth(), "nothing should touch them there: " + v.player.getHealth());
			v.player.setPos(SilverCity.CENTRE);
			v.michael().begin(Act.VERDICT);
		});
		v.then("the circles again", () -> v.since > 32 && v.michael().refuge(v.player) != null, () -> {
			v.player.setPos(SilverCity.CENTRE);
			v.hurtable();
		});
		v.then("the light again", () -> v.since > MichaelEntity.VERDICT_AT - 30 + 4, () -> check(helper, v.player.getHealth() < v.player.getMaxHealth(), "and it should anywhere else"));
		v.run(600);
	}

	@GameTest(maxTicks = 1300, structure = ARENA, skyAccess = true)
	public void theLongSwordCanBeJumped(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.COURAGE);
		v.then("a moment", () -> v.since > 5, () -> {
			v.michael().skipTo(3);
			v.player.setPos(SilverCity.CENTRE.add(0, 1.2, 8));
			v.michael().begin(Act.DAY);
		});
		v.then("it to go round", () -> {
			v.player.setPos(SilverCity.CENTRE.add(0, 1.2, 8));
			v.player.setDeltaMovement(Vec3.ZERO);
			SpellEngine.state(v.player).invulnerable = 0;
			return v.michael().act() == Act.NONE;
		}, () -> {
			check(helper, v.player.getHealth() == v.player.getMaxHealth(), "it should go under anybody in the air: " + v.player.getHealth());
			v.michael().begin(Act.DAY);
		});
		v.then("it to go round again", () -> {
			if (v.player.getHealth() == v.player.getMaxHealth()) {
				v.player.setPos(SilverCity.CENTRE.add(0, 0, 8));
				SpellEngine.state(v.player).invulnerable = 0;
			}
			return v.michael().act() == Act.NONE;
		}, () -> check(helper, v.player.getHealth() < v.player.getMaxHealth(), "and not under anybody who isn't"));
		v.run(600);
	}

	@GameTest(maxTicks = 1500, structure = ARENA, skyAccess = true)
	public void theyCanLetThemselvesGo(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.MERCY);
		v.then("a moment", () -> v.since > 5, () -> v.hit(v.michael(), 5000));
		v.then("themselves", () -> v.michael().reflection() != null, () -> {
			LivingEntity self = v.michael().reflection().body();
			self.setHealth(self.getMaxHealth() * 0.3F);
			v.hit(self, 2);
			check(helper, self.getHealth() < self.getMaxHealth() * 0.25F && self.isAlive(), "it should be on its knees: " + self.getHealth());
		});
		v.then("it to be spared", () -> v.michael().act() == Act.UNFOLD, () -> check(helper, Grace.of(v.player).keeps(Vow.MERCY), "with the vow kept"));
		v.run(600);
	}

	/** From the gate to the sword, with nobody telling him what to do. */
	@GameTest(maxTicks = 9000, structure = ARENA, skyAccess = true)
	public void aWholeFight(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.COURAGE, Vow.POVERTY);
		float[] taken = new float[1];
		v.then("a moment", () -> v.since > 5, () -> v.michael().obedient = false);
		v.then("him to have seen enough", () -> {
			MichaelEntity michael = v.michael();
			taken[0] += v.player.getMaxHealth() - v.player.getHealth();
			v.player.setHealth(v.player.getMaxHealth());
			if (v.player.getY() < SilverCity.FLOOR - 2) {
				v.player.setPos(SilverCity.CENTRE);
			}
			if (v.since % 20 == 0) {
				if (michael.reflection() != null) {
					v.hit(michael.reflection().body(), 4);
				} else if (michael.act() != Act.GUARD) {
					v.hit(michael, 5);
				}
			}
			return michael.act() == Act.YIELD;
		}, () -> {
			System.out.println("MICHAEL " + v.since + " ticks, somebody standing still took " + taken[0] + " " + v.michael().done());
			for (Act act : List.of(Act.COMBO, Act.SPEARS, Act.MIRROR, Act.UNFOLD, Act.VERDICT, Act.DIVE, Act.DAY)) {
				check(helper, v.michael().done().getOrDefault(act, 0) > 0, "he should have got round to " + act);
			}
			check(helper, v.heaven().city().edge() < 17, "with most of the edge gone: " + v.heaven().city().edge());
		});
		v.run(8500);
	}

	/** Nothing he does should be able to hurt somebody who does what the marks tell them to, or leave him stuck. */
	@GameTest(maxTicks = 2600, structure = ARENA, skyAccess = true)
	public void everythingHeDoesFinishes(GameTestHelper helper) {
		Visit v = new Visit(helper, Vow.COURAGE);
		for (Act act : List.of(Act.SWEEP, Act.COMBO, Act.THRUST, Act.BASH, Act.SPEARS, Act.GUARD)) {
			v.then("before " + act, () -> {
				v.player.setHealth(v.player.getMaxHealth());
				return v.michael().act() == Act.NONE;
			}, () -> v.michael().begin(act));
		}
		v.then("the first part", () -> v.michael().act() == Act.NONE, () -> v.michael().skipTo(3));
		for (Act act : MichaelEntity.ALOFT) {
			v.then("before " + act + " aloft", () -> {
				SpellEngine.state(v.player).invulnerable = 20;
				return v.michael().act() == Act.NONE;
			}, () -> v.michael().begin(act));
		}
		v.then("the last of them", () -> v.michael().act() == Act.NONE, () -> {
			check(helper, v.michael().position().subtract(SilverCity.CENTRE).horizontalDistance() < SilverCity.RADIUS + 1, "and he should still be over the court: " + v.michael().position());
			check(helper, Math.abs(v.michael().getY() - SilverCity.FLOOR) < 2, "and near the floor: " + v.michael().getY());
		});
		v.run(600);
	}
}
