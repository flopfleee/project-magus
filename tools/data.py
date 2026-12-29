"""Builds language, recipes, damage types and tags. Run from the project root: python tools/data.py"""
import json, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "src/main/resources")


def save(path, data):
    path = os.path.join(RES, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(data, open(path, "w"), indent="\t", ensure_ascii=False)


# id: name, description, tell, counter, scroll ingredients, death message
SPELLS = {
    "soul_swarm": ("Soul Swarm", "Eight restless dead circle you, then hunt your target from every side.",
                   "Arms rise and ghosts spiral up for a full second.",
                   "Raise an Ossuary Wall and it eats them. They turn slowly, so a late sidestep works too.",
                   ["minecraft:soul_sand", "minecraft:ghast_tear", "minecraft:soul_lantern"], "was dragged under by %2$s's restless dead", "was dragged under by the restless dead"),
    "ossuary_wall": ("Ossuary Wall", "A wall of snapping skulls. Eats souls, arrows, chains, ice and stars.",
                     "Both fists slam into the floor.",
                     "It has no roof and no back: strike from above, step behind it, or tear it down with Ember Lash.",
                     ["minecraft:bone_block", "minecraft:skeleton_skull", "minecraft:bone_meal"], "", ""),
    "skybreaker": ("Skybreaker", "Leap into the air and pull a thunderbolt out of the sky.",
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
    "void_star": ("Void Star", "A slow, hungry star that drags people in and then collapses.",
                  "Hands roll a dark orb for most of a second.",
                  "Sprint out early, set it off with an arrow or Ember Lash, or send it back with Gale Burst.",
                  ["minecraft:nether_star", "minecraft:crying_obsidian", "minecraft:echo_shard"], "was swallowed by %2$s's star", "was swallowed by a dying star"),
    "titans_rise": ("Titan's Rise", "A stone fist punches up through the floor and pops its target into the air, ready for a combo.",
                    "The ground cracks and glows under your feet.",
                    "It locks on early, so step or Blink off the cracks.",
                    ["minecraft:mossy_cobblestone", "minecraft:clay_ball", "minecraft:piston"], "was uppercut by %2$s's titan", "was uppercut by a titan"),
    "meteor_dive": ("Meteor Dive", "Leap, then crash down fist first. Anyone caught in the air gets ridden into the ground.",
                    "A leap with one burning fist raised.",
                    "Raise a Zenith Aegis and they bounce off it, or Mirror Ward them out of the air.",
                    ["minecraft:fire_charge", "minecraft:heavy_core", "minecraft:gunpowder"], "was flattened by %2$s", "was flattened"),
    "spectral_blades": ("Spectral Blades", "Five swords fan out behind you and fly one after another. They keep a falling target up.",
                        "Swords appear one by one behind the shoulders.",
                        "Mirror Ward bats them back, faster each time. Walls and Stasis stop them too.",
                        ["minecraft:iron_sword", "minecraft:quartz", "minecraft:spectral_arrow"], "was skewered by %2$s's blades", "was skewered by spectral blades"),
    "emerald_fist": ("Emerald Fist", "A giant fist of solid light that carries people off, ideally into a wall.",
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
    "blink": ("Blink", "Dash six blocks the way you are moving. Nothing can touch you on the way.",
              "None. It is gone before you see it.",
              "It never passes through walls and needs a breath after, so aim where they will land.",
              ["minecraft:ender_pearl", "minecraft:sugar", "minecraft:amethyst_shard"], "", ""),
}

SUBTITLES = dict(soul_summon="Souls wail", soul_release="A soul hunts", soul_hit="A soul strikes", wall_rise="Skulls erupt", wall_bite="Skull snaps", wall_crumble="Bones scatter",
                 storm_leap="Thunderous leap", storm_charge="Storm gathers", storm_strike="Lightning strikes", aegis_raise="Aegis rises", aegis_absorb="Aegis drinks the blast",
                 rift_open="A rift tears open", rift_step="Someone steps through a rift", kick_impact="Dropkick lands", mirror_raise="Ward spins up", mirror_parry="Spell parried",
                 chain_cast="Chains rattle", chain_bind="Chains bind", lash_crack="Whip cracks", gale_burst="Gale howls", frost_creep="Ice tears forth", frost_shatter="Ice shatters",
                 void_hum="A star hungers", void_collapse="A star collapses", blink="Someone blinks", fizzle="Spell fizzles", learn="Magic awakens", wall_slam="Someone hits a wall", chain_hurl="Chains hurl", titan_rumble="Ground cracks", titan_erupt="Stone erupts", dive_fall="Something falls fast",
                 dive_impact="Meteor lands", blade_summon="Blades ring out", blade_throw="Blade flies", blade_hit="Blade strikes", fist_form="Light takes shape", fist_punch="Giant fist flies",
                 dawn_burst="Dawn breaks", double_veil="Smoke swirls", double_burst="Double shatters", stasis_open="Time slows", wyrm_rise="Wyrm stirs", wyrm_breath="Wyrm breathes fire")

lang = {
    "itemGroup.projectmagus": "Project Magus",
    "item.projectmagus.grimoire": "Magus Grimoire",
    "item.projectmagus.grimoire.tooltip": "Use to awaken your magic and arrange your spells",
    "entity.projectmagus.rival": "Rival Magus",
    "key.category.projectmagus.spells": "Project Magus",
    "key.projectmagus.grimoire": "Open Grimoire",
    "message.projectmagus.awakened": "Your magic wakes. You have learnt Blink and Mirror Ward.",
    "message.projectmagus.need_grimoire": "Open a Magus Grimoire first",
    "message.projectmagus.already_known": "You already know %s",
    "message.projectmagus.learnt": "You have learnt %s",
    "hud.projectmagus.hits": "hits",
    "hud.projectmagus.chain": "Look to drag, %1$s to throw, %2$s to reel in",
    "hud.projectmagus.staggered": "Staggered",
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
    "commands.projectmagus.spar.won.easy": "You win! Ready for /magus spar medium?",
    "commands.projectmagus.spar.won.medium": "You win! Ready for /magus spar hard?",
    "commands.projectmagus.spar.won.hard": "You win, on hard. Nicely done.",
    "commands.projectmagus.exhibition": "%s faces %s. /magus stop ends it early.",
    "commands.projectmagus.exhibition.winner": "%s wins with %s hearts left",
    "commands.projectmagus.exhibition.draw": "It's a draw",
    "difficulty.projectmagus.easy": "easy",
    "difficulty.projectmagus.medium": "medium",
    "difficulty.projectmagus.hard": "hard",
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


recipe("grimoire", ["minecraft:book", "minecraft:amethyst_shard", "minecraft:lapis_lazuli", "minecraft:glowstone_dust"], "minecraft:book")
for spell, (name, desc, tell, counter, ingredients, by, alone) in SPELLS.items():
    base = f"spell.projectmagus.{spell}"
    lang.update({base: name, base + ".desc": desc, base + ".tell": tell, base + ".counter": counter, f"item.projectmagus.scroll_{spell}": f"Scroll of {name}"})
    recipe("scroll_" + spell, ["minecraft:paper", "minecraft:lapis_lazuli", *ingredients], "projectmagus:grimoire")
    if by:
        save(f"data/projectmagus/damage_type/{spell}.json", {"message_id": f"projectmagus.{spell}", "exhaustion": 0.1, "scaling": "when_caused_by_living_non_player"})
        lang[f"death.attack.projectmagus.{spell}"] = "%1$s " + (by if "%2$s" in by else alone)
        lang[f"death.attack.projectmagus.{spell}.item"] = "%1$s " + by
save("data/projectmagus/damage_type/slam.json", {"message_id": "projectmagus.slam", "exhaustion": 0.1, "scaling": "when_caused_by_living_non_player"})
lang["death.attack.projectmagus.slam"] = "%1$s was thrown into a wall"
lang["death.attack.projectmagus.slam.item"] = lang["death.attack.projectmagus.slam.player"] = "%1$s was thrown into a wall by %2$s"
DAMAGING = [s for s, v in SPELLS.items() if v[5]] + ["slam"]
save("assets/projectmagus/lang/en_us.json", lang)
save("assets/projectmagus/lang/en_gb.json", lang)

# Combos land hits in quick succession, so they can't be blanked by the usual half second of damage immunity.
# SpellEngine scales long combos down instead.
save("data/minecraft/tags/damage_type/bypasses_cooldown.json", {"values": [f"projectmagus:{s}" for s in DAMAGING]})
# The mod sets its own knockback, so vanilla's shouldn't stack on top.
save("data/minecraft/tags/damage_type/no_knockback.json", {"values": [f"projectmagus:{s}" for s in DAMAGING]})
save("data/minecraft/tags/damage_type/is_lightning.json", {"values": ["projectmagus:skybreaker"]})
save("data/minecraft/tags/damage_type/is_freezing.json", {"values": ["projectmagus:frost_fangs"]})
save("data/minecraft/tags/damage_type/is_fire.json", {"values": ["projectmagus:ember_lash", "projectmagus:wyrmfire"]})
print("data done")
