/*
 * Renewed Pixel Dungeon. GPL-3.0-or-later.
 */
package com.shatteredpixel.shatteredpixeldungeon.items;

import java.util.Arrays;
import java.util.Objects;

/**
 * Value-only snapshot of the run's card pools. No Dungeon, Item, RNG or map
 * dependencies. Array copies prevent a gameplay draw from mutating a content
 * snapshot. Artifact slots may be shared by an owning scope until a complete
 * pre-reservation plan exists.
 */
public final class RunDeck {
    public static final int VERSION = 3;

    public static final class Cards {
        private final float[] weights;
        public final boolean alternate;
        public final Long seed;
        public final int drawn;

        public Cards(float[] weights, boolean alternate, Long seed, int drawn) {
            if (drawn < 0) throw new IllegalArgumentException("negative draw count");
            this.weights = checked(weights);
            this.alternate = alternate;
            this.seed = seed;
            this.drawn = drawn;
        }

        public float[] weights() { return weights.clone(); }

        @Override public boolean equals(Object other) {
            if (!(other instanceof Cards)) return false;
            Cards c = (Cards)other;
            return alternate == c.alternate && drawn == c.drawn &&
                    Objects.equals(seed, c.seed) && Arrays.equals(weights, c.weights);
        }

        @Override public int hashCode() {
            return Objects.hash(Arrays.hashCode(weights), alternate, seed, drawn);
        }
    }

    /** Exact Java game seed scrambling + 48-bit LCG jump, without global RNG. */
    private static final long MULT = 0x5DEECE66DL, ADD = 11L, MASK = (1L << 48) - 1;
    private static long scramble(long seed) {
        seed ^= seed >>> 32;
        seed *= 0xbea225f9eb34556dL;
        seed ^= seed >>> 29;
        seed *= 0xbea225f9eb34556dL;
        seed ^= seed >>> 32;
        seed *= 0xbea225f9eb34556dL;
        return seed ^ (seed >>> 29);
    }

    private static long advance(long state, long steps) {
        long mul = MULT, plus = ADD;
        while (steps != 0) {
            if ((steps & 1L) != 0) state = (state * mul + plus) & MASK;
            plus = plus * (mul + 1) & MASK;
            mul = mul * mul & MASK;
            steps >>>= 1;
        }
        return state;
    }

    private static float unit(long seed, int previousDraws) {
        long state = advance((scramble(seed) ^ MULT) & MASK, 2L * previousDraws + 1);
        return (state >>> 24) / 16777216f;
    }

    private static int pick(float[] weights, float sample) {
        float sum = 0;
        for (float weight : weights) sum += Math.max(0f, weight);
        if (sum <= 0) return -1;
        float target = sample * sum;
        sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += Math.max(0f, weights[i]);
            if (target < sum) return i;
        }
        return -1;
    }

    public static final class Draw {
        public final int slot; // -1 only for an exhausted unique deck
        public final Cards next;
        private Draw(int slot, Cards next) { this.slot = slot; this.next = next; }
    }

    /**
     * Select a class index, not equipment rolls. Mirrors Generator's seeded
     * per-category stream: one Java nextLong skipped per preceding draw, one
     * float for the current weighted selection. Empty unique decks never reset.
     */
    public static Draw draw(Cards current, float[] primary, float[] secondary, boolean unique) {
        if (current.seed == null || current.drawn == Integer.MAX_VALUE || primary.length != current.weights.length
                || (secondary != null && secondary.length != primary.length))
            throw new IllegalArgumentException("invalid seeded deck");
        float[] weights = current.weights();
        boolean alternate = current.alternate;
        float sample = unit(current.seed, current.drawn);
        int slot = pick(weights, sample);
        if (slot < 0 && !unique) {
            // Empty weights did not consume a float in the legacy Random.chances.
            if (secondary != null) alternate = !alternate;
            weights = checked(secondary != null && alternate ? secondary : primary);
            slot = pick(weights, sample);
            if (slot < 0) throw new IllegalStateException("empty renewable deck");
        }
        if (slot >= 0) weights[slot]--;
        return new Draw(slot, new Cards(weights, alternate, current.seed, current.drawn + 1));
    }

    private final float[] categories;
    private final Cards[] cards;
    public final boolean first;

    public RunDeck(boolean first, float[] categories, Cards[] cards) {
        if (categories.length != cards.length) throw new IllegalArgumentException("category length");
        this.first = first;
        this.categories = checked(categories);
        this.cards = cards.clone();
        for (Cards c : this.cards) Objects.requireNonNull(c, "category cards");
    }

    private static float[] checked(float[] weights) {
        float[] copy = weights.clone();
        for (float f : copy) if (!Float.isFinite(f) || f < 0)
            throw new IllegalArgumentException("invalid deck weight");
        return copy;
    }

    public float[] categories() { return categories.clone(); }
    public int size() { return cards.length; }
    public Cards cards(int index) { return cards[index]; }

    public RunDeck replacing(int index, Cards replacement) {
        Cards[] copy = cards.clone();
        copy[index] = Objects.requireNonNull(replacement);
        return new RunDeck(first, categories, copy);
    }

    /** Return a new snapshot with the globally shared unique-card state. */
    public RunDeck sharing(int index, RunDeck authoritative) {
        if (size() != authoritative.size()) throw new IllegalArgumentException("incompatible decks");
        Cards[] copy = cards.clone();
        copy[index] = authoritative.cards[index];
        return new RunDeck(first, categories, copy);
    }

    @Override public boolean equals(Object other) {
        if (!(other instanceof RunDeck)) return false;
        RunDeck d = (RunDeck)other;
        return first == d.first && Arrays.equals(categories, d.categories) && Arrays.equals(cards, d.cards);
    }

    @Override public int hashCode() {
        return Objects.hash(first, Arrays.hashCode(categories), Arrays.hashCode(cards));
    }
}
