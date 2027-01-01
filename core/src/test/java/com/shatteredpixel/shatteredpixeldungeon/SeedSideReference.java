/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon;
import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.headless.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Blacksmith;
import com.shatteredpixel.shatteredpixeldungeon.items.*;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.levels.*;
import com.shatteredpixel.shatteredpixeldungeon.levels.generation.BranchContentPlan;
import com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.GameSettings;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Independently derive Blacksmith entrance and mining food in the real game.
 * Then physically build a sample of mining and initial boss floors. */
public final class SeedSideReference {
    private static RegularLevel regular(int depth){
        return depth<5?new SewerLevel():depth<10?new PrisonLevel():new CavesLevel();
    }
    private static Map<String,Integer> food(Iterable<Item> items){
        Map<String,Integer> result=new HashMap<>();
        for(Item i:items)if(i instanceof Food)result.merge(i.getClass().getName(),i.quantity(),Integer::sum);
        return result;
    }
    private static List<Item> heaps(Level level){
        ArrayList<Item> out=new ArrayList<>();
        for(Heap heap:level.heaps.valueList())out.addAll(heap.items);
        return out;
    }
    private static void run(Path output,Path scratch,int count,int physical) throws Exception{
        new Game(null,null);Game.version="R5-side";Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("renewed-side-reference"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);Dungeon.daily=false;Dungeon.dailyReplay=false;
        for(long v:new long[]{0,1,12345,DungeonSeed.TOTAL_SEEDS-1}){
            String code=DungeonSeed.renewedSearchCode(v);
            if(DungeonSeed.convertFromText(code)!=v||!DungeonSeed.isRenewedSearchSeed(code))throw new AssertionError("tagged seed");
            SPDSettings.customSeed(code);Dungeon.initSeed();GamesInProgress.selectedClass=com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass.WARRIOR;Dungeon.init();
            if(Dungeon.seed!=v||Dungeon.generationVersion!=5)throw new AssertionError("R5 rules not selected");
            SPDSettings.customSeed(DungeonSeed.convertToCode(v));Dungeon.initSeed();Dungeon.init();
            if(Dungeon.seed!=v||Dungeon.generationVersion!=1)throw new AssertionError("legacy rules changed");
        }
        SPDSettings.customSeed("");Dungeon.customSeedText="";
        System.out.println("R5_SEED_TAG_PARITY boundary_cases=4 legacy_unchanged=true");
        Files.createDirectories(output.toAbsolutePath().getParent());
        int actual=0;
        try(BufferedWriter out=Files.newBufferedWriter(output)){
            out.write("seed\tdepth\ttype\titems\n");
            for(long seed=0;seed<count;seed++){
                SeedNaturalReference.fresh(seed);
                int d;
                for(d=1;d<=14;d++){
                    if(d%5==0)continue;
                    Dungeon.depth=d;Dungeon.generatedLevels.add(d);Statistics.deepestFloor=d;
                    try(Generator.ContentScope scope=Generator.openContentDeck()){
                        regular(d).auditContentSources((source,ordinal,large,before,after,loot,extra)->{});
                        scope.commit();
                    }
                    if(Blacksmith.Quest.Type()!=0)break;
                }
                int type=Blacksmith.Quest.Type();
                if(d>14||type<1||type>2)throw new AssertionError("missing smith "+seed);
                List<Item> planned=BranchContentPlan.miningFood(Dungeon.seedForDepth(d,1),type==Blacksmith.Quest.GNOLL?2:1);
                out.write(seed+"\t"+d+"\t"+type+"\t"+SeedSourceReference.items(planned)+"\n");
                if(seed<physical){
                    Dungeon.depth=d;Dungeon.branch=1;
                    Level built=Dungeon.newLevel();
                    if(!food(heaps(built)).equals(food(planned)))throw new AssertionError("mining physical food "+seed);
                    actual++;
                }
            }
        }
        System.out.println("MINING_PHYSICAL seeds="+actual+" mismatched=0");
        int bossFloors=0;
        for(long seed=0;seed<16;seed++){
            for(int d:new int[]{5,10,15,20,25,26}){
                SeedNaturalReference.fresh(seed);
                Dungeon.depth=d;Dungeon.branch=0;
                Level built=Dungeon.newLevel();
                List<Item> items=heaps(built);
                int key=0,amulet=0;
                for(Item i:items){
                    if(i.getClass().getSimpleName().equals("IronKey"))key+=i.quantity();
                    if(i.getClass().getSimpleName().equals("Amulet"))amulet+=i.quantity();
                }
                if(key!=(d==10?1:0)||amulet!=(d==26?1:0))throw new AssertionError("boss initial "+seed+"/"+d);
                bossFloors++;
            }
        }
        System.out.println("BOSS_INITIAL_PHYSICAL seeds=16 floors="+bossFloors+" mismatched=0");
    }
    public static void main(String[] args)throws Exception{
        Path output=Path.of(args[0]).toAbsolutePath();int count=Integer.parseInt(args[1]),physical=Integer.parseInt(args[2]);
        Path scratch=Files.createTempDirectory("renewed-side-reference-");CountDownLatch done=new CountDownLatch(1);
        AtomicReference<Throwable> error=new AtomicReference<>();HeadlessApplicationConfiguration cfg=new HeadlessApplicationConfiguration();
        cfg.preferencesDirectory=scratch.resolve("prefs").toString()+"/";
        HeadlessApplication app=new HeadlessApplication(new ApplicationAdapter(){
            @Override public void create(){try{run(output,scratch,count,physical);}catch(Throwable t){error.set(t);}finally{done.countDown();Gdx.app.exit();}}
        },cfg);
        if(!done.await(25,TimeUnit.MINUTES)){app.exit();throw new AssertionError("side reference timeout");}
        if(error.get()!=null)throw new AssertionError("side reference failed",error.get());
    }
}
