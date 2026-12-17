package com.fr3ts0n.ecu.prot.obd;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Only short, observed single-response live PIDs. Never limit discovery or identity. */
final class LiveResponseLimit {
 // Explicit standard single-frame values; never identity, DTC, discovery or proprietary DID.
 private static final Map<String,Integer> LENGTHS=Map.of(
  "0104",1,"0105",1,"010B",1,"010C",2,"010D",1,
  "010F",1,"0110",2,"0111",1,"0142",2,"015E",2);
 private static final Set<String> FAST=LENGTHS.keySet();
 static boolean isCandidate(String wire){return wire!=null&&(wire.length()==4&&FAST.contains(wire)||wire.length()==5&&wire.endsWith("1")&&FAST.contains(wire.substring(0,4)));}
 private final Map<String,Integer> observations=new HashMap<>(), uses=new HashMap<>();
 private final Map<Integer,Long> masks=new HashMap<>();
 private boolean disabled;
 void reset(){observations.clear();uses.clear();masks.clear();disabled=false;}
 void invalidate(){observations.clear();uses.clear();}
 void discovery(String line){
  if(line.matches("(?i)7E[89]064100[0-9a-f]{8}"))
   masks.merge(Integer.parseInt(line.substring(0,3),16),Long.parseLong(line.substring(9),16),(a,b)->a|b);
 }
 boolean safeTopology(Set<Integer> addresses,int selected){
  // No assumptions about unobserved secondary ECU support.
  return selected==0 && addresses.equals(Set.of(0x7e8,0x7e9)) &&
      masks.containsKey(0x7e8) && Long.valueOf(0).equals(masks.get(0x7e9))
      || selected==0 && addresses.equals(Set.of(0x7e8)) && masks.containsKey(0x7e8);
 }
 String command(String plain,boolean eligible){
  if(disabled||!eligible||!FAST.contains(plain)||observations.getOrDefault(plain,0)<3)return plain;
  // Recheck unrestricted responses every 16 requests.
  int count=uses.merge(plain,1,Integer::sum);
  return count%16==0?plain:plain+"1";
 }
 boolean observe(String wire,int positive,int other){
  String plain=wire.length()==5?wire.substring(0,4):wire;
  if(!FAST.contains(plain))return false;
  boolean limited=wire.length()==5;
  if(positive==1&&other==0){
   if(!limited)observations.merge(plain,1,(a,b)->Math.min(3,a+b));
   return false;
  }
  observations.remove(plain);uses.remove(plain);
  // A single failed response must not discard unrelated learned measurements.
  // Multiple responders invalidate the topology assumption for the whole session.
  if(positive>1)disabled=true;
  if(limited)return true;
  return false;
 }
 static boolean positive(String wire,String line){
  String p=wire.length()>=4?wire.substring(2,4):"";
  Integer bytes=LENGTHS.get("01"+p);
  return bytes!=null&&line.matches("(?i)41"+p+"[0-9a-f]{"+(bytes*2)+"}");
 }
}
