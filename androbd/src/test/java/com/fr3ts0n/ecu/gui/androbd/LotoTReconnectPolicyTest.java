package com.fr3ts0n.ecu.gui.androbd;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
public class LotoTReconnectPolicyTest {
 @Test public void retryBackoffIsBounded() {
  assertEquals(2000L,LotoTReconnectPolicy.delayMs(0));
  assertEquals(4000L,LotoTReconnectPolicy.delayMs(1));
  assertEquals(8000L,LotoTReconnectPolicy.delayMs(2));
  assertEquals(16000L,LotoTReconnectPolicy.delayMs(3));
  assertEquals(30000L,LotoTReconnectPolicy.delayMs(4));
  assertEquals(30000L,LotoTReconnectPolicy.delayMs(100));
 }
}
