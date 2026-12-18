package dev.hungergames.arena;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the biome-based arena terrain and the random platform and Cornucopia styles. */
class ArenaThemeTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void snowyBiomesUseSnowTerrain() {
		assertEquals(ArenaTheme.SNOWY, ArenaTheme.fromBiomePath("snowy_plains"));
		assertEquals(ArenaTheme.SNOWY, ArenaTheme.fromBiomePath("snowy_taiga"));
		assertEquals(ArenaTheme.SNOWY, ArenaTheme.fromBiomePath("frozen_ocean"));
		assertEquals(ArenaTheme.SNOWY, ArenaTheme.fromBiomePath("ice_spikes"));
		assertEquals(ArenaTheme.SNOWY, ArenaTheme.fromBiomePath("grove"));
		assertEquals(Blocks.SNOW_BLOCK, ArenaTheme.SNOWY.groundBlock());
		assertEquals(Blocks.SPRUCE_LOG, ArenaTheme.SNOWY.pickTree(RandomSource.create(1)).log());
		assertTrue(ArenaTheme.SNOWY.isGround(Blocks.SNOW_BLOCK.defaultBlockState()));
		assertTrue(ArenaTheme.SNOWY.isGround(Blocks.PACKED_ICE.defaultBlockState()));
	}

	@Test
	void otherBiomesMatchTheirTerrain() {
		assertEquals(ArenaTheme.DESERT, ArenaTheme.fromBiomePath("desert"));
		assertEquals(Blocks.SAND, ArenaTheme.DESERT.groundBlock());
		assertEquals(ArenaTheme.BADLANDS, ArenaTheme.fromBiomePath("eroded_badlands"));
		assertEquals(Blocks.RED_SAND, ArenaTheme.BADLANDS.groundBlock());
		assertEquals(ArenaTheme.SAVANNA, ArenaTheme.fromBiomePath("savanna_plateau"));
		assertEquals(Blocks.ACACIA_LOG, ArenaTheme.SAVANNA.pickTree(RandomSource.create(2)).log());
		assertEquals(ArenaTheme.TAIGA, ArenaTheme.fromBiomePath("old_growth_pine_taiga"));
		assertEquals(ArenaTheme.JUNGLE, ArenaTheme.fromBiomePath("sparse_jungle"));
		assertEquals(Blocks.JUNGLE_LOG, ArenaTheme.JUNGLE.pickTree(RandomSource.create(3)).log());
		assertEquals(ArenaTheme.TEMPERATE, ArenaTheme.fromBiomePath("plains"));
		assertEquals(ArenaTheme.TEMPERATE, ArenaTheme.fromBiomePath(""));
		assertEquals(Blocks.GRASS_BLOCK, ArenaTheme.TEMPERATE.groundBlock());
		assertNotNull(ArenaTheme.TEMPERATE.pickTree(RandomSource.create(4)));
		assertEquals(2, ArenaTheme.TEMPERATE.trees().length);
	}

	@Test
	void stylesRandomizeOccasionally() {
		EnumSet<PlatformStyle> platformStyles = EnumSet.noneOf(PlatformStyle.class);
		EnumSet<CornucopiaStyle> cornucopiaStyles = EnumSet.noneOf(CornucopiaStyle.class);
		RandomSource random = RandomSource.create(4242L);
		for (int roll = 0; roll < 300; roll++) {
			platformStyles.add(PlatformStyle.pick(random));
			cornucopiaStyles.add(CornucopiaStyle.pick(random));
		}
		assertTrue(platformStyles.contains(PlatformStyle.CLASSIC), "classic platforms should still be common");
		assertTrue(platformStyles.size() >= 4, "several platform styles should appear");
		assertTrue(cornucopiaStyles.contains(CornucopiaStyle.CLASSIC_GOLD), "gold should still be common");
		assertTrue(cornucopiaStyles.size() >= 4, "several Cornucopia styles should appear");
		assertTrue(GamesConfig.PLATFORM_STYLE_VARIANT_CHANCE > 0.0D
				&& GamesConfig.PLATFORM_STYLE_VARIANT_CHANCE < 1.0D);
		assertTrue(GamesConfig.CORNUCOPIA_STYLE_VARIANT_CHANCE > 0.0D
				&& GamesConfig.CORNUCOPIA_STYLE_VARIANT_CHANCE < 1.0D);
		for (CornucopiaStyle style : CornucopiaStyle.values()) {
			assertNotNull(style.frameBlock());
			assertEquals(4, style.bands().length);
			for (int band = 0; band < 4; band++) {
				assertNotNull(style.band(band));
			}
		}
		for (PlatformStyle style : PlatformStyle.values()) {
			assertNotNull(style.baseBlock());
			assertNotNull(style.cornerBlock());
			assertNotNull(style.centerBlock());
		}
	}
}
