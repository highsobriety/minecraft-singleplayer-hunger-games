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
 * The player picks the arena size, countdown, tribute count, loot chest count, whether
 * random structures spawn inside the arena and whether to play or spectate, then "Start Games"
 * sends the choices to the server. The arena always builds around the position where the
 * player stands when the match starts.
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
	private static final int ROW_COUNT = 6;
	private static final int PANEL_HEIGHT = 232;

	// The screen remembers the last choices for this game session.
	private static int lastRadius = MatchSettings.defaults().arenaRadius();
	private static int lastCountdown = MatchSettings.defaults().countdownSeconds();
	private static int lastTributes = MatchSettings.defaults().tributeCount();
	private static int lastChests = MatchSettings.defaults().chestCount();
	private static boolean lastStructures = MatchSettings.defaults().structures();
	private static boolean lastSpectator = MatchSettings.defaults().spectator();

	private int sizeIndex;
	private int countdown;
	private int tributes;
	private int chests;
	private boolean structures;
	private boolean spectator;

	public GamesSetupScreen() {
		super(Component.translatable("screen.hungergames.setup.title"));
		this.sizeIndex = sizeIndexOf(lastRadius);
		this.countdown = lastCountdown;
		this.tributes = lastTributes;
		this.chests = lastChests;
		this.structures = lastStructures;
		this.spectator = lastSpectator;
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

	private int panelTop() {
		return (this.height - PANEL_HEIGHT) / 2;
	}

	private int rowY(int row) {
		return panelTop() + 38 + row * 22;
	}

	// --- widgets ------------------------------------------------------------------------

	@Override
	protected void init() {
		int cx = this.width / 2;
		int minusX = cx - 10;
		int plusX = cx + 144;
		int btnW = 26;

		// Row 0: arena size preset.
		addRenderableWidget(Button.builder(Component.literal("-"), b -> {
			if (sizeIndex > 0) {
				sizeIndex--;
			}
		}).bounds(minusX, rowY(0), btnW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> {
			if (sizeIndex < ARENA_RADII.length - 1) {
				sizeIndex++;
			}
		}).bounds(plusX, rowY(0), btnW, 20).build());

		// Row 1: countdown seconds.
		addRenderableWidget(Button.builder(Component.literal("-"), b ->
				countdown = Math.max(MatchSettings.MIN_COUNTDOWN_SECONDS, countdown - STEP_COUNTDOWN)
		).bounds(minusX, rowY(1), btnW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b ->
				countdown = Math.min(MatchSettings.MAX_COUNTDOWN_SECONDS, countdown + STEP_COUNTDOWN)
		).bounds(plusX, rowY(1), btnW, 20).build());

		// Row 2: NPC tribute count.
		addRenderableWidget(Button.builder(Component.literal("-"), b ->
				tributes = Math.max(MatchSettings.MIN_TRIBUTE_COUNT, tributes - STEP_TRIBUTES)
		).bounds(minusX, rowY(2), btnW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b ->
				tributes = Math.min(MatchSettings.MAX_TRIBUTE_COUNT, tributes + STEP_TRIBUTES)
		).bounds(plusX, rowY(2), btnW, 20).build());

		// Row 3: loot chests around the Cornucopia.
		addRenderableWidget(Button.builder(Component.literal("-"), b ->
				chests = Math.max(MatchSettings.MIN_CHEST_COUNT, chests - STEP_CHESTS)
		).bounds(minusX, rowY(3), btnW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b ->
				chests = Math.min(MatchSettings.MAX_CHEST_COUNT, chests + STEP_CHESTS)
		).bounds(plusX, rowY(3), btnW, 20).build());

		// Row 4: random structures inside the arena.
		addRenderableWidget(Button.builder(Component.literal("-"), b -> structures = false)
				.bounds(minusX, rowY(4), btnW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> structures = true)
				.bounds(plusX, rowY(4), btnW, 20).build());

		// Row 5: play as a tribute or watch as a spectator (game maker).
		addRenderableWidget(Button.builder(Component.literal("-"), b -> spectator = false)
				.bounds(minusX, rowY(5), btnW, 20).build());
		addRenderableWidget(Button.builder(Component.literal("+"), b -> spectator = true)
				.bounds(plusX, rowY(5), btnW, 20).build());

		// Start and cancel buttons.
		int buttonY = panelTop() + 206;
		addRenderableWidget(Button.builder(Component.translatable("screen.hungergames.setup.start"), b -> startGames())
				.bounds(cx - 105, buttonY, 100, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("screen.hungergames.setup.cancel"), b -> this.onClose())
				.bounds(cx + 5, buttonY, 100, 20).build());
	}

	private void startGames() {
		lastRadius = ARENA_RADII[sizeIndex];
		lastCountdown = countdown;
		lastTributes = tributes;
		lastChests = chests;
		lastStructures = structures;
		lastSpectator = spectator;
		ClientPlayNetworking.send(new StartGamesC2SPayload(lastRadius, lastCountdown, lastTributes, lastChests,
				lastStructures, lastSpectator));
		this.onClose();
	}

	// --- drawing ------------------------------------------------------------------------

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		int cx = this.width / 2;
		int top = panelTop();

		graphics.fill(cx - 190, top - 8, cx + 190, top + PANEL_HEIGHT - 2, 0x90000000);
		graphics.renderItem(new ItemStack(ModItems.HUNGER_GAMES_HORN), cx - 8, top);
		graphics.drawCenteredString(this.font, this.title, cx, top + 20, 0xFFD700);

		int valueX = cx + 80;
		int labelX = cx - 180;
		int valueColor = 0x55FFFF;

		graphics.drawString(this.font, Component.translatable("screen.hungergames.setup.arena_size"),
				labelX, rowY(0) + 6, 0xFFFFFF, false);
		MatchSettings preview = new MatchSettings(ARENA_RADII[sizeIndex], countdown, tributes, chests, structures, spectator);
		String sizeText = ARENA_LABELS[sizeIndex] + " (" + preview.diameter() + " base / "
				+ preview.domeDiameter() + " wide dome)";
		graphics.drawCenteredString(this.font, sizeText, valueX, rowY(0) + 6, valueColor);

		graphics.drawString(this.font, Component.translatable("screen.hungergames.setup.countdown"),
				labelX, rowY(1) + 6, 0xFFFFFF, false);
		graphics.drawCenteredString(this.font, countdown + (countdown == 1 ? " second" : " seconds"),
				valueX, rowY(1) + 6, valueColor);

		graphics.drawString(this.font, Component.translatable("screen.hungergames.setup.tributes"),
				labelX, rowY(2) + 6, 0xFFFFFF, false);
		graphics.drawCenteredString(this.font, tributes + (tributes == 1 ? " NPC" : " NPCs"),
				valueX, rowY(2) + 6, valueColor);

		graphics.drawString(this.font, Component.translatable("screen.hungergames.setup.chests"),
				labelX, rowY(3) + 6, 0xFFFFFF, false);
		graphics.drawCenteredString(this.font, chests + (chests == 1 ? " chest" : " chests"),
				valueX, rowY(3) + 6, valueColor);

		graphics.drawString(this.font, Component.translatable("screen.hungergames.setup.structures"),
				labelX, rowY(4) + 6, 0xFFFFFF, false);
		graphics.drawCenteredString(this.font, Component.translatable(
						structures ? "screen.hungergames.setup.on" : "screen.hungergames.setup.off"),
				valueX, rowY(4) + 6, structures ? 0x55FF55 : 0xFF5555);

		graphics.drawString(this.font, Component.translatable("screen.hungergames.setup.mode"),
				labelX, rowY(5) + 6, 0xFFFFFF, false);
		graphics.drawCenteredString(this.font, Component.translatable(
						spectator ? "screen.hungergames.setup.mode_spectator" : "screen.hungergames.setup.mode_play"),
				valueX, rowY(5) + 6, spectator ? 0xFFD700 : valueColor);

		graphics.drawCenteredString(this.font, Component.translatable("screen.hungergames.setup.note1"),
				cx, top + 178, 0xAAAAAA);
		graphics.drawCenteredString(this.font, Component.translatable(
						spectator ? "screen.hungergames.setup.note2_spectator" : "screen.hungergames.setup.note2"),
				cx, top + 189, 0xAAAAAA);
	}
}
