package com.fr3ts0n.ecu.prot.obd;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Private bounded, asynchronous trace. No network access. One row per completed exchange. */
public final class DiagnosticTrace {
 private static final long MAX=4*1024*1024;
 private static volatile File directory;
 private static final AtomicLong dropped=new AtomicLong();
 private static final ThreadPoolExecutor IO=new ThreadPoolExecutor(1,1,0,TimeUnit.SECONDS,
   new ArrayBlockingQueue<>(512),r->{Thread t=new Thread(r,"lototi-diagnostic-trace");t.setDaemon(true);return t;},
   (r,e)->dropped.incrementAndGet());
 private DiagnosticTrace(){}
 public static void configure(File dir){directory=dir;}
 static String escape(String s){return s.replace("\\","\\\\").replace("\t","\\t").replace("\r","\\r").replace("\n","\\n");}
 public static void event(String row){
  File dir=directory;if(dir==null)return;
  IO.execute(()->{
   try{
    if(!dir.isDirectory()&&!dir.mkdirs())return;
    File f=new File(dir,"transactions.tsv"), old=new File(dir,"transactions.previous.tsv");
    if(f.length()>=MAX){if(old.exists()&&!old.delete())throw new IOException("rotate delete");if(!f.renameTo(old))throw new IOException("rotate rename");}
    boolean fresh=!f.exists()||f.length()==0;
    try(Writer w=new OutputStreamWriter(new FileOutputStream(f,true),StandardCharsets.UTF_8)){
     if(fresh)w.write("wall_ms\tsession\tseq\telapsed_us\tcontext\tcommand\toutcome\tresponse\n");
     long lost=dropped.getAndSet(0);if(lost>0)w.write("# dropped_rows="+lost+"\n");
     w.write(row+"\n");
    }
   }catch(IOException e){dropped.incrementAndGet();}
  });
 }
}
