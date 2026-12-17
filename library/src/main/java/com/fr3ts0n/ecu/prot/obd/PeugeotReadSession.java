package com.fr3ts0n.ecu.prot.obd;

import java.util.*;

/** Prompt-driven exclusive read transaction. No vehicle write or control service. */
public final class PeugeotReadSession {
 private enum Step { IDLE, PROTOCOL, FILTER, HEADER, FC_HEADER, FC_DATA, FC_MODE, READ, RESTORE_FC, RESTORE_HEADER, RESTORE_FILTER, FIELD_HEADERS, FIELD_HEADER, FIELD_FC_HEADER, FIELD_FC_DATA, FIELD_FC_MODE, FIELD_FILTER, FIELD_START, FIELD_SESSION, FIELD_READ, FIELD_STOP, FIELD_RESTORE_HEADERS }
 private Step step=Step.IDLE;
 private boolean enabled, identified, failure, fcModeAttempted;
 private long next, started;
 private int index, misses;
 private boolean alternateAttempted, fieldCalibration, fallbackProbe;
 private String lastRejection="";
 private boolean fieldSessionAttempted, fieldHeaders;
 private int fieldIndex;
 private int currentFieldLid;
 private Set<Integer> selectedLids=Collections.emptySet();
 private final EnhancedDemand aiDemand=new EnhancedDemand();
 private String burstLease="";
 public synchronized Map<String,String> aiSensorKeys(){
  Map<String,String> out=new LinkedHashMap<>();
  if(!enabled||!fieldCalibration||!"response_valid_layout_candidate".equals(fieldSupport.get(0xC9)))return out;
  for(var r:Peugeot208Profile.RECORDS)if(r.lid==0xC9)for(var f:r.fields)
   if(f.candidate&&f.unit.equals("bar")){
    if(f.key.equals("MEASURED_FUEL_PRESSURE"))out.put("rail_actual","C9:"+f.key);
    if(f.key.equals("FUEL_PRESSURE_REFERENCE_VALUE"))out.put("rail_requested","C9:"+f.key);
   }
  return out;
 }
 public synchronized String grantEnhanced(Collection<String> keys,long duration){
  if(busy())return null;
  String t=aiDemand.grant(keys,Set.copyOf(aiSensorKeys().values()),duration);
  if(t!=null){burstLease=t;fieldIndex=0;}return t;
 }
 public synchronized boolean enhancedActive(String t){return enabled&&fieldCalibration&&aiDemand.active(t);}
 public synchronized void releaseEnhanced(String t){aiDemand.release(t);}
 public synchronized void clearEnhanced(){aiDemand.clear();}

 private Set<String> selectedKeys=Collections.emptySet();
 public synchronized Set<String> selectedSensors(){return Set.copyOf(selectedKeys);}
 public synchronized boolean selectSensors(Collection<String> keys){
  if(!aiDemand.keys().isEmpty())return false;
  Map<String,Integer> valid=new HashMap<>();for(var r:Peugeot208Profile.RECORDS)for(var f:r.fields)if(f.candidate)valid.put(String.format(Locale.ROOT,"%02X:%s",r.lid,f.key),r.lid);
  if(!valid.keySet().containsAll(keys))return false;
  Set<Integer> lids=new HashSet<>();for(String key:keys)lids.add(valid.get(key));selectedLids=Set.copyOf(lids);selectedKeys=Set.copyOf(keys);fieldIndex=0;return true;
 }
 private int selectFieldLid(){if(!aiDemand.keys().isEmpty())return 0xC9;for(int n=0;n<FIELD_LIDS.length;n++){int lid=FIELD_LIDS[fieldIndex++%FIELD_LIDS.length];if(selectedLids.isEmpty()||selectedLids.contains(lid))return lid;}return FIELD_LIDS[0];}

 private static final int[] FIELD_LIDS={0xCB,0xC9,0xC7};
 private final Map<Integer,String> fieldSupport=new LinkedHashMap<>();
 public synchronized Map<Integer,String> fieldSupport(){return new LinkedHashMap<>(fieldSupport);}

 /** Caller must explicitly confirm the candidate; known non-Peugeot VINs veto it. */
 static boolean permitsConfirmedCandidate(String vin){return vin==null||vin.isEmpty()||vin.startsWith("VF3");}
 private Peugeot208Profile.Record record;
 private ElmCanRestore restoreFilter;
 private final List<String> lines=new ArrayList<>();
 private final Map<String,Peugeot208Profile.Reading> readings=new LinkedHashMap<>();
 private String state="disabled", identity="";
 public synchronized void reset(){aiDemand.clear();burstLease="";step=Step.IDLE;enabled=false;identified=false;failure=false;next=0;started=0;index=0;misses=0;lines.clear();readings.clear();state="disabled";identity="";fieldCalibration=false;fallbackProbe=false;lastRejection="";fieldSessionAttempted=false;fieldHeaders=false;fieldIndex=0;selectedLids=Collections.emptySet();selectedKeys=Collections.emptySet();fieldSupport.clear();}
 public synchronized void enable(boolean yes){if(!yes){aiDemand.clear();enabled=false;readings.clear();state="disabled";}else if(!enabled&&!busy()){reset();enabled=true;state="waiting";}}
 public synchronized void enable(boolean yes, boolean calibrationObserved){enable(yes);if(enabled)fieldCalibration=calibrationObserved;}
 public synchronized String lastRejection(){return lastRejection;}
 public synchronized boolean busy(){return step!=Step.IDLE;}
 public synchronized boolean expired(long now){return busy()&&now-started>12000;}
 public synchronized String state(){return state;}
 public synchronized String identity(){return identity;}
 public synchronized List<Peugeot208Profile.Reading> readings(long now){
  List<Peugeot208Profile.Reading> out=new ArrayList<>();if(!enabled)return out;
  for(Peugeot208Profile.Reading r:readings.values())if(now-r.time<=60000)out.add(r);return out;
 }
 private String issue(Step s,String command){step=s;lines.clear();return command;}
 public synchronized String begin(long now){return begin(now,0);}
 public synchronized String begin(long now,int baseline){
  if(!enabled||!ElmCanRestore.supportedBaseline(baseline)||busy()||now<next)return null;
  if(!aiDemand.active(burstLease))burstLease="";
  restoreFilter=new ElmCanRestore(baseline);
  started=now;failure=false;fcModeAttempted=false;fallbackProbe=false;fieldSessionAttempted=false;fieldHeaders=false;record=identified?Peugeot208Profile.RECORDS[index%Peugeot208Profile.RECORDS.length]:null;alternateAttempted=false;
  state=identified?"reading":"checking";
  return issue(Step.PROTOCOL,"ATDPN");
 }
 public synchronized void line(String input){if(lines.size()<40)lines.add(input.trim());else failure=true;}
 private boolean ok(){return !failure&&lines.size()==1&&"OK".equalsIgnoreCase(lines.get(0));}
 private String restore(){if(fieldSessionAttempted)return issue(Step.FIELD_STOP,"82");return fcModeAttempted?issue(Step.RESTORE_FC,"ATFCSM0"):issue(Step.RESTORE_HEADER,"ATSH7DF");}
 /** Returns next command, null after successful restoration, or ATWS for a failed restoration. */
 public synchronized String prompt(long now){
  switch(step){
   case PROTOCOL:
    if(!enabled||lines.size()!=1||!lines.get(0).matches("(?i)A?6")){enabled=false;state="unsupported_protocol";step=Step.IDLE;return null;}
    if(fieldCalibration){fieldHeaders=true;state="probing";return issue(Step.FIELD_HEADERS,"ATH1");}
    return issue(Step.FILTER,"ATCRA688");
   case FIELD_HEADERS:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.FIELD_HEADER,"ATSH6A8");
   case FIELD_HEADER:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.FIELD_FC_HEADER,"ATFCSH6A8");
   case FIELD_FC_HEADER:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.FIELD_FC_DATA,"ATFCSD300000");
   case FIELD_FC_DATA:
    if(!ok()||!enabled){failure=true;return restore();}
    fcModeAttempted=true;return issue(Step.FIELD_FC_MODE,"ATFCSM1");
   case FIELD_FC_MODE:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.FIELD_FILTER,"ATCRA688");
   case FIELD_FILTER:
    if(!ok()||!enabled){failure=true;return restore();}
    fieldSessionAttempted=true;return issue(Step.FIELD_START,"81");
   case FIELD_START:
    if(!enabled||!fieldReply(0xC1,-1)){failure=true;lastRejection=String.join(" ",lines);return restore();}
    return issue(Step.FIELD_SESSION,"10C01");
   case FIELD_SESSION:
    if(!enabled||!fieldReply(0x50,0xC0)){failure=true;lastRejection=String.join(" ",lines);return restore();}
    if(!burstLease.isEmpty()&&!aiDemand.active(burstLease))return restore();
    state="reading";currentFieldLid=selectFieldLid();return issue(Step.FIELD_READ,String.format(Locale.ROOT,"21%02X8001",currentFieldLid));
   case FIELD_READ:
    int lid=currentFieldLid;
    if(enabled&&!failure){
     byte[] raw=fieldPayload(lines);
     Peugeot208Profile.Record def=Arrays.stream(Peugeot208Profile.RECORDS).filter(r->r.lid==lid).findFirst().orElseThrow(java.util.NoSuchElementException::new);
     if(raw!=null&&raw.length==def.length+2&&(raw[0]&255)==0x61&&(raw[1]&255)==0xFF){
      fieldSupport.put(lid,"response_valid_layout_candidate");lastRejection="";misses=0;identified=true;
      readings.entrySet().removeIf(e->e.getValue().lid==lid);
      for(Peugeot208Profile.Reading r:Peugeot208Profile.decodeFieldCandidate(def,Arrays.copyOfRange(raw,2,raw.length),now))
       readings.put(r.lid+":"+r.key,r);
     }else{
      fieldSupport.put(lid,"unavailable_or_layout_mismatch");lastRejection=String.join(" ",lines);
      readings.entrySet().removeIf(e->e.getValue().lid==lid);
      if(++misses>=FIELD_LIDS.length){enabled=false;state="no_enhanced_data";}
     }
    }
    return restore();
   case FIELD_STOP:
    fieldSessionAttempted=false;
    if(!fieldReply(0xC2,-1)){failure=true;enabled=false;state="session_cleanup_unverified";readings.clear();}
    return restore();
   case FILTER:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.HEADER,"ATSH6A8");
   case HEADER:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.FC_HEADER,"ATFCSH6A8");
   case FC_HEADER:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.FC_DATA,"ATFCSD300000");
   case FC_DATA:
    if(!ok()||!enabled){failure=true;return restore();}
    fcModeAttempted=true;
    return issue(Step.FC_MODE,"ATFCSM1");
   case FC_MODE:
    if(!ok()||!enabled){failure=true;return restore();}
    return issue(Step.READ,record==null?"2180":String.format(Locale.ROOT,"21%02X",record.lid));
   case READ:
    if(!enabled||failure){return restore();}
    if(fallbackProbe){
     // One bounded, read-only query from the extracted Car Scanner profile.
     // A positive reply is evidence only: the suffixed record layout is unverified.
     String joined=String.join("",lines).replaceAll("\\s+","").toUpperCase(Locale.ROOT);
     boolean positive=joined.matches("61CB[0-9A-F]+") || (joined.matches("[0-9A-F]{3}0:61CB[0-9A-F]+(?:[0-9A-F]:[0-9A-F]+)*"));
     lastRejection=positive?"":String.join(" ",lines);
     enabled=false;state=positive?"probe_response_unverified":"probe_rejected";
     return restore();
    }
    if(record==null){
     byte[] b=Peugeot208Profile.payload(lines,0x80,17);
     // Supplier 0x0003 = Bosch; this checks family layout, not exact ECU model.
     if(b!=null&&b[5]==0&&b[6]==3){
      identified=true;identity=String.format(Locale.ROOT,"%02X%02X%02X%02X%02X",b[0]&255,b[1]&255,b[2]&255,b[3]&255,b[4]&255);misses=0;
     }else{
      lastRejection=String.join(" ",lines);
      if(fieldCalibration && lines.size()==1 && (lines.get(0).replace(" ","").equalsIgnoreCase("7F2111") || lines.get(0).equalsIgnoreCase("NO DATA"))){
       fallbackProbe=true;state="probing";return issue(Step.READ,"21CB8001");
      }
      enabled=false;state=lines.size()==1&&lines.get(0).replace(" ","").equalsIgnoreCase("7F2111")?"service_unsupported":"identity_mismatch";
     }
    }else{
     byte[] b=Peugeot208Profile.payload(lines,record.lid,record.length);
     if(b==null){
      // The independently observed 4-byte read variants are tried only after an explicit no-data response.
      if(!alternateAttempted && (record.lid==0xC7||record.lid==0xC9||record.lid==0xCB)
          && lines.size()==1 && (lines.get(0).equalsIgnoreCase("NO DATA")||lines.get(0).replace(" ","").equalsIgnoreCase("7F2131"))){
       alternateAttempted=true;return issue(Step.READ,String.format(Locale.ROOT,"21%02X8001",record.lid));
      }
      lastRejection=String.join(" ",lines);
      misses++; if(misses>=Peugeot208Profile.RECORDS.length){enabled=false;state="no_enhanced_data";}
     }
     else if(alternateAttempted){
      // Do not decode a suffixed reply using the unsuffixed public layout.
      enabled=false;state="probe_response_unverified";
     }
     else{misses=0;lastRejection="";for(Peugeot208Profile.Reading r:Peugeot208Profile.decode(record,b,now))readings.put(r.lid+":"+r.key,r);}
     index=(index+1)%Peugeot208Profile.RECORDS.length;
    }
    return restore();
   case RESTORE_FC:
    if(lines.size()!=1||!"OK".equalsIgnoreCase(lines.get(0))){reset();state="restore_failed";return "ATWS";}
    fcModeAttempted=false;
    return issue(Step.RESTORE_HEADER,"ATSH7DF");
   case RESTORE_HEADER:
    if(lines.size()!=1||!"OK".equalsIgnoreCase(lines.get(0))){reset();state="restore_failed";return "ATWS";}
    return issue(Step.RESTORE_FILTER,restoreFilter.initial());
   case RESTORE_FILTER:
    if(lines.size()!=1||!"OK".equalsIgnoreCase(lines.get(0))){String fallback=restoreFilter.fallback();if(fallback!=null)return issue(Step.RESTORE_FILTER,fallback);reset();state="restore_failed";return "ATWS";}
    if(fieldHeaders)return issue(Step.FIELD_RESTORE_HEADERS,"ATH0");
    step=Step.IDLE;next=now+2500;
    if(failure){enabled=false;state="adapter_unsupported";}
    else if(enabled)state=identified?"candidate_active":"waiting";
    return null;
   case FIELD_RESTORE_HEADERS:
    fieldHeaders=false;
    if(lines.size()!=1||!"OK".equalsIgnoreCase(lines.get(0))){reset();state="restore_failed";return "ATWS";}
    step=Step.IDLE;next=now+2500;
    if(failure){enabled=false;readings.clear();if(!state.equals("session_cleanup_unverified"))state="adapter_unsupported";}
    else if(enabled)state=identified?"candidate_active":"waiting";
    return null;
   default:return null;
  }
 }
 private boolean fieldReply(int service,int sub){
  byte[] b=fieldPayload(lines);
  return b!=null&&b.length>=1&&(b[0]&255)==service&&(sub<0||b.length>=2&&(b[1]&255)==sub);
 }
 static byte[] fieldPayload(List<String> lines){return AddressedIsoTp.assemble(0x688,lines);}

}
