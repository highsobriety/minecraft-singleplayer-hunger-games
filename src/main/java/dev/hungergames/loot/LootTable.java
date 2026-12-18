package dev.hungergames.loot;

import dev.hungergames.config.GamesConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Rolls weighted loot entries and stocks Cornucopia and structure chests.
 *
 * <p>Outer chests use the smaller outer roll counts. Chests inside a hollow Cornucopia use
 * more rolls and a weapon table with a higher share of Hunger Games weapons.
 * Add rows to the lists in {@link GamesConfig} to change the loot table.</p>
 */
public final class LootTable {
	private LootTable() {
	}

	/** Rolls {@code rolls} weighted picks from {@code table}. */
	public static List<ItemStack> roll(List<GamesConfig.LootEntry> table, int rolls, RandomSource random) {
		List<ItemStack> result = new ArrayList<>();
		if (table.isEmpty()) {
			return result;
		}
		int totalWeight = 0;
		for (GamesConfig.LootEntry entry : table) {
			totalWeight += Math.max(0, entry.weight());
		}
		if (totalWeight <= 0) {
			return result;
		}
		for (int roll = 0; roll < rolls; roll++) {
			int pick = random.nextInt(totalWeight);
			for (GamesConfig.LootEntry entry : table) {
				pick -= Math.max(0, entry.weight());
				if (pick < 0) {
					result.add(entry.create(random));
					break;
				}
			}
		}
		return result;
	}

	/** Total number of loot stacks rolled for one chest. */
	public static int rollCount(boolean inner) {
		if (inner) {
			return GamesConfig.INNER_WEAPON_ROLLS_PER_CHEST + GamesConfig.INNER_ARMOR_ROLLS_PER_CHEST
					+ GamesConfig.INNER_SUPPLY_ROLLS_PER_CHEST;
		}
		return GamesConfig.WEAPON_ROLLS_PER_CHEST + GamesConfig.ARMOR_ROLLS_PER_CHEST
				+ GamesConfig.SUPPLY_ROLLS_PER_CHEST;
	}

	/** Rolls the full loot list for one chest. {@code inner} selects the richer inner Cornucopia rules. */
	public static List<ItemStack> rollChestLoot(RandomSource random, boolean inner) {
		List<ItemStack> loot = new ArrayList<>();
		if (inner) {
			loot.addAll(roll(GamesConfig.INNER_WEAPON_LOOT, GamesConfig.INNER_WEAPON_ROLLS_PER_CHEST, random));
			loot.addAll(roll(GamesConfig.ARMOR_LOOT, GamesConfig.INNER_ARMOR_ROLLS_PER_CHEST, random));
			loot.addAll(roll(GamesConfig.SUPPLY_LOOT, GamesConfig.INNER_SUPPLY_ROLLS_PER_CHEST, random));
		} else {
			loot.addAll(roll(GamesConfig.WEAPON_LOOT, GamesConfig.WEAPON_ROLLS_PER_CHEST, random));
			loot.addAll(roll(GamesConfig.ARMOR_LOOT, GamesConfig.ARMOR_ROLLS_PER_CHEST, random));
			loot.addAll(roll(GamesConfig.SUPPLY_LOOT, GamesConfig.SUPPLY_ROLLS_PER_CHEST, random));
		}
		return loot;
	}

	/** Fills an outer chest (around the Cornucopia or in a structure) with the smaller loot set. */
	public static void stockChest(ChestBlockEntity chest, RandomSource random) {
		fillChest(chest, random, rollChestLoot(random, false));
	}

	/** Fills a chest inside a hollow Cornucopia with the richer, weapon-heavy loot set. */
	public static void stockInnerChest(ChestBlockEntity chest, RandomSource random) {
		fillChest(chest, random, rollChestLoot(random, true));
	}

	private static void fillChest(ChestBlockEntity chest, RandomSource random, List<ItemStack> loot) {
		int size = chest.getContainerSize();
		for (int slot = 0; slot < size; slot++) {
			chest.setItem(slot, ItemStack.EMPTY);
		}

		List<Integer> slots = new ArrayList<>(size);
		for (int slot = 0; slot < size; slot++) {
			slots.add(slot);
		}
		// Fisher-Yates shuffle using the level's random source.
		for (int i = slots.size() - 1; i > 0; i--) {
			int j = random.nextInt(i + 1);
			Integer tmp = slots.get(i);
			slots.set(i, slots.get(j));
			slots.set(j, tmp);
		}

		for (int i = 0; i < loot.size() && i < slots.size(); i++) {
			chest.setItem(slots.get(i), loot.get(i));
		}
		chest.setChanged();
	}
}
