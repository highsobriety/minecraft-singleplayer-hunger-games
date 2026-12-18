package dev.hungergames.game;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that the default arena keeps platforms well apart and far from the loot chests. */
class ArenaBalanceTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void platformsAreSpreadOutAndFarFromWeapons() {
		MatchSettings settings = MatchSettings.defaults();
		double ringRadius = settings.platformRingRadius();
		double spacing = 2.0D * Math.PI * ringRadius / settings.platformCount();
		assertTrue(spacing >= 5.5D, "platform centers should be at least 5.5 blocks apart, was " + spacing);

		double outerChestRadius = GamesConfig.CORNUCOPIA_CHEST_RADII[GamesConfig.CORNUCOPIA_CHEST_RADII.length - 1];
		double gap = ringRadius - outerChestRadius;
		assertTrue(gap >= 12.0D, "platforms should be at least 12 blocks behind the outer chests, was " + gap);
	}
}
