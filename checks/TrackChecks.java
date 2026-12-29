import com.multimediabrowser.browser.TrackRules;
import java.util.*;
class TrackChecks {
    static int n;
    static void check(boolean ok){if(!ok)throw new AssertionError(n+1);n++;}
    public static void main(String[] args){
        check(TrackRules.suggestion(null,null).isEmpty());
        check(TrackRules.suggestion("", "Name").isEmpty());
        check(TrackRules.suggestion("Title","Name").equals("Title · Name"));
        check(TrackRules.suggestion("Artist","artist").equals("Artist"));
        check(TrackRules.clean("  अपनी   धुन \n").equals("अपनी धुन"));
        check(TrackRules.clean("A\t   B").equals("A B"));
        check(TrackRules.clean("https://example.org/").isEmpty());
        check(TrackRules.clean("x".repeat(121)).isEmpty());
        check(TrackRules.suggestion("x".repeat(120),"Artist").length()==120);
        check(!TrackRules.problem(List.of("Title"),"  TITLe ",30).isEmpty());
        check(!TrackRules.problem(List.of()," ",30).isEmpty());
        for(int max:new int[]{30,40}){
            check(TrackRules.problem(Collections.nCopies(max-1,"Other"),"New",max).isEmpty());
            check(!TrackRules.problem(Collections.nCopies(max,"Other"),"New",max).isEmpty());
        }
        System.out.println("PASS | "+n+" track checks");
    }
}
