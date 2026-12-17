package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Single OTA credential boundary. Lab uses Keystore; existing field variants retain compatibility. */
final class OtaEnrollmentCredential {
    private static final String PURPOSE="beta-ota-enrollment";
    private static File legacy(Context c){return new File(c.getNoBackupFilesDir(),"ota-token");}
    private static BetaCredentialVault vault(Context c){return new BetaCredentialVault(c,PURPOSE);}
    private static boolean valid(String t){return t!=null&&t.matches("[A-Za-z0-9_-]{43}");}
    static synchronized String load(Context c)throws Exception{
        if(!BuildConfig.LOTOTI_DEVELOPMENT_OTA)return "";
        if(BetaAiCredential.enabled()){
            // Do not accept a plaintext fallback, including when the key is lost.
            new AtomicFile(legacy(c)).delete();
            byte[] raw=null;
            try{raw=vault(c).read();String t=new String(raw,StandardCharsets.UTF_8);return valid(t)?t:"";}
            catch(Exception e){return "";}
            finally{if(raw!=null)Arrays.fill(raw,(byte)0);}
        }
        if(!legacy(c).isFile())return "";
        try(InputStream in=new FileInputStream(legacy(c))){return new String(OtaActivity.read(in,512),StandardCharsets.UTF_8);}
    }
    static synchronized void save(Context c,String token)throws Exception{
        if(!BuildConfig.LOTOTI_DEVELOPMENT_OTA)throw new IOException("OTA disabled");
        if(!valid(token))throw new IOException("Invalid OTA credential");
        byte[] raw=token.getBytes(StandardCharsets.UTF_8);
        try{
            if(BetaAiCredential.enabled()){
                vault(c).write(raw);new AtomicFile(legacy(c)).delete();
            }else{
                AtomicFile f=new AtomicFile(legacy(c));FileOutputStream out=f.startWrite();
                try{out.write(raw);f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}
            }
        }finally{Arrays.fill(raw,(byte)0);}
    }
}
