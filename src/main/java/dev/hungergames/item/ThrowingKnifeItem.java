package dev.hungergames.item;

import dev.hungergames.config.WeaponConfig;
import dev.hungergames.entity.ThrowingKnifeEntity;
import dev.hungergames.net.ThrowKnifeAnimS2CPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** A stackable thrown weapon. Right-click throws one knife; the thrown entity deals the damage. */
public class ThrowingKnifeItem extends Item {
	public ThrowingKnifeItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResultHolder.success(stack);
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResultHolder.consume(stack);
		}

		ThrowingKnifeEntity knife = new ThrowingKnifeEntity(serverLevel, player);
		knife.setItem(new ItemStack(ModItems.THROWING_KNIFE));
		knife.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F,
				WeaponConfig.THROWING_KNIFE_SPEED, 1.0F);
		serverLevel.addFreshEntity(knife);
		ThrowKnifeAnimS2CPayload.send(serverLevel, player, hand);

		player.getCooldowns().addCooldown(this, WeaponConfig.THROWING_KNIFE_COOLDOWN_TICKS);
		if (!player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.7F,
				1.2F + player.getRandom().nextFloat() * 0.2F);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.literal("Right-click to throw.").withStyle(ChatFormatting.GRAY));
	}
}
