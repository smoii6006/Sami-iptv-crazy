package com.sami.iptv;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

public class InfoService {
    private static final OkHttpClient HTTP=new OkHttpClient.Builder().callTimeout(12,TimeUnit.SECONDS).build();
    public interface Callback { void done(String weather, String prayers); }
    public static void load(Callback cb) {
        new Thread(() -> {
            String weather="الطقس غير متاح", prayers="مواقيت الصلاة غير متاحة";
            try {
                String w=get("https://api.open-meteo.com/v1/forecast?latitude=24.7136&longitude=46.6753&current=temperature_2m,weather_code&timezone=Asia%2FRiyadh");
                JsonObject current=JsonParser.parseString(w).getAsJsonObject().getAsJsonObject("current");
                int code=current.get("weather_code").getAsInt();
                String desc=weatherDescription(code);
                weather="الرياض · "+current.get("temperature_2m").getAsString()+"° · "+desc;
            } catch(Exception ignored) {}
            try {
                String url="https://api.aladhan.com/v1/timingsByCity?city="+URLEncoder.encode("Riyadh","UTF-8")
                    +"&country="+URLEncoder.encode("Saudi Arabia","UTF-8")+"&method=4";
                JsonObject data=JsonParser.parseString(get(url)).getAsJsonObject().getAsJsonObject("data");
                JsonObject t=data.getAsJsonObject("timings");
                prayers="الفجر "+t.get("Fajr").getAsString()+"  ·  الظهر "+t.get("Dhuhr").getAsString()
                    +"  ·  العصر "+t.get("Asr").getAsString()+"  ·  المغرب "+t.get("Maghrib").getAsString()
                    +"  ·  العشاء "+t.get("Isha").getAsString();
            } catch(Exception ignored) {}
            cb.done(weather,prayers);
        }).start();
    }
    private static String weatherDescription(int code) {
        if(code==0)return "صحو";
        if(code<=3)return "غائم جزئياً";
        if(code==45||code==48)return "ضباب";
        if(code>=51&&code<=67)return "أمطار خفيفة";
        if(code>=71&&code<=77)return "ثلوج";
        if(code>=80&&code<=82)return "زخات مطر";
        if(code>=95)return "عواصف رعدية";
        return "حالة الطقس";
    }
    private static String get(String url) throws Exception {
        Request req=new Request.Builder().url(url).header("User-Agent","SAMI-IPTV/2.0").build();
        try(Response r=HTTP.newCall(req).execute()) {
            if(!r.isSuccessful()||r.body()==null) throw new Exception("HTTP "+r.code());
            return r.body().string();
        }
    }
}
