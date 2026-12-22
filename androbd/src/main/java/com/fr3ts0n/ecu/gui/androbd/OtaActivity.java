package com.fr3ts0n.ecu.gui.androbd;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Base64;
import android.widget.*;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;

public final class OtaActivity extends Activity {
    private static final String BASE="https://lototi.lotfinity.tech";
    static final String PUB="MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAr1AKt5AgwihVUTW4QGJoxcYgA5fop0lGyWM2eeO41IylYunHy6I6zKLlafU6vYQFYJ9WhoLWFPzrVbXYvtRdWkbvIrfupDMIo68O7QPdFAFPzwzIeGIlLyy6VC0FCEMfceidZm9wZh/NMBAzTR5pBBmldgro3H8+tqnM4kB/7zIfSgMtjF5o++9jX105H1a/GA+WOF8YgHJWot+zOygOaCJL0EJVvUnZVOEUK7xMID9VVL/Fhm6CYruXj+HRfOtGYhs7FIvECcL4hpqBPDSRUEX/58qnwKS5IULaVST0v6sDHrah1P/DYZhsfw4/ScD/dEAAkvpQkGPlqHxxhpTfSb+Y6XFlYX2Iuj1R9Fh/ogi8bbk3rao/a0fGzl6+CQNZKVILr58j81nCFSPkgUqVB+lyQVFfHxLYm2sTwDkLzlWalkKe3Mo4O+mxtzyaGviErhqATJpIK2I50nV7JEqId+xSonry8dINcbd0yEqlNW9GB2yTNIExW1Eli3M6fpK1AgMBAAE=";
    private TextView status;
    private LinearLayout activation, advanced, updateCard;
    private Button primary, aiEnroll, advancedToggle, back;
    private boolean enrolled, dark=true, expanded;
    private int bg,surface,ink,muted,accent,line;
    private String lang="en";
    private EditText invite;
    private Button enroll, report, uiRollback, uiBundled;
    private JSONObject uiRelease;
    private UiOtaStore uiStore;
    private TextView uiVersion, versionLabel;
    private JSONObject release;
    private boolean busy;
    private String token() throws Exception {return OtaEnrollmentCredential.load(this);}
    static byte[] read(InputStream in,int limit)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] b=new byte[8192]; int n;
        while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Response too large");out.write(b,0,n);}return out.toByteArray();
    }
    private HttpURLConnection connection(String path,String method,boolean auth)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(BASE+path).openConnection();
        c.setRequestProperty("User-Agent","LoToTi/"+BuildConfig.VERSION_CODE+" Android");c.setRequestProperty("Accept","application/json, application/zip, application/vnd.android.package-archive");c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setRequestMethod(method);
        if(auth){String t=token();if(t.isEmpty())throw new IOException("Enroll first");c.setRequestProperty("Authorization","Bearer "+t);}
        return c;
    }
    private JSONObject request(String path,JSONObject body,boolean auth)throws Exception{
        HttpURLConnection c=connection(path,body==null?"GET":"POST",auth);
        try{
            if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
            if(c.getResponseCode()!=200)throw new IOException("Server rejected request ("+c.getResponseCode()+")");
            try(InputStream in=c.getInputStream()){return new JSONObject(new String(read(in,32768),StandardCharsets.UTF_8));}
        }finally{c.disconnect();}
    }
    private JSONObject manifest()throws Exception{return signedManifest("/v1/manifest");}
    private JSONObject signedManifest(String path)throws Exception{
        JSONObject e=request(path,null,true);
        JSONObject m=verifyEnvelope(e);
        if(!channel().equals(m.getString("channel")))throw new SecurityException("Wrong update channel");
        long now=System.currentTimeMillis()/1000;
        if(m.getLong("expires")<now||m.getLong("expires")>now+1800)throw new SecurityException("Manifest expired or clock incorrect");
        m.put("_signed_envelope",e);return m;
    }
    static JSONObject verifyEnvelope(JSONObject e)throws Exception{
        byte[] raw=Base64.decode(e.getString("payload"),Base64.DEFAULT);
        Signature s=Signature.getInstance("SHA256withRSA");
        s.initVerify(KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.decode(PUB,Base64.DEFAULT))));
        s.update(raw);if(!s.verify(Base64.decode(e.getString("signature"),Base64.DEFAULT)))throw new SecurityException("Manifest signature invalid");
        JSONObject m=new JSONObject(new String(raw,StandardCharsets.UTF_8));
        return m;
    }
    private int version()throws Exception{return getPackageManager().getPackageInfo(getPackageName(),0).versionCode;}
    private void validateRelease(JSONObject r)throws Exception{
        if(!getPackageName().equals(r.getString("package"))||r.getInt("version")<=version()||r.getLong("size")<=0||r.getLong("size")>200_000_000L)throw new SecurityException("Incompatible or non-newer release");
    }
    private static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(java.util.Locale.ROOT,"%02x",v&255));return s.toString();}
    @SuppressWarnings("deprecation") private String signer(PackageInfo p)throws Exception{
        if(p==null||p.signatures==null||p.signatures.length!=1)throw new SecurityException("Unexpected APK signer");
        return hex(MessageDigest.getInstance("SHA-256").digest(p.signatures[0].toByteArray()));
    }
    private File download()throws Exception{
        JSONObject fresh=manifest().optJSONObject("release");
        if(fresh==null||release==null||!fresh.getString("digest").equals(release.getString("digest")))throw new SecurityException("Release changed; check again");
        validateRelease(fresh);
        File dir=new File(getCacheDir(),"ota");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cache unavailable");
        File f=new File(dir,"update.apk");f.delete();
        HttpURLConnection c=connection("/v1/apk","GET",true);
        try{
            if(c.getResponseCode()!=200)throw new IOException("Download rejected");
            MessageDigest md=MessageDigest.getInstance("SHA-256");long total=0;
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(f)){
                byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){total+=n;if(total>fresh.getLong("size"))throw new IOException("APK too large");md.update(buf,0,n);out.write(buf,0,n);}
            }
            if(total!=fresh.getLong("size")||!hex(md.digest()).equals(fresh.getString("digest")))throw new SecurityException("APK checksum mismatch");
            PackageManager pm=getPackageManager();
            PackageInfo p=pm.getPackageArchiveInfo(f.getAbsolutePath(),PackageManager.GET_SIGNATURES);
            String installed=signer(pm.getPackageInfo(getPackageName(),PackageManager.GET_SIGNATURES));
            if(p==null||!getPackageName().equals(p.packageName)||p.versionCode!=fresh.getInt("version")||!installed.equals(signer(p))||!installed.equals(fresh.getString("signer")))throw new SecurityException("APK identity or signer mismatch");
            return f;
        }catch(Exception e){f.delete();throw e;}finally{c.disconnect();}
    }
    private String tr(String en,String fr,String ar){return lang.startsWith("fr")?fr:lang.startsWith("ar")?ar:en;}
    private String channel(){return BetaAiCredential.otaChannel();}
    private boolean investor(){return BetaAiCredential.investor();}
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private android.graphics.drawable.GradientDrawable shape(int color,int border,int radius){
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(dp(1),border);return d;
    }
    private TextView text(LinearLayout parent,String value,float size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(android.graphics.Typeface.DEFAULT,1);v.setLineSpacing(dp(2),1);parent.addView(v);return v;
    }
    private LinearLayout block(LinearLayout parent){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),dp(16),dp(16),dp(16));l.setBackground(shape(surface,line,18));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);parent.addView(l,lp);return l;
    }
    private Button button(LinearLayout l,String title,boolean main){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTypeface(android.graphics.Typeface.DEFAULT,1);b.setTextColor(main?(dark?0xff111600:0xffffffff):ink);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x337f7f7f),shape(main?accent:surface,main?0:line,12),null));
        b.setMinHeight(dp(50));b.setPadding(dp(12),dp(10),dp(12),dp(10));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);l.addView(b,lp);return b;
    }
    private interface Job{void run()throws Exception;}
    private void work(Job job){
        if(busy)return;busy=true;render();show(tr("Checking securely…","Vérification sécurisée…","جارٍ التحقق الآمن…"));
        new Thread(()->{try{job.run();}catch(Exception e){
            if(e instanceof SecurityException)show(tr("Update verification failed. Nothing was installed.","Échec de la vérification. Rien n’a été installé.","فشل التحقق من التحديث. لم يتم تثبيت أي شيء."));
            else if(e.getMessage()!=null&&e.getMessage().contains("401")){enrolled=false;release=null;uiRelease=null;show(tr("Access needs activation. Contact LoToTi support.","Activez votre accès. Contactez l’assistance LoToTi.","يلزم تفعيل الوصول. اتصل بدعم LoToTi."));}
            else show(tr("Could not complete the request. Try again.","Impossible de terminer. Réessayez.","تعذّر إكمال الطلب. عاود جرّب."));
        }finally{runOnUiThread(()->{busy=false;render();});}},"lototi-ota").start();
    }
    private void show(String s){runOnUiThread(()->status.setText(s));}
    private void render(){
        activation.setVisibility(enrolled?android.view.View.GONE:android.view.View.VISIBLE);
        updateCard.setVisibility(enrolled?android.view.View.VISIBLE:android.view.View.GONE);
        enroll.setEnabled(!busy);invite.setEnabled(!busy);
        primary.setEnabled(!busy);primary.setAlpha(busy?.55f:1f);
        primary.setText(busy?tr("Please wait…","Veuillez patienter…","يرجى الانتظار…"):release!=null?tr("Install update","Installer la mise à jour","تثبيت التحديث"):uiRelease!=null?tr("Apply update","Appliquer la mise à jour","تطبيق التحديث"):tr("Check for updates","Rechercher des mises à jour","البحث عن تحديثات"));
        advanced.setVisibility(expanded?android.view.View.VISIBLE:android.view.View.GONE);
        advancedToggle.setText(expanded?tr("Advanced options  −","Options avancées  −","خيارات متقدمة  −"):tr("Advanced options  +","Options avancées  +","خيارات متقدمة  +"));
        advancedToggle.setEnabled(!busy);report.setEnabled(enrolled&&!busy);uiRollback.setEnabled(!busy&&uiStore.active()!=0);uiBundled.setEnabled(!busy&&uiStore.active()!=0);
        if(aiEnroll!=null){aiEnroll.setVisibility(enrolled&&BetaAiCredential.load(this)==null?android.view.View.VISIBLE:android.view.View.GONE);aiEnroll.setEnabled(!busy);}
        uiVersion.setText(tr("Interface: ","Interface : ","الواجهة: ")+(uiStore.active()==0?tr("Built in","Intégrée","مدمجة"):String.valueOf(uiStore.active())));
    }
    private void checkAll()throws Exception{
        release=null;uiRelease=null;
        JSONObject m=manifest();if(!channel().equals(m.getString("channel")))throw new SecurityException("Wrong update channel");
        JSONObject r=m.optJSONObject("release");
        if(r!=null&&r.getInt("version")>version()){
            validateRelease(r);release=r;show(tr("A new app version is ready.","Une nouvelle version est disponible.","نسخة جديدة من التطبيق جاهزة."));return;
        }
        m=signedManifest("/v1/ui/manifest");
        if(!"ui".equals(m.getString("kind"))||!channel().equals(m.getString("channel")))throw new SecurityException("Wrong UI channel");
        r=m.optJSONObject("release");
        if(r!=null&&r.getInt("native_min")<=version()&&r.getInt("native_max")>=version()&&r.getInt("revision")>uiStore.highest()){
            UiOtaStore.compatible(r);uiRelease=r;show(tr("An interface update is ready.","Une mise à jour de l’interface est disponible.","تحديث الواجهة جاهز."));return;
        }
        show(tr("You’re up to date.","Votre application est à jour.","تطبيقك محدّث."));
    }
    private void confirm(String message,Runnable action){
        new AlertDialog.Builder(this).setTitle(tr("Confirm","Confirmer","تأكيد")).setMessage(message)
          .setNegativeButton(tr("Cancel","Annuler","إلغاء"),null).setPositiveButton(tr("Continue","Continuer","متابعة"),(d,w)->action.run()).show();
    }
    private void applyPrimary(){
        if(release==null&&uiRelease==null){work(this::checkAll);return;}
        if(release!=null&&Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));return;
        }
        confirm(tr("Park safely and disconnect diagnostics before updating.","Stationnez en sécurité et déconnectez le diagnostic avant la mise à jour.","أوقف السيارة في مكان آمن وافصل اتصال الفحص قبل التحديث."),()->work(()->{
            if(release!=null){
                File f=download();runOnUiThread(()->{
                    Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(FileProvider.getUriForFile(this,getPackageName()+".provider",f),"application/vnd.android.package-archive");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try{startActivity(i);show(tr("Confirm installation in Android.","Confirmez l’installation dans Android.","أكد التثبيت في أندرويد."));}catch(Exception e){show(tr("Installer unavailable.","Installateur indisponible.","المثبّت غير متاح."));}
                });return;
            }
            JSONObject m=signedManifest("/v1/ui/manifest"),r=m.optJSONObject("release");
            if(!"ui".equals(m.getString("kind"))||!channel().equals(m.getString("channel"))||r==null||uiRelease==null||!r.getString("digest").equals(uiRelease.getString("digest")))throw new SecurityException("UI release changed");
            uiStore.install(r,m.getJSONObject("_signed_envelope"),connection("/v1/ui/bundle","GET",true));uiRelease=null;
            show(tr("Update ready. Reopen LoToTi to apply it.","Mise à jour prête. Rouvrez LoToTi.","التحديث جاهز. أعد فتح LoToTi لتطبيقه."));
        }));
    }
    private void redeemPilot(String code){
        if(!investor()||BetaAiCredential.workshop()||!PilotInvitation.valid(code))return;
        if(enrolled){
            show(tr("This device already has private access. No credentials changed.","Cet appareil dispose déjà d’un accès privé. Aucun identifiant modifié.","هذا الجهاز لديه وصول خاص بالفعل. لم تتغير بيانات الاعتماد."));
            return;
        }
        work(()->{
            String proposed=PilotEnrollment.proposed(this,code);
            JSONObject r=request("/v1/pilot/redeem",new JSONObject().put("code",code).put("install_token",proposed),false);
            if(!investor()||!"investor".equals(r.optString("channel"))||!r.optBoolean("ok"))throw new SecurityException("Invitation channel");
            JSONObject prefs=PilotPreferences.validate(r.getJSONObject("preferences"));
            if("{}".equals(PilotPreferences.load(this))){
                PilotPreferences.save(this,prefs);
                if("system".equals(SettingsActivity.getLanguagePreference(this)))SettingsActivity.setLanguagePreference(this,prefs.getString("language"));
            }
            OtaEnrollmentCredential.save(this,proposed);PilotEnrollment.clear(this);enrolled=true;
            try{BetaAiCredential.enroll(this,"");}
            catch(Exception e){show(tr("Private access is ready. Tap Activate AI to retry.","L’accès privé est prêt. Réessayez d’activer l’IA.","الوصول الخاص جاهز. اضغط تفعيل المساعد لإعادة المحاولة."));return;}
            show(tr("Your private access and AI are ready.","Votre accès privé et l’IA sont prêts.","الوصول الخاص والمساعد جاهزان."));
            runOnUiThread(()->{
                if(isFinishing())return;
                new AlertDialog.Builder(this).setTitle("LoToTi").setMessage(tr("AI access is included. Vehicle readings are shared only with your permission.","L’accès IA est inclus. Le partage des mesures nécessite votre accord.","الوصول للمساعد متاح. مشاركة قراءات السيارة تتطلب موافقتك."))
                    .setPositiveButton(tr("Open LoToTi","Ouvrir LoToTi","فتح LoToTi"),(d,w)->{startActivity(new Intent(this,SplashActivity.class));finish();})
                    .setNegativeButton(android.R.string.cancel,null).show();
            });
        });
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);if(!BuildConfig.LOTOTI_DEVELOPMENT_OTA){finish();return;}
        lang=SettingsActivity.getResolvedLanguage(this);
        // Match LoToTi’s dark surface and lime accent by default, with a light palette when selected.
        dark=!"light".equals(androidx.preference.PreferenceManager.getDefaultSharedPreferences(this).getString("lotot_theme","dark"));
        bg=dark?0xff07090b:0xfff4f6f0;surface=dark?0xff13171a:0xffffffff;ink=dark?0xfff6f8fa:0xff182019;muted=dark?0xffa2abb3:0xff536057;accent=dark?0xffcaff00:0xff547500;line=dark?0xff30373a:0xffd8ded4;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        if(Build.VERSION.SDK_INT>=23)getWindow().getDecorView().setSystemUiVisibility(dark?0:android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        uiStore=new UiOtaStore(this);try{enrolled=!token().isEmpty();}catch(Exception ignored){}
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(12),dp(18),dp(24));root.setLayoutDirection(lang.startsWith("ar")?android.view.View.LAYOUT_DIRECTION_RTL:android.view.View.LAYOUT_DIRECTION_LTR);scroll.addView(root);setContentView(scroll);
        back=button(root,tr("‹  Settings","‹  Paramètres","‹  الإعدادات"),false);back.setLayoutParams(new LinearLayout.LayoutParams(-2,dp(48)));back.setOnClickListener(v->finish());
        TextView heading=text(root,tr("Updates","Mises à jour","التحديثات"),28,ink,true);heading.setPadding(0,dp(18),0,dp(4));
        text(root,tr("Keep LoToTi running at its best.","Maintenez LoToTi à jour.","حافظ على تحديث LoToTi."),14,muted,false);
        LinearLayout info=block(root);
        text(info,"LoToTi",18,accent,true);
        versionLabel=text(info,BuildConfig.VERSION_NAME+"  ·  "+BuildConfig.VERSION_CODE,13,muted,false);
        status=text(info,enrolled?tr("Ready to check for updates.","Prêt à vérifier les mises à jour.","جاهز للتحقق من التحديثات."):tr("Activate your private access once.","Activez votre accès privé une seule fois.","فعّل وصولك الخاص مرة واحدة."),15,ink,false);
        status.setPadding(0,dp(10),0,0);
        activation=block(root);text(activation,tr("Activate LoToTi","Activer LoToTi","تفعيل LoToTi"),19,ink,true);
        text(activation,tr("Enter the invitation you received.","Saisissez votre code d’invitation.","أدخل رمز الدعوة الذي استلمته."),14,muted,false);
        invite=new EditText(this);invite.setSingleLine(true);invite.setInputType(129);invite.setTextColor(ink);invite.setHintTextColor(muted);invite.setHint(tr("Invitation code","Code d’invitation","رمز الدعوة"));invite.setBackground(shape(bg,line,10));invite.setPadding(dp(12),dp(12),dp(12),dp(12));LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,-2);ip.topMargin=dp(12);activation.addView(invite,ip);
        enroll=button(activation,tr("Activate","Activer","تفعيل"),true);
        updateCard=block(root);text(updateCard,tr("Secure updates","Mises à jour sécurisées","تحديثات آمنة"),19,ink,true);
        text(updateCard,tr("App and interface updates in one place.","Mises à jour de l’application et de l’interface au même endroit.","تحديثات التطبيق والواجهة في مكان واحد."),14,muted,false);
        primary=button(updateCard,tr("Check for updates","Rechercher des mises à jour","البحث عن تحديثات"),true);primary.setOnClickListener(v->applyPrimary());
        if(BetaAiCredential.enabled()){
            aiEnroll=button(root,tr("Activate AI","Activer l’IA","تفعيل المساعد"),false);
            aiEnroll.setOnClickListener(v->{if(investor())work(()->{BetaAiCredential.enroll(this,"");show(tr("AI activated.","IA activée.","تم تفعيل المساعد."));});else{
                EditText code=new EditText(this);code.setSingleLine(true);code.setInputType(129);
                new AlertDialog.Builder(this).setTitle(tr("AI invitation","Invitation IA","دعوة المساعد")).setView(code).setNegativeButton(android.R.string.cancel,null).setPositiveButton(tr("Activate","Activer","تفعيل"),(x,y)->{String value=code.getText().toString().trim();work(()->{BetaAiCredential.enroll(this,value);show(tr("AI activated.","IA activée.","تم تفعيل المساعد."));});}).show();
            }});
        }
        advancedToggle=button(root,tr("Advanced options  +","Options avancées  +","خيارات متقدمة  +"),false);
        advanced=block(root);uiVersion=text(advanced,"",13,muted,false);
        uiRollback=button(advanced,tr("Restore previous interface","Restaurer l’interface précédente","استرجاع الواجهة السابقة"),false);
        uiBundled=button(advanced,tr("Restore built-in interface","Restaurer l’interface intégrée","استرجاع الواجهة المدمجة"),false);
        report=button(advanced,tr("Report a problem","Signaler un problème","الإبلاغ عن مشكلة"),false);
        advancedToggle.setOnClickListener(v->{expanded=!expanded;render();});
        enroll.setOnClickListener(v->{String code=invite.getText().toString().trim();if(code.isEmpty())return;if(investor()&&!BetaAiCredential.workshop()&&PilotInvitation.valid(code)){redeemPilot(code);return;}work(()->{
            JSONObject r=request("/v1/enroll",new JSONObject().put("code",code).put("channel",channel()),false);if(!channel().equals(r.getString("channel")))throw new SecurityException("Wrong invitation channel");
            OtaEnrollmentCredential.save(this,r.getString("token"));enrolled=true;runOnUiThread(()->invite.setText(""));
            if(investor()){try{BetaAiCredential.enroll(this,"");}catch(Exception e){show(tr("Access activated. Tap Activate AI to retry.","Accès activé. Réessayez d’activer l’IA.","تم تفعيل الوصول. أعد محاولة تفعيل المساعد."));return;}}
            show(tr("Access activated.","Accès activé.","تم تفعيل الوصول."));
        });});
        uiRollback.setOnClickListener(v->confirm(tr("Restore the previous interface?","Restaurer l’interface précédente ?","استرجاع الواجهة السابقة؟"),()->{uiStore.rollback();render();show(tr("Reopen LoToTi to apply.","Rouvrez LoToTi.","أعد فتح LoToTi."));}));
        uiBundled.setOnClickListener(v->confirm(tr("Restore the built-in interface?","Restaurer l’interface intégrée ?","استرجاع الواجهة المدمجة؟"),()->{uiStore.bundled();render();show(tr("Reopen LoToTi to apply.","Rouvrez LoToTi.","أعد فتح LoToTi."));}));
        report.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(tr("Report a problem","Signaler un problème","الإبلاغ عن مشكلة"))
            .setMessage(tr("Only build number and selected event type are sent. No vehicle, location or chat data.","Seuls le numéro de version et le type d’événement sont envoyés. Aucune donnée du véhicule, de localisation ni de conversation.","يُرسل رقم النسخة ونوع الحدث فقط، دون بيانات السيارة أو الموقع أو المحادثة."))
            .setNegativeButton(android.R.string.cancel,null).setItems(new String[]{tr("Update failed","Échec de mise à jour","فشل التحديث"),tr("App crash","Arrêt inattendu de l’application","تعطل التطبيق"),tr("Connection failed","Échec de connexion","فشل الاتصال")},(x,y)->work(()->{request("/v1/report",new JSONObject().put("version",version()).put("kind",new String[]{"update_failed","crash","connection_failed"}[y]).put("consent",true),true);show(tr("Report sent.","Signalement envoyé.","تم إرسال البلاغ."));})).show());
        render();
        String pilotCode=getIntent().getStringExtra("lototi_pilot_invite");
        getIntent().removeExtra("lototi_pilot_invite");
        if(PilotInvitation.valid(pilotCode)&&investor())redeemPilot(pilotCode);
    }
}
