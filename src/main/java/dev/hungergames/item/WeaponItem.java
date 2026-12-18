package dev.hungergames.item;

import dev.hungergames.net.MeleeAnimS2CPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A custom melee weapon item. The attack animation kind is sent to clients when the weapon
 * hits, so players see the spear thrust or scythe sweep. A normal item keeps the vanilla swing.
 */
public class WeaponItem extends Item {
	private final int animKind;

	public WeaponItem(int animKind, Properties properties) {
		super(properties);
		this.animKind = animKind;
	}

	@Override
	public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.postHurtEnemy(stack, target, attacker);
		if (animKind == 0 || !(attacker instanceof Player player)
				|| !(attacker.level() instanceof ServerLevel level)) {
			return;
		}
		InteractionHand hand = player.getMainHandItem().is(this)
				? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
		MeleeAnimS2CPayload.send(level, player, hand, animKind);
	}
}
