package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.TimeStasis;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.plants.Swiftthistle;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.noosa.Game;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.DeviceCompat;
import com.watabou.utils.Random;

/**
 * Experimental manual interaction controller. No death, curse or drop hooks.
 * Only explicitly opted-in debug sessions may exercise world replacement.
 * The record lives outside the serialized watch, so a failed restoration can
 * rebind it to the reconstructed present without granting free charge.
 */
public final class ChronoflowManual {
    private ChronoflowManual() {}

    private static volatile Session session;
    private static volatile boolean pending;

    private static final class Session {
        Hero hero;
        Level level;
        ChronoflowPocketWatch watch;
        final Dungeon.ChronoflowWorld world;
        final ChronoflowManualRecord record = new ChronoflowManualRecord();
        final boolean sealed;
        ChronoflowReplay.Tape tape;
        RecordDisplay display;
        double displayElapsed = Double.NaN;
        Session(Hero hero, ChronoflowPocketWatch watch) {
            this.hero = hero;
            this.level = Dungeon.level;
            this.watch = watch;
            this.world = new Dungeon.ChronoflowWorld();
            this.sealed = level.locked;
        }
    }

    public static boolean enabled() {
        return DeviceCompat.isDebug() && Boolean.getBoolean("chronoflow.playtest");
    }

    public static boolean timeConflict(Hero hero) {
        return hero != null && (hero.buff(TimekeepersHourglass.timeFreeze.class) != null
                || hero.buff(TimekeepersHourglass.timeStasis.class) != null
                || hero.buff(Swiftthistle.TimeBubble.class) != null
                || hero.buff(TimeStasis.class) != null);
    }

    public static synchronized boolean isRecording(ChronoflowPocketWatch watch) {
        return session != null && session.watch == watch && session.record.active();
    }

    /** Read-only UI projection of the already-existing session clock. */
    public static final class RecordDisplay {
        public final int turns;
        public final float fade;
        private RecordDisplay(int turns, float fade) {
            this.turns = turns;
            this.fade = fade;
        }
    }

    private static final RecordDisplay INACTIVE_DISPLAY = new RecordDisplay(-1, 0f);

    /** Negative turns hide the icon; zero is still the inclusive last usable instant. */
    public static synchronized RecordDisplay recordDisplay(com.shatteredpixel.shatteredpixeldungeon.actors.Char hero) {
        Session s = session;
        if (pending || ChronoflowBlessing.pending() || ChronoflowCurse.pending()
                || s == null || s.hero != hero || !s.record.active()
                || Dungeon.level != s.level || s.level.locked != s.sealed) return INACTIVE_DISPLAY;
        double elapsed = Dungeon.ChronoflowWorld.time() - s.record.anchorTime();
        if (elapsed < 0 || ChronoflowRules.expired(elapsed, s.record.limit())) return INACTIVE_DISPLAY;
        if (s.display == null || s.displayElapsed != elapsed) {
            s.displayElapsed = elapsed;
            s.display = new RecordDisplay(Math.max(0, (int)Math.ceil(s.record.limit() - elapsed - 1e-9)),
                    (float)Math.min(1d, Math.max(0d, elapsed/s.record.limit())));
        }
        return s.display;
    }

    public static int remainingRecordTurns(com.shatteredpixel.shatteredpixeldungeon.actors.Char hero) {
        return recordDisplay(hero).turns;
    }

    public static synchronized boolean blocksOtherTimeAbility() {
        return pending || (ChronoflowBlessing.pending() || ChronoflowCurse.pending()) || GameScene.chronoflowReplayActive() || (session != null && session.record.active());
    }

    public static synchronized boolean rewinding() { return pending || (ChronoflowBlessing.pending() || ChronoflowCurse.pending()) || GameScene.chronoflowReplayActive(); }

    private static void log(String key) { GLog.p(Messages.get(ChronoflowPocketWatch.class, key)); }

    private static boolean immune(Hero hero) { return hero.buff(MagicImmune.class) != null; }

    private static boolean usable(Hero hero, ChronoflowPocketWatch watch) {
        return enabled() && hero == Dungeon.hero && hero != null && hero.isAlive()
                && watch.isEquipped(hero) && !watch.cursed && !immune(hero) && !timeConflict(hero)
                && GameScene.chronoflowCanInteract();
    }

    private static void explainBlocked(Hero hero, ChronoflowPocketWatch watch) {
        if (watch.cursed) log("blocked_cursed");
        else if (timeConflict(hero) || pending) log("time_conflict");
        else if (hero != null && !watch.isEquipped(hero)) log("need_equipped");
        else log("unavailable");
    }

    public static synchronized void start(Hero hero, ChronoflowPocketWatch watch) {
        if (!usable(hero, watch) || pending || session != null) {
            explainBlocked(hero, watch);
            return;
        }
        if (watch.chargePercent() != ChronoflowRules.FULL_CHARGE) { log("need_full"); return; }
        try {
            Session s = new Session(hero, watch);
            double time = Dungeon.ChronoflowWorld.time();
            byte[] state = s.world.capture();
            if (!s.record.start(time, watch.level(), Dungeon.bossLevel() && Dungeon.branch == 0 && s.sealed,
                    true, false, false, false, watch.chargePercent(), state)) {
                log("snapshot_failed");
                return;
            }
            s.tape = new ChronoflowReplay.Tape(time);
            session = s;
            log("record_started");
            watch.refreshChronoflowDisplay();
            Sample.INSTANCE.play(Assets.Sounds.CHRONOFLOW_RECORD);
        } catch (Exception e) {
            ShatteredPixelDungeon.reportException(e);
            log("snapshot_failed");
        }
    }

    /** Safe actor tick. No game time is spent by this bookkeeping. */
    public static synchronized void tick() {
        Session s = session;
        if (pending || (ChronoflowBlessing.pending() || ChronoflowCurse.pending()) || s == null || !s.record.active()) return;
        if (Dungeon.hero != s.hero || Dungeon.level != s.level) { interrupt("floor_boundary"); return; }
        if (s.level.locked != s.sealed) {
            interrupt(Dungeon.bossLevel() && Dungeon.branch == 0
                    ? (s.level.locked ? "boss_start" : "boss_end") : "record_cancelled");
            return;
        }
        if (!s.hero.isAlive() || !s.watch.isEquipped(s.hero) || s.watch.cursed || immune(s.hero)
                || timeConflict(s.hero)) { interrupt("record_cancelled"); return; }
        double now = Dungeon.ChronoflowWorld.time();
        if (now < s.record.anchorTime()) { interrupt("record_cancelled"); return; }
        ChronoflowRecording.Event event = s.record.advance(now);
        if (event == ChronoflowRecording.Event.EXPIRED) {
            session = null;
            s.tape.clear();
            s.watch.consumeChronoflowCharge(event.chargeCost());
            log("record_expired");
        }
    }

    /** Manual rewind always returns to the pinned anchor. Re-serializing
     * every intermediate world was redundant, expensive and never used by
     * the transaction. Only the optional lightweight visual tape advances. */
    public static synchronized void stableFrame() {
        if (!pending && session != null && GameScene.chronoflowCanInteract()) tick();
    }

    /** Render-only history; never wait on the actor's record bookkeeping. */
    public static void visualFrame(boolean stable) {
        Session s = session;
        if (!pending && s != null && s.record.active())
            s.tape.capture(Dungeon.ChronoflowWorld.time(), stable);
    }

    public static synchronized int visualFrameCount() {
        return session == null ? 0 : session.tape.size();
    }

    public static synchronized long visualFrameBytes() {
        return session == null ? 0 : session.tape.bytes();
    }

    public static synchronized void cancel(Hero hero, ChronoflowPocketWatch watch) {
        if (!usable(hero, watch) || pending) { explainBlocked(hero, watch); return; }
        tick();
        if (isRecording(watch)) interrupt("record_cancelled");
    }

    public static synchronized void interruptWatch(ChronoflowPocketWatch watch) {
        if (isRecording(watch) && !pending) interrupt("record_cancelled");
    }

    /** Called BEFORE a floor/boss/exit save, including non-main-floor transitions. */
    public static synchronized void boundary(String message) {
        ChronoflowBlessing.boundary(message);
        ChronoflowCurse.clearHistory();
        if (session != null) interrupt(message);
    }

    private static void interrupt(String message) {
        Session s = session;
        session = null;
        if (s == null) return;
        s.tape.clear();
        ChronoflowRecording.Event event = s.record.interrupt();
        if (event.chargeCost() > 0) {
            s.watch.consumeChronoflowCharge(event.chargeCost());
            log(message);
        }
    }

    /** A fresh run or disk load must never resurrect a session-only anchor. */
    public static synchronized void reset() {
        if (session != null) session.tape.clear();
        session = null; pending = false;
        ChronoflowBlessing.reset();
        ChronoflowCurse.resetSession();
    }

    /** A successful lethal rollback consumes full energy once, not an extra
     * manual-record interruption cost. Old object references cannot survive. */
    public static synchronized void discardAfterAutomaticRewind() {
        if (session != null) session.tape.clear();
        session = null;
    }

    public static synchronized void rewind(Hero hero, ChronoflowPocketWatch watch) {
        if (!usable(hero, watch) || pending) { explainBlocked(hero, watch); return; }
        tick();
        final Session s = session;
        if (s == null || s.watch != watch
                || !s.record.canRewind(Dungeon.ChronoflowWorld.time(), true, false, false, false)) return;
        // Back up the present while the old scene is intact and before any
        // actor/sprite detachment. The parked actor cannot advance.
        final double rewoundTurns = Dungeon.ChronoflowWorld.time() - s.record.anchorTime();
        final byte[] present;
        try { present = s.world.capture(); }
        catch (Exception e) { ShatteredPixelDungeon.reportException(e); log("snapshot_failed"); return; }
        pending = true;
        boolean accepted;
        try {
            accepted = GameScene.requestChronoflowRebuild(new Game.SceneChangeCallback() {
            private ChronoflowTransaction.Result result = ChronoflowTransaction.Result.NOT_READY;
            private boolean attempted;
            private long[] rng;
            @Override public void beforeCreate() {
                synchronized (ChronoflowManual.class) {
                    if (session == s && s.record.active()) {
                        attempted = true;
                        ChronoflowTransaction.World detached = new ChronoflowTransaction.World() {
                            public boolean readyToRestore() { return s.world.readyToRestore(); }
                            public byte[] capture() { return present.clone(); }
                            public void restore(byte[] state) throws Exception { s.world.restore(state); }
                            public void validate() throws Exception { s.world.validate(); }
                        };
                        result = s.record.rewind(detached, () -> {
                            ChronoflowPocketWatch restored = equippedWatch(Dungeon.hero);
                            if (restored == null || restored.cursed || restored.chargePercent() != ChronoflowRules.FULL_CHARGE)
                                throw new IllegalStateException("Restored anchor has no usable fully charged watch");
                            restored.consumeChronoflowCharge(ChronoflowRules.SUCCESS_COST);
                        });
                        if (result == ChronoflowTransaction.Result.SUCCESS) { session = null; ChronoflowBlessing.clearHistory(); ChronoflowCurse.clearHistory(); }
                        else if (result == ChronoflowTransaction.Result.RESTORE_FAILED_RECOVERED) {
                            // The current-world backup was reconstructed, so reference the new objects.
                            s.hero = Dungeon.hero;
                            s.level = Dungeon.level;
                            s.watch = equippedWatch(s.hero);
                            if (s.watch == null) { s.tape.clear(); session = null; }
                        }
                    }
                    rng = Random.captureState();
                }
            }
            @Override public void afterCreate() {
                synchronized (ChronoflowManual.class) {
                    try {
                        if (rng != null) Random.restoreState(rng);
                        if (result == ChronoflowTransaction.Result.SUCCESS) {
                            log("rewound");
                            GameScene.playChronoflowReplay(s.tape, rewoundTurns, false);
                        }
                        else if (attempted) log("snapshot_failed");
                    } finally { pending = false; }
                }
            }
            });
        } catch (RuntimeException e) {
            pending = false;
            ShatteredPixelDungeon.reportException(e);
            log("snapshot_failed");
            return;
        }
        if (!accepted) { pending = false; log("unavailable"); }
    }

    private static ChronoflowPocketWatch equippedWatch(Hero hero) {
        if (hero == null) return null;
        if (hero.belongings.artifact() instanceof ChronoflowPocketWatch)
            return (ChronoflowPocketWatch) hero.belongings.artifact();
        if (hero.belongings.misc() instanceof ChronoflowPocketWatch)
            return (ChronoflowPocketWatch) hero.belongings.misc();
        return null;
    }
}
