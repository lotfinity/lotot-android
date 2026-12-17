package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class VehicleIdentitySessionTest {
 @Test void realFrameShapeAndSeparateResponders(){
  VehicleIdentitySession s=new VehicleIdentitySession();
  assertEquals("ATH1",s.begin(Set.of(0x7e8,0x7e9)));s.line("OK");
  assertEquals("0900",s.prompt());s.line("7E806490054600000");
  assertEquals("0902",s.prompt());
  // Synthetic VIN with same platform and year coding as field fixture.
  s.line("7E81014490201574155");s.line("7E8215A5A5A38553046");s.line("7E82252303030303031");
  assertEquals("0904",s.prompt());
  // Dec 7 live calibration frames (VIN above is synthetic).
  for(String f:List.of("7E91013490401304248","7E9213330303031324B","7E8102349040230344C","7E82130313642483239","7E922202034373034AA","7E82231364245414B4E","7E8234F583030393037","7E82438303520303033","7E82532000000000000"))s.line(f);
  assertEquals("0906",s.prompt());assertEquals("090A",s.prompt());
  s.line("7E81017490A0145434D");s.line("7E91017490A0154434D");
  s.line("7E821002D456E67696E");s.line("7E921002D5472616E73");
  s.line("7E82265436F6E74726F");s.line("7E9226D69734374726C");s.line("7E8236C000000000000");s.line("7E923000000AAAAAAAA");
  assertEquals("ATH0",s.prompt());s.line("OK");assertNull(s.prompt());
  assertEquals("WAUZZZ8U0FR000001",s.vin());assertEquals("identified",s.state());assertEquals("Q3",VehicleIdentitySession.decodeVin(s.vin()).get("model"));assertEquals("2015",VehicleIdentitySession.decodeVin(s.vin()).get("model_year"));
  assertEquals("04L016BH2916BEAK",s.modules().get("7E8").get("calibration_1"));
  assertEquals("CUWA",VehicleIdentitySession.matchPowertrain(s.vin(),s.modules()).get("engine_code"));
  assertEquals("DQ500 DSG",VehicleIdentitySession.matchPowertrain(s.vin(),s.modules()).get("transmission"));
  assertEquals("ECM-EngineControl",s.modules().get("7E8").get("name"));assertEquals("TCM-TransmisCtrl",s.modules().get("7E9").get("name"));s.reset();assertEquals("",s.vin());
 }
 @Test void calibrationSurvivesMissingVinFromPeugeotCapture(){
  VehicleIdentitySession s=new VehicleIdentitySession();
  assertEquals("ATH1",s.begin(Set.of(0x7e8)));s.line("OK");assertEquals("0900",s.prompt());
  s.line("NO DATA");assertEquals("0902",s.prompt());s.line("NO DATA");assertEquals("0904",s.prompt());
  for(String frame:List.of("7E81013490401393639","7E82131333139373939","7E82200000000000000"))s.line(frame);
  assertEquals("0906",s.prompt());s.line("NO DATA");assertEquals("090A",s.prompt());s.line("NO DATA");
  assertEquals("ATH0",s.prompt());s.line("OK");assertNull(s.prompt());
  assertEquals("partial",s.state());assertEquals("",s.vin());
  assertEquals("9691319799",s.modules().get("7E8").get("calibration_1"));
  assertTrue(VehicleIdentitySession.matchesPeugeotFieldCalibration(s.vin(),s.modules()));
  assertFalse(VehicleIdentitySession.matchesPeugeotFieldCalibration("WAUZZZ8U0FR000001",s.modules()));
 }
 @Test void truncatedAndOutOfOrderFramesRejected(){
  assertTrue(VehicleIdentitySession.assemble(List.of("7E81014490201574155","7E82252303030303031"),2).isEmpty());
 }
 @Test void unknownPlatformNotInvented(){assertFalse(VehicleIdentitySession.decodeVin("WAUZZZAA0FR000001").containsKey("model"));}
 @Test void unsupportedTransport(){VehicleIdentitySession s=new VehicleIdentitySession();assertNull(s.begin(Set.of(0x10)));assertEquals("unsupported_transport",s.state());}
 @Test void q3CalibrationMatchIsExactAndDoesNotClaimActiveProfile(){
  Map<String,Map<String,String>> modules=Map.of(
   "7E8",Map.of("calibration_1","04L016BH2916BEAK"),
   "7E9",Map.of("calibration_1","0BH300012K  4704"));
  var m=VehicleIdentitySession.matchPowertrain("WAUZZZ8U0FR000001",modules);
  assertEquals("CUWA",m.get("engine_code"));assertEquals("Bosch EDC17C64",m.get("ecu_model"));
  assertEquals("DQ500 DSG",m.get("transmission"));assertFalse(m.containsKey("profile_id"));
  assertTrue(VehicleIdentitySession.matchPowertrain("VF3ZZZ8U0FR000001",modules).isEmpty());
  assertTrue(VehicleIdentitySession.matchPowertrain("WAUZZZ8U0FR000001",Map.of("7E8",Map.of("calibration_1","04L016BH0000BEAK"))).isEmpty());
  assertTrue(VehicleIdentitySession.matchPowertrain("WAUZZZ8U0FR000001",Map.of("7E9",modules.get("7E8"))).isEmpty());
 }
}
