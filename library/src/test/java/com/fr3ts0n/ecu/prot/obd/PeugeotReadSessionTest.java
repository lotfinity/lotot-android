package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PeugeotReadSessionTest {
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format("%02X",v&255));return s.toString();}
 static String flow(PeugeotReadSession s,long now){
  assertEquals("ATFCSH6A8",step(s,"OK",now));
  assertEquals("ATFCSD300000",step(s,"OK",now));
  assertEquals("ATFCSM1",step(s,"OK",now));
  return step(s,"OK",now);
 }
 static void restoreFlow(PeugeotReadSession s,long now){assertEquals("ATSH7DF",step(s,"OK",now));}
 static String step(PeugeotReadSession s,String reply,long now){s.line(reply);return s.prompt(now);}
 @Test void confirmedCandidateAllowsMissingVinButVetoesOtherBrands(){
  assertTrue(PeugeotReadSession.permitsConfirmedCandidate(""));
  assertTrue(PeugeotReadSession.permitsConfirmedCandidate("VF3ABCDEFGHIJKLMN"));
  assertFalse(PeugeotReadSession.permitsConfirmedCandidate("WAUABCDEFGHIJKLMN"));
 }
 @Test void c7PublicLayoutDecodesRpm(){
  Peugeot208Profile.Record r=Peugeot208Profile.RECORDS[0];assertEquals(0xC7,r.lid);
  byte[] b=new byte[r.length];b[0]=0x19;
  assertEquals(800.0,Peugeot208Profile.decode(r,b,100).stream().filter(x->x.key.equals("ENGINE_SPEED")).findFirst().orElseThrow().value);
 }
 @Test void rejectsMalformedAndDecodesFuelRecord(){
  Peugeot208Profile.Record r=Arrays.stream(Peugeot208Profile.RECORDS).filter(x->x.lid==0xC9).findFirst().orElseThrow();
  byte[] b=new byte[r.length]; b[0]=0x19;b[1]=0x00;b[12]=1;b[13]=44;b[16]=1;b[17]=(byte)244;
  assertNull(Peugeot208Profile.payload(List.of("61C900"),r.lid,r.length));
  assertNull(Peugeot208Profile.payload(List.of("7F2131"),r.lid,r.length));
  assertArrayEquals(b,Peugeot208Profile.payload(List.of("61C9"+hex(b)),r.lid,r.length));
  List<Peugeot208Profile.Reading> readings=Peugeot208Profile.decode(r,b,100);
  assertEquals(800.0,readings.stream().filter(x->x.key.equals("ENGINE_SPEED")).findFirst().orElseThrow().value);
  assertEquals(300.0,readings.stream().filter(x->x.key.equals("MEASURED_FUEL_PRESSURE")).findFirst().orElseThrow().value);
  assertEquals(0.0,readings.stream().filter(x->x.key.equals("CORRECTION_INJECTOR_FLOW_RATE_CYLINDER_1")).findFirst().orElseThrow().value);
 }
 @Test void transactionChecksProtocolIdentityAndRestores(){
  PeugeotReadSession s=new PeugeotReadSession(); assertNull(s.begin(100));s.enable(true);
  assertEquals("ATDPN",s.begin(100));assertEquals("ATCRA688",step(s,"A6",101));
  assertEquals("ATSH6A8",step(s,"OK",102));assertEquals("2180",flow(s,103));
  byte[] identity=new byte[17];identity[6]=3;
  assertEquals("ATFCSM0",step(s,"6180"+hex(identity),104));restoreFlow(s,104);assertEquals("ATCRA",step(s,"OK",105));
  assertNull(step(s,"OK",106));assertEquals("candidate_active",s.state());
  assertNull(s.begin(2000));assertEquals("ATDPN",s.begin(3000));assertEquals("ATCRA688",step(s,"6",3001));
  assertEquals("ATSH6A8",step(s,"OK",3002));assertEquals("21C7",flow(s,3003));
  assertEquals("21C78001",step(s,"NO DATA",3004));assertEquals("ATFCSM0",step(s,"NO DATA",3004));restoreFlow(s,3004);assertEquals("ATCRA",step(s,"OK",3005));assertNull(step(s,"OK",3006));
  assertTrue(s.readings(3006).isEmpty());s.reset();assertEquals("disabled",s.state());
 }
 @Test void wrongProtocolOrIdentityFailsClosed(){
  PeugeotReadSession s=new PeugeotReadSession();s.enable(true);s.begin(100);assertNull(step(s,"A7",101));assertEquals("unsupported_protocol",s.state());
  s.enable(true);s.begin(200);step(s,"6",201);step(s,"OK",202);flow(s,203);
  assertEquals("ATFCSM0",step(s,"NO DATA",204));restoreFlow(s,204);step(s,"OK",205);step(s,"OK",206);
  assertEquals("identity_mismatch",s.state());assertNull(s.begin(99999));
 }
 static List<String> dpfFrames(){return List.of("688102761FF00000000","688217FFF0000000000","68822530092C8000003","68823FC03FC0000FFFF","68824015E020FFF01F4","68825000F02FB80");}
 static void fieldStart(PeugeotReadSession s){
  s.enable(true,true);assertEquals("ATDPN",s.begin(100));assertEquals("ATH1",step(s,"6",101));
  assertEquals("ATSH6A8",step(s,"OK",102));assertEquals("ATFCSH6A8",step(s,"OK",103));
  assertEquals("ATFCSD300000",step(s,"OK",104));assertEquals("ATFCSM1",step(s,"OK",105));
  assertEquals("ATCRA688",step(s,"OK",106));assertEquals("81",step(s,"OK",107));
  assertEquals("10C01",step(s,"68803C1D08F",108));assertEquals("21CB8001",step(s,"6880250C0",109));
 }
 @Test void exactFieldCalibrationUsesObservedSessionAndDpfFrames(){
  PeugeotReadSession s=new PeugeotReadSession();fieldStart(s);
  for(String f:dpfFrames())s.line(f);
  assertEquals("82",s.prompt(110));assertEquals("ATFCSM0",step(s,"68801C2",111));
  assertEquals("ATSH7DF",step(s,"OK",112));assertEquals("ATCRA",step(s,"OK",113));
  assertEquals("ATAR",step(s,"?",114));assertEquals("ATH0",step(s,"OK",115));
  assertNull(step(s,"OK",116));assertEquals("candidate_active",s.state());
  assertEquals("response_valid_layout_candidate",s.fieldSupport().get(0xCB));
  assertEquals(7,s.readings(116).size());assertEquals(0.0,s.readings(116).stream().filter(r->r.key.equals("TOTAL_WEIGHT_SOOT_PARTICLE_FILTER")).findFirst().orElseThrow().value);
 }
 @Test void fieldCandidateDecodesRealCapturedLayouts(){
  var cb=Arrays.stream(Peugeot208Profile.RECORDS).filter(r->r.lid==0xCB).findFirst().orElseThrow();
  var readings=Peugeot208Profile.decodeFieldCandidate(cb,Arrays.copyOfRange(PeugeotReadSession.fieldPayload(dpfFrames()),2,39),100);
  var v=new HashMap<String,Object>();for(var r:readings)v.put(r.key,r.value);
  assertEquals(83.0,v.get("ASH_LEVEL_PARTICLE_FILTER"));assertEquals(37576.0,v.get("DISTANCE_REMAINING_BEFORE_REPLACEMENT_PARTICLE"));assertEquals(0.0,v.get("DIFFERENCE_PRESSURE_BETWEEN_PARTICULATE_EMISSION"));
  var c9=Arrays.stream(Peugeot208Profile.RECORDS).filter(r->r.lid==0xC9).findFirst().orElseThrow();
  byte[] raw=java.util.HexFormat.of().parseHex("00000000ffff00ff0400012b0001000001f401f401f401f4ffffffff59ffff000000000000000000ffffffff0300");
  v.clear();for(var r:Peugeot208Profile.decodeFieldCandidate(c9,raw,100))v.put(r.key,r.value);
  assertEquals(299.0,v.get("FUEL_PRESSURE_REFERENCE_VALUE"));assertEquals(1.0,v.get("MEASURED_FUEL_PRESSURE"));assertEquals(0.0,v.get("CORRECTION_INJECTOR_FLOW_RATE_CYLINDER_1"));
  raw[12]=(byte)255;raw[13]=(byte)255;
  assertFalse(Peugeot208Profile.decodeFieldCandidate(c9,raw,100).stream().anyMatch(r->r.key.equals("MEASURED_FUEL_PRESSURE")));
 }
 @Test void strictFieldFrameReassembly(){
  byte[] b=PeugeotReadSession.fieldPayload(dpfFrames());assertEquals(39,b.length);assertEquals(0xFF,b[1]&255);
  assertNull(PeugeotReadSession.fieldPayload(dpfFrames().subList(0,5)));
  var bad=new ArrayList<>(dpfFrames());Collections.swap(bad,1,2);assertNull(PeugeotReadSession.fieldPayload(bad));
  bad=new ArrayList<>(dpfFrames());bad.set(1,bad.get(1).replace("688","7E8"));assertNull(PeugeotReadSession.fieldPayload(bad));
 }
 @Test void fieldSessionCleanupFailureDisablesCandidate(){
  PeugeotReadSession s=new PeugeotReadSession();fieldStart(s);
  for(String f:dpfFrames())s.line(f);assertEquals("82",s.prompt(110));
  assertEquals("ATFCSM0",step(s,"NO DATA",111));assertEquals("ATSH7DF",step(s,"OK",112));
  assertEquals("ATCRA",step(s,"OK",113));assertEquals("ATH0",step(s,"OK",114));
  assertNull(step(s,"OK",115));assertEquals("session_cleanup_unverified",s.state());assertTrue(s.readings(115).isEmpty());
 }
 @Test void unsupportedIdentityWithoutCalibrationStops(){
  PeugeotReadSession s=new PeugeotReadSession();s.enable(true);s.begin(100);
  step(s,"6",101);step(s,"OK",102);assertEquals("2180",flow(s,103));
  assertEquals("ATFCSM0",step(s,"7F2111",104));restoreFlow(s,105);step(s,"OK",106);step(s,"OK",107);
  assertEquals("service_unsupported",s.state());assertNull(s.begin(99999));
 }
 @Test void restorationFailureRequiresReset(){
  PeugeotReadSession s=new PeugeotReadSession();s.enable(true);s.begin(100);step(s,"6",101);
  assertEquals("ATSH7DF",step(s,"?",102));assertEquals("ATWS",step(s,"?",103));assertEquals("restore_failed",s.state());
 }
 @Test void multiLineRequiresCorrectLengthAndOrder(){
  byte[] b=new byte[17];b[6]=3;String raw="6180"+hex(b);
  assertArrayEquals(b,Peugeot208Profile.payload(List.of("013","0:"+raw.substring(0,12),"1:"+raw.substring(12,26),"2:"+raw.substring(26)),0x80,17));
  assertNull(Peugeot208Profile.payload(List.of("013","1:"+raw.substring(0,12),"0:"+raw.substring(12)),0x80,17));
 }
 @Test void sharesAutomaticFilterFallback(){
  PeugeotReadSession s=new PeugeotReadSession();s.enable(true);s.begin(100);
  step(s,"A6",101);step(s,"OK",102);flow(s,103);
  byte[] identity=new byte[17];identity[6]=3;
  assertEquals("ATFCSM0",step(s,"6180"+hex(identity),104));restoreFlow(s,104);
  assertEquals("ATCRA",step(s,"OK",105));assertEquals("ATAR",step(s,"?",106));
  assertNull(step(s,"OK",107));assertEquals("candidate_active",s.state());
 }
 @Test void restoresSelectedFilter(){
  PeugeotReadSession s=new PeugeotReadSession();s.enable(true);s.begin(100,0x7e8);
  step(s,"6",101);step(s,"OK",102);flow(s,103);
  byte[] identity=new byte[17];identity[6]=3;
  assertEquals("ATFCSM0",step(s,"6180"+hex(identity),104));restoreFlow(s,104);
  assertEquals("ATCRA7E8",step(s,"OK",105));assertNull(step(s,"OK",106));
 }
 @Test void selectedFieldUsesSharedRecordAndClearsOnReset(){
  var s=new PeugeotReadSession();s.enable(true,true);
  assertFalse(s.selectSensors(List.of("C8:unknown")));assertTrue(s.selectSensors(List.of("C7:ENGINE_SPEED")));
  assertEquals("ATDPN",s.begin(100));assertEquals("ATH1",step(s,"6",101));
  assertEquals("ATSH6A8",step(s,"OK",102));assertEquals("ATFCSH6A8",step(s,"OK",103));assertEquals("ATFCSD300000",step(s,"OK",104));assertEquals("ATFCSM1",step(s,"OK",105));assertEquals("ATCRA688",step(s,"OK",106));assertEquals("81",step(s,"OK",107));assertEquals("10C01",step(s,"68803C1D08F",108));assertEquals("21C78001",step(s,"6880250C0",109));
  s.reset();assertTrue(s.selectedSensors().isEmpty());
 }
}
