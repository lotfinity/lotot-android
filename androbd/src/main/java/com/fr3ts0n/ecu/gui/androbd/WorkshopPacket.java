package com.fr3ts0n.ecu.gui.androbd;
import org.json.*;
import java.util.*;
/** A small, explicit telemetry contract; no arbitrary log or identifier fields. */
final class WorkshopPacket {
 static final Set<String> PROFILES=Set.of("generic_obd","audi_q3_cuwa","peugeot_208_edc17c10_br2");
 static final Set<String> ISSUES=Set.of("wrong_value","missing_sensor","connection","profile","other");
 static boolean key(String s){return s!=null&&s.matches("[A-Za-z0-9_.:-]{1,80}")&&!s.matches("(?i).*?(vin|serial|imei|imsi|latitude|longitude|location|registration|owner|customer|phone|gps|plate).*")&&!s.matches("(?i)[A-HJ-NPR-Z0-9]{17}");}
 static boolean unit(String s){return s!=null&&s.length()<=24&&s.matches("[A-Za-z0-9°µμΩ%/· .^³²-]*")&&!s.matches("(?i).*(vin|gps|plate|phone|owner|customer).*");}
 static boolean uuid(String s){return s!=null&&s.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}");}
 static boolean containsOnly(JSONObject o,Set<String> allowed){for(Iterator<String> i=o.keys();i.hasNext();)if(!allowed.contains(i.next()))return false;return true;}
 static JSONObject parse(String raw,long now)throws Exception {
  if(raw==null||raw.length()>60000)throw new IllegalArgumentException("size");
  JSONObject p=new JSONObject(raw);
  if(!containsOnly(p,Set.of("schema","session","event","observed_at","profile","profile_relation","source","connection","readings","scan","issue","catalog_profile","catalog_fitment"))||!"lototi.workshop.telemetry.v1".equals(p.getString("schema"))||!uuid(p.getString("session"))||!PROFILES.contains(p.getString("profile")))throw new IllegalArgumentException("schema");
  if(p.has("catalog_profile")||p.has("catalog_fitment")){if(!(p.opt("catalog_profile") instanceof String)||!(p.opt("catalog_fitment") instanceof String)||!WorkshopCatalogSelection.syntax(p.optString("catalog_profile"),p.optString("catalog_fitment")))throw new IllegalArgumentException("catalog reference");}
  String event=p.getString("event"),issue=p.getString("issue");
  if(!Set.of("start","sample","end","issue").contains(event)||("issue".equals(event)?!ISSUES.contains(issue):!issue.isEmpty()))throw new IllegalArgumentException("event");
  long observed=p.getLong("observed_at");if(observed>now+3000||observed<now-30000)throw new IllegalArgumentException("time");
  if(!Set.of("generic","waiting","matched","candidate","mismatch").contains(p.getString("profile_relation"))||!Set.of("simulation","direct_adapter","network_unverified","offline").contains(p.getString("source"))||!Set.of("live","connecting","offline").contains(p.getString("connection")))throw new IllegalArgumentException("source");
  JSONArray a=p.getJSONArray("readings");if(a.length()>250||(!"sample".equals(event)&&a.length()!=0)||("sample".equals(event)&&(!"live".equals(p.getString("connection"))||a.length()==0)))throw new IllegalArgumentException("readings");
  Set<String> seen=new HashSet<>();for(int i=0;i<a.length();i++){
   JSONObject r=a.getJSONObject(i);String id=r.getString("id"),source=r.getString("source");Object v=r.get("value");long ts=r.getLong("observed_at");
   if(!containsOnly(r,Set.of("id","source","value","unit","observed_at","module","formula_status"))||!key(id)||!Set.of("standard","enhanced").contains(source)||!(v instanceof Number)||(!Double.isFinite(((Number)v).doubleValue())||Math.abs(((Number)v).doubleValue())>=1e15)||!unit(r.getString("unit"))||ts<observed-18000||ts>observed+2000||!seen.add(source+":"+id))throw new IllegalArgumentException("reading");
   if("enhanced".equals(source)){if(!"candidate_not_validated".equals(r.optString("formula_status"))||(r.has("module")&&!key(r.getString("module"))))throw new IllegalArgumentException("enhanced");}
   else if(r.has("formula_status")||r.has("module"))throw new IllegalArgumentException("standard");
  }
  JSONObject s=p.getJSONObject("scan");String state=s.getString("state");JSONArray codes=s.getJSONArray("codes");
  if(!containsOnly(s,Set.of("state","codes"))||!Set.of("not_observed","observed_ready","observed_incomplete").contains(state)||codes.length()>100||(!"observed_ready".equals(state)&&codes.length()!=0))throw new IllegalArgumentException("scan");
  for(int i=0;i<codes.length();i++)if(!codes.getString(i).matches("[PBCU][0-9A-F]{4}"))throw new IllegalArgumentException("DTC");
  return p;
 }
}
