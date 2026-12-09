package com.sami.iptv;

public class MediaEntry {
    public static final String LIVE="live", MOVIE="movie", SERIES="series", EPISODE="episode";
    public String id="", name="", type=LIVE, category="", url="", logo="", plot="", year="", rating="";
    public String parentId="", extension="", season="", added="", episodeNum="";
    public MediaEntry() {}
    public MediaEntry(String id, String name, String type, String category, String url, String logo) {
        this.id=id; this.name=name; this.type=type; this.category=category; this.url=url; this.logo=logo;
    }
    public String key() { return type + ":" + (id == null || id.isEmpty() ? url : id); }
}
