package dev.hungergames.ai;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.config.WeaponConfig;
import dev.hungergames.entity.TributeEntity;
import dev.hungergames.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Decides which chest items a tribute wants, how many it takes, and where the item goes.
 *
 * <p>This is deliberately separate from the brain so "smarter looting" can be added here
 * without touching movement or combat. Scores are priorities: higher wins when a tribute
 * picks its next item from a chest. A score of 0 means "do not take this".</p>
 */
public final class TributeLootPolicy {
	private TributeLootPolicy() {
	}

	/**
	 * Pure rule: true when a tribute has no usable weapon at all (no melee weapon, no bow with
	 * arrows and no throwing knives). Such a tribute should look for chests again after a while.
	 */
	public static boolean needsLoot(boolean hasMeleeWeapon, boolean hasUsableBow, boolean hasThrowingKnives) {
		return !hasMeleeWeapon && !hasUsableBow && !hasThrowingKnives;
	}

	/** True when this tribute has no usable weapon and should search chests for loot again. */
	public static boolean needsLoot(TributeEntity tribute) {
		if (GamesConfig.isMeleeWeapon(tribute.getMainHandItem())) {
			return false;
		}
		boolean hasBow = tribute.getMainHandItem().getItem() instanceof BowItem;
		boolean hasArrows = false;
		// One pass over the pack instead of separate scans for melee, bow, arrows and knives.
		for (ItemStack stack : tribute.getPack()) {
			if (stack.isEmpty()) {
				continue;
			}
			if (GamesConfig.isMeleeWeapon(stack) || stack.is(ModItems.THROWING_KNIFE)) {
				return false;
			}
			if (!hasBow && stack.getItem() instanceof BowItem) {
				hasBow = true;
			} else if (!hasArrows && stack.is(Items.ARROW)) {
				hasArrows = true;
			}
			if (hasBow && hasArrows) {
				return false;
			}
		}
		return needsLoot(false, false, false);
	}

	/** Priority of a chest stack for this tribute. 0 means the tribute leaves it in the chest. */
	public static int score(TributeEntity tribute, ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		// Better melee weapon: the highest priority.
		if (GamesConfig.isMeleeWeapon(stack)) {
			double candidate = GamesConfig.meleeDamage(stack);
			double owned = 0.0;
			if (GamesConfig.isMeleeWeapon(tribute.getMainHandItem())) {
				owned = GamesConfig.meleeDamage(tribute.getMainHandItem());
			}
			for (ItemStack packed : tribute.getPack()) {
				if (GamesConfig.isMeleeWeapon(packed)) {
					owned = Math.max(owned, GamesConfig.meleeDamage(packed));
				}
			}
			return candidate > owned + 0.01 ? 1000 + (int) (candidate * 10.0) : 0;
		}
		// One bow per tribute.
		if (stack.getItem() instanceof BowItem) {
			return hasBow(tribute) ? 0 : 900;
		}
		// Throwing knives, up to the configured goal.
		if (stack.is(ModItems.THROWING_KNIFE)) {
			return TributeActions.countThrowingKnives(tribute) >= WeaponConfig.THROWING_KNIFE_GOAL ? 0 : 750;
		}
		// Arrows, up to the configured goal.
		if (stack.is(Items.ARROW)) {
			return countArrows(tribute) >= GamesConfig.ARROW_STACK_GOAL ? 0 : 700;
		}
		// Armor only when it is better than the piece in that slot.
		if (stack.getItem() instanceof ArmorItem armor) {
			EquipmentSlot slot = armor.getEquipmentSlot();
			ItemStack current = tribute.getItemBySlot(slot);
			int currentDefense = current.getItem() instanceof ArmorItem currentArmor ? currentArmor.getDefense() : 0;
			return armor.getDefense() > currentDefense ? 500 + armor.getDefense() * 10 : 0;
		}
		// Healing supplies: keep at most two of each kind.
		if (stack.is(Items.GOLDEN_APPLE)) {
			return countGoldenApples(tribute) >= 2 ? 0 : 300;
		}
		if (TributeActions.isBandageStack(stack)) {
			return countBandages(tribute) >= 2 ? 0 : 310;
		}
		if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)) {
			return countPotions(tribute) >= 2 ? 0 : 320;
		}
		if (isOrdinaryFood(stack)) {
			return countFoodItems(tribute) >= 4 ? 0 : 200;
		}
		return 0;
	}

	/** How many items of this stack the tribute tries to take in one loot action. */
	public static int takeCount(TributeEntity tribute, ItemStack stack) {
		if (stack.is(ModItems.THROWING_KNIFE)) {
			int missing = Math.max(1, WeaponConfig.THROWING_KNIFE_GOAL - TributeActions.countThrowingKnives(tribute));
			return Math.min(stack.getCount(), missing);
		}
		if (stack.is(Items.ARROW)) {
			int missing = Math.max(1, GamesConfig.ARROW_STACK_GOAL - countArrows(tribute));
			return Math.min(stack.getCount(), missing);
		}
		if (isOrdinaryFood(stack)) {
			return Math.min(stack.getCount(), 2);
		}
		return 1;
	}

	/** Ticks before the next loot action. Taking armor adds a small extra delay. */
	public static int lootCooldownTicks(ItemStack taken) {
		if (taken != null && !taken.isEmpty() && taken.getItem() instanceof ArmorItem) {
			return GamesConfig.LOOT_INTERVAL_TICKS + GamesConfig.ARMOR_EQUIP_EXTRA_TICKS;
		}
		return GamesConfig.LOOT_INTERVAL_TICKS;
	}

	/** Puts a taken stack where it belongs: armor slot, main hand, or backpack. */
	public static void collect(TributeEntity tribute, ItemStack taken) {
		if (taken.isEmpty()) {
			return;
		}
		if (taken.getItem() instanceof ArmorItem armor) {
			tribute.setItemSlot(armor.getEquipmentSlot(), taken.copy());
		} else if (GamesConfig.isMeleeWeapon(taken)) {
			tribute.equipMeleeWeapon(taken);
		} else {
			tribute.addToPack(taken);
		}
	}

	public static boolean hasBow(TributeEntity tribute) {
		if (tribute.getMainHandItem().getItem() instanceof BowItem) {
			return true;
		}
		for (ItemStack stack : tribute.getPack()) {
			if (stack.getItem() instanceof BowItem) {
				return true;
			}
		}
		return false;
	}


	public static int countArrows(TributeEntity tribute) {
		int count = 0;
		for (ItemStack stack : tribute.getPack()) {
			if (stack.is(Items.ARROW)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	public static int countPotions(TributeEntity tribute) {
		int count = 0;
		for (ItemStack stack : tribute.getPack()) {
			if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	public static int countGoldenApples(TributeEntity tribute) {
		int count = 0;
		for (ItemStack stack : tribute.getPack()) {
			if (stack.is(Items.GOLDEN_APPLE)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	public static int countBandages(TributeEntity tribute) {
		int count = 0;
		for (ItemStack stack : tribute.getPack()) {
			if (TributeActions.isBandageStack(stack)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	public static int countFoodItems(TributeEntity tribute) {
		int count = 0;
		for (ItemStack stack : tribute.getPack()) {
			if (isOrdinaryFood(stack)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	public static boolean isOrdinaryFood(ItemStack stack) {
		return !stack.isEmpty()
				&& stack.has(DataComponents.FOOD)
				&& !stack.is(Items.GOLDEN_APPLE)
				&& !stack.is(Items.ENCHANTED_GOLDEN_APPLE);
	}
}
