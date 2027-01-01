package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

/** One session-only manual record. The game's controller owns the stable checkpoints. */
public final class ChronoflowManualRecord {
    private final ChronoflowHistory history = new ChronoflowHistory();
    private final ChronoflowRecording recording = new ChronoflowRecording();

    public boolean start(double time, int level, boolean boss, boolean equipped, boolean cursed,
                         boolean conflict, boolean magicImmune, int charge, byte[] snapshot) {
        if (!recording.start(time, history.epoch(), level, boss, equipped, cursed,
                conflict, magicImmune, charge)) return false;
        try {
            history.pin(history.append(time, snapshot));
            return true;
        } catch (RuntimeException e) {
            // Capture/allocation failure is not a successfully started record.
            recording.interrupt();
            history.boundary();
            return false;
        }
    }

    public boolean active() { return recording.active(); }
    public double anchorTime() { return recording.anchorTime(); }
    public int limit() { return recording.limit(); }

    public ChronoflowRecording.Event advance(double time) {
        ChronoflowRecording.Event event = recording.advance(time, history.epoch());
        if (event == ChronoflowRecording.Event.EXPIRED) history.boundary();
        return event;
    }

    public void checkpoint(double time, byte[] snapshot) {
        if (recording.active()) history.append(time, snapshot);
    }

    public boolean canRewind(double time, boolean equipped, boolean cursed,
                             boolean conflict, boolean magicImmune) {
        return recording.canRewind(time, history.epoch(), equipped, cursed, conflict, magicImmune);
    }

    public ChronoflowRecording.Event interrupt() {
        ChronoflowRecording.Event event = recording.interrupt();
        history.boundary();
        return event;
    }

    /** Validation and the restored watch's energy charge are part of the transaction. */
    public ChronoflowTransaction.Result rewind(ChronoflowTransaction.World world,
                                               ChronoflowTransaction.AfterRestore cost) {
        if (!recording.active()) return ChronoflowTransaction.Result.INVALID_TARGET;
        ChronoflowTransaction.Result result = ChronoflowTransaction.rewind(history, history.anchor(), world, cost);
        if (result == ChronoflowTransaction.Result.SUCCESS) {
            recording.commitSuccessfulRewind();
            history.boundary();
        }
        return result;
    }
}
