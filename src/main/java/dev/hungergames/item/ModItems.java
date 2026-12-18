package dev.hungergames.item;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.config.WeaponConfig;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.List;

/** Registers the mod's items. */
public final class ModItems {
	private ModItems() {
	}

	public static final Item HUNGER_GAMES_HORN = new HungerGamesHornItem(
			new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

	public static final Item MACHETE = new Item(
			new Item.Properties()
					.durability(WeaponConfig.MACHETE_DURABILITY)
					.attributes(meleeAttributes("machete", WeaponConfig.MACHETE_DAMAGE,
							WeaponConfig.MACHETE_COOLDOWN_TICKS, WeaponConfig.MACHETE_REACH)));

	public static final Item SPEAR = new WeaponItem(WeaponConfig.ATTACK_ANIM_SPEAR,
			new Item.Properties()
					.durability(WeaponConfig.SPEAR_DURABILITY)
					.attributes(meleeAttributes("spear", WeaponConfig.SPEAR_DAMAGE,
							WeaponConfig.SPEAR_COOLDOWN_TICKS, WeaponConfig.SPEAR_REACH)));

	public static final Item SCYTHE = new WeaponItem(WeaponConfig.ATTACK_ANIM_SCYTHE,
			new Item.Properties()
					.durability(WeaponConfig.SCYTHE_DURABILITY)
					.attributes(meleeAttributes("scythe", WeaponConfig.SCYTHE_DAMAGE,
							WeaponConfig.SCYTHE_COOLDOWN_TICKS, WeaponConfig.SCYTHE_REACH)));

	public static final Item THROWING_KNIFE = new ThrowingKnifeItem(
			new Item.Properties().stacksTo(WeaponConfig.THROWING_KNIFE_STACK_SIZE));

	public static final Item BANDAGE = new BandageItem(
			new Item.Properties().stacksTo(GamesConfig.BANDAGE_STACK_SIZE));

	/** Every item added by the mod, for the creative tab. */
	public static final List<Item> ALL = List.of(HUNGER_GAMES_HORN, MACHETE, SPEAR, SCYTHE, THROWING_KNIFE, BANDAGE);

	/**
	 * Builds player attributes for a custom melee weapon: total attack damage (including the
	 * player's base 1), swing speed from the NPC cooldown, and extra reach when above 3 blocks.
	 */
	private static ItemAttributeModifiers meleeAttributes(String name, double damage, int cooldownTicks, double reach) {
		double attackSpeed = 20.0D / Math.max(1, cooldownTicks);
		ItemAttributeModifiers.Builder builder = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE,
						new AttributeModifier(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID,
								name + "_attack_damage"),
								damage - WeaponConfig.PLAYER_BASE_ATTACK_DAMAGE,
								AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED,
						new AttributeModifier(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID,
								name + "_attack_speed"),
								attackSpeed - WeaponConfig.PLAYER_BASE_ATTACK_SPEED,
								AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND);
		if (reach > WeaponConfig.PLAYER_BASE_ENTITY_REACH + 0.01D) {
			builder.add(Attributes.ENTITY_INTERACTION_RANGE,
					new AttributeModifier(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID,
							name + "_reach"),
							reach - WeaponConfig.PLAYER_BASE_ENTITY_REACH,
							AttributeModifier.Operation.ADD_VALUE),
					EquipmentSlotGroup.MAINHAND);
		}
		return builder.build();
	}

	public static void register() {
		registerItem("hunger_games_horn", HUNGER_GAMES_HORN);
		registerItem("machete", MACHETE);
		registerItem("spear", SPEAR);
		registerItem("scythe", SCYTHE);
		registerItem("throwing_knife", THROWING_KNIFE);
		registerItem("bandage", BANDAGE);
		GamesConfig.registerCustomMeleeWeapon(MACHETE, WeaponConfig.MACHETE_DAMAGE,
				WeaponConfig.MACHETE_COOLDOWN_TICKS, WeaponConfig.MACHETE_REACH);
		GamesConfig.registerCustomMeleeWeapon(SPEAR, WeaponConfig.SPEAR_DAMAGE,
				WeaponConfig.SPEAR_COOLDOWN_TICKS, WeaponConfig.SPEAR_REACH);
		GamesConfig.registerCustomMeleeWeapon(SCYTHE, WeaponConfig.SCYTHE_DAMAGE,
				WeaponConfig.SCYTHE_COOLDOWN_TICKS, WeaponConfig.SCYTHE_REACH);
	}

	private static void registerItem(String path, Item item) {
		Registry.register(BuiltInRegistries.ITEM,
				ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, path), item);
	}
}
