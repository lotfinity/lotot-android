package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class AudiReadSessionTest {
 @Test void capturedSubfieldHasStrictEnvelope(){
  var d=new AudiReadSession.Definition(0x7E1,0x102B,"clutch_temp","Clutch temperature","°C",2,false,1,0,false,0,1);
  assertEquals(20.0,AudiReadSession.decode(d,List.of("7E90562102B1400")));
  assertEquals(25.0,AudiReadSession.decode(d,List.of("7E90562102B1900")));
  assertNull(AudiReadSession.decode(d,List.of("7E90462102B14")));
  assertNull(AudiReadSession.decode(d,List.of("7E90662102B140000")));
  assertThrows(IllegalArgumentException.class,()->new AudiReadSession.Definition(0x7E1,0x102B,"x","x","",2,false,1,0,false,2,1));
 }

 @Test void strictResponderDidLengthAndSignedScaling(){
  var d=AudiReadSession.DEFS[0];
  assertEquals(-1.0,AudiReadSession.decode(d,List.of("7E8 05 62 11 4E FF 9C 00 00")),1e-9);
  assertNull(AudiReadSession.decode(d,List.of("7E9 05 62 11 4E FF 9C")));
  assertNull(AudiReadSession.decode(d,List.of("7E8 03 7F 22 31")));
  assertNull(AudiReadSession.decode(d,List.of("7E8 04 62 11 4E FF")));
  assertNull(AudiReadSession.decode(d,List.of("7E8 05 62 11 4E 00 01","7E8 05 62 11 4E 00 02")));
 }
 @Test void sharedIsoTpStrictMultiFrameAndLittleEndian(){
  var d=new AudiReadSession.Definition(0x7E1,0x1118,"test","test","",6,false,1,0,false);
  var frames=List.of("7E91009621118010203","7E921040506");
  assertEquals(1108152157446.0,AudiReadSession.decode(d,frames));
  assertNull(AudiReadSession.decode(d,frames.subList(0,1)));
  assertNull(AudiReadSession.decode(d,List.of(frames.get(0),"7E822040506")));
  assertNull(AudiReadSession.decode(d,List.of(frames.get(0),"7E922040506")));
  var t=Arrays.stream(AudiReadSession.DEFS).filter(x->x.address()==0x7E1&&x.did()==0x38EB).findFirst().orElseThrow();
  assertEquals(2.5,AudiReadSession.decode(t,List.of("7E9056238EBFA00")),1e-9);
 }
 @Test void pauseAndCatalogGate(){
  AudiReadSession s=new AudiReadSession();s.setPaused(true);
  assertNull(s.begin(100,true,true));assertEquals("paused",s.state());
  assertEquals("module_not_matched",s.catalogSupport(false).get("clutch_1_temp"));
  assertEquals("untested",s.catalogSupport(true).get("clutch_1_temp"));
  s.setPaused(false);assertEquals("ATDPN",s.begin(200,true,false));s.reset();assertFalse(s.paused());
 }
 @Test void gateBatchAndRestore(){
  AudiReadSession s=new AudiReadSession();
  assertNull(s.begin(1,false,true));assertEquals("ATDPN",s.begin(1,true,true));s.line("A6");
  assertEquals("ATH1",s.prompt(2));s.line("OK");assertEquals("ATCRA7E8",s.prompt(3));s.line("OK");
  assertEquals("ATSH7E0",s.prompt(4));s.line("OK");assertEquals("22114E",s.prompt(5));s.line("7E80562114E0064");
  assertEquals("22114F",s.prompt(6));s.line("7E80562114F0064");
  assertEquals("221153",s.prompt(7));s.line("NO DATA");assertEquals("2211B2",s.prompt(8));s.line("7E8056211B20C80");
  assertEquals("ATSH7DF",s.prompt(9));s.line("OK");assertEquals("ATCRA",s.prompt(10));s.line("OK");
  assertEquals("ATH0",s.prompt(11));s.line("OK");assertNull(s.prompt(12));
  assertEquals(3,s.readings(12).size());assertEquals("retry",s.support().get("dpf_ash_volume"));
  assertFalse(s.busy());assertEquals("candidate_active",s.state());
 }
 @Test void restoreFailureReturnsAdapterReset(){
  AudiReadSession s=new AudiReadSession();s.begin(1,true,false);s.line("6");s.prompt(2);
  s.line("?");assertEquals("ATSH7DF",s.prompt(3));s.line("?");assertEquals("ATWS",s.prompt(4));assertFalse(s.busy());
 }
 // Replay the four successful responses from the saved December 7 guided capture.
 private static String step(AudiReadSession s,String response,long now){s.line(response);return s.prompt(now);}
 private static String capturedBatch(AudiReadSession s,int baseline){
  assertEquals("ATDPN",s.begin(20871,true,true,baseline));
  assertEquals("ATH1",step(s,"A6",20897));assertEquals("ATCRA7E8",step(s,"OK",20947));
  assertEquals("ATSH7E0",step(s,"OK",20984));assertEquals("22114E",step(s,"OK",21097));
  assertEquals("22114F",step(s,"7E80562114E0253",21388));
  assertEquals("221153",step(s,"7E80562114F0253",21656));
  assertEquals("2211B2",step(s,"7E8056211530000",21933));
  assertEquals("ATSH7DF",step(s,"NO DATA",22194));
  return step(s,"OK",22266);
 }
 @Test void capturedCloneFilterRejectionRecoversWithoutRestart(){
  AudiReadSession s=new AudiReadSession();
  assertEquals("ATCRA",capturedBatch(s,0));
  assertEquals("ATAR",step(s,"?",22304)); // counterfactual recovery, not an observed car response
  assertEquals("ATH0",step(s,"OK",22355));assertNull(step(s,"OK",22400));
  assertEquals(3,s.readings(22400).size());assertEquals(5.95,s.readings(22400).get(0).value(),1e-9);
  assertEquals("ATDPN",s.begin(26000,true,true,0));
  assertEquals("ATH1",step(s,"A6",26001));assertEquals("ATCRA7E8",step(s,"OK",26002));
  assertEquals("ATSH7E0",step(s,"OK",26003));assertEquals("2210F9",step(s,"OK",26004));
 }
 @Test void selectedEngineFilterRestoredAndPollingContinues(){
  AudiReadSession s=new AudiReadSession();assertEquals("ATCRA7E8",capturedBatch(s,0x7e8));
  assertEquals("ATH0",step(s,"OK",22355));assertNull(step(s,"OK",22400));
  assertEquals("ATDPN",s.begin(26000,true,true,0x7e8));
 }
 @Test void rejectedAutomaticFallbackFailsClosed(){
  AudiReadSession s=new AudiReadSession();assertEquals("ATCRA",capturedBatch(s,0));
  assertEquals("ATAR",step(s,"?",22304));assertEquals("ATWS",step(s,"?",22355));
  assertFalse(s.busy());assertEquals("adapter_unsupported",s.state());
 }
 @Test void selectedScopeUsesOnlyKnownReadRequestsAndClearsOnReset(){
  var s=new AudiReadSession();assertFalse(s.selectSensors(List.of("unknown")));
  assertFalse(s.selectSensors(List.of("boost_absolute")));assertTrue(s.selectSensors(List.of("oil_temperature")));assertEquals(Set.of("oil_temperature"),s.selectedSensors());
  assertEquals("ATDPN",s.begin(1,true,false));assertEquals("ATH1",step(s,"A6",2));assertEquals("ATCRA7E8",step(s,"OK",3));assertEquals("ATSH7E0",step(s,"OK",4));assertEquals("2211BE",step(s,"OK",5));
  s.reset();assertTrue(s.selectedSensors().isEmpty());
 }
}
