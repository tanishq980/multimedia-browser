package com.multimediabrowser;

import java.util.ArrayList;
import java.util.List;

/** No Android dependency. History stores provider names only, never request URLs. */
public final class BrowserRules {
    private BrowserRules() {}
    public static List<String> recent(String chosen, List<String> previous, List<String> visible) {
        List<String> result = new ArrayList<>();
        if (visible.contains(chosen)) result.add(chosen);
        for (String name : previous) {
            if (result.size() == 3) break;
            if (visible.contains(name) && !result.contains(name)) result.add(name);
        }
        return result;
    }
    public static boolean keepPage(String current, String requested, String query,
                                   boolean failed, boolean changing) {
        return !failed && !changing && query.trim().isEmpty() && requested.equals(current);
    }
    public static boolean lite(int mode, boolean lowRam, long totalBytes) {
        if (mode == 1) return true;
        if (mode == 2) return false;
        return lowRam || (totalBytes > 0 && totalBytes <= 2L*1024*1024*1024);
    }
    public static boolean clearOnExit(boolean enabled, boolean closing, boolean rotating,
                                     long now, long last) {
        return enabled && closing && !rotating && now>0 &&
                (last<=0 || now-last>=86400000L || now<last);
    }
}
