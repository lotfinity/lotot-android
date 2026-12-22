package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;
class AudiExpansionEvidenceTest {
 @Test void nativeDecoderMatchesCapturedAndPublicResponses() throws Exception {
  Map<String,AudiReadSession.Definition> defs=new HashMap<>();
  for(var d:AudiReadSession.DEFS)defs.put(String.format(Locale.ROOT,"%03X:%04X",d.address(),d.did()),d);
  assertTrue(defs.size()>=82,"Original 30 + 52 reviewed candidates");
  int physical=0,publicCases=0;Set<String> used=new HashSet<>();
  try(var in=getClass().getResourceAsStream("/audi-expansion-evidence.tsv");var r=new BufferedReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8))){
   for(String line;(line=r.readLine())!=null;){
    if(line.startsWith("#")||line.isBlank())continue;
    String[] f=line.split("\t",-1);String key=f[0]+":"+f[1];var d=defs.get(key);
    assertNotNull(d,key);
    Double v=AudiReadSession.decode(d,Arrays.asList(f[3].split(" +")));double expected=Double.parseDouble(f[4]);
    assertNotNull(v,key+" "+f[3]);assertEquals(expected,v,Math.max(1e-5,Math.abs(expected)*1e-5),key+" "+f[2]);used.add(key);
    if(f[2].startsWith("OBDb"))publicCases++;else physical++;
    assertNull(AudiReadSession.decode(d,List.of("7E8037F2231")));
   }
  }
  assertEquals(52,used.size());assertEquals(156,publicCases);assertEquals(57,physical);
 }
 @Test void newDefinitionsAreReachableInDefaultBurstsAndSelection() {
  AudiReadSession s=new AudiReadSession();
  Set<String> seen=new HashSet<>();
  long now=100;
  for(int burst=0;burst<100;burst++){
   String cmd=s.begin(now,true,true);String address="";
   int steps=0,requests=0;
   while(cmd!=null&&++steps<45){
    String next="OK";
    if(cmd.equals("ATDPN"))next="A6";
    if(cmd.startsWith("ATSH")&&!cmd.equals("ATSH7DF"))address=cmd.substring(4);
    if(cmd.startsWith("22")){
     String k=address+":"+cmd.substring(2);seen.add(k);requests++;
     var d=Arrays.stream(AudiReadSession.DEFS).filter(x->String.format(Locale.ROOT,"%03X:%04X",x.address(),x.did()).equals(k)).findFirst().orElseThrow();
     int resp=d.address()+8;byte[] payload=new byte[d.bytes()+3];payload[0]=0x62;payload[1]=(byte)(d.did()>>8);payload[2]=(byte)d.did();
     String hex=HexFormat.of().withUpperCase().formatHex(payload);
     if(payload.length<=7)s.line(String.format(Locale.ROOT,"%03X%02X%s",resp,payload.length,hex));
     else {s.line(String.format(Locale.ROOT,"%03X1%03X%s",resp,payload.length,hex.substring(0,12)));s.line(String.format(Locale.ROOT,"%03X21%s",resp,hex.substring(12)));}
    }else s.line(next);
    cmd=s.prompt(++now);
   }
   assertTrue(steps<45);assertTrue(requests<=8);assertFalse(s.busy());now+=3000;
  }
  for(var d:AudiReadSession.DEFS)assertEquals(!AudiReviewPolicy.held(d),seen.contains(String.format(Locale.ROOT,"%03X:%04X",d.address(),d.did())),"Review gate "+d.key());
  var n=Arrays.stream(AudiReadSession.DEFS).filter(x->x.key().startsWith("obdb_")).findFirst().orElseThrow();
  assertTrue(s.selectSensors(List.of(n.key())));
  assertEquals("ATDPN",s.begin(now,true,true));
 }
}
