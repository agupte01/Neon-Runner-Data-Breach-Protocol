package enums;

/**
 * All possible tile types that can appear on the game board.
 */
public enum CellType {

    /** Plain walkable floor with no special behaviour. */
    EMPTY,

    /** Solid impassable wall; blocks movement and EMP shots. */
    WALL,

    /** Temporary impassable barrier; can be removed programmatically. */
    BARRIER,

    /** Player spawn point at the start of a run. */
    START,

    /** Level exit; reaching this tile completes the run. */
    EXIT,

    /** Collectible worth points; rapid collection triggers a combo bonus. */
    DATA_FRAGMENT,

    /** Collectible that awards a flat point bonus. */
    ENCRYPTION_KEY,

    /** Power-up that activates the score multiplier for a short duration. */
    QUANTUM_PROC,

    /** Collectible token; each one absorbs a single {@code FIREWALL_TRAP} hit. */
    SEC_TOKEN,

    /** Collectible that activates the freeze effect on the player. */
    OVERRIDE_CODE,

    /** Collectible that restores EMP blaster ammo. */
    AMMO_PACK,

    /** Collectible that adds points to the player's score. */
    MEDKIT,

    /** Hazard that deducts a large number of points on contact, then disappears. */
    CORRUPTED_NODE,

    /** Persistent hazard that deducts points each time the player crosses it. */
    FIREWALL_TRAP,

    /** Breakable wall destroyed by an EMP shot; stops the shot at this cell. */
    DESTRUCTIBLE,

    /** Keycard that unlocks {@code DOOR_RED} tiles. */
    KEYCARD_RED,

    /** Keycard that unlocks {@code DOOR_GREEN} tiles. */
    KEYCARD_GREEN,

    /** Keycard that unlocks {@code DOOR_BLUE} tiles. */
    KEYCARD_BLUE,

    /** Locked door; opens when the player holds {@code KEYCARD_RED}. */
    DOOR_RED,

    /** Locked door; opens when the player holds {@code KEYCARD_GREEN}. */
    DOOR_GREEN,

    /** Locked door; opens when the player holds {@code KEYCARD_BLUE}. */
    DOOR_BLUE,

    /** Teleporter; instantly moves the player to its linked exit tile. */
    TELEPORT_A,

    /** Teleporter; instantly moves the player to its linked exit tile. */
    TELEPORT_B,

    /** Teleporter; instantly moves the player to its linked exit tile. */
    TELEPORT_C,

    /** One-way tile; the player may only exit moving right. */
    ONE_WAY_RIGHT,

    /** One-way tile; the player may only exit moving left. */
    ONE_WAY_LEFT,

    /** One-way tile; the player may only exit moving downward. */
    ONE_WAY_DOWN,

    /** One-way tile; the player may only exit moving upward. */
    ONE_WAY_UP,

    /** Pushes the player one extra step to the right on entry. */
    ACCEL_RIGHT,

    /** Pushes the player one extra step to the left on entry. */
    ACCEL_LEFT,

    /** Pushes the player one extra step downward on entry. */
    ACCEL_DOWN,

    /** Pushes the player one extra step upward on entry. */
    ACCEL_UP,

    /** Awards a small score bonus each time the player stands on it. */
    SAFE_HAVEN,

    /** Obscures visibility; enemies inside are eligible for stealth kills. */
    FOG_ZONE
}
