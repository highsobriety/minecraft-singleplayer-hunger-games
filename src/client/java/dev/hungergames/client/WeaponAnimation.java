package dev.hungergames.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.hungergames.config.WeaponConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short attack animations for the mod's spear and scythe.
 *
 * <p>The spear makes a forward thrust and the scythe makes a wide sweep. Players play them
 * from the server's melee packet and NPC tributes from their synced animation age and kind.
 * The machete uses the normal sword swing and does not use this class.</p>
 */
public final class WeaponAnimation {
	private static final Map<Integer, PlayerAttack> PLAYER_ATTACKS = new ConcurrentHashMap<>();

	private WeaponAnimation() {
	}

	/** One active weapon attack animation for a player entity. */
	public record PlayerAttack(int animKind, InteractionHand hand, int age) {
	}

	public static void startPlayer(int entityId, int animKind, boolean offHand) {
		if (WeaponConfig.meleeAnimTicks(animKind) <= 0) {
			return;
		}
		PLAYER_ATTACKS.put(entityId, new PlayerAttack(animKind,
				offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, 0));
	}

	public static void tickClient() {
		if (PLAYER_ATTACKS.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<Integer, PlayerAttack>> iterator = PLAYER_ATTACKS.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<Integer, PlayerAttack> entry = iterator.next();
			PlayerAttack state = entry.getValue();
			int nextAge = state.age() + 1;
			if (nextAge >= WeaponConfig.meleeAnimTicks(state.animKind())) {
				iterator.remove();
			} else {
				entry.setValue(new PlayerAttack(state.animKind(), state.hand(), nextAge));
			}
		}
	}

	public static PlayerAttack getPlayer(int entityId) {
		return PLAYER_ATTACKS.get(entityId);
	}

	public static void clear() {
		PLAYER_ATTACKS.clear();
	}

	public static float progress(int ageTicks, int durationTicks, float partialTick) {
		return Mth.clamp((ageTicks + partialTick) / (float) Math.max(1, durationTicks), 0.0F, 1.0F);
	}

	/** Spear thrust: small pullback, fast forward stab, then return. Positive points forward. */
	public static float spearThrust(float progress) {
		if (progress <= 0.0F) {
			return 0.0F;
		}
		if (progress < 0.22F) {
			return -0.35F * easeOutCubic(progress / 0.22F);
		}
		if (progress < 0.48F) {
			return -0.35F + 1.30F * easeOutCubic((progress - 0.22F) / 0.26F);
		}
		if (progress < 1.0F) {
			return 0.95F * (1.0F - easeInOutCubic((progress - 0.48F) / 0.52F));
		}
		return 0.0F;
	}

	/** Scythe raise/back part of the sweep. */
	public static float scytheWindup(float progress) {
		if (progress <= 0.0F) {
			return 0.0F;
		}
		if (progress < 0.30F) {
			return easeOutCubic(progress / 0.30F);
		}
		if (progress < 0.55F) {
			return 1.0F - easeInOutCubic((progress - 0.30F) / 0.25F);
		}
		return 0.0F;
	}

	/** Scythe cutting part of the sweep. */
	public static float scytheSweep(float progress) {
		if (progress <= 0.28F) {
			return 0.0F;
		}
		if (progress < 0.55F) {
			return easeOutCubic((progress - 0.28F) / 0.27F);
		}
		if (progress < 1.0F) {
			return 1.0F - easeInOutCubic((progress - 0.55F) / 0.45F);
		}
		return 0.0F;
	}

	/** Applies the attack arm pose to a player or tribute model after vanilla setup. */
	public static void applyToModel(PlayerModel<?> model, LivingEntity entity, InteractionHand hand, int animKind,
			int ageTicks, float partialTick) {
		int duration = WeaponConfig.meleeAnimTicks(animKind);
		if (duration <= 0) {
			return;
		}
		float progress = progress(ageTicks, duration, partialTick);
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND
				? entity.getMainArm()
				: entity.getMainArm().getOpposite();
		ModelPart armPart = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
		float side = arm == HumanoidArm.RIGHT ? -1.0F : 1.0F;
		if (animKind == WeaponConfig.ATTACK_ANIM_SPEAR) {
			float thrust = spearThrust(progress);
			armPart.xRot += -1.25F * thrust;
			armPart.yRot += side * -0.18F * thrust;
			armPart.zRot += side * -0.10F * thrust;
		} else if (animKind == WeaponConfig.ATTACK_ANIM_SCYTHE) {
			float windup = scytheWindup(progress);
			float sweep = scytheSweep(progress);
			armPart.xRot += -0.35F * windup - 1.10F * sweep;
			armPart.zRot += side * (-0.75F * windup + 1.15F * sweep);
			armPart.yRot += side * (0.20F * windup - 0.55F * sweep);
		} else {
			return;
		}
		model.rightSleeve.copyFrom(model.rightArm);
		model.leftSleeve.copyFrom(model.leftArm);
	}

	/**
	 * Renders the local player's first-person hand in the spear or scythe attack pose.
	 *
	 * @return true when this animation handled the hand, so vanilla rendering is skipped
	 */
	public static boolean renderFirstPerson(AbstractClientPlayer player, InteractionHand hand, float partialTick,
			float equipProgress, ItemStack stack, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
		PlayerAttack state = PLAYER_ATTACKS.get(player.getId());
		if (state == null || state.hand() != hand || stack.isEmpty()) {
			return false;
		}
		int duration = WeaponConfig.meleeAnimTicks(state.animKind());
		if (duration <= 0) {
			return false;
		}
		float progress = progress(state.age(), duration, partialTick);
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND
				? player.getMainArm()
				: player.getMainArm().getOpposite();
		boolean right = arm == HumanoidArm.RIGHT;
		float side = right ? 1.0F : -1.0F;

		poseStack.pushPose();
		// Same base hand position as vanilla ItemInHandRenderer.applyItemArmTransform.
		poseStack.translate(side * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
		if (state.animKind() == WeaponConfig.ATTACK_ANIM_SPEAR) {
			float thrust = spearThrust(progress);
			poseStack.translate(side * 0.04F * thrust, 0.08F * thrust, -0.46F * thrust);
			poseStack.mulPose(Axis.XP.rotationDegrees(-62.0F * thrust));
			poseStack.mulPose(Axis.YP.rotationDegrees(side * 12.0F * thrust));
		} else if (state.animKind() == WeaponConfig.ATTACK_ANIM_SCYTHE) {
			float windup = scytheWindup(progress);
			float sweep = scytheSweep(progress);
			poseStack.translate(side * (-0.12F * windup + 0.38F * sweep),
					0.16F * windup - 0.10F * sweep,
					0.14F * windup - 0.32F * sweep);
			poseStack.mulPose(Axis.XP.rotationDegrees(28.0F * windup - 74.0F * sweep));
			poseStack.mulPose(Axis.YP.rotationDegrees(side * (-48.0F * windup + 92.0F * sweep)));
			poseStack.mulPose(Axis.ZP.rotationDegrees(side * (-26.0F * windup + 42.0F * sweep)));
		} else {
			poseStack.popPose();
			return false;
		}
		ItemDisplayContext context = right
				? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
				: ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
		Minecraft.getInstance().getItemRenderer().renderStatic(player, stack, context, !right, poseStack, buffer,
				player.level(), packedLight, OverlayTexture.NO_OVERLAY, player.getId() + context.ordinal());
		poseStack.popPose();
		return true;
	}

	private static float easeOutCubic(float t) {
		float clamped = Mth.clamp(t, 0.0F, 1.0F);
		float inv = 1.0F - clamped;
		return 1.0F - inv * inv * inv;
	}

	private static float easeInOutCubic(float t) {
		float clamped = Mth.clamp(t, 0.0F, 1.0F);
		if (clamped < 0.5F) {
			return 4.0F * clamped * clamped * clamped;
		}
		float inv = -2.0F * clamped + 2.0F;
		return 1.0F - inv * inv * inv / 2.0F;
	}
}
