package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
import java.io.*;
/** Desktop adapter to the actual Android-shared profile loader, ISO-TP and decoder. No socket code. */
public final class LabCore {
 public static void main(String[] args)throws Exception{
  if(args.length==1)DiagnosticProfile.configureDirectory(new File(args[0]));
  var in=new BufferedReader(new InputStreamReader(System.in));
  String line;
  while((line=in.readLine())!=null){
   try{
    String[] a=line.split("\\t",-1);
    int h=Integer.parseInt(a[0],16),did=Integer.parseInt(a[1],16);
    if(h!=0x7E0&&h!=0x7E1&&!UdsModuleRegistry.modules().containsKey(h))throw new IllegalArgumentException("header");
    var lines=Arrays.asList(a[2].split(" +"));
    byte[] p=AddressedIsoTp.assemble(UdsModuleRegistry.responder(h),lines);
    String kind="invalid_or_no_data",raw="",v="",key="";
    var d=Arrays.stream(AudiReadSession.DEFS).filter(x->x.address()==h&&x.did()==did).findFirst().orElse(null);
    if(p!=null&&p.length>=3&&(p[0]&255)==0x7f&&(p[1]&255)==0x22){kind="rejected_"+String.format("%02X",p[2]&255);}
    else if(p!=null&&p.length>=3&&(p[0]&255)==0x62&&(p[1]&255)==(did>>8)&&(p[2]&255)==(did&255)){
     raw=HexFormat.of().withUpperCase().formatHex(Arrays.copyOfRange(p,3,p.length));kind="responding_no_definition";
     if(a.length==8||a.length==10){
      int bytes=Integer.parseInt(a[3]);double scale=Double.parseDouble(a[4]),offset=Double.parseDouble(a[5]);
      if(bytes<1||bytes>6||!Double.isFinite(scale)||!Double.isFinite(offset))throw new IllegalArgumentException("formula");
      d=new AudiReadSession.Definition(h,did,"scratch","Scratch","",bytes,Boolean.parseBoolean(a[6]),scale,offset,Boolean.parseBoolean(a[7]),a.length==10?Integer.parseInt(a[8]):0,a.length==10?Integer.parseInt(a[9]):bytes);
     }
     if(d!=null){key=d.key();Double val=AudiReadSession.decode(d,lines);kind=val==null?(p.length!=d.bytes()+3?"length_mismatch":"decode_rejected"):"decoded_unverified";if(val!=null)v=val.toString();}
    }
    System.out.println(String.join("\t",kind,raw,v,key));
   }catch(Exception e){System.out.println("error\t\t\t");}
  }
 }
}
