package dev.hungergames.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hungergames.client.ThrowAnimation;
import dev.hungergames.client.WeaponAnimation;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the first-person hand render while the local player makes a throwing motion. */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
	@Inject(method = "renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void hungergames$renderThrowAnimation(AbstractClientPlayer player, float partialTick, float xRot,
			InteractionHand hand, float swingProgress, ItemStack stack, float equipProgress, PoseStack poseStack,
			MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
		if (player.isScoping()) {
			return;
		}
		if (ThrowAnimation.renderFirstPerson(player, hand, partialTick, equipProgress, stack, poseStack, buffer,
				packedLight)) {
			ci.cancel();
			return;
		}
		if (WeaponAnimation.renderFirstPerson(player, hand, partialTick, equipProgress, stack, poseStack, buffer,
				packedLight)) {
			ci.cancel();
		}
	}
}
