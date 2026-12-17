package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MultiEcuDiscoveryTest {
 @Test void audiBothOrdersPreserveMafAndAllCapabilities(){
  for(boolean reversed:new boolean[]{false,true}){
   String a="4100983BA013",b="410098180001";
   long m=ElmProt.mergeDiscoveryMask(0,0,reversed?b:a);
   m=ElmProt.mergeDiscoveryMask(m,0,reversed?a:b);
   assertEquals(0x983BA013L,m);
   assertNotEquals(0,m & (1L<<(32-0x10)));
   assertNotEquals(0,m & (1L<<(32-0x0B)));
  }
 }
 @Test void laterBlocksAndInvalidReplies(){
  long m=ElmProt.mergeDiscoveryMask(0,0x20,"4120A001B001");
  assertEquals(0xA001B001L,ElmProt.mergeDiscoveryMask(m,0x20,"412000000001"));
  assertEquals(m,ElmProt.mergeDiscoveryMask(m,0x20,"NO DATA"));
  assertEquals(m,ElmProt.mergeDiscoveryMask(m,0x20,"4100FFFFFFFF"));
  assertEquals(m,ElmProt.mergeDiscoveryMask(m,0x20,"4120FF"));
 }
}
