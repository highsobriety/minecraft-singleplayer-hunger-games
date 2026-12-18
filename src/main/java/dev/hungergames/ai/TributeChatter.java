package dev.hungergames.ai;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-character chat lines from tributes. Messages appear in normal chat as
 * {@code <Name> text}. A per-tribute cooldown and a chance roll keep the chat from filling up.
 */
public final class TributeChatter {
	private static final Map<UUID, Long> LAST_SPOKE = new ConcurrentHashMap<>();

	private static final String[] TAUNTS = {
			"Stay back!",
			"I won't lose this.",
			"The Cornucopia is mine!",
			"Who's next?",
			"Keep your distance.",
			"I have a bad feeling about this."
	};
	private static final String[] HURTS = {
			"Ow! That hurt!",
			"I'm hit!",
			"Not today!",
			"You'll pay for that!"
	};
	private static final String[] RETREATS = {
			"I need to patch up.",
			"Hold on, I need to heal.",
			"Back off while I catch my breath."
	};
	private static final String[] DUEL_BREAK_LINES = {
			"Back off! I need to patch up.",
			"Hold! Let's catch our breath.",
			"You're hurt. I'm hurt. Let's step back.",
			"Not yet. Let's both back off."
	};
	private static final String[] BLOODTHIRSTY_LINES = {
			"Blood! I'm going for the kill!",
			"No more running. You're done!",
			"I can smell blood. You're finished!",
			"Enough games. I'm ending this!"
	};
	private static final String[] FLEE_LINES = {
			"I'm out of here!",
			"This isn't a fair fight!",
			"I'm getting out of here!",
			"Not today! I'm gone."
	};
	private static final String[] CHASE_LINES = {
			"Get back here!",
			"You can't run from me!",
			"Come back and fight!"
	};
	private static final String[] CHASE_GIVE_UP_LINES = {
			"Forget it, you're not worth the chase.",
			"I lost them.",
			"I'm too tired to keep running.",
			"They got away."
	};
	private static final String[] ALLY_LINES = {
			"%s, let's team up for now.",
			"Watch my back, %s. Just for now.",
			"Truce, %s? Only for a bit."
	};
	private static final String[] ALLY_END_LINES = {
			"Our truce is over.",
			"I work alone again.",
			"That alliance was... temporary."
	};
	private static final String[] DEATHS = {
			"It's been an honor...",
			"No... not like this.",
			"Remember my name!",
			"So this is how it ends...",
			"I don't want to go..."
	};
	private static final String[] LOOT_SEARCH_LINES = {
			"I need a weapon.",
			"There has to be something left.",
			"I'm not fighting empty-handed."
	};
	private static final String[] WEAPON_LINES = {
			"A %s! Now we're talking.",
			"Found a %s!",
			"This %s will do."
	};
	private static final String[] FIGHT_LINES = {
			"Let's finish this.",
			"Come on then!",
			"Time to fight!"
	};
	private static final String[] TERRITORY_LINES = {
			"This area is mine!",
			"No one enters here!",
			"I'm holding this ground.",
			"This spot belongs to me now."
	};
	private static final String[] CORNUCOPIA_TERRITORY_LINES = {
			"The Cornucopia is mine now!",
			"I control the Cornucopia!",
			"No one takes the Cornucopia from me!",
			"This horn and everything in it is mine."
	};
	private static final String[] PATROL_LINES = {
			"I'll find you.",
			"Where is everyone?",
			"I know you're out there.",
			"Time to search the arena."
	};
	private static final String[] EXPLORE_LINES = {
			"Let's see what is out there.",
			"I'll check the woods.",
			"Time to move.",
			"I need to keep moving."
	};
	private static final String[] OUTSKIRT_LINES = {
			"I'll lay low out there for a while.",
			"Time to head into the wild.",
			"Let them come to me.",
			"I'll wait out in the trees."
	};

	private TributeChatter() {
	}

	public static void taunt(TributeEntity tribute) {
		say(tribute, pick(tribute, TAUNTS), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void fightLine(TributeEntity tribute) {
		say(tribute, pick(tribute, FIGHT_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void hurt(TributeEntity tribute) {
		say(tribute, pick(tribute, HURTS), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void retreat(TributeEntity tribute) {
		say(tribute, pick(tribute, RETREATS), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void duelBreak(TributeEntity tribute) {
		say(tribute, pick(tribute, DUEL_BREAK_LINES), true, 1.0D);
	}

	public static void bloodthirsty(TributeEntity tribute) {
		say(tribute, pick(tribute, BLOODTHIRSTY_LINES), true, 1.0D);
	}

	public static void flee(TributeEntity tribute) {
		say(tribute, pick(tribute, FLEE_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void chase(TributeEntity tribute) {
		say(tribute, pick(tribute, CHASE_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void chaseGiveUp(TributeEntity tribute) {
		say(tribute, pick(tribute, CHASE_GIVE_UP_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void territory(TributeEntity tribute, boolean cornucopia) {
		say(tribute, pick(tribute, cornucopia ? CORNUCOPIA_TERRITORY_LINES : TERRITORY_LINES), true, 1.0D);
	}

	public static void patrol(TributeEntity tribute) {
		say(tribute, pick(tribute, PATROL_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void explore(TributeEntity tribute) {
		say(tribute, pick(tribute, EXPLORE_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void outskirts(TributeEntity tribute) {
		say(tribute, pick(tribute, OUTSKIRT_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void lootSearch(TributeEntity tribute) {
		say(tribute, pick(tribute, LOOT_SEARCH_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void foundWeapon(TributeEntity tribute, ItemStack stack) {
		String line = String.format(pick(tribute, WEAPON_LINES), stack.getHoverName().getString());
		say(tribute, line, false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void alliance(TributeEntity tribute, TributeEntity ally) {
		String line = String.format(pick(tribute, ALLY_LINES), ally.getDisplayName().getString());
		say(tribute, line, true, 1.0D);
	}

	public static void allianceEnd(TributeEntity tribute) {
		say(tribute, pick(tribute, ALLY_END_LINES), false, GamesConfig.CHAT_LINE_CHANCE);
	}

	public static void death(TributeEntity tribute) {
		say(tribute, pick(tribute, DEATHS), true, GamesConfig.CHAT_DEATH_CHANCE);
	}

	/** Clears the chat cooldown table between matches. */
	public static void reset() {
		LAST_SPOKE.clear();
	}

	private static String pick(TributeEntity tribute, String[] lines) {
		return lines[tribute.getRandom().nextInt(lines.length)];
	}

	private static boolean say(TributeEntity tribute, String text, boolean bypassCooldown, double chance) {
		if (!GamesConfig.CHAT_ENABLED || tribute == null || tribute.level().isClientSide()) {
			return false;
		}
		MinecraftServer server = tribute.getServer();
		if (server == null) {
			return false;
		}
		long now = tribute.level().getGameTime();
		Long last = LAST_SPOKE.get(tribute.getUUID());
		if (!bypassCooldown && last != null && now - last < GamesConfig.CHAT_COOLDOWN_TICKS) {
			return false;
		}
		if (chance < 1.0D && tribute.getRandom().nextDouble() > chance) {
			return false;
		}
		LAST_SPOKE.put(tribute.getUUID(), now);
		MutableComponent message = Component.literal("<").withStyle(ChatFormatting.GRAY)
				.append(tribute.getDisplayName().copy())
				.append(Component.literal("> ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal(text).withStyle(ChatFormatting.WHITE));
		server.getPlayerList().broadcastSystemMessage(message, false);
		return true;
	}
}
