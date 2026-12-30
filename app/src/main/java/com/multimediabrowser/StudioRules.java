package com.multimediabrowser;
public final class StudioRules {
    private StudioRules() {}
    public static int advance(int i,int size,int repeat){
        if(i<0 || i>=size)return -1;
        if(repeat==1)return i;
        return i+1<size?i+1:repeat==2?0:-1;
    }
    public static int jump(int pos,int duration,boolean ahead){
        return (int)Math.max(0,Math.min((long)duration,(long)pos+(ahead?10000:-10000)));
    }
    public static int lyricTime(int pos,int offset){
        return (int)Math.min(Integer.MAX_VALUE,(long)pos-Math.max(-5000,Math.min(5000,offset)));
    }
    public static int band(int preset,int hz){
        if(hz<=0)return 0;
        switch(preset){
            case 1:return hz<=200?300:hz<=420?100:-100;
            case 2:return hz>=500 && hz<=4100?200:-100;
            case 3:return hz>=5500?250:hz>=2000?100:-50;
            default:return 0;
        }
    }
    public static boolean canInvite(int guests, boolean guest, boolean pending){
        return guests>=0 && guests<4 && !guest && !pending;
    }
    public static boolean frameValid(int track,int duration,int position,int playing){
        return track>=0 && track<30 && duration>0 && position>=0 && position<=duration &&
            (playing==0 || playing==1);
    }
    public static boolean remote(String cmd){
        if("NEXT".equals(cmd)||"PREV".equals(cmd)||"AHEAD".equals(cmd)||"BACK10".equals(cmd)||
           "VOLUP".equals(cmd)||"VOLDOWN".equals(cmd))return true;
        return "HOME".equals(cmd)||"PLAY".equals(cmd)||"PAUSE".equals(cmd)||
           "DIM".equals(cmd)||"LIGHT".equals(cmd)||"APPLE".equals(cmd)||"SPOTIFY".equals(cmd);
    }
}