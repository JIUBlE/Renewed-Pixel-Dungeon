/*
 * Renewed Pixel Dungeon, GPL-3.0-or-later.
 * Original, bounded test controls over the game's own item and actor APIs.
 */
package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.*;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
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
        if (RenewedTestMode.active() && Dungeon.hero != null && Dungeon.hero.isAlive())
            GameScene.show(new WndBag(new RenewedTestBackpack()));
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
        Class<?>[] types = {Rat.class, Gnoll.class, Crab.class, Skeleton.class,
                Thief.class, Bat.class, Brute.class, Monk.class, Succubus.class};
        String[] names = new String[types.length];
        for (int i=0; i<types.length; i++) {
            Mob mob = (Mob) Reflection.newInstance(types[i]);
            names[i] = mob == null ? types[i].getSimpleName() : mob.name();
        }
        paged(t("选择普通怪物", "Choose normal mob"), names, 0, i -> {
            if (available()) result(RenewedTestMode.placeMob((Mob) Reflection.newInstance(types[i])));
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
