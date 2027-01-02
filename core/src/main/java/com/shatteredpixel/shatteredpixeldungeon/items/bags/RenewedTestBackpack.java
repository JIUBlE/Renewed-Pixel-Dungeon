/*
 * Renewed Pixel Dungeon, GPL-3.0-or-later.
 * Test container organization follows the two-bag design in Transformation Pixel Dungeon
 * (dongyusangyu/transformation-pixel-dungeon-master), GPL-3.0: TestBag, TestBag1,
 * HeroClass.doChallengeSpawn and Bag.canHold. Independent implementation and
 * existing Renewed/upstream item sprites; unsupported mod-only tools are omitted.
 */
package com.shatteredpixel.shatteredpixeldungeon.items.bags;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndBag;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedTestTools;
import com.watabou.utils.Bundle;
import java.util.ArrayList;

public class RenewedTestBackpack extends Bag {
    private static String t(String zh,String en) { return RenewedTestMode.local(zh,en); }
    public RenewedTestBackpack() {
        image=ItemSpriteSheet.LOCKED_CHEST;
        bones=false;
    }
    public boolean second() { return false; }
    @Override public String name() { return t("1号测试包裹","Test bag 1"); }
    @Override public String desc() {
        return t("仅测试局使用的工具包。可重复使用，不能丢弃、出售或用于普通道具选择。",
                "Reusable tools for test runs only. Cannot be dropped, sold or selected as regular items.");
    }
    @Override public int capacity() { return 19; }
    @Override public int value() { return 0; }
    @Override public boolean keptThroughLostInventory() { return true; }
    @Override public boolean canHold(Item item) {
        return item instanceof Tool && ((Tool)item).kind.second==second() && super.canHold(item);
    }
    @Override public ArrayList<String> actions(Hero hero) {
        ArrayList<String> actions=new ArrayList<>();
        if (RenewedTestMode.active()) actions.add(AC_OPEN);
        return actions;
    }
    @Override public String actionName(String action,Hero hero) { return t("打开","Open"); }
    @Override public void execute(Hero hero,String action) {
        if (RenewedTestMode.active() && hero==Dungeon.hero && hero.belongings.backpack.contains(this)
                && AC_OPEN.equals(action)) GameScene.show(new WndBag(this));
    }
    public void populate() {
        for (Kind kind : Kind.values()) {
            if (kind.second!=second()) continue;
            boolean exists=false;
            for (Item item : items) {
                if (item instanceof Tool && ((Tool)item).kind==kind) {exists=true; break;}
            }
            if (!exists) items.add(new Tool(kind));
        }
    }
    public static final class Second extends RenewedTestBackpack {
        public Second() { image=ItemSpriteSheet.CRYSTAL_CHEST; }
        @Override public boolean second() { return true; }
        @Override public String name() { return t("2号测试包裹","Test bag 2"); }
        @Override public int capacity() { return 24; }
    }
    public enum Kind {
        DEBUG(false,ItemSpriteSheet.SCROLL_HOLDER,"调试工具","Debug tools"),
        MOB(false,ItemSpriteSheet.CANDLE,"生物放置器","Mob placer"),
        TRAP(false,ItemSpriteSheet.RECLAIM_TRAP,"陷阱放置器","Trap placer"),
        SHIELD(false,ItemSpriteSheet.ROUND_SHIELD,"状态与护盾调节器","State and shield"),
        CLEANER(false,ItemSpriteSheet.BOMB,"背包清理器","Backpack cleaner"),
        FLOOR(false,ItemSpriteSheet.AMULET,"楼层控制器","Floor controller"),
        KIT(false,ItemSpriteSheet.EBONY_CHEST,"一键生成","Generate supplies"),
        ARMOR(false,ItemSpriteSheet.ARMOR_HOLDER,"护甲生成器","Armor generator"),
        ARTIFACT(false,ItemSpriteSheet.ARTIFACT_HOLDER,"神器生成器","Artifact generator"),
        MELEE(false,ItemSpriteSheet.WEAPON_HOLDER,"近战武器生成器","Melee generator"),
        MISSILE(false,ItemSpriteSheet.MISSILE_HOLDER,"投掷武器生成器","Missile generator"),
        RING(false,ItemSpriteSheet.RING_HOLDER,"戒指与法杖生成器","Ring and wand generator"),
        POTION(false,ItemSpriteSheet.POTION_HOLDER,"消耗品与杂物生成器","Consumable generator"),
        ALIGNMENT(false,ItemSpriteSheet.SCROLL_KAUNAN,"阵营调试器","Alignment tool"),
        VIEW(false,ItemSpriteSheet.WAND_MAGIC_MISSILE,"属性查看器","Attribute viewer"),
        BUFF(false,ItemSpriteSheet.STONE_ENCHANT,"效果施加器","Buff tool"),
        TERRAIN(true,ItemSpriteSheet.PICKAXE,"地形改造器","Terrain editor"),
        BLOB(true,ItemSpriteSheet.CHAOTIC_CENSER,"特效放置器","Blob placer"),
        STRENGTH(true,ItemSpriteSheet.SEED_STARFLOWER,"力量与等级调节器","Strength and level"),
        TALENT(true,ItemSpriteSheet.SCROLL_KAUNAN,"天赋调节器","Talent tool"),
        SPECIALIZATION(true,ItemSpriteSheet.MASK,"专精与护甲技能","Specialization tool");
        public final boolean second;
        final int sprite;
        final String zh,en;
        Kind(boolean second,int sprite,String zh,String en) {
            this.second=second; this.sprite=sprite; this.zh=zh; this.en=en;
        }
    }
    /** Persistent, reusable test-only item. Bundle enum identity prevents quickslot aliasing. */
    public static final class Tool extends Item {
        public Kind kind=Kind.DEBUG;
        public Tool() { this(Kind.DEBUG); }
        public Tool(Kind kind) {
            this.kind=kind;
            image=kind.sprite;
            defaultAction="USE";
            unique=true;
            bones=false;
            levelKnown=cursedKnown=true;
        }
        @Override public String name() { return t(kind.zh,kind.en); }
        @Override public String desc() {
            return t("测试专用工具，可重复使用。只在测试局生效；不会改变正常游玩记录。",
                    "Reusable test-only control; disabled outside test runs and excluded from normal progress.");
        }
        @Override public boolean isUpgradable() { return false; }
        @Override public boolean isIdentified() { return true; }
        @Override public boolean keptThroughLostInventory() { return true; }
        @Override public int value() { return 0; }
        @Override public boolean isSimilar(Item item) { return item instanceof Tool && ((Tool)item).kind==kind; }
        @Override public ArrayList<String> actions(Hero hero) {
            ArrayList<String> actions=new ArrayList<>();
            if (RenewedTestMode.active()) actions.add("USE");
            return actions;
        }
        @Override public String actionName(String action,Hero hero) { return t("使用","Use"); }
        @Override public boolean collect(Bag container) {
            return container instanceof RenewedTestBackpack && container.canHold(this) && super.collect(container);
        }
        @Override public void execute(Hero hero,String action) {
            if (RenewedTestMode.active() && hero==Dungeon.hero && hero.belongings.backpack.contains(this)
                    && "USE".equals(action)) WndRenewedTestTools.use(kind);
        }
        @Override public void storeInBundle(Bundle bundle) {
            super.storeInBundle(bundle);
            bundle.put("tool_kind",kind);
        }
        @Override public void restoreFromBundle(Bundle bundle) {
            super.restoreFromBundle(bundle);
            if (bundle.contains("tool_kind")) kind=bundle.getEnum("tool_kind",Kind.class);
            if (kind==null) kind=Kind.DEBUG;
            image=kind.sprite;
        }
    }
}
