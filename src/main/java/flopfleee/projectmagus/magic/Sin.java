package flopfleee.projectmagus.magic;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * What hell shards buy: four branches of four. The first three of each make something better, the last is a dark spell,
 * and every one taken makes that branch's price a little worse.
 */
public enum Sin {
	LONG_BURN(Branch.GLUTTONY, null, "minecraft:blaze_powder"),
	FAR_BURN(Branch.GLUTTONY, null, "minecraft:fire_charge"),
	LONG_ARM(Branch.GLUTTONY, null, "minecraft:campfire"),
	DEVOUR(Branch.GLUTTONY, Spell.DEVOUR, null),

	SPITE(Branch.WRATH, null, "minecraft:iron_sword"),
	FURY(Branch.WRATH, null, "minecraft:netherite_sword"),
	NOTHING_LEFT(Branch.WRATH, null, "minecraft:wither_skeleton_skull"),
	FLAY(Branch.WRATH, Spell.FLAY, null),

	HARVEST(Branch.GREED, null, "minecraft:gold_ingot"),
	MORE(Branch.GREED, null, "minecraft:gold_block"),
	LEECH(Branch.GREED, null, "minecraft:ghast_tear"),
	BLACK_MASS(Branch.GREED, Spell.BLACK_MASS, null),

	VANITY(Branch.PRIDE, null, "minecraft:golden_helmet"),
	ENCORE(Branch.PRIDE, null, "minecraft:clock"),
	UNBOWED(Branch.PRIDE, null, "minecraft:nether_star"),
	LAST_RITES(Branch.PRIDE, Spell.LAST_RITES, null);

	public enum Branch {
		GLUTTONY(0xFF7A2A),
		WRATH(0xE0303C),
		GREED(0xFFC040),
		PRIDE(0xC060FF);

		public static final Branch[] ALL = values();
		public final int colour;

		Branch(int colour) {
			this.colour = colour;
		}

		public Component title() {
			return Component.translatable("sin.projectmagus.branch." + name().toLowerCase(Locale.ROOT));
		}

		public Component price() {
			return Component.translatable("sin.projectmagus.branch." + name().toLowerCase(Locale.ROOT) + ".price");
		}
	}

	public static final List<Sin> ALL = List.of(values());
	/** Corruption left behind by each shard spent. With all three pacts as well, buying everything comes to exactly 100. */
	public static final float STAIN = 1.6F;

	public final Branch branch;
	/** The spell it teaches, or null. */
	public final Spell spell;
	/** The item drawn on it, for those that aren't a spell. */
	public final String icon;

	Sin(Branch branch, Spell spell, String icon) {
		this.branch = branch;
		this.spell = spell;
		this.icon = icon;
	}

	/** How far along its branch it is, from 0. */
	public int depth() {
		return ordinal() % 4;
	}

	/** What it costs, in shards. */
	public int cost() {
		return depth() + 1;
	}

	/** The one before it, or null for the first. */
	public Sin needs() {
		return depth() == 0 ? null : ALL.get(ordinal() - 1);
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return spell != null ? spell.title() : Component.translatable("sin.projectmagus." + id());
	}

	public Component description() {
		return spell != null ? spell.text("desc") : Component.translatable("sin.projectmagus." + id() + ".desc");
	}
}
