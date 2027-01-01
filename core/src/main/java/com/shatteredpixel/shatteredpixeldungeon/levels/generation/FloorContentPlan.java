/*
 * Renewed Pixel Dungeon. Licensed under GPL-3.0-or-later.
 */
package com.shatteredpixel.shatteredpixeldungeon.levels.generation;

import com.watabou.utils.Random;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Experimental v2 source streams; not yet the complete SeedLens content model. */
public final class FloorContentPlan {
    public static final int VERSION = 2;
    private static final long ROOMS = 0x524F4F4D53454C32L; // ROOMSEL2
    private static final long REWARDS = 0x524F4F4D4C4F4F32L; // ROOMLOO2
    private static final long STEP = 0x9E3779B97F4A7C15L;

    private FloorContentPlan() {}

    public static boolean enabled(int version, int branch, int depth) {
        return version >= VERSION && NaturalLootPlan.enabled(version, branch, depth);
    }

    public static long roomSelectionSeed(long floorSeed) {
        return floorSeed ^ ROOMS;
    }

    /** Ordinal is the original room selection order, NEVER the painted room order. */
    public static long rewardSeed(long floorSeed, int ordinal) {
        if (ordinal < 0) throw new IllegalArgumentException("negative room ordinal");
        return floorSeed ^ REWARDS ^ (STEP * (ordinal + 1L));
    }

    public static <T> T inStream(long seed, Supplier<T> generator) {
        Objects.requireNonNull(generator, "generator");
        synchronized (Random.class) {
            long[] state = Random.captureState();
            try {
                Random.pushGenerator(seed);
                return generator.get();
            } finally {
                Random.restoreState(state);
            }
        }
    }

    /** Copy the list, not the actual items. They are transferred once to game heaps. */
    public static <T> List<T> freeze(List<T> items) {
        if (items == null) return null; // not yet migrated
        ArrayList<T> copy = new ArrayList<>(items);
        for (T item : copy) Objects.requireNonNull(item, "planned item");
        return Collections.unmodifiableList(copy);
    }
}
