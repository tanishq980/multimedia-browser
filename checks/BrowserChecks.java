import java.util.*;
import static com.multimediabrowser.BrowserRules.*;
public class BrowserChecks {
    static int count;
    static void test(String label, boolean ok) {
        if (!ok) throw new AssertionError(label);
        count++;
        System.out.println("PASS | "+label);
    }
    public static void main(String[] args) {
        String site="https://open.spotify.com";
        String id="android.webkit.resource.PROTECTED_MEDIA_ID";
        String[] only={id};
        test("spotify page",canAskForMedia(site+"/track/1",site,only));
        test("https port",canAskForMedia(site,site+":443/",only));
        test("wrong top",!canAskForMedia("https://example.com",site,only));
        test("wrong origin",!canAskForMedia(site,site+".example.org",only));
        test("port",!canAskForMedia(site,site+":8080",only));
        test("plain http",!canAskForMedia(site,"http://open.spotify.com",only));
        test("userinfo",!canAskForMedia(site,"https://test@open.spotify.com",only));
        test("mixed",!canAskForMedia(site,site,new String[]{id,"android.webkit.resource.AUDIO_CAPTURE"}));
        test("camera",!canAskForMedia(site,site,new String[]{"android.webkit.resource.VIDEO_CAPTURE"}));
        test("missing page",!canAskForMedia(null,site,only));
        test("empty",!canAskForMedia(site,site,new String[]{}));
        test("malformed",!canAskForMedia(site,"not a URL",only));
        test("idle night",!needsNightRefresh(false,0,0,0,1,1));
        test("active night",needsNightRefresh(true,0,0,0,1,1));
        test("timer pending",needsNightRefresh(false,1,0,0,1,1));
        test("restore brightness",needsNightRefresh(false,0,.5f,0,1,1));
        test("restore gain",needsNightRefresh(false,0,0,0,.5f,1));
        test("expired",returnSummary(-1).contains("expired"));
        test("missing media",returnSummary(0).contains("No visible"));
        test("no gap signal",returnSummary(1).contains("No pause"));
        test("pause and resume",returnSummary(11).contains("Pause") && returnSummary(11).contains("resumed"));
        test("buffer signal",returnSummary(5).contains("Waiting"));
        test("network stall",returnSummary(17).contains("stall"));
        test("invalid flags",returnSummary(32).contains("expired"));
        var all=List.of("A","B","C","D");
        test("recent cap",recent("D",all,all).equals(List.of("D","A","B")));
        test("recent order",recent("B",List.of("C","B","C","D"),all).equals(List.of("B","C","D")));
        test("hide removed",recent("C",all,List.of("A","D")).equals(List.of("A","D")));
        test("empty switcher",recent("A",all,List.of()).isEmpty());
        test("same service",keepPage("A","A","",false,false));
        test("new service",!keepPage("A","B","",false,false));
        test("explicit search",!keepPage("A","A","song",false,false));
        test("after error",!keepPage("A","A","",true,false));
        test("switch pending",!keepPage("A","A","",false,true));
        test("unknown domain",!keepPage(null,"A","",false,false));
        test("2 GiB",lite(0,false,2147483648L));
        test("4 GiB",!lite(0,false,4294967296L));
        test("low RAM flag",lite(0,true,0));
        test("explicit lite",lite(1,false,4294967296L));
        test("explicit normal",!lite(2,true,1));
        test("cleanup opt in",!clearOnExit(false,true,false,1,0));
        test("first exit",clearOnExit(true,true,false,1,0));
        test("rotation",!clearOnExit(true,true,true,1,0));
        test("background",!clearOnExit(true,false,false,1,0));
        test("within one day",!clearOnExit(true,true,false,86400000L,1));
        test("next day",clearOnExit(true,true,false,86400001L,1));
        test("existing daily",cachePolicy(-1,true)==1);
        test("existing manual",cachePolicy(-1,false)==0);
        test("override legacy",cachePolicy(3,true)==3);
        test("unknown mode",cachePolicy(99,true)==0);
        test("manual no cleanup",!shouldClean(0,1,true,false,1,0));
        test("daily does not need storage",shouldClean(1,0,true,false,1,0));
        test("unavailable space",!shouldClean(2,0,true,false,1,0));
        test("invalid space",!shouldClean(3,-1,true,false,1,0));
        test("corrupt policy",!shouldClean(99,1,true,false,1,0));
        for(int i=2;i<=4;i++){
            long limit=(i==2?1L:i==3?2L:5L)*1073741824L;
            test("under threshold "+i,shouldClean(i,limit-1,true,false,1,0));
            test("at threshold "+i,!shouldClean(i,limit,true,false,1,0));
            test("over threshold "+i,!shouldClean(i,limit+1,true,false,1,0));
            test("paused "+i,!shouldClean(i,1,false,false,1,0));
            test("rotating "+i,!shouldClean(i,1,true,true,1,0));
            test("cooldown "+i,!shouldClean(i,1,true,false,86400000L,1));
            test("allowed next day "+i,shouldClean(i,1,true,false,86400001L,1));
        }
        System.out.println("PASS | "+count+" browser checks");
    }
}
