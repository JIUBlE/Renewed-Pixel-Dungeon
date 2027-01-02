import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowRecording;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.ChronoflowRules;
import java.util.OptionalDouble;

public final class ChronoflowRulesTest {
    private static int checks;
    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static void close(double actual, double expected, String message) {
        check(Math.abs(actual - expected) < 1e-8, message + ": " + actual + " vs " + expected);
    }

    public static void main(String[] args) {
        int[] normal = {2,3,4,6,7,8,10,11,12,14,15};
        int[] boss = {2,2,2,4,4,5,6,7,8,9,10};
        for (int level = 0; level <= 10; level++) {
            check(ChronoflowRules.recordLimit(level, false) == normal[level], "normal level " + level);
            check(ChronoflowRules.recordLimit(level, true) == boss[level], "boss level " + level);
        }

        check(ChronoflowRules.canStartRecording(true,false,false,false,100,false), "full equipped");
        check(!ChronoflowRules.canStartRecording(true,true,false,false,100,false), "cursed active prohibited");
        check(!ChronoflowRules.canStartRecording(true,false,true,false,100,false), "time conflict");
        check(!ChronoflowRules.canStartRecording(false,false,false,false,100,false), "unequipped");
        check(!ChronoflowRules.canStartRecording(true,false,false,false,99,false), "insufficient energy");
        check(!ChronoflowRules.canStartRecording(true,false,false,false,100,true), "duplicate record");
        check(!ChronoflowRules.canStartRecording(true,false,false,true,100,false), "magic immunity");
        check(ChronoflowRules.canBless(false,false,true), "full dew vial");
        check(!ChronoflowRules.canBless(true,false,true), "cursed cannot be blessed");
        check(!ChronoflowRules.canBless(false,true,true), "already blessed");
        check(!ChronoflowRules.canBless(false,false,false), "dew not full");

        check(ChronoflowRules.canTriggerBlessing(true,false,true,false,true), "eligible blessing");
        check(!ChronoflowRules.canTriggerBlessing(true,true,true,false,true), "cursed blessing disabled");
        check(!ChronoflowRules.canTriggerBlessing(false,false,true,false,true), "equipped required");
        check(ChronoflowRules.canTriggerBlessing(true,false,true,false,true), "paid blessing needs no energy gate");
        check(!ChronoflowRules.canTriggerBlessing(true,false,true,false,false), "valid history required");
        check(!ChronoflowRules.canTriggerBlessing(true,false,true,true,true), "time conflict");
        check(!ChronoflowRules.canTriggerBlessing(true,false,false,false,true), "must be blessed");

        check(ChronoflowRules.fallGraceActive(20, Double.NaN, 20), "immediate landing grace");
        check(ChronoflowRules.fallGraceActive(20, 20, 21), "first standard turn inclusive");
        check(!ChronoflowRules.fallGraceActive(20, 20, 21.01), "second turn cannot return upstairs");
        check(ChronoflowRules.fallGraceActive(20, 20.5, 21.5), "fractional landing to first gate delay");
        check(!ChronoflowRules.fallGraceActive(20, 99, 22.1), "late gate cannot extend grace indefinitely");
        check(!ChronoflowRules.fallGraceActive(Double.NaN, 20, 20), "no landing cannot rewind upstairs");
        double charge = 0;
        for (int i = 0; i < 1800; i++) {
            charge = ChronoflowRules.chargeAfter(charge, ChronoflowRules.naturalChargeGain(1,true,false,false,false,false));
        }
        close(charge,100,"1800 turns charge once");
        close(ChronoflowRules.naturalChargeGain(900,true,false,false,false,false),50,"half charge");
        close(ChronoflowRules.naturalChargeGain(600,true,false,false,false,false),100d/3,"old full charge time yields one third");
        close(ChronoflowRules.EXTERNAL_CHARGE_POINTS_PER_UNIT*3,4,"external charge reduced to one third");
        close(ChronoflowRules.naturalChargeGain(20,true,false,true,false,false),0,"record pauses recharge");
        close(ChronoflowRules.naturalChargeGain(20,true,false,false,true,false),0,"rewind pauses recharge");
        close(ChronoflowRules.naturalChargeGain(20,false,false,false,false,false),0,"unequipped");
        close(ChronoflowRules.naturalChargeGain(20,true,true,false,false,false),0,"cursed");
        close(ChronoflowRules.naturalChargeGain(20,true,false,false,false,true),0,"magic immunity");
        close(ChronoflowRules.chargeAfter(100,-50),50,"interruption cost");
        close(ChronoflowRules.chargeAfter(100,-100),0,"success cost");
        close(ChronoflowRules.chargeAfter(99,2),100,"charge cap");

        close(ChronoflowRules.boundedTarget(50,0,30,15).getAsDouble(),35,"normal 15");
        close(ChronoflowRules.boundedTarget(25,20,10,15).getAsDouble(),20,"boss fight 5 turns");
        close(ChronoflowRules.boundedTarget(32,30,10,15).getAsDouble(),30,"boss ended 2 turns ago");
        close(ChronoflowRules.boundedTarget(101,100,87,15).getAsDouble(),100,"new floor boundary");
        close(ChronoflowRules.boundedTarget(50,10,49,15).getAsDouble(),49,"oldest actual snapshot");
        check(!ChronoflowRules.boundedTarget(20,20,10,15).isPresent(),"no eligible history at boundary");
        check(!ChronoflowRules.boundedTarget(20,0,20,15).isPresent(),"no earlier snapshot");

        check(ChronoflowRules.curseEligible(true,true,false,false,true,0),"curse eligible");
        check(!ChronoflowRules.curseEligible(true,true,true,false,true,0),"boss curse blocked");
        check(!ChronoflowRules.curseEligible(true,true,false,true,true,0),"time conflict curse blocked");
        check(!ChronoflowRules.curseEligible(true,true,false,false,true,1),"cooldown blocks");
        check(!ChronoflowRules.curseEligible(true,true,false,false,false,0),"no history");
        check(ChronoflowRules.curseTriggered(0.029999),"low roll");
        check(!ChronoflowRules.curseTriggered(0.03),"probability boundary");
        check(ChronoflowRules.CURSE_REWIND_TURNS==8,"fixed eight-turn curse length");
        check(ChronoflowRules.CURSE_COOLDOWN==20,"twenty-turn curse cooldown");
        close(ChronoflowRules.cooldownAfter(20,5),15,"cooldown progress");
        close(ChronoflowRules.cooldownAfter(15,20),0,"cooldown cap");

        int[] marginal = new int[4];
        for(int pair=0;pair<6;pair++){
            int total=0;
            for(int floor=1;floor<=4;floor++){
                if(ChronoflowRules.selectedOrdinaryFloor(floor,pair)){total++;marginal[floor-1]++;}
            }
            check(total==2,"two slots in each region");
        }
        for(int x:marginal)check(x==3,"50% marginal probability");
        check(ChronoflowRules.fragmentDrops(false,0,true,true,4,0)==0,"no drops before watch");
        check(ChronoflowRules.fragmentDrops(true,0,false,true,4,0)==0,"boss/side floor no drops");
        check(ChronoflowRules.fragmentDrops(true,10,true,true,4,0)==0,"max level");
        check(ChronoflowRules.fragmentDrops(true,0,true,true,4,4)==1,"normal slot");
        check(ChronoflowRules.fragmentDrops(true,0,true,false,4,4)==0,"non-slot caught up");
        check(ChronoflowRules.fragmentDrops(true,0,true,true,6,0)==3,"late pickup gradual catchup");
        check(ChronoflowRules.fragmentDrops(true,9,true,true,9,9)==1,"total cap");
        check(ChronoflowRules.fragmentDrops(true,9,true,true,9,10)==0,"no 11th drop");
        int[] distribution=new int[3];
        for(int roll=0;roll<100;roll++)distribution[ChronoflowRules.fragmentPlacement(roll).ordinal()]++;
        check(distribution[0]==70&&distribution[1]==20&&distribution[2]==10,"placement distribution");

        ChronoflowRecording record = new ChronoflowRecording();
        check(record.start(100, 10, 10, false,true,false,false,false,100),"start anchor");
        check(record.limit()==15,"normal limit");
        close(record.anchorTime(),100,"anchor time");
        check(!record.start(101,10,10,false,true,false,false,false,100),"can't replace active anchor");
        check(record.advance(113,10)==ChronoflowRecording.Event.NONE,"not last turn");
        check(record.advance(114,10)==ChronoflowRecording.Event.LAST_TURN_WARNING,"last turn warning");
        check(record.advance(114.5,10)==ChronoflowRecording.Event.NONE,"warn once");
        check(record.canRewind(115,10,true,false,false,false),"exact cap inclusive");
        check(!record.canRewind(115,11,true,false,false,false),"epoch boundary");
        check(!record.canRewind(115.1,10,true,false,false,false),"over cap");
        check(record.advance(116,10).chargeCost()==50,"expire cost");
        check(record.advance(117,10).chargeCost()==0,"expire once only");

        check(record.start(200,20,10,true,true,false,false,false,100),"start boss");
        check(record.limit()==10,"boss limit");
        check(record.advance(201,21)==ChronoflowRecording.Event.INTERRUPTED,"boss end or new floor boundary");
        check(record.interrupt()==ChronoflowRecording.Event.NONE,"no extra charge");
        check(record.start(300,30,0,false,true,false,false,false,100),"level zero");
        check(record.canRewind(301,30,true,false,false,false),"rewind valid");
        check(!record.canRewind(301,30,true,true,false,false),"cursed invalidates active use");
        check(record.commitSuccessfulRewind().chargeCost()==100,"successful rewind charged");
        check(record.commitSuccessfulRewind().chargeCost()==0,"no double charge");

        System.out.println("PASS: " + checks + " Chronoflow rule checks");
    }
}
