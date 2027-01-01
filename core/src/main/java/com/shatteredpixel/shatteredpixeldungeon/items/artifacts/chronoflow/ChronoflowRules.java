package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import java.util.OptionalDouble;

/**
 * Original, game-independent rules for the Chronoflow Pocket Watch.
 * Callers must supply standard actor time, the current timeline boundary, and
 * game-owned random samples. This class never mutates the dungeon or its RNG.
 */
public final class ChronoflowRules {
    public static final int MAX_LEVEL = 10;
    public static final int FULL_CHARGE = 100;
    public static final int INTERRUPTION_COST = 50;
    public static final int SUCCESS_COST = 100;
    public static final int NATURAL_FULL_CHARGE_TURNS = 600;
    public static final int BLESSED_REWIND_LIMIT = 15;
    public static final int FALL_GRACE_TURNS = 1;
    public static final int CURSE_MIN_REWIND = 1;
    public static final int CURSE_MAX_REWIND = 5;
    public static final double CURSE_CHANCE = 0.015;
    public static final int CURSE_COOLDOWN = 30;
    public static final int MAX_FRAGMENTS = 10;
    public static final int REGIONS = 5;
    public static final int MAIN_FLOORS_PER_REGION = 5;
    public static final int ORDINARY_FLOORS_PER_REGION = 4;

    private static final int[] NORMAL_TURNS = {2, 3, 4, 6, 7, 8, 10, 11, 12, 14, 15};
    // Six equally likely pairs, using 1-based ordinary floor numbers.
    private static final int[][] FLOOR_PAIRS = {
            {1, 2}, {1, 3}, {1, 4}, {2, 3}, {2, 4}, {3, 4}
    };

    private ChronoflowRules() { }

    public static int recordLimit(int level, boolean bossActive) {
        if (level < 0 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("Artifact level must be 0..10");
        }
        int normal = NORMAL_TURNS[level];
        return bossActive ? Math.max(2, normal * 2 / 3) : normal;
    }

    public static boolean canUseActive(boolean equipped, boolean cursed,
                                       boolean otherTimeAbility, boolean magicImmune) {
        return equipped && !cursed && !otherTimeAbility && !magicImmune;
    }

    public static boolean canStartRecording(boolean equipped, boolean cursed,
                                           boolean otherTimeAbility, boolean magicImmune,
                                           int chargePercent, boolean alreadyRecording) {
        return canUseActive(equipped, cursed, otherTimeAbility, magicImmune)
                && chargePercent == FULL_CHARGE && !alreadyRecording;
    }

    public static boolean canBless(boolean cursed, boolean blessed, boolean fullWaterskin) {
        return !cursed && !blessed && fullWaterskin;
    }

    /** A full waterskin pays for one independent lethal-hit rewind, not a charge gate. */
    public static boolean canTriggerBlessing(boolean equipped, boolean cursed, boolean blessed,
                                            boolean otherTimeAbility, boolean hasValidHistory) {
        return equipped && !cursed && blessed && !otherTimeAbility && hasValidHistory;
    }

    /** One playable standard turn after ordinary harmful chasm impact.
     * The first hero gate may be scheduled slightly after the landing actor;
     * never extend more than one extra tick for that scheduling difference. */
    public static boolean fallGraceActive(double landedAt, double firstGate, double now) {
        if (!Double.isFinite(landedAt) || !Double.isFinite(now) || now < landedAt-1e-6) return false;
        double start = Double.isFinite(firstGate)
                ? Math.max(landedAt, Math.min(landedAt+1d, firstGate)) : landedAt;
        return now <= start+FALL_GRACE_TURNS+1e-6;
    }

    /** Percent units, retained fractionally by the game adapter until displayed. */
    public static double naturalChargeGain(double elapsedStandardTurns, boolean equipped,
                                           boolean cursed, boolean recording, boolean rewinding,
                                           boolean magicImmune) {
        requireFiniteNonNegative(elapsedStandardTurns, "elapsedStandardTurns");
        if (!equipped || cursed || recording || rewinding || magicImmune) return 0;
        return elapsedStandardTurns * FULL_CHARGE / NATURAL_FULL_CHARGE_TURNS;
    }

    public static double chargeAfter(double current, double change) {
        if (!Double.isFinite(current) || !Double.isFinite(change)) {
            throw new IllegalArgumentException("Non-finite charge");
        }
        double next = Math.max(0, Math.min(FULL_CHARGE, current + change));
        // Avoid a nearly-full value caused solely by repeated floating-point addition.
        return FULL_CHARGE - next < 1e-9 ? FULL_CHARGE : next;
    }

    /**
     * The interval is inclusive at its far end: exactly the limit is usable.
     * Remaining one-turn warning is evaluated by the recording session.
     */
    public static boolean expired(double elapsed, int limit) {
        requireFiniteNonNegative(elapsed, "elapsed");
        if (limit < 1) throw new IllegalArgumentException("limit must be positive");
        return elapsed > limit + 1e-9;
    }

    /**
     * Gives the earliest permissible target timestamp, not a live snapshot.
     * The adapter must find a valid snapshot at or after this target and strictly
     * before now. The boundary is the newest floor/boss-start/boss-end boundary.
     */
    public static OptionalDouble boundedTarget(double now, double latestBoundary,
                                               double oldestSnapshot, int requestedTurns) {
        if (!Double.isFinite(now) || !Double.isFinite(latestBoundary)
                || !Double.isFinite(oldestSnapshot) || requestedTurns < 1) {
            throw new IllegalArgumentException("Invalid rewind interval");
        }
        double target = Math.max(now - requestedTurns, Math.max(latestBoundary, oldestSnapshot));
        return target < now ? OptionalDouble.of(target) : OptionalDouble.empty();
    }

    /** Caller rolls once per eligible standard turn, using a non-rewound RNG stream. */
    public static boolean curseEligible(boolean equipped, boolean cursed, boolean bossActive,
                                        boolean otherTimeAbility, boolean validHistory,
                                        double cooldownRemaining) {
        requireFiniteNonNegative(cooldownRemaining, "cooldownRemaining");
        return equipped && cursed && !bossActive && !otherTimeAbility
                && validHistory && cooldownRemaining == 0;
    }

    public static boolean curseTriggered(double uniformRoll) {
        if (!Double.isFinite(uniformRoll) || uniformRoll < 0 || uniformRoll >= 1) {
            throw new IllegalArgumentException("Curse roll must be in [0,1)");
        }
        return uniformRoll < CURSE_CHANCE;
    }

    public static int curseRewindLength(int uniformIndex) {
        if (uniformIndex < 0 || uniformIndex >= CURSE_MAX_REWIND) {
            throw new IllegalArgumentException("Curse length index must be in 0..4");
        }
        return CURSE_MIN_REWIND + uniformIndex;
    }

    public static double cooldownAfter(double cooldown, double elapsedStandardTurns) {
        requireFiniteNonNegative(cooldown, "cooldown");
        requireFiniteNonNegative(elapsedStandardTurns, "elapsedStandardTurns");
        return Math.max(0, cooldown - elapsedStandardTurns);
    }

    /**
     * Pair index is sampled uniformly once per region from a dedicated seeded
     * stream, then persisted. This preserves the exact 2-of-4 base distribution.
     */
    public static boolean selectedOrdinaryFloor(int ordinaryFloor, int pairIndex) {
        if (ordinaryFloor < 1 || ordinaryFloor > ORDINARY_FLOORS_PER_REGION
                || pairIndex < 0 || pairIndex >= FLOOR_PAIRS.length) {
            throw new IllegalArgumentException("Invalid floor or region pair");
        }
        return FLOOR_PAIRS[pairIndex][0] == ordinaryFloor || FLOOR_PAIRS[pairIndex][1] == ordinaryFloor;
    }

    /**
     * Determine normal + catch-up drops for a newly generated main floor only.
     * ScheduledThroughPrevious counts planned slots through prior floors, including
     * pre-acquisition slots. Like the rose, catch-up spreads the deficit over
     * roughly three eligible floors. A saved generated counter prevents duplicate
     * drops on revisit. No drops before obtaining the watch or after +10.
     */
    public static int fragmentDrops(boolean hasWatch, int artifactLevel, boolean ordinaryMainFloor,
                                    boolean normalSlot, int scheduledThroughPrevious,
                                    int alreadyGenerated) {
        if (artifactLevel < 0 || artifactLevel > MAX_LEVEL
                || scheduledThroughPrevious < 0 || scheduledThroughPrevious > MAX_FRAGMENTS
                || alreadyGenerated < 0 || alreadyGenerated > MAX_FRAGMENTS) {
            throw new IllegalArgumentException("Invalid fragment state");
        }
        if (!hasWatch || !ordinaryMainFloor || artifactLevel == MAX_LEVEL
                || alreadyGenerated == MAX_FRAGMENTS) return 0;
        int deficit = Math.max(0, scheduledThroughPrevious - alreadyGenerated);
        int catchUp = (deficit + 2) / 3;
        int planned = (normalSlot ? 1 : 0) + catchUp;
        return Math.min(MAX_FRAGMENTS - alreadyGenerated, planned);
    }

    public enum FragmentPlacement { ORDINARY_ROOM, CHEST, SECRET_ROOM }

    public static FragmentPlacement fragmentPlacement(int uniformPercent) {
        if (uniformPercent < 0 || uniformPercent > 99) {
            throw new IllegalArgumentException("Placement roll must be in 0..99");
        }
        if (uniformPercent < 70) return FragmentPlacement.ORDINARY_ROOM;
        return uniformPercent < 90 ? FragmentPlacement.CHEST : FragmentPlacement.SECRET_ROOM;
    }

    private static void requireFiniteNonNegative(double number, String arg) {
        if (!Double.isFinite(number) || number < 0) {
            throw new IllegalArgumentException(arg + " must be finite and non-negative");
        }
    }
}
