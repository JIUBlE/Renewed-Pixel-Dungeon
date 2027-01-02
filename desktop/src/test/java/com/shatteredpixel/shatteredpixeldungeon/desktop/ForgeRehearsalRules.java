/*
 * Disposable floor-15 rehearsal only. No dependencies on production game state.
 * This unit keeps the route test independent from the renderer and clock.
 */
package com.shatteredpixel.shatteredpixeldungeon.desktop;

import java.util.Arrays;
import java.util.BitSet;
import java.util.ArrayDeque;

final class ForgeRehearsalRules {
    private ForgeRehearsalRules() {}

    static final int WAVES_PER_CYCLE = 5;
    static final int CYCLES = 2;
    static final int STRIKES = WAVES_PER_CYCLE * CYCLES;
    static final int GAP = 3;
    // Only the initial leap gets a one-action warning. The inter-cycle pause
    // occupies the normal three-action gap; there is no second wind-up leap.
    static int inputs(int index) {return index==0 ? 1 : GAP;}
    static int at(int index) {return 1 + GAP*index;}
    static int element(int index) {return index % WAVES_PER_CYCLE;}

    static final class Paths {
        final int width, start;
        final int[] steps, prev;

        Paths(int width, boolean[] floor, int start, int limit) {
            this.width = width;
            this.start = start;
            steps = new int[floor.length];
            prev = new int[floor.length];
            Arrays.fill(steps, -1);
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            steps[start] = 0;
            queue.add(start);
            // Same eight adjacent destinations as ordinary walking. Never cross a row boundary.
            int[] dx = {1,0,-1,0,1,-1,-1,1}, dy = {0,1,0,-1,1,1,-1,-1};
            while (!queue.isEmpty()) {
                int a = queue.removeFirst();
                if (steps[a] >= limit) continue;
                for (int i=0; i<8; i++) {
                    int x = a%width+dx[i], y = a/width+dy[i];
                    if (x<0 || x>=width || y<0 || y>=floor.length/width) continue;
                    int b = x+y*width;
                    if (!floor[b] || steps[b] != -1) continue;
                    steps[b] = steps[a]+1;
                    prev[b] = a;
                    queue.addLast(b);
                }
            }
        }

        int[] path(int destination) {
            if (steps[destination] < 1) throw new IllegalArgumentException("Unreachable platform");
            int[] result = new int[steps[destination]];
            for (int i=result.length-1; i>=0; i--) {
                result[i] = destination;
                destination = prev[destination];
            }
            if (destination != start) throw new IllegalStateException("Broken step chain");
            return result;
        }

        // Preferred locations art-direct this one walk. Only reachable positions may be selected.
        int select(int preferred, boolean[] eligible, BitSet excluded, int other) {
            int best = -1;
            long low = Long.MAX_VALUE;
            for (int i=0; i<steps.length; i++) {
                if (steps[i] <= 0 || !eligible[i] || excluded.get(i) || i == other) continue;
                long x=i%width-preferred%width, y=i/width-preferred/width;
                long score=(x*x+y*y)*10+steps[i];
                if (score < low) { low=score; best=i; }
            }
            return best;
        }
    }

    enum Verdict { PENDING, COVERED, EXPOSED, ALREADY_RESOLVED }

    static final class Wave {
        final int index, center, width;
        final int[] rock;
        final boolean[] intact = {true, true};
        boolean resolved;
        int shields, breaks;

        Wave(int index, int center, int width, int a, int b) {
            if (a==b || a<0 || b<0 || a==center || b==center) throw new IllegalArgumentException();
            this.index=index;
            this.center=center;
            this.width=width;
            rock=new int[]{a,b};
        }

        double distance(int cell) {
            return Math.hypot(cell%width-center%width,cell/width-center/width);
        }

        boolean covers(int cell) {
            return (intact[0] && rock[0]==cell) || (intact[1] && rock[1]==cell);
        }

        // Resolve contact once, before removing either platform, including on a skipped frame.
        Verdict advance(double radius, int hero) {
            Verdict result=resolved?Verdict.ALREADY_RESOLVED:Verdict.PENDING;
            boolean initialZone=index==0 && Math.abs(hero%width-center%width)<=1
                    && Math.abs(hero/width-center/width)<=1;
            if (!resolved && (initialZone || radius>=distance(hero))) {
                resolved=true;
                if (covers(hero)) { result=Verdict.COVERED; shields++; }
                else result=Verdict.EXPOSED;
            }
            for (int i=0; i<2; i++) if (intact[i] && radius>=distance(rock[i])) {
                intact[i]=false;
                breaks++;
            }
            return result;
        }
    }

    // A final blow may reclaim all three pieces once. An ordinary fifth blow must not.
    static final class Reclaim {
        private boolean started;
        private int received;
        boolean start(int index) {
            if (started || index!=STRIKES-1) return false;
            started=true;
            return true;
        }
        boolean receive(int k) {
            if (!started || k<0 || k>=3 || (received&(1<<k))!=0) return false;
            received|=1<<k;
            return true;
        }
        boolean complete() {return received==7;}
    }

    private static void check(boolean passed) {
        if (!passed) throw new AssertionError("Rehearsal rule invariant");
    }
    static void selfTest() {
        boolean[] floor=new boolean[49];
        Arrays.fill(floor,true);
        floor[24]=false;
        Paths p=new Paths(7,floor,23,2);
        check(p.steps[24]==-1 && p.steps[25]==2 && p.path(25).length==2);
        check(new Paths(7,floor,6,1).steps[7]<0);
        BitSet blocked=new BitSet();
        blocked.set(25);
        check(p.select(25,floor,blocked,-1)!=25);
        Arrays.fill(floor,false);
        check(new Paths(7,floor,23,2).select(25,floor,blocked,-1)==-1);
        int[] order={0,1,2,3,4,0,1,2,3,4};
        int[] expectedTicks={1,4,7,10,13,16,19,22,25,28};
        check(STRIKES==10);
        int ticks=0;
        for(int k=0;k<STRIKES;k++){
            ticks+=inputs(k);
            check(element(k)==order[k] && ticks==expectedTicks[k] && at(k)==ticks);
            Wave w=new Wave(k,24,7,26,45);
            check(w.advance(1.91,26)==Verdict.PENDING);
            check(w.advance(2,26)==Verdict.COVERED && w.breaks==1 && !w.covers(26) && w.covers(45));
            check(w.advance(20,26)==Verdict.ALREADY_RESOLVED && w.shields==1 && w.breaks==2);
            Wave miss=new Wave(k,24,7,26,45);
            check(miss.advance(20,22)==Verdict.EXPOSED && miss.shields==0);
            check(miss.advance(21,22)==Verdict.ALREADY_RESOLVED);
            Wave far=new Wave(k,24,7,26,45);
            check(far.advance(30,45)==Verdict.COVERED && far.breaks==2);
        }
        Wave direct=new Wave(0,24,7,26,45);
        check(direct.advance(0,16)==Verdict.EXPOSED && direct.advance(3,16)==Verdict.ALREADY_RESOLVED);
        Reclaim pickup=new Reclaim();
        Wave sixth=new Wave(5,24,7,26,45);
        check(sixth.advance(0,16)==Verdict.PENDING && sixth.advance(2,16)==Verdict.EXPOSED);
        for(int i=0;i<9;i++)check(!pickup.start(i) && !pickup.receive(0));
        check(!pickup.start(10) && pickup.start(9) && !pickup.start(9));
        for(int k=0;k<3;k++)check(pickup.receive(k) && !pickup.receive(k));
        check(pickup.complete());
        System.out.println("PASS cadence rules: blocked path, no row wrap, no replacement on used rock, empty set, same-wave deduplication, near/far cover, misses, overshoot, one-shot stage-only reclaim");
    }
}
