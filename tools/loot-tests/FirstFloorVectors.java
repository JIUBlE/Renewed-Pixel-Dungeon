import com.shatteredpixel.shatteredpixeldungeon.levels.generation.NaturalLootPlan;
import com.watabou.utils.Random;
public final class FirstFloorVectors {
    public static void main(String[] args) {
        System.out.println("seed\tfloor_seed\tdraws");
        for(long seed=0;seed<10000;seed++) {
            // Dungeon.seedForDepth(1, 0) skips one nextLong.
            Random.pushGenerator(seed);
            long floor;
            try { Random.Long(); floor=Random.Long(); }
            finally { Random.popGenerator(); }
            int draws=NaturalLootPlan.draw(floor,false,()->1).size();
            System.out.printf("%d\t%016x\t%d%n",seed,floor,draws);
        }
    }
}
