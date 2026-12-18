package dev.hungergames.ai;

/**
 * The tribute state machine. The default flow is:
 *
 * <pre>
 * SPAWNED -> COUNTDOWN -> LOOTING -> FIGHTING -> DEAD
 *                              ^          |
 *                              +----------+  (a tribute without a weapon goes back to chests)
 * </pre>
 *
 * COUNTDOWN and SPAWNED tributes are frozen and cannot be hurt. LOOTING and FIGHTING
 * tributes are active and ticked by their {@link TributeBrain}. DEAD is final.
 *
 * <p>New behaviors can be inserted by adding states here and updating
 * {@link #canTransitionTo(TributeState)} and the brain.</p>
 */
public enum TributeState {
	SPAWNED,
	COUNTDOWN,
	LOOTING,
	FIGHTING,
	DEAD;

	public boolean canTransitionTo(TributeState next) {
		return switch (this) {
			case SPAWNED -> next == COUNTDOWN || next == DEAD;
			case COUNTDOWN -> next == LOOTING || next == DEAD;
			case LOOTING -> next == FIGHTING || next == DEAD;
			case FIGHTING -> next == DEAD || next == LOOTING;
			case DEAD -> false;
		};
	}

	/** Frozen tributes hold their platform and ignore damage. */
	public boolean isFrozen() {
		return this == SPAWNED || this == COUNTDOWN;
	}

	/** Active tributes fight and can be hurt. */
	public boolean isActive() {
		return this == LOOTING || this == FIGHTING;
	}

	public static TributeState byName(String name) {
		for (TributeState state : values()) {
			if (state.name().equals(name)) {
				return state;
			}
		}
		return SPAWNED;
	}
}
