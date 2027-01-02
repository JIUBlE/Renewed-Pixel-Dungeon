/*
 * Renewed Pixel Dungeon, GPL-3.0-or-later.
 * Original, bounded test controls over the game's own item and actor APIs.
 */
package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.*;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.NPC;
import com.shatteredpixel.shatteredpixeldungeon.items.TengusMask;
import com.shatteredpixel.shatteredpixeldungeon.items.KingsCrown;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.PlateArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Greatsword;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.exotic.ScrollOfMetamorphosis;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfExperience;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.traps.*;
import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.RenewedTestBackpack;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.watabou.noosa.Image;
import java.util.function.IntFunction;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.utils.Reflection;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.function.IntConsumer;

public final class WndRenewedTestTools {
    private WndRenewedTestTools() {}

    private static String t(String zh, String en) { return RenewedTestMode.local(zh, en); }

    private static void blocked() {
        GameScene.show(new WndMessage(t(
                "当前操作不可用。请等待角色停在安全回合；封锁的 Boss 战与时间能力不得被测试工具跳过。",
                "Unavailable at this moment. Wait for a stable input turn. Test tools cannot bypass a sealed boss fight or time abilities.")));
    }

    private static void result(boolean success) {
        if (success) GLog.i(t("测试操作完成。", "Test action completed."));
        else blocked();
    }

    private static boolean available() {
        if (RenewedTestMode.ready()) return true;
        blocked();
        return false;
    }

    public static void open() {
        if (!RenewedTestMode.active() || Dungeon.hero == null || !Dungeon.hero.isAlive()) return;
        GameScene.show(new Dashboard());
    }

    public static void openBackpack() {
        if (RenewedTestMode.active() && Dungeon.hero != null && Dungeon.hero.isAlive()) {
            RenewedTestBackpack bag=RenewedTestMode.testBag(false);
            if (bag!=null) GameScene.show(new WndBag(bag));
        }
    }

    public static final class Dashboard extends WndRenewedTestPanel {
        Dashboard() {
            super(t("革新测试工具","Renewed test tools"),t("测试局 · 不影响正常进度","Test run · no normal progress"));
            full(t("测试背包","Test backpack"),Icons.get(Icons.BACKPACK_LRG),WndRenewedTestTools::openBackpack).textColor(TEST_COLOR);
            pair(t("角色状态","Hero state"),Icons.get(Icons.STATS),WndRenewedTestTools::heroTools,
                    t("生成物品","Create items"),Icons.get(Icons.CATALOG),WndRenewedTestTools::itemCategories);
            pair(t("生成普通怪物","Spawn normal mobs"),Icons.get(Icons.TARGET),WndRenewedTestTools::mobs,
                    t("跳转楼层","Jump floor"),Icons.get(Icons.STAIRS),WndRenewedTestTools::floors);
            pair(t("恢复状态","Restore"),Icons.get(Icons.WELL_HEALTH),WndRenewedTestTools::restore,
                    t("金币 +1000","Gold +1000"),Icons.get(Icons.GOLD),()->{if(available()) result(RenewedTestMode.addGold());});
            finish();
        }
    }

    public static void restore() { if (available()) result(RenewedTestMode.healAndFeed()); }

    public static void use(RenewedTestBackpack.Kind kind) {
        if (!available()) return;
        switch (kind) {
            case DEBUG: open(); break;
            case MOB: mobs(); break;
            case TRAP: traps(); break;
            case SHIELD: shield(); break;
            case CLEANER: clean(); break;
            case FLOOR: floors(); break;
            case KIT: kit(); break;
            case ARMOR: chooseItem(1); break;
            case ARTIFACT: chooseItem(4); break;
            case MELEE: chooseItem(0); break;
            case MISSILE: chooseItem(2); break;
            case RING: chooseItem(3); break;
            case POTION: consumables(); break;
            case ALIGNMENT: alignment(); break;
            case VIEW: viewMob(); break;
            case BUFF: buffs(); break;
            case TERRAIN: terrain(); break;
            case BLOB: blobs(); break;
            case STRENGTH: strength(); break;
            case TALENT: talents(); break;
            case SPECIALIZATION: specialization(); break;
        }
    }

    private static void consumables() {
        GameScene.show(new WndOptions(t("消耗品与杂物","Consumables and misc"),"",
                t("药剂、卷轴、石头、种子","Potions, scrolls, stones, seeds"),
                t("食物与饰物","Food and trinkets")) {
            @Override protected void onSelect(int index) { if(available()) chooseItem(index==0?5:6); }
        });
    }

    private static void pickCell(String prompt, IntConsumer action) {
        if (!available()) return;
        GameScene.selectCell(new CellSelector.Listener() {
            @Override public String prompt() { return prompt; }
            @Override public void onSelect(Integer cell) {
                if(cell!=null && available()) action.accept(cell);
            }
        });
    }

    // Only visible ordinary floor cells; no transitions, sealed encounters, actors or quest objects.
    private static boolean editableCell(int cell) {
        Level level=Dungeon.level;
        if (!RenewedTestMode.ready() || level.locked || Dungeon.bossLevel() || Dungeon.branch!=0
                || !level.insideMap(cell) || !Dungeon.hero.fieldOfView[cell] || Actor.findChar(cell)!=null
                || level.heaps.get(cell)!=null || level.plants.get(cell)!=null) return false;
        int tile=level.map[cell];
        return tile==Terrain.EMPTY || tile==Terrain.GRASS || tile==Terrain.HIGH_GRASS
                || tile==Terrain.FURROWED_GRASS || tile==Terrain.WATER || tile==Terrain.EMBERS
                || tile==Terrain.EMPTY_DECO || tile==Terrain.TRAP || tile==Terrain.INACTIVE_TRAP;
    }

    private static void traps() {
        Class<?>[] types={PoisonDartTrap.class,BurningTrap.class,ChillingTrap.class,AlarmTrap.class};
        String[] names=new String[types.length];
        for(int i=0;i<types.length;i++) names[i]=((Trap)Reflection.newInstance(types[i])).name();
        paged(t("陷阱放置器","Trap placer"),names,0,i->pickCell(t("选择放置陷阱的格子","Choose trap cell"),cell->{
            if(!editableCell(cell)) {blocked();return;}
            Trap trap=(Trap)Reflection.newInstance(types[i]);
            if(trap==null){blocked();return;}
            Level.set(cell,Terrain.TRAP);
            Dungeon.level.setTrap(trap.reveal(),cell);
            GameScene.updateMap(cell);
            result(true);
        }),WndRenewedTestTools::openBackpack);
    }

    private static void shield() {
        GameScene.show(new WndOptions(t("状态与护盾","State and shield"),"",
                t("恢复生命与饥饿","Restore HP and hunger"),
                t("无敌（20回合）","Invulnerability (20 turns)"),
                t("移除无敌","Remove invulnerability"),
                t("生命降至 1","Set HP to 1")) {
            @Override protected void onSelect(int i) {
                if(!available()) return;
                Hero hero=Dungeon.hero;
                switch(i) {
                    case 0: result(RenewedTestMode.healAndFeed()); break;
                    case 1: Buff.affect(hero,Invulnerability.class,20f); result(true); break;
                    case 2: if(hero.buff(Invulnerability.class)!=null) hero.buff(Invulnerability.class).detach(); result(true);break;
                    case 3: result(RenewedTestMode.setCriticalHealth());break;
                }
            }
        });
    }

    private static void clean() {
        GameScene.show(new WndOptions(t("背包清理器","Backpack cleaner"),
                t("清除背包中的非独特普通物品；保留装备、任务物品、子背包和测试工具。","Remove non-unique carried items. Keep equipment, quest items, bags and test tools."),
                t("确认清理","Clear items"),t("取消","Cancel")) {
            @Override protected void onSelect(int i) {
                if(i!=0 || !available()) return;
                ArrayList<Item> remove=new ArrayList<>();
                for(Item item:Dungeon.hero.belongings.backpack) {
                    if(!(item instanceof Bag) && !(item instanceof RenewedTestBackpack.Tool) && !item.unique)
                        remove.add(item);
                }
                for(Item item:remove) item.detachAll(Dungeon.hero.belongings.backpack);
                Item.updateQuickslot();
                result(true);
            }
        });
    }

    private static void kit() {
        GameScene.show(new WndOptions(t("一键生成","Generate supplies"),
                t("生成现有常见消耗品各100份、+15板甲和巨剑、金币及炼金能量。不生成护符或专属模组道具。",
                        "Grant 100 each of common existing consumables, +15 plate armor and greatsword, gold and energy. No Amulet or mod-only items."),
                t("生成","Generate"),t("取消","Cancel")) {
            @Override protected void onSelect(int i) {
                if(i!=0 || !available()) return;
                for (Generator.Category group : new Generator.Category[]{Generator.Category.POTION, Generator.Category.SCROLL,
                        Generator.Category.STONE, Generator.Category.SEED, Generator.Category.FOOD}) {
                    if(group.classes==null) continue;
                    for(Class<?> cls:group.classes) {
                        if(!Item.class.isAssignableFrom(cls)) continue;
                        Item item=(Item)Reflection.newInstance(cls);
                        if(item!=null && item.stackable && !item.unique) RenewedTestMode.grant(item.quantity(100));
                    }
                }
                RenewedTestMode.grant(new PlateArmor().level(15));
                RenewedTestMode.grant(new Greatsword().level(15));
                Dungeon.gold=Math.min(Integer.MAX_VALUE-16000000,Dungeon.gold)+16000000;
                Dungeon.energy=Math.min(Integer.MAX_VALUE-10000,Dungeon.energy)+10000;
                result(true);
            }
        });
    }

    private static Mob ordinaryMob(int cell) {
        Char ch=Actor.findChar(cell);
        if(!(ch instanceof Mob) || ch instanceof NPC || Char.hasProp(ch,Char.Property.BOSS)
                || Char.hasProp(ch,Char.Property.MINIBOSS) || Char.hasProp(ch,Char.Property.BOSS_MINION)) return null;
        return (Mob)ch;
    }

    private static void alignment() {
        GameScene.show(new WndOptions(t("阵营调试器","Alignment tool"),t("仅修改普通怪物，不修改中立NPC或Boss。","Ordinary mobs only; no NPCs or bosses."),
                t("敌对","Enemy"),t("中立","Neutral"),t("友好","Ally")) {
            @Override protected void onSelect(int i) {
                Char.Alignment value=new Char.Alignment[]{Char.Alignment.ENEMY,Char.Alignment.NEUTRAL,Char.Alignment.ALLY}[i];
                pickCell(t("选择普通怪物","Choose ordinary mob"),cell->{
                    Mob mob=ordinaryMob(cell);
                    if(mob==null || Dungeon.level.locked){blocked();return;}
                    mob.alignment=value;
                    mob.state=mob.WANDERING;
                    result(true);
                });
            }
        });
    }

    private static void viewMob() {
        pickCell(t("选择查看目标","Choose target"),cell->{
            Char ch=Actor.findChar(cell);
            if(ch==null){blocked();return;}
            GameScene.show(new WndMessage(ch.name()+"\n"+t("生命","HP")+" "+ch.HP+"/"+ch.HT+
                    "\n"+t("阵营","Alignment")+": "+ch.alignment+
                    "\n"+t("攻击命中","Attack skill")+": "+ch.attackSkill(Dungeon.hero)+
                    "\n"+t("闪避","Defense skill")+": "+ch.defenseSkill(Dungeon.hero)));
        });
    }

    private static void buffs() {
        GameScene.show(new WndOptions(t("效果施加器","Buff tool"),t("选择持续20回合的现有效果。","Choose an existing effect for 20 turns."),
                t("祝福","Bless"),t("加速","Haste"),t("隐身","Invisibility"),t("无敌","Invulnerability")) {
            @Override protected void onSelect(int i) {
                pickCell(t("选择角色或普通怪物","Choose hero or ordinary mob"),cell->{
                    Char ch=Actor.findChar(cell);
                    if (ch!=Dungeon.hero && ordinaryMob(cell)==null){blocked();return;}
                    switch(i) {
                        case 0: Buff.affect(ch,Bless.class,20f);break;
                        case 1: Buff.affect(ch,Haste.class,20f);break;
                        case 2: Buff.affect(ch,Invisibility.class,20f);break;
                        case 3: Buff.affect(ch,Invulnerability.class,20f);break;
                    }
                    result(true);
                });
            }
        });
    }

    private static void terrain() {
        GameScene.show(new WndOptions(t("地形改造器","Terrain editor"),t("仅编辑普通空地，保护出口、任务和Boss地图。","Only ordinary floor tiles; exits, quests and boss maps are protected."),
                t("空地","Floor"),t("草地","Grass"),t("高草","Tall grass"),t("水","Water")) {
            @Override protected void onSelect(int i) {
                int tile=new int[]{Terrain.EMPTY,Terrain.GRASS,Terrain.HIGH_GRASS,Terrain.WATER}[i];
                pickCell(t("选择格子","Choose cell"),cell->{
                    if(!editableCell(cell)){blocked();return;}
                    Level.set(cell,tile);
                    GameScene.updateMap(cell);
                    Dungeon.observe();
                    result(true);
                });
            }
        });
    }

    private static void blobs() {
        GameScene.show(new WndOptions(t("特效放置器","Blob placer"),"",
                t("火焰","Fire"),t("毒气","Toxic gas"),t("冰冻","Freezing")) {
            @Override protected void onSelect(int i) {
                pickCell(t("选择格子","Choose cell"),cell->{
                    if(!editableCell(cell)){blocked();return;}
                    Class<? extends Blob> type=i==0?Fire.class:i==1?ToxicGas.class:Freezing.class;
                    boolean existing=Dungeon.level.blobs.containsKey(type);
                    Blob blob=Blob.seed(cell,10,type);
                    if(blob==null){blocked();return;}
                    if(!existing) GameScene.add(blob);
                    result(true);
                });
            }
        });
    }

    private static void strength() {
        GameScene.show(new WndOptions(t("力量与等级调节器","Strength and level"),"",
                t("设置力量","Set strength"),t("提高等级","Raise level")) {
            @Override protected void onSelect(int i) {
                int[] values=i==0?new int[]{10,15,20,30,50,100}:new int[]{5,10,15,20,25,30};
                String[] names=new String[values.length];
                for(int j=0;j<values.length;j++) names[j]=Integer.toString(values[j]);
                paged(i==0?t("力量","Strength"):t("等级","Level"),names,0,j->{
                    if(!available())return;
                    Hero h=Dungeon.hero;
                    if(i==0) h.STR=values[j];
                    else {
                        while(h.lvl<values[j] && h.lvl<Hero.MAX_LEVEL)
                            h.earnExp(h.maxExp()-h.exp,PotionOfExperience.class);
                    }
                    GameScene.updateAvatar();
                    result(true);
                },WndRenewedTestTools::strength);
            }
        });
    }

    private static void talents() {
        GameScene.show(new WndOptions(t("天赋调节器","Talent tool"),"",
                t("生成蜕变卷轴","Create metamorphosis scroll"),
                t("分配现有天赋点","Spend available talent point")) {
            @Override protected void onSelect(int i) {
                if(!available()) return;
                if(i==0) {result(RenewedTestMode.grant(new ScrollOfMetamorphosis()));return;}
                ArrayList<Talent> choices=new ArrayList<>();
                Hero hero=Dungeon.hero;
                for(int tier=0;tier<hero.talents.size();tier++) {
                    if(hero.talentPointsAvailable(tier+1)<=0) continue;
                    for(Talent talent:hero.talents.get(tier).keySet())
                        if(hero.pointsInTalent(talent)<talent.maxPoints()) choices.add(talent);
                }
                if(choices.isEmpty()) {GameScene.show(new WndMessage(t("没有可分配的天赋点。可先使用等级调节器。","No available talent points. Use the level tool first.")));return;}
                String[] names=new String[choices.size()];
                for(int j=0;j<names.length;j++) names[j]=choices.get(j).title();
                paged(t("选择天赋","Choose talent"),names,0,j->{if(available()){hero.upgradeTalent(choices.get(j));result(true);}},WndRenewedTestTools::talents);
            }
        });
    }

    private static void specialization() {
        GameScene.show(new WndOptions(t("专精与护甲技能","Specialization and armor ability"),
                t("发放原版面具或王冠，使用原生选择界面。不加入其他模组职业或专属技能。",
                  "Grant the base mask or crown and use the native selection UI. No mod-only classes or abilities."),
                t("天狗面具","Tengu mask"),t("矮人王冠","King's crown")) {
            @Override protected void onSelect(int i) {
                if(!available()) return;
                Item item=i==0?new TengusMask():new KingsCrown();
                for(Item held:Dungeon.hero.belongings) {
                    if(held.getClass()==item.getClass()){blocked();return;}
                }
                result(RenewedTestMode.grant(item));
            }
        });
    }


    public static void heroTools() {
        if (!available()) return;
        GameScene.show(new WndOptions(t("角色状态", "Hero state"), "",
                t("恢复生命与饥饿", "Restore HP and hunger"),
                t("生命降至 1", "Set HP to 1"),
                t("金币 +1000", "Gold +1000"),
                t("力量 +1", "Strength +1"),
                t("返回", "Back")) {
            @Override protected void onSelect(int index) {
                if (!available()) return;
                switch (index) {
                    case 0: result(RenewedTestMode.healAndFeed()); break;
                    case 1: result(RenewedTestMode.setCriticalHealth()); break;
                    case 2: result(RenewedTestMode.addGold()); break;
                    case 3: result(RenewedTestMode.addStrength()); break;
                    default: open(); break;
                }
            }
        });
    }

    // Only classes enumerated by our existing Generator, not arbitrary class names or scripts.
    private static final Generator.Category[][] GROUPS = {
        {Generator.Category.WEP_T1, Generator.Category.WEP_T2, Generator.Category.WEP_T3,
                Generator.Category.WEP_T4, Generator.Category.WEP_T5},
        {Generator.Category.ARMOR},
        {Generator.Category.MIS_T1, Generator.Category.MIS_T2, Generator.Category.MIS_T3,
                Generator.Category.MIS_T4, Generator.Category.MIS_T5},
        {Generator.Category.WAND, Generator.Category.RING},
        {Generator.Category.ARTIFACT},
        {Generator.Category.POTION, Generator.Category.SCROLL, Generator.Category.STONE, Generator.Category.SEED},
        {Generator.Category.FOOD, Generator.Category.TRINKET}
    };

    public static void itemCategories() {
        if (!available()) return;
        String[] names = {t("近战武器", "Melee"), t("护甲", "Armor"),
                t("投掷武器", "Missiles"), t("法杖与戒指", "Wands & rings"),
                t("神器", "Artifacts"), t("消耗品", "Consumables"),
                t("食物与饰物", "Food & trinkets")};
        Icons[] icons={Icons.TARGET,Icons.STATS,Icons.ARROW,Icons.WAND_HOLSTER,Icons.TALENT,Icons.SCROLL_COLOR,Icons.BACKPACK_LRG};
        paged(t("物品类别", "Item category"), names, 0, index -> chooseItem(index), WndRenewedTestTools::open, i->Icons.get(icons[i]));
    }

    private static void chooseItem(int group) {
        LinkedHashSet<Class<?>> types = new LinkedHashSet<>();
        for (Generator.Category category : GROUPS[group]) {
            if (category.classes == null) continue;
            for (Class<?> type : category.classes) {
                if (Item.class.isAssignableFrom(type)) types.add(type);
            }
        }
        ArrayList<Class<?>> items = new ArrayList<>(types);
        String[] names = new String[items.size()];
        int[] sprites = new int[items.size()];
        for (int i=0; i<items.size(); i++) {
            Item item = (Item) Reflection.newInstance(items.get(i));
            names[i] = item == null ? items.get(i).getSimpleName() : item.trueName();
            sprites[i] = item == null ? 0 : item.image();
        }
        paged(t("选择物品", "Choose item"), names, 0, index -> {
            if (!available()) return;
            Item item = (Item) Reflection.newInstance(items.get(index));
            if (item == null) { blocked(); return; }
            if (item instanceof Artifact || (item.isUpgradable() && !item.stackable)) {
                GameScene.show(new WndOptions(t("初始强化", "Initial level"), item.trueName(),
                        "+0", "+3", "+6", "+10") {
                    @Override protected void onSelect(int n) {
                        if (!available()) return;
                        int[] levels = {0, 3, 6, 10};
                        if (item instanceof Artifact) {
                            for (int i=0; i<levels[n]; i++) item.upgrade();
                        } else {
                            item.level(levels[n]);
                        }
                        result(RenewedTestMode.grant(item));
                    }
                });
            } else {
                GameScene.show(new WndOptions(t("数量", "Quantity"), item.trueName(), "1", "5", "10", "20") {
                    @Override protected void onSelect(int n) {
                        if (!available()) return;
                        item.quantity(item.stackable ? new int[]{1,5,10,20}[n] : 1);
                        result(RenewedTestMode.grant(item));
                    }
                });
            }
        }, WndRenewedTestTools::itemCategories, i->new ItemSprite(sprites[i],null));
    }

    public static void mobs() {
        if (!available()) return;
        // Native boss classes have arena-specific assumptions; use real boss floors, never fake spawns.
        Class<?>[] types = {Rat.class, Gnoll.class, Crab.class, Slime.class, Swarm.class, Skeleton.class,
                Thief.class, Guard.class, DM100.class, Necromancer.class, Bat.class, Brute.class, Shaman.RedShaman.class, Shaman.BlueShaman.class, Shaman.PurpleShaman.class,
                Spinner.class, Golem.class, Monk.class, Warlock.class, Succubus.class, RipperDemon.class, Scorpio.class};
        String[] names = new String[types.length];
        for (int i=0; i<types.length; i++) {
            Mob mob = (Mob) Reflection.newInstance(types[i]);
            names[i] = mob == null ? types[i].getSimpleName() : mob.name();
        }
        paged(t("选择普通怪物", "Choose normal mob"), names, 0, i -> {
            if (available()) pickCell(t("选择怪物放置格子","Choose mob cell"),cell->result(RenewedTestMode.placeMobAt((Mob) Reflection.newInstance(types[i]),cell)));
        }, WndRenewedTestTools::open);
    }

    public static void floors() {
        if (!available()) return;
        String[] names = new String[25];
        for (int i=0; i<25; i++) names[i] = t("楼层 ", "Floor ") + (i+1)
                + ((i+1)%5 == 0 ? " · Boss" : "");
        paged(t("主地牢楼层", "Main dungeon floor"), names, 0, i -> {
            if (available()) result(RenewedTestMode.goToFloor(i+1));
        }, WndRenewedTestTools::open);
    }

    private static final int PAGE_SIZE = 4;

    private static void paged(String title, String[] values, int page, IntConsumer select, Runnable back) {
        paged(title, values, page, select, back, null);
    }

    private static void paged(String title, String[] values, int page, IntConsumer select, Runnable back, IntFunction<Image> icons) {
        int from = page*PAGE_SIZE;
        int to = Math.min(values.length, from+PAGE_SIZE);
        ArrayList<String> choices = new ArrayList<>();
        for (int i=from; i<to; i++) choices.add(values[i]);
        final int firstNav = choices.size();
        if (page > 0) choices.add(t("上一页", "Previous"));
        if (to < values.length) choices.add(t("下一页", "Next"));
        choices.add(t("返回", "Back"));
        GameScene.show(new WndOptions(title, "",
                choices.toArray(new String[0])) {
            @Override protected boolean hasIcon(int index) { return icons != null && index < firstNav; }
            @Override protected Image getIcon(int index) { return icons.apply(from+index); }
            @Override protected void onSelect(int i) {
                if (!available()) return;
                if (i < firstNav) { select.accept(from+i); return; }
                int nav = i - firstNav;
                if (page > 0 && nav-- == 0) { paged(title, values, page-1, select, back, icons); return; }
                if (to < values.length && nav == 0) { paged(title, values, page+1, select, back, icons); return; }
                back.run();
            }
        });
    }
}
