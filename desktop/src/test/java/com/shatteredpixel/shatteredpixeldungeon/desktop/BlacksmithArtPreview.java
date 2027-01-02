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
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Blob;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Electricity;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.Fire;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ToxicGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.CorrosiveGas;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.ParalyticGas;
import com.watabou.noosa.particles.Emitter;
import com.shatteredpixel.shatteredpixeldungeon.effects.BlobEmitter;
import com.shatteredpixel.shatteredpixeldungeon.effects.Lightning;

import com.shatteredpixel.shatteredpixeldungeon.mechanics.Ballistica;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Paralysis;
import com.shatteredpixel.shatteredpixeldungeon.effects.TargetedCell;
import com.shatteredpixel.shatteredpixeldungeon.ui.BuffIndicator;
import com.watabou.utils.PointF;
import java.util.ArrayList;
import java.util.List;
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
 * use the actual CharSprite renderer, are not actors; terrain fixture, two real movement scenarios and native buffs are confined to the disposable test profile.
 */
public final class BlacksmithArtPreview extends ShatteredPixelDungeon {
    private static volatile Throwable failure;
    private static boolean passed;
    private final Path screenshots;
    private final Path art;
    private final long deadline = System.nanoTime() + 150_000_000_000L;
    private long nextAt;
    private int stage;
    private LeapSprite leaper;
    private Group mobLayer;
    private int startCell,targetCell,phase,completedActions,expectedHeroCell,captureFrame;
    private boolean hitScenario;
    private long phaseAt,captureAt;
    private final List<TargetedCell> markers=new ArrayList<>();
    private final Set<Integer> threatened=new HashSet<>();
    private final Set<Integer> affected=new HashSet<>();
    private int[] beforeImpact;
    private int heroHP;
    private float centerX, centerY, flightHeight;
    private static final int PREVIEW_ACQUISITION_RANGE=8;
    private LeapSprite uppercut,heavySlam,activeSwing;
    private boolean heavy;
    private int animationFrame,seenPoses,impactCount;
    private long swingStart,swingCaptureAt;
    private StillSprite chargeAnvil;
    private int chargeAnvilCell,chargeStop,chargeSide,chargeFirst,chargeDust,chargeImpactCount,chargeSeen;
    private boolean chargeRecoil;
    private boolean chargeWarningCleared;
    private boolean guidedRoute;
    private static final int ROUTE_DEMO_STEPS=8; // visual rehearsal only, not skill range
    private final List<Integer> lockedRay=new ArrayList<>();
    private int routeHitIndex,routeTravelIndex,routeHeroGoal;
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
    private static final class LeapSprite extends MobSprite {
        private final TextureFilm film;
        LeapSprite(Object tex) {
            texture(tex);
            film=new TextureFilm(texture,38,39);
            scale.set(25f/38f,26f/39f);
            renderShadow=true;
            paused=true;
            pose(0);
        }
        void pose(int index) { frame(film.get(index)); }
        void flight(int from,int to,float progress,float altitude) {
            PointF a=worldToCamera(from),b=worldToCamera(to);
            point(new PointF(a.x+(b.x-a.x)*progress,a.y+(b.y-a.y)*progress-altitude));
            shadowOffset=.25f+altitude/scale.y;
            visible=true;
            turnTo(from,to);
        }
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
        require(Dungeon.depth==15 && Dungeon.level instanceof CavesBossLevel,
                "Actual floor-15 caves boss map loaded");
        require(RenewedTestMode.active() && !Dungeon.level.locked, "Disposable INDEV test save, no fight");
        int w=Dungeon.level.width(),start=Dungeon.hero.pos,x=start%w,y=start/w;
        // Test fixture: a dry rehearsal lane. Only original ordinary wall/water cells, no actors,
        // heaps, entrances, exits or other special tiles are touched.
        for(int yy=y-9;yy<=y+9;yy++) for(int xx=x-10;xx<=x+10;xx++) {
            if(xx<1||yy<1||xx>=w-1||yy>=Dungeon.level.height()-1) continue;
            int cell=xx+yy*w,t=Dungeon.level.map[cell];
            if((t==Terrain.WALL||t==Terrain.WALL_DECO||t==Terrain.WATER)
                    && CavesBossLevel.diggableArea.inside(Dungeon.level.cellToPoint(cell))
                    && Actor.findChar(cell)==null && Dungeon.level.heaps.get(cell)==null)
                Level.set(cell,Terrain.EMPTY);
        }
        Dungeon.level.cleanWalls();
        GameScene.updateMap();
        Dungeon.hero.viewDistance=14;
        Dungeon.observe();
        GameScene.updateFog();
        require(Dungeon.level.passable[start+1] && Dungeon.level.passable[start+2] &&
                Dungeon.level.passable[start+3] && Dungeon.level.passable[start+3+w],
                "Four normal adjacent rehearsal movement cells");
        mobLayer=(Group)field(Game.scene(),"mobs");
        SmartTexture tex=readTexture("phase1-leap-strip-266x39.png");
        require(tex.width==266 && tex.height==39,"Seven native 38x39 frames");
        leaper=new LeapSprite(tex);
        require(Math.abs(leaper.width()-25f)<.001f && Math.abs(leaper.height()-26f)<.001f,
                "Same approved logical bounds");
        mobLayer.add(leaper);
        startCell=launchCell(start);
        leaper.place(startCell);
        centerX=(x+.5f)*16f;
        centerY=(y+.5f)*16f;
        aim(4f);
        GameScene.sortMobSprites();
    }

    // Rehearsal range only: 8 grid cells by the engine's distance metric.
    // Prefer a horizontal departure so the longer approach is readable in the camera.
    private int launchCell(int center) {
        int w=Dungeon.level.width(),h=Dungeon.level.height(),cx=center%w,cy=center/w;
        int best=-1,bestScore=Integer.MAX_VALUE;
        for(int yy=Math.max(1,cy-PREVIEW_ACQUISITION_RANGE);yy<=Math.min(h-2,cy+PREVIEW_ACQUISITION_RANGE);yy++)
            for(int xx=Math.max(1,cx-PREVIEW_ACQUISITION_RANGE);xx<=Math.min(w-2,cx+PREVIEW_ACQUISITION_RANGE);xx++) {
                int c=xx+yy*w;
                if(Dungeon.level.distance(c,center)!=PREVIEW_ACQUISITION_RANGE ||
                   !Dungeon.level.passable[c] || Dungeon.level.pit[c] || Dungeon.level.water[c] ||
                   !Dungeon.level.heroFOV[c] || Actor.findChar(c)!=null || Dungeon.level.heaps.get(c)!=null) continue;
                int score=Math.abs(yy-cy)*10+(xx>cx?1:0);
                if(score<bestScore){best=c;bestScore=score;}
            }
        require(best>=0,"Legal visible eight-cell launch point");
        return best;
    }

    private void requireOffscreen() {
        Point bottom=Camera.main.cameraToScreen(leaper.x,leaper.y+leaper.height());
        require(!leaper.visible && bottom.y<0,"Entire leaper beyond top of screen while warning; no hovering sprite");
    }

    private boolean inImpact(int cell) {
        int w=Dungeon.level.width();
        return Math.abs(cell%w-targetCell%w)<=1 && Math.abs(cell/w-targetCell/w)<=1;
    }

    private void beginScenario(boolean hit,long now) {
        hitScenario=hit;
        targetCell=Dungeon.hero.pos;
        startCell=launchCell(targetCell);
        require(Dungeon.level.distance(startCell,targetCell)==PREVIEW_ACQUISITION_RANGE,
                "Player acquired from eight game-grid cells");
        beforeImpact=Dungeon.level.map.clone();
        heroHP=Dungeon.hero.HP;
        completedActions=0;
        captureFrame=0;
        captureAt=now;
        phase=0;
        phaseAt=now;
        threatened.clear();
        affected.clear();
        markers.clear();
        int w=Dungeon.level.width(),x=targetCell%w,y=targetCell/w;
        for(int dy=-1;dy<=1;dy++) for(int dx=-1;dx<=1;dx++) {
            int cell=(x+dx)+(y+dy)*w;
            require(Dungeon.level.insideMap(cell),"Entire 3x3 warning in map");
            threatened.add(cell);
        }
        require(threatened.size()==9 && inImpact(targetCell) && !inImpact(targetCell+2),
                "3x3 is exactly center and eight neighbors, two ordinary steps escape");
        leaper.pose(0);
        leaper.flight(startCell,targetCell,0,0);
        // Center native red target marker; eight dimmer native markers show the exact hit footprint.
        for(int cell:threatened) {
            TargetedCell marker=GameScene.targetedCell(cell,4f); // preview lifetime; explicit removal at impact
            require(marker!=null,"Native TargetedCell");
            if(cell!=targetCell) marker.hardlight(0xB86666);
            markers.add(marker);
        }
        centerX=(x+.25f)*16f; // frame boss, hero and landing center in both scenarios
        centerY=(y-1f)*16f;
        aim(3f);
        // Camera height in logical units plus a margin: not a hard-coded short leap.
        flightHeight=Camera.main.height+64f;
        GameScene.sortMobSprites();
        System.out.println("SCENARIO "+(hit?"inside":"escape")+" fixed landing center="+targetCell);
    }

    private void changePhase(int next,long now) { phase=next;phaseAt=now; }

    private void capture(long now) {
        if(now>=captureAt) {
            screenshot(String.format("%s-%02d.png",hitScenario?"hit":"escape",captureFrame++));
            captureAt=now+75_000_000L;
        }
    }

    private void issueMove(int next,long now,int nextPhase) {
        require(GameScene.chronoflowCanInteract(),"Real hero at input gate");
        require(Dungeon.level.adjacent(Dungeon.hero.pos,next) && Dungeon.level.passable[next]
                && Actor.findChar(next)==null && Dungeon.level.heaps.get(next)==null,"Legal one-cell ordinary movement");
        expectedHeroCell=next;
        GameScene.handleCell(next);
        changePhase(nextPhase,now);
    }

    private void land(long now) {
        require(completedActions==2,"Landing only after two actual hero actions");
        for(TargetedCell marker:markers) {
            synchronized(TargetedCell.cells) {TargetedCell.cells.remove(marker.pos);}
            marker.killAndErase();
        }
        for(int cell:threatened) {
            require(inImpact(cell),"Particles limited to exact 3x3");
            affected.add(cell);
            CellEmitter.get(cell).burst(Speck.factory(Speck.ROCK),cell==targetCell?11:4);
            Splash.at(cell,0xAD9E8D,cell==targetCell?9:4);
        }
        CellEmitter.center(targetCell).burst(Speck.factory(Speck.FORGE),9);
        Camera.main.shake(2.5f,.28f);
        leaper.pose(5);
        leaper.flight(startCell,targetCell,1,0);
        GameScene.sortMobSprites();
        boolean actuallyHit=inImpact(Dungeon.hero.pos);
        require(actuallyHit==hitScenario,"Actual player's destination classifies expected hit or miss");
        if(actuallyHit) {
            // Isolated visual/behavior prototype only. No damage/balance choice or production attack.
            Buff.prolong(Dungeon.hero,Paralysis.class,3f);
            BuffIndicator.refreshHero();
            require(Dungeon.hero.paralysed>0 && Dungeon.hero.buff(Paralysis.class)!=null,
                    "Actual native paralysis applied to hero inside region");
            // Native Paralysis freezes the sprite and exposes its UI icon; do not attach any extra body particles.
        } else {
            require(Dungeon.hero.paralysed==0 && Dungeon.hero.buff(Paralysis.class)==null,
                    "Escaped hero receives no paralysis");
        }
        require(affected.equals(threatened),"Exactly the warned nine cells receive impact particles");
        for(int i=0;i<beforeImpact.length;i++) require(Dungeon.level.map[i]==beforeImpact[i],
                "Leap effects never alter real terrain");
        require(Dungeon.hero.HP==heroHP,"No HP damage assigned in visual-only preview");
        System.out.println("PASS: two real actions; "+(actuallyHit?"inside hero paralysed":"outside hero not paralysed")+
                "; all nine cells resolved exactly once, no terrain mutation.");
        changePhase(7,now);
    }

    private void animateScenario(long now) {
        float t=(now-phaseAt)/1_000_000_000f;
        // High-altitude wait is a state, not a timed jump that lands before the player acts.
        switch(phase) {
            case 0:
                leaper.pose(1);leaper.flight(startCell,targetCell,0,0);
                if(t>.23f) changePhase(1,now);
                break;
            case 1:
                float u=Math.min(1f,t/.38f);
                leaper.pose(u<.5f?2:3);
                leaper.flight(startCell,targetCell,u,flightHeight*u*u);
                if(u>=1f) {
                    leaper.visible=false;
                    requireOffscreen();
                    System.out.println("PASS: entire sprite exits screen above camera before hero turns");
                    changePhase(2,now);
                }
                break;
            case 2:
                requireOffscreen();
                if(t>.45f && GameScene.chronoflowCanInteract()) issueMove(targetCell+1,now,3);
                break;
            case 3:
                requireOffscreen();
                if(GameScene.chronoflowCanInteract() && Dungeon.hero.pos==expectedHeroCell) {
                    completedActions=1;
                    require(inImpact(Dungeon.hero.pos),"After first ordinary step, hero still in footprint");
                    System.out.println("PASS: first actual hero move, still inside");
                    changePhase(4,now);
                }
                break;
            case 4:
                requireOffscreen();
                if(t>.48f && GameScene.chronoflowCanInteract()) {
                    int next=hitScenario?targetCell+1+Dungeon.level.width():targetCell+2;
                    issueMove(next,now,5);
                }
                break;
            case 5:
                requireOffscreen();
                if(GameScene.chronoflowCanInteract() && Dungeon.hero.pos==expectedHeroCell) {
                    completedActions=2;
                    changePhase(6,now);
                }
                break;
            case 6:
                if(t<.12f) {requireOffscreen();break;}
                float v=Math.min(1f,(t-.12f)/.38f);
                leaper.pose(4);
                leaper.flight(startCell,targetCell,1,flightHeight*(1-v*v));
                if(v>=1) land(now);
                break;
            case 7:
                if(t>.42f){leaper.pose(6);leaper.flight(startCell,targetCell,1,0);}
                if(t>1.2f) {
                    capture(now);
                    if(!hitScenario) {
                        startCell=targetCell;
                        beginScenario(true,now);
                    } else {
                        require(Dungeon.hero.buff(Paralysis.class)!=null,"Paralysis still active before test exit");
                        passed=true;
                        Gdx.app.exit();
                    }
                    return;
                }
                break;
            default: throw new AssertionError("Unknown leap preview phase "+phase);
        }
        capture(now);
    }

    /** Separate visual test: two standard adjacent hammer attack variants.
     * No enemy AI, actual HP damage, status, or terrain change. */
    private void layOutSwings() throws Exception {
        require(Dungeon.depth==15 && Dungeon.level instanceof CavesBossLevel,
                "Actual floor 15");
        require(RenewedTestMode.active() && !Dungeon.level.locked,"Disposable INDEV test save");
        targetCell=Dungeon.hero.pos;
        int w=Dungeon.level.width(),x=targetCell%w,y=targetCell/w;
        // Rehearsal fixture only: clear ordinary cells around the actors, not the actual encounter map.
        for(int yy=y-3;yy<=y+3;yy++) for(int xx=x-4;xx<=x+4;xx++) {
            if(xx<1||yy<1||xx>=w-1||yy>=Dungeon.level.height()-1) continue;
            int c=xx+yy*w,t=Dungeon.level.map[c];
            if((t==Terrain.WALL||t==Terrain.WALL_DECO||t==Terrain.WATER)
                && CavesBossLevel.diggableArea.inside(Dungeon.level.cellToPoint(c))
                && Actor.findChar(c)==null && Dungeon.level.heaps.get(c)==null) Level.set(c,Terrain.EMPTY);
        }
        Dungeon.level.cleanWalls(); GameScene.updateMap(); Dungeon.hero.viewDistance=14;
        Dungeon.observe(); GameScene.updateFog();
        startCell=targetCell-1;
        if(!Dungeon.level.insideMap(startCell)||!Dungeon.level.passable[startCell]||
           Dungeon.level.pit[startCell]||Dungeon.level.water[startCell]||
           Actor.findChar(startCell)!=null||Dungeon.level.heaps.get(startCell)!=null) startCell=targetCell+1;
        require(Dungeon.level.insideMap(startCell)&&Dungeon.level.adjacent(startCell,targetCell)
                &&Dungeon.level.passable[startCell]&&!Dungeon.level.pit[startCell]&&!Dungeon.level.water[startCell]
                &&Actor.findChar(startCell)==null&&Dungeon.level.heaps.get(startCell)==null,
                "Adjacent legal hammer rehearsal position");
        mobLayer=(Group)field(Game.scene(),"mobs");
        SmartTexture upper=readTexture("phase1-uppercut-strip-190x39.png");
        SmartTexture slam=readTexture("phase1-heavy-slam-strip-190x39.png");
        require(upper.width==190&&upper.height==39&&slam.width==190&&slam.height==39,
                "Two native five-frame 38x39 sprite strips");
        uppercut=new LeapSprite(upper);heavySlam=new LeapSprite(slam);
        for(LeapSprite sprite:new LeapSprite[]{uppercut,heavySlam}) {
            require(Math.abs(sprite.width()-25f)<.001f&&Math.abs(sprite.height()-26f)<.001f,
                    "Same approved 25x26 logical body size");
            mobLayer.add(sprite);sprite.flight(startCell,targetCell,0f,0f);sprite.visible=false;
        }
        beforeImpact=Dungeon.level.map.clone();heroHP=Dungeon.hero.HP;
        centerX=(x+.5f)*16f;centerY=(y+.25f)*16f;
        aim(4f);
        GameScene.sortMobSprites();
    }

    private void beginSwing(boolean heavyAttack,long now) {
        heavy=heavyAttack;
        uppercut.visible=false;heavySlam.visible=false;
        activeSwing=heavy?heavySlam:uppercut;
        swingStart=now;swingCaptureAt=now;captureFrame=0;
        animationFrame=-1;seenPoses=0;impactCount=0;
        swingPose(0,0f);
        System.out.println("SWING "+(heavy?"two-handed forward slam":"fast upward strike")+
                " from adjacent cell "+startCell+" toward hero "+targetCell);
    }

    private void swingPose(int f,float lunge) {
        if(f!=animationFrame) {
            animationFrame=f;seenPoses|=1<<f;activeSwing.pose(f);
            System.out.println("POSE "+(heavy?"slam":"uppercut")+" "+f);
        }
        // Small, grounded visual weight transfer; never changes an actor position.
        activeSwing.flight(startCell,targetCell,lunge,0f);
    }

    private void swingImpact() {
        require(impactCount==0,"Exactly one contact per normal attack animation");
        impactCount++;
        Dungeon.hero.sprite.flash(); // ordinary visual feedback, no hit API or HP change
        if(heavy) {
            CellEmitter.center(targetCell).burst(Speck.factory(Speck.ROCK),7);
            Splash.at(targetCell,0xBDAB86,8);
            Camera.main.shake(2.3f,.22f);
        } else {
            Splash.at(targetCell,0xE6C77D,5);
            Camera.main.shake(1.7f,.18f);
        }
        System.out.println("CONTACT "+(heavy?"slam: grounded dust & stronger shake":"uppercut: brisk contact & visible short camera shake"));
    }

    private void animateSwings(long now) {
        float t=(now-swingStart)/1_000_000_000f;
        // Deliberately different timing profiles, in seconds for visual acceptance only.
        if(heavy) {
            if(t<.28f)swingPose(0,0f);
            else if(t<.65f)swingPose(1,-.035f);
            else if(t<.80f){swingPose(2,.14f);if(impactCount==0)swingImpact();}
            else if(t<1.10f)swingPose(3,.08f);
            else swingPose(4,0f);
        } else {
            // Faster, punchy uppercut. Advance one pose per actual rendered update
            // so a slower desktop capture cannot skip a key pose.
            if(animationFrame==0&&t>=.26f)swingPose(1,-.035f);
            else if(animationFrame==1&&t>=.37f){swingPose(2,.12f);if(impactCount==0)swingImpact();}
            else if(animationFrame==2&&t>=.46f)swingPose(3,.045f);
            else if(animationFrame==3&&t>=.58f)swingPose(4,0f);
        }
        if(now>=swingCaptureAt) {
            screenshot(String.format("%s-%02d.png",heavy?"slam":"uppercut",captureFrame++));
            swingCaptureAt=now+50_000_000L;
        }
        if(t>(heavy?1.64f:1.08f)&&animationFrame==4) {
            require(seenPoses==31&&impactCount==1,"All 5 authored poses, one visual impact, return to idle");
            require(Dungeon.hero.pos==targetCell&&Dungeon.hero.HP==heroHP,
                    "Preview only: unchanged hero position and HP");
            require(Dungeon.hero.paralysed==0,"No control effect added to ordinary attacks");
            for(int i=0;i<beforeImpact.length;i++)require(Dungeon.level.map[i]==beforeImpact[i],"No terrain mutation");
            System.out.println("PASS "+(heavy?"slam":"uppercut")+": five poses, one impact, hero and map unchanged");
            if(!heavy)beginSwing(true,now);
            else {passed=true;Gdx.app.exit();}
        }
    }

    /** Isolated preview of a locked straight-line charge into a large, temporary anvil.
     * The hero makes two genuine ordinary movements (setup and perpendicular evasion).
     * No production AI, damage, armor HP, actual stun or anvil collision logic. */
    private boolean previewDry(int cell) {
        return Dungeon.level.insideMap(cell)&&Dungeon.level.passable[cell]&&
                !Dungeon.level.pit[cell]&&!Dungeon.level.water[cell]&&
                Actor.findChar(cell)==null&&Dungeon.level.heaps.get(cell)==null;
    }

    private void layOutCharge() throws Exception {
        require(Dungeon.depth==15&&Dungeon.level instanceof CavesBossLevel,"Actual floor-15 map");
        require(RenewedTestMode.active()&&!Dungeon.level.locked,"Disposable INDEV test save");
        int w=Dungeon.level.width(),h=Dungeon.level.height(),old=Dungeon.hero.pos,x=old%w,y=old/w;
        // Rehearsal space only: preserve special tiles and existing map transitions.
        for(int yy=y-4;yy<=y+3;yy++)for(int xx=x-7;xx<=x+7;xx++) {
            if(xx<1||yy<1||xx>=w-1||yy>=h-1)continue;
            int cell=xx+yy*w,t=Dungeon.level.map[cell];
            if((t==Terrain.WALL||t==Terrain.WALL_DECO||t==Terrain.WATER)
              &&CavesBossLevel.diggableArea.inside(Dungeon.level.cellToPoint(cell))
              &&Actor.findChar(cell)==null&&Dungeon.level.heaps.get(cell)==null) Level.set(cell,Terrain.EMPTY);
        }
        Dungeon.level.cleanWalls();GameScene.updateMap();Dungeon.hero.viewDistance=14;
        Dungeon.observe();GameScene.updateFog();
        chargeFirst=old-w;chargeSide=chargeFirst-w;
        require(previewDry(chargeFirst)&&previewDry(chargeSide)
                &&Dungeon.level.adjacent(old,chargeFirst)&&Dungeon.level.adjacent(chargeFirst,chargeSide),
                "Ordinary safe movement from the entrance to rehearsal lane and sideways escape");
        targetCell=chargeFirst;startCell=targetCell-5;
        chargeAnvilCell=targetCell+4;chargeStop=chargeAnvilCell-2;
        require(chargeStop>targetCell&&startCell/w==chargeAnvilCell/w,"Horizontal locked line");
        for(int c=startCell;c<=chargeAnvilCell+1;c++)require(previewDry(c),"Clear rehearsal corridor for charge and wide anvil");
        mobLayer=(Group)field(Game.scene(),"mobs");
        SmartTexture runner=readTexture("phase1-charge-strip-266x39.png");
        SmartTexture object=readTexture("preview-anvil-game-56x36.png");
        require(runner.width==266&&runner.height==39&&object.width==56&&object.height==36,
                "Native seven-frame 38x39 charge; large 56x36 provisional anvil");
        leaper=new LeapSprite(runner);
        require(Math.abs(leaper.width()-25f)<.001f&&Math.abs(leaper.height()-26f)<.001f,"Approved logical character dimensions");
        // Preview anvil is visibly 40x26 logical pixels, 1.6x the troll's width.
        // Collision is visually staged two cells from its center; footprint remains a future design choice.
        chargeAnvil=new StillSprite(object,56,36,0,40f/56f,26f/36f);
        mobLayer.add(chargeAnvil);chargeAnvil.place(chargeAnvilCell);chargeAnvil.visible=true;
        mobLayer.add(leaper);leaper.flight(startCell,chargeStop,0,0);leaper.visible=true;
        beforeImpact=Dungeon.level.map.clone();heroHP=Dungeon.hero.HP;
        centerX=(x+.5f)*16f;centerY=(y-.75f)*16f;aim(4f);
        GameScene.sortMobSprites();
        require(GameScene.chronoflowCanInteract(),"Rehearsal start at normal input gate");
        GameScene.handleCell(chargeFirst);
    }

    private void chargePose(int index,float progress) {
        leaper.pose(index);leaper.flight(startCell,chargeStop,progress,0);
        chargeSeen|=1<<index;
    }

    private void beginCharge(long now) {
        require(Dungeon.hero.pos==chargeFirst&&GameScene.chronoflowCanInteract(),
                "Player genuinely walked to the bait cell");
        threatened.clear();markers.clear();
        // Red original warning markers along the entire linear route. Player's lock cell is brightest.
        for(int c=startCell+1;c<=chargeStop;c++){
            threatened.add(c);
            TargetedCell warning=GameScene.targetedCell(c,4f);
            require(warning!=null,"Native targeted-cell warning");
            if(c!=targetCell)warning.hardlight(0xB86666);
            markers.add(warning);
        }
        require(threatened.contains(chargeFirst)&&!threatened.contains(chargeSide),"Bait and safe sidestep are on different lines");
        chargeDust=0;chargeImpactCount=0;chargeSeen=0;chargeRecoil=false;chargeWarningCleared=false;
        captureFrame=0;captureAt=now;phaseAt=now;phase=0;
        chargePose(0,0);
        System.out.println("CHARGE bait="+targetCell+" start="+startCell+" stop="+chargeStop+" anvil="+chargeAnvilCell);
    }

    private void clearChargeWarning() {
        for(TargetedCell marker:markers){
            synchronized(TargetedCell.cells){TargetedCell.cells.remove(marker.pos);}
            marker.killAndErase();
        }
        chargeWarningCleared=true;
    }

    private void chargeContact(long now) {
        require(chargeImpactCount==0&&chargeWarningCleared,"Exactly one collision after the fixed warning");
        require(Dungeon.hero.pos==chargeSide&&!threatened.contains(Dungeon.hero.pos),"Hero sidestepped the locked route");
        require(chargeStop==chargeAnvilCell-2&&chargeAnvil.visible,"No sprite center enters the wide anvil");
        chargeImpactCount++;
        chargePose(4,1f);
        Splash.at(chargeAnvilCell-1,0xF8D591,14);
        Splash.at(chargeAnvilCell-1,0xA49B90,6); // grey impact grit, not body/poison particles
        CellEmitter.center(chargeStop).burst(Speck.factory(Speck.ROCK),5);
        Camera.main.shake(3.2f,.28f);
        GameScene.sortMobSprites();
        System.out.println("PASS charge contacts unbroken anvil visual at fixed line end; hero outside line");
        changePhase(5,now);
    }

    private void animateCharge(long now) {
        float t=(now-phaseAt)/1_000_000_000f;
        switch(phase){
            case 0:
                if(t>.34f){chargePose(1,0);changePhase(1,now);}
                break;
            case 1:
                if(t>.50f&&GameScene.chronoflowCanInteract()) {
                    require(Dungeon.hero.pos==chargeFirst,"Locked hero's original bait position");
                    GameScene.handleCell(chargeSide);
                    changePhase(2,now);
                }
                break;
            case 2:
                if(GameScene.chronoflowCanInteract()&&Dungeon.hero.pos==chargeSide) {
                    require(!threatened.contains(Dungeon.hero.pos)&&targetCell==chargeFirst,
                            "Actual sidestep succeeded; no retargeting");
                    changePhase(3,now);
                    System.out.println("PASS hero used a real normal perpendicular movement");
                }
                break;
            case 3:
                if(t>.18f){clearChargeWarning();chargePose(2,0);changePhase(4,now);}
                break;
            case 4:
                float u=Math.min(1,t/.72f),progress=.08f*u+.92f*(float)Math.pow(u,1.55f);
                int total=chargeStop-startCell;
                int crossed=Math.min(total,(int)(total*progress));
                while(chargeDust<crossed){
                    int c=startCell+chargeDust++;
                    Splash.at(c,0x8D8376,3); // low contrast ground grit, no gas-like cloud
                    CellEmitter.center(c).burst(Speck.factory(Speck.ROCK),2);
                }
                chargePose(2+(crossed%2),progress);
                // The speed is a visual preview timing, not actual turn frequency.
                if(u>=1f)chargeContact(now);
                break;
            case 5:
                // Recoil only a visual body slide; it does not alter any actor position or real armor HP.
                float back=.06f*Math.min(1f,t/.19f);
                chargePose(4,1-back);
                if(t>.26f){chargeRecoil=true;chargePose(5,.94f);changePhase(6,now);}
                break;
            case 6:
                if(t<.50f)chargePose(5,.94f);
                else if(t<.74f)chargePose(6,.94f+.06f*Math.min(1f,(t-.50f)/.24f));
                else chargePose(6,1f);
                if(t>1.02f) {
                    require(chargeSeen==127&&chargeImpactCount==1&&chargeRecoil&&chargeAnvil.visible,
                            "All seven charge poses; one contact; recoil and recovery; intact anvil");
                    require(Dungeon.hero.pos==chargeSide&&Dungeon.hero.HP==heroHP&&Dungeon.hero.paralysed==0,
                            "Actual hero dodged; no HP or status applied in visual-only preview");
                    for(int c=0;c<beforeImpact.length;c++)require(Dungeon.level.map[c]==beforeImpact[c],"Rehearsal map unchanged");
                    System.out.println("PASS charge seven poses, fixed line, perpendicular evasion, intact anvil, no HP or terrain effects");
                    passed=true;Gdx.app.exit();
                    return;
                }
                break;
            default:throw new AssertionError("Unknown charge preview phase "+phase);
        }
        if(now>=captureAt){
            screenshot(String.format("charge-%02d.png",captureFrame++));
            captureAt=now+70_000_000L;
        }
    }

    /** Two real rehearsals, same boss origin and upper T gate anvil.
     * Compute the ray from boss to player's actual position first, then check the
     * obstacle. The anvil is NEVER the targeting input. No production AI/HP/exit changes. */
    private void layOutRoutes() throws Exception {
        require(Dungeon.depth==15&&Dungeon.level instanceof CavesBossLevel,"Actual 15th floor");
        require(RenewedTestMode.active()&&!Dungeon.level.locked,"Disposable INDEV test");
        int w=Dungeon.level.width(),gx=(CavesBossLevel.gate.left+CavesBossLevel.gate.right-1)/2,
                gy=CavesBossLevel.gate.top;
        chargeAnvilCell=gx+gy*w;
        require(CavesBossLevel.gate.inside(Dungeon.level.cellToPoint(chargeAnvilCell))&&Dungeon.level.solid[chargeAnvilCell],
                "Anvil installed in existing upper T-junction gate center, gate remains closed");
        // Use the real layout, only clear disposable rehearsal lane's ordinary obstacles.
        for(int y=gy+1;y<=gy+13;y++)for(int x=gx-8;x<=gx+7;x++){
            int c=x+y*w,terrain=Dungeon.level.map[c];
            if((terrain==Terrain.WALL||terrain==Terrain.WALL_DECO||terrain==Terrain.WATER)
               &&CavesBossLevel.diggableArea.inside(Dungeon.level.cellToPoint(c))
               &&Actor.findChar(c)==null&&Dungeon.level.heaps.get(c)==null)Level.set(c,Terrain.EMPTY);
        }
        Dungeon.level.cleanWalls();GameScene.updateMap();Dungeon.hero.viewDistance=18;
        Dungeon.observe();GameScene.updateFog();
        startCell=(gx-6)+(gy+6)*w;
        require(previewDry(startCell),"Fixed same boss launch position");
        mobLayer=(Group)field(Game.scene(),"mobs");
        SmartTexture runner=readTexture("phase1-charge-strip-266x39.png");
        SmartTexture object=readTexture("preview-anvil-game-56x36.png");
        require(runner.width==266&&runner.height==39&&object.width==56&&object.height==36,"Approved-size preview sprites");
        leaper=new LeapSprite(runner);
        chargeAnvil=new StillSprite(object,56,36,0,40f/56f,26f/36f);
        require(Math.abs(leaper.width()-25f)<.001f&&Math.abs(chargeAnvil.width()-40f)<.001f,
                "Phase-one character and unchanged large anvil size");
        mobLayer.add(chargeAnvil);chargeAnvil.place(chargeAnvilCell);
        mobLayer.add(leaper);leaper.place(startCell);leaper.visible=false;
        centerX=(gx+.5f)*16f;centerY=(gy+4.5f)*16f;aim(3f);
        beforeImpact=Dungeon.level.map.clone();heroHP=Dungeon.hero.HP;
        GameScene.sortMobSprites();
        guidedRoute=false;
        routeHeroGoal=(gx-3)+(gy+6)*w;
        require(previewDry(routeHeroGoal),"Initial off-axis bait cell");
    }

    // Move the actual hero, one ordinary input at a time, to the chosen bait tile.
    private void positionRouteHero(long now) {
        if(!GameScene.chronoflowCanInteract())return;
        if(Dungeon.hero.pos==routeHeroGoal){
            beginRoute(now);stage=4;nextAt=0;return;
        }
        int w=Dungeon.level.width(),at=Dungeon.hero.pos;
        int next=at%w!=routeHeroGoal%w?at+Integer.signum(routeHeroGoal%w-at%w):
                 at+Integer.signum(routeHeroGoal/w-at/w)*w;
        require(previewDry(next)&&Dungeon.level.adjacent(at,next),"Safe real step toward selected player bait");
        GameScene.handleCell(next);
    }

    private void beginRoute(long now) {
        require(GameScene.chronoflowCanInteract()&&Dungeon.hero.pos==routeHeroGoal,"Real player's selected bait");
        targetCell=Dungeon.hero.pos;
        int w=Dungeon.level.width();
        chargeSide=targetCell-w;
        require(previewDry(chargeSide)&&Dungeon.level.adjacent(targetCell,chargeSide),"Legal perpendicular/off-line step");
        // Critical: TARGET is HERO, not anvil. Build a complete ray beyond the initial player tile.
        Ballistica trajectory=new Ballistica(startCell,targetCell,Ballistica.WONT_STOP);
        require(trajectory.path.get(0)==startCell&&trajectory.path.contains(targetCell),"Native ray starts at blacksmith and passes player");
        lockedRay.clear();
        int max=Math.min(trajectory.path.size()-1,ROUTE_DEMO_STEPS);
        routeHitIndex=-1;
        for(int j=0;j<=max;j++){
            int cell=trajectory.path.get(j);
            lockedRay.add(cell);
            if(j==0)continue;
            if(cell==chargeAnvilCell){routeHitIndex=j;break;}
            require(Dungeon.level.passable[cell]&&!Dungeon.level.pit[cell]&&!Dungeon.level.water[cell]
                    &&(Actor.findChar(cell)==null||cell==targetCell),"Rehearsal ray is unobstructed before outcome");
        }
        require(lockedRay.contains(targetCell)&&!lockedRay.contains(chargeSide),"Locked player tile in path; side step outside path");
        require((routeHitIndex>=0)==guidedRoute,"Same origin, different hero positions: only aligned ray intersects anvil");
        // A staged visual stop two cells before the wide anvil center prevents body overlap.
        // This is not the real collision footprint or finalized maximum charge range.
        routeTravelIndex=routeHitIndex>=0?routeHitIndex-2:lockedRay.size()-1;
        require(routeTravelIndex>0,"Valid staged route travel distance");
        chargeStop=lockedRay.get(routeTravelIndex);
        threatened.clear();markers.clear();
        for(int j=1;j<lockedRay.size();j++) {
            int c=lockedRay.get(j);threatened.add(c);
            if(c==chargeAnvilCell)continue;
            TargetedCell marker=GameScene.targetedCell(c,4f);
            require(marker!=null,"Original warning marker");
            if(c!=targetCell)marker.hardlight(0xB86666);
            markers.add(marker);
        }
        chargeDust=0;chargeImpactCount=0;chargeSeen=0;chargeRecoil=false;chargeWarningCleared=false;
        captureFrame=0;captureAt=now;phaseAt=now;phase=0;
        chargePose(0,0);
        System.out.println("PASS locked HERO ray "+(guidedRoute?"guided":"ordinary")+" from="+startCell+
                " player="+targetCell+" anvil="+chargeAnvilCell+" hitAnvil="+(routeHitIndex>=0)+" "+lockedRay);
    }

    private void routeContact(long now) {
        require(routeHitIndex>=0&&chargeImpactCount==0&&chargeWarningCleared,"Collision is found after building player ray");
        require(Dungeon.hero.pos==chargeSide&&!threatened.contains(Dungeon.hero.pos)&&chargeAnvil.visible,
                "Player genuinely sidestepped; anvil remains");
        chargeImpactCount++;
        chargePose(4,1f);
        int contact=lockedRay.get(routeHitIndex-1);
        Splash.at(contact,0xF8D591,14);Splash.at(contact,0xA49B90,6);
        CellEmitter.center(chargeStop).burst(Speck.factory(Speck.ROCK),5);
        Camera.main.shake(3.2f,.28f);
        GameScene.sortMobSprites();
        changePhase(5,now);
    }

    private void finishRoute(long now) {
        require((chargeSeen&79)==79,"Idle, crouch, alternating stride poses and ordinary return shown");
        if(guidedRoute)require(chargeSeen==127&&chargeImpactCount==1&&chargeRecoil,"Guided ray contacts anvil and recoils");
        else require(chargeImpactCount==0&&!chargeRecoil&&routeHitIndex<0,"Off-axis ray continues away from anvil: no fake collision");
        require(chargeAnvil.visible&&Dungeon.level.solid[chargeAnvilCell]&&Dungeon.hero.pos==chargeSide
                &&Dungeon.hero.HP==heroHP&&Dungeon.hero.paralysed==0,"Gate closed, hero safe, anvil intact");
        for(int c=0;c<beforeImpact.length;c++)require(Dungeon.level.map[c]==beforeImpact[c],"No production map change");
        System.out.println("PASS "+(guidedRoute?"aligned ray hit anvil with rebound":"off-axis ray did not touch anvil")+
                "; fixed gate and hero HP");
        if(!guidedRoute){
            guidedRoute=true;
            int w=Dungeon.level.width(),gx=chargeAnvilCell%w,gy=chargeAnvilCell/w;
            routeHeroGoal=(gx-3)+(gy+3)*w;
            leaper.visible=false;stage=3;nextAt=now+350_000_000L;
        } else {passed=true;Gdx.app.exit();}
    }

    private void animateRoutes(long now) {
        float t=(now-phaseAt)/1_000_000_000f;
        switch(phase){
            case 0:
                if(t>.34f){chargePose(1,0);changePhase(1,now);}
                break;
            case 1:
                if(t>.50f&&GameScene.chronoflowCanInteract()){
                    require(Dungeon.hero.pos==targetCell,"Bait is still original target");
                    GameScene.handleCell(chargeSide);changePhase(2,now);
                }
                break;
            case 2:
                if(GameScene.chronoflowCanInteract()&&Dungeon.hero.pos==chargeSide){
                    require(lockedRay.contains(targetCell)&&!lockedRay.contains(Dungeon.hero.pos),
                            "Frozen ray did not retarget player after real movement");
                    changePhase(3,now);
                    System.out.println("PASS side step did not modify locked ray");
                }
                break;
            case 3:
                if(t>.15f){clearChargeWarning();chargePose(2,0);changePhase(4,now);}
                break;
            case 4:
                float duration=guidedRoute?.58f:.78f;
                float u=Math.min(1,t/duration),progress=.08f*u+.92f*(float)Math.pow(u,1.55f);
                int crossed=Math.min(routeTravelIndex,(int)(routeTravelIndex*progress));
                while(chargeDust<crossed){
                    int c=lockedRay.get(chargeDust++);
                    Splash.at(c,0x8D8376,3);CellEmitter.center(c).burst(Speck.factory(Speck.ROCK),2);
                }
                // Ensure both running key poses are shown even on slow CI rendering.
                int stride=2+(crossed%2);
                if(u>.35f&&(chargeSeen&(1<<3))==0)stride=3;
                chargePose(stride,progress);
                if(u>=1f){
                    if(guidedRoute)routeContact(now);
                    else {chargePose(6,1f);changePhase(7,now);}
                }
                break;
            case 5:
                chargePose(4,1-.08f*Math.min(1,t/.19f));
                if(t>.26f){chargeRecoil=true;chargePose(5,.92f);changePhase(6,now);}
                break;
            case 6:
                if(t<.50f)chargePose(5,.92f);
                else if(t<.74f)chargePose(6,.92f+.08f*Math.min(1,(t-.50f)/.24f));
                else chargePose(6,1f);
                if(t>1.02f){finishRoute(now);return;}
                break;
            case 7:
                chargePose(6,1f);
                if(t>.75f){finishRoute(now);return;}
                break;
            default:throw new AssertionError("Unknown route phase");
        }
        if(now>=captureAt){
            screenshot(String.format("%s-%02d.png",guidedRoute?"guided":"ordinary",captureFrame++));
            captureAt=now+70_000_000L;
        }
    }


    // Isolated rehearsal of the level-state change: real native terrain and transition
    // refresh, unlinked actor art. The real optional encounter is NOT implemented here.
    private final List<Integer> forgeBreaks=new ArrayList<>();
    private final Set<Integer> forgeChanged=new HashSet<>();
    private int forgeLadder,forgeHero,forgeCursor,forgeImpact,forgeMobCount;
    private boolean forgeLanded,forgeRefreshed,forgeSealed;
    private long forgeStart;
    private Image forgeWave;
    private float forgeWaveMax;
    private int forgeWaveBands;
    private static final float FORGE_WAVE_TIME=1.22f; // cinematic preview only

    private void refreshForgeTerrain(){
        Dungeon.level.buildFlagMaps();
        Dungeon.level.cleanWalls();
        for(com.shatteredpixel.shatteredpixeldungeon.tiles.CustomTilemap tile:Dungeon.level.customTiles)
            if(tile instanceof CavesBossLevel.ArenaVisuals)((CavesBossLevel.ArenaVisuals)tile).updateState();
        GameScene.resetMap();
        GameScene.updateMap();
        Dungeon.observe();
        GameScene.updateFog();
    }

    private void layOutForgeSummon() throws Exception {
        require(Dungeon.depth==15&&Dungeon.level instanceof CavesBossLevel
                &&RenewedTestMode.active()&&!Dungeon.level.locked,"Disposable real floor15 only");
        int w=Dungeon.level.width(),h=Dungeon.level.height();
        forgeLadder=Dungeon.level.entrance();
        int cx=forgeLadder%w,cy=forgeLadder/w;
        require(cx==16&&cy==25&&Dungeon.level.map[forgeLadder]==Terrain.ENTRANCE,
                "Actual UP staircase to floor14, not north gate to floor16");
        require(Dungeon.level.getTransition(forgeLadder)!=null&&Dungeon.level.getTransition(Dungeon.level.exit())!=null,
                "Both regular exits available in pre-acceptance fixture");
        require(Dungeon.level.heaps.get(forgeLadder)==null,"No heap covered by rehearsal prop");
        // Simulate the already defeated DM-300's open north gate only for this disposable
        // fixture. No call to CavesBossLevel.seal(), which would spawn DM-300 again.
        for(int x=CavesBossLevel.gate.left;x<CavesBossLevel.gate.right;x++)
            Level.set(x+CavesBossLevel.gate.top*w,Terrain.EMPTY);
        // Prepare only dry safe positions for the two actors; no scripted gameplay starts.
        for(int y=cy-3;y<=cy+3;y++)for(int x=cx-4;x<=cx+4;x++){
            int c=x+y*w;
            if(c==forgeLadder)continue;
            int a=Dungeon.level.map[c];
            if((a==Terrain.WATER||a==Terrain.WALL||a==Terrain.WALL_DECO||a==Terrain.INACTIVE_TRAP)
                    &&Actor.findChar(c)==null&&Dungeon.level.heaps.get(c)==null)
                Level.set(c,Terrain.EMPTY);
        }
        forgeHero=(cx+3)+(cy+2)*w;
        startCell=(cx-3)+(cy+1)*w;
        require(previewDry(forgeHero)&&previewDry(startCell),"Safe visual stand positions");
        Dungeon.hero.interrupt();
        Dungeon.hero.pos=forgeHero;
        Dungeon.hero.sprite.interruptMotion();
        Dungeon.hero.sprite.place(forgeHero);
        Dungeon.hero.viewDistance=18;
        refreshForgeTerrain();
        beforeImpact=Dungeon.level.map.clone();heroHP=Dungeon.hero.HP;forgeMobCount=Dungeon.level.mobs.size();
        // Only ordinary perimeter rock inside the existing diggable bounds.
        // This is a sample expansion silhouette, not the final designed arena.
        for(int y=14;y<=37;y++)for(int x=3;x<=29;x++){
            int c=x+y*w,a=beforeImpact[c];
            double dx=(x-cx)/13.4,dy=(y-cy)/12.1;
            if(dx*dx+dy*dy>1.0||!(a==Terrain.WALL||a==Terrain.WALL_DECO)
                    ||!CavesBossLevel.diggableArea.inside(Dungeon.level.cellToPoint(c))
                    ||Actor.findChar(c)!=null||Dungeon.level.heaps.get(c)!=null
                    ||Dungeon.level.plants.get(c)!=null||Dungeon.level.traps.get(c)!=null)continue;
            boolean nearPylon=false;
            for(int p:CavesBossLevel.pylonPositions)if(Dungeon.level.distance(c,p)<=2)nearPylon=true;
            if(!nearPylon)forgeBreaks.add(c);
        }
        require(!forgeBreaks.isEmpty(),"Real perimeter rock selected for the visual wall expansion");
        forgeBreaks.sort((a,b)->Double.compare(forgeRadius(a),forgeRadius(b)));
        forgeWaveMax=(float)forgeRadius(forgeBreaks.get(forgeBreaks.size()-1))+.9f;
        mobLayer=(Group)field(Game.scene(),"mobs");
        SmartTexture forge=readTexture("phase1-activation-strip-228x39.png");
        SmartTexture object=readTexture("preview-anvil-game-56x36.png");
        require(forge.width==228&&forge.height==39&&object.width==56&&object.height==36,"Approved activation and unchanged anvil");
        leaper=new LeapSprite(forge);
        chargeAnvil=new StillSprite(object,56,36,0,40f/56f,26f/36f);
        mobLayer.add(chargeAnvil);chargeAnvil.place(forgeLadder);chargeAnvil.visible=false;
        mobLayer.add(leaper);leaper.place(startCell);leaper.turnTo(startCell,forgeLadder);
        leaper.visible=true;
        forgeWave=forgeWaveArt();forgeWave.visible=false;GameScene.effect(forgeWave);
        centerX=(cx+.5f)*16f;centerY=(cy+.5f)*16f;aim(3f);
        GameScene.sortMobSprites();
        require(Dungeon.level.passable[forgeLadder]&&!chargeAnvil.visible,"Before acceptance ladder open and anvil absent");
        System.out.println("PASS optional entry fixture: no anvil, upstairs ladder "+forgeLadder+" ("+cx+","+cy+"), both transitions present");
        forgeStart=System.nanoTime();captureAt=forgeStart;captureFrame=0;animationFrame=-1;seenPoses=0;
    }

    private void forgePose(int index){
        if(animationFrame!=index){leaper.pose(index);animationFrame=index;seenPoses|=1<<index;}
    }

    // One hand-authored procedural pixel-art dust crest. A narrow pale sandstone
    // leading edge, a dark ochre trailing band and broken gravel grains keep the
    // expanding circumference readable without introducing a magical neon circle.
    private Image forgeWaveArt(){
        Pixmap pix=new Pixmap(224,224,Pixmap.Format.RGBA8888);
        pix.setBlending(Pixmap.Blending.None);
        pix.setColor(0,0,0,0);pix.fill();
        for(int y=0;y<224;y++)for(int x=0;x<224;x++){
            double dx=x-111.5,dy=y-111.5,angle=Math.atan2(dy,dx);
            double r=96+1.45*Math.sin(angle*17)+.9*Math.sin(angle*29+.7);
            double d=Math.hypot(dx,dy)-r;
            int grain=(x*73856093^y*19349663)&255;
            int rgba=0;
            if(d>=-8.0&&d< -3.7&&grain<143)rgba=0x8C6A4D64;
            else if(d>=-3.7&&d< -1.2&&grain<228)rgba=grain<100?0xB38A61A0:0xD2AD7DB8;
            else if(d>=-1.2&&d<1.7&&grain<247)rgba=grain<184?0xF5D8A5F0:0xE1BA88E6;
            else if(d>=1.7&&d<4.1&&grain<92)rgba=0xD4AC7100|0x8B;
            if(rgba!=0)pix.drawPixel(x,y,rgba);
        }
        return new Image(new SmartTexture(pix));
    }

    // Euclidean ground distance: the expanding ring and the actual rock changes
    // share the same center and radius instead of revealing a wall count by time.
    private double forgeRadius(int cell){
        int w=Dungeon.level.width();
        return Math.hypot(cell%w-startCell%w,cell/w-startCell/w);
    }

    private void showForgeWave(float radius,float alpha){
        require(forgeWave!=null,"Shockwave art attached to native effects layer");
        int w=Dungeon.level.width();
        forgeWave.visible=true;
        forgeWave.scale.set(Math.max(.8f,radius)*16f/96f);
        forgeWave.center(new PointF((startCell%w+.5f)*16f,(startCell/w+.5f)*16f));
        forgeWave.alpha(alpha);
    }

    private void forgeGroundCrest(float radius){
        int band=(int)Math.floor(radius/1.5f);
        int w=Dungeon.level.width(),h=Dungeon.level.height();
        while(forgeWaveBands<band){
            float rr=(++forgeWaveBands)*1.5f;
            int samples=Math.min(28,Math.max(10,(int)(rr*3.2f)));
            Set<Integer> emitted=new HashSet<>();
            for(int i=0;i<samples;i++){
                double a=2*Math.PI*(i+.21*(forgeWaveBands%2))/samples;
                int x=(int)Math.round(startCell%w+rr*Math.cos(a));
                int y=(int)Math.round(startCell/w+rr*Math.sin(a));
                if(x<1||y<1||x>=w-1||y>=h-1)continue;
                int c=x+y*w;
                if(Dungeon.level.passable[c]&&!Dungeon.level.pit[c]&&emitted.add(c))
                    Splash.at(c,0xBFA17A,2);
            }
        }
    }

    private void forgeSlam(){
        require(forgeImpact==0&&!chargeAnvil.visible,"One activation impact, no preexisting anvil");
        forgeImpact++;
        showForgeWave(.8f,1f);
        CellEmitter.center(startCell).burst(Speck.factory(Speck.ROCK),12);
        Splash.at(startCell,0xD6B78A,12);
        Camera.main.shake(3.2f,.40f);
        // Transition list is changed at the authored hammer impact, as in the
        // Tengu map-state pattern. This is not a saved game or real encounter lock.
        Dungeon.level.transitions.clear();
        Level.set(forgeLadder,Terrain.CUSTOM_DECO);forgeChanged.add(forgeLadder);
        for(int x=CavesBossLevel.gate.left;x<CavesBossLevel.gate.right;x++){
            int c=x+CavesBossLevel.gate.top*Dungeon.level.width();
            Level.set(c,Terrain.CUSTOM_DECO);forgeChanged.add(c);
        }
        forgeSealed=true;
        refreshForgeTerrain();
        CellEmitter.center(forgeLadder).burst(Speck.factory(Speck.ROCK),16);
        Splash.at(forgeLadder,0xCDA563,8);
        System.out.println("PASS hammer impact removed both transition triggers and actual ladder became solid");
    }

    private void animateForgeSummon(long now){
        float t=(now-forgeStart)/1_000_000_000f;
        // Time values are only for this short cinematic preview, not game turn timings.
        if(t<.55f)forgePose(0);
        else if(t<.88f)forgePose(1);
        else if(t<1.12f)forgePose(2);
        else if(t<1.38f){forgePose(3);if(forgeImpact==0)forgeSlam();}
        else if(t<1.76f)forgePose(4);
        else forgePose(5);
        if(t>=1.12f&&forgeImpact==0)forgeSlam();
        if(forgeImpact>0){
            float u=Math.max(0f,Math.min(1f,(t-1.12f)/FORGE_WAVE_TIME));
            float radius=.8f+(forgeWaveMax-.8f)*u;
            if(u<1f){
                showForgeWave(radius,1f-.24f*u);
                forgeGroundCrest(radius);
            } else {
                forgeWave.visible=false;
                forgeGroundCrest(forgeWaveMax);
            }
            while(forgeCursor<forgeBreaks.size()&&forgeRadius(forgeBreaks.get(forgeCursor))<=radius){
                int c=forgeBreaks.get(forgeCursor++);
                Level.set(c,Terrain.EMPTY_DECO);forgeChanged.add(c);
                GameScene.updateMap(c);
                CellEmitter.center(c).burst(Speck.factory(Speck.ROCK),forgeCursor%2==0?5:3);
                if(forgeCursor%2==0)Splash.at(c,0xD4B38B,3);
            }
            if(t>=1.44f){
                float r=Math.max(0f,Math.min(1f,(t-1.44f)/.70f));
                int reveal=Math.max(1,Math.min(36,(int)(36*r)));
                // Cropping the top of the actual texture and keeping the lower reveal
                // edge at the floor makes a real rise from the ground, not a scale pop.
                chargeAnvil.frame(0,0,56,reveal);
                chargeAnvil.place(forgeLadder);chargeAnvil.visible=true;
                if(r>=1f&&!forgeLanded){
                    forgeLanded=true;
                    CellEmitter.center(forgeLadder).burst(Speck.factory(Speck.ROCK),12);
                    Splash.at(forgeLadder,0xEEC37A,15);
                    Camera.main.shake(1.6f,.20f);
                }
            }
            if(forgeCursor==forgeBreaks.size()&&!forgeRefreshed){refreshForgeTerrain();forgeRefreshed=true;}
        }
        if(now>=captureAt){
            screenshot(String.format("forge-summon-%02d.png",captureFrame++));captureAt=now+75_000_000L;
        }
        if(t>3.55f){
            require(forgeImpact==1&&seenPoses==63&&forgeRefreshed&&forgeLanded&&forgeSealed
                    &&chargeAnvil.visible&&Math.abs(chargeAnvil.height()-26f)<.001f
                    &&Math.abs(chargeAnvil.width()-40f)<.001f,"Six animation poses, one slam, full sized anvil rose from ladder");
            require(forgeWaveBands>=5&&!forgeWave.visible,"Strong outward dust rim traversed the arena and faded");
            require(Dungeon.level.solid[forgeLadder]&&!Dungeon.level.passable[forgeLadder]
                    &&Dungeon.level.transitions.isEmpty(),"Actual ladder sealed; both exit triggers removed");
            require(Dungeon.hero.pos==forgeHero&&Dungeon.hero.HP==heroHP
                    &&Dungeon.level.mobs.size()==forgeMobCount&&Dungeon.depth==15,
                    "Same floor, safe hero, no DM-300 respawn or extra actor");
            for(int c:forgeBreaks)require(Dungeon.level.passable[c]&&Dungeon.level.map[c]==Terrain.EMPTY_DECO,"Expanded rock now walkable");
            for(int c=0;c<beforeImpact.length;c++)if(!forgeChanged.contains(c))
                require(Dungeon.level.map[c]==beforeImpact[c],"Only planned cells changed");
            System.out.println("PASS continuous circular shockwave "+forgeWaveBands+" dust rings, rock changes match Euclidean radius");
            System.out.println("PASS native map refresh: "+forgeBreaks.size()+" planned cells now walkable; ladder solid; both transitions absent; no extra mobs or damage");
            passed=true;Gdx.app.exit();
        }
    }


    /** Art-only comparison of three infusions on the approved native 38x39 idle art.
     * No damage, elemental fields, new mobs or production assets. */
    private final LeapSprite[] infusionSprites=new LeapSprite[4];
    private final int[] infusionCells=new int[4];
    private long infusionStart,infusionCapture;
    private int infusionSeen,infusionFrame;
    private int[] infusionMap;
    private int infusionHeroHP,infusionHeroPos,infusionMobCount;

    // Pixel clusters are keyed to original 38x39 sprites; all four upper-body idle
    // poses use the documented vertical one-pixel breath offset.
    private static final int[][] INFUSION_ARMOR={
        {8,13},{9,13},{10,13},{11,13},{8,14},{9,14},{10,14},{11,14},{9,15},{10,15},{11,15},{10,16},
        {18,16},{19,16},{20,16},{21,16},{17,17},{18,17},{19,17},{20,17},{21,17},{18,18},{19,18},{20,18},{20,19},
        {25,12},{26,12},{24,13},{25,13},{26,13},{24,14},{25,14},
        {10,22},{11,22},{10,23},{11,23},{10,24},
        {26,20},{27,20},{27,21},{28,21}
    };
    private static final int[][] INFUSION_HAMMER={
        {32,13},{33,13},{33,14},{34,14},{35,14},{32,15},{33,15},{34,15},{35,15},
        {33,16},{34,16},{32,17},{33,17},{34,17},{32,18},{33,18},{27,18},{28,18}
    };
    // Deep chroma, saturated color, high luminous core. No global shader tint.
    private static final int[][] INFUSION_COLORS={
        {0x7136CFFF,0xBC72FFFF,0xF6D8FFFF},
        {0x9F2433FF,0xFF424CFF,0xFFD0A1FF},
        {0x1456BBFF,0x29B6F8FF,0xC8F4FFFF}
    };

    private boolean inCluster(int[][] points,int x,int y){
        for(int[] p:points)if(p[0]==x&&p[1]==y)return true;
        return false;
    }

    private SmartTexture makeInfusion(Pixmap src,int element){
        Pixmap tex=new Pixmap(38*16,39,Pixmap.Format.RGBA8888);
        tex.setBlending(Pixmap.Blending.None);
        tex.setColor(0,0,0,0);tex.fill();
        int[] hue=INFUSION_COLORS[element];
        for(int mode=0;mode<4;mode++)for(int f=0;f<4;f++){
            int outFrame=mode*4+f,dy=f==1?-1:f==3?1:0,opaque=0,changed=0;
            int coilCount=0,armorCount=0,hammerCount=0;
            for(int y=0;y<39;y++)for(int x=0;x<38;x++){
                int old=src.getPixel(f*38+x,y),color=old;
                if((old&255)>0){
                    opaque++;
                    int yy=y-dy;
                    int r=(old>>>24)&255,g=(old>>>16)&255,b=(old>>>8)&255;
                    boolean coil=yy>=6&&yy<=11&&((x>=9&&x<=14)||(x>=23&&x<=27))
                            &&g>r+15&&b>r+10;
                    // Deliberately reserve the original miner helmet, face and green
                    // waist valve: only pre-defined armor inlays and hammer face glow.
                    boolean armor=inCluster(INFUSION_ARMOR,x,yy);
                    boolean hammer=inCluster(INFUSION_HAMMER,x,yy);
                    if(mode>=1&&coil){
                        color=(x+y+f)%3==0?hue[2]:hue[1];coilCount++;
                    } else if(mode>=2&&armor){
                        color=(x+y)%4==0?hue[2]:((x+yy+f)%4==1?hue[0]:hue[1]);armorCount++;
                    } else if(mode>=3&&hammer){
                        color=(x+yy)%4==0?hue[2]:((x+yy+f)%4==1?hue[0]:hue[1]);hammerCount++;
                    }
                    if(old!=color)changed++;
                }
                tex.drawPixel(outFrame*38+x,y,color);
            }
            // CI protects the silhouette and most of the original pixels from
            // accidental recoloring. Different colors use the identical masks.
            require(changed<=opaque*.14f,"At least 86% of opaque original pixels unchanged");
            if(mode==3){
                require(coilCount>=5&&armorCount>=32&&hammerCount>=12,
                        "Each fully charged pose has readable coil + dispersed armor inlays + hammer");
                if(f==0)System.out.println("PASS charged color "+element+" changed="+changed+"/"+opaque+
                        " coil="+coilCount+" armor="+armorCount+" hammer="+hammerCount);
            }
        }
        return new SmartTexture(tex);
    }

    private void layOutInfusions() throws Exception {
        // Same real floor15 map transformation fixture as the approved opening.
        // This simply prepares the after-opening arena, it is not a live boss.
        layOutForgeSummon();
        forgeSlam();
        for(int c:forgeBreaks){Level.set(c,Terrain.EMPTY_DECO);forgeChanged.add(c);}
        chargeAnvil.frame(0,0,56,36);chargeAnvil.place(forgeLadder);chargeAnvil.visible=true;
        leaper.visible=false;forgeWave.visible=false;
        refreshForgeTerrain();
        Pixmap src=new Pixmap(Gdx.files.absolute(art.resolve("phase1-idle-strip-152x39.png").toString()));
        require(src.getWidth()==152&&src.getHeight()==39,"Approved original native idle strip");
        for(int i=0;i<3;i++)infusionSprites[i+1]=new LeapSprite(makeInfusion(src,i));
        infusionSprites[0]=new LeapSprite(new SmartTexture(src));
        int[] xs={9,14,19,24};
        for(int i=0;i<4;i++){
            // A single four-character comparison on the actual game terrain.
            // Nothing is added to the actor list, all are visual stand-ins.
            int c=safeCell(xs[i],29);
            infusionCells[i]=c;
            LeapSprite sprite=infusionSprites[i];
            require(Math.abs(sprite.width()-25f)<.001f&&Math.abs(sprite.height()-26f)<.001f,
                    "Unchanged 25x26 logical sprite dimensions");
            mobLayer.add(sprite);sprite.place(c);sprite.visible=true;
        }
        GameScene.sortMobSprites();
        centerX=16.5f*16f;centerY=28.5f*16f;aim(3f);
        infusionMap=Dungeon.level.map.clone();
        infusionHeroHP=Dungeon.hero.HP;infusionHeroPos=Dungeon.hero.pos;infusionMobCount=Dungeon.level.mobs.size();
        infusionStart=0;infusionCapture=0;infusionFrame=0;infusionSeen=0;
        System.out.println("PASS visual stand-ins only: original, violet lightning, red fire, blue water, after-opening arena");
    }
    private void animateInfusions(long now){
        if(infusionStart==0){infusionStart=now;infusionCapture=now;}
        float t=(now-infusionStart)/1_000_000_000f;
        int idle=(int)(t/.24f)%4;
        int charge=t<.55f?0:t<.98f?1:t<1.45f?2:3;
        infusionSeen|=1<<charge;
        for(int i=0;i<4;i++){
            // For every idle breath pose, the exact same native anatomy is retained.
            infusionSprites[i].pose(i==0?idle:charge*4+idle);
            infusionSprites[i].place(infusionCells[i]);
        }
        if(now>=infusionCapture){
            screenshot(String.format("infusion-%02d.png",infusionFrame++));
            infusionCapture=now+80_000_000L;
        }
        if(t>2.85f){
            require(infusionSeen==15,"Four states rendered: neutral, coil, armor, fully infused weapon");
            require(Dungeon.hero.HP==infusionHeroHP&&Dungeon.hero.pos==infusionHeroPos
                    &&Dungeon.level.mobs.size()==infusionMobCount&&Dungeon.depth==15,
                    "No gameplay or hero damage from infusion art");
            for(int c=0;c<infusionMap.length;c++)require(infusionMap[c]==Dungeon.level.map[c],"No map changes during infusion");
            screenshot("infusion-comparison.png");
            System.out.println("PASS three native infusion palettes, synchronized coil-armor-hammer activation, original frame size, no gameplay mutation");
            passed=true;Gdx.app.exit();
        }
    }


    /** Real-engine visual rehearsal of the three distinct releases.
     * Native detached fire/electricity render emitters, real water terrain.
     * No enemy actor, combat damage, skill duration or cooldown changes. */
    private final LeapSprite[] releaseIdleSprites=new LeapSprite[3], releaseSlamSprites=new LeapSprite[3];
    private Group releaseEffects;
    private final List<Integer> conductWater=new ArrayList<>(), fireFan=new ArrayList<>(), waterPool=new ArrayList<>();
    private final Set<Integer> releaseChanged=new HashSet<>();
    private Electricity visualElectric;
    private Fire visualFire;
    private BlobEmitter electricEmitter,fireEmitter;
    private int releaseKind, releaseFrame, releaseImpact, releaseCursor, releasePoses;
    private int releaseBoss,releaseTarget,releaseHero,releaseHP,releaseMobs,isolatedWater;
    private int[] releaseBaseline;
    private int quenchedFire;
    private long releaseStart,releaseCapture,releaseArcAt;

    private boolean region(int x,int y,int x1,int y1,int x2,int y2){
        return x>=x1&&x<=x2&&y>=y1&&y<=y2;
    }
    // The approved idle colors are conserved on all of the authored heavy-slam
    // poses. Inlays follow the moving armor and hammer rather than the screen.
    private SmartTexture chargedSlam(Pixmap src,int element){
        Pixmap out=new Pixmap(190,39,Pixmap.Format.RGBA8888);
        out.setBlending(Pixmap.Blending.None);
        out.setColor(0,0,0,0);out.fill();
        int[] hue=INFUSION_COLORS[element];
        for(int f=0;f<5;f++){
            int opaque=0,changed=0,coal=0,armorN=0,hammerN=0;
            for(int y=0;y<39;y++)for(int x=0;x<38;x++){
                int old=src.getPixel(f*38+x,y),col=old;
                if((old&255)>0){
                    opaque++;int r=(old>>>24)&255,g=(old>>>16)&255,b=(old>>>8)&255;
                    boolean gold=r>105&&r>g&&g>b+12;
                    boolean coil=y<20&&g>r+15&&b>r+10;
                    boolean armor=false,hammer=false;
                    if(f==0||f==4){
                        armor=inCluster(INFUSION_ARMOR,x,y);
                        hammer=inCluster(INFUSION_HAMMER,x,y);
                    } else if(f==1) {
                        armor=gold&&(region(x,y,11,14,15,19)||region(x,y,20,15,24,19)
                                    ||region(x,y,17,24,21,26))&&(x+y)%3!=1;
                        hammer=gold&&region(x,y,24,2,31,10)&&(x+y)%3!=1;
                    } else if(f==2) {
                        armor=gold&&(region(x,y,9,13,14,17)||region(x,y,16,19,22,22)
                                    ||region(x,y,25,18,27,21)||region(x,y,5,25,9,26))&&(x+y)%3!=1;
                        hammer=gold&&region(x,y,29,25,36,34)&&(x+y)%3!=1;
                    } else {
                        armor=gold&&(region(x,y,8,15,13,19)||region(x,y,16,19,21,22)
                                    ||region(x,y,24,16,26,20)||region(x,y,7,25,10,29))&&(x+y)%3!=1;
                        hammer=gold&&region(x,y,29,26,36,34)&&(x+y)%3!=1;
                    }
                    if(coil){col=(x+y)%3==0?hue[2]:hue[1];coal++;}
                    else if(hammer){col=(x+y)%4==0?hue[2]:hue[1];hammerN++;}
                    else if(armor){col=(x+y)%4==0?hue[2]:hue[1];armorN++;}
                    if(col!=old)changed++;
                }
                out.drawPixel(f*38+x,y,col);
            }
            require(changed<opaque*.18f&&coal>=2&&armorN>=8&&hammerN>=6,
                    "Color inlays follow every moving swing pose, preserve black-gold");
        }
        return new SmartTexture(out);
    }

    private int releaseCell(int dx,int dy){return releaseTarget+dx+dy*Dungeon.level.width();}
    private boolean safeReleaseCell(int c){
        return Dungeon.level.insideMap(c)&&Dungeon.level.passable[c]&&!Dungeon.level.pit[c]
                &&Actor.findChar(c)==null&&Dungeon.level.heaps.get(c)==null
                &&Dungeon.level.plants.get(c)==null&&Dungeon.level.traps.get(c)==null
                &&c!=forgeLadder&&c!=releaseBoss;
    }
    private void waterAtRelease(int c){
        require(safeReleaseCell(c),"Preview water on safe unoccupied floor");
        if(!Dungeon.level.water[c]){
            require(Dungeon.level.setCellToWater(false,c),"Native setCellToWater succeeded");
            releaseChanged.add(c);
        }
        GameScene.ripple(c);
    }
    private void layOutReleases() throws Exception {
        layOutForgeSummon();
        forgeSlam();
        for(int c:forgeBreaks){Level.set(c,Terrain.EMPTY_DECO);forgeChanged.add(c);}
        chargeAnvil.frame(0,0,56,36);chargeAnvil.place(forgeLadder);chargeAnvil.visible=true;
        leaper.visible=false;forgeWave.visible=false;
        int w=Dungeon.level.width();
        releaseBoss=11+28*w;releaseTarget=12+28*w;
        releaseHero=10+32*w;
        // Safe dry rehearsal region around the future electric water channel.
        // Map edits are kept in the disposable scene, never shipped to CavesBossLevel.
        for(int y=24;y<=33;y++)for(int x=9;x<=21;x++){
            int c=x+y*w,a=Dungeon.level.map[c];
            if(c!=forgeLadder&&Actor.findChar(c)==null&&Dungeon.level.heaps.get(c)==null
                &&Dungeon.level.plants.get(c)==null&&(a==Terrain.WATER||a==Terrain.WALL
                    ||a==Terrain.WALL_DECO||a==Terrain.INACTIVE_TRAP||a==Terrain.EMPTY_DECO))
                Level.set(c,Terrain.EMPTY);
        }
        require(previewDry(releaseBoss)&&previewDry(releaseHero),"Safe visual boss and hero staging");
        Dungeon.hero.interrupt();Dungeon.hero.pos=releaseHero;
        Dungeon.hero.sprite.interruptMotion();Dungeon.hero.sprite.place(releaseHero);
        Dungeon.hero.viewDistance=18;refreshForgeTerrain();
        releaseHP=Dungeon.hero.HP;releaseMobs=Dungeon.level.mobs.size();
        // One orthogonal, branching connected wet path, plus a separate dry-gap pool.
        for(int[] p:new int[][]{{1,0},{2,0},{3,0},{4,0},{4,-1},{4,1},{5,1}})
            conductWater.add(releaseCell(p[0],p[1]));
        isolatedWater=releaseCell(7,0);
        // Directional fire fan: short central apex with wider distal rows.
        for(int dx=0;dx<=5;dx++){
            int half=dx==0?0:Math.min(3,(dx+1)/2);
            for(int dy=-half;dy<=half;dy++)fireFan.add(releaseCell(dx,dy));
        }
        // Distinct rounded pool, expanding outward from impact into pre-existing fire.
        for(int dx=0;dx<=5;dx++)for(int dy=-3;dy<=3;dy++){
            if(Math.hypot(dx-2.0,dy)<=2.45)waterPool.add(releaseCell(dx,dy));
        }
        waterPool.sort((a,b)->Double.compare(Math.hypot(a%w-releaseTarget%w,a/w-releaseTarget/w),
                               Math.hypot(b%w-releaseTarget%w,b/w-releaseTarget/w)));
        for(int c:conductWater)require(safeReleaseCell(c),"Connected fixture has no actor/heap/plant");
        require(safeReleaseCell(isolatedWater)&&safeReleaseCell(releaseTarget),"Dry-gap and impact safe");
        for(int c:fireFan)require(safeReleaseCell(c),"Fan clear of actor, heap and stairs");
        for(int c:waterPool)require(safeReleaseCell(c),"Pool clear of actor, heap and stairs");
        Pixmap idle=new Pixmap(Gdx.files.absolute(art.resolve("phase1-idle-strip-152x39.png").toString()));
        Pixmap slam=new Pixmap(Gdx.files.absolute(art.resolve("phase1-heavy-slam-strip-190x39.png").toString()));
        require(idle.getWidth()==152&&slam.getWidth()==190&&slam.getHeight()==39,"Approved idle and heavy slam");
        for(int i=0;i<3;i++){
            releaseIdleSprites[i]=new LeapSprite(makeInfusion(idle,i));
            releaseSlamSprites[i]=new LeapSprite(chargedSlam(slam,i));
            for(LeapSprite sprite:new LeapSprite[]{releaseIdleSprites[i],releaseSlamSprites[i]}){
                mobLayer.add(sprite);sprite.place(releaseBoss);sprite.visible=false;
                require(Math.abs(sprite.width()-25f)<.001f&&Math.abs(sprite.height()-26f)<.001f,
                        "Every element keeps native logical size");
            }
        }
        idle.dispose();slam.dispose();
        releaseEffects=(Group)field(Game.scene(),"effects");
        centerX=15f*16f;centerY=28.7f*16f;aim(3f);
        GameScene.sortMobSprites();
        releaseKind=0;releaseStart=0;releaseImpact=0;
    }

    private void releasePose(boolean slam,int frame,float lunge){
        for(int i=0;i<3;i++){
            releaseIdleSprites[i].visible=false;releaseSlamSprites[i].visible=false;
        }
        LeapSprite sprite=slam?releaseSlamSprites[releaseKind]:releaseIdleSprites[releaseKind];
        sprite.pose(frame);
        sprite.flight(releaseBoss,releaseTarget,lunge,0f);
        sprite.visible=true;
        if(slam)releasePoses|=1<<frame;
    }

    private void beginElement(long now) {
        if(releaseKind==0){
            for(int c:conductWater)waterAtRelease(c);
            waterAtRelease(isolatedWater);
            refreshForgeTerrain();
        }else if(releaseKind==1){
            if(visualElectric!=null)visualElectric.fullyClear();
            if(electricEmitter!=null)electricEmitter.killAndErase();
            for(int c:conductWater)Level.set(c,Terrain.EMPTY);
            Level.set(isolatedWater,Terrain.EMPTY);
            refreshForgeTerrain();
        } // Third stage keeps the detached fire fan for an actual extinguishing demo.
        releaseChanged.clear();releaseBaseline=Dungeon.level.map.clone();
        releaseFrame=0;releaseCursor=0;releasePoses=0;releaseImpact=0;
        releaseStart=now;releaseCapture=now;releaseArcAt=now;
        quenchedFire=0;
        releasePose(false,12,0);
    }
    private void addVioletArc(List<Lightning.Arc> arcs,int a,int b) throws Exception{
        Lightning.Arc arc=new Lightning.Arc(a,b);
        ((Image)field(arc,"arc1")).hardlight(0xC887FF);
        ((Image)field(arc,"arc2")).hardlight(0xC887FF);
        arcs.add(arc);
    }
    private void conductArcs() throws Exception{
        List<Lightning.Arc> arcs=new ArrayList<>();
        int w=Dungeon.level.width();
        addVioletArc(arcs,releaseTarget,conductWater.get(0));
        for(int a:conductWater)for(int b:conductWater)
            if(a<b&&(Math.abs(a-b)==w||(a/w==b/w&&Math.abs(a-b)==1)))addVioletArc(arcs,a,b);
        releaseEffects.add(new Lightning(arcs,null));
    }
    private void releaseContact(long now) throws Exception {
        require(releaseImpact==0,"One impact per release");
        releaseImpact=1;
        Camera.main.shake(2.4f,.22f);
        CellEmitter.center(releaseTarget).burst(Speck.factory(Speck.ROCK),5);
        int tint=releaseKind==0?0xC887FF:releaseKind==1?0xFF6140:0x56C3FF;
        Splash.at(releaseTarget,tint,15);
        if(releaseKind==0){
            // Detached real Electricity blob, one native evolve, on empty cells only.
            // Its original flood logic determines connected water, not a scripted damage effect.
            visualElectric=new Electricity();
            visualElectric.seed(Dungeon.level,releaseTarget,3);
            visualElectric.act();
            for(int c:conductWater)require(visualElectric.cur[c]>0,"Native electricity reached connected water");
            require(visualElectric.cur[isolatedWater]==0,"Native electricity stopped at dry gap");
            electricEmitter=new BlobEmitter(visualElectric);releaseEffects.add(electricEmitter);
            conductArcs();
            releaseArcAt=now+290_000_000L;
            System.out.println("PASS native electricity spread through "+conductWater.size()+" connected tiles; separated water unaffected");
        } else if(releaseKind==1){
            visualFire=new Fire();
            visualFire.seed(Dungeon.level,releaseTarget,4);
            fireEmitter=new BlobEmitter(visualFire);releaseEffects.add(fireEmitter);
        }
    }
    private void animateReleases(long now) throws Exception{
        if(releaseStart==0)beginElement(now);
        float t=(now-releaseStart)/1_000_000_000f;
        int idle=(int)(t/.24f)%4;
        if(t<.55f)releasePose(false,12+idle,0);
        else if(t<.76f)releasePose(true,0,0);
        else if(t<1.08f)releasePose(true,1,-.035f);
        else if(t<1.30f){releasePose(true,2,.14f);if(releaseImpact==0)releaseContact(now);}
        else if(t<1.60f)releasePose(true,3,.08f);
        else if(t<1.86f)releasePose(true,4,0);
        else releasePose(false,12+idle,0);
        if(t>=1.08f&&releaseImpact==0)releaseContact(now);
        if(releaseImpact==1){
            if(releaseKind==0&&now>=releaseArcAt&&t<2.28f){
                conductArcs();releaseArcAt=now+320_000_000L;
            } else if(releaseKind==1){
                int total=(int)Math.floor(Math.min(1f,Math.max(0f,(t-1.08f)/.72f))*fireFan.size());
                while(releaseCursor<total){
                    int c=fireFan.get(releaseCursor++);
                    if(c!=releaseTarget)visualFire.seed(Dungeon.level,c,4);
                    Splash.at(c,0xF96837,2);
                }
            } else if(releaseKind==2){
                int total=(int)Math.floor(Math.min(1f,Math.max(0f,(t-1.08f)/.85f))*waterPool.size());
                while(releaseCursor<total){
                    int c=waterPool.get(releaseCursor++);
                    waterAtRelease(c);Splash.at(c,0x6FD2FF,4);
                    if(visualFire!=null&&visualFire.cur[c]>0){visualFire.clear(c);quenchedFire++;}
                }
                Dungeon.observe();GameScene.updateFog();
            }
        }
        if(now>=releaseCapture){
            String name=releaseKind==0?"lightning":releaseKind==1?"fire":"water";
            screenshot(String.format("%s-release-%02d.png",name,releaseFrame++));
            releaseCapture=now+75_000_000L;
        }
        if(t>3.0f){
            require(releaseImpact==1&&releasePoses==31,"All five charged heavy-slam poses, one impact");
            require(Dungeon.hero.HP==releaseHP&&Dungeon.hero.pos==releaseHero
                    &&Dungeon.level.mobs.size()==releaseMobs&&Dungeon.depth==15,"No actual actor hit or extra actor");
            if(releaseKind==0){
                require(visualElectric.cur[isolatedWater]==0,"Isolated water unaffected");
                System.out.println("PASS violet attack, native electric connected-water visual, no hero damage");
            } else if(releaseKind==1){
                for(int c:fireFan)require(visualFire.cur[c]>0,"All directional cone fire cells seeded");
                System.out.println("PASS red attack, original FlameParticle fire fan "+fireFan.size()+" cells (fixture only)");
            } else {
                require(quenchedFire>0,"Water quenched existing real flame cells");
                for(int c:waterPool)require(Dungeon.level.water[c]&&visualFire.cur[c]==0,"Water pool formed; fire cleared inside");
                require(visualFire.volume>0,"Fire outside water pool still exists");
                System.out.println("PASS blue attack, native water pool "+waterPool.size()+" cells, extinguished "+quenchedFire+" fire cells, outside fire survives");
            }
            for(int c=0;c<releaseBaseline.length;c++)
                if(!releaseChanged.contains(c))require(Dungeon.level.map[c]==releaseBaseline[c],"No unintended terrain mutation");
            if(releaseKind==2){passed=true;Gdx.app.exit();}
            else {releaseKind++;releaseStart=0;}
        }
    }


    /** Water silhouette comparison and high-pressure exhaust: art-only fixtures
     * on the real post-opening floor 15. No production module state or gas damage. */
    private final List<List<Integer>> shapeOptions=new ArrayList<>();
    private final List<Integer> exhaustFan=new ArrayList<>();
    private int shapeIndex=0,exhaustFrame=0,exhaustCursor=0,exhaustSeen=0,exhaustPoseIndex=0;
    private int[] shapeBaseline,exhaustBaseline;
    private long shapeAt,exhaustStart,exhaustCapture,pressurePuffAt;
    private LeapSprite exhaustSprite;
    private final LeapSprite[] exhaustVariants=new LeapSprite[3];
    private int gasKind;
    // Fixed order for visual review; production selects one gas randomly per cast.
    private static final String[] GAS_NAMES={"toxic","acid","paralytic"};
    private static final int[] GAS_TINT={0x50FF60,0xFF6938,0xFFFF66};
    private static final int[] GAS_JET={0x93C85D,0xFF8544,0xF5DA45};
    private static final int[] GAS_CHARGE={0xA1C644,0xCD4E24,0xBEA129};
    private static final int[] GAS_BRIGHT={0xD2EE62,0xFF7540,0xFFF060};
    private static final int[] GAS_HOT={0xFFFBB1,0xFFB77F,0xFFFFBC};
    private Blob detachedGas;
    private final List<Emitter> gasBursts=new ArrayList<>();
    private final Emitter.Factory acidCloud=new Emitter.Factory(){
        @Override public void emit(Emitter emitter,int index,float x,float y){
            // Native gas mote and lifecycle, but orange-red rather than the
            // original corrosion particle's gray-to-orange color transition.
            Speck p=(Speck)emitter.recycle(Speck.class);
            p.reset(index,x,y,Speck.TOXIC);
            p.hardlight(index%3==0?0xFFAC59:0xFF6938);
        }
    };
    private Emitter.Factory gasCloudFactory(){
        return gasKind==1?acidCloud:Speck.factory(gasKind==0?Speck.TOXIC:Speck.PARALYSIS);
    }
    private int rgba(int rgb){return (rgb<<8)|255;}
    private BlobEmitter toxicVisual;
    private Emitter pressureJet;
    private boolean ventOpened,ventStopped,valveDetail;
    private int valveOpenSamples;
    private final Emitter.Factory directedVent=new Emitter.Factory(){
        @Override public void emit(Emitter emitter,int index,float x,float y){
            Speck p=(Speck)emitter.recycle(Speck.class);
            p.reset(index,x,y,Speck.JET);
            p.hardlight(index%3==0?GAS_HOT[gasKind]:GAS_JET[gasKind]);
            p.speed.set(95+(index%5)*9,-13+(index%7)*4);
            p.acc.set(-70,0);
        }
    };

    private void valvePixel(Pixmap out,int f,int x,int y,int rgba){
        if(x>=0&&x<38&&y>=0&&y<39)out.drawPixel(f*38+x,y,rgba);
    }
    private void paintOpenValve(Pixmap out,int f,int cx,int cy,boolean bright){
        // Original green tank's cap is now flipped up-left, exposing a larger
        // dark valve aperture with a warm metal rim. Native 38x39 canvas stays.
        int edge=bright?0xFFE394FF:0xC88C42FF;
        int bronze=bright?0xC88331FF:0x874C27FF;
        int rimShadow=0x483123FF, hole=0x211E1AFF;
        for(int dy=-3;dy<=3;dy++)for(int dx=-3;dx<=3;dx++){
            int rr=dx*dx+dy*dy;
            if(rr>12)continue;
            int c=rr>=9?rimShadow:rr>=4?(dy<1?edge:bronze):hole;
            valvePixel(out,f,cx+dx,cy+dy,c);
        }
        // Hinge and raised three-pixel brass lid profile visibly displaced.
        valvePixel(out,f,cx-3,cy-4,0x493222FF);
        valvePixel(out,f,cx-2,cy-4,bronze);
        valvePixel(out,f,cx-1,cy-4,edge);
        valvePixel(out,f,cx-3,cy-3,bronze);
        valvePixel(out,f,cx-2,cy-3,edge);
        valvePixel(out,f,cx-1,cy-3,0x705334FF);
        // Hot pressure pin on the rim, dark center stays legible as an opening.
        valvePixel(out,f,cx+2,cy-1,bright?0xFFF0C5FF:0xF0B05BFF);
        valvePixel(out,f,cx+2,cy,bright?0xFFCE68FF:0xA95C2FFF);
    }
    private SmartTexture exhaustArt(int kind){
        Pixmap idle=new Pixmap(Gdx.files.absolute(art.resolve("phase1-idle-strip-152x39.png").toString()));
        Pixmap brace=new Pixmap(Gdx.files.absolute(art.resolve("phase1-charge-strip-266x39.png").toString()));
        Pixmap out=new Pixmap(38*8,39,Pixmap.Format.RGBA8888);
        out.setBlending(Pixmap.Blending.None);out.setColor(0,0,0,0);out.fill();
        for(int f=0;f<8;f++){
            boolean crouch=f>=1&&f<=4;
            Pixmap base=crouch?brace:idle;
            int srcFrame=crouch?1:0;
            for(int y=0;y<39;y++)for(int x=0;x<38;x++){
                int px=base.getPixel(srcFrame*38+x,y);
                if((f==1||f==2)&&(px&255)>0&&x<=6&&y>=23&&y<=31){
                    int r=(px>>>24)&255,g=(px>>>16)&255,b=(px>>>8)&255;
                    if(g>r+14&&g>b+24)
                        px=rgba(f==2?((x+y)%3==0?GAS_HOT[kind]:GAS_BRIGHT[kind]):GAS_CHARGE[kind]);
                }
                out.drawPixel(f*38+x,y,px);
            }
            if(f==1||f==2){
                valvePixel(out,f,3,25,rgba(f==2?GAS_HOT[kind]:GAS_BRIGHT[kind]));
                valvePixel(out,f,4,25,rgba(f==2?GAS_BRIGHT[kind]:GAS_CHARGE[kind]));
            }
            if(f>=3&&f<=6)
                paintOpenValve(out,f,crouch?3:4,crouch?27:24,f==3||f==5);
        }
        // Closed poses are true original idle pixels, not a recolored return.
        for(int y=0;y<39;y++)for(int x=0;x<38;x++){
            require(out.getPixel(x,y)==idle.getPixel(x,y)&&out.getPixel(7*38+x,y)==idle.getPixel(x,y),
                    "Closed valve exactly restores approved neutral idle");
        }
        // Each open frame exposes an actual aperture and a contrasting lid.
        for(int f=3;f<=6;f++){
            int cx=f<=4?3:4,cy=f<=4?27:24;
            require(out.getPixel(f*38+cx,cy)==0x211E1AFF&&out.getPixel(f*38+cx-1,cy-4)!=0,
                    "Dark valve opening plus bright raised lid in every exposed frame");
        }
        idle.dispose();brace.dispose();
        return new SmartTexture(out);
    }

    private void layOutExhaustAndShapes() throws Exception {
        // Reuse the approved open-arena release fixture and its native dry test region.
        layOutReleases();
        shapeBaseline=Dungeon.level.map.clone();
        shapeOptions.add(new ArrayList<>(waterPool));
        List<Integer> longStrip=new ArrayList<>(),wideStrip=new ArrayList<>();
        // Equal 21-cell examples isolate the silhouette trade-off, not balance.
        for(int dx=0;dx<=6;dx++)for(int dy=-1;dy<=1;dy++)longStrip.add(releaseCell(dx,dy));
        for(int dx=0;dx<=2;dx++)for(int dy=-3;dy<=3;dy++)wideStrip.add(releaseCell(dx,dy));
        shapeOptions.add(longStrip);shapeOptions.add(wideStrip);
        for(List<Integer> shape:shapeOptions){
            require(shape.size()==21,"All comparison shapes have equal example area");
            for(int c:shape)require(safeReleaseCell(c),"Pool shape on safe unoccupied rehearsal floor");
        }
        for(int dx=0;dx<=4;dx++){
            int half=dx==0?0:Math.min(2,(dx+1)/2);
            for(int dy=-half;dy<=half;dy++)exhaustFan.add(releaseCell(dx,dy));
        }
        for(int c:exhaustFan)require(safeReleaseCell(c),"Forward toxic plume avoids actual actors/heaps");
        for(int k=0;k<3;k++){
            exhaustVariants[k]=new LeapSprite(exhaustArt(k));
            LeapSprite sprite=exhaustVariants[k];
            mobLayer.add(sprite);sprite.place(releaseBoss);sprite.visible=false;
            require(Math.abs(sprite.width()-25f)<.001f&&Math.abs(sprite.height()-26f)<.001f,
                    "All exhaust poses retain original native model dimensions");
        }
        exhaustSprite=exhaustVariants[0];
        GameScene.sortMobSprites();
        shapeIndex=0;shapeAt=0;
    }
    private void restorePoolShape(){
        for(int i=0;i<shapeBaseline.length;i++){
            if(Dungeon.level.map[i]!=shapeBaseline[i])Level.set(i,shapeBaseline[i]);
        }
        refreshForgeTerrain();
    }
    private void animatePoolShapes(long now) {
        if(shapeIndex>=3){
            restorePoolShape();
            releaseIdleSprites[2].visible=false;
            exhaustSprite.visible=true;exhaustSprite.pose(0);exhaustSprite.place(releaseBoss);
            centerX=14f*16f;centerY=28.5f*16f;aim(4f);
            exhaustBaseline=Dungeon.level.map.clone();
            exhaustStart=0;exhaustCapture=0;exhaustFrame=0;
            stage=5;nextAt=now+250_000_000L;
            return;
        }
        if(shapeAt==0){
            restorePoolShape();
            for(int c:shapeOptions.get(shapeIndex))waterAtRelease(c);
            refreshForgeTerrain();
            releaseIdleSprites[2].pose(12);
            releaseIdleSprites[2].flight(releaseBoss,releaseTarget,0,0);
            releaseIdleSprites[2].visible=true;
            shapeAt=now;
            return;
        }
        if(now-shapeAt>420_000_000L){
            int count=0;
            Set<Integer> shape=new HashSet<>(shapeOptions.get(shapeIndex));
            for(int c:shape)if(Dungeon.level.water[c])count++;
            require(count==21,"Exactly 21 native water cells in current footprint");
            for(int c=0;c<shapeBaseline.length;c++)if(!shape.contains(c))
                require(Dungeon.level.map[c]==shapeBaseline[c],"No other changes in water candidate");
            String[] names={"round","long","wide"};
            screenshot("water-shape-"+names[shapeIndex]+".png");
            System.out.println("PASS pool "+names[shapeIndex]+": "+count+" equal-area native water tiles");
            shapeIndex++;shapeAt=0;
        }
    }
    private void exhaustPose(int f){
        exhaustPoseIndex=f;
        exhaustSprite.pose(f);exhaustSprite.place(releaseBoss);exhaustSprite.turnTo(releaseBoss,releaseTarget);
        exhaustSprite.visible=true;exhaustSeen|=1<<f;
    }
    private PointF valveWorld(){
        boolean crouch=exhaustPoseIndex>=1&&exhaustPoseIndex<=4;
        return new PointF(exhaustSprite.x+(crouch?3:4)*(25f/38f),
                exhaustSprite.y+(crouch?27:24)*(26f/39f));
    }
    private void openVent(long now){
        require(!ventOpened,"Only one pressure release");
        ventOpened=true;
        // The high-speed jet starts at the rendered side tank. Drawing the jet on
        // the ground layer keeps the vulnerable valve silhouette readable.
        pressureJet=GameScene.floorEmitter();
        pressureJet.pos(valveWorld());pressureJet.pour(directedVent,.026f);
        detachedGas=gasKind==0?new ToxicGas():gasKind==1?new CorrosiveGas():new ParalyticGas();
        detachedGas.seed(Dungeon.level,releaseTarget,4);
        toxicVisual=new BlobEmitter(detachedGas);
        if(gasKind==1)toxicVisual.pour(acidCloud,.4f);
        releaseEffects.add(toxicVisual);
        Camera.main.shake(1.3f,.17f);
        Splash.at(valveWorld(),0xF9CA78,5);
        System.out.println("PASS opened physical side valve and forward "+GAS_NAMES[gasKind]+" jet initiated");
    }
    private void animateExhaust(long now){
        if(exhaustStart==0){exhaustStart=now;exhaustCapture=now;pressurePuffAt=now;}
        float t=(now-exhaustStart)/1_000_000_000f;
        if(t<.52f)exhaustPose(0);
        else if(t<.78f)exhaustPose(1);
        else if(t<1.02f)exhaustPose(2);
        else if(t<1.48f)exhaustPose(3);
        else if(t<1.82f)exhaustPose(4);
        else if(t<3.28f)exhaustPose((int)((t-1.82f)/.27f)%2==0?5:6);
        else exhaustPose(7);
        if(t>=.52f&&t<1.02f&&now>=pressurePuffAt){
            Emitter steam=GameScene.emitter();steam.pos(valveWorld());
            steam.burst(Speck.factory(Speck.STEAM),2);
            pressurePuffAt=now+145_000_000L;
        }
        if(t>=1.02f&&!ventOpened)openVent(now);
        if(ventOpened){
            if(!ventStopped){
                pressureJet.pos(valveWorld());
                if(t>=1.74f){pressureJet.on=false;ventStopped=true;}
            }
            int n=(int)Math.floor(Math.min(1f,Math.max(0f,(t-1.02f)/.65f))*exhaustFan.size());
            while(exhaustCursor<n){
                int c=exhaustFan.get(exhaustCursor++);
                if(c!=releaseTarget)detachedGas.seed(Dungeon.level,c,4);
                Emitter burst=CellEmitter.center(c);
                burst.burst(gasCloudFactory(),exhaustCursor%2==0?3:2);
                gasBursts.add(burst);
            }
            if(ventStopped&&exhaustPoseIndex>=5&&exhaustPoseIndex<=6)valveOpenSamples++;
        }
        if(!valveDetail&&t>=2.38f&&t<3.1f){
            screenshot("exhaust-"+GAS_NAMES[gasKind]+"-valve-open.png");valveDetail=true;
        }
        if(now>=exhaustCapture){
            screenshot(String.format("exhaust-%s-%02d.png",GAS_NAMES[gasKind],exhaustFrame++));exhaustCapture=now+75_000_000L;
        }
        if(t>3.95f){
            require(exhaustSeen==255&&ventOpened&&ventStopped&&valveOpenSamples>3&&valveDetail,
                    "All eight poses, directed spray ended while physically open valve remained visibly exposed");
            for(int c:exhaustFan)require(detachedGas.cur[c]>0,"Detached gas cloud on forward preview tiles");
            require(detachedGas.cur[releaseHero]==0&&Dungeon.hero.HP==releaseHP
                    &&Dungeon.hero.pos==releaseHero&&Dungeon.level.mobs.size()==releaseMobs,
                    "Hero not in visual plume; no actual actor damage or new mob");
            for(int c=0;c<exhaustBaseline.length;c++)require(Dungeon.level.map[c]==exhaustBaseline[c],"Gas does not mutate terrain");
            require((gasKind==0&&detachedGas instanceof ToxicGas)||(gasKind==1&&detachedGas instanceof CorrosiveGas)||(gasKind==2&&detachedGas instanceof ParalyticGas),"Correct native gas type");
            System.out.println("PASS "+GAS_NAMES[gasKind]+": charged/braced, directional jet, "+exhaustFan.size()+" visual cells, open aperture after jet, closed idle restored");
            if(gasKind==2){passed=true;Gdx.app.exit();return;}
            // Fully isolate each visual trial. The random choice is specified in
            // the design; the test deliberately showcases all three once.
            toxicVisual.killAndErase();
            pressureJet.killAndErase();
            for(Emitter burst:gasBursts)burst.killAndErase();
            gasBursts.clear();
            exhaustSprite.visible=false;
            gasKind++;
            exhaustSprite=exhaustVariants[gasKind];
            exhaustSprite.visible=true;exhaustSprite.pose(0);exhaustSprite.place(releaseBoss);
            exhaustStart=0;exhaustCapture=0;exhaustFrame=0;exhaustCursor=0;exhaustSeen=0;valveOpenSamples=0;
            ventOpened=false;ventStopped=false;valveDetail=false;
            nextAt=now+350_000_000L;
        }
    }


    /** Corrected half-plate cut directly from the approved armor frame.
     * Detached landscape art only: no heap, pickup, actor, blocking terrain or battle state. */
    private final Image[] debrisPreview=new Image[3];
    private final int[] debrisCells=new int[3];
    private LeapSprite debrisBossSprite;
    private int[] debrisBaseline;
    private int debrisShot;
    private int debrisHeapCount;
    private void layOutDebris() throws Exception {
        layOutReleases();
        // Embed exact accepted-source candidate atlas solely into the test harness,
        // independent of production assets and Android packaging.
        byte[] png=java.util.Base64.getDecoder().decode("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");
        Pixmap raw=new Pixmap(png,0,png.length);
        require(raw.getWidth()==72&&raw.getHeight()==72,"Native three-view atlas, 24x24 cells");
        SmartTexture tex=new SmartTexture(raw);
        TextureFilm film=new TextureFilm(tex,24,24);
        debrisBossSprite=new LeapSprite(readTexture("phase1-idle-strip-152x39.png"));
        mobLayer.add(debrisBossSprite);debrisBossSprite.pose(0);
        debrisBossSprite.place(releaseBoss);debrisBossSprite.turnTo(releaseBoss,releaseTarget);
        Group ground=(Group)field(Game.scene(),"floorEmitters");
        Group scrap=new Group();ground.add(scrap);
        int w=Dungeon.level.width();
        int[][] spots={{13,29},{15,29},{17,29}};
        for(int k=0;k<3;k++){
            int c=spots[k][0]+spots[k][1]*w;
            require(safeReleaseCell(c)&&!Dungeon.level.water[c],"Dry, visible, unobstructed ground for debris");
            debrisCells[k]=c;
            Image img=new Image(tex);
            img.frame(film.get(k*3+2));
            scrap.add(img);debrisPreview[k]=img;
        }
        debrisBaseline=Dungeon.level.map.clone();
        debrisHeapCount=Dungeon.level.heaps.valueList().size();
        debrisShot=0;centerX=14.5f*16f;centerY=28.7f*16f;
        setDebrisSize(16f,3f);
        GameScene.sortMobSprites();
    }
    private void setDebrisSize(float logical,float zoom){
        int w=Dungeon.level.width();
        for(int k=0;k<3;k++){
            Image img=debrisPreview[k];
            img.scale.set(logical/24f);
            int c=debrisCells[k];
            img.center(new PointF((c%w+.5f)*16f,(c/w+.5f)*16f));
            require(Math.abs(img.width()-logical)<.001f&&Math.abs(img.height()-logical)<.001f,"Exact logical floor footprint");
        }
        aim(zoom);
    }
    private void photographDebris(long now){
        String[] names={"debris-16-zoom3.png","debris-16-zoom4.png","debris-12-zoom3.png","debris-12-zoom4.png"};
        screenshot(names[debrisShot]);
        for(int c:debrisCells)require(Dungeon.level.passable[c]&&Actor.findChar(c)==null&&Dungeon.level.heaps.get(c)==null,
                "Debris is art only, no pickup or obstruction");
        require(Dungeon.level.heaps.valueList().size()==debrisHeapCount&&Dungeon.hero.HP==releaseHP&&Dungeon.hero.pos==releaseHero
                &&Dungeon.level.mobs.size()==releaseMobs,"No hero, actor or heap changes");
        for(int c=0;c<debrisBaseline.length;c++)require(debrisBaseline[c]==Dungeon.level.map[c],"No terrain mutations during debris display");
        debrisShot++;
        if(debrisShot==4){
            System.out.println("PASS source-matched half-plate and coil/tank top views, 16/12 logical pixel sizes at real zoom3/4; no pickup/obstacle or actor changes");
            passed=true;Gdx.app.exit();return;
        }
        setDebrisSize(debrisShot<2?16f:12f,debrisShot%2==0?3f:4f);
        nextAt=now+700_000_000L;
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
                    layOutDebris();
                    stage=6;nextAt=System.nanoTime()+650_000_000L;
                    break;
                case 3:
                    animatePoolShapes(System.nanoTime());
                    break;
                case 4:
                    animateRoutes(System.nanoTime());
                    break;
                case 5:
                    animateExhaust(System.nanoTime());
                    break;
                case 6:
                    photographDebris(System.nanoTime());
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
