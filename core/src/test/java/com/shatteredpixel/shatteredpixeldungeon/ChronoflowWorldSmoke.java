package com.shatteredpixel.shatteredpixeldungeon;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.headless.HeadlessApplication;
import com.badlogic.gdx.backends.headless.HeadlessApplicationConfiguration;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Poison;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.items.Heap;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.levels.generation.NaturalLootPlan;
import com.shatteredpixel.shatteredpixeldungeon.items.Gold;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.ChronoflowPocketWatch;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.TemporalFragment;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowFragmentPlan;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowFragmentLedger;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.secret.SecretRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.StandardRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.entrance.EntranceRoom;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.standard.exit.ExitRoom;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowHistory;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowTransaction;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.utils.RenewedTestMode;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.GameSettings;
import com.watabou.utils.Random;
import com.watabou.utils.Bundle;
import com.watabou.utils.SparseArray;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Base64;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Actual game-model round trip, not a mock transaction. Uses an original empty
 * test room and a disposable run, without a graphical scene, actor thread,
 * gameplay callbacks or any existing save. Failures propagate to Gradle.
 */
public final class ChronoflowWorldSmoke {
    private static int checks;
    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        checks++;
    }

    /** Public because the real Bundle deserializer reconstructs the fixture. */
    public static final class TestLevel extends Level {
        public TestLevel() {}
        @Override protected boolean build() {
            setSize(9, 9);
            for (int y=1; y<8; y++) for (int x=1; x<8; x++) map[y*9+x] = Terrain.EMPTY;
            return true;
        }
        @Override protected void createMobs() {}
        @Override protected void createItems() {}

        void prepare() {
            build();
            mobs = new HashSet<>();
            heaps = new SparseArray<>();
            blobs = new HashMap<>();
            plants = new SparseArray<>();
            traps = new SparseArray<>();
            transitions = new ArrayList<>();
            customTiles = new ArrayList<>();
            customTerrain = new ArrayList<>();
            customWalls = new ArrayList<>();
            buildFlagMaps();
            cleanWalls();
        }
    }

    private static ChronoflowPocketWatch equippedWatch() {
        return (ChronoflowPocketWatch) Dungeon.hero.belongings.artifact;
    }

    private static Map<String, String> saveFiles(Path dir) throws Exception {
        Map<String, String> contents = new HashMap<>();
        if (java.nio.file.Files.exists(dir)) {
            try (java.util.stream.Stream<Path> paths = java.nio.file.Files.walk(dir)) {
                for (Path p : (Iterable<Path>) paths.filter(java.nio.file.Files::isRegularFile)::iterator) {
                    contents.put(dir.relativize(p).toString(), Base64.getEncoder().encodeToString(java.nio.file.Files.readAllBytes(p)));
                }
            }
        }
        return contents;
    }

    private static void run(Path scratch) throws Exception {
        // Instantiate only the Game singleton for static helpers; do not create
        // a real GL scene or run the Game application listener.
        new Game(null, null);
        Game.version = "4.0.4-Workshop.1";
        Game.versionCode = 937; // upstream v4.0.4
        GameSettings.set(Gdx.app.getPreferences("chronoflow-smoke"));
        FileUtils.setDefaultFileProperties(Files.FileType.Absolute, scratch.resolve("saves").toString() + "/");
        // The tester bit is persistent in INDEV settings but is not a gameplay challenge,
        // and cannot enable tools in a release, daily, ordinary or R5 game.
        check(Challenges.activeChallenges(Challenges.TEST_MODE | Challenges.NO_FOOD) == 1,
                "test bit excluded from ordinary challenge count");
        check(RenewedTestMode.enabled(true, Challenges.TEST_MODE, false, 1),
                "explicit INDEV test run enables tools");
        check(!RenewedTestMode.enabled(true, 0, false, 1), "ordinary INDEV run is not a test run");
        check(!RenewedTestMode.enabled(false, Challenges.TEST_MODE, false, 1), "release disallows test tools");
        check(!RenewedTestMode.enabled(true, Challenges.TEST_MODE, true, 1), "daily rejects test tools");
        check(!RenewedTestMode.enabled(true, Challenges.TEST_MODE, false, 5), "R5 rejects test tools");
        Game.version = "4.0.4-Renewed.1-INDEV";
        SPDSettings.challenges(Challenges.TEST_MODE | Challenges.NO_FOOD);
        check((SPDSettings.challenges() & Challenges.TEST_MODE) != 0, "INDEV test selection persists");
        Game.version = "4.0.4-Renewed.1";
        check((SPDSettings.challenges() & Challenges.TEST_MODE) == 0, "release masks test selection");
        SPDSettings.challenges(0);
        Dungeon.seed = 123456789L;
        GamesInProgress.selectedClass = HeroClass.WARRIOR;
        Dungeon.init();
        check(Dungeon.generationVersion == NaturalLootPlan.VERSION, "new run selects content-first generation");

        TestLevel level = new TestLevel();
        level.prepare();
        Dungeon.level = level;
        Hero hero = Dungeon.hero;
        hero.pos = 40;
        hero.HP = 17;
        hero.exp = 2;
        hero.ready = true;
        level.visited[40] = true;
        level.heroFOV[40] = true;
        hero.fieldOfView = level.heroFOV;
        Dungeon.gold = 20;

        // Equip actual game objects without consuming a turn or opening UI.
        if (hero.belongings.weapon != null) hero.belongings.weapon.activate(hero);
        if (hero.belongings.armor != null) hero.belongings.armor.activate(hero);
        ChronoflowPocketWatch watch = new ChronoflowPocketWatch();
        hero.belongings.artifact = watch;
        watch.activate(hero);
        watch.syncFragmentBudget(3);
        Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count = 3;
        Heap fragmentHeap = new Heap();
        fragmentHeap.pos = 43;
        TemporalFragment absorbed = new TemporalFragment();
        long absorbedId = absorbed.ensureIdentity();
        fragmentHeap.items.add(absorbed);
        level.heaps.put(43, fragmentHeap);
        Heap mixed = new Heap();
        mixed.pos = 44;
        TemporalFragment unabsorbed = new TemporalFragment();
        long unabsorbedId = unabsorbed.ensureIdentity();
        mixed.items.add(absorbed); // deliberately stale duplicate identity with ordinary loot
        mixed.items.add(unabsorbed);
        mixed.items.add(new Gold().quantity(7));
        level.heaps.put(44, mixed);

        Rat rat = new Rat();
        rat.pos = 41;
        rat.HP = 6;
        level.mobs.add(rat);
        Heap heap = new Heap();
        heap.pos = 42;
        heap.items.add(new Gold().quantity(13));
        level.heaps.put(42, heap);

        Actor.init();
        level.addRespawner();
        int heroId = hero.id(), ratId = rat.id();
        int buffId = hero.buff(ChronoflowPocketWatch.WatchRecharge.class).id();
        int hungerId = hero.buff(Hunger.class).id();
        int originalActors = Actor.all().size();
        int originalItems = hero.belongings.backpack.items.size();
        float respawnCooldown = level.chronoflowRespawner().cooldown();

        Map<String, String> priorFiles = saveFiles(scratch.resolve("saves"));
        Dungeon.ChronoflowWorld world = new Dungeon.ChronoflowWorld();
        check(world.readyToRestore(), "detached world is ready to restore");
        Random.pushGenerator(888);
        long[] rngState = Random.captureState();
        byte[] bytes = world.capture();
        check(bytes.length > 0, "actual Bundle checkpoint produced");
        check(java.util.Arrays.equals(rngState, Random.captureState()), "capture preserves RNG");
        int expectedRandom = Random.Int();
        Random.restoreState(rngState);

        ChronoflowHistory history = new ChronoflowHistory();
        ChronoflowHistory.Frame frame = history.append(Dungeon.ChronoflowWorld.time(), bytes);

        // Simulate completed actions at model level, not combat/render callbacks.
        hero.HP = 3;
        hero.pos = 49;
        hero.exp = 7;
        Dungeon.gold += 13;
        level.heaps.remove(42);
        level.heaps.remove(43);
        check(ChronoflowFragmentLedger.consume(absorbedId) && watch.absorbFragment(),
                "actual watch model absorbs one permanent level");
        check(!ChronoflowFragmentLedger.consume(absorbedId), "same fragment identity cannot be absorbed twice");
        mixed.items.remove(absorbed);
        Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count = 4;
        watch.syncFragmentBudget(4);
        watch.cursedKnown = true;
        level.mobs.remove(rat);
        Actor.remove(rat);
        level.map[42] = Terrain.WATER;
        level.visited[49] = true;
        hero.belongings.backpack.items.add(new PotionOfHealing());
        Buff.affect(hero, Poison.class).set(3);
        Random.Int(); Random.Int();
        int presentActors = Actor.all().size();

        // Deliberately fail AFTER reconstructing the target: recover the
        // present from the real Bundle backup, including an item-owned buff.
        ChronoflowTransaction.Result failed = ChronoflowTransaction.rewind(history, frame, world, () -> {
            equippedWatch().consumeChronoflowCharge(100);
            throw new IllegalStateException("intentional cost callback failure");
        });
        check(failed == ChronoflowTransaction.Result.RESTORE_FAILED_RECOVERED, "real failed rewind recovers present");
        check(Dungeon.hero != hero && Dungeon.hero.HP == 3 && Dungeon.hero.pos == 49 && Dungeon.hero.exp == 7,
                "present hero reconstructed");
        check(Dungeon.gold == 33 && Dungeon.level.heaps.get(42) == null, "present pickup retained on failure");
        check(Actor.findById(ratId) == null && Dungeon.level.mobs.isEmpty(), "present slain mob stays absent on failure");
        check(Dungeon.hero.buff(Poison.class) != null, "present poison retained on failure");
        check(Actor.all().size() == presentActors, "present scheduler recovered");
        check(equippedWatch().chargePercent() == 100 && history.contains(frame), "failure leaves charge and anchor intact");
        check(equippedWatch().level() == 1 && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count == 4
                && Dungeon.level.heaps.get(43) == null, "failed rollback preserves present fragment/level/budget");

        ChronoflowTransaction.Result result = ChronoflowTransaction.rewind(history, frame, world,
                () -> equippedWatch().consumeChronoflowCharge(100));
        check(result == ChronoflowTransaction.Result.SUCCESS, "real world rewind succeeds");
        check(Dungeon.generationVersion == NaturalLootPlan.VERSION, "rewind retains run generation version");
        check(Dungeon.hero.id() == heroId && Dungeon.hero.HP == 17 && Dungeon.hero.pos == 40 && Dungeon.hero.exp == 2,
                "hero identity/stats/position restored");
        check(Dungeon.gold == 20, "gold restored");
        check(Dungeon.hero.belongings.backpack.items.size() == originalItems, "gained backpack item removed");
        check(Dungeon.level.heaps.get(42) != null && Dungeon.level.heaps.get(42).items.getFirst().quantity() == 13,
                "ground heap restored");
        check(Actor.findById(ratId) instanceof Rat && ((Rat)Actor.findById(ratId)).HP == 6
                && ((Rat)Actor.findById(ratId)).pos == 41 && Dungeon.level.mobs.size() == 1, "monster restored with original identity");
        check(Dungeon.level.map[42] == Terrain.EMPTY && !Dungeon.level.visited[49], "terrain and exploration restored");
        check(Dungeon.hero.buff(Poison.class) == null && Dungeon.hero.buff(Hunger.class).id() == hungerId, "buffs restored");
        check(Dungeon.hero.buff(ChronoflowPocketWatch.WatchRecharge.class).id() == buffId, "item-owned passive restored");
        check(Actor.all().size() == originalActors
                && Dungeon.level.chronoflowRespawner().cooldown() == respawnCooldown, "actor graph and respawner timer restored");
        check(Random.Int() == expectedRandom, "same next gameplay RNG result");
        check(equippedWatch() != watch && equippedWatch().chargePercent() == 0, "only reconstructed watch pays full cost");
        check(equippedWatch().level() == 1 && equippedWatch().fragmentsGenerated() == 4
                && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count == 4
                && Dungeon.level.heaps.get(43) == null && equippedWatch().cursedKnown
                && Dungeon.hero.belongings.getItem(TemporalFragment.class) == null,
                "permanent watch level, known state, budget and absorbed-fragment removal survive rewind");
        Heap restoredMixed = Dungeon.level.heaps.get(44);
        check(restoredMixed.size() == 2 && restoredMixed.peek() instanceof TemporalFragment
                && ((TemporalFragment)restoredMixed.peek()).ensureIdentity() == unabsorbedId
                && restoredMixed.items.getLast() instanceof Gold && restoredMixed.items.getLast().quantity() == 7,
                "absorbed identity pruned from mixed heap without removing unabsorbed fragment or ordinary gold");
        check(ChronoflowFragmentLedger.consumed(absorbedId)
                && !ChronoflowFragmentLedger.consumed(unabsorbedId),
                "absorption ledger distinguishes permanent consumption from ordinary reconstruction");
        Bundle diskLedger = new Bundle();
        ChronoflowFragmentLedger.store(diskLedger);
        ChronoflowFragmentLedger.reset();
        ChronoflowFragmentLedger.load(diskLedger);
        check(ChronoflowFragmentLedger.consumed(absorbedId) && !ChronoflowFragmentLedger.consumed(unabsorbedId)
                && ChronoflowFragmentLedger.allocate() > unabsorbedId,
                "disk ledger round-trip retains consumption and never reuses fragment identity");
        check(Dungeon.hero.ready && !history.contains(frame), "input boundary and discarded anchor");
        check(priorFiles.equals(saveFiles(scratch.resolve("saves"))), "no save files written by rewind");
        System.out.println("PASS: " + checks + " real Dungeon world round-trip checks");
        testArtifactRegistration();
        testContentFirstNaturalLoot();
        testNaturalFragments();
        testV2Rooms();
        testV3DeckIsolation();
    }

    private static java.util.List<String> drawWithoutMap(long seed, int layoutCalls) {
        Dungeon.level = null;
        Dungeon.seed = seed;
        GamesInProgress.selectedClass = HeroClass.WARRIOR;
        Dungeon.init();
        Random.pushGenerator(8675309L);
        try {
            for (int i = 0; i < layoutCalls; i++) Random.Int();
            java.util.List<String> result = new ArrayList<>();
            for (Item item : NaturalLootPlan.draw(Dungeon.seedCurDepth(), false, Generator::random)) {
                result.add(item == null ? "null" : item.getClass().getName() + ":" +
                        item.level() + ":" + item.cursed + ":" + item.quantity());
            }
            return result;
        } finally {
            Random.popGenerator();
        }
    }

    private static void testContentFirstNaturalLoot() {
        for (long seed : new long[]{0, 1, 123456789, 20270101}) {
            check(drawWithoutMap(seed, 0).equals(drawWithoutMap(seed, 10000)),
                    "real Generator produces matching natural content without layout for seed " + seed);
        }
        java.util.HashSet<Class<?>> generated = new java.util.HashSet<>();
        for (Artifact artifact : NaturalLootPlan.draw(Dungeon.seedCurDepth(), false, Generator::randomArtifact)) {
            check(artifact != null && generated.add(artifact.getClass()),
                    "planned artifacts are claimed exactly once in the shared deck");
            check(!Generator.removeArtifact(artifact.getClass()),
                    "room/monster generators cannot claim a planned artifact again");
        }
    }

    private static void testArtifactRegistration() {
        check(!com.watabou.utils.DeviceCompat.isDebug(), "normal build gameplay, no debug version");
        check(Catalog.ARTIFACTS.items().contains(ChronoflowPocketWatch.class),
                "watch is in the ordinary artifact catalog");
        check(Catalog.MISC_CONSUMABLES.items().contains(TemporalFragment.class),
                "fragment is in the ordinary consumable catalog");
        Bundle old = new Bundle();
        Generator.storeInBundle(old);
        float[] deck = new float[13]; // every old artifact exhausted
        old.put("artifact_probs", deck);
        Generator.restoreFromBundle(old);
        Artifact only = Generator.randomArtifact();
        check(only instanceof ChronoflowPocketWatch && only.level()==0,
                "legacy deck preserves exhausted artifacts and adds one normal +0 watch");
        check(((ChronoflowPocketWatch) only).chargePercent()==100,
                "naturally generated watch begins with negotiated initial charge");
        check(Generator.randomArtifact()==null, "legacy deck permits no duplicate watch");
        Bundle legacy = new Bundle();
        Generator.storeInBundle(legacy);
        float[] preKey = new float[12];
        legacy.put("artifact_probs", preKey);
        Generator.restoreFromBundle(legacy);
        Bundle migrated = new Bundle();
        Generator.storeInBundle(migrated);
        float[] state = migrated.getFloatArray("artifact_probs");
        check(state.length==14 && state[9]==1f && state[13]==1f,
                "pre-key save migration retains upstream key insertion and appends watch");
        Generator.fullReset();
        Bundle fresh = new Bundle();
        Generator.storeInBundle(fresh);
        state = fresh.getFloatArray("artifact_probs");
        check(state.length==14 && state[13]==1f && state[2]==0f && state[5]==0f,
                "watch weight 1 and class-exclusive artifact weights preserved");
        java.util.HashSet<Class<?>> found = new java.util.HashSet<>();
        int watches=0;
        for (Artifact item; (item=Generator.randomArtifact()) != null;) {
            check(found.add(item.getClass()), "ordinary artifact pool contains unique class");
            if (item instanceof ChronoflowPocketWatch) watches++;
        }
        check(watches==1 && found.size()==12, "ordinary pool includes one watch and eleven original random artifacts");
        Generator.fullReset();
    }

    private static int fragmentCount(Level level) {
        int count=0;
        for (Heap h : level.heaps.valueList()) {
            for (com.shatteredpixel.shatteredpixeldungeon.items.Item i : h.items) {
                if (!(i instanceof TemporalFragment)) continue;
                count++;
                int cell=h.pos;
                check(h.size() == 1 && (h.type == Heap.Type.HEAP || h.type == Heap.Type.CHEST),
                        "fragment owns a new free ground heap or unlocked chest");
                check(level instanceof RegularLevel && level.passable[cell] && !level.pit[cell]
                        && !level.avoid[cell] && !level.solid[cell] && level.traps.get(cell)==null
                        && level.plants.get(cell)==null && level.transitions.stream().noneMatch(t -> t.inside(level.cellToPoint(cell)))
                        && level.findMob(cell)==null, "natural fragment on safe free floor cell");
                Room room=((RegularLevel)level).room(cell);
                check(room instanceof SecretRoom || (room instanceof StandardRoom
                        && !(room instanceof EntranceRoom) && !(room instanceof ExitRoom)),
                        "natural fragment appears only in eligible room interiors");
                if (h.type == Heap.Type.CHEST) check(room instanceof StandardRoom, "fragment chest is ordinary and unlocked");
            }
        }
        return count;
    }

    /** Generate real seeded game levels with the new hook, not mock plans. */
    private static void testNaturalFragments() throws Exception {
        int oldChecks=checks;
        Dungeon.level=null;
        Dungeon.seed=20270101L;
        GamesInProgress.selectedClass=HeroClass.WARRIOR;
        Dungeon.init();
        check(Dungeon.hero.belongings.getItem(ChronoflowPocketWatch.class)==null,
                "normal new game begins without a watch");
        Dungeon.depth=1;
        Level first=Dungeon.newLevel();
        check(fragmentCount(first)==0 && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count==0,
                "real first floor before acquisition contains no fragments");
        ChronoflowPocketWatch watch=new ChronoflowPocketWatch();
        check(watch.identify().collect(), "fixture acquires original watch in actual backpack");
        check(!new TemporalFragment().collect(Dungeon.hero.belongings.backpack),
                "generic Bag collection refuses ground-only fragment");
        // Repeated newLevel calls for old depths cannot seed additional fragments.
        Level repeated=Dungeon.newLevel();
        check(fragmentCount(repeated)==0 && Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count==0,
                "previously generated floor cannot receive retroactive fragment placement");
        int total=0;
        for (int depth=2;depth<=24;depth++) {
            if (!ChronoflowFragmentPlan.ordinaryMainFloor(depth,0)) continue;
            Dungeon.depth=depth;
            int expected=ChronoflowFragmentPlan.drops(Dungeon.seed,depth,0,true,watch.level(),total);
            Level level=Dungeon.newLevel();
            int actual=fragmentCount(level);
            check(actual==expected, "real seeded floor "+depth+" follows scheduled/catch-up count "+expected);
            total+=actual;
            check(total==Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS.count && watch.fragmentsGenerated()==total
                    && total<=10, "world and item budget agree after floor "+depth);
        }
        check(total==10, "real ordinary-floor generation reaches but never exceeds ten fragments");
        for (int level=1;level<=10;level++)
            check(watch.absorbFragment() && watch.level()==level, "actual artifact absorbs level "+level);
        check(!watch.absorbFragment() && watch.level()==10, "max artifact never reaches +11");
        System.out.println("PASS: "+(checks-oldChecks)+" actual seeded fragment generation and level-up checks");
    }

    private static final class PlannedCrypt extends com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.CryptRoom {
        Item reward() { return plannedContent().get(0); }
    }

    private static void testV2Rooms() {
        int start = checks;
        Dungeon.level = null;
        Dungeon.seed = 20270101L;
        GamesInProgress.selectedClass = HeroClass.WARRIOR;
        Dungeon.init();
        Dungeon.generationVersion = com.shatteredpixel.shatteredpixeldungeon.levels.generation.FloorContentPlan.VERSION;
        TestLevel fixture = new TestLevel();
        fixture.prepare();
        Dungeon.level = fixture;
        PlannedCrypt room = new PlannedCrypt();
        room.prepareContent(fixture, 1234L); // before any room coordinates are assigned
        Item reward = room.reward();
        check(reward != null, "crypt reward selected before geometry");
        room.set(1, 1, 7, 7);
        room.connected.put(EntranceRoom.createEntrance(), new Room.Door(1, 4));
        for (int i=0; i<2500; i++) Random.Int();
        room.paint(fixture);
        boolean found = false;
        for (Heap heap : fixture.heaps.valueList()) {
            if (heap.type == Heap.Type.TOMB && heap.items.contains(reward)) found = true;
        }
        check(found, "real crypt painter places the planned object, not a new roll");
        room.clearPreparedContent();

        for (long seed : new long[]{20270101L, 123456789L}) {
            Dungeon.level = null;
            Dungeon.seed = seed;
            GamesInProgress.selectedClass = HeroClass.WARRIOR;
            Dungeon.init();
            Dungeon.generationVersion = com.shatteredpixel.shatteredpixeldungeon.levels.generation.FloorContentPlan.VERSION;
            for (int d=1; d<=24; d++) {
                if (d%5==0) continue;
                Dungeon.depth=d;
                Level level=Dungeon.newLevel();
                check(level.length()>0 && level instanceof RegularLevel,
                        "v2 builds real main floor " + seed + "/" + d);
            }
        }
        System.out.println("PASS: "+(checks-start)+" experimental v2 room placement and floor checks");
    }

    private static void v3Run(long seed) {
        Dungeon.level = null;
        Dungeon.seed = seed;
        GamesInProgress.selectedClass = HeroClass.WARRIOR;
        Dungeon.init();
        Dungeon.generationVersion = com.shatteredpixel.shatteredpixeldungeon.items.RunDeck.VERSION;
        Generator.initializeContentDeck();
    }

    private static java.util.List<String> contentWands(long source, int n, boolean commit) {
        java.util.ArrayList<String> result = new java.util.ArrayList<>();
        try (Generator.ContentScope scope = Generator.openContentDeck()) {
            Random.pushGenerator(source);
            try {
                for (int i=0; i<n; i++) {
                    Item item = Generator.random(Generator.Category.WAND);
                    result.add(item.getClass().getName()+":"+item.level()+":"+item.cursed+":"+item.quantity());
                }
            } finally { Random.popGenerator(); }
            if (commit) scope.commit();
        }
        return result;
    }

    private static java.util.List<String> deckScenario(boolean noise) {
        v3Run(31415926L);
        java.util.ArrayList<String> records = new java.util.ArrayList<>();
        for (int depth=1; depth<=24; depth++) {
            Dungeon.depth=depth;
            if (noise) {
                for (int i=0;i<13;i++) {
                    Generator.random(Generator.Category.WAND);
                    Generator.random(Generator.Category.POTION);
                    Generator.random(Generator.Category.SCROLL);
                    Generator.random(Generator.Category.WEP_T3);
                }
            }
            records.addAll(contentWands(777+depth, 4, true));
        }
        return records;
    }

    private static void testV3DeckIsolation() {
        int start = checks;
        check(deckScenario(false).equals(deckScenario(true)),
                "content wand classes and item properties remain identical across 24 floors despite gameplay draws");

        v3Run(9977L);
        java.util.List<String> trial = contentWands(58, 22, false);
        check(trial.equals(contentWands(58, 22, true)), "uncommitted content draws rollback");
        Bundle save = new Bundle();
        Generator.storeInBundle(save);
        java.util.List<String> expected = contentWands(77, 12, true);
        Generator.restoreFromBundle(save);
        check(expected.equals(contentWands(77, 12, true)), "v3 save bundle restores content cards and draw offsets");
        Bundle before = new Bundle();
        Generator.storeInBundle(before);
        Artifact runtime = Generator.randomArtifact();
        check(runtime != null, "runtime artifact witness");
        java.util.Set<Class<?>> seen = new java.util.HashSet<>();
        seen.add(runtime.getClass());
        try (Generator.ContentScope scope = Generator.openContentDeck()) {
            Artifact artifact;
            while ((artifact = Generator.randomArtifact()) != null)
                check(seen.add(artifact.getClass()), "content and runtime share unique artifact pool");
            scope.commit();
        }
        check(Generator.randomArtifact()==null, "committed content artifacts are also exhausted in runtime");
        Generator.restoreFromBundle(before);
        Artifact uncommitted;
        try (Generator.ContentScope scope = Generator.openContentDeck()) {
            uncommitted = Generator.randomArtifact();
        }
        check(uncommitted != null && Generator.randomArtifact().getClass()==uncommitted.getClass(),
                "aborted content scope rolls back artifact reservation");

        // All 20 ordinary main floors, two actual runs; no old saves enabled.
        for(long seed : new long[]{20270101L,123456789L}) {
            v3Run(seed);
            for(int d=1;d<=24;d++) {
                if (d%5==0) continue;
                Dungeon.depth=d;
                Level level=Dungeon.newLevel();
                check(level.length()>0 && level instanceof RegularLevel,
                        "v3 content deck builds main floor "+seed+"/"+d);
                Bundle roundtrip=new Bundle();
                Generator.storeInBundle(roundtrip);
                Generator.restoreFromBundle(roundtrip);
            }
        }
        System.out.println("PASS: "+(checks-start)+" real v3 cross-floor deck isolation, save/rollback and dungeon checks");
    }

    public static void main(String[] args) throws Exception {
        Path scratch = java.nio.file.Files.createTempDirectory("chronoflow-world-smoke-");
        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        HeadlessApplicationConfiguration config = new HeadlessApplicationConfiguration();
        config.preferencesDirectory = scratch.resolve("prefs").toString() + "/";
        HeadlessApplication app = new HeadlessApplication(new ApplicationAdapter() {
            @Override public void create() {
                try { run(scratch); }
                catch (Throwable t) { error.set(t); }
                finally { finished.countDown(); Gdx.app.exit(); }
            }
        }, config);
        if (!finished.await(120, TimeUnit.SECONDS)) {
            app.exit();
            throw new AssertionError("Timed out waiting for real game-model test");
        }
        if (error.get() != null) throw new AssertionError("Chronoflow world smoke failed", error.get());
    }
}
