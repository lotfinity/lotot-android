package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
/** Exact Q3 8U review exclusions. No live request or trusted reading from a
 * disputed contract, including a previously staged or local profile row. */
public final class AudiReviewPolicy {
 private AudiReviewPolicy(){}
 public static String holdReason(int address,int did){
  if(address==0x7E0)return switch(did){
   case 0x1057->"Conflicting boost encoding and scale";
   case 0x1156->"Regeneration distance scale unresolved";
   case 0x15AA->"Selected gear response layout unresolved";
   case 0x1626->"Observed temperature sentinel unresolved";
   default->"";};
  if(address==0x7E1)return switch(did){
   case 0x101A->"Odometer response layout unresolved";
   case 0x2104->"ATF variant / DQ500 applicability unresolved";
   default->"";};
  return "";
 }
 public static boolean held(int address,int did){return !holdReason(address,did).isEmpty();}
 public static boolean held(AudiReadSession.Definition d){return held(d.address(),d.did());}
 public static String unitStatus(AudiReadSession.Definition d){
  if(!d.unit().isBlank())return "specified";
  if(d.address()==0x7E0&&Set.of(0x100D,0x10E3,0x115C,0x11C1).contains(d.did()))return "scalar";
  return "unconfirmed";
 }
}
