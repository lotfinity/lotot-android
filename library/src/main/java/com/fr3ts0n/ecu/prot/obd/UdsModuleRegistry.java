package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
/** Data-driven 11-bit CAN registry, scoped to existing exact Audi parent calibration. */
public final class UdsModuleRegistry {
 public static final String FILE="audi-modules.profile.tsv";
 public record Module(int request,int response,String name,boolean manualFlow,int identityDid,String expectedHex) {
  public Module {
   if(request<0x700||request>0x7EF||response<0x700||response>0x7FF||request==response||request==0x7DF||response==0x7DF
       ||DiagnosticProfile.blank(name)||name.length()>80||!Set.of(0xF187,0xF189,0xF191).contains(identityDid)
       ||!expectedHex.matches("(?:[0-9A-F]{2}){0,64}"))throw new IllegalArgumentException("Invalid module entry");
  }
  public String probeKey(){return String.format(Locale.ROOT,"module_identity_%03X",request);}
  public boolean identityConfigured(){return !expectedHex.isEmpty();}
 }
 private static final Map<Integer,Module> MODULES=load();
 static Map<Integer,Module> load(){
  if(!DiagnosticProfile.hasLocal(FILE))return Map.of();
  try {
   Map<Integer,Module> out=parse(DiagnosticProfile.read(FILE,6,true));
   DiagnosticProfile.markLocal(FILE);return out;
  }catch(RuntimeException e){java.util.logging.Logger.getLogger("UdsModuleRegistry").warning("Rejected local ECU registry");return Map.of();}
 }
 static Map<Integer,Module> parse(List<String[]> rows){
  Map<Integer,Module> out=new LinkedHashMap<>();
  Set<Integer> used=new HashSet<>(Set.of(0x7E0,0x7E1,0x7E8,0x7E9));
  if(rows.size()>32)throw new IllegalArgumentException("Too many modules");
  for(String[] a:rows){
   var m=new Module(DiagnosticProfile.hex(a[0]),DiagnosticProfile.hex(a[1]),a[2],DiagnosticProfile.bool(a[3]),DiagnosticProfile.hex(a[4]),a[5]);
   if(!used.add(m.request())||!used.add(m.response()))throw new IllegalArgumentException("Conflicting CAN address");
   out.put(m.request(),m);
  }
  return Collections.unmodifiableMap(out);
 }
 public static Map<Integer,Module> modules(){return MODULES;}
 static int responder(int addr){var m=MODULES.get(addr);return m==null?addr+8:m.response();}
 static String moduleName(int addr){var m=MODULES.get(addr);return addr==0x7E0?"Engine":addr==0x7E1?"Transmission":m==null?"Unknown module":m.name();}
 static String identityPayload(Module m,List<String> lines){
  byte[] p=AddressedIsoTp.assemble(m.response(),lines);
  if(p==null||p.length<4||p.length>67||(p[0]&255)!=0x62||(p[1]&255)!=(m.identityDid()>>8)||(p[2]&255)!=(m.identityDid()&255))return null;
  StringBuilder s=new StringBuilder();
  for(int i=3;i<p.length;i++)s.append(String.format(Locale.ROOT,"%02X",p[i]&255));
  return s.toString();
 }
}
