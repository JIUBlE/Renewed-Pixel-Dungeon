package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.watabou.gltextures.SmartTexture;
import com.watabou.input.KeyEvent;
import com.watabou.input.PointerEvent;
import com.watabou.input.ScrollEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Image;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.Signal;
import com.watabou.utils.Random;

import java.util.ArrayList;

/**
 * Presentation only: actual rendered frames, never a second simulation.
 * CPU pixmaps exist only during a manual recording; GL textures are created
 * lazily on the render thread during playback after a successful transaction.
 */
public final class ChronoflowReplay {
    public static final int MAX_FRAMES = 72;
    public static final int MAX_EDGE = 640;
    public static final long MAX_BYTES = 32L * 1024 * 1024;
    // The approved unmodified rewind WAV is 2.10 seconds.
    public static final long DURATION_NANOS = 2_100_000_000L;
    public static final long CURSE_DURATION_NANOS = 1_200_000_000L;
    private static final long SAMPLE_NANOS = 66_000_000L;

    public static final class Tape {
        private final ArrayList<Pixmap> frames = new ArrayList<>();
        private final double anchorTime;
        private final boolean rolling;
        private final int rollingTurns;
        private final ArrayList<Double> times = new ArrayList<>();
        private final ArrayList<Boolean> stableFrames = new ArrayList<>();
        private double lastStableTime = Double.NaN;
        private boolean lastStable;
        private boolean anchorSeen;
        private long lastSample;
        private long bytes;
        private boolean unavailable;

        public Tape(double anchorTime) { this.anchorTime = anchorTime; rolling = false; rollingTurns = 0; }
        /** Rolling tape used by blessed lethal-hit protection. */
        public Tape() { this(ChronoflowHistory.MAX_TURNS); }
        public Tape(int rollingTurns) {
            this.anchorTime = Double.NaN; rolling = true; this.rollingTurns = rollingTurns;
        }

        public void selectAnchor(double target) {
            if (!rolling) return;
            int index = -1;
            for (int i = 0; i < times.size(); i++) {
                if (stableFrames.get(i) && Math.abs(times.get(i)-target) < 1e-6) { index = i; break; }
            }
            if (index < 0) {
                // A fast action can produce a mechanical checkpoint without
                // ever drawing that exact instant. Use only real images at
                // or after the target, then reveal the actually restored
                // world at the end; never show older or fabricated history.
                for (int i = 0; i < times.size(); i++) {
                    if (times.get(i) >= target - 1e-6) { index = i; break; }
                }
            }
            if (index < 0) { clear(); return; }
            while (index-- > 0) discard(0);
            anchorSeen = true;
        }

        public boolean hasStableFrame(double time) {
            for (int i = 0; i < times.size(); i++)
                if (stableFrames.get(i) && Math.abs(times.get(i)-time) < 1e-6) return true;
            return false;
        }

        /** Called only after drawing a clean GameScene, never with a modal open. */
        public void capture(double gameTime, boolean stable) {
            if (unavailable) return;
            long now = System.nanoTime();
            if (stable && lastStable && gameTime == lastStableTime) return;
            if (!stable && now - lastSample < SAMPLE_NANOS) return;
            // The anchor must be the first stable image. If an action happened
            // before the first draw, there is no honest anchor image to replay.
            if (rolling) {
                while (!times.isEmpty() && times.get(0) < gameTime-rollingTurns) discard(0);
            }
            if (frames.isEmpty() && (!stable || (!rolling && gameTime != anchorTime))) return;
            Pixmap full = null, small = null;
            try {
                int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight();
                if (w < 4 || h < 4) return;
                // An integer reduction preserves the game's pixel grid far
                // better than arbitrary resampling of the original framebuffer.
                int reduction = Math.max(1, (Math.max(w, h)+MAX_EDGE-1)/MAX_EDGE);
                // RGB888 rows are aligned for GLES texture upload. Opaque RGB
                // also avoids undefined framebuffer alpha on some platforms.
                int sw = Math.max(4, (w/reduction/4)*4);
                int sh = Math.max(1, h/reduction);
                long nextBytes = 3L*sw*sh;
                full = Pixmap.createFromFrameBuffer(0, 0, w, h);
                small = new Pixmap(sw, sh, Pixmap.Format.RGB888);
                small.setBlending(Pixmap.Blending.None);
                small.setFilter(Pixmap.Filter.NearestNeighbour);
                small.drawPixmap(full, 0, 0, w, h, 0, 0, sw, sh);
                // Preserve the first anchor and compress older footage if
                // the finite visual budget fills during a long action.
                while (frames.size() >= MAX_FRAMES || bytes+nextBytes > MAX_BYTES) {
                    if (rolling && frames.size() > 2) {
                        // Rolling histories have several possible anchors.
                        // Prefer losing motion samples to losing valid gates.
                        int motion = -1;
                        for (int i = 1; i < frames.size()-1; i++) {
                            if (!stableFrames.get(i)) { motion = i; break; }
                        }
                        if (motion >= 0) { discard(motion); continue; }
                    }
                    if (frames.size() <= 2) {
                        // A single frame is far below the budget. Keep the
                        // anchor even when the screen size changes mid-record.
                        if (frames.size() <= 1) throw new IllegalStateException("Visual budget too small");
                        discard(1);
                    } else {
                        for (int i = frames.size()-2; i > 0; i -= 2) discard(i);
                    }
                }
                frames.add(small);
                times.add(gameTime);
                stableFrames.add(stable);
                bytes += nextBytes;
                small = null;
                if (!rolling && frames.size() == 1) anchorSeen = true;
                lastSample = now;
                lastStable = stable;
                if (stable) lastStableTime = gameTime;
            } catch (RuntimeException e) {
                // Graphics are optional; never invalidate or spend charge on
                // an otherwise valid mechanical recording.
                clear();
                unavailable = true;
            } finally {
                if (small != null) small.dispose();
                if (full != null) full.dispose();
            }
        }

        private void discard(int index) {
            Pixmap old = frames.remove(index);
            times.remove(index);
            stableFrames.remove(index);
            bytes -= 3L*old.getWidth()*old.getHeight();
            old.dispose();
        }

        public int size() { return frames.size(); }
        public long bytes() { return bytes; }
        public boolean playable() { return anchorSeen && !frames.isEmpty(); }

        public void clear() {
            for (Pixmap frame : frames) if (frame != null) frame.dispose();
            frames.clear();
            times.clear();
            stableFrames.clear();
            bytes = 0;
            anchorSeen = false;
        }
    }

    private final Tape tape;
    private final Camera camera;
    private final Image image = new Image();
    private SmartTexture texture;
    private int index = -1;
    private final long started = System.nanoTime();
    private boolean closed;
    private final long soundId;
    private final long duration;
    private final long[] gameplayRng = Random.captureState();
    // Signals dispatch newest listeners first. These are installed AFTER the
    // reconstructed scene's controls, and consume all three input channels.
    private final Signal.Listener<PointerEvent> pointerLock = event -> true;
    private final Signal.Listener<KeyEvent> keyLock = event -> true;
    private final Signal.Listener<ScrollEvent> scrollLock = event -> true;

    public ChronoflowReplay(Tape tape, Camera camera) {
        this(tape, camera, false);
    }

    public ChronoflowReplay(Tape tape, Camera camera, boolean cursed) {
        this.tape = tape;
        this.duration = cursed ? CURSE_DURATION_NANOS : DURATION_NANOS;
        this.camera = camera;
        image.camera = camera;
        image.flipVertical = true; // GL readback is bottom-up.
        PointerEvent.addPointerListener(pointerLock);
        KeyEvent.addKeyListener(keyLock);
        ScrollEvent.addScrollListener(scrollLock);
        soundId = cursed ? Sample.INSTANCE.play(Assets.Sounds.CHRONOFLOW_REWIND, 1f,
                (float)DURATION_NANOS/CURSE_DURATION_NANOS)
                : Sample.INSTANCE.play(Assets.Sounds.CHRONOFLOW_REWIND);
    }

    public int frameCount() { return tape.size(); }
    public int frameIndex() { return index; }

    public boolean draw() {
        if (closed || !tape.playable()) return false;
        // Hold the most recent and anchor images briefly. Even the shortest
        // manual record uses the same full, unpitched approved rewind sound.
        double progress = Math.min(1d, Math.max(0d, (System.nanoTime()-started) / (double)duration));
        double position = Math.min(1d, Math.max(0d, (progress - .04d) / .92d));
        int next = tape.size()-1-(int)Math.round(position*(tape.size()-1));
        if (next != index) {
            if (texture != null) texture.delete();
            texture = null;
            Pixmap frame = tape.frames.get(next);
            if (frame == null) throw new IllegalStateException("Non-monotonic replay frame");
            texture = new SmartTexture(frame);
            tape.frames.set(next, null); // texture now owns this pixmap
            image.texture(texture);
            // Fit without distorting history after an orientation change.
            float scale = Math.min((float)camera.width/frame.getWidth(), (float)camera.height/frame.getHeight());
            image.scale.set(scale, scale);
            image.x = (camera.width-image.width())/2f;
            image.y = (camera.height-image.height())/2f;
            index = next;
        }
        image.draw();
        return true;
    }

    public boolean finished() { return System.nanoTime()-started >= duration && (index == 0 || !tape.playable()); }

    /** May also be used on pause, resize or exceptional graphics failure. */
    public void close(boolean complete) {
        if (closed) return;
        closed = true;
        if (!complete) Sample.INSTANCE.stop(Assets.Sounds.CHRONOFLOW_REWIND, soundId);
        PointerEvent.removePointerListener(pointerLock);
        KeyEvent.removeKeyListener(keyLock);
        ScrollEvent.removeScrollListener(scrollLock);
        image.destroy();
        if (texture != null) texture.delete();
        tape.clear();
        // Replay never advances gameplay. Preserve the exact restored stream
        // even if a presentation/audio callback consumed randomness.
        Random.restoreState(gameplayRng);
    }
}
