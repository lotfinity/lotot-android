package com.fr3ts0n.ecu.prot.obd;

/** Narrow display-only mapping; never upgrades generic health or AI validation. */
public final class AudiDashboardEquivalent {
 private AudiDashboardEquivalent(){}
 public static String evidence(AudiReadSession.Definition d){
  if(d==null||d.address()!=0x7E0||d.bytes()!=2||d.signed()||d.little()||d.startByte()!=0||d.fieldBytes()!=2)return "";
  if(d.did()==0x105E && d.key().equals("did_7e0_105e") && d.unit().equals("V") && d.scale()==0.02 && d.offset()==0)
   return "field_correlated_voltage";
  if(d.did()==0x11BE && d.key().equals("oil_temperature") && d.unit().equals("°C") && d.scale()==0.1 && d.offset()==-273.1)
   return "reference_candidate_oil";
  return "";
 }
}
