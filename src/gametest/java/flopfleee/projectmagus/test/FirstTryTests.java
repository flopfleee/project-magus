package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.FirstTryEntity;
import flopfleee.projectmagus.entity.FirstTryEntity.Act;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.gear.Made;
import flopfleee.projectmagus.gear.Piece;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.kiln.KilnArena;
import flopfleee.projectmagus.kiln.KilnGenerator;
import flopfleee.projectmagus.kiln.StationBlock;
import flopfleee.projectmagus.kiln.StationBlockEntity;
import flopfleee.projectmagus.kiln.Volcano;
import flopfleee.projectmagus.kiln.Work;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The First Try: metal, and everything that follows from that. */
public class FirstTryTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	/** Him, awake and doing as he is told, in front of somebody. */
	private static FirstTryEntity him(GameTestHelper helper, ServerPlayer player, double z) {
		FirstTryEntity him = MagusEntities.FIRST_TRY.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(10.5, 1, z));
		Vec3 to = player.position().subtract(at);
		him.snapTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 0);
		him.obedient = true;
		him.chase(player);
		helper.getLevel().addFreshEntity(him);
		return him;
	}

	private static float blow(FirstTryEntity him, Player player) {
		float before = him.getHealth();
		him.hurtServer((net.minecraft.server.level.ServerLevel) him.level(), him.damageSources().source(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, flopfleee.projectmagus.ProjectMagus.id("strike")), player), 20);
		return before - him.getHealth();
	}

	@GameTest(structure = ARENA)
	public void heTakesAnEveremberToWake(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		FirstTryEntity him = him(helper, player, 9.5);
		him.begin(Act.SLEEP);
		check(helper, blow(him, player) == 0, "there is no hurting him while he is out");
		him.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		check(helper, him.asleep(), "nobody wakes him by accident");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.EVEREMBER, 2));
		him.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		check(helper, him.act() == Act.WAKE && player.getMainHandItem().getCount() == 1, "an everember should do it, and only one");
		check(helper, blow(him, player) == 0, "he should be let up first");
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void heIsMetal(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		FirstTryEntity him = him(helper, player, 9.5);
		float cold = blow(him, player);
		him.warm(100);
		float hot = blow(him, player);
		check(helper, cold > 0 && hot > cold * 3, "hot metal should be a great deal softer: " + cold + " and " + hot);
		float before = him.getHealth();
		him.quench();
		check(helper, him.gone() == 1 && him.act() == Act.CRACKED && him.heat() == 0, "hot iron and cold water should crack him");
		check(helper, before - him.getHealth() > 20, "and hurt");
		float open = blow(him, player);
		check(helper, open > hot, "he should be wide open afterwards, got " + open + " against " + hot);
		him.begin(Act.NONE);
		him.quench();
		check(helper, him.gone() == 1 && him.act() == Act.NONE, "water on cold iron shouldn't do anything");
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void fireHeatsHim(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		FirstTryEntity him = him(helper, player, 9.5);
		for (int i = 0; i < 9; i++) {
			SpellEngine.strike(player, him, player, "ember_lash", 1, Vec3.ZERO);
		}
		check(helper, him.heat() >= FirstTryEntity.HOT, "fire should get him hot, got " + him.heat());
		for (int i = 0; i < 3; i++) {
			SpellEngine.strike(player, him, player, "frost_fangs", 1, Vec3.ZERO);
		}
		check(helper, him.gone() == 1, "and ice should crack him");
		helper.succeed();
	}

	/** The wave is for jumping over. */
	@GameTest(structure = ARENA, maxTicks = 200)
	public void theWaveGoesUnderYou(GameTestHelper helper) {
		ServerPlayer grounded = MockPlayers.survival(helper, new Vec3(10.5, 1, 18.5));
		ServerPlayer jumper = MockPlayers.survival(helper, new Vec3(13.5, 1, 18.5));
		FirstTryEntity him = him(helper, grounded, 5.5);
		Vec3 up = jumper.position().add(0, 1.2, 0);
		him.begin(Act.SLAM);
		float[] least = {20, 20};
		helper.onEachTick(() -> {
			least[0] = Math.min(least[0], grounded.getHealth());
			least[1] = Math.min(least[1], jumper.getHealth());
			jumper.setPos(up);
			jumper.setOnGround(false);
			grounded.setPos(grounded.getX(), him.getY(), grounded.getZ());
			grounded.setOnGround(true);
		});
		helper.runAfterDelay(60, () -> {
			check(helper, least[0] < 20, "somebody standing there should be caught by it, at " + grounded.position().subtract(him.position()));
			check(helper, least[1] == 20, "and somebody in the air shouldn't");
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 200)
	public void hittingHimHardEnoughMakesHimLetGo(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 13.0));
		FirstTryEntity him = him(helper, player, 9.5);
		him.begin(Act.REACH);
		boolean[] up = {false};
		helper.onEachTick(() -> {
			if (him.act() == Act.REACH && player.getHealth() < 20 && !up[0]) {
				up[0] = true;
				him.warm(100);
				helper.runAfterDelay(8, () -> {
					blow(him, player);
					helper.runAfterDelay(3, () -> {
						check(helper, him.act() == Act.NONE, "he should have let go, and is " + him.act());
						helper.succeed();
					});
				});
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 500)
	public void heCanBeStoppedFromFinishingHimself(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 18.5));
		FirstTryEntity him = him(helper, player, 8.5);
		him.skipTo(3);
		him.setHealth(60);
		him.begin(Act.REMAKE);
		helper.runAfterDelay(140, () -> {
			check(helper, him.getHealth() > 80, "left alone, he should be getting better, and is at " + him.getHealth());
			him.warm(100);
			blow(him, player);
			blow(him, player);
			helper.runAfterDelay(2, () -> {
				check(helper, him.act() == Act.CRACKED, "that should have stopped him, and he is " + him.act());
				helper.succeed();
			});
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void whatHeWasHolding(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 18.5));
		FirstTryEntity him = him(helper, player, 8.5);
		him.warm(100);
		him.setHealth(5);
		blow(him, player);
		check(helper, him.act() == Act.DONE && him.isAlive(), "he gets to say something first");
		helper.runAfterDelay(200, () -> {
			var bag = player.getInventory();
			check(helper, him.isRemoved(), "and then he is gone");
			check(helper, bag.countItem(MagusItems.KILN_SEAL) == 1 && bag.countItem(MagusItems.FIRST_HEART) == 1 && bag.countItem(MagusItems.FIRST_HAND) == 1, "the first time, they should get all of it");
			check(helper, !Kiln.seal(player), "and there is only ever the one seal");
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA)
	public void aHeartTakesItOneFurther(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		BlockPos at = new BlockPos(10, 1, 8);
		helper.setBlock(at, MagusBlocks.STATIONS.get(StationBlock.Kind.HEARTH));
		StationBlockEntity hearth = helper.getBlockEntity(at, StationBlockEntity.class);
		var bag = player.getInventory();
		bag.add(new ItemStack(MagusItems.TONGS));
		bag.add(new ItemStack(MagusItems.RAW_KILNSTEEL, 40));
		bag.add(new ItemStack(MagusItems.EVEREMBER, 20));
		ItemStack helm = new ItemStack(MagusItems.KILNSTEEL.get(Piece.HELMET));
		helm.set(Made.TYPE, new Made(Piece.HELMET, 5, 95));
		bag.setSelectedSlot(8);
		Runnable use = () -> player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(hearth.getBlockPos()), Direction.UP, hearth.getBlockPos(), false));
		player.setItemInHand(InteractionHand.MAIN_HAND, helm);
		use.run();
		check(helper, !player.getMainHandItem().isEmpty(), "it shouldn't go any further without a heart");
		bag.add(new ItemStack(MagusItems.FIRST_HEART));
		use.run();
		Work work = null;
		for (int i = 0; i < bag.getContainerSize(); i++) {
			work = Work.of(bag.getItem(i)) == null ? work : Work.of(bag.getItem(i));
		}
		check(helper, work != null && work.level() == 6 && bag.countItem(MagusItems.FIRST_HEART) == 0, "with one it should");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.FIRST_HAND));
		use.run();
		check(helper, player.getMainHandItem().is(MagusItems.FIRST_HAND), "and nobody melts his hand down");
		helper.succeed();
	}

	/** In the real crater, from being woken up to the end, with nobody telling him what to do. */
	@GameTest(structure = ARENA, maxTicks = 20000)
	public void theWholeFight(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
		int[] at = {0};
		float[] hurt = {0};
		boolean[] cracked = {false};
		helper.onEachTick(() -> {
			if (player.isChangingDimension()) {
				player.hasChangedDimension();
			}
			if (!player.connection.hasClientLoaded()) {
				player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
			}
			int t = at[0]++;
			if (t == 2) {
				check(helper, Kiln.visit(player), "there should be a way in");
				for (int i = -3; i <= 3; i++) {
					for (int j = -3; j <= 3; j++) {
						player.level().setChunkForced((player.getBlockX() >> 4) + i, (player.getBlockZ() >> 4) + j, true);
					}
				}
				return;
			}
			if (t < 30) {
				return;
			}
			if (t % 10 == 0) {
				player.level().getChunkSource().move(player);
			}
			FirstTryEntity him = Kiln.first();
			if (him != null && t < 60 && !player.level().isPositionEntityTicking(him.blockPosition())) {
				at[0] = Math.min(at[0], 58);
				return;
			}
			if (him == null && t < 200) {
				at[0] = Math.min(at[0], 58);
				return;
			}
			if (him == null) {
				var bag = player.getInventory();
				System.out.println("[first] over after " + t / 20 + " seconds, having done " + Math.round(hurt[0]) + " damage");
				check(helper, bag.countItem(MagusItems.KILN_SEAL) == 1, "whoever won should have the seal");
				helper.succeed();
				return;
			}
			Volcano mould = ((KilnGenerator) player.level().getChunkSource().getGenerator()).mould();
			Vec3 middle = new Vec3(mould.x() + 0.5, Volcano.ARENA, mould.z() + 0.5);
			if (t == 60) {
				check(helper, him.asleep() && him.position().distanceTo(middle) < 0.5, "he should be where she left him");
				check(helper, !him.tank(0), "the tanks should be for when he is up");
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.EVEREMBER));
				him.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
			}
			if (t < 70) {
				return;
			}
			if (t % 400 == 0) {
				System.out.println("[first] " + t / 20 + "s phase " + him.phase() + " health " + Math.round(him.getHealth()) + " heat " + Math.round(him.heat()) + " ticks " + him.tickCount + " " + player.level().isPositionEntityTicking(him.blockPosition()) + " " + him.isRemoved() + " " + (player.level().getEntity(him.getId()) == him) + " act " + him.act() + " player " + player.position().subtract(middle) + " plates off " + him.gone() + " " + him.done());
			}
			check(helper, him.position().subtract(middle).horizontalDistance() < Volcano.ARENA_WIDE && Math.abs(him.getY() - Volcano.ARENA) < 2.5, "he got out, to " + him.position().subtract(middle));
			hurt[0] += player.getMaxHealth() - player.getHealth();
			player.setHealth(player.getMaxHealth());
			player.clearFire();
			player.setRemainingFireTicks(0);
			// Somebody who goes round the edge, stops by the tanks when he is hot, and hits him about once a second.
			double a = t * 0.012;
			int tank = (t / 260) % KilnArena.TANKS;
			Vec3 by = him.heat() >= FirstTryEntity.HOT ? KilnArena.tank(mould, tank).add(middle.subtract(KilnArena.tank(mould, tank)).normalize().scale(4)) : middle.add(Math.cos(a) * 19, 0, Math.sin(a) * 19);
			Vec3 step = by.subtract(player.position()).multiply(1, 0, 1);
			if (him.act() != Act.REACH) {
				Vec3 to = player.position().add(step.length() > 0.25 ? step.normalize().scale(0.25) : step);
				player.setPos(to.x, Volcano.ARENA, to.z);
			}
			player.setOnGround(true);
			if (t % 22 == 0) {
				SpellEngine.strike(player, him, player, t % 3 == 0 ? "ember_lash" : "strike", 7, Vec3.ZERO);
			}
			if (him.heat() >= FirstTryEntity.HOT) {
				for (int i = 0; i < KilnArena.TANKS; i++) {
					if (him.position().subtract(KilnArena.tank(mould, i)).horizontalDistance() < 7) {
						him.tank(i);
					}
				}
			}
			cracked[0] |= him.gone() > 0;
		});
	}
}
