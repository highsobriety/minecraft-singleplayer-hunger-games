package dev.hungergames.game;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Commands for testing and recovery:
 * <ul>
 	 *   <li>{@code /hungergames start} - starts a match at your feet with the default settings</li>
 *   <li>{@code /hungergames stop} - ends the running match and removes surviving tributes</li>
 * </ul>
 */
public final class HungerGamesCommand {
	private HungerGamesCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("hungergames")
				.then(Commands.literal("start")
						.executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							boolean started = HungerGamesManager.startGame(context.getSource().getLevel(), player,
									HungerGamesManager.findFloorCenter(context.getSource().getLevel(), player), MatchSettings.defaults());
							return started ? 1 : 0;
						}))
				.then(Commands.literal("stop")
						.executes(context -> {
							boolean stopped = HungerGamesManager.stopGame(context.getSource().getServer());
							if (!stopped) {
								context.getSource().sendFailure(Component.literal("No Hunger Games are running."));
								return 0;
							}
							context.getSource().sendSuccess(() -> Component.literal("Hunger Games stopped."), true);
							return 1;
						})));
	}
}
