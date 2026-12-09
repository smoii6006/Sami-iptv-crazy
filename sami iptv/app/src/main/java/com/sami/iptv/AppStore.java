package com.sami.iptv;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class AppStore {
    private static final String PREF="sami_crazy_store";
    private static final String ALIAS="SAMI_IPTV_AES_KEY";
    private final SharedPreferences prefs;
    private final Gson gson=new Gson();
    public AppStore(Context c) { prefs=c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }

    private SecretKey getKey() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build());
        return kg.generateKey();
    }
    private String encrypt(String plain) {
        try {
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,getKey());
            byte[] iv=c.getIV(), data=c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] all=new byte[iv.length+data.length]; System.arraycopy(iv,0,all,0,iv.length); System.arraycopy(data,0,all,iv.length,data.length);
            return Base64.encodeToString(all,Base64.NO_WRAP);
        } catch(Exception e) { throw new IllegalStateException("تعذر تشفير بيانات الاشتراك",e); }
    }
    private String decrypt(String cipherText) {
        try {
            byte[] all=Base64.decode(cipherText,Base64.NO_WRAP); byte[] iv=new byte[12];
            System.arraycopy(all,0,iv,0,12); byte[] data=new byte[all.length-12]; System.arraycopy(all,12,data,0,data.length);
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,getKey(),new GCMParameterSpec(128,iv));
            return new String(c.doFinal(data),StandardCharsets.UTF_8);
        } catch(Exception e) { return ""; }
    }
    public ArrayList<Subscription> subscriptions() {
        String raw=decrypt(prefs.getString("subscriptions_enc",""));
        if(raw.isEmpty()) return new ArrayList<>();
        Type t=new TypeToken<ArrayList<Subscription>>(){}.getType();
        try {
            ArrayList<Subscription> a=gson.fromJson(raw,t);
            if(a==null)return new ArrayList<>();
            boolean removed=a.removeIf(s->s==null||!"xtream".equals(s.type));
            if(removed)saveSubscriptions(a);
            return a;
        } catch(Exception e){return new ArrayList<>();}
    }
    public void saveSubscriptions(ArrayList<Subscription> list) {
        prefs.edit().putString("subscriptions_enc",encrypt(gson.toJson(list))).apply();
    }
    public String activeSubscriptionId(){return prefs.getString("active_sub","");}
    public void setActiveSubscriptionId(String id){prefs.edit().putString("active_sub",id).apply();}
    public boolean isFavorite(String key) { return prefs.getStringSet("favorites",new HashSet<>()).contains(key); }
    public void toggleFavorite(String key) {
        Set<String> s=new HashSet<>(prefs.getStringSet("favorites",new HashSet<>()));
        if(s.contains(key)) s.remove(key); else s.add(key);
        prefs.edit().putStringSet("favorites",s).apply();
    }
    public long resumePosition(String key){return prefs.getLong("resume_"+key,0);}
    public void saveResume(String key,long position){if(key!=null&&!key.isEmpty()) prefs.edit().putLong("resume_"+key,Math.max(0,position)).apply();}
    public void clearResume(String key){prefs.edit().remove("resume_"+key).apply();}
    public String getString(String k,String d){return prefs.getString(k,d);}
    public void putString(String k,String v){prefs.edit().putString(k,v).apply();}
    public void addToHistory(String key, String listKey) {
        try {
            com.google.gson.JsonArray a= prefs.contains(listKey)
                ? com.google.gson.JsonParser.parseString(prefs.getString(listKey,"[]")).getAsJsonArray()
                : new com.google.gson.JsonArray();
            for(com.google.gson.JsonElement e:a) if(e.getAsString().equals(key)) return;
            a.add(key); prefs.edit().putString(listKey,a.toString()).apply();
        } catch(Exception ignored) {}
    }
    public ArrayList<String> history(String listKey) {
        ArrayList<String> out=new ArrayList<>();
        try {
            com.google.gson.JsonArray a=com.google.gson.JsonParser.parseString(prefs.getString(listKey,"[]")).getAsJsonArray();
            for(com.google.gson.JsonElement e:a) out.add(e.getAsString());
        } catch(Exception ignored) {}
        return out;
    }
    public void putStringSet(String k,Set<String> v){prefs.edit().putStringSet(k,new HashSet<>(v)).apply();}
    public Set<String> getStringSet(String k){return new HashSet<>(prefs.getStringSet(k,new HashSet<>()));}
}
