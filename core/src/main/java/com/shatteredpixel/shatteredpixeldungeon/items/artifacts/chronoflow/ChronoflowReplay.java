package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import com.watabou.glwrap.Texture;
import com.badlogic.gdx.utils.BufferUtils;
import com.watabou.utils.DeviceCompat;
import java.nio.IntBuffer;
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
 * GPU textures retain historical frames on supported mobile devices; the
 * CPU fallback uses bounded nearest-neighbour snapshots.
 */
public final class ChronoflowReplay {
    public static final int MAX_FRAMES = 72;
    public static final int MAX_EDGE = 640;
    public static final long MAX_BYTES = 32L * 1024 * 1024;
    // The approved unmodified rewind WAV is 2.10 seconds.
    public static final long DURATION_NANOS = 2_100_000_000L;
    public static final long CURSE_DURATION_NANOS = 1_200_000_000L;
    private static final long SAMPLE_NANOS = 66_000_000L;
    private static final long MOBILE_SAMPLE_NANOS = 83_000_000L;
    private static final long FALLBACK_SAMPLE_NANOS = 180_000_000L;
    private static final int MOBILE_MAX_EDGE = 960;

    // Real captured pixels, shared by overlapping manual/blessed/curse tapes.
    // Mobile GL3 textures stay on the GPU for both capture and playback.
    private static Frame sharedFrame;
    private static boolean drawingSample;
    private static boolean blitUnavailable;
    private static long gpuCopies;
    private static Thread renderThread;
    public static long gpuCopies() { return gpuCopies; }
    private static final IntBuffer glValue = BufferUtils.newIntBuffer(1);

    private static boolean mobile() {
        return DeviceCompat.isAndroid() || Boolean.getBoolean("chronoflow.mobileReplay");
    }

    private static final class Frame {
        final SmartTexture texture;
        final long bytes;
        private int refs = 1;

        Frame(SmartTexture texture, int channels) {
            this.texture = texture;
            bytes = (long)channels * texture.width * texture.height;
        }

        synchronized Frame retain() { refs++; return this; }
        synchronized void release() {
            if (--refs != 0) return;
            if (texture.id == -1) {
                if (texture.bitmap != null) texture.bitmap.dispose();
                texture.bitmap = null;
            } else if (Thread.currentThread() == renderThread) {
                texture.delete();
            } else {
                // The actor thread may expire a tape; GL deletion belongs to
                // the render thread, even when the old Scene has been removed.
                Gdx.app.postRunnable(texture::delete);
            }
        }
    }

    public static void beginVisualFrame() {
        renderThread = Thread.currentThread();
        drawingSample = true;
    }
    public static void endVisualFrame() {
        if (sharedFrame != null) sharedFrame.release();
        sharedFrame = null;
        drawingSample = false;
    }

    private static int glState(int name) {
        glValue.clear();
        Gdx.gl.glGetIntegerv(name, glValue);
        return glValue.get(0);
    }

    /** GPU-to-GPU nearest-neighbour copy. No synchronous pixels readback,
     * no per-frame CPU pixmap or upload during playback. */
    private static Frame copyGpu(int w, int h, int sw, int sh) {
        GL30 gl = Gdx.gl30;
        if (gl == null || blitUnavailable) return null;
        int read = glState(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = glState(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = glState(GL20.GL_TEXTURE_BINDING_2D);
        boolean scissor = gl.glIsEnabled(GL20.GL_SCISSOR_TEST);
        int tex = 0, fbo = 0;
        try {
            tex = gl.glGenTexture();
            gl.glBindTexture(GL20.GL_TEXTURE_2D, tex);
            gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_NEAREST);
            gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_NEAREST);
            gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE);
            gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE);
            gl.glTexImage2D(GL20.GL_TEXTURE_2D, 0, GL30.GL_RGBA8, sw, sh, 0,
                    GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, null);
            fbo = gl.glGenFramebuffer();
            gl.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
            gl.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0,
                    GL20.GL_TEXTURE_2D, tex, 0);
            if (gl.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL20.GL_FRAMEBUFFER_COMPLETE)
                throw new IllegalStateException("Replay framebuffer unavailable");
            gl.glDisable(GL20.GL_SCISSOR_TEST);
            gl.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            gl.glBlitFramebuffer(0, 0, w, h, 0, 0, sw, sh,
                    GL20.GL_COLOR_BUFFER_BIT, GL20.GL_NEAREST);
            if (gl.glGetError() != GL20.GL_NO_ERROR)
                throw new IllegalStateException("Replay GPU copy failed");
            // The wrapper adopts the already-populated GL texture. The tiny
            // constructor pixmap is immediately disposed, never uploaded.
            Pixmap placeholder = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
            SmartTexture result = new SmartTexture(placeholder);
            placeholder.dispose();
            result.bitmap = null;
            result.width = sw;
            result.height = sh;
            result.id = tex;
            result.premultiplied = true;
            tex = 0;
            gpuCopies++;
            return new Frame(result, 4);
        } catch (RuntimeException e) {
            blitUnavailable = true;
            return null;
        } finally {
            gl.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            gl.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            if (fbo != 0) gl.glDeleteFramebuffer(fbo);
            if (tex != 0) gl.glDeleteTexture(tex);
            gl.glBindTexture(GL20.GL_TEXTURE_2D, texture);
            Texture.clear();
            if (scissor) gl.glEnable(GL20.GL_SCISSOR_TEST);
            else gl.glDisable(GL20.GL_SCISSOR_TEST);
        }
    }

    private static Frame readThumbnail() {
        if (drawingSample && sharedFrame != null) return sharedFrame.retain();
        int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight();
        if (w < 4 || h < 4) return null;
        int max = mobile() ? MOBILE_MAX_EDGE : MAX_EDGE;
        int reduction = Math.max(1, (Math.max(w, h)+max-1)/max);
        int sw = Math.max(4, (w/reduction/4)*4);
        int sh = Math.max(1, h/reduction);
        Frame result = mobile() ? copyGpu(w, h, sw, sh) : null;
        if (result == null) {
            // GLES2 / failed blit: keep the slower path deliberately throttled.
            Pixmap input = null, small = null;
            try {
                input = Pixmap.createFromFrameBuffer(0, 0, w, h);
                small = new Pixmap(sw, sh, Pixmap.Format.RGB888);
                small.setBlending(Pixmap.Blending.None);
                small.setFilter(Pixmap.Filter.NearestNeighbour);
                small.drawPixmap(input, 0, 0, w, h, 0, 0, sw, sh);
                result = new Frame(new SmartTexture(small), 3);
                small = null;
            } finally {
                if (input != null) input.dispose();
                if (small != null) small.dispose();
            }
        }
        if (drawingSample) sharedFrame = result.retain();
        return result;
    }

    public static final class Tape {
        private final ArrayList<Frame> frames = new ArrayList<>();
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
        private double lastMotionTime = Double.NaN;
        private int motionAtTime;

        public Tape(double anchorTime) { this.anchorTime = anchorTime; rolling = false; rollingTurns = 0; }
        /** Rolling tape used by blessed lethal-hit protection. */
        public Tape() { this(ChronoflowHistory.MAX_TURNS); }
        public Tape(int rollingTurns) {
            this.anchorTime = Double.NaN; rolling = true; this.rollingTurns = rollingTurns;
        }

        public synchronized void selectAnchor(double target) {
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

        public synchronized boolean hasStableFrame(double time) {
            for (int i = 0; i < times.size(); i++)
                if (stableFrames.get(i) && Math.abs(times.get(i)-time) < 1e-6) return true;
            return false;
        }

        /** Called only after drawing a clean GameScene, never with a modal open. */
        public synchronized void capture(double gameTime, boolean stable) {
            if (unavailable) return;
            long now = System.nanoTime();
            if (stable && lastStable && gameTime == lastStableTime) return;
            boolean lowPower = mobile();
            // A mobile frame read synchronizes the GPU even on fast GLES3.
            // Bound total reads (stable AND motion) and stop re-reading a
            // stationary/unchanged game time during a long animation.
            if (lowPower && !frames.isEmpty() && now-lastSample < (Gdx.gl30 == null || blitUnavailable ? FALLBACK_SAMPLE_NANOS : MOBILE_SAMPLE_NANOS)) return;
            if (!lowPower && !stable && now-lastSample < SAMPLE_NANOS) return;
            if (lowPower && !stable) {
                if (gameTime != lastMotionTime) { lastMotionTime = gameTime; motionAtTime = 0; }
                if (motionAtTime >= 4) return;
            }
            if (rolling) while (!times.isEmpty() && times.get(0) < gameTime-rollingTurns) discard(0);
            // Rolling history may start during long rest/pathing without a
            // rendered stable gate. Keep real motion images; the mechanical
            // anchor is authoritative and will appear after playback.
            if (frames.isEmpty() && !rolling && (!stable || gameTime != anchorTime)) return;
            Frame small = null;
            try {
                small = readThumbnail();
                if (small == null) return;
                long nextBytes = small.bytes;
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
                else if (lowPower) motionAtTime++;
            } catch (RuntimeException e) {
                // Graphics are optional; never invalidate or spend charge on
                // an otherwise valid mechanical recording.
                clear();
                unavailable = true;
            } finally {
                if (small != null) small.release();
            }
        }

        private void discard(int index) {
            Frame old = frames.remove(index);
            times.remove(index);
            stableFrames.remove(index);
            bytes -= old.bytes;
            old.release();
        }

        public synchronized int size() { return frames.size(); }
        public synchronized long bytes() { return bytes; }
        public synchronized boolean playable() { return anchorSeen && !frames.isEmpty(); }

        public synchronized void clear() {
            // A detached old tape must never be filled by a stale render call.
            unavailable = true;
            for (Frame frame : frames) frame.release();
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
            Frame frame = tape.frames.get(next);
            image.texture(frame.texture);
            // Preserve pixel edges: texture filtering is nearest, and the
            // source is sampled at a substantially higher spatial resolution.
            float scale = Math.min((float)camera.width/frame.texture.width,
                    (float)camera.height/frame.texture.height);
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
        tape.clear();
        // Replay never advances gameplay. Preserve the exact restored stream
        // even if a presentation/audio callback consumed randomness.
        Random.restoreState(gameplayRng);
    }
}
