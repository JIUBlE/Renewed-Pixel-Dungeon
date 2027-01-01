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

/**
 * Version 1 of the content-first natural-drop stage.
 * Draws content without a Level, map, room coordinates, mobs or heaps.
 * The caller owns the item deck; the game uses Generator's real shared deck.
 * Placement is a later, separate operation, and must not redraw this list.
 */
public final class NaturalLootPlan {
    public static final int VERSION = 1;
    private static final long NATURAL_DOMAIN = 0x4E41545552414C31L; // NATURAL1

    private NaturalLootPlan() {}

    public static boolean enabled(int generationVersion, int branch, int depth) {
        return generationVersion >= VERSION && branch == 0
                && depth >= 1 && depth <= 24 && depth % 5 != 0;
    }

    /** Retain 3/4/5 (60/30/10%) and the existing two extra draws on LARGE floors. */
    public static <T> List<T> draw(long floorSeed, boolean large, Supplier<? extends T> nextItem) {
        Objects.requireNonNull(nextItem, "item source");
        synchronized (Random.class) {
            long[] outerState = Random.captureState();
            try {
                Random.pushGenerator(floorSeed ^ NATURAL_DOMAIN);
                int count = 3 + Random.chances(new float[]{6, 3, 1}) + (large ? 2 : 0);
                List<T> content = new ArrayList<>(count);
                // Null entries represent exhausted/invalid draws, as in legacy createItems.
                for (int i = 0; i < count; i++) content.add(nextItem.get());
                return Collections.unmodifiableList(content);
            } finally {
                // Restore the whole stack even if an item constructor threw with a nested RNG.
                // This prevents the item RNG from advancing the layout or gameplay stream.
                Random.restoreState(outerState);
            }
        }
    }
}
