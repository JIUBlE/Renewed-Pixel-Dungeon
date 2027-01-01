import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowFragmentPlan;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowRules;
import com.watabou.utils.Random;
import java.util.Arrays;

public final class ChronoflowFragmentPlanTest {
    private static int checks;
    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        long[] gameplay = Random.captureState();
        int[][] marginal = new int[5][4];
        int[][] pairCounts = new int[5][6];
        final int seeds = 5000;
        for (long seed=0; seed<seeds; seed++) {
            int generated=0, late=0, veryLate=0;
            for (int region=0; region<5; region++) {
                int selected=0;
                int index=ChronoflowFragmentPlan.pair(seed, region);
                pairCounts[region][index]++;
                for (int i=0; i<4; i++) {
                    int depth=region*5+i+1;
                    boolean chosen=ChronoflowFragmentPlan.selected(seed, depth);
                    if (chosen) { selected++; marginal[region][i]++; }
                    int n=ChronoflowFragmentPlan.drops(seed, depth, 0, true, generated, generated);
                    check(n == (chosen ? 1 : 0), "early watch gets exactly scheduled slot");
                    generated += n;
                    // Watch acquired after reaching depth 11 / 22.
                    int add=ChronoflowFragmentPlan.drops(seed, depth, 0, depth>11, late, late);
                    if (depth<=11) check(add==0,"no retroactive fragments before acquisition");
                    late+=add;
                    veryLate+=ChronoflowFragmentPlan.drops(seed, depth, 0, depth>22, veryLate, veryLate);
                    check(late <= 10 && veryLate <= 10, "late catch-up never exceeds global budget");
                    check(ChronoflowFragmentPlan.drops(seed,depth,1,true,0,0)==0, "quest branch never generates fragments");
                }
                check(selected==2, "exactly two ordinary floors in each region");
                check(!ChronoflowFragmentPlan.selected(seed,(region+1)*5), "Boss floors not selected");
                check(ChronoflowFragmentPlan.drops(seed,(region+1)*5,0,true,0,0)==0, "Boss never catches up");
            }
            check(generated==10 && ChronoflowFragmentPlan.scheduledBefore(seed,25)==10, "early full-run budget exactly ten");
            check(late>0 && veryLate>0, "late acquisition catches up on later floors");
        }
        for (int region=0;region<5;region++) {
            for (int n:marginal[region]) check(Math.abs(n/(double)seeds-.5)<.035,"marginal close to 50%");
            for (int n:pairCounts[region]) check(Math.abs(n/(double)seeds-1d/6)<.025,"all six pairs approximately uniform");
        }
        check(ChronoflowFragmentPlan.drops(9,24,0,true,10,0)==0,"max artifact cannot spawn");
        check(ChronoflowFragmentPlan.drops(9,24,0,true,0,10)==0,"run budget survives item replacement");
        check(ChronoflowFragmentPlan.drops(9,26,0,true,0,0)==0,"final floor excluded");
        int[] placement = new int[3];
        java.util.Random local = ChronoflowFragmentPlan.placementRandom(20270101,11);
        for (int i=0;i<100000;i++)
            placement[ChronoflowRules.fragmentPlacement(local.nextInt(100)).ordinal()]++;
        check(Math.abs(placement[0]-70000)<1000 && Math.abs(placement[1]-20000)<1000
                && Math.abs(placement[2]-10000)<1000,"70/20/10 placement draw");
        check(Arrays.equals(gameplay, Random.captureState()), "plan and placement PRNG never touch game RNG");
        System.out.println("PASS: " + checks + " fragment plan, late catch-up and placement distribution checks");
        System.out.println("Fragment scheduled floor marginals over 5000 seeds: " + Arrays.deepToString(marginal));
        System.out.println("Fragment 100000 placement rolls: " + Arrays.toString(placement));
    }
}
