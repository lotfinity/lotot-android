package com.fr3ts0n.ecu.gui.androbd;
import android.content.Context;
import android.util.Base64;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.json.JSONObject;
/** Persist the proposed install credential before sending it, permitting a retry after a lost response. */
final class PilotEnrollment {
    private static BetaCredentialVault vault(Context c){return new BetaCredentialVault(c,"pilot-pending");}
    static synchronized String proposed(Context c,String code)throws Exception{
        if(!BetaAiCredential.investor()||!PilotInvitation.valid(code))throw new SecurityException("Invalid invitation");
        String hash=Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(code.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        byte[] raw=null;
        try{
            raw=vault(c).read();
            JSONObject saved=new JSONObject(new String(raw,StandardCharsets.UTF_8));
            String token=saved.optString("token");
            if(hash.equals(saved.optString("hash"))&&PilotInvitation.valid(token))return token;
        }catch(Exception ignored){}finally{if(raw!=null)Arrays.fill(raw,(byte)0);}
        byte[] random=new byte[32];new SecureRandom().nextBytes(random);
        String token=Base64.encodeToString(random,Base64.NO_PADDING|Base64.NO_WRAP|Base64.URL_SAFE);Arrays.fill(random,(byte)0);
        raw=new JSONObject().put("hash",hash).put("token",token).toString().getBytes(StandardCharsets.UTF_8);
        try{vault(c).write(raw);}finally{Arrays.fill(raw,(byte)0);}
        return token;
    }
    static void clear(Context c){try{vault(c).clear();}catch(Exception ignored){}}
}
