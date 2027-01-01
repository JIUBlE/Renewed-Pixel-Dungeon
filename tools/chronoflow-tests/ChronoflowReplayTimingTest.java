import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowReplayTiming;

public class ChronoflowReplayTimingTest {
    private static int checks;
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
        checks++;
    }
    public static void main(String[] args) {
        long prior = 0;
        for (int turns=0; turns<=15; turns++) {
            long curve = ChronoflowReplayTiming.curveNanos(turns, false);
            check(curve>prior, "curve strictly increases at "+turns);
            prior=curve;
            for (int frames=0; frames<=96; frames++) {
                long d=ChronoflowReplayTiming.durationNanos(turns, frames, false);
                check(d>=0 && d<=curve, "bounded curve");
                check(d<=Math.max(ChronoflowReplayTiming.MIN_NANOS, frames*40_000_000L), "sparse footage not stretched");
                if (frames==0) { check(d==0, "no images no wait"); continue; }
                int last=frames-1;
                check(ChronoflowReplayTiming.frameIndex(0,d,frames)==last, "newest first");
                for(int step=1;step<=12;step++) {
                    int idx=ChronoflowReplayTiming.frameIndex(d*step/12,d,frames);
                    check(idx<=last && idx>=0,"never forward");
                    last=idx;
                }
                check(last==0,"anchor last");
            }
        }
        check(ChronoflowReplayTiming.curveNanos(1,false)<500_000_000L,"early rewind short");
        check(ChronoflowReplayTiming.curveNanos(15,false)==1_800_000_000L,"full rewind 1.8 sec");
        check(ChronoflowReplayTiming.durationNanos(15,6,false)==240_000_000L,"sparse max-level film short");
        check(ChronoflowReplayTiming.durationNanos(5,96,true)<=950_000_000L,"curse capped");
        System.out.println("PASS: "+checks+" replay timing and monotonic frame selection checks");
    }
}
