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
	EMERALD_FIST (SpellKind.ASSAULT, SpellTier.EPIC, 0x35E070, 30, 160, 14, 0, 12, 16),
	DAWNFLARE    (SpellKind.WARD, SpellTier.EPIC,    0xFFF8DC, 40, 400, 4, 11, 6, 0),
	PHANTOM_DOUBLE(SpellKind.MOTION, SpellTier.RARE, 0x8FA6D8, 25, 240, 0, 2, 2, 0),
	STASIS       (SpellKind.ASSAULT, SpellTier.EPIC, 0xB8FF3A, 30, 260, 8, 0, 6, 16),
	WYRMFIRE     (SpellKind.ASSAULT, SpellTier.LEGENDARY, 0xFF3D8C, 40, 260, 14, 30, 8, 10),
	REAPERS_CRESCENT(SpellKind.ASSAULT, SpellTier.COMMON, 0xD4143C, 25, 100, 11, 0, 9, 18),
	SUNSPEAR     (SpellKind.ASSAULT, SpellTier.EPIC, 0xFFE45C, 30, 130, 9, 0, 11, 30),
	ASTRAL_PALM  (SpellKind.ASSAULT, SpellTier.RARE, 0x9AD0FF, 20, 140, 8, 0, 16, 3.4),
	GRAVE_HANDS  (SpellKind.ASSAULT, SpellTier.RARE, 0xA8C090, 30, 220, 9, 0, 7, 16),
	RAVEN_FORM   (SpellKind.MOTION, SpellTier.EPIC,  0x6A6F9A, 30, 200, 0, 14, 3, 0),
	BORROWED_TIME(SpellKind.MOTION, SpellTier.LEGENDARY,  0xE08BFF, 35, 400, 4, 0, 4, 0);

	public static final Spell[] ALL = values();
	/** Commonest first, for lists. */
	public static final List<Spell> BY_TIER = java.util.Arrays.stream(ALL).sorted(java.util.Comparator.comparing(spell -> spell.tier)).toList();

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
			default -> windup;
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
			case SUNSPEAR -> List.of(MIRROR_WARD, OSSUARY_WALL, RAVEN_FORM);
			case ASTRAL_PALM -> List.of(BLINK, GALE_BURST, RAVEN_FORM);
			case GRAVE_HANDS -> List.of(BLINK, RAVEN_FORM, DAWNFLARE);
			case RAVEN_FORM -> List.of(GALE_BURST, GRAVE_HANDS);
			case BORROWED_TIME -> List.of(GRAVE_HANDS, VOID_STAR);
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
