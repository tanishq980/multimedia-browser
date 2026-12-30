package com.multimediabrowser;

import java.util.ArrayList;
import java.util.List;

/** No Android dependency. History stores provider names only, never request URLs. */
public final class BrowserRules {
    private BrowserRules() {}
    public static boolean promptSession(int size, int completed, int index, int repeat,
                                        boolean asked, boolean guest) {
        return !asked && !guest && size>=1 && size<=30 && completed==size &&
               index==size-1 && repeat==0;
    }
    public static List<String> unusedAudio(List<String> removed, List<String> retained) {
        java.util.Set<String> unused=new java.util.LinkedHashSet<>(removed);
        unused.removeAll(retained);
        return new ArrayList<>(unused);
    }
    public static int timeline(int pos, int duration) {
        if (duration <= 0) return -1;
        return (int)(Math.min(duration,Math.max(pos,0))*1000L/duration);
    }
    public static boolean keySeek(boolean user, boolean dragging, boolean ready, boolean guest) {
        return user && !dragging && ready && !guest;
    }
    public static String compactStatus(boolean playing, boolean toggle, int seconds, int duration) {
        String state = playing ? "Playing" : toggle ? "Paused" : "Web player";
        if (duration <= 0) return state;
        int t=Math.max(0,Math.min(duration,seconds));
        return String.format(java.util.Locale.ROOT,"%d:%02d / %d:%02d",t/60,t%60,duration/60,duration%60);
    }
    public static List<String> uniqueQueue(List<String> entries) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        List<String> result = new ArrayList<>();
        for (String q : entries) {
            String key = q.trim().toLowerCase(java.util.Locale.ROOT);
            if (!key.isEmpty() && seen.add(key)) result.add(q);
        }
        return result;
    }
    public static boolean keepLocal(boolean optIn, boolean playing, boolean following,
                                     boolean closing, boolean rotating) {
        return optIn && playing && !following && !closing && !rotating;
    }
    public static boolean sameSearch(String current, String target, String query, boolean failed) {
        return !failed && query != null && !query.trim().isEmpty() && target != null &&
            target.startsWith("https://") && target.equals(current);
    }
    public static int fadeDelay(boolean moving, boolean background) {
        if (background) return 250;
        return moving ? 50 : 250;
    }
    // Only repeat a provider GET that Sound itself generated. Never replay a sign-in form.
    public static long retryDelay(String target, String failed, String method, int attempts) {
        if (target == null || !target.startsWith("https://") || !target.equals(failed)
                || !"GET".equals(method) || attempts < 0 || attempts >= 2) return 0L;
        return attempts == 0 ? 2500L : 7500L;
    }
    public static boolean cacheDue(int mode, boolean closing, boolean rotating, long now, long last) {
        return mode >= 1 && mode <= 4 && clearOnExit(true,closing,rotating,now,last);
    }
    public static long nextProbe(boolean command, boolean checking, boolean expanded,
                                 boolean mini, boolean lite) {
        if (command) return 400L;
        if (checking) return 1400L;
        if (expanded) return lite ? 1800L : 1200L;
        if (mini) return lite ? 4000L : 2500L;
        return lite ? 8000L : 5000L;
    }
    public static boolean retainHistory(int bytes) {
        return bytes>0 && bytes<=192*1024;
    }
    public static boolean needsNightRefresh(boolean active, long timer, float alpha,
                                            float target, float gain, float limit) {
        return active || timer != 0 || alpha != target || gain != limit;
    }
    public static String returnSummary(int bits) {
        if (bits < 0 || bits > 31) return "Check expired or page changed.";
        if ((bits & 1) == 0) return "No visible player signal. Audio may still be playing.";
        String result = "Player detected.";
        if ((bits & 2) != 0) result += " Pause event.";
        if ((bits & 4) != 0) result += " Waiting for data.";
        if ((bits & 8) != 0) result += " Playback started or resumed.";
        if ((bits & 16) != 0) result += " Network stall event.";
        if (bits == 1) result += " No pause or buffering event observed.";
        return result;
    }
    private static boolean spotify(String url) {
        if (url == null) return false;
        try {
            java.net.URI u = java.net.URI.create(url);
            String authority = u.getRawAuthority();
            return "https".equalsIgnoreCase(u.getScheme()) &&
                ("open.spotify.com".equalsIgnoreCase(authority) ||
                 "open.spotify.com:443".equalsIgnoreCase(authority));
        } catch (IllegalArgumentException malformed) { return false; }
    }
    public static boolean canAskForMedia(String page, String origin, String[] resources) {
        return spotify(page) && spotify(origin) && resources != null && resources.length == 1 &&
            "android.webkit.resource.PROTECTED_MEDIA_ID".equals(resources[0]);
    }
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
    public static int cachePolicy(int saved,boolean previousDaily){
        if(saved==-1)return previousDaily?1:0;
        return saved>=0 && saved<=4?saved:0;
    }
    public static boolean shouldClean(int policy,long free,boolean closing,boolean rotating,long now,long last){
        long limit=policy==2?1L:policy==3?2L:policy==4?5L:0L;
        boolean eligible=policy==1 || (limit>0 && free>0 && free<limit*1073741824L);
        return clearOnExit(eligible,closing,rotating,now,last);
    }
    public static boolean clearOnExit(boolean enabled, boolean closing, boolean rotating,
                                     long now, long last) {
        return enabled && closing && !rotating && now>0 &&
                (last<=0 || now-last>=86400000L || now<last);
    }
}
