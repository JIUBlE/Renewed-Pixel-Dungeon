import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.*;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowRecording.Event;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowTransaction.Result;

public final class ChronoflowManualRecordTest {
    private static int checks;
    private static void check(boolean b, String label) {
        checks++;
        if (!b) throw new AssertionError(label);
    }
    private static final class World implements ChronoflowTransaction.World {
        byte[] data = {20,5,3,100};
        boolean fail;
        int restores;
        public byte[] capture() { return data.clone(); }
        public void restore(byte[] state) throws Exception {
            data = state.clone();
            if (fail && ++restores == 1) throw new Exception("partial restore");
        }
        public void validate() { }
    }
    public static void main(String[] args) {
        World w=new World();
        ChronoflowManualRecord r=new ChronoflowManualRecord();
        check(!r.start(100,10,false,true,true,false,false,100,w.capture()),"curse blocks active use");
        check(!r.start(100,10,false,true,false,true,false,100,w.capture()),"time conflict");
        check(!r.start(100,10,false,true,false,false,false,99,w.capture()),"requires full charge");
        check(!r.start(100,10,false,true,false,false,false,100,new byte[0]),"failed snapshot no record");
        check(!r.active(),"failed capture doesn't start");
        check(r.start(100,10,false,true,false,false,false,100,w.capture()),"record begins");
        check(r.anchorTime()==100 && r.limit()==15 && w.data[3]==100,"record costs neither time nor energy");
        check(r.advance(113.9)==Event.NONE,"not yet last turn");
        check(r.advance(114)==Event.LAST_TURN_WARNING,"one warning");
        check(r.advance(114.5)==Event.NONE,"not repeated");
        check(r.advance(115)==Event.NONE && r.canRewind(115,true,false,false,false),"exact limit usable");
        w.data=new byte[]{2,0,9,100}; r.checkpoint(115,w.capture());
        w.fail=true;
        check(r.rewind(w,()->{throw new AssertionError("failed restore should not charge");})==Result.RESTORE_FAILED_RECOVERED,"recover partial failure");
        check(r.active() && w.data[0]==2 && w.data[3]==100,"record and current state unchanged");
        w.fail=false;
        check(r.rewind(w,()->w.data[3]=0)==Result.SUCCESS,"successful restore");
        check(!r.active() && w.data[0]==20 && w.data[1]==5 && w.data[2]==3 && w.data[3]==0,"whole test world restored, not energy");
        check(r.rewind(w,()->{})==Result.INVALID_TARGET,"cannot repeat");
        check(r.start(200,10,true,true,false,false,false,100,w.capture()),"boss record");
        check(r.limit()==10 && r.advance(210)==Event.NONE,"boss cap floor(15*2/3)");
        check(r.advance(210.01)==Event.EXPIRED && !r.active(),"strict expiry");
        check(r.interrupt()==Event.NONE,"expiry charged once");
        check(r.start(300,1,true,true,false,false,false,100,w.capture()),"low-level boss");
        check(r.limit()==2,"minimum two");
        check(r.interrupt().chargeCost()==50 && !r.active(),"cancel or boundary cost");
        check(r.interrupt().chargeCost()==0,"boundary cannot double charge");
        System.out.println("PASS: "+checks+" manual interaction lifecycle checks");
    }
}
