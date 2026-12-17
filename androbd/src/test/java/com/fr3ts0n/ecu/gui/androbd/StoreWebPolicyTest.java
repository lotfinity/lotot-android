package com.fr3ts0n.ecu.gui.androbd;
import org.junit.Test;
import static org.junit.Assert.*;
public class StoreWebPolicyTest {
 @Test public void documentAndLocalAssets() {
  assertTrue(StoreWebPolicy.isDocument(StoreWebPolicy.DOCUMENT));
  assertFalse(StoreWebPolicy.isDocument(StoreWebPolicy.DOCUMENT+"?x=1"));
  assertEquals("lotot/lotot.js",StoreWebPolicy.assetPath(StoreWebPolicy.ORIGIN+"/lotot/lotot.js"));
  for(String s:new String[]{"/lotot/../secret.json","/lotot/%2e%2e/secret.json","/lotot//lotot.js","/lotot/lotot.js?x=1","/lotot/no_backup/ota-token"})assertNull(StoreWebPolicy.assetPath(StoreWebPolicy.ORIGIN+s));
  assertNull(StoreWebPolicy.assetPath("https://appassets.androidplatform.net.example/lotot/lotot.js"));
  assertNull(StoreWebPolicy.assetPath("file:///android_asset/lotot/index.html"));
 }
 @Test public void allowOnlyMapResources() {
  assertTrue(StoreWebPolicy.isNetworkResource("https://tile.openstreetmap.org/15/10/20.png"));
  assertTrue(StoreWebPolicy.isNetworkResource("https://photon.komoot.io/api/?q=Paris"));
  assertTrue(StoreWebPolicy.isNetworkResource("https://router.project-osrm.org/route/v1/driving/1,2;3,4"));
  for(String url:new String[]{"http://tile.openstreetmap.org/1/2/3.png","https://tile.openstreetmap.org/a.js","https://photon.komoot.io.evil.example/api/","https://user@photon.komoot.io/api/","https://photon.komoot.io:8443/api/","https://example.com/x.js"})assertFalse(StoreWebPolicy.isNetworkResource(url));
 }
 @Test public void externalLinksAndCsp() {
  assertTrue(StoreWebPolicy.isExternalLink("https://www.openstreetmap.org/copyright"));
  assertFalse(StoreWebPolicy.isExternalLink(StoreWebPolicy.DOCUMENT));
  assertFalse(StoreWebPolicy.isExternalLink("intent://foo"));
  assertFalse(StoreWebPolicy.isExternalLink("javascript:alert(1)"));
  assertTrue(StoreWebPolicy.CSP.contains("script-src 'self'"));
  assertTrue(StoreWebPolicy.CSP.contains("frame-src 'none'"));
  assertTrue(StoreWebPolicy.CSP.contains("object-src 'none'"));
  assertTrue(StoreWebPolicy.CSP.contains("form-action 'none'"));
 }
}
