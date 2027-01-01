/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.headless.*;
import com.shatteredpixel.shatteredpixeldungeon.items.*;
import com.shatteredpixel.shatteredpixeldungeon.levels.*;
import com.shatteredpixel.shatteredpixeldungeon.levels.generation.SeedContentStreams;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.GameSettings;
import java.io.*;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Actual v5 source boundaries across consecutive floors. The before-state and
 * room identity are explicit inputs to this component test, not seed-only predictions. */
public final class SeedLayoutReference {
    private static RegularLevel floor(int d) {
        if(d<5)return new SewerLevel();
        if(d<10)return new PrisonLevel();
        if(d<15)return new CavesLevel();
        if(d<20)return new CityLevel();
        return new HallsLevel();
    }
    // The schedule checks guaranteed food allocation, not its class: food class
    // also depends on previous reward draws and is tested by the full source runner.
    private static String supplies(List<Item> items) {
        StringJoiner out=new StringJoiner(";");
        for(Item i:items) {
            String record=SeedNaturalReference.fields(i).replace('\t',',')+","+i.quantity();
            if(i instanceof com.shatteredpixel.shatteredpixeldungeon.items.food.Food)
                record="Food,0,0,-,0,1";
            out.add(record);
        }
        return out.toString();
    }
    private static void run(Path output,Path scratch,int count) throws Exception {
        new Game(null,null);
        Game.version="4.0.4-Renewed-v5-layout-audit";Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("renewed-layout-reference"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);
        Files.createDirectories(output.toAbsolutePath().getParent());
        int records=0;
        try(BufferedWriter w=Files.newBufferedWriter(output,StandardCharsets.UTF_8)) {
            w.write("seed\tdepth\tfeeling\tsupplies\trooms\n");
            for(long seed=0;seed<count;seed++) {
                SeedNaturalReference.fresh(seed);
                for(int depth=1;depth<=24;depth++) {
                    if(depth%5==0)continue;
                    Dungeon.depth=depth;
                    Dungeon.generatedLevels.add(depth);
                    Statistics.deepestFloor=depth;
                    RegularLevel level=floor(depth);
                    List<String> rooms=new ArrayList<>();
                    String[] supply={null};
                    try(Generator.ContentScope scope=Generator.openContentDeck()) {
                        level.auditContentSources((source,ordinal,large,before,after,loot,extra)->{
                            if(source.equals("Supply")) supply[0]=supplies(loot);
                            else if(ordinal>=0&&!source.equals("NaturalContainer")&&!source.equals("RoomAux")) rooms.add(source);
                        });
                        scope.commit();
                    }
                    if(supply[0]==null)throw new AssertionError("no supply snapshot");
                    w.write(seed+"\t"+depth+"\t"+level.feeling.name()+"\t"+supply[0]+"\t"+String.join(",",rooms)+"\n");
                    records++;
                }
            }
        }
        System.out.println("LAYOUT_REFERENCE seeds="+count+" floors="+records);
    }
    public static void main(String[] args) throws Exception {
        Path output=Path.of(args[0]).toAbsolutePath();
        int count=Integer.parseInt(args[1]);
        if(count<1||count>10000) throw new IllegalArgumentException("count");
        Path scratch=Files.createTempDirectory("renewed-layout-reference-");
        CountDownLatch done=new CountDownLatch(1);
        AtomicReference<Throwable> error=new AtomicReference<>();
        HeadlessApplicationConfiguration cfg=new HeadlessApplicationConfiguration();
        cfg.preferencesDirectory=scratch.resolve("prefs").toString()+"/";
        HeadlessApplication app=new HeadlessApplication(new ApplicationAdapter(){
            @Override public void create(){
                try{run(output,scratch,count);}catch(Throwable t){error.set(t);}
                finally{done.countDown();Gdx.app.exit();}
            }
        },cfg);
        if(!done.await(20,TimeUnit.MINUTES)){app.exit();throw new AssertionError("source fixture timeout");}
        if(error.get()!=null)throw new AssertionError("source fixture failed",error.get());
    }
}
