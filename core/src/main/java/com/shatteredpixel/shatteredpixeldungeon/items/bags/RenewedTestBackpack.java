/*
 * Renewed Pixel Dungeon, GPL-3.0-or-later.
 * Test-backpack organization inspired by Transformation Pixel Dungeon
 * (https://github.com/dongyusangyu/transformation-pixel-dungeon-master).
 * Independent implementation: virtual inventory tab, no copied mod assets or code.
 */
package com.shatteredpixel.shatteredpixeldungeon.items.bags;

import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedTestTools;

public final class RenewedTestBackpack extends Bag {
    private static String t(String zh,String en) { return RenewedTestMode.local(zh,en); }
    public RenewedTestBackpack() {
        image=ItemSpriteSheet.BACKPACK;
        defaultAction=null;
        items.add(new Tool(ItemSpriteSheet.BACKPACK,t("测试工具","Test tools"),WndRenewedTestTools::open));
        items.add(new Tool(ItemSpriteSheet.ANKH,t("角色状态","Hero state"),WndRenewedTestTools::heroTools));
        items.add(new Tool(ItemSpriteSheet.CHEST,t("生成物品","Create items"),WndRenewedTestTools::itemCategories));
        items.add(new Tool(ItemSpriteSheet.WAND_WARDING,t("生成普通怪物","Spawn normal mobs"),WndRenewedTestTools::mobs));
        items.add(new Tool(ItemSpriteSheet.SCROLL_KAUNAN,t("跳转楼层","Jump floor"),WndRenewedTestTools::floors));
        items.add(new Tool(ItemSpriteSheet.DEWDROP,t("恢复状态","Restore"),WndRenewedTestTools::restore));
    }
    @Override public String name() { return t("测试背包","Test backpack"); }
    @Override public int capacity() { return 25; }

    /** Only WndBag constructs these UI proxies. Never collected, persisted or quickslotted. */
    public static final class Tool extends Item {
        private final String label;
        private final Runnable action;
        Tool(int sprite,String label,Runnable action) {
            image=sprite;
            this.label=label;
            this.action=action;
            levelKnown=cursedKnown=true;
        }
        @Override public String name() { return label; }
        @Override public String desc() {
            return t("测试工具，仅在测试局使用。点击运行，可重复使用，不消耗物品或回合。",
                    "Reusable test-only control. Tap to run; does not consume items or turns.");
        }
        @Override public boolean isUpgradable() { return false; }
        public void activate() { if (RenewedTestMode.active()) action.run(); }
    }
}
