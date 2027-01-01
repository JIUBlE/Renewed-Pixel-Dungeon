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

package com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard;

import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mimic;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.MimicTooth;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.levels.painters.Painter;
import com.watabou.utils.Random;

public class SuspiciousChestRoom extends StandardRoom {
    private java.util.List<Item> plannedMimic;

    @Override
    public java.util.List<Item> auditCarrierExtras() {
        return plannedMimic == null ? java.util.Collections.emptyList()
                : new java.util.ArrayList<>(plannedMimic.subList(1, plannedMimic.size()));
    }

	@Override
	protected java.util.List<Item> generateContent(Level level) {
		Item prize = level.findPrizeItem();
		Item item = prize == null ? new Gold().random() : prize;
        if (com.shatteredpixel.shatteredpixeldungeon.Dungeon.generationVersion >= 3 &&
                Random.Float() < 1/3f*MimicTooth.mimicChanceMultiplier())
            plannedMimic = Mimic.planContents(Mimic.class,item);
        return java.util.Collections.singletonList(item);
	}


	@Override
	public int minWidth() {
		return Math.max(5, super.minWidth());
	}

	@Override
	public int minHeight() {
		return Math.max(5, super.minHeight());
	}

	@Override
	public void paint(Level level) {
		Painter.fill( level, this, Terrain.WALL );
		Painter.fill( level, this, 1 , Terrain.EMPTY );

		for (Door door : connected.values()) {
			door.set( Door.Type.REGULAR );
		}

		Item i = plannedContent() != null ? plannedContent().get(0) : level.findPrizeItem();

		if ( i == null ){
			i = new Gold().random();
		}

		int center = level.pointToCell(center());

		Painter.set(level, center, Terrain.PEDESTAL);

		float mimicChance = 1/3f * MimicTooth.mimicChanceMultiplier();
		if (plannedContent() != null && com.shatteredpixel.shatteredpixeldungeon.Dungeon.generationVersion >= 3
                ? plannedMimic != null : Random.Float() < mimicChance) {
            if (plannedMimic != null) level.mobs.add(Mimic.spawnPlanned(center,Mimic.class,plannedMimic));
            else level.mobs.add(Mimic.spawnAt(center, i));
		} else {
			level.drop(i, center).type = Heap.Type.CHEST;
		}
	}
}

