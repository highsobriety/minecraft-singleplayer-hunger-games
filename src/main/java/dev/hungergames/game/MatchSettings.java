package dev.hungergames.game;

import dev.hungergames.config.GamesConfig;
import net.minecraft.util.Mth;

/**
 * Options chosen in the setup screen for one match.
 *
 * <p>The arena shape (platform ring, plaza, forest ring, tree count, dome) is derived from
 * {@code arenaRadius}, so a small or large arena still stays in proportion. The dome always
 * grows with the arena. {@code structures} turns on random buildings and giant trees with
 * extra loot chests inside the arena. {@code spectator} makes the player a spectator
 * camera above the Cornucopia instead of a tribute. {@code hungerGamesNames} switches
 * tribute names from the default set to the 74th Hunger Games names.</p>
 */
public record MatchSettings(int arenaRadius, int countdownSeconds, int tributeCount, int chestCount,
		boolean structures, boolean spectator, boolean hungerGamesNames) {
	/**
	 * Horn size presets. The flat bases are radius 42, 54 and 70, with domes 351, 451 and 583
	 * blocks wide. This is one small step down from the old huge presets: each preset still
	 * feels big, but the natural ring around the flat center is not too huge.
	 */
	public static final int SMALL_ARENA_RADIUS = 42;
	public static final int MEDIUM_ARENA_RADIUS = 54;
	public static final int LARGE_ARENA_RADIUS = 70;
	public static final int MIN_ARENA_RADIUS = 28;
	public static final int MAX_ARENA_RADIUS = 78;
	public static final int MIN_COUNTDOWN_SECONDS = 3;
	public static final int MAX_COUNTDOWN_SECONDS = 60;
	public static final int MIN_TRIBUTE_COUNT = 1;
	/** Play mode holds 23 NPCs because the player is the 24th tribute. */
	public static final int MAX_TRIBUTE_COUNT = GamesConfig.GAME_TRIBUTE_COUNT;
	/** Spectator mode allows 24 NPCs because one AI fills the player's spot. */
	public static final int MAX_SPECTATOR_TRIBUTE_COUNT = GamesConfig.SPECTATOR_TRIBUTE_COUNT;
	public static final int MIN_CHEST_COUNT = 4;
	public static final int MAX_CHEST_COUNT = 24;

	/** Older callers without the structures option get structures turned on. */
	public MatchSettings(int arenaRadius, int countdownSeconds, int tributeCount, int chestCount) {
		this(arenaRadius, countdownSeconds, tributeCount, chestCount, true, false, false);
	}

	/** Older callers without the spectator option stay in play mode. */
	public MatchSettings(int arenaRadius, int countdownSeconds, int tributeCount, int chestCount, boolean structures) {
		this(arenaRadius, countdownSeconds, tributeCount, chestCount, structures, false, false);
	}

	/** Callers without the name preset option use the default tribute names. */
	public MatchSettings(int arenaRadius, int countdownSeconds, int tributeCount, int chestCount,
			boolean structures, boolean spectator) {
		this(arenaRadius, countdownSeconds, tributeCount, chestCount, structures, spectator, false);
	}

	public static MatchSettings defaults() {
		return new MatchSettings(MEDIUM_ARENA_RADIUS, GamesConfig.COUNTDOWN_SECONDS,
				GamesConfig.GAME_TRIBUTE_COUNT, GamesConfig.CORNUCOPIA_CHEST_COUNT, true, false, false);
	}

	public MatchSettings {
		arenaRadius = Mth.clamp(arenaRadius, MIN_ARENA_RADIUS, MAX_ARENA_RADIUS);
		countdownSeconds = Mth.clamp(countdownSeconds, MIN_COUNTDOWN_SECONDS, MAX_COUNTDOWN_SECONDS);
		int maxTributes = spectator ? MAX_SPECTATOR_TRIBUTE_COUNT : MAX_TRIBUTE_COUNT;
		tributeCount = Mth.clamp(tributeCount, MIN_TRIBUTE_COUNT, maxTributes);
		chestCount = Mth.clamp(chestCount, MIN_CHEST_COUNT, MAX_CHEST_COUNT);
	}

	/** Flat base area width in blocks (diameter including the center column). */
	public int diameter() {
		return arenaRadius * 2 + 1;
	}

	/** Full dome width in blocks, including the natural ring around the base. */
	public int domeDiameter() {
		return (int) Math.floor(domeRadius()) * 2 + 1;
	}

	/** Play mode adds a platform 0 for the player; spectator mode uses a platform for every tribute. */
	public int platformCount() {
		return spectator ? tributeCount : tributeCount + 1;
	}

	public double scale() {
		return arenaRadius / (double) GamesConfig.ARENA_RADIUS;
	}

	/**
	 * Radius of the platform ring. Scales with the arena, but never drops below the radius
	 * needed to keep {@link GamesConfig#MIN_PLATFORM_SPACING} blocks between platform centers.
	 */
	public double platformRingRadius() {
		double scaled = GamesConfig.PLATFORM_RING_RADIUS * scale();
		double minRadius = GamesConfig.MIN_PLATFORM_SPACING * platformCount() / (2.0D * Math.PI);
		double radius = Math.max(scaled, minRadius);
		return Math.ceil(radius * 2.0D) / 2.0D;
	}

	/** Radius of the force-field dome: the flat base plus a wide natural ring of untouched land. */
	public double domeRadius() {
		double scaled = GamesConfig.DOME_RADIUS * scale();
		double withNaturalRing = Math.max(scaled, arenaRadius + GamesConfig.MIN_NATURAL_RING);
		return Math.round(withNaturalRing * 2.0D) / 2.0D;
	}

	/** Full playable radius for tributes, from the middle out to near the dome wall. */
	public int roamRadius() {
		return GamesConfig.roamRadiusFor(arenaRadius);
	}

	public double plazaRadius() {
		// The Cornucopia needs at least the default plaza size, even in a small arena.
		return Math.max(GamesConfig.PLAZA_RADIUS, Math.round(GamesConfig.PLAZA_RADIUS * scale() * 2.0D) / 2.0D);
	}

	/** Inner radius of the themed forest ring inside the flat base. */
	public double forestInnerRadius() {
		return Math.max(plazaRadius() + 4.0D, arenaRadius - 6.0D);
	}

	public int treeMaxCount() {
		return Mth.clamp((int) Math.round(GamesConfig.TREE_MAX_COUNT * scale() * scale()), 8, 120);
	}

	public int treeAttempts() {
		return Math.max(60, treeMaxCount() * 5);
	}
}
