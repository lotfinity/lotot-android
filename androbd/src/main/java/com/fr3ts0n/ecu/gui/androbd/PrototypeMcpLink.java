package com.fr3ts0n.ecu.gui.androbd;

import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.File;
import java.io.FileInputStream;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Foreground-only private lab link. One request at a time; never executes raw commands. */
final class PrototypeMcpLink {
 interface Host {
  JSONObject snapshot() throws Exception;
  void action(JSONObject action);
  void garage(JSONObject state);
 }
 private final Host host;
 private final File credential;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private boolean running=false,inFlight=false;
 private int generation;
 private JSONObject result;
 private JSONObject maintenance;
 private JSONObject maintenanceAck;
 private long maintenanceDeadline;
 boolean submitMaintenance(JSONObject entry){
  if(!running||!credential.isFile()||maintenance!=null)return false;
  maintenance=entry;maintenanceAck=null;maintenanceDeadline=android.os.SystemClock.elapsedRealtime()+45000;
  return true;
 }
 private void garageState(JSONObject state)throws Exception{
  if(maintenanceAck!=null)state.put("maintenance_result",maintenanceAck);
  if(maintenance!=null)state.put("maintenance_pending",maintenance.optString("id"));
  host.garage(state);
 }
 PrototypeMcpLink(Host host,File credential){this.host=host;this.credential=credential;}
 private static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return s.toString();}
 private void sign(HttpURLConnection c,byte[] body)throws Exception{
  String[] parts;
  try(FileInputStream in=new FileInputStream(credential)){byte[] data=new byte[256];int n=in.read(data);if(n<=0||n>=data.length)throw new IllegalArgumentException("credential");parts=new String(data,0,n,StandardCharsets.UTF_8).trim().split(":",-1);}
  if(parts.length!=2||!parts[0].matches("[a-z0-9-]{8,64}")||!parts[1].matches("[a-f0-9]{64}"))throw new IllegalArgumentException("credential");
  byte[] key=new byte[32];for(int i=0;i<32;i++)key[i]=(byte)Integer.parseInt(parts[1].substring(i*2,i*2+2),16);
  String stamp=Long.toString(System.currentTimeMillis()),nonce=UUID.randomUUID().toString().replace("-","");
  Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));
  mac.update(("lototi-garage-v1\n"+parts[0]+"\n"+stamp+"\n"+nonce+"\n").getBytes(StandardCharsets.UTF_8));
  c.setRequestProperty("X-LoToTi-Device",parts[0]);c.setRequestProperty("X-LoToTi-Time",stamp);
  c.setRequestProperty("X-LoToTi-Nonce",nonce);c.setRequestProperty("X-LoToTi-Signature",hex(mac.doFinal(body)));
  java.util.Arrays.fill(key,(byte)0);
 }
 void start(){if(running)return;running=true;generation++;tick();}
 void stop(){running=false;generation++;handler.removeCallbacksAndMessages(null);}
 void destroy(){stop();worker.shutdownNow();}
 void result(JSONObject r){result=r;}
 private void tick(){
  if(!running)return;
  if(inFlight){handler.postDelayed(this::tick,1000);return;}
  try{
   JSONObject payload=host.snapshot();
   if(maintenance!=null&&android.os.SystemClock.elapsedRealtime()>=maintenanceDeadline){
    maintenanceAck=new JSONObject().put("id",maintenance.optString("id")).put("status","unconfirmed");maintenance=null;
   }
   JSONObject submitted=maintenance;
   if(submitted!=null)payload.put("maintenance_entry",submitted);
   JSONObject sent=result;
   if(sent!=null)payload.put("result",sent);
   final byte[] bytes=payload.toString().getBytes(StandardCharsets.UTF_8);
   final int g=generation;
   inFlight=true;
   worker.execute(()->{
    JSONObject reply=null;
    HttpURLConnection c=null;
    try{
     boolean enrolled=credential.isFile();
     c=(HttpURLConnection)new URL("http://100.73.225.127:4423/"+(enrolled?"device-v2":"device")).openConnection();
     c.setConnectTimeout(1800);c.setReadTimeout(2200);c.setInstanceFollowRedirects(false);
     c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");
     if(enrolled)sign(c,bytes);
     try(var o=c.getOutputStream()){o.write(bytes);}
     if(c.getResponseCode()==200)try(var i=c.getInputStream()){reply=new JSONObject(new String(OtaActivity.read(i,65536),StandardCharsets.UTF_8));}
    }catch(Exception ignored){}finally{if(c!=null)c.disconnect();}
    final JSONObject r=reply;
    handler.post(()->{
     inFlight=false;
     if(!running)return;
     if(generation!=g){handler.postDelayed(this::tick,1000);return;}
     if(r!=null){
      if(result==sent)result=null;
      JSONObject ack=r.optJSONObject("maintenance_result");
      if(submitted!=null&&maintenance==submitted&&ack!=null&&submitted.optString("id").equals(ack.optString("id"))&&java.util.Set.of("saved","rejected").contains(ack.optString("status"))){maintenanceAck=ack;maintenance=null;}
      JSONObject garage=r.optJSONObject("garage");
      try{garageState(garage==null?new JSONObject():garage);}catch(Exception ignored){}

      JSONObject a=r.optJSONObject("action");if(a!=null)host.action(a);
     }else {try{garageState(new JSONObject());}catch(Exception ignored){}}
     handler.postDelayed(this::tick,1000);
    });
   });
  }catch(Exception e){inFlight=false;handler.postDelayed(this::tick,1000);}
 }
}
