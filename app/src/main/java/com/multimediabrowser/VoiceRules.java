package com.multimediabrowser;
import java.util.*;
import java.util.regex.*;

public final class VoiceRules {
    private VoiceRules(){}
    public static String clean(String words){
        return words.trim().replaceFirst("(?iu)^(?:hey sound|हे साउंड)[ ,:]+","")
            .replaceFirst("[.!?।]+$","").replaceAll("\\s+"," ").trim();
    }
    public static List<String> entries(String raw,int size){
        String t=clean(raw).replaceFirst("(?iu)^(?:temporary queue|add to temporary queue|क्यू|queue mein|queue में) +","queue ");
        if(t.matches("(?iu)^(?:open queue|queue kholo|queue खोलो|queue|क्यू खोलो)$"))return null;
        t=t.replaceAll("(?iu),? +(?:and then|और फिर|aur phir|uske bad|उसके बाद|फिर|phir|fir|then) +"," then ");
        return PlaybackRules.draft(t,size);
    }
    public static int minutes(String cmd){
        Matcher m=Pattern.compile("(?iu)^(?:(?:sleep )?timer|टाइमर) (\\d{1,3})(?: minutes?| mins?| मिनट)?$").matcher(cmd);
        return m.matches()?Integer.parseInt(m.group(1)):-1;
    }
}
