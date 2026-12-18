package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.HungerGamesManager;
import dev.hungergames.game.MatchSettings;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Semi-transparent glass dome around the whole play area: the flat base, the natural ring
 * around it, and an underground wall and floor so nobody can dig out during a match.
 *
 * <p>The dome is a closed capsule. Above the arena floor it is a hemisphere (or a lower
 * ellipsoid when the world build height is close). Below the floor it continues straight
 * down as a cylinder and closes with a flat disk. While a match is active, a player cannot
 * break the dome blocks unless they are in creative mode. Tributes never break blocks.
 * After the match ends the dome works like obsidian: a survival player needs a diamond or
 * netherite pickaxe to break it and leave.</p>
 */
public final class ArenaDome {
	/** Main dome block: light blue stained glass. */
	public static final BlockState SHELL_STATE = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
	/** Band block every few levels: cyan stained glass. */
	public static final BlockState BAND_STATE = Blocks.CYAN_STAINED_GLASS.defaultBlockState();

	/** Saved geometry of the dome so protection survives a world reload. */
	public record Bounds(BlockPos center, double radius, double height, int depth) {
	}

	private ArenaDome() {
	}

	/** True if the dome block is a glass block placed by this mod. */
	public static boolean isDomeBlock(BlockState state) {
		return state.is(Blocks.LIGHT_BLUE_STAINED_GLASS) || state.is(Blocks.CYAN_STAINED_GLASS);
	}

	/** Height of the dome above the floor: the radius, limited by the world build height. */
	public static double domeHeight(ServerLevel level, int floorY, double radius) {
		double room = (level.getMaxBuildHeight() - 1) - floorY;
		return Math.min(radius, Math.max(8.0D, room));
	}

	/** How many blocks the dome continues below the floor: the configured depth, limited by world bottom. */
	public static int domeDepth(ServerLevel level, int floorY) {
		return Math.min(GamesConfig.DOME_UNDERGROUND_DEPTH, Math.max(4, floorY - level.getMinBuildHeight() - 1));
	}

	/** True if a point is inside the closed dome volume. */
	public static boolean isInside(int dx, int dy, int dz, double radius, double height, int depth) {
		double r2 = (double) dx * dx + (double) dz * dz;
		if (dy >= 0) {
			if (height <= 0.0D) {
				return false;
			}
			double normalized = r2 / (radius * radius) + ((double) dy * dy) / (height * height);
			return normalized <= 1.0D;
		}
		return dy >= -depth && r2 <= radius * radius;
	}

	/**
	 * True if this cell is on the one-block-thick dome shell: it is inside the dome volume
	 * and at least one of its six neighbors is outside.
	 */
	public static boolean isShellCell(int dx, int dy, int dz, double radius, double height, int depth) {
		if (!isInside(dx, dy, dz, radius, height, depth)) {
			return false;
		}
		return !isInside(dx + 1, dy, dz, radius, height, depth)
				|| !isInside(dx - 1, dy, dz, radius, height, depth)
				|| !isInside(dx, dy + 1, dz, radius, height, depth)
				|| !isInside(dx, dy - 1, dz, radius, height, depth)
				|| !isInside(dx, dy, dz + 1, radius, height, depth)
				|| !isInside(dx, dy, dz - 1, radius, height, depth);
	}

	/** Receives every shell cell (relative to the dome center) once. */
	@FunctionalInterface
	interface ShellCellVisitor {
		void visit(int dx, int dy, int dz);
	}

	/**
	 * Visits all cells on the one-block-thick dome shell. Only columns inside the dome are
	 * checked, and each column only visits its top cap, its exposed side cells and its floor,
	 * so the work grows with the shell area, not with the whole dome volume.
	 */
	static void visitShellCells(double radius, double height, int depth, ShellCellVisitor visitor) {
		if (radius <= 0.0D || height <= 0.0D) {
			return;
		}
		double radiusSq = radius * radius;
		int shellRadius = (int) Math.ceil(radius);
		int size = shellRadius * 2 + 1;
		int[] topByColumn = new int[size * size];
		java.util.Arrays.fill(topByColumn, -1);
		for (int dx = -shellRadius; dx <= shellRadius; dx++) {
			for (int dz = -shellRadius; dz <= shellRadius; dz++) {
				double r2 = (double) dx * dx + (double) dz * dz;
				if (r2 > radiusSq) {
					continue;
				}
				double rawTop = height * Math.sqrt(Math.max(0.0D, 1.0D - r2 / radiusSq));
				int top = (int) Math.floor(rawTop);
				while (top > 0 && !isInside(dx, top, dz, radius, height, depth)) {
					top--;
				}
				while (isInside(dx, top + 1, dz, radius, height, depth)) {
					top++;
				}
				topByColumn[(dx + shellRadius) * size + (dz + shellRadius)] = top;
			}
		}
		for (int dx = -shellRadius; dx <= shellRadius; dx++) {
			for (int dz = -shellRadius; dz <= shellRadius; dz++) {
				int top = topByColumn[(dx + shellRadius) * size + (dz + shellRadius)];
				if (top < 0) {
					continue;
				}
				int left = columnTop(topByColumn, size, shellRadius, dx - 1, dz);
				int right = columnTop(topByColumn, size, shellRadius, dx + 1, dz);
				int front = columnTop(topByColumn, size, shellRadius, dx, dz - 1);
				int back = columnTop(topByColumn, size, shellRadius, dx, dz + 1);
				int lowestNeighbor = Math.min(Math.min(left, right), Math.min(front, back));
				// Above the floor: the top cap (dy = top) and side cells where a horizontal neighbor is outside.
				int firstShellDy = Math.min(top, Math.max(0, lowestNeighbor + 1));
				for (int dy = firstShellDy; dy <= top; dy++) {
					visitor.visit(dx, dy, dz);
				}
				// With no underground depth the floor cell has no neighbor below, so dy = 0 is shell too.
				if (depth == 0 && firstShellDy > 0) {
					visitor.visit(dx, 0, dz);
				}
				// Below the floor: the whole underground wall on the rim, otherwise just the bottom disk.
				boolean rim = left < 0 || right < 0 || front < 0 || back < 0;
				if (rim) {
					for (int dy = -depth; dy <= -1; dy++) {
						visitor.visit(dx, dy, dz);
					}
				} else if (depth > 0) {
					visitor.visit(dx, -depth, dz);
				}
			}
		}
	}

	private static int columnTop(int[] topByColumn, int size, int shellRadius, int dx, int dz) {
		int x = dx + shellRadius;
		int z = dz + shellRadius;
		if (x < 0 || x >= size || z < 0 || z >= size) {
			return -1;
		}
		return topByColumn[x * size + z];
	}

	/** Builds the dome shell around the arena and saves its bounds for block protection. */
	public static void build(ServerLevel level, BlockPos floorCenter, MatchSettings settings) {
		int floorY = floorCenter.getY();
		double radius = settings.domeRadius();
		double height = domeHeight(level, floorY, radius);
		int depth = domeDepth(level, floorY);
		int minY = level.getMinBuildHeight();
		int maxY = level.getMaxBuildHeight();
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		visitShellCells(radius, height, depth, (dx, dy, dz) -> {
			int y = floorY + dy;
			if (y <= minY || y >= maxY) {
				return;
			}
			cursor.set(floorCenter.getX() + dx, y, floorCenter.getZ() + dz);
			boolean band = GamesConfig.DOME_BAND_INTERVAL > 0
					&& Math.floorMod(y - floorY, GamesConfig.DOME_BAND_INTERVAL) == 0;
			level.setBlock(cursor, band ? BAND_STATE : SHELL_STATE, ArenaBuilder.ARENA_BLOCK_FLAGS);
		});
		// Keep the bounds consistent with the vertical clamping used above.
		ArenaDomeData.get(dataLevel(level)).setBounds(new Bounds(floorCenter.immutable(), radius, height, depth));
	}

	private static ServerLevel dataLevel(ServerLevel level) {
		MinecraftServer server = level.getServer();
		return server == null ? level : server.overworld();
	}

	/**
	 * Registers the dome block break protection. Call once during mod init.
	 * Creative players can always break dome blocks. During a match no one else can break them.
	 * After the match the dome is like obsidian: a diamond or netherite pickaxe is needed.
	 */
	public static void registerProtection() {
		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (player.isCreative() || !isDomeShellBlock(level, pos, state)) {
				return true;
			}
			if (isMatchActive(level)) {
				return false;
			}
			return canBreakDomeWith(player.getMainHandItem());
		});
	}

	/** Tools that can break the dome after a match, like obsidian needs a diamond pickaxe. */
	public static boolean canBreakDomeWith(ItemStack tool) {
		if (tool == null || tool.isEmpty()) {
			return false;
		}
		return tool.is(Items.DIAMOND_PICKAXE) || tool.is(Items.NETHERITE_PICKAXE);
	}

	private static boolean isMatchActive(Level level) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return false;
		}
		MinecraftServer server = serverLevel.getServer();
		return server != null && HungerGamesManager.hasActiveGame(server);
	}

	/** True when {@code pos} is a glass block on the saved dome shell of the last built arena. */
	public static boolean isDomeShellBlock(Level level, BlockPos pos, BlockState state) {
		if (!GamesConfig.DOME_PROTECTION_ENABLED || !isDomeBlock(state) || !(level instanceof ServerLevel serverLevel)) {
			return false;
		}
		MinecraftServer server = serverLevel.getServer();
		ServerLevel overworld = server == null ? serverLevel : server.overworld();
		Bounds bounds = ArenaDomeData.get(overworld).getBounds();
		if (bounds == null) {
			return false;
		}
		BlockPos center = bounds.center();
		return isShellCell(pos.getX() - center.getX(), pos.getY() - center.getY(), pos.getZ() - center.getZ(),
				bounds.radius(), bounds.height(), bounds.depth());
	}

	/**
	 * True while a match is active and {@code pos} is part of that match's dome shell.
	 * Kept for compatibility with older callers.
	 */
	public static boolean isProtectedBlock(Level level, BlockPos pos, BlockState state) {
		return isMatchActive(level) && isDomeShellBlock(level, pos, state);
	}
}
