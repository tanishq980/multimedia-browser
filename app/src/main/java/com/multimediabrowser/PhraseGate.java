package com.multimediabrowser;

import java.util.Arrays;
import java.util.regex.*;

/** 16 kHz mono PCM. Retain 240 ms before onset, discard long continuous noise. */
public final class PhraseGate {
    private static final int N=320, PRE=12, MAX=400;
    private final short[] ring=new short[N*PRE];
    private final byte[] audio=new byte[(MAX+PRE+20)*N*2];
    private int cursor, above, quiet, frames, bytes, age;
    private boolean skipping;
    private double floor=38;
    private final double[] baseline=new double[10];
    private int silent;
    public boolean noInput(){return silent>=100;}
    public boolean capturing(){return frames>0;}
    public boolean waitingForQuiet(){return skipping;}
    private void calibrate(){
        Arrays.sort(baseline);
        floor=Math.max(8,baseline[2]);
    }
    private static final Pattern PREFIX=Pattern.compile("(?iu)^(?:hey[ ,]+sound|हे[ ,]+sound|hey[ ,]+साउंड|हे साउंड|हे साउण्ड|हे साउंड्)[,.:!?\\s-]+(.+)$");
    public static String command(String words){
        Matcher m=PREFIX.matcher(words.trim().replaceAll("\\s+"," "));
        return m.matches()?m.group(1).trim():"";
    }
    public static String transport(String raw){
        String t=VoiceRules.clean(raw).toLowerCase(java.util.Locale.ROOT).replace(",","").trim()
            .replaceFirst("^please +","").replaceFirst(" +please$","");
        if(t.matches("(?:play|resume|start)(?: (?:the )?(?:song|music|track))?|(?:gaana|gana|song|music) (?:chalao|chala do|play karo)|गाना (?:चलाओ|चला दो)"))return "play";
        if(t.matches("(?:stop|pause)(?: (?:the )?(?:song|music|track))?|(?:gaana|gana|song|music) (?:roko|rok do|band karo|pause karo)|गाना (?:रोको|बंद करो)"))return "pause";
        if(t.matches("(?:next|skip)(?: (?:the )?(?:song|track))?|agla (?:gana|gaana)|अगला गाना"))return "next";
        if(t.matches("(?:previous|last)(?: (?:song|track))?|pichla (?:gana|gaana)|पिछला गाना"))return "prev";
        if(t.matches("(?:forward|ahead) (?:ten|10) seconds?"))return "ahead";
        if(t.matches("back (?:ten|10) seconds?"))return "back";
        return "";
    }
    private void append(short[] pcm,int offset){
        for(int k=offset;k<offset+N;k++){
            audio[bytes++]=(byte)pcm[k];
            audio[bytes++]=(byte)(pcm[k]>>8);
        }
    }
    public byte[] accept(short[] pcm){
        double energy=0;
        for(short value:pcm) energy+=(double)value*value;
        double rms=Math.sqrt(energy/N);
        silent=rms<1?silent+1:0;
        baseline[age%10]=rms;
        if(age<10){age++;if(age==10)calibrate();return null;}
        age++;
        boolean loud=rms>Math.max(28,1.85*floor);
        System.arraycopy(pcm,0,ring,cursor*N,N);
        cursor=(cursor+1)%PRE;

        if(skipping){
            if(age%10==0)calibrate();
            quiet=loud?0:quiet+1;
            if(quiet>=20){skipping=false;quiet=0;}
            return null;
        }
        if(frames==0){
            if(!loud)floor+=(rms<floor?.22:.055)*(rms-floor);
            above=loud?above+1:0;
            if(above<3)return null;
            above=0;bytes=0;quiet=0;frames=3;
            for(int i=0;i<PRE;i++)append(ring,((cursor+i)%PRE)*N);
            return null;
        }
        append(pcm,0);frames++;
        quiet=loud?0:quiet+1;
        if(quiet>=31){
            int duration=frames-quiet;
            frames=quiet=0;
            if(duration<17)return null;
            Arrays.fill(audio,bytes,bytes+12*N*2,(byte)0);return Arrays.copyOf(audio,bytes+12*N*2);
        }
        if(frames>=MAX){calibrate();frames=quiet=0;skipping=true;}
        return null;
    }
}
