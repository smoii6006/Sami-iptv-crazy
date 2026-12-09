package com.sami.iptv;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final int GREEN=Color.rgb(0,200,120), BG=Color.rgb(8,13,11), PANEL=Color.rgb(17,27,22);
    private final Handler handler=new Handler();
    private final Gson gson=new Gson();
    private AppStore store;
    private Catalog catalog=new Catalog();
    private LinearLayout root, body, header;
    private ProgressDialog progress;
    private String currentTab="home", activeCategory="الكل", activeSubscriptionName="";
    private String weatherText="الرياض · جاري تحميل الطقس";
    private final String[] prayerNames={"الفجر","الظهر","العصر","المغرب","العشاء"};
    private String[] prayerValues={"--:--","--:--","--:--","--:--","--:--"};
    private boolean showFavorites=false, alphabetical=false;
    private String pendingLocalSubscriptionId="";
    private final Runnable clockTick=new Runnable(){@Override public void run(){
        TextView clock=findViewById(9001);
        if(clock!=null) clock.setText(formatRiyadhTime());
        handler.postDelayed(this,30000);
    }};

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store=new AppStore(this);
        showShell("الرئيسية");
        loadInfo();
        loadActiveSubscription();
    }
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(clockTick);handler.post(clockTick);}
    @Override protected void onPause(){super.onPause();handler.removeCallbacks(clockTick);}

    private TextView label(String s,int size,int color) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL); t.setIncludeFontPadding(true); return t;
    }
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private GradientDrawable buttonBackground(int color, boolean focused) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(14);
        d.setStroke(focused?3:1,focused?0xFF55F0B0:0xFF263B31); return d;
    }
    private void paintButton(Button b, boolean focused) {
        b.setBackground(buttonBackground(focused?0xFF087A50:PANEL,focused));
        b.setTextColor(focused?Color.WHITE:0xFFEAF5EF);
        b.setElevation(focused?5f:0f);
    }
    private Button btn(String s,Runnable action) {
        Button b=new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(Color.WHITE); b.setMinHeight(54); b.setFocusable(true); b.setFocusableInTouchMode(true); b.setPadding(18,8,18,8);
        paintButton(b,false);
        b.setOnFocusChangeListener((v,f)->paintButton(b,f||b.isSelected()));
        b.setOnHoverListener((v,event)->{ if(event.getAction()==android.view.MotionEvent.ACTION_HOVER_ENTER)paintButton(b,true); else if(event.getAction()==android.view.MotionEvent.ACTION_HOVER_EXIT)paintButton(b,b.hasFocus()||b.isSelected()); return false; });
        b.setOnClickListener(v->action.run()); return b;
    }
    private void markNav(Button b, boolean active) { b.setSelected(active); paintButton(b,active||b.hasFocus()); }
    private void showShell(String title) {
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(28,18,28,18); root.setBackgroundColor(BG);
        setContentView(root);
        header=new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL); header.setOrientation(LinearLayout.HORIZONTAL);
        TextView brand=label("SAMI KORA",27,GREEN); brand.setTypeface(null,Typeface.BOLD);
        header.addView(brand,new LinearLayout.LayoutParams(0,60,1));
        TextView clock=label("",19,Color.WHITE); clock.setId(9001); header.addView(clock,lp(130,60));
        root.addView(header,lp(-1,60));
        LinearLayout nav=new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setGravity(Gravity.CENTER_VERTICAL);
        String[] navNames={"الرئيسية","مباشر","مسلسلات","أفلام","بحث","الاشتراكات","تحديث"};
        Runnable[] navActions={()->showHome(),()->showLive(),()->showSeries(),()->showMovies(),()->search(),()->manageSubscriptions(),()->loadActiveSubscription()};
        String[] navKeys={"home","live","series","movies","search","subscriptions","refresh"};
        for(int i=0;i<navNames.length;i++){ Button item=btn(navNames[i],navActions[i]); markNav(item,currentTab.equals(navKeys[i])); LinearLayout.LayoutParams np=lp(-2,54); np.rightMargin=7; nav.addView(item,np); }
        root.addView(nav,lp(-1,62));
        body=new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        handler.removeCallbacks(clockTick); handler.post(clockTick);
    }
    private void sectionTitle(String s) {
        TextView t=label(s,21,Color.WHITE); t.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams p=lp(-1,54); p.topMargin=16; p.bottomMargin=7; body.addView(t,p);
    }
    private String formatRiyadhTime() {
        java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("hh:mm a",new Locale("ar"));
        f.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Riyadh"));
        return f.format(new java.util.Date());
    }
    private void loadInfo() {
        InfoService.load((w,times)->runOnUiThread(()->{weatherText=w;prayerValues=times;if(currentTab.equals("home"))showHome();}));
    }
    private void loadActiveSubscription() {
        ArrayList<Subscription> all=store.subscriptions();
        if(all.isEmpty()){showHome();return;}
        String id=store.activeSubscriptionId();
        Subscription active=null;
        for(Subscription s:all) if(s.id.equals(id)){active=s;break;}
        if(active==null){active=all.get(0);store.setActiveSubscriptionId(active.id);}
        activeSubscriptionName=active.name;
        loadSubscription(active);
    }
    private void loadSubscription(Subscription s) {
        activeSubscriptionName=s.name;
        String endpoint=s.host;
        if(isLocalEndpoint(endpoint) && android.os.Build.VERSION.SDK_INT>=37 &&
            checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK")!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
            pendingLocalSubscriptionId=s.id;
            requestPermissions(new String[]{"android.permission.ACCESS_LOCAL_NETWORK"},731);
            return;
        }
        setBusy(true,"جارٍ تحميل القنوات والأفلام والمسلسلات...");
        new Thread(()->{
            try {
                Catalog result=new XtreamClient(s).loadCatalog();
                runOnUiThread(()->{catalog=result;applySavedOrders();setBusy(false,null);showHome();});
            } catch(Exception e){runOnUiThread(()->{setBusy(false,null);message("تعذر تحميل الاشتراك",e.getMessage());showHome();});}
        }).start();
    }
    private boolean isLocalEndpoint(String endpoint) {
        if(endpoint==null)return false;
        String host;
        try { host=android.net.Uri.parse(endpoint).getHost(); } catch(Exception e) { return false; }
        if(host==null)return false;
        String x=host.toLowerCase(Locale.ROOT);
        return x.equals("localhost")||x.equals("127.0.0.1")||x.startsWith("192.168.")||
            x.startsWith("10.")||x.matches("172\\.(1[6-9]|2[0-9]|3[01])\\..*")||x.endsWith(".local");
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if(requestCode==731 && results.length>0 && results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED) {
            for(Subscription s:store.subscriptions()) if(s.id.equals(pendingLocalSubscriptionId)) { loadSubscription(s); break; }
            pendingLocalSubscriptionId="";
        } else if(requestCode==731) {
            message("لم يتم منح الصلاحية","لن يعمل الاشتراك الموجود على الشبكة المحلية دون السماح بالوصول إليها.");
            pendingLocalSubscriptionId="";
        }
    }
    private void setBusy(boolean show,String msg) {
        if(show){if(progress==null){progress=new ProgressDialog(this);progress.setCancelable(false);}progress.setMessage(msg);if(!progress.isShowing())progress.show();}
        else if(progress!=null&&progress.isShowing())progress.dismiss();
    }
    private void message(String title,String msg) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg==null?"حدث خطأ غير معروف":msg).setPositiveButton("حسناً",null).show();
    }
    private void showHome() {
        currentTab="home";showShell("الرئيسية");
        LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(22,18,22,18);
        info.setBackground(buttonBackground(PANEL,false));
        TextView weather=label(weatherText,20,Color.WHITE); weather.setTypeface(null,Typeface.BOLD);
        info.addView(weather,lp(-1,48));
        TextView prayerHeading=label("مواقيت الصلاة اليوم",17,0xFF9BE9C6); prayerHeading.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams ph=lp(-1,38); ph.topMargin=8; info.addView(prayerHeading,ph);
        LinearLayout prayerRow=new LinearLayout(this); prayerRow.setOrientation(LinearLayout.HORIZONTAL); prayerRow.setGravity(Gravity.CENTER);
        int next=nextPrayerIndex();
        for(int i=0;i<prayerNames.length;i++){
            LinearLayout tile=new LinearLayout(this); tile.setOrientation(LinearLayout.VERTICAL); tile.setGravity(Gravity.CENTER);
            tile.setPadding(8,12,8,12); tile.setBackground(buttonBackground(i==next?0xFF087A50:0xFF1B2922,i==next));
            TextView pn=label(prayerNames[i],17,Color.WHITE); pn.setGravity(Gravity.CENTER); pn.setTypeface(null,Typeface.BOLD);
            TextView pt=label(prayerValues[i],19,Color.WHITE); pt.setGravity(Gravity.CENTER);
            tile.addView(pn,lp(-1,34)); tile.addView(pt,lp(-1,38));
            LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,88,1); tp.setMargins(5,4,5,4); prayerRow.addView(tile,tp);
        }
        LinearLayout.LayoutParams pr=lp(-1,100); pr.topMargin=4; info.addView(prayerRow,pr);
        if(next>=0){ TextView upcoming=label("الصلاة القادمة: "+prayerNames[next],15,0xFF9BE9C6); LinearLayout.LayoutParams up=lp(-1,32); up.topMargin=5; info.addView(upcoming,up); }
        LinearLayout.LayoutParams infoLp=lp(-1,-2); infoLp.bottomMargin=18; body.addView(info,infoLp);
        sectionTitle("أحدث الأفلام المضافة");
        addHorizontalItems(body,latest(catalog.movies,10));
        sectionTitle("أحدث المسلسلات المضافة");
        addHorizontalItems(body,latest(catalog.series,10));
        if(catalog.live.isEmpty()&&catalog.movies.isEmpty()&&catalog.series.isEmpty()) {
            TextView empty=label("ابدأ بإضافة اشتراك Xtream Codes من زر الاشتراكات.",18,0xFFB9D0C3);
            body.addView(empty,lp(-1,90));
            body.addView(btn("إضافة اشتراك",()->manageSubscriptions()),lp(300,60));
        } else body.addView(label("الاشتراك الحالي: "+activeSubscriptionName,13,0xFF8FA99A),lp(-1,38));
    }
    private int nextPrayerIndex() {
        try {
            java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("HH:mm",Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Riyadh"));
            String now=f.format(new java.util.Date());
            for(int i=0;i<prayerValues.length;i++){
                String value=prayerValues[i]==null?"":prayerValues[i].trim();
                if(value.length()>=5 && value.substring(0,5).compareTo(now)>0)return i;
            }
        } catch(Exception ignored) {}
        return 0;
    }
    private ArrayList<MediaEntry> latest(ArrayList<MediaEntry> src,int max) {
        ArrayList<MediaEntry> a=new ArrayList<>(src);
        a.sort((x,y)->Long.compare(parseAdded(y.added),parseAdded(x.added)));
        if(a.size()>max) return new ArrayList<>(a.subList(0,max));
        return a;
    }
    private long parseAdded(String value) {
        try { return Long.parseLong(value==null?"0":value); } catch(Exception e) { return 0; }
    }
    private void applySavedOrders() {
        applyOrder(catalog.live,"order_live"); applyOrder(catalog.movies,"order_movie"); applyOrder(catalog.series,"order_series");
    }
    private void applyOrder(ArrayList<MediaEntry> list,String key) {
        ArrayList<String> order=store.history(key);
        if(order.isEmpty()) return;
        list.sort((a,b)->{
            int ia=order.indexOf(a.key()), ib=order.indexOf(b.key());
            if(ia<0)ia=Integer.MAX_VALUE; if(ib<0)ib=Integer.MAX_VALUE;
            return Integer.compare(ia,ib);
        });
    }
    private void saveOrder(ArrayList<MediaEntry> list,String key) {
        ArrayList<String> order=new ArrayList<>(); for(MediaEntry e:list)order.add(e.key());
        store.putString(key,gson.toJson(order));
    }
    private void addHorizontalItems(LinearLayout parent,ArrayList<MediaEntry> items) {
        if(items.isEmpty()){parent.addView(label("لا يوجد محتوى متاح حالياً",14,0xFF8FA99A),lp(-1,45));return;}
        HorizontalScrollView scroll=new HorizontalScrollView(this); LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
        for(MediaEntry e:items) {
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(8,8,8,8);card.setBackgroundColor(PANEL);
            android.widget.ImageView poster=new android.widget.ImageView(this);
            poster.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            poster.setBackgroundColor(0xFF20352A);
            if(e.logo!=null&&!e.logo.isEmpty()) com.bumptech.glide.Glide.with(this).load(e.logo).override(180,230).centerCrop().into(poster);
            card.addView(poster,lp(150,150));
            Button open=btn(e.name,()->openEntry(e)); open.setMaxWidth(230); open.setMinWidth(150);
            card.addView(open,lp(150,58));
            LinearLayout.LayoutParams cp=lp(-2,-2);cp.rightMargin=10;row.addView(card,cp);
        }
        scroll.addView(row);parent.addView(scroll,lp(-1,155));
    }
    private void showLive(){
        if(!currentTab.equals("live")){activeCategory="الكل";showFavorites=false;}
        currentTab="live";showList("القنوات المباشرة",catalog.live,MediaEntry.LIVE);
    }
    private void showMovies(){
        if(!currentTab.equals("movies")){activeCategory="الكل";showFavorites=false;}
        currentTab="movies";showShell("الأفلام");
        sectionTitle("أكمل مشاهدة الأفلام"); addContinueMovies();
        sectionTitle("كل الأفلام"); showEntries(catalog.movies,MediaEntry.MOVIE);
    }
    private void showSeries(){
        if(!currentTab.equals("series")){activeCategory="الكل";showFavorites=false;}
        currentTab="series";showShell("المسلسلات");
        sectionTitle("أكمل مشاهدة المسلسلات"); addContinueSeries();
        sectionTitle("كل المسلسلات"); showEntries(catalog.series,MediaEntry.SERIES);
    }
    private void showList(String title,ArrayList<MediaEntry> list,String type){currentTab=type;showShell(title);showEntries(list,type);}
    private void addContinueMovies() {
        ArrayList<MediaEntry> cont=new ArrayList<>();
        for(String id:store.history("movie_resume_list")) for(MediaEntry e:catalog.movies) if(e.id.equals(id)&&store.resumePosition("movie:"+id)>0)cont.add(e);
        addHorizontalItems(body,cont);
    }
    private void addContinueSeries() {
        ArrayList<MediaEntry> cont=new ArrayList<>();
        for(String id:store.history("series_resume_list")) for(MediaEntry e:catalog.series)
            if(e.id.equals(id)&&store.resumePosition("series:"+id)>0)cont.add(e);
        if(cont.isEmpty()){body.addView(label("لا توجد مسلسلات قيد المشاهدة",14,0xFF8FA99A),lp(-1,42));return;}
        HorizontalScrollView scroll=new HorizontalScrollView(this);LinearLayout row=new LinearLayout(this);
        for(MediaEntry e:cont) {
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(8,8,8,8);card.setBackgroundColor(PANEL);
            card.addView(btn(e.name,()->resumeSeries(e)),lp(220,88));
            card.addView(label("متابعة من آخر حلقة",12,0xFF9BB3A5),lp(220,32));
            row.addView(card,lp(-2,-2));
        }
        scroll.addView(row);body.addView(scroll,lp(-1,130));
    }
    private void resumeSeries(MediaEntry series) {
        setBusy(true,"جارٍ استعادة آخر حلقة...");
        new Thread(()->{
            try {
                ArrayList<MediaEntry> eps=new ArrayList<>();
                for(Subscription s:store.subscriptions())if(s.id.equals(store.activeSubscriptionId())&&"xtream".equals(s.type))eps=new XtreamClient(s).loadEpisodes(series.id);
                final ArrayList<MediaEntry> finalEps=eps;
                runOnUiThread(()->{
                    setBusy(false,null);String last=store.getString("series_episode_"+series.id,"");
                    int index=0;for(int i=0;i<finalEps.size();i++)if(finalEps.get(i).id.equals(last)){index=i;break;}
                    if(finalEps.isEmpty()){message("استكمال المشاهدة","تعذر استرجاع حلقات المسلسل.");return;}
                    playSeries(series,finalEps,index);
                });
            }catch(Exception e){runOnUiThread(()->{setBusy(false,null);message("تعذر الاستكمال",e.getMessage());});}
        }).start();
    }
    private void showEntries(ArrayList<MediaEntry> source,String type) {
        LinearLayout tools=new LinearLayout(this);tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.addView(btn("الكل",()->{activeCategory="الكل";showCurrentList();}),lp(-2,48));
        tools.addView(btn(showFavorites?"عرض الكل":"المفضلة ★",()->{showFavorites=!showFavorites;showCurrentList();}),lp(-2,48));
        tools.addView(btn(alphabetical?"ترتيب: أبجدي":"ترتيب: قائمة الاشتراك",()->{alphabetical=!alphabetical;showCurrentList();}),lp(-2,48));
        body.addView(tools,lp(-1,54));
        LinkedHashSet<String> cats=new LinkedHashSet<>();cats.add("الكل");
        for(MediaEntry e:source)cats.add(e.category==null||e.category.isEmpty()?"عام":e.category);
        HorizontalScrollView catScroll=new HorizontalScrollView(this);LinearLayout catRow=new LinearLayout(this);
        ArrayList<String> orderedCats=new ArrayList<>(cats);
        ArrayList<String> savedCats=store.history("cat_order_"+type);
        if(!savedCats.isEmpty()) orderedCats.sort((a,b)->{int ia=savedCats.indexOf(a),ib=savedCats.indexOf(b);if(ia<0)ia=Integer.MAX_VALUE;if(ib<0)ib=Integer.MAX_VALUE;return Integer.compare(ia,ib);});
        for(int ci=0;ci<orderedCats.size();ci++) {
            final int catIndex=ci; String c=orderedCats.get(ci);
            LinearLayout catBox=new LinearLayout(this);catBox.setOrientation(LinearLayout.VERTICAL);
            catBox.addView(btn(c,()->{activeCategory=c;showCurrentList();}),lp(-2,42));
            LinearLayout arrows=new LinearLayout(this);
            arrows.addView(btn("↑",()->moveCategory(orderedCats,catIndex,-1,type)),lp(42,38));
            arrows.addView(btn("↓",()->moveCategory(orderedCats,catIndex,1,type)),lp(42,38));
            catBox.addView(arrows);catRow.addView(catBox,lp(-2,82));
        }
        catScroll.addView(catRow);body.addView(catScroll,lp(-1,86));
        ScrollView scroll=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
        ArrayList<MediaEntry> filtered=new ArrayList<>();
        for(MediaEntry e:source) {
            if(!activeCategory.equals("الكل")&&!activeCategory.equals(e.category))continue;
            if(showFavorites&&!store.isFavorite(e.key()))continue;
            filtered.add(e);
        }
        if(alphabetical)Collections.sort(filtered,Comparator.comparing(a->a.name.toLowerCase(Locale.ROOT)));
        for(int i=0;i<filtered.size();i++) {
            final int index=i;MediaEntry e=filtered.get(i);
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(4,3,4,3);
            Button open=btn(e.name,()->openEntry(e));row.addView(open,new LinearLayout.LayoutParams(0,58,1));
            row.addView(btn(store.isFavorite(e.key())?"★":"☆",()->{store.toggleFavorite(e.key());showCurrentList();}),lp(62,54));
            row.addView(btn("↑",()->moveEntry(source,e,-1)),lp(54,54));
            row.addView(btn("↓",()->moveEntry(source,e,1)),lp(54,54));
            list.addView(row,lp(-1,60));
        }
        if(filtered.isEmpty())list.addView(label(showFavorites?"لا توجد عناصر في المفضلة":"لا توجد عناصر في هذا القسم",16,0xFF9BB3A5),lp(-1,70));
        scroll.addView(list);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void showCurrentList(){if(currentTab.equals("live"))showLive();else if(currentTab.equals("movies"))showMovies();else if(currentTab.equals("series"))showSeries();}
    private void moveEntry(ArrayList<MediaEntry> source,MediaEntry item,int delta) {
        int i=source.indexOf(item),j=i+delta;if(i<0||j<0||j>=source.size())return;
        Collections.swap(source,i,j);
        String key=currentTab.equals("live")?"order_live":currentTab.equals("movies")?"order_movie":"order_series";
        saveOrder(source,key);showCurrentList();
    }
    private void moveCategory(ArrayList<String> cats,int index,int delta,String type) {
        int j=index+delta;if(j<0||j>=cats.size())return;
        Collections.swap(cats,index,j);store.putString("cat_order_"+type,gson.toJson(cats));showCurrentList();
    }
    private void openEntry(MediaEntry e) {
        if(e.type.equals(MediaEntry.SERIES)){showSeriesDetails(e);return;}
        if(e.type.equals(MediaEntry.MOVIE)) {
            showMovieDetails(e);
        } else {
            Intent i=new Intent(this,PlayerActivity.class);i.putExtra("name",e.name);i.putExtra("url",e.url);
            i.putExtra("type","live");i.putExtra("id",e.id);startActivity(i);
        }
    }
    private void showMovieDetails(MediaEntry movie) {
        if(!"xtream".equals(activeSubscriptionType())) { playMovie(movie,""); return; }
        setBusy(true,"جارٍ تحميل تفاصيل الفيلم...");
        new Thread(()->{
            try {
                Subscription active=null;for(Subscription s:store.subscriptions())if(s.id.equals(store.activeSubscriptionId()))active=s;
                com.google.gson.JsonObject info=active==null?new com.google.gson.JsonObject():new XtreamClient(active).loadVodDetails(movie.id);
                String plot=jsonVal(info,"plot"),director=jsonVal(info,"director"),cast=jsonVal(info,"cast");
                String genre=jsonVal(info,"genre"),released=jsonVal(info,"releasedate"),rating=jsonVal(info,"rating");
                String details="السنة: "+(released.isEmpty()?movie.year:released)+"\nالتقييم: "+(rating.isEmpty()?movie.rating:rating)
                    +"\nالنوع: "+genre+"\nالمخرج: "+director+"\nالممثلون: "+cast+"\n\n"+plot;
                runOnUiThread(()->{setBusy(false,null);new AlertDialog.Builder(this).setTitle(movie.name).setMessage(details)
                    .setPositiveButton("تشغيل",(d,w)->playMovie(movie,details)).setNegativeButton("إغلاق",null).show();});
            }catch(Exception ex){runOnUiThread(()->{setBusy(false,null);new AlertDialog.Builder(this).setTitle(movie.name)
                .setMessage("لم يتمكن التطبيق من جلب تفاصيل الفيلم.\\n"+ex.getMessage()).setPositiveButton("تشغيل",(d,w)->playMovie(movie,""))
                .setNegativeButton("إغلاق",null).show();});}
        }).start();
    }
    private String activeSubscriptionType() {
        for(Subscription s:store.subscriptions())if(s.id.equals(store.activeSubscriptionId()))return s.type;
        return "";
    }
    private String jsonVal(com.google.gson.JsonObject o,String key) {
        if(o==null||!o.has(key)||o.get(key).isJsonNull())return "";
        try{return o.get(key).getAsString();}catch(Exception e){return "";}
    }
    private void playMovie(MediaEntry e,String details) {
        Intent i=new Intent(this,PlayerActivity.class);i.putExtra("name",e.name);i.putExtra("url",e.url);
        i.putExtra("type","movie");i.putExtra("id",e.id);startActivity(i);
    }
    private void showSeriesDetails(MediaEntry series) {
        setBusy(true,"جارٍ تحميل تفاصيل المسلسل والحلقات...");
        new Thread(()->{
            try {
                ArrayList<MediaEntry> episodes=new ArrayList<>();
                String details=series.plot==null?"":series.plot;
                for(Subscription s:store.subscriptions()) if(s.id.equals(store.activeSubscriptionId())&&"xtream".equals(s.type)) {
                    XtreamClient client=new XtreamClient(s);
                    SeriesData data=client.loadSeriesData(series.id);
                    episodes=data.episodes;
                    com.google.gson.JsonObject info=data.info;
                    String plot=jsonVal(info,"plot"),genre=jsonVal(info,"genre"),cast=jsonVal(info,"cast"),rating=jsonVal(info,"rating");
                    details=(plot.isEmpty()?details:plot)+"\n\nالنوع: "+genre+"\nالتقييم: "+rating+"\nالممثلون: "+cast;
                }
                final ArrayList<MediaEntry> eps=episodes; final String finalDetails=details;
                runOnUiThread(()->{
                    setBusy(false,null);
                    if(eps.isEmpty()){message("تفاصيل المسلسل","لم يتم العثور على الحلقات. تأكد أن مزود الخدمة يدعم بيانات المسلسلات عبر Xtream Codes.");return;}
                    String[] names=new String[eps.size()];
                    for(int x=0;x<eps.size();x++)names[x]="الموسم "+eps.get(x).season+" · "+eps.get(x).name;
                    new AlertDialog.Builder(this).setTitle(series.name).setMessage(finalDetails)
                        .setPositiveButton("عرض الحلقات",(d,w)->new AlertDialog.Builder(this).setTitle("حلقات "+series.name)
                            .setItems(names,(d2,which)->playSeries(series,eps,which)).setNegativeButton("إغلاق",null).show())
                        .setNegativeButton("إغلاق",null).show();
                });
            }catch(Exception ex){runOnUiThread(()->{setBusy(false,null);message("تعذر تحميل الحلقات",ex.getMessage());});}
        }).start();
    }
    private void playSeries(MediaEntry series,ArrayList<MediaEntry> episodes,int index) {
        Intent i=new Intent(this,PlayerActivity.class);i.putExtra("type","episode");i.putExtra("parentId",series.id);
        i.putExtra("id",episodes.get(index).id);i.putExtra("name",series.name+" · "+episodes.get(index).name);
        i.putExtra("queue",gson.toJson(episodes));i.putExtra("startIndex",index);startActivity(i);
    }
    private void search() {
        EditText input=new EditText(this);input.setSingleLine(true);input.setHint("ابحث عن قناة أو فيلم أو مسلسل");
        new AlertDialog.Builder(this).setTitle("بحث موحد").setView(input)
            .setPositiveButton("بحث",(d,w)->showSearchResults(input.getText().toString().trim()))
            .setNegativeButton("إلغاء",null).show();
    }
    private void showSearchResults(String q) {
        if(q.isEmpty())return;currentTab="search";showShell("نتائج البحث");
        ArrayList<MediaEntry> all=new ArrayList<>();all.addAll(catalog.live);all.addAll(catalog.movies);all.addAll(catalog.series);
        ScrollView sc=new ScrollView(this);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
        int count=0;
        for(MediaEntry e:all)if(e.name.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))) {
            list.addView(btn("["+typeName(e.type)+"]  "+e.name,()->openEntry(e)),lp(-1,60));count++;
        }
        if(count==0)list.addView(label("لا توجد نتائج",17,0xFF9BB3A5),lp(-1,70));
        sc.addView(list);body.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
    }
    private String typeName(String t){if(t.equals(MediaEntry.LIVE))return "مباشر";if(t.equals(MediaEntry.MOVIE))return "فيلم";return "مسلسل";}
    private void manageSubscriptions() {
        ArrayList<Subscription> subs=store.subscriptions();
        String[] opts=new String[subs.size()+2];opts[0]="＋ إضافة اشتراك جديد";
        for(int x=0;x<subs.size();x++)opts[x+1]=subs.get(x).name+(subs.get(x).id.equals(store.activeSubscriptionId())?" ✓":"");
        opts[opts.length-1]="إغلاق";
        new AlertDialog.Builder(this).setTitle("إدارة الاشتراكات").setItems(opts,(d,which)->{
            if(which==0)addSubscription();
            else if(which==opts.length-1){}
            else {
                Subscription s=subs.get(which-1);
                new AlertDialog.Builder(this).setTitle(s.name)
                    .setItems(new String[]{"تفعيل هذا الاشتراك","حذف الاشتراك"},(dd,choice)->{
                        if(choice==0){store.setActiveSubscriptionId(s.id);loadSubscription(s);}
                        else new AlertDialog.Builder(this).setTitle("حذف الاشتراك؟").setMessage("سيتم حذف بيانات هذا الاشتراك من الجهاز.")
                            .setPositiveButton("حذف",(d2,w2)->{
                                ArrayList<Subscription> all=store.subscriptions();
                                for(int z=all.size()-1;z>=0;z--) if(all.get(z).id.equals(s.id)) all.remove(z);
                                store.saveSubscriptions(all);
                                if(s.id.equals(store.activeSubscriptionId()))store.setActiveSubscriptionId(all.isEmpty()?"":all.get(0).id);
                                if(all.isEmpty()){catalog=new Catalog();showHome();}else loadSubscription(all.get(0));
                            }).setNegativeButton("إلغاء",null).show();
                    }).setNegativeButton("إلغاء",null).show();
            }
        }).show();
    }
    private void addSubscription() {
        LinearLayout form=new LinearLayout(this); form.setPadding(22,14,22,14); form.setOrientation(LinearLayout.VERTICAL);
        TextView hint=label("أدخل بيانات Xtream Codes بالترتيب",15,0xFF087A50); hint.setTypeface(null,Typeface.BOLD); form.addView(hint,lp(-1,42));
        EditText host=new EditText(this); host.setId(View.generateViewId()); host.setSingleLine(true); host.setHint("رابط السيرفر (Server URL)");
        host.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI); host.setImeOptions(EditorInfo.IME_ACTION_NEXT); form.addView(host,lp(-1,58));
        EditText user=new EditText(this); user.setId(View.generateViewId()); user.setSingleLine(true); user.setHint("اسم المستخدم (Username)");
        user.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD); user.setImeOptions(EditorInfo.IME_ACTION_NEXT); form.addView(user,lp(-1,58));
        EditText pass=new EditText(this); pass.setId(View.generateViewId()); pass.setSingleLine(true); pass.setHint("كلمة المرور (Password)");
        pass.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD); pass.setImeOptions(EditorInfo.IME_ACTION_DONE); form.addView(pass,lp(-1,58));
        host.setNextFocusDownId(user.getId()); user.setNextFocusDownId(pass.getId());
        host.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_NEXT){user.requestFocus();return true;}return false;});
        user.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_NEXT){pass.requestFocus();return true;}return false;});
        pass.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_DONE){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(pass.getWindowToken(),0);return true;}return false;});
        new AlertDialog.Builder(this).setTitle("إضافة اشتراك Xtream Codes").setView(form)
            .setPositiveButton("حفظ واتصال",(d,w)->{
                Subscription sub=new Subscription(); sub.id=UUID.randomUUID().toString(); sub.name="اشتراك "+(store.subscriptions().size()+1);
                sub.type="xtream"; sub.host=host.getText().toString().trim(); sub.username=user.getText().toString().trim(); sub.password=pass.getText().toString();
                if(sub.host.isEmpty()||sub.username.isEmpty()||sub.password.isEmpty()){message("بيانات ناقصة","أدخل رابط السيرفر واسم المستخدم وكلمة المرور بالترتيب.");return;}
                ArrayList<Subscription> all=store.subscriptions(); all.add(sub); store.saveSubscriptions(all); store.setActiveSubscriptionId(sub.id); loadSubscription(sub);
            }).setNegativeButton("إلغاء",null).show();
    }
}