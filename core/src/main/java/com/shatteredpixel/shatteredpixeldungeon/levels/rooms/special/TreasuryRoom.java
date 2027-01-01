/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2026 Evan Debenham
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.keys.IronKey;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.MimicTooth;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.TrinketCatalyst;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.painters.Painter;
import com.watabou.utils.Random;

public class TreasuryRoom extends SpecialRoom {
	private Heap.Type plannedHeapType;
	private int plannedMainCount;
    private java.util.List<java.util.List<Item>> plannedMimics;

    @Override
    public java.util.List<Item> auditCarrierExtras() {
        java.util.ArrayList<Item> extras = new java.util.ArrayList<>();
        if (plannedMimics != null) for (java.util.List<Item> carrier : plannedMimics)
            if (carrier != null) extras.addAll(carrier.subList(1, carrier.size()));
        return extras;
    }

	@Override
	protected java.util.List<Item> generateContent(Level level) {
		plannedHeapType = Random.Int(2) == 0 ? Heap.Type.CHEST : Heap.Type.HEAP;
		plannedMainCount = Random.IntRange(2, 3);
		java.util.ArrayList<Item> items = new java.util.ArrayList<>();
		for (int i = 0; i < plannedMainCount; i++){
			Item item = level.findPrizeItem(TrinketCatalyst.class);
			items.add(item == null ? new Gold().random() : item);
		}
		if (Dungeon.generationVersion >= 3) {
            plannedMimics = new java.util.ArrayList<>();
            for (Item item : items) {
                plannedMimics.add(plannedHeapType == Heap.Type.CHEST && Dungeon.depth > 1
                        && Random.Float() < 1/5f*MimicTooth.mimicChanceMultiplier()
                        ? Mimic.planContents(Mimic.class,item) : null);
            }
        }
        if (plannedHeapType == Heap.Type.HEAP)
			for (int i = 0; i < 6; i++) items.add(new Gold(Random.IntRange(5, 12)));
		return items;
	}


	public void paint( Level level ) {
		
		Painter.fill( level, this, Terrain.WALL );
		Painter.fill( level, this, 1, Terrain.EMPTY );
		
		Painter.set( level, center(), Terrain.STATUE );
		
		Heap.Type heapType = plannedContent() == null ? (Random.Int( 2 ) == 0 ? Heap.Type.CHEST : Heap.Type.HEAP) : plannedHeapType;
		
		int n = plannedContent() == null ? Random.IntRange( 2, 3 ) : plannedMainCount;
		float mimicChance = 1/5f * MimicTooth.mimicChanceMultiplier();
		for (int i=0; i < n; i++) {
			Item item = plannedContent() == null ? level.findPrizeItem(TrinketCatalyst.class) : plannedContent().get(i);
			if (item == null) item = new Gold().random();

			int pos;
			do {
				pos = level.pointToCell(random());
			} while (level.map[pos] != Terrain.EMPTY || level.heaps.get( pos ) != null || level.findMob(pos) != null);
			if (plannedMimics != null ? plannedMimics.get(i) != null :
                    heapType == Heap.Type.CHEST && Dungeon.depth > 1 && Random.Float() < mimicChance){
                if (plannedMimics != null) level.mobs.add(Mimic.spawnPlanned(pos,Mimic.class,plannedMimics.get(i)));
                else level.mobs.add(Mimic.spawnAt(pos, item));
			} else {
				level.drop( item, pos ).type = heapType;
			}
		}
		
		if (heapType == Heap.Type.HEAP) {
			for (int i=0; i < 6; i++) {
				int pos;
				do {
					pos = level.pointToCell(random());
				} while (level.map[pos] != Terrain.EMPTY);
				level.drop( plannedContent() == null ? new Gold( Random.IntRange( 5, 12 ) ) : plannedContent().get(n+i), pos );
			}
		}
		
		entrance().set( Door.Type.LOCKED );
		spawnAuxiliaryContent(level);
	}

	@Override
	protected java.util.List<com.shatteredpixel.shatteredpixeldungeon.items.Item> auxiliaryContent() {
		return java.util.Arrays.asList(new IronKey( Dungeon.depth ));
	}
}

