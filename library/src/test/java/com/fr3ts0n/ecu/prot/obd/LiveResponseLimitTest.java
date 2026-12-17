package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;
class LiveResponseLimitTest {
 @Test void topologyNeedsActualDiscovery(){
  var l=new LiveResponseLimit();
  assertFalse(l.safeTopology(Set.of(0x7e8,0x7e9),0));
  l.discovery("7E80641009E3B8003");l.discovery("7E906410000000000");
  assertTrue(l.safeTopology(Set.of(0x7e8,0x7e9),0));
  assertFalse(l.safeTopology(Set.of(0x7e8,0x7e9,0x7ea),0));
  l.discovery("7E906410000100000");
  assertFalse(l.safeTopology(Set.of(0x7e8,0x7e9),0));
 }
 @Test void learnsRechecksAndFallsBack(){
  var l=new LiveResponseLimit();
  for(int i=0;i<3;i++){assertEquals("010C",l.command("010C",true));assertFalse(l.observe("010C",1,0));}
  assertEquals("010C",l.command("010C",false));
  assertEquals("0100",l.command("0100",true));assertEquals("0902",l.command("0902",true));
  for(int i=0;i<15;i++)assertEquals("010C1",l.command("010C",true));
  assertEquals("010C",l.command("010C",true));
  assertTrue(l.observe("010C1",0,1));assertEquals("010C",l.command("010C",true));
  l.reset();assertEquals("010C",l.command("010C",true));
 }
 @Test void exactResponseLengths(){
  assertTrue(LiveResponseLimit.positive("010C1","410C0D48"));
  assertTrue(LiveResponseLimit.positive("010D","410D03"));
  assertFalse(LiveResponseLimit.positive("010C","410D03"));
  assertFalse(LiveResponseLimit.positive("010C","410C0D4800"));
  assertFalse(LiveResponseLimit.positive("010C","NO DATA"));
 }
 @Test void singleFailureKeepsOtherLearnedPids(){
  var l=new LiveResponseLimit();
  for(int i=0;i<3;i++){l.observe("010C",1,0);l.observe("010D",1,0);l.observe("0105",1,0);}
  assertEquals("01051",l.command("0105",true));
  assertTrue(l.observe("010C1",0,1));
  assertEquals("010C",l.command("010C",true));assertEquals("010D1",l.command("010D",true));
  for(int i=0;i<3;i++)l.observe("010C",1,0);
  assertEquals("010C1",l.command("010C",true));
  l.observe("010C",2,0);assertEquals("010D",l.command("010D",true));
  assertTrue(LiveResponseLimit.positive("01051","41057B"));
  assertTrue(LiveResponseLimit.positive("01421","414235E8"));
  assertFalse(LiveResponseLimit.positive("01051","41057B00"));
  assertFalse(LiveResponseLimit.isCandidate("0902"));
 }
}
