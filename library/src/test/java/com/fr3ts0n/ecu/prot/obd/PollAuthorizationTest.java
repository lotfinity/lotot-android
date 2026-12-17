package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class PollAuthorizationTest {
 @Test void consentAndOneUse(){
  PollAuthorization a=new PollAuthorization();
  assertTrue(a.offer("s",List.of("rpm","map"),7,0));
  assertNull(a.proposal("wrong",7,1));assertNull(a.proposal("s",8,1));
  var p=a.proposal("s",7,1);assertNotNull(p);
  var g=a.approve(p,7,2);assertNotNull(g);assertNull(a.approve(p,7,3));
  assertNull(a.claim(g.token(),List.of("rpm","speed"),7,3));
  assertNull(a.claim(g.token(),g.ids(),8,3));
  assertNotNull(a.claim(g.token(),g.ids(),7,3));assertNull(a.claim(g.token(),g.ids(),7,4));
 }
 @Test void expiryAndRevocation(){
  PollAuthorization a=new PollAuthorization();
  assertFalse(a.offer("s",List.of("2201"),0,0));
  assertTrue(a.offer("s",List.of("rpm"),1,0));
  assertNull(a.proposal("s",1,120000));
  var g=a.approve(a.proposal("s",1,1),1,2);assertNull(a.claim(g.token(),g.ids(),1,150002));
  a.clear();assertNull(a.claim(g.token(),g.ids(),1,3));
 }
}
