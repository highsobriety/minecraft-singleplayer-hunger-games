package dev.hungergames.client;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.entity.ModEntities;
import dev.hungergames.net.MeleeAnimS2CPayload;
import dev.hungergames.net.SpectatorRosterS2CPayload;
import dev.hungergames.net.ThrowKnifeAnimS2CPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public class HungerGamesClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.TRIBUTE, TributeRenderer::new);
		EntityRendererRegistry.register(ModEntities.THROWING_KNIFE, ThrownItemRenderer::new);
		HungerGamesMod.openSetupScreen = () -> Minecraft.getInstance().setScreen(new GamesSetupScreen());
		SpectatorKeyMappings.register();
		ClientPlayNetworking.registerGlobalReceiver(ThrowKnifeAnimS2CPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ThrowAnimation.startPlayer(payload.entityId(), payload.offHand())));
		ClientPlayNetworking.registerGlobalReceiver(MeleeAnimS2CPayload.TYPE, (payload, context) ->
				context.client().execute(() -> WeaponAnimation.startPlayer(payload.entityId(), payload.animKind(),
						payload.offHand())));
		ClientPlayNetworking.registerGlobalReceiver(SpectatorRosterS2CPayload.TYPE, (payload, context) ->
				context.client().execute(() -> SpectatorUi.update(payload)));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SpectatorUi.clear());
		HudRenderCallback.EVENT.register((graphics, deltaTracker) -> SpectatorUi.renderHud(graphics));
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.level == null) {
				ThrowAnimation.clear();
				WeaponAnimation.clear();
				SpectatorUi.clear();
			} else {
				ThrowAnimation.tickClient();
				WeaponAnimation.tickClient();
				SpectatorUi.tick(client);
				SpectatorKeyMappings.tick(client);
			}
		});
	}
}
