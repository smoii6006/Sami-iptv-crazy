package com.sami.iptv;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.ArrayList;

public class PlayerActivity extends Activity {
    private ExoPlayer player;
    private AppStore store;
    private String type,id,parentId,name;
    private TextView status;
    private ArrayList<MediaEntry> queue=new ArrayList<>();

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        store=new AppStore(this);
        type=getIntent().getStringExtra("type");id=getIntent().getStringExtra("id");
        parentId=getIntent().getStringExtra("parentId");name=getIntent().getStringExtra("name");
        if(type==null)type="live";if(id==null)id="";if(parentId==null)parentId="";
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.BLACK);
        status=new TextView(this);status.setText(name==null?"SAMI IPTV":name);status.setTextColor(Color.WHITE);
        status.setTextSize(17);status.setTypeface(null,Typeface.BOLD);status.setPadding(18,8,18,8);
        root.addView(status,new LinearLayout.LayoutParams(-1,48));
        PlayerView view=new PlayerView(this);view.setUseController(true);view.setControllerShowTimeoutMs(5000);
        root.addView(view,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        player=new ExoPlayer.Builder(this).build();view.setPlayer(player);
        ArrayList<MediaItem> items=new ArrayList<>();int startIndex=0;long startPosition=0;
        if(type.equals("episode")) {
            String json=getIntent().getStringExtra("queue");
            try {
                Type t=new TypeToken<ArrayList<MediaEntry>>(){}.getType();
                queue=new Gson().fromJson(json,t);if(queue==null)queue=new ArrayList<>();
            }catch(Exception ignored){}
            for(int x=0;x<queue.size();x++) {
                MediaEntry e=queue.get(x);
                MediaMetadata md=new MediaMetadata.Builder().setTitle(e.name).build();
                items.add(new MediaItem.Builder().setMediaId(e.id).setUri(e.url).setMediaMetadata(md).build());
                if(e.id.equals(id))startIndex=x;
            }
            String savedEpisode=store.getString("series_episode_"+parentId,"");
            startPosition=savedEpisode.equals(id)?store.resumePosition("series:"+parentId):0;
            store.putString("series_episode_"+parentId,id);
            store.addToHistory(parentId,"series_resume_list");
        } else {
            String url=getIntent().getStringExtra("url");
            MediaMetadata md=new MediaMetadata.Builder().setTitle(name).build();
            items.add(new MediaItem.Builder().setMediaId(id).setUri(url).setMediaMetadata(md).build());
            if(type.equals("movie"))startPosition=store.resumePosition("movie:"+id);
        }
        player.setMediaItems(items,startIndex,startPosition);
        player.prepare();player.play();
        player.addListener(new Player.Listener() {
            @Override public void onMediaItemTransition(MediaItem item,int reason) {
                if(type.equals("episode")&&item!=null) {
                    id=item.mediaId;store.putString("series_episode_"+parentId,id);
                    for(MediaEntry e:queue)if(e.id.equals(id)){status.setText(name+" · "+e.name);break;}
                }
            }
            @Override public void onPlayerError(PlaybackException error) {
                status.setText("تعذر تشغيل المصدر: "+error.geterrorCodeName()+" — تحقق من الرابط أو صيغة البث");
            }
            @Override public void onPlaybackStateChanged(int state) {
                if(state==Player.STATE_ENDED) {
                    if(type.equals("movie"))store.clearResume("movie:"+id);
                    if(type.equals("episode"))store.clearResume("series:"+parentId);
                }
            }
        });
    }
    private void savePosition() {
        if(player==null)return;
        try {
            long pos=player.getCurrentPosition();
            if(type.equals("movie")) {
                if(pos>10000){store.saveResume("movie:"+id,pos);store.addToHistory(id,"movie_resume_list");}
            } else if(type.equals("episode")) {
                if(pos>10000){store.saveResume("series:"+parentId,pos);store.putString("series_episode_"+parentId,id);store.addToHistory(parentId,"series_resume_list");}
            }
        }catch(Exception ignored){}
    }
    @Override protected void onPause(){savePosition();super.onPause();}
    @Override protected void onStop(){savePosition();if(player!=null)player.pause();super.onStop();}
    @Override protected void onDestroy(){if(player!=null){player.release();player=null;}super.onDestroy();}
}
