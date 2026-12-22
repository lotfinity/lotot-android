package com.fr3ts0n.ecu.gui.androbd;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Build;
import android.util.Base64;
import android.view.View;
import android.webkit.WebView;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** User-initiated report. Never reads logcat, other apps, raw OBD traffic, account secrets or location. */
final class SupportReport {
    private static final String ENDPOINT="https://lototi.lotfinity.tech/v1/support/report";
    private static boolean busy=false;
    private static final java.util.ArrayDeque<JSONObject> EVENTS=new java.util.ArrayDeque<>();
    private static String lastConnection="";
    static synchronized void noteConnection(String value){
        String state=safe(value,"live","offline","demo","connecting","lost","error");
        if(state.equals(lastConnection))return;
        lastConnection=state;
        try {
            if(EVENTS.size()>=40)EVENTS.removeFirst();
            EVENTS.addLast(new JSONObject().put("event","connection").put("state",state).put("at",System.currentTimeMillis()/1000));
        } catch(Exception ignored){}
    }
    private static synchronized org.json.JSONArray events(){
        org.json.JSONArray out=new org.json.JSONArray();
        long now=System.currentTimeMillis()/1000;
        for(JSONObject e:EVENTS)if(now-e.optLong("at")<=1800)out.put(e);
        return out;
    }
    private static String tr(String l,String en,String fr,String ar){return "fr".equals(l)?fr:("ar".equals(l)||"ar-DZ".equals(l))?ar:en;}
    private static byte[] capture(WebView w){
        Bitmap b=null;
        try{
            int width=w.getWidth(),height=w.getHeight();if(width<=0||height<=0)return null;
            float scale=Math.min(1f,1024f/Math.max(width,height));
            b=Bitmap.createBitmap(Math.max(1,(int)(width*scale)),Math.max(1,(int)(height*scale)),Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(b);c.scale(scale,scale);w.draw(c);
            ByteArrayOutputStream out=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,75,out);
            return out.size()<=300000?out.toByteArray():null;
        }catch(Exception|OutOfMemoryError e){return null;}finally{if(b!=null)b.recycle();}
    }
    private static String safe(String v,String... allowed){for(String a:allowed)if(a.equals(v))return a;return "unknown";}
    static void open(Activity a,WebView web,String lang,int revision,String status,String medium,boolean ai){
        if(busy||a.isFinishing()||a.isDestroyed())return;
        noteConnection(status);
        busy=true;
        final byte[] image=capture(web);
        final LinearLayout content=new LinearLayout(a);content.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*a.getResources().getDisplayMetrics().density);content.setPadding(pad,pad,pad,pad);
        TextView intro=new TextView(a);intro.setText(tr(lang,"Describe the problem. Review the optional screenshot before sending. It may contain personal information.","Décrivez le problème. Vérifiez la capture facultative avant l’envoi : elle peut contenir des informations personnelles.","صف المشكلة وراجع لقطة الشاشة الاختيارية قبل الإرسال، فقد تحتوي على معلومات شخصية."));content.addView(intro);
        EditText question=new EditText(a);question.setHint(tr(lang,"Your question or problem","Votre question ou problème","سؤالك أو مشكلتك"));question.setMinLines(3);question.setMaxLines(6);question.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2000)});content.addView(question);
        CheckBox diagnostics=new CheckBox(a);diagnostics.setText(tr(lang,"Include technical status and recent connection events (no raw logs or identifiers)","Joindre l’état technique et les événements de connexion récents (sans journaux bruts ni identifiants)","إرفاق الحالة التقنية وأحداث الاتصال الأخيرة دون سجلات خام أو معرّفات"));diagnostics.setChecked(true);content.addView(diagnostics);
        CheckBox screenshot=new CheckBox(a);screenshot.setText(tr(lang,"Include the reviewed screenshot","Joindre la capture vérifiée","إرفاق لقطة الشاشة بعد مراجعتها"));screenshot.setChecked(false);screenshot.setEnabled(image!=null);content.addView(screenshot);
        if(image!=null){ImageView preview=new ImageView(a);preview.setAdjustViewBounds(true);preview.setMaxHeight((int)(240*a.getResources().getDisplayMetrics().density));preview.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(image,0,image.length));content.addView(preview);}
        TextView privacy=new TextView(a);privacy.setText(tr(lang,"Only send information you wish to share with LoToTi support. Screenshots may show private details. Reports are kept for up to 30 days.","N’envoyez que les informations que vous souhaitez partager avec l’assistance LoToTi. Les captures peuvent afficher des données privées. Conservation : 30 jours maximum.","أرسل فقط المعلومات التي ترغب في مشاركتها مع دعم LoToTi. قد تحتوي الصور على بيانات خاصة. مدة الاحتفاظ 30 يوماً كحد أقصى."));content.addView(privacy);
        ScrollView scroll=new ScrollView(a);scroll.addView(content);
        final boolean[] sending={false};
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(tr(lang,"LoToTi support","Assistance LoToTi","دعم LoToTi")).setView(scroll)
            .setNegativeButton(tr(lang,"Cancel","Annuler","إلغاء"),null).setPositiveButton(tr(lang,"Send report","Envoyer le rapport","إرسال التقرير"),null).create();
        dialog.setOnDismissListener(d->{if(!sending[0]){busy=false;if(image!=null)java.util.Arrays.fill(image,(byte)0);}});
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String message=question.getText().toString().trim();
            if(message.isEmpty()){question.setError(tr(lang,"Enter a question","Saisissez votre question","أدخل سؤالك"));return;}
            final JSONObject report=new JSONObject();
            try{
                report.put("message",message).put("consent",true).put("language",safe(lang,"en","fr","ar-DZ","ar")).put("version",BuildConfig.VERSION_CODE);
                if(diagnostics.isChecked())report.put("technical",new JSONObject().put("android_api",Build.VERSION.SDK_INT).put("ui_revision",revision).put("connection",safe(status,"live","offline","demo","connecting","lost","error")).put("medium",safe(medium,"classic","ble","usb","network")).put("ai_enrolled",ai).put("events",events()));
                if(screenshot.isChecked()&&image!=null)report.put("screenshot",Base64.encodeToString(image,Base64.NO_WRAP));
            }catch(Exception e){return;}
            sending[0]=true;dialog.setCancelable(false);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            new Thread(()->{
                String ticket=null;
                try{ticket=send(a,report);}catch(Exception ignored){}
                final String result=ticket;
                a.runOnUiThread(()->{
                    busy=false;if(image!=null)java.util.Arrays.fill(image,(byte)0);
                    if(a.isFinishing()||a.isDestroyed())return;
                    dialog.dismiss();
                    new AlertDialog.Builder(a).setTitle(tr(lang,"LoToTi support","Assistance LoToTi","دعم LoToTi")).setMessage(result!=null?tr(lang,"Report received. Ticket: ","Rapport reçu. Référence : ","تم استلام التقرير. رقم التذكرة: ")+result:tr(lang,"Report not sent. Check your connection and enrollment, then try again.","Rapport non envoyé. Vérifiez votre connexion et votre activation, puis réessayez.","لم يُرسل التقرير. تحقق من الاتصال والتفعيل ثم حاول مجدداً.")).setPositiveButton("OK",null).show();
                });
            },"lototi-support").start();
        }));
        dialog.show();
    }
    private static String send(Activity a,JSONObject report)throws Exception{
        String token=OtaEnrollmentCredential.load(a);
        if(!token.matches("[A-Za-z0-9_-]{43}"))throw new IOException("enrollment");
        byte[] payload=report.toString().getBytes(StandardCharsets.UTF_8);
        if(payload.length>430000)throw new IOException("size");
        HttpURLConnection h=(HttpURLConnection)new URL(ENDPOINT).openConnection();
        try{
            h.setInstanceFollowRedirects(false);h.setConnectTimeout(8000);h.setReadTimeout(15000);h.setRequestMethod("POST");h.setDoOutput(true);
            h.setRequestProperty("Authorization","Bearer "+token);h.setRequestProperty("Content-Type","application/json");h.setRequestProperty("User-Agent","LoToTi-Android/"+BuildConfig.VERSION_NAME);h.setFixedLengthStreamingMode(payload.length);
            try(OutputStream o=h.getOutputStream()){o.write(payload);}
            if(h.getResponseCode()!=200)throw new IOException("support unavailable");
            try(InputStream in=h.getInputStream()){
                String id=new JSONObject(new String(OtaActivity.read(in,4096),StandardCharsets.UTF_8)).getString("ticket");
                if(!id.matches("LT-[A-F0-9]{16}"))throw new IOException("ticket");return id;
            }
        }finally{java.util.Arrays.fill(payload,(byte)0);h.disconnect();}
    }
}
