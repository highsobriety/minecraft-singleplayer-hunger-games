package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Shared geometry for the arena. The builder and the game manager both use these helpers,
 * so platforms and spawned entities always line up.
 *
 * <p>Platform 0 is the player's platform, placed east of the Cornucopia. The other platforms
 * are for the NPC tributes, evenly spaced around the ring. The ring radius comes from the
 * {@link MatchSettings} chosen in the setup screen.</p>
 */
public final class ArenaLayout {
	private ArenaLayout() {
	}

	public static double platformAngle(MatchSettings settings, int platformIndex) {
		return Math.PI * 2.0 * platformIndex / settings.platformCount();
	}

	/** Center block of a platform (the top layer of the 3x3 platform). */
	public static BlockPos platformColumn(MatchSettings settings, BlockPos floorCenter, int platformIndex) {
		double angle = platformAngle(settings, platformIndex);
		double ringRadius = settings.platformRingRadius();
		int dx = (int) Math.round(Math.cos(angle) * ringRadius);
		int dz = (int) Math.round(Math.sin(angle) * ringRadius);
		return floorCenter.offset(dx, GamesConfig.PLATFORM_HEIGHT, dz);
	}

	/** Exact position where a tribute stands on a platform. */
	public static Vec3 platformStandPos(MatchSettings settings, BlockPos floorCenter, int platformIndex) {
		BlockPos column = platformColumn(settings, floorCenter, platformIndex);
		return new Vec3(column.getX() + 0.5, column.getY() + 1.0, column.getZ() + 0.5);
	}

	/** Yaw that makes an entity on {@code platformIndex} face the Cornucopia at the center. */
	public static float platformYawTowardCenter(MatchSettings settings, int platformIndex) {
		double angle = platformAngle(settings, platformIndex);
		// Look direction from the platform to the center is (-cos, -sin) in (x, z).
		double yawRadians = Math.atan2(Math.cos(angle), -Math.sin(angle));
		return Mth.wrapDegrees((float) Math.toDegrees(yawRadians));
	}
}
