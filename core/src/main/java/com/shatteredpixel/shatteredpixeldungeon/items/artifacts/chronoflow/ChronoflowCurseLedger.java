package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

/**
 * Run-owned, non-rewindable clock and independent RNG. Only disk saves store
 * this ledger; game-world snapshots never contain it. All times are standard
 * actor time, not real-world time. No calls to the game's Random.
 */
public final class ChronoflowCurseLedger {
    private static final long STEP = 0x9E3779B97F4A7C15L;
    private long state;
    private double cooldown, opportunity;
    private double last = Double.NaN;

    public ChronoflowCurseLedger(long seed) { state = seed ^ 0x4348524F4E4F464CL; }

    public long state() { return state; }
    public double cooldown() { return cooldown; }
    public double opportunity() { return opportunity; }

    public void restore(long state, double cooldown, double opportunity) {
        if (!Double.isFinite(cooldown) || cooldown < 0 || cooldown > ChronoflowRules.CURSE_COOLDOWN
                || !Double.isFinite(opportunity) || opportunity < 0 || opportunity > 1)
            throw new IllegalArgumentException("Invalid curse ledger");
        this.state = state;
        this.cooldown = cooldown;
        this.opportunity = cooldown > 0 ? 0 : opportunity;
        last = Double.NaN;
    }

    /** A restored timeline is a new starting point, never negative elapsed time. */
    public void rebase(double time) { last = time; }

    public void advance(double time) {
        if (!Double.isFinite(time)) return;
        if (Double.isFinite(last) && time >= last) {
            double elapsed = time - last;
            if (cooldown > 0) {
                double remaining = cooldown - elapsed;
                if (remaining <= 1e-9) {
                    cooldown = 0;
                    // The gate at the end of the 30-turn interval may roll.
                    opportunity = 1;
                } else {
                    cooldown = remaining;
                    opportunity = 0;
                }
            } else {
                // Missed gates do not batch-roll after a long unavailable interval.
                opportunity = Math.min(1, opportunity + elapsed);
            }
        }
        last = time;
    }

    /** One eligible standard-turn opportunity, at most once per gate, no backlog. */
    public int poll(boolean eligible) {
        if (!eligible) { opportunity = 0; return 0; }
        if (cooldown > 0 || opportunity < 1 - 1e-9) return 0;
        opportunity = 0;
        double roll = (nextLong() >>> 11) * 0x1.0p-53;
        if (!ChronoflowRules.curseTriggered(roll)) return 0;
        int index;
        // Rejection avoids modulo bias (2^31 isn't a multiple of five).
        int bits;
        do {
            bits = (int)(nextLong() >>> 33);
            index = bits % ChronoflowRules.CURSE_MAX_REWIND;
        } while (bits - index + (ChronoflowRules.CURSE_MAX_REWIND - 1) < 0);
        return ChronoflowRules.curseRewindLength(index);
    }

    /** Consume the event before any world substitution, not on the old item. */
    public void triggered() {
        cooldown = ChronoflowRules.CURSE_COOLDOWN;
        opportunity = 0;
    }

    private long nextLong() {
        long z = (state += STEP);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
