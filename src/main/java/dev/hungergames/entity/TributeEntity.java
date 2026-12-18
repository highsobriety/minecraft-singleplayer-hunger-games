package dev.hungergames.entity;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.ai.TributeBow;
import dev.hungergames.ai.TributeBrain;
import dev.hungergames.ai.TributeBrains;
import dev.hungergames.ai.TributeChests;
import dev.hungergames.ai.TributeContext;
import dev.hungergames.ai.TributeDuels;
import dev.hungergames.ai.TributeHooks;
import dev.hungergames.ai.TributeState;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.config.WeaponConfig;
import dev.hungergames.game.HungerGamesManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * A player-like tribute NPC with a humanoid model, a visible name tag and simple equipment.
 *
 * <p>The entity itself only handles lifecycle, state, health, inventory, equipment and saves.
 * All decisions live in its {@link TributeBrain} (see the {@code ai} package).</p>
 *
 * <p>Lifecycle summary:</p>
 * <ol>
 *   <li>Manager spawns the tribute on its platform and calls {@link #initializeTribute}.</li>
 *   <li>During COUNTDOWN the entity is frozen and invulnerable on its platform.</li>
 *   <li>At zero the manager calls {@link #beginHunting()}; the brain loots, then fights.</li>
 *   <li>On death, carried items drop, the state becomes DEAD and hooks fire.</li>
 * </ol>
 */
public class TributeEntity extends PathfinderMob {
	private static final TributeState[] STATES = TributeState.values();
	private static final EntityDataAccessor<Byte> DATA_STATE = SynchedEntityData.defineId(TributeEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> DATA_SKIN_INDEX = SynchedEntityData.defineId(TributeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_THROW_ANIM_AGE = SynchedEntityData.defineId(TributeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_MELEE_ANIM_AGE = SynchedEntityData.defineId(TributeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_MELEE_ANIM_KIND = SynchedEntityData.defineId(TributeEntity.class, EntityDataSerializers.INT);

	private final TributeBrain brain = TributeBrains.createConfigured();
	/** Items the tribute is not wearing or holding (arrows, food, potions, spare bow/melee weapon). */
	private final List<ItemStack> pack = new ArrayList<>();
	/** Cached read-only view of {@link #pack}, so callers do not allocate a wrapper each time. */
	private final List<ItemStack> packView = Collections.unmodifiableList(pack);

	private Vec3 homePos = Vec3.ZERO;
	private float homeYaw;
	private boolean hasHome;
	/** Chosen lake route: -2 = not chosen, -1 = swim straight to the island, >= 0 = spoke index. */
	private int lakeSpokeRoute = -2;
	/** True while the swim assist is steering the tribute, in lake or natural water. */
	private boolean lakeSwimActive;
	@Nullable
	private Vec3 lakeSwimTarget;
	/** True once the current swim assist has entered water, so reaching land ends it. */
	private boolean swimTouchedWater;
	/** True when the swim target itself is in water, not on a shore or platform. */
	private boolean swimTargetInWater;
	/** True while the smart brain is in a killing rush and will not back off. */
	private boolean bloodthirsty;
	/** Shared match snapshot from the last server tick, used for fast late-game counts. */
	@Nullable
	private TributeContext currentContext;
	// Movement watchdog: catches failed paths and tributes that look like they sprint in place.
	private double lastWatchdogX;
	private double lastWatchdogZ;
	private boolean watchdogStarted;
	private int moveStuckTicks;
	private int moveRecoveryCount;
	private int cleanMoveTicks;
	private int lastPathFailureTick = -GamesConfig.MOVE_STUCK_TICKS;
	private boolean movementStuckFlag;
	private boolean sprintBlocked;

	public TributeEntity(EntityType<? extends TributeEntity> entityType, Level level) {
		super(entityType, level);
		this.setPersistenceRequired();
		this.setCustomNameVisible(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, GamesConfig.TRIBUTE_MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, GamesConfig.TRIBUTE_MOVEMENT_SPEED)
				.add(Attributes.ATTACK_DAMAGE, GamesConfig.TRIBUTE_BASE_ATTACK_DAMAGE)
				.add(Attributes.FOLLOW_RANGE, GamesConfig.TRIBUTE_FOLLOW_RANGE)
				.add(Attributes.ARMOR, 0.0D)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.0D);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_STATE, (byte) TributeState.SPAWNED.ordinal());
		builder.define(DATA_SKIN_INDEX, 0);
		builder.define(DATA_THROW_ANIM_AGE, -1);
		builder.define(DATA_MELEE_ANIM_AGE, -1);
		builder.define(DATA_MELEE_ANIM_KIND, 0);
	}

	// ======================================================================================
	// Spawning and match setup
	// ======================================================================================

	/**
	 * Configures this tribute after spawning.
	 *
	 * @param skinIndex 0..22 selects the skin texture, name and color from the config
	 * @param home      exact stand position on the starting platform
	 * @param homeYaw   yaw facing the Cornucopia
	 */
	public void initializeTribute(int skinIndex, Vec3 home, float homeYaw) {
		initializeTribute(skinIndex, false, home, homeYaw);
	}

	/**
	 * Configures this tribute after spawning with a name preset.
	 *
	 * @param skinIndex        0..22 selects the skin texture and name color
	 * @param hungerGamesNames true to use the 74th Hunger Games names, false for the default names
	 * @param home             exact stand position on the starting platform
	 * @param homeYaw          yaw facing the Cornucopia
	 */
	public void initializeTribute(int skinIndex, boolean hungerGamesNames, Vec3 home, float homeYaw) {
		this.entityData.set(DATA_SKIN_INDEX, skinIndex);
		int nameIndex = Math.max(0, skinIndex - 1);
		Component name = Component.literal(GamesConfig.nameForTribute(nameIndex, hungerGamesNames))
				.withStyle(GamesConfig.colorForTribute(nameIndex));
		this.setCustomName(name);
		this.setCustomNameVisible(true);
		this.setHome(home, homeYaw);
		this.setHealth(this.getMaxHealth());
		this.setPersistenceRequired();
		this.setTributeState(TributeState.COUNTDOWN);
	}

	private void setHome(Vec3 home, float yaw) {
		this.homePos = home;
		this.homeYaw = yaw;
		this.hasHome = true;
	}

	/** Called by the manager when the countdown reaches zero. */
	public void beginHunting() {
		if (getTributeState() == TributeState.COUNTDOWN) {
			setTributeState(TributeState.LOOTING);
		}
	}

	// ======================================================================================
	// State machine
	// ======================================================================================

	public TributeState getTributeState() {
		int ordinal = this.entityData.get(DATA_STATE) & 0xFF;
		return STATES[Math.min(ordinal, STATES.length - 1)];
	}

	/**
	 * Moves to the next state if the state machine allows it.
	 * Invalid transitions are logged and ignored, so a dead tribute can never revive.
	 */
	public void setTributeState(TributeState next) {
		TributeState current = getTributeState();
		if (current == next) {
			return;
		}
		if (!current.canTransitionTo(next)) {
			HungerGamesMod.LOGGER.warn("Tribute {} tried invalid state transition {} -> {}", getUUID(), current, next);
			return;
		}
		this.entityData.set(DATA_STATE, (byte) next.ordinal());
		applyStateSettings(next);
		brain.onStateChanged(this, current, next);
		TributeHooks.fireStateChanged(this, current, next);
	}

	private void applyStateSettings(TributeState state) {
		resetMovementWatchdog();
		switch (state) {
			case SPAWNED, COUNTDOWN -> {
				setNoAi(true);
				setNoGravity(true);
				setSprinting(false);
				setShiftKeyDown(false);
				getNavigation().stop();
				stopLakeSwim();
				setDeltaMovement(Vec3.ZERO);
			}
			case LOOTING, FIGHTING -> {
				setNoAi(false);
				setNoGravity(false);
				setSprinting(false);
				getNavigation().stop();
				stopLakeSwim();
			}
			case DEAD -> {
				setNoAi(true);
				setSprinting(false);
				setShiftKeyDown(false);
				getNavigation().stop();
				stopLakeSwim();
			}
		}
	}

	/**
	 * Keeps the crouching pose in sync with the sneak key state.
	 * Vanilla only updates the crouching pose for players, so a mob that holds shift
	 * stays in the standing pose and the player model never shows the crouch.
	 */
	@Override
	public void setShiftKeyDown(boolean shiftDown) {
		super.setShiftKeyDown(shiftDown);
		if (level().isClientSide()) {
			return;
		}
		if (shiftDown && isAlive()) {
			setPose(Pose.CROUCHING);
		} else if (hasPose(Pose.CROUCHING)) {
			setPose(Pose.STANDING);
		}
	}

	/** Skin index (0..22). Used by the client renderer to pick a texture unique to this tribute. */
	public int getSkinIndex() {
		return Mth.clamp(this.entityData.get(DATA_SKIN_INDEX), 0, GamesConfig.GAME_TRIBUTE_COUNT);
	}

	/** Starts the short throwing-hand animation. Synced to clients. */
	public void startThrowAnimation() {
		if (!level().isClientSide()) {
			this.entityData.set(DATA_THROW_ANIM_AGE, 0);
		}
	}

	/** Ticks since the throw animation started, or -1 when it is not playing. */
	public int getThrowAnimAge() {
		return this.entityData.get(DATA_THROW_ANIM_AGE);
	}

	/** Starts a custom melee animation (spear thrust or scythe sweep). Synced to clients. */
	public void startMeleeAnimation(int kind) {
		if (!level().isClientSide() && WeaponConfig.meleeAnimTicks(kind) > 0) {
			this.entityData.set(DATA_MELEE_ANIM_KIND, kind);
			this.entityData.set(DATA_MELEE_ANIM_AGE, 0);
		}
	}

	public int getMeleeAnimAge() {
		return this.entityData.get(DATA_MELEE_ANIM_AGE);
	}

	public int getMeleeAnimKind() {
		return this.entityData.get(DATA_MELEE_ANIM_KIND);
	}

	/** Lake spoke route chosen for this life: -2 unchosen, -1 direct swim, or a spoke index. */
	public int getLakeSpokeRoute() {
		return lakeSpokeRoute;
	}

	public void setLakeSpokeRoute(int spokeIndex) {
		this.lakeSpokeRoute = spokeIndex;
	}

	/** True while the tribute is in a killing rush and ignores duel breaks. */
	public boolean isBloodthirsty() {
		return bloodthirsty;
	}

	/** Set by the brain when a killing rush starts or ends. */
	public void setBloodthirsty(boolean bloodthirsty) {
		this.bloodthirsty = bloodthirsty;
	}

	/**
	 * Blocks sprinting while the watchdog has marked the tribute as stuck. The sprint flag
	 * comes back on its own as soon as the tribute really moves again.
	 */
	@Override
	public void setSprinting(boolean sprinting) {
		if (sprinting && sprintBlocked && !level().isClientSide()) {
			super.setSprinting(false);
			return;
		}
		super.setSprinting(sprinting);
	}

	/** True while a real land path or swim assist is still moving the tribute. */
	public boolean hasActiveMovementPath() {
		return lakeSwimActive || !getNavigation().isDone();
	}

	/** True while the swim assist is steering the tribute. */
	public boolean isLakeSwimming() {
		return lakeSwimActive;
	}

	/** Consumes the one-tick stuck flag set by the movement watchdog. */
	public boolean consumeMovementStuck() {
		boolean stuck = movementStuckFlag;
		movementStuckFlag = false;
		return stuck;
	}

	/** How many stuck recoveries happened since the tribute last moved cleanly for a while. */
	public int getMovementRecoveryCount() {
		return moveRecoveryCount;
	}

	/** Records a path request that could not start, so brains retry with another waypoint. */
	public void notePathFailure() {
		if (level().isClientSide()) {
			return;
		}
		moveRecoveryCount++;
		if (tickCount - lastPathFailureTick >= GamesConfig.MOVE_STUCK_TICKS) {
			lastPathFailureTick = tickCount;
			movementStuckFlag = true;
			sprintBlocked = true;
			super.setSprinting(false);
		}
	}

	private void resetMovementWatchdog() {
		this.watchdogStarted = false;
		this.moveStuckTicks = 0;
		this.moveRecoveryCount = 0;
		this.cleanMoveTicks = 0;
		this.movementStuckFlag = false;
		this.sprintBlocked = false;
	}

	/**
	 * Tracks real horizontal progress while a tribute tries to move. If no progress happens
	 * for MOVE_STUCK_TICKS, clears the broken path and stops sprint particles until the
	 * tribute really moves again.
	 */
	private void updateMovementWatchdog() {
		if (!watchdogStarted) {
			lastWatchdogX = getX();
			lastWatchdogZ = getZ();
			watchdogStarted = true;
			return;
		}
		double dx = getX() - lastWatchdogX;
		double dz = getZ() - lastWatchdogZ;
		double movedSqr = dx * dx + dz * dz;
		lastWatchdogX = getX();
		lastWatchdogZ = getZ();
		boolean tryingToMove = !getNavigation().isDone() || isSprinting() || lakeSwimActive;
		if (movedSqr >= GamesConfig.MOVE_PROGRESS_SQR) {
			moveStuckTicks = 0;
			sprintBlocked = false;
			if (++cleanMoveTicks >= 20) {
				moveRecoveryCount = 0;
				cleanMoveTicks = 0;
			}
			return;
		}
		cleanMoveTicks = 0;
		if (!tryingToMove) {
			moveStuckTicks = 0;
			return;
		}
		if (++moveStuckTicks < GamesConfig.MOVE_STUCK_TICKS) {
			return;
		}
		moveStuckTicks = 0;
		moveRecoveryCount++;
		movementStuckFlag = true;
		sprintBlocked = true;
		super.setSprinting(false);
		if (!getNavigation().isDone()) {
			getNavigation().stop();
		}
		if (lakeSwimActive) {
			stopLakeSwim();
		}
	}

	/** Swims straight to a target using the move control, ignoring normal land paths. */
	public void startSwimTo(Vec3 target, double speed) {
		if (level().isClientSide()) {
			return;
		}
		// TributeRoam calls this often with slightly moving targets. Keep the active swim
		// state and only update the target, so navigation and swimming are not reset.
		if (!this.lakeSwimActive) {
			this.swimTouchedWater = isInWater();
		}
		this.lakeSwimActive = true;
		this.lakeSwimTarget = target;
		this.swimTargetInWater = level().getFluidState(BlockPos.containing(target.x, target.y, target.z))
				.is(FluidTags.WATER);
		if (!getNavigation().isDone()) {
			getNavigation().stop();
		}
		if (!isSwimming()) {
			setSwimming(true);
		}
		setSprinting(false);
		getMoveControl().setWantedPosition(target.x, target.y, target.z, speed);
	}

	/** Lake arena swim helper. Uses the same general swim assist as natural water. */
	public void startLakeSwimTo(Vec3 target, double speed) {
		startSwimTo(target, speed);
	}

	/** Stops the swim assist and clears any move-control target. */
	public void stopLakeSwim() {
		if (level().isClientSide()) {
			return;
		}
		if (!this.lakeSwimActive && !isSwimming()) {
			this.swimTouchedWater = false;
			return;
		}
		this.lakeSwimActive = false;
		this.lakeSwimTarget = null;
		this.swimTouchedWater = false;
		this.swimTargetInWater = false;
		if (isSwimming()) {
			setSwimming(false);
		}
		getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0D);
	}

	// ======================================================================================
	// Ticking
	// ======================================================================================

	@Override
	public void aiStep() {
		if (!level().isClientSide() && lakeSwimActive && lakeSwimTarget != null) {
			if (isInWater()) {
				this.swimTouchedWater = true;
			}
			if (this.swimTouchedWater && !isInWater() && onGround()) {
				// Reached the far shore or a platform after swimming. Hand over to land paths.
				stopLakeSwim();
			} else {
				double dx = lakeSwimTarget.x - getX();
				double dz = lakeSwimTarget.z - getZ();
				double horizontal = Math.sqrt(dx * dx + dz * dz);
				if (horizontal > GamesConfig.SWIM_ARRIVE_DISTANCE) {
					double speed = GamesConfig.SWIM_SPEED;
					Vec3 delta = getDeltaMovement();
					double vy = delta.y;
					if (isInWater()) {
						// Land mobs sink and swim very slowly in water without help. Hold the
						// tribute just below the surface and hop up when it reaches a shore edge.
						setSwimming(true);
						double dy = lakeSwimTarget.y - getY();
						double wantVy;
						if (dy > 0.25D) {
							wantVy = 0.055D;
						} else if (dy > 0.0D) {
							wantVy = 0.018D + dy * 0.10D;
						} else if (dy > -0.35D) {
							wantVy = 0.012D;
						} else {
							wantVy = -0.02D;
						}
						vy = vy * 0.5D + wantVy * 0.5D;
						if (horizontalCollision) {
							vy = Math.max(vy, 0.28D);
						}
					}
					setDeltaMovement(dx / horizontal * speed, vy, dz / horizontal * speed);
					// Refresh the move control target each tick so the tribute turns toward the target.
					getMoveControl().setWantedPosition(lakeSwimTarget.x, lakeSwimTarget.y, lakeSwimTarget.z, 1.0D);
									} else if (isInWater() && !this.swimTargetInWater && horizontal > 1.0E-4D) {
						// Target is a shore, spoke or platform: keep pushing toward it and hop
						// out of the water instead of stopping just under the landing point.
						Vec3 delta = getDeltaMovement();
						double vy = horizontalCollision ? Math.max(delta.y, 0.28D) : delta.y;
						setDeltaMovement(dx / horizontal * GamesConfig.SWIM_SPEED, vy,
								dz / horizontal * GamesConfig.SWIM_SPEED);
						getMoveControl().setWantedPosition(lakeSwimTarget.x, lakeSwimTarget.y, lakeSwimTarget.z, 1.0D);
					} else {
						double dy = lakeSwimTarget.y - getY();
						if (!isInWater() || Math.abs(dy) <= 0.5D) {
							stopLakeSwim();
						} else {
							Vec3 delta = getDeltaMovement();
							if (delta.y < 0.02D) {
								setDeltaMovement(delta.x * 0.5D, 0.025D, delta.z * 0.5D);
							}
						}
					}
			}
		} else if (!level().isClientSide() && isInWater() && !isSwimming()) {
			// Stay afloat while standing or attacking in water without an active swim.
			Vec3 delta = getDeltaMovement();
			if (delta.y < 0.0D) {
				setDeltaMovement(delta.x, delta.y * 0.4D + 0.015D, delta.z);
			}
		}
		// PathfinderMob does not advance the arm swing timer like Monster does, so without this
		// call the vanilla attack swing animation never plays on the client.
		this.updateSwingTime();
		super.aiStep();
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide()) {
			int throwAge = getThrowAnimAge();
			if (throwAge >= 0) {
				int next = throwAge + 1;
				this.entityData.set(DATA_THROW_ANIM_AGE, next >= WeaponConfig.THROW_ANIM_TICKS ? -1 : next);
			}
			int meleeAge = getMeleeAnimAge();
			if (meleeAge >= 0) {
				int next = meleeAge + 1;
				if (next >= WeaponConfig.meleeAnimTicks(getMeleeAnimKind())) {
					this.entityData.set(DATA_MELEE_ANIM_AGE, -1);
					this.entityData.set(DATA_MELEE_ANIM_KIND, 0);
				} else {
					this.entityData.set(DATA_MELEE_ANIM_AGE, next);
				}
			}
		}
		if (level().isClientSide() || isRemoved()) {
			return;
		}
		TributeBow.cancelIfStale(this);

		TributeState state = getTributeState();
		if (state == TributeState.SPAWNED) {
			setTributeState(TributeState.COUNTDOWN);
			state = getTributeState();
		}
		if (state == TributeState.DEAD) {
			TributeChests.close(this);
			TributeBow.cancel(this);
			return;
		}

		MinecraftServer server = getServer();
		TributeContext context = server == null ? null : HungerGamesManager.getContextFor(server, getUUID());
		this.currentContext = context;

		// Recovery after a reload: a loaded COUNTDOWN tribute whose match is already running starts hunting.
		if (state == TributeState.COUNTDOWN && context != null && server != null && HungerGamesManager.isHuntingPhase(server)) {
			beginHunting();
			state = getTributeState();
		}

		if (state.isFrozen()) {
			holdOnPlatform();
			return;
		}
		if (!state.isActive()) {
			return;
		}
		if (context == null) {
			// This tribute does not belong to an active match (finished game or leftover entity).
			// It stays passive so old tributes never keep fighting after a game ends.
			if (!getNavigation().isDone()) {
				getNavigation().stop();
			}
			stopLakeSwim();
			setSprinting(false);
			resetMovementWatchdog();
			TributeChests.close(this);
			TributeBow.cancel(this);
			return;
		}
		brain.tick(this, context);
		updateMovementWatchdog();
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		TributeChests.close(this);
		TributeBow.cancel(this);
		super.remove(reason);
	}

	/** Keeps a countdown tribute exactly on its platform, facing the Cornucopia. */
	private void holdOnPlatform() {
		if (!hasHome) {
			setHome(position(), getYRot());
		}
		setDeltaMovement(Vec3.ZERO);
		if (position().distanceToSqr(homePos) > 1.0E-6D) {
			setPos(homePos.x, homePos.y, homePos.z);
		}
		setYRot(homeYaw);
		setYHeadRot(homeYaw);
		setYBodyRot(homeYaw);
		setXRot(0.0F);
	}

	// ======================================================================================
	// Damage, death and drops
	// ======================================================================================

	@Override
	public boolean hurt(DamageSource source, float amount) {
		TributeState state = getTributeState();
		if (state.isFrozen() || state == TributeState.DEAD) {
			return false;
		}
		boolean damageApplied = super.hurt(source, amount);
		if (damageApplied) {
			LivingEntity attacker = resolveAttacker(source);
			if (attacker != null) {
				brain.onAttackedBy(this, attacker);
				if (attacker instanceof TributeEntity other) {
					TributeDuels.recordHit(other, this, amount);
				}
			}
		}
		return damageApplied;
	}

	/** Finds the living attacker behind direct hits, arrows and thrown weapons. */
	@Nullable
	private LivingEntity resolveAttacker(DamageSource source) {
		Entity direct = source.getDirectEntity();
		if (direct instanceof LivingEntity living && living != this) {
			return living;
		}
		Entity causing = source.getEntity();
		if (causing instanceof LivingEntity living && living != this) {
			return living;
		}
		if (direct instanceof Projectile projectile && projectile.getOwner() instanceof LivingEntity living && living != this) {
			return living;
		}
		if (causing instanceof Projectile projectile && projectile.getOwner() instanceof LivingEntity living && living != this) {
			return living;
		}
		return null;
	}

	@Override
	public void die(DamageSource source) {
		if (getTributeState() == TributeState.DEAD) {
			return;
		}
		this.bloodthirsty = false;
		setTributeState(TributeState.DEAD);
		super.die(source);
		TributeHooks.fireTributeDied(this, source);
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
		// Pack items are not part of vanilla equipment, so drop them ourselves.
		for (ItemStack stack : pack) {
			if (!stack.isEmpty()) {
				spawnAtLocation(stack.copy(), 0.5F);
			}
		}
		pack.clear();
		super.dropAllDeathLoot(level, source);
	}

	/** Equipment always drops. >1.0 also applies the vanilla "drop at full durability" style guarantee. */
	@Override
	protected float getEquipmentDropChance(EquipmentSlot slot) {
		return 2.0F;
	}

	@Override
	public boolean removeWhenFarAway(double distanceToClosestPlayer) {
		return false;
	}

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	// ======================================================================================
	// Pack and equipment helpers used by the AI
	// ======================================================================================

	/** The brain that makes this tribute's decisions. */
	public TributeBrain getTributeBrain() {
		return brain;
	}

	/** Shared match snapshot from the last server tick, or null outside an active match. */
	@Nullable
	public TributeContext getCurrentContext() {
		return currentContext;
	}

	public List<ItemStack> getPack() {
		return packView;
	}

	/** Adds a copy of {@code stack} to the pack, merging with matching stacks when possible. */
	public void addToPack(ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		ItemStack copy = stack.copy();
		for (ItemStack existing : pack) {
			if (ItemStack.isSameItemSameComponents(existing, copy) && existing.getCount() < existing.getMaxStackSize()) {
				int move = Math.min(copy.getCount(), existing.getMaxStackSize() - existing.getCount());
				existing.grow(move);
				copy.shrink(move);
				if (copy.isEmpty()) {
					return;
				}
			}
		}
		if (!copy.isEmpty()) {
			pack.add(copy);
		}
	}

	/** Removes and returns one item matching the filter, or an empty stack if none exists. */
	public ItemStack removeOneFromPack(Predicate<ItemStack> filter) {
		for (int i = 0; i < pack.size(); i++) {
			ItemStack stack = pack.get(i);
			if (!stack.isEmpty() && filter.test(stack)) {
				ItemStack one = stack.copyWithCount(1);
				stack.shrink(1);
				if (stack.isEmpty()) {
					pack.remove(i);
				}
				return one;
			}
		}
		return ItemStack.EMPTY;
	}

	/** Equips a better melee weapon. An equipped bow goes back into the pack. */
	public void equipMeleeWeapon(ItemStack weapon) {
		ItemStack current = getMainHandItem();
		if (current.getItem() instanceof BowItem) {
			addToPack(current.copy());
		}
		// Older melee weapons are intentionally discarded: the loot policy only takes upgrades.
		setItemSlot(EquipmentSlot.MAINHAND, weapon.copy());
	}

	/** Moves a carried bow into the main hand. Returns false if the tribute has no bow. */
	public boolean equipBowFromPack() {
		if (getMainHandItem().getItem() instanceof BowItem) {
			return true;
		}
		for (int i = 0; i < pack.size(); i++) {
			ItemStack stack = pack.get(i);
			if (stack.getItem() instanceof BowItem) {
				pack.remove(i);
				ItemStack current = getMainHandItem();
				if (!current.isEmpty()) {
					addToPack(current.copy());
				}
				setItemSlot(EquipmentSlot.MAINHAND, stack);
				return true;
			}
		}
		return false;
	}

	/**
	 * Moves the best carried melee weapon into the main hand if it beats what is held.
	 * Never downgrades the current weapon.
	 */
	public boolean equipBestMeleeFromPack() {
		ItemStack current = getMainHandItem();
		double currentDamage = GamesConfig.isMeleeWeapon(current) ? GamesConfig.meleeDamage(current) : -1.0D;
		int bestIndex = -1;
		double bestDamage = currentDamage;
		for (int i = 0; i < pack.size(); i++) {
			ItemStack stack = pack.get(i);
			if (GamesConfig.isMeleeWeapon(stack)) {
				double damage = GamesConfig.meleeDamage(stack);
				if (damage > bestDamage + 0.01D) {
					bestDamage = damage;
					bestIndex = i;
				}
			}
		}
		if (bestIndex < 0) {
			return GamesConfig.isMeleeWeapon(current);
		}
		ItemStack best = pack.remove(bestIndex);
		if (!current.isEmpty()) {
			addToPack(current.copy());
		}
		setItemSlot(EquipmentSlot.MAINHAND, best);
		return true;
	}

	@Nullable
	public ItemStack findBestMeleeInPack() {
		ItemStack best = null;
		double bestDamage = 0.0D;
		for (ItemStack stack : pack) {
			if (GamesConfig.isMeleeWeapon(stack)) {
				double damage = GamesConfig.meleeDamage(stack);
				if (damage > bestDamage) {
					bestDamage = damage;
					best = stack;
				}
			}
		}
		return best;
	}

	public int countArrows() {
		int count = 0;
		for (ItemStack stack : pack) {
			if (stack.is(Items.ARROW)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	/** Removes up to {@code amount} arrows from the pack. */
	public void takeArrows(int amount) {
		int remaining = amount;
		for (int i = pack.size() - 1; i >= 0 && remaining > 0; i--) {
			ItemStack stack = pack.get(i);
			if (!stack.is(Items.ARROW)) {
				continue;
			}
			int take = Math.min(remaining, stack.getCount());
			stack.shrink(take);
			remaining -= take;
			if (stack.isEmpty()) {
				pack.remove(i);
			}
		}
	}

	// ======================================================================================
	// Saving and loading
	// ======================================================================================

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putString("TributeState", getTributeState().name());
		tag.putInt("SkinIndex", getSkinIndex());
		tag.putBoolean("HasHome", hasHome);
		if (hasHome) {
			tag.putDouble("HomeX", homePos.x);
			tag.putDouble("HomeY", homePos.y);
			tag.putDouble("HomeZ", homePos.z);
			tag.putFloat("HomeYaw", homeYaw);
		}
		ListTag packTag = new ListTag();
		for (ItemStack stack : pack) {
			if (stack.isEmpty()) {
				continue;
			}
			Tag saved = stack.save(registryAccess());
			if (saved instanceof CompoundTag compound) {
				packTag.add(compound);
			}
		}
		tag.put("TributePack", packTag);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		TributeState loadedState = TributeState.byName(tag.getString("TributeState"));
		// Set the state directly: a loaded FIGHTING/LOOTING tribute cannot transition from SPAWNED.
		this.entityData.set(DATA_STATE, (byte) loadedState.ordinal());
		applyStateSettings(loadedState);
		this.entityData.set(DATA_SKIN_INDEX, tag.getInt("SkinIndex"));
		if (tag.getBoolean("HasHome")) {
			this.homePos = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
			this.homeYaw = tag.getFloat("HomeYaw");
			this.hasHome = true;
		}
		pack.clear();
		ListTag packTag = tag.getList("TributePack", Tag.TAG_COMPOUND);
		for (int i = 0; i < packTag.size(); i++) {
			ItemStack stack = ItemStack.parseOptional(registryAccess(), packTag.getCompound(i));
			if (!stack.isEmpty()) {
				pack.add(stack);
			}
		}
		this.setPersistenceRequired();
		this.setCustomNameVisible(true);
		this.setHealth(Math.min(getHealth(), getMaxHealth()));
	}
}
