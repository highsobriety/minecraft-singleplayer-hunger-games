package dev.hungergames.ai;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.config.WeaponConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.List;

/**
 * Default tribute AI: rush a chest, grab useful gear, then hunt other tributes and the player.
 *
 * <p>The brain owns all per-tribute short-lived decisions. It only uses vanilla pathfinding
 * and look control, so it works without custom goals. Looting, healing, melee and arrow
 * helpers are shared with the other brains through {@link TributeActions}. To improve the AI,
 * either edit the marked TODO sections or implement a new {@link TributeBrain} and register it
 * in {@link TributeBrains}.</p>
 */
public final class SimpleTributeBrain implements TributeBrain {
	// --- shared runtime state -------------------------------------------------------------
	@Nullable
	private LivingEntity target;
	private int targetScanCooldown;
	private int attackCooldown;
	private int knifeCooldown;
	private int pathRetryCooldown;
	private int healCooldown;
	private int duelBackOffCooldown;
	private int cachedRemainingCombatants = 1;
	private int huntMoodTicks;
	private int huntMoodCooldown;
	@Nullable
	private LivingEntity stuckTarget;
	private int stuckTargetAttempts;
	@Nullable
	private LivingEntity ignoredTarget;
	private int ignoredTargetTicks;

	// --- looting state --------------------------------------------------------------------
	@Nullable
	private BlockPos chestPos;
	@Nullable
	private BlockPos excludedChest;
	private int lootCooldown;
	private int lootActions;
	private int lootPhaseTicks;
	private int lootThreatScanCooldown;
	private int chestCheckCooldown;
	private int stuckTicks;
	private double lastChestDistSqr = Double.MAX_VALUE;

	@Override
	public void onStateChanged(TributeEntity tribute, TributeState from, TributeState to) {
		TributeBow.cancel(tribute);
		if (from == TributeState.COUNTDOWN || to == TributeState.DEAD) {
			huntMoodTicks = 0;
			huntMoodCooldown = 0;
		}
		if (from == TributeState.LOOTING || to == TributeState.DEAD) {
			TributeChests.close(tribute);
		}
		if (to == TributeState.LOOTING) {
			// TODO(alliances): pick a team or partner here and share chest targets.
			target = null;
			targetScanCooldown = 0;
			attackCooldown = 0;
			knifeCooldown = 0;
			pathRetryCooldown = 0;
			healCooldown = 0;
			duelBackOffCooldown = 0;
			chestPos = null;
			excludedChest = null;
			lootCooldown = 0;
			lootActions = 0;
			lootPhaseTicks = 0;
			lootThreatScanCooldown = 0;
			chestCheckCooldown = 0;
			stuckTicks = 0;
			lastChestDistSqr = Double.MAX_VALUE;
			stuckTarget = null;
			stuckTargetAttempts = 0;
			ignoredTarget = null;
			ignoredTargetTicks = 0;
		} else if (to == TributeState.FIGHTING) {
			target = null;
			targetScanCooldown = 0;
			knifeCooldown = 0;
			pathRetryCooldown = 0;
			duelBackOffCooldown = 0;
			tribute.getNavigation().stop();
			tribute.stopLakeSwim();
			tribute.setSprinting(false);
			// Hold the best melee weapon while closing distance. A bow stays in the pack until needed.
			if (!GamesConfig.isMeleeWeapon(tribute.getMainHandItem())) {
				tribute.equipBestMeleeFromPack();
			}
		} else if (to == TributeState.DEAD) {
			target = null;
			tribute.getNavigation().stop();
			tribute.setSprinting(false);
		}
	}

	@Override
	public void onAttackedBy(TributeEntity tribute, LivingEntity attacker) {
		if (!tribute.isAlive() || !tribute.getTributeState().isActive()) {
			return;
		}
		if (!TributeActions.isHostileTarget(tribute, attacker)) {
			return;
		}
		// Being hit interrupts looting for an armed tribute. A weaponless tribute keeps looting
		// for a weapon instead of punching with bare hands.
		if (tribute.getTributeState() == TributeState.LOOTING && !TributeLootPolicy.needsLoot(tribute)) {
			tribute.setTributeState(TributeState.FIGHTING);
		}
		target = attacker;
		targetScanCooldown = GamesConfig.TARGET_SCAN_INTERVAL_TICKS;
	}

	@Override
	public void tick(TributeEntity tribute, TributeContext context) {
		if (tribute.level().isClientSide() || !tribute.isAlive()) {
			return;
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
		if (ignoredTargetTicks > 0) {
			ignoredTargetTicks--;
			if (ignoredTargetTicks == 0) {
				ignoredTarget = null;
			}
		}
		cachedRemainingCombatants = TributeActions.countLivingCombatants(tribute, context);
		updateHuntMood(tribute);
		if (tribute.consumeMovementStuck()) {
			recoverFromMovementStuck(tribute);
		}
		switch (tribute.getTributeState()) {
			case LOOTING -> tickLooting(tribute, context);
			case FIGHTING -> tickFighting(tribute, context);
			default -> {
			}
		}
	}

	/** Clears cooldowns and ignores a combat target that cannot be reached after repeated stuck moves. */
	private void recoverFromMovementStuck(TributeEntity tribute) {
		pathRetryCooldown = 0;
		duelBackOffCooldown = 0;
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
		ignoredTarget = target;
		ignoredTargetTicks = GamesConfig.STUCK_TARGET_IGNORE_TICKS;
		target = null;
		targetScanCooldown = 0;
		stuckTarget = null;
		stuckTargetAttempts = 0;
	}

	private boolean idleRepathDue(TributeEntity tribute, int cooldown) {
		return cooldown > 0 && !tribute.hasActiveMovementPath() && tribute.isSprinting();
	}

	/** Rolls short late-game hunt moods, using the same chances as the smart brain. */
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
		double chance = SmartTributeBrain.lateGameHuntChance(cachedRemainingCombatants);
		if (chance <= 0.0D) {
			return;
		}
		huntMoodCooldown = GamesConfig.LATE_GAME_HUNT_DECISION_INTERVAL_TICKS;
		if (tribute.getRandom().nextDouble() >= chance) {
			return;
		}
		int min = Math.min(GamesConfig.LATE_GAME_HUNT_MIN_TICKS, GamesConfig.LATE_GAME_HUNT_MAX_TICKS);
		int max = Math.max(GamesConfig.LATE_GAME_HUNT_MIN_TICKS, GamesConfig.LATE_GAME_HUNT_MAX_TICKS);
		huntMoodTicks = Mth.nextInt(tribute.getRandom(), min, max);
		huntMoodCooldown = 0;
	}

	private boolean isHunting() {
		return huntMoodTicks > 0;
	}

	// ======================================================================================
	// Looting
	// ======================================================================================

	private void tickLooting(TributeEntity tribute, TributeContext context) {
		lootPhaseTicks++;
		if (lootPhaseTicks > GamesConfig.LOOT_PHASE_TIMEOUT_TICKS) {
			// Safety valve: never let a stuck looter delay the match forever.
			tribute.setTributeState(TributeState.FIGHTING);
			return;
		}

		// Late game: in a hunt mood, an armed tribute stops looting and goes looking for a rival.
		if (!TributeLootPolicy.needsLoot(tribute) && isHunting()) {
			tribute.setTributeState(TributeState.FIGHTING);
			return;
		}

		// Quick reaction to a visible nearby enemy while looting. A weaponless tribute keeps
		// running to the chests instead of punching with bare hands.
		if (lootThreatScanCooldown-- <= 0) {
			lootThreatScanCooldown = 5;
			if (!TributeLootPolicy.needsLoot(tribute)) {
				LivingEntity threat = findLootThreat(tribute);
				if (threat != null) {
					tribute.setTributeState(TributeState.FIGHTING);
					target = threat;
					targetScanCooldown = GamesConfig.TARGET_SCAN_INTERVAL_TICKS;
					return;
				}
			}
		}

		// Do not rescan the chest and pack every tick while running toward the chest.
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
			chestPos = TributeActions.findNearestChestWithLoot(tribute, context, excludedChest);
			excludedChest = null;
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
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				boolean moved = TributeRoam.moveToward(tribute, context, new Vec3(chestPos.getX() + 0.5,
						chestPos.getY(), chestPos.getZ() + 0.5), GamesConfig.TRIBUTE_RUN_SPEED,
						GamesConfig.ROAM_WAYPOINT_STEP);
				pathRetryCooldown = GamesConfig.LOOT_REPATH_INTERVAL_TICKS;
				tribute.setSprinting(moved);
			}
			// If pathfinding cannot get us closer, try a different chest.
			if (distSqr < lastChestDistSqr - 0.5D) {
				lastChestDistSqr = distSqr;
				stuckTicks = 0;
			} else if (++stuckTicks > GamesConfig.LOOT_STUCK_TICKS) {
				excludedChest = chestPos;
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
		for (LivingEntity candidate : tribute.level().getEntitiesOfClass(
				LivingEntity.class, tribute.getBoundingBox().inflate(GamesConfig.LOOT_THREAT_RANGE),
				candidate -> TributeActions.isHostileTarget(tribute, candidate))) {
			double distSqr = tribute.distanceToSqr(candidate);
			if (distSqr >= bestDistSqr || !tribute.getSensing().hasLineOfSight(candidate)) {
				continue;
			}
			if (TributeStealth.isSneaking(candidate)) {
				if (!observerAloneComputed) {
					observerAlone = TributeActions.isObserverAlone(tribute);
					observerAloneComputed = true;
				}
				if (!TributeStealth.canSpotSneaking(observerAlone, false, Math.sqrt(distSqr),
						GamesConfig.LOOT_THREAT_RANGE, tribute.getRandom())) {
					continue;
				}
			}
			bestDistSqr = distSqr;
			best = candidate;
		}
		return best;
	}

	// ======================================================================================
	// Fighting
	// ======================================================================================

	private void tickFighting(TributeEntity tribute, TributeContext context) {
		int remaining = cachedRemainingCombatants;
		boolean lateGameHunt = isHunting();
		// Using a healing item takes time. The tribute stands still and does not fight.
		if (handleHealing(tribute)) {
			return;
		}
		// Use carried supplies when hurt. This keeps food and potions meaningful for NPCs.
		if (tribute.getHealth() < Math.min(GamesConfig.HEAL_THRESHOLD, tribute.getMaxHealth())
				&& healCooldown <= 0 && TributeActions.hasHealingItem(tribute)) {
			if (TributeHealing.start(tribute)) {
				tribute.getNavigation().stop();
				tribute.stopLakeSwim();
				tribute.setSprinting(false);
				return;
			}
			healCooldown = GamesConfig.HEAL_DECISION_INTERVAL_TICKS;
		}

		if (handleDuelBreak(tribute, context)) {
			return;
		}

		if (targetScanCooldown <= 0 || target == null || !TributeActions.isHostileTarget(tribute, target)) {
			targetScanCooldown = lateGameHunt
					? Mth.nextInt(tribute.getRandom(), GamesConfig.LATE_GAME_TARGET_SCAN_INTERVAL_TICKS,
							Math.max(GamesConfig.LATE_GAME_TARGET_SCAN_INTERVAL_TICKS,
									GamesConfig.LATE_GAME_TARGET_SCAN_MAX_INTERVAL_TICKS))
					: GamesConfig.TARGET_SCAN_INTERVAL_TICKS;
			LivingEntity found = findTarget(tribute, context);
			if (found != null) {
				target = found;
			} else if (target != null && !TributeActions.isHostileTarget(tribute, target)) {
				target = null;
			}
		}

		// TODO(zones): with no target, move toward the safe zone or a random event instead of idling.
		if (target == null) {
			tribute.getNavigation().stop();
			tribute.setSprinting(false);
			return;
		}

		double distSqr = tribute.distanceToSqr(target);
		double dist = Math.sqrt(distSqr);
		if (!TributeBow.isDrawing(tribute) && knifeCooldown <= 0
				&& TributeActions.tryThrowKnife(tribute, target, dist)) {
			knifeCooldown = WeaponConfig.THROWING_KNIFE_NPC_COOLDOWN_TICKS;
			return;
		}
		boolean hasBow = TributeLootPolicy.hasBow(tribute) && TributeLootPolicy.countArrows(tribute) > 0;
		boolean holdingBow = tribute.getMainHandItem().getItem() instanceof BowItem;
		boolean hasMelee = GamesConfig.isMeleeWeapon(tribute.getMainHandItem())
				|| tribute.findBestMeleeInPack() != null;

		// Bow users shoot from range, then switch to melee when the target gets close.
		boolean useBow = false;
		if (hasBow) {
			if (holdingBow) {
				useBow = dist >= 4.5D || !hasMelee;
			} else {
				useBow = dist >= GamesConfig.BOW_MIN_RANGE && dist <= GamesConfig.BOW_MAX_RANGE;
			}
		}

		if (useBow) {
			tickBowAttack(tribute, target, dist, context);
		} else {
			tickMeleeAttack(tribute, target, dist, holdingBow, context);
		}
	}

	/** Advances a timed heal while the tribute stands still. */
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

	/** Backs away from a duel partner during a mutual break. Healing is handled above. */
	private boolean handleDuelBreak(TributeEntity tribute, TributeContext context) {
		TributeEntity partner = TributeDuels.findBreakPartner(tribute);
		if (partner == null) {
			return false;
		}
		double backOffSqr = GamesConfig.DUEL_BACK_OFF_DISTANCE * GamesConfig.DUEL_BACK_OFF_DISTANCE;
		if (tribute.distanceToSqr(partner) < backOffSqr) {
			if (idleRepathDue(tribute, duelBackOffCooldown)) {
				duelBackOffCooldown = 0;
			}
			if (duelBackOffCooldown-- <= 0) {
				Vec3 spot = TrapSensor.findSafeSpotAway(tribute.level(), tribute.position(), partner.position(),
						GamesConfig.DUEL_BACK_OFF_DISTANCE);
				if (spot != null) {
					boolean moved = TributeRoam.moveToward(tribute, context, spot,
							GamesConfig.TRIBUTE_RUN_SPEED, GamesConfig.ROAM_WAYPOINT_STEP);
					tribute.setSprinting(moved);
				} else {
					tribute.setSprinting(false);
				}
				duelBackOffCooldown = 5;
			}
		} else {
			tribute.getNavigation().stop();
			tribute.stopLakeSwim();
			tribute.setSprinting(false);
		}
		return true;
	}

	private void tickBowAttack(TributeEntity tribute, LivingEntity target, double dist, TributeContext context) {
		if (!(tribute.getMainHandItem().getItem() instanceof BowItem) && !tribute.equipBowFromPack()) {
			TributeBow.cancel(tribute);
			return;
		}
		if (dist > 14.0D) {
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				boolean moved = TributeRoam.moveToward(tribute, context, target.position(),
						GamesConfig.TRIBUTE_RUN_SPEED, GamesConfig.ROAM_WAYPOINT_STEP);
				tribute.setSprinting(moved);
				pathRetryCooldown = 5;
			}
		} else {
			tribute.setSprinting(false);
			tribute.getNavigation().stop();
			tribute.stopLakeSwim();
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
			// TODO(smarter AI): add strafing, jump attacks, or shield use here.
			if (idleRepathDue(tribute, pathRetryCooldown)) {
				pathRetryCooldown = 0;
			}
			if (pathRetryCooldown-- <= 0) {
				boolean moved = TributeRoam.moveToward(tribute, context, target.position(),
						GamesConfig.TRIBUTE_RUN_SPEED, GamesConfig.ROAM_WAYPOINT_STEP);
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

	@Nullable
	private LivingEntity findTarget(TributeEntity tribute, TributeContext context) {
		LivingEntity best = findNearestTarget(tribute, GamesConfig.TARGET_RANGE);
		if (best != null) {
			return best;
		}
		boolean hunt = isHunting();
		// Nothing in normal range: the last enemy or a late-game hunt mood searches the whole arena.
		if (hunt || TributeActions.isPlayerLastEnemy(tribute, context)) {
			double range = Math.max(Math.max(GamesConfig.TARGET_RANGE, GamesConfig.LAST_ENEMY_RANGE),
					context.roamRadius() * 2.0D + 8.0D);
			best = findNearestTarget(tribute, range);
			if (best != null) {
				return best;
			}
		}
		return null;
	}

	@Nullable
	private LivingEntity findNearestTarget(TributeEntity tribute, double range) {
		boolean observerAlone = false;
		boolean observerAloneComputed = false;
		List<LivingEntity> candidates = tribute.level().getEntitiesOfClass(
				LivingEntity.class, tribute.getBoundingBox().inflate(range),
				candidate -> TributeActions.isHostileTarget(tribute, candidate));
		LivingEntity ignoredFirst = null;
		LivingEntity ignoredSecond = null;
		// Pick the nearest visible enemy. At most three line-of-sight checks are done per scan.
		for (int attempt = 0; attempt < 3; attempt++) {
			LivingEntity best = null;
			double bestScore = Double.MAX_VALUE;
			for (LivingEntity candidate : candidates) {
				if (candidate == ignoredFirst || candidate == ignoredSecond) {
					continue;
				}
				double distSqr = tribute.distanceToSqr(candidate);
				if (candidate == ignoredTarget && ignoredTargetTicks > 0
						&& distSqr > GamesConfig.NEAR_ENEMY_RANGE * GamesConfig.NEAR_ENEMY_RANGE) {
					continue;
				}
				// A sneaking target is much harder to notice. The roll is per scan and only affects
				// picking a new target; an existing target or attacker is kept. Only sneaking targets
				// need the square root and notice roll.
				if (TributeStealth.isSneaking(candidate)) {
					if (!observerAloneComputed) {
						observerAlone = TributeActions.isObserverAlone(tribute);
						observerAloneComputed = true;
					}
					if (!TributeStealth.canSpotSneaking(observerAlone, false, Math.sqrt(distSqr), range,
							tribute.getRandom())) {
						continue;
					}
				}
				double score = distSqr;
				// Small stickiness bonus for the current target so tributes do not flip-flop every scan.
				if (candidate == target) {
					score *= 0.8D;
				}
				if (score < bestScore) {
					bestScore = score;
					best = candidate;
				}
			}
			if (best == null) {
				return null;
			}
			if (best == target || tribute.getSensing().hasLineOfSight(best)) {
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

	/** Returns true if {@code candidate} is a living enemy for {@code attacker}. */
	public static boolean isHostileTarget(TributeEntity attacker, LivingEntity candidate) {
		return TributeActions.isHostileTarget(attacker, candidate);
	}
}
