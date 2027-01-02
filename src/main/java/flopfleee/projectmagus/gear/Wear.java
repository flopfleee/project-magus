package flopfleee.projectmagus.gear;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/**
 * Everything to wear that somebody else made first, and where it has been since. Each does one thing that nothing else does,
 * which is in {@link Knacks}.
 */
public enum Wear {
	// Off the Cinderkin, who set fire to people for a living.
	CINDER_HOOD(Piece.HELMET, Suit.CINDERKIN, 2, 0.01F, 0, 15, 0, 0),
	CINDER_ROBE(Piece.CHESTPLATE, Suit.CINDERKIN, 4, 0.04F, 0.01F, 10, 0, 0),
	CINDER_TROUSERS(Piece.LEGGINGS, Suit.CINDERKIN, 3, 0.01F, 0, 5, 0.03F, 0),
	CINDER_WRAPS(Piece.BOOTS, Suit.CINDERKIN, 2, 0, 0, 5, 0.03F, 0),
	// Off the Wild Hunt, if you can catch it.
	HUNT_HELM(Piece.HELMET, Suit.WILD_HUNT, 3, 0.03F, 0.02F, 0, 0, 0),
	HUNT_CUIRASS(Piece.CHESTPLATE, Suit.WILD_HUNT, 6, 0.04F, 0.04F, 0, 0, 0.05F),
	HUNT_GREAVES(Piece.LEGGINGS, Suit.WILD_HUNT, 5, 0.01F, 0.03F, 0, 0, 0.05F),
	HUNT_SPURS(Piece.BOOTS, Suit.WILD_HUNT, 2, 0.03F, 0.01F, 0, 0, 0.05F),
	// Made by the Hushed, for not being there in.
	HUSH_HOOD(Piece.HELMET, Suit.HUSHED, 2, 0.02F, 0.01F, 10, 0, 0),
	HUSH_JERKIN(Piece.CHESTPLATE, Suit.HUSHED, 5, 0.03F, 0.02F, 0, 0.02F, 0),
	HUSH_TROUSERS(Piece.LEGGINGS, Suit.HUSHED, 4, 0.01F, 0.01F, 0, 0.03F, 0),
	HUSH_SOLES(Piece.BOOTS, Suit.HUSHED, 2, 0.01F, 0, 5, 0.03F, 0),
	// For people who are always on the way to somewhere.
	WAYFARER_HAT(Piece.HELMET, Suit.WAYFARER, 3, 0.03F, 0.01F, 10, 0, 0),
	WAYFARER_COAT(Piece.CHESTPLATE, Suit.WAYFARER, 6, 0.04F, 0.03F, 0, 0.02F, 0),
	WAYFARER_TROUSERS(Piece.LEGGINGS, Suit.WAYFARER, 5, 0.02F, 0.02F, 0, 0.03F, 0),
	WAYFARER_BOOTS(Piece.BOOTS, Suit.WAYFARER, 3, 0.02F, 0.01F, 0, 0.03F, 0.05F),
	// For people who have been told to wait here.
	HOURGUARD_HELM(Piece.HELMET, Suit.HOURGUARD, 4, 0.02F, 0.04F, 0, 0, 0.05F),
	HOURGUARD_CUIRASS(Piece.CHESTPLATE, Suit.HOURGUARD, 9, 0.02F, 0.05F, 0, 0, 0.08F),
	HOURGUARD_GREAVES(Piece.LEGGINGS, Suit.HOURGUARD, 7, 0.02F, 0.04F, 0, 0, 0.06F),
	HOURGUARD_SABATONS(Piece.BOOTS, Suit.HOURGUARD, 4, 0.02F, 0.03F, 10, 0, 0.05F),
	// And the ones that there is only one sort of.
	WYRMBONE_HELM(Piece.HELMET, null, 3, 0, 0.05F, 0, 0, 0.1F),
	HOLLOW_CROWN(Piece.HELMET, null, 1, 0.03F, 0, 40, 0.03F, 0),
	VAYLES_VEIL(Piece.HELMET, null, 2, 0.02F, 0.02F, 20, 0.03F, 0),
	FURNACE_PLATE(Piece.CHESTPLATE, null, 7, 0.03F, 0.06F, 0, 0, 0.05F),
	STARHIDE_MANTLE(Piece.CHESTPLATE, null, 5, 0.04F, 0.03F, 25, 0, 0),
	ASHWALKERS(Piece.BOOTS, null, 2, 0, 0.03F, 0, 0.02F, 0),
	SHADOWSTEPS(Piece.BOOTS, null, 2, 0.02F, 0, 10, 0.04F, 0),
	MOONLIT_GAUNTLET(Piece.GAUNTLET, null, 0, 0.06F, 0, 10, 0, 0),
	TALLY_HAT(Piece.HELMET, null, 3, 0.05F, 0.02F, 0, 0.02F, 0),
	SEVEN_LEAGUE_BOOTS(Piece.BOOTS, null, 3, 0, 0.02F, 0, 0.05F, 0),
	SLEIGHT_GLOVE(Piece.GAUNTLET, null, 0, 0.04F, 0, 15, 0.04F, 0),
	/** It isn't a new one. */
	SECOND_HAND(Piece.GAUNTLET, null, 0, 0.05F, 0, 0, 0.05F, 0),
	COLOSSUS_CROWN(Piece.HELMET, null, 5, 0.03F, 0.04F, 0, 0, 0.1F);

	public static final Wear[] ALL = values();
	public final Piece piece;
	/** Null if it goes with anything. */
	public final Suit suit;
	public final int armour;
	final float power, ward, mana, haste, poise;

	Wear(Piece piece, Suit suit, int armour, float power, float ward, float mana, float haste, float poise) {
		this.piece = piece;
		this.suit = suit;
		this.armour = armour;
		this.power = power;
		this.ward = ward;
		this.mana = mana;
		this.haste = haste;
		this.poise = poise;
	}

	public static Wear of(ItemStack stack) {
		return stack.getItem() instanceof WearItem item ? item.wear : null;
	}

	/** What it looks like on somebody, which every piece of a suit shares. */
	public String look() {
		return suit == null ? id() : suit.id();
	}

	public Rarity rarity() {
		return this == VAYLES_VEIL || this == FURNACE_PLATE || this == STARHIDE_MANTLE ? Rarity.EPIC : Rarity.RARE;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component does() {
		return Component.translatable("wear.projectmagus." + id());
	}

	Gear.Stats stats(float worth) {
		return new Gear.Stats(power * worth, ward * worth, mana * worth, haste * worth, poise * worth, 0);
	}
}
