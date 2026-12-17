package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AudiDashboardEquivalentTest{
 private AudiReadSession.Definition d(int address,int did,String key,String unit,double scale,double offset){
  return new AudiReadSession.Definition(address,did,key,"test",unit,2,false,scale,offset,false);
 }
 @Test void exactFieldContractOnly(){
  assertEquals("field_correlated_voltage",AudiDashboardEquivalent.evidence(d(0x7e0,0x105e,"did_7e0_105e","V",.02,0)));
  assertEquals("",AudiDashboardEquivalent.evidence(d(0x7e1,0x105e,"did_7e0_105e","V",.02,0)));
  assertEquals("",AudiDashboardEquivalent.evidence(d(0x7e0,0x105e,"did_7e0_105e","V",.2,0)));
  assertEquals("",AudiDashboardEquivalent.evidence(d(0x7e0,0x105e,"did_7e0_105e","mV",.02,0)));
 }
 @Test void oilRemainsCandidate(){
  assertEquals("reference_candidate_oil",AudiDashboardEquivalent.evidence(d(0x7e0,0x11be,"oil_temperature","°C",.1,-273.1)));
  assertEquals("",AudiDashboardEquivalent.evidence(d(0x7e0,0x11be,"oil_temperature","°C",.1,-273.15)));
 }
}
