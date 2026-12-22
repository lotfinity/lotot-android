package com.fr3ts0n.ecu.gui.androbd;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Explicit foreground-only voice dictation. No audio files, background recording or auto-send. */
final class VoiceInput {
    static final int PERMISSION=1941;
    private final Activity activity;
    private final BooleanSupplier allowed;
    private final Consumer<JSONObject> emit;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private String id="";
    private android.app.AlertDialog notice;
    private String noticeId="";
    private final Runnable timeout=()->finish("timeout","");
    VoiceInput(Activity a,BooleanSupplier gate,Consumer<JSONObject> sink){activity=a;allowed=gate;emit=sink;}
    static boolean validId(String s){return s!=null&&s.matches("[A-Za-z0-9_-]{1,64}");}
    static String language(String s){return "fr".equals(s)?"fr-FR":("ar".equals(s)||"ar-DZ".equals(s))?"ar-DZ":"en-US";}
    private void event(String req,String state,String text){
        try{emit.accept(new JSONObject().put("id",req).put("state",state).put("text",text));}catch(Exception ignored){}
    }
    void start(String request,String locale){
        if(!validId(request)||!allowed.getAsBoolean())return;
        if(busy()){event(request,"busy","");return;}
        android.content.SharedPreferences prefs=activity.getSharedPreferences("voice-privacy",Activity.MODE_PRIVATE);
        if(!prefs.getBoolean("android-service-consent",false)){
            noticeId=request;
            String lang=language(locale);
            String title=lang.startsWith("fr")?"Dictée vocale":lang.startsWith("ar")?"الإملاء الصوتي":"Voice dictation";
            String message=lang.startsWith("fr")?"Le service vocal Android peut traiter votre audio en ligne. Le texte n’est pas envoyé automatiquement.":lang.startsWith("ar")?"قد يعالج نظام أندرويد صوتك عبر الإنترنت. لا يتم إرسال النص تلقائياً.":"Android’s speech service may process your audio online. The transcript will not be sent automatically.";
            notice=new android.app.AlertDialog.Builder(activity).setTitle(title).setMessage(message)
                .setNegativeButton(android.R.string.cancel,(d,w)->event(request,"cancelled",""))
                .setPositiveButton(android.R.string.ok,(d,w)->{prefs.edit().putBoolean("android-service-consent",true).apply();notice=null;noticeId="";start(request,locale);})
                .setOnCancelListener(d->event(request,"cancelled","")).create();
            notice.setOnDismissListener(d->{notice=null;noticeId="";});
            notice.show();return;
        }
        if(activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            event(request,"permission","");
            activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},PERMISSION);
            return;
        }
        if(!SpeechRecognizer.isRecognitionAvailable(activity)){event(request,"unavailable","");return;}
        id=request;
        try{
            // Prefer on-device recognition where available; otherwise the Android-selected speech service.
            if(android.os.Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(activity))
                recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(activity);
            else recognizer=SpeechRecognizer.createSpeechRecognizer(activity);
            final SpeechRecognizer session=recognizer;
            recognizer.setRecognitionListener(new RecognitionListener(){
                private boolean current(){return recognizer==session&&!id.isEmpty();}
                public void onReadyForSpeech(Bundle b){if(current())event(id,"listening","");}
                public void onBeginningOfSpeech(){}
                public void onRmsChanged(float rms){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){if(current())event(id,"processing","");}
                public void onError(int e){if(current())finish(e==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS?"permission":e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT?"no_match":"error","");}
                public void onResults(Bundle b){if(!current())return;ArrayList<String> v=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String result=v==null||v.isEmpty()?"":v.get(0).trim();
                    finish(result.isEmpty()?"no_match":"result",result.length()>1000?result.substring(0,1000):result);}
                public void onPartialResults(Bundle b){}
                public void onEvent(int type,Bundle b){}
            });
            Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,language(locale));
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false);
            event(id,"listening","");
            handler.postDelayed(timeout,18000);
            recognizer.startListening(i);
        }catch(Exception e){finish("error","");}
    }
    boolean busy(){return !id.isEmpty()||notice!=null;}
    void cancel(String req){if(notice!=null&&noticeId.equals(req)){notice.dismiss();event(req,"cancelled","");}if(id.equals(req))finish("cancelled","");}
    void cancel(){if(notice!=null)cancel(noticeId);if(!id.isEmpty())finish("cancelled","");}
    private void finish(String state,String text){
        String old=id;id="";handler.removeCallbacks(timeout);
        SpeechRecognizer r=recognizer;recognizer=null;
        if(r!=null){try{r.cancel();r.destroy();}catch(Exception ignored){}}
        if(!old.isEmpty())event(old,state,allowed.getAsBoolean()?text:"");
    }
}
