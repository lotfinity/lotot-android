package com.fr3ts0n.ecu.gui.androbd;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.List;
public class BetaActionPolicyTest {
 @Test public void sourceAndActionScope(){
  assertTrue(BetaActionPolicy.labSource("dataset_replay"));assertTrue(BetaActionPolicy.labSource("emulator"));
  assertFalse(BetaActionPolicy.labSource("obd_session"));assertFalse(BetaActionPolicy.labSource("demo"));
  assertTrue(BetaActionPolicy.action("poll",List.of("rpm","speed"),20));
  assertFalse(BetaActionPolicy.action("poll",List.of("rpm","rpm"),5));
  assertFalse(BetaActionPolicy.action("poll",List.of("raw"),5));
  assertFalse(BetaActionPolicy.action("poll",List.of("rpm"),21));
  assertTrue(BetaActionPolicy.action("scan",List.of(),45));
  assertFalse(BetaActionPolicy.action("scan",List.of("rpm"),45));assertFalse(BetaActionPolicy.action("erase",List.of(),45));
 }
 @Test public void privatePilotPhysicalScanOnly(){
  assertTrue(BetaActionPolicy.physicalSource(true,"classic","obd_session"));
  assertTrue(BetaActionPolicy.physicalSource(true,"ble","obd_session"));
  assertTrue(BetaActionPolicy.physicalSource(true,"classic","unknown")); // Mode 09 is not required for generic OBD scan.
  assertFalse(BetaActionPolicy.physicalSource(true,"network","unknown"));
  assertFalse(BetaActionPolicy.physicalSource(false,"classic","obd_session"));
  assertFalse(BetaActionPolicy.physicalSource(true,"network","obd_session"));
  assertFalse(BetaActionPolicy.physicalSource(true,"classic","emulator"));
  assertTrue(BetaActionPolicy.actionForSource("obd_session","scan",List.of(),45));
  assertFalse(BetaActionPolicy.actionForSource("obd_session","poll",List.of("rpm"),2));
  assertFalse(BetaActionPolicy.actionForSource("obd_session","erase",List.of(),45));
  assertFalse(BetaActionPolicy.actionForSource("unknown","scan",List.of(),45));
 }
 @Test public void freshnessAndStationary(){
  assertTrue(BetaActionPolicy.stationary(10000,9000,0,9500,812));
  assertFalse(BetaActionPolicy.stationary(10000,9000,1,9500,812));
  assertFalse(BetaActionPolicy.stationary(10000,6000,0,9500,812));
  assertFalse(BetaActionPolicy.stationary(10000,9000,0,9500,Double.NaN));
  assertFalse(BetaActionPolicy.stationary(10000,9000,0,9500,2500));
  assertFalse(BetaActionPolicy.valueValid("rpm",99999));assertFalse(BetaActionPolicy.valueValid("speed",-1));
  assertTrue(BetaActionPolicy.valueValid("coolant",-20));assertFalse(BetaActionPolicy.valueValid("unknown",0));
 }
 @Test public void grantMatchesExactConsent(){
  String id="a".repeat(32),grant="a".repeat(43),s="fixture:1";
  assertTrue(BetaActionPolicy.sameGrant(id,s,"poll",List.of("rpm"),2,"dataset_replay",id,s,"poll",List.of("rpm"),2,"dataset_replay",grant,10000,22000,11000));
  assertFalse(BetaActionPolicy.sameGrant(id,s,"poll",List.of("rpm"),2,"dataset_replay",id,"other","poll",List.of("rpm"),2,"dataset_replay",grant,10000,22000,11000));
  assertFalse(BetaActionPolicy.sameGrant(id,s,"poll",List.of("rpm"),2,"dataset_replay",id,s,"poll",List.of("speed"),2,"dataset_replay",grant,10000,22000,11000));
  assertFalse(BetaActionPolicy.sameGrant(id,s,"poll",List.of("rpm"),2,"dataset_replay",id,s,"poll",List.of("rpm"),2,"dataset_replay",grant,10000,22000,23000));
 }
}
