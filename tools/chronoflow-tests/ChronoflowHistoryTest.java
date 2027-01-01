import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowHistory;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowHistory.Frame;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowTransaction;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowTransaction.Result;
import java.util.Arrays;

public final class ChronoflowHistoryTest {
    private static int checks;
    private static void check(boolean value, String what) {
        checks++;
        if (!value) throw new AssertionError(what);
    }
    private static byte[] data(int value) { return new byte[]{(byte)value}; }
    private static void rejects(Runnable call) {
        boolean rejected = false;
        try { call.run(); } catch (IllegalArgumentException e) { rejected = true; }
        check(rejected, "invalid request must be rejected");
    }

    private static final class World implements ChronoflowTransaction.World {
        int hp, items, mobs, charge, rng;
        boolean ready = true, failCapture, failTarget, failRecovery, invalid;
        int restores, captures;
        World(int value) { hp = items = mobs = charge = rng = value; }
        public boolean readyToRestore() { return ready; }
        public byte[] capture() throws Exception {
            captures++;
            if (failCapture) throw new Exception("capture failed");
            return new byte[]{(byte)hp,(byte)items,(byte)mobs,(byte)charge,(byte)rng};
        }
        public void restore(byte[] data) throws Exception {
            restores++;
            hp=data[0]; items=data[1]; mobs=data[2]; charge=data[3]; rng=data[4];
            invalid = false;
            if (failTarget && restores == 1) throw new Exception("partial restore");
            if (failRecovery && restores == 2) throw new Exception("recovery failed");
        }
        public void validate() throws Exception {
            if (invalid || hp < 0) throw new Exception("invalid world");
        }
    }

    public static void main(String[] args) throws Exception {
        ChronoflowHistory h = new ChronoflowHistory();
        Frame earliest = h.append(100, data(1));
        for (int i=1; i<=5; i++) h.append(100+i, data(i));
        check(h.back(105,15)==earliest, "boss starts five turns ago");
        check(h.back(105,3).time()==102, "exact standard-turn target");
        check(h.back(105.5,3).time()==103, "never exceed requested duration");
        check(h.reverseTo(earliest).size()==6, "all reverse frames");
        byte[] source = data(120);
        Frame anchor = h.append(105.5,source);
        source[0]=3; anchor.data()[0]=4;
        check(anchor.data()[0]==120, "deep copy both directions");
        h.pin(anchor);
        Frame newer = h.append(105.5, data(5));
        check(h.anchor()==anchor && h.contains(anchor) && h.contains(newer), "same-time pinned state");
        check(h.reverseTo(anchor).get(0)==newer, "same-time inventory changes reversed too");
        for(int i=106;i<=130;i++) h.append(i,data(i));
        check(h.size()==16 && h.back(130,15).time()==115, "rolling window inclusive");
        check(h.contains(anchor), "manual anchor isolated from rolling window");
        h.boundary();
        check(h.size()==0 && h.anchor()==null && !h.contains(anchor), "boss boundary invalidates anchor");
        check(h.back(130,15)==null, "no previous floor history");
        Frame start = h.append(131,data(1));
        check(h.back(131,15)==null && h.back(132,15)==start, "strictly earlier target");
        h.boundary();
        h.append(131,data(2)); // same clock, different epoch
        check(!h.contains(start), "same clock cannot cross epochs");

        ChronoflowHistory small = new ChronoflowHistory(3,12,6);
        Frame pinned = small.append(1,new byte[6]); small.pin(pinned);
        for(int i=2;i<12;i++) {
            small.append(i,new byte[3]);
            check(small.bytes()<=12 && small.size()<=3, "budgets");
        }
        check(small.contains(pinned), "pin survives memory pruning");
        rejects(()->small.append(12,new byte[7]));
        rejects(()->small.append(0,data(1)));
        rejects(()->small.back(12,16));
        rejects(()->small.pin(start));
        ChronoflowHistory tiny = new ChronoflowHistory(3,6,6);
        Frame full = tiny.append(1,new byte[6]); tiny.pin(full);
        rejects(()->tiny.append(2,data(1)));
        check(tiny.anchor()==full && tiny.size()==1 && tiny.bytes()==6, "reject before evicting anchor");

        ChronoflowHistory tx = new ChronoflowHistory();
        World world = new World(10);
        Frame target = tx.append(0,world.capture());
        tx.pin(target);
        world.hp=1; world.items=3; world.mobs=0; world.charge=100; world.rng=90;
        byte[] present = world.capture();
        tx.append(1,present);
        int count = tx.size();
        world.ready=false;
        check(ChronoflowTransaction.rewind(tx,target,world,()->{})==Result.NOT_READY,"active scene rejected");
        world.ready=true; world.failCapture=true;
        check(ChronoflowTransaction.rewind(tx,target,world,()->{})==Result.CAPTURE_FAILED,"no restore without backup");
        world.failCapture=false; world.failTarget=true;
        check(ChronoflowTransaction.rewind(tx,target,world,()->{throw new AssertionError();})
                ==Result.RESTORE_FAILED_RECOVERED,"partial world restore recovered");
        check(Arrays.equals(world.capture(),present) && tx.size()==count && tx.anchor()==target,"failure leaves present and history");
        world.failTarget=false; world.restores=0;
        check(ChronoflowTransaction.rewind(tx,target,world,()->{world.charge=0;throw new Exception("cost failure");})
                ==Result.RESTORE_FAILED_RECOVERED,"failure during cost rolls back");
        check(Arrays.equals(world.capture(),present),"cost not lost");
        world.restores=0;
        check(ChronoflowTransaction.rewind(tx,target,world,()->{world.invalid=true;})
                ==Result.RESTORE_FAILED_RECOVERED,"post-cost invalid world recovered");
        check(Arrays.equals(world.capture(),present),"post-cost validation preserved present");
        world.restores=0;
        check(ChronoflowTransaction.rewind(tx,target,world,()->world.charge=0)==Result.SUCCESS,"successful rewind");
        check(world.hp==10 && world.items==10 && world.mobs==10 && world.rng==10 && world.charge==0,"world restored except cost");
        check(tx.size()==0 && tx.anchor()==null && !tx.contains(target),"future/pre-cost anchor removed");
        check(ChronoflowTransaction.rewind(tx,target,world,()->{})==Result.INVALID_TARGET,"cannot repeat discarded anchor");
        tx.append(0,world.capture());
        check(tx.back(1,1).data()[3]==0,"new history starts from post-cost world");
        Frame failure = tx.append(1,world.capture());
        world.restores=0; world.failTarget=true; world.failRecovery=true;
        boolean fatal=false;
        try { ChronoflowTransaction.rewind(tx,failure,world,()->{}); }
        catch (ChronoflowTransaction.RecoveryFailure e) { fatal=e.getSuppressed().length==1; }
        check(fatal,"unrecoverable failure never reports success");
        System.out.println("PASS: "+checks+" history and transaction checks");
    }
}
