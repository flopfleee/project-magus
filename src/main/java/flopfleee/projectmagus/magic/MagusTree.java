package flopfleee.projectmagus.magic;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * The skill tree: eight spokes round a hub, three nodes along each. To add one, add a line here and its name and
 * description in tools/data.py, then ask {@link Mastery#has} wherever it matters.
 */
public enum MagusTree {
	WELLSPRING_1(0, 1, 1, null, "minecraft:lapis_lazuli"),
	WELLSPRING_2(0, 2, 2, WELLSPRING_1, "minecraft:lapis_block"),
	WELLSPRING_3(0, 3, 3, WELLSPRING_2, "minecraft:heart_of_the_sea"),

	QUICKENING_1(1, 1, 1, null, "minecraft:clock"),
	QUICKENING_2(1, 2, 2, QUICKENING_1, "minecraft:sugar"),
	QUICKENING_3(1, 3, 3, QUICKENING_2, "minecraft:rabbit_foot"),

	FEATHERFALL(2, 1, 1, null, "minecraft:feather"),
	SURE_FOOTED(2, 2, 2, FEATHERFALL, "minecraft:leather_boots"),
	DOUBLE_STEP(2, 3, 4, SURE_FOOTED, "minecraft:ender_pearl"),

	FLOW(3, 1, 2, null, "minecraft:breeze_rod"),
	RELENTLESS(3, 2, 3, FLOW, "minecraft:mace"),
	RIPOSTE(3, 3, 4, RELENTLESS, "minecraft:shield"),

	FEROCITY_1(4, 1, 1, null, "minecraft:blaze_powder"),
	FEROCITY_2(4, 2, 2, FEROCITY_1, "minecraft:fire_charge"),
	FEROCITY_3(4, 3, 3, FEROCITY_2, "minecraft:nether_star"),

	SOUL_HARVEST(5, 1, 2, null, "minecraft:soul_lantern"),
	BLOOD_PACT(5, 2, 3, SOUL_HARVEST, "minecraft:redstone"),
	SIPHON(5, 3, 5, BLOOD_PACT, "minecraft:ghast_tear"),

	STONESKIN(6, 1, 2, null, "minecraft:iron_chestplate"),
	SECOND_WIND(6, 2, 2, STONESKIN, "minecraft:golden_apple"),
	LAST_BREATH(6, 3, 5, SECOND_WIND, "minecraft:totem_of_undying"),

	RESERVOIR_1(7, 1, 1, null, "minecraft:glass_bottle"),
	RESERVOIR_2(7, 2, 2, RESERVOIR_1, "minecraft:experience_bottle"),
	RESERVOIR_3(7, 3, 3, RESERVOIR_2, "minecraft:dragon_breath");

	public static final int SPOKES = 8;
	public static final List<MagusTree> ALL = List.of(values());

	/** Clockwise from the top. */
	public final int spoke;
	public final int ring;
	public final int cost;
	public final MagusTree needs;
	/** The item drawn on the node. */
	public final String icon;

	MagusTree(int spoke, int ring, int cost, MagusTree needs, String icon) {
		this.spoke = spoke;
		this.ring = ring;
		this.cost = cost;
		this.needs = needs;
		this.icon = icon;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Sideways position in the tree, where 1 is the gap between rings. */
	public double x() {
		return Math.sin(spoke * Math.PI * 2 / SPOKES) * ring;
	}

	public double y() {
		return -Math.cos(spoke * Math.PI * 2 / SPOKES) * ring;
	}

	public Component title() {
		return Component.translatable("skill.projectmagus." + id());
	}

	public Component description() {
		return Component.translatable("skill.projectmagus." + id() + ".desc");
	}

	public static MagusTree byId(String id) {
		for (MagusTree node : ALL) {
			if (node.id().equals(id)) {
				return node;
			}
		}
		return null;
	}
}
