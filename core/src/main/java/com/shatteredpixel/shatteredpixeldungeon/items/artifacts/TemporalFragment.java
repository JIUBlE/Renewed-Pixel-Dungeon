package com.shatteredpixel.shatteredpixeldungeon.items.artifacts;

import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.items.bags.Bag;
import com.watabou.noosa.audio.Sample;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSpriteSheet;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;

/**
 * A ground-only consumable: immediately upgrades a held watch on pickup.
 * No inventory entry, no generic upgrade scroll use.
 */
public class TemporalFragment extends Item {
    {
        image = ItemSpriteSheet.TEMPORAL_FRAGMENT;
        dropsDownHeap = true;
    }

    /** Even generic collection paths cannot add a fragment to a bag. */
    @Override
    public boolean collect(Bag bag) { return false; }

    @Override
    public boolean doPickUp(Hero hero, int pos) {
        ChronoflowPocketWatch watch = hero.belongings.getItem(ChronoflowPocketWatch.class);
        if (watch == null) {
            GLog.w(Messages.get(this, "no_watch"));
            return false;
        }
        if (!watch.absorbFragment()) {
            GLog.i(Messages.get(this, "maxlevel"));
        } else {
            GLog.i(Messages.get(this, "levelup"));
            Sample.INSTANCE.play(Assets.Sounds.DEWDROP);
            GameScene.pickUp(this, pos);
        }
        Statistics.itemTypesDiscovered.add(getClass());
        hero.spendAndNext(pickupDelay());
        return true;
    }

    @Override
    public boolean isUpgradable() {
        return false;
    }

    @Override
    public boolean isIdentified() {
        return true;
    }

    @Override
    public int value() {
        return 0;
    }
}
