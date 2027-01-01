import com.shatteredpixel.shatteredpixeldungeon.items.ArtifactReservations;
import com.shatteredpixel.shatteredpixeldungeon.items.RunDeck;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
public class ArtifactReservationsTest {
    public static void main(String[] args) {
        float[] weights={1,1,0,1,1,0,1,1,1,1,1,1,1,1};
        int checks=0;
        for(long seed=0;seed<10000;seed++) {
            RunDeck.Cards initial=new RunDeck.Cards(weights,false,seed,0), content=initial;
            Set<Integer> expected=new HashSet<>();
            int n=(int)(seed%13);
            for(int j=0;j<n;j++) {
                RunDeck.Draw draw=RunDeck.draw(content,weights,null,true);
                if(draw.slot>=0) expected.add(draw.slot);
                content=draw.next;
            }
            ArtifactReservations plan=ArtifactReservations.fromPreview(initial,content);
            RunDeck.Cards gameplay=plan.maskGameplay(initial);
            Set<Integer> seen=new HashSet<>();
            for(int j=0;j<weights.length+2;j++) {
                RunDeck.Draw draw=RunDeck.draw(gameplay,weights,null,true);
                if(draw.slot>=0 && (expected.contains(draw.slot)||!seen.add(draw.slot)))
                    throw new AssertionError("runtime consumed reserved/duplicate artifact");
                gameplay=draw.next;
                checks++;
            }
            RunDeck.Cards replay=initial;
            for(int j=0;j<n;j++) {
                RunDeck.Draw draw=RunDeck.draw(replay,weights,null,true);
                if(draw.slot>=0) plan.requirePlanned(draw.slot);
                replay=draw.next;
                checks++;
            }
            if(!replay.equals(content)) throw new AssertionError("content draw changed");
            if(!Arrays.equals(plan.mask(),new ArtifactReservations(plan.mask()).mask()))
                throw new AssertionError("roundtrip mask");
        }
        System.out.println("PASS: "+checks+" reservation draws across 10000 synthetic artifact deck seeds");
    }
}
