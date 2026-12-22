package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AudiReviewPolicyTest{
 @Test void reviewHoldsCannotBePolledOrOverlaid(){
  var session=new AudiReadSession();int held=0;
  for(var d:AudiReadSession.DEFS){
   if(!AudiReviewPolicy.held(d))continue;held++;
   assertFalse(session.selectSensors(List.of(d.key())));
   assertEquals("review_held",session.catalogSupport(true).get(d.key()));
   assertTrue(DiagnosticProfile.catalog().stream().anyMatch(s->s.key().equals(d.key())&&!s.enabled()&&s.strategy().equals("uds22_review_held")));
  }
  assertEquals(6,held);assertEquals(76,AudiReadSession.candidateCount());
  var row=List.of("7E0","1156","dpf_regen_distance","Distance since regeneration","km","4","false",".001","0","false","0","4");
  assertThrows(IllegalArgumentException.class,()->DiagnosticProfile.validateSignedOverlay(Map.of("audi-cuwa.profile.tsv",List.of(row))));
 }
 @Test void clutchExactEnvelopeWorksThroughBundledDefinitions(){
  for(int did:new int[]{0x102B,0x102C}){
   var d=Arrays.stream(AudiReadSession.DEFS).filter(x->x.address()==0x7E1&&x.did()==did).findFirst().orElseThrow();
   String id=String.format("%04X",did);
   assertEquals(25d,AudiReadSession.decode(d,List.of("7E90562"+id+"1900")));
   assertEquals(85d,AudiReadSession.decode(d,List.of("7E90562"+id+"5500")));
   assertNull(AudiReadSession.decode(d,List.of("7E90462"+id+"19")));
  }
 }
 @Test void unknownUnitIsNotReportedAsConfirmed(){
  var d=Arrays.stream(AudiReadSession.DEFS).filter(x->x.did()==0x114F).findFirst().orElseThrow();
  assertEquals("unconfirmed",AudiReviewPolicy.unitStatus(d));
  var gear=Arrays.stream(AudiReadSession.DEFS).filter(x->x.did()==0x100D).findFirst().orElseThrow();
  assertEquals("scalar",AudiReviewPolicy.unitStatus(gear));
 }
}
