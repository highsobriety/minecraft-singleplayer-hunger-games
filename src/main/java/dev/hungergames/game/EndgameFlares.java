package dev.hungergames.game;

import dev.hungergames.config.GamesConfig;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

import java.util.List;

/**
 * Red locator flares for the late game. While 5 to 8 NPC tributes remain, every tribute
 * launches a red firework straight into the sky so the others can find each other.
 */
public final class EndgameFlares {
	private EndgameFlares() {
	}

	/** True when the number of living NPC tributes is in the flare range (5 to 8). */
	public static boolean shouldLaunch(int aliveTributes) {
		return aliveTributes >= GamesConfig.FLARE_MIN_TRIBUTES && aliveTributes <= GamesConfig.FLARE_MAX_TRIBUTES;
	}

	/** Returns the game time for the next flare volley after one launched at {@code now}. */
	public static long nextFlareTick(long now) {
		return now + GamesConfig.FLARE_INTERVAL_TICKS;
	}

	/** True when a flare volley is due: never launched yet, or the interval has passed. */
	public static boolean isFlareDue(long now, long nextFlareTick) {
		return nextFlareTick <= 0L || now >= nextFlareTick;
	}

	/** Builds one red flare firework: long flight, large red burst, a trail and no sparkle. */
	public static ItemStack createRedFlare() {
		FireworkExplosion explosion = new FireworkExplosion(
				FireworkExplosion.Shape.LARGE_BALL,
				IntList.of(GamesConfig.FLARE_COLOR),
				IntList.of(GamesConfig.FLARE_COLOR),
				true,
				false);
		Fireworks fireworks = new Fireworks(GamesConfig.FLARE_FLIGHT_DURATION, List.of(explosion));
		ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
		stack.set(DataComponents.FIREWORKS, fireworks);
		return stack;
	}

	/** Launches one red flare from above the entity, up into the sky. */
	public static FireworkRocketEntity launchFrom(ServerLevel level, Entity source) {
		return launch(level, source.getX(), source.getY() + 0.5D, source.getZ());
	}

	/** Launches one red flare from the given position, up into the sky. */
	public static FireworkRocketEntity launch(ServerLevel level, double x, double y, double z) {
		FireworkRocketEntity rocket = new FireworkRocketEntity(level, x, y, z, createRedFlare());
		rocket.setDeltaMovement(0.0D, 1.0D, 0.0D);
		level.addFreshEntity(rocket);
		return rocket;
	}
}
