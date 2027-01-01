package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.MythicEntity;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.ritual.MagusBlocks;
import flopfleee.projectmagus.ritual.Offerings;
import flopfleee.projectmagus.ritual.PlinthBlockEntity;
import flopfleee.projectmagus.ritual.RitualEntity;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Mythic spells: they need their relic, they do what they say, they can be answered, and the ritual makes them. */
public class MythicTests {
	private static final String ARENA = "projectmagus-test:arena";
	private static final BlockPos ALTAR = new BlockPos(10, 1, 10);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static final class Bout {
		final GameTestHelper helper;
		final Mannequin a;
		final Mannequin b;
		final Vec3 startB;

		Bout(GameTestHelper helper, Spell relic, double distance) {
			this.helper = helper;
			Vec3 startA = helper.absoluteVec(new Vec3(5.5, 1, 10.5));
			startB = helper.absoluteVec(new Vec3(5.5 + distance, 1, 10.5));
			a = DuelManager.spawnMage(helper.getLevel(), startA, -90, "storm_caller", Component.literal("A"));
			b = DuelManager.spawnMage(helper.getLevel(), startB, 90, "bone_warden", Component.literal("B"));
			SpellEngine.state(a).forcedTarget = b;
			SpellEngine.state(b).forcedTarget = a;
			// These reach a long way past the edges of the test, into other people's.
			SpellEngine.state(a).onlyHarms = b;
			SpellEngine.state(b).onlyHarms = a;
			if (relic != null) {
				a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.RELICS.get(relic)));
			}
		}

		/** Gives them enough health to live through it. */
		Bout sturdy() {
			b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
			b.setHealth(1000);
			return this;
		}

		CasterState state(Mannequin mage) {
			return SpellEngine.state(mage);
		}

		Bout at(int tick, Runnable action) {
			if (tick <= 0) {
				action.run();
			} else {
				helper.runAtTickTime(tick, action);
			}
			return this;
		}

		Bout cast(Mannequin mage, int tick, Spell spell) {
			return at(tick, () -> SpellEngine.tryCast(mage, spell, new Vec3(0, 0, 1)));
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				checks.run();
				a.discard();
				b.discard();
				helper.succeed();
			});
		}

		void safe(Mannequin mage) {
			check(helper, mage.getHealth() == 20, mage.getName().getString() + " should be unhurt, but health was " + mage.getHealth());
		}
	}

	// ---------------------------------------------------------------- relics

	@GameTest(maxTicks = 40, structure = ARENA)
	public void bareHandsBurn(GameTestHelper helper) {
		Bout t = new Bout(helper, null, 8);
		t.at(1, () -> check(helper, !SpellEngine.tryCast(t.a, Spell.WORLDSPLITTER, Vec3.ZERO), "should not cast"));
		t.end(5, () -> check(helper, t.a.getHealth() < 20 && helper.getEntities(MagusEntities.MYTHIC).isEmpty(), "should hurt and do nothing else"));
	}

	@GameTest(maxTicks = 80, structure = ARENA)
	public void lettingGoHalfWayBurns(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.WORLDSPLITTER, 8);
		t.cast(t.a, 0, Spell.WORLDSPLITTER);
		t.at(15, () -> t.a.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		t.end(60, () -> {
			check(helper, t.a.getHealth() < 20, "the caster should be burnt");
			t.safe(t.b);
		});
	}

	@GameTest(structure = ARENA)
	public void mythicsCannotBeLearnt(GameTestHelper helper) {
		Spellbook book = Spellbook.EMPTY;
		for (Spell spell : Spell.ALL) {
			book = book.learn(spell);
		}
		check(helper, book.learnt().size() == 58 && !book.knows(Spell.COLOSSUS), "Mythics should never enter the book");
		var recipes = helper.getLevel().getServer().getRecipeManager().getRecipes();
		for (String name : new String[] {"imbuing_altar", "offering_pedestal", "vessel_worldsplitter", "vessel_wild_hunt", "vessel_death_knell", "vessel_colossus", "vessel_standstill", "vessel_heavenfall"}) {
			check(helper, recipes.stream().anyMatch(r -> r.id().identifier().toString().equals("projectmagus:" + name)), "no working recipe for " + name);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40, structure = ARENA)
	public void aPlayerCastsByUsingTheRelic(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(5.5, 1, 10.5));
		Spellbook.set(player, Spellbook.of(player).learn(Spell.BLINK));
		ItemStack relic = new ItemStack(MagusItems.RELICS.get(Spell.DEATH_KNELL));
		player.setItemInHand(InteractionHand.MAIN_HAND, relic);
		helper.runAtTickTime(3, () -> {
			relic.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
			check(helper, SpellEngine.state(player).casting == Spell.DEATH_KNELL, "should be casting");
			check(helper, player.getCooldowns().isOnCooldown(relic), "the relic should show its cooldown");
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the five spells

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void worldsplitterCleaves(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.WORLDSPLITTER, 9);
		t.cast(t.a, 0, Spell.WORLDSPLITTER);
		t.sturdy();
		t.at(32, () -> check(helper, t.b.getHealth() == 1000, "not before it falls"));
		t.end(45, () -> check(helper, t.b.getHealth() < 935, "should be worth a Mythic, but only did " + (1000 - t.b.getHealth())));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void worldsplitterCanBeSidestepped(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.WORLDSPLITTER, 9);
		t.cast(t.a, 0, Spell.WORLDSPLITTER);
		t.at(20, () -> t.b.setPos(t.startB.add(0, 0, 5)));
		t.end(60, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void zenithAegisCatchesTheSword(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.WORLDSPLITTER, 9);
		t.cast(t.a, 0, Spell.WORLDSPLITTER);
		t.cast(t.b, 24, Spell.ZENITH_AEGIS);
		t.end(38, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void theHuntRidesPeopleDown(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.WILD_HUNT, 8);
		t.cast(t.a, 0, Spell.WILD_HUNT);
		t.sturdy();
		t.end(60, () -> check(helper, t.b.getHealth() < 970 && t.b.getX() > t.startB.x + 2, "should be hit and carried, health " + t.b.getHealth() + ", moved " + (t.b.getX() - t.startB.x)));
	}

	@GameTest(maxTicks = 140, skyAccess = true, structure = ARENA)
	public void aWallBreaksTheCharge(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.WILD_HUNT, 9);
		t.cast(t.a, 0, Spell.WILD_HUNT);
		t.cast(t.b, 22, Spell.OSSUARY_WALL);
		t.end(70, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void theThirdTollRemembers(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.DEATH_KNELL, 6);
		t.sturdy();
		float[] health = new float[3];
		t.cast(t.a, 0, Spell.DEATH_KNELL);
		t.at(50, () -> health[0] = t.b.getHealth());
		t.at(78, () -> health[1] = t.b.getHealth());
		t.end(115, () -> {
			check(helper, health[0] < 985 && health[1] < health[0], "the first two should hurt a little");
			check(helper, health[1] - t.b.getHealth() > (1000 - health[0]) * 1.5F, "the third should hurt much more: " + health[0] + ", " + health[1] + ", " + t.b.getHealth());
		});
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void everyTollCanBeJumped(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.DEATH_KNELL, 6);
		t.cast(t.a, 0, Spell.DEATH_KNELL);
		for (int toll = 0; toll < 3; toll++) {
			t.at(20 + MythicEntity.FIRST_TOLL + toll * MythicEntity.TOLL_GAP + (int) (6 / MythicEntity.BELL_SPEED) - 5, () -> t.b.setDeltaMovement(0, 0.42, 0));
		}
		t.end(115, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void dawnflareSilencesTheBell(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.DEATH_KNELL, 6);
		t.sturdy();
		float[] health = new float[1];
		t.cast(t.a, 0, Spell.DEATH_KNELL);
		t.cast(t.b, 44, Spell.DAWNFLARE);
		t.at(54, () -> health[0] = t.b.getHealth());
		t.end(120, () -> check(helper, t.b.getHealth() >= health[0], "no more tolls should come, but health went from " + health[0] + " to " + t.b.getHealth()));
	}

	@GameTest(maxTicks = 160, skyAccess = true, structure = ARENA)
	public void aParriedTollIsForgotten(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.DEATH_KNELL, 6);
		t.sturdy();
		float[] health = new float[2];
		int arrives = 20 + MythicEntity.FIRST_TOLL + (int) (6 / MythicEntity.BELL_SPEED);
		t.cast(t.a, 0, Spell.DEATH_KNELL);
		t.at(arrives + 10, () -> health[0] = t.b.getHealth());
		t.cast(t.b, arrives + MythicEntity.TOLL_GAP - 4, Spell.MIRROR_WARD);
		t.at(arrives + MythicEntity.TOLL_GAP + 10, () -> health[1] = t.b.getHealth());
		t.end(arrives + 2 * MythicEntity.TOLL_GAP + 12, () -> {
			check(helper, health[1] >= health[0], "the second should be parried");
			check(helper, health[1] - t.b.getHealth() < (1000 - health[0]) * 1.5F, "the third should have forgotten the first");
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void aParriedFistHurtsTheGiant(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.COLOSSUS, 6);
		t.cast(t.a, 0, Spell.COLOSSUS);
		// It swings by itself, so keep a ward up whenever possible.
		for (int i = 28; i < 90; i++) {
			t.at(i, () -> {
				t.state(t.b).cooldowns[Spell.MIRROR_WARD.ordinal()] = 0;
				SpellEngine.tryCast(t.b, Spell.MIRROR_WARD, new Vec3(0, 0, 1));
			});
		}
		t.end(95, () -> check(helper, helper.getEntities(MagusEntities.MYTHIC).stream().anyMatch(m -> m.spell() == Spell.COLOSSUS && m.power() < MythicEntity.COLOSSUS_HEALTH), "a parried fist should cost it health"));
	}

	@GameTest(maxTicks = 260, skyAccess = true, structure = ARENA)
	public void piecesOfTheSkyLandOnThem(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.HEAVENFALL, 8);
		t.sturdy();
		int[] most = {0};
		boolean[] big = {false};
		t.cast(t.a, 0, Spell.HEAVENFALL);
		t.at(Spell.HEAVENFALL.windup + 20, () -> check(helper, t.b.getHealth() == 1000, "no warning")); // nothing lands without a second's warning
		for (int i = 40; i < 190; i++) {
			t.at(i, () -> {
				var pieces = helper.getLevel().getEntities(MagusEntities.MYTHIC, m -> m.getOwner() == t.a && m.spell() == Spell.HEAVENFALL && m.place() > 0); // they come in at a slant, sometimes from outside the test
				most[0] = Math.max(most[0], pieces.size());
				big[0] |= pieces.stream().anyMatch(m -> m.place() > MythicEntity.PIECE);
			});
		}
		t.end(200, () -> {
			check(helper, most[0] >= 3 && big[0], "they should keep coming, and end with a big one: " + most[0]);
			check(helper, t.b.getHealth() < 900, "a Mythic should be worth more than a few hearts, but only did " + (1000 - t.b.getHealth()));
			t.safe(t.a);
			check(helper, helper.getEntities(MagusEntities.MYTHIC).isEmpty(), "and nothing should be left over");
		});
	}

	@GameTest(maxTicks = 260, skyAccess = true, structure = ARENA)
	public void anAegisTakesTheBigOne(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.HEAVENFALL, 8);
		t.sturdy();
		int lands = Spell.HEAVENFALL.windup + MythicEntity.LAST_PIECE + 50;
		t.cast(t.a, 0, Spell.HEAVENFALL);
		t.at(lands - 14, () -> {
			t.b.setHealth(20);
			t.b.clearFire();
			// The smaller ones will have knocked them about, so stand them under it.
			var last = helper.getLevel().getEntities(MagusEntities.MYTHIC, m -> m.getOwner() == t.a && m.spell() == Spell.HEAVENFALL && m.place() > MythicEntity.PIECE).stream().findFirst().orElseThrow();
			t.b.setPos(last.position());
			t.b.setDeltaMovement(Vec3.ZERO);
		});
		t.cast(t.b, lands - 7, Spell.ZENITH_AEGIS);
		t.end(lands + 12, () -> {
			t.safe(t.b);
			check(helper, t.state(t.b).empowered, "and the Aegis should have drunk it");
		});
	}

	@GameTest(maxTicks = 260, skyAccess = true, structure = ARENA)
	public void aRoofIsWorthStandingUnder(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.HEAVENFALL, 8);
		for (int x = 4; x < 20; x++) {
			for (int z = 2; z < 19; z++) {
				helper.setBlock(new BlockPos(x, 5, z), Blocks.OBSIDIAN);
			}
		}
		// They come down at a slant when the sun is low, so the open side near them needs a wall.
		for (int y = 1; y < 5; y++) {
			for (int z = 2; z < 19; z++) {
				helper.setBlock(new BlockPos(19, y, z), Blocks.OBSIDIAN);
			}
		}
		t.cast(t.a, 0, Spell.HEAVENFALL);
		t.end(200, () -> t.safe(t.b));
	}

	@GameTest(maxTicks = 260, skyAccess = true, structure = ARENA)
	public void aPostIsNotARoof(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.HEAVENFALL, 8);
		t.sturdy();
		int thrown = Spell.HEAVENFALL.windup + MythicEntity.LAST_PIECE;
		t.at(thrown - 4, () -> {
			// Stood right underneath it, wherever they have been knocked to.
			BlockPos over = t.b.blockPosition().atY((int) t.startB.y + 4);
			helper.getLevel().setBlockAndUpdate(over, Blocks.OBSIDIAN.defaultBlockState());
			t.b.setPos(over.getX() + 0.5, t.startB.y, over.getZ() + 0.5);
			t.b.setDeltaMovement(Vec3.ZERO);
			t.b.setNoGravity(true);
		});
		t.cast(t.a, 0, Spell.HEAVENFALL);
		t.end(thrown + 8, () -> {
			var last = helper.getLevel().getEntities(MagusEntities.MYTHIC, m -> m.getOwner() == t.a && m.spell() == Spell.HEAVENFALL && m.place() > MythicEntity.PIECE).stream().findFirst().orElseThrow();
			check(helper, last.getY() < t.startB.y + 2, "the big one should come straight through one block, not stop at " + (last.getY() - t.startB.y));
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA)
	public void noSkyNoHeavenfall(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
		check(helper, MythicEntity.hasHeavens(helper.getLevel()), "there is a sun here");
		check(helper, nether == null || !MythicEntity.hasHeavens(nether), "but not in the Nether");
		helper.succeed();
	}

	@GameTest(maxTicks = 300, skyAccess = true, structure = ARENA)
	public void theColossusFightsAndTakesTheHits(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.COLOSSUS, 6);
		t.sturdy();
		t.cast(t.a, 0, Spell.COLOSSUS);
		t.at(40, () -> SpellEngine.strike(t.b, t.a, t.b, "sunspear", 8, Vec3.ZERO));
		t.at(42, () -> t.a.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(t.b), 8));
		t.at(44, () -> {
			t.safe(t.a);
			check(helper, !SpellEngine.tryCast(t.a, Spell.EMBER_LASH, Vec3.ZERO), "no other attacks while wearing it");
			SpellEngine.strike(t.b, t.a, t.b, "sunspear", 130, Vec3.ZERO);
		});
		t.at(48, () -> SpellEngine.strike(t.b, t.a, t.b, "sunspear", 4, Vec3.ZERO));
		t.end(80, () -> {
			check(helper, t.b.getHealth() < 965, "its fists should land");
			check(helper, t.a.getHealth() < 20, "once broken it protects nobody");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void aPlayersSwingBringsDownAFist(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(5.5, 1, 10.5));
		Spellbook.set(player, Spellbook.of(player).learn(Spell.BLINK));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.RELICS.get(Spell.COLOSSUS)));
		Mannequin foe = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(11.5, 1, 10.5)), 90, "bone_warden", Component.literal("Foe"));
		SpellEngine.state(player).onlyHarms = foe;
		helper.runAtTickTime(3, () -> SpellEngine.tryCast(player, Spell.COLOSSUS, Vec3.ZERO));
		helper.runAtTickTime(45, () -> {
			check(helper, foe.getHealth() == 20, "nothing should happen until they swing");
			player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
		});
		helper.runAtTickTime(62, () -> {
			check(helper, foe.getHealth() < 20, "the fist should land");
			foe.discard();
			helper.getLevel().getServer().getPlayerList().remove(player);
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void timeStopsThenCatchesUp(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.STANDSTILL, 6);
		t.cast(t.a, 0, Spell.STANDSTILL);
		Arrow[] arrow = new Arrow[1];
		Vec3[] seen = new Vec3[2];
		t.at(24, () -> {
			arrow[0] = new Arrow(helper.getLevel(), t.startB.x, t.startB.y + 5, t.startB.z + 3, new ItemStack(Items.ARROW), null);
			arrow[0].setDeltaMovement(-0.4, 0, 0);
			helper.getLevel().addFreshEntity(arrow[0]);
		});
		t.at(32, () -> {
			seen[0] = arrow[0].position();
			seen[1] = t.b.position();
			check(helper, !SpellEngine.tryCast(t.b, Spell.BLINK, Vec3.ZERO), "frozen mages can't do anything");
			SpellEngine.strike(t.a, t.b, t.a, "sunspear", 9, new Vec3(1, 0, 0));
		});
		t.at(60, () -> {
			t.safe(t.b);
			check(helper, t.b.position().distanceTo(seen[1]) < 0.05, "should not have moved, but went " + t.b.position().subtract(seen[1]));
			check(helper, arrow[0].position().distanceTo(seen[0]) < 0.3, "arrows should hang in the air");
		});
		t.end(145, () -> {
			check(helper, t.b.getHealth() < 14 || !t.b.isAlive(), "it should all land at once, but health was " + t.b.getHealth());
			check(helper, SpellEngine.tryCast(t.b, Spell.BLINK, Vec3.ZERO) || t.state(t.b).stagger > 0 || !t.b.isAlive(), "and they are free again");
		});
	}

	@GameTest(maxTicks = 100, skyAccess = true, structure = ARENA)
	public void aWardKeepsYourMoment(GameTestHelper helper) {
		Bout t = new Bout(helper, Spell.STANDSTILL, 6);
		t.cast(t.a, 0, Spell.STANDSTILL);
		t.cast(t.b, 19, Spell.MIRROR_WARD);
		t.end(45, () -> check(helper, SpellEngine.tryCast(t.b, Spell.BLINK, Vec3.ZERO), "should still be able to move"));
	}

	// ---------------------------------------------------------------- the ritual

	private static PlinthBlockEntity stone(GameTestHelper helper, BlockPos pos) {
		return helper.getBlockEntity(pos, PlinthBlockEntity.class);
	}

	private static ServerPlayer prepare(GameTestHelper helper, Spell spell) {
		helper.setBlock(ALTAR, MagusBlocks.ALTAR);
		stone(helper, ALTAR).put(new ItemStack(MagusItems.VESSELS.get(spell)));
		for (int i = 0; i < 4; i++) {
			BlockPos at = RitualEntity.pedestal(ALTAR, i);
			helper.setBlock(at, MagusBlocks.PEDESTAL);
			stone(helper, at).put(new ItemStack(Offerings.of(spell).get(3 - i))); // any order will do
		}
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(5.5, 1, 10.5));
		Spellbook.set(player, Spellbook.of(player).learn(Spell.MIRROR_WARD));
		player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.GRIMOIRE));
		return player;
	}

	private static void begin(GameTestHelper helper, ServerPlayer player) {
		BlockPos altar = helper.absolutePos(ALTAR);
		player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(altar), Direction.UP, altar, false));
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
		helper.succeed();
	}

	@GameTest(maxTicks = 400, skyAccess = true, structure = ARENA)
	public void aRitualMakesARelic(GameTestHelper helper) {
		ServerPlayer player = prepare(helper, Spell.COLOSSUS);
		helper.runAtTickTime(2, () -> begin(helper, player));
		for (int lash : RitualEntity.LASHES) {
			helper.runAtTickTime(2 + lash + RitualEntity.LASH_TELL - 4, () -> SpellEngine.tryCast(player, Spell.MIRROR_WARD, Vec3.ZERO));
		}
		helper.runAtTickTime(350, () -> {
			check(helper, player.getHealth() == 20, "every lash was parried, but health was " + player.getHealth());
			check(helper, stone(helper, ALTAR).item().is(MagusItems.RELICS.get(Spell.COLOSSUS)), "the altar should hold the relic, not " + stone(helper, ALTAR).item());
			for (int i = 0; i < 4; i++) {
				check(helper, stone(helper, RitualEntity.pedestal(ALTAR, i)).item().isEmpty(), "offerings should be used up");
			}
			check(helper, SpellEngine.state(player).mana < 20, "it should take nearly all their mana, but left " + SpellEngine.state(player).mana);
			leave(helper, player);
		});
	}

	@GameTest(maxTicks = 400, skyAccess = true, structure = ARENA)
	public void nobodyResistingBreaksIt(GameTestHelper helper) {
		ServerPlayer player = prepare(helper, Spell.WILD_HUNT);
		helper.runAtTickTime(2, () -> begin(helper, player));
		helper.runAtTickTime(200, () -> {
			check(helper, player.getHealth() < 20, "unanswered lashes hurt");
			player.setHealth(20);
			Vec3 back = helper.absoluteVec(new Vec3(5.5, 1, 10.5));
			player.teleportTo(back.x, back.y, back.z);
		});
		helper.runAtTickTime(290, () -> {
			check(helper, stone(helper, ALTAR).item().is(MagusItems.VESSELS.get(Spell.WILD_HUNT)), "the vessel should survive empty");
			leave(helper, player);
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void breakingAPedestalEndsIt(GameTestHelper helper) {
		ServerPlayer player = prepare(helper, Spell.STANDSTILL);
		helper.runAtTickTime(2, () -> begin(helper, player));
		helper.runAtTickTime(80, () -> {
			check(helper, stone(helper, RitualEntity.pedestal(ALTAR, 0)).item().isEmpty() && !stone(helper, RitualEntity.pedestal(ALTAR, 1)).item().isEmpty(), "one offering should be gone by now");
			helper.setBlock(RitualEntity.pedestal(ALTAR, 2), Blocks.AIR);
		});
		helper.runAtTickTime(90, () -> {
			check(helper, helper.getEntities(MagusEntities.RITUAL).stream().noneMatch(r -> r.stage() == RitualEntity.RUNNING), "should have broken");
			check(helper, !stone(helper, RitualEntity.pedestal(ALTAR, 1)).item().isEmpty(), "what it hadn't taken yet is kept");
			leave(helper, player);
		});
	}

	@GameTest(maxTicks = 60, structure = ARENA)
	public void itNeedsEveryOffering(GameTestHelper helper) {
		ServerPlayer player = prepare(helper, Spell.DEATH_KNELL);
		stone(helper, RitualEntity.pedestal(ALTAR, 1)).put(new ItemStack(Items.DIRT));
		helper.runAtTickTime(2, () -> begin(helper, player));
		helper.runAtTickTime(10, () -> {
			check(helper, helper.getEntities(MagusEntities.RITUAL).isEmpty(), "dirt is not a totem");
			leave(helper, player);
		});
	}

	@GameTest(maxTicks = 60, structure = ARENA)
	public void stonesTakeAndGiveBack(GameTestHelper helper) {
		helper.setBlock(ALTAR, MagusBlocks.PEDESTAL);
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(8.5, 1, 10.5));
		helper.runAtTickTime(2, () -> {
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CLOCK, 2));
			begin(helper, player);
			check(helper, stone(helper, ALTAR).item().is(Items.CLOCK) && player.getMainHandItem().getCount() == 1, "should take exactly one");
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			begin(helper, player);
			check(helper, stone(helper, ALTAR).item().isEmpty() && player.getInventory().contains(new ItemStack(Items.CLOCK)), "and give it back");
			leave(helper, player);
		});
	}
}
