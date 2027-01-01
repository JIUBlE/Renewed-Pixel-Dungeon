/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.headless.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.Imp;
import com.shatteredpixel.shatteredpixeldungeon.items.*;
import com.shatteredpixel.shatteredpixeldungeon.levels.*;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.GameSettings;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Confirms that actual built ordinary floors consume the same content decks
 * and contain the planned catalog item quantities, not just the same RNG draws.
 * This is a presence check, NOT a claim that geography/conditional extras match.
 * Quest offer effects, gold, and non-catalog key/meta/geometry items are excluded
 * from this supplementary presence check; the separate source audit checks
 * their planned fields whenever a prepaint plan exists. */
public final class SeedPhysicalPlacementReference {
    private static final Set<String> classes=new HashSet<>();
    static {
        for(Generator.Category cat:Generator.Category.values())
            for(Class<?> c:cat.classes) if(!c.getSimpleName().equals("Gold")) classes.add(c.getName());
    }
    private static RegularLevel floor(int d) {
        if(d<5)return new SewerLevel();
        if(d<10)return new PrisonLevel();
        if(d<15)return new CavesLevel();
        if(d<20)return new CityLevel();
        return new HallsLevel();
    }
    private static void fresh(long seed) {
        SeedNaturalReference.fresh(seed);
        Imp.Quest.rewardOptions.clear();
    }
    private static String key(String type,int level,int cursed) {
        return type+"|"+level+"|"+cursed;
    }
    private static void add(Map<String,Integer> out,Item i) {
        String type=i.getClass().getName();
        if(classes.contains(type))out.merge(key(type,i.level(),i.cursed?1:0),i.quantity(),Integer::sum);
    }
    private static void run(Path scratch,long start,int count) throws Exception {
        new Game(null,null);
        Game.version="4.0.4-Renewed-v5-physical-audit";Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("renewed-v5-physical"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);
        long floors=0,planned=0,matched=0,missing=0,extra=0,deckDiff=0,failedSeeds=0;
        Map<String,Long> extraClasses=new TreeMap<>();
        for(long seed=start;seed<start+count;seed++){
            fresh(seed);
            Map<Integer,RunDeck> decks=new LinkedHashMap<>();
            Map<Integer,Map<String,Integer>> plans=new LinkedHashMap<>();
            for(int d=1;d<=24;d++){
                if(d%5==0)continue;
                Dungeon.depth=d;Dungeon.generatedLevels.add(d);Statistics.deepestFloor=d;
                Map<String,Integer> expected=new HashMap<>();
                try(Generator.ContentScope scope=Generator.openContentDeck()){
                    floor(d).auditContentSources((source,ordinal,large,before,after,loot,tag)->{
                        if(loot==null||source.equals("Supply")||source.equals("Natural")||source.equals("PlantsRoom"))return;
                        for(Item i:loot)if(i!=null)add(expected,i);
                    });scope.commit();
                }
                decks.put(d,Generator.inspectContentDeck());plans.put(d,expected);
            }
            fresh(seed);
            Set<Item> offers=Collections.newSetFromMap(new IdentityHashMap<>());
            boolean failed=false;
            for(int d:decks.keySet()){
                Dungeon.depth=d;Level built=Dungeon.newLevel();floors++;
                if(!decks.get(d).equals(Generator.inspectContentDeck())){
                    if(deckDiff<12)System.out.println("PHYSICAL_DECK_MISMATCH seed="+seed+" floor="+d);
                    deckDiff++;failed=true;
                }
                Map<String,Integer> actual=new HashMap<>();
                for(String row:SeedManifestReference.inventory(built,offers)){
                    String[] f=row.split("\\t",-1);
                    if(classes.contains(f[2]))actual.merge(key(f[2],Integer.parseInt(f[3]),Integer.parseInt(f[5])),Integer.parseInt(f[4]),Integer::sum);
                }
                for(Map.Entry<String,Integer> e:plans.get(d).entrySet()){
                    int n=e.getValue(),got=actual.getOrDefault(e.getKey(),0);planned+=n;matched+=Math.min(n,got);
                    if(got<n){
                        if(missing<12)System.out.println("PHYSICAL_MISSING seed="+seed+" floor="+d+" item="+e.getKey()+" planned="+n+" actual="+got);
                        missing+=n-got;failed=true;
                    }
                    if(got>n)actual.put(e.getKey(),got-n);else actual.remove(e.getKey());
                }
                for(Map.Entry<String,Integer> residual:actual.entrySet()){
                    int n=residual.getValue();extra+=n;
                    String name=residual.getKey().split("\\|",2)[0];
                    extraClasses.merge(name,(long)n,Long::sum);
                }
            }
            if(failed)failedSeeds++;
        }
        System.out.printf(Locale.ROOT,"PHYSICAL_PLACEMENT seeds=%d actual_floors=%d planned_units=%d matched_units=%d missing_units=%d additional_units=%d deck_diff_floors=%d failed_seeds=%d%n",
                count,floors,planned,matched,missing,extra,deckDiff,failedSeeds);
        for(Map.Entry<String,Long> entry:extraClasses.entrySet())System.out.println("PHYSICAL_EXTRA_CLASS type="+entry.getKey()+" units="+entry.getValue());
        if(missing!=0||extra!=0||deckDiff!=0||failedSeeds!=0)throw new AssertionError("physical presence/deck mismatch");
    }
    public static void main(String[] args) throws Exception {
        long start=Long.parseLong(args[0]);int count=Integer.parseInt(args[1]);
        if(start<0||count<1||count>10000)throw new IllegalArgumentException("window");
        Path scratch=Files.createTempDirectory("renewed-physical-reference-");
        CountDownLatch done=new CountDownLatch(1);AtomicReference<Throwable> error=new AtomicReference<>();
        HeadlessApplicationConfiguration cfg=new HeadlessApplicationConfiguration();
        cfg.preferencesDirectory=scratch.resolve("prefs").toString()+"/";
        HeadlessApplication app=new HeadlessApplication(new ApplicationAdapter(){
            @Override public void create(){
                try{run(scratch,start,count);}catch(Throwable t){error.set(t);}
                finally{done.countDown();Gdx.app.exit();}
            }
        },cfg);
        if(!done.await(40,TimeUnit.MINUTES)){app.exit();throw new AssertionError("actual floor fixture timeout");}
        if(error.get()!=null)throw new AssertionError("physical fixture failed",error.get());
    }
}
