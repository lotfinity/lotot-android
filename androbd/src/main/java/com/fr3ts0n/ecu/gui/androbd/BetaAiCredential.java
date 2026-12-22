package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Native-only, separately enrolled AI credential. No build key or private gateway fallback. */
final class BetaAiCredential {
    static final String BASE="https://lototi.lotfinity.tech/v1/agent";
    static boolean workshop(){return "workshop-preview".equals(BuildConfig.LOTOTI_DISTRIBUTION);}
    static boolean investor(){return workshop() || "investor-preview".equals(BuildConfig.LOTOTI_DISTRIBUTION);}
    static boolean enabled(){return investor() || "beta-lab".equals(BuildConfig.LOTOTI_DISTRIBUTION);}
    static String otaChannel(){return workshop()?"workshop":investor()?"investor":"development";}
    final String token,prefix; final long expires;
    BetaAiCredential(JSONObject r)throws Exception{
        token=r.getString("token");prefix=r.getString("session_prefix");expires=r.getLong("expires");
        if(!token.matches("[A-Za-z0-9_-]{43}")||!prefix.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")||expires<=System.currentTimeMillis()/1000)throw new IOException("credential");
    }
    private static final String PURPOSE="beta-ai-credential";
    private static final Object VAULT_LOCK=new Object();
    private static BetaCredentialVault vault(Context c){return new BetaCredentialVault(c,PURPOSE);}
    private static void removeLegacy(Context c){
        // Old plaintext format is not accepted. The operator must issue a fresh invitation.
        new AtomicFile(new File(c.getNoBackupFilesDir(),"beta-ai-credential.json")).delete();
    }
    static BetaAiCredential load(Context c){
        if(!enabled())return null;
        synchronized(VAULT_LOCK){
            removeLegacy(c);
            byte[] raw=null;
            try{raw=vault(c).read();return new BetaAiCredential(new JSONObject(new String(raw,StandardCharsets.UTF_8)));}
            catch(Exception e){return null;}
            finally{if(raw!=null)java.util.Arrays.fill(raw,(byte)0);}
        }
    }
    static void enroll(Context c,String invitation)throws Exception{
        if(!enabled()||(!investor()&&!invitation.matches("[A-Za-z0-9_-]{43}")))throw new IOException("invitation");
        String ota=OtaEnrollmentCredential.load(c);
        if(ota.isEmpty())throw new IOException("Enroll device first");
        JSONObject r=post(ota,"/enroll",investor()?new JSONObject().put("preview",true):new JSONObject().put("code",invitation));
        new BetaAiCredential(r);
        synchronized(VAULT_LOCK){
            byte[] raw=r.toString().getBytes(StandardCharsets.UTF_8);
            try{vault(c).write(raw);removeLegacy(c);}
            finally{java.util.Arrays.fill(raw,(byte)0);}
        }
    }
    static JSONObject post(String token,String path,JSONObject payload)throws Exception{
        if(!enabled()||!(java.util.Set.of("/enroll","/heartbeat","/action").contains(path)||(workshop()&&java.util.Set.of("/workshop/status","/workshop/telemetry").contains(path)))||!token.matches("[A-Za-z0-9_-]{43}"))throw new IOException("request");
        HttpURLConnection h=(HttpURLConnection)new URL(BASE+path).openConnection();
        try{
            h.setInstanceFollowRedirects(false);h.setConnectTimeout(4000);h.setReadTimeout(5000);h.setRequestMethod("POST");h.setDoOutput(true);
            h.setRequestProperty("Content-Type","application/json");h.setRequestProperty("User-Agent","LoToTi-Android/"+BuildConfig.VERSION_NAME);h.setRequestProperty("Authorization","Bearer "+token);
            byte[] b=payload.toString().getBytes(StandardCharsets.UTF_8);h.setFixedLengthStreamingMode(b.length);
            try(OutputStream o=h.getOutputStream()){o.write(b);}
            int code=h.getResponseCode();if(code!=200)throw new HttpFailure(code);
            try(InputStream i=h.getInputStream()){return new JSONObject(new String(OtaActivity.read(i,32768),StandardCharsets.UTF_8));}
        }finally{h.disconnect();}
    }
    static final class HttpFailure extends IOException{final int code;HttpFailure(int c){super("AI HTTP "+c);code=c;}}
}
