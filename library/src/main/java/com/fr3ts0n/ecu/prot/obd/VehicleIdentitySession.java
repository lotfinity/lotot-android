package com.fr3ts0n.ecu.prot.obd;

import java.util.*;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Read-only Mode 09 transaction, separated from the Mode 01 poll scheduler. */
public final class VehicleIdentitySession {
    private static final String[] COMMANDS={"ATH1","0900","0902","0904","0906","090A","ATH0"};
    private int step=-1;
    private boolean attempted;
    private String state="pending";
    private final List<String> lines=new ArrayList<>();
    private final Map<String,Map<Integer,byte[]>> responses=new LinkedHashMap<>();
    public synchronized void reset(){step=-1;attempted=false;state="pending";lines.clear();responses.clear();}
    public synchronized boolean busy(){return step>=0;}
    public synchronized String state(){return state;}
    public synchronized String begin(Set<Integer> addresses){
        if(attempted)return null;
        attempted=true;
        if(addresses.isEmpty()||addresses.stream().anyMatch(a->a<0x700||a>0x7ff)){state="unsupported_transport";return null;}
        state="reading";step=0;return COMMANDS[step];
    }
    public synchronized void line(String line){if(lines.size()<128)lines.add(line);}
    public synchronized String prompt(){
        if(!busy())return null;
        if(step==0&&!lines.stream().anyMatch(s->s.trim().equalsIgnoreCase("OK"))){step=6;lines.clear();return COMMANDS[step];}
        if(step>=1&&step<=5){
            int pid=Integer.parseInt(COMMANDS[step].substring(2),16);
            for(var e:assemble(lines,pid).entrySet())responses.computeIfAbsent(e.getKey(),k->new LinkedHashMap<>()).put(pid,e.getValue());
        }
        if(step==6){
            boolean restored=lines.stream().anyMatch(s->s.trim().equalsIgnoreCase("OK"));
            step=-1;lines.clear();state=restored?(vin().isEmpty()?(modules().isEmpty()?"unavailable":"partial"):"identified"):"restore_failed";
            return restored?null:"ATWS";
        }
        lines.clear();return COMMANDS[++step];
    }
    private static final class Frame {int size,seq=1;ByteArrayOutputStream data=new ByteArrayOutputStream();Frame(int n){size=n;}}
    static Map<String,byte[]> assemble(List<String> lines,int pid){
        Map<String,Frame> pending=new HashMap<>();
        Map<String,byte[]> out=new LinkedHashMap<>();
        Set<String> conflicts=new HashSet<>();
        for(String line:lines){
            String s=line.replaceAll("\\s+","").toUpperCase(Locale.ROOT);
            if(!s.matches("[0-9A-F]{5,19}")||s.length()%2!=1)continue;
            String id=s.substring(0,3);
            byte[] b=new byte[(s.length()-3)/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(3+i*2,5+i*2),16);
            int type=(b[0]&255)>>4, offset;
            Frame f;
            if(type==0){f=new Frame(b[0]&15);offset=1;}
            else if(type==1&&b.length>=2){int n=((b[0]&15)<<8)|(b[1]&255);if(n<3||n>512)continue;f=new Frame(n);pending.put(id,f);offset=2;}
            else if(type==2){f=pending.get(id);if(f==null||(b[0]&15)!=(f.seq++&15)){pending.remove(id);continue;}offset=1;}
            else continue;
            if(type==0&&f.size>b.length-1)continue;
            f.data.write(b,offset,Math.min(b.length-offset,Math.max(0,f.size-f.data.size())));
            if(f.data.size()!=f.size)continue;
            pending.remove(id);
            byte[] p=f.data.toByteArray();
            if(p.length>=3&&(p[0]&255)==0x49&&(p[1]&255)==pid){
                if(out.containsKey(id)&&!Arrays.equals(out.get(id),p))conflicts.add(id);
                else out.put(id,p);
            }
        }
        for(String id:conflicts)out.remove(id);
        return out;
    }
    private static String ascii(byte[] bytes,int from,int to){
        return new String(bytes,from,to-from,StandardCharsets.US_ASCII).replace("\u0000","").trim();
    }
    private static String hex(byte[] b,int from,int to){StringBuilder s=new StringBuilder();for(int i=from;i<to;i++)s.append(String.format(Locale.ROOT,"%02X",b[i]&255));return s.toString();}
    public synchronized String vin(){
        Set<String> candidates=new HashSet<>();
        for(var v:responses.values()){byte[] p=v.get(2);if(p!=null&&p.length==20&&p[2]==1){String s=ascii(p,3,20);if(s.matches("[A-HJ-NPR-Z0-9]{17}"))candidates.add(s);}}
        return candidates.size()==1?candidates.iterator().next():"";
    }
    public synchronized Map<String,Map<String,String>> modules(){
        Map<String,Map<String,String>> out=new TreeMap<>();
        for(var e:responses.entrySet()){
            Map<String,String> m=new LinkedHashMap<>();byte[] p=e.getValue().get(4);
            if(p!=null&&p.length>=19){int count=p[2]&255;for(int i=0;i<count&&3+16*(i+1)<=p.length;i++)m.put("calibration_"+(i+1),ascii(p,3+16*i,3+16*(i+1)));}
            p=e.getValue().get(6);if(p!=null&&p.length>=7){int count=p[2]&255;for(int i=0;i<count&&3+4*(i+1)<=p.length;i++)m.put("cvn_"+(i+1),hex(p,3+4*i,3+4*(i+1)));}
            p=e.getValue().get(10);if(p!=null&&p.length>3)m.put("name",ascii(p,3,p.length));
            if(!m.isEmpty())out.put(e.getKey(),m);
        }return out;
    }
    /** Field-observed calibration, NOT proof of exact ECU family or vehicle identity. */
    public static boolean matchesPeugeotFieldCalibration(String vin, Map<String,Map<String,String>> modules) {
        return (vin==null||vin.isEmpty()||vin.startsWith("VF3"))
            && "9691319799".equals(modules.getOrDefault("7E8",Collections.emptyMap()).get("calibration_1"));
    }
    /** Exact calibration cross-reference; does not activate manufacturer-specific polling. */
    public static Map<String,String> matchPowertrain(String vin, Map<String,Map<String,String>> modules) {
        Map<String,String> match = new LinkedHashMap<>();
        Map<String,String> vehicle = decodeVin(vin);
        if (!"Audi".equals(vehicle.get("manufacturer")) || !"Q3".equals(vehicle.get("model"))) return match;
        Map<String,String> engine = modules.getOrDefault("7E8", Collections.emptyMap());
        String calibration = engine.getOrDefault("calibration_1", "");
        if (!"04L016BH2916BEAK".equalsIgnoreCase(calibration)) return match;
        match.put("engine", "2.0 TDI CUWA (EA288), 135 kW / 184 PS");
        match.put("engine_code", "CUWA");
        match.put("engine_family", "EA288");
        match.put("ecu_model", "Bosch EDC17C64");
        match.put("ecu_software", "04L906016BH");
        match.put("ecu_software_revision", "2916");
        match.put("candidate_profile_id", "audi_q3_8u_cuwa_edc17c64");
        match.put("profile_match_status", "calibration_matched");
        match.put("profile_match_evidence", "Live Mode 09 engine calibration + public ECU cross-reference; enhanced polling not validated");
        Map<String,String> transmission = modules.getOrDefault("7E9", Collections.emptyMap());
        if ("0BH300012K  4704".equalsIgnoreCase(transmission.getOrDefault("calibration_1", ""))) {
            match.put("transmission", "DQ500 DSG");
        }
        return match;
    }

    /** Conservative offline identification. Unknown fields deliberately stay unknown. */
    public static Map<String,String> decodeVin(String vin){
        Map<String,String> d=new LinkedHashMap<>();
        if(vin==null||!vin.matches("[A-HJ-NPR-Z0-9]{17}"))return d;
        String w=vin.substring(0,3);
        switch(w){case "WAU":case "WA1":d.put("manufacturer","Audi");break;case "VF3":d.put("manufacturer","Peugeot");break;case "VF7":d.put("manufacturer","Citroën");break;case "WVW":case "WV1":case "WV2":d.put("manufacturer","Volkswagen");break;default:break;}
        if(("WAU".equals(w)||"WA1".equals(w))&&vin.substring(6,8).equals("8U")){
            d.put("model","Q3");String years="CDEFGHJK";int index=years.indexOf(vin.charAt(9));if(index>=0)d.put("model_year",String.valueOf(2012+index));
        }
        return d;
    }
}
