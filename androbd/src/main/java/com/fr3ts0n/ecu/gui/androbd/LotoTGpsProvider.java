/*
 * In-process GPS provider adapted from AndrOBD GpsProvider (GPLv3+).
 */
package com.fr3ts0n.ecu.gui.androbd;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;

import androidx.core.content.ContextCompat;

import org.json.JSONObject;

final class LotoTGpsProvider implements LocationListener
{
    interface Listener { void onGpsStateChanged(); }

    private final Context context;
    private final LotoTBuiltinSignalStore store;
    private final Listener listener;
    private final LocationManager locationManager;
    private boolean enabled;
    private boolean registered;
    private String status = "disabled";
    private String error;
    private long lastUpdateAt;
    private long lastElapsed;
    private JSONObject latestFix;
    private boolean lastMock;

    LotoTGpsProvider(Context context, LotoTBuiltinSignalStore store, Listener listener)
    {
        this.context = context.getApplicationContext();
        this.store = store;
        this.listener = listener;
        locationManager = (LocationManager) this.context.getSystemService(Context.LOCATION_SERVICE);
        store.define("GPS_LATITUDE", this.context.getString(R.string.lotot_gps_latitude), "°", -90, 90, "gps");
        store.define("GPS_LONGITUDE", this.context.getString(R.string.lotot_gps_longitude), "°", -180, 180, "gps");
        store.define("GPS_ALTITUDE", this.context.getString(R.string.lotot_gps_altitude), "m", -500, 9000, "gps");
        store.define("GPS_BEARING", this.context.getString(R.string.lotot_gps_bearing), "°", 0, 360, "gps");
        store.define("GPS_SPEED", this.context.getString(R.string.lotot_gps_speed), "km/h", 0, 350, "gps");
    }

    void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
        if (enabled) start(); else stop();
    }

    private boolean hasPermission()
    {
        return ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    boolean needsPermission()
    {
        return enabled && !hasPermission();
    }

    @SuppressLint("MissingPermission")
    void start()
    {
        if (!enabled) return;
        if (locationManager == null)
        {
            status = "unavailable";
            error = "Service de localisation indisponible";
            notifyState();
            return;
        }
        if (needsPermission())
        {
            status = "permission";
            error = null;
            notifyState();
            return;
        }
        stopUpdates();
        boolean requested = false;
        try
        {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                    500L, 0f, this);
            requested = true;
        }
        catch (RuntimeException ignored) { }
        try
        {
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,
                    1000L, 0f, this);
            requested = true;
        }
        catch (RuntimeException ignored) { }
        registered = requested;
        status = requested ? "waiting" : "unavailable";
        error = requested ? null : "Aucun fournisseur de localisation disponible";
        // Select the newest valid provider fix, not GPS unconditionally.
        for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, "fused"}) {
            try {
                if ("fused".equals(provider)) locationManager.requestLocationUpdates(provider,1000L,0f,this);
                Location last=locationManager.getLastKnownLocation(provider);
                if(last!=null)onLocationChanged(last);
            } catch(RuntimeException ignored) {}
        }
        notifyState();
    }

    void stop()
    {
        stopUpdates();
        status = "disabled";
        store.clearSource("gps");
        latestFix=null;lastElapsed=0;lastUpdateAt=0;lastMock=false;
        error = null;
        notifyState();
    }

    private void stopUpdates()
    {
        if (locationManager != null && registered)
        {
            try { locationManager.removeUpdates(this); }
            catch (RuntimeException ignored) { }
        }
        registered = false;
    }

    @Override
    public void onLocationChanged(Location location)
    {
        if (!enabled || !hasPermission() || location == null) return;
        boolean mock=location.isFromMockProvider();
        if(mock&&!BuildConfig.DEBUG)return;
        if(!Double.isFinite(location.getLatitude())||!Double.isFinite(location.getLongitude())||Math.abs(location.getLatitude())>90||Math.abs(location.getLongitude())>180)return;
        long now = System.currentTimeMillis();
        // A last-known fix may be hours old. Preserve its age across wall-clock changes.
        long ageMs = Math.max(0L, (android.os.SystemClock.elapsedRealtimeNanos()
                - location.getElapsedRealtimeNanos()) / 1_000_000L);
        if (ageMs > 30_000L) return;
        long elapsed=location.getElapsedRealtimeNanos();
        if(elapsed<lastElapsed)return;
        if(BuildConfig.DEBUG&&lastMock&&!mock&&elapsed-lastElapsed<30_000_000_000L)return;
        long observedAt = now-ageMs;
        Double accuracy = location.hasAccuracy() ? (double) location.getAccuracy() : null;
        store.clearSource("gps");
        store.update("GPS_LATITUDE", location.getLatitude(), observedAt, accuracy);
        store.update("GPS_LONGITUDE", location.getLongitude(), observedAt, accuracy);
        if (location.hasAltitude()) store.update("GPS_ALTITUDE", location.getAltitude(), observedAt, accuracy);
        if (location.hasBearing()) store.update("GPS_BEARING", location.getBearing(), observedAt, accuracy);
        if (location.hasSpeed()) store.update("GPS_SPEED", location.getSpeed() * 3.6d, observedAt, accuracy);
        lastUpdateAt = observedAt;lastElapsed=elapsed;lastMock=mock;
        try{latestFix=new JSONObject().put("latitude",location.getLatitude()).put("longitude",location.getLongitude()).put("observedAt",observedAt).put("accuracyM",accuracy==null?JSONObject.NULL:accuracy).put("mock",mock).put("provider",location.getProvider());}catch(org.json.JSONException ignored){latestFix=null;}
        status = "active";
        error = null;
        notifyState();
    }

    @Override public void onProviderEnabled(String provider) { if (enabled) start(); }
    @Override public void onProviderDisabled(String provider) { if (enabled) { status = "waiting"; notifyState(); } }
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }

    JSONObject getState() throws org.json.JSONException
    {
        JSONObject state = new JSONObject();
        state.put("enabled", enabled);
        state.put("available", locationManager != null);
        state.put("permission_granted", hasPermission());
        boolean fresh=enabled&&hasPermission()&&latestFix!=null&&System.currentTimeMillis()-lastUpdateAt>=0&&System.currentTimeMillis()-lastUpdateAt<=30000;
        state.put("status", "active".equals(status)&&!fresh?"waiting":status);
        state.put("fix",fresh?latestFix:JSONObject.NULL);
        state.put("last_update", lastUpdateAt);
        state.put("error", error == null ? JSONObject.NULL : error);
        return state;
    }

    private void notifyState()
    {
        if (listener != null) listener.onGpsStateChanged();
    }
}
