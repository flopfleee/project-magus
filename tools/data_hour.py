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

# And the end of it.
for k, v in dict(risen_wake="Something looks up", risen_claw="The dark is torn", risen_split="There are seven of it", star_land="A dead star lands", world_turn="Down changes its mind", lights_off="Everything goes out", lights_on="A light comes on", risen_gone="Somebody goes round by the other side").items():
    lang["subtitles.projectmagus." + k] = v
N = "Noctharoth: "
P_ = "message.projectmagus.noctharoth_risen."
lang.update({
    "entity.projectmagus.noctharoth_risen": "Noctharoth, Who Has Seen Them", "entity.projectmagus.aeon_copy": "Noctharoth, Who Has Seen Them",
    "message.projectmagus.god.opens": "It isn't dead. A long way under your feet a gate comes open, and it goes out through it to have a proper look. The way is still open. Stay near it if you're going after it.",
    "message.projectmagus.stair.stayed": "You let it go. The gate doesn't shut, but it gets harder to see.",
    "message.projectmagus.stair.lost": "You fall for a long time, past a lot of white towers. Then you're lying down, and it's only night. You can call it again.",
    "message.projectmagus.stair.home": "There's a way down after all. Somebody has left all of the lights on.",
    P_ + "arrive1": N + "There are so many of them.",
    P_ + "arrive2": N + "I put six out myself, and I never once thought to look at one.",
    P_ + "arrive3": N + "I don't know how to have seen this. Make it stop. Or I will.",
    P_ + "snuff": N + "That one. Between two fingers. They used to go out so quietly.",
    P_ + "turn": N + "Which way did they fall? I never could tell.",
    P_ + "still": N + "He held a door with this. I only want to hold you.",
    P_ + "phase2": N + "I remember them. I remember every one of them. Look.",
    P_ + "phase3": N + "Look at them. Look at what I did. Look at them!",
    P_ + "found": "It looks down. So do you. There's nothing under its feet.",
    P_ + "unfound": N + "You didn't know me either.",
    P_ + "alone": "There's nobody left to hide behind.",
    P_ + "freed.solenne": "Solenne's. It gets warm, and then it gets lighter, and then it goes up.",
    P_ + "freed.vayle": "Vayle's. Somebody tucks the dark in round it, and it goes.",
    P_ + "freed.morrowen": "Morrowen's. Somewhere a bell finishes ringing.",
    P_ + "freed.gorrim": "Gorrim's. It says thank you, and it seems surprised to have been asked.",
    P_ + "freed.astrien": "Astrien's. One, it says. That's one.",
    P_ + "freed.ansur": "Ansur's. It doesn't stop to think about it.",
    P_ + "out1": N + "No. No more. I liked it better when I couldn't see what I was doing.",
    P_ + "out2": N + "There. There. Nobody's here. It's only me.",
    P_ + "lit1": "A very long way up, somebody lights a lamp. Then the one next to it.",
    P_ + "lit2": N + "...who's that? Who's doing that?",
    P_ + "lit3": "Three hundred and ten of them. They've all come out to the windows. And then, a good deal later, one more, low down and a long way off, as if somebody had stopped on a road and held up a lantern.",
    P_ + "lit4": "Everything that you've ever learnt comes back to you at once, and there's somebody's hand on your shoulder, and there are a great many hands. Finish it.",
    P_ + "end1": N + "You've put the lights on.",
    P_ + "end2": N + "I didn't mind the light, you know. It was only that it was so sudden. And nobody ever came and told me what it was for.",
    P_ + "end3": N + "Is it like this for you? Every night? And you just go to bed?",
    P_ + "end4": N + "Leave them on. I'll go round by the other side, where it's mine. I won't touch them. I'd only like to know that they're there.",
    P_ + "reward": "It goes. It doesn't shut the gate behind it, and it doesn't seem to want to come in. On the bottom step there's a lantern that wasn't there before, and it's still warm.",
    "message.projectmagus.help.first": "The ground goes red, and something very big and not very well made puts its hand through it. It remembers you. It has been practising.",
    "message.projectmagus.help.vayle": "Somebody hums something, and puts a blanket round you. It's only the dark, she says. It isn't all like him.",
    "message.projectmagus.help.collector": "\"Good evening,\" says somebody in a tall hat. \"I represent a great many parties. I'm told that you have taken some things that were never given to you.\"",
    "message.projectmagus.help.king": "\"I've only got one hand,\" says Ansur, \"but I've had some practice.\" Everything stops. It has to.",
    "message.projectmagus.help.michael": "Something white comes down the stair from the top, very fast. He doesn't say anything. He was there the first time.",
    "message.projectmagus.help.azberith": "\"You owe me,\" says Azberith. \"I'm not having you die owing me.\" It comes up through the floor on chains.",
    "hint.projectmagus.noctharoth_risen.split": "Only one of them is real, and it doesn't cast a shadow",
    "hint.projectmagus.noctharoth_risen.stay": "There isn't any more of it that way",
    "item.projectmagus.last_light": "The Last Light", "item.projectmagus.last_light.tooltip": "The bell rang three hundred and ten times. This is the other one. Right-click, and for twelve seconds your spells cost nothing and hit 25% harder. Every two and a half minutes.",
    "item.projectmagus.noctharoth_risen_spawn_egg": "Risen Noctharoth Spawn Egg", "item.projectmagus.noctharoth_risen_spawn_egg.tooltip": "Opens the gate under you, and takes you to the broken stair for the second half of it.",
    "screen.projectmagus.pages.stair": "On the broken stair, a long way out, for whoever goes after it.",
})
hurts(dict(aeon_star="was hit by a star that had gone out", aeon_fire="was in the way of the oldest fire there is", aeon_dusk="didn't see it get dark", aeon_bell="was counted", aeon_stone="was under a mountain", risen_claw="was torn off the stair", dead_star="was under a dead star", snuffed="went out",
           turned_over="stayed down when down wasn't there", risen_still="didn't turn round", off_the_stair="missed a step"))
save("data/projectmagus/dimension_type/broken_stair.json", {"ambient_light": 0.62, "attributes": {"minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never"}, "minecraft:gameplay/can_start_raid": False, "minecraft:gameplay/respawn_anchor_works": False,
    "minecraft:visual/ambient_light_color": "#a8b0dc", "minecraft:visual/fog_color": "#05050f", "minecraft:visual/fog_start_distance": 80.0, "minecraft:visual/fog_end_distance": 260.0, "minecraft:visual/sky_light_factor": 0.0},
    "cardinal_light": "default", "coordinate_scale": 1.0, "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True, "has_skylight": False, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
    "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "none", "timelines": []})
save("data/projectmagus/worldgen/biome/broken_stair.json", {"attributes": {"minecraft:visual/fog_color": "#05050f"}, "carvers": [], "downfall": 0.0, "effects": {"water_color": "#3f76e4"}, "features": [], "has_precipitation": False, "temperature": 0.5})
