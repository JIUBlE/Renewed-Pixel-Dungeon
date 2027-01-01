package com.shatteredpixel.shatteredpixeldungeon;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.headless.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.items.*;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.levels.*;
import com.shatteredpixel.shatteredpixeldungeon.levels.generation.SeedContentStreams;
import com.watabou.noosa.Game;
import com.watabou.utils.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Real v5 first-floor natural values. No Rust code or generated predictions are used. */
public final class SeedNaturalReference {
    private static String effect(Item item) {
        Object fx=item instanceof Armor ? ((Armor)item).glyph : item instanceof Weapon ? ((Weapon)item).enchantment : null;
        return fx==null?"-":fx.getClass().getSimpleName();
    }
    private static String type(Item i) {
        String name=i.getClass().getName();
        return name.substring(name.lastIndexOf('.')+1);
    }
    private static String fields(Item i) {
        return type(i)+"\t"+i.level()+"\t"+(i.cursed?1:0)+"\t"+effect(i)+"\t"+(i instanceof Gold?i.quantity():0);
    }
    private static void fresh(long seed) {
        Dungeon.level=null;
        Dungeon.seed=seed;
        GamesInProgress.selectedClass=HeroClass.WARRIOR;
        Dungeon.init();
        Dungeon.generationVersion=SeedContentStreams.VERSION;
        Generator.initializeContentDeck();
    }
    private static String writeRow(Item i) {
        for(Generator.Category cat:Generator.Category.values()) {
            for(int slot=0;slot<cat.classes.length;slot++) if(cat.classes[slot]==i.getClass())
                return cat.ordinal()+"\t"+slot+"\t"+fields(i);
        }
        throw new AssertionError("unmapped natural item: "+i.getClass());
    }
    private static void verifyPlaced(long seed,List<Item> expected) {
        fresh(seed);
        Level l=Dungeon.newLevel();
        List<String> objects=new ArrayList<>();
        int gold=0;
        for(Heap h:l.heaps.valueList()) for(Item i:h.items) {
            if(i instanceof Gold) gold+=i.quantity();
            else objects.add(fields(i));
        }
        for(Item i:expected) {
            if(i instanceof Gold) gold-=i.quantity();
            else if(!objects.remove(fields(i))) throw new AssertionError("natural item missing in real floor "+seed+": "+fields(i));
        }
        if(gold<0) throw new AssertionError("natural gold missing "+seed);
    }
    private static void run(Path output,Path scratch,int count) throws Exception {
        new Game(null,null);
        Game.version="4.0.4-Renewed-v5-experiment";Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("renewed-natural-reference"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);
        Files.createDirectories(output.toAbsolutePath().getParent());
        int rows=0;
        try(BufferedWriter w=Files.newBufferedWriter(output,StandardCharsets.UTF_8)) {
            w.write("seed\tordinal\tcategory\tslot\tname\tlevel\tcursed\teffect\tgold\n");
            for(long seed=0;seed<count;seed++) {
                fresh(seed);
                Dungeon.generatedLevels.add(1);
                Statistics.deepestFloor=1;
                List<Item> planned;
                try(Generator.ContentScope scope=Generator.openContentDeck()) {
                    planned=new SewerLevel().auditContentOnly();
                    scope.commit();
                }
                for(int i=0;i<planned.size();i++){
                    w.write(seed+"\t"+i+"\t"+writeRow(planned.get(i))+"\n");
                    rows++;
                }
                if(seed<64) verifyPlaced(seed,planned);
            }
        }
        System.out.println("NATURAL_REFERENCE records="+rows+" seeds="+count+" actual_built_floors="+Math.min(count,64));
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=2) throw new IllegalArgumentException("output count");
        Path output=Path.of(args[0]).toAbsolutePath();
        int count=Integer.parseInt(args[1]);
        if(count<1||count>10000) throw new IllegalArgumentException("count");
        Path scratch=Files.createTempDirectory("renewed-natural-reference-");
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
        if(!done.await(20,TimeUnit.MINUTES)){app.exit();throw new AssertionError("natural fixture timeout");}
        if(error.get()!=null)throw new AssertionError("natural fixture failed",error.get());
    }
}
