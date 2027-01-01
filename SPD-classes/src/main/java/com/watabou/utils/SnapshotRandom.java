package com.watabou.utils;

/**
 * java.util.Random-compatible 48-bit generator with explicit portable state.
 * No reflection, Java object serialization, or platform-specific private fields.
 */
final class SnapshotRandom extends java.util.Random {
    private static final long serialVersionUID = 1L;
    private static final long MULT = 0x5DEECE66DL, ADD = 0xBL, MASK = (1L << 48) - 1;
    private long state;
    private boolean hasGaussian;
    private double gaussian;

    SnapshotRandom() { this(new java.util.Random().nextLong()); }
    SnapshotRandom(long seed) { super(0L); setSeed(seed); }

    @Override public synchronized void setSeed(long seed) {
        state = (seed ^ MULT) & MASK;
        hasGaussian = false;
        gaussian = 0;
    }

    @Override protected synchronized int next(int bits) {
        state = (state * MULT + ADD) & MASK;
        return (int)(state >>> (48 - bits));
    }

    @Override public synchronized double nextGaussian() {
        if (hasGaussian) {
            hasGaussian = false;
            return gaussian;
        }
        double x, y, radius;
        do {
            x = 2 * nextDouble() - 1;
            y = 2 * nextDouble() - 1;
            radius = x*x + y*y;
        } while (radius >= 1 || radius == 0);
        double scale = StrictMath.sqrt(-2 * StrictMath.log(radius) / radius);
        gaussian = y * scale;
        hasGaussian = true;
        return x * scale;
    }

    synchronized long[] snapshot() {
        return new long[]{state, hasGaussian ? 1 : 0, Double.doubleToLongBits(gaussian)};
    }

    static SnapshotRandom fromSnapshot(long state, long cached, long gaussianBits) {
        if ((state & ~MASK) != 0 || (cached != 0 && cached != 1)
                || !Double.isFinite(Double.longBitsToDouble(gaussianBits))) {
            throw new IllegalArgumentException("Invalid PRNG state");
        }
        SnapshotRandom random = new SnapshotRandom(0);
        random.state = state;
        random.hasGaussian = cached == 1;
        random.gaussian = Double.longBitsToDouble(gaussianBits);
        return random;
    }
}
