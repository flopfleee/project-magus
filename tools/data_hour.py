# The Long Hour. Run from inside data.py, which has everything that this needs.
for k, v in dict(hour_open="A clock strikes, and doesn't finish", hour_air="Rain, not landing", hour_start="Time goes on", hour_stop="Time stops", clock_strike="The great clock strikes", echo_sigh="Somebody says what you just said", hourguard_hurt="Armour is dented",
                 maul_swing="Something very heavy is swung", maul_land="Something very heavy lands", numeral="The hour", king_sigh="The Still King sighs", king_wind="Everything goes the other way", king_hurt="The Still King loses his place", gate_opens="A door that has never been open").items():
    lang["subtitles.projectmagus." + k] = v
K = "Ansur: "
lang.update({
    "biome.projectmagus.long_hour": "The Long Hour",
    # Getting in, and the watch.
    "hint.projectmagus.hour.seal": "The hands move. You still have some business at a crossroads first",
    "hint.projectmagus.hour.noon": "It has to be noon, or midnight, when both of the hands are pointing the same way",
    "hint.projectmagus.hour.fell": "It hadn't quite happened yet",
    "message.projectmagus.hour.arrive": "The Long Hour. It's the same second that it was when you came in.",
    "message.projectmagus.hour.look": "You've been given a watch. Right-click it, and time starts again in here for twenty seconds, for everybody. While it's stopped, falling stones will hold your weight and nothing wakes up unless you go near it. While it's going, the barred gates lift, and people can talk to you.",
    "message.projectmagus.hour.found": "The Great Clock", "message.projectmagus.hour.found.sub": "It's right once",
    "message.projectmagus.hour.how": "It has three cogs missing. One of the court will have picked one up, and they'd want a favour for it. One is in the vault to the west, across a floor that fell in. One is inside the biggest guard that there ever was, in the yard to the east. Put them back, and the throne room opens.",
    "screen.projectmagus.hour.clock": "The Great Clock, %sm", "screen.projectmagus.hour.stopped": "Stopped", "screen.projectmagus.hour.goes": "%ss",
    "hint.projectmagus.watch.nowhere": "It says that it's now. It's probably right",
    "hint.projectmagus.watch.soon": "It hasn't finished stopping", "hint.projectmagus.watch.his": "Not in here. In here it's up to him",
    "hint.projectmagus.cog.taken": "You've had the one that was here",
    "message.projectmagus.clock.needs.0": "There's a small gap with a brass shine to it. Somebody at the party will have picked that one up.",
    "message.projectmagus.clock.needs.1": "There's a gap with silver filings round it. That one rolled as far as the vault, to the west.",
    "message.projectmagus.clock.needs.2": "There's a gap that you could stand up in. Something in the yard to the east is using that one.",
    "message.projectmagus.clock.more": "It fits. %s to go.",
    "message.projectmagus.clock.done": "It fits. The great clock takes a breath, and strikes, once. Behind you, something very tall unlocks itself. There was a bit of paper in the works.",
    "hint.projectmagus.clock.goes": "It's going. You can hear it from everywhere",
    "hint.projectmagus.throne.shut": "It's shut, and it'll stay shut until the great clock goes",
    # The court.
    "message.projectmagus.court.line": "%s: %s",
    "hint.projectmagus.court.still": "They're in the middle of a word. You'd have to start the clock",
    "message.projectmagus.court.ask.seconds": "Oh! You're quick. I'm going to be late, I was only ever going to stop for a minute. You haven't got a few seconds that I could have, have you? Five would do.",
    "message.projectmagus.court.ask.guards": "Would you have a word with the guards? They had an argument about whether he ought to let go of it, and it has got quite out of hand. Four of them would be a start.",
    "message.projectmagus.court.ask.tocks": "There are things running about under the tables, ticking. I've counted six. Could you? I don't like to call anybody.",
    "message.projectmagus.court.ask.echoes": "Somebody keeps walking through here a second after I do. I know it isn't me. There are two of them. Would you see them out?",
    "message.projectmagus.court.ask.archers": "There's a clock hand in the wall just there, and I was standing just there. Could somebody stop them? Three of them, up by the windows.",
    "message.projectmagus.court.still": "Have you done it already? No? No. It does feel as though you only just left.",
    "message.projectmagus.court.thanks": "That was quick! Here, have this, I don't know where it's from. I trod on it during the waltz.",
    "message.projectmagus.court.struck": "I beg your pardon?",
    "message.projectmagus.court.talk.0": "They're about to bring the soup in. I've been looking forward to it for I don't know how long.",
    "message.projectmagus.court.talk.1": "He was going to come down for the dancing. He said that he'd just be a second.",
    "message.projectmagus.court.talk.2": "Did you hear that, just then? It was as if somebody very large had leaned on the other side of a door.",
    "message.projectmagus.court.talk.3": "He can't choose. That's all it is. I've seen him stand in front of two spoons for an afternoon. It isn't that he doesn't care. It's that he doesn't want to be unkind to the other spoon.",
    "message.projectmagus.court.talk.4": "I was going to say something to her, after this dance. I've got it all ready.",
    "message.projectmagus.court.talk.5": "What day is it? He asked me that. I said that it was Tuesday, and he looked so pleased.",
    "message.projectmagus.favour.terms": "%s (%s). Come back to any of them when it's done, and when they can answer.",
    "message.projectmagus.favour.still": "%s: %s of %s.",
    "message.projectmagus.favour.cog": "It's a brass cog. The great clock has a gap that's just that size.",
    "hint.projectmagus.favour.more": "%s: %s of %s", "hint.projectmagus.favour.done": "%s: done. Go and tell one of them",
    "favour.projectmagus.seconds": "Spare seconds", "favour.projectmagus.guards": "Hourguards", "favour.projectmagus.tocks": "Tocks", "favour.projectmagus.echoes": "Echoes", "favour.projectmagus.archers": "Hour archers",
    # Him.
    "entity.projectmagus.still_king": "Ansur, the Still King",
    "message.projectmagus.still_king.arrive": K + "You came in quietly. Thank you. Hardly anybody does.",
    "message.projectmagus.still_king.arrive.sorry": K + "I can't let go of this. I'm so sorry. I'll have to see you out with the other hand.",
    "message.projectmagus.still_king.twelve.0": K + "One. Two. Mind your feet.", "message.projectmagus.still_king.twelve.1": K + "And the other half of the day.", "message.projectmagus.still_king.twelve.2": K + "It's always later than it was.",
    "message.projectmagus.still_king.recall": K + "No, you were over there.", "message.projectmagus.still_king.stop": K + "Just a second.",
    "message.projectmagus.still_king.back": K + "No. No, wait. I can put it back to how it was. I only need another minute.",
    "message.projectmagus.still_king.back.again": K + "I can do it properly this time. I've thought of what to say.",
    "message.projectmagus.still_king.undone": K + "...it doesn't go back. It never has, has it?",
    "message.projectmagus.still_king.undone.again": K + "She said that. Morrowen. She said, it doesn't go back, love, and she put the kettle on.",
    "message.projectmagus.still_king.minute": K + "There. That's a bit better. Where were we?",
    "message.projectmagus.still_king.end1": "He has stopped. He's looking at his hand, the one that isn't holding anything.",
    "message.projectmagus.still_king.end2": K + "I had a day. It was only a small one. There wasn't anything in it. I had it in my pocket, and I was so worried about spending it on the wrong thing.",
    "message.projectmagus.still_king.end3": K + "I think that it was a Tuesday.",
    "message.projectmagus.still_king.end4": K + "If I let go of this, it opens. I always knew that. I never once thought that there might be somebody standing on this side of it.",
    "message.projectmagus.still_king.end5": K + "Would you hold this for me? I'd like to go and see what happens next.",
    "message.projectmagus.still_king.trusted": "Four of seven. Somewhere under Azberith's floor, on a stair with white towers, a gate that had never been open has come open by about the width of a hand.",
    "message.projectmagus.still_king.reward": "Whatever's on the other side of it has stopped pretending to be asleep. It knows what a Black Effigy is for, and so do you.",
    "hint.projectmagus.still_king.stay": "He's holding that door as well", "hint.projectmagus.still_king.back": "He's winding it back. Hit him until he stops", "hint.projectmagus.still_king.stopped": "You can see every bit of it",
    "hint.projectmagus.hourguard.saved": "There wasn't time for it",
    # Things.
    "item.projectmagus.stopped_watch": "Stopped Watch", "item.projectmagus.stopped_watch.tooltip": "Right-click it in the Long Hour to start time for twenty seconds. Again, and it stops early.",
    "item.projectmagus.spare_second": "Spare Second", "item.projectmagus.spare_second.tooltip": "Somebody wasn't using it. Mayflies are made of them, and you can catch those by hand.",
    "item.projectmagus.brass_cog": "Brass Cog", "item.projectmagus.brass_cog.tooltip": "Out of the great clock. Somebody trod on it.", "item.projectmagus.silver_cog": "Silver Cog", "item.projectmagus.silver_cog.tooltip": "Out of the great clock. It rolled.",
    "item.projectmagus.great_cog": "Great Cog", "item.projectmagus.great_cog.tooltip": "Out of the great clock, and then out of a guard, who had it where his heart would go.",
    "item.projectmagus.hour_seal": "Seal of the Long Hour", "item.projectmagus.hour_seal.tooltip": "The sand in it has started to fall. Four of seven.",
    "item.projectmagus.still_hourglass": "Hourglass of the Still King", "item.projectmagus.still_hourglass.tooltip": "Right-click to turn it over. Everything within ten blocks stops for three seconds, and whatever you do to it lands when it starts again. Every 50 seconds.",
    "item.projectmagus.still_page": "Unfinished Page", "item.projectmagus.still_page.tooltip": "Right-click to put it back in the book.",
    "screen.projectmagus.pages.still": "Somebody in the Long Hour was half-way through it. Try an Echo, or ask the court for a favour.", "screen.projectmagus.pages.clock": "Inside the great clock, which needs mending.", "screen.projectmagus.pages.king": "He has it on him.",
    "block.projectmagus.hour_bricks": "Hour Bricks", "block.projectmagus.gilded_hour": "Gilded Hour Bricks", "block.projectmagus.clock_tile": "Clock Tile", "block.projectmagus.clock_face": "Clock Face", "block.projectmagus.still_water": "Water, Half-way Down", "block.projectmagus.still_book": "Dropped Book",
    "block.projectmagus.held_stone": "Falling Stone", "block.projectmagus.ticking_gate": "Gate", "block.projectmagus.hour_gate": "The Way Home", "block.projectmagus.cogwork": "The Great Clock", "block.projectmagus.cog_stand": "Silver Cog", "block.projectmagus.throne_gate": "The Throne Room",
    "item.projectmagus.minute_hand": "Minute Hand", "arm.projectmagus.minute_hand": "Every hit lands again, a second later.",
    "item.projectmagus.hour_hand": "Hour Hand", "arm.projectmagus.hour_hand": "Leave it alone for four seconds, and the next hit does double.",
    "item.projectmagus.palace_maul": "Palace Maul", "arm.projectmagus.palace_maul": "Right-click to jump, and bring it down on everything within five blocks.",
})
for n, name in dict(hourguard="Hourguard", hour_archer="Hour Archer", tock="Tock", hour_echo="Echo", palace_colossus="Palace Colossus", courtier="Courtier", mayfly="Mayfly").items():
    lang["entity.projectmagus." + n] = name
    lang[f"item.projectmagus.{n}_spawn_egg"] = name + " Spawn Egg"
lang["item.projectmagus.still_king_spawn_egg"] = "Still King Spawn Egg"
lang["item.projectmagus.still_king_spawn_egg.tooltip"] = "Takes you to the throne room, in the Long Hour. Go quietly."
for key, (name, does) in dict(
    hourguard_helm=("Hourguard's Helm", "If you haven't hit anything for five seconds, your next hit does 25% more."),
    hourguard_cuirass=("Hourguard's Cuirass", "You take 10% less while you're standing still."),
    hourguard_greaves=("Hourguard's Greaves", "You're half as easy to knock about while you're standing still."),
    hourguard_sabatons=("Hourguard's Sabatons", "Spells cost 20% less while you're standing still."),
    second_hand=("Second-hand Glove", "Every third hit that lands, lands again a second later."),
    colossus_crown=("Crown of the Colossus", "Below half health, you take 20% less, and hardly anything can move you.")).items():
    lang["item.projectmagus." + key] = name
    lang["wear.projectmagus." + key] = does
lang.update({"suit.projectmagus.hourguard": "Hourguard's Armour", "suit.projectmagus.hourguard.two": "Stand still for a second, and the next blow does 40% less.", "suit.projectmagus.hourguard.four": "The blow that would have killed you doesn't. Everything near you stops for a couple of seconds instead. Every five minutes."})
for key, (name, does) in dict(bun=("Yesterday's Bun", "You hit two points harder with whatever's in your hand for %s minutes."), broth=("Endless Broth", "Four points of armour toughness for %s minutes.")).items():
    lang.update({f"item.projectmagus.meal_{key}": name, f"meal.projectmagus.{key}": does, f"effect.projectmagus.meal_{key}": name})
hurts(dict(hour_blade="was told to wait", tock="was wound up", echo_cut="was still standing where they'd been", colossus_maul="was under a palace guard's hammer", colossus_sweep="was swept up by the Palace Colossus", colossus_ring="didn't jump",
           kings_hour="was there when it struck", kings_hand="was cut short by the Still King", kings_sweep="was told the time by the Still King", kings_recall="should have been somewhere else a moment ago"))
brew("meal_bun", ["projectmagus:spare_second", "minecraft:wheat", "minecraft:wheat", "minecraft:sugar"], 2)
brew("meal_broth", ["projectmagus:spare_second", "minecraft:bowl", "minecraft:carrot", "minecraft:potato", "minecraft:beetroot"])
brew("minute_hand", ["minecraft:clock", "minecraft:diamond_sword", *["projectmagus:spare_second"] * 7])
brew("hour_bricks", ["minecraft:calcite"] * 4, 4)
brew("gilded_hour", ["projectmagus:hour_bricks"] * 4 + ["minecraft:gold_ingot"], 4)
brew("clock_tile", ["projectmagus:hour_bricks"] * 4 + ["minecraft:clock"], 8)
for b in ("hour_bricks", "gilded_hour", "clock_tile"):
    save(f"data/projectmagus/loot_table/blocks/{b}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"projectmagus:{b}"}]}]})
GUARD_ = [(f"hourguard_{n}", 1, 1, 1) for n in ("helm", "cuirass", "greaves", "sabatons")]
chest("hour_hall", ((3, 6), [("spare_second", 8, 1, 4), ("minecraft:gold_ingot", 4, 2, 5), ("minecraft:cake", 2, 1, 1), ("minecraft:clock", 2, 1, 1), ("minecraft:candle", 3, 2, 6), ("minecraft:book", 3, 1, 4), ("still_page", 2, 1, 1)]), (1, [("nothing", 8, 1, 1), *GUARD_, ("second_hand", 1, 1, 1)]), ((1, 2), [("meal_bun", 3, 1, 2), ("meal_broth", 3, 1, 1), ("moonlit_flask", 3, 1, 2)]))
chest("hour_battle", ((3, 6), [("spare_second", 6, 1, 3), ("minecraft:iron_ingot", 5, 2, 7), ("minecraft:gold_ingot", 4, 2, 6), ("minecraft:arrow", 3, 6, 16), ("minecraft:diamond", 2, 1, 2), ("still_page", 1, 1, 1)]), (1, [("nothing", 5, 1, 1), *GUARD_, ("minute_hand", 1, 1, 1)]), ((1, 2), [("deep_mending_flask", 4, 1, 2), ("ember_oil", 2, 1, 2)]))
chest("hour_vault", ((4, 7), [("spare_second", 8, 3, 7), ("minecraft:gold_ingot", 4, 4, 9), ("minecraft:diamond", 3, 1, 3), ("minecraft:amethyst_shard", 3, 3, 8), ("still_page", 2, 1, 1)]), (1, [("nothing", 2, 1, 1), *GUARD_, ("minute_hand", 1, 1, 1), ("second_hand", 1, 1, 1), ("colossus_crown", 1, 1, 1)]), ((1, 2), [("deep_mending_flask", 3, 1, 2), ("moonlit_flask", 3, 1, 2)]))
save("data/projectmagus/dimension_type/long_hour.json", {"ambient_light": 0.42, "attributes": {"minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never"}, "minecraft:gameplay/can_start_raid": False, "minecraft:gameplay/respawn_anchor_works": False,
    "minecraft:visual/ambient_light_color": "#d8ccb8", "minecraft:visual/fog_color": "#b8a890", "minecraft:visual/fog_start_distance": 70.0, "minecraft:visual/fog_end_distance": 240.0, "minecraft:visual/sky_light_factor": 0.0},
    "cardinal_light": "default", "coordinate_scale": 1.0, "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True, "has_skylight": False, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
    "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "none", "timelines": []})
save("data/projectmagus/worldgen/biome/long_hour.json", {"attributes": {"minecraft:visual/fog_color": "#b8a890", "minecraft:audio/ambient_sounds": {"loop": "projectmagus:hour_air"}}, "carvers": [], "downfall": 0.5,
    "effects": {"water_color": "#86a8c0", "grass_color": "#93a86a", "foliage_color": "#7f9a5c", "dry_foliage_color": "#a89a60"}, "features": [], "has_precipitation": False, "temperature": 0.6})
save("data/projectmagus/dimension/the_long_hour.json", {"type": "projectmagus:long_hour", "generator": {"type": "projectmagus:long_hour", "biome": "projectmagus:long_hour"}})
