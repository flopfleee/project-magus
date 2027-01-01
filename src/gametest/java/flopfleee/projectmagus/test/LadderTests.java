package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.BoardBlock;
import flopfleee.projectmagus.duel.BoardBlockEntity;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.Ladder;
import flopfleee.projectmagus.duel.Match2D;
import flopfleee.projectmagus.duel.Rank;
import flopfleee.projectmagus.duel.Stage;
import flopfleee.projectmagus.duel.Standing;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Ranked 2D matches: what a win is worth, who gets what title, and what doesn't count. */
public class LadderTests {
	private static final String ARENA = "projectmagus-test:arena";
	private static final long HOUR = 3_600_000;

	private static void check(GameTestHelper helper, boolean ok, String message) {
		helper.assertTrue(ok, message);
	}

	@GameTest
	public void beatingSomebodyBetterIsWorthMore(GameTestHelper helper) {
		Ladder ladder = new Ladder();
		UUID good = UUID.randomUUID();
		UUID poor = UUID.randomUUID();
		UUID other = UUID.randomUUID();
		ladder.set(good, "Good", 1400);
		ladder.set(poor, "Poor", 1000);
		ladder.set(other, "Other", 1000);
		int expected = ladder.record(good, "Good", other, "Other", 0)[0].points();
		Ladder.Change[] upset = ladder.record(poor, "Poor", good, "Good", 0);
		check(helper, expected >= 1 && expected < 8, "an easy win should be worth little, not " + expected);
		check(helper, upset[0].points() > 35, "an upset should be worth a lot, not " + upset[0].points());
		check(helper, upset[1].points() < 0 && -upset[1].points() < upset[0].points(), "the loser should lose less than the winner gains");
		check(helper, ladder.place(good) == 1 && ladder.place(poor) == 2 && ladder.place(other) == 3, "best first");
		helper.succeed();
	}

	@GameTest
	public void theSamePersonIsWorthLessEachTime(GameTestHelper helper) {
		Ladder ladder = new Ladder();
		UUID one = UUID.randomUUID();
		UUID two = UUID.randomUUID();
		int last = 1000;
		int total = 0;
		for (int i = 0; i < 6; i++) {
			int points = ladder.record(one, "One", two, "Two", i * HOUR)[0].points();
			check(helper, points <= last && points >= 1, "win " + i + " was worth " + points + " after " + last);
			last = points;
			total += points;
		}
		check(helper, last <= 2 && total < 70, "a whole day of it shouldn't be worth " + total);
		check(helper, ladder.fresh(one, two, 40 * HOUR) == 1, "it should be worth it again the day after");
		helper.succeed();
	}

	@GameTest
	public void ranksGoUpAndDown(GameTestHelper helper) {
		check(helper, Rank.at(0) == Rank.NOVICE && Rank.at(Rank.MAGUS.from) == Rank.MAGUS && Rank.at(Rank.MAGUS.from - 1) == Rank.ADEPT && Rank.at(5000) == Rank.DEMIURGE, "ranks start where they say");
		Ladder ladder = new Ladder();
		UUID one = UUID.randomUUID();
		UUID two = UUID.randomUUID();
		ladder.set(one, "One", Rank.DEMIURGE.from - 2);
		ladder.set(two, "Two", Rank.DEMIURGE.from + 2);
		Ladder.Change[] changes = ladder.record(one, "One", two, "Two", 0);
		check(helper, changes[0].promoted() && changes[1].demoted(), "one up, one down");
		check(helper, ladder.entry(two).best() == Rank.DEMIURGE.from + 2, "their best is remembered");
		// Nobody can be ground into the dirt.
		ladder.set(two, "Two", 701);
		for (int i = 0; i < 5; i++) {
			ladder.record(UUID.randomUUID(), "New", two, "Two", 0);
		}
		check(helper, ladder.entry(two).score() == 700, "there is a floor, not " + ladder.entry(two).score());
		helper.succeed();
	}

	private static ServerPlayer player(GameTestHelper helper, double x) {
		return MockPlayers.survival(helper, new Vec3(x, 1, 10.5));
	}

	private static void leave(GameTestHelper helper, ServerPlayer... players) {
		for (ServerPlayer player : players) {
			if (!player.hasDisconnected()) {
				DuelManager.stopInvolving(player);
			}
			Ladder.of(helper.getLevel().getServer()).forget(player.getUUID());
			helper.getLevel().getServer().getPlayerList().remove(player);
		}
	}

	@GameTest(maxTicks = 1600, structure = ARENA)
	public void winningAMatchGoesOnTheBoard(GameTestHelper helper) {
		ServerPlayer one = player(helper, 6.5);
		ServerPlayer two = player(helper, 12.5);
		Ladder ladder = Ladder.of(helper.getLevel().getServer());
		ladder.forget(null); // whatever an earlier run left behind
		BlockPos spot = new BlockPos(3, 3, 3);
		helper.setBlock(spot, MagusBlocks.BOARD.defaultBlockState().setValue(BoardBlock.FACING, Direction.EAST));
		Match2D[] match = {null};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(one, two, Stage.Theme.TEMPLE, true));
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			ArenaTests.loaded(one);
			ArenaTests.loaded(two);
			if (m.phase() == Match2D.Phase.FIGHT) {
				two.hasChangedDimension(); // nobody is there to say they have arrived
				two.hurtServer((net.minecraft.server.level.ServerLevel) two.level(), one.damageSources().magic(), 500);
			}
			if (DuelManager.match(one) != null) {
				return;
			}
			match[0] = null;
			check(helper, ladder.entry(one.getUUID()) != null, "the winner should be on the ladder");
			check(helper, ladder.entry(one.getUUID()).wins() == 1 && ladder.entry(two.getUUID()).losses() == 1, "once, and only once");
			check(helper, Standing.of(one) != null && Standing.of(one).rating() > 1000, "and everybody should be able to see it");
			check(helper, one.getDisplayName().getString().endsWith(one.getGameProfile().name()) && one.getDisplayName().getString().length() > one.getGameProfile().name().length(), "with a title: " + one.getDisplayName().getString());
			helper.runAfterDelay(12, () -> {
				BoardBlockEntity board = helper.getBlockEntity(spot, BoardBlockEntity.class);
				check(helper, board.top().stream().anyMatch(entry -> entry.id().equals(one.getUUID())), "the board on the wall should say so too");
				leave(helper, one, two);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 500, structure = ARENA)
	public void walkingOutLosesIt(GameTestHelper helper) {
		ServerPlayer one = player(helper, 6.5);
		ServerPlayer two = player(helper, 12.5);
		Ladder ladder = Ladder.of(helper.getLevel().getServer());
		Match2D[] match = {null};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(one, two, Stage.Theme.PEAK, true));
		helper.onEachTick(() -> {
			if (match[0] == null) {
				return;
			}
			ArenaTests.loaded(one);
			ArenaTests.loaded(two);
			if (match[0].phase() == Match2D.Phase.FIGHT) {
				match[0] = null;
				DuelManager.stopInvolving(two);
				check(helper, ladder.entry(two.getUUID()) != null && ladder.entry(two.getUUID()).losses() == 1 && ladder.entry(one.getUUID()).wins() == 1, "whoever walks out loses");
				leave(helper, one, two);
				helper.succeed();
			}
		});
	}

	@GameTest(maxTicks = 500, structure = ARENA)
	public void friendliesDontCount(GameTestHelper helper) {
		ServerPlayer one = player(helper, 6.5);
		ServerPlayer two = player(helper, 12.5);
		Ladder ladder = Ladder.of(helper.getLevel().getServer());
		Match2D[] match = {null};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(one, two, Stage.Theme.PEAK, false));
		helper.onEachTick(() -> {
			if (match[0] == null) {
				return;
			}
			ArenaTests.loaded(one);
			ArenaTests.loaded(two);
			if (match[0].phase() == Match2D.Phase.FIGHT) {
				match[0] = null;
				DuelManager.stopInvolving(two);
				check(helper, ladder.entry(one.getUUID()) == null && ladder.entry(two.getUUID()) == null, "a friendly shouldn't be written down");
				leave(helper, one, two);
				helper.succeed();
			}
		});
	}
}
