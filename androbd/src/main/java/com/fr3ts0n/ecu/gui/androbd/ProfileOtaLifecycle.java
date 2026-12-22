package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import org.json.JSONObject;
import org.json.JSONArray;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import com.fr3ts0n.ecu.prot.obd.DiagnosticProfile;

/** Signed packs stage independently; process restart, never a live ECU transaction, activates them. */
final class ProfileOtaLifecycle {
    private static final AtomicBoolean busy=new AtomicBoolean();
    private static volatile String staged="", status="bundled";
    static Map<String,List<List<String>>> parse(JSONObject data)throws Exception{
        if(data.length()<1||data.length()>2)throw new SecurityException("Profile count");
        Map<String,List<List<String>>> result=new HashMap<>();
        Iterator<String> names=data.keys();
        int count=0;
        while(names.hasNext()){
            String name=names.next(),file,calibration;
            switch(name){
                case "audi":file="audi-cuwa.profile.tsv";calibration="04L016BH2916BEAK";break;
                case "peugeot":file="peugeot-edc17c10.profile.tsv";calibration="9691319799";break;
                default:throw new SecurityException("Unknown profile");
            }
            JSONObject p=data.getJSONObject(name);
            if(p.length()!=2||!calibration.equals(p.getString("calibration")))throw new SecurityException("Calibration");
            JSONArray rows=p.getJSONArray("rows");
            if(rows.length()<1||(count+=rows.length())>256)throw new SecurityException("Row count");
            List<List<String>> list=new ArrayList<>();
            for(int i=0;i<rows.length();i++){
                JSONArray row=rows.getJSONArray(i);
                if(row.length()!=12)throw new SecurityException("Row shape");
                List<String> fields=new ArrayList<>();
                for(int j=0;j<12;j++){
                    Object v=row.get(j);
                    if(!(v instanceof String)||((String)v).length()>2000)throw new SecurityException("Field type");
                    fields.add((String)v);
                }
                list.add(fields);
            }
            result.put(file,list);
        }
        return result;
    }
    static void initialize(Context c){
        try{
            String raw=new ContentOtaStore(c,"diagnostic-profiles").cached();
            if(!raw.isEmpty()){
                JSONObject p=new JSONObject(raw);
                DiagnosticProfile.installSignedOverlay(p.getString("revision"),parse(p.getJSONObject("profiles")));
                staged=p.getString("revision");status="active";
            }
        }catch(Exception|LinkageError e){status="cache_rejected";android.util.Log.w("LoToTi","Profile cache activation rejected",e);}
        refresh(c);
    }
    static void refresh(Context context){
        if(!busy.compareAndSet(false,true))return;
        Context c=context.getApplicationContext();
        new Thread(()->{
            try{
                String raw=new ContentOtaStore(c,"diagnostic-profiles").refresh();
                if(raw.isEmpty())return;
                JSONObject p=new JSONObject(raw);
                if(p.optBoolean("withdrawn")){
                    staged="";
                    status=DiagnosticProfile.signedRevision().isEmpty()?"bundled":"withdrawn_restart_required";
                }else{
                    staged=p.getString("revision");
                    status=staged.equals(DiagnosticProfile.signedRevision())?"active":"staged_restart_required";
                }
            }catch(Exception e){status="refresh_failed_keep_active";}
            finally{busy.set(false);}
        },"LoToTi-profile-ota").start();
    }
    static String state(){
        try{return new JSONObject().put("active",DiagnosticProfile.signedRevision()).put("staged",staged).put("status",status).put("busy",busy.get()).toString();}
        catch(Exception e){return "{}";}
    }
}
