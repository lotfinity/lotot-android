package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
/** Strict ELM CAN frame assembly, addressed and length checked. */
final class AddressedIsoTp {
 static byte[] assemble(int responder,List<String> lines){
  java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
  int expected=-1,seq=1;
  for(String line:lines){
   String s=line.replaceAll("\\s+","").toUpperCase(Locale.ROOT);
   if(!s.matches(String.format(Locale.ROOT,"%03X",responder)+"[0-9A-F]{2,16}")||s.length()%2!=1)return null;
   byte[] b=new byte[(s.length()-3)/2];
   for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(3+2*i,5+2*i),16);
   int type=(b[0]&255)>>4,off;
   if(expected<0){
    if(type==0){expected=b[0]&15;off=1;if(expected<1||expected>b.length-1)return null;}
    else if(type==1&&b.length==8){expected=((b[0]&15)<<8)|(b[1]&255);off=2;if(expected<8||expected>512)return null;}
    else return null;
   }else{
    if(out.size()>=expected||type!=2||(b[0]&15)!=(seq++&15))return null;off=1;
   }
   int n=Math.min(b.length-off,expected-out.size());
   if(n<=0||out.size()+n<expected&&b.length!=8)return null;
   out.write(b,off,n);
  }
  return expected>0&&out.size()==expected?out.toByteArray():null;
 }

}
