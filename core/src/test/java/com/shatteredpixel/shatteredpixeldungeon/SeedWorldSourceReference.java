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

/** All v5 prepaint source outputs, with only an end-of-floor deck checkpoint.
 * No initial state or room identities are used as inputs to the Rust predictor. */
public final class SeedWorldSourceReference {
    private static RegularLevel floor(int d) {
        if(d<5)return new SewerLevel();
        if(d<10)return new PrisonLevel();
        if(d<15)return new CavesLevel();
        if(d<20)return new CityLevel();
        return new HallsLevel();
    }
    private static void run(Path output,Path scratch,int count) throws Exception {
        new Game(null,null);
        Game.version="4.0.4-Renewed-v5-world-audit";Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("renewed-world-reference"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);
        Files.createDirectories(output.toAbsolutePath().getParent());
        long[] records={0};
        try(BufferedWriter w=Files.newBufferedWriter(output,StandardCharsets.UTF_8)) {
            w.write("seed\tdepth\tsource\tordinal\titems\textra\n");
            for(long seed=0;seed<count;seed++) {
                final long current=seed;
                SeedNaturalReference.fresh(seed);
                for(int depth=1;depth<=24;depth++) {
                    if(depth%5==0)continue;
                    final int d=depth;
                    Dungeon.depth=depth;
                    Dungeon.generatedLevels.add(depth);
                    Statistics.deepestFloor=depth;
                    RegularLevel level=floor(depth);
                    try(Generator.ContentScope scope=Generator.openContentDeck()) {
                        level.auditContentSources((source,ordinal,large,before,after,loot,extra)->{
                            try {
                                w.write(current+"\t"+d+"\t"+source+"\t"+ordinal+"\t"+SeedSourceReference.items(loot)+"\t"+extra+"\n");
                                records[0]++;
                            } catch(IOException e) { throw new UncheckedIOException(e); }
                        });
                        scope.commit();
                    }
                    w.write(current+"\t"+d+"\tDeck\t-1\t"+SeedSourceReference.deck(Generator.inspectContentDeck(),current)+"\t-\n");
                    records[0]++;
                }
            }
        }
        System.out.println("WORLD_SOURCE_REFERENCE seeds="+count+" regular_floors="+(count*20)+" source_and_deck_records="+records[0]);
    }
    public static void main(String[] args) throws Exception {
        Path output=Path.of(args[0]).toAbsolutePath();
        int count=Integer.parseInt(args[1]);
        if(count<1||count>10000) throw new IllegalArgumentException("count");
        Path scratch=Files.createTempDirectory("renewed-world-reference-");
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
