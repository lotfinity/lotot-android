package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
/** Bounded, exclusive, ignition-only confirmed-DTC scan for the field-identified Q3. */
public final class AudiFaultSession {
 public record Module(String name,int tx,int rx,String part) {}
 public record Fault(String code,int status) {}
 public record Result(Module module,String outcome,List<Fault> faults) {}
 static final List<Module> MODULES=List.of(new Module("Engine",0x7E0,0x7E8,"04L906016BH"),new Module("DQ500",0x7E1,0x7E9,"0BH300012K"),new Module("AWD / Haldex",0x70F,0x779,"0AY907554J"),new Module("ABS / ESP",0x713,0x77D,"5N0614109CA"),new Module("Instrument cluster",0x714,0x77E,"8U0920940H"));
 private enum Step {IDLE,PROTOCOL,HEADERS,GATE_FILTER,GATE_RPM,GATE_SPEED,TIMEOUT,TIMING,FILTER,HEADER,FC_HEADER,FC_DATA,FC_MODE,IDENTITY,READ,RESTORE_FC,RESTORE_HEADER,RESTORE_FILTER,RESTORE_TIMING,RESTORE_TIMEOUT,RESTORE_HEADERS}
 private Step step=Step.IDLE;
 private final List<String> lines=new ArrayList<>();
 private final List<Result> results=new ArrayList<>();
 private boolean requested,finished,overflow,flow,changed,restoreOk;
 private int index; private long started;
 private ElmCanRestore restoreFilter;
 private String oldTiming,oldTimeout;
 public synchronized void reset(){step=Step.IDLE;requested=finished=overflow=flow=changed=restoreOk=false;lines.clear();results.clear();}
 public synchronized boolean request(){if(requested||busy())return false;reset();requested=true;return true;}
 public synchronized boolean requested(){return requested;}
 public synchronized boolean busy(){return step!=Step.IDLE;}
 public synchronized boolean finished(){return finished;}
 public synchronized boolean restored(){return restoreOk;}
 public synchronized boolean expired(long now){return busy()&&now-started>45000;}
 public synchronized List<Result> results(){return List.copyOf(results);}
 public synchronized void cancelPending(){if(requested&&!busy()){requested=false;finished=true;}}
 private String issue(Step s,String cmd){step=s;lines.clear();overflow=false;return cmd;}
 private boolean ok(){return !overflow&&lines.size()==1&&"OK".equalsIgnoreCase(lines.get(0));}
 private Module module(){return MODULES.get(index);}
 private String hdr(String prefix,int addr){return String.format(Locale.ROOT,"%s%03X",prefix,addr);}
 public synchronized String begin(long now,int baseline,String timing,String timeout){
  if(!requested||busy()||!ElmCanRestore.supportedBaseline(baseline))return null;
  requested=false;index=0;started=now;oldTiming=timing;oldTimeout=timeout;restoreFilter=new ElmCanRestore(baseline);
  return issue(Step.PROTOCOL,"ATDPN");
 }
 public synchronized void line(String l){if(lines.size()>=90||l.length()>1024)overflow=true;else lines.add(l.trim());}
 private String nextModule(){return index>=MODULES.size()?restore():issue(Step.FILTER,hdr("ATCRA",module().rx()));}
 private void result(String outcome,List<Fault> faults){results.add(new Result(module(),outcome,List.copyOf(faults)));}
 private String skip(String outcome){result(outcome,List.of());index++;return nextModule();}
 private String restore(){return flow?issue(Step.RESTORE_FC,"ATFCSM0"):issue(Step.RESTORE_HEADER,"ATSH7DF");}
 private String done(boolean success){step=Step.IDLE;finished=true;restoreOk=success;return success?null:"ATWS";}
 private String fail(){if(index<MODULES.size()&&results.size()==index)result("transport_error",List.of());return done(false);}
 static List<Fault> decode(int responder,List<String> input){
  List<String> frames=new ArrayList<>(input);
  String pending=String.format(Locale.ROOT,"%03X037F1978",responder);
  while(!frames.isEmpty()&&frames.get(0).replaceAll("\\s+","").equalsIgnoreCase(pending))frames.remove(0);
  byte[] p=AddressedIsoTp.assemble(responder,frames);
  if(p==null||p.length<3||(p[0]&255)!=0x59||(p[1]&255)!=2||(p[2]&8)==0||(p.length-3)%4!=0)return null;
  List<Fault> out=new ArrayList<>();
  for(int i=3;i<p.length;i+=4){int status=p[i+3]&255;if((status&8)==0)return null;out.add(new Fault(String.format(Locale.ROOT,"%02X%02X%02X",p[i]&255,p[i+1]&255,p[i+2]&255),status));}
  return List.copyOf(out);
 }
 private boolean exact(int response,byte[] expected){return !overflow&&Arrays.equals(expected,AddressedIsoTp.assemble(response,lines));}
 public synchronized String prompt(){
  if(overflow)return fail();
  switch(step){
   case PROTOCOL:if(lines.size()!=1||!lines.get(0).matches("(?i)A?6")){finished=true;step=Step.IDLE;return null;}return issue(Step.HEADERS,"ATH1");
   case HEADERS:if(!ok())return fail();return issue(Step.GATE_FILTER,"ATCRA7E8");
   case GATE_FILTER:if(!ok())return fail();return issue(Step.GATE_RPM,"010C");
   case GATE_RPM:if(!exact(0x7E8,new byte[]{0x41,0x0C,0,0}))return restore();return issue(Step.GATE_SPEED,"010D");
   case GATE_SPEED:if(!exact(0x7E8,new byte[]{0x41,0x0D,0}))return restore();changed=true;return issue(Step.TIMEOUT,"ATSTFF");
   case TIMEOUT:if(!ok())return fail();return issue(Step.TIMING,"ATAT0");
   case TIMING:if(!ok())return fail();return nextModule();
   case FILTER:if(!ok())return fail();return issue(Step.HEADER,hdr("ATSH",module().tx()));
   case HEADER:if(!ok())return fail();return issue(Step.FC_HEADER,hdr("ATFCSH",module().tx()));
   case FC_HEADER:if(!ok())return fail();return issue(Step.FC_DATA,"ATFCSD300014");
   case FC_DATA:if(!ok())return fail();flow=true;return issue(Step.FC_MODE,"ATFCSM1");
   case FC_MODE:if(!ok())return fail();return issue(Step.IDENTITY,"22F187");
   case IDENTITY:{
    byte[] p=AddressedIsoTp.assemble(module().rx(),lines);
    if(p==null||p.length<4||p[0]!=0x62||(p[1]&255)!=0xF1||(p[2]&255)!=0x87){
     if(lines.size()==1&&lines.get(0).replace(" ","").equalsIgnoreCase("NODATA"))return skip("no_response");
     result("identity_unavailable",List.of());return restore();}
    String part=new String(p,3,p.length-3,java.nio.charset.StandardCharsets.US_ASCII).trim();
    if(!part.equals(module().part()))return skip("identity_mismatch");
    return issue(Step.READ,"190208");
   }
   case READ:{
    List<Fault> faults=decode(module().rx(),lines);
    if(faults!=null){result("received",faults);index++;return nextModule();}
    result("incomplete",List.of());
    // Any incomplete response may leave trailing frames; force a protocol reinitialization.
    return done(false);
   }
   case RESTORE_FC:if(!ok())return fail();flow=false;return issue(Step.RESTORE_HEADER,"ATSH7DF");
   case RESTORE_HEADER:if(!ok())return fail();return issue(Step.RESTORE_FILTER,restoreFilter.initial());
   case RESTORE_FILTER:if(!ok()){String f=restoreFilter.fallback();return f==null?fail():issue(Step.RESTORE_FILTER,f);}return changed?issue(Step.RESTORE_TIMING,oldTiming):issue(Step.RESTORE_HEADERS,"ATH0");
   case RESTORE_TIMING:if(!ok())return fail();return issue(Step.RESTORE_TIMEOUT,oldTimeout);
   case RESTORE_TIMEOUT:if(!ok())return fail();return issue(Step.RESTORE_HEADERS,"ATH0");
   case RESTORE_HEADERS:return ok()?done(true):fail();
   default:return null;
  }
 }
}
