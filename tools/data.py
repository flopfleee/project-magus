"""Builds language, recipes, damage types and tags. Run from the project root: python tools/data.py"""
import json, os

from arcana import MYTHICS, ULTIMATES, FORBIDDEN, HALLOWED, SPELLS as ARCANA

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src/main/resources")


def save(path, data):
    path = os.path.join(RES, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(data, open(path, "w"), indent="\t", ensure_ascii=False)


# id: name, description, tell, counter, scroll ingredients, death message
SPELLS = {
    "soul_swarm": ("Soul Swarm", "Ten restless dead circle you, then hunt your target from every side.",
                   "Arms rise and ghosts spiral up for a full second.",
                   "Raise an Ossuary Wall and it eats them. They turn slowly, so a late sidestep works too.",
                   ["minecraft:soul_sand", "minecraft:ghast_tear", "minecraft:soul_lantern"], "was dragged under by %2$s's restless dead", "was dragged under by the restless dead"),
    "ossuary_wall": ("Ossuary Wall", "A wall of snapping skulls. Eats souls, arrows, chains, ice and stars.",
                     "Both fists slam into the floor.",
                     "It has no roof and no back: strike from above, step behind it, or tear it down with Ember Lash.",
                     ["minecraft:bone_block", "minecraft:skeleton_skull", "minecraft:bone_meal"], "", ""),
    "skybreaker": ("Skybreaker", "Leap up and pull a thunderbolt out of the sky. It forks to anyone near by and leaves a burning crater.",
                   "A circle follows you, then stops and turns white. The bolt lands 0.6 seconds later.",
                   "Hold a Zenith Aegis overhead, leave the circle once it locks, or swat them down with Gale Burst.",
                   ["minecraft:lightning_rod", "minecraft:wind_charge", "minecraft:diamond"], "was struck from the sky by %2$s", "was struck from the sky"),
    "zenith_aegis": ("Zenith Aegis", "A golden shield overhead. If it drinks a blast, your next attack hits 35% harder.",
                     "Both arms brace above the head.",
                     "It only covers above. Go low with Frost Fangs, or kick from behind.",
                     ["minecraft:shield", "minecraft:gold_block", "minecraft:amethyst_shard"], "", ""),
    "rift_strike": ("Rift Strike", "Step through a rift behind your target and dropkick them. Chains out of Skybreaker.",
                    "A rift tears open behind you, and you can hear it.",
                    "Turn round and Mirror Ward, or move: the kick can't steer.",
                    ["minecraft:ender_eye", "minecraft:chorus_fruit", "minecraft:obsidian"], "was dropkicked out of nowhere by %2$s", "was dropkicked out of nowhere"),
    "mirror_ward": ("Mirror Ward", "Half a second in which anything hitting your front is thrown back.",
                    "A spinning amber disc in an open palm.",
                    "Bait it out: a missed parry leaves them stuck. Lightning and attacks from behind ignore it.",
                    ["minecraft:copper_block", "minecraft:glass_pane", "minecraft:blaze_powder"], "", ""),
    "scarlet_chains": ("Scarlet Chains", "Catch someone, then look around to drag them. Cast again to throw them. Hitting a wall or the floor hurts.",
                       "A long overarm wind-up with rattling links.",
                       "Sidestep: it flies dead straight. If caught, Blink out or hurt the caster.",
                       ["minecraft:iron_chain", "minecraft:redstone_block", "minecraft:iron_ingot"], "was chained and broken by %2$s", "was chained and broken"),
    "ember_lash": ("Ember Lash", "A whip of fire that sweeps wide, sets alight, and shatters skull walls.",
                   "The arm coils back over the shoulder.",
                   "Stay seven blocks away, or Mirror Ward the crack and leave them reeling.",
                   ["minecraft:blaze_rod", "minecraft:string", "minecraft:magma_cream"], "was lashed to cinders by %2$s", "was lashed to cinders"),
    "gale_burst": ("Gale Burst", "A cone of wind that throws people, scatters souls and turns stars and arrows round.",
                   "Hands gather at the hip as the air rushes in.",
                   "Stand behind an Ossuary Wall, or parry it and send them flying instead.",
                   ["minecraft:breeze_rod", "minecraft:feather", "minecraft:phantom_membrane"], "was blown apart by %2$s", "was blown apart"),
    "frost_fangs": ("Frost Fangs", "A line of ice spikes that races along the ground and slips under an Aegis.",
                    "A knee lifts high before the stomp.",
                    "Jump as it reaches you. Walls stop it as well.",
                    ["minecraft:blue_ice", "minecraft:prismarine_shard", "minecraft:pointed_dripstone"], "was impaled on %2$s's ice", "was impaled on ice"),
    "void_star": ("Void Star", "A slow, hungry star that drags people in, then collapses and takes the ground with it.",
                  "Hands roll a dark orb for most of a second.",
                  "Sprint out early, set it off with an arrow or Ember Lash, or send it back with Gale Burst.",
                  ["minecraft:nether_star", "minecraft:crying_obsidian", "minecraft:echo_shard"], "was swallowed by %2$s's star", "was swallowed by a dying star"),
    "titans_rise": ("Titan's Rise", "Three stone fists burst from the ground, throwing people into the air and tearing up the floor.",
                    "The ground cracks and glows under your feet.",
                    "It locks on early, so step or Blink off the cracks.",
                    ["minecraft:mossy_cobblestone", "minecraft:clay_ball", "minecraft:piston"], "was uppercut by %2$s's titan", "was uppercut by a titan"),
    "meteor_dive": ("Meteor Dive", "Leap, then crash down fist first. Anyone caught in the air gets ridden into the ground.",
                    "A leap with one burning fist raised.",
                    "Raise a Zenith Aegis and they bounce off it, or Mirror Ward them out of the air.",
                    ["minecraft:fire_charge", "minecraft:heavy_core", "minecraft:gunpowder"], "was flattened by %2$s", "was flattened"),
    "spectral_blades": ("Spectral Blades", "Six swords fan out behind you and fly one after another. They keep a falling target up.",
                        "Swords appear one by one behind the shoulders.",
                        "Mirror Ward bats them back, faster each time. Walls and Stasis stop them too.",
                        ["minecraft:iron_sword", "minecraft:quartz", "minecraft:spectral_arrow"], "was skewered by %2$s's blades", "was skewered by spectral blades"),
    "emerald_fist": ("Emerald Fist", "A giant fist of solid light that carries people off, and goes straight through walls.",
                     "A long wind-up punch, glowing green at the hip.",
                     "Mirror Ward sends the whole fist back. An Ossuary Wall stops it, but only just.",
                     ["minecraft:emerald_block", "minecraft:slime_ball", "minecraft:lantern"], "met %2$s's fist", "met a very large fist"),
    "dawnflare": ("Dawnflare", "White light bursts out, throwing everyone back and snuffing out nearby magic. Works while staggered.",
                  "Both arms go up, then down, fast.",
                  "It breaks any combo, but only every 20 seconds. Bait it out, then commit.",
                  ["minecraft:glowstone", "minecraft:beacon", "minecraft:blaze_rod"], "was blinded by %2$s's dawn", "was blinded by the dawn"),
    "phantom_double": ("Phantom Double", "Leave a false self behind and slip away unseen. It shatters on whoever hits it.",
                       "A swirl of smoke, and they stop moving.",
                       "Hit the double from range. Attacking ends the disguise, and armour always shows.",
                       ["minecraft:armor_stand", "minecraft:phantom_membrane", "minecraft:fermented_spider_eye"], "fell for %2$s's double", "fell for a phantom"),
    "stasis": ("Stasis", "A dome where time crawls for your enemies, their spells and their arrows. Yours are unaffected.",
               "A clock face spreads across the floor.",
               "It takes half a second to take hold, so step out. Blink or Dawnflare if you are caught.",
               ["minecraft:clock", "minecraft:honey_block", "minecraft:amethyst_block"], "", ""),
    "wyrmfire": ("Wyrmfire", "An old wyrm looms over your shoulder and breathes fire where you look.",
                 "A dragon's head rises and draws breath.",
                 "Get behind an Ossuary Wall, circle round, or Mirror Ward the fire back down its throat. A solid hit stops it.",
                 ["minecraft:dragon_breath", "minecraft:blaze_powder", "minecraft:magma_block"], "was devoured by %2$s's wyrmfire", "was devoured by wyrmfire"),
    "reapers_crescent": ("Reaper's Crescent", "A wide scythe stroke that leaves the blade and keeps flying, cutting everyone it meets.",
                         "A big sideways wind-up, scythe low.",
                         "It is wide but thin, so jump it. Mirror Ward sends it back.",
                         ["minecraft:iron_hoe", "minecraft:wither_rose", "minecraft:flint"], "was reaped by %2$s", "was reaped"),
    "sunspear": ("Sunspear", "A bolt of raw sunlight, thrown like a javelin. The fastest shot in the book, and it explodes.",
                 "One arm back, light gathering in the fist.",
                 "It flies dead straight. Mirror Ward it, or be moving sideways.",
                 ["minecraft:lightning_rod", "minecraft:sunflower", "minecraft:glowstone_dust"], "was run through by %2$s's sunspear", "was run through by sunlight"),
    "astral_palm": ("Astral Palm", "Strike the soul out of someone. It ignores Mirror Ward, steals mana and leaves them wide open.",
                    "A step in with a glowing open hand.",
                    "It's a grab: a ward won't help. Back off, Blink or Gale Burst. A miss leaves them open.",
                    ["minecraft:phantom_membrane", "minecraft:amethyst_shard", "minecraft:slime_ball"], "had their soul knocked out by %2$s", "lost their soul"),
    "grave_hands": ("Grave Hands", "Dead hands come up through the floor and hold on. They can still fight, but not walk away.",
                    "The ground stirs in a circle.",
                    "Step out, or jump as they rise. Blink and Raven Form slip free.",
                    ["minecraft:rotten_flesh", "minecraft:soul_soil", "minecraft:bone"], "was dragged under by %2$s", "was dragged under"),
    "raven_form": ("Raven Form", "Become a flock of ravens and fly where you look. Nothing can touch you, and you peck whoever you pass.",
                   "They come apart into black wings.",
                   "Wait for them to land, or scatter them with Gale Burst.",
                   ["minecraft:feather", "minecraft:black_dye", "minecraft:ender_eye"], "was pecked apart by %2$s", "was pecked apart"),
    "borrowed_time": ("Borrowed Time", "Step back to where you were four seconds ago, as healthy as you were then.",
                      "They freeze, and a clock runs backwards.",
                      "You know where they'll be. Leave something nasty waiting there.",
                      ["minecraft:clock", "minecraft:echo_shard", "minecraft:chorus_fruit"], "", ""),
    "blink": ("Blink", "Dash six blocks the way you are moving. Nothing can touch you on the way.",
              "None. It is gone before you see it.",
              "It never passes through walls and needs a breath after, so aim where they will land.",
              ["minecraft:ender_pearl", "minecraft:sugar", "minecraft:amethyst_shard"], "", ""),
}

SPELLS.update({spell: words[:7] for spell, words in ARCANA.items()})

SUBTITLES = dict(soul_summon="Souls wail", soul_release="A soul hunts", soul_hit="A soul strikes", wall_rise="Skulls erupt", wall_bite="Skull snaps", wall_crumble="Bones scatter",
                 storm_leap="Thunderous leap", storm_charge="Storm gathers", storm_strike="Lightning strikes", aegis_raise="Aegis rises", aegis_absorb="Aegis drinks the blast",
                 rift_open="A rift tears open", rift_step="Someone steps through a rift", kick_impact="Dropkick lands", mirror_raise="Ward spins up", mirror_parry="Spell parried",
                 chain_cast="Chains rattle", chain_bind="Chains bind", lash_crack="Whip cracks", gale_burst="Gale howls", frost_creep="Ice tears forth", frost_shatter="Ice shatters",
                 void_hum="A star hungers", void_collapse="A star collapses", blink="Someone blinks", fizzle="Spell fizzles", learn="Magic awakens", wall_slam="Someone hits a wall", chain_hurl="Chains hurl", titan_rumble="Ground cracks", titan_erupt="Stone erupts", dive_fall="Something falls fast",
                 dive_impact="Meteor lands", blade_summon="Blades ring out", blade_throw="Blade flies", blade_hit="Blade strikes", fist_form="Light takes shape", fist_punch="Giant fist flies",
                 dawn_burst="Dawn breaks", double_veil="Smoke swirls", double_burst="Double shatters", stasis_open="Time slows", wyrm_rise="Wyrm stirs", wyrm_breath="Wyrm breathes fire", crescent_swing="Scythe sweeps", crescent_hit="Scythe cuts", spear_form="Sunlight gathers", spear_throw="Sunspear flies",
                 spear_strike="Sunspear strikes", palm_charge="Palm hums", palm_strike="Soul is struck loose", grave_stir="Soil stirs", grave_grab="Dead hands grasp",
                 raven_burst="Ravens burst out", raven_return="Ravens gather", rewind="Time runs back")
for spell, words in ARCANA.items():
    SUBTITLES[spell], SUBTITLES[spell + "_hit"] = words[7:]

for spell, words in [*ULTIMATES.items(), *FORBIDDEN.items(), *HALLOWED.items()]:
    SUBTITLES[spell], SUBTITLES[spell + "_hit"] = words[6:8]
for spell, words in MYTHICS.items():
    SUBTITLES[spell], SUBTITLES[spell + "_hit"] = words[7:9]
SUBTITLES.update(god_rise="Something climbs out of the dark", god_roar="A god roars", god_whisper="Something whispers", god_limb="A limb bursts from the ground", god_gaze="A god stares", god_inhale="A god breathes in", god_snap="A god bites", god_devour="The light goes out", god_hurt="A god is hurt", god_death="A god dies")
SUBTITLES.update(dark_cast="Darkness gathers", dark_rend="The world tears", dark_stitch="A shadow is pinned", dark_shut="The night closes", dark_stars="Dead stars ring", dark_shade="A shadow stands up", dark_bolt="Darkness flies", dark_sink="Something goes under", dark_veil="A veil is drawn", dark_eye="An eye stirs", dark_eye_open="An eye opens", dark_sun="The black sun moves", dark_sun_land="The black sun falls")
SUBTITLES.update(vow_sworn="A vow is sworn", vow_break="A vow breaks", vow_bell="A small bell rings", dawn_choir="Voices, far off", heaven_call="A horn sounds, very high up", chalk="Chalk on stone")
SUBTITLES.update(forge_take="Metal is set down", forge_light="Coals catch", forge_bellows="Bellows breathe", forge_sand="Sand is packed", forge_pour="Molten metal pours", forge_break="A mould breaks", forge_hearth="A hearth roars", forge_clang="A hammer falls", forge_quench="Hot metal hisses", kiln_open="A furnace opens", hound_growl="A slag hound growls", metal_groan="Something unfinished groans", metal_hurt="Metal is struck", kiln_air="The Kiln breathes", volcano_rumble="The ground rumbles", volcano_erupt="A volcano erupts", lava_bomb="Something falls, burning", bomb_land="Molten rock lands")
SUBTITLES.update(michael_swing="Michael swings his sword", michael_clang="Steel rings", michael_wings="Great wings beat", michael_speaks="Michael speaks", michael_spear="A spear of light lands", michael_beam="Light roars", michael_land="Michael lands", michael_yield="Michael kneels", city_break="The city breaks")
SUBTITLES.update(hell_chant="Something answers from below", hell_whisper="Something whispers a price", hell_claim="Something is claimed", blood_draw="Blood hits the floor", hell_drag="Something takes hold", souls_free="Souls are let go", totem_laugh="A totem laughs", totem_break="A totem breaks", duke_roar="Azberith roars",
                 duke_laugh="Azberith laughs", duke_hurt="Azberith falls to one knee", duke_death="Azberith comes apart", duke_heart="A heart beats", duke_step="Heavy footsteps", duke_sword="A greatsword swings", duke_split="Stone splits",
                 duke_chain="Chains rattle", duke_fire="Fire rushes past", duke_rock="Burning rock lands", duke_floor="The floor gives way", soul_tear="A soul is torn loose", demon_shriek="Something starved screams")
SUBTITLES.update(ritual_chant="A ritual begins", ritual_offering="An offering is taken", ritual_warning="The spell strains", ritual_binding="The spell is forced down", ritual_done="A relic is made", ritual_fail="A ritual breaks", strike_swing="Fist swings", strike_hit="Blow lands", strike_heavy="Heavy blow lands", strike_guard="Blow is blocked", breaker="Someone breaks free", clash="Two spells lock together", clash_win="A clash breaks")

lang = {
    "entity.projectmagus.noctharoth": "Noctharoth, the Dark Before Stars",
    "item.projectmagus.black_effigy": "Black Effigy",
    "item.projectmagus.black_effigy.tooltip": "Set it on the ground somewhere dark, under open air. It calls Noctharoth, God of Darkness.",
    "hint.projectmagus.effigy.peaceful": "Nothing comes. The world is too peaceful",
    "hint.projectmagus.effigy.already": "It is already here",
    "hint.projectmagus.effigy.bright": "It is too bright here. Try at night, or underground",
    "hint.projectmagus.effigy.room": "It needs 14 blocks of open air above",
    "message.projectmagus.god.arrives": "Noctharoth: I was here before there was light to see me by.",
    "message.projectmagus.god.eclipse2": "Noctharoth: Enough. Stand in the last of the light, if you can find it.",
    "message.projectmagus.god.eclipse3": "Noctharoth: Then have all of it. And have your own back with it.",
    "message.projectmagus.god.leaves": "Noctharoth loses interest. The dark goes with it.",
    "message.projectmagus.god.dies": "Noctharoth: ...oh. So that is what they look like.",
    "hint.projectmagus.look_away": "Look away",
    **{f"spell.projectmagus.dark.{k}": v for k, v in dict(grasp="Grasp of the Deep", gaze="Gaze of the Deep", swallow="Swallow", rend="Rend the Veil", shade_step="Shade Step", shadowstitch="Shadowstitch", closing_night="Closing Night",
        constellation="Dead Constellation", own_shadow="Your Own Shadow", veil="Veil of Nothing", eye="The Eye Opens", sunfall="Black Sunfall").items()},
    "commands.projectmagus.god": "Something is coming up (%s). /magus god banish sends it away.",
    "commands.projectmagus.god.watch": "%s, %s and %s stand against Noctharoth. /magus stop ends it early.",
    "commands.projectmagus.god.won": "The mages win. The stars come back.",
    "commands.projectmagus.god.lost": "The mages fall. Noctharoth had %s%% left.",
    "commands.projectmagus.god.none": "There is no god here",
    "commands.projectmagus.god.banished": "Noctharoth is sent back, and the ground heals behind it",
    "tier.projectmagus.mythic": "Mythic",
    "block.projectmagus.imbuing_altar": "Imbuing Altar",
    "block.projectmagus.offering_pedestal": "Offering Pedestal",
    "item.projectmagus.relic.use": "Use to cast. %s mana. Let go too soon and it burns you.",
    "item.projectmagus.vessel.tooltip": "Fit to hold %s. Its ritual asks for:",
    "message.projectmagus.ritual.begin": "Something is being bound: %s",
    "message.projectmagus.ritual.running": "The ritual is already under way",
    "message.projectmagus.ritual.pedestals": "Four Offering Pedestals are needed, one each way with %s blocks between them and the altar",
    "message.projectmagus.ritual.vessel": "The altar only accepts an empty vessel, such as a Silent Horn",
    "message.projectmagus.ritual.offerings": "Still needed on the pedestals: %s",
    "message.projectmagus.ritual.done": "It is done. You hold the %s.",
    "message.projectmagus.ritual.fail": "The ritual breaks. What was taken is gone, but the vessel holds.",
    "screen.projectmagus.relic": "Held in the %s",
    "screen.projectmagus.relic.how": "Set the %1$s on an Imbuing Altar with four Offering Pedestals and use your grimoire on it. Offerings: %2$s.",
    "screen.projectmagus.relic.hint": "Mythic spells can't go in a slot: hold the relic and use it",
    "item.projectmagus.training_dummy": "Training Dummy",
    "item.projectmagus.training_dummy.tooltip": "Never breaks. Sneak and right-click it with an empty hand to pick it up.",
    "entity.projectmagus.training_dummy": "Training Dummy",
    "entity.projectmagus.training_dummy.hit": "%s damage",
    "entity.projectmagus.training_dummy.combo": "%s damage, %s hits",
    "entity.projectmagus.training_dummy.true": "(no escape)",
    "entity.projectmagus.training_dummy.gap": "(%s-tick gap)",
    "commands.projectmagus.dummy": "A training dummy, ready for a beating. Sneak and right-click it with an empty hand to remove it.",
    "message.projectmagus.doorway": "First door placed. Look where the other should go and cast again.",
    "screen.projectmagus.search": "Search spells",
    "screen.projectmagus.search.none": "Nothing matches",
    "screen.projectmagus.search.more": "and %s more",
    "key.projectmagus.breaker": "Break Out of a Combo",
    "key.projectmagus.block": "Block (hands free, with a mage nearby)",
    "key.projectmagus.pad.block": "Block",
    "height.projectmagus.high": "High",
    "height.projectmagus.mid": "Mid",
    "height.projectmagus.low": "Low",
    "height.projectmagus.overhead": "Overhead",
    "height.projectmagus.throw": "Throw",
    "height.projectmagus.hits": "Hits: %s",
    "hint.projectmagus.low": "That was low. Block it crouching",
    "hint.projectmagus.overhead": "That was an overhead. Block it standing",
    "hint.projectmagus.throw": "Grabbed! Strike to break it",

    "hud.projectmagus.breaker": "Break out: %s",
    "itemGroup.projectmagus": "Project Magus",
    "item.projectmagus.grimoire": "Magus Grimoire",
    "item.projectmagus.grimoire.tooltip": "Use to awaken your magic and arrange your spells",
    "entity.projectmagus.rival": "Rival Magus",
    "key.category.projectmagus.spells": "Project Magus",
    "key.projectmagus.grimoire": "Open Grimoire",
    "message.projectmagus.awakened": "Your magic wakes. You have learnt Blink and Mirror Ward. Left-click with an empty hand to strike.",
    "message.projectmagus.need_grimoire": "Open a Magus Grimoire first",
    "message.projectmagus.already_known": "You already know %s",
    "message.projectmagus.learnt": "You have learnt %s",
    "hud.projectmagus.hits": "hits",
    "tier.projectmagus.ultimate": "Ultimate",
    "key.projectmagus.ultimate": "Ultimate",
    "screen.projectmagus.tab.school": "School",
    "screen.projectmagus.school.first": "Pick a school. Your first is free, and changing later costs %s levels",
    "screen.projectmagus.school.again": "Its own spells cost you 20%% less mana and hit 8%% harder",
    "screen.projectmagus.school.spells": "Its spells",
    "screen.projectmagus.school.join": "Join",
    "screen.projectmagus.school.change": "Change: %s levels",
    "screen.projectmagus.school.robes.on": "Robes: on",
    "screen.projectmagus.school.robes.off": "Robes: off",
    "hint.projectmagus.no_school": "You don't belong to a school yet. Pick one in the grimoire",
    "hint.projectmagus.not_charged": "%s isn't ready yet. Hit people, or get hit, to fill it",
    "hint.projectmagus.no_ultimates": "Ultimates can't be used in a 2D match",
    "commands.projectmagus.school.joined": "Put %s player(s) in the school of %s",
    "commands.projectmagus.school.none": "Took %s player(s) out of their school",
    "commands.projectmagus.school.charge": "[Dev] Ultimate charged",
    "hud.projectmagus.clash": "CLASH!",
    "hud.projectmagus.clash.mash": "Mash %s to push it back",
    "hud.projectmagus.clash.any": "strike or any spell",
    "hud.projectmagus.chain": "Look to drag, %1$s to throw, %2$s to reel in",
    "hud.projectmagus.staggered": "Staggered",
    "hud.projectmagus.hushed": "Silenced: no attacks",
    "screen.projectmagus.grimoire": "Magus Grimoire",
    "screen.projectmagus.known": "%s of %s learnt",
    "screen.projectmagus.cost": "%s mana, %ss cooldown",
    "screen.projectmagus.tell": "The tell",
    "screen.projectmagus.counter": "The counter",
    "screen.projectmagus.hint": "Click a slot or press its key to equip",
    "screen.projectmagus.unknown": "Craft or find this spell's scroll to learn it.",
    "commands.projectmagus.stopped": "Stopped %s duel(s)",
    "commands.projectmagus.reloaded": "Reloaded config/projectmagus.json",
    "commands.projectmagus.play": "You are Player 2. Read the tells and answer them.",
    "commands.projectmagus.spar": "A rival magus steps forward (%s). /magus stop ends the bout.",
    "commands.projectmagus.2d.no_stage": "This world has no 2D stage yet. Leave it and open it again.",
    "commands.projectmagus.2d.not_fighting": "You aren't in a 2D match.",
    "commands.projectmagus.2d.yourself": "You can't fight yourself. Try /magus 2d medium.",
    "commands.projectmagus.2d.no_pvp": "You can't hurt that player here: PvP is off, or you are on the same team.",
    "commands.projectmagus.2d.challenged": "%s wants to fight you in 2D.",
    "commands.projectmagus.2d.accept": "[Accept]",
    "commands.projectmagus.2d.sent": "Challenge sent to %s. It lasts a minute.",
    "commands.projectmagus.2d.nobody": "Nobody is waiting for you to accept.",
    "hint.projectmagus.needs": "%s needs %s",
    "hint.projectmagus.bottled": "Bottled %s. Use it, or crouch and cast Bottled Spell",
    "needs.projectmagus.fire_eater": "a fire or torch within reach",
    "needs.projectmagus.salt_circle": "4 sugar",
    "needs.projectmagus.bottled_spell": "a glass bottle",
    "needs.projectmagus.true_name": "a name tag",
    "needs.projectmagus.last_candle": "a candle",
    "needs.projectmagus.wings_of_wax": "2 feathers, 1 honeycomb",
    "needs.projectmagus.bad_penny": "a gold nugget",
    "needs.projectmagus.spilt_ink": "an ink sac",
    "screen.projectmagus.uses": "Uses %s",
    "item.projectmagus.bottled_spell": "Bottled Spell",
    "item.projectmagus.bottled_spell.full": "Bottled %s",
    "item.projectmagus.bottled_spell.tooltip": "Use it to let the spell out. It costs no mana, and you don't have to know it.",
    "hint.projectmagus.no_sky": "There is no sun or moon here to break",
    "hint.projectmagus.no_mythics": "Mythics can't be used in a 2D match",
    "hud.projectmagus.stage.throw": "%s: throw it",
    "hud.projectmagus.stage.wall": "%s: spring off the wall",
    "finisher.projectmagus.savage": "Savage!",
    "call.projectmagus.tech": "Rolled",
    "call.projectmagus.delay": "Stayed down",
    "call.projectmagus.wakeup": "Wake-up",
    "call.projectmagus.enhanced": "Enhanced",
    "call.projectmagus.super": "Super",
    "call.projectmagus.reversal": "Reversal",
    "call.projectmagus.armour": "Armour",
    "call.projectmagus.breaker": "Breaker",
    "call.projectmagus.counter": "Counter",
    "arena.projectmagus.round": "Round %s",
    "arena.projectmagus.final_round": "Final round",
    "arena.projectmagus.fight": "Fight!",
    "arena.projectmagus.practice": "Practice",
    "arena.projectmagus.last": "Last: %s hits, %s damage",
    "arena.projectmagus.best": "Best: %s hits, %s damage",
    "arena.projectmagus.drill.stand": "Stand still",
    "arena.projectmagus.drill.block": "Block standing",
    "arena.projectmagus.drill.low": "Block crouching",
    "arena.projectmagus.drill.guess": "Guess high or low",
    "arena.projectmagus.drill.jump": "Jump",
    "arena.projectmagus.drill.attack": "Attack me",
    "arena.projectmagus.drill.reset": "Start over",
    "key.projectmagus.fight.drill": "Practice: change the dummy",
    "key.projectmagus.fight.reset": "Practice: start over",
    "arena.projectmagus.knockout": "Knockout",
    "arena.projectmagus.untouched": "Untouched!",
    "arena.projectmagus.time": "Time!",
    "arena.projectmagus.draw": "Draw",
    "arena.projectmagus.stalemate": "Nobody wins",
    "arena.projectmagus.finish": "End it!",
    "arena.projectmagus.wins": "%s wins",
    "arena.projectmagus.again": "[Fight again]",
    "arena.projectmagus.left": "%s left the match.",
    "arena.projectmagus.no_spells": "You haven't opened a grimoire yet, so it's strikes only.",
    "finisher.projectmagus.shatter": "Shatter",
    "finisher.projectmagus.bury": "Six feet under",
    "finisher.projectmagus.judgement": "Judgement",
    "stage.projectmagus.temple": "Moonlit Temple",
    "stage.projectmagus.peak": "Frozen Peak",
    "stage.projectmagus.forge": "The Forge",
    "key.projectmagus.fight.jump": "Jump",
    "key.projectmagus.fight.block": "Block",
    "key.projectmagus.fight.left": "Left",
    "key.projectmagus.fight.right": "Right",
    "key.projectmagus.fight.up": "Jump (D-pad)",
    "key.projectmagus.fight.down": "Crouch (D-pad)",
    "key.projectmagus.fight.run": "Run, or use the stage",
    "key.projectmagus.fight.strike": "Strike",
    "key.projectmagus.fight.breaker": "Breaker, or super",
    "key.projectmagus.fight.slot1": "Spell slot 1",
    "key.projectmagus.pad.slot1": "Spell slot 1 (while holding)",
    "key.projectmagus.fight.slot2": "Spell slot 2",
    "key.projectmagus.pad.slot2": "Spell slot 2 (while holding)",
    "key.projectmagus.fight.slot3": "Spell slot 3",
    "key.projectmagus.pad.slot3": "Spell slot 3 (while holding)",
    "key.projectmagus.fight.slot4": "Spell slot 4",
    "key.projectmagus.pad.slot4": "Spell slot 4 (while holding)",
    "key.projectmagus.fight.slot5": "Spell slot 5",
    "key.projectmagus.pad.slot5": "Spell slot 5 (while holding)",
    "key.projectmagus.fight.slot6": "Spell slot 6",
    "key.projectmagus.pad.slot6": "Spell slot 6 (while holding)",
    "key.projectmagus.fight.slot7": "Spell slot 7",
    "key.projectmagus.pad.slot7": "Spell slot 7 (while holding)",
    "key.projectmagus.fight.slot8": "Spell slot 8",
    "key.projectmagus.pad.slot8": "Spell slot 8 (while holding)",
    "key.projectmagus.pad.hold": "Hold for spells",
    "key.projectmagus.pad.strike": "Strike",
    "key.projectmagus.pad.breaker": "Breaker (while holding)",
    "key.projectmagus.pad.ultimate": "Ultimate (while holding)",
    "key.projectmagus.pad.grimoire": "Open grimoire (while holding)",
    "key.category.projectmagus.fight_2d": "Project Magus: 2D fights",
    "key.category.projectmagus.magic": "Project Magus: magic",
    "commands.projectmagus.spar.won.easy": "You win! Ready for /magus spar medium?",
    "commands.projectmagus.spar.won.medium": "You win! Ready for /magus spar hard?",
    "commands.projectmagus.spar.won.hard": "You win, on hard. Nicely done.",
    "commands.projectmagus.exhibition": "%s faces %s. /magus stop ends it early.",
    "commands.projectmagus.exhibition.winner": "%s wins with %s hearts left",
    "commands.projectmagus.exhibition.draw": "It's a draw",
    "difficulty.projectmagus.easy": "easy",
    "difficulty.projectmagus.medium": "medium",
    "difficulty.projectmagus.hard": "hard",
    "commands.projectmagus.points": "Gave %s skill point(s) to %s player(s)",
    "commands.projectmagus.respec": "Gave %s player(s) all their points back",
    "commands.projectmagus.unlockall": "[Dev] Every spell and skill unlocked",
    "hud.projectmagus.level_up": "Magus level %s! %s point(s) to spend: press K",
    "screen.projectmagus.tab.spells": "Spells",
    "screen.projectmagus.tab.frames": "Frames",
    "screen.projectmagus.tab.skills": "Skill tree",
    "screen.projectmagus.points": "%s points",
    "screen.projectmagus.level": "Level %s",
    "screen.projectmagus.cost.one": "1 point",
    "screen.projectmagus.cost.many": "%s points",
    "screen.projectmagus.skill.on": "Unlocked and on. Right-click to switch off.",
    "screen.projectmagus.skill.off": "Switched off. Right-click to switch on.",
    "screen.projectmagus.skill.buy": "Click to unlock (%s)",
    "screen.projectmagus.skill.poor": "Not enough points (%s)",
    "screen.projectmagus.skill.locked": "Unlock %s first",
    "screen.projectmagus.skill.help": "Earn points by landing hits, parrying and winning fights.",
    "screen.projectmagus.frames.startup": "Startup",
    "screen.projectmagus.frames.active": "Active",
    "screen.projectmagus.frames.recovery": "Recovery",
    "screen.projectmagus.frames.hits": "Hits on",
    "screen.projectmagus.frames.damage": "Damage",
    "screen.projectmagus.frames.stun": "Stun",
    "screen.projectmagus.frames.hold": "Holds",
    "screen.projectmagus.frames.advantage": "On hit",
    "screen.projectmagus.frames.whiff": "On miss",
    "screen.projectmagus.frames.cancel": "Cancels on hit",
    "screen.projectmagus.frames.any": "Can be cast at any time, cutting short whatever attack you're in the middle of.",
    "screen.projectmagus.frames.links": "Guaranteed after it",
    "screen.projectmagus.frames.nolinks": "Nothing guaranteed: they can act straight away",
    "screen.projectmagus.frames.unit": "1 tick = 1/20 second",
    "screen.projectmagus.frames.meter": "Live meter: %s",
    "tier.projectmagus.common": "Common",
    "tier.projectmagus.rare": "Rare",
    "tier.projectmagus.epic": "Epic",
    "tier.projectmagus.legendary": "Legendary",
    "options.projectmagus.on": "on",
    "options.projectmagus.off": "off",
    "trait.projectmagus.parry": "Parryable",
    "trait.projectmagus.wall": "Walls stop it",
    "trait.projectmagus.shield": "Aegis stops it",
    "trait.projectmagus.grab": "Beats Mirror Ward",
    "trait.projectmagus.low": "Jumpable",
    "trait.projectmagus.launch": "Launches",
    "trait.projectmagus.slam": "Wall slam",
    "trait.projectmagus.untouchable": "Untouchable",
    "trait.projectmagus.trap": "Trap",
    "trait.projectmagus.clash": "Clashes",
    "trait.projectmagus.breaker": "Combo breaker",
    "commands.projectmagus.players_distance": "The two players need to be 7 to 18 blocks apart in the same world",
    "commands.projectmagus.unknown_spell": "There is no spell called %s",
    "commands.projectmagus.learnt": "Taught %s to %s player(s)",
    "commands.projectmagus.nocooldowns.on": "[Dev] Free casting on",
    "commands.projectmagus.nocooldowns.off": "[Dev] Free casting off",
}
for i in range(8):
    lang[f"key.projectmagus.slot{i + 1}"] = f"Spell Slot {i + 1}"
for key, text in SUBTITLES.items():
    lang["subtitles.projectmagus." + key] = text


def recipe(name, ingredients, unlock):
    save(f"data/projectmagus/recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "ingredients": ingredients, "result": {"id": f"projectmagus:{name}"}})
    save(f"data/projectmagus/advancement/recipes/{name}.json", {
        "parent": "minecraft:recipes/root",
        "criteria": {"has_item": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": unlock}]}},
                     "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipes": f"projectmagus:{name}"}}},
        "requirements": [["has_the_recipe", "has_item"]],
        "rewards": {"recipes": [f"projectmagus:{name}"]}})


# Rarer scrolls cost more to make. Keep in step with Spell.java.
EXTRA = dict(common=[], rare=["minecraft:gold_ingot"], epic=["minecraft:diamond"], legendary=["minecraft:diamond", "minecraft:netherite_scrap"])
TIER = {spell: tier for tier, spells in dict(
    rare="meteor_dive spectral_blades scarlet_chains grave_hands phantom_double astral_palm trading_places hush thorn_circle damocles thousand_hands counterspell shadow_swim echo_of_pain salt_circle bottled_spell wings_of_wax",
    epic="soul_swarm rift_strike emerald_fist titans_rise sunspear stasis dawnflare raven_form sympathy upside_down puppet_strings sanctuary shadow_hounds doorways starfall true_name last_candle",
    legendary="skybreaker void_star wyrmfire borrowed_time unmaking inner_sanctum fire_eater").items() for spell in spells.split()}

recipe("grimoire", ["minecraft:book", "minecraft:amethyst_shard", "minecraft:lapis_lazuli", "minecraft:glowstone_dust"], "minecraft:book")
for spell, (name, desc, tell, counter, ingredients, by, alone) in SPELLS.items():
    base = f"spell.projectmagus.{spell}"
    lang.update({base: name, base + ".desc": desc, base + ".tell": tell, base + ".counter": counter, f"item.projectmagus.scroll_{spell}": f"Scroll of {name}"})
    recipe("scroll_" + spell, ["minecraft:paper", "minecraft:lapis_lazuli", *EXTRA[TIER.get(spell, "common")], *ingredients], "projectmagus:grimoire")
    if by:
        save(f"data/projectmagus/damage_type/{spell}.json", {"message_id": f"projectmagus.{spell}", "exhaustion": 0.1, "scaling": "when_caused_by_living_non_player"})
        lang[f"death.attack.projectmagus.{spell}"] = "%1$s " + (by if "%2$s" in by else alone)
        lang[f"death.attack.projectmagus.{spell}.item"] = "%1$s " + by
for spell, (name, desc, tell, counter, ingredients, by, alone, _, _, vessel, relic) in MYTHICS.items():
    base = f"spell.projectmagus.{spell}"
    lang.update({base: name, base + ".desc": desc, base + ".tell": tell, base + ".counter": counter, f"item.projectmagus.vessel_{spell}": vessel, f"item.projectmagus.relic_{spell}": relic})
    recipe("vessel_" + spell, ingredients, "projectmagus:grimoire")
    save(f"data/projectmagus/damage_type/{spell}.json", {"message_id": f"projectmagus.{spell}", "exhaustion": 0.1, "scaling": "when_caused_by_living_non_player"})
    lang[f"death.attack.projectmagus.{spell}"] = "%1$s " + alone
    lang[f"death.attack.projectmagus.{spell}.player"] = lang[f"death.attack.projectmagus.{spell}.item"] = "%1$s " + by
for spell, (name, desc, tell, counter, by, alone, _, _) in [*ULTIMATES.items(), *FORBIDDEN.items(), *HALLOWED.items()]:
    base = f"spell.projectmagus.{spell}"
    lang.update({base: name, base + ".desc": desc, base + ".tell": tell, base + ".counter": counter})
    if not by:
        continue
    save(f"data/projectmagus/damage_type/{spell}.json", {"message_id": f"projectmagus.{spell}", "exhaustion": 0.1, "scaling": "when_caused_by_living_non_player"})
    lang[f"death.attack.projectmagus.{spell}"] = "%1$s " + alone
    lang[f"death.attack.projectmagus.{spell}.player"] = lang[f"death.attack.projectmagus.{spell}.item"] = "%1$s " + by
VOWS = dict(
    honour=("Honour", "Never strike a person from behind.", "Your hits from the front are 20%% harder."),
    mercy=("Mercy", "Never strike somebody you have brought to their knees.", "Below a quarter of their health, people drop to their knees. Spare them for 2.5 seconds and you heal three hearts."),
    courage=("Courage", "Never run from a fight you started. Twenty-four blocks is running.", "You are staggered for a third less time."),
    silence=("Silence", "Never cast the same spell twice in a row.", "Every spell is ready 20%% sooner."),
    poverty=("Poverty", "Never carry a relic, or a vessel for one.", "60 more mana, and it comes back 25%% faster."))
for vow, (name, rule, gift) in VOWS.items():
    lang.update({f"vow.projectmagus.{vow}": name, f"vow.projectmagus.{vow}.rule": rule, f"vow.projectmagus.{vow}.gift": gift})
lang.update({
    "tier.projectmagus.hallowed": "Hallowed",
    "item.projectmagus.dawn_chalk": "Dawn Chalk",
    "item.projectmagus.dawn_chalk.tooltip": "Use it on flat ground, under open sky, by day, to draw a circle. Stand four lit white candles on its points, then use it on the circle again to swear a vow.",
    "hint.projectmagus.forge.rack": "Tongs and a hammer. Mind them",
    "hint.projectmagus.forge.rack.have": "You have what you need",
    "hint.projectmagus.forge.full": "The pot is full",
    "hint.projectmagus.forge.metal": "%s of %s lumps in the pot",
    "hint.projectmagus.forge.lit": "It's still burning well",
    "hint.projectmagus.forge.pump": "Work the bellows. Slow and steady",
    "hint.projectmagus.forge.empty": "Put some raw kilnsteel in the pot first",
    "hint.projectmagus.forge.cold": "Nowhere near hot enough yet. Bellows",
    "hint.projectmagus.forge.melting": "Nearly. Let it finish melting",
    "hint.projectmagus.forge.unlit": "It needs an everember to burn",
    "hint.projectmagus.forge.turn": "It's ready. Hold the wheel to tip it",
    "hint.projectmagus.forge.breathe": "Too fast. Let them fill",
    "hint.projectmagus.forge.sand": "Pack the mould with casting sand first",
    "hint.projectmagus.forge.setting": "Let it set",
    "hint.projectmagus.forge.short": "That isn't enough metal. It needs %s lumps",
    "hint.projectmagus.forge.break": "It has set. Lift it out with empty tongs",
    "hint.projectmagus.forge.anvil": "Get it on the anvil while it's soft",
    "hint.projectmagus.forge.pour": "%s, %s lumps of metal. Hold the wheel to pour",
    "hint.projectmagus.forge.pattern": "%s: %s lumps of metal. Sneak to go back. Use casting sand to pack it",
    "hint.projectmagus.forge.burning": "Too hot! It's burning",
    "hint.projectmagus.forge.thick": "It's too thick to pour",
    "hint.projectmagus.forge.miscast": "It didn't fill. Most of the metal can be used again",
    "hint.projectmagus.forge.poured.well": "Right to the brim. Let it set",
    "hint.projectmagus.forge.poured.short": "A little short, but it will do. Let it set",
    "hint.projectmagus.forge.poured.over": "Too much. That will need cleaning up",
    "hint.projectmagus.forge.hearth": "Hold a cold piece in the coals to warm it, or bring something finished to improve it",
    "hint.projectmagus.forge.most": "Nobody could do any more with that",
    "hint.projectmagus.forge.upgrade": "Improving that takes %s raw kilnsteel and %s everember",
    "hint.projectmagus.forge.needtongs": "You'll want empty tongs for that",
    "hint.projectmagus.forge.upgrading": "Heat it up and work it again. This will make it +%s",
    "hint.projectmagus.forge.hammer": "Hit the bright spot. %s good blows to go",
    "hint.projectmagus.forge.quench": "That's its shape. Now cool it in the trough, when it's cherry red",
    "hint.projectmagus.forge.reheat": "Too cold to work. Warm it in the hearth",
    "hint.projectmagus.forge.anvil.empty": "Put something hot on it first",
    "hint.projectmagus.forge.anvil.taken": "There's something on it already",
    "hint.projectmagus.forge.needhammer": "Use the hammer",
    "hint.projectmagus.forge.missed": "Missed it",
    "hint.projectmagus.forge.shaped": "That's its shape! Take it to the trough",
    "hint.projectmagus.forge.blow.perfect": "Perfect. %s to go",
    "hint.projectmagus.forge.blow.good": "Good. %s to go",
    "hint.projectmagus.forge.blow.poor": "Off the mark. %s to go",
    "hint.projectmagus.forge.trough": "For cooling things, once they're the right shape",
    "hint.projectmagus.forge.unshaped": "It isn't finished. %s more good blows",
    "block.projectmagus.forge_crucible": "Crucible Furnace",
    "block.projectmagus.forge_bellows": "Bellows",
    "block.projectmagus.forge_mould": "Casting Table",
    "block.projectmagus.forge_hearth": "Hearth",
    "block.projectmagus.forge_anvil": "Solenne's Anvil",
    "block.projectmagus.forge_trough": "Quenching Trough",
    "block.projectmagus.forge_rack": "Tool Rack",
    "block.projectmagus.forge_door": "Furnace Door",
    "block.projectmagus.kilnsteel_ore": "Kilnsteel Ore",
    "block.projectmagus.casting_sand_bed": "Casting Sand",
    "item.projectmagus.raw_kilnsteel": "Raw Kilnsteel",
    "item.projectmagus.everember": "Everember",
    "item.projectmagus.everember.tooltip": "A coal that won't go out. Lights a furnace, or hold it in the Kiln to warm yourself up.",
    "item.projectmagus.casting_sand": "Casting Sand",
    "item.projectmagus.slag_hound_spawn_egg": "Slag Hound Spawn Egg",
    "item.projectmagus.unfinished_spawn_egg": "Unfinished Spawn Egg",
    "item.projectmagus.noctharoth_spawn_egg": "Noctharoth Spawn Egg",
    "item.projectmagus.noctharoth_spawn_egg.tooltip": "Needs a great deal of room.",
    "item.projectmagus.arch_duke_spawn_egg": "Azberith Spawn Egg",
    "item.projectmagus.arch_duke_spawn_egg.tooltip": "He doesn't come to you. Takes you to his hell.",
    "item.projectmagus.michael_spawn_egg": "Michael Spawn Egg",
    "item.projectmagus.michael_spawn_egg.tooltip": "He doesn't come to you. Takes you to the Silver City.",
    "item.projectmagus.tongs": "Solenne's Tongs",
    "item.projectmagus.tongs.tooltip": "For anything you wouldn't want to touch.",
    "item.projectmagus.smiths_hammer": "Smith's Hammer",
    "item.projectmagus.kilnsteel_helmet": "Kilnsteel Helm",
    "item.projectmagus.kilnsteel_chestplate": "Kilnsteel Cuirass",
    "item.projectmagus.kilnsteel_leggings": "Kilnsteel Greaves",
    "item.projectmagus.kilnsteel_boots": "Kilnsteel Boots",
    "item.projectmagus.kilnsteel_gauntlet": "Kilnsteel Gauntlet",
    "piece.projectmagus.helmet": "Helm",
    "piece.projectmagus.chestplate": "Cuirass",
    "piece.projectmagus.leggings": "Greaves",
    "piece.projectmagus.boots": "Boots",
    "piece.projectmagus.gauntlet": "Gauntlet",
    "grade.projectmagus.rough": "Rough",
    "grade.projectmagus.sound": "Sound",
    "grade.projectmagus.fine": "Fine",
    "grade.projectmagus.masterwork": "Masterwork",
    "item.projectmagus.made": "%s %s",
    "item.projectmagus.made.quality": "Made %s out of 100",
    "item.projectmagus.made.people": "Counts for very little against other players, and nothing in 2D",
    "stat.projectmagus.power": "+%s spell power",
    "stat.projectmagus.ward": "+%s damage taken off",
    "stat.projectmagus.mana": "+%s mana",
    "stat.projectmagus.haste": "+%s faster cooldowns",
    "stat.projectmagus.poise": "+%s shorter staggers",
    "set.projectmagus.kilnsteel": "Still Hot (all five)",
    "set.projectmagus.kilnsteel.desc": "Movement spells leave burning ground behind you.",
    "entity.projectmagus.slag_hound": "Slag Hound",
    "entity.projectmagus.unfinished": "Unfinished",
    "hint.projectmagus.kiln.unlit": "It has to be burning",
    "hint.projectmagus.kiln.cold": "You're freezing. Find fire, or cast some",
    "message.projectmagus.kiln.arrive": "The Kiln. Don't stand still for long.",
    "hint.projectmagus.volcano": "The ground is shaking. One of the volcanoes is waking up",
    "commands.projectmagus.kiln.nowhere": "There are only volcanoes in the Kiln",
    "message.projectmagus.kiln.look": "Somewhere out here is the Forge. Whoever used to work on the plates left waystations, and every one of them had a map. Look for their beacons.",
    "message.projectmagus.kiln.found": "Solenne's Forge",
    "message.projectmagus.kiln.found.sub": "It never went out",
    "message.projectmagus.kiln.where": "The Forge is about %s blocks to the %s",
    "hint.projectmagus.scorched_map": "This isn't a map of anywhere round here",
    "item.projectmagus.scorched_map": "Scorched Map",
    "item.projectmagus.scorched_map.open": "Map to the Forge",
    "item.projectmagus.scorched_map.tooltip": "Use it in the Kiln to unfold it.",
    **{f"way.projectmagus.{w}": w for w in ("north", "south", "east", "west")},
    **{f"way.projectmagus.{a}{b}": f"{a}-{b}" for a in ("north", "south") for b in ("east", "west")},
    "item.projectmagus.kilnback_spawn_egg": "Kilnback Spawn Egg",
    "item.projectmagus.ashling_spawn_egg": "Ashling Spawn Egg",
    "entity.projectmagus.kilnback": "Kilnback",
    "entity.projectmagus.ashling": "Ashling",
    "message.projectmagus.kiln.how": "Bring raw kilnsteel, casting sand and everember to the forge, and take tools from the rack. Furnaces will open here from now on.",
    "message.projectmagus.kiln.rumour": "One of the old forges is still lit. Hold your grimoire up to a burning blast furnace to go looking for it.",
    "message.projectmagus.forge.done": "%s, made %s out of 100. Quenched at just the right moment.",
    "message.projectmagus.forge.done.hot": "%s, made %s out of 100. It went in a little too hot.",
    "message.projectmagus.forge.done.cold": "%s, made %s out of 100. It had cooled a little too far.",
    "message.projectmagus.forge.masterwork": "%s has made a %s!",
    "screen.projectmagus.forge.degrees": "%s°",
    "biome.projectmagus.kiln": "The Kiln",
    "advice.projectmagus.add": "Add the metal",
    "advice.projectmagus.light": "Light it",
    "advice.projectmagus.lift": "Lift it out with the tongs",
    "advice.projectmagus.pump": "Pump the bellows, slow and steady",
    "advice.projectmagus.pack": "Pack it with sand",
    "advice.projectmagus.pattern": "%s, %s metal. %s to change",
    "advice.projectmagus.pour": "Hold to pour. Stop at the brim",
    "advice.projectmagus.needs_sand": "Needs sand first",
    "advice.projectmagus.warm": "Hold it in the coals",
    "advice.projectmagus.place": "Put it on the anvil",
    "advice.projectmagus.strike": "Hit the bright spot",
    "advice.projectmagus.quench": "Quench it when it's cherry red",
    "advice.projectmagus.take": "Take the tools",
    "advice.projectmagus.home": "Home",
    "screen.projectmagus.forge.melted": "Melted %s%%",
    "screen.projectmagus.forge.full": "Full",
    "screen.projectmagus.kiln.warmth": "Warmth",
    "screen.projectmagus.kiln.cold": "Freezing",
    "dawn.projectmagus.ascend": "Ascend",
    "dawn.projectmagus.ascend.desc": "Go up to the Silver City, where the Archangel Michael Demiurgos will test you. Fall short and he sends you home with half your Grace, and you can't go back until you have a hundred again.",
    "screen.projectmagus.dawn.ascend": "I'm ready",
    "message.projectmagus.dawn.no.grace": "You need a hundred Grace before they will ask for you",
    "message.projectmagus.dawn.no.blessed": "You have already been, and you passed",
    "message.projectmagus.dawn.no.busy": "Not from here",
    "entity.projectmagus.michael": "Michael Demiurgos",
    "entity.projectmagus.reflection": "Yourself",
    "message.projectmagus.heaven.lost": "He sent you home. Half your Grace stayed up there. Earn it back and he'll see you again.",
    "message.projectmagus.heaven.walked_out": "You left before he had finished with you. Half your Grace stayed up there.",
    "message.projectmagus.heaven.won": "You are blessed. Two more hearts, light spells that hit a quarter harder for half the mana, and Grace that never falls below fifty. The Archangel's Sword is in your grimoire.",
    "message.projectmagus.michael.greets": "Michael: You kept your word, and you came when you were ready. Good. Show me how you fight.",
    "message.projectmagus.michael.mirror": "Michael: You know how to fight me. See how you do against somebody who knows you.",
    "message.projectmagus.michael.mirror_spared": "Michael: You let yourself go. Hardly anybody does that.",
    "message.projectmagus.michael.mirror_broken": "Michael: Most people find that one harder than me.",
    "message.projectmagus.michael.wings": "Michael: Now I'll stop holding back.",
    "message.projectmagus.michael.verdict": "Michael: This is for everyone who ever gave me their word. Stand where you kept yours.",
    "message.projectmagus.michael.verdict_again": "Michael: Again. Stand where you kept your word.",
    "message.projectmagus.michael.witnessed": "Michael: You promised. I was listening when you did it, and I'm watching now.",
    "message.projectmagus.michael.yields": "Michael: That's enough. I've seen what I needed to see. Come here.",
    "message.projectmagus.michael.gives": "Michael: I used this to build everything he imagined. They called me Demiurge for it. Now they can call you that too.",
    "message.projectmagus.michael.dismisses": "Michael: Not today. Go home, and come back when you're ready.",
    "hint.projectmagus.michael.guard": "He wants you to hit the shield. Don't",
    "hint.projectmagus.michael.mirror": "It has your spells and your vows",
    "hint.projectmagus.michael.day": "Jump over the blade when it comes round",
    "hint.projectmagus.michael.verdict": "You have kept %s vows. Get into one of the circles!",
    "hint.projectmagus.michael.verdict.one": "There's only one safe circle. Get into it!",
    "hint.projectmagus.michael.kneel": "Go to him and crouch",
    "dawn.projectmagus.renounce": "Renounce",
    "dawn.projectmagus.renounce.desc": "Give back everything the dark has ever given you: pacts, shards spent, forbidden spells, and mastery if you have it. You can't swear a vow while any of it is left.",
    "screen.projectmagus.dawn": "What will you keep to?",
    "screen.projectmagus.dawn.swear": "Swear it",
    "screen.projectmagus.dawn.renew": "Swear it again",
    "screen.projectmagus.dawn.release": "Be released from it",
    "screen.projectmagus.dawn.renounce": "Give it all back",
    "screen.projectmagus.dawn.warning": "You can keep three. One slip is a warning. A second within a minute breaks it and costs 15 Grace. Swearing it again takes three gold.",
    "screen.projectmagus.tab.vows": "Vows",
    "screen.projectmagus.vows.spell": "Gives you %s.",
    "screen.projectmagus.vows.kept": "Kept",
    "screen.projectmagus.vows.broken": "Broken",
    "screen.projectmagus.vows.unsworn": "Not sworn",
    "screen.projectmagus.vows.grace": "Grace: %s of 100",
    "screen.projectmagus.vows.how": "Keep your vows, and use them. Spare people, win fights, and pull them out of worse places than this one. Breaking a vow costs 15.",
    "screen.projectmagus.vows.full": "You have been noticed.",
    "screen.projectmagus.vows.blessed": "Michael's sword has been laid across your hands.",
    "message.projectmagus.vow.strains": "%s strains. Do that again and it will break",
    "message.projectmagus.vow.broken": "You have broken your vow of %s. It is dark until you swear it again, and it has cost you %s Grace.",
    "message.projectmagus.vow.kneeling": "They are on their knees. Let them be",
    "message.projectmagus.vow.relic": "You have sworn to carry nothing like that. Put it down",
    "message.projectmagus.vow.forsaken": "Every vow you ever made goes out like a candle.",
    "message.projectmagus.grace.invited": "Somewhere above you, somebody has said your name. Draw a dawn circle when you're ready to answer.",
    "message.projectmagus.grace.full": "Your Grace is full.",
    "message.projectmagus.rescued": "%s has pulled %s back from hell.",
    "message.projectmagus.hell.rescued": "Something has hold of your other arm. Something warm.",
    "message.projectmagus.dawn.drawn": "Stand four lit white candles on the points, then use the chalk again",
    "message.projectmagus.dawn.candles": "%s more lit white candles",
    "message.projectmagus.dawn.stopped": "The circle goes quiet. Nothing has been sworn.",
    "message.projectmagus.dawn.swear": "You have sworn a vow of %s.",
    "message.projectmagus.dawn.renew": "Your vow of %s is whole again.",
    "message.projectmagus.dawn.release": "You are released from your vow of %s.",
    "message.projectmagus.dawn.renounce": "You have given it all back. You feel lighter, and a good deal weaker.",
    "message.projectmagus.dawn.no.grimoire": "Open a grimoire first",
    "message.projectmagus.dawn.no.floor": "It has to be drawn on the ground",
    "message.projectmagus.dawn.no.room": "It needs flat ground, three blocks each way",
    "message.projectmagus.dawn.no.sky": "It has to be under the open sky",
    "message.projectmagus.dawn.no.night": "Wait for the sun",
    "message.projectmagus.dawn.no.circle": "Stand in the circle",
    "message.projectmagus.dawn.no.unlit": "The candles aren't all lit",
    "message.projectmagus.dawn.no.dark": "The dark still has hold of you. Renounce it first",
    "message.projectmagus.dawn.no.three": "Nobody can keep more than three",
    "message.projectmagus.dawn.no.gold": "Making it good takes three gold ingots",
    "message.projectmagus.dawn.no.clean": "There is nothing to give back",
    "hint.projectmagus.vow_broken": "Your vow of %s is broken",
    "hint.projectmagus.no_light": "Nothing hallowed in here",
    "screen.projectmagus.unknown.light": "Comes with a vow. Draw a circle with Dawn Chalk",
    "commands.projectmagus.light.sworn": "You have sworn %s",
    "commands.projectmagus.light.full": "You can't swear %s now",
})
PACTS = dict(
    blood=("Blood", "Short of mana? Pay in health. And your spells hit harder the less health you have, up to 40%%.", "Three hearts, for good."),
    hollow_heart=("Hollow Heart", "A killing blow leaves you on two and a half hearts instead. Once every 4 minutes.", "Healing works half as well."),
    second_shadow=("Second Shadow", "Two times in five, your shadow stands up and casts the same spell you did.", "Now and then, it casts it at you."),
    borrowed_name=("Borrowed Name", "Kill another mage and you learn one of their spells.", "Any True Name works on you as if yours were written on it."),
    open_eye=("Open Eye", "Look at a mage to see their mana, their spells and what they are about to cast.", "You glow through walls, for everyone, always."))
for pact, (name, gift, price) in PACTS.items():
    lang.update({f"pact.projectmagus.{pact}": name, f"pact.projectmagus.{pact}.gift": gift, f"pact.projectmagus.{pact}.price": price})
RITES = dict(
    blood=(None, "10 levels"), hollow_heart=(None, "A Totem of Undying"), second_shadow=(None, "The enchanted item in your other hand"),
    open_eye=(None, "8 levels and an Eye of Ender"), tithe=("Tithe", "8 levels"), cleansing=("Cleansing", "20 levels and a golden apple"))
for rite, (name, price) in RITES.items():
    lang[f"rite.projectmagus.{rite}.price"] = price
    if name:
        lang[f"rite.projectmagus.{rite}"] = name
lang.update({
    "rite.projectmagus.borrowed_name.price": "You forget the spell in your first slot (%s)",
    "rite.projectmagus.tithe.gift": "Nothing but the shards. Do it as often as you like.",
    "rite.projectmagus.cleansing.gift": "Undoes every pact, and everything your shards bought. You don't get the shards back.",
    "item.projectmagus.ritual_knife": "Ritual Knife",
    "item.projectmagus.ritual_knife.tooltip": "Use it on flat ground to draw a circle with three hearts of your own blood. Stand five lit black candles on its points, then use it on the circle again.",
    "item.projectmagus.hell_shard": "Hell Shard",
    "entity.projectmagus.thrall": "%s's body",
    "tier.projectmagus.forbidden": "Forbidden",
    "message.projectmagus.blood.grimoire": "You need to open a grimoire before anything down there will listen",
    "message.projectmagus.blood.floor": "It has to be drawn on the ground",
    "message.projectmagus.blood.room": "It needs flat, clear ground, three blocks each way",
    "message.projectmagus.blood.weak": "You haven't got enough blood left. It takes three hearts",
    "message.projectmagus.blood.drawn": "Now a lit black candle on each of its five points",
    "message.projectmagus.blood.candles": "It needs %s more lit black candle(s), where the blue flames are",
    "message.projectmagus.blood.heard": "Something answers a call, about %s blocks to the %s. One candle is all it would take to stop it",
    "message.projectmagus.blood.sworn": "It is done. %s, until you are cleansed",
    "message.projectmagus.blood.cleansed": "It lets go of you. All of it",
    "message.projectmagus.blood.broken": "The circle breaks, and keeps what you gave it",
    "message.projectmagus.blood.no.circle": "Stand in the circle",
    "message.projectmagus.blood.no.closed": "It won't make you that offer",
    "message.projectmagus.blood.no.candles": "All five candles have to be lit",
    "message.projectmagus.blood.no.price": "You can't pay for that",
    "message.projectmagus.reckoning": "You went too far. Something took its share",
    "entity.projectmagus.arch_duke": "Azberith, Arch Duke of Hell",
    "entity.projectmagus.soul_totem": "Totem of Souls",
    "message.projectmagus.hell.dragged": "You went too far. Mash any movement key to fight them",
    "message.projectmagus.hell.dying": "The souls you let go of have hold of you",
    "message.projectmagus.hell.lost": "They carried you back up. Your pacts, your shards and everything the dark taught you stayed down there, and so did a heart. Promise something new to get that back.",
    "message.projectmagus.hell.won": "What he had is yours now. The dark costs you half what it did, casting it no longer corrupts you, and nothing will ever come for you again.",
    "message.projectmagus.omen.0": "They know your name down there",
    "message.projectmagus.omen.1": "Not long now",
    "message.projectmagus.omen.2": "He has kept a chair for you to kneel in front of",
    "message.projectmagus.omen.3": "Something is counting",
    "message.projectmagus.omen.4": "The floor sounds hollow",
    "message.projectmagus.omen.5": "You owe more than you have",
    "message.projectmagus.duke.greets": "Azberith: I am Azberith, and every promise you made, you made to me. Kneel. It saves time.",
    "message.projectmagus.duke.totem1": "Azberith: Do you know how long it took me to collect those?",
    "message.projectmagus.duke.totem2": "Azberith: They won't thank you. Nobody down here ever does.",
    "message.projectmagus.duke.totem3": "Azberith: Leave that one. That one I like.",
    "message.projectmagus.duke.rises": "Azberith: I haven't had to stand up in nine hundred years.",
    "message.projectmagus.duke.pacts": "Azberith: You shook hands on those. Who did you think was on the other end?",
    "message.projectmagus.duke.hollow": "Azberith: Where did you suppose yours went?",
    "message.projectmagus.duke.breaks": "Azberith: Then nobody gets the floor.",
    "message.projectmagus.duke.tears": "Azberith: Hold this for me.",
    "message.projectmagus.duke.held": "Azberith: Let go of me. LET GO. I own every one of you.",
    "message.projectmagus.duke.dies": "Azberith: ...it was supposed to be you that...",
    "message.projectmagus.duke.wins": "Azberith: Leave it all on the step on your way out.",
    "message.projectmagus.duke.borrowed": "%s, in your name",
    "hint.projectmagus.duke.totems": "Nothing touches him while the totems stand",
    "hint.projectmagus.duke.cut": "He is feeding! Cut the chain at the totem",
    "hint.projectmagus.duke.body": "That's your body. Get back to it!",
    "hint.projectmagus.duke.take": "They have him. Go and take it out of his chest",
    "hint.projectmagus.totem.gluttony": "It eats spells. Keep feeding it until it can't",
    "hint.projectmagus.totem.wrath": "It only laughs at you. His blows are heavier than yours",
    "hint.projectmagus.totem.greed": "You can't touch it from out there, and it takes your mana in here",
    "hint.projectmagus.totem.pride": "It can't be hurt by anyone who is looking at it",
    **{f"spell.projectmagus.duke.{act}": title for act, title in dict(hooks="Hooks", pyre="Pyre", brimstone="Brimstone", hurl="Hurl", cleave="Cleave", guillotine="Guillotine", reel="Reel", whirl="Whirl").items()},
    "screen.projectmagus.sins.master": "You answer to nobody. Casting no longer corrupts you, and every price here is halved",
    "screen.projectmagus.sins.scarred": "You lost a heart down there. It comes back with your next pact",
    "message.projectmagus.borrowed": "You took %s from %s",
    "hint.projectmagus.no_dark": "The dark arts can't be used in a 2D match",
    "hint.projectmagus.devoured": "You ate %s. Press Devour again to cast it",
    "hint.projectmagus.puppet": "You are made to cast %s at yourself",
    "commands.projectmagus.dark.sworn": "[Dev] Swore the pact of %s",
    "commands.projectmagus.dark.full": "[Dev] Already sworn, or no room for %s",
    "screen.projectmagus.tab.sins": "Damned",
    "screen.projectmagus.tab.ranks": "Ranks",
    "rank.projectmagus.novice": "Novice",
    "rank.projectmagus.adept": "Adept",
    "rank.projectmagus.magus": "Magus",
    "rank.projectmagus.archmagus": "Archmagus",
    "rank.projectmagus.demiurge": "Demiurge",
    "screen.projectmagus.ladder.none": "You haven't fought a ranked match yet. Challenge somebody with /magus 2d and their name. Only matches against other players count, and beating someone better than you is worth more.",
    "screen.projectmagus.ladder.empty": "Nobody has fought a ranked match in this world yet. The first one to win is the best there is.",
    "screen.projectmagus.ladder.rating": "Rating %s",
    "screen.projectmagus.ladder.next": "%s more for %s",
    "screen.projectmagus.ladder.highest": "There is nothing above you",
    "screen.projectmagus.ladder.place": "Place: #%s",
    "screen.projectmagus.ladder.record": "Won %s, lost %s",
    "screen.projectmagus.ladder.winning": "Winning streak: %s",
    "screen.projectmagus.ladder.losing": "Losing streak: %s",
    "screen.projectmagus.ladder.best": "Best ever: %s",
    "screen.projectmagus.ladder.short": "%sW %sL",
    "ladder.projectmagus.up": "+%s rating. You are on %s, %s.",
    "ladder.projectmagus.down": "-%s rating. You are on %s, %s.",
    "ladder.projectmagus.rating": "%s rating",
    "ladder.projectmagus.promoted": "You are now %s",
    "ladder.projectmagus.demoted": "Back to %s",
    "ladder.projectmagus.demiurge": "%s has been named Demiurge. Michael himself would bow.",
    "block.projectmagus.duelling_board": "Duelling Board",
    "block.projectmagus.duelling_board.title": "Duellists",
    "block.projectmagus.duelling_board.empty": "Nobody has fought yet",
    "commands.projectmagus.2d.challenged.ranked": "%s challenges you to a ranked 2D match.",
    "commands.projectmagus.ladder.set": "%s is now rated %s",
    "commands.projectmagus.ladder.cleared": "Took %s off the leaderboard",
    "screen.projectmagus.sins.corruption": "Corruption %s%%",
    "screen.projectmagus.sins.shards": "Hell shards: %s",
    "screen.projectmagus.sins.branch": "%s: %s",
    "screen.projectmagus.sins.none": "No pact",
    "screen.projectmagus.sins.cost": "%s shard(s)",
    "screen.projectmagus.sins.owned": "Yours",
    "screen.projectmagus.sins.needs": "Needs the one above it",
    "screen.projectmagus.sins.hint": "Everything here adds corruption that only a Cleansing takes away",
    "screen.projectmagus.rites": "What will you ask for?",
    "screen.projectmagus.rites.price": "It wants: %s",
    "screen.projectmagus.rites.cost": "And it costs you: %s",
    "screen.projectmagus.rites.begin": "Begin",
    "screen.projectmagus.rites.warning": "15 seconds in the circle, bleeding. Everyone within 160 blocks will know.",
    "screen.projectmagus.rites.shards": "Leaves %s hell shards",
    "screen.projectmagus.unknown.dark": "Bought with hell shards, on the Damned page",
})
for way in ("north", "south", "east", "west"):
    lang["compass.projectmagus." + way] = way
BRANCHES = dict(gluttony=("Gluttony", "Your own beam burns you"), wrath=("Wrath", "Shorter Mirror Ward"), greed=("Greed", "Slower mana"), pride=("Pride", "You glow when your ultimate is ready"))
for branch, (name, price) in BRANCHES.items():
    lang.update({f"sin.projectmagus.branch.{branch}": name, f"sin.projectmagus.branch.{branch}.price": price})
for sin, (name, text) in dict(
        long_burn=("Long Burn", "Fire Eater's beam lasts half as long again."),
        far_burn=("Far Burn", "The beam lasts twice as long as it used to, and reaches 80 blocks instead of 48."),
        long_arm=("Long Arm", "Fire Eater can take fire from 8 blocks away."),
        spite=("Spite", "Your spells hit up to 15% harder the less health you have."),
        fury=("Fury", "Up to 30% harder."),
        nothing_left=("Nothing Left", "On four hearts or less, being hurt no longer breaks your casting."),
        harvest=("Harvest", "Killing with magic gives you 40 mana."),
        more=("More", "Killing with magic makes every spell ready at once."),
        leech=("Leech", "Every hit takes 4 mana off another mage and gives it to you."),
        vanity=("Vanity", "Your ultimate charges 25% faster."),
        encore=("Encore", "Your ultimate lasts 30% longer."),
        unbowed=("Unbowed", "You keep the whole charge if your ultimate is interrupted, and when you die.")).items():
    lang.update({f"sin.projectmagus.{sin}": name, f"sin.projectmagus.{sin}.desc": text})
save("data/projectmagus/damage_type/salt_burn.json", {"message_id": "projectmagus.salt_burn", "exhaustion": 0.1, "scaling": "never"})
for end in ("", ".player", ".item"):
    lang[f"death.attack.projectmagus.salt_burn{end}"] = "%1$s was too far gone to cross a line of salt"
recipe("dawn_chalk", ["minecraft:bone_meal", "minecraft:bone_meal", "minecraft:gold_ingot", "minecraft:sunflower"], "projectmagus:grimoire")
recipe("ritual_knife", ["minecraft:iron_sword", "minecraft:obsidian", "minecraft:gold_ingot", "minecraft:nether_wart"], "projectmagus:grimoire")
SCHOOLS = dict(
    cinder=("Cinder", "The school of fire", "Your spells set people alight, and hit 7%% harder if they already are. Fire and lava can't hurt you."),
    shadow=("Shadow", "The school of the dark", "Your spells hit 20%% harder from behind. In the dark, your mana comes back 30%% faster."),
    time=("Hours", "The school of time", "Every spell is ready 12%% sooner, and anything that moves you costs 40%% less mana."),
    street=("Street", "The school of street magic", "You often still have the thing you just used up (two times in five). Parrying or bottling a spell gives you mana back."))
for school, (name, line, gift) in SCHOOLS.items():
    lang.update({f"school.projectmagus.{school}": name, f"school.projectmagus.{school}.line": line, f"school.projectmagus.{school}.gift": gift})
recipe("training_dummy", ["minecraft:hay_block", "minecraft:stick", "minecraft:stick", "minecraft:string", "minecraft:leather"], "projectmagus:grimoire")
recipe("imbuing_altar", ["minecraft:enchanting_table", "minecraft:crying_obsidian", "minecraft:netherite_scrap", "minecraft:amethyst_block"], "projectmagus:grimoire")
recipe("duelling_board", ["minecraft:dark_oak_planks", "minecraft:dark_oak_planks", "minecraft:gold_ingot", "minecraft:ink_sac", "minecraft:paper"], "projectmagus:grimoire")
recipe("offering_pedestal", ["minecraft:polished_deepslate", "minecraft:polished_deepslate", "minecraft:gold_ingot", "minecraft:amethyst_shard"], "projectmagus:grimoire")
for block in ("imbuing_altar", "offering_pedestal", "duelling_board"):
    save(f"data/projectmagus/loot_table/blocks/{block}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"projectmagus:{block}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
save("data/minecraft/tags/block/mineable/pickaxe.json", {"values": ["projectmagus:imbuing_altar", "projectmagus:offering_pedestal", "projectmagus:kilnsteel_ore"]})
save("data/minecraft/tags/block/needs_iron_tool.json", {"values": ["projectmagus:kilnsteel_ore"]})
save("data/minecraft/tags/block/mineable/shovel.json", {"values": ["projectmagus:casting_sand_bed"]})
save("data/projectmagus/tags/item/repairs_kilnsteel.json", {"values": ["projectmagus:raw_kilnsteel"]})
save("data/projectmagus/loot_table/blocks/kilnsteel_ore.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "projectmagus:raw_kilnsteel", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}}, {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"}]}]}]})
def chest(name, *pools):
    def entry(item, weight, low, high):
        return {"type": "minecraft:item", "name": item if ":" in item else "projectmagus:" + item, "weight": weight, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]}
    save(f"data/projectmagus/loot_table/chests/{name}.json", {"type": "minecraft:chest", "pools": [{"rolls": rolls if isinstance(rolls, int) else {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]}, "entries": [entry(*e) for e in entries]} for rolls, entries in pools]})


chest("waystation", (1, [("scorched_map", 1, 1, 1)]), ((3, 5), [("raw_kilnsteel", 6, 2, 5), ("everember", 4, 1, 2), ("casting_sand", 4, 1, 3), ("minecraft:bread", 4, 2, 4), ("minecraft:iron_ingot", 3, 2, 5), ("minecraft:golden_carrot", 2, 2, 4), ("minecraft:iron_pickaxe", 1, 1, 1)]))
chest("kennel", ((3, 5), [("everember", 6, 1, 3), ("raw_kilnsteel", 3, 1, 3), ("minecraft:bone", 5, 2, 6), ("minecraft:gold_ingot", 2, 1, 4), ("minecraft:diamond", 1, 1, 2)]))
chest("casting_yard", ((3, 6), [("raw_kilnsteel", 6, 3, 7), ("casting_sand", 6, 2, 5), ("minecraft:iron_ingot", 3, 3, 7), ("everember", 2, 1, 2), ("minecraft:diamond", 1, 1, 3), ("hell_shard", 1, 1, 1)]))
save("data/projectmagus/loot_table/blocks/casting_sand_bed.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "projectmagus:casting_sand"}]}]})
save("data/minecraft/tags/block/mineable/axe.json", {"values": ["projectmagus:duelling_board"]})
SKILLS = {
    "wellspring": ("Wellspring", "Mana comes back 20%% faster."),
    "reservoir": ("Reservoir", "20 more maximum mana."),
    "quickening": ("Quickening", "Spells are ready 6%% sooner."),
    "ferocity": ("Ferocity", "Your magic hits 5%% harder."),
}
for key, (name, text) in SKILLS.items():
    for i in range(1, 4):
        lang[f"skill.projectmagus.{key}_{i}"] = name + " " + "I" * i
        lang[f"skill.projectmagus.{key}_{i}.desc"] = text.replace("%%", "%")
for key, name, text in [
    ("featherfall", "Featherfall", "You never take fall damage."),
    ("sure_footed", "Sure-Footed", "Casting no longer slows you down."),
    ("double_step", "Double Step", "Blink can be used twice in a row. The spare takes 6 seconds to come back."),
    ("flow", "Flow", "You have longer to cancel into your next spell after a hit."),
    ("relentless", "Relentless", "Long combos lose less damage: down to 60% instead of 45%."),
    ("riposte", "Riposte", "A parry charges your next attack, like a full Aegis does."),
    ("soul_harvest", "Soul Harvest", "Killing with magic gives back 25 mana."),
    ("blood_pact", "Blood Pact", "Short of mana? Pay the rest in health. Switch it off if you'd rather not."),
    ("siphon", "Siphon", "Your magic heals you for 8% of the damage it does."),
    ("stoneskin", "Stoneskin", "It takes twice as hard a hit to break your concentration."),
    ("second_wind", "Second Wind", "Below 40% health, your mana comes back twice as fast."),
    ("last_breath", "Last Breath", "A killing blow leaves you on 3 hearts instead. Once every 5 minutes."),
]:
    lang[f"skill.projectmagus.{key}"], lang[f"skill.projectmagus.{key}.desc"] = name, text
save("data/projectmagus/damage_type/slam.json", {"message_id": "projectmagus.slam", "exhaustion": 0.1, "scaling": "when_caused_by_living_non_player"})
lang["death.attack.projectmagus.slam"] = "%1$s was thrown into a wall"
lang["death.attack.projectmagus.slam.item"] = lang["death.attack.projectmagus.slam.player"] = "%1$s was thrown into a wall by %2$s"
save("data/projectmagus/damage_type/backlash.json", {"message_id": "projectmagus.backlash", "exhaustion": 0.1, "scaling": "never"})
lang["death.attack.projectmagus.backlash"] = lang["death.attack.projectmagus.backlash.player"] = "%1$s held more than human hands can hold"
save("data/projectmagus/damage_type/strike.json", {"message_id": "projectmagus.strike", "exhaustion": 0.1, "scaling": "when_caused_by_living_non_player"})
lang["death.attack.projectmagus.strike"] = "%1$s lost a fist fight"
lang["death.attack.projectmagus.strike.item"] = lang["death.attack.projectmagus.strike.player"] = "%1$s lost a fist fight with %2$s"
DARK = dict(grasp_of_the_deep="was dragged down by something under the floor", gaze_of_the_deep="was seen by Noctharoth", devouring_dark="was in the dark when it closed", swallowed="was swallowed by Noctharoth", rend_the_veil="was torn open along with the world", shadowstitch="left without their shadow", closing_night="didn't find the way out of the night", dead_constellation="was joined to the stars",
            own_shadow="was caught by their own shadow", veil_of_nothing="was given back what they threw", shade_step="was standing where Noctharoth came up", the_eye_opens="looked", black_sunfall="was under the black sun")
for name, words in DARK.items():
    save(f"data/projectmagus/damage_type/{name}.json", {"message_id": f"projectmagus.{name}", "exhaustion": 0.1, "scaling": "never"})
    for end in ("", ".player", ".item"):
        lang[f"death.attack.projectmagus.{name}{end}"] = "%1$s " + words
DUKE = dict(dukes_sword="was cut down by Azberith", dukes_chain="was dragged in by Azberith", pyre="was in the way of the pyre", brimstone="was under the brimstone", body_and_soul="wasn't there when their body needed them", overfed="let Gluttony be sick on them", sea_of_fire="fell into the sea of fire", freed_souls="was pulled apart by everybody he ever bought")
for name, words in DUKE.items():
    save(f"data/projectmagus/damage_type/{name}.json", {"message_id": f"projectmagus.{name}", "exhaustion": 0.1, "scaling": "never"})
    for end in ("", ".player", ".item"):
        lang[f"death.attack.projectmagus.{name}{end}"] = "%1$s " + words
FORGED = dict(lava_bomb="stood where a volcano was aiming", slag_bite="was run down by slag hounds", heavy_hand="was flattened by something Solenne never finished", still_hot="followed somebody in kilnsteel too closely")
for name, words in FORGED.items():
    save(f"data/projectmagus/damage_type/{name}.json", {"message_id": f"projectmagus.{name}", "exhaustion": 0.1, "scaling": "never"})
    for end in ("", ".player", ".item"):
        lang[f"death.attack.projectmagus.{name}{end}"] = "%1$s " + words
LIGHT = dict(sword_of_michael="was found wanting by Michael", spear_of_light="was standing where the light came down", six_wings="was in the way of six wings", sword_of_day="didn't jump over the sword", verdict="wasn't standing where they kept their word", fall_from_grace="fell a very long way", aegis_of_dawn="ran into Michael's shield")
for name, words in LIGHT.items():
    save(f"data/projectmagus/damage_type/{name}.json", {"message_id": f"projectmagus.{name}", "exhaustion": 0.1, "scaling": "never"})
    for end in ("", ".player", ".item"):
        lang[f"death.attack.projectmagus.{name}{end}"] = "%1$s " + words
recipe("black_effigy", ["minecraft:nether_star", "minecraft:wither_skeleton_skull", "minecraft:echo_shard", "minecraft:echo_shard", "minecraft:crying_obsidian", "minecraft:crying_obsidian", "minecraft:ender_eye", "minecraft:ink_sac", "minecraft:nautilus_shell"], "minecraft:nether_star")
DAMAGING = [s for s, v in SPELLS.items() if v[5]] + list(MYTHICS) + list(ULTIMATES) + [s for s, v in [*FORBIDDEN.items(), *HALLOWED.items()] if v[4]] + ["salt_burn", "slam", "backlash", "strike"] + list(DARK) + list(DUKE) + list(LIGHT) + list(FORGED)
save("assets/projectmagus/lang/en_us.json", lang)
save("assets/projectmagus/lang/en_gb.json", lang)

# Combos land hits in quick succession, so they can't be blanked by the usual half second of damage immunity.
# SpellEngine scales long combos down instead.
save("data/minecraft/tags/damage_type/bypasses_cooldown.json", {"values": [f"projectmagus:{s}" for s in DAMAGING]})
# The mod sets its own knockback, so vanilla's shouldn't stack on top.
save("data/minecraft/tags/damage_type/no_knockback.json", {"values": [f"projectmagus:{s}" for s in DAMAGING]})
save("data/minecraft/tags/damage_type/is_lightning.json", {"values": ["projectmagus:skybreaker"]})
save("data/minecraft/tags/damage_type/bypasses_armor.json", {"values": ["projectmagus:last_rites"]})
save("data/minecraft/tags/damage_type/is_freezing.json", {"values": ["projectmagus:frost_fangs"]})
save("data/minecraft/tags/damage_type/is_fire.json", {"values": ["projectmagus:ember_lash", "projectmagus:wyrmfire", "projectmagus:phoenix_rise", "projectmagus:fire_eater", "projectmagus:living_flame"]})
print("data done")
