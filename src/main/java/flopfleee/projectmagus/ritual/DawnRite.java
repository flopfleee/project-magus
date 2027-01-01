package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.Vow;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

/** What can be done in a circle of chalk at dawn. Nothing here is taken from anybody: it only asks. */
public enum DawnRite {
	HONOUR(Vow.HONOUR), MERCY(Vow.MERCY), COURAGE(Vow.COURAGE), SILENCE(Vow.SILENCE), POVERTY(Vow.POVERTY),
	/** Everything the dark ever gave them, given back. */
	RENOUNCE(null),
	/** Up. */
	ASCEND(null);

	public static final DawnRite[] ALL = values();
	public final Vow vow;

	DawnRite(Vow vow) {
		this.vow = vow;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return vow != null ? vow.title() : Component.translatable("dawn.projectmagus." + id());
	}

	/** What doing it now would be: swear, renew, release, or whatever the rite is called. */
	public String action(Player player) {
		if (vow == null) {
			return id();
		}
		Grace now = Grace.of(player);
		return now.keeps(vow) ? "release" : now.swore(vow) ? "renew" : "swear";
	}

	/** Why it can't be done, or null if it can. */
	public String problem(Player player) {
		Grace now = Grace.of(player);
		if (this == ASCEND) {
			return now.blessed() ? "blessed" : now.grace() < Grace.FULL ? "grace" : null;
		}
		if (this == RENOUNCE) {
			return Grace.clean(player) ? "clean" : null;
		}
		if (!Grace.clean(player)) {
			return "dark";
		}
		if (!now.swore(vow) && now.vows().size() >= Vow.MOST) {
			return "three";
		}
		return action(player).equals("renew") && !player.hasInfiniteMaterials() && player.getInventory().countItem(Items.GOLD_INGOT) < 3 ? "gold" : null;
	}

	/** Making a broken one good takes a little more than saying so. */
	void take(Player player) {
		if (action(player).equals("renew") && !player.hasInfiniteMaterials()) {
			player.getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.GOLD_INGOT), false, 3, player.inventoryMenu.getCraftSlots());
		}
	}
}
