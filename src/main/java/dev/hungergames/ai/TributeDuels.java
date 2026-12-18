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
 */
public final class TributeDuels {
	private static final class DuelState {
		private double accumulatedDamage;
		private long lastHitTick = Long.MIN_VALUE;
		private long breakUntilTick;
	}

	private record Pair(UUID a, UUID b) {
		Pair {
			if (a.compareTo(b) > 0) {
				UUID tmp = a;
				a = b;
				b = tmp;
			}
		}
	}

	private static final Map<Pair, DuelState> DUELS = new ConcurrentHashMap<>();

	private TributeDuels() {
	}

	/** Pure rule: true when enough damage was traded and the chance roll succeeds. */
	public static boolean shouldBreak(double accumulatedDamage, double chanceRoll) {
		return accumulatedDamage >= GamesConfig.DUEL_BREAK_DAMAGE_THRESHOLD
				&& chanceRoll < GamesConfig.DUEL_BREAK_CHANCE;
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
		Pair key = new Pair(attacker.getUUID(), victim.getUUID());
		DuelState state = DUELS.computeIfAbsent(key, ignored -> new DuelState());
		if (state.breakUntilTick > now) {
			return;
		}
		if (now - state.lastHitTick > GamesConfig.DUEL_MEMORY_TICKS) {
			state.accumulatedDamage = 0.0D;
		}
		state.accumulatedDamage += Math.max(0.0F, damage);
		state.lastHitTick = now;
		if (shouldBreak(state.accumulatedDamage, attacker.getRandom().nextDouble())) {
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
		if (first == null || second == null || first == second) {
			return false;
		}
		long now = first.level().getGameTime();
		Pair key = new Pair(first.getUUID(), second.getUUID());
		DuelState state = DUELS.get(key);
		if (state == null) {
			return false;
		}
		if (state.breakUntilTick > now) {
			return true;
		}
		if (state.breakUntilTick != 0 && now - state.breakUntilTick > GamesConfig.DUEL_MEMORY_TICKS) {
			DUELS.remove(key, state);
		}
		return false;
	}

	/**
	 * Finds the other tribute this tribute is currently taking a break with, if it is nearby.
	 * Used by brains to back away and heal.
	 */
	@Nullable
	public static TributeEntity findBreakPartner(TributeEntity tribute) {
		if (tribute.isBloodthirsty()) {
			return null;
		}
		long now = tribute.level().getGameTime();
		UUID partnerId = null;
		for (Map.Entry<Pair, DuelState> entry : DUELS.entrySet()) {
			if (entry.getValue().breakUntilTick <= now) {
				continue;
			}
			Pair pair = entry.getKey();
			if (pair.a.equals(tribute.getUUID())) {
				partnerId = pair.b;
				break;
			}
			if (pair.b.equals(tribute.getUUID())) {
				partnerId = pair.a;
				break;
			}
		}
		if (partnerId == null) {
			return null;
		}
		UUID wanted = partnerId;
		double search = GamesConfig.DUEL_BACK_OFF_DISTANCE + 16.0D;
		for (TributeEntity other : tribute.level().getEntitiesOfClass(TributeEntity.class,
				tribute.getBoundingBox().inflate(search),
				other -> other.getUUID().equals(wanted))) {
			if (other.isAlive() && other.getTributeState().isActive()) {
				return other;
			}
		}
		return null;
	}

	/** Removes all duel memory of a tribute, for example when it dies. */
	public static void remove(TributeEntity tribute) {
		UUID id = tribute.getUUID();
		DUELS.keySet().removeIf(pair -> pair.a.equals(id) || pair.b.equals(id));
	}

	/** Clears every duel memory, for example between matches. */
	public static void clear() {
		DUELS.clear();
	}
}
