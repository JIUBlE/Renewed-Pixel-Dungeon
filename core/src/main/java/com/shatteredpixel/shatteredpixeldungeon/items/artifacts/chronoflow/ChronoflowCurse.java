package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.Random;

import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Cursed watch rolls only at safe gameplay gates; all world changes are transactional. */
public final class ChronoflowCurse {
    private ChronoflowCurse() {}
    private static final String KEY = "chronoflow_curse_ledger";
    private static ChronoflowCurseLedger ledger = new ChronoflowCurseLedger(0);
    private static volatile History history;
    private static volatile Request request;

    private static final class History {
        final Hero hero;
        final Level level;
        final ChronoflowPocketWatch watch;
        final Dungeon.ChronoflowWorld world = new Dungeon.ChronoflowWorld();
        final ChronoflowHistory frames = new ChronoflowHistory(32, 8*1024*1024,
                ChronoflowHistory.DEFAULT_MAX_FRAME_BYTES, ChronoflowRules.CURSE_REWIND_TURNS);
        final ChronoflowReplay.Tape tape = new ChronoflowReplay.Tape(ChronoflowRules.CURSE_REWIND_TURNS);
        double last = Double.NEGATIVE_INFINITY;
        History(Hero hero, ChronoflowPocketWatch watch) {
            this.hero = hero; this.level = Dungeon.level; this.watch = watch;
        }
        boolean matches(Hero h, ChronoflowPocketWatch w) {
            return h == hero && level == Dungeon.level && !level.locked && w == watch;
        }
        void clear() { frames.boundary(); tape.clear(); }
    }

    private static final class Request {
        final History history;
        final ChronoflowHistory.Frame target;
        final int turns;
        final double now;
        boolean scheduled;
        Request(History history, ChronoflowHistory.Frame target, int turns, double now) {
            this.history = history; this.target = target; this.turns = turns; this.now = now;
        }
    }

    public static boolean pending() { return request != null; }
    public static synchronized int checkpointCount() { return history == null ? 0 : history.frames.size(); }
    public static synchronized boolean hasVisualCheckpoint(double time) {
        return history != null && history.tape.hasStableFrame(time);
    }
    /** Debug inspection reads the exact snapshot RNG, not a later rendered frame's stream. */
    public static synchronized long[] checkpointRandomState(double time) throws IOException {
        ChronoflowHistory.Frame frame = history == null ? null : history.frames.checkpointAt(time);
        if (frame == null) return null;
        return Bundle.read(new ByteArrayInputStream(frame.data())).getLongArray("rng");
    }
    public static synchronized double cooldownRemaining() { return ledger.cooldown(); }
    public static synchronized long randomState() { return ledger.state(); }
    public static synchronized double pendingTargetTime() { return request == null ? Double.NaN : request.target.time(); }
    public static synchronized int pendingRequestedTurns() { return request == null ? 0 : request.turns; }

    public static synchronized void clearHistory() {
        if (history != null) history.clear();
        history = null;
    }

    public static synchronized void resetSession() {
        clearHistory();
        request = null;
    }

    public static synchronized void newRun(long seed) {
        resetSession();
        ledger = new ChronoflowCurseLedger(seed);
    }

    /** Disk persistence only; never call from the common snapshot serializer. */
    public static synchronized void storeLedger(Bundle run) {
        Bundle data = new Bundle();
        data.put("state", ledger.state());
        data.put("cooldown", (float)ledger.cooldown());
        data.put("opportunity", (float)ledger.opportunity());
        run.put(KEY, data);
    }

    public static synchronized void loadLedger(Bundle run, long seed) {
        newRun(seed);
        if (!run.contains(KEY)) return; // pre-feature saves
        Bundle data = run.getBundle(KEY);
        if (!data.isNull()) ledger.restore(data.getLong("state"), data.getFloat("cooldown"),
                data.getFloat("opportunity"));
    }

    public static synchronized void advance(double time) {
        if (ChronoflowManual.enabled()) ledger.advance(time);
    }

    /** Called after any in-memory restoration, including manual/blessed rewind. */
    public static synchronized void rebase(double time) { ledger.rebase(time); }

    private static ChronoflowPocketWatch equipped(Hero h) {
        if (h == null) return null;
        if (h.belongings.artifact() instanceof ChronoflowPocketWatch)
            return (ChronoflowPocketWatch)h.belongings.artifact();
        if (h.belongings.misc() instanceof ChronoflowPocketWatch)
            return (ChronoflowPocketWatch)h.belongings.misc();
        return null;
    }

    private static boolean eligible(Hero h, ChronoflowPocketWatch w) {
        return h != null && h.isAlive() && Dungeon.level != null && !Dungeon.level.locked
                && w != null && w.isEquipped(h) && w.cursed
                && h.buff(MagicImmune.class) == null && !ChronoflowManual.timeConflict(h);
    }

    /**
     * Stable input gate or safe pre-action hero turn. Returns true if the actor
     * must stop before performing the next action. Fast actions cannot reroll
     * the same opportunity; skipped/unsafe turns do not cause catch-up rolls.
     */
    public static synchronized boolean checkpoint(boolean automaticTurn) {
        if (!ChronoflowManual.enabled() || pending() || ChronoflowBlessing.pending()
                || !GameScene.chronoflowDeathContext()) return pending();
        Hero hero = Dungeon.hero;
        ChronoflowPocketWatch watch = equipped(hero);
        if (!eligible(hero, watch)) {
            clearHistory();
            ledger.poll(false);
            return false;
        }
        if (!automaticTurn && !GameScene.chronoflowCanInteract()) return false;
        if (automaticTurn && (!Actor.chronoflowHeroTurn() || hero.paralysed > 0
                || hero.sprite == null || hero.sprite.isMoving || hero.attackTarget() != null)) return false;
        if (history == null || !history.matches(hero, watch)) {
            clearHistory();
            history = new History(hero, watch);
        }
        History h = history;
        double now = Dungeon.ChronoflowWorld.time();
        ledger.advance(now);
        if (now < h.last) { clearHistory(); return false; }
        if (now != h.last && (!automaticTurn || now-h.last >= 1d)) {
            h.last = now;
            try {
                h.frames.append(now, automaticTurn ? h.world.captureHeroTurn() : h.world.capture());
            } catch (Exception ignored) {
                // Transient/unserializable state isn't a rewind target.
            }
        }

        ChronoflowHistory.Frame oldest = h.frames.back(now, ChronoflowRules.CURSE_REWIND_TURNS);
        boolean valid = oldest != null && now-oldest.time() >= 1d-1e-6;
        int length = ledger.poll(ChronoflowRules.curseEligible(true, watch.cursed,
                false, false, valid, ledger.cooldown()));
        if (length == 0) return false;
        ChronoflowHistory.Frame target = h.frames.back(now, length);
        if (target == null || now-target.time() < 1d-1e-6) return false; // no full-turn target within the curse window
        // Retain the fixed rewind length and full cooldown even if a
        // requested restore fails. No retries on the same random event.
        ledger.triggered();
        request = new Request(h, target, length, now);
        if (automaticTurn) hero.busy();
        return true;
    }

    public static void visualFrame(boolean stable) {
        History h = history;
        if (h != null && !pending() && h.matches(Dungeon.hero, equipped(Dungeon.hero)))
            h.tape.capture(Dungeon.ChronoflowWorld.time(), stable);
    }

    /** Render thread only, after the originating actor has stopped and parked. */
    public static void finishPending() {
        final Request r = request;
        if (r == null || r.scheduled || !GameScene.stopChronoflowDeathActor()) return;
        if (!r.history.matches(Dungeon.hero, equipped(Dungeon.hero))
                || !r.history.frames.contains(r.target) || !eligible(Dungeon.hero, equipped(Dungeon.hero))) {
            recoverGate(r);
            return;
        }
        final byte[] backup;
        try { backup = r.history.world.captureCurseRecovery(); }
        catch (Exception e) { recoverGate(r); return; }
        r.scheduled = true;
        boolean accepted = GameScene.requestChronoflowAutomaticRebuild(new Game.SceneChangeCallback() {
            private ChronoflowTransaction.Result result = ChronoflowTransaction.Result.NOT_READY;
            private long[] rng;
            @Override public void beforeCreate() {
                ChronoflowTransaction.World detached = new ChronoflowTransaction.World() {
                    public boolean readyToRestore() { return r.history.world.readyToRestore(); }
                    public byte[] capture() { return backup.clone(); }
                    public void restore(byte[] state) throws Exception { r.history.world.restore(state); }
                    public void validate() throws Exception { r.history.world.validate(); }
                };
                result = ChronoflowTransaction.rewind(r.history.frames, r.target, detached, () -> {
                    // No energy/blessing debit: permanent watch attributes
                    // and the independent curse/fragment ledgers survive.
                    if (!eligible(Dungeon.hero, equipped(Dungeon.hero)))
                        throw new IllegalStateException("Invalid cursed rewind anchor");
                });
                rng = Random.captureState();
            }
            @Override public void afterCreate() {
                if (rng != null) Random.restoreState(rng);
                ChronoflowManual.discardAfterAutomaticRewind();
                ChronoflowBlessing.clearHistory();
                synchronized (ChronoflowCurse.class) {
                    history = null;
                    request = null;
                    ledger.rebase(Dungeon.ChronoflowWorld.time());
                    if (result == ChronoflowTransaction.Result.SUCCESS)
                        r.history.tape.selectAnchor(r.target.time());
                    else r.history.clear();
                }
                if (result == ChronoflowTransaction.Result.SUCCESS) {
                    GLog.p(Messages.get(ChronoflowPocketWatch.class, "curse_triggered"));
                    GameScene.playChronoflowReplay(r.history.tape, r.turns, true);
                } else GLog.p(Messages.get(ChronoflowPocketWatch.class, "snapshot_failed"));
            }
        });
        if (!accepted) { r.scheduled = false; recoverGate(r); }
    }

    private static void recoverGate(Request r) {
        synchronized (ChronoflowCurse.class) {
            r.history.clear();
            history = null;
            request = null;
        }
        Hero hero = Dungeon.hero;
        if (hero != null && hero.isAlive()) {
            // The actor is detached. Do not replay a partially processed auto-action.
            hero.curAction = null;
            hero.resting = false;
            hero.ready = true;
            Actor.holdChronoflowInput();
            hero.resumeChronoflowInput();
            GLog.p(Messages.get(ChronoflowPocketWatch.class, "snapshot_failed"));
        }
    }
}
