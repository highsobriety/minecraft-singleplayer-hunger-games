package dev.hungergames.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hungergames.net.SpectatorControlC2SPayload;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Key bindings for the spectator tribute list and previous/next switching. */
public final class SpectatorKeyMappings {
	private static final String CATEGORY = "key.categories.hungergames";
	public static KeyMapping openList;
	public static KeyMapping previous;
	public static KeyMapping next;

	private SpectatorKeyMappings() {
	}

	public static void register() {
		openList = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.hungergames.spectator_list", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
		previous = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.hungergames.spectator_previous", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_BRACKET, CATEGORY));
		next = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.hungergames.spectator_next", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, CATEGORY));
	}

	public static void tick(Minecraft client) {
		if (!SpectatorUi.isActive()) {
			return;
		}
		while (openList.consumeClick()) {
			if (client.screen == null && client.player != null) {
				client.setScreen(new SpectatorPanelScreen());
			}
		}
		while (previous.consumeClick()) {
			SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_PREVIOUS, 0);
		}
		while (next.consumeClick()) {
			SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_NEXT, 0);
		}
	}
}
