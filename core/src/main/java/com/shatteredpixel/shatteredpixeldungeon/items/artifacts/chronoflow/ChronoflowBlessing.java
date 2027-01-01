package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.watabou.utils.Bundle;
import com.watabou.utils.FileUtils;
import java.util.Arrays;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.MagicImmune;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.noosa.Game;
import com.watabou.utils.Random;

/** A one-use lethal-hit interlock, before Hero.die runs the normal Ankh/death path. */
public final class ChronoflowBlessing {
    private ChronoflowBlessing() {}

    // Mechanical and visual history are opt-in, in-memory and bounded.
    private static volatile History history;
    private static volatile Request request;
    // One source-floor exception for a harmful landing and its first playable
    // turn. Ordinary floor switches and subsequent turns cannot reuse it.
    private static volatile Fall fall;
    private static final class Fall {
        final History source;
        final ChronoflowHistory.Frame target;
        final int depth, branch;
        final long seed;
        final Bundle destinationBefore;
        boolean landing, impact;
        Level destination;
        boolean destinationLocked;
        double landedAt = Double.NaN, firstGate = Double.NaN;
        Fall(History source, ChronoflowHistory.Frame target, Bundle destinationBefore) {
            this.source = source;
            this.target = target;
            this.destinationBefore = destinationBefore;
            depth = Dungeon.depth;
            branch = Dungeon.branch;
            seed = Dungeon.seed;
        }
        boolean matches(Hero hero) {
            return hero == source.hero && Dungeon.seed == seed && Dungeon.depth == depth + 1
                    && Dungeon.branch == branch;
        }
        boolean destinationMatches(Hero hero, ChronoflowPocketWatch watch) {
            return matches(hero) && watch == source.watch && destination == Dungeon.level
                    && destination != null && destinationLocked == destination.locked;
        }
        boolean graceActive(Hero hero, ChronoflowPocketWatch watch, double now) {
            return impact && destinationMatches(hero, watch)
                    && (landing || ChronoflowRules.fallGraceActive(landedAt, firstGate, now));
        }
    }

    private static final class History {
        final Hero hero;
        final Level level;
        final boolean locked;
        final ChronoflowPocketWatch watch;
        final Dungeon.ChronoflowWorld world = new Dungeon.ChronoflowWorld();
        final ChronoflowHistory frames = new ChronoflowHistory(64, 16*1024*1024,
                ChronoflowHistory.DEFAULT_MAX_FRAME_BYTES);
        final ChronoflowReplay.Tape tape = new ChronoflowReplay.Tape();
        double last = Double.NEGATIVE_INFINITY; // last SUCCESSFUL checkpoint
        double attempted = Double.NEGATIVE_INFINITY;
        boolean triedHero, triedInput;
        int failures;
        String failure = "";
        History(Hero hero, ChronoflowPocketWatch watch) {
            this.hero = hero; this.level = Dungeon.level; this.locked = level.locked; this.watch = watch;
        }
        boolean matches(Hero h, ChronoflowPocketWatch w) {
            return hero == h && level == Dungeon.level && locked == level.locked && watch == w;
        }
        void clear() { frames.boundary(); tape.clear(); }
    }

    private static final class Request {
        final History history;
        final ChronoflowHistory.Frame target;
        final Hero hero;
        final Object cause;
        final int causeId;
        final double fatalTime;
        boolean scheduled;
        Fall fall;
        Request(History history, ChronoflowHistory.Frame target, Hero hero, Object cause, double fatalTime) {
            this.history = history; this.target = target; this.hero = hero; this.cause = cause;
            this.causeId = cause instanceof Actor ? ((Actor)cause).id() : -1;
            this.fatalTime = fatalTime;
        }
    }

    public static boolean pending() { return request != null; }
    public static boolean protects(Hero hero) {
        Request r = request;
        return r != null && r.hero == hero;
    }

    private static ChronoflowPocketWatch equipped(Hero hero) {
        if (hero == null) return null;
        if (hero.belongings.artifact() instanceof ChronoflowPocketWatch)
            return (ChronoflowPocketWatch)hero.belongings.artifact();
        if (hero.belongings.misc() instanceof ChronoflowPocketWatch)
            return (ChronoflowPocketWatch)hero.belongings.misc();
        return null;
    }

    private static boolean eligible(Hero h, ChronoflowPocketWatch w) {
        return h != null && w != null && w.isEquipped(h) && w.isBlessed() && !w.cursed
                && !ChronoflowManual.timeConflict(h) && h.buff(MagicImmune.class) == null;
    }

    private static void clearRecentHistory() {
        if (history != null) history.clear();
        history = null;
    }

    public static synchronized void clearHistory() {
        clearRecentHistory();
        clearFall();
    }

    /** Only the outgoing FALL transition may preserve the not-yet-landed
     * source snapshot; a new transition, boss boundary or exit cancels it. */
    public static synchronized void boundary(String message) {
        clearRecentHistory();
        Fall f = fall;
        if (f != null && (!"floor_boundary".equals(message) || f.destination != null
                || Dungeon.depth != f.depth || Dungeon.branch != f.branch
                || Dungeon.hero != f.source.hero)) clearFall();
    }

    public static synchronized void reset() {
        clearHistory();
        request = null;
    }

    private static void clearFall() {
        Fall f = fall;
        fall = null;
        if (f != null) f.source.clear();
    }

    /** Capture before switching floors, while the hero still stands on the safe edge.
     * The anchor is available only for the harmful fall and its immediate aftermath. */
    public static synchronized void beforeFall() {
        clearFall();
        Hero hero = Dungeon.hero;
        ChronoflowPocketWatch watch = equipped(hero);
        if (!ChronoflowManual.enabled() || request != null || !GameScene.chronoflowDeathContext()
                || !eligible(hero, watch) || !hero.isAlive()) return;
        History source = history != null && history.matches(hero, watch) ? history : new History(hero, watch);
        boolean reused = source == history;
        try {
            double now = Dungeon.ChronoflowWorld.time();
            ChronoflowHistory.Frame target;
            try {
                byte[] data = Actor.chronoflowHeroTurn() ? source.world.captureHeroTurn() : source.world.capture();
                target = source.frames.append(now, data);
            } catch (Exception captureFailure) {
                target = source.frames.checkpointAt(now);
                if (target == null) target = source.frames.back(now, ChronoflowRules.BLESSED_REWIND_LIMIT);
            }
            if (target == null) return;
            // switchLevel saves the destination before impact. Preserve an already
            // generated destination's pre-fall file for the exceptional rollback.
            Bundle oldDestination = null;
            if (Dungeon.levelHasBeenGenerated(Dungeon.depth + 1, Dungeon.branch))
                oldDestination = FileUtils.bundleFromFile(GamesInProgress.depthFile(
                        GamesInProgress.curSlot, Dungeon.depth + 1, Dungeon.branch));
            fall = new Fall(source, target, oldDestination);
            if (reused) history = null; // boundary() must not clear the one-shot fall anchor
        } catch (Exception failure) {
            if (!reused) source.clear();
        }
    }

    public static synchronized void beginLanding(Hero hero) {
        Fall f = fall;
        if (f == null) return;
        if (f.matches(hero) && f.source.watch == equipped(hero)) {
            f.landing = true;
            f.destination = Dungeon.level;
            f.destinationLocked = Dungeon.level.locked;
        } else clearFall();
    }

    /** Called only in Chasm.heroLand's ordinary (non-feather-fall) branch. */
    public static synchronized void noteFallImpact() {
        Fall f = fall;
        if (f != null && f.landing) f.impact = true;
    }

    public static synchronized void endLanding() {
        Fall f = fall;
        if (f == null || (request != null && request.fall == f)) return;
        Hero hero = Dungeon.hero;
        if (f.landing && f.impact && f.destinationMatches(hero, equipped(hero))
                && hero.isAlive() && eligible(hero, equipped(hero))) {
            f.landing = false;
            f.landedAt = Dungeon.ChronoflowWorld.time();
            // First hero turn/gate establishes the grace period below.
        } else clearFall();
    }

    /** Set one deadline on the first real player gate; auto-rest and actor
     * scheduling use the same standard game clock. Never keep rolling it. */
    private static void advanceFallGrace(Hero hero, ChronoflowPocketWatch watch, double now) {
        Fall f = fall;
        if (f == null || f.landing || f.destination == null) return;
        if (!f.destinationMatches(hero, watch) || !f.impact
                || !ChronoflowRules.fallGraceActive(f.landedAt, f.firstGate, now)) {
            clearFall();
        } else if (!Double.isFinite(f.firstGate)) {
            f.firstGate = now;
        }
    }

    public static synchronized int checkpointCount() { return history == null ? 0 : history.frames.size(); }
    public static synchronized double pendingTargetTime() { return request == null ? Double.NaN : request.target.time(); }
    public static synchronized double pendingFatalTime() { return request == null ? Double.NaN : request.fatalTime; }

    /** A regular player-input gate, or a safe pre-action hero turn for auto-rest/pathing. */
    public static void checkpoint(boolean automaticTurn) {
        // Don't block the render thread on an actor-thread serialization when
        // the actor is moving/resting. The input gate is a fallback only.
        if (!ChronoflowManual.enabled() || request != null || !GameScene.chronoflowDeathContext()) return;
        if (!automaticTurn && !GameScene.chronoflowCanInteract()) return;
        if (automaticTurn && !Actor.chronoflowHeroTurn()) return;
        captureCheckpoint(automaticTurn);
    }

    private static synchronized void captureCheckpoint(boolean automaticTurn) {
        if (request != null || !GameScene.chronoflowDeathContext()) return;
        Hero hero = Dungeon.hero;
        ChronoflowPocketWatch watch = equipped(hero);
        if (!eligible(hero, watch) || !hero.isAlive()) { clearHistory(); return; }
        if (!automaticTurn && !GameScene.chronoflowCanInteract()) return;
        if (automaticTurn && (!Actor.chronoflowHeroTurn()
                || hero.sprite == null || hero.sprite.isMoving)) return;
        double now = Dungeon.ChronoflowWorld.time();
        advanceFallGrace(hero, watch, now);
        if (history == null || !history.matches(hero, watch)) {
            clearRecentHistory();
            history = new History(hero, watch);
        }
        History h = history;
        if (now < h.last - 1e-5) { clearRecentHistory(); clearFall(); return; }
        // One mechanical snapshot per standard turn, at the actor boundary
        // whenever possible. Fractional actions don't fill the history budget.
        if (now - h.last < 1d - 1e-5) return;
        if (Math.abs(now-h.attempted) > 1e-5) {
            h.attempted = now;
            h.triedHero = h.triedInput = false;
        }
        // A failed actor checkpoint must not suppress a later stable gate at
        // the SAME time; don't retry on every render frame, either.
        if (automaticTurn ? h.triedHero : h.triedInput) return;
        if (automaticTurn) h.triedHero = true;
        else h.triedInput = true;
        try {
            byte[] data = automaticTurn ? h.world.captureHeroTurn() : h.world.capture();
            h.frames.append(now, data);
            h.last = now;
            h.failure = "";
        } catch (Exception e) {
            h.failures++;
            h.failure = e.getClass().getSimpleName() + ": " + e.getMessage();
            // A transient or unsupported state isn't a valid target; retry
            // on the next actor turn (or this turn's other safe input gate).
        }
    }

    public static void visualFrame(boolean stable) {
        History h = history;
        if (h == null || request != null || !h.matches(Dungeon.hero, equipped(Dungeon.hero))) return;
        h.tape.capture(Dungeon.ChronoflowWorld.time(), stable);
    }

    /** Local playtest diagnostics, with no gameplay/state mutation. */
    public static synchronized String debugHistory() {
        History h = history;
        if (h == null) return "0 checkpoints";
        double now = Dungeon.ChronoflowWorld.time();
        ChronoflowHistory.Frame target = h.frames.back(Math.max(now, h.last), ChronoflowRules.BLESSED_REWIND_LIMIT);
        return h.frames.size() + " checkpoints, "
                + (target == null ? "0" : String.format(java.util.Locale.ROOT, "%.1f", now-target.time()))
                + " turns available, failed captures: " + h.failures
                + (h.failure.isEmpty() ? "" : " (" + h.failure + ")");
    }

    /** Called at entry to Hero.die, before any Ankh, ranking, bones, or death UI. */
    public static synchronized boolean intercept(Hero hero, Object cause) {
        if (protects(hero)) return true;
        if (!ChronoflowManual.enabled() || request != null || hero != Dungeon.hero || hero.HP > 0
                || !GameScene.chronoflowDeathContext()) return false;
        ChronoflowPocketWatch watch = equipped(hero);
        if (!eligible(hero, watch)) return false;
        double time = Dungeon.ChronoflowWorld.time();
        Fall f = fall;
        if (f != null && f.graceActive(hero, watch, time) && f.source.frames.contains(f.target)) {
            request = new Request(f.source, f.target, hero, cause, time);
            request.fall = f;
            hero.busy();
            return true;
        }
        if (f != null && !f.landing) clearFall();
        if (history == null || !history.matches(hero, watch)) return false;
        ChronoflowHistory.Frame target;
        try { target = history.frames.back(time, ChronoflowRules.BLESSED_REWIND_LIMIT); }
        catch (IllegalArgumentException e) { return false; }
        if (!ChronoflowRules.canTriggerBlessing(true, watch.cursed, watch.isBlessed(),
                ChronoflowManual.timeConflict(hero), target != null)) {
            if (target == null && Boolean.getBoolean("chronoflow.testtools"))
                GLog.p(Messages.get(ChronoflowPocketWatch.class, "test_history", debugHistory()));
            return false;
        }
        request = new Request(history, target, hero, cause, time);
        hero.busy();
        return true;
    }

    /** Render-thread pump. Actor action/callback must finish before any world replacement. */
    public static void finishPending() {
        final Request r = request;
        if (r == null || r.scheduled || !GameScene.stopChronoflowDeathActor()) return;
        if (Dungeon.hero != r.hero || (r.fall == null
                ? !r.history.matches(Dungeon.hero, equipped(Dungeon.hero)) : !r.fall.matches(Dungeon.hero))
                || !r.history.frames.contains(r.target)) {
            fallBack(r, false);
            return;
        }
        final byte[] backup;
        final Dungeon.ChronoflowWorld presentWorld = r.fall == null ? r.history.world : new Dungeon.ChronoflowWorld();
        try {
            backup = presentWorld.captureFatalRecovery();
            if (r.fall != null) r.history.world.inheritPresentChronoflowState(presentWorld);
        }
        catch (Exception e) {
            // Do not touch the live world if there is no safe recovery point.
            fallBack(r, false);
            return;
        }
        r.scheduled = true;
        boolean accepted = GameScene.requestChronoflowDeathRebuild(new Game.SceneChangeCallback() {
            private ChronoflowTransaction.Result result = ChronoflowTransaction.Result.NOT_READY;
            private long[] rng;
            @Override public void beforeCreate() {
                ChronoflowTransaction.World detached = new ChronoflowTransaction.World() {
                    private Dungeon.ChronoflowWorld active = presentWorld;
                    public boolean readyToRestore() { return presentWorld.readyToRestore(); }
                    public byte[] capture() { return backup.clone(); }
                    public void restore(byte[] state) throws Exception {
                        // Only this specific fall request can restore the source-floor
                        // snapshot. The fatal recovery backup remains on the destination.
                        active = r.fall != null && Arrays.equals(state, backup) ? presentWorld : r.history.world;
                        active.restore(state);
                    }
                    public void validate() throws Exception { active.validate(); }
                };
                result = ChronoflowTransaction.rewind(r.history.frames, r.target, detached, () -> {
                    ChronoflowPocketWatch restored = equipped(Dungeon.hero);
                    if (!eligible(Dungeon.hero, restored) || Dungeon.hero.HP <= 0)
                        throw new IllegalStateException("Invalid blessed rewind anchor");
                    // The present watch was carried across the restored world.
                    // Consume the paid blessing and clear whatever energy remains.
                    restored.consumeBlessingRewind();
                });
                rng = Random.captureState();
            }
            @Override public void afterCreate() {
                if (rng != null) Random.restoreState(rng);
                ChronoflowManual.discardAfterAutomaticRewind();
                if (result == ChronoflowTransaction.Result.SUCCESS) {
                    synchronized (ChronoflowBlessing.class) {
                        // A survived landing can also have built destination
                        // history; release whichever tape is NOT being replayed.
                        if (history != null && history != r.history) history.clear();
                        history = null;
                        request = null;
                        if (r.fall != null) fall = null;
                        else clearFall();
                        r.history.tape.selectAnchor(r.target.time());
                    }
                    if (r.fall != null) {
                        try {
                            if (r.fall.destinationBefore != null)
                                FileUtils.bundleToFile(GamesInProgress.depthFile(GamesInProgress.curSlot,
                                        r.fall.depth + 1, r.fall.branch), r.fall.destinationBefore);
                            // The fall saved the destination on disk. Commit the restored
                            // source and spent blessing before returning input to the player.
                            Dungeon.saveAll();
                        } catch (Exception e) { ShatteredPixelDungeon.reportException(e); }
                    }
                    GLog.p(Messages.get(ChronoflowPocketWatch.class, "blessing_triggered"));
                    GameScene.playChronoflowReplay(r.history.tape, r.fatalTime-r.target.time(), false);
                } else {
                    // Backup uses HP=1 solely for constructing a safe scene.
                    // Restore lethal HP and let the ordinary death path run.
                    fallBack(r, true);
                }
            }
        });
        if (!accepted) { r.scheduled = false; fallBack(r, false); }
    }

    private static void fallBack(Request r, boolean reconstructed) {
        synchronized (ChronoflowBlessing.class) {
            clearHistory();
            clearFall();
            request = null;
        }
        Hero h = Dungeon.hero;
        if (h == null) return;
        h.HP = 0;
        if (Boolean.getBoolean("chronoflow.testtools"))
            GLog.p(Messages.get(ChronoflowPocketWatch.class, "snapshot_failed"));
        Object cause = r.cause;
        if (reconstructed && r.causeId >= 0) {
            Actor restored = Actor.findById(r.causeId);
            if (restored != null && restored.getClass() == cause.getClass()) cause = restored;
        }
        // No valid automatic history remains, so this cannot recurse.
        h.die(cause);
        if (!h.isAlive() && !(cause instanceof Hero.Doom)) Dungeon.fail(cause);
    }
}
