package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;
class EnhancedDemandTest {
 @Test void expiryAndExclusiveLease(){
  AtomicLong clock=new AtomicLong(100);
  EnhancedDemand d=new EnhancedDemand(clock::get);
  String t=d.grant(List.of("a","b"),Set.of("a","b"),2000);
  assertNotNull(t);assertEquals(Set.of("a","b"),d.keys());
  assertNull(d.grant(List.of("a"),Set.of("a"),2000));
  clock.set(2099);assertTrue(d.active(t));
  clock.set(2100);assertFalse(d.active(t));assertTrue(d.keys().isEmpty());
  String next=d.grant(List.of("b"),Set.of("b"),2000);
  assertNotNull(next);assertFalse(d.release(t));assertTrue(d.active(next));
  assertTrue(d.release(next));assertTrue(d.keys().isEmpty());
 }
 @Test void rejectsUnknownDuplicateAndLongRequests(){
  EnhancedDemand d=new EnhancedDemand(()->100);
  assertNull(d.grant(List.of("x"),Set.of("a"),2000));
  assertNull(d.grant(List.of("a","a"),Set.of("a"),2000));
  assertNull(d.grant(List.of("a"),Set.of("a"),20001));
  assertNull(d.grant(List.of("a"),Set.of("a"),1999));
  assertNull(d.grant(List.of("a","b","c","d"),Set.of("a","b","c","d"),2000));
 }
 @Test void audiLeasePreservesUserSelectionAndRestoresAdapter(){
  var actual=new AudiReadSession.Definition(0x7E0,0x1169,"actual","Actual","hPa",2,false,100,0,false);
  var target=new AudiReadSession.Definition(0x7E0,0x116A,"target","Target","hPa",2,false,100,0,false);
  var user=new AudiReadSession.Definition(0x7E0,0x1057,"user","User","hPa",2,false,1,0,false);
  var s=new AudiReadSession(new AudiReadSession.Definition[]{actual,target,user},Map.of());
  assertTrue(s.selectSensors(List.of("actual","target")));
  assertEquals("ATDPN",s.begin(100,true,false));
  assertEquals("ATH1",step(s,"A6",101));assertEquals("ATCRA7E8",step(s,"OK",102));assertEquals("ATSH7E0",step(s,"OK",103));
  assertEquals("221169",step(s,"OK",104));assertEquals("22116A",step(s,"7E8056211690D82",105));
  assertEquals("221169",step(s,"7E80562116A0D81",106));assertEquals("22116A",step(s,"7E8056211690D82",107));
  assertEquals("ATSH7DF",step(s,"7E80562116A0D81",108));assertEquals("ATCRA",step(s,"OK",109));assertEquals("ATH0",step(s,"OK",110));assertNull(step(s,"OK",111));
  assertTrue(s.selectSensors(List.of("user")));
  String token=s.grantEnhanced(s.aiSensorKeys().values(),2000);
  assertNotNull(token);assertEquals(Set.of("user"),s.selectedSensors());
  assertFalse(s.selectSensors(List.of("actual")));
  assertEquals("ATDPN",s.begin(3000,true,false));assertEquals("ATH1",step(s,"A6",3001));assertEquals("ATCRA7E8",step(s,"OK",3002));assertEquals("ATSH7E0",step(s,"OK",3003));
  assertEquals("221169",step(s,"OK",3004));s.releaseEnhanced(token);
  assertEquals("ATSH7DF",step(s,"7E8056211690D82",3005));assertEquals("ATCRA",step(s,"OK",3006));assertEquals("ATH0",step(s,"OK",3007));assertNull(step(s,"OK",3008));
  assertEquals(Set.of("user"),s.selectedSensors());
  assertEquals("ATDPN",s.begin(6000,true,false));assertEquals("ATH1",step(s,"A6",6001));assertEquals("ATCRA7E8",step(s,"OK",6002));assertEquals("ATSH7E0",step(s,"OK",6003));assertEquals("221057",step(s,"OK",6004));
 }
 private static String step(AudiReadSession s,String line,long now){s.line(line);return s.prompt(now);}
 @Test void peugeotLeaseUsesC9ThenResumesUserRecord(){
  var s=new PeugeotReadSession();s.enable(true,true);
  assertTrue(s.selectSensors(List.of("C9:MEASURED_FUEL_PRESSURE")));
  assertEquals("21C98001",psaBegin(s,100));
  // Previously recorded 46-byte C9 ignition-only payload, framed for this test.
  byte[] data=HexFormat.of().parseHex("61FF00000000ffff00ff0400012b0001000001f401f401f401f4ffffffff59ffff000000000000000000ffffffff0300");
  for(String frame:psaFrames(data))s.line(frame);
  assertEquals("82",s.prompt(111));psaRestore(s,112);
  assertEquals(2,s.aiSensorKeys().size());
  assertTrue(s.selectSensors(List.of("C7:ENGINE_SPEED")));
  String token=s.grantEnhanced(s.aiSensorKeys().values(),2000);
  assertNotNull(token);assertEquals(Set.of("C7:ENGINE_SPEED"),s.selectedSensors());
  assertFalse(s.selectSensors(List.of("CB:ENGINE_SPEED")));
  assertEquals("21C98001",psaBegin(s,3000));
  s.releaseEnhanced(token);
  for(String frame:psaFrames(data))s.line(frame);
  assertEquals("82",s.prompt(3011));psaRestore(s,3012);
  assertEquals(Set.of("C7:ENGINE_SPEED"),s.selectedSensors());
  assertEquals("21C78001",psaBegin(s,6000));
  s.reset();assertFalse(s.enhancedActive(token));
 }
 private static String psaStep(PeugeotReadSession s,String line,long now){s.line(line);return s.prompt(now);}
 private static String psaBegin(PeugeotReadSession s,long t){
  assertEquals("ATDPN",s.begin(t));assertEquals("ATH1",psaStep(s,"6",t+1));
  assertEquals("ATSH6A8",psaStep(s,"OK",t+2));assertEquals("ATFCSH6A8",psaStep(s,"OK",t+3));
  assertEquals("ATFCSD300000",psaStep(s,"OK",t+4));assertEquals("ATFCSM1",psaStep(s,"OK",t+5));
  assertEquals("ATCRA688",psaStep(s,"OK",t+6));assertEquals("81",psaStep(s,"OK",t+7));
  assertEquals("10C01",psaStep(s,"68803C1D08F",t+8));return psaStep(s,"6880250C0",t+9);
 }
 private static void psaRestore(PeugeotReadSession s,long t){
  assertEquals("ATFCSM0",psaStep(s,"68801C2",t));assertEquals("ATSH7DF",psaStep(s,"OK",t+1));
  assertEquals("ATCRA",psaStep(s,"OK",t+2));assertEquals("ATH0",psaStep(s,"OK",t+3));
  assertNull(psaStep(s,"OK",t+4));
 }
 private static List<String> psaFrames(byte[] b){
  var frames=new ArrayList<String>();var hex=HexFormat.of().withUpperCase();
  frames.add(String.format(Locale.ROOT,"688%04X",0x1000|b.length)+hex.formatHex(Arrays.copyOfRange(b,0,6)));
  int seq=1;for(int i=6;i<b.length;i+=7)frames.add(String.format(Locale.ROOT,"688%02X",0x20|(seq++&15))+hex.formatHex(Arrays.copyOfRange(b,i,Math.min(i+7,b.length))));
  return frames;
 }
 @Test void noUnobservedRailGrant(){
  var s=new AudiReadSession();assertNull(s.grantEnhanced(List.of("unknown"),2000));
  var p=new PeugeotReadSession();assertNull(p.grantEnhanced(List.of("C9:MEASURED_FUEL_PRESSURE"),2000));
 }
}
