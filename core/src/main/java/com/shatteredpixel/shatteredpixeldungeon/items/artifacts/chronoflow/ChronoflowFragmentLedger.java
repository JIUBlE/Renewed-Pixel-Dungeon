package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TemporalFragment;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.watabou.utils.Bundle;

import java.util.HashSet;

/** Run-owned permanent absorption ledger, deliberately excluded from world checkpoints. */
public final class ChronoflowFragmentLedger {
    private static final String KEY = "chronoflow_fragment_ledger";
    private static final HashSet<Long> absorbed = new HashSet<>();
    private static long nextId = 1;

    private ChronoflowFragmentLedger() {}

    public static void reset() {
        absorbed.clear();
        nextId = 1;
    }

    public static long allocate() {
        if (nextId == Long.MAX_VALUE) throw new IllegalStateException("Fragment identity exhausted");
        return nextId++;
    }

    public static void observe(long id) {
        if (id > 0 && id < Long.MAX_VALUE) nextId = Math.max(nextId, id + 1);
    }

    public static boolean consumed(long id) { return id > 0 && absorbed.contains(id); }

    public static boolean consume(long id) {
        if (id <= 0) throw new IllegalArgumentException("Missing fragment identity");
        observe(id);
        return absorbed.add(id);
    }

    public static void store(Bundle run) {
        Bundle data = new Bundle();
        data.put("next", nextId);
        long[] ids = new long[absorbed.size()];
        int i = 0;
        for (long id : absorbed) ids[i++] = id;
        java.util.Arrays.sort(ids);
        data.put("absorbed", ids);
        run.put(KEY, data);
    }

    public static void load(Bundle run) {
        reset();
        Bundle data = run.getBundle(KEY);
        if (data.isNull()) return;
        nextId = Math.max(1L, data.getLong("next"));
        long[] ids = data.getLongArray("absorbed");
        if (ids != null) for (long id : ids) if (id > 0) consume(id);
    }

    /** Give legacy untagged fragments a stable identity before serialization. */
    public static void identify(Level level) {
        if (level != null) for (Heap heap : level.heaps.valueList())
            for (Item item : heap.items)
                if (item instanceof TemporalFragment) ((TemporalFragment)item).ensureIdentity();
        if (Dungeon.droppedItems != null) for (int depth : Dungeon.droppedItems.keyArray())
            for (Item item : Dungeon.droppedItems.get(depth))
                if (item instanceof TemporalFragment) ((TemporalFragment)item).ensureIdentity();
    }

    /** During reconstruction, remove absorbed fragments from historical heaps
     * without touching any other item sharing a heap. No live sprites exist yet. */
    public static void reconcile(Level level) {
        if (level != null) {
            for (Heap heap : new java.util.ArrayList<>(level.heaps.valueList())) {
                boolean removed = heap.items.removeIf(item -> item instanceof TemporalFragment
                        && consumed(((TemporalFragment)item).ensureIdentity()));
                if (removed && heap.items.isEmpty()) level.heaps.remove(heap.pos);
            }
        }
        if (Dungeon.droppedItems != null) {
            for (int depth : Dungeon.droppedItems.keyArray()) {
                Dungeon.droppedItems.get(depth).removeIf(item -> item instanceof TemporalFragment
                        && consumed(((TemporalFragment)item).ensureIdentity()));
            }
        }
    }
}
