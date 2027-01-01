package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bounded, session-only history of immutable world snapshots. All time values
 * refer to standard game time, not input counts. Only one game thread owns it.
 */
public final class ChronoflowHistory {
    public static final int MAX_TURNS = 15;
    public static final int DEFAULT_MAX_FRAMES = 128;
    public static final int DEFAULT_MAX_BYTES = 32 * 1024 * 1024;
    public static final int DEFAULT_MAX_FRAME_BYTES = 4 * 1024 * 1024;

    public static final class Frame {
        private final long epoch;
        private final double time;
        private final byte[] data;

        private Frame(long epoch, double time, byte[] data) {
            this.epoch = epoch;
            this.time = time;
            this.data = data.clone();
        }

        public long epoch() { return epoch; }
        public double time() { return time; }
        public byte[] data() { return data.clone(); }
        public int bytes() { return data.length; }
    }

    private final int maxFrames, maxBytes, maxFrameBytes, maxTurns;
    private final ArrayDeque<Frame> frames = new ArrayDeque<>();
    private long epoch;
    private long bytes;
    private Frame anchor;
    private double latest = Double.NEGATIVE_INFINITY;

    public ChronoflowHistory() {
        this(DEFAULT_MAX_FRAMES, DEFAULT_MAX_BYTES, DEFAULT_MAX_FRAME_BYTES);
    }

    public ChronoflowHistory(int maxFrames, int maxBytes, int maxFrameBytes) {
        this(maxFrames, maxBytes, maxFrameBytes, MAX_TURNS);
    }

    public ChronoflowHistory(int maxFrames, int maxBytes, int maxFrameBytes, int maxTurns) {
        if (maxFrames < 1 || maxBytes < 1 || maxFrameBytes < 1 || maxFrameBytes > maxBytes
                || maxTurns < 1 || maxTurns > MAX_TURNS)
            throw new IllegalArgumentException("Invalid snapshot budget");
        this.maxFrames = maxFrames;
        this.maxBytes = maxBytes;
        this.maxFrameBytes = maxFrameBytes;
        this.maxTurns = maxTurns;
    }

    public long epoch() { return epoch; }
    public int size() { return frames.size(); }
    public long bytes() { return bytes + (anchor == null || frames.contains(anchor) ? 0L : anchor.bytes()); }

    /** Every floor transition and boss start/end, including a return to the same floor. */
    public void boundary() {
        if (epoch == Long.MAX_VALUE) throw new IllegalStateException("Epoch overflow");
        epoch++;
        clear();
    }

    private void clear() {
        frames.clear();
        bytes = 0;
        anchor = null;
        latest = Double.NEGATIVE_INFINITY;
    }

    /** At a stable world checkpoint. Duplicate times retain the latest rolling state. */
    public Frame append(double time, byte[] data) {
        if (!Double.isFinite(time) || time < latest || data == null
                || data.length == 0 || data.length > maxFrameBytes) {
            throw new IllegalArgumentException("Invalid or oversized world checkpoint");
        }
        if (anchor != null && (long)anchor.bytes() + data.length > maxBytes)
            throw new IllegalArgumentException("Checkpoint cannot fit beside pinned anchor");
        Frame f = new Frame(epoch, time, data);
        if (!frames.isEmpty() && frames.peekLast().time == time) removeLast();
        frames.addLast(f);
        bytes += f.bytes();
        latest = time;
        trim(time);
        return f;
    }

    /** A manually selected instant is retained even under rolling-history memory pressure. */
    public void pin(Frame frame) {
        if (frame == null || !frames.contains(frame) || frame.epoch != epoch)
            throw new IllegalArgumentException("Not a current checkpoint");
        anchor = frame;
        trim(latest);
    }

    public Frame anchor() { return anchor; }
    public void unpin() { anchor = null; }

    private void trim(double time) {
        while (!frames.isEmpty() && (frames.size() > maxFrames || bytes() > maxBytes
                || frames.peekFirst().time < time - maxTurns)) {
            Frame oldest = frames.removeFirst();
            bytes -= oldest.bytes();
        }
    }

    private void removeLast() { bytes -= frames.removeLast().bytes(); }

    /** For death/curse, choose the first available point at or after the requested
     * cutoff, never more than the requested standard turns and never current time.
     * On a fresh boundary, this clamps to the earliest valid snapshot. */
    public Frame back(double now, int turns) {
        if (!Double.isFinite(now) || now < latest || turns < 1 || turns > MAX_TURNS)
            throw new IllegalArgumentException("Invalid rewind request");
        for (Frame f : frames) {
            if (f.time >= now - turns && f.time < now) return f;
        }
        return null;
    }

    /** Exact timestamp lookup for inspecting the captured checkpoint. */
    public Frame checkpointAt(double time) {
        for (Frame frame : frames) if (frame.time == time) return frame;
        return null;
    }

    public boolean contains(Frame f) {
        return f != null && f.epoch == epoch && (f == anchor || frames.contains(f));
    }

    /** The scene can use these immutable checkpoints, newest first, for reverse playback. */
    public List<Frame> reverseTo(Frame target) {
        if (!contains(target)) throw new IllegalArgumentException("Invalid rewind target");
        ArrayList<Frame> result = new ArrayList<>();
        for (java.util.Iterator<Frame> it = frames.descendingIterator(); it.hasNext();) {
            Frame f = it.next();
            if (f.time > target.time || (f.time == target.time && f != target)) result.add(f);
            else break;
        }
        result.add(target);
        return Collections.unmodifiableList(result);
    }

    /** Commit only after world restore, non-rewindable cost and validation all succeed. */
    public void commit(Frame target) {
        if (!contains(target)) throw new IllegalArgumentException("Invalid rewind target");
        while (!frames.isEmpty() && frames.peekLast().time >= target.time) removeLast();
        // Do not retain the pre-cost target as an eligible future rolling frame.
        anchor = null;
        latest = target.time;
    }
}
