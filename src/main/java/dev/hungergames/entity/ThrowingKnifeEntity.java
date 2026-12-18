package dev.hungergames.entity;

import dev.hungergames.ai.TributeHooks;
import dev.hungergames.config.WeaponConfig;
import dev.hungergames.item.ModItems;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/** The thrown snowball-style projectile used by {@link ModItems#THROWING_KNIFE}. */
public class ThrowingKnifeEntity extends ThrowableItemProjectile {
	public ThrowingKnifeEntity(EntityType<? extends ThrowingKnifeEntity> entityType, Level level) {
		super(entityType, level);
	}

	public ThrowingKnifeEntity(Level level, LivingEntity owner) {
		super(ModEntities.THROWING_KNIFE, owner, level);
		this.setItem(new ItemStack(ModItems.THROWING_KNIFE));
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.THROWING_KNIFE;
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		super.onHitEntity(result);
		Entity target = result.getEntity();
		Entity owner = getOwner();
		if (target == owner) {
			return;
		}
		DamageSource source = damageSources().thrown(this, owner);
		float damage = (float) WeaponConfig.THROWING_KNIFE_DAMAGE;
		boolean hit = target.hurt(source, damage);
		if (hit && owner instanceof TributeEntity tribute && target instanceof LivingEntity living) {
			TributeHooks.fireTributeAttack(tribute, living, damage);
		}
	}
}
