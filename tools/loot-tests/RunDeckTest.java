import com.shatteredpixel.shatteredpixeldungeon.items.RunDeck;
import com.watabou.utils.Random;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Test the actual v3 Java sampler against the legacy game RNG on real Generator tables. */
public final class RunDeckTest {
    private static long checked;
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checked++;
    }

    private static Map<String,float[][]> tables(String path) throws Exception {
        String java = Files.readString(Path.of(path));
        Matcher m = Pattern.compile("\\b([A-Z0-9_]+)\\.defaultProbs(2)?\\s*=\\s*new float\\[\\]\\s*\\{([^}]*)}").matcher(java);
        Map<String,float[][]> tables = new LinkedHashMap<>();
        while (m.find()) {
            String[] parts = m.group(3).trim().split("\\s*,\\s*");
            float[] w = new float[parts.length];
            for(int i=0;i<w.length;i++) w[i]=Float.parseFloat(parts[i]);
            tables.computeIfAbsent(m.group(1), k->new float[2][])[m.group(2)==null ? 0 : 1]=w;
        }
        check(tables.size()>=19, "live source tables were extracted");
        return tables;
    }

    private static void vectors(String file, boolean emit) throws Exception {
        Map<String,float[][]> tables=tables(file);
        List<String> categoryNames = new ArrayList<>(tables.keySet());
        if (emit) {
            System.out.println("category\tseed\talt\tunique\tprimary\tsecondary\ttrace");
        }
        for (long seed=0; seed<10000; seed++) {
            // Every seed exercises the four key pools and one additional live table.
            LinkedHashSet<String> names = new LinkedHashSet<>(Arrays.asList("POTION","WAND","FOOD","ARTIFACT",categoryNames.get((int)(seed%categoryNames.size()))));
            for (String name:names) {
                float[][] table=tables.get(name);
                float[] a=table[0], b=table[1];
                boolean unique=name.equals("ARTIFACT");
                boolean initialAlt=b!=null && (seed&1)==1;
                long deckSeed=(seed*0x9e3779b97f4a7c15L) ^ 0x52454e4557454433L;
                float[] legacy=(initialAlt?b:a).clone();
                boolean alt=initialAlt;
                RunDeck.Cards current=new RunDeck.Cards(legacy, alt, deckSeed, 0);
                StringBuilder trace=new StringBuilder();
                for(int n=0;n<48;n++) {
                    int chosen;
                    Random.pushGenerator(deckSeed);
                    try {
                        for(int skip=0;skip<n;skip++) Random.Long();
                        chosen=Random.chances(legacy);
                        if(chosen<0&&!unique) {
                            if(b!=null) alt=!alt;
                            legacy=(alt?b:a).clone();
                            chosen=Random.chances(legacy);
                        }
                        if(chosen>=0) legacy[chosen]--;
                    } finally { Random.popGenerator(); }
                    RunDeck.Draw draw=RunDeck.draw(current,a,b,unique);
                    check(draw.slot==chosen, name+" slot at seed "+seed+" draw "+n);
                    check(Arrays.equals(legacy,draw.next.weights())&&draw.next.alternate==alt&&draw.next.drawn==n+1,
                            name+" remaining cards at seed "+seed+" draw "+n);
                    current=draw.next;
                    if(emit) {
                        if(chosen<0) trace.append("--");
                        else trace.append("0123456789abcdef".charAt(chosen>>>4)).append("0123456789abcdef".charAt(chosen&15));
                    }
                }
                if(emit) System.out.println(name+"\t"+Long.toUnsignedString(deckSeed,16)+"\t"+(initialAlt?1:0)+"\t"+(unique?1:0)+"\t"+csv(a)+"\t"+(b==null?"-":csv(b))+"\t"+trace);
            }
        }
    }

    private static String csv(float[] a) {
        StringJoiner j=new StringJoiner(",");
        for(float f:a) j.add(Integer.toString((int)f));
        return j.toString();
    }

    public static void main(String[] args) throws Exception {
        float[] w={2,3}; RunDeck.Cards card=new RunDeck.Cards(w,false,9L,0); w[0]=0;
        RunDeck one=new RunDeck(true,new float[]{1,0},new RunDeck.Cards[]{card,card});
        float[] clone=one.cards(0).weights(); clone[1]=0;
        check(one.cards(0).weights()[0]==2&&one.cards(0).weights()[1]==3,"deep immutable snapshots");
        RunDeck.Cards used=new RunDeck.Cards(new float[]{0,3},false,9L,2);
        RunDeck two=new RunDeck(false,new float[]{0,1},new RunDeck.Cards[]{used,used});
        RunDeck shared=one.sharing(1,two);
        check(shared.cards(0).equals(card)&&shared.cards(1).equals(used)&&shared.first,"shared only unique pool");
        check(!one.equals(shared)&&one.cards(1).equals(card),"snapshot unmodified");
        vectors(args[0],args.length>1&&args[1].equals("--deck-vectors"));
        System.err.println("PASS: "+checked+" deck slot/state checks across 10,000 Java RNG seeds");
    }
}
