package com.fr3ts0n.ecu.prot.obd;
import java.util.Locale;
/** Restore the generic 11-bit CAN receive selection after an exclusive read. */
final class ElmCanRestore {
 private final int baseline;
 private boolean triedAutomaticFallback;
 ElmCanRestore(int baseline) {
  if(baseline!=0&&(baseline<0x700||baseline>0x7ff))throw new IllegalArgumentException("11-bit OBD address required");
  this.baseline=baseline;
 }
 String initial(){return baseline==0?"ATCRA":String.format(Locale.ROOT,"ATCRA%03X",baseline);}
 String fallback(){if(baseline!=0||triedAutomaticFallback)return null;triedAutomaticFallback=true;return "ATAR";}
 static boolean supportedBaseline(int address){return address==0||(address>=0x700&&address<=0x7ff);}
}
