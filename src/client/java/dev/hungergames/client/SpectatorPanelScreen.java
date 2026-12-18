package dev.hungergames.client;

import dev.hungergames.net.SpectatorControlC2SPayload;
import dev.hungergames.net.SpectatorRosterS2CPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Non-pausing transparent panel with the living tribute list and Previous, Next and Free buttons.
 * The world keeps running behind it, so clicking a name moves the spectator camera at once.
 */
public final class SpectatorPanelScreen extends Screen {
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private int listX;
	private int listY;
	private int rowHeight;
	private int colWidth;
	private int rows;
	private int prevX;
	private int nextX;
	private int freeX;
	private int buttonY;
	private int buttonWidth;
	private int buttonHeight;

	public SpectatorPanelScreen() {
		super(Component.translatable("screen.hungergames.spectator.title"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// Keep the world clear behind the small side panel.
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		updateLayout();
		SpectatorUi.renderPanel(graphics, this, width, height, mouseX, mouseY);
	}

	private void updateLayout() {
		List<SpectatorRosterS2CPayload.Entry> entries = SpectatorUi.entries();
		int count = entries.size();
		int cols = count > 12 ? 2 : 1;
		colWidth = cols == 2 ? 90 : 134;
		panelWidth = cols * colWidth + 12;
		rowHeight = 11;
		rows = Math.max(1, (count + cols - 1) / cols);
		int listHeight = rows * rowHeight;
		buttonHeight = 16;
		panelX = Math.max(4, width - panelWidth - 6);
		panelY = 6;
		panelHeight = 7 + 12 + 4 + listHeight + 6 + buttonHeight + 6 + 10 + 6;
		if (panelY + panelHeight > height - 4) {
			panelY = Math.max(4, height - panelHeight - 4);
		}
		listX = panelX + 6;
		listY = panelY + 7 + 12 + 4;
		buttonY = panelY + panelHeight - 6 - 10 - 6 - buttonHeight;
		int available = panelWidth - 12 - 8;
		buttonWidth = available / 3;
		prevX = panelX + 6;
		nextX = prevX + buttonWidth + 4;
		freeX = nextX + buttonWidth + 4;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != 0) {
			return super.mouseClicked(mouseX, mouseY, button);
		}
		updateLayout();
		if (!SpectatorUi.isActive()) {
			onClose();
			return true;
		}
		List<SpectatorRosterS2CPayload.Entry> entries = SpectatorUi.entries();
		for (int i = 0; i < entries.size(); i++) {
			int col = i / rows;
			int row = i % rows;
			int x = listX + col * colWidth;
			int y = listY + row * rowHeight;
			if (mouseX >= x - 2 && mouseX < x + colWidth - 5 && mouseY >= y - 1 && mouseY < y + rowHeight - 2) {
				SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_SELECT, entries.get(i).entityId());
				onClose();
				return true;
			}
		}
		if (inButton(mouseX, mouseY, prevX)) {
			SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_PREVIOUS, 0);
			return true;
		}
		if (inButton(mouseX, mouseY, nextX)) {
			SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_NEXT, 0);
			return true;
		}
		if (inButton(mouseX, mouseY, freeX)) {
			if (SpectatorUi.currentEntityId() != 0) {
				SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_FREE, 0);
			}
			onClose();
			return true;
		}
		if (mouseX < panelX || mouseX > panelX + panelWidth || mouseY < panelY || mouseY > panelY + panelHeight) {
			onClose();
			return true;
		}
		return true;
	}

	private boolean inButton(double mouseX, double mouseY, int x) {
		return mouseX >= x && mouseX < x + buttonWidth && mouseY >= buttonY && mouseY < buttonY + buttonHeight;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (SpectatorKeyMappings.openList != null && SpectatorKeyMappings.openList.matches(keyCode, scanCode)) {
			onClose();
			return true;
		}
		if (SpectatorKeyMappings.previous != null && SpectatorKeyMappings.previous.matches(keyCode, scanCode)) {
			SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_PREVIOUS, 0);
			return true;
		}
		if (SpectatorKeyMappings.next != null && SpectatorKeyMappings.next.matches(keyCode, scanCode)) {
			SpectatorUi.sendControl(SpectatorControlC2SPayload.ACTION_NEXT, 0);
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}
}
