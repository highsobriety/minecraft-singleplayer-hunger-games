package dev.hungergames.arena;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.world.level.block.Blocks;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the random center styles: lake spokes, flower palettes and biome-independent geometry. */
class ArenaCenterStyleTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void centerStylesAreChosenRandomly() {
		assertEquals(9, ArenaCenterStyle.values().length);
		assertTrue(GamesConfig.CENTER_STYLE_CLASSIC_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_LAKE_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_SCULPTURE_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_STONE_CIRCLE_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_HEDGE_MAZE_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_BONFIRE_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_AMPHITHEATER_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_CRYSTAL_GEODE_WEIGHT > 0);
		assertTrue(GamesConfig.CENTER_STYLE_MUSHROOM_GROVE_WEIGHT > 0);
		Set<ArenaCenterStyle> seen = EnumSet.noneOf(ArenaCenterStyle.class);
		RandomSource random = RandomSource.create(12345L);
		for (int i = 0; i < 4000; i++) {
			seen.add(ArenaCenterStyle.pick(random));
		}
		assertTrue(seen.containsAll(EnumSet.allOf(ArenaCenterStyle.class)),
				"all nine center styles must be possible, saw " + seen);
		assertEquals(ArenaCenterStyle.LAKE, ArenaCenterStyle.byId("lake"));
		assertEquals(ArenaCenterStyle.STONE_CIRCLE, ArenaCenterStyle.byId("stone_circle"));
		assertEquals(ArenaCenterStyle.HEDGE_MAZE, ArenaCenterStyle.byId("hedge_maze"));
		assertEquals(ArenaCenterStyle.BONFIRE, ArenaCenterStyle.byId("bonfire"));
		assertEquals(ArenaCenterStyle.AMPHITHEATER, ArenaCenterStyle.byId("amphitheater"));
		assertEquals(ArenaCenterStyle.CRYSTAL_GEODE, ArenaCenterStyle.byId("crystal_geode"));
		assertEquals(ArenaCenterStyle.MUSHROOM_GROVE, ArenaCenterStyle.byId("mushroom_grove"));
		assertEquals(ArenaCenterStyle.CLASSIC, ArenaCenterStyle.byId("unknown"));
	}

	@Test
	void newCenterStylesStayClearOfChestsAndPlatforms() {
		double maxChest = GamesConfig.CORNUCOPIA_CHEST_RADII[GamesConfig.CORNUCOPIA_CHEST_RADII.length - 1];
		for (MatchSettings settings : presets()) {
			double amphInner = ArenaCenterBuilder.amphitheaterInnerRadius(settings);
			double amphOuter = ArenaCenterBuilder.amphitheaterOuterRadius(settings);
			assertTrue(amphOuter > amphInner + 1.5D, "the amphitheater needs room for stepped seating");
			assertTrue(amphInner > maxChest + 1.0D, "amphitheater seating stays outside the chest ring");
			assertTrue(amphOuter + 1.5D < settings.platformRingRadius(), "amphitheater pillars stay inside the platforms");
			assertTrue(amphOuter + 1.5D < settings.forestInnerRadius(), "amphitheater stays inside the flat base");

			double geodeInner = ArenaCenterBuilder.crystalGeodeInnerRadius(settings);
			double geodeOuter = ArenaCenterBuilder.crystalGeodeOuterRadius(settings);
			assertTrue(geodeOuter > geodeInner + 1.0D, "the geode shell needs thickness");
			assertTrue(geodeInner > maxChest + 1.0D, "the geode shell stays outside the chest ring");
			assertTrue(geodeOuter + 1.5D < settings.platformRingRadius(), "geode spires stay inside the platforms");
			assertTrue(geodeOuter + 1.5D < settings.forestInnerRadius(), "the geode stays inside the flat base");

			double grove = ArenaCenterBuilder.mushroomGroveRadius(settings);
			assertTrue(grove > maxChest + 1.5D, "mushroom stems stay outside the chest ring");
			assertTrue(grove + 3.0D < settings.platformRingRadius(), "mushroom caps stay inside the platforms");
			assertTrue(grove + 3.0D < settings.forestInnerRadius(), "the grove stays inside the flat base");
		}
		assertEquals(8, ArenaCenterBuilder.mushroomGroveCount());
		assertTrue(ArenaCenterBuilder.isAmphitheaterGateOpen(15, 0));
		assertTrue(ArenaCenterBuilder.isAmphitheaterGateOpen(15, 1));
		assertFalse(ArenaCenterBuilder.isAmphitheaterGateOpen(11, 11));
		assertTrue(ArenaCenterBuilder.isCrystalGeodeGateOpen(0, -15));
		assertFalse(ArenaCenterBuilder.isCrystalGeodeGateOpen(11, 11));
	}

	@Test
	void lakeFitsInsideFlatBaseAroundPlatformsAndChests() {
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		MatchSettings medium = new MatchSettings(MatchSettings.MEDIUM_ARENA_RADIUS, 10, 23, 12);
		MatchSettings large = new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12);
		for (MatchSettings settings : new MatchSettings[]{small, medium, large}) {
			double lake = ArenaCenterBuilder.lakeRadius(settings);
			double island = ArenaCenterBuilder.islandRadius(settings);
			assertTrue(lake < settings.arenaRadius(), "the lake must stay inside the flat base");
			assertTrue(settings.arenaRadius() - lake >= GamesConfig.LAKE_SHORE_MARGIN,
					"the shore ring needs room around the lake");
			assertTrue(lake > settings.platformRingRadius() + 2.0D,
					"the starting platforms must stand above the lake water");
			assertTrue(island > 9.0D, "the Cornucopia and its outer chests must fit on the island");
			assertTrue(island < settings.platformRingRadius(), "the island stays inside the platform ring");
			assertTrue(lake - island >= 10.0D, "the spokes need real length from the island to the shore");
			assertTrue(island + 2.0D <= settings.forestInnerRadius(), "the shore keeps its biome forest ring");
		}
	}

	@Test
	void lakeHasTwelveSpokesFromIslandToShore() {
		assertEquals(12, ArenaCenterBuilder.spokeCount());
		Set<Integer> degrees = new HashSet<>();
		for (int i = 0; i < ArenaCenterBuilder.spokeCount(); i++) {
			double angle = ArenaCenterBuilder.spokeAngle(i);
			double normalized = ((angle % (Math.PI * 2.0D)) + Math.PI * 2.0D) % (Math.PI * 2.0D);
			degrees.add((int) Math.round(Math.toDegrees(normalized)) % 360 / 30);
		}
		assertEquals(12, degrees.size(), "the twelve spokes must be spread evenly around the lake");

		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		double inner = ArenaCenterBuilder.islandRadius(small);
		double outer = ArenaCenterBuilder.lakeRadius(small);
		double middle = (inner + outer) / 2.0D;
		for (int i = 0; i < ArenaCenterBuilder.spokeCount(); i++) {
			double angle = ArenaCenterBuilder.spokeAngle(i);
			double dx = Math.cos(angle) * middle;
			double dz = Math.sin(angle) * middle;
			assertTrue(ArenaCenterBuilder.isOnSpoke(dx, dz, inner, outer),
					"spoke " + i + " must have land in the middle of the lake");
			double gap = angle + Math.PI / 12.0D;
			double gx = Math.cos(gap) * middle;
			double gz = Math.sin(gap) * middle;
			assertFalse(ArenaCenterBuilder.isOnSpoke(gx, gz, inner, outer),
					"the gap between two spokes must be open water");
			assertFalse(ArenaCenterBuilder.isOnSpoke(dx, dz, inner, 0.0D));
		}
	}

	@Test
	void stoneCircleStaysClearOfChestsAndPlatforms() {
		double maxChest = GamesConfig.CORNUCOPIA_CHEST_RADII[GamesConfig.CORNUCOPIA_CHEST_RADII.length - 1];
		for (MatchSettings settings : presets()) {
			double ring = ArenaCenterBuilder.stoneCircleRadius(settings);
			assertTrue(ring > maxChest + 1.5D, "standing stones stay outside the chest ring");
			assertTrue(ring + 2.5D < settings.platformRingRadius(), "standing stones stay inside the platform ring");
			assertTrue(ring + 2.5D < settings.forestInnerRadius(), "standing stones stay inside the flat base");
			assertTrue(GamesConfig.STONE_CIRCLE_DAIS_RADIUS < maxChest - 1.0D,
					"the central dais keeps the chest ring free");
		}
		assertEquals(12, GamesConfig.STONE_CIRCLE_STONES);
		for (ArenaTheme theme : ArenaTheme.values()) {
			assertTrue(ArenaCenterBuilder.themeStone(theme) != null);
			assertTrue(ArenaCenterBuilder.themeAccent(theme) != null);
			assertTrue(ArenaCenterBuilder.themeLight(theme) != null);
		}
		assertEquals(Blocks.SMOOTH_SANDSTONE, ArenaCenterBuilder.themeStone(ArenaTheme.DESERT));
		assertEquals(Blocks.PACKED_ICE, ArenaCenterBuilder.themeAccent(ArenaTheme.SNOWY));
	}

	@Test
	void hedgeMazeRingsAndGatesFitTheArena() {
		double maxChest = GamesConfig.CORNUCOPIA_CHEST_RADII[GamesConfig.CORNUCOPIA_CHEST_RADII.length - 1];
		for (MatchSettings settings : presets()) {
			double[] rings = ArenaCenterBuilder.mazeRingRadii(settings);
			assertEquals(GamesConfig.MAZE_RING_COUNT, rings.length);
			for (int i = 0; i < rings.length; i++) {
				assertTrue(rings[i] - GamesConfig.MAZE_WALL_HALF_THICKNESS > maxChest + 0.8D,
						"maze walls stay clear of the chest ring");
				if (i > 0) {
					assertTrue(rings[i] > rings[i - 1], "maze rings must be in order");
				}
			}
			assertTrue(rings[rings.length - 1] + 3.0D < settings.platformRingRadius(),
					"maze walls and posts stay clear of the platform ring");
			assertTrue(rings[rings.length - 1] + 3.0D < settings.forestInnerRadius(),
					"the maze stays inside the flat base");
		}
		// Outer and inner rings open on the cardinal axes; the middle ring opens on diagonals.
		assertTrue(ArenaCenterBuilder.isMazeGateOpen(15, 0, 0));
		assertTrue(ArenaCenterBuilder.isMazeGateOpen(0, -15, 2));
		assertFalse(ArenaCenterBuilder.isMazeGateOpen(11, 11, 0));
		assertTrue(ArenaCenterBuilder.isMazeGateOpen(11, 11, 1));
		assertFalse(ArenaCenterBuilder.isMazeGateOpen(15, 0, 1));
		assertTrue(ArenaCenterBuilder.isMazeGateOpen(15, 1, 0));
		for (ArenaTheme theme : ArenaTheme.values()) {
			assertTrue(ArenaCenterBuilder.hedgeWallBlock(theme) != null);
			assertTrue(theme == ArenaTheme.DESERT
					? ArenaCenterBuilder.hedgeWallBlock(theme) == Blocks.SANDSTONE
					: ArenaCenterBuilder.hedgeWallBlock(theme) != null);
		}
		assertEquals(Blocks.SANDSTONE, ArenaCenterBuilder.hedgeWallBlock(ArenaTheme.DESERT));
		assertEquals(Blocks.OAK_LEAVES, ArenaCenterBuilder.hedgeWallBlock(ArenaTheme.TEMPERATE));
		assertEquals(Blocks.SNOW, ArenaCenterBuilder.hedgeCapBlock(ArenaTheme.SNOWY));
		assertEquals(null, ArenaCenterBuilder.hedgeCapBlock(ArenaTheme.TEMPERATE));
	}

	@Test
	void bonfireCampStaysClearOfChestsAndFitsBiomes() {
		double maxChest = GamesConfig.CORNUCOPIA_CHEST_RADII[GamesConfig.CORNUCOPIA_CHEST_RADII.length - 1];
		for (MatchSettings settings : presets()) {
			double bench = ArenaCenterBuilder.bonfireBenchRadius(settings);
			assertTrue(bench > maxChest + 1.5D, "benches and posts stay outside the chest ring");
			assertTrue(bench + 2.5D < settings.platformRingRadius(), "benches stay inside the platform ring");
			assertTrue(bench + 2.5D < settings.forestInnerRadius(), "benches stay inside the flat base");
			assertTrue(GamesConfig.BONFIRE_PLINTH_RADIUS + 1.5D < maxChest,
					"the fire plinth leaves the chest ring open");
		}
		assertEquals(8, GamesConfig.BONFIRE_BENCH_COUNT);
	}

	private static MatchSettings[] presets() {
		return new MatchSettings[]{
				new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12),
				new MatchSettings(MatchSettings.MEDIUM_ARENA_RADIUS, 10, 23, 12),
				new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12)
		};
	}

	@Test
	void flowerPalettesFitBiomes() {
		for (ArenaTheme theme : ArenaTheme.values()) {
			Block[] palette = ArenaCenterBuilder.flowerPalette(theme);
			assertTrue(palette.length >= 5, "each biome needs enough flower colors: " + theme);
			Set<Block> unique = new HashSet<>();
			for (Block flower : palette) {
				assertTrue(flower != null, "flower palette must not have null entries");
				unique.add(flower);
			}
			assertEquals(palette.length, unique.size(), "flower colors should not repeat within a biome");
		}
		assertTrue(java.util.Arrays.asList(ArenaCenterBuilder.flowerPalette(ArenaTheme.JUNGLE)).contains(
				net.minecraft.world.level.block.Blocks.BLUE_ORCHID));
		assertTrue(java.util.Arrays.asList(ArenaCenterBuilder.flowerPalette(ArenaTheme.SNOWY)).contains(
				net.minecraft.world.level.block.Blocks.WHITE_TULIP));
	}
}
