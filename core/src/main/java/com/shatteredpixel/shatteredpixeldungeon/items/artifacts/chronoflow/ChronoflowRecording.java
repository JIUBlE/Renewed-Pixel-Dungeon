package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

/**
 * Lifecycle of one manually created anchor. World snapshots are deliberately
 * external. Only the adapter may restore the world; it commits the success cost
 * after restoration has actually completed. An epoch changes on each floor or
 * boss boundary so an old record can never cross that boundary.
 */
public final class ChronoflowRecording {
    public enum Event {
        NONE(0), LAST_TURN_WARNING(0), EXPIRED(ChronoflowRules.INTERRUPTION_COST),
        INTERRUPTED(ChronoflowRules.INTERRUPTION_COST), REWOUND(ChronoflowRules.SUCCESS_COST);

        private final int chargeCost;
        Event(int chargeCost) { this.chargeCost = chargeCost; }
        public int chargeCost() { return chargeCost; }
    }

    private boolean active;
    private double anchorTime;
    private int limit;
    private long epoch;
    private boolean warned;

    public boolean start(double time, long timelineEpoch, int level, boolean bossActive,
                         boolean equipped, boolean cursed, boolean timeConflict,
                         boolean magicImmune, int chargePercent) {
        if (!Double.isFinite(time)) throw new IllegalArgumentException("Invalid time");
        if (!ChronoflowRules.canStartRecording(equipped, cursed, timeConflict,
                magicImmune, chargePercent, active)) return false;
        limit = ChronoflowRules.recordLimit(level, bossActive);
        anchorTime = time;
        epoch = timelineEpoch;
        warned = false;
        active = true;
        return true;
    }

    public boolean active() { return active; }

    public double anchorTime() {
        if (!active) throw new IllegalStateException("No active record");
        return anchorTime;
    }

    public int limit() { return active ? limit : 0; }

    /** Call after standard game time advances, before handling a subsequent player action. */
    public Event advance(double time, long timelineEpoch) {
        if (!active) return Event.NONE;
        if (timelineEpoch != epoch) return interrupt();
        double elapsed = elapsed(time);
        if (ChronoflowRules.expired(elapsed, limit)) {
            active = false;
            return Event.EXPIRED;
        }
        if (!warned && elapsed >= limit - 1 && elapsed < limit) {
            warned = true;
            return Event.LAST_TURN_WARNING;
        }
        return Event.NONE;
    }

    /** Validate before asking the snapshot engine to restore the saved anchor. */
    public boolean canRewind(double time, long timelineEpoch, boolean equipped,
                             boolean cursed, boolean timeConflict, boolean magicImmune) {
        return active && timelineEpoch == epoch
                && ChronoflowRules.canUseActive(equipped, cursed, timeConflict, magicImmune)
                && !ChronoflowRules.expired(elapsed(time), limit);
    }

    public Event interrupt() {
        if (!active) return Event.NONE;
        active = false;
        return Event.INTERRUPTED;
    }

    /** Call once only after a verified successful world restoration. */
    public Event commitSuccessfulRewind() {
        if (!active) return Event.NONE;
        active = false;
        return Event.REWOUND;
    }

    private double elapsed(double time) {
        if (!Double.isFinite(time) || time < anchorTime) {
            throw new IllegalArgumentException("Time precedes active anchor");
        }
        return time - anchorTime;
    }
}
