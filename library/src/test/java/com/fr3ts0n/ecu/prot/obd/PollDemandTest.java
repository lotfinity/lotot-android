package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class PollDemandTest {
 @Test void scopeUnionAndExpiry(){
  PollDemand d=new PollDemand(); Set<Integer> supported=Set.of(1,5,12,13,16,42,66,94);
  assertEquals(supported,d.effective(supported,0));
  assertTrue(d.setView(Set.of(16),supported));
  String token=d.grant(List.of("fuel_rate"),supported,100);
  assertNotNull(token);assertTrue(d.active(token,101));
  assertEquals(Set.of(1,5,12,13,16,66,94),d.effective(supported,101));
  assertEquals(Set.of(94),d.priority(101));
  assertFalse(d.active(token,30100));assertFalse(d.effective(supported,30100).contains(94));
 }
 @Test void refusesUnsupportedAndRawCommands(){
  PollDemand d=new PollDemand(); Set<Integer> s=Set.of(12);
  assertNull(d.grant(List.of("22F190"),s,1));assertNull(d.grant(List.of("maf"),s,1));
  assertNull(d.grant(List.of("rpm","rpm"),s,1));assertFalse(d.setView(Set.of(255),s));
  String t=d.grant(List.of("rpm"),s,1);assertNotNull(t);
  assertNull(d.grant(List.of("rpm"),s,2));d.reset();assertFalse(d.active(t,3));assertEquals(1,d.generation());
 }
 @Test void revokeKeepsIndependentView(){
  PollDemand d=new PollDemand();Set<Integer>s=Set.of(12,16,94,99);
  d.setView(Set.of(16),s);String t=d.grant(List.of("fuel_rate"),s,1);
  d.revoke();assertFalse(d.active(t,2));assertEquals(Set.of(12,16),d.effective(s,2));
 }
 @Test void safetyLeasePreservesUserViewAndRejectsStaleRelease(){
  PollDemand d=new PollDemand();Set<Integer>s=Set.of(1,5,12,13,16,66,94);
  assertTrue(d.setView(Set.of(16),s));
  String first=d.grant(List.of("rpm","speed"),s,100);
  assertNotNull(first);assertEquals(Set.of(12,13),d.priority(101));
  assertEquals(Set.of(1,5,12,13,16,66),d.effective(s,101));
  assertTrue(d.release(first,102));
  String second=d.grant(List.of("rpm","speed"),s,103);
  assertNotNull(second);assertFalse(d.release(first,104));assertTrue(d.active(second,104));
  assertTrue(d.release(second,105));assertEquals(Set.of(1,5,12,13,16,66),d.effective(s,106));
  assertTrue(d.setView(Set.of(),s));assertEquals(s,d.effective(s,107));
 }
}
