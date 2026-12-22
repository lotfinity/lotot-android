package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.webkit.WebResourceResponse;
import org.json.JSONObject;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.security.MessageDigest;
import java.net.HttpURLConnection;

final class UiOtaStore {
    static final String PREFIX="file:///android_asset/lotot/";
    private final Context context;
    private final File root;
    private final SharedPreferences prefs;
    UiOtaStore(Context c) {
        context=c.getApplicationContext();
        root=new File(context.getNoBackupFilesDir(),"ui-ota");
        prefs=context.getSharedPreferences("ui_ota_state",0);
    }
    String url(int rev){return Uri.fromFile(new File(dir(rev),"index.html")).toString();}
    boolean pending(){return prefs.getBoolean("pending",false);}
    int highest(){return prefs.getInt("highest",0);}
    int active(){return prefs.getInt("active",0);}
    int previous(){return prefs.getInt("previous",0);}
    private File dir(int rev){return new File(root,"r"+rev);}
    static String safeName(String name)throws IOException {
        if(name==null||name.length()>240||!name.matches("[A-Za-z0-9_./-]+"))throw new IOException("Unsafe path");
        for(String part:name.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("Unsafe path");
        if(!name.matches("(?i).+\\.(html|js|css|png|jpg|jpeg|webp|svg|json|txt|woff2)"))throw new IOException("Unsupported asset");
        return name;
    }
    static void compatible(JSONObject r)throws Exception {
        if(r.getInt("revision")<=0||r.getInt("native_min")>BuildConfig.VERSION_CODE||r.getInt("native_max")<BuildConfig.VERSION_CODE||r.getLong("size")<=0||r.getLong("size")>50_000_000||!r.getString("digest").matches("[a-f0-9]{64}"))throw new SecurityException("Incompatible UI bundle");
    }
    static String hash(File f)throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}
        StringBuilder out=new StringBuilder();for(byte b:md.digest())out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();
    }
    private static void delete(File f){if(f.isDirectory()){File[] a=f.listFiles();if(a!=null)for(File x:a)delete(x);}f.delete();}
    synchronized void install(JSONObject release,JSONObject envelope,HttpURLConnection c)throws Exception {
        compatible(release);
        int rev=release.getInt("revision");
        if(rev<=prefs.getInt("highest",0))throw new SecurityException("Non-newer UI revision");
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Storage unavailable");
        File stage=new File(root,"stage"),zip=new File(root,"download.zip");
        delete(stage);delete(zip);
        if(!stage.mkdir())throw new IOException("Stage unavailable");
        try {
            if(c.getResponseCode()!=200)throw new IOException("Download rejected");
            long total=0;
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(zip)){
                byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){total+=n;if(total>release.getLong("size"))throw new IOException("Oversized bundle");out.write(b,0,n);}
            }
            if(total!=release.getLong("size")||!hash(zip).equals(release.getString("digest")))throw new SecurityException("UI digest mismatch");
            Set<String> seen=new HashSet<>();long unpacked=0;
            try(ZipInputStream in=new ZipInputStream(new FileInputStream(zip))){
                ZipEntry e;byte[] b=new byte[65536];
                while((e=in.getNextEntry())!=null){
                    if(e.isDirectory())throw new IOException("Unexpected directory");
                    String name=safeName(e.getName());
                    if(!seen.add(name)||seen.size()>500)throw new IOException("Duplicate or excessive assets");
                    File f=new File(stage,name);
                    if(!f.getCanonicalPath().startsWith(stage.getCanonicalPath()+File.separator))throw new IOException("Path escape");
                    File parent=f.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Directory");
                    try(OutputStream out=new FileOutputStream(f)){int n;while((n=in.read(b))!=-1){unpacked+=n;if(unpacked>50_000_000)throw new IOException("Expansion limit");out.write(b,0,n);}}
                }
            }
            if(!seen.contains("index.html")||!seen.contains("lotot.js"))throw new IOException("Missing UI entry");
            // Keep the authenticated archive alongside extracted assets for provenance.
            if(!zip.renameTo(new File(stage,"verified.zip")))throw new IOException("Archive move");
            try(FileOutputStream o=new FileOutputStream(new File(stage,"release.json"))){o.write(envelope.toString().getBytes("UTF-8"));}
            File target=dir(rev);if(target.exists()||!stage.renameTo(target))throw new IOException("Activation staging failed");
            if(!prefs.edit().putInt("previous",active()).putInt("active",rev).putInt("highest",rev).putBoolean("pending",true).putBoolean("attempted",false).commit())throw new IOException("Activation state failed");
        }finally{c.disconnect();delete(zip);delete(stage);}
    }
    private boolean valid(int rev){
        if(rev==0)return true;
        try {
            File d=dir(rev);
            JSONObject r;
            try(InputStream in=new FileInputStream(new File(d,"release.json"))){JSONObject m=OtaActivity.verifyEnvelope(new JSONObject(new String(OtaActivity.read(in,32768),"UTF-8")));if(!"ui".equals(m.getString("kind"))||!BetaAiCredential.otaChannel().equals(m.getString("channel")))return false;r=m.getJSONObject("release");}
            compatible(r);
            if(r.getInt("revision")!=rev||!hash(new File(d,"verified.zip")).equals(r.getString("digest")))return false;
            // Validate the actual extracted files against the verified archive, not only the archive.
            try(ZipInputStream in=new ZipInputStream(new FileInputStream(new File(d,"verified.zip")))){
                ZipEntry e;byte[] b=new byte[65536],other=new byte[65536];int count=0;
                while((e=in.getNextEntry())!=null){
                    if(++count>500)return false;
                    File f=new File(d,safeName(e.getName()));
                    try(InputStream local=new FileInputStream(f)){int n;while((n=in.read(b))!=-1){int off=0;while(off<n){int k=local.read(other,off,n-off);if(k<0)return false;off+=k;}for(int i=0;i<n;i++)if(b[i]!=other[i])return false;}if(local.read()!=-1)return false;}
                }
            }
            return new File(d,"index.html").isFile()&&new File(d,"lotot.js").isFile();
        }catch(Exception e){return false;}
    }
    synchronized int begin(){
        int rev=active();
        if(rev!=0&&(!valid(rev)||(prefs.getBoolean("pending",false)&&prefs.getBoolean("attempted",false)))){rollback();rev=active();}
        if(rev!=0&&prefs.getBoolean("pending",false))prefs.edit().putBoolean("attempted",true).commit();
        return rev;
    }
    synchronized void ready(int rev){if(rev!=0&&rev==active())prefs.edit().putBoolean("pending",false).putBoolean("attempted",false).commit();}
    synchronized void rollback(){int p=previous();if(p==active()||!valid(p))p=0;prefs.edit().putInt("active",p).putInt("previous",0).putBoolean("pending",false).putBoolean("attempted",false).commit();}
    synchronized void bundled(){prefs.edit().putInt("active",0).putInt("previous",0).putBoolean("pending",false).putBoolean("attempted",false).commit();}
    WebResourceResponse resource(int rev,Uri uri){
        if(rev==0)return null;
        String base=Uri.fromFile(dir(rev)).toString()+"/";
        if(!uri.toString().startsWith(base))return null;
        try{
            String name=safeName(uri.getPath().substring(dir(rev).getAbsolutePath().length()+1));
            // Do not serve any file absent from the signed archive.
            File d=dir(rev);
            try(ZipFile z=new ZipFile(new File(d,"verified.zip"))){if(z.getEntry(name)==null)throw new IOException("Asset not signed");}
            File f=new File(d,name);
            String ext=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
            String mime=ext.equals("js")?"application/javascript":ext.equals("html")?"text/html":ext.equals("css")?"text/css":ext.equals("svg")?"image/svg+xml":ext.equals("json")?"application/json":ext.equals("woff2")?"font/woff2":ext.equals("txt")?"text/plain":ext.equals("jpg")||ext.equals("jpeg")?"image/jpeg":"image/"+ext;
            Map<String,String> headers=new HashMap<>();
            headers.put("Cache-Control","no-store");
            if(ext.equals("html"))headers.put("Content-Security-Policy","default-src 'none'; script-src 'self' file:; style-src 'self' file: 'unsafe-inline'; img-src 'self' file: data: https:; connect-src https:; font-src 'self' file: data:; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'");
            return new WebResourceResponse(mime,"UTF-8",200,"OK",headers,new FileInputStream(f));
        }catch(Exception e){return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
    }
}
