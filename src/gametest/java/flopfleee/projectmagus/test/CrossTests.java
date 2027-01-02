package flopfleee.projectmagus.test;

import flopfleee.projectmagus.crossing.CardGame;
import flopfleee.projectmagus.crossing.CrossGenerator;
import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.crossing.Errands;
import flopfleee.projectmagus.crossing.Roads;
import flopfleee.projectmagus.entity.CollectorEntity;
import flopfleee.projectmagus.entity.CollectorEntity.Act;
import flopfleee.projectmagus.entity.DeedEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.RoadMob;
import flopfleee.projectmagus.entity.Stallkeeper;
import flopfleee.projectmagus.gear.Made;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.realm.Realms;
import flopfleee.projectmagus.realm.Seals;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Crossing: getting about in it, what people want in it, and the man from downstairs. */
public class CrossTests {
	private static final String ARENA = "projectmagus-test:arena";

	static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	static <T extends Mob> T put(GameTestHelper helper, EntityType<T> type, double x, double z, ServerPlayer foe) {
		T mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(x, 1, z));
		mob.snapTo(at.x, at.y, at.z, 0, 0);
		mob.setPersistenceRequired();
		helper.getLevel().addFreshEntity(mob);
		if (foe != null) {
			mob.setTarget(foe);
		}
		return mob;
	}

	static void settled(ServerPlayer player) {
		if (player.isChangingDimension()) {
			player.hasChangedDimension();
		}
		if (!player.connection.hasClientLoaded()) {
			player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		}
	}

	/** Gets somebody somewhere that is properly there, and then gets on with it. */
	static void over(GameTestHelper helper, java.util.function.Consumer<ServerPlayer> there, java.util.function.Predicate<ServerPlayer> then) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		int[] at = {0};
		helper.onEachTick(() -> {
			settled(player);
			int t = at[0]++;
			if (t == 2) {
				there.accept(player);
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
			if (t == 30 && !player.level().isPositionEntityTicking(player.blockPosition())) {
				at[0] = 30;
				return;
			}
			if (then.test(player)) {
				helper.getLevel().getServer().getPlayerList().remove(player);
				helper.succeed();
			}
		});
	}

	// ------------------------------------------------------------------ how it's laid out

	@GameTest(structure = ARENA)
	public void everyDoorComesBack(GameTestHelper helper) {
		for (int a = -12; a <= 12; a++) {
			for (int b = -12; b <= 12; b++) {
				int[] to = Roads.through(a, b), back = Roads.through(to[0], to[1]);
				check(helper, back[0] == a && back[1] == b, "a door that only goes one way, at " + a + " " + b);
				int[] out = Crossing.beyond(a, b);
				check(helper, !Roads.court(out[0], out[1]) && (out[0] != 0 || out[1] != 0), "nobody should be let out there");
			}
		}
		check(helper, !Roads.court().equals(Roads.market()) && Vec3.atCenterOf(Roads.market()).horizontalDistance() > 200, "the big ones should be somewhere else");
		helper.succeed();
	}

	/** Along every road near the middle, somebody can walk from one end to the other without a jump. */
	@GameTest(structure = ARENA)
	public void theRoadsCanBeWalked(GameTestHelper helper) {
		ServerLevel level = helper.getLevel().getServer().getLevel(Crossing.LEVEL);
		CrossGenerator ground = (CrossGenerator) level.getChunkSource().getGenerator();
		var state = level.getChunkSource().randomState();
		for (int a = -2; a <= 2; a++) {
			for (int b = -2; b <= 2; b++) {
				for (int way = 0; way < 2; way++) {
					double was = Double.NaN;
					// From just clear of the middle of one to just short of the middle of the next.
					for (int i = 5; i < Roads.SQUARE - 5; i++) {
						int x = Roads.middle(a) + (way == 0 ? i : 1), z = Roads.middle(b) + (way == 1 ? i : 1);
						NoiseColumn column = ground.getBaseColumn(x, z, level, state);
						double top = Double.NaN;
						for (int y = 150; y > 60; y--) {
							var block = column.getBlock(y);
							if (!block.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() && column.getBlock(y + 1).getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty() && y < Math.max(Roads.height(a, b), Roads.height(a + 1 - way, b + way)) + 2) {
								top = y + block.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).max(Direction.Axis.Y);
								break;
							}
						}
						check(helper, !Double.isNaN(top), "a hole in the road at " + x + " " + z);
						check(helper, Double.isNaN(was) || Math.abs(top - was) < 0.61, "a step of " + (top - was) + " at " + x + " " + z);
						was = top;
					}
				}
			}
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------ getting there, and about

	@GameTest(structure = ARENA, maxTicks = 300)
	public void itWantsACrossroads(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		for (int i = -3; i <= 3; i++) {
			helper.setBlock(new BlockPos(10 + i, 0, 10), Blocks.DIRT_PATH);
		}
		BlockPos middle = helper.absolutePos(new BlockPos(10, 0, 10));
		check(helper, !Crossing.crossroads(helper.getLevel(), middle), "that's only a road");
		for (int i = -3; i <= 3; i++) {
			helper.setBlock(new BlockPos(10, 0, 10 + i), Blocks.DIRT_PATH);
		}
		check(helper, Crossing.crossroads(helper.getLevel(), middle), "and that's a crossroads");
		for (var item : List.of(Items.GOLD_NUGGET, Items.PAPER, MagusItems.SALT)) {
			player.getInventory().add(new ItemStack(item, 2));
		}
		Crossing.knock(player, middle);
		helper.runAfterDelay(Crossing.OPENING + 10, () -> {
			check(helper, !Crossing.here(player.level()) && player.getInventory().countItem(Items.PAPER) == 2, "not without the seal from the last one");
			Gloam.seal(player);
			Crossing.knock(player, middle);
			helper.runAfterDelay(Crossing.OPENING + 10, () -> {
				settled(player);
				check(helper, Crossing.here(player.level()), "it should have opened");
				check(helper, player.getInventory().countItem(Items.PAPER) == 1 && player.getInventory().countItem(MagusItems.SALT) == 1 && player.getInventory().countItem(Items.GOLD_NUGGET) == 1, "and taken one of each");
				check(helper, Crossing.leave(player), "and there's a way home");
				settled(player);
				check(helper, player.level() == helper.getLevel(), "to where they came from");
				helper.succeed();
			});
		});
	}

	@GameTest(structure = ARENA, maxTicks = 3000)
	public void doorsGoSomewhereAndFallingDoesToo(GameTestHelper helper) {
		int[] stage = {0, 0}, to = Crossing.beyond(1, 0);
		over(helper, player -> {
			Crossing.enter(player);
			Vec3 at = Roads.at(1, 0);
			player.teleportTo(player.level(), at.x + 14, at.y, at.z + 12, Set.of(), 0, 0, true);
		}, player -> {
			Vec3 at = Roads.at(1, 0), there = Roads.at(to[0], to[1]);
			if (stage[0] == 0) {
				check(helper, player.level().getBlockState(BlockPos.containing(at.x + 14, at.y, at.z + 14)).is(MagusBlocks.WAYWARD_DOOR), "there should be a door there");
				player.teleportTo(player.level(), at.x + 14, at.y, at.z + 14, Set.of(), 0, 0, true);
				stage[0]++;
			} else if (stage[0] == 1 && ++stage[1] > 20) {
				check(helper, player.position().subtract(there).horizontalDistance() < 50, "it should have come out at " + there + ", not " + player.position());
				player.teleportTo(player.level(), there.x + 40, Roads.BOTTOM - 4, there.z + 40, Set.of(), 0, 0, true);
				stage[0]++;
				stage[1] = 0;
			} else if (stage[0] == 2 && ++stage[1] > 3) {
				check(helper, player.getY() > 90 && player.isAlive(), "and nobody falls for ever: " + player.position());
				return true;
			}
			return false;
		});
	}

	@GameTest(structure = ARENA, maxTicks = 3000)
	public void theMarketIsOpen(GameTestHelper helper) {
		int[] t = {0};
		over(helper, Crossing::market, player -> {
			if (++t[0] < 200) {
				return false;
			}
			var there = player.level().getEntitiesOfClass(Stallkeeper.class, new AABB(Roads.market()).inflate(45, 10, 45));
			Set<Stallkeeper.Trade> trades = new HashSet<>();
			there.forEach(one -> trades.add(one.trade()));
			check(helper, trades.size() == Stallkeeper.Trade.ALL.length, "somebody hasn't turned up: " + trades);
			for (Stallkeeper one : there) {
				if (one.trade() != Stallkeeper.Trade.TRAVELLER && one.trade() != Stallkeeper.Trade.GAMBLER && one.trade() != Stallkeeper.Trade.POSTMISTRESS) {
					check(helper, one.getOffers().size() >= 4, one.trade() + " has nothing to sell");
				}
			}
			check(helper, Crossing.found(player) && Crossing.safe(player), "they should have noticed where they are");
			RoadMob thief = MagusEntities.FOOTPAD.create(player.level(), EntitySpawnReason.COMMAND);
			check(helper, Crossing.hers(player.level(), Roads.market()), "and nobody digs up the market");
			thief.discard();
			return true;
		});
	}

	// ------------------------------------------------------------------ bets, and the post

	@GameTest(structure = ARENA)
	public void fiveInARowAndHeGivesUp(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Stallkeeper dealer = put(helper, MagusEntities.STALLKEEPER, 10.5, 8.5, null);
		dealer.trade(Stallkeeper.Trade.GAMBLER);
		player.getInventory().add(new ItemStack(MagusItems.PENNY, 10));
		CardGame.fixed = new ArrayDeque<>(List.of(3, 6, 6, 9, 11, 12, 13, 5, 2));
		CardGame.sit(player, dealer);
		CardGame.act(player, CardGame.STAKE, 1);
		check(helper, player.getInventory().countItem(MagusItems.PENNY) == 5, "five on the table");
		for (int i = 0; i < 5; i++) {
			CardGame.act(player, CardGame.HIGHER, 0); // and the second six gets put back
		}
		// Five, going up by half each time and never rounded down.
		check(helper, player.getInventory().countItem(MagusItems.PENNY) == 5 + 41, "that should be 41 pennies, not " + (player.getInventory().countItem(MagusItems.PENNY) - 5));
		check(helper, player.getInventory().countItem(MagusItems.LUCKY_PENNY) == 1, "and the lucky one");
		CardGame.act(player, CardGame.STAKE, 0);
		CardGame.act(player, CardGame.HIGHER, 0);
		check(helper, player.getInventory().countItem(MagusItems.PENNY) == 44, "five, and then two, isn't higher");
		CardGame.fixed = null;
		helper.succeed();
	}

	@GameTest(structure = ARENA, maxTicks = 3000)
	public void theParcelGetsThere(GameTestHelper helper) {
		boolean[] sent = {false};
		over(helper, player -> {
			Crossing.enter(player);
			Stallkeeper clerk = MagusEntities.STALLKEEPER.create(player.level(), EntitySpawnReason.COMMAND);
			clerk.trade(Stallkeeper.Trade.POSTMISTRESS);
			Errands.post(player, clerk);
			var parcel = Errands.of(player);
			check(helper, parcel != null && player.getInventory().countItem(MagusItems.PARCEL) == 1, "they should have been given something");
			Vec3 at = Roads.at(parcel.a(), parcel.b());
			player.teleportTo(player.level(), at.x + 4, at.y, at.z + 2.5, Set.of(), 0, 0, true);
		}, player -> {
			var parcel = Errands.of(player);
			BlockPos post = BlockPos.containing(Roads.at(parcel.a(), parcel.b())).offset(4, 0, 4);
			check(helper, player.level().getBlockState(post).is(MagusBlocks.SIGNPOST), "no signpost at " + post);
			player.level().getBlockState(post).useWithoutItem(player.level(), player, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(post), Direction.UP, post, false));
			check(helper, Errands.of(player) == null && Errands.done(player) == 1, "delivered");
			check(helper, player.getInventory().countItem(MagusItems.PENNY) >= 9 && player.getInventory().countItem(MagusItems.FIRST_STAMP) == 1 && player.getInventory().countItem(MagusItems.PARCEL) == 0, "and paid for");
			return true;
		});
	}

	@GameTest(structure = ARENA, maxTicks = 3000)
	public void whatPeopleLeaveOnHerCounter(GameTestHelper helper) {
		over(helper, Crossing::market, player -> {
			BlockPos counter = Roads.market().offset(-18, 0, -23);
			for (var item : List.of(MagusItems.LUCKY_PENNY, MagusItems.BLANK_CARD, MagusItems.FIRST_STAMP)) {
				check(helper, !Crossing.summoned(player), "nobody has noticed yet");
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
				net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(counter), Direction.UP, counter, false));
				check(helper, player.getMainHandItem().isEmpty(), item + " should have been left there");
			}
			check(helper, Crossing.summoned(player) && Roads.court().equals(Crossing.site(player)), "now he'll be waiting, and the arrow should say so");
			return true;
		});
	}

	// ------------------------------------------------------------------ on the road

	@GameTest(structure = ARENA, maxTicks = 600)
	public void footpadsTakeItAndRun(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		player.getInventory().add(new ItemStack(MagusItems.PENNY, 30));
		RoadMob thief = put(helper, MagusEntities.FOOTPAD, 10.5, 14.5, player);
		boolean[] robbed = {false};
		helper.onEachTick(() -> {
			player.setHealth(20);
			int left = player.getInventory().countItem(MagusItems.PENNY);
			if (!robbed[0] && left < 30) {
				robbed[0] = true;
				check(helper, thief.stage() == RoadMob.FLEEING, "it shouldn't stay to talk about it");
				thief.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 500);
				int dropped = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, thief.getBoundingBox().inflate(4)).stream().filter(i -> i.getItem().is(MagusItems.PENNY)).mapToInt(i -> i.getItem().getCount()).sum();
				check(helper, dropped > 30 - left, "and it should all come back, with a bit more: " + dropped + " of " + (30 - left));
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void trollsOnlyWantAPenny(GameTestHelper helper) {
		ServerPlayer honest = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		RoadMob troll = put(helper, MagusEntities.TOLL_TROLL, 10.5, 10.5, null);
		helper.runAfterDelay(20, () -> {
			check(helper, troll.stage() == RoadMob.ASKING, "it should ask");
			honest.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.PENNY, 2));
			troll.interact(honest, InteractionHand.MAIN_HAND, Vec3.ZERO);
			check(helper, honest.getMainHandItem().getCount() == 1 && troll.stage() == RoadMob.PAID, "one penny, and no more");
			Vec3 past = helper.absoluteVec(new Vec3(10.5, 1, 6.5));
			honest.teleportTo(past.x, past.y, past.z);
			helper.runAfterDelay(60, () -> {
				check(helper, troll.getTarget() == null, "they've paid");
				Vec3 away = helper.absoluteVec(new Vec3(10.5, 1, 15.5));
				honest.discard();
				ServerPlayer other = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
				helper.runAfterDelay(50, () -> {
					check(helper, troll.stage() == RoadMob.ASKING && troll.getTarget() == null, "it will ask somebody else");
					other.teleportTo(past.x, past.y, past.z);
					helper.runAfterDelay(10, () -> {
						check(helper, troll.getTarget() == other, "and that's the one thing");
						helper.succeed();
					});
				});
			});
		});
	}

	// ------------------------------------------------------------------ him

	static CollectorEntity him(GameTestHelper helper, ServerPlayer player, double z) {
		CollectorEntity him = MagusEntities.COLLECTOR.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(10.5, 1, z));
		him.around(helper.absoluteVec(new Vec3(10.5, 1, 10.5)), 10);
		him.snapTo(at.x, at.y, at.z, 0, 0);
		him.obedient = true;
		him.chase(player);
		helper.getLevel().addFreshEntity(him);
		return him;
	}

	private static void book(ServerPlayer player) {
		Spellbook book = Spellbook.EMPTY;
		for (Spell spell : List.of(Spell.BLINK, Spell.MIRROR_WARD, Spell.EMBER_LASH, Spell.ASTRAL_PALM, Spell.FROST_FANGS, Spell.METEOR_DIVE)) {
			book = book.learn(spell);
		}
		Spellbook.set(player, book);
	}

	/** Everything that he does hurts somebody who stands there and lets him. */
	@GameTest(structure = ARENA, maxTicks = 1500)
	public void everythingHeDoesHurts(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		CollectorEntity him = him(helper, player, 7.5);
		List<Act> acts = List.of(Act.QUILLS, Act.STAMP, Act.CHAINS, Act.AUDIT, Act.REAP, Act.INTEREST, Act.REPOSSESS);
		int[] at = {-1, 0};
		float[] took = {0};
		Vec3 spot = player.position();
		book(player);
		helper.onEachTick(() -> {
			if (at[0] >= 0) {
				took[0] += Math.max(0, 20 - player.getHealth());
			}
			player.setHealth(20);
			player.setInvulnerableTime(0);
			player.teleportTo(spot.x, spot.y, spot.z);
			SpellEngine.renew(player);
			if (him.act() == Act.NONE && --at[1] <= 0) {
				if (at[0] >= 0) {
					System.out.println("[gloam] " + acts.get(at[0]) + " did " + took[0]);
					check(helper, took[0] > 3, acts.get(at[0]) + " only did " + took[0]);
					check(helper, took[0] < 60, acts.get(at[0]) + " did " + took[0] + ", which is a bit much");
					if (acts.get(at[0]) == Act.REPOSSESS) {
						check(helper, Seals.count(player) == 1, "and he should have taken something");
						helper.succeed();
						return;
					}
				}
				at[0]++;
				at[1] = 3;
				took[0] = 0;
				Vec3 back = helper.absoluteVec(new Vec3(10.5, 1, 7.5));
				him.snapTo(back.x, back.y, back.z, 0, 0);
				him.begin(acts.get(at[0]));
			}
		});
	}

	/** Left to himself, he gets round to all of it. */
	@GameTest(structure = ARENA, maxTicks = 3000)
	public void heHasAnOpinionOfHisOwn(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		CollectorEntity him = him(helper, player, 7.5);
		book(player);
		him.skipTo(3, 0.3F);
		him.obedient = false;
		int[] t = {0};
		helper.onEachTick(() -> {
			player.setHealth(20);
			if (++t[0] == 2600) {
				check(helper, him.done().size() >= 6 && him.position().subtract(helper.absoluteVec(new Vec3(10.5, 1, 10.5))).horizontalDistance() < 11, "he should have tried everything by now: " + him.done());
				him.discard();
				helper.succeed();
			}
		});
	}

	/** Two lots of three, and then he can't argue with it any more. */
	@GameTest(structure = ARENA, maxTicks = 1600)
	public void givenAndNotLeftBehind(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 18.2));
		CollectorEntity him = him(helper, player, 10.5);
		book(player);
		int[] at = {0, 0};
		helper.onEachTick(() -> {
			player.setHealth(20);
			player.setInvulnerableTime(0);
			SpellEngine.renew(player);
			at[1]++;
			if (at[0] == 0) {
				Seals.take(player, 400);
				check(helper, Seals.count(player) == 1, "he has one of them");
				him.skipTo(1, 0.6F);
				him.begin(Act.NONE);
				at[0]++;
				at[1] = 0;
			} else if (at[0] == 1 && him.act() == Act.CONTRACT && at[1] > 60) {
				float before = him.getHealth();
				SpellEngine.strike(player, him, player, "strike", 30, Vec3.ZERO);
				check(helper, him.getHealth() == before, "nothing gets past the contract");
				var deeds = helper.getLevel().getEntitiesOfClass(DeedEntity.class, him.getBoundingBox().inflate(20));
				check(helper, deeds.size() == CollectorEntity.DEEDS, "there should be three of them, not " + deeds.size());
				at[0] = 2;
			} else if (at[0] == 2 && him.act() == Act.CONTRACT) {
				if (him.carrying(player)) {
					SpellEngine.strike(player, him, player, "strike", 30, Vec3.ZERO);
					check(helper, !him.carrying(player) && Seals.count(player) == 0, "he should have read it, and given everything back");
				} else {
					var deeds = helper.getLevel().getEntitiesOfClass(DeedEntity.class, him.getBoundingBox().inflate(20));
					if (!deeds.isEmpty()) {
						Vec3 to = deeds.getFirst().position();
						player.teleportTo(to.x, to.y - 1, to.z);
					}
				}
			} else if (at[0] == 2 && him.act() == Act.READ) {
				check(helper, him.read() == 3 && him.phase() == 2, "that's the first three");
				float before = him.getHealth();
				SpellEngine.strike(player, him, player, "strike", 20, Vec3.ZERO);
				check(helper, before - him.getHealth() > 20, "and now it hurts more than it should");
				him.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 5000);
				check(helper, him.act() == Act.GONE && him.isAlive(), "he'd like a word first");
				at[0] = 3;
			} else if (at[0] == 3 && him.isRemoved()) {
				check(helper, Crossing.trusted(player) && player.getInventory().countItem(MagusItems.CROSSING_SEAL) == 1 && player.getInventory().countItem(MagusItems.WRENS_COIN) == 1, "and then he goes, and leaves it all behind");
				helper.succeed();
			}
		});
	}

	// ------------------------------------------------------------------ things to carry

	private static float blow(LivingEntity by, LivingEntity victim, float amount) {
		victim.setInvulnerableTime(0);
		victim.setHealth(victim.getMaxHealth());
		SpellEngine.renew(victim);
		float before = victim.getHealth();
		SpellEngine.strike(by, victim, by, "strike", amount, Vec3.ZERO);
		return before - victim.getHealth();
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void luckAndCoinsAndNotches(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Mob sheep = put(helper, net.minecraft.world.entity.EntityTypes.COW, 10.5, 13.5, null);
		sheep.setNoAi(true);
		sheep.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
		float plain = blow(player, sheep, 10);
		for (Wear wear : Suit.WAYFARER.pieces()) {
			ItemStack stack = new ItemStack(MagusItems.WEAR.get(wear));
			stack.set(Made.TYPE, new Made(wear.piece, 0, 100));
			player.setItemSlot(wear.piece.slot, stack);
		}
		int[] lucky = {0, 0};
		float[] usual = {0};
		helper.onEachTick(() -> {
			if (++lucky[1] < 10) {
				return;
			}
			if (lucky[1] < 250) {
				float did = blow(player, sheep, 10);
				usual[0] = usual[0] == 0 ? did : Math.min(usual[0], did);
				if (did > usual[0] * 1.6F) {
					lucky[0]++;
				}
				return;
			}
			check(helper, lucky[0] > 8 && lucky[0] < 60, "about one in eight, not " + lucky[0] + " in 240");
			for (Wear wear : Suit.WAYFARER.pieces()) {
				player.setItemSlot(wear.piece.slot, ItemStack.EMPTY);
			}
			if (lucky[1] < 262) {
				return;
			}
			check(helper, flopfleee.projectmagus.gear.Knacks.flip(player, true), "a coin");
			float heads = blow(player, sheep, 10);
			check(helper, Math.abs(heads - plain * 1.5F) < 0.6F, "half as much again is " + plain * 1.5F + ", not " + heads);
			flopfleee.projectmagus.gear.Knacks.flip(player, false);
			check(helper, flopfleee.projectmagus.gear.Knacks.price(player) == 0, "and tails is free");
			flopfleee.projectmagus.gear.Knacks.paid(player);
			check(helper, flopfleee.projectmagus.gear.Knacks.price(player) == 1, "once");
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void weaponsDoWhatTheySay(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Mob cow = put(helper, net.minecraft.world.entity.EntityTypes.COW, 10.5, 12.5, null), behind = put(helper, net.minecraft.world.entity.EntityTypes.COW, 10.5, 14.5, null);
		for (Mob each : List.of(cow, behind)) {
			each.setNoAi(true);
			each.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
			each.setHealth(500);
		}
		ItemStack stick = new ItemStack(MagusItems.ARMS.get(Arm.SWORDSTICK)), stamp = new ItemStack(MagusItems.ARMS.get(Arm.BAILIFFS_STAMP));
		for (int i = 0; i < 3; i++) {
			check(helper, behind.getHealth() == 500, "not until the third");
			stick.getItem().hurtEnemy(stick, cow, player);
		}
		check(helper, behind.getHealth() < 500, "straight through");
		behind.setHealth(500);
		cow.setHealth(500);
		for (int i = 0; i < 3; i++) {
			check(helper, cow.getHealth() == 500, "not until the third");
			stamp.getItem().hurtEnemy(stamp, cow, player);
		}
		check(helper, cow.getHealth() < 490, "and that's been stamped");
		cow.setHealth(500);
		behind.setHealth(500);
		player.setYRot(0);
		player.setYHeadRot(0);
		player.setXRot(0);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.ARMS.get(Arm.MARKED_DECK)));
		player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
		helper.runAfterDelay(40, () -> {
			check(helper, cow.getHealth() <= 500 - 11 && behind.getHealth() < 500, "there and back again: " + cow.getHealth() + " " + behind.getHealth());
			cow.setHealth(500);
			behind.setHealth(500);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.ARMS.get(Arm.AZBERITHS_QUILL)));
			player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
			check(helper, cow.getHealth() < 496 && behind.getHealth() < 496, "one line, through both of them");
			helper.succeed();
		});
	}
}
