package dev.hungergames.config;

/**
 * Tunable numbers for the mod's custom weapons.
 *
 * <p>Kept in a small class with no item references so both the item registry and
 * {@link GamesConfig} can read the values without a static initialization cycle.</p>
 */
public final class WeaponConfig {
	private WeaponConfig() {
	}

	// Player base values used to turn weapon damage, speed and reach into item attributes.
	public static final double PLAYER_BASE_ATTACK_DAMAGE = 1.0D;
	public static final double PLAYER_BASE_ATTACK_SPEED = 4.0D;
	public static final double PLAYER_BASE_ENTITY_REACH = 3.0D;

	// Machete: fast, sturdy blade.
	public static final double MACHETE_DAMAGE = 5.0D;
	public static final int MACHETE_COOLDOWN_TICKS = 14;
	public static final int MACHETE_DURABILITY = 320;
	public static final double MACHETE_REACH = 3.0D;

	// Spear: longer reach, slower swing.
	public static final double SPEAR_DAMAGE = 4.5D;
	public static final int SPEAR_COOLDOWN_TICKS = 18;
	public static final int SPEAR_DURABILITY = 300;
	public static final double SPEAR_REACH = 4.2D;

	// Scythe: heavy, slow, high damage.
	public static final double SCYTHE_DAMAGE = 7.0D;
	public static final int SCYTHE_COOLDOWN_TICKS = 26;
	public static final int SCYTHE_DURABILITY = 500;
	public static final double SCYTHE_REACH = 3.6D;

	// Throwing knife: stackable thrown weapon.
	public static final double THROWING_KNIFE_DAMAGE = 3.5D;
	public static final int THROWING_KNIFE_COOLDOWN_TICKS = 10;
	public static final int THROWING_KNIFE_STACK_SIZE = 16;
	public static final float THROWING_KNIFE_SPEED = 1.5F;

	// NPC throwing knife use and looting.
	public static final double THROWING_KNIFE_MIN_RANGE = 3.5D;
	public static final double THROWING_KNIFE_MAX_RANGE = 16.0D;
	public static final int THROWING_KNIFE_NPC_COOLDOWN_TICKS = 30;
	public static final int THROWING_KNIFE_GOAL = 6;
	/** Length of the throwing-hand animation for players and NPCs. */
	public static final int THROW_ANIM_TICKS = 8;

	// Extra melee animations for the spear and scythe. The machete uses the normal sword swing.
	public static final int ATTACK_ANIM_NONE = 0;
	public static final int ATTACK_ANIM_SPEAR = 1;
	public static final int ATTACK_ANIM_SCYTHE = 2;
	/** Length of the spear thrust animation in ticks. */
	public static final int SPEAR_ANIM_TICKS = 12;
	/** Length of the scythe sweep animation in ticks. */
	public static final int SCYTHE_ANIM_TICKS = 18;

	/** Duration in ticks for an attack animation kind. */
	public static int meleeAnimTicks(int kind) {
		return switch (kind) {
			case ATTACK_ANIM_SPEAR -> SPEAR_ANIM_TICKS;
			case ATTACK_ANIM_SCYTHE -> SCYTHE_ANIM_TICKS;
			default -> 0;
		};
	}
}
