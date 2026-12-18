package dev.hungergames.arena;

import dev.hungergames.TestSupport;
import dev.hungergames.ai.SmartTributeBrain;
import dev.hungergames.ai.TributeActions;
import dev.hungergames.ai.TributeContext;
import dev.hungergames.ai.TributeRoam;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.GamesSavedData;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that the AI roam bounds and natural-land additions cover the whole big arena. */
class ArenaSpreadTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void roamRadiusReachesTheNaturalOutskirts() {
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		MatchSettings medium = new MatchSettings(MatchSettings.MEDIUM_ARENA_RADIUS, 10, 23, 12);
		MatchSettings large = new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12);
		for (MatchSettings settings : new MatchSettings[]{small, medium, large}) {
			assertTrue(settings.roamRadius() > settings.arenaRadius() * 3.5D,
					"tributes must be able to roam far outside the flat base, radius "
							+ settings.arenaRadius() + " roam " + settings.roamRadius());
			assertTrue(settings.roamRadius() < settings.domeRadius(),
					"roam bounds stay inside the dome shell");
			TributeContext context = new TributeContext(BlockPos.ZERO, List.of(), settings.arenaRadius());
			assertEquals(settings.roamRadius(), context.roamRadius(),
					"a 3-argument context derives the same full roam radius");
			assertTrue(TributeActions.isInsideArenaBase(context,
					new BlockPos(settings.arenaRadius() - 2, 0, 0)));
			assertFalse(TributeActions.isInsideArenaBase(context,
					new BlockPos(settings.roamRadius() - 5, 0, 0)),
					"natural land is outside the flat Cornucopia base");
		}
		assertTrue(large.roamRadius() > medium.roamRadius());
		assertTrue(medium.roamRadius() > small.roamRadius());
	}

	@Test
	void randomRoamPointsCoverEveryDirectionAndTheOuterLand() {
		RandomSource random = RandomSource.create(42L);
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		double centerX = 0.5D;
		double centerZ = 0.5D;
		double minRadius = small.roamRadius() * GamesConfig.EXPLORE_MIN_RADIUS_SHARE;
		double maxRadius = small.roamRadius() - GamesConfig.ROAM_EDGE_GAP;
		int[] sectorHits = new int[12];
		int outsideFlat = 0;
		int samples = 2400;
		double flatRadius = small.arenaRadius();
		for (int i = 0; i < samples; i++) {
			double[] p = TributeRoam.sampleHorizontal(random, centerX, centerZ, minRadius, maxRadius);
			double dx = p[0] - centerX;
			double dz = p[1] - centerZ;
			double r = Math.sqrt(dx * dx + dz * dz);
			assertTrue(r >= minRadius - 1.0E-6D && r <= maxRadius + 1.0E-6D,
					"roam point stays in the ring, was " + r);
			double angle = Math.atan2(dz, dx);
			int sector = (int) Math.floor((angle + Math.PI) / (Math.PI * 2.0D) * 12.0D) % 12;
			sectorHits[sector]++;
			if (r > flatRadius + 10.0D) {
				outsideFlat++;
			}
		}
		for (int sector = 0; sector < sectorHits.length; sector++) {
			assertTrue(sectorHits[sector] > 50, "direction " + sector + " must get roam points, got " + sectorHits[sector]);
		}
		assertTrue(outsideFlat > samples * 0.8D,
				"most roam points must be well outside the flat center, got " + outsideFlat + "/" + samples);
	}

	@Test
	void outerStructuresAndNatureScaleWithTheArena() {
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		MatchSettings large = new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12);
		assertTrue(ArenaStructures.structureTarget(large) > ArenaStructures.structureTarget(small),
				"big arenas need more outer structures and chests");
		assertTrue(ArenaStructures.structureTarget(large) <= GamesConfig.STRUCTURE_MAX_COUNT);
		assertTrue(ArenaStructures.structureTarget(small) >= 8);
		assertTrue(GamesConfig.TREE_LINE_WIDTH >= 6.0D && GamesConfig.TREE_LINE_CHANCE > 0.5D,
				"a real tree belt surrounds the flat base");
		assertTrue(GamesConfig.OUTSKIRT_TREE_CHANCE > 0.0D && GamesConfig.TREE_DOME_GAP > 4.0D);
		for (MatchSettings settings : new MatchSettings[]{small, large}) {
			double lineOuter = settings.arenaRadius() + 1.5D + GamesConfig.TREE_LINE_WIDTH;
			double treeMax = settings.domeRadius() - GamesConfig.TREE_DOME_GAP;
			assertTrue(treeMax > lineOuter + 20.0D, "scattered trees have room between tree line and dome");
		}
	}

	@Test
	void outskirtsPatrolChoiceIsRandomAndGoesDeep() {
		assertTrue(GamesConfig.OUTSKIRT_CHANCE > 0.05D && GamesConfig.OUTSKIRT_CHANCE < 0.8D,
				"only some tributes choose the outskirts patrol");
		assertTrue(GamesConfig.OUTSKIRT_MIN_LOOT_ACTIONS >= 1,
				"a tribute needs to collect some gear first");
		assertTrue(GamesConfig.OUTSKIRT_ANCHOR_MIN_SHARE > 0.3D
				&& GamesConfig.OUTSKIRT_ANCHOR_MAX_SHARE > GamesConfig.OUTSKIRT_ANCHOR_MIN_SHARE
				&& GamesConfig.OUTSKIRT_ANCHOR_MAX_SHARE < 1.0D,
				"the anchor sits deep in the natural land but inside the roam radius");
		assertTrue(GamesConfig.OUTSKIRT_PATROL_RADIUS_MAX > GamesConfig.OUTSKIRT_PATROL_RADIUS_MIN);
		assertTrue(GamesConfig.OUTSKIRT_ENGAGE_RANGE > 0.0D
				&& GamesConfig.OUTSKIRT_ENGAGE_RANGE < GamesConfig.TARGET_RANGE,
				"outskirt patrollers only react to enemies that come close");
		RandomSource random = RandomSource.create(2026L);
		int chosen = 0;
		int samples = 6000;
		for (int i = 0; i < samples; i++) {
			if (SmartTributeBrain.shouldGoOutskirtsAfterLoot(GamesConfig.OUTSKIRT_MIN_LOOT_ACTIONS, random)) {
				chosen++;
			}
		}
		double rate = chosen / (double) samples;
		assertTrue(Math.abs(rate - GamesConfig.OUTSKIRT_CHANCE) < 0.05D,
				"outskirts choice rate should match the configured chance, got " + rate);
		assertFalse(SmartTributeBrain.shouldGoOutskirtsAfterLoot(GamesConfig.OUTSKIRT_MIN_LOOT_ACTIONS - 1, random),
				"a tribute with too little loot does not leave for the outskirts yet");
		assertFalse(SmartTributeBrain.shouldGoOutskirtsAfterLoot(0, random));

		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		MatchSettings medium = new MatchSettings(MatchSettings.MEDIUM_ARENA_RADIUS, 10, 23, 12);
		MatchSettings large = new MatchSettings(MatchSettings.LARGE_ARENA_RADIUS, 10, 23, 12);
		for (MatchSettings settings : new MatchSettings[]{small, medium, large}) {
			double roam = settings.roamRadius();
			double inner = roam * GamesConfig.OUTSKIRT_ANCHOR_MIN_SHARE;
			double outer = roam * GamesConfig.OUTSKIRT_ANCHOR_MAX_SHARE;
			assertTrue(inner > settings.arenaRadius() + GamesConfig.OUTSKIRT_PATROL_RADIUS_MAX + 5.0D,
					"outskirt patrols stay well outside the flat center on every preset");
			assertTrue(outer <= roam - GamesConfig.ROAM_EDGE_GAP,
					"outskirt anchors stay inside the roam edge gap");
			assertTrue(outer < settings.domeRadius(), "outskirt anchors stay inside the dome");
		}
	}

	@Test
	void lakeCenterSpokesAndRoutesAreConsistent() {
		MatchSettings small = new MatchSettings(MatchSettings.SMALL_ARENA_RADIUS, 10, 23, 12);
		double island = ArenaCenterBuilder.islandRadiusFor(small.arenaRadius());
		double lake = ArenaCenterBuilder.lakeRadiusFor(small.arenaRadius());
		double outer = ArenaCenterBuilder.spokeOuterFor(small.arenaRadius());
		assertEquals(small.plazaRadius(), island, 1.0E-9D, "island radius matches the plaza radius");
		assertEquals(ArenaCenterBuilder.lakeRadius(small), lake, 1.0E-9D);
		assertTrue(island < lake && lake < outer && outer < small.arenaRadius(),
				"the lake and spokes fit inside the flat base");
		for (int i = 0; i < ArenaCenterBuilder.spokeCount(); i++) {
			double angle = ArenaCenterBuilder.spokeAngle(i);
			double r = (island + lake) * 0.5D;
			double x = Math.cos(angle) * r;
			double z = Math.sin(angle) * r;
			assertTrue(ArenaCenterBuilder.isOnSpokeAt(0.0D, 0.0D, x, z, island, outer),
					"spoke " + i + " is solid land from the island to the shore");
			assertEquals(i, ArenaCenterBuilder.nearestSpokeIndex(0.0D, 0.0D, x, z),
					"a point on spoke " + i + " picks that spoke");
			double between = angle + Math.PI / GamesConfig.LAKE_SPOKE_COUNT;
			double bx = Math.cos(between) * r;
			double bz = Math.sin(between) * r;
			assertFalse(ArenaCenterBuilder.isOnSpokeAt(0.0D, 0.0D, bx, bz, island, outer),
					"the water gap between spokes is not land");
		}
		double swimOuter = outer - 1.0D;
		assertTrue(swimOuter > lake - 1.0D && swimOuter <= outer,
				"the swim target sits at the outer end of a spoke");
		TributeContext lakeContext = new TributeContext(BlockPos.ZERO, List.of(), small.arenaRadius(),
				small.roamRadius(), ArenaCenterStyle.LAKE);
		assertTrue(lakeContext.isLakeCenter());
		assertEquals(island, lakeContext.lakeIslandRadius(), 1.0E-9D);
		assertEquals(lake, lakeContext.lakeRadius(), 1.0E-9D);
		assertEquals(outer, lakeContext.lakeSpokeOuterRadius(), 1.0E-9D);
		assertFalse(new TributeContext(BlockPos.ZERO, List.of(), small.arenaRadius()).isLakeCenter(),
				"old context constructors default to a classic center");
	}

	@Test
	void bloodbathHideAndSpokePreferenceAreTuned() {
		assertTrue(GamesConfig.BLOODBATH_HIDE_CHANCE > 0.0D && GamesConfig.BLOODBATH_HIDE_CHANCE <= 0.25D,
				"only a rare tribute hides from the bloodbath");
		assertTrue(GamesConfig.LAKE_SPOKE_ROUTE_CHANCE > 0.5D && GamesConfig.LAKE_SPOKE_ROUTE_CHANCE < 1.0D,
				"most lake tributes swim to a spoke, but a few may swim straight");
		RandomSource random = RandomSource.create(7319L);
		int hiders = 0;
		int spokeSwimmers = 0;
		int samples = 6000;
		for (int i = 0; i < samples; i++) {
			if (SmartTributeBrain.shouldHideFromBloodbath(random)) {
				hiders++;
			}
			if (SmartTributeBrain.shouldSwimToSpoke(random)) {
				spokeSwimmers++;
			}
		}
		double hideRate = hiders / (double) samples;
		double spokeRate = spokeSwimmers / (double) samples;
		assertTrue(Math.abs(hideRate - GamesConfig.BLOODBATH_HIDE_CHANCE) < 0.03D,
				"hide rate matches the configured chance, got " + hideRate);
		assertTrue(Math.abs(spokeRate - GamesConfig.LAKE_SPOKE_ROUTE_CHANCE) < 0.03D,
				"spoke route rate matches the configured chance, got " + spokeRate);
		assertTrue(hiders > 0 && spokeSwimmers > 0 && spokeSwimmers < samples);

		assertFalse(SmartTributeBrain.shouldReturnFromBloodbath(GamesConfig.BLOODBATH_HIDE_MIN_TICKS - 1,
				GamesConfig.BLOODBATH_QUIET_TICKS * 10, 1),
				"a hider waits at least the minimum time");
		assertFalse(SmartTributeBrain.shouldReturnFromBloodbath(GamesConfig.BLOODBATH_HIDE_MIN_TICKS,
				GamesConfig.BLOODBATH_QUIET_TICKS - 1, 20),
				"a hider waits while eliminations keep happening");
		assertTrue(SmartTributeBrain.shouldReturnFromBloodbath(GamesConfig.BLOODBATH_HIDE_MIN_TICKS,
				GamesConfig.BLOODBATH_QUIET_TICKS, 20));
		assertTrue(SmartTributeBrain.shouldReturnFromBloodbath(GamesConfig.BLOODBATH_HIDE_MIN_TICKS, 0,
				GamesConfig.BLOODBATH_RETURN_ACTIVE_COUNT));
		assertTrue(SmartTributeBrain.shouldReturnFromBloodbath(GamesConfig.BLOODBATH_HIDE_MAX_TICKS, 0, 20),
				"a hider returns when the maximum wait is reached");
	}

	@Test
	void centerStyleIsSavedWithDomeData() {
		ArenaDomeData data = new ArenaDomeData();
		data.setCenterStyle(ArenaCenterStyle.LAKE);
		CompoundTag saved = data.save(new CompoundTag(), null);
		assertEquals("lake", saved.getString("CenterStyle"));
		ArenaDomeData loaded = ArenaDomeData.load(saved, null);
		assertEquals(ArenaCenterStyle.LAKE, loaded.getCenterStyle());
		ArenaDomeData old = ArenaDomeData.load(new CompoundTag(), null);
		assertEquals(ArenaCenterStyle.CLASSIC, old.getCenterStyle(),
				"old saves without a center style default to classic");
	}

	@Test
	void roamRadiusIsSavedAndOldSavesGetADefault() {
		GamesSavedData data = new GamesSavedData();
		UUID firstId = UUID.randomUUID();
		BlockPos chest = new BlockPos(4, 64, -3);
		data.begin(firstId, BlockPos.ZERO, 100L, List.of(firstId), List.of(chest));
		assertSame(data.getTributeIds(), data.getTributeIds(),
				"the roster snapshot is cached between calls");
		assertEquals(List.of(firstId), data.getTributeIds());
		assertEquals(List.of(chest), data.getChestPositions());
		UUID secondId = UUID.randomUUID();
		data.addTribute(secondId);
		assertEquals(List.of(firstId, secondId), data.getTributeIds(),
				"adding a tribute refreshes the roster snapshot");
		data.setArenaRadius(MatchSettings.MEDIUM_ARENA_RADIUS);
		data.setRoamRadius(288);
		CompoundTag saved = data.save(new CompoundTag(), null);
		GamesSavedData loaded = GamesSavedData.load(saved, null);
		assertEquals(288, loaded.getRoamRadius());
		assertEquals(MatchSettings.MEDIUM_ARENA_RADIUS, loaded.getArenaRadius());
		assertEquals(List.of(firstId, secondId), loaded.getTributeIds(),
				"loaded saves rebuild the roster snapshot");
		assertEquals(List.of(chest), loaded.getChestPositions(),
				"loaded saves rebuild the chest snapshot");

		saved.remove("RoamRadius");
		GamesSavedData oldSave = GamesSavedData.load(saved, null);
		assertEquals(GamesConfig.roamRadiusFor(MatchSettings.MEDIUM_ARENA_RADIUS), oldSave.getRoamRadius(),
				"old saves derive the roam radius from the arena radius");
	}
}
