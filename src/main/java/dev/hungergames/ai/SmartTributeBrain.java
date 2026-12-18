package dev.hungergames.ai;

import dev.hungergames.arena.ArenaCenterBuilder;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.config.WeaponConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Smarter tribute AI (id {@code hungergames:smart}).
 *
 * <p>Features:</p>
 * <ul>
 *   <li><b>Target choice:</b> scores enemies by distance, health and stickiness, and retaliates
 *       against whoever hit it last.</li>
 *   <li><b>Bow spacing:</b> keeps a safe distance with a bow, backs away when an enemy closes in,
 *       and falls back to melee only when cornered or out of arrows.</li>
 *   <li><b>Retreat to heal:</b> when badly hurt it runs to a safe spot away from its enemy,
 *       then uses a potion, golden apple or food before rejoining the fight.</li>
 *   <li><b>Trap avoidance:</b> checks the ground ahead for lava, fire, magma, campfires, powder snow,
 *       cacti, berry bushes, cobwebs and deep drops, and sidesteps to safe ground.</li>
 *   <li><b>Throwing knives:</b> throws carried knives at enemies at medium range.</li>
 *   <li><b>Duel breaks:</b> when two tributes have hurt each other a lot, both may back off,
 *       heal and then rejoin the fight later.</li>
 *   <li><b>Personalities:</b> every tribute picks a random personality at the start of a match,
 *       so nothing is fixed to the same tribute. Defensive tributes keep back from the Cornucopia,
 *       engage only at close range and heal sooner, but hunt the player when the player is the
 *       last enemy left. Team players sometimes form a short temporary alliance.</li>
 *   <li><b>Cornucopia avoidance:</b> some tributes randomly choose to grab loot and move away from
 *       the arena center before joining the fight.</li>
 *   <li><b>Fleeing:</b> a tribute that is badly hurt or outnumbered by a team may randomly choose
 *       to run away for a while, even without healing items.</li>
 *   <li><b>Chasing:</b> other tributes may randomly choose to chase a fleeing tribute or a running
 *       player for a while, then randomly stop as if they lost the target or got tired.</li>
 *   <li><b>Chat:</b> occasional in-character lines through {@link TributeChatter}.</li>
 * </ul>
 *
 * <p>All tunables live in {@link GamesConfig}. A brain is ticked on the server only while the
 * tribute is LOOTING or FIGHTING.</p>
 */
public final class SmartTributeBrain implements TributeBrain {
	/** How a tribute behaves in a fight. Chosen at random for each tribute at the start of a match. */
	public enum TributePersonality {
		/** Hunts enemies across the arena. */
		BOLD,
		/**
		 * Stays back from the Cornucopia, starts fights only with nearby enemies and heals sooner.
		 * Still hunts the player when the player is the last enemy left.
		 */
		DEFENSIVE,
		/** Sometimes forms a temporary alliance with a nearby tribute. */
		TEAM_PLAYER
	}

	/** Bow or melee decision for the current tick. */
	public enum CombatMode {
		BOW_KITE,
		MELEE
	}

	/** Movement with a bow, based on the distance to the enemy. */
	public enum KiteMove {
		BACK_AWAY,
		APPROACH,
		HOLD
	}

	// --- shared runtime state -------------------------------------------------------------
	@Nullable
	private LivingEntity target;
	@Nullable
	private LivingEntity recentAttacker;
	private int recentAttackerTicks;
	private int targetScanCooldown;
	private int attackCooldown;
	private int knifeCooldown;
	private int pathRetryCooldown;
	private int healCooldown;
	// --- per-tick combatant count cache ---------------------------------------------------
	private int cachedRemainingCombatants = 1;
	// --- stuck-target recovery -----------------------------------------------------------
	@Nullable
	private LivingEntity stuckTarget;
	private int stuckTargetAttempts;

	// --- loot search state ----------------------------------------------------------------
	private int lootSearchCooldown;
	private boolean seeksOuterChest;

	// --- per-tick cache -------------------------------------------------------------------
	private boolean lastEnemyComputed;
	private boolean lastEnemyCached;

	// --- retreat state --------------------------------------------------------------------
	private boolean retreating;
	@Nullable
	private Vec3 retreatPoint;
	private int retreatTicks;

	// --- trap avoidance state -------------------------------------------------------------
	private int sidestepTicks;
	private int trapCheckCooldown;

	// --- looting state --------------------------------------------------------------------
	@Nullable
	private BlockPos chestPos;
	private final Set<BlockPos> excludedChests = new HashSet<>();
	private int lootCooldown;
	private int lootActions;
	private int lootPhaseTicks;
	private int stuckTicks;
	private int lootThreatScanCooldown;
	private int chestCheckCooldown;
	private double lastChestDistSqr = Double.MAX_VALUE;

	// --- personality and alliance state ---------------------------------------------------
	@Nullable
	private TributePersonality personality;
	@Nullable
	private Boolean avoidsCenter;
	private boolean vacateChecked;
	private boolean vacating;
	private int vacateTicks;
	private int vacateRepathCooldown;
	@Nullable
	private UUID allyId;
	private int allianceScanCooldown;
	private int stayBackCooldown;

	// --- fleeing state --------------------------------------------------------------------
	private boolean fleeing;
	private int fleeTicks;
	private int fleeCooldown;
	private int fleeRepathCooldown;
	@Nullable
	private Vec3 fleePoint;

	// --- bloodthirst state ----------------------------------------------------------------
	/** True while the tribute is in a killing rush and will not back off, flee or retreat. */
	private boolean bloodthirsty;
	private int bloodthirstyTicks;
	private int bloodthirstyCooldown;
	private int bloodthirstyDecisionCooldown;

	// --- late-game hunt mood ----------------------------------------------------------------
	/** Ticks left in the current short hunt mood; 0 when the tribute acts normally. */
	private int huntMoodTicks;
	private int huntMoodCooldown;
	/** True when the current hunt mood makes the tribute leave its area or outskirt patrol. */
	private boolean huntAbandonsArea;

	// --- chasing state --------------------------------------------------------------------
	@Nullable
	private LivingEntity chaseTarget;
	private int chaseTicksRemaining;
	private int chaseCheckCooldown;
	private int chaseDecisionCooldown;
	@Nullable
	private LivingEntity chaseGiveUpTarget;
	private int chaseGiveUpTicks;

	// --- stealth, patrol and territory state ----------------------------------------------
	/** Remaining ticks this tribute sneaks (crouches and moves carefully). */
	private int sneakTicks;
	/** Remaining ticks of the current patrol; 0 when not patrolling. */
	private int patrolTicks;
	private int patrolRepathCooldown;
	@Nullable
	private Vec3 patrolPoint;
	private int patrolDecisionCooldown;
	private int territoryDecisionCooldown;

	// --- exploring the whole arena state --------------------------------------------------
	/** Remaining ticks of the current explore walk; 0 when not exploring. */
	private int exploreTicks;
	private int exploreRepathCooldown;
	@Nullable
	private Vec3 explorePoint;
	private int exploreDecisionCooldown;

	// --- outskirts patrol after the first loot run state ----------------------------------
	/** True once the tribute has rolled for the outskirt patrol (only rolled once per life). */
	private boolean outskirtRolled;
	/** True when looting was cut short by a threat, so the tribute is fighting, not leaving. */
	private boolean lootInterrupted;
	/** True while the tribute runs deep into the outskirts and patrols there. */
	private boolean outskirtMode;
	private boolean outskirtAtAnchor;
	@Nullable
	private Vec3 outskirtAnchor;
	@Nullable
	private Vec3 outskirtPoint;
	private int outskirtRepathCooldown;
	private int outskirtProgressCooldown;
	private int outskirtStuckChecks;
	private int outskirtPatrolWait;
	@Nullable
	private Vec3 lastOutskirtPos;

	// --- bloodbath hide at the start of the match ------------------------------------------
	private boolean bloodbathRolled;
	private boolean bloodbathHiding;
	private boolean bloodbathAtAnchor;
	@Nullable
	private Vec3 bloodbathAnchor;
	private int bloodbathRepathCooldown;
	private int bloodbathProgressCooldown;
	private int bloodbathStuckChecks;
	@Nullable
	private Vec3 lastBloodbathPos;
	private int bloodbathTicks;
	private int bloodbathCalmTicks;
	private int bloodbathCountCheckCooldown;
	private int bloodbathLastCount = -1;

	// ======================================================================================
	// Testable decision rules
	// ======================================================================================

	/** True when a tribute rolls the rare bloodbath hide instead of rushing the Cornucopia. */
	public static boolean shouldHideFromBloodbath(RandomSource random) {
		return random.nextDouble() < GamesConfig.BLOODBATH_HIDE_CHANCE;
	}

	/** True when a hiding tribute has waited long enough and the early bloodbath has calmed down. */
	public static boolean shouldReturnFromBloodbath(int hideTicks, int calmTicks, int activeTributes) {
		if (hideTicks < GamesConfig.BLOODBATH_HIDE_MIN_TICKS) {
			return false;
		}
		if (hideTicks >= GamesConfig.BLOODBATH_HIDE_MAX_TICKS) {
			return true;
		}
		if (activeTributes <= GamesConfig.BLOODBATH_RETURN_ACTIVE_COUNT) {
			return true;
		}
		return calmTicks >= GamesConfig.BLOODBATH_QUIET_TICKS;
	}

	/** True when a lake-arena tribute prefers swimming to a land spoke for the Cornucopia. */
	public static boolean shouldSwimToSpoke(RandomSource random) {
		return random.nextDouble() < GamesConfig.LAKE_SPOKE_ROUTE_CHANCE;
	}

	/** True when a tribute that just looted enough gear chooses the deep outskirt patrol. */
	public static boolean shouldGoOutskirtsAfterLoot(int lootActions, RandomSource random) {
		if (lootActions < GamesConfig.OUTSKIRT_MIN_LOOT_ACTIONS) {
			return false;
		}
		return random.nextDouble() < GamesConfig.OUTSKIRT_CHANCE;
	}

	/** Picks a random personality from the configured chances. */
	public static TributePersonality pickPersonality(RandomSource random) {
		double roll = random.nextDouble();
		if (roll < GamesConfig.PERSONALITY_BOLD_CHANCE) {
			return TributePersonality.BOLD;
		}
		if (roll < GamesConfig.PERSONALITY_BOLD_CHANCE + GamesConfig.PERSONALITY_DEFENSIVE_CHANCE) {
			return TributePersonality.DEFENSIVE;
		}
		return TributePersonality.TEAM_PLAYER;
	}

	/**
	 * True when a tribute should roll to flee: badly hurt, or hurt and near several enemies
	 * (for example, a team hurting one tribute).
	 */
	public static boolean shouldConsiderFlee(float health, float maxHealth, int nearbyEnemies) {
		if (maxHealth <= 0.0F) {
			return false;
		}
		float ratio = health / maxHealth;
		if (ratio <= GamesConfig.FLEE_HEALTH_FRACTION) {
			return true;
		}
		return nearbyEnemies >= GamesConfig.FLEE_OUTNUMBERED_MIN_ENEMIES
				&& ratio <= GamesConfig.FLEE_OUTNUMBERED_HEALTH_FRACTION;
	}

	/**
	 * Late-game pressure from 0 to 1. It is 0 while at least LATE_GAME_START_COMBATANTS
	 * combatants live, then rises as fewer remain, reaching 1 with one combatant left.
	 */
	public static double lateGamePressure(int remainingCombatants) {
		double span = Math.max(1.0D, GamesConfig.LATE_GAME_START_COMBATANTS - 1.0D);
		double pressure = (GamesConfig.LATE_GAME_START_COMBATANTS - (double) remainingCombatants) / span;
		return Mth.clamp(pressure, 0.0D, 1.0D);
	}

	/** Chance to start fleeing. It drops with fewer combatants but keeps a small floor. */
	public static double fleeChance(int remainingCombatants) {
		double pressure = lateGamePressure(remainingCombatants);
		double factor = 1.0D - pressure * (1.0D - GamesConfig.LATE_GAME_FLEE_FLOOR);
		return GamesConfig.FLEE_CHANCE * Mth.clamp(factor, GamesConfig.LATE_GAME_FLEE_FLOOR, 1.0D);
	}

	/**
	 * Chance to start an alliance. It drops sharply with fewer combatants, but never becomes
	 * impossible; a rare late truce can still form.
	 */
	public static double allianceChance(int remainingCombatants) {
		double pressure = lateGamePressure(remainingCombatants);
		if (pressure <= 0.0D) {
			return GamesConfig.ALLIANCE_CHANCE;
		}
		double span = Math.max(1.0D, GamesConfig.LATE_GAME_START_COMBATANTS - 2.0D);
		double t = Mth.clamp((remainingCombatants - 2.0D) / span, 0.0D, 1.0D);
		double scale = GamesConfig.LATE_GAME_ALLIANCE_FLOOR
				+ (1.0D - GamesConfig.LATE_GAME_ALLIANCE_FLOOR) * t * t;
		return GamesConfig.ALLIANCE_CHANCE * scale;
	}

	/** Chance per alliance check that an existing late-game alliance breaks apart. */
	public static double allianceBetrayalChance(int remainingCombatants) {
		return Mth.clamp(lateGamePressure(remainingCombatants)
				* GamesConfig.LATE_GAME_ALLIANCE_BETRAYAL_MAX_CHANCE, 0.0D, 1.0D);
	}

	/**
	 * Chance to roll a short hunt mood while late-game pressure is on. The chance rises as
	 * fewer combatants remain, varies by personality, and stays below 1 so no tribute hunts
	 * all the time.
	 */
	public static double lateGameHuntChance(int remainingCombatants, @Nullable TributePersonality personality) {
		double pressure = lateGamePressure(remainingCombatants);
		if (pressure <= 0.0D) {
			return 0.0D;
		}
		double chance = GamesConfig.LATE_GAME_HUNT_BASE_CHANCE
				+ pressure * (GamesConfig.LATE_GAME_HUNT_MAX_CHANCE - GamesConfig.LATE_GAME_HUNT_BASE_CHANCE);
		if (personality == TributePersonality.BOLD) {
			chance *= GamesConfig.LATE_GAME_HUNT_BOLD_FACTOR;
		} else if (personality == TributePersonality.DEFENSIVE) {
			chance *= GamesConfig.LATE_GAME_HUNT_DEFENSIVE_FACTOR;
		}
		return Mth.clamp(chance, 0.0D, 0.96D);
	}

	public static double lateGameHuntChance(int remainingCombatants) {
		return lateGameHuntChance(remainingCombatants, null);
	}

	/** Chance to claim a territory; reduced in the late game but still possible. */
	public static double territoryChance(int remainingCombatants) {
		double pressure = lateGamePressure(remainingCombatants);
		double factor = 1.0D - pressure * (1.0D - GamesConfig.LATE_GAME_TERRITORY_FLOOR);
		return GamesConfig.TERRITORY_CHANCE
				* Mth.clamp(factor, GamesConfig.LATE_GAME_TERRITORY_FLOOR, 1.0D);
	}

	/** Chance to chase a fleeing target. It rises with late-game pressure. */
	public static double chaseChance(int remainingCombatants) {
		return Math.min(0.9D, GamesConfig.CHASE_CHANCE
				+ lateGamePressure(remainingCombatants) * GamesConfig.LATE_GAME_CHASE_BONUS);
	}

	/** Chance to give up a chase early. It drops with late-game pressure. */
	public static double chaseGiveUpChance(int remainingCombatants) {
		double pressure = lateGamePressure(remainingCombatants);
		double factor = 1.0D - pressure * (1.0D - GamesConfig.LATE_GAME_CHASE_GIVE_UP_FACTOR);
		return Math.max(0.05D, GamesConfig.CHASE_GIVE_UP_CHANCE * factor);
	}

	/** Chance to turn bloodthirsty in a fight. A badly hurt target raises the chance. */
	public static double bloodthirstChance(float targetHealth, float targetMaxHealth) {
		return bloodthirstChance(targetHealth, targetMaxHealth, Integer.MAX_VALUE);
	}

	/** Late-game bloodthirst chance: more likely to go for the kill as fewer combatants remain. */
	public static double bloodthirstChance(float targetHealth, float targetMaxHealth, int remainingCombatants) {
		double chance = GamesConfig.BLOODTHIRSTY_CHANCE;
		if (targetMaxHealth > 0.0F
				&& targetHealth / targetMaxHealth <= GamesConfig.BLOODTHIRSTY_WOUNDED_HEALTH_FRACTION) {
			chance += GamesConfig.BLOODTHIRSTY_WOUNDED_BONUS;
		}
		chance += lateGamePressure(remainingCombatants) * GamesConfig.LATE_GAME_BLOODTHIRSTY_BONUS;
		return Math.max(0.0D, Math.min(1.0D, chance));
	}

	/** Pure rule: true when the bloodthirst roll succeeds. */
	public static boolean shouldBecomeBloodthirsty(float targetHealth, float targetMaxHealth, double roll) {
		return roll < bloodthirstChance(targetHealth, targetMaxHealth);
	}

	/** Decides whether the tribute should use its bow or melee this tick. */
	public static CombatMode chooseCombatMode(double dist, boolean hasBow, boolean holdingBow, boolean hasMelee) {
		if (hasBow) {
			if (holdingBow) {
				if (dist >= 3.5D || !hasMelee) {
					return CombatMode.BOW_KITE;
				}
			} else if (dist >= GamesConfig.BOW_MIN_RANGE && dist <= GamesConfig.BOW_MAX_RANGE) {
				return CombatMode.BOW_KITE;
			}
		}
		return CombatMode.MELEE;
	}

	/** Chooses the movement for a bow user from the distance to the enemy. */
	public static KiteMove kiteMove(double dist) {
		if (dist < GamesConfig.BOW_KITE_MIN_RANGE) {
			return KiteMove.BACK_AWAY;
		}
		if (dist > GamesConfig.BOW_KITE_MAX_RANGE) {
			return KiteMove.APPROACH;
		}
		return KiteMove.HOLD;
	}

	/** True when a hurt tribute should run away to use a healing supply. */
	public static boolean shouldRetreat(float health, float maxHealth, int healCooldown, boolean hasHealingItem, boolean defensive) {
		float threshold = Math.min(maxHealth,
				GamesConfig.HEAL_THRESHOLD + (defensive ? GamesConfig.DEFENSIVE_HEAL_THRESHOLD_BONUS : 0.0F));
		return health < threshold && healCooldown <= 0 && hasHealingItem;
	}

	/**
	 * Defensive tributes skip far enemies, except when the player is the last enemy left.
	 * Then they fight like anyone else so the match can finish.
	 */
	public static boolean canDefensiveEngage(boolean playerIsLastEnemy, double distSqr, double defensiveRangeSqr) {
		return playerIsLastEnemy || distSqr <= defensiveRangeSqr;
	}

	/**
	 * Finds a safe spot to step to when standing in a hazard or walking toward one.
	 *
	 * @return a safe standing position, or null when there is no trap to avoid
	 */
	@Nullable
	public static Vec3 findTrapEscape(BlockGetter level, Vec3 position, Vec3 motion) {
		BlockPos.MutableBlockPos feet = new BlockPos.MutableBlockPos(Mth.floor(position.x),
				Mth.floor(position.y), Mth.floor(position.z));
		boolean standingInHazard = TrapSensor.isHazard(level.getBlockState(feet));
		if (!standingInHazard) {
			feet.setY(feet.getY() - 1);
			standingInHazard = TrapSensor.isHazard(level.getBlockState(feet));
		}
		double motionSqr = motion.x * motion.x + motion.z * motion.z;
		boolean moving = motionSqr > 1.0E-4D;

		Vec3 dangerPoint;
		if (standingInHazard) {
			dangerPoint = position;
		} else if (moving) {
			double inv = 1.0D / Math.sqrt(motionSqr);
			double dirX = motion.x * inv;
			double dirZ = motion.z * inv;
			if (!TrapSensor.isTrapAhead(level, position, new Vec3(dirX, 0.0D, dirZ))) {
				return null;
			}
			dangerPoint = new Vec3(position.x + dirX * 2.0D, position.y, position.z + dirZ * 2.0D);
		} else {
			return null;
		}

		Vec3 safe = TrapSensor.findSafeSpotAway(level, position, dangerPoint, GamesConfig.TRAP_ESCAPE_DISTANCE);
		if (safe == null) {
			safe = TrapSensor.findSafeSpotAway(level, position, dangerPoint, 2.0D);
		}
		return safe;
	}

	// ======================================================================================
	// Brain callbacks
	// ======================================================================================

	@Override
	public void onStateChanged(TributeEntity tribute, TributeState from, TributeState to) {
		TributeBow.cancel(tribute);
		if (from == TributeState.COUNTDOWN || to == TributeState.DEAD) {
			huntMoodTicks = 0;
			huntMoodCooldown = 0;
			huntAbandonsArea = false;
		}
		if (from == TributeState.LOOTING || to == TributeState.DEAD) {
			TributeChests.close(tribute);
		}
		if (to == TributeState.LOOTING) {
			resetCombatState();
			tribute.setBloodthirsty(false);
			chestPos = null;
			// Keep chests that could not be reached excluded when coming back from a fight,
			// so a weaponless tribute does not loop on the same unreachable chest.
			if (from != TributeState.FIGHTING) {
				excludedChests.clear();
			}
			lootCooldown = 0;
			lootActions = 0;
			lootInterrupted = false;
			lootPhaseTicks = 0;
			lootThreatScanCooldown = 0;
			chestCheckCooldown = 0;
			stuckTicks = 0;
			lastChestDistSqr = Double.MAX_VALUE;
			if (from == TributeState.COUNTDOWN) {
				// Rarely a tribute skips the Cornucopia bloodbath, runs deep into the woods and waits.
				if (!bloodbathRolled) {
					bloodbathRolled = true;
					if (shouldHideFromBloodbath(tribute.getRandom())) {
						startBloodbathHide();
					}
				}
				// Some other tributes skip the Cornucopia rush and run straight into the natural ring.
				if (!bloodbathHiding
						&& tribute.getRandom().nextDouble() < GamesConfig.LOOT_OUTER_START_CHANCE) {
					seeksOuterChest = true;
				}
			}
		} else if (to == TributeState.FIGHTING) {
			boolean wasInterrupted = lootInterrupted;
			lootInterrupted = false;
			resetCombatState();
			tribute.setBloodthirsty(false);
			// A weaponless tribute goes back to the chests quickly. An armed tribute waits longer.
			lootSearchCooldown = TributeLootPolicy.needsLoot(tribute)
					? GamesConfig.LOOT_SEARCH_UNARMED_DELAY_TICKS
					: GamesConfig.LOOT_SEARCH_INTERVAL_TICKS;
			stayBackCooldown = 0;
			tribute.getNavigation().stop();
			tribute.setSprinting(false);
			// Hold the best melee weapon while closing distance. A bow stays in the pack until needed.
			if (!GamesConfig.isMeleeWeapon(tribute.getMainHandItem())) {
				tribute.equipBestMeleeFromPack();
			}
			// After the first real loot run, some tributes choose to run deep into the outskirts
			// and patrol there until they meet someone. This is rolled only once per tribute.
			if (!wasInterrupted && !outskirtRolled && from == TributeState.LOOTING
					&& !TributeLootPolicy.needsLoot(tribute)
					&& lootActions >= GamesConfig.OUTSKIRT_MIN_LOOT_ACTIONS) {
				outskirtRolled = true;
				if (shouldGoOutskirtsAfterLoot(lootActions, tribute.getRandom())) {
					outskirtMode = true;
					outskirtAnchor = null;
					outskirtPoint = null;
					outskirtAtAnchor = false;
					outskirtRepathCooldown = 0;
					TributeTerritories.remove(tribute);
				}
			}
			TributeChatter.fightLine(tribute);
		} else if (to == TributeState.DEAD) {
			lootInterrupted = false;
			resetCombatState();
			tribute.setBloodthirsty(false);
			bloodbathRolled = false;
			TributeFlees.remove(tribute);
			allyId = null;
			sneakTicks = 0;
			tribute.setShiftKeyDown(false);
			tribute.getNavigation().stop();
			tribute.setSprinting(false);
		}
	}

	private void resetCombatState() {
		target = null;
		targetScanCooldown = 0;
		attackCooldown = 0;
		knifeCooldown = 0;
		pathRetryCooldown = 0;
		healCooldown = 0;
		retreating = false;
		retreatPoint = null;
		retreatTicks = 0;
		sidestepTicks = 0;
		trapCheckCooldown = 0;
		fleeing = false;
		fleeTicks = 0;
		fleeCooldown = 0;
		fleeRepathCooldown = 0;
		fleePoint = null;
		bloodthirsty = false;
		bloodthirstyTicks = 0;
		bloodthirstyCooldown = 0;
		bloodthirstyDecisionCooldown = 0;
		chaseTarget = null;
		chaseTicksRemaining = 0;
		chaseCheckCooldown = 0;
		chaseDecisionCooldown = 0;
		chaseGiveUpTarget = null;
		chaseGiveUpTicks = 0;
		vacating = false;
		vacateChecked = false;
		vacateTicks = 0;
		vacateRepathCooldown = 0;
		patrolTicks = 0;
		patrolRepathCooldown = 0;
		patrolPoint = null;
		patrolDecisionCooldown = 0;
		territoryDecisionCooldown = 0;
		exploreTicks = 0;
		exploreRepathCooldown = 0;
		explorePoint = null;
		exploreDecisionCooldown = 0;
		outskirtMode = false;
		outskirtAtAnchor = false;
		outskirtAnchor = null;
		outskirtPoint = null;
		outskirtRepathCooldown = 0;
		outskirtProgressCooldown = 0;
		outskirtStuckChecks = 0;
		outskirtPatrolWait = 0;
		lastOutskirtPos = null;
		bloodbathHiding = false;
		bloodbathAtAnchor = false;
		bloodbathAnchor = null;
		bloodbathRepathCooldown = 0;
		bloodbathProgressCooldown = 0;
		bloodbathStuckChecks = 0;
		lastBloodbathPos = null;
		bloodbathTicks = 0;
		bloodbathCalmTicks = 0;
		bloodbathCountCheckCooldown = 0;
		bloodbathLastCount = -1;
		seeksOuterChest = false;
		lastEnemyComputed = false;
		lastEnemyCached = false;
		cachedRemainingCombatants = 1;
		stuckTarget = null;
		stuckTargetAttempts = 0;
	}

	@Override
	public void onAttackedBy(TributeEntity tribute, LivingEntity attacker) {
		if (!tribute.isAlive() || !tribute.getTributeState().isActive()) {
			return;
		}
		if (!TributeActions.isHostileTarget(tribute, attacker)) {
			return;
		}
		recentAttacker = attacker;
		recentAttackerTicks = 120;
		// Being hit interrupts sneaking. An armed tribute turns on its attacker immediately.
		// A weaponless tribute keeps looting for a weapon instead of punching with bare hands;
		// as soon as it picks up a weapon, the next threat scan starts the fight.
		sneakTicks = 0;
		tribute.setShiftKeyDown(false);
		if (bloodbathHiding) {
			stopBloodbathHide(tribute, false);
		}
		if (tribute.getTributeState() == TributeState.LOOTING && !TributeLootPolicy.needsLoot(tribute)) {
			lootInterrupted = true;
			tribute.setTributeState(TributeState.FIGHTING);
		}
		if (!bloodthirsty || target == null || !TributeActions.isHostileTarget(tribute, target)) {
			target = attacker;
		}
		targetScanCooldown = GamesConfig.TARGET_SCAN_INTERVAL_TICKS;
	}

	@Override
	public void tick(TributeEntity tribute, TributeContext context) {
		if (tribute.level().isClientSide() || !tribute.isAlive()) {
			return;
		}
		if (personality == null || avoidsCenter == null) {
			ensurePreferences(tribute);
		}
		lastEnemyComputed = false;
		cachedRemainingCombatants = TributeActions.countLivingCombatants(tribute, context);
		updateHuntMood(tribute);
		if (lootSearchCooldown > 0) {
			lootSearchCooldown--;
		}
		if (attackCooldown > 0) {
			attackCooldown--;
		}
		if (knifeCooldown > 0) {
			knifeCooldown--;
		}
		if (targetScanCooldown > 0) {
			targetScanCooldown--;
		}
		if (healCooldown > 0) {
			healCooldown--;
		}
		if (fleeCooldown > 0) {
			fleeCooldown--;
		}
		if (bloodthirstyCooldown > 0) {
			bloodthirstyCooldown--;
		}
		if (bloodthirstyDecisionCooldown > 0) {
			bloodthirstyDecisionCooldown--;
		}
		if (bloodthirsty) {
			bloodthirstyTicks--;
			if (bloodthirstyTicks <= 0) {
				stopBloodthirst(tribute);
			}
		}
		if (chaseDecisionCooldown > 0) {
			chaseDecisionCooldown--;
		}
		if (chaseGiveUpTicks > 0) {
			chaseGiveUpTicks--;
			if (chaseGiveUpTicks == 0) {
				chaseGiveUpTarget = null;
			}
		}
		if (allianceScanCooldown > 0) {
			allianceScanCooldown--;
		}
		if (stayBackCooldown > 0) {
			stayBackCooldown--;
		}
		if (recentAttackerTicks > 0) {
			recentAttackerTicks--;
			if (recentAttackerTicks == 0) {
				recentAttacker = null;
			}
		}
		if (patrolDecisionCooldown > 0) {
			patrolDecisionCooldown--;
		}
		if (territoryDecisionCooldown > 0) {
			territoryDecisionCooldown--;
		}
		if (exploreDecisionCooldown > 0) {
			exploreDecisionCooldown--;
		}
		if (sneakTicks > 0) {
			sneakTicks--;
			if (sneakTicks == 0) {
				tribute.setShiftKeyDown(false);
			}
		}
		if (tribute.consumeMovementStuck()) {
			recoverFromMovementStuck(tribute);
		}
		updateAlliance(tribute, context);
		switch (tribute.getTributeState()) {
			case LOOTING -> tickLooting(tribute, context);
			case FIGHTING -> tickFighting(tribute, context);
			default -> {
			}
		}
	}

	/**
	 * Recovers after the movement watchdog found no progress: clears path cooldowns, picks
	 * fresh patrol or explore points, and ignores a combat target that cannot be reached.
	 */
	private void recoverFromMovementStuck(TributeEntity tribute) {
		pathRetryCooldown = 0;
		fleeRepathCooldown = 0;
		vacateRepathCooldown = 0;
		outskirtRepathCooldown = 0;
		bloodbathRepathCooldown = 0;
		patrolRepathCooldown = 0;
		exploreRepathCooldown = 0;
		sidestepTicks = 0;
		trapCheckCooldown = 0;
		if (fleeing) {
			fleePoint = null;
		}
		if (patrolTicks > 0) {
			patrolPoint = null;
		}
		if (exploreTicks > 0) {
			explorePoint = null;
		}
		if (outskirtMode && !outskirtAtAnchor) {
			outskirtAnchor = null;
			outskirtStuckChecks = 0;
			lastOutskirtPos = null;
		}
		if (bloodbathHiding && !bloodbathAtAnchor) {
			bloodbathAnchor = null;
			bloodbathStuckChecks = 0;
			lastBloodbathPos = null;
		}
		if (target == null || !TributeActions.isHostileTarget(tribute, target)) {
			stuckTarget = null;
			stuckTargetAttempts = 0;
			return;
		}
		if (target != stuckTarget) {
			stuckTarget = target;
			stuckTargetAttempts = 0;
		}
		// While swimming, retry longer before dropping a target so a brief snag does not
		// make a tribute give up a chase in a lake or river.
		int attemptsNeeded = tribute.isInWater()
				? GamesConfig.STUCK_TARGET_ATTEMPTS * 2
				: GamesConfig.STUCK_TARGET_ATTEMPTS;
		if (++stuckTargetAttempts < attemptsNeeded) {
			return;
		}
		LivingEntity failed = target;
		stuckTarget = null;
		stuckTargetAttempts = 0;
		chaseGiveUpTarget = failed;
		chaseGiveUpTicks = GamesConfig.STUCK_TARGET_IGNORE_TICKS;
		if (target == failed) {
			target = null;
		}
		if (chaseTarget == failed) {
			chaseTarget = null;
			chaseTicksRemaining = 0;
		}
		if (bloodthirsty) {
			stopBloodthirst(tribute);
		}
	}

	/** True when a path finished early after a successful move, so the next hop can start now. */
	private boolean idleRepathDue(TributeEntity tribute, int cooldown) {
		return cooldown > 0 && !tribute.hasActiveMovementPath() && tribute.isSprinting();
	}

	/** Current fight target, also read by an allied tribute that wants to help. */
	@Nullable
	public LivingEntity getCurrentTarget() {
		return target;
	}

	private TributePersonality personality(TributeEntity tribute) {
		ensurePersonality(tribute);
		return personality == null ? TributePersonality.BOLD : personality;
	}

	private void ensurePreferences(TributeEntity tribute) {
		ensurePersonality(tribute);
		if (avoidsCenter == null) {
			avoidsCenter = tribute.getRandom().nextDouble() < GamesConfig.CORN_VACATE_CHANCE;
		}
	}

	private void ensurePersonality(TributeEntity tribute) {
		if (personality == null) {
			personality = pickPersonality(tribute.getRandom());
		}
	}

	private boolean avoidsCenter(TributeEntity tribute) {
		ensurePreferences(tribute);
		return avoidsCenter != null && avoidsCenter;
	}

	private float healThreshold(TributeEntity tribute) {
		float bonus = personality(tribute) == TributePersonality.DEFENSIVE
				? GamesConfig.DEFENSIVE_HEAL_THRESHOLD_BONUS : 0.0F;
		return Math.min(tribute.getMaxHealth(), GamesConfig.HEAL_THRESHOLD + bonus);
	}

	// ======================================================================================
	// Late-game hunt mood
	// ======================================================================================

	/**
	 * Rolls short hunt moods in the late game. A mood makes the tribute more alert and may send
	 * it roaming the arena, but it always ends and is rolled again, so tributes still show
	 * their personality and normal habits between hunts.
	 */
	private void updateHuntMood(TributeEntity tribute) {
		if (huntMoodTicks > 0) {
			huntMoodTicks--;
		}
		if (huntMoodTicks > 0) {
			return;
		}
		if (huntMoodCooldown > 0) {
			huntMoodCooldown--;
			return;
		}
		double chance = lateGameHuntChance(cachedRemainingCombatants, personality(tribute));
		if (chance <= 0.0D) {
			huntAbandonsArea = false;
			return;
		}
		huntMoodCooldown = GamesConfig.LATE_GAME_HUNT_DECISION_INTERVAL_TICKS;
		if (tribute.getRandom().nextDouble() >= chance) {
			huntAbandonsArea = false;
			return;
		}
		huntAbandonsArea = tribute.getRandom().nextDouble() < GamesConfig.LATE_GAME_HUNT_ABANDON_CHANCE;
		int min = Math.min(GamesConfig.LATE_GAME_HUNT_MIN_TICKS, GamesConfig.LATE_GAME_HUNT_MAX_TICKS);
		int max = Math.max(GamesConfig.LATE_GAME_HUNT_MIN_TICKS, GamesConfig.LATE_GAME_HUNT_MAX_TICKS);
		huntMoodTicks = Mth.nextInt(tribute.getRandom(), min, max);
		huntMoodCooldown = 0;
		if (huntAbandonsArea) {
			// Not every mood leaves a claim or outskirt trip; only this share of hunts roam.
			if (outskirtMode) {
				stopOutskirtPatrol();
			}
			if (vacating) {
				vacating = false;
				vacateTicks = 0;
			}
			if (TributeTerritories.isHolding(tribute)) {
				TributeTerritories.remove(tribute);
			}
		}
	}

	private boolean isHunting() {
		return huntMoodTicks > 0;
	}

	private boolean isHuntingArena() {
		return huntMoodTicks > 0 && huntAbandonsArea;
	}

	// ======================================================================================
	// Alliances
	// ======================================================================================

	private void updateAlliance(TributeEntity tribute, TributeContext context) {
		int remaining = cachedRemainingCombatants;
		if (allyId != null) {
			if (!TributeAlliances.isAllied(tribute, allyId)) {
				allyId = null;
				allianceScanCooldown = GamesConfig.ALLIANCE_SCAN_INTERVAL_TICKS;
				TributeChatter.allianceEnd(tribute);
			} else if (allianceScanCooldown <= 0) {
				allianceScanCooldown = GamesConfig.ALLIANCE_SCAN_INTERVAL_TICKS;
				double betrayal = allianceBetrayalChance(remaining);
				if (betrayal > 0.0D && tribute.getRandom().nextDouble() < betrayal) {
					// Late-game pressure strains the team; some pairs split, others stay together.
					TributeAlliances.remove(tribute);
					allyId = null;
					TributeChatter.allianceEnd(tribute);
				}
			}
			return;
		}
		if (TributeAlliances.hasAlly(tribute)) {
			if (allianceScanCooldown <= 0) {
				allianceScanCooldown = GamesConfig.ALLIANCE_SCAN_INTERVAL_TICKS;
				double betrayal = allianceBetrayalChance(remaining);
				if (betrayal > 0.0D && tribute.getRandom().nextDouble() < betrayal) {
					TributeAlliances.remove(tribute);
					TributeChatter.allianceEnd(tribute);
				}
			}
			return;
		}
		if (personality(tribute) != TributePersonality.TEAM_PLAYER || allianceScanCooldown > 0) {
			return;
		}
		allianceScanCooldown = GamesConfig.ALLIANCE_SCAN_INTERVAL_TICKS;
		if (tribute.getRandom().nextDouble() > allianceChance(remaining)) {
			return;
		}
		TributeEntity best = null;
		double bestDistSqr = GamesConfig.ALLIANCE_SEARCH_RANGE * GamesConfig.ALLIANCE_SEARCH_RANGE;
		for (TributeEntity other : tribute.level().getEntitiesOfClass(TributeEntity.class,
				tribute.getBoundingBox().inflate(GamesConfig.ALLIANCE_SEARCH_RANGE),
				other -> other != tribute && other.isAlive() && other.getTributeState().isActive())) {
			if (TributeAlliances.hasAlly(other)) {
				continue;
			}
			if (other.getTributeBrain() instanceof SmartTributeBrain otherBrain
					&& otherBrain.personality(other) == TributePersonality.DEFENSIVE) {
				continue;
			}
			double distSqr = tribute.distanceToSqr(other);
			if (distSqr < bestDistSqr) {
				bestDistSqr = distSqr;
				best = other;
			}
		}
		if (best == null) {
			return;
		}
		int duration = Mth.nextInt(tribute.getRandom(), GamesConfig.ALLIANCE_MIN_TICKS,
				Math.max(GamesConfig.ALLIANCE_MIN_TICKS, GamesConfig.ALLIANCE_MAX_TICKS));
		TributeAlliances.form(tribute, best, duration);
		allyId = best.getUUID();
		if (best.getTributeBrain() instanceof SmartTributeBrain otherBrain) {
			otherBrain.allyId = tribute.getUUID();
			otherBrain.allianceScanCooldown = GamesConfig.ALLIANCE_SCAN_INTERVAL_TICKS;
		}
		TributeChatter.alliance(tribute, best);
	}

	@Nullable
	private LivingEntity findAllyTarget(TributeEntity tribute, TributeContext context) {
		if (allyId == null) {
			return null;
		}
		List<LivingEntity> candidates = context.activeCombatants();
		if (candidates.isEmpty()) {
			candidates = List.copyOf(tribute.level().getEntitiesOfClass(TributeEntity.class,
					tribute.getBoundingBox().inflate(GamesConfig.TARGET_RANGE),
					other -> other.getUUID().equals(allyId)));
		}
		double rangeSqr = GamesConfig.TARGET_RANGE * GamesConfig.TARGET_RANGE;
		for (LivingEntity candidate : candidates) {
			if (candidate instanceof TributeEntity ally && ally.getUUID().equals(allyId)
					&& ally.getTributeBrain() instanceof SmartTributeBrain allyBrain) {
				LivingEntity allyTarget = allyBrain.target;
				if (allyTarget != null && TributeActions.isHostileTarget(tribute, allyTarget)
						&& tribute.distanceToSqr(allyTarget) <= rangeSqr) {
					return allyTarget;
				}
				break;
			}
		}
		return null;
	}

	// ======================================================================================
	// Looting
	// ======================================================================================

	private void tickLooting(TributeEntity tribute, TributeContext context) {
		ensureLakeRouteChoice(tribute, context);
		if (bloodbathHiding) {
			handleBloodbathHide(tribute, context);
			return;
		}
		lootPhaseTicks++;
		if (lootPhaseTicks > GamesConfig.LOOT_PHASE_TIMEOUT_TICKS) {
			// Safety valve: never let a stuck looter delay the match forever.
			tribute.setTributeState(TributeState.FIGHTING);
			return;
		}
		if (handleHealing(tribute)) {
			return;
		}

		// Late game: in a hunt mood, an armed tribute stops looting and goes looking for a rival.
		if (!TributeLootPolicy.needsLoot(tribute) && isHunting()) {
			lootInterrupted = false;
			tribute.setTributeState(TributeState.FIGHTING);
			return;
		}

		// A nearby visible enemy interrupts looting before it becomes a free hit, but only an
		// armed tribute stops for it. A weaponless tribute keeps running to the chests.
		if (lootThreatScanCooldown-- <= 0) {
			lootThreatScanCooldown = 4;
			if (shouldStopLootingForThreat(!TributeLootPolicy.needsLoot(tribute))) {
				LivingEntity threat = findLootThreat(tribute);
				if (threat != null) {
					lootInterrupted = true;
					tribute.setTributeState(TributeState.FIGHTING);
					target = threat;
					targetScanCooldown = GamesConfig.TARGET_SCAN_INTERVAL_TICKS;
					return;
				}
			}
		}

		// Heal in place when hurt and carrying supplies. This takes time and pauses looting.
		if (tribute.getHealth() < healThreshold(tribute) && healCooldown <= 0
				&& TributeActions.hasHealingItem(tribute) && TributeHealing.start(tribute)) {
			tribute.getNavigation().stop();
			tribute.setSprinting(false);
			return;
		}

		if (handleTrapAvoidance(tribute, context)) {
			return;
		}

		// Checking a chest's contents scans the whole chest and pack. While running to the
		// chest a check every ten ticks is enough; arriving at the chest still verifies it
		// when the loot action finds nothing useful.
		if (chestPos != null && chestCheckCooldown > 0) {
			chestCheckCooldown--;
		}
		if (chestPos != null && chestCheckCooldown <= 0) {
			chestCheckCooldown = 10;
			if (!TributeActions.hasUsefulLoot(tribute, chestPos)) {
				chestPos = null;
				TributeChests.close(tribute);
			}
		}
		if (chestPos == null) {
			if (seeksOuterChest) {
				chestPos = TributeActions.findNearestOuterChestWithLoot(tribute, context, excludedChests);
				if (chestPos == null) {
					seeksOuterChest = false;
				}
			}
			if (chestPos == null) {
				chestPos = TributeActions.findNearestChestWithLoot(tribute, context, excludedChests);
			}
			stuckTicks = 0;
			lastChestDistSqr = Double.MAX_VALUE;
			pathRetryCooldown = 0;
			chestCheckCooldown = 10;
			if (chestPos == null) {
				// Nothing useful left anywhere: join the fight.
				tribute.setTributeState(TributeState.FIGHTING);
				return;
			}
		}

		double distSqr = tribute.distanceToSqr(chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5);
		tribute.getLookControl().setLookAt(chestPos.getX() + 0.5, chestPos.getY() + 0.8, chestPos.getZ() + 0.5, 30.0F, 30.0F);

		if (distSqr > GamesConfig.LOOT_REACH_SQR) {
			// Run to the chest, especially in the first rush when the countdown hits zero.
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				boolean moved = TributeRoam.moveToward(tribute, context, new Vec3(chestPos.getX() + 0.5,
						chestPos.getY(), chestPos.getZ() + 0.5), runSpeed(), GamesConfig.ROAM_WAYPOINT_STEP);
				pathRetryCooldown = GamesConfig.LOOT_REPATH_INTERVAL_TICKS;
				tribute.setSprinting(moved && sneakTicks == 0);
			}
			// If pathfinding cannot get us closer, try a different chest.
			if (distSqr < lastChestDistSqr - 0.5D) {
				lastChestDistSqr = distSqr;
				stuckTicks = 0;
			} else if (++stuckTicks > GamesConfig.LOOT_STUCK_TICKS) {
				excludedChests.add(chestPos);
				chestPos = null;
			}
			return;
		}

		// At the chest: stand still, face it, and take one useful stack/batch at a time.
		tribute.getNavigation().stop();
		tribute.stopLakeSwim();
		tribute.setSprinting(false);
		TributeChests.keepOpen(tribute, chestPos);
		if (lootCooldown > 0) {
			lootCooldown--;
			return;
		}
		ItemStack taken = TributeActions.lootOneItem(tribute, chestPos);
		if (taken != null) {
			lootActions++;
			lootCooldown = TributeLootPolicy.lootCooldownTicks(taken);
			if (lootActions >= GamesConfig.MAX_LOOT_ACTIONS) {
				tribute.setTributeState(TributeState.FIGHTING);
			}
		} else {
			chestPos = null;
			chestCheckCooldown = 0;
			TributeChests.close(tribute);
		}
	}

	@Nullable
	private LivingEntity findLootThreat(TributeEntity tribute) {
		LivingEntity best = null;
		double bestDistSqr = GamesConfig.LOOT_THREAT_RANGE * GamesConfig.LOOT_THREAT_RANGE;
		boolean observerAlone = false;
		boolean observerAloneComputed = false;
		boolean justEscaped = wasRecentlyHunted();
		for (LivingEntity candidate : tribute.level().getEntitiesOfClass(
				LivingEntity.class, tribute.getBoundingBox().inflate(GamesConfig.LOOT_THREAT_RANGE),
				candidate -> TributeActions.isHostileTarget(tribute, candidate))) {
			double distSqr = tribute.distanceToSqr(candidate);
			if (distSqr >= bestDistSqr || !tribute.getSensing().hasLineOfSight(candidate)) {
				continue;
			}
			// A sneaking enemy is hard to notice while looting. Only sneaking targets need
			// the distance and random notice roll.
			if (TributeStealth.isSneaking(candidate)) {
				if (!observerAloneComputed) {
					observerAlone = TributeActions.isObserverAlone(tribute);
					observerAloneComputed = true;
				}
				if (!TributeStealth.canSpotSneaking(observerAlone, justEscaped, Math.sqrt(distSqr),
						GamesConfig.LOOT_THREAT_RANGE, tribute.getRandom())) {
					continue;
				}
			}
			bestDistSqr = distSqr;
			best = candidate;
		}
		return best;
	}

	/**
	 * Only an armed tribute stops looting to fight a nearby enemy. A weaponless tribute keeps
	 * running to the chests, because punching with bare hands does not help it.
	 */
	public static boolean shouldStopLootingForThreat(boolean hasUsableWeapon) {
		return hasUsableWeapon;
	}

	/**
	 * A tribute with no usable weapon waits a little, then slips off to search chests for loot
	 * again. It waits between searches, so it does not loop when chests are empty. Nearby enemies
	 * do not stop a weaponless tribute from looking for a weapon.
	 *
	 * @return true when the tribute switches back to looting, so combat pauses this tick
	 */
	private boolean trySearchLoot(TributeEntity tribute, TributeContext context) {
		if (lootSearchCooldown > 0) {
			return false;
		}
		if (!TributeLootPolicy.needsLoot(tribute) && isHunting()) {
			return false;
		}
		if (!TributeLootPolicy.needsLoot(tribute)) {
			// Outskirt patrollers stay out in the wild until they meet someone.
			if (outskirtMode) {
				return false;
			}
			// Armed tributes with no target sometimes head out to a structure chest in the
			// natural ring, so loot trips carry them away from the middle in every direction.
			lootSearchCooldown = GamesConfig.LOOT_SEARCH_INTERVAL_TICKS;
			if (tribute.getRandom().nextDouble() >= GamesConfig.LOOT_OUTER_SEARCH_CHANCE) {
				return false;
			}
			if (TributeActions.findNearestOuterChestWithLoot(tribute, context, Set.of()) == null) {
				return false;
			}
			TributeChatter.lootSearch(tribute);
			tribute.setTributeState(TributeState.LOOTING);
			seeksOuterChest = true;
			return true;
		}
		lootSearchCooldown = GamesConfig.LOOT_SEARCH_UNARMED_DELAY_TICKS;
		if (TributeActions.findNearestChestWithLoot(tribute, context, Set.of()) == null) {
			return false;
		}
		TributeChatter.lootSearch(tribute);
		tribute.setTributeState(TributeState.LOOTING);
		seeksOuterChest = false;
		return true;
	}

	/** Nearest hostile enemy within {@code range} blocks, or null when there is none. */
	@Nullable
	private LivingEntity nearestHostileWithin(TributeEntity tribute, double range) {
		LivingEntity best = null;
		double bestSqr = range * range;
		for (LivingEntity candidate : tribute.level().getEntitiesOfClass(
				LivingEntity.class, tribute.getBoundingBox().inflate(range),
				candidate -> TributeActions.isHostileTarget(tribute, candidate))) {
			double distSqr = tribute.distanceToSqr(candidate);
			if (distSqr < bestSqr) {
				bestSqr = distSqr;
				best = candidate;
			}
		}
		return best;
	}

	// ======================================================================================
	// Trap avoidance
	// ======================================================================================

	/**
	 * Checks the ground the tribute is moving toward. If it is a hazard or a deep drop,
	 * the tribute stops and moves to the nearest safe spot.
	 *
	 * @return true while a sidestep is running and normal movement should pause
	 */
	private boolean handleTrapAvoidance(TributeEntity tribute, TributeContext context) {
		if (tribute.isInWater()) {
			// Trap sensor ground checks are for land. In water keep swimming or fighting.
			sidestepTicks = 0;
			trapCheckCooldown = 0;
			return false;
		}
		if (sidestepTicks > 0) {
			if (tribute.hasActiveMovementPath()) {
				sidestepTicks--;
				return true;
			}
			sidestepTicks = 0;
			trapCheckCooldown = 0;
		}
		if (trapCheckCooldown > 0) {
			trapCheckCooldown--;
			return false;
		}
		trapCheckCooldown = 2;

		Vec3 safe = findTrapEscape(tribute.level(), tribute.position(), tribute.getDeltaMovement());
		if (safe == null) {
			return false;
		}
		boolean moved = TributeRoam.moveToward(tribute, context, safe, runSpeed(),
				Math.min(6.0D, GamesConfig.ROAM_WAYPOINT_STEP));
		tribute.setSprinting(moved && sneakTicks == 0);
		if (!moved) {
			sidestepTicks = 0;
			trapCheckCooldown = 5;
			return false;
		}
		sidestepTicks = GamesConfig.TRAP_SIDESTEP_TICKS;
		trapCheckCooldown = GamesConfig.TRAP_SIDESTEP_TICKS + 5;
		return true;
	}

	// ======================================================================================
	// Fighting
	// ======================================================================================

	private void tickFighting(TributeEntity tribute, TributeContext context) {
		// Using a healing item takes time and pauses fighting. Stand still until it finishes.
		if (handleHealing(tribute)) {
			return;
		}
		int remaining = cachedRemainingCombatants;
		boolean lateGameAlert = isHunting();
		boolean lateGameHunt = isHuntingArena();
		// A mutual duel break takes priority: back off, heal, and wait for the break to end.
		if (handleDuelBreak(tribute, context)) {
			return;
		}
		// Being badly hurt or outnumbered can make the tribute run away for a while.
		if (handleFleeing(tribute, context, remaining)) {
			return;
		}
		// Some tributes choose to put distance between themselves and the Cornucopia first.
		if (!bloodthirsty && !outskirtMode && !lateGameHunt && handleCenterVacate(tribute, context)) {
			return;
		}
		// Now and then a tribute or a team decides to take over an area, possibly the Cornucopia.
		if (!bloodthirsty && !retreating && !outskirtMode && !lateGameAlert) {
			maybeStartTerritory(tribute, context);
		}
		TributeTerritories.Territory territory = TributeTerritories.get(tribute);
		if (lateGameHunt && territory != null) {
			// A roaming hunt drops a remaining claim; a cautious mood keeps guarding it.
			TributeTerritories.remove(tribute);
			territory = null;
		}

		if (chaseTarget != null) {
			if (updateChase(tribute, context)) {
				target = chaseTarget;
			}
		}
		boolean targetInvalid = target != null && !TributeActions.isHostileTarget(tribute, target);
		if (chaseTarget == null && (targetScanCooldown <= 0 || targetInvalid)) {
			targetScanCooldown = lateGameAlert
					? Mth.nextInt(tribute.getRandom(), GamesConfig.LATE_GAME_TARGET_SCAN_INTERVAL_TICKS,
							Math.max(GamesConfig.LATE_GAME_TARGET_SCAN_INTERVAL_TICKS,
									GamesConfig.LATE_GAME_TARGET_SCAN_MAX_INTERVAL_TICKS))
					: GamesConfig.TARGET_SCAN_INTERVAL_TICKS;
			LivingEntity found = findTarget(tribute, context);
			if (found != null) {
				target = found;
			} else if (targetInvalid) {
				target = null;
			}
		}

		// Bloodthirsty tributes ignore their wounds and keep hunting for the kill.
		if (target != null) {
			maybeStartBloodthirst(tribute, context);
		}

		// Retreat to heal before taking the next fight tick.
		if (updateRetreat(tribute, context)) {
			return;
		}

		if (handleTrapAvoidance(tribute, context)) {
			return;
		}

		// A tribute without any weapon waits a bit, then slips off to search chests for loot.
		if (trySearchLoot(tribute, context)) {
			return;
		}

		// A territory holder guards its area and fights enemies that come inside it.
		// An enemy right next to it is always engaged, even outside the claimed area.
		if (!bloodthirsty && territory != null && target != null
				&& !territory.contains(target.getX(), target.getZ(), GamesConfig.TERRITORY_ENGAGE_MARGIN)
				&& tribute.distanceToSqr(target) > GamesConfig.NEAR_ENEMY_RANGE * GamesConfig.NEAR_ENEMY_RANGE
				&& !playerIsLastEnemy(tribute, context)) {
			target = null;
		}
		if (territory != null && target == null) {
			guardTerritory(tribute, territory, context);
			return;
		}

		if (target == null) {
			// Few tributes left: some tributes patrol the arena to search for hidden enemies.
			if (handlePatrol(tribute, context)) {
				return;
			}
			// Tributes that chose the outskirts after looting run deep and patrol there.
			if (outskirtMode && handleOutskirtPatrol(tribute, context)) {
				return;
			}
			// Otherwise any idle tribute may walk out into the natural land to explore.
			if (handleExplore(tribute, context)) {
				return;
			}
			if (!lateGameHunt && (personality(tribute) == TributePersonality.DEFENSIVE || avoidsCenter(tribute))) {
				holdSafeDistanceFromCenter(tribute, context);
			} else {
				tribute.getNavigation().stop();
				tribute.setSprinting(false);
			}
			return;
		}

		// Meeting an enemy ends exploring and the outskirts patrol; the tribute turns to fight.
		stopExploring(tribute);
		stopOutskirtPatrol();
		// Sneaking ends when a fight starts.
		if (sneakTicks > 0) {
			sneakTicks = 0;
			tribute.setShiftKeyDown(false);
		}
		if (chaseTarget == null) {
			maybeStartChase(tribute, target, context);
		}

		double dist = Math.sqrt(tribute.distanceToSqr(target));
		if (!TributeBow.isDrawing(tribute) && knifeCooldown <= 0
				&& TributeActions.tryThrowKnife(tribute, target, dist)) {
			knifeCooldown = WeaponConfig.THROWING_KNIFE_NPC_COOLDOWN_TICKS;
			return;
		}
		boolean hasBow = TributeLootPolicy.hasBow(tribute) && TributeLootPolicy.countArrows(tribute) > 0;
		boolean holdingBow = tribute.getMainHandItem().getItem() instanceof BowItem;
		boolean hasMelee = GamesConfig.isMeleeWeapon(tribute.getMainHandItem())
				|| tribute.findBestMeleeInPack() != null;

		CombatMode mode = bloodthirsty && hasMelee
				? CombatMode.MELEE
				: chooseCombatMode(dist, hasBow, holdingBow, hasMelee);
		if (mode == CombatMode.BOW_KITE) {
			tickBowKite(tribute, target, dist, hasMelee, context);
		} else {
			tickMeleeAttack(tribute, target, dist, holdingBow, context);
		}
	}

	/** Rolls for a bloodthirst rush while fighting a target, at most once per decision interval. */
	private void maybeStartBloodthirst(TributeEntity tribute, TributeContext context) {
		if (bloodthirsty || bloodthirstyCooldown > 0 || bloodthirstyDecisionCooldown > 0
				|| target == null || !TributeActions.isHostileTarget(tribute, target)) {
			return;
		}
		bloodthirstyDecisionCooldown = GamesConfig.BLOODTHIRSTY_DECISION_INTERVAL_TICKS;
		double chance = bloodthirstChance(target.getHealth(), target.getMaxHealth(), cachedRemainingCombatants);
		if (tribute.getRandom().nextDouble() >= chance) {
			return;
		}
		startBloodthirst(tribute);
	}

	/** Starts a killing rush: no backing off, no fleeing, no healing retreat, and a locked chase. */
	private void startBloodthirst(TributeEntity tribute) {
		bloodthirsty = true;
		int min = Math.min(GamesConfig.BLOODTHIRSTY_MIN_TICKS, GamesConfig.BLOODTHIRSTY_MAX_TICKS);
		int max = Math.max(GamesConfig.BLOODTHIRSTY_MIN_TICKS, GamesConfig.BLOODTHIRSTY_MAX_TICKS);
		bloodthirstyTicks = Mth.nextInt(tribute.getRandom(), min, max);
		bloodthirstyDecisionCooldown = 0;
		tribute.setBloodthirsty(true);
		TributeDuels.remove(tribute);
		TributeFlees.remove(tribute);
		retreating = false;
		retreatPoint = null;
		retreatTicks = 0;
		fleeing = false;
		fleeTicks = 0;
		fleePoint = null;
		vacating = false;
		sneakTicks = 0;
		tribute.setShiftKeyDown(false);
		chaseGiveUpTarget = null;
		chaseGiveUpTicks = 0;
		TributeChatter.bloodthirsty(tribute);
	}

	private void stopBloodthirst(TributeEntity tribute) {
		bloodthirsty = false;
		bloodthirstyTicks = 0;
		bloodthirstyCooldown = GamesConfig.BLOODTHIRSTY_COOLDOWN_TICKS;
		tribute.setBloodthirsty(false);
	}

	/**
	 * After two tributes trade heavy damage, both back away from each other and heal when hurt.
	 * Healing only starts after backing off, and then takes the normal use time.
	 *
	 * @return true while a duel break is active, so normal combat pauses this tick
	 */
	private boolean handleDuelBreak(TributeEntity tribute, TributeContext context) {
		if (bloodthirsty) {
			return false;
		}
		TributeEntity partner = TributeDuels.findBreakPartner(tribute);
		if (partner == null) {
			return false;
		}
		// A third enemy right next to the tribute ends the break: it must defend itself.
		if (nearestHostileWithin(tribute, GamesConfig.NEAR_ENEMY_RANGE) != null) {
			return false;
		}
		double backOffSqr = GamesConfig.DUEL_BACK_OFF_DISTANCE * GamesConfig.DUEL_BACK_OFF_DISTANCE;
		if (tribute.distanceToSqr(partner) < backOffSqr) {
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				Vec3 spot = TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), partner.position(),
						GamesConfig.DUEL_BACK_OFF_DISTANCE);
				if (spot != null) {
					boolean moved = TributeRoam.moveToward(tribute, context, spot, runSpeed(),
							GamesConfig.ROAM_WAYPOINT_STEP);
					tribute.setSprinting(moved);
				} else {
					tribute.setSprinting(false);
				}
				pathRetryCooldown = 5;
			}
		} else {
			tribute.getNavigation().stop();
			tribute.stopLakeSwim();
			tribute.setSprinting(false);
			float healAt = Math.min(tribute.getMaxHealth(), healThreshold(tribute) + 2.0F);
			if (tribute.getHealth() < healAt && healCooldown <= 0
					&& TributeActions.hasHealingItem(tribute) && TributeHealing.start(tribute)) {
				return true;
			}
		}
		tribute.getLookControl().setLookAt(partner, 30.0F, 30.0F);
		return true;
	}

	private Vec3 arenaCenter(TributeEntity tribute, TributeContext context) {
		return new Vec3(context.arenaCenter().getX() + 0.5D, tribute.getY(), context.arenaCenter().getZ() + 0.5D);
	}

	/**
	 * Runs away from nearby enemies for a random time when badly hurt or outnumbered.
	 *
	 * @return true while fleeing, so normal combat pauses this tick
	 */
	private boolean handleFleeing(TributeEntity tribute, TributeContext context, int remainingCombatants) {
		if (bloodthirsty) {
			if (fleeing) {
				stopFleeing(tribute);
			} else if (TributeFlees.isFleeing(tribute)) {
				TributeFlees.remove(tribute);
			}
			return false;
		}
		if (fleeing) {
			if (fleeTicks-- <= 0) {
				stopFleeing(tribute);
				return false;
			}
			LivingEntity threat = findFleeThreat(tribute);
			if (threat == null) {
				stopFleeing(tribute);
				return false;
			}
			if (fleePoint == null || distanceSqrTo(tribute, fleePoint) < 2.25D
					|| idleRepathDue(tribute, fleeRepathCooldown) || fleeRepathCooldown-- <= 0) {
				Vec3 spot = TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), threat.position(),
						GamesConfig.FLEE_DISTANCE);
				if (spot == null) {
					stopFleeing(tribute);
					return false;
				}
				fleePoint = spot;
				boolean moved = TributeRoam.moveToward(tribute, context, spot, runSpeed(),
						GamesConfig.ROAM_WAYPOINT_STEP);
				tribute.setSprinting(moved);
				fleeRepathCooldown = GamesConfig.FLEE_REPATH_TICKS;
			}
			tribute.getLookControl().setLookAt(threat, 30.0F, 30.0F);
			return true;
		}
		if (fleeCooldown > 0) {
			return false;
		}
		float health = tribute.getHealth();
		float maxHealth = tribute.getMaxHealth();
		if (maxHealth <= 0.0F || health / maxHealth > GamesConfig.FLEE_OUTNUMBERED_HEALTH_FRACTION) {
			return false;
		}
		int nearbyEnemies = TributeActions.countNearbyEnemies(tribute, GamesConfig.FLEE_OUTNUMBERED_RANGE);
		if (!shouldConsiderFlee(health, maxHealth, nearbyEnemies)) {
			return false;
		}
		if (tribute.getRandom().nextDouble() >= fleeChance(remainingCombatants)) {
			fleeCooldown = GamesConfig.FLEE_DECISION_INTERVAL_TICKS;
			return false;
		}
		return startFlee(tribute, context);
	}

	private boolean startFlee(TributeEntity tribute, TributeContext context) {
		LivingEntity threat = target != null && TributeActions.isHostileTarget(tribute, target)
				? target : findFleeThreat(tribute);
		if (threat == null) {
			fleeCooldown = GamesConfig.FLEE_DECISION_INTERVAL_TICKS;
			return false;
		}
		Vec3 spot = TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), threat.position(),
				GamesConfig.FLEE_DISTANCE);
		if (spot == null) {
			fleeCooldown = GamesConfig.FLEE_DECISION_INTERVAL_TICKS;
			return false;
		}
		fleeing = true;
		int min = Math.min(GamesConfig.FLEE_MIN_TICKS, GamesConfig.FLEE_MAX_TICKS);
		int max = Math.max(GamesConfig.FLEE_MIN_TICKS, GamesConfig.FLEE_MAX_TICKS);
		fleeTicks = Mth.nextInt(tribute.getRandom(), min, max);
		fleePoint = spot;
		fleeRepathCooldown = 0;
		retreating = false;
		retreatPoint = null;
		chaseTarget = null;
		sneakTicks = 0;
		tribute.setShiftKeyDown(false);
		TributeFlees.start(tribute, fleeTicks + 10);
		boolean moved = TributeRoam.moveToward(tribute, context, spot, runSpeed(), GamesConfig.ROAM_WAYPOINT_STEP);
		tribute.setSprinting(moved);
		TributeChatter.flee(tribute);
		return true;
	}

	private void stopFleeing(TributeEntity tribute) {
		fleeing = false;
		fleeTicks = 0;
		fleePoint = null;
		fleeCooldown = GamesConfig.FLEE_COOLDOWN_TICKS;
		TributeFlees.remove(tribute);
		tribute.stopLakeSwim();
		tribute.setSprinting(false);
		// After escaping a fight the tribute sneaks away for a while, so it is harder to notice.
		int min = Math.min(GamesConfig.SNEAK_AFTER_FLEE_MIN_TICKS, GamesConfig.SNEAK_AFTER_FLEE_MAX_TICKS);
		int max = Math.max(GamesConfig.SNEAK_AFTER_FLEE_MIN_TICKS, GamesConfig.SNEAK_AFTER_FLEE_MAX_TICKS);
		startSneak(tribute, Mth.nextInt(tribute.getRandom(), min, max));
	}

	@Nullable
	private LivingEntity findFleeThreat(TributeEntity tribute) {
		if (target != null && TributeActions.isHostileTarget(tribute, target)) {
			return target;
		}
		LivingEntity best = null;
		double bestDistSqr = GamesConfig.TARGET_RANGE * GamesConfig.TARGET_RANGE;
		for (LivingEntity candidate : tribute.level().getEntitiesOfClass(
				LivingEntity.class, tribute.getBoundingBox().inflate(GamesConfig.TARGET_RANGE),
				candidate -> TributeActions.isHostileTarget(tribute, candidate))) {
			double distSqr = tribute.distanceToSqr(candidate);
			if (distSqr < bestDistSqr) {
				bestDistSqr = distSqr;
				best = candidate;
			}
		}
		return best;
	}

	/**
	 * Center-shy tributes run out of the weapon-filled Cornucopia area before they join the fight.
	 *
	 * @return true while that move is running, so normal combat pauses this tick
	 */
	private boolean handleCenterVacate(TributeEntity tribute, TributeContext context) {
		if (!vacateChecked) {
			vacateChecked = true;
			vacating = avoidsCenter(tribute);
			vacateTicks = 0;
			vacateRepathCooldown = 0;
		}
		if (!vacating) {
			return false;
		}
		// A nearby enemy cancels the retreat from the center; the tribute turns and fights.
		if (nearestHostileWithin(tribute, GamesConfig.NEAR_ENEMY_RANGE) != null) {
			vacating = false;
			return false;
		}
		double centerX = context.arenaCenter().getX() + 0.5D;
		double centerZ = context.arenaCenter().getZ() + 0.5D;
		double dx = tribute.getX() - centerX;
		double dz = tribute.getZ() - centerZ;
		double radius = Math.min(context.roamRadius() - GamesConfig.ROAM_EDGE_GAP,
				context.roamRadius() * GamesConfig.CORN_VACATE_ROAM_SHARE);
		radius = Math.max(GamesConfig.CORN_VACATE_RADIUS, radius);
		int maxVacateTicks = Math.max(GamesConfig.CORN_VACATE_MAX_TICKS,
				(int) Math.ceil(radius / GamesConfig.CORN_VACATE_STEP * GamesConfig.CORN_VACATE_TICKS_PER_STEP));
		if (dx * dx + dz * dz >= radius * radius || ++vacateTicks > maxVacateTicks) {
			vacating = false;
			return false;
		}
		if (idleRepathDue(tribute, vacateRepathCooldown)) {
			vacateRepathCooldown = 0;
		}
		if (vacateRepathCooldown-- <= 0) {
			Vec3 center = new Vec3(centerX, tribute.getY(), centerZ);
			Vec3 spot = TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), center,
					GamesConfig.CORN_VACATE_STEP);
			if (spot == null) {
				vacating = false;
				return false;
			}
			boolean moved = TributeRoam.moveToward(tribute, context, spot, runSpeed(),
					GamesConfig.ROAM_WAYPOINT_STEP);
			tribute.setSprinting(moved);
			vacateRepathCooldown = 5;
		}
		return true;
	}

	/**
	 * Marks a target as a chase when it is fleeing or running away. Each tribute rolls on its own.
	 * A chase keeps the target for a random time even past normal target range.
	 */
	private void maybeStartChase(TributeEntity tribute, LivingEntity candidate, TributeContext context) {
		if (chaseTarget == candidate) {
			if (bloodthirsty) {
				chaseTicksRemaining = Math.max(chaseTicksRemaining, bloodthirstyTicks);
			}
			return;
		}
		if (bloodthirsty) {
			// A killing rush always locks onto the target, even when it is not running.
			int rushMin = Math.max(GamesConfig.CHASE_MIN_TICKS, bloodthirstyTicks);
			int rushMax = Math.max(GamesConfig.CHASE_MAX_TICKS, rushMin);
			chaseTarget = candidate;
			chaseTicksRemaining = Mth.nextInt(tribute.getRandom(), rushMin, rushMax);
			chaseCheckCooldown = GamesConfig.CHASE_GIVE_UP_CHECK_TICKS;
			TributeChatter.chase(tribute);
			return;
		}
		if (chaseDecisionCooldown > 0 || !isFleeingTarget(tribute, candidate)
				|| (candidate == chaseGiveUpTarget && chaseGiveUpTicks > 0)) {
			return;
		}
		chaseDecisionCooldown = GamesConfig.CHASE_RETRY_TICKS;
		if (tribute.getRandom().nextDouble() >= chaseChance(cachedRemainingCombatants)) {
			return;
		}
		int min = Math.min(GamesConfig.CHASE_MIN_TICKS, GamesConfig.CHASE_MAX_TICKS);
		int max = Math.max(GamesConfig.CHASE_MIN_TICKS, GamesConfig.CHASE_MAX_TICKS);
		chaseTarget = candidate;
		chaseTicksRemaining = Mth.nextInt(tribute.getRandom(), min, max);
		chaseCheckCooldown = GamesConfig.CHASE_GIVE_UP_CHECK_TICKS;
		TributeChatter.chase(tribute);
	}

	/**
	 * Keeps a chase going for its random time, then gives up. A chaser can also stop early when
	 * the target is far or out of sight, as if it lost the target or got tired.
	 *
	 * @return true while the chase continues
	 */
	private boolean updateChase(TributeEntity tribute, TributeContext context) {
		LivingEntity chase = chaseTarget;
		if (chase == null || !TributeActions.isHostileTarget(tribute, chase)) {
			endChase(tribute);
			return false;
		}
		double maxRange = GamesConfig.CHASE_MAX_RANGE;
		if (--chaseTicksRemaining <= 0 || tribute.distanceToSqr(chase) > maxRange * maxRange) {
			endChase(tribute);
			return false;
		}
		if (!bloodthirsty && --chaseCheckCooldown <= 0) {
			chaseCheckCooldown = GamesConfig.CHASE_GIVE_UP_CHECK_TICKS;
			boolean farOrHidden = tribute.distanceToSqr(chase) > 36.0D
					|| !tribute.getSensing().hasLineOfSight(chase);
			if (farOrHidden && tribute.getRandom().nextDouble() < chaseGiveUpChance(cachedRemainingCombatants)) {
				endChase(tribute);
				return false;
			}
		}
		return true;
	}

	/**
	 * Ends a chase. If the target is still hostile and far or out of sight, the chaser acts as if
	 * it lost the target: it says a line and ignores that target for a short time.
	 */
	private void endChase(TributeEntity tribute) {
		LivingEntity chase = chaseTarget;
		if (chase == null) {
			return;
		}
		boolean lost = !bloodthirsty && chase.isAlive() && TributeActions.isHostileTarget(tribute, chase)
				&& (tribute.distanceToSqr(chase) > 36.0D || !tribute.getSensing().hasLineOfSight(chase));
		if (target == chase) {
			target = null;
		}
		chaseTarget = null;
		chaseTicksRemaining = 0;
		chaseDecisionCooldown = GamesConfig.CHASE_RETRY_TICKS;
		if (lost) {
			chaseGiveUpTarget = chase;
			chaseGiveUpTicks = GamesConfig.CHASE_GIVE_UP_IGNORE_TICKS;
			TributeChatter.chaseGiveUp(tribute);
		}
	}

	// ======================================================================================
	// Speed, sneaking, patrolling and territory control
	// ======================================================================================

	/** Walking path speed, reduced while sneaking. */
	private double walkSpeed(double base) {
		double speed = base * GamesConfig.TRIBUTE_WALK_SPEED;
		return sneakTicks > 0 ? speed * GamesConfig.SNEAK_SPEED_FACTOR : speed;
	}

	/** Running path speed for short flee runs, chases, retreats and duel breaks. */
	private double runSpeed() {
		double speed = GamesConfig.TRIBUTE_RUN_SPEED;
		return sneakTicks > 0 ? speed * GamesConfig.SNEAK_SPEED_FACTOR : speed;
	}

	/** Makes the tribute sneak for a while. Being hit or a new fight can end it early. */
	private void startSneak(TributeEntity tribute, int ticks) {
		if (ticks <= 0) {
			return;
		}
		sneakTicks = Math.max(sneakTicks, ticks);
		tribute.setShiftKeyDown(true);
		tribute.setSprinting(false);
	}

	/** True during the first seconds after escaping a fight or giving up a chase. */
	private boolean wasRecentlyHunted() {
		return fleeing || fleeCooldown > Math.max(0, GamesConfig.FLEE_COOLDOWN_TICKS - 100) || chaseGiveUpTicks > 0;
	}

	/**
	 * Now and then a tribute decides to take over an area for a while, often the Cornucopia.
	 * Its current team mates may join the same area. The claim ends by itself.
	 */
	private void maybeStartTerritory(TributeEntity tribute, TributeContext context) {
		if (TributeTerritories.isHolding(tribute) || territoryDecisionCooldown > 0 || patrolTicks > 0
				|| outskirtMode) {
			return;
		}
		if (TributeLootPolicy.needsLoot(tribute)) {
			return;
		}
		territoryDecisionCooldown = GamesConfig.TERRITORY_DECISION_INTERVAL_TICKS;
		if (tribute.getRandom().nextDouble() >= territoryChance(cachedRemainingCombatants)) {
			return;
		}
		boolean cornucopia = tribute.getRandom().nextDouble() < GamesConfig.TERRITORY_CORNUCOPIA_CHANCE;
		Vec3 baseCenter = arenaCenter(tribute, context);
		Vec3 center;
		double radius;
		double distance = 0.0D;
		if (cornucopia) {
			center = baseCenter;
			radius = Math.max(6.0D, GamesConfig.TERRITORY_CORNUCOPIA_RADIUS);
		} else {
			// Claim ground anywhere in the natural land, spread around the whole compass.
			int roamRadius = Math.max(16, context.roamRadius());
			double outer = Math.max(GamesConfig.PATROL_MIN_RADIUS, roamRadius - GamesConfig.ROAM_EDGE_GAP);
			double inner = Math.min(outer, Math.max(GamesConfig.PATROL_MIN_RADIUS,
					roamRadius * GamesConfig.TERRITORY_MIN_RADIUS_SHARE));
			Vec3 picked = pickRoamPoint(tribute, context, inner, outer);
			if (picked == null) {
				return;
			}
			center = picked;
			distance = Math.sqrt((center.x - baseCenter.x) * (center.x - baseCenter.x)
					+ (center.z - baseCenter.z) * (center.z - baseCenter.z));
			radius = GamesConfig.TERRITORY_AREA_RADIUS;
		}
		int min = Math.min(GamesConfig.TERRITORY_MIN_TICKS, GamesConfig.TERRITORY_MAX_TICKS);
		int max = Math.max(GamesConfig.TERRITORY_MIN_TICKS, GamesConfig.TERRITORY_MAX_TICKS);
		int duration = Mth.nextInt(tribute.getRandom(), min, max);
		if (distance > 0.0D) {
			int travelTicks = (int) Math.ceil(distance / GamesConfig.ROAM_TRIP_BLOCKS_PER_SECOND * 20.0D);
			duration += Math.min(travelTicks, GamesConfig.TERRITORY_TRAVEL_TICKS_CAP);
		}
		stopExploring(tribute);
		TributeTerritories.claim(tribute, center, radius, duration, cornucopia);
		TributeChatter.territory(tribute, cornucopia);
		shareTerritoryWithAllies(tribute, center, radius, duration, cornucopia);
	}

	/** Offers the same temporary area to nearby allied tributes; each ally rolls on its own. */
	private void shareTerritoryWithAllies(TributeEntity tribute, Vec3 center, double radius, int duration,
			boolean cornucopia) {
		Set<UUID> allied = TributeAlliances.alliedIds(tribute);
		if (allied.isEmpty()) {
			return;
		}
		for (TributeEntity ally : tribute.level().getEntitiesOfClass(TributeEntity.class,
				tribute.getBoundingBox().inflate(GamesConfig.TERRITORY_ALLY_RANGE),
				other -> allied.contains(other.getUUID()) && other.isAlive() && other.getTributeState().isActive())) {
			if (tribute.getRandom().nextDouble() < GamesConfig.TERRITORY_ALLY_SHARE_CHANCE) {
				TributeTerritories.claim(ally, center, radius, duration, cornucopia);
			}
		}
	}

	/** Walks back into the claimed area and guards it, looking around for intruders. */
	private void guardTerritory(TributeEntity tribute, TributeTerritories.Territory territory,
			TributeContext context) {
		Vec3 center = territory.center();
		double stopRadius = Math.max(2.0D, territory.radius() * 0.5D);
		double dx = tribute.getX() - center.x;
		double dz = tribute.getZ() - center.z;
		if (dx * dx + dz * dz > stopRadius * stopRadius) {
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				boolean moved = TributeRoam.moveToward(tribute, context, center, runSpeed(),
						GamesConfig.ROAM_WAYPOINT_STEP);
				tribute.setSprinting(moved && sneakTicks == 0);
				pathRetryCooldown = 10;
			}
			return;
		}
		tribute.getNavigation().stop();
		tribute.stopLakeSwim();
		tribute.setSprinting(false);
		if (tribute.tickCount % 30 == 0) {
			double angle = tribute.getRandom().nextDouble() * Math.PI * 2.0D;
			tribute.getLookControl().setLookAt(center.x + Math.cos(angle) * 6.0D, tribute.getEyeY(),
					center.z + Math.sin(angle) * 6.0D, 20.0F, 20.0F);
		}
	}

	/**
	 * When few tributes remain, a tribute without a target may randomly go on a patrol around the
	 * arena to search for hidden enemies. Some patrols are done while sneaking.
	 *
	 * @return true while a patrol is running, so normal idle behavior pauses this tick
	 */
	private boolean handlePatrol(TributeEntity tribute, TributeContext context) {
		if (patrolTicks > 0) {
			patrolTicks--;
			if (patrolPoint == null || distanceSqrTo(tribute, patrolPoint) < 2.25D) {
				patrolPoint = pickPatrolPoint(tribute, context);
				patrolRepathCooldown = 0;
			}
			if (patrolPoint != null && patrolRepathCooldown-- <= 0) {
				TributeRoam.moveToward(tribute, context, patrolPoint, walkSpeed(GamesConfig.PATROL_SPEED),
						GamesConfig.ROAM_WAYPOINT_STEP);
				tribute.setSprinting(false);
				patrolRepathCooldown = 20;
			}
			if (patrolTicks <= 0) {
				patrolPoint = null;
				tribute.getNavigation().stop();
				tribute.stopLakeSwim();
			}
			return true;
		}
		if (patrolDecisionCooldown > 0) {
			return false;
		}
		if (TributeActions.countAllActiveTributes(tribute, context) > GamesConfig.PATROL_MAX_REMAINING_TRIBUTES) {
			return false;
		}
		patrolDecisionCooldown = GamesConfig.PATROL_DECISION_INTERVAL_TICKS;
		if (tribute.getRandom().nextDouble() >= GamesConfig.PATROL_CHANCE) {
			return false;
		}
		int min = Math.min(GamesConfig.PATROL_MIN_TICKS, GamesConfig.PATROL_MAX_TICKS);
		int max = Math.max(GamesConfig.PATROL_MIN_TICKS, GamesConfig.PATROL_MAX_TICKS);
		patrolTicks = Mth.nextInt(tribute.getRandom(), min, max);
		patrolPoint = pickPatrolPoint(tribute, context);
		patrolRepathCooldown = 0;
		if (patrolPoint == null) {
			patrolTicks = 0;
			return false;
		}
		if (tribute.getRandom().nextDouble() < GamesConfig.PATROL_SNEAK_CHANCE) {
			startSneak(tribute, patrolTicks);
		}
		TributeChatter.patrol(tribute);
		return true;
	}

	/** A random walkable point anywhere in the playable arena, flat base and natural land. */
	@Nullable
	private Vec3 pickPatrolPoint(TributeEntity tribute, TributeContext context) {
		if (context == null) {
			return null;
		}
		int roamRadius = Math.max(8, context.roamRadius());
		double maxRadius = Math.max(GamesConfig.PATROL_MIN_RADIUS, roamRadius - GamesConfig.ROAM_EDGE_GAP);
		double minRadius = Math.min(GamesConfig.PATROL_MIN_RADIUS, maxRadius);
		return pickRoamPoint(tribute, context, minRadius, maxRadius);
	}

	/**
	 * Picks a walkable point in a ring around the arena center. Falls back to a plain sampled
	 * point only when the level is not a server level (tests).
	 */
	@Nullable
	private Vec3 pickRoamPoint(TributeEntity tribute, TributeContext context, double minRadius, double maxRadius) {
		if (tribute.level() instanceof ServerLevel level) {
			return TributeRoam.pickWalkable(level, context.arenaCenter(), tribute.getRandom(), minRadius, maxRadius);
		}
		if (!(tribute.level() instanceof ServerLevel)) {
			double[] horizontal = TributeRoam.sampleHorizontal(tribute.getRandom(),
					context.arenaCenter().getX() + 0.5D, context.arenaCenter().getZ() + 0.5D,
					minRadius, maxRadius);
			return new Vec3(horizontal[0], context.arenaCenter().getY() + 1.0D, horizontal[1]);
		}
		return null;
	}

	/**
	 * Walks an idle tribute toward a random point in the natural land. This runs for every
	 * tribute, not only when few remain, so they spread out in all directions from the start.
	 *
	 * @return true while exploring, so idle behavior pauses this tick
	 */
	private boolean handleExplore(TributeEntity tribute, TributeContext context) {
		if (context == null) {
			return false;
		}
		if (exploreTicks > 0) {
			exploreTicks--;
			if (explorePoint == null || distanceSqrTo(tribute, explorePoint) < 4.0D) {
				Vec3 next = pickExplorePoint(tribute, context);
				if (next == null) {
					stopExploring(tribute);
					return false;
				}
				explorePoint = next;
				exploreRepathCooldown = 0;
				exploreTicks = Math.max(exploreTicks, exploreDuration(tribute, next));
			}
			if (exploreRepathCooldown-- <= 0) {
				TributeRoam.moveToward(tribute, context, explorePoint, walkSpeed(GamesConfig.EXPLORE_SPEED),
						GamesConfig.ROAM_WAYPOINT_STEP);
				tribute.setSprinting(false);
				exploreRepathCooldown = 20;
			}
			if (exploreTicks <= 0) {
				explorePoint = null;
				tribute.getNavigation().stop();
				tribute.stopLakeSwim();
			}
			return exploreTicks > 0;
		}
		if (exploreDecisionCooldown > 0) {
			return false;
		}
		exploreDecisionCooldown = GamesConfig.EXPLORE_DECISION_INTERVAL_TICKS;
		if (tribute.getRandom().nextDouble() >= GamesConfig.EXPLORE_CHANCE) {
			return false;
		}
		Vec3 point = pickExplorePoint(tribute, context);
		if (point == null) {
			return false;
		}
		explorePoint = point;
		exploreTicks = exploreDuration(tribute, point);
		exploreRepathCooldown = 0;
		TributeChatter.explore(tribute);
		return true;
	}

	@Nullable
	private Vec3 pickExplorePoint(TributeEntity tribute, TributeContext context) {
		int roamRadius = Math.max(16, context.roamRadius());
		double outer = Math.max(GamesConfig.PATROL_MIN_RADIUS, roamRadius - GamesConfig.ROAM_EDGE_GAP);
		double inner = Math.min(outer, Math.max(GamesConfig.PATROL_MIN_RADIUS,
				roamRadius * GamesConfig.EXPLORE_MIN_RADIUS_SHARE));
		return pickRoamPoint(tribute, context, inner, outer);
	}

	private int exploreDuration(TributeEntity tribute, Vec3 point) {
		double dx = point.x - tribute.getX();
		double dz = point.z - tribute.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		double ticks = distance / GamesConfig.EXPLORE_BLOCKS_PER_SECOND * 20.0D * GamesConfig.EXPLORE_TIME_FACTOR;
		return Mth.clamp((int) Math.ceil(ticks), GamesConfig.EXPLORE_MIN_TICKS, GamesConfig.EXPLORE_MAX_TICKS);
	}

	private void stopExploring(TributeEntity tribute) {
		exploreTicks = 0;
		exploreRepathCooldown = 0;
		explorePoint = null;
	}

	/**
	 * Rolls and sets the lake route once per tribute: most swim to a land spoke, a few swim
	 * straight to the island.
	 */
	private void ensureLakeRouteChoice(TributeEntity tribute, TributeContext context) {
		if (context == null || !context.isLakeCenter()
				|| tribute.getLakeSpokeRoute() != TributeRoam.LAKE_ROUTE_UNCHOSEN) {
			return;
		}
		double cx = context.arenaCenter().getX() + 0.5D;
		double cz = context.arenaCenter().getZ() + 0.5D;
		if (shouldSwimToSpoke(tribute.getRandom())) {
			tribute.setLakeSpokeRoute(ArenaCenterBuilder.nearestSpokeIndex(cx, cz, tribute.getX(), tribute.getZ()));
		} else {
			tribute.setLakeSpokeRoute(TributeRoam.LAKE_ROUTE_DIRECT);
		}
	}

	private void startBloodbathHide() {
		bloodbathHiding = true;
		bloodbathAtAnchor = false;
		bloodbathAnchor = null;
		bloodbathRepathCooldown = 0;
		bloodbathProgressCooldown = GamesConfig.BLOODBATH_PROGRESS_CHECK_TICKS;
		bloodbathStuckChecks = 0;
		lastBloodbathPos = null;
		bloodbathTicks = 0;
		bloodbathCalmTicks = 0;
		bloodbathCountCheckCooldown = 0;
		bloodbathLastCount = -1;
	}

	/** Ends the bloodbath hide. When {@code returnToLoot} is true, the next tick loots again. */
	private void stopBloodbathHide(TributeEntity tribute, boolean returnToLoot) {
		bloodbathHiding = false;
		bloodbathAtAnchor = false;
		bloodbathAnchor = null;
		bloodbathRepathCooldown = 0;
		bloodbathProgressCooldown = 0;
		bloodbathStuckChecks = 0;
		lastBloodbathPos = null;
		bloodbathTicks = 0;
		bloodbathCalmTicks = 0;
		bloodbathCountCheckCooldown = 0;
		bloodbathLastCount = -1;
		tribute.setShiftKeyDown(false);
		tribute.setSprinting(false);
		tribute.getNavigation().stop();
		tribute.stopLakeSwim();
		if (returnToLoot) {
			chestPos = null;
			chestCheckCooldown = 0;
			lootCooldown = 0;
			pathRetryCooldown = 0;
			stuckTicks = 0;
			lastChestDistSqr = Double.MAX_VALUE;
			lootSearchCooldown = 0;
		}
	}

	/**
	 * Runs a rare tribute deep into the woods instead of the Cornucopia rush. It waits until
	 * the early bloodbath calms down (no recent elimination or few tributes left), then returns
	 * to try to grab leftover loot.
	 */
	private void handleBloodbathHide(TributeEntity tribute, TributeContext context) {
		if (!bloodbathHiding) {
			return;
		}
		if (context == null) {
			stopBloodbathHide(tribute, false);
			return;
		}
		int roamRadius = Math.max(16, context.roamRadius());
		if (bloodbathAnchor == null) {
			Vec3 anchor = pickOutskirtAnchor(tribute, context, roamRadius, true);
			if (anchor == null) {
				stopBloodbathHide(tribute, false);
				return;
			}
			bloodbathAnchor = anchor;
			bloodbathAtAnchor = false;
			bloodbathRepathCooldown = 0;
			bloodbathProgressCooldown = GamesConfig.BLOODBATH_PROGRESS_CHECK_TICKS;
			bloodbathStuckChecks = 0;
			lastBloodbathPos = null;
		}
		bloodbathTicks++;
		if (bloodbathCountCheckCooldown-- <= 0) {
			bloodbathCountCheckCooldown = GamesConfig.BLOODBATH_COUNT_CHECK_TICKS;
			int active = TributeActions.countAllActiveTributes(tribute, context);
			if (bloodbathLastCount >= 0 && active < bloodbathLastCount) {
				bloodbathCalmTicks = 0;
			} else {
				bloodbathCalmTicks += GamesConfig.BLOODBATH_COUNT_CHECK_TICKS;
			}
			bloodbathLastCount = active;
			if (bloodbathAtAnchor && shouldReturnFromBloodbath(bloodbathTicks, bloodbathCalmTicks, active)) {
				stopBloodbathHide(tribute, true);
				return;
			}
		}
		double arriveSqr = GamesConfig.BLOODBATH_ARRIVE_DISTANCE * GamesConfig.BLOODBATH_ARRIVE_DISTANCE;
		if (!bloodbathAtAnchor) {
			double dx = tribute.getX() - bloodbathAnchor.x;
			double dz = tribute.getZ() - bloodbathAnchor.z;
			double distSqr = dx * dx + dz * dz;
			if (distSqr <= arriveSqr && Math.abs(tribute.getY() - bloodbathAnchor.y) <= 8.0D) {
				bloodbathAtAnchor = true;
				bloodbathRepathCooldown = 0;
				tribute.getNavigation().stop();
				tribute.stopLakeSwim();
				tribute.setSprinting(false);
				tribute.setShiftKeyDown(true);
				return;
			}
			if (bloodbathProgressCooldown-- <= 0) {
				bloodbathProgressCooldown = GamesConfig.BLOODBATH_PROGRESS_CHECK_TICKS;
				Vec3 pos = tribute.position();
				boolean barelyMoved = lastBloodbathPos != null
						&& pos.distanceToSqr(lastBloodbathPos) < 1.0D;
				if (barelyMoved && ++bloodbathStuckChecks >= GamesConfig.BLOODBATH_MAX_STUCK_CHECKS) {
					stopBloodbathHide(tribute, false);
					return;
				}
				if (!barelyMoved) {
					bloodbathStuckChecks = 0;
				}
				lastBloodbathPos = pos;
				if (barelyMoved && bloodbathStuckChecks >= 2) {
					Vec3 next = pickOutskirtAnchor(tribute, context, roamRadius, false);
					if (next == null) {
						stopBloodbathHide(tribute, false);
						return;
					}
					bloodbathAnchor = next;
					bloodbathRepathCooldown = 0;
				}
			}
			if (idleRepathDue(tribute, bloodbathRepathCooldown)) {
				bloodbathRepathCooldown = 0;
			}
			if (bloodbathRepathCooldown-- <= 0) {
				boolean moved = TributeRoam.moveToward(tribute, context, bloodbathAnchor, runSpeed(),
						GamesConfig.BLOODBATH_WAYPOINT_STEP);
				tribute.setSprinting(moved);
				tribute.setShiftKeyDown(!moved);
				bloodbathRepathCooldown = GamesConfig.BLOODBATH_REPATH_TICKS;
			}
			return;
		}
		// Wait quietly in the woods until the early bloodbath is over.
		tribute.getNavigation().stop();
		tribute.stopLakeSwim();
		tribute.setSprinting(false);
		tribute.setShiftKeyDown(true);
	}

	/**
	 * Runs a tribute that chose the outskirt patrol deep into the natural land, then walks
	 * between local points around its anchor until it meets an enemy. Late-game patrols still
	 * run first when few tributes remain, so the match can finish.
	 *
	 * @return true while the outskirt patrol is active
	 */
	private boolean handleOutskirtPatrol(TributeEntity tribute, TributeContext context) {
		if (!outskirtMode) {
			return false;
		}
		if (context == null) {
			stopOutskirtPatrol();
			return false;
		}
		int roamRadius = Math.max(16, context.roamRadius());
		if (outskirtAnchor == null) {
			outskirtAnchor = pickOutskirtAnchor(tribute, context, roamRadius, true);
			if (outskirtAnchor == null) {
				stopOutskirtPatrol();
				return false;
			}
			outskirtAtAnchor = false;
			outskirtPoint = null;
			outskirtRepathCooldown = 0;
			outskirtProgressCooldown = GamesConfig.OUTSKIRT_PROGRESS_CHECK_TICKS;
			outskirtStuckChecks = 0;
			outskirtPatrolWait = 0;
			lastOutskirtPos = null;
			TributeChatter.outskirts(tribute);
		}
		double arriveSqr = GamesConfig.OUTSKIRT_ARRIVE_DISTANCE * GamesConfig.OUTSKIRT_ARRIVE_DISTANCE;
		if (!outskirtAtAnchor) {
			double dx = tribute.getX() - outskirtAnchor.x;
			double dz = tribute.getZ() - outskirtAnchor.z;
			double distSqr = dx * dx + dz * dz;
			if (distSqr <= arriveSqr && Math.abs(tribute.getY() - outskirtAnchor.y) <= 8.0D) {
				outskirtAtAnchor = true;
				outskirtPoint = pickOutskirtPatrolPoint(tribute, context, outskirtAnchor, roamRadius);
				outskirtRepathCooldown = 0;
			} else if (outskirtProgressCooldown-- <= 0) {
				outskirtProgressCooldown = GamesConfig.OUTSKIRT_PROGRESS_CHECK_TICKS;
				Vec3 currentPos = tribute.position();
				boolean barelyMoved = lastOutskirtPos != null
						&& currentPos.distanceToSqr(lastOutskirtPos) < 1.0D;
				if (barelyMoved && ++outskirtStuckChecks >= GamesConfig.OUTSKIRT_MAX_STUCK_CHECKS) {
					stopOutskirtPatrol();
					return false;
				}
				if (!barelyMoved) {
					outskirtStuckChecks = 0;
				}
				lastOutskirtPos = currentPos;
				if (barelyMoved && outskirtStuckChecks >= 2) {
					// Truly blocked for several checks: try another deep spot on a new side.
					Vec3 nextAnchor = pickOutskirtAnchor(tribute, context, roamRadius, false);
					if (nextAnchor == null) {
						stopOutskirtPatrol();
						return false;
					}
					outskirtAnchor = nextAnchor;
					outskirtRepathCooldown = 0;
				}
			}
		}
		if (outskirtAtAnchor) {
			outskirtPatrolWait++;
			boolean reachedPoint = outskirtPoint != null && outskirtPoint != outskirtAnchor
					&& distanceSqrTo(tribute, outskirtPoint) < 4.0D;
			if (outskirtPoint == null || reachedPoint
					|| outskirtPatrolWait >= GamesConfig.OUTSKIRT_PATROL_TIMEOUT_TICKS) {
				Vec3 next = pickOutskirtPatrolPoint(tribute, context, outskirtAnchor, roamRadius);
				outskirtPoint = next == null ? outskirtAnchor : next;
				outskirtRepathCooldown = 0;
				outskirtPatrolWait = 0;
			}
		}
		if (!outskirtAtAnchor && idleRepathDue(tribute, outskirtRepathCooldown)) {
			outskirtRepathCooldown = 0;
		}
		if (outskirtRepathCooldown-- <= 0) {
			if (outskirtAtAnchor) {
				TributeRoam.moveToward(tribute, context, outskirtPoint, walkSpeed(GamesConfig.PATROL_SPEED),
						GamesConfig.OUTSKIRT_WAYPOINT_STEP);
				tribute.setSprinting(false);
			} else {
				boolean moved = TributeRoam.moveToward(tribute, context, outskirtAnchor, runSpeed(),
						GamesConfig.OUTSKIRT_WAYPOINT_STEP);
				tribute.setSprinting(moved && sneakTicks == 0);
			}
			outskirtRepathCooldown = GamesConfig.OUTSKIRT_REPATH_TICKS;
		}
		return true;
	}

	@Nullable
	private Vec3 pickOutskirtAnchor(TributeEntity tribute, TributeContext context, int roamRadius,
			boolean preferCurrentSide) {
		double edgeLimit = Math.max(GamesConfig.PATROL_MIN_RADIUS, roamRadius - GamesConfig.ROAM_EDGE_GAP);
		double minRadius = Math.min(edgeLimit, roamRadius * GamesConfig.OUTSKIRT_ANCHOR_MIN_SHARE);
		double maxRadius = Math.min(edgeLimit, roamRadius * GamesConfig.OUTSKIRT_ANCHOR_MAX_SHARE);
		maxRadius = Math.max(minRadius, maxRadius);
		double centerX = context.arenaCenter().getX() + 0.5D;
		double centerZ = context.arenaCenter().getZ() + 0.5D;
		double dx = tribute.getX() - centerX;
		double dz = tribute.getZ() - centerZ;
		double currentRadius = Math.sqrt(dx * dx + dz * dz);
		if (tribute.level() instanceof ServerLevel level) {
			// Sample on the side of the arena the tribute is already on (and stay nearby when it
			// looted an outer chest), so it runs outward instead of all the way across the map.
			double baseAngle = preferCurrentSide && currentRadius > 4.0D
					? Math.atan2(dz, dx)
					: tribute.getRandom().nextDouble() * Math.PI * 2.0D;
			boolean alreadyOut = currentRadius >= minRadius * 0.8D;
			double spread = alreadyOut ? Math.PI / 3.0D
					: (preferCurrentSide ? Math.PI * 0.7D : Math.PI * 0.5D);
			for (int attempt = 0; attempt < 16; attempt++) {
				double angle = baseAngle + (tribute.getRandom().nextDouble() - 0.5D) * spread;
				double radius;
				if (alreadyOut) {
					radius = Mth.clamp(currentRadius + tribute.getRandom().nextDouble() * 26.0D,
							minRadius, maxRadius);
				} else {
					double u = tribute.getRandom().nextDouble();
					radius = Math.sqrt(minRadius * minRadius + u * (maxRadius * maxRadius - minRadius * minRadius));
				}
				int bx = Mth.floor(centerX + Math.cos(angle) * radius);
				int bz = Mth.floor(centerZ + Math.sin(angle) * radius);
				Integer y = TributeRoam.surfaceY(level, bx, bz);
				if (y != null) {
					return new Vec3(bx + 0.5D, y, bz + 0.5D);
				}
			}
			Vec3 fallback = pickRoamPoint(tribute, context, minRadius, maxRadius);
			return fallback;
		}
		return pickRoamPoint(tribute, context, minRadius, maxRadius);
	}

	/** Picks a walkable patrol point in a small ring around the outskirt anchor. */
	@Nullable
	private Vec3 pickOutskirtPatrolPoint(TributeEntity tribute, TributeContext context, Vec3 anchor, int roamRadius) {
		double minRadius = Math.max(1.0D, GamesConfig.OUTSKIRT_PATROL_RADIUS_MIN);
		double maxRadius = Math.max(minRadius, GamesConfig.OUTSKIRT_PATROL_RADIUS_MAX);
		double safeRadius = Math.max(GamesConfig.PATROL_MIN_RADIUS, roamRadius - GamesConfig.ROAM_EDGE_GAP);
		double centerX = context.arenaCenter().getX() + 0.5D;
		double centerZ = context.arenaCenter().getZ() + 0.5D;
		if (tribute.level() instanceof ServerLevel level) {
			for (int attempt = 0; attempt < 24; attempt++) {
				double[] point = TributeRoam.sampleHorizontal(tribute.getRandom(), anchor.x, anchor.z,
						minRadius, maxRadius);
				double dx = point[0] - centerX;
				double dz = point[1] - centerZ;
				if (dx * dx + dz * dz > safeRadius * safeRadius) {
					continue;
				}
				int bx = Mth.floor(point[0]);
				int bz = Mth.floor(point[1]);
				Integer y = TributeRoam.surfaceY(level, bx, bz);
				if (y != null) {
					return new Vec3(bx + 0.5D, y, bz + 0.5D);
				}
			}
			return anchor;
		}
		double[] point = TributeRoam.sampleHorizontal(tribute.getRandom(), anchor.x, anchor.z, minRadius, maxRadius);
		return new Vec3(point[0], anchor.y, point[1]);
	}

	private void stopOutskirtPatrol() {
		outskirtMode = false;
		outskirtAtAnchor = false;
		outskirtAnchor = null;
		outskirtPoint = null;
		outskirtRepathCooldown = 0;
		outskirtProgressCooldown = 0;
		outskirtStuckChecks = 0;
		outskirtPatrolWait = 0;
		lastOutskirtPos = null;
	}

	private static double distanceSqrTo(TributeEntity tribute, Vec3 point) {
		double dx = tribute.getX() - point.x;
		double dy = tribute.getY() - point.y;
		double dz = tribute.getZ() - point.z;
		return dx * dx + dy * dy + dz * dz;
	}

	private static boolean isFleeingTarget(TributeEntity pursuer, LivingEntity candidate) {
		if (candidate instanceof TributeEntity other) {
			return TributeFlees.isFleeing(other);
		}
		if (candidate instanceof Player player) {
			return TributeActions.isPlayerRunningAway(pursuer, player);
		}
		return false;
	}

	/** Defensive and center-shy tributes avoid the weapon-filled center and wait in the outer ring. */
	private void holdSafeDistanceFromCenter(TributeEntity tribute, TributeContext context) {
		if (stayBackCooldown > 0) {
			return;
		}
		double centerX = context.arenaCenter().getX() + 0.5D;
		double centerZ = context.arenaCenter().getZ() + 0.5D;
		double radius = 0.0D;
		double step = GamesConfig.DEFENSIVE_STAY_BACK_STEP;
		if (personality(tribute) == TributePersonality.DEFENSIVE) {
			radius = Math.min(context.roamRadius() - GamesConfig.ROAM_EDGE_GAP,
					Math.max(GamesConfig.DEFENSIVE_STAY_BACK_RADIUS,
							context.roamRadius() * GamesConfig.DEFENSIVE_STAY_BACK_ROAM_SHARE));
		}
		if (avoidsCenter(tribute)) {
			double keepAway = Math.min(context.roamRadius() - GamesConfig.ROAM_EDGE_GAP,
					Math.max(GamesConfig.CORN_VACATE_RADIUS,
							context.roamRadius() * GamesConfig.CORN_VACATE_ROAM_SHARE));
			if (keepAway > radius) {
				radius = keepAway;
				step = GamesConfig.CORN_VACATE_STEP;
			}
		}
		double dx = tribute.getX() - centerX;
		double dz = tribute.getZ() - centerZ;
		if (dx * dx + dz * dz >= radius * radius) {
			tribute.getNavigation().stop();
			tribute.stopLakeSwim();
			tribute.setSprinting(false);
			return;
		}
		stayBackCooldown = 25;
		Vec3 center = new Vec3(centerX, tribute.getY(), centerZ);
		Vec3 spot = TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), center, step);
		if (spot != null) {
			boolean moved = TributeRoam.moveToward(tribute, context, spot, runSpeed(),
					GamesConfig.ROAM_WAYPOINT_STEP);
			tribute.setSprinting(moved && sneakTicks == 0);
		} else {
			tribute.getNavigation().stop();
			tribute.stopLakeSwim();
			tribute.setSprinting(false);
		}
	}

	/**
	 * Retreats from the enemy when badly hurt, then heals with the best carried supply.
	 *
	 * @return true if the retreat consumed this tick
	 */
	private boolean updateRetreat(TributeEntity tribute, TributeContext context) {
		if (bloodthirsty) {
			retreating = false;
			retreatPoint = null;
			retreatTicks = 0;
			return false;
		}
		boolean hurt = tribute.getHealth() < healThreshold(tribute);
		if (!retreating) {
			// Only scan the pack for healing supplies when the tribute is actually hurt and
			// off cooldown; a healthy fighting tribute skipped this scan every tick before.
			if (!hurt || healCooldown > 0) {
				return false;
			}
			if (!shouldRetreat(tribute.getHealth(), tribute.getMaxHealth(), healCooldown,
					TributeActions.hasHealingItem(tribute), personality(tribute) == TributePersonality.DEFENSIVE)) {
				return false;
			}
			retreating = true;
			retreatTicks = 0;
			retreatPoint = target == null
					? null
					: TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), target.position(), GamesConfig.RETREAT_DISTANCE);
			TributeChatter.retreat(tribute);
		}
		if (!hurt || !TributeActions.hasHealingItem(tribute)) {
			retreating = false;
			return false;
		}

		retreatTicks++;
		boolean threatNear = target != null
				&& TributeActions.isHostileTarget(tribute, target)
				&& tribute.distanceToSqr(target) < 49.0D;
		if (threatNear && retreatPoint != null && retreatTicks <= GamesConfig.RETREAT_MAX_TICKS) {
			if (handleTrapAvoidance(tribute, context)) {
				return true;
			}
			double distToPoint = distanceSqrTo(tribute, retreatPoint);
			if (distToPoint > 2.25D) {
				if (idleRepathDue(tribute, pathRetryCooldown)) {
					pathRetryCooldown = 0;
				}
				if (pathRetryCooldown-- <= 0) {
					boolean moved = TributeRoam.moveToward(tribute, context, retreatPoint, runSpeed(),
							GamesConfig.ROAM_WAYPOINT_STEP);
					tribute.setSprinting(moved);
					pathRetryCooldown = 5;
				}
				return true;
			}
		}

		// Far enough away, or no escape route: start using a supply now. It takes time to apply.
		tribute.getNavigation().stop();
		tribute.stopLakeSwim();
		tribute.setSprinting(false);
		retreating = false;
		if (TributeHealing.start(tribute)) {
			return true;
		}
		healCooldown = GamesConfig.HEAL_DECISION_INTERVAL_TICKS;
		return false;
	}

	/**
	 * Advances a timed heal. While healing, the tribute stands still and does not attack or loot.
	 *
	 * @return true while a heal is in progress or finishes this tick
	 */
	private boolean handleHealing(TributeEntity tribute) {
		TributeHealing.Status status = TributeHealing.tick(tribute);
		if (status == TributeHealing.Status.NONE) {
			return false;
		}
		tribute.getNavigation().stop();
		tribute.stopLakeSwim();
		tribute.setSprinting(false);
		if (status == TributeHealing.Status.FINISHED || status == TributeHealing.Status.CANCELED) {
			healCooldown = GamesConfig.HEAL_COOLDOWN_TICKS;
		}
		return true;
	}

	/** Shoots while backing away from a closing enemy to keep a useful bow distance. */
	private void tickBowKite(TributeEntity tribute, LivingEntity target, double dist, boolean hasMelee,
			TributeContext context) {
		if (!(tribute.getMainHandItem().getItem() instanceof BowItem) && !tribute.equipBowFromPack()) {
			TributeBow.cancel(tribute);
			return;
		}
		// A bloodthirsty bow user holds its ground and keeps shooting instead of backing away.
		KiteMove move = bloodthirsty ? KiteMove.HOLD : kiteMove(dist);
		if (move == KiteMove.BACK_AWAY) {
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				Vec3 kiteSpot = TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), target.position(), 7.0D);
				if (kiteSpot != null) {
					boolean moved = TributeRoam.moveToward(tribute, context, kiteSpot, runSpeed(),
							GamesConfig.ROAM_WAYPOINT_STEP);
					tribute.setSprinting(moved);
				} else {
					tribute.getNavigation().stop();
					tribute.stopLakeSwim();
					tribute.setSprinting(false);
					// Cornered with a melee weapon in reach: swing instead of standing still.
					if (hasMelee && dist <= GamesConfig.meleeReach(tribute.getMainHandItem()) * 0.9D) {
						tickMeleeAttack(tribute, target, dist, true, context);
						return;
					}
				}
				pathRetryCooldown = 5;
			}
		} else if (move == KiteMove.APPROACH) {
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				boolean moved = TributeRoam.moveToward(tribute, context, target.position(), runSpeed(),
						GamesConfig.ROAM_WAYPOINT_STEP);
				tribute.setSprinting(moved);
				pathRetryCooldown = 5;
			}
		} else {
			tribute.getNavigation().stop();
			tribute.stopLakeSwim();
			tribute.setSprinting(false);
		}

		tribute.getLookControl().setLookAt(target, 35.0F, 35.0F);
		TributeBow.Status drawStatus = TributeBow.tick(tribute, target, dist);
		if (drawStatus == TributeBow.Status.DRAWING || drawStatus == TributeBow.Status.FIRED) {
			return;
		}
		if (attackCooldown > 0) {
			return;
		}
		if (dist > GamesConfig.BOW_MAX_RANGE || !tribute.getSensing().hasLineOfSight(target)) {
			return;
		}
		if (TributeBow.start(tribute, target)) {
			attackCooldown = GamesConfig.BOW_COOLDOWN_TICKS;
		}
	}

	private void tickMeleeAttack(TributeEntity tribute, LivingEntity target, double dist, boolean holdingBow,
			TributeContext context) {
		TributeBow.cancel(tribute);
		if (holdingBow) {
			tribute.equipBestMeleeFromPack();
		}
		double reach = GamesConfig.meleeReach(tribute.getMainHandItem());
		tribute.getLookControl().setLookAt(target, 30.0F, 30.0F);
		if (dist > reach * 0.75D) {
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				// Use roam waypoints for every chase, including lake routing and blocked footpaths.
				boolean moved = TributeRoam.moveToward(tribute, context, target.position(), runSpeed(),
						GamesConfig.ROAM_WAYPOINT_STEP);
				tribute.setSprinting(moved);
				pathRetryCooldown = 5;
			}
			return;
		}
		tribute.getNavigation().stop();
		tribute.stopLakeSwim();
		tribute.setSprinting(false);
		if (attackCooldown > 0) {
			return;
		}
		attackCooldown = TributeActions.meleeAttack(tribute, target);
	}

	/**
	 * Chooses the best enemy: close, weakened targets win. The current target and whoever hit
	 * us last get a bonus so fights do not flip-flop. Defensive tributes only start fights
	 * with nearby enemies, unless the player is the last enemy left. An ally's target gets a
	 * large bonus.
	 */
	@Nullable
	private LivingEntity findTarget(TributeEntity tribute, TributeContext context) {
		if (bloodthirsty && target != null && TributeActions.isHostileTarget(tribute, target)) {
			return target;
		}
		LivingEntity allyTarget = findAllyTarget(tribute, context);
		boolean defensive = !bloodthirsty && personality(tribute) == TributePersonality.DEFENSIVE;
		double defensiveRangeSqr = GamesConfig.DEFENSIVE_TARGET_RANGE * GamesConfig.DEFENSIVE_TARGET_RANGE;
		// Late game: only a roaming hunt mood searches the whole arena. Other times the tribute
		// keeps its normal habits and personality, so tributes do not all snap into hunters.
		boolean hunt = isHuntingArena();
		double normalRange = hunt ? lastEnemyRange(context) : GamesConfig.TARGET_RANGE;
		if (!hunt && outskirtMode) {
			// A tribute running to or hiding in the outskirts does not stop for enemies far
			// away: it keeps running until its anchor, then patrols until someone comes close.
			// A roaming hunt mood drops the outskirt trip; a cautious mood keeps it.
			if (!outskirtAtAnchor) {
				return null;
			}
			normalRange = Math.min(normalRange, GamesConfig.OUTSKIRT_ENGAGE_RANGE);
		}
		boolean respectTerritory = !hunt;
		// Stealth stays active even in a hunt mood: sneaking still works on distant hunters.
		LivingEntity best = findBestTarget(tribute, normalRange, defensive, defensiveRangeSqr, allyTarget,
				respectTerritory, true, context);
		if (best != null) {
			return best;
		}
		// No usable enemy in normal range. With no other tribute left, search the whole arena
		// so the last enemy (usually the player) can be hunted down. A roaming hunt also does this.
		boolean fullArena = hunt || playerIsLastEnemy(tribute, context);
		if (fullArena) {
			LivingEntity far = findBestTarget(tribute, Math.max(GamesConfig.TARGET_RANGE, lastEnemyRange(context)),
					false, defensiveRangeSqr, allyTarget, respectTerritory, true, context);
			if (far != null) {
				return far;
			}
		}
		return null;
	}

	private double lastEnemyRange(TributeContext context) {
		return Math.max(GamesConfig.LAST_ENEMY_RANGE, context.roamRadius() * 2.0D + 8.0D);
	}

	/** Cached once per tick: true when no other active tribute is left, so the player is the last enemy. */
	private boolean playerIsLastEnemy(TributeEntity tribute, TributeContext context) {
		if (!lastEnemyComputed) {
			lastEnemyComputed = true;
			lastEnemyCached = TributeActions.isPlayerLastEnemy(tribute, context);
		}
		return lastEnemyCached;
	}

	@Nullable
	private LivingEntity findBestTarget(TributeEntity tribute, double range, boolean defensive,
			double defensiveRangeSqr, @Nullable LivingEntity allyTarget, boolean respectTerritory,
			boolean allowStealthRoll, TributeContext context) {
		TributeTerritories.Territory territory = respectTerritory ? TributeTerritories.get(tribute) : null;
		boolean justEscaped = wasRecentlyHunted();
		boolean observerAlone = false;
		boolean observerAloneComputed = false;
		List<LivingEntity> candidates = tribute.level().getEntitiesOfClass(
				LivingEntity.class, tribute.getBoundingBox().inflate(range),
				candidate -> TributeActions.isHostileTarget(tribute, candidate));
		LivingEntity ignoredFirst = null;
		LivingEntity ignoredSecond = null;
		// Pick the best visible enemy. At most three line-of-sight checks are done per scan.
		for (int attempt = 0; attempt < 3; attempt++) {
			LivingEntity best = null;
			double bestScore = Double.MAX_VALUE;
			for (LivingEntity candidate : candidates) {
				if (candidate == ignoredFirst || candidate == ignoredSecond) {
					continue;
				}
				double distSqr = tribute.distanceToSqr(candidate);
				// A target that was lost is ignored for a short time, but never when it is right here.
				if (candidate == chaseGiveUpTarget && chaseGiveUpTicks > 0
						&& distSqr > GamesConfig.NEAR_ENEMY_RANGE * GamesConfig.NEAR_ENEMY_RANGE) {
					continue;
				}
				// A sneaking player or tribute is much harder to notice, especially when the looking
				// tribute is alone or just got away from being hunted. An existing target is kept.
				// Only sneaking candidates need the square root and notice roll.
				if (allowStealthRoll && TributeStealth.isSneaking(candidate)) {
					if (!observerAloneComputed) {
						observerAlone = TributeActions.isObserverAlone(tribute);
						observerAloneComputed = true;
					}
					if (!TributeStealth.canSpotSneaking(observerAlone, justEscaped, Math.sqrt(distSqr), range,
							tribute.getRandom())) {
						continue;
					}
				}
				// A territory holder only picks fights with enemies inside or near its area.
				if (territory != null
						&& !territory.contains(candidate.getX(), candidate.getZ(), GamesConfig.TERRITORY_ENGAGE_MARGIN)) {
					continue;
				}
				if (defensive && candidate != recentAttacker
						&& !canDefensiveEngage(false, distSqr, defensiveRangeSqr)) {
					continue;
				}
				double healthRatio = candidate.getHealth() / Math.max(1.0F, candidate.getMaxHealth());
				// Hurt enemies are cheaper to finish; do not run past a near enemy for a far weak one.
				// A bloodthirsty tribute cares more about finishing the weakest enemy.
				double score = bloodthirsty
						? distSqr * (0.35D + 0.65D * healthRatio)
						: distSqr * (0.65D + 0.35D * healthRatio);
				if (candidate == target) {
					score *= 0.75D;
				}
				if (candidate == recentAttacker && recentAttackerTicks > 0) {
					score *= 0.5D;
				}
				if (candidate.getMainHandItem().getItem() instanceof BowItem) {
					score *= 0.85D;
				}
				if (candidate == allyTarget) {
					score *= 0.4D;
				}
				if (score < bestScore) {
					bestScore = score;
					best = candidate;
				}
			}
			if (best == null) {
				return null;
			}
			// Keep an existing target or attacker, otherwise only start a fight with a visible enemy.
			if (best == target || (best == recentAttacker && recentAttackerTicks > 0)
					|| tribute.getSensing().hasLineOfSight(best)) {
				return best;
			}
			if (ignoredFirst == null) {
				ignoredFirst = best;
			} else {
				ignoredSecond = best;
			}
		}
		return null;
	}
}
