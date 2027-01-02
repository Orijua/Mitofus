# Changelog

All notable changes to this mod are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the versions follow [Semantic Versioning](https://semver.org/) (while the version starts with 0, anything can change between releases).

## [Unreleased]

### Added
- **Own item art, batch 1:** draft textures for the three VR helmets (now flat items, like the basic one), the three smithing hammers, the Commander's and Ruler's swords, the wolfram ingot, raw azurite, the four enhancement stones and the three enhancement scrolls. Items of a family share a silhouette and change palette. They are drafts to be repainted by hand. Redrawn with real 32x32 detail: hammers with a proper head and collar, swords with no gaps in the blade.
- **Talent trees:** each class earns 1 talent point per class level and spends it in its own tree (stat points, better skills and passives, new skills), shown in a new Talents tab. The swordsman has the first tree. A new Talent Scroll (paper, lapis lazuli and amethyst shard) refunds talents; the respec scroll keeps refunding only stat points. Mana cost and cooldown in the Skills tab and HUD include the talents.
- **What comes next for your classes:** the Profile tells which character level opens the next class slot, and hovering a class shows what it still needs for its next grade: class level, talents and its trial.
- **Classes as branches:** the six classes are now branches. The three slots (levels 1, 20 and 50) hold three different branches in any order, and the player's class is the combination of branches they hold, with its own name (six are written by hand, the rest are named after their branches). Each branch keeps its own level, talents, grade and forms. At the village chief, "Change branch" puts another branch in a slot: the first change of each slot is free, the next ones cost 1 gold coin (set per branch in data), and the branch that leaves sleeps with all its progress and comes back as it was. This replaces manual fusions, which are gone together with the hybrid classes and inherited forms.
- **Masteries:** every profession is open from the start and rises to level 50 by doing its work. Two of them can become masteries, chosen in the Profile, and rise to 100. The first change of mastery is free, the next ones cost gold. Professions no longer give attributes; every character has three more free points instead, saved ones included. Nothing already earned is lost: XP above level 50 waits for the mastery, and the Heir of Sancho II is the legendary form of the Blacksmith mastery.
- **Catch-up XP:** a class far below the player's level gets double class XP (set per class in data).
- **Mountain thyme:** the first herb. Any player can plant a cutting on farmland; a ripe plant gives one or two leaves and a new cutting, and counts as a crop for the farmer. Its wild plant is in the game but does not grow in the world yet.
- **Mountain thyme infusion:** use a leaf on a cauldron of water over a fire and fill a bottle when the water turns golden. The drink gives 30 seconds of Night Vision, also at full hunger, and leaves the empty bottle. Left too long it turns bitter and gives half. One leaf serves the whole cauldron.
- **Alchemist:** a new profession, open to everybody like the others. For now it earns its XP by making infusions, more for one taken out at its point.
- **Cook:** a new profession, open to everybody like the others, with its station, the Cooking Pot (a furnace and four planks). It makes a fish and vegetable stew from a salmon, a carrot, a potato, a bowl and a stick, on its own, also with its window closed, or by hand: keep the heat and take it off in time for double XP and a better chance. The stew comes out ordinary or in four ranks, a ranked potato helps, and the bowl comes back when you eat it. Eating it also gives Regeneration I, from 5 seconds for an ordinary one to 25 for a Unique one, unless you already have Regeneration.
- **The Cuélebre:** a new boss in a cave on the snowy coast north of Covadonga, in new worlds. The old serpent sleeps on its gold and lunges at whoever robs it or shoots it from afar: lead its neck into a narrow gap to reach its throat. Its strongest blows knock a shield down, and the xana it keeps captive tells you the trick. It leaves the Cuélebre's Stone, which heals, removes harmful effects and is never used up.

- **Skill slots that tell more:** each slot shows the seconds of cooldown left and, when your mana is too low for the skill, a small drop. Both can be turned off in Mods > Mitofus > Config.
- **Portal to Iberia:** build a closed arch of stone bricks in the overworld, with an opening at least 2 wide and 3 tall, and use a blaze rod on it. Stand in its light to cross to Covadonga, where another arch takes you back to where you came in. In old worlds that arch appears the next time somebody arrives.
- **Crossing effect:** red and gold close over the screen while you cross and open on the other side, instead of the plain loading screen. The impact frame setting tones it down.
- **The way to Iberia:** a new advancement tab tells the next step, from the blaze rod to the endgame helm.
- **Low durability warning:** when something you hold or wear drops to a quarter of its durability, and again at a tenth, a short text tells you, and a small mark for that slot stays in the corner until you repair or change it. Both can be turned off in Mods > Mitofus > Config > Notices.

### Changed
- **The helm is for the endgame:** new players no longer get one and the Crossing Helm has no recipe. The Attuned Helm is made on a smithing table with the Ender Lens, a diamond helmet (or an old Crossing Helm) and an ender pearl, and crosses from anywhere without a portal. Helms are now held for a second instead of clicked. The ones you have still work.
- **A shorter start:** one line of text on the first join, and fewer reminders of the K key.
- **Account in the character menu:** the coins, selling, the daily offer and unbinding the VR helmet moved into the character menu (K), which now opens in every world. The daily offer is delivered straight to the inventory and its config section is now called `offer`.
- **Elites:** their glow takes the color of their element and no longer shows through walls.

### Removed
- **Phone and account terminal:** the phone item, the terminal block, their windows, recipes and the "No signal" state are gone. Old saves ignore the phone flag (save version 4).

## [0.1.0-beta.1] - first beta

First version of Mitofus, with its own design.

### Added
- **VR helmet and the world of Mitofus:** a helmet you use lying down to connect to Mitofus, a dimension with its own character and inventory, safe logout, fatigue and three helmet tiers.
- **Classes and jobs:** class slots at levels 1, 20 and 50, jobs on a separate track, and grades every 100 class levels.
- **Coin purse:** four coin steps (copper, iron, gold, diamond; 1 = 100), a terminal and a phone.
- **Blacksmithing:** smelting and forging minigames, rated equipment with options, appraisal with the Appraiser Eye, and apprentice blacksmiths.
- **Covadonga and Eibar:** the starting village, its quests and the smithy contest.
- **Leveled mobs and elites** with rated loot.
- **Optional JEI and Jade support.**
