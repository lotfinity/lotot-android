package com.fr3ts0n.ecu.prot.obd;

import java.util.*;

/** Read-only, calibration-gated, one transaction at a time; always restores ELM settings. */
public final class AudiReadSession {
 public record Definition(int address,int did,String key,String label,String unit,int bytes,boolean signed,double scale,double offset,boolean little,int startByte,int fieldBytes) {
  public Definition(int address,int did,String key,String label,String unit,int bytes,boolean signed,double scale,double offset,boolean little){
   this(address,did,key,label,unit,bytes,signed,scale,offset,little,0,bytes);
  }
  public Definition {
   if(bytes<1||bytes>6||startByte<0||fieldBytes<1||fieldBytes>bytes||startByte>bytes-fieldBytes)throw new IllegalArgumentException("Invalid field bounds");
  }
 }
 public record Reading(Definition definition,double value,long time) {}
 // Candidate definitions from public OBDb Audi-Q3, commit 9627b40. Unknown units deliberately omitted.
 static final Definition[] DEFS=loadDefinitions();
 private static Definition[] loadDefinitions(){
  if(DiagnosticProfile.hasLocal("audi-cuwa.profile.tsv"))try{
   Definition[] rows=loadDefinitions(true);DiagnosticProfile.markLocal("audi-cuwa.profile.tsv");return rows;
  }catch(RuntimeException invalid){java.util.logging.Logger.getLogger("AudiReadSession").warning("Rejected local profile; using bundled definitions");}
  return loadDefinitions(false);
 }
 private static Definition[] loadDefinitions(boolean external){
  List<Definition> out=new ArrayList<>();Set<String> keys=new HashSet<>(),requests=new HashSet<>();
  for(String[] a:DiagnosticProfile.read("audi-cuwa.profile.tsv",10,external)){
   int address=DiagnosticProfile.hex(a[0]),did=DiagnosticProfile.hex(a[1]),bytes=DiagnosticProfile.integer(a[5]);
   if((address!=0x7E0&&address!=0x7E1&&!UdsModuleRegistry.modules().containsKey(address))||did<0||did>0xffff||bytes<1||bytes>6||DiagnosticProfile.blank(a[2])||!keys.add(a[2])||!requests.add(address+":"+did)||a[2].startsWith("module_identity_")||(UdsModuleRegistry.modules().containsKey(address)&&did==UdsModuleRegistry.modules().get(address).identityDid()))throw new IllegalArgumentException("Invalid UDS profile");
   out.add(new Definition(address,did,a[2],a[3],a[4],bytes,DiagnosticProfile.bool(a[6]),DiagnosticProfile.number(a[7]),DiagnosticProfile.number(a[8]),DiagnosticProfile.bool(a[9]),a.length==12?DiagnosticProfile.integer(a[10]):0,a.length==12?DiagnosticProfile.integer(a[11]):bytes));
  }
  return out.toArray(new Definition[0]);
 }
 private enum Step {IDLE,PROTOCOL,HEADERS,FILTER,HEADER,FC_HEADER,FC_DATA,FC_MODE,IDENTITY,READ,RESTORE_FC,RESTORE_HEADER,RESTORE_FILTER,RESTORE_HEADERS}
 private final Definition[] definitions;
 private final Map<Integer,UdsModuleRegistry.Module> modules;
 private final Map<Integer,String> observedIdentity=new HashMap<>();
 private final Set<Integer> matchedModules=new HashSet<>(), attemptedModules=new HashSet<>();
 private boolean flowTouched;
 public AudiReadSession(){this(DEFS,UdsModuleRegistry.modules());}
 AudiReadSession(Definition[] base,Map<Integer,UdsModuleRegistry.Module> registry){
  modules=Map.copyOf(registry);List<Definition> all=new ArrayList<>(Arrays.asList(base));
  for(var m:registry.values())all.add(new Definition(m.request(),m.identityDid(),m.probeKey(),"Read module part identity","",1,false,1,0,false));
  definitions=all.toArray(new Definition[0]);
 }
 private boolean probe(Definition d){return d.key().startsWith("module_identity_");}
 private int responder(Definition d){var m=modules.get(d.address());return m==null?d.address()+8:m.response();}
 private String filter(Definition d){return String.format(Locale.ROOT,"ATCRA%03X",responder(d));}
 public synchronized Map<String,String> moduleIdentities(){Map<String,String> out=new LinkedHashMap<>();observedIdentity.forEach((a,v)->out.put(String.format(Locale.ROOT,"%03X",a),v));return out;}
 private Step step=Step.IDLE;
 private int index, backgroundIndex, defaultBursts, batch, burstLimit;
 private boolean backgroundBurst;
 private Set<String> selected=Collections.emptySet();
 private final EnhancedDemand aiDemand=new EnhancedDemand();
 private String burstLease="";
 // First release: engine-only rail pair, exact existing definitions and units.
 public synchronized Map<String,String> aiSensorKeys(){
  Map<String,String> out=new LinkedHashMap<>();
  for(Definition d:definitions)if(!AudiReviewPolicy.held(d)&&d.address()==0x7E0&&d.unit().equals("hPa")&&
    (d.did()==0x1169||d.did()==0x116A)&&support.getOrDefault(d.key(),"").equals("response_valid"))
   out.put(d.did()==0x1169?"rail_actual":"rail_requested",d.key());
  return out;
 }
 public synchronized String grantEnhanced(Collection<String> keys,long duration){
  if(paused||busy()||!enabled)return null;
  String t=aiDemand.grant(keys,Set.copyOf(aiSensorKeys().values()),duration);
  if(t!=null){burstLease=t;index=0;}return t;
 }
 public synchronized boolean enhancedActive(String t){return enabled&&!paused&&aiDemand.active(t);}
 public synchronized void releaseEnhanced(String t){aiDemand.release(t);}
 public synchronized void clearEnhanced(){aiDemand.clear();}

 public synchronized Set<String> selectedSensors(){return Set.copyOf(selected);}
 public synchronized boolean selectSensors(Collection<String> keys){if(busy()||!aiDemand.keys().isEmpty())return false;Set<String> valid=new HashSet<>();for(Definition d:definitions)if(!AudiReviewPolicy.held(d)&&(probe(d)||!modules.containsKey(d.address())||modules.get(d.address()).identityConfigured()))valid.add(d.key());if(!valid.containsAll(keys))return false;selected=Set.copyOf(keys);index=0;backgroundIndex=0;defaultBursts=0;
  attemptedModules.clear();matchedModules.clear();observedIdentity.clear();
  support.keySet().removeIf(k->k.startsWith("module_identity_"));
  misses.clear();
  readings.entrySet().removeIf(e->modules.containsKey(e.getValue().definition().address()));
  return true;} private long started,next;
 private boolean enabled,failed,transmission,paused;
 private Definition current;
 private ElmCanRestore restoreFilter;
 private final List<String> lines=new ArrayList<>();
 private final Map<String,Reading> readings=new LinkedHashMap<>();
 private final Map<String,String> support=new LinkedHashMap<>();
 private final Map<String,Integer> misses=new HashMap<>();
 private String state="disabled";
 public synchronized void reset(){aiDemand.clear();burstLease="";step=Step.IDLE;enabled=false;transmission=false;failed=false;paused=false;index=0;backgroundIndex=0;defaultBursts=0;backgroundBurst=false;batch=0;selected=Collections.emptySet();started=next=0;readings.clear();support.clear();misses.clear();lines.clear();observedIdentity.clear();matchedModules.clear();attemptedModules.clear();flowTouched=false;state="disabled";}
 public synchronized boolean busy(){return step!=Step.IDLE;}
 public synchronized boolean expired(long now){return busy()&&now-started>12000;}
 public synchronized String state(){return state;}
 public synchronized Map<String,String> support(){return new LinkedHashMap<>(support);}
 public synchronized List<Reading> readings(long now){List<Reading> out=new ArrayList<>();if(enabled)for(Reading r:readings.values())if(!AudiReviewPolicy.held(r.definition())&&now-r.time()<=60000)out.add(r);return out;}
 public synchronized void disable(){aiDemand.clear();enabled=false;readings.clear();}
 public synchronized void setPaused(boolean yes){paused=yes;if(yes){disable();state="paused";}else if(!busy()){state="disabled";next=0;misses.clear();support.clear();}}
 public synchronized boolean paused(){return paused;}
 public static int candidateCount(){return (int)Arrays.stream(DEFS).filter(d->!AudiReviewPolicy.held(d)).count();}
 public synchronized Map<String,String> catalogSupport(boolean tcm){
  Map<String,String> all=new LinkedHashMap<>();
  for(Definition d:definitions){
   var m=modules.get(d.address());
   String status=support.getOrDefault(d.key(),"untested");
   if(AudiReviewPolicy.held(d))status="review_held";
   else if(d.address()==0x7E1&&!tcm)status="module_not_matched";
   else if(m!=null&&!probe(d)&&!matchedModules.contains(d.address()))status="module_not_matched";
   all.put(d.key(),status);
  }
  return all;
 }
 private String issue(Step s,String cmd){step=s;lines.clear();return cmd;}
 private boolean ok(){return lines.size()==1&&"OK".equalsIgnoreCase(lines.get(0));}
 public synchronized String begin(long now,boolean match,boolean tcm){return begin(now,match,tcm,0);}
 public synchronized String begin(long now,boolean match,boolean tcm,int baseline){
  if(paused||!match||!ElmCanRestore.supportedBaseline(baseline)||busy()||now<next||state.equals("adapter_unsupported")||state.equals("unsupported_protocol"))return null;
  enabled=true;transmission=tcm;failed=false;flowTouched=false;batch=0;burstLimit=readings.size()>=8?8:4;restoreFilter=new ElmCanRestore(baseline);
  if(!aiDemand.active(burstLease))burstLease="";
  backgroundBurst=selected.isEmpty()&&aiDemand.keys().isEmpty()&&++defaultBursts%3==0;
  current=select();if(current==null){state="no_enhanced_data";return null;}
  started=now;state="probing";return issue(Step.PROTOCOL,"ATDPN");
 }
 private static final Set<Integer> FAST_ENGINE=Set.of(0x114E,0x114F,0x1153,0x11B2,0x10F9,0x1057,0x10FF,0x1105,0x1100,0x1104,0x1169,0x116A,0x11BE,0x10C2,0x14CF,0x10FB,0x14F7,0x105E,0x1024,0x103C,0x133B,0x162D,0x111A);
 private static final Set<Integer> FAST_TCM=Set.of(0x102B,0x102C,0x38EB,0x38EA,0x380C,0x380D,0x380E,0x380F);
 // All original definitions retain their cadence. Expanded catalog is sampled in
 // every third bounded burst, with an independent cursor; explicit selections
 // and AI leases continue to bypass default priority. No burst grows in size.
 private static boolean defaultPoll(Definition d){return !d.key().startsWith("obdb_")||(d.address()==0x7E0?FAST_ENGINE:FAST_TCM).contains(d.did());}
 private boolean available(Definition d){
  if(AudiReviewPolicy.held(d))return false;
  var m=modules.get(d.address());
  if(d.address()==0x7E1&&!transmission)return false;
  if(m!=null){
   if(probe(d)&&attemptedModules.contains(d.address()))return false;
   if(!probe(d)&&(!m.identityConfigured()||(attemptedModules.contains(d.address())&&!matchedModules.contains(d.address()))))return false;
  }
  return misses.getOrDefault(d.key(),0)<2;
 }
 private Definition selectDefault(boolean background){
  for(int n=0;n<definitions.length;n++){
   Definition d=definitions[Math.floorMod(background?backgroundIndex++:index++,definitions.length)];
   if(modules.containsKey(d.address())||defaultPoll(d)==background||!available(d))continue;
   return d;
  }
  return null;
 }
 private Definition select(){
  Set<String> priority=aiDemand.keys();
  if(priority.isEmpty()&&selected.isEmpty()){
   Definition d=selectDefault(backgroundBurst);
   return d==null?selectDefault(!backgroundBurst):d;
  }
  Set<String> wanted=priority.isEmpty()?selected:priority;
  for(int n=0;n<definitions.length;n++){
   Definition d=definitions[Math.floorMod(index++,definitions.length)];
   if(wanted.contains(d.key())&&available(d))return d;
  }
  return null;
 }
 public synchronized void line(String line){if(lines.size()<40)lines.add(line.trim());else failed=true;}
 private String restore(){return flowTouched?issue(Step.RESTORE_FC,"ATFCSM0"):issue(Step.RESTORE_HEADER,"ATSH7DF");}
 private String restoreFail(){reset();state="adapter_unsupported";return "ATWS";}
 private String request(){if(AudiReviewPolicy.held(current))return restore();if(!burstLease.isEmpty()&&!aiDemand.active(burstLease))return restore();return issue(Step.READ,String.format(Locale.ROOT,"22%04X",current.did()));}
 private String moduleReady(){
  var m=modules.get(current.address());
  if(m!=null&&(probe(current)||!matchedModules.contains(m.request())))return issue(Step.IDENTITY,String.format(Locale.ROOT,"22%04X",m.identityDid()));
  return request();
 }
 public synchronized String prompt(long now){
  switch(step){
   case PROTOCOL:if(!enabled||lines.size()!=1||!lines.get(0).matches("(?i)A?6")){step=Step.IDLE;state="unsupported_protocol";enabled=false;return null;}return issue(Step.HEADERS,"ATH1");
   case HEADERS:if(!ok()||!enabled){failed=true;return restore();}return issue(Step.FILTER,filter(current));
   case FILTER:if(!ok()||!enabled){failed=true;return restore();}return issue(Step.HEADER,String.format(Locale.ROOT,"ATSH%03X",current.address()));
   case HEADER:
    if(!ok()||!enabled){failed=true;return restore();}
    if(modules.containsKey(current.address())&&modules.get(current.address()).manualFlow()){
     flowTouched=true;return issue(Step.FC_HEADER,String.format(Locale.ROOT,"ATFCSH%03X",current.address()));
    }
    return moduleReady();
   case FC_HEADER:if(!ok()||!enabled){failed=true;return restore();}return issue(Step.FC_DATA,"ATFCSD300000");
   case FC_DATA:if(!ok()||!enabled){failed=true;return restore();}return issue(Step.FC_MODE,"ATFCSM1");
   case FC_MODE:if(!ok()||!enabled){failed=true;return restore();}return moduleReady();
   case IDENTITY:
    var m=modules.get(current.address());
    if(!enabled||failed||m==null)return restore();
    String identity=UdsModuleRegistry.identityPayload(m,lines);attemptedModules.add(m.request());
    if(identity!=null)observedIdentity.put(m.request(),identity);
    boolean matched=identity!=null&&m.identityConfigured()&&m.expectedHex().equals(identity);
    if(matched)matchedModules.add(m.request());
    support.put(m.probeKey(),identity==null?"identity_unavailable":matched?"identity_matched":m.identityConfigured()?"identity_mismatch":"identity_observed");
    if(matched&&!probe(current))return request();
    return restore();
   case READ:
    if(enabled&&!failed){
     Double v=decode(current,lines,responder(current));
     if(v==null){int n=misses.merge(current.key(),1,Integer::sum);support.put(current.key(),n>=2?"unsupported_or_unavailable":"retry");readings.remove(current.key());}
     else{misses.remove(current.key());support.put(current.key(),"response_valid");readings.put(current.key(),new Reading(current,v,now));}
     if(++batch<burstLimit&&(burstLease.isEmpty()||aiDemand.active(burstLease))&&now-started<(burstLimit==8?3500:8500)){
      int previous=current.address();Definition d=select();
      if(d!=null){
       if(d.address()!=previous&&(modules.containsKey(previous)||modules.containsKey(d.address()))){index--;return restore();}
       current=d;if(d.address()!=previous)return issue(Step.FILTER,filter(d));return moduleReady();
      }
     }
    }
    return restore();
   case RESTORE_FC:if(!ok())return restoreFail();flowTouched=false;return issue(Step.RESTORE_HEADER,"ATSH7DF");
   case RESTORE_HEADER:if(!ok())return restoreFail();return issue(Step.RESTORE_FILTER,restoreFilter.initial());
   case RESTORE_FILTER:if(!ok()){String fallback=restoreFilter.fallback();if(fallback!=null)return issue(Step.RESTORE_FILTER,fallback);return restoreFail();}return issue(Step.RESTORE_HEADERS,"ATH0");
   case RESTORE_HEADERS:if(!ok())return restoreFail();step=Step.IDLE;next=now+2500;state=failed?"adapter_unsupported":paused?"paused":enabled?"candidate_active":"disabled";if(failed)enabled=false;return null;
   default:return null;
  }
 }
 static Double decode(Definition d,List<String> lines){
  return decode(d,lines,UdsModuleRegistry.responder(d.address()));
 }
 static Double decode(Definition d,List<String> lines,int response){
  byte[] p=AddressedIsoTp.assemble(response,lines);
  if(p==null||p.length!=d.bytes()+3||(p[0]&255)!=0x62||(p[1]&255)!=(d.did()>>8)||(p[2]&255)!=(d.did()&255)||d.bytes()<1||d.bytes()>6)return null;
  byte[] payload=Arrays.copyOfRange(p,3,p.length);
  int bits=d.fieldBytes()*8;
  long raw=DiagnosticProfile.bits(payload,d.startByte()*8,bits,d.little());
  if(!d.signed()&&raw==((1L<<bits)-1))return null;
  double value=DiagnosticProfile.scaled(raw,bits,d.signed(),d.scale(),d.offset());
  if(!Double.isFinite(value))return null;
  if(d.unit().equals("°C")&&(value< -60||value>(d.address()==0x7E1?250:1200)))return null;
  return value;
 }
}
