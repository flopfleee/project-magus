# Project Magus

Fluid magic PvP for Minecraft 26.3 (Fabric), by flopfleee. Sixty-four spells, each with a tell you can read and a counter you can land. Hits flow into each other, so good reads turn into combos.

**Needs:** Fabric Loader 0.19.5+, Fabric API, on both client and server. Player Animation Library and Bendable Cuboids are bundled.

## Playing
1. Craft a **Magus Grimoire** (book, amethyst shard, lapis, glowstone dust) and use it. You learn Blink and Mirror Ward.
2. Craft spell scrolls, or find them in structure chests, and use them to learn more. Recipes appear in the recipe book once you own a grimoire.
3. Cast with **R G V B Z X C H**. Press **K** to rearrange spells and read their tells and counters. Search there by name, rarity or what a spell does. All keys are rebindable.

When a spell is aimed at you, an arrow points at the danger and shows which of your spells answer it. Defences and Blink cancel your own casts, so you can always react.

## Rarity
Every spell has a rarity. Rarer ones hit harder and do more to the world, and cost more mana, longer cooldowns and dearer scrolls. They're also harder to find in chests.

| Rarity | Damage and mana | Extra scroll cost | Spells |
|---|---|---|---|
| Common | x1 | none | Blink, Mirror Ward, Ember Lash, Gale Burst, Frost Fangs, Ossuary Wall, Zenith Aegis, Reaper's Crescent, Phoenix Rise, Moon Chakram, Tidebreaker, Will-o'-Wisps, Stone Form, Orbit Wards, Golden Thread, Bad Penny, Spilt Ink |
| Rare | x1.1 | gold ingot | Meteor Dive, Spectral Blades, Scarlet Chains, Grave Hands, Phantom Double, Astral Palm, Trading Places, Hush, Thorn Circle, Damocles, Thousand Hands, Counterspell, Shadow Swim, Echo of Pain, Salt Circle, Bottled Spell, Wings of Wax |
| Epic | x1.25 | diamond | Soul Swarm, Rift Strike, Emerald Fist, Titan's Rise, Sunspear, Stasis, Dawnflare, Raven Form, Sympathy, Upside Down, Puppet Strings, Sanctuary, Shadow Hounds, Doorways, Starfall, True Name, Last Candle |
| Legendary | x1.5 | diamond, netherite scrap | Skybreaker, Void Star, Wyrmfire, Borrowed Time, The Unmaking, Inner Sanctum, Fire Eater |
| Mythic | x1.75 | can't be learnt, see below | Worldsplitter, The Wild Hunt, Death Knell, Colossus, Standstill, Heavenfall |

Meteor Dive, Rift Strike, Emerald Fist, Titan's Rise, Sunspear, Skybreaker, Void Star, Wyrmfire, Starfall, The Unmaking, Fire Eater and every Mythic can break blocks or start fires. Only for players, only where they could break blocks by hand, and never chests. Only Fire Eater cuts obsidian. Turn it off with `spellsBreakBlocks` in the config.

## Clashes
When two big attacks meet head on, they lock. **Mash the strike button** (or any spell key) to push the other one back. Win and they take both. If neither side gives in 3.5 seconds, whoever is ahead wins, and if it's level it blows up in both your faces.

Fire Eater, The Unmaking, Wyrmfire, Sunspear, Emerald Fist and Reaper's Crescent can all clash, in any combination, so a Sunspear thrown into a beam will hold it off. Presses count for more in the last second or so. Clicking faster than ten times a second doesn't help, and a hit from anybody else ends it for whoever was hit. Computer mages will try it too.

## Schools of magic
Pick a school on the **School** page of the grimoire (**K**). Your first is free, and changing later costs 10 levels. Its own spells cost 20% less mana and hit 8% harder, and everybody can see its robes on you (a chestplate covers them, and there's a button to take them off).

| School | What it gives you | Ultimate |
|---|---|---|
| **Cinder** | Your spells set people alight, and hit 7% harder if they already are. Ordinary fire and lava can't hurt you | Living Flame |
| **Shadow** | 20% more damage from behind. In the dark, mana comes back 30% faster | Lights Out |
| **Hours** | Every spell is ready 12% sooner, and movement spells cost 40% less mana | Stolen Hour |
| **Street** | Two times in five, an object spell uses nothing up. Parrying or bottling a spell gives back 10 mana | Full Deck |

The emblem beside your spells fills as you deal damage, take it and parry. When it's full, press **Y**. If you're hit while casting, it doesn't go off and you keep half.

| Ultimate | What it does | The answer |
|---|---|---|
| Living Flame | You're made of fire for 9 seconds: a quarter more damage, and anyone close burns. Die and you get straight back up at 40% health. Ends in an explosion | Water, or a Tidebreaker, puts it out. Otherwise keep away |
| Lights Out | A dome of darkness, 12 blocks each way, for 8 seconds. Nobody in it can see you, and hits from behind do 40% more. Attacking shows you for a moment | Dawnflare ends it. So does leaving. Watch for the eyes, or land a hit to show where they are |
| Stolen Hour | For 7 seconds you're faster and your cooldowns run four times as quickly. Enemies within 14 blocks slow down, along with everything they throw | Get out of range, or Hush them |
| Full Deck | 21 cards circle you for 10 seconds. Every spell throws three more, they steer themselves, and object spells use nothing up | Ossuary Wall stops them, Mirror Ward sends them back, and they can't turn corners |

Counterspell stops any of the four while it's being cast. Medium and hard computer mages belong to a random school and use its ultimate. Ultimates can't be used in 2D matches.

## The dark arts
Stronger magic, at a price that other people can use against you.

**The ritual:** craft a **Ritual Knife** (iron sword, obsidian, gold ingot, nether wart) and use it on flat ground. It draws a circle with three hearts of your blood. Stand five lit black candles on its points and use the knife on the circle again to choose what to ask for. Then stay inside it for 15 seconds, bleeding. The price is taken when it starts. The sky goes red, and everyone within 160 blocks is told roughly where you are. Putting out one candle stops it, and so does leaving the circle.

| Ask for | It wants | You get | It costs you |
|---|---|---|---|
| **Blood** | 10 levels | Short of mana, you pay in health. Spells hit up to 40% harder the less health you have | Three hearts |
| **Hollow Heart** | Totem of Undying | A killing blow leaves you on 2½ hearts, once every 4 minutes | Healing works half as well |
| **Second Shadow** | The enchanted item in your other hand | Two times in five, your shadow casts the same spell you did | Now and then it casts it at you |
| **Borrowed Name** | You forget the spell in your first slot | Learn a spell from every mage you kill | Any True Name works on you as if yours were on it |
| **Open Eye** | 8 levels, Eye of Ender | See a mage's mana, spells and next move | You glow through walls, always |
| **Tithe** | 8 levels | Hell shards, as often as you like | |
| **Cleansing** | 20 levels, golden apple | Undoes every pact and everything your shards bought | You don't get the shards back |

You can hold three pacts. They last through death, until a Cleansing. The first one also teaches you Blood Puppet.

**Hell shards** come out of every ritual: 6 for a pact, 5 for a Tithe. Players with a pact drop a few when another mage kills them. Spend them on the **Damned** page of the grimoire, which appears after your first ritual. Click once to read something and again to buy it. They cost 1, 2, 3 and 4 shards down each branch.

| Branch | 1 | 2 | 3 | 4 | The price, worse with each one |
|---|---|---|---|---|---|
| **Gluttony** | Fire Eater's beam lasts half as long again | Twice as long, reaching 80 blocks | Take fire from 8 blocks away | Devour | Your own beam burns you |
| **Wrath** | Up to 15% harder on low health | Up to 30% | Being hurt can't break your casting on 4 hearts or less | Flay | Shorter Mirror Ward |
| **Greed** | Kills give 40 mana | Kills make every spell ready | Hits steal 4 mana | Black Mass | Slower mana |
| **Pride** | Ultimate charges 25% faster | Lasts 30% longer | Keep the charge if you're interrupted or die | Last Rites | You glow when it's ready |

| Dark spell | What it does | The answer |
|---|---|---|
| Flay | Pulls their soul out for five seconds. Hitting the soul hurts the body | Mirror Ward, Ossuary Wall, or walk back into your soul |
| Blood Puppet | Makes them cast one of their own spells at themselves, and puts it on cooldown | Mirror Ward, Ossuary Wall, Counterspell |
| Black Mass | A circle that drains anyone else in it. Whatever dies there gets up and fights for you | Dawnflare, or step off it |
| Devour | Eats the next spell from the front, heals you, and lets you cast it once | Make them miss. Astral Palm and Fire Eater can't be eaten |
| Last Rites | You both lose half the health you have left | Counterspell, or Mirror Ward so that only they pay |

**Corruption** goes up with every pact and shard, and only a Cleansing lowers that part. Each dark spell adds 6 more, which wears off. It makes your dark spells up to half as strong again, but it shows: veins from 25, eyes from 50, horns from 75. Dawnflare hurts you more the higher it is, enemy Salt Circles burn you from 25, and you heal a quarter less from 75. All three pacts and the whole Damned page come to exactly 100. From 80 you hear whispers, and from 90 the damned start reaching up out of the ground near you. At 100, something comes for you.

None of it works in 2D matches.

### Azberith, Arch Duke of Hell
At 100 corruption the ground opens and the damned climb out, leap on you and drag you under. It takes five seconds. Mash any movement key to kick them off and you can hold out for a few more, but they always win. You can't walk or cast, and you can still be killed while it happens, so it won't get you out of a fight. Then you're in hell, with full health and mana, in front of Azberith. He's the one you made every pact with.

**Each hell belongs to one player.** It's a dimension made for that descent and deleted afterwards, so two people going down at once never meet. You can't dig there, build there or die there. Falling in the fire costs you 2½ hearts and puts you back on the floor. If you leave the game, they come for you again when you're back, and the fight starts over.

**1. The throne.** Nothing touches him while the four totems feeding him stand. Each breaks its own way, and the souls in it fight for you later.

| Totem | How to break it |
|---|---|
| **Gluttony** | It eats every spell. Feed it faster than it can digest and it bursts, so stand back |
| **Wrath** | It laughs at you. Get the Duke to hit it himself, with Brimstone or a thrown sword. Twice does it |
| **Greed** | Only from inside its ring, where it drains your mana |
| **Pride** | Can't be hurt by anyone looking at it. Throw something slow and turn your back. Four of his own blows also do it |

**2. He gets up.** He also uses whatever you swore: with Blood he hits harder as he's hurt, with Hollow Heart he refuses to die once, with Second Shadow every swing comes again from the other side, with Borrowed Name he casts your own last spell at you, and with Open Eye he aims where you're going. When he chains himself to a broken totem he's healing. Break the chain at the totem and he drops to one knee.

**3. The floor goes.** What's left is islands over the fire. He tears your soul out and goes for the body you left behind. Get back to it: every blow on it lands on you.

**The end.** The souls hold him down. Walk up and take it out of his chest.

| His spell | The answer |
|---|---|
| Hooks | Keep moving: chains come up through the circles and hold you there |
| Pyre | Stand in the lit lane, or jump or Blink over the wall |
| Brimstone | Leave the ring, or Zenith Aegis |
| Hurl, Cleave | Mirror Ward, or get out of the line or behind him |
| Guillotine | Step to the side |
| Reel | Mirror Ward, Ossuary Wall, or step to the side |
| Whirl | Jump it, twice |

**Win** and you come back to where you were taken from. Dark spells stop corrupting you, pacts and sins cost you half as much, and you get two more hearts, 20 more mana and a crown of fire. They never come for you again.

**Lose** and the souls you freed carry you back up, without your pacts, corruption, dark spells or the hell shards you had on you. You also lose a heart until you swear a new pact. Everything else you were carrying stays with you.

## Light magic

The other way. It asks for nothing but promises, and it holds you to them.

Craft **Dawn Chalk** (two bone meal, a gold ingot and a sunflower) and use it on flat ground, outdoors, by day. Stand four lit white candles on the points, then use the chalk on the circle again. Kneel there for six seconds to swear a vow. You can keep three.

| Vow | You promise | While you keep it | Its spell |
|---|---|---|---|
| **Honour** | Never to hit a person from behind | Hits from the front do 20% more | Lance of Dawn |
| **Mercy** | Never to hit somebody you have brought to their knees | Anyone you take below a quarter of their health drops to their knees. Spare them for 2.5 seconds and you heal three hearts | Hand of Grace |
| **Courage** | Never to run from a fight you started (24 blocks is running) | You are staggered for a third less time | Stand Fast |
| **Silence** | Never to cast the same spell twice in a row | Every spell is ready 20% sooner | Silent Prayer |
| **Poverty** | Never to carry a relic, or a vessel for one | 60 more mana, and it comes back 25% faster | Open Hands |

- **Slipping:** the first slip is a warning. Another within a minute breaks the vow. Hitting somebody on their knees, or running away, breaks it at once.
- **A broken vow** goes dark, and its spell with it, until you swear it again in a circle for three gold ingots. So if you know what somebody has sworn, turn your back on them.
- **Players and mages** are who Honour and Mercy are about. Mobs don't count.
- None of it works in a 2D match.

### Grace

Keeping vows earns Grace, from 0 to 100: slowly all the time, and faster by killing monsters with them, winning fights, sparing people and beating bosses. Breaking one costs 15. From 50 you have a halo.

### Its spells

| Spell | What it does | How to answer it |
|---|---|---|
| Lance of Dawn | A charge that knocks them a long way back | Sidestep, Mirror Ward or an Ossuary Wall |
| Hand of Grace | Pulls somebody to you and heals them, friend or not. **If they are being dragged to hell, it saves them** | Mirror Ward, if you don't want to go |
| Stand Fast | A banner for seven seconds. Near it, nothing can stagger you | Back off. It can't follow you |
| Silent Prayer | Everything loose in the air within nine blocks turns to feathers | Fists and beams |
| Open Hands | All the mana you have left, as white birds | Ossuary Wall. And then they have no mana |

**You can't have both.** Swearing a pact puts out every vow you have. To come back, *Renounce* in a circle of chalk: that gives up every pact, every shard you have spent, every forbidden spell, and mastery if you had it.

For trying it out: `/magus light vow <vow>`, `break <vow>`, `grace <0-100>` and `forsake`. `/magus light heaven` takes you straight to the Silver City, `/magus light heaven leave` lets you out with nothing won or lost, and `/magus light bless` skips to the end.

## The Silver City

At a hundred Grace they ask for you by name. Nobody drags you anywhere: draw a dawn circle whenever you're ready and choose **Ascend**. It is a city of white towers standing on light, with no sun in it, made for you when you go up and gone when you leave.

**Archangel Michael Demiurgos** is waiting at the gate. He isn't your enemy, and he shows you every blow before he throws it: his sword catches the light, a bell rings, and that is when to parry, block or move.

1. **The gate.** Sword and shield, close up. His shield halves anything that hits him from the front. When he sets himself behind it he *wants* you to hit it, and he'll answer if you do. Parry enough of his blows and he goes down on one knee, where everything hurts him half as much again.
2. **Yourself.** He steps up onto the gate and your own reflection comes out of the light, with your skin, your spells and your vows. Beat it, or if you have sworn Mercy, leave it alone once it kneels.
3. **The wings.** Six of them. He dives (run from the circle, then jump the wave), crosses the whole city with his sword out, throws feathers along the lines he draws on the floor, and swings a blade of light as long as the court, which you have to jump. The edge of the court falls away as he weakens.
4. **The verdict.** Everywhere burns except for one circle for each vow you have kept.

He can't be killed. When he has seen enough he kneels and holds out his sword: go to him and crouch.

- **Win** and you are blessed: two more hearts, a halo, light spells that hit 25% harder for half the mana, Grace that breaking a vow can't take below fifty, and **The Archangel's Sword**.
- **Lose, or leave half way through,** and your Grace drops to fifty. You can't try again until you have a hundred.
- **Break a vow in front of him** and he heals.

## The Kiln
The first of the seven realms. It belonged to Solenne, who never let anything in it go cold. Everybody on a server shares it, and it is laid out differently in every world.

**Getting there:** hold your grimoire up to a **burning blast furnace** and stay put for two and a half seconds. You come in by an old door, standing by itself. The same door takes you home.

**Finding the Forge:** it is somewhere between 440 and 580 blocks away. Any of these will get you there:
- **Waystations** are ruined smithies with a lit tower. Each has a chest with a **Scorched Map** in it. Use the map in the Kiln to unfold it, and the Forge is marked with a red cross. There is always one waystation near the door.
- **Viaducts** are great stone gutters full of molten metal. Five of them run out from the Forge, and all of them lead back to it.
- **The sky** glows over the Forge, and its chimney can be seen smoking from a long way off.

Once you have been inside, furnaces open on its doorstep instead.

**Out on the plates** it is cold. A bar at the top shows how warm you are, and standing still in the open empties it in about a minute and a half. Lava, magma, fire and the Forge warm you up, and so does walking next to a kilnback. So does casting, and fire spells most of all.

**Kilnsteel ore is underground**, never on the surface. Look in the caves, which are long winding holes where the gas got out, or dig. You need an iron pickaxe or better.

| Land | What it is like |
| --- | --- |
| Plates | Slabs of crust with the fire showing between them, chimneys, and giant hands |
| Dunes | Casting sand as far as you can see |
| Spires | Basalt columns, with the most kilnsteel ore under them |
| Scrap | Cogs, chain and ingots the size of carts |
| The glass forest | Basalt trees with glass leaves, lit from the inside, and ember blooms all over the ground |

There are natural arches and rings of standing stones out there as well.

**Volcanoes** come in three sizes, and no two are the same shape:

| State | What it does |
| --- | --- |
| Active | Has a lake of lava in it, and streams of it down the sides. Erupts every few minutes |
| Dormant | Has a lid on, with the light showing through the cracks. Wakes up now and then |
| Extinct | Never erupts. The crater has the richest kilnsteel in the Kiln in its walls |

The ground shakes for 14 seconds before an eruption. Then it throws lava bombs, and each one shows a ring on the ground where it is going to land. They cool down after about a minute, and one in five has kilnsteel ore in the middle of it.

| Place | What is there |
| --- | --- |
| Waystation | A map, supplies, a hearth, and a couple of the Unfinished |
| Kennel | Four slag hounds, and a chest of everember |
| Camp | Three tents, a pot on the boil and a lookout post. Four acolytes and a warden |
| Village | Four houses shaped like bottle kilns, round a well of lava. The most people of anywhere |
| Shrine | One of Solenne's temples. Its chest always has a **Sooty Page** in it. A cinderwright looks after it |
| Watchtower | 25 blocks of spiral stairs, with the chest at the top |
| The wyrm | The bones of something enormous, which you can walk about inside. Slag hounds sleep there |
| Mine | A ladder down to a gallery with kilnsteel in the walls, and the Unfinished walking about in it |
| Casting yard | Two giants still in their moulds, plenty of sand and kilnsteel, and the Unfinished |

| Creature | What it does |
| --- | --- |
| **Slag hound** | Quick, and comes in pairs. Crouches, then jumps. Drops everember |
| **The Unfinished** | Slow. Lifts one arm and brings it down like an anvil. Drops casting sand and raw kilnsteel |
| **Kilnback** | Peaceful, and the size of a cart. Keeps you warm. Drops kilnsteel and everember |
| **Ashling** | Runs away from you. Sometimes drops an everember |

### The Cinderkin
They were in the Kiln when it shut, and have kept Solenne's fires burning for nine hundred years. They think that anybody with a book is a thief.

| Who | What they do | What to do |
| --- | --- | --- |
| **Acolyte** | Small. Keeps its distance and throws embers | Walk round the ember, or parry it, and it goes back harder |
| **Warden** | Comes at you with a hammer. From further off, puts a ring under you that goes up a second later | Hit it while it winds up, or parry the hammer. Move off the ring |
| **Cinderwright** | Three embers at once, a line of fire along the ground, and healing for the others. Steps through the fire if you get close | Go for it first. Sidestep the line |

Hitting any of them while they wind up stops the spell. Fire spells do 40% less to them, and Frost Fangs and Tidebreaker do 50% more. Cinderwrights sometimes drop a Cinder scroll or a Sooty Page.

**Beat the First Try** and get the Seal of the Kiln, and they leave you alone for good unless you hit one. Right-click them to talk.

You can parry hounds and the Unfinished, or hit them first while they wind up. Fire spells hardly hurt them and make them stronger. Frost Fangs and Tidebreaker crack them, and then everything else does 80% more.

### The First Try
Solenne had never made anything out of nothing, so she had a go at making somebody out of iron. He is the first try. She meant to come back and finish him.

He is in the crater of the great volcano near the Forge, which the Scorched Map marks as well. Take the stairs up through the side of it. He is asleep, and nothing hurts him until you **right-click him with an everember**. He is eight blocks tall with an anvil for a right hand, and he is fought the way metal is worked:

| | |
|---|---|
| **Cold** (blue bar) | Takes about a third of the damage. |
| **Hot** (red bar) | Takes full damage and a bit more, hits harder, and sets you on fire. |
| **Cracked** | Put him in water while he is hot. A plate comes off for good, he loses a chunk of health, and he is down for five seconds taking extra damage. |

- **To heat him:** use Cinder spells, or get him to stand on one of the four vents in the floor when it goes off. They glow for about three seconds first, and they burn you too.
- **To crack him:** lead him next to one of the three water tanks, then click the chain or a leg of it. He also knocks a tank open if he charges into it. A tank takes 40 seconds to fill up again. Frost Fangs and Tidebreaker work as well, three hits or so.

| Attack | What it does | What to do |
|---|---|---|
| Hammer | The big arm, straight down, and a ring of fire goes out along the floor | Step aside, and jump the ring |
| Sweep | A low swing all the way round his front | Jump it, or get behind him |
| Reach | Picks you up to have a look at you | Move, or hit him hard until he lets go |
| Throw | A piece of the floor, aimed at where you are going | Change direction. The ring shows where it lands |
| Charge | In a straight line until he hits something | Sidestep. He needs a moment afterwards |
| Pour | Opens his chest and pours it out, leaving puddles | Keep walking round him. He turns slowly |
| Cast | Turns two Kiln monsters out of moulds in the floor | Deal with them before the next thing |
| Rain | Sets the volcano off | Watch the rings |
| Recast | Near the end he kneels and hammers himself better | Hit him until he stops |

His hammer, his sweep, his charge and his grab can all be parried with Mirror Ward. Parry two of them close together and he goes down. He goes to a second stage at 62% health and a third at 30%. More players give him more health. If everybody leaves or dies, he goes back to sleep and mends. Once he is beaten it takes 20 minutes for somebody to put him back together.

**What you get:** everybody who hit him gets a **First Heart**, kilnsteel and everember. The first time, you also get the **Seal of the Kiln**, which will matter later, and **the First Hand**, which has a one in four chance of turning up again after that.
- **First Heart:** carry it and take a +5 piece of kilnsteel to the hearth of the Forge. It is the only way to reach +6.
- **The First Hand:** goes in the off hand, and counts as a +5 kilnsteel gauntlet. Heavy strikes throw molten metal six blocks in front of you. The metal does nothing to other players.

### Solenne's Forge
One forge, the size of a castle keep, with a hall built round it. Nobody can break any of it. The pot hangs over a pit of fire in its mouth and pours forward into the mould. It has a back as well as a front, so two people can work at once. Take the **tongs** and **hammer** from the rack. Every step counts towards how good the piece is, out of 100.

1. **Melt.** Put raw kilnsteel in the pot (it holds 16) and light the fire with everember. Pump the bellows about once a second. It melts at 1350°, and is best poured between 1500° and 1600°. Past 1680° it burns.
2. **Mould.** Use the mould with an empty hand to go through the five patterns (sneak to go backwards), then pack it with casting sand. You can still change it until you pour.
3. **Pour.** Hold the **wheel**. The pot tips, and the further over it is the faster it runs. Let go a little before the brim, because it takes a moment to come back up. Too little and you have to start again, too much and it spills.
4. **Hammer.** When it has set, lift it out with the tongs and put it on the anvil. Swap to the hammer and hit the bright spot, which moves after each blow. If it gets too dull to work, hold it in the hearth, but not for too long.
5. **Quench.** When it is the right shape, take it to the trough. Wait for cherry red, between 760° and 860°.

| Piece | Metal | Blows | What it gives at its best |
| --- | --- | --- | --- |
| Helm | 5 | 8 | Mana and damage taken off |
| Cuirass | 8 | 12 | Spell power and damage taken off |
| Greaves | 7 | 10 | Damage taken off and shorter staggers |
| Boots | 4 | 7 | Faster cooldowns and shorter staggers |
| Gauntlet (off hand) | 3 | 7 | Spell power and faster cooldowns |

Pieces come out **Rough**, **Sound** (50), **Fine** (75) or **Masterwork** (92). Use a finished piece on the hearth to work it again: each of its five upgrades costs more kilnsteel and everember, adds 20% to its stats, and can only raise its quality. Wear all five and your movement spells leave burning ground behind you.

**Against other players** these stats count for a quarter, and never more than 15%. In 2D matches they count for nothing. Against monsters they count in full.

## The Gloaming
Vayle's realm, and the second of the seven. It is a forest as big as you like, and it has been five minutes from dark for nine hundred years.

**Getting there:** beat the First Try and get the Seal of the Kiln. Then hold your grimoire to a **dark oak** in the overworld **while the sun is setting**, and stand still. You come out next to an arch between two pale trees. Use the arch to go home.

**You are being listened to.** The eye at the top of the screen opens as you get noticed. Holding a light, running, standing in the light, being on fire and casting all open it. Loud spells are worse than quiet ones, fire is the worst, and the school of Shadow hardly makes a sound. Crouching, standing still and water close it. Standing in tall blue **hushfern**, or crouching in water, hides you completely.

If it opens all the way, a horn goes. You have eight seconds to hide before the **Wild Hunt** rides: a huntsman on a stag, and his dogs. Lose them in the ferns, get indoors, or kill the huntsman.

### What is out there
| Place | What it is like |
|---|---|
| Hollow tree | Somebody lives in it. Three floors, and always a **Hide Map** with the Lodge and the glade marked on it. There is one near where you arrive |
| Hunters' camp | Lean-tos round a blue fire |
| Standing stones | Nobody will say who put them there. Nightmares like them |
| Ruin | Older than Vayle, and full of dogs |
| Shrine | A seer looks after it. Always has a **Pressed Page** |
| Moth nest | Silk, slung between four trees |
| Treetop village | Six trees, joined up by bridges, with a ladder up the middle one |
| **Vayle's Lodge** | Nothing will follow you in. Her loom and the moon basin are inside |
| **The glade** | Don't |

| Creature | What it does |
|---|---|
| Dusk hound | Goes round you in a pack. One at a time crouches, and then jumps. You can only see them properly when they have made their minds up |
| The huntsman | Paws the ground, shows you the line he is going to take, and then can't turn. Throws his spear from further off |
| Nightmare | Has borrowed your name. Only moves when nobody is looking at it, and can't stand light |
| Dusk hart | Runs if it hears you. Crouch. One in seven is white, and drops more |
| Moon moth | Comes to a light. Hit it, and it lets go of a ring of dust that blinds you |

**Tracks:** every so often there are glowing hoofprints near you. Follow them quietly and there is a hart at the end.

**The Hushed** live here, and whisper. They leave you alone unless you are making a noise, and they tell you once before they do anything about it. Cubs throw nets, stalkers draw a bow that you can see being drawn, and seers bring the moon down in rings. Right-click a **seer** and she will have a job for you, and pays for it in moonflax and parts.

### Shadow whales

About thirty-five blocks of night sky, going round and round high over the trees. They don't mind anybody until somebody hurts one. If you can get up there you can stand on its back, and a **star flare** brings one down low enough to jump onto.

Hurt one and it comes for you. The ground goes dark in a wide strip along the way that it's going to dive, so get out of the strip. When it sings, stars come down on the marked circles. Kill it and it comes apart, and what it had in it lands next to you: star ambergris, starmeat, and sometimes the **Starhide Mantle** or **Shadowsteps**.

### Vayle's loom
It makes the two things that the Forge can't: a **ring** and an **amulet**. They have their own slots, on the **Gear** tab of your grimoire (**K**), which also adds up everything that you have on.
1. **String it** with six moonflax. Use an empty hand to change between a ring and an amulet.
2. **Weave in** something you caught: hart velvet, a hound fang, moth silk or nightmare hair.
3. **Throw the shuttle** eight times. A light goes back and forth, faster each time, and you want it over the mark.
4. **Soak it** in the moon basin at the back, and take it out when it is brightest.

| Made with | Ring | Amulet (half as much, and also) |
|---|---|---|
| Hart velvet | Faster cooldowns, shorter staggers | Movement spells leave you running faster |
| Hound fang | Spell power | Hitting the same monster again does 3% more each time, up to 15% |
| Moth silk | Mana | Killing a monster gives you 15 mana |
| Nightmare hair | Less damage taken | Every 30 seconds, one hit from a monster does half |

Put a finished one back on the loom with more of the same to improve it, up to +5. Like the rest of your gear, they count for a quarter as much against people and do nothing in ranked 2D, and what the amulets do only works on monsters.

### The Kind Vayle
She dreamt of a world where nobody was afraid of her. She died, and the dream didn't. It sits on a swing under a very big tree, it is delighted to see you, and it won't let you leave.

Talk to her, hit her, or talk to her once and then try to go. **In the dark she is only a dream**, and you do less than a third of your damage. There are **four moon lanterns** round the glade: hit or use one and it burns for 24 seconds, and in its light she is real. Get her to come to you there.

Most of what she does makes you **drowsy**. At the top of the bar you fall asleep for two seconds, and it hurts. It wears off faster in lantern light.

| What she does | What to do about it |
|---|---|
| Embrace | Arms out, and then along the line on the ground. Step off it or parry. If she gets you, hit her until she lets go |
| Lullaby | Three rings, with four gaps in each. Stand in the gaps |
| Garden | Buds come up under you and burst. Keep moving |
| Guess who | She vanishes, and there is a ring behind you. Get out of it |
| Dreams | Three of her. Two are fakes, and hitting one makes you drowsy. The real one has a shadow, and the light bursts the others |
| Thorns | A line of them, three times |
| The dogs | Three hounds |
| Snuff | Puts your lantern out |
| Arrows | Five at once, and you can see where each one is going |
| Leap | A big ring. Don't be in it |
| "Run" | It goes dark, and she comes out of it three times with a knife |
| Pleading | She kneels and gets better. Hit her until she stops |

**What you get:** **Dream Silk**, which takes a +5 ring or amulet to +6, and a lot of moonflax and parts. The first time, the **Seal of the Gloaming** and an amulet called **The Kind Dream**: every ten minutes, something that should have killed you doesn't, unless it was a person. It has a one in four chance of turning up after that. The Hushed don't mind what you do from then on. She is back after twenty minutes.

## The Crossing

Wren's realm: every crossroads there has ever been, all at once, each on its own bit of the country that it came from, and all of them joined up by bridges. There's a market in the middle that has never shut.

**Getting in.** You need the Seal of the Gloaming. Make a crossroads out of path blocks, with at least three going away from the middle on each side. Carry what people have always left at one: **a gold nugget, a sheet of paper and a pinch of salt** (four from quartz and a bucket of water). Hold your grimoire to the middle, and stand still.

**Getting about.** A mark at the top of the screen points to the Night Market. Every crossroads has a **signpost**, which tells you where you are, and most have a **door**. Doors come in pairs, so going back through one always takes you back. If you fall off, you land on a crossroads further along. To go home, use the way home where you came in, or `/magus crossing leave`.

**The Night Market.** Nobody can hurt you in there. Ten stalls round a very large signpost, and everything is paid for in **crossing pennies**, which come from chests, from monsters, from the moneychanger, and from doing things for people:

- **Bets.** The gambler plays Higher or Lower. Each card that you get right is worth half as much again, and you can take it or carry on. Five in a row and he gives up.
- **The post.** The postmistress gives you a parcel for a signpost a few crossroads away. Some are fragile, and some have footpads after them. You're paid more for being quick.
- **Trades.** A cook, an alchemist, a clothier, a bookseller, a cartographer, a moneychanger and a seller of curios. What they have changes every twenty minutes.
- **The stall that's shut** is Wren's. People leave things on her counter: a lucky penny (off the gambler, for three right in a row), a blank card (off the curio seller) and a stamp that nobody has posted (off the postmistress). Leave all three, and somebody a long way down notices.

**On the road.**

- **Footpads** take your pennies and run. Catch one and you get them all back.
- **Bailiffs** drag you in with a chain, and then stamp you. The stamp can be parried.
- **Toll trolls** mind some of the bridges, and want one penny. They only get cross if you go past without paying.
- **Pack snails** carry the post. Feed one an apple, a carrot, wheat or some grass, and it'll give you something.
- **Travellers** have seen things, and will tell you about them.

### The Collector

Azberith has worked out that there's magic left over from somewhere, and that he's owed it. He has sent a man. Once you've left all three things on Wren's counter, he's waiting at the **Court**.

- He fights with pens, a very large stamp, chains across the floor, an audit (**stand on the slices that aren't red**), a scythe that used to be a quill, and interest, which is a ring that you jump over.
- He'll hold out a hand for one of your **spells**. Block or parry it, or he takes it for nearly half a minute. He always leaves you two.
- **Twice, he gets the contract out**, and nothing will hurt him. There are three pages lying about the court, and they aren't his. Walk into one to pick it up, and hit him with it. He has to read it out, and everything that he's taken comes back. After the third he can't think straight, and everything does a lot more for a few seconds.

**What you get:** pennies, a piece of Wayfarer's clothing, what he'd written down, and the first time, the **Seal of the Crossing**, his pen, and **Wren's Coin**: flip it, and heads makes your next hit do half as much again, and tails makes your next spell free.

## The Long Hour

Ansur's realm: a palace where it has been the same second since the world ended. It goes on for as far as anybody has ever walked, and every room in it is in the middle of something: a dinner, a dance, a battle that nobody has won. The rain is still on its way down.

**Getting in.** You need the Seal of the Crossing. Put a **clock in an item frame**, and at **noon or midnight**, when both hands are pointing the same way, hold your grimoire to it and stand still. To go home, use the way home where you came in, or `/magus hour leave`.

**The watch.** You're given a Stopped Watch. Right-click it, and time starts for twenty seconds, for everybody. Right-click it again to stop it early.

| While it's stopped | While it's going |
| --- | --- |
| Stones that were falling hold your weight | They fall, with you on them |
| Barred gates are shut | They lift |
| Nothing moves unless you get within about five blocks | Everything is awake, and the guards carry on fighting each other |
| Whatever you hit doesn't feel it yet. Up to nearly half its health can wait, and lands all at once | Hits land |
| Mayflies are easy to catch | People can talk to you |

**The Great Clock** is where the dial at the top of the screen points, and it has three cogs missing. Put them back, and the throne room opens.

- **Brass.** One of the court picked it up. Talk to a courtier while time is going, and they'll ask for a favour: spare seconds, or something cleared out. Every favour after that pays too.
- **Silver.** In the vault, to the west, across a floor that fell in. Use the stones.
- **Great.** Inside the **Palace Colossus**, in the yard to the east: the biggest guard there ever was, with the strike out of the clock for a hammer. It's stuck half-way through a swing until you get close. It sweeps, slams and jumps, and each landing sends a ring along the floor that you have to jump over.

**Who's there.** **Hourguards** keep their shields up, so go round, or hit them while they're swinging. They hit twice. **Hour archers** shoot clock hands. Each side wears its own colour: blue thinks he should hold on, and red thinks he should let go. **Tocks** are cogs that got loose. **Echoes** cut wherever you were standing a moment ago. **Courtiers** only want to get on with the party, and **mayflies** are made of **spare seconds**.

### The Still King

Ansur has been holding a door shut with one hand since the end of the world. He's sorry, but he'll have to see you out with the other.

- **The hands off a dozen clocks**, hanging round you in a ring with a gap in it.
- **The sweep.** The floor is a clock, and the hand goes round. Jump it. Later there are two, going opposite ways.
- **Twelve o'clock.** Each hour goes off in turn, so follow it round. Later it's two at once.
- **The short hand**, three times. Parry it.
- **"You were over there."** He puts you back where you were a couple of seconds ago, and then hits it. Move.
- **"Just a second."** Everything stops but him. You can see it all being set up, and then you've got a moment.

At 70% and 36% health he tries to wind it back to before any of it started, and heals. **Hit him until he stops.** Then he's open for a while, and takes more.

**What you get:** spare seconds, a piece of Hourguard's armour, what he had in his pocket, and the first time, the **Seal of the Long Hour**, the **Hour Hand**, and the **Hourglass of the Still King**: turn it over and everything within ten blocks stops for three seconds, and whatever you do to it lands when it starts again. Every 50 seconds.

## Armour that does things

Kilnsteel is what you start with. Everything here has to be found, or taken off whoever is wearing it, and every piece does one thing that nothing else does. Mix them however you like. Against other players the stats and the extra damage count for a quarter, exactly like kilnsteel, and none of it does anything in 2D.

Each piece is anything from Sound to Masterwork when you find it. To improve one, pick up **star ambergris** (from shadow whales) and right-click it onto the piece. It goes up to +5.

| Set | Comes from | 2 pieces | 4 pieces |
| --- | --- | --- | --- |
| **Cinderkin Robes** | Cinderkin, and chests in their camps and villages | You hit anything that's on fire 15% harder | Anything that dies on fire blows up |
| **Wild Hunt Armour** | The Huntsman, and hunters' camps | Running builds a charge, and your next hit does up to 40% more | At full charge you go through them and hit whoever is behind |
| **Hushed Leathers** | The Hushed, and chests in their villages and shrines | Your first hit does 60% more if they haven't noticed you | If it kills them, you vanish for five seconds |
| **Wayfarer's Clothes** | The Collector, toll trolls, the clothier and chests in the Crossing | 12% of your hits do double | When they do, you get 20 mana and half a heart back |
| **Hourguard's Armour** | Hourguards, the Palace Colossus, the Still King and chests in the Long Hour | Stand still for a second, and the next blow does 40% less | The blow that would have killed you doesn't, and everything near you stops instead. Every five minutes |

Every piece of a set has something of its own too. These ones don't belong to a set:

| Piece | Comes from | What it does |
| --- | --- | --- |
| **Wyrmbone Helm** | The wyrm's skeleton in the Kiln | A perfect block or parry gives you 12 mana |
| **The Hollow Crown** | Standing stones in the Gloaming | Spells cost a quarter less. You have two fewer hearts |
| **Vayle's Veil** | The Kind Vayle | Moving with a spell leaves a copy of you behind |
| **Furnace Plate** | The First Try | Below 40% health it blows up, and then protects you for six seconds |
| **Starhide Mantle** | Shadow whales, and moth nests | Hold sneak to drift down. Spells cost 30% less in the air |
| **Ashwalkers** | Mines and watchtowers in the Kiln | Walk on lava |
| **Shadowsteps** | Nightmares, shadow whales and hollow trees | Jump again in mid-air if there is a shadow under you. In the Gloaming there always is, unless you're over a light |
| **Moonlit Gauntlet** | Ruins in the Gloaming | Every fourth hit brings down a moonbeam |
| **The Tallyman's Hat** | Chests and the curio seller in the Crossing | Every kill cuts a notch, up to five. Your next hit spends them, for 12% more each |
| **Second-hand Glove** | Echoes, and chests in the Long Hour | Every third hit that lands, lands again a second later |
| **Crown of the Colossus** | The Palace Colossus, and the vault | Below half health, you take 20% less, and hardly anything can move you |
| **Seven-League Boots** | Toll trolls, chests and the curio seller | Run for a second and a half, and your next jump is a very long one. Falling doesn't hurt |
| **Sleight-of-Hand Glove** | Footpads, chests and the curio seller | Every sixth spell is free |

## Weapons

What they do counts for a quarter as much against people, and nothing in 2D.

| Weapon | Comes from | What it does |
| --- | --- | --- |
| **Swordstick** | The curio seller, and chests in the Crossing | Every third hit in a row goes straight through, and hits whoever's behind as well |
| **Marked Deck** | Footpads, the curio seller and chests | Right-click to throw three cards. They go through people, and hit them again on the way back |
| **Bailiff's Stamp** | Bailiffs | Each hit stamps them. The third one goes off |
| **Azberith's Quill** | The Collector | Right-click to draw a line fourteen blocks long. It hurts everybody that it goes through |
| **Minute Hand** | Hourguards, hour archers, chests, or a clock, a diamond sword and seven spare seconds | Every hit lands again, a second later |
| **Hour Hand** | The Still King | Leave it alone for four seconds, and the next hit does double |
| **Palace Maul** | The Palace Colossus | Right-click to jump, and bring it down on everything within five blocks |

## Food, flasks and tricks

**Flasks** work straight away, and share one 25 second wait between all of them. **Meals** last for minutes, and you can only have one at a time. None of them come into 2D.

| | How to get it | What it does |
| --- | --- | --- |
| Mana Flask (2) | 2 bottles, 2 lapis, amethyst shard, sugar | 40 mana |
| Moonlit Mana Flask | Mana flask, 2 moonpetals | 90 mana |
| Mending Flask (2) | 2 bottles, 2 sweet berries, apple, sugar | 3 hearts |
| Deep Mending Flask | Mending flask, 2 duskcaps | 6 hearts |
| Roast Venison | Cook venison from a hart | 2 extra hearts |
| Kilnback Steak | Kilnbacks. It comes cooked | Fire and lava hurt half as much |
| Crossroads Pie | Beef, potato, 2 wheat, egg, or from the cook | Four extra points of armour |
| Hot Chestnuts | Paper, 2 cocoa beans, charcoal, or from the cook | You swing 15% faster |
| Mulled Cider | 2 apples, sugar, bottle, or from the cook | You're much harder to knock about |
| Yesterday's Bun | Spare second, 2 wheat, sugar, or from a favour | You hit two points harder |
| Endless Broth | Spare second, bowl, carrot, potato, beetroot, or from a favour | Four points of armour toughness |
| Moonpetal Tea | 2 moonpetals, sugar, bowl | Mana comes back 30% faster |
| Hushed Honey Cake (2) | 2 moonflax, 2 wheat, honey bottle, or the Hushed | 10% faster, and the Hunt is slower to notice you |
| Duskcap Soup | 2 duskcaps, hushfern, bowl | See in the dark |
| Slag-Baked Potato (2) | 2 baked potatoes, ember bloom | Staggers last a quarter less time |
| Seared Starmeat | Cook starmeat from a shadow whale | You weigh a quarter less |
| Smoke Bomb (3) | Gunpowder, charcoal, string, paper | You vanish, and everything forgets about you |
| Ember Oil (2) | Everember, bottle, charcoal | Your punches set things on fire for 45 seconds |
| Star Flare | Moonpetal, 2 glowstone dust, gunpowder, stick | Calls a shadow whale |

They all turn up in chests as well.

## Object spells
Eight spells need something to work with, the way a street magician does. Learn them from scrolls like any other. The number on the slot is how many casts you're carrying, and a grey slot means you're out. You use up nothing in creative mode or in 2D matches.

| Spell | Uses | What it does | The answer |
|---|---|---|---|
| Fire Eater | A fire, campfire or torch within 3 blocks, or yourself on fire | Eat the fire, head back, eyes light up, and out comes a beam that cuts through everything but bedrock. The cuts explode a moment later. Soul fire makes it blue and stronger | Hit them or Counterspell while the head is back, or get off the line |
| Salt Circle | 4 sugar | Keeps out anything cast or thrown from outside, and monsters | Walk over the line, or wash or blow it away |
| Bottled Spell | A glass bottle | Catches the next spell to hit you. Use the bottle later, or crouch and cast, to throw it | Bait it with something small, or Astral Palm |
| True Name | A name tag | Drops them to their knees. Write their real name on the tag in an anvil and it lasts longer, goes through walls, and isn't used up | Mirror Ward makes them say their own |
| Last Candle | Any candle | Burns down instead of you | Go for the candle: standing next to it puts it out, and staggers them |
| Wings of Wax | 2 feathers, 1 honeycomb | Five seconds of flight, casting as you go | Any hit melts them. So does going up more than 20 blocks |
| Bad Penny | A gold nugget | Bounces off walls towards whoever it can see, harder each time. It comes back if it misses | Mirror Ward, or stay off the walls |
| Spilt Ink | An ink sac or glow ink sac | Blinds for three seconds. Glow ink lights them up too | Parry it, or stand in water |

## Noctharoth, God of Darkness
A boss fight. It has twelve darkness spells that nobody else can use, each with its own tell and its own answer. Its name for each one comes up on screen as it starts.

**Calling it:** craft a **Black Effigy** (nether star, wither skeleton skull, 2 echo shards, 2 crying obsidian, eye of ender, ink sac, nautilus shell) and use it on the ground somewhere dark with 14 blocks of open air above. World difficulty sets how hard it is, and every extra player nearby adds 60% to its health. Operators can use `/magus god [easy|medium|hard]`, `/magus god watch` (three computer mages take it on) and `/magus god banish`.

| Spell | What happens | The answer |
|---|---|---|
| **From the start** | | |
| Grasp of the Deep | Black circles open under you and limbs burst out of them | Keep moving, and change direction: half of them aim where you are going |
| Gaze of the Deep | Whatever it looks at burns, and its gaze follows you | Run. It is slower than a sprint. Solid blocks and an Ossuary Wall stop it |
| Rend the Veil | Three claw marks tear open along the ground, then burst a second later | Stand between the lines, or Mirror Ward the first cut to knock it off balance |
| Shade Step | It sinks into its pool, which slides under you, and comes up through the middle | Get out of the ring when it stops |
| Shadowstitch | A needle nails your shadow to the floor for five seconds | Stay inside the circle. Leaving tears you free, and hurts |
| Closing Night | A wall of night closes in from every side | Run out through the gap with light in it. Later there are two walls |
| **Below two thirds health** | | |
| Swallow | Its chest opens and drags everyone in, then bites | Sprint or Blink away, or hit it hard in the mouth and it chokes |
| Dead Constellation | Dead stars appear, and lines between them light up, two or three times in different patterns | Don't be on a line when it lights |
| Your Own Shadow | Your shadow stands up and walks exactly where you walked, a second and a half behind | Never stop, and never cross your own path |
| Veil of Nothing | For three seconds nothing from range reaches it. Then it throws it all back, and more | Stop shooting and go in close. Mirror Ward or Ossuary Wall the bolts |
| The Eye Opens | A huge eye opens as three rings close in on it | Look away. Anyone facing it is hurt, stunned and blinded |
| **Below a third** | | |
| Black Sunfall | It takes down the sun behind its head and drops it on you. It leaves a crater | Get out of the ring, stand under a Zenith Aegis, or hurt it enough that it loses its grip |

At two thirds and one third it calls an **Eclipse**: every light goes out but a few, and it can't be hurt. Stand in a ring of light each time the dark closes.

In its last third it also throws back spells that have been used against it, so what you fight it with matters. Mythics do about a third of their usual damage when it is the one casting.

- It can't be thrown, juggled or held for long. Staggers, parries and Counterspell wear down its balance instead, and when that goes it **kneels** for five seconds and takes 60% more.
- Dawnflare, Sunspear, Phoenix Rise, Worldsplitter and Heavenfall do half as much again to it.
- It wrecks the ground like you would, and all of it is put back when it dies or leaves. It breaks nothing if `spellsBreakBlocks` or the `mob_griefing` game rule is off.
- It drops a random Mythic relic and two nether stars, and everyone who hit it earns levels.

### The second half
If you've beaten the **Still King**, that isn't the end of it. It dies, looks up, and sees them. About five seconds later a hole opens where it was lying, and about four seconds after that it takes whoever is near. **Stay inside the outer ring (26 blocks)** to go after it, or walk away and it's over, as before. Everyone who fought it and has beaten the Still King can go.

You come out on a broken silver stair a long way from anywhere, with your health and mana back. It has twice the health, and it's angry. Nobody dies up there: if you lose you wake up where you left, and you can call it again. If you fall off you're put back, which costs you 5 damage. The floor gets smaller as the fight goes on.

| What it does | What happens | The answer |
|---|---|---|
| Three times three | Three claw marks at a time, three times, each time aimed at where you are | Stand between them |
| Dead stars | They come down all over, and every other one is aimed ahead of you | Keep changing direction |
| Two fingers | It reaches out and closes its fingers on one of your spells. That slot goes out for 26 seconds | Parry as it closes, or be 40 blocks away. It always leaves you two |
| Upside down | Down turns into up for two and a half seconds, and then the dark comes across the floor | Let yourself go up, and dodge the stars it throws while you're there |
| It stops time | You can't move and it can. You'll hear it go round behind you | The ring lands a moment after you can move. Get out of it, and then mind the claws |
| **Seven of it** | At two thirds and one third it splits up. Six of them are copies, and each fights like one of the Aeons that it put out: Solenne's fire, the dark that Vayle was lost in, Morrowen's bell (jump the ring), Gorrim's stone, Astrien's stars and Ansur's hands | **The real one is the only one without a shadow.** Hit it and it reels, and takes 60% more for five seconds. Hitting a copy enough lets that Aeon go, and heals you a bit. They all swap places every nine and a half seconds |

**You aren't on your own.** As its health goes down, each of these turns up once, if they owe you one: the **First Try**, the **Kind Vayle**, the **Collector** (after him it can't take your spells any more), the **Still King**, **Michael** (if you've kept vows) and **Azberith** (if you have pacts).

**When it's nearly dead** it puts everything out: every light, every spell you have, and most of your health. It can't be hurt then and neither can you do much about it. Hold on for ten seconds.

**What you get:** three nether stars, a Mythic relic, the last two pages, and the first time, **The Last Light**: right-click and for twelve seconds your spells cost nothing and hit 25% harder. Every two and a half minutes.

Operators can go straight there with `/magus stair`, or use its spawn egg.

## Mythic relics
Mythic spells are too much for human hands. No scroll teaches them and they don't go in a slot. Each one lives in a relic: hold it and right-click. Cast one bare-handed, or let go halfway through, and it burns you instead.

They ignore combo scaling, and holding up your arms doesn't stop them. Each one still has a real counter, listed further down.

| Relic | Spell | What it does | Vessel to craft | Offerings |
|---|---|---|---|---|
| Hilt of the First Dawn | Worldsplitter | A sword of light sixty blocks long comes down in front of you for 70 damage and leaves a burning canyon ten blocks deep | **Empty Hilt:** golden sword, netherite scrap, quartz block, amethyst shard | Glowstone, end crystal, golden apple, dragon's breath |
| Horn of the Wild Hunt | The Wild Hunt | Fifteen dead riders charge out of the mist behind you, 31 damage each, going through houses and carrying off whoever they hit | **Silent Horn:** goat horn, netherite scrap, bone block, leather | Saddle, soul lantern, echo shard, spectral arrow |
| The Last Bell | Death Knell | Three tolls that reach forty blocks. The last does up to 70 damage, more for each one that touched you, and tears up the ground | **Mute Bell:** bell, netherite scrap, iron chain, crying obsidian | Wither skeleton skull, soul sand, totem of undying, clock |
| Mask of the Colossus | Colossus | Wear a giant for fifteen seconds. It soaks up 120 damage, and each time you swing your arm it smashes its fists into the ground up to 18 blocks away, for 21 damage and a crater. The ring on the ground shows where a second before | **Blank Mask:** carved pumpkin, netherite scrap, gold block, terracotta | Heavy core, iron block, crying obsidian, ghast tear |
| Hourglass of the Still King | Standstill | Stops time for 32 blocks around you for five seconds. When it starts again everything you did lands at once, and everything there ages a thousand years | **Unturned Hourglass:** clock, netherite scrap, glass, gold ingot | Nether star, eye of ender, chorus fruit, block of amethyst |
| Orrery of the Fallen Sky | Heavenfall | Cracks the sun and drags ten pieces of it down wherever you're looking, then one the size of a house. Ordinary pieces hit for up to 17 and the last for up to 70, before armour. At night it's the moon. The sun burns, the moon throws people high | **Unwound Orrery:** spyglass, netherite scrap, glowstone, block of copper | Daylight detector, lodestone, magma block, end stone |

The last piece leaves a crater about 38 blocks across and goes straight through houses. A blocking pose won't stop it. You don't take damage from your own, but keep your distance from anything you want to keep.

Heavenfall needs a sky, so it does nothing in the Nether or the End. The sun or moon really does break, for everyone nearby, and takes about 20 seconds to pull itself back together.

**The ritual**
1. Craft an **Imbuing Altar** (enchanting table, crying obsidian, netherite scrap, amethyst block) and four **Offering Pedestals** (two polished deepslate, gold ingot, amethyst shard).
2. Put the pedestals north, east, south and west of the altar, with two empty blocks between each and the altar.
3. Craft the empty vessel and put it on the altar. Put one offering on each pedestal, in any order. Right-click puts things down and picks them up.
4. Use your **grimoire** on the altar. It takes 17 seconds, and you have to stay within nine blocks.
5. The spell fights back. Three times it lashes out at you, with a red warning first. Answer with **Mirror Ward** or **Ossuary Wall**. If all three land, the ritual breaks.
6. The binding drains your mana, and then the relic is yours.

If you die, leave or lose a pedestal, it fails too. You keep the vessel, but offerings already taken are gone. Other people can see and hear it from a long way off, so expect company.

## The torn pages
Somebody tore sixty-one pages out of the Grimoire, or left them lying about. They tell the story of what happened to the people who made magic, and nobody in the game will explain it to you. Using one puts it on the **Pages** tab of your grimoire (**K**), and you never find the same one twice.
- **Torn Pages** turn up in old chests all over the world: dungeons, mineshafts, temples, strongholds, ancient cities, bastions and End cities.
- **Sooty Pages** are in the Kiln, in every shrine and sometimes in other chests and on the Cinderkin.
- **Pressed Pages** are in the Gloaming, in every shrine and sometimes in other chests, on the Hushed, or from a seer you have done something for.
- **Folded Pages** are in the Crossing, in chests, at the bookseller's, and in the post.
- **Unfinished Pages** are in the Long Hour, in chests, on Echoes, and from the court.
- **The rest** each belong to somebody or something: Azberith, Michael, Noctharoth, the Kind Vayle, the Collector, the Still King, whoever is left on the broken stair, the stall that's always shut and the Great Clock.

## Skill tree
Landing hits, parrying, blocking and killing with magic earns magus levels, and each level is a point. Spend them on the **Skills** page of the grimoire (**K**). Right-click a skill you own to switch it off.

| Path | Skills |
|---|---|
| Wellspring I to III | Mana comes back 20% faster each |
| Reservoir I to III | 20 more maximum mana each |
| Quickening I to III | Cooldowns 6% shorter each |
| Ferocity I to III | 5% more damage each |
| Flow, Relentless, Riposte | Longer cancel window, combos lose less damage, parries charge your next attack |
| Featherfall, Sure-Footed, Double Step | No fall damage, casting doesn't slow you, two Blinks in a row |
| Soul Harvest, Blood Pact, Siphon | Mana from kills, pay for spells with health, heal for 8% of your damage |
| Stoneskin, Second Wind, Last Breath | Harder to interrupt, faster mana when hurt, survive a killing blow every 5 minutes |

## Frame data
The grimoire's **Frame data** page shows startup, active and recovery ticks for every spell, when it hits, its damage and stun, whether you're ahead or behind afterwards, and which attacks are **guaranteed** if you cancel into them. Click **Live meter** there to see your casts and your opponent's play out on screen. A tick is 1/20 of a second. The game tests check the numbers against the real spells.

## Combos
### Strikes
Left-click with an **empty hand** or your **grimoire** to strike. Strikes are fast, weak and free, and each one that lands gives back a little mana. Three make a string, and how you end it is up to you:

### High, mid, low
Every attack comes in at a height, and there are two blocks. Hold **block** (right-click) to block standing, and crouch as well to block low. A block only works on what's in front of you.

| Height | Standing block | Crouching block | Other ways out |
|---|---|---|---|
| High | Blocked | Goes over your head | Duck it, blocking or not |
| Mid | Blocked | Blocked | Move |
| Low | **Hits** | Blocked | Jump |
| Overhead | Blocked | **Hits** | Move |
| Throw | **Hits** | **Hits** | Press strike within half a second of being grabbed, jump, or hit them first |

Blocked strikes do nothing, and you get to act first. Blocked spells do 15% of their damage and never finish you off. Overheads, sweeps and throws glint before they land: amber, blue and green. Guess wrong and the game tells you which it was.

**Ways to start:**

| Strike with | Attack | Height | Hits after |
|---|---|---|---|
| nothing held | Jab, which starts a string | High | 3 ticks |
| crouch | Poke. Quick and safe, but nothing follows it | Low | 5 |
| crouch and back | Sweep. Knocks them up | Low | 8 |
| crouch and forward | Uppercut. Launches, but wide open if it misses | Mid | 6 |
| back | Overhead, which a string can follow | Overhead | 9 |
| in the air | Jumping strike, which a string can follow | Overhead | 3 |
| block | Throw | Throw | 6 |

**Ways to finish a string:**

| Third strike | Hold | What it does |
|---|---|---|
| Heavy | nothing | Keeps them in place, open to a spell |
| Launcher | back (S) | Sends them up |
| Shove | sprint | Knocks them away, into a wall if there is one |
| Sweep | crouch | Knocks them up. Works from the second strike on |
| Uppercut | crouch and forward | Launches. Works from the second strike on |

Each spell's height is on its **Frame data** page, and next to its name when someone casts it at you. A few, like Puppet Strings, can't be blocked at all.

After a string you have to land a spell before you can start another. Aim at a block with nobody near and left-click still digs.

### Putting a long combo together
Everything cancels on hit, so go string, spell, string, spell. This one is reliable from up to four blocks away:

**string, Astral Palm, string, Phoenix Rise, string, Ember Lash, Meteor Dive** (13 hits)

- **Keep your crosshair on them.** Strikes step in and follow people into the air.
- **Scarlet Chains drags people.** Look around to swing them, sneak to reel them in, cast again to throw them.
- **Slams hurt.** Anyone thrown into a wall, ceiling or floor at speed takes damage and bounces off, ready for the next hit.
- **Ways up:** a launcher, Titan's Rise, Phoenix Rise and Upside Down. Each works once a combo.
- **Setups:** lay Will-o'-Wisps or a Thorn Circle, then push, drag or walk people into them.
- **Doorways** takes two casts: one for each door, wherever you're looking. The second is free, and has to come within 30 seconds.

### Keeping it fair
- **Every hit does less than the one before**, down to a fifth of its usual damage. There is no cap: a long enough combo can kill from full health.
- **Nobody can be held for more than 15 seconds.** After that they are let go, and can't be touched for a second after they land.
- **The breaker** (**Left Alt**) is the bar above your spells. It fills once you've lost half your health. Use it mid-combo to throw everyone off you. Mirror Ward stands up to it.
- **Block:** see [High, mid, low](#high-mid-low). Outside 2D it needs your hands free and another player or mage within 24 blocks. Otherwise right-click does what it always did.
- **Mirror Ward** parries strikes too, and leaves the attacker wide open.
- **Dawnflare** works while you're staggered, and Blink breaks chains.

### Training dummy
Craft one (hay bale, two sticks, string, leather) or use `/magus dummy`. It never runs out of health, but it takes damage, knockback, falls and fire like any mob. Over its head it shows what your last combo did, and whether there was a way out: **no escape** means it never had a moment to act, and **a 5-tick gap** means it had five ticks. Two seconds without a hit starts the count again.

Sneak and right-click with an empty hand to pick it up. Tie it down with a lead if it keeps flying off. Hitting it earns no magus levels.

## 2D mode
`/magus 2d` drops you into a side-on fighting game: two mages, one line, best of three rounds, 90 seconds each. It's the same spells and strikes as everywhere else, a quarter faster, with knockdowns, stamina and a super meter on top.

| Command | What it does |
|---|---|
| `/magus 2d [easy\|medium\|hard] [stage]` | You against the computer. Medium if you don't say |
| `/magus 2d <player>` | Challenges someone. They click **[Accept]** or type `/magus 2d accept` |
| `/magus 2d dummy [stage]` | Practice against a dummy, for as long as you like |
| `/magus 2d watch [stage]` | Two computers, and you get to watch |
| `/magus 2d stop` | Ends your match |

### Variations
A variation is a set of eight abilities with a name, such as a *Fire Variation* that's mostly fire. Make them on the **Variations** page of the grimoire (**K**). You can have as many as you like.

Before a match starts, both of you choose one on the same screen. You can see which one the other player is looking at, what's in it, and when they lock it in.

| Key | What it does |
| --- | --- |
| Arrows, movement keys or mouse | Look through yours |
| **Enter**, jump or click | Lock it in |
| **E** | Go and change it, or make a new one |
| **Esc** | Change your mind, or leave if you haven't locked anything in |

The first tile is whatever you have equipped and the last is eight random spells that you know. Against another player you have 45 seconds, and then you get the one you were looking at. Your own slots are put back after the match. Practice against the dummy uses what you have equipped.

The stages are `temple`, `peak` and `forge`, or a random one. Everyone can use these commands, not just operators. To change that, set `anyoneCanFight2d` to false in the config.

| | Keyboard | Controller |
|---|---|---|
| Move | A and D | Left stick or D-pad |
| Jump | W or Space | Up or A |
| Crouch | S or Sneak | Down |
| Block | Right-click | B |
| Dash | Double-tap left or right | Double-tap left or right |
| Run | Double-tap forwards and hold, or Sprint | The same, or click the left stick |
| Throw | Strike while blocking. Hold back to throw them behind you | X while holding B |
| Strike | Left click | X |
| Spells 1 to 4 | Their usual keys | RB, RT, LB, LT |
| Spells 5 to 8 | Their usual keys | Right stick up, right, down, left |
| Enhanced spell | An attacking spell while blocking | The same |
| Breaker, or super | Left Alt | Y |
| Use the stage | Inventory (E) | Click the left stick |

### Meters
**Stamina** is the green bar under your health, in two halves. It comes back when you stop using it.

| Costs | What |
|---|---|
| Half a bar | Dashing forwards out of a strike that landed, to carry on the combo |
| 1 bar | Dashing back (nothing can hit you as you go), or using the stage |
| 2 bars | A breaker |
| As you go | Running. Run out completely and you can't run again until a bar is back |

**Super** is the purple bar in your corner, in three parts. It fills as you hit, get hit and block, and carries over between rounds.

| Costs | What |
|---|---|
| 1 bar | An enhanced spell: 35% more damage, and armour that shrugs off one hit while you cast it |
| 2 bars, and all your stamina | A breaker, out of a combo or from behind a block |
| 3 bars | A super: a lunge with two hits of armour, for over a quarter of their health. It can be blocked |

### Falling over
Anything that takes you off your feet puts you on your back. While you're down, nothing can touch you, except that one hit can bounce you back up just as you land.

| Press | What happens |
|---|---|
| Strike, as you land | You roll away. Not after a hard knockdown: a sweep, a throw, a super, or being chopped out of the air |
| Crouch, and hold it | You stay down up to 0.8 seconds longer |
| A strike or a spell, as you get up | It comes out the moment you're standing |
| Block, and hold it | You're blocking the moment you're standing |

### Everything else
- You can jump over the other mage, but not walk through them.
- Being hit while you block holds you there for a moment. Pressing something straight out of it is a **reversal**.
- Strings carry on into a block, so what comes next can be low or overhead.
- Something heavy stands on each side of the stage. Each can be thrown once a round. With your back to the wall, the same button springs you off it and over their head.
- Winning the match with an uppercut, a throw or a super goes straight to the ending.

### Practice
There's no clock, the dummy can't be beaten, and health, mana and cooldowns come back after every combo. On the left it shows your last and best combos, and whether the last one had a gap in it. Nothing you do here earns magus levels. Leave with `/magus 2d stop`.

The number keys tell the dummy what to do. On a controller, Select goes to the next one and clicking the right stick starts over.

| Key | The dummy |
|---|---|
| 1 | Stands still |
| 2 | Blocks standing. It blocks the moment it can, so anything that still lands is a real combo |
| 3 | Blocks crouching, in the same way |
| 4 | Guesses high or low for each of your attacks |
| 5 | Keeps jumping |
| 6 | Attacks you at every height, for practising blocks and throw breaks |
| 7 | Nothing new: puts you both back at the start |

You can also type them, as in `/magus 2d dummy attack`. The names are `stand`, `block`, `low`, `guess`, `jump` and `attack`.

### Rules
- You always face the other mage. "Back" means away from them and "forward" means towards them.
- Both fighters have 40 health, and armour does nothing. Health, mana, cooldowns and stamina start fresh every round, but the super meter carries over.
- If the clock runs out, whoever has more health takes the round.
- Win the match by knockout and you get eight seconds to end it in style. A strike, a sweep and a spell each finish it differently.
- Matches happen in a dimension of their own, so nothing in your world is touched. Afterwards you go back to where you were, with the health, food and game mode you had. That works after a crash or a lost connection too.
- Your items, armour and all, are put away for the match and given back in the same slots afterwards, also after a crash. The inventory doesn't open.
- Mythic spells can't be cast in here.

### Ranked matches

Every 2D match between two players counts towards your rating. Fights against the computer don't. For one that doesn't count, use `/magus 2d <player> friendly`.

- Everybody starts on 1000. Beating someone better than you is worth up to 44 points, and an easy win only a few.
- The winner gains more than the loser loses, so you climb by playing.
- Beating the same person again within a day is worth 75%, then 50%, 30% and 10%.
- Walking out, or leaving the server, loses the match.

| Rank | Rating | Robe trim |
|---|---|---|
| Novice | start | none |
| Adept | 1080 | Silver thread |
| Magus | 1200 | Gold, with a collar |
| Archmagus | 1380 | Violet, with a diamond on the back |
| Demiurge | 1600 | White and gold, and it glows |

Your rank goes in front of your name, and its trim goes on your school's robes. The leaderboard is the **Ranks** page of the grimoire (or `/magus 2d ranks`). You can also craft a **Duelling Board** to hang on a wall, from two dark oak planks, a gold ingot, an ink sac and paper. It shows the best eight, and right-clicking opens the page. Each world has its own.

Operators have `/magus ladder set <player> <rating>` and `/magus ladder clear [player]`. In the config, `rankedDuels` and `rankTitles` turn off ranked matches and the titles on names.

## Controllers
Install [Controllable](https://www.curseforge.com/minecraft/mc-mods/controllable) and the [Framework](https://www.curseforge.com/minecraft/mc-mods/framework) library it needs, both for Fabric 26.3. They only go on the client, and the mod works without them. In 2D the whole pad is laid out like Mortal Kombat, as below. Everywhere else Controllable's own controls stay the same, with these on top:

| Button | What it does |
|---|---|
| RT | Strike, with an empty hand or a grimoire |
| LT | Block, with another mage about |
| Hold LB, then X, Y, B, A | Spells 1 to 4 |
| Hold LB, then D-pad left, up, right, down | Spells 5 to 8 |
| Hold LB, then RB | Breaker |
| Hold LB, then click the right stick | Your school's ultimate |
| Hold LB, then Select | Open the grimoire |

A quick tap of LB still scrolls the hotbar. The spell slots show controller buttons while you're using one, and it rumbles when you hit or get hit. Both layouts can be changed in Controllable's settings, under "Project Magus".

### 2D, with a controller
The four face buttons are two fists and two feet, and they go by numbers: **1** front punch (X), **2** back punch (Y), **3** front kick (A) and **4** back kick (B). On a PlayStation pad that is Square, Triangle, Cross and Circle.

| Button | What it does |
|---|---|
| D-pad or left stick | Walk, crouch, and up to jump. Tap twice to dash |
| X, Y, A, B | 1, 2, 3, 4 |
| RT | Block. Hold down as well to block low |
| LT | Run |
| LB | Throw |
| RB | Use the stage |
| LT and RT together | Breaker, or your super |
| Forwards and RT, in a combo | Breaker |
| Left stick click | Breaker, or your super |
| Select, right stick click | In practice: change what the dummy does, start over |

Every spell has an input of its own, which never changes whatever else you've picked. They're written the way fighting games write them: **D** is down, **F** is towards the other one, **B** is away, and the number is the button to finish on. Fire Eater is **DB3**: down, back, front kick. They turn round when you do. The input is on each spell slot during a match, and next to the spell's name in the grimoire and on the Variations tab. Hold block as you finish the input to enhance it, if you have the meter.

| Strikes | |
|---|---|
| 1, 2 | Jab, cross |
| 3 | A straight kick to the middle, which can't be ducked |
| 4 | Roundhouse. High, and sends them away |
| B2 | Overhead |
| B4, D4 | Sweep |
| D1 | Body blow. The quickest thing from a crouch |
| D2 | Uppercut |
| D3 | A poke at the shins |
| 3 or 4 in the air | Flying kick |
| The third hit of a string | 1 holds them there, 2 launches, 3 shoves and 4 is a roundhouse |

## Against ordinary Minecraft
Wards stop things that aren't spells too, and stop explosions throwing you.
- **Mirror Ward** parries anything from in front. Melee attackers get knocked back and hurt, a creeper's blast goes to whoever is in front of you, and a warden gets its own boom back.
- **Ossuary Wall** stops anything with the wall in the way. Big blasts chew through it.
- **Zenith Aegis** drinks explosions and warden booms from any side, plus anything from above (anvils, lightning, mace smashes), and powers up your next attack.
- **Stone Form, Orbit Wards and Sanctuary** stop melee, arrows and explosions as well.
- **Stasis** slows mobs, arrows and burning TNT. **Gale Burst** blows TNT and arrows away. **Phantom Double** draws monsters off you.

## Counters
| Spell | Answer it with |
|---|---|
| Soul Swarm | Ossuary Wall, Mirror Ward, Gale Burst, or a late sidestep |
| Skybreaker | Zenith Aegis, Gale Burst, or leave the circle once it locks |
| Rift Strike | Turn round and Mirror Ward, or Blink |
| Scarlet Chains | Ossuary Wall, Mirror Ward, sidestep, or once caught: Blink, or hurt the caster |
| Ember Lash | Mirror Ward, or stay seven blocks away |
| Gale Burst | Ossuary Wall or Mirror Ward |
| Frost Fangs | Jump, or Ossuary Wall |
| Void Star | Gale Burst, Ember Lash, an arrow, or sprint out |
| Ossuary Wall | Ember Lash, or go over or behind it |
| Zenith Aegis | Anything from the side or below |
| Mirror Ward | Bait it: a missed parry can't be cancelled |
| Blink | Aim where they will land |
| Titan's Rise | Step or Blink off the cracks once they stop following you |
| Meteor Dive | Zenith Aegis, Mirror Ward, or Blink |
| Spectral Blades | Mirror Ward sends them back, or Ossuary Wall |
| Emerald Fist | Mirror Ward sends it back, Ossuary Wall, or sidestep |
| Reaper's Crescent | Jump it, or Mirror Ward |
| Sunspear | Mirror Ward, Ossuary Wall, or keep moving sideways |
| Astral Palm | Stay out of reach, Blink, or Gale Burst. **Mirror Ward doesn't stop it** |
| Grave Hands | Step out, or jump as they rise. Blink and Raven Form slip free |
| Raven Form | Wait for them to land, or Gale Burst |
| Borrowed Time | Leave something waiting where they were four seconds ago |
| Dawnflare | Bait it out: 20 second cooldown |
| Phantom Double | Hit it from range |
| Stasis | Step out as the clock spreads, Blink, or Dawnflare |
| Wyrmfire | Ossuary Wall, get behind them, or land a solid hit |
| Phoenix Rise | It wins head-on clashes, so bait it and hit them as they land |
| Moon Chakram | Mirror Ward makes it yours. Otherwise dodge it twice |
| Tidebreaker | Jump it, or Ossuary Wall |
| Will-o'-Wisps | Go round, Blink past, or Dawnflare |
| Stone Form | Astral Palm goes through it. Or trap them, since they can't move |
| Orbit Wards | Two small hits, one per ward |
| Golden Thread | You can see where they'll land. Meet them there |
| Trading Places | Mirror Ward |
| Hush | Mirror Ward silences them instead. Or step back |
| Thorn Circle | Stay in, or Blink or fly out |
| Damocles | Don't attack, then step aside. Or Zenith Aegis |
| Thousand Hands | Mirror Ward any one palm, or Stone Form |
| Counterspell | Start a spell and cancel it, and they've wasted theirs |
| Shadow Swim | Frost Fangs, Grave Hands or Tidebreaker, or jump as it arrives |
| Echo of Pain | Back off until it goes, or Dawnflare |
| Sympathy | Stop hitting them, get 20 blocks away, or Dawnflare |
| Upside Down | Leave the circle, or Blink out of the air |
| Puppet Strings | Mirror Ward. Once caught: Dawnflare, or hurt the caster |
| Sanctuary | Wait it out and surround it, or The Unmaking |
| Shadow Hounds | Ossuary Wall, or parry them one at a time |
| Doorways | They work for you as well |
| Starfall | Read the shadows, or Zenith Aegis |
| The Unmaking | **No ward stops it.** Blink once the line freezes, or Counterspell |
| Inner Sanctum | Interrupt it, or leave the circle |
| Worldsplitter | Step off the line once it goes white, or Zenith Aegis |
| The Wild Hunt | Ossuary Wall, parry the rider in front of you, or Blink through |
| Death Knell | Jump each ring, Mirror Ward one, or Dawnflare |
| Colossus | Step out of the ring (4 blocks, and you get a second), wear down its 120 health, or parry a fist to hurt it |
| Standstill | Mirror Ward as the hourglass turns, interrupt it, or be 32 blocks away |
| Heavenfall | Keep moving off the shadows, get under cover (any roof stops a small one, but only obsidian or a lot of rock stops the last), or Mirror Ward the small ones. Zenith Aegis takes one piece, even the last |

## Commands (operators)
- `/magus duel watch` puts on a live fight: two mages with eight random spells each, health bars and no script. Add `freecam` to walk around it yourself.
- `/magus spar [easy|medium|hard]` starts a fight against a rival mage, who gets eight random spells too. Medium if you don't say. `/magus stop` ends everything.
- `/magus god [easy|medium|hard]` calls up Noctharoth. `/magus god watch` has three mages fight it, and `/magus god banish` sends it away and mends the ground.
- `/magus kiln` takes you to the Kiln without a furnace, and `/magus kiln leave` brings you back. In the Kiln, `/magus kiln volcano` takes you to the nearest volcano `/magus kiln erupt` sets it off, and `/magus kiln boss` takes you to the First Try
- `/magus crossing` takes you to the Crossing, `/magus crossing leave` brings you back, `market` takes you to the Night Market and `boss` to the Collector
- `/magus stair` takes you to the second half of Noctharoth, and `/magus stair leave` brings you back
- `/magus hour` takes you to the Long Hour, `/magus hour leave` brings you back, `clock` takes you to the Great Clock, `colossus` to the yard and `boss` to the Still King
- `/magus gloaming` takes you to the Gloaming without a tree, and `/magus gloaming leave` brings you back. `/magus gloaming lodge` takes you to Vayle's Lodge, `boss` to the Kind Vayle, `hunt` calls the Wild Hunt and `tracks` puts some hoofprints down
- Every mob has a spawn egg in the creative tab. The ones for Azberith and Michael take you to them
- `/magus dummy` puts a training dummy in front of you.
- `/magus duel showcase` plays the choreographed fight with a film camera, also with `freecam`.
- `/magus duel play` puts you in as Player 2 against it.
- `/magus duel players <player1> <player2>` walks two real players through it (stand 7 to 18 blocks apart).
- `/magus learn <spell|all> [players]`, `/magus reload`. For a Mythic spell, `learn` hands over its relic
- `/magus school <cinder|shadow|time|street|none> [players]` puts people in a school (`time` is Hours). `/magus school charge` fills your ultimate *(dev feature)*
- `/magus dark pact <name>`, `/magus dark shards <amount>`, `/magus dark corruption <0-100>` `/magus dark master`, `/magus dark hell` and `/magus dark cleanse` *(dev features)* try out the dark arts without the rituals. `/magus dark hell leave [players]` lets people back out, with nothing won or lost
- `/magus points <amount> [players]` hands out skill points, `/magus respec [players]` gives them all back
- `/magus dev nocooldowns`, `/magus dev unlockall` *(dev features)*. `unlockall` gives you all six relics too

Balance settings are in `config/projectmagus.json`. Spell timings and costs are one table in `Spell.java`. What the first 26 spells do is in `SpellActions.java`, the next 24 are in `Arcana.java`, and the Mythics are in `Mythics.java` and `MythicEntity.java`. The ritual is in the `ritual` package. The 2D mode is `Match2D.java`, `Ringcraft.java` (knockdowns, stamina and super meter) and `Stage.java`, with its camera and controls in `Fight2D.java`. Controller support is the only thing in `src/controllable`.

## Working on it
- `./gradlew build` makes the jar in `build/libs`. Needs Java 25.
- Run **Minecraft Client** in IntelliJ (or `./gradlew runClient`) to play. Every launch pulls the latest `main` from GitHub first. If your own edits clash, it leaves them alone and builds what you have.
- **Minecraft Client 2** is a second player to duel, for testing PvP on one computer.
- `./gradlew runGameTest` checks every counter on a real server.
- `MAGUS_BALANCE=10000 MAGUS_BALANCE_OUT=/tmp/duels.tsv ./gradlew runGameTest` has computers fight that many duels, and `python3 tools/balance.py /tmp/duels.tsv` says which spells win too much. Add `MAGUS_BALANCE_2D=1` for the 2D stage.
- `blockbench/` holds the models. Export as Bedrock Geometry over `assets/projectmagus/geo`, then press F3+T in game.
- `blockbench/magus_player.bbmodel` is a player rig carrying every animation. Blockbench needs the Player Animation Library plugin to keep elbow and knee bends on export.
- `tools/` holds the scripts that made the art, animations and sounds. Rerunning one overwrites hand edits to its output.
- Dev features, safe to remove for a release: `DuelCamera`, `EntityRenderDispatcherMixin` (the film camera), the `dev` command branch, `MagusSounds.devListener`.
