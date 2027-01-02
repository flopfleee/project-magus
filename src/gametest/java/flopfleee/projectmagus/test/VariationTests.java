package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.Difficulty;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.duel.Match2D;
import flopfleee.projectmagus.duel.ReturnTicket;
import flopfleee.projectmagus.duel.Stage;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Variations;
import flopfleee.projectmagus.net.MagusNetworking.SelectDo;
import flopfleee.projectmagus.net.MagusNetworking.SelectState;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Sets of abilities with names, and two people picking between them. */
public class VariationTests {
	private static final String ARENA = "projectmagus-test:arena";
	private static final List<String> FIRE = List.of("ember_lash", "", "meteor_dive", "", "", "", "", "");

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	private static ServerPlayer mage(GameTestHelper helper, double x) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(x, 1, 10.5));
		Spellbook book = Spellbook.EMPTY;
		for (Spell spell : List.of(Spell.BLINK, Spell.EMBER_LASH, Spell.METEOR_DIVE, Spell.MIRROR_WARD, Spell.SOUL_SWARM)) {
			book = book.learn(spell);
		}
		Spellbook.set(player, book);
		return player;
	}

	private static void pick(Match2D match, ServerPlayer player, int what, int at) {
		match.onSelect(player, new SelectDo(what, at));
	}

	@GameTest(structure = ARENA)
	public void asManyAsYouLike(GameTestHelper helper) {
		ServerPlayer player = mage(helper, 8.5);
		Variations.save(player, 0, "  Fire \u00A7cVariation\n ", List.of("ember_lash", "ember_lash", "meteor_dive", "nonsense", Spell.WORLDSPLITTER.id(), Spell.VOID_STAR.id(), "", "blink"));
		Variations all = Variations.of(player);
		check(helper, all.all().size() == 1 && all.all().getFirst().name().equals("Fire cVariation"), "the name should be tidied up, not " + all);
		check(helper, all.all().getFirst().slots().equals(List.of("ember_lash", "", "meteor_dive", "", "", "", "", "blink")), "only what they know, and only once each: " + all.all().getFirst().slots());
		for (int i = 1; i < 120; i++) {
			Variations.save(player, i, i % 2 == 0 ? "" : "Number " + i, FIRE);
		}
		check(helper, Variations.of(player).all().size() == 120 && Variations.of(player).all().get(2).name().equals("Variation 3"), "there shouldn't be any limit that anybody would notice");
		Variations.save(player, 500, "Nowhere", FIRE);
		check(helper, Variations.of(player).all().size() == 120, "one can't be saved into the middle of nowhere");
		Variations.delete(player, 0);
		check(helper, Variations.of(player).all().size() == 119 && Variations.of(player).all().getFirst().name().equals("Number 1"), "the first should be gone");
		Variations.save(player, 0, "Renamed", FIRE);
		Variations.equip(player, 0);
		check(helper, Spellbook.of(player).slots().equals(FIRE) && Variations.of(player).all().getFirst().name().equals("Renamed"), "and equipping one should put it in their slots");
		var tag = Variations.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, Variations.of(player)).getOrThrow();
		check(helper, Variations.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, tag).getOrThrow().equals(Variations.of(player)), "and it should all still be there tomorrow");
		helper.getLevel().getServer().getPlayerList().remove(player);
		helper.succeed();
	}

	@GameTest(maxTicks = 500, structure = ARENA)
	public void twoPeoplePickAtOnce(GameTestHelper helper) {
		ServerPlayer one = mage(helper, 6.5), two = mage(helper, 12.5);
		List<String> own = Spellbook.of(one).slots(), theirs = Spellbook.of(two).slots();
		Variations.save(one, 0, "Fire Variation", FIRE);
		Variations.save(two, 0, "Mirrors", List.of("mirror_ward"));
		Match2D[] match = {null};
		int[] stage = {0}, since = {0};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(one, two, Stage.Theme.FORGE, false).choosing());
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			one.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			two.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			since[0]++;
			switch (stage[0]) {
				case 0 -> {
					if (m.phase() == Match2D.Phase.SELECT && since[0] > 20) {
						pick(m, one, SelectDo.LOOK, 1);
						stage[0] = 1;
						since[0] = 0;
					}
				}
				case 1 -> {
					if (since[0] == 5) {
						var list = m.select().shown(0);
						check(helper, list.size() == 3 && list.get(1).name().equals("Fire Variation") && list.get(1).slots().equals(FIRE), "the other one should be able to read what it is called and what is in it");
						SelectState state = m.select().told();
						check(helper, state != null && state.at1() == 1 && !state.ready1() && state.at2() == 0, "and see what they are looking at: " + state);
						pick(m, two, SelectDo.LOCK, 1);
						pick(m, two, SelectDo.LOOK, 0);
						check(helper, m.select().at(two) == 1 && m.select().ready(two), "once it is locked in, it stays put");
						pick(m, two, SelectDo.UNLOCK, 1);
						check(helper, !m.select().ready(two), "until they change their mind");
						// Halfway through, they go and change the one that they are on.
						pick(m, one, SelectDo.EDIT, 1);
						Variations.save(one, 0, "Hotter", List.of("meteor_dive"));
					} else if (since[0] == 9) {
						check(helper, m.select().shown(0).get(1).name().equals("Hotter"), "a change should show up straight away");
						check(helper, m.select().told().editing1(), "and so should somebody making one");
						pick(m, one, SelectDo.BACK, 1);
						pick(m, one, SelectDo.LOCK, 1);
						pick(m, two, SelectDo.LOCK, 1);
					} else if (since[0] > 9 && m.phase() == Match2D.Phase.INTRO) {
						check(helper, Spellbook.of(one).slots().getFirst().equals("meteor_dive") && Spellbook.of(one).inSlot(1) == null, "they should have what they picked, not " + Spellbook.of(one).slots());
						check(helper, Spellbook.of(two).slots().getFirst().equals("mirror_ward"), "both of them");
						Variations.equip(one, 0); // not now
						DuelManager.stopInvolving(one);
						check(helper, Spellbook.of(one).slots().equals(own) && Spellbook.of(two).slots().equals(theirs), "and their own back afterwards, not " + Spellbook.of(one).slots());
						check(helper, Variations.of(one).last() == 1, "it should start on the same one next time");
						helper.getLevel().getServer().getPlayerList().remove(one);
						helper.getLevel().getServer().getPlayerList().remove(two);
						helper.succeed();
						match[0] = null;
					}
				}
				default -> {
				}
			}
		});
	}

	@GameTest(maxTicks = 400, structure = ARENA)
	public void nobodyCanSitThereForever(GameTestHelper helper) {
		ServerPlayer one = mage(helper, 6.5), two = mage(helper, 12.5);
		Variations.save(one, 0, "Fire Variation", FIRE);
		Match2D[] match = {null};
		boolean[] hurried = {false};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(one, two, Stage.Theme.PEAK, true).choosing());
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			one.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			two.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			if (m.phase() == Match2D.Phase.SELECT && !hurried[0]) {
				pick(m, one, SelectDo.LOOK, 1);
				m.select().hurry();
				hurried[0] = true;
			} else if (m.phase() == Match2D.Phase.INTRO) {
				check(helper, Spellbook.of(one).slots().equals(FIRE), "whatever they were looking at is what they get");
				match[0] = null;
				DuelManager.stopInvolving(one);
				helper.getLevel().getServer().getPlayerList().remove(one);
				helper.getLevel().getServer().getPlayerList().remove(two);
				helper.succeed();
			}
		});
	}

	@GameTest(maxTicks = 400, structure = ARENA)
	public void leavingAndRandom(GameTestHelper helper) {
		ServerPlayer player = mage(helper, 8.5);
		List<String> own = Spellbook.of(player).slots();
		Vec3 home = player.position();
		Match2D[] match = {null};
		int[] stage = {0};
		helper.runAtTickTime(2, () -> match[0] = Match2D.versus(player, Difficulty.EASY, Stage.Theme.TEMPLE).choosing());
		helper.onEachTick(() -> {
			Match2D m = match[0];
			if (m == null) {
				return;
			}
			player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			if (stage[0] == 0 && m.phase() == Match2D.Phase.SELECT) {
				pick(m, player, SelectDo.LEAVE, 0);
				check(helper, DuelManager.match(player) == null && player.position().distanceTo(home) < 0.6, "they should be able to think better of it");
				match[0] = Match2D.versus(player, Difficulty.EASY, Stage.Theme.TEMPLE).choosing();
				stage[0] = 1;
			} else if (stage[0] == 1 && m.phase() == Match2D.Phase.SELECT) {
				pick(m, player, SelectDo.LOCK, 999);
				stage[0] = 2;
			} else if (stage[0] == 2 && m.phase() == Match2D.Phase.INTRO) {
				check(helper, Spellbook.of(player).slots().stream().filter(id -> !id.isEmpty()).count() == 5, "a random one should be full of things that they know");
				// The server goes down in the middle of it.
				ReturnTicket kept = ReturnTicket.peek(player);
				match[0] = null;
				DuelManager.stopInvolving(player);
				check(helper, kept != null && Spellbook.of(player).slots().equals(own), "and it should all be put back");
				helper.getLevel().getServer().getPlayerList().remove(player);
				helper.succeed();
			}
		});
	}
}
