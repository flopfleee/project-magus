package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.CinderMage;
import flopfleee.projectmagus.entity.CinderMage.Act;
import flopfleee.projectmagus.entity.EmberEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.kiln.KilnForge;
import flopfleee.projectmagus.kiln.KilnGenerator;
import flopfleee.projectmagus.kiln.KilnPlace;
import flopfleee.projectmagus.lore.Pages;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The Cinderkin, where they live, and what has been torn out of the book. */
public class CinderkinTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	private static CinderMage mage(GameTestHelper helper, EntityType<CinderMage> type, double z, ServerPlayer foe) {
		CinderMage mage = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(10.5, 1, z));
		mage.snapTo(at.x, at.y, at.z, 0, 0);
		helper.getLevel().addFreshEntity(mage);
		mage.setTarget(foe);
		return mage;
	}

	// ------------------------------------------------------------------ pages

	@GameTest(structure = ARENA)
	public void noPageTurnsUpTwice(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Pages.give(player, 1, false);
		ItemStack sooty = new ItemStack(MagusItems.SOOTY_PAGE, 16);
		player.setItemInHand(InteractionHand.MAIN_HAND, sooty);
		int kiln = 0;
		for (int page = 1; page <= Pages.COUNT; page++) {
			kiln += Pages.from(page) == Pages.From.KILN ? 1 : 0;
		}
		for (int i = 0; i < 16; i++) {
			player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
		}
		check(helper, Pages.of(player).size() == kiln + 1, "each should be a new one until they run out, and there are " + Pages.of(player));
		check(helper, new HashSet<>(Pages.of(player)).size() == Pages.of(player).size(), "and none of them twice");
		check(helper, player.getMainHandItem().getCount() == 16 - kiln, "and the ones they can't use should be left for somebody else");
		for (Pages.From from : Pages.From.values()) {
			for (int i = 0; i < Pages.COUNT; i++) {
				Pages.award(player, from);
			}
		}
		check(helper, Pages.of(player).size() == Pages.COUNT, "all of them should be somewhere to be found");
		for (int page = 1; page <= Pages.COUNT; page++) {
			String words = Pages.text(page).getString();
			check(helper, words.length() > 40 && !words.startsWith("page."), "page " + page + " has nothing on it");
		}
		helper.succeed();
	}

	// ------------------------------------------------------------------ the people

	@GameTest(structure = ARENA, maxTicks = 300)
	public void anAcolyteShowsYouFirst(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 17.5));
		CinderMage mage = mage(helper, MagusEntities.CINDER_ACOLYTE, 7.5, player);
		int[] began = {-1};
		float[] least = {20};
		helper.onEachTick(() -> {
			least[0] = Math.min(least[0], player.getHealth());
			if (began[0] < 0 && mage.act() == Act.BOLT) {
				began[0] = mage.tickCount;
			}
			if (least[0] < 20) {
				check(helper, began[0] > 0 && mage.tickCount - began[0] >= Act.BOLT.wind + 6, "there should be time to see it coming, and there were " + (mage.tickCount - began[0]));
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void anEmberGoesBackWhereItCameFrom(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 17.5));
		CinderMage mage = mage(helper, MagusEntities.CINDER_ACOLYTE, 8.5, player);
		float full = mage.getHealth();
		flopfleee.projectmagus.magic.Spellbook.set(player, flopfleee.projectmagus.magic.Spellbook.of(player).learn(Spell.MIRROR_WARD));
		helper.onEachTick(() -> {
			player.setHealth(20);
			player.setYRot(180);
			for (EmberEntity ember : helper.getLevel().getEntitiesOfClass(EmberEntity.class, player.getBoundingBox().inflate(2.2))) {
				if (ember.getOwner() == mage) {
					SpellEngine.tryCast(player, Spell.MIRROR_WARD, Vec3.ZERO);
				}
			}
			if (mage.getHealth() < full) {
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 200)
	public void hittingAMageFirstStopsIt(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 12.5));
		CinderMage mage = mage(helper, MagusEntities.CINDER_WARDEN, 10.5, player);
		helper.onEachTick(() -> {
			if (mage.act() == Act.SWING) {
				SpellEngine.stagger(mage, 20);
				helper.runAfterDelay(2, () -> {
					check(helper, mage.act() == Act.NONE, "it should have lost its place, and is still on " + mage.act());
					check(helper, player.getHealth() == 20, "and nobody should have been hit");
					helper.succeed();
				});
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 400)
	public void aCinderwrightGetsThemBackUp(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 18.5));
		CinderMage wright = mage(helper, MagusEntities.CINDERWRIGHT, 5.5, player);
		CinderMage hurt = mage(helper, MagusEntities.CINDER_WARDEN, 8.5, player);
		hurt.setNoAi(true);
		hurt.setHealth(5);
		helper.onEachTick(() -> {
			player.setHealth(20);
			if (hurt.getHealth() > 15) {
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 200)
	public void theyLeaveHerFriendsAlone(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 14.5));
		Kiln.seal(player);
		CinderMage mage = mage(helper, MagusEntities.CINDER_ACOLYTE, 9.5, null);
		helper.runAfterDelay(120, () -> {
			check(helper, mage.getTarget() == null && player.getHealth() == 20, "they should leave somebody with the seal alone");
			check(helper, mage.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction(), "and have something to say");
			mage.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 2);
			helper.runAfterDelay(20, () -> {
				check(helper, mage.getTarget() == player, "unless they are hit first");
				helper.succeed();
			});
		});
	}

	// ------------------------------------------------------------------ where they live

	/** The Kiln, without having to make any of it. */
	private static final class Map_ {
		final KilnGenerator ground;
		final ServerLevel level;
		final Map<Long, NoiseColumn> columns = new HashMap<>();

		Map_(GameTestHelper helper) {
			level = helper.getLevel().getServer().getLevel(Kiln.LEVEL);
			ground = (KilnGenerator) level.getChunkSource().getGenerator();
		}

		BlockState at(BlockPos pos) {
			if (pos.getY() < 0 || pos.getY() >= 172) {
				return Blocks.AIR.defaultBlockState();
			}
			return columns.computeIfAbsent(BlockPos.asLong(pos.getX(), 0, pos.getZ()), key -> ground.getBaseColumn(pos.getX(), pos.getZ(), level, level.getChunkSource().randomState())).getBlock(pos.getY());
		}

		boolean open(BlockPos pos) {
			BlockState state = at(pos);
			return state.getFluidState().isEmpty() && !state.is(Blocks.FIRE) && state.getCollisionShape(EmptyBlockGetter.INSTANCE, pos).isEmpty() || climbs(pos);
		}

		boolean climbs(BlockPos pos) {
			return at(pos).getBlock() instanceof LadderBlock;
		}

		boolean stand(BlockPos pos) {
			return open(pos) && open(pos.above()) && (climbs(pos) || climbs(pos.below()) || !open(pos.below()) && at(pos.below()).getFluidState().isEmpty());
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

	/** Every sort of place has to be somewhere near, and somebody has to be able to get to whatever is in the chest. */
	@GameTest(structure = ARENA, maxTicks = 400)
	public void everyPlaceCanBeLookedRound(GameTestHelper helper) {
		Map_ map = new Map_(helper);
		Map<KilnPlace.Kind, Integer> how = new EnumMap<>(KilnPlace.Kind.class);
		for (KilnPlace place : map.ground.around(0, 0, 900).stream().sorted(Comparator.comparingDouble(p -> Math.hypot(p.x(), p.z()))).toList()) {
			int n = how.merge(place.kind(), 1, Integer::sum);
			if (n > 2) {
				continue;
			}
			BlockPos front = null;
			for (int v = 12; v > 6 && front == null; v--) {
				for (int u = 0; u < 4 && front == null; u++) {
					BlockPos at = BlockPos.containing(place.spot(u, 0, v));
					front = map.stand(at) ? at : map.stand(at.above()) ? at.above() : null;
				}
			}
			check(helper, front != null, "there should be somewhere to stand in front of " + place);
			Vec3 middle = new Vec3(place.x(), place.floor(), place.z());
			Set<BlockPos> been = map.walk(front, new AABB(middle, middle).inflate(KilnPlace.WIDE + 2, 34, KilnPlace.WIDE + 2), 20000, null);
			int chests = 0;
			for (int u = -13; u <= 13; u++) {
				for (int v = -13; v <= 13; v++) {
					for (int up = -20; up <= 30; up++) {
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
			for (KilnPlace.Spot spot : place.kind().folk) {
				BlockPos at = BlockPos.containing(place.spot(spot.u(), spot.up(), spot.v()));
				boolean fits = map.open(at) && map.open(at.above());
				check(helper, fits, "somebody would be stuck in the wall in " + place + " at " + spot);
			}
		}
		System.out.println("[kiln] within 900: " + how);
		check(helper, how.size() == KilnPlace.Kind.values().length, "there should be some of everything within 900 blocks, and there is " + how);
		helper.succeed();
	}

	/** However much there is in the way, it still has to be possible to get there on foot. */
	@GameTest(structure = ARENA, maxTicks = 400)
	public void theForgeCanStillBeWalkedTo(GameTestHelper helper) {
		Map_ map = new Map_(helper);
		BlockPos from = BlockPos.containing(KilnForge.ARRIVAL);
		for (int i = 0; i < 4 && !map.stand(from); i++) {
			from = from.above();
		}
		check(helper, map.stand(from), "there should be somewhere to arrive");
		BlockPos site = KilnForge.site();
		Set<BlockPos> been = map.walk(from, new AABB(-700, 20, -700, 700, 160, 700), 420000, site);
		double nearest = been.stream().mapToDouble(b -> Math.hypot(b.getX() - site.getX(), b.getZ() - site.getZ())).min().orElse(9999);
		check(helper, nearest < 30, "nobody could walk to the Forge: they got within " + nearest + " having been to " + been.size());
		helper.succeed();
	}

	/** The ones who belong somewhere turn up there when somebody does, and only once. */
	@GameTest(structure = ARENA)
	public void theyAllHaveAnEgg(GameTestHelper helper) {
		for (EntityType<? extends Mob> type : List.of(MagusEntities.CINDER_ACOLYTE, MagusEntities.CINDER_WARDEN, MagusEntities.CINDERWRIGHT)) {
			check(helper, MagusItems.EGGS.stream().anyMatch(egg -> egg.getDescriptionId().contains(EntityType.getKey(type).getPath())), "there is no egg for " + type);
		}
		helper.succeed();
	}
}
