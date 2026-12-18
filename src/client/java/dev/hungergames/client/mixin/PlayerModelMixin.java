package dev.hungergames.client.mixin;

import dev.hungergames.client.ThrowAnimation;
import dev.hungergames.client.WeaponAnimation;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the throwing-hand pose to players and tributes after the vanilla model setup. */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void hungergames$applyThrowAnimation(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		PlayerModel<?> model = (PlayerModel<?>) (Object) this;
		float partialTick = Mth.clamp(ageInTicks - entity.tickCount, 0.0F, 1.0F);
		if (entity instanceof TributeEntity tribute) {
			int age = tribute.getThrowAnimAge();
			if (age >= 0) {
				ThrowAnimation.applyToModel(model, entity, InteractionHand.MAIN_HAND, age, partialTick);
			}
			int meleeAge = tribute.getMeleeAnimAge();
			if (meleeAge >= 0) {
				WeaponAnimation.applyToModel(model, entity, InteractionHand.MAIN_HAND,
						tribute.getMeleeAnimKind(), meleeAge, partialTick);
			}
		} else if (entity instanceof AbstractClientPlayer player) {
			ThrowAnimation.PlayerThrow state = ThrowAnimation.getPlayer(player.getId());
			if (state != null) {
				ThrowAnimation.applyToModel(model, entity, state.hand(), state.age(), partialTick);
			}
			WeaponAnimation.PlayerAttack attack = WeaponAnimation.getPlayer(player.getId());
			if (attack != null) {
				WeaponAnimation.applyToModel(model, entity, attack.hand(), attack.animKind(), attack.age(), partialTick);
			}
		}
	}
}
