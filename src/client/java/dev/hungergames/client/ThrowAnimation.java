package dev.hungergames.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.hungergames.config.WeaponConfig;
import dev.hungergames.item.ModItems;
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
 * Short throwing-hand animation for throwing knives.
 *
 * <p>The hand pulls back behind the head for the first third of the animation, swings over the
 * shoulder in an overhand arc to release the knife, follows through, and returns to rest.
 * Clients play it from the server's throw packet for players and from the synced animation age
 * of {@link dev.hungergames.entity.TributeEntity} for NPCs.</p>
 */
public final class ThrowAnimation {
	private static final float WINDUP_END = 0.35F;
	private static final float SNAP_END = 0.62F;
	/** Arm angle at full windup: raised up and back behind the head (radians, arm hangs down at 0). */
	private static final float WINDUP_ANGLE = 2.45F;
	/** Arm angle at release: forward and slightly above horizontal, after passing over the top. */
	private static final float RELEASE_ANGLE = 4.55F;
	private static final float TWO_PI = (float) (Math.PI * 2.0D);

	private static final Map<Integer, PlayerThrow> PLAYER_THROWS = new ConcurrentHashMap<>();

	private ThrowAnimation() {
	}

	/** One active throw animation for a player entity. */
	public record PlayerThrow(InteractionHand hand, int age) {
	}

	/** Starts a player's throw animation at age 0. */
	public static void startPlayer(int entityId, boolean offHand) {
		PLAYER_THROWS.put(entityId, new PlayerThrow(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, 0));
	}

	/** Advances all player throw animations by one client tick. */
	public static void tickClient() {
		if (PLAYER_THROWS.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<Integer, PlayerThrow>> iterator = PLAYER_THROWS.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<Integer, PlayerThrow> entry = iterator.next();
			PlayerThrow state = entry.getValue();
			int nextAge = state.age() + 1;
			if (nextAge >= WeaponConfig.THROW_ANIM_TICKS) {
				iterator.remove();
			} else {
				entry.setValue(new PlayerThrow(state.hand(), nextAge));
			}
		}
	}

	public static PlayerThrow getPlayer(int entityId) {
		return PLAYER_THROWS.get(entityId);
	}

	public static void clear() {
		PLAYER_THROWS.clear();
	}

	/** Returns 0 at the start of the throw and 1 at the end. */
	public static float progress(int ageTicks, float partialTick) {
		return Mth.clamp((ageTicks + partialTick) / (float) WeaponConfig.THROW_ANIM_TICKS, 0.0F, 1.0F);
	}

	/** Windup amount: 0 -> 1 while pulling back, then back to 0 during the snap. */
	public static float windup(float progress) {
		if (progress <= 0.0F) {
			return 0.0F;
		}
		if (progress < WINDUP_END) {
			return easeOutCubic(progress / WINDUP_END);
		}
		if (progress < SNAP_END) {
			return 1.0F - easeInOutCubic((progress - WINDUP_END) / (SNAP_END - WINDUP_END));
		}
		return 0.0F;
	}

	/** Release amount: 0 -> 1 during the snap, then back to 0 during recovery. */
	public static float release(float progress) {
		if (progress <= WINDUP_END) {
			return 0.0F;
		}
		if (progress < SNAP_END) {
			return easeOutCubic((progress - WINDUP_END) / (SNAP_END - WINDUP_END));
		}
		if (progress < 1.0F) {
			return 1.0F - easeInOutCubic((progress - SNAP_END) / (1.0F - SNAP_END));
		}
		return 0.0F;
	}

	/**
	 * Arm swing for an overhand throw, in radians from the resting downward arm.
	 * The angle keeps increasing: back and up behind the head, over the top, forward at release,
	 * then down in front for the follow-through until it reaches a full turn (the resting pose).
	 */
	public static float swingAngle(float progress) {
		if (progress <= 0.0F) {
			return 0.0F;
		}
		if (progress < WINDUP_END) {
			return WINDUP_ANGLE * easeOutCubic(progress / WINDUP_END);
		}
		if (progress < SNAP_END) {
			return WINDUP_ANGLE + (RELEASE_ANGLE - WINDUP_ANGLE)
					* easeInOutCubic((progress - WINDUP_END) / (SNAP_END - WINDUP_END));
		}
		if (progress < 1.0F) {
			return RELEASE_ANGLE + (TWO_PI - RELEASE_ANGLE)
					* easeInOutCubic((progress - SNAP_END) / (1.0F - SNAP_END));
		}
		return TWO_PI;
	}

	/** Applies the overhand throw arm pose to a player or tribute model after vanilla model setup. */
	public static void applyToModel(PlayerModel<?> model, LivingEntity entity, InteractionHand hand, int ageTicks,
			float partialTick) {
		float progress = progress(ageTicks, partialTick);
		float windup = windup(progress);
		float release = release(progress);
		if (windup <= 0.0F && release <= 0.0F) {
			return;
		}
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND
				? entity.getMainArm()
				: entity.getMainArm().getOpposite();
		ModelPart armPart = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
		float side = arm == HumanoidArm.RIGHT ? -1.0F : 1.0F;
		// Rotate the arm continuously over the shoulder, keeping it slightly out to clear the head.
		armPart.xRot += swingAngle(progress);
		armPart.zRot += side * 0.34F * Math.min(1.0F, windup + release);
		model.rightSleeve.copyFrom(model.rightArm);
		model.leftSleeve.copyFrom(model.leftArm);
	}

	/**
	 * Renders the local player's first-person hand in the throw pose.
	 *
	 * @return true when the throw animation handled this hand, so vanilla rendering is skipped
	 */
	public static boolean renderFirstPerson(AbstractClientPlayer player, InteractionHand hand, float partialTick,
			float equipProgress, ItemStack stack, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
		PlayerThrow state = PLAYER_THROWS.get(player.getId());
		if (state == null || state.hand() != hand) {
			return false;
		}
		float progress = progress(state.age(), partialTick);
		float windup = windup(progress);
		float release = release(progress);
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND
				? player.getMainArm()
				: player.getMainArm().getOpposite();
		boolean right = arm == HumanoidArm.RIGHT;
		float side = right ? 1.0F : -1.0F;

		poseStack.pushPose();
		// Same base hand position as vanilla ItemInHandRenderer.applyItemArmTransform.
		poseStack.translate(side * 0.56F, -0.52F + equipProgress * -0.6F, -0.72F);
		// Raise the knife high and back beside the head, then swing it forward and down.
		poseStack.translate(side * (0.10F * windup - 0.28F * release),
				0.34F * windup - 0.10F * release,
				0.16F * windup - 0.50F * release);
		poseStack.mulPose(Axis.XP.rotationDegrees(55.0F * windup - 50.0F * release));
		poseStack.mulPose(Axis.YP.rotationDegrees(side * (22.0F * windup - 18.0F * release)));
		poseStack.mulPose(Axis.ZP.rotationDegrees(side * (30.0F * windup - 8.0F * release)));

		// The knife leaves the inventory at once, so keep showing a knife during the short throw.
		ItemStack renderStack = stack.isEmpty() ? new ItemStack(ModItems.THROWING_KNIFE) : stack;
		ItemDisplayContext context = right
				? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
				: ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
		Minecraft.getInstance().getItemRenderer().renderStatic(player, renderStack, context, !right, poseStack, buffer,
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
