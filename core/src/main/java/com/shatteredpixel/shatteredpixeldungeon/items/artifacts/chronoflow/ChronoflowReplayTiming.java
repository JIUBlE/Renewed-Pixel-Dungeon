package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

/** Visual timing only. Actual rewound turns, never artifact level or wall-clock recording length. */
public final class ChronoflowReplayTiming {
    private ChronoflowReplayTiming() {}
    public static final long MIN_NANOS = 180_000_000L;
    public static final long MAX_NANOS = 1_800_000_000L;
    public static final long TARGET_FRAME_NANOS = 40_000_000L; // 25 distinct historical images/sec
    public static final long GPU_SAMPLE_NANOS = 30_000_000L;

    public static long curveNanos(double turns, boolean cursed) {
        double fraction = Double.isFinite(turns) ? Math.max(0d, Math.min(15d, turns))/15d : 0d;
        long curved = Math.round(220_000_000d + 1_580_000_000d*Math.pow(fraction, .72d));
        return cursed ? Math.min(curved, 950_000_000L) : curved;
    }

    public static long durationNanos(double turns, int frames, boolean cursed) {
        if (frames <= 0) return 0;
        long densityLimit = Math.max(MIN_NANOS, (frames-1L)*TARGET_FRAME_NANOS + 40_000_000L);
        return Math.min(curveNanos(turns, cursed), densityLimit);
    }

    /** Mild acceleration/deceleration, not a long static hold at either end. */
    public static int frameIndex(long elapsed, long duration, int frames) {
        if (frames <= 1 || duration <= 0) return 0;
        double p = Math.max(0d, Math.min(1d, elapsed/(double)duration));
        double eased = .88d*p + .12d*p*p*(3d-2d*p);
        return frames-1-(int)Math.round(eased*(frames-1));
    }
}
