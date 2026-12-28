package com.multimediabrowser;

import java.util.*;
import java.util.regex.*;

/** Small, deterministic rules shared by Android and the desktop test runner. */
public final class PlaybackRules {
    private PlaybackRules() {}
    private static final Pattern START = Pattern.compile("(?i)^(?:.*?\\s+)?(?:pehle|pahle|पहले|first)(?:\\s+(?:toh|तो))?\\s+(.+)$");
    private static final Pattern NEXT = Pattern.compile("(?i)\\s+(?:then|phir|fir|फिर|uske\\s+baad|उसके\\s+बाद)\\s+");
    private static final Pattern ADD = Pattern.compile("(?i)^(?:add\\s+to\\s+)?queue\\s+(.+)$");

    /** null means another command. Empty means invalid draft. */
    public static List<String> draft(String text, int existing) {
        String raw = text.trim();
        if (raw.matches("(?i)queue\\s+(?:kholo|खोलो)[.!?]*")) return null;
        Matcher explicit = ADD.matcher(raw);
        Matcher first = START.matcher(raw);
        String tail;
        if (explicit.matches()) tail = explicit.group(1);
        else if (first.matches() && NEXT.matcher(first.group(1)).find()) tail = first.group(1);
        else return null;
        List<String> entries = new ArrayList<>();
        for (String part : NEXT.matcher(tail).replaceAll("|").split("\\|")) {
            String item = part.trim();
            if (item.isEmpty()) continue;
            if (item.length()>120 || existing+entries.size()>=30) return Collections.emptyList();
            entries.add(item);
        }
        return entries;
    }

    public static final class Cue {
        public final int ms;
        public final String words;
        Cue(int ms, String words) { this.ms=ms; this.words=words; }
    }
    private static final Pattern TAG = Pattern.compile("\\[([0-9]{1,3}):([0-5][0-9])(?:[.:]([0-9]{1,3}))?\\]");
    public static List<Cue> parseLyrics(String text) {
        List<Cue> rows = new ArrayList<>();
        for (String line : text.split("\\r\\n|[\\r\\n]")) {
            if (rows.size()>=5000) break;
            Matcher m=TAG.matcher(line.replace("\uFEFF",""));
            String words=m.replaceAll("").trim();
            if (words.length()>250) words=words.substring(0,250);
            m.reset();
            while (rows.size()<5000 && m.find()) {
                String fraction=m.group(3);
                int ms=fraction==null ? 0 : Integer.parseInt((fraction+"00").substring(0,3));
                rows.add(new Cue((Integer.parseInt(m.group(1))*60+Integer.parseInt(m.group(2)))*1000+ms,words));
            }
        }
        Collections.sort(rows,(a,b)->Integer.compare(a.ms,b.ms));
        return rows;
    }
    public static String lineAt(List<Cue> rows, int ms) {
        int left=0,right=rows.size();
        while(left<right) {
            int mid=(left+right)>>>1;
            if(rows.get(mid).ms<=ms) left=mid+1; else right=mid;
        }
        return left==0 ? null : rows.get(left-1).words;
    }
    private static float unit(float x) {return Math.max(0f,Math.min(1f,x));}
    public static float gain(boolean active,long elapsed,long remaining,float fade,float cap) {
        if (!active) return unit(cap);
        float ramp=1f-unit(fade)*unit(elapsed/30000f);
        return unit(cap)*ramp*unit(remaining/60000f);
    }
}
