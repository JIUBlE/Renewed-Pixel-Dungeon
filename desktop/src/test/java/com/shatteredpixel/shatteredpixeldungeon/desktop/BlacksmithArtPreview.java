package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3FileHandle;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Preferences;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.levels.CavesBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.MobSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.watabou.gltextures.SmartTexture;
import com.watabou.input.PointerEvent;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.Group;
import com.watabou.noosa.TextureFilm;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.FileUtils;
import com.watabou.utils.Point;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/**
 * Isolated desktop-only art acceptance screenshot.
 * Runs a real INDEV test save and the real floor-15 GameScene; art stand-ins
 * use the actual CharSprite renderer, are not actors, and cannot affect gameplay.
 */
public final class BlacksmithArtPreview extends ShatteredPixelDungeon {
    private static volatile Throwable failure;
    private static boolean passed;
    private final Path screenshots;
    private final Path art;
    private final long deadline = System.nanoTime() + 150_000_000_000L;
    private long nextAt;
    private int stage;
    private ActivationSprite activation;
    private WalkSprite walker;
    private Group mobLayer;
    private int motionCell, walkCell;
    private int activationFrames, walkFrames;
    private boolean walkingBack;
    private float centerX, centerY;
    private final Set<Integer> used = new HashSet<>();

    private BlacksmithArtPreview(Path screenshots, Path art) {
        super(new DesktopPlatformSupport());
        this.screenshots = screenshots;
        this.art = art;
    }

    @Override public void create() {
        SPDSettings.language(Languages.CHI_SMPL);
        SPDSettings.music(false);
        SPDSettings.soundFx(false);
        SPDSettings.intro(false);
        SPDSettings.interfaceSize(0);
        SPDSettings.challenges(0);
        super.create();
        ShatteredPixelDungeon.switchNoFade(TitleScene.class);
        advance(0);
    }

    @Override protected void logException(Throwable tr) {
        super.logException(tr);
        failure = tr;
    }

    private void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message + " [stage " + stage + "]");
    }

    private void advance(int next) {
        stage = next;
        nextAt = System.nanoTime() + 650_000_000L;
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field f = type.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static void click(Component component) {
        Point p = component.camera().cameraToScreen(
                (component.left() + component.right()) / 2,
                (component.top() + component.bottom()) / 2);
        PointerEvent.addPointerEvent(new PointerEvent(p.x, p.y, 9031, PointerEvent.Type.DOWN, PointerEvent.LEFT));
        PointerEvent.addPointerEvent(new PointerEvent(p.x, p.y, 9031, PointerEvent.Type.UP, PointerEvent.LEFT));
        PointerEvent.processPointerEvents();
    }

    /** Same Sprite rendering, frame cropping and projection as actual game mobs.
     * Deliberately no actor linkage, state, AI, or production asset changes. */
    private static final class StillSprite extends MobSprite {
        StillSprite(Object tex, int frameW, int frameH, int frameIndex, float drawScale) {
            this(tex, frameW, frameH, frameIndex, drawScale, drawScale);
        }
        StillSprite(Object tex, int frameW, int frameH, int frameIndex, float scaleX, float scaleY) {
            texture(tex);
            TextureFilm film = new TextureFilm(texture, frameW, frameH);
            frame(film.get(frameIndex));
            scale.set(scaleX, scaleY);
            renderShadow = true;
            paused = true;
        }
    }

    /** Real MovieClip animation; an unlinked stand-in only. */
    private static final class ActivationSprite extends MobSprite {
        private final Animation activation;
        ActivationSprite(Object tex) {
            texture(tex);
            TextureFilm film = new TextureFilm(texture,38,39);
            scale.set(25f/38f,26f/39f);
            renderShadow=true;
            activation=new Animation(6,false).frames(film,0,0,1,2,2,3,4,5,5);
            frame(film.get(0));
            paused=true;
        }
        void start() { paused=false; play(activation,true); }
        int index() { return curFrame; }
        boolean ended() { return finished; }
    }

    private static final class WalkSprite extends MobSprite {
        WalkSprite(Object tex) {
            texture(tex);
            TextureFilm film = new TextureFilm(texture,38,39);
            scale.set(25f/38f,26f/39f);
            renderShadow=true;
            idle=new Animation(1,true).frames(film,4);
            run=new Animation(5,true).frames(film,0,1,2,3);
            play(idle);
        }
        void begin(int from,int to) {
            play(run,true);
            move(from,to);
        }
        int index() { return curFrame; }
    }

    private StillSprite armor(Object tex, int w, int h, int frame) {
        StillSprite sprite = new StillSprite(tex,w,h,frame,25f/w,26f/h);
        require(Math.abs(sprite.width()-25f)<.001f && Math.abs(sprite.height()-26f)<.001f,
                "Precisely equal 25x26 logical bounds for "+w+"x"+h);
        return sprite;
    }

    private SmartTexture readTexture(String filename) {
        Pixmap p = new Pixmap(Gdx.files.absolute(art.resolve(filename).toString()));
        // SmartTexture defaults to nearest sampling; no global filter changes.
        return new SmartTexture(p);
    }

    private int safeCell(int targetX, int targetY) {
        int width = Dungeon.level.width();
        for (int radius=0; radius<=2; radius++) {
            for (int dy=-radius; dy<=radius; dy++) {
                for (int dx=-radius; dx<=radius; dx++) {
                    if (Math.max(Math.abs(dx),Math.abs(dy)) != radius) continue;
                    int x=targetX+dx, y=targetY+dy;
                    if (x<1 || y<1 || x>=width-1 || y>=Dungeon.level.height()-1) continue;
                    int cell=x+y*width;
                    if (used.contains(cell) || !Dungeon.level.insideMap(cell)
                        || !Dungeon.level.passable[cell] || Dungeon.level.pit[cell]
                        || Dungeon.level.water[cell] || !Dungeon.level.heroFOV[cell]
                        || Actor.findChar(cell)!=null) continue;
                    used.add(cell);
                    return cell;
                }
            }
        }
        throw new AssertionError("No visible dry floor near "+targetX+","+targetY);
    }

    private int show(Group worldMobLayer, MobSprite sprite, int x, int y, String label) {
        int cell = safeCell(x,y);
        worldMobLayer.add(sprite);
        sprite.place(cell);
        System.out.println("art preview position: " + label + " cell=" + cell +
                " logical=" + sprite.width() + "x" + sprite.height());
        return cell;
    }

    private void layOut() throws Exception {
        require(Dungeon.depth == 15 && Dungeon.level instanceof CavesBossLevel,
                "Actual floor-15 caves boss map loaded");
        require(RenewedTestMode.active() && !Dungeon.level.locked, "Disposable INDEV test save, no fight");
        // Preview-only expansion: clear blocking stones/water in a rehearsal
        // rectangle around the existing entrance. Real caves textures, lighting,
        // HUD and sprite renderers are unchanged. Disposable test save only.
        int width = Dungeon.level.width();
        int x = 16, y = 25;
        for (int yy=y-6; yy<=y+6; yy++) {
            for (int xx=x-9; xx<=x+9; xx++) {
                int cell = xx + yy*width;
                int terrain = Dungeon.level.map[cell];
                if (terrain != Terrain.ENTRANCE && terrain != Terrain.EMPTY
                        && terrain != Terrain.EMPTY_DECO && terrain != Terrain.EMPTY_SP) {
                    Level.set(cell, Terrain.EMPTY);
                }
            }
        }
        GameScene.updateMap();
        Dungeon.hero.viewDistance = 14;
        Dungeon.observe();
        GameScene.updateFog();
        mobLayer = (Group)field(Game.scene(), "mobs");
        SmartTexture approved = readTexture("armor-damage-leaning-152x39.png");
        SmartTexture act = readTexture("phase1-activation-strip-228x39.png");
        SmartTexture walk = readTexture("walk-preview-strip-190x39.png");
        require(approved.width==152 && approved.height==39 && act.width==228 && act.height==39
                && walk.width==190 && walk.height==39, "Native 38x39 frame grids");
        activation = new ActivationSprite(act);
        walker = new WalkSprite(walk);
        require(Math.abs(activation.width()-25f)<.001f && Math.abs(activation.height()-26f)<.001f
                && Math.abs(walker.width()-25f)<.001f && Math.abs(walker.height()-26f)<.001f,
                "Both motions keep approved logical size");
        show(mobLayer, new StillSprite(Assets.Sprites.TROLL,13,16,0,1f), x-5,y-2,"original blacksmith");
        show(mobLayer, new StillSprite(Assets.Sprites.DM300,25,22,0,1f), x+5,y-2,"DM-300");
        show(mobLayer, armor(approved,38,39,0), x-3,y+1,"approved still");
        motionCell=show(mobLayer, activation, x+1,y+1,"activation preview");
        walkCell=safeCell(x+2,y+1);
        require(walkCell==motionCell+1, "Clear adjacent dry floor for a one-tile motion");
        GameScene.sortMobSprites();
        centerX=(x+.5f)*16f;
        centerY=(y+.5f)*16f;
        aim(4f);
        System.out.println("PASS: actual floor-15 GameScene, both motion atlases.");
    }

    private void aim(float zoom) {
        Camera.main.zoom(zoom,centerX,centerY);
        Camera.main.snapTo(centerX,centerY);
    }

    private void screenshot(String name) {
        Pixmap pixels = Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {
            PixmapIO.writePNG(Gdx.files.absolute(screenshots.resolve(name).toString()),pixels,6,true);
        } finally { pixels.dispose(); }
        System.out.println("Screenshot: " + name + " / zoom "+Camera.main.zoom);
    }

    @Override public void render() {
        super.render();
        if(failure!=null) throw new AssertionError("Real game exception",failure);
        if(System.nanoTime()>deadline) throw new AssertionError("Art preview timeout: stage="+stage+" scene="+Game.scene());
        if(Game.switchingScene() || System.nanoTime()<nextAt) return;
        try {
            if(Game.scene() instanceof InterlevelScene) {
                StyledButton next=(StyledButton)field(Game.scene(),"btnContinue");
                if(next!=null && next.visible && next.isActive() && next.alpha()>=.99f) click(next);
                return;
            }
            switch(stage) {
                case 0:
                    if(!(Game.scene() instanceof TitleScene)) return;
                    require(RenewedTestMode.startTestRun(HeroClass.WARRIOR),"Start disposable INDEV test game");
                    advance(1);
                    break;
                case 1:
                    if(!(Game.scene() instanceof GameScene) || !GameScene.chronoflowCanInteract()) return;
                    require(RenewedTestMode.goToFloor(15),"Enter actual floor 15");
                    advance(2);
                    break;
                case 2:
                    if(!(Game.scene() instanceof GameScene) || !GameScene.chronoflowCanInteract()) return;
                    layOut();
                    advance(3);
                    break;
                case 3:
                    screenshot("01-activation-start.png");
                    activation.start();
                    stage=4;
                    nextAt=0;
                    break;
                case 4:
                    if(activationFrames<9 && activation.index()==activationFrames) {
                        screenshot("activation-"+activationFrames+".png");
                        activationFrames++;
                    }
                    if(activation.ended() && activationFrames==9) {
                        System.out.println("PASS: actual one-shot MovieClip completed all 9 display frames.");
                        activation.killAndErase();
                        mobLayer.add(walker);
                        walker.place(motionCell);
                        GameScene.sortMobSprites();
                        // Deliberately slow, preview-only timing, not a gameplay speed decision.
                        MobSprite.setMoveInterval(.8f);
                        advance(5);
                    }
                    break;
                case 5:
                    screenshot("02-walk-rest.png");
                    walker.begin(motionCell,walkCell);
                    stage=6;
                    nextAt=0;
                    break;
                case 6:
                    if(walkFrames<4 && walker.index()==walkFrames) {
                        screenshot("walk-"+(walkingBack?"left":"right")+"-"+walkFrames+".png");
                        walkFrames++;
                    }
                    if(!walker.isMoving && walkFrames==4) {
                        int target=walkingBack?motionCell:walkCell;
                        require(Math.abs(walker.x-walker.worldToCamera(target).x)<.01f,
                                "Real movement reached intended tile");
                        walker.idle();
                        if(!walkingBack) {
                            walkingBack=true;
                            walkFrames=0;
                            advance(7);
                        } else {
                            advance(8);
                        }
                    }
                    break;
                case 7:
                    screenshot("walk-right-end.png");
                    walker.begin(walkCell,motionCell);
                    stage=6;
                    nextAt=0;
                    break;
                case 8:
                    screenshot("03-walk-end.png");
                    System.out.println("PASS: animated right and left one-tile CharSprite.move, reached both endpoints.");
                    passed=true;
                    Gdx.app.exit();
                    break;
                default: throw new AssertionError("Unexpected preview stage "+stage);
            }
        } catch (Exception e) {
            throw new AssertionError("Preview stage "+stage,e);
        }
    }

    public static void main(String[] args) throws Exception {
        Path scratch=java.nio.file.Files.createTempDirectory("blacksmith-art-preview-");
        Path screenshots=Path.of(System.getProperty("blacksmith.preview.screenshots")).toAbsolutePath();
        Path art=Path.of(System.getProperty("blacksmith.preview.assets")).toAbsolutePath();
        java.nio.file.Files.createDirectories(screenshots);
        String base=scratch.toString()+"/";
        Game.version=System.getProperty("Specification-Version");
        Game.versionCode=Integer.parseInt(System.getProperty("Implementation-Version"));
        SPDSettings.set(new Lwjgl3Preferences(new Lwjgl3FileHandle(base+SPDSettings.DEFAULT_PREFS_FILE,Files.FileType.Absolute)));
        FileUtils.setDefaultFileProperties(Files.FileType.Absolute,base);
        Lwjgl3ApplicationConfiguration config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("Renewed — Blacksmith art preview (disposable test)");
        config.setWindowedMode(960,640);
        config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,3,0);
        config.setForegroundFPS(60);
        config.disableAudio(true);
        config.setPreferencesConfig(base,Files.FileType.Absolute);
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{error.printStackTrace();failure=error;});
        try {
            new Lwjgl3Application(new BlacksmithArtPreview(screenshots,art),config);
            if(!passed || failure!=null) throw new AssertionError("Art preview did not finish",failure);
        } catch(Throwable tr) {tr.printStackTrace(); System.exit(1);}
    }
}
