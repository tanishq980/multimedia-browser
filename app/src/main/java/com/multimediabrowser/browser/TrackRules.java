package com.multimediabrowser.browser;
import java.util.*;
public final class TrackRules {
    private TrackRules(){}
    public static String clean(String value){
        if(value==null)return "";
        String s=value.replaceAll("[\\p{Cc}\\p{Cf}\\s]+"," ").trim();
        if(s.length()>120 || s.matches("(?i).*(?:https?://|www\\.).*"))return "";
        return s;
    }
    public static String suggestion(String title,String artist){
        String name=clean(title), by=clean(artist);
        if(name.isEmpty() || by.isEmpty() || name.equalsIgnoreCase(by))return name;
        String both=clean(name+" · "+by);
        return both.isEmpty()?name:both;
    }
    public static String problem(Collection<String> existing,String value,int max){
        String term=clean(value);
        if(term.isEmpty())return "Enter a song or artist (up to 120 characters)";
        for(String entry:existing)if(clean(entry).equalsIgnoreCase(term))return "Already added";
        return existing.size()>=max?"Limit reached · "+max:"";
    }
}
