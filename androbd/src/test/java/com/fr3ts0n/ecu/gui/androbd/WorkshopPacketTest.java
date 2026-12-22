package com.fr3ts0n.ecu.gui.androbd;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class WorkshopPacketTest {
 private final long now=System.currentTimeMillis();
 private JSONObject sample() throws Exception {
  return new JSONObject().put("schema","lototi.workshop.telemetry.v1").put("session","12345678-1234-1234-1234-123456789abc").put("event","sample").put("observed_at",now).put("profile","audi_q3_cuwa").put("profile_relation","matched").put("source","simulation").put("connection","live").put("issue","").put("readings",new JSONArray().put(new JSONObject().put("id","RPM").put("source","standard").put("value",850).put("unit","rpm").put("observed_at",now))).put("scan",new JSONObject().put("state","not_observed").put("codes",new JSONArray()));
 }
 private void rejected(JSONObject o)throws Exception{try{WorkshopPacket.parse(o.toString(),now);fail("unexpected acceptance");}catch(IllegalArgumentException expected){}}
 @Test public void acceptsFreshAndAnonymous()throws Exception{assertEquals("simulation",WorkshopPacket.parse(sample().toString(),now).getString("source"));}
 @Test public void rejectsIdentifiersAndStale()throws Exception{rejected(sample().put("vin","WAUZZZ12345678901"));JSONObject stale=sample();stale.getJSONArray("readings").getJSONObject(0).put("observed_at",now-20000);rejected(stale);JSONObject gps=sample();gps.getJSONArray("readings").getJSONObject(0).put("id","gps_lat");rejected(gps);}
 @Test public void rejectsFalseEnhancedVerification()throws Exception{JSONObject p=sample();p.getJSONArray("readings").getJSONObject(0).put("source","enhanced").put("formula_status","verified");rejected(p);}
 @Test public void catalogReferenceRequiresPair()throws Exception{JSONObject p=sample().put("catalog_profile","1:88").put("catalog_fitment","1944");assertEquals("1944",WorkshopPacket.parse(p.toString(),now).getString("catalog_fitment"));rejected(sample().put("catalog_profile","1:88"));rejected(sample().put("catalog_profile","1:88").put("catalog_fitment","VIN123"));}
}
