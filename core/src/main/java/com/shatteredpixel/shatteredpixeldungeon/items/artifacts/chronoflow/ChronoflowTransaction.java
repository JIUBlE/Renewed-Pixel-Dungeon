package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

/**
 * Transaction coordinator for a stopped, detached world. The adapter owns the
 * actual game codec and the caller must keep input, actors and rendering frozen.
 * No success is published until the adapter validates the restored state.
 */
public final class ChronoflowTransaction {
    private ChronoflowTransaction() {}

    public interface World {
        default boolean readyToRestore() { return true; }
        byte[] capture() throws Exception;
        void restore(byte[] state) throws Exception;
        void validate() throws Exception;
    }

    /** Mutates only the newly restored world, never the old Java item instance. */
    public interface AfterRestore {
        void apply() throws Exception;
    }

    public enum Result { SUCCESS, INVALID_TARGET, NOT_READY, CAPTURE_FAILED, RESTORE_FAILED_RECOVERED }

    public static final class RecoveryFailure extends IllegalStateException {
        RecoveryFailure(Exception original, Exception recovery) {
            super("Rewind failed and recovery of the present also failed; do not resume play", original);
            addSuppressed(recovery);
        }
    }

    public static Result rewind(ChronoflowHistory history, ChronoflowHistory.Frame target,
                                World world, AfterRestore cost) {
        if (history == null || world == null || cost == null)
            throw new IllegalArgumentException("Missing transaction inputs");
        if (!history.contains(target)) return Result.INVALID_TARGET;
        if (!world.readyToRestore()) return Result.NOT_READY;
        final byte[] present;
        try {
            byte[] captured = world.capture();
            if (captured == null || captured.length == 0
                    || captured.length > ChronoflowHistory.DEFAULT_MAX_FRAME_BYTES) return Result.CAPTURE_FAILED;
            present = captured.clone();
        } catch (Exception e) {
            return Result.CAPTURE_FAILED;
        }
        try {
            world.restore(target.data());
            world.validate();
            cost.apply();
            world.validate();
            history.commit(target);
            return Result.SUCCESS;
        } catch (Exception failure) {
            try {
                world.restore(present);
                world.validate();
            } catch (Exception recovery) {
                throw new RecoveryFailure(failure, recovery);
            }
            return Result.RESTORE_FAILED_RECOVERED;
        }
    }
}
