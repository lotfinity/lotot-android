package com.fr3ts0n.ecu.gui.androbd;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

/** Foreground-only, native-consent action channel. All mutable state belongs to main looper. */
final class BetaAiLink {
    interface Host {
        JSONObject snapshot()throws Exception;
        boolean safe();
        boolean start(JSONObject grant, java.util.function.Consumer<JSONObject> done);
        void cancel();
        void result(String id);
    }
    interface Response {void accept(JSONObject r)throws Exception;}
    private final MainActivity activity; private final Host host;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final ExecutorService heartbeatWorker=Executors.newSingleThreadExecutor(),actionWorker=Executors.newSingleThreadExecutor();
    private BetaAiCredential credential; private boolean foreground,sharing,asked,heartbeatBusy,actionBusy,chatBusy;
    private long epoch,actionEpoch,sequence,generation,lastAck,actionExpiry,proposalExpiry;private String connection="",session="",ack="",source="",actionId="";
    private Network network; private AlertDialog consent,progress,shareDialog; private JSONObject execution;
    BetaAiLink(MainActivity a,Host host){activity=a;this.host=host;}
    void resume(BetaAiCredential c){stop();credential=c;foreground=true;}
    void stop(){
        // Stop local operation synchronously before any asynchronous cancellation attempt.
        foreground=false;sharing=false;asked=false;actionEpoch++;if(shareDialog!=null){shareDialog.dismiss();shareDialog=null;}h.removeCallbacks(tickRunnable);chatBusy=false;epoch++;host.cancel();execution=null;completed=null;actionExpiry=0;
        String oldId=actionId,oldSession=session;BetaAiCredential old=credential;disconnectHeartbeat();
        actionId="";session="";ack="";connection="";lastAck=0;
        if(consent!=null){consent.dismiss();consent=null;}
        if(progress!=null){progress.dismiss();progress=null;}
        // Do not discard posted worker completions; epoch checks reject old callbacks.
        if(old!=null&&!oldId.isEmpty())actionWorker.execute(()->{try{BetaAiCredential.post(old.token,"/action",new JSONObject().put("op","cancel").put("session",oldSession).put("id",oldId));}catch(Exception ignored){}});
    }
    void destroy(){stop();heartbeatWorker.shutdownNow();actionWorker.shutdown();}
    boolean busy(){return !actionId.isEmpty()||chatBusy||actionBusy;}
    void chatStarted(){chatBusy=true;}
    void chatFinished(boolean success){chatBusy=false;if(success&&eligible()&&!ack.isEmpty()&&actionId.isEmpty())pending();}
    void newThread(){cancel();chatBusy=false;}
    String acknowledged(){return eligible()&&SystemClock.elapsedRealtime()-lastAck<=3000?ack:"";}
    private boolean eligible(){return foreground&&sharing&&credential!=null&&host.safe();}
    private Network net(){try{return ((ConnectivityManager)activity.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetwork();}catch(Exception e){return null;}}
    // Persistent pilot choice is read by the native host, not the web chat payload.
    void setSavedSharing(boolean allowed){
        if(!allowed){if(sharing){sharing=false;asked=false;h.removeCallbacks(tickRunnable);resetConnection();}return;}
        if(!foreground||credential==null||sharing)return;
        sharing=true;asked=true;network=net();h.removeCallbacks(tickRunnable);tick();
    }
    void askConsent(Runnable next){
        if(!foreground)return;
        if(credential==null){next.run();return;}
        if(asked&&sharing){next.run();return;}
        asked=true;
        boolean pilot=BetaAiCredential.investor();
        shareDialog=new AlertDialog.Builder(activity).setTitle(LinguisticLabels.text(activity,pilot?R.string.ling_pilot_share_title:R.string.ling_lab_title))
          .setMessage(LinguisticLabels.text(activity, pilot?R.string.ling_pilot_share_body:R.string.ling_lab_body))
          .setPositiveButton(LinguisticLabels.text(activity, pilot?R.string.ling_pilot_share:R.string.ling_lab_share),(d,w)->{if(!foreground)return;sharing=true;network=net();h.removeCallbacks(tickRunnable);tick();awaitFirstAck(next,SystemClock.elapsedRealtime()+4500,epoch);})
          .setNegativeButton(LinguisticLabels.text(activity, R.string.ling_text_only),(d,w)->{if(foreground)next.run();}).setOnCancelListener(d->{if(foreground)next.run();}).create();shareDialog.show();
    }
    private void awaitFirstAck(Runnable next,long deadline,long e){
        if(!foreground)return;
        if(e!=epoch){next.run();return;}
        if(!sharing||!acknowledged().isEmpty()||SystemClock.elapsedRealtime()>=deadline){next.run();return;}
        h.postDelayed(()->awaitFirstAck(next,deadline,e),200);
    }
    private void cancel(){
        actionEpoch++;host.cancel();execution=null;completed=null;actionExpiry=0;String i=actionId,s=session;actionId="";
        if(consent!=null){consent.dismiss();consent=null;}
        if(progress!=null){progress.dismiss();progress=null;}
        if(credential!=null&&!i.isEmpty()){
            BetaAiCredential c=credential;actionWorker.execute(()->{try{BetaAiCredential.post(c.token,"/action",new JSONObject().put("op","cancel").put("session",s).put("id",i));}catch(Exception ignored){}});
        }
    }
    private void disconnectHeartbeat(){
        if(credential==null||session.isEmpty()||!session.equals(ack))return;
        final BetaAiCredential old=credential;final String oldSession=session,oldSource=source;final long next=++sequence;
        heartbeatWorker.execute(()->{try{BetaAiCredential.post(old.token,"/heartbeat",new JSONObject().put("session",oldSession).put("sequence",next).put("observedAt",System.currentTimeMillis()).put("connected",false).put("source",oldSource).put("readings",new JSONArray()));}catch(Exception ignored){}});
    }
    private void resetConnection(){disconnectHeartbeat();cancel();epoch++;ack="";session="";connection="";lastAck=0;}
    private void fail(Exception e){
        resetConnection();
        if(e instanceof BetaAiCredential.HttpFailure&&((BetaAiCredential.HttpFailure)e).code==401){sharing=false;asked=false;if(!BetaAiCredential.investor())credential=null;new AlertDialog.Builder(activity).setMessage(LinguisticLabels.text(activity, BetaAiCredential.investor()?R.string.ling_pilot_session_unavailable:R.string.ling_auth_expired)).setPositiveButton("OK",null).show();}
    }
    private long nextGeneration()throws Exception{
        android.content.SharedPreferences p=activity.getSharedPreferences("beta-ai-generation",Context.MODE_PRIVATE);
        long n=Math.max(System.currentTimeMillis(),p.getLong("generation",0)+1);
        if(!p.edit().putLong("generation",n).commit())throw new IllegalStateException("generation");return n;
    }
    private final Runnable tickRunnable=this::tick;
    private void tick(){
        if(!foreground||!sharing||credential==null)return;
        try{
            Network n=net();if(n==null||!Objects.equals(network,n)){resetConnection();network=n;}
            JSONObject snapshot=host.snapshot();boolean connected=snapshot.optBoolean("connected")&&BetaActionPolicy.sourceAllowed(snapshot.optString("source"));
            String key=connected?snapshot.optString("scan_session")+"|"+snapshot.optString("source"):"";
            if(!connected){if(!session.isEmpty())resetConnection();}
            else if(!key.equals(connection)||(!ack.isEmpty()&&SystemClock.elapsedRealtime()-lastAck>6000)){
                resetConnection();connection=key;generation=nextGeneration();sequence=0;session=credential.prefix+":"+generation;source=snapshot.getString("source");
            }
            if(!session.isEmpty()){
                if(!actionId.isEmpty()&&((execution==null&&SystemClock.elapsedRealtime()>=proposalExpiry)||!eligible()||!session.equals(ack)||SystemClock.elapsedRealtime()-lastAck>3000||(execution!=null&&System.currentTimeMillis()>=actionExpiry)))cancel();
                if(!heartbeatBusy){
                    JSONObject payload=new JSONObject().put("session",session).put("sequence",++sequence).put("observedAt",System.currentTimeMillis()).put("connected",true).put("source",source).put("readings",snapshot.getJSONArray("readings"));
                    long e=epoch;String s=session;BetaAiCredential c=credential;heartbeatBusy=true;
                    heartbeatWorker.execute(()->{
                        JSONObject r=null;Exception error=null;
                        try{r=BetaAiCredential.post(c.token,"/heartbeat",payload);}catch(Exception ex){error=ex;}
                        JSONObject result=r;Exception failure=error;
                        h.post(()->{heartbeatBusy=false;if(e!=epoch||!foreground)return;if(failure!=null){fail(failure);return;}
                            if(!s.equals(result.optString("session"))||result.optLong("sequence")!=payload.optLong("sequence")){resetConnection();return;}
                            ack=s;lastAck=SystemClock.elapsedRealtime();
                            if(!result.optBoolean("active_actions")&&!actionId.isEmpty())cancel();
                            else if(execution!=null&&!actionBusy&&completed==null)status();
                        });
                    });
                }
            }
        }catch(Exception ex){resetConnection();}
        h.removeCallbacks(tickRunnable);h.postDelayed(tickRunnable,1000);
    }
    private void request(JSONObject body,Response reply){
        if(credential==null||actionBusy||!foreground)return;
        long e=epoch,ae=actionEpoch;BetaAiCredential c=credential;actionBusy=true;
        actionWorker.execute(()->{
            JSONObject r=null;Exception error=null;try{r=BetaAiCredential.post(c.token,"/action",body);}catch(Exception ex){error=ex;}
            JSONObject result=r;Exception failure=error;
            h.post(()->{actionBusy=false;if(e!=epoch||ae!=actionEpoch||!foreground)return;
                try{if(failure!=null)throw failure;reply.accept(result);}catch(Exception ex){fail(ex);}
            });
        });
    }
    private JSONObject op(String op)throws Exception{return new JSONObject().put("op",op).put("session",session);}
    private JSONObject opId(String op)throws Exception{return op(op).put("id",actionId);}
    private void pending(){
        try{request(op("pending"),r->{JSONArray a=r.getJSONArray("actions");if(a.length()==1&&eligible()&&session.equals(ack))offer(a.getJSONObject(0));});}catch(Exception e){cancel();}
    }
    static List<String> ids(JSONObject p)throws Exception{
        JSONArray a=p.getJSONArray("measurements");List<String> out=new ArrayList<>();
        for(int i=0;i<a.length();i++)out.add(a.getString(i));return out;
    }
    private void offer(JSONObject p)throws Exception{
        String id=p.getString("id"),kind=p.getString("kind");List<String> m=ids(p);int seconds=p.getInt("seconds");
        if(!id.matches("[a-f0-9]{32}")||!session.equals(p.optString("session"))||!source.equals(p.optString("source"))||!"pending".equals(p.optString("state"))||p.optInt("expires_in")<=0||!BetaActionPolicy.actionForSource(source,kind,m,seconds)||!eligible())return;
        actionId=id;proposalExpiry=SystemClock.elapsedRealtime()+p.getInt("expires_in")*1000L;
        consent=new AlertDialog.Builder(activity).setTitle(LinguisticLabels.text(activity, R.string.ling_test_title))
            .setMessage(("scan".equals(kind)?LinguisticLabels.text(activity, R.string.ling_scan_desc):LinguisticLabels.text(activity, R.string.ling_measure_desc,LinguisticLabels.measurements(activity,m),seconds))+"\n"+LinguisticLabels.text(activity, "obd_session".equals(source)?R.string.ling_pilot_scan_warning:R.string.ling_lab_warning))
            .setPositiveButton(LinguisticLabels.text(activity, R.string.ling_approve),(d,w)->{consent=null;decide(p,true);})
            .setNegativeButton(LinguisticLabels.text(activity, R.string.ling_decline),(d,w)->{consent=null;decide(p,false);})
            .setOnCancelListener(d->{consent=null;decide(p,false);}).create();
        consent.show();
    }
    private void decide(JSONObject p,boolean allow){
        try{
            if(!eligible()||!session.equals(ack)||SystemClock.elapsedRealtime()-lastAck>3000||!actionId.equals(p.optString("id"))){cancel();return;}
            request(opId("decide").put("allow",allow),g->{
                if(!allow){actionId="";return;}
                if(!eligible()||!session.equals(ack)||!actionId.equals(p.optString("id"))||!"delivered".equals(g.optString("state"))||
                   !BetaActionPolicy.sameGrant(p.getString("id"),session,p.getString("kind"),ids(p),p.getInt("seconds"),source,
                    g.getString("id"),g.getString("session"),g.getString("kind"),ids(g),g.getInt("seconds"),g.getString("source"),g.getString("grant"),g.getLong("issued_at"),g.getLong("expires_at"),System.currentTimeMillis())){
                    cancel();return;
                }
                execution=g;actionExpiry=g.getLong("expires_at");
                if(!host.start(g,this::complete)){cancel();return;}
                progress=new AlertDialog.Builder(activity).setTitle(LinguisticLabels.text(activity, R.string.ling_test_running))
                    .setMessage(LinguisticLabels.text(activity, R.string.ling_collecting))
                    .setNegativeButton(LinguisticLabels.text(activity, R.string.ling_stop),(dialog,which)->cancel()).setOnCancelListener(dialog->cancel()).create();
                progress.show();
            });
        }catch(Exception e){cancel();}
    }
    private void status(){
        try{String id=actionId;request(opId("status"),r->{if(id.equals(actionId)&&!"delivered".equals(r.optString("state")))cancel();});}catch(Exception e){cancel();}
    }
    private JSONObject completed;
    private void complete(JSONObject r){
        if(execution==null||actionId.isEmpty())return;
        completed=r;
        h.post(this::submitCompleted);
    }
    private void submitCompleted(){
        if(execution==null||actionId.isEmpty()||completed==null){completed=null;return;}
        if(!eligible()||!session.equals(ack)){completed=null;cancel();return;}
        if(actionBusy){h.postDelayed(this::submitCompleted,100);return;}
        try{
            String id=actionId;JSONObject result=completed;completed=null;
            request(opId("result").put("grant",execution.getString("grant")).put("result",result),r->{
                if(!id.equals(actionId)||!r.optString("state").equals(result.optString("outcome"))){cancel();return;}
                execution=null;actionId="";actionExpiry=0;if(progress!=null){progress.dismiss();progress=null;}host.result(id);
            });
        }catch(Exception e){cancel();}
    }
}
