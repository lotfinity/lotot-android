package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;
import android.util.Base64;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** Native trust boundary: only signed, compatible, data-only translation releases reach React. */
final class ContentOtaStore {
    private static final String BASE="https://lototi.lotfinity.tech/v1/content/";
    private static final int MAX=800000;
    private final Context ctx;
    private final String kind;
    private final AtomicFile cache;
    private final SharedPreferences state;
    ContentOtaStore(Context c){this(c,"translations");}
    ContentOtaStore(Context c,String kind){
        if(!"translations".equals(kind)&&!"appearance".equals(kind)&&!"vehicle-assets".equals(kind)&&!"diagnostic-profiles".equals(kind)&&!"diagnostic-knowledge".equals(kind))throw new IllegalArgumentException("Content kind");
        this.kind=kind;
        ctx=c.getApplicationContext();
        cache=new AtomicFile(new File(ctx.getNoBackupFilesDir(),kind+"-signed.json"));
        state=ctx.getSharedPreferences("translations".equals(kind)?"content_ota_state":"appearance".equals(kind)?"appearance_ota_state":"vehicle-assets".equals(kind)?"vehicle_assets_ota_state":"diagnostic-profiles".equals(kind)?"diagnostic_profiles_ota_state":"diagnostic_knowledge_ota_state",0);
    }
    private static String sha(byte[] raw)throws Exception{
        StringBuilder s=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-256").digest(raw))s.append(String.format(Locale.ROOT,"%02x",b&255));
        return s.toString();
    }
    private JSONObject verified(byte[] bytes,boolean online)throws Exception{
        JSONObject m=OtaActivity.verifyEnvelope(new JSONObject(new String(bytes,StandardCharsets.UTF_8)));
        if(!kind.equals(m.getString("kind"))||!BetaAiCredential.otaChannel().equals(m.getString("channel")))throw new SecurityException("Content channel");
        long now=System.currentTimeMillis()/1000;
        if(online&&(m.getLong("expires")<now||m.getLong("expires")>now+1800))throw new SecurityException("Content freshness");
        return m;
    }
    private String payload(JSONObject m)throws Exception{
        JSONObject r=m.getJSONObject("release");
        int rev=r.getInt("revision");
        if(!kind.equals(r.getString("kind"))||rev<=0||rev<state.getInt("highest",0)
            ||BuildConfig.VERSION_CODE<r.getInt("native_min")||BuildConfig.VERSION_CODE>r.getInt("native_max"))throw new SecurityException("Content compatibility");
        byte[] raw=Base64.decode(m.getString("data"),Base64.DEFAULT);
        String hash=sha(raw);
        if(raw.length>("appearance".equals(kind)?2048:("diagnostic-profiles".equals(kind)||"diagnostic-knowledge".equals(kind))?65536:400000)||raw.length!=r.getInt("size")||!hash.equals(r.getString("digest")))throw new SecurityException("Content digest");
        JSONObject dictionaries=new JSONObject(new String(raw,StandardCharsets.UTF_8));
        if("diagnostic-knowledge".equals(kind)){
            KnowledgeOta.validate(dictionaries);
            return new JSONObject().put("schema",1).put("revision",hash).put("knowledge",dictionaries).toString();
        }
        if("diagnostic-profiles".equals(kind)){
            com.fr3ts0n.ecu.prot.obd.DiagnosticProfile.validateSignedOverlay(ProfileOtaLifecycle.parse(dictionaries));
            return new JSONObject().put("schema",1).put("revision",hash).put("profiles",dictionaries).toString();
        }
        if("vehicle-assets".equals(kind)){
            validateVehicleAssets(dictionaries);
            return new JSONObject().put("schema",1).put("revision",hash).put("assets",dictionaries).toString();
        }
        if("appearance".equals(kind)){
            validateAppearance(dictionaries);
            return new JSONObject().put("schema",1).put("revision",hash).put("appearance",dictionaries).toString();
        }
        if(dictionaries.length()!=3||!dictionaries.has("en")||!dictionaries.has("fr")||!dictionaries.has("ar-DZ"))throw new SecurityException("Locales");
        JSONObject en=dictionaries.getJSONObject("en");
        if(en.length()<1||en.length()>3000)throw new SecurityException("Dictionary size");
        for(String locale:new String[]{"en","fr","ar-DZ"}){
            JSONObject d=dictionaries.getJSONObject(locale);
            if(d.length()!=en.length())throw new SecurityException("Dictionary keys");
            java.util.Iterator<String> keys=en.keys();
            while(keys.hasNext()){
                String k=keys.next();
                if(!k.matches("[A-Za-z0-9_.-]{1,160}")||!(d.opt(k) instanceof String)||d.getString(k).length()>12000||!placeholders(d.getString(k)).equals(placeholders(en.getString(k))))throw new SecurityException("Dictionary entry");
            }
        }
        return new JSONObject().put("schema",1).put("revision",hash).put("dictionaries",dictionaries).toString();
    }
    private static void validateVehicleAssets(JSONObject data)throws Exception{
        if(data.length()<1||data.length()>4)throw new SecurityException("Asset count");
        java.util.Iterator<String> keys=data.keys();
        while(keys.hasNext()){
            String key=keys.next();
            double ratio;
            switch(key){
                case "audi-q3-8u/front":case "peugeot-208-1.6hdi/front":ratio=1.5;break;
                case "audi-q3-8u/engine":ratio=1372.0/1341.0;break;
                case "peugeot-208-1.6hdi/engine":ratio=476.0/473.0;break;
                default:throw new SecurityException("Asset slot");
            }
            Object v=data.get(key);
            if(!(v instanceof String)||((String)v).length()>200000||!((String)v).matches("[A-Za-z0-9+/]+={0,2}"))throw new SecurityException("Asset encoding");
            byte[] raw=Base64.decode((String)v,Base64.DEFAULT);
            if(raw.length<20||raw.length>150000||!"RIFF".equals(new String(raw,0,4,StandardCharsets.US_ASCII))||!"WEBP".equals(new String(raw,8,4,StandardCharsets.US_ASCII)))throw new SecurityException("Asset type");
            java.nio.ByteBuffer buf=java.nio.ByteBuffer.wrap(raw).order(java.nio.ByteOrder.LITTLE_ENDIAN);
            if(buf.getInt(4)!=raw.length-8)throw new SecurityException("RIFF length");
            for(int pos=12;pos<raw.length;){
                if(pos+8>raw.length)throw new SecurityException("Chunk");
                String chunk=new String(raw,pos,4,StandardCharsets.US_ASCII);
                int size=buf.getInt(pos+4);
                if(size<0||size>raw.length-pos-8||"ANIM".equals(chunk)||"ANMF".equals(chunk))throw new SecurityException("Chunk type");
                if("VP8X".equals(chunk)&&(size<1||(raw[pos+8]&2)!=0))throw new SecurityException("Animated asset");
                pos+=8+size+(size&1);
                if(pos>raw.length)throw new SecurityException("Chunk padding");
            }
            android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();
            opts.inJustDecodeBounds=true;
            android.graphics.BitmapFactory.decodeByteArray(raw,0,raw.length,opts);
            if(!"image/webp".equals(opts.outMimeType)||opts.outWidth<32||opts.outHeight<32||opts.outWidth>1024||opts.outHeight>1024||Math.abs((double)opts.outWidth/opts.outHeight-ratio)>0.01)throw new SecurityException("Asset dimensions");
            android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeByteArray(raw,0,raw.length);
            if(bitmap==null)throw new SecurityException("Asset decode");
            bitmap.recycle();
        }
    }
    private static void validateAppearance(JSONObject data)throws Exception{
        if(data.length()!=4||!data.has("dark")||!data.has("light")||!data.has("cardRadius")||!data.has("headingWeight"))throw new SecurityException("Appearance schema");
        for(String mode:new String[]{"dark","light"}){
            JSONObject palette=data.getJSONObject(mode);
            if(palette.length()!=3)throw new SecurityException("Palette schema");
            for(String key:new String[]{"background","surface","raised"}){
                Object val=palette.get(key);
                if(!(val instanceof String)||!((String)val).matches("#[0-9a-fA-F]{6}"))throw new SecurityException("Palette value");
                String color=(String)val;
                for(int i=1;i<7;i+=2){int v=Integer.parseInt(color.substring(i,i+2),16);
                    if(("dark".equals(mode)&&v>30)||("light".equals(mode)&&v<238))throw new SecurityException("Palette bounds");
                }
            }
        }
        Object radius=data.get("cardRadius"),weight=data.get("headingWeight");
        if(!(radius instanceof Integer)||!(weight instanceof Integer)||((Integer)radius)<8||((Integer)radius)>16||!java.util.Arrays.asList(600,700,800).contains(weight))throw new SecurityException("Appearance typography");
    }
    private static java.util.List<String> placeholders(String value){
        java.util.List<String> names=new java.util.ArrayList<>();
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\{([A-Za-z0-9_]+)\\}").matcher(value);
        while(m.find())names.add(m.group(1));java.util.Collections.sort(names);return names;
    }
    synchronized String cached(){
        if(!BuildConfig.LOTOTI_DEVELOPMENT_OTA)return "";
        try(InputStream in=cache.openRead()){return payload(verified(OtaActivity.read(in,MAX),false));}
        catch(Exception e){return "";}
    }
    synchronized String refresh()throws Exception{
        if(!BuildConfig.LOTOTI_DEVELOPMENT_OTA)return "";
        String token=OtaEnrollmentCredential.load(ctx);
        if(token.isEmpty())return cached();
        javax.net.ssl.HttpsURLConnection c=(javax.net.ssl.HttpsURLConnection)new URL(BASE+kind).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent","LoToTi/"+BuildConfig.VERSION_CODE+" Android");
        c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/json");
        try{
            if(c.getResponseCode()!=200)throw new IOException("Content HTTP "+c.getResponseCode());
            byte[] bytes;
            try(InputStream in=c.getInputStream()){bytes=OtaActivity.read(in,MAX);}
            JSONObject m=verified(bytes,true);
            if(m.isNull("release")){
                cache.delete();
                return "{\"withdrawn\":true}";
            }
            String result=payload(m);
            int rev=m.getJSONObject("release").getInt("revision");
            FileOutputStream out=cache.startWrite();
            try{out.write(bytes);cache.finishWrite(out);}catch(Exception e){cache.failWrite(out);throw e;}
            if(!state.edit().putInt("highest",rev).commit())throw new IOException("Content state");
            return result;
        }finally{c.disconnect();}
    }
}
