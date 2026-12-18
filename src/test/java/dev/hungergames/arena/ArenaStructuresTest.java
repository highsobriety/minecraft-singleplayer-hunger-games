package dev.hungergames.arena;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

	@Test
	void rareStructuresArePossibleButUncommon() {
		assertTrue(GamesConfig.STRUCTURE_VOLCANO_CHANCE > 0.0D && GamesConfig.STRUCTURE_VOLCANO_CHANCE < 0.2D,
				"the volcano should be a rare structure");
		assertTrue(GamesConfig.STRUCTURE_GHOST_TOWN_CHANCE > 0.0D
				&& GamesConfig.STRUCTURE_GHOST_TOWN_CHANCE < 0.3D,
				"the ghost town should be rare but more common than the volcano");
		assertTrue(GamesConfig.STRUCTURE_VOLCANO_CHANCE + GamesConfig.STRUCTURE_GHOST_TOWN_CHANCE < 0.35D,
				"most structures should still be the six common kinds");
		assertEquals(8, ArenaStructures.StructureKind.values().length);
		assertTrue(ArenaStructures.StructureKind.VOLCANO.isRare());
		assertTrue(ArenaStructures.StructureKind.GHOST_TOWN.isRare());
		assertTrue(!ArenaStructures.StructureKind.HUT.isRare());

		// Center-ring decor uses cacti and dry ruins in deserts, and style features in themed centers.
		List<ArenaCenterDecor.OutskirtFeature> desert = ArenaCenterDecor.featuresFor(ArenaTheme.DESERT,
				ArenaCenterStyle.CLASSIC);
		assertTrue(desert.contains(ArenaCenterDecor.OutskirtFeature.CACTUS),
				"desert outskirts must have cacti");
		assertTrue(desert.contains(ArenaCenterDecor.OutskirtFeature.RUIN),
				"desert outskirts must have small sandstone ruins");
		assertTrue(!desert.contains(ArenaCenterDecor.OutskirtFeature.LEAF_BUSH),
				"desert outskirts should not use leafy bushes");
		List<ArenaCenterDecor.OutskirtFeature> badlands = ArenaCenterDecor.featuresFor(ArenaTheme.BADLANDS,
				ArenaCenterStyle.BONFIRE);
		assertTrue(badlands.contains(ArenaCenterDecor.OutskirtFeature.CACTUS)
					&& badlands.contains(ArenaCenterDecor.OutskirtFeature.CAMP_LOG),
				"badlands keep cacti and add the center style feature");
		List<ArenaCenterDecor.OutskirtFeature> temperate = ArenaCenterDecor.featuresFor(ArenaTheme.TEMPERATE,
				ArenaCenterStyle.CLASSIC);
		assertTrue(temperate.contains(ArenaCenterDecor.OutskirtFeature.LEAF_BUSH)
					&& temperate.contains(ArenaCenterDecor.OutskirtFeature.FLOWERS)
					&& temperate.contains(ArenaCenterDecor.OutskirtFeature.RUIN),
				"temperate outskirts have bushes, flowers and small ruins");
		assertTrue(ArenaCenterDecor.featuresFor(ArenaTheme.TEMPERATE, ArenaCenterStyle.CRYSTAL_GEODE)
				.contains(ArenaCenterDecor.OutskirtFeature.CRYSTAL_CLUSTER));
		assertTrue(ArenaCenterDecor.featuresFor(ArenaTheme.TEMPERATE, ArenaCenterStyle.MUSHROOM_GROVE)
				.contains(ArenaCenterDecor.OutskirtFeature.MUSHROOM_CLUSTER));
		assertTrue(ArenaCenterDecor.featuresFor(ArenaTheme.TEMPERATE, ArenaCenterStyle.SCULPTURE)
				.contains(ArenaCenterDecor.OutskirtFeature.PEDESTAL));
		assertTrue(ArenaCenterDecor.featuresFor(ArenaTheme.TEMPERATE, ArenaCenterStyle.STONE_CIRCLE)
				.contains(ArenaCenterDecor.OutskirtFeature.STANDING_STONE));
		assertTrue(ArenaCenterDecor.featuresFor(ArenaTheme.TEMPERATE, ArenaCenterStyle.HEDGE_MAZE)
				.contains(ArenaCenterDecor.OutskirtFeature.HEDGE));
		assertTrue(ArenaCenterDecor.featuresFor(ArenaTheme.TEMPERATE, ArenaCenterStyle.AMPHITHEATER)
				.contains(ArenaCenterDecor.OutskirtFeature.RUIN));
		assertTrue(ArenaCenterDecor.outskirtSlotCount(46.0D) >= 12,
				"the center ring has enough slots for an even pattern");
		assertTrue(ArenaCenterDecor.outskirtSlotCount(82.0D) > ArenaCenterDecor.outskirtSlotCount(46.0D),
				"bigger arenas get more slots around the ring");

		RandomSource random = RandomSource.create(424242L);
		int samples = 100000;
		int volcanoes = 0;
		int ghostTowns = 0;
		Set<ArenaStructures.StructureKind> seen = EnumSet.noneOf(ArenaStructures.StructureKind.class);
		for (int i = 0; i < samples; i++) {
			ArenaStructures.StructureKind kind = ArenaStructures.chooseStructureType(random);
			seen.add(kind);
			if (kind == ArenaStructures.StructureKind.VOLCANO) {
				volcanoes++;
			} else if (kind == ArenaStructures.StructureKind.GHOST_TOWN) {
				ghostTowns++;
			}
		}
		assertTrue(seen.containsAll(EnumSet.allOf(ArenaStructures.StructureKind.class)),
				"all eight structure kinds must be possible, saw " + seen);
		double volcanoRate = volcanoes / (double) samples;
		double townRate = ghostTowns / (double) samples;
		assertTrue(Math.abs(volcanoRate - GamesConfig.STRUCTURE_VOLCANO_CHANCE) < 0.01D,
				"volcano rate should match the configured chance, got " + volcanoRate);
		assertTrue(Math.abs(townRate - GamesConfig.STRUCTURE_GHOST_TOWN_CHANCE) < 0.015D,
				"ghost town rate should match the configured chance, got " + townRate);
	}

	@Test
	void largeStructuresKeepClearanceAndFitTheRing() {
		assertEquals(GamesConfig.STRUCTURE_SPACING,
				ArenaStructures.minSeparation(ArenaStructures.StructureKind.HUT,
						ArenaStructures.StructureKind.TOWER), 1.0E-9D);
		for (ArenaStructures.StructureKind rare : new ArenaStructures.StructureKind[]{
				ArenaStructures.StructureKind.VOLCANO, ArenaStructures.StructureKind.GHOST_TOWN}) {
			for (ArenaStructures.StructureKind other : ArenaStructures.StructureKind.values()) {
				double needed = rare.halfSize() + other.halfSize() + 2.0D;
				assertTrue(ArenaStructures.minSeparation(rare, other) >= needed,
						"large structure pads must not overlap");
			}
		}
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		MatchSettings large = new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12);
		for (MatchSettings settings : new MatchSettings[]{small, large}) {
			double min = ArenaStructures.minStructureRadius(settings);
			double max = ArenaStructures.maxStructureRadius(settings);
			for (ArenaStructures.StructureKind kind : ArenaStructures.StructureKind.values()) {
				assertTrue(kind.halfSize() >= 3 && kind.halfSize() <= 7);
				assertTrue(max - min > kind.halfSize() * 2.0D,
						"the structure ring must have room for the full footprint of " + kind);
				assertTrue(max - kind.halfSize() > settings.arenaRadius(),
						"every structure footprint stays outside the flat base and inside the dome");
			}
		}

		// Structures need gentle, dry land and a filled foundation so pads never float.
		assertTrue(GamesConfig.STRUCTURE_FOUNDATION_DEPTH >= 4,
				"pads fill down far enough to reach the ground under a slope");
		assertTrue(ArenaStructures.fitsSiteFootprint(0, ArenaStructures.StructureKind.HUT));
		assertTrue(ArenaStructures.fitsSiteFootprint(GamesConfig.STRUCTURE_MAX_SITE_SLOPE,
				ArenaStructures.StructureKind.HUT));
		assertTrue(!ArenaStructures.fitsSiteFootprint(GamesConfig.STRUCTURE_MAX_SITE_SLOPE + 1,
				ArenaStructures.StructureKind.HUT), "cliff sites must be rejected for normal structures");
		assertTrue(ArenaStructures.fitsSiteFootprint(GamesConfig.STRUCTURE_RARE_MAX_SITE_SLOPE,
				ArenaStructures.StructureKind.GHOST_TOWN));
		assertTrue(!ArenaStructures.fitsSiteFootprint(GamesConfig.STRUCTURE_RARE_MAX_SITE_SLOPE + 1,
				ArenaStructures.StructureKind.GHOST_TOWN), "cliff sites must be rejected for rare structures");
		for (ArenaStructures.StructureKind kind : ArenaStructures.StructureKind.values()) {
			assertTrue(ArenaStructures.maxSiteHeightSpread(kind) >= 2
					&& ArenaStructures.maxSiteHeightSpread(kind) <= 6,
					"site slope limits stay gentle for " + kind);
		}
	}
}
