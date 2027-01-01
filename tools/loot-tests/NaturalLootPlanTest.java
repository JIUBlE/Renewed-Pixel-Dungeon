import com.shatteredpixel.shatteredpixeldungeon.levels.generation.NaturalLootPlan;
import com.watabou.utils.Random;
import java.util.Arrays;
import java.util.List;

public final class NaturalLootPlanTest {
    private static int checks;
    private static void check(boolean v, String label) {
        if (!v) throw new AssertionError(label);
        checks++;
    }
    public static void main(String[] args) {
        // Legacy saves, boss floors, branches and the final level must not change.
        for (int depth=0; depth<=30; depth++) {
            check(!NaturalLootPlan.enabled(0, 0, depth), "legacy");
            check(!NaturalLootPlan.enabled(1, 1, depth), "branch");
            check(NaturalLootPlan.enabled(1, 0, depth) == (depth >= 1 && depth <= 24 && depth % 5 != 0), "main scope");
        }
        Random.pushGenerator(0x31415926L);
        long[] before = Random.captureState();
        List<Integer> first = NaturalLootPlan.draw(123456789L, false, Random::Int);
        check(Arrays.equals(before, Random.captureState()), "outer RNG unchanged");
        for (int i=0; i<10000; i++) Random.Int(); // simulate different layout and placement calls
        long[] afterLayout = Random.captureState();
        List<Integer> second = NaturalLootPlan.draw(123456789L, false, Random::Int);
        check(first.equals(second), "same content despite geometry");
        check(Arrays.equals(afterLayout, Random.captureState()), "layout RNG undisturbed");
        List<Integer> large = NaturalLootPlan.draw(123456789L, true, Random::Int);
        check(large.size() == first.size() + 2, "large size");
        check(large.subList(0, first.size()).equals(first), "large prefix");
        int[] draws = {0};
        List<Object> empty = NaturalLootPlan.draw(25, false, () -> { draws[0]++; return null; });
        check(empty.size() == draws[0], "null draws preserved");
        check(empty.stream().allMatch(x -> x == null), "null skips not rerolled");
        try {
            NaturalLootPlan.draw(1, false, () -> { Random.pushGenerator(12); throw new IllegalStateException("test"); });
            throw new AssertionError("expected failure");
        } catch (IllegalStateException expected) {
            check(Arrays.equals(afterLayout, Random.captureState()), "exception restores complete stack");
        }
        try { first.add(1); throw new AssertionError("mutable plan"); }
        catch (UnsupportedOperationException expected) { checks++; }
        int[] count = new int[3];
        for (int i=0; i<100000; i++) {
            int n = NaturalLootPlan.draw(i, false, () -> 1).size();
            count[n-3]++;
        }
        check(Math.abs(count[0]/100000.0 - 0.60) < 0.01, "3 draw probability");
        check(Math.abs(count[1]/100000.0 - 0.30) < 0.01, "4 draw probability");
        check(Math.abs(count[2]/100000.0 - 0.10) < 0.01, "5 draw probability");
        Random.popGenerator();
        System.out.println("PASS: " + checks + " natural-loot checks; 100,000 seeds: " + Arrays.toString(count));
    }
}
