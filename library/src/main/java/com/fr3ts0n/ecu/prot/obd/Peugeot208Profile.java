package com.fr3ts0n.ecu.prot.obd;
import java.util.*;
/** Read-only subset of PSA-RE (Apache-2.0), commit 67f7581e7622410efdbb29c7eda3b86982b9b450.
 * Full provenance and original definitions: docs/vehicle-profiles/peugeot-208-2014-edc17c10-br2.
 * Bit positions refer to payload AFTER positive response service and LID. */
public final class Peugeot208Profile {
 public static final class Field {
  final String key,label,unit; final int start,width; final double factor,offset; final boolean signed; final boolean candidate; final String[][] values;
  Field(String k,String l,String u,int s,int w,double f,double o,boolean si,String[][] v){this(k,l,u,s,w,f,o,si,v,false);} Field(String k,String l,String u,int s,int w,double f,double o,boolean si,String[][] v,boolean c){key=k;label=l;unit=u;start=s;width=w;factor=f;offset=o;signed=si;values=v;candidate=c;}
  Object decode(byte[] b){long raw=DiagnosticProfile.bits(b,start,width,false);
   if(values.length>0){for(String[] v:values)if(Long.toString(raw).equals(v[0]))return v[1];return null;}
   return DiagnosticProfile.scaled(raw,width,signed,factor,offset);
  }
 }
 public static final class Record {public final int lid,length; final Field[] fields; Record(int i,int l,Field[] f){lid=i;length=l;fields=f;}}
 public static final class Reading {public final String key,label,unit;public final Object value;public final int lid;public final long time;
  Reading(int lid,Field f,Object v,long t){this(lid,f,v,t,false);} Reading(int lid,Field f,Object v,long t,boolean calibrated){this.lid=lid;key=f.key;label=calibrated?DiagnosticProfile.signedPeugeotFieldLabel(lid,f.key,f.label):f.label;unit=f.unit;value=v;time=t;}
 }
 public static final Record[] RECORDS=loadRecords();
 private static Record[] loadRecords(){
  if(DiagnosticProfile.hasLocal("peugeot-edc17c10.profile.tsv"))try{
   Record[] rows=loadRecords(true);DiagnosticProfile.markLocal("peugeot-edc17c10.profile.tsv");return rows;
  }catch(RuntimeException invalid){java.util.logging.Logger.getLogger("Peugeot208Profile").warning("Rejected local profile; using bundled definitions");}
  return loadRecords(false);
 }
 private static Record[] loadRecords(boolean external){
  Map<Integer,List<Field>> groups=new LinkedHashMap<>();Map<Integer,Integer> lengths=new HashMap<>();Set<String> keys=new HashSet<>();
  for(String[] a:DiagnosticProfile.read("peugeot-edc17c10.profile.tsv",12,external)){
   int lid=DiagnosticProfile.hex(a[0]),length=DiagnosticProfile.integer(a[1]),start=DiagnosticProfile.integer(a[5]),width=DiagnosticProfile.integer(a[6]);
   boolean candidate=DiagnosticProfile.bool(a[10]);
   if(external&&!Set.of(0xC7,0xC8,0xC9,0xCA,0xCB,0xCC,0xCD,0xCE).contains(lid))throw new IllegalArgumentException("Unsupported record");
   if(lid<0||lid>255||length<1||length>128||start<0||width<1||width>48||start+width>length*8||!keys.add(lid+":"+a[2])||(candidate&&lid!=0xC7&&lid!=0xC9&&lid!=0xCB))throw new IllegalArgumentException("Invalid PSA field");
   if(lengths.putIfAbsent(lid,length)!=null&&lengths.get(lid)!=length)throw new IllegalArgumentException("Record length");
   List<String[]> values=new ArrayList<>();
   if(!a[11].isEmpty())for(String v:a[11].split("[|]")){String[] pair=v.split("=",2);if(pair.length!=2)throw new IllegalArgumentException("Enum");values.add(pair);}
   groups.computeIfAbsent(lid,x->new ArrayList<>()).add(new Field(a[2],a[3],a[4],start,width,DiagnosticProfile.number(a[7]),DiagnosticProfile.number(a[8]),DiagnosticProfile.bool(a[9]),values.toArray(new String[0][]),candidate));
  }
  if(external&&(!Objects.equals(lengths.get(0xC7),56)||!Objects.equals(lengths.get(0xC9),46)||!Objects.equals(lengths.get(0xCB),37)))throw new IllegalArgumentException("Missing field layout");
  List<Record> out=new ArrayList<>();for(var e:groups.entrySet())out.add(new Record(e.getKey(),lengths.get(e.getKey()),e.getValue().toArray(new Field[0])));
  return out.toArray(new Record[0]);
 }
 public static int fieldCount(){int n=0;for(Record r:RECORDS)n+=r.fields.length;return n;}
 public static List<Reading> decode(Record r,byte[] data,long now){
  List<Reading> out=new ArrayList<>();if(data==null||data.length!=r.length)return out;
  for(Field f:r.fields){Object v=f.decode(data);if(v!=null)out.add(new Reading(r.lid,f,v,now));}return out;
 }
 /** Field-observed 61FF records. Only selected public-layout definitions are
  * exposed; layout and scale remain candidates except the initial zero soot cross-check.
  * Do not promote a positive packet to a verified measurement. */
 public static List<Reading> decodeFieldCandidate(Record r,byte[] data,long now){
  if(data==null||data.length!=r.length)return Collections.emptyList();
  List<Reading> out=new ArrayList<>();
  for(Field f:r.fields){
   if(!f.candidate)continue;
   boolean allOnes=true;
   for(int i=f.start;i<f.start+f.width;i++)if(((data[i/8]>>(7-i%8))&1)==0){allOnes=false;break;}
   if(f.width>=8&&allOnes)continue;
   Object v=f.decode(data);
   if(!(v instanceof Number))continue;
   double n=((Number)v).doubleValue();
   if(!Double.isFinite(n)||f.key.equals("ASH_LEVEL_PARTICLE_FILTER")&&(n<0||n>100)||f.key.equals("ENGINE_SPEED")&&(n<0||n>6000)||f.key.contains("FUEL_PRESSURE")&&(n<0||n>3000))continue;
   out.add(new Reading(r.lid,f,v,now,true));
  }
  return out;
 }
 /** ELM CAF1 header-off output: either single hex payload or length and indexed lines. */
 static byte[] payload(List<String> lines,int lid,int expected){
  StringBuilder all=new StringBuilder();int index=0;boolean multi=false;
  for(String input:lines){String s=input.replaceAll("\\s+","").toUpperCase(Locale.ROOT);
   if(s.isEmpty())continue;
   if(s.matches("[0-9A-F]{3}")&&all.length()==0&&!multi){if(Integer.parseInt(s,16)!=expected+2)return null;multi=true;continue;}
   if(s.matches("[0-9A-F]:[0-9A-F]+")){if(!multi||Integer.parseInt(s.substring(0,1),16)!=(index++&15))return null;s=s.substring(2);}
   else if(multi||all.length()>0)return null;
   if(!s.matches("[0-9A-F]+")||s.length()%2!=0)return null;all.append(s);
  }
  if(all.length()!=2*(expected+2)||!all.toString().startsWith(String.format(Locale.ROOT,"61%02X",lid)))return null;
  byte[] b=new byte[expected];for(int i=0;i<expected;i++)b[i]=(byte)Integer.parseInt(all.substring(4+i*2,6+i*2),16);return b;
 }
}
