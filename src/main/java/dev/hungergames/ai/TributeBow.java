package dev.hungergames.ai;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A real bow draw for NPC tributes.
 *
 * <p>While a tribute draws, it uses its bow the same way a player does
 * ({@link LivingEntity#startUsingItem(InteractionHand)}). This state is synced to clients, so
 * the vanilla bow aim pose plays, both arms point at the target, and the bow stays drawn. After
 * {@link GamesConfig#BOW_DRAW_TICKS} ticks of aiming, the tribute stops using the bow and fires
 * its arrow. If the target is lost, the draw is cancelled.</p>
 */
public final class TributeBow {
	public enum Status {
		/** This tribute is not drawing a bow. */
		NONE,
		/** The bow is still being drawn and aimed. */
		DRAWING,
		/** The draw finished and an arrow was fired. */
		FIRED,
		/** The draw was cancelled before firing. */
		CANCELED
	}

	private static final class Draw {
		private final UUID targetId;
		private int ticks;
		private long lastUpdateTick;

		private Draw(UUID targetId, long now) {
			this.targetId = targetId;
			this.lastUpdateTick = now;
		}
	}

	private static final Map<UUID, Draw> DRAWS = new ConcurrentHashMap<>();

	private TributeBow() {
	}

	/** Starts a new bow draw at {@code target}. Returns false if the tribute cannot draw now. */
	public static boolean start(TributeEntity tribute, LivingEntity target) {
		if (tribute == null || target == null || tribute.level().isClientSide()) {
			return false;
		}
		if (!tribute.isAlive() || !tribute.getTributeState().isActive()) {
			return false;
		}
		if (DRAWS.containsKey(tribute.getUUID())) {
			return false;
		}
		if (!(tribute.getMainHandItem().getItem() instanceof BowItem) || tribute.countArrows() <= 0) {
			return false;
		}
		if (!TributeActions.isHostileTarget(tribute, target)) {
			return false;
		}
		if (!tribute.getSensing().hasLineOfSight(target)) {
			return false;
		}
		if (tribute.distanceToSqr(target) > GamesConfig.BOW_MAX_RANGE * GamesConfig.BOW_MAX_RANGE) {
			return false;
		}
		tribute.startUsingItem(InteractionHand.MAIN_HAND);
		DRAWS.put(tribute.getUUID(), new Draw(target.getUUID(), tribute.level().getGameTime()));
		return true;
	}

	/**
	 * Advances the active draw by one tick. Call every tick while the tribute is aiming at
	 * {@code target}. Fires the arrow when the draw is complete.
	 */
	public static Status tick(TributeEntity tribute, LivingEntity target, double dist) {
		if (tribute == null || tribute.level().isClientSide()) {
			return Status.NONE;
		}
		UUID id = tribute.getUUID();
		Draw draw = DRAWS.isEmpty() ? null : DRAWS.get(id);
		if (draw == null) {
			return Status.NONE;
		}
		if (!canKeepDrawing(tribute, target, draw, dist)) {
			cancel(tribute);
			return Status.CANCELED;
		}
		if (draw.ticks + 1 >= GamesConfig.BOW_DRAW_TICKS) {
			DRAWS.remove(id);
			tribute.stopUsingItem();
			return TributeActions.shootArrow(tribute, target) ? Status.FIRED : Status.CANCELED;
		}
		draw.ticks++;
		draw.lastUpdateTick = tribute.level().getGameTime();
		return Status.DRAWING;
	}

	/**
	 * Cancels a draw that the brain stopped updating, for example when the tribute starts healing
	 * or running away, or when the bow is no longer in its hand.
	 */
	public static void cancelIfStale(TributeEntity tribute) {
		if (tribute == null || DRAWS.isEmpty() || tribute.level().isClientSide()) {
			return;
		}
		Draw draw = DRAWS.get(tribute.getUUID());
		if (draw == null) {
			return;
		}
		boolean stale = tribute.level().getGameTime() - draw.lastUpdateTick > 1;
		if (stale || !tribute.isAlive() || !tribute.getTributeState().isActive()
				|| !(tribute.getMainHandItem().getItem() instanceof BowItem)
				|| !tribute.isUsingItem()) {
			cancel(tribute);
		}
	}

	private static boolean canKeepDrawing(TributeEntity tribute, LivingEntity target, Draw draw, double dist) {
		if (!tribute.isAlive() || !tribute.getTributeState().isActive()) {
			return false;
		}
		if (!tribute.isUsingItem() || !(tribute.getMainHandItem().getItem() instanceof BowItem)
				|| tribute.countArrows() <= 0) {
			return false;
		}
		if (target == null || !target.getUUID().equals(draw.targetId)
				|| !TributeActions.isHostileTarget(tribute, target)) {
			return false;
		}
		if (dist > GamesConfig.BOW_MAX_RANGE || !tribute.getSensing().hasLineOfSight(target)) {
			return false;
		}
		return true;
	}

	/** Stops the draw and puts the arms back to normal. */
	public static void cancel(TributeEntity tribute) {
		if (tribute == null) {
			return;
		}
		if (!DRAWS.isEmpty()) {
			DRAWS.remove(tribute.getUUID());
		}
		if (!tribute.level().isClientSide() && tribute.isUsingItem()
				&& tribute.getUseItem().getItem() instanceof BowItem) {
			tribute.stopUsingItem();
		}
	}

	public static boolean isDrawing(TributeEntity tribute) {
		return tribute != null && !DRAWS.isEmpty() && DRAWS.containsKey(tribute.getUUID());
	}

	/** Forgets all active draws. Use when the server changes world or in tests. */
	public static void clear() {
		DRAWS.clear();
	}
}
