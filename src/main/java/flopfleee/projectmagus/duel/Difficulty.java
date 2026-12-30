package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.magic.Spell;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import net.minecraft.network.chat.Component;

/** How good a computer-controlled mage is. */
public enum Difficulty {
	/** Slow, forgetful and gentle, with spells that are easy to read. Never follows up. */
	EASY(110, 70, 0.2F, 5, 0.5F, 1.0F, 0, EnumSet.of(Spell.EMBER_LASH, Spell.SOUL_SWARM, Spell.FROST_FANGS, Spell.SPECTRAL_BLADES, Spell.VOID_STAR,
			Spell.REAPERS_CRESCENT, Spell.GRAVE_HANDS, Spell.MOON_CHAKRAM, Spell.TIDEBREAKER, Spell.WILL_O_WISPS, Spell.MIRROR_WARD, Spell.OSSUARY_WALL, Spell.ZENITH_AEGIS)),
	/** Answers about half of what you throw and sometimes strings two hits together. */
	MEDIUM(75, 50, 0.45F, 3, 0.75F, 1.4F, 0.3F, EnumSet.of(Spell.EMBER_LASH, Spell.SOUL_SWARM, Spell.FROST_FANGS, Spell.SPECTRAL_BLADES, Spell.VOID_STAR,
			Spell.SKYBREAKER, Spell.RIFT_STRIKE, Spell.GALE_BURST, Spell.SCARLET_CHAINS, Spell.TITANS_RISE, Spell.EMERALD_FIST,
			Spell.REAPERS_CRESCENT, Spell.GRAVE_HANDS, Spell.SUNSPEAR, Spell.ASTRAL_PALM, Spell.MOON_CHAKRAM, Spell.TIDEBREAKER, Spell.WILL_O_WISPS, Spell.PHOENIX_RISE,
			Spell.DAMOCLES, Spell.THOUSAND_HANDS, Spell.THORN_CIRCLE, Spell.SHADOW_HOUNDS, Spell.STONE_FORM, Spell.ORBIT_WARDS,
			Spell.MIRROR_WARD, Spell.OSSUARY_WALL, Spell.ZENITH_AEGIS, Spell.BLINK)),
	/** Any spell, quick answers, real combos, and mana that comes back faster than yours. */
	HARD(42, 36, 0.72F, 1, 1.0F, 2.5F, 1, EnumSet.copyOf(Spell.LEARNABLE));

	/** Ticks between attacks: at least this many, plus up to {@link #gapSpread}. */
	final int gap;
	final int gapSpread;
	/** Chance of answering an attack at all. */
	final float reaction;
	/** How many ticks too early or late an answer can be. */
	final int sloppiness;
	final float power;
	final float manaRegen;
	/** How eagerly it follows one hit with another. */
	final float combos;
	/** Chance each tick of throwing a punch when close enough. */
	final float fists;
	/** How often it blocks at the right height, and picks an attack that yours is wrong for. */
	final float reads;
	/** What its eight spells are drawn from. */
	private final Set<Spell> spells;

	Difficulty(int gap, int gapSpread, float reaction, int sloppiness, float power, float manaRegen, float combos, Set<Spell> spells) {
		this.gap = gap;
		this.gapSpread = gapSpread;
		this.reaction = reaction;
		this.sloppiness = sloppiness;
		this.power = power;
		this.manaRegen = manaRegen;
		this.combos = combos;
		this.fists = 0.018F + 0.11F * reaction * reaction;
		this.reads = 0.35F + 0.6F * reaction;
		this.spells = spells;
	}

	/** Eight spells for one fight, different every time. */
	public Set<Spell> book(Random random) {
		return ExhibitionBout.randomBook(random, spells, null);
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return Component.translatable("difficulty.projectmagus." + id());
	}
}
