package dev.hungergames.entity;

import dev.hungergames.HungerGamesMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Registers the tribute entity type and its attributes. */
public final class ModEntities {
	private ModEntities() {
	}

	public static final EntityType<TributeEntity> TRIBUTE = EntityType.Builder
			.of(TributeEntity::new, MobCategory.CREATURE)
			.sized(0.6F, 1.8F)
			.eyeHeight(1.62F)
			.clientTrackingRange(10)
			.build(HungerGamesMod.MOD_ID + ":tribute");

	public static final EntityType<ThrowingKnifeEntity> THROWING_KNIFE = EntityType.Builder
			.<ThrowingKnifeEntity>of(ThrowingKnifeEntity::new, MobCategory.MISC)
			.sized(0.25F, 0.25F)
			.clientTrackingRange(4)
			.updateInterval(10)
			.build(HungerGamesMod.MOD_ID + ":throwing_knife");

	public static void register() {
		Registry.register(BuiltInRegistries.ENTITY_TYPE,
				ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "tribute"), TRIBUTE);
		Registry.register(BuiltInRegistries.ENTITY_TYPE,
				ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "throwing_knife"), THROWING_KNIFE);
		FabricDefaultAttributeRegistry.register(TRIBUTE, TributeEntity.createAttributes());
	}
}
