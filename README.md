# Minecraft Singleplayer Hunger Games

> **May the odds be ever in your favor.**

A singleplayer **Hunger Games** mod for **Minecraft Java 1.21.1** on **Fabric**. Blow the **Hunger Games Horn**, choose the arena and rules, and watch the arena rise around you. Tributes spawn on pillars, the countdown drops to zero, and the Cornucopia rush begins. Fight with the tributes or step into Spectator mode and run the Games from above.

> **Best launcher: [Prism Launcher](https://prismlauncher.org/).** It handles Minecraft 1.21.1, Fabric, Java 21 and mod files for you.

## The Arena Awaits

| Piece | Details |
| --- | --- |
| Game | Minecraft Java **1.21.1** only. Overworld only. |
| Java | **Java 21** |
| Fabric Loader | **0.16.0+** (tested on **0.20.1**) |
| Fabric API | **`0.116.19+1.21.1`** |
| Mod file | **`hungergames-1.4.18.jar`** from the [latest release](https://github.com/highsobriety/minecraft-singleplayer-hunger-games/releases/latest) |
| OS | Windows, macOS or Linux |

## Install

### Prism Launcher

1. Open Prism Launcher and sign in.
2. **Add Instance** → Minecraft **1.21.1** → **Fabric** with loader **0.20.1** (or any 0.16.0+) → name it `Hunger Games`.
3. Download **Fabric API `0.116.19+1.21.1`** from <https://fabricmc.net/develop/>. Drag the JAR into the Prism window and pick the `Hunger Games` instance.
4. Drag **`hungergames-1.4.18.jar`** into Prism and pick the same instance.
5. Check that both mods are enabled. In **Settings → Java**, select **Java 21**.
6. Launch, open a world, grab the Horn and right-click to start.
7. Give large arenas 4 GB or more RAM. First build of a new area can pause while chunks generate.

### Manual install

1. Install **Java 21** and **Minecraft 1.21.1** (run it once).
2. Install **Fabric Loader** for 1.21.1: <https://fabricmc.net/use/installer/>.
3. Download **Fabric API `0.116.19+1.21.1`** from <https://fabricmc.net/develop/> and **`hungergames-1.4.18.jar`** from [Releases](https://github.com/highsobriety/minecraft-singleplayer-hunger-games/releases/latest).
4. Put both JARs in your `mods` folder:
   - Windows: `%appdata%\.minecraft\mods`
   - macOS: `~/Library/Application Support/minecraft/mods`
   - Linux: `~/.minecraft/mods`
5. Start the **Fabric 1.21.1** profile and open a singleplayer world.

## Build From Source

```bash
./gradlew test build
```

Windows: `gradlew.bat test build`. Needs JDK 21.

Outputs:
- `build/libs/hungergames-1.4.18.jar`
- `build/libs/hungergames-1.4.18-sources.jar`

`./gradlew runClient` starts a dev client with the mod and Fabric API. The 66 unit tests run without a game client.

## Start the Games

Right-click with the **Hunger Games Horn** to open **Game Maker Setup**. Use `-` / `+` to change values, **Start Games** to build, **Cancel** or `Esc` to close.

| Option | Values | Default |
| --- | --- | --- |
| Arena size | Small: 85 base / 351 dome wide · Medium: 109 / 451 · Large: 141 / 583 | Medium |
| Countdown | 3–60 seconds | 10 |
| Tributes | 1–23 NPCs in Play, 1–24 in Spectator | 23 |
| Loot chests | 4–24 around the Cornucopia | 12 |
| Structures | On / Off: huts, towers, ruins, camps, shrines, giant trees, rare volcano, rare ghost town, edge traps | On |
| Mode | **Play** as a tribute or **Spectator** as game maker | Play |
| Tribute names | **Default** names or **74th Hunger Games** names | Default |

The arena builds around the block under your feet, not the block you clicked. A match starts only if no other match is running and the arena fits in the world height.

### In Play Mode

- You spawn on platform 0 in survival. NPCs fill the other platforms and all are frozen during the countdown.
- At **0**, the platform lock drops, the bell rings and everyone runs for the Cornucopia.
- Last one standing wins. If you die, the Games continue without you (or end in defeat when applicable).

### In Spectator Mode

- You fly above the Cornucopia in spectator mode. Selecting Spectator sets tributes to **24** and an AI fills your spot; you can still lower the count.
- Press **`G`** for the tribute list. Click a name, or use **Prev** / **Next** / **Free**. Use **`[`** and **`]`** to switch tribute quickly.
- The HUD strip shows who you watch and how many tributes remain.
- When one tribute is left, the Games end and you return to your previous game mode. `/hungergames stop` ends early.

## What Is Inside

### The Arena

- **Presets:** Small, Medium and Large. The flat base is 85, 109 or 141 blocks across. A glass dome encloses the full play area at 351, 451 or 583 blocks across.
- **Natural ring:** beyond the flat center, original biome terrain stays in place. A 10-block tree belt hugs the base, more trees dot the outskirts, and passive wildlife roams there.
- **Biome themes:** snowy, desert, badlands, savanna, taiga, jungle and temperate palettes change the flat base ground and trees.
- **Nine center styles** (random each match, blended with the biome):
  - **Classic garden** — Cornucopia and chest ring on the plaza.
  - **Lake arena** — round lake, central Cornucopia island, 12 land spokes and starting pillars in the water.
  - **Sculpture garden** — white crystal sculpture, quartz podium, 12 flower beds and pedestals.
  - **Stone circle** — 12 standing stones, circular path, raised dais and glowing monolith.
  - **Hedge maze** — three hedge or wall rings with four gates each.
  - **Bonfire camp** — large bonfire on a plinth, log benches and lantern posts.
  - **Amphitheater** — three stepped stone seating tiers, four gates and weathered pillars.
  - **Crystal geode** — open amethyst shell, four entrances and eight crystal spires.
  - **Mushroom grove** — mossy ring with eight giant glowing mushrooms.
- **Starting platforms:** one per tribute plus one for you in Play mode; one per tribute in Spectator mode. They sit on an even ring around the center, with at least 5.5 blocks between platforms.
- **Cornucopia:** a large curved horn. 50% of the time it is hollow, with a 3×3 entrance and 4 extra inner chests; the other half has no entrance.
- **Outer structures:** up to 28 sites in the natural ring, placed by compass sector: wooden huts, stone watchtowers, mossy ruins, giant trees, camps, quartz shrines, a rare **small volcano** with enclosed lava, and a rare **ruined ghost town**. Sites need gentle dry land, get filled foundations and often hold loot chests.
- **Traps:** a few small traps near the dome edge (TNT, lava or water pits).
- **Dome:** semi-transparent light blue glass with cyan bands, closed above and below. During a match, only creative players can break it. Afterward it takes a diamond or netherite pickaxe.
- **Clean build:** arena edits suppress item drops. Right after building, loose items, stray mobs and unowned entities inside the flat base are removed; players, tributes and owned pets stay.

### Chests and Gear

- **Outer chests:** 2 weapon rolls, 1 armor roll and 2 supply rolls (max 5 stacks).
- **Inner hollow-Cornucopia chests:** 5 weapon rolls, 2 armor rolls and 2 supply rolls (max 9 stacks), weighted toward mod weapons.
- **Diamond gear is rare:** about 0.5–0.7% of weapon rolls for a diamond sword, and about 1.9% of armor rolls for all four diamond pieces together.
- **Loot includes:** swords, axes, bows, arrows, armor, food, golden apples, potions, bandages, throwing knives, machetes, spears and scythes.
- **A weaponless tribute** keeps looting even when hit, then goes back to chests after a short wait if it still has no usable weapon.

### Custom Weapons and Bandage

| Item | How it works | Player damage | NPC cooldown | Notes | Recipe |
| --- | --- | --- | --- | --- | --- |
| **Throwing Knife** | Right-click to throw | 3.5 | 1.5 s | NPCs carry up to 6; 0.4 s overhand throw animation | 1 iron + 1 stick → 4 |
| **Machete** | Melee | 5.0 | 0.7 s | Fast swing, 320 durability | 2 iron + 1 stick |
| **Spear** | Melee | 4.5 | 0.9 s | 4.2 block reach; 0.6 s thrust animation | 1 iron + 2 sticks |
| **Scythe** | Melee | 7.0 | 1.3 s | 3.6 block reach, 500 durability; 0.9 s sweep animation | 2 iron ingots + 2 sticks |
| **Bandage** | Hold right-click 4 s | — | — | Heals 4 hearts, then Regeneration I for 10 s; stack 16; roll model | 2 paper + 1 string → 2 |

All custom gear appears in the **Combat** creative tab and in loot chests. Player weapon swings, bow aim, knife throws and NPC attacks use synced animations.

### The Tributes

NPC tributes look like players, wear skins, carry gear and fight with melee, bows and knives.

- **Looting:** run the Cornucopia rush or head straight to an outer chest (35%). They open chest lids with sound, take one useful item at a time and equip upgrades.
- **Personalities:** bold hunter (30%), defensive (25%) or team player (45%). Defensive tributes keep back from the center and chase the player when the player is the last enemy.
- **Movement:** tributes run near player sprint speed (about 5.5 blocks/s), walk on patrols, cross the arena in short path waypoints, and use a watchdog to escape failed or stuck paths.
- **Water and lake:** they swim across lakes, rivers and ponds. In a lake arena, most pick a spoke to the island or swim straight; in fights they chase swimmers across the water and climb out onto shores, spokes and platforms.
- **Combat:** melee weapons, timed bow draws, thrown knives, knockback, healing with food, potions, golden apples and bandages.
- **Bloodthirst:** sometimes a tribute enters a 5–10 s killing rush, ignores breaks and retreats, and chases its target hard.
- **Duel breaks:** two NPCs that trade heavy damage may both back off to heal, then fight again later.
- **Fleeing and chasing:** hurt or outnumbered tributes may run; others may chase a fleeing rival or running player, then lose interest.
- **Alliances and territory:** temporary two-tribute truces, and short claims over an area or the Cornucopia. Allies can share a claim.
- **Stealth:** crouching players and NPCs are much harder to notice at range, especially when the observer is alone or just escaped. Close range always gets noticed.
- **Bloodbath hide:** a rare tribute may skip the rush, crouch in the deep woods until early kills calm down, then return for leftovers.
- **Patrols and exploring:** idle tributes roam the full arena, explore random points, visit outer chests, go on outskirts trips, and patrol or sneak when few remain.
- **Late game:** as combatants fall, tributes get faster scans and short hunt moods, search wider, chase harder and finish fights more often. Personalities, teams, fleeing and duel breaks still happen.
- **Death:** eliminated tributes drop their items, play a sky cannon boom heard across the arena and show a kill line in chat.

### Endgame

- **Locator flares:** while 5–8 tributes remain, each living tribute fires a red flare. Another volley follows every 2 minutes while in that range.
- **Victory:** last tribute standing gets a victory title, jingle and fireworks after the final death cannon.

### Commands

- `/hungergames start` — starts a default match at your feet (Medium, 10 s, 23 tributes, 12 chests).
- `/hungergames stop` — ends the match and removes surviving tributes.

## Checks and Limits

The mod was built with `./gradlew test build` and checked on a dedicated Fabric 1.21.1 server with a protocol client. Earlier server checks confirmed arena building, 23 tribute spawns, the countdown, looting, equipping, melee and bow attacks, eliminations, victory/defeat, spectator mode and center styles. The 66 unit tests cover the config, arena geometry and styles, dome, structures, loot tables, weapons, endgame rules, AI rules, water swim constants and movement helpers.

After the 1.4.18 spectator tribute change, all 66 unit tests pass and the JAR plus sources JAR build. The water behavior, AI fights, spectator UI, 24-tribute spawns, arena look, animations and sounds were **not** viewed in a real Minecraft client in this headless environment.

**Known limits:**
- Minecraft **1.21.1**, **Overworld only**.
- One active match per world. Arena build runs on the server thread with no progress bar; first build of a new area can freeze while chunks generate.
- Large arenas clear up to 70 blocks from center and place a dome down to 28 blocks below the floor. Back up important worlds.
- Natural terrain can fail some structure placements; steep or wet sites are skipped.
- The arena and dome stay after a match.
- Temporary alliances, territory claims, patrols, flee states and duel breaks are not saved across reloads.
- Setup values reset to defaults after restarting the game. Play mode holds up to 23 NPCs plus you; Spectator mode holds up to 24 NPCs (24 names and skins).
- The smart brain uses vanilla pathfinding and simple block checks; unusual terrain can still block a path.
- Death cannon sound uses the vanilla explosion sound. Chat lines are in English.
- The log line `No data fixer registered for hungergames:tribute` is harmless.

## For Modders

- **Tuning:** `src/main/java/dev/hungergames/config/GamesConfig.java` holds arena sizes, center-style weights, lake geometry, loot and weapon weights, AI ranges, timers, chances and water swim constants. Weapon numbers live in `config/WeaponConfig.java`.
- **AI package (`dev.hungergames.ai`):** `SmartTributeBrain` is the default (`hungergames:smart`); `SimpleTributeBrain` is the basic brain (`hungergames:basic`). Shared systems: `TributeRoam` (waypoints, lake and water routing), `TributeActions`, `TributeLootPolicy`, `TributeBow`, `TributeHealing`, `TributeStealth`, `TrapSensor`, `TributeAlliances`, `TributeDuels`, `TributeFlees`, `TributeTerritories`, `TributeChatter` and `TributeContext`.
- **Hooks:** `TributeHooks.register(Listener)` gives `onGamesStarted`, `onCountdownSecond`, `onHuntingStarted`, `onStateChanged`, `onTributeLooted`, `onTributeAttack`, `onTributeDied` and `onGamesEnded`. `TributeHooks.registerTargetFilter` can veto targets for teams, safe zones or spawn protection.
- **Other packages:** `arena` builds the base, styles, dome, structures and wildlife; `game` runs the match, saved data, settings, flares, feedback and victory show; `entity` has `TributeEntity`, `ModEntities` and `ThrowingKnifeEntity`; `item` has the Horn, knife, weapons and items; `loot` handles weighted rolls; `net` handles setup and animation packets; `src/client` has the renderer, animations, setup screen and mixins.
- **Skins:** replace `src/main/resources/assets/hungergames/textures/entity/tribute/tribute_01.png` … `tribute_24.png`; names and colors are in `GamesConfig`.

```java
TributeHooks.registerTargetFilter((attacker, candidate) -> !TeamManager.sameTeam(attacker, candidate));

TributeHooks.register(new TributeHooks.Listener() {
    @Override
    public void onGamesEnded(MinecraftServer server, boolean playerWon) {
        server.getPlayerList().broadcastSystemMessage(Component.literal("The Games are over."), false);
    }
});
```

```text
src/main/java/dev/hungergames/
  HungerGamesMod.java
  ai/       brains, roaming, combat helpers, hooks, stealth, traps
  arena/    layouts, builder, center styles, dome, structures, wildlife
  config/   GamesConfig, WeaponConfig
  entity/   TributeEntity, ModEntities, ThrowingKnifeEntity
  game/     manager, saved data, settings, commands, flares, feedback
  item/     horn, weapons, bandage, items
  loot/     LootTable
  net/      payloads and networking
src/client/java/dev/hungergames/client/
  renderer, animations, setup screen, mixins
src/main/resources/
  fabric.mod.json, assets/, data/
```

## License

MIT — see `LICENSE`.
