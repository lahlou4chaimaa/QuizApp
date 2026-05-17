package com.example.lahlou_quizapp_supabase.services;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;

import androidx.core.content.ContextCompat;

public class LocationService implements LocationListener {

    private final Context context;
    private final LocationManager locationManager;
    private LocationCallback locationCallback;

    private static final long  MIN_TIME     = 1000;
    private static final float MIN_DISTANCE = 5f;

    public LocationService(Context context) {
        this.context         = context;
        this.locationManager = (LocationManager)
                context.getSystemService(Context.LOCATION_SERVICE);
    }

    // ── Vérifie la permission — appelé AVANT tout accès au LocationManager ──
    private boolean hasPermission() {
        return ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context,
                Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public void startLocationUpdates(LocationCallback callback) {
        this.locationCallback = callback;
        if (!hasPermission()) return;   // permission vérifiée ici

        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(       // ← couvert par hasPermission()
                        LocationManager.GPS_PROVIDER, MIN_TIME, MIN_DISTANCE, this);

                @SuppressWarnings("MissingPermission")
                Location last = locationManager.getLastKnownLocation(  // ← idem
                        LocationManager.GPS_PROVIDER);
                if (last != null) callback.onLocationReceived(last);

            } else if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(       // ← couvert
                        LocationManager.NETWORK_PROVIDER, MIN_TIME, MIN_DISTANCE, this);

                @SuppressWarnings("MissingPermission")
                Location last = locationManager.getLastKnownLocation(  // ← couvert
                        LocationManager.NETWORK_PROVIDER);
                if (last != null) callback.onLocationReceived(last);
            }
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    public void getLastKnownLocation(LocationCallback callback) {
        if (!hasPermission()) { callback.onLocationReceived(null); return; }

        try {
            @SuppressWarnings("MissingPermission")
            Location gps = locationManager.getLastKnownLocation(    // ← couvert
                    LocationManager.GPS_PROVIDER);

            if (gps != null) { callback.onLocationReceived(gps); return; }

            @SuppressWarnings("MissingPermission")
            Location net = locationManager.getLastKnownLocation(    // ← couvert
                    LocationManager.NETWORK_PROVIDER);

            callback.onLocationReceived(net); // peut être null, c'est géré dans ResultActivity
        } catch (SecurityException e) {
            e.printStackTrace();
            callback.onLocationReceived(null);
        }
    }

    public void stopLocationUpdates() {
        if (!hasPermission()) return;
        try {
            locationManager.removeUpdates(this);   // ← couvert par hasPermission()
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    @Override public void onLocationChanged(Location location) {
        if (locationCallback != null) locationCallback.onLocationReceived(location);
    }
    @Override public void onProviderEnabled(String p)  {}
    @Override public void onProviderDisabled(String p) {}
    @Override public void onStatusChanged(String p, int s, Bundle e) {}

    public interface LocationCallback {
        void onLocationReceived(Location location);
    }
}