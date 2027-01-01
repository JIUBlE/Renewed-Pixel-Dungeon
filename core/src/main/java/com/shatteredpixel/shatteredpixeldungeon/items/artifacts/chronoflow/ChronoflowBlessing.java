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
import com.watabou.utils.Random;

/** A one-use lethal-hit interlock, before Hero.die runs the normal Ankh/death path. */
public final class ChronoflowBlessing {
    private ChronoflowBlessing() {}

    // Mechanical and visual history are opt-in, in-memory and bounded.
    private static History history;
    private static volatile Request request;

    private static final class History {
        final Hero hero;
        final Level level;
        final boolean locked;
        final ChronoflowPocketWatch watch;
        final Dungeon.ChronoflowWorld world = new Dungeon.ChronoflowWorld();
        final ChronoflowHistory frames = new ChronoflowHistory(64, 16*1024*1024,
                ChronoflowHistory.DEFAULT_MAX_FRAME_BYTES);
        final ChronoflowReplay.Tape tape = new ChronoflowReplay.Tape();
        double last = Double.NEGATIVE_INFINITY;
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

    public static synchronized void clearHistory() {
        if (history != null) history.clear();
        history = null;
    }

    public static synchronized void reset() {
        clearHistory();
        request = null;
    }

    public static synchronized int checkpointCount() { return history == null ? 0 : history.frames.size(); }
    public static synchronized double pendingTargetTime() { return request == null ? Double.NaN : request.target.time(); }
    public static synchronized double pendingFatalTime() { return request == null ? Double.NaN : request.fatalTime; }

    /** A regular player-input gate, or a safe pre-action hero turn for auto-rest/pathing. */
    public static synchronized void checkpoint(boolean automaticTurn) {
        if (!ChronoflowManual.enabled() || request != null || !GameScene.chronoflowDeathContext()) return;
        Hero hero = Dungeon.hero;
        ChronoflowPocketWatch watch = equipped(hero);
        if (!eligible(hero, watch) || !hero.isAlive()) { clearHistory(); return; }
        if (!automaticTurn && !GameScene.chronoflowCanInteract()) return;
        if (automaticTurn && (!Actor.chronoflowHeroTurn() || hero.paralysed > 0
                || hero.sprite == null || hero.sprite.isMoving || hero.attackTarget() != null)) return;
        if (history == null || !history.matches(hero, watch)) {
            clearHistory();
            history = new History(hero, watch);
        }
        double now = Dungeon.ChronoflowWorld.time();
        if (now < history.last) { clearHistory(); return; }
        if (now == history.last) return;
        // Don't serialize dozens of fractional actions within one standard turn.
        if (automaticTurn && now-history.last < 1d) return;
        History h = history;
        h.last = now;
        try {
            byte[] data = automaticTurn ? h.world.captureHeroTurn() : h.world.capture();
            h.frames.append(now, data);
        } catch (Exception ignored) {
            // A transient or unsupported game state is not a valid target.
        }
    }

    public static synchronized void visualFrame(boolean stable) {
        if (history == null || request != null || !history.matches(Dungeon.hero, equipped(Dungeon.hero))) return;
        history.tape.capture(Dungeon.ChronoflowWorld.time(), stable);
    }

    /** Called at entry to Hero.die, before any Ankh, ranking, bones, or death UI. */
    public static synchronized boolean intercept(Hero hero, Object cause) {
        if (protects(hero)) return true;
        if (!ChronoflowManual.enabled() || request != null || hero != Dungeon.hero || hero.HP > 0
                || !GameScene.chronoflowDeathContext() || history == null) return false;
        ChronoflowPocketWatch watch = equipped(hero);
        if (!eligible(hero, watch) || !history.matches(hero, watch)) return false;
        double time = Dungeon.ChronoflowWorld.time();
        ChronoflowHistory.Frame target;
        try { target = history.frames.back(time, ChronoflowRules.BLESSED_REWIND_LIMIT); }
        catch (IllegalArgumentException e) { return false; }
        if (!ChronoflowRules.canTriggerBlessing(true, watch.cursed, watch.isBlessed(),
                ChronoflowManual.timeConflict(hero), watch.chargePercent(), target != null)) return false;
        request = new Request(history, target, hero, cause, time);
        hero.busy();
        return true;
    }

    /** Render-thread pump. Actor action/callback must finish before any world replacement. */
    public static void finishPending() {
        final Request r = request;
        if (r == null || r.scheduled || !GameScene.stopChronoflowDeathActor()) return;
        if (Dungeon.hero != r.hero || !r.history.matches(Dungeon.hero, equipped(Dungeon.hero))
                || !r.history.frames.contains(r.target)) {
            fallBack(r, false);
            return;
        }
        final byte[] backup;
        try { backup = r.history.world.captureFatalRecovery(); }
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
                    public boolean readyToRestore() { return r.history.world.readyToRestore(); }
                    public byte[] capture() { return backup.clone(); }
                    public void restore(byte[] state) throws Exception { r.history.world.restore(state); }
                    public void validate() throws Exception { r.history.world.validate(); }
                };
                result = ChronoflowTransaction.rewind(r.history.frames, r.target, detached, () -> {
                    ChronoflowPocketWatch restored = equipped(Dungeon.hero);
                    if (!eligible(Dungeon.hero, restored) || Dungeon.hero.HP <= 0)
                        throw new IllegalStateException("Invalid blessed rewind anchor");
                    // The present fully charged watch was carried across
                    // the restored world. Spend that charge and blessing once.
                    restored.consumeBlessingRewind();
                });
                rng = Random.captureState();
            }
            @Override public void afterCreate() {
                if (rng != null) Random.restoreState(rng);
                ChronoflowManual.discardAfterAutomaticRewind();
                if (result == ChronoflowTransaction.Result.SUCCESS) {
                    synchronized (ChronoflowBlessing.class) {
                        history = null;
                        request = null;
                        r.history.tape.selectAnchor(r.target.time());
                    }
                    GLog.p(Messages.get(ChronoflowPocketWatch.class, "blessing_triggered"));
                    GameScene.playChronoflowReplay(r.history.tape);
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
            request = null;
        }
        Hero h = Dungeon.hero;
        if (h == null) return;
        h.HP = 0;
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
