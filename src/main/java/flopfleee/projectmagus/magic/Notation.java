package flopfleee.projectmagus.magic;

import java.util.EnumMap;
import java.util.Map;

/**
 * What to press for each spell with a controller in 2D, the way that people write it down: a few directions, and then a
 * button. 1 is the front punch, 2 the back punch, 3 the front kick and 4 the back kick. D is down, F is towards them and B is away.
 * No two are the same, so a spell is always the same few movements whatever else somebody has picked.
 */
public final class Notation {
	private static final String ALL = """
			SOUL_SWARM DFB4, OSSUARY_WALL DD1, SKYBREAKER FBF1, ZENITH_AEGIS DD2, RIFT_STRIKE BDF1, MIRROR_WARD DD3,
			SCARLET_CHAINS BF4, EMBER_LASH DF1, GALE_BURST DF2, FROST_FANGS DF3, VOID_STAR FBF2, BLINK FB1,
			TITANS_RISE BDF2, METEOR_DIVE FD1, SPECTRAL_BLADES FD2, EMERALD_FIST BDF3, DAWNFLARE BDF4, PHANTOM_DOUBLE FB3,
			STASIS FDB1, WYRMFIRE FBF3, REAPERS_CRESCENT DF4, SUNSPEAR FDB2, ASTRAL_PALM FD3, GRAVE_HANDS FD4,
			RAVEN_FORM FDB3, BORROWED_TIME FBF4, PHOENIX_RISE DB1, MOON_CHAKRAM DB2, TIDEBREAKER DB4, WILL_O_WISPS BF1,
			STONE_FORM DD4, ORBIT_WARDS BD1, GOLDEN_THREAD FB2, TRADING_PLACES FB4, HUSH BD2, THORN_CIRCLE BD3,
			DAMOCLES BD4, THOUSAND_HANDS DBF1, COUNTERSPELL DBF2, SHADOW_SWIM DBF3, ECHO_OF_PAIN DBF4, SYMPATHY FDB4,
			UPSIDE_DOWN BFD1, PUPPET_STRINGS BFD2, SANCTUARY BFD3, SHADOW_HOUNDS BFD4, DOORWAYS FBD1, STARFALL FBD2,
			UNMAKING BFB1, INNER_SANCTUM BFB2, FIRE_EATER DB3, SALT_CIRCLE DFB1, BOTTLED_SPELL DFB2, TRUE_NAME FBD3,
			LAST_CANDLE FBD4, WINGS_OF_WAX DFB3, BAD_PENNY BF2, SPILT_INK BF3, FLAY DBD1, BLOOD_PUPPET DBD2,
			BLACK_MASS DBD3, DEVOUR DBD4, LAST_RITES FDF1, LANCE_OF_DAWN BFB3, HAND_OF_GRACE BFB4, STAND_FAST DFD1,
			SILENT_PRAYER DFD2, OPEN_HANDS DFD3, ARCHANGELS_SWORD DFD4""";
	private static final Map<Spell, String> INPUTS = new EnumMap<>(Spell.class);

	static {
		for (String each : ALL.split(",")) {
			String[] parts = each.strip().split(" ");
			INPUTS.put(Spell.valueOf(parts[0]), parts[1]);
		}
	}

	private Notation() {
	}

	/** Such as DB3, or null for anything that can't be used in the ring. */
	public static String of(Spell spell) {
		return spell == null ? null : INPUTS.get(spell);
	}

	/** Just the directions. */
	public static String motion(Spell spell) {
		String input = of(spell);
		return input == null ? "" : input.substring(0, input.length() - 1);
	}

	public static int button(Spell spell) {
		String input = of(spell);
		return input == null ? 0 : input.charAt(input.length() - 1) - '0';
	}
}
