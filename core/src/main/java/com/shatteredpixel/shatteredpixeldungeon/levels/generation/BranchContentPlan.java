/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon.levels.generation;

import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import java.util.ArrayList;
import java.util.List;

/** The food supply of the mining branch is independent of geometry and drops. */
public final class BranchContentPlan {
    private static final long MINE_FOOD=0x4d494e45464f4f35L,STEP=0x9e3779b97f4a7c15L;
    private BranchContentPlan(){}
    public static List<Item> miningFood(long floorSeed,int count){
        if(count<1||count>2)throw new IllegalArgumentException("mining food count");
        ArrayList<Item> food=new ArrayList<>(count);
        for(int i=0;i<count;i++){
            food.add(FloorContentPlan.inStream(floorSeed^MINE_FOOD^(STEP*(i+1L)),
                    ()->Generator.randomUsingDefaults(Generator.Category.FOOD)));
        }
        return food;
    }
}
