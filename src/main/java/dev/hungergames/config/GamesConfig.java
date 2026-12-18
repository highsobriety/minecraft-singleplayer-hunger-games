package dev.hungergames.config;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Every tunable value of the Hunger Games lives here.
 *
 * <p>Change these constants to resize the arena, change the tribute count or countdown,
 * or rebalance loot and combat. Code that reads these values picks up the change.
 * Custom weapon stats live in {@link WeaponConfig}.</p>
 */
public final class GamesConfig {
	private GamesConfig() {
	}

	// ---------------------------------------------------------------------
	// Match setup
	// ---------------------------------------------------------------------

	/** Default NPC tributes in play mode. The player is the extra (24th) tribute. */
	public static final int GAME_TRIBUTE_COUNT = 23;
	/** Maximum NPC tributes in spectator mode: one AI fills the player's spot. */
	public static final int SPECTATOR_TRIBUTE_COUNT = 24;
	/** Total tribute names and skins available for a full 24-tribute match. */
	public static final int TRIBUTE_SKIN_COUNT = 24;
	/** Total starting platforms in play mode: one for the player plus one for each NPC tribute. */
	public static final int GAME_PLATFORM_COUNT = GAME_TRIBUTE_COUNT + 1;
	/** Seconds shown on the countdown before the tributes are released. */
	public static final int COUNTDOWN_SECONDS = 10;

	// ---------------------------------------------------------------------
	// Arena shape (a circular flat base; diameter is twice ARENA_RADIUS + 1)
	// ---------------------------------------------------------------------

	/**
	 * Base radius that every preset scales from: platform ring, cave-free forest ring, dome,
	 * trees and wildlife are all multiplied by {@code arenaRadius / ARENA_RADIUS}. The Horn
	 * presets are larger, see {@link dev.hungergames.game.MatchSettings}.
	 */
	public static final int ARENA_RADIUS = 36;
	/**
	 * Distance from the arena center to the middle of each starting platform.
	 * 23.5 leaves about 6 blocks between platform centers (24 platforms) and keeps the
	 * platforms about 15 blocks back from the outer loot chests.
	 */
	public static final double PLATFORM_RING_RADIUS = 23.5;
	/** Half-width of each square starting platform. 1 makes a 3x3 platform. */
	public static final int PLATFORM_HALF_SIZE = 1;
	/** How many blocks the platform top sits above the arena floor. */
	public static final int PLATFORM_HEIGHT = 1;
	/** Radius of the central stone plaza around the Cornucopia. */
	public static final double PLAZA_RADIUS = 8.5;
	/** Minimum distance between platform centers (blocks). Small arenas keep this spacing. */
	public static final double MIN_PLATFORM_SPACING = 5.5;
	/**
	 * Dome radius at the default arena size; smaller and larger presets scale it. It is a little
	 * smaller than the old doubled dome, so the natural ring stays wide without feeling huge,
	 * and most of the arena is still natural land around the flat base.
	 */
	public static final double DOME_RADIUS = 150.0;
	/** Natural land kept between the flat base area and the dome at every preset. */
	public static final double MIN_NATURAL_RING = 14.0;
	/** Distance (blocks) tributes stay inside the dome shell when they roam the natural land. */
	public static final double ROAM_DOME_MARGIN = 12.0;

	/** Full roam radius (natural land included) for a flat base radius. */
	public static int roamRadiusFor(int arenaRadius) {
		double scaled = DOME_RADIUS * arenaRadius / (double) ARENA_RADIUS;
		double dome = Math.round(Math.max(scaled, arenaRadius + MIN_NATURAL_RING) * 2.0D) / 2.0D;
		return Math.max(arenaRadius, (int) Math.floor(dome) - (int) Math.ceil(ROAM_DOME_MARGIN));
	}
	// ---------------------------------------------------------------------
	// Random flat-center looks (picked for each match and blended with the biome)
	// ---------------------------------------------------------------------

	/** Random weights for the flat center styles: classic Cornucopia, lake, sculpture garden, stone circle, hedge maze, bonfire camp, amphitheater, crystal geode and mushroom grove. */
	public static final int CENTER_STYLE_CLASSIC_WEIGHT = 22;
	public static final int CENTER_STYLE_LAKE_WEIGHT = 14;
	public static final int CENTER_STYLE_SCULPTURE_WEIGHT = 10;
	public static final int CENTER_STYLE_STONE_CIRCLE_WEIGHT = 9;
	public static final int CENTER_STYLE_HEDGE_MAZE_WEIGHT = 9;
	public static final int CENTER_STYLE_BONFIRE_WEIGHT = 9;
	public static final int CENTER_STYLE_AMPHITHEATER_WEIGHT = 9;
	public static final int CENTER_STYLE_CRYSTAL_GEODE_WEIGHT = 9;
	public static final int CENTER_STYLE_MUSHROOM_GROVE_WEIGHT = 9;
	/** Number of standing stones in a stone circle. */
	public static final int STONE_CIRCLE_STONES = 12;
	/** Radius of the raised round dais under the central monolith (blocks). */
	public static final double STONE_CIRCLE_DAIS_RADIUS = 4.0D;
	/** Number of concentric hedge rings in a maze arena. */
	public static final int MAZE_RING_COUNT = 3;
	/** Inner radius (blocks) that keeps the maze clear of the coat chest ring. */
	public static final double MAZE_INNER_CLEAR_RADIUS = 9.5D;
	/** Extra radius of the maze beyond the stone plaza (blocks). */
	public static final double MAZE_OUTER_EXTRA = 6.0D;
	/** Gap kept between the outer maze ring and the platform ring (blocks). */
	public static final double MAZE_PLATFORM_GAP = 4.0D;
	/** Half-width of a maze gate opening (blocks): about 4 to 5 blocks wide. */
	public static final double MAZE_GATE_HALF_WIDTH = 2.2D;
	/** Half-thickness of a hedge ring wall (blocks). */
	public static final double MAZE_WALL_HALF_THICKNESS = 0.55D;
	/** Number of log benches around a bonfire camp. */
	public static final int BONFIRE_BENCH_COUNT = 8;
	/** Minimum radius of the bonfire benches and lantern posts (blocks). */
	public static final double BONFIRE_BENCH_RADIUS_MIN = 10.5D;
	/** Radius of the raised stone fire plinth (blocks). */
	public static final double BONFIRE_PLINTH_RADIUS = 3.0D;
	/** Number of land spokes from the Cornucopia island to the lake shore. */
	public static final int LAKE_SPOKE_COUNT = 12;
	/** Half-width (blocks) of each lake spoke. 1.6 makes a 3 to 4 block wide path. */
	public static final double LAKE_SPOKE_HALF_WIDTH = 1.6;
	/** Width (blocks) of the natural shore ring kept between the lake and the outer edge of the flat base. */
	public static final double LAKE_SHORE_MARGIN = 8.0;
	/** Width (blocks) of the sandy (biome-themed) beach strip along the lake shore. */
	public static final double LAKE_BEACH_WIDTH = 3.0;
	/** Number of water blocks from the lake surface down to the lake bed. */
	public static final int LAKE_DEPTH = 3;
	/** Chance that a tribute in a lake arena swims to a land spoke instead of straight to the island. */
	public static final double LAKE_SPOKE_ROUTE_CHANCE = 0.88;
	/** Number of small white pedestals in a ring around the sculpture garden. */
	public static final int SCULPTURE_PEDESTAL_COUNT = 12;
	/** How many blocks the dome shell extends below the arena floor. */
	public static final int DOME_UNDERGROUND_DEPTH = 28;
	/** Every N vertical levels the dome shell switches to its band block. */
	public static final int DOME_BAND_INTERVAL = 4;
	/**
	 * When true, survival and adventure players cannot break the dome shell, also after the match.
	 * Creative players can always break it. Tributes never break blocks.
	 */
	public static final boolean DOME_PROTECTION_ENABLED = true;
	/** How many random structures the arena tries to place at scale 1 (grows with the arena area). */
	public static final int STRUCTURE_TARGET_AT_SCALE_ONE = 8;
	/** Hard upper limit of random structures in one arena. */
	public static final int STRUCTURE_MAX_COUNT = 28;
	/** Distance (blocks) a structure center sits outside the flat base edge, in the natural ring. */
	public static final double STRUCTURE_OUTER_MARGIN = 4.0;
	/** Distance (blocks) a structure center stays inside the dome shell. */
	public static final double STRUCTURE_DOME_GAP = 5.0;
	/** Minimum distance (blocks) between the centers of two random structures. */
	public static final double STRUCTURE_SPACING = 9.0;
	/** Maximum ground height difference (blocks) inside a normal structure site, so it does not sit on a cliff. */
	public static final int STRUCTURE_MAX_SITE_SLOPE = 4;
	/** Maximum ground height difference (blocks) inside a rare landmark site. */
	public static final int STRUCTURE_RARE_MAX_SITE_SLOPE = 5;
	/** Deepest (blocks) a structure pad fills down to solid ground, so the pad never floats. */
	public static final int STRUCTURE_FOUNDATION_DEPTH = 10;
	/** Chance that a structure gets a loot chest. */
	public static final double STRUCTURE_CHEST_CHANCE = 0.9;
	/** Chance that a structure gets one extra loot chest. */
	public static final double STRUCTURE_SECOND_CHEST_CHANCE = 0.35;
	/** Chance that a placed structure is a rare small volcano with a lava pour and pool. */
	public static final double STRUCTURE_VOLCANO_CHANCE = 0.08D;
	/** Chance that a placed structure is a rare mini ghost town of ruined houses. */
	public static final double STRUCTURE_GHOST_TOWN_CHANCE = 0.16D;
	/** Minimum number of small traps near the dome edge when structures are on. */
	public static final int TRAP_MIN_COUNT = 2;
	/** Maximum number of small traps near the dome edge. */
	public static final int TRAP_MAX_COUNT = 3;
	/** Target trap count at arena scale 1; small arenas get 2, medium and large get 3. */
	public static final double TRAP_TARGET_AT_SCALE_ONE = 1.5;
	/** Distance (blocks) a trap center stays inside the dome shell, so TNT cannot break the dome. */
	public static final double TRAP_DOME_GAP = 9.0;
	/** Width of the trap band measured inward from the dome edge (blocks). */
	public static final double TRAP_EDGE_WIDTH = 20.0;
	/** Minimum distance (blocks) between a trap and a structure. */
	public static final double TRAP_STRUCTURE_SPACING = 12.0;
	/** Minimum distance (blocks) between two traps. */
	public static final double TRAP_SPACING = 16.0;
	/** How many passive wild animals to add in the natural ring outside the base area. */
	public static final int WILDLIFE_MAX_COUNT = 12;
	/** Upper limit on added wild animals, so very big arenas stay calm. */
	public static final int WILDLIFE_MAX_CAP = 44;
	/** Placement attempts for wildlife (some spots hit water, leaves or the dome wall). */
	public static final int WILDLIFE_SPAWN_ATTEMPTS = 80;
	/** Placement attempts per wanted animal, for large arenas. */
	public static final int WILDLIFE_ATTEMPTS_PER_ANIMAL = 10;
	/** How many trees we try to grow in the forest ring. */
	public static final int TREE_MAX_COUNT = 40;
	/** Placement attempts for trees (some attempts hit existing trees). */
	public static final int TREE_ATTEMPTS = 180;
	/** Width (blocks) of the dense tree belt right outside the flat base. */
	public static final double TREE_LINE_WIDTH = 10.0;
	/** Grid spacing in the tree belt. Smaller means denser trees. */
	public static final double TREE_LINE_SPACING = 4.2;
	/** Chance that a tree belt grid cell gets a tree. */
	public static final double TREE_LINE_CHANCE = 0.82;
	/** Grid spacing for scattered trees in the rest of the natural ring. */
	public static final double OUTSKIRT_TREE_SPACING = 19.0;
	/** Chance that an outskirts grid cell gets a tree. */
	public static final double OUTSKIRT_TREE_CHANCE = 0.30;
	/** Trees stay at least this many blocks inside the dome shell. */
	public static final double TREE_DOME_GAP = 10.0;
	/** Share of forest-ring trees kept when a center style has its own themed outskirts pattern. */
	public static final double CENTER_DECOR_TREE_SHARE = 0.30D;
	/** Arc spacing (blocks) between angular feature slots around the center ring. */
	public static final double CENTER_DECOR_SLOT_SPACING = 4.6D;
	/** Every Nth slot gets a feature, so the ring has evenly spaced clusters and open gaps. */
	public static final int CENTER_DECOR_SLOT_STEP = 3;
	/** Small inward/outward wave (blocks) so feature slots do not form a perfect circle. */
	public static final double CENTER_DECOR_RADIAL_WAVE = 0.6D;
	/** Inset (blocks) of feature slots from the forest ring edges. */
	public static final double CENTER_DECOR_RING_INSET = 1.2D;
	/** When true, the arena terrain follows the biome the player stands in (snow, sand, and so on). */
	public static final boolean ARENA_BIOME_THEME_ENABLED = true;
	/** Chance that the starting platforms use a random style instead of the classic stone bricks. */
	public static final double PLATFORM_STYLE_VARIANT_CHANCE = 0.5;
	/** Chance that the Cornucopia uses a random style instead of classic gold. */
	public static final double CORNUCOPIA_STYLE_VARIANT_CHANCE = 0.5;
	/** Chance that the Cornucopia is built hollow with an open entrance and extra chests inside. */
	public static final double CORNUCOPIA_HOLLOW_CHANCE = 0.5;
	/** Blocks cleared above the floor. */
	public static final int CLEAR_HEIGHT = 26;
	/** Height above the arena floor where a spectator camera starts, above the Cornucopia. */
	public static final double SPECTATOR_HEIGHT = 20.0D;
	/** Solid foundation blocks placed below the floor. */
	public static final int BASE_DEPTH = 10;

	// ---------------------------------------------------------------------
	// Cornucopia and chests
	// ---------------------------------------------------------------------

	/** Number of loot chests placed around the Cornucopia. */
	public static final int CORNUCOPIA_CHEST_COUNT = 12;
	/** Radii tried for each chest, nearest first, until a free spot is found. */
	public static final double[] CORNUCOPIA_CHEST_RADII = {5.8, 6.8, 7.6, 8.4};
	/** Roll counts for outer chests (around the Cornucopia and in structures). Kept low so chests are not packed. */
	public static final int WEAPON_ROLLS_PER_CHEST = 2;
	public static final int ARMOR_ROLLS_PER_CHEST = 1;
	public static final int SUPPLY_ROLLS_PER_CHEST = 2;
	/** Roll counts for the richer chests inside a hollow Cornucopia. */
	public static final int INNER_WEAPON_ROLLS_PER_CHEST = 5;
	public static final int INNER_ARMOR_ROLLS_PER_CHEST = 2;
	public static final int INNER_SUPPLY_ROLLS_PER_CHEST = 2;

	// ---------------------------------------------------------------------
	// Tribute entity and AI
	// ---------------------------------------------------------------------

	/** Brain ids registered in TributeBrains. */
	public static final ResourceLocation BASIC_TRIBUTE_BRAIN_ID = ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "basic");
	public static final ResourceLocation SMART_TRIBUTE_BRAIN_ID = ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "smart");
	/** Brain used by new tributes. Point this at BASIC_TRIBUTE_BRAIN_ID for the simple behavior. */
	public static final ResourceLocation TRIBUTE_BRAIN_ID = SMART_TRIBUTE_BRAIN_ID;

	// Smart AI (hungergames:smart)
	/** With a bow, a tribute backs away when an enemy is closer than this (blocks). */
	public static final double BOW_KITE_MIN_RANGE = 9.0;
	/** With a bow, a tribute moves closer when an enemy is farther than this (blocks). */
	public static final double BOW_KITE_MAX_RANGE = 16.0;
	/** How far a hurt tribute tries to run from its enemy before healing. */
	public static final double RETREAT_DISTANCE = 9.0;
	/** Maximum ticks spent running to heal before using the supply anyway. */
	public static final int RETREAT_MAX_TICKS = 30;
	/** Ticks a tribute spends moving to safe ground after spotting a trap. */
	public static final int TRAP_SIDESTEP_TICKS = 10;
	/** Ticks without real horizontal progress before the movement watchdog clears the stuck path and sprint. */
	public static final int MOVE_STUCK_TICKS = 10;
	/** Minimum horizontal movement squared per tick (blocks^2) that counts as real progress. */
	public static final double MOVE_PROGRESS_SQR = 0.0025D;
	/** Largest height change (blocks) allowed for a roam waypoint from the tribute's current height. */
	public static final double ROAM_MAX_HEIGHT_STEP = 3.0D;
	/** Maximum path requests made in one roam move when straight waypoints are blocked. */
	public static final int ROAM_MAX_PATH_ATTEMPTS = 3;
	/** Repeated stuck movement attempts against a combat target before that target is ignored for a while. */
	public static final int STUCK_TARGET_ATTEMPTS = 3;
	/** Ticks an unreachable target is ignored after repeated path failures. */
	public static final int STUCK_TARGET_IGNORE_TICKS = 40;
	/** Visible enemy distance at which an armed looting tribute stops looting to fight. */
	public static final double LOOT_THREAT_RANGE = 6.0;
	/** Enemies this close are always engaged, even outside a claimed area or after a lost chase. */
	public static final double NEAR_ENEMY_RANGE = 6.0;
	/** How far (blocks) the smart brain looks for safe ground away from a trap. */
	public static final double TRAP_ESCAPE_DISTANCE = 3.5;
	/** How far below the water surface the swim assist keeps a tribute's feet (blocks). */
	public static final double SWIM_SURFACE_DEPTH = 0.40D;
	/** Horizontal swim speed used by the swim assist (blocks per tick). */
	public static final double SWIM_SPEED = 0.18D;
	/** Distance (blocks) at which a swim target counts as reached. */
	public static final double SWIM_ARRIVE_DISTANCE = 0.35D;
	/** Maximum horizontal distance (blocks) scanned for water when a land path fails. */
	public static final double SWIM_WATER_SCAN_MAX = 48.0D;
	/** Spacing (blocks) between water samples along a failed land path. */
	public static final double SWIM_WATER_SAMPLE_STEP = 2.0D;

	// Smart AI personalities and temporary alliances (hungergames:smart)
	/** Chance that a random tribute gets the bold personality (must total 1 with the next chances). */
	public static final double PERSONALITY_BOLD_CHANCE = 0.30;
	/** Chance that a random tribute gets the defensive personality. The rest are team players. */
	public static final double PERSONALITY_DEFENSIVE_CHANCE = 0.25;
	/** Chance per tribute that it chooses to move away from the Cornucopia after looting. */
	public static final double CORN_VACATE_CHANCE = 0.45;
	/** Minimum distance from the arena center a center-shy tribute tries to reach after looting (blocks). */
	public static final double CORN_VACATE_RADIUS = 18.0;
	/** Share of the roam radius a center-shy tribute aims for when it leaves the middle. */
	public static final double CORN_VACATE_ROAM_SHARE = 0.35;
	/** Extra ticks allowed per move step when a tribute leaves for the outskirts. */
	public static final int CORN_VACATE_TICKS_PER_STEP = 16;
	/** Distance of one move step away from the arena center during that retreat. */
	public static final double CORN_VACATE_STEP = 6.0;
	/** Maximum ticks spent moving away from the Cornucopia before joining the fight. */
	public static final int CORN_VACATE_MAX_TICKS = 90;
	/** Defensive tributes start retreating to heal at this much higher health. */
	public static final float DEFENSIVE_HEAL_THRESHOLD_BONUS = 4.0F;
	/** Defensive tributes only start fights with enemies inside this distance (blocks). */
	public static final double DEFENSIVE_TARGET_RANGE = 12.0;
	/** Defensive tributes with no target move away from the arena center until this far out (blocks). */
	public static final double DEFENSIVE_STAY_BACK_RADIUS = 14.0;
	/** Share of the roam radius defensive tributes keep away from the middle. */
	public static final double DEFENSIVE_STAY_BACK_ROAM_SHARE = 0.30;
	/** Distance of one stay-back step away from the arena center. */
	public static final double DEFENSIVE_STAY_BACK_STEP = 6.0;
	/** Shortest temporary alliance, in ticks (20 ticks = 1 second). */
	public static final int ALLIANCE_MIN_TICKS = 120;
	/** Longest temporary alliance, in ticks. */
	public static final int ALLIANCE_MAX_TICKS = 320;
	/** A team player looks for a partner within this distance (blocks). */
	public static final double ALLIANCE_SEARCH_RANGE = 9.0;
	/** Ticks between alliance searches. */
	public static final int ALLIANCE_SCAN_INTERVAL_TICKS = 20;
	/** Chance to offer an alliance on each search while a partner is nearby. */
	public static final double ALLIANCE_CHANCE = 0.35;

	// Duel breaks: two tributes that hurt each other a lot may back off and heal.
	/** Combined damage two NPCs must trade within the memory window before a break can start. */
	public static final double DUEL_BREAK_DAMAGE_THRESHOLD = 12.0;
	/** How long (ticks) traded damage counts toward the next break. */
	public static final int DUEL_MEMORY_TICKS = 160;
	/** Chance to start a break once the damage threshold is reached (0..1). */
	public static final double DUEL_BREAK_CHANCE = 0.25;
	/** Shortest duel break, in ticks. */
	public static final int DUEL_BREAK_MIN_TICKS = 60;
	/** Longest duel break, in ticks. */
	public static final int DUEL_BREAK_MAX_TICKS = 140;
	/** Distance each tribute tries to put between itself and its break partner (blocks). */
	public static final double DUEL_BACK_OFF_DISTANCE = 8.0;

	// Bloodthirst: sometimes a tribute stops backing off and goes straight for the kill.
	/** Chance per bloodthirst roll to become bloodthirsty while fighting a target (0..1). */
	public static final double BLOODTHIRSTY_CHANCE = 0.12;
	/** Extra chance to become bloodthirsty when the target is badly hurt. */
	public static final double BLOODTHIRSTY_WOUNDED_BONUS = 0.15;
	/** Target health fraction at or below which the wounded bonus applies. */
	public static final float BLOODTHIRSTY_WOUNDED_HEALTH_FRACTION = 0.5F;
	/** Ticks between bloodthirst rolls while fighting a target. */
	public static final int BLOODTHIRSTY_DECISION_INTERVAL_TICKS = 70;
	/** Shortest bloodthirst, in ticks. */
	public static final int BLOODTHIRSTY_MIN_TICKS = 100;
	/** Longest bloodthirst, in ticks. */
	public static final int BLOODTHIRSTY_MAX_TICKS = 200;
	/** Ticks after a bloodthirst ends before a tribute can roll for one again. */
	public static final int BLOODTHIRSTY_COOLDOWN_TICKS = 160;
	/** When no other tribute is active, a tribute hunts the player up to this range (blocks). */
	public static final double LAST_ENEMY_RANGE = 160.0;

	// Late-game pressure: as fewer living combatants remain, tributes are nudged toward
	// hunting and finishing fights. Every change stays a chance; there are no hard switches.
	/** Late-game pressure begins at or below this many living combatants (NPC tributes plus a living player). */
	public static final int LATE_GAME_START_COMBATANTS = 10;
	/** Ticks between hunt-mood rolls in the late game (3 seconds). */
	public static final int LATE_GAME_HUNT_DECISION_INTERVAL_TICKS = 60;
	/** Lowest chance to enter a hunt mood just after pressure starts. */
	public static final double LATE_GAME_HUNT_BASE_CHANCE = 0.18D;
	/** Highest hunt-mood chance at full late-game pressure (still not certain). */
	public static final double LATE_GAME_HUNT_MAX_CHANCE = 0.90D;
	/** Hunt-mood chance multiplier for bold tributes. */
	public static final double LATE_GAME_HUNT_BOLD_FACTOR = 1.20D;
	/** Hunt-mood chance multiplier for defensive tributes. */
	public static final double LATE_GAME_HUNT_DEFENSIVE_FACTOR = 0.75D;
	/** Shortest hunt mood, in ticks. */
	public static final int LATE_GAME_HUNT_MIN_TICKS = 80;
	/** Longest hunt mood, in ticks. */
	public static final int LATE_GAME_HUNT_MAX_TICKS = 190;
	/** Chance that a hunt mood drops its area, outskirt patrol or trip and roams the arena. */
	public static final double LATE_GAME_HUNT_ABANDON_CHANCE = 0.70D;
	/** Shortest target scan delay in ticks during a hunt mood. */
	public static final int LATE_GAME_TARGET_SCAN_INTERVAL_TICKS = 2;
	/** Longest target scan delay in ticks during a hunt mood. */
	public static final int LATE_GAME_TARGET_SCAN_MAX_INTERVAL_TICKS = 3;
	/** Lowest share of normal fleeing chance left at full late-game pressure. */
	public static final double LATE_GAME_FLEE_FLOOR = 0.20D;
	/** Lowest share of normal alliance chance left at full late-game pressure. */
	public static final double LATE_GAME_ALLIANCE_FLOOR = 0.02D;
	/** Chance per second at full pressure that an existing alliance breaks apart. */
	public static final double LATE_GAME_ALLIANCE_BETRAYAL_MAX_CHANCE = 0.55D;
	/** Lowest share of normal territory chance left at full late-game pressure. */
	public static final double LATE_GAME_TERRITORY_FLOOR = 0.20D;
	/** Extra bloodthirst chance at full late-game pressure (added to BLOODTHIRSTY_CHANCE). */
	public static final double LATE_GAME_BLOODTHIRSTY_BONUS = 0.25D;
	/** Duel break chance multiplier left at full late-game pressure (rare, not zero). */
	public static final double LATE_GAME_DUEL_BREAK_FACTOR = 0.20D;
	/** Extra chance to chase a fleeing target at full late-game pressure. */
	public static final double LATE_GAME_CHASE_BONUS = 0.35D;
	/** Chase give-up chance multiplier left at full late-game pressure. */
	public static final double LATE_GAME_CHASE_GIVE_UP_FACTOR = 0.20D;

	// Endgame locator flares.
	/** Flares start when at most this many NPC tributes remain. */
	public static final int FLARE_MAX_TRIBUTES = 8;
	/** Flares run only while at least this many NPC tributes remain. */
	public static final int FLARE_MIN_TRIBUTES = 5;
	/** Ticks between flare volleys while 5 to 8 tributes remain (2400 ticks = 2 minutes). */
	public static final int FLARE_INTERVAL_TICKS = 2400;
	/** Flight duration of one flare rocket (3 = long flight into the sky). */
	public static final int FLARE_FLIGHT_DURATION = 3;
	/** Red flare burst color (RGB). */
	public static final int FLARE_COLOR = 0xFF0000;

	// Fleeing when badly hurt or outnumbered, and chasing a fleeing target.
	/** At or below this health fraction, a tribute may choose to run away. */
	public static final float FLEE_HEALTH_FRACTION = 0.45F;
	/** Below this health fraction, being near several enemies can also make a tribute flee. */
	public static final float FLEE_OUTNUMBERED_HEALTH_FRACTION = 0.85F;
	/** Number of nearby enemies that counts as being outnumbered. */
	public static final int FLEE_OUTNUMBERED_MIN_ENEMIES = 2;
	/** Distance (blocks) used to count enemies for the outnumbered check. */
	public static final double FLEE_OUTNUMBERED_RANGE = 10.0;
	/** Chance to start fleeing on each decision when badly hurt or outnumbered. */
	public static final double FLEE_CHANCE = 0.35;
	/** Ticks between flee decisions when a tribute stays and fights instead. */
	public static final int FLEE_DECISION_INTERVAL_TICKS = 25;
	/** Ticks before a tribute can choose to flee again after a flee ends. */
	public static final int FLEE_COOLDOWN_TICKS = 120;
	/** Shortest flee run, in ticks. */
	public static final int FLEE_MIN_TICKS = 70;
	/** Longest flee run, in ticks. */
	public static final int FLEE_MAX_TICKS = 150;
	/** How far (blocks) a fleeing tribute runs from its threat on each leg. */
	public static final double FLEE_DISTANCE = 14.0;
	/** Ticks between new flee run points. */
	public static final int FLEE_REPATH_TICKS = 8;
	/** Chance to choose to chase a fleeing target when one is noticed. */
	public static final double CHASE_CHANCE = 0.55;
	/** Ticks before a tribute that did not chase rolls again while the target keeps fleeing. */
	public static final int CHASE_RETRY_TICKS = 30;
	/** Shortest chase, in ticks. */
	public static final int CHASE_MIN_TICKS = 80;
	/** Longest chase, in ticks. */
	public static final int CHASE_MAX_TICKS = 180;
	/** A chaser gives up when the target gets farther than this (blocks). */
	public static final double CHASE_MAX_RANGE = 80.0;
	/** Ticks between checks to give up a chase early. */
	public static final int CHASE_GIVE_UP_CHECK_TICKS = 25;
	/** Chance to stop a chase early when the target is far or out of sight. */
	public static final double CHASE_GIVE_UP_CHANCE = 0.22;
	/** Ticks a chaser ignores a target after giving up or losing it, before it can target it again. */
	public static final int CHASE_GIVE_UP_IGNORE_TICKS = 60;

	// Tribute chat and death sound
	/** Master switch for tribute chat lines. */
	public static final boolean CHAT_ENABLED = true;
	/** Minimum ticks between normal chat lines from the same tribute. */
	public static final int CHAT_COOLDOWN_TICKS = 100;
	/** Chance that a normal chat event produces a line. */
	public static final double CHAT_LINE_CHANCE = 0.35;
	/** Chance that a dying tribute says a last line. */
	public static final double CHAT_DEATH_CHANCE = 0.75;
	/** Volume of the death cannon. Above 1 it widens the audible range of the sky boom. */
	public static final float CANON_SOUND_VOLUME = 5.0F;
	/** Pitch of the cannon sound played when a tribute dies. */
	public static final float CANON_SOUND_PITCH = 0.75F;
	/** Horizontal blocks toward the death where the sky cannon is placed for each player. */
	public static final double CANON_SKY_HORIZONTAL_DISTANCE = 22.0D;
	/** Blocks above each player's eyes where the sky cannon is placed. */
	public static final double CANON_SKY_HEIGHT = 28.0D;
	/** Base movement speed of a tribute. Normal mob speed; path multipliers set the real pace. */
	public static final double TRIBUTE_MOVEMENT_SPEED = 0.25;
	/**
	 * Path speed multiplier for walking (about 2.8 blocks/s on a flat floor). Walking is rare:
	 * it is used for patrols when few tributes remain, and while sneaking.
	 */
	public static final double TRIBUTE_WALK_SPEED = 0.9;
	/**
	 * Path speed multiplier for running (about 5.5 blocks/s with the sprinting bonus, close to a
	 * sprinting player at 5.6 blocks/s, never faster). Looting, combat, retreats, fleeing and
	 * chases all use this.
	 */
	public static final double TRIBUTE_RUN_SPEED = 1.1;

	// Sneaking and stealth. A sneaking target is much harder to notice; sneaking works best
	// against a tribute that is alone or just got away from being hunted.
	/** Target detection range while sneaking is multiplied by this value (0..1). */
	public static final double SNEAK_DETECTION_RANGE_FACTOR = 0.35;
	/** Extra range reduction when the looking tribute is alone. */
	public static final double SNEAK_ALONE_RANGE_FACTOR = 0.6;
	/** Inside this distance a sneaking target is always noticed, even while a tribute is looting. */
	public static final double SNEAK_ALWAYS_NOTICE_DISTANCE = 4.0;
	/** Inside this close range a sneaking target gets at least SNEAK_CLOSE_NOTICE_CHANCE per scan. */
	public static final double SNEAK_CLOSE_DISTANCE = 6.0;
	/** Minimum notice chance per scan for a sneaking target inside the close range. */
	public static final double SNEAK_CLOSE_NOTICE_CHANCE = 0.35;
	/** Chance per target scan to notice a sneaking target inside the reduced range. */
	public static final double SNEAK_NOTICE_CHANCE = 0.15;
	/** Notice chance per scan when the looking tribute is alone. */
	public static final double SNEAK_ALONE_NOTICE_CHANCE = 0.06;
	/** Notice chance per scan when the looking tribute just fled or gave up a chase. */
	public static final double SNEAK_ESCAPED_NOTICE_CHANCE = 0.04;
	/** A tribute counts as alone when no other active tribute is within this distance (blocks). */
	public static final double SNEAK_LONE_RANGE = 20.0;
	/** Shortest time an NPC sneaks after escaping a fight, in ticks. */
	public static final int SNEAK_AFTER_FLEE_MIN_TICKS = 80;
	/** Longest time an NPC sneaks after escaping a fight, in ticks. */
	public static final int SNEAK_AFTER_FLEE_MAX_TICKS = 160;
	/** Walking speed multiplier while an NPC sneaks. */
	public static final double SNEAK_SPEED_FACTOR = 0.7;

	// Patrolling and searching for enemies when few tributes remain.
	/** Patrolling can start when at most this many active NPC tributes remain. */
	public static final int PATROL_MAX_REMAINING_TRIBUTES = 6;
	/** Chance to start a patrol on each patrol decision while few tributes remain. */
	public static final double PATROL_CHANCE = 0.5;
	/** Ticks between patrol start decisions while a tribute has no target. */
	public static final int PATROL_DECISION_INTERVAL_TICKS = 100;
	/** Shortest patrol, in ticks. */
	public static final int PATROL_MIN_TICKS = 180;
	/** Longest patrol, in ticks. */
	public static final int PATROL_MAX_TICKS = 360;
	/** Chance that a patrolling tribute sneaks while it searches. */
	public static final double PATROL_SNEAK_CHANCE = 0.35;
	/** Minimum distance of a random patrol point from the arena center (blocks). */
	public static final double PATROL_MIN_RADIUS = 8.0;
	/** A patrolling tribute moves at walking speed. */
	public static final double PATROL_SPEED = 1.0;

	// Exploring the whole arena (early and late match) so tributes spread out.
	/** Chance per explore decision to start walking to a random point in the arena. */
	public static final double EXPLORE_CHANCE = 0.45;
	/** Ticks between explore decisions while idle. */
	public static final int EXPLORE_DECISION_INTERVAL_TICKS = 80;
	/** Inner share of the roam radius for an explore point. */
	public static final double EXPLORE_MIN_RADIUS_SHARE = 0.25;
	/** Shortest explore walk, in ticks. */
	public static final int EXPLORE_MIN_TICKS = 160;
	/** Longest explore walk, in ticks. */
	public static final int EXPLORE_MAX_TICKS = 900;
	/** Fastest walking pace used to estimate an explore walk time (blocks/second). */
	public static final double EXPLORE_BLOCKS_PER_SECOND = 3.5;
	/** Explore trips get this much extra time for hills and obstacles. */
	public static final double EXPLORE_TIME_FACTOR = 1.35;
	/** Walking speed factor for exploring tributes. */
	public static final double EXPLORE_SPEED = 1.0;
	/** Distance (blocks) between path waypoints when a tribute travels across the arena. */
	public static final double ROAM_WAYPOINT_STEP = 24.0;
	/** Walking pace estimate (blocks/second) for timing a territory trip. */
	public static final double ROAM_TRIP_BLOCKS_PER_SECOND = 4.5;
	/** Extra territory time for the walk there is capped at this many ticks. */
	public static final int TERRITORY_TRAVEL_TICKS_CAP = 1200;
	/** Minimum gap (blocks) between a roam point and the edge of the roam radius. */
	public static final double ROAM_EDGE_GAP = 6.0;

	// Outskirts patrol after the first loot run (some tributes hide out deep in the wild).
	/** Chance that a tribute goes deep into the outskirts after its first loot run. */
	public static final double OUTSKIRT_CHANCE = 0.35;
	/** Minimum successful loot pickups before a tribute can choose the outskirts patrol. */
	public static final int OUTSKIRT_MIN_LOOT_ACTIONS = 1;
	/** Inner share of the roam radius for the deep outskirts anchor. */
	public static final double OUTSKIRT_ANCHOR_MIN_SHARE = 0.50;
	/** Outer share of the roam radius for the deep outskirts anchor. */
	public static final double OUTSKIRT_ANCHOR_MAX_SHARE = 0.72;
	/** Distance (blocks) at which a tribute counts as arrived at its outskirts anchor. */
	public static final double OUTSKIRT_ARRIVE_DISTANCE = 4.0;
	/** Smallest patrol distance around the outskirts anchor (blocks). */
	public static final double OUTSKIRT_PATROL_RADIUS_MIN = 4.0;
	/** Largest patrol distance around the outskirts anchor (blocks). */
	public static final double OUTSKIRT_PATROL_RADIUS_MAX = 12.0;
	/** Ticks a tribute tries to reach one local patrol point before it picks a new one. */
	public static final int OUTSKIRT_PATROL_TIMEOUT_TICKS = 120;
	/** Ticks between checks that an outskirts trip is still making progress. */
	public static final int OUTSKIRT_PROGRESS_CHECK_TICKS = 40;
	/** Stuck checks before the tribute gives up the outskirts patrol and explores normally. */
	public static final int OUTSKIRT_MAX_STUCK_CHECKS = 5;
	/** While hiding in the outskirts, a tribute only fights enemies this close (blocks). */
	public static final double OUTSKIRT_ENGAGE_RANGE = 10.0;
	/** Short pathfinding waypoint step (blocks) used to run and patrol through the woods. */
	public static final double OUTSKIRT_WAYPOINT_STEP = 8.0;
	/** Ticks between path updates while running to the outskirt anchor or patrolling there. */
	public static final int OUTSKIRT_REPATH_TICKS = 10;

	// Rare bloodbath hide at the start of a match.
	/** Chance that a tribute skips the Cornucopia rush and hides deep in the woods until it is calm. */
	public static final double BLOODBATH_HIDE_CHANCE = 0.12;
	/** Minimum ticks a hiding tribute waits before it thinks about returning to loot. */
	public static final int BLOODBATH_HIDE_MIN_TICKS = 140;
	/** Maximum ticks a hiding tribute waits before it returns to loot anyway. */
	public static final int BLOODBATH_HIDE_MAX_TICKS = 600;
	/** Ticks without an elimination before the hiding tribute treats the bloodbath as over. */
	public static final int BLOODBATH_QUIET_TICKS = 80;
	/** Active tribute count at which the bloodbath counts as over right away. */
	public static final int BLOODBATH_RETURN_ACTIVE_COUNT = 8;
	/** Ticks between active-tribute checks while hiding. */
	public static final int BLOODBATH_COUNT_CHECK_TICKS = 20;
	/** Ticks between movement progress checks while running to the hide spot. */
	public static final int BLOODBATH_PROGRESS_CHECK_TICKS = 40;
	/** Stuck checks before a hiding tribute gives up the hide spot and returns to loot. */
	public static final int BLOODBATH_MAX_STUCK_CHECKS = 5;
	/** Short pathfinding waypoint step (blocks) used to run to the hide spot. */
	public static final double BLOODBATH_WAYPOINT_STEP = 8.0;
	/** Ticks between path updates while running to the hide spot. */
	public static final int BLOODBATH_REPATH_TICKS = 10;
	/** Distance (blocks) at which a tribute counts as arrived at its hide spot. */
	public static final double BLOODBATH_ARRIVE_DISTANCE = 4.0;

	// Temporary territory control, including the Cornucopia.
	/** Ticks between decisions to take over an area. */
	public static final int TERRITORY_DECISION_INTERVAL_TICKS = 100;
	/** Chance per decision to claim an area while fighting without a territory. */
	public static final double TERRITORY_CHANCE = 0.35;
	/** Shortest time a territory is held, in ticks. */
	public static final int TERRITORY_MIN_TICKS = 300;
	/** Longest time a territory is held, in ticks. */
	public static final int TERRITORY_MAX_TICKS = 700;
	/** Chance that the claimed area is the Cornucopia. */
	public static final double TERRITORY_CORNUCOPIA_CHANCE = 0.15;
	/** Inner share of the roam radius where a non-Cornucopia territory may sit. */
	public static final double TERRITORY_MIN_RADIUS_SHARE = 0.30;
	/** Radius around the arena center that counts as the Cornucopia area (blocks). */
	public static final double TERRITORY_CORNUCOPIA_RADIUS = 12.0;
	/** Radius of a claimed area away from the center (blocks). */
	public static final double TERRITORY_AREA_RADIUS = 10.0;
	/** A holder also engages enemies this far outside its territory (blocks). */
	public static final double TERRITORY_ENGAGE_MARGIN = 3.0;
	/** Chance that an allied tribute joins its ally's territory. */
	public static final double TERRITORY_ALLY_SHARE_CHANCE = 0.6;
	/** Allies farther than this (blocks) do not join the territory. */
	public static final double TERRITORY_ALLY_RANGE = 24.0;
	public static final double TRIBUTE_MAX_HEALTH = 20.0;
	public static final double TRIBUTE_BASE_ATTACK_DAMAGE = 2.0;
	/** How often (in ticks) a fighting tribute looks for a new target. Kept low so tributes react fast. */
	public static final int TARGET_SCAN_INTERVAL_TICKS = 4;
	/** Maximum distance at which a tribute notices an enemy. */
	public static final double TARGET_RANGE = 48.0;
	/** Pathfinding reach of a tribute, so it can walk far across the natural arena. */
	public static final double TRIBUTE_FOLLOW_RANGE = 128.0D;
	/** Melee attack reach in blocks. */
	public static final double MELEE_REACH = 3.0;
	public static final double BOW_MIN_RANGE = 5.0;
	public static final double BOW_MAX_RANGE = 24.0;
	/** Ticks a tribute holds and aims a drawn bow before it fires (20 ticks = 1 second). */
	public static final int BOW_DRAW_TICKS = 20;
	public static final int BOW_COOLDOWN_TICKS = 45;
	public static final float ARROW_SPEED = 1.6F;
	public static final double ARROW_BASE_DAMAGE = 3.5;

	// Looting
	public static final int LOOT_INTERVAL_TICKS = 7;
	/** Extra ticks before the next loot action after taking an armor piece, so putting armor on is a little slower. */
	public static final int ARMOR_EQUIP_EXTRA_TICKS = 6;
	/** A tribute leaves the chests after this many successful pickups. */
	public static final int MAX_LOOT_ACTIONS = 8;
	public static final double LOOT_REACH_SQR = 3.2 * 3.2;
	/** Safety valve for one looting trip. Bigger arenas and outer structures make chest walks longer. */
	public static final int LOOT_PHASE_TIMEOUT_TICKS = 1000;
	/** Ticks a fighting armed tribute waits before it goes back to chests to look for better loot. */
	public static final int LOOT_SEARCH_INTERVAL_TICKS = 200;
	/** Short delay before a weaponless tribute goes back to the chests, so it does not punch unarmed. */
	public static final int LOOT_SEARCH_UNARMED_DELAY_TICKS = 20;
	/** Chance per search while armed to go to an outer structure chest in the natural ring. */
	public static final double LOOT_OUTER_SEARCH_CHANCE = 0.35;
	/** Chance that a tribute skips the Cornucopia rush and runs to an outer chest first. */
	public static final double LOOT_OUTER_START_CHANCE = 0.35;
	/** Ticks without getting closer before a chest is skipped for the rest of that looting trip. */
	public static final int LOOT_STUCK_TICKS = 40;
	public static final int LOOT_REPATH_INTERVAL_TICKS = 10;
	/** A tribute stops taking arrows once it carries this many. */
	public static final int ARROW_STACK_GOAL = 24;

	// Healing from supplies
	public static final float HEAL_THRESHOLD = 14.0F;
	public static final int HEAL_COOLDOWN_TICKS = 50;
	/** Short wait before rolling again when a timed heal could not start. */
	public static final int HEAL_DECISION_INTERVAL_TICKS = 25;
	public static final float POTION_HEAL = 6.0F;
	public static final float GOLDEN_APPLE_HEAL = 5.0F;
	public static final float FOOD_HEAL = 3.5F;
	/** Immediate healing from one bandage (8 health = 4 hearts). */
	public static final float BANDAGE_HEAL = 8.0F;
	/** Ticks of slow Regeneration after a bandage finishes (200 ticks = 10 seconds). */
	public static final int BANDAGE_REGEN_TICKS = 200;
	public static final int BANDAGE_REGEN_AMPLIFIER = 0;
	public static final int BANDAGE_STACK_SIZE = 16;
	/** Ticks an NPC must stand still using a healing item before its effect applies. */
	public static final int POTION_USE_TICKS = 32;
	public static final int GOLDEN_APPLE_USE_TICKS = 32;
	public static final int FOOD_USE_TICKS = 32;
	/** Bandages take 4 seconds (80 ticks) to use. */
	public static final int BANDAGE_USE_TICKS = 80;

	// Melee knockback
	public static final double MELEE_KNOCKBACK = 0.45;
	public static final double MELEE_KNOCKBACK_Y = 0.25;

	// Base fist damage and attack cooldowns (ticks between hits)
	public static final double FIST_DAMAGE = 1.5;
	public static final int FIST_COOLDOWN_TICKS = 10;
	public static final int SWORD_COOLDOWN_TICKS = 16;
	public static final int AXE_COOLDOWN_TICKS = 24;

	// ---------------------------------------------------------------------
	// Tribute names and name colors (index 0 is the first NPC, index 23 the last)
	// ---------------------------------------------------------------------

	public static final String[] TRIBUTE_NAMES = {
			"Astra", "Bram", "Cinder", "Dax", "Echo", "Flint", "Gale", "Hazel",
			"Ivo", "Juniper", "Kestrel", "Lark", "Moss", "Nyx", "Onyx", "Piper",
			"Quill", "Rook", "Sable", "Thorn", "Uma", "Vale", "Wren", "Yarrow"
	};

	/**
	 * Tribute names for the 74th Hunger Games preset. The named tributes from the 74th Games come
	 * first, then the tributes the book does not name are labeled by district and gender.
	 */
	public static final String[] HUNGER_GAMES_TRIBUTE_NAMES = {
			"Katniss Everdeen", "Peeta Mellark", "Rue", "Thresh", "Cato", "Clove", "Marvel", "Glimmer",
			"Foxface", "District 3 Girl", "District 3 Boy", "District 4 Girl", "District 4 Boy",
			"District 5 Boy", "District 6 Girl", "District 6 Boy", "District 7 Girl", "District 7 Boy",
			"District 8 Girl", "District 8 Boy", "District 9 Girl", "District 9 Boy", "District 10 Girl", "District 10 Boy"
	};

	private static final ChatFormatting[] TRIBUTE_COLOR_PALETTE = {
			ChatFormatting.AQUA, ChatFormatting.RED, ChatFormatting.GOLD, ChatFormatting.GREEN,
			ChatFormatting.LIGHT_PURPLE, ChatFormatting.YELLOW, ChatFormatting.BLUE, ChatFormatting.DARK_AQUA,
			ChatFormatting.DARK_PURPLE, ChatFormatting.DARK_GREEN
	};

	public static ChatFormatting colorForTribute(int nameIndex) {
		return TRIBUTE_COLOR_PALETTE[Math.floorMod(nameIndex, TRIBUTE_COLOR_PALETTE.length)];
	}

	public static String nameForTribute(int nameIndex) {
		return nameForTribute(nameIndex, false);
	}

	public static String nameForTribute(int nameIndex, boolean hungerGamesNames) {
		String[] names = hungerGamesNames ? HUNGER_GAMES_TRIBUTE_NAMES : TRIBUTE_NAMES;
		return names[Math.floorMod(nameIndex, names.length)];
	}

	// ---------------------------------------------------------------------
	// Weapons. Values are simplified for readable, tunable combat.
	// ---------------------------------------------------------------------

	private static final Map<Item, Double> WEAPON_DAMAGE = new HashMap<>(Map.ofEntries(
			Map.entry(Items.WOODEN_SWORD, 3.5),
			Map.entry(Items.GOLDEN_SWORD, 3.5),
			Map.entry(Items.STONE_SWORD, 4.5),
			Map.entry(Items.IRON_SWORD, 5.5),
			Map.entry(Items.DIAMOND_SWORD, 6.5),
			Map.entry(Items.NETHERITE_SWORD, 7.5),
			Map.entry(Items.WOODEN_AXE, 5.0),
			Map.entry(Items.GOLDEN_AXE, 5.0),
			Map.entry(Items.STONE_AXE, 6.0),
			Map.entry(Items.IRON_AXE, 7.0),
			Map.entry(Items.DIAMOND_AXE, 8.0),
			Map.entry(Items.NETHERITE_AXE, 9.0)
	));

	private static final Map<Item, Integer> CUSTOM_MELEE_COOLDOWNS = new HashMap<>();
	private static final Map<Item, Double> CUSTOM_MELEE_REACH = new HashMap<>();

	/**
	 * Adds a mod melee weapon to the damage, cooldown and reach tables.
	 * Called by {@code ModItems.register()} during mod init.
	 */
	public static void registerCustomMeleeWeapon(Item item, double damage, int cooldownTicks, double reach) {
		WEAPON_DAMAGE.put(item, damage);
		CUSTOM_MELEE_COOLDOWNS.put(item, cooldownTicks);
		CUSTOM_MELEE_REACH.put(item, reach);
	}

	private static final Set<Item> AXES = Set.of(
			Items.WOODEN_AXE, Items.GOLDEN_AXE, Items.STONE_AXE,
			Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE
	);

	public static boolean isMeleeWeapon(ItemStack stack) {
		return !stack.isEmpty() && WEAPON_DAMAGE.containsKey(stack.getItem());
	}

	public static double meleeDamage(ItemStack stack) {
		if (stack.isEmpty()) {
			return FIST_DAMAGE;
		}
		return WEAPON_DAMAGE.getOrDefault(stack.getItem(), FIST_DAMAGE);
	}

	public static int meleeCooldownTicks(ItemStack stack) {
		if (stack.isEmpty()) {
			return FIST_COOLDOWN_TICKS;
		}
		Item item = stack.getItem();
		Integer custom = CUSTOM_MELEE_COOLDOWNS.get(item);
		if (custom != null) {
			return custom;
		}
		if (AXES.contains(item)) {
			return AXE_COOLDOWN_TICKS;
		}
		return WEAPON_DAMAGE.containsKey(item) ? SWORD_COOLDOWN_TICKS : FIST_COOLDOWN_TICKS;
	}

	/** Melee reach for the held weapon in blocks. Spears and scythes reach farther. */
	public static double meleeReach(ItemStack stack) {
		if (!stack.isEmpty()) {
			return CUSTOM_MELEE_REACH.getOrDefault(stack.getItem(), MELEE_REACH);
		}
		return MELEE_REACH;
	}

	// ---------------------------------------------------------------------
	// Loot table. Add or remove LootEntry rows to change what chests contain.
	// ---------------------------------------------------------------------

	/**
	 * One row in a loot table.
	 *
	 * @param weight   relative chance of this row being picked
	 * @param minCount minimum stack size
	 * @param maxCount maximum stack size
	 * @param item     supplies a fresh stack (count 1); count is applied on roll
	 */
	public record LootEntry(String id, int weight, int minCount, int maxCount, Supplier<ItemStack> item) {
		public ItemStack create(RandomSource random) {
			ItemStack stack = item.get().copy();
			int count = Mth.nextInt(random, Math.min(minCount, maxCount), Math.max(minCount, maxCount));
			stack.setCount(Math.max(1, Math.min(count, stack.getMaxStackSize())));
			return stack;
		}
	}

	private static LootEntry entry(String id, int weight, Item item) {
		return entry(id, weight, 1, 1, item);
	}

	private static LootEntry entry(String id, int weight, int minCount, int maxCount, Item item) {
		return new LootEntry(id, weight, minCount, maxCount, () -> new ItemStack(item));
	}

	/**
	 * Like {@link #entry}, but looks up the item only when rolled. This keeps custom-item
	 * classes from loading until the game is ready to create item stacks.
	 */
	private static LootEntry lazyEntry(String id, int weight, int minCount, int maxCount, Supplier<Item> item) {
		return new LootEntry(id, weight, minCount, maxCount, () -> new ItemStack(item.get()));
	}

	private static LootEntry potion(String id, int weight, net.minecraft.core.Holder<net.minecraft.world.item.alchemy.Potion> potion) {
		return new LootEntry(id, weight, 1, 1, () -> PotionContents.createItemStack(Items.POTION, potion));
	}

	// Diamond gear is rare: most weapon and armor rolls give wood, stone, leather, gold, chain or iron.
	public static final List<LootEntry> WEAPON_LOOT = List.of(
			entry("wooden_sword", 22, Items.WOODEN_SWORD),
			entry("stone_sword", 26, Items.STONE_SWORD),
			entry("iron_sword", 18, Items.IRON_SWORD),
			entry("diamond_sword", 1, Items.DIAMOND_SWORD),
			entry("wooden_axe", 8, Items.WOODEN_AXE),
			entry("stone_axe", 10, Items.STONE_AXE),
			entry("iron_axe", 5, Items.IRON_AXE),
			lazyEntry("machete", 26, 1, 1, () -> ModItems.MACHETE),
			lazyEntry("spear", 24, 1, 1, () -> ModItems.SPEAR),
			lazyEntry("scythe", 10, 1, 1, () -> ModItems.SCYTHE),
			lazyEntry("throwing_knife", 32, 2, 4, () -> ModItems.THROWING_KNIFE),
			entry("bow", 22, Items.BOW)
	);

	/** Richer, weapon-heavy loot table used only inside a hollow Cornucopia. */
	public static final List<LootEntry> INNER_WEAPON_LOOT = List.of(
			entry("wooden_sword", 8, Items.WOODEN_SWORD),
			entry("stone_sword", 12, Items.STONE_SWORD),
			entry("iron_sword", 16, Items.IRON_SWORD),
			entry("diamond_sword", 2, Items.DIAMOND_SWORD),
			entry("wooden_axe", 3, Items.WOODEN_AXE),
			entry("stone_axe", 5, Items.STONE_AXE),
			entry("iron_axe", 5, Items.IRON_AXE),
			lazyEntry("machete", 55, 1, 1, () -> ModItems.MACHETE),
			lazyEntry("spear", 50, 1, 1, () -> ModItems.SPEAR),
			lazyEntry("scythe", 28, 1, 1, () -> ModItems.SCYTHE),
			lazyEntry("throwing_knife", 65, 2, 4, () -> ModItems.THROWING_KNIFE),
			entry("bow", 20, Items.BOW)
	);

	public static final List<LootEntry> ARMOR_LOOT = List.of(
			entry("leather_helmet", 18, Items.LEATHER_HELMET),
			entry("leather_chestplate", 18, Items.LEATHER_CHESTPLATE),
			entry("leather_leggings", 18, Items.LEATHER_LEGGINGS),
			entry("leather_boots", 18, Items.LEATHER_BOOTS),
			entry("golden_helmet", 12, Items.GOLDEN_HELMET),
			entry("golden_chestplate", 12, Items.GOLDEN_CHESTPLATE),
			entry("golden_leggings", 12, Items.GOLDEN_LEGGINGS),
			entry("golden_boots", 12, Items.GOLDEN_BOOTS),
			entry("chainmail_helmet", 14, Items.CHAINMAIL_HELMET),
			entry("chainmail_chestplate", 14, Items.CHAINMAIL_CHESTPLATE),
			entry("chainmail_leggings", 14, Items.CHAINMAIL_LEGGINGS),
			entry("chainmail_boots", 14, Items.CHAINMAIL_BOOTS),
			entry("iron_helmet", 8, Items.IRON_HELMET),
			entry("iron_chestplate", 8, Items.IRON_CHESTPLATE),
			entry("iron_leggings", 8, Items.IRON_LEGGINGS),
			entry("iron_boots", 8, Items.IRON_BOOTS),
			entry("diamond_helmet", 1, Items.DIAMOND_HELMET),
			entry("diamond_chestplate", 1, Items.DIAMOND_CHESTPLATE),
			entry("diamond_leggings", 1, Items.DIAMOND_LEGGINGS),
			entry("diamond_boots", 1, Items.DIAMOND_BOOTS)
	);

	public static final List<LootEntry> SUPPLY_LOOT = List.of(
			entry("cooked_beef", 20, 2, 4, Items.COOKED_BEEF),
			entry("bread", 18, 2, 4, Items.BREAD),
			entry("cooked_porkchop", 14, 2, 3, Items.COOKED_PORKCHOP),
			entry("baked_potato", 12, 2, 4, Items.BAKED_POTATO),
			entry("golden_apple", 10, 1, 1, Items.GOLDEN_APPLE),
			lazyEntry("bandage", 18, 1, 2, () -> ModItems.BANDAGE),
			entry("arrows", 26, 6, 12, Items.ARROW),
			potion("healing_potion", 14, Potions.HEALING),
			potion("strong_healing_potion", 4, Potions.STRONG_HEALING)
	);
}
