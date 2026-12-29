import java.util.*;
import static com.multimediabrowser.PlaybackRules.*;
public class SoundChecks {
    static int n=0;
    static void check(String label,boolean ok) {
        if(!ok) throw new AssertionError(label);
        n++;
        System.out.println("PASS | "+label);
    }
    static void draftIs(String expr,String... expected) {
        check(expr,Arrays.asList(expected).equals(draft(expr,0)));
    }
    public static void main(String[] args) {
        draftIs("pehle toh Alpha phir Beta","Alpha","Beta");
        draftIs("mood off hai pehle Alpha fir Beta uske baad Gamma","Alpha","Beta","Gamma");
        draftIs("पहले तो A फिर B उसके बाद C","A","B","C");
        draftIs("First A THEN B","A","B");
        draftIs("add to queue A | B","A","B");
        draftIs("queue A then A","A","A");
        draftIs("queue | |");
        check("open queue",draft("queue kholo!",0)==null);
        check("ordinary search",draft("First light",0)==null);
        check("30 allowed",draft("queue A",29).size()==1);
        check("31 blocked",draft("queue A|B",29).isEmpty());
        check("120 allowed",draft("queue "+"a".repeat(120),0).size()==1);
        check("121 blocked",draft("queue "+"a".repeat(121),0).isEmpty());
        var rows=parseLyrics("[ar:Test]\r\n[00:02.123][00:03]B\n[00:01.5]A\n[00:03]C\n[00:60]bad");
        check("multiple tags and invalid seconds",rows.size()==4);
        check("no early cue",lineAt(rows,1499)==null);
        check("tenths",lineAt(rows,1500).equals("A"));
        check("fraction boundary",lineAt(rows,2122).equals("A"));
        check("milliseconds",lineAt(rows,2123).equals("B"));
        check("last equal timestamp wins",lineAt(rows,3000).equals("C"));
        check("BOM and hundredths",parseLyrics("\uFEFF[01:01.23]X").get(0).ms==61230);
        check("cue cap",parseLyrics("[00:01]X\n".repeat(5001)).size()==5000);
        check("line cap",parseLyrics("[00:00]"+"a".repeat(251)).get(0).words.length()==250);
        check("idle level",gain(false,30000,0,.55f,.75f)==.75f);
        check("initial level",gain(true,0,60000,.55f,1)==1f);
        check("30s ramp",Math.abs(gain(true,30000,90000,.55f,1)-.45f)<.0001);
        check("timer end",gain(true,60000,0,.55f,1)==0);
        for (int sec:new int[]{60,900,1800,3600}) {
            float prev=1f;
            for(long t=0;t<=sec*1000;t+=100) {
                float g=gain(true,t,sec*1000-t,.55f,1f);
                if(!(g>=0 && g<=prev)) throw new AssertionError("gain at "+t);
                prev=g;
            }
            check("monotone fade "+sec+"s",prev==0f);
        }
        System.out.println("PASS | "+n+" offline checks");
    }
}
