import static com.multimediabrowser.StudioRules.*;
public class StudioChecks {
    static int n;
    static void check(boolean ok){if(!ok)throw new AssertionError(n+1);n++;}
    public static void main(String[] args){
        check(advance(0,0,0)==-1);
        check(advance(1,3,0)==2);
        check(advance(2,3,0)==-1);
        check(advance(2,3,1)==2);
        check(advance(2,3,2)==0);
        check(advance(0,1,2)==0);
        check(jump(2000,20000,false)==0);
        check(jump(20000,30000,false)==10000);
        check(jump(2000,4000,true)==4000);
        check(jump(Integer.MAX_VALUE-1,Integer.MAX_VALUE,true)==Integer.MAX_VALUE);
        check(lyricTime(0,500)==-500);
        check(lyricTime(10000,-500)==10500);
        check(lyricTime(10000,6000)==5000);
        check(lyricTime(10000,-7000)==15000);
        check(band(0,200)==0);
        check(band(1,60)==300);
        check(band(1,9000)<0);
        check(band(2,1200)>0);
        check(band(3,10000)>0);
        check(band(5,200)==0);
        for(String action:new String[]{"HOME","APPLE","SPOTIFY","PLAY","PAUSE","DIM","LIGHT"})check(remote(action));
        for(String action:new String[]{"","PLAY X","STATE","OPEN","play",null})check(!remote(action));
        for(String a:new String[]{"NEXT","PREV","AHEAD","BACK10","VOLUP","VOLDOWN"})check(remote(a));
        check(!remote("NEXT URL")); check(!remote("VOLUME 100"));
        check(canInvite(0,false,false));check(canInvite(3,false,false));check(!canInvite(4,false,false));
        check(!canInvite(1,true,false));check(!canInvite(1,false,true));check(!canInvite(-1,false,false));
        check(frameValid(0,1,0,0));check(frameValid(29,500,500,1));check(!frameValid(30,500,500,1));
        check(!frameValid(-1,500,500,1));check(!frameValid(0,500,501,1));check(!frameValid(0,500,-1,1));
        check(!frameValid(0,0,0,1));check(!frameValid(0,500,0,2));
        System.out.println("PASS | "+n+" studio checks");
    }
}