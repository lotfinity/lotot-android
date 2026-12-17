package com.fr3ts0n.ecu.prot.obd;
import java.lang.reflect.Field;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EcuFilterRaceTest {
 @SuppressWarnings("unchecked")
 @Test void lateSelectionPreservesMaskAndRediscoversAfterBothAcks() throws Exception {
  ElmProt e=new ElmProt();List<String> tx=new ArrayList<>();
  e.addTelegramWriter(new com.fr3ts0n.prot.TelegramWriter(){
   public int writeTelegram(char[] b){tx.add(new String(b));return b.length;}
   public int writeTelegram(char[] b,int t,Object id){return writeTelegram(b);}
  });
  try {
   e.reset();e.setService(ObdProt.OBD_SVC_DATA);
   Field f=ElmProt.class.getDeclaredField("ecuAddresses");f.setAccessible(true);
   ((Set<Integer>)f.get(e)).addAll(Set.of(0x7e8,0x7e9));
   e.sendTelegram("0100".toCharArray());
   e.handleTelegram("4100983BA013".toCharArray());
   e.setEcuAddress(0x7e8);
   e.handleTelegram("410098180001".toCharArray());
   e.handleTelegram(">".toCharArray());
   assertTrue(e.supportedLivePids().containsAll(Set.of(0x0b,0x10)));
   assertEquals("ATCRA7E8",tx.get(tx.size()-1));
   e.handleTelegram("OK".toCharArray());e.handleTelegram(">".toCharArray());
   assertEquals("ATH0",tx.get(tx.size()-1));
   e.handleTelegram("OK".toCharArray());e.handleTelegram(">".toCharArray());
   assertEquals("0100",tx.get(tx.size()-1));
   e.handleTelegram("4100983BA013".toCharArray());e.handleTelegram(">".toCharArray());
   assertEquals("0120",tx.get(tx.size()-1));
   e.handleTelegram("NODATA".toCharArray());e.handleTelegram(">".toCharArray());
   assertTrue(e.supportedLivePids().containsAll(Set.of(0x0b,0x10)));
   assertFalse(tx.get(tx.size()-1).startsWith("ATSP"));
  } finally {e.reset();}
 }
}
