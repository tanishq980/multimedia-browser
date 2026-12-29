import com.multimediabrowser.*;
import java.util.*;
public class VoiceChecks {
    static int n;
    static void check(boolean ok){ if(!ok)throw new AssertionError(++n); n++; }
    public static void main(String[] args){
        var pair=List.of("Alpha","Beta");
        check(pair.equals(VoiceRules.entries("Hey Sound, queue Alpha then Beta",0)));
        check(pair.equals(VoiceRules.entries("pehle Alpha phir Beta",28)));
        check(pair.equals(VoiceRules.entries("पहले Alpha फिर Beta",0)));
        check(pair.equals(VoiceRules.entries("temporary queue Alpha aur phir Beta",0)));
        check(VoiceRules.entries("queue Alpha then Beta",29).isEmpty());
        check(VoiceRules.entries("queue "+ "Z".repeat(121),0).isEmpty());
        check(VoiceRules.entries("queue kholo",0)==null);
        check(VoiceRules.entries("save playlist",0)==null);
        check(VoiceRules.minutes("timer 15 minutes")==15);
        check(VoiceRules.minutes("timer 1234")==-1);
        check(VoiceRules.minutes("टाइमर 5 मिनट")==5);
        var w=new WakeShape();
        for(int i=0;i<180;i++)if(w.accept(new short[320])!=null)throw new AssertionError("silence");
        float[][] a=new float[35][16], b=new float[35][16];
        for(int i=0;i<35;i++){a[i][1]=1;b[i][2]=1;}
        check(WakeShape.match(a,a,b,a));
        check(!WakeShape.match(a,a,b,b));
        check(WakeShape.distance(a,new float[60][16])==2);
        System.out.println("PASS | "+n+" voice checks + silence");
    }
}
