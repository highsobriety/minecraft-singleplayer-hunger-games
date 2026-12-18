package dev.hungergames.game;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Short victory celebration for the winning player: a little jingle and fireworks above the
 * winner's head. The jingle waits a moment after the win so the death cannon from the last
 * tribute finishes first. Ticked every server tick from {@link HungerGamesManager#tickServer}.
 */
public final class VictoryCelebration {
	/** Ticks after the winning blow before the jingle starts. The death cannon plays first. */
	public static final int START_DELAY_TICKS = 35;
	/** Number of fireworks launched above the winner. */
	public static final int FIREWORK_COUNT = 12;
	/** Ticks between two firework launches (20 ticks = 1 second). */
	public static final int FIREWORK_INTERVAL_TICKS = 8;
	/** Melody note start times in ticks after the jingle begins. */
	private static final int[] NOTE_DELAYS = {0, 4, 8, 12, 16, 22, 28, 34};
	/** Pitch for each melody note (Minecraft note block pitch range: 0.5 to 2.0). */
	private static final float[] NOTE_PITCHES = {0.79F, 1.0F, 1.26F, 1.5F, 1.68F, 2.0F, 1.68F, 2.0F};
	/** Bright firework colors (RGB). */
	private static final int[] COLORS = {0xFF4D4D, 0xFFD93D, 0x6BFF6B, 0x4DE1FF, 0xB36BFF, 0xFF6BD5, 0xFFFFFF};
	private static final FireworkExplosion.Shape[] SHAPES = {
			FireworkExplosion.Shape.SMALL_BALL,
			FireworkExplosion.Shape.LARGE_BALL,
			FireworkExplosion.Shape.STAR,
			FireworkExplosion.Shape.BURST,
			FireworkExplosion.Shape.CREEPER
	};
	/** Ticks of the jingle and firework show after the start delay. */
	private static final int SHOW_TICKS = (FIREWORK_COUNT - 1) * FIREWORK_INTERVAL_TICKS + 40;

	@Nullable
	private static ServerLevel level;
	@Nullable
	private static UUID winnerId;
	private static double winnerX;
	private static double winnerY;
	private static double winnerZ;
	private static int ticks;
	private static int nextNote;
	private static int nextFirework;
	private static boolean active;

	private VictoryCelebration() {
	}

	/** Starts the celebration for the winning player. It begins after the start delay. */
	public static void start(ServerLevel serverLevel, ServerPlayer winner) {
		level = serverLevel;
		winnerId = winner.getUUID();
		winnerX = winner.getX();
		winnerY = winner.getY();
		winnerZ = winner.getZ();
		ticks = 0;
		nextNote = 0;
		nextFirework = 0;
		active = true;
	}

	/** Cancels a running celebration, for example when a new match starts or is stopped. */
	public static void stop() {
		active = false;
		level = null;
		winnerId = null;
	}

	public static boolean isActive() {
		return active;
	}

	public static int noteCount() {
		return NOTE_DELAYS.length;
	}

	public static int noteDelay(int index) {
		return NOTE_DELAYS[index];
	}

	public static float notePitch(int index) {
		return NOTE_PITCHES[index];
	}

	/** Called once at the end of every server tick, even when no match is active. */
	public static void tick(MinecraftServer server) {
		if (!active) {
			return;
		}
		ticks++;
		if (ticks <= START_DELAY_TICKS) {
			return;
		}
		ServerLevel world = level;
		if (world == null) {
			stop();
			return;
		}
		ServerPlayer winner = winnerId == null ? null : server.getPlayerList().getPlayer(winnerId);
		if (winner != null && winner.level() == world && winner.isAlive()) {
			winnerX = winner.getX();
			winnerY = winner.getY();
			winnerZ = winner.getZ();
		}
		int showTick = ticks - START_DELAY_TICKS - 1;
		if (showTick == 0) {
			// The familiar short challenge jingle, followed by a bright note melody.
			world.playSound(null, winnerX, winnerY + 1.0D, winnerZ,
					SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.RECORDS, 1.2F, 1.0F);
		}
		while (nextNote < NOTE_DELAYS.length && showTick >= NOTE_DELAYS[nextNote]) {
			SoundEvent note = (nextNote == 0 || nextNote == NOTE_DELAYS.length - 1)
					? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.NOTE_BLOCK_CHIME.value();
			world.playSound(null, winnerX, winnerY + 1.5D, winnerZ, note, SoundSource.RECORDS,
					1.3F, NOTE_PITCHES[nextNote]);
			nextNote++;
		}
		if (nextFirework < FIREWORK_COUNT && showTick >= nextFirework * FIREWORK_INTERVAL_TICKS) {
			launchFirework(world, world.getRandom());
			nextFirework++;
		}
		if (showTick > SHOW_TICKS) {
			stop();
		}
	}

	/** Launches one colorful firework from just above the winner's head. */
	private static void launchFirework(ServerLevel world, RandomSource random) {
		double angle = random.nextDouble() * Math.PI * 2.0D;
		double spread = random.nextDouble() * 0.9D;
		double x = winnerX + Math.cos(angle) * spread;
		double z = winnerZ + Math.sin(angle) * spread;
		double y = winnerY + 2.2D;
		FireworkRocketEntity rocket = new FireworkRocketEntity(world, x, y, z, createFirework(random));
		// A strong upward push lifts each rocket well above the winner before it bursts.
		rocket.setDeltaMovement(Math.cos(angle) * 0.05D, 0.75D + random.nextDouble() * 0.25D,
				Math.sin(angle) * 0.05D);
		world.addFreshEntity(rocket);
	}

	/** Builds a firework rocket item with one random colorful burst. */
	public static ItemStack createFirework(RandomSource random) {
		FireworkExplosion.Shape shape = SHAPES[random.nextInt(SHAPES.length)];
		int colorA = COLORS[random.nextInt(COLORS.length)];
		int colorB = COLORS[random.nextInt(COLORS.length)];
		int fade = COLORS[random.nextInt(COLORS.length)];
		FireworkExplosion explosion = new FireworkExplosion(
				shape,
				IntList.of(colorA, colorB),
				IntList.of(fade),
				random.nextBoolean(),
				true);
		Fireworks fireworks = new Fireworks(1, List.of(explosion));
		ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
		stack.set(DataComponents.FIREWORKS, fireworks);
		return stack;
	}
}
