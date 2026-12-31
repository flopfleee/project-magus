package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.PropEntity;
import flopfleee.projectmagus.item.BottledSpellItem;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.SpellEngine;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;

/** Spells that use something up: they won't work without it, they take it, they do their job, and they can be answered. */
public class ObjectTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** A player who knows everything and owns nothing, and somebody to try it on. */
	private static final class Scene {
		final GameTestHelper helper;
		final ServerPlayer player;
		final Mannequin foe;

		Scene(GameTestHelper helper, double distance) {
			this.helper = helper;
			player = MockPlayers.survival(helper, new Vec3(5.5, 1, 10.5));
			Spellbook book = Spellbook.of(player);
			for (Spell spell : Spell.LEARNABLE) {
				book = book.learn(spell);
			}
			Spellbook.set(player, book);
			foe = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(5.5 + distance, 1, 10.5)), 90, "bone_warden", Component.literal("Morwen"));
			foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
			foe.setHealth(200);
			for (LivingEntity[] pair : new LivingEntity[][] {{player, foe}, {foe, player}}) {
				SpellEngine.state(pair[0]).forcedTarget = pair[1];
				SpellEngine.state(pair[0]).onlyHarms = pair[1];
				SpellEngine.state(pair[0]).mana = 200;
			}
		}

		CasterState mine() {
			return SpellEngine.state(player);
		}

		Scene give(ItemStack stack) {
			player.getInventory().add(stack);
			return this;
		}

		int has(Item item) {
			return player.getInventory().countItem(item);
		}

		boolean cast(Spell spell) {
			return SpellEngine.tryCast(player, spell, Vec3.ZERO);
		}

		boolean foeCasts(Spell spell) {
			SpellEngine.state(foe).clearCooldowns();
			return SpellEngine.tryCast(foe, spell, Vec3.ZERO);
		}

		PropEntity left(Spell spell) {
			return helper.getEntities(MagusEntities.PROP).stream().filter(e -> e.spell() == spell && e.isLive()).findFirst().orElse(null);
		}

		void at(int tick, Runnable action) {
			helper.runAtTickTime(tick, action);
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				try {
					checks.run();
				} finally {
					helper.getLevel().getServer().getPlayerList().remove(player);
					foe.discard();
				}
				helper.succeed();
			});
		}
	}

	@GameTest(maxTicks = 40, structure = ARENA, skyAccess = true)
	public void nothingWorksEmptyHanded(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.at(2, () -> {
			for (Spell spell : new Spell[] {Spell.FIRE_EATER, Spell.SALT_CIRCLE, Spell.BOTTLED_SPELL, Spell.TRUE_NAME, Spell.LAST_CANDLE, Spell.WINGS_OF_WAX, Spell.BAD_PENNY, Spell.SPILT_INK}) {
				float mana = s.mine().mana;
				check(helper, !s.cast(spell), spell + " worked with nothing");
				check(helper, s.mine().mana == mana && s.mine().cooldowns[spell.ordinal()] == 0, spell + " cost something anyway");
			}
			s.give(new ItemStack(Items.FEATHER, 9));
			check(helper, !s.cast(Spell.WINGS_OF_WAX), "feathers alone shouldn't be enough");
		});
		s.end(6, () -> {
		});
	}

	@GameTest(maxTicks = 160, structure = ARENA, skyAccess = true)
	public void fireEaterCutsThroughEverything(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		s.player.setXRot(9); // stand-in players float a block up, and nothing helps them aim this
		helper.setBlock(new BlockPos(5, 1, 12), Blocks.CAMPFIRE);
		for (int y = 1; y < 5; y++) {
			for (int z = 7; z < 14; z++) {
				helper.setBlock(new BlockPos(9, y, z), Blocks.OBSIDIAN);
			}
		}
		s.at(2, () -> check(helper, s.cast(Spell.FIRE_EATER), "there is a fire right there"));
		s.at(4, () -> check(helper, !helper.getBlockState(new BlockPos(5, 1, 12)).getValue(CampfireBlock.LIT), "the campfire should have gone out"));
		s.at(38, () -> {
			check(helper, s.foe.getHealth() == 200, "it shouldn't have gone off yet");
			s.foeCasts(Spell.OSSUARY_WALL);
		});
		s.at(70, () -> check(helper, helper.getBlockState(new BlockPos(9, 2, 10)).isAir(), "there should be a hole in the obsidian"));
		s.end(120, () -> check(helper, s.foe.getHealth() < 192, "it should go through obsidian and an Ossuary Wall, but they have " + s.foe.getHealth()));
	}

	@GameTest(maxTicks = 160, structure = ARENA, skyAccess = true)
	public void fireEaterCanBeInterrupted(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		s.player.setXRot(9); // stand-in players float a block up, and nothing helps them aim this
		helper.setBlock(new BlockPos(5, 1, 12), Blocks.CAMPFIRE);
		s.at(2, () -> s.cast(Spell.FIRE_EATER));
		s.at(30, () -> check(helper, s.foeCasts(Spell.COUNTERSPELL), "the answer should be available"));
		s.end(100, () -> check(helper, s.foe.getHealth() == 200, "nothing should have come out"));
	}

	@GameTest(maxTicks = 160, structure = ARENA, skyAccess = true)
	public void youCanStepOutOfTheBeam(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		s.player.setXRot(9); // stand-in players float a block up, and nothing helps them aim this
		helper.setBlock(new BlockPos(5, 1, 12), Blocks.CAMPFIRE);
		s.at(2, () -> s.cast(Spell.FIRE_EATER));
		s.at(41, () -> s.foe.setPos(s.foe.position().add(0, 0, 5)));
		s.end(110, () -> check(helper, s.foe.getHealth() == 200, "it should have gone past"));
	}

	@GameTest(maxTicks = 140, structure = ARENA, skyAccess = true)
	public void saltKeepsSpellsOutUntilSomebodyTreadsOnIt(GameTestHelper helper) {
		Scene s = new Scene(helper, 8);
		s.give(new ItemStack(Items.SUGAR, 5));
		s.at(2, () -> check(helper, s.cast(Spell.SALT_CIRCLE), "should cast"));
		s.at(20, () -> {
			check(helper, s.has(Items.SUGAR) == 1, "should use four sugar");
			s.foeCasts(Spell.SUNSPEAR);
		});
		s.at(60, () -> {
			check(helper, s.player.getHealth() == 20, "the salt should have held");
			check(helper, s.left(Spell.SALT_CIRCLE) != null, "and still be there");
			s.foe.setPos(s.player.position().add(1.5, 0, 0));
		});
		s.at(66, () -> check(helper, s.left(Spell.SALT_CIRCLE) == null, "a footprint should break it"));
		s.end(70, () -> {
		});
	}

	@GameTest(maxTicks = 100, structure = ARENA, skyAccess = true)
	public void monstersCannotCrossSalt(GameTestHelper helper) {
		Scene s = new Scene(helper, 12);
		s.mine().onlyHarms = null;
		s.give(new ItemStack(Items.SUGAR, 4));
		s.at(2, () -> s.cast(Spell.SALT_CIRCLE));
		s.at(12, () -> helper.spawn(EntityTypes.HUSK, new BlockPos(9, 1, 10)).setTarget(s.player));
		s.end(80, () -> check(helper, s.player.getHealth() == 20 && s.left(Spell.SALT_CIRCLE) != null, "the husk should be kept out"));
	}

	@GameTest(maxTicks = 160, structure = ARENA, skyAccess = true)
	public void aBottleCatchesASpellAndGivesItBack(GameTestHelper helper) {
		Scene s = new Scene(helper, 8);
		s.give(new ItemStack(Items.GLASS_BOTTLE));
		s.at(2, () -> s.foeCasts(Spell.SUNSPEAR));
		s.at(11, () -> check(helper, s.cast(Spell.BOTTLED_SPELL), "should cast"));
		s.at(40, () -> {
			check(helper, s.player.getHealth() == 20, "it should have gone in the bottle");
			check(helper, s.has(MagusItems.BOTTLED_SPELL) == 1 && s.has(Items.GLASS_BOTTLE) == 0, "there should be a full bottle");
			ItemStack bottle = ItemStack.EMPTY;
			for (int i = 0; i < s.player.getInventory().getContainerSize(); i++) {
				if (BottledSpellItem.caught(s.player.getInventory().getItem(i)) == Spell.SUNSPEAR) {
					bottle = s.player.getInventory().getItem(i);
				}
			}
			check(helper, !bottle.isEmpty(), "with a Sunspear in it");
			float mana = s.mine().mana;
			s.player.setShiftKeyDown(true);
			check(helper, s.cast(Spell.BOTTLED_SPELL), "crouching and casting should let it out");
			s.player.setShiftKeyDown(false);
			check(helper, s.mine().casting == Spell.SUNSPEAR && s.mine().mana == mana, "for nothing");
		});
		s.end(90, () -> check(helper, s.foe.getHealth() < 200 && s.has(MagusItems.BOTTLED_SPELL) == 0, "it should hit them and be used up"));
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void aNameTagHoldsAndARealNameHoldsLonger(GameTestHelper helper) {
		Scene s = new Scene(helper, 8);
		ItemStack tag = new ItemStack(Items.NAME_TAG);
		tag.set(DataComponents.CUSTOM_NAME, Component.literal("morwen"));
		s.give(new ItemStack(Items.NAME_TAG)).give(tag);
		s.at(2, () -> check(helper, s.cast(Spell.TRUE_NAME), "should cast"));
		s.at(22, () -> {
			CasterState theirs = SpellEngine.state(s.foe);
			check(helper, theirs.rooted > 38, "a real name should hold for longer, not " + theirs.rooted);
			check(helper, s.has(Items.NAME_TAG) == 2, "and the tag is kept");
			check(helper, !s.foeCasts(Spell.SUNSPEAR), "they can't attack from their knees");
			check(helper, s.foeCasts(Spell.MIRROR_WARD), "but they can defend themselves");
		});
		s.end(80, () -> check(helper, SpellEngine.state(s.foe).rooted == 0, "it wears off"));
	}

	@GameTest(maxTicks = 80, structure = ARENA, skyAccess = true)
	public void aMirrorReadsTheNameBack(GameTestHelper helper) {
		Scene s = new Scene(helper, 8);
		s.give(new ItemStack(Items.NAME_TAG));
		s.at(2, () -> s.cast(Spell.TRUE_NAME));
		s.at(16, () -> s.foeCasts(Spell.MIRROR_WARD));
		s.end(25, () -> check(helper, s.mine().rooted > 0 && SpellEngine.state(s.foe).rooted == 0 && s.has(Items.NAME_TAG) == 0, "the speaker should be the one kneeling"));
	}

	@GameTest(maxTicks = 140, structure = ARENA, skyAccess = true)
	public void theCandleBurnsInsteadOfYou(GameTestHelper helper) {
		Scene s = new Scene(helper, 11);
		s.give(new ItemStack(Items.CANDLE, 2));
		s.player.setYRot(-50);
		s.at(2, () -> check(helper, s.cast(Spell.LAST_CANDLE), "should cast"));
		s.at(20, () -> s.foeCasts(Spell.SUNSPEAR));
		s.at(55, () -> {
			PropEntity candle = s.left(Spell.LAST_CANDLE);
			check(helper, s.player.getHealth() == 20, "it should have burnt instead");
			check(helper, candle != null && candle.power() < PropEntity.WAX, "and be shorter for it");
			s.foe.setPos(candle.position().add(0.6, 0, 0));
		});
		s.end(60, () -> check(helper, s.left(Spell.LAST_CANDLE) == null && s.mine().stagger > 0, "putting it out should hurt"));
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void waxWingsMelt(GameTestHelper helper) {
		Scene s = new Scene(helper, 8);
		s.give(new ItemStack(Items.FEATHER, 2)).give(new ItemStack(Items.HONEYCOMB));
		s.at(2, () -> check(helper, s.cast(Spell.WINGS_OF_WAX), "should cast"));
		s.at(12, () -> {
			check(helper, s.has(Items.FEATHER) == 0 && s.has(Items.HONEYCOMB) == 0, "should use them up");
			check(helper, s.left(Spell.WINGS_OF_WAX) != null, "should have wings");
			s.player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 3);
		});
		s.end(18, () -> check(helper, s.left(Spell.WINGS_OF_WAX) == null && s.mine().featherFall == 0, "a hit should melt them and leave nothing to break the fall"));
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void aBadPennyFindsYouOffTheWall(GameTestHelper helper) {
		Scene s = new Scene(helper, 7);
		for (int x = 5; x < 14; x++) {
			for (int y = 1; y < 5; y++) {
				helper.setBlock(new BlockPos(x, y, 5), Blocks.STONE);
			}
		}
		s.give(new ItemStack(Items.GOLD_NUGGET));
		s.at(2, () -> {
			s.player.setYRot(-140); // at the wall, nowhere near them
			check(helper, s.cast(Spell.BAD_PENNY), "should cast");
		});
		s.end(40, () -> check(helper, s.foe.getHealth() < 200 && s.has(Items.GOLD_NUGGET) == 0, "it should bounce into them, but they have " + s.foe.getHealth()));
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void aBadPennyAlwaysTurnsUp(GameTestHelper helper) {
		Scene s = new Scene(helper, 7);
		s.give(new ItemStack(Items.GOLD_NUGGET));
		s.at(2, () -> {
			s.player.setXRot(-85);
			s.cast(Spell.BAD_PENNY);
		});
		s.end(90, () -> check(helper, s.has(Items.GOLD_NUGGET) == 1, "a miss should come back"));
	}

	@GameTest(maxTicks = 60, structure = ARENA, skyAccess = true)
	public void inkBlinds(GameTestHelper helper) {
		Scene s = new Scene(helper, 4);
		s.give(new ItemStack(Items.GLOW_INK_SAC));
		s.at(2, () -> check(helper, s.cast(Spell.SPILT_INK), "should cast"));
		s.end(14, () -> check(helper, s.foe.hasEffect(MobEffects.BLINDNESS) && s.foe.hasEffect(MobEffects.GLOWING) && s.has(Items.GLOW_INK_SAC) == 0, "should be blind and lit up"));
	}
}
