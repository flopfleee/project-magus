# The Crossing. Run from inside data.py, which has everything that this needs.
SUBTITLES_ = dict(crossing_open="A road opens", crossing_air="The market goes on", door_step="A door, and then another one", penny="Coins", card_flip="A card is turned over", paper="Paper", market_murmur="Somebody makes an offer", footpad_snicker="Somebody laughs, quietly",
                  footpad_hurt="A footpad yelps", troll_grumble="A troll clears its throat", chain_rattle="Chains", seal_slam="Something is stamped", quill_scratch="A pen scratches", quill_hit="A pen lands", collector_reach="The Collector holds out a hand",
                  collector_swing="A scythe", collector_hurt="The Collector objects", collector_gone="Everything is given back", clock_tick="A tick")
for k, v in SUBTITLES_.items():
    lang["subtitles.projectmagus." + k] = v
T_ = {
    "biome.projectmagus.crossing": "The Crossing",
    # Getting in.
    "hint.projectmagus.crossing.roads": "It wants a crossroads: a path block, with at least three more going away from it on every side",
    "hint.projectmagus.crossing.seal": "You can hear a market, but not find it. Whatever's in the Gloaming isn't finished with you yet",
    "hint.projectmagus.crossing.leave": "Bring what people have always left here: a gold nugget, a sheet of paper and a pinch of salt",
    "hint.projectmagus.crossing.fell": "You fall past a lot of lamps, and then you're above them",
    "message.projectmagus.crossing.arrive": "The Crossing. Every crossroads there has ever been, all at once.",
    "message.projectmagus.crossing.look": "There's a market in the middle of it. Follow the mark at the top of the screen, or read a signpost. Doors go somewhere else, and always come back. If you fall off, you'll land somewhere.",
    "message.projectmagus.crossing.found": "The Night Market",
    "message.projectmagus.crossing.found.sub": "It has never once shut",
    "message.projectmagus.crossing.how": "Nobody can hurt you in here. Everything is paid for in crossing pennies. There's a card table, a post office, and one stall whose owner is always out. People leave things on her counter.",
    "screen.projectmagus.crossing.market": "Night Market, %sm", "screen.projectmagus.crossing.court": "The Court, %sm", "screen.projectmagus.crossing.parcel": "Parcel, %sm",
    # Signs.
    "hint.projectmagus.signpost.home": "It points at four places that you've never heard of",
    "message.projectmagus.sign.at": "The signpost says that this is %s.",
    "message.projectmagus.sign.market": "The Night Market: about %s blocks %s.",
    "message.projectmagus.sign.court": "In red, and not in the same paint: The Court, about %s blocks %s.",
    "message.projectmagus.sign.door": "The door here comes out about %s blocks %s.",
    "land.projectmagus.meadow": "somewhere in the hills", "land.projectmagus.harvest": "the edge of somebody's farm", "land.projectmagus.desert": "a well, three days from anything", "land.projectmagus.snow": "the far side of a mountain",
    "land.projectmagus.town": "the end of somebody's street", "land.projectmagus.ash": "a good way down", "land.projectmagus.pale": "nowhere that has a name", "land.projectmagus.jungle": "a road that got lost",
    # On the road.
    "message.projectmagus.road.toll.0": "Troll: Bridge. Penny.", "message.projectmagus.road.toll.1": "Troll: One penny. It's always been a penny.", "message.projectmagus.road.toll.2": "Troll: I keep it up. You walk on it. One penny.",
    "message.projectmagus.road.toll.thanks.0": "Troll: Mind how you go.", "message.projectmagus.road.toll.thanks.1": "Troll: See? Easy.", "message.projectmagus.road.toll.thanks.2": "Troll: She always paid as well. And it was her road.",
    "message.projectmagus.road.toll.past": "Troll: That's the one thing. That's the ONE thing.",
    "hint.projectmagus.robbed": "It had %s pennies off you. Catch it and you'll get them back",
    "hint.projectmagus.snail.full": "It isn't hungry. Try again in a bit",
    "hint.projectmagus.pocket_door": "It only folds out in the Crossing, and not in the middle of a fight with the Collector",
    "hint.projectmagus.coin.heads": "Heads. Your next hit does half as much again", "hint.projectmagus.coin.tails": "Tails. Your next spell is free",
    "hint.projectmagus.sealed": "%s has been repossessed", "hint.projectmagus.unsealed": "You have everything back",
    # The cards.
    "screen.projectmagus.cards": "Higher or Lower",
    "screen.projectmagus.cards.higher": "Higher", "screen.projectmagus.cards.lower": "Lower", "screen.projectmagus.cards.take": "Take %s", "screen.projectmagus.cards.stake": "Stake %s",
    "screen.projectmagus.cards.purse": "You have %s", "screen.projectmagus.cards.pot": "On the table: %s",
    "screen.projectmagus.cards.say.waiting": "How much?", "screen.projectmagus.cards.say.start": "Higher or lower than that?", "screen.projectmagus.cards.say.right": "Right. Again, or take it?",
    "screen.projectmagus.cards.say.lost": "No. That's mine, then.", "screen.projectmagus.cards.say.took": "You took %s. Very sensible.", "screen.projectmagus.cards.say.won": "Five in a row. %s, and please go away.",
    "hint.projectmagus.cards.broke": "You haven't got that many pennies",
    # The post.
    "message.projectmagus.post.where": "It's going to a signpost about %s blocks %s of here. Right-click the post when you get there.",
    "message.projectmagus.post.done": "Delivered. %s pennies.", "message.projectmagus.post.stamp": "There's a stamp on the envelope that you've never seen before, and nobody has posted it. You might know somebody who'd like it.",
    "message.projectmagus.post.gone": "You've lost the parcel. The post office will hear about it.", "message.projectmagus.post.late": "It's too late to be worth delivering. It goes home by itself.", "message.projectmagus.post.broken": "Something inside the parcel goes crunch.",
    "hint.projectmagus.post.soon": "Half a minute left on that parcel",
    # Her stall.
    "hint.projectmagus.stall.twice": "There's already one of those on the counter",
    "message.projectmagus.stall.left.coin": "You leave the coin. Somebody has worn a small round place in the wood for it.", "message.projectmagus.stall.left.card": "You leave the card. The next time you look, there's a seven on it.", "message.projectmagus.stall.left.stamp": "You leave the stamp. There's an envelope under the counter with a space for one.",
    "message.projectmagus.stall.all": "A long way under the floor, somebody turns over a page, and stops. He counts something twice. Then he rings for a man.",
    "message.projectmagus.stall.court": "The Collector is waiting for you at the Court. The mark at the top of the screen will take you there. Bring flasks.",
    "message.projectmagus.stall.line": "%s: %s",
    "message.projectmagus.stall.struck": "No need for that. The price has gone up.",
    # What they say.
    "message.projectmagus.stall.traveller.0": "I only came out for bread. What year is it where you are?", "message.projectmagus.stall.traveller.1": "If you fall off, don't make a fuss. It only makes you land harder.", "message.projectmagus.stall.traveller.2": "Pay the trolls. It's a penny. I've seen what happens over a penny.",
    "message.projectmagus.stall.traveller.3": "The doors swap. Whatever's behind this one has this one behind it. I drew a map once, and it's a horrible map.", "message.projectmagus.stall.traveller.4": "There's men in tall hats about. They ask you what you've got, and then they write it down.", "message.projectmagus.stall.traveller.5": "The lady with the green stall? No, never met her. I've been coming for forty years. She's just popped out.",
    "message.projectmagus.stall.traveller.6": "I left a penny at the crossroads by our house every new moon, and I always wondered where it went. Well. There's a jar.", "message.projectmagus.stall.traveller.7": "Feed the snails. They've come a long way, and they're carrying your letters.",
    "message.projectmagus.stall.cook.0": "Pie. Don't ask.", "message.projectmagus.stall.cook.1": "You look like you've been walking. Sit. Eat. Pay first.", "message.projectmagus.stall.cook.2": "It's all fresh today. Every day's today here, so you can't say fairer.",
    "message.projectmagus.stall.alchemist.0": "Blue for the head, red for the rest of you. Don't mix them up in front of anybody.", "message.projectmagus.stall.alchemist.1": "Salt? For a crossroads? Good. Nobody does that any more.", "message.projectmagus.stall.alchemist.2": "Everything here has been tested. Mostly by me. I used to have a beard on both sides.",
    "message.projectmagus.stall.clothier.0": "That's a good coat, that. It's been round the world, and only twice on the same person.", "message.projectmagus.stall.clothier.1": "No returns. I don't mean the coat, I mean you'll be lucky if it stops anything.", "message.projectmagus.stall.clothier.2": "Turn round. Yes. No. Yes.",
    "message.projectmagus.stall.bookseller.0": "I don't buy books from anybody in a tall hat. You shouldn't either.", "message.projectmagus.stall.bookseller.1": "Torn pages, yes. Same book, different bits of it. I've never had the whole thing. I don't think she wanted one person to.", "message.projectmagus.stall.bookseller.2": "You can read it here, but I'll watch your thumbs.",
    "message.projectmagus.stall.cartographer.0": "It's accurate. It's accurate to last Thursday.", "message.projectmagus.stall.cartographer.1": "A door, folded up. It only goes here. That's the best place to go, in my opinion.", "message.projectmagus.stall.cartographer.2": "I did the coastline from memory, so mind your feet.",
    "message.projectmagus.stall.curios.0": "I can't tell you where I got it. I mean that I can't. It was just there one morning.", "message.projectmagus.stall.curios.1": "The card? It's blank. It's from a pack of fifty-two, and it makes fifty-three.", "message.projectmagus.stall.curios.2": "Touch it if you like. You'll have to buy it, then.",
    "message.projectmagus.stall.exchange.0": "Gold, emeralds, bits of wolf. It's all pennies in the end.", "message.projectmagus.stall.exchange.1": "The rate's the rate. It's been the rate since there were rates.", "message.projectmagus.stall.exchange.2": "Somebody tried to change a soul with me last week. I said, you want the other fellow, and he's not nice.",
    "message.projectmagus.stall.gambler.0": "Sit down. It's very simple. I'm told that's the trouble with it.", "message.projectmagus.stall.gambler.1": "She taught me this. She let me win for a month, and I never noticed, and then I owed her a house.", "message.projectmagus.stall.gambler.2": "I've got one unlucky penny, and I can't get rid of it. I keep winning it back.",
    "message.projectmagus.stall.gambler.beaten": "Fine. Here. Have the lucky one. It was hers, and it's never done me any good.",
    "message.projectmagus.stall.post.take.0": "Nothing special about this one. It's only late.", "message.projectmagus.stall.post.take.1": "This one's fragile. If you get knocked about, or you drop off something, that's that.", "message.projectmagus.stall.post.take.2": "Somebody else wants this one. They don't know what it is either. Keep moving.",
    "message.projectmagus.stall.post.still": "You've still got the last one. About %s blocks %s. Off you go.",
    # Him.
    "entity.projectmagus.collector": "The Collector",
    "message.projectmagus.collector.arrive": "Collector: Good evening. I represent a party below. I'm told that you have some magic.",
    "message.projectmagus.collector.arrive.demand": "Collector: The third clause says that he shall have whatever they leave behind. They left it behind. You've been using it. I'll take it now, please, and there's the interest.",
    "message.projectmagus.collector.repossess": "Collector: I'll have that one.", "message.projectmagus.collector.interest": "Collector: It does add up, doesn't it.", "message.projectmagus.collector.bailiffs": "Collector: These gentlemen are with me.",
    "message.projectmagus.collector.audit.0": "Collector: Let's go through it line by line.", "message.projectmagus.collector.audit.1": "Collector: And the other column.", "message.projectmagus.collector.audit.2": "Collector: And again, to be sure.",
    "message.projectmagus.collector.contract": "Collector: It's all here, in writing. You can't argue with it. People have tried.",
    "message.projectmagus.collector.contract.again": "Collector: Three people. Three out of six. It doesn't signify. It's still signed. Look.",
    "message.projectmagus.collector.hint": "There are pages lying about the court, and they aren't his. Walk into one to pick it up, and then hit him with it.",
    "message.projectmagus.collector.hint.again": "Three more of them. Make him read it aloud.",
    "message.projectmagus.collector.patience": "Collector: Nothing to say? No. They never have.",
    "message.projectmagus.collector.deed.0": "He reads it out, and he can't stop himself: \"To whoever's cold. I don't need it back. Solenne.\"",
    "message.projectmagus.collector.deed.1": "He reads it out: \"For anyone who has to go home in the dark. With love. Vayle.\"",
    "message.projectmagus.collector.deed.2": "He reads it out, quite quietly: \"I'd like them to have it. I hope that's all right. Gorrim.\"",
    "message.projectmagus.collector.deed.3": "He reads it out: \"I have counted it, and there is enough for everybody. Astrien.\"",
    "message.projectmagus.collector.deed.4": "He reads it out: \"I've thought about it for a very long time, and yes. Ansur.\"",
    "message.projectmagus.collector.deed.5": "He reads it out: \"All of it, from all of us, to all of them. Given. I had it written down, because I knew that somebody would come round. Morrowen.\"",
    "message.projectmagus.collector.reads": "Collector: It says... it says given. That'll be a mistake. That'll be a clerk.",
    "message.projectmagus.collector.reads.again": "Collector: Given. Given. Given. They all say... It was never left behind at all.",
    "message.projectmagus.collector.end1": "Collector: Nine hundred years I've been doing this. He told me that it was lost in transit.",
    "message.projectmagus.collector.end2": "Collector: I'll have to write it up. He'll read it. He reads all of them. And then he'll know that there was something to have, and that he can't have it.",
    "message.projectmagus.collector.end3": "Collector: I don't think that I'll be in tomorrow. Good evening.",
    "message.projectmagus.collector.trusted": "Three of seven. Somewhere a long way down, somebody has started to laugh, and it isn't because anything's funny.",
    "message.projectmagus.collector.reward": "Everything that he ever wrote down goes back to whoever it came from. He's left his pen.",
    "hint.projectmagus.collector.stay": "There's some paperwork first", "hint.projectmagus.collector.contract": "Nothing gets past the contract. Find a page that says something else", "hint.projectmagus.collector.carry": "You have a deed of gift. Hit him with it",
    # Things.
    "item.projectmagus.crossing_penny": "Crossing Penny", "item.projectmagus.crossing_penny.tooltip": "There's a face on it, but it's turned away. Good at any stall in the Night Market.",
    "item.projectmagus.pinch_of_salt": "Pinch of Salt", "item.projectmagus.pinch_of_salt.tooltip": "Leave it at a crossroads, with a gold nugget and a sheet of paper, and hold up your grimoire.",
    "item.projectmagus.parcel": "Parcel", "item.projectmagus.parcel.tooltip": "Take it to the signpost that it's addressed to. Don't lose it.",
    "item.projectmagus.pocket_door": "Pocket Door", "item.projectmagus.pocket_door.tooltip": "Use it in the Crossing and you're back at the Night Market. Works once.",
    "item.projectmagus.lucky_penny": "Lucky Penny", "item.projectmagus.lucky_penny.tooltip": "It always lands the right way up. Somebody at the market might want it back. Leave it on the stall that's shut.",
    "item.projectmagus.blank_card": "Blank Card", "item.projectmagus.blank_card.tooltip": "It isn't a mistake. It's been played so often that it's worn off. Leave it on the stall that's shut.",
    "item.projectmagus.first_stamp": "Unfranked Stamp", "item.projectmagus.first_stamp.tooltip": "One penny, and a picture of a door. Leave it on the stall that's shut.",
    "item.projectmagus.crossing_seal": "Seal of the Crossing", "item.projectmagus.crossing_seal.tooltip": "It was holding the jar shut. Three of seven.",
    "item.projectmagus.wrens_coin": "Wren's Coin", "item.projectmagus.wrens_coin.tooltip": "Right-click to flip it. Heads, and your next hit does half as much again. Tails, and your next spell is free. Every 25 seconds.",
    "item.projectmagus.road_page": "Folded Page", "item.projectmagus.road_page.tooltip": "Right-click to put it back in the book.",
    "screen.projectmagus.pages.road": "Somebody in the Crossing will have it. Try the bookseller, or the post.", "screen.projectmagus.pages.stall": "Under the counter of a stall that's always shut.", "screen.projectmagus.pages.ledger": "The Collector has it written down.",
    "block.projectmagus.waystone": "Waystone", "block.projectmagus.signpost": "Signpost", "block.projectmagus.wayward_door": "Wayward Door", "block.projectmagus.way_out": "The Way Home",
    "item.projectmagus.swordstick": "Swordstick", "arm.projectmagus.swordstick": "Every third hit in a row goes straight through, and hits whoever's behind as well.",
    "item.projectmagus.marked_deck": "Marked Deck", "arm.projectmagus.marked_deck": "Right-click to throw three cards. They go through people, and hit them again on the way back.",
    "item.projectmagus.bailiffs_stamp": "Bailiff's Stamp", "arm.projectmagus.bailiffs_stamp": "Each hit stamps them. The third one goes off.",
    "item.projectmagus.azberiths_quill": "Azberith's Quill", "arm.projectmagus.azberiths_quill": "Right-click to draw a line fourteen blocks long. It hurts everybody that it goes through.",
}
lang.update(T_)
for n, name in dict(footpad="Footpad", bailiff="Bailiff", toll_troll="Toll Troll", pack_snail="Pack Snail", stallkeeper="Stallkeeper", dart="Quill", deed="Deed of Gift").items():
    lang["entity.projectmagus." + n] = name
    lang[f"item.projectmagus.{n}_spawn_egg"] = name + " Spawn Egg"
lang["item.projectmagus.collector_spawn_egg"] = "Collector Spawn Egg"
lang["item.projectmagus.collector_spawn_egg.tooltip"] = "Takes you to the Court, in the Crossing. He'll be expecting you."
for n, name in dict(traveller="Traveller", cook="Cook", alchemist="Alchemist", clothier="Clothier", bookseller="Bookseller", cartographer="Cartographer", curios="Curio Seller", exchange="Moneychanger", gambler="Gambler", postmistress="Postmistress").items():
    lang["entity.projectmagus.stallkeeper." + n] = name
for key, (name, does) in dict(
    wayfarer_hat=("Wayfarer's Hat", "Monsters that you kill drop a crossing penny or two, wherever you are."),
    wayfarer_coat=("Wayfarer's Coat", "One blow in ten misses you."),
    wayfarer_trousers=("Wayfarer's Trousers", "You step straight up onto full blocks."),
    wayfarer_boots=("Wayfarer's Boots", "You're 18% faster on anything that somebody built to walk on: paths, planks, bricks and bridges."),
    tally_hat=("The Tallyman's Hat", "Every kill cuts a notch, up to five. Your next hit spends them, for 12% more each."),
    seven_league_boots=("Seven-League Boots", "Run for a second and a half, and your next jump is a very long one. Falling doesn't hurt."),
    sleight_glove=("Sleight-of-Hand Glove", "Every sixth spell is free.")).items():
    lang["item.projectmagus." + key] = name
    lang["wear.projectmagus." + key] = does
lang.update({"suit.projectmagus.wayfarer": "Wayfarer's Clothes", "suit.projectmagus.wayfarer.two": "You're lucky. 12% of your hits do double.", "suit.projectmagus.wayfarer.four": "When you get lucky, you get 20 mana and half a heart back as well."})
for key, (name, does) in dict(
    pie=("Crossroads Pie", "Four points of extra armour for %s minutes."),
    chestnuts=("Hot Chestnuts", "You swing 15%% faster for %s minutes."),
    cider=("Mulled Cider", "You're much harder to knock about for %s minutes.")).items():
    lang.update({f"item.projectmagus.meal_{key}": name, f"meal.projectmagus.{key}": does, f"effect.projectmagus.meal_{key}": name})
ROAD = dict(footpad_knife="had their pocket picked, and then some", bailiff_stamp="was filed by a bailiff", bailiff_chain="was brought in by a bailiff", troll_fists="didn't pay the troll", troll_rock="was hit by most of a bridge",
            collector_stamp="was marked as settled", collector_chain="was attached to the Collector's accounts", collector_audit="was standing in the wrong column", collector_scythe="was written off by the Collector", collector_reach="gave the Collector everything",
            collector_interest="couldn't keep up with the interest", quill="was signed for", card="was dealt a bad hand", clock_hand="was pointed out", swordstick="didn't look at the stick", stamped="was stamped three times", underlined="was underlined", palace_maul="was under a hammer", echoed="was hit a second ago")
DAMAGE_ = dict(ROAD)


def hurts(names):
    FORGED.update(names)
    for name, words in names.items():
        save(f"data/projectmagus/damage_type/{name}.json", {"message_id": f"projectmagus.{name}", "exhaustion": 0.1, "scaling": "never"})
        for end in ("", ".player", ".item"):
            lang[f"death.attack.projectmagus.{name}{end}"] = "%1$s " + words


hurts(ROAD)
brew("pinch_of_salt", ["minecraft:quartz", "minecraft:water_bucket"], 4)
brew("meal_pie", ["minecraft:cooked_beef", "minecraft:potato", "minecraft:wheat", "minecraft:wheat", "minecraft:egg"])
brew("meal_chestnuts", ["minecraft:paper", "minecraft:cocoa_beans", "minecraft:cocoa_beans", "minecraft:charcoal"])
brew("meal_cider", ["minecraft:apple", "minecraft:apple", "minecraft:sugar", "minecraft:glass_bottle"])
brew("waystone", ["minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:gold_nugget"], 4)
brew("signpost", ["minecraft:oak_sign", "minecraft:oak_sign", "minecraft:oak_fence", "minecraft:oak_fence"])
for b in ("waystone", "signpost"):
    save(f"data/projectmagus/loot_table/blocks/{b}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"projectmagus:{b}"}]}]})
ROADSIDE = [("crossing_penny", 8, 2, 7), ("minecraft:bread", 4, 2, 4), ("minecraft:apple", 3, 1, 4), ("minecraft:torch", 2, 4, 10), ("minecraft:iron_ingot", 3, 1, 4), ("pinch_of_salt", 3, 1, 3)]
WAYFARER = [("wayfarer_hat", 1, 1, 1), ("wayfarer_coat", 1, 1, 1), ("wayfarer_trousers", 1, 1, 1), ("wayfarer_boots", 1, 1, 1)]
chest("crossing_road", ((3, 5), [*ROADSIDE, ("road_page", 1, 1, 1)]), (1, [("nothing", 16, 1, 1), *WAYFARER]), ((1, 2), [("meal_pie", 3, 1, 1), ("meal_chestnuts", 3, 1, 2), ("mending_flask", 3, 1, 2), ("mana_flask", 3, 1, 2), ("pocket_door", 2, 1, 1)]))
chest("crossing_far", ((3, 6), [*ROADSIDE, ("minecraft:gold_ingot", 3, 2, 5), ("minecraft:diamond", 2, 1, 2), ("minecraft:ender_pearl", 2, 1, 2), ("road_page", 2, 1, 1)]), (1, [("nothing", 14, 1, 1), *WAYFARER, ("tally_hat", 1, 1, 1), ("sleight_glove", 1, 1, 1), ("seven_league_boots", 1, 1, 1), ("swordstick", 1, 1, 1), ("marked_deck", 1, 1, 1)]), ((1, 2), [("moonlit_flask", 3, 1, 2), ("deep_mending_flask", 3, 1, 2), ("pocket_door", 2, 1, 1)]))
chest("crossing_market", ((4, 6), [("crossing_penny", 8, 3, 9), ("minecraft:paper", 4, 2, 6), ("minecraft:string", 3, 2, 5), ("minecraft:emerald", 2, 1, 3), ("road_page", 2, 1, 1)]), (1, [("nothing", 3, 1, 1), ("meal_pie", 1, 1, 1), ("meal_cider", 1, 1, 1)]))
chest("crossing_court", ((3, 5), [("crossing_penny", 8, 6, 14), ("minecraft:paper", 4, 4, 9), ("minecraft:ink_sac", 3, 2, 5), ("minecraft:gold_ingot", 3, 2, 6), ("road_page", 2, 1, 1)]))
save("data/projectmagus/dimension_type/crossing.json", {"ambient_light": 0.34, "attributes": {"minecraft:gameplay/bed_rule": {"can_set_spawn": "never", "can_sleep": "never"}, "minecraft:gameplay/can_start_raid": False, "minecraft:gameplay/respawn_anchor_works": False,
    "minecraft:visual/ambient_light_color": "#9aa4c8", "minecraft:visual/fog_color": "#1c2c40", "minecraft:visual/fog_start_distance": 60.0, "minecraft:visual/fog_end_distance": 230.0, "minecraft:visual/sky_light_factor": 0.0},
    "cardinal_light": "default", "coordinate_scale": 1.0, "has_ceiling": False, "has_ender_dragon_fight": False, "has_fixed_time": True, "has_skylight": False, "height": 256, "infiniburn": "#minecraft:infiniburn_overworld", "logical_height": 256, "min_y": 0,
    "monster_spawn_block_light_limit": 0, "monster_spawn_light_level": 0, "skybox": "none", "timelines": []})
save("data/projectmagus/worldgen/biome/crossing.json", {"attributes": {"minecraft:visual/fog_color": "#1c2c40", "minecraft:audio/ambient_sounds": {"loop": "projectmagus:crossing_air"}}, "carvers": [], "downfall": 0.5,
    "effects": {"water_color": "#3f76c4", "grass_color": "#7ca85a", "foliage_color": "#6a9a4c", "dry_foliage_color": "#a08a50"}, "features": [], "has_precipitation": False, "temperature": 0.6})
save("data/projectmagus/dimension/the_crossing.json", {"type": "projectmagus:crossing", "generator": {"type": "projectmagus:crossing", "biome": "projectmagus:crossing"}})
