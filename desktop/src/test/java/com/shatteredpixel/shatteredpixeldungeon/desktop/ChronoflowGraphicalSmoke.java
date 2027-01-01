package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Preferences;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Bleeding;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Paralysis;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Poison;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Invulnerability;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.Ankh;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TimekeepersHourglass;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TemporalFragment;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowFragmentPlan;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowFragmentLedger;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowManual;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowBlessing;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowCurse;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowCurseLedger;
import com.watabou.utils.Bundle;
import com.watabou.utils.Random;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowReplay;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowReplayTiming;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator;
import com.shatteredpixel.shatteredpixeldungeon.ui.BuffIcon;
import com.shatteredpixel.shatteredpixeldungeon.ui.IconButton;
import com.shatteredpixel.shatteredpixeldungeon.ui.Window;
import com.shatteredpixel.shatteredpixeldungeon.ui.ChronoflowRecordStatus;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndInfoBuff;
import com.watabou.noosa.BitmapText;
import com.watabou.noosa.Image;
import com.watabou.noosa.ui.Component;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndUseItem;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.input.PointerEvent;
import com.watabou.input.KeyEvent;
import com.watabou.input.ScrollEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.noosa.Scene;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.FileUtils;
import com.watabou.utils.PathFinder;
import com.watabou.utils.Point;
import com.watabou.utils.Signal;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.security.MessageDigest;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Collections;

/**
 * Runs the real desktop GL backend and a newly generated disposable dungeon.
 * The test sends pointer down/up events at the actual WndUseItem buttons,
 * then normal cell selection and actor processing. No existing saves or audio.
 * Reflection only enumerates window children; click delivery uses real scene input.
 */
public final class ChronoflowGraphicalSmoke extends ShatteredPixelDungeon {
    private static volatile Throwable backgroundFailure;
    private static int checks;
    private static boolean passed;

    private final Path screenshots;
    private final long deadline = System.nanoTime() + 145_000_000_000L;
    private long startupUntil;
    private boolean startedRun;
    private int phase;
    private WndUseItem window;
    private long windowReadyAfter;
    private double unchangedTime, anchorTime;
    private int anchorPos, anchorHP, anchorExp, anchorGold, anchorHeroId, movedPos;
    private Hero oldHero;
    private Level oldLevel;
    private Scene oldScene, rebuiltScene;
    private Object oldSprite;
    private long idleUntil;
    private double postRewindActionTime;
    private double boundaryTime;
    private WndOptions hourglassOptions;
    private final List<String> observedLog = Collections.synchronizedList(new ArrayList<>());
    private final Signal.Listener<String> logObserver = text -> {
        observedLog.add(text);
        return false;
    };
    private int basicChecks;
    private int waitCount;
    private int savedWatchCharge;
    private Hero boundaryHero;
    private Level boundaryLevel;
    private final List<String> watchSounds = new ArrayList<>();
    private final List<Long> watchSoundTimes = new ArrayList<>();
    private int[] anchorPixels, movedPixels;
    private int previousReplayIndex = Integer.MAX_VALUE;
    private int presentedFrames;
    private boolean sampledNewest, sampledAnchor, testedReplayInput;
    private long replayStarted;
    private long plannedShortDuration, plannedLongDuration;
    private int longPreviousIndex = Integer.MAX_VALUE, longPresentedFrames, longRecordedFrames;
    private long longSoundStart;
    private int longOriginalCell, longCellA, longCellB;
    private int combatCell, ratId, combatGold, combatHeroPos, combatExp, attackAttempts, pickupAttempts;
    private double combatAnchor;
    private int[] combatAnchorPixels, combatPresentPixels;
    private boolean combatNewestSeen, combatAnchorSeen;
    private int mutedSoundCount;
    private int preBlessChecks, ankhUses, blessingGold;
    private double blessingStarted, fatalTarget, bossBoundaryTime;
    private long beforeMobileGpu;
    private boolean autoRestObserved, autoChangedGold;
    private Hero fatalHero;
    private int preCurseChecks, curseGold, curseSoundStart;
    private double curseAnchor, curseSavedCooldown;
    private long curseExpectedState;
    private long[] curseAnchorRng;
    private Hero curseHero;
    private int preFragmentChecks, fragmentCell, fragmentBudget, floorFragmentCount;
    private double fragmentAnchor;
    private long naturalFragmentId;
    private Hero fragmentHero;
    private int groundFragments() {
        int n=0;
        for (Heap h : Dungeon.level.heaps.valueList()) {
            for (com.shatteredpixel.shatteredpixeldungeon.items.Item item : h.items)
                if (item instanceof TemporalFragment) n++;
        }
        return n;
    }
    private boolean curseFilmSeen;
    /** Seed a real independent RNG stream for reproducible CI, not a forced trigger. */
    private void curseStream(int triggerTurn, int length) {
        for (long seed=1; seed<100000; seed++) {
            ChronoflowCurseLedger sample = new ChronoflowCurseLedger(seed);
            long initial = sample.state();
            sample.rebase(0);
            int turn = 1, rolled = 0;
            for (;turn<=triggerTurn;turn++) {
                sample.advance(turn);
                rolled = sample.poll(true);
                if (rolled != 0) break;
            }
            if (turn != triggerTurn || rolled != length) continue;
            curseExpectedState = sample.state();
            Bundle run = new Bundle(), data = new Bundle();
            data.put("state", initial);
            data.put("cooldown", 0f);
            data.put("opportunity", 0f);
            run.put("chronoflow_curse_ledger", data);
            ChronoflowCurse.loadLedger(run, Dungeon.seed);
            return;
        }
        throw new AssertionError("No deterministic test curse seed");
    }
    private Ankh ankh() { return Dungeon.hero.belongings.getItem(Ankh.class); }
    private Waterskin skin() { return Dungeon.hero.belongings.getItem(Waterskin.class); }
    private void verifyBlessedRewind(double target, boolean locked) {
        check(Dungeon.hero != fatalHero && Dungeon.hero.isAlive() && Dungeon.hero.HP > 0,
                "lethal hit restored a living reconstructed hero, not a post-death resurrection");
        check(sameTime(target) && Dungeon.level.locked == locked,
                "lethal rollback landed at exact valid standard-time target and kept combat context");
        check(!watch().isBlessed() && watch().chargePercent() == 0 && !ChronoflowBlessing.pending(),
                "automatic rewind consumed one blessing and all charge");
        check(ankh() != null && ankh().isBlessed() && Statistics.ankhsUsed == ankhUses,
                "blessed watch took priority and did not use the vanilla blessed Ankh");
        check(!GameScene.showingWindow() && GameScene.chronoflowCanInteract(),
                "no vanilla death or resurrection window; returned to usable input");
    }
    private void lethalHit() {
        fatalHero = Dungeon.hero;
        Dungeon.hero.HP = 1;
        Dungeon.hero.damage(9999, new Object());
    }
    private void newBlessing() {
        refill();
        skin().fill();
        watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_BLESS);
    }

    private double mutedAnchor;


    @SuppressWarnings("unchecked")
    private boolean soundProbeReady() throws Exception {
        Field field = Sample.class.getDeclaredField("ids");
        field.setAccessible(true);
        Map<Object, Sound> sounds = (Map<Object, Sound>)field.get(Sample.INSTANCE);
        String[] paths = {Assets.Sounds.CHRONOFLOW_RECORD, Assets.Sounds.CHRONOFLOW_REWIND,
                Assets.Sounds.CHRONOFLOW_COMPLETE, Assets.Sounds.CHRONOFLOW_REWIND_SHORT,
                Assets.Sounds.CHRONOFLOW_REWIND_MEDIUM};
        String[] hashes = {"f9b758e172b3ac217bb49358ac7ab864f4675130589b8aa856d9678e7fd16a80",
                "06afddbddaadc2616cefe21aed88be693320cf04762fb3994948989ec170018a",
                "ab90f41479fb26d76b447ab3ccc7d034283ce7b194c41571d955fd14a9ea5754",
                "a7fd3eaae0af01c09c558efd6ee3e0607d316f576cc5304e0d2cbb50bbf9f3f6",
                "b23d4951ba636b6681eec21ce3efaf2ad470f7ecb0deb63ffc5453361287c511"};
        for (String path : paths) if (!sounds.containsKey(path)) return false;
        for (int i=0; i<paths.length; i++) {
            String path = paths[i];
            byte[] bytes = Gdx.files.internal(path).readBytes();
            StringBuilder hash = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) hash.append(String.format("%02x", b & 255));
            check(hash.toString().equals(hashes[i]), "packaged original approved WAV byte-for-byte: " + path);
            Sound original = sounds.get(path);
            Sound probe = (Sound)Proxy.newProxyInstance(Sound.class.getClassLoader(), new Class<?>[]{Sound.class},
                    (proxy, method, args) -> {
                        if ("play".equals(method.getName())) {
                            watchSounds.add(path.equals(Assets.Sounds.CHRONOFLOW_REWIND_SHORT)
                                    || path.equals(Assets.Sounds.CHRONOFLOW_REWIND_MEDIUM)
                                    ? Assets.Sounds.CHRONOFLOW_REWIND : path);
                            if (args != null && args.length == 3 && path.startsWith("sounds/chronoflow_rewind"))
                                check((float) args[1]>=.5f && (float) args[1]<=2f, "rewind audio rate supported by Android SoundPool");
                            watchSoundTimes.add(System.nanoTime());
                        }
                        return method.invoke(original, args);
                    });
            sounds.put(path, probe);
        }
        // The desktop backend remains audio-disabled (no loudspeaker/music).
        // Enable the normal Sample dispatch to observe calls to the loaded sounds.
        Sample.INSTANCE.enable(true);
        return true;
    }

    /** Sparse samples from the actual GL backbuffer, bottom-up in both cases. */
    private int[] framePixels() {
        Pixmap pixels = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        try {
            int[] result = new int[32*24];
            for (int y=0; y<24; y++) for (int x=0; x<32; x++)
                result[y*32+x] = pixels.getPixel((2*x+1)*pixels.getWidth()/64, (2*y+1)*pixels.getHeight()/48);
            return result;
        } finally { pixels.dispose(); }
    }

    private static double pixelDistance(int[] a, int[] b, boolean flip) {
        long sum=0L;
        for (int i=0; i<a.length; i++) {
            int other = b[flip ? (23-i/32)*32+i%32 : i];
            for (int shift=8; shift<=24; shift+=8)
                sum += Math.abs(((a[i]>>>shift)&255)-((other>>>shift)&255));
        }
        return sum/(3d*a.length);
    }

    private void inspectReplay() {
        if (phase == 1502) {
            int index = GameScene.chronoflowReplayFrameIndex();
            if (index < 0) return;
            if (plannedLongDuration == 0) {
                plannedLongDuration = GameScene.chronoflowReplayDurationNanos();
                check(GameScene.chronoflowReplayFrameCount() == longRecordedFrames,
                        "+10 mobile replay uses the real recorded GPU tape");
                screenshot("39-long-replay-newest.png");
            }
            if (index != longPreviousIndex) {
                check(index < longPreviousIndex, "+10 historical GPU frames played strictly backwards");
                longPreviousIndex = index;
                longPresentedFrames++;
            }
            return;
        }
        if (phase == 145 || phase == 151) {
            if (!curseFilmSeen && GameScene.chronoflowReplayFrameIndex() >= 0) {
                curseFilmSeen = true;
                if (phase == 145) check(java.util.Arrays.equals(curseAnchorRng, Random.captureState()),
                        "real transaction restored exact snapshot RNG at start of cursed film");
                check(!GameScene.chronoflowCanInteract() && GameScene.chronoflowReplayFrameCount() >= 1,
                        "actual curse reverse film locks input and shows a historical frame");
                screenshot(phase == 145 ? "27-curse-replay.png" : "30-curse-boundary-replay.png");
            }
            return;
        }
        if (phase == 106) {
            int index = GameScene.chronoflowReplayFrameIndex();
            if (index < 0) return;
            if (!combatNewestSeen) {
                combatNewestSeen = true;
                check(GameScene.chronoflowReplayFrameCount() >= 3,
                        "combat and pickup preserved at least three actual historical frames");
                check(pixelDistance(framePixels(), combatPresentPixels, false) < 30d,
                        "combat reverse starts at the world without the picked-up gold or slain rat");
                screenshot("18-combat-replay-present.png");
            }
            if (index == 0 && !combatAnchorSeen) {
                combatAnchorSeen = true;
                check(pixelDistance(framePixels(), combatAnchorPixels, false) < 30d,
                        "combat reverse ends at the original rendered living rat and ground gold");
                screenshot("19-combat-replay-anchor.png");
            }
            return;
        }
        if (phase == 109) {
            if (GameScene.chronoflowReplayFrameIndex() < 0) return;
            check(watchSounds.size() == mutedSoundCount, "sound-off setting suppresses all watch effects");
            ((GameScene) Game.scene()).onPause();
            check(!GameScene.chronoflowReplayActive() && !ChronoflowManual.rewinding()
                    && ChronoflowManual.visualFrameCount() == 0 && sameTime(mutedAnchor)
                    && watch().chargePercent() == 0, "pause during committed replay frees presentation without undoing rewind");
            check(watchSounds.size() == mutedSoundCount, "interrupted muted replay never dispatches completion audio");
            Sample.INSTANCE.enable(true);
            phase = 110;
            return;
        }
        if (phase != 8) return;
        int index = GameScene.chronoflowReplayFrameIndex();
        if (index < 0) return; // scene changed after the preceding draw
        if (index != previousReplayIndex) {
            check(index < previousReplayIndex, "actual rendered replay frame indexes decrease");
            previousReplayIndex = index;
            presentedFrames++;
        }
        if (!sampledNewest) {
            sampledNewest = true;
            replayStarted = System.nanoTime();
            plannedShortDuration = GameScene.chronoflowReplayDurationNanos();
            check(plannedShortDuration > 0 && plannedShortDuration <= ChronoflowReplayTiming.curveNanos(1,false),
                    "one-turn rewind no longer stretches to 2.1 seconds");
            check(GameScene.chronoflowReplayFrameCount() >= 2
                    && GameScene.chronoflowReplayFrameCount() <= ChronoflowReplay.MAX_FRAMES,
                    "reverse presentation uses bounded actual historical frames");
            check(Dungeon.hero != oldHero && sameTime(anchorTime) && watch().chargePercent() == 0
                    && !GameScene.chronoflowCanInteract(), "world transaction committed, input stays locked during film");
            int[] pixels = framePixels();
            check(pixelDistance(pixels, movedPixels, false) < 30d
                    && pixelDistance(pixels, movedPixels, false) < pixelDistance(pixels, movedPixels, true),
                    "newest historical image is visually upright and matches recorded world");
            screenshot("13-replay-newest.png");
        }
        if (!testedReplayInput) {
            testedReplayInput = true;
            Point center = Camera.main.cameraToScreen((movedPos%Dungeon.level.width())*16+8,
                    (movedPos/Dungeon.level.width())*16+8);
            PointerEvent.addPointerEvent(new PointerEvent(center.x, center.y, 9010, PointerEvent.Type.DOWN, PointerEvent.LEFT));
            PointerEvent.addPointerEvent(new PointerEvent(center.x, center.y, 9010, PointerEvent.Type.UP, PointerEvent.LEFT));
            KeyEvent.addKeyEvent(new KeyEvent(Input.Keys.ESCAPE, true));
            KeyEvent.addKeyEvent(new KeyEvent(Input.Keys.ESCAPE, false));
            ScrollEvent.addScrollEvent(new ScrollEvent(PointerEvent.currentHoverPos(), 1));
            Game.inputHandler.processAllEvents();
            check(Dungeon.hero.pos == anchorPos && Dungeon.hero.curAction == null && Dungeon.hero.ready
                    && sameTime(anchorTime) && !GameScene.showingWindow(), "pointer, back key and scroll cannot act during rewind presentation");
        }
        if (index == 0 && !sampledAnchor) {
            sampledAnchor = true;
            int[] pixels = framePixels();
            check(pixelDistance(pixels, anchorPixels, false) < 30d
                    && pixelDistance(pixels, anchorPixels, false) < pixelDistance(pixels, anchorPixels, true),
                    "final historical image matches the original upright anchor");
            screenshot("14-replay-anchor.png");
        }
    }


    private ChronoflowGraphicalSmoke(Path screenshots) {
        super(new DesktopPlatformSupport());
        this.screenshots = screenshots;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks++;
        System.out.println("PASS graphical: " + label);
    }

    private static double gameTime() { return Dungeon.ChronoflowWorld.time(); }

    private static boolean sameTime(double time) { return Math.abs(gameTime() - time) < 0.0001; }

    @Override public void create() {
        // These setters run with a live desktop backend. Audio is disabled at
        // backend level as well, so this test does not play the game's music.
        SPDSettings.language(Languages.CHI_SMPL);
        SPDSettings.music(false);
        SPDSettings.soundFx(false);
        SPDSettings.intro(false);
        SPDSettings.challenges(0);
        super.create();
        // Let the actual initial window resize/update callbacks settle on a
        // non-loading scene. Resizing an in-flight InterlevelScene can leave
        // its static loader attached to an already-destroyed scene.
        ShatteredPixelDungeon.switchNoFade(TitleScene.class);
        startupUntil = System.nanoTime() + 1_000_000_000L;
    }

    private void startRun() {
        GamesInProgress.curSlot = 1;
        GamesInProgress.selectedClass = HeroClass.WARRIOR;
        Dungeon.hero = null;
        Dungeon.daily = Dungeon.dailyReplay = false;
        Dungeon.seed = 123456789L;
        InterlevelScene.mode = InterlevelScene.Mode.DESCEND;
        ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
    }

    @Override protected void logException(Throwable tr) {
        super.logException(tr);
        backgroundFailure = tr;
    }

    @SuppressWarnings("unchecked")
    private static List<Gizmo> children(Group group) throws Exception {
        Field field = Group.class.getDeclaredField("members");
        field.setAccessible(true);
        return new ArrayList<>((List<Gizmo>) field.get(group));
    }

    private ChronoflowPocketWatch watch() {
        ChronoflowPocketWatch item = Dungeon.hero.belongings.getItem(ChronoflowPocketWatch.class);
        if (item == null) throw new AssertionError("Debug watch not granted");
        return item;
    }

    private void open() {
        window = new WndUseItem(null, watch());
        GameScene.show(window);
        if (window.parent == null) throw new AssertionError("Item window was not attached to real scene");
        // A new window creates a new camera. Let Camera.updateAll and actual
        // drawing happen for multiple frames before inspecting/clicking it.
        windowReadyAfter = System.nanoTime() + 300_000_000L;
    }

    private void click(String action) throws Exception {
        ChronoflowPocketWatch watch = watch();
        String label = watch.actionName(action, Dungeon.hero);
        ArrayList<RedButton> found = new ArrayList<>();
        for (Gizmo child : children(window)) {
            if (child instanceof RedButton && ((RedButton) child).text().equals(label)) {
                found.add((RedButton) child);
            }
        }
        check(found.size() == 1, "exactly one visible UI action: " + action);
        pointerClick(found.get(0));
        check(window.parent == null, "action closes its item window: " + action);
        window = null;
    }

    private void pointerClick(Component button) {
        Point center = button.camera().cameraToScreen((button.left() + button.right()) / 2f,
                (button.top() + button.bottom()) / 2f);
        PointerEvent.addPointerEvent(new PointerEvent(center.x, center.y, 9001, PointerEvent.Type.DOWN, PointerEvent.LEFT));
        PointerEvent.addPointerEvent(new PointerEvent(center.x, center.y, 9001, PointerEvent.Type.UP, PointerEvent.LEFT));
        PointerEvent.processPointerEvents();
    }

    /** Inspect and click the actual stock BuffButton, never fabricate a UI callback. */
    private IconButton nativeRecordButton(int turns, float fraction) throws Exception {
        Field instance = BuffIndicator.class.getDeclaredField("heroInstance");
        instance.setAccessible(true);
        BuffIndicator indicator = (BuffIndicator)instance.get(null);
        Field entries = BuffIndicator.class.getDeclaredField("buffButtons");
        entries.setAccessible(true);
        Map<?, ?> buttons = (Map<?, ?>)entries.get(indicator);
        for (Map.Entry<?, ?> entry : buttons.entrySet()) {
            if (!(entry.getKey() instanceof ChronoflowRecordStatus)) continue;
            ChronoflowRecordStatus status = (ChronoflowRecordStatus)entry.getKey();
            IconButton button = (IconButton)entry.getValue();
            check(status.turns() == turns && button.visible
                    && button.icon() instanceof BuffIcon, "record uses the visible native BuffIcon and exact remaining time");
            check(button.width() == button.icon().width()+1, "record uses exactly one native buff slot");
            Field fadeField = button.getClass().getDeclaredField("grey");
            fadeField.setAccessible(true);
            Image fade = (Image)fadeField.get(button);
            Field countField = button.getClass().getDeclaredField("text");
            countField.setAccessible(true);
            BitmapText count = (BitmapText)countField.get(button);
            check(fade.visible && !count.visible
                    && Math.abs(fade.scale.y/button.icon().height()-fraction) <= 0.12f,
                    "native grey mask tracks elapsed time without independent text");
            check(Dungeon.hero.buff(ChronoflowRecordStatus.class) == null
                    && Actor.all().stream().noneMatch(a -> a instanceof ChronoflowRecordStatus),
                    "presentation-only status never changes actor graph or gameplay buffs");
            check(status.name().equals("时光锚点")
                    && status.desc().contains("剩余记录时间："+turns+" 回合。")
                    && (turns != 0 || status.desc().contains("时光的印记即将消散，这是你最后的机会。")),
                    "approved Chinese native status description and final-instant text");
            // Both native atlas formats must resolve their exact authored pixels.
            for (boolean large : new boolean[]{false, true}) {
                BuffIcon icon = new BuffIcon(status, large);
                int size = large ? 16 : 7;
                int arrowX = large ? 5 : 2;
                check(icon.width() == size && icon.height() == size
                        && icon.texture.getPixel(0,0) == 0xff218a79
                        && icon.texture.getPixel(arrowX,0) == 0xfff6f6dc,
                        "custom atlas resolves approved "+size+"px teal reverse-arrow pixels");
                icon.destroy();
            }
            return button;
        }
        throw new AssertionError("Native record BuffButton not present");
    }

    private WndInfoBuff recordInfoWindow() throws Exception {
        for (Gizmo child : children(Game.scene()))
            if (child instanceof WndInfoBuff) return (WndInfoBuff)child;
        throw new AssertionError("The native status detail window did not open");
    }

    private void screenshot(String filename) {
        screenshot(filename, window);
    }

    private void screenshot(String filename, Window inspectedWindow) {
        Pixmap pixmap = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        try {
            PixmapIO.writePNG(Gdx.files.absolute(screenshots.resolve(filename).toString()), pixmap, 6, true);
            if (inspectedWindow != null) {
                // Verify a genuinely rendered native window instead of a
                // single-colour backing rectangle captured before its camera.
                Camera c = inspectedWindow.camera();
                float sx = (float) pixmap.getWidth() / Game.width;
                float sy = (float) pixmap.getHeight() / Game.height;
                int left = Math.max(0, (int)((c.x + 4*c.zoom)*sx));
                int right = Math.min(pixmap.getWidth(), (int)((c.x + c.screenWidth() - 4*c.zoom)*sx));
                int top = Math.max(0, (int)((c.y + 4*c.zoom)*sy));
                int bottom = Math.min(pixmap.getHeight(), (int)((c.y + c.screenHeight() - 4*c.zoom)*sy));
                HashSet<Integer> colours = new HashSet<>();
                for (int x = left; x < right; x += 2) {
                    for (int y = top; y < bottom; y += 2) {
                        colours.add(pixmap.getPixel(x, pixmap.getHeight() - 1 - y));
                    }
                }
                check(colours.size() >= 12, "native window visibly rendered in framebuffer: " + filename);
            }
        } finally {
            pixmap.dispose();
        }
    }

    private static int safeAdjacent() {
        Hero hero = Dungeon.hero;
        Level level = Dungeon.level;
        for (int offset : PathFinder.NEIGHBOURS8) {
            int c = hero.pos + offset;
            if (c >= 0 && c < level.length() && level.adjacent(hero.pos, c)
                    && level.passable[c] && !level.pit[c] && !level.avoid[c]
                    && (level.map[c] == Terrain.EMPTY || level.map[c] == Terrain.EMPTY_DECO)
                    && Actor.findChar(c) == null && level.heaps.get(c) == null
                    && level.traps.get(c) == null && level.plants.get(c) == null
                    && level.getTransition(c) == null) {
                return c;
            }
        }
        throw new AssertionError("Fixed seed did not produce safe adjacent movement");
    }

    /** Use an isolated pair of real clean tiles, because the preceding
     * combat rollback restores an occupied adjacent cell. */
    private void prepareLongReplayMovement() {
        Level level = Dungeon.level;
        longOriginalCell = Dungeon.hero.pos;
        for (int a=0; a<level.length(); a++) {
            if (!cleanReplayTile(level, a)) continue;
            for (int offset : PathFinder.NEIGHBOURS4) {
                int b=a+offset;
                if (!level.adjacent(a,b) || !cleanReplayTile(level,b)) continue;
                longCellA=a;
                longCellB=b;
                Dungeon.hero.pos=a;
                Dungeon.hero.sprite.place(a);
                Dungeon.observe();
                check(true, "disposable movement fixture uses two real empty generated-floor cells");
                return;
            }
        }
        throw new AssertionError("No two clean adjacent cells for long replay");
    }

    private static boolean cleanReplayTile(Level level, int c) {
        return c>=0 && c<level.length() && level.passable[c] && !level.pit[c] && !level.avoid[c]
                && (level.map[c]==Terrain.EMPTY || level.map[c]==Terrain.EMPTY_DECO)
                && Actor.findChar(c)==null && level.heaps.get(c)==null && level.traps.get(c)==null
                && level.plants.get(c)==null && level.getTransition(c)==null;
    }

    private void longReplayStep() {
        check(Dungeon.hero.pos == (waitCount%2==0 ? longCellA : longCellB),
                "+10 hero reached actual movement tile");
        waitCount++;
        GameScene.handleCell(waitCount%2==1 ? longCellB : longCellA);
    }

    @Override public void render() {
        super.render();
        if (backgroundFailure != null) throw new AssertionError("Game/actor reported an exception", backgroundFailure);
        if (System.nanoTime() > deadline) throw new AssertionError("Timed out in graphical stage " + phase);
        if (!startedRun) {
            if (Game.scene() instanceof TitleScene && !Game.switchingScene()
                    && System.nanoTime() >= startupUntil) {
                startedRun = true;
                startRun();
            }
            return;
        }
        if (!(Game.scene() instanceof GameScene)) return;
        if (GameScene.chronoflowReplayActive()) {
            inspectReplay();
            return;
        }
        if (phase == 300 && Dungeon.hero != null && Dungeon.hero.resting
                && gameTime() >= boundaryTime+20) autoRestObserved = true;
        if (phase == 300 && Dungeon.hero != null && Dungeon.hero.resting
                && !Actor.processing() && !autoChangedGold && gameTime() >= boundaryTime+40) {
            Dungeon.gold += 13; // test mutation during the last 15 turns
            autoChangedGold = true;
        }
        if (phase == 300 && Dungeon.hero != null && Dungeon.hero.resting
                && !Actor.processing() && gameTime() >= boundaryTime+50) {
            // Real uninterrupted full-rest path: no ready() input gate for
            // fifty turns. The last fifteen must be mechanically usable.
            autoRestObserved = true;
            check(ChronoflowBlessing.checkpointCount() >= 15,
                    "fifty uninterrupted auto-rest turns retain rolling history: "+ChronoflowBlessing.debugHistory());
            fatalTarget = gameTime()-15;
            lethalHit();
            check(ChronoflowBlessing.pending() && Dungeon.hero.isAlive()
                    && Math.abs(ChronoflowBlessing.pendingTargetTime()-fatalTarget)<1e-4,
                    "lethal damage during actual auto-rest selects recent fifteen-turn checkpoint");
            phase = 31;
            return;
        }
        if (!GameScene.chronoflowCanInteract()) return;
        if ((window != null || hourglassOptions != null) && System.nanoTime() < windowReadyAfter) return;
        try {
            advance();
        } catch (Exception e) {
            throw new AssertionError("Graphical stage " + phase, e);
        }
    }

    private void observeMessages() {
        // GameLog replaces its signal listeners on each newly constructed scene.
        GLog.update.add(logObserver);
        observedLog.clear();
    }

    private long logCount(String key) {
        String expected = Messages.get(ChronoflowPocketWatch.class, key);
        synchronized (observedLog) {
            return observedLog.stream().filter(line -> expected.equals(line) || (GLog.POSITIVE + expected).equals(line)).count();
        }
    }

    private void quietMonsters() {
        // The boundary test deliberately isolates timing from combat. These
        // are actual actors on the generated map, immobilized only in this
        // disposable run. No hero clock or level lock is simulated.
        for (Mob mob : new ArrayList<>(Dungeon.level.mobs)) {
            Buff.affect(mob, Paralysis.class, 150f);
        }
    }

    private void refill() {
        watch().charge(Dungeon.hero, 25f);
        check(watch().chargePercent() == 100, "test fixture refills watch via artifact recharge");
    }

    private void beginBoundaryRecord() {
        observedLog.clear();
        boundaryTime = gameTime();
        waitCount = 0;
        watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_RECORD);
        check(ChronoflowManual.isRecording(watch()) && sameTime(boundaryTime) && watch().chargePercent() == 100,
                "boundary case begins at a real stable input checkpoint");
        check(observedLog.contains(GLog.POSITIVE + Messages.get(ChronoflowPocketWatch.class, "record_started")),
                "record start dispatches green native log prefix");
    }

    private void waitTurn() {
        waitCount++;
        Dungeon.hero.rest(false);
    }

    private void checkElapsed() {
        check(sameTime(boundaryTime + waitCount), "standard actor time advanced exactly " + waitCount + " turns");
    }

    private void unavailableAt50(String label) {
        check(!ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 50
                && !watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_REWIND), label);
        double t = gameTime();
        watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_REWIND);
        check(watch().chargePercent() == 50 && sameTime(t) && !ChronoflowManual.rewinding(),
                "stale rewind cannot expend energy or replace the new world");
    }

    private TimekeepersHourglass hourglass() {
        TimekeepersHourglass h = Dungeon.hero.belongings.getItem(TimekeepersHourglass.class);
        if (h == null) throw new AssertionError("Missing hourglass");
        return h;
    }

    private void openHourglass() throws Exception {
        hourglass().execute(Dungeon.hero, TimekeepersHourglass.AC_ACTIVATE);
        List<WndOptions> options = new ArrayList<>();
        for (Gizmo child : children(Game.scene())) if (child instanceof WndOptions) options.add((WndOptions) child);
        check(options.size() == 1, "normal hourglass mode selection window opened");
        hourglassOptions = options.get(0);
        windowReadyAfter = System.nanoTime() + 300_000_000L;
    }

    private void chooseHourglass(String key) throws Exception {
        String label = Messages.get(TimekeepersHourglass.class, key);
        List<RedButton> matching = new ArrayList<>();
        for (Gizmo child : children(hourglassOptions)) {
            if (child instanceof RedButton && ((RedButton) child).text().equals(label)) matching.add((RedButton) child);
        }
        check(matching.size() == 1, "hourglass option is present: " + key);
        pointerClick(matching.get(0));
        check(hourglassOptions.parent == null, "hourglass option received pointer click");
        hourglassOptions = null;
    }

    private void openTestMenu() throws Exception {
        watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_TEST_TOOLS);
        List<WndOptions> options = new ArrayList<>();
        for (Gizmo child : children(Game.scene())) if (child instanceof WndOptions) options.add((WndOptions) child);
        check(options.size() == 1, "explicit test tools opt-in opens actual options window");
        hourglassOptions = options.get(0);
        windowReadyAfter = System.nanoTime() + 300_000_000L;
    }

    private void clickTestOption(String key) throws Exception {
        String label = Messages.get(ChronoflowPocketWatch.class, key);
        List<RedButton> matching = new ArrayList<>();
        for (Gizmo child : children(hourglassOptions))
            if (child instanceof RedButton && ((RedButton) child).text().equals(label)) matching.add((RedButton)child);
        check(matching.size() == 1, "localized test option visible: " + key);
        pointerClick(matching.get(0));
        check(hourglassOptions.parent == null, "test option closes normally: " + key);
        hourglassOptions = null;
    }

    private void assertTimeConflict(String kind) {
        check(ChronoflowManual.timeConflict(Dungeon.hero), kind + " recognized as time conflict");
        check(!watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_RECORD), kind + " removes active record option");
        long count = logCount("time_conflict");
        watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_RECORD);
        check(!ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100
                && logCount("time_conflict") == count+1, kind + " refuses watch use with poetic message and no cost");
    }

    private void advance() throws Exception {
        switch (phase) {
            case 0:
                if (!soundProbeReady()) return;
                check(Dungeon.depth == 1 && Dungeon.hero.isAlive(), "generated floor entered through InterlevelScene");
                check(Messages.lang() == Languages.CHI_SMPL && watch().name().contains("时光洪流怀表"), "simplified Chinese watch localization");
                check(watch().level() == 10 && watch().chargePercent() == 100, "debug +10 watch in real inventory");
                check(!watch().isEquipped(Dungeon.hero), "watch initially in backpack");
                open();
                phase++;
                break;
            case 1:
                screenshot("01-watch-in-backpack.png");
                click(EquipableItem.AC_EQUIP);
                phase++;
                break;
            case 2:
                check(watch().isEquipped(Dungeon.hero), "normal equip action installed artifact");
                unchangedTime = gameTime();
                open();
                phase++;
                break;
            case 3:
                screenshot("02-record-action.png");
                click(ChronoflowPocketWatch.AC_RECORD);
                check(ChronoflowManual.isRecording(watch()), "record button creates active session");
                check(sameTime(unchangedTime) && watch().chargePercent() == 100, "record consumes no time or energy");
                check(watchSounds.equals(List.of(Assets.Sounds.CHRONOFLOW_RECORD)), "approved record sound dispatched on successful record");
                open();
                phase++;
                break;
            case 4:
                screenshot("03-recording-actions.png");
                click(ChronoflowPocketWatch.AC_CANCEL_RECORD);
                check(!ChronoflowManual.isRecording(watch()), "cancel removes active session");
                check(sameTime(unchangedTime) && watch().chargePercent() == 50, "cancel consumes half energy but no turn");
                check(watchSounds.size() == 1 && ChronoflowManual.visualFrameCount() == 0, "cancel releases visual tape without rewind or completion sound");
                // Refill via existing artifact recharge API for next independent case.
                watch().charge(Dungeon.hero, 25f);
                check(watch().chargePercent() == 100, "artifact recharge refills the test watch");
                open();
                phase++;
                break;
            case 5:
                click(ChronoflowPocketWatch.AC_RECORD);
                check(ChronoflowManual.isRecording(watch()), "second recording started");
                oldHero = Dungeon.hero;
                oldLevel = Dungeon.level;
                oldScene = Game.scene();
                oldSprite = oldHero.sprite;
                anchorTime = gameTime();
                anchorPos = oldHero.pos;
                anchorHP = oldHero.HP;
                anchorExp = oldHero.exp;
                anchorGold = Dungeon.gold;
                anchorHeroId = oldHero.id();
                movedPos = safeAdjacent();
                phase = 51; // allow a clean, genuinely drawn anchor before moving
                break;
            case 51:
                if (ChronoflowManual.visualFrameCount() == 0) break;
                check(ChronoflowManual.visualFrameCount() == 1, "first visual frame is the clean stable anchor");
                anchorPixels = framePixels();
                screenshot("12-replay-anchor-recorded.png");
                phase = 6;
                GameScene.handleCell(movedPos);
                break;
            case 6:
                check(Dungeon.hero.pos == movedPos && gameTime() > anchorTime, "actual cell selection and actor movement advanced time");
                check(ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100,
                        "record survives one normal movement turn at full energy");
                phase = 61;
                break;
            case 61:
                check(ChronoflowManual.visualFrameCount() >= 2, "movement produced additional actual historical images");
                check(ChronoflowManual.visualFrameBytes() > 0 && ChronoflowManual.visualFrameBytes() <= ChronoflowReplay.MAX_BYTES, "visual tape stays within strict 32 MiB CPU frame budget");
                movedPixels = framePixels();
                screenshot("04-world-after-moving.png");
                open();
                phase = 7;
                break;
            case 7:
                screenshot("05-rewind-action.png");
                click(ChronoflowPocketWatch.AC_REWIND);
                check(ChronoflowManual.rewinding() && Game.switchingScene(), "rewind button requested real scene replacement");
                phase++;
                break;
            case 8:
                check(sampledNewest && sampledAnchor && testedReplayInput && presentedFrames >= 2,
                        "reverse playback reached original anchor with real distinct rendered frames");
                check(System.nanoTime()-replayStarted < 1_200_000_000L, "one-turn reverse finishes promptly");
                check(watchSounds.equals(List.of(Assets.Sounds.CHRONOFLOW_RECORD, Assets.Sounds.CHRONOFLOW_RECORD,
                        Assets.Sounds.CHRONOFLOW_REWIND, Assets.Sounds.CHRONOFLOW_COMPLETE)),
                        "three approved effects dispatched once in order on successful rewind");
                check(watchSoundTimes.get(3)-watchSoundTimes.get(2) >= plannedShortDuration
                        && watchSoundTimes.get(3)-watchSoundTimes.get(2) < plannedShortDuration+500_000_000L,
                        "completion audio follows the adaptive one-turn film");
                check(ChronoflowManual.visualFrameCount() == 0 && !GameScene.chronoflowReplayActive(),
                        "successful replay releases session and visual resources");
                check(!ChronoflowManual.rewinding() && !ChronoflowManual.isRecording(watch()), "scene callback completes and consumes recording");
                check(Dungeon.hero != oldHero && Dungeon.level != oldLevel && Game.scene() != oldScene
                        && Dungeon.hero.sprite != oldSprite && Dungeon.hero.sprite != null, "world and sprites actually rebuilt");
                check(Dungeon.hero.id() == anchorHeroId && Dungeon.hero.pos == anchorPos && Dungeon.hero.HP == anchorHP
                        && Dungeon.hero.exp == anchorExp && Dungeon.gold == anchorGold, "hero and run return to recorded instant");
                check(sameTime(anchorTime) && watch().chargePercent() == 0, "rewind consumes all energy but no turn");
                check(Actor.chronoflowAtInputGate(), "already-processed input gate follows restored hero");
                check(children(Game.scene()).stream().noneMatch(g -> g instanceof WndUseItem), "old inventory window never reopened");
                rebuiltScene = Game.scene();
                idleUntil = System.nanoTime() + 350_000_000L;
                phase++;
                break;
            case 9:
                if (System.nanoTime() < idleUntil) break;
                check(Game.scene() == rebuiltScene && sameTime(anchorTime) && Actor.chronoflowAtInputGate(),
                        "idle rendered frames do not advance actors or recreate scene again");
                screenshot("06-world-after-rewind.png");
                postRewindActionTime = gameTime();
                phase++;
                Dungeon.hero.rest(false);
                break;
            case 10:
                check(gameTime() > postRewindActionTime && Game.scene() == rebuiltScene && Dungeon.hero.ready,
                        "normal player action resumes actor thread after rewind");
                screenshot("07-input-resumed.png");
                // Test-only fixture, actual game actor and normal hero actions.
                // Use the existing generated floor, not a fabricated map.
                quietMonsters();
                refill();
                combatCell = safeAdjacent();
                Dungeon.level.drop(new Gold(13), combatCell);
                Rat rat = new Rat();
                rat.pos = combatCell;
                rat.HP = 1;
                rat.state = rat.PASSIVE;
                GameScene.add(rat);
                Buff.affect(rat, Paralysis.class, 50f);
                ratId = rat.id();
                Dungeon.observe();
                phase = 100;
                break;
            case 100:
                check(Actor.findById(ratId) instanceof Rat && Dungeon.level.heaps.get(combatCell) != null
                        && Dungeon.level.heroFOV[combatCell], "living rat and ground gold on actual visible generated floor");
                combatGold = Dungeon.gold;
                combatHeroPos = Dungeon.hero.pos;
                combatExp = Dungeon.hero.exp;
                combatAnchor = gameTime();
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_RECORD);
                check(ChronoflowManual.isRecording(watch()), "combat and loot recording started");
                phase = 101;
                break;
            case 101:
                if (ChronoflowManual.visualFrameCount() == 0) break;
                combatAnchorPixels = framePixels();
                screenshot("15-combat-anchor-rat-and-gold.png");
                attackAttempts = 1;
                GameScene.handleCell(combatCell);
                phase = 102;
                break;
            case 102:
                if (Actor.findById(ratId) != null) {
                    if (attackAttempts++ >= 5) throw new AssertionError("Normal attack did not defeat test rat");
                    GameScene.handleCell(combatCell);
                    break;
                }
                check(Dungeon.level.mobs.stream().noneMatch(m -> m.id() == ratId),
                        "ordinary hero attacks killed actual rat actor");
                check(ChronoflowManual.isRecording(watch()) && gameTime() > combatAnchor,
                        "combat advanced game time while visual recording stayed active");
                phase = 103;
                break;
            case 103:
                screenshot("16-combat-rat-killed.png");
                pickupAttempts = 1;
                GameScene.handleCell(combatCell);
                phase = 104;
                break;
            case 104:
                // Nearby visible enemies may cause the first click to move
                // onto the pile without collecting it; click again in place.
                if (Dungeon.gold == combatGold && Dungeon.level.heaps.get(combatCell) != null
                        && pickupAttempts++ < 3) {
                    GameScene.handleCell(combatCell);
                    break;
                }
                check(Dungeon.gold == combatGold+13 && Dungeon.level.heaps.get(combatCell) == null,
                        "ordinary cell action picked up actual gold heap");
                check(ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100,
                        "attack and pickup remain within recorded time");
                phase = 105;
                break;
            case 105:
                combatPresentPixels = framePixels();
                check(ChronoflowManual.visualFrameBytes() <= ChronoflowReplay.MAX_BYTES,
                        "combat and pickup visual cache also respects 32 MiB budget");
                screenshot("17-combat-gold-picked-up.png");
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_REWIND);
                check(ChronoflowManual.rewinding(), "combat rewind accepted after normal attack and pickup");
                phase = 106;
                break;
            case 106:
                check(combatNewestSeen && combatAnchorSeen, "actual combat reverse rendered both endpoints");
                Actor restored = Actor.findById(ratId);
                Heap gold = Dungeon.level.heaps.get(combatCell);
                check(restored instanceof Rat && ((Rat)restored).HP == 1 && ((Rat)restored).pos == combatCell
                        && ((Rat)restored).sprite != null, "slain rat restored with original actor identity and rendered sprite");
                check(gold != null && gold.peek() instanceof Gold && gold.peek().quantity() == 13
                        && gold.sprite != null, "collected gold restored to original rendered ground heap");
                check(Dungeon.gold == combatGold && Dungeon.hero.pos == combatHeroPos && Dungeon.hero.exp == combatExp
                        && sameTime(combatAnchor) && watch().chargePercent() == 0,
                        "combat rollback restores player gold, position, XP and time, spending watch charge once");
                phase = 111;
                break;
            case 111:
                screenshot("20-combat-restored-world.png");
                refill();
                Sample.INSTANCE.enable(false);
                mutedSoundCount = watchSounds.size();
                mutedAnchor = gameTime();
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_RECORD);
                phase = 107;
                break;
            case 107:
                if (ChronoflowManual.visualFrameCount() == 0) break;
                check(ChronoflowManual.isRecording(watch()) && watchSounds.size() == mutedSoundCount,
                        "muted recording begins silently");
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_REWIND);
                phase = 109;
                break;
            case 109:
                throw new AssertionError("Replay ended before pause-path verification");
            case 110:
                check(!GameScene.chronoflowReplayActive() && GameScene.chronoflowCanInteract(),
                        "normal input available after pausing reverse presentation");
                basicChecks = checks;
                System.out.println("PASS: " + basicChecks + " real desktop graphical Chronoflow checks");
                // Begin additional boundary cases on the same real game.
                observeMessages();
                quietMonsters();
                watch().level(0);
                refill();
                beginBoundaryRecord();
                phase = 1101;
                break;
            case 1101:
                pointerClick(nativeRecordButton(2, 0f));
                windowReadyAfter = System.nanoTime() + 350_000_000L;
                phase = 1102;
                break;
            case 1102:
                if (System.nanoTime() < windowReadyAfter) break;
                WndInfoBuff openingInfo = recordInfoWindow();
                check(GameScene.showingWindow() && sameTime(boundaryTime),
                        "tapping native buff opens status detail without taking game time");
                screenshot("08a-native-record-info.png", openingInfo);
                openingInfo.hide();
                phase = 11;
                waitTurn();
                break;
            case 11:
                checkElapsed();
                check(waitCount == 1 && ChronoflowManual.isRecording(watch()) && logCount("last_turn") == 0
                        && com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator.displayedChronoflowTurns() == 1,
                        "+0 shows one remaining turn in status bar without intermediate message");
                nativeRecordButton(1, .5f);
                windowReadyAfter = System.nanoTime() + 150_000_000L;
                phase = 1104;
                break;
            case 1104:
                if (System.nanoTime() < windowReadyAfter) break;
                screenshot("08-record-countdown.png");
                phase = 12;
                waitTurn();
                break;
            case 12:
                checkElapsed();
                check(waitCount == 2 && ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100
                        && com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator.displayedChronoflowTurns() == 0,
                        "+0 exactly two turns is still rewindable");
                pointerClick(nativeRecordButton(0, 1f));
                windowReadyAfter = System.nanoTime() + 350_000_000L;
                phase = 1103;
                break;
            case 1103:
                if (System.nanoTime() < windowReadyAfter) break;
                WndInfoBuff finalInfo = recordInfoWindow();
                check(sameTime(boundaryTime+2), "final-instant native tooltip does not advance time");
                screenshot("08b-native-record-last-instant.png", finalInfo);
                finalInfo.hide();
                boundaryHero = Dungeon.hero;
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_REWIND);
                check(ChronoflowManual.rewinding(), "+0 rewind accepted at exact limit");
                phase = 13;
                break;
            case 13:
                check(Dungeon.hero != boundaryHero && sameTime(boundaryTime) && watch().level() == 0
                        && watch().chargePercent() == 0 && !ChronoflowManual.isRecording(watch()),
                        "+0 final-turn rewind restored actual scene and paid full charge");
                observeMessages();
                refill();
                beginBoundaryRecord();
                phase = 14;
                waitTurn();
                break;
            case 14:
                checkElapsed();
                if (waitCount < 3) {
                    check(ChronoflowManual.isRecording(watch()), "+0 record remains valid before expiry");
                    waitTurn();
                    break;
                }
                unavailableAt50("+0 third turn expires and costs exactly half");
                check(logCount("last_turn") == 0 && logCount("record_expired") == 1, "+0 only expiry shown, no intermediate warning");
                check(com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator.displayedChronoflowTurns() == -1, "expired countdown removed from status bar");
                screenshot("09-record-expired.png");
                watch().level(10);
                refill();
                beginBoundaryRecord();
                phase = 15;
                waitTurn();
                break;
            case 15:
                checkElapsed();
                if (waitCount < 16) {
                    check(ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100, "+10 ordinary record remains active");
                    if (waitCount == 14) check(logCount("last_turn") == 0 && com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator.displayedChronoflowTurns() == 1, "+10 ordinary countdown at turn 14");
                    if (waitCount == 15) check(watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_REWIND), "+10 ordinary turn 15 inclusive");
                    waitTurn();
                    break;
                }
                unavailableAt50("+10 expires on ordinary turn 16");
                check(logCount("last_turn") == 0 && logCount("record_expired") == 1, "+10 only expiry shown, no intermediate warning");
                // Actual 15-turn moving +10 tape using the phone GPU path.
                System.setProperty("chronoflow.mobileReplay", "true");
                beforeMobileGpu = ChronoflowReplay.gpuCopies();
                prepareLongReplayMovement();
                refill();
                beginBoundaryRecord();
                phase = 1500;
                break;
            case 1500:
                if (ChronoflowManual.visualFrameCount() == 0) break;
                phase = 1501;
                longReplayStep();
                break;
            case 1501:
                checkElapsed();
                if (waitCount < 15) {
                    longReplayStep();
                    break;
                }
                check(Dungeon.hero.pos == longCellB, "fifteenth movement reached its real destination");
                // The graphical harness runs after drawing: all fifteen
                // movements were rendered through the real capture path.
                longRecordedFrames = ChronoflowManual.visualFrameCount();
                check(longRecordedFrames >= 16 && longRecordedFrames <= ChronoflowReplay.MAX_FRAMES
                        && ChronoflowManual.visualFrameBytes() <= ChronoflowReplay.MAX_BYTES
                        && ChronoflowReplay.gpuCopies() > beforeMobileGpu,
                        "+10 moving record has at least sixteen real GPU images, inside the memory budget");
                boundaryHero = Dungeon.hero;
                longSoundStart = System.nanoTime();
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_REWIND);
                check(ChronoflowManual.rewinding(), "+10 full 15-turn GPU rewind accepted");
                phase = 1502;
                break;
            case 1502:
                check(Dungeon.hero != boundaryHero && sameTime(boundaryTime) && watch().chargePercent() == 0,
                        "+10 full 15-turn rewind restores its original state and spends charge once");
                check(plannedLongDuration > plannedShortDuration
                        && plannedLongDuration <= ChronoflowReplayTiming.curveNanos(15,false)
                        && longPresentedFrames >= 8 && longPreviousIndex == 0,
                        "+10 adaptive GPU film presents real reverse frames and reaches anchor");
                System.out.println("R5 actual replay: "+longRecordedFrames+" captured, "+longPresentedFrames
                        +" displayed, "+plannedLongDuration/1_000_000+" ms planned; "
                        +(System.nanoTime()-longSoundStart)/1_000_000+" ms including rebuild");
                System.clearProperty("chronoflow.mobileReplay");
                Dungeon.hero.pos=longOriginalCell;
                Dungeon.hero.sprite.place(longOriginalCell);
                Dungeon.observe();
                observeMessages(); // the rebuilt GameLog owns a new signal listener list
                phase = 1503;
                break;
            case 1503:
                TimekeepersHourglass h = new TimekeepersHourglass();
                check(h.identify().collect(), "test hourglass obtained in inventory");
                h.execute(Dungeon.hero, EquipableItem.AC_EQUIP);
                phase = 16;
                break;
            case 16:
                check(watch().isEquipped(Dungeon.hero) && hourglass().isEquipped(Dungeon.hero), "watch and normal hourglass equipped together");
                refill();
                beginBoundaryRecord();
                hourglass().execute(Dungeon.hero, TimekeepersHourglass.AC_ACTIVATE);
                check(!GameScene.showingWindow() && !ChronoflowManual.timeConflict(Dungeon.hero)
                        && ChronoflowManual.isRecording(watch()) && logCount("reverse_conflict") == 1,
                        "active watch blocks hourglass before mode selection");
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_CANCEL_RECORD);
                refill();
                openHourglass();
                // Deliberately retain this stale option window while starting
                // a record through the public action path: callback guard
                // must prevent activation even when the prompt is already open.
                beginBoundaryRecord();
                phase = 17;
                break;
            case 17:
                chooseHourglass("freeze");
                check(ChronoflowManual.isRecording(watch()) && !ChronoflowManual.timeConflict(Dungeon.hero)
                        && logCount("reverse_conflict") == 1, "stale hourglass mode-selection callback cannot bypass watch");
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_CANCEL_RECORD);
                refill();
                openHourglass();
                phase = 18;
                break;
            case 18:
                chooseHourglass("freeze");
                check(Dungeon.hero.buff(TimekeepersHourglass.timeFreeze.class) != null, "real hourglass freeze activated");
                assertTimeConflict("time freeze");
                screenshot("10-hourglass-conflict.png");
                hourglass().execute(Dungeon.hero, TimekeepersHourglass.AC_ACTIVATE);
                phase = 19;
                break;
            case 19:
                check(!ChronoflowManual.timeConflict(Dungeon.hero), "time freeze ends through normal deactivation");
                openHourglass();
                phase = 20;
                break;
            case 20:
                boundaryTime = gameTime();
                chooseHourglass("stasis");
                check(Dungeon.hero.buff(TimekeepersHourglass.timeStasis.class) != null, "real hourglass stasis activated");
                assertTimeConflict("time stasis");
                phase = 21;
                break;
            case 21:
                check(!ChronoflowManual.timeConflict(Dungeon.hero) && gameTime() > boundaryTime,
                        "time skip completes through normal actor scheduling");
                check(!ChronoflowManual.isRecording(watch()), "time skip never records a watch anchor");
                Waterskin skin = Dungeon.hero.belongings.getItem(Waterskin.class);
                check(skin != null, "starting waterskin available");
                skin.fill();
                watch().cursed = true;
                observedLog.clear();
                check(skin.isFull() && !watch().tryBless(Dungeon.hero) && skin.isFull() && !watch().isBlessed(),
                        "cursed watch cannot be blessed, full waterskin untouched");
                check(!watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_RECORD) && watch().defaultAction() == null,
                        "cursed watch has no manual record action or quickslot default");
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_RECORD);
                check(!ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100 && logCount("blocked_cursed") == 1,
                        "forced cursed activation blocked without energy cost");
                watch().cursed = false;
                beginBoundaryRecord();
                boundaryLevel = Dungeon.level;
                LevelTransition exit = Dungeon.level.getTransition(LevelTransition.Type.REGULAR_EXIT);
                check(exit != null && Dungeon.level.activateTransition(Dungeon.hero, exit), "real floor exit transition requested");
                check(!ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 50 && logCount("floor_boundary") == 1,
                        "floor exit invalidates anchor before transition save");
                phase = 22;
                break;
            case 22:
                check(Dungeon.depth == 2 && Dungeon.level != boundaryLevel, "actual new floor generated and rendered");
                unavailableAt50("floor transition preserves cancellation energy, not old anchor");
                // Use the normal return/teleport scene path to reach a real
                // generated Boss floor without fighting through four floors.
                Level.beforeTransition();
                InterlevelScene.returnDepth = 5;
                InterlevelScene.returnBranch = 0;
                InterlevelScene.returnPos = -1;
                InterlevelScene.mode = InterlevelScene.Mode.RETURN;
                ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
                phase = 23;
                break;
            case 23:
                check(Dungeon.depth == 5 && Dungeon.level instanceof SewerBossLevel && !Dungeon.level.locked,
                        "real generated sewers Boss floor reached before sealed battle");
                observeMessages();
                quietMonsters();
                refill();
                beginBoundaryRecord();
                Dungeon.level.seal();
                check(Dungeon.level.locked && logCount("boss_start") == 1, "real Boss floor seal emits battle-start message");
                unavailableAt50("Boss battle start discards pre-battle anchor");
                refill();
                beginBoundaryRecord();
                phase = 24;
                waitTurn();
                break;
            case 24:
                checkElapsed();
                if (waitCount < 10) {
                    check(Dungeon.level.locked && ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100,
                            "active Boss record stays full before reduced limit");
                    if (waitCount == 9) check(logCount("last_turn") == 0 && com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator.displayedChronoflowTurns() == 1, "+10 Boss countdown at turn 9");
                    waitTurn();
                    break;
                }
                check(waitCount == 10 && ChronoflowManual.isRecording(watch()) && Dungeon.level.locked, "+10 Boss turn 10 inclusive");
                boundaryHero = Dungeon.hero;
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_REWIND);
                check(ChronoflowManual.rewinding(), "real Boss rewind accepted at reduced exact limit");
                phase = 25;
                break;
            case 25:
                check(Dungeon.hero != boundaryHero && Dungeon.depth == 5 && Dungeon.level.locked
                        && sameTime(boundaryTime) && watch().chargePercent() == 0,
                        "rewind inside sealed Boss floor restores battle context and pays full charge");
                observeMessages();
                refill();
                beginBoundaryRecord();
                phase = 26;
                waitTurn();
                break;
            case 26:
                checkElapsed();
                if (waitCount < 11) {
                    check(ChronoflowManual.isRecording(watch()), "Boss record not yet expired");
                    waitTurn();
                    break;
                }
                unavailableAt50("+10 Boss expiry is turn 11, not normal turn 16");
                check(logCount("last_turn") == 0 && logCount("record_expired") == 1, "Boss only expiry shown, no intermediate warning");
                refill();
                beginBoundaryRecord();
                Dungeon.level.unseal();
                check(!Dungeon.level.locked && logCount("boss_end") == 1, "real Boss unseal emits battle-end message");
                unavailableAt50("battle end discards in-battle anchor");
                refill();
                beginBoundaryRecord();
                boundaryHero = Dungeon.hero;
                ((GameScene) Game.scene()).onPause();
                check(!ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 50
                        && logCount("record_cancelled") == 1, "normal pause/exit save cancels recording exactly once");
                savedWatchCharge = watch().chargePercent();
                InterlevelScene.mode = InterlevelScene.Mode.CONTINUE;
                ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
                phase = 27;
                break;
            case 27:
                check(Dungeon.hero != boundaryHero && Dungeon.depth == 5 && watch().chargePercent() == savedWatchCharge
                        && !ChronoflowManual.isRecording(watch()), "real disk save reload retains half charge and no active anchor");
                check(watch().level() == 10 && !Dungeon.level.locked, "reloaded post-Boss state still outside battle");
                screenshot("11-boundaries-complete.png");
                preBlessChecks = checks;
                quietMonsters();
                watch().level(0); // blessing has 15-turn limit regardless of level
                refill();
                Ankh ankh = new Ankh();
                ankh.bless();
                check(ankh.collect(), "test fixture owns vanilla blessed Ankh");
                ankhUses = Statistics.ankhsUsed;
                skin().fill();
                check(watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_BLESS)
                        && !watch().isBlessed(), "full waterskin exposes real blessing action");
                blessingStarted = gameTime();
                open();
                phase = 28;
                break;
            case 28:
                screenshot("21-bless-watch-action.png");
                click(ChronoflowPocketWatch.AC_BLESS);
                check(watch().isBlessed() && !skin().isFull(), "blessing click consumes full waterskin");
                phase = 29;
                break;
            case 29:
                check(sameTime(blessingStarted + 1) && watch().isBlessed()
                        && watch().name().contains("受祝福") && watch().info().equals(Messages.get(watch(), "desc_blessed")) && watch().info().endsWith("重新拥有可能。"),
                        "one-turn vanilla-style blessing and independent Chinese description");
                System.setProperty("chronoflow.testtools", "true");
                check(watch().info().equals(Messages.get(watch(), "desc_blessed"))
                        && !watch().info().contains("若怀表能量已满"),
                        "test-tools mode also shows only the updated poetic blessing text");
                System.clearProperty("chronoflow.testtools");
                check(watch().glowing() != null && !watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_BLESS),
                        "blessed glow and unavailable repeat blessing");
                screenshot("22-blessed-watch.png");
                blessingGold = Dungeon.gold;
                boundaryTime = gameTime();
                waitCount = 0;
                phase = 30;
                waitTurn();
                break;
            case 30:
                checkElapsed();
                if (waitCount < 17) { waitTurn(); break; }
                check(ChronoflowBlessing.checkpointCount() >= 15, "rolling history records each standard turn");
                boundaryTime = gameTime();
                beforeMobileGpu = ChronoflowReplay.gpuCopies();
                System.setProperty("chronoflow.mobileReplay", "true");
                phase = 300;
                Dungeon.hero.rest(true);
                break;
            case 300:
                // If an ordinary game event interrupted resting, resume the
                // real long-rest command, never simulate elapsed actor time.
                if (gameTime() < boundaryTime+50) {
                    Dungeon.hero.rest(true);
                    break;
                }
                // At least fifty turns passed. This path still verifies
                // history if the rest was interrupted on the final turn.
                check(ChronoflowBlessing.checkpointCount() >= 15,
                        "auto-rest progression preserves rolling history at the next input gate: "+ChronoflowBlessing.debugHistory());
                fatalTarget = gameTime()-15;
                lethalHit();
                check(ChronoflowBlessing.pending() && Dungeon.hero.isAlive()
                        && Math.abs(ChronoflowBlessing.pendingTargetTime()-fatalTarget)<1e-4,
                        "lethal damage after long auto-rest selects recent fifteen-turn checkpoint");
                phase = 31;
                break;
            case 31:
                verifyBlessedRewind(fatalTarget, false);
                check(autoRestObserved, "actual long-rest execution advanced beyond fifteen turns without awaiting player input");
                check(ChronoflowReplay.gpuCopies() > beforeMobileGpu,
                        "mobile sampling copies real rendered frames GPU-to-GPU without CPU readback");
                System.clearProperty("chronoflow.mobileReplay");
                check(Dungeon.gold == blessingGold && watch().level() == 0 && !skin().isFull(),
                        "ordinary death rollback restores gold but not the consumed blessing water");
                screenshot("23-blessed-ordinary-restored.png");
                newBlessing();
                phase = 32;
                break;
            case 32:
                check(watch().isBlessed() && watch().chargePercent() == 100, "can purchase another blessing with fresh full dew");
                boundaryTime = gameTime();
                waitCount = 0;
                phase = 33;
                waitTurn();
                break;
            case 33:
                checkElapsed();
                if (waitCount < 16) { waitTurn(); break; }
                Dungeon.level.seal();
                bossBoundaryTime = gameTime();
                check(Dungeon.level.locked && ChronoflowBlessing.checkpointCount() == 0,
                        "boss seal invalidates all preceding automatic history");
                phase = 34;
                break;
            case 34:
                boundaryTime = bossBoundaryTime;
                waitCount = 0;
                phase = 35;
                waitTurn();
                break;
            case 35:
                checkElapsed();
                if (waitCount < 5) { waitTurn(); break; }
                check(ChronoflowBlessing.checkpointCount() >= 5, "sealed combat has its own automatic history");
                fatalTarget = bossBoundaryTime;
                fatalHero = Dungeon.hero;
                Dungeon.hero.HP = 1;
                Buff.affect(Dungeon.hero, Poison.class).set(30f);
                Dungeon.hero.rest(false); // actual scheduled poison actor will deal lethal damage
                phase = 36;
                break;
            case 36:
                if (Dungeon.hero == fatalHero && Dungeon.hero.isAlive()
                        && Dungeon.hero.buff(Poison.class) != null) { Dungeon.hero.rest(false); break; }
                verifyBlessedRewind(fatalTarget, true);
                check(Dungeon.hero.buff(Poison.class) == null, "scheduled lethal poison reverted to sealed battle start");
                screenshot("24-blessed-boss-start-restored.png");
                newBlessing();
                phase = 37;
                break;
            case 37:
                boundaryTime = gameTime();
                waitCount = 0;
                phase = 38;
                waitTurn();
                break;
            case 38:
                checkElapsed();
                if (waitCount < 4) { waitTurn(); break; }
                Dungeon.level.unseal();
                bossBoundaryTime = gameTime();
                check(!Dungeon.level.locked && ChronoflowBlessing.checkpointCount() == 0,
                        "boss unseal discards sealed-battle automatic history");
                phase = 39;
                break;
            case 39:
                boundaryTime = bossBoundaryTime;
                waitCount = 0;
                phase = 40;
                waitTurn();
                break;
            case 40:
                checkElapsed();
                if (waitCount < 3) { waitTurn(); break; }
                fatalTarget = bossBoundaryTime;
                lethalHit();
                check(ChronoflowBlessing.pending() && Math.abs(ChronoflowBlessing.pendingTargetTime()-fatalTarget)<1e-4,
                        "post-boss lethal rewind cannot target completed battle");
                phase = 41;
                break;
            case 41:
                verifyBlessedRewind(fatalTarget, false);
                screenshot("25-blessed-boss-end-restored.png");
                // A 0%-charge blessing is paid for by the waterskin,
                // and must now take priority over a native blessed Ankh.
                skin().fill();
                watch().execute(Dungeon.hero, ChronoflowPocketWatch.AC_BLESS);
                phase = 42;
                break;
            case 42:
                check(watch().isBlessed() && watch().chargePercent() < 100, "undercharged watch can be blessed");
                boundaryTime = gameTime();
                waitCount = 0;
                phase = 420;
                waitTurn();
                break;
            case 420:
                checkElapsed();
                if (waitCount < 2) { waitTurn(); break; }
                watch().consumeChronoflowCharge(100);
                check(watch().chargePercent() == 0 && !watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_RECORD),
                        "zero-charge watch cannot start a manual record");
                lethalHit();
                fatalTarget = ChronoflowBlessing.pendingTargetTime();
                check(ChronoflowBlessing.pending() && Double.isFinite(fatalTarget)
                        && fatalTarget <= boundaryTime+1e-4 && fatalTarget >= boundaryTime-1.0001,
                        "zero-charge blessing intercepts lethal damage with valid history");
                phase = 421;
                break;
            case 421:
                verifyBlessedRewind(fatalTarget, false);
                check(!skin().isFull(), "zero-charge rescue does not return blessing water");
                newBlessing();
                phase = 43;
                break;
            case 43:
                // A full watch without a valid target still cannot invent one.
                check(watch().isBlessed() && watch().chargePercent()==100 && ankh()!=null,
                        "fresh blessing and original fallback Ankh available");
                ChronoflowBlessing.clearHistory();
                lethalHit();
                check(!ChronoflowBlessing.pending() && Dungeon.hero == fatalHero && Dungeon.hero.isAlive()
                        && ankh() == null && Statistics.ankhsUsed == ankhUses+1
                        && watch().isBlessed() && watch().chargePercent() == 100,
                        "blessed watch with no valid history defers to original Ankh without charge/blessing cost");
                screenshot("26-blessed-fallback.png");
                System.out.println("PASS: " + (checks - preBlessChecks) + " additional blessed lethal-hit checks");
                preCurseChecks = checks;
                Buff.detach(Dungeon.hero, Invulnerability.class);
                quietMonsters();
                watch().cursed = true;
                watch().cursedKnown = true;
                watch().consumeChronoflowCharge(100);
                check(watch().chargePercent() == 0 && watch().defaultAction() == null
                        && !watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_RECORD)
                        && watch().desc().contains("指针时不时地逆向转动"), "cursed zero-charge watch exposes no active action");
                curseStream(5,5);
                phase = 144;
                break;
            case 144:
                if (ChronoflowCurse.checkpointCount() == 0 || !ChronoflowCurse.hasVisualCheckpoint(gameTime())) break;
                curseAnchor = gameTime();
                curseHero = Dungeon.hero;
                curseGold = Dungeon.gold;
                curseAnchorRng = ChronoflowCurse.checkpointRandomState(curseAnchor);
                check(curseAnchorRng != null, "read exact serialized checkpoint RNG");
                curseSoundStart = watchSounds.size();
                curseFilmSeen = false;
                waitCount = 0;
                phase = 145;
                waitTurn();
                break;
            case 145:
                if (Dungeon.hero == curseHero) {
                    if (!ChronoflowCurse.hasVisualCheckpoint(gameTime())) break;
                    check(sameTime(curseAnchor + waitCount) && waitCount < 5, "no premature cursed trigger");
                    if (waitCount == 2) Dungeon.gold += 17;
                    waitTurn();
                    break;
                }
                check(waitCount == 5 && sameTime(curseAnchor), "actual seeded curse rolled five and restored exactly five turns");
                check(Dungeon.gold == curseGold && watch().cursed && watch().chargePercent() == 0
                        && watch().isBlessed() && Dungeon.hero.isAlive(), "cursed rollback restored world, no charge/blessing spent");
                check(java.util.Arrays.equals(curseAnchorRng, Random.captureState()),
                        "cursed film leaves exact checkpoint gameplay RNG unchanged");
                check(ChronoflowCurse.randomState() == curseExpectedState && Math.abs(ChronoflowCurse.cooldownRemaining()-30)<1e-4,
                        "curse stream and full cooldown survived the world restore");
                check(curseFilmSeen, "short curse replay displayed actual captured history");
                check(watchSounds.size() == curseSoundStart+2
                        && watchSounds.get(curseSoundStart).equals(Assets.Sounds.CHRONOFLOW_REWIND)
                        && watchSounds.get(curseSoundStart+1).equals(Assets.Sounds.CHRONOFLOW_COMPLETE),
                        "short curse film plays only rewind and completion sounds; observed " + watchSounds.subList(curseSoundStart, watchSounds.size()));
                long curseDuration = watchSoundTimes.get(curseSoundStart+1)-watchSoundTimes.get(curseSoundStart);
                check(curseDuration >= ChronoflowReplayTiming.MIN_NANOS
                        && curseDuration < 1_450_000_000L,
                        "curse film is shortened according to recorded images");
                screenshot("28-curse-restored.png");
                curseHero = Dungeon.hero;
                waitCount = 0;
                phase = 146;
                waitTurn();
                break;
            case 146:
                check(Dungeon.hero == curseHero && sameTime(curseAnchor+waitCount)
                        && ChronoflowCurse.randomState() == curseExpectedState
                        && Math.abs(ChronoflowCurse.cooldownRemaining()-(30-waitCount))<1e-4,
                        "replayed turn advances independent cooldown without rerolling");
                if (waitCount < 3) { waitTurn(); break; }
                curseSavedCooldown = ChronoflowCurse.cooldownRemaining();
                ((GameScene)Game.scene()).onPause();
                check(ChronoflowCurse.checkpointCount() == 0, "pause clears curse history without resetting ledger");
                InterlevelScene.mode = InterlevelScene.Mode.CONTINUE;
                ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
                phase = 147;
                break;
            case 147:
                check(Dungeon.hero != curseHero && watch().cursed && watch().chargePercent() == 0
                        && ChronoflowCurse.randomState() == curseExpectedState
                        && Math.abs(ChronoflowCurse.cooldownRemaining()-curseSavedCooldown)<1e-4,
                        "actual disk reload preserves nonrewindable cooldown and RNG state");
                Dungeon.level.seal();
                check(ChronoflowCurse.checkpointCount() == 0, "Boss seal discards curse history");
                curseHero = Dungeon.hero;
                boundaryTime = gameTime();
                waitCount = 0;
                quietMonsters();
                phase = 148;
                waitTurn();
                break;
            case 148:
                checkElapsed();
                check(Dungeon.hero == curseHero && Dungeon.level.locked
                        && ChronoflowCurse.randomState() == curseExpectedState
                        && ChronoflowCurse.checkpointCount() == 0,
                        "curse never rolls or records in sealed combat");
                if (waitCount < 28) { waitTurn(); break; }
                check(ChronoflowCurse.cooldownRemaining() == 0, "independent cooldown elapses in combat");
                screenshot("29-curse-boss-blocked.png");
                Dungeon.level.unseal();
                check(ChronoflowCurse.checkpointCount() == 0, "Boss end clears history before first new anchor");
                // Seed a new known single first eligible roll for the boundary fixture.
                curseStream(1,5);
                phase = 150;
                break;
            case 150:
                if (ChronoflowCurse.checkpointCount() == 0 || !ChronoflowCurse.hasVisualCheckpoint(gameTime())) break;
                curseAnchor = gameTime();
                curseHero = Dungeon.hero;
                curseFilmSeen = false;
                phase = 151;
                Dungeon.hero.rest(true); // pre-action checkpoint on actual auto-rest actor path
                break;
            case 151:
                check(Dungeon.hero != curseHero && sameTime(curseAnchor) && !Dungeon.level.locked
                        && ChronoflowCurse.randomState() == curseExpectedState && ChronoflowCurse.cooldownRemaining() == 30,
                        "five-turn curse clamps to one available post-battle turn, never revives battle");
                screenshot("31-curse-boundary-restored.png");
                System.out.println("PASS: " + (checks - preCurseChecks) + " additional cursed rewind and persistent ledger checks");
                preFragmentChecks=checks;
                // Test fixture replaces the previously manipulated +10 test
                // watch with a fresh +0 watch. No run budget is reset.
                watch().cursed=false;
                check(watch().doUnequip(Dungeon.hero, false, true), "fixture removes old watch through actual unequip");
                phase=152;
                break;
            case 152:
                check(Dungeon.hero.belongings.getItem(ChronoflowPocketWatch.class)==null
                        && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count==0, "no watch and no spent natural fragment budget");
                double noWatchTime=gameTime();
                check(!new TemporalFragment().doPickUp(Dungeon.hero,Dungeon.hero.pos) && sameTime(noWatchTime)
                        && Dungeon.hero.belongings.getItem(TemporalFragment.class)==null,
                        "no-watch pickup fails without consuming fragment or time");
                ChronoflowPocketWatch fresh=new ChronoflowPocketWatch();
                check(fresh.identify().collect() && fresh.level()==0 && fresh.chargePercent()==100,
                        "fresh +0 watch acquired in inventory at full charge");
                fresh.execute(Dungeon.hero,EquipableItem.AC_EQUIP);
                phase=153;
                break;
            case 153:
                check(watch().isEquipped(Dungeon.hero) && watch().fragmentsGenerated()==0, "fresh equipped watch starts empty fragment budget");
                // Real interlevel scene path to a newly generated ordinary
                // Prison floor, late enough for at least one catch-up drop.
                Level.beforeTransition();
                InterlevelScene.returnDepth=6;
                InterlevelScene.returnBranch=0;
                InterlevelScene.returnPos=-1;
                InterlevelScene.mode=InterlevelScene.Mode.RETURN;
                ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
                phase=154;
                break;
            case 154:
                check(Dungeon.depth==6 && Dungeon.branch==0 && watch().level()==0, "real new ordinary floor after acquiring watch");
                floorFragmentCount=groundFragments();
                fragmentBudget=Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count;
                check(floorFragmentCount>0 && floorFragmentCount==fragmentBudget
                        && fragmentBudget==ChronoflowFragmentPlan.drops(Dungeon.seed,6,0,true,0,0)
                        && watch().fragmentsGenerated()==fragmentBudget, "actual late-acquisition seeded fragment count and shared budget");
                fragmentCell=-1;
                for (Heap fragmentCandidate : Dungeon.level.heaps.valueList()) {
                    if (fragmentCandidate.peek() instanceof TemporalFragment) { fragmentCell=fragmentCandidate.pos; break; }
                }
                check(fragmentCell>=0 && Dungeon.level.heaps.get(fragmentCell).sprite!=null,
                        "actual fragment has a rendered heap sprite on generated floor");
                quietMonsters();
                // Deterministic fixture positions the actor on the naturally
                // placed heap; opening/collecting still uses the normal cell action.
                Dungeon.hero.pos=fragmentCell;
                Dungeon.hero.sprite.place(fragmentCell);
                Dungeon.observe();
                phase=155;
                break;
            case 155:
                screenshot("32-natural-fragment.png");
                Heap fragmentHeap=Dungeon.level.heaps.get(fragmentCell);
                if (fragmentHeap.type==Heap.Type.CHEST) GameScene.handleCell(fragmentCell);
                phase=156;
                break;
            case 156:
                check(Dungeon.level.heaps.get(fragmentCell).type==Heap.Type.HEAP
                        && Dungeon.level.heaps.get(fragmentCell).peek() instanceof TemporalFragment,
                        "opened/generated ground fragment available for normal pickup");
                naturalFragmentId=((TemporalFragment)Dungeon.level.heaps.get(fragmentCell).peek()).ensureIdentity();
                fragmentAnchor=gameTime();
                fragmentHero=Dungeon.hero;
                observeMessages();
                watch().execute(Dungeon.hero,ChronoflowPocketWatch.AC_RECORD);
                check(ChronoflowManual.isRecording(watch()) && sameTime(fragmentAnchor), "+0 record begins before collecting fragment");
                phase=157;
                break;
            case 157:
                if (ChronoflowManual.visualFrameCount()==0) break;
                screenshot("33-fragment-before-pickup.png");
                pickupAttempts=1;
                // Use the ordinary cell-selector path, with the hero in place.
                GameScene.handleCell(fragmentCell);
                phase=158;
                break;
            case 158:
                if (watch().level()==0 && sameTime(fragmentAnchor)
                        && Dungeon.level.heaps.get(fragmentCell)!=null && pickupAttempts++<3) {
                    GameScene.handleCell(fragmentCell);
                    break;
                }
                check(watch().level()==1 && Dungeon.level.heaps.get(fragmentCell)==null
                        && Dungeon.hero.belongings.getItem(TemporalFragment.class)==null
                        && ChronoflowFragmentLedger.consumed(naturalFragmentId),
                        "normal fragment pickup upgrades directly without entering inventory (level="
                        +watch().level()+", heap="+Dungeon.level.heaps.get(fragmentCell)+", elapsed="+(gameTime()-fragmentAnchor)+")");
                check(sameTime(fragmentAnchor+1), "normal fragment pickup spends one standard turn; elapsed="+(gameTime()-fragmentAnchor));
                check(ChronoflowManual.isRecording(watch()) && watch().chargePercent()==100
                        && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count==fragmentBudget, "pickup keeps record active and does not consume extra slot or charge");
                check(observedLog.contains(GLog.POSITIVE + Messages.get(TemporalFragment.class,"levelup")), "poetic fragment message shown in the real log");
                screenshot("34-fragment-upgraded.png");
                watch().execute(Dungeon.hero,ChronoflowPocketWatch.AC_REWIND);
                check(ChronoflowManual.rewinding(),"rewind accepted after fragment absorption");
                phase=159;
                break;
            case 159:
                check(Dungeon.hero!=fragmentHero && sameTime(fragmentAnchor) && watch().level()==1
                        && watch().chargePercent()==0 && Dungeon.level.heaps.get(fragmentCell)==null
                        && groundFragments()==floorFragmentCount-1 && Dungeon.hero.belongings.getItem(TemporalFragment.class)==null
                        && ChronoflowFragmentLedger.consumed(naturalFragmentId),
                        "actual rewind preserves upgrade and absorbed fragment stays absent, costs full charge");
                check(Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count==fragmentBudget
                        && watch().fragmentsGenerated()==fragmentBudget,"generation budget not duplicated by rewind");
                screenshot("35-fragment-permanently-absorbed.png");
                check(!ChronoflowFragmentLedger.consume(naturalFragmentId)
                        && watch().level()==1 && watch().chargePercent()==0,
                        "the original identity cannot be absorbed a second time");
                phase=160;
                break;
            case 160:
                check(watch().level()==1 && sameTime(fragmentAnchor) && watch().chargePercent()==0
                        && groundFragments()==floorFragmentCount-1, "no duplicate upgrade or recharge after rewind");
                fragmentHero=Dungeon.hero;
                ((GameScene)Game.scene()).onPause();
                InterlevelScene.mode=InterlevelScene.Mode.CONTINUE;
                ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
                phase=161;
                break;
            case 161:
                check(Dungeon.hero!=fragmentHero && Dungeon.depth==6 && watch().level()==1
                        && watch().fragmentsGenerated()==fragmentBudget
                        && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count==fragmentBudget
                        && groundFragments()==floorFragmentCount-1
                        && ChronoflowFragmentLedger.consumed(naturalFragmentId)
                        && Dungeon.hero.belongings.getItem(TemporalFragment.class)==null,
                        "actual disk reload preserves upgrade and global fragment budget without recreating collected fragment");
                screenshot("36-fragment-reloaded.png");
                System.out.println("PASS: " + (checks - preFragmentChecks) + " additional natural fragment pickup/rewind/save checks");
                check(!watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_TEST_TOOLS),
                        "normal desktop opt-in watch has no test tools unless separately requested");
                System.setProperty("chronoflow.testtools", "true");
                check(watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_TEST_TOOLS),
                        "explicit test-tools flag exposes the localized watch action");
                unchangedTime=gameTime();
                openTestMenu();
                phase=162;
                break;
            case 162:
                screenshot("37-playtest-tools.png");
                clickTestOption("test_refill");
                check(watch().chargePercent()==100 && sameTime(unchangedTime), "debug UI refills watch without advancing game time");
                openTestMenu();
                phase=163;
                break;
            case 163:
                int beforeToolsFragments=groundFragments();
                clickTestOption("test_fragment");
                check(groundFragments()==beforeToolsFragments+1 && sameTime(unchangedTime)
                        && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count==fragmentBudget,
                        "debug UI creates a real ground fragment without consuming turn or natural drop budget");
                openTestMenu();
                phase=164;
                break;
            case 164:
                skin().empty();
                clickTestOption("test_dew");
                check(skin().isFull() && sameTime(unchangedTime), "debug UI fills actual waterskin without changing time");
                openTestMenu();
                phase=165;
                break;
            case 165:
                clickTestOption("test_curse");
                check(watch().cursed && !watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_RECORD),
                        "test curse still applies ordinary cursed-watch restrictions");
                openTestMenu();
                phase=166;
                break;
            case 166:
                clickTestOption("test_uncurse");
                check(!watch().cursed && sameTime(unchangedTime), "debug UI removes watch curse");
                openTestMenu();
                phase=167;
                break;
            case 167:
                clickTestOption("test_maxlevel");
                check(watch().level()==10 && sameTime(unchangedTime), "debug UI provides max level immediately");
                watch().execute(Dungeon.hero,ChronoflowPocketWatch.AC_RECORD);
                check(ChronoflowManual.isRecording(watch())
                        && !watch().actions(Dungeon.hero).contains(ChronoflowPocketWatch.AC_TEST_TOOLS),
                        "test tools cannot alter an active recording");
                watch().execute(Dungeon.hero,ChronoflowPocketWatch.AC_CANCEL_RECORD);
                System.clearProperty("chronoflow.testtools");
                // Return to floor one, then execute the actual chasm transition
                // with a +10 blessed watch at 16% charge and two HP.
                Level.beforeTransition();
                InterlevelScene.returnDepth=1;
                InterlevelScene.returnBranch=0;
                InterlevelScene.returnPos=-1;
                InterlevelScene.mode=InterlevelScene.Mode.RETURN;
                ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
                phase=168;
                break;
            case 168:
                check(Dungeon.depth == 1, "fall test starts on actual first floor");
                quietMonsters();
                newBlessing();
                phase=169;
                break;
            case 169:
                check(watch().isBlessed() && watch().chargePercent() == 100 && watch().level()==10,
                        "fall fixture has +10 blessed watch");
                watch().consumeChronoflowCharge(84);
                check(watch().chargePercent()==16, "reported lethal-fall condition: 16% charge");
                Dungeon.hero.HP=2;
                Dungeon.hero.HT=100;
                fatalTarget=gameTime();
                fatalHero=Dungeon.hero;
                ankhUses=Statistics.ankhsUsed;
                com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm.heroFall(Dungeon.hero.pos);
                phase=170;
                break;
            case 170:
                check(Dungeon.depth == 1 && Dungeon.hero != fatalHero && Dungeon.hero.HP > 0
                        && !watch().isBlessed() && watch().chargePercent() == 0
                        && Statistics.ankhsUsed == ankhUses && Dungeon.hero.buff(
                        com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm.Falling.class) == null,
                        "actual 16%-charge lethal fall across floors returns to source, clears energy and consumes only blessing");
                screenshot("38-blessed-fall-restored.png");
                newBlessing();
                phase=171;
                break;
            case 171:
                check(Dungeon.depth==1 && watch().isBlessed() && watch().chargePercent()==100,
                        "fresh full-charge blessing for survived-landing test");
                // Actual impact is 5 damage (10 HP, 20 HT) and cannot kill
                // outright. Existing bleed ticks before the gate are survivable.
                Dungeon.hero.HP=10;
                Dungeon.hero.HT=20;
                fatalHero=Dungeon.hero;
                fatalTarget=gameTime();
                ankhUses=Statistics.ankhsUsed;
                com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm.heroFall(Dungeon.hero.pos);
                phase=172;
                break;
            case 172:
                check(Dungeon.depth==2 && Dungeon.hero==fatalHero && Dungeon.hero.isAlive()
                        && Dungeon.hero.HP<10 && Dungeon.hero.buff(
                        com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm.Falling.class)==null
                        && watch().isBlessed(), "ordinary fall survived; blessing not spent on landing");
                // Reproduce the reported one-HP aftermath. A real scheduled,
                // chasm-origin Bleeding actor supplies the lethal next tick.
                Dungeon.hero.HP=1;
                Buff.affect(Dungeon.hero, Bleeding.class).set(12f,
                        com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm.class);
                Dungeon.hero.rest(false);
                phase=173;
                break;
            case 173:
                check(Dungeon.depth==1 && Dungeon.hero != fatalHero && Dungeon.hero.isAlive()
                        && !watch().isBlessed() && watch().chargePercent()==0
                        && Statistics.ankhsUsed==ankhUses,
                        "one-HP survivor of chasm impact dies next turn: real bleeding rewinds upstairs, clears blessing and energy");
                screenshot("40-delayed-fall-restored.png");
                newBlessing();
                phase=174;
                break;
            case 174:
                check(Dungeon.depth==1 && watch().isBlessed(), "fresh blessing for cross-floor expiry check");
                Dungeon.hero.HP=20;
                Dungeon.hero.HT=20;
                com.shatteredpixel.shatteredpixeldungeon.levels.features.Chasm.heroFall(Dungeon.hero.pos);
                phase=175;
                break;
            case 175:
                check(Dungeon.depth==2 && Dungeon.hero.isAlive() && watch().isBlessed(),
                        "third actual fall survived");
                Buff.detach(Dungeon.hero, Bleeding.class);
                quietMonsters();
                Dungeon.hero.HP=Dungeon.hero.HT;
                boundaryTime=gameTime();
                waitCount=0;
                phase=176;
                waitTurn();
                break;
            case 176:
                checkElapsed();
                if (waitCount<3) { waitTurn(); break; }
                lethalHit();
                check(ChronoflowBlessing.pending(), "expired fall window still permits ordinary valid same-floor rescue");
                phase=177;
                break;
            case 177:
                check(Dungeon.depth==2 && Dungeon.hero!=fatalHero && Dungeon.hero.isAlive()
                        && !watch().isBlessed() && watch().chargePercent()==0,
                        "death after fall grace expires rewinds within destination, never upstairs");
                passed = true;
                System.out.println("PASS: " + (checks - basicChecks) + " additional real desktop boundary checks");
                System.out.println("PASS: " + checks + " total real desktop graphical and boundary checks");
                Gdx.app.exit();
                phase++;
                break;
            default:
                break;
        }
    }

    public static void main(String[] args) throws Exception {
        Path scratch = java.nio.file.Files.createTempDirectory("chronoflow-graphical-");
        Path screenshots = Path.of(System.getProperty("chronoflow.screenshots")).toAbsolutePath();
        java.nio.file.Files.createDirectories(screenshots);
        String base = scratch.toString() + "/";
        System.setProperty("chronoflow.playtest", "true");
        System.setProperty("chronoflow.level", "10");
        Game.version = System.getProperty("Specification-Version");
        Game.versionCode = Integer.parseInt(System.getProperty("Implementation-Version"));
        SPDSettings.set(new Lwjgl3Preferences(new Lwjgl3FileHandle(base + SPDSettings.DEFAULT_PREFS_FILE, Files.FileType.Absolute)));
        FileUtils.setDefaultFileProperties(Files.FileType.Absolute, base);
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Chronoflow graphical smoke — disposable test");
        config.setWindowedMode(960, 640);
        config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 3, 0);
        config.setForegroundFPS(60);
        config.setIdleFPS(60);
        config.disableAudio(true);
        config.setPreferencesConfig(base, Files.FileType.Absolute);
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            error.printStackTrace();
            backgroundFailure = error;
        });
        try {
            new Lwjgl3Application(new ChronoflowGraphicalSmoke(screenshots), config);
            if (!passed || backgroundFailure != null) throw new AssertionError("Desktop smoke did not finish successfully", backgroundFailure);
        } catch (Throwable failure) {
            failure.printStackTrace();
            // The actor thread can survive an assertion in the GL loop.
            // Fail immediately instead of waiting for the CI timeout.
            System.exit(1);
        }
    }
}
