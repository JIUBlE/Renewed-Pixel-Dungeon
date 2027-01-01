/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon.levels.generation;

import com.watabou.utils.Random;
import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.function.Supplier;

/** Experimental v5 contract: independent content streams, no cosmetic RNG dependency. */
public final class SeedContentStreams {
    public static final int VERSION = 5;
    private static final long GENERAL = 0x47454E4552414C35L;
    private static final long DECK = 0x4445434B53454535L;
    private static final long ALT = 0x414C5445524E4135L;
    private static final long ITEM = 0x4E41544954454D35L;
    private static final long STEP = 0x9E3779B97F4A7C15L;
    private SeedContentStreams() {}

    public static boolean firstGeneral(long runSeed) {
        return FloorContentPlan.inStream(runSeed ^ GENERAL, () -> Random.Int(2) == 0);
    }
    public static long deckSeed(long runSeed, int ordinal) {
        return runSeed ^ DECK ^ (STEP * (ordinal + 1L));
    }
    public static boolean alternate(long deckSeed) {
        return FloorContentPlan.inStream(deckSeed ^ ALT, () -> Random.Int(2) == 0);
    }
    public static long naturalItemSeed(long floorSeed, int ordinal) {
        return floorSeed ^ ITEM ^ (STEP * (ordinal + 1L));
    }

    /** The count remains exactly the v1-v4 count; one isolated stream per real draw. */
    public static <T> List<T> natural(long floorSeed, boolean large, Supplier<? extends T> draw) {
        int count = NaturalLootPlan.draw(floorSeed, large, () -> 1).size();
        ArrayList<T> result = new ArrayList<>(count);
        for (int i=0;i<count;i++)
            result.add(FloorContentPlan.inStream(naturalItemSeed(floorSeed,i), draw::get));
        return Collections.unmodifiableList(result);
    }
}
