import com.shatteredpixel.shatteredpixeldungeon.levels.generation.FloorContentPlan;
import com.watabou.utils.Random;
public final class ContentStreamVectors {
    public static void main(String[] args) {
        System.out.println("floor_seed\tordinal\tselection_seed\treward_seed\tfirst_long\tsecond_long");
        for (long floor : new long[]{0L,1L,-1L,Long.MIN_VALUE,Long.MAX_VALUE,123456789L,20270101L}) {
            for (int source : new int[]{0,1,2,7,31,255}) {
                long reward = FloorContentPlan.rewardSeed(floor, source);
                long[] rolls = FloorContentPlan.inStream(reward, () -> new long[]{Random.Long(),Random.Long()});
                System.out.printf("%016x\t%d\t%016x\t%016x\t%016x\t%016x%n",floor,source,
                    FloorContentPlan.roomSelectionSeed(floor),reward,rolls[0],rolls[1]);
            }
        }
    }
}
