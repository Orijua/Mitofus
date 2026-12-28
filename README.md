# Mitofus

A role-playing world inside Minecraft (NeoForge 1.21.1). Build one character with classes, professions, quests, levels and an economy of coins, and light a portal to travel to **Mitofus**, a dimension of its own.

**Status: beta (0.x).** Saves from earlier versions are not guaranteed to load in later ones.

## What it is

Mitofus is one more dimension, like the Nether. You keep one character everywhere, with the same inventory, and the role-playing rules work in every world.

- **Portal to Iberia:** a stone brick arch lit with a blaze rod takes you to Mitofus and back; your character and inventory go with you. An endgame helm crosses without it.
- **Levels, stats, titles and skills** with their own profile, quest and journal screens.
- **Classes and professions:** class slots that unlock with your level, and professions that all rise by working, two of them up to mastery.
- **Blacksmithing:** smelting and forging minigames, hammers, new metals (wolfram, mithril, blue azurite) and equipment with eight ratings from Common to Mythic and rolled options.
- **Covadonga and Eibar:** the starting village and its quests, the smithy and the production contest.
- **Economy:** a coin purse with four steps (copper, iron, gold, diamond), a shop with a daily offer, trading and apprentice blacksmiths.
- **Leveled mobs and elites** with rated loot.

## Game encyclopedia

A game encyclopedia is maintained separately as a reference for the game's
systems, equipment, entities, professions, quests and places. It distinguishes
implemented gameplay from designs that are not yet available. The mod's code
and release notes remain the references for what a particular version contains.

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.265 or newer
- [Curios API](https://github.com/TheIllusiveC4/Curios) 9.6.1+1.21.1 or newer (required, on the client and the server): it provides the accessory slots

## Installation

1. Download the mod jar from the releases page of this repository (or build it with `./gradlew build`; the jar is in `build/libs`).
2. Put it in the `mods` folder of a NeoForge 1.21.1 instance, together with the Curios API jar.
3. Start a **new world**: the Mitofus dimension and its places are only generated in new worlds.

### Optional: livelier villagers and animals

The mod's own characters bring their animations with them. For vanilla villagers and animals we recommend [Fresh Animations](https://modrinth.com/resourcepack/fresh-animations) by FreshLX, a resource pack that is not part of this mod. It needs two client mods, [Entity Model Features](https://modrinth.com/mod/entity-model-features) and [Entity Texture Features](https://modrinth.com/mod/entitytexturefeatures). Each player can install it or not; servers do not need it.

## Building and testing

- `./gradlew build`: compiles and runs the unit tests.
- `./gradlew runGameTestServer`: runs the game tests on a headless server.
- `./gradlew runClient`: starts the game with the mod.

## AI usage notice

This project is developed with the assistance of AI tools (code, tests, documentation, design ideas and some textures). The author directs, reviews and is responsible for what is published.

## License

Unless otherwise stated, the original source code and original assets in this repository are licensed under the **Mozilla Public License 2.0 (MPL-2.0)**. See [LICENSE](LICENSE.md) for the full text. Third-party software and assets remain subject to their respective licenses. Not an official Minecraft product; not approved by or associated with Mojang or Microsoft.

## Credits

- Project author: Orijua
