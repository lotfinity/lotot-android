package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class AudiFaultSessionTest {
 @Test void actualPhysicalFaultAndEmptyResponses(){
  assertEquals(List.of(new AudiFaultSession.Fault("0002FB",8)),AudiFaultSession.decode(0x77D,List.of("77D037F1978","77D075902990002FB08")));
  assertEquals(List.of(),AudiFaultSession.decode(0x7E8,List.of("7E8037F1978","7E8035902FF")));
  assertEquals(List.of(),AudiFaultSession.decode(0x779,List.of("77903590219")));
  assertEquals(List.of(),AudiFaultSession.decode(0x77E,List.of("77E03590299")));
  assertNull(AudiFaultSession.decode(0x77D,List.of("77D037F1978")));
  assertNull(AudiFaultSession.decode(0x77D,List.of("77D11075902FF004B1C","BUFFER FULL")));
  assertNull(AudiFaultSession.decode(0x77D,List.of("7E8075902990002FB08")));
  assertNull(AudiFaultSession.decode(0x77D,List.of("77D075902990002FB00")));
 }
 static String reply(AudiFaultSession s,String... lines){for(String l:lines)s.line(l);return s.prompt();}
 @Test void gateAndRestoreWithoutScanningMovingCar(){
  var s=new AudiFaultSession();assertTrue(s.request());assertEquals("ATDPN",s.begin(1,0x7E8,"ATAT2","ATST32"));
  assertEquals("ATH1",reply(s,"6"));assertEquals("ATCRA7E8",reply(s,"OK"));
  assertEquals("010C",reply(s,"OK"));assertEquals("ATSH7DF",reply(s,"7E804410C0D00"));
  assertEquals("ATCRA7E8",reply(s,"OK"));assertEquals("ATH0",reply(s,"OK"));assertNull(reply(s,"OK"));
  assertTrue(s.finished());assertTrue(s.restored());assertTrue(s.results().isEmpty());
 }
 @Test void fullFiveModuleStateMachine(){
  var s=new AudiFaultSession();assertTrue(s.request());String cmd=s.begin(1,0x7E8,"ATAT2","ATST32");
  int modules=0;int i=0;
  while(cmd!=null&&i++<100){
   switch(cmd){
    case "ATDPN":cmd=reply(s,"A6");break;
    case "010C":cmd=reply(s,"7E804410C0000");break;
    case "010D":cmd=reply(s,"7E803410D00");break;
    case "22F187":{
     var m=AudiFaultSession.MODULES.get(modules);
     byte[] p=("62F187").getBytes(); // construct exact addressed multi-frame bytes
     String hx="62F187"+java.util.HexFormat.of().withUpperCase().formatHex(m.part().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
     String h=String.format("%03X",m.rx());
     var frames=new ArrayList<String>();frames.add(h+String.format("10%02X",hx.length()/2)+hx.substring(0,12));
     int seq=1;for(int pos=12;pos<hx.length();pos+=14)frames.add(h+String.format("2%X",seq++)+hx.substring(pos,Math.min(hx.length(),pos+14)));
     cmd=reply(s,frames.toArray(new String[0]));break;
    }
    case "190208":{
     var m=AudiFaultSession.MODULES.get(modules++);String h=String.format("%03X",m.rx());
     cmd=reply(s,h+"037F1978",h+(m.rx()==0x77D?"075902990002FB08":"035902FF"));break;
    }
    default:assertTrue(cmd.startsWith("AT"),cmd);cmd=reply(s,"OK");
   }
  }
  assertEquals(5,modules);assertTrue(s.finished());assertTrue(s.restored());assertEquals(5,s.results().size());
  assertEquals("0002FB",s.results().get(3).faults().get(0).code());
 }
}
