package flopfleee.projectmagus.test;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.duel.Difficulty;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.ExhibitionBout;
import flopfleee.projectmagus.duel.SparringBout;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/** The computer-controlled mages: live duels and the three sparring difficulties. */
public class DuelTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static ServerPlayer player(GameTestHelper helper, double x) {
		return MockPlayers.survival(helper, new Vec3(x, 1, 10.5));
	}

	@GameTest(maxTicks = 5, skyAccess = true)
	public void randomBooksAreAlwaysPlayable(GameTestHelper helper) {
		Set<Spell> everSeen = EnumSet.noneOf(Spell.class);
		for (int seed = 0; seed < 300; seed++) {
			Set<Spell> book = ExhibitionBout.randomBook(new Random(seed));
			check(helper, book.size() == 8, "a book should hold eight spells: " + book);
			check(helper, book.stream().filter(s -> s.kind == SpellKind.WARD).count() == 2, "a book needs two wards: " + book);
			check(helper, book.stream().anyMatch(s -> s.kind == SpellKind.MOTION), "a book needs a way to dodge: " + book);
			everSeen.addAll(book);
		}
		everSeen.add(Spell.DOORWAYS); // needs a plan, so computer mages leave it alone
		check(helper, everSeen.containsAll(Spell.LEARNABLE), "every spell should turn up sooner or later");
		helper.succeed();
	}

	@GameTest(maxTicks = 5, skyAccess = true)
	public void nobodyBringsMoreThanEightSpells(GameTestHelper helper) {
		for (int seed = 0; seed < 300; seed++) {
			Random random = new Random(seed);
			Set<Spell> armed = ExhibitionBout.randomBook(random, Spell.LEARNABLE, Spell.COLOSSUS);
			check(helper, armed.size() == 8 && armed.contains(Spell.COLOSSUS), "a relic counts as one of the eight: " + armed);
			for (Difficulty difficulty : Difficulty.values()) {
				Set<Spell> book = difficulty.book(random);
				check(helper, book.size() == 8 && book.stream().noneMatch(Spell::needsRelic), difficulty + " should have eight ordinary spells: " + book);
				check(helper, book.stream().filter(s -> s.kind == SpellKind.ASSAULT).count() >= 4, difficulty + " needs enough to attack with: " + book);
			}
		}
		helper.succeed();
	}

	private static void liveDuel(GameTestHelper helper) {
		ServerPlayer viewer = player(helper, 4);
		ExhibitionBout bout = ExhibitionBout.begin(viewer, false);
		for (int tick = 1; tick < 3100; tick++) {
			int now = tick;
			helper.runAtTickTime(tick, () -> {
				if (bout.winner() != null) {
					ProjectMagus.LOGGER.info("[duel test] won after {} seconds with {} of 40 health left", now / 20, bout.winner().getHealth());
					check(helper, viewer.getHealth() == 20, "the audience should not get hurt");
					check(helper, now > 100, "it was over in a flash");
					DuelManager.stopInvolving(bout.first());
					viewer.discard();
					helper.succeed();
				}
			});
		}
	}

	@GameTest(maxTicks = 3200, skyAccess = true, structure = ARENA)
	public void aLiveDuelHasAWinner(GameTestHelper helper) {
		liveDuel(helper);
	}

	@GameTest(maxTicks = 3200, skyAccess = true, structure = ARENA)
	public void anotherLiveDuelHasAWinner(GameTestHelper helper) {
		liveDuel(helper);
	}

	@GameTest(maxTicks = 3200, skyAccess = true, structure = ARENA)
	public void aThirdLiveDuelHasAWinner(GameTestHelper helper) {
		liveDuel(helper);
	}

	/** How much a minute of standing still costs at each difficulty. It depends on which eight spells they bring, so the limits are wide. */
	private static void pressure(GameTestHelper helper, Difficulty difficulty, double least, double most) {
		ServerPlayer player = player(helper, 6);
		Vec3 home = player.position();
		SparringBout.begin(player, difficulty);
		double[] taken = new double[1];
		java.util.Map<Spell, Integer> casts = new java.util.EnumMap<>(Spell.class);
		for (int tick = 1; tick <= 1200; tick++) {
			int now = tick;
			helper.runAtTickTime(tick, () -> {
				for (Mannequin rival : helper.getLevel().getEntitiesOfClass(Mannequin.class, player.getBoundingBox().inflate(40), m -> SpellEngine.state(m).forcedTarget == player)) {
					if (SpellEngine.state(rival).casting != null && SpellEngine.state(rival).castTick == 2) {
						casts.merge(SpellEngine.state(rival).casting, 1, Integer::sum);
					}
				}
				taken[0] += 20 - player.getHealth();
				player.setHealth(20);
				if (now % 40 == 0) {
					player.teleportTo(helper.getLevel(), home.x, home.y, home.z, Set.of(), -90, 0, false);
				}
			});
		}
		helper.runAtTickTime(1201, () -> {
			ProjectMagus.LOGGER.info("[duel test] {} deals {} damage a minute to someone standing still, with {}", difficulty, taken[0], casts);
			DuelManager.stopInvolving(player);
			player.discard();
			check(helper, taken[0] >= least && taken[0] <= most, difficulty + " dealt " + taken[0] + " in a minute");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 1300, skyAccess = true, structure = ARENA)
	public void easyIsGentle(GameTestHelper helper) {
		pressure(helper, Difficulty.EASY, 0, 60);
	}

	@GameTest(maxTicks = 1300, skyAccess = true, structure = ARENA)
	public void mediumIsInBetween(GameTestHelper helper) {
		pressure(helper, Difficulty.MEDIUM, 5, 200);
	}

	@GameTest(maxTicks = 1300, skyAccess = true, structure = ARENA)
	public void hardIsHard(GameTestHelper helper) {
		pressure(helper, Difficulty.HARD, 15, 400);
	}
}
