/*
 * Renewed Pixel Dungeon. GPL-3.0-or-later.
 */
package com.shatteredpixel.shatteredpixeldungeon.levels.generation;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.GoldenMimic;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.MimicTooth;
import com.watabou.utils.Random;
import java.util.Collections;
import java.util.List;

/** V3: resolve natural-drop container and all carrier rewards before geometry. */
public final class NaturalContainerPlan {
    private static final long DOMAIN = 0x434F4E5441494E33L; // CONTAIN3
    private static final long STEP = 0x9E3779B97F4A7C15L;
    public final Heap.Type heap;
    public final Class<? extends Mimic> carrier;
    public final List<Item> items;

    private NaturalContainerPlan(Heap.Type heap, Class<? extends Mimic> carrier, List<Item> items) {
        this.heap = heap; this.carrier = carrier; this.items = items;
    }

    private static NaturalContainerPlan mimic(Class<? extends Mimic> carrier, Item item) {
        return new NaturalContainerPlan(null, carrier, Mimic.planContents(carrier, item));
    }

    public static NaturalContainerPlan prepare(long floorSeed, int ordinal, int depth, Item item) {
        if (item == null) return null;
        return FloorContentPlan.inStream(floorSeed ^ DOMAIN ^ (STEP*(ordinal+1L)), () -> {
            Heap.Type type;
            switch (Random.Int(20)) {
                case 0: type = Heap.Type.SKELETON; break;
                case 1: case 2: case 3: case 4:
                    if (Random.Float() < (MimicTooth.mimicChanceMultiplier()-1f)/4f)
                        return mimic(Mimic.class,item);
                    type=Heap.Type.CHEST; break;
                case 5:
                    if (depth>1) return mimic(Mimic.class,item);
                    type=Heap.Type.CHEST; break;
                default: type=Heap.Type.HEAP; break;
            }
            if ((item instanceof Artifact && Random.Int(2)==0)
                    || (item.isUpgradable() && Random.Int(4-item.level())==0)) {
                if (depth>1 && Random.Float() < 0.1f*MimicTooth.mimicChanceMultiplier())
                    return mimic(GoldenMimic.class,item);
                type=Heap.Type.LOCKED_CHEST;
            }
            return new NaturalContainerPlan(type,null,Collections.singletonList(item));
        });
    }
}
