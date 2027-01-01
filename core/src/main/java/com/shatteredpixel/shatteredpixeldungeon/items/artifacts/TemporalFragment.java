package com.shatteredpixel.shatteredpixeldungeon.items.artifacts;

import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowFragmentLedger;
import com.watabou.utils.Bundle;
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
    private long fragmentId;
    public long ensureIdentity() {
        if (fragmentId == 0) fragmentId = ChronoflowFragmentLedger.allocate();
        return fragmentId;
    }

    @Override public void storeInBundle(Bundle bundle) {
        super.storeInBundle(bundle);
        bundle.put("chronoflow_fragment_id", ensureIdentity());
    }

    @Override public void restoreFromBundle(Bundle bundle) {
        super.restoreFromBundle(bundle);
        fragmentId = bundle.getLong("chronoflow_fragment_id");
        if (fragmentId < 0) fragmentId = 0;
        ChronoflowFragmentLedger.observe(fragmentId);
    }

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
            GLog.p(Messages.get(this, "no_watch"));
            return false;
        }
        // An absorbed identity cannot upgrade twice, even if a stale copy
        // somehow survives world reconstruction.
        if (!ChronoflowFragmentLedger.consume(ensureIdentity())) {
            hero.spendAndNext(pickupDelay());
            return true;
        }
        if (!watch.absorbFragment()) {
            GLog.p(Messages.get(this, "maxlevel"));
        } else {
            Catalog.countUse(watch.getClass());
            GLog.p(Messages.get(this, "levelup"));
            Sample.INSTANCE.play(Assets.Sounds.DEWDROP);
            GameScene.pickUp(this, pos);
        }
        Catalog.setSeen(getClass());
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
