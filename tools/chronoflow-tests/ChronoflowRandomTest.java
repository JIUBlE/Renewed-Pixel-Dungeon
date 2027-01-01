package com.watabou.utils;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

public final class ChronoflowRandomTest {
    private static int checks;
    private static void check(boolean value, String what) {
        checks++;
        if (!value) throw new AssertionError(what);
    }
    public static void main(String[] args) {
        for (long seed : new long[]{0,1,-1,123456789,Long.MAX_VALUE,Long.MIN_VALUE}) {
            java.util.Random baseline=new java.util.Random(seed);
            SnapshotRandom actual=new SnapshotRandom(seed);
            for(int i=0;i<100;i++) {
                check(baseline.nextInt()==actual.nextInt(),"seeded int");
                check(baseline.nextInt(137)==actual.nextInt(137),"bounded int");
                check(baseline.nextLong()==actual.nextLong(),"long");
                check(baseline.nextFloat()==actual.nextFloat(),"float");
                check(baseline.nextDouble()==actual.nextDouble(),"double");
                check(Double.doubleToLongBits(baseline.nextGaussian())==Double.doubleToLongBits(actual.nextGaussian()),"Gaussian");
            }
            actual.nextGaussian(); // populate cached Gaussian
            long[] state=actual.snapshot();
            SnapshotRandom restored=SnapshotRandom.fromSnapshot(state[0],state[1],state[2]);
            for(int i=0;i<20;i++) {
                check(actual.nextGaussian()==restored.nextGaussian(),"cached Gaussian restored");
                check(actual.nextLong()==restored.nextLong(),"seed state restored");
            }
        }
        Random.resetGenerators();
        Random.pushGenerator(123);
        Random.pushGenerator(456);
        long[] mark=Random.captureState();
        long t1=Random.Long(), b1=Random.Long(false);
        List<Integer> l1=new ArrayList<>(Arrays.asList(1,2,3,4,5,6)); Random.shuffle(l1);
        Random.popGenerator(); long t2=Random.Long();
        Random.popGenerator(); long b2=Random.Long();
        Random.restoreState(mark);
        check(Random.Long()==t1 && Random.Long(false)==b1,"top and base individually restored");
        List<Integer> l2=new ArrayList<>(Arrays.asList(1,2,3,4,5,6)); Random.shuffle(l2);
        check(l1.equals(l2),"shuffle replay");
        Random.popGenerator(); check(Random.Long()==t2,"nested seed stream");
        Random.popGenerator(); check(Random.Long()==b2,"base stream");
        long[] before=Random.captureState();
        try { Random.restoreState(new long[]{-1,0,0}); throw new AssertionError("bad seed accepted"); }
        catch(IllegalArgumentException expected) { }
        check(Arrays.equals(before,Random.captureState()),"invalid state leaves current RNG unchanged");
        System.out.println("PASS: "+checks+" seeded RNG compatibility and replay checks");
    }
}
