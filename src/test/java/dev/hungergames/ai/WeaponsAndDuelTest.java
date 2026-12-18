package dev.hungergames.ai;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.config.WeaponConfig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the custom weapon tuning, loot entries, duel break rule and defensive endgame rule. */
class WeaponsAndDuelTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void customWeaponStatsAreBalanced() {
		assertTrue(WeaponConfig.MACHETE_DAMAGE > WeaponConfig.SPEAR_DAMAGE);
		assertTrue(WeaponConfig.SCYTHE_DAMAGE > WeaponConfig.MACHETE_DAMAGE);
		assertTrue(WeaponConfig.SCYTHE_COOLDOWN_TICKS > WeaponConfig.SPEAR_COOLDOWN_TICKS);
		assertTrue(WeaponConfig.SPEAR_COOLDOWN_TICKS > WeaponConfig.MACHETE_COOLDOWN_TICKS);
		assertTrue(WeaponConfig.SPEAR_REACH > WeaponConfig.MACHETE_REACH);
		assertTrue(WeaponConfig.SPEAR_REACH > GamesConfig.MELEE_REACH);
		assertTrue(WeaponConfig.MACHETE_DURABILITY >= 250);
		assertTrue(WeaponConfig.MACHETE_COOLDOWN_TICKS > 0 && WeaponConfig.SPEAR_COOLDOWN_TICKS > 0
				&& WeaponConfig.SCYTHE_COOLDOWN_TICKS > 0);
		assertEquals(16, WeaponConfig.THROWING_KNIFE_STACK_SIZE);
		assertTrue(WeaponConfig.THROWING_KNIFE_DAMAGE > 0.0D);
		assertTrue(WeaponConfig.THROWING_KNIFE_MAX_RANGE > WeaponConfig.THROWING_KNIFE_MIN_RANGE);
		assertTrue(WeaponConfig.THROWING_KNIFE_NPC_COOLDOWN_TICKS > WeaponConfig.THROWING_KNIFE_COOLDOWN_TICKS);
		assertTrue(WeaponConfig.THROWING_KNIFE_GOAL >= 4);
	}

	@Test
	void vanillaWeaponRulesStillWork() {
		assertEquals(5.5D, GamesConfig.meleeDamage(new ItemStack(Items.IRON_SWORD)));
		assertEquals(GamesConfig.SWORD_COOLDOWN_TICKS, GamesConfig.meleeCooldownTicks(new ItemStack(Items.IRON_SWORD)));
		assertEquals(GamesConfig.AXE_COOLDOWN_TICKS, GamesConfig.meleeCooldownTicks(new ItemStack(Items.IRON_AXE)));
		assertEquals(GamesConfig.FIST_DAMAGE, GamesConfig.meleeDamage(ItemStack.EMPTY));
		assertEquals(GamesConfig.FIST_COOLDOWN_TICKS, GamesConfig.meleeCooldownTicks(ItemStack.EMPTY));
		assertEquals(GamesConfig.MELEE_REACH, GamesConfig.meleeReach(new ItemStack(Items.IRON_SWORD)));
		assertEquals(GamesConfig.MELEE_REACH, GamesConfig.meleeReach(ItemStack.EMPTY));
	}

	@Test
	void customWeaponsAppearInLootTable() {
		int macheteWeight = 0;
		int spearWeight = 0;
		int scytheWeight = 0;
		int knifeWeight = 0;
		for (GamesConfig.LootEntry entry : GamesConfig.WEAPON_LOOT) {
			switch (entry.id()) {
				case "machete" -> {
					macheteWeight = entry.weight();
					assertEquals(1, entry.minCount());
				}
				case "spear" -> {
					spearWeight = entry.weight();
					assertEquals(1, entry.minCount());
				}
				case "scythe" -> {
					scytheWeight = entry.weight();
					assertEquals(1, entry.minCount());
				}
				case "throwing_knife" -> {
					knifeWeight = entry.weight();
					assertTrue(entry.minCount() >= 1 && entry.maxCount() >= 2,
							"throwing knives should drop in small stacks");
				}
				default -> {
				}
			}
		}
		assertTrue(macheteWeight > 0, "machete must be in the weapon loot table");
		assertTrue(spearWeight > 0, "spear must be in the weapon loot table");
		assertTrue(scytheWeight > 0, "scythe must be in the weapon loot table");
		assertTrue(knifeWeight > 0, "throwing knife must be in the weapon loot table");
		assertTrue(scytheWeight < macheteWeight, "scythes should be rarer than machetes");
	}

	@Test
	void armorTakesSlightlyLongerToPutOn() {
		assertEquals(GamesConfig.LOOT_INTERVAL_TICKS + GamesConfig.ARMOR_EQUIP_EXTRA_TICKS,
				TributeLootPolicy.lootCooldownTicks(new ItemStack(Items.LEATHER_HELMET)));
		assertEquals(GamesConfig.LOOT_INTERVAL_TICKS + GamesConfig.ARMOR_EQUIP_EXTRA_TICKS,
				TributeLootPolicy.lootCooldownTicks(new ItemStack(Items.IRON_CHESTPLATE)));
		assertEquals(GamesConfig.LOOT_INTERVAL_TICKS,
				TributeLootPolicy.lootCooldownTicks(new ItemStack(Items.IRON_SWORD)));
		assertEquals(GamesConfig.LOOT_INTERVAL_TICKS, TributeLootPolicy.lootCooldownTicks(ItemStack.EMPTY));
		assertTrue(GamesConfig.ARMOR_EQUIP_EXTRA_TICKS > 0, "armor delay must be positive");
		assertTrue(GamesConfig.ARMOR_EQUIP_EXTRA_TICKS <= GamesConfig.LOOT_INTERVAL_TICKS,
				"armor delay should be a small change, not a long pause");
	}

	@Test
	void duelBreakNeedsEnoughDamageAndLuckyRoll() {
		double threshold = GamesConfig.DUEL_BREAK_DAMAGE_THRESHOLD;
		assertFalse(TributeDuels.shouldBreak(threshold - 0.1D, 0.0D));
		assertTrue(TributeDuels.shouldBreak(threshold, 0.0D));
		assertTrue(TributeDuels.shouldBreak(threshold + 5.0D, GamesConfig.DUEL_BREAK_CHANCE - 0.01D));
		assertFalse(TributeDuels.shouldBreak(threshold, GamesConfig.DUEL_BREAK_CHANCE));
		assertTrue(GamesConfig.DUEL_BREAK_MAX_TICKS > GamesConfig.DUEL_BREAK_MIN_TICKS);
		assertTrue(GamesConfig.DUEL_BACK_OFF_DISTANCE >= 4.0D);
		assertTrue(GamesConfig.DUEL_BREAK_CHANCE > 0.05D && GamesConfig.DUEL_BREAK_CHANCE <= 0.30D,
				"mutual duel breaks should be rarer than before");
	}

	@Test
	void defensiveTributesHuntWhenPlayerIsLastEnemy() {
		double nearSqr = Math.pow(GamesConfig.DEFENSIVE_TARGET_RANGE - 1.0D, 2);
		double farSqr = Math.pow(GamesConfig.DEFENSIVE_TARGET_RANGE + 20.0D, 2);
		double rangeSqr = GamesConfig.DEFENSIVE_TARGET_RANGE * GamesConfig.DEFENSIVE_TARGET_RANGE;

		assertTrue(SmartTributeBrain.canDefensiveEngage(false, nearSqr, rangeSqr),
				"defensive tributes still fight nearby enemies");
		assertFalse(SmartTributeBrain.canDefensiveEngage(false, farSqr, rangeSqr),
				"defensive tributes skip far enemies while other tributes are alive");
		assertTrue(SmartTributeBrain.canDefensiveEngage(true, farSqr, rangeSqr),
				"defensive tributes must attack the player when the player is the last enemy");
		assertTrue(GamesConfig.LAST_ENEMY_RANGE > GamesConfig.TARGET_RANGE);
	}

	@Test
	void throwingKnifeHasShortThrowAnimation() {
		assertTrue(WeaponConfig.THROW_ANIM_TICKS >= 6, "the throw animation must be long enough to see");
		assertTrue(WeaponConfig.THROW_ANIM_TICKS <= 10, "the throw animation should be short");
		assertTrue(WeaponConfig.THROW_ANIM_TICKS < WeaponConfig.THROWING_KNIFE_COOLDOWN_TICKS,
				"the throw animation should finish before the next throw is ready");
	}

	@Test
	void bowUsersAimBeforeShooting() {
		assertTrue(GamesConfig.BOW_DRAW_TICKS >= 10, "the bow draw must be long enough to see");
		assertTrue(GamesConfig.BOW_DRAW_TICKS <= 20, "the bow draw should be about one second");
		assertTrue(GamesConfig.BOW_DRAW_TICKS < GamesConfig.BOW_COOLDOWN_TICKS,
				"the aim is part of the bow cooldown, not an extra wait");
		assertFalse(TributeBow.isDrawing(null));
		TributeBow.clear();
	}

	@Test
	void healingTakesTimeAndBandageHealsFourHeartsWithSlowHealing() {
		// Bandage: 4 seconds (80 ticks) to use, heals 4 hearts (8 health), then Regeneration I for 10 seconds.
		assertEquals(80, GamesConfig.BANDAGE_USE_TICKS);
		assertEquals(80, TributeActions.healUseTicks(TributeActions.HealKind.BANDAGE));
		assertEquals(8.0F, GamesConfig.BANDAGE_HEAL, 1.0E-6F);
		assertEquals(200, GamesConfig.BANDAGE_REGEN_TICKS);
		assertEquals(0, GamesConfig.BANDAGE_REGEN_AMPLIFIER);
		assertTrue(GamesConfig.BANDAGE_STACK_SIZE >= 8);

		// Every healing item now has a real use time instead of healing instantly during a fight.
		for (TributeActions.HealKind kind : TributeActions.HealKind.values()) {
			assertTrue(TributeActions.healUseTicks(kind) > 0, kind + " must have a use time");
		}
		assertTrue(TributeActions.healUseTicks(TributeActions.HealKind.BANDAGE)
				> TributeActions.healUseTicks(TributeActions.HealKind.POTION));
		assertTrue(TributeActions.healUseTicks(TributeActions.HealKind.BANDAGE)
				> TributeActions.healUseTicks(TributeActions.HealKind.FOOD));
	}

	@Test
	void bandageAppearsInSupplyLoot() {
		int bandageWeight = 0;
		for (GamesConfig.LootEntry entry : GamesConfig.SUPPLY_LOOT) {
			if (entry.id().equals("bandage")) {
				bandageWeight = entry.weight();
				assertEquals(1, entry.minCount());
				assertTrue(entry.maxCount() >= 2, "bandages should drop in small stacks");
			}
		}
		assertTrue(bandageWeight > 0, "bandage must be in the supply loot table");
	}

	@Test
	void chestsHoldLessLootAndInnerCornucopiaIsRicher() {
		int outerRolls = GamesConfig.WEAPON_ROLLS_PER_CHEST + GamesConfig.ARMOR_ROLLS_PER_CHEST
				+ GamesConfig.SUPPLY_ROLLS_PER_CHEST;
		int innerRolls = GamesConfig.INNER_WEAPON_ROLLS_PER_CHEST + GamesConfig.INNER_ARMOR_ROLLS_PER_CHEST
				+ GamesConfig.INNER_SUPPLY_ROLLS_PER_CHEST;
		assertTrue(GamesConfig.WEAPON_ROLLS_PER_CHEST <= 3,
				"outer chests should roll fewer weapons: " + GamesConfig.WEAPON_ROLLS_PER_CHEST);
		assertTrue(GamesConfig.ARMOR_ROLLS_PER_CHEST >= 1, "outer chests still hold some armor");
		assertTrue(GamesConfig.SUPPLY_ROLLS_PER_CHEST >= 1, "outer chests still hold some supplies");
		assertTrue(outerRolls <= 6, "outer chests should be sparse: " + outerRolls + " stacks");
		assertTrue(outerRolls < 11, "all chests must hold less loot than the old 11 stacks");
		assertTrue(innerRolls > outerRolls,
				"inner Cornucopia chests must be filled more than outer chests: " + innerRolls + " vs " + outerRolls);
		assertTrue(innerRolls < 11, "even inner chests stay below the old 11 stacks: " + innerRolls);
		assertTrue(GamesConfig.INNER_WEAPON_ROLLS_PER_CHEST > GamesConfig.WEAPON_ROLLS_PER_CHEST,
				"inner chests must roll more weapons");
		assertTrue(GamesConfig.INNER_WEAPON_ROLLS_PER_CHEST >= 4);

		double outerModShare = modWeaponWeightShare(GamesConfig.WEAPON_LOOT);
		double innerModShare = modWeaponWeightShare(GamesConfig.INNER_WEAPON_LOOT);
		assertTrue(innerModShare > outerModShare,
				"inner chests need a bigger share of Hunger Games weapons: " + innerModShare + " vs " + outerModShare);
		assertTrue(innerModShare >= 0.6D,
				"most inner weapon picks should be Hunger Games weapons: " + innerModShare);
		for (String id : List.of("machete", "spear", "scythe", "throwing_knife")) {
			int outer = lootWeight(GamesConfig.WEAPON_LOOT, id);
			int inner = lootWeight(GamesConfig.INNER_WEAPON_LOOT, id);
			assertTrue(outer > 0, id + " must stay in the outer weapon table");
			assertTrue(inner > outer, id + " should be more common in inner chests: " + inner + " vs " + outer);
		}
	}

	private static int lootWeight(List<GamesConfig.LootEntry> table, String id) {
		int weight = 0;
		for (GamesConfig.LootEntry entry : table) {
			if (entry.id().equals(id)) {
				weight += Math.max(0, entry.weight());
			}
		}
		return weight;
	}

	private static double modWeaponWeightShare(List<GamesConfig.LootEntry> table) {
		int total = 0;
		int mod = 0;
		for (GamesConfig.LootEntry entry : table) {
			int weight = Math.max(0, entry.weight());
			total += weight;
			if (entry.id().equals("machete") || entry.id().equals("spear")
					|| entry.id().equals("scythe") || entry.id().equals("throwing_knife")) {
				mod += weight;
			}
		}
		return total == 0 ? 0.0D : (double) mod / total;
	}

	@Test
	void runningTargetsAreDetectedForChasing() {
		Vec3 pursuer = new Vec3(0.0D, 64.0D, 0.0D);
		Vec3 target = new Vec3(6.0D, 64.0D, 0.0D);
		// Target runs away while sprinting.
		assertTrue(TributeActions.isMovingAway(pursuer, target, new Vec3(0.28D, 0.0D, 0.0D), true));
		// Target runs toward the pursuer: no chase trigger.
		assertFalse(TributeActions.isMovingAway(pursuer, target, new Vec3(-0.28D, 0.0D, 0.0D), true));
		// Target stands still: no chase trigger.
		assertFalse(TributeActions.isMovingAway(pursuer, target, Vec3.ZERO, false));
		// Far target walking away is also treated as running away.
		Vec3 farTarget = new Vec3(14.0D, 64.0D, 0.0D);
		assertTrue(TributeActions.isMovingAway(pursuer, farTarget, new Vec3(0.15D, 0.0D, 0.0D), false));
		// Sideways movement does not count as running away.
		assertFalse(TributeActions.isMovingAway(pursuer, target, new Vec3(0.0D, 0.0D, 0.28D), true));
	}
}
