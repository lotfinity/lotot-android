package com.fr3ts0n.ecu.gui.androbd;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Future signed-UI provider selection uses a fixed authenticated HTTPS endpoint.
 * No provider key, arbitrary URL, disk audio, auto-send or background capture.
 */
final class ServerVoiceInput {
    static final int RATE=16000, MAX_BYTES=RATE*2*10;
    private final Activity activity;
    private final BooleanSupplier allowed;
    private final Consumer<JSONObject> emit;
    private final Handler main=new Handler(Looper.getMainLooper());
    private Session active;
    private AlertDialog consent;
    private String pending="";
    private static final class Session {
        final String id,language,hints;
        volatile boolean cancelled,stop;
        volatile AudioRecord recorder;
        volatile HttpURLConnection connection;
        Session(String id,String language,String hints){this.hints=hints;this.id=id;this.language=language;}
    }
    ServerVoiceInput(Activity a,BooleanSupplier gate,Consumer<JSONObject> sink){activity=a;allowed=gate;emit=sink;}
    private void event(String id,String state,String text){
        try{emit.accept(new JSONObject().put("id",id).put("state",state).put("text",text));}catch(Exception ignored){}
    }
    boolean busy(){return active!=null||consent!=null;}
    private String label(String locale,String en,String fr,String ar){return "fr".equals(locale)?fr:locale!=null&&locale.startsWith("ar")?ar:en;}
    void start(String id,String locale,String hints){
        if(hints==null||hints.length()>1000){event(id,"error","");return;}
        if(!VoiceInput.validId(id)||!allowed.getAsBoolean())return;
        if(busy()){event(id,"busy","");return;}
        if(activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            event(id,"permission","");activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},VoiceInput.PERMISSION);return;
        }
        pending=id;
        consent=new AlertDialog.Builder(activity)
            .setTitle(label(locale,"Voice transcription","Transcription vocale","تحويل الصوت إلى نص"))
            .setMessage(label(locale,"Record up to 10 seconds and send the audio and relevant place or vehicle names to LoToTi's transcription service? Review the text before using it.","Enregistrer jusqu’à 10 secondes et envoyer l’audio et les noms de lieux ou de véhicules utiles au service de transcription LoToTi ? Vérifiez ensuite le texte.","تسجيل حتى 10 ثوانٍ وإرسال الصوت وأسماء الأماكن أو السيارات المعنية إلى خدمة LoToTi لتحويله إلى نص؟ راجع النص قبل استخدامه."))
            .setNegativeButton(android.R.string.cancel,(d,w)->event(id,"cancelled",""))
            .setPositiveButton(android.R.string.ok,(d,w)->{if(allowed.getAsBoolean())begin(id,locale,hints);else event(id,"cancelled","");})
            .setOnCancelListener(d->event(id,"cancelled",""))
            .create();
        consent.setOnDismissListener(d->{consent=null;pending="";});
        consent.show();
    }
    private void begin(String id,String locale,String hints){
        BetaAiCredential credential=BetaAiCredential.load(activity);
        if(credential==null){event(id,"unavailable","");return;}
        Session s=new Session(id,VoiceInput.language(locale),hints);active=s;
        
        new Thread(()->run(s,credential),"LoToTi-transcription").start();
    }
    void finish(String id){Session s=active;if(s!=null&&s.id.equals(id))s.stop=true;}
    void cancel(String id){
        if(consent!=null&&pending.equals(id)){consent.dismiss();event(id,"cancelled","");}
        Session s=active;
        if(s==null||!s.id.equals(id))return;
        active=null;s.cancelled=true;s.stop=true;
        AudioRecord rec=s.recorder;if(rec!=null)try{rec.stop();}catch(Exception ignored){}
        HttpURLConnection h=s.connection;if(h!=null)h.disconnect();
        event(id,"cancelled","");
    }
    void cancel(){if(consent!=null)cancel(pending);if(active!=null)cancel(active.id);}
    static byte[] wav(byte[] pcm,int size){
        ByteBuffer b=ByteBuffer.allocate(44+size).order(ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36+size).put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16).putShort((short)1).putShort((short)1).putInt(RATE).putInt(RATE*2).putShort((short)2).putShort((short)16).put("data".getBytes(StandardCharsets.US_ASCII)).putInt(size).put(pcm,0,size);
        return b.array();
    }
    private void run(Session s,BetaAiCredential credential){
        byte[] pcm=new byte[MAX_BYTES],audio=null;
        String state="error",text="";
        try{
            if(s.cancelled)return;
            int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0)throw new IllegalStateException("microphone unavailable");
            AudioRecord rec=new AudioRecord(MediaRecorder.AudioSource.MIC,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,4096));
            s.recorder=rec;int n=0;
            try{
                if(s.cancelled)return;
                if(rec.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("microphone unavailable");
                rec.startRecording();
                if(rec.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException();
                main.post(()->{if(active==s&&allowed.getAsBoolean())event(s.id,"listening","");});
                while(!s.cancelled&&!s.stop&&n<MAX_BYTES){
                    int count=rec.read(pcm,n,Math.min(3200,MAX_BYTES-n));
                    if(count<=0)break;n+=count;
                }
            }finally{try{rec.stop();}catch(Exception ignored){}rec.release();s.recorder=null;}
            if(s.cancelled)return;
            if(n<3200){state="no_match";return;}
            n-=n%2;audio=wav(pcm,n);
            main.post(()->{if(active==s&&allowed.getAsBoolean())event(s.id,"processing","");});
            HttpURLConnection h=(HttpURLConnection)new URL(BetaAiCredential.BASE+"/transcribe").openConnection();s.connection=h;
            try{
                if(s.cancelled)return;
                h.setInstanceFollowRedirects(false);h.setConnectTimeout(6000);h.setReadTimeout(25000);h.setRequestMethod("POST");h.setDoOutput(true);
                h.setRequestProperty("Authorization","Bearer "+credential.token);
                h.setRequestProperty("Content-Type","audio/wav");h.setRequestProperty("X-LoToTi-Language",s.language);
                if(!s.hints.isEmpty())h.setRequestProperty("X-LoToTi-Context",android.util.Base64.encodeToString(s.hints.getBytes(StandardCharsets.UTF_8),android.util.Base64.NO_WRAP));
                h.setRequestProperty("User-Agent","LoToTi-Android/"+BuildConfig.VERSION_NAME);
                h.setFixedLengthStreamingMode(audio.length);
                try(OutputStream o=h.getOutputStream()){if(s.cancelled)return;o.write(audio);}
                if(h.getResponseCode()!=200){state="unavailable";return;}
                try(InputStream i=h.getInputStream()){
                    String result=new JSONObject(new String(OtaActivity.read(i,8192),StandardCharsets.UTF_8)).optString("text","").trim();
                    if(!result.isEmpty()){text=result.length()>1000?result.substring(0,1000):result;state="result";}else state="no_match";
                }
            }finally{h.disconnect();s.connection=null;}
        }catch(Exception ignored){}finally{
            Arrays.fill(pcm,(byte)0);if(audio!=null)Arrays.fill(audio,(byte)0);
            final String finalState=state,finalText=text;
            main.post(()->{if(active==s){active=null;if(!s.cancelled&&allowed.getAsBoolean())event(s.id,finalState,finalText);}});
        }
    }
}
