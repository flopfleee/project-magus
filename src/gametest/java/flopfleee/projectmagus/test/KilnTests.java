package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.KilnBeast;
import flopfleee.projectmagus.entity.KilnMob;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.gear.Gear;
import flopfleee.projectmagus.gear.Made;
import flopfleee.projectmagus.gear.Piece;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.kiln.KilnForge;
import flopfleee.projectmagus.kiln.KilnGenerator;
import flopfleee.projectmagus.kiln.KilnPlace;
import flopfleee.projectmagus.kiln.StationBlock;
import flopfleee.projectmagus.kiln.StationBlock.Kind;
import flopfleee.projectmagus.kiln.StationBlockEntity;
import flopfleee.projectmagus.kiln.Volcano;
import flopfleee.projectmagus.kiln.Volcanoes;
import flopfleee.projectmagus.kiln.Work;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.ritual.MagusBlocks;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The Kiln, the Forge in the middle of it, and everything that comes out of it. */
public class KilnTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	/** A smithy of somebody's own, and the smith. */
	private static final class Smithy {
		final GameTestHelper helper;
		final ServerPlayer smith;
		final Map<Kind, StationBlockEntity> at = new EnumMap<>(Kind.class);

		Smithy(GameTestHelper helper) {
			this.helper = helper;
			smith = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
			int i = 0;
			for (Kind kind : Kind.ALL) {
				if (kind == Kind.DOOR) {
					continue;
				}
				BlockPos pos = new BlockPos(3 + 2 * i++, 1, 5);
				helper.setBlock(pos, MagusBlocks.STATIONS.get(kind));
				at.put(kind, (StationBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos)));
			}
		}

		void hold(Item item, int count) {
			smith.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, count));
		}

		ItemStack held() {
			return smith.getMainHandItem();
		}

		/** Walks up to something, looks at a place on top of it, and uses it. */
		void use(Kind kind, double x, double y, double z) {
			BlockPos pos = at.get(kind).getBlockPos();
			smith.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2);
			Vec3 to = Vec3.atBottomCenterOf(pos).add(x, y, z);
			smith.lookAt(EntityAnchorArgument.Anchor.EYES, to);
			BlockState state = helper.getLevel().getBlockState(pos);
			state.useItemOn(held(), helper.getLevel(), smith, InteractionHand.MAIN_HAND, new BlockHitResult(to, Direction.UP, pos, false));
		}

		void use(Kind kind) {
			use(kind, 0, 0.8, 0);
		}

		void strike() {
			StationBlockEntity anvil = at.get(Kind.ANVIL);
			smith.getCooldowns().removeCooldown(smith.getCooldowns().getCooldownGroup(held()));
			float x = anvil.spotX, z = anvil.spotZ;
			use(Kind.ANVIL, x, StationBlockEntity.FACE + anvil.work.tall(), z);
			check(helper, smith.pick(smith.blockInteractionRange(), 1, false) instanceof BlockHitResult hit && hit.getBlockPos().equals(anvil.getBlockPos()), "they should be able to click on it at all, at " + x + ", " + z);
		}

		/** Another moment of holding the button down. */
		void keep(int ticks) {
			held().getItem().onUseTick(helper.getLevel(), smith, held(), 72000 - ticks);
		}

		Work work() {
			return Work.of(held());
		}

		ItemStack find(Item item) {
			for (int i = 0; i < smith.getInventory().getContainerSize(); i++) {
				if (smith.getInventory().getItem(i).is(item)) {
					return smith.getInventory().getItem(i);
				}
			}
			return ItemStack.EMPTY;
		}
	}

	@GameTest(structure = ARENA, maxTicks = 2400)
	public void oreBecomesAHelmetByHand(GameTestHelper helper) {
		Smithy s = new Smithy(helper);
		StationBlockEntity crucible = s.at.get(Kind.CRUCIBLE), mould = s.at.get(Kind.MOULD), anvil = s.at.get(Kind.ANVIL);
		int[] stage = {0}, since = {0};
		s.hold(MagusItems.RAW_KILNSTEEL, 5);
		s.use(Kind.CRUCIBLE);
		check(helper, crucible.metal == 5 && s.held().isEmpty(), "the metal should go in");
		s.hold(MagusItems.EVEREMBER, 1);
		s.use(Kind.CRUCIBLE);
		check(helper, crucible.fuel > 0, "the coals should be lit");
		s.smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		helper.onEachTick(() -> {
			since[0]++;
			switch (stage[0]) {
				case 0 -> {
					if (crucible.heat < 1540 && since[0] % 20 == 0) {
						s.use(Kind.BELLOWS);
					}
					if (crucible.melted >= 1 && crucible.heat >= Work.POUR_LOW && crucible.heat <= Work.POUR_HIGH) {
						s.hold(MagusItems.CASTING_SAND, 1);
						s.use(Kind.MOULD);
						check(helper, mould.packed && mould.piece == Piece.HELMET, "there should be sand in the mould");
						s.smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
						stage[0] = 1;
						since[0] = 0;
					}
				}
				case 1 -> {
					// The button repeats every four ticks for as long as it is down.
					if (mould.fill < 90 && mould.setting == 0) {
						if (since[0] % 4 == 0) {
							s.use(Kind.WHEEL);
						}
					} else if (mould.ready()) {
						check(helper, mould.fill >= StationBlockEntity.BRIM_LOW && mould.fill <= StationBlockEntity.BRIM_HIGH, "letting go at ninety should fill it nicely, got " + mould.fill);
						check(helper, crucible.metal == 0 && crucible.tilt == 0, "the pot should be empty, and back up");
						s.hold(MagusItems.TONGS, 1);
						s.use(Kind.MOULD);
						check(helper, s.work() != null && s.work().piece() == Piece.HELMET, "a rough helmet should come out of the sand");
						s.use(Kind.ANVIL);
						check(helper, anvil.work != null && s.work() == null, "it should be on the anvil");
						s.hold(MagusItems.SMITHS_HAMMER, 1);
						stage[0] = 2;
						since[0] = 0;
					}
				}
				case 2 -> {
					if (since[0] % 10 == 0) {
						s.strike();
						check(helper, anvil.last > 0.95F, "aiming at the spot should count as hitting it, got " + anvil.last);
						if (anvil.work.shaped()) {
							s.hold(MagusItems.TONGS, 1);
							s.use(Kind.ANVIL);
							stage[0] = 3;
						}
					}
				}
				case 3 -> {
					if (s.work().heat(helper.getLevel()) < Work.QUENCH_HIGH) {
						s.use(Kind.TROUGH);
						ItemStack done = s.find(MagusItems.KILNSTEEL.get(Piece.HELMET));
						Made made = Made.of(done);
						System.out.println("[kiln] one helmet took " + helper.getTick() + " ticks");
						check(helper, made != null && made.quality() > 92 && made.level() == 0, "doing all of it properly should make a masterwork, got " + made);
						check(helper, s.work() == null, "the tongs should be empty");
						stage[0] = 4;
						helper.succeed();
					}
				}
				default -> {
				}
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 200)
	public void aMouldHasToBeFilled(GameTestHelper helper) {
		Smithy s = new Smithy(helper);
		StationBlockEntity mould = s.at.get(Kind.MOULD);
		ServerLevel level = helper.getLevel();
		mould.packed = true;
		StationBlockEntity crucible = s.at.get(Kind.CRUCIBLE);
		crucible.metal = 5;
		crucible.melted = 1;
		crucible.heat = 1580;
		helper.onEachTick(() -> {
			if (mould.fill < 45 && mould.packed && helper.getTick() % 4 == 0 && helper.getTick() < 100) {
				s.use(Kind.WHEEL);
			}
		});
		helper.runAfterDelay(160, () -> {
			check(helper, mould.fill == 0 && !mould.packed && mould.setting == 0, "half a helmet is nothing, and the sand is spoilt");
			check(helper, s.find(MagusItems.RAW_KILNSTEEL).getCount() >= 4, "most of the metal should come back, got " + s.smith.getInventory().countItem(MagusItems.RAW_KILNSTEEL));
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 700)
	public void tooMuchIsWorseThanEnough(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		float[] score = new float[2];
		Smithy s = new Smithy(helper);
		StationBlockEntity mould = s.at.get(Kind.MOULD);
		StationBlockEntity crucible = s.at.get(Kind.CRUCIBLE);
		helper.onEachTick(() -> {
			boolean second = helper.getTick() > 250;
			if (mould.packed && mould.setting == 0 && mould.fill < (second ? 105 : 90) && helper.getTick() % 4 == 0) {
				s.use(Kind.WHEEL);
			}
		});
		for (int k = 0; k < 2; k++) {
			int which = k;
			helper.runAfterDelay(1 + 250 * k, () -> {
				mould.packed = true;
				crucible.metal = 8;
				crucible.melted = 1;
				crucible.heat = 1590;
				crucible.fuel = 1000;
			});
			helper.runAfterDelay(240 + 250 * k, () -> {
				check(helper, mould.ready(), "it should have set by now");
				s.hold(MagusItems.TONGS, 1);
				s.use(Kind.MOULD);
				score[which] = s.work().score();
			});
		}
		helper.runAfterDelay(500, () -> {
			check(helper, score[0] > 44 && score[1] < score[0] - 5, "overfilling it should cost something: " + score[0] + " and " + score[1]);
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 200)
	public void thePatternCanBeChangedUntilItIsPoured(GameTestHelper helper) {
		Smithy s = new Smithy(helper);
		StationBlockEntity mould = s.at.get(Kind.MOULD);
		java.util.List<Runnable> steps = new java.util.ArrayList<>();
		for (int i = 1; i <= Piece.ALL.length; i++) {
			int which = i;
			steps.add(() -> {
				s.use(Kind.MOULD);
				check(helper, mould.piece == Piece.ALL[which % Piece.ALL.length], "each use should move it on by one, got " + mould.piece);
				s.use(Kind.MOULD);
				check(helper, mould.piece == Piece.ALL[which % Piece.ALL.length], "but holding the button down shouldn't send it round and round");
			});
		}
		steps.add(() -> {
			s.smith.setShiftKeyDown(true);
			s.use(Kind.MOULD);
			check(helper, mould.piece == Piece.GAUNTLET, "sneaking should go backwards");
			s.smith.setShiftKeyDown(false);
		});
		steps.add(() -> {
			s.hold(MagusItems.CASTING_SAND, 1);
			s.use(Kind.MOULD);
			check(helper, mould.packed && mould.piece == Piece.GAUNTLET, "the sand should go in without changing it");
			s.smith.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		steps.add(() -> {
			s.use(Kind.MOULD);
			check(helper, mould.packed && mould.piece == Piece.HELMET, "it can still be changed once it is packed");
			mould.fill = 50;
		});
		steps.add(() -> {
			s.use(Kind.MOULD);
			check(helper, mould.piece == Piece.HELMET, "but not once there is metal in it");
			helper.succeed();
		});
		for (int i = 0; i < steps.size(); i++) {
			helper.runAfterDelay(1 + 7 * i, steps.get(i));
		}
	}

	@GameTest(structure = ARENA)
	public void coldMetalCannotBeWorked(GameTestHelper helper) {
		Smithy s = new Smithy(helper);
		ServerLevel level = helper.getLevel();
		StationBlockEntity anvil = s.at.get(Kind.ANVIL);
		anvil.work = new Work(Piece.BOOTS, 500, level.getGameTime(), 40, 0, 0, 0, 0);
		s.hold(MagusItems.SMITHS_HAMMER, 1);
		s.strike();
		check(helper, anvil.work.struck() == 0 && anvil.work.score() < 40, "hitting it cold should only do it harm");
		s.hold(MagusItems.TONGS, 1);
		s.use(Kind.ANVIL);
		s.use(Kind.HEARTH);
		float before = s.work().heat(level);
		for (int i = 1; i <= 50; i++) {
			s.keep(i);
		}
		float after = s.work().heat(level);
		check(helper, before < 510 && after > Work.SOFT && after < Work.TOO_HOT, "the hearth should bring it back: " + before + " to " + after);
		s.use(Kind.TROUGH);
		check(helper, s.work() != null, "it can't be quenched until it is the right shape");
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void missingTheSpotIsNotABlow(GameTestHelper helper) {
		Smithy s = new Smithy(helper);
		StationBlockEntity anvil = s.at.get(Kind.ANVIL);
		anvil.work = new Work(Piece.HELMET, 1000, helper.getLevel().getGameTime(), 40, 0, 0, 0, 0);
		anvil.spotX = 0.2F;
		s.hold(MagusItems.SMITHS_HAMMER, 1);
		s.use(Kind.ANVIL, -0.3, StationBlockEntity.FACE + anvil.work.tall(), 0);
		check(helper, anvil.work.struck() == 0, "nowhere near it");
		s.strike();
		check(helper, anvil.work.struck() == 1 && anvil.work.good() > 0.95F, "right on it");
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void theTroughWantsCherryRed(GameTestHelper helper) {
		Smithy s = new Smithy(helper);
		ServerLevel level = helper.getLevel();
		float[] quality = new float[3];
		float[] heats = {1080, 810, 560};
		for (int i = 0; i < 3; i++) {
			s.smith.getInventory().clearContent();
			s.hold(MagusItems.TONGS, 1);
			Work.load(s.held(), new Work(Piece.BOOTS, heats[i], level.getGameTime(), 45, 7, 7, 0, 0), level);
			s.use(Kind.TROUGH);
			quality[i] = Made.of(s.find(MagusItems.KILNSTEEL.get(Piece.BOOTS))).quality();
		}
		check(helper, quality[1] > 99 && quality[0] < 90 && quality[2] < 90, "too hot, right and too cold: " + quality[0] + ", " + quality[1] + ", " + quality[2]);
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void aPieceCanGoBackInTheFire(GameTestHelper helper) {
		Smithy s = new Smithy(helper);
		ServerLevel level = helper.getLevel();
		ItemStack boots = new ItemStack(MagusItems.KILNSTEEL.get(Piece.BOOTS));
		boots.set(Made.TYPE, new Made(Piece.BOOTS, 0, 80));
		s.smith.setItemInHand(InteractionHand.MAIN_HAND, boots);
		s.use(Kind.HEARTH);
		check(helper, !s.held().isEmpty(), "it shouldn't be taken for nothing");
		s.smith.getInventory().setItem(10, new ItemStack(MagusItems.TONGS));
		s.smith.getInventory().setItem(11, new ItemStack(MagusItems.RAW_KILNSTEEL, 5));
		s.smith.getInventory().setItem(12, new ItemStack(MagusItems.EVEREMBER, 3));
		s.use(Kind.HEARTH);
		Work work = Work.of(s.smith.getInventory().getItem(10));
		check(helper, s.held().isEmpty() && work != null && work.level() == 1 && work.piece() == Piece.BOOTS, "it should be in the tongs");
		check(helper, s.smith.getInventory().countItem(MagusItems.RAW_KILNSTEEL) == 3 && s.smith.getInventory().countItem(MagusItems.EVEREMBER) == 2, "and paid for");
		Work ready = new Work(work.piece(), 810, level.getGameTime(), 0, work.blows(), 0.2F * work.blows(), work.level(), work.was());
		s.hold(MagusItems.TONGS, 1);
		Work.load(s.held(), ready, level);
		s.use(Kind.TROUGH);
		Made made = Made.of(s.find(MagusItems.KILNSTEEL.get(Piece.BOOTS)));
		check(helper, made.level() == 1 && made.quality() >= 80, "going back should never make it worse, even done badly: " + made);
		helper.succeed();
	}

	// ------------------------------------------------------------------ wearing it

	private static void wear(LivingEntity who, int level, float quality) {
		for (Piece piece : Piece.ALL) {
			ItemStack stack = new ItemStack(MagusItems.KILNSTEEL.get(piece));
			stack.set(Made.TYPE, new Made(piece, level, quality));
			who.setItemSlot(piece.slot, stack);
		}
	}

	@GameTest(structure = ARENA)
	public void gearCountsForLittleBetweenPeople(GameTestHelper helper) {
		ServerPlayer one = MockPlayers.survival(helper, new Vec3(5.5, 1, 5.5));
		ServerPlayer two = MockPlayers.survival(helper, new Vec3(8.5, 1, 5.5));
		KilnMob mob = helper.spawn(MagusEntities.UNFINISHED, new BlockPos(12, 1, 12));
		mob.setNoAi(true);
		check(helper, Gear.might(one, mob) == 1 && Gear.soak(one, mob, 10) == 10 && Gear.mana(one) == 0, "nothing on, nothing changed");
		wear(one, 5, 100);
		float might = Gear.might(one, mob), soaked = Gear.soak(one, mob, 10);
		check(helper, might > 1.08F && soaked < 8.5F && Gear.mana(one) >= 20, "the best of it should be worth having: " + might + ", " + soaked + ", " + Gear.mana(one));
		float over = Gear.might(one, two), under = Gear.soak(one, two, 10);
		check(helper, over > 1 && over <= 1.15F && over - 1 < (might - 1) * 0.3F && under >= 8.5F && under < 10, "but not over a person: " + over + ", " + under);
		SpellEngine.state(one).inArena = true;
		check(helper, Gear.might(one, two) == 1 && Gear.soak(one, two, 10) == 10 && Gear.mana(one) == 0 && Gear.wait(one) == 1 && Gear.steady(one, 20) == 20, "and not at all in a duel");
		SpellEngine.state(one).inArena = false;
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void armourActuallyTakesSomeOfIt(GameTestHelper helper) {
		ServerPlayer one = MockPlayers.survival(helper, new Vec3(5.5, 1, 5.5));
		ServerPlayer two = MockPlayers.survival(helper, new Vec3(5.5, 1, 15.5));
		KilnMob mob = helper.spawn(MagusEntities.UNFINISHED, new BlockPos(12, 1, 12));
		mob.setNoAi(true);
		wear(one, 5, 100);
		for (ServerPlayer player : new ServerPlayer[]{one, two}) {
			player.setHealth(20);
			SpellEngine.strike(mob, player, mob, "heavy_hand", 9, Vec3.ZERO);
		}
		check(helper, two.getHealth() < 20 && one.getHealth() > two.getHealth() + 1, "the armoured one should have come off better: " + one.getHealth() + " and " + two.getHealth());
		helper.succeed();
	}

	// ------------------------------------------------------------------ what lives there

	@GameTest(structure = ARENA, maxTicks = 300)
	public void aHoundWindsUpBeforeItJumps(GameTestHelper helper) {
		ServerPlayer prey = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		KilnMob hound = helper.spawn(MagusEntities.SLAG_HOUND, new BlockPos(10, 1, 15));
		int[] winding = {0};
		helper.onEachTick(() -> {
			hound.setTarget(prey);
			if (hound.stage() == KilnMob.WINDING) {
				winding[0]++;
				check(helper, prey.getHealth() == prey.getMaxHealth(), "it shouldn't hurt until it has jumped");
			}
			if (prey.getHealth() < prey.getMaxHealth()) {
				check(helper, winding[0] >= 13, "there should have been time to see it coming, got " + winding[0]);
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA)
	public void iceMakesThemBrittleAndFireDoesThemGood(GameTestHelper helper) {
		ServerPlayer mage = MockPlayers.survival(helper, new Vec3(5.5, 1, 5.5));
		KilnMob[] mobs = new KilnMob[3];
		float[] lost = new float[3];
		for (int i = 0; i < 3; i++) {
			mobs[i] = helper.spawn(MagusEntities.UNFINISHED, new BlockPos(10 + 3 * i, 1, 12));
			mobs[i].setNoAi(true);
		}
		SpellEngine.strike(mage, mobs[1], mage, "frost_fangs", 1, Vec3.ZERO);
		check(helper, mobs[1].brittle(), "ice should crack it");
		for (int i = 0; i < 3; i++) {
			mobs[i].setHealth(50);
			mobs[i].setInvulnerableTime(0);
			SpellEngine.strike(mage, mobs[i], mage, i == 2 ? "ember_lash" : "emerald_fist", 8, Vec3.ZERO);
			lost[i] = 50 - mobs[i].getHealth();
		}
		check(helper, lost[1] > lost[0] * 1.4F, "a cracked one should take more: " + lost[1] + " against " + lost[0]);
		check(helper, mobs[2].stoked() && lost[2] < lost[0] * 0.75F, "fire should hardly hurt it, and wind it up: " + lost[2]);
		helper.succeed();
	}

	// ------------------------------------------------------------------ going there

	private static boolean settled(ServerPlayer player) {
		if (player.isChangingDimension()) {
			player.hasChangedDimension();
		}
		if (!player.connection.hasClientLoaded()) {
			player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		}
		return !player.isChangingDimension();
	}

	@GameTest(structure = ARENA, maxTicks = 1200)
	public void aFurnaceOpensAndTheForgeIsThere(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Vec3 from = player.position();
		BlockPos furnace = new BlockPos(10, 1, 12);
		helper.setBlock(furnace, Blocks.BLAST_FURNACE);
		BlockPos pos = helper.absolutePos(furnace);
		Kiln.knock(player, pos, helper.getLevel().getBlockState(pos));
		int[] stage = {0}, since = {0};
		helper.onEachTick(() -> {
			settled(player);
			since[0]++;
			if (stage[0] == 0 && since[0] == 70) {
				check(helper, !Kiln.here(player.level()), "a cold furnace doesn't go anywhere");
				Kiln.knock(player, pos, helper.getLevel().getBlockState(pos).setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT, true));
				stage[0] = 1;
				since[0] = 0;
			} else if (stage[0] == 1 && Kiln.here(player.level())) {
				check(helper, since[0] >= Kiln.OPENING - 1, "it should take a moment to open");
				ServerLevel kiln = player.level();
				check(helper, KilnForge.ARRIVAL.distanceTo(Vec3.atBottomCenterOf(KilnForge.site())) > 400, "the Forge should be a good way off");
				check(helper, player.position().distanceTo(KilnForge.ARRIVAL) < 3 && !Kiln.found(player), "they should come in by the old door");
				KilnGenerator ground = (KilnGenerator) kiln.getChunkSource().getGenerator();
				BlockPos first = KilnGenerator.first();
				KilnPlace station_ = ground.near(first.getX(), first.getZ());
				check(helper, station_ != null && station_.kind() == KilnPlace.Kind.WAYSTATION && Math.hypot(first.getX(), first.getZ()) < 170, "there should always be a waystation near the door");
				boolean map = false;
				for (BlockPos each : BlockPos.betweenClosed(station_.x() - 7, station_.floor(), station_.z() - 7, station_.x() + 7, station_.floor(), station_.z() + 7)) {
					if (kiln.getBlockEntity(each) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
						chest.unpackLootTable(player);
						map |= chest.countItem(MagusItems.SCORCHED_MAP) == 1;
					}
				}
				check(helper, map, "with a map in it");
				for (int bay = 0; bay < KilnForge.SIDES; bay++) {
					for (Kind kind : Kind.ALL) {
						BlockPos at = KilnForge.station(bay, kind);
						check(helper, kiln.getBlockState(at).getBlock() instanceof StationBlock station && station.kind == kind && StationBlock.at(kiln, at) instanceof StationBlockEntity, kind + " should be in bay " + bay);
					}
				}
				BlockPos wall = BlockPos.containing(KilnForge.ARRIVAL).below();
				check(helper, !kiln.getBlockState(wall).isAir(), "there should be something to stand on");
				player.gameMode.destroyBlock(wall);
				check(helper, !kiln.getBlockState(wall).isAir(), "and nobody should be able to dig it up");
				int ore = 0;
				int sand = 0;
				for (int cx = -3; cx < 3; cx++) {
					for (int cz = -3; cz < 3; cz++) {
						var chunk = kiln.getChunk(cx, cz);
						for (BlockPos each : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), 36, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), 110, chunk.getPos().getMaxBlockZ())) {
							BlockState state = chunk.getBlockState(each);
							if (state.is(MagusBlocks.KILNSTEEL_ORE)) {
								ore++;
								check(helper, chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, each.getX() & 15, each.getZ() & 15) > each.getY() + 1, "ore should be underground, but there is some at " + each.toShortString());
							}
							sand += state.is(MagusBlocks.SAND_BED) ? 1 : 0;
						}
					}
				}
				System.out.println("[kiln] in 36 chunks: " + ore + " ore, " + sand + " sand");
				check(helper, ore > 100 && ore < 700 && sand > 20, "there should be enough to make things out of: " + ore + " ore and " + sand + " sand");
				player.setPos(KilnForge.doorstep());
				stage[0] = 2;
				since[0] = 0;
			} else if (stage[0] == 2 && since[0] > 30) {
				check(helper, Kiln.found(player), "walking in should count as finding it");
				Kiln.leave(player);
				stage[0] = 3;
			} else if (stage[0] == 3 && player.level() == helper.getLevel()) {
				check(helper, player.position().distanceTo(from) < 1, "they should be back where they were");
				Kiln.enter(player);
				stage[0] = 4;
			} else if (stage[0] == 4 && Kiln.here(player.level())) {
				check(helper, player.position().distanceTo(KilnForge.doorstep()) < 3, "and next time it should open at the Forge");
				Kiln.leave(player);
				stage[0] = 5;
				helper.getLevel().getServer().getPlayerList().remove(player);
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA)
	public void everyMobHasAnEgg(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(3.5, 1, 3.5));
		int i = 0;
		for (Item egg : MagusItems.EGGS) {
			if (egg instanceof net.minecraft.world.item.SpawnEggItem) {
				BlockPos pos = helper.absolutePos(new BlockPos(2 + 4 * (i % 5), 0, 2 + 3 * (i++ / 5)));
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(egg));
				player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
			}
		}
		var mobs = helper.getEntities(MagusEntities.SLAG_HOUND).size() + helper.getEntities(MagusEntities.UNFINISHED).size() + helper.getEntities(MagusEntities.KILNBACK).size() + helper.getEntities(MagusEntities.ASHLING).size()
				+ helper.getEntities(MagusEntities.CINDER_ACOLYTE).size() + helper.getEntities(MagusEntities.CINDER_WARDEN).size() + helper.getEntities(MagusEntities.CINDERWRIGHT).size()
				+ helper.getEntities(MagusEntities.DUSK_HOUND).size() + helper.getEntities(MagusEntities.HUNTSMAN).size() + helper.getEntities(MagusEntities.NIGHTMARE).size() + helper.getEntities(MagusEntities.DUSK_HART).size() + helper.getEntities(MagusEntities.MOON_MOTH).size() + helper.getEntities(MagusEntities.HUSHED_CUB).size() + helper.getEntities(MagusEntities.HUSHED_STALKER).size() + helper.getEntities(MagusEntities.HUSHED_SEER).size()
				+ helper.getEntities(MagusEntities.SHADOW_WHALE).size()
				+ helper.getEntities(MagusEntities.FOOTPAD).size() + helper.getEntities(MagusEntities.BAILIFF).size() + helper.getEntities(MagusEntities.TOLL_TROLL).size() + helper.getEntities(MagusEntities.PACK_SNAIL).size() + helper.getEntities(MagusEntities.STALLKEEPER).size()
				+ helper.getEntities(MagusEntities.HOURGUARD).size() + helper.getEntities(MagusEntities.HOUR_ARCHER).size() + helper.getEntities(MagusEntities.TOCK).size() + helper.getEntities(MagusEntities.ECHO).size() + helper.getEntities(MagusEntities.PALACE_COLOSSUS).size() + helper.getEntities(MagusEntities.COURTIER).size() + helper.getEntities(MagusEntities.MAYFLY).size();
		helper.getEntities(MagusEntities.SHADOW_WHALE).forEach(net.minecraft.world.entity.Entity::discard);
		check(helper, i >= 4 && mobs == i, "each egg should leave one behind: " + mobs + " of " + i);
		helper.succeed();
	}

	@GameTest(structure = ARENA, maxTicks = 1200)
	public void thingsLiveOutThere(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		Kiln.enter(player);
		int[] since = {0};
		helper.onEachTick(() -> {
			settled(player);
			if (!Kiln.here(player.level())) {
				return;
			}
			since[0]++;
			player.setPos(150.5, 110, 150.5);
			player.level().getChunkSource().move(player);
			int near = player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, player.getBoundingBox().inflate(70), m -> m instanceof KilnMob || m instanceof KilnBeast).size();
			if (near >= 4) {
				System.out.println("[kiln] " + near + " mobs round a creative player after " + since[0] + " ticks");
				Kiln.leave(player);
				helper.getLevel().getServer().getPlayerList().remove(player);
				helper.succeed();
			}
		});
	}

	@GameTest(structure = ARENA)
	public void volcanoesKeepOutOfTheWay(GameTestHelper helper) {
		ServerLevel kiln = helper.getLevel().getServer().getLevel(Kiln.LEVEL);
		KilnGenerator ground = (KilnGenerator) kiln.getChunkSource().getGenerator();
		BlockPos site = KilnForge.site();
		var all = ground.volcanoes(0, 0, 3000);
		Map<Volcano.Size, Integer> sizes = new EnumMap<>(Volcano.Size.class);
		Map<Volcano.State, Integer> states = new EnumMap<>(Volcano.State.class);
		for (Volcano volcano : all) {
			sizes.merge(volcano.size(), 1, Integer::sum);
			states.merge(volcano.state(), 1, Integer::sum);
			int wide = volcano.size().wide;
			check(helper, volcano.from(site.getX(), site.getZ()) > wide + KilnForge.PLATE, volcano + " is on top of the Forge");
			check(helper, volcano.from(0, 0) > wide + KilnForge.GATE_PLATE, volcano + " is on top of the door");
			for (KilnPlace place : ground.around(volcano.x(), volcano.z(), wide)) {
				check(helper, false, place + " is buried in " + volcano);
			}
		}
		System.out.println("[kiln] volcanoes within 3000 blocks: " + sizes + " " + states);
		check(helper, sizes.size() == 4 && sizes.get(Volcano.Size.MOULD) == 1 && states.size() == 3, "there should be some of every kind, and one great one: " + sizes + " " + states);
		helper.succeed();
	}

	@GameTest(structure = ARENA, maxTicks = 1200)
	public void volcanoesGiveFairWarning(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Kiln.enter(player);
		int[] stage = {0}, since = {0};
		Volcano[] volcano = {null};
		Vec3[] stand = {null};
		helper.onEachTick(() -> {
			settled(player);
			if (!Kiln.here(player.level())) {
				return;
			}
			ServerLevel kiln = player.level();
			since[0]++;
			if (stage[0] == 0) {
				KilnGenerator ground = (KilnGenerator) kiln.getChunkSource().getGenerator();
				volcano[0] = ground.volcanoes(0, 0, 3000).stream().filter(v -> v.state() == Volcano.State.ACTIVE).min(java.util.Comparator.comparingDouble(v -> v.from(0, 0))).orElseThrow();
				stand[0] = new Vec3(volcano[0].x() + 0.5, 190, volcano[0].z() + volcano[0].size().wide + 50.5);
				kiln.setBlockAndUpdate(BlockPos.containing(stand[0]).below(), Blocks.BLACKSTONE.defaultBlockState());
				// Whatever landed here the last time that this was run in this world is still here.
				for (BlockPos each : BlockPos.betweenClosed(BlockPos.containing(stand[0]).offset(-4, 0, -4), BlockPos.containing(stand[0]).offset(4, 30, 12))) {
					kiln.setBlockAndUpdate(each, Blocks.AIR.defaultBlockState());
				}
				player.setPos(stand[0]);
				stage[0] = 1;
				since[0] = 0;
			} else if (stage[0] == 1 && since[0] == 20) {
				kiln.getChunkSource().move(player);
				check(helper, Volcanoes.wake(kiln, volcano[0], false), "it should wake up");
				stage[0] = 2;
				since[0] = 0;
			} else if (stage[0] == 2) {
				player.setPos(stand[0]);
				if (Volcanoes.mood(volcano[0]) == Volcanoes.Mood.ERUPTING) {
					check(helper, since[0] >= Volcanoes.WARNING - 30, "it should shake for a good while first, got " + since[0]);
					Volcanoes.settle(kiln, volcano[0]);
					stage[0] = 3;
					since[0] = 0;
				}
			} else if (stage[0] == 3 && since[0] >= 100 && kiln.isPositionEntityTicking(BlockPos.containing(stand[0]))) {
				player.setHealth(20);
				player.clearFire();
				Volcanoes.lob(kiln, stand[0].add(20, 5, 0), stand[0].x, stand[0].z, false, false);
				since[0] = 0;
				stage[0] = 4;
			} else if (stage[0] == 3) {
				kiln.getChunkSource().move(player); // the land can take a moment to turn up when everything else is running
			} else if (stage[0] == 4) {
				player.setPos(stand[0]);
				if (player.getHealth() < 20) {
					check(helper, since[0] >= 45, "there should be time to get out of the way, got " + since[0]);
					player.setHealth(20);
					player.clearFire();
					Volcanoes.lob(kiln, stand[0].add(20, 5, 0), stand[0].x, stand[0].z, false, false);
					for (int i = 0; i < 9; i++) {
						kiln.setBlockAndUpdate(BlockPos.containing(stand[0]).offset(0, -1, i), Blocks.BLACKSTONE.defaultBlockState());
					}
					stage[0] = 5;
					since[0] = 0;
				}
				check(helper, since[0] < 120, "it should have hit somebody who stood there, at " + player.position() + " with the ground at " + kiln.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.getBlockX(), player.getBlockZ()) + ", " + player.getHealth() + ", seen " + kiln.getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(1)).size() + " time " + since[0]);
			} else if (stage[0] == 5) {
				player.setPos(stand[0].add(0, 0, 7));
				if (since[0] > 110) {
					check(helper, player.getHealth() >= 19.9F, "moving should have been enough, but they have " + player.getHealth());
					stage[0] = 6;
					Kiln.leave(player);
					helper.getLevel().getServer().getPlayerList().remove(player);
					helper.succeed();
				}
			}
		});
	}

	@GameTest(structure = ARENA, maxTicks = 1200)
	public void standingAboutOutThereIsCold(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Kiln.enter(player);
		int[] stage = {0}, since = {0};
		float[] was = {0};
		BlockPos[] ledge = {null};
		helper.onEachTick(() -> {
			settled(player);
			since[0]++;
			if (!Kiln.here(player.level())) {
				return;
			}
			if (stage[0] > 0 && stage[0] < 3) {
				player.setPos(Vec3.atBottomCenterOf(ledge[0]));
				player.tickCount++;
			}
			if (stage[0] == 0) {
				ServerLevel kiln = player.level();
				ledge[0] = new BlockPos(-3, 200, 340);
				kiln.setBlock(ledge[0].below(), Blocks.BLACKSTONE.defaultBlockState(), 3);
				player.setPos(Vec3.atBottomCenterOf(ledge[0]));
				was[0] = Kiln.heat(player);
				stage[0] = 1;
				since[0] = 0;
			} else if (stage[0] == 1 && since[0] == 100) {
				check(helper, Kiln.heat(player) < was[0], "they should be getting colder");
				Kiln.warm(player, -100);
				player.setHealth(20);
				stage[0] = 2;
				since[0] = 0;
			} else if (stage[0] == 2 && player.getHealth() < 20) {
				check(helper, player.getTicksFrozen() > 0, "and it should look like it");
				player.setPos(KilnForge.doorstep());
				stage[0] = 3;
				since[0] = 0;
			} else if (stage[0] == 3) {
				player.tickCount++;
				if (Kiln.heat(player) > 20) {
					stage[0] = 4;
					Kiln.leave(player);
					helper.getLevel().getServer().getPlayerList().remove(player);
					helper.succeed();
				}
			}
		});
	}
}
