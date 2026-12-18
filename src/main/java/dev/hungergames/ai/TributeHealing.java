package dev.hungergames.ai;

import dev.hungergames.entity.TributeEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Timed healing for NPC tributes. Potions, golden apples, bandages and food take time to use,
 * and the item is consumed when the timer finishes. While using an item the brain keeps the
 * tribute still and does not fight.
 */
public final class TributeHealing {
	public enum Status {
		/** This tribute is not using a healing item. */
		NONE,
		/** The tribute is still standing still and using the item. */
		USING,
		/** The timer finished and the item was used up and applied. */
		FINISHED,
		/** The item was gone, the tribute died, or the tribute left the active state. */
		CANCELED
	}

	private static final class Session {
		private final TributeActions.HealKind kind;
		private int ticksLeft;

		private Session(TributeActions.HealKind kind, int ticks) {
			this.kind = kind;
			this.ticksLeft = ticks;
		}
	}

	private static final Map<UUID, Session> ACTIVE = new ConcurrentHashMap<>();

	private TributeHealing() {
	}

	/** Starts a timed heal with the best supply in the pack. Returns false if already healing or no supply. */
	public static boolean start(TributeEntity tribute) {
		if (tribute == null || !tribute.isAlive() || ACTIVE.containsKey(tribute.getUUID())) {
			return false;
		}
		TributeActions.HealKind kind = TributeActions.pickHealKind(tribute.getPack());
		if (kind == null) {
			return false;
		}
		int ticks = TributeActions.healUseTicks(kind);
		if (ticks <= 0) {
			return false;
		}
		ACTIVE.put(tribute.getUUID(), new Session(kind, ticks));
		TributeActions.playHealStartSound(tribute, kind);
		return true;
	}

	/** Advances an active heal by one tick and applies the effect when the timer reaches zero. */
	public static Status tick(TributeEntity tribute) {
		if (ACTIVE.isEmpty()) {
			return Status.NONE;
		}
		Session session = ACTIVE.get(tribute.getUUID());
		if (session == null) {
			return Status.NONE;
		}
		if (!tribute.isAlive() || !tribute.getTributeState().isActive()
				|| !TributeActions.hasHealKind(tribute, session.kind)) {
			ACTIVE.remove(tribute.getUUID());
			return Status.CANCELED;
		}
		if (--session.ticksLeft > 0) {
			return Status.USING;
		}
		ACTIVE.remove(tribute.getUUID());
		return TributeActions.applyHeal(tribute, session.kind) ? Status.FINISHED : Status.CANCELED;
	}

	public static boolean isHealing(TributeEntity tribute) {
		return tribute != null && !ACTIVE.isEmpty() && ACTIVE.containsKey(tribute.getUUID());
	}

	/** Ticks left before the active heal finishes, or 0 when not healing. */
	public static int remainingTicks(TributeEntity tribute) {
		Session session = tribute == null ? null : ACTIVE.get(tribute.getUUID());
		return session == null ? 0 : Math.max(0, session.ticksLeft);
	}

	public static void cancel(TributeEntity tribute) {
		if (tribute != null) {
			ACTIVE.remove(tribute.getUUID());
		}
	}

	public static void clear() {
		ACTIVE.clear();
	}
}
