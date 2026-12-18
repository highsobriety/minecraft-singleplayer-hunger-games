package dev.hungergames.game;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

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

	@Test
	void diamondSwordsAndArmorAreRareInChests() {
		double outerSword = weightShare(GamesConfig.WEAPON_LOOT, entry -> entry.id().equals("diamond_sword"));
		double innerSword = weightShare(GamesConfig.INNER_WEAPON_LOOT, entry -> entry.id().equals("diamond_sword"));
		assertTrue(outerSword > 0.0D && outerSword <= 0.015D,
				"diamond swords should be at most 1.5% of outer weapon rolls, was " + outerSword);
		assertTrue(innerSword > 0.0D && innerSword <= 0.02D,
				"diamond swords should be at most 2% of inner weapon rolls, was " + innerSword);
		assertTrue(outerSword < innerSword, "the hollow Cornucopia may be a little richer than outer chests");

		double diamondArmor = weightShare(GamesConfig.ARMOR_LOOT, entry -> entry.id().startsWith("diamond_"));
		assertTrue(diamondArmor > 0.0D && diamondArmor <= 0.03D,
				"all diamond armor should be rare in armor rolls, was " + diamondArmor);
		for (String piece : List.of("diamond_helmet", "diamond_chestplate", "diamond_leggings", "diamond_boots")) {
			double share = weightShare(GamesConfig.ARMOR_LOOT, entry -> entry.id().equals(piece));
			assertTrue(share > 0.0D && share <= 0.01D,
					piece + " should be at most 1% of armor rolls, was " + share);
		}
		double leather = weightShare(GamesConfig.ARMOR_LOOT, entry -> entry.id().startsWith("leather_"));
		double chainmail = weightShare(GamesConfig.ARMOR_LOOT, entry -> entry.id().startsWith("chainmail_"));
		double iron = weightShare(GamesConfig.ARMOR_LOOT, entry -> entry.id().startsWith("iron_"));
		assertTrue(leather > chainmail && chainmail > iron && iron > diamondArmor,
				"armor tiers should get rarer from leather up to diamond");
		double stoneSword = weightShare(GamesConfig.WEAPON_LOOT, entry -> entry.id().equals("stone_sword"));
		double ironSword = weightShare(GamesConfig.WEAPON_LOOT, entry -> entry.id().equals("iron_sword"));
		assertTrue(stoneSword > ironSword && ironSword > outerSword,
				"common weapons should be much more likely than diamond swords");
		assertTrue(GamesConfig.WEAPON_LOOT.stream().noneMatch(entry -> entry.id().contains("netherite"))
				&& GamesConfig.ARMOR_LOOT.stream().noneMatch(entry -> entry.id().contains("netherite")),
				"no netherite gear should be in chest loot");
	}

	private static double weightShare(List<GamesConfig.LootEntry> table, java.util.function.Predicate<GamesConfig.LootEntry> filter) {
		double total = 0.0D;
		double matching = 0.0D;
		for (GamesConfig.LootEntry entry : table) {
			int weight = Math.max(0, entry.weight());
			total += weight;
			if (filter.test(entry)) {
				matching += weight;
			}
		}
		return total <= 0.0D ? 0.0D : matching / total;
	}
}
