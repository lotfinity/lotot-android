package com.fr3ts0n.ecu.gui.androbd;
import android.content.Context;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
final class PilotPreferences {
    private static final Set<String> CURRENCIES=Set.of("","DZD","TRY","EUR","USD","GBP","MAD","TND");
    private static final Set<String> PROFILES=Set.of("auto","audi-q3-8u-cuwa","peugeot-208-2014-edc17c10-br2");
    private static final Set<String> FUELS=Set.of("","diesel","petrol","hybrid","electric","lpg");
    static JSONObject validate(JSONObject o)throws Exception{
        String name=o.getString("name").trim(),lang=o.getString("language"),currency=o.optString("currency"),price=o.optString("price"),profile=o.optString("profile","auto"),fuel=o.optString("fuel");
        if(name.isEmpty()||name.length()>160||name.codePointCount(0,name.length())>80||name.codePoints().anyMatch(x->Character.isISOControl(x)||(x>=0x202a&&x<=0x202e)||(x>=0x2066&&x<=0x2069))||!Set.of("en","fr","ar-DZ").contains(lang)||!CURRENCIES.contains(currency)||!PROFILES.contains(profile)||!FUELS.contains(fuel)||(!price.isEmpty()&&(currency.isEmpty()||!price.matches("[0-9]{1,5}(\\.[0-9]{1,3})?"))))throw new IllegalArgumentException("Invalid preferences");
        return new JSONObject().put("name",name).put("language",lang).put("currency",currency).put("price",price).put("profile",profile).put("fuel",fuel);
    }
    private static BetaCredentialVault vault(Context c){return new BetaCredentialVault(c,"pilot-preferences");}
    static synchronized String load(Context c){
        if(!BetaAiCredential.investor())return "{}";
        byte[] raw=null;
        try{raw=vault(c).read();return validate(new JSONObject(new String(raw,StandardCharsets.UTF_8))).toString();}
        catch(Exception e){return "{}";}finally{if(raw!=null)Arrays.fill(raw,(byte)0);}
    }
    static synchronized void save(Context c,JSONObject o)throws Exception{
        if(!BetaAiCredential.investor())throw new SecurityException("Private preview only");
        byte[] raw=validate(o).toString().getBytes(StandardCharsets.UTF_8);
        try{vault(c).write(raw);}finally{Arrays.fill(raw,(byte)0);}
    }
}
