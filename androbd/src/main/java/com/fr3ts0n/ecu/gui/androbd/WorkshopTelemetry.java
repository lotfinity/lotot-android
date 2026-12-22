package com.fr3ts0n.ecu.gui.androbd;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.*;
/** Native credential, encrypted bounded offline queue. No token or persistent data exposed to JavaScript. */
final class WorkshopTelemetry {
 private static volatile WorkshopTelemetry instance;
 static synchronized WorkshopTelemetry of(Context ctx){if(instance==null)instance=new WorkshopTelemetry(ctx.getApplicationContext());return instance;}
 private static final int LIMIT=600;
 private static final long TTL=7L*86400000;
 private final Context c; private final android.content.SharedPreferences prefs;
 private final ScheduledThreadPoolExecutor worker=new ScheduledThreadPoolExecutor(1);
 private final Store db; private volatile boolean enabled,foreground; private volatile int queued,dropped; private volatile String status="inactive";private long lastStatus,nextAttempt;
 private WorkshopTelemetry(Context c){this.c=c;prefs=c.getSharedPreferences("workshop-telemetry-v1",Context.MODE_PRIVATE);enabled=BetaAiCredential.workshop()&&prefs.getBoolean("consent",false);db=new Store(c);worker.scheduleWithFixedDelay(this::drain,1,3,TimeUnit.SECONDS);}
 boolean consent(boolean next){if(!BetaAiCredential.workshop())return false;if(!prefs.edit().putBoolean("consent",next).commit())return false;enabled=next;if(!next){status="inactive";worker.execute(()->{try{db.getWritableDatabase().delete("packets",null,null);queued=0;}catch(Exception ignored){}});}else{status="pending";worker.execute(()->{nextAttempt=0;drain();});}return true;}
 void foreground(boolean on){foreground=on;if(on&&enabled)worker.execute(this::drain);}
 String state(){try{return new JSONObject().put("enabled",enabled).put("queued",queued).put("dropped",dropped).put("status",status).toString();}catch(Exception e){return "{}";}}
 boolean enqueue(String raw){
  if(!enabled||!foreground||!BetaAiCredential.workshop())return false;
  try{
   JSONObject p=WorkshopPacket.parse(raw,System.currentTimeMillis());
   if(!WorkshopCatalogSelection.packetValid(c,p))return false;
   p.put("event_id",UUID.randomUUID().toString()).put("build",BuildConfig.VERSION_CODE);
   String revision=new JSONObject(ProfileOtaLifecycle.state()).optString("active","");
   p.put("profile_revision",revision.matches("[A-Za-z0-9_.:-]{0,80}")?revision:"");
   byte[] plain=p.toString().getBytes(StandardCharsets.UTF_8);
   if(plain.length>64000)return false;
   if(worker.getQueue().size()>32)return false;
   worker.execute(()->{try{if(!enabled)return;SQLiteDatabase d=db.getWritableDatabase();ContentValues v=new ContentValues();v.put("created",System.currentTimeMillis());v.put("payload",encrypt(plain));d.insertOrThrow("packets",null,v);trim(d);}catch(Exception e){status="queue_error";}finally{Arrays.fill(plain,(byte)0);}});return true;
  }catch(Exception e){return false;}
 }
 private void trim(SQLiteDatabase d){int n=d.delete("packets","created<?",new String[]{Long.toString(System.currentTimeMillis()-TTL)});int excess=(int)DatabaseUtilsCompat.count(d)-LIMIT;if(excess>0)n+=d.delete("packets","id IN (SELECT id FROM packets ORDER BY id LIMIT "+excess+")",null);queued=(int)DatabaseUtilsCompat.count(d);dropped+=n;}
 private void drain(){
  if(!enabled||!foreground||!BetaAiCredential.workshop())return;
  try{
   SQLiteDatabase d=db.getWritableDatabase();trim(d);BetaAiCredential credential=BetaAiCredential.load(c);
   if(credential==null){status="enrollment_required";return;}
   long now=System.currentTimeMillis();if(now<nextAttempt)return;
   if(now-lastStatus>=30000||!status.equals("authorized")){
    JSONObject grant=BetaAiCredential.post(credential.token,"/workshop/status",new JSONObject());
    if(!grant.optBoolean("authorized")){status="grant_required";nextAttempt=now+30000;return;}lastStatus=now;status="authorized";
   }
   for(int i=0;i<4&&enabled&&foreground;i++){
    long id;byte[] encrypted;
    try(Cursor r=d.query("packets",new String[]{"id","payload"},null,null,null,null,"id","1")){if(!r.moveToFirst())break;id=r.getLong(0);encrypted=r.getBlob(1);}
    byte[] plain=decrypt(encrypted);JSONObject packet;
    try{packet=new JSONObject(new String(plain,StandardCharsets.UTF_8));}finally{Arrays.fill(plain,(byte)0);}
    if(!enabled||!foreground)break;
    JSONObject ack;try{ack=BetaAiCredential.post(credential.token,"/workshop/telemetry",packet);}catch(BetaAiCredential.HttpFailure e){if(e.code==400||e.code==409||e.code==422){d.delete("packets","id=?",new String[]{Long.toString(id)});queued=(int)DatabaseUtilsCompat.count(d);dropped++;continue;}throw e;}
    if(!packet.getString("event_id").equals(ack.optString("event_id"))||!ack.optBoolean("ok"))throw new IllegalStateException("ack");
    d.delete("packets","id=?",new String[]{Long.toString(id)});queued=(int)DatabaseUtilsCompat.count(d);
   }
  }catch(BetaAiCredential.HttpFailure e){status=e.code==401||e.code==403?"grant_required":"server_unavailable";nextAttempt=System.currentTimeMillis()+30000;}
  catch(Exception e){status="server_unavailable";nextAttempt=System.currentTimeMillis()+15000;}
 }
 private javax.crypto.SecretKey key()throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);String alias=c.getPackageName()+".workshop.queue.v1";java.security.Key k=ks.getKey(alias,null);
  if(k instanceof javax.crypto.SecretKey)return (javax.crypto.SecretKey)k;
  KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return g.generateKey();
 }
 private byte[] encrypt(byte[] plain)throws Exception{Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());byte[] iv=cipher.getIV(),ct=cipher.doFinal(plain);if(iv.length!=12)throw new IllegalStateException("iv");byte[] out=new byte[12+ct.length];System.arraycopy(iv,0,out,0,12);System.arraycopy(ct,0,out,12,ct.length);return out;}
 private byte[] decrypt(byte[] raw)throws Exception{if(raw.length<29||raw.length>65000)throw new IllegalArgumentException("size");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,raw,0,12));return cipher.doFinal(raw,12,raw.length-12);}
 private static final class Store extends SQLiteOpenHelper{
  Store(Context c){super(c,"workshop-queue-v1.db",null,1);}
  @Override public void onCreate(SQLiteDatabase d){d.execSQL("CREATE TABLE packets(id INTEGER PRIMARY KEY AUTOINCREMENT,created INTEGER NOT NULL,payload BLOB NOT NULL)");}
  @Override public void onUpgrade(SQLiteDatabase d,int a,int b){throw new IllegalStateException("schema");}
 }
 private static final class DatabaseUtilsCompat{static long count(SQLiteDatabase d){return android.database.DatabaseUtils.queryNumEntries(d,"packets");}}
}
