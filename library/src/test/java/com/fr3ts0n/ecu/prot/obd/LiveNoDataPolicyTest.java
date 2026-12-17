package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LiveNoDataPolicyTest {
 @Test void isolatedMissingDoesNotRecover(){
  LiveNoDataPolicy p=new LiveNoDataPolicy();p.positive(12,1000);
  assertFalse(p.missing(0x8b,1100));assertTrue(p.recent(1100));
  assertFalse(p.due(0x8b,6099));assertTrue(p.due(0x8b,6100));assertTrue(p.due(12,1100));
  p.positive(13,2000);assertFalse(p.missing(0x8b,6200));assertFalse(p.due(0x8b,21199));
 }
 @Test void allSilenceBoundedRecovery(){
  LiveNoDataPolicy p=new LiveNoDataPolicy();p.positive(12,1000);
  assertFalse(p.missing(12,2000));assertFalse(p.missing(13,4000));
  assertTrue(p.missing(5,6000));assertFalse(p.recent(6000));
  assertFalse(p.missing(5,7000));assertTrue(p.missing(12,16000));
  p.positive(12,16001);assertTrue(p.recent(16002));assertTrue(p.due(12,16002));
 }
 @Test void startupAndReset(){
  LiveNoDataPolicy p=new LiveNoDataPolicy();
  assertFalse(p.missing(12,0));assertFalse(p.missing(13,3000));assertTrue(p.missing(5,5000));
  p.reset();assertTrue(p.due(12,1));assertFalse(p.recent(1));
 }
 @Test void discoveryAndOtherServicesExcluded(){
  for(String wire:new String[]{"0100","0120","0180","0902","03","221153","ATSP0","010C2"})assertEquals(-1,LiveNoDataPolicy.pid(wire));
  assertEquals(12,LiveNoDataPolicy.pid("010C1"));
  assertTrue(LiveNoDataPolicy.matchingPositive("010C1","410C0000"));
  assertFalse(LiveNoDataPolicy.matchingPositive("010C","410D00"));
  assertFalse(LiveNoDataPolicy.matchingPositive("010C","410C"));
 }
 @Test void criticalRetryAndSuccessClearOnlyItsOwnBackoff(){
  LiveNoDataPolicy p=new LiveNoDataPolicy();p.positive(5,0);
  p.missing(12,100);p.missing(0x8b,100);
  assertTrue(p.due(12,1100));assertFalse(p.due(0x8b,1100));
  p.positive(0x8b,200);assertTrue(p.due(0x8b,200));assertFalse(p.due(12,200));
 }
 @Test void actualElmPromptDoesNotSendProtocolReset(){
  ElmProt e=new ElmProt();
  java.util.List<String> tx=new java.util.ArrayList<>();
  e.addTelegramWriter(new com.fr3ts0n.prot.TelegramWriter(){
   public int writeTelegram(char[] b){tx.add(new String(b));return b.length;}
   public int writeTelegram(char[] b,int t,Object id){return writeTelegram(b);}
  });
  try{
   e.reset(); // isolate the shared AndrOBD command queue from other tests
   e.setService(ObdProt.OBD_SVC_DATA);
   e.handleTelegram("410008180000".toCharArray());
   e.sendTelegram("010C".toCharArray());
   e.handleTelegram("410C0000".toCharArray());e.handleTelegram(">".toCharArray());
   e.sendTelegram("018B".toCharArray());tx.clear();
   e.handleTelegram("NODATA".toCharArray());e.handleTelegram(">".toCharArray());
   assertFalse(tx.stream().anyMatch(x->x.startsWith("ATSP")),tx.toString());
   assertEquals(ElmProt.STAT.CONNECTED,e.getStatus());
   assertTrue(tx.stream().anyMatch(x->x.startsWith("01")),tx.toString());
   tx.clear();e.sendTelegram("010C".toCharArray());
   e.handleTelegram("CANERROR".toCharArray());e.handleTelegram(">".toCharArray());
   assertEquals(ElmProt.STAT.DISCONNECTED,e.getStatus());
   assertTrue(tx.stream().anyMatch(x->x.startsWith("ATPC")),tx.toString());
  }finally{e.reset();}
 }
}
