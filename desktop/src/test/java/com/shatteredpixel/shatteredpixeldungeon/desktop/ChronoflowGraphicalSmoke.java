package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Preferences;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.items.EquipableItem;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowManual;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RedButton;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndUseItem;
import com.watabou.input.PointerEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.noosa.Scene;
import com.watabou.utils.FileUtils;
import com.watabou.utils.PathFinder;
import com.watabou.utils.Point;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;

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
    private final long deadline = System.nanoTime() + 75_000_000_000L;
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
        RedButton button = found.get(0);
        Point center = button.camera().cameraToScreen((button.left() + button.right()) / 2f,
                (button.top() + button.bottom()) / 2f);
        PointerEvent.addPointerEvent(new PointerEvent(center.x, center.y, 9001, PointerEvent.Type.DOWN, PointerEvent.LEFT));
        PointerEvent.addPointerEvent(new PointerEvent(center.x, center.y, 9001, PointerEvent.Type.UP, PointerEvent.LEFT));
        PointerEvent.processPointerEvents();
        check(window.parent == null, "action closes its item window: " + action);
        window = null;
    }

    private void screenshot(String filename) {
        Pixmap pixmap = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
        try {
            PixmapIO.writePNG(Gdx.files.absolute(screenshots.resolve(filename).toString()), pixmap, 6, true);
            if (window != null) {
                // Verify a genuinely rendered item window instead of a
                // single-colour backing rectangle captured before its camera.
                Camera c = window.camera();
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
                check(colours.size() >= 12, "item window visibly rendered in framebuffer: " + filename);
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
        if (!(Game.scene() instanceof GameScene) || !GameScene.chronoflowCanInteract()) return;
        if (window != null && System.nanoTime() < windowReadyAfter) return;
        try {
            advance();
        } catch (Exception e) {
            throw new AssertionError("Graphical stage " + phase, e);
        }
    }

    private void advance() throws Exception {
        switch (phase) {
            case 0:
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
                open();
                phase++;
                break;
            case 4:
                screenshot("03-recording-actions.png");
                click(ChronoflowPocketWatch.AC_CANCEL_RECORD);
                check(!ChronoflowManual.isRecording(watch()), "cancel removes active session");
                check(sameTime(unchangedTime) && watch().chargePercent() == 50, "cancel consumes half energy but no turn");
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
                phase++;
                GameScene.handleCell(movedPos);
                break;
            case 6:
                check(Dungeon.hero.pos == movedPos && gameTime() > anchorTime, "actual cell selection and actor movement advanced time");
                check(ChronoflowManual.isRecording(watch()) && watch().chargePercent() == 100,
                        "record survives one normal movement turn at full energy");
                screenshot("04-world-after-moving.png");
                open();
                phase++;
                break;
            case 7:
                screenshot("05-rewind-action.png");
                click(ChronoflowPocketWatch.AC_REWIND);
                check(ChronoflowManual.rewinding() && Game.switchingScene(), "rewind button requested real scene replacement");
                phase++;
                break;
            case 8:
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
                passed = true;
                System.out.println("PASS: " + checks + " real desktop graphical Chronoflow checks");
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
        config.setForegroundFPS(60);
        config.setIdleFPS(60);
        config.disableAudio(true);
        config.setPreferencesConfig(base, Files.FileType.Absolute);
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            error.printStackTrace();
            backgroundFailure = error;
        });
        new Lwjgl3Application(new ChronoflowGraphicalSmoke(screenshots), config);
        if (!passed || backgroundFailure != null) throw new AssertionError("Desktop smoke did not finish successfully", backgroundFailure);
    }
}
