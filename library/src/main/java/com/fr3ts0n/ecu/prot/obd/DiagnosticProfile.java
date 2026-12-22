package com.fr3ts0n.ecu.prot.obd;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Versioned, read-only profile data and shared numeric decoding. No arbitrary commands or scripts. */
public final class DiagnosticProfile {
 private DiagnosticProfile() {}
 private static File directory;
 private static final Set<String> local=new HashSet<>();
 private static final Map<String,String> hashes=new HashMap<>();
 public static synchronized String hash(String file){return hashes.getOrDefault(file,"");}

 public static synchronized void configureDirectory(File path){directory=path;}
 static synchronized boolean hasLocal(String file){return directory!=null&&new File(directory,file).isFile();}
 static synchronized void markLocal(String file){local.add(file);}
 public static synchronized String source(String file,String bundled){return local.contains(file)?"Local developer profile (provenance unverified)":bundled;}
 static InputStream open(String file,boolean external)throws IOException{
  if(external){File f=new File(directory,file);if(f.length()>2_000_000)throw new IOException("Profile too large");return new FileInputStream(f);}
  return DiagnosticProfile.class.getResourceAsStream("res/"+file);
 }
 private static Map<String,List<List<String>>> signedOverlay=Map.of();
 private static String signedRevision="";
 public static synchronized String signedRevision(){return signedRevision;}
 // Snapshot installed before ElmProt or the profile classes initialize. Never change a live session.
 public static synchronized void installSignedOverlay(String revision,Map<String,List<List<String>>> patches){
  if(!revision.matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Revision");
  validateSignedOverlay(patches);
  Map<String,List<List<String>>> copy=new HashMap<>();
  for(var entry:patches.entrySet()){
   List<List<String>> rows=new ArrayList<>();
   for(List<String> row:entry.getValue())rows.add(Collections.unmodifiableList(new ArrayList<>(row)));
   copy.put(entry.getKey(),Collections.unmodifiableList(rows));
  }
  signedOverlay=Map.copyOf(copy);signedRevision=revision;
 }
 public static synchronized void validateSignedOverlay(Map<String,List<List<String>>> patches){
  if(patches.isEmpty()||patches.size()>2)throw new IllegalArgumentException("Profile set");
  int total=0;
  for(var e:patches.entrySet()){
   String file=e.getKey();int cols=columns(file);
   List<List<String>> rows=e.getValue();
   if(rows.isEmpty()||(total+=rows.size())>256)throw new IllegalArgumentException("Patch count");
   List<String[]> bundled=readBase(file,cols,false,false);
   List<String[]> effective=hasLocal(file)?readBase(file,cols,true,false):bundled;
   Set<String> keys=new HashSet<>(), addresses=new HashSet<>();
   for(List<String> row:rows){
    String[] a=row.toArray(new String[0]);
    if(a.length!=12||!a[3].matches("[\\p{L}\\p{N} .,:()/_+%-]{1,100}")||!keys.add(key(a,cols)))throw new IllegalArgumentException("Patch row");
    if(cols==10&&AudiReviewPolicy.held(hex(a[0]),hex(a[1])))throw new IllegalArgumentException("Held diagnostic request");
    if(cols==10&&!addresses.add(a[0]+":"+a[1]))throw new IllegalArgumentException("Duplicate Audi DID");
    boolean original=matches(bundled,a,cols)&&matches(effective,a,cols);
    if(!original&&!(cols==10&&approvedNewAudi(a,bundled,effective)))throw new IllegalArgumentException("Unapproved request or formula");
   }
  }
 }
 // This method is reached only after signed-content verification at the native
 // trust boundary. Server registration additionally requires an exact reviewed
 // contract. New rows cannot change existing addresses, formulae or identity,
 // invoke write/session services, add routes, or exceed the numeric envelope.
 private static final Set<String> EXTENSION_UNITS=Set.of("","°C","°","V","mV","A","mA","%","rpm","bar","mbar","hPa","kPa","Pa","MPa","L","L/h","km","km/h","m","mm","g","kg","g/s","kg/h","ms","s","min","h","N·m","m/s²","mg/stroke");
 private static boolean approvedNewAudi(String[] a,List<String[]> bundled,List<String[]> effective){
  try{
   if(!Set.of("7E0","7E1").contains(a[0])||!a[1].matches("[123][0-9A-F]{3}")||!a[2].equals("obdb_"+a[0].toLowerCase(Locale.ROOT)+"_"+a[1].toLowerCase(Locale.ROOT))||!EXTENSION_UNITS.contains(a[4]))return false;
   int bytes=integer(a[5]),start=integer(a[10]),field=integer(a[11]);
   bool(a[6]);bool(a[9]);double scale=number(a[7]),offset=number(a[8]);
   if(bytes<1||bytes>6||start!=0||field!=bytes||scale==0||Math.abs(scale)>1000000||Math.abs(offset)>1000000)return false;
   for(List<String[]> list:List.of(bundled,effective))for(String[] r:list)
    if((r[0].equals(a[0])&&r[1].equals(a[1]))||r[2].equals(a[2]))return false;
   return true;
  }catch(RuntimeException invalid){return false;}
 }
 private static int columns(String file){
  return switch(file){case "audi-cuwa.profile.tsv"->10;case "peugeot-edc17c10.profile.tsv"->12;default->throw new IllegalArgumentException("Profile file");};
 }
 private static String key(String[] a,int cols){return cols==10?a[0]+":"+a[1]+":"+a[2]:a[0]+":"+a[2];}
 private static String[] normalized(String[] a,int cols){
  if(cols==10&&a.length==10){String[] b=Arrays.copyOf(a,12);b[10]="0";b[11]=a[5];return b;}
  return a;
 }
 private static boolean sameContract(String[] base,String[] patch,int cols){
  base=normalized(base,cols);
  if(base.length!=patch.length)return false;
  for(int i=0;i<base.length;i++){
   if(i==3)continue;
   if(i==7||i==8){
    try{if(new java.math.BigDecimal(base[i]).compareTo(new java.math.BigDecimal(patch[i]))!=0)return false;}catch(NumberFormatException ex){return false;}
   }else if(!base[i].equals(patch[i]))return false;
  }
  return true;
 }
 private static boolean matches(List<String[]> rows,String[] patch,int cols){
  return rows.stream().filter(r->key(r,cols).equals(key(patch,cols))).filter(r->sameContract(r,patch,cols)).count()==1;
 }
 static synchronized List<String[]> read(String file,int columns,boolean external){
  List<String[]> rows=readBase(file,columns,external,true);
  if(file.equals("peugeot-edc17c10.profile.tsv"))return rows; // Legacy unmatched PSA decoding must remain unchanged.
  for(List<String> patch:signedOverlay.getOrDefault(file,List.of())){
   String[] a=patch.toArray(new String[0]);
   boolean found=false;
   for(String[] row:rows)if(key(row,columns).equals(key(a,columns))&&sameContract(row,a,columns)){row[3]=a[3];found=true;}
   if(!found&&columns==10&&approvedNewAudi(a,rows,rows))rows.add(a);
  }
  return rows;
 }
 static synchronized String signedPeugeotFieldLabel(int lid,String key,String fallback){
  String id=String.format(Locale.ROOT,"%02X",lid);
  for(List<String> patch:signedOverlay.getOrDefault("peugeot-edc17c10.profile.tsv",List.of()))
   if(patch.get(0).equals(id)&&patch.get(2).equals(key))return patch.get(3);
  return fallback;
 }
 static boolean blank(String value){
  for(int i=0;i<value.length();){int cp=value.codePointAt(i);if(!Character.isWhitespace(cp))return false;i+=Character.charCount(cp);}
  return true;
 }
 static synchronized List<String[]> readBase(String file,int columns,boolean external,boolean track) {
  try(InputStream in=open(file,external)) {
   Objects.requireNonNull(in,file);
   ByteArrayOutputStream bounded=new ByteArrayOutputStream();
   byte[] buffer=new byte[8192];int n;
   while((n=in.read(buffer))!=-1){
    if(bounded.size()+n>2_000_000)throw new IOException("Profile too large");
    bounded.write(buffer,0,n);
   }
   byte[] bytes=bounded.toByteArray();
   if(bytes.length>2_000_000)throw new IOException("Profile too large");
   BufferedReader reader=new BufferedReader(new InputStreamReader(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8));
   String header=reader.readLine();
   if(header==null||!header.startsWith("# LoToTi profile v1;"))throw new IllegalArgumentException("Unsupported profile version");
   List<String[]> rows=new ArrayList<>();String line;
   while((line=reader.readLine())!=null){
    if(blank(line)||line.startsWith("#"))continue;
    String[] a=line.split("\t",-1);
    if((a.length!=columns&&!(file.equals("audi-cuwa.profile.tsv")&&columns==10&&a.length==12))||rows.size()>=4096)throw new IllegalArgumentException("Invalid profile row");
    rows.add(a);
   }
   if(rows.isEmpty())throw new IllegalArgumentException("Empty profile");
   StringBuilder hash=new StringBuilder();
   for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(bytes))hash.append(String.format(Locale.ROOT,"%02x",b&255));
   if(track)hashes.put(file,hash.toString());
   return rows;
  }catch(IOException|RuntimeException|java.security.NoSuchAlgorithmException e){throw new IllegalStateException("Cannot load "+file,e);}
 }
 static boolean bool(String s){if(!s.equals("true")&&!s.equals("false"))throw new IllegalArgumentException("Boolean");return Boolean.parseBoolean(s);}
 static double number(String s){double d=Double.parseDouble(s);if(!Double.isFinite(d))throw new IllegalArgumentException("Nonfinite scale");return d;}
 static int hex(String s){return Integer.parseInt(s,16);}
 static int integer(String s){return Integer.parseInt(s);}
 static long bits(byte[] b,int start,int width,boolean little){
  if(b==null||start<0||width<1||width>48||start+width>b.length*8||(little&&(start%8!=0||width%8!=0)))throw new IllegalArgumentException("Field bounds");
  long raw=0;
  if(little){for(int i=start/8+width/8-1;i>=start/8;i--)raw=(raw<<8)|(b[i]&255);}
  else for(int i=start;i<start+width;i++)raw=(raw<<1)|((b[i/8]>>(7-i%8))&1);
  return raw;
 }
 static double scaled(long raw,int width,boolean signed,double factor,double offset){
  if(signed&&(raw&(1L<<(width-1)))!=0)raw-=1L<<width;
  return raw*factor+offset;
 }
 public record Sensor(String profile,String module,String key,String label,String unit,String header,String request,String strategy,boolean enabled,String provenance) {}
 public static List<Sensor> catalog(){
  List<Sensor> out=new ArrayList<>();
  for(var d:AudiReadSession.DEFS){
   boolean held=AudiReviewPolicy.held(d);
   String provenance=source("audi-cuwa.profile.tsv","OBDb Audi-Q3 / CC BY-SA 4.0");
   if(held)provenance+=" — "+AudiReviewPolicy.holdReason(d.address(),d.did());
   else if(AudiReviewPolicy.unitStatus(d).equals("unconfirmed"))provenance+=" — Unit unconfirmed";
   out.add(new Sensor("audi_q3_cuwa",UdsModuleRegistry.moduleName(d.address()),d.key(),d.label(),d.unit(),String.format(Locale.ROOT,"%03X",d.address()),String.format(Locale.ROOT,"22%04X",d.did()),held?"uds22_review_held":"uds22",!held&&(!UdsModuleRegistry.modules().containsKey(d.address())||UdsModuleRegistry.modules().get(d.address()).identityConfigured()),provenance));
  }
  for(var m:UdsModuleRegistry.modules().values())out.add(new Sensor("audi_q3_cuwa",m.name(),m.probeKey(),"Read module part identity","",String.format(Locale.ROOT,"%03X",m.request()),String.format(Locale.ROOT,"22%04X",m.identityDid()),"uds_identity_probe",true,"Discovery only; ECU identity unverified"));
  for(var r:Peugeot208Profile.RECORDS)for(var f:r.fields)out.add(new Sensor("peugeot_208_edc17c10_br2","Engine",String.format(Locale.ROOT,"%02X:%s",r.lid,f.key),f.candidate?signedPeugeotFieldLabel(r.lid,f.key,f.label):f.label,f.unit,"6A8",String.format(Locale.ROOT,"21%02X",r.lid)+(f.candidate?"8001":""),f.candidate?"psa_field":"psa_layout_reference",f.candidate,source("peugeot-edc17c10.profile.tsv","PSA-RE / Apache-2.0")));
  return List.copyOf(out);
 }
}

