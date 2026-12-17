package com.fr3ts0n.ecu.gui.androbd;
import android.content.Context;
import org.json.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Read-only, signed reference text. No ECU operations or automatic diagnoses. */
final class KnowledgeOta {
    private static final Set<String> FIELDS=Set.of("code","code_format","manufacturer","vehicle","module","ecu_part","dataset","software","description","source_url","source_type","source_detail","confidence","checks","limitation");
    private static final AtomicBoolean busy=new AtomicBoolean();
    private static volatile String pack="", state="bundled";
    private static String text(JSONObject o,String k,int max,boolean empty)throws Exception{
        Object v=o.get(k);
        if(!(v instanceof String))throw new SecurityException("Knowledge field");
        String s=(String)v;
        if(s.length()>max||(!empty&&s.trim().isEmpty())||s.matches("(?s).*[\\x00-\\x1f<>].*"))throw new SecurityException("Knowledge text");
        return s;
    }
    static void validate(JSONObject data)throws Exception{
        if(data.length()!=1||!data.has("entries"))throw new SecurityException("Knowledge schema");
        JSONArray rows=data.getJSONArray("entries");
        if(rows.length()<1||rows.length()>128)throw new SecurityException("Knowledge count");
        Set<String> seen=new HashSet<>();
        for(int i=0;i<rows.length();i++){
            JSONObject e=rows.getJSONObject(i);
            if(e.length()!=FIELDS.size())throw new SecurityException("Knowledge fields");
            for(String k:FIELDS)if(!"checks".equals(k))text(e,k,600,Set.of("vehicle","module","ecu_part","dataset","software").contains(k));
            JSONArray checks=e.getJSONArray("checks");
            if(checks.length()<1||checks.length()>4)throw new SecurityException("Checks");
            for(int j=0;j<checks.length();j++)text(new JSONObject().put("v",checks.get(j)),"v",300,false);
            String fmt=e.getString("code_format"),type=e.getString("source_type");
            if("sae".equals(fmt)){
                boolean generic="GENERIC".equals(e.getString("manufacturer"))&&"generic_definition".equals(e.getString("confidence"))&&"bundled_generic_database".equals(type);
                boolean manufacturer="AUDI".equals(e.getString("manufacturer"))&&"manufacturer_candidate".equals(e.getString("confidence"))&&"bundled_manufacturer_database".equals(type);
                if(!e.getString("code").matches("[PBCU][0-9A-F]{4}")||(!generic&&!manufacturer)||!"https://github.com/Wal33D/dtc-database".equals(e.getString("source_url")))throw new SecurityException("SAE reference");
                for(String k:new String[]{"vehicle","module","ecu_part","dataset","software"})if(!e.getString(k).isEmpty())throw new SecurityException("Generic applicability");
            }else if("uds_hex".equals(fmt)){
                if(!e.getString("code").matches("[0-9A-F]{6}")||!"AUDI".equals(e.getString("manufacturer"))||!"Q3 8U".equals(e.getString("vehicle"))||!"ABS".equals(e.getString("module"))||!e.getString("ecu_part").matches("5N0614109[A-Z]{2}")||!e.getString("dataset").matches("[A-Za-z0-9_]{1,64}")||!e.getString("software").matches("[0-9A-Z]{1,24}")||!"reference_candidate".equals(e.getString("confidence"))||!"third_party_reference".equals(type)||!"https://vagcode.info/en/brands/audi/q3/8UB/log-218.html".equals(e.getString("source_url")))throw new SecurityException("Reference applicability");
            }else throw new SecurityException("Namespace");
            String key=e.getString("code")+":"+fmt+":"+e.getString("manufacturer")+":"+e.getString("vehicle")+":"+e.getString("module")+":"+e.getString("ecu_part")+":"+e.getString("dataset")+":"+e.getString("software");
            if(!seen.add(key))throw new SecurityException("Duplicate reference");
        }
    }
    private static void accept(String raw)throws Exception{
        if(raw.isEmpty())return;
        JSONObject p=new JSONObject(raw);
        if(p.optBoolean("withdrawn")){pack="";state="bundled";return;}
        validate(p.getJSONObject("knowledge"));pack=raw;state="active";
    }
    static void refresh(Context context){
        if(!busy.compareAndSet(false,true))return;
        Context c=context.getApplicationContext();
        new Thread(()->{
            try{ContentOtaStore store=new ContentOtaStore(c,"diagnostic-knowledge");
                accept(store.cached());accept(store.refresh());
            }catch(Exception|LinkageError e){state=pack.isEmpty()?"unavailable":"offline_cached";}
            finally{busy.set(false);}
        },"LoToTi-knowledge").start();
    }
    static String status(){
        try{return new JSONObject().put("state",state).put("revision",pack.isEmpty()?"":new JSONObject(pack).getString("revision")).put("busy",busy.get()).toString();}catch(Exception e){return "{}";}
    }
    private static String norm(String s){return s==null?"":s.trim().toUpperCase(Locale.ROOT);}
    static String lookup(String code,String format,String manufacturer,String vehicle,String module,String part,String software,String dataset){
        try{
            code=norm(code);manufacturer=norm(manufacturer);vehicle=norm(vehicle);module=norm(module);part=norm(part).replace(" ","");software=norm(software);dataset=norm(dataset);
            if(Set.of("03","ABS/ESP","ABS/ESC","ESP","ABS (03)").contains(module))module="ABS";
            if("Q3".equals(vehicle)||"AUDI Q3".equals(vehicle))vehicle="Q3 8U";
            JSONArray results=new JSONArray();
            String raw=pack;
            if(!raw.isEmpty()&&(("sae".equals(format)&&code.matches("[PBCU][0-9A-F]{4}"))||("uds_hex".equals(format)&&code.matches("[0-9A-F]{6}")))){
                JSONObject p=new JSONObject(raw);
                JSONArray rows=p.getJSONObject("knowledge").getJSONArray("entries");
                for(int i=0;i<rows.length();i++){
                    JSONObject e=rows.getJSONObject(i);
                    if(!code.equals(e.getString("code"))||!format.equals(e.getString("code_format")))continue;
                    String match="generic_definition";
                    if("sae".equals(format)&&!"GENERIC".equals(e.getString("manufacturer"))){
                        if(!manufacturer.equals(e.getString("manufacturer")))continue;
                        match="manufacturer_candidate";
                    }
                    if("uds_hex".equals(format)){
                        if(!manufacturer.equals(e.getString("manufacturer"))||!vehicle.equals(e.getString("vehicle"))||!module.equals(e.getString("module"))||!part.matches("5N0614109[A-Z]{2}"))continue;
                        boolean exact=part.equals(e.getString("ecu_part"))&&software.equals(e.getString("software"))&&dataset.equals(norm(e.getString("dataset")));
                        match=exact?"reference_variant":"related_variant_candidate";
                    }
                    results.put(new JSONObject(e.toString()).put("match",match).put("requires_corroboration",true));
                }
                return new JSONObject().put("revision",p.getString("revision")).put("definitions",results).put("limitation","Reference knowledge only; not a scan or confirmed component failure.").toString();
            }
            return new JSONObject().put("definitions",results).toString();
        }catch(Exception e){return "{\"definitions\":[]}";}
    }
}
