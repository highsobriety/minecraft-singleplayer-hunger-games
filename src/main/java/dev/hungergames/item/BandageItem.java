package dev.hungergames.item;

import dev.hungergames.config.GamesConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * A bandage. Hold right-click for 4 seconds to heal 4 hearts (8 health) and then gain
 * slow Regeneration for 10 seconds. Moving or releasing the button before the timer ends
 * cancels the use.
 */
public class BandageItem extends Item {
	public BandageItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.getHealth() >= player.getMaxHealth()) {
			return InteractionResultHolder.fail(stack);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
		if (livingEntity instanceof Player player && level instanceof ServerLevel serverLevel) {
			if (player.getHealth() < player.getMaxHealth()) {
				player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + GamesConfig.BANDAGE_HEAL));
				player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, GamesConfig.BANDAGE_REGEN_TICKS,
						GamesConfig.BANDAGE_REGEN_AMPLIFIER));
				serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
						SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.9F, 1.15F);
				if (!player.getAbilities().instabuild) {
					stack.shrink(1);
				}
			}
		}
		return stack;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return GamesConfig.BANDAGE_USE_TICKS;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.BOW;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.literal("Hold right-click for 4 seconds. Heals 4 hearts and gives slow healing for 10 seconds.")
				.withStyle(ChatFormatting.GRAY));
	}
}
