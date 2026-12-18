package dev.hungergames;

import dev.hungergames.arena.ArenaDome;
import dev.hungergames.entity.ModEntities;
import dev.hungergames.game.HungerGamesCommand;
import dev.hungergames.game.HungerGamesManager;
import dev.hungergames.game.TributeFeedback;
import dev.hungergames.item.ModItems;
import dev.hungergames.net.ModNetworking;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.world.item.CreativeModeTabs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HungerGamesMod implements ModInitializer {
	public static final String MOD_ID = "hungergames";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	/** Set by the client initializer. Opens the setup screen when the Horn is used. */
	public static Runnable openSetupScreen = () -> {
	};

	@Override
	public void onInitialize() {
		ModItems.register();
		ModEntities.register();
		ModNetworking.register();
		HungerGamesManager.registerHooks();
		TributeFeedback.register();
		ArenaDome.registerProtection();

		// Creative tab entries: the Horn and the custom weapons appear in the Combat tab.
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT)
				.register(entries -> ModItems.ALL.forEach(entries::accept));

		// Drive the active match forward once per server tick.
		ServerTickEvents.END_SERVER_TICK.register(HungerGamesManager::tickServer);

		// /hungergames start and /hungergames stop
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				HungerGamesCommand.register(dispatcher));
	}
}
