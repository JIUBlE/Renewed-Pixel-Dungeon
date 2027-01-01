import com.shatteredpixel.shatteredpixeldungeon.levels.generation.FloorContentPlan;
import com.watabou.utils.Random;
import java.util.*;

public final class FloorContentPlanTest {
    private static int checks;
    private static void check(boolean v, String message) {
        if (!v) throw new AssertionError(message);
        checks++;
    }
    public static void main(String[] args) {
        for (int depth=0; depth<=30; depth++){
            check(!FloorContentPlan.enabled(0,0,depth), "v0");
            check(!FloorContentPlan.enabled(1,0,depth), "v1");
            check(!FloorContentPlan.enabled(2,1,depth), "branch");
            check(FloorContentPlan.enabled(2,0,depth)==(depth>=1 && depth<=24 && depth%5!=0), "v2 scope");
        }
        Set<Long> seeds = new HashSet<>();
        for (int i=0; i<256; i++) check(seeds.add(FloorContentPlan.rewardSeed(0,i)), "distinct source seeds");
        List<Integer> values = new ArrayList<>(Arrays.asList(1, 2));
        List<Integer> frozen = FloorContentPlan.freeze(values);
        values.clear();
        check(frozen.equals(Arrays.asList(1, 2)), "copy is independent");
        check(FloorContentPlan.freeze(null)==null, "unmigrated is not a planned empty source");
        check(FloorContentPlan.freeze(List.of()).isEmpty(), "empty source");
        try { frozen.add(3); throw new AssertionError("mutable content"); }
        catch (UnsupportedOperationException expected) { checks++; }
        try { FloorContentPlan.freeze(Arrays.asList(1, null)); throw new AssertionError("null content"); }
        catch (NullPointerException expected) { checks++; }
        Random.pushGenerator(42);
        long[] before=Random.captureState();
        long seed=FloorContentPlan.rewardSeed(42,7);
        long first=FloorContentPlan.inStream(seed,Random::Long);
        check(Arrays.equals(before,Random.captureState()), "outer unchanged");
        for (int i=0;i<10000;i++) Random.Long();
        long[] after=Random.captureState();
        check(first==FloorContentPlan.inStream(seed,Random::Long), "layout independent");
        FloorContentPlan.inStream(FloorContentPlan.rewardSeed(42,8),()->{
            for (int i=0;i<999;i++) Random.Long();
            return 0;
        });
        check(first==FloorContentPlan.inStream(seed,Random::Long), "other source independent");
        try { FloorContentPlan.inStream(seed,()->{Random.pushGenerator(31); throw new IllegalStateException("test");}); throw new AssertionError("expected error"); }
        catch (IllegalStateException expected) {check(Arrays.equals(after,Random.captureState()),"whole stack restored");}
        Random.popGenerator();
        System.out.println("PASS: "+checks+" floor-content stream and version checks");
    }
}
