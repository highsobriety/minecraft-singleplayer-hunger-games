package dev.hungergames.game;

/** Match-wide phase. Tributes have their own per-entity state machine (see {@code TributeState}). */
public enum GamesPhase {
	/** Tributes are frozen on their platforms while the on-screen countdown runs. */
	COUNTDOWN,
	/** The countdown reached zero; tributes are hunting. */
	RUNNING;

	public static GamesPhase byName(String name) {
		for (GamesPhase phase : values()) {
			if (phase.name().equals(name)) {
				return phase;
			}
		}
		return COUNTDOWN;
	}
}
