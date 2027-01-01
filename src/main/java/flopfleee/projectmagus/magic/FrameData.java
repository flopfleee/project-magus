package flopfleee.projectmagus.magic;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * The numbers a fighting game player wants, one row per spell. Startup, active and recovery come straight from
 * {@link Spell}; this adds what happens when it connects. The game tests check these against the real thing.
 *
 * @param damage   per hit, before the spell's tier is counted
 * @param hits     how many times it can hit
 * @param stun     ticks the victim can't act, before combo scaling
 * @param hold     ticks the victim can't walk, though they can still cast
 * @param traits   anything special about it
 */
public record FrameData(float damage, int hits, int stun, int hold, Set<Trait> traits) {
	public enum Trait {
		/** Mirror Ward sends it back or stops it. */
		PARRY(0xFFFF9A5A),
		/** Ossuary Wall stops it. */
		WALL(0xFFD9E8B0),
		/** Zenith Aegis stops it. */
		SHIELD(0xFFFFC94A),
		/** Goes straight through a Mirror Ward. */
		GRAB(0xFF9AD0FF),
		/** Left lying about for someone to walk into. */
		TRAP(0xFF7FFFD0),
		/** Jump over it. */
		LOW(0xFF9BE4FF),
		/** Locks up with anything else like it that it meets head on. */
		CLASH(0xFFFFE08A),
		LAUNCH(0xFFE0A060),
		SLAM(0xFFFF7A5A),
		/** Nothing can touch you while it's active. */
		UNTOUCHABLE(0xFFE6D8FF),
		/** Can be cast while staggered. */
		BREAKER(0xFFFFF8DC);

		public final int colour;

		Trait(int colour) {
			this.colour = colour;
		}

		public Component title() {
			return Component.translatable("trait.projectmagus." + name().toLowerCase(Locale.ROOT));
		}
	}

	private static final Map<Spell, FrameData> TABLE = new EnumMap<>(Spell.class);

	private static void row(Spell spell, double damage, int hits, int stun, int hold, Trait... traits) {
		Set<Trait> set = EnumSet.noneOf(Trait.class);
		set.addAll(List.of(traits));
		TABLE.put(spell, new FrameData((float) damage * spell.tier.power, hits, stun, hold, set));
	}

	static {
		row(Spell.SOUL_SWARM, 1.5, 10, 0, 0, Trait.PARRY, Trait.WALL);
		row(Spell.OSSUARY_WALL, 0, 0, 0, 0);
		row(Spell.SKYBREAKER, 11, 1, 14, 0, Trait.SHIELD, Trait.LAUNCH);
		row(Spell.ZENITH_AEGIS, 0, 0, 0, 0);
		row(Spell.RIFT_STRIKE, 9, 1, 16, 0, Trait.PARRY, Trait.SLAM);
		row(Spell.MIRROR_WARD, 0, 0, 0, 0);
		row(Spell.SCARLET_CHAINS, 3, 1, 0, 60, Trait.PARRY, Trait.WALL, Trait.SLAM);
		row(Spell.EMBER_LASH, 6, 1, 0, 0, Trait.PARRY);
		row(Spell.GALE_BURST, 2, 1, 0, 0, Trait.PARRY, Trait.WALL, Trait.SLAM);
		row(Spell.FROST_FANGS, 7, 1, 0, 0, Trait.PARRY, Trait.WALL, Trait.LOW);
		row(Spell.VOID_STAR, 8, 1, 0, 0, Trait.PARRY, Trait.WALL);
		row(Spell.BLINK, 0, 0, 0, 0, Trait.UNTOUCHABLE);
		row(Spell.TITANS_RISE, 5, 1, 20, 0, Trait.LAUNCH);
		row(Spell.METEOR_DIVE, 8, 1, 12, 0, Trait.PARRY, Trait.SHIELD, Trait.LAUNCH);
		row(Spell.SPECTRAL_BLADES, 1.95, 6, 0, 0, Trait.PARRY, Trait.WALL);
		row(Spell.EMERALD_FIST, 6, 1, 16, 0, Trait.PARRY, Trait.WALL, Trait.SLAM, Trait.CLASH);
		row(Spell.DAWNFLARE, 2, 1, 12, 0, Trait.BREAKER, Trait.SLAM);
		row(Spell.PHANTOM_DOUBLE, 4, 1, 18, 0);
		row(Spell.STASIS, 0, 0, 0, 0);
		row(Spell.WYRMFIRE, 1.6, 10, 0, 0, Trait.PARRY, Trait.WALL, Trait.CLASH);
		row(Spell.REAPERS_CRESCENT, 6, 1, 12, 0, Trait.PARRY, Trait.WALL, Trait.LOW, Trait.CLASH);
		row(Spell.SUNSPEAR, 7, 1, 10, 0, Trait.PARRY, Trait.WALL, Trait.CLASH);
		row(Spell.ASTRAL_PALM, 4, 1, 28, 0, Trait.GRAB, Trait.WALL);
		row(Spell.GRAVE_HANDS, 3, 1, 0, 36, Trait.LOW);
		row(Spell.RAVEN_FORM, 3, 1, 10, 0, Trait.UNTOUCHABLE);
		row(Spell.BORROWED_TIME, 0, 0, 0, 0);
		row(Spell.PHOENIX_RISE, 5, 1, 16, 0, Trait.PARRY, Trait.LAUNCH, Trait.UNTOUCHABLE);
		row(Spell.MOON_CHAKRAM, 4, 2, 7, 0, Trait.PARRY, Trait.WALL);
		row(Spell.TIDEBREAKER, 6, 1, 9, 0, Trait.PARRY, Trait.WALL, Trait.LOW, Trait.SLAM);
		row(Spell.WILL_O_WISPS, 4.5, 3, 9, 0, Trait.PARRY, Trait.TRAP);
		row(Spell.STONE_FORM, 0, 0, 0, 0, Trait.UNTOUCHABLE);
		row(Spell.ORBIT_WARDS, 0, 0, 0, 0);
		row(Spell.GOLDEN_THREAD, 0, 0, 0, 0);
		row(Spell.TRADING_PLACES, 0, 0, 7, 0, Trait.PARRY);
		row(Spell.HUSH, 2, 1, 0, 0, Trait.PARRY, Trait.WALL);
		row(Spell.THORN_CIRCLE, 3, 1, 8, 0, Trait.TRAP);
		row(Spell.DAMOCLES, 9, 1, 13, 0, Trait.PARRY, Trait.WALL, Trait.SHIELD);
		row(Spell.THOUSAND_HANDS, 1.1, 8, 8, 0, Trait.PARRY, Trait.WALL, Trait.SLAM);
		row(Spell.COUNTERSPELL, 0, 0, 24, 0);
		row(Spell.SHADOW_SWIM, 4, 1, 14, 0, Trait.UNTOUCHABLE, Trait.LAUNCH);
		row(Spell.ECHO_OF_PAIN, 2, 1, 0, 0, Trait.PARRY, Trait.WALL);
		row(Spell.SYMPATHY, 2, 1, 0, 0, Trait.PARRY, Trait.WALL);
		row(Spell.UPSIDE_DOWN, 4, 1, 10, 0, Trait.LAUNCH, Trait.SLAM);
		row(Spell.PUPPET_STRINGS, 2, 1, 0, 54, Trait.PARRY, Trait.WALL, Trait.SLAM);
		row(Spell.SANCTUARY, 0, 0, 0, 0);
		row(Spell.SHADOW_HOUNDS, 3, 6, 9, 0, Trait.PARRY, Trait.WALL);
		row(Spell.DOORWAYS, 0, 0, 0, 0);
		row(Spell.STARFALL, 3.5, 14, 6, 0, Trait.SHIELD);
		row(Spell.UNMAKING, 9, 1, 14, 0, Trait.GRAB, Trait.CLASH);
		row(Spell.INNER_SANCTUM, 0, 0, 0, 0);
		row(Spell.WORLDSPLITTER, 40, 1, 18, 0, Trait.GRAB, Trait.SHIELD);
		row(Spell.WILD_HUNT, 18, 1, 20, 0, Trait.PARRY, Trait.WALL, Trait.SLAM);
		row(Spell.DEATH_KNELL, 10, 3, 6, 0, Trait.PARRY, Trait.LOW);
		row(Spell.COLOSSUS, 22, 1, 12, 0, Trait.PARRY, Trait.SHIELD, Trait.LAUNCH);
		row(Spell.STANDSTILL, 7, 1, 0, 100, Trait.PARRY);
		row(Spell.FIRE_EATER, 3.5, 5, 7, 0, Trait.GRAB, Trait.CLASH);
		row(Spell.SALT_CIRCLE, 0, 0, 0, 0);
		row(Spell.BOTTLED_SPELL, 0, 0, 0, 0);
		row(Spell.TRUE_NAME, 3, 1, 0, ObjectSpells.KNEEL, Trait.PARRY);
		row(Spell.LAST_CANDLE, 0, 0, 0, 0);
		row(Spell.WINGS_OF_WAX, 0, 0, 0, 0);
		row(Spell.BAD_PENNY, 3, 1, 7, 0, Trait.PARRY, Trait.WALL);
		row(Spell.SPILT_INK, 3, 1, 8, 0, Trait.PARRY, Trait.WALL);
		row(Spell.LIVING_FLAME, 1.5, 1, 0, 0);
		row(Spell.LIGHTS_OUT, 0, 0, 0, 0);
		row(Spell.STOLEN_HOUR, 0, 0, 0, 0);
		row(Spell.FULL_DECK, 2.2, 21, 5, 0, Trait.PARRY, Trait.WALL);
		row(Spell.FLAY, 4, 1, 12, 0, Trait.PARRY, Trait.WALL);
		row(Spell.BLOOD_PUPPET, 5, 1, 20, 0, Trait.PARRY, Trait.WALL, Trait.LAUNCH);
		row(Spell.BLACK_MASS, 0.7, 1, 0, 0, Trait.TRAP);
		row(Spell.DEVOUR, 0, 0, 0, 0);
		row(Spell.LANCE_OF_DAWN, 6, 1, 18, 0, Trait.PARRY, Trait.WALL);
		row(Spell.HAND_OF_GRACE, 0, 0, 0, 0);
		row(Spell.STAND_FAST, 0, 0, 0, 0);
		row(Spell.SILENT_PRAYER, 0, 0, 0, 0);
		row(Spell.OPEN_HANDS, 1.4, 8, 6, 0, Trait.PARRY, Trait.WALL);
		row(Spell.ARCHANGELS_SWORD, 9, 1, 22, 0, Trait.PARRY, Trait.LOW, Trait.LAUNCH);
		row(Spell.LAST_RITES, 0, 0, 10, 0, Trait.PARRY, Trait.WALL);
		row(Spell.HEAVENFALL, 10, 11, 12, 0, Trait.PARRY, Trait.SHIELD, Trait.LAUNCH);
	}

	public static FrameData of(Spell spell) {
		return TABLE.get(spell);
	}

	/** Stun when it opens a combo, after the scaling its own damage causes. */
	public int openingStun() {
		return stun == 0 ? 0 : SpellEngine.scaledStun(stun, Mth.clamp(damage / 6, 0.25F, 1));
	}

	/** Who can act first after it lands, and by how much, if the attacker does nothing clever. */
	public static int advantage(Spell spell) {
		return of(spell).openingStun() - Math.max(0, spell.totalTicks() - spell.ticksToImpact());
	}

	/** How far behind the caster is if it misses. */
	public static int whiff(Spell spell) {
		return Math.max(spell.recovery, spell.totalTicks() - spell.ticksToImpact());
	}

	/** Attacks that land before the victim can move again, if you cancel into them the moment this one hits. */
	public static List<Spell> links(Spell spell) {
		int stun = of(spell).openingStun();
		List<Spell> links = new ArrayList<>();
		for (Spell next : Spell.ALL) {
			if (next != spell && !next.needsRelic() && !next.isUltimate() && next.kind == SpellKind.ASSAULT && of(next).damage > 0 && next.ticksToImpact() <= stun) {
				links.add(next);
			}
		}
		return links;
	}
}
