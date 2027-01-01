package com.shatteredpixel.shatteredpixeldungeon;

import com.badlogic.gdx.*;
import com.badlogic.gdx.backends.headless.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.blobs.SacrificialFire;
import com.shatteredpixel.shatteredpixeldungeon.items.*;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.Armor;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.Weapon;
import com.shatteredpixel.shatteredpixeldungeon.levels.*;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.ImpShopRoom;
import com.watabou.noosa.Game;
import com.watabou.utils.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

/** Canonical actual-world baseline oracle for later Rust item-by-item comparison.
 * Main ordinary floors only, no player actions and no challenge/trinket changes.
 * Physical containers are captured rather than guessed from Generator requests.
 */
public final class SeedManifestReference {
    private static String type(Object o) { return o == null ? "-" : o.getClass().getName(); }
    private static String effect(Item i) {
        if (i instanceof Weapon) return type(((Weapon)i).enchantment);
        if (i instanceof Armor) return type(((Armor)i).glyph);
        return "-";
    }

    private static void item(List<String> records, String source, String group, Item i, String fx) {
        if (i == null) return;
        records.add(source+"\t"+group+"\t"+i.getClass().getName()+"\t"+i.level()+"\t"+i.quantity()+"\t"+(i.cursed?1:0)+"\t"+(fx==null?effect(i):fx));
    }

    private static String where(Level l, int cell) {
        if (l instanceof RegularLevel) {
            Room r=((RegularLevel)l).room(cell);
            if (r!=null) return r.getClass().getSimpleName();
        }
        return "-";
    }

    private static void newOffer(List<String> out, Set<Item> seen, String task, Item i, String fx) {
        if (i!=null && seen.add(i)) item(out,"quest",task,i,fx);
    }

    private static List<String> inventory(Level l, Set<Item> seenOffers) {
        List<String> out=new ArrayList<>();
        for (Heap h:l.heaps.valueList()) {
            for(Item i:h.items) item(out,"heap:"+h.type.name(),where(l,h.pos),i,null);
        }
        for(Mob mob:l.mobs) {
            if(mob instanceof Mimic) {
                Mimic m=(Mimic)mob;
                if(m.items!=null) for(Item i:m.items) item(out,"mimic:"+m.getClass().getSimpleName(),where(l,m.pos),i,null);
            }
            if(mob instanceof Statue) item(out,"statue",where(l,mob.pos),((Statue)mob).weapon(),null);
            if(mob instanceof ArmoredStatue) item(out,"statue",where(l,mob.pos),((ArmoredStatue)mob).armor(),null);
        }
        if(l.blobs.get(SacrificialFire.class) instanceof SacrificialFire) {
            item(out,"room:conditional","SacrificialFire",((SacrificialFire)l.blobs.get(SacrificialFire.class)).contentPrize(),null);
        }
        if(l instanceof RegularLevel) for(Room r:((RegularLevel)l).rooms()) {
            if(r instanceof ImpShopRoom) for(Item i:((ImpShopRoom)r).contentStock()) item(out,"shop:conditional","ImpShopRoom",i,null);
        }
        newOffer(out,seenOffers,"Ghost",Ghost.Quest.weapon,type(Ghost.Quest.enchant));
        newOffer(out,seenOffers,"Ghost",Ghost.Quest.armor,type(Ghost.Quest.glyph));
        newOffer(out,seenOffers,"Wandmaker",Wandmaker.Quest.wand1,null);
        newOffer(out,seenOffers,"Wandmaker",Wandmaker.Quest.wand2,null);
        if(Blacksmith.Quest.smithRewards!=null) for(Item i:Blacksmith.Quest.smithRewards) {
            String fx=i instanceof Weapon?type(Blacksmith.Quest.smithEnchant):i instanceof Armor?type(Blacksmith.Quest.smithGlyph):null;
            newOffer(out,seenOffers,"Blacksmith",i,fx);
        }
        if(Imp.Quest.rewardOptions!=null) for(Item i:Imp.Quest.rewardOptions)
            newOffer(out,seenOffers,"Imp",i,null);
        Collections.sort(out);
        return out;
    }

    /** A separate content-only signature. Ordinary room names describe where
     * a heap landed, not which item was generated. Preserve named special-room,
     * shop and quest sources. Raw physical manifests still use exact room names.
     * Tutorial journals use an unseeded/meta-progress RNG and are not seed-search loot;
     * retain them in the raw manifest, but not in the seeded-content signature. */
    private static List<String> contentSignature(Level level,List<String> items) {
        Set<String> ordinary=new HashSet<>();
        if(level instanceof RegularLevel) for(Room r:((RegularLevel)level).rooms())
            if(r instanceof com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.StandardRoom)
                ordinary.add(r.getClass().getSimpleName());
        List<String> stable=new ArrayList<>();
        for(String row:items) {
            String[] fields=row.split("\t",-1);
            if(fields[2].equals("com.shatteredpixel.shatteredpixeldungeon.items.journal.GuidePage") ||
                    fields[2].equals("com.shatteredpixel.shatteredpixeldungeon.items.journal.Guidebook"))
                continue;
            if((fields[0].startsWith("heap:")||fields[0].startsWith("mimic:"))&&ordinary.contains(fields[1]))
                fields[1]="ordinary-placement";
            stable.add(String.join("\t",fields));
        }
        Collections.sort(stable);
        return stable;
    }

    private static void fresh(long seed, int version) {
        Dungeon.level=null;
        Dungeon.seed=seed;
        GamesInProgress.selectedClass=HeroClass.WARRIOR;
        Dungeon.init();
        Dungeon.generationVersion=version;
        // Imp reset in prior versions leaves stale reward objects after a previous run.
        Imp.Quest.rewardOptions.clear();
    }

    private static RegularLevel ordinaryFloor(int d) {
        if (d < 5) return new SewerLevel();
        if (d < 10) return new PrisonLevel();
        if (d < 15) return new CavesLevel();
        if (d < 20) return new CityLevel();
        return new HallsLevel();
    }

    /** Disposable Java run, no layout. Followed by an independent full real-world run.
     * This diagnostic does not claim that item attributes/positions match just because
     * the content card states match; those are separate verification stages.
     */
    private static boolean audit(long seed) {
        int art=Generator.Category.ARTIFACT.ordinal();
        fresh(seed, ArtifactReservations.VERSION);
        Generator.initializeContentDeck();
        RunDeck initial=Generator.inspectContentDeck();
        Map<Integer,RunDeck> preview=new LinkedHashMap<>();
        long start=System.nanoTime();
        for(int d=1;d<=24;d++) {
            if(d%5==0) continue;
            Dungeon.depth=d;
            Dungeon.generatedLevels.add(d);
            Statistics.deepestFloor=d;
            RegularLevel l=ordinaryFloor(d);
            try(Generator.ContentScope scope=Generator.openContentDeck()) {
                l.auditContentOnly();
                scope.commit();
            }
            preview.put(d,Generator.inspectContentDeck());
        }
        long previewNanos=System.nanoTime()-start;
        ArtifactReservations plan=ArtifactReservations.fromPreview(initial.cards(art),preview.get(24).cards(art));
        fresh(seed, ArtifactReservations.VERSION);
        Generator.initializeContentDeck();
        start=System.nanoTime();
        int deckMismatch=0, artifactMismatch=0;
        Set<String> categories=new TreeSet<>();
        Map<Integer,List<String>> worldItems=new LinkedHashMap<>();
        Map<Integer,List<String>> worldContent=new LinkedHashMap<>();
        Set<Item> offers=Collections.newSetFromMap(new IdentityHashMap<>());
        for(int d:preview.keySet()) {
            Dungeon.depth=d;
            Level built=Dungeon.newLevel();
            worldItems.put(d,inventory(built,offers));
            worldContent.put(d,contentSignature(built,worldItems.get(d)));
            RunDeck expected=preview.get(d), actual=Generator.inspectContentDeck();
            if(!expected.equals(actual)) {
                deckMismatch++;
                if(!expected.cards(art).equals(actual.cards(art))) artifactMismatch++;
                for(Generator.Category c:Generator.Category.values())
                    if(!expected.cards(c.ordinal()).equals(actual.cards(c.ordinal()))) categories.add(c.name());
                if(!Arrays.equals(expected.categories(),actual.categories())) categories.add("GENERAL");
            }
        }
        long worldNanos=System.nanoTime()-start;
        System.out.printf(Locale.ROOT,"CONTENT_AUDIT seed=%d floors=%d deckDiff=%d artifactDiff=%d categories=%s previewMs=%.3f worldMs=%.3f%n",
                seed,preview.size(),deckMismatch,artifactMismatch,categories,previewNanos/1e6,worldNanos/1e6);
        if(deckMismatch!=0) {
            System.out.println("RESERVATION_NOT_CERTIFIED seed="+seed+"; preview and world differ");
            return false;
        }
        // With an admitted mask, artificially exhaust the gameplay artifact pool
        // before the first real floor and add independent runtime draws throughout.
        fresh(seed, ArtifactReservations.VERSION);
        Generator.initializeReservedContentDeck(plan);
        Set<Class<?>> runtime=new HashSet<>();
        offers=Collections.newSetFromMap(new IdentityHashMap<>());
        Item i;
        while((i=Generator.randomArtifact())!=null) {
            if(!runtime.add(i.getClass())) throw new AssertionError("duplicate runtime artifact");
        }
        int placementDiff=0;
        for(int d:preview.keySet()) {
            Dungeon.depth=d;
            Generator.random(Generator.Category.WAND);
            Generator.random(Generator.Category.SCROLL);
            Level built=Dungeon.newLevel();
            List<String> expectedItems=worldItems.get(d), actualItems=inventory(built,offers);
            if(!expectedItems.equals(actualItems)) {
                List<String> actualContent=contentSignature(built,actualItems);
                if(worldContent.get(d).equals(actualContent)) {
                    placementDiff++;
                    System.out.println("NON_SEED_PLACEMENT_OR_GUIDE_DIFF seed="+seed+" floor="+d+" (seeded content identical)");
                } else {
                List<String> lacking=new ArrayList<>(worldContent.get(d)), surplus=new ArrayList<>();
                for(String row:actualContent) if(!lacking.remove(row)) surplus.add(row);
                System.out.println("MANIFEST_DIFF seed="+seed+" floor="+d);
                for(String row:lacking) System.out.println("EXPECTED_ONLY "+row);
                for(String row:surplus) System.out.println("ACTUAL_ONLY "+row);
                return false;
                }
            }
            if(!preview.get(d).equals(Generator.inspectContentDeck()))
                throw new AssertionError("reserved content diverged at "+seed+"/"+d);
            Bundle save=new Bundle();
            Generator.storeInBundle(save);
            Generator.restoreFromBundle(save);
            if(!preview.get(d).equals(Generator.inspectContentDeck()))
                throw new AssertionError("reserved content save diverged at "+seed+"/"+d);
            if(Generator.randomArtifact()!=null)
                throw new AssertionError("exhausted gameplay pool revived");
        }
        System.out.println("PASS: RESERVED_CONTENT seed="+seed+" protected all 20 ordinary-floor card states and content signatures; placementDiff="+placementDiff);
        return true;
    }

    private static void run(Path scratch, Path output, long start, int count, int auditCount) throws Exception {
        new Game(null,null);
        Game.version="4.0.4-Renewed-experiment"; Game.versionCode=937;
        GameSettings.set(Gdx.app.getPreferences("seed-manifest-reference"));
        FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute,scratch.resolve("saves").toString()+"/");
        SPDSettings.challenges(0);
        Files.createDirectories(output.toAbsolutePath().getParent());
        try(BufferedWriter w=Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            w.write("generation\tseed\thero\tchallenges\tfloor\tsource\tgroup\titem\tlevel\tqty\tcursed\tfx\n");
            for(long seed=start;seed<start+count;seed++) {
                fresh(seed, RunDeck.VERSION);
                Generator.initializeContentDeck();
                Set<Item> seenOffers=Collections.newSetFromMap(new IdentityHashMap<>());
                for(int d=1;d<=24;d++) {
                    if (d%5==0) continue;
                    Dungeon.depth=d;
                    Level l=Dungeon.newLevel();
                    for(String row:inventory(l,seenOffers)) w.write("3\t"+seed+"\tWARRIOR\t0\t"+d+"\t"+row+"\n");
                }
            }
        }
        System.out.println("Actual-world baseline manifest exported: "+count+" seeds x 20 main floors");
        // Separate audit; v3 manifest schema and reference remain unchanged.
        int passed=0;
        for(long seed=start;seed<start+auditCount;seed++) if(audit(seed)) passed++;
        System.out.println("CONTENT_AUDIT_TOTAL passed="+passed+" total="+auditCount);
        if(passed!=auditCount) throw new AssertionError("content audit has "+(auditCount-passed)+" non-certified content seeds");
    }

    public static void main(String[] args) throws Exception {
        if(args.length!=3 && args.length!=4) throw new IllegalArgumentException("output start count [auditCount]");
        Path output=Path.of(args[0]).toAbsolutePath();
        long start=Long.parseLong(args[1]); int count=Integer.parseInt(args[2]);
        int auditCount=args.length==4 ? Integer.parseInt(args[3]) : Math.min(count,4);
        if(start<0||count<1||count>10000||auditCount<0||auditCount>10000||start>5429503678976L-Math.max(count,auditCount)) throw new IllegalArgumentException("seed window");
        Path scratch=Files.createTempDirectory("renewed-seed-manifest-");
        CountDownLatch finished=new CountDownLatch(1);
        AtomicReference<Throwable> error=new AtomicReference<>();
        HeadlessApplicationConfiguration cfg=new HeadlessApplicationConfiguration();
        cfg.preferencesDirectory=scratch.resolve("prefs").toString()+"/";
        HeadlessApplication app=new HeadlessApplication(new ApplicationAdapter(){
            @Override public void create(){
                try { run(scratch,output,start,count,auditCount); }
                catch(Throwable t){error.set(t);}
                finally{finished.countDown();Gdx.app.exit();}
            }
        },cfg);
        if(!finished.await(90,TimeUnit.MINUTES)){ app.exit(); throw new AssertionError("manifest timeout"); }
        if(error.get()!=null)throw new AssertionError("manifest failed",error.get());
    }
}
