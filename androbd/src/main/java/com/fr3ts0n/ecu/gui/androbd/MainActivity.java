/*
 * (C) Copyright 2015 by fr3ts0n <erwin.scheuch-heilig@gmx.at>
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License as
 * published by the Free Software Foundation; either version 2 of
 * the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston,
 * MA 02111-1307 USA
 */

package com.fr3ts0n.ecu.gui.androbd;

import static android.bluetooth.BluetoothDevice.ADDRESS_TYPE_PUBLIC;
import static android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT;

import android.Manifest;
import android.annotation.SuppressLint;
import androidx.appcompat.app.ActionBar;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.SearchManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.preference.PreferenceManager;
import android.util.Log;
import android.util.SparseBooleanArray;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.core.app.ActivityCompat;
import androidx.core.content.FileProvider;

import com.dtcdatabase.DTCDatabase;
import com.fr3ts0n.androbd.plugin.Plugin;
import com.fr3ts0n.androbd.plugin.mgr.LotoTPluginActivity;
import com.fr3ts0n.ecu.EcuCodeItem;
import com.fr3ts0n.ecu.EcuDataItem;
import com.fr3ts0n.ecu.EcuDataItems;
import com.fr3ts0n.ecu.EcuDataPv;
import com.fr3ts0n.ecu.prot.obd.ElmProt;
import com.fr3ts0n.ecu.prot.obd.ObdProt;
import com.fr3ts0n.pvs.ProcessVar;
import com.fr3ts0n.pvs.PvChangeEvent;
import com.fr3ts0n.pvs.PvChangeListener;
import com.fr3ts0n.pvs.PvList;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fr3ts0n.ecu.prot.obd.PollDemand;
import com.fr3ts0n.ecu.prot.obd.PollAuthorization;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Main Activity for AndrOBD app
 */
public class MainActivity extends LotoTPluginActivity
        implements PvChangeListener,
        AdapterView.OnItemLongClickListener,
        PropertyChangeListener,
        SharedPreferences.OnSharedPreferenceChangeListener,
        AbsListView.MultiChoiceModeListener,
        LotoTWebBridge.Host,
        LotoTBluetoothManager.Listener,
        LotoTGatewayService.Listener
{
    /**
     * Key names for preferences
     */
    public static final String DEVICE_NAME = "device_name";
    public static final String TOAST = "toast";
    public static final String PREF_AUTOHIDE = "autohide_toolbar";
    public static final String PREF_FULLSCREEN = "full_screen";
    public static final String PREF_AUTOHIDE_DELAY = "autohide_delay";
    /**
     * Message types sent from the BluetoothChatService Handler
     */
    public static final int MESSAGE_STATE_CHANGE = 1;
    public static final int MESSAGE_FILE_READ = 2;
    public static final int MESSAGE_DEVICE_NAME = 4;
    public static final int MESSAGE_TOAST = 5;
    public static final int MESSAGE_CONNECTION_LOST = 13;
    public static final int MESSAGE_UPDATE_VIEW = 7;
    public static final int MESSAGE_TOOLBAR_VISIBLE = 12;
    /**
     * Mapping list from Plugin.CsvField to EcuDataPv.key
     */
    static final Object[] csvFidMap =
    {
        EcuDataPv.FID_MNEMONIC,
        EcuDataPv.FIELDS[EcuDataPv.FID_DESCRIPT],
        EcuDataPv.FID_MIN,
        EcuDataPv.FID_MAX,
        EcuDataPv.FIELDS[EcuDataPv.FID_UNITS]
    };
    private static final String DEVICE_ADDRESS = "device_address";
    private static final String DEVICE_PORT = "device_port";
    private static final String MEASURE_SYSTEM = "measure_system";
    private static final String NIGHT_MODE = "night_mode";
    private static final String ELM_ADAPTIVE_TIMING = "adaptive_timing_mode";
    private static final String ELM_RESET_ON_NRC = "elm_reset_on_nrc";
    private static final String PREF_USE_LAST = "USE_LAST_SETTINGS";
    private static final String PREF_OVERLAY = "toolbar_overlay";
    private static final String PREF_DATA_DISABLE_MAX = "data_disable_max";
    private static final int MESSAGE_FILE_WRITTEN = 3;
    protected static final int MESSAGE_DATA_ITEMS_CHANGED = 6;
    private static final int MESSAGE_OBD_STATE_CHANGED = 8;
    private static final int MESSAGE_OBD_NUMCODES = 9;
    private static final int MESSAGE_OBD_ECUS = 10;
    private static final int MESSAGE_OBD_NRC = 11;
    private static final String TAG = "AndrOBD";
    /**
     * internal Intent request codes
     */
    private static final int REQUEST_CONNECT_DEVICE_SECURE = 1;
    private static final int REQUEST_CONNECT_DEVICE_INSECURE = 2;
    private static final int REQUEST_ENABLE_BT = 3;
    private static final int REQUEST_SELECT_FILE = 4;
    private static final int REQUEST_SETTINGS = 5;
    private static final int REQUEST_CONNECT_DEVICE_USB = 6;
    private static final int REQUEST_GRAPH_DISPLAY_DONE = 7;
    private static final int REQUEST_BT_PERMISSIONS = 8;
    private static final int REQUEST_NOTIFICATIONS = 9;
    private static final int REQUEST_LOTOT_BT_PERMISSIONS = 10;
    private static final int REQUEST_LOTOT_ENABLE_BT = 11;
    private static final int REQUEST_LOTOT_LOCATION_PERMISSION = 12;
    /**
     * app exit parameters
     */
    private static final int EXIT_TIMEOUT = 2500;
    /**
     * time between display updates to represent data changes
     */
    private static final int DISPLAY_UPDATE_TIME = 100;
    private static final int NATIVE_LIST_UPDATE_TIME = 250;
    private static final int FULL_TELEMETRY_UPDATE_TIME = 750;
    private volatile boolean lototiUiResumed;
    private static final long CONNECTION_INITIAL_GRACE_MS = 45_000L;
    private static final long CONNECTION_SILENCE_TIMEOUT_MS = 30_000L;
    private static final String PREF_LOTOT_THEME = "lotot_theme";
    private static final String PREF_LOTOT_FONT_FAMILY = "lotot_font_family";
    private static final String PREF_LOTOT_FONT_SCALE = "lotot_font_scale";
    private static final String PREF_LOTOT_ICON_FAMILY = "lotot_icon_family";
    private static final String PREF_LOTOT_ONBOARDING_VERSION = "lotot_onboarding_version";
    private static final int LOTOT_ONBOARDING_VERSION = 1;
    private static final String PREF_AI_DATA_SHARING = "lototi_ai_data_sharing_v1";
    private AlertDialog aiSharingDialog;
    private int aiDataSharingChoice() {
        return PreferenceManager.getDefaultSharedPreferences(this).getInt(PREF_AI_DATA_SHARING,-1);
    }
    private boolean aiDataSharingAllowed() { return aiDataSharingChoice()==1; }
    @Override public void setLotoTAiDataSharing(boolean allow) {
        if(!BetaAiCredential.investor())return;
        PreferenceManager.getDefaultSharedPreferences(this).edit().putInt(PREF_AI_DATA_SHARING,allow?1:0).apply();
        if(!allow && betaAi!=null){
            endAiTurn(false);
            betaAi.setSavedSharing(false);
        }
    }
    @Override public void openLotoTAiPrivacy(){ if(BetaAiCredential.investor())showAiDataSharingDialog(null); }
    private void showAiDataSharingDialog(Runnable next){
        if(aiSharingDialog!=null&&aiSharingDialog.isShowing())return;
        aiSharingDialog=new AlertDialog.Builder(this)
            .setTitle(LinguisticLabels.text(this,R.string.ling_ai_context_permission_title))
            .setMessage(LinguisticLabels.text(this,R.string.ling_ai_context_permission_body))
            .setPositiveButton(LinguisticLabels.text(this,R.string.ling_ai_context_allow),(d,w)->{setLotoTAiDataSharing(true);if(next!=null)next.run();})
            .setNegativeButton(LinguisticLabels.text(this,R.string.ling_text_only),(d,w)->{setLotoTAiDataSharing(false);if(next!=null)next.run();})
            .setOnCancelListener(d->{if(next!=null){setLotoTAiDataSharing(false);next.run();}}).create();
        aiSharingDialog.show();
    }
    private static final String PREF_LOTOT_DEV_UI_URL = "lotot_dev_ui_url";
    private static final String EXTRA_LOTOT_UI_URL = "lotot_ui_url";
    private static final String LOG_MASTER = "log_master";
    private static final String KEEP_SCREEN_ON = "keep_screen_on";
    private static final String ELM_CUSTOM_INIT_CMDS = "elm_custom_init_cmds";
    /**
     * Logging
     */
    private static final Logger rootLogger = Logger.getLogger("");
    private static final Logger log = Logger.getLogger(TAG);
    /**
     * Timer for display updates
     */
    private static Timer updateTimer;
    /**
     * empty string set as default parameter
     */
    private static final Set<String> emptyStringSet = new HashSet<>();
    /**
     * Container for Plugin-provided data
     */
    public static PvList mPluginPvs = new PvList();
    /**
     * current status of night mode
     */
    public static boolean nightMode = false;
    /**
     * app preferences ...
     */
    static SharedPreferences prefs;
    /**
     * dialog builder
     */
    private static AlertDialog.Builder dlgBuilder;
    /**
     * Local Bluetooth adapter
     */
    private static BluetoothAdapter mBluetoothAdapter = null;
    /**
     * Name of the connected BT device
     */
    private static String mConnectedDeviceName = null;
    /**
     * menu object
     */
    private static Menu menu;
    /**
     * Data list adapters
     */
    private static ObdItemAdapter mPidAdapter;
    private static VidItemAdapter mVidAdapter;
    private static TidItemAdapter mTidAdapter;
    private static DfcItemAdapter mDfcAdapter;
    private static PluginDataAdapter mPluginDataAdapter;
    private static ObdItemAdapter currDataAdapter;
    /**
     * initial state of bluetooth adapter
     */
    private static boolean initialBtStateEnabled = false;
    /**
     * last time of back key pressed
     */
    private static long lastBackPressTime = 0;
    /**
     * toast for showing exit message
     */
    private static Toast exitToast = null;

    /**
     * Flag to temporarily ignore NRCs
     * This flag ist used to temporarily allow negative OBD responses without issuing an error message.
     * i.e. un-supported mode 0x0A for DFC reading
     */
    private static boolean ignoreNrcs = false;

    /**
     * handler for freeze frame selection
     */
    private final AdapterView.OnItemSelectedListener ff_selected = new AdapterView.OnItemSelectedListener()
    {
        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id)
        {
            CommService.elm.setFreezeFrame_Id(position);
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent)
        {

        }
    };
    /**
     * Member object for the BT comm services
     */
    private CommService mCommService = null;
    
    /**
     * file helper
     */
    private FileHelper fileHelper;
    /**
     * the local list view
     */
    private View mListView;
    /** Bundled React dashboard and its native bridge. */
    private View mLototView;
    private WebView mLototWebView;
    private LoToTiAiClient mLoToTiAiClient;
    private BetaAiLink betaAi;
    private BetaAiCredential betaCredential;
    private ElmProt betaElm;
    private String betaLease="";
    private boolean betaExecuting=false;
    private long betaExecutionGeneration;
    private boolean betaKnownReplay(){
        return BetaAiCredential.enabled()&&"network".equals(mLototConnectedMedium)
            &&java.util.Set.of("100.73.225.127:35003","100.73.225.127:35004","100.73.225.127:35017").contains(mLototConnectedAddress==null?"":mLototConnectedAddress)
            &&"dataset_replay".equals(getLotoTVehicleIdentity().optString("source_type"));
    }
    private String betaSource(){
        if(BetaAiCredential.investor()&&BetaActionPolicy.physicalSource(true,mLototConnectedMedium,getLotoTVehicleIdentity().optString("source_type")))return "obd_session";
        if(!BetaAiCredential.investor()&&betaKnownReplay())return "dataset_replay";
        return "unknown";
    }
    private static String betaUnit(String id,String unit){
        String u=unit.trim().toLowerCase(Locale.ROOT);
        String expected=BetaActionPolicy.UNITS.get(id);
        if(expected==null)return "";
        if(expected.equalsIgnoreCase(unit.trim()))return expected;
        if(id.equals("rpm")&&java.util.Set.of("1/min","r/min","/min").contains(u))return expected;
        if(id.equals("speed")&&u.equals("kph"))return expected;
        if((id.equals("coolant")||id.equals("iat"))&&java.util.Set.of("c","degc","℃").contains(u))return expected;
        return "";
    }
    private JSONObject betaSnapshot()throws Exception{
        String src=betaSource();boolean online=BetaActionPolicy.sourceAllowed(src)&&canPoll()&&CommService.elm.getStatus()==ElmProt.STAT.CONNECTED;
        JSONObject out=new JSONObject().put("connected",online).put("source",online?src:"unknown").put("scan_session",online?prototypeScanSession():"");
        java.util.Map<String,JSONObject> newest=new java.util.LinkedHashMap<>();
        if(online){
            JSONArray a=LotoTObdSignals.collect("obd");long now=System.currentTimeMillis();
            for(int i=0;i<a.length();i++){
                JSONObject x=a.getJSONObject(i);
                if(x.has("profile")||!"measured".equals(x.optString("availability"))||!"obd".equals(x.optString("source"))||!(x.opt("value") instanceof Number))continue;
                long t=x.optLong("updated_at");double v=x.getDouble("value");
                if(!BetaActionPolicy.fresh(now,t)||!Double.isFinite(v))continue;
                for(var e:PollDemand.MEASUREMENTS.entrySet()){
                    String id=e.getKey();var m=e.getValue();
                    if(x.optInt("pid")!=m.pid()||!m.mnemonic().equals(x.optString("mnemonic")))continue;
                    String unit=betaUnit(id,x.optString("unit"));
                    if(unit.isEmpty()||!BetaActionPolicy.valueValid(id,v))continue;
                    JSONObject old=newest.get(id);
                    if(old==null||old.optLong("time")<t)newest.put(id,new JSONObject().put("id",id).put("value",v).put("time",t).put("unit",unit));
                }
            }
        }
        return out.put("readings",new JSONArray(newest.values()));
    }
    private boolean betaSafe(){
        try{
            if(!BetaActionPolicy.sourceAllowed(betaSource())||!canPoll()||CommService.elm.getStatus()!=ElmProt.STAT.CONNECTED||pollSampling||pollDialogPending||prototypeActive||prototypeScanActive)return false;
            synchronized(mLototDiagnosticLock){if("scanning".equals(mLototFaultScanStatus))return false;}
            JSONObject snap=betaSnapshot();JSONArray a=snap.getJSONArray("readings");long st=0,rt=0;double speed=-1,rpm=-1;
            for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);
                if("speed".equals(x.optString("id"))){st=x.getLong("time");speed=x.getDouble("value");}
                if("rpm".equals(x.optString("id"))){rt=x.getLong("time");rpm=x.getDouble("value");}}
            return snap.optBoolean("connected")&&BetaActionPolicy.stationary(System.currentTimeMillis(),st,speed,rt,rpm);
        }catch(Exception e){return false;}
    }
    private void cancelBetaExecution(){
        betaExecuting=false;betaExecutionGeneration++;
        if(betaElm!=null){betaElm.cancelLabFaultCodes();if(!betaLease.isEmpty())betaElm.releaseAiPoll(betaLease);}
        betaElm=null;betaLease="";
    }
    private boolean startBetaExecution(JSONObject g,java.util.function.Consumer<JSONObject> done){
        try{
            final String executionSource=betaSource();
            if(betaExecuting||!betaSafe()||!executionSource.equals(g.optString("source")))return false;
            String kind=g.getString("kind");int seconds=g.getInt("seconds");var ids=BetaAiLink.ids(g);
            if(!BetaActionPolicy.actionForSource(executionSource,kind,ids,seconds)||("poll".equals(kind)&&!pollAvailable().containsAll(ids)))return false;
            final ElmProt elm=CommService.elm;final long gen=elm.pollGeneration(),executionGen=++betaExecutionGeneration;
            final long started=System.currentTimeMillis(),clock=pollClock(),expires=g.getLong("expires_at");
            betaElm=elm;betaExecuting=true;
            if("poll".equals(kind)){
                betaLease=elm.grantAiPoll(ids);if(betaLease==null){cancelBetaExecution();return false;}
                final String lease=betaLease;
                final java.util.Map<String,PollSamples> stats=new java.util.LinkedHashMap<>();for(String id:ids)stats.put(id,new PollSamples());
                pollHandler.post(new Runnable(){public void run(){
                    if(!betaExecuting||executionGen!=betaExecutionGeneration)return;
                    try{
                        if(!betaSafe()||!executionSource.equals(betaSource())||elm!=CommService.elm||gen!=elm.pollGeneration()||!elm.aiPollActive(lease)||System.currentTimeMillis()>=expires){cancelBetaExecution();done.accept(new JSONObject().put("source",executionSource).put("outcome","interrupted"));return;}
                        JSONArray a=betaSnapshot().getJSONArray("readings");
                        for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);String id=x.getString("id");long t=x.getLong("time");if(stats.containsKey(id)&&t>started)stats.get(id).add(t,x.getDouble("value"),x.getString("unit"));}
                        if(pollClock()-clock>=seconds*1000L){
                            JSONArray rows=new JSONArray();boolean any=false;
                            for(String id:ids){PollSamples ps=stats.get(id);any|=ps.count>0;JSONObject r=ps.json(id);r.remove("firstAt");r.remove("lastAt");r.put("unit",BetaActionPolicy.UNITS.get(id));rows.put(r);}
                            JSONObject result=new JSONObject().put("source",executionSource).put("outcome",any?"completed":"no_new_readings");
                            if(any)result.put("startedAt",started).put("finishedAt",System.currentTimeMillis()).put("samples",rows);
                            cancelBetaExecution();done.accept(result);return;
                        }
                        pollHandler.postDelayed(this,200);
                    }catch(Exception e){cancelBetaExecution();try{done.accept(new JSONObject().put("source",executionSource).put("outcome","failed"));}catch(Exception ignored){}}
                }});
            }else{
                final int[] services={ObdProt.OBD_SVC_READ_CODES,ObdProt.OBD_SVC_PENDINGCODES,ObdProt.OBD_SVC_PERMACODES};
                final String[] labels={"confirmed","pending","permanent"};
                pollHandler.post(new Runnable(){
                    int index=0;long before,deadline;boolean awaiting=false,complete=true;
                    final JSONArray coverage=new JSONArray(),codes=new JSONArray();
                    public void run(){
                        if(!betaExecuting||executionGen!=betaExecutionGeneration)return;
                        try{
                            if(!betaSafe()||!executionSource.equals(betaSource())||elm!=CommService.elm||gen!=elm.pollGeneration()||System.currentTimeMillis()>=expires||pollClock()-clock>=45000){cancelBetaExecution();done.accept(new JSONObject().put("source",executionSource).put("outcome","interrupted"));return;}
                            if(index==services.length){
                                JSONObject result=new JSONObject().put("source",executionSource).put("outcome",complete?"completed":"incomplete").put("startedAt",started).put("finishedAt",System.currentTimeMillis()).put("services",coverage).put("dtcs",codes);
                                cancelBetaExecution();done.accept(result);return;
                            }
                            if(!awaiting){
                                before=elm.faultReplyCount(services[index]);
                                if(!elm.requestLabFaultCodesOnce(services[index],gen)){cancelBetaExecution();done.accept(new JSONObject().put("source",executionSource).put("outcome","failed"));return;}
                                deadline=pollClock()+5000;awaiting=true;
                            }else if(elm.faultReplyCount(services[index])>before||pollClock()>=deadline){
                                boolean received=elm.faultReplyCount(services[index])>before;elm.cancelLabFaultCodes();
                                coverage.put(new JSONObject().put("status",labels[index]).put("received",received));complete&=received;
                                if(received){
                                    JSONArray tmp=new JSONArray();appendLotoTFaultCodes(tmp,labels[index],services[index]);
                                    for(int i=0;i<tmp.length();i++){String code=tmp.getJSONObject(i).optString("code");if(code.matches("[PBCU][0-9A-F]{4}")){if(codes.length()>=100){cancelBetaExecution();done.accept(new JSONObject().put("source",executionSource).put("outcome","failed"));return;}codes.put(new JSONObject().put("code",code).put("status",labels[index]));}}
                                }
                                index++;awaiting=false;
                            }
                            pollHandler.postDelayed(this,200);
                        }catch(Exception e){cancelBetaExecution();try{done.accept(new JSONObject().put("source",executionSource).put("outcome","failed"));}catch(Exception ignored){}}
                    }
                });
            }
            return true;
        }catch(Exception e){cancelBetaExecution();return false;}
    }
    private void resumeBetaAi(){
        if(!BetaAiCredential.enabled())return;
        if(mLoToTiAiClient!=null){mLoToTiAiClient.endTurn(true);mLoToTiAiClient.shutdown();mLoToTiAiClient=null;}
        betaCredential=BetaAiCredential.load(this);
        if(betaAi==null)betaAi=new BetaAiLink(this,new BetaAiLink.Host(){
            public JSONObject snapshot()throws Exception{return betaSnapshot();}
            public boolean safe(){return betaSafe();}
            public boolean start(JSONObject grant,java.util.function.Consumer<JSONObject> done){return startBetaExecution(grant,done);}
            public void cancel(){cancelBetaExecution();}
            public void result(String id){
                try{submitLoToTiAiRequest(new JSONObject().put("question","Interpret the validated diagnostic action result using get_diagnostic_action_result for action_id "+id+". Do not propose another test.").put("language",mLototLanguage),null,null);}
                catch(Exception e){publishLoToTiAiResult(false,null,"Diagnostic result accepted; interpretation unavailable.");}
            }
        });
        betaAi.resume(betaCredential);
    }

    private long chatGeneration;
    @Override public void endAiTurn(boolean newThread) {
        if(betaAi!=null)betaAi.newThread();
        if (pollSampling || pollDialogPending) return;
        if(enhancedElm!=null){prototypeActive=false;releaseEnhancedRail();}
        chatGeneration++;
        mLoToTiLastAiState=null;
        clearPollPermission();
        pollRequestContext=null;
        if(mLoToTiAiClient!=null)mLoToTiAiClient.endTurn(newThread);
    }
    private DTCDatabase mLoToTiDtcDatabase;
    private JSONObject mLoToTiLastAiState;
    private final PollAuthorization pollAuthorization=new PollAuthorization();
    private PrototypeMcpLink prototypeLink;
    private volatile String garageState="{}";
    public String getGarageStateJson(){return garageState;}
    public void submitGarageMaintenance(String json){
        try{
            if(json==null||json.length()>3000||prototypeLink==null)throw new IllegalArgumentException();
            JSONObject e=new JSONObject(json);
            JSONObject state=new JSONObject(garageState);
            boolean permitted=false;
            JSONArray records=state.optJSONArray("records");
            if(records!=null)for(int i=0;i<records.length();i++){
                JSONObject r=records.getJSONObject(i);
                if("physical".equals(r.optString("kind"))&&e.optString("record_id").equals(r.optString("id")))permitted=true;
            }
            if(!permitted||!e.optString("id").matches("[a-f0-9]{32}")||!prototypeLink.submitMaintenance(e))throw new IllegalArgumentException();
            state.remove("maintenance_result");state.put("maintenance_pending",e.optString("id"));garageState=state.toString();
        }catch(Exception ignored){
            // A rejected local submission is not a confirmed save.
        }
    }

    private String prototypeActionId="";
    private final String prototypeScanIdentity=java.util.UUID.randomUUID().toString();
    private boolean prototypeScanActive=false;
    private String prototypeScanSession(){
        return canPoll()&&prototypeTransportReady()
            ? prototypeScanIdentity+":"+CommService.elm.pollGeneration() : "";
    }
    private void prototypeDispatch(JSONObject action){
        if("scan_dtcs".equals(action.optString("kind")))prototypeScan(action);
        else if("enhanced_rail".equals(action.optString("kind")))prototypeEnhancedRail(action);
        else if(!action.has("kind"))prototypePoll(action);
    }
    private void prototypeScan(JSONObject action){
        String id=action.optString("id"), session=action.optString("session");
        if(!id.matches("[a-f0-9-]{36}")||id.equals(prototypeActionId))return;
        if(session.isEmpty()||!session.equals(prototypeScanSession()))return;
        prototypeActionId=id;
        try{
            if(action.length()!=3||prototypeScanActive||prototypeActive||pollSampling||pollDialogPending){
                prototypeLink.result(new JSONObject().put("id",id).put("session",session).put("outcome","busy"));return;
            }
            synchronized(mLototDiagnosticLock){
                if("scanning".equals(mLototFaultScanStatus)){
                    prototypeLink.result(new JSONObject().put("id",id).put("session",session).put("outcome","busy"));return;
                }
            }
            prototypeScanActive=true;
            final long started=System.currentTimeMillis(), deadline=pollClock()+85000;
            final String source=getLotoTVehicleIdentity().optString("source_type","unknown");
            requestLotoTFaultScan();
            pollHandler.post(new Runnable(){
                public void run(){
                    try{
                        boolean same=session.equals(prototypeScanSession());
                        JSONObject state=getLotoTDiagnosticState();
                        boolean finished=state.optLong("scanned_at")>=started&&!"scanning".equals(state.optString("scan_status"));
                        if(!same||!prototypeScanActive||finished||pollClock()>=deadline){
                            prototypeScanActive=false;
                            String outcome=!same?"interrupted":!finished?"timeout":
                                "ready".equals(state.optString("scan_status"))?"completed":"incomplete";
                            JSONObject out=new JSONObject().put("id",id).put("session",session)
                                .put("outcome",outcome).put("source",source).put("startedAt",started);
                            if(same&&finished){
                                out.put("finishedAt",state.optLong("scanned_at"));
                                out.put("dtcs",state.optJSONArray("dtcs"));
                                out.put("services",state.optJSONArray("scan_services"));
                                out.put("mil",state.opt("mil"));
                            }
                            prototypeLink.result(out);return;
                        }
                        pollHandler.postDelayed(this,250);
                    }catch(Exception ex){prototypeScanActive=false;}
                }
            });
        }catch(Exception e){prototypeScanActive=false;try{prototypeLink.result(new JSONObject().put("id",id).put("session",session).put("outcome","invalid_request"));}catch(Exception ignored){}}
    }
    private boolean prototypeActive=false;
    private ElmProt enhancedElm;
    private String enhancedLease="", enhancedProfile="", enhancedSafetyLease="";
    private void releaseEnhancedRail(){
        if(enhancedElm!=null){
            enhancedElm.releaseEnhancedRail(enhancedProfile,enhancedLease);
            enhancedElm.releaseAiPoll(enhancedSafetyLease);
        }
        enhancedElm=null;enhancedLease="";enhancedProfile="";enhancedSafetyLease="";
    }
    private boolean stationaryForEnhanced() {
        try{
            long now=System.currentTimeMillis(),speedAt=0,rpmAt=0;double speed=-1,rpm=-1;
            JSONArray rows=LotoTObdSignals.collect("obd");
            for(int i=0;i<rows.length();i++){
                JSONObject x=rows.getJSONObject(i);
                if(x.has("profile")||!"measured".equals(x.optString("availability"))||!(x.opt("value") instanceof Number))continue;
                long t=x.optLong("updated_at");
                if(t>now||now-t>6000)continue;
                if(x.optInt("pid")==0x0D&&"vehicle_speed".equals(x.optString("mnemonic"))&&java.util.Set.of("km/h","kph").contains(x.optString("unit").toLowerCase(Locale.ROOT))&&t>speedAt){speed=x.getDouble("value");speedAt=t;}
                if(x.optInt("pid")==0x0C&&"engine_speed".equals(x.optString("mnemonic"))&&java.util.Set.of("rpm","1/min","r/min","/min").contains(x.optString("unit").toLowerCase(Locale.ROOT))&&t>rpmAt){rpm=x.getDouble("value");rpmAt=t;}
            }
            return speedAt>0&&rpmAt>0&&Math.abs(speedAt-rpmAt)<=3000&&speed==0&&rpm>=0&&rpm<=2000;
        }catch(Exception ignored){return false;}
    }
    private String enhancedHash(String profile){
        return com.fr3ts0n.ecu.prot.obd.DiagnosticProfile.hash(profile.equals("audi_q3_cuwa")?"audi-cuwa.profile.tsv":"peugeot-edc17c10.profile.tsv");
    }
    private JSONObject enhancedCapability()throws Exception{
        if(!canPoll()||!prototypeTransportReady())return new JSONObject();
        String p=CommService.elm.enhancedRailProfile();
        if(p.isEmpty())return new JSONObject();
        String hash=enhancedHash(p);
        if(!hash.matches("[0-9a-f]{64}"))return new JSONObject();
        return new JSONObject().put("profile",p).put("profile_hash",hash)
            .put("validation","candidate_formula_unverified").put("topics",new JSONArray(java.util.List.of("rail_pressure")));
    }
    private void enhancedFailure(String id,String session,String outcome,String reason){
        try{prototypeLink.result(new JSONObject().put("id",id).put("session",session).put("outcome",outcome).put("reason",reason));}
        catch(Exception ignored){}
    }
    private void prototypeEnhancedRail(JSONObject action){
        String id=action.optString("id"),session=action.optString("session");
        if(!id.matches("[a-f0-9-]{36}")||id.equals(prototypeActionId)||session.isEmpty()||!session.equals(prototypeScanSession()))return;
        prototypeActionId=id;
        try{
            String profile=action.getString("profile"),hash=action.getString("profile_hash");
            int seconds=action.getInt("seconds");
            JSONObject cap=enhancedCapability();
            boolean scanning;
            synchronized(mLototDiagnosticLock){scanning="scanning".equals(mLototFaultScanStatus);}
            if(action.length()!=6||seconds<2||seconds>18){enhancedFailure(id,session,"invalid_request","invalid_action");return;}
            if(prototypeActive||prototypeScanActive||pollSampling||pollDialogPending||scanning){enhancedFailure(id,session,"busy","diagnostic_action_busy");return;}
            if(!profile.equals(cap.optString("profile"))||!hash.equals(cap.optString("profile_hash"))){enhancedFailure(id,session,"unavailable","profile_unavailable");return;}
            if(!stationaryForEnhanced()){enhancedFailure(id,session,"unavailable","stationary_evidence_missing");return;}
            final ElmProt elm=CommService.elm;
            final String safety=elm.grantAiPoll(java.util.List.of("rpm","speed"));
            if(safety==null){enhancedFailure(id,session,"busy","standard_safety_lease_unavailable");return;}
            enhancedElm=elm;enhancedSafetyLease=safety;enhancedProfile=profile;prototypeActive=true;
            final long prepareUntil=pollClock()+2500L;
            pollHandler.post(new Runnable(){
                public void run(){
                    if(!safety.equals(enhancedSafetyLease))return;
                    try{
                        JSONObject current=enhancedCapability();
                        if(!prototypeActive||elm!=CommService.elm||!session.equals(prototypeScanSession())||
                           !elm.aiPollActive(safety)||!profile.equals(current.optString("profile"))||
                           !hash.equals(current.optString("profile_hash"))||!stationaryForEnhanced()){
                            prototypeActive=false;releaseEnhancedRail();enhancedFailure(id,session,"interrupted","preflight_changed");return;
                        }
                        String token=elm.grantEnhancedRail(profile,(seconds+1)*1000L);
                        if(token==null){
                            if(pollClock()>=prepareUntil){prototypeActive=false;releaseEnhancedRail();enhancedFailure(id,session,"busy","adapter_busy");return;}
                            pollHandler.postDelayed(this,100);return;
                        }
                        enhancedLease=token;
                        collectEnhancedRail(elm,profile,hash,id,session,seconds,safety,token);
                    }catch(Exception e){prototypeActive=false;releaseEnhancedRail();enhancedFailure(id,session,"interrupted","preflight_exception");}
                }
            });
        }catch(Exception e){enhancedFailure(id,session,"invalid_request","invalid_action");}
    }
    private void collectEnhancedRail(ElmProt elm,String profile,String hash,String id,String session,int seconds,String safety,String token){
        try{
            final long start=System.currentTimeMillis(),until=pollClock()+seconds*1000L;
            final String source=getLotoTVehicleIdentity().optString("source_type","unknown");
            final java.util.Set<String> ids=profile.equals("audi_q3_cuwa")
                ?java.util.Set.of("VAG_7E0_1169","VAG_7E0_116A")
                :java.util.Set.of("PSA_C9_FUEL_PRESSURE_REFERENCE_VALUE","PSA_C9_MEASURED_FUEL_PRESSURE");
            final java.util.Map<String,JSONObject> latest=new java.util.LinkedHashMap<>();
            pollHandler.post(new Runnable(){
                public void run(){
                    try{
                        if(!token.equals(enhancedLease)||!safety.equals(enhancedSafetyLease))return;
                        boolean active=prototypeActive&&elm==CommService.elm&&session.equals(prototypeScanSession())
                            &&elm.aiPollActive(safety)&&elm.enhancedRailActive(profile,token)&&stationaryForEnhanced();
                        if(active){
                            JSONArray all=LotoTObdSignals.collect("obd");
                            for(int i=0;i<all.length();i++){
                                JSONObject x=all.getJSONObject(i);String k=x.optString("key");long t=x.optLong("updated_at");
                                if(ids.contains(k)&&t>start&&"measured".equals(x.optString("availability"))&&x.opt("value") instanceof Number
                                    &&"response_valid_formula_unverified".equals(x.optString("validation"))&&Double.isFinite(x.getDouble("value"))){
                                    JSONObject prev=latest.get(k);
                                    if(prev==null||prev.optLong("time")<t)latest.put(k,new JSONObject().put("id",k).put("time",t)
                                        .put("value",x.getDouble("value")).put("unit",x.optString("unit")));
                                }
                            }
                        }
                        if(!active||pollClock()>=until){
                            prototypeActive=false;releaseEnhancedRail();
                            prototypeLink.result(new JSONObject().put("id",id).put("session",session).put("source",source)
                                .put("outcome",!active?"interrupted":latest.size()==2?"completed":latest.isEmpty()?"no_new_readings":"incomplete")
                                .put("profile",profile).put("profile_hash",hash).put("validation","candidate_formula_unverified")
                                .put("startedAt",start).put("finishedAt",System.currentTimeMillis())
                                .put("readings",new JSONArray(active?latest.values():java.util.List.of())));
                            return;
                        }
                        pollHandler.postDelayed(this,250);
                    }catch(Exception e){prototypeActive=false;releaseEnhancedRail();try{prototypeLink.result(new JSONObject().put("id",id).put("session",session).put("outcome","interrupted"));}catch(Exception ignored){}}
                }
            });
        }catch(Exception e){prototypeActive=false;releaseEnhancedRail();enhancedFailure(id,session,"interrupted","collection_exception");}
    }

    private void startPrototypeLink(){
        if(!BuildConfig.APPLICATION_ID.endsWith(".field"))return;
        if(prototypeLink==null)prototypeLink=new PrototypeMcpLink(new PrototypeMcpLink.Host(){
            public JSONObject snapshot()throws Exception{return prototypeSnapshot();}
            public void action(JSONObject action){prototypeDispatch(action);}
            public void garage(JSONObject state){garageState=state.toString();}
        },new java.io.File(getFilesDir(),"garage-device.key"));
        prototypeLink.start();
    }
    private JSONObject prototypeSnapshot()throws Exception{
        boolean online=canPoll()&&prototypeTransportReady();
        JSONObject v=online?getLotoTVehicleIdentity():new JSONObject();
        String source=v.optString("source_type","unknown");
        if(!java.util.Set.of("dataset_replay","emulator","obd_session","demo").contains(source))source="unknown";
        String vehicle=v.optString("manufacturer","")+" "+v.optString("model","");
        JSONArray rows=new JSONArray();
        if(online){
            JSONArray a=LotoTObdSignals.collect("obd");
            for(int i=0;i<a.length()&&rows.length()<250;i++){
                JSONObject x=a.getJSONObject(i);
                if(!"measured".equals(x.optString("availability"))||!(x.opt("value") instanceof Number))continue;
                String id=x.optString("key");
                for(var e:PollDemand.MEASUREMENTS.entrySet()){
                    var m=e.getValue();
                    if(!x.has("profile")&&x.optInt("pid")==m.pid()&&m.mnemonic().equals(x.optString("mnemonic")))id=e.getKey();
                }
                rows.put(new JSONObject().put("id",id).put("value",x.getDouble("value")).put("time",x.optLong("updated_at")).put("unit",x.optString("unit")));
            }
        }
        return new JSONObject().put("device","note20-lab").put("connected",online).put("source",source)
            .put("vehicle",vehicle.trim()).put("available",new JSONArray(prototypeAvailable())).put("readings",rows).put("scan_session",prototypeScanSession()).put("enhanced_capability",enhancedCapability()).put("garage_fixture","dataset_replay".equals(source)?v.optString("source",""):"");
    }
    private boolean prototypeTransportReady(){
        if(CommService.elm==null)return false;
        var st=CommService.elm.getStatus();
        return st==ElmProt.STAT.CONNECTED||st==ElmProt.STAT.NODATA;
    }
    private java.util.List<String> prototypeAvailable(){
        var out=new java.util.ArrayList<String>();
        if(canPoll()&&prototypeTransportReady()){
            var supported=CommService.elm.supportedLivePids();
            for(var e:PollDemand.MEASUREMENTS.entrySet())if(supported.contains(e.getValue().pid()))out.add(e.getKey());
            java.util.Collections.sort(out);
        }
        return out;
    }
    private void prototypePoll(JSONObject action){
        String id=action.optString("id");
        if(!id.matches("[a-f0-9-]{36}")||id.equals(prototypeActionId))return;
        prototypeActionId=id;
        try{
            var ids=pollIds(action.getJSONArray("measurements"));
            int seconds=action.getInt("seconds");
            if(seconds<2||seconds>20||prototypeActive||prototypeScanActive||pollSampling||pollDialogPending||!canPoll()||!prototypeAvailable().containsAll(ids)){
                prototypeLink.result(new JSONObject().put("id",id).put("outcome","unavailable"));return;
            }
            String lease=CommService.elm.grantAiPoll(ids);
            if(lease==null){prototypeLink.result(new JSONObject().put("id",id).put("outcome","busy"));return;}
            long gen=CommService.elm.pollGeneration(),start=System.currentTimeMillis(),until=pollClock()+seconds*1000L;
            String source=getLotoTVehicleIdentity().optString("source_type","unknown");
            var samples=new java.util.LinkedHashMap<String,PollSamples>();
            for(String m:ids)samples.put(m,new PollSamples());
            prototypeActive=true;
            pollHandler.post(new Runnable(){
                public void run(){
                    boolean active=prototypeActive&&canPoll()&&CommService.elm.pollGeneration()==gen&&CommService.elm.aiPollActive(lease);
                    if(!active||pollClock()>=until){
                        prototypeActive=false;
                        if(CommService.elm!=null&&CommService.elm.aiPollActive(lease))CommService.elm.revokeAiPoll();
                        try{
                            JSONArray out=new JSONArray();
                            boolean any=false;
                            for(String m:ids){PollSamples ps=samples.get(m);out.put(ps.json(m));any|=ps.count>0;}
                            prototypeLink.result(new JSONObject().put("id",id).put("source",source).put("outcome",active?(any?"completed":"no_new_readings"):"interrupted").put("samples",out));
                        }catch(Exception ignored){}
                        return;
                    }
                    try{
                        JSONArray a=LotoTObdSignals.collect("obd");
                        for(int i=0;i<a.length();i++){
                            JSONObject x=a.getJSONObject(i);long t=x.optLong("updated_at");
                            if(t<=start||x.has("profile")||!"measured".equals(x.optString("availability"))||!(x.opt("value") instanceof Number))continue;
                            for(String k:ids){var m=PollDemand.MEASUREMENTS.get(k);if(x.optInt("pid")==m.pid()&&m.mnemonic().equals(x.optString("mnemonic")))samples.get(k).add(t,x.getDouble("value"),x.optString("unit"));}
                        }
                    }catch(Exception ignored){}
                    pollHandler.postDelayed(this,500);
                }
            });
        }catch(Exception e){try{prototypeLink.result(new JSONObject().put("id",id).put("outcome","invalid_request"));}catch(Exception ignored){}}
    }

    private boolean pollDialogPending=false;
    private boolean pollSampling=false;
    private boolean pollCancelled=false;
    private JSONObject pollRequestContext;
    private final Handler pollHandler=new Handler(Looper.getMainLooper());
    private static long pollClock(){return android.os.SystemClock.elapsedRealtime();}
    private boolean canPoll(){
        return !isFinishing()&&!isDestroyed()&&"live".equals(mLototStatus)&&CommService.elm!=null&&!ElmProt.runDemo
            &&CommService.elm.getService()==ObdProt.OBD_SVC_DATA
            &&!"recording".equals(com.fr3ts0n.ecu.prot.obd.GuidedCapture.status());
    }
    private java.util.List<String> pollAvailable(){
        java.util.List<String> out=new java.util.ArrayList<>();
        if(canPoll()&&CommService.elm.getStatus()==ElmProt.STAT.CONNECTED){
            java.util.Set<Integer> supported=CommService.elm.supportedLivePids();
            for(var e:PollDemand.MEASUREMENTS.entrySet())if(supported.contains(e.getValue().pid()))out.add(e.getKey());
            java.util.Collections.sort(out);
        }
        return out;
    }
    private static java.util.List<String> pollIds(JSONArray arr)throws Exception{
        if(arr==null||arr.length()<1||arr.length()>3)throw new IllegalArgumentException("scope");
        java.util.List<String> out=new java.util.ArrayList<>();
        for(int i=0;i<arr.length();i++)out.add(arr.getString(i));
        if(!PollAuthorization.valid(out))throw new IllegalArgumentException("scope");
        return out;
    }
    private void clearPollPermission(){
        if(enhancedElm!=null){prototypeActive=false;releaseEnhancedRail();}
        pollAuthorization.clear();
        if(CommService.elm!=null)CommService.elm.revokeAiPoll();
        if(pollSampling)pollCancelled=true;
    }
    @Override public void cancelLoToTiAiPoll(){clearPollPermission();}
    @Override public void setLotoTViewPollDemand(String json){
        try{
            if(CommService.elm==null||json==null||json.length()>1024)return;
            JSONArray a=new JSONArray(json);
            if(a.length()>64)return;
            java.util.Set<Integer> ids=new java.util.HashSet<>();
            for(int i=0;i<a.length();i++){
                Object v=a.get(i);if(!(v instanceof Integer)||((Integer)v)<1||((Integer)v)>255)return;
                ids.add((Integer)v);
            }
            if(ids.isEmpty()||canPoll())CommService.elm.setViewPollDemand(ids);
        }catch(Exception ignored){}
    }
    private JSONObject pollState(JSONObject grant,JSONObject result)throws Exception{
        JSONObject state=new JSONObject().put("available",new JSONArray(pollAvailable())).put("scanSession",prototypeScanSession());
        if(grant!=null)state.put("grant",grant);
        if(result!=null)state.put("result",result);
        return state;
    }
    private void nativePollStatus(String status){
        try{publishLoToTiAiState(getLoToTiAiClient().getState().put("status",status));}catch(Exception ignored){}
    }
    private void handlePollConsent(JSONObject request,JSONObject action)throws Exception{
        if(pollSampling||pollDialogPending||action.length()!=4||!action.has("context")||CommService.elm==null)throw new IllegalArgumentException("permission");
        JSONObject context=action.getJSONObject("context");
        String decision=context.optString("decision");
        if(context.length()!=1||(!"allow".equals(decision)&&!"deny".equals(decision))||!decision.equals(action.optString("sourceComponentId")))throw new IllegalArgumentException("decision");
        var p=pollAuthorization.proposal(action.optString("surfaceId"),CommService.elm.pollGeneration(),pollClock());
        if(p==null)throw new IllegalArgumentException("expired permission");
        if("deny".equals(decision)){pollAuthorization.clear();submitLoToTiAiRequest(request,null,null);return;}
        if(!canPoll()||!pollAvailable().containsAll(p.ids())){declinePoll(request);return;}
        pollDialogPending=true;
        nativePollStatus("awaiting_consent");
        StringBuilder labels=new StringBuilder();
        for(String id:p.ids())labels.append("• ").append(LinguisticLabels.measurement(this,id)).append("\n");
        new AlertDialog.Builder(this).setTitle(LinguisticLabels.text(this, R.string.ling_poll_title))
            .setMessage(labels+LinguisticLabels.text(this, R.string.ling_poll_body))
            .setNegativeButton(LinguisticLabels.text(this, R.string.ling_decline),(d,w)->declinePoll(request))
            .setOnCancelListener(d->declinePoll(request))
            .setPositiveButton(LinguisticLabels.text(this, R.string.ling_allow),(d,w)->{
                pollDialogPending=false;
                try{
                    if(!canPoll()||!pollAvailable().containsAll(p.ids())){declinePoll(request);return;}
                    var g=pollAuthorization.approve(p,CommService.elm.pollGeneration(),pollClock());
                    if(g==null){declinePoll(request);return;}
                    JSONObject grant=new JSONObject().put("grantId",g.token()).put("measurements",new JSONArray(g.ids()));
                    pollRequestContext=request;
                    submitLoToTiAiRequest(request,grant,null);
                }catch(Exception e){clearPollPermission();publishLoToTiAiResult(false,null,LinguisticLabels.text(this, R.string.ling_permission_expired));}
            }).show();
    }
    private void declinePoll(JSONObject request){
        pollDialogPending=false;clearPollPermission();
        try{
            JSONObject action=request.getJSONObject("action");
            action.put("sourceComponentId","deny").put("context",new JSONObject().put("decision","deny"));
            request.put("question","I declined the measurement permission.");
            submitLoToTiAiRequest(request,null,null);
        }catch(Exception e){publishLoToTiAiResult(false,null,"Permission declined.");}
    }
    private static final class PollSamples{
        long first,last;int count;double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY,sum;
        String unit="";
        void add(long t,double v,String u){
            if(t<=last||count>=60||!Double.isFinite(v))return;
            if(count==0)first=t;last=t;count++;min=Math.min(min,v);max=Math.max(max,v);sum+=v;unit=u;
        }
        JSONObject json(String id)throws Exception{
            return new JSONObject().put("id",id).put("count",count).put("unit",unit)
              .put("firstAt",count==0?JSONObject.NULL:first).put("lastAt",count==0?JSONObject.NULL:last)
              .put("min",count==0?JSONObject.NULL:min).put("max",count==0?JSONObject.NULL:max)
              .put("average",count==0?JSONObject.NULL:sum/count);
        }
    }
    private void startApprovedPoll(JSONObject execution)throws Exception{
        if(CommService.elm==null||pollSampling)throw new IllegalArgumentException("poll unavailable");
        var ids=pollIds(execution.getJSONArray("measurements"));
        var grant=pollAuthorization.claim(execution.getString("grantId"),ids,CommService.elm.pollGeneration(),pollClock());
        if(grant==null)throw new IllegalArgumentException("invalid poll grant");
        final JSONObject original=pollRequestContext;pollRequestContext=null;
        final String source=getLotoTVehicleIdentity().optString("source_type","obd_session");
        final long started=System.currentTimeMillis(), startClock=pollClock();
        final java.util.Map<String,PollSamples> samples=new java.util.LinkedHashMap<>();
        for(String id:ids)samples.put(id,new PollSamples());
        final String lease=canPoll()?CommService.elm.grantAiPoll(ids):null;
        pollSampling=true;pollCancelled=false;
        nativePollStatus("sampling");
        pollHandler.post(new Runnable(){
            @Override public void run(){
                boolean connected=canPoll()&&CommService.elm.pollGeneration()==grant.generation();
                boolean expired=pollClock()-startClock>=PollDemand.LEASE_MS;
                if(pollCancelled||!connected||lease==null||expired||!CommService.elm.aiPollActive(lease)){
                    String outcome=pollCancelled?"cancelled":!connected?"disconnected":lease==null?"unavailable":expired?"completed":"interrupted";
                    finishApprovedPoll(grant,original,source,started,samples,outcome);return;
                }
                try{
                    JSONArray a=LotoTObdSignals.collect("obd");
                    for(int i=0;i<a.length();i++){
                        JSONObject sig=a.getJSONObject(i);
                        if(sig.has("profile")||!"measured".equals(sig.optString("availability"))||!"obd".equals(sig.optString("source")))continue;
                        long time=sig.optLong("updated_at",0);if(time<=started)continue;
                        for(String id:ids){
                            var m=PollDemand.MEASUREMENTS.get(id);
                            if(sig.optInt("pid",-1)==m.pid()&&m.mnemonic().equals(sig.optString("mnemonic"))&&sig.opt("value") instanceof Number)
                                samples.get(id).add(time,sig.getDouble("value"),sig.optString("unit",""));
                        }
                    }
                }catch(Exception ignored){}
                pollHandler.postDelayed(this,500);
            }
        });
    }
    private void finishApprovedPoll(PollAuthorization.Grant grant,JSONObject original,String source,long started,java.util.Map<String,PollSamples> samples,String outcome){
        if(CommService.elm!=null)CommService.elm.revokeAiPoll();
        pollSampling=false;pollCancelled=false;
        try{
            JSONArray readings=new JSONArray();boolean measured=false;
            for(String id:grant.ids()){PollSamples m=samples.get(id);measured|=m.count>0;readings.put(m.json(id));}
            if("completed".equals(outcome)&&!measured)outcome="no_new_readings";
            JSONObject result=new JSONObject().put("grantId",grant.token()).put("measurements",new JSONArray(grant.ids()))
                .put("source",source).put("startedAt",started).put("finishedAt",System.currentTimeMillis()).put("outcome",outcome).put("samples",readings);
            if(isFinishing()||isDestroyed())return;
            JSONObject state=getLoToTiAiClient().getState().put("status","ready").put("protocol","native-poll")
                .put("text","Read-only measurement collection: "+outcome.replace('_',' ')).put("interaction",JSONObject.NULL).put("pollEvidence",result);
            publishLoToTiAiState(state);
            JSONObject next=new JSONObject().put("question","Interpret the approved native measurement tool result. Do not invent readings.")
                .put("context",original==null?"":original.optString("context",""))
                .put("language",original==null?mLototLanguage:original.optString("language",mLototLanguage));
            submitLoToTiAiRequest(next,null,result);
        }catch(Exception e){publishLoToTiAiResult(false,null,"Measurement result unavailable.");}
    }

    private final Object mLototDiagnosticLock = new Object();
    private String mLototFaultScanStatus = "idle";
    private long mLototFaultScanAt = 0L;
    private JSONArray mLototScannedDtcs = new JSONArray();
    private JSONArray mLototScanServices = new JSONArray();
    private boolean mLototVehicleIdentityRequested = false;
    private int mLototVehicleIdentityAttempts = 0;
    private static final int LOTOT_VEHICLE_IDENTITY_MAX_ATTEMPTS = 3;
    private static final long LOTOT_VEHICLE_IDENTITY_RETRY_MS = 1500L;
    private static final Pattern LOTOTI_DTC_PATTERN = Pattern.compile("(?i)\\b[PBCU][0-9A-F]{4}\\b");
    private static final Pattern LOTOTI_VIN_PATTERN = Pattern.compile("^[A-HJ-NPR-Z0-9]{17}$");
    private boolean mLototReady = false;
    private String mLototStatus = "offline";
    private String mLototLanguage = "en";
    private String mLototUiUrl = "file:///android_asset/lotot/index.html";
    private boolean mLototDevFallback;
    private UiOtaStore mUiOtaStore;
    private int mUiOtaRevision;
    private LotoTBluetoothManager mLototBluetoothManager;
    private LotoTGatewayService mLototGateway;
    private boolean mLototGatewayBound;
    private boolean mLototGatewayBinding;
    private final Handler mLototGatewayHandler = new Handler(Looper.getMainLooper());
    private final ServiceConnection mLototGatewayConnection = new ServiceConnection()
    {
        @Override public void onServiceConnected(ComponentName name, IBinder service)
        {
            LotoTGatewayService.LocalBinder binder = (LotoTGatewayService.LocalBinder) service;
            mLototGateway = binder.getService();
            mLototGatewayBound = true;
            mLototGateway.addListener(MainActivity.this);
            mLototGateway.attachUi(mHandler);
            mLototGateway.refreshForegroundService();
            restoreRememberedLotoTBluetooth();
            mCommService = mLototGateway.getTransport();
            if (mLototGateway.hasVehicleSession())
            {
                CommService.medium = mLototGateway.getTransportMedium();
                mLototConnectedAddress = mLototGateway.getDeviceAddress();
                mLototConnectedMedium = mLototGateway.getDeviceMedium();
                mConnectedDeviceName = mLototGateway.getDeviceName();
                mLototSelectedDeviceName = mConnectedDeviceName;
                mode = MODE.ONLINE;
                mLototStatus = mLototGateway.getSessionStatus();
                obdService = CommService.elm.getService();
                publishLotoTStatus();
                publishLotoTBluetoothState();
            }
            publishLotoTBuiltinState();
            publishLotoTTelemetry();
        }

        @Override public void onServiceDisconnected(ComponentName name)
        {
            if (mLototGateway != null) mLototGateway.removeListener(MainActivity.this);
            mLototGateway = null;
            mLototGatewayBound = false;

        }
    };
    private void restoreRememberedLotoTBluetooth() {
        if (mLototGateway == null || mLototGateway.hasVehicleSession()
                || prefs == null || !prefs.getBoolean(LotoTGatewayService.AUTO_BT, true)
                || prefs.getInt(PREF_LOTOT_ONBOARDING_VERSION, 0) == 0) return;
        String address = prefs.getString(LotoTGatewayService.BT_ADDRESS, null);
        String medium = prefs.getString(LotoTGatewayService.BT_MEDIUM, null);
        if (address == null) {
            if (CommService.medium != CommService.MEDIUM.BLUETOOTH && CommService.medium != CommService.MEDIUM.BLE) return;
            address = prefs.getString(PRESELECT.LAST_DEV_ADDRESS.toString(), null);
            medium = CommService.medium == CommService.MEDIUM.BLE
                    ? LotoTBluetoothManager.MEDIUM_BLE : LotoTBluetoothManager.MEDIUM_CLASSIC;
        }
        if (!BluetoothAdapter.checkBluetoothAddress(address)) return;
        mLototLastDeviceAddress = address;
        mLototLastDeviceMedium = medium;
        mLototLastDeviceName = prefs.getString(LotoTGatewayService.BT_NAME, getString(R.string.lotot_obd_adapter));
        mLototManualDisconnect = false;
        mLototGateway.restoreRememberedBluetooth(address, medium, mLototLastDeviceName);
    }

    private void syncGatewayTransport() {
        if (mLototGateway == null || !mLototGateway.hasVehicleSession()) return;
        mCommService = mLototGateway.getTransport();
        mLototConnectedAddress = mLototGateway.getDeviceAddress();
        mLototConnectedMedium = mLototGateway.getDeviceMedium();
        mLototSelectedDeviceName = mLototGateway.getDeviceName();
    }

    private String mLototBluetoothMedium = LotoTBluetoothManager.MEDIUM_CLASSIC;
    private String mLototBluetoothError = null;
    private String mLototPendingBluetoothAction = null;
    private String mLototPendingBluetoothAddress = null;
    private String mLototSelectedDeviceName = null;
    private String mLototConnectedAddress = null;
    private String mLototConnectedMedium = null;
    private String mLototLastDeviceName = null;
    private String mLototLastDeviceAddress = null;
    private String mLototLastDeviceMedium = null;
    private boolean mLototManualDisconnect = false;
    private boolean mLototLossLatched = false;
    private boolean mLototWatchdogTriggered = false;
    private long mLototLastDebugLog = 0L;
    private long mLototLastNativeListUpdate = 0L;
    private long mLototLastFullTelemetryUpdate = 0L;
    private long mLototLastFastCadenceLog = 0L;
    private int mLototFastPublishCount = 0;
    /**
     * current data view mode
     */
    private DATA_VIEW_MODE dataViewMode = DATA_VIEW_MODE.LIST;
    /**
     * AutoHider for the toolbar
     */
    private AutoHider toolbarAutoHider;
    /**
     * ExecutorService for background I/O operations
     */
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    /**
     * log file handler
     */
    private FileHandler logFileHandler;
    /**
     * current OBD service
     */
    private int obdService = ElmProt.OBD_SVC_NONE;
    /**
     * current operating mode
     */
    private MODE mode = MODE.OFFLINE;
    /**
     * Handle message requests using modern Handler implementation
     * Compatible with both old and new Android versions
     */
    @SuppressLint("HandlerLeak")
    private transient final Handler mHandler = new Handler(Looper.getMainLooper())
    {
        @Override
        public void handleMessage(Message msg)
        {
            try
            {
                PropertyChangeEvent evt;

                // log trace message for received handler notification event
                log.log(Level.FINEST, String.format("Handler notification: %s", msg.toString()));

                switch (msg.what)
                {
                    case MESSAGE_STATE_CHANGE:
                        // log trace message for received handler notification event
                        log.log(Level.FINEST, String.format("State change: %s", msg.toString()));
                        switch ((CommService.STATE) msg.obj)
                        {
                            case CONNECTED:
                                syncGatewayTransport();
                                onConnect();
                                break;

                            case CONNECTING:
                                syncGatewayTransport();
                                setStatus(R.string.title_connecting);
                                setLotoTStatus("connecting");
                                publishLotoTBluetoothState();
                                break;

                            default:
                                onDisconnect();
                                break;
                        }
                        break;

                    case MESSAGE_FILE_WRITTEN:
                        break;

                    // data has been read - finish up
                    case MESSAGE_FILE_READ:
                        // set listeners for data structure changes
                        setDataListeners();
                        // set adapters data source to loaded list instances
                        mPidAdapter.setPvList(ObdProt.PidPvs);
                        mVidAdapter.setPvList(ObdProt.VidPvs);
                        mTidAdapter.setPvList(ObdProt.VidPvs);
                        mDfcAdapter.setPvList(ObdProt.tCodes);
                        // set OBD data mode to the one selected by input file
                        setObdService(CommService.elm.getService(), getString(R.string.saved_data));
                        // Check if last data selection shall be restored
                        if (obdService == ObdProt.OBD_SVC_DATA)
                        {
                            checkToRestoreLastDataSelection();
                            checkToRestoreLastViewMode();
                        }
                        break;

                    case MESSAGE_DEVICE_NAME:
                        // save the connected device's name
                        mConnectedDeviceName = msg.getData().getString(DEVICE_NAME);
                        if (mConnectedDeviceName == null || mConnectedDeviceName.trim().isEmpty())
                        {
                            mConnectedDeviceName = mLototSelectedDeviceName;
                        }
                        Toast.makeText(getApplicationContext(),
                                getString(R.string.connected_to) + mConnectedDeviceName,
                                Toast.LENGTH_SHORT).show();
                        publishLotoTBluetoothState();
                        break;

                    case MESSAGE_CONNECTION_LOST:
                        if (!mLototManualDisconnect)
                        {
                            mLototLossLatched = true;
                            mLototBluetoothError = getLotoTConnectionLostMessage();
                            setLotoTStatus("lost");
                        }
                        break;

                    case MESSAGE_TOAST:
                        String toastMessage = msg.getData().getString(TOAST);
                        Toast.makeText(getApplicationContext(), toastMessage, Toast.LENGTH_SHORT).show();
                        if (getString(R.string.unabletoconnect).equals(toastMessage))
                        {
                            mLototBluetoothError = getString(R.string.lotot_bt_unable);
                        }
                        else if (getString(R.string.connectionlost).equals(toastMessage))
                        {
                            if (!mLototManualDisconnect)
                            {
                                mLototLossLatched = true;
                                mLototBluetoothError = getLotoTConnectionLostMessage();
                                setLotoTStatus("lost");
                            }
                        }
                        else
                        {
                            mLototBluetoothError = toastMessage;
                        }
                        publishLotoTBluetoothState();
                        break;

                    case MESSAGE_DATA_ITEMS_CHANGED:
                        PvChangeEvent event = (PvChangeEvent) msg.obj;
                        switch (event.getType())
                        {
                            case PvChangeEvent.PV_ADDED:
                                currDataAdapter.setPvList(currDataAdapter.pvs);
                                try
                                {
                                    if (event.getSource() == ObdProt.PidPvs)
                                    {
                                        // append plugin measurements to data list
                                        currDataAdapter.addAll(mPluginPvs.values());
                                        // Check if last data selection shall be restored
                                        checkToRestoreLastDataSelection();
                                        checkToRestoreLastViewMode();
                                    }
                                } catch (Exception e)
                                {
                                    log.log(Level.FINER, "Error adding PV", e);
                                }
                                break;

                            case PvChangeEvent.PV_CLEARED:
                                currDataAdapter.clear();
                                break;
                        }
                        break;

                    case MESSAGE_UPDATE_VIEW:
                        if(!lototiUiResumed)break;
                        long lototNow = System.currentTimeMillis();

                        if (!isLotoTDashboardVisible() && lototNow - mLototLastNativeListUpdate >= NATIVE_LIST_UPDATE_TIME)
                        {
                            getListView().invalidateViews();
                            mLototLastNativeListUpdate = lototNow;
                        }
                        publishLotoTFastTelemetry();
                        if (lototNow - mLototLastFullTelemetryUpdate >= FULL_TELEMETRY_UPDATE_TIME)
                        {
                            publishLotoTTelemetry();
                            mLototLastFullTelemetryUpdate = lototNow;
                        }
                        break;

                    // handle state change in OBD protocol
                    case MESSAGE_OBD_STATE_CHANGED:
                        evt = (PropertyChangeEvent) msg.obj;
                        ElmProt.STAT state = (ElmProt.STAT) evt.getNewValue();
                        /* Show ELM status only in ONLINE mode */
                        if (getMode() != MODE.DEMO)
                        {
                            setStatus(getResources().getStringArray(R.array.elmcomm_states)[state
                                    .ordinal()]);
                        }
                        // if last selection shall be restored ...
                        if(state==ElmProt.STAT.DISCONNECTED||state==ElmProt.STAT.STOPPED||state==ElmProt.STAT.INITIALIZING){
                            lototiDetectedElm=null;lototiDetectedEcus=java.util.Collections.emptySet();
                        }
                        if (state == ElmProt.STAT.ECU_DETECTED
                                && obdService == ObdProt.OBD_SVC_NONE)
                        {
                            if (CommService.elm.getService() != ObdProt.OBD_SVC_DATA)
                                setObdService(ObdProt.OBD_SVC_DATA, getString(R.string.obd_data));
                            else obdService = ObdProt.OBD_SVC_DATA;
                            showLotoTDashboard();
                        }
                        else if (istRestoreWanted(PRESELECT.LAST_SERVICE))
                        {
                            if (state == ElmProt.STAT.ECU_DETECTED)
                            {
                                setObdService(prefs.getInt(PRESELECT.LAST_SERVICE.toString(), 0),
                                        null);
                            }
                        }
                        // Vehicle identity is requested after the first decoded
                        // live Mode-01 telemetry frame. Requesting it here is too
                        // early on some ELM transports because service selection is
                        // still transitioning when ECU_DETECTED fires.
                        break;

                    // handle change in number of fault codes
                    case MESSAGE_OBD_NUMCODES:
                        evt = (PropertyChangeEvent) msg.obj;
                        setNumCodes((Integer) evt.getNewValue());
                        break;

                    // handle ECU detection event
                    case MESSAGE_OBD_ECUS:
                        evt = (PropertyChangeEvent) msg.obj;
                        if(evt.getSource()==CommService.elm)selectEcu((Set<Integer>) evt.getNewValue());
                        break;

                    // handle negative result code from OBD protocol
                    case MESSAGE_OBD_NRC:
                        // show error dialog ...
                        if(! ignoreNrcs)
                        {
                            evt = (PropertyChangeEvent) msg.obj;
                            ObdProt.NRC nrc = (ObdProt.NRC) evt.getOldValue();
                            String nrcMsg = (String) evt.getNewValue();
                            switch (nrc.disp)
                            {
                                case ERROR:
                                    dlgBuilder
                                        .setIcon(android.R.drawable.ic_dialog_alert)
                                        .setTitle(R.string.obd_error)
                                        .setMessage(nrcMsg)
                                        .setPositiveButton(null, null)
                                        .show();
                                    break;
                                // Display warning (with confirmation)
                                case WARN:
                                    dlgBuilder
                                        .setIcon(android.R.drawable.ic_dialog_info)
                                        .setTitle(R.string.obd_error)
                                        .setMessage(nrcMsg)
                                        .setPositiveButton(null, null)
                                        .show();
                                    break;
                                // Display notification (no confirmation)
                                case NOTIFY:
                                    Toast.makeText(getApplicationContext(),
                                        nrcMsg,
                                        Toast.LENGTH_SHORT).show();
                                    break;

                                case HIDE:
                                default:
                                    // intentionally ignore
                            }
                        }
                        break;

                    // set toolbar visibility
                    case MESSAGE_TOOLBAR_VISIBLE:
                        Boolean visible = (Boolean) msg.obj;
                        // log action
                        log.fine(String.format("ActionBar: %s", visible ? "show" : "hide"));
                        // set action bar visibility
                        ActionBar ab = getSupportActionBar();
                        if (ab != null)
                        {
                            if (visible && !isLotoTDashboardVisible())
                            {
                                ab.show();
                            } else
                            {
                                ab.hide();
                            }
                        }
                        break;
                }
            } catch (Exception ex)
            {
                log.log(Level.SEVERE, "Error in mHandler", ex);
            }
        }
    };

    /**
     * Set fixed PIDs for protocol to specified list of PIDs
     *
     * @param pidNumbers List of PIDs
     */
    public static void setFixedPids(Set<Integer> pidNumbers)
    {
        int[] pids = new int[pidNumbers.size()];
        int i = 0;
        for (Integer pidNum : pidNumbers)
        {
            pids[i++] = pidNum;
        }
        Arrays.sort(pids);
        // set protocol fixed PIDs
        ObdProt.setFixedPid(pids);
    }

    @Override
    protected void attachBaseContext(Context newBase)
    {
        super.attachBaseContext(SettingsActivity.wrapLocale(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        // Apply locale before anything else
        SettingsActivity.applyLocale(this);

        // for compatibility with newer SDK builds
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(PRIORITY_DEFAULT, new OnBackInvokedCallback() {
                @Override
                public void onBackInvoked() {
                    onBackPressed();
                }
            });
        }
        requestWindowFeature(Window.FEATURE_PROGRESS);

        // get preferences
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        setNightMode(prefs.getBoolean(NIGHT_MODE, false));

        // instantiate superclass
        super.onCreate(savedInstanceState);

        dlgBuilder = new AlertDialog.Builder(this);

        // get preferences
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        // register for later changes
        prefs.registerOnSharedPreferenceChangeListener(this);

        // Overlay feature has to be set before window content is set
        if (prefs.getBoolean(PREF_AUTOHIDE, false)
                && prefs.getBoolean(PREF_OVERLAY, false))
        {
            getWindow().requestFeature(Window.FEATURE_ACTION_BAR_OVERLAY);
        }

        // Set up all data adapters
        mPidAdapter = new ObdItemAdapter(this, R.layout.obd_item, ObdProt.PidPvs);
        mVidAdapter = new VidItemAdapter(this, R.layout.obd_item, ObdProt.VidPvs);
        mTidAdapter = new TidItemAdapter(this, R.layout.obd_item, ObdProt.VidPvs);
        mDfcAdapter = new DfcItemAdapter(this, R.layout.obd_item, ObdProt.tCodes);
        mPluginDataAdapter = new PluginDataAdapter(this, R.layout.obd_item, mPluginPvs);
        currDataAdapter = mPidAdapter;

        // get list view
        mListView = getWindow().getLayoutInflater().inflate(R.layout.obd_list, null);
        mLototBluetoothManager = new LotoTBluetoothManager(this, this);
        mLototLanguage = SettingsActivity.getResolvedLanguage(this);
        initializeLotoTDashboard();
        // Bind first; foreground execution begins only after a user-enabled
        // background capability or an explicit vehicle session requires it.
        mLototGatewayBinding = bindService(new Intent(this, LotoTGatewayService.class),
                mLototGatewayConnection, Context.BIND_AUTO_CREATE);
        applyLotoTSystemBars(prefs.getString(PREF_LOTOT_THEME, "dark"));

        // Log program startup
        log.info(String.format("%s %s starting",
                getString(R.string.app_name),
                getString(R.string.app_version)));

        // update all settings from preferences
        onSharedPreferenceChanged(prefs, null);


        // set up logging system
        setupLoggers();

        // create file helper instance
        fileHelper = new FileHelper(this);
        // set listeners for data structure changes
        setDataListeners();
        // automate elm status display
        CommService.elm.addPropertyChangeListener(this);

        // set up action bar
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null)
        {
            actionBar.setDisplayShowTitleEnabled(true);
            actionBar.hide(); // The dashboard supplies its own header and tools entry.
        }
        // start automatic toolbar hider
        setAutoHider(prefs.getBoolean(PREF_AUTOHIDE, false));

        // Open the LotoT dashboard while AndrOBD keeps ownership of connection and protocol state.
        showLotoTDashboard();
        
        // Ensure menus are properly created and visible
        invalidateOptionsMenu();

        // handle VIEW file intent
        if("android.intent.action.VIEW".equals(getIntent().getAction()) && BuildConfig.LOTOTI_DEVELOPMENT_OTA) {
            setMode(MODE.FILE);
            Uri uri = getIntent().getData();
            loadDataFromUri(uri);
            return;
        }

        // override comm medium with USB connect intent
        if ("android.hardware.usb.action.USB_DEVICE_ATTACHED".equals(getIntent().getAction()))
        {
            CommService.medium = CommService.MEDIUM.USB;
        }

        // Bluetooth restoration is deferred until the service is bound.
        // USB attach intents still initialise immediately because the device action is explicit.
        if ("android.hardware.usb.action.USB_DEVICE_ATTACHED".equals(getIntent().getAction()))
        {
            initSelectedMode();
        }
        else
        {
            mode = MODE.OFFLINE;
            setLotoTStatus("offline");
        }
    }

    /**
     * Initialize selected operation mode mode
     */
    protected void initSelectedMode()
    {
        try
        {
            switch (CommService.medium) {
                case DEMO:
                    setMode(MODE.DEMO);
                    break;

                case BLE:
                case BLUETOOTH:
                    // Get local Bluetooth adapter
                    mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
                    log.fine("Adapter: " + mBluetoothAdapter);

                    // Collect missing BT/location permissions and request them all at once
                    ArrayList<String> missingPermissions = new ArrayList<>();
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        // API 31+: new Bluetooth permissions replace location for scanning
                        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                            log.warning("permission.BLUETOOTH_SCAN missing");
                            missingPermissions.add(Manifest.permission.BLUETOOTH_SCAN);
                        }
                        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                            log.warning("permission.BLUETOOTH_CONNECT missing");
                            missingPermissions.add(Manifest.permission.BLUETOOTH_CONNECT);
                        }
                    } else {
                        // API 23-30: location permission required for BT/BLE scan
                        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                            log.warning("permission.ACCESS_FINE_LOCATION missing");
                            missingPermissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
                        }
                    }
                    if (!missingPermissions.isEmpty()) {
                        ActivityCompat.requestPermissions(this, missingPermissions.toArray(new String[0]), REQUEST_BT_PERMISSIONS);
                        return;
                    }

                    // If BT is not on, request that it be enabled.
                    if (getMode() != MODE.DEMO && mBluetoothAdapter != null)
                    {
                        // remember initial bluetooth state
                        initialBtStateEnabled = mBluetoothAdapter.isEnabled();
                        if (!initialBtStateEnabled)
                        {
                            // request to enable bluetooth
                            Intent enableIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
                            startActivityForResult(enableIntent, REQUEST_ENABLE_BT);
                        }
                        else
                        {
                            // last device to be auto-connected?
                            if(istRestoreWanted(PRESELECT.LAST_DEV_ADDRESS))
                            {
                                // auto-connect ...
                                setMode(MODE.ONLINE);
                            }
                            else
                            {
                                // leave "connect" action to the user
                            }
                        }
                    }
                    break;

                case USB:
                case NETWORK:
                    setMode(MODE.ONLINE);
                    break;
            }
        }
        catch (Exception ex)
        {
            log.log(Level.WARNING, "initSelectedMode:", ex);
        }
   }

    protected boolean shouldAutoDiscoverPlugins()
    {
        return false;
    }

    /**
     * Handler for application start event
     */
    @Override
    public void onStart()
    {
        super.onStart();
    }

    /**
     * Handle permission request results.
     * Retries BT/BLE mode initialisation once the required permissions are granted.
     */
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @androidx.annotation.NonNull String[] permissions,
                                           @androidx.annotation.NonNull int[] grantResults)
    {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BT_PERMISSIONS) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (allGranted) {
                if (mLototGateway != null) mLototGateway.refreshForegroundService();
                initSelectedMode();
            }
        } else if (requestCode == REQUEST_LOTOT_BT_PERMISSIONS) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            if (allGranted) {
                if (mLototGateway != null) mLototGateway.refreshForegroundService();
                prepareLotoTBluetoothAction(mLototPendingBluetoothAction,
                        mLototBluetoothMedium,
                        mLototPendingBluetoothAddress);
            } else {
                mLototPendingBluetoothAction = null;
                mLototPendingBluetoothAddress = null;
                mLototBluetoothError = getString(R.string.lotot_bt_permission_denied);
                publishLotoTBluetoothState();
            }
        } else if (requestCode == REQUEST_LOTOT_LOCATION_PERMISSION) {
            if (mLototGateway != null)
            {
                mLototGateway.onLocationPermissionResult();
                publishLotoTBuiltinState();
            }
        }
    }

    private VoiceInput voiceInput;
    private ServerVoiceInput serverVoiceInput;
    private boolean voiceAllowed(){
        return BetaAiCredential.investor() && lototiUiResumed && mLototReady && mLototWebView!=null
            && mLototUiUrl!=null && mLototUiUrl.equals(mLototWebView.getUrl())
            && (LOTOT_BUNDLED_UI.equals(mLototUiUrl)||mUiOtaRevision!=0);
    }
    @Override public void openSupport(String language){
        if(!voiceAllowed())return;
        // Capture only the app WebView, before opening the native review dialog.
        SupportReport.open(this,mLototWebView,language,mUiOtaRevision,mLototStatus,mLototConnectedMedium,betaCredential!=null);
    }
    @Override public void startVoice(String id,String language){
        if(!voiceAllowed())return;
        if(serverVoiceInput!=null&&serverVoiceInput.busy()){voiceEvent(id,"busy");return;}
        if(voiceInput==null)voiceInput=new VoiceInput(this,this::voiceAllowed,result->{
            if(voiceAllowed())mLototWebView.evaluateJavascript("window.lototiVoiceResult && window.lototiVoiceResult("+result.toString()+")",null);
        });
        voiceInput.start(id,language);
    }
    private void voiceEvent(String id,String state){try{if(voiceAllowed()&&VoiceInput.validId(id))mLototWebView.evaluateJavascript("window.lototiVoiceResult && window.lototiVoiceResult("+new JSONObject().put("id",id).put("state",state).put("text","").toString()+")",null);}catch(Exception ignored){}}
    @Override public void startServerVoice(String id,String language){startContextVoice(id,language,"");}
    @Override public void startContextVoice(String id,String language,String hints){
        if(!voiceAllowed())return;
        if(voiceInput!=null&&voiceInput.busy()){voiceEvent(id,"busy");return;}
        if(serverVoiceInput==null)serverVoiceInput=new ServerVoiceInput(this,this::voiceAllowed,result->{if(voiceAllowed())mLototWebView.evaluateJavascript("window.lototiVoiceResult && window.lototiVoiceResult("+result.toString()+")",null);});
        serverVoiceInput.start(id,language,hints);
    }
    @Override public void finishServerVoice(String id){if(serverVoiceInput!=null)serverVoiceInput.finish(id);}
    @Override public void cancelVoice(String id){if(voiceInput!=null)voiceInput.cancel(id);if(serverVoiceInput!=null)serverVoiceInput.cancel(id);}
    @Override public void drivingHaptic(){if(voiceAllowed())mLototWebView.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);}
    private android.hardware.SensorManager driveLightManager;
    private android.hardware.SensorEventListener driveLightListener;
    private Float driveBrightnessBefore;
    @Override public void drivingAutoBrightness(boolean enabled){
        if(!enabled){stopDrivingBrightness();return;}
        if(!voiceAllowed()||driveLightListener!=null)return;
        driveLightManager=(android.hardware.SensorManager)getSystemService(SENSOR_SERVICE);
        if(driveLightManager==null)return;
        android.hardware.Sensor light=driveLightManager.getDefaultSensor(android.hardware.Sensor.TYPE_LIGHT);
        if(light==null)return;
        driveBrightnessBefore=getWindow().getAttributes().screenBrightness;
        driveLightListener=new android.hardware.SensorEventListener(){
            private boolean dark=false;
            public void onAccuracyChanged(android.hardware.Sensor sensor,int accuracy){}
            public void onSensorChanged(android.hardware.SensorEvent event){
                if(!lototiUiResumed||event.values.length==0)return;
                float lux=event.values[0];
                if((Float.isNaN(lux)||Float.isInfinite(lux))||lux<0)return;
                boolean next=dark?lux<30:lux<10;
                if(next==dark)return;
                dark=next;
                android.view.WindowManager.LayoutParams a=getWindow().getAttributes();
                a.screenBrightness=dark?(driveBrightnessBefore>=0?Math.min(driveBrightnessBefore,.20f):.20f):driveBrightnessBefore;
                getWindow().setAttributes(a);
            }
        };
        driveLightManager.registerListener(driveLightListener,light,android.hardware.SensorManager.SENSOR_DELAY_NORMAL);
    }
    private void stopDrivingBrightness(){
        if(driveLightManager!=null&&driveLightListener!=null)driveLightManager.unregisterListener(driveLightListener);
        driveLightListener=null;
        if(driveBrightnessBefore!=null){android.view.WindowManager.LayoutParams a=getWindow().getAttributes();a.screenBrightness=driveBrightnessBefore;getWindow().setAttributes(a);driveBrightnessBefore=null;}
    }

    @Override protected void onPause()
    {
        if(BetaAiCredential.workshop())WorkshopTelemetry.of(this).foreground(false);
        if(voiceInput!=null)voiceInput.cancel();
        if(serverVoiceInput!=null)serverVoiceInput.cancel();
        stopDrivingBrightness();
        lototiUiResumed=false;
        super.onPause();
        mHandler.removeMessages(MESSAGE_UPDATE_VIEW);
        if(betaAi!=null){chatGeneration++;betaAi.stop();if(mLoToTiAiClient!=null)mLoToTiAiClient.endTurn(false);}
        prototypeActive=false;releaseEnhancedRail();if(prototypeLink!=null)prototypeLink.stop();
        clearPollPermission();
        if(CommService.elm!=null)CommService.elm.setViewPollDemand(java.util.Set.of());

        // stop data display update timer
        updateTimer.cancel();
        
        // Clean up resources to prevent memory leaks
        ModernUiUtils.optimizeListView(getListView());
    }

    @Override protected void onResume()
    {
        if(BetaAiCredential.workshop())WorkshopTelemetry.of(this).foreground(true);
        lototiUiResumed=true;
        // Apply locale on resume (in case it was changed in settings).
        SettingsActivity.applyLocale(this);
        String resolvedLanguage = SettingsActivity.getResolvedLanguage(this);
        if (!resolvedLanguage.equals(mLototLanguage))
        {
            mLototLanguage = resolvedLanguage;
            publishLotoTLanguage();
        }

        // set up data display update timer
        updateTimer = new Timer();
        final TimerTask updateTask = new TimerTask()
        {
            @Override
            public void run()
            {
                /* forward message to update the view */
                Message msg = mHandler.obtainMessage(MainActivity.MESSAGE_UPDATE_VIEW);
                if(!mHandler.hasMessages(MESSAGE_UPDATE_VIEW))mHandler.sendMessage(msg);
            }
        };
        updateTimer.schedule(updateTask, 0, DISPLAY_UPDATE_TIME);

        super.onResume();
        startPrototypeLink();
        resumeBetaAi();
        restoreRememberedLotoTBluetooth();
        if (isLotoTDashboardVisible())
        {
            ActionBar actionBar = getSupportActionBar();
            if (actionBar != null) actionBar.hide();
        }
    }

    /*
     * (non-Javadoc)
     *
     * @see android.app.Activity#onDestroy()
     */
    @SuppressLint("MissingPermission")
    @Override
    protected void onDestroy()
    {
        if(betaAi!=null)betaAi.destroy();
        prototypeActive=false;releaseEnhancedRail();if(prototypeLink!=null)prototypeLink.destroy();
        clearPollPermission();pollHandler.removeCallbacksAndMessages(null);
        // Stop toolbar hider thread
        setAutoHider(false);

        /* don't listen to ELM data changes any more */
        removeDataListeners();
        mPidAdapter.disposeListeners();
        mVidAdapter.disposeListeners();
        mTidAdapter.disposeListeners();
        mDfcAdapter.disposeListeners();
        mPluginDataAdapter.disposeListeners();
        // don't listen to ELM property changes any more
        CommService.elm.removePropertyChangeListener(this);

        // Demo is a screen-scoped simulation; a real transport is service-owned.
        if (mLototGateway == null || !mLototGateway.hasVehicleSession())
        {
            setMode(MODE.OFFLINE);
            if (mCommService != null) mCommService.stop();
        }
        prefs.unregisterOnSharedPreferenceChangeListener(this);

        log.info(String.format("%s %s finished",
                getString(R.string.app_name),
                getString(R.string.app_version)));

        /* remove log file handler, if available (file access was granted) */
        if (logFileHandler != null) logFileHandler.close();
        Logger.getLogger("").removeHandler(logFileHandler);

        // Shut down the background executor
        executor.shutdown();

        if (mLototBluetoothManager != null)
        {
            mLototBluetoothManager.destroy();
            mLototBluetoothManager = null;
        }
        mLototGatewayHandler.removeCallbacksAndMessages(null);
        if (mLototGateway != null) mLototGateway.detachUi(mHandler);
        if (mLototGateway != null) mLototGateway.removeListener(this);
        if (mLototGatewayBinding)
        {
            try { unbindService(mLototGatewayConnection); }
            catch (IllegalArgumentException ignored) { }
        }
        mLototGatewayBound = false;
        mLototGatewayBinding = false;
        mLototGateway = null;
        mHandler.removeCallbacksAndMessages(null);
        if (mLoToTiAiClient != null)
        {
            mLoToTiAiClient.shutdown();
            mLoToTiAiClient = null;
        }
        if (mLoToTiDtcDatabase != null)
        {
            try { mLoToTiDtcDatabase.close(); } catch (Exception ignored) { }
            mLoToTiDtcDatabase = null;
        }

        if (mLototWebView != null)
        {
            mLototWebView.removeJavascriptInterface("LotoTNative");
            mLototWebView.stopLoading();
            mLototWebView.destroy();
            mLototWebView = null;
        }

        // Clean up view hierarchy
        ModernUiUtils.cleanupViewHierarchy(findViewById(android.R.id.content));

        super.onDestroy();
    }

    private static final String LOTOT_BUNDLED_UI = "file:///android_asset/lotot/index.html";

    private String resolveLotoTUiUrl()
    {
        if (!BuildConfig.DEBUG) return LOTOT_BUNDLED_UI;
        String requested = getIntent() == null ? null
                : getIntent().getStringExtra(EXTRA_LOTOT_UI_URL);
        if ("bundled".equalsIgnoreCase(requested == null ? "" : requested.trim()))
        {
            prefs.edit().remove(PREF_LOTOT_DEV_UI_URL).apply();
            return LOTOT_BUNDLED_UI;
        }
        if (isAllowedLotoTDevUrl(requested))
        {
            prefs.edit().putString(PREF_LOTOT_DEV_UI_URL, requested.trim()).apply();
            return requested.trim();
        }
        String saved = prefs.getString(PREF_LOTOT_DEV_UI_URL, "");
        return isAllowedLotoTDevUrl(saved) ? saved.trim() : LOTOT_BUNDLED_UI;
    }

    private boolean isAllowedLotoTDevUrl(String value)
    {
        if (!BuildConfig.DEBUG || value == null || value.trim().isEmpty()) return false;
        try
        {
            Uri uri = Uri.parse(value.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    || host == null) return false;
            String normalized = host.toLowerCase(java.util.Locale.ROOT);
            if ("localhost".equals(normalized) || "127.0.0.1".equals(normalized)
                    || "::1".equals(normalized) || normalized.endsWith(".local")
                    || normalized.endsWith(".ts.net")) return true;
            String[] parts = normalized.split("\\.");
            if (parts.length != 4) return false;
            int a = Integer.parseInt(parts[0]);
            int b = Integer.parseInt(parts[1]);
            return a == 10 || (a == 172 && b >= 16 && b <= 31)
                    || (a == 192 && b == 168) || (a == 100 && b >= 64 && b <= 127);
        }
        catch (Exception ignored)
        {
            return false;
        }
    }

    private boolean isLotoTInternalUrl(Uri uri)
    {
        if (uri == null) return false;
        String url = uri.toString();
        if(!BuildConfig.LOTOTI_DEVELOPMENT_OTA)return StoreWebPolicy.isDocument(url);
        if(mUiOtaRevision!=0)return url.equals(mUiOtaStore.url(mUiOtaRevision));
        if (url.startsWith("file:///android_asset/lotot/")) return true;
        if (!BuildConfig.DEBUG || !isAllowedLotoTDevUrl(mLototUiUrl)) return false;
        Uri dev = Uri.parse(mLototUiUrl);
        return java.util.Objects.equals(dev.getScheme(), uri.getScheme())
                && java.util.Objects.equals(dev.getHost(), uri.getHost())
                && dev.getPort() == uri.getPort();
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void initializeLotoTDashboard()
    {
        ViewGroup contentRoot = findViewById(android.R.id.content);
        mLototView = getLayoutInflater().inflate(R.layout.lotot_dashboard, contentRoot, false);
        mLototWebView = mLototView.findViewById(R.id.lotot_webview);
        mLototWebView.setBackgroundColor(Color.rgb(7, 9, 11));
        mLototUiUrl = BetaAiCredential.investor()?LOTOT_BUNDLED_UI:(BuildConfig.LOTOTI_DEVELOPMENT_OTA ? resolveLotoTUiUrl() : StoreWebPolicy.DOCUMENT);
        mLototDevFallback = false;
        mUiOtaStore = new UiOtaStore(this);
        mUiOtaRevision = BuildConfig.LOTOTI_DEVELOPMENT_OTA && LOTOT_BUNDLED_UI.equals(mLototUiUrl) ? mUiOtaStore.begin() : 0;

        if(mUiOtaRevision!=0)mLototUiUrl=mUiOtaStore.url(mUiOtaRevision);
        WebSettings settings = mLototWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUserAgentString(settings.getUserAgentString()+" LoToTi/"+BuildConfig.VERSION_NAME+" ("+getPackageName()+")");
        settings.setAllowContentAccess(false);
        if (!BuildConfig.LOTOTI_DEVELOPMENT_OTA) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            settings.setJavaScriptCanOpenWindowsAutomatically(false);
            settings.setSupportMultipleWindows(false);
            settings.setGeolocationEnabled(false);
        }
        settings.setAllowFileAccess(BuildConfig.LOTOTI_DEVELOPMENT_OTA);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        if (BuildConfig.DEBUG && isAllowedLotoTDevUrl(mLototUiUrl))
            settings.setCacheMode(WebSettings.LOAD_NO_CACHE);

        mLototWebView.addJavascriptInterface(new LotoTWebBridge(this, this), "LotoTNative");
        mLototWebView.setWebViewClient(new WebViewClient()
        {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (!BuildConfig.LOTOTI_DEVELOPMENT_OTA) {
                    String url=request.getUrl().toString();
                    if (!"GET".equals(request.getMethod())) return StoreWebPolicy.blocked();
                    if (request.isForMainFrame() && !StoreWebPolicy.isDocument(url)) return StoreWebPolicy.blocked();
                    String asset=StoreWebPolicy.assetPath(url);
                    if (asset!=null) return StoreWebPolicy.asset(MainActivity.this,asset);
                    if (!request.isForMainFrame() && StoreWebPolicy.isNetworkResource(url)) return super.shouldInterceptRequest(view,request);
                    return StoreWebPolicy.blocked();
                }
                if (mUiOtaRevision != 0) {
                    android.webkit.WebResourceResponse local=mUiOtaStore.resource(mUiOtaRevision,request.getUrl());
                    if(local!=null)return local;
                    String scheme=request.getUrl().getScheme();
                    // Images/maps and API traffic may use HTTPS, but never a remote document in this privileged view.
                    if(request.isForMainFrame()||!"https".equals(scheme))
                        return new android.webkit.WebResourceResponse("text/plain","UTF-8",403,"Blocked",java.util.Collections.emptyMap(),new java.io.ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view,request);
            }
            private boolean handleUrl(Uri uri)
            {
                if (!BuildConfig.LOTOTI_DEVELOPMENT_OTA) {
                    if (uri != null && StoreWebPolicy.isDocument(uri.toString())) return false;
                    return true;
                }
                if (isLotoTInternalUrl(uri)) return false;
                if (uri != null)
                {
                    try
                    {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    }
                    catch (Exception ex)
                    {
                        log.log(Level.FINER, "Unable to open external LotoT URL", ex);
                    }
                }
                return true;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request)
            {
                if (!BuildConfig.LOTOTI_DEVELOPMENT_OTA) {
                    if (request.isForMainFrame() && request.hasGesture() && StoreWebPolicy.isExternalLink(request.getUrl().toString())) {
                        try { startActivity(new Intent(Intent.ACTION_VIEW,request.getUrl())); } catch (Exception ignored) {}
                        return true;
                    }
                    return !request.isForMainFrame() || !StoreWebPolicy.isDocument(request.getUrl().toString());
                }
                return handleUrl(request.getUrl());
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url)
            {
                return handleUrl(Uri.parse(url));
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error)
            {
                super.onReceivedError(view, request, error);
                if (request != null && request.isForMainFrame()
                        && isAllowedLotoTDevUrl(mLototUiUrl) && !mLototDevFallback)
                {
                    mLototDevFallback = true;
                    mLototUiUrl = LOTOT_BUNDLED_UI;
                    view.loadUrl(LOTOT_BUNDLED_UI);
                }
            }
        });
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true);
        mLototWebView.loadUrl(mLototUiUrl);
        final int trial=mUiOtaRevision;
        if(trial!=0)mLototWebView.postDelayed(()->{
            if(mLototWebView!=null&&mUiOtaRevision==trial&&!mLototReady){
                mUiOtaStore.bundled();mUiOtaRevision=0;mLototUiUrl=LOTOT_BUNDLED_UI;
                mLototWebView.loadUrl(LOTOT_BUNDLED_UI);
            }
        },15000);
    }

    private void showLotoTDashboard()
    {
        if (mLototView != null) setContentView(mLototView);
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) actionBar.hide();
        publishLotoTStatus();
        publishLotoTLanguage();
        publishLotoTTelemetry();
        publishLotoTBluetoothState();
    }

    @Override
    public void onLotoTReady()
    {
        if (!BuildConfig.LOTOTI_DEVELOPMENT_OTA && (mLototWebView == null || !StoreWebPolicy.isDocument(mLototWebView.getUrl()))) return;
        if(mUiOtaRevision!=0){
            final int rev=mUiOtaRevision;
            if(mLototWebView==null||!mUiOtaStore.url(rev).equals(mLototWebView.getUrl()))return;
            mLototWebView.evaluateJavascript("String(document.documentElement.getAttribute('data-lototi-ui-revision')||'')",value->{
                if(mUiOtaRevision==rev&&("\""+rev+"\"").equals(value)){
                    mUiOtaStore.ready(rev);completeLotoTReady();
                }
            });
            return;
        }
        completeLotoTReady();
    }

    private void completeLotoTReady(){
        mLototReady = true;
        publishLotoTStatus();
        publishLotoTLanguage();
        publishLotoTTelemetry();
        publishLotoTBluetoothState();
        publishLotoTBuiltinState();
        if (mLoToTiLastAiState != null) publishLoToTiAiState(mLoToTiLastAiState);
    }

    @Override
    public String getLotoTDemoScenario()
    {
        return ElmProt.getDemoScenario();
    }

    @Override
    public void setLotoTDemoScenario(String scenario)
    {
        String previous = ElmProt.getDemoScenario();
        ElmProt.setDemoScenario(scenario);
        if (!previous.equals(ElmProt.getDemoScenario())) {
            resetLotoTDiagnosticScan();
            resetLotoTSignalTimestamps(); // Vehicle identity cannot leak across replay selections.
        }
        if ("demo".equals(mLototStatus)) publishLotoTTelemetry();
    }

    @Override
    public void startLotoTDemo()
    {
        prefs.edit().putBoolean(LotoTGatewayService.AUTO_BT, false).apply();
        if (mLototGateway != null) mLototGateway.disconnectVehicle();
        mCommService = null;
        mLototManualDisconnect = false;
        mLototLossLatched = false;
        mLototWatchdogTriggered = false;
        mLototBluetoothError = null;
        resetLotoTDiagnosticScan();
        resetLotoTSignalTimestamps();
        ObdProt.setRealtimePidPriorityEnabled(true);
        CommService.medium = CommService.MEDIUM.DEMO;
        startDemoService();
        setLotoTStatus("demo");
        setObdService(ObdProt.OBD_SVC_DATA, getString(R.string.obd_data));
        showLotoTDashboard();
    }

    @Override
    public void requestLotoTFaultScan()
    {
        if(betaExecuting)return;
        if(enhancedElm!=null){prototypeActive=false;releaseEnhancedRail();}
        if (!("live".equals(mLototStatus) || "demo".equals(mLototStatus)))
        {
            synchronized (mLototDiagnosticLock)
            {
                mLototFaultScanStatus = "error";
                mLototFaultScanAt = System.currentTimeMillis();
                mLototScannedDtcs = new JSONArray();
            }
            runOnUiThread(this::publishLotoTTelemetry);
            return;
        }

        synchronized (mLototDiagnosticLock)
        {
            if ("scanning".equals(mLototFaultScanStatus)) return;
            mLototFaultScanStatus = "scanning";
            mLototFaultScanAt = 0L;
            mLototScannedDtcs = new JSONArray();
            mLototScanServices = new JSONArray();
        }
        final ElmProt scanElm=CommService.elm;
        final long scanGeneration=scanElm==null?-1:scanElm.pollGeneration();
        runOnUiThread(this::publishLotoTTelemetry);

        executor.execute(() ->
        {
            JSONArray combined = new JSONArray();
            JSONArray coverage = new JSONArray();
            boolean complete=true;
            try
            {
                int[] services = {
                        ObdProt.OBD_SVC_READ_CODES,
                        ObdProt.OBD_SVC_PENDINGCODES,
                        ObdProt.OBD_SVC_PERMACODES
                };
                String[] labels = {"confirmed", "pending", "permanent"};
                long waitMs = getMode() == MODE.DEMO ? 150L : 1000L;

                // Refresh Mode 09 identity at scan time. This is especially useful
                // for test/emulator sessions where the active vehicle profile can
                // change without dropping the Bluetooth transport.
                if(scanElm==null)throw new IllegalStateException("No ECU transport");
                scanElm.requestVehicleIdentity();
                Thread.sleep(waitMs);

                for (int i = 0; i < services.length; i++)
                {
                    // Ask exactly one DTC service at a time. The old setService()
                    // path queues 03, 07 and 0A together, which can blur a code's
                    // confirmed/pending/permanent status. This one-shot request
                    // leaves live Mode 01 selected and resumes it automatically.
                    if(CommService.elm!=scanElm||scanElm.pollGeneration()!=scanGeneration)
                        throw new IllegalStateException("ECU session changed");
                    long before=scanElm.faultReplyCount(services[i]);
                    scanElm.requestFaultCodesOnce(services[i]);
                    long deadline=pollClock()+5000L;
                    do {
                        Thread.sleep(waitMs);
                        if(CommService.elm!=scanElm||scanElm.pollGeneration()!=scanGeneration)
                            throw new IllegalStateException("ECU session changed");
                    } while(scanElm.faultReplyCount(services[i])==before&&pollClock()<deadline);
                    boolean received=scanElm.faultReplyCount(services[i])>before;
                    coverage.put(new JSONObject().put("status",labels[i]).put("received",received));
                    complete &= received;
                    if(received)appendLotoTFaultCodes(combined, labels[i], services[i]);
                }

                if (scanElm.supportsAudiFaultScan()) {
                    var scan=scanElm.audiFaultSession();
                    boolean accepted=scanElm.requestAudiFaultScan();
                    long until=pollClock()+50000L;
                    while(accepted&&!scan.finished()&&pollClock()<until){
                        Thread.sleep(200L);
                        if(CommService.elm!=scanElm||scanElm.pollGeneration()!=scanGeneration)
                            throw new IllegalStateException("ECU session changed");
                    }
                    if(!scan.finished())scan.cancelPending();
                    java.util.Map<String,com.fr3ts0n.ecu.prot.obd.AudiFaultSession.Result> byModule=new java.util.HashMap<>();
                    if(accepted)for(var item:scan.results())byModule.put(item.module().name(),item);
                    for(String module:java.util.List.of("Engine","DQ500","AWD / Haldex","ABS / ESP","Instrument cluster")){
                        var item=byModule.get(module);
                        boolean received=item!=null&&"received".equals(item.outcome());
                        coverage.put(new JSONObject().put("scope","module").put("module",module)
                            .put("status","confirmed").put("received",received)
                            .put("outcome",item==null?"not_scanned":item.outcome()).put("count",received?item.faults().size():JSONObject.NULL));
                        complete &= received;
                        if(received)for(var fault:item.faults())combined.put(new JSONObject()
                            .put("code",fault.code()).put("status","confirmed").put("scope","module")
                            .put("module",module).put("ecu_part",item.module().part())
                            .put("status_byte",fault.status()).put("description",""));
                    }
                    complete &= accepted&&scan.finished()&&scan.restored();
                }
                synchronized (mLototDiagnosticLock)
                {
                    mLototScannedDtcs = combined;
                    mLototScanServices = coverage;
                    mLototFaultScanStatus = complete?"ready":"incomplete";
                    mLototFaultScanAt = System.currentTimeMillis();
                }
            }
            catch (Exception error)
            {
                synchronized (mLototDiagnosticLock)
                {
                    mLototFaultScanStatus = "error";
                    mLototFaultScanAt = System.currentTimeMillis();
                }
                log.log(Level.WARNING, "LoToTi fault scan failed", error);
            }
            finally
            {
                // One-shot DTC requests never replace the selected live-data
                // service, so there is nothing to restore here.
                runOnUiThread(this::publishLotoTTelemetry);
            }
        });
    }

    private void resetLotoTDiagnosticScan()
    {
        synchronized (mLototDiagnosticLock)
        {
            mLototFaultScanStatus = "idle";
            mLototFaultScanAt = 0L;
            mLototScannedDtcs = new JSONArray();
            mLototScanServices = new JSONArray();
        }
    }

    private void appendLotoTFaultCodes(JSONArray target, String status, int service)
    {
        try
        {
            for (Object raw : ObdProt.tCodes.values())
            {
                if (!(raw instanceof EcuCodeItem)) continue;
                EcuCodeItem item = (EcuCodeItem) raw;
                if(!Integer.valueOf(service).equals(item.get(EcuCodeItem.FID_STATUS)))continue;
                Object codeValue = item.get(EcuCodeItem.FID_CODE);
                if (codeValue == null) continue;
                String code = String.valueOf(codeValue).trim().toUpperCase(Locale.US);
                if (code.isEmpty() || "P0000".equals(code)) continue;

                boolean duplicate = false;
                for (int j = 0; j < target.length(); j++)
                {
                    JSONObject previous = target.optJSONObject(j);
                    if (previous != null && code.equals(previous.optString("code"))
                            && status.equals(previous.optString("status")))
                    {
                        duplicate = true;
                        break;
                    }
                }
                if (duplicate) continue;

                JSONObject dtc = new JSONObject();
                dtc.put("code", code);
                dtc.put("status", status);
                DTCDatabase.DTC dbItem = null;
                try
                {
                    JSONObject identity = getLotoTVehicleIdentity();
                    String dtcManufacturer = identity.optString("dtc_manufacturer", "").trim();
                    dbItem = getLoToTiDtcDatabase().getDTC(code, dtcManufacturer);
                }
                catch (Exception ignored) { }
                String description = dbItem == null ? null : dbItem.description;
                if (description == null || description.trim().isEmpty())
                {
                    Object fallback = item.get(EcuCodeItem.FID_DESCRIPT);
                    description = fallback == null ? "" : String.valueOf(fallback);
                }
                dtc.put("description", description == null ? "" : description);
                if (dbItem != null)
                {
                    dtc.put("type", dbItem.getTypeName());
                    dtc.put("manufacturer", dbItem.manufacturer == null ? "" : dbItem.manufacturer);
                }
                target.put(dtc);
            }
        }
        catch (Exception error)
        {
            log.log(Level.FINER, "Unable to collect LoToTi fault codes", error);
        }
    }

    @Override
    public String getLotoTDiagnosticStateJson()
    {
        return getLotoTDiagnosticState().toString();
    }

    private JSONObject getLotoTDiagnosticState()
    {
        JSONObject state = new JSONObject();
        try
        {
            // DieselOBD does not publish an actual MIL state; never present the
            // emulated Mode 01 default as a measured Check Engine status.
            boolean recordedReplay = "demo".equals(mLototStatus)
                    && ElmProt.getDemoScenario().startsWith("replay_");
            Object mil = recordedReplay ? JSONObject.NULL : getLotoTValue("status_mil");
            Object reportedCount = getLotoTValue("number_fault_codes");
            state.put("mil", mil == null ? JSONObject.NULL : mil);
            state.put("reported_dtc_count", reportedCount == null ? JSONObject.NULL : reportedCount);
            synchronized (mLototDiagnosticLock)
            {
                state.put("scan_status", mLototFaultScanStatus);
                state.put("scanned_at", mLototFaultScanAt);
                state.put("dtcs", new JSONArray(mLototScannedDtcs.toString()));
                state.put("scan_services", new JSONArray(mLototScanServices.toString()));
            }
            // Translate a copy of the existing evidence, without rescanning or
            // changing scan status, code identity, count or observation time.
            JSONArray codes = state.optJSONArray("dtcs");
            for (int i = 0; codes != null && i < codes.length(); i++)
            {
                JSONObject item = codes.optJSONObject(i);
                if (item == null || "module".equals(item.optString("scope"))) continue;
                DTCDatabase.DTC definition = getLoToTiDtcDatabase().getDTC(
                        item.optString("code"), item.optString("manufacturer"));
                if (definition != null)
                {
                    item.put("description", definition.description);
                    item.put("description_language", definition.descriptionLocale);
                    item.put("type_code", definition.type);
                }
            }
        }
        catch (Exception error)
        {
            log.log(Level.FINER, "Unable to build LoToTi diagnostic state", error);
        }
        return state;
    }

    @Override
    public void requestLotoTBluetoothDevices(String medium)
    {
        prepareLotoTBluetoothAction("scan", medium, null);
    }

    @Override
    public void connectLotoTBluetoothDevice(String address, String medium)
    {
        if (address == null || address.trim().isEmpty())
        {
            mLototBluetoothError = getString(R.string.lotot_bt_invalid_address);
            publishLotoTBluetoothState();
            return;
        }
        prepareLotoTBluetoothAction("connect", medium, address.trim());
    }

    @Override
    public void disconnectLotoTBluetooth()
    {
        mLototManualDisconnect = true;
        prefs.edit().putBoolean(LotoTGatewayService.AUTO_BT, false).apply();
        if (mLototGateway != null) mLototGateway.disconnectVehicle();
        mLototLossLatched = false;
        mLototWatchdogTriggered = false;
        rememberLotoTDevice();
        if (mLototBluetoothManager != null) mLototBluetoothManager.stopScan();
        if (mCommService != null)
        {
            mCommService.suppressConnectionLossNotification();
            mCommService.stop();
            mCommService = null;
        }
        stopDemoService();
        mLototConnectedAddress = null;
        mLototConnectedMedium = null;
        mConnectedDeviceName = null;
        mLototSelectedDeviceName = null;
        mLototBluetoothError = null;
        setLotoTVehicleSessionActive(false);
        setMode(MODE.OFFLINE);
        setLotoTStatus("offline");
        publishLotoTBluetoothState();
    }

    @Override
    public void setLotoTTheme(String theme)
    {
        String normalized = "light".equalsIgnoreCase(theme) ? "light" : "dark";
        if (prefs == null) prefs = PreferenceManager.getDefaultSharedPreferences(this);
        prefs.edit().putString(PREF_LOTOT_THEME, normalized).apply();
        applyLotoTSystemBars(normalized);
    }

    @Override
    public String setLotoTAppLanguage(String language)
    {
        String preference = SettingsActivity.setLanguagePreference(this, language);
        String resolved = SettingsActivity.getResolvedLanguage(this);
        mLototLanguage = resolved;
        runOnUiThread(() -> {
            SettingsActivity.applyLocale(MainActivity.this);
            publishLotoTLanguage();
            publishLotoTTelemetry();
        });
        return resolved;
    }

    private String normalizeLotoTFontFamily(String family)
    {
        if ("clean".equals(family) || "compact".equals(family)
                || "technical".equals(family)) return family;
        return "system";
    }

    private int normalizeLotoTFontScale(int scale)
    {
        int bounded = Math.max(90, Math.min(140, scale));
        return Math.round(bounded / 5f) * 5;
    }

    private String normalizeLotoTIconFamily(String family)
    {
        if ("tech-line".equals(family) || "neo-ecu".equals(family)) return family;
        return "industrial-soft";
    }

    @Override
    public String getLotoTAppearanceSettings()
    {
        if (prefs == null) prefs = PreferenceManager.getDefaultSharedPreferences(this);
        JSONObject state = new JSONObject();
        try
        {
            state.put("theme", prefs.getString(PREF_LOTOT_THEME, "dark"));
            state.put("font_family", normalizeLotoTFontFamily(
                    prefs.getString(PREF_LOTOT_FONT_FAMILY, "system")));
            state.put("font_scale", normalizeLotoTFontScale(
                    prefs.getInt(PREF_LOTOT_FONT_SCALE, 115)));
            state.put("icon_family", normalizeLotoTIconFamily(
                    prefs.getString(PREF_LOTOT_ICON_FAMILY, "industrial-soft")));
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to encode LotoT appearance settings", ex);
        }
        return state.toString();
    }

    @Override
    public void setLotoTAppearanceSettings(String json)
    {
        if (prefs == null) prefs = PreferenceManager.getDefaultSharedPreferences(this);
        try
        {
            JSONObject state = new JSONObject(json == null ? "{}" : json);
            String theme = "light".equalsIgnoreCase(state.optString("theme", "dark"))
                    ? "light" : "dark";
            String family = normalizeLotoTFontFamily(
                    state.optString("font_family", "system"));
            int scale = normalizeLotoTFontScale(state.optInt("font_scale", 115));
            String iconFamily = normalizeLotoTIconFamily(
                    state.optString("icon_family", "industrial-soft"));
            prefs.edit()
                    .putString(PREF_LOTOT_THEME, theme)
                    .putString(PREF_LOTOT_FONT_FAMILY, family)
                    .putInt(PREF_LOTOT_FONT_SCALE, scale)
                    .putString(PREF_LOTOT_ICON_FAMILY, iconFamily)
                    .apply();
            applyLotoTSystemBars(theme);
        }
        catch (Exception ex)
        {
            log.log(Level.WARNING, "Invalid LotoT appearance settings", ex);
        }
    }

    @Override
    public String getLotoTOnboardingState()
    {
        if (prefs == null) prefs = PreferenceManager.getDefaultSharedPreferences(this);
        JSONObject state = new JSONObject();
        try
        {
            int completedVersion = prefs.getInt(PREF_LOTOT_ONBOARDING_VERSION, 0);
            state.put("version", completedVersion);
            state.put("current_version", LOTOT_ONBOARDING_VERSION);
            state.put("complete", completedVersion >= LOTOT_ONBOARDING_VERSION);
            boolean notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                    || ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
            boolean locationGranted = ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED
                    || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
            state.put("notification_granted", notificationsGranted);
            state.put("location_granted", locationGranted);
            state.put("ai_context_supported",BetaAiCredential.investor());
            state.put("ai_context_choice",aiDataSharingChoice());
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to encode LoToTi onboarding state", ex);
        }
        return state.toString();
    }

    @Override
    public void setLotoTOnboardingComplete(boolean complete)
    {
        if (prefs == null) prefs = PreferenceManager.getDefaultSharedPreferences(this);
        prefs.edit().putInt(PREF_LOTOT_ONBOARDING_VERSION,
                complete ? LOTOT_ONBOARDING_VERSION : 0).apply();
    }

    @Override
    public void requestLotoTNotificationPermission()
    {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED)
        {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    private void setLotoTVehicleSessionActive(boolean active)
    {
        if (mLototGateway == null) return;
        mLototGateway.setVehicleSessionActive(active);
    }

    private void prepareLotoTNonBluetoothConnection(String address, String medium, String name)
    {
        prefs.edit().putBoolean(LotoTGatewayService.AUTO_BT, false).apply();
        if (mLototGateway != null) mLototGateway.disableAutoBluetooth();
        if (mLototBluetoothManager != null) mLototBluetoothManager.stopScan();
        stopDemoService();
        mLototManualDisconnect = false;
        mLototLossLatched = false;
        mLototWatchdogTriggered = false;
        if (mCommService != null)
        {
            mCommService.suppressConnectionLossNotification();
            mCommService.stop();
            mCommService = null;
        }
        resetLotoTSignalTimestamps();
        ObdProt.setRealtimePidPriorityEnabled(true);
        mLototConnectedAddress = address;
        mLototConnectedMedium = medium;
        mLototSelectedDeviceName = name;
        mConnectedDeviceName = name;
        mLototBluetoothError = null;
        setLotoTVehicleSessionActive(true);
        setLotoTStatus("connecting");
        publishLotoTBluetoothState();
    }

    @Override
    public void startLotoTUsbConnection()
    {
        prepareLotoTNonBluetoothConnection("usb", "usb", getString(R.string.lotot_usb_adapter));
        CommService.medium = CommService.MEDIUM.USB;
        prefs.edit().putString(SettingsActivity.KEY_COMM_MEDIUM,
                String.valueOf(CommService.MEDIUM.USB.ordinal())).apply();
        Intent intent = new Intent(this, UsbDeviceListActivity.class);
        startActivityForResult(intent, REQUEST_CONNECT_DEVICE_USB);
    }

    @Override
    public void connectLotoTNetwork(String address, int port)
    {
        String host = address == null ? "" : address.trim();
        int safePort = port > 0 && port <= 65535 ? port : 23;
        if (host.isEmpty())
        {
            mLototBluetoothError = getString(R.string.lotot_network_host_required);
            setLotoTStatus("offline");
            publishLotoTBluetoothState();
            return;
        }
        String endpoint = host + ":" + safePort;
        prepareLotoTNonBluetoothConnection(endpoint, "network",
                getString(R.string.lotot_network_adapter, endpoint));
        CommService.medium = CommService.MEDIUM.NETWORK;
        prefs.edit()
                .putString(SettingsActivity.KEY_COMM_MEDIUM,
                        String.valueOf(CommService.MEDIUM.NETWORK.ordinal()))
                .putString(DEVICE_ADDRESS, host)
                .putString(DEVICE_PORT, String.valueOf(safePort))
                .apply();
        connectNetworkDevice(host, safePort);
    }

    @Override
    public void updateLotoTBuiltinConfig(String json)
    {
        if (mLototGateway == null) return;
        try
        {
            boolean needsPermission = mLototGateway.applyConfig(json);

            publishLotoTBuiltinState();
            publishLotoTTelemetry();
            if (needsPermission) requestLotoTLocationPermission();
        }
        catch (Exception ex)
        {
            log.log(Level.WARNING, "Invalid built-in services configuration", ex);
        }
    }

    @Override
    public void requestLotoTLocationPermission()
    {
        if (mLototGateway == null) return;
        if (!mLototGateway.needsLocationPermission())
        {
            mLototGateway.onLocationPermissionResult();
            return;
        }
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION},
                REQUEST_LOTOT_LOCATION_PERMISSION);
    }

    @Override
    public void publishLotoTMqttNow()
    {
        if (mLototGateway != null) mLototGateway.publishMqttNow();
    }

    private void applyLotoTSystemBars(String theme)
    {
        boolean light = "light".equals(theme);
        int background = Color.parseColor(light ? "#F4F6F0" : "#07090B");
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        int visibility = getWindow().getDecorView().getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
        {
            visibility = light
                    ? visibility | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    : visibility & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        {
            visibility = light
                    ? visibility | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                    : visibility & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(visibility);
    }

    @Override
    public void openLotoTNativeTools()
    {
        Intent settingsIntent = new Intent(this, SettingsActivity.class);
        startActivityForResult(settingsIntent, REQUEST_SETTINGS);
    }

    private LoToTiAiClient getLoToTiAiClient()
    {
        if (mLoToTiAiClient == null) {
            if(BetaAiCredential.enabled())mLoToTiAiClient=new LoToTiAiClient(BetaAiCredential.BASE,betaCredential==null?"":betaCredential.token,
                url->(java.net.HttpURLConnection)url.openConnection(),System::currentTimeMillis);
            else mLoToTiAiClient = new LoToTiAiClient();
        }
        return mLoToTiAiClient;
    }

    private DTCDatabase getLoToTiDtcDatabase()
    {
        if (mLoToTiDtcDatabase == null) mLoToTiDtcDatabase = DTCDatabase.getInstance(this);
        mLoToTiDtcDatabase.setLocale(SettingsActivity.getResolvedLanguage(this));
        return mLoToTiDtcDatabase;
    }

    @Override
    public void checkLoToTiAiConnection()
    {
        LoToTiAiClient client = getLoToTiAiClient();
        client.checkAvailability(() -> runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()&&!pollSampling&&!pollDialogPending) publishLoToTiAiState(client.getState());
        }));
    }

    @Override
    public String getLoToTiAiStatus()
    {
        JSONObject state = getLoToTiAiClient().getState();
        try
        {
            java.util.Map<String, Integer> stats = getLoToTiDtcDatabase().getStatistics();
            state.put("dtc_database", true);
            state.put("dtc_rows", stats.get("total_codes") == null ? 0 : stats.get("total_codes"));
        }
        catch (Exception ex)
        {
            try { state.put("dtc_database", false); } catch (Exception ignored) { }
        }
        return state.toString();
    }

    @Override
    public String lookupLoToTiDtc(String code, String manufacturer)
    {
        JSONObject result = new JSONObject();
        try
        {
            String normalized = code == null ? "" : code.trim().toUpperCase(java.util.Locale.US);
            DTCDatabase.DTC dtc = getLoToTiDtcDatabase().getDTC(normalized,
                    manufacturer == null || manufacturer.trim().isEmpty() ? null : manufacturer.trim());
            result.put("code", normalized);
            result.put("found", dtc != null);
            if (dtc != null)
            {
                result.put("description", dtc.description);
                result.put("type", dtc.type);
                result.put("type_name", dtc.getTypeName());
                result.put("description_language", dtc.descriptionLocale);
                result.put("manufacturer", dtc.manufacturer == null ? "GENERIC" : dtc.manufacturer);
            }
        }
        catch (Exception ex)
        {
            try { result.put("found", false); result.put("error", "DTC lookup failed"); } catch (Exception ignored) { }
        }
        return result.toString();
    }

    private String buildLoToTiVehicleGrounding()
    {
        JSONObject vehicle = getLotoTVehicleIdentity();
        if (vehicle.length() == 0)
            return "\nVEHICLE / DATA PROVENANCE: unknown. An active OBD transport does not prove a physical vehicle ECU.";

        StringBuilder grounding = new StringBuilder("\nVEHICLE / DATA PROVENANCE (session evidence):");
        String sourceType = vehicle.optString("source_type", "unknown").trim();
        String sourceProfile = vehicle.optString("source_profile", "").trim();
        String vin = vehicle.optString("vin", "").trim();
        String wmi = vehicle.optString("wmi", "").trim();
        String calibration = vehicle.optString("calibration_id", "").trim();
        String calibration2 = vehicle.optString("calibration_id_2", "").trim();
        String ecuName = vehicle.optString("ecu_name", "").trim();
        grounding.append("\n- Source type: ").append(sourceType);
        if (!sourceProfile.isEmpty()) grounding.append("\n- Source profile: ").append(sourceProfile);
        if (!vehicle.optString("manufacturer", "").isEmpty()) grounding.append("\n- Manufacturer: ").append(vehicle.optString("manufacturer"));
        if (!vehicle.optString("model", "").isEmpty()) grounding.append("\n- Model: ").append(vehicle.optString("model"));
        if (vehicle.has("model_year")) grounding.append("\n- Model year: ").append(vehicle.optInt("model_year"));
        if (!vehicle.optString("engine", "").isEmpty()) grounding.append("\n- Engine: ").append(vehicle.optString("engine"));
        if (!vin.isEmpty()) grounding.append("\n- VIN: ").append(vin)
                .append(vehicle.optBoolean("vin_synthetic", false) ? " (synthetic emulator marker)" : "");
        if (!wmi.isEmpty()) grounding.append("\n- WMI: ").append(wmi);
        if (!calibration.isEmpty()) grounding.append("\n- Calibration ID: ").append(calibration);
        if (!calibration2.isEmpty()) grounding.append("\n- Calibration ID 2: ").append(calibration2);
        if (!ecuName.isEmpty()) grounding.append("\n- ECU name: ").append(ecuName);
        grounding.append("\n- Identity status: ").append(vehicle.optString("identity_status", "unknown"));
        grounding.append("\n- Diagnostic profile: ").append(vehicle.optString("candidate_profile_id", vehicle.optString("profile_id", "unknown")));
        grounding.append("\n- Transmission: ").append(vehicle.optString("transmission", "unknown"));
        grounding.append("\n- Profile source: ").append(vehicle.optString("profile_source", "unknown"));
        if (vehicle.has("additional_module_identities")) grounding.append("\n- Additional module identities: ").append(vehicle.optJSONObject("additional_module_identities"));
        if (vehicle.has("modules")) grounding.append("\n- Module identification (read-only ECU evidence): ").append(vehicle.optJSONObject("modules"));
        grounding.append("\n- Evidence source: ").append(vehicle.optString("source", "obd_mode09"));
        grounding.append("\nNever call this a physical/real vehicle ECU unless Source type explicitly says physical_ecu. Live means the transport/session is live, not that the source is physical.");
        return grounding.toString();
    }

    private String buildLoToTiDtcGrounding(String question, String manufacturer)
    {
        StringBuilder grounding = new StringBuilder();
        Set<String> seen = new java.util.LinkedHashSet<>();
        Matcher matcher = LOTOTI_DTC_PATTERN.matcher(question == null ? "" : question);
        while (matcher.find() && seen.size() < 12)
            seen.add(matcher.group().toUpperCase(Locale.US));

        synchronized (mLototDiagnosticLock)
        {
            for (int i = 0; i < mLototScannedDtcs.length() && seen.size() < 12; i++)
            {
                JSONObject item = mLototScannedDtcs.optJSONObject(i);
                if (item == null) continue;
                String code = item.optString("code", "").trim().toUpperCase(Locale.US);
                if (LOTOTI_DTC_PATTERN.matcher(code).matches()) seen.add(code);
            }
        }

        for (String code : seen)
        {
            try
            {
                DTCDatabase.DTC dtc = getLoToTiDtcDatabase().getDTC(code,
                        manufacturer == null || manufacturer.trim().isEmpty() ? null : manufacturer.trim());
                if (dtc != null)
                {
                    grounding.append("\nLOCAL DTC DATABASE: ").append(dtc.code)
                            .append(" | ").append(dtc.getTypeName())
                            .append(" | ").append(dtc.manufacturer == null ? "GENERIC" : dtc.manufacturer)
                            .append(" | ").append(dtc.description);
                }
                else grounding.append("\nLOCAL DTC DATABASE: ").append(code).append(" | not found");
            }
            catch (Exception ex)
            {
                grounding.append("\nLOCAL DTC DATABASE: ").append(code).append(" | lookup unavailable");
            }
        }
        return grounding.toString();
    }

    @Override
    public void askLoToTiAi(String json)
    {
        try {
            if(pollSampling||pollDialogPending)return;
            JSONObject request=new JSONObject(json==null?"{}":json);
            if(BetaAiCredential.enabled()){
                if(betaAi==null||betaAi.busy())return;
                if(betaCredential==null){publishLoToTiAiResult(false,null,LinguisticLabels.text(this, R.string.ling_enroll_first));return;}
                request.remove("action");request.remove("locationGrant");request.remove("shareLocation");request.remove("context");request.remove("interpretOnly");request.remove("previewSnapshot");
                if(BetaAiCredential.investor()){
                    Runnable submit=()->{betaAi.setSavedSharing(!BetaAiCredential.workshop()&&aiDataSharingAllowed());submitLoToTiAiRequest(request,null,null);};
                    if(aiDataSharingChoice()<0)showAiDataSharingDialog(submit);else submit.run();
                    return;
                }
                betaAi.askConsent(()->submitLoToTiAiRequest(request,null,null));return;
            }
            request.remove("locationGrant");
            JSONObject action=request.optJSONObject("action");
            if(action!=null&&"lototi.poll_permission".equals(action.optString("name"))){handlePollConsent(request,action);return;}
            clearPollPermission();pollRequestContext=null;
            if(request.optBoolean("shareLocation",false)){
                new AlertDialog.Builder(this).setTitle(LinguisticLabels.text(this, R.string.ling_location_title))
                    .setMessage(LinguisticLabels.text(this, R.string.ling_location_body))
                    .setPositiveButton(LinguisticLabels.text(this, R.string.ling_share_once),(dialog,which)->{
                        try{JSONObject fix=aiLocationFix();if(fix!=null)request.put("locationGrant",fix);}
                        catch(Exception ignored){}
                        submitLoToTiAiRequest(request,null,null);
                    })
                    .setNegativeButton(LinguisticLabels.text(this, R.string.ling_no_location),(dialog,which)->submitLoToTiAiRequest(request,null,null))
                    .setOnCancelListener(dialog->submitLoToTiAiRequest(request,null,null)).show();
                return;
            }
            submitLoToTiAiRequest(request,null,null);
        }catch(Exception e){clearPollPermission();publishLoToTiAiResult(false,null,LinguisticLabels.text(this, R.string.ling_permission_invalid));}
    }

    private JSONObject aiLocationFix() throws Exception {
        if(mLototGateway==null)return null;
        JSONObject gps=mLototGateway.getState().optJSONObject("gps");
        if(gps==null||!gps.optBoolean("enabled")||!gps.optBoolean("permission_granted")||!"active".equals(gps.optString("status")))return null;
        JSONObject fix=gps.optJSONObject("fix");
        if(fix==null)return null;
        long age=System.currentTimeMillis()-fix.optLong("observedAt",0);
        double y=fix.optDouble("latitude"),x=fix.optDouble("longitude"),acc=fix.optDouble("accuracyM");
        if(age<0||age>30000||!Double.isFinite(y)||!Double.isFinite(x)||!Double.isFinite(acc)||Math.abs(y)>90||Math.abs(x)>180||acc<0||acc>5000)return null;
        return new JSONObject().put("latitude",y).put("longitude",x).put("observedAt",fix.optLong("observedAt")).put("accuracyM",acc);
    }

    private String previewSnapshot() {
        try {
            JSONObject out=new JSONObject();
            if(BetaAiCredential.workshop()){
                String selected=getSharedPreferences("workshop-profile",0).getString("selected","generic_obd");
                if(WorkshopPacket.PROFILES.contains(selected))out.put("selected_profile",selected);
                WorkshopCatalogSelection.add(this,out);
            }
            if(!"live".equals(mLototStatus)&&!"demo".equals(mLototStatus))return out.put("source","unknown").put("readings",new JSONArray()).put("dtcs",new JSONArray()).toString();
            JSONObject v=getLotoTVehicleIdentity();
            String source=v.optString("source_type","unknown");
            if(!java.util.Set.of("physical_ecu","obd_session","dataset_replay","emulator","demo","unknown").contains(source))source="unknown";
            out.put("source",source);
            if(BetaAiCredential.workshop()){
                String selected=getSharedPreferences("workshop-profile",0).getString("selected","generic_obd");
                if(WorkshopPacket.PROFILES.contains(selected))out.put("selected_profile",selected);
            }
            for(String k:new String[]{"manufacturer","model","identity_status","candidate_profile_id","profile_match_status"}) {
                String x=v.optString(k,"");if(x.matches("[A-Za-z0-9 _.-]{1,80}"))out.put(k,x);
            }
            JSONArray rows=new JSONArray();JSONArray a=LotoTObdSignals.collect("obd");long now=System.currentTimeMillis();
            java.util.Set<String> seen=new java.util.HashSet<>();
            for(int i=0;i<a.length();i++){
                JSONObject x=a.optJSONObject(i);if(x==null||x.has("profile")||!"obd".equals(x.optString("source"))||!(x.opt("value") instanceof Number))continue;
                long stamp=x.optLong("updated_at");double val=x.optDouble("value");
                if(!BetaActionPolicy.fresh(now,stamp)||!Double.isFinite(val))continue;
                for(var e:PollDemand.MEASUREMENTS.entrySet()){
                    String id=e.getKey();var m=e.getValue();
                    if(x.optInt("pid")!=m.pid()||!m.mnemonic().equals(x.optString("mnemonic"))||betaUnit(id,x.optString("unit")).isEmpty()||!BetaActionPolicy.valueValid(id,val)||!seen.add(id))continue;
                    rows.put(new JSONObject().put("id",id).put("value",val).put("unit",BetaActionPolicy.UNITS.get(id)));
                }
            }
            out.put("readings",rows);
            if(BetaAiCredential.workshop()){
                JSONArray enhanced=new JSONArray();java.util.Set<String> ids=new java.util.HashSet<>();
                for(int i=0;i<a.length()&&enhanced.length()<40;i++){
                    JSONObject x=a.optJSONObject(i);if(x==null||!x.has("profile")||!"obd".equals(x.optString("source"))||!(x.opt("value") instanceof Number))continue;
                    String id=x.optString("key"),unit=x.optString("unit");double val=x.optDouble("value");
                    if(!WorkshopPacket.key(id)||!WorkshopPacket.unit(unit)||!Double.isFinite(val)||!BetaActionPolicy.fresh(now,x.optLong("updated_at"))||!ids.add(id))continue;
                    enhanced.put(new JSONObject().put("id",id).put("value",val).put("unit",unit).put("formula_status","candidate_not_validated"));
                }
                out.put("enhanced_readings",enhanced);
            }
            JSONArray codes=new JSONArray();
            synchronized(mLototDiagnosticLock){
                long age=now-mLototFaultScanAt;
                if(age>=0&&age<=120000&&java.util.Set.of("ready","incomplete").contains(mLototFaultScanStatus)){
                    out.put("scan_status",mLototFaultScanStatus);
                    for(int i=0;i<mLototScannedDtcs.length()&&codes.length()<20;i++){
                        JSONObject x=mLototScannedDtcs.optJSONObject(i);if(x==null)continue;
                        String code=x.optString("code","").toUpperCase(Locale.ROOT);
                        if(code.matches("[PBCU][0-9A-F]{4}|[0-9A-F]{6}"))codes.put(code);
                    }
                }
            }
            out.put("dtcs",codes);return out.toString();
        }catch(Exception e){return "";}
    }

    private void submitLoToTiAiRequest(JSONObject request,JSONObject grant,JSONObject pollResult)
    {
        try
        {
            String question = request.optString("question", "").trim();
            String context = request.optString("context", "");
            String manufacturer = request.optString("manufacturer", "").trim();
            if (manufacturer.isEmpty())
            {
                JSONObject identity = getLotoTVehicleIdentity();
                manufacturer = identity.optString("dtc_manufacturer", identity.optString("manufacturer", "")).trim();
            }
            String responseLanguage = request.optString("language", mLototLanguage == null ? "en" : mLototLanguage);
            if (question.isEmpty())
            {
                publishLoToTiAiResult(false, null, "Ask LoToTi AI a question first.");
                return;
            }
            String groundedContext = BetaAiCredential.enabled()?(BetaAiCredential.investor()&&aiDataSharingAllowed()?previewSnapshot():""):context
                    + buildLoToTiVehicleGrounding()
                    + buildLoToTiDtcGrounding(question, manufacturer);
            publishLoToTiAiPending();
            final long turn=++chatGeneration;
            JSONObject turnState=BetaAiCredential.enabled()?new JSONObject().put("scanSession",betaAi==null||(BetaAiCredential.investor()&&!aiDataSharingAllowed())?"":betaAi.acknowledged()).put("actionProtocolVersion",1):pollState(grant,pollResult);
            if(betaAi!=null)betaAi.chatStarted();
            JSONObject location=request.optJSONObject("locationGrant");
            if(request.optBoolean("interpretOnly",false)&&grant==null&&pollResult==null&&request.optJSONObject("action")==null)turnState.put("interpretOnly",true);
            else if(location!=null&&grant==null&&pollResult==null)turnState.put("locationGrant",location);
            request.remove("locationGrant");
            getLoToTiAiClient().ask(question, groundedContext, responseLanguage, request.optJSONObject("action"),turnState, new LoToTiAiClient.Callback()
            {
                @Override public void onAttempt()
                {
                    runOnUiThread(() -> {if(turn==chatGeneration) publishLoToTiAiAttempt();});
                }

                @Override public void onDelta(String delta)
                {
                    runOnUiThread(() -> {if(turn==chatGeneration) publishLoToTiAiDelta(delta);});
                }

                @Override public void onTool(JSONObject event){
                    runOnUiThread(()->{
                        if(turn!=chatGeneration)return;
                        JSONObject state=getLoToTiAiClient().getState();
                        try{state.put("status","tool_running").put("toolEvent",event);}catch(Exception ignored){}
                        publishLoToTiAiState(state);
                    });
                }

                @Override public void onSuccess(String text)
                {
                    runOnUiThread(() -> {if(turn==chatGeneration){publishLoToTiAiResult(true, text, null);if(betaAi!=null)betaAi.chatFinished(true);}});
                }

                @Override public void onError(String message)
                {
                    runOnUiThread(() -> {if(turn==chatGeneration){publishLoToTiAiResult(false, null, message);if(betaAi!=null)betaAi.chatFinished(false);}});
                }
            });
        }
        catch (Exception ex)
        {
            publishLoToTiAiResult(false, null, "Invalid AI request.");
        }
    }


    private void publishLoToTiAiAttempt()
    {
        JSONObject state = getLoToTiAiClient().getState();
        try
        {
            state.put("status", "trying");
        }
        catch (Exception ignored) { }
        publishLoToTiAiState(state);
    }

    private void publishLoToTiAiDelta(String delta)
    {
        if (delta == null || delta.isEmpty()) return;
        JSONObject state = getLoToTiAiClient().getState();
        try
        {
            state.put("status", "streaming");
            state.put("delta", delta);
        }
        catch (Exception ignored) { }
        publishLoToTiAiState(state);
    }

    private void publishLoToTiAiPending()
    {
        JSONObject state = new JSONObject();
        try { state.put("status", "thinking"); }
        catch (Exception ignored) { }
        publishLoToTiAiState(state);
    }

    private void publishLoToTiAiResult(boolean success, String text, String error)
    {
        JSONObject state = getLoToTiAiClient().getState();
        JSONObject execution=null;
        try
        {
            state.put("status", success ? "ready" : "error");
            if (success && text != null && text.startsWith("LOTOTI_AGUI_V1:")) {
                JSONObject result = new JSONObject(text.substring("LOTOTI_AGUI_V1:".length()));
                state.put("text", result.getString("text"));
                state.put("interaction", result.opt("interaction"));
                state.put("protocol", "ag-ui");
                state.put("toolEvents",result.optJSONArray("toolEvents"));
                state.put("interpretationUnavailable",result.optBoolean("interpretationUnavailable"));
                execution=result.optJSONObject("pollExecution");
                JSONObject interaction=result.optJSONObject("interaction");
                JSONObject intent=interaction==null?null:interaction.optJSONObject("intent");
                if(execution==null){
                    pollAuthorization.clear();pollRequestContext=null;
                    if(intent!=null&&"poll_permission".equals(intent.optString("type"))&&CommService.elm!=null){
                        try{
                            var ids=pollIds(intent.getJSONArray("measurements"));
                            if(!pollAvailable().containsAll(ids)||!pollAuthorization.offer(interaction.getString("surfaceId"),ids,CommService.elm.pollGeneration(),pollClock()))state.put("interaction",JSONObject.NULL);
                        }catch(Exception ignored){state.put("interaction",JSONObject.NULL);}
                    }
                }
            } else {clearPollPermission();pollRequestContext=null;state.put("text", text == null ? JSONObject.NULL : text);}
            state.put("error", error == null ? JSONObject.NULL : error);
        }
        catch (Exception ignored) { }
        publishLoToTiAiState(state);
        if(execution!=null){
            try{startApprovedPoll(execution);}
            catch(Exception e){clearPollPermission();publishLoToTiAiResult(false,null,"Invalid or expired measurement authorization.");}
        }
    }

    private void publishLoToTiAiState(JSONObject state)
    {
        if (state == null) return;
        try { mLoToTiLastAiState = new JSONObject(state.toString()); }
        catch (Exception ignored) { mLoToTiLastAiState = state; }
        if (!mLototReady || mLototWebView == null) return;
        String encoded = JSONObject.quote(state.toString());
        mLototWebView.evaluateJavascript(
                "window.lototSetAiState && window.lototSetAiState(" + encoded + ");", null);
    }

    @Override
    public void onLotoTBluetoothChanged()
    {
        publishLotoTBluetoothState();
    }

    private String normalizeLotoTBluetoothMedium(String medium)
    {
        return LotoTBluetoothManager.MEDIUM_BLE.equals(medium)
                ? LotoTBluetoothManager.MEDIUM_BLE
                : LotoTBluetoothManager.MEDIUM_CLASSIC;
    }

    private void prepareLotoTBluetoothAction(String action, String medium, String address)
    {
        mLototPendingBluetoothAction = action;
        mLototPendingBluetoothAddress = address;
        mLototBluetoothMedium = normalizeLotoTBluetoothMedium(medium);
        mLototBluetoothError = null;

        if (mLototBluetoothManager == null || !mLototBluetoothManager.isAvailable())
        {
            mLototBluetoothError = getString(R.string.lotot_bt_unavailable);
            publishLotoTBluetoothState();
            return;
        }

        ArrayList<String> missingPermissions = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN)
                    != PackageManager.PERMISSION_GRANTED)
            {
                missingPermissions.add(Manifest.permission.BLUETOOTH_SCAN);
            }
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED)
            {
                missingPermissions.add(Manifest.permission.BLUETOOTH_CONNECT);
            }
        }
        else if ("scan".equals(action)
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED)
        {
            missingPermissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }

        if (!missingPermissions.isEmpty())
        {
            ActivityCompat.requestPermissions(this,
                    missingPermissions.toArray(new String[0]),
                    REQUEST_LOTOT_BT_PERMISSIONS);
            return;
        }

        if (!mLototBluetoothManager.isEnabled())
        {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE),
                    REQUEST_LOTOT_ENABLE_BT);
            return;
        }

        executePendingLotoTBluetoothAction();
    }

    @SuppressLint("MissingPermission")
    private void executePendingLotoTBluetoothAction()
    {
        if (mLototBluetoothManager == null || mLototPendingBluetoothAction == null) return;
        String action = mLototPendingBluetoothAction;
        String address = mLototPendingBluetoothAddress;
        mLototPendingBluetoothAction = null;
        mLototPendingBluetoothAddress = null;

        if ("scan".equals(action))
        {
            mLototBluetoothManager.startScan(mLototBluetoothMedium);
            publishLotoTBluetoothState();
            return;
        }

        if (!"connect".equals(action) || address == null) return;
        mLototBluetoothManager.stopScan();
        stopDemoService();
        mLototManualDisconnect = false;
        mLototLossLatched = false;
        mLototWatchdogTriggered = false;
        if (mCommService != null)
        {
            mCommService.suppressConnectionLossNotification();
            mCommService.stop();
            mCommService = null;
        }

        mBluetoothAdapter = mLototBluetoothManager.getAdapter();
        mLototConnectedAddress = address;
        mLototConnectedMedium = mLototBluetoothMedium;
        mLototSelectedDeviceName = mLototBluetoothManager.getName(address);
        mConnectedDeviceName = null;
        mLototBluetoothError = null;
        setLotoTVehicleSessionActive(true);
        setLotoTStatus("connecting");
        publishLotoTBluetoothState();

        prefs.edit()
                .putString(PRESELECT.LAST_DEV_ADDRESS.toString(), address)
                .putString(SettingsActivity.KEY_COMM_MEDIUM,
                        String.valueOf(LotoTBluetoothManager.MEDIUM_BLE.equals(mLototBluetoothMedium)
                                ? CommService.MEDIUM.BLE.ordinal()
                                : CommService.MEDIUM.BLUETOOTH.ordinal()))
                .apply();

        if (LotoTBluetoothManager.MEDIUM_BLE.equals(mLototBluetoothMedium))
        {
            CommService.medium = CommService.MEDIUM.BLE;
            connectBleDevice(address, false);
        }
        else
        {
            CommService.medium = CommService.MEDIUM.BLUETOOTH;
            connectBtDevice(address, false);
        }
    }

    private void publishLotoTBluetoothState()
    {
        if (!mLototReady || mLototWebView == null) return;
        try
        {
            JSONObject state = new JSONObject();
            boolean available = mLototBluetoothManager != null
                    && mLototBluetoothManager.isAvailable();
            state.put("available", available);
            state.put("enabled", available && mLototBluetoothManager.isEnabled());
            state.put("scanning", mLototBluetoothManager != null
                    && mLototBluetoothManager.isScanning());
            state.put("medium", mLototBluetoothMedium);
            state.put("status", mLototStatus);
            state.put("error", mLototBluetoothError == null
                    ? JSONObject.NULL : mLototBluetoothError);
            JSONArray devices = mLototBluetoothManager == null
                    ? new JSONArray()
                    : mLototBluetoothManager.getDevices(mLototBluetoothMedium);
            state.put("devices", devices);

            if (mLototConnectedAddress != null)
            {
                JSONObject selected = new JSONObject();
                String selectedName = mConnectedDeviceName;
                if (selectedName == null || selectedName.trim().isEmpty())
                    selectedName = mLototSelectedDeviceName;
                if (selectedName == null || selectedName.trim().isEmpty())
                    selectedName = getString(R.string.lotot_obd_adapter);
                selected.put("name", selectedName);
                selected.put("address", mLototConnectedAddress);
                selected.put("medium", mLototConnectedMedium == null
                        ? mLototBluetoothMedium : mLototConnectedMedium);
                state.put("selectedDevice", selected);
            }
            else
            {
                state.put("selectedDevice", JSONObject.NULL);
            }

            if ("live".equals(mLototStatus) && mLototConnectedAddress != null)
            {
                JSONObject connected = new JSONObject();
                String name = mConnectedDeviceName;
                if (name == null || name.trim().isEmpty()) name = mLototSelectedDeviceName;
                if (name == null || name.trim().isEmpty()) name = getString(R.string.lotot_obd_adapter);
                connected.put("name", name);
                connected.put("address", mLototConnectedAddress);
                connected.put("medium", mLototConnectedMedium == null
                        ? mLototBluetoothMedium : mLototConnectedMedium);
                state.put("connectedDevice", connected);
            }
            else
            {
                state.put("connectedDevice", JSONObject.NULL);
            }

            if (mLototLastDeviceAddress != null)
            {
                JSONObject lastDevice = new JSONObject();
                lastDevice.put("name", mLototLastDeviceName == null
                        ? getString(R.string.lotot_obd_adapter) : mLototLastDeviceName);
                lastDevice.put("address", mLototLastDeviceAddress);
                lastDevice.put("medium", mLototLastDeviceMedium == null
                        ? mLototBluetoothMedium : mLototLastDeviceMedium);
                state.put("lastDevice", lastDevice);
            }
            else
            {
                state.put("lastDevice", JSONObject.NULL);
            }

            String encoded = JSONObject.quote(state.toString());
            mLototWebView.evaluateJavascript(
                    "window.lototSetBluetoothState && window.lototSetBluetoothState(" + encoded + ");",
                    null);
            if (BuildConfig.DEBUG) Log.d("LotoTBluetooth", state.toString());
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to publish LotoT Bluetooth state", ex);
        }
    }

    private void publishLotoTBuiltinState()
    {
        if (!mLototReady || mLototWebView == null || mLototGateway == null) return;
        try
        {
            JSONObject state = mLototGateway.getState();
            String encoded = JSONObject.quote(state.toString());
            mLototWebView.evaluateJavascript(
                    "window.lototSetBuiltinState && window.lototSetBuiltinState(" + encoded + ");",
                    null);
            if (BuildConfig.DEBUG) Log.d("LotoTBuiltins", state.toString());
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to publish LotoT built-in state", ex);
        }
    }

    @Override
    public void onGatewayStateChanged()
    {
        runOnUiThread(() ->
        {
            if (isDestroyed()) return;
            if (mLototGateway != null && mCommService != null && !mLototGateway.hasVehicleSession())
                onDisconnect();
            publishLotoTBuiltinState();
            publishLotoTTelemetry();
        });
    }

    private void publishLotoTLanguage()
    {
        if (!mLototReady || mLototWebView == null) return;
        String language = JSONObject.quote(mLototLanguage == null ? "en" : mLototLanguage);
        mLototWebView.evaluateJavascript(
                "window.lototSetLanguage && window.lototSetLanguage(" + language + ");",
                null);
    }

    private void setLotoTStatus(String status)
    {
        mLototStatus = status;
        if(!"live".equals(status))clearPollPermission();
        publishLotoTStatus();
        publishLotoTBluetoothState();
    }

    private void publishLotoTStatus()
    {
        if(BetaAiCredential.investor())SupportReport.noteConnection(mLototStatus);
        if (!mLototReady || mLototWebView == null) return;
        String status = JSONObject.quote(mLototStatus);
        mLototWebView.evaluateJavascript(
                "window.lototSetStatus && window.lototSetStatus(" + status + ");",
                null);
    }

    private Object getLotoTValue(String mnemonic)
    {
        try
        {
            // Do not expose zero-initialised registry values while disconnected.
            if (getMode() != MODE.DEMO && !"demo".equals(mLototStatus)
                    && !"live".equals(mLototStatus))
                return JSONObject.NULL;

            // AndrOBD updates these EcuDataItem process variables directly when
            // each PID response is decoded. Numeric zero is valid; "n/a", NaN,
            // empty payloads and unsupported PIDs remain unavailable.
            EcuDataItem item = EcuDataItems.byMnemonic.get(mnemonic);
            if (item == null || item.pv == null || item.updatedAt <= 0L
                    || System.currentTimeMillis() - item.updatedAt > 60_000L) return JSONObject.NULL;
            Object value = item.pv.get(EcuDataPv.FID_VALUE);
            if (value instanceof Number)
            {
                double numeric = ((Number) value).doubleValue();
                return Double.isFinite(numeric) ? numeric : JSONObject.NULL;
            }
            return JSONObject.NULL;
        }
        catch (Exception ex)
        {
            return JSONObject.NULL;
        }
    }

    private void resetLotoTSignalTimestamps()
    {
        for (EcuDataItem item : EcuDataItems.byMnemonic.values())
        {
            if (item != null) { item.updatedAt = 0L; item.availability = "not_measured"; }
        }
        // Vehicle identity belongs to a single connection/session. Invalidating
        // all timestamps above prevents a VIN from a previous car being reused.
        mLototVehicleIdentityRequested = false;
        mLototVehicleIdentityAttempts = 0;
    }

    private boolean hasLotoTDecodedMode01Data()
    {
        // Built-in GPS/motion signals can exist while the ECU is still
        // initializing, so they must never trigger Mode 09. Require at least
        // one process variable that is populated by a real Mode-01 response.
        String[] mnemonics = {
                "number_fault_codes", "engine_speed", "vehicle_speed",
                "engine_load_calculated", "engine_coolant_temperature",
                "mass_airflow", "ecu_voltage"
        };
        for (String mnemonic : mnemonics)
        {
            EcuDataItem item = EcuDataItems.byMnemonic.get(mnemonic);
            if (item != null && item.updatedAt > 0L) return true;
        }
        return false;
    }

    private Object getLotoTRawValue(String mnemonic)
    {
        try
        {
            EcuDataItem item = EcuDataItems.byMnemonic.get(mnemonic);
            if (item == null || item.pv == null || item.updatedAt <= 0L) return null;
            Object value = item.pv.get(EcuDataPv.FID_VALUE);
            if (value instanceof Number)
            {
                double numeric = ((Number) value).doubleValue();
                return Double.isFinite(numeric) ? value : null;
            }
            if (value == null) return null;

            String raw = String.valueOf(value);
            StringBuilder clean = new StringBuilder(raw.length());
            for (int i = 0; i < raw.length(); i++)
            {
                char c = raw.charAt(i);
                if (c >= 0x20 && c != 0x7F) clean.append(c);
            }
            String text = clean.toString().trim();
            return text.isEmpty() || "n/a".equalsIgnoreCase(text) ? null : text;
        }
        catch (Exception ex)
        {
            return null;
        }
    }

    private void putLotoTIdentityText(JSONObject target, String key, String mnemonic)
    {
        Object value = getLotoTRawValue(mnemonic);
        if (value == null) return;
        try { target.put(key, String.valueOf(value).trim()); }
        catch (Exception ignored) { }
    }

    private JSONObject getLotoTVehicleIdentity()
    {
        JSONObject vehicle = new JSONObject();
        try
        {
            if (!("live".equals(mLototStatus) || "demo".equals(mLototStatus))) return vehicle;

            Object rawVin = getLotoTRawValue("vehicle_identification_number");
            if (rawVin != null)
            {
                String vin = String.valueOf(rawVin).replaceAll("\\s+", "").toUpperCase(Locale.US);
                if (LOTOTI_VIN_PATTERN.matcher(vin).matches())
                {
                    vehicle.put("vin", vin);
                    vehicle.put("wmi", vin.substring(0, 3));
                }
            }
            putLotoTIdentityText(vehicle, "calibration_id", "calibration_identifier");
            putLotoTIdentityText(vehicle, "calibration_id_2", "calibration_identifier2");
            putLotoTIdentityText(vehicle, "ecu_name", "ecu_name");

            if ("live".equals(mLototStatus) && CommService.elm != null) {
                com.fr3ts0n.ecu.prot.obd.VehicleIdentitySession session = CommService.elm.vehicleIdentity();
                String captured = session.vin();
                vehicle.put("identity_status", session.state());
                String identityState = session.state();
                if ("identified".equals(identityState) || "partial".equals(identityState)) {
                    // Calibration/module identity is independently useful even when VIN is missing.
                    vehicle.remove("vin"); vehicle.remove("wmi"); vehicle.remove("calibration_id"); vehicle.remove("calibration_id_2"); vehicle.remove("ecu_name");
                    boolean vinVerified = !captured.isEmpty() && "identified".equals(identityState);
                    vehicle.put("identity_verified", vinVerified);
                    if (vinVerified) {
                        vehicle.put("vin", captured);
                        vehicle.put("wmi", captured.substring(0,3));
                        for (java.util.Map.Entry<String,String> e : com.fr3ts0n.ecu.prot.obd.VehicleIdentitySession.decodeVin(captured).entrySet()) {
                            if ("model_year".equals(e.getKey())) vehicle.put(e.getKey(), Integer.parseInt(e.getValue()));
                            else vehicle.put(e.getKey(), e.getValue());
                        }
                        vehicle.put("dtc_manufacturer", vehicle.optString("manufacturer", ""));
                    }
                    vehicle.put("profile_id", "generic_obd");
                    java.util.Map<String,java.util.Map<String,String>> modules = session.modules();
                    vehicle.put("modules", new JSONObject(modules));
                    vehicle.put("enhanced_polling_state", CommService.elm.audiProfile().state());
                    vehicle.put("additional_module_identities",new JSONObject(CommService.elm.audiProfile().moduleIdentities()));
                    vehicle.put("enhanced_support", new JSONObject(CommService.elm.audiProfile().support()));
                    java.util.Map<String,String> audiMatch = com.fr3ts0n.ecu.prot.obd.VehicleIdentitySession.matchPowertrain(captured,modules);
                    if ("calibration_matched".equals(audiMatch.get("profile_match_status"))) {
                        vehicle.put("audi_candidate_count", com.fr3ts0n.ecu.prot.obd.AudiReadSession.candidateCount());
                        vehicle.put("profile_source", com.fr3ts0n.ecu.prot.obd.DiagnosticProfile.source("audi-cuwa.profile.tsv","Bundled public definitions"));
                        vehicle.put("enhanced_support",new JSONObject(CommService.elm.audiProfile().catalogSupport("DQ500 DSG".equals(audiMatch.get("transmission")))));
                    }
                    for (java.util.Map.Entry<String,String> e : com.fr3ts0n.ecu.prot.obd.VehicleIdentitySession.matchPowertrain(captured, modules).entrySet()) {
                        vehicle.put(e.getKey(), e.getValue());
                    }
                    if (com.fr3ts0n.ecu.prot.obd.VehicleIdentitySession.matchesPeugeotFieldCalibration(captured,modules)) {
                        vehicle.put("candidate_profile_id", "peugeot_208_edc17c10_br2");
                        vehicle.put("profile_match_status", "field_calibration_candidate");
                        vehicle.put("peugeot_polling_state", CommService.elm.peugeotProfile().state());
                        JSONObject psaSupport = new JSONObject();
                        for (var e : CommService.elm.peugeotProfile().fieldSupport().entrySet())
                            psaSupport.put(String.format(Locale.ROOT,"%02X", e.getKey()),e.getValue());
                        vehicle.put("peugeot_record_support", psaSupport);
                        vehicle.put("profile_match_evidence", "Observed on user-selected Peugeot 208 field test; exact ECU family not verified");
                    }
                    java.util.Map<String,String> engine = modules.get("7E8");
                    if (engine != null) {
                        vehicle.put("ecu_name", engine.get("name"));
                        vehicle.put("calibration_id", engine.get("calibration_1"));
                        vehicle.put("calibration_id_2", engine.get("calibration_2"));
                    }
                } else if (!"unsupported_transport".equals(identityState)) {
                    vehicle.remove("vin"); vehicle.remove("wmi"); vehicle.remove("calibration_id"); vehicle.remove("calibration_id_2"); vehicle.remove("ecu_name");
                }
            }

            String vin = vehicle.optString("vin", "").trim().toUpperCase(Locale.US);
            String calibration = vehicle.optString("calibration_id", "").trim().toUpperCase(Locale.US);
            String ecuName = vehicle.optString("ecu_name", "").trim().toUpperCase(Locale.US);
            boolean lototExternalEmulator = vin.startsWith("L0T0T")
                    || calibration.startsWith("LOTOT-EMU-")
                    || ecuName.startsWith("LOTOT-");

            if ("demo".equals(mLototStatus))
            {
                String replayId = ElmProt.getDemoScenario();
                vehicle.put("source", "demo_mode09");
                if (replayId.startsWith("replay_")) {
                    vehicle.put("source_type", "dataset_replay");
                    vehicle.put("source", "dieselobd_test_split_replay");
                    vehicle.put("source_profile", "DieselOBD CC BY 4.0, sampled recorded rows; synthetic 500ms clock; inferred unit conversions; not live ECU measurements");
                    vehicle.put("profile_id", replayId);
                    vehicle.put("vin_synthetic", true);
                    switch (replayId) {
                        case "replay_peugeot_expert_2014":
                            vehicle.put("manufacturer", "Peugeot"); vehicle.put("dtc_manufacturer", "PEUGEOT");
                            vehicle.put("model", "Expert"); vehicle.put("model_year", 2014); vehicle.put("engine", "2.0 HDi"); break;
                        case "replay_chevrolet_captiva_2011":
                            vehicle.put("manufacturer", "Chevrolet"); vehicle.put("dtc_manufacturer", "CHEVY");
                            vehicle.put("model", "Captiva"); vehicle.put("model_year", 2011); vehicle.put("engine", "2.0 Diesel"); break;
                        case "replay_kia_sportage_2017":
                            vehicle.put("manufacturer", "Kia"); vehicle.put("dtc_manufacturer", "KIA");
                            vehicle.put("model", "Sportage"); vehicle.put("model_year", 2017); vehicle.put("engine", "2.0 Diesel"); break;
                        case "replay_citroen_berlingo_2014":
                            vehicle.put("manufacturer", "Citroën"); vehicle.put("dtc_manufacturer", "CITROEN");
                            vehicle.put("model", "Berlingo"); vehicle.put("model_year", 2014); vehicle.put("engine", "1.6 Diesel"); break;
                        case "replay_peugeot_2008_2022":
                            vehicle.put("manufacturer", "Peugeot"); vehicle.put("dtc_manufacturer", "PEUGEOT");
                            vehicle.put("model", "2008"); vehicle.put("model_year", 2022); vehicle.put("engine", "1.5 Diesel"); break;
                        case "replay_healthy_unattributed":
                            vehicle.put("source_profile", "DieselOBD unlabeled fault-free rows, unknown make and model; 500ms reconstructed playback clock"); break;
                        default: break;
                    }
                } else {
                    vehicle.put("source_type", "demo");
                    vehicle.put("source_profile", "LoToTi internal generic Demo ECU");
                }
            }
            else if ("live".equals(mLototStatus) && "network".equals(mLototConnectedMedium)
                    && "100.73.225.127:35017".equals(mLototConnectedAddress))
            {
                // Known private lab endpoint, not proof of a physical vehicle or VIN.
                vehicle.put("source", "recorded_peugeot_208_idle_replay");
                vehicle.put("source_type", "dataset_replay");
                vehicle.put("source_profile", "Captured Peugeot 208 parked-idle ECU replies; synthetic ELM adapter and discovery bitmap; historical measurements, not current physical readings");
                vehicle.put("identity_verified", false);
                vehicle.remove("vin"); vehicle.remove("wmi");
                if ("field_calibration_candidate".equals(vehicle.optString("profile_match_status"))) {
                    vehicle.put("manufacturer", "Peugeot");
                    vehicle.put("model", "208");
                    vehicle.put("engine", "1.6 HDi");
                    vehicle.put("dtc_manufacturer", "PEUGEOT");
                }
            }
            else if ("live".equals(mLototStatus) && "network".equals(mLototConnectedMedium)
                    && ("100.73.225.127:35003".equals(mLototConnectedAddress) || "100.73.225.127:35004".equals(mLototConnectedAddress)))
            {
                vehicle.put("source", "recorded_audi_ecu_replay");
                vehicle.put("source_type", "dataset_replay");
                vehicle.put("source_profile", "Recorded Audi ECU replies, mixed capture phases; synthetic test VIN and ELM adapter, not current vehicle measurements");
                vehicle.put("vin_synthetic", true);
                vehicle.put("identity_verified", false);
                if ("100.73.225.127:35004".equals(mLototConnectedAddress)) {
                    vehicle.put("source", "recorded_audi_q3_acceptance_fixture");
                    vehicle.put("source_profile", "Recorded physical Audi Q3 CUWA engine, DQ500 transmission and confirmed module replies; synthetic VIN; historical measurements, not current physical readings");
                    vehicle.put("profile_id", "audi_q3_8u_cuwa_edc17c64");
                    vehicle.put("candidate_profile_id", "audi_q3_8u_cuwa_edc17c64");
                    vehicle.put("manufacturer", "Audi");
                    vehicle.put("model", "Q3");
                    vehicle.put("engine", "CUWA 2.0 TDI");
                    vehicle.put("transmission", "DQ500 DSG");
                    vehicle.put("vin_synthetic", true);
                }
            }
            else if (lototExternalEmulator)
            {
                vehicle.put("source", "obd_mode09_emulator_marker");
                vehicle.put("source_type", "emulator");
                if (vin.startsWith("L0T0T")) vehicle.put("vin_synthetic", true);

                if (calibration.contains("PEXPRT") || ecuName.contains("PEUGEOT-EXPERT"))
                {
                    vehicle.put("profile_id", "peugeot_expert_2014");
                    vehicle.put("source_profile", "Peugeot Expert 2014 2.0 HDi — DieselOBD replay");
                    vehicle.put("manufacturer", "Peugeot");
                    vehicle.put("dtc_manufacturer", "PEUGEOT");
                    vehicle.put("model", "Expert");
                    vehicle.put("model_year", 2014);
                    vehicle.put("engine", "2.0 HDi");
                }
                else if (calibration.contains("CAPTIV") || ecuName.contains("CAPTIVA"))
                {
                    vehicle.put("profile_id", "chevrolet_captiva_2011");
                    vehicle.put("source_profile", "Chevrolet Captiva 2011 2.0 Diesel — DieselOBD replay");
                    vehicle.put("manufacturer", "Chevrolet");
                    vehicle.put("dtc_manufacturer", "CHEVY");
                    vehicle.put("model", "Captiva");
                    vehicle.put("model_year", 2011);
                    vehicle.put("engine", "2.0 Diesel");
                }
                else if (calibration.contains("KIASPT") || ecuName.contains("KIA-SPORTAGE"))
                {
                    vehicle.put("profile_id", "kia_sportage_2017");
                    vehicle.put("source_profile", "Kia Sportage 2017 2.0 Diesel — DieselOBD replay");
                    vehicle.put("manufacturer", "Kia");
                    vehicle.put("dtc_manufacturer", "KIA");
                    vehicle.put("model", "Sportage");
                    vehicle.put("model_year", 2017);
                    vehicle.put("engine", "2.0 Diesel");
                }
                else if (calibration.contains("BERLNG") || ecuName.contains("CITROEN-BERL"))
                {
                    vehicle.put("profile_id", "citroen_berlingo_2014");
                    vehicle.put("source_profile", "Citroën Berlingo 2014 1.6 Diesel — DieselOBD replay");
                    vehicle.put("manufacturer", "Citroën");
                    vehicle.put("dtc_manufacturer", "CITROEN");
                    vehicle.put("model", "Berlingo");
                    vehicle.put("model_year", 2014);
                    vehicle.put("engine", "1.6 Diesel");
                }
                else if (calibration.contains("P2008X") || ecuName.contains("PEUGEOT-2008"))
                {
                    vehicle.put("profile_id", "peugeot_2008_2022");
                    vehicle.put("source_profile", "Peugeot 2008 2022 1.5 Diesel — DieselOBD replay");
                    vehicle.put("manufacturer", "Peugeot");
                    vehicle.put("dtc_manufacturer", "PEUGEOT");
                    vehicle.put("model", "2008");
                    vehicle.put("model_year", 2022);
                    vehicle.put("engine", "1.5 Diesel");
                }
                else if (calibration.contains("HLTHY1") || ecuName.contains("HEALTHY-REF"))
                {
                    vehicle.put("profile_id", "dieselobd_healthy_reference");
                    vehicle.put("source_profile", "DieselOBD Healthy Reference A — vehicle identity unavailable in processed master");
                }
                else if (calibration.contains("FORZA") || ecuName.contains("FORZA"))
                {
                    vehicle.put("profile_id", "forza_live");
                    vehicle.put("source_profile", "Forza Motorsport live telemetry bridge");
                }
                else
                {
                    vehicle.put("source_profile", "LoToT external ELM emulator");
                }
            }
            else if (vehicle.has("vin") || vehicle.has("calibration_id") || vehicle.has("ecu_name"))
            {
                // Mode 09 proves an OBD identity response was received; it does
                // not by itself prove the transport is a physical vehicle rather
                // than an unmarked simulator. Keep provenance deliberately neutral.
                vehicle.put("source", "obd_mode09");
                vehicle.put("source_type", "obd_session");
            }
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to build LoToTi vehicle identity state", ex);
        }
        return vehicle;
    }

    private void requestLotoTVehicleIdentity()
    {
        if (mLototVehicleIdentityRequested || CommService.elm == null) return;
        if (!("live".equals(mLototStatus) || "demo".equals(mLototStatus))) return;
        if (mLototVehicleIdentityAttempts >= LOTOT_VEHICLE_IDENTITY_MAX_ATTEMPTS) return;
        mLototVehicleIdentityRequested = true;
        mLototVehicleIdentityAttempts++;
        final int attempt = mLototVehicleIdentityAttempts;
        executor.execute(() ->
        {
            try
            {
                // Never log returned VIN/identity values. The request attempt is
                // safe to log and makes transport timing failures diagnosable.
                if (BuildConfig.DEBUG) Log.d("LotoTIdentity", "Mode09 request attempt=" + attempt);
                CommService.elm.requestVehicleIdentity();
                Thread.sleep(getMode() == MODE.DEMO ? 150L : 1000L);
                runOnUiThread(() ->
                {
                    JSONObject identity = getLotoTVehicleIdentity();
                    boolean retry = !identity.has("vin")
                            && mLototVehicleIdentityAttempts < LOTOT_VEHICLE_IDENTITY_MAX_ATTEMPTS
                            && ("live".equals(mLototStatus) || "demo".equals(mLototStatus));
                    // Keep the in-flight latch set while publishing, otherwise the
                    // telemetry publisher would immediately start a duplicate retry.
                    publishLotoTTelemetry();
                    mLototVehicleIdentityRequested = false;
                    if (retry)
                    {
                        mLototGatewayHandler.postDelayed(this::requestLotoTVehicleIdentity,
                                LOTOT_VEHICLE_IDENTITY_RETRY_MS);
                    }
                });
            }
            catch (Exception error)
            {
                mLototVehicleIdentityRequested = false;
                if (mLototVehicleIdentityAttempts < LOTOT_VEHICLE_IDENTITY_MAX_ATTEMPTS)
                    mLototGatewayHandler.postDelayed(this::requestLotoTVehicleIdentity,
                            LOTOT_VEHICLE_IDENTITY_RETRY_MS);
                log.log(Level.FINER, "LoToTi Mode 09 identity request failed", error);
            }
        });
    }

    private JSONArray getLotoTSignals()
    {
        JSONArray signals = new JSONArray();
        try
        {
            if ("live".equals(mLototStatus) || "demo".equals(mLototStatus))
            {
            signals = LotoTObdSignals.collect("demo".equals(mLototStatus) ? "demo" : "obd");
                if ("demo".equals(mLototStatus) && ElmProt.getDemoScenario().startsWith("replay_")) {
                    // Dataset has no readiness/MIL measurements: Mode 01 decoding
                    // exposes synthetic zeroes for these fields, so suppress them.
                    for (int i = signals.length() - 1; i >= 0; --i) {
                        JSONObject item = signals.optJSONObject(i);
                        if (item != null && item.optString("mnemonic", "").startsWith("status_"))
                            signals.remove(i);
                    }
                }
            }
            if (mLototGateway != null) mLototGateway.appendSignals(signals);
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to collect LotoT live signals", ex);
        }
        return signals;
    }

    private void publishLotoTFastTelemetry()
    {
        if (!lototiUiResumed || !mLototReady || mLototWebView == null) return;
        try
        {
            JSONObject readings = new JSONObject();
            readings.put("vehicle_speed", getLotoTValue("vehicle_speed"));
            readings.put("engine_rpm", getLotoTValue("engine_speed"));

            JSONObject payload = new JSONObject();
            long capturedAt = System.currentTimeMillis();
            payload.put("captured_at", capturedAt);
            payload.put("mode", mLototStatus);
            if ("demo".equals(mLototStatus)) payload.put("demo_scenario", ElmProt.getDemoScenario());
            payload.put("readings", readings);

            if (BuildConfig.DEBUG)
            {
                mLototFastPublishCount++;
                if (capturedAt - mLototLastFastCadenceLog >= 10000L)
                {
                    EcuDataItem speedItem = EcuDataItems.byMnemonic.get("vehicle_speed");
                    long sourceAge = speedItem == null || speedItem.updatedAt <= 0L
                            ? -1L : Math.max(0L, capturedAt - speedItem.updatedAt);
                    Log.d("LotoTFast", "publishes=" + mLototFastPublishCount
                            + " speed=" + readings.opt("vehicle_speed")
                            + " source_age_ms=" + sourceAge);
                    mLototFastPublishCount = 0;
                    mLototLastFastCadenceLog = capturedAt;
                }
            }

            String encoded = JSONObject.quote(payload.toString());
            mLototWebView.evaluateJavascript(
                    "window.lototReceiveFastTelemetry && window.lototReceiveFastTelemetry(" + encoded + ");",
                    null);
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to publish fast LotoT telemetry", ex);
        }
    }

    private void publishLotoTTelemetry()
    {
        if (!mLototReady || mLototWebView == null) return;
        try
        {
            JSONObject readings = new JSONObject();
            readings.put("vehicle_speed", getLotoTValue("vehicle_speed"));
            readings.put("engine_rpm", getLotoTValue("engine_speed"));
            readings.put("engine_load", getLotoTValue("engine_load_calculated"));
            readings.put("module_voltage", getLotoTValue("ecu_voltage"));
            readings.put("maf", getLotoTValue("mass_airflow"));

            JSONObject payload = new JSONObject();
            long capturedAt = System.currentTimeMillis();
            payload.put("captured_at", capturedAt);
            payload.put("mode", mLototStatus);
            if ("demo".equals(mLototStatus)) payload.put("demo_scenario", ElmProt.getDemoScenario());
            payload.put("readings", readings);
            payload.put("diagnostics", getLotoTDiagnosticState());
            payload.put("vehicle", getLotoTVehicleIdentity());
            JSONArray signals = getLotoTSignals();
            if (hasLotoTDecodedMode01Data() && ("demo".equals(mLototStatus) || "unsupported_transport".equals(CommService.elm.vehicleIdentity().state())) && !getLotoTVehicleIdentity().has("vin")
                    && !mLototVehicleIdentityRequested
                    && mLototVehicleIdentityAttempts < LOTOT_VEHICLE_IDENTITY_MAX_ATTEMPTS)
            {
                // At least one decoded Mode-01 value proves the live service loop
                // is running, so queued Mode-09 one-shot requests can be consumed.
                requestLotoTVehicleIdentity();
            }
            payload.put("signals", signals);
            payload.put("signal_count", signals.length());
            if (BuildConfig.DEBUG && capturedAt - mLototLastDebugLog >= 10000L)
            {
                Log.d("LotoTBridge", "mode=" + mLototStatus
                        + " signals=" + signals.length()
                        + " readings=" + readings.toString());
                mLototLastDebugLog = capturedAt;
            }

            String encoded = JSONObject.quote(payload.toString());
            mLototWebView.evaluateJavascript(
                    "window.lototReceiveTelemetry && window.lototReceiveTelemetry(" + encoded + ");",
                    null);
        }
        catch (Exception ex)
        {
            log.log(Level.FINER, "Unable to publish LotoT telemetry", ex);
        }
    }

    @Override
    public void setContentView(int layoutResID)
    {
        setContentView(getLayoutInflater().inflate(layoutResID, null));
    }

    @Override
    public void setContentView(View view)
    {
        super.setContentView(view);
        getListView().setOnTouchListener(toolbarAutoHider);
    }

    /**
     * handle pressing of the BACK-KEY
     */
    @SuppressLint("GestureBackNavigation")
    public void onBackPressed()
    {
        if(mLototReady && mLototWebView!=null && mLototWebView.isShown()){
            mLototWebView.evaluateJavascript("(function(){if(!window.lototiMapBack)return false;window.lototiMapBack();return true})()",
                result->{if(!"true".equals(result)&&!isFinishing()&&!isDestroyed())handleDashboardBack();});
            return;
        }
        handleDashboardBack();
    }

    private void handleDashboardBack()
    {
        if (pluginHandler != null && getListAdapter() == pluginHandler)
        {
            setObdService(obdService, null);
        } else
        {
            if (CommService.elm.getService() != ObdProt.OBD_SVC_NONE)
            {
                if (dataViewMode != DATA_VIEW_MODE.LIST)
                {
                    setDataViewMode(DATA_VIEW_MODE.LIST);
                    checkToRestoreLastDataSelection();
                } else
                {
                    setObdService(ObdProt.OBD_SVC_NONE, null);
                }
            } else
            {
                if (lastBackPressTime < System.currentTimeMillis() - EXIT_TIMEOUT)
                {
                    exitToast =
                            Toast.makeText(this, R.string.back_again_to_exit, Toast.LENGTH_SHORT);
                    exitToast.show();
                    lastBackPressTime = System.currentTimeMillis();
                } else
                {
                    if (exitToast != null)
                    {
                        exitToast.cancel();
                    }
                    super.onBackPressed();
                }
            }
        }
    }

    /**
     * Handler for options menu creation event
     * 
     * Creates the main application menu with organized access to key features:
     * - Connection management (connect/disconnect to OBD adapter)
     * - Data operations (save/load measurement data) 
     * - Settings and configuration
     * - OBD diagnostic services (submenu)
     * 
     * Menu structure is compatible with Android 4.1+ and uses standard
     * Android menu components for maximum maintainability.
     */
    @Override
    public boolean onCreateOptionsMenu(Menu menu)
    {
        // Inflate the main menu with connection, data, and settings options
        getMenuInflater().inflate(R.menu.main, menu);
        // Inflate the OBD services submenu for diagnostic functions
        getMenuInflater().inflate(R.menu.obd_services, menu.findItem(R.id.obd_services).getSubMenu());
        MainActivity.menu = menu;
        // update menu item status for current conversion system
        setConversionSystem(EcuDataItem.cnvSystem);
        
        // Ensure menus are properly visible based on current mode
        updateMenuVisibility();
        
        return true;
    }

    /**
     * Handler for Options menu selection
     * 
     * Handles menu item selections with organized functionality:
     * - Connection Management: Connect/disconnect to OBD adapters
     * - Data Export: Save and load measurement data  
     * - Settings: Access application and OBD configuration
     * - Diagnostics: OBD service functions for vehicle diagnostics
     * 
     * Menu structure provides direct access to key features from any screen.
     * Compatible with Android 4.1+ using standard menu handling.
     */
    @Override
    public void onOptionsMenuClosed(Menu menu)
    {
        super.onOptionsMenuClosed(menu);
        if (findViewById(R.id.lotot_webview) != null)
        {
            ActionBar actionBar = getSupportActionBar();
            if (actionBar != null) actionBar.hide();
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item)
    {
        int id = item.getItemId();
        {
            // Display and UI Management
            if(id == R.id.day_night_mode) {
                // toggle night mode setting
                prefs.edit().putBoolean(NIGHT_MODE, !nightMode).apply();
                return true;
            }

            // Connection Management
            if(id == R.id.secure_connect_scan) {
                setMode(MODE.ONLINE);
                return true;
            }

            if(id == R.id.disconnect) {
                disconnectLotoTBluetooth();
                return true;
            }

            // Application Settings and Configuration
            if(id == R.id.reset_preselections) {
                clearPreselections();
                recreate();
                return true;
            }

            if(id == R.id.settings) {
                // Launch settings activity for app configuration
                Intent settingsIntent = new Intent(this, SettingsActivity.class);
                startActivityForResult(settingsIntent, REQUEST_SETTINGS);
                return true;
            }

            if(id == R.id.plugin_manager) {
                setManagerView();
                return true;
            }

            // Data Export and Management
            if(id == R.id.save) {
                // save recorded data (threaded for performance)
                fileHelper.saveDataThreaded();
                return true;
            }

            if(id == R.id.load) {
                setMode(MODE.FILE);
                selectFileToLoad();
                return true;
            }

            // OBD Diagnostic Services
            if(id == R.id.service_none) {
                setObdService(ObdProt.OBD_SVC_NONE, item.getTitle());
                return true;
            }

            if(id == R.id.service_data) {
                setObdService(ObdProt.OBD_SVC_DATA, item.getTitle());
                return true;
            }

            if(id == R.id.service_vid_data) {
                setObdService(ObdProt.OBD_SVC_VEH_INFO, item.getTitle());
                return true;
            }

            if(id == R.id.service_freezeframes) {
                setObdService(ObdProt.OBD_SVC_FREEZEFRAME, item.getTitle());
                return true;
            }

            if(id == R.id.service_testcontrol) {
                setObdService(ObdProt.OBD_SVC_CTRL_MODE, item.getTitle());
                return true;
            }

            if(id == R.id.service_codes) {
                setObdService(ObdProt.OBD_SVC_READ_CODES, item.getTitle());
                return true;
            }

            if(id == R.id.service_clearcodes) {
                clearObdFaultCodes();
                setObdService(ObdProt.OBD_SVC_READ_CODES, item.getTitle());
                return true;
            }
        }

        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onItemCheckedStateChanged(ActionMode mode, int position, long id, boolean checked)
    {
        // Intentionally do nothing
    }

    @Override
    public boolean onCreateActionMode(ActionMode mode, Menu menu)
    {
        MenuInflater inflater = mode.getMenuInflater();
        inflater.inflate(R.menu.context_graph, menu);
        return true;
    }

    @Override
    public boolean onPrepareActionMode(ActionMode mode, Menu menu)
    {
        return false;
    }

    @Override
    public boolean onActionItemClicked(ActionMode mode, MenuItem item)
    {
        int id = item.getItemId();

        if(id == R.id.chart_selected) {
            setDataViewMode(DATA_VIEW_MODE.CHART);
            return true;
        }

        if(id == R.id.hud_selected) {
            setDataViewMode(DATA_VIEW_MODE.HEADUP);
            return true;
        }

        if(id == R.id.dashboard_selected) {
            setDataViewMode(DATA_VIEW_MODE.DASHBOARD);
            return true;
        }

        if(id == R.id.filter_selected) {
            setDataViewMode(DATA_VIEW_MODE.FILTERED);
            return true;
        }

        return false;
    }

    @Override
    public void onDestroyActionMode(ActionMode mode)
    {

    }

    /**
     * Handler for result messages from other activities
     */
    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data)
    {
        super.onActivityResult(requestCode, resultCode, data);
        boolean secureConnection = false;

        switch (requestCode)
        {
            // device is connected
            case REQUEST_CONNECT_DEVICE_SECURE:
                secureConnection = true;
                // no break here ...
            case REQUEST_CONNECT_DEVICE_INSECURE:
                // When BtDeviceListActivity returns with a device to connect
                if (resultCode == Activity.RESULT_OK)
                {
                    // Get the device MAC address
                    String address = Objects.requireNonNull(data.getExtras()).getString(
                            BtDeviceListActivity.EXTRA_DEVICE_ADDRESS);
                    // save reported address as last setting
                    prefs.edit().putString(PRESELECT.LAST_DEV_ADDRESS.toString(), address).apply();
                    switch(CommService.medium)
                    {
                        case BLE:
                            connectBleDevice(address, secureConnection);
                            break;

                        case BLUETOOTH:
                        default:
                            connectBtDevice(address, secureConnection);
                            break;
                    }
                } else
                {
                    setMode(MODE.OFFLINE);
                }
                break;

            // USB device selected
            case REQUEST_CONNECT_DEVICE_USB:
                // DeviceListActivity returns with a device to connect
                if (resultCode == Activity.RESULT_OK)
                {
                    setLotoTStatus("connecting");
                    mCommService = createLotoTTransport(CommService.MEDIUM.USB);
                    if (mCommService != null) mCommService.connect(UsbDeviceListActivity.selectedPort, true);
                } else
                {
                    mLototConnectedAddress = null;
                    mLototConnectedMedium = null;
                    mLototSelectedDeviceName = null;
                    setMode(MODE.OFFLINE);
                    setLotoTStatus("offline");
                }
                break;

            // Bluetooth enabled from the LotoT connection panel
            case REQUEST_LOTOT_ENABLE_BT:
                if (resultCode == Activity.RESULT_OK)
                {
                    executePendingLotoTBluetoothAction();
                }
                else
                {
                    mLototPendingBluetoothAction = null;
                    mLototPendingBluetoothAddress = null;
                    mLototBluetoothError = getString(R.string.lotot_bt_disabled);
                    publishLotoTBluetoothState();
                }
                break;

            // bluetooth enabled
            case REQUEST_ENABLE_BT:
                // When the request to enable Bluetooth returns
                if (resultCode == Activity.RESULT_OK)
                {
                    // Start online mode
                    setMode(MODE.ONLINE);
                } else
                {
                    // Set offline mode
                    setMode(MODE.OFFLINE);
                }
                break;

            // file selected
            case REQUEST_SELECT_FILE:
                if (resultCode == RESULT_OK)
                {
                    // Get the Uri of the selected file
                    Uri uri = data.getData();
                    loadDataFromUri(uri);
                }
                break;

            // settings finished
            case REQUEST_SETTINGS:
            {
                // change handling done by callbacks
            }
            break;

            // graphical data view finished
            case REQUEST_GRAPH_DISPLAY_DONE:
                // let context know that we are in list mode again ...
                dataViewMode = DATA_VIEW_MODE.LIST;
                break;
        }
    }

    void loadDataFromUri(Uri uri) {
        if (!BuildConfig.LOTOTI_DEVELOPMENT_OTA) {
            Toast.makeText(this, "Legacy diagnostic file import is unavailable in this edition.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (uri == null) return;
        log.info("Load content: " + uri);
        // load data ...
        fileHelper.loadDataThreaded(uri, mHandler);
        // don't allow saving it again
        setMenuItemEnable(R.id.save, false);
        setMenuItemEnable(R.id.obd_services, true);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key)
    {
        // keep main display on?
        if (key == null || KEEP_SCREEN_ON.equals(key))
        {
            getWindow().addFlags(prefs.getBoolean(KEEP_SCREEN_ON, false)
                    ? WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                    : 0);
        }

        // FULL SCREEN operation based on preference settings
        if (key == null || PREF_FULLSCREEN.equals(key))
        {
            getWindow().setFlags(prefs.getBoolean(PREF_FULLSCREEN, true)
                            ? WindowManager.LayoutParams.FLAG_FULLSCREEN : 0,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }

        // night mode
        if (key == null || NIGHT_MODE.equals(key))
        {
            setNightMode(prefs.getBoolean(NIGHT_MODE, false));
        }

        // set default comm medium
        if (key == null || SettingsActivity.KEY_COMM_MEDIUM.equals(key))
        {
            CommService.medium =
                    CommService.MEDIUM.values()[
                            getPrefsInt(SettingsActivity.KEY_COMM_MEDIUM, CommService.MEDIUM.BLUETOOTH.ordinal())];
        }

        // enable/disable ELM adaptive timing
        if (key == null || ELM_ADAPTIVE_TIMING.equals(key))
        {
            CommService.elm.mAdaptiveTiming.setMode(
                    ElmProt.AdaptTimingMode.valueOf(
                            prefs.getString(ELM_ADAPTIVE_TIMING,
                                    ElmProt.AdaptTimingMode.OFF.toString())));
        }

        // set protocol flag to initiate immediate reset on NRC reception
        if (key == null || ELM_RESET_ON_NRC.equals(key))
        {
            CommService.elm.setResetOnNrc(prefs.getBoolean(ELM_RESET_ON_NRC, false));
        }

        // set custom ELM init commands
        if (key == null || ELM_CUSTOM_INIT_CMDS.equals(key))
        {
            String value = prefs.getString(ELM_CUSTOM_INIT_CMDS, null);
            if (value != null && value.length() > 0)
            {
                CommService.elm.setCustomInitCommands(value.split("\n"));
            }
        }

        // ELM timeout
        if (key == null || SettingsActivity.ELM_MIN_TIMEOUT.equals(key))
        {
            CommService.elm.mAdaptiveTiming.setElmTimeoutMin(
                    getPrefsInt(SettingsActivity.ELM_MIN_TIMEOUT,
                            CommService.elm.mAdaptiveTiming.getElmTimeoutMin()));
        }

        // ... measurement system
        if (key == null || MEASURE_SYSTEM.equals(key))
        {
            setConversionSystem(getPrefsInt(MEASURE_SYSTEM, EcuDataItem.SYSTEM_METRIC));
        }

        // ... preferred protocol
        if (key == null || SettingsActivity.KEY_PROT_SELECT.equals(key))
        {
            ElmProt.setPreferredProtocol(getPrefsInt(SettingsActivity.KEY_PROT_SELECT, 0));
        }

        // log levels
        if (key == null || LOG_MASTER.equals(key))
        {
            setLogLevels();
        }

        // update from protocol extensions
        if (key == null || key.startsWith("ext_file-"))
        {
            loadPreferredExtensions();
        }

        // set disabled ELM commands
        if (key == null || SettingsActivity.ELM_CMD_DISABLE.equals(key))
        {
            ElmProt.disableCommands(prefs.getStringSet(SettingsActivity.ELM_CMD_DISABLE, null));
        }

        // AutoHide ToolBar
        if (key == null || PREF_AUTOHIDE.equals(key) || PREF_AUTOHIDE_DELAY.equals(key))
        {
            setAutoHider(prefs.getBoolean(PREF_AUTOHIDE, false));
        }

        // Max. data disabling debounce counter
        if (key == null || PREF_DATA_DISABLE_MAX.equals(key))
        {
            EcuDataItem.MAX_ERROR_COUNT = getPrefsInt(PREF_DATA_DISABLE_MAX, 3);
        }

        // Customized PID display color preference
        if (key != null)
        {
            // specific key -> update single
            updatePidColor(key);
            updatePidDisplayRange(key);
            updatePidUpdatePeriod(key);
        }
        else
        {
            // loop through all keys
            for (String currKey : prefs.getAll().keySet())
            {
                // update by key
                updatePidColor(currKey);
                updatePidDisplayRange(currKey);
                updatePidUpdatePeriod(currKey);
            }
        }
    }

    /**
     * Update PID PV display color from preference
     * @param key Preference key
     */
    private void updatePidColor(String key)
    {
        int pos = key.indexOf("/".concat(EcuDataPv.FID_COLOR));
        if(pos >= 0)
        {
            String mnemonic = key.substring(0, pos);
            EcuDataItem itm = EcuDataItems.byMnemonic.get(mnemonic);
            // Default BLACK is to detect key removal
            Integer color = prefs.getInt(key, Color.BLACK);
            if(Color.BLACK != color)
            {
                itm.pv.put(EcuDataPv.FID_COLOR, color);
                log.info(String.format("PID pref %s=#%08x", key, color));
            }
        }
    }

    /**
     * Update PID PV display color from preference
     * @param key Preference key
     */
    private void updatePidDisplayRange(String key)
    {
        final String[] rangeFields = new String[]
        {
            EcuDataPv.FID_MIN,
            EcuDataPv.FID_MAX
        };
        // Loop through <MIN/MAX>> fields
        for (String field : rangeFields)
        {
            // If preference key matches PID/<MIN/MAX>
            int pos = key.indexOf("/".concat(field));
            if (pos >= 0)
            {
                // Default MAX_VALUE is to detect key removal
                Number value = prefs.getFloat(key, Float.MAX_VALUE);
                if (Float.MAX_VALUE != value.floatValue())
                {
                    // Find corresponding data item
                    String mnemonic = key.substring(0, pos);
                    EcuDataItem itm = EcuDataItems.byMnemonic.get(mnemonic);
                    // update display range limit in data item
                    itm.pv.put(field, value);

                    log.info(String.format("PID pref %s=%f", key, value));
                }
            }
        }
    }

    /**
     * Update customized PID display update period from preference
     * @param key Preference key
     */
    private void updatePidUpdatePeriod(String key)
    {
            // If preference key matches PID/<MIN/MAX>
            int pos = key.indexOf("/".concat(EcuDataPv.FID_UPDT_PERIOD));
            if (pos >= 0)
            {
                // Default MAX_VALUE is to detect key removal
                long value = prefs.getLong(key, 0);
                if (0 != value)
                {
                    // Find corresponding data item
                    String mnemonic = key.substring(0, pos);
                    EcuDataItem itm = EcuDataItems.byMnemonic.get(mnemonic);
                    // update display range limit in data item
                    itm.updatePeriod_ms = value;

                    log.info(String.format("PID pref %s=%d", key, value));
                }
            }
    }

    /**
     * Handle long licks on OBD data list items
     */
    @Override
    public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id)
    {
        Intent intent;
        EcuDataPv pv;

        switch (CommService.elm.getService())
        {
            /* if we are in OBD data mode:
             * ->Long click on an item starts the single item dashboard activity
             */
            case ObdProt.OBD_SVC_DATA:
                pv = (EcuDataPv) getListAdapter().getItem(position);
                /* only numeric values may be shown as graph/dashboard */
                if (pv.get(EcuDataPv.FID_VALUE) instanceof Number)
                {
                    DashBoardActivity.setAdapter(getListAdapter());
                    intent = new Intent(this, DashBoardActivity.class);
                    intent.putExtra(DashBoardActivity.POSITIONS, new int[]{position});
                    startActivity(intent);
                }
                break;

            /* If we are in DFC mode of any kind
             * -> Long click leads to a web search for selected DFC
             */
            case ObdProt.OBD_SVC_READ_CODES:
            case ObdProt.OBD_SVC_PERMACODES:
            case ObdProt.OBD_SVC_PENDINGCODES:
                try
                {
                    intent = new Intent(Intent.ACTION_WEB_SEARCH);
                    EcuCodeItem dfc = (EcuCodeItem) getListAdapter().getItem(position);
                    intent.putExtra(SearchManager.QUERY,
                            "OBD " + String.valueOf(dfc.get(EcuCodeItem.FID_CODE)));
                    startActivity(intent);
                } catch (Exception e)
                {
                    log.log(Level.SEVERE, "WebSearch DFC", e);
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                }
                break;

            case ObdProt.OBD_SVC_VEH_INFO:
                // copy VID content to clipboard ...
                pv = (EcuDataPv) getListAdapter().getItem(position);
                ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText(String.valueOf(pv.get(EcuDataPv.FID_DESCRIPT)),
                        String.valueOf(pv.get(EcuDataPv.FID_VALUE)));
                clipboard.setPrimaryClip(clip);
                // Show Toast message
                Toast.makeText(this, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show();
                break;

            case ObdProt.OBD_SVC_CTRL_MODE:
                pv = (EcuDataPv) getListAdapter().getItem(position);
                // Confirm & perform OBD test control ...
                confirmObdTestControl(pv.get(EcuDataPv.FID_DESCRIPT).toString(),
                        ObdProt.OBD_SVC_CTRL_MODE,
                        pv.getAsInt(EcuDataPv.FID_PID));
                break;
        }
        return true;
    }

    /**
     * Handler for PV change events This handler just forwards the PV change
     * events to the android handler, since all adapter / GUI actions have to be
     * performed from the main handler
     *
     * @param event PvChangeEvent which is reported
     */
    @Override
    public synchronized void pvChanged(PvChangeEvent event)
    {
        // forward PV change to the UI Activity
        Message msg = mHandler.obtainMessage(MainActivity.MESSAGE_DATA_ITEMS_CHANGED);
        if (!event.isChildEvent())
        {
            msg.obj = event;
            mHandler.sendMessage(msg);
        }
    }

    /**
     * Check if restore of specified preselection is wanted from settings
     *
     * @param preselect specified preselect
     * @return flag if preselection shall be restored
     */
    private boolean istRestoreWanted(PRESELECT preselect)
    {
        return prefs.getStringSet(PREF_USE_LAST, emptyStringSet).contains(preselect.toString());
    }

    /**
     * Check if last data selection shall be restored
     * <p>
     * If previously selected items shall be re-selected, then re-select them
     */
    private void checkToRestoreLastDataSelection()
    {
        // if last data items shall be restored
        if (istRestoreWanted(PRESELECT.LAST_ITEMS))
        {
            // get preference for last seleted items
            int[] lastSelectedItems =
                    toIntArray(prefs.getString(PRESELECT.LAST_ITEMS.toString(), ""));
            // select last selected items
            if (lastSelectedItems.length > 0)
            {
                if (!selectDataItems(lastSelectedItems))
                {
                    // if items could not be applied
                    // remove invalid preselection
                    prefs.edit().remove(PRESELECT.LAST_ITEMS.toString()).apply();
                    log.warning(String.format("Invalid preselection: %s",
                            Arrays.toString(lastSelectedItems)));
                }
            }
        }
    }

    /**
     * Check if last view mode shall be restored
     * <p>
     * If last view mode shall be restored by user settings,
     * then restore the last selected view mode
     */
    private void checkToRestoreLastViewMode()
    {
        // if last view mode shall be restored
        if (istRestoreWanted(PRESELECT.LAST_VIEW_MODE))
        {
            // set last data view mode
            DATA_VIEW_MODE lastMode =
                    DATA_VIEW_MODE.valueOf(prefs.getString(PRESELECT.LAST_VIEW_MODE.toString(),
                            DATA_VIEW_MODE.LIST.toString()));
            setDataViewMode(lastMode);
        }
    }

    /**
     * convert result of Arrays.toString(int[]) back into int[]
     *
     * @param input String of array
     * @return int[] of String value
     */
    private int[] toIntArray(String input)
    {
        int[] result = {};
        int numValidEntries = 0;
        try
        {
            String beforeSplit = input.replaceAll("\\[|]|\\s", "");
            String[] split = beforeSplit.split(",");
            int[] ints = new int[split.length];
            for (String s : split)
            {
                if (s.length() > 0)
                {
                    ints[numValidEntries++] = Integer.parseInt(s);
                }
            }
            result = Arrays.copyOf(ints, numValidEntries);
        } catch (Exception ex)
        {
            log.severe(ex.toString());
        }

        return result;
    }

    /**
     * Return a human-readable protocol description for well-known ECU addresses,
     * or an empty string if the address is not recognised.
     */
    private static String describeEcuAddress(int addr)
    {
        switch (addr)
        {
            case 0x7E8:      return "ECM (11-bit CAN)";
            case 0x7E9:      return "TCM (11-bit CAN)";
            case 0x7EA:      return "SCM (11-bit CAN)";
            case 0x18DAF110: return "ECM (29-bit CAN)";
            case 0x18DAF121: return "TCM (29-bit CAN)";
            case 0x10:       return "ECM (KW2000/ISO9141)";
            case 0x12:       return "TCM (KW2000/ISO9141)";
            default:         return "";
        }
    }

    private Set<Integer> lototiDetectedEcus = java.util.Collections.emptySet();
    private ElmProt lototiDetectedElm;

    /** Automatic selection for normal connection and reconnect. Never prompt here. */
    private void selectEcu(final Set<Integer> addresses)
    {
        ElmProt elm = CommService.elm;
        if (elm == null || addresses == null) return;
        lototiDetectedElm = elm;
        lototiDetectedEcus = new java.util.TreeSet<>(addresses);
        int address = EcuSelectionPolicy.automatic(lototiDetectedEcus);
        if (lototiDetectedEcus.size() > 1) {
            log.info(String.format(java.util.Locale.ROOT,"LOTOTI_AUTO_ECU 0x%X",address));
            elm.setEcuAddress(address);
        }
    }

    @Override
    public void openLotoTEcuSelection()
    {
        final ElmProt elm=CommService.elm;
        if(elm==null||elm!=lototiDetectedElm||elm.getStatus()!=ElmProt.STAT.CONNECTED||lototiDetectedEcus.size()<2
                ||!"live".equals(mLototStatus)||!canPoll()||prototypeActive||prototypeScanActive||betaExecuting||pollSampling)return;
        synchronized(mLototDiagnosticLock){if("scanning".equals(mLototFaultScanStatus))return;}
        final long generation=elm.pollGeneration();
        final Set<Integer> discovered=lototiDetectedEcus;
        final Integer[] addresses=discovered.toArray(new Integer[0]);
        final CharSequence[] entries=new CharSequence[addresses.length];
        for(int i=0;i<addresses.length;i++){
            String desc=describeEcuAddress(addresses[i]);
            entries[i]=String.format(java.util.Locale.ROOT,"0x%X",addresses[i])+(desc.isEmpty()?"":" — "+desc);
        }
        new androidx.appcompat.app.AlertDialog.Builder(this).setTitle(R.string.select_ecu_addr).setItems(entries,(dialog,which)->{
            if(elm!=CommService.elm||elm!=lototiDetectedElm||discovered!=lototiDetectedEcus||elm.getStatus()!=ElmProt.STAT.CONNECTED||generation!=elm.pollGeneration()
                    ||!"live".equals(mLototStatus)||!canPoll()||prototypeActive||prototypeScanActive||betaExecuting||pollSampling)return;
            synchronized(mLototDiagnosticLock){if("scanning".equals(mLototFaultScanStatus))return;}
            elm.setEcuAddress(addresses[which]);
        }).setNegativeButton(android.R.string.cancel,null).show();
    }

    /**
     * OnClick handler - Browse URL from content description
     *
     * @param view view source of click event
     */
    public void browseClickedUrl(View view)
    {
        String url = view.getContentDescription().toString();
        startActivity(new Intent(Intent.ACTION_VIEW).setData(Uri.parse(url)));
    }

    /**
     * Unhide action bar
     */
    private boolean isLotoTDashboardVisible()
    {
        return mLototView != null && mLototView.getParent() != null;
    }

    private void unHideActionBar()
    {
        if (isLotoTDashboardVisible())
        {
            ActionBar actionBar = getSupportActionBar();
            if (actionBar != null) actionBar.hide();
            return;
        }
        if (toolbarAutoHider != null)
        {
            toolbarAutoHider.showComponent();
        }
    }

    protected void setNightMode(boolean nightMode)
    {
        MainActivity.nightMode = nightMode;
        boolean lototLight = prefs != null
                && "light".equals(prefs.getString(PREF_LOTOT_THEME, "dark"));
        setTheme(lototLight ? R.style.AppTheme_Light
                : nightMode ? R.style.AppTheme_Dark : R.style.AppTheme);
        getWindow().getDecorView().setBackgroundColor(
                lototLight ? Color.parseColor("#F4F6F0") : Color.parseColor("#07090B"));
    }

    private void setNumCodes(int newNumCodes)
    {
        // set list background based on MIL status
        View list = findViewById(R.id.obd_list);
        if (list != null)
        {
            list.setBackgroundResource((newNumCodes & 0x80) != 0
                    ? R.drawable.mil_on
                    : R.drawable.mil_off);
        }
        // enable / disable freeze frames based on number of codes
        setMenuItemEnable(R.id.service_freezeframes, (newNumCodes != 0));
    }

    /**
     * Set enabled state for a specified menu item
     * This includes visual feedback by shading disabled items to clearly
     * indicate their state to users.
     * 
     * Used to dynamically enable/disable menu options based on:
     * - Connection status (enable diagnostic functions when connected)
     * - Data availability (enable freeze frames when fault codes exist)
     * - Application state (enable disconnect when connected)
     *
     * @param id      ID of menu item to modify
     * @param enabled flag if item should be enabled/disabled
     */
    private void setMenuItemEnable(int id, boolean enabled)
    {
        if (menu != null)
        {
            MenuItem item = menu.findItem(id);
            if (item != null)
            {
                item.setEnabled(enabled);

                // if menu item has icon, adjust its visual appearance
                Drawable icon = item.getIcon();
                if (icon != null)
                {
                    // set icon transparency to provide visual feedback
                    icon.setAlpha(enabled ? 255 : 127);
                }
            }
        }
    }

    /**
     * Set visibility state for a specified menu item
     * Used to show/hide menu items based on application context.
     * 
     * Examples:
     * - Show "Connect" when disconnected, hide when connected
     * - Show "Disconnect" when connected, hide when disconnected  
     * - Show diagnostic options only when adapter is connected
     *
     * @param id      ID of menu item to modify
     * @param visible flag if item should be visible/hidden
     */
    private void setMenuItemVisible(int id, boolean visible)
    {
        if (menu != null)
        {
            MenuItem item = menu.findItem(id);
            if (item != null)
            {
                item.setVisible(visible);
            }
        }
    }

    /**
     * Update menu visibility based on current mode
     */
    private void updateMenuVisibility()
    {
        if (menu == null) return;

        // MQTT, GPS and phone sensors are native LotoT services now. Do not
        // expose AndrOBD's legacy external-plugin manager in the user flow.
        setMenuItemVisible(R.id.plugin_manager, false);
        
        switch (mode)
        {
            case OFFLINE:
                // In offline mode, show connect button, hide disconnect
                setMenuItemVisible(R.id.secure_connect_scan, true);
                setMenuItemVisible(R.id.disconnect, false);
                setMenuItemEnable(R.id.obd_services, false);
                // Ensure other important menu items are visible
                setMenuItemVisible(R.id.settings, true);
                setMenuItemVisible(R.id.day_night_mode, true);
                break;

            case DEMO:
            case ONLINE:
                // In online mode, hide connect button, show disconnect
                setMenuItemVisible(R.id.secure_connect_scan, false);
                setMenuItemVisible(R.id.disconnect, true);
                setMenuItemEnable(R.id.obd_services, true);
                break;
                
            default:
                // Default visibility for other modes
                break;
        }
    }

    /**
     * start/stop the autmatic toolbar hider
     */
    private void setAutoHider(boolean active)
    {
        // disable existing hider
        if (toolbarAutoHider != null)
        {
            // cancel auto hider
            toolbarAutoHider.cancel();
            // forget about it
            toolbarAutoHider = null;
        }

        // if new hider shall be activated
        if (active)
        {
            int timeout = getPrefsInt(MainActivity.PREF_AUTOHIDE_DELAY, 15);
            toolbarAutoHider = new AutoHider(this,
                    mHandler,
                    timeout * 1000);
            // start with update resolution of 1 second
            toolbarAutoHider.start(1000);
        }
    }

    /**
     * Get preference int value
     *
     * @param key          preference key name
     * @param defaultValue numeric default value
     * @return preference int value
     */
    @SuppressLint("DefaultLocale")
    private int getPrefsInt(String key, int defaultValue)
    {
        int result = defaultValue;

        try
        {
            result = Integer.valueOf(prefs.getString(key, String.valueOf(defaultValue)));
        } catch (Exception ex)
        {
            // log error message
            log.severe(String.format("Preference '%s'(%d): %s", key, result, ex.toString()));
        }

        return result;
    }

    /**
     * set listeners for data structure changes
     */
    private void setDataListeners()
    {
        // add pv change listeners to trigger model updates
        ObdProt.PidPvs.addPvChangeListener(this,
                PvChangeEvent.PV_ADDED
                        | PvChangeEvent.PV_CLEARED
        );
        ObdProt.VidPvs.addPvChangeListener(this,
                PvChangeEvent.PV_ADDED
                        | PvChangeEvent.PV_CLEARED
        );
        ObdProt.tCodes.addPvChangeListener(this,
                PvChangeEvent.PV_ADDED
                        | PvChangeEvent.PV_CLEARED
        );
        mPluginPvs.addPvChangeListener(this,
                PvChangeEvent.PV_ADDED
                        | PvChangeEvent.PV_CLEARED
        );
    }

    /**
     * set listeners for data structure changes
     */
    private void removeDataListeners()
    {
        // remove pv change listeners
        ObdProt.PidPvs.removePvChangeListener(this);
        ObdProt.VidPvs.removePvChangeListener(this);
        ObdProt.tCodes.removePvChangeListener(this);
        mPluginPvs.removePvChangeListener(this);
    }

    /**
     * get current operating mode
     */
    private MODE getMode()
    {
        return mode;
    }

    /**
     * set new operating mode
     *
     * @param mode new mode
     */
    private void setMode(MODE mode)
    {
        // if this is a mode change, or file reload ...
        if (mode != this.mode || mode == MODE.FILE)
        {
            if (mode != MODE.DEMO)
            {
                stopDemoService();
            }

            // Disable data updates in FILE mode
            ObdItemAdapter.allowDataUpdates = (mode != MODE.FILE);

            switch (mode)
            {
                case OFFLINE:
                    // Mode handled by updateMenuVisibility()
                    break;

                case ONLINE:
                    switch (CommService.medium)
                    {
                        case DEMO:
                            startDemoService();
                            break;

                        case BLUETOOTH:
                            if (mBluetoothAdapter == null || !mBluetoothAdapter.isEnabled())
                            {
                                Toast.makeText(this, getString(R.string.none_found), Toast.LENGTH_SHORT).show();
                                mode = MODE.OFFLINE;
                            } else
                            {
                                // if pre-settings shall be used ...
                                String address = prefs.getString(PRESELECT.LAST_DEV_ADDRESS.toString(), null);
                                if (istRestoreWanted(PRESELECT.LAST_DEV_ADDRESS)
                                        && address != null)
                                {
                                    // ... connect with previously connected device
                                    connectBtDevice(address, prefs.getBoolean("bt_secure_connection", false));
                                } else
                                {
                                    // ... otherwise launch the BtDeviceListActivity to see devices and do scan
                                    Intent serverIntent = new Intent(this, BtDeviceListActivity.class);
                                    startActivityForResult(serverIntent,
                                            prefs.getBoolean("bt_secure_connection", false)
                                                    ? REQUEST_CONNECT_DEVICE_SECURE
                                                    : REQUEST_CONNECT_DEVICE_INSECURE);
                                }
                            }
                            break;

                        case BLE:
                            if (mBluetoothAdapter == null || !mBluetoothAdapter.isEnabled())
                            {
                                Toast.makeText(this, getString(R.string.none_found), Toast.LENGTH_SHORT).show();
                                mode = MODE.OFFLINE;
                            } else
                            {
                                // if pre-settings shall be used ...
                                String address = prefs.getString(PRESELECT.LAST_DEV_ADDRESS.toString(), null);
                                if (istRestoreWanted(PRESELECT.LAST_DEV_ADDRESS)
                                        && address != null)
                                {
                                    // ... connect with previously connected device
                                    connectBleDevice(address, prefs.getBoolean("bt_secure_connection", false));
                                } else
                                {
                                    // ... otherwise launch the BtDeviceListActivity to see devices and do scan
                                    Intent serverIntent = new Intent(this, BleDeviceListActivity.class);
                                    startActivityForResult(serverIntent,
                                            prefs.getBoolean("bt_secure_connection", false)
                                                    ? REQUEST_CONNECT_DEVICE_SECURE
                                                    : REQUEST_CONNECT_DEVICE_INSECURE);
                                }
                            }
                            break;

                        case USB:
                            Intent enableIntent = new Intent(this, UsbDeviceListActivity.class);
                            startActivityForResult(enableIntent, REQUEST_CONNECT_DEVICE_USB);
                            break;

                        case NETWORK:
                            connectNetworkDevice(prefs.getString(DEVICE_ADDRESS, null),
                                    getPrefsInt(DEVICE_PORT, 23));
                            break;
                    }
                    break;

                case DEMO:
                    startDemoService();
                    break;

                case FILE:
                    setStatus(R.string.saved_data);
                    break;

            }
            // remember previous mode
            // set new mode
            this.mode = mode;
            setStatus(mode.toString());

            // Update menu visibility after mode change
            updateMenuVisibility();
        }
    }

    /**
     * set mesaurement conversion system to metric/imperial
     *
     * @param cnvId ID for metric/imperial conversion
     */
    private void setConversionSystem(int cnvId)
    {
        log.info("Conversion: " + getResources().getStringArray(R.array.measure_options)[cnvId]);
        if (EcuDataItem.cnvSystem != cnvId)
        {
            // set coversion system
            EcuDataItem.cnvSystem = cnvId;
        }
    }

    /**
     * Set up loggers
     */
    private void setupLoggers()
    {
        // Apply level first; if logging is OFF, skip creating the log directory and file.
        setLogLevels();
        if (Level.OFF.equals(rootLogger.getLevel())) return;

        // set file handler for log file output
        String logFileName = FileHelper.getPath(this).concat(File.separator).concat("log");
        try
        {
            // ensure log directory is available
            //noinspection ResultOfMethodCallIgnored
            new File(logFileName).mkdirs();
            // Create new log file handler (max. 250 MB, 5 files rotated, non appending)
            logFileHandler = new FileHandler(logFileName.concat("/AndrOBD.log.%g.txt"),
                    250 * 1024 * 1024,
                    5,
                    false);
            // Set log message formatter
            logFileHandler.setFormatter(new SimpleFormatter()
            {
                final String format = "%1$tF\t%1$tT.%1$tL\t%4$s\t%3$s\t%5$s%n";

                @SuppressLint("DefaultLocale")
                @Override
                public synchronized String format(LogRecord lr)
                {
                    return String.format(format,
                            new Date(lr.getMillis()),
                            lr.getSourceClassName(),
                            lr.getLoggerName(),
                            lr.getLevel().getName(),
                            lr.getMessage()
                    );
                }
            });
            // add file logging ...
            rootLogger.addHandler(logFileHandler);
        } catch (IOException e)
        {
            // try to log error (at least with system logging)
            log.log(Level.SEVERE, logFileName, e);
        }
    }

    /**
     * Set logging levels from shared preferences
     */
    private void setLogLevels()
    {
        // get level from preferences
        Level level;
        try
        {
            level = Level.parse(prefs.getString(LOG_MASTER, "INFO"));
        } catch (Exception e)
        {
            level = Level.INFO;
        }

        // set logger main level
        MainActivity.rootLogger.setLevel(level);
    }

    /**
     * Load optional extension files which may have
     * been defined in preferences.
     * I/O is performed on a background thread to avoid blocking the main thread.
     */
    private void loadPreferredExtensions()
    {
        final String convFilePath = prefs.getString(SettingsActivity.extKeys[0], null);
        final String pidFilePath  = prefs.getString(SettingsActivity.extKeys[1], null);

        executor.execute(new Runnable()
        {
            @Override
            public void run()
            {
                final StringBuilder errors = new StringBuilder();

                // custom conversions
                if (convFilePath != null)
                {
                    try (InputStream inStr = getContentResolver().openInputStream(Uri.parse(convFilePath)))
                    {
                        if (inStr != null)
                        {
                            log.info("Load ext. conversions: " + convFilePath);
                            EcuDataItems.cnv.loadFromStream(inStr);
                        }
                    } catch (Exception e)
                    {
                        log.log(Level.SEVERE, "Load ext. conversions: ", e);
                        e.printStackTrace();
                        errors.append(e.getLocalizedMessage()).append("\n");
                    }
                }

                // custom PIDs
                if (pidFilePath != null)
                {
                    try (InputStream inStr = getContentResolver().openInputStream(Uri.parse(pidFilePath)))
                    {
                        if (inStr != null)
                        {
                            log.info("Load ext. PIDs: " + pidFilePath);
                            ObdProt.dataItems.loadFromStream(inStr);
                        }
                    } catch (Exception e)
                    {
                        log.log(Level.SEVERE, "Load ext. PIDs: ", e);
                        e.printStackTrace();
                        errors.append(e.getLocalizedMessage()).append("\n");
                    }
                }

                // show any errors on the main thread
                if (errors.length() != 0)
                {
                    mHandler.post(new Runnable()
                    {
                        @Override
                        public void run()
                        {
                            if (!isFinishing() && !isDestroyed())
                            {
                                dlgBuilder
                                        .setIcon(android.R.drawable.ic_dialog_alert)
                                        .setTitle(R.string.extension_loading)
                                        .setMessage(getString(R.string.check_cust_settings) + errors)
                                        .show();
                            }
                        }
                    });
                }
            }
        });
    }

    /**
     * Stop demo mode Thread
     */
    private void stopDemoService()
    {
        if (getMode() == MODE.DEMO)
        {
            ElmProt.runDemo = false;
            Toast.makeText(this, getString(R.string.demo_stopped), Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Start demo mode Thread
     */
    private void startDemoService()
    {
        if (getMode() != MODE.DEMO)
        {
            mode = MODE.DEMO;
            setStatus(getString(R.string.demo));
            Toast.makeText(this, getString(R.string.demo_started), Toast.LENGTH_SHORT).show();

            boolean allowConnect = mBluetoothAdapter != null && mBluetoothAdapter.isEnabled();
            setMenuItemVisible(R.id.secure_connect_scan, allowConnect);
            setMenuItemVisible(R.id.disconnect, !allowConnect);

            setMenuItemEnable(R.id.obd_services, true);

            // Seed Mode 01 before the Demo thread starts. Starting the thread first
            // allowed a race where setObdService() cleared the freshly decoded PID
            // registry after the simulator had already populated it.
            CommService.elm.setService(ObdProt.OBD_SVC_DATA, true);

            /* The Thread object for processing the demo mode loop */
            Thread demoThread = new Thread(CommService.elm);
            demoThread.start();
        }
    }

    /**
     * set status message in status bar
     *
     * @param resId Resource ID of the text to be displayed
     */
    private void setStatus(int resId)
    {
        setStatus(getString(resId));
    }

    /**
     * set status message in status bar
     *
     * @param subTitle status text to be set
     */
    private void setStatus(CharSequence subTitle)
    {
        final ActionBar actionBar = getSupportActionBar();
        if (actionBar != null)
        {
            actionBar.setSubtitle(subTitle);
            // show action bar to make state change visible
            unHideActionBar();
        }
    }

    /**
     * Select file to be loaded.
     * Shows a custom dialog listing .obd files from the app's external files directory,
     * which the SAF file picker cannot browse on Android 11+ due to scoped storage restrictions.
     */
    private void selectFileToLoad()
    {
        if (!BuildConfig.LOTOTI_DEVELOPMENT_OTA) {
            Toast.makeText(this, "Legacy diagnostic file import is unavailable in this edition.", Toast.LENGTH_SHORT).show();
            return;
        }
        File filesDir = getExternalFilesDir(null);
        File[] obdFiles = (filesDir != null)
            ? filesDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".obd"))
            : null;

        if (obdFiles == null || obdFiles.length == 0)
        {
            Toast.makeText(this, R.string.no_obd_files_found, Toast.LENGTH_SHORT).show();
            return;
        }

        Arrays.sort(obdFiles, new Comparator<File>()
        {
            @Override
            public int compare(File a, File b)
            {
                return a.getName().compareTo(b.getName());
            }
        });
        final String[] fileNames = new String[obdFiles.length];
        for (int i = 0; i < obdFiles.length; i++)
        {
            fileNames[i] = obdFiles[i].getName();
        }
        final File[] finalFiles = obdFiles;

        new AlertDialog.Builder(this)
            .setTitle(R.string.load)
            .setItems(fileNames, (dialog, which) ->
            {
                Uri uri = FileProvider.getUriForFile(this,
                    getPackageName() + ".provider",
                    finalFiles[which]);
                loadDataFromUri(uri);
            })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
    }

    /**
     * clear all preselections
     */
    private void clearPreselections()
    {
        for (PRESELECT selection : PRESELECT.values())
        {
            prefs.edit().remove(selection.toString()).apply();
        }
    }

    /**
     * Initiate a connect to the selected bluetooth device
     *
     * @param address bluetooth device address
     * @param secure  flag to indicate if the connection shall be secure, or not
     */
    private void connectBtDevice(String address, boolean secure)
    {
        // Get the BluetoothDevice object
        BluetoothDevice device = mBluetoothAdapter.getRemoteDevice(address);
        // Attempt to connect to the device
        mCommService = createLotoTTransport(CommService.MEDIUM.BLUETOOTH);
        if (mCommService != null) mCommService.connect(device, secure);
    }

    /**
     * Initiate a connect to the selected BLE device
     *
     * @param address bluetooth device address
     * @param secure  flag to indicate if the connection shall be secure, or not
     */
    @SuppressLint("NewApi")
    private void connectBleDevice(String address, boolean secure)
    {
        // Get the BluetoothDevice object
        BluetoothDevice device = Build.VERSION.SDK_INT >= 33
                ? mBluetoothAdapter.getRemoteLeDevice(address, ADDRESS_TYPE_PUBLIC)
                : mBluetoothAdapter.getRemoteDevice(address);
        // Attempt to connect to the device
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
            mCommService = createLotoTTransport(CommService.MEDIUM.BLE);
            if (mCommService != null) mCommService.connect(device, secure);
        }
    }

    /**
     * Initiate a connect to the selected network device
     *
     * @param address IP device address
     * @param port    IP port to connect to
     */
    private void connectNetworkDevice(String address, int port)
    {
        // Attempt to connect to the device
        mCommService = createLotoTTransport(CommService.MEDIUM.NETWORK);
        if (mCommService != null) ((NetworkCommService) mCommService).connect(address, port);
    }

    /**
     * Activate desired OBD service
     *
     * @param newObdService OBD service ID to be activated
     */
    private void setObdService(int newObdService, CharSequence menuTitle)
    {
        // remember this as current OBD service
        obdService = newObdService;
        ignoreNrcs = false;

        // Keep the LotoT dashboard for the home and live-data services.
        if (newObdService == ObdProt.OBD_SVC_NONE || newObdService == ObdProt.OBD_SVC_DATA)
        {
            showLotoTDashboard();
        }
        else
        {
            setContentView(mListView);
            ActionBar actionBar = getSupportActionBar();
            if (actionBar != null) actionBar.show();
        }
        getListView().setOnItemLongClickListener(this);
        getListView().setMultiChoiceModeListener(this);
        getListView().setChoiceMode(ListView.CHOICE_MODE_SINGLE);

        // set title
        ActionBar ab = getSupportActionBar();
        if (ab != null)
        {
            // title specified ... show it
            if (menuTitle != null)
            {
                ab.setTitle(menuTitle);
            } else
            {
                // no title specified, set to app name if no service set
                if (newObdService == ElmProt.OBD_SVC_NONE)
                {
                    ab.setTitle(getString(R.string.app_name));
                }
            }
        }
        // set protocol service
        CommService.elm.setService(newObdService, (getMode() != MODE.FILE && getMode() != MODE.OFFLINE));
        // show / hide freeze frame selector */
        Spinner ff_selector = findViewById(R.id.ff_selector);
        ff_selector.setOnItemSelectedListener(ff_selected);
        ff_selector.setAdapter(mDfcAdapter);
        ff_selector.setVisibility(
                newObdService == ObdProt.OBD_SVC_FREEZEFRAME ? View.VISIBLE : View.GONE);
        // set corresponding list adapter
        switch (newObdService)
        {
            case ObdProt.OBD_SVC_DATA:
                getListView().setChoiceMode(ListView.CHOICE_MODE_MULTIPLE_MODAL);
                // no break here
            case ObdProt.OBD_SVC_FREEZEFRAME:
                currDataAdapter = mPidAdapter;
                break;

            case ObdProt.OBD_SVC_PENDINGCODES:
            case ObdProt.OBD_SVC_PERMACODES:
            case ObdProt.OBD_SVC_READ_CODES:
                // NOT all DFC modes are supported by all vehicles, disable NRC handling for this request
                ignoreNrcs = true;
                currDataAdapter = mDfcAdapter;
                Toast.makeText(this, getString(R.string.long_press_dfc_hint), Toast.LENGTH_LONG).show();
                break;

            case ObdProt.OBD_SVC_CTRL_MODE:
                currDataAdapter = mTidAdapter;
                break;

            case ObdProt.OBD_SVC_NONE:
                showLotoTDashboard();
                // intentionally no break to initialize adapter
            case ObdProt.OBD_SVC_VEH_INFO:
                currDataAdapter = mVidAdapter;
                break;
        }

        // un-filter display
        setFiltered(false);

        setListAdapter(currDataAdapter);

        // remember this as last selected service
        if (newObdService > ObdProt.OBD_SVC_NONE)
        {
            prefs.edit().putInt(PRESELECT.LAST_SERVICE.toString(), newObdService).apply();
        }
    }

    /**
     * Filter display items to just the selected ones
     */
    private void setFiltered(boolean filtered)
    {
        if (filtered)
        {
            TreeSet<Integer> selPids = new TreeSet<>();
            int[] selectedPositions = getSelectedPositions();
            for (int pos : selectedPositions)
            {
                EcuDataPv pv = (EcuDataPv) currDataAdapter.getItem(pos);
                selPids.add(pv != null ? pv.getAsInt(EcuDataPv.FID_PID) : 0);
            }
            currDataAdapter.filterPositions(selectedPositions);

            if (currDataAdapter == mPidAdapter)
                setFixedPids(selPids);
        } else
        {
            if (currDataAdapter == mPidAdapter)
                ObdProt.resetFixedPid();

            /* Return to original PV list */
            if (currDataAdapter == mPidAdapter)
            {
                currDataAdapter.setPvList(ObdProt.PidPvs);
                // append plugin measurements to data list
                currDataAdapter.addAll(mPluginPvs.values());
            } else if (currDataAdapter == mVidAdapter)
                currDataAdapter.setPvList(ObdProt.VidPvs);
            else if (currDataAdapter == mDfcAdapter)
                currDataAdapter.setPvList(ObdProt.tCodes);
            else if (currDataAdapter == mPluginDataAdapter)
                currDataAdapter.setPvList(mPluginPvs);

        }
    }

    /**
     * get the Position in model of the selected items
     *
     * @return Array of selected item positions
     */
    private int[] getSelectedPositions()
    {
        int[] selectedPositions;
        // SparseBoolArray - what a garbage data type to return ...
        final SparseBooleanArray checkedItems = getListView().getCheckedItemPositions();
        // get number of items
        int checkedItemsCount = getListView().getCheckedItemCount();
        // dimension array
        selectedPositions = new int[checkedItemsCount];
        if (checkedItemsCount > 0)
        {
            int j = 0;
            // loop through findings
            for (int i = 0; i < checkedItems.size(); i++)
            {
                // Item position in adapter
                if (checkedItems.valueAt(i))
                {
                    selectedPositions[j++] = checkedItems.keyAt(i);
                }
            }
            // trim to really detected value (workaround for invalid length reported)
            selectedPositions = Arrays.copyOf(selectedPositions, j);
        }
        String strPreselect = Arrays.toString(selectedPositions);
        log.fine("Preselection: '" + strPreselect + "'");
        // save this as last seleted positions
        prefs.edit().putString(PRESELECT.LAST_ITEMS.toString(), strPreselect)
                .apply();
        return selectedPositions;
    }

    /**
     * Set selection status on specified list item positions
     *
     * @param positions list of positions to be set
     * @return flag if selections could be applied
     */
    private boolean selectDataItems(int[] positions)
    {
        int count;
        int max;
        boolean positionsValid;

        Arrays.sort(positions);
        max = positions.length > 0 ? positions[positions.length - 1] : 0;
        count = getListAdapter().getCount();
        positionsValid = (max < count);
        // if all positions are valid for current list ...
        if (positionsValid)
        {
            // set list items as selected
            for (int i : positions)
            {
                getListView().setItemChecked(i, true);
            }
        }

        // return validity of positions
        return positionsValid;
    }

    private String getLotoTConnectionLostMessage()
    {
        boolean bluetooth = LotoTBluetoothManager.MEDIUM_CLASSIC.equals(mLototConnectedMedium)
                || LotoTBluetoothManager.MEDIUM_BLE.equals(mLototConnectedMedium);
        return getString(bluetooth ? R.string.lotot_bt_lost : R.string.lotot_connection_lost);
    }

    private void rememberLotoTDevice()
    {
        String address = mLototConnectedAddress;
        if (address == null || address.trim().isEmpty()) return;
        mLototLastDeviceAddress = address;
        mLototLastDeviceMedium = mLototConnectedMedium == null
                ? mLototBluetoothMedium : mLototConnectedMedium;
        String name = mConnectedDeviceName;
        if (name == null || name.trim().isEmpty()) name = mLototSelectedDeviceName;
        mLototLastDeviceName = name == null || name.trim().isEmpty()
                ? getString(R.string.lotot_obd_adapter) : name;
    }

    private void checkLotoTConnectionWatchdog(long nowMs)
    {
        if (mLototWatchdogTriggered || mLototManualDisconnect
                || !"live".equals(mLototStatus) || mCommService == null
                || mCommService.getState() != CommService.STATE.CONNECTED) return;

        if (LotoTConnectionWatchdog.isTimedOut(
                nowMs,
                mCommService.getConnectedAtMs(),
                mCommService.getLastReceiveActivityMs(),
                CONNECTION_INITIAL_GRACE_MS,
                CONNECTION_SILENCE_TIMEOUT_MS))
        {
            mLototWatchdogTriggered = true;
            mLototLossLatched = true;
            Log.w("LotoTConnection", "Bluetooth heartbeat timed out");
            mCommService.connectionLost();
        }
    }

    /**
     * Handle bluetooth connection established ...
     */
    @SuppressLint("StringFormatInvalid")
    private CommService createLotoTTransport(CommService.MEDIUM medium)
    {
        if (mLototGateway == null)
        {
            mLototBluetoothError = getString(R.string.unabletoconnect);
            setLotoTStatus("offline");
            return null;
        }
        CommService created = mLototGateway.createTransport(medium, mLototConnectedAddress,
                mLototConnectedMedium, mLototSelectedDeviceName, mHandler);
        if (created == null)
        {
            mLototBluetoothError = getString(R.string.unabletoconnect);
            mode = MODE.OFFLINE;
            setLotoTStatus("offline");
            publishLotoTBluetoothState();
        }
        return created;
    }

    private void onConnect()
    {
        stopDemoService();
        if (mLototGateway == null) resetLotoTSignalTimestamps();
        mLototVehicleIdentityRequested = false;
        mLototVehicleIdentityAttempts = 0;
        ObdProt.setRealtimePidPriorityEnabled(true);
        mLototManualDisconnect = false;
        mLototLossLatched = false;
        mLototWatchdogTriggered = false;
        rememberLotoTDevice();

        mode = MODE.ONLINE;
        // Menu visibility will be handled by updateMenuVisibility() call in setMode
        
        setMenuItemEnable(R.id.obd_services, true);
        // display connection status
        setStatus(getString(R.string.title_connected_to, mConnectedDeviceName));
        // send RESET to Elm adapter
        if (mLototGateway == null) CommService.elm.reset();
        mLototBluetoothError = null;
        setLotoTVehicleSessionActive(true);
        setLotoTStatus("live");
        publishLotoTBluetoothState();
    }

    /**
     * Handle bluetooth connection lost ...
     */
    private void onDisconnect()
    {
        ObdProt.setRealtimePidPriorityEnabled(false);
        rememberLotoTDevice();
        setMode(MODE.OFFLINE);
        mConnectedDeviceName = null;
        mLototConnectedAddress = null;
        mLototConnectedMedium = null;
        mLototSelectedDeviceName = null;
        mCommService = null;
        boolean recovering = mLototGateway != null && mLototGateway.isRecoveringBluetooth();
        if (!recovering) setLotoTVehicleSessionActive(false);
        if (recovering) mLototLossLatched = true;
        if (mLototLossLatched && !mLototManualDisconnect)
        {
            mLototBluetoothError = getLotoTConnectionLostMessage();
            setLotoTStatus("lost");
        }
        else
        {
            mLototBluetoothError = null;
            setLotoTStatus("offline");
        }
        publishLotoTBluetoothState();
    }

    /**
     * Property change listener to ELM-Protocol
     *
     * @param evt the property change event to be handled
     */
    public void propertyChange(PropertyChangeEvent evt)
    {
        /* handle protocol status changes */
        if (ElmProt.PROP_STATUS.equals(evt.getPropertyName()))
        {
            // forward property change to the UI Activity
            Message msg = mHandler.obtainMessage(MESSAGE_OBD_STATE_CHANGED);
            msg.obj = evt;
            mHandler.sendMessage(msg);
        } else
        {
            if (ElmProt.PROP_NUM_CODES.equals(evt.getPropertyName()))
            {
                // forward property change to the UI Activity
                Message msg = mHandler.obtainMessage(MESSAGE_OBD_NUMCODES);
                msg.obj = evt;
                mHandler.sendMessage(msg);
            } else
            {
                if (ElmProt.PROP_ECU_ADDRESS.equals(evt.getPropertyName()))
                {
                    // forward property change to the UI Activity
                    Message msg = mHandler.obtainMessage(MESSAGE_OBD_ECUS);
                    msg.obj = evt;
                    mHandler.sendMessage(msg);
                } else
                {
                    if (ObdProt.PROP_NRC.equals(evt.getPropertyName()))
                    {
                        // forward property change to the UI Activity
                        Message msg = mHandler.obtainMessage(MESSAGE_OBD_NRC);
                        msg.obj = evt;
                        mHandler.sendMessage(msg);
                    }
                }
            }
        }
    }

    /**
     * clear OBD fault codes after a warning
     * confirmation dialog is shown and the operation is confirmed
     */
    private void clearObdFaultCodes()
    {
        dlgBuilder
                .setIcon(android.R.drawable.ic_dialog_info)
                .setTitle(R.string.obd_clearcodes)
                .setMessage(R.string.obd_clear_info)
                .setPositiveButton(android.R.string.yes,
                        new DialogInterface.OnClickListener()
                        {
                            @Override
                            public void onClick(DialogInterface dialog, int which)
                            {
                                // set service CLEAR_CODES to clear the codes
                                CommService.elm.setService(ObdProt.OBD_SVC_CLEAR_CODES);
                                // set service READ_CODES to re-read the codes
                                CommService.elm.setService(ObdProt.OBD_SVC_READ_CODES);
                            }
                        })
                .setNegativeButton(android.R.string.no, null)
                .show();
    }

    /**
     * confirm OBD test control
     * confirmation dialog is shown and the operation is confirmed
     */
    private void confirmObdTestControl(String testControlName, int service, int tid)
    {
        dlgBuilder
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setTitle(testControlName)
                .setMessage(R.string.obd_test_confirm)
                .setPositiveButton(android.R.string.yes,
                        new DialogInterface.OnClickListener()
                        {
                            @Override
                            public void onClick(DialogInterface dialog, int which)
                            {
                                runObdTestControl(testControlName, service, tid);
                            }
                        })
                .setNegativeButton(android.R.string.no, null)
                .show();
    }

    /**
     * perform OBD test control
     * confirmation dialog is shown and the operation is confirmed
     */
    private void runObdTestControl(String testControlName, int service, int tid)
    {
        // start desired test TID
        char[] emptyBuffer = {};
        CommService.elm.writeTelegram(emptyBuffer, service, tid);

        // Show test progress message
        dlgBuilder
                .setIcon(android.R.drawable.ic_dialog_info)
                .setTitle(testControlName)
                .setMessage(R.string.obd_test_progress)
                .setPositiveButton(android.R.string.ok,
                        new DialogInterface.OnClickListener()
                        {
                            @Override
                            public void onClick(DialogInterface dialog, int which)
                            {
                            }
                        })
                .setNegativeButton(null, null)
                .show();
    }

    /**
     * Set new data view mode
     *
     * @param dataViewMode new data view mode
     */
    private void setDataViewMode(DATA_VIEW_MODE dataViewMode)
    {
        // if this is a real change ...
        if (dataViewMode != this.dataViewMode)
        {
            log.info(String.format("Set view mode: %s -> %s", this.dataViewMode, dataViewMode));

            switch (dataViewMode)
            {
                case LIST:
                    setFiltered(false);
                    getListView().setChoiceMode(ListView.CHOICE_MODE_MULTIPLE_MODAL);
                    this.dataViewMode = dataViewMode;
                    break;

                case FILTERED:
                    if (getListView().getCheckedItemCount() > 0)
                    {
                        setFiltered(true);
                        getListView().setChoiceMode(ListView.CHOICE_MODE_SINGLE);
                        this.dataViewMode = dataViewMode;
                    }
                    break;

                case HEADUP:
                case DASHBOARD:
                    if (getListView().getCheckedItemCount() > 0)
                    {
                        DashBoardActivity.setAdapter(getListAdapter());
                        Intent intent = new Intent(this, DashBoardActivity.class);
                        intent.putExtra(DashBoardActivity.POSITIONS, getSelectedPositions());
                        intent.putExtra(DashBoardActivity.RES_ID,
                                dataViewMode == DATA_VIEW_MODE.DASHBOARD
                                        ? R.layout.dashboard
                                        : R.layout.head_up);
                        startActivityForResult(intent, REQUEST_GRAPH_DISPLAY_DONE);
                        this.dataViewMode = dataViewMode;
                    }
                    break;

                case CHART:
                    if (getListView().getCheckedItemCount() > 0)
                    {
                        ChartActivity.setAdapter(getListAdapter());
                        Intent intent = new Intent(this, ChartActivity.class);
                        intent.putExtra(ChartActivity.POSITIONS, getSelectedPositions());
                        startActivityForResult(intent, REQUEST_GRAPH_DISPLAY_DONE);
                        this.dataViewMode = dataViewMode;
                    }
                    break;
            }

            // remember this as the last data view mode (if not regular list)
            if (dataViewMode != DATA_VIEW_MODE.LIST)
            {
                prefs.edit().putString(PRESELECT.LAST_VIEW_MODE.toString(), dataViewMode.toString())
                        .apply();
            }
        }
    }

    @Override
    public void onDataListUpdate(String csvString)
    {
        log.log(Level.FINE, "PluginDataList: " + csvString);
        // append unknown items to list of known items
        synchronized (mPluginPvs)
        {
            for (String csvLine : csvString.split("\n"))
            {
                String[] fields = csvLine.split(";");
                if (fields.length >= Plugin.CsvField.values().length)
                {
                    // check if PV already is known ...
                    PluginDataPv pv = (PluginDataPv) mPluginPvs.get(fields[Plugin.CsvField.MNEMONIC.ordinal()]);
                    // if not, create a new one
                    if (pv == null)
                    {
                        pv = new PluginDataPv();
                    }
                    // fill field content
                    for (Plugin.CsvField fld : Plugin.CsvField.values())
                    {
                        try
                        {
                            // if content is numeric, set numeric value
                            Double value = Double.valueOf(fields[fld.ordinal()]);
                            pv.put(csvFidMap[fld.ordinal()], value);
                        } catch (Exception ex)
                        {
                            pv.put(csvFidMap[fld.ordinal()], fields[fld.ordinal()]);
                        }
                    }
                    // add/update into pv list
                    mPluginPvs.put(pv.getKeyValue(), pv);
                }
            }
        }
    }

    @Override
    public void onDataUpdate(String key, String value)
    {
        log.log(Level.FINE, "PluginData: " + key + "=" + value);
        // Update value of plugin data item
        synchronized (mPluginPvs)
        {
            ProcessVar pv = (ProcessVar) mPluginPvs.get(key);
            if (pv != null)
            {
                try
                {
                    // if content is numeric, set numeric value
                    Double numVal = Double.valueOf(value);
                    pv.put(EcuDataPv.FIELDS[EcuDataPv.FID_VALUE], numVal);
                } catch (Exception ex)
                {
                    pv.put(EcuDataPv.FIELDS[EcuDataPv.FID_VALUE], value);
                }
            }
        }
    }

    /*
     * Implementations of PluginManager data interface callbacks
     */

    /**
     * operating modes
     */
    public enum MODE
    {
        OFFLINE,//< OFFLINE mode
        ONLINE,    //< ONLINE mode
        DEMO,    //< DEMO mode
        FILE,   //< FILE mode
    }

    /**
     * data view modes
     */
    public enum DATA_VIEW_MODE
    {
        LIST,       //< data list (un-filtered)
        FILTERED,   //< data list (filtered)
        DASHBOARD,  //< dashboard
        HEADUP,     //< Head up display
        CHART,        //< Chart display
    }

    /**
     * Preselection types
     */
    public enum PRESELECT
    {
        LAST_DEV_ADDRESS,
        LAST_ECU_ADDRESS,
        LAST_SERVICE,
        LAST_ITEMS,
        LAST_VIEW_MODE,
    }
}
