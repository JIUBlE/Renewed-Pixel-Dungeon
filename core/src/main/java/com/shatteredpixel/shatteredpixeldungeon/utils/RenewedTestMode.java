/*
 * Renewed Pixel Dungeon, GPL-3.0-or-later.
 * Independent development tools, only for explicitly selected INDEV test runs.
 */
package com.shatteredpixel.shatteredpixeldungeon.utils;

import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.ui.ActionIndicator;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Waterskin;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Belongings;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowManual;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndRenewedSeedSearch;
import com.watabou.noosa.Game;
import com.watabou.utils.DeviceCompat;

public final class RenewedTestMode {
    private RenewedTestMode() {}

    public static String local(String zh, String en) {
        return WndRenewedSeedSearch.local(zh, en);
    }

    private static volatile int launchSlot = -1;

    public static boolean launching() {
        return DeviceCompat.isDebug() && launchSlot > 0 && GamesInProgress.curSlot == launchSlot;
    }

    public static void clearLaunch() { launchSlot = -1; }

    public static boolean consumeLaunch() {
        boolean pending = launching();
        clearLaunch();
        return pending;
    }

    public static int emptySlot() {
        for (int i = 1; i <= GamesInProgress.MAX_SLOTS; i++) {
            if (!GamesInProgress.gameExists(i) && GamesInProgress.check(i) == null) return i;
        }
        return -1;
    }

    public static boolean isTestSave(GamesInProgress.Info info) {
        return info != null && (info.challenges & Challenges.TEST_MODE) != 0
                && !info.daily && !info.dailyReplay && !DungeonSeed.isRenewedSearchSeed(info.customSeed);
    }

    public static boolean startTestRun(HeroClass heroClass) {
        if (!DeviceCompat.isDebug() || heroClass == null) return false;
        int slot = emptySlot();
        if (slot < 0) return false;
        GamesInProgress.curSlot = slot;
        GamesInProgress.selectedClass = heroClass;
        GamesInProgress.randomizedClass = false;
        launchSlot = slot;
        Dungeon.hero = null;
        Dungeon.daily = Dungeon.dailyReplay = false;
        Dungeon.initSeed();
        ActionIndicator.clearAction();
        InterlevelScene.mode = InterlevelScene.Mode.DESCEND;
        Game.switchScene(InterlevelScene.class);
        return true;
    }

    public static boolean active() {
        return enabled(DeviceCompat.isDebug(), Dungeon.challenges, Dungeon.daily || Dungeon.dailyReplay, Dungeon.generationVersion);
    }

    public static boolean enabled(boolean indev, int challenges, boolean daily, int generationVersion) {
        return indev && (challenges & Challenges.TEST_MODE) != 0 && !daily && generationVersion != com.shatteredpixel.shatteredpixeldungeon.levels.generation.SeedContentStreams.VERSION;
    }

    /** Both real sub-bags live in the hero's main backpack. Old test saves migrate once. */
    public static RenewedTestBackpack testBag(boolean second) {
        if (!active() || Dungeon.hero==null) return null;
        for (Item item : Dungeon.hero.belongings.backpack.items) {
            if (item instanceof RenewedTestBackpack && ((RenewedTestBackpack)item).second()==second)
                return (RenewedTestBackpack)item;
        }
        return null;
    }
    public static void ensureTestBags(boolean fresh) {
        if (!active() || Dungeon.hero==null || !Dungeon.hero.isAlive()) return;
        Belongings.Backpack root=Dungeon.hero.belongings.backpack;
        for (boolean second : new boolean[]{false,true}) {
            RenewedTestBackpack bag=testBag(second);
            if (bag==null) {
                bag=second ? new RenewedTestBackpack.Second() : new RenewedTestBackpack();
                // Physical bag, not generated into the item economy; safe on old test saves.
                root.items.add(bag);
            }
            bag.owner=Dungeon.hero;
            bag.populate();
        }
        if (fresh) {
            addNormalBag(new ScrollHolder(),Dungeon.LimitedDrops.SCROLL_HOLDER);
            addNormalBag(new PotionBandolier(),Dungeon.LimitedDrops.POTION_BANDOLIER);
            addNormalBag(new MagicalHolster(),Dungeon.LimitedDrops.MAGICAL_HOLSTER);
            Waterskin skin=Dungeon.hero.belongings.getItem(Waterskin.class);
            if (skin!=null) skin.fill();
        }
    }
    private static void addNormalBag(Bag bag,Dungeon.LimitedDrops drop) {
        if (!drop.dropped() && Dungeon.hero.belongings.getItem(bag.getClass())==null
                && bag.collect(Dungeon.hero.belongings.backpack)) drop.drop();
    }

    // Use the same actor-gate contract as the existing time engine.
    public static boolean ready() {
        return active() && GameScene.chronoflowCanInteract()
                && !ChronoflowManual.blocksOtherTimeAbility()
                && !ChronoflowManual.timeConflict(Dungeon.hero);
    }

    public static boolean healAndFeed() {
        if (!ready()) return false;
        Hero hero = Dungeon.hero;
        hero.HP = hero.HT;
        Hunger hunger = hero.buff(Hunger.class);
        if (hunger != null) hunger.satisfy(10000);
        GameScene.updateAvatar();
        return true;
    }

    public static boolean setCriticalHealth() {
        if (!ready()) return false;
        Dungeon.hero.HP = 1;
        GameScene.updateAvatar();
        return true;
    }

    public static boolean addGold() {
        if (!ready()) return false;
        Dungeon.gold = Math.min(Integer.MAX_VALUE - 1000, Dungeon.gold) + 1000;
        return true;
    }

    public static boolean addStrength() {
        if (!ready()) return false;
        if (Dungeon.hero.STR >= 100) return false;
        Dungeon.hero.STR++;
        return true;
    }

    public static boolean grant(Item item) {
        if (!ready() || item == null) return false;
        // Existing artifact identity must remain unique within the player's possessions.
        if (item instanceof Artifact) for (Item held : Dungeon.hero.belongings) {
            if (held.getClass() == item.getClass()) return false;
        }
        item.cursed = false;
        item.identify(false);
        if (!item.collect(Dungeon.hero.belongings.backpack)) {
            Dungeon.level.drop(item, Dungeon.hero.pos);
        }
        Item.updateQuickslot();
        return true;
    }

    public static boolean placeMob(Mob mob) {
        if (!ready() || mob == null || Dungeon.level.locked) return false;
        int width = Dungeon.level.width();
        int center = Dungeon.hero.pos;
        int[] offsets = {-width, 1, width, -1, -width-1, -width+1, width+1, width-1};
        for (int off : offsets) {
            int cell = center + off;
            if (!Dungeon.level.insideMap(cell) || !Dungeon.level.passable[cell]
                    || Dungeon.level.avoid[cell] || Dungeon.level.pit[cell]
                    || Actor.findChar(cell) != null || Dungeon.level.traps.get(cell) != null) continue;
            mob.pos = cell;
            GameScene.add(mob);
            return true;
        }
        return false;
    }

    public static boolean placeMobAt(Mob mob,int cell) {
        if (!ready() || mob==null || Dungeon.level.locked || !Dungeon.level.insideMap(cell)
                || !Dungeon.hero.fieldOfView[cell] || !Dungeon.level.passable[cell]
                || Dungeon.level.avoid[cell] || Dungeon.level.pit[cell] || Actor.findChar(cell)!=null
                || Dungeon.level.traps.get(cell)!=null) return false;
        mob.pos=cell;
        GameScene.add(mob);
        return true;
    }

    public static boolean goToFloor(int depth) {
        // Never bypass a sealed boss fight or use RETURN while time is rewinding.
        if (!ready() || Dungeon.level.locked || depth < 1 || depth > 25
                || (Dungeon.branch == 0 && depth == Dungeon.depth)) return false;
        Level.beforeTransition();
        InterlevelScene.returnDepth = depth;
        InterlevelScene.returnBranch = 0;
        InterlevelScene.returnPos = -1;
        InterlevelScene.mode = InterlevelScene.Mode.RETURN;
        Game.switchScene(InterlevelScene.class);
        return true;
    }
}
