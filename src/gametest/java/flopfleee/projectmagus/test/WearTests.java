package flopfleee.projectmagus.test;

import com.google.gson.JsonParser;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.Menace;
import flopfleee.projectmagus.gear.Gear;
import flopfleee.projectmagus.gear.Knacks;
import flopfleee.projectmagus.gear.Made;
import flopfleee.projectmagus.gear.Piece;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.item.AmbergrisItem;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.item.Meal;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import java.io.InputStreamReader;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Things to wear, things to eat, and how hard everything hits. */
public class WearTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean good, String why) {
		helper.assertTrue(good, Component.literal(why));
	}

	private static ItemStack made(Wear wear, int level) {
		ItemStack stack = new ItemStack(MagusItems.WEAR.get(wear));
		stack.set(Made.TYPE, new Made(wear.piece, level, 100));
		return stack;
	}

	private static void wear(ServerPlayer who, Wear... all) {
		for (Wear wear : all) {
			who.setItemSlot(wear.piece.slot, made(wear, 0));
		}
	}

	/** A decent set from the Forge, that somebody has put a bit of work into. */
	private static void kilnsteel(ServerPlayer who) {
		for (Piece piece : Piece.ALL) {
			ItemStack stack = new ItemStack(MagusItems.KILNSTEEL.get(piece));
			stack.set(Made.TYPE, new Made(piece, 2, 80));
			who.setItemSlot(piece.slot, stack);
		}
	}

	private static Mob put(GameTestHelper helper, EntityType<? extends Mob> type, double x, double z) {
		Mob mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		Vec3 at = helper.absoluteVec(new Vec3(x, 1, z));
		mob.snapTo(at.x, at.y, at.z, 0, 0);
		mob.setNoAi(true);
		mob.setPersistenceRequired();
		helper.getLevel().addFreshEntity(mob);
		return mob;
	}

	/** What one blow takes off somebody. */
	private static float blow(LivingEntity by, LivingEntity victim, String type, float amount) {
		victim.setInvulnerableTime(0);
		victim.setHealth(victim.getMaxHealth());
		SpellEngine.renew(victim);
		float before = victim.getHealth();
		SpellEngine.strike(by, victim, by, type, amount, Vec3.ZERO);
		float took = before - victim.getHealth();
		victim.setHealth(victim.getMaxHealth());
		return took;
	}

	@GameTest(structure = ARENA)
	public void everyPieceIsFinished(GameTestHelper helper) throws Exception {
		var loader = WearTests.class.getClassLoader();
		String assets = "assets/projectmagus/";
		var lang = JsonParser.parseReader(new InputStreamReader(loader.getResourceAsStream(assets + "lang/en_us.json"))).getAsJsonObject();
		for (Wear wear : Wear.ALL) {
			for (String key : new String[] {"item.projectmagus." + wear.id(), "wear.projectmagus." + wear.id()}) {
				check(helper, lang.has(key), "no words for " + key);
			}
			check(helper, loader.getResource(assets + "textures/item/" + wear.id() + ".png") != null && loader.getResource(assets + "items/" + wear.id() + ".json") != null, "no picture of " + wear.id());
			if (wear.piece != Piece.GAUNTLET) {
				check(helper, loader.getResource(assets + "equipment/" + wear.look() + ".json") != null && loader.getResource(assets + "textures/entity/equipment/humanoid/" + wear.look() + ".png") != null, "nothing to see on somebody wearing " + wear.id());
			}
		}
		for (Suit suit : Suit.values()) {
			check(helper, suit.pieces().size() == 4 && lang.has("suit.projectmagus." + suit.id() + ".two") && lang.has("suit.projectmagus." + suit.id() + ".four"), suit + " is missing something");
		}
		for (Meal meal : Meal.ALL) {
			check(helper, lang.has("item.projectmagus.meal_" + meal.id()) && lang.has("meal.projectmagus." + meal.id()) && lang.has("effect.projectmagus.meal_" + meal.id()), "no words for " + meal);
			check(helper, loader.getResource(assets + "textures/item/meal_" + meal.id() + ".png") != null && loader.getResource(assets + "textures/mob_effect/meal_" + meal.id() + ".png") != null, "no picture of " + meal);
		}
		// And everything can be got hold of somewhere.
		var tables = helper.getLevel().getServer().reloadableRegistries();
		String all = "";
		for (String chest : new String[] {"camp", "village", "shrine", "wyrm", "mine", "watchtower", "gloam_camp", "gloam_village", "gloam_shrine", "gloam_stones", "gloam_ruin", "gloam_hollow", "gloam_nest", "crossing_road", "crossing_far", "crossing_market", "crossing_court", "hour_hall", "hour_battle", "hour_vault"}) {
			check(helper, tables.getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, flopfleee.projectmagus.ProjectMagus.id("chests/" + chest))) != net.minecraft.world.level.storage.loot.LootTable.EMPTY, chest + " won't load");
			all += new String(loader.getResourceAsStream("data/projectmagus/loot_table/chests/" + chest + ".json").readAllBytes());
		}
		for (Wear wear : Wear.ALL) {
			check(helper, all.contains("projectmagus:" + wear.id() + "\"") || wear == Wear.FURNACE_PLATE || wear == Wear.VAYLES_VEIL, wear + " can't be found anywhere");
		}
		var recipes = helper.getLevel().getServer().getRecipeManager().getRecipes();
		for (String name : new String[] {"mana_flask", "moonlit_flask", "mending_flask", "deep_mending_flask", "meal_tea", "meal_cake", "meal_soup", "meal_potato", "smoke_bomb", "ember_oil", "star_flare", "meal_venison_from_smelting", "meal_venison_from_campfire_cooking", "meal_starmeat_from_smoking"}) {
			check(helper, recipes.stream().anyMatch(r -> r.id().identifier().equals(flopfleee.projectmagus.ProjectMagus.id(name))), "no recipe for " + name);
		}
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void bossesAreWorthBeingAfraidOf(GameTestHelper helper) {
		ServerPlayer bare = MockPlayers.survival(helper, new Vec3(6.5, 1, 6.5)), dressed = MockPlayers.survival(helper, new Vec3(14.5, 1, 6.5));
		kilnsteel(dressed);
		Object[][] blows = {
				{MagusEntities.KIND_VAYLE, "vayle_leap", 11F, 0.4F}, {MagusEntities.KIND_VAYLE, "vayle_knife", 9F, 0.3F}, {MagusEntities.KIND_VAYLE, "vayle_hands", 6F, 0.18F},
				{MagusEntities.FIRST_TRY, "first_charge", 12F, 0.4F}, {MagusEntities.FIRST_TRY, "first_sweep", 9F, 0.28F}, {MagusEntities.MICHAEL, "sword_of_michael", 11F, 0.4F}, {MagusEntities.MICHAEL, "verdict", 16F, 0.5F},
				{MagusEntities.ARCH_DUKE, "dukes_sword", 11F, 0.36F}, {MagusEntities.NOCTHAROTH, "the_eye_opens", 12F, 0.4F}, {MagusEntities.HUNTSMAN, "hunt_spear", 10F, 0.38F}, {MagusEntities.DUSK_HOUND, "dusk_bite", 5F, 0.15F}, {MagusEntities.CINDER_WARDEN, "cinder_hammer", 8F, 0.25F}};
		helper.runAfterDelay(12, () -> {
			dressed.doTick(); // or the game hasn't noticed that they have anything on
			check(helper, dressed.getArmorValue() == 13, "kilnsteel should be worth 13 armour, is " + dressed.getArmorValue());
			StringBuilder all = new StringBuilder();
			for (Object[] each : blows) {
				Mob boss = ((EntityType<? extends Mob>) each[0]).create(helper.getLevel(), EntitySpawnReason.COMMAND);
				boss.snapTo(bare.position().add(3, 0, 0));
				float without = blow(boss, bare, (String) each[1], (float) each[2]), with = blow(boss, dressed, (String) each[1], (float) each[2]);
				all.append(String.format("%s %s: %.1f bare, %.1f in kilnsteel%n", boss.getType().toShortString(), each[1], without, with));
				check(helper, with < without, each[1] + " should hurt less in armour");
				check(helper, with >= 20 * (float) each[3], each[1] + " only took " + with + " off somebody in kilnsteel");
				check(helper, with < 12, each[1] + " took " + with + " in one go, which nobody can play against");
			}
			System.out.println("BLOWS\n" + all);
			check(helper, Menace.blow(bare, 10, "strike") == 10, "people don't get any of that");
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 60)
	public void twoPiecesAndThenFour(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(6.5, 1, 6.5)), other = MockPlayers.survival(helper, new Vec3(6.5, 1, 10.5));
		Mob cow = put(helper, net.minecraft.world.entity.EntityTypes.IRON_GOLEM, 9.5, 6.5), next = put(helper, net.minecraft.world.entity.EntityTypes.IRON_GOLEM, 9.5, 8.5);
		wear(player, Wear.CINDER_HOOD, Wear.CINDER_ROBE);
		float[] plain = new float[2];
		helper.runAfterDelay(8, () -> {
			plain[0] = Gear.might(player, cow);
			plain[1] = Gear.might(player, other);
			cow.igniteForSeconds(20);
			other.igniteForSeconds(20);
			check(helper, Math.abs(Gear.might(player, cow) - plain[0] - 0.15F) < 0.001F, "two pieces should be good for 15% on anything burning");
			check(helper, Math.abs(Gear.might(player, other) - plain[1] - 0.15F * Gear.AGAINST_PEOPLE) < 0.001F, "and a quarter of that on a person, got " + (Gear.might(player, other) - plain[1]));
			wear(player, Wear.CINDER_TROUSERS, Wear.CINDER_WRAPS);
		});
		helper.runAfterDelay(16, () -> {
			check(helper, Knacks.count(player, Suit.CINDERKIN) == 4, "that's all four");
			cow.setHealth(1);
			float before = next.getHealth();
			SpellEngine.strike(player, cow, player, "strike", 5, Vec3.ZERO);
			check(helper, cow.isDeadOrDying() && next.getHealth() < before && next.isOnFire(), "something that dies on fire should go off");
			SpellEngine.state(player).inArena = true;
		});
		helper.runAfterDelay(24, () -> {
			next.igniteForSeconds(20);
			check(helper, Gear.might(player, next) == 1, "and none of it counts in 2D");
			SpellEngine.state(player).inArena = false;
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA)
	public void theFirstHitFromHiding(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(6.5, 1, 6.5));
		Mob golem = put(helper, net.minecraft.world.entity.EntityTypes.IRON_GOLEM, 9.5, 6.5);
		wear(player, Wear.HUSH_HOOD, Wear.HUSH_SOLES);
		helper.runAfterDelay(8, () -> {
			player.tickCount = 2000;
			float first = blow(player, golem, "strike", 10);
			player.tickCount++;
			float second = blow(player, golem, "strike", 10);
			check(helper, first > second * 1.4F, "the first should do far more: " + first + " and then " + second);
			check(helper, Knacks.seen(player) == 0.5F && player.getVisibilityPercent(helper.getLevel(), golem) < 0.6, "and the hood should keep them out of sight");
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 60)
	public void oddsAndEnds(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(6.5, 1, 6.5));
		Mob golem = put(helper, net.minecraft.world.entity.EntityTypes.IRON_GOLEM, 9.5, 6.5);
		wear(player, Wear.HOLLOW_CROWN, Wear.FURNACE_PLATE, Wear.ASHWALKERS, Wear.MOONLIT_GAUNTLET);
		helper.runAfterDelay(12, () -> {
			check(helper, player.getMaxHealth() == 16, "the crown should cost two hearts, has " + player.getMaxHealth());
			check(helper, Math.abs(Knacks.price(player) - 0.75F) < 0.001F, "and take a quarter off every spell");
			check(helper, Knacks.strides(player), "the boots should hold on lava");
			check(helper, !player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().hotFloor(), 3), "and not mind a hot floor");
			float before = golem.getHealth();
			for (int i = 0; i < 4; i++) {
				golem.setInvulnerableTime(0);
				SpellEngine.strike(player, golem, player, "strike", 1, Vec3.ZERO);
			}
			check(helper, before - golem.getHealth() > 8, "the fourth should bring the moon down, only did " + (before - golem.getHealth()));
			before = golem.getHealth();
			float ward = Gear.soak(player, golem, 1);
			player.setHealth(6);
			player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(golem), 2);
			check(helper, golem.getHealth() < before && golem.isOnFire(), "the furnace should have blown");
			check(helper, Gear.soak(player, golem, 1) < ward - 0.25F, "and be keeping them safe");
			wear(player, Wear.WYRMBONE_HELM);
		});
		helper.runAfterDelay(20, () -> {
			CasterState state = SpellEngine.state(player);
			check(helper, player.getMaxHealth() == 20, "and give them back when it comes off");
			state.mana = 10;
			Knacks.blocked(player);
			check(helper, state.mana == 22, "a good block should be worth 12 mana, has " + state.mana);
			Knacks.blocked(player);
			check(helper, state.mana == 22, "but not twice for the same one");
			helper.succeed();
		});
	}

	@GameTest(structure = ARENA, maxTicks = 300)
	public void shadowsCanBeJumpedOff(GameTestHelper helper) {
		Vec3 up = helper.absoluteVec(new Vec3(6.5, 4, 6.5));
		// A roof, and then a lamp under it.
		for (int x = 2; x < 12; x++) {
			for (int z = 2; z < 12; z++) {
				helper.setBlock(x, 9, z, Blocks.STONE);
				for (int y = 1; y < 9; y++) {
					if (x == 2 || x == 11 || z == 2 || z == 11) {
						helper.setBlock(x, y, z, Blocks.STONE);
					}
				}
			}
		}
		helper.runAfterDelay(20, () -> {
			check(helper, Knacks.shadow(helper.getLevel(), up) != null, "it is dark in there");
			helper.setBlock(6, 1, 7, Blocks.GLOWSTONE);
		});
		helper.runAfterDelay(25, () -> helper.succeedWhen(() -> {
			check(helper, Knacks.shadow(helper.getLevel(), up) == null, "and now it isn't");
		}));
	}

	@GameTest(structure = ARENA)
	public void ambergrisMakesThingsBetter(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(6.5, 1, 6.5));
		SimpleContainer bag = new SimpleContainer(new ItemStack(MagusItems.WEAR.get(Wear.HUNT_HELM)));
		WearItem.found(bag.getItem(0), helper.getLevel().getRandom());
		float was = Made.of(bag.getItem(0)).quality();
		check(helper, was >= 50 && was <= 100, "it should have been looked at, is " + was);
		ItemStack lump = new ItemStack(MagusItems.STAR_AMBERGRIS, 20);
		Slot slot = new Slot(bag, 0, 0, 0);
		int spent = 0;
		for (int i = 0; i < 7; i++) {
			check(helper, lump.getItem().overrideStackedOnOther(lump, slot, ClickAction.SECONDARY, player), "a right-click should do it");
			spent += i < 5 ? AmbergrisItem.cost(i) : 0;
			check(helper, Made.of(bag.getItem(0)).level() == Math.min(5, i + 1) && lump.getCount() == 20 - spent, "level " + Made.of(bag.getItem(0)).level() + " with " + lump.getCount() + " left");
		}
		check(helper, Made.of(bag.getItem(0)).quality() == was, "and it's still the same one");
		helper.succeed();
	}

	@GameTest(structure = ARENA)
	public void oneDinnerAtATimeAndOneFlask(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(6.5, 1, 6.5));
		CasterState state = SpellEngine.state(player);
		helper.runAfterDelay(4, () -> {
			for (Meal meal : Meal.ALL) {
				new ItemStack(MagusItems.MEALS.get(meal)).finishUsingItem(helper.getLevel(), player);
				int on = 0;
				for (Meal other : Meal.ALL) {
					on += player.hasEffect(other.effect) ? 1 : 0;
				}
				check(helper, on == 1 && Meal.has(player, meal), "after " + meal + " there were " + on);
				check(helper, player.getAttributeValue(Attributes.MAX_HEALTH) == (meal == Meal.VENISON ? 24 : 20), meal + " left them with " + player.getMaxHealth());
			}
			state.mana = 10;
			ItemStack flask = new ItemStack(MagusItems.MANA_FLASK, 3);
			flask.finishUsingItem(helper.getLevel(), player);
			check(helper, state.mana == 50, "forty more, has " + state.mana);
			check(helper, player.getInventory().countItem(net.minecraft.world.item.Items.GLASS_BOTTLE) == 1, "and the bottle back");
			check(helper, player.getCooldowns().isOnCooldown(new ItemStack(MagusItems.DEEP_MENDING_FLASK)), "they should all have to wait");
			Mob golem = put(helper, net.minecraft.world.entity.EntityTypes.IRON_GOLEM, 9.5, 6.5);
			golem.setTarget(player);
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.SMOKE_BOMB, 2));
			player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
			check(helper, golem.getTarget() == null && player.hasEffect(MobEffects.INVISIBILITY) && player.getMainHandItem().getCount() == 1, "there should be nobody there");
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.EMBER_OIL));
			player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
			SpellEngine.strike(player, golem, player, "strike", 2, Vec3.ZERO);
			check(helper, Meal.oiled(player) && golem.isOnFire(), "and then there should be somebody on fire");
			player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.STAR_FLARE));
			check(helper, !player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND).consumesAction() && player.getMainHandItem().getCount() == 1, "nothing to see it here");
			helper.succeed();
		});
	}
}
