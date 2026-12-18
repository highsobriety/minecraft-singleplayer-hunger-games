package dev.hungergames.arena;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.loot.LootTable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the hollow Cornucopia variant and the reduced outer and inner chest loot. */
class CornucopiaLootTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void someCornucopiasAreHollowWithInnerChests() {
		assertTrue(GamesConfig.CORNUCOPIA_HOLLOW_CHANCE > 0.0D && GamesConfig.CORNUCOPIA_HOLLOW_CHANCE < 1.0D,
				"only some Cornucopias should be hollow");
		RandomSource random = RandomSource.create(20261218L);
		int hollow = 0;
		int closed = 0;
		for (int i = 0; i < 200; i++) {
			if (CornucopiaBuilder.chooseHollow(random)) {
				hollow++;
			} else {
				closed++;
			}
		}
		assertTrue(hollow > 0, "some Cornucopias must be hollow");
		assertTrue(closed > 0, "some Cornucopias must stay closed");
		assertEquals(4, CornucopiaBuilder.innerChestCount(), "a hollow Cornucopia holds extra inner chests");
	}

	@Test
	void outerChestsAreSparseAndInnerChestsAreFilledMore() {
		int outerExpected = GamesConfig.WEAPON_ROLLS_PER_CHEST + GamesConfig.ARMOR_ROLLS_PER_CHEST
				+ GamesConfig.SUPPLY_ROLLS_PER_CHEST;
		int innerExpected = GamesConfig.INNER_WEAPON_ROLLS_PER_CHEST + GamesConfig.INNER_ARMOR_ROLLS_PER_CHEST
				+ GamesConfig.INNER_SUPPLY_ROLLS_PER_CHEST;
		assertEquals(outerExpected, LootTable.rollCount(false), "outer chests use the smaller outer roll counts");
		assertEquals(innerExpected, LootTable.rollCount(true), "inner chests use the richer inner roll counts");
		assertTrue(outerExpected <= 6, "outer chests should be sparse: " + outerExpected + " stacks");
		assertTrue(innerExpected > outerExpected,
				"inner chests must hold more loot: " + innerExpected + " vs " + outerExpected);
		assertTrue(innerExpected < 11, "all chests hold less loot than the old 11 stacks");
	}
}
