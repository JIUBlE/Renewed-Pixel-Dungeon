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
    public static final int MAX_FRAMES = 96;
    public static final int MAX_EDGE = 640;
    public static final long MAX_BYTES = 32L * 1024 * 1024;
    // The approved unmodified rewind WAV is 2.10 seconds.
    public static final long DURATION_NANOS = 2_100_000_000L;
    private static final long SAMPLE_NANOS = 40_000_000L;
    private static final long FALLBACK_SAMPLE_NANOS = 100_000_000L;
    private static final int MOBILE_MAX_PIXELS = 150_000;
    private static final int MOBILE_MAX_EDGE = 640;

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
        if (mobile()) {
            // Pixel-art footage is sampled at an integer reduction; bound
            // pixel area as well as edge length to keep many more distinct
            // frames inside the same 32 MiB at modern phone resolutions.
            reduction = Math.max(reduction, (int)Math.ceil(Math.sqrt((double)w*h/MOBILE_MAX_PIXELS)));
        }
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
                SmartTexture texture = new SmartTexture(small);
                // Upload while recording, never synchronously on the first
                // presentation of every historical frame. The tape is
                // session-only and discarded on GL context loss/pause.
                try {
                    texture.bind();
                    result = new Frame(texture, 4);
                    small.dispose();
                    texture.bitmap = null;
                    small = null;
                } catch (RuntimeException e) {
                    if (texture.id != -1) {
                        texture.delete();
                        small = null;
                    }
                    throw e;
                } finally {
                    Texture.clear();
                }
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
        private final ArrayList<Long> sequences = new ArrayList<>();
        private long sampleSequence;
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
            boolean gpu = lowPower && Gdx.gl30 != null && !blitUnavailable;
            // Reserve the exact stable endpoints even when the last motion
            // sample was recent. Motion sampling targets ~30fps on GLES3;
            // slow readback devices use fewer frames and a shorter film.
            long interval = gpu ? ChronoflowReplayTiming.GPU_SAMPLE_NANOS
                    : lowPower ? FALLBACK_SAMPLE_NANOS : SAMPLE_NANOS;
            if (!stable && !frames.isEmpty() && now-lastSample < interval) return;
            if (lowPower && !stable) {
                if (gameTime != lastMotionTime) { lastMotionTime = gameTime; motionAtTime = 0; }
                if (motionAtTime >= (gpu ? 12 : 5)) return;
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
                // Keep the anchor, newest image and (where possible) all
                // stable turn boundaries. Remove ONE redundant interior
                // motion image at a time rather than halving the whole tape.
                while (frames.size() >= MAX_FRAMES || bytes+nextBytes > MAX_BYTES) {
                    if (frames.size() <= 1) throw new IllegalStateException("Visual budget too small");
                    discard(evictionIndex());
                }
                frames.add(small);
                times.add(gameTime);
                stableFrames.add(stable);
                sequences.add(sampleSequence++);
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

        private int evictionIndex() {
            if (frames.size() <= 2) return 1;
            int best = 1;
            double score = Double.POSITIVE_INFINITY;
            for (int i = 1; i < frames.size()-1; i++) {
                // Local game-time density, with a strong preference to
                // preserve exact stable gates and spread samples over turns.
                double value = Math.max(0d, times.get(i+1)-times.get(i-1))
                        + .001d*(sequences.get(i+1)-sequences.get(i-1))
                        + (stableFrames.get(i) ? 1000d : 0d);
                if (value < score) { score = value; best = i; }
            }
            return best;
        }

        private void discard(int index) {
            Frame old = frames.remove(index);
            times.remove(index);
            stableFrames.remove(index);
            sequences.remove(index);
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
            sequences.clear();
            bytes = 0;
            anchorSeen = false;
        }
    }

    private final Tape tape;
    private final Camera camera;
    private final Image image = new Image();
        private int index = -1;
    private long started;
    private boolean closed;
    private long soundId = -1;
    private final String soundAsset;
    private final float soundRate;
    private final long duration;
    private final long[] gameplayRng = Random.captureState();
    // Signals dispatch newest listeners first. These are installed AFTER the
    // reconstructed scene's controls, and consume all three input channels.
    private final Signal.Listener<PointerEvent> pointerLock = event -> true;
    private final Signal.Listener<KeyEvent> keyLock = event -> true;
    private final Signal.Listener<ScrollEvent> scrollLock = event -> true;

    public ChronoflowReplay(Tape tape, Camera camera, double rewoundTurns, boolean cursed) {
        this.tape = tape;
        this.duration = ChronoflowReplayTiming.durationNanos(rewoundTurns, tape.size(), cursed);
        this.camera = camera;
        image.camera = camera;
        image.flipVertical = true; // GL readback is bottom-up.
        PointerEvent.addPointerListener(pointerLock);
        KeyEvent.addKeyListener(keyLock);
        ScrollEvent.addScrollListener(scrollLock);
        // Speed-matched edits of the approved original (no replacement SFX).
        // Android SoundPool supports 0.5x..2x, so choose a suitable source.
        long sourceDuration;
        if (duration < 400_000_000L) {
            soundAsset = Assets.Sounds.CHRONOFLOW_REWIND_SHORT;
            sourceDuration = 280_000_000L;
        } else if (duration < 1_050_000_000L) {
            soundAsset = Assets.Sounds.CHRONOFLOW_REWIND_MEDIUM;
            sourceDuration = 800_000_000L;
        } else {
            soundAsset = Assets.Sounds.CHRONOFLOW_REWIND;
            sourceDuration = DURATION_NANOS;
        }
        soundRate = Math.max(.5f, Math.min(2f, (float)sourceDuration/Math.max(1L, duration)));
    }

    public long durationNanos() { return duration; }

    public int frameCount() { return tape.size(); }
    public int frameIndex() { return index; }

    public boolean draw() {
        if (closed || !tape.playable()) return false;
        // Start timing at the FIRST real replay draw, not at scene creation.
        // Never stretch a sparse tape to the maximum-length sound.
        if (started == 0) {
            started = System.nanoTime();
            soundId = Sample.INSTANCE.play(soundAsset, 1f, soundRate);
        }
        int next = ChronoflowReplayTiming.frameIndex(System.nanoTime()-started, duration, tape.size());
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

    public boolean finished() {
        return !tape.playable() || (started != 0 && System.nanoTime()-started >= duration && index == 0);
    }

    /** May also be used on pause, resize or exceptional graphics failure. */
    public void close(boolean complete) {
        if (closed) return;
        closed = true;
        Sample.INSTANCE.stop(soundAsset, soundId);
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
