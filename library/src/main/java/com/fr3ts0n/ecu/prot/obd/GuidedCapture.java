package com.fr3ts0n.ecu.prot.obd;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** Local diagnostic stream capture; no microphone, network or background upload. */
public final class GuidedCapture {
 private static final ScheduledExecutorService TIMER=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"lototi-guided");t.setDaemon(true);return t;});
 private static BufferedWriter writer;
 private static long start, endElapsed;
 private static String file="",status="idle",phase="idle";
 private static int generation;
 public static synchronized boolean start(File directory){
  if(writer!=null)return false;
  try{
   if(!directory.isDirectory()&&!directory.mkdirs())return false;
   File f=new File(directory,"guided-"+System.currentTimeMillis()+".tsv");
   writer=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f),StandardCharsets.UTF_8));
   writer.write("wall_ms\telapsed_ms\ttype\tdata\n");writer.flush();
   file=f.getName();start=System.nanoTime();endElapsed=0;status="recording";phase="ignition";int g=++generation;
   event("PHASE","ignition_on_engine_off");
   schedule(g,60,"start_engine_idle");
   schedule(g,90,"remain_idle");
   schedule(g,120,"optional_ac_on");
   schedule(g,150,"optional_ac_off");
   schedule(g,180,"engine_off_stop");
   return true;
  }catch(IOException e){status="error";close();return false;}
 }
 private static void schedule(int g,int seconds,String p){TIMER.schedule(()->{synchronized(GuidedCapture.class){if(g!=generation||writer==null)return;phase=p;event("PHASE",p);if(seconds==180)stop("completed");}},seconds,TimeUnit.SECONDS);}
 public static synchronized long elapsed(){return writer==null?endElapsed:start==0?0:Math.min(180000,(System.nanoTime()-start)/1000000);}
 public static synchronized String status(){return status;}
 public static synchronized String phase(){return phase;}
 public static synchronized String file(){return file;}
 public static synchronized void event(String type,String data){if(writer==null)return;try{writer.write(System.currentTimeMillis()+"\t"+elapsed()+"\t"+type+"\t"+data.replace("\\","\\\\").replace("\r","\\r").replace("\n","\\n").replace("\t","\\t")+"\n");writer.flush();}catch(IOException e){status="error";close();}}
 public static synchronized void stop(String reason){if(writer==null)return;endElapsed=elapsed();event("END",reason);if(writer!=null)status=reason;close();}
 private static void close(){try{if(writer!=null)writer.close();}catch(IOException ignored){}writer=null;}
}
