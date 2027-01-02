/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon.windows;

import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.watabou.utils.DeviceCompat;
import java.util.ArrayList;

public final class WndRenewedTestCenter extends WndRenewedTestPanel {
    private static String t(String zh,String en) { return RenewedTestMode.local(zh,en); }
    public static void open() {
        if (DeviceCompat.isDebug()) Game.scene().addToFront(new WndRenewedTestCenter(false));
    }
    private static ArrayList<GamesInProgress.Info> saves() {
        ArrayList<GamesInProgress.Info> list = new ArrayList<>();
        for (GamesInProgress.Info info : GamesInProgress.checkAll()) {
            if (RenewedTestMode.isTestSave(info)) list.add(info);
        }
        return list;
    }
    private WndRenewedTestCenter(boolean classes) {
        super(classes ? t("选择测试职业","Choose test hero") : t("测试中心","Test lab"),
                classes ? t("独立测试存档，所有职业可选。","Separate test save; all heroes available.")
                        : t("仅供测试，不计入排行、成就或图鉴。两只测试包裹将放入主背包。","Test only. No rankings, achievements or catalog progress. Two test bags included."));
        if (classes) {
            HeroClass[] heroes=HeroClass.values();
            for(int i=0;i<heroes.length;i+=2) {
                HeroClass a=heroes[i];
                if(i+1==heroes.length) full(Messages.titleCase(a.title()),Icons.get(a),()->start(a));
                else {
                    HeroClass b=heroes[i+1];
                    pair(Messages.titleCase(a.title()),Icons.get(a),()->start(a),
                         Messages.titleCase(b.title()),Icons.get(b),()->start(b));
                }
            }
        } else {
            full(t("新建测试局","New test run"),Icons.get(Icons.ENTER),()->{
                if (RenewedTestMode.emptySlot()<0) noSlot();
                else Game.scene().addToFront(new WndRenewedTestCenter(true));
            }).textColor(TEST_COLOR);
            full(t("继续测试存档","Continue test save")+" ("+saves().size()+")",
                    Icons.get(Icons.JOURNAL),WndRenewedTestCenter::continueTest);
            full(t("测试背包说明","Test backpack"),Icons.get(Icons.BACKPACK_LRG),()->Game.scene().addToFront(
                    new WndMessage(t("进入测试局后，直接打开主背包：锁箱为1号测试包裹，水晶箱为2号。点击工具查看并使用，随存档保存。",
                            "Open the main backpack in a test run: the locked chest is bag 1 and the crystal chest is bag 2. Tap each tool to use it. Both bags persist with the save."))));
        }
        finish();
    }
    private static void start(HeroClass hero) {
        if (!RenewedTestMode.startTestRun(hero)) noSlot();
    }
    private static void noSlot() {
        Game.scene().addToFront(new WndMessage(t("没有空闲存档位。请先通过正常存档界面释放一个位置；不会覆盖现有存档。",
                "No empty save slot. Free one in the normal save menu; existing saves are never overwritten.")));
    }
    private static void continueTest() {
        ArrayList<GamesInProgress.Info> list=saves();
        if (list.isEmpty()) {
            Game.scene().addToFront(new WndMessage(t("还没有测试存档。","No test save yet.")));
            return;
        }
        Game.scene().addToFront(new SavePicker(list));
    }
    private static final class SavePicker extends WndRenewedTestPanel {
        SavePicker(ArrayList<GamesInProgress.Info> list) {
            super(t("继续测试存档","Continue test save"),"");
            for (int i=0;i<list.size();i+=2) {
                GamesInProgress.Info a=list.get(i);
                if(i+1==list.size()) full(label(a),Icons.get(a.heroClass),()->resume(a));
                else {
                    GamesInProgress.Info b=list.get(i+1);
                    pair(label(a),Icons.get(a.heroClass),()->resume(a),
                            label(b),Icons.get(b.heroClass),()->resume(b));
                }
            }
            finish();
        }
        private static String label(GamesInProgress.Info info) {
            return Messages.titleCase(info.heroClass.title())+" · "+info.depth+"F";
        }
        private static void resume(GamesInProgress.Info info) {
            if (RenewedTestMode.isTestSave(GamesInProgress.check(info.slot)))
                Game.scene().addToFront(new WndGameInProgress(info.slot));
        }
    }
}
