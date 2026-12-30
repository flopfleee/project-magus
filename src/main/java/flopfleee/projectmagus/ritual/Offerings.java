package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.magic.Spell;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** What each spell wants on the four pedestals, in any order. */
public final class Offerings {
	private Offerings() {
	}

	public static List<Item> of(Spell spell) {
		return switch (spell) {
			case WORLDSPLITTER -> List.of(Items.GLOWSTONE, Items.END_CRYSTAL, Items.GOLDEN_APPLE, Items.DRAGON_BREATH);
			case WILD_HUNT -> List.of(Items.SADDLE, Items.SOUL_LANTERN, Items.ECHO_SHARD, Items.SPECTRAL_ARROW);
			case DEATH_KNELL -> List.of(Items.WITHER_SKELETON_SKULL, Items.SOUL_SAND, Items.TOTEM_OF_UNDYING, Items.CLOCK);
			case COLOSSUS -> List.of(Items.HEAVY_CORE, Items.IRON_BLOCK, Items.CRYING_OBSIDIAN, Items.GHAST_TEAR);
			case STANDSTILL -> List.of(Items.NETHER_STAR, Items.ENDER_EYE, Items.CHORUS_FRUIT, Items.AMETHYST_BLOCK);
			case HEAVENFALL -> List.of(Items.DAYLIGHT_DETECTOR, Items.LODESTONE, Items.MAGMA_BLOCK, Items.END_STONE);
			default -> List.of();
		};
	}
}
