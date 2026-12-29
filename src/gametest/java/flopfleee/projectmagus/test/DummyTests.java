package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.TrainingDummy;
import flopfleee.projectmagus.item.DummyItem;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The training dummy: it can't be worn out, but otherwise it behaves like any mob. */
public class DummyTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static TrainingDummy dummy(GameTestHelper helper, double x, double y) {
		return DummyItem.place(helper.getLevel(), helper.absoluteVec(new Vec3(x, y, 10.5)), 90);
	}

	/** Casts one spell after another, each as soon as the last has connected. */
	private static void combo(GameTestHelper helper, Mannequin mage, TrainingDummy dummy, Spell... spells) {
		CasterState state = SpellEngine.state(mage);
		state.forcedTarget = dummy;
		state.onlyHarms = dummy;
		int[] next = {0};
		for (int tick = 1; tick < 90; tick++) {
			helper.runAtTickTime(tick, () -> {
				mage.lookAt(EntityAnchorArgument.Anchor.EYES, dummy.getEyePosition()); // it goes up, so look up
				boolean ready = next[0] == 0 || state.hitConfirm > 0 && state.casting == spells[next[0] - 1];
				if (next[0] < spells.length && ready && SpellEngine.tryCast(mage, spells[next[0]], Vec3.ZERO) && state.casting == spells[next[0]]) {
					next[0]++;
				}
			});
		}
	}

	private static Mannequin mage(GameTestHelper helper, double x) {
		return DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(x, 1, 10.5)), -90, "storm_caller", Component.literal("Mage"));
	}

	@GameTest(maxTicks = 80, structure = ARENA)
	public void itNeverRunsOut(GameTestHelper helper) {
		TrainingDummy dummy = dummy(helper, 10.5, 1);
		Mannequin mage = mage(helper, 8.5);
		for (int i = 0; i < 5; i++) {
			helper.runAtTickTime(5 + i * 12, () -> dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(mage), 5000));
		}
		helper.runAtTickTime(70, () -> {
			check(helper, dummy.isAlive() && dummy.getHealth() == dummy.getMaxHealth(), "should be as good as new");
			check(helper, dummy.hits() == 5, "should have counted five hits, not " + dummy.hits());
			mage.discard();
			dummy.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60, structure = ARENA)
	public void itFallsAndTakesFallDamage(GameTestHelper helper) {
		TrainingDummy dummy = dummy(helper, 10.5, 9);
		double from = dummy.getY();
		helper.runAtTickTime(40, () -> {
			check(helper, dummy.onGround(), "should have landed");
			check(helper, dummy.hits() == 1 && Math.abs(dummy.damage() - (from - dummy.getY() - 3)) < 1.1, "a fall of " + (from - dummy.getY()) + " did " + dummy.damage());
			dummy.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60, structure = ARENA)
	public void playersCanKnockItBack(GameTestHelper helper) {
		TrainingDummy dummy = dummy(helper, 10.5, 1);
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(8.5, 1, 10.5));
		double from = dummy.getX();
		helper.runAtTickTime(5, () -> dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1));
		helper.runAtTickTime(25, () -> {
			check(helper, dummy.getX() > from + 0.5, "should have been pushed away, but moved " + (dummy.getX() - from));
			dummy.discard();
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void itCanBeComboed(GameTestHelper helper) {
		TrainingDummy dummy = dummy(helper, 11.1, 1);
		Mannequin mage = mage(helper, 8.5);
		double[] highest = {0};
		for (int tick = 1; tick < 90; tick++) {
			helper.runAtTickTime(tick, () -> highest[0] = Math.max(highest[0], dummy.getY() - helper.absoluteVec(new Vec3(0, 1, 0)).y));
		}
		combo(helper, mage, dummy, Spell.METEOR_DIVE, Spell.PHOENIX_RISE, Spell.ASTRAL_PALM);
		helper.runAtTickTime(95, () -> {
			check(helper, dummy.hits() >= 3 && dummy.damage() > 17, "all three should land: " + dummy.getCustomName().getString());
			check(helper, dummy.gap() == 0, "there should be no way out, but " + dummy.getCustomName().getString());
			check(helper, highest[0] > 1, "it should have been launched, but rose " + highest[0]);
			mage.discard();
			dummy.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 120, structure = ARENA)
	public void aLateHitShowsTheGap(GameTestHelper helper) {
		TrainingDummy dummy = dummy(helper, 10.5, 1);
		Mannequin mage = mage(helper, 8.5);
		for (int at : new int[] {5, 25}) {
			helper.runAtTickTime(at, () -> dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(mage), 3));
		}
		helper.runAtTickTime(30, () -> check(helper, dummy.hits() == 2 && dummy.gap() >= 18 && dummy.gap() <= 20, "expected about twenty free ticks, not " + dummy.gap()));
		helper.runAtTickTime(80, () -> dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(mage), 3));
		helper.runAtTickTime(85, () -> {
			check(helper, dummy.hits() == 1, "after two seconds it should count from the start again");
			mage.discard();
			dummy.discard();
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA)
	public void hittingItEarnsNothing(GameTestHelper helper) {
		TrainingDummy dummy = dummy(helper, 10.5, 1);
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(8.5, 1, 10.5));
		helper.runAtTickTime(5, () -> {
			Mastery before = Mastery.of(player);
			check(helper, SpellEngine.strike(player, dummy, player, "sunspear", 15, Vec3.ZERO), "should connect");
			check(helper, Mastery.of(player).equals(before), "no levelling up on a dummy");
			dummy.discard();
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA)
	public void itCanBePlacedAndPickedUp(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(8.5, 1, 10.5));
		BlockPos floor = helper.absolutePos(new BlockPos(10, 0, 10));
		helper.setBlock(new BlockPos(10, 0, 10), Blocks.STONE);
		helper.runAtTickTime(3, () -> {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.TRAINING_DUMMY));
			player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
			check(helper, helper.getEntities(MagusEntities.TRAINING_DUMMY).size() == 1 && player.getMainHandItem().isEmpty(), "should be standing there");
		});
		helper.runAtTickTime(8, () -> {
			TrainingDummy dummy = helper.getEntities(MagusEntities.TRAINING_DUMMY).getFirst();
			dummy.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
			check(helper, !dummy.isRemoved(), "a plain click should leave it alone");
			player.setShiftKeyDown(true);
			dummy.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
			check(helper, dummy.isRemoved() && player.getInventory().contains(new ItemStack(MagusItems.TRAINING_DUMMY)), "should be back in the bag");
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 60, structure = ARENA)
	public void killStillWorks(GameTestHelper helper) {
		TrainingDummy dummy = dummy(helper, 10.5, 1);
		helper.runAtTickTime(3, () -> dummy.kill(helper.getLevel()));
		helper.runAtTickTime(40, () -> {
			check(helper, dummy.isRemoved(), "/kill should get rid of it");
			helper.succeed();
		});
	}
}
