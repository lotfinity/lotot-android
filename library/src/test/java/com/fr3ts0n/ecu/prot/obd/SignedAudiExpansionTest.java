package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SignedAudiExpansionTest {
 @Test void reviewedSignedReadOnlyExtensionAcceptsDataAndRejectsUnsafeOrDuplicateContracts(){
  // Synthetic, test-only DID: not a real vehicle command recommendation.
  List<String> row=List.of("7E0","3ABC","obdb_7e0_3abc","Synthetic test scalar","V","2","false","0.01","0","false","0","2");
  var map=Map.of("audi-cuwa.profile.tsv",List.of(row));
  DiagnosticProfile.validateSignedOverlay(map);
  for(int i:new int[]{0,1,2,4,5,6,7,8,9,10,11}){
   var bad=new ArrayList<>(row);
   bad.set(i,switch(i){case 0->"713";case 1->"F190";case 2->"arbitrary";case 4->"unknown";case 5->"7";case 6,9->"maybe";case 7->"0";case 8->"Infinity";case 10->"1";default->"3";});
   assertThrows(IllegalArgumentException.class,()->DiagnosticProfile.validateSignedOverlay(Map.of("audi-cuwa.profile.tsv",List.of(bad))),"column "+i);
  }
  var collision=new ArrayList<>(row);collision.set(1,"114E");collision.set(2,"obdb_7e0_114e");
  assertThrows(IllegalArgumentException.class,()->DiagnosticProfile.validateSignedOverlay(Map.of("audi-cuwa.profile.tsv",List.of(collision))));
  assertThrows(IllegalArgumentException.class,()->DiagnosticProfile.validateSignedOverlay(Map.of("audi-cuwa.profile.tsv",List.of(row,row))));
  // Exercise actual read/append semantics; restore approved baseline afterwards,
  // never initialize the static reader with synthetic test-only data.
  try{
   DiagnosticProfile.installSignedOverlay("b".repeat(64),map);
   var effective=DiagnosticProfile.read("audi-cuwa.profile.tsv",10,false);
   assertEquals(83,effective.size());
   assertTrue(effective.stream().anyMatch(x->Arrays.equals(x,row.toArray(new String[0]))));
  }finally{
   var base=List.of("7E0","1153","dpf_ash_volume","DPF oil ash volume","L","2","true",".01","0","false","0","2");
   DiagnosticProfile.installSignedOverlay("a".repeat(64),Map.of("audi-cuwa.profile.tsv",List.of(base)));
  }

 }
}
