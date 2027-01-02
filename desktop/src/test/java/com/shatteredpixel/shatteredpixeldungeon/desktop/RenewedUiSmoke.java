package com.shatteredpixel.shatteredpixeldungeon.desktop;

import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3FileHandle;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Preferences;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.shatteredpixel.shatteredpixeldungeon.Badges;
import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.Rankings;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.effects.Fireball;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Dagger;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.levels.SewerBossLevel;
import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.HeroSelectScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.TitleScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.StartScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.CheckBox;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenewedTitleBanner;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.shatteredpixel.shatteredpixeldungeon.ui.StyledButton;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndChallenges;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndGame;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedTestCenter;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedTestTools;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndUseItem;
import com.shatteredpixel.shatteredpixeldungeon.ui.InventorySlot;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.RenewedTestBackpack;
import com.watabou.gltextures.TextureCache;
import com.watabou.input.KeyEvent;
import com.watabou.input.PointerEvent;
import com.watabou.noosa.Image;
import com.watabou.noosa.Camera;
import com.watabou.noosa.Game;
import com.watabou.noosa.Gizmo;
import com.watabou.noosa.Group;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.DeviceCompat;
import com.watabou.utils.FileUtils;
import com.watabou.utils.Point;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Real window, real input, disposable preferences and saves; no existing player data. */
public final class RenewedUiSmoke extends ShatteredPixelDungeon {
    private static volatile Throwable failure;
    private static boolean passed;
    private int stage;
    private boolean portraitRequested;
    private int checks;
    private long nextAt;
    private final long deadline = System.nanoTime() + 90_000_000_000L;
    private final Path screenshots;
    private double beforeGold;
    private int gold, rankCount, previousUses;
    private boolean previouslySeen, victoryBefore;
    private Hero savedHero;

    private RenewedUiSmoke(Path screenshots) {
        super(new DesktopPlatformSupport());
        this.screenshots = screenshots;
    }

    private void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message + " (stage " + stage + ")");
        checks++;
        System.out.println("PASS renewed UI: " + message);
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
        nextAt = System.nanoTime() + 900_000_000L;
    }

    @Override protected void logException(Throwable tr) {
        super.logException(tr);
        failure = tr;
    }

    @SuppressWarnings("unchecked")
    private static List<Gizmo> children(Group group) throws ReflectiveOperationException {
        Field f = Group.class.getDeclaredField("members");
        f.setAccessible(true);
        return new ArrayList<>((List<Gizmo>) f.get(group));
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Class<?> cls = target.getClass();
        while (cls != null) {
            try {
                Field f = cls.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException e) {
                cls = cls.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private <T> T find(Group group, Class<T> type) throws ReflectiveOperationException {
        for (Gizmo g : children(group)) if (type.isInstance(g)) return type.cast(g);
        throw new AssertionError("Missing actual UI: " + type.getSimpleName() + " at stage " + stage);
    }

    private StyledButton button(Group group, String label) throws ReflectiveOperationException {
        for (Gizmo g : children(group))
            if (g instanceof StyledButton && g.visible && ((StyledButton)g).text().equals(label))
                return (StyledButton) g;
        throw new AssertionError("Missing visible button: " + label + " at " + stage);
    }

    private void click(Component button) {
        Point center = button.camera().cameraToScreen((button.left()+button.right())/2,
                (button.top()+button.bottom())/2);
        PointerEvent.addPointerEvent(new PointerEvent(center.x,center.y,9003,PointerEvent.Type.DOWN,PointerEvent.LEFT));
        PointerEvent.addPointerEvent(new PointerEvent(center.x,center.y,9003,PointerEvent.Type.UP,PointerEvent.LEFT));
        PointerEvent.processPointerEvents();
    }

    private void back() {
        KeyEvent.addKeyEvent(new KeyEvent(Input.Keys.ESCAPE,true));
        KeyEvent.addKeyEvent(new KeyEvent(Input.Keys.ESCAPE,false));
        Game.inputHandler.processAllEvents();
    }

    private void screenshot(String name) {
        Pixmap px = Pixmap.createFromFrameBuffer(0,0,Gdx.graphics.getBackBufferWidth(),Gdx.graphics.getBackBufferHeight());
        try {
            PixmapIO.writePNG(Gdx.files.absolute(screenshots.resolve(name).toString()),px,6,true);
        } finally { px.dispose(); }
    }

    private void advanceTo(int target) {
        stage=target;
        nextAt=System.nanoTime()+300_000_000L;
    }

    private String t(String zh, String en) { return RenewedTestMode.local(zh,en); }

    private void inspectTitle(boolean landscape) throws Exception {
        check(PixelScene.landscape()==landscape,"actual "+(landscape?"landscape":"portrait")+" title layout");
        RenewedTitleBanner banner=find(Game.scene(),RenewedTitleBanner.class);
        List<Fireball> flames=new ArrayList<>();
        List<StyledButton> buttons=new ArrayList<>();
        Image logo=null;
        for (Gizmo g:children(banner)) {
            if (g instanceof Fireball) flames.add((Fireball) g);
            if (g instanceof Image && !(g instanceof Fireball)) logo=(Image)g;
        }
        String logoPath=landscape?"interfaces/renewed-title-landscape.png":"interfaces/renewed-title-portrait.png";
        check(logo!=null && logo.texture==TextureCache.get(logoPath)
                && logo.texture.width==(landscape?160:92) && logo.texture.height==(landscape?35:51),
                "approved serif title uses the native pixel-art asset for this orientation");
        check(flames.size()==2 && flames.get(0).texture==flames.get(1).texture
                && !flames.get(0).flipHorizontal && flames.get(1).flipHorizontal,
                "two native mirrored fireball animations share only a recolour texture");
        int frame=landscape?61:47;
        check(flames.get(0).width()==frame && flames.get(0).height()==frame,
                "native fireball frame geometry unchanged");
        Pixmap original=TextureCache.get(landscape?"effects/fireball-tall.png":"effects/fireball-short.png").bitmap;
        Pixmap recoloured=flames.get(0).texture.bitmap;
        check(original!=recoloured && original.getWidth()==recoloured.getWidth()
                && original.getHeight()==recoloured.getHeight(),"atlas size and independent source texture");
        int changed=0; boolean alphaIdentical=true;
        for (int y=0;y<original.getHeight();y++) for (int x=0;x<original.getWidth();x++) {
            int a=original.getPixel(x,y), b=recoloured.getPixel(x,y);
            alphaIdentical &= (a&255)==(b&255);
            if ((a&255)>0 && a!=b) changed++;
        }
        check(alphaIdentical && changed>100,"every original alpha pixel unchanged; visible RGB recoloured");
        for (Gizmo g:children(Game.scene())) if(g instanceof StyledButton && g.visible) buttons.add((StyledButton)g);
        check(buttons.size()==9,"exactly nine visible INDEV main menu buttons");
        check(logo.width() >= Camera.main.width*(landscape?.55f:.62f),"enlarged title occupies screen width");
        float firstRow=Float.MAX_VALUE;
        for (StyledButton b:buttons) firstRow=Math.min(firstRow,b.top());
        check(firstRow-banner.bottom()<Camera.main.height*.15f,"compact title-to-menu gap");
        for (int i=0;i<buttons.size();i++) {
            StyledButton a=buttons.get(i);
            check(a.left()>=0 && a.top()>=0 && a.right()<=Camera.main.width+.01f
                    && a.bottom()<=Camera.main.height+.01f,"menu button inside real viewport");
            for(int j=0;j<i;j++) {
                StyledButton b=buttons.get(j);
                if (a.left()<b.right() && b.left()<a.right() && a.top()<b.bottom() && b.top()<a.bottom())
                    throw new AssertionError("Menu buttons overlap: "+a.text()+" / "+b.text());
            }
        }
        screenshot(landscape?"renewed-02-title-landscape.png":"renewed-01-title-portrait.png");
    }

    @Override public void render() {
        super.render();
        if(failure!=null) throw new AssertionError("Real game exception",failure);
        if(System.nanoTime()>deadline) throw new AssertionError("Renewed UI timed out: "+stage+" scene="+Game.scene()+" size="+Game.width+"x"+Game.height+" interface="+SPDSettings.interfaceSize());
        if(Game.switchingScene() || System.nanoTime()<nextAt) return;
        try {
            if(Game.scene() instanceof InterlevelScene) {
                StyledButton next=(StyledButton)field(Game.scene(),"btnContinue");
                if(next!=null && next.visible && next.isActive() && next.alpha()>=.99f) click(next);
                return;
            }
            if(((stage>=7 && stage<=21) || stage>=26) && (!(Game.scene() instanceof GameScene) || !GameScene.chronoflowCanInteract())) return;
            switch(stage) {
                case 0:
                    if(!(Game.scene() instanceof TitleScene)) return;
                    // The desktop platform reads its clamped preferred size during startup.
                    // Resize after that callback, then wait for the real portrait scene to rebuild.
                    if(!portraitRequested) {
                        portraitRequested=true;
                        SPDSettings.interfaceSize(0);
                        Gdx.graphics.setWindowedMode(480,720);
                        nextAt=System.nanoTime()+700_000_000L;
                        return;
                    }
                    if(Game.width>=Game.height || PixelScene.landscape()) return;
                    inspectTitle(false);
                    Gdx.graphics.setWindowedMode(960,640);
                    advanceTo(1);
                    break;
                case 1:
                    if(!(Game.scene() instanceof TitleScene) || !PixelScene.landscape()) return;
                    inspectTitle(true);
                    check(DeviceCompat.isDebug(),"build is INDEV");
                    SPDSettings.customSeed("TEST-PRESET");
                    click(button(Game.scene(),t("测试中心","Test lab")));
                    advanceTo(2);
                    break;
                case 2: {
                    WndRenewedTestCenter center=find(Game.scene(),WndRenewedTestCenter.class);
                    screenshot("renewed-03-test-center.png");
                    click(button(center,t("新建测试局","New test run")));
                    advanceTo(3);
                    break;
                }
                case 3: {
                    WndRenewedTestCenter heroes=find(Game.scene(),WndRenewedTestCenter.class);
                    screenshot("renewed-03a-test-heroes.png");
                    click(button(heroes,Messages.titleCase(HeroClass.WARRIOR.title())));
                    advanceTo(7);
                    break;
                }
                case 7:
                    check(RenewedTestMode.active() && RenewedTestMode.ready() && Challenges.activeChallenges()==0,
                            "actual new run has opt-in test bit; no extra challenge score");
                    check((SPDSettings.challenges()&Challenges.TEST_MODE)==0,"next run default immediately cleared");
                    check(Dungeon.customSeedText.isEmpty() && SPDSettings.customSeed().equals("TEST-PRESET"),"test run ignores and preserves ordinary seed preferences");
                    SPDSettings.customSeed("");
                    check(RenewedTestMode.testBag(false)!=null && RenewedTestMode.testBag(true)!=null
                            && Dungeon.hero.belongings.getBags().size()==7,"actual starting inventory contains two test bags and all ordinary bags");
                    RenewedTestMode.ensureTestBags(false);
                    check(Dungeon.hero.belongings.getBags().size()==7,"ensuring test bags is idempotent");
                    rankCount=Rankings.INSTANCE.totalNumber;
                    victoryBefore=Badges.isUnlocked(Badges.Badge.VICTORY);
                    previouslySeen=Catalog.isSeen(Dagger.class);
                    previousUses=Catalog.useCount(Dagger.class);
                    gold=Dungeon.gold;
                    beforeGold=Dungeon.ChronoflowWorld.time();
                    back();
                    advanceTo(8);
                    break;
                case 8: {
                    WndGame menu=find(Game.scene(),WndGame.class);
                    screenshot("renewed-04-test-game-menu.png");
                    click(button(menu,t("测试工具","Test tools")));
                    advanceTo(9);
                    break;
                }
                case 9: {
                    WndRenewedTestTools.Dashboard tools=find(Game.scene(),WndRenewedTestTools.Dashboard.class);
                    screenshot("renewed-05-test-tools.png");
                    click(button(tools,t("角色状态","Hero state")));
                    advanceTo(10);
                    break;
                }
                case 10:
                    click(button(find(Game.scene(),WndOptions.class),t("金币 +1000","Gold +1000")));
                    advanceTo(11);
                    break;
                case 11:
                    check(Dungeon.gold==gold+1000 && Math.abs(Dungeon.ChronoflowWorld.time()-beforeGold)<.0001,
                            "actual menu adds gold, consumes no ordinary turn");
                    back();
                    advanceTo(12);
                    break;
                case 12:
                    click(button(find(Game.scene(),WndGame.class),t("测试工具","Test tools")));
                    advanceTo(13);
                    break;
                case 13:
                    click(button(find(Game.scene(),WndRenewedTestTools.Dashboard.class),t("生成物品","Create items")));
                    advanceTo(14);
                    break;
                case 14:
                    click(button(find(Game.scene(),WndOptions.class),t("近战武器","Melee")));
                    advanceTo(15);
                    break;
                case 15:
                    click(button(find(Game.scene(),WndOptions.class),new Dagger().trueName()));
                    advanceTo(16);
                    break;
                case 16:
                    screenshot("renewed-06-item-level.png");
                    click(button(find(Game.scene(),WndOptions.class),"+3"));
                    advanceTo(17);
                    break;
                case 17: {
                    Item dagger=Dungeon.hero.belongings.getItem(Dagger.class);
                    check(dagger!=null && dagger.level()==3,"actual item menu grants chosen +3 dagger");
                    Catalog.countUse(Dagger.class);
                    Badges.unlock(Badges.Badge.VICTORY);
                    Rankings.INSTANCE.submit(false, RenewedUiSmoke.class);
                    check(Catalog.isSeen(Dagger.class)==previouslySeen && Catalog.useCount(Dagger.class)==previousUses
                            && Badges.isUnlocked(Badges.Badge.VICTORY)==victoryBefore
                            && Rankings.INSTANCE.totalNumber==rankCount,"test mode does not affect permanent catalog, badges or rankings");
                    int strength=Dungeon.hero.STR;
                    check(RenewedTestMode.setCriticalHealth() && Dungeon.hero.HP==1
                            && RenewedTestMode.healAndFeed() && Dungeon.hero.HP==Dungeon.hero.HT
                            && RenewedTestMode.addStrength() && Dungeon.hero.STR==strength+1,"test HP and strength controls use actual hero");
                    Rat rat=new Rat();
                    check(RenewedTestMode.placeMob(rat) && Dungeon.level.mobs.contains(rat)
                            && Actor.findChar(rat.pos)==rat,"spawned ordinary actor in actual safe cell");
                    Dungeon.level.seal();
                    check(!RenewedTestMode.goToFloor(5) && !RenewedTestMode.placeMob(new Rat()),
                            "sealed floor cannot be bypassed by test tools");
                    Dungeon.level.unseal();
                    GameScene.show(new WndBag(Dungeon.hero.belongings.backpack));
                    advanceTo(30);
                    break;
                }
                case 30: {
                    WndBag window=find(Game.scene(),WndBag.class);
                    Component testTab=null;
                    int found=0;
                    for (Object tab : (List<?>)field(window,"tabs")) {
                        Object bag=field(tab,"bag");
                        if (bag instanceof RenewedTestBackpack) {
                            found++;
                            if(!((RenewedTestBackpack)bag).second()) testTab=(Component)tab;
                        }
                    }
                    check(found==2 && testTab!=null,"primary inventory exposes the two actual test bag tabs");
                    screenshot("renewed-06a-main-backpack.png");
                    click(testTab);
                    advanceTo(31);
                    break;
                }
                case 31: {
                    WndBag window=find(Game.scene(),WndBag.class);
                    RenewedTestBackpack bag=(RenewedTestBackpack)field(field(window,"selected"),"bag");
                    check(!bag.second() && bag.capacity()==19 && bag.items.size()==16,
                            "first real test bag exposes 16 supported controls, capacity 19");
                    check(Dungeon.hero.belongings.backpack.items.contains(bag),"first test bag physically exists in the main backpack");
                    screenshot("renewed-06b-test-backpack-1.png");
                    Component next=null;
                    for (Object tab : (List<?>)field(window,"tabs")) {
                        Object candidate=field(tab,"bag");
                        if(candidate instanceof RenewedTestBackpack && ((RenewedTestBackpack)candidate).second())
                            next=(Component)tab;
                    }
                    check(next!=null,"second test bag tab is directly accessible");
                    click(next);
                    advanceTo(32);
                    break;
                }
                case 32: {
                    WndBag window=find(Game.scene(),WndBag.class);
                    RenewedTestBackpack bag=(RenewedTestBackpack)field(field(window,"selected"),"bag");
                    check(bag.second() && bag.capacity()==24 && bag.items.size()==5,
                            "second real test bag exposes five supported advanced controls, capacity 24");
                    check(Dungeon.hero.belongings.backpack.items.contains(bag),"second test bag physically exists in the main backpack");
                    screenshot("renewed-06c-test-backpack-2.png");
                    Component tool=null;
                    for(Gizmo g:children(window)) if(g instanceof InventorySlot) {
                        Item item=((InventorySlot)g).item();
                        if(item instanceof RenewedTestBackpack.Tool && ((RenewedTestBackpack.Tool)item).kind==RenewedTestBackpack.Kind.STRENGTH)
                            tool=(Component)g;
                    }
                    check(tool!=null,"actual strength tool is visible in the second bag");
                    click(tool);
                    advanceTo(33);
                    break;
                }
                case 33: {
                    WndUseItem item=find(Game.scene(),WndUseItem.class);
                    screenshot("renewed-06d-test-item-native-actions.png");
                    click(button(item,t("使用","Use")));
                    advanceTo(34);
                    break;
                }
                case 34:
                    click(button(find(Game.scene(),WndOptions.class),t("设置力量","Set strength")));
                    advanceTo(35);
                    break;
                case 35:
                    click(button(find(Game.scene(),WndOptions.class),"20"));
                    advanceTo(36);
                    break;
                case 36:
                    check(Dungeon.hero.STR==20,"native tool item action changes strength with no separate test-menu entry");
                    advanceTo(18);
                    break;
                case 18:
                    if(!RenewedTestMode.ready()) return;
                    check(RenewedTestMode.goToFloor(5),"real test floor jump accepted");
                    advanceTo(19);
                    break;
                case 19:
                    check(Dungeon.depth==5 && Dungeon.level instanceof SewerBossLevel && RenewedTestMode.active(),
                            "loaded real fifth floor and kept test flag");
                    screenshot("renewed-07-actual-boss-floor.png");
                    Dungeon.saveAll();
                    savedHero=Dungeon.hero;
                    InterlevelScene.mode=InterlevelScene.Mode.CONTINUE;
                    ShatteredPixelDungeon.switchNoFade(InterlevelScene.class);
                    advanceTo(20);
                    break;
                case 20:
                    check(Dungeon.hero!=savedHero && Dungeon.depth==5 && RenewedTestMode.active(),
                            "real on-disk reload preserves opt-in test flag");
                    check(Dungeon.hero.belongings.getItem(Dagger.class).level()==3,"test-generated item survived save and reload");
                    check(RenewedTestMode.testBag(false).items.size()==16 && RenewedTestMode.testBag(true).items.size()==5
                            && Dungeon.hero.belongings.getBags().size()==7,"both physical test bags and all tool kinds survive reload without duplicates");
                    check(RenewedTestMode.testBag(true).items.stream().anyMatch(item->item instanceof RenewedTestBackpack.Tool
                            && ((RenewedTestBackpack.Tool)item).kind==RenewedTestBackpack.Kind.STRENGTH),"individual test tool identity persisted");
                    back();
                    advanceTo(21);
                    break;
                case 21:
                    click(button(find(Game.scene(),WndGame.class),Messages.get(WndGame.class,"menu")));
                    advanceTo(22);
                    break;
                case 22:
                    if(!(Game.scene() instanceof TitleScene)) return;
                    click(button(Game.scene(),Messages.get(TitleScene.class,"enter")));
                    advanceTo(23);
                    break;
                case 23: {
                    if(!(Game.scene() instanceof StartScene)) return;
                    Component newSlot=null;
                    boolean testLabel=false;
                    for(Gizmo g:children(Game.scene())) {
                        if(!g.getClass().getSimpleName().equals("SaveSlotButton")) continue;
                        if((boolean)field(g,"newGame")) newSlot=(Component)g;
                        else testLabel |= ((RenderedTextBlock)field(g,"lastPlayed")).text().equals(t("测试存档","INDEV test"));
                    }
                    check(testLabel && newSlot!=null,"real save selection labels test run and offers new slot");
                    screenshot("renewed-08-test-save-label.png");
                    click(newSlot);
                    advanceTo(24);
                    break;
                }
                case 24:
                    if(!(Game.scene() instanceof HeroSelectScene)) return;
                    for(Gizmo g:children(Game.scene())) {
                        if(g instanceof StyledButton && g.getClass().getSimpleName().equals("HeroBtn")
                                && field(g,"cl")==HeroClass.WARRIOR) {click((Component)g); break;}
                    }
                    check(GamesInProgress.selectedClass==HeroClass.WARRIOR && GamesInProgress.curSlot!=1,
                            "selected warrior for separate clean slot");
                    advanceTo(25);
                    break;
                case 25:
                    click((Component)field(Game.scene(),"startBtn"));
                    advanceTo(26);
                    break;
                case 26:
                    check(!RenewedTestMode.active() && !RenewedTestMode.addGold()
                            && (Dungeon.challenges&Challenges.TEST_MODE)==0,"separate ordinary run cannot invoke test tools");
                    back();
                    advanceTo(27);
                    break;
                case 27: {
                    WndGame menu=find(Game.scene(),WndGame.class);
                    for(Gizmo g:children(menu)) if(g instanceof StyledButton)
                        check(!((StyledButton)g).text().equals(t("测试工具","Test tools")),"ordinary menu has no test button");
                    screenshot("renewed-09-normal-menu.png");
                    menu.hide();
                    WndBag bag=new WndBag(Dungeon.hero.belongings.backpack);
                    GameScene.show(bag);
                    for (Object tab : (List<?>)field(bag,"tabs"))
                        check(!(field(tab,"bag") instanceof RenewedTestBackpack),"ordinary inventory has no test backpack");
                    bag.hide();
                    System.out.println("PASS: "+checks+" Renewed title and test-mode UI checks");
                    passed=true;
                    Gdx.app.exit();
                    break;
                }
                default: throw new AssertionError("Unexpected stage "+stage);
            }
        } catch(Exception e) {throw new AssertionError("Renewed UI stage "+stage,e);}
    }

    public static void main(String[] args) throws Exception {
        Path scratch=java.nio.file.Files.createTempDirectory("renewed-ui-smoke-");
        Path screenshots=Path.of(System.getProperty("chronoflow.screenshots")).toAbsolutePath();
        java.nio.file.Files.createDirectories(screenshots);
        String base=scratch.toString()+"/";
        Game.version=System.getProperty("Specification-Version");
        Game.versionCode=Integer.parseInt(System.getProperty("Implementation-Version"));
        SPDSettings.set(new Lwjgl3Preferences(new Lwjgl3FileHandle(base+SPDSettings.DEFAULT_PREFS_FILE,Files.FileType.Absolute)));
        FileUtils.setDefaultFileProperties(Files.FileType.Absolute,base);
        Lwjgl3ApplicationConfiguration config=new Lwjgl3ApplicationConfiguration();
        config.setTitle("Renewed UI smoke — disposable test");
        config.setWindowedMode(960,640);
        config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30,3,0);
        config.setForegroundFPS(60);
        config.disableAudio(true);
        config.setPreferencesConfig(base,Files.FileType.Absolute);
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{error.printStackTrace();failure=error;});
        try {
            new Lwjgl3Application(new RenewedUiSmoke(screenshots),config);
            if(!passed || failure!=null) throw new AssertionError("Renewed UI did not finish",failure);
        } catch(Throwable tr) {tr.printStackTrace(); System.exit(1);}
    }
}
