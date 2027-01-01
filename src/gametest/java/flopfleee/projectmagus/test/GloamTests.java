package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.DuskArrowEntity;
import flopfleee.projectmagus.entity.DuskMob;
import flopfleee.projectmagus.entity.GloamBeast;
import flopfleee.projectmagus.entity.Hushed;
import flopfleee.projectmagus.entity.KindVayleEntity;
import flopfleee.projectmagus.entity.KindVayleEntity.Act;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.VayleDreamEntity;
import flopfleee.projectmagus.gear.Charm;
import flopfleee.projectmagus.gear.Charms;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.gear.Gear;
import flopfleee.projectmagus.gloam.Bounty;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.gloam.GloamBlocks;
import flopfleee.projectmagus.gloam.GloamGenerator;
import flopfleee.projectmagus.gloam.GloamLand;
import flopfleee.projectmagus.gloam.GloamPlace;
import flopfleee.projectmagus.gloam.Hunt;
import flopfleee.projectmagus.gloam.LoomEntity;
import flopfleee.projectmagus.gloam.Tracks;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Gloaming: being heard in it, what lives in it, what there is to make, and whose it is. */
public class GloamTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	private static <T extends Mob> T put(GameTestHelper helper, EntityType<T> type, double x, double z, ServerPlayer foe) {
		T mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(x, 1, z));
		mob.snapTo(at.x, at.y, at.z, 0, 0);
		helper.getLevel().addFreshEntity(mob);
		if (foe != null) {
			mob.setTarget(foe);
		}
		return mob;
	}

	private static void settled(ServerPlayer player) {
		if (player.isChangingDimension()) {
			player.hasChangedDimension();
		}
		if (!player.connection.hasClientLoaded()) {
			player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		}
	}

	/** Gets somebody into the Gloaming, to somewhere that is properly there, and then gets on with it. */
	private static void over(GameTestHelper helper, java.util.function.Consumer<ServerPlayer> there, java.util.function.Predicate<ServerPlayer> then) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		int[] at = {0};
		helper.onEachTick(() -> {
			settled(player);
			int t = at[0]++;
			if (t == 2) {
				check(helper, Gloam.enter(player), "there should be a way in");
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

	private static void down(ServerPlayer player, double x, double z) {
		var ground = player.level().getChunkSource().getGenerator();
		int y = ground.getBaseHeight((int) Math.floor(x), (int) Math.floor(z), net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, player.level(), player.level().getChunkSource().randomState());
		player.teleportTo(player.level(), x, y + 1, z, Set.of(), 0, 0, true);
	}

	// ------------------------------------------------------------------ where things are

	/** The Gloaming, without having to make any of it. */
	private static final class Map_ {
		final GloamGenerator ground;
		final ServerLevel level;
		final Map<Long, NoiseColumn> columns = new HashMap<>();

		Map_(GameTestHelper helper) {
			level = helper.getLevel().getServer().getLevel(Gloam.LEVEL);
			ground = (GloamGenerator) level.getChunkSource().getGenerator();
		}

		BlockState at(BlockPos pos) {
			if (pos.getY() < 0 || pos.getY() >= 172) {
				return Blocks.AIR.defaultBlockState();
			}
			return columns.computeIfAbsent(BlockPos.asLong(pos.getX(), 0, pos.getZ()), key -> ground.getBaseColumn(pos.getX(), pos.getZ(), level, level.getChunkSource().randomState())).getBlock(pos.getY());
		}

		boolean open(BlockPos pos) {
			BlockState state = at(pos);
			return state.getCollisionShape(EmptyBlockGetter.INSTANCE, pos).isEmpty() || climbs(pos);
		}

		boolean climbs(BlockPos pos) {
			return at(pos).getBlock() instanceof LadderBlock;
		}

		boolean stand(BlockPos pos) {
			return open(pos) && open(pos.above()) && (!at(pos).getFluidState().isEmpty() || climbs(pos) || climbs(pos.below()) || !open(pos.below()));
		}

		/** Everywhere that somebody could walk to, without falling more than three. */
		Set<BlockPos> walk(BlockPos from, AABB in, int most, BlockPos to_) {
			Set<BlockPos> been = new HashSet<>();
			// Whatever looks nearest first, if there is somewhere in particular to be.
			java.util.Queue<BlockPos> next = to_ == null ? new ArrayDeque<>() : new java.util.PriorityQueue<>(Comparator.comparingDouble(b -> Math.hypot(b.getX() - to_.getX(), b.getZ() - to_.getZ())));
			next.add(from);
			been.add(from);
			while (!next.isEmpty() && been.size() < most) {
				BlockPos at = next.poll();
				if (to_ != null && Math.hypot(at.getX() - to_.getX(), at.getZ() - to_.getZ()) < 20) {
					break;
				}
				if (climbs(at) || climbs(at.below()) || climbs(at.above())) {
					for (BlockPos to : List.of(at.above(), at.below())) {
						if (stand(to) && in.contains(Vec3.atCenterOf(to)) && been.add(to)) {
							next.add(to);
						}
					}
				}
				for (Direction way : Direction.Plane.HORIZONTAL) {
					BlockPos side = at.relative(way);
					for (int up = 1; up >= -3; up--) {
						BlockPos to = side.above(up);
						if (up == 1 && !open(at.above(2)) || up < 0 && !(open(side) && open(side.above()))) {
							continue;
						}
						if (stand(to)) {
							if (in.contains(Vec3.atCenterOf(to)) && been.add(to)) {
								next.add(to);
							}
							break;
						}
					}
				}
			}
			return been;
		}
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void everyPlaceCanBeLookedRound(GameTestHelper helper) {
		Map_ map = new Map_(helper);
		Map<GloamPlace.Kind, Integer> how = new EnumMap<>(GloamPlace.Kind.class);
		for (GloamPlace place : map.ground.around(0, 0, 900).stream().sorted(Comparator.comparingDouble(p -> Math.hypot(p.x(), p.z()))).toList()) {
			if (how.merge(place.kind(), 1, Integer::sum) > 2) {
				continue;
			}
			int wide = place.kind().wide;
			BlockPos front = null;
			for (int v = 12; v > 6 && front == null; v--) {
				for (int u = 0; u < 4 && front == null; u++) {
					for (int up = 0; up < 3 && front == null; up++) {
						BlockPos at = BlockPos.containing(place.spot(u, up, v));
						front = map.stand(at) ? at : null;
					}
				}
			}
			check(helper, front != null, "there should be somewhere to stand in front of " + place);
			Vec3 middle = new Vec3(place.x(), place.floor(), place.z());
			Set<BlockPos> been = map.walk(front, new AABB(middle, middle).inflate(wide + 2, 34, wide + 2), 30000, null);
			int chests = 0;
			for (int u = -wide; u <= wide; u++) {
				for (int v = -wide; v <= wide; v++) {
					for (int up = -6; up <= 30; up++) {
						BlockPos at = BlockPos.containing(place.spot(u, up, v));
						if (!map.at(at).is(Blocks.CHEST)) {
							continue;
						}
						chests++;
						check(helper, been.stream().anyMatch(b -> b.distManhattan(at) <= 2), "nobody could get to the chest in " + place + " at " + u + ", " + up + ", " + v + ", having been to " + been.size());
					}
				}
			}
			check(helper, chests == 1, "there should be one chest in " + place + ", and there are " + chests);
			var types = List.of(MagusEntities.HUSHED_CUB, MagusEntities.HUSHED_STALKER, MagusEntities.HUSHED_SEER, MagusEntities.DUSK_HOUND, MagusEntities.NIGHTMARE, MagusEntities.MOON_MOTH);
			for (GloamPlace.Spot spot : place.kind().folk) {
				Vec3 at = place.spot(spot.u(), spot.up(), spot.v());
				AABB box = types.get(spot.who()).getDimensions().makeBoundingBox(at).deflate(0.01);
				for (BlockPos each : BlockPos.betweenClosed(box)) {
					var shape = map.at(each).getCollisionShape(EmptyBlockGetter.INSTANCE, each);
					check(helper, shape.isEmpty() || !shape.bounds().move(each).intersects(box), "somebody would be stuck in " + map.at(each) + " in " + place + " at " + spot);
				}
				if (spot.who() < 5) {
					BlockPos under = BlockPos.containing(at).below();
					check(helper, !map.open(under), "and there should be a floor under " + spot + " in " + place);
				}
			}
		}
		System.out.println("[gloam] within 900: " + how);
		check(helper, how.size() == GloamPlace.Kind.values().length, "there should be some of everything within 900 blocks, and there is " + how);
		helper.succeed();
	}

	/** To the Lodge, in at the door, as far as the loom and the basin, and then on to the glade. */
	@GameTest(structure = ARENA, maxTicks = 600)
	public void theWholeWayCanBeWalked(GameTestHelper helper) {
		Map_ map = new Map_(helper);
		BlockPos from = BlockPos.containing(GloamLand.ARRIVAL);
		check(helper, map.stand(from), "there should be somewhere to arrive");
		BlockPos lodge = GloamLand.lodge(), glade = GloamLand.glade();
		Set<BlockPos> been = map.walk(from, new AABB(-800, 20, -800, 800, 160, 800), 420000, lodge);
		double near = been.stream().mapToDouble(b -> Math.hypot(b.getX() - lodge.getX(), b.getZ() - lodge.getZ())).min().orElse(9999);
		check(helper, near < 30, "nobody could walk to the Lodge: they got within " + near);
		BlockPos step = BlockPos.containing(GloamLand.doorstep());
		check(helper, map.stand(step), "there should be somewhere to stand outside it");
		Set<BlockPos> inside = map.walk(step, new AABB(lodge).inflate(30, 20, 30), 30000, null);
		for (BlockPos want : List.of(GloamLand.loom(), GloamLand.basin())) {
			check(helper, inside.stream().anyMatch(b -> b.distManhattan(want) <= 3), "nobody could get to " + map.at(want) + " at " + want);
		}
		Set<BlockPos> on = map.walk(step, new AABB(-1000, 20, -1000, 1000, 160, 1000), 420000, glade);
		near = on.stream().mapToDouble(b -> Math.hypot(b.getX() - glade.getX(), b.getZ() - glade.getZ())).min().orElse(9999);
		check(helper, near < 30, "nobody could walk to the glade: they got within " + near);
		BlockPos seat = BlockPos.containing(GloamLand.seat()).offset(0, 0, 2);
		Set<BlockPos> grass = map.walk(glade, new AABB(glade).inflate(GloamLand.RING, 10, GloamLand.RING), 9000, null);
		check(helper, grass.contains(seat), "and there should be a way right up to her");
		for (int i = 0; i < GloamLand.LANTERNS; i++) {
			BlockPos lantern = GloamLand.lantern(i);
			check(helper, map.at(lantern).getBlock() instanceof GloamBlocks.Lantern, "there should be a lantern at " + lantern + ", and there is " + map.at(lantern));
			check(helper, grass.stream().anyMatch(b -> b.distSqr(lantern) < 14), "that somebody can reach");
		}
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void onlyAtSunsetAndOnlyWithTheSeal(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		BlockPos at = helper.absolutePos(new BlockPos(10, 1, 12));
		check(helper, !Gloam.knock(player, at, Blocks.OAK_LOG.defaultBlockState()), "an oak wouldn't know what it was being asked");
		check(helper, Gloam.knock(player, at, Blocks.DARK_OAK_LOG.defaultBlockState()) && !Gloam.here(player.level()), "without the seal it should only say so");
		check(helper, Kiln.seal(player), "this is the first time");
		helper.succeed();
	}

	// ------------------------------------------------------------------ being heard

	@GameTest(structure = ARENA, maxTicks = 3000)
	public void lightGetsNoticedAndFernsDoNot(GameTestHelper helper) {
		int[] at = {0};
		over(helper, player -> down(player, 60.5, 60.5), player -> {
			int t = at[0]++;
			player.setHealth(20);
			player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
			if (t == 0) {
				player.level().setBlockAndUpdate(player.blockPosition(), Blocks.AIR.defaultBlockState()); // from last time
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.TORCH));
				player.setShiftKeyDown(false);
			} else if (t == 200) {
				check(helper, Gloam.notice(player) > 8, "a torch should get somebody noticed, and it is at " + Gloam.notice(player));
				Gloam.stir(player, 50);
				player.level().setBlockAndUpdate(player.blockPosition(), MagusBlocks.HUSHFERN.defaultBlockState());
				player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				check(helper, Gloam.hidden(player), "nobody should be able to see into the ferns");
			} else if (t == 400) {
				check(helper, Gloam.notice(player) < 5, "and they should have been forgotten about, and it is at " + Gloam.notice(player));
				return true;
			}
			return false;
		});
	}

	@GameTest(structure = ARENA, maxTicks = 4000)
	public void theHuntRidesAndCanBeLost(GameTestHelper helper) {
		int[] at = {0};
		boolean[] rode = {false};
		over(helper, player -> down(player, 110.5, -30.5), player -> {
			int t = at[0]++;
			player.setHealth(20);
			if (t == 0) {
				Hunt.call(player.level(), player);
				check(helper, Hunt.on(player), "the horn should have gone");
			}
			if (!rode[0]) {
				Gloam.stir(player, 100);
			}
			var riders = player.level().getEntitiesOfClass(DuskMob.class, player.getBoundingBox().inflate(60), m -> m.kind == DuskMob.Kind.HUNTSMAN);
			if (t < Hunt.HORN - 10) {
				check(helper, riders.isEmpty(), "nobody should be here yet");
			} else if (!riders.isEmpty() && !rode[0]) {
				rode[0] = true;
				check(helper, riders.getFirst().getTarget() == player, "he should know who it is that he is after");
				at[0] = 1000;
			} else if (rode[0] && t > 1040) {
				// Into the ferns.
				if (!Gloam.hidden(player)) {
					player.level().setBlockAndUpdate(player.blockPosition(), MagusBlocks.HUSHFERN.defaultBlockState());
				}
				if (!Hunt.on(player)) {
					check(helper, riders.isEmpty(), "and they should all have gone");
					return true;
				}
			}
			return false;
		});
	}

	@GameTest(structure = ARENA, maxTicks = 3000)
	public void footprintsGoSomewhere(GameTestHelper helper) {
		int[] at = {0};
		over(helper, player -> down(player, -70.5, 40.5), player -> {
			int t = at[0]++;
			player.setHealth(20);
			Gloam.stir(player, -100);
			if (t % 300 == 299) {
				System.out.println("[gloam] tracks at " + t + ": " + player.position() + " " + Tracks.of(player));
			}
			if (Tracks.of(player).isEmpty() && t < 400) {
				if (t % 20 == 0) {
					player.setYRot(t * 7);
					Tracks.begin(player.level(), player);
				}
				return false;
			}
			if (t > 300 && t % 15 == 0 && !Tracks.of(player).isEmpty()) {
				List<Vec3> trail = Tracks.of(player);
				Vec3 to = trail.get(Math.min(trail.size() - 2, (t - 300) / 30));
				player.setPos(to);
				player.level().getChunkSource().move(player);
			}
			return !player.level().getEntitiesOfClass(GloamBeast.class, player.getBoundingBox().inflate(50), b -> b.hart).isEmpty();
		});
	}

	// ------------------------------------------------------------------ what lives there

	@GameTest(structure = ARENA, maxTicks = 400)
	public void aHoundShowsYouFirst(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 12.5));
		DuskMob hound = put(helper, MagusEntities.DUSK_HOUND, 10.5, 6.5, player);
		shows(helper, player, hound, () -> hound.stage() == DuskMob.WINDING, hound.windup());
	}

	@GameTest(structure = ARENA, maxTicks = 500)
	public void theHuntsmanShowsYouFirst(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 17.5));
		DuskMob rider = put(helper, MagusEntities.HUNTSMAN, 10.5, 5.5, player);
		shows(helper, player, rider, () -> rider.stage() == DuskMob.WINDING || rider.stage() == DuskMob.THROWING, 24);
	}

	/** Whether that was who hurt them last. There are other people next door firing arrows about. */
	private static boolean by(ServerPlayer player, Mob mob) {
		return player.getLastDamageSource() != null && player.getLastDamageSource().getEntity() == mob;
	}

	/** Nobody gets hurt without having had that long to do something about it. */
	private static void shows(GameTestHelper helper, ServerPlayer player, Mob mob, BooleanSupplier winding, int least) {
		int[] began = {-1};
		helper.onEachTick(() -> {
			if (!by(player, mob)) {
				player.setHealth(20);
			}
			if (began[0] < 0 && winding.getAsBoolean()) {
				began[0] = mob.tickCount;
			}
			if (player.getHealth() < 20) {
				check(helper, began[0] > 0 && mob.tickCount - began[0] >= least - 1, "there should be time to see it coming, and there were " + (mob.tickCount - began[0]));
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 500)
	public void aNightmareOnlyMovesWhenNobodyIsLooking(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 17.5));
		DuskMob mare = put(helper, MagusEntities.NIGHTMARE, 10.5, 5.5, player);
		Vec3[] was = new Vec3[1];
		helper.onEachTick(() -> {
			player.setHealth(20);
			boolean watching = mare.tickCount < 60;
			player.setYRot(watching ? 180 : 0);
			player.setYHeadRot(player.getYRot());
			if (mare.tickCount == 10) {
				was[0] = mare.position();
			} else if (mare.tickCount == 58) {
				check(helper, mare.position().distanceTo(was[0]) < 0.3, "it moved while somebody was looking at it, by " + mare.position().distanceTo(was[0]));
				check(helper, mare.getCustomName() != null && mare.getCustomName().getString().equals(player.getName().getString()), "it should be calling itself by somebody's name");
			} else if (mare.tickCount > 60 && mare.stage() == DuskMob.WINDING) {
				check(helper, mare.distanceTo(player) < 4, "and it should have got right up behind them");
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void theHushedOnlyMindBeingHit(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		Hushed stalker = put(helper, MagusEntities.HUSHED_STALKER, 10.5, 6.5, null);
		helper.runAfterDelay(80, () -> {
			check(helper, stalker.getTarget() == null && player.getHealth() == 20, "they should leave somebody quiet alone");
			check(helper, stalker.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "and have something to say");
			stalker.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 2);
		});
		int[] drew = {-1};
		helper.onEachTick(() -> {
			if (drew[0] < 0 && stalker.act() == Hushed.Act.DRAW) {
				drew[0] = stalker.tickCount;
			}
			if (!by(player, stalker)) {
				player.setHealth(20);
			}
			if (player.getHealth() < 20) {
				check(helper, drew[0] > 80 && stalker.tickCount - drew[0] >= Hushed.Act.DRAW.wind, "the bow should be seen being drawn");
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void aSeerLetsYouSeeWhereItWillLand(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		Hushed seer = put(helper, MagusEntities.HUSHED_SEER, 10.5, 6.5, player);
		seer.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 2);
		shows(helper, player, seer, () -> seer.act() == Hushed.Act.BEAMS, Hushed.Act.BEAMS.wind + Hushed.FALLS);
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void aSeerPaysUp(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		Bounty.talk(player);
		Bounty bounty = Bounty.of(player);
		check(helper, bounty != null && bounty.done() == 0, "there should be something that wants doing");
		var types = List.of(MagusEntities.DUSK_HOUND, MagusEntities.NIGHTMARE, MagusEntities.MOON_MOTH, MagusEntities.DUSK_HART, MagusEntities.HUNTSMAN);
		for (int i = 0; i < bounty.want().many; i++) {
			Mob mob = put(helper, types.get(bounty.what()), 4 + i * 2.5, 6.5, null);
			mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1000);
		}
		check(helper, Bounty.of(player).done() == bounty.want().many, "every one of them should count");
		Bounty.talk(player);
		check(helper, Bounty.of(player) == null && player.getInventory().countItem(MagusItems.MOONFLAX) >= 6, "and then there should be something for it");
		helper.succeed();
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void aMothLetsGoOfItsDust(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		GloamBeast moth = put(helper, MagusEntities.MOON_MOTH, 10.5, 9.5, null);
		moth.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 2);
		shows(helper, player, moth, () -> moth.stirred() > 0, GloamBeast.DUSTING - 2);
	}

	@GameTest(structure = ARENA)
	public void theyAllHaveAnEgg(GameTestHelper helper) {
		for (String name : List.of("dusk_hound", "huntsman", "nightmare", "dusk_hart", "moon_moth", "hushed_cub", "hushed_stalker", "hushed_seer", "kind_vayle")) {
			check(helper, MagusItems.EGGS.stream().anyMatch(egg -> egg.getDescriptionId().contains(name)), "there is no egg for " + name);
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------ the loom

	private static void use(ServerPlayer player, BlockPos at) {
		player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
	}

	@GameTest(structure = ARENA, maxTicks = 1200)
	public void aRingCanBeMadeByHand(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 12.5));
		helper.setBlock(new BlockPos(10, 1, 9), MagusBlocks.LOOM);
		helper.setBlock(new BlockPos(13, 1, 12), MagusBlocks.BASIN);
		BlockPos at = helper.absolutePos(new BlockPos(10, 1, 9)), water = helper.absolutePos(new BlockPos(13, 1, 12));
		LoomEntity loom = helper.getBlockEntity(new BlockPos(10, 1, 9), LoomEntity.class), basin = helper.getBlockEntity(new BlockPos(13, 1, 12), LoomEntity.class);
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.MOONFLAX, 6));
		use(player, at);
		check(helper, loom.strung && player.getMainHandItem().isEmpty(), "it should have been strung");
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.ESSENCES.get(Essence.HOUND)));
		use(player, at);
		check(helper, loom.essence == Essence.HOUND, "and have something in it");
		helper.onEachTick(() -> {
			if (loom.essence != null) {
				if (Math.abs(loom.light(0) - loom.mark) < 0.035F) {
					use(player, at);
				}
				return;
			}
			ItemStack held = player.getMainHandItem();
			Charm charm = Charm.of(held);
			if (basin.soaking == null && charm != null && !charm.set()) {
				check(helper, charm.quality() > 62, "that was good weaving, and it came to " + charm.quality());
				use(player, water);
				check(helper, basin.soaking != null, "it should be in the basin");
			} else if (basin.soaking != null && basin.bright(0) > 90) {
				use(player, water);
				Charm done = Charm.of(player.getMainHandItem());
				check(helper, done != null && done.set() && done.quality() > 92 && !done.amulet(), "it should be as good as they get, and it is " + done);
				player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
				check(helper, !Charms.of(player).ring().isEmpty() && player.getMainHandItem().isEmpty(), "and on a finger");
				check(helper, Gear.of(player).power() > 0.05F, "where it should do some good");
				Charms.remove(player, false);
				check(helper, Charms.of(player).ring().isEmpty() && Gear.of(player).power() == 0, "and come off again");
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA)
	public void onlyADreamGoesPastFive(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 12.5));
		helper.setBlock(new BlockPos(10, 1, 9), MagusBlocks.LOOM);
		BlockPos at = helper.absolutePos(new BlockPos(10, 1, 9));
		LoomEntity loom = helper.getBlockEntity(new BlockPos(10, 1, 9), LoomEntity.class);
		loom.strung = true;
		ItemStack ring = new ItemStack(MagusItems.CHARMS.get(Essence.MOTH)[0]);
		ring.set(Charm.TYPE, new Charm(Essence.MOTH, false, 5, 95, true));
		player.getInventory().add(8, new ItemStack(MagusItems.ESSENCES.get(Essence.MOTH), 9));
		player.setItemInHand(InteractionHand.MAIN_HAND, ring);
		use(player, at);
		check(helper, loom.essence == null && !player.getMainHandItem().isEmpty(), "it shouldn't go any further without dream silk");
		player.getInventory().add(9, new ItemStack(MagusItems.ESSENCES.get(Essence.KIND)));
		use(player, at);
		check(helper, loom.essence == Essence.MOTH && loom.level_ == 6 && player.getInventory().countItem(MagusItems.ESSENCES.get(Essence.KIND)) == 0, "with it, it should");
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void theKindDreamSavesYouFromThings(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 12.5)), other = MockPlayers.survival(helper, new Vec3(12.5, 1, 12.5));
		Charms.wear(player, new ItemStack(MagusItems.CHARMS.get(Essence.KIND)[1]));
		DuskMob hound = put(helper, MagusEntities.DUSK_HOUND, 10.5, 9.5, null);
		SpellEngine.strike(hound, player, hound, "dusk_bite", 500, Vec3.ZERO);
		check(helper, player.isAlive() && player.getHealth() > 0, "that should only have been a dream");
		player.removeAllEffects();
		Charms.wear(other, new ItemStack(MagusItems.CHARMS.get(Essence.KIND)[1]));
		SpellEngine.strike(player, other, player, "strike", 5000, Vec3.ZERO);
		check(helper, !other.isAlive() || other.getHealth() <= 0, "but it is no help against people");
		helper.succeed();
	}

	// ------------------------------------------------------------------ her

	private static KindVayleEntity her(GameTestHelper helper, ServerPlayer player, double z) {
		KindVayleEntity her = MagusEntities.KIND_VAYLE.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(10.5, 1, z));
		her.around(helper.absoluteVec(new Vec3(10.5, 1, 10.5)), 11);
		her.snapTo(at.x, at.y, at.z, 0, 0);
		her.obedient = true;
		her.chase(player);
		helper.getLevel().addFreshEntity(her);
		return her;
	}

	private static float blow(KindVayleEntity her, ServerPlayer player) {
		float before = her.getHealth();
		SpellEngine.strike(player, her, player, "strike", 20, Vec3.ZERO);
		return before - her.getHealth();
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void sheIsOnlyRealInTheLight(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		KindVayleEntity her = her(helper, player, 9.5);
		her.begin(Act.NONE);
		helper.runAfterDelay(5, () -> {
			float dark = blow(her, player);
			BlockPos lantern = helper.absolutePos(new BlockPos(14, 4, 10));
			helper.getLevel().setBlockAndUpdate(lantern, MagusBlocks.MOON_LANTERN.defaultBlockState());
			check(helper, GloamBlocks.Lantern.light(helper.getLevel(), lantern), "it should light");
			check(helper, !GloamBlocks.Lantern.light(helper.getLevel(), lantern), "and only the once");
			helper.runAfterDelay(5, () -> {
				check(helper, her.lit(), "she should be standing in it");
				float light = blow(her, player);
				check(helper, dark > 0 && light > dark * 3, "it should make a great deal of difference: " + dark + " and " + light);
				her.skipTo(2);
				her.begin(Act.SNUFF);
				helper.runAfterDelay(40, () -> {
					check(helper, !her.lit(), "and she can put it out");
					helper.succeed();
				});
			});
		});
	}

	@GameTest(structure = ARENA, maxTicks = 200)
	public void theSongHasGapsInIt(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		double[] turns = {0.3, 1.9, 4.4};
		for (double turn : turns) {
			int quiet = 0;
			for (int i = 0; i < 360; i++) {
				quiet += KindVayleEntity.gap(Math.toRadians(i), turn) ? 1 : 0;
			}
			check(helper, quiet > 130 && quiet < 180, "a good third of it should be quiet, and it is " + quiet);
		}
		KindVayleEntity her = her(helper, player, 10.5);
		her.begin(Act.LULLABY);
		float[] most = {0};
		helper.onEachTick(() -> most[0] = Math.max(most[0], KindVayleEntity.drowsy(player)));
		helper.runAfterDelay(130, () -> {
			System.out.println("[vayle] three rings left somebody standing still at " + most[0]);
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void anEmbraceCanBeGotOutOf(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		KindVayleEntity her = her(helper, player, 7.5);
		her.begin(Act.EMBRACE);
		boolean[] held = {false};
		int[] since = {0};
		helper.onEachTick(() -> {
			if (player.getHealth() < 20 && !held[0]) {
				held[0] = true;
				since[0] = her.tickCount;
				check(helper, her.tickCount >= 32, "she should have held her arms out first");
			}
			if (held[0] && her.tickCount == since[0] + 8) {
				player.setHealth(20);
				for (int i = 0; i < 3; i++) {
					blow(her, player);
				}
			}
			if (held[0] && her.tickCount > since[0] + 12) {
				check(helper, her.act() == Act.NONE, "she should have let go, and is on " + her.act());
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void theOthersAreOnlyDreams(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 12.5));
		KindVayleEntity her = her(helper, player, 7.5);
		her.skipTo(2);
		her.begin(Act.DREAMS);
		helper.runAfterDelay(40, () -> {
			var dreams = helper.getLevel().getEntitiesOfClass(VayleDreamEntity.class, her.getBoundingBox().inflate(14));
			check(helper, dreams.size() == 2, "there should be three of her, and there are " + (dreams.size() + 1));
			SpellEngine.strike(player, dreams.getFirst(), player, "strike", 5, Vec3.ZERO);
			check(helper, dreams.getFirst().isRemoved(), "and it only takes one hit to find out");
			check(helper, KindVayleEntity.drowsy(player) > 10, "which isn't free");
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void whatSheWasHolding(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 15.5));
		KindVayleEntity her = her(helper, player, 9.5);
		her.skipTo(3);
		her.begin(Act.WOKEN);
		her.setHealth(5);
		blow(her, player);
		check(helper, her.act() == Act.GONE && her.isAlive(), "she gets to say something first");
		helper.runAfterDelay(215, () -> {
			var bag = player.getInventory();
			check(helper, her.isRemoved(), "and then there isn't anybody there");
			check(helper, bag.countItem(MagusItems.GLOAM_SEAL) == 1 && bag.countItem(MagusItems.ESSENCES.get(Essence.KIND)) == 1 && bag.countItem(MagusItems.CHARMS.get(Essence.KIND)[1]) == 1, "the first time, they should get all of it");
			check(helper, !Gloam.seal(player) && Gloam.trusted(player), "and there is only ever the one seal");
			helper.succeed();
		});
	}

	/** In the real glade, from being spoken to until the end, with nobody telling her what to do. */
	@GameTest(structure = ARENA, maxTicks = 24000)
	public void theWholeFight(GameTestHelper helper) {
		int[] at = {0};
		float[] hurt = {0};
		int[] slept = {0};
		over(helper, player -> check(helper, Gloam.visit(player), "there should be a way to her"), player -> {
			int t = at[0]++;
			KindVayleEntity her = Gloam.vayle();
			if (her == null && t > 100) {
				System.out.println("[vayle] over after " + t / 20 + " seconds, having done " + Math.round(hurt[0]) + " damage");
				check(helper, player.getInventory().countItem(MagusItems.GLOAM_SEAL) == 1, "whoever won should have the seal");
				return true;
			}
			if (her == null) {
				return false;
			}
			BlockPos g = GloamLand.glade();
			Vec3 middle = new Vec3(g.getX() + 0.5, GloamLand.FLOOR, g.getZ() + 0.5);
			if (t == 20) {
				check(helper, her.sitting(), "she should be on the swing");
				for (int i = 0; i < 5; i++) {
					her.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
				}
				check(helper, her.act() == Act.RISE, "and get up, after a while");
			}
			if (t < 100) {
				return false;
			}
			if (t % 400 == 0) {
				System.out.println("[vayle] " + t / 20 + "s phase " + her.phase() + " health " + Math.round(her.getHealth()) + " lit " + her.lit() + " act " + her.act() + " drowsy " + Math.round(KindVayleEntity.drowsy(player)) + " " + her.done());
			}
			check(helper, her.position().subtract(middle).horizontalDistance() < GloamLand.RING + 1 && Math.abs(her.getY() - GloamLand.FLOOR) < 1, "she got out, to " + her.position().subtract(middle));
			hurt[0] += player.getMaxHealth() - player.getHealth();
			player.setHealth(player.getMaxHealth());
			// Somebody who runs from one lantern to the next, lights it, and waits for her next to it.
			int which = t / 500 % GloamLand.LANTERNS;
			BlockPos lantern = GloamLand.lantern(which);
			Vec3 by = Vec3.atBottomCenterOf(lantern).add(middle.subtract(Vec3.atBottomCenterOf(lantern)).multiply(1, 0, 1).normalize().scale(3));
			Vec3 step = by.subtract(player.position()).multiply(1, 0, 1);
			Vec3 to = player.position().add(step.length() > 0.25 ? step.normalize().scale(0.25) : step);
			player.setPos(to.x, GloamLand.FLOOR, to.z);
			player.setOnGround(true);
			if (step.length() < 1) {
				GloamBlocks.Lantern.light(player.level(), lantern);
			}
			if (t % 22 == 0) {
				SpellEngine.strike(player, her, player, "strike", 7, Vec3.ZERO);
			}
			return false;
		});
	}
}
