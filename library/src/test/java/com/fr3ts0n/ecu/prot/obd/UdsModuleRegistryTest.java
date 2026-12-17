package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UdsModuleRegistryTest {
 private static final AudiReadSession.Definition D=new AudiReadSession.Definition(0x70F,0x2BE6,"haldex","Test current","A",2,false,.01,0,false);
 private static UdsModuleRegistry.Module mod(String expected){return new UdsModuleRegistry.Module(0x70F,0x779,"AWD",true,0xF187,expected);}
 private static AudiReadSession session(String expected){return new AudiReadSession(new AudiReadSession.Definition[]{D},Map.of(0x70F,mod(expected)));}
 private static String step(AudiReadSession s,String line,long n){s.line(line);return s.prompt(n);}
 private static void init(AudiReadSession s){
  assertEquals("ATDPN",s.begin(1,true,true));
  assertEquals("ATH1",step(s,"A6",2));assertEquals("ATCRA779",step(s,"OK",3));
  assertEquals("ATSH70F",step(s,"OK",4));assertEquals("ATFCSH70F",step(s,"OK",5));
  assertEquals("ATFCSD300000",step(s,"OK",6));assertEquals("ATFCSM1",step(s,"OK",7));
  assertEquals("22F187",step(s,"OK",8));
 }
 private static void restore(AudiReadSession s){
  assertEquals("ATSH7DF",step(s,"OK",11));assertEquals("ATCRA",step(s,"OK",12));
  assertEquals("ATH0",step(s,"OK",13));assertNull(step(s,"OK",14));
 }
 @Test void unknownIdentityIsDiscoveryOnly(){
  var s=session("");assertNull(s.begin(1,true,true));assertFalse(s.selectSensors(List.of("haldex")));
  assertTrue(s.selectSensors(List.of("module_identity_70F")));init(s);
  assertEquals("ATFCSM0",step(s,"7790562F1874142",9));restore(s);
  assertEquals("4142",s.moduleIdentities().get("70F"));assertEquals("identity_observed",s.catalogSupport(true).get("module_identity_70F"));
  assertTrue(s.readings(20).isEmpty());assertNull(s.begin(5000,true,true));
 }
 @Test void exactIdentityAllowsMeasurementAndNonOffsetResponder(){
  var s=session("4142");assertTrue(s.selectSensors(List.of("haldex")));init(s);
  assertEquals("222BE6",step(s,"7790562F1874142",9));
  assertEquals("222BE6",step(s,"77905622BE60064",10));
  assertEquals(1.0,s.readings(10).get(0).value());
  assertNull(AudiReadSession.decode(D,List.of("71705622BE60064"),0x779));
  s.reset();assertTrue(s.moduleIdentities().isEmpty());
 }
 @Test void mismatchBlocksMeasurementAndRestores(){
  var s=session("4143");assertTrue(s.selectSensors(List.of("haldex")));init(s);
  assertEquals("ATFCSM0",step(s,"7790562F1874142",9));restore(s);
  assertEquals("identity_mismatch",s.catalogSupport(true).get("module_identity_70F"));assertNull(s.begin(5000,true,true));
 }
 @Test void registryValidationAndWrongReply(){
  assertNull(UdsModuleRegistry.identityPayload(mod("4142"),List.of("7170562F1874142")));
  assertNull(UdsModuleRegistry.identityPayload(mod("4142"),List.of("7790562F1894142")));
  assertThrows(IllegalArgumentException.class,()->new UdsModuleRegistry.Module(0x70F,0x779,"AWD",true,0x1003,""));
  assertThrows(IllegalArgumentException.class,()->UdsModuleRegistry.parse(Collections.singletonList(new String[]{"70F","7E8","AWD","true","F187",""})));
 }
 @Test void flowControlFailureRestoresBeforeBaseline(){
  var s=session("");s.selectSensors(List.of("module_identity_70F"));s.begin(1,true,true);
  step(s,"6",2);step(s,"OK",3);step(s,"OK",4);step(s,"OK",5);
  assertEquals("ATFCSM0",step(s,"?",6));restore(s);
  assertEquals("adapter_unsupported",s.state());
 }
}
