package flopfleee.projectmagus.magic;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import flopfleee.projectmagus.ProjectMagus;

/**
 * Every spell's timing and cost in one table, so balance changes are one-line edits.
 * Times are in ticks (20 per second). Behaviour lives in {@link SpellActions}.
 */
public enum Spell {
	//            kind               colour    mana cooldown windup active recovery range
	SOUL_SWARM   (SpellKind.ASSAULT, SpellTier.EPIC, 0x5CF2D6, 35, 160, 20, 16, 8, 32),
	OSSUARY_WALL (SpellKind.WARD, SpellTier.COMMON,    0xD9E8B0, 25, 160, 3, 0, 5, 0),
	SKYBREAKER   (SpellKind.ASSAULT, SpellTier.LEGENDARY, 0x7FB4FF, 45, 260, 8, 36, 10, 28),
	ZENITH_AEGIS (SpellKind.WARD, SpellTier.COMMON,    0xFFC94A, 25, 140, 3, 0, 4, 0),
	RIFT_STRIKE  (SpellKind.ASSAULT, SpellTier.EPIC, 0xB45CFF, 35, 180, 12, 8, 14, 24),
	MIRROR_WARD  (SpellKind.WARD, SpellTier.COMMON,    0xFF8A3C, 12, 50, 0, 10, 8, 0),
	SCARLET_CHAINS(SpellKind.ASSAULT, SpellTier.RARE, 0xFF3048, 30, 200, 14, 0, 10, 20),
	EMBER_LASH   (SpellKind.ASSAULT, SpellTier.COMMON, 0xFF6A1F, 15, 40, 8, 0, 8, 7),
	GALE_BURST   (SpellKind.ASSAULT, SpellTier.COMMON, 0xC9FFE9, 20, 90, 6, 0, 8, 10),
	FROST_FANGS  (SpellKind.ASSAULT, SpellTier.COMMON, 0x9BE4FF, 25, 110, 12, 0, 10, 16),
	VOID_STAR    (SpellKind.ASSAULT, SpellTier.LEGENDARY, 0x7A3CFF, 40, 280, 16, 0, 10, 24),
	BLINK        (SpellKind.MOTION, SpellTier.COMMON,  0xE6D8FF, 15, 50, 0, 6, 3, 0),
	TITANS_RISE  (SpellKind.ASSAULT, SpellTier.EPIC, 0xD08A3E, 25, 120, 14, 0, 8, 16),
	METEOR_DIVE  (SpellKind.ASSAULT, SpellTier.RARE, 0xFFAE2B, 25, 100, 6, 14, 8, 14),
	SPECTRAL_BLADES(SpellKind.ASSAULT, SpellTier.RARE, 0xDCE4FF, 25, 110, 10, 15, 6, 28),
	EMERALD_FIST (SpellKind.ASSAULT, SpellTier.EPIC, 0x35E070, 30, 190, 14, 0, 12, 16),
	DAWNFLARE    (SpellKind.WARD, SpellTier.EPIC,    0xFFF8DC, 40, 400, 4, 11, 6, 0),
	PHANTOM_DOUBLE(SpellKind.MOTION, SpellTier.RARE, 0x8FA6D8, 25, 240, 0, 2, 2, 0),
	STASIS       (SpellKind.ASSAULT, SpellTier.EPIC, 0xB8FF3A, 30, 260, 8, 0, 6, 16),
	WYRMFIRE     (SpellKind.ASSAULT, SpellTier.LEGENDARY, 0xFF3D8C, 40, 260, 14, 30, 8, 10),
	REAPERS_CRESCENT(SpellKind.ASSAULT, SpellTier.COMMON, 0xD4143C, 25, 100, 11, 0, 9, 18),
	SUNSPEAR     (SpellKind.ASSAULT, SpellTier.EPIC, 0xFFE45C, 30, 160, 9, 0, 11, 30),
	ASTRAL_PALM  (SpellKind.ASSAULT, SpellTier.RARE, 0x9AD0FF, 20, 140, 8, 0, 16, 3.4),
	GRAVE_HANDS  (SpellKind.ASSAULT, SpellTier.RARE, 0xA8C090, 30, 220, 9, 0, 7, 16),
	RAVEN_FORM   (SpellKind.MOTION, SpellTier.EPIC,  0x6A6F9A, 30, 200, 0, 14, 3, 0),
	BORROWED_TIME(SpellKind.MOTION, SpellTier.LEGENDARY,  0xE08BFF, 35, 400, 4, 0, 4, 0),
	PHOENIX_RISE (SpellKind.ASSAULT, SpellTier.COMMON, 0xFF7A2A, 20, 170, 5, 8, 20, 3),
	MOON_CHAKRAM (SpellKind.ASSAULT, SpellTier.COMMON, 0xC8D8FF, 20, 90, 8, 0, 7, 14),
	TIDEBREAKER  (SpellKind.ASSAULT, SpellTier.COMMON, 0x3F9BFF, 20, 100, 9, 0, 9, 12),
	WILL_O_WISPS (SpellKind.ASSAULT, SpellTier.COMMON, 0x7FFFD0, 25, 160, 7, 0, 6, 10),
	STONE_FORM   (SpellKind.WARD,    SpellTier.COMMON, 0xB0A898, 15, 130, 2, 26, 6, 0),
	ORBIT_WARDS  (SpellKind.WARD,    SpellTier.COMMON, 0xFFB347, 25, 340, 6, 0, 5, 0),
	GOLDEN_THREAD(SpellKind.MOTION,  SpellTier.COMMON, 0xFFD75A, 15, 70, 3, 14, 3, 0),
	TRADING_PLACES(SpellKind.MOTION, SpellTier.RARE, 0xFF6FB5, 25, 160, 5, 0, 6, 20),
	HUSH         (SpellKind.ASSAULT, SpellTier.RARE, 0xB0B8C8, 25, 220, 12, 0, 10, 9),
	THORN_CIRCLE (SpellKind.ASSAULT, SpellTier.RARE, 0x5FA83C, 30, 260, 10, 0, 7, 14),
	DAMOCLES     (SpellKind.ASSAULT, SpellTier.RARE, 0xBFC8E0, 30, 220, 12, 0, 8, 20),
	THOUSAND_HANDS(SpellKind.ASSAULT, SpellTier.RARE, 0xFFC9A0, 30, 170, 9, 24, 12, 3.4),
	COUNTERSPELL (SpellKind.WARD,    SpellTier.RARE, 0xB58CFF, 30, 200, 0, 2, 14, 20),
	SHADOW_SWIM  (SpellKind.MOTION,  SpellTier.RARE, 0x7A64C8, 25, 180, 2, 26, 4, 0),
	ECHO_OF_PAIN (SpellKind.ASSAULT, SpellTier.RARE, 0xE0407A, 25, 220, 9, 0, 7, 16),
	SYMPATHY     (SpellKind.ASSAULT, SpellTier.EPIC, 0xFFB05A, 35, 320, 11, 0, 8, 16),
	UPSIDE_DOWN  (SpellKind.ASSAULT, SpellTier.EPIC, 0x8C6CFF, 40, 300, 10, 0, 8, 18),
	PUPPET_STRINGS(SpellKind.ASSAULT, SpellTier.EPIC, 0xD9D0FF, 35, 320, 12, 0, 6, 14),
	SANCTUARY    (SpellKind.WARD,    SpellTier.EPIC, 0xFFF3C0, 40, 420, 6, 0, 5, 0),
	SHADOW_HOUNDS(SpellKind.ASSAULT, SpellTier.EPIC, 0x6A5AC0, 40, 340, 12, 0, 8, 24),
	DOORWAYS     (SpellKind.MOTION,  SpellTier.EPIC, 0xFF9A30, 35, 300, 6, 0, 5, 26),
	STARFALL     (SpellKind.ASSAULT, SpellTier.EPIC, 0xFFC0F0, 45, 320, 14, 0, 10, 22),
	UNMAKING     (SpellKind.ASSAULT, SpellTier.LEGENDARY, 0xF4FFFF, 45, 360, 24, 4, 16, 40),
	INNER_SANCTUM(SpellKind.ASSAULT, SpellTier.LEGENDARY, 0x9A5CFF, 50, 700, 20, 0, 8, 0),
	WORLDSPLITTER(SpellKind.ASSAULT, SpellTier.MYTHIC, 0xFFE27A, 40, 600, 30, 6, 22, 60),
	WILD_HUNT    (SpellKind.ASSAULT, SpellTier.MYTHIC, 0x8FE8FF, 40, 640, 24, 0, 14, 64),
	DEATH_KNELL  (SpellKind.ASSAULT, SpellTier.MYTHIC, 0x9CCB8A, 45, 760, 20, 0, 10, 38),
	COLOSSUS     (SpellKind.ASSAULT, SpellTier.MYTHIC, 0xFF7B3A, 40, 900, 26, 0, 6, 24),
	STANDSTILL   (SpellKind.ASSAULT, SpellTier.MYTHIC, 0xE6C878, 45, 1000, 24, 0, 4, 0),
	HEAVENFALL   (SpellKind.ASSAULT, SpellTier.MYTHIC, 0xFFA23C, 50, 1100, 32, 6, 14, 40),
	// These use something up: see Props.
	FIRE_EATER   (SpellKind.ASSAULT, SpellTier.LEGENDARY, 0xFF5A1E, 40, 380, 42, 28, 14, 48),
	SALT_CIRCLE  (SpellKind.WARD,    SpellTier.RARE, 0xF2F0FF, 15, 280, 6, 0, 6, 0),
	BOTTLED_SPELL(SpellKind.WARD,    SpellTier.RARE, 0x8FE0C8, 12, 130, 2, 13, 11, 0),
	TRUE_NAME    (SpellKind.ASSAULT, SpellTier.EPIC, 0xE8D8A0, 30, 360, 18, 0, 10, 20),
	LAST_CANDLE  (SpellKind.WARD,    SpellTier.EPIC, 0xFFC870, 30, 560, 9, 0, 6, 0),
	WINGS_OF_WAX (SpellKind.MOTION,  SpellTier.RARE, 0xFFE9B8, 20, 300, 5, 0, 5, 0),
	BAD_PENNY    (SpellKind.ASSAULT, SpellTier.COMMON, 0xFFCE4A, 12, 60, 7, 0, 8, 26),
	SPILT_INK    (SpellKind.ASSAULT, SpellTier.COMMON, 0x7A78D8, 18, 150, 8, 0, 9, 9),
	// One for each School, paid for with a full meter instead of mana.
	LIVING_FLAME (SpellKind.ASSAULT, SpellTier.ULTIMATE, 0xFF6A2A, 0, 0, 18, 0, 8, 0),
	LIGHTS_OUT   (SpellKind.ASSAULT, SpellTier.ULTIMATE, 0x8A6CFF, 0, 0, 18, 0, 6, 0),
	STOLEN_HOUR  (SpellKind.ASSAULT, SpellTier.ULTIMATE, 0xE6C060, 0, 0, 18, 0, 6, 0),
	FULL_DECK    (SpellKind.ASSAULT, SpellTier.ULTIMATE, 0x4FD08A, 0, 0, 16, 0, 6, 0),
	// The dark arts. Each adds a little corruption every time it is cast.
	FLAY         (SpellKind.ASSAULT, SpellTier.FORBIDDEN, 0x9ADCE8, 28, 420, 15, 0, 14, 6),
	BLOOD_PUPPET (SpellKind.ASSAULT, SpellTier.FORBIDDEN, 0xE0202C, 28, 400, 16, 0, 10, 16),
	BLACK_MASS   (SpellKind.ASSAULT, SpellTier.FORBIDDEN, 0x8A2A3C, 32, 620, 20, 0, 8, 14),
	DEVOUR       (SpellKind.WARD,    SpellTier.FORBIDDEN, 0xFF7A2A, 12, 170, 3, 14, 12, 0),
	LAST_RITES   (SpellKind.ASSAULT, SpellTier.FORBIDDEN, 0xF0E0B0, 40, 1100, 28, 0, 12, 14),
	// Given with a vow, and only for as long as it is kept. The last is Michael's to give.
	LANCE_OF_DAWN(SpellKind.ASSAULT, SpellTier.HALLOWED, 0xFFD86A, 20, 170, 9, 8, 15, 9),
	HAND_OF_GRACE(SpellKind.MOTION,  SpellTier.HALLOWED, 0xA8F0D8, 20, 300, 6, 0, 8, 24),
	STAND_FAST   (SpellKind.WARD,    SpellTier.HALLOWED, 0xFF9A6A, 24, 380, 5, 0, 6, 0),
	SILENT_PRAYER(SpellKind.WARD,    SpellTier.HALLOWED, 0xB8C8FF, 16, 260, 4, 0, 8, 0),
	OPEN_HANDS   (SpellKind.ASSAULT, SpellTier.HALLOWED, 0xF4F0E6, 24, 340, 12, 0, 9, 24),
	ARCHANGELS_SWORD(SpellKind.ASSAULT, SpellTier.HALLOWED, 0xFFB84A, 36, 800, 18, 0, 14, 7);

	public static final Spell[] ALL = values();
	/** Commonest first, for lists. */
	/** The ones that can be learnt from a scroll: everything but the Mythics. */
	public static final List<Spell> LEARNABLE = java.util.Arrays.stream(ALL).filter(spell -> !spell.needsRelic() && !spell.isUltimate() && !spell.isGiven()).toList();
	public static final List<Spell> BY_TIER = java.util.Arrays.stream(ALL).filter(spell -> !spell.isUltimate()).sorted(java.util.Comparator.comparing(spell -> spell.tier)).toList();

	public final SpellKind kind;
	public final SpellTier tier;
	public final int colour;
	public final int mana;
	public final int cooldown;
	public final int windup;
	public final int active;
	public final int recovery;
	public final double range;

	Spell(SpellKind kind, SpellTier tier, int colour, int mana, int cooldown, int windup, int active, int recovery, double range) {
		this.kind = kind;
		this.tier = tier;
		this.colour = colour;
		this.mana = Math.round(mana * tier.power);
		this.cooldown = Math.round(cooldown * tier.wait);
		this.windup = windup;
		this.active = active;
		this.recovery = recovery;
		this.range = range;
	}

	/** Whether it can only be cast from a relic. */
	public boolean needsRelic() {
		return tier == SpellTier.MYTHIC;
	}

	/** Whether it belongs to a {@link School} and costs a full meter. */
	public boolean isUltimate() {
		return tier == SpellTier.ULTIMATE;
	}

	/** Whether it is one of the dark arts, which can't be learnt from any scroll. */
	public boolean isDark() {
		return tier == SpellTier.FORBIDDEN;
	}

	/** Whether it comes with a {@link Vow}. */
	public boolean isHoly() {
		return tier == SpellTier.HALLOWED;
	}

	/** Whether it has to be given to you, by one side or the other. */
	public boolean isGiven() {
		return isDark() || isHoly();
	}

	public int totalTicks() {
		return windup + active + recovery;
	}

	/** How much bigger a spell of this level is than a common one, for spells with a size. */
	public static float size(int level) {
		return 1 + 0.16F * (level - 1);
	}

	/** Ticks from pressing the key to the earliest moment it can hurt someone. Drives the threat indicator. */
	public int ticksToImpact() {
		return switch (this) {
			case SKYBREAKER -> SpellActions.SKY_STRIKE_TICK;
			case RIFT_STRIKE -> windup + SpellActions.KICK_TRAVEL_TICKS;
			case SOUL_SWARM -> windup + 14;
			case SCARLET_CHAINS -> windup + 7;
			case FROST_FANGS -> windup + 8;
			case VOID_STAR -> windup + 30;
			case EMERALD_FIST -> windup + 6;
			case SPECTRAL_BLADES -> windup + 5;
			case METEOR_DIVE -> windup + 6;
			case TITANS_RISE -> windup + 2;
			case REAPERS_CRESCENT -> windup + 5;
			case SUNSPEAR -> windup + 3;
			case GRAVE_HANDS -> windup + 12;
			case PHOENIX_RISE -> windup + 1;
			case MOON_CHAKRAM -> windup + 5;
			case TIDEBREAKER -> windup + 8;
			case WILL_O_WISPS -> windup + 15;
			case THORN_CIRCLE -> windup + 13;
			case DAMOCLES -> windup + 45;
			case THOUSAND_HANDS -> windup + 3;
			case UPSIDE_DOWN -> windup + 15;
			case SHADOW_HOUNDS -> windup + 18;
			case STARFALL -> windup + 11;
			case WORLDSPLITTER -> windup + 4;
			case WILD_HUNT -> windup + 12;
			case DEATH_KNELL -> windup + 17;
			case COLOSSUS -> windup + 14;
			case STANDSTILL -> windup + 1;
			case HEAVENFALL -> windup + 25;
			case FIRE_EATER -> windup + 1;
			case BAD_PENNY -> windup + 4;
			case LANCE_OF_DAWN -> windup + 2;
			case OPEN_HANDS -> windup + 10;
			case ARCHANGELS_SWORD -> windup + 1;
			default -> windup;
		};
	}

	/** Where it hits, or null if there is nothing to block. */
	public Height height() {
		if (kind != SpellKind.ASSAULT) {
			return this == SHADOW_SWIM ? Height.LOW : null;
		}
		return switch (this) {
			case SPECTRAL_BLADES, SUNSPEAR, MOON_CHAKRAM, RIFT_STRIKE -> Height.HIGH;
			case FROST_FANGS, REAPERS_CRESCENT, GRAVE_HANDS, TIDEBREAKER, TITANS_RISE, THORN_CIRCLE, SHADOW_HOUNDS, DEATH_KNELL -> Height.LOW;
			case METEOR_DIVE, SKYBREAKER, DAMOCLES, STARFALL, COLOSSUS, WORLDSPLITTER, UPSIDE_DOWN, HEAVENFALL -> Height.OVERHEAD;
			case PUPPET_STRINGS, STASIS, SYMPATHY, INNER_SANCTUM, STANDSTILL, FIRE_EATER, TRUE_NAME, LIVING_FLAME, LIGHTS_OUT, STOLEN_HOUR, BLOOD_PUPPET, BLACK_MASS, LAST_RITES -> null;
			case ARCHANGELS_SWORD -> Height.LOW;
			default -> Height.MID;
		};
	}

	/** Spells that answer this one. Moving out of the way works against all of them too. */
	public List<Spell> counters() {
		return switch (this) {
			case SOUL_SWARM -> List.of(OSSUARY_WALL, MIRROR_WARD, GALE_BURST);
			case SKYBREAKER -> List.of(ZENITH_AEGIS, GALE_BURST, BLINK);
			case RIFT_STRIKE, EMBER_LASH -> List.of(MIRROR_WARD, BLINK);
			case SCARLET_CHAINS -> List.of(OSSUARY_WALL, MIRROR_WARD, BLINK);
			case FROST_FANGS -> List.of(OSSUARY_WALL, MIRROR_WARD);
			case VOID_STAR -> List.of(GALE_BURST, EMBER_LASH, OSSUARY_WALL);
			case GALE_BURST -> List.of(OSSUARY_WALL, MIRROR_WARD);
			case OSSUARY_WALL -> List.of(EMBER_LASH, SKYBREAKER, RIFT_STRIKE);
			case ZENITH_AEGIS -> List.of(RIFT_STRIKE, FROST_FANGS, EMBER_LASH);
			case MIRROR_WARD -> List.of(ASTRAL_PALM, SKYBREAKER, RIFT_STRIKE);
			case BLINK -> List.of(SOUL_SWARM, FROST_FANGS);
			case TITANS_RISE -> List.of(BLINK, DAWNFLARE);
			case METEOR_DIVE -> List.of(MIRROR_WARD, ZENITH_AEGIS, BLINK);
			case SPECTRAL_BLADES -> List.of(MIRROR_WARD, OSSUARY_WALL, STASIS);
			case EMERALD_FIST -> List.of(MIRROR_WARD, OSSUARY_WALL, BLINK);
			case DAWNFLARE -> List.of(SPECTRAL_BLADES, VOID_STAR);
			case PHANTOM_DOUBLE -> List.of(GALE_BURST, SPECTRAL_BLADES);
			case STASIS -> List.of(BLINK, DAWNFLARE);
			case WYRMFIRE -> List.of(OSSUARY_WALL, MIRROR_WARD, BLINK);
			case REAPERS_CRESCENT -> List.of(MIRROR_WARD, OSSUARY_WALL, BLINK);
			case SUNSPEAR -> List.of(MIRROR_WARD, BOTTLED_SPELL, OSSUARY_WALL, RAVEN_FORM);
			case ASTRAL_PALM -> List.of(BLINK, GALE_BURST, RAVEN_FORM);
			case GRAVE_HANDS -> List.of(BLINK, RAVEN_FORM, DAWNFLARE);
			case RAVEN_FORM -> List.of(GALE_BURST, GRAVE_HANDS);
			case BORROWED_TIME -> List.of(GRAVE_HANDS, WILL_O_WISPS);
			case PHOENIX_RISE -> List.of(MIRROR_WARD, BLINK);
			case MOON_CHAKRAM -> List.of(MIRROR_WARD, OSSUARY_WALL, STONE_FORM);
			case TIDEBREAKER -> List.of(OSSUARY_WALL, MIRROR_WARD, GOLDEN_THREAD);
			case WILL_O_WISPS -> List.of(DAWNFLARE, BLINK, RAVEN_FORM);
			case STONE_FORM -> List.of(ASTRAL_PALM, WILL_O_WISPS, UNMAKING);
			case ORBIT_WARDS -> List.of(SOUL_SWARM, SPECTRAL_BLADES, THOUSAND_HANDS);
			case GOLDEN_THREAD -> List.of(PHOENIX_RISE, GALE_BURST);
			case TRADING_PLACES -> List.of(MIRROR_WARD, PHOENIX_RISE);
			case HUSH -> List.of(MIRROR_WARD, OSSUARY_WALL, BLINK);
			case THORN_CIRCLE -> List.of(BLINK, RAVEN_FORM, DAWNFLARE);
			case DAMOCLES -> List.of(ZENITH_AEGIS, BLINK, STONE_FORM);
			case THOUSAND_HANDS -> List.of(MIRROR_WARD, STONE_FORM, BLINK);
			case COUNTERSPELL -> List.of(EMBER_LASH, PHOENIX_RISE);
			case SHADOW_SWIM -> List.of(FROST_FANGS, GRAVE_HANDS, TIDEBREAKER);
			case ECHO_OF_PAIN, SYMPATHY -> List.of(MIRROR_WARD, OSSUARY_WALL, DAWNFLARE);
			case UPSIDE_DOWN -> List.of(BLINK, RAVEN_FORM, GOLDEN_THREAD);
			case PUPPET_STRINGS -> List.of(MIRROR_WARD, OSSUARY_WALL, DAWNFLARE);
			case SANCTUARY -> List.of(UNMAKING, WILL_O_WISPS, THORN_CIRCLE);
			case SHADOW_HOUNDS -> List.of(OSSUARY_WALL, MIRROR_WARD, STONE_FORM);
			case DOORWAYS -> List.of(WILL_O_WISPS, GRAVE_HANDS);
			case STARFALL -> List.of(ZENITH_AEGIS, SHADOW_SWIM, BLINK);
			case UNMAKING -> List.of(BLINK, RAVEN_FORM, COUNTERSPELL);
			case INNER_SANCTUM -> List.of(COUNTERSPELL, HUSH, BLINK);
			case WORLDSPLITTER -> List.of(ZENITH_AEGIS, BLINK, COUNTERSPELL);
			case WILD_HUNT -> List.of(OSSUARY_WALL, MIRROR_WARD, BLINK);
			case DEATH_KNELL -> List.of(DAWNFLARE, MIRROR_WARD, RAVEN_FORM);
			case COLOSSUS -> List.of(UNMAKING, ZENITH_AEGIS, BLINK);
			case STANDSTILL -> List.of(MIRROR_WARD, COUNTERSPELL, HUSH);
			case HEAVENFALL -> List.of(ZENITH_AEGIS, COUNTERSPELL, BLINK);
			case FIRE_EATER -> List.of(COUNTERSPELL, BLINK, HUSH);
			case SALT_CIRCLE -> List.of(TIDEBREAKER, GALE_BURST, UNMAKING);
			case BOTTLED_SPELL -> List.of(ASTRAL_PALM, UNMAKING);
			case TRUE_NAME -> List.of(MIRROR_WARD, COUNTERSPELL, HUSH);
			case LAST_CANDLE -> List.of(GALE_BURST, TIDEBREAKER, BLINK);
			case WINGS_OF_WAX -> List.of(EMBER_LASH, SUNSPEAR, SPECTRAL_BLADES);
			case BAD_PENNY -> List.of(MIRROR_WARD, OSSUARY_WALL, BOTTLED_SPELL);
			case SPILT_INK -> List.of(MIRROR_WARD, OSSUARY_WALL, BLINK);
			case LIVING_FLAME -> List.of(COUNTERSPELL, TIDEBREAKER, HUSH);
			case LIGHTS_OUT -> List.of(COUNTERSPELL, DAWNFLARE, BLINK);
			case STOLEN_HOUR -> List.of(COUNTERSPELL, HUSH, BLINK);
			case FULL_DECK -> List.of(COUNTERSPELL, OSSUARY_WALL, MIRROR_WARD);
			case FLAY -> List.of(MIRROR_WARD, OSSUARY_WALL, BLINK);
			case HAND_OF_GRACE -> List.of(MIRROR_WARD, COUNTERSPELL);
			case STAND_FAST -> List.of(WILL_O_WISPS, SUNSPEAR, VOID_STAR);
			case SILENT_PRAYER -> List.of(EMBER_LASH, ASTRAL_PALM, RIFT_STRIKE);
			case LANCE_OF_DAWN -> List.of(MIRROR_WARD, OSSUARY_WALL, BLINK);
			case OPEN_HANDS -> List.of(OSSUARY_WALL, MIRROR_WARD, ORBIT_WARDS);
			case ARCHANGELS_SWORD -> List.of(MIRROR_WARD, TITANS_RISE, BLINK);
			case BLOOD_PUPPET -> List.of(MIRROR_WARD, OSSUARY_WALL, COUNTERSPELL);
			case BLACK_MASS -> List.of(DAWNFLARE, COUNTERSPELL, BLINK);
			case DEVOUR -> List.of(ASTRAL_PALM, FIRE_EATER, UNMAKING);
			case LAST_RITES -> List.of(MIRROR_WARD, COUNTERSPELL, HUSH);
		};
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return Component.translatable("spell.projectmagus." + id());
	}

	public Component text(String part) {
		return Component.translatable("spell.projectmagus." + id() + "." + part);
	}

	public Identifier icon() {
		return ProjectMagus.id("textures/spell/" + id() + ".png");
	}

	public static Spell byId(String id) {
		for (Spell spell : ALL) {
			if (spell.id().equals(id)) {
				return spell;
			}
		}
		return null;
	}

	public static Spell byIndex(int index) {
		return index >= 0 && index < ALL.length ? ALL[index] : null;
	}
}
