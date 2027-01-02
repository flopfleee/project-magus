package flopfleee.projectmagus.net;

/** One-off effects the server asks clients to draw. */
public enum FxKind {
	SOUL_BURST,
	SOUL_RELEASE,
	WALL_SLAM,
	WALL_BITE,
	WALL_SHATTER,
	STORM_LEAP,
	STORM_IMPACT,
	AEGIS_ABSORB,
	RIFT_FLASH,
	KICK_IMPACT,
	PARRY,
	CHAIN_BIND,
	CHAIN_SNAP,
	LASH,
	GALE,
	FROST_HIT,
	VOID_COLLAPSE,
	BLINK,
	INTERRUPTED,
	SLAM,
	HURL,
	PILLAR,
	DIVE_START,
	DIVE_IMPACT,
	BLADE_HIT,
	FIST_HIT,
	DAWN,
	DOUBLE,
	DOUBLE_BURST,
	STASIS_OPEN,
	FORK,
	AEGIS_PULSE,
	CRESCENT_HIT,
	SPEAR_HIT,
	ASTRAL_OUT,
	GRAVE_RISE,
	RAVEN_BURST,
	REWIND,
	/** Any spell in Arcana. The power is the spell's number. */
	CLASH,
	ARCANA,
	/** A moment in an imbuing ritual. The power says which: see RitualFx. */
	RITUAL,
	/** A hand strike landing. The power is the kind of strike. */
	STRIKE,
	GUARD,
	/** Someone bursting out of a combo. */
	BREAKER,
	/** A combo has gone on for as long as it is allowed to. */
	COMBO_SPENT,
	/** One hit of a 2D super. The power is which one. */
	XRAY,
	/** Something only Noctharoth does. The power says which: see NoctharothEntity. */
	GOD,
	/** Anything to do with the dark arts. The power says which: see HellFx. */
	HELL,
	/** Everything to do with vows. What it is, is in the power. */
	HOLY,
	/** Whatever Michael is doing. */
	MICHAEL,
	/** Sparks, and everything else that goes with a forge. */
	KILN,
	/** Whatever goes on in the Gloaming. The power says which: see GloamFx. */
	GLOAM,
	/** Whatever goes on in the Crossing. The power says which: see CrossFx. */
	CROSSING,
	/** And in the Long Hour: see HourFx. */
	HOUR,
	/** On the broken stair, at the end of everything: see StairFx. */
	STAIR,
	/** Something the Arch Duke or one of his totems does. The power says which: see ArchDukeEntity. */
	DUKE
}
