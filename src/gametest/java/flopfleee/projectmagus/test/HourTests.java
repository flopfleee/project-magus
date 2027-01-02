package flopfleee.projectmagus.test;

import static flopfleee.projectmagus.test.CrossTests.check;
import static flopfleee.projectmagus.test.CrossTests.over;
import static flopfleee.projectmagus.test.CrossTests.put;
import static flopfleee.projectmagus.test.CrossTests.settled;

import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.entity.Courtier;
import flopfleee.projectmagus.entity.HourMob;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.Mayfly;
import flopfleee.projectmagus.entity.StillKingEntity;
import flopfleee.projectmagus.entity.StillKingEntity.Act;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.hour.Favour;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.hour.HourGenerator;
import flopfleee.projectmagus.hour.HourglassItem;
import flopfleee.projectmagus.hour.Palace;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** The Long Hour: the palace, the time, and who is holding the door. */
public class HourTests {
	private static final String ARENA = "projectmagus-test:arena";

	// ------------------------------------------------------------------ the palace

	@GameTest(structure = ARENA)
	public void everyRoomCanBeWalkedTo(GameTestHelper helper) {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> go = new ArrayDeque<>(List.of(new int[]{0, 0}));
		Set<Palace.Room> sorts = EnumSet.noneOf(Palace.Room.class);
		int throne = 0;
		while (!go.isEmpty()) {
			int[] at = go.poll();
			if (Math.abs(at[0]) > 7 || Math.abs(at[1]) > 7 || !seen.add((long) at[0] << 32 ^ at[1] & 0xFFFFFFFFL)) {
				continue;
			}
			sorts.add(Palace.sort(at[0], at[1]));
			// Without ever starting the clock.
			if (Palace.door(at[0], at[1], true) == 1) {
				go.add(new int[]{at[0] + 1, at[1]});
			}
			if (Palace.door(at[0], at[1], false) == 1) {
				go.add(new int[]{at[0], at[1] + 1});
			}
			if (Palace.door(at[0] - 1, at[1], true) == 1) {
				go.add(new int[]{at[0] - 1, at[1]});
			}
			if (Palace.door(at[0], at[1] - 1, false) == 1) {
				go.add(new int[]{at[0], at[1] - 1});
			}
		}
		sorts.add(Palace.Room.THRONE); // which has its own way in
		check(helper, sorts.size() == Palace.Room.values().length, "there are rooms that nobody can get to: " + sorts);
		check(helper, seen.size() > 200, "only " + seen.size() + " of them");
		helper.succeed();
	}

	/** Across the ones that fell in, by way of whatever hasn't finished falling. */
	@GameTest(structure = ARENA)
	public void theStonesGoAllTheWayAcross(GameTestHelper helper) {
		ServerLevel level = helper.getLevel().getServer().getLevel(Hour.LEVEL);
		HourGenerator ground = (HourGenerator) level.getChunkSource().getGenerator();
		var state = level.getChunkSource().randomState();
		for (Palace.Room sort : List.of(Palace.Room.VAULT, Palace.Room.RIFT)) {
			Vec3 middle = RealmScenes.room(sort);
			boolean[][] floor = new boolean[61][61];
			for (int u = -30; u <= 30; u++) {
				for (int v = -30; v <= 30; v++) {
					NoiseColumn column = ground.getBaseColumn((int) Math.floor(middle.x) + u, (int) Math.floor(middle.z) + v, level, state);
					floor[u + 30][v + 30] = !column.getBlock(Palace.FLOOR - 1).isAir();
				}
			}
			check(helper, floor[30][30] && floor[60][30], "there ought to be something at both ends");
			Set<Integer> seen = new HashSet<>();
			ArrayDeque<Integer> go = new ArrayDeque<>(List.of(60 * 61 + 30));
			while (!go.isEmpty()) {
				int at = go.poll();
				if (!seen.add(at)) {
					continue;
				}
				for (int i = -4; i <= 4; i++) {
					for (int j = -4; j <= 4; j++) {
						int a = at / 61 + i, b = at % 61 + j;
						if (i * i + j * j <= 16 && a >= 0 && b >= 0 && a < 61 && b < 61 && floor[a][b]) {
							go.add(a * 61 + b);
						}
					}
				}
			}
			check(helper, seen.contains(30 * 61 + 30), sort + ": nobody could jump that");
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------ getting there

	@GameTest(structure = ARENA, maxTicks = 400)
	public void aClockAndASealAndNoon(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		ServerLevel level = helper.getLevel();
		helper.setBlock(new BlockPos(10, 2, 13), net.minecraft.world.level.block.Blocks.STONE);
		ItemFrame frame = new ItemFrame(level, helper.absolutePos(new BlockPos(10, 2, 12)), Direction.NORTH);
		frame.setItem(new ItemStack(Items.CLOCK));
		level.addFreshEntity(frame);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.GRIMOIRE));
		Runnable knock = () -> net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(player, level, InteractionHand.MAIN_HAND, frame, new EntityHitResult(frame));
		level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), "time set noon");
		knock.run();
		helper.runAfterDelay(Hour.OPENING + 10, () -> {
			check(helper, !Hour.here(player.level()), "not without the seal from the last one");
			Crossing.seal(player);
			level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(), "time set noon");
			knock.run();
			helper.runAfterDelay(Hour.OPENING + 10, () -> {
				settled(player);
				check(helper, Hour.here(player.level()), "it should have opened");
				check(helper, player.getInventory().countItem(MagusItems.STOPPED_WATCH) == 1, "and given them a watch");
				check(helper, Hour.leave(player), "and there's a way home");
				settled(player);
				check(helper, player.level() == level, "to where they came from");
				level.getServer().getPlayerList().remove(player);
				helper.succeed();
			});
		});
	}

	// ------------------------------------------------------------------ time

	/** All of it in one go, because there's only one clock. */
	@GameTest(structure = ARENA, maxTicks = 3000)
	public void whatTimeDoes(GameTestHelper helper) {
		int[] t = {0};
		HourMob[] guard = new HourMob[1];
		Courtier[] lady = new Courtier[1];
		float[] was = new float[1];
		over(helper, player -> {
			Hour.enter(player);
			player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			Vec3 at = Palace.middle(0, 0);
			player.teleportTo(player.level(), at.x, at.y, at.z + 20, Set.of(), 0, 0, true);
		}, player -> {
			ServerLevel level = player.level();
			Vec3 at = Palace.middle(0, 0).add(0, 0, 8);
			player.setHealth(20);
			switch (t[0]++) {
				case 0 -> {
					Hour.set(level, 0);
					guard[0] = MagusEntities.HOURGUARD.create(level, EntitySpawnReason.COMMAND);
					guard[0].snapTo(at.x, at.y, at.z, 0, 0);
					guard[0].setPersistenceRequired();
					level.addFreshEntity(guard[0]);
					lady[0] = MagusEntities.COURTIER.create(level, EntitySpawnReason.COMMAND);
					lady[0].snapTo(at.x + 3, at.y, at.z + 9, 0, 0);
					level.addFreshEntity(lady[0]);
				}
				case 5 -> {
					check(helper, !Hour.running(level) && !guard[0].awake(), "it should be standing there");
					was[0] = guard[0].getHealth();
					guard[0].hurtServer(level, level.damageSources().playerAttack(player), 15);
					check(helper, guard[0].getHealth() == was[0] && guard[0].waiting() == 15, "nothing lands while it's stopped");
					guard[0].hurtServer(level, level.damageSources().playerAttack(player), 400);
					check(helper, guard[0].waiting() < guard[0].getMaxHealth() * 0.5F, "and there's only so much that can wait");
					lady[0].interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
					check(helper, Favour.of(player) == null, "she's in the middle of a word");
				}
				case 100 -> {
					check(helper, Hour.wind(player) && Hour.running(level), "the watch should start it");
				}
				case 116 -> {
					check(helper, guard[0].awake() && guard[0].getHealth() < was[0] - 5, "and it all lands at once: " + guard[0].getHealth());
					lady[0].look(0);
					lady[0].interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
					check(helper, Favour.of(player) != null, "she should have asked for something");
					Favour.give(player, Favour.Want.SECONDS, 0);
					player.getInventory().add(new ItemStack(MagusItems.SPARE_SECOND, 6));
				}
				case 132 -> {
					lady[0].interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
					check(helper, Favour.of(player) == null && player.getInventory().countItem(MagusItems.SPARE_SECOND) == 1 && player.getInventory().countItem(MagusItems.BRASS_COG) == 1, "five for a cog");
					check(helper, Hour.wind(player) && !Hour.running(level), "and it stops again");
					check(helper, !Hour.wind(player), "and not straight back on");
					// People have some with them.
					player.teleportTo(level, guard[0].getX() + 3, at.y, guard[0].getZ(), Set.of(), 0, 0, true);
				}
				case 138 -> {
					check(helper, guard[0].awake(), "it should have noticed somebody that close: " + player.position() + " " + player.isAlive() + " " + guard[0].position() + " " + guard[0].isRemoved());
					guard[0].discard();
					lady[0].discard();
					return true;
				}
				default -> {
				}
			}
			return false;
		});
	}

	@GameTest(structure = ARENA, maxTicks = 3000)
	public void threeCogsAndTheDoorOpens(GameTestHelper helper) {
		int[] t = {0};
		over(helper, player -> {
			Hour.enter(player);
			Hour.clock(player);
			for (int i = -3; i <= 2; i++) {
				for (int j = -3; j <= 2; j++) {
					player.level().setChunkForced(((int) Palace.throne().x >> 4) + i, ((int) Palace.throne().z >> 4) + j, true);
				}
			}
		}, player -> {
			ServerLevel level = player.level();
			BlockPos works = BlockPos.containing(Palace.clock()).offset(0, 2, 25), door = BlockPos.containing(Palace.clock()).offset(0, 1, -32);
			switch (t[0]++) {
				case 0 -> {
					check(helper, level.getBlockState(works).is(MagusBlocks.COGWORK), "no works at " + works + ": " + level.getBlockState(works));
					use(level, player, works);
					check(helper, Hour.cogs(player) == 0, "nothing to put in it");
					for (var cog : List.of(MagusItems.BRASS_COG, MagusItems.SILVER_COG)) {
						player.getInventory().add(new ItemStack(cog));
						use(level, player, works);
					}
					check(helper, Hour.cogs(player) == (Hour.BRASS | Hour.SILVER) && player.getInventory().countItem(MagusItems.BRASS_COG) == 0, "two of them in");
					check(helper, level.getBlockState(door).is(MagusBlocks.THRONE_GATE), "no throne room at " + door + ": " + level.getBlockState(door));
					double before = player.getZ();
					use(level, player, door);
					check(helper, player.getZ() == before, "and that isn't enough");
					player.getInventory().add(new ItemStack(MagusItems.GREAT_COG));
					use(level, player, works);
					check(helper, Hour.cogs(player) == Hour.ALL, "all three");
					use(level, player, door);
					check(helper, player.getZ() < Palace.clock().z - Palace.HALF, "and now they're in");
				}
				case 40 -> {
					check(helper, Hour.king() != null && Hour.king().holds(player), "he should be there");
					check(helper, !Hour.leave(player), "and nobody gets to leave");
					Hour.king().obedient = true;
					Hour.king().skipTo(3, 0.01F);
					player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
				}
				case 200 -> {
					// Once he has said hello.
					Hour.king().hurtServer(level, level.damageSources().playerAttack(player), 400);
					check(helper, Hour.king().act() == Act.GONE, "he should have stopped: " + Hour.king().act());
				}
				case 200 + 445 -> {
					check(helper, Hour.king() == null && Hour.trusted(player), "and let go: " + Hour.king() + " " + (Hour.king() == null ? "" : Hour.king().act() + " " + Hour.king().actTick()) + " " + Hour.trusted(player));
					for (var item : List.of(MagusItems.HOUR_SEAL, MagusItems.STILL_HOURGLASS, MagusItems.ARMS.get(Arm.HOUR_HAND))) {
						check(helper, player.getInventory().countItem(item) == 1, "should have been left " + item);
					}
					return true;
				}
				default -> {
				}
			}
			return false;
		});
	}

	private static void use(ServerLevel level, ServerPlayer player, BlockPos at) {
		level.getBlockState(at).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
	}

	// ------------------------------------------------------------------ who's in it

	@GameTest(structure = ARENA, maxTicks = 900)
	public void allOfThemCanFight(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		List<EntityType<HourMob>> kinds = List.of(MagusEntities.HOURGUARD, MagusEntities.HOUR_ARCHER, MagusEntities.TOCK, MagusEntities.ECHO);
		int[] which = {0, 0};
		HourMob[] now = {null};
		helper.onEachTick(() -> {
			if (now[0] == null) {
				if (which[0] == kinds.size()) {
					helper.succeed();
					return;
				}
				player.setPos(helper.absoluteVec(new Vec3(10.5, 1, 10.5)));
				player.setDeltaMovement(Vec3.ZERO);
				player.setHealth(20);
				now[0] = put(helper, kinds.get(which[0]), 10.5, which[0] == 1 ? 18.5 : 14.5, player);
				which[1] = 0;
				return;
			}
			check(helper, ++which[1] < 220, now[0].kind + " never managed to hit anybody");
			if (player.getHealth() < 20) {
				System.out.println("[hour] " + now[0].kind + " " + (20 - player.getHealth()) + " after " + which[1]);
				now[0].discard();
				now[0] = null;
				which[0]++;
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 1500)
	public void theBiggestGuard(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 12.5));
		HourMob giant = put(helper, MagusEntities.PALACE_COLOSSUS, 10.5, 6.5, player);
		Set<Integer> stages = new HashSet<>();
		boolean[] hurt = {false};
		helper.onEachTick(() -> {
			if (!giant.isAlive()) {
				return;
			}
			hurt[0] |= player.getHealth() < 20;
			player.setHealth(20);
			if (player.tickCount % 90 == 0) {
				boolean far = stages.contains(HourMob.STRIKING) && stages.contains(HourMob.SWEPT);
				player.setPos(helper.absoluteVec(new Vec3(giant.getX() > helper.absoluteVec(new Vec3(10.5, 1, 1)).x ? 3.5 : 18.5, 1, far ? 19.5 : 10.5)));
			}
			stages.add(giant.stage());
			if (stages.contains(HourMob.STRIKING) && stages.contains(HourMob.SWEPT) && stages.contains(HourMob.LEAPING) && hurt[0]) {
				giant.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 5000);
				helper.runAfterDelay(2, () -> {
					check(helper, helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, giant.getBoundingBox().inflate(6)).stream().anyMatch(i -> i.getItem().is(MagusItems.GREAT_COG)), "it should have had a cog in it");
					helper.succeed();
				});
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void redAndBlue(GameTestHelper helper) {
		HourMob one = put(helper, MagusEntities.HOURGUARD, 8.5, 10.5, null), other = put(helper, MagusEntities.HOURGUARD, 12.5, 10.5, null);
		one.red(true);
		other.red(false);
		helper.succeedWhen(() -> check(helper, one.getHealth() < one.getMaxHealth() || other.getHealth() < other.getMaxHealth(), "they haven't settled it yet"));
	}

	@GameTest(structure = ARENA)
	public void catchingAMayfly(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Mayfly fly = put(helper, MagusEntities.MAYFLY, 11.5, 10.5, null);
		fly.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
		check(helper, fly.isRemoved() && player.getInventory().countItem(MagusItems.SPARE_SECOND) == 1, "a second, in the hand");
		helper.succeed();
	}

	// ------------------------------------------------------------------ him

	/** He's put down in the arena, and told what to do, one thing after another. */
	@GameTest(structure = ARENA, maxTicks = 1600)
	public void everythingThatHeDoesHurts(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		StillKingEntity him = king(helper, player);
		List<Act> all = List.of(Act.HANDS, Act.SWEEP, Act.TWELVE, Act.CUT, Act.RECALL, Act.STOP);
		int[] which = {-1};
		float[] taken = {0};
		him.skipTo(2, 0.6F);
		player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
		player.setHealth(200);
		helper.onEachTick(() -> {
			taken[0] += player.getMaxHealth() - player.getHealth();
			player.setHealth(player.getMaxHealth());
			if (him.act() != Act.NONE) {
				return;
			}
			if (which[0] >= 0) {
				System.out.println("[hour] " + all.get(which[0]) + " " + taken[0]);
				check(helper, taken[0] > 4, all.get(which[0]) + " didn't do anything to somebody standing still");
			}
			if (++which[0] == all.size()) {
				him.discard();
				helper.succeed();
				return;
			}
			taken[0] = 0;
			player.setPos(helper.absoluteVec(new Vec3(10.5, 1, 15.5)));
			player.setDeltaMovement(Vec3.ZERO);
			SpellEngine.setRooted(player, 0);
			him.snapTo(helper.absoluteVec(new Vec3(10.5, 1, 9.5)));
			him.begin(all.get(which[0]));
		});
	}

	static StillKingEntity king(GameTestHelper helper, ServerPlayer player) {
		StillKingEntity him = MagusEntities.STILL_KING.create(helper.getLevel(), EntitySpawnReason.EVENT);
		him.around(helper.absoluteVec(new Vec3(10.5, 1, 10.5)), 9.5);
		him.snapTo(helper.absoluteVec(new Vec3(10.5, 1, 7.5)));
		him.obedient = true;
		him.chase(player);
		SpellEngine.state(him).onlyHarms = player;
		helper.getLevel().addFreshEntity(him);
		return him;
	}

	/** He tries to put it back to how it was, and it only works if he's left to it. */
	@GameTest(structure = ARENA, maxTicks = 700)
	public void itDoesntGoBack(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		StillKingEntity him = king(helper, player);
		him.skipTo(1, 0.69F);
		float[] was = {0};
		int[] stage = {0};
		helper.onEachTick(() -> {
			player.setHealth(20);
			if (stage[0] == 0 && him.act() == Act.WIND_BACK && him.actTick() > 190) {
				check(helper, him.getHealth() > him.getMaxHealth() * 0.8F, "nobody stopped him, so he should be better: " + him.getHealth());
				check(helper, him.phase() == 2, "and he's on to the next part");
				stage[0]++;
			} else if (stage[0] == 1 && him.act() == Act.NONE) {
				him.skipTo(2, 0.35F);
				stage[0]++;
			} else if (stage[0] == 2 && him.act() == Act.WIND_BACK && him.actTick() > 30) {
				was[0] = him.getHealth();
				him.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 120);
				check(helper, him.act() == Act.UNDONE, "that should have stopped him: " + him.act() + " " + was[0] + " " + him.getHealth());
				him.discard();
				helper.succeed();
			}
		});
	}

	// ------------------------------------------------------------------ what you come out with

	@GameTest(structure = ARENA, maxTicks = 300)
	public void theGuardsArmour(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		for (Wear wear : Suit.HOURGUARD.pieces()) {
			player.setItemSlot(wear.piece.slot, WearItem.of(wear, helper.getLevel().getRandom()));
		}
		HourMob near = put(helper, MagusEntities.TOCK, 14.5, 10.5, null);
		helper.runAfterDelay(50, () -> {
			player.setHealth(6);
			player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(near), 900);
			check(helper, player.isAlive() && player.getHealth() >= 4, "there shouldn't have been time for that: " + player.getHealth());
			helper.runAfterDelay(3, () -> {
				check(helper, SpellEngine.state(near).frozen > 0, "and everything near them should have stopped");
				helper.runAfterDelay(70, () -> {
					player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(near), 900);
					check(helper, !player.isAlive(), "but only the once");
					helper.succeed();
				});
			});
		});
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void hisHourglass(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		HourMob near = put(helper, MagusEntities.HOURGUARD, 14.5, 10.5, player);
		HourglassItem.stop(player, HourglassItem.REACH, HourglassItem.LASTS);
		helper.runAfterDelay(10, () -> {
			Vec3 was = near.position();
			check(helper, SpellEngine.state(near).frozen > 0, "it should be stopped");
			helper.runAfterDelay(30, () -> {
				check(helper, near.position().distanceTo(was) < 0.3, "and still there");
				helper.runAfterDelay(40, () -> {
					check(helper, SpellEngine.state(near).frozen <= 0, "and let go of by now");
					helper.succeed();
				});
			});
		});
	}

	@GameTest(structure = ARENA, maxTicks = 200)
	public void hisWeapons(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		var dummy = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(11, 1, 11));
		dummy.setNoAi(true);
		dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
		dummy.setHealth(500);
		MagusItems.ARMS.get(Arm.MINUTE_HAND).hurtEnemy(new ItemStack(MagusItems.ARMS.get(Arm.MINUTE_HAND)), dummy, player);
		helper.runAfterDelay(30, () -> {
			float echo = 500 - dummy.getHealth();
			check(helper, echo > 3, "the minute hand should have gone round again: " + echo);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.ARMS.get(Arm.PALACE_MAUL)));
			player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
			helper.runAfterDelay(20, () -> {
				check(helper, 500 - dummy.getHealth() > echo + 10, "and that should have been felt: " + (500 - dummy.getHealth()));
				helper.succeed();
			});
		});
	}
}
