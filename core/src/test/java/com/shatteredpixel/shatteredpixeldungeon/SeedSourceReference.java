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
public final class SeedSourceReference {
    private static String cards(float[] weights) {
        StringJoiner j=new StringJoiner(",");
        for(float f:weights) {
            if (f<0 || f!=(int)f) throw new AssertionError("unexpected noninteger card weight "+f);
            j.add(Integer.toString((int)f));
        }
        return j.toString();
    }
    private static String deck(RunDeck d,long seed) {
        StringBuilder s=new StringBuilder(d.first?"1:":"0:").append(cards(d.categories()));
        for(Generator.Category c:Generator.Category.values()) {
            if(c.defaultProbs==null) continue;
            RunDeck.Cards a=d.cards(c.ordinal());
            if(a.seed==null || a.seed!=SeedContentStreams.deckSeed(seed,c.ordinal()))
                throw new AssertionError("unexpected deck seed "+c);
            s.append(';').append(c.ordinal()).append(':').append(a.alternate?1:0)
                    .append(':').append(a.drawn).append(':').append(cards(a.weights()));
        }
        return s.toString();
    }
    private static String items(List<Item> items) {
        if(items==null)return "?";
        StringJoiner out=new StringJoiner(";");
        for(Item i:items)
            out.add(SeedNaturalReference.fields(i).replace('\t',',')+","+i.quantity());
        return out.toString();
    }
    private static void run(Path output,Path scratch,int count) throws Exception {
        new Game(null,null);
        Game.version="4.0.4-Renewed-v5-source-audit";Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("renewed-source-reference"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);
        Files.createDirectories(output.toAbsolutePath().getParent());
        int[] records={0};
        try(BufferedWriter w=Files.newBufferedWriter(output,StandardCharsets.UTF_8)) {
            w.write("seed\tdepth\tlarge\tsource\tordinal\tbefore\tafter\titems\textra\n");
            for(long seed=0;seed<count;seed++) {
                final long current=seed;
                SeedNaturalReference.fresh(seed);
                for(int depth=1;depth<=4;depth++) {
                    final int floor=depth;
                    Dungeon.depth=depth;
                    Dungeon.generatedLevels.add(depth);
                    Statistics.deepestFloor=depth;
                    try(Generator.ContentScope scope=Generator.openContentDeck()) {
                        new SewerLevel().auditContentSources((source,ordinal,large,before,after,loot,extra)->{
                            try {
                                w.write(current+"\t"+floor+"\t"+(large?1:0)+"\t"+source+"\t"+ordinal+"\t"+
                                        deck(before,current)+"\t"+deck(after,current)+"\t"+items(loot)+"\t"+extra+"\n");
                                records[0]++;
                            } catch(IOException e) { throw new UncheckedIOException(e); }
                        });
                        scope.commit();
                    }
                }
            }
        }
        System.out.println("SOURCE_REFERENCE seeds="+count+" consecutive_floors="+(count*4)+" sources="+records[0]);
    }
    public static void main(String[] args) throws Exception {
        Path output=Path.of(args[0]).toAbsolutePath();
        int count=Integer.parseInt(args[1]);
        if(count<1||count>10000) throw new IllegalArgumentException("count");
        Path scratch=Files.createTempDirectory("renewed-source-reference-");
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
