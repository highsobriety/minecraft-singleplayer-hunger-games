package dev.hungergames.client;

import dev.hungergames.net.SpectatorControlC2SPayload;
import dev.hungergames.net.SpectatorRosterS2CPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Client-side state for the spectator tribute UI and the small always-on HUD strip.
 * The server sends the living tribute list about twice a second and after every change.
 */
public final class SpectatorUi {
	private static boolean active;
	private static int currentEntityId;
	private static List<SpectatorRosterS2CPayload.Entry> entries = List.of();

	private SpectatorUi() {
	}

	public static void update(SpectatorRosterS2CPayload payload) {
		active = payload.active();
		currentEntityId = payload.currentEntityId();
		entries = payload.entries();
	}

	public static void clear() {
		active = false;
		currentEntityId = 0;
		entries = List.of();
	}

	public static boolean isActive() {
		return active;
	}

	public static int currentEntityId() {
		return currentEntityId;
	}

	public static List<SpectatorRosterS2CPayload.Entry> entries() {
		return entries;
	}

	public static String currentName() {
		for (SpectatorRosterS2CPayload.Entry entry : entries) {
			if (entry.entityId() == currentEntityId) {
				return entry.name();
			}
		}
		return null;
	}

	public static void tick(Minecraft client) {
		if (client.level == null || client.player == null) {
			clear();
			return;
		}
		if (!active && client.screen instanceof SpectatorPanelScreen) {
			client.setScreen(null);
		}
	}

	/** Sends a spectator control request when the UI is active. */
	public static void sendControl(int action, int entityId) {
		if (!active) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.getConnection() == null) {
			return;
		}
		ClientPlayNetworking.send(new SpectatorControlC2SPayload(action, entityId));
	}

	/** Draws the small top-right strip when the full tribute list is closed. */
	public static void renderHud(GuiGraphics graphics) {
		Minecraft client = Minecraft.getInstance();
		if (!active || client.player == null || client.options.hideGui || client.screen != null) {
			return;
		}
		int width = client.getWindow().getGuiScaledWidth();
		Component title = Component.translatable("screen.hungergames.spectator.hud_watching",
				currentName() != null ? Component.literal(currentName())
						: Component.translatable("screen.hungergames.spectator.free_name"));
		Component hint = Component.translatable("screen.hungergames.spectator.hud_hint",
				SpectatorKeyMappings.openList.getTranslatedKeyMessage(),
				SpectatorKeyMappings.previous.getTranslatedKeyMessage(),
				SpectatorKeyMappings.next.getTranslatedKeyMessage());
		int textWidth = Math.max(client.font.width(title), client.font.width(hint));
		int panelWidth = textWidth + 12;
		int x = Math.max(4, width - panelWidth - 6);
		graphics.fill(x, 6, x + panelWidth, 34, 0xA0101010);
		graphics.fill(x, 6, x + panelWidth, 7, 0xFFD4A017);
		graphics.drawString(client.font, title, x + 6, 11, 0xFFFFD166, true);
		graphics.drawString(client.font, hint, x + 6, 22, 0xFFD0D0D0, false);
	}

	/** Draws the full list panel. Used by {@link SpectatorPanelScreen}. */
	public static void renderPanel(GuiGraphics graphics, Screen screen, int width, int height, int mouseX, int mouseY) {
		Minecraft client = Minecraft.getInstance();
		int count = entries.size();
		int cols = count > 12 ? 2 : 1;
		int colWidth = cols == 2 ? 90 : 134;
		int panelWidth = cols * colWidth + 12;
		int rowHeight = 11;
		int rows = Math.max(1, (count + cols - 1) / cols);
		int headerHeight = 12;
		int listHeight = rows * rowHeight;
		int buttonHeight = 16;
		int panelX = Math.max(4, width - panelWidth - 6);
		int panelY = 6;
		int panelHeight = 7 + headerHeight + 4 + listHeight + 6 + buttonHeight + 6 + 10 + 6;
		if (panelY + panelHeight > height - 4) {
			panelY = Math.max(4, height - panelHeight - 4);
		}

		graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xD0101010);
		graphics.fill(panelX, panelY, panelX + cols * colWidth + 12, panelY + 1, 0xFFD4A017);

		Component heading = Component.translatable("screen.hungergames.spectator.title");
		graphics.drawString(client.font, heading, panelX + 6, panelY + 6, 0xFFFFD166, true);
		Component left = Component.translatable("screen.hungergames.spectator.left", count);
		graphics.drawString(client.font, left, panelX + panelWidth - 6 - client.font.width(left), panelY + 6,
				0xFFD0D0D0, false);

		int listX = panelX + 6;
		int listY = panelY + 7 + headerHeight + 4;
		if (count == 0) {
			Component empty = Component.translatable("screen.hungergames.spectator.empty");
			graphics.drawString(client.font, empty, listX + 2, listY + 2, 0xFFB0B0B0, false);
		} else {
			for (int i = 0; i < count; i++) {
				SpectatorRosterS2CPayload.Entry entry = entries.get(i);
				int col = i / rows;
				int row = i % rows;
				int x = listX + col * colWidth;
				int y = listY + row * rowHeight;
				boolean selected = entry.entityId() == currentEntityId;
				boolean hovered = mouseX >= x && mouseX < x + colWidth - 4 && mouseY >= y && mouseY < y + rowHeight - 1;
				if (selected) {
					graphics.fill(x - 2, y - 1, x + colWidth - 5, y + rowHeight - 2, 0x66B8860B);
				} else if (hovered) {
					graphics.fill(x - 2, y - 1, x + colWidth - 5, y + rowHeight - 2, 0x40FFFFFF);
				}
				int color = selected ? 0xFFFFF0A0 : hovered ? 0xFFFFFFFF : 0xFFD0D0D0;
				String name = trim(client, entry.name(), colWidth - 8);
				graphics.drawString(client.font, name, x, y, color, false);
			}
		}

		int buttonY = panelY + panelHeight - 6 - 10 - 6 - buttonHeight;
		int available = panelWidth - 12 - 8;
		int buttonWidth = available / 3;
		int prevX = panelX + 6;
		int nextX = prevX + buttonWidth + 4;
		int freeX = nextX + buttonWidth + 4;
		drawButton(graphics, client, prevX, buttonY, buttonWidth, buttonHeight,
				Component.translatable("screen.hungergames.spectator.previous"), mouseX, mouseY);
		drawButton(graphics, client, nextX, buttonY, buttonWidth, buttonHeight,
				Component.translatable("screen.hungergames.spectator.next"), mouseX, mouseY);
		drawButton(graphics, client, freeX, buttonY, buttonWidth, buttonHeight,
				Component.translatable("screen.hungergames.spectator.free"), mouseX, mouseY,
				currentEntityId != 0);
		Component hint = Component.translatable("screen.hungergames.spectator.hint");
		graphics.drawString(client.font, hint, panelX + 6, panelY + panelHeight - 13, 0xFF909090, false);
	}

	private static void drawButton(GuiGraphics graphics, Minecraft client, int x, int y, int width, int height,
			Component label, int mouseX, int mouseY) {
		drawButton(graphics, client, x, y, width, height, label, mouseX, mouseY, true);
	}

	private static void drawButton(GuiGraphics graphics, Minecraft client, int x, int y, int width, int height,
			Component label, int mouseX, int mouseY, boolean enabled) {
		boolean hovered = enabled && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
		int fill = !enabled ? 0x80202020 : hovered ? 0xFFB8860B : 0xFF5A4210;
		graphics.fill(x, y, x + width, y + height, fill);
		graphics.fill(x, y, x + width, y + 1, enabled ? 0xFFE8C060 : 0xFF404040);
		int textColor = enabled ? 0xFFFFFFFF : 0xFF808080;
		graphics.drawCenteredString(client.font, label, x + width / 2, y + (height - 8) / 2, textColor);
	}

	private static String trim(Minecraft client, String text, int maxWidth) {
		if (client.font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "...";
		String cut = text;
		while (!cut.isEmpty() && client.font.width(cut + ellipsis) > maxWidth) {
			cut = cut.substring(0, cut.length() - 1);
		}
		return cut + ellipsis;
	}
}
