package flopfleee.projectmagus.test;

import static flopfleee.projectmagus.test.CrossTests.check;
import static flopfleee.projectmagus.test.CrossTests.over;

import flopfleee.projectmagus.entity.AeonCopyEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.RisenEntity;
import flopfleee.projectmagus.entity.RisenEntity.Act;
import flopfleee.projectmagus.entity.RisenEntity.Help;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.realm.Seals;
import flopfleee.projectmagus.stair.Stair;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** The second half of Noctharoth, and how to get to it. */
public class StairTests {
	private static final String ARENA = "projectmagus-test:arena";

	static RisenEntity him(GameTestHelper helper, ServerPlayer player) {
		RisenEntity him = MagusEntities.RISEN.create(helper.getLevel(), EntitySpawnReason.EVENT);
		him.around(helper.absoluteVec(new Vec3(10.5, 1, 10.5)), 9.5);
		him.snapTo(helper.absoluteVec(new Vec3(10.5, 1, 6.5)));
		him.obedient = true;
		him.awake();
		him.chase(player);
		SpellEngine.state(him).onlyHarms = player; // and nobody next door
		helper.getLevel().addFreshEntity(him);
		return him;
	}

	private static double gravity(ServerPlayer player) {
		return player.getAttributeValue(Attributes.GRAVITY);
	}

	@GameTest(structure = ARENA, maxTicks = 1600)
	public void everythingThatItDoesHurts(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		RisenEntity him = him(helper, player);
		CrossTests.book(player);
		List<Act> all = List.of(Act.CLAWS, Act.DEAD_STARS, Act.SNUFF, Act.TURN, Act.STILL, Act.SPLIT);
		int[] which = {-1}, shut = {0};
		float[] taken = {0};
		boolean[] up = {false};
		him.skipTo(2, 0.6F);
		player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
		player.setHealth(200);
		helper.onEachTick(() -> {
			taken[0] += player.getMaxHealth() - player.getHealth();
			player.setHealth(player.getMaxHealth());
			up[0] |= gravity(player) < 0;
			shut[0] = Math.max(shut[0], Seals.count(player));
			if (him.act() != Act.NONE || which[0] == all.size()) {
				return;
			}
			if (which[0] >= 0) {
				System.out.println("[stair] " + all.get(which[0]) + " " + taken[0]);
				check(helper, taken[0] > 4, all.get(which[0]) + " didn't do anything to somebody standing still");
				check(helper, gravity(player) > 0, "and everything should be the right way up");
			}
			if (++which[0] == all.size()) {
				check(helper, up[0], "it never turned anything over");
				check(helper, shut[0] == 1, "one spell should have gone out: " + shut[0]);
				him.discard();
				helper.succeed();
				return;
			}
			taken[0] = 0;
			player.setPos(helper.absoluteVec(new Vec3(10.5, 1, 15.5)));
			player.setDeltaMovement(Vec3.ZERO);
			SpellEngine.setRooted(player, 0);
			him.snapTo(helper.absoluteVec(new Vec3(10.5, 1, 6.5)));
			him.begin(all.get(which[0]));
		});
	}

	/** Six of them, all different, and it isn't any of those. */
	@GameTest(structure = ARENA, maxTicks = 400)
	public void onlyOneOfThemIsReal(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		ServerLevel level = helper.getLevel();
		RisenEntity him = him(helper, player);
		him.skipTo(2, 0.6F);
		him.begin(Act.SPLIT);
		helper.runAfterDelay(5, () -> {
			check(helper, him.copies().size() == 6, "there should be six: " + him.copies().size());
			Set<Object> who = new HashSet<>();
			him.copies().forEach(copy -> who.add(copy.aeon()));
			check(helper, who.size() == 6, "and all different");
			float before = him.getHealth();
			AeonCopyEntity one = him.copies().get(0);
			one.hurtServer(level, level.damageSources().playerAttack(player), 60);
			check(helper, him.copies().size() == 5 && !him.copies().contains(one), "that one should have been let go");
			check(helper, him.act() == Act.SPLIT && him.getHealth() == before, "and it hasn't felt a thing");
		});
		helper.runAfterDelay(30, () -> {
			him.hurtServer(level, level.damageSources().playerAttack(player), 20);
			check(helper, him.act() == Act.REEL, "found: " + him.act());
			check(helper, him.copies().isEmpty(), "and the rest of them should have gone");
			him.discard();
			helper.succeed();
		});
	}

	/** However hard it's hit, it goes through all of it. And then the lights come on. */
	@GameTest(structure = ARENA, maxTicks = 1200)
	public void theLightsComeOn(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		ServerLevel level = helper.getLevel();
		RisenEntity him = him(helper, player);
		int[] stage = {0};
		helper.onEachTick(() -> {
			if (stage[0] < 3) {
				player.setHealth(20);
			}
			if (stage[0] < 3 && him.phase() == stage[0] + 1 && him.act() != Act.LIGHTS && him.act() != Act.REEL && him.tickCount % 25 == 0) {
				him.hurtServer(level, level.damageSources().playerAttack(player), 5000);
				check(helper, him.isAlive() && him.act() != Act.GONE, "it can't be finished off from there");
			}
			if (stage[0] < 2 && him.phase() == stage[0] + 2) {
				stage[0]++;
			}
			if (stage[0] == 2 && him.act() == Act.LIGHTS && him.actTick() == 60) {
				check(helper, Seals.count(player) > 3, "all of them should be out: " + Seals.count(player));
				stage[0] = 3;
			}
			if (stage[0] == 3 && him.phase() == 4) {
				check(helper, Seals.count(player) == 0 && SpellEngine.state(player).power > 1.5F && player.getHealth() == player.getMaxHealth(), "and it should all have come back");
				stage[0] = 4;
			}
			if (stage[0] == 4 && him.act() == Act.NONE) {
				him.hurtServer(level, level.damageSources().playerAttack(player), 5000);
				check(helper, him.act() == Act.GONE, "now it can: " + him.act() + " " + him.getHealth());
				him.discard();
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void everybodyHelpsOnce(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		RisenEntity him = him(helper, player);
		player.setHealth(4);
		for (Help who : Help.values()) {
			float before = him.getHealth();
			him.help(helper.getLevel(), who);
			if (who == Help.VAYLE) {
				check(helper, player.getHealth() > 10, "she should have seen to them");
			} else if (who != Help.KING) {
				check(helper, him.getHealth() < before, who + " should have hurt it");
			}
		}
		check(helper, him.helped().size() == 6, "all of them");
		him.discard();
		helper.succeed();
	}

	/** Nobody is taken up there until they've been let into the palace, and then they come back. */
	@GameTest(structure = ARENA, maxTicks = 6000)
	public void upAndDownAgain(GameTestHelper helper) {
		int[] t = {0};
		Vec3[] was = {null};
		over(helper, player -> {
			was[0] = player.position();
			check(helper, Hour.trusted(player) || !Stair.follow(player.level(), player.position(), List.of(player.getUUID()), 1, 1), "it shouldn't be open to just anybody");
			check(helper, Stair.visit(player), "but it can be asked for");
		}, player -> {
			Stair stair = Stair.of(player);
			if (t[0] == 0) {
				if (stair == null || stair.stage() != Stair.Stage.FIGHTING) {
					return false;
				}
				check(helper, player.level() == stair.level() && stair.him() != null && stair.him().isAlive(), "they should both be there");
				check(helper, stair.level().getBlockState(net.minecraft.core.BlockPos.containing(player.position()).below()).isSolid(), "and there should be something under them");
			}
			switch (t[0]++) {
				case 5 -> {
					player.setPos(0, 40, 60);
				}
				case 10 -> {
					check(helper, player.getY() > 99, "put back: " + player.position());
				}
				case 250 -> {
					check(helper, stair.him().act() != Act.ARRIVE, "it's had its say");
					stair.him().obedient = true;
					stair.him().skipTo(4, 0.01F);
					stair.him().begin(Act.NONE);
					player.setHealth(20);
					stair.him().hurtServer(player.level(), player.level().damageSources().playerAttack(player), 400);
					check(helper, stair.him().act() == Act.GONE, "gone: " + stair.him().act());
				}
				case 250 + 430 -> check(helper, stair != null && stair.stage() == Stair.Stage.WON && Stair.climbed(player), "won: " + (stair == null ? null : stair.stage() + " " + stair.him().act() + " " + stair.him().actTick()) + " " + Stair.climbed(player));
				case 250 + 430 + 150 -> {
					check(helper, Stair.of(player) == null, "and it's shut");
					check(helper, player.position().distanceTo(was[0]) < 3, "and they're back: " + player.position());
					check(helper, player.getInventory().countItem(MagusItems.LAST_LIGHT) == 1, "with a light");
					return true;
				}
				default -> {
				}
			}
			return false;
		});
	}

	/** The whole way: what was there before, and then the rest of it. */
	@GameTest(structure = ARENA, maxTicks = 1500)
	public void killingTheFirstHalfOfIt(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		ServerLevel level = helper.getLevel();
		var god = MagusEntities.NOCTHAROTH.create(level, EntitySpawnReason.TRIGGERED);
		god.temper(500, 1, 1);
		god.snapTo(helper.absoluteVec(new Vec3(10.5, 1, 8.5)));
		god.obedient = true;
		SpellEngine.state(god).onlyHarms = player;
		level.addFreshEntity(god);
		Hour.seal(player);
		check(helper, Hour.trusted(player), "they've been to the palace");
		int[] t = {0};
		helper.onEachTick(() -> {
			CrossTests.settled(player);
			player.setHealth(20);
			t[0]++;
			if (t[0] >= 20 && t[0] % 15 == 5 && god.isAlive()) {
				god.hurtServer(level, level.damageSources().playerAttack(player), 400);
			}
			Stair stair = Stair.of(player);
			if (stair != null && stair.stage() == Stair.Stage.FIGHTING) {
				check(helper, player.level() == stair.level() && stair.him().isAlive(), "and up they go");
				Stair.leave(player);
				check(helper, Stair.of(player) == null && player.level() == level, "and back again");
				level.getServer().getPlayerList().remove(player);
				helper.succeed();
			}
		});
	}

	/** It can't keep anybody, either. */
	@GameTest(structure = ARENA, maxTicks = 6000)
	public void nobodyDiesUpThere(GameTestHelper helper) {
		boolean[] hit = {false};
		over(helper, player -> check(helper, Stair.visit(player), "up"), player -> {
			Stair stair = Stair.of(player);
			if (!hit[0]) {
				if (stair == null || stair.stage() != Stair.Stage.FIGHTING) {
					return false;
				}
				hit[0] = true;
				SpellEngine.state(player).invulnerable = 0;
				player.hurtServer(player.level(), player.level().damageSources().genericKill(), 500);
				return false;
			}
			check(helper, player.isAlive(), "they should have been sent home");
			return stair == null && player.level() == helper.getLevel();
		});
	}
}
