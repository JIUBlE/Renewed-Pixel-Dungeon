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
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicLong;

public final class SeedVaultReference {
    private static final AtomicLong lastProgress = new AtomicLong(System.nanoTime());
    private static volatile long currentSeed;
    private static volatile String phase = "startup";
    private static volatile Thread generationThread;
    private static void progress(long seed,String step){
        currentSeed=seed;phase=step;lastProgress.set(System.nanoTime());
        generationThread=Thread.currentThread();
    }
    private static RegularLevel regular(int depth){
        return depth<5?new SewerLevel():depth<10?new PrisonLevel():depth<15?new CavesLevel():new CityLevel();
    }
    private static Map<String,Integer> counts(Iterable<Item> items){
        Map<String,Integer> result=new HashMap<>();
        for(Item i:items)result.merge(SeedNaturalReference.fields(i),i.quantity(),Integer::sum);
        return result;
    }
    private static void run(Path output,Path scratch,long start,int count,int physical)throws Exception{
        new Game(null,null);Game.version="R5-vault";Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("renewed-vault-reference"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);Dungeon.daily=false;Dungeon.customSeedText="";
        Files.createDirectories(output.toAbsolutePath().getParent());int actual=0;
        try(BufferedWriter out=Files.newBufferedWriter(output)){
            out.write("seed\tdepth\titems\n");
            for(long seed=start;seed<start+count;seed++){
                if((seed-start)%100==0)System.out.println("VAULT_PROGRESS seed="+seed+" offset="+(seed-start)+"/"+count);
                progress(seed,"main/plan");SeedNaturalReference.fresh(seed);Imp.Quest.rewardOptions.clear();
                int d;
                for(d=1;d<=19;d++){
                    if(d%5==0)continue;
                    Dungeon.depth=d;Dungeon.generatedLevels.add(d);Statistics.deepestFloor=d;
                    try(Generator.ContentScope scope=Generator.openContentDeck()){
                        regular(d).auditContentSources((source,ordinal,large,before,after,loot,extra)->{});
                        scope.commit();
                    }
                    if(!Imp.Quest.rewardOptions.isEmpty())break;
                }
                if(d>19)throw new AssertionError("missing Imp "+seed);
                Dungeon.depth=d;Dungeon.branch=1;
                progress(seed,"vault plan");List<Item> planned=new VaultLevel().auditGuaranteedContent();
                out.write(seed+"\t"+d+"\t"+SeedSourceReference.items(planned)+"\n");
                if(seed-start<physical){
                    Map<String,Integer> expected=counts(planned);
                    progress(seed,"physical vault build");Level level=Dungeon.newLevel();ArrayList<Item> items=new ArrayList<>();
                    for(Heap heap:level.heaps.valueList())items.addAll(heap.items);
                    Map<String,Integer> obtained=counts(items);
                    if(!expected.equals(obtained)){
                        Map<String,Integer> missing=new HashMap<>(expected);
                        obtained.forEach((k,v)->missing.merge(k,-v,Integer::sum));
                        missing.values().removeIf(v->v==0);
                        throw new AssertionError("Vault exact actual mismatch "+seed+" signed delta "+missing);
                    }
                    actual++;
                }
            }
        }
        System.out.println("VAULT_FULL_PHYSICAL start="+start+" seeds="+actual+" missing=0 extra=0 scope=all-initial-heaps");
    }
    public static void main(String[] args)throws Exception{
        Path output=Path.of(args[0]).toAbsolutePath();int count=Integer.parseInt(args[1]),physical=Integer.parseInt(args[2]);long start=args.length>3?Long.parseLong(args[3]):0;
        if(start<0||count<1||physical<0||physical>count||start+count>com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed.TOTAL_SEEDS)throw new IllegalArgumentException("invalid audit window");
        Path scratch=Files.createTempDirectory("renewed-vault-reference-");
        CountDownLatch done=new CountDownLatch(1);AtomicReference<Throwable> error=new AtomicReference<>();
        HeadlessApplicationConfiguration cfg=new HeadlessApplicationConfiguration();
        cfg.preferencesDirectory=scratch.resolve("prefs").toString()+"/";
        ScheduledExecutorService watchdog=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"vault-audit-watchdog");t.setDaemon(true);return t;});
        watchdog.scheduleAtFixedRate(()->{
            Thread t=generationThread;
            if(t!=null && done.getCount()>0 && System.nanoTime()-lastProgress.get()>TimeUnit.SECONDS.toNanos(10)){
                System.err.println("VAULT_STALL seed="+currentSeed+" phase="+phase);
                for(StackTraceElement e:t.getStackTrace())System.err.println("\tat "+e);
                Runtime.getRuntime().halt(2);
            }
        },10,2,TimeUnit.SECONDS);
        HeadlessApplication app=new HeadlessApplication(new ApplicationAdapter(){
            @Override public void create(){try{run(output,scratch,start,count,physical);}catch(Throwable t){error.set(t);}finally{done.countDown();Gdx.app.exit();}}
        },cfg);
        if(!done.await(25,TimeUnit.MINUTES)){app.exit();throw new AssertionError("vault reference timeout");}
        watchdog.shutdownNow();
        if(error.get()!=null)throw new AssertionError("vault reference failed",error.get());
    }
}
