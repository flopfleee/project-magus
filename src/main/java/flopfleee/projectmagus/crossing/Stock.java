package flopfleee.projectmagus.crossing;

import flopfleee.projectmagus.entity.Stallkeeper.Trade;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.Wear;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.item.Meal;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellTier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** What is on the stalls tonight. It's different tomorrow, which is once every twenty minutes. */
public final class Stock {
	private Stock() {
	}

	private static MerchantOffer sells(Item what, int many, int price, int left) {
		return sells(new ItemStack(what, many), price, left);
	}

	private static MerchantOffer sells(ItemStack what, int price, int left) {
		return new MerchantOffer(new ItemCost(MagusItems.PENNY, price), what, left, 0, 0);
	}

	private static MerchantOffer buys(Item what, int many, int pays) {
		return new MerchantOffer(new ItemCost(what, many), new ItemStack(MagusItems.PENNY, pays), 8, 0, 0);
	}

	private static <T> T pick(List<T> from, RandomSource random) {
		return from.remove(random.nextInt(from.size()));
	}

	public static MerchantOffers of(Trade trade, RandomSource random) {
		MerchantOffers all = new MerchantOffers();
		switch (trade) {
			case COOK -> {
				all.add(sells(MagusItems.MEALS.get(Meal.PIE), 1, 3, 12));
				all.add(sells(MagusItems.MEALS.get(Meal.CHESTNUTS), 2, 3, 12));
				all.add(sells(MagusItems.MEALS.get(Meal.CIDER), 1, 3, 12));
				List<Meal> rest = new ArrayList<>(List.of(Meal.VENISON, Meal.STEAK, Meal.TEA, Meal.CAKE, Meal.SOUP, Meal.POTATO));
				for (int i = 0; i < 2; i++) {
					all.add(sells(MagusItems.MEALS.get(pick(rest, random)), 2, 5, 6));
				}
				all.add(buys(MagusItems.RAW_STARMEAT, 2, 5));
			}
			case ALCHEMIST -> {
				all.add(sells(MagusItems.MANA_FLASK, 2, 3, 12));
				all.add(sells(MagusItems.MENDING_FLASK, 2, 3, 12));
				all.add(sells(MagusItems.MOONLIT_FLASK, 1, 5, 6));
				all.add(sells(MagusItems.DEEP_MENDING_FLASK, 1, 5, 6));
				all.add(sells(MagusItems.EMBER_OIL, 2, 4, 6));
				all.add(sells(MagusItems.SMOKE_BOMB, 3, 4, 6));
				all.add(sells(MagusItems.SALT, 4, 2, 12));
			}
			case CLOTHIER -> {
				List<Wear> coats = new ArrayList<>(Suit.WAYFARER.pieces());
				for (int i = 0; i < 2; i++) {
					all.add(sells(WearItem.of(pick(coats, random), random), 26 + random.nextInt(9), 1));
				}
				List<Wear> others = new ArrayList<>(Suit.HUSHED.pieces());
				others.addAll(Suit.CINDERKIN.pieces());
				all.add(sells(WearItem.of(pick(others, random), random), 20 + random.nextInt(9), 1));
				all.add(buys(MagusItems.MOONFLAX, 8, 2));
				all.add(buys(Items.LEATHER, 6, 2));
			}
			case BOOKSELLER -> {
				all.add(sells(MagusItems.ROAD_PAGE, 1, 6, 3));
				all.add(sells(MagusItems.TORN_PAGE, 1, 6, 3));
				List<Spell> scrolls = new ArrayList<>(MagusItems.SCROLLS.keySet());
				for (int i = 0; i < 3; i++) {
					Spell spell = pick(scrolls, random);
					all.add(sells(MagusItems.SCROLLS.get(spell), 1, spell.tier == SpellTier.COMMON ? 10 : spell.tier == SpellTier.RARE ? 18 : spell.tier == SpellTier.EPIC ? 30 : 44, 1));
				}
				all.add(buys(Items.BOOK, 4, 2));
			}
			case CARTOGRAPHER -> {
				all.add(sells(MagusItems.POCKET_DOOR, 1, 5, 6));
				all.add(sells(MagusItems.HIDE_MAP, 1, 6, 2));
				all.add(sells(MagusItems.SCORCHED_MAP, 1, 6, 2));
				all.add(sells(Items.ENDER_PEARL, 2, 5, 4));
				all.add(buys(Items.COMPASS, 1, 3));
			}
			case CURIOS -> {
				// The one that he won't say where he got.
				all.add(sells(MagusItems.BLANK_CARD, 1, 12, 1));
				List<Arm> arms = new ArrayList<>(List.of(Arm.SWORDSTICK, Arm.MARKED_DECK));
				all.add(sells(MagusItems.ARMS.get(pick(arms, random)), 1, 32, 1));
				all.add(sells(WearItem.of(List.of(Wear.TALLY_HAT, Wear.SLEIGHT_GLOVE, Wear.SEVEN_LEAGUE_BOOTS).get(random.nextInt(3)), random), 40, 1));
				Essence essence = Essence.values()[random.nextInt(4)];
				all.add(sells(MagusItems.ESSENCES.get(essence), 2, 8, 3));
				all.add(sells(MagusItems.RAW_KILNSTEEL, 4, 6, 4));
			}
			case EXCHANGE -> {
				all.add(buys(Items.GOLD_INGOT, 1, 1));
				all.add(buys(Items.EMERALD, 1, 2));
				all.add(buys(Items.DIAMOND, 1, 5));
				all.add(buys(MagusItems.EVEREMBER, 4, 2));
				all.add(buys(MagusItems.ESSENCES.get(Essence.HOUND), 1, 2));
				all.add(buys(MagusItems.ESSENCES.get(Essence.MARE), 1, 4));
				all.add(sells(Items.GOLD_INGOT, 1, 2, 12));
			}
			default -> {
			}
		}
		return all;
	}
}
