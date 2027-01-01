package com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TemporalFragment;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.features.LevelTransition;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.StandardRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.entrance.EntranceRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.exit.ExitRoom;
import com.watabou.utils.Point;
import com.watabou.utils.Random;

import java.util.ArrayList;

/**
 * Adds original upgrade fragments after ordinary level generation has completed.
 * Called from Dungeon.newLevel only on the first generation of that floor.
 */
public final class ChronoflowFragments {
    private ChronoflowFragments() {}

    public static int placeOnNewFloor(RegularLevel level) {
        if (!ChronoflowManual.enabled() || !ChronoflowFragmentPlan.ordinaryMainFloor(Dungeon.depth, Dungeon.branch)
                || Dungeon.hero == null || Dungeon.level != null) return 0;

        Hero hero = Dungeon.hero;
        ChronoflowPocketWatch watch = hero.belongings.getItem(ChronoflowPocketWatch.class);
        if (watch == null || watch.level() >= ChronoflowRules.MAX_LEVEL) return 0;

        // The run owns the budget: dropping/transmuting an item cannot reset
        // it. Keep the old item field for migration/upgrade-transfer accounting.
        Dungeon.LimitedDrops budget = Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS;
        int used = Math.max(budget.count, Math.max(watch.fragmentsGenerated(), watch.level()));
        used = Math.max(0, Math.min(ChronoflowRules.MAX_FRAGMENTS, used));
        budget.count = used;
        watch.syncFragmentBudget(used);
        int desired = ChronoflowFragmentPlan.drops(Dungeon.seed, Dungeon.depth, Dungeon.branch,
                true, watch.level(), used);
        if (desired == 0) return 0;

        java.util.Random local = ChronoflowFragmentPlan.placementRandom(Dungeon.seed, Dungeon.depth);
        int placed = 0;
        long[] gameplayRng = Random.captureState();
        try {
            ArrayList<Integer> ordinary = candidates(level, false);
            ArrayList<Integer> secret = candidates(level, true);
            for (int i=0; i<desired; i++) {
                ChronoflowRules.FragmentPlacement kind = ChronoflowRules.fragmentPlacement(local.nextInt(100));
                ArrayList<Integer> cells = kind == ChronoflowRules.FragmentPlacement.SECRET_ROOM ? secret : ordinary;
                if (cells.isEmpty()) {
                    // No eligible secret room / tile: use ordinary accessible
                    // ground. Never insert into a keyed or special reward.
                    cells = ordinary;
                    kind = ChronoflowRules.FragmentPlacement.ORDINARY_ROOM;
                }
                if (cells.isEmpty()) break;
                int cell = cells.remove(local.nextInt(cells.size()));
                TemporalFragment fragment = new TemporalFragment();
                fragment.ensureIdentity();
                Heap heap = level.drop(fragment, cell);
                if (level.heaps.get(cell) != heap || !heap.items.contains(fragment)) continue;
                // New unlocked chest, on an empty cell; existing loot and
                // chest/lock/key relationships are untouched.
                if (kind == ChronoflowRules.FragmentPlacement.CHEST) heap.type = Heap.Type.CHEST;
                if (!watch.noteFragmentGenerated())
                    throw new IllegalStateException("Chronoflow fragment budget changed during generation");
                budget.count++;
                placed++;
            }
        } finally {
            Random.restoreState(gameplayRng);
        }
        return placed;
    }

    private static ArrayList<Integer> candidates(RegularLevel level, boolean secret) {
        ArrayList<Integer> cells = new ArrayList<>();
        // Scan ascending cell order; never shuffle the game's room list.
        for (int cell=0; cell<level.length(); cell++) {
            if (!level.passable[cell] || level.solid[cell] || level.avoid[cell] || level.pit[cell]
                    || level.heaps.get(cell) != null || level.traps.get(cell) != null
                    || level.plants.get(cell) != null || level.findMob(cell) != null) continue;
            Point point = level.cellToPoint(cell);
            boolean transitionCell = false;
            // Level.getTransition(int) uses the global live Dungeon.level;
            // generation occurs before that reference is assigned.
            for (LevelTransition transition : level.transitions) {
                if (transition.inside(point)) { transitionCell = true; break; }
            }
            if (transitionCell) continue;
            int tile = level.map[cell];
            // No alteration of base terrain, no traps, no special pedestals.
            if (tile != Terrain.EMPTY && tile != Terrain.EMPTY_DECO && tile != Terrain.GRASS
                    && tile != Terrain.WATER) continue;
            Room room = level.room(cell);
            if (secret) {
                if (!(room instanceof SecretRoom)) continue;
            } else if (!(room instanceof StandardRoom) || room instanceof EntranceRoom || room instanceof ExitRoom) {
                continue;
            }
            if (room.inside(point) && room.canPlaceItem(point, level)) cells.add(cell);
        }
        return cells;
    }
}
