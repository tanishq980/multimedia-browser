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
        System.out.println("PASS | "+count+" browser checks");
    }
}
