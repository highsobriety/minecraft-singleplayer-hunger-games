# Minecraft Singleplayer Hunger Games

A singleplayer Hunger Games mod for Minecraft Java Edition **1.21.1** on **Fabric**. Right-click the **Hunger Games Horn** to open a setup menu. Pick the arena size, countdown, tribute count, loot chest count, structures and mode (play as a tribute or watch as a spectator), then press **Start Games**. The arena is built around where you stand, named tribute NPCs spawn on their own platforms, a big countdown runs down to 0, and then the fight for the Cornucopia begins.

> **Recommended launcher: [Prism Launcher](https://prismlauncher.org/).** Prism Launcher is a free, open-source launcher that makes Minecraft modding fast and easy. It can download Minecraft 1.21.1, install Fabric Loader, manage Java 21, and keep the mod files in the right folder for you. You can also use the official Minecraft launcher or another launcher with a manual Fabric install (see below).

## Features

- **Full 3D arena** built around your feet, with selected size, biome theme, starting platforms, a chest ring, a Cornucopia, and a glass dome around the whole play area.
- **Nine random center styles:** classic Cornucopia, **lake arena with 12 walkable spokes**, sculpture garden, stone circle, hedge maze, bonfire camp, **stone amphitheater**, **open crystal geode**, and **giant glowing mushroom grove**. The style blends with the biome.
- **Play or Spectator mode:** fight as a tribute or watch as a game maker. In Spectator mode, a small HUD strip and a non-pausing **tribute list** (press `G`) show the living tribute names, with **< Prev**, **Next >** and **Free** buttons plus `[` / `]` keys to switch tribute and attach the camera at once.
- **Up to 23 named tribute NPCs** with unique names, name tag colors, and 23 skins. The skins share one outfit style: a dark brown hooded jacket with black harness straps and zipper, dark cargo pants and brown tanker boots. Some tributes have different shirt colors, and skin tones and hair styles vary between the tributes, with different hair styles for girls and boys.
- **Smart tribute AI:** looting, weapon search, melee, bows with timed draws, throwing knives, personalities, alliances, rarer duel breaks, bloodthirsty killing rushes, healing with supplies, stealth and sneaking, fleeing and chasing, territory claims, patrols, outskirts trips, rare bloodbath hiding, lake spoke routing, and endgame hunting. A late-game pressure system makes tributes focus on finding the next rival, hunt across the whole arena, and fight more instead of teaming or running away as fewer combatants remain. The AI code is optimized to skip repeated scans and checks, so tributes react quicker to nearby enemies, chest changes and blocked paths.
- **Custom weapons and items:** Throwing Knife, Machete, Spear, Scythe, Bandage, and the Hunger Games Horn.
- **Weapon animations:** throw motion for throwing knives, spear thrust, scythe sweep, normal swings for machetes and vanilla weapons, and a bow aim pose. Players see first-person and third-person motion; NPCs play the same motions in third person.
- **Natural wilderness arena:** biome-based terrain blocks, a dense tree belt, scattered trees, passive wildlife, random loot structures (huts, towers, ruins, camps, giant trees, shrines, plus a rare small volcano and a rare ruined ghost town), and small traps near the dome edge. Random structures only spawn on gentle, dry land and get a filled foundation under their pads, so they do not float. The forest ring around the flat center also has biome and center-style decoration: leafy bushes, cacti, flowers, small ruins, standing stones, hedges, log camps, crystals, pedestals or giant mushrooms in an even pattern.
- **Rich chests:** 4 to 24 Cornucopia chests plus structure chests, with outer and inner loot rolls, a 50% hollow Cornucopia with 4 extra inner chests, and the Hunger Games weapons weighted more in inner chests. Diamond swords and diamond armor are rare, so most fights use wood, stone, iron and the mod weapons, and the fights stay fair.
- **Readable feedback:** title countdown, action-bar alive count, tribute chat lines, chest lid opening and closing sounds, death cannon sound, red locator flares for the last 5 to 8 tributes, and a victory jingle with fireworks.
- **Saved games:** arena bounds, center style, dome protection, active match state, roster, player mode, and victory timing are saved with the world.
- **Extensible code:** one config file for tuning, a brain registry for new AI, a hook bus for alliances/zones/events, and readable helper classes for roaming, looting, healing, duels, alliances, stealth, and territory.

## Versions you need

| What | Version | Notes |
| --- | --- | --- |
| Minecraft Java Edition | **1.21.1** | This mod supports 1.21.1 only. Java Edition, not Bedrock. |
| Java | **Java 21** | Required by Minecraft 1.21.1 and Fabric. Prism Launcher usually selects or downloads it for you. |
| Fabric Loader | **0.16.0 or newer** | Built and tested with **0.20.1**; latest 0.16+ loader is fine. |
| Fabric API | **`0.116.19+1.21.1`** | Required dependency. Use the build for Minecraft 1.21.1. |
| Minecraft Singleplayer Hunger Games | **1.4.9** | File: **`hungergames-1.4.9.jar`**. Download it from the [Releases tab](https://github.com/highsobriety/minecraft-singleplayer-hunger-games/releases/latest). |
| Launcher | **[Prism Launcher](https://prismlauncher.org/) recommended** | Free and open source. Handles Minecraft, Fabric, Java, and mods in one place. |
| Operating system | Windows, macOS or Linux | Any system that runs Minecraft Java 1.21.1. |

For modders: the project uses Mojang official mappings, Fabric Loom `1.14.10` (`net.fabricmc.fabric-loom-remap`), Gradle `9.2.1` (the wrapper is included), and a split client source set.

## Install with Prism Launcher (recommended)

1. Download and install **Prism Launcher** from <https://prismlauncher.org/>. Open it and sign in with your Microsoft account.
2. Click **Add Instance**. Name it `Hunger Games`. Select Minecraft version **1.21.1**. In the Mod Loader section choose **Fabric**, with loader **0.20.1** (or any 0.16.0+ loader). Click **OK**.
3. Right-click the new instance and choose **Edit**, then open the **Mods** tab. Click **Download mods**, search for **Fabric API**, pick version **`0.116.19+1.21.1`**, and click **Review and Download**.
4. Download **`hungergames-1.4.9.jar`** from the [Releases tab](https://github.com/highsobriety/minecraft-singleplayer-hunger-games/releases/latest). In the Prism Mods tab click **Add file** (or **Add jar**) and select the downloaded mod JAR.
5. Check that both **Fabric API** and **Hunger Games** are enabled in the Mods list. In **Settings → Java**, make sure Java 21 is selected; Prism Launcher can download Java 21 for you if needed.
6. Close the edit window and click **Launch**. Create or open a singleplayer world, get the Hunger Games Horn, and right-click to start.
7. With 4 GB or more memory free, give the instance a little extra RAM in Prism's Java settings. Large arenas generate many chunks and can pause for a while on the first build.

## Manual install (official launcher or other launchers)

1. Install **Java 21**.
2. Install **Minecraft Java Edition 1.21.1** with the official launcher and run it once so the game files exist.
3. Install **Fabric Loader** for 1.21.1 from the Fabric installer at <https://fabricmc.net/use/installer/>.
4. Download **Fabric API `0.116.19+1.21.1`** from Modrinth or CurseForge, and download **`hungergames-1.4.9.jar`** from the [Releases tab](https://github.com/highsobriety/minecraft-singleplayer-hunger-games/releases/latest).
5. Put both JAR files in your Minecraft `mods` folder:
   - Windows: `%appdata%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
6. For a custom launcher such as MultiMC, use its own instance `mods` folder instead.
7. Start the game with the **Fabric 1.21.1** profile, create or open a singleplayer world, and use the Hunger Games Horn.

**Prism Launcher is still the fastest route** because it avoids manual folder paths and Java setup.

## Build from source

```bash
./gradlew build
./gradlew test
```

The unit tests in `src/test/java` check the smart brain rules for bow back-away, retreat to heal, lava/fire trap avoidance, duel break rules, defensive last-enemy behavior, custom weapon tuning, the platform spacing and distance from the chests, the biome terrain themes, the random platform/Cornucopia styles, the resized presets and dome bounds, the fast dome shell against the brute-force shell, the random center styles (lake spokes, lake geometry and spoke routes, flower palettes, stone circle, maze gates, bonfire geometry, amphitheater, crystal geode, mushroom grove and biome materials), the bloodbath hide tuning, the weapon attack animation durations, the full-arena roam radius and random roam points in every direction, the saved roam radius, the area-scaled outer structures and tree belt, the rare volcano and ghost town, the structure site slope limits and filled foundations, the biome and center-style ring decor (cacti and dry ruins in deserts, bushes/flowers/ruins and style features), the loot rolls and hollow Cornucopia inner chests, the low diamond sword and diamond armor chance, the small trap band, the bandage heal, the late-game flares (5 to 8 tributes), the late-game pressure rules (hunting range, faster scans, fewer teams, less fleeing, fewer duel breaks, more chasing and bloodthirst), the loot search rule for weaponless tributes and the close-range stealth rules. No game client is needed.

On Windows use `gradlew.bat build`. The mod JAR is written to:

```
build/libs/hungergames-1.4.9.jar
```

`hungergames-1.4.9-sources.jar` is written next to it. `./gradlew runClient` starts a development client with the mod and Fabric API loaded. You need JDK 21 for the build.

## Troubleshooting

- **The game crashes on launch or the mod is missing:** check that Minecraft is **1.21.1**, Java is **21**, Fabric Loader is **0.16.0+**, and **Fabric API `0.116.19+1.21.1`** is in the same `mods` folder as `hungergames-1.4.9.jar`.
- **The game is slow or freezes after pressing Start Games:** arena building runs on the server thread. A Large arena can take a while on the first build in a new area. Wait for the countdown to appear; later builds in the same area are faster.
- **I cannot break the dome after a match:** in survival, use a diamond or netherite pickaxe, or switch to creative mode. During a match, only creative players can break the dome.
- **A match got stuck:** run `/hungergames stop`.
- **The log says `No data fixer registered for hungergames:tribute`:** this line is harmless.

## Play

### Get the Horn

- **Creative:** the **Hunger Games Horn** is in the **Combat** tab of the creative inventory.
- **Survival:** craft it with 4 gold ingots around a nautilus shell:

```
 G
GNG
 G
```

  (`G` = gold ingot, `N` = nautilus shell)

### Start the Games

Right-click with the Horn (on a block or in the air). A **setup menu** opens on the client.

Setup menu options:

| Option | Values | Default |
| --- | --- | --- |
| Arena size | Small (85 base / 351 wide dome), Medium (109 base / 451 wide dome), Large (141 base / 583 wide dome) | Medium |
| Countdown | 3 to 60 seconds | 10 seconds |
| Tributes | 1 to 23 NPC tributes | 23 |
| Loot chests | 4 to 24 chests around the Cornucopia | 12 |
| Structures | On or Off: random huts, towers, ruins, shrines, camps, giant trees, a rare small volcano and a rare ruined ghost town with extra loot chests, plus a few small traps near the dome edge | On |
| Mode | **Play** (fight as a tribute) or **Spectator** (game maker: watch from above the Cornucopia) | Play |

Use the `-` and `+` buttons to change a value. Press **Start Games** to build and start. Press **Cancel** or `Esc` to close the menu without starting. The menu remembers your last choices for the current game session.

The arena is always built **around where you stand when you press Start Games**. The block you clicked does not move the arena center. The menu closes and the server builds the arena at the ground block under your feet.

Starting a match:

1. Puts you in **survival** mode on platform 0. In **Spectator** mode, it turns you into a **spectator camera** above the Cornucopia instead (see below).
2. Builds a flat circular **base area**: Small is radius 42 (**85 blocks across**), Medium radius 54 (**109 across**), Large radius 70 (**141 across**). These presets are one small step down from the old huge sizes, so each preset still feels big but the outskirts are not too huge. The dome around the base is slightly smaller too, and most of the arena is still natural land in the outskirts around the flat base:
   - The **flat center** is picked at random for each match from **nine styles** (weights: 22% classic, 14% lake, 10% sculpture garden, 9% each for stone circle, hedge maze, bonfire camp, amphitheater, crystal geode and mushroom grove) and blended with the biome. Every style keeps the normal chest ring around the center clear:
     - **Classic garden:** the themed flat base with the Cornucopia and its chest ring (including the 50% hollow Cornucopia), as described below.
     - **Lake arena:** a large round lake with the Cornucopia on a **central stone island**, **12 land spokes** running from the island to the shore, and the starting platforms on **pillars in the water**. A 3-block beach strip (sand, red sand or snow, fitting the biome) and the biome's shore trees and plants go around the lake. The lake bed uses sand, clay and gravel (red sand and terracotta in badlands, gravel in snowy biomes). Tributes can swim across the water and walk on the land spokes. Most NPCs (88%, `LAKE_SPOKE_ROUTE_CHANCE`) pick the nearest spoke as their route to the Cornucopia: they swim to the spoke's outer end, climb onto the land, walk along the spoke to the island, then loot the chests. The rest swim straight to the island. Tributes leaving the island for the beach or woods use the same spoke routing, or swim to the nearest shore.
     - **Sculpture garden:** the Cornucopia is replaced by a **white crystal sculpture** on a quartz podium, with the outer chests in their normal ring around it. **12 radial flower beds** use flowers picked for the biome (for example blue orchids in jungle, white tulips in snowy biomes, orange and red tulips in badlands), with green paths between the beds and a ring of 12 quartz pedestals with sea lanterns around the plaza.
     - **Stone circle:** a ring of **12 standing stones** on a circular stone path around a raised dais and a **glowing monolith** in the center. The stones use biome stone (stone bricks or mossy bricks in temperate, taiga and jungle, smooth sandstone in desert, terracotta in badlands, polished andesite in savanna) with packed ice trim in snowy biomes, and every third stone has a light cap. The monolith top uses a biome light (sea lantern, glowstone or shroomlight).
     - **Hedge maze:** **three circular hedge or wall rings** wrap the center, with **four gates** in each ring. Outer and inner rings open on the cardinal directions; the middle ring opens on the diagonals, so tributes weave between the rings. Walls are oak, spruce, acacia or jungle leaves in leafy biomes, spruce leaves with a **snow cap** in snowy biomes, sandstone in desert, and terracotta in badlands. Stone gate posts with a biome light stand at the four outer gates, and a lantern pillar marks the center.
     - **Bonfire camp:** a **large bonfire** of five campfires (soul campfires in snowy and taiga biomes) sits on a round stone plinth in the center. **Eight log benches** from the biome's trees form a ring around it (stone or sandstone benches in desert and badlands), with four lantern posts just behind them. Biome stone trims the plinth and the lanterns match the biome theme.
     - **Amphitheater:** three **stepped stone seating tiers** form a ring around the center with four open gates on the cardinal axes and a checkered stone walkway beside the chests. **Eight weathered pillars** stand around the rim, with biome lights on the taller ones. The stone and lights use the biome theme.
     - **Crystal geode:** an open **amethyst geode shell** of amethyst blocks, budding amethyst, calcite and smooth basalt wraps the center, with four entrances and **eight crystal spires** topped with amethyst clusters or buds. The floor ring is a calcite and amethyst mosaic, with extra crystal clusters on the rim.
     - **Mushroom grove:** a mossy floor ring with glowing shroomlight spots holds **eight giant glowing mushrooms** with tall stems, red and brown caps, and shroomlight on their undersides. Small red and brown mushrooms grow around the ring.
   - a flat themed floor with a central plaza,
   - a themed forest ring with ground cover, trees and a patterned ring of biome and center-style decor inside the outer edge of the base (leaf bushes, cactus in desert and badlands, flower patches, small sandstone/stone/terracotta ruins, or the center style's own feature),
   - one starting platform per tribute plus one for you, evenly spaced in a wide ring (radius about 27.5, 35.5 and 46 blocks for Small, Medium and Large) with at least 5.5 blocks between platform centers,
   - a **Cornucopia** in the middle, built as a large horn along a curved spine. About half the time (50%) it is **hollow**, with an open 3-wide, 3-high entrance on its east side and **4 extra chests inside**; the other half it is built without an entrance or inner chests. In a hollow Cornucopia the outer chests leave the entrance path clear.
   - the chosen number of single chests around the Cornucopia, stocked with weapons (swords, axes, bows, throwing knives, machetes, spears, scythes), armor, and supplies (food, golden apples, bandages, potions). Diamond swords and diamond armor are **rare**: a diamond sword is about 0.5% of outer weapon rolls and 0.7% of inner weapon rolls, and all four diamond armor pieces together are about 1.9% of armor rolls. **Outer chests** (around the Cornucopia and in structures) roll **2 weapon picks, 1 armor pick and 2 supply picks** (at most 5 stacks), so they are not packed full. **Inner chests** inside a hollow Cornucopia are richer: **5 weapon picks, 2 armor picks and 2 supply picks** (at most 9 stacks), and their weapon table favors the Hunger Games weapons (machete, spear, scythe, throwing knife).
   - When **Structures** is On, up to **28** random structures (wooden huts, stone watchtowers, mossy ruins, giant trees, camps with campfires, quartz shrines, a rare **small volcano** and a rare **ruined ghost town**) spawn **outside the main arena**, in the natural ring of land between the base edge and the dome. About **8%** of placed structures are a volcano and about **16%** are a ghost town; the rest are the six common types. The volcano is a small tuff, basalt and blackstone cone with a crater lava pool, a walled lava channel pouring down one side and a rimmed 3x3 lava pool at the foot; all lava is enclosed so it stays inside its 15x15 site. The ghost town is a 15x15 ruined settlement with four broken stone and wood houses around a cracked crossroad and a covered stone well. Both rare layouts get a larger flat pad and need more space from their neighbors. The count grows with the arena area: about 11 on Small, 18 on Medium and 28 on Large. They are placed one per compass sector, so every direction has landmarks and loot chests. They stay clear of the dome shell and each other and only spawn on gentle, dry land: every footprint column is checked for solid ground (no water, lava, cliffs or tree tops) and the ground height spread must be small. Each site gets a chamfered pad at the median ground height; natural solid ground at pad level is kept, and every air gap under the pad is filled down to solid ground (up to 10 blocks) so no structure floats over a slope. The pad uses the biome's ground and patch blocks, and natural biome cover (grass, flowers, ferns or dead bushes) is placed around the finished structure. Traps use the same flat-land and filled-foundation check. Most structures hold a stocked loot chest (some hold two). These chests are added to the match chest list, so tributes can loot them too. A few small traps also spread around the outer strip near the dome edge: Small and Medium arenas get 2, Large gets 3. The types are a TNT block flush with the ground under a stone pressure plate, a recessed 3x3 lava pit with a stone brick rim, and a recessed 3x3 water pit with a stone brick rim; the types cycle, so a full set has one of each. Traps stay 12 blocks from structures, 16 blocks from each other and 9 blocks inside the dome.
   - **Patterned center-ring decor:** in the forest ring around the flat center, evenly spaced angular slots form a ring of biome and center-style features instead of only trees. Each slot is placed on a gentle inward/outward wave with a style-based rotation, and trees are thinned to about 30% for styles with their own feature pattern. Desert and badlands rings use **cacti** (single and paired), **dead bushes** and small **sandstone or terracotta ruins**. Temperate, snowy, savanna, taiga and jungle rings use rounded **leaf bushes**, **flower patches**, and small stone, mossy, icy or sandstone **ruins**. Each center style can add its own feature: **quartz pedestals** (sculpture garden), **standing stones** (stone circle), **clipped leaf hedges** (hedge maze), **log stumps** (bonfire camp), broken **ruin walls** (amphitheater), **amethyst crystal clusters** on calcite (crystal geode), or small **giant mushrooms** (mushroom grove). Flowers and ground cover are scattered around the features to blend them into the ring.
   - A dense **tree belt** 10 blocks wide is planted right outside the flat base in the biome's tree types, so the flat center sits in a ring of trees. More scattered trees are added through the rest of the natural land out to near the dome. The untouched biome terrain and its existing trees stay in place, and more themed passive animals (cows, sheep, rabbits, foxes, camels, parrots and so on) are added there.
   - A semi-transparent glass **dome** (light blue glass with cyan bands) closes the whole play area: it covers the base and the natural outskirts, and it continues underground as a wall and a bottom floor so you cannot dig out. The dome radius scales with the arena, so it always grows with the arena: Small has a 351 block wide dome, Medium 451, and Large 583 (about 22, 28 and 36 chunks across). The flat base is 85, 109 and 141 blocks across, so the flat base is about a quarter of the dome width and about 6% of the arena area; most of the arena is natural land in the outskirts.
3. Spawns the chosen number of named tribute NPCs, each with a unique name, name tag color and skin, on its own platform. In **Play** mode you are moved onto platform 0. In **Spectator** mode platform 0 stays empty and you are moved to a camera spot directly above the Cornucopia.
4. Shows a big title countdown on screen from the chosen number down to **0**, plus a subtitle and action-bar text. **In Play mode you and the NPCs stay frozen on your starting platforms until zero.** During the countdown you can look around, but moving, jumping or being pushed is undone on the server each tick. In **Spectator** mode the countdown still shows, but you are not locked and can fly around freely. The platform lock is saved with the match and is released when the countdown hits 0 or the match stops.

### Spectator / game maker mode

Choose **Spectator** in the **Mode** row of the setup menu and press **Start Games**. You do not take part in the match.

- The arena, Cornucopia, chests and all chosen NPC tributes are built and spawned as usual. Platform 0 stays empty.
- You become a **spectator camera** (Minecraft spectator mode) **20 blocks above the arena floor, directly above the Cornucopia** (the horn tip is 13 blocks high). You can fly anywhere and through blocks while watching. You are not frozen during the countdown.
- **Spectator tribute UI:** a small HUD strip at the top right shows who you are watching and the keys. Press **`G`** (rebindable in Controls) to open a transparent **tribute list** that does not pause the game. It shows the living tribute names and **< Prev**, **Next >** and **Free** buttons. Click a name to attach the spectator camera to that tribute at once; the list closes so you can look around. **Prev** and **Next** cycle through living tributes and keep the list open. **Free** returns to your own free camera. You can also press **`[`** and **`]`** (rebindable) at any time to switch tribute without opening the list. If the watched tribute dies, the camera returns to free view and the list updates. The list and keys work during the countdown and during the hunt.
- Tributes do not target spectators. They loot and fight each other.
- **Game end:** when only one tribute is left (the winner) or none are left, the Games end. The title shows **GAMES OVER** and `<Name> wins the Hunger Games!`, and you return to your previous game mode (survival by default) on the empty platform 0. With one tribute, the Games end right after the countdown. You do not get the victory fireworks or the victory title.
- **End early:** use `/hungergames stop` at any time to end the match and return to normal. The surviving tributes are removed.
- The spectator flag, the game mode to restore and the return platform are saved with the world, so a match reloaded in the middle still restores you when it ends or is stopped.

### Custom weapons

Four Hunger Games weapons are added. They appear in the **Combat** creative tab, in the Cornucopia chests, and have crafting recipes.

| Weapon | How you use it | Player damage | NPC cooldown | Special | Crafting |
| --- | --- | --- | --- | --- | --- |
| **Throwing Knife** | Right-click to throw (stack of 16) | 3.5 on hit | 1.5 s between throws | NPCs carry up to 6 and throw them at medium range | 1 iron ingot + 1 stick gives 4 |
| **Machete** | Melee | 5.0, fast swings | 0.7 s | 320 durability | 2 iron ingots + 1 stick |
| **Spear** | Melee | 4.5 | 0.9 s | 4.2 block reach (player and NPC) | 1 iron ingot + 2 sticks |
| **Scythe** | Melee | 7.0, slow swings | 1.3 s | 3.6 block reach, 500 durability | 2 iron ingots + 2 sticks |

NPC tributes use machetes, spears and scythes like other melee weapons (the spear has longer NPC attack reach too) and throw knives from their pack at enemies between 3.5 and 16 blocks away.

**Attack animations:** the **machete** uses the normal sword swing. The **spear** has a short forward thrust animation (**0.6 seconds**, 12 ticks, `WeaponConfig.SPEAR_ANIM_TICKS`) and the **scythe** has a wider sweep animation (**0.9 seconds**, 18 ticks, `WeaponConfig.SCYTHE_ANIM_TICKS`). Players see them in first person and third person when they hit a mob with a spear or scythe. NPC tributes sync their attack animation to clients and play the same motion in third person. The **throwing knife** has a 0.4 second **overhand** throw animation (first person, third person and NPCs): the arm pulls back behind the head, swings over the shoulder, and follows through.

### Bandage

Bandages are a healing item, not a weapon.

- **Use:** hold right-click for **4 seconds** (80 ticks). When it finishes it heals **4 hearts** (8 health) at once, then gives **Regeneration I (slow healing) for 10 seconds** (200 ticks). Moving or releasing early cancels the use. You cannot start using one at full health.
- **Stack size:** 16. Found in the **Combat** creative tab and in Cornucopia chests.
- **Crafting:** 2 paper + 1 string gives 2 bandages (shapeless recipe).

### After zero

- **Biome terrain:** the flat base terrain follows the biome you stand in. Snowy, frozen and icy biomes build a snow arena with packed ice patches and spruce trees. Desert builds sand. Badlands builds red sand and terracotta. Savanna, taiga and jungle use their own ground cover and trees. Other biomes use the temperate grass arena. Outside the base, the original biome terrain stays in place.
- **Dome protection:** while a match is active, no player can break the dome blocks unless that player is in **creative** mode. Tributes never break blocks. After the match ends (victory, defeat or `/hungergames stop`), the dome works like obsidian: a survival player needs a **diamond or netherite pickaxe** to break it and leave. Creative players can always break it. Dome bounds are saved with the world, so protection works after a reload.
- **Tribute speed:** tributes now **run** nearly all the time, at about **5.5 blocks/s**. That matches a sprinting player (about 5.6 blocks/s) and is never faster. Running (path speed 1.1 plus the 30% sprinting bonus) is used for looting, fighting, bow movement, retreating, fleeing, chasing, duel breaks, moving to an area and trap sidesteps. At the start, when the countdown hits 0, they sprint to the chests. **Walking** (path speed 0.9, about 2.8 blocks/s) is used for exploring the natural land, for patrols when 6 or fewer tributes remain, and while sneaking.
- **Sneaking:** you can sneak (crouch) to be much harder to notice. A sneaking player is only noticed inside about a third of the normal detection range, and inside that range a tribute has only a 15% chance per scan to spot you. **Close range is never ignored:** a sneaking player within **4 blocks** is always noticed, even by a tribute that is looting, and between 4 and 6 blocks the notice chance is at least 35% per scan. Sneaking works best against a tribute that is **alone** (no other tribute within 20 blocks: 6% per scan and even shorter range) or that **just got away from being hunted** (it just fled or gave up a chase: 4% per scan). NPC tributes also sneak: after escaping a fight a tribute sneaks away for 4 to 8 seconds, and some patrols are done while sneaking. Being hit ends an NPC's sneaking.
- **Exploring and spreading out:** tributes are not limited to the flat center. The AI now knows the full playable radius including the natural land (`roamRadius`: 163 blocks on Small, 213 on Medium and 279 on Large). When an idle tribute has no target or territory, it has a 45% chance every 4 seconds to walk at the slow walk pace to a random walkable point in the natural land, from a quarter of the roam radius out to near the dome edge. Random points are spread evenly by area and cover all directions. On arrival or timeout it may pick another point. This runs for every tribute during the whole match, not only when few remain. Long walks use short pathfinding waypoints (24 blocks) so tributes can cross the large arena.
- **Leaving the middle at the start:** 35% of tributes skip the Cornucopia rush and run straight to a structure chest in the natural ring. Some tributes (45% chance each) leave the center after looting and walk out to about 35% of the roam radius before joining the fight. Defensive tributes without a target move out to about 30% of the roam radius. Armed tributes with no target have a 35% chance every 10 seconds to go to an outer structure chest. Together with the outer structures in every sector, this pulls tributes away from the center in every direction.
- **Patrolling and searching:** when at most 6 NPC tributes remain and a tribute has no target, it has a 50% chance every 5 seconds to start a patrol for 9 to 18 seconds. It walks (the slow walk pace) to random walkable points anywhere in the playable arena, including the natural land, to search for hidden enemies. Some patrols are sneaking patrols (35%). This is random and helps end matches in the big arenas.
- **Temporary territory control:** every 5 seconds a fighting tribute has a 35% chance to take over an area for 15 to 35 seconds plus travel time (up to 60 seconds more for far areas). In 15% of cases the area is the **Cornucopia** (12 block radius); otherwise it is a random 10 block area in the natural land, from 30% of the roam radius out to near the dome edge. The holder walks to the area using waypoints, guards it, and only fights enemies that come inside or near it (it still hunts the last enemy when nobody else is left). An enemy within 6 blocks is always engaged, even outside the claimed area. Nearby temporary team mates have a 60% chance each to join the same area. Tributes say a line in chat when they claim an area. Claims end by themselves.
- **Tributes without loot search chests:** a fighting tribute with no usable weapon (no melee weapon, no bow with arrows, no throwing knives) goes back to the nearest chest that still has useful loot after a short delay (1 second), even when enemies are near, and loots again. It may say a line such as `I need a weapon.` Armed tributes wait 10 seconds before looking for better loot again; at that point they have a 35% chance to head for an outer structure chest in the natural ring. Chests inside the arena base come first for the initial rush and weapon searches; outer structure chests are tried when the base chests have no useful loot, or on an armed outer trip. A chest that cannot be reached is skipped for that looting trip, and looting trips have a 50 second safety limit.
- **No ignoring enemies up close:** a tribute always reacts to an enemy within 6 blocks. A territory holder engages it even outside its area, a retreat from the Cornucopia is cancelled, a duel break is interrupted by a third enemy, and a target that was lost after a chase is targetable again right away. Being hit always turns the tribute on its attacker at once. Target scans run every 0.25 seconds, and the last-enemy check is cached once per tick so big arenas do fewer entity scans.
- **Random looks:** most matches use the classic stone brick platforms and the classic gold Cornucopia. Sometimes the platforms use a random style (sandstone, prismarine, deepslate, nether, quartz, end stone or mossy stone) and the Cornucopia uses a random palette (emerald, frost, amethyst, iron, ocean or nether).
- The title shows **0** and the subtitle says **GO! Loot the Cornucopia!**
- **Lake arena movement:** in a lake center style, tributes at the starting pillars swim to a land spoke (most choose the nearest spoke) or directly to the island, climb out of the water onto the land, and run along the spoke to the Cornucopia. Tributes swimming to the island can climb onto the beach and spokes. When a lake tribute runs to the outer woods or a structure, it walks out along a spoke or swims to the nearest shore.
- **Bloodbath hide (rare):** when a match starts, **12%** of tributes (`BLOODBATH_HIDE_CHANCE`) may decide to run away from the Cornucopia instead of rushing it. They run deep into the woods to a random outer anchor at **50–72%** of the roam radius (same depth as the outskirt patrol), crouch at the spot, and wait for the first bloodbath to calm down: at least **7 seconds** hiding and no elimination for **4 seconds**, or the match drops to **8 or fewer active tributes**, then they return to the Cornucopia to try to grab leftover loot. They return anyway after **30 seconds** if still alive. Being attacked, getting stuck several times, or the match ending early cancels the hide. This roll happens once per tribute at the start, only for tributes using the smart brain.
- **First rush:** at zero, most NPCs run first to the Cornucopia chests inside the arena base; about 35% head straight for an outer structure chest in the natural ring instead. A tribute without a usable weapon does not stop to punch nearby tributes: it keeps running to the chests and keeps looting when hit, until it gets a weapon. Armed tributes fight enemies within 6 blocks while looting. Outer structure chests are also used when base chests have no useful loot left or on armed outer trips, and a chest the tribute cannot reach is skipped for that looting trip.
- **Opening chests:** when a tribute reaches a chest, the chest lid opens with the vanilla Minecraft animation and the vanilla chest open sound plays at the chest. The lid stays open while the tribute takes items, and closes with the vanilla close sound when the tribute leaves, dies, or stops looting. If two tributes use the same chest, it stays open until both are done.
- **Bow aim animation:** before a tribute shoots a bow, it draws the bow for **1 second** (20 ticks) in the vanilla item-use state, so clients show the vanilla bow-and-arrow aim pose with both arms pointing at the target. Then the tribute releases the bow and fires the arrow. The draw is cancelled early if the target is lost, changes, leaves sight, or moves out of bow range. The cooldown starts when the draw starts, so shots still come every 45 ticks (2.25 seconds).
- **Throwing knife animation:** throwing a knife plays a short hand throw for **0.4 seconds** (8 ticks): the arm pulls back, snaps forward, and returns to rest. It plays for the player in first person and third person, and for NPC tributes in third person when they throw a knife. NPCs use this throw motion instead of the normal attack swing when they throw knives.
- **Melee weapon animations:** hitting with a **spear** plays a forward thrust for **0.6 seconds** (12 ticks) and hitting with a **scythe** plays a wide sweep for **0.9 seconds** (18 ticks). Both play for the player in first person and third person and for NPC tributes in third person. The **machete** and vanilla swords and axes keep the normal swing animation.
- NPCs run to the chests, take weapons, armor, food, bandages and arrows, then equip the best gear they find. Swords and axes go into their main hand and are rendered in their hand.
- **Healing takes time:** NPCs no longer eat or heal instantly while fighting. When an NPC uses a potion, golden apple or food, it stands still and does not attack or loot for **1.6 seconds** (32 ticks). A bandage takes **4 seconds** (80 ticks), heals **4 hearts** when it finishes and then gives **Regeneration I for 10 seconds**. The item is used up when the timer finishes. Heals start in a safe spot after retreating, during a duel break after backing off, or while looting when no enemy is near. NPCs still carry up to two bandages.
- NPCs fight each other **and** you with melee attacks, bows and throwing knives. Hits deal damage and knockback.
- **Duel breaks:** when two NPCs trade a lot of damage in a short time (12 damage within 8 seconds), there is a 25% chance that both back off for 3 to 7 seconds. Mutual back-offs are rarer than in earlier versions. During the break they do not attack each other, and they use healing supplies if hurt. The break ends by itself, so they can fight again later. This only happens between NPCs; the player is not part of a duel break.
- **Bloodthirst:** while fighting, a tribute can sometimes become bloodthirsty for 5 to 10 seconds. It rolls every 3.5 seconds with a 12% chance, or 27% when its target is at half health or less. A bloodthirsty tribute says a chat line, ignores duel breaks, does not flee or retreat to heal, switches to melee if it carries a melee weapon, holds its ground with a bow, locks onto its target even past normal range, chases without giving up early, and prefers the weakest enemy. After it ends, there is an 8 second cooldown before the next roll.
- Smart-brain tributes pick a **random personality each match**: some are bold hunters (30%), some are defensive (25%: stay back from the Cornucopia, fight only nearby enemies and retreat to heal sooner), and the rest are team players (45%). Team players sometimes form a short temporary alliance with a nearby tribute (35% chance per check). Allied tributes do not attack each other and help each other in a fight for a while. No tribute is fixed to a personality, so the mix changes between games.
- **Leaving the Cornucopia:** some tributes (45% chance each) choose to grab loot and run away from the arena center before joining the fight, so they are less likely to die in the first rush.
- **Locator flares:** while **5 to 8 NPC tributes** remain, each living tribute shoots a red firework flare straight up into the sky (large red burst, long flight, trail, no sparkle). The first volley launches as soon as the match enters that range, then another volley every **2 minutes**. Flares stop when more than 8 or fewer than 5 tributes remain. The next flare time is saved with the match.
- **Fleeing:** a tribute that is badly hurt (45% health or less) or hurt and outnumbered by two or more nearby enemies has a 35% chance to choose to run away. The flee lasts 3.5 to 7.5 seconds. It does not need a healing item, but the tribute still uses one while running if it can. A tribute that stays and fights rolls again after 1.25 seconds while it is still in danger.
- **Chasing:** when a target is fleeing or running away (an NPC tribute or the player), each nearby tribute has a 55% chance to choose to chase it. A chase keeps the target even past normal target range for 4 to 9 seconds, gives up if the target gets over 80 blocks away, and every 1.25 seconds has a 22% chance to stop early when the target is far or out of sight, as if the chaser lost the target or got tired. After giving up or losing a target that is far or out of sight, the chaser ignores it for 3 seconds before it can target it again. Solo tributes and allied teams each roll on their own.
- **Late-game pressure and hunting:** the AI counts living combatants (living NPC tributes plus a living player in Play mode, taken once per tick from the shared match roster). With **10 or fewer** combatants left, pressure starts to rise and new territory claims stop. With **8 or fewer** combatants left, the AI focuses on finding the next tribute: armed tributes leave looting, target scans run every **0.1 seconds** (2 ticks), and tributes hunt the nearest rival across the whole arena up to the full arena range, ignoring territory limits, outskirt hiding and stealth notice rolls. They drop territory claims and hiding, and travel far distances with short waypoints so long hunts do not fail. Chasing becomes more likely (from 55% up to 90%) and chasers give up less often (from 22% down to 5%). With **6 or fewer** combatants left, no new alliances form and existing alliances end. With **4 or fewer** combatants left, tributes stop fleeing and duel breaks stop. Duel break chance also shrinks with remaining combatants, and bloodthirst chance rises with pressure (up to +25%). The same late-game hunt and anti-looting rules are in both the smart and simple brains.
- **Defensive tributes are not passive:** when the player is the last enemy left (no other NPC tribute is alive), a defensive tribute hunts the player across the whole arena, even far beyond its normal 12 block range. This also applies to other personalities: when the player is the last enemy, tributes search up to 160 blocks so the match can finish.
- Tributes sometimes talk in chat (`<Name> ...`) when they find a weapon, start a fight, get hurt, retreat to heal, start a bloodthirst rush, flee, start or give up a chase, team up, claim an area, start a patrol, search for loot, or die. Death lines are final: tributes do not talk about coming back for a next Games.
- Defeated tributes die with a cannon boom (vanilla explosion sound), drop their items and are removed. Kill messages appear in chat.
- **Victory:** you are the last tribute standing. A victory title and chat message appear. After the last tribute's death cannon has played, a short victory jingle plays (the challenge-complete jingle plus an 8-note bell and chime melody) and 12 colorful firework rockets launch above your head over about 4.5 seconds. The show stops if a new match starts or `/hungergames stop` is used.
- **Defeat:** you die. A defeat title and chat message appear.
- The Horn is not consumed. You cannot start a second match while one is active.

### Commands

- `/hungergames start` – skips the menu and starts a match at your feet with the default settings (Medium arena, 10 second countdown, 23 tributes, 12 chests).
- `/hungergames stop` – ends the running match and removes surviving tributes. In Spectator mode this also returns you to normal. Use this if you need to recover from a stuck match or leave a spectator match early.

## What was checked

The project was built with `./gradlew build`, and a dedicated Fabric 1.21.1 server was run with the mod and a protocol test client that joined as a real player. That test showed:

- The arena builds and 23 tributes spawn (one per platform, 24 platforms total).
- The title countdown arrives at the client for 10 → 9 → ... → 1 → 0, with subtitles and action-bar lines ("The Games begin in N...", "GO! Loot the Cornucopia and fight!", "Alive: 24 | Tributes left: 23").
- At zero, all 23 tributes move from `COUNTDOWN` to `LOOTING`, take items from chests (about 170 loot events in a test match), equip gear and switch to `FIGHTING`.
- Tributes attack each other and the player (melee hits of about 4.5 damage were logged, plus bow attacks), knockback works, and tributes die with killer attribution. A test match produced 168–170 attacks and 23/21 eliminations with no runtime errors.
- Both end states work: victory (all tributes dead while the player lives) shows "VICTORY! You are the last tribute standing!", and defeat (player killed) shows "DEFEATED". The match resets afterwards.

The custom start path (the same packet the setup menu sends) was also tested on a dedicated server with a protocol client: it sent radius 18, countdown 5, 3 tributes and 6 chests. The server replied "The arena is ready! 3 tributes stand against you...", sent titles 5 → 4 → 3 → 2 → 1 → 0, showed "Alive: 4 | Tributes left: 3" and ran the match with 3 tributes and 6 chests. The arena was built around the player's join position, not a clicked block.

After the shared-action refactor, the new smart brain features and the wider platform ring, `./gradlew test` passed all 5 unit tests (bow back-away, retreat to heal, lava/fire trap avoidance, personality spread, platform spacing and distance from chests). After adding biome themes and random arena styles, `./gradlew test` passed all 8 unit tests, including snow/desert/badlands/savanna/taiga/jungle biome mapping and the random style selection. After the larger presets, natural ring, wildlife and dome, `./gradlew test` passed all 11 unit tests, including preset sizes, platform spacing on every preset, the closed dome above and underground, and wildlife lists. A dedicated-server run with the protocol client built the new arena, added the dome and wildlife, and ran the match with no errors. The server log showed tribute chat lines such as `<Astra> This Bow will do.` and `<Bram> Truce, Cinder? Only for a bit.` The death cannon sound, the dome look and the rendered weapon in hand could not be observed without a client.

For singleplayer-style persistence, a Large arena match was saved with `save-all flush` and stopped, then the same world was started again. The save wrote `hungergames_session.dat` and `hungergames_dome.dat` with no errors, and after the restart the active match resumed: the player rejoined, the action bar still showed "Alive: 4 | Tributes left: 3", and tributes kept fighting and chatting. This test also found and fixed a save bug: tribute arrows were created with an empty pickup stack, which made the game fail with "Cannot encode empty ItemStack" when saving entities. Arrows now use a normal arrow pickup stack.

After adding the timed healing and Bandage item, `./gradlew test` passed all 21 unit tests and `./gradlew build` passed, including tests for the 4-second use time, 3-heart heal, bandage supply loot entry, timed healing use times and heal priority.

After adding the custom weapons, duel breaks and defensive last-enemy behavior, `./gradlew test` passed all 15 unit tests and `./gradlew build` passed. Dedicated-server tests with the protocol client showed:

- Custom items register and work: `give Tester hungergames:throwing_knife 4` worked, and the player threw two knives (the stack went from 4 to 2). Machete, spear and scythe also registered as `give` items.
- Chest loot contains the new weapons: tributes said lines such as `<Astra> A Throwing Knife! Now we're talking.`, `<Ivo> Found a Spear!` and `<Astra> This Stone Axe will do.`
- In a 12-tribute match, several pairs of NPCs took duel breaks at the same time (paired lines such as `Kestrel: Time out! I need to patch up.` and `Juniper: Time out! I need to patch up.`), then the match continued with no runtime errors. `save-all flush` and `stop` completed with no errors.
- With one defensive tribute (skin 1) and the player moved 24 blocks from the arena center on the opposite side (far outside the normal 12 block defensive range), the tribute crossed the arena and killed the player: the client received `DEFEATED` and "You fell in the arena. 1 tribute survived." In an earlier run without the teleport, the same defensive tribute looted a chest and killed the player while the player stood near its platform.

After the AI refresh (less loot per chest, structures moved to the natural ring outside the main arena, bigger presets, loot search for weaponless tributes, close-range engagement and final death lines), `./gradlew test build` passed all 28 unit tests and built `hungergames-1.4.1.jar`. Dedicated-server tests with the protocol client on the new Medium (radius 66) and Large (radius 86) presets ran with no server exceptions. Saved match data showed the new structure ring: on Medium, 4 Cornucopia chests inside the base and 18 structure chests outside it at 76.5–101.6 blocks (base 66, dome 106.5); on Large, 8 Cornucopia chests inside and 18 structure chests outside at 90.2–129.3 blocks (base 86, dome 138.5). The server log showed the new loot-search lines (`<Moss> I need a weapon.`, `<Nyx> There has to be something left.`), the new duel-break and death lines (`<Ivo> So this is how it ends...`, `<Sable> No... not like this.`), and no "next Games" death line.

After adding the victory celebration, `./gradlew test build` passed all 31 unit tests and built `hungergames-1.4.1.jar`. A dedicated-server test with a protocol client started a Small match with one tribute, then killed the tribute so the player won while connected. The sound packets arrived in this order: the death cannon (`generic.explode`, volume 4, pitch 0.75), then the victory jingle (challenge-complete jingle plus the bell and chime melody notes at pitches 0.79 to 2.0) and firework launches. The server reported active firework rocket entities above the winner while the show ran (3 at the first check, 2 at the next, none after the show ended), and the server log had no errors. The real client rendering and audio of the jingle and fireworks were not viewed or heard.

After restoring tribute running, `./gradlew test build` passed all 31 unit tests and built `hungergames-1.4.1.jar`. Dedicated-server tests with a protocol client read a tribute's position together with the server game time. In the looting run the tribute moved steadily at about **5.5 blocks/s** (about 0.27 blocks per tick; a sprinting player moves at about 5.6 blocks/s). The server log had no errors. The sprinting animation and how the movement looks in the game were not viewed.

After the looting fix (unarmed tributes keep looting, Cornucopia chests come first, unreachable chests are skipped), `./gradlew test build` passed all 31 unit tests. A dedicated-server test with a protocol client ran two Medium matches in a row with 23 tributes; the test stopped the first match after about 11 seconds and then started the second. In both matches, 5 seconds after zero all 23 tributes were still looting; after 8 seconds, 21 tributes in the first match and 22 in the second held a weapon in the main hand (read from the entity item data), with 1 still looting in each. By 13.5 seconds in the second match, 4 tributes had died in fights. The server log showed weapon pickup chat lines in both matches and no errors. The client rendering of the fights was not viewed.

After the weapon animation fix, `./gradlew test build` passed all 31 unit tests and built `hungergames-1.4.1.jar`. The cause of the missing swing was that `TributeEntity` extends `PathfinderMob`, while vanilla calls `updateSwingTime()` only in `Monster`, `Player` and other subclasses. `TributeEntity.aiStep()` now calls `updateSwingTime()` too. A bytecode check of the built class confirmed that call. `TributeRenderer` now sets vanilla player arm poses for held items. The swing and sword animation were not viewed in a game window because this environment is headless.

After adding lake routing, the rare bloodbath hide and the spear/scythe animations, `./gradlew test build` passed all 61 unit tests and built the mod. A dedicated-server protocol test on a Small lake arena with 12 tributes and resistance (so nobody died) logged the route choices: 9 chose spokes and 3 swam directly, matching the 88% spoke preference. From the starting pillars, 10 tributes were on the spokes or island 18 seconds after zero, and all 12 had crossed the water by about 25 seconds; positions confirmed tributes walking on the spokes and the island. A separate run with the hide roll temporarily forced to 100% (then restored to 12%) showed tributes running deep to anchors about 115–128 blocks from the center, arriving, and returning to loot after the bloodbath was calm. The server log had no mod errors. The spear/scythe animation poses and the look of swimming and spoke walking were not viewed in a game window because this environment is headless.

After adding chest opening, `./gradlew test build` passed all 31 unit tests and built `hungergames-1.4.1.jar`. A dedicated-server test with a protocol client ran a Small match with 4 tributes and 6 chests. The client received 29 chest lid open events (event 1, count 1; some were periodic re-syncs for chests that stayed open) and 6 lid close events (event 1, count 0) for 5 chest positions. It also received the chest open and close sound packets at the chest nearest the player (category blocks, volume 0.5, pitch 0.9 to 1.0). The server log had no errors. The real client lid animation and audio were not viewed or heard because this environment is headless.

After adding the bow draw, `./gradlew test build` passed all 32 unit tests and built `hungergames-1.4.1.jar`. A dedicated-server test with a protocol client ran a Small match with one tribute, gave it a bow and arrows, and kept the target alive. For each shot, the client received the tribute's vanilla using-item metadata flag (main hand, flags 1) for about **1.00 seconds** (measured 0.94 to 1.01 s across 13 draws), then the flag cleared as the arrow spawned at the same moment. Shots came about every 45 ticks (2.25 seconds). The server log had no errors. A bytecode check confirmed that the client sets the use-item state and remaining use ticks from that synced flag, and `TributeRenderer` returns the vanilla `BOW_AND_ARROW` arm pose for a bow in use. The real client bow aim pose was not viewed because this environment is headless.

After adding the throwing knife animation, `./gradlew test build` passed all 33 unit tests and built `hungergames-1.4.1.jar`. A dedicated-server test with a protocol client gave the player a throwing knife and used it; the client received the `hungergames:throw_knife_anim` packet for the player's entity id on the main hand at once. In a Small match with one tribute, the tribute was given throwing knives and kept 8 blocks from the player. The client received the tribute's synced throw animation age changing from 0 through 7 and then back to -1, one value per tick (about 0.40 seconds) for the throw. The server log had no errors. The built jar contains the client mixin target names already remapped to the game's intermediate names, and a check against the game classes confirmed both target methods exist. The real first-person and third-person hand motion was not viewed because this environment is headless.

After adding spectator / game maker mode, `./gradlew test build` passed all 36 unit tests and built `hungergames-1.4.1.jar`. A dedicated-server test with a protocol client confirmed:

- The 6-field start payload with spectator on (radius 30, countdown 4, 2 tributes, 4 chests, structures off) produced the spectator start message. RCON showed the player's game mode changing from survival (0) to spectator (3) and the position moving from `[105.5, 144.0, -24.5]` to `[105.5, 163.0, -24.5]` (20 blocks above the floor center, 7 blocks above the Cornucopia horn tip).
- The player was not frozen during the countdown: a teleport during the countdown stayed in place. Countdown titles 4 to 1 and the "Watch the Games play out!" / "GO!" titles arrived at the client.
- The two tributes fought each other with no player in the match. When one remained, the client received **GAMES OVER**, "Bram wins the Hunger Games!" and "The Games are over! Bram won. You are back in survival mode." RCON confirmed the player was back in survival (gameType 0) at the empty platform `[125.5, 145.0, -24.5]`, and `/hungergames stop` then reported no running Games.
- A second spectator match started from creative mode ended with `/hungergames stop`: the client received **GAMES OVER** and "The Hunger Games were stopped. You are back in creative mode.", and RCON showed creative (gameType 1) at the platform. A second `/hungergames stop` reported no running Games. The server log had no runtime errors.

After adding hollow Cornucopias, leaner chest loot, small traps, the stronger bandage and endgame flares, `./gradlew test build` passed all 44 unit tests and built `hungergames-1.4.1.jar`. Dedicated-server tests with a protocol client confirmed:

- **Hollow Cornucopia:** on a Small arena (radius 40, structures off), the horn was hollow on the first attempt. The 3-wide entrance was air and all 4 inner chest positions held chests. One inner chest had 9 stacks (sample: throwing knife, cooked porkchop, golden chestplate, scythe, spear, bow, spear, leather boots, potion); a nearby outer chest had 5 stacks (sample: bread, bandage, throwing knife, machete, chainmail helmet). Unit tests check the outer and inner roll counts and the weapon-heavy inner table.
- **Traps:** a saved Small arena with structures on had 2 traps in the outer band: a TNT block under a stone pressure plate at radius 59.7 and a 3x3 water pit with a stone brick rim at radius 62.4 from the center (Small trap band 54 to 71.5, dome radius 80.5). Live block checks matched the saved blocks, and a pig falling onto the pressure plate ignited the TNT: a primed TNT entity appeared and the TNT block became air. A saved Medium arena built on natural land had 3 traps, one of each type: TNT at radius 93.1, a lava pit at 87.7 and a water pit at 95.3 (Medium trap band 77.5 to 97.5), all more than 150 blocks apart. Lava pits were confirmed in the saved world scan, not stepped in. The server log had no runtime errors.
- **Bandage:** the player took 10 damage, used a bandage for 4 seconds, and finished at 20.0 health with `minecraft:regeneration` (duration 194 ticks left, amplifier 0); the bandage was consumed. Unit tests check the 4-heart immediate heal (8.0 health) and the 10-second (200-tick) Regeneration I constants; the NPC bandage code uses the same constants.
- **Endgame flares:** in a 2-tribute spectator match, 2 firework rockets spawned when the hunt began. Their NBT had red color and fade `16711680` (0xFF0000), flight duration 3, `large_ball` shape and trail; motion Y was 1.0 and the tracked rocket rose from y=142.5 to 150.62 in 0.35 s. Unit tests check the flare range (2 to 4), the 2-minute interval, the red flare item and the saved next-flare tick.

After adding the random flat center styles and doubling the dome bounds, `./gradlew test build` passed all 49 unit tests and built `hungergames-1.4.1.jar`. Dedicated-server tests with a protocol client confirmed:

- **All three center styles appeared** on new Small (radius 50) builds: classic with the chest ring, lake with water in the gaps between spokes, and sculpture garden with a sea lantern pedestal, a white concrete center spire, grass in the flower ring, an allium flower and a chest near the sculpture.
- **Lake arena:** all **12 of 12 spokes** were solid land and all **12 of 12 gaps between them** were water. Both starting platforms for a 1-tribute match were solid blocks above the water, had solid support pillars below them, and had open water next to them. The central island, Cornucopia chest ring and water depth (2 blocks checked) were present.
- **Dome bounds:** cyan dome glass was found at radius 228 on Small (457 wide), 300 on Medium (601 wide) and 392 on Large (785 wide). The flat base stayed radius 50/66/86. The unit test for the faster dome shell builder matches the old brute-force shell check on several radii, heights and depths.
- **Build time on the 2 GB test server:** when the chunks already existed, a Small build took about 0.4 to 1.1 s. Building into new chunks took longer: the first Small build froze the server for about 17 s, Medium took about 6.7 s, and Large took about 45 s. The protocol bot timed out at 30 s during the Large build, but the server finished the build; the Large game was active and stopped cleanly, and the dome glass was verified after force-loading the chunk. The server log had no runtime errors, only `Can't keep up!` warnings during these builds.

After adding full-arena roaming, the tree belt and area-spread outer structures, `./gradlew test build` passed all 53 unit tests and built `hungergames-1.4.1.jar`. A dedicated-server run with a protocol client started a Small match (flat base radius 50, 12 NPC tributes, structures on, spectator) and read the tribute positions with RCON:

- **Tributes left the center:** at 16 s after the start, 4 of 11 living tributes were outside the flat base; at 45 s, 8 of 10 living tributes were outside the flat base, up to **106 blocks** from the center. At 35 s, 7 of the 8 compass sectors had at least one tribute. The observation ended after 60 s, so a full walk to the 216-block roam edge was not measured.
- **No server errors:** the server log had no runtime errors. It had only the usual data-fixer lines and `Can't keep up!` warnings during arena builds. The second build in the same area took about 3 seconds.

After adding the stone circle, hedge maze and bonfire camp center styles, `./gradlew test build` passed all 56 unit tests and built `hungergames-1.4.1.jar`. Dedicated-server runs with a protocol client built Small arenas in a loop with structures off and scanned the center blocks with RCON:

- **Stone circle:** the monolith was present at the center with a light block on top (`sea_lantern` in the test biome), and the chest ring was present.
- **Hedge maze:** leaf walls were found around all four diagonal check points, the east cardinal gate was open, and the chest ring was present.
- **Bonfire camp:** lit `campfire` blocks were at the center plinth and the chest ring was present.
- The server log had no runtime errors (only the usual data-fixer lines and a Gradle build-failed line caused by stopping the test server). The built-in test area used one biome; the other biome palettes and their look were not viewed.

After adding the outskirt patrol, `./gradlew test build` passed all 57 unit tests and built `hungergames-1.4.1.jar`. Dedicated-server checks on a Small arena with a protocol client and RCON showed some tributes rolling the outskirt trip after looting, running toward anchors 94 to 147 blocks from the center, and one chosen tribute arriving within 4 blocks of its anchor about 119 blocks from the center in 11 seconds. In one 12-tribute check, 5 living tributes were at 111 to 118 blocks from the center at 60 seconds and several were still there at 80 seconds. In other checks, chosen tributes were often stopped at the dense tree belt near the flat base (about 50 blocks from the center) at the 75-second check, and no complete local patrol loop was seen before combat ended the trip or the observation ended. The full patrol path and the effect on match length were not confirmed in a client.

After lowering the duel-break chance and adding bloodthirst, `./gradlew test build` passed all 62 unit tests and built `hungergames-1.4.2.jar`. Unit tests cover the rarer duel break chance, the bloodthirst roll rule (including the higher chance against a badly hurt target), and the bloodthirst durations and cooldown. This change was not played in a Minecraft client or on a dedicated server, so the in-game running, chasing and backing-off behaviour was not observed.

After changing the throwing knife throw to an overhand motion, `./gradlew test build` passed all 62 unit tests and built `hungergames-1.4.3.jar`. The new hand motion was not viewed in a Minecraft client because this environment is headless; only the build and client code compilation were checked.

After unifying the tribute outfits and adding varied skin tones and hair styles, `./gradlew test build` passed all 62 unit tests and built `hungergames-1.4.4.jar`. I looked at flat 2D preview sheets of the 23 generated skins (front and back) to check the outfit colors, shirt colors, skin tones and hair. The skins were not viewed on the 3D tribute model in a Minecraft client because this environment is headless.

After optimizing the AI and arena generation, adding the three center styles, adding the rare volcano and ghost town structures and lowering diamond gear rates, `./gradlew test build` passed all 66 unit tests and built `hungergames-1.4.5.jar`. The new unit tests check the amphitheater, crystal geode and mushroom grove sizes and clearances, the rare structure rates and large-structure spacing, and the low diamond sword and diamond armor chances. The new arena styles, structures, lava containment and quicker AI reactions were **not** viewed or timed in a running game; this environment is headless, so only the build and unit tests were checked.

After adding the spectator tribute UI and moving the red locator flares to 5 to 8 tributes remaining, `./gradlew test build` passed all 66 unit tests and built `hungergames-1.4.6.jar`. The updated flare unit test checks that flares run only with 5, 6, 7 or 8 tributes left and not with 4 or fewer or 9 or more. The spectator list, camera switching, HUD strip and key bindings were **not** viewed or tried in a running Minecraft client; only the build and unit tests were checked.

After adding late-game pressure and hunting, `./gradlew test build` passed all 66 unit tests and built `hungergames-1.4.7.jar`. The existing smart brain tests now also check the late-game pressure scale, hunting range start, faster scan interval, lower flee/team/chase give-up chances, zero fleeing and duel breaks at 4 or fewer combatants, smaller duel break chance and higher bloodthirst chance in the late game. The new hunting behavior, timings and fight outcomes were **not** run or viewed in a real Minecraft client; only the build and unit tests were checked.

After fixing structure placement and adding the patterned center-ring decor, `./gradlew test build` passed all 66 unit tests and built `hungergames-1.4.8.jar`. The existing arena tests now also check the structure site height-spread limits and filled foundation depth, the biome and center-style feature lists (cacti and dry ruins in desert and badlands, bushes/flowers/ruins in temperate, and pedestals, stones, hedges, camp logs, ruins, crystals and mushrooms for the matching styles), and the ring slot count. The actual structure pads, floating check, natural look, cacti, bushes, flowers and ruin layouts were **not** viewed in a real Minecraft client; only the build and unit tests were checked.

After shifting the preset sizes and dome down one small step, `./gradlew test build` passed all 66 unit tests and built `hungergames-1.4.9.jar`. The arena test now checks the new preset bases (radius 42, 54 and 70; widths 85, 109 and 141), the new dome widths (351, 451 and 583), that each preset is smaller than the old huge size while still big, and that the existing platform spacing, forest ring, structure ring and flat-area share still fit. The new sizes and how the arenas look in a real game were **not** viewed in a real Minecraft client; only the build and unit tests were checked.

**Not checked in a real Minecraft client:** this environment is headless, so I could not look at the game window or run a real singleplayer client. The setup menu layout, buttons, mouse clicks, text fit, visual look of the arena, Cornucopia, dome, wildlife, tribute skins, the new weapon textures and models, the thrown knife rendering, the throwing knife hand animation, held items, bow aim animation, chest lid animation, title layout, sounds, normal mouse/keyboard controls in survival, the spectator camera view, the spectator Mode row in the setup menu, the new spectator tribute list layout, click targets, text fit, HUD strip and key bindings, the hollow Cornucopia entrance and interior, the inner chests, the TNT/lava/water trap visuals, the red endgame flares, the look of the lake and its 12 spokes, the platforms on pillars over the water, the flower beds, pedestals and white sculpture, the resized dome, the tree belt and scattered outskirts trees, the new stone circle, hedge maze and bonfire camp looks, the new amphitheater, crystal geode and mushroom grove looks, the volcano lava pour and pool, the ghost town ruins, campfire smoke and lights, the new AI reaction timings, the late-game hunting and team/flee pressure behavior, the look of the structure pads and their foundations on slopes, the look and placement of the center-ring cacti, bushes, flowers, ruins and style features, the new preset sizes and dome scale, and the tributes' actual walking routes over hills, water and trees are therefore **unverified**. The protocol test and save/restart test confirmed the packets, save data and game logic, not the client rendering or the integrated-server menu click path.

## Known limits

- Minecraft **1.21.1 only**.
- **Overworld only**; the arena is built around the block under your feet. The flat base replaces blocks inside its radius; the natural ring beyond the base keeps the original terrain, but a one-block-thick glass dome replaces blocks along its shell path, including underground.
- Build the arena in an **open area** and back up important worlds: the build clears the chosen base radius (up to 70 blocks for a Large arena) up to 26 blocks high, lays a 10-block-deep foundation, and replaces the ground with arena flooring. The dome reaches out to radius 291.5 on Large and down 28 blocks below the floor. A Large arena takes a moment to build because much land and dome shell are placed.
- Random structures are placed in the natural ring, so on very steep or watery terrain some placements fail and you get fewer than the target count. Sites that pass the check get a filled foundation under the pad, so they do not float. They do not use the flat base.
- Arena builds run on the server thread with no progress bar. With the resized presets (domes 351, 451 and 583 blocks wide), the first build in a new area can still freeze the game for a while while chunks generate; later builds in the same area are much faster. Build times for the new sizes were not measured.
- The flat center style is chosen at build time and saved with the dome data (`hungergames_dome.dat`), so the center style and lake routing survive a world reload. A new match builds a new center style.
- The biome theme only changes the blocks of the flat base; it does not check the biome after the build, and snow or sand does not spread outside the base.
- Dome protection cancels player block breaking for non-creative players during a match, and after the match it only allows diamond or netherite pickaxes. It does not add extra protection against explosions or other mods (dome blocks are still glass blocks with glass hardness and blast resistance).
- The dome and the arena stay in the world after a match; the dome blocks can be broken again with a diamond or netherite pickaxe, or in creative mode.
- Territory claims, patrol changes and NPC sneaking are temporary and are not saved to the world; a reload resets them.
- The setup menu values reset to the defaults in `GamesConfig` when you restart the game. 23 is the tribute maximum because there are 23 names and skins.
- One active match per server/world at a time.
- The default AI is the smart brain (`smart`). It uses vanilla pathfinding and simple block checks; it can still fail to reach chests or targets in unusual terrain.
- The cannon sound on death uses the vanilla explosion sound, because the mod has no custom sound file.
- Temporary alliances last at most about 16 seconds (`ALLIANCE_MAX_TICKS`) and are not saved to the world; a reload ends them.
- Duel breaks last 3 to 7 seconds and are also not saved; a reload ends them. A break only pauses fighting between the two NPCs in that duel; they may still be attacked by other tributes.
- Custom weapon recipes use iron ingots and sticks. Throwing knives are consumed when thrown unless the player is in creative mode; NPC knives come from chest loot and are used up when thrown.
- Entity messages are in English.
- The log line `No data fixer registered for hungergames:tribute` on world load is harmless.

## Extending the mod

The code is split so features can be added without rewriting the match controller.

### One place for settings

`src/main/java/dev/hungergames/config/GamesConfig.java` holds all tunables:

- tribute count, platform count, countdown seconds,
- arena base radius, platform ring radius and size, minimum platform spacing, plaza radius, tree count, clear height, foundation depth,
- dome radius, minimum natural ring width, dome underground depth, dome band interval, dome protection switch, wildlife count and spawn attempts,
- arena biome theme switch `ARENA_BIOME_THEME_ENABLED`, platform style chance `PLATFORM_STYLE_VARIANT_CHANCE`, Cornucopia style chance `CORNUCOPIA_STYLE_VARIANT_CHANCE`, hollow Cornucopia chance `CORNUCOPIA_HOLLOW_CHANCE` (0.5),
- lake routing: `LAKE_SPOKE_ROUTE_CHANCE` (0.88), bloodbath hide: `BLOODBATH_HIDE_CHANCE` (0.12), `BLOODBATH_HIDE_MIN_TICKS` (140), `BLOODBATH_HIDE_MAX_TICKS` (600), `BLOODBATH_QUIET_TICKS` (80), `BLOODBATH_RETURN_ACTIVE_COUNT` (4), `BLOODBATH_COUNT_CHECK_TICKS` (20), `BLOODBATH_PROGRESS_CHECK_TICKS` (40), `BLOODBATH_MAX_STUCK_CHECKS` (5), `BLOODBATH_WAYPOINT_STEP` (8), `BLOODBATH_REPATH_TICKS` (10), `BLOODBATH_ARRIVE_DISTANCE` (4),
- random flat center styles: `CENTER_STYLE_CLASSIC_WEIGHT` (28), `CENTER_STYLE_LAKE_WEIGHT` (18), `CENTER_STYLE_SCULPTURE_WEIGHT` (15), `CENTER_STYLE_STONE_CIRCLE_WEIGHT` (13), `CENTER_STYLE_HEDGE_MAZE_WEIGHT` (13), `CENTER_STYLE_BONFIRE_WEIGHT` (13), lake shape `LAKE_SPOKE_COUNT` (12), `LAKE_SPOKE_HALF_WIDTH` (1.6), `LAKE_SHORE_MARGIN` (8), `LAKE_BEACH_WIDTH` (3), `LAKE_DEPTH` (3), sculpture pedestal count `SCULPTURE_PEDESTAL_COUNT` (12),
- stone circle: `STONE_CIRCLE_STONES` (12), `STONE_CIRCLE_DAIS_RADIUS` (4),
- hedge maze: `MAZE_RING_COUNT` (3), `MAZE_INNER_CLEAR_RADIUS` (9.5), `MAZE_OUTER_EXTRA` (6), `MAZE_PLATFORM_GAP` (4), `MAZE_GATE_HALF_WIDTH` (2.2), `MAZE_WALL_HALF_THICKNESS` (0.55),
- bonfire camp: `BONFIRE_BENCH_COUNT` (8), `BONFIRE_BENCH_RADIUS_MIN` (10.5), `BONFIRE_PLINTH_RADIUS` (3),
- chest count and loot rolls: outer chests `WEAPON_ROLLS_PER_CHEST` 2, `ARMOR_ROLLS_PER_CHEST` 1, `SUPPLY_ROLLS_PER_CHEST` 2; inner chests `INNER_WEAPON_ROLLS_PER_CHEST` 5, `INNER_ARMOR_ROLLS_PER_CHEST` 2, `INNER_SUPPLY_ROLLS_PER_CHEST` 2, custom weapon loot weights (`WEAPON_LOOT`, `INNER_WEAPON_LOOT`),
- random structures and traps: `STRUCTURE_TARGET_AT_SCALE_ONE`, `STRUCTURE_MAX_COUNT`, `STRUCTURE_OUTER_MARGIN`, `STRUCTURE_DOME_GAP`, `STRUCTURE_SPACING`, `STRUCTURE_MAX_SITE_SLOPE` (4), `STRUCTURE_RARE_MAX_SITE_SLOPE` (5), `STRUCTURE_FOUNDATION_DEPTH` (10), `STRUCTURE_CHEST_CHANCE`, `STRUCTURE_SECOND_CHEST_CHANCE`, `TRAP_MIN_COUNT` (2), `TRAP_MAX_COUNT` (3), `TRAP_TARGET_AT_SCALE_ONE` (1.5), `TRAP_DOME_GAP` (9), `TRAP_EDGE_WIDTH` (20), `TRAP_STRUCTURE_SPACING` (12), `TRAP_SPACING` (16),
- center-ring decor: `CENTER_DECOR_TREE_SHARE` (0.30), `CENTER_DECOR_SLOT_SPACING` (4.6), `CENTER_DECOR_SLOT_STEP` (3), `CENTER_DECOR_RADIAL_WAVE` (0.6), `CENTER_DECOR_RING_INSET` (1.2),
- locator flares: `FLARE_MIN_TRIBUTES` (5), `FLARE_MAX_TRIBUTES` (8), `FLARE_INTERVAL_TICKS` (2400 = 2 minutes), `FLARE_FLIGHT_DURATION` (3), `FLARE_COLOR` (0xFF0000),
- tribute movement speed and path speeds (`TRIBUTE_MOVEMENT_SPEED` 0.25, `TRIBUTE_WALK_SPEED` 0.9 for patrol walking, `TRIBUTE_RUN_SPEED` 1.1 for normal running at player sprint speed), health, attack damage, target range, melee reach, bow range/cooldown/damage/draw time (`BOW_DRAW_TICKS` 20 = 1 second),
- sneaking: `SNEAK_DETECTION_RANGE_FACTOR`, `SNEAK_ALONE_RANGE_FACTOR`, `SNEAK_ALWAYS_NOTICE_DISTANCE`, `SNEAK_CLOSE_DISTANCE`, `SNEAK_CLOSE_NOTICE_CHANCE`, `SNEAK_NOTICE_CHANCE`, `SNEAK_ALONE_NOTICE_CHANCE`, `SNEAK_ESCAPED_NOTICE_CHANCE`, `SNEAK_LONE_RANGE`, `SNEAK_AFTER_FLEE_MIN_TICKS`, `SNEAK_AFTER_FLEE_MAX_TICKS`, `SNEAK_SPEED_FACTOR`,
- full-arena roam: `ROAM_DOME_MARGIN` (12), `ROAM_EDGE_GAP` (6), `ROAM_WAYPOINT_STEP` (24), `TRIBUTE_FOLLOW_RANGE` (128), `ROAM_TRIP_BLOCKS_PER_SECOND`, `TERRITORY_TRAVEL_TICKS_CAP` (1200),
- exploring: `EXPLORE_CHANCE` (0.45), `EXPLORE_DECISION_INTERVAL_TICKS` (80), `EXPLORE_MIN_RADIUS_SHARE` (0.25), `EXPLORE_MIN_TICKS` (160), `EXPLORE_MAX_TICKS` (900), `EXPLORE_BLOCKS_PER_SECOND`, `EXPLORE_TIME_FACTOR`, `EXPLORE_SPEED`,
- outer loot trips: `LOOT_OUTER_SEARCH_CHANCE` (0.35), `LOOT_OUTER_START_CHANCE` (0.35), `LOOT_PHASE_TIMEOUT_TICKS` (1000),
- outskirts patrol after looting: `OUTSKIRT_CHANCE` (0.35), `OUTSKIRT_MIN_LOOT_ACTIONS` (1), `OUTSKIRT_ANCHOR_MIN_SHARE` (0.50), `OUTSKIRT_ANCHOR_MAX_SHARE` (0.72), `OUTSKIRT_ARRIVE_DISTANCE` (4), `OUTSKIRT_PATROL_RADIUS_MIN` (4), `OUTSKIRT_PATROL_RADIUS_MAX` (12), `OUTSKIRT_PATROL_TIMEOUT_TICKS` (120), `OUTSKIRT_PROGRESS_CHECK_TICKS` (40), `OUTSKIRT_MAX_STUCK_CHECKS` (5), `OUTSKIRT_ENGAGE_RANGE` (10), `OUTSKIRT_WAYPOINT_STEP` (8), `OUTSKIRT_REPATH_TICKS` (10),
- patrolling: `PATROL_MAX_REMAINING_TRIBUTES`, `PATROL_CHANCE`, `PATROL_DECISION_INTERVAL_TICKS`, `PATROL_MIN_TICKS`, `PATROL_MAX_TICKS`, `PATROL_SNEAK_CHANCE`, `PATROL_MIN_RADIUS`, `PATROL_SPEED`,
- territory control: `TERRITORY_DECISION_INTERVAL_TICKS`, `TERRITORY_CHANCE`, `TERRITORY_MIN_TICKS`, `TERRITORY_MAX_TICKS`, `TERRITORY_CORNUCOPIA_CHANCE`, `TERRITORY_MIN_RADIUS_SHARE`, `TERRITORY_CORNUCOPIA_RADIUS`, `TERRITORY_AREA_RADIUS`, `TERRITORY_ENGAGE_MARGIN`, `TERRITORY_ALLY_SHARE_CHANCE`, `TERRITORY_ALLY_RANGE`,
- nature around the base: `TREE_LINE_WIDTH` (10), `TREE_LINE_SPACING` (4.2), `TREE_LINE_CHANCE` (0.82), `OUTSKIRT_TREE_SPACING` (19), `OUTSKIRT_TREE_CHANCE` (0.30), `TREE_DOME_GAP` (10), `WILDLIFE_MAX_COUNT`, `WILDLIFE_MAX_CAP` (44), `STRUCTURE_TARGET_AT_SCALE_ONE` (8), `STRUCTURE_MAX_COUNT` (28), `STRUCTURE_VOLCANO_CHANCE` (0.08), `STRUCTURE_GHOST_TOWN_CHANCE` (0.16),
- weapon damage, cooldown and reach tables, duel break settings (`DUEL_BREAK_DAMAGE_THRESHOLD`, `DUEL_MEMORY_TICKS`, `DUEL_BREAK_CHANCE`, `DUEL_BREAK_MIN_TICKS`, `DUEL_BREAK_MAX_TICKS`, `DUEL_BACK_OFF_DISTANCE`), bloodthirst settings (`BLOODTHIRSTY_CHANCE`, `BLOODTHIRSTY_WOUNDED_BONUS`, `BLOODTHIRSTY_WOUNDED_HEALTH_FRACTION`, `BLOODTHIRSTY_DECISION_INTERVAL_TICKS`, `BLOODTHIRSTY_MIN_TICKS`, `BLOODTHIRSTY_MAX_TICKS`, `BLOODTHIRSTY_COOLDOWN_TICKS`), last-enemy hunt range `LAST_ENEMY_RANGE`, healing values, countdown/end messages,
- custom weapon numbers (damage, cooldown, durability, reach, throwing knife damage/speed/stack size/NPC range/goal, throw animation 8 ticks, spear thrust 12 ticks, scythe sweep 18 ticks) live in `config/WeaponConfig.java`; `ModItems.register()` sends the melee numbers to `GamesConfig`.
- loot entry lists and weights, tribute names and name-tag colors,
- `TRIBUTE_BRAIN_ID` (which AI brain new tributes use; `SMART_TRIBUTE_BRAIN_ID` by default, `BASIC_TRIBUTE_BRAIN_ID` for the simple brain),
- smart AI ranges: `BOW_KITE_MIN_RANGE`, `BOW_KITE_MAX_RANGE`, `RETREAT_DISTANCE`, `RETREAT_MAX_TICKS`, `TRAP_SIDESTEP_TICKS`, `TRAP_ESCAPE_DISTANCE`, `LOOT_THREAT_RANGE`, `NEAR_ENEMY_RANGE`, `LOOT_SEARCH_INTERVAL_TICKS`, `LOOT_SEARCH_UNARMED_DELAY_TICKS`,
- smart AI personalities and alliances: `PERSONALITY_BOLD_CHANCE`, `PERSONALITY_DEFENSIVE_CHANCE`, `DEFENSIVE_HEAL_THRESHOLD_BONUS`, `DEFENSIVE_TARGET_RANGE`, `DEFENSIVE_STAY_BACK_RADIUS`, `DEFENSIVE_STAY_BACK_STEP`, `ALLIANCE_MIN_TICKS`, `ALLIANCE_MAX_TICKS`, `ALLIANCE_SEARCH_RANGE`, `ALLIANCE_SCAN_INTERVAL_TICKS`, `ALLIANCE_CHANCE`,
- Cornucopia avoidance, fleeing and chasing: `CORN_VACATE_CHANCE`, `CORN_VACATE_RADIUS`, `CORN_VACATE_STEP`, `CORN_VACATE_MAX_TICKS`, `FLEE_HEALTH_FRACTION`, `FLEE_OUTNUMBERED_HEALTH_FRACTION`, `FLEE_OUTNUMBERED_MIN_ENEMIES`, `FLEE_OUTNUMBERED_RANGE`, `FLEE_CHANCE`, `FLEE_DECISION_INTERVAL_TICKS`, `FLEE_COOLDOWN_TICKS`, `FLEE_MIN_TICKS`, `FLEE_MAX_TICKS`, `FLEE_DISTANCE`, `FLEE_REPATH_TICKS`, `CHASE_CHANCE`, `CHASE_RETRY_TICKS`, `CHASE_MIN_TICKS`, `CHASE_MAX_TICKS`, `CHASE_MAX_RANGE`, `CHASE_GIVE_UP_CHECK_TICKS`, `CHASE_GIVE_UP_CHANCE`, `CHASE_GIVE_UP_IGNORE_TICKS`,
- healing use times and bandage: `POTION_USE_TICKS` (32), `GOLDEN_APPLE_USE_TICKS` (32), `FOOD_USE_TICKS` (32), `BANDAGE_USE_TICKS` (80 = 4 seconds), `BANDAGE_HEAL` (8.0 = 4 hearts), `BANDAGE_REGEN_TICKS` (200 = 10 seconds), `BANDAGE_REGEN_AMPLIFIER` (0), `BANDAGE_STACK_SIZE` (16), `HEAL_DECISION_INTERVAL_TICKS`,
- chat and death sound: `CHAT_ENABLED`, `CHAT_COOLDOWN_TICKS`, `CHAT_LINE_CHANCE`, `CHAT_DEATH_CHANCE`, `CANON_SOUND_VOLUME`, `CANON_SOUND_PITCH`.

### Tribute AI package (`dev.hungergames.ai`)

- `TributeState` – state machine: `SPAWNED`, `COUNTDOWN`, `LOOTING`, `FIGHTING`, `DEAD`. A fighting tribute may go back to `LOOTING` when it has no usable weapon and wants to search chests again.
- `TributeBrain` – interface for a tribute's decision maker. A brain is ticked only while the tribute is active.
- `TributeBrains` – registry of brains. Add a new one with `TributeBrains.register(id, MyBrain::new)` and set `GamesConfig.TRIBUTE_BRAIN_ID` to that id.
- `SimpleTributeBrain` – the basic brain (`hungergames:basic`). It loots the nearest useful chest, then picks the nearest hostile target and melee or shoots. It is marked with `TODO` comments where to improve looting, target choice, ranged combat and healing.
- `SmartTributeBrain` – the default brain (`hungergames:smart`). It scores targets by distance, health, last attacker and ranged threat; keeps distance with a bow and backs away when an enemy closes in; throws carried knives at medium range; runs to a safe spot and heals when badly hurt; stops looting when a visible enemy is near; sidesteps obvious traps (lava, fire, magma, campfires, powder snow, cacti, berry bushes, cobwebs, deep drops); gives each tribute a random bold, defensive or team-player personality (defensive tributes chase the player when the player is the last enemy); sometimes decides at the very start of a bloodbath to hide deep in the woods until the early kills calm down, then returns to loot; in a lake center style chooses a spoke route to the island or swims to shore; sometimes moves away from the Cornucopia after looting; sometimes runs deep into the outskirts after collecting gear from the center (a 35% roll, `OUTSKIRT_CHANCE`, after at least one loot pickup) and patrols there until it meets another tribute or few tributes remain; explores random points across the whole arena when idle, including the natural land, so tributes spread in every direction from the start; sends some tributes to outer structure chests and lets armed tributes make outer loot trips; randomly flees when badly hurt or outnumbered; randomly chases fleeing tributes or a running player, then randomly gives up; takes rarer duel breaks with other NPCs; sometimes turns bloodthirsty for a killing rush that ignores duel breaks, fleeing and healing retreats and chases the target relentlessly; forms short temporary alliances; notices sneaking targets only rarely (extra rarely when alone or just escaped); sneaks after fleeing and during some patrols; patrols the whole arena to search for enemies when few tributes remain; and randomly takes over an area in the natural land (or sometimes the Cornucopia) for a while, sometimes with its team mates.
- `TributeRoam` – full-arena movement helpers: area-weighted random points in a ring, walkable spot checks (skips water, leaves, logs), long walks in 24-block waypoint hops so tributes can travel across the big arena, and lake-center routing (swim to a spoke, walk along it to the island, or swim to shore) when the arena uses the lake style. Waypoints step around blocked paths by trying side angles until a path is found.
- `TributeBow` – timed bow draws for NPCs. Starts the vanilla item-use state for 20 ticks so clients show the bow aim pose, then stops it and fires the arrow; cancels when the target is lost or the brain stops aiming.
- `TributeActions.tryThrowKnife` – throws a carried knife and starts the synced throw animation age on the tribute (8 ticks, also in `WeaponConfig.THROW_ANIM_TICKS`).
- `TributeActions` – shared looting, healing, melee, arrow and throwing knife helpers used by both `SimpleTributeBrain` and `SmartTributeBrain`. Its melee helper starts the synced spear thrust or scythe sweep animation on the tribute when it attacks with those weapons.
- `TributeAlliances` – temporary two-tribute alliances with expiry time.
- `TributeDuels` – remembers damage between NPC pairs, starts occasional mutual back-off breaks, and reports who is on a break.
- `TributeFlees` – short-lived record of NPC tributes that are running away, so other tributes can choose to chase them.
- `TributeHealing` – timed NPC healing sessions. Brains stand still while a supply is being used and apply the heal when its timer finishes.
- `TributeStealth` – sneaking rules for the player and NPC tributes (reduced detection range, low notice chance, extra benefit when the looking tribute is alone or just escaped a hunt).
- `TributeTerritories` – temporary claimed areas (including the Cornucopia) with expiry time; allied tributes can be given the same claim.
- `TributeChatter` – occasional in-character tribute chat lines.
- `TrapSensor` – read-only block scanner used by `SmartTributeBrain` to spot hazards and find safe standing spots.
- `TributeLootPolicy` – decides which chest items are useful and which item should replace current gear. Change it for smarter looting.
- `TributeContext` – read-only view of the arena center, loot chests, the flat base radius (`arenaRadius`), the full playable radius including natural land (`roamRadius`), the center style and the lake island/lake/spoke geometry. One shared copy is rebuilt per server tick instead of one per tribute. Older constructors still work, derive the roam radius from the arena radius and assume the classic center style.
- `TributeHooks` – public event bus and target filter list:
  - `TributeHooks.register(Listener)` gives callbacks for `onGamesStarted`, `onCountdownSecond`, `onHuntingStarted`, `onStateChanged`, `onTributeLooted`, `onTributeAttack`, `onTributeDied`, `onGamesEnded`.
  - `TributeHooks.registerTargetFilter(TargetFilter)` can veto targets. Use it for **alliances, teams, safe zones or spawn protection**: return `false` to protect a candidate from an attacker.
  - **Zones and events:** register a listener and react in `onHuntingStarted` (for example start a storm or close a zone); use the target filter to keep tributes out of safe zones.
- Comments inside `SimpleTributeBrain` and `TributeHooks` show where to plug in alliances, zones and custom events.

### Other packages

- `dev.hungergames.entity` – `TributeEntity` (custom pathfinding mob with tribute state, equipment, backpack `pack`, frozen-on-platform logic, combat, drops and NBT persistence) and `ModEntities`.
- `dev.hungergames.arena` – `ArenaLayout` (platform ring math), `ArenaBuilder` (flat base, platforms, forest, tree belt and scattered outskirts trees, chests), `ArenaCenterDecor` (patterned biome and center-style ring decor: bushes, cacti, flowers, ruins and style features), `ArenaCenterBuilder` (flat-center styles, including the lake island, lake, beach and spokes), `ArenaTheme` (biome terrain themes), `PlatformStyle` (platform looks), `CornucopiaBuilder` and `CornucopiaStyle` (horn structure and palettes), `ArenaDome` and `ArenaDomeData` (glass dome, saved bounds, break protection and the saved center style), `ArenaStructures` (optional random structures with loot chests in the natural ring outside the main arena, placed one per compass sector, including the rare volcano and ghost town), `ArenaWildlife` (passive animals in the natural ring).
- `dev.hungergames.loot` – `LootTable` (weighted loot rolls and chest stocking).
- `dev.hungergames.game` – `HungerGamesManager` (match flow, countdown, hunting release, win/lose, cleanup), `GamesSavedData` (saved match state), `GamesPhase`, `HungerGamesCommand`, `EndgameFlares` (red locator flares while 5 to 8 tributes remain).
- `dev.hungergames.item` – `HungerGamesHornItem`, `ThrowingKnifeItem`, `WeaponItem` (spear and scythe melee weapon with a player attack animation trigger), `ModItems` and the custom weapon assets in `assets/hungergames/models/item` and `textures/item`.
- `dev.hungergames.entity` also has `ThrowingKnifeEntity` (thrown knife projectile, rendered with the item model via `ThrownItemRenderer`).
- `src/client/java/dev/hungergames/client` – `TributeRenderer` uses the vanilla player model with the tribute skin, name tag, armor layer and held item layer. It sets the same held-item arm poses as the vanilla player renderer (including the bow-and-arrow aim pose while a tribute draws a bow), and tributes play the vanilla arm swing animation when they attack with a weapon. `ThrowAnimation` plays the short throwing-hand motion and `WeaponAnimation` plays the spear thrust and scythe sweep. The client mixins in `client/mixin` apply them to third-person player models and first-person held items; NPC tributes use their synced animation age and kind. `GamesSetupScreen` is the setup menu.
- `dev.hungergames.game.MatchSettings` – the per-match options (arena radius, countdown, tribute count, chest count, structures) and the arena sizes derived from them. Presets: flat base radius Small 42, Medium 54, Large 70; dome diameters Small 351, Medium 451, Large 583.
- `dev.hungergames.arena.ArenaCenterStyle` and `ArenaCenterBuilder` – pick the random flat-center look (classic Cornucopia, lake with 12 spokes, flower garden with a sculpture, stone circle, hedge maze, bonfire camp, amphitheater, crystal geode, or mushroom grove) and build it with biome fits.
- `dev.hungergames.game.TributeFeedback` – hook listener for the death cannon sound and tribute chat reactions.
- `dev.hungergames.game.VictoryCelebration` – the victory jingle and fireworks show above the winner; starts 35 ticks (1.75 s) after the win so the last death cannon finishes first.
- `dev.hungergames.net` – `StartGamesC2SPayload` (client → server options packet), `ThrowKnifeAnimS2CPayload` (server → client player throw animation packet), `MeleeAnimS2CPayload` (server → client player spear/scythe attack animation packet) and `ModNetworking` (registration and server handler).
- `src/main/resources/assets/hungergames/textures/entity/tribute/tribute_01.png` … `tribute_23.png` – tribute skins (64×64) with a unified jacket, dark cargo pants and tanker boots; shirt colors, skin tones and hair styles vary. Replace a file to change a tribute's look; names and colors are in `GamesConfig`.

### Example: register an alliance rule

```java
TributeHooks.registerTargetFilter((attacker, candidate) -> {
    // Never attack tributes on the same team.
    return !TeamManager.sameTeam(attacker, candidate);
});

TributeHooks.register(new TributeHooks.Listener() {
    @Override
    public void onGamesEnded(MinecraftServer server, boolean playerWon) {
        server.getPlayerList().broadcastSystemMessage(Component.literal("Thanks for playing!"), false);
    }
});
```

## Project layout

```
build.gradle / settings.gradle / gradle.properties / gradlew
src/main/java/dev/hungergames/
  HungerGamesMod.java
  ai/            TributeState, TributeBrain, TributeBrains, TributeContext, TributeRoam,
                 TributeHooks, TributeLootPolicy, TributeActions,
                 TributeAlliances, TributeDuels, TributeFlees, TributeHealing, TributeChatter, SimpleTributeBrain,
                 SmartTributeBrain, TrapSensor
  arena/         ArenaLayout, ArenaBuilder, ArenaCenterDecor, ArenaTheme, PlatformStyle,
                 ArenaCenterStyle, ArenaCenterBuilder, ArenaStructures,
                 CornucopiaBuilder, CornucopiaStyle, ArenaDome,
                 ArenaDomeData, ArenaWildlife
  config/        GamesConfig, WeaponConfig
  entity/        TributeEntity, ModEntities, ThrowingKnifeEntity
  game/          GamesPhase, GamesSavedData, MatchSettings, HungerGamesManager,
                 HungerGamesCommand, TributeFeedback, VictoryCelebration, EndgameFlares
  item/          HungerGamesHornItem, ThrowingKnifeItem, WeaponItem, ModItems
  loot/          LootTable
src/client/java/dev/hungergames/client/
  HungerGamesClient.java, TributeRenderer.java, ThrowAnimation.java,
  WeaponAnimation.java, GamesSetupScreen.java, mixin/
src/main/resources/
  fabric.mod.json, assets/, data/ (recipe and advancement)
```

## License

MIT – see `LICENSE`.
