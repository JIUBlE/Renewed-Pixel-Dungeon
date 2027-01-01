import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.chronoflow.*;
import com.watabou.utils.Random;

public final class ChronoflowCurseLedgerTest {
    private static int checks;
    private static void check(boolean ok, String msg) {
        checks++;
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        long[] rng = Random.captureState();
        ChronoflowCurseLedger ledger = new ChronoflowCurseLedger(42L);
        ledger.rebase(0);
        long initial = ledger.state();
        ledger.advance(.25);
        check(ledger.poll(true) == 0 && initial == ledger.state(), "fractional gate cannot roll");
        ledger.advance(.5);
        check(ledger.poll(true) == 0 && initial == ledger.state(), "second fractional gate cannot roll");
        ledger.advance(1);
        ledger.poll(true);
        long after = ledger.state();
        check(after != initial, "one complete standard turn rolls once");
        for (int i=0; i<100; i++) {
            ledger.advance(1);
            check(ledger.poll(true) == 0 && ledger.state() == after, "same-time render gate does not reroll");
        }
        ledger.triggered();
        double clock = 1;
        ledger.rebase(-7); // simulate an eight-turn world rollback
        clock = -7;
        check(ledger.cooldown() == 20 && ledger.state() == after, "rewind does not reset cooldown or PRNG");
        for (int i=1; i<20; i++) {
            ledger.advance(++clock);
            check(ledger.cooldown() == 20-i && ledger.poll(true) == 0 && ledger.state() == after,
                    "cooldown suppresses roll during replayed time");
        }
        ledger.advance(++clock);
        check(ledger.cooldown() == 0, "after 20 newly played turns cooldown expires");
        ledger.poll(true);
        check(ledger.state() != after, "new opportunity after cooldown");
        // Disk representation roundtrips state without snapshotting it into world.
        ledger.triggered();
        ledger.advance(clock+7.5);
        ChronoflowCurseLedger loaded = new ChronoflowCurseLedger(1);
        loaded.restore(ledger.state(), ledger.cooldown(), ledger.opportunity());
        check(loaded.state() == ledger.state() && loaded.cooldown() == 12.5, "disk restore preserves remaining cooldown and RNG");
        loaded.advance(9000);
        check(loaded.cooldown() == 12.5, "load does not count time from an unrelated actor clock");
        loaded.advance(9007.5);
        check(loaded.cooldown() == 5, "after loading only actual played time advances");
        long loadedState = loaded.state();
        loaded.advance(10000);
        check(loaded.poll(false) == 0 && loaded.state() == loadedState, "ineligible missed turns do not draw");
        check(loaded.poll(true) == 0, "no backlog on becoming eligible at same time");
        loaded.advance(10001);
        loaded.poll(true);
        check(loaded.state() != loadedState, "one subsequent opportunity");
        ChronoflowCurseLedger legacy = new ChronoflowCurseLedger(1);
        legacy.restore(after, 27, 0);
        check(legacy.state() == after && legacy.cooldown() == 20, "old saved cooldown clamps without resetting stream");
        // Fixed-seed population, ignoring cooldown specifically to measure the
        // independent eligible-turn Bernoulli and fixed rewind length.
        ChronoflowCurseLedger sample = new ChronoflowCurseLedger(20270101L);
        sample.rebase(0);
        int events = 0;
        int eightTurnEvents = 0;
        final int n = 200000;
        for (int t=1; t<=n; t++) {
            sample.advance(t);
            int length = sample.poll(true);
            if (length > 0) {
                events++;
                if (length == 8) eightTurnEvents++;
            }
        }
        check(events > 5700 && events < 6300, "fixed-seed population near 3 percent");
        check(eightTurnEvents == events, "every curse requests exactly eight turns");
        check(java.util.Arrays.equals(rng, Random.captureState()), "curse sampling never mutates gameplay RNG");
        ChronoflowHistory history = new ChronoflowHistory(32, 1024, 16, ChronoflowRules.CURSE_REWIND_TURNS);
        for (int i=0; i<=10; i++) history.append(i, new byte[]{(byte)i});
        check(history.size() == 9 && history.back(10,8).time() == 2, "curse rolling window retains eight turns");
        history.boundary();
        history.append(20, new byte[]{1});
        history.append(22, new byte[]{2});
        check(history.back(22,8).time() == 20, "fresh boundary clamps to oldest available frame");
        check(history.back(22,1) == null, "no target within requested time");
        System.out.println("PASS: " + checks + " curse-ledger, independent RNG and eight-turn history checks");
        System.out.println("Curse deterministic sample: " + events + "/" + n + ", eight-turn events " + eightTurnEvents);
    }
}
