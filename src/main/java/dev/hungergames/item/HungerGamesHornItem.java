package dev.hungergames.item;

import dev.hungergames.HungerGamesMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The starter item. Right-clicking opens the setup menu on the client. When the player presses
 * "Start Games", the server builds the arena around the block under the player's feet and
 * starts the match. The clicked block (if any) does not move the arena center.
 */
public class HungerGamesHornItem extends Item {
	public HungerGamesHornItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			HungerGamesMod.openSetupScreen.run();
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (level.isClientSide()) {
			HungerGamesMod.openSetupScreen.run();
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.literal("Right-click to open the arena setup menu.").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.literal("The arena builds around where you stand.").withStyle(ChatFormatting.DARK_GRAY));
	}
}
