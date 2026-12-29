# Project Magus

Fluid magic PvP for Minecraft 26.3 (Fabric), by flopfleee. Twenty spells, each with a tell you can read and a counter you can land. Hits flow into each other, so good reads turn into combos.

**Needs:** Fabric Loader 0.19.5+, Fabric API, on both client and server. Player Animation Library and Bendable Cuboids are bundled.

## Playing
1. Craft a **Magus Grimoire** (book, amethyst shard, lapis, glowstone dust) and use it. You learn Blink and Mirror Ward.
2. Craft spell scrolls, or find them in structure chests, and use them to learn more. Recipes appear in the recipe book once you own a grimoire.
3. Cast with **R G V B Z X C H**. Press **K** to rearrange spells and read their tells and counters. All keys are rebindable.

When a spell is aimed at you, an arrow points at the danger and shows which of your spells answer it. Defences and Blink cancel your own casts, so you can always react.

## Combos
- **A hit lets you cancel** the rest of that spell straight into another attack. Whiffing doesn't.
- **Scarlet Chains drags people.** Look around to swing them, sneak to reel them in, cast again to throw them where you're looking. Throw up to start an air combo.
- **Slams hurt.** Anyone thrown or knocked into a wall, ceiling or floor at speed takes damage and bounces off, ready for the next hit.
- **Staying up:** Titan's Rise launches, Spectral Blades juggles, Meteor Dive finishes.
- **Getting out:** Dawnflare works while you're staggered. Blink breaks chains. Every hit in a row does less damage, down to 45%.

One string to try: Scarlet Chains, throw into a wall, Titan's Rise, Spectral Blades, Meteor Dive.

## Against ordinary Minecraft
Wards stop things that aren't spells too, and stop explosions throwing you.
- **Mirror Ward** parries anything from in front. Melee attackers get knocked back and hurt, a creeper's blast goes to whoever is in front of you, and a warden gets its own boom back.
- **Ossuary Wall** stops anything with the wall in the way. Big blasts chew through it.
- **Zenith Aegis** drinks explosions and warden booms from any side, plus anything from above (anvils, lightning, mace smashes), and powers up your next attack.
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
| Dawnflare | Bait it out: 20 second cooldown |
| Phantom Double | Hit it from range |
| Stasis | Step out as the clock spreads, Blink, or Dawnflare |
| Wyrmfire | Ossuary Wall, get behind them, or land a solid hit |

## Commands (operators)
- `/magus duel watch` puts on a live fight: two mages with random spells, health bars and no script. Add `freecam` to walk around it yourself.
- `/magus spar [easy|medium|hard]` starts a fight against a rival mage. Medium if you don't say. `/magus stop` ends everything.
- `/magus duel showcase` plays the choreographed fight with a film camera, also with `freecam`.
- `/magus duel play` puts you in as Player 2 against it.
- `/magus duel players <player1> <player2>` walks two real players through it (stand 7 to 18 blocks apart).
- `/magus learn <spell|all> [players]`, `/magus reload`
- `/magus dev nocooldowns` *(dev feature)*

Balance settings are in `config/projectmagus.json`. Spell timings and costs are one table in `Spell.java`.

## Working on it
- `./gradlew build` makes the jar in `build/libs`. Needs Java 25.
- Run **Minecraft Client** in IntelliJ (or `./gradlew runClient`) to play. Every launch pulls the latest `main` from GitHub first. If your own edits clash, it leaves them alone and builds what you have.
- **Minecraft Client 2** is a second player to duel, for testing PvP on one computer.
- `./gradlew runGameTest` checks every counter on a real server.
- `blockbench/` holds the models. Export as Bedrock Geometry over `assets/projectmagus/geo`, then press F3+T in game.
- `blockbench/magus_player.bbmodel` is a player rig carrying every animation. Blockbench needs the Player Animation Library plugin to keep elbow and knee bends on export.
- `tools/` holds the scripts that made the art, animations and sounds. Rerunning one overwrites hand edits to its output.
- Dev features, safe to remove for a release: `DuelCamera`, `EntityRenderDispatcherMixin` (the film camera), the `dev` command branch, `MagusSounds.devListener`.
