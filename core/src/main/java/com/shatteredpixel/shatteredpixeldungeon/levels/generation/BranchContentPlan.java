/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon.levels.generation;

import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import java.util.ArrayList;
import java.util.List;

/** The food supply of the mining branch is independent of geometry and drops. */
public final class BranchContentPlan {
    private static final long MINE_FOOD=0x4d494e45464f4f35L,STEP=0x9e3779b97f4a7c15L;
    private static final long VAULT_EQUIP=0x5641554c54455135L, VAULT_CONSUM=0x5641554c54434f35L,
            VAULT_FOOD=0x5641554c54464f35L, VAULT_ROOMS=0x5641554c54524f35L,
            VAULT_ENCOUNTER=0x5641554c54454e35L, VAULT_PUZZLE=0x5641554c54505535L;
    // Run-wide quest placement is independent of the main floor room sequence.
    // Uniformly choose among the same three valid floors as the old sequential roll.
    private static final long MINE_DEPTH=0x4252414e43484d35L, MINE_TYPE=0x4252414e43485435L,
            VAULT_DEPTH=0x4252414e43485635L;
    private BranchContentPlan(){}
    public static int miningDepth(long seed){
        return 12+FloorContentPlan.inStream(seed^MINE_DEPTH,()->com.watabou.utils.Random.Int(3));
    }
    public static int miningType(long seed){
        return 1+FloorContentPlan.inStream(seed^MINE_TYPE,()->com.watabou.utils.Random.Int(2));
    }
    public static int vaultDepth(long seed){
        return 17+FloorContentPlan.inStream(seed^VAULT_DEPTH,()->com.watabou.utils.Random.Int(3));
    }
    public static long vaultEquipmentSeed(long floorSeed,int tier,int cycle){
        return floorSeed^VAULT_EQUIP^(STEP*(1L+tier+4L*cycle));
    }
    public static long vaultConsumableSeed(long floorSeed,int tier,int cycle){
        return floorSeed^VAULT_CONSUM^(STEP*(1L+tier+4L*cycle));
    }
    public static long vaultRoomsSeed(long floorSeed){return floorSeed^VAULT_ROOMS;}
    public static long vaultEncounterSeed(long floorSeed){return floorSeed^VAULT_ENCOUNTER;}
    public static long vaultPuzzleSeed(long floorSeed){return floorSeed^VAULT_PUZZLE;}
    public static List<Item> vaultFood(long floorSeed){
        ArrayList<Item> food=new ArrayList<>(3);
        for(int i=0;i<3;i++)food.add(FloorContentPlan.inStream(floorSeed^VAULT_FOOD^(STEP*(i+1L)),
                ()->Generator.randomUsingDefaults(Generator.Category.FOOD)));
        return food;
    }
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
