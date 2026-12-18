package dev.hungergames.client;

import dev.hungergames.game.MatchSettings;
import dev.hungergames.item.ModItems;
import dev.hungergames.net.StartGamesC2SPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Setup menu shown when the player right-clicks the Hunger Games Horn.
 * The Game Maker picks the arena size, countdown, tribute count, loot chest count, random
 * structures, play or spectator mode and the tribute name preset, then "Start Games" sends
 * the choices to the server. The arena always builds around the position where the player
 * stands when the match starts.
 */
public final class GamesSetupScreen extends Screen {
	private static final int[] ARENA_RADII = {
			MatchSettings.SMALL_ARENA_RADIUS,
			MatchSettings.MEDIUM_ARENA_RADIUS,
			MatchSettings.LARGE_ARENA_RADIUS
	};
	private static final String[] ARENA_LABELS = {"Small", "Medium", "Large"};
	private static final int STEP_COUNTDOWN = 1;
	private static final int STEP_TRIBUTES = 1;
	private static final int STEP_CHESTS = 1;
	private static final int ROW_COUNT = 7;
	private static final int ROW_STEP = 20;
	private static final int BTN_W = 20;
	private static final int BTN_H = 18;
	private static final int PANEL_HEIGHT = 226;

	// The screen remembers the last choices for this game session.
	private static int lastRadius = MatchSettings.defaults().arenaRadius();
	private static int lastCountdown = MatchSettings.defaults().countdownSeconds();
	private static int lastTributes = MatchSettings.defaults().tributeCount();
	private static int lastChests = MatchSettings.defaults().chestCount();
	private static boolean lastStructures = MatchSettings.defaults().structures();
	private static boolean lastSpectator = MatchSettings.defaults().spectator();
	private static boolean lastHungerGamesNames = MatchSettings.defaults().hungerGamesNames();

	private int sizeIndex;
	private int countdown;
	private int tributes;
	private int chests;
	private boolean structures;
	private boolean spectator;
	private boolean hungerGamesNames;

	private int panelLeft;
	private int panelRight;
	private int panelTop;
	private int minusX;
	private int plusX;
	private int valueCenterX;
	private int valueBoxWidth;

	public GamesSetupScreen() {
		super(Component.translatable("screen.hungergames.setup.title"));
		this.sizeIndex = sizeIndexOf(lastRadius);
		this.countdown = lastCountdown;
		this.tributes = lastTributes;
		this.chests = lastChests;
		this.structures = lastStructures;
		this.spectator = lastSpectator;
		this.hungerGamesNames = lastHungerGamesNames;
	}

	private static int sizeIndexOf(int radius) {
		int best = 0;
		int bestDiff = Integer.MAX_VALUE;
		for (int i = 0; i < ARENA_RADII.length; i++) {
			int diff = Math.abs(ARENA_RADII[i] - radius);
			if (diff < bestDiff) {
				bestDiff = diff;
				best = i;
			}
		}
		return best;
	}

	// --- layout -------------------------------------------------------------------------

	private int rowY(int row) {
		return this.panelTop + 34 + row * ROW_STEP;
	}

	private void updateLayout() {
		int cx = this.width / 2;
		int panelWidth = Math.min(420, this.width - 8);
		this.panelLeft = cx - panelWidth / 2;
		this.panelRight = this.panelLeft + panelWidth;
		this.panelTop = Math.max(2, (this.height - PANEL_HEIGHT) / 2);
		this.valueBoxWidth = Math.max(108, Math.min(168, panelWidth - 248));
		int groupRight = this.panelRight - 14;
		this.minusX = groupRight - (BTN_W + 6 + this.valueBoxWidth + 6 + BTN_W);
		this.plusX = groupRight - BTN_W;
		this.valueCenterX = this.minusX + BTN_W + 6 + this.valueBoxWidth / 2;
	}

	// --- widgets ------------------------------------------------------------------------

	private void addArrowButton(int row, boolean plus, Runnable action) {
		int x = plus ? this.plusX : this.minusX;
		addRenderableWidget(Button.builder(Component.literal(plus ? "+" : "-"), b -> action.run())
				.bounds(x, rowY(row), BTN_W, BTN_H).build());
	}

	@Override
	protected void init() {
		updateLayout();

		// Row 0: arena size preset.
		addArrowButton(0, false, () -> {
			if (sizeIndex > 0) {
				sizeIndex--;
			}
		});
		addArrowButton(0, true, () -> {
			if (sizeIndex < ARENA_RADII.length - 1) {
				sizeIndex++;
			}
		});

		// Row 1: countdown seconds.
		addArrowButton(1, false, () ->
				countdown = Math.max(MatchSettings.MIN_COUNTDOWN_SECONDS, countdown - STEP_COUNTDOWN));
		addArrowButton(1, true, () ->
				countdown = Math.min(MatchSettings.MAX_COUNTDOWN_SECONDS, countdown + STEP_COUNTDOWN));

		// Row 2: NPC tribute count. Spectator mode allows 24 because an AI takes the player's spot.
		addArrowButton(2, false, () ->
				tributes = Math.max(MatchSettings.MIN_TRIBUTE_COUNT, tributes - STEP_TRIBUTES));
		addArrowButton(2, true, () ->
				tributes = Math.min(spectator ? MatchSettings.MAX_SPECTATOR_TRIBUTE_COUNT
						: MatchSettings.MAX_TRIBUTE_COUNT, tributes + STEP_TRIBUTES));

		// Row 3: loot chests around the Cornucopia.
		addArrowButton(3, false, () ->
				chests = Math.max(MatchSettings.MIN_CHEST_COUNT, chests - STEP_CHESTS));
		addArrowButton(3, true, () ->
				chests = Math.min(MatchSettings.MAX_CHEST_COUNT, chests + STEP_CHESTS));

		// Row 4: random structures inside the arena.
		addArrowButton(4, false, () -> structures = false);
		addArrowButton(4, true, () -> structures = true);

		// Row 5: play as a tribute or watch as a spectator (game maker).
		addArrowButton(5, false, () -> {
			spectator = false;
			tributes = Math.min(tributes, MatchSettings.MAX_TRIBUTE_COUNT);
		});
		addArrowButton(5, true, () -> {
			spectator = true;
			tributes = MatchSettings.MAX_SPECTATOR_TRIBUTE_COUNT;
		});

		// Row 6: default tribute names or 74th Hunger Games tribute names.
		addArrowButton(6, false, () -> hungerGamesNames = false);
		addArrowButton(6, true, () -> hungerGamesNames = true);

		// Start and cancel buttons.
		int cx = this.width / 2;
		int buttonY = this.panelTop + 202;
		addRenderableWidget(Button.builder(Component.translatable("screen.hungergames.setup.start"), b -> startGames())
				.bounds(cx - 104, buttonY, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("screen.hungergames.setup.cancel"), b -> this.onClose())
				.bounds(cx + 4, buttonY, 100, 20).build());
	}

	private void startGames() {
		lastRadius = ARENA_RADII[sizeIndex];
		lastCountdown = countdown;
		lastTributes = tributes;
		lastChests = chests;
		lastStructures = structures;
		lastSpectator = spectator;
		lastHungerGamesNames = hungerGamesNames;
		ClientPlayNetworking.send(new StartGamesC2SPayload(lastRadius, lastCountdown, lastTributes, lastChests,
				lastStructures, lastSpectator, lastHungerGamesNames));
		this.onClose();
	}

	// --- drawing ------------------------------------------------------------------------

	private void drawRow(GuiGraphics graphics, int row, Component label, String value, int valueColor) {
		int y = rowY(row);
		graphics.fill(this.panelLeft + 10, y - 1, this.panelRight - 10, y + BTN_H - 1,
				row % 2 == 0 ? 0x24FFFFFF : 0x10FFFFFF);
		int textY = y + 5;
		graphics.drawString(this.font, label, this.panelLeft + 18, textY, 0xFFE8ECF5, false);
		graphics.drawCenteredString(this.font, value, this.valueCenterX, textY, valueColor);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		int cx = this.width / 2;
		int top = this.panelTop;
		int left = this.panelLeft;
		int right = this.panelRight;

		// Soft shadow, dark panel, and a thin bronze border.
		graphics.fill(left - 2, top - 2, right + 2, top + PANEL_HEIGHT + 2, 0x70000000);
		graphics.fill(left, top, right, top + PANEL_HEIGHT, 0xFF8E7436);
		graphics.fill(left + 1, top + 1, right - 1, top + PANEL_HEIGHT - 1, 0xFF131A28);
		graphics.fill(left + 1, top + 1, right - 1, top + 30, 0xFF1B2436);
		graphics.fill(left + 14, top + 30, right - 14, top + 31, 0x99C9A24D);

		// Header: small horn icon next to the title.
		int titleWidth = this.font.width(this.title);
		int iconX = Math.max(left + 12, cx - titleWidth / 2 - 22);
		graphics.renderItem(new ItemStack(ModItems.HUNGER_GAMES_HORN), iconX, top + 7);
		graphics.drawCenteredString(this.font, this.title, cx, top + 11, 0xFFFFD75E);

		int valueColor = 0xFF7FE7F5;

		MatchSettings preview = new MatchSettings(ARENA_RADII[sizeIndex], countdown, tributes, chests, structures,
				spectator, hungerGamesNames);
		String sizeText = ARENA_LABELS[sizeIndex] + " (" + preview.diameter() + " / "
				+ preview.domeDiameter() + ")";
		drawRow(graphics, 0, Component.translatable("screen.hungergames.setup.arena_size"), sizeText, valueColor);
		drawRow(graphics, 1, Component.translatable("screen.hungergames.setup.countdown"),
				countdown + (countdown == 1 ? " second" : " seconds"), valueColor);
		drawRow(graphics, 2, Component.translatable("screen.hungergames.setup.tributes"),
				tributes + (tributes == 1 ? " NPC" : " NPCs"), valueColor);
		drawRow(graphics, 3, Component.translatable("screen.hungergames.setup.chests"),
				chests + (chests == 1 ? " chest" : " chests"), valueColor);
		drawRow(graphics, 4, Component.translatable("screen.hungergames.setup.structures"),
				Component.translatable(structures ? "screen.hungergames.setup.on" : "screen.hungergames.setup.off")
						.getString(),
				structures ? 0xFF7CEB8A : 0xFFFF7B7B);
		drawRow(graphics, 5, Component.translatable("screen.hungergames.setup.mode"),
				Component.translatable(spectator ? "screen.hungergames.setup.mode_spectator"
						: "screen.hungergames.setup.mode_play").getString(),
				spectator ? 0xFFFFD75E : valueColor);
		drawRow(graphics, 6, Component.translatable("screen.hungergames.setup.names"),
				Component.translatable(hungerGamesNames ? "screen.hungergames.setup.names_hunger_games"
						: "screen.hungergames.setup.names_default").getString(),
				hungerGamesNames ? 0xFFFFD75E : valueColor);

		graphics.drawCenteredString(this.font, Component.translatable("screen.hungergames.setup.note1"),
				cx, top + 178, 0xFFAEB6C6);
		graphics.drawCenteredString(this.font, Component.translatable(
						spectator ? "screen.hungergames.setup.note2_spectator" : "screen.hungergames.setup.note2"),
				cx, top + 189, 0xFFAEB6C6);
	}
}
