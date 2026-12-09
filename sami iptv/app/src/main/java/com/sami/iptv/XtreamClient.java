package com.sami.iptv;

import com.google.gson.*;
import okhttp3.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class XtreamClient {
    private final OkHttpClient http=new OkHttpClient.Builder()
        .connectTimeout(15,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).build();
    private final Subscription sub;
    private final String base;
    public XtreamClient(Subscription s) {
        sub=s; base=s.host.trim().replaceAll("/+$","");
    }
    private String enc(String s) { try { return URLEncoder.encode(s,StandardCharsets.UTF_8.name()); } catch(Exception e) { return s; } }
    private String get(String query) throws Exception {
        String url=base+"/player_api.php?username="+enc(sub.username)+"&password="+enc(sub.password)+(query.isEmpty()?"":"&"+query);
        Request req=new Request.Builder().url(url).header("User-Agent","SAMI-IPTV/2.0").build();
        try(Response r=http.newCall(req).execute()) {
            if(!r.isSuccessful()||r.body()==null) throw new Exception("HTTP "+r.code());
            return r.body().string();
        }
    }
    private JsonArray array(String query) throws Exception {
        JsonElement e=JsonParser.parseString(get(query));
        if(!e.isJsonArray()) throw new Exception("استجابة مزود الخدمة غير متوقعة");
        return e.getAsJsonArray();
    }
    private String val(JsonObject o,String key) {
        JsonElement e=o.get(key); return e==null||e.isJsonNull()?"":e.getAsString();
    }
    private ArrayList<String> categories(String action) throws Exception {
        ArrayList<String> out=new ArrayList<>();
        for(JsonElement e:array("action="+action)) {
            JsonObject o=e.getAsJsonObject(); String n=val(o,"category_name");
            if(!n.isEmpty()) out.add(n);
        }
        return out;
    }
    private Map<String,String> categoryMap(String action) throws Exception {
        Map<String,String> out=new HashMap<>();
        for(JsonElement e:array("action="+action)) {
            JsonObject o=e.getAsJsonObject();
            out.put(val(o,"category_id"),val(o,"category_name"));
        }
        return out;
    }
    public Catalog loadCatalog() throws Exception {
        Catalog c=new Catalog();
        Map<String,String> liveMap=categoryMap("get_live_categories");
        Map<String,String> vodMap=categoryMap("get_vod_categories");
        Map<String,String> seriesMap=categoryMap("get_series_categories");
        c.liveCategories=new ArrayList<>(liveMap.values());
        c.movieCategories=new ArrayList<>(vodMap.values());
        c.seriesCategories=new ArrayList<>(seriesMap.values());
        for(JsonElement e:array("action=get_live_streams")) {
            JsonObject o=e.getAsJsonObject();
            String id=val(o,"stream_id"), ext=val(o,"container_extension"); if(ext.isEmpty())ext="ts";
            String url=base+"/live/"+enc(sub.username)+"/"+enc(sub.password)+"/"+id+(ext.isEmpty()?"": "."+ext);
            String cat=val(o,"category_name");if(cat.isEmpty())cat=liveMap.get(val(o,"category_id"));
            c.live.add(new MediaEntry(id,val(o,"name"),MediaEntry.LIVE,cat==null?"عام":cat,url,val(o,"stream_icon")));
        }
        for(JsonElement e:array("action=get_vod_streams")) {
            JsonObject o=e.getAsJsonObject();
            String id=val(o,"stream_id"), ext=val(o,"container_extension"); if(ext.isEmpty()) ext="mp4";
            String url=base+"/movie/"+enc(sub.username)+"/"+enc(sub.password)+"/"+id+"."+ext;
            String cat=val(o,"category_name");if(cat.isEmpty())cat=vodMap.get(val(o,"category_id"));
            MediaEntry m=new MediaEntry(id,val(o,"name"),MediaEntry.MOVIE,cat==null?"عام":cat,url,val(o,"stream_icon"));
            m.extension=ext; m.rating=val(o,"rating"); m.year=val(o,"year"); m.added=val(o,"added"); c.movies.add(m);
        }
        for(JsonElement e:array("action=get_series")) {
            JsonObject o=e.getAsJsonObject();
            String cat=val(o,"category_name");if(cat.isEmpty())cat=seriesMap.get(val(o,"category_id"));
            MediaEntry s=new MediaEntry(val(o,"series_id"),val(o,"name"),MediaEntry.SERIES,cat==null?"عام":cat,"",val(o,"cover"));
            s.plot=val(o,"plot"); s.year=val(o,"releaseDate"); s.rating=val(o,"rating"); s.added=val(o,"last_modified"); c.series.add(s);
        }
        return c;
    }
    public JsonObject loadVodDetails(String vodId) throws Exception {
        JsonObject root=JsonParser.parseString(get("action=get_vod_info&vod_id="+enc(vodId))).getAsJsonObject();
        return root.has("info")&&root.get("info").isJsonObject()?root.getAsJsonObject("info"):root;
    }
    public JsonObject loadSeriesDetails(String seriesId) throws Exception {
        return loadSeriesData(seriesId).info;
    }
    public ArrayList<MediaEntry> loadEpisodes(String seriesId) throws Exception {
        return loadSeriesData(seriesId).episodes;
    }
    public SeriesData loadSeriesData(String seriesId) throws Exception {
        JsonObject root=JsonParser.parseString(get("action=get_series_info&series_id="+enc(seriesId))).getAsJsonObject();
        SeriesData data=new SeriesData();
        data.info=root.has("info")&&root.get("info").isJsonObject()?root.getAsJsonObject("info"):new JsonObject();
        String seriesName=val(data.info,"name");
        if(root.has("episodes")&&root.get("episodes").isJsonObject()) {
            JsonObject seasons=root.getAsJsonObject("episodes");
            for(String seasonKey:seasons.keySet()) {
                JsonArray eps=seasons.getAsJsonArray(seasonKey);
                for(JsonElement e:eps) {
                    JsonObject o=e.getAsJsonObject();
                    String id=val(o,"id"), ext=val(o,"container_extension"); if(ext.isEmpty()) ext="mp4";
                    MediaEntry ep=new MediaEntry(id,val(o,"title"),MediaEntry.EPISODE,seriesName,
                        base+"/series/"+enc(sub.username)+"/"+enc(sub.password)+"/"+id+"."+ext,"");
                    ep.parentId=seriesId; ep.season=seasonKey; ep.extension=ext; ep.episodeNum=val(o,"episode_num"); data.episodes.add(ep);
                }
            }
        }
        data.episodes.sort((a,b)->{
            int sa=parseInt(a.season), sb=parseInt(b.season);
            if(sa!=sb)return Integer.compare(sa,sb);
            return Integer.compare(parseInt(a.episodeNum),parseInt(b.episodeNum));
        });
        return data;
    }
    private int parseInt(String v){try{return Integer.parseInt(v);}catch(Exception e){return 0;}}
}
