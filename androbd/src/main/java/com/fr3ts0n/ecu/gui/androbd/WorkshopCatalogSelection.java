package com.fr3ts0n.ecu.gui.androbd;
import android.content.Context;
import org.json.JSONObject;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
/** References only; no ECU requests or decoding formulas can be loaded through this index. */
final class WorkshopCatalogSelection {
 private static JSONObject index;
 static boolean syntax(String profile,String fitment){return profile!=null&&fitment!=null&&profile.matches("[0-9]{1,3}:[0-9]{1,6}")&&fitment.matches("[1-9][0-9]{0,5}");}
 static synchronized boolean valid(Context c,String profile,String fitment){
  if(!syntax(profile,fitment))return false;
  try{
   if(index==null){try(InputStream in=c.getAssets().open("workshop_catalog_index.json");ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>100000)throw new IllegalArgumentException("index");out.write(b,0,n);}
    index=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
   }}
   return profile.equals(index.optString(fitment,""));
  }catch(Exception ex){return false;}
 }
 static boolean set(Context c,String p,String f){
  if(p==null||f==null)return false;
  var e=c.getSharedPreferences("workshop-profile",0).edit();
  if(p.isEmpty()&&f.isEmpty())return e.remove("catalog_profile").remove("catalog_fitment").commit();
  if(!valid(c,p,f))return false;
  return e.putString("catalog_profile",p).putString("catalog_fitment",f).commit();
 }
 static void add(Context c,JSONObject o)throws Exception{
  var prefs=c.getSharedPreferences("workshop-profile",0);String p=prefs.getString("catalog_profile",""),f=prefs.getString("catalog_fitment","");
  if(valid(c,p,f))o.put("catalog_profile",p).put("catalog_fitment",f);
 }
 static boolean packetValid(Context c,JSONObject p){
  return !p.has("catalog_profile")&&!p.has("catalog_fitment")||valid(c,p.optString("catalog_profile",""),p.optString("catalog_fitment",""));
 }
}
