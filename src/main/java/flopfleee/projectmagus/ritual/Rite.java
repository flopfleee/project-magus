package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Pact;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.Spellbook;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What can be asked for in a circle of blood, and what has to be given for it. */
public enum Rite {
	BLOOD(Pact.BLOOD, 10, 6),
	HOLLOW_HEART(Pact.HOLLOW_HEART, 0, 6),
	SECOND_SHADOW(Pact.SECOND_SHADOW, 0, 6),
	BORROWED_NAME(Pact.BORROWED_NAME, 0, 6),
	OPEN_EYE(Pact.OPEN_EYE, 8, 6),
	/** Nothing but the shards. */
	TITHE(null, 8, 5),
	/** The way out. */
	CLEANSING(null, 20, 0);

	public static final Rite[] ALL = values();

	public final Pact pact;
	public final int levels;
	/** How many hell shards are left in the circle afterwards. */
	public final int shards;

	Rite(Pact pact, int levels, int shards) {
		this.pact = pact;
		this.levels = levels;
		this.shards = shards;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return pact != null ? pact.title() : Component.translatable("rite.projectmagus." + id());
	}

	/** The item it wants besides any levels, or null. */
	private Item item() {
		return switch (this) {
			case HOLLOW_HEART -> Items.TOTEM_OF_UNDYING;
			case OPEN_EYE -> Items.ENDER_EYE;
			case CLEANSING -> Items.GOLDEN_APPLE;
			default -> null;
		};
	}

	/** What it takes, in words, for this player. */
	public Component price(Player player) {
		if (this == BORROWED_NAME) {
			Spell given = given(player);
			return Component.translatable("rite.projectmagus.borrowed_name.price", given == null ? "?" : given.title());
		}
		return Component.translatable("rite.projectmagus." + id() + ".price");
	}

	/** The spell a borrowed name is paid for with: whatever is in their first slot. */
	private static Spell given(Player player) {
		Spell spell = Spellbook.of(player).inSlot(0);
		return spell == null || spell.isDark() ? null : spell;
	}

	/** Whether it is any use to them: not a promise they have made already, and nothing to cleanse if they are clean. */
	public boolean open(Player player) {
		Damnation now = Damnation.of(player);
		return pact != null ? !now.swore(pact) && now.pacts().size() < Pact.MOST : this != CLEANSING || now.touched();
	}

	public boolean affordable(Player player) {
		if (player.hasInfiniteMaterials()) {
			return this != BORROWED_NAME || given(player) != null;
		}
		return player.experienceLevel >= levels && (item() == null || player.getInventory().countItem(item()) > 0)
				&& (this != SECOND_SHADOW || player.getOffhandItem().isEnchanted())
				&& (this != BORROWED_NAME || given(player) != null);
	}

	void take(Player player) {
		if (this == BORROWED_NAME) {
			Spellbook.set(player, Spellbook.of(player).forget(given(player)));
		}
		if (player.hasInfiniteMaterials()) {
			return;
		}
		player.giveExperienceLevels(-levels);
		if (item() != null) {
			player.getInventory().clearOrCountMatchingItems(stack -> stack.is(item()), false, 1, player.inventoryMenu.getCraftSlots());
		}
		if (this == SECOND_SHADOW) {
			player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
		}
	}
}
