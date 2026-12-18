package dev.hungergames.arena;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the small trap rules: limited count, spread near the dome edge and clear of structures. */
class ArenaStructuresTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void trapsAreFewAndNearTheDomeEdge() {
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		MatchSettings medium = new MatchSettings(MatchSettings.MEDIUM_ARENA_RADIUS, 10, 23, 12);
		MatchSettings large = new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12);
		for (MatchSettings settings : new MatchSettings[]{small, medium, large}) {
			int target = ArenaStructures.trapTarget(settings);
			assertTrue(target >= GamesConfig.TRAP_MIN_COUNT && target <= GamesConfig.TRAP_MAX_COUNT);
			assertTrue(target >= 2 && target <= 3, "there should be a small number of traps: " + target);
			double min = ArenaStructures.minTrapRadius(settings);
			double max = ArenaStructures.maxTrapRadius(settings);
			assertTrue(min > settings.arenaRadius(), "traps stay outside the flat base");
			assertTrue(max < settings.domeRadius(), "traps stay inside the dome");
			assertTrue(settings.domeRadius() - max >= 7.0D,
					"traps stay clear of the dome so TNT cannot break it");
			assertTrue(max - min >= 10.0D, "the trap band needs room to spread the traps");
			assertTrue(max - min <= 25.0D, "traps stay near the dome edge, not across the whole ring");
		}
		assertTrue(ArenaStructures.trapTarget(large) >= ArenaStructures.trapTarget(small));
	}

	@Test
	void trapLimitsAndSpacingLeaveRoomForTheDome() {
		assertTrue(GamesConfig.TRAP_MIN_COUNT >= 1 && GamesConfig.TRAP_MAX_COUNT <= 4);
		assertTrue(GamesConfig.TRAP_MAX_COUNT >= GamesConfig.TRAP_MIN_COUNT);
		assertTrue(GamesConfig.TRAP_DOME_GAP >= 7.0D, "TNT traps need a safe gap from the glass dome");
		assertTrue(GamesConfig.TRAP_STRUCTURE_SPACING >= 8.0D, "traps should not sit inside structures");
		assertTrue(GamesConfig.TRAP_SPACING >= GamesConfig.TRAP_STRUCTURE_SPACING, "traps should be spread apart");
	}
}
