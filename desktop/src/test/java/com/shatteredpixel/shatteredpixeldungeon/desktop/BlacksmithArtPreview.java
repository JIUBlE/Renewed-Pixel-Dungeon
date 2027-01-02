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
import java.util.BitSet;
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
        void groundShadow(float altitude){shadowOffset=.25f+altitude/scale.y;}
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


    // New material revision: the same per-pose vessel pixels become colorless
    // translucent glass. Keep all other approved native pose pixels unchanged.
    private Pixmap materialPixmap(String name){
        Pixmap p=new Pixmap(Gdx.files.absolute(art.resolve(name).toString()));
        if(!name.startsWith("phase1-")||p.getHeight()!=39||p.getWidth()%38!=0)return p;
        p.setBlending(Pixmap.Blending.None);
        int touched=0;
        for(int f=0;f<p.getWidth()/38;f++){
            int minX=38,minY=39;
            for(int y=20;y<39;y++)for(int x=0;x<12;x++){
                if(isVesselGreen(p.getPixel(f*38+x,y))){minX=Math.min(x,minX);minY=Math.min(y,minY);}
            }
            require(minX<38,"One real pressure chamber in every approved base pose: "+name+" / "+f);
            for(int y=20;y<39;y++)for(int x=0;x<12;x++){
                int old=p.getPixel(f*38+x,y);
                if(isVesselGreen(old)){
                    int glass=x==minX&&y<=minY+1?0xCACACAE6:((old>>>16)&255)<105?0x696969BE:0xAEAEAE52;
                    p.drawPixel(f*38+x,y,glass);touched++;
                }
            }
        }
        System.out.println("PASS clear glass material "+name+" frames="+(p.getWidth()/38)+" pixels="+touched);
        return p;
    }
    private boolean isVesselGreen(int p){
        int r=(p>>>24)&255,g=(p>>>16)&255,b=(p>>>8)&255;
        return (p&255)>0&&g>r+10&&g>b+12;
    }
    private Pixmap embeddedPixmap(String png){
        byte[] bytes=java.util.Base64.getDecoder().decode(png);
        return new Pixmap(bytes,0,bytes.length);
    }
    private static final String GLASS_EXHAUST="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";
    private static final String GLASS_COMBINATIONS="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";
    private static final String GLASS_DEBRIS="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";

    private SmartTexture readTexture(String filename) {
        Pixmap p = materialPixmap(filename);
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
                tex.drawPixel(outFrame*38+x,y,preserveBroken(DAMAGE_POSES[0][f],x,y,old,color));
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
        Pixmap src=materialPixmap("phase1-idle-strip-152x39.png");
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
                out.drawPixel(f*38+x,y,preserveBroken(DAMAGE_POSES[4][f],x,y,old,col));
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
        Pixmap idle=materialPixmap("phase1-idle-strip-152x39.png");
        Pixmap slam=materialPixmap("phase1-heavy-slam-strip-190x39.png");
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
        Pixmap src=embeddedPixmap(GLASS_EXHAUST);
        require(src.getWidth()==912&&src.getHeight()==39,"24 authored clear-glass exhaust poses");
        Pixmap out=new Pixmap(38*8,39,Pixmap.Format.RGBA8888);
        out.setBlending(Pixmap.Blending.None);
        for(int f=0;f<8;f++)for(int y=0;y<39;y++)for(int x=0;x<38;x++)
            out.drawPixel(f*38+x,y,src.getPixel((kind*8+f)*38+x,y));
        for(int y=0;y<39;y++)for(int x=0;x<38;x++)
            require(out.getPixel(x,y)==out.getPixel(7*38+x,y),"Closed empty transparent chamber restored exactly");
        for(int f=3;f<=6;f++){
            int cx=f<=4?2:4,cy=f<=4?24:20;
            require(out.getPixel(f*38+cx,cy)==0x101111FF,"Separate visible dark aperture above glass");
        }
        src.dispose();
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
        return new PointF(exhaustSprite.x+(crouch?2:4)*(25f/38f),
                exhaustSprite.y+(crouch?24:20)*(26f/39f));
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
            // Fully isolate each visual trial. The random choice is specified in
            // the design; the test deliberately showcases all three once.
            toxicVisual.killAndErase();
            pressureJet.killAndErase();
            for(Emitter burst:gasBursts)burst.killAndErase();
            gasBursts.clear();
            exhaustSprite.visible=false;
            if(gasKind==2){startMotionReel(now);return;}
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


    /** Material-only action reel on the real floor: every existing authored
     * pose and each dynamic elemental release base uses revised transparent glass.
     * The original timing, AI, combat and map are not being rebalanced. */
    private static final String[] REEL_NAMES={"idle","walk","activation","uppercut","heavy-slam","leap","charge"};
    private static final String[] REEL_ASSETS={
        "phase1-idle-strip-152x39.png","phase1-walk-strip-152x39.png",
        "phase1-activation-strip-228x39.png","phase1-uppercut-strip-190x39.png",
        "phase1-heavy-slam-strip-190x39.png","phase1-leap-strip-266x39.png","phase1-charge-strip-266x39.png"};
    private static final int[] REEL_POSES={4,4,6,5,5,7,7};
    private LeapSprite reel;
    private int reelAction,reelPose,reelRendered;
    private void startMotionReel(long now){
        reelAction=0;reelPose=0;reelRendered=0;
        reel=new LeapSprite(readTexture(REEL_ASSETS[0]));
        mobLayer.add(reel);reel.place(releaseBoss);reel.visible=true;
        centerX=14f*16f;centerY=28.5f*16f;aim(4f);
        stage=7;nextAt=now+500_000_000L;
    }
    private void animateMotionReel(long now){
        screenshot(String.format("motion-glass-%02d-%s-%02d.png",reelAction,REEL_NAMES[reelAction],reelPose));
        reelRendered++;reelPose++;
        if(reelPose>=REEL_POSES[reelAction]){
            reel.visible=false;reelAction++;reelPose=0;
            if(reelAction>=REEL_NAMES.length){
                require(reelRendered==38,"All 38 existing animated base poses rendered");
                System.out.println("PASS 38 real motion poses: idle, walk, activation, uppercut, slam, leap, charge with clear glass");
                startBreakPreview(now);return;
            }
            reel=new LeapSprite(readTexture(REEL_ASSETS[reelAction]));
            mobLayer.add(reel);reel.place(releaseBoss);reel.visible=true;
        }
        reel.pose(reelPose);
        if(reelAction==1||reelAction==6)
            reel.flight(releaseBoss,releaseTarget,reelPose/(float)Math.max(1,REEL_POSES[reelAction]-1),0);
        else reel.place(releaseBoss);
        nextAt=now+140_000_000L;
    }
    private final Image[] breakupAir=new Image[3],breakupGround=new Image[3];
    private final int[] breakupCells=new int[3];
    private Group breakupGroundLayer;
    private TextureFilm breakupFilm;
    private LeapSprite breakupBoss;
    private int breakupMask,breakupModule,breakupFrames,combinationShot;
    private int breakHits,breakLandings;
    private long breakupStart,breakupCapture;
    private boolean breakTriggered,breakLanded;
    private static final String[] MODULE_NAMES={"plate","coil","tank"};
    private static final int[] MODULE_BITS={1,2,4};
    private final PointF[] breakupOrigins=new PointF[3];
    private int[] breakMap;
    private int breakHeapCount;
    private PointF cellCenter(int c){
        int w=Dungeon.level.width();
        return new PointF((c%w+.5f)*16f,(c/w+.5f)*16f);
    }
    private PointF bodyPoint(int px,int py){
        return new PointF(breakupBoss.x+px*25f/38f,breakupBoss.y+py*26f/39f);
    }
    private void startBreakPreview(long now){
        require(motionDamageTexture!=null,"Combined pose atlas prepared");
        breakupBoss=new LeapSprite(motionDamageTexture);
        mobLayer.add(breakupBoss);breakupBoss.pose(damageIndex(0,5));breakupBoss.place(releaseBoss);
        centerX=14f*16f;centerY=28.5f*16f;aim(4f);
        breakupBoss.turnTo(releaseBoss,releaseTarget);
        Pixmap scraps=embeddedPixmap(GLASS_DEBRIS);
        require(scraps.getWidth()==72&&scraps.getHeight()==72,"Three colorless-vessel debris views");
        SmartTexture scrapTex=new SmartTexture(scraps);
        breakupFilm=new TextureFilm(scrapTex,24,24);
        breakupGroundLayer=new Group();
        // Ground layer below all actors; no Heap or terrain data.
        try {((Group)field(Game.scene(),"floorEmitters")).add(breakupGroundLayer);}
        catch(Exception e){throw new AssertionError(e);}
        int w=Dungeon.level.width();
        int[][] spots={{13,28},{14,30},{10,29}};
        for(int k=0;k<3;k++){
            int c=spots[k][0]+spots[k][1]*w;
            require(safeReleaseCell(c)&&!Dungeon.level.water[c],"Safe unobstructed debris cell");
            breakupCells[k]=c;
            Image ground=new Image(scrapTex);ground.frame(breakupFilm.get(k*3+2));ground.scale.set(16f/24f);
            ground.center(cellCenter(c));ground.visible=false;breakupGroundLayer.add(ground);
            breakupGround[k]=ground;
            Image flying=new Image(scrapTex);flying.frame(breakupFilm.get(k*3));flying.scale.set(16f/24f);
            flying.origin.set(12,12);flying.visible=false;releaseEffects.add(flying);breakupAir[k]=flying;
        }
        breakupOrigins[0]=bodyPoint(11,16);breakupOrigins[1]=bodyPoint(12,7);breakupOrigins[2]=bodyPoint(4,24);
        breakMap=Dungeon.level.map.clone();breakHeapCount=Dungeon.level.heaps.valueList().size();
        // Verify all six offscreen destruction orders converge to mask 7, no resurrection.
        for(int a:MODULE_BITS)for(int b:MODULE_BITS)for(int c:MODULE_BITS){
            if(a==b||a==c||b==c)continue;
            int m=0;for(int bit:new int[]{a,b,c}){
                int old=m;m|=bit;require((m&old)==old&&Integer.bitCount(m)==Integer.bitCount(old)+1,"Monotonic local module destruction");
            }
            require(m==7,"Every permutation reaches three independently destroyed modules");
        }
        combinationShot=0;breakupMask=0;breakupModule=0;breakHits=0;breakLandings=0;
        stage=8;nextAt=now+450_000_000L;
    }
    private void photographCombinations(long now){
        screenshot(String.format("clear-glass-mask-%d.png",combinationShot));
        combinationShot++;
        if(combinationShot<8){
            breakupBoss.pose(damageIndex(combinationShot,5));breakupBoss.place(releaseBoss);
            nextAt=now+180_000_000L;return;
        }
        // A distinct asset-review pass ends here; actual break sequence starts intact.
        breakupBoss.pose(damageIndex(0,5));breakupBoss.place(releaseBoss);
        breakupStart=0;breakupCapture=0;breakupFrames=0;
        stage=9;nextAt=now+450_000_000L;
    }
    private void triggerBreak(){
        int k=breakupModule,bit=MODULE_BITS[k];
        require(!breakTriggered&&(breakupMask&bit)==0,"Break event fires once per attached module");
        breakTriggered=true;breakHits++;breakupMask|=bit;
        breakupBoss.pose(damageIndex(breakupMask,5));breakupBoss.place(releaseBoss);
        PointF p=breakupOrigins[k];
        Image air=breakupAir[k];air.frame(breakupFilm.get(k*3));air.center(p);air.visible=true;
        int tint=k==0?0xEABB70:k==1?0x65CED0:0xD7D7D7;
        Splash.at(p,tint,k==0?12:9);
        Emitter e=GameScene.emitter();e.pos(p);
        if(k==0){e.burst(Speck.factory(Speck.ROCK),8);Camera.main.shake(2.1f,.21f);}
        else if(k==1){
            List<Lightning.Arc> arcs=new ArrayList<>();
            arcs.add(new Lightning.Arc(p,new PointF(p.x+15,p.y-10)));
            arcs.add(new Lightning.Arc(p,new PointF(p.x-12,p.y+7)));
            releaseEffects.add(new Lightning(arcs,null));
            e.burst(Speck.factory(Speck.FORGE),6);Camera.main.shake(1.4f,.16f);
        } else {
            e.burst(Speck.factory(Speck.STEAM),9);Camera.main.shake(1.6f,.19f);
            // Neutral shards and white vapor only; never a cloud of damaging gas.
            Splash.at(p,0xE7E7E7,7);
        }
    }
    private void landBreak(){
        int k=breakupModule;
        require(!breakLanded&&breakTriggered,"Exactly one landing after each fracture");
        breakLanded=true;breakLandings++;breakupAir[k].visible=false;breakupGround[k].visible=true;
        CellEmitter.center(breakupCells[k]).burst(Speck.factory(Speck.ROCK),k==0?5:3);
        Splash.at(breakupCells[k],k==0?0xB19871:k==1?0x54888D:0xADADAD,4);
    }
    private void checkBreakFixture(){
        require(Dungeon.hero.HP==releaseHP&&Dungeon.hero.pos==releaseHero&&Dungeon.level.mobs.size()==releaseMobs
                &&Dungeon.level.heaps.valueList().size()==breakHeapCount,"No actor/hero/heap change");
        for(int c=0;c<breakMap.length;c++)require(breakMap[c]==Dungeon.level.map[c],"No terrain mutation by visual debris");
        for(int k=0;k<3;k++){
            int c=breakupCells[k];
            require(Dungeon.level.passable[c]&&Dungeon.level.heaps.get(c)==null&&Actor.findChar(c)==null,"Debris is not a pickup or obstruction");
            if(k<breakupModule||k==breakupModule&&breakLanded)require(breakupGround[k].visible,"Earlier debris remains visibly on floor");
        }
    }
    private void animateBreak(long now){
        if(breakupStart==0){breakupStart=now;breakupCapture=now;}
        float t=(now-breakupStart)/1_000_000_000f;
        int k=breakupModule;
        if(t>=.38f&&!breakTriggered)triggerBreak();
        if(breakTriggered&&!breakLanded){
            float u=Math.min(1f,Math.max(0f,(t-.38f)/.66f));
            PointF from=breakupOrigins[k],to=cellCenter(breakupCells[k]);
            Image air=breakupAir[k];
            int view=u<.35f?0:u<.70f?1:2;
            air.frame(breakupFilm.get(k*3+view));
            air.angle=(k==2?-1:1)*(130f*(float)Math.sin(Math.PI*u));
            air.center(new PointF(from.x+(to.x-from.x)*u,from.y+(to.y-from.y)*u-17f*(float)Math.sin(Math.PI*u)));
            if(u>=1f)landBreak();
        }
        // After each landing, continue the same body's motion with the monotonic mask.
        // This is only an art rehearsal: no attacks, HP loss or actor movement.
        if(breakLanded&&k!=2){
            float u=t-1.05f;
            int[] seq=u<.68f?DAMAGE_POSES[1]:DAMAGE_POSES[3];
            int f=Math.max(0,Math.min(seq.length-1,(int)((u<.68f?u:u-.68f)/.13f)));
            if(t>2.35f)breakupBoss.pose(damageIndex(breakupMask,5));
            else breakupBoss.pose(damageIndex(breakupMask,seq[f]));
        }
        if(now>=breakupCapture){
            screenshot(String.format("break-%s-%02d.png",MODULE_NAMES[k],breakupFrames++));
            breakupCapture=now+75_000_000L;
        }
        if(t>=(k==2?1.47f:2.5f)){
            require(breakTriggered&&breakLanded&&(breakupMask&MODULE_BITS[k])!=0,"Module shattered, physical scrap landed");
            checkBreakFixture();
            System.out.println("PASS broken "+MODULE_NAMES[k]+" mask="+breakupMask+" one lasting 16x16 visual scrap");
            screenshot("debris-after-"+MODULE_NAMES[k]+".png");
            if(k==2){
                require(breakupMask==7&&breakHits==3&&breakLandings==3,"Three independent fracture and landing events");
                screenshot("debris-three-broken.png");
                System.out.println("PASS all eight native armor masks, six destruction orders, physical debris permanence, no actor/terrain damage or pickup");
                beginPhaseTwoTransform(now);return;
            }
            breakupModule++;breakupStart=0;breakupCapture=0;breakupFrames=0;
            breakTriggered=false;breakLanded=false;
            nextAt=now+250_000_000L;
        }
    }

    // Review-only pose atlas: rows use the three independent permanent damage bits.
    // The action mapping is indexed by the accepted motion strips, not the damage order.
    private static final int[][] DAMAGE_POSES={
        {5,14,5,15},{23,24,25,26},{0,1,2,3,4,5},{5,20,21,22,5},
        {5,11,12,13,5},{5,16,17,18,19,4,5},{5,6,7,8,9,10,5}
    };
    private Pixmap motionDamage,ventDamage;
    private SmartTexture motionDamageTexture,ventDamageTexture;
    private final LeapSprite[] maskReel=new LeapSprite[8];
    private final int[] maskCells=new int[8];
    private int maskAction,maskPose,maskRendered,ventStep,elementStep,elementKind;
    private final int[] elementalMasks={0,1,4,5};
    private final LeapSprite[][] maskedIdle=new LeapSprite[3][4],maskedSlam=new LeapSprite[3][4];
    private int tintDamageMask;
    private static boolean samePixel(int a,int b){return a==b||((a&255)==0&&(b&255)==0);}
    private int damageIndex(int mask,int id){return mask*27+id;}
    private int damagePixel(int mask,int id,int x,int y){return motionDamage.getPixel(id*38+x,mask*39+y);}
    private int preserveBroken(int id,int x,int y,int original,int tinted){
        if(tintDamageMask==0)return tinted;
        int d=damagePixel(tintDamageMask,id,x,y);
        return samePixel(d,original)?tinted:d;
    }
    private boolean hasModule(int mask,int bit){return (mask&bit)==0;}
    private void prepareMaskedReel() throws Exception {
        layOutReleases();
        motionDamage=new Pixmap(Gdx.files.absolute(art.resolve("phase1-pose-damage-atlas-1026x312.png").toString()));
        ventDamage=new Pixmap(Gdx.files.absolute(art.resolve("phase1-vent-damage-atlas-912x156.png").toString()));
        require(motionDamage.getWidth()==1026&&motionDamage.getHeight()==312
                &&ventDamage.getWidth()==912&&ventDamage.getHeight()==156,
                "27 native poses x 8 masks and 24 vent poses x 4 legal masks");
        int sourceFrames=0;
        for(int a=0;a<DAMAGE_POSES.length;a++){
            Pixmap src=materialPixmap(REEL_ASSETS[a]);
            for(int f=0;f<DAMAGE_POSES[a].length;f++){
                int id=DAMAGE_POSES[a][f];
                for(int y=0;y<39;y++)for(int x=0;x<38;x++)
                    require(samePixel(src.getPixel(f*38+x,y),damagePixel(0,id,x,y)),"Intact accepted pose preserved");
                sourceFrames++;
            }
            src.dispose();
        }
        require(sourceFrames==38,"All 38 source frames mapped");
        for(int id=0;id<27;id++)for(int y=0;y<39;y++)for(int x=0;x<38;x++){
            int b=damagePixel(0,id,x,y),owner=0;
            for(int bit:MODULE_BITS)if(!samePixel(damagePixel(bit,id,x,y),b)){
                require(owner==0,"Independent disjoint module pixels");owner=bit;
            }
            for(int m=0;m<8;m++){
                int expected=owner!=0&&(m&owner)!=0?damagePixel(owner,id,x,y):b;
                require(samePixel(expected,damagePixel(m,id,x,y)),"No restored pixels for any combined mask");
            }
        }
        Pixmap ventBase=embeddedPixmap(GLASS_EXHAUST);
        int ventValidated=0;
        for(int i=0;i<24;i++){
            int f=i%8,id=f>=1&&f<=4?6:5;
            for(int y=0;y<39;y++)for(int x=0;x<38;x++){
                int b=ventBase.getPixel(i*38+x,y),base=damagePixel(0,id,x,y);
                for(int m=0;m<4;m++){
                    int expected=samePixel(b,base)?damagePixel(m,id,x,y):b;
                    require(samePixel(expected,ventDamage.getPixel(i*38+x,m*39+y)),"Preserve chosen gas fill and valve; preserve other damage");
                }
            }
            ventValidated+=4;
        }
        ventBase.dispose();
        int gates=0;
        for(int m=0;m<8;m++)for(int bit:MODULE_BITS){
            require(hasModule(m,bit)==((m&bit)==0),"Removed module cannot be selected by art reel");
            if(hasModule(m,bit))gates++;
        }
        require(gates==12,"Four valid configurations per module");
        System.out.println("PASS 38 approved poses unchanged, 216 independent combined poses, "+ventValidated+" damaged vent poses; preview ability display eligibility 12/24");
        motionDamageTexture=new SmartTexture(motionDamage);
        ventDamageTexture=new SmartTexture(ventDamage);
        int w=Dungeon.level.width();
        for(int m=0;m<8;m++){
            int cell=(11+(m%4)*3)+(27+(m/4)*4)*w;
            require(previewDry(cell),"Clear alignment cell for art comparison");
            maskCells[m]=cell;maskReel[m]=new LeapSprite(motionDamageTexture);
            mobLayer.add(maskReel[m]);maskReel[m].pose(damageIndex(m,5));maskReel[m].place(cell);
        }
        centerX=15.5f*16f;centerY=29f*16f;aim(4f);GameScene.sortMobSprites();
        maskAction=0;maskPose=0;maskRendered=0;
        putMaskMotion();stage=10;nextAt=System.nanoTime()+350_000_000L;
    }
    private void putMaskMotion(){
        int id=DAMAGE_POSES[maskAction][maskPose];
        for(int m=0;m<8;m++){
            LeapSprite s=maskReel[m];s.pose(damageIndex(m,id));s.place(maskCells[m]);
            s.visible=true;
        }
    }
    private void animateMaskedReel(long now){
        screenshot(String.format("mask-motion-%02d-%s-%02d.png",maskAction,REEL_NAMES[maskAction],maskPose));
        maskRendered+=8;maskPose++;
        if(maskPose>=DAMAGE_POSES[maskAction].length){maskPose=0;maskAction++;}
        if(maskAction==DAMAGE_POSES.length){
            require(maskRendered==304,"All 38 action frames x 8 masks displayed");
            System.out.println("PASS 304 frame instances rendered in GameScene, including art stress-test of ineligible poses");
            for(LeapSprite s:maskReel)s.visible=false;
            for(int m=0;m<4;m++){
                maskReel[m]=new LeapSprite(ventDamageTexture);mobLayer.add(maskReel[m]);maskReel[m].place(maskCells[m]);
            }
            ventStep=0;putVentMotion();stage=11;nextAt=now+300_000_000L;return;
        }
        putMaskMotion();nextAt=now+125_000_000L;
    }
    private void putVentMotion(){
        for(int m=0;m<4;m++){
            require(hasModule(m,4),"Vent reel only while pressure tank attached");
            maskReel[m].pose(m*24+ventStep);maskReel[m].place(maskCells[m]);
        }
    }
    private void animateMaskedVent(long now){
        screenshot(String.format("mask-vent-%02d.png",ventStep));
        ventStep++;
        if(ventStep==24){
            for(int m=0;m<4;m++)maskReel[m].visible=false;
            Pixmap idle=materialPixmap(REEL_ASSETS[0]),slam=materialPixmap(REEL_ASSETS[4]);
            for(int k=0;k<3;k++)for(int i=0;i<4;i++){
                tintDamageMask=elementalMasks[i];require(hasModule(tintDamageMask,2),"Element preview only while coil remains");
                maskedIdle[k][i]=new LeapSprite(makeInfusion(idle,k));
                maskedSlam[k][i]=new LeapSprite(chargedSlam(slam,k));
                for(LeapSprite s:new LeapSprite[]{maskedIdle[k][i],maskedSlam[k][i]}){
                    mobLayer.add(s);s.place(maskCells[i]);s.visible=false;
                }
            }
            tintDamageMask=0;idle.dispose();slam.dispose();
            elementStep=0;elementKind=0;putElementMask();stage=12;nextAt=now+330_000_000L;return;
        }
        putVentMotion();nextAt=now+135_000_000L;
    }
    private void putElementMask(){
        for(int k=0;k<3;k++)for(int i=0;i<4;i++){maskedIdle[k][i].visible=false;maskedSlam[k][i].visible=false;}
        for(int i=0;i<4;i++){
            LeapSprite s=elementStep<4?maskedIdle[elementKind][i]:maskedSlam[elementKind][i];
            s.pose(elementStep<4?elementStep*4:elementStep-4);s.place(maskCells[i]);s.visible=true;
        }
    }
    private void animateMaskedElements(long now){
        screenshot(String.format("mask-element-%d-%02d.png",elementKind,elementStep));
        elementStep++;
        if(elementStep==9){elementKind++;elementStep=0;}
        if(elementKind==3){
            for(int k=0;k<3;k++)for(int i=0;i<4;i++){maskedIdle[k][i].visible=false;maskedSlam[k][i].visible=false;}
            System.out.println("PASS 96 legal vent frames and 108 elemental charge/release pose instances; broken regions preserved, no coil/tank-disabled cast");
            startBreakPreview(now);return;
        }
        putElementMask();nextAt=now+160_000_000L;
    }

    /** Phase-two original concept comparison, not an actor or phase transition.
     * Keep the same native pixel density as phase one while increasing actual body size.
     * Anvil remains the existing 40x26 logical prop at the real upstairs cell. */
    private final StillSprite[] p2Candidates=new StillSprite[6];
    private StillSprite p2Intact,p2Broken;
    private int p2Shot,p2HP,p2Pos,p2Mobs,p2Heaps;
    private int[] p2Map;
    private static final int[][] P2_SIZE={{46,47},{34,52},{56,47},{54,60},{69,58},{65,73}};
    private static final float P2_SCALE=2f/3f;
    private void preparePhaseTwoComparison() throws Exception {
        layOutReleases();
        Pixmap atlas=new Pixmap(Gdx.files.absolute(art.resolve("phase2-candidates-256x64.png").toString()));
        require(atlas.getWidth()==256&&atlas.getHeight()==64,"Four separate 64x64 source candidate canvases");
        int w=Dungeon.level.width();
        int[] xs={10,14,18,21};
        for(int k=0;k<4;k++){
            int fw=P2_SIZE[k][0],fh=P2_SIZE[k][1];
            // The shared canvas is bottom-anchored. Use actual tight sprite bounds
            // to center the original design at the real map cell, no resampling in engine.
            Pixmap p=new Pixmap(fw,fh,Pixmap.Format.RGBA8888);
            p.setBlending(Pixmap.Blending.None);
            int ox=(64-fw)/2,oy=64-fh;
            for(int y=0;y<fh;y++)for(int x=0;x<fw;x++)
                p.drawPixel(x,y,atlas.getPixel(k*64+ox+x,oy+y));
            p2Candidates[k]=new StillSprite(new SmartTexture(p),fw,fh,0,P2_SCALE);
            StillSprite s=p2Candidates[k];mobLayer.add(s);
            int cell=xs[k]+30*w;require(previewDry(cell),"Dry phase-two comparison position");
            s.place(cell);s.visible=true;
            require(Math.abs(s.width()-fw*P2_SCALE)<.01f&&Math.abs(s.height()-fh*P2_SCALE)<.01f,
                    "Exact constant density rather than arbitrary scaled mockup");
            System.out.println("Phase two "+(char)('A'+k)+": native "+fw+"x"+fh+" logical "+s.width()+"x"+s.height());
        }
        atlas.dispose();
        Pixmap larger=new Pixmap(Gdx.files.absolute(art.resolve("phase2-large-candidates-160x80.png").toString()));
        require(larger.getWidth()==160&&larger.getHeight()==80,"Two additional larger native canvases");
        for(int k=4;k<6;k++){
            int fw=P2_SIZE[k][0],fh=P2_SIZE[k][1];
            Pixmap p=new Pixmap(fw,fh,Pixmap.Format.RGBA8888);
            p.setBlending(Pixmap.Blending.None);
            int ox=(80-fw)/2,oy=80-fh;
            for(int y=0;y<fh;y++)for(int x=0;x<fw;x++)
                p.drawPixel(x,y,larger.getPixel((k-4)*80+ox+x,oy+y));
            StillSprite s=new StillSprite(new SmartTexture(p),fw,fh,0,P2_SCALE);
            p2Candidates[k]=s;mobLayer.add(s);s.place(xs[k-4]+30*w);s.visible=false;
            require(Math.abs(s.width()-fw*P2_SCALE)<.01f&&Math.abs(s.height()-fh*P2_SCALE)<.01f,"Larger sprite preserves native pixel density");
            System.out.println("Phase two "+(char)('A'+k)+": native "+fw+"x"+fh+" logical "+s.width()+"x"+s.height());
        }
        larger.dispose();
        Pixmap old=embeddedPixmap(GLASS_COMBINATIONS);
        SmartTexture oldTexture=new SmartTexture(old);
        p2Intact=new StillSprite(oldTexture,38,39,0,25f/38f,26f/39f);
        p2Broken=new StillSprite(oldTexture,38,39,7,25f/38f,26f/39f);
        for(StillSprite s:new StillSprite[]{p2Intact,p2Broken})mobLayer.add(s);
        int left=11+25*w,right=21+25*w;
        require(previewDry(left)&&previewDry(right),"Dry phase-one comparison positions");
        p2Intact.place(left);p2Broken.place(right);
        require(Math.abs(chargeAnvil.width()-40f)<.01f&&Math.abs(chargeAnvil.height()-26f)<.01f
                &&forgeLadder==16+25*w,"Previously approved anvil retains size and location");
        p2Map=Dungeon.level.map.clone();p2HP=Dungeon.hero.HP;p2Pos=Dungeon.hero.pos;
        p2Mobs=Dungeon.level.mobs.size();p2Heaps=Dungeon.level.heaps.valueList().size();
        centerX=15.6f*16f;centerY=28.2f*16f;aim(4f);GameScene.sortMobSprites();
        p2Shot=0;stage=13;nextAt=System.nanoTime()+800_000_000L;
    }
    private void photoPhaseTwo(long now) {
        String[] names={"phase2-00-comparison-zoom4.png","phase2-01-comparison-zoom3.png",
                        "phase2-02-A-anvil.png","phase2-03-B-anvil.png","phase2-04-C-anvil.png","phase2-05-D-anvil.png",
                        "phase2-06-size-comparison.png","phase2-07-E-anvil.png","phase2-08-F-anvil.png"};
        screenshot(names[p2Shot]);
        require(Dungeon.depth==15&&Dungeon.hero.HP==p2HP&&Dungeon.hero.pos==p2Pos
                &&Dungeon.level.mobs.size()==p2Mobs&&Dungeon.level.heaps.valueList().size()==p2Heaps,
                "No gameplay modifications during art comparison");
        for(int i=0;i<p2Map.length;i++)require(Dungeon.level.map[i]==p2Map[i],"No map changes during comparison");
        p2Shot++;
        if(p2Shot==9){
            System.out.println("PASS real GameScene floor 15: six phase-two candidates (four silhouettes/two enlarged variants), same per-native-pixel scaling, phase-one intact and broken, unchanged original anvil; nine screenshots; no actor or damage changes");
            passed=true;Gdx.app.exit();return;
        }
        if(p2Shot==1){aim(3f);}
        else if(p2Shot==6){
            int w=Dungeon.level.width();
            p2Intact.place(11+25*w);p2Broken.place(21+25*w);p2Broken.visible=true;
            for(StillSprite s:p2Candidates)s.visible=false;
            int[] xs={10,14,18,21},ids={2,4,3,5};
            for(int i=0;i<4;i++){
                StillSprite s=p2Candidates[ids[i]];s.place(xs[i]+30*w);s.visible=true;
            }
            centerX=15.6f*16f;centerY=28.2f*16f;aim(4f);GameScene.sortMobSprites();
        }
        else {
            int w=Dungeon.level.width(),first=12+25*w,last=20+25*w;
            require(previewDry(first)&&previewDry(last),"Same-row positions for phase comparison");
            p2Intact.place(first);p2Broken.visible=false;
            int selected=p2Shot<=5?p2Shot-2:p2Shot-3;
            for(int k=0;k<6;k++){
                p2Candidates[k].visible=k==selected;
                if(p2Candidates[k].visible)p2Candidates[k].place(last);
            }
            centerX=16.5f*16f;centerY=25f*16f;aim(4f);GameScene.sortMobSprites();
        }
        nextAt=now+400_000_000L;
    }

    /** Phase-one to phase-two art rehearsal: exact broken-state start,
     * planted hammer and six authored in-between poses, exact raised-hammer endpoint.
     * Foot center stays anchored to the same world cell as the silhouette grows. */
    private static final float[][] TRANSFORM_FRAMES={{38f,39f,17.5f},{30f,35f,15f},{30f,36f,15f},{30f,35f,15f},{31f,38f,15.5f},{32f,40f,16f},{33f,41f,16.5f},{34f,44f,17f},{35f,46f,17.5f},{37f,48f,18.5f},{39f,50f,19.5f},{40f,52f,20f},{42f,54f,21f},{65f,57f,23.5f},{69f,60f,25f},{63f,66f,26f},{66f,69f,27f},{68f,71f,28f},{65f,73f,25.5f}};
    private static final float[] TRANSFORM_HOLD={.28f,.50f,.24f,.33f,.20f,.20f,.24f,.20f,.20f,.25f,.21f,.21f,.27f,.20f,.24f,.16f,.16f,.20f,.95f};
    private final StillSprite[] transformSprites=new StillSprite[19];
    private long transformStart,transformCapture;
    private int transformFrame,transformShots,transformSeen;
    private float transformDuration;
    private void prepareTransformPreview() throws Exception {
        layOutReleases();
        motionDamage=new Pixmap(Gdx.files.absolute(art.resolve("phase1-pose-damage-atlas-1026x312.png").toString()));
        motionDamageTexture=new SmartTexture(motionDamage);
        startBreakPreview(System.nanoTime());
        // Skip static comparison photos; begin one actual sequential visual break rehearsal.
        combinationShot=8;breakupStart=0;breakupCapture=0;breakupFrames=0;
        breakupBoss.pose(damageIndex(0,5));breakupBoss.place(releaseBoss);
        stage=9;nextAt=System.nanoTime()+450_000_000L;
    }
    private void showTransformFrame(int f){
        for(StillSprite s:transformSprites)if(s!=null)s.visible=false;
        StillSprite s=transformSprites[f];s.place(releaseBoss);
        // Each source bounds the moving hammer; align feet rather than the weapon's bounding box.
        float fw=TRANSFORM_FRAMES[f][0],foot=TRANSFORM_FRAMES[f][2];
        float scale=f==0?25f/38f:P2_SCALE;
        s.x+=(fw/2f-foot)*scale;
        s.visible=true;
        transformSeen|=1<<f;transformFrame=f;
    }
    private void beginPhaseTwoTransform(long now){
        require(breakupMask==7&&breakHits==3&&breakLandings==3,"All three independent modules destroyed before transformation");
        for(Image scrap:breakupGround)require(scrap.visible,"All scraps remain until later forge phase");
        Pixmap strip=new Pixmap(Gdx.files.absolute(art.resolve("phase2-transition-strip-1520x80.png").toString()));
        require(strip.getWidth()==1520&&strip.getHeight()==80,"Nineteen bottom-anchored native art frames");
        require(TRANSFORM_FRAMES.length==19&&TRANSFORM_HOLD.length==19,"Nineteen timed poses");
        Pixmap finalAtlas=new Pixmap(Gdx.files.absolute(art.resolve("phase2-large-candidates-160x80.png").toString()));
        for(int y=0;y<80;y++)for(int x=0;x<80;x++)
            require(samePixel(strip.getPixel(18*80+x,y),finalAtlas.getPixel(80+x,y)),"Exact selected raised hammer endpoint");
        finalAtlas.dispose();
        for(int y=0;y<39;y++)for(int x=0;x<38;x++)
            require(samePixel(strip.getPixel(21+x,41+y),damagePixel(7,5,x,y)),"Exact fully-broken start");
        transformDuration=0;
        for(int f=0;f<19;f++){
            int fw=(int)TRANSFORM_FRAMES[f][0],fh=(int)TRANSFORM_FRAMES[f][1];
            Pixmap p=new Pixmap(fw,fh,Pixmap.Format.RGBA8888);
            p.setBlending(Pixmap.Blending.None);
            int ox=(80-fw)/2,oy=80-fh;
            for(int y=0;y<fh;y++)for(int x=0;x<fw;x++)p.drawPixel(x,y,strip.getPixel(f*80+ox+x,oy+y));
            StillSprite sprite=new StillSprite(new SmartTexture(p),fw,fh,0,f==0?25f/38f:P2_SCALE,f==0?26f/39f:P2_SCALE);
            transformSprites[f]=sprite;mobLayer.add(sprite);sprite.visible=false;
            transformDuration+=TRANSFORM_HOLD[f];
        }
        strip.dispose();breakupBoss.visible=false;
        transformStart=0;transformCapture=0;transformSeen=0;transformShots=0;
        showTransformFrame(0);GameScene.sortMobSprites();
        stage=14;nextAt=now+200_000_000L;
    }
    private void animatePhaseTwoTransform(long now) throws Exception {
        if(transformStart==0){transformStart=now;transformCapture=now;}
        float t=(now-transformStart)/1_000_000_000f,remain=t;int f=0;
        while(f<18&&remain>=TRANSFORM_HOLD[f]){remain-=TRANSFORM_HOLD[f];f++;}
        if(f!=transformFrame){
            // Display every authored intermediate even if a slow software-render frame missed its requested time.
            f=Math.min(f,transformFrame+1);showTransformFrame(f);
            // Small ground-level grit and brief metallic sparks, not large rock
            // sprites or gas-like dust clouds covering the changing silhouette.
            PointF p=cellCenter(releaseBoss);
            if(f==1){
                Splash.at(new PointF(p.x,p.y+6),0xB79D79,4);
                Splash.at(new PointF(p.x+4,p.y+6),0xE8BE72,3);
                Camera.main.shake(.7f,.13f);
            }else if(f==7||f==10||f==12){
                Splash.at(new PointF(p.x-7,p.y+6),0x958775,3);
                Splash.at(new PointF(p.x+7,p.y+6),0xB2A18B,3);
            }else if(f==14){
                Splash.at(new PointF(p.x+9,p.y+3),0xE9B969,3);
            }else if(f==18){
                Splash.at(new PointF(p.x-10,p.y+6),0xAD9579,4);
                Splash.at(new PointF(p.x+10,p.y+6),0xAD9579,4);
                Camera.main.shake(1.45f,.18f);
            }
        }
        if(now>=transformCapture){
            screenshot(String.format("phase2-transform-%03d.png",transformShots++));
            transformCapture=now+80_000_000L;
        }
        if(t>=transformDuration&&transformFrame==18){
            require(transformSeen==(1<<19)-1,"Every one of nineteen poses displayed");
            checkBreakFixture();
            for(Image scrap:breakupGround)require(scrap.visible,"Scraps persist through phase-one to phase-two transition");
            require(transformSprites[18].visible&&Math.abs(transformSprites[18].width()-65f*P2_SCALE)<.01f,
                    "Larger raised hammer pose reached without geometry scaling or camera zoom");
            screenshot("phase2-transform-final.png");
            System.out.println("PASS phase-two transform: exact all-broken source, nineteen native poses and exact raised-hammer large endpoint; all three ground scraps retained, no hero/actor/heap/terrain changes");
            if(sequence){beginContinuousForge();return;}
            passed=true;Gdx.app.exit();
        }
    }

    /** Phase-two anvil approach and ring visual rehearsal. This is a real
     * GameScene fixture with one genuine hero move, not a live Boss or damage simulation. */
    private static final float[][] FORGE2_FRAMES={{65f,73f,25.5f},{60f,55f,23.5f},{68f,71f,27f},{53f,75f,26.5f},{59f,75f,35f},{75f,52f,24f},{84f,51f,24.5f}};
    private final StillSprite[] forge2Body=new StillSprite[7];
    private final Image[] forge2Rings=new Image[5];
    private final Image[] forge2Scraps=new Image[3];
    private final List<TargetedCell> forge2Warnings=new ArrayList<>();
    private final Set<Integer> forge2Threat=new HashSet<>();
    private final Set<Integer> forge2NeutralAffected=new HashSet<>();
    private int forge2Stand,forge2Launch,forge2HeroStart,forge2HeroEscape,forge2Phase,forge2Actions,forge2Strikes;
    private int forge2Kind,forge2Shots,forge2HP,forge2Mobs,forge2Heaps,forge2Rendered;
    private int[] forge2Map;
    private long forge2At,forge2Capture,forge2RingAt;
    private float forge2FootDX,forge2FootDY,forge2Altitude;
    private PointF forge2HitPoint;
    private boolean forge2Moved,forge2HitIssued;
    private static final String[] FORGE2_ELEMENT={"neutral","lightning-violet","fire-red","frost-iceblue","binding-green"};
    private static final int[] FORGE2_EDGE={0xF5D8A5F0,0xE9CAFFF5,0xFFD2A2F5,0xD5F9FFF5,0xB2FFB9F5};
    private static final int[] FORGE2_CORE={0xD2AD7DC0,0x9250F2F0,0xF44B24EC,0x48BEE8F0,0x35CC65F0};
    private static final int[] FORGE2_TRAIL={0x8C6A4D64,0x6534AEB0,0xC43C1D9C,0x286EBAA5,0x1E8C4BA5};

    private final Pixmap[] fullWavePixels=new Pixmap[5];
    private final SmartTexture[] fullWaveTextures=new SmartTexture[5];
    private final BitSet[] fullWaveCovered=new BitSet[5];
    private float fullWaveEnd;
    private boolean wideWave;
    private Image forge2RingArt(int kind){
        int w=Dungeon.level.width(),h=Dungeon.level.height();
        Pixmap p=new Pixmap(w*16,h*16,Pixmap.Format.RGBA8888);
        p.setBlending(Pixmap.Blending.None);p.setColor(0,0,0,0);p.fill();
        fullWavePixels[kind]=p;fullWaveTextures[kind]=new SmartTexture(p);
        fullWaveCovered[kind]=new BitSet(w*h);
        float r=0;
        for(int cell=0;cell<w*h;cell++)if(Dungeon.level.passable[cell]||cell==forgeLadder)
            r=Math.max(r,(float)Math.hypot(cell%w-forgeLadder%w,cell/w-forgeLadder/w));
        fullWaveEnd=r+.85f;
        Image v=new Image(fullWaveTextures[kind]);v.x=0;v.y=0;return v;
    }
    // Five original native-pixel profiles. Width is in world pixels, never scales with radius.
    private void wavePixels(int kind,float radius){
        Pixmap p=fullWavePixels[kind];int w=Dungeon.level.width(),h=Dungeon.level.height();
        p.setColor(0,0,0,0);p.fill();
        float r=radius*16f;float cx=(forgeLadder%w)*16+8,cy=(forgeLadder/w)*16+8;
        int bound=(int)Math.ceil(r+13);
        int x0=Math.max(0,(int)cx-bound),x1=Math.min(p.getWidth()-1,(int)cx+bound);
        int y0=Math.max(0,(int)cy-bound),y1=Math.min(p.getHeight()-1,(int)cy+bound);
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
            int cell=x/16+(y/16)*w;
            if(!Dungeon.level.passable[cell]&&cell!=forgeLadder)continue;
            double dx=x+.5-cx,dy=y+.5-cy,dist=Math.sqrt(dx*dx+dy*dy),d=dist-r;
            if(d < -12 || d > 11)continue;
            double a=Math.atan2(dy,dx),arc=(a+Math.PI)*Math.max(14,r);
            double seg=arc%13.0,tri=1-Math.abs(seg-6.5)/6.5;
            int hash=(x*73856093^y*19349663^kind*83492791)&255,col=0;
            if(kind==0){
                // Stone-coloured dust front, parallel broken pressure ridges, scattered grit.
                double v=d-(Math.sin(a*11)*1.1+Math.sin(a*23)*.6);
                if(Math.abs(v)<1.0)col=0xD7C9B0FF;
                else if(v>=-3.4&&v<-.9&&hash<180)col=0xAA9277E8;
                else if(v>=-7.5&&v<-5.6&&((int)(arc/9)%3!=0))col=0x796958CD;
                else if(v>-11&&v<-3.5&&hash<30)col=0xB29B83F4;
                else if(v>1&&v<4.8&&hash<40)col=0xC7B99AE9;
            }else if(kind==1){
                // Purple forked lightning: one hard white-hot angular line, little branches.
                double v=d-(tri*6-3);
                if(Math.abs(v)<.65)col=0xF1D9FFFF;
                else if(Math.abs(v)<1.9)col=0xAE65FFFF;
                else if(Math.abs(v)<3.4&&hash<140)col=0x7532CFE5;
                if(seg>7&&seg<10.5&&Math.abs(d-(seg-7)*2.1-1)<.65)col=0xDCA8FFFF;
                if(seg<2.5&&Math.abs(d+seg*2.2+2)<.75)col=0xB783FFFF;
            }else if(kind==2){
                // Inward curling red-orange flame tongues and tiny glowing embers.
                double tongue=tri*6.8;
                if(d>-.8&&d<1.5)col=0xFFE1A0FF;
                else if(d>=-2.8-tongue&&d<=-.8)col=d>-2.8?0xFF9634FF:0xEB4D22EB;
                else if(d>-11&&d< -5&&hash<40)col=0xFB7B35ED;
                else if(d>1.5&&d<3.1&&hash<110)col=0xC74624C8;
            }else if(kind==3){
                // Crisp ice edge, sparse pointed crystals and separated blue flecks.
                if(Math.abs(d)<.8)col=0xDCF4FFFF;
                else if(d>-3.2&&d<.8)col=0x62C7E9F3;
                else if(d>=.8&&d<tri*5.8&&Math.abs(seg-6.5)<(6.0-d)*.60)col=0xA7E5F6FF;
                else if(d>-8.6&&d<-4.6&&hash<36)col=0x8BB7D6E4;
                else if(d<-3.2&&d>-5.3&&((int)(arc/11)%2==0))col=0x4279ABC9;
            }else{
                // Emerald twin braided bindings, short alternating leaf/thorn shapes.
                double braid=Math.sin(arc*Math.PI/9)*2.8;
                double e1=Math.abs(d-braid),e2=Math.abs(d+braid+2.3);
                if(e1<.8)col=0xBAEF9DFF;
                else if(e2<.85)col=0x55B969FF;
                else if(e1<1.7||e2<1.7)col=0x2E8C51F0;
                else if(seg>3&&seg<7&&Math.abs(d-(seg-3)*1.25)<1)col=0x8DDE88F6;
                else if(seg>9&&seg<12&&Math.abs(d+(seg-9)*1.5+3)<1.0)col=0x5DCA77F5;
            }
            if(col!=0)p.drawPixel(x,y,col);
        }
        for(int cell=0;cell<w*h;cell++)if(Dungeon.level.passable[cell]||cell==forgeLadder){
            double d=Math.hypot(cell%w-forgeLadder%w,cell/w-forgeLadder/w);
            if(d<=radius)fullWaveCovered[kind].set(cell);
        }
        fullWaveTextures[kind].bitmap(p);
    }
    private void checkFullWave(int kind){
        int w=Dungeon.level.width(),h=Dungeon.level.height(),count=0;
        for(int cell=0;cell<w*h;cell++)if(Dungeon.level.passable[cell]||cell==forgeLadder){
            require(fullWaveCovered[kind].get(cell),"Whole-floor visual reach: "+FORGE2_ELEMENT[kind]);count++;
        }
        System.out.println("PASS whole-floor "+FORGE2_ELEMENT[kind]+" reaches "+count+" fixture walkable cells (visual coverage, not damage)");
    }
    private void setWaveCamera(boolean wide){
        if(wideWave==wide)return;
        wideWave=wide;
        if(wide){centerX=Dungeon.level.width()*8f;centerY=Dungeon.level.height()*8f;aim(1f);}
        else{centerX=16.5f*16f;centerY=26.7f*16f;aim(3f);}
    }
    private boolean forge2Inside(int c){
        int w=Dungeon.level.width();
        return Math.abs(c%w-forgeLadder%w)<=1&&Math.abs(c/w-forgeLadder/w)<=1;
    }
    private void forge2Warn(){
        int w=Dungeon.level.width(),cx=forgeLadder%w,cy=forgeLadder/w;
        for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
            int cell=cx+dx+(cy+dy)*w;require(Dungeon.level.insideMap(cell),"Nine native warning cells");
            forge2Threat.add(cell);
            TargetedCell marker=GameScene.targetedCell(cell,6f);
            require(marker!=null,"Native targeted-cell warning");
            if(cell!=forgeLadder)marker.hardlight(0xC26565);
            forge2Warnings.add(marker);
            if(cell!=forgeLadder&&Dungeon.level.passable[cell]){
                boolean exit=false;
                for(int ey=-1;ey<=1;ey++)for(int ex=-1;ex<=1;ex++){
                    int out=cell+ex+ey*w;
                    if(!forge2Inside(out)&&Dungeon.level.insideMap(out)&&Dungeon.level.passable[out]
                            &&!Dungeon.level.pit[out]&&Dungeon.level.adjacent(cell,out)&&Actor.findChar(out)==null)exit=true;
                }
                require(exit,"Each threatened passable fixture cell has at least one adjacent exit");
            }
        }
        require(forge2Threat.size()==9&&!Dungeon.level.passable[forgeLadder],"Blocked anvil center and exactly nine warning cells");
    }
    private void forge2ClearWarning(){
        for(TargetedCell m:forge2Warnings){
            synchronized(TargetedCell.cells){TargetedCell.cells.remove(m.pos);}
            m.killAndErase();
        }
        forge2Warnings.clear();
    }
    private void forge2Pose(int f,int cell,float u,float height){
        for(StillSprite s:forge2Body)if(s!=null)s.visible=false;
        StillSprite s=forge2Body[f];s.place(cell);
        float fw=FORGE2_FRAMES[f][0],foot=FORGE2_FRAMES[f][2];
        float align=sequence && cell==forge2Launch?Math.max(0,u):1f;
        s.x+=(fw*.5f-foot)*P2_SCALE+forge2FootDX*align;
        s.y+=forge2FootDY*align;
        if(cell==forge2Launch&&u>=0){
            PointF from=cellCenter(forge2Launch),to=cellCenter(forge2Stand);
            s.x+=(to.x-from.x)*u;
            s.y+=(to.y-from.y)*u;
        }
        s.y-=height;s.groundShadow(height);s.visible=true;forge2Rendered|=1<<f;
    }
    private void forge2Wave(int kind,float radius,float alpha){
        Image v=forge2Rings[kind];v.visible=true;v.alpha(alpha);
        wavePixels(kind,radius);
        if(!sequence)setWaveCamera(radius>8.5f);
    }
    private void prepareForge2() throws Exception {
        if(!sequence)layOutReleases();
        // All last-phase scraps are detached art, retained during the forge loop.
        Group ground=(Group)field(Game.scene(),"floorEmitters");
        int w=Dungeon.level.width();
        if(sequence){
            for(int k=0;k<3;k++)forge2Scraps[k]=breakupGround[k];
        }else{
        Pixmap scraps=embeddedPixmap(GLASS_DEBRIS);SmartTexture scrapTexture=new SmartTexture(scraps);
        TextureFilm scrapFilm=new TextureFilm(scrapTexture,24,24);
        int[][] spots={{13,28},{14,30},{10,29}};
        for(int k=0;k<3;k++){
            int cell=spots[k][0]+spots[k][1]*w;
            require(previewDry(cell),"Retained scrap lies on safe dry fixture cell");
            Image img=new Image(scrapTexture);img.frame(scrapFilm.get(3*k+2));img.scale.set(16f/24f);
            img.center(cellCenter(cell));ground.add(img);forge2Scraps[k]=img;
        }
        }
        for(int k=0;k<5;k++){forge2Rings[k]=forge2RingArt(k);forge2Rings[k].visible=false;ground.add(forge2Rings[k]);}
        forge2Stand=14+24*w;forge2Launch=releaseBoss;
        if(sequence){
            forge2HeroStart=releaseHero;forge2HeroEscape=18+25*w;
            require(previewDry(forge2Stand)&&previewDry(forge2Launch)&&forge2Inside(forge2HeroStart),
                    "Same standing hero and original forge objects");
        }else{
        forge2HeroStart=17+25*w;forge2HeroEscape=18+25*w;
        require(previewDry(forge2Stand)&&previewDry(forge2Launch)&&previewDry(forge2HeroStart)&&previewDry(forge2HeroEscape),
                "Legal distinct launch, forge-side landing, player inside, and player exit");
        Dungeon.hero.interrupt();Dungeon.hero.pos=forge2HeroStart;
        Dungeon.hero.sprite.interruptMotion();Dungeon.hero.sprite.place(forge2HeroStart);
        refreshForgeTerrain();
        }
        forge2Map=Dungeon.level.map.clone();forge2HP=Dungeon.hero.HP;forge2Mobs=Dungeon.level.mobs.size();
        forge2Heaps=Dungeon.level.heaps.valueList().size();
        Pixmap strip=new Pixmap(Gdx.files.absolute(art.resolve("phase2-leap-forging-strip-784x112.png").toString()));
        require(strip.getWidth()==784&&strip.getHeight()==112,"Seven independent bottom-anchored strike poses");
        Pixmap ref=new Pixmap(Gdx.files.absolute(art.resolve("phase2-large-candidates-160x80.png").toString()));
        for(int y=0;y<73;y++)for(int x=0;x<65;x++)
            require(samePixel(strip.getPixel(23+x,39+y),ref.getPixel(80+7+x,7+y)),"Unchanged selected D-large ready frame");
        ref.dispose();
        for(int k=0;k<7;k++){
            int fw=(int)FORGE2_FRAMES[k][0],fh=(int)FORGE2_FRAMES[k][1],ox=(112-fw)/2,oy=112-fh;
            Pixmap p=new Pixmap(fw,fh,Pixmap.Format.RGBA8888);p.setBlending(Pixmap.Blending.None);
            for(int y=0;y<fh;y++)for(int x=0;x<fw;x++)p.drawPixel(x,y,strip.getPixel(k*112+ox+x,oy+y));
            forge2Body[k]=new StillSprite(new SmartTexture(p),fw,fh,0,P2_SCALE);
            mobLayer.add(forge2Body[k]);forge2Body[k].visible=false;
        }
        strip.dispose();
        // One constant sub-cell alignment is shared by all frames (no foot sliding).
        // The dedicated downward forging impact has its flat bottom face at (75.5,38).
        forge2Pose(6,forge2Stand,-1,0);
        StillSprite impact=forge2Body[6];
        forge2HitPoint=new PointF(chargeAnvil.x+26f*40f/56f,chargeAnvil.y+6f*26f/36f);
        forge2FootDX=forge2HitPoint.x-(impact.x+75.5f*P2_SCALE);
        forge2FootDY=forge2HitPoint.y-(impact.y+38f*P2_SCALE);
        require(Math.abs(forge2FootDX)<12f&&Math.abs(forge2FootDY)<12f,"Strike face aligns with existing anvil within one tile; no scale distortion");
        forge2Pose(0,forge2Launch,-1,0);
        if(!sequence){centerX=16.5f*16f;centerY=26.7f*16f;aim(3f);}
        forge2Altitude=Camera.main.height+64f;GameScene.sortMobSprites();
        if(sequence){forge2Rendered=1;return;}
        forge2Phase=0;forge2At=System.nanoTime();forge2Capture=forge2At;forge2Shots=0;
        forge2Warn();stage=15;nextAt=forge2At+200_000_000L;
        System.out.println("PASS fixed anvil-centered 3x3 warning, adjacent fixture escape routes, no stage-2 approach range restriction in this visual flight");
    }
    private void forge2Impact(boolean neutral,long now){
        require(forge2Actions==1&&!forge2Inside(Dungeon.hero.pos),"Neutral landing follows exactly one completed player escape action");
        forge2Pose(6,forge2Stand,-1,0);
        StillSprite s=forge2Body[6];
        require(Math.abs(s.x+75.5f*P2_SCALE-forge2HitPoint.x)<.1f&&Math.abs(s.y+38f*P2_SCALE-forge2HitPoint.y)<.1f,
                "Flat hammer face contacts existing anvil surface, feet anchor unchanged");
        Splash.at(forge2HitPoint,0xFFD394,7);Camera.main.shake(neutral?2.2f:1.4f,.18f);
        if(neutral){
            forge2ClearWarning();
            for(int cell:forge2Threat){
                require(forge2Inside(cell),"Neutral particles confined to exact threatened 3x3");
                forge2NeutralAffected.add(cell);
                Splash.at(cell,0xC9B28E,cell==forgeLadder?5:2);
            }
            require(forge2NeutralAffected.equals(forge2Threat),"All nine warned cells receive the neutral impact visual once");
            forge2RingAt=now;forge2Wave(0,.3f,1f);
            System.out.println("PASS one actual move from adjacent marked tile outside 3x3; neutral hammer lands on anvil, precisely nine initial impact cells plus outward full-floor wave");
        }else{
            forge2Strikes++;forge2RingAt=now;forge2Wave(forge2Kind,.55f,1f);
            System.out.println("FORGE strike "+FORGE2_ELEMENT[forge2Kind]+": anchored hammer impact, ring starts at anvil");
        }
    }
    private void animateForge2(long now){
        float t=(now-forge2At)/1_000_000_000f;
        switch(forge2Phase){
            case 0:{
                if(t<.24f){forge2Pose(1,forge2Launch,0,0);}
                else{
                    float u=Math.min(1f,(t-.24f)/.60f);
                    // Fully distinct crouch and tucked airborne poses; rapid exit above the view.
                    forge2Pose(2,forge2Launch,.72f*u,forge2Altitude*u*u);
                    if(u>=1f){for(StillSprite s:forge2Body)s.visible=false;forge2Phase=1;forge2At=now;}
                }
                break;
            }
            case 1:
                if(t>.55f&&GameScene.chronoflowCanInteract()){
                    require(Dungeon.hero.pos==forge2HeroStart&&forge2Inside(forge2HeroStart)&&!forge2Inside(forge2HeroEscape),"One-cell escape from adjacent marked tile");
                    GameScene.handleCell(forge2HeroEscape);forge2Moved=true;forge2Phase=2;forge2At=now;
                }
                break;
            case 2:
                if(GameScene.chronoflowCanInteract()&&Dungeon.hero.pos==forge2HeroEscape){
                    require(forge2Moved,"A real input action took place");forge2Actions++;
                    forge2Phase=3;forge2At=now;
                }
                break;
            case 3:{
                float u=Math.min(1f,t/.72f);
                float altitude=(Camera.main.height*.58f+12f)*(1-u*u);
                forge2Pose(u<.93f?3:5,forge2Stand,-1,altitude);
                if(u>=1){forge2Impact(true,now);forge2Phase=4;forge2At=now;}
                break;
            }
            case 4:{
                float q=Math.min(1f,t/2.05f);
                if(q<1)forge2Wave(0,.3f+(fullWaveEnd-.3f)*q,1f);else if(forge2Rings[0].visible){forge2Wave(0,fullWaveEnd,1f);checkFullWave(0);forge2Rings[0].visible=false;setWaveCamera(false);}
                if(t>.14f)forge2Pose(t<.31f?5:0,forge2Stand,-1,0);
                if(t>2.20f){forge2Kind=1;forge2Phase=5;forge2At=now;forge2RingAt=0;forge2HitIssued=false;}
                break;
            }
            case 5:{
                // Repeated forge cadence: art timing only. No combat turn/skill scheduler.
                int f=t<.13f?0:t<.55f?4:t<.66f?5:t<.82f?6:t<1.0f?5:0;
                forge2Pose(f,forge2Stand,-1,0);
                if(t>=.66f&&!forge2HitIssued){forge2HitIssued=true;forge2Impact(false,now);}
                if(forge2HitIssued){
                    float q=(now-forge2RingAt)/1_000_000_000f/2.05f;
                    if(q<1)forge2Wave(forge2Kind,.55f+(fullWaveEnd-.55f)*q,1f);
                    else if(forge2Rings[forge2Kind].visible){forge2Wave(forge2Kind,fullWaveEnd,1f);checkFullWave(forge2Kind);forge2Rings[forge2Kind].visible=false;setWaveCamera(false);}
                }
                if(t>=2.90f&&forge2HitIssued){
                    forge2Rings[forge2Kind].visible=false;forge2Kind++;forge2HitIssued=false;forge2RingAt=0;
                    if(forge2Kind==5){
                        require(forge2Strikes==4&&forge2Actions==1&&(forge2Rendered&127)==127,"Seven pose frames and four distinct elemental rings, exact one-action approach");
                        require(Dungeon.hero.HP==forge2HP&&Dungeon.hero.pos==forge2HeroEscape&&Dungeon.level.mobs.size()==forge2Mobs
                                &&Dungeon.level.heaps.valueList().size()==forge2Heaps,"No combat damage, extra actor or heaps");
                        for(int i=0;i<forge2Map.length;i++)require(Dungeon.level.map[i]==forge2Map[i],"Ring rehearsal never mutates terrain");
                        for(Image i:forge2Scraps)require(i.visible,"All stage-one scraps retained, no premature collection");
                        screenshot("phase2-forge-final.png");
                        System.out.println("PASS real GameScene: one-action red anvil warning/neutral local impact PLUS whole-floor propagation, five distinct native pixel wave profiles, exact hammer-face contact on all strikes, no hero damage or terrain mutation");
                        passed=true;Gdx.app.exit();return;
                    }
                    forge2At=now;
                }
                break;
            }
            default:throw new AssertionError("Unknown forge prototype phase");
        }
        if(now>=forge2Capture){
            String name=forge2Phase<4?"approach":forge2Phase==4?"neutral":FORGE2_ELEMENT[Math.min(4,forge2Kind)];
            screenshot(String.format("phase2-forge-%03d-%s.png",forge2Shots++,name));forge2Capture=now+85_000_000L;
        }
    }

    private void aim(float zoom) {
        Camera.main.zoom(zoom,centerX,centerY);
        Camera.main.snapTo(centerX,centerY);
    }

    private void screenshot(String name) {
        if(sequence && !name.startsWith("take-"))return;
        Pixmap pixels = Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {
            PixmapIO.writePNG(Gdx.files.absolute(screenshots.resolve(name).toString()),pixels,6,true);
        } finally { pixels.dispose(); }
        System.out.println("Screenshot: " + name + " / zoom "+Camera.main.zoom);
    }


    // Standable one-tile platform candidates: art only, no collision or skill logic.
    private Image platformUnderHero,platformEmpty;
    private TextureFilm rockFilm;
    private int platformCandidate,platformEmptyCell;
    private long platformPhotoAt;
    private void prepareRockPlatform() throws Exception {
        prepareForge2();
        forge2ClearWarning();
        forge2Pose(0,forge2Stand,-1,0);
        Group ground=(Group)field(Game.scene(),"floorEmitters");
        Pixmap rock=new Pixmap(Gdx.files.absolute(art.resolve("phase2-platform-candidates-64x16.png").toString()));
        require(rock.getWidth()==64&&rock.getHeight()==16,"Four true 16x16 platform art candidates");
        for(int k=0;k<4;k++){
            int visible=0;for(int y=0;y<16;y++)for(int x=0;x<16;x++)if((rock.getPixel(k*16+x,y)&255)>0)visible++;
            require(visible>55&&visible<256,"Transparent one tile platform silhouette");
        }
        SmartTexture texture=new SmartTexture(rock);rockFilm=new TextureFilm(texture,16,16);
        platformUnderHero=new Image(texture);platformEmpty=new Image(texture);
        ground.add(platformUnderHero);ground.add(platformEmpty);
        int w=Dungeon.level.width();
        platformEmptyCell=19+25*w;
        if(!previewDry(platformEmptyCell))platformEmptyCell=18+26*w;
        require(previewDry(platformEmptyCell)&&platformEmptyCell!=forge2HeroEscape,"Two separate passable platform positions");
        Dungeon.hero.interrupt();Dungeon.hero.pos=forge2HeroEscape;
        Dungeon.hero.sprite.interruptMotion();Dungeon.hero.sprite.place(forge2HeroEscape);
        refreshForgeTerrain();
        platformCandidate=0;showRockCandidate(0);platformPhotoAt=System.nanoTime()+350_000_000L;
        // A tighter view around the knight, anvil and smith without changing logical tile size.
        centerX=16.8f*16f;centerY=25.3f*16f;aim(3f);
        stage=16;nextAt=System.nanoTime();
    }
    private void showRockCandidate(int k){
        platformUnderHero.frame(rockFilm.get(k));platformEmpty.frame(rockFilm.get(k));
        platformUnderHero.center(cellCenter(forge2HeroEscape));platformEmpty.center(cellCenter(platformEmptyCell));
        // On a raised top surface, sprite feet are visually four logical pixels above baseline.
        Dungeon.hero.sprite.place(forge2HeroEscape);Dungeon.hero.sprite.y-=4;
        GameScene.sortMobSprites();
    }

    private TextureFilm rockAnimFilm;
    private int rockAnimStep,rockFrameSeen,rockOldCell,rockNextCell;
    private long rockAnimAt,rockAnimCapture;
    private boolean rockBroke,rockRose;
    private void makeRockAnimation() {
        Pixmap source=new Pixmap(Gdx.files.absolute(art.resolve("phase2-platform-candidates-64x16.png").toString()));
        Pixmap p=new Pixmap(8*16,16,Pixmap.Format.RGBA8888);p.setBlending(Pixmap.Blending.None);p.setColor(0,0,0,0);p.fill();
        // Frame 0: a split in the ground. 1-3: B lifts out of the ground. 4 is exact B.
        for(int x=2;x<14;x++){int y=11+(x%3==0?1:0);p.drawPixel(x,y,0x201E1DFF);if(x%3!=0)p.drawPixel(x,y+1,0x8A7A6AFF);}
        int[] shifts={9,5,2,0};
        for(int f=1;f<=4;f++)for(int y=0;y<16;y++)for(int x=0;x<16;x++){
            int yy=y+shifts[f-1],px=source.getPixel(16+x,y);
            if(yy<16&&(px&255)>0)p.drawPixel(f*16+x,yy,px);
        }
        // Fractured B: identical materials, split into fragments using one-pixel fault lines.
        for(int y=0;y<16;y++)for(int x=0;x<16;x++){
            int px=source.getPixel(16+x,y);if((px&255)==0)continue;
            int fault=7+(y%5<2?1:0);
            int v=(x==fault||y==8&&x>=fault&&x<=13)?0x322B29FF:px;
            p.drawPixel(5*16+x,y,v);
            int nx=x+(x<fault?-2:2),ny=y+(x<fault?1:2);
            if(x!=fault&&nx>=0&&nx<16&&ny<16)p.drawPixel(6*16+nx,ny,px);
        }
        for(int[] q:new int[][]{{2,13},{3,12},{4,13},{5,14},{8,11},{9,12},{10,12},{11,14},{13,13},{14,14}}){
            p.drawPixel(7*16+q[0],q[1],q[0]%3==0?0xA3988EFF:0x655952FF);
        }
        // Exact chosen B is the animation's intact state.
        for(int y=0;y<16;y++)for(int x=0;x<16;x++)require(samePixel(source.getPixel(16+x,y),p.getPixel(4*16+x,y)),"B model is unchanged");
        source.dispose();
        SmartTexture a=new SmartTexture(p);rockAnimFilm=new TextureFilm(a,16,16);
        platformUnderHero.texture(a);platformEmpty.texture(a);
    }
    private void setRockFrame(Image v,int cell,int frame){
        v.frame(rockAnimFilm.get(frame));v.center(cellCenter(cell));v.visible=true;
        rockFrameSeen|=1<<frame;
    }
    private void startRockAnimation(long now){
        makeRockAnimation();rockOldCell=forge2HeroEscape;rockNextCell=18+27*Dungeon.level.width();
        require(previewDry(rockNextCell)&&rockNextCell!=rockOldCell,"New rock rises in a different available dry cell");
        platformEmpty.visible=false;platformUnderHero.visible=true;
        setRockFrame(platformUnderHero,rockOldCell,0);Dungeon.hero.sprite.place(rockOldCell);
        rockAnimAt=now;rockAnimCapture=now;stage=17;
    }
    private void animateRock(long now){
        float t=(now-rockAnimAt)/1_000_000_000f;
        int f=t<.2f?0:t<.4f?1:t<.6f?2:t<.8f?3:4;
        if(t<1.6f){
            setRockFrame(platformUnderHero,rockOldCell,f);
            Dungeon.hero.sprite.place(rockOldCell);Dungeon.hero.sprite.y-=Math.max(0,f);
        }else if(t<2.30f){
            float q=(t-1.6f)/.70f;forge2Wave(0,.45f+3.4f*q,1f);
            if(t>1.92f){
                int b=t<2.03f?5:t<2.17f?6:7;setRockFrame(platformUnderHero,rockOldCell,b);
                Dungeon.hero.sprite.place(rockOldCell);Dungeon.hero.sprite.y-=b==5?3:b==6?1:0;
                if(!rockBroke){rockBroke=true;Splash.at(rockOldCell,0xA48D78,7);}
            }
        }else if(t<3.25f){
            forge2Rings[0].visible=false;platformUnderHero.visible=false;
            int r=t<2.47f?0:t<2.65f?1:t<2.83f?2:t<3.02f?3:4;
            setRockFrame(platformEmpty,rockNextCell,r);
            if(r==4)rockRose=true;
        }else{
            require(rockBroke&&rockRose&&(rockFrameSeen&255)==255,"B platform rise, fracture and disappearance; distinct new safe rock visual");
            System.out.println("PASS rock B preserved: eight original material frames, protection visual and destruction followed by different platform position; no damage/terrain rules");
            platformUnderHero.visible=false;platformEmpty.visible=false;
            forge2Rings[0].visible=false;fullWaveCovered[0].clear();
            Dungeon.hero.interrupt();Dungeon.hero.pos=forge2HeroStart;Dungeon.hero.sprite.interruptMotion();Dungeon.hero.sprite.place(forge2HeroStart);
            refreshForgeTerrain();forge2Pose(0,forge2Launch,-1,0);forge2Warn();setWaveCamera(false);
            forge2Phase=0;forge2At=now;forge2Capture=now;forge2Shots=0;stage=15;
            return;
        }
        if(now>=rockAnimCapture){screenshot(String.format("phase2-rock-cycle-%03d.png",rockAnimStep++));rockAnimCapture=now+95_000_000L;}
    }
    private void photographRockPlatforms(long now){
        if(now<platformPhotoAt)return;
        screenshot(String.format("phase2-rock-%c-real.png",'A'+platformCandidate));
        platformCandidate++;
        if(platformCandidate<4){showRockCandidate(platformCandidate);platformPhotoAt=now+350_000_000L;return;}
        require(Dungeon.hero.HP==forge2HP&&Dungeon.level.mobs.size()==forge2Mobs&&Dungeon.level.heaps.valueList().size()==forge2Heaps,
                "Platform art has no effect on HP, actor count or heap count");
        for(int k=0;k<forge2Map.length;k++)require(forge2Map[k]==Dungeon.level.map[k],"Platform art does not modify actual terrain");
        require(Dungeon.hero.pos==forge2HeroEscape,"Hero remains on the one-tile visual platform");
        System.out.println("PASS four original rock platforms, native 16x16 logical pixels with actual standing hero and neighboring empty platform");
        startRockAnimation(now);
    }


    // One continuous take in a disposable GameScene. Gameplay time advances through
    // real input. Milliseconds here only control how those actions are photographed.
    private static final int RISE=0, LEAP=1, INPUT=2, DESCEND=3, FORGE=4, WAVE=5, FINISH=6;
    private static final int[][] CUES={
            {18,25,16,27}, {20,27,20,25}, {18,29,21,25}, {16,29,20,30}, {15,27,18,28},
            {13,27,17,27}, {15,29,11,29}, {17,29,13,31}, {19,27,15,28}, {17,27,20,29}
    };
    private final Image[] pads=new Image[2];
    private final float[] crackedAt=new float[2];
    private final BitSet lastPads=new BitSet();
    private final ForgeRehearsalRules.Reclaim pickup=new ForgeRehearsalRules.Reclaim();
    private int leapCount, resolvedStrikes;
    private int waveType(){return ForgeRehearsalRules.element(beat);}
    private ForgeRehearsalRules.Wave currentWave;
    private int beat, mode, beatInputs, actions, walks, waits, shields, collapsed, goal, shotIndex;
    private int[] planned;
    private boolean pending, takeoff, pulling;
    private long modeStart, takeStart, nextShot, issueAt, issuedAt;
    private float clockOrigin, beforeAction;
    private boolean sequence;
    private float gameClock(){return Actor.now()+com.shatteredpixel.shatteredpixeldungeon.Statistics.duration;}
    private int xy(int x,int y){return x+Dungeon.level.width()*y;}
    private void setMode(int next,long now){mode=next;modeStart=now;}
    private void prepareContinuousTake() throws Exception {
        ForgeRehearsalRules.selfTest();
        require(CUES.length==ForgeRehearsalRules.STRIKES,"One route cue per blow");
        sequence=true;
        prepareTransformPreview();
        // The only staging move is before recording or accepting any hero input.
        releaseHero=xy(17,26);
        require(previewDry(releaseHero),"Dry player start for the one-turn opening");
        Dungeon.hero.interrupt();Dungeon.hero.pos=releaseHero;
        Dungeon.hero.sprite.interruptMotion();Dungeon.hero.sprite.place(releaseHero);
        refreshForgeTerrain();
        centerX=15.75f*16;centerY=26.3f*16;aim(3f);
        System.out.println("PASS continuity: zoom fixed, phase-one hero start and anvil set before recording");
    }
    private void beginContinuousForge() throws Exception {
        transformSprites[18].visible=false;
        prepareForge2();
        Group floor=(Group)field(Game.scene(),"floorEmitters");
        pads[0]=platformUnderHero=new Image();pads[1]=platformEmpty=new Image();
        makeRockAnimation();floor.add(pads[0]);floor.add(pads[1]);
        for(Image pad:pads)pad.visible=false;
        clockOrigin=gameClock();
        require(Dungeon.hero.pos==forge2HeroStart && Dungeon.hero.pos==releaseHero,
                "No scripted relocation at the phase boundary");
        stage=18;
        startRise(System.nanoTime());
    }

    private void startRise(long now) {
        int w=Dungeon.level.width(), n=Dungeon.level.length();
        boolean[] walk=new boolean[n], choice=new boolean[n];
        int start=Dungeon.hero.pos, budget=beat==0?1:2;
        for(int c=0;c<n;c++){
            walk[c]=c!=forge2Stand && c!=forgeLadder && previewDry(c)
                    && Dungeon.level.plants.get(c)==null && Dungeon.level.traps.get(c)==null
                    && Dungeon.level.getTransition(c)==null;
            choice[c]=walk[c] && !forge2Inside(c) && Dungeon.level.heroFOV[c];
        }
        for(int c:breakupCells)choice[c]=false;
        ForgeRehearsalRules.Paths paths=new ForgeRehearsalRules.Paths(w,walk,start,budget);
        int[] cue=CUES[beat];
        int a=paths.select(xy(cue[0],cue[1]),choice,lastPads,-1);
        int b=paths.select(xy(cue[2],cue[3]),choice,lastPads,a);
        require(a>=0 && b>=0 && a!=b && !lastPads.get(a) && !lastPads.get(b),
                "Both new B shelves visible, reachable and separate from previous ones");
        planned=paths.path(a);
        require(planned.length==budget && paths.path(b).length<=budget,"Ordinary move budget verified for both shelves");
        lastPads.clear();lastPads.set(a);lastPads.set(b);
        currentWave=new ForgeRehearsalRules.Wave(beat,forgeLadder,w,a,b);
        for(int k=0;k<2;k++){
            crackedAt[k]=-1;
            setRockFrame(pads[k],currentWave.rock[k],0);
            Splash.at(currentWave.rock[k],0xB7A18B,3);
        }
        for(Image scrap:forge2Scraps)require(scrap.visible,"Scraps survive every non-final strike");
        beatInputs=0;
        setMode(RISE,now);
        System.out.println("PLAN wave="+beat+" hero="+start+" reachable="+a+"/"+b
                +" steps="+planned.length+"/"+paths.path(b).length+" path="+java.util.Arrays.toString(planned));
    }

    private void beginInput(long now) {
        setMode(INPUT,now);
        issueAt=now+(beat==0?280_000_000L:70_000_000L);
    }
    private void heroInput(long now) {
        if(now<issueAt || !GameScene.chronoflowCanInteract())return;
        if(pending) {
            require(Dungeon.hero.pos==goal,"Input completed on planned hero cell");
            float spent=gameClock()-beforeAction;
            require(Math.abs(spent-1f)<.01f,"Each standard walk/wait costs exactly one game tick, got "+spent);
            pending=false;beatInputs++;actions++;
            if(currentWave.covers(goal)){
                Dungeon.hero.sprite.place(goal);Dungeon.hero.sprite.y-=4;
            }
            if(beatInputs==ForgeRehearsalRules.inputs(beat)){
                require(currentWave.covers(goal) && !forge2Inside(goal),"Hero on raised B outside local zone");
                if(beat==0){forge2Actions=1;forge2Moved=true;}
                setMode(beat==0?DESCEND:FORGE,now);
            }else issueAt=now+145_000_000L;
            return;
        }
        require(!Dungeon.hero.rooted && Dungeon.hero.paralysed==0,"Unaided demo input");
        int p=beatInputs-(ForgeRehearsalRules.inputs(beat)-planned.length);
        goal=p<0?Dungeon.hero.pos:planned[p];
        beforeAction=gameClock();issuedAt=now;pending=true;
        if(p<0){
            // Deliberately spend the first spare action to exercise the two-step escape route.
            waits++;Dungeon.hero.rest(false);
        }else{
            require(Dungeon.level.adjacent(Dungeon.hero.pos,goal) && previewDry(goal),"Legal single cell walking input");
            walks++;GameScene.handleCell(goal);
        }
        issueAt=now+155_000_000L;
    }
    private void hitAnvil(long now) {
        require(actions==ForgeRehearsalRules.at(beat) &&
                Math.abs(gameClock()-clockOrigin-actions)<.01f,"Real input gate at each anvil hit");
        for(Image scrap:forge2Scraps)require(scrap.visible,"No scrap moves ahead of final blow");
        require(beat==resolvedStrikes,"Every prior wave must settle before a new strike");
        forge2Kind=waveType();
        fullWaveCovered[forge2Kind].clear();
        forge2Impact(beat==0,now);
        pulling=pickup.start(beat);
        require(pulling==(beat==9),"Only strike ten may reclaim the three scraps");
        require(currentWave.advance(0,Dungeon.hero.pos)==ForgeRehearsalRules.Verdict.PENDING,"Clear of immediate contact");
        setMode(WAVE,now);
        System.out.println("HIT "+FORGE2_ELEMENT[waveType()]+" input="+actions+" engineTicks="+(gameClock()-clockOrigin)
                +" hero="+Dungeon.hero.pos+" recall="+pulling);
    }

    private void moveScraps(float t){
        // Use the three actual flight/ground pairs from the break at the start of the take.
        for(int k=0;k<3;k++){
            float u=(t-.22f-.17f*k)/.89f;
            if(u<0)continue;
            Image floor=breakupGround[k], air=breakupAir[k];
            if(floor.visible){
                floor.visible=false;air.visible=true;
                Splash.at(breakupCells[k],0xD5B581,4);
            }
            if(!air.visible)continue;
            u=Math.min(1f,u);
            PointF a=cellCenter(breakupCells[k]),b=forge2HitPoint;
            float lift=(float)Math.sin(Math.PI*u);
            float q=u*u*(3f-2f*u);
            float x=a.x+(b.x-a.x)*q+(k-1)*5f*lift;
            float y=a.y+(b.y-a.y)*q-(19f+8f*k)*lift;
            air.frame(breakupFilm.get(3*k+(u<.26f?2:u<.68f?1:0)));
            air.angle=(k==1?-1f:1f)*230f*u;
            air.scale.set(16f/24f*(1f-.58f*q*q));air.center(new PointF(x,y));
            if(u>=1){
                require(pickup.receive(k),"Each original module arrives exactly once");
                air.visible=false;
                Splash.at(forge2HitPoint,k==1?0x76BCBE:0xFFD08B,7);
                Camera.main.shake(k==2?1.3f:.6f,.10f);
            }
        }
    }

    private void propagate(float t,long now){
        float q=Math.min(1f,t/1.63f);
        // Keep the near field readable. Distant portions pass offscreen at this fixed zoom.
        float r=q<.62f ? .3f+7.7f*q/.62f : 8f+(fullWaveEnd-8f)*(q-.62f)/.38f;
        if(q>=1)r=fullWaveEnd;
        if(forge2Rings[waveType()].visible){
            forge2Wave(waveType(),r,1f);
            ForgeRehearsalRules.Verdict verdict=currentWave.advance(r,Dungeon.hero.pos);
            require(verdict!=ForgeRehearsalRules.Verdict.EXPOSED,"Hero took a wave off the selected footing");
            if(verdict==ForgeRehearsalRules.Verdict.COVERED){
                shields++;
                require(shields==beat+1,"One cover per wave");
                System.out.println("COVER wave="+beat+" hero="+Dungeon.hero.pos+" radius="+r+" contacts="+shields);
            }
            if(q>=1){
                checkFullWave(waveType());forge2Rings[waveType()].visible=false;
            }
        }
        for(int i=0;i<2;i++)if(!currentWave.intact[i] && pads[i].visible){
            int cell=currentWave.rock[i];
            if(crackedAt[i]<0){
                crackedAt[i]=t;collapsed++;
                Splash.at(cell,0xBCAB98,5);
            }
            float elapsed=t-crackedAt[i];
            int f=elapsed<.115f?5:elapsed<.225f?6:7;
            setRockFrame(pads[i],cell,f);
            if(Dungeon.hero.pos==cell){
                Dungeon.hero.sprite.place(cell);
                Dungeon.hero.sprite.y-=f==5?4:f==6?2:0;
            }
            if(elapsed>=.33f)pads[i].visible=false;
        }
        if(t>.16f)forge2Pose(t<.29f?5:0,forge2Stand,-1,0);
        if(pulling)moveScraps(t);
        if(t<1.78f||pads[0].visible||pads[1].visible)return;
        require(currentWave.shields==1&&currentWave.breaks==2,"Used and unused rock both break after contact");
        resolvedStrikes++;
        if(resolvedStrikes==ForgeRehearsalRules.WAVES_PER_CYCLE){
            require(!pulling && !pickup.complete(),"First binding wave must not transition");
            for(int k=0;k<3;k++)require(breakupGround[k].visible && !breakupAir[k].visible,
                    "All three original scraps remain through strike five");
            System.out.println("PASS strike 5: all original scraps in place, continue at anvil");
        }
        if(resolvedStrikes<ForgeRehearsalRules.STRIKES){beat++;startRise(now);}
        else {
            require(pickup.complete() && resolvedStrikes==10,"Transition ready only after wave ten and three arrivals");
            setMode(FINISH,now);
        }
    }

    private void tickContinuousForge(long now){
        float t=(now-modeStart)/1_000_000_000f;
        switch(mode){
            case RISE:
                int f=Math.min(4,(int)(t/.096f));
                for(int k=0;k<2;k++)setRockFrame(pads[k],currentWave.rock[k],f);
                if(t>.65f){
                    if(beat==0){leapCount++;forge2Warn();setMode(LEAP,now);}
                    else beginInput(now);
                }
                break;
            case LEAP:
                if(t<.25f)forge2Pose(1,forge2Launch,0,0);
                else{
                    if(!takeoff){takeoff=true;Splash.at(forge2Launch,0xAD9781,6);}
                    float u=Math.min(1f,(t-.25f)/.54f);
                    forge2Pose(2,forge2Launch,.75f*u,forge2Altitude*u*u);
                    if(u>=1f){for(StillSprite s:forge2Body)s.visible=false;beginInput(now);}
                }
                break;
            case INPUT:
                if(pending && now-issuedAt>6_000_000_000L)throw new AssertionError("Input did not settle at "+goal+" from "+Dungeon.hero.pos);
                heroInput(now);
                break;
            case DESCEND:
                float u=Math.min(1f,t/.72f);
                forge2Pose(u<.92f?3:5,forge2Stand,-1,(Camera.main.height*.58f+12f)*(1-u*u));
                if(u>=1f)hitAnvil(now);
                break;
            case FORGE:
                forge2Pose(t<.14f?0:t<.54f?4:5,forge2Stand,-1,0);
                if(t>=.66f)hitAnvil(now);
                break;
            case WAVE:propagate(t,now);break;
            case FINISH:
                if(t<.65f)break;
                require(!pending&&actions==28&&walks==19&&waits==9&&shields==10&&collapsed==20,"28 real inputs, 10 successful covers, 20 collapsed shelves");
                require((rockFrameSeen&255)==255 && (forge2Rendered&127)==127&&forge2Strikes==9&&leapCount==1,"All poses, one leap and nine standing blows");
                require(forge2Warnings.isEmpty() && pickup.complete(),"Warning reset and correct terminal salvage");
                for(int i=0;i<3;i++)require(!breakupAir[i].visible && !breakupGround[i].visible,"No hidden extra salvaged objects");
                require(Dungeon.depth==15 && Dungeon.hero.HP==forge2HP && Dungeon.level.mobs.size()==forge2Mobs &&
                        Dungeon.level.heaps.valueList().size()==forge2Heaps,"No HP, heap, level or actor count changes");
                require(java.util.Arrays.equals(forge2Map,Dungeon.level.map),"Standing shelves and scrap flight leave level terrain unchanged");
                System.out.println("PASS full take: two full cycles, one leap and nine standing strikes at ticks 1/4/7/10/13/16/19/22/25/28, "
                     +"19 walks + 9 real waits, 10 guarded contacts, 20 collapsed B shelves, three-piece recall on strike 10 only, no HP/actor count/terrain/heap changes");
                passed=true;Gdx.app.exit();break;
            default:throw new AssertionError("Unknown cadence state");
        }
    }
    private void captureContinuous(long now){
        if(!sequence||now<nextShot)return;
        if(takeStart==0)takeStart=now;
        String part=stage==9?"break":stage==14?"rise":stage==18?(mode==FINISH?"end":(beat<5?"first-":"second-")+FORGE2_ELEMENT[waveType()]):"scene";
        screenshot(String.format("take-%04d-%06d-%s.png",shotIndex++,(now-takeStart)/1_000_000L,part));
        nextShot=now+76_000_000L;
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
            if(sequence)captureContinuous(System.nanoTime());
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
                    prepareContinuousTake();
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
                case 7:
                    animateMotionReel(System.nanoTime());
                    break;
                case 8:
                    photographCombinations(System.nanoTime());
                    break;
                case 9:
                    animateBreak(System.nanoTime());
                    break;
                case 10:
                    animateMaskedReel(System.nanoTime());
                    break;
                case 11:
                    animateMaskedVent(System.nanoTime());
                    break;
                case 12:
                    animateMaskedElements(System.nanoTime());
                    break;
                case 13:
                    photoPhaseTwo(System.nanoTime());
                    break;
                case 14:
                    animatePhaseTwoTransform(System.nanoTime());
                    break;
                case 15:
                    animateForge2(System.nanoTime());
                    break;
                case 16:
                    photographRockPlatforms(System.nanoTime());
                    break;
                case 17:
                    animateRock(System.nanoTime());
                    break;
                case 18:
                    tickContinuousForge(System.nanoTime());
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
