/*
 * LotoT Android integration layer for AndrOBD.
 *
 * This file is distributed under the GNU General Public License in the same
 * manner as the surrounding AndrOBD application.
 */
package com.fr3ts0n.ecu.gui.androbd;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.util.Log;
import java.util.Locale;
import android.webkit.JavascriptInterface;

/**
 * Narrow, explicit JavaScript bridge exposed to the bundled LotoT React UI.
 * No arbitrary Android context or WebView object is exposed to JavaScript.
 */
final class LotoTWebBridge
{
    interface Host
    {
        void onLotoTReady();
        default void startVoice(String id,String language){}
        default void openSupport(String language){}
        default void cancelVoice(String id){}
        default void startContextVoice(String id,String language,String hints){}
        default void startServerVoice(String id,String language){}
        default void finishServerVoice(String id){}
        default void drivingHaptic(){}
        default void drivingAutoBrightness(boolean enabled){}
        void startLotoTDemo();
        String getLotoTDemoScenario();
        void setLotoTDemoScenario(String scenario);
        void requestLotoTFaultScan();
        String getLotoTDiagnosticStateJson();
        default String getGarageStateJson(){return "{}";}
        default void submitGarageMaintenance(String json){}
        void requestLotoTBluetoothDevices(String medium);
        void connectLotoTBluetoothDevice(String address, String medium);
        void disconnectLotoTBluetooth();
        void setLotoTTheme(String theme);
        String setLotoTAppLanguage(String language);
        String getLotoTAppearanceSettings();
        void setLotoTAppearanceSettings(String json);
        String getLotoTOnboardingState();
        void setLotoTOnboardingComplete(boolean complete);
        void setLotoTAiDataSharing(boolean allowed);
        void openLotoTAiPrivacy();
        void requestLotoTNotificationPermission();
        void startLotoTUsbConnection();
        void connectLotoTNetwork(String address, int port);
        void updateLotoTBuiltinConfig(String json);
        void requestLotoTLocationPermission();
        void publishLotoTMqttNow();
        void openLotoTNativeTools();
        void openLotoTEcuSelection();
        String getLoToTiAiStatus();
        void checkLoToTiAiConnection();
        void askLoToTiAi(String json);
        default void endAiTurn(boolean newThread) {}
        void cancelLoToTiAiPoll();
        void setLotoTViewPollDemand(String json);
        String lookupLoToTiDtc(String code, String manufacturer);
    }

    private final Activity activity;
    private final Host host;

    LotoTWebBridge(Activity activity, Host host)
    {
        this.activity = activity;
        this.host = host;
    }

    @JavascriptInterface public boolean isWorkshopProduct(){return BetaAiCredential.workshop();}
    @JavascriptInterface public boolean setWorkshopProfile(String id){if(!BetaAiCredential.workshop()||!WorkshopPacket.PROFILES.contains(id))return false;activity.getSharedPreferences("workshop-profile",0).edit().putString("selected",id).apply();return true;}
    @JavascriptInterface public boolean setWorkshopCatalogSelection(String profile,String fitment){return BetaAiCredential.workshop()&&WorkshopCatalogSelection.set(activity,profile,fitment);}
    @JavascriptInterface public String getWorkshopTelemetryState(){return BetaAiCredential.workshop()?WorkshopTelemetry.of(activity).state():"{}";}
    @JavascriptInterface public boolean setWorkshopTelemetryConsent(boolean allowed){return BetaAiCredential.workshop()&&WorkshopTelemetry.of(activity).consent(allowed);}
    @JavascriptInterface public boolean enqueueWorkshopTelemetry(String packet){return BetaAiCredential.workshop()&&WorkshopTelemetry.of(activity).enqueue(packet);}
    @JavascriptInterface public void openSupport(String language){activity.runOnUiThread(()->host.openSupport(language));}
    @JavascriptInterface public void startVoice(String id,String language){activity.runOnUiThread(()->host.startVoice(id,language));}
    @JavascriptInterface public void startContextVoice(String id,String language,String hints){activity.runOnUiThread(()->host.startContextVoice(id,language,hints));}
    @JavascriptInterface public void startServerVoice(String id,String language){activity.runOnUiThread(()->host.startServerVoice(id,language));}
    @JavascriptInterface public void finishServerVoice(String id){activity.runOnUiThread(()->host.finishServerVoice(id));}
    @JavascriptInterface public void cancelVoice(String id){activity.runOnUiThread(()->host.cancelVoice(id));}
    @JavascriptInterface public void drivingHaptic(){activity.runOnUiThread(host::drivingHaptic);}
    @JavascriptInterface public void drivingAutoBrightness(boolean enabled){activity.runOnUiThread(()->host.drivingAutoBrightness(enabled));}

    private Integer preDrivingOrientation = null;
    @JavascriptInterface
    public void setDrivingLandscape(boolean enabled) {
        activity.runOnUiThread(() -> {
            if (enabled) {
                if (preDrivingOrientation == null) preDrivingOrientation = activity.getRequestedOrientation();
                activity.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            } else if (preDrivingOrientation != null) {
                activity.setRequestedOrientation(preDrivingOrientation);
                preDrivingOrientation = null;
            }
        });
    }

    private volatile String localizationPayload = "";
    private final java.util.concurrent.atomic.AtomicBoolean localizationBusy = new java.util.concurrent.atomic.AtomicBoolean();
    @JavascriptInterface
    public String getLocalizationPayload() { return localizationPayload; }

    @JavascriptInterface
    public void refreshLocalization() {
        if (!localizationBusy.compareAndSet(false, true)) return;
        new Thread(() -> {
            try {
                ContentOtaStore store=new ContentOtaStore(activity);
                String cached=store.cached();
                if(!cached.isEmpty()){LinguisticLabels.acceptVerified(cached,activity);localizationPayload=cached;}
                String fresh=store.refresh();
                LinguisticLabels.acceptVerified(fresh,activity);
                if(!fresh.isEmpty())localizationPayload=fresh;
            } catch (Exception e) {
                Log.d("LoToTi", "Signed localization unavailable; retaining verified fallback");
            } finally {
                localizationBusy.set(false);
            }
        }, "LoToTi-localization").start();
    }

    private volatile String remoteAppearancePayload="";
    private final java.util.concurrent.atomic.AtomicBoolean appearanceBusy=new java.util.concurrent.atomic.AtomicBoolean();
    @JavascriptInterface
    public String getRemoteAppearancePayload(){return remoteAppearancePayload;}
    @JavascriptInterface
    public void refreshRemoteAppearance(){
        if(!appearanceBusy.compareAndSet(false,true))return;
        new Thread(()->{
            try{
                ContentOtaStore store=new ContentOtaStore(activity,"appearance");
                String cached=store.cached();
                if(!cached.isEmpty())remoteAppearancePayload=cached;
                String fresh=store.refresh();
                if(!fresh.isEmpty())remoteAppearancePayload=fresh;
            }catch(Exception e){Log.d("LoToTi","Signed appearance unavailable; retaining verified fallback");}
            finally{appearanceBusy.set(false);}
        },"LoToTi-appearance").start();
    }

    private volatile String vehicleAssetsPayload="";
    private volatile int vehicleAssetsGeneration=0;
    private final java.util.concurrent.atomic.AtomicBoolean vehicleAssetsBusy=new java.util.concurrent.atomic.AtomicBoolean();
    private void updateVehicleAssets(String payload){
        if(!payload.isEmpty()&&!payload.equals(vehicleAssetsPayload)){
            vehicleAssetsPayload=payload;
            vehicleAssetsGeneration++;
        }
    }
    @JavascriptInterface
    public int getVehicleAssetsGeneration(){return vehicleAssetsGeneration;}
    @JavascriptInterface
    public String getVehicleAssetsPayload(){return vehicleAssetsPayload;}
    @JavascriptInterface
    public void refreshVehicleAssets(){
        if(!vehicleAssetsBusy.compareAndSet(false,true))return;
        new Thread(()->{
            try{
                ContentOtaStore store=new ContentOtaStore(activity,"vehicle-assets");
                updateVehicleAssets(store.cached());
                updateVehicleAssets(store.refresh());
            }catch(Exception e){Log.d("LoToTi","Signed vehicle artwork unavailable; retaining verified fallback");}
            finally{vehicleAssetsBusy.set(false);}
        },"LoToTi-vehicle-assets").start();
    }

    @JavascriptInterface
    public String getProfileOtaStatus(){return ProfileOtaLifecycle.state();}
    @JavascriptInterface
    public void refreshProfileOta(){ProfileOtaLifecycle.refresh(activity);}

    @JavascriptInterface
    public String getKnowledgeOtaStatus(){return KnowledgeOta.status();}
    @JavascriptInterface
    public void refreshKnowledgeOta(){KnowledgeOta.refresh(activity);}
    @JavascriptInterface
    public String lookupDiagnosticKnowledge(String code,String format,String manufacturer,String vehicle,String module,String part,String software,String dataset){
        return KnowledgeOta.lookup(code,format,manufacturer,vehicle,module,part,software,dataset);
    }

    @JavascriptInterface
    public String getDiagnosticProfileCatalog() {
        org.json.JSONArray rows=new org.json.JSONArray();
        try {
            for(var s:com.fr3ts0n.ecu.prot.obd.DiagnosticProfile.catalog()){
                var r=new org.json.JSONObject();
                r.put("profile",s.profile());r.put("module",s.module());r.put("key",s.key());r.put("label",s.label());r.put("unit",s.unit());r.put("header",s.header());r.put("request",s.request());r.put("strategy",s.strategy());r.put("enabled",s.enabled());r.put("provenance",s.provenance());
                rows.put(r);
            }
        }catch(Exception e){android.util.Log.e("LoToTi","Profile catalog",e);}
        return rows.toString();
    }

    @JavascriptInterface
    public String getProfileSensorSelection(String profile) {
        if ("audi_q3_cuwa".equals(profile))return new org.json.JSONArray(CommService.elm.audiProfile().selectedSensors()).toString();
        if ("peugeot_208_edc17c10_br2".equals(profile))return new org.json.JSONArray(CommService.elm.peugeotProfile().selectedSensors()).toString();
        return "[]";
    }
    @JavascriptInterface
    public boolean selectProfileSensors(String profile,String json) {
        try {
            if (com.fr3ts0n.ecu.prot.obd.ElmProt.runDemo || CommService.elm.getStatus()!=com.fr3ts0n.ecu.prot.obd.ElmProt.STAT.CONNECTED || json==null || json.length()>100000) return false;
            var a=new org.json.JSONArray(json);if(a.length()>512)return false;
            java.util.Set<String> keys=new java.util.HashSet<>();for(int i=0;i<a.length();i++)keys.add(a.getString(i));
            var id=CommService.elm.vehicleIdentity();
            if ("audi_q3_cuwa".equals(profile) && "calibration_matched".equals(com.fr3ts0n.ecu.prot.obd.VehicleIdentitySession.matchPowertrain(id.vin(),id.modules()).get("profile_match_status")))
                return CommService.elm.audiProfile().selectSensors(keys);
            if ("peugeot_208_edc17c10_br2".equals(profile) && com.fr3ts0n.ecu.prot.obd.VehicleIdentitySession.matchesPeugeotFieldCalibration(id.vin(),id.modules()))
                return CommService.elm.peugeotProfile().selectSensors(keys);
        }catch(Exception e){android.util.Log.w("LoToTi","Rejected sensor selection",e);}
        return false;
    }
    @JavascriptInterface
    public boolean startGuidedCapture() {
        if (com.fr3ts0n.ecu.prot.obd.ElmProt.runDemo || CommService.elm == null || CommService.elm.getStatus() != com.fr3ts0n.ecu.prot.obd.ElmProt.STAT.CONNECTED) return false;
        boolean ok=com.fr3ts0n.ecu.prot.obd.GuidedCapture.start(new java.io.File(activity.getFilesDir(),"guided-captures"));
        if(ok) activity.runOnUiThread(()->activity.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        return ok;
    }
    @JavascriptInterface
    public String getGuidedCapture() {
        var c=new org.json.JSONObject();
        try {
            c.put("status",com.fr3ts0n.ecu.prot.obd.GuidedCapture.status());
            c.put("phase",com.fr3ts0n.ecu.prot.obd.GuidedCapture.phase());
            c.put("elapsed_ms",com.fr3ts0n.ecu.prot.obd.GuidedCapture.elapsed());
            c.put("file",com.fr3ts0n.ecu.prot.obd.GuidedCapture.file());
            if(CommService.elm!=null)c.put("support",new org.json.JSONObject(CommService.elm.audiProfile().support()));
        }catch(Exception ignored){}
        return c.toString();
    }
    @JavascriptInterface
    public void markGuidedAction(String action) {
        if(action!=null && action.matches("ignition_confirmed|engine_started|idle_confirmed|ac_on|ac_off|engine_stopped|skipped"))
            com.fr3ts0n.ecu.prot.obd.GuidedCapture.event("OPERATOR",action);
    }
    @JavascriptInterface
    public void stopGuidedCapture() {
        com.fr3ts0n.ecu.prot.obd.GuidedCapture.stop("stopped");
        activity.runOnUiThread(()->activity.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
    }

    @JavascriptInterface
    public void enablePeugeotProfile(boolean enabled)
    {
        activity.runOnUiThread(() -> CommService.elm.enablePeugeotProfile(enabled));
    }

    @JavascriptInterface
    public String getPeugeotProfileIdentity()
    {
        return CommService.elm.peugeotProfile().identity();
    }

    @JavascriptInterface
    public String getPeugeotProfileState()
    {
        return CommService.elm.peugeotProfile().state();
    }

    @JavascriptInterface
    public void pauseAudiProfile(boolean paused) {
        activity.runOnUiThread(() -> CommService.elm.pauseAudiProfile(paused));
    }
    @JavascriptInterface
    public String getAudiProfileState() {
        return CommService.elm.audiProfile().state();
    }
    @JavascriptInterface
    public void copyText(String text)
    {
        if (text == null || text.length() > 200000) return;
        activity.runOnUiThread(() -> {
            android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                    activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (clipboard != null) clipboard.setPrimaryClip(android.content.ClipData.newPlainText("LotoT", text));
        });
    }

    @JavascriptInterface
    public String getPilotPreferences(){return PilotPreferences.load(activity);}

    @JavascriptInterface
    public boolean setPilotPreferences(String raw){
        if(!BetaAiCredential.investor()||raw==null||raw.length()>2048||"{}".equals(PilotPreferences.load(activity)))return false;
        try{PilotPreferences.save(activity,new org.json.JSONObject(raw));return true;}catch(Exception e){return false;}
    }

    @JavascriptInterface
    public String getAppLanguage()
    {
        return SettingsActivity.getResolvedLanguage(activity);
    }

    @JavascriptInterface
    public String getAppLanguagePreference()
    {
        return SettingsActivity.getLanguagePreference(activity);
    }

    @JavascriptInterface
    public String setAppLanguage(String language)
    {
        return host.setLotoTAppLanguage(language);
    }

    @JavascriptInterface
    public void ready()
    {
        activity.runOnUiThread(host::onLotoTReady);
    }

    @JavascriptInterface
    public void startDemo()
    {
        activity.runOnUiThread(host::startLotoTDemo);
    }

    @JavascriptInterface
    public String getDemoScenario()
    {
        return host.getLotoTDemoScenario();
    }

    @JavascriptInterface
    public void setDemoScenario(String scenario)
    {
        activity.runOnUiThread(() -> host.setLotoTDemoScenario(scenario));
    }

    @JavascriptInterface
    public void scanFaults()
    {
        host.requestLotoTFaultScan();
    }

    /** Open a safe, narrowly scoped external DTC lookup in the system browser.
     * Accepts no arbitrary URLs or VINs from JavaScript.
     */
    @JavascriptInterface
    public void googleFaultSearch(String faultCode, String make, String model)
    {
        final String code = faultCode == null ? "" : faultCode.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[PBCU][0-9A-F]{4}")) return;
        final String safeMake = searchText(make);
        final String safeModel = searchText(model);
        final String query = code + (safeMake.isEmpty() ? "" : " " + safeMake)
                + (safeModel.isEmpty() ? "" : " " + safeModel) + " OBD2 fault code";
        final Uri uri = Uri.parse("https://www.google.com/search")
                .buildUpon().appendQueryParameter("q", query).build();
        activity.runOnUiThread(() -> {
            try { activity.startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
            catch (RuntimeException ex) { Log.w("LoToTi", "Unable to open Google fault lookup", ex); }
        });
    }

    private static String searchText(String value)
    {
        if (value == null) return "";
        String cleaned = value.replaceAll("[^\\p{L}\\p{N} .-]", " ").trim();
        return cleaned.substring(0, Math.min(45, cleaned.length()));
    }


    @JavascriptInterface
    public String getGarageState(){return host.getGarageStateJson();}

    @JavascriptInterface
    public void saveGarageMaintenance(String json){activity.runOnUiThread(()->host.submitGarageMaintenance(json));}

    @JavascriptInterface
    public String getDiagnosticState()
    {
        return host.getLotoTDiagnosticStateJson();
    }

    @JavascriptInterface
    public void scanBluetooth(String medium)
    {
        activity.runOnUiThread(() -> host.requestLotoTBluetoothDevices(medium));
    }

    @JavascriptInterface
    public void connectBluetooth(String address, String medium)
    {
        activity.runOnUiThread(() -> host.connectLotoTBluetoothDevice(address, medium));
    }

    @JavascriptInterface
    public void disconnectBluetooth()
    {
        activity.runOnUiThread(host::disconnectLotoTBluetooth);
    }

    @JavascriptInterface
    public void setTheme(String theme)
    {
        activity.runOnUiThread(() -> host.setLotoTTheme(theme));
    }

    @JavascriptInterface
    public String getAppearanceSettings()
    {
        return host.getLotoTAppearanceSettings();
    }

    @JavascriptInterface
    public void setAppearanceSettings(String json)
    {
        activity.runOnUiThread(() -> host.setLotoTAppearanceSettings(json));
    }

    @JavascriptInterface
    public String getOnboardingState()
    {
        return host.getLotoTOnboardingState();
    }

    @JavascriptInterface
    public void setOnboardingComplete(boolean complete)
    {
        activity.runOnUiThread(() -> host.setLotoTOnboardingComplete(complete));
    }

    @JavascriptInterface
    public void setAiDataSharing(boolean allowed){ activity.runOnUiThread(()->host.setLotoTAiDataSharing(allowed)); }
    @JavascriptInterface
    public void openAiPrivacy(){ activity.runOnUiThread(host::openLotoTAiPrivacy); }

    @JavascriptInterface
    public void requestNotificationPermission()
    {
        activity.runOnUiThread(host::requestLotoTNotificationPermission);
    }

    @JavascriptInterface
    public void startUsbConnection()
    {
        activity.runOnUiThread(host::startLotoTUsbConnection);
    }

    @JavascriptInterface
    public void connectNetwork(String address, int port)
    {
        activity.runOnUiThread(() -> host.connectLotoTNetwork(address, port));
    }

    @JavascriptInterface
    public void configureBuiltins(String json)
    {
        activity.runOnUiThread(() -> host.updateLotoTBuiltinConfig(json));
    }

    @JavascriptInterface
    public void requestLocationPermission()
    {
        activity.runOnUiThread(host::requestLotoTLocationPermission);
    }

    @JavascriptInterface
    public void publishMqttNow()
    {
        activity.runOnUiThread(host::publishLotoTMqttNow);
    }

    @JavascriptInterface
    public boolean developmentUpdatesAvailable(){return BuildConfig.LOTOTI_DEVELOPMENT_OTA;}

    @JavascriptInterface
    public void openOtaUpdates() { if(!BuildConfig.LOTOTI_DEVELOPMENT_OTA)return; activity.runOnUiThread(() -> activity.startActivity(new Intent(activity, OtaActivity.class))); }

    @JavascriptInterface
    public void openEcuSelection() { activity.runOnUiThread(host::openLotoTEcuSelection); }

    @JavascriptInterface
    public void openNativeTools()
    {
        activity.runOnUiThread(host::openLotoTNativeTools);
    }

    @JavascriptInterface
    public String getAiStatus()
    {
        return host.getLoToTiAiStatus();
    }

    @JavascriptInterface
    public void checkAiConnection()
    {
        activity.runOnUiThread(host::checkLoToTiAiConnection);
    }

    @JavascriptInterface
    public void askAi(String json)
    {
        activity.runOnUiThread(() -> host.askLoToTiAi(json));
    }

    @JavascriptInterface
    public void stopReply(){activity.runOnUiThread(()->host.endAiTurn(false));}

    @JavascriptInterface
    public void newChat(){activity.runOnUiThread(()->host.endAiTurn(true));}

    @JavascriptInterface
    public void cancelAiPoll() { activity.runOnUiThread(host::cancelLoToTiAiPoll); }

    @JavascriptInterface
    public void setViewPollDemand(String json) {
        activity.runOnUiThread(() -> host.setLotoTViewPollDemand(json));
    }

    @JavascriptInterface
    public String lookupDtc(String code, String manufacturer)
    {
        return host.lookupLoToTiDtc(code, manufacturer);
    }
}
