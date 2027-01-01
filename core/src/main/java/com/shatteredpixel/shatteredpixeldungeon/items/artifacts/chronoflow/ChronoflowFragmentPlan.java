package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import java.util.Random;

/** Original seed-stable regional fragment schedule. Never touches gameplay RNG. */
public final class ChronoflowFragmentPlan {
    private static final long REGION_SALT = 0x465241474D454E54L;
    private static final long PLACEMENT_SALT = 0x54494D4544524F50L;
    private static final long STEP = 0x9E3779B97F4A7C15L;

    private ChronoflowFragmentPlan() {}

    public static boolean ordinaryMainFloor(int depth, int branch) {
        return branch == 0 && depth >= 1 && depth <= 24 && depth % 5 != 0;
    }

    /** The six unordered pairs are uniform, independently seeded per region. */
    public static int pair(long seed, int region) {
        if (region < 0 || region >= ChronoflowRules.REGIONS)
            throw new IllegalArgumentException("Invalid region");
        return new Random(mix(seed ^ REGION_SALT ^ (STEP * (region+1)))).nextInt(6);
    }

    public static boolean selected(long seed, int depth) {
        if (!ordinaryMainFloor(depth, 0)) return false;
        int region = (depth-1)/5;
        int floor = (depth-1)%5+1;
        return ChronoflowRules.selectedOrdinaryFloor(floor, pair(seed, region));
    }

    public static int scheduledBefore(long seed, int depth) {
        int count = 0;
        for (int floor=1; floor<depth && floor<=24; floor++) {
            if (selected(seed, floor)) count++;
        }
        return count;
    }

    public static int drops(long seed, int depth, int branch, boolean hasWatch, int level, int usedBudget) {
        return ChronoflowRules.fragmentDrops(hasWatch, level, ordinaryMainFloor(depth, branch),
                selected(seed, depth), scheduledBefore(seed, depth), usedBudget);
    }

    /** Local RNG for placement only; seeded floors do not affect ordinary loot. */
    public static Random placementRandom(long seed, int depth) {
        if (!ordinaryMainFloor(depth, 0)) throw new IllegalArgumentException("Invalid placement floor");
        return new Random(mix(seed ^ PLACEMENT_SALT ^ (STEP * depth)));
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
