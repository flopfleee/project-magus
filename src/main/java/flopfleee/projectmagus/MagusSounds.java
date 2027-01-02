package flopfleee.projectmagus;

import flopfleee.projectmagus.magic.Spell;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

public final class MagusSounds {
	public static final SoundEvent SOUL_SUMMON = register("soul_summon");
	public static final SoundEvent SOUL_RELEASE = register("soul_release");
	public static final SoundEvent SOUL_HIT = register("soul_hit");
	public static final SoundEvent WALL_RISE = register("wall_rise");
	public static final SoundEvent WALL_BITE = register("wall_bite");
	public static final SoundEvent WALL_CRUMBLE = register("wall_crumble");
	public static final SoundEvent STORM_LEAP = register("storm_leap");
	public static final SoundEvent STORM_CHARGE = register("storm_charge");
	public static final SoundEvent STORM_STRIKE = register("storm_strike");
	public static final SoundEvent AEGIS_RAISE = register("aegis_raise");
	public static final SoundEvent AEGIS_ABSORB = register("aegis_absorb");
	public static final SoundEvent RIFT_OPEN = register("rift_open");
	public static final SoundEvent RIFT_STEP = register("rift_step");
	public static final SoundEvent KICK_IMPACT = register("kick_impact");
	public static final SoundEvent MIRROR_RAISE = register("mirror_raise");
	public static final SoundEvent MIRROR_PARRY = register("mirror_parry");
	public static final SoundEvent CHAIN_CAST = register("chain_cast");
	public static final SoundEvent CHAIN_BIND = register("chain_bind");
	public static final SoundEvent LASH_CRACK = register("lash_crack");
	public static final SoundEvent GALE_BURST = register("gale_burst");
	public static final SoundEvent FROST_CREEP = register("frost_creep");
	public static final SoundEvent FROST_SHATTER = register("frost_shatter");
	public static final SoundEvent VOID_HUM = register("void_hum");
	public static final SoundEvent VOID_COLLAPSE = register("void_collapse");
	public static final SoundEvent BLINK = register("blink");
	public static final SoundEvent FIZZLE = register("fizzle");
	public static final SoundEvent LEARN = register("learn");
	public static final SoundEvent VOW_SWORN = register("vow_sworn");
	public static final SoundEvent VOW_BREAK = register("vow_break");
	public static final SoundEvent VOW_BELL = register("vow_bell");
	public static final SoundEvent DAWN_CHOIR = register("dawn_choir");
	public static final SoundEvent HEAVEN_CALL = register("heaven_call");
	public static final SoundEvent CHALK = register("chalk");
	public static final SoundEvent FORGE_TAKE = register("forge_take");
	public static final SoundEvent FORGE_LIGHT = register("forge_light");
	public static final SoundEvent FORGE_BELLOWS = register("forge_bellows");
	public static final SoundEvent FORGE_SAND = register("forge_sand");
	public static final SoundEvent FORGE_POUR = register("forge_pour");
	public static final SoundEvent FORGE_BREAK = register("forge_break");
	public static final SoundEvent FORGE_HEARTH = register("forge_hearth");
	public static final SoundEvent FORGE_CLANG = register("forge_clang");
	public static final SoundEvent FORGE_QUENCH = register("forge_quench");
	public static final SoundEvent KILN_OPEN = register("kiln_open");
	public static final SoundEvent HOUND_GROWL = register("hound_growl");
	public static final SoundEvent METAL_GROAN = register("metal_groan");
	public static final SoundEvent METAL_HURT = register("metal_hurt");
	public static final SoundEvent VOLCANO_RUMBLE = register("volcano_rumble");
	public static final SoundEvent VOLCANO_ERUPT = register("volcano_erupt");
	public static final SoundEvent LAVA_BOMB = register("lava_bomb");
	public static final SoundEvent BOMB_LAND = register("bomb_land");
	public static final SoundEvent FIRST_STEP = register("first_step");
	public static final SoundEvent FIRST_SLAM = register("first_slam");
	public static final SoundEvent FIRST_GROAN = register("first_groan");
	public static final SoundEvent FIRST_CRACK = register("first_crack");
	public static final SoundEvent FIRST_CORE = register("first_core");
	public static final SoundEvent FIRST_DEATH = register("first_death");
	public static final SoundEvent TANK_DUMP = register("tank_dump");
	public static final SoundEvent VENT_BLOW = register("vent_blow");
	public static final SoundEvent CINDER_CHANT = register("cinder_chant");
	public static final SoundEvent CINDER_BOLT = register("cinder_bolt");
	public static final SoundEvent CINDER_BURST = register("cinder_burst");
	public static final SoundEvent CINDER_HURT = register("cinder_hurt");
	public static final SoundEvent CINDER_DEATH = register("cinder_death");
	public static final SoundEvent CROSSING_OPEN = register("crossing_open");
	public static final SoundEvent CROSSING_AIR = register("crossing_air");
	public static final SoundEvent DOOR_STEP = register("door_step");
	public static final SoundEvent PENNY = register("penny");
	public static final SoundEvent CARD_FLIP = register("card_flip");
	public static final SoundEvent PAPER = register("paper");
	public static final SoundEvent MARKET_MURMUR = register("market_murmur");
	public static final SoundEvent FOOTPAD_SNICKER = register("footpad_snicker");
	public static final SoundEvent FOOTPAD_HURT = register("footpad_hurt");
	public static final SoundEvent TROLL_GRUMBLE = register("troll_grumble");
	public static final SoundEvent CHAIN_RATTLE = register("chain_rattle");
	public static final SoundEvent SEAL_SLAM = register("seal_slam");
	public static final SoundEvent QUILL_SCRATCH = register("quill_scratch");
	public static final SoundEvent QUILL_HIT = register("quill_hit");
	public static final SoundEvent COLLECTOR_REACH = register("collector_reach");
	public static final SoundEvent COLLECTOR_SWING = register("collector_swing");
	public static final SoundEvent COLLECTOR_HURT = register("collector_hurt");
	public static final SoundEvent COLLECTOR_GONE = register("collector_gone");
	public static final SoundEvent CLOCK_TICK = register("clock_tick");
	public static final SoundEvent RISEN_WAKE = register("risen_wake");
	public static final SoundEvent RISEN_CLAW = register("risen_claw");
	public static final SoundEvent RISEN_SPLIT = register("risen_split");
	public static final SoundEvent STAR_LAND = register("star_land");
	public static final SoundEvent WORLD_TURN = register("world_turn");
	public static final SoundEvent LIGHTS_OFF = register("lights_off");
	public static final SoundEvent LIGHTS_ON = register("lights_on");
	public static final SoundEvent RISEN_GONE = register("risen_gone");
	public static final SoundEvent HOUR_OPEN = register("hour_open");
	public static final SoundEvent HOUR_AIR = register("hour_air");
	public static final SoundEvent HOUR_START = register("hour_start");
	public static final SoundEvent HOUR_STOP = register("hour_stop");
	public static final SoundEvent CLOCK_STRIKE = register("clock_strike");
	public static final SoundEvent ECHO_SIGH = register("echo_sigh");
	public static final SoundEvent HOURGUARD_HURT = register("hourguard_hurt");
	public static final SoundEvent MAUL_SWING = register("maul_swing");
	public static final SoundEvent MAUL_LAND = register("maul_land");
	public static final SoundEvent NUMERAL = register("numeral");
	public static final SoundEvent KING_SIGH = register("king_sigh");
	public static final SoundEvent KING_WIND = register("king_wind");
	public static final SoundEvent KING_HURT = register("king_hurt");
	public static final SoundEvent GATE_OPENS = register("gate_opens");
	public static final SoundEvent GLOAM_OPEN = register("gloam_open");
	public static final SoundEvent GLOAM_AIR = register("gloam_air");
	public static final SoundEvent HUNT_HORN = register("hunt_horn");
	public static final SoundEvent HOOVES = register("hooves");
	public static final SoundEvent STAG_SNORT = register("stag_snort");
	public static final SoundEvent DUSK_GROWL = register("dusk_growl");
	public static final SoundEvent DUSK_HURT = register("dusk_hurt");
	public static final SoundEvent NIGHTMARE_SCREAM = register("nightmare_scream");
	public static final SoundEvent NIGHTMARE_HURT = register("nightmare_hurt");
	public static final SoundEvent MOTH_WINGS = register("moth_wings");
	public static final SoundEvent WHALE_SONG = register("whale_song");
	public static final SoundEvent WHALE_CREAK = register("whale_creak");
	public static final SoundEvent WHALE_DIVE = register("whale_dive");
	public static final SoundEvent WHALE_HURT = register("whale_hurt");
	public static final SoundEvent WHALE_GONE = register("whale_gone");
	public static final SoundEvent HUSH_WHISPER = register("hush_whisper");
	public static final SoundEvent HUSH_HURT = register("hush_hurt");
	public static final SoundEvent NET_LAND = register("net_land");
	public static final SoundEvent MOONBEAM = register("moonbeam");
	public static final SoundEvent DUSK_ARROW = register("dusk_arrow");
	public static final SoundEvent DUSK_ARROW_HIT = register("dusk_arrow_hit");
	public static final SoundEvent TRACK_FOUND = register("track_found");
	public static final SoundEvent LOOM_STRING = register("loom_string");
	public static final SoundEvent LOOM_SHUTTLE = register("loom_shuttle");
	public static final SoundEvent LANTERN_LIT = register("lantern_lit");
	public static final SoundEvent VAYLE_HUM = register("vayle_hum");
	public static final SoundEvent VAYLE_LULLABY = register("vayle_lullaby");
	public static final SoundEvent VAYLE_HURT = register("vayle_hurt");
	public static final SoundEvent VAYLE_GONE = register("vayle_gone");
	public static final SoundEvent DREAM_POP = register("dream_pop");
	public static final SoundEvent THORNS_RISE = register("thorns_rise");
	public static final SoundEvent KILN_AIR = register("kiln_air");
	public static final SoundEvent MICHAEL_SWING = register("michael_swing");
	public static final SoundEvent MICHAEL_CLANG = register("michael_clang");
	public static final SoundEvent MICHAEL_WINGS = register("michael_wings");
	public static final SoundEvent MICHAEL_SPEAKS = register("michael_speaks");
	public static final SoundEvent MICHAEL_SPEAR = register("michael_spear");
	public static final SoundEvent MICHAEL_BEAM = register("michael_beam");
	public static final SoundEvent MICHAEL_LAND = register("michael_land");
	public static final SoundEvent MICHAEL_YIELD = register("michael_yield");
	public static final SoundEvent CITY_BREAK = register("city_break");

	public static final SoundEvent WALL_SLAM = register("wall_slam");
	public static final SoundEvent CHAIN_HURL = register("chain_hurl");
	public static final SoundEvent TITAN_RUMBLE = register("titan_rumble");
	public static final SoundEvent TITAN_ERUPT = register("titan_erupt");
	public static final SoundEvent DIVE_FALL = register("dive_fall");
	public static final SoundEvent DIVE_IMPACT = register("dive_impact");
	public static final SoundEvent BLADE_SUMMON = register("blade_summon");
	public static final SoundEvent BLADE_THROW = register("blade_throw");
	public static final SoundEvent BLADE_HIT = register("blade_hit");
	public static final SoundEvent FIST_FORM = register("fist_form");
	public static final SoundEvent FIST_PUNCH = register("fist_punch");
	public static final SoundEvent DAWN_BURST = register("dawn_burst");
	public static final SoundEvent DOUBLE_VEIL = register("double_veil");
	public static final SoundEvent DOUBLE_BURST = register("double_burst");
	public static final SoundEvent STASIS_OPEN = register("stasis_open");
	public static final SoundEvent WYRM_RISE = register("wyrm_rise");
	public static final SoundEvent WYRM_BREATH = register("wyrm_breath");

	public static final SoundEvent CRESCENT_SWING = register("crescent_swing");
	public static final SoundEvent CRESCENT_HIT = register("crescent_hit");
	public static final SoundEvent SPEAR_FORM = register("spear_form");
	public static final SoundEvent SPEAR_THROW = register("spear_throw");
	public static final SoundEvent SPEAR_STRIKE = register("spear_strike");
	public static final SoundEvent PALM_CHARGE = register("palm_charge");
	public static final SoundEvent PALM_STRIKE = register("palm_strike");
	public static final SoundEvent GRAVE_STIR = register("grave_stir");
	public static final SoundEvent GRAVE_GRAB = register("grave_grab");
	public static final SoundEvent RAVEN_BURST = register("raven_burst");
	public static final SoundEvent RAVEN_RETURN = register("raven_return");
	public static final SoundEvent REWIND = register("rewind");

	public static final SoundEvent RITUAL_CHANT = register("ritual_chant");
	public static final SoundEvent RITUAL_OFFERING = register("ritual_offering");
	public static final SoundEvent RITUAL_WARNING = register("ritual_warning");
	public static final SoundEvent RITUAL_BINDING = register("ritual_binding");
	public static final SoundEvent RITUAL_DONE = register("ritual_done");
	public static final SoundEvent RITUAL_FAIL = register("ritual_fail");

	public static final SoundEvent STRIKE_SWING = register("strike_swing");
	public static final SoundEvent STRIKE_HIT = register("strike_hit");
	public static final SoundEvent STRIKE_HEAVY = register("strike_heavy");
	public static final SoundEvent STRIKE_GUARD = register("strike_guard");
	public static final SoundEvent BREAKER = register("breaker");

	public static final SoundEvent CLASH = register("clash");
	public static final SoundEvent CLASH_WIN = register("clash_win");

	public static final SoundEvent DARK_CAST = register("dark_cast");
	public static final SoundEvent DARK_REND = register("dark_rend");
	public static final SoundEvent DARK_STITCH = register("dark_stitch");
	public static final SoundEvent DARK_SHUT = register("dark_shut");
	public static final SoundEvent DARK_STARS = register("dark_stars");
	public static final SoundEvent DARK_SHADE = register("dark_shade");
	public static final SoundEvent DARK_BOLT = register("dark_bolt");
	public static final SoundEvent DARK_SINK = register("dark_sink");
	public static final SoundEvent DARK_VEIL = register("dark_veil");
	public static final SoundEvent DARK_EYE = register("dark_eye");
	public static final SoundEvent DARK_EYE_OPEN = register("dark_eye_open");
	public static final SoundEvent DARK_SUN = register("dark_sun");
	public static final SoundEvent DARK_SUN_LAND = register("dark_sun_land");
	public static final SoundEvent GOD_RISE = register("god_rise");
	public static final SoundEvent GOD_ROAR = register("god_roar");
	public static final SoundEvent GOD_WHISPER = register("god_whisper");
	public static final SoundEvent GOD_LIMB = register("god_limb");
	public static final SoundEvent GOD_GAZE = register("god_gaze");
	public static final SoundEvent GOD_INHALE = register("god_inhale");
	public static final SoundEvent GOD_SNAP = register("god_snap");
	public static final SoundEvent GOD_DEVOUR = register("god_devour");
	public static final SoundEvent GOD_HURT = register("god_hurt");
	public static final SoundEvent GOD_DEATH = register("god_death");

	public static final SoundEvent HELL_CHANT = register("hell_chant");
	public static final SoundEvent HELL_WHISPER = register("hell_whisper");
	public static final SoundEvent HELL_CLAIM = register("hell_claim");
	public static final SoundEvent BLOOD_DRAW = register("blood_draw");
	public static final SoundEvent HELL_DRAG = register("hell_drag");
	public static final SoundEvent SOULS_FREE = register("souls_free");
	public static final SoundEvent TOTEM_LAUGH = register("totem_laugh");
	public static final SoundEvent TOTEM_BREAK = register("totem_break");
	public static final SoundEvent DUKE_ROAR = register("duke_roar");
	public static final SoundEvent DUKE_LAUGH = register("duke_laugh");
	public static final SoundEvent DUKE_HURT = register("duke_hurt");
	public static final SoundEvent DUKE_DEATH = register("duke_death");
	public static final SoundEvent DUKE_HEART = register("duke_heart");
	public static final SoundEvent DUKE_STEP = register("duke_step");
	public static final SoundEvent DUKE_SWORD = register("duke_sword");
	public static final SoundEvent DUKE_SPLIT = register("duke_split");
	public static final SoundEvent DUKE_CHAIN = register("duke_chain");
	public static final SoundEvent DUKE_FIRE = register("duke_fire");
	public static final SoundEvent DUKE_ROCK = register("duke_rock");
	public static final SoundEvent DUKE_FLOOR = register("duke_floor");
	public static final SoundEvent DEMON_SHRIEK = register("demon_shriek");
	public static final SoundEvent SOUL_TEAR = register("soul_tear");

	private static final Map<String, SoundEvent> BY_SPELL = new HashMap<>();

	static {
		for (Spell spell : Spell.ALL) {
			if (spell.ordinal() >= Spell.PHOENIX_RISE.ordinal()) {
				BY_SPELL.put(spell.id(), register(spell.id()));
				BY_SPELL.put(spell.id() + "_hit", register(spell.id() + "_hit"));
			}
		}
	}

	/** The newer spells each have two sounds named after them: one for casting, one for when it does its thing. */
	public static SoundEvent of(Spell spell, boolean hit) {
		return spell == null ? null : BY_SPELL.get(spell.id() + (hit ? "_hit" : ""));
	}

	/** Dev feature: the capture test listens here so it can rebuild the duel's soundtrack. */
	public static Consumer<Played> devListener;

	public record Played(long gameTime, String name, Vec3 pos, float volume, float pitch) {
	}

	private MagusSounds() {
	}

	private static SoundEvent register(String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, ProjectMagus.id(name), SoundEvent.createVariableRangeEvent(ProjectMagus.id(name)));
	}

	public static void play(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch) {
		if (sound == null) {
			return; // whoever was casting it has been interrupted by their own spell
		}
		level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
		if (devListener != null) {
			devListener.accept(new Played(level.getGameTime(), sound.location().getPath(), pos, volume, pitch));
		}
	}

	public static void init() {
	}
}
