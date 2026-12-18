# Annoying Goose (Fabric, Minecraft 1.21.11)

A goose that exists to annoy you. It is immortal, takes no damage, wears a white nametag with an orange shadow,
and cannot be reasoned with. Everything is translated: the mod follows each player's own game language
(English by default, Brazilian Portuguese included). Commands and names are in English..

**Requires:** Fabric Loader 0.18.1+, Fabric API. Install it on the server **and** on every client.

## Commands
| Command | What it does |
|---|---|
| `/goose summon [name]` | Summon a goose next to you (default name: Goose) |
| `/goose name <name>` | Rename your geese |
| `/goose remove` | Send away the geese you summoned |
| `/goose peace` | 1 minute of truce for whoever it is annoying (5 minute cooldown) |
| `/goose send <player>` | Send one of your geese to annoy someone else |
| `/goose decline` | Toggle: no goose will annoy you (and nobody can send you one) |
| `/goose event [type]` | Force a mini-event: `catch` `duckduckgoose` `statue` `hide` `egg` `simon` `toll` `feathers` `quiz` `typing` `race` `follow` |


## What the goose does
- Sarcastic chat messages that fit your situation (low health, hungry, mining, raining, Nether...) and random ones. Always ending in "quack quack".
- Steals items and armor, one at a time, carries them in its beak like a fox and drops them after running away.
- Snatches the weapon from your hand during a fight. Steals food from your inventory and really eats it.
- Picks up dropped items. Subtly shuffles your inventory and hotbar. Slips your held item out of your hand.
- Jumps on your face, blinds and slows you until you hit it 3 times.
- Grabs you by the head and flies you far away, then drops you with slow falling.
- Pushes that deal no damage. Brings monsters riding on its back, like a chicken jockey.
- Fake creeper hisses, fake TNT, cave sounds, fake "Herobrine joined the game", a fake death screen, coordinates (rounded) shouted to the crowd.
- Glows you up, makes you hungry, tires your mining arm, spins you around, makes you look at the sky, swaps your hands, closes your chests, wakes you up, pulls you off boats and horses.
- Follows you through any dimension change instantly, wherever it was. Rides in your boat, swims or flies beside it, never twice the same way in a row.
- 12 mini-events at random: Catch the Goose, Duck Duck Goose, Statue, Hide and Seek, Hot Egg, The Goose Says, Toll, Feather Rain, Goose Quiz, Beak Twister, Race, Follow the Leader. Win and you get a prize and 2 minutes of peace. Lose and the goose lands on your face.

## Multiplayer
- The goose switches victim on its own every ~3 minutes between online players (and right after a mini-event).
- It only talks to its victim and players within 48 blocks (config option for global chat).
- If the victim leaves, it looks for another, but only while whoever summoned it is online. Otherwise it sleeps.
- Limits: 2 summoned geese per player, 20 in the world.
- `config/ganso.json` (created on first run): `intensity` (0.2 to 5), `switchVictim`, `switchVictimMinutes`, `maxPerPlayer`, `maxInWorld`, `globalChat`, `chatRadius`, and switches `stealArmor`, `headGrab` and `miniEvents`.

## Building
Java 21 and Gradle 9.2+: `gradle build`. The jar is in `build/libs` (use the one without `-sources`).
The included GitHub Actions workflow builds it for you.

The goose only pulls pranks that make sense right now: no armor-stealing without armor, no "it's raining" underground, no hunger for creative players, and so on.
