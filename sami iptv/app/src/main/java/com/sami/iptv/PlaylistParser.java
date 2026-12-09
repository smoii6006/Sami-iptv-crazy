package com.sami.iptv;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PlaylistParser {
    private PlaylistParser() {}
    public static Catalog parse(String text) {
        Catalog c=new Catalog(); String name="قناة", group="عام", logo="", id="";
        Pattern logoP=Pattern.compile("tvg-logo=\"([^\"]*)\"");
        Pattern groupP=Pattern.compile("group-title=\"([^\"]*)\"");
        Pattern idP=Pattern.compile("tvg-id=\"([^\"]*)\"");
        String[] lines=text.split("\\r?\\n");
        for(String raw:lines) {
            String line=raw.trim();
            if(line.startsWith("#EXTINF")) {
                int comma=line.lastIndexOf(',');
                name=comma>=0?line.substring(comma+1).trim():"قناة";
                Matcher m=logoP.matcher(line); logo=m.find()?m.group(1):"";
                m=groupP.matcher(line); group=m.find()?m.group(1):"عام";
                m=idP.matcher(line); id=m.find()?m.group(1):"";
            } else if((line.startsWith("http://")||line.startsWith("https://"))) {
                String low=(group+" "+name+" "+line).toLowerCase();
                String type=MediaEntry.LIVE;
                if(low.contains("movie")||low.contains("vod")||low.contains("film")||low.contains("أفلام")||low.contains("فيلم")) type=MediaEntry.MOVIE;
                MediaEntry e=new MediaEntry(id.isEmpty()?line:id,name,type,group,line,logo);
                if(type.equals(MediaEntry.MOVIE)) c.movies.add(e); else c.live.add(e);
                if(!c.liveCategories.contains(group)&&type.equals(MediaEntry.LIVE)) c.liveCategories.add(group);
                if(!c.movieCategories.contains(group)&&type.equals(MediaEntry.MOVIE)) c.movieCategories.add(group);
            }
        }
        return c;
    }
}
