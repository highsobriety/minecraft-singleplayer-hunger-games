package dev.hungergames.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.hungergames.HungerGamesMod;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;

/**
 * Renders a tribute with the vanilla player model so it looks like another player.
 * Each tribute selects one of 24 generated skins; armor and name tags are rendered by vanilla layers.
 */
public class TributeRenderer extends LivingEntityRenderer<TributeEntity, PlayerModel<TributeEntity>> {
	private static final ResourceLocation[] TEXTURES = createTextures();

	public TributeRenderer(EntityRendererProvider.Context context) {
		super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
		this.addLayer(new HumanoidArmorLayer<>(
				this,
				new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
				new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
				context.getModelManager()));
		// Renders the held sword, axe, bow or other item in the tribute's hand.
		this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
	}

	private static ResourceLocation[] createTextures() {
		ResourceLocation[] textures = new ResourceLocation[GamesConfig.TRIBUTE_SKIN_COUNT];
		for (int skin = 0; skin < textures.length; skin++) {
			textures[skin] = ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID,
					"textures/entity/tribute/tribute_" + String.format("%02d", skin + 1) + ".png");
		}
		return textures;
	}

	@Override
	public void render(TributeEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
			MultiBufferSource buffer, int packedLight) {
		setModelProperties(entity);
		super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
	}

	/** Uses the same held-item arm poses as a vanilla player, so weapons sit and swing right. */
	private void setModelProperties(TributeEntity entity) {
		PlayerModel<TributeEntity> model = getModel();
		model.crouching = entity.isCrouching();
		HumanoidModel.ArmPose mainPose = getArmPose(entity, InteractionHand.MAIN_HAND);
		HumanoidModel.ArmPose offPose = getArmPose(entity, InteractionHand.OFF_HAND);
		if (mainPose.isTwoHanded()) {
			offPose = entity.getOffhandItem().isEmpty()
					? HumanoidModel.ArmPose.EMPTY
					: HumanoidModel.ArmPose.ITEM;
		}
		if (entity.getMainArm() == HumanoidArm.RIGHT) {
			model.rightArmPose = mainPose;
			model.leftArmPose = offPose;
		} else {
			model.rightArmPose = offPose;
			model.leftArmPose = mainPose;
		}
	}

	private static HumanoidModel.ArmPose getArmPose(TributeEntity entity, InteractionHand hand) {
		ItemStack stack = entity.getItemInHand(hand);
		if (stack.isEmpty()) {
			return HumanoidModel.ArmPose.EMPTY;
		}
		if (entity.isUsingItem() && entity.getUsedItemHand() == hand && entity.getUseItemRemainingTicks() > 0) {
			UseAnim anim = stack.getUseAnimation();
			switch (anim) {
				case BLOCK -> {
					return HumanoidModel.ArmPose.BLOCK;
				}
				case BOW -> {
					return HumanoidModel.ArmPose.BOW_AND_ARROW;
				}
				case SPEAR -> {
					return HumanoidModel.ArmPose.THROW_SPEAR;
				}
				case CROSSBOW -> {
					return HumanoidModel.ArmPose.CROSSBOW_CHARGE;
				}
				case SPYGLASS -> {
					return HumanoidModel.ArmPose.SPYGLASS;
				}
				case TOOT_HORN -> {
					return HumanoidModel.ArmPose.TOOT_HORN;
				}
				case BRUSH -> {
					return HumanoidModel.ArmPose.BRUSH;
				}
				default -> {
				}
			}
		}
		if (!entity.swinging && stack.is(Items.CROSSBOW) && CrossbowItem.isCharged(stack)) {
			return HumanoidModel.ArmPose.CROSSBOW_HOLD;
		}
		return HumanoidModel.ArmPose.ITEM;
	}

	@Override
	public ResourceLocation getTextureLocation(TributeEntity entity) {
		int index = Mth.clamp(entity.getSkinIndex() - 1, 0, TEXTURES.length - 1);
		return TEXTURES[index];
	}
}
