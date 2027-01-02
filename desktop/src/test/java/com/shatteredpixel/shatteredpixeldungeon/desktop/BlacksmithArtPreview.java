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
import com.shatteredpixel.shatteredpixeldungeon.effects.CellEmitter;
import com.shatteredpixel.shatteredpixeldungeon.effects.Effects;
import com.shatteredpixel.shatteredpixeldungeon.effects.Speck;
import com.shatteredpixel.shatteredpixeldungeon.effects.Splash;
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
import com.watabou.noosa.Image;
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
 * use the actual CharSprite renderer, are not actors; terrain fixture and effects are confined to the disposable test profile.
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
    private Group mobLayer;
    private int motionCell, impactCell;
    private final Set<Integer> rockRing=new HashSet<>();
    private final Set<Integer> impactFloor=new HashSet<>();
    private final Set<Integer> changed=new HashSet<>();
    private int[] beforeImpact;
    private int heroHP, pulseRadius=-1, captureFrame;
    private long began, impactAt, captureAt;
    private Image pressureWave;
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

    private boolean dryFloor(int terrain) {
        return terrain==Terrain.EMPTY || terrain==Terrain.EMPTY_DECO || terrain==Terrain.EMPTY_SP;
    }

    private void layOut() throws Exception {
        require(Dungeon.depth==15 && Dungeon.level instanceof CavesBossLevel,
                "Actual floor-15 caves boss map loaded");
        require(RenewedTestMode.active() && !Dungeon.level.locked, "Disposable INDEV test save, no fight");
        int w=Dungeon.level.width(), x=16, y=25;
        // Test-only rehearsal fixture. Preserve stairs, special terrain, traps, heaps and actors.
        for(int yy=y-6;yy<=y+6;yy++) {
            for(int xx=x-9;xx<=x+9;xx++) {
                int cell=xx+yy*w, t=Dungeon.level.map[cell];
                if((t==Terrain.WALL || t==Terrain.WALL_DECO || t==Terrain.WATER)
                        && CavesBossLevel.diggableArea.inside(Dungeon.level.cellToPoint(cell))
                        && Actor.findChar(cell)==null && Dungeon.level.heaps.get(cell)==null)
                    Level.set(cell,Terrain.EMPTY);
            }
        }
        // Fixed, deliberately built stone barrier around rehearsal area. Leave two passage gaps
        // and never designate an entrance, exit, existing special terrain, or occupied cell.
        for(int yy=y-4;yy<=y+4;yy++) for(int xx=x-4;xx<=x+4;xx++) {
            if(xx!=x-4 && xx!=x+4 && yy!=y-4 && yy!=y+4) continue;
            if(xx==x && (yy==y-4 || yy==y+4)) continue;
            int cell=xx+yy*w, t=Dungeon.level.map[cell];
            if(!dryFloor(t) || Actor.findChar(cell)!=null || Dungeon.level.heaps.get(cell)!=null) continue;
            rockRing.add(cell);
            Level.set(cell,Terrain.WALL);
        }
        require(rockRing.size()>=24, "Prepared fixed rock-wall rehearsal ring");
        Dungeon.level.cleanWalls();
        GameScene.updateMap();
        Dungeon.hero.viewDistance=14;
        Dungeon.observe();
        GameScene.updateFog();
        mobLayer=(Group)field(Game.scene(),"mobs");
        SmartTexture act=readTexture("phase1-activation-strip-228x39.png");
        require(act.width==228 && act.height==39, "Six native 38x39 key poses");
        activation=new ActivationSprite(act);
        require(Math.abs(activation.width()-25f)<.001f && Math.abs(activation.height()-26f)<.001f,
                "Approved logical bounds");
        motionCell=show(mobLayer,activation,x+1,y+1,"activation at center");
        impactCell=motionCell+1;
        // Three dry floor cells immediately at the hammer head receive a visibly persistent
        // original decorative stone/rubble tile. No hazardous terrain, no other flooring changes.
        for(int cell:new int[]{impactCell,impactCell-w,impactCell+w}) {
            if(dryFloor(Dungeon.level.map[cell]) && !rockRing.contains(cell)
                        && Actor.findChar(cell)==null && Dungeon.level.heaps.get(cell)==null) {
                impactFloor.add(cell);
                Level.set(cell,Terrain.EMPTY);
            }
        }
        require(impactFloor.contains(impactCell), "Hammer head has dry unoccupied impact tile");
        Dungeon.level.cleanWalls();
        GameScene.updateMap();
        Dungeon.observe();
        GameScene.updateFog();
        GameScene.sortMobSprites();
        centerX=(x+.5f)*16f;
        centerY=(y+.5f)*16f;
        aim(4f);
        beforeImpact=Dungeon.level.map.clone();
        heroHP=Dungeon.hero.HP;
        System.out.println("PASS: prepared "+rockRing.size()+" fixed dry wall cells; "+impactFloor.size()+" impact floor cells.");
    }

    private int radius(int cell) {
        int w=Dungeon.level.width();
        int dx=cell%w-impactCell%w,dy=cell/w-impactCell/w;
        return (int)Math.ceil(Math.sqrt(dx*dx+dy*dy));
    }

    private void startImpact(long now) throws Exception {
        impactAt=now;
        // Actual native visual layers and particle emitters. This is an isolated scene, no damage.
        pressureWave=Effects.get(Effects.Type.RIPPLE);
        int w=Dungeon.level.width();
        pressureWave.x=(impactCell%w)*16f;
        pressureWave.y=(impactCell/w)*16f;
        pressureWave.origin.set(8,8);
        pressureWave.scale.set(.5f);
        pressureWave.hardlight(0xC8BDA8);
        pressureWave.alpha(.55f);
        ((Group)field(Game.scene(),"ripples")).add(pressureWave);
        Camera.main.shake(2.4f,.30f);
        CellEmitter.get(impactCell).burst(Speck.factory(Speck.ROCK),15);
        CellEmitter.center(impactCell).burst(Speck.factory(Speck.FORGE),12);
        Splash.at(impactCell,0xC2B19A,11);
        for(int cell:impactFloor) {
            require(Dungeon.level.map[cell]==Terrain.EMPTY, "Impact floor was preapproved dry ground");
            Level.set(cell,Terrain.EMPTY_DECO);
            changed.add(cell);
            GameScene.updateMap(cell);
            CellEmitter.get(cell).burst(Speck.factory(Speck.ROCK),4);
        }
        System.out.println("IMPACT: frame 5, real floor decoration changed at "+impactCell);
    }

    private void pulse(long now) {
        float elapsed=(now-impactAt)/1_000_000_000f;
        int target=Math.min(10,(int)(elapsed/.115f));
        while(pulseRadius<target) {
            pulseRadius++;
            // Native stone dust on a discontinuous circular front; actual rocks crumble on contact.
            int w=Dungeon.level.width(),ix=impactCell%w,iy=impactCell/w;
            for(int yy=iy-pulseRadius;yy<=iy+pulseRadius;yy++) {
                for(int xx=ix-pulseRadius;xx<=ix+pulseRadius;xx++) {
                    if(xx<1||yy<1||xx>=w-1||yy>=Dungeon.level.height()-1) continue;
                    int cell=xx+yy*w;
                    if(radius(cell)!=pulseRadius) continue;
                    if(rockRing.contains(cell) && !changed.contains(cell)) {
                        require(Dungeon.level.map[cell]==Terrain.WALL,"Only recorded wall cells crumble");
                        Level.set(cell,Terrain.EMPTY_DECO);
                        changed.add(cell);
                        GameScene.updateMap(cell);
                        CellEmitter.get(cell).burst(Speck.factory(Speck.ROCK),8);
                        Splash.at(cell,0xAFA08C,6);
                    } else if(Dungeon.level.passable[cell] && !Dungeon.level.water[cell] &&
                              ((xx+yy)&1)==0 && pulseRadius<=8) {
                        Splash.at(cell,0xA79B89,2);
                    }
                }
            }
            Dungeon.level.cleanWalls();
            Dungeon.observe();
            GameScene.updateFog();
        }
        if(pressureWave!=null && pressureWave.alive) {
            if(elapsed>=.78f) pressureWave.killAndErase();
            else {
                pressureWave.scale.set(.5f+elapsed*12f);
                pressureWave.alpha(.43f*(1-elapsed/.78f));
            }
        }
    }

    private void verifyImpact() {
        require(changed.containsAll(rockRing) && changed.containsAll(impactFloor),
                "Every predetermined rock and impact ground tile changed");
        for(int i=0;i<beforeImpact.length;i++) {
            if(changed.contains(i)) require(Dungeon.level.map[i]==Terrain.EMPTY_DECO && Dungeon.level.passable[i],
                    "Changed tile is permanent traversable rubble");
            else require(Dungeon.level.map[i]==beforeImpact[i],"No unapproved terrain changed: "+i);
        }
        require(Dungeon.hero.HP==heroHP, "Opening impact did not harm hero");
        System.out.println("PASS: "+rockRing.size()+" wall tiles became traversable; all other map tiles and hero HP unchanged.");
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
                    screenshot("ground-before.png");
                    began=System.nanoTime();
                    captureAt=began;
                    activation.start();
                    stage=4;
                    nextAt=0;
                    break;
                case 4:
                    long now=System.nanoTime();
                    if(impactAt==0 && activation.index()>=5) startImpact(now);
                    if(impactAt!=0) pulse(now);
                    if(now>=captureAt) {
                        screenshot(String.format("ground-%02d.png",captureFrame++));
                        captureAt=now+100_000_000L;
                    }
                    if(impactAt!=0 && now-impactAt>1_650_000_000L && activation.ended()) {
                        verifyImpact();
                        advance(5);
                    }
                    break;
                case 5:
                    screenshot("ground-after.png");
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
