package dev.hungergames.arena;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.world.entity.EntityType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the larger presets, the natural ring and the closed underground dome shell. */
class ArenaDomeTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void presetsAreLargerWithNaturalRingAndDome() {
		int[] presets = {MatchSettings.SMALL_ARENA_RADIUS, MatchSettings.MEDIUM_ARENA_RADIUS,
				MatchSettings.LARGE_ARENA_RADIUS};
		for (int radius : presets) {
			MatchSettings settings = new MatchSettings(radius, 10, GamesConfig.GAME_TRIBUTE_COUNT, 12);
			double ring = settings.platformRingRadius();
			double spacing = 2.0D * Math.PI * ring / settings.platformCount();
			assertTrue(spacing >= GamesConfig.MIN_PLATFORM_SPACING,
					"preset " + radius + " has too little platform spacing: " + spacing);
			assertTrue(ring + GamesConfig.PLATFORM_HALF_SIZE + 1.0D < settings.arenaRadius(),
					"platforms must fit inside the flat base for preset " + radius);
			assertTrue(settings.forestInnerRadius() > ring,
					"the forest ring must sit outside the platforms for preset " + radius);
			assertTrue(settings.domeRadius() >= settings.arenaRadius() + 10.0D,
					"preset " + radius + " needs a natural ring before the dome");
		}
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		MatchSettings medium = new MatchSettings(MatchSettings.MEDIUM_ARENA_RADIUS, 10, 23, 12);
		MatchSettings large = new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12);
		assertEquals(42, MatchSettings.SMALL_ARENA_RADIUS, "small flat base is a step smaller");
		assertEquals(85, small.diameter(), "small flat base diameter matches radius 42");
		assertEquals(351, small.domeDiameter(), "small dome is slightly smaller but still wide");
		assertEquals(54, MatchSettings.MEDIUM_ARENA_RADIUS, "medium flat base is a step smaller");
		assertEquals(109, medium.diameter(), "medium flat base diameter matches radius 54");
		assertEquals(451, medium.domeDiameter(), "medium dome is slightly smaller but still wide");
		assertTrue(medium.domeDiameter() > small.domeDiameter());
		assertTrue(large.domeDiameter() > medium.domeDiameter());
		assertEquals(70, MatchSettings.LARGE_ARENA_RADIUS, "large flat base is a step smaller");
		assertEquals(141, large.diameter(), "large flat base diameter matches radius 70");
		assertEquals(583, large.domeDiameter(), "large dome is slightly smaller but still wide");
		assertTrue(large.domeDiameter() >= 540, "large dome should still cover a lot of land: " + large.domeDiameter());
		// The presets shrink by one small step from the old huge sizes (50/66/86 and 457/601/785).
		assertTrue(small.arenaRadius() < 50 && medium.arenaRadius() < 66 && large.arenaRadius() < 86);
		assertTrue(small.domeDiameter() < 457 && medium.domeDiameter() < 601 && large.domeDiameter() < 785);
		assertTrue(small.domeDiameter() >= 320 && medium.domeDiameter() >= 420
				&& large.domeDiameter() >= 550, "the resized presets must still feel big");
		// The flat base must be a small part of the arena, so most is natural land.
		for (MatchSettings preset : new MatchSettings[]{small, medium, large}) {
			assertTrue(preset.domeRadius() > preset.arenaRadius() * 4.0D,
					"the dome must extend far beyond the flat base for preset " + preset.arenaRadius());
			double flatAreaShare = Math.pow(preset.arenaRadius() / preset.domeRadius(), 2.0D);
			assertTrue(flatAreaShare < 0.06D,
					"the flat base must be a small part of the arena area: " + flatAreaShare);
		}
		assertTrue(MatchSettings.MAX_ARENA_RADIUS >= MatchSettings.LARGE_ARENA_RADIUS,
				"the clamp must allow the Large preset");
		// Structures sit outside the main arena in the natural ring, inside the dome.
		for (MatchSettings preset : new MatchSettings[]{small, medium, large}) {
			assertTrue(ArenaStructures.minStructureRadius(preset) > preset.arenaRadius(),
					"structures must be outside the main arena base");
			assertTrue(ArenaStructures.maxStructureRadius(preset) < preset.domeRadius(),
					"structures must stay inside the dome shell");
			assertTrue(ArenaStructures.maxStructureRadius(preset) - ArenaStructures.minStructureRadius(preset) >= 10.0D,
					"the natural ring must leave room for structures");
		}
		// The dome follows the same expansion as the arena radius.
		assertTrue(medium.domeRadius() - small.domeRadius() >= (MatchSettings.MEDIUM_ARENA_RADIUS
				- MatchSettings.SMALL_ARENA_RADIUS) - 1.0D, "dome must grow with the medium arena");
		assertTrue(large.domeRadius() - medium.domeRadius() >= (MatchSettings.LARGE_ARENA_RADIUS
				- MatchSettings.MEDIUM_ARENA_RADIUS) - 1.0D, "dome must grow with the large arena");
		// Structures are part of the settings and default to on.
		assertTrue(MatchSettings.defaults().structures());
		assertFalse(new MatchSettings(54, 10, 23, 12, false).structures());
	}

	@Test
	void fastShellVisitMatchesBruteForce() {
		double[] radii = {5.0D, 6.5D, 7.25D, 9.5D};
		double[] heights = {5.0D, 4.0D, 7.5D, 9.5D};
		int[] depths = {0, 3, 4, 2};
		for (int test = 0; test < radii.length; test++) {
			double radius = radii[test];
			double height = heights[test];
			int depth = depths[test];
			java.util.Set<String> fast = new java.util.HashSet<>();
			ArenaDome.visitShellCells(radius, height, depth,
					(dx, dy, dz) -> fast.add(dx + "," + dy + "," + dz));
			java.util.Set<String> brute = new java.util.HashSet<>();
			int r = (int) Math.ceil(radius) + 1;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					for (int dy = -depth - 1; dy <= (int) Math.ceil(height) + 1; dy++) {
						if (ArenaDome.isShellCell(dx, dy, dz, radius, height, depth)) {
							brute.add(dx + "," + dy + "," + dz);
						}
					}
				}
			}
			if (!brute.equals(fast)) {
				java.util.Set<String> missing = new java.util.HashSet<>(brute);
				missing.removeAll(fast);
				java.util.Set<String> extra = new java.util.HashSet<>(fast);
				extra.removeAll(brute);
				assertEquals(brute, fast, "fast dome shell must match the brute-force shell for radius " + radius
						+ " height " + height + " depth " + depth + "; missing=" + missing + " extra=" + extra);
			}
		}
	}

	@Test
	void domeIsClosedAboveAndUnderground() {
		double radius = GamesConfig.DOME_RADIUS;
		double height = radius;
		int depth = GamesConfig.DOME_UNDERGROUND_DEPTH;
		int r = (int) radius;

		// Inside the middle, outside above, below and to the side.
		assertTrue(ArenaDome.isInside(0, 0, 0, radius, height, depth));
		assertTrue(ArenaDome.isInside(0, 20, 0, radius, height, depth));
		assertTrue(ArenaDome.isInside(0, -10, 0, radius, height, depth));
		assertFalse(ArenaDome.isInside(0, (int) height + 1, 0, radius, height, depth));
		assertFalse(ArenaDome.isInside(0, -depth - 1, 0, radius, height, depth));
		assertFalse(ArenaDome.isInside(r + 2, 0, 0, radius, height, depth));

		// Shell cells seal the top, the sides, the underground wall and the bottom.
		assertTrue(ArenaDome.isShellCell(0, (int) height, 0, radius, height, depth));
		assertTrue(ArenaDome.isShellCell(r, 0, 0, radius, height, depth));
		assertTrue(ArenaDome.isShellCell(r, -5, 0, radius, height, depth));
		assertTrue(ArenaDome.isShellCell(0, -depth, 0, radius, height, depth));
		// The inside is hollow.
		assertFalse(ArenaDome.isShellCell(0, 0, 0, radius, height, depth));
		assertFalse(ArenaDome.isShellCell(0, 20, 0, radius, height, depth));
		assertFalse(ArenaDome.isShellCell(0, -10, 0, radius, height, depth));

		// Walking out along block faces in several directions must always step on the shell last.
		int[][][] paths = {
				{{0, 1, 0}},
				{{1, 0, 0}},
				{{0, -1, 0}},
				{{1, 0, 0}, {0, 1, 0}},
				{{1, 0, 0}, {0, 1, 0}, {0, 0, -1}}
		};
		for (int[][] path : paths) {
			int x = 0;
			int y = 0;
			int z = 0;
			boolean escaped = false;
			for (int step = 0; step < 400; step++) {
				int[] move = path[step % path.length];
				int nx = x + move[0];
				int ny = y + move[1];
				int nz = z + move[2];
				if (!ArenaDome.isInside(nx, ny, nz, radius, height, depth)) {
					assertTrue(ArenaDome.isShellCell(x, y, z, radius, height, depth),
							"path " + Arrays.deepToString(path) + " must cross the shell before leaving");
					escaped = true;
					break;
				}
				x = nx;
				y = ny;
				z = nz;
			}
			assertTrue(escaped, "path " + Arrays.deepToString(path) + " must reach the outside");
		}
	}

	@Test
	void domeBlocksAndWildlifeAreConfigured() {
		assertTrue(ArenaDome.isDomeBlock(ArenaDome.SHELL_STATE));
		assertTrue(ArenaDome.isDomeBlock(ArenaDome.BAND_STATE));
		assertFalse(ArenaDome.isDomeBlock(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));

		assertTrue(Arrays.asList(ArenaWildlife.typesFor(ArenaTheme.SNOWY)).contains(EntityType.RABBIT));
		assertTrue(Arrays.asList(ArenaWildlife.typesFor(ArenaTheme.DESERT)).contains(EntityType.CAMEL));
		assertTrue(Arrays.asList(ArenaWildlife.typesFor(ArenaTheme.JUNGLE)).contains(EntityType.PARROT));
		for (ArenaTheme theme : ArenaTheme.values()) {
			assertTrue(ArenaWildlife.typesFor(theme).length > 0, "theme " + theme + " needs wildlife");
		}

		// Arena edits suppress item drops and still send client updates.
		assertTrue((ArenaBuilder.ARENA_BLOCK_FLAGS & net.minecraft.world.level.block.Block.UPDATE_SUPPRESS_DROPS) != 0);
		assertTrue((ArenaBuilder.ARENA_BLOCK_FLAGS & net.minecraft.world.level.block.Block.UPDATE_CLIENTS) != 0);
		// Floor cleanup uses the flat circular base, not the square corners.
		assertTrue(ArenaCleanup.isInsideFlatArea(34.0D, 0.0D, 42.0D));
		assertFalse(ArenaCleanup.isInsideFlatArea(42.0D, 42.0D, 42.0D));
		assertTrue(ArenaCleanup.isInsideFlatArea(21.0D, 21.0D, 42.0D));
	}
}
