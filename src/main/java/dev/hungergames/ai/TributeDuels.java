package dev.hungergames.ai;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short-lived memory of fights between two NPC tributes.
 *
 * <p>When two tributes hurt each other enough in a short time, they may both back off for a few
 * seconds to heal. During the break neither one targets the other. The break ends on its own, so
 * they can fight again afterwards. Uses level game time, so it needs no ticking or saving.</p>
 *
 * <p>Duel state is stored in both directions in a nested map, so checking whether a pair is on
 * break is one lookup and does not create a temporary pair key for every target check.</p>
 */
public final class TributeDuels {
	private static final class DuelState {
		private double accumulatedDamage;
		private long lastHitTick = Long.MIN_VALUE;
		private long breakUntilTick;
	}

	private static final Map<UUID, Map<UUID, DuelState>> DUELS = new ConcurrentHashMap<>();

	private TributeDuels() {
	}

	/** Pure rule: true when enough damage was traded and the chance roll succeeds. */
	public static boolean shouldBreak(double accumulatedDamage, double chanceRoll) {
		return shouldBreak(accumulatedDamage, chanceRoll, Integer.MAX_VALUE);
	}

	/** Duel break chance for the number of living combatants left; lower in the late game. */
	public static double breakChance(int remainingCombatants) {
		if (remainingCombatants <= GamesConfig.LATE_GAME_NO_DUEL_BREAK_COMBATANTS) {
			return 0.0D;
		}
		double pressure = SmartTributeBrain.lateGamePressure(remainingCombatants);
		return GamesConfig.DUEL_BREAK_CHANCE
				* (1.0D - pressure * (1.0D - GamesConfig.LATE_GAME_DUEL_BREAK_FACTOR));
	}

	/** Pure late-game rule: also checks the remaining combatant count before breaking. */
	public static boolean shouldBreak(double accumulatedDamage, double chanceRoll, int remainingCombatants) {
		return accumulatedDamage >= GamesConfig.DUEL_BREAK_DAMAGE_THRESHOLD
				&& chanceRoll < breakChance(remainingCombatants);
	}

	/** Records damage one tribute dealt to another. May start a mutual break. */
	public static void recordHit(TributeEntity attacker, TributeEntity victim, float damage) {
		if (attacker == null || victim == null || attacker == victim) {
			return;
		}
		if (!attacker.isAlive() || !victim.isAlive()) {
			return;
		}
		if (!attacker.getTributeState().isActive() || !victim.getTributeState().isActive()) {
			return;
		}
		// A bloodthirsty tribute goes for the kill and does not agree to a mutual break.
		if (attacker.isBloodthirsty() || victim.isBloodthirsty()) {
			return;
		}
		long now = attacker.level().getGameTime();
		DuelState state = getOrCreateState(attacker.getUUID(), victim.getUUID());
		if (state.breakUntilTick > now) {
			return;
		}
		if (now - state.lastHitTick > GamesConfig.DUEL_MEMORY_TICKS) {
			state.accumulatedDamage = 0.0D;
		}
		state.accumulatedDamage += Math.max(0.0F, damage);
		state.lastHitTick = now;
		int remaining = TributeActions.countLivingCombatants(attacker, attacker.getCurrentContext());
		if (shouldBreak(state.accumulatedDamage, attacker.getRandom().nextDouble(), remaining)) {
			int min = Math.max(1, GamesConfig.DUEL_BREAK_MIN_TICKS);
			int max = Math.max(min, GamesConfig.DUEL_BREAK_MAX_TICKS);
			state.breakUntilTick = now + Mth.nextInt(attacker.getRandom(), min, max);
			state.accumulatedDamage = 0.0D;
			TributeChatter.duelBreak(attacker);
			TributeChatter.duelBreak(victim);
		}
	}

	/** True while the two tributes are taking a break from each other. */
	public static boolean isOnBreak(TributeEntity first, TributeEntity second) {
		if (first == null || second == null || first == second || DUELS.isEmpty()) {
			return false;
		}
		UUID firstId = first.getUUID();
		Map<UUID, DuelState> opponentMap = DUELS.get(firstId);
		if (opponentMap == null) {
			return false;
		}
		UUID secondId = second.getUUID();
		DuelState state = opponentMap.get(secondId);
		if (state == null) {
			return false;
		}
		long now = first.level().getGameTime();
		if (state.breakUntilTick > now) {
			return true;
		}
		if (state.breakUntilTick != 0 && now - state.breakUntilTick > GamesConfig.DUEL_MEMORY_TICKS) {
			removePair(firstId, secondId, state);
		}
		return false;
	}

	/**
	 * Finds the other tribute this tribute is currently taking a break with, if it is nearby.
	 * Used by brains to back away and heal.
	 */
	@Nullable
	public static TributeEntity findBreakPartner(TributeEntity tribute) {
		if (tribute.isBloodthirsty() || DUELS.isEmpty()) {
			return null;
		}
		UUID self = tribute.getUUID();
		Map<UUID, DuelState> opponentMap = DUELS.get(self);
		if (opponentMap == null || opponentMap.isEmpty()) {
			return null;
		}
		long now = tribute.level().getGameTime();
		double search = GamesConfig.DUEL_BACK_OFF_DISTANCE + 16.0D;
		for (Map.Entry<UUID, DuelState> entry : opponentMap.entrySet()) {
			if (entry.getValue().breakUntilTick <= now) {
				continue;
			}
			UUID wanted = entry.getKey();
			for (TributeEntity other : tribute.level().getEntitiesOfClass(TributeEntity.class,
					tribute.getBoundingBox().inflate(search),
					other -> other.getUUID().equals(wanted))) {
				if (other.isAlive() && other.getTributeState().isActive()) {
					return other;
				}
			}
		}
		return null;
	}

	/** Removes all duel memory of a tribute, for example when it dies. */
	public static void remove(TributeEntity tribute) {
		if (tribute == null) {
			return;
		}
		UUID self = tribute.getUUID();
		Map<UUID, DuelState> opponents = DUELS.remove(self);
		if (opponents == null) {
			return;
		}
		for (UUID other : opponents.keySet()) {
			Map<UUID, DuelState> otherMap = DUELS.get(other);
			if (otherMap != null) {
				otherMap.remove(self);
				if (otherMap.isEmpty()) {
					DUELS.remove(other, otherMap);
				}
			}
		}
	}

	/** Clears every duel memory, for example between matches. */
	public static void clear() {
		DUELS.clear();
	}

	private static DuelState getOrCreateState(UUID firstId, UUID secondId) {
		Map<UUID, DuelState> firstMap = DUELS.computeIfAbsent(firstId, ignored -> new ConcurrentHashMap<>());
		DuelState state = firstMap.get(secondId);
		if (state != null) {
			return state;
		}
		DuelState fresh = new DuelState();
		DuelState existing = firstMap.putIfAbsent(secondId, fresh);
		state = existing != null ? existing : fresh;
		DUELS.computeIfAbsent(secondId, ignored -> new ConcurrentHashMap<>()).putIfAbsent(firstId, state);
		return state;
	}

	private static void removePair(UUID firstId, UUID secondId, DuelState expected) {
		Map<UUID, DuelState> firstMap = DUELS.get(firstId);
		if (firstMap != null) {
			firstMap.remove(secondId, expected);
			if (firstMap.isEmpty()) {
				DUELS.remove(firstId, firstMap);
			}
		}
		Map<UUID, DuelState> secondMap = DUELS.get(secondId);
		if (secondMap != null) {
			secondMap.remove(firstId, expected);
			if (secondMap.isEmpty()) {
				DUELS.remove(secondId, secondMap);
			}
		}
	}
}
