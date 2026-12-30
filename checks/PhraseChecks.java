import com.multimediabrowser.PhraseGate;
import java.util.*;
class PhraseChecks {
    static int n;
    static void check(boolean ok){if(!ok)throw new AssertionError(n);n++;}
    static byte[] detect(int level,int length,int gap){
        var detector=new PhraseGate();
        var x=new short[320];
        for(int i=0;i<length+65;i++){
            Arrays.fill(x,(short)(i<20||i>=20+length||i>=40&&i<40+gap?0:level));
            var result=detector.accept(x);
            if(result!=null)return result;
        }
        return null;
    }
    public static void main(String[] args){
        check(PhraseGate.command("Hey Sound, volume down").equals("volume down"));
        check(PhraseGate.command("hey sound queue Alpha then Beta").equals("queue Alpha then Beta"));
        check(PhraseGate.command("हे साउंड आवाज कम करो").equals("आवाज कम करो"));
        check(PhraseGate.command("Hey song volume up").isEmpty());
        check(PhraseGate.command("volume up").isEmpty());
        check(PhraseGate.command("hey soundtrack play").isEmpty());
        check(PhraseGate.command("Hey Sound").isEmpty());
        check(detect(0,130,0)==null);
        check(detect(500,8,0)==null);
        check(detect(240,500,0)==null);
        check(detect(80,60,10)!=null);
        var x=detect(746,110,12);
        check(x.length>110*640);
        check(x[9*640]==(byte)746&&x[9*640+1]==2);
        for(String word:new String[]{"play the song","play music","resume","gaana chalao","गाना चलाओ"})check(PhraseGate.transport(word).equals("play"));
        for(String word:new String[]{"stop the song","pause","stop music","gana band karo","गाना रोको"})check(PhraseGate.transport(word).equals("pause"));
        for(String word:new String[]{"stop listening","play my song","queue play then stop","stop timer"})check(PhraseGate.transport(word).isEmpty());
        for(int level:new int[]{0,20,45,60,80,100,150,250}){
            Random random=new Random(42);
            PhraseGate detector=new PhraseGate();
            short[] buf=new short[320];
            int count=0;
            for(int i=0;i<700;i++){
                int frame=i%300;
                for(int a=0;a<320;a++)buf[a]=(short)(random.nextGaussian()*level+
                    (frame>=110&&frame<200?700*Math.sin(.23*a):0));
                if(detector.accept(buf)!=null){
                    check(frame>=230 && frame<=236);
                    count++;
                }
            }
            check(count==2);
        }
        check(detect(60,90,27).length>90*640);
        check(PhraseGate.command("Hey साउंड   stop the song").equals("stop the song"));
        check(PhraseGate.command("hey song pause").isEmpty());
        for(String text:new String[]{"next","skip the song","agla gaana","अगला गाना"})check(PhraseGate.transport(text).equals("next"));
        check(PhraseGate.transport("previous song").equals("prev"));
        check(PhraseGate.transport("forward ten seconds").equals("ahead"));
        check(PhraseGate.transport("back 10 seconds").equals("back"));
        check(PhraseGate.transport("please pause the song").equals("pause"));
        check(PhraseGate.transport("play music please").equals("play"));
        check(PhraseGate.transport("play music by someone").isEmpty());
        check(PhraseGate.command("next track").isEmpty());
        var empty=new PhraseGate();
        for(int i=0;i<110;i++)empty.accept(new short[320]);
        check(empty.noInput());
        com.multimediabrowser.WakeShape detector=new com.multimediabrowser.WakeShape();
        float[][] a=detector.shortcut(detect(746,60,0));
        check(a.length==60);
        float[][] b=new float[60][16];
        for(float[] f:b)f[0]=1;
        check(com.multimediabrowser.WakeShape.choose(b,Arrays.asList(b,b))==0);
        check(com.multimediabrowser.WakeShape.choose(b,Arrays.asList(b,b,b,b))==-1);
        check(com.multimediabrowser.WakeShape.choose(b,Collections.emptyList())==-1);
        check(com.multimediabrowser.WakeShape.choose(new float[0][],Arrays.asList(b,b))==-1);
        check(detector.shortcut(new byte[640]).length==0);
        System.out.println("PASS | "+n+" phrase checks");
    }
}
