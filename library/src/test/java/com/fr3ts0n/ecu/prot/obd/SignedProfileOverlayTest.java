package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SignedProfileOverlayTest {
 @Test void approvedContractPreservesReplayValuesAndRejectsChanges(){
  var audi=List.of("7E0","1153","dpf_ash_volume","DPF oil ash volume","L","2","true",".01","0","false","0","2");
  var psa=List.of("C9","46","MEASURED_FUEL_PRESSURE","Fuel rail pressure measured","bar","96","16","1.0","0.0","false","true","");
  var patches=Map.of("audi-cuwa.profile.tsv",List.of(audi),"peugeot-edc17c10.profile.tsv",List.of(psa));
  DiagnosticProfile.validateSignedOverlay(patches);
  for(int col:new int[]{0,1,4,5,6,7,8,9,10,11}){
   var bad=new ArrayList<>(audi);bad.set(col,"99");
   assertThrows(IllegalArgumentException.class,()->DiagnosticProfile.validateSignedOverlay(Map.of("audi-cuwa.profile.tsv",List.of(bad))));
  }
  var bad=new ArrayList<>(psa);bad.set(10,"false");
  assertThrows(IllegalArgumentException.class,()->DiagnosticProfile.validateSignedOverlay(Map.of("peugeot-edc17c10.profile.tsv",List.of(bad))));
  DiagnosticProfile.installSignedOverlay("a".repeat(64),patches);
  assertEquals("a".repeat(64),DiagnosticProfile.signedRevision());
  var d=Arrays.stream(AudiReadSession.DEFS).filter(x->x.key().equals("dpf_ash_volume")).findFirst().orElseThrow();
  assertEquals("DPF oil ash volume",d.label());
  assertEquals(0.0,AudiReadSession.decode(d,List.of("7E8056211530000")));
  assertNull(AudiReadSession.decode(d,List.of("7E9056211530000")));
  var c9=Arrays.stream(Peugeot208Profile.RECORDS).filter(r->r.lid==0xC9).findFirst().orElseThrow();
  byte[] raw=HexFormat.of().parseHex("00000000ffff00ff0400012b0001000001f401f401f401f4ffffffff59ffff000000000000000000ffffffff0300");
  var r=Peugeot208Profile.decodeFieldCandidate(c9,raw,100).stream().filter(x->x.key.equals("MEASURED_FUEL_PRESSURE")).findFirst().orElseThrow();
  assertEquals("Fuel rail pressure measured",r.label);
  assertEquals(1.0,r.value);
  assertEquals("Measured fuel pressure",Peugeot208Profile.decode(c9,raw,100).stream().filter(x->x.key.equals("MEASURED_FUEL_PRESSURE")).findFirst().orElseThrow().label);
  assertTrue(VehicleIdentitySession.matchesPeugeotFieldCalibration("",Map.of("7E8",Map.of("calibration_1","9691319799"))));
  assertFalse(VehicleIdentitySession.matchesPeugeotFieldCalibration("WAUZZZ8U0GR123456",Map.of("7E8",Map.of("calibration_1","9691319799"))));
 }
}
